package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.util.LruCache
import androidx.core.content.FileProvider
import com.example.model.ArtworkItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max
import kotlin.math.roundToInt

data class EncodedUploadMedia(
    val thumbnailBase64: String,
    val fullBase64: String,
    val widthPx: Int,
    val heightPx: Int,
    val aspectRatio: Double,
    val mimeType: String = "image/jpeg",
    val durationSec: Long = 0L,
    val mediaHash: String = "",
    val perceptualHash: String = ""
)

/**
 * Handles image compression for upload, cached base64 decoding for rendering,
 * MediaStore downloads, and FileProvider sharing without broad storage permissions.
 */
object ImageMediaHelper {
    private const val MAX_THUMB_EDGE = 420
    private const val MAX_FULL_EDGE = 1120
    private const val MAX_THUMB_BASE64_LEN = 140_000
    private const val MAX_FULL_BASE64_LEN = 700_000
    private const val MAX_INLINE_VIDEO_BYTES = 520_000

    private val decodedCache = object : LruCache<String, ByteArray>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ByteArray): Int = value.size
    }

    fun decodeBase64Cached(cacheKey: String, base64: String): ByteArray? {
        if (base64.isBlank()) return null
        decodedCache.get(cacheKey)?.let { return it }
        return try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            if (bytes.isNotEmpty()) {
                decodedCache.put(cacheKey, bytes)
            }
            bytes
        } catch (_: Exception) {
            null
        }
    }

    const val MAX_AVATAR_DATA_URL_LEN = 45_000
    private const val AVATAR_PREFIX = "data:image/jpeg;base64,"
    private const val AVATAR_EDGE_PX = 192

    fun isValidAvatarValue(value: String): Boolean {
        val clean = value.trim()
        return clean.isEmpty() ||
            (clean.length <= 1000 && (clean.startsWith("https://") || clean.startsWith("http://"))) ||
            (clean.length in (AVATAR_PREFIX.length + 1)..MAX_AVATAR_DATA_URL_LEN && clean.startsWith(AVATAR_PREFIX))
    }

    fun extractAvatarBase64(value: String): String? {
        val clean = value.trim()
        return if (clean.startsWith(AVATAR_PREFIX) && clean.length > AVATAR_PREFIX.length) {
            clean.substring(AVATAR_PREFIX.length)
        } else null
    }

    /**
     * Reads a gallery photo via zero-permission Photo Picker Uri, center-crops to a square,
     * scales down to 192×192, and compresses to JPEG Base64 under Firestore rule limits.
     */
    suspend fun encodeAvatarUriToDataUrl(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val appContext = context.applicationContext
                val orientation = readExifOrientation(appContext, uri)
                val rawBitmap = decodeScaledBitmap(appContext, uri, 512)
                    ?: return@withContext Result.failure(IllegalArgumentException("Could not read selected photo."))

                val oriented = rotateBitmapIfNeeded(rawBitmap, orientation)
                if (oriented !== rawBitmap) rawBitmap.recycle()

                val side = minOf(oriented.width, oriented.height).coerceAtLeast(1)
                val cropX = ((oriented.width - side) / 2).coerceAtLeast(0)
                val cropY = ((oriented.height - side) / 2).coerceAtLeast(0)
                val squared = Bitmap.createBitmap(oriented, cropX, cropY, side, side)
                if (squared !== oriented) oriented.recycle()

                val scaled = if (squared.width > AVATAR_EDGE_PX) {
                    Bitmap.createScaledBitmap(squared, AVATAR_EDGE_PX, AVATAR_EDGE_PX, true).also {
                        if (it !== squared) squared.recycle()
                    }
                } else {
                    squared
                }

                val bytes = compressUnderLimit(scaled, maxBytes = 28_000, startQuality = 82, minQuality = 38)
                scaled.recycle()

                val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val dataUrl = AVATAR_PREFIX + encoded
                if (dataUrl.length > MAX_AVATAR_DATA_URL_LEN) {
                    return@withContext Result.failure(IllegalArgumentException("Photo is too large. Please try another photo."))
                }
                Result.success(dataUrl)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun encodeUriForUpload(context: Context, uri: Uri): Result<EncodedUploadMedia> =
        withContext(Dispatchers.IO) {
            try {
                val appContext = context.applicationContext
                val orientation = readExifOrientation(appContext, uri)
                val rawBitmap = decodeScaledBitmap(appContext, uri, MAX_FULL_EDGE)
                    ?: return@withContext Result.failure(IllegalArgumentException("Could not read selected image."))

                val oriented = rotateBitmapIfNeeded(rawBitmap, orientation)
                if (oriented !== rawBitmap) rawBitmap.recycle()

                val fullBytes = compressUnderLimit(oriented, maxBytes = 500_000, startQuality = 86, minQuality = 46)
                val thumbBitmap = scaleDown(oriented, MAX_THUMB_EDGE)
                val thumbBytes = compressUnderLimit(thumbBitmap, maxBytes = 95_000, startQuality = 78, minQuality = 40)
                val perceptualHash = try {
                    CopyrightDetector.computeDHash64(oriented)
                } catch (_: Exception) {
                    ""
                }
                val mediaHash = CopyrightDetector.sha256Hex(fullBytes)

                val width = oriented.width.coerceAtLeast(16)
                val height = oriented.height.coerceAtLeast(16)
                val ratio = (width.toDouble() / height.toDouble()).coerceIn(0.55, 1.85)

                if (thumbBitmap !== oriented) thumbBitmap.recycle()
                oriented.recycle()

                val fullB64 = Base64.encodeToString(fullBytes, Base64.NO_WRAP)
                val thumbB64 = Base64.encodeToString(thumbBytes, Base64.NO_WRAP)

                if (fullB64.length > MAX_FULL_BASE64_LEN || thumbB64.length > MAX_THUMB_BASE64_LEN) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Image is too complex after compression. Please pick a smaller image.")
                    )
                }

                Result.success(
                    EncodedUploadMedia(
                        thumbnailBase64 = thumbB64,
                        fullBase64 = fullB64,
                        widthPx = width,
                        heightPx = height,
                        aspectRatio = ratio,
                        mimeType = "image/jpeg",
                        durationSec = 0L,
                        mediaHash = mediaHash,
                        perceptualHash = perceptualHash
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Compresses an extra carousel photo into a crisp HD image (for /photos/{index})
     * and a compact preview thumbnail (<= 42 KB) so up to 5 extra thumbnails fit safely
     * inside the main artwork document for instant 2-second Home auto-cycling.
     */
    suspend fun encodeExtraPhotoForUpload(context: Context, uri: Uri): Result<EncodedUploadMedia> =
        withContext(Dispatchers.IO) {
            try {
                val appContext = context.applicationContext
                val orientation = readExifOrientation(appContext, uri)
                val rawBitmap = decodeScaledBitmap(appContext, uri, 960)
                    ?: return@withContext Result.failure(IllegalArgumentException("Could not read one of the selected photos."))

                val oriented = rotateBitmapIfNeeded(rawBitmap, orientation)
                if (oriented !== rawBitmap) rawBitmap.recycle()

                val fullBytes = compressUnderLimit(oriented, maxBytes = 420_000, startQuality = 82, minQuality = 44)
                val thumbBitmap = scaleDown(oriented, 320)
                val thumbBytes = compressUnderLimit(thumbBitmap, maxBytes = 38_000, startQuality = 72, minQuality = 34)

                val width = oriented.width.coerceAtLeast(16)
                val height = oriented.height.coerceAtLeast(16)
                val ratio = (width.toDouble() / height.toDouble()).coerceIn(0.55, 1.85)

                if (thumbBitmap !== oriented) thumbBitmap.recycle()
                oriented.recycle()

                val fullB64 = Base64.encodeToString(fullBytes, Base64.NO_WRAP)
                val thumbB64 = Base64.encodeToString(thumbBytes, Base64.NO_WRAP)

                if (fullB64.length > MAX_FULL_BASE64_LEN || thumbB64.length > 60_000) {
                    return@withContext Result.failure(
                        IllegalArgumentException("One of the selected photos is too complex after compression.")
                    )
                }

                Result.success(
                    EncodedUploadMedia(
                        thumbnailBase64 = thumbB64,
                        fullBase64 = fullB64,
                        widthPx = width,
                        heightPx = height,
                        aspectRatio = ratio,
                        mimeType = "image/jpeg",
                        durationSec = 0L
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun encodeVideoForUpload(context: Context, uri: Uri): Result<EncodedUploadMedia> =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                val appContext = context.applicationContext
                val rawBytes = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var read = stream.read(buffer)
                    while (read != -1) {
                        out.write(buffer, 0, read)
                        if (out.size() > MAX_INLINE_VIDEO_BYTES) {
                            return@withContext Result.failure(
                                IllegalArgumentException(
                                    "Video is over 520 KB for direct cloud upload. Pick a shorter clip or switch to Video URL to post any length."
                                )
                            )
                        }
                        read = stream.read(buffer)
                    }
                    out.toByteArray()
                } ?: return@withContext Result.failure(IllegalArgumentException("Could not read selected video."))

                if (rawBytes.size < 32) {
                    return@withContext Result.failure(IllegalArgumentException("Selected video file appears empty."))
                }

                retriever.setDataSource(appContext, uri)
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val durationSec = (durationMs / 1000L).coerceIn(0L, 7200L)
                val metaW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 720
                val metaH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 960
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0

                val (widthPx, heightPx) = if (rotation == 90 || rotation == 270) {
                    metaH to metaW
                } else {
                    metaW to metaH
                }
                val safeW = widthPx.coerceIn(16, 4096)
                val safeH = heightPx.coerceIn(16, 4096)
                val ratio = (safeW.toDouble() / safeH.toDouble()).coerceIn(0.55, 1.85)

                val initialFrame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                val posterFrame = if (initialFrame == null || (durationMs >= 1500L && isMostlyDarkFrame(initialFrame))) {
                    val sampleTimeUs = minOf(durationMs * 500L, 1_500_000L).coerceAtLeast(500_000L)
                    val sampled = retriever.getFrameAtTime(sampleTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (sampled != null) {
                        initialFrame?.recycle()
                        sampled
                    } else {
                        initialFrame
                    }
                } else {
                    initialFrame
                }
                val thumbB64 = if (posterFrame != null) {
                    val thumbBmp = scaleDown(posterFrame, MAX_THUMB_EDGE)
                    val thumbBytes = compressUnderLimit(thumbBmp, maxBytes = 90_000, startQuality = 78, minQuality = 40)
                    if (thumbBmp !== posterFrame) thumbBmp.recycle()
                    posterFrame.recycle()
                    Base64.encodeToString(thumbBytes, Base64.NO_WRAP)
                } else ""

                val videoHash = CopyrightDetector.sha256Hex(rawBytes)
                val videoB64 = Base64.encodeToString(rawBytes, Base64.NO_WRAP)
                if (videoB64.length > MAX_FULL_BASE64_LEN) {
                    return@withContext Result.failure(
                        IllegalArgumentException(
                            "Video is too large for direct cloud upload. Pick a shorter clip or use Video URL."
                        )
                    )
                }

                Result.success(
                    EncodedUploadMedia(
                        thumbnailBase64 = if (thumbB64.length <= MAX_THUMB_BASE64_LEN) thumbB64 else "",
                        fullBase64 = videoB64,
                        widthPx = safeW,
                        heightPx = safeH,
                        aspectRatio = ratio,
                        mimeType = "video/mp4",
                        durationSec = durationSec,
                        mediaHash = videoHash,
                        perceptualHash = ""
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }
        }

    suspend fun writeTempVideoForPlayback(
        context: Context,
        artworkId: String,
        videoBase64: String
    ): File? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "video_cache").apply { mkdirs() }
            val file = File(dir, "${artworkId.take(40)}.mp4")
            if (!file.exists() || file.length() == 0L) {
                val bytes = Base64.decode(videoBase64, Base64.NO_WRAP)
                FileOutputStream(file).use { it.write(bytes) }
            }
            file
        } catch (_: Exception) {
            null
        }
    }

    private fun readExifOrientation(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxEdge: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) return null

        var inSampleSize = 1
        val largest = max(srcW, srcH)
        while (largest / inSampleSize > maxEdge * 2) {
            inSampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        val sampled = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val resized = scaleDown(sampled, maxEdge)
        if (resized !== sampled) sampled.recycle()
        return resized
    }

    private fun scaleDown(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxEdge) return bitmap
        val scale = maxEdge.toFloat() / largest.toFloat()
        val targetW = (bitmap.width * scale).roundToInt().coerceAtLeast(16)
        val targetH = (bitmap.height * scale).roundToInt().coerceAtLeast(16)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun rotateBitmapIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun compressUnderLimit(
        bitmap: Bitmap,
        maxBytes: Int,
        startQuality: Int,
        minQuality: Int
    ): ByteArray {
        var quality = startQuality
        val baos = ByteArrayOutputStream()
        do {
            baos.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            quality -= 8
        } while (baos.size() > maxBytes && quality >= minQuality)
        return baos.toByteArray()
    }

    private fun isMostlyDarkFrame(bitmap: Bitmap): Boolean {
        return try {
            val w = bitmap.width.coerceAtLeast(1)
            val h = bitmap.height.coerceAtLeast(1)
            var sumLuma = 0L
            var samples = 0
            for (yi in 1..4) {
                for (xi in 1..4) {
                    val px = bitmap.getPixel((w * xi) / 5, (h * yi) / 5)
                    val r = (px shr 16) and 0xFF
                    val g = (px shr 8) and 0xFF
                    val b = px and 0xFF
                    sumLuma += (r * 3 + g * 6 + b) / 10
                    samples++
                }
            }
            samples > 0 && (sumLuma / samples) < 12L
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Fetches and downscales a remote HTTPS image URL into a compact JPEG Base64 thumbnail
     * for visual 18+ safety scanning when the user publishes by Image URL.
     */
    suspend fun fetchUrlThumbnailBase64(imageUrl: String): String? = withContext(Dispatchers.IO) {
        val clean = imageUrl.trim()
        if (!clean.startsWith("https://") && !clean.startsWith("http://")) return@withContext null
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(clean).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 6_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "ArtspaceApp/1.0")
            }
            if (connection.responseCode !in 200..299) return@withContext null
            val bytes = connection.inputStream.use { stream ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = stream.read(buf)
                    if (read == -1) break
                    total += read
                    if (total > 3 * 1024 * 1024) break
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
            if (bytes.isEmpty()) return@withContext null

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) return@withContext null

            var inSampleSize = 1
            val largest = max(srcW, srcH)
            while (largest / inSampleSize > 768) {
                inSampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                ?: return@withContext null
            val scaled = scaleDown(decoded, 384)
            if (scaled !== decoded) decoded.recycle()
            val jpegBytes = compressUnderLimit(scaled, maxBytes = 85_000, startQuality = 76, minQuality = 38)
            scaled.recycle()
            Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        } catch (_: Throwable) {
            null
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Resolves downloadable JPEG bytes for showcase drawables, inline Firestore media, or HTTPS URLs.
     */
    suspend fun resolveArtworkBytes(
        context: Context,
        artwork: ArtworkItem,
        fullMediaBase64: String?
    ): ByteArray? = withContext(Dispatchers.IO) {
        try {
            when {
                artwork.localDrawableRes != null -> {
                    val bmp = BitmapFactory.decodeResource(context.resources, artwork.localDrawableRes)
                        ?: return@withContext null
                    val out = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    bmp.recycle()
                    out.toByteArray()
                }
                !fullMediaBase64.isNullOrBlank() -> {
                    Base64.decode(fullMediaBase64, Base64.NO_WRAP)
                }
                artwork.thumbnailBase64.isNotBlank() -> {
                    Base64.decode(artwork.thumbnailBase64, Base64.NO_WRAP)
                }
                artwork.imageUrl.startsWith("https://") || artwork.imageUrl.startsWith("http://") -> {
                    val connection = (URL(artwork.imageUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10_000
                        readTimeout = 20_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "ArtspaceApp/1.0")
                    }
                    try {
                        connection.inputStream.use { it.readBytes() }
                    } finally {
                        connection.disconnect()
                    }
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveArtworkToGallery(
        context: Context,
        artwork: ArtworkItem,
        fullMediaBase64: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val isVideo = artwork.isVideo
            val remoteVideoUrl = if (isVideo && fullMediaBase64.isNullOrBlank() &&
                (artwork.videoUrl.startsWith("https://") || artwork.videoUrl.startsWith("http://"))
            ) {
                artwork.videoUrl
            } else null

            val rawBytes: ByteArray? = when {
                remoteVideoUrl != null -> null
                isVideo -> if (!fullMediaBase64.isNullOrBlank()) Base64.decode(fullMediaBase64, Base64.NO_WRAP) else null
                else -> resolveArtworkBytes(context, artwork, fullMediaBase64)
            }
            if (remoteVideoUrl == null && rawBytes == null) {
                return@withContext Result.failure(
                    IllegalStateException(if (isVideo) "Video could not be loaded." else "Artwork image could not be loaded.")
                )
            }

            val savedAtMs = System.currentTimeMillis()
            val outputBytes: ByteArray? = when {
                remoteVideoUrl != null -> null
                isVideo -> rawBytes
                else -> ArtspaceDownloadProvenance.stampAndEmbedProvenance(
                    context = context,
                    sourceBytes = rawBytes!!,
                    artwork = artwork,
                    downloadedAtMs = savedAtMs
                )
            }

            val mimeType = if (isVideo) {
                artwork.mimeType.takeIf { it.startsWith("video/") } ?: "video/mp4"
            } else {
                "image/jpeg"
            }
            val albumName = ArtspaceDownloadProvenance.ALBUM_FOLDER_NAME
            val fileName = ArtspaceDownloadProvenance.buildArtspaceFileName(
                title = artwork.title,
                isVideo = isVideo,
                timestampMs = savedAtMs
            )

            fun writePayload(out: java.io.OutputStream) {
                if (remoteVideoUrl != null) {
                    val connection = (URL(remoteVideoUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000
                        readTimeout = 60_000
                        instanceFollowRedirects = true
                    }
                    try {
                        connection.inputStream.use { input ->
                            input.copyTo(out, bufferSize = 32 * 1024)
                        }
                    } finally {
                        connection.disconnect()
                    }
                } else {
                    out.write(outputBytes!!)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val collectionUri = if (isVideo) {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
                val relativeFolder = if (isVideo) {
                    "${Environment.DIRECTORY_MOVIES}/$albumName"
                } else {
                    "${Environment.DIRECTORY_PICTURES}/$albumName"
                }

                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativeFolder)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                    if (!isVideo) {
                        put(
                            MediaStore.Images.Media.DESCRIPTION,
                            ArtspaceDownloadProvenance.buildGalleryDescription(artwork)
                        )
                    }
                }

                val resolver = context.contentResolver
                val uri = resolver.insert(collectionUri, values)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to save file to gallery."))

                try {
                    resolver.openOutputStream(uri)?.use { stream ->
                        writePayload(stream)
                    } ?: throw IllegalStateException("Unable to open gallery output stream.")

                    val doneValues = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    resolver.update(uri, doneValues, null, null)
                } catch (writeErr: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw writeErr
                }
            } else {
                @Suppress("DEPRECATION")
                val baseDir = Environment.getExternalStoragePublicDirectory(
                    if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
                )
                val artspaceDir = File(baseDir, albumName)
                if (!artspaceDir.exists() && !artspaceDir.mkdirs()) {
                    return@withContext Result.failure(IllegalStateException("Unable to create $albumName gallery folder."))
                }
                val outFile = File(artspaceDir, fileName)
                FileOutputStream(outFile).use { writePayload(it) }
                MediaScannerConnection.scanFile(
                    context.applicationContext,
                    arrayOf(outFile.absolutePath),
                    arrayOf(mimeType),
                    null
                )
            }

            Result.success("Saved successfully")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Shares ONLY a web link to the Artspace website for the given post.
     * Raw image/video bytes and direct media URLs are intentionally never attached.
     */
    suspend fun shareArtwork(
        context: Context,
        artwork: ArtworkItem
    ): Result<Unit> = withContext(Dispatchers.Main) {
        try {
            val shareUrl = ShareLinkHelper.buildPostWebUrl(artwork)
            val shareMessage = ShareLinkHelper.buildShareMessage(artwork)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "\"${artwork.title}\" on Artspace")
                putExtra(Intent.EXTRA_TEXT, shareMessage)
            }
            val chooser = Intent.createChooser(shareIntent, "Share post link").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(Intent.EXTRA_TITLE, shareUrl)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

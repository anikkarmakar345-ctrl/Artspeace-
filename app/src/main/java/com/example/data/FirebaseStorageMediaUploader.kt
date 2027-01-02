package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.UploadTask
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class StorageMediaMetadata(
    val displayName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val widthPx: Int,
    val heightPx: Int,
    val aspectRatio: Double,
    val durationSec: Long,
    val mediaHash: String,
    val perceptualHash: String,
    val scanThumbnailBase64: String? = null,
    val posterJpegBytes: ByteArray? = null
)

data class StorageUploadResult(
    val downloadUrl: String,
    val storagePath: String,
    val mimeType: String,
    val fileSizeBytes: Long
)

data class UploadProgressInfo(
    val bytesTransferred: Long,
    val totalBytes: Long
) {
    val fraction: Float
        get() = if (totalBytes > 0L) {
            (bytesTransferred.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

/**
 * Streams photos and large videos (up to 10 GB) directly from Android content URIs
 * into Firebase Cloud Storage (`artworks/{userId}/{artworkId}/{fileName}`), without
 * storing media blobs inside Cloud Firestore.
 */
object FirebaseStorageMediaUploader {
    const val MAX_IMAGE_UPLOAD_BYTES: Long = 25L * 1024L * 1024L // 25 MB
    const val MAX_VIDEO_UPLOAD_BYTES: Long = 10L * 1024L * 1024L * 1024L // 10 GB

    private const val HASH_SAMPLE_LIMIT_BYTES: Long = 8L * 1024L * 1024L // Stream hash cap for huge files

    private val storage by lazy { Firebase.storage }

    suspend fun extractImageMetadata(context: Context, uri: Uri): Result<StorageMediaMetadata> =
        withContext(Dispatchers.IO) {
            try {
                val appContext = context.applicationContext
                val displayName = queryDisplayName(appContext, uri) ?: "artwork.jpg"
                val sizeBytes = queryFileSize(appContext, uri)
                if (sizeBytes > MAX_IMAGE_UPLOAD_BYTES) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Image exceeds the 25 MB upload limit.")
                    )
                }

                val rawMime = appContext.contentResolver.getType(uri)?.lowercase().orEmpty()
                val mimeType = when {
                    rawMime == "image/png" || displayName.endsWith(".png", true) -> "image/png"
                    rawMime == "image/webp" || displayName.endsWith(".webp", true) -> "image/webp"
                    else -> "image/jpeg"
                }

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val width = bounds.outWidth.coerceAtLeast(16)
                val height = bounds.outHeight.coerceAtLeast(16)
                val ratio = (width.toDouble() / height.toDouble()).coerceIn(0.45, 2.5)

                val scanThumbB64 = buildCompactScanThumbnail(appContext, uri, width, height)
                val sha256 = computeSampledSha256(appContext, uri)

                Result.success(
                    StorageMediaMetadata(
                        displayName = displayName,
                        mimeType = mimeType,
                        fileSizeBytes = sizeBytes.coerceAtLeast(0L),
                        widthPx = width,
                        heightPx = height,
                        aspectRatio = ratio,
                        durationSec = 0L,
                        mediaHash = sha256,
                        perceptualHash = "",
                        scanThumbnailBase64 = scanThumbB64
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalArgumentException("Could not read selected image metadata.", e))
            }
        }

    suspend fun extractVideoMetadata(context: Context, uri: Uri): Result<StorageMediaMetadata> =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                val appContext = context.applicationContext
                val displayName = queryDisplayName(appContext, uri) ?: "video.mp4"
                val sizeBytes = queryFileSize(appContext, uri)
                if (sizeBytes > MAX_VIDEO_UPLOAD_BYTES) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Video exceeds the 10 GB upload limit.")
                    )
                }

                val rawMime = appContext.contentResolver.getType(uri)?.lowercase().orEmpty()
                val mimeType = when {
                    rawMime in setOf("video/mp4", "video/quicktime", "video/webm", "video/x-matroska", "video/3gpp", "video/x-msvideo") -> rawMime
                    displayName.endsWith(".mov", true) -> "video/quicktime"
                    displayName.endsWith(".webm", true) -> "video/webm"
                    displayName.endsWith(".mkv", true) -> "video/x-matroska"
                    displayName.endsWith(".3gp", true) -> "video/3gpp"
                    displayName.endsWith(".avi", true) -> "video/x-msvideo"
                    else -> "video/mp4"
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
                val safeW = widthPx.coerceAtLeast(16)
                val safeH = heightPx.coerceAtLeast(16)
                val ratio = (safeW.toDouble() / safeH.toDouble()).coerceIn(0.45, 2.5)

                val posterFrame = try {
                    val sampleUs = if (durationMs >= 1500L) minOf(durationMs * 500L, 1_500_000L) else 0L
                    retriever.getFrameAtTime(sampleUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } catch (_: Exception) {
                    null
                }

                val posterBytes = posterFrame?.let { bmp ->
                    try {
                        compressBitmapToJpeg(bmp, maxEdge = 960, quality = 82)
                    } finally {
                        bmp.recycle()
                    }
                }
                val scanThumbB64 = posterBytes?.let { bytes ->
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.let { small ->
                        try {
                            val tinyBytes = compressBitmapToJpeg(small, maxEdge = 420, quality = 65)
                            Base64.encodeToString(tinyBytes, Base64.NO_WRAP)
                        } finally {
                            small.recycle()
                        }
                    }
                }

                val sha256 = computeSampledSha256(appContext, uri)

                Result.success(
                    StorageMediaMetadata(
                        displayName = displayName,
                        mimeType = mimeType,
                        fileSizeBytes = sizeBytes.coerceAtLeast(0L),
                        widthPx = safeW,
                        heightPx = safeH,
                        aspectRatio = ratio,
                        durationSec = durationSec,
                        mediaHash = sha256,
                        perceptualHash = "",
                        scanThumbnailBase64 = scanThumbB64,
                        posterJpegBytes = posterBytes
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalArgumentException("Could not read selected video metadata.", e))
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }
        }

    suspend fun uploadFile(
        userId: String,
        artworkId: String,
        fileName: String,
        uri: Uri,
        mimeType: String,
        knownSizeBytes: Long,
        onTaskCreated: (UploadTask) -> Unit = {},
        onProgress: (UploadProgressInfo) -> Unit = {}
    ): Result<StorageUploadResult> = try {
        val safeName = sanitizeFileName(fileName)
        val path = "artworks/$userId/$artworkId/$safeName"
        val ref = storage.reference.child(path)
        val metadata = StorageMetadata.Builder()
            .setContentType(mimeType)
            .build()

        val task = ref.putFile(uri, metadata)
        onTaskCreated(task)

        awaitUploadTask(task) { transferred, total ->
            val effectiveTotal = if (total > 0L) total else knownSizeBytes
            onProgress(UploadProgressInfo(transferred, effectiveTotal))
        }

        val downloadUrl = ref.downloadUrl.await().toString()
        Result.success(
            StorageUploadResult(
                downloadUrl = downloadUrl,
                storagePath = path,
                mimeType = mimeType,
                fileSizeBytes = knownSizeBytes.coerceAtLeast(0L)
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun uploadBytes(
        userId: String,
        artworkId: String,
        fileName: String,
        bytes: ByteArray,
        mimeType: String,
        onTaskCreated: (UploadTask) -> Unit = {},
        onProgress: (UploadProgressInfo) -> Unit = {}
    ): Result<StorageUploadResult> = try {
        val safeName = sanitizeFileName(fileName)
        val path = "artworks/$userId/$artworkId/$safeName"
        val ref = storage.reference.child(path)
        val metadata = StorageMetadata.Builder()
            .setContentType(mimeType)
            .build()

        val task = ref.putBytes(bytes, metadata)
        onTaskCreated(task)

        awaitUploadTask(task) { transferred, total ->
            onProgress(UploadProgressInfo(transferred, if (total > 0L) total else bytes.size.toLong()))
        }

        val downloadUrl = ref.downloadUrl.await().toString()
        Result.success(
            StorageUploadResult(
                downloadUrl = downloadUrl,
                storagePath = path,
                mimeType = mimeType,
                fileSizeBytes = bytes.size.toLong()
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deletePaths(paths: List<String>) {
        paths.filter { it.isNotBlank() }.distinct().forEach { path ->
            try {
                storage.reference.child(path).delete().await()
            } catch (_: Exception) {
                // Best-effort cleanup for deleted or cancelled uploads
            }
        }
    }

    fun fileExtensionForMime(mimeType: String, isVideo: Boolean): String = when (mimeType.lowercase()) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/jpeg", "image/jpg" -> "jpg"
        "video/quicktime" -> "mov"
        "video/webm" -> "webm"
        "video/x-matroska" -> "mkv"
        "video/3gpp" -> "3gp"
        "video/x-msvideo" -> "avi"
        "video/mp4" -> "mp4"
        else -> if (isVideo) "mp4" else "jpg"
    }

    fun friendlyErrorMessage(error: Throwable, fallback: String = "Upload failed. Please try again."): String {
        if (error is StorageException) {
            return when (error.errorCode) {
                StorageException.ERROR_BUCKET_NOT_FOUND ->
                    "Firebase Cloud Storage bucket isn't enabled yet. Enable Storage in the Firebase Console, then retry."
                StorageException.ERROR_PROJECT_NOT_FOUND ->
                    "Firebase project configuration not found. Check google-services.json."
                StorageException.ERROR_NOT_AUTHENTICATED ->
                    "Please sign in with Google before uploading."
                StorageException.ERROR_NOT_AUTHORIZED ->
                    "Storage permission denied. Deploy storage.rules in Firebase Console and try again."
                StorageException.ERROR_QUOTA_EXCEEDED ->
                    "Firebase Storage quota exceeded."
                StorageException.ERROR_RETRY_LIMIT_EXCEEDED ->
                    "Upload timed out on a slow connection. Check your network and tap Retry."
                StorageException.ERROR_CANCELED ->
                    "Upload cancelled."
                else -> error.localizedMessage ?: fallback
            }
        }
        val msg = error.message.orEmpty()
        if (msg.contains("404") && msg.contains("bucket", ignoreCase = true)) {
            return "Firebase Cloud Storage isn't enabled yet. Enable Storage in Firebase Console, then retry."
        }
        return msg.ifBlank { fallback }
    }

    private suspend fun awaitUploadTask(
        task: UploadTask,
        onProgress: (Long, Long) -> Unit
    ) {
        suspendCancellableCoroutine<Unit> { cont ->
            task.addOnProgressListener { snapshot ->
                onProgress(snapshot.bytesTransferred, snapshot.totalByteCount)
            }
            task.addOnSuccessListener {
                if (cont.isActive) cont.resume(Unit)
            }
            task.addOnFailureListener { exception ->
                if (cont.isActive) cont.resumeWithException(exception)
            }
            task.addOnCanceledListener {
                if (cont.isActive) cont.cancel(CancellationException("Upload cancelled by user."))
            }
            cont.invokeOnCancellation {
                if (task.isInProgress || task.isPaused) {
                    task.cancel()
                }
            }
        }
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_.\\-]"), "_")
            .trim('_')
            .take(120)
        return cleaned.ifEmpty { "media.bin" }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && !c.isNull(idx)) c.getString(idx) else null
            } else null
        }
    } catch (_: Exception) {
        null
    }

    private fun queryFileSize(context: Context, uri: Uri): Long {
        var size = 0L
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !c.isNull(idx)) size = c.getLong(idx)
                }
            }
        } catch (_: Exception) {
        }
        if (size <= 0L) {
            try {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length > 0L) size = afd.length
                }
            } catch (_: Exception) {
            }
        }
        return size
    }

    private fun buildCompactScanThumbnail(context: Context, uri: Uri, srcW: Int, srcH: Int): String? = try {
        val maxSrc = maxOf(srcW, srcH)
        var sample = 1
        while (maxSrc / sample > 960) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: return null
        try {
            val bytes = compressBitmapToJpeg(decoded, maxEdge = 420, quality = 65)
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } finally {
            decoded.recycle()
        }
    } catch (_: Exception) {
        null
    }

    private fun compressBitmapToJpeg(bitmap: Bitmap, maxEdge: Int, quality: Int): ByteArray {
        val scale = minOf(1f, maxEdge.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat())
        val target = if (scale < 0.99f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(16),
                (bitmap.height * scale).toInt().coerceAtLeast(16),
                true
            )
        } else {
            bitmap
        }
        return try {
            val out = ByteArrayOutputStream()
            target.compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        } finally {
            if (target !== bitmap) target.recycle()
        }
    }

    private fun computeSampledSha256(context: Context, uri: Uri): String = try {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        var hashed = 0L
        context.contentResolver.openInputStream(uri)?.use { stream ->
            while (hashed < HASH_SAMPLE_LIMIT_BYTES) {
                val read = stream.read(buffer)
                if (read <= 0) break
                val take = minOf(read.toLong(), HASH_SAMPLE_LIMIT_BYTES - hashed).toInt()
                digest.update(buffer, 0, take)
                hashed += take
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    } catch (_: Exception) {
        ""
    }
}

package com.example.data

import android.content.Context
import android.media.ExifInterface
import com.example.BuildConfig
import com.example.model.ArtworkItem
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Ensures every file downloaded from Artspace is saved cleanly into the "Artspace" gallery
 * folder with zero visible watermark and intact original pixels, while embedding invisible
 * EXIF provenance metadata (JPEG) to identify the file as downloaded from Artspace.
 */
object ArtspaceDownloadProvenance {

    const val ALBUM_FOLDER_NAME: String = "Artspace"
    private const val APP_NAME = "Artspace"

    /**
     * Generates a clearly branded filename starting with `Artspace_` so downloaded files
     * stay organized inside the Gallery's Artspace folder.
     */
    fun buildArtspaceFileName(
        title: String,
        isVideo: Boolean,
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        val safeTitle = title
            .replace(Regex("[^a-zA-Z0-9_\\- ]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .trim('_')
            .ifBlank { "Artwork" }
            .take(36)
        val ext = if (isVideo) "mp4" else "jpg"
        return "${APP_NAME}_${safeTitle}_${timestampMs}.$ext"
    }

    /**
     * Human-readable description stored in MediaStore metadata for the Gallery "Details" view.
     */
    fun buildGalleryDescription(artwork: ArtworkItem): String {
        val creator = safeCreatorLabel(artwork)
        val title = sanitizeAscii(artwork.title).ifBlank { "Artwork" }.take(80)
        return "Downloaded from $APP_NAME app · \"$title\" by $creator"
    }

    /**
     * Preserves the exact original image pixels with NO visible watermark and embeds invisible
     * Artspace EXIF metadata when supported by the image container.
     */
    fun stampAndEmbedProvenance(
        context: Context,
        sourceBytes: ByteArray,
        artwork: ArtworkItem,
        downloadedAtMs: Long = System.currentTimeMillis()
    ): ByteArray {
        return writeExifProvenance(
            cacheDir = context.cacheDir,
            jpegBytes = sourceBytes,
            artwork = artwork,
            downloadedAtMs = downloadedAtMs
        )
    }

    /**
     * Builds the compact JSON provenance record embedded in `ExifInterface.TAG_USER_COMMENT`.
     */
    fun buildProvenanceJson(
        artwork: ArtworkItem,
        imageSha256: String,
        downloadedAtMs: Long = System.currentTimeMillis()
    ): JSONObject {
        val creator = safeCreatorLabel(artwork)
        val title = sanitizeAscii(artwork.title).ifBlank { "Artwork" }.take(64)
        val category = sanitizeAscii(artwork.category).take(32)
        val downloadedAtIso = formatUtcIso(downloadedAtMs)
        val sourceUrl = ShareLinkHelper.buildPostWebUrl(artwork)
        val proofHash = sha256Hex("$APP_NAME|${artwork.id}|$creator|$downloadedAtIso|$imageSha256")

        return JSONObject().apply {
            put("app", APP_NAME)
            put("pkg", BuildConfig.APPLICATION_ID)
            put("postId", sanitizeAscii(artwork.id).take(80))
            put("title", title)
            put("creator", creator)
            if (category.isNotBlank()) put("category", category)
            put("savedAt", downloadedAtIso)
            put("url", sourceUrl)
            put("proof", proofHash)
        }
    }

    /**
     * Embeds invisible Artspace origin metadata into JPEG bytes via Android's built-in `ExifInterface`
     * without re-encoding or altering a single pixel of the image.
     */
    fun writeExifProvenance(
        cacheDir: File,
        jpegBytes: ByteArray,
        artwork: ArtworkItem,
        downloadedAtMs: Long = System.currentTimeMillis()
    ): ByteArray {
        val tempFile = File.createTempFile("artspace_dl_", ".jpg", cacheDir)
        return try {
            tempFile.writeBytes(jpegBytes)
            val creator = safeCreatorLabel(artwork)
            val title = sanitizeAscii(artwork.title).ifBlank { "Artwork" }.take(80)
            val sourceUrl = ShareLinkHelper.buildPostWebUrl(artwork)
            val imageHash = sha256Hex(jpegBytes)
            val provenanceJson = buildProvenanceJson(artwork, imageHash, downloadedAtMs)
            val exifDate = formatExifDate(downloadedAtMs)

            val exif = ExifInterface(tempFile.absolutePath)
            exif.setAttribute(ExifInterface.TAG_MAKE, "$APP_NAME App")
            exif.setAttribute(ExifInterface.TAG_MODEL, "Verified $APP_NAME Download")
            exif.setAttribute(ExifInterface.TAG_SOFTWARE, "$APP_NAME App (${BuildConfig.APPLICATION_ID})")
            exif.setAttribute(ExifInterface.TAG_ARTIST, creator)
            exif.setAttribute(
                ExifInterface.TAG_COPYRIGHT,
                "Downloaded from $APP_NAME App | $sourceUrl"
            )
            exif.setAttribute(
                ExifInterface.TAG_IMAGE_DESCRIPTION,
                "$APP_NAME | \"$title\" by $creator | $sourceUrl"
            )
            exif.setAttribute(ExifInterface.TAG_DATETIME, exifDate)
            exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, exifDate)
            exif.setAttribute(ExifInterface.TAG_USER_COMMENT, provenanceJson.toString())
            exif.saveAttributes()

            tempFile.readBytes()
        } catch (_: Exception) {
            jpegBytes
        } finally {
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    /**
     * Reads and parses the embedded Artspace provenance record from a downloaded image file.
     */
    fun readProvenance(file: File): JSONObject? = runCatching {
        val exif = ExifInterface(file.absolutePath)
        val raw = exif.getAttribute(ExifInterface.TAG_USER_COMMENT)?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val json = JSONObject(raw)
        if (json.optString("app") == APP_NAME && json.optString("proof").length == 64) json else null
    }.getOrNull()

    private fun safeCreatorLabel(artwork: ArtworkItem): String =
        sanitizeAscii(artwork.creatorUsername).ifBlank { "Artspace Creator" }.take(48)

    private fun sanitizeAscii(raw: String): String =
        raw.replace(Regex("[^\\x20-\\x7E]"), "").trim()

    private fun formatUtcIso(timestampMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(timestampMs))
    }

    private fun formatExifDate(timestampMs: Long): String {
        val sdf = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
        sdf.timeZone = TimeZone.getDefault()
        return sdf.format(Date(timestampMs))
    }

    internal fun sha256Hex(input: String): String = sha256Hex(input.toByteArray(Charsets.UTF_8))

    internal fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}

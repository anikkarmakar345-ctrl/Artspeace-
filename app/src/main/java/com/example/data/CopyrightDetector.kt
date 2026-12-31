package com.example.data

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.example.model.ArtworkItem
import java.security.MessageDigest

/**
 * Result when an attempted upload matches an existing piece by another creator.
 */
data class CopyrightMatch(
    val artwork: ArtworkItem,
    val matchType: String
)

/**
 * UI state driving the 3-warning copyright dialog and 4th-strike account deletion modal.
 */
data class CopyrightWarningState(
    val strikeNumber: Int,
    val matchedTitle: String,
    val matchedCreator: String,
    val matchType: String,
    val accountDeleted: Boolean
)

/**
 * Real content-fingerprinting helper for detecting copied re-uploads:
 *  - Normalized URL matching (strips fragments, trailing slashes, tracking params)
 *  - Exact SHA-256 hash of encoded image/video bytes or normalized URL
 *  - 64-bit Perceptual Difference Hash (dHash) for resized/re-saved images
 */
object CopyrightDetector {
    const val MAX_WARNINGS = 3
    private const val MAX_DHASH_HAMMING_DISTANCE = 6

    private val TRACKING_PARAMS = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "fbclid", "gclid", "igshid", "ref"
    )

    fun normalizeMediaUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return try {
            val uri = Uri.parse(trimmed)
            val scheme = uri.scheme?.lowercase().orEmpty()
            val host = uri.host?.lowercase().orEmpty()
            if (scheme.isEmpty() || host.isEmpty()) {
                return trimmed.lowercase().trimEnd('/')
            }
            val path = uri.encodedPath?.trimEnd('/').orEmpty()
            val keptParams = uri.queryParameterNames
                .filterNot { it.lowercase() in TRACKING_PARAMS }
                .sorted()
                .mapNotNull { key ->
                    val value = uri.getQueryParameter(key)
                    if (value != null) "$key=$value" else key
                }
            buildString {
                append(scheme)
                append("://")
                append(host)
                if (uri.port != -1 && !(scheme == "https" && uri.port == 443) && !(scheme == "http" && uri.port == 80)) {
                    append(":")
                    append(uri.port)
                }
                append(path)
                if (keptParams.isNotEmpty()) {
                    append("?")
                    append(keptParams.joinToString("&"))
                }
            }
        } catch (_: Exception) {
            trimmed.lowercase().substringBefore('#').trimEnd('/')
        }
    }

    fun sha256Hex(bytes: ByteArray): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            digest.joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            ""
        }
    }

    fun sha256Hex(text: String): String {
        if (text.isBlank()) return ""
        return sha256Hex(text.toByteArray(Charsets.UTF_8))
    }

    /**
     * Computes a 64-bit horizontal difference hash (dHash) returned as a 16-char hex string.
     * Robust against JPEG recompression, resizing, and mild brightness changes.
     */
    fun computeDHash64(bitmap: Bitmap): String {
        val scaled = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
        return try {
            var hash = 0UL
            var bit = 0
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    val left = luminance(scaled.getPixel(x, y))
                    val right = luminance(scaled.getPixel(x + 1, y))
                    if (left > right) {
                        hash = hash or (1UL shl bit)
                    }
                    bit++
                }
            }
            "%016x".format(hash.toLong())
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }
    }

    private fun luminance(color: Int): Int {
        val r = Color.red(color)
        val g = Color.green(color)
        val b = Color.blue(color)
        return (r * 299 + g * 587 + b * 114) / 1000
    }

    fun hammingDistanceHex64(a: String, b: String): Int {
        if (a.length != 16 || b.length != 16) return Int.MAX_VALUE
        return try {
            val valA = a.toULong(16)
            val valB = b.toULong(16)
            (valA xor valB).countOneBits()
        } catch (_: Exception) {
            Int.MAX_VALUE
        }
    }

    /**
     * Checks an attempted upload against existing posts belonging to OTHER creators.
     */
    fun findMatch(
        currentUserId: String,
        candidateImageUrl: String,
        candidateVideoUrl: String,
        candidateMediaHash: String,
        candidatePerceptualHash: String,
        existingArtworks: List<ArtworkItem>
    ): CopyrightMatch? {
        val normImageUrl = normalizeMediaUrl(candidateImageUrl)
        val normVideoUrl = normalizeMediaUrl(candidateVideoUrl)

        for (existing in existingArtworks) {
            // Never trigger a copyright claim against the user's own original work
            if (existing.creatorId == currentUserId) continue

            // 1. Direct normalized URL match (covers all curated posts & external URL uploads)
            if (normImageUrl.isNotEmpty() && existing.imageUrl.isNotBlank()) {
                if (normalizeMediaUrl(existing.imageUrl) == normImageUrl) {
                    return CopyrightMatch(existing, "Matching image URL")
                }
            }
            if (normVideoUrl.isNotEmpty() && existing.videoUrl.isNotBlank()) {
                if (normalizeMediaUrl(existing.videoUrl) == normVideoUrl) {
                    return CopyrightMatch(existing, "Matching video URL")
                }
            }

            // 2. Exact content SHA-256 fingerprint match
            if (candidateMediaHash.isNotBlank() && existing.mediaHash.isNotBlank()) {
                if (existing.mediaHash.equals(candidateMediaHash, ignoreCase = true)) {
                    return CopyrightMatch(existing, "Exact duplicate file")
                }
            }

            // 3. Perceptual visual similarity match for re-saved / resized photos
            if (candidatePerceptualHash.length == 16 && existing.perceptualHash.length == 16) {
                val dist = hammingDistanceHex64(candidatePerceptualHash, existing.perceptualHash)
                if (dist <= MAX_DHASH_HAMMING_DISTANCE) {
                    return CopyrightMatch(existing, "Visually identical image")
                }
            }
        }
        return null
    }
}

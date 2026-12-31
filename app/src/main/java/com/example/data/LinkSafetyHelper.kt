package com.example.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.net.URI

/**
 * Validates, normalizes, formats, and safely opens external website URLs.
 * Strictly restricts links to http:// and https:// schemes.
 */
object LinkSafetyHelper {
    const val MAX_URL_LENGTH = 400
    const val MAX_PROFILE_LINKS = 5

    private val HOST_REGEX = Regex("^[a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?(\\.[a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)+$")

    /**
     * Normalizes user-entered website text into a safe http(s) URL, or returns ""
     * if empty, or null if malformed / disallowed scheme.
     */
    fun normalizeExternalUrlOrNull(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.length > MAX_URL_LENGTH || trimmed.any { it.isWhitespace() }) return null

        val lower = trimmed.lowercase()
        val hasScheme = lower.contains("://")
        val candidate = when {
            lower.startsWith("https://") || lower.startsWith("http://") -> trimmed
            hasScheme -> return null // Reject javascript:, file:, intent:, content:, etc.
            lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("mailto:") -> return null
            else -> "https://$trimmed"
        }

        if (candidate.length > MAX_URL_LENGTH) return null

        return try {
            val uri = URI(candidate)
            val scheme = uri.scheme?.lowercase() ?: return null
            if (scheme != "http" && scheme != "https") return null
            val host = uri.host?.lowercase() ?: return null
            if (!HOST_REGEX.matches(host)) return null
            candidate
        } catch (_: Exception) {
            null
        }
    }

    fun isValidOptionalUrl(raw: String): Boolean = normalizeExternalUrlOrNull(raw) != null

    fun sanitizeStoredLinks(links: List<String>): List<String> =
        links.mapNotNull { raw ->
            normalizeExternalUrlOrNull(raw)?.takeIf { it.isNotEmpty() }
        }.distinct().take(MAX_PROFILE_LINKS)

    fun extractDisplayDomain(url: String): String {
        val normalized = normalizeExternalUrlOrNull(url)?.takeIf { it.isNotEmpty() } ?: return url.take(36)
        return try {
            val host = URI(normalized).host?.lowercase().orEmpty()
            host.removePrefix("www.").ifBlank { normalized.take(36) }
        } catch (_: Exception) {
            normalized.removePrefix("https://").removePrefix("http://").substringBefore("/").take(36)
        }
    }

    fun openExternalUrl(context: Context, rawUrl: String): Boolean {
        val safeUrl = normalizeExternalUrlOrNull(rawUrl)?.takeIf { it.isNotEmpty() }
        if (safeUrl == null) {
            Toast.makeText(context, "Invalid website link.", Toast.LENGTH_SHORT).show()
            return false
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No browser found to open this link.", Toast.LENGTH_SHORT).show()
            false
        } catch (_: Exception) {
            Toast.makeText(context, "Could not open website link.", Toast.LENGTH_SHORT).show()
            false
        }
    }
}

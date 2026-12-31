package com.example.data

import android.content.Context
import androidx.core.content.edit
import java.security.MessageDigest

/**
 * UI state driving the 3-warning unflagged 18+ content dialog and permanent account ban modal.
 */
data class MatureWarningState(
    val strikeNumber: Int,
    val reason: String,
    val accountDeleted: Boolean,
    val artworkTitle: String = ""
)

/**
 * Helpers for unflagged 18+ upload strike tracking and privacy-preserving Google account bans
 * keyed strictly by lowercase SHA-256 email hash (never storing plaintext emails in Firestore).
 */
object MatureEnforcement {
    const val MAX_WARNINGS = 3
    private const val PREFS_NAME = "artspace_safety_bans"
    private const val KEY_BANNED_EMAIL_HASHES = "banned_email_hashes"

    fun hashEmail(email: String): String {
        val normalized = email.trim().lowercase()
        if (normalized.isEmpty()) return ""
        return try {
            val bytes = MessageDigest.getInstance("SHA-256")
                .digest(normalized.toByteArray(Charsets.UTF_8))
            bytes.joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            ""
        }
    }

    fun recordLocalBan(context: Context, email: String) {
        val hash = hashEmail(email)
        if (hash.isEmpty()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = (prefs.getStringSet(KEY_BANNED_EMAIL_HASHES, emptySet()) ?: emptySet()) + hash
        prefs.edit { putStringSet(KEY_BANNED_EMAIL_HASHES, updated) }
    }

    fun isLocallyBanned(context: Context, email: String): Boolean {
        val hash = hashEmail(email)
        if (hash.isEmpty()) return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return hash in (prefs.getStringSet(KEY_BANNED_EMAIL_HASHES, emptySet()) ?: emptySet())
    }
}

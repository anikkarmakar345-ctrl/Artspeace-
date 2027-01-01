package com.example.data

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray

/**
 * Per-user device store tracking artwork IDs and local reminder IDs that have already
 * generated an inbox notification / OS alert, preventing duplicate pushes on restart and
 * ensuring dismissed or 3-day-expired notifications are not re-inserted.
 */
class NotificationSeenStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun hasHandledArtwork(userId: String, artworkId: String): Boolean {
        if (userId.isBlank() || artworkId.isBlank()) return false
        return artworkId in loadList(keyArtworks(userId))
    }

    @Synchronized
    fun markArtworkHandled(userId: String, artworkId: String) {
        if (userId.isBlank() || artworkId.isBlank()) return
        appendBounded(keyArtworks(userId), artworkId, MAX_TRACKED_ITEMS)
    }

    @Synchronized
    fun hasImportedReminder(userId: String, reminderId: String): Boolean {
        if (userId.isBlank() || reminderId.isBlank()) return false
        return reminderId in loadList(keyReminders(userId))
    }

    @Synchronized
    fun markReminderImported(userId: String, reminderId: String) {
        if (userId.isBlank() || reminderId.isBlank()) return
        appendBounded(keyReminders(userId), reminderId, MAX_TRACKED_REMINDERS)
    }

    @Synchronized
    fun clearUser(userId: String) {
        if (userId.isBlank()) return
        prefs.edit {
            remove(keyArtworks(userId))
            remove(keyReminders(userId))
        }
    }

    private fun appendBounded(key: String, value: String, limit: Int) {
        val list = loadList(key).toMutableList()
        list.removeAll { it == value }
        list.add(value)
        val trimmed = if (list.size > limit) list.takeLast(limit) else list
        saveList(key, trimmed)
    }

    private fun loadList(key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "")
                    if (v.isNotBlank()) add(v)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveList(key: String, items: List<String>) {
        prefs.edit { putString(key, JSONArray(items).toString()) }
    }

    private fun keyArtworks(userId: String): String = "artworks_${sanitizeKey(userId)}"
    private fun keyReminders(userId: String): String = "reminders_${sanitizeKey(userId)}"
    private fun sanitizeKey(raw: String): String = raw.replace(Regex("[^a-zA-Z0-9_-]"), "_")

    companion object {
        private const val PREFS_NAME = "artspace_notification_seen"
        private const val MAX_TRACKED_ITEMS = 500
        private const val MAX_TRACKED_REMINDERS = 150
    }
}

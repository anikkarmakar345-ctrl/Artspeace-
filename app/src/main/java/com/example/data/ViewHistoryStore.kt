package com.example.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Lightweight device-local view history store tracking how often the user opens each post.
 * Powers weighted random Home feed refreshes so every post shuffles randomly while frequently
 * viewed posts appear more often.
 */
class ViewHistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _viewCounts = MutableStateFlow(loadCounts())
    val viewCounts: StateFlow<Map<String, Int>> = _viewCounts.asStateFlow()

    fun recordView(artworkId: String) {
        val cleanId = artworkId.trim()
        if (cleanId.isEmpty()) return
        val current = _viewCounts.value.toMutableMap()
        current[cleanId] = ((current[cleanId] ?: 0) + 1).coerceAtMost(MAX_COUNT_PER_POST)
        // Cap map size to keep SharedPreferences compact
        val trimmed = if (current.size > MAX_TRACKED_POSTS) {
            current.entries
                .sortedByDescending { it.value }
                .take(MAX_TRACKED_POSTS)
                .associate { it.key to it.value }
        } else {
            current
        }
        _viewCounts.value = trimmed
        saveCounts(trimmed)
    }

    private fun loadCounts(): Map<String, Int> {
        val raw = prefs.getString(KEY_VIEW_COUNTS, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = obj.optInt(key, 0)
                if (value > 0) result[key] = value
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun saveCounts(counts: Map<String, Int>) {
        val obj = JSONObject()
        counts.forEach { (id, count) ->
            obj.put(id, count)
        }
        prefs.edit { putString(KEY_VIEW_COUNTS, obj.toString()) }
    }

    companion object {
        private const val PREFS_NAME = "artspace_view_history"
        private const val KEY_VIEW_COUNTS = "post_view_counts"
        private const val MAX_TRACKED_POSTS = 300
        private const val MAX_COUNT_PER_POST = 999
    }
}

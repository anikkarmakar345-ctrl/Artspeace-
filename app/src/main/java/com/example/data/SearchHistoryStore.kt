package com.example.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/**
 * Lightweight device-local store for recently searched keywords shown underneath
 * the Explore search bar. Most recent searches appear first and persist across restarts.
 */
class SearchHistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _recentSearches = MutableStateFlow(loadSearches())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    fun addSearch(rawQuery: String) {
        val clean = rawQuery.trim()
        if (clean.isEmpty()) return
        val updated = buildList {
            add(clean)
            _recentSearches.value.forEach { existing ->
                if (!existing.equals(clean, ignoreCase = true)) {
                    add(existing)
                }
            }
        }.take(MAX_RECENT_SEARCHES)
        if (updated == _recentSearches.value) return
        _recentSearches.value = updated
        saveSearches(updated)
    }

    fun removeSearch(query: String) {
        val updated = _recentSearches.value.filterNot { it.equals(query, ignoreCase = true) }
        if (updated.size == _recentSearches.value.size) return
        _recentSearches.value = updated
        saveSearches(updated)
    }

    fun clearAll() {
        if (_recentSearches.value.isEmpty()) return
        _recentSearches.value = emptyList()
        prefs.edit { remove(KEY_RECENT_SEARCHES) }
    }

    private fun loadSearches(): List<String> {
        val raw = prefs.getString(KEY_RECENT_SEARCHES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<String>()
            for (i in 0 until array.length()) {
                val item = array.optString(i).trim()
                if (item.isNotEmpty() && result.none { it.equals(item, ignoreCase = true) }) {
                    result.add(item)
                }
            }
            result.take(MAX_RECENT_SEARCHES)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveSearches(items: List<String>) {
        val array = JSONArray()
        items.forEach { array.put(it) }
        prefs.edit { putString(KEY_RECENT_SEARCHES, array.toString()) }
    }

    companion object {
        private const val PREFS_NAME = "artspace_search_history"
        private const val KEY_RECENT_SEARCHES = "recent_queries"
        private const val MAX_RECENT_SEARCHES = 12
    }
}

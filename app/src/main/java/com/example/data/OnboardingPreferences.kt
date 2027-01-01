package com.example.data

import android.content.Context
import androidx.core.content.edit

/**
 * Tracks whether the first-login Welcome Assistant and Interest Selection have already been completed
 * for each user/guest session on this device.
 */
object OnboardingPreferences {
    private const val PREFS_NAME = "artspace_onboarding_prefs"
    private const val KEY_WELCOME_PREFIX = "welcome_seen_"
    private const val KEY_INTERESTS_PREFIX = "user_interests_"
    private const val KEY_INTERESTS_COMPLETED_PREFIX = "interests_completed_"

    fun hasSeenWelcomeAssistant(context: Context, userId: String): Boolean {
        if (userId.isBlank()) return false
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean("$KEY_WELCOME_PREFIX$userId", false)
    }

    fun markWelcomeAssistantSeen(context: Context, userId: String) {
        if (userId.isBlank()) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putBoolean("$KEY_WELCOME_PREFIX$userId", true)
            }
    }

    fun hasCompletedInterestSelection(context: Context, userId: String): Boolean {
        if (userId.isBlank()) return false
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean("$KEY_INTERESTS_COMPLETED_PREFIX$userId", false)
    }

    fun getSavedInterests(context: Context, userId: String): Set<String> {
        if (userId.isBlank()) return emptySet()
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet("$KEY_INTERESTS_PREFIX$userId", emptySet()) ?: emptySet()
    }

    fun saveInterests(context: Context, userId: String, interests: Set<String>) {
        if (userId.isBlank()) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putStringSet("$KEY_INTERESTS_PREFIX$userId", interests)
                putBoolean("$KEY_INTERESTS_COMPLETED_PREFIX$userId", true)
            }
    }

    fun clearWelcomeAssistantSeen(context: Context, userId: String) {
        if (userId.isBlank()) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                remove("$KEY_WELCOME_PREFIX$userId")
                remove("$KEY_INTERESTS_PREFIX$userId")
                remove("$KEY_INTERESTS_COMPLETED_PREFIX$userId")
            }
    }
}

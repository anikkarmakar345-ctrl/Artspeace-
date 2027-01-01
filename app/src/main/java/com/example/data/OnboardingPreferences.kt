package com.example.data

import android.content.Context
import androidx.core.content.edit

/**
 * Tracks whether the first-login Welcome Assistant has already greeted each user/guest session
 * on this device so new logins see important app guidance automatically once without repeating.
 */
object OnboardingPreferences {
    private const val PREFS_NAME = "artspace_onboarding_prefs"
    private const val KEY_PREFIX = "welcome_seen_"

    fun hasSeenWelcomeAssistant(context: Context, userId: String): Boolean {
        if (userId.isBlank()) return false
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean("$KEY_PREFIX$userId", false)
    }

    fun markWelcomeAssistantSeen(context: Context, userId: String) {
        if (userId.isBlank()) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putBoolean("$KEY_PREFIX$userId", true)
            }
    }

    fun clearWelcomeAssistantSeen(context: Context, userId: String) {
        if (userId.isBlank()) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                remove("$KEY_PREFIX$userId")
            }
    }
}

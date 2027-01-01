package com.example.data

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val INTENT_DEBUG_TOKEN_VERIFIED_KEY = "artspace_intent_debug_token_verified"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"
private const val PENDING_RECAPTCHA_PLACEHOLDER = "recaptcha-site-key-pending-publish"

/**
 * Configures Firebase App Check before Compose UI or any Firebase AI Logic request runs.
 * - When an authorized FIREBASE_APPCHECK_DEBUG_TOKEN is delivered via Intent extra (emulator/CI/tests),
 *   it persists synchronously via commit() and installs DebugAppCheckProviderFactory.
 * - On real devices running debug-signed APKs without an Intent debug token (and on release builds),
 *   it installs reCAPTCHA Enterprise so Firebase AI Logic attestation succeeds instead of failing 403.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val app = if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        } else {
            FirebaseApp.getInstance()
        }
        if (app == null) {
            Log.w(TAG, "FirebaseApp is not configured in this build; skipping App Check setup.")
            return
        }

        if (BuildConfig.DEBUG) {
            val persistenceKey = app.persistenceKey
            val prefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                // MUST use synchronous commit() so DebugAppCheckProviderFactory reads the secret immediately.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .putBoolean(INTENT_DEBUG_TOKEN_VERIFIED_KEY, true)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
                return
            }

            // Only reuse DebugAppCheckProviderFactory if an earlier launch actually supplied
            // FIREBASE_APPCHECK_DEBUG_TOKEN (ignoring random UUIDs generated on real phones).
            val hasVerifiedIntentToken = prefs.getBoolean(INTENT_DEBUG_TOKEN_VERIFIED_KEY, false)
            val storedSecret = prefs.getString(DEBUG_SECRET_KEY, null)
            if (hasVerifiedIntentToken && !storedSecret.isNullOrEmpty()) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed from verified debug secret.")
                return
            }

            Log.w(TAG, "No debug token found in Intent extra; checking reCAPTCHA Enterprise fallback for real device.")
            if (installRecaptchaProvider(context)) {
                return
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed (no reCAPTCHA key available).")
        } else {
            installRecaptchaProvider(context)
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

private fun installRecaptchaProvider(context: Context): Boolean {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId == 0) {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        return false
    }
    val siteKey = context.getString(resId).trim()
    if (siteKey.isBlank() || siteKey == PENDING_RECAPTCHA_PLACEHOLDER) {
        Log.e(TAG, "recaptcha_site_key resource string is blank or pending.")
        return false
    }
    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
    )
    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
    return true
}

package com.example.ads

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Manages Google Mobile Ads (AdMob) SDK initialization and Family Mode / under-18 ad rating
 * compliance across Artspace. Full-screen interstitial ads are disabled.
 */
object ArtspaceAdManager {
    private const val TAG = "ArtspaceAdManager"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initStarted = AtomicBoolean(false)
    private val isInitialized = AtomicBoolean(false)

    private val _sdkReady = MutableStateFlow(false)
    val sdkReady: StateFlow<Boolean> = _sdkReady.asStateFlow()

    @Volatile
    private var familySafetyActive: Boolean = true

    val isUsingTestAdIds: Boolean
        get() = BuildConfig.ADMOB_APP_ID.startsWith("ca-app-pub-3940256099942544") ||
            BuildConfig.ADMOB_NATIVE_AD_UNIT_ID.startsWith("ca-app-pub-3940256099942544")

    val nativeAdUnitId: String
        get() = BuildConfig.ADMOB_NATIVE_AD_UNIT_ID

    fun initialize(context: Context, familyModeEnforced: Boolean = true) {
        val appContext = context.applicationContext
        familySafetyActive = familyModeEnforced
        applyRequestConfiguration(familyModeEnforced)

        if (!initStarted.compareAndSet(false, true)) return

        scope.launch {
            try {
                MobileAds.initialize(appContext) {
                    isInitialized.set(true)
                    _sdkReady.value = true
                }
            } catch (t: Throwable) {
                Log.w(TAG, "AdMob SDK initialization skipped or unavailable", t)
                initStarted.set(false)
            }
        }
    }

    fun updateAudienceSafety(familyModeEnforced: Boolean) {
        if (familySafetyActive == familyModeEnforced && isInitialized.get()) return
        familySafetyActive = familyModeEnforced
        applyRequestConfiguration(familyModeEnforced)
    }

    private fun applyRequestConfiguration(familyModeEnforced: Boolean) {
        try {
            val builder = MobileAds.getRequestConfiguration().toBuilder()
            if (familyModeEnforced) {
                builder
                    .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
                    .setTagForUnderAgeOfConsent(RequestConfiguration.TAG_FOR_UNDER_AGE_OF_CONSENT_TRUE)
            } else {
                builder
                    .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_PG)
                    .setTagForUnderAgeOfConsent(RequestConfiguration.TAG_FOR_UNDER_AGE_OF_CONSENT_FALSE)
            }
            MobileAds.setRequestConfiguration(builder.build())
        } catch (t: Throwable) {
            Log.w(TAG, "Could not update AdMob RequestConfiguration", t)
        }
    }
}

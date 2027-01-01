package com.example.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Manages Google Mobile Ads (AdMob) SDK initialization, Family Mode / under-18 ad rating
 * compliance, and frequency-capped Interstitial ads across Artspace.
 */
object ArtspaceAdManager {
    private const val TAG = "ArtspaceAdManager"
    private const val MIN_INTERSTITIAL_INTERVAL_MS = 3L * 60L * 1000L
    private const val MIN_ARTWORK_VIEWS_BEFORE_INTERSTITIAL = 4

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initStarted = AtomicBoolean(false)
    private val isInitialized = AtomicBoolean(false)

    private val _sdkReady = MutableStateFlow(false)
    val sdkReady: StateFlow<Boolean> = _sdkReady.asStateFlow()

    @Volatile
    private var interstitialAd: InterstitialAd? = null

    @Volatile
    private var isLoadingInterstitial = false

    @Volatile
    private var lastInterstitialShownAtMs: Long = 0L

    @Volatile
    private var artworkViewCounter: Int = 0

    @Volatile
    private var familySafetyActive: Boolean = true

    val isUsingTestAdIds: Boolean
        get() = BuildConfig.ADMOB_APP_ID.startsWith("ca-app-pub-3940256099942544") ||
            BuildConfig.ADMOB_BANNER_AD_UNIT_ID.startsWith("ca-app-pub-3940256099942544") ||
            BuildConfig.ADMOB_NATIVE_AD_UNIT_ID.startsWith("ca-app-pub-3940256099942544")

    val bannerAdUnitId: String
        get() = BuildConfig.ADMOB_BANNER_AD_UNIT_ID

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
                    scope.launch(Dispatchers.Main) {
                        preloadInterstitial(appContext)
                    }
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

    fun preloadInterstitial(context: Context) {
        if (!isInitialized.get() || interstitialAd != null || isLoadingInterstitial) return
        val appContext = context.applicationContext
        isLoadingInterstitial = true
        try {
            val request = AdRequest.Builder().build()
            InterstitialAd.load(
                appContext,
                BuildConfig.ADMOB_INTERSTITIAL_AD_UNIT_ID,
                request,
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        isLoadingInterstitial = false
                        interstitialAd = ad
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        isLoadingInterstitial = false
                        interstitialAd = null
                        Log.d(TAG, "Interstitial failed to load: ${error.message}")
                    }
                }
            )
        } catch (t: Throwable) {
            isLoadingInterstitial = false
            Log.w(TAG, "Interstitial load error", t)
        }
    }

    /**
     * Records an artwork detail open and shows a polite, frequency-capped interstitial ad
     * when enough views and cooldown time have passed.
     */
    fun onArtworkOpened(activity: Activity?) {
        artworkViewCounter += 1
        if (activity == null || activity.isFinishing || activity.isDestroyed) return
        if (artworkViewCounter < MIN_ARTWORK_VIEWS_BEFORE_INTERSTITIAL) return

        val now = System.currentTimeMillis()
        if (now - lastInterstitialShownAtMs < MIN_INTERSTITIAL_INTERVAL_MS) return

        val ad = interstitialAd
        if (ad == null) {
            preloadInterstitial(activity)
            return
        }

        interstitialAd = null
        lastInterstitialShownAtMs = now
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                preloadInterstitial(activity)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                preloadInterstitial(activity)
            }
        }
        try {
            ad.show(activity)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to show interstitial ad", t)
            preloadInterstitial(activity)
        }
    }
}

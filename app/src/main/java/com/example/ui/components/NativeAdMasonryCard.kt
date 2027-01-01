package com.example.ui.components

import android.graphics.Outline
import android.view.LayoutInflater
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ads.ArtspaceAdManager
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.VideoOptions
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView

/**
 * Native AdMob masonry card designed to fit seamlessly inside the 2-column gallery grid:
 * top rounded MediaView, dark CTA strip ("Visit Site ↗" / "Install ↗"), 2-line headline,
 * circular advertiser icon, and clear "Sponsored" attribution. Tapping opens the advertiser's
 * website or app listing natively via Google Mobile Ads.
 */
@Composable
fun NativeAdMasonryCard(
    modifier: Modifier = Modifier,
    testTag: String = "native_ad_masonry_card"
) {
    val sdkReady by ArtspaceAdManager.sdkReady.collectAsStateWithLifecycle()
    if (!sdkReady) return

    val context = LocalContext.current
    val density = LocalDensity.current
    val headlineColor = MaterialTheme.colorScheme.onBackground.toArgb()
    val secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()

    var loadedAd by remember { mutableStateOf<NativeAd?>(null) }
    var loadFailed by remember { mutableStateOf(false) }

    LaunchedEffect(sdkReady) {
        if (loadedAd != null || loadFailed) return@LaunchedEffect
        runCatching {
            val videoOptions = VideoOptions.Builder()
                .setStartMuted(true)
                .build()
            val adOptions = NativeAdOptions.Builder()
                .setVideoOptions(videoOptions)
                .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                .build()
            val adLoader = AdLoader.Builder(context, ArtspaceAdManager.nativeAdUnitId)
                .forNativeAd { nativeAd ->
                    loadedAd?.destroy()
                    loadedAd = nativeAd
                    loadFailed = false
                }
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        loadFailed = true
                    }
                })
                .withNativeAdOptions(adOptions)
                .build()
            adLoader.loadAd(AdRequest.Builder().build())
        }.onFailure {
            loadFailed = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { loadedAd?.destroy() }
            loadedAd = null
        }
    }

    val currentAd = loadedAd
    AnimatedVisibility(visible = currentAd != null && !loadFailed) {
        if (currentAd != null) {
            BoxWithConstraints(
                modifier = modifier
                    .fillMaxWidth()
                    .testTag(testTag)
            ) {
                val widthPx = with(density) { maxWidth.toPx() }
                val mediaAspect = (currentAd.mediaContent?.aspectRatio ?: 0.92f)
                    .takeIf { it > 0.1f }
                    ?.coerceIn(0.68f, 1.45f)
                    ?: 0.92f
                val targetMediaHeightPx = (widthPx / mediaAspect).toInt()
                    .coerceIn(
                        with(density) { 150.dp.roundToPx() },
                        with(density) { 300.dp.roundToPx() }
                    )
                val cornerRadiusPx = with(density) { 14.dp.toPx() }

                AndroidView(
                    factory = { ctx ->
                        val view = LayoutInflater.from(ctx)
                            .inflate(R.layout.native_ad_masonry_card, null, false) as NativeAdView

                        val cardFrame = view.findViewById<LinearLayout>(R.id.ad_card_frame)
                        cardFrame.clipToOutline = true
                        cardFrame.outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(target: View, outline: Outline) {
                                outline.setRoundRect(0, 0, target.width, target.height, cornerRadiusPx)
                            }
                        }

                        val iconView = view.findViewById<ImageView>(R.id.ad_app_icon)
                        iconView.clipToOutline = true
                        iconView.outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(target: View, outline: Outline) {
                                outline.setOval(0, 0, target.width, target.height)
                            }
                        }
                        view
                    },
                    update = { adView ->
                        runCatching {
                            val mediaView = adView.findViewById<MediaView>(R.id.ad_media)
                            val ctaBar = adView.findViewById<LinearLayout>(R.id.ad_cta_bar)
                            val ctaText = adView.findViewById<TextView>(R.id.ad_call_to_action)
                            val headlineView = adView.findViewById<TextView>(R.id.ad_headline)
                            val iconView = adView.findViewById<ImageView>(R.id.ad_app_icon)
                            val sponsoredLabel = adView.findViewById<TextView>(R.id.ad_sponsored_label)
                            val advertiserView = adView.findViewById<TextView>(R.id.ad_advertiser)

                            mediaView.layoutParams = mediaView.layoutParams.apply {
                                height = targetMediaHeightPx
                            }
                            mediaView.setImageScaleType(ImageView.ScaleType.CENTER_CROP)

                            headlineView.setTextColor(headlineColor)
                            sponsoredLabel.setTextColor(secondaryColor)
                            advertiserView.setTextColor(secondaryColor)

                            headlineView.text = currentAd.headline.orEmpty()
                            headlineView.visibility = if (currentAd.headline.isNullOrBlank()) View.GONE else View.VISIBLE

                            val cta = currentAd.callToAction?.takeIf { it.isNotBlank() } ?: "Visit Site"
                            ctaText.text = cta

                            val iconDrawable = currentAd.icon?.drawable
                            if (iconDrawable != null) {
                                iconView.setImageDrawable(iconDrawable)
                                iconView.visibility = View.VISIBLE
                            } else {
                                iconView.visibility = View.GONE
                            }

                            val advertiser = currentAd.advertiser?.takeIf { it.isNotBlank() }
                            if (advertiser != null) {
                                advertiserView.text = "· $advertiser"
                                advertiserView.visibility = View.VISIBLE
                            } else {
                                advertiserView.visibility = View.GONE
                            }

                            adView.mediaView = mediaView
                            adView.callToActionView = ctaBar
                            adView.headlineView = headlineView
                            adView.iconView = iconView
                            adView.advertiserView = advertiserView

                            adView.setNativeAd(currentAd)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

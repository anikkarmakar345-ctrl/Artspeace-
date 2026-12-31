package com.example.data

import android.content.Intent
import android.net.Uri
import com.example.model.ArtworkItem

/**
 * Central source of truth for Artspace shareable web links and incoming deep links.
 *
 * When a user shares a post, Artspace intentionally shares ONLY a link to the Artspace
 * website — never the raw image/video file or direct media URL.
 */
object ShareLinkHelper {

    /**
     * Public base URL for the live Artspace website (no trailing slash).
     * Update this constant when publishing to a custom domain.
     */
    const val WEB_BASE_URL: String = "https://anikkarmakar345-ctrl.github.io/Artspeace-"

    /** Custom URI scheme used by the website's "Open in Artspace App" button. */
    const val APP_SCHEME: String = "artspace"

    /**
     * Host name extracted for AndroidManifest / deep-link matching.
     */
    const val WEB_HOST: String = "anikkarmakar345-ctrl.github.io"

    /** Optional repo subpath when hosted on a GitHub Pages project site. */
    const val WEB_BASE_PATH: String = "/Artspeace-"

    /**
     * Builds the canonical web share URL for a post.
     *
     * For curated catalog posts (`isShowcase == true`), the website loads the full metadata
     * directly from `curated_artworks.json`, so the URL stays ultra-clean (`/post/{id}`).
     *
     * For community/user-uploaded posts (whose Firestore documents require sign-in),
     * lightweight non-media metadata (`t`, `c`, `k`, `m`) is included so visitors who don't
     * have the app yet still see a rich preview card and install prompt without ever exposing
     * the original image file or URL.
     */
    fun buildPostWebUrl(artwork: ArtworkItem): String {
        val encodedId = Uri.encode(artwork.id)
        val base = "$WEB_BASE_URL/post/$encodedId"
        if (artwork.isShowcase) return base

        return Uri.parse(base).buildUpon().apply {
            if (artwork.title.isNotBlank()) {
                appendQueryParameter("t", artwork.title.trim().take(120))
            }
            if (artwork.creatorUsername.isNotBlank()) {
                appendQueryParameter("c", artwork.creatorUsername.trim().take(60))
            }
            if (artwork.category.isNotBlank()) {
                appendQueryParameter("k", artwork.category.trim().take(40))
            }
            if (artwork.matureContent) {
                appendQueryParameter("m", "1")
            }
            if (artwork.isVideo) {
                appendQueryParameter("v", "1")
            }
        }.build().toString()
    }

    /**
     * Builds the share sheet text. Contains only the title, creator attribution,
     * invite line, and web link — never a raw image/video file or direct CDN URL.
     */
    fun buildShareMessage(artwork: ArtworkItem): String {
        val url = buildPostWebUrl(artwork)
        val safeTitle = artwork.title.trim().ifBlank { "Untitled Artwork" }
        val safeCreator = artwork.creatorUsername.trim().ifBlank { "Artist" }
        return buildString {
            append("\"$safeTitle\" by $safeCreator on Artspace\n")
            append("View this post and get the Artspace app:\n")
            append(url)
        }
    }

    /**
     * Extracts an artwork ID from an incoming deep-link [Intent].
     * Supports:
     * - `artspace://post/{artworkId}`
     * - `https://anikkarmakar345-ctrl.github.io/Artspeace-/post/{artworkId}`
     * - `https://anikkarmakar345-ctrl.github.io/Artspeace-/p/{artworkId}`
     * - `https://anikkarmakar345-ctrl.github.io/Artspeace-/?post={artworkId}`
     */
    fun parseArtworkId(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_VIEW) return null
        val uri = intent.data ?: return null

        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()

        val idCandidate: String? = when {
            scheme == APP_SCHEME && (host == "post" || host == "p") -> {
                uri.pathSegments.firstOrNull()
            }
            (scheme == "https" || scheme == "http") && host == WEB_HOST -> {
                val baseSegments = WEB_BASE_PATH.trim('/').split('/').filter { it.isNotEmpty() }
                val rawSegments = uri.pathSegments
                val segments = if (
                    baseSegments.isNotEmpty() &&
                    rawSegments.size >= baseSegments.size &&
                    rawSegments.take(baseSegments.size).map { it.lowercase() } == baseSegments.map { it.lowercase() }
                ) {
                    rawSegments.drop(baseSegments.size)
                } else {
                    rawSegments
                }
                when {
                    segments.size >= 2 && (segments[0] == "post" || segments[0] == "p") -> segments[1]
                    else -> uri.getQueryParameter("post")
                }
            }
            else -> null
        }

        val cleaned = idCandidate?.let { Uri.decode(it) }?.trim().orEmpty()
        return cleaned.takeIf { it.isNotEmpty() && it.length <= 128 && !it.contains('/') && !it.contains("..") }
    }
}

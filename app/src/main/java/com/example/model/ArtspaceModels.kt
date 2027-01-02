package com.example.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ArtCategory(val label: String) {
    SKETCHES("Sketches"),
    WALLPAPERS("Wallpapers"),
    DIGITAL_PAINTINGS("Digital Paintings"),
    ILLUSTRATIONS("Illustrations"),
    PHOTOGRAPHY("Photography"),
    ANIME_ART("Anime Art"),
    NATURE_ART("Nature Art"),
    GAMING_VIDEO("Gaming Video"),
    ANIME_VIDEO("Anime Video"),
    EDITED_VIDEO("Edited Video"),
    NATURE_VIDEOS("Nature Videos"),
    MOTION_3D("3D & Motion"),
    ART_TIMELAPSE("Art Time-Lapse"),
    SHORT_FILMS("Short Films"),
    CINEMATIC_REELS("Cinematic Reels"),
    OTHER("Other");

    companion object {
        fun fromLabel(raw: String): ArtCategory =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: OTHER
    }
}

enum class ReportReason(val label: String) {
    INAPPROPRIATE("Inappropriate Content"),
    COPYRIGHT("Copyright Infringement"),
    SPAM("Spam or Scam"),
    HARASSMENT("Harassment"),
    OTHER("Other");

    companion object {
        fun fromLabel(raw: String): ReportReason =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val bio: String = "",
    val avatarUrl: String = "",
    val profileLinks: List<String> = emptyList(),
    val privateAccount: Boolean = false,
    val hideActivity: Boolean = false,
    val birthYear: Long = 0L,
    val ageVerificationSource: String = AgeSafetyPolicy.SOURCE_UNSET,
    val familyMode: Boolean = true,
    val copyrightStrikes: Long = 0L,
    val lastCopyrightMatchTitle: String = "",
    val lastCopyrightMatchCreator: String = "",
    val matureStrikes: Long = 0L,
    val lastMatureReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val avatarUrl: String = "",
    val profileLinks: List<String> = emptyList(),
    val trakerCount: Long = 0L,
    val trakingCount: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TrakerEntry(
    @DocumentId val id: String = "",
    val targetUserId: String = "",
    val followerUserId: String = "",
    val followerUsername: String = "",
    val followerAvatarUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TrakingEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetUserId: String = "",
    val targetUsername: String = "",
    val targetAvatarUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = NotificationTtlPolicy.TYPE_FOLLOWING_POST,
    val title: String = "",
    val body: String = "",
    val creatorId: String = "",
    val creatorUsername: String = "",
    val creatorAvatarUrl: String = "",
    val artworkId: String = "",
    val artworkTitle: String = "",
    val artworkThumbnailBase64: String = "",
    val artworkImageUrl: String = "",
    val read: Boolean = false,
    val createdAtMs: Long = 0L,
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

/**
 * Shared 3-day notification retention policy used by Notification Place,
 * Firestore repository, GuestLocalStore, and background workers.
 */
object NotificationTtlPolicy {
    const val THREE_DAYS_MS: Long = 3L * 24L * 60L * 60L * 1000L
    const val TYPE_FOLLOWING_POST: String = "following_post"
    const val TYPE_REMINDER: String = "reminder"
    const val TYPE_SYSTEM: String = "system"

    fun followingPostNotificationId(artworkId: String): String {
        val clean = artworkId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(120)
        return "post_${clean.ifEmpty { "item" }}"
    }

    fun effectiveCreatedAtMs(
        notification: UserNotification,
        fallbackMs: Long = System.currentTimeMillis()
    ): Long {
        if (notification.createdAtMs > 0L) return notification.createdAtMs
        return notification.createdAt?.toDate()?.time ?: fallbackMs
    }

    fun effectiveExpiresAtMs(notification: UserNotification): Long {
        val created = effectiveCreatedAtMs(notification, 0L)
        if (notification.expiresAtMs > created && notification.expiresAtMs > 0L) {
            return notification.expiresAtMs
        }
        return if (created > 0L) created + THREE_DAYS_MS else 0L
    }

    fun isExpired(
        notification: UserNotification,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val expiresAt = effectiveExpiresAtMs(notification)
        if (expiresAt <= 0L) return true
        return nowMs >= expiresAt
    }

    fun remainingMs(
        notification: UserNotification,
        nowMs: Long = System.currentTimeMillis()
    ): Long = (effectiveExpiresAtMs(notification) - nowMs).coerceAtLeast(0L)

    fun formatRemainingLabel(
        notification: UserNotification,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val remaining = remainingMs(notification, nowMs)
        if (remaining <= 0L) return "Expired"
        val totalMinutes = remaining / 60_000L
        val totalHours = totalMinutes / 60L
        val days = totalHours / 24L
        val remHours = totalHours % 24L
        return when {
            days >= 1L && remHours > 0L -> "${days}d ${remHours}h left"
            days >= 1L -> "${days}d left"
            totalHours >= 1L -> "${totalHours}h left"
            totalMinutes >= 1L -> "${totalMinutes}m left"
            else -> "< 1m left"
        }
    }

    fun formatReceivedAgoLabel(
        createdAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        if (createdAtMs <= 0L) return "Just now"
        val elapsed = (nowMs - createdAtMs).coerceAtLeast(0L)
        val minutes = elapsed / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            minutes < 1L -> "Just now"
            minutes < 60L -> "${minutes}m ago"
            hours < 24L -> "${hours}h ago"
            else -> "${days}d ago"
        }
    }
}

/**
 * Shared age-verification and Family Mode policy used across UI, ViewModel, Repository,
 * and GuestLocalStore to stay 1:1 with Firestore security rules.
 */
object AgeSafetyPolicy {
    const val MIN_ADULT_AGE = 18
    const val MIN_BIRTH_YEAR = 1900
    const val SOURCE_UNSET = "unset"
    const val SOURCE_MANUAL = "manual"
    const val SOURCE_GOOGLE_PLAY = "google_play"
    const val SOURCE_GOOGLE_OAUTH = "google_oauth"

    fun isGoogleVerifiedSource(source: String?): Boolean =
        source == SOURCE_GOOGLE_OAUTH || source == SOURCE_GOOGLE_PLAY

    private val MATURE_KEYWORDS = setOf(
        "nsfw", "18plus", "18+", "r18", "explicit", "adult", "erotic", "nude",
        "nudity", "mature", "porn", "hentai", "xxx", "gore"
    )

    fun currentYear(): Int = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)

    fun isValidBirthYear(birthYear: Int, nowYear: Int = currentYear()): Boolean =
        birthYear == 0 || birthYear in MIN_BIRTH_YEAR..nowYear

    fun ageFromBirthYear(birthYear: Long, nowYear: Int = currentYear()): Int? {
        if (birthYear < MIN_BIRTH_YEAR || birthYear > nowYear) return null
        return (nowYear - birthYear).toInt()
    }

    fun isAdult(birthYear: Long, nowYear: Int = currentYear()): Boolean {
        val age = ageFromBirthYear(birthYear, nowYear) ?: return false
        return age >= MIN_ADULT_AGE
    }

    fun isUnder18(birthYear: Long, nowYear: Int = currentYear()): Boolean {
        val age = ageFromBirthYear(birthYear, nowYear) ?: return false
        return age < MIN_ADULT_AGE
    }

    fun isFamilyModeEnforced(profile: UserProfile?, nowYear: Int = currentYear()): Boolean {
        if (profile == null) return true
        if (!isAdult(profile.birthYear, nowYear)) return true
        return profile.familyMode
    }

    fun canUploadMature(profile: UserProfile?, nowYear: Int = currentYear()): Boolean =
        profile != null && isAdult(profile.birthYear, nowYear)

    fun hasMatureKeywords(title: String, description: String, hashtags: List<String>): Boolean {
        val combined = buildString {
            append(title.lowercase())
            append(' ')
            append(description.lowercase())
            append(' ')
            hashtags.forEach {
                append(it.lowercase())
                append(' ')
            }
        }
        val tokens = combined.split(Regex("[^a-z0-9+]+")).filter { it.isNotEmpty() }.toSet()
        return tokens.any { it in MATURE_KEYWORDS } ||
            hashtags.any { tag ->
                val clean = tag.lowercase()
                clean == "18plus" || clean == "nsfw" || clean == "r18" || clean == "xxx" || clean == "hentai"
            }
    }
}

@Keep
@IgnoreExtraProperties
data class Artwork(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val creatorUsername: String = "",
    val creatorAvatarUrl: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = ArtCategory.OTHER.label,
    val imageUrl: String = "",
    val videoUrl: String = "",
    val mediaType: String = "image",
    val durationSec: Long = 0L,
    val hasInlineMedia: Boolean = false,
    val thumbnailBase64: String = "",
    val extraThumbnailsBase64: List<String> = emptyList(),
    val extraImageUrls: List<String> = emptyList(),
    val storagePaths: List<String> = emptyList(),
    val fileSizeBytes: Long = 0L,
    val mimeType: String = "",
    val photoCount: Long = 1L,
    val externalLink: String = "",
    val aspectRatio: Double = 0.75,
    val madeWithAi: Boolean = false,
    val matureContent: Boolean = false,
    val hashtags: List<String> = emptyList(),
    val mediaHash: String = "",
    val perceptualHash: String = "",
    val moderationStatus: String = "approved",
    val likeCount: Long = 0L,
    val saveCount: Long = 0L,
    val reportCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArtworkMedia(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val mimeType: String = "image/jpeg",
    val imageBase64: String = "",
    val widthPx: Long = 0L,
    val heightPx: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedArtwork(
    @DocumentId val id: String = "",
    val userId: String = "",
    val artworkId: String = "",
    val title: String = "",
    val creatorUsername: String = "",
    val creatorAvatarUrl: String = "",
    val creatorId: String = "",
    val category: String = ArtCategory.OTHER.label,
    val imageUrl: String = "",
    val videoUrl: String = "",
    val mediaType: String = "image",
    val durationSec: Long = 0L,
    val hasInlineMedia: Boolean = false,
    val thumbnailBase64: String = "",
    val extraThumbnailsBase64: List<String> = emptyList(),
    val photoCount: Long = 1L,
    val externalLink: String = "",
    val aspectRatio: Double = 0.75,
    val madeWithAi: Boolean = false,
    val matureContent: Boolean = false,
    val hashtags: List<String> = emptyList(),
    val showcase: Boolean = false,
    val showcaseKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedCollection(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val artworkIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val blockedUserId: String = "",
    val blockedUsername: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContentReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val artworkId: String = "",
    val artworkTitle: String = "",
    val creatorId: String = "",
    val reason: String = ReportReason.OTHER.label,
    val details: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ArtworkComment(
    @DocumentId val id: String = "",
    val artworkId: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorAvatarUrl: String = "",
    val text: String = "",
    val moderationStatus: String = "approved",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Unified UI display model merging live Firestore artworks and bundled curated showcase artworks.
 */
data class ArtworkItem(
    val id: String,
    val creatorId: String,
    val creatorUsername: String,
    val creatorAvatarUrl: String = "",
    val title: String,
    val description: String,
    val category: String,
    val imageUrl: String = "",
    val videoUrl: String = "",
    val mediaType: String = "image",
    val durationSec: Long = 0L,
    val hasInlineMedia: Boolean = false,
    val thumbnailBase64: String = "",
    val extraThumbnailsBase64: List<String> = emptyList(),
    val extraImageUrls: List<String> = emptyList(),
    val storagePaths: List<String> = emptyList(),
    val fileSizeBytes: Long = 0L,
    val mimeType: String = "",
    val photoCount: Int = 1,
    val externalLink: String = "",
    val aspectRatio: Float = 0.75f,
    val madeWithAi: Boolean = false,
    val matureContent: Boolean = false,
    val hashtags: List<String> = emptyList(),
    val mediaHash: String = "",
    val perceptualHash: String = "",
    val likeCount: Long = 0L,
    val saveCount: Long = 0L,
    val reportCount: Long = 0L,
    val createdAt: Timestamp? = null,
    val isShowcase: Boolean = false,
    val showcaseKey: String = "",
    @DrawableRes val localDrawableRes: Int? = null
) {
    val isVideo: Boolean get() = mediaType.equals("video", ignoreCase = true)
    val totalPhotos: Int get() = maxOf(photoCount, 1 + maxOf(extraThumbnailsBase64.size, extraImageUrls.size)).coerceAtLeast(1)
    val isMultiPhoto: Boolean get() = !isVideo && totalPhotos > 1
}

fun formatVideoDuration(durationSec: Long): String {
    if (durationSec <= 0L) return "Video"
    val mins = durationSec / 60L
    val secs = durationSec % 60L
    return "%d:%02d".format(mins, secs)
}

fun Artwork.toUiItem(): ArtworkItem = ArtworkItem(
    id = id,
    creatorId = creatorId,
    creatorUsername = creatorUsername,
    creatorAvatarUrl = creatorAvatarUrl,
    title = title,
    description = description,
    category = category,
    imageUrl = imageUrl,
    videoUrl = videoUrl,
    mediaType = mediaType.ifBlank { "image" },
    durationSec = durationSec,
    hasInlineMedia = hasInlineMedia,
    thumbnailBase64 = thumbnailBase64,
    extraThumbnailsBase64 = extraThumbnailsBase64.filter { it.isNotBlank() }.take(5),
    extraImageUrls = extraImageUrls.filter { it.isNotBlank() }.take(5),
    storagePaths = storagePaths.filter { it.isNotBlank() }.take(7),
    fileSizeBytes = fileSizeBytes.coerceAtLeast(0L),
    mimeType = mimeType,
    photoCount = photoCount.toInt().coerceIn(1, 6),
    externalLink = externalLink,
    aspectRatio = aspectRatio.toFloat().coerceIn(0.55f, 1.85f),
    madeWithAi = madeWithAi,
    matureContent = matureContent,
    hashtags = hashtags.mapNotNull { HashtagHelper.normalizeTag(it).takeIf(String::isNotEmpty) }.distinct().take(10),
    mediaHash = mediaHash,
    perceptualHash = perceptualHash,
    likeCount = likeCount,
    saveCount = saveCount,
    reportCount = reportCount,
    createdAt = createdAt,
    isShowcase = false
)

fun SavedArtwork.toUiItem(): ArtworkItem {
    val drawableRes = if (showcase) ShowcaseCatalog.drawableForKey(showcaseKey) else null
    return ArtworkItem(
        id = artworkId,
        creatorId = creatorId,
        creatorUsername = creatorUsername,
        creatorAvatarUrl = creatorAvatarUrl,
        title = title,
        description = if (showcase) ShowcaseCatalog.descriptionForKey(showcaseKey) else "",
        category = category,
        imageUrl = imageUrl,
        videoUrl = videoUrl,
        mediaType = mediaType.ifBlank { "image" },
        durationSec = durationSec,
        hasInlineMedia = hasInlineMedia,
        thumbnailBase64 = thumbnailBase64,
        extraThumbnailsBase64 = extraThumbnailsBase64.filter { it.isNotBlank() }.take(5),
        photoCount = photoCount.toInt().coerceIn(1, 6),
        externalLink = externalLink,
        aspectRatio = aspectRatio.toFloat().coerceIn(0.55f, 1.85f),
        madeWithAi = madeWithAi,
        matureContent = matureContent,
        hashtags = hashtags.mapNotNull { HashtagHelper.normalizeTag(it).takeIf(String::isNotEmpty) }.distinct().take(10),
        createdAt = createdAt,
        isShowcase = showcase,
        showcaseKey = showcaseKey,
        localDrawableRes = drawableRes
    )
}

/**
 * Dynamic category derived automatically from the most-used hashtags across artworks.
 * [label] strictly omits the leading '#' sign as requested.
 */
data class HashtagCategory(
    val tag: String,
    val label: String,
    val count: Int
)

object HashtagHelper {
    const val MAX_HASHTAGS = 10
    const val MAX_TAG_LENGTH = 24
    const val MIN_POSTS_FOR_CATEGORY = 2

    fun normalizeTag(raw: String): String {
        return raw.trim()
            .trimStart('#')
            .lowercase()
            .replace(Regex("[^a-z0-9_]+"), "")
            .take(MAX_TAG_LENGTH)
    }

    fun parseTags(rawInput: String): List<String> {
        if (rawInput.isBlank()) return emptyList()
        return rawInput
            .split(Regex("[\\s,;]+"))
            .map { normalizeTag(it) }
            .filter { it.length >= 2 }
            .distinct()
            .take(MAX_HASHTAGS)
    }

    /** Formats a hashtag for display in Categories WITHOUT any '#' sign. */
    fun displayCategoryLabel(rawTag: String): String {
        val clean = normalizeTag(rawTag)
        if (clean.isEmpty()) return ""
        return clean.split('_')
            .filter { it.isNotEmpty() }
            .joinToString(" ") { part ->
                part.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase() else ch.toString() }
            }
    }

    /**
     * Returns the most-used hashtags meeting [minCount] as dynamic category entries
     * with the '#' symbol removed from [HashtagCategory.label].
     */
    fun trendingCategories(
        items: List<ArtworkItem>,
        minCount: Int = MIN_POSTS_FOR_CATEGORY,
        maxCount: Int = 8
    ): List<HashtagCategory> {
        val counts = mutableMapOf<String, Int>()
        items.forEach { item ->
            item.hashtags
                .map { normalizeTag(it) }
                .filter { it.length >= 2 }
                .distinct()
                .forEach { tag ->
                    counts[tag] = (counts[tag] ?: 0) + 1
                }
        }
        return counts.entries
            .filter { it.value >= minCount }
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(maxCount)
            .map { (tag, count) ->
                HashtagCategory(
                    tag = tag,
                    label = displayCategoryLabel(tag),
                    count = count
                )
            }
    }
}

/**
 * Curated pre-bundled inspiration artwork displayed alongside live community uploads
 * so first-launch users experience the warm gallery immediately.
 */
object ShowcaseCatalog {
    private val heroItems: List<ArtworkItem> = listOf(
        ArtworkItem(
            id = "showcase_terracotta_arch",
            creatorId = "artspace_curated",
            creatorUsername = "Artspace Curated",
            title = "Sunlit Terracotta Arches",
            description = "Warm afternoon sunlight filtering through layered plaster archways, painted with subtle linen texture and deep espresso shadows.",
            category = ArtCategory.DIGITAL_PAINTINGS.label,
            aspectRatio = 0.72f,
            likeCount = 128L,
            saveCount = 64L,
            isShowcase = true,
            showcaseKey = "terracotta_arch",
            localDrawableRes = R.drawable.img_art_terracotta_arch
        ),
        ArtworkItem(
            id = "showcase_anime_lantern_alley",
            creatorId = "showcase_hana",
            creatorUsername = "Hana Takahashi",
            title = "Lantern Alley at Dusk",
            description = "Gouache-inspired anime street scene glowing with warm paper lanterns, wet cobblestone reflections, and a soft twilight sky.",
            category = ArtCategory.ANIME_ART.label,
            aspectRatio = 0.75f,
            likeCount = 241L,
            saveCount = 139L,
            isShowcase = true,
            showcaseKey = "anime_lantern_alley",
            localDrawableRes = R.drawable.art_anime_lantern_alley
        ),
        ArtworkItem(
            id = "showcase_minimal_dunes_wallpaper",
            creatorId = "showcase_nora",
            creatorUsername = "Nora Halvorsen",
            title = "Golden Sand Dunes",
            description = "Minimalist mobile wallpaper capturing sweeping desert ridges in soft ivory cream, caramel beige, and deep umber shadows.",
            category = ArtCategory.WALLPAPERS.label,
            aspectRatio = 0.56f,
            likeCount = 198L,
            saveCount = 124L,
            isShowcase = true,
            showcaseKey = "minimal_dunes_wallpaper",
            localDrawableRes = R.drawable.art_minimal_dunes_wallpaper
        ),
        ArtworkItem(
            id = "showcase_ceramic_still_life",
            creatorId = "artspace_curated",
            creatorUsername = "Artspace Curated",
            title = "Quiet Stoneware Trio",
            description = "Minimalist studio photography of three handcrafted ceramic vessels in matte cream, oat beige, and roasted walnut glaze resting on travertine.",
            category = ArtCategory.PHOTOGRAPHY.label,
            aspectRatio = 1.28f,
            likeCount = 94L,
            saveCount = 47L,
            isShowcase = true,
            showcaseKey = "ceramic_still_life",
            localDrawableRes = R.drawable.img_art_ceramic_still_life
        ),
        ArtworkItem(
            id = "showcase_coffee_cafe_illustration",
            creatorId = "showcase_mateo",
            creatorUsername = "Mateo Rivera",
            title = "Morning Pour-Over & Sketch",
            description = "Watercolor and fountain pen illustration of a sunlit café corner with speckled stoneware, a flaky croissant, and open sketch pages.",
            category = ArtCategory.ILLUSTRATIONS.label,
            aspectRatio = 0.75f,
            likeCount = 214L,
            saveCount = 112L,
            isShowcase = true,
            showcaseKey = "coffee_cafe_illustration",
            localDrawableRes = R.drawable.art_coffee_cafe_illustration
        ),
        ArtworkItem(
            id = "showcase_sculptural_3d_forms",
            creatorId = "showcase_sora",
            creatorUsername = "Sora Studio",
            title = "Floating Plaster & Bronze",
            description = "Calm architectural 3D render combining matte plaster arches, smooth travertine spheres, and a suspended brushed bronze ribbon.",
            category = ArtCategory.MOTION_3D.label,
            aspectRatio = 1.0f,
            likeCount = 167L,
            saveCount = 88L,
            isShowcase = true,
            showcaseKey = "sculptural_3d_forms",
            localDrawableRes = R.drawable.art_sculptural_3d_forms
        ),
        ArtworkItem(
            id = "showcase_botanical_sketch",
            creatorId = "artspace_curated",
            creatorUsername = "Artspace Curated",
            title = "Olive & Eucalyptus Study",
            description = "Expressive sepia ink and charcoal botanical study sketched on warm cotton paper, celebrating delicate natural rhythm.",
            category = ArtCategory.SKETCHES.label,
            aspectRatio = 0.75f,
            likeCount = 152L,
            saveCount = 81L,
            isShowcase = true,
            showcaseKey = "botanical_sketch",
            localDrawableRes = R.drawable.img_art_botanical_sketch
        ),
        ArtworkItem(
            id = "showcase_cozy_gaming_desk",
            creatorId = "showcase_kai",
            creatorUsername = "Kai Morales",
            title = "Dusk RPG Desk Setup",
            description = "Stylized concept art of a warm amber-lit indie gaming corner overlooking a painted forest sunset on the ultrawide display.",
            category = ArtCategory.DIGITAL_PAINTINGS.label,
            aspectRatio = 1.33f,
            likeCount = 205L,
            saveCount = 96L,
            isShowcase = true,
            showcaseKey = "cozy_gaming_desk",
            localDrawableRes = R.drawable.art_cozy_gaming_desk
        ),
        ArtworkItem(
            id = "showcase_cinematic_train_window",
            creatorId = "showcase_hana",
            creatorUsername = "Hana Takahashi",
            title = "Evening Train Over Hills",
            description = "Nostalgic painterly anime still gazing past a wooden carriage window toward sunlit terraced valleys and drifting clouds.",
            category = ArtCategory.ANIME_ART.label,
            aspectRatio = 1.78f,
            likeCount = 263L,
            saveCount = 151L,
            isShowcase = true,
            showcaseKey = "cinematic_train_window",
            localDrawableRes = R.drawable.art_cinematic_train_window
        ),
        ArtworkItem(
            id = "showcase_misty_hills",
            creatorId = "artspace_curated",
            creatorUsername = "Artspace Curated",
            title = "Amber Dawn Ridges",
            description = "Serene layered watercolor landscape fading from ivory morning mist into terracotta, taupe, and deep umber mountain silhouettes.",
            category = ArtCategory.NATURE_ART.label,
            aspectRatio = 0.76f,
            likeCount = 176L,
            saveCount = 93L,
            isShowcase = true,
            showcaseKey = "misty_hills",
            localDrawableRes = R.drawable.img_art_misty_hills
        ),
        ArtworkItem(
            id = "showcase_artist_hands_sketch",
            creatorId = "showcase_claire",
            creatorUsername = "Claire Bennett",
            title = "Charcoal Portrait Study",
            description = "Overhead studio frame from a morning drawing session using vine charcoal, brass dividers, and deckled cotton rag paper.",
            category = ArtCategory.SKETCHES.label,
            aspectRatio = 0.75f,
            likeCount = 143L,
            saveCount = 72L,
            isShowcase = true,
            showcaseKey = "artist_hands_sketch",
            localDrawableRes = R.drawable.art_artist_hands_sketch
        ),
        ArtworkItem(
            id = "showcase_golden_forest_stream",
            creatorId = "showcase_nora",
            creatorUsername = "Nora Halvorsen",
            title = "Golden Birch Stream",
            description = "Sunbeams filtering through autumn birch canopies onto mossy stones and a slow woodland creek at golden hour.",
            category = ArtCategory.NATURE_ART.label,
            aspectRatio = 1.33f,
            likeCount = 189L,
            saveCount = 104L,
            isShowcase = true,
            showcaseKey = "golden_forest_stream",
            localDrawableRes = R.drawable.art_golden_forest_stream
        ),
        ArtworkItem(
            id = "showcase_vintage_camera_reel",
            creatorId = "showcase_mateo",
            creatorUsername = "Mateo Rivera",
            title = "Brass Cinema & Film Strips",
            description = "Warm editorial still life featuring a vintage brass-and-leather film camera, coiled negatives, and dried meadow grasses.",
            category = ArtCategory.OTHER.label,
            aspectRatio = 0.75f,
            likeCount = 131L,
            saveCount = 63L,
            isShowcase = true,
            showcaseKey = "vintage_camera_reel",
            localDrawableRes = R.drawable.art_vintage_camera_reel
        )
    )

    val items: List<ArtworkItem>
        get() = heroItems + CommunitySeedCatalog.loadedPosts

    val curatedPostsFlow: kotlinx.coroutines.flow.StateFlow<List<ArtworkItem>>
        get() = CommunitySeedCatalog.postsFlow

    fun withCuratedPosts(curated: List<ArtworkItem>): List<ArtworkItem> = heroItems + curated

    suspend fun ensureLoaded(context: android.content.Context) {
        CommunitySeedCatalog.ensureLoaded(context)
    }

    private val descriptionsByKey: Map<String, String> by lazy {
        heroItems.associate { it.showcaseKey to it.description }
    }

    @DrawableRes
    fun drawableForKey(key: String): Int? = CommunitySeedCatalog.drawableForKey(key)

    fun descriptionForKey(key: String): String =
        descriptionsByKey[key]
            ?: CommunitySeedCatalog.descriptionForKey(key)
            ?: "Curated artwork shared freely with the Artspace community."
}

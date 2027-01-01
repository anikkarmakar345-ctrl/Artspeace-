package com.example.data

import android.content.Context
import androidx.core.content.edit
import com.example.model.AgeSafetyPolicy
import com.example.model.ArtCategory
import com.example.model.ArtworkComment
import com.example.model.ArtworkItem
import com.example.model.BlockedUser
import com.example.model.ContentReport
import com.example.model.NotificationTtlPolicy
import com.example.model.ReportReason
import com.example.model.SavedCollection
import com.example.model.TrakingEntry
import com.example.model.UserNotification
import com.example.model.UserProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID

/**
 * Strictly device-local storage for Guest Mode sessions.
 * Never touches Firebase Auth or Firestore. Uninstalling the app wipes SharedPreferences
 * and filesDir completely, so guest data is intentionally non-recoverable after reinstall.
 */
class GuestLocalStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mediaDir = File(appContext.filesDir, MEDIA_DIR_NAME).apply { mkdirs() }

    private val _isGuestActive = MutableStateFlow(prefs.getBoolean(KEY_GUEST_ACTIVE, false))
    val isGuestActive: StateFlow<Boolean> = _isGuestActive.asStateFlow()

    private val _profile = MutableStateFlow(loadProfile())
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _artworks = MutableStateFlow(loadArtworks())
    val artworks: StateFlow<List<ArtworkItem>> = _artworks.asStateFlow()

    private val _likedIds = MutableStateFlow(loadStringSet(KEY_LIKED_IDS))
    val likedIds: StateFlow<Set<String>> = _likedIds.asStateFlow()

    private val _savedArtworks = MutableStateFlow(loadSavedArtworks())
    val savedArtworks: StateFlow<List<ArtworkItem>> = _savedArtworks.asStateFlow()

    private val _savedCollections = MutableStateFlow(loadSavedCollections())
    val savedCollections: StateFlow<List<SavedCollection>> = _savedCollections.asStateFlow()

    private val _comments = MutableStateFlow(loadComments())
    val comments: StateFlow<List<ArtworkComment>> = _comments.asStateFlow()

    private val _blockedUsers = MutableStateFlow(loadBlockedUsers())
    val blockedUsers: StateFlow<List<BlockedUser>> = _blockedUsers.asStateFlow()

    private val _reports = MutableStateFlow(loadReports())
    val reports: StateFlow<List<ContentReport>> = _reports.asStateFlow()

    private val _traking = MutableStateFlow(loadTraking())
    val traking: StateFlow<List<TrakingEntry>> = _traking.asStateFlow()

    private val _notifications = MutableStateFlow(loadValidNotifications())
    val notifications: StateFlow<List<UserNotification>> = _notifications.asStateFlow()

    fun startGuestSession() {
        val current = _profile.value
        if (current.userId.isBlank()) {
            val fresh = defaultProfile()
            _profile.value = fresh
            saveProfile(fresh)
        }
        prefs.edit { putBoolean(KEY_GUEST_ACTIVE, true) }
        _isGuestActive.value = true
    }

    fun endGuestSession() {
        prefs.edit { putBoolean(KEY_GUEST_ACTIVE, false) }
        _isGuestActive.value = false
    }

    fun reloadArtworksFromDisk() {
        _artworks.value = loadArtworks()
    }

    suspend fun clearAllGuestData() = withContext(Dispatchers.IO) {
        try {
            mediaDir.listFiles()?.forEach { it.delete() }
        } catch (_: Exception) {
        }
        prefs.edit { clear() }
        _profile.value = defaultProfile()
        _artworks.value = emptyList()
        _likedIds.value = emptySet()
        _savedArtworks.value = emptyList()
        _savedCollections.value = emptyList()
        _comments.value = emptyList()
        _blockedUsers.value = emptyList()
        _reports.value = emptyList()
        _traking.value = emptyList()
        _notifications.value = emptyList()
        _isGuestActive.value = false
    }

    fun updateProfile(
        username: String,
        bio: String,
        avatarUrl: String,
        profileLinks: List<String> = _profile.value.profileLinks
    ) {
        val cleanName = username.trim().ifBlank { "Guest Artist" }.take(32)
        val cleanBio = bio.trim().take(240)
        val cleanAvatar = avatarUrl.trim().takeIf { ImageMediaHelper.isValidAvatarValue(it) }.orEmpty()
        val cleanLinks = LinkSafetyHelper.sanitizeStoredLinks(profileLinks)
        val updated = _profile.value.copy(
            userId = GUEST_USER_ID,
            username = cleanName,
            bio = cleanBio,
            avatarUrl = cleanAvatar,
            profileLinks = cleanLinks,
            updatedAt = Timestamp.now()
        )
        _profile.value = updated
        saveProfile(updated)

        val updatedArtworks = _artworks.value.map { item ->
            if (!item.isShowcase && item.creatorId == GUEST_USER_ID &&
                (item.creatorUsername != cleanName || item.creatorAvatarUrl != cleanAvatar)
            ) {
                item.copy(creatorUsername = cleanName, creatorAvatarUrl = cleanAvatar)
            } else item
        }
        if (updatedArtworks != _artworks.value) {
            _artworks.value = updatedArtworks
            saveArtworks(updatedArtworks)
        }

        val updatedSaved = _savedArtworks.value.map { item ->
            if (!item.isShowcase && item.creatorId == GUEST_USER_ID &&
                (item.creatorUsername != cleanName || item.creatorAvatarUrl != cleanAvatar)
            ) {
                item.copy(creatorUsername = cleanName, creatorAvatarUrl = cleanAvatar)
            } else item
        }
        if (updatedSaved != _savedArtworks.value) {
            _savedArtworks.value = updatedSaved
            saveSavedArtworks(updatedSaved)
        }

        val updatedComments = _comments.value.map { comment ->
            if (comment.authorId == GUEST_USER_ID &&
                (comment.authorUsername != cleanName || comment.authorAvatarUrl != cleanAvatar)
            ) {
                comment.copy(authorUsername = cleanName, authorAvatarUrl = cleanAvatar)
            } else comment
        }
        if (updatedComments != _comments.value) {
            _comments.value = updatedComments
            saveComments(updatedComments)
        }
    }

    fun updatePrivacy(privateAccount: Boolean, hideActivity: Boolean) {
        val updated = _profile.value.copy(
            privateAccount = privateAccount,
            hideActivity = hideActivity,
            updatedAt = Timestamp.now()
        )
        _profile.value = updated
        saveProfile(updated)
    }

    fun updateAgeAndFamilyMode(
        birthYear: Long,
        familyMode: Boolean,
        verificationSource: String = AgeSafetyPolicy.SOURCE_GOOGLE_OAUTH
    ) {
        val cleanYear = birthYear.takeIf { AgeSafetyPolicy.isValidBirthYear(it.toInt()) } ?: 0L
        val effectiveFamilyMode = if (AgeSafetyPolicy.isAdult(cleanYear)) familyMode else true
        val updated = _profile.value.copy(
            birthYear = cleanYear,
            ageVerificationSource = if (cleanYear == 0L) AgeSafetyPolicy.SOURCE_UNSET else verificationSource,
            familyMode = effectiveFamilyMode,
            updatedAt = Timestamp.now()
        )
        _profile.value = updated
        saveProfile(updated)
    }

    fun recordCopyrightStrike(
        matchedTitle: String,
        matchedCreator: String,
        newStrikeCount: Long
    ) {
        val updated = _profile.value.copy(
            copyrightStrikes = newStrikeCount.coerceIn(1L, 4L),
            lastCopyrightMatchTitle = matchedTitle.take(100),
            lastCopyrightMatchCreator = matchedCreator.take(60),
            updatedAt = Timestamp.now()
        )
        _profile.value = updated
        saveProfile(updated)
    }

    fun recordMatureStrike(
        reason: String,
        newStrikeCount: Long
    ) {
        val updated = _profile.value.copy(
            matureStrikes = newStrikeCount.coerceIn(1L, 4L),
            lastMatureReason = reason.take(160),
            updatedAt = Timestamp.now()
        )
        _profile.value = updated
        saveProfile(updated)
    }

    fun createSavedCollection(name: String, initialArtworkIds: List<String> = emptyList()): String {
        val cleanName = name.trim().take(40)
        if (cleanName.isEmpty()) return ""
        val id = "col_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val now = Timestamp.now()
        val created = SavedCollection(
            id = id,
            userId = GUEST_USER_ID,
            name = cleanName,
            artworkIds = initialArtworkIds.distinct().take(200),
            createdAt = now,
            updatedAt = now
        )
        val updated = listOf(created) + _savedCollections.value
        _savedCollections.value = updated
        saveSavedCollections(updated)
        return id
    }

    fun renameSavedCollection(collectionId: String, newName: String) {
        val cleanName = newName.trim().take(40)
        if (cleanName.isEmpty()) return
        val updated = _savedCollections.value.map {
            if (it.id == collectionId) it.copy(name = cleanName, updatedAt = Timestamp.now()) else it
        }
        _savedCollections.value = updated
        saveSavedCollections(updated)
    }

    fun setArtworkInCollection(collectionId: String, artworkId: String, include: Boolean) {
        val updated = _savedCollections.value.map { col ->
            if (col.id != collectionId) col
            else {
                val nextIds = if (include) {
                    (col.artworkIds + artworkId).distinct().take(200)
                } else {
                    col.artworkIds.filterNot { it == artworkId }
                }
                col.copy(artworkIds = nextIds, updatedAt = Timestamp.now())
            }
        }
        _savedCollections.value = updated
        saveSavedCollections(updated)
    }

    fun deleteSavedCollection(collectionId: String) {
        val updated = _savedCollections.value.filterNot { it.id == collectionId }
        _savedCollections.value = updated
        saveSavedCollections(updated)
    }

    suspend fun publishArtwork(
        title: String,
        description: String,
        category: ArtCategory,
        imageUrl: String,
        videoUrl: String,
        mediaType: String,
        madeWithAi: Boolean = false,
        matureContent: Boolean = false,
        hashtags: List<String> = emptyList(),
        externalLink: String = "",
        mediaHash: String = "",
        perceptualHash: String = "",
        encodedMedia: EncodedUploadMedia?,
        extraEncodedPhotos: List<EncodedUploadMedia> = emptyList()
    ): String = withContext(Dispatchers.IO) {
        val id = "guest_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val isVideo = mediaType.equals("video", ignoreCase = true)
        val hasInline = encodedMedia != null
        val cleanHashtags = hashtags
            .map { com.example.model.HashtagHelper.normalizeTag(it) }
            .filter { it.length >= 2 }
            .distinct()
            .take(com.example.model.HashtagHelper.MAX_HASHTAGS)
        val cleanExternalLink = LinkSafetyHelper.normalizeExternalUrlOrNull(externalLink).orEmpty()
        val safeExtras = if (isVideo) emptyList() else extraEncodedPhotos.take(5)
        if (encodedMedia != null) {
            mediaFile(id).writeText(encodedMedia.fullBase64)
        }
        safeExtras.forEachIndexed { idx, extra ->
            extraPhotoFile(id, idx + 1).writeText(extra.fullBase64)
        }
        val item = ArtworkItem(
            id = id,
            creatorId = GUEST_USER_ID,
            creatorUsername = _profile.value.username.ifBlank { "Guest Artist" },
            creatorAvatarUrl = _profile.value.avatarUrl,
            title = title.trim().take(80),
            description = description.trim().take(600),
            category = category.label,
            imageUrl = if (hasInline || isVideo) "" else imageUrl.trim().take(1000),
            videoUrl = if (isVideo && !hasInline) videoUrl.trim().take(1000) else "",
            mediaType = if (isVideo) "video" else "image",
            durationSec = encodedMedia?.durationSec ?: 0L,
            hasInlineMedia = hasInline,
            thumbnailBase64 = encodedMedia?.thumbnailBase64.orEmpty(),
            extraThumbnailsBase64 = safeExtras.map { it.thumbnailBase64 }.filter { it.isNotBlank() },
            photoCount = (1 + safeExtras.size).coerceIn(1, 6),
            externalLink = cleanExternalLink,
            aspectRatio = (encodedMedia?.aspectRatio ?: if (isVideo) 1.33 else 0.78).toFloat().coerceIn(0.55f, 1.85f),
            madeWithAi = madeWithAi,
            matureContent = matureContent && AgeSafetyPolicy.canUploadMature(_profile.value),
            hashtags = cleanHashtags,
            mediaHash = (encodedMedia?.mediaHash?.takeIf { it.isNotBlank() } ?: mediaHash).take(64),
            perceptualHash = (encodedMedia?.perceptualHash?.takeIf { it.isNotBlank() } ?: perceptualHash).take(16),
            likeCount = 0L,
            saveCount = 0L,
            reportCount = 0L,
            createdAt = Timestamp.now(),
            isShowcase = false
        )
        val updatedList = listOf(item) + _artworks.value
        _artworks.value = updatedList
        saveArtworks(updatedList)
        id
    }

    suspend fun getFullMediaBase64(artworkId: String): String? = withContext(Dispatchers.IO) {
        val file = mediaFile(artworkId)
        if (file.exists() && file.length() > 0L) file.readText() else null
    }

    suspend fun getExtraPhotosBase64(artworkId: String, maxCount: Int = 5): List<String> = withContext(Dispatchers.IO) {
        buildList {
            for (i in 1..maxCount.coerceIn(1, 5)) {
                val file = extraPhotoFile(artworkId, i)
                if (file.exists() && file.length() > 0L) {
                    add(file.readText())
                }
            }
        }
    }

    fun updateArtwork(
        artworkId: String,
        title: String,
        description: String,
        category: ArtCategory,
        madeWithAi: Boolean = false,
        matureContent: Boolean = false,
        hashtags: List<String> = emptyList(),
        externalLink: String = ""
    ) {
        val cleanHashtags = hashtags
            .map { com.example.model.HashtagHelper.normalizeTag(it) }
            .filter { it.length >= 2 }
            .distinct()
            .take(com.example.model.HashtagHelper.MAX_HASHTAGS)
        val cleanExternalLink = LinkSafetyHelper.normalizeExternalUrlOrNull(externalLink).orEmpty()
        val allowMature = matureContent && AgeSafetyPolicy.canUploadMature(_profile.value)
        val updated = _artworks.value.map { item ->
            if (item.id == artworkId) {
                item.copy(
                    title = title.trim().take(80),
                    description = description.trim().take(600),
                    category = category.label,
                    madeWithAi = madeWithAi,
                    matureContent = allowMature,
                    hashtags = cleanHashtags,
                    externalLink = cleanExternalLink
                )
            } else item
        }
        _artworks.value = updated
        saveArtworks(updated)
    }

    suspend fun deleteArtwork(artworkId: String) = withContext(Dispatchers.IO) {
        try {
            mediaFile(artworkId).delete()
            for (i in 1..5) {
                extraPhotoFile(artworkId, i).delete()
            }
        } catch (_: Exception) {
        }
        val updatedArts = _artworks.value.filterNot { it.id == artworkId }
        _artworks.value = updatedArts
        saveArtworks(updatedArts)

        val updatedSaved = _savedArtworks.value.filterNot { it.id == artworkId }
        _savedArtworks.value = updatedSaved
        saveSavedArtworks(updatedSaved)

        val updatedLikes = _likedIds.value - artworkId
        _likedIds.value = updatedLikes
        saveStringSet(KEY_LIKED_IDS, updatedLikes)

        val updatedComments = _comments.value.filterNot { it.artworkId == artworkId }
        _comments.value = updatedComments
        saveComments(updatedComments)
    }

    fun toggleLike(artworkId: String): Boolean {
        val current = _likedIds.value
        val nowLiked = artworkId !in current
        val updated = if (nowLiked) current + artworkId else current - artworkId
        _likedIds.value = updated
        saveStringSet(KEY_LIKED_IDS, updated)
        return nowLiked
    }

    fun toggleSave(artwork: ArtworkItem): Boolean {
        val current = _savedArtworks.value
        val exists = current.any { it.id == artwork.id }
        val updated = if (exists) {
            current.filterNot { it.id == artwork.id }
        } else {
            listOf(artwork.copy(createdAt = Timestamp.now())) + current
        }
        _savedArtworks.value = updated
        saveSavedArtworks(updated)
        return !exists
    }

    fun blockUser(blockedUserId: String, blockedUsername: String) {
        if (_blockedUsers.value.any { it.blockedUserId == blockedUserId }) return
        val entry = BlockedUser(
            id = blockedUserId,
            userId = GUEST_USER_ID,
            blockedUserId = blockedUserId,
            blockedUsername = blockedUsername.take(40),
            createdAt = Timestamp.now()
        )
        val updated = listOf(entry) + _blockedUsers.value
        _blockedUsers.value = updated
        saveBlockedUsers(updated)
    }

    fun unblockUser(blockedUserId: String) {
        val updated = _blockedUsers.value.filterNot { it.blockedUserId == blockedUserId }
        _blockedUsers.value = updated
        saveBlockedUsers(updated)
    }

    fun toggleTrak(targetUserId: String, targetUsername: String, targetAvatarUrl: String): Boolean {
        val current = _traking.value
        val alreadyTraking = current.any { it.targetUserId == targetUserId }
        val updated = if (alreadyTraking) {
            current.filterNot { it.targetUserId == targetUserId }
        } else {
            val entry = TrakingEntry(
                id = targetUserId,
                userId = GUEST_USER_ID,
                targetUserId = targetUserId,
                targetUsername = targetUsername.ifBlank { "Creator" }.take(40),
                targetAvatarUrl = targetAvatarUrl.trim().takeIf { ImageMediaHelper.isValidAvatarValue(it) }.orEmpty(),
                createdAt = Timestamp.now()
            )
            listOf(entry) + current
        }
        _traking.value = updated
        saveTraking(updated)
        return !alreadyTraking
    }

    fun addReport(artwork: ArtworkItem, reason: ReportReason, details: String) {
        val entry = ContentReport(
            id = "rep_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            reporterId = GUEST_USER_ID,
            artworkId = artwork.id,
            artworkTitle = artwork.title.take(80),
            creatorId = artwork.creatorId,
            reason = reason.label,
            details = details.trim().take(500),
            status = "local_pending",
            createdAt = Timestamp.now()
        )
        val updated = listOf(entry) + _reports.value
        _reports.value = updated
        saveReports(updated)
    }

    fun addComment(artworkId: String, text: String) {
        val entry = ArtworkComment(
            id = "cmt_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            artworkId = artworkId,
            authorId = GUEST_USER_ID,
            authorUsername = _profile.value.username.ifBlank { "Guest Artist" },
            authorAvatarUrl = _profile.value.avatarUrl,
            text = text.trim().take(500),
            moderationStatus = "approved",
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        val updated = listOf(entry) + _comments.value
        _comments.value = updated
        saveComments(updated)
    }

    fun updateComment(commentId: String, text: String) {
        val updated = _comments.value.map { c ->
            if (c.id == commentId) c.copy(text = text.trim().take(500), updatedAt = Timestamp.now()) else c
        }
        _comments.value = updated
        saveComments(updated)
    }

    fun deleteComment(commentId: String) {
        val updated = _comments.value.filterNot { it.id == commentId }
        _comments.value = updated
        saveComments(updated)
    }

    fun addNotification(notification: UserNotification, nowMs: Long = System.currentTimeMillis()) {
        val createdMs = notification.createdAtMs.takeIf { it > 0L } ?: nowMs
        val expiresMs = notification.expiresAtMs.takeIf { it > createdMs }
            ?: (createdMs + NotificationTtlPolicy.THREE_DAYS_MS)
        val entry = notification.copy(
            id = notification.id.ifBlank { "notif_${UUID.randomUUID().toString().replace("-", "").take(12)}" },
            userId = GUEST_USER_ID,
            createdAtMs = createdMs,
            expiresAtMs = expiresMs,
            createdAt = Timestamp(Date(createdMs))
        )
        if (NotificationTtlPolicy.isExpired(entry, nowMs)) return
        val existing = _notifications.value.filterNot { NotificationTtlPolicy.isExpired(it, nowMs) }
        if (existing.any { it.id == entry.id }) return
        val updated = (listOf(entry) + existing)
            .sortedByDescending { NotificationTtlPolicy.effectiveCreatedAtMs(it, nowMs) }
        _notifications.value = updated
        saveNotifications(updated)
    }

    fun markNotificationRead(notificationId: String, read: Boolean = true) {
        val nowMs = System.currentTimeMillis()
        val updated = _notifications.value
            .filterNot { NotificationTtlPolicy.isExpired(it, nowMs) }
            .map { if (it.id == notificationId) it.copy(read = read) else it }
        _notifications.value = updated
        saveNotifications(updated)
    }

    fun markAllNotificationsRead() {
        val nowMs = System.currentTimeMillis()
        val updated = _notifications.value
            .filterNot { NotificationTtlPolicy.isExpired(it, nowMs) }
            .map { it.copy(read = true) }
        _notifications.value = updated
        saveNotifications(updated)
    }

    fun deleteNotification(notificationId: String) {
        val nowMs = System.currentTimeMillis()
        val updated = _notifications.value
            .filterNot { NotificationTtlPolicy.isExpired(it, nowMs) || it.id == notificationId }
        _notifications.value = updated
        saveNotifications(updated)
    }

    fun clearAllNotifications() {
        _notifications.value = emptyList()
        saveNotifications(emptyList())
    }

    fun pruneExpiredNotifications(nowMs: Long = System.currentTimeMillis()): Int {
        val current = _notifications.value
        val valid = current.filterNot { NotificationTtlPolicy.isExpired(it, nowMs) }
        val removed = current.size - valid.size
        if (removed > 0) {
            _notifications.value = valid
            saveNotifications(valid)
        }
        return removed
    }

    private fun mediaFile(artworkId: String): File =
        File(mediaDir, "${artworkId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.b64")

    private fun extraPhotoFile(artworkId: String, index: Int): File =
        File(mediaDir, "${artworkId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}_photo_$index.b64")

    private fun defaultProfile(): UserProfile = UserProfile(
        id = GUEST_USER_ID,
        userId = GUEST_USER_ID,
        username = "Guest Artist",
        bio = "Browsing in Guest Mode (data stays on this device).",
        avatarUrl = "",
        privateAccount = false,
        hideActivity = false,
        birthYear = 0L,
        familyMode = true,
        createdAt = Timestamp.now(),
        updatedAt = Timestamp.now()
    )

    private fun loadProfile(): UserProfile {
        val raw = prefs.getString(KEY_PROFILE, null) ?: return defaultProfile()
        return try {
            val obj = JSONObject(raw)
            val linksArr = obj.optJSONArray("profileLinks")
            val links = buildList {
                if (linksArr != null) {
                    for (i in 0 until linksArr.length()) {
                        val candidate = LinkSafetyHelper.normalizeExternalUrlOrNull(linksArr.optString(i, ""))
                        if (!candidate.isNullOrEmpty()) add(candidate)
                    }
                }
            }.distinct().take(LinkSafetyHelper.MAX_PROFILE_LINKS)
            UserProfile(
                id = GUEST_USER_ID,
                userId = GUEST_USER_ID,
                username = obj.optString("username", "Guest Artist"),
                bio = obj.optString("bio", "Browsing in Guest Mode (data stays on this device)."),
                avatarUrl = obj.optString("avatarUrl", ""),
                profileLinks = links,
                privateAccount = obj.optBoolean("privateAccount", false),
                hideActivity = obj.optBoolean("hideActivity", false),
                birthYear = obj.optLong("birthYear", 0L),
                ageVerificationSource = obj.optString("ageVerificationSource", AgeSafetyPolicy.SOURCE_UNSET),
                familyMode = obj.optBoolean("familyMode", true),
                copyrightStrikes = obj.optLong("copyrightStrikes", 0L),
                lastCopyrightMatchTitle = obj.optString("lastCopyrightMatchTitle", ""),
                lastCopyrightMatchCreator = obj.optString("lastCopyrightMatchCreator", ""),
                matureStrikes = obj.optLong("matureStrikes", 0L),
                lastMatureReason = obj.optString("lastMatureReason", ""),
                createdAt = Timestamp(Date(obj.optLong("createdAtMs", System.currentTimeMillis()))),
                updatedAt = Timestamp(Date(obj.optLong("updatedAtMs", System.currentTimeMillis())))
            )
        } catch (_: Exception) {
            defaultProfile()
        }
    }

    private fun saveProfile(profile: UserProfile) {
        val obj = JSONObject().apply {
            put("username", profile.username)
            put("bio", profile.bio)
            put("avatarUrl", profile.avatarUrl)
            put("profileLinks", JSONArray(profile.profileLinks))
            put("privateAccount", profile.privateAccount)
            put("hideActivity", profile.hideActivity)
            put("birthYear", profile.birthYear)
            put("ageVerificationSource", profile.ageVerificationSource)
            put("familyMode", profile.familyMode)
            put("copyrightStrikes", profile.copyrightStrikes)
            put("lastCopyrightMatchTitle", profile.lastCopyrightMatchTitle)
            put("lastCopyrightMatchCreator", profile.lastCopyrightMatchCreator)
            put("matureStrikes", profile.matureStrikes)
            put("lastMatureReason", profile.lastMatureReason)
            put("createdAtMs", profile.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            put("updatedAtMs", profile.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
        }
        prefs.edit { putString(KEY_PROFILE, obj.toString()) }
    }

    private fun loadStringSet(key: String): Set<String> =
        prefs.getStringSet(key, emptySet())?.toSet() ?: emptySet()

    private fun saveStringSet(key: String, values: Set<String>) {
        prefs.edit { putStringSet(key, values.toSet()) }
    }

    private fun loadArtworks(): List<ArtworkItem> = decodeArtworkArray(prefs.getString(KEY_ARTWORKS, null))

    private fun saveArtworks(items: List<ArtworkItem>) {
        prefs.edit { putString(KEY_ARTWORKS, encodeArtworkArray(items)) }
    }

    private fun loadSavedArtworks(): List<ArtworkItem> = decodeArtworkArray(prefs.getString(KEY_SAVED, null))

    private fun saveSavedArtworks(items: List<ArtworkItem>) {
        prefs.edit { putString(KEY_SAVED, encodeArtworkArray(items)) }
    }

    private fun encodeArtworkArray(items: List<ArtworkItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("creatorId", item.creatorId)
                put("creatorUsername", item.creatorUsername)
                put("creatorAvatarUrl", item.creatorAvatarUrl)
                put("title", item.title)
                put("description", item.description)
                put("category", item.category)
                put("imageUrl", item.imageUrl)
                put("videoUrl", item.videoUrl)
                put("mediaType", item.mediaType)
                put("durationSec", item.durationSec)
                put("hasInlineMedia", item.hasInlineMedia)
                put("thumbnailBase64", item.thumbnailBase64)
                put("extraThumbnailsBase64", JSONArray(item.extraThumbnailsBase64))
                put("photoCount", item.photoCount)
                put("externalLink", item.externalLink)
                put("aspectRatio", item.aspectRatio.toDouble())
                put("madeWithAi", item.madeWithAi)
                put("matureContent", item.matureContent)
                put("hashtags", JSONArray(item.hashtags))
                put("mediaHash", item.mediaHash)
                put("perceptualHash", item.perceptualHash)
                put("isShowcase", item.isShowcase)
                put("showcaseKey", item.showcaseKey)
                put("createdAtMs", item.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
        return arr.toString()
    }

    private fun decodeArtworkArray(raw: String?): List<ArtworkItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val showcase = obj.optBoolean("isShowcase", false)
                    val showcaseKey = obj.optString("showcaseKey", "")
                    val localRes = if (showcase) {
                        com.example.model.ShowcaseCatalog.drawableForKey(showcaseKey)
                    } else null
                    val tagsArr = obj.optJSONArray("hashtags")
                    val tags = buildList {
                        if (tagsArr != null) {
                            for (j in 0 until tagsArr.length()) {
                                val normalized = com.example.model.HashtagHelper.normalizeTag(tagsArr.optString(j, ""))
                                if (normalized.length >= 2) add(normalized)
                            }
                        }
                    }.distinct().take(com.example.model.HashtagHelper.MAX_HASHTAGS)
                    val extraThumbsArr = obj.optJSONArray("extraThumbnailsBase64")
                    val extraThumbs = buildList {
                        if (extraThumbsArr != null) {
                            for (j in 0 until extraThumbsArr.length()) {
                                val value = extraThumbsArr.optString(j, "")
                                if (value.isNotBlank()) add(value)
                            }
                        }
                    }.take(5)
                    add(
                        ArtworkItem(
                            id = obj.getString("id"),
                            creatorId = obj.optString("creatorId", GUEST_USER_ID),
                            creatorUsername = obj.optString("creatorUsername", "Guest Artist"),
                            creatorAvatarUrl = obj.optString("creatorAvatarUrl", ""),
                            title = obj.optString("title", "Untitled"),
                            description = obj.optString("description", ""),
                            category = obj.optString("category", ArtCategory.OTHER.label),
                            imageUrl = obj.optString("imageUrl", ""),
                            videoUrl = obj.optString("videoUrl", ""),
                            mediaType = obj.optString("mediaType", "image"),
                            durationSec = obj.optLong("durationSec", 0L),
                            hasInlineMedia = obj.optBoolean("hasInlineMedia", false),
                            thumbnailBase64 = obj.optString("thumbnailBase64", ""),
                            extraThumbnailsBase64 = extraThumbs,
                            photoCount = obj.optInt("photoCount", 1 + extraThumbs.size).coerceIn(1, 6),
                            externalLink = obj.optString("externalLink", ""),
                            aspectRatio = obj.optDouble("aspectRatio", 0.78).toFloat().coerceIn(0.55f, 1.85f),
                            madeWithAi = obj.optBoolean("madeWithAi", false),
                            matureContent = obj.optBoolean("matureContent", false),
                            hashtags = tags,
                            mediaHash = obj.optString("mediaHash", ""),
                            perceptualHash = obj.optString("perceptualHash", ""),
                            createdAt = Timestamp(Date(obj.optLong("createdAtMs", System.currentTimeMillis()))),
                            isShowcase = showcase,
                            showcaseKey = showcaseKey,
                            localDrawableRes = localRes
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadComments(): List<ArtworkComment> {
        val raw = prefs.getString(KEY_COMMENTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ArtworkComment(
                            id = obj.getString("id"),
                            artworkId = obj.getString("artworkId"),
                            authorId = obj.optString("authorId", GUEST_USER_ID),
                            authorUsername = obj.optString("authorUsername", "Guest Artist"),
                            authorAvatarUrl = obj.optString("authorAvatarUrl", ""),
                            text = obj.optString("text", ""),
                            moderationStatus = "approved",
                            createdAt = Timestamp(Date(obj.optLong("createdAtMs", System.currentTimeMillis()))),
                            updatedAt = Timestamp(Date(obj.optLong("updatedAtMs", System.currentTimeMillis())))
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveComments(items: List<ArtworkComment>) {
        val arr = JSONArray()
        items.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("artworkId", c.artworkId)
                put("authorId", c.authorId)
                put("authorUsername", c.authorUsername)
                put("authorAvatarUrl", c.authorAvatarUrl)
                put("text", c.text)
                put("createdAtMs", c.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                put("updatedAtMs", c.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
        prefs.edit { putString(KEY_COMMENTS, arr.toString()) }
    }

    private fun loadBlockedUsers(): List<BlockedUser> {
        val raw = prefs.getString(KEY_BLOCKED, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val blockedId = obj.getString("blockedUserId")
                    add(
                        BlockedUser(
                            id = blockedId,
                            userId = GUEST_USER_ID,
                            blockedUserId = blockedId,
                            blockedUsername = obj.optString("blockedUsername", "Creator"),
                            createdAt = Timestamp(Date(obj.optLong("createdAtMs", System.currentTimeMillis())))
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveBlockedUsers(items: List<BlockedUser>) {
        val arr = JSONArray()
        items.forEach { b ->
            arr.put(JSONObject().apply {
                put("blockedUserId", b.blockedUserId)
                put("blockedUsername", b.blockedUsername)
                put("createdAtMs", b.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
        prefs.edit { putString(KEY_BLOCKED, arr.toString()) }
    }

    private fun loadReports(): List<ContentReport> {
        val raw = prefs.getString(KEY_REPORTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ContentReport(
                            id = obj.getString("id"),
                            reporterId = GUEST_USER_ID,
                            artworkId = obj.optString("artworkId", ""),
                            artworkTitle = obj.optString("artworkTitle", ""),
                            creatorId = obj.optString("creatorId", ""),
                            reason = obj.optString("reason", ReportReason.OTHER.label),
                            details = obj.optString("details", ""),
                            status = obj.optString("status", "local_pending"),
                            createdAt = Timestamp(Date(obj.optLong("createdAtMs", System.currentTimeMillis())))
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveReports(items: List<ContentReport>) {
        val arr = JSONArray()
        items.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("artworkId", r.artworkId)
                put("artworkTitle", r.artworkTitle)
                put("creatorId", r.creatorId)
                put("reason", r.reason)
                put("details", r.details)
                put("status", r.status)
                put("createdAtMs", r.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
        prefs.edit { putString(KEY_REPORTS, arr.toString()) }
    }

    private fun loadTraking(): List<TrakingEntry> {
        val raw = prefs.getString(KEY_TRAKING, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val targetId = obj.getString("targetUserId")
                    add(
                        TrakingEntry(
                            id = targetId,
                            userId = GUEST_USER_ID,
                            targetUserId = targetId,
                            targetUsername = obj.optString("targetUsername", "Creator"),
                            targetAvatarUrl = obj.optString("targetAvatarUrl", ""),
                            createdAt = Timestamp(Date(obj.optLong("createdAtMs", System.currentTimeMillis())))
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveTraking(items: List<TrakingEntry>) {
        val arr = JSONArray()
        items.forEach { t ->
            arr.put(JSONObject().apply {
                put("targetUserId", t.targetUserId)
                put("targetUsername", t.targetUsername)
                put("targetAvatarUrl", t.targetAvatarUrl)
                put("createdAtMs", t.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
        prefs.edit { putString(KEY_TRAKING, arr.toString()) }
    }

    private fun loadSavedCollections(): List<SavedCollection> {
        val raw = prefs.getString(KEY_SAVED_COLLECTIONS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val idsArr = obj.optJSONArray("artworkIds")
                    val ids = buildList {
                        if (idsArr != null) {
                            for (j in 0 until idsArr.length()) {
                                val id = idsArr.optString(j, "")
                                if (id.isNotBlank()) add(id)
                            }
                        }
                    }.distinct().take(200)
                    add(
                        SavedCollection(
                            id = obj.getString("id"),
                            userId = GUEST_USER_ID,
                            name = obj.optString("name", "Collage").take(40),
                            artworkIds = ids,
                            createdAt = Timestamp(Date(obj.optLong("createdAtMs", System.currentTimeMillis()))),
                            updatedAt = Timestamp(Date(obj.optLong("updatedAtMs", System.currentTimeMillis())))
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveSavedCollections(items: List<SavedCollection>) {
        val arr = JSONArray()
        items.forEach { col ->
            arr.put(JSONObject().apply {
                put("id", col.id)
                put("name", col.name)
                put("artworkIds", JSONArray(col.artworkIds))
                put("createdAtMs", col.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                put("updatedAtMs", col.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
        prefs.edit { putString(KEY_SAVED_COLLECTIONS, arr.toString()) }
    }

    private fun loadValidNotifications(nowMs: Long = System.currentTimeMillis()): List<UserNotification> {
        val raw = prefs.getString(KEY_NOTIFICATIONS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val decoded = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val createdMs = obj.optLong("createdAtMs", 0L)
                    val expiresMs = obj.optLong("expiresAtMs", 0L)
                    val item = UserNotification(
                        id = obj.getString("id"),
                        userId = GUEST_USER_ID,
                        type = obj.optString("type", NotificationTtlPolicy.TYPE_FOLLOWING_POST),
                        title = obj.optString("title", ""),
                        body = obj.optString("body", ""),
                        creatorId = obj.optString("creatorId", ""),
                        creatorUsername = obj.optString("creatorUsername", ""),
                        creatorAvatarUrl = obj.optString("creatorAvatarUrl", ""),
                        artworkId = obj.optString("artworkId", ""),
                        artworkTitle = obj.optString("artworkTitle", ""),
                        artworkThumbnailBase64 = obj.optString("artworkThumbnailBase64", ""),
                        artworkImageUrl = obj.optString("artworkImageUrl", ""),
                        read = obj.optBoolean("read", false),
                        createdAtMs = createdMs,
                        expiresAtMs = expiresMs,
                        createdAt = if (createdMs > 0L) Timestamp(Date(createdMs)) else null
                    )
                    if (!NotificationTtlPolicy.isExpired(item, nowMs)) {
                        add(item)
                    }
                }
            }.sortedByDescending { NotificationTtlPolicy.effectiveCreatedAtMs(it, nowMs) }
            if (decoded.size != arr.length()) {
                saveNotifications(decoded)
            }
            decoded
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveNotifications(items: List<UserNotification>) {
        val arr = JSONArray()
        items.forEach { n ->
            arr.put(JSONObject().apply {
                put("id", n.id)
                put("type", n.type)
                put("title", n.title)
                put("body", n.body)
                put("creatorId", n.creatorId)
                put("creatorUsername", n.creatorUsername)
                put("creatorAvatarUrl", n.creatorAvatarUrl)
                put("artworkId", n.artworkId)
                put("artworkTitle", n.artworkTitle)
                put("artworkThumbnailBase64", n.artworkThumbnailBase64)
                put("artworkImageUrl", n.artworkImageUrl)
                put("read", n.read)
                put("createdAtMs", n.createdAtMs)
                put("expiresAtMs", n.expiresAtMs)
            })
        }
        prefs.edit { putString(KEY_NOTIFICATIONS, arr.toString()) }
    }

    companion object {
        const val GUEST_USER_ID = "local_guest_user"
        private const val PREFS_NAME = "artspace_guest_local"
        private const val MEDIA_DIR_NAME = "guest_media"
        private const val KEY_GUEST_ACTIVE = "guest_session_active"
        private const val KEY_PROFILE = "guest_profile"
        private const val KEY_ARTWORKS = "guest_artworks"
        private const val KEY_SAVED = "guest_saved"
        private const val KEY_SAVED_COLLECTIONS = "guest_saved_collections"
        private const val KEY_LIKED_IDS = "guest_liked_ids"
        private const val KEY_COMMENTS = "guest_comments"
        private const val KEY_BLOCKED = "guest_blocked"
        private const val KEY_REPORTS = "guest_reports"
        private const val KEY_TRAKING = "guest_traking"
        private const val KEY_NOTIFICATIONS = "guest_notifications"
    }
}

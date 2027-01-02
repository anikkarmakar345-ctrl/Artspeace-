package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AgeSafetyPolicy
import com.example.model.ArtCategory
import com.example.model.Artwork
import com.example.model.ArtworkComment
import com.example.model.ArtworkItem
import com.example.model.ArtworkMedia
import com.example.model.BlockedUser
import com.example.model.ContentReport
import com.example.model.HashtagHelper
import com.example.model.LeaderboardEntry
import com.example.model.NotificationTtlPolicy
import com.example.model.PublicProfile
import com.example.model.ReportReason
import com.example.model.SavedArtwork
import com.example.model.SavedCollection
import com.example.model.TrakerEntry
import com.example.model.TrakingEntry
import com.example.model.UserNotification
import com.example.model.UserProfile
import com.example.model.WeeklyPeriodUtil
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Cloud Firestore repository backing Artspace profiles, artworks, separated media payloads,
 * likes, saved bookmarks, blocked users, and moderation/copyright reports.
 */
class ArtspaceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    // --- Real-time Observation Streams ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snap ->
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.GET, "users/$userId", userId)
                throw error
            }

    fun observeApprovedArtworks(): Flow<List<Artwork>> =
        db.collection("artworks")
            .whereEqualTo("moderationStatus", "approved")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Artwork::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "artworks", auth.currentUser?.uid)
                throw error
            }

    suspend fun fetchApprovedArtworksOnce(): Result<List<Artwork>> = runCatching {
        val snapshot = try {
            db.collection("artworks")
                .whereEqualTo("moderationStatus", "approved")
                .get(Source.SERVER)
                .await()
        } catch (serverError: Exception) {
            if (serverError is CancellationException) throw serverError
            db.collection("artworks")
                .whereEqualTo("moderationStatus", "approved")
                .get()
                .await()
        }
        snapshot.toObjects(Artwork::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
    }.onFailure { error ->
        logIfFirestoreError(error, OperationType.LIST, "artworks", auth.currentUser?.uid)
    }

    fun observeUserArtworks(userId: String): Flow<List<Artwork>> =
        db.collection("artworks")
            .whereEqualTo("creatorId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Artwork::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "artworks", userId)
                throw error
            }

    fun observeLikedIds(userId: String): Flow<Set<String>> =
        db.collection("users").document(userId).collection("likes")
            .snapshots()
            .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "users/$userId/likes", userId)
                throw error
            }

    fun observeSavedArtworks(userId: String): Flow<List<SavedArtwork>> =
        db.collection("users").document(userId).collection("saved")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(SavedArtwork::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "users/$userId/saved", userId)
                throw error
            }

    fun observeSavedCollections(userId: String): Flow<List<com.example.model.SavedCollection>> =
        db.collection("users").document(userId).collection("collections")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    com.example.model.SavedCollection::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "users/$userId/collections", userId)
                throw error
            }

    fun observeBlockedUsers(userId: String): Flow<List<BlockedUser>> =
        db.collection("users").document(userId).collection("blocked")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "users/$userId/blocked", userId)
                throw error
            }

    fun observeUserReports(userId: String): Flow<List<ContentReport>> =
        db.collection("reports")
            .whereEqualTo("reporterId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ContentReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "reports", userId)
                throw error
            }

    fun observeComments(artworkId: String): Flow<List<ArtworkComment>> =
        db.collection("comments")
            .whereEqualTo("artworkId", artworkId)
            .whereEqualTo("moderationStatus", "approved")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ArtworkComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "comments", auth.currentUser?.uid)
                throw error
            }

    fun observePublicProfile(userId: String): Flow<PublicProfile?> =
        db.collection("public_profiles").document(userId)
            .snapshots()
            .map { snap ->
                snap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.GET, "public_profiles/$userId", auth.currentUser?.uid)
                throw error
            }

    fun observeTrakers(userId: String): Flow<List<TrakerEntry>> =
        db.collection("public_profiles").document(userId).collection("trakers")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(TrakerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "public_profiles/$userId/trakers", auth.currentUser?.uid)
                throw error
            }

    fun observeMyTraking(userId: String): Flow<List<TrakingEntry>> =
        db.collection("users").document(userId).collection("traking")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(TrakingEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "users/$userId/traking", userId)
                throw error
            }

    fun observeNotifications(userId: String): Flow<List<UserNotification>> =
        db.collection("users").document(userId).collection("notifications")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UserNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { NotificationTtlPolicy.effectiveCreatedAtMs(it) }
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "users/$userId/notifications", userId)
                throw error
            }

    private fun logIfFirestoreError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String?
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError != null && (expectedUid == null || auth.currentUser?.uid == expectedUid)) {
            handleFirestoreError(firestoreError, operationType, path)
        }
    }

    // --- Profile & Safety Operations ---

    suspend fun ensureUserProfile(defaultDisplayName: String?, defaultAvatarUrl: String?): Result<Boolean> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            val isNewAccount = !snap.exists()
            if (isNewAccount) {
                val safeUsername = (defaultDisplayName?.trim().orEmpty()
                    .ifBlank { "Artist" })
                    .take(32)
                    .let { if (it.length < 2) "Artist" else it }
                val safeAvatar = defaultAvatarUrl?.trim().orEmpty().take(1000)
                    .let { if (it.startsWith("https://") || it.startsWith("http://")) it else "" }
                val payload = mapOf(
                    "userId" to uid,
                    "username" to safeUsername,
                    "bio" to "Exploring creativity on Artspace.",
                    "avatarUrl" to safeAvatar,
                    "privateAccount" to false,
                    "hideActivity" to false,
                    "birthYear" to 0L,
                    "ageVerificationSource" to AgeSafetyPolicy.SOURCE_UNSET,
                    "familyMode" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
                syncPublicProfile(uid, safeUsername, safeAvatar, emptyList())
            } else {
                val existingName = snap.getString("username").orEmpty().ifBlank {
                    defaultDisplayName?.trim().orEmpty().ifBlank { "Artist" }
                }
                val existingAvatar = snap.getString("avatarUrl").orEmpty()
                @Suppress("UNCHECKED_CAST")
                val existingLinks = (snap.get("profileLinks") as? List<String>).orEmpty()
                syncPublicProfile(uid, existingName, existingAvatar, existingLinks)
            }
            Result.success(isNewAccount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncPublicProfile(
        uid: String,
        username: String,
        avatarUrl: String,
        profileLinks: List<String>
    ) {
        val safeName = username.trim().ifBlank { "Artist" }.take(40)
            .let { if (it.length < 2) "Artist" else it }
        val safeAvatar = avatarUrl.trim().takeIf { ImageMediaHelper.isValidAvatarValue(it) }.orEmpty()
        val safeLinks = LinkSafetyHelper.sanitizeStoredLinks(profileLinks)
        try {
            val pubRef = db.collection("public_profiles").document(uid)
            val snap = pubRef.get().await()
            if (!snap.exists()) {
                pubRef.set(
                    mapOf(
                        "userId" to uid,
                        "username" to safeName,
                        "avatarUrl" to safeAvatar,
                        "profileLinks" to safeLinks,
                        "trakerCount" to 0L,
                        "trakingCount" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                @Suppress("UNCHECKED_CAST")
                val existingLinks = (snap.get("profileLinks") as? List<String>).orEmpty()
                if (snap.getString("username") != safeName ||
                    snap.getString("avatarUrl").orEmpty() != safeAvatar ||
                    existingLinks != safeLinks
                ) {
                    pubRef.update(
                        mapOf(
                            "username" to safeName,
                            "avatarUrl" to safeAvatar,
                            "profileLinks" to safeLinks,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "public_profiles/$uid")
        }
    }

    suspend fun updateUserProfile(
        username: String,
        bio: String,
        avatarUrl: String,
        profileLinks: List<String> = emptyList()
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = username.trim()
            val cleanBio = bio.trim()
            val cleanAvatar = avatarUrl.trim()
            val cleanLinks = LinkSafetyHelper.sanitizeStoredLinks(profileLinks)
            require(cleanName.length in 2..32) { "Username must be between 2 and 32 characters." }
            require(cleanBio.length <= 240) { "Biography must be 240 characters or fewer." }
            require(ImageMediaHelper.isValidAvatarValue(cleanAvatar)) {
                "Avatar must be a valid https:// URL or gallery photo."
            }
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "username" to cleanName,
                    "bio" to cleanBio,
                    "avatarUrl" to cleanAvatar,
                    "profileLinks" to cleanLinks,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            propagateCreatorProfileUpdates(
                uid = uid,
                newUsername = cleanName,
                newAvatarUrl = cleanAvatar,
                newProfileLinks = cleanLinks
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun propagateCreatorProfileUpdates(
        uid: String,
        newUsername: String,
        newAvatarUrl: String,
        newProfileLinks: List<String> = emptyList()
    ) {
        // 0. Sync minimal public creator profile
        syncPublicProfile(uid, newUsername, newAvatarUrl, newProfileLinks)

        // 1. Update creatorUsername on all existing artworks uploaded by this user
        try {
            val userArtworks = db.collection("artworks")
                .whereEqualTo("creatorId", uid)
                .get()
                .await()
            userArtworks.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                var changed = 0
                for (doc in chunk) {
                    if (doc.getString("creatorUsername") != newUsername ||
                        doc.getString("creatorAvatarUrl").orEmpty() != newAvatarUrl
                    ) {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "creatorUsername" to newUsername,
                                "creatorAvatarUrl" to newAvatarUrl,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        changed++
                    }
                }
                if (changed > 0) batch.commit().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "artworks")
        }

        // 2. Update creatorUsername & creatorAvatarUrl on the user's own saved copies of their posts
        try {
            val ownSaved = db.collection("users").document(uid).collection("saved")
                .whereEqualTo("creatorId", uid)
                .get()
                .await()
            ownSaved.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                var changed = 0
                for (doc in chunk) {
                    if (doc.getString("creatorUsername") != newUsername ||
                        doc.getString("creatorAvatarUrl").orEmpty() != newAvatarUrl
                    ) {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "creatorUsername" to newUsername,
                                "creatorAvatarUrl" to newAvatarUrl
                            )
                        )
                        changed++
                    }
                }
                if (changed > 0) batch.commit().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/saved")
        }

        // 3. Update authorUsername & authorAvatarUrl on all existing comments posted by this user
        try {
            val userComments = db.collection("comments")
                .whereEqualTo("authorId", uid)
                .get()
                .await()
            userComments.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                var changed = 0
                for (doc in chunk) {
                    if (doc.getString("authorUsername") != newUsername ||
                        doc.getString("authorAvatarUrl").orEmpty() != newAvatarUrl
                    ) {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "authorUsername" to newUsername,
                                "authorAvatarUrl" to newAvatarUrl,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        changed++
                    }
                }
                if (changed > 0) batch.commit().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "comments")
        }

        // 4. Update username & avatarUrl on leaderboard entries owned by this user
        try {
            val userEntries = db.collection("leaderboard_entries")
                .whereEqualTo("userId", uid)
                .get()
                .await()
            userEntries.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                var changed = 0
                for (doc in chunk) {
                    if (doc.getString("username") != newUsername ||
                        doc.getString("avatarUrl").orEmpty() != newAvatarUrl
                    ) {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "username" to newUsername,
                                "avatarUrl" to newAvatarUrl,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        changed++
                    }
                }
                if (changed > 0) batch.commit().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "leaderboard_entries")
        }
    }

    suspend fun updatePrivacySettings(
        privateAccount: Boolean,
        hideActivity: Boolean
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "privateAccount" to privateAccount,
                    "hideActivity" to hideActivity,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAgeAndFamilyMode(
        birthYear: Long,
        familyMode: Boolean,
        verificationSource: String = AgeSafetyPolicy.SOURCE_GOOGLE_OAUTH
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanYear = birthYear.toInt()
            require(AgeSafetyPolicy.isValidBirthYear(cleanYear)) {
                "Invalid birth year returned by Google."
            }
            val safeSource = when (verificationSource) {
                AgeSafetyPolicy.SOURCE_GOOGLE_OAUTH,
                AgeSafetyPolicy.SOURCE_GOOGLE_PLAY,
                AgeSafetyPolicy.SOURCE_MANUAL,
                AgeSafetyPolicy.SOURCE_UNSET -> verificationSource
                else -> AgeSafetyPolicy.SOURCE_GOOGLE_OAUTH
            }
            val effectiveFamilyMode = if (AgeSafetyPolicy.isAdult(birthYear)) familyMode else true
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "birthYear" to birthYear,
                    "ageVerificationSource" to if (birthYear == 0L) AgeSafetyPolicy.SOURCE_UNSET else safeSource,
                    "familyMode" to effectiveFamilyMode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordCopyrightStrike(
        matchedArtwork: ArtworkItem?,
        newStrikeCount: Long,
        matchReason: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val matchedTitle = matchedArtwork?.title?.take(100).orEmpty()
            val matchedCreator = matchedArtwork?.creatorUsername?.take(60).orEmpty()
            db.collection("users").document(uid).update(
                mapOf(
                    "copyrightStrikes" to newStrikeCount.coerceIn(1L, 4L),
                    "lastCopyrightMatchTitle" to matchedTitle,
                    "lastCopyrightMatchCreator" to matchedCreator,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Also record an immutable audit trail entry under /reports
            if (matchedArtwork != null) {
                try {
                    val reportRef = db.collection("reports").document()
                    reportRef.set(
                        mapOf(
                            "reporterId" to uid,
                            "artworkId" to matchedArtwork.id.take(128),
                            "artworkTitle" to matchedArtwork.title.take(80).ifBlank { "Artwork" },
                            "creatorId" to matchedArtwork.creatorId.take(128),
                            "reason" to ReportReason.COPYRIGHT.label,
                            "details" to "Auto-detected copy claim ($matchReason) — warning $newStrikeCount of 3.".take(500),
                            "status" to "pending",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (_: Exception) {
                    // Best-effort audit entry; strike counter update already succeeded
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatureStrike(
        newStrikeCount: Long,
        reason: String,
        artworkTitle: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "matureStrikes" to newStrikeCount.coerceIn(1L, 4L),
                    "lastMatureReason" to reason.take(160),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            try {
                val reportRef = db.collection("reports").document()
                reportRef.set(
                    mapOf(
                        "reporterId" to uid,
                        "artworkId" to "unflagged_mature_upload",
                        "artworkTitle" to artworkTitle.take(80).ifBlank { "Blocked upload" },
                        "creatorId" to uid,
                        "reason" to ReportReason.INAPPROPRIATE.label,
                        "details" to "Auto-detected unflagged 18+ upload ($reason) — strike $newStrikeCount of ${MatureEnforcement.MAX_WARNINGS}.".take(500),
                        "status" to "pending",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (_: Exception) {
                // Best-effort audit entry; strike counter update already succeeded
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun banAccountByEmail(email: String, reason: String): Result<Unit> {
        val normalizedHash = MatureEnforcement.hashEmail(email)
        if (normalizedHash.isBlank()) return Result.success(Unit)
        val path = "banned_accounts/$normalizedHash"
        return try {
            val uid = requireUserId()
            db.collection("banned_accounts").document(normalizedHash).set(
                mapOf(
                    "uid" to uid,
                    "reason" to reason.take(240).ifBlank { "Repeated unflagged 18+ content uploads." },
                    "bannedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun isAccountBanned(email: String): Boolean {
        val normalizedHash = MatureEnforcement.hashEmail(email)
        if (normalizedHash.isBlank()) return false
        return try {
            requireUserId()
            val snap = db.collection("banned_accounts").document(normalizedHash).get(Source.SERVER).await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    // --- Saved Post Collages / Collections ---

    suspend fun createSavedCollection(name: String, initialArtworkIds: List<String> = emptyList()): Result<String> {
        val cleanName = name.trim().take(40)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Collage name cannot be empty."))
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/collections"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("collections").document()
            path = "users/$uid/collections/${docRef.id}"
            val uniqueIds = initialArtworkIds.filter { it.isNotBlank() }.distinct().take(200)
            docRef.set(
                mapOf(
                    "name" to cleanName,
                    "artworkIds" to uniqueIds,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun renameSavedCollection(collectionId: String, newName: String): Result<Unit> {
        val cleanName = newName.trim().take(40)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Collage name cannot be empty."))
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/collections/$collectionId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/collections/$collectionId"
            db.collection("users").document(uid).collection("collections").document(collectionId).update(
                mapOf(
                    "name" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setArtworkInCollection(
        collectionId: String,
        artworkId: String,
        include: Boolean
    ): Result<Unit> {
        if (collectionId.isBlank() || artworkId.isBlank()) return Result.success(Unit)
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/collections/$collectionId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/collections/$collectionId"
            val docRef = db.collection("users").document(uid).collection("collections").document(collectionId)
            val snap = docRef.get().await()
            @Suppress("UNCHECKED_CAST")
            val currentIds = (snap.get("artworkIds") as? List<String>).orEmpty().toMutableList()
            if (include) {
                if (artworkId !in currentIds) {
                    if (currentIds.size >= 200) {
                        return Result.failure(IllegalStateException("A collage can hold up to 200 posts."))
                    }
                    currentIds.add(0, artworkId)
                }
            } else {
                currentIds.removeAll { it == artworkId }
            }
            docRef.update(
                mapOf(
                    "artworkIds" to currentIds,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedCollection(collectionId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/collections/$collectionId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/collections/$collectionId"
            db.collection("users").document(uid).collection("collections").document(collectionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Artwork CRUD & Media Storage ---

    suspend fun getArtworkMedia(artworkId: String): Result<ArtworkMedia?> {
        val path = "artwork_media/$artworkId"
        return try {
            requireUserId()
            val snap = db.collection("artwork_media").document(artworkId).get().await()
            val media = snap.toObject(ArtworkMedia::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(media)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun getExtraArtworkPhotos(artworkId: String): Result<List<String>> {
        val path = "artworks/$artworkId/photos"
        return try {
            requireUserId()
            val snapshot = db.collection("artworks")
                .document(artworkId)
                .collection("photos")
                .get()
                .await()
            val sorted = snapshot.documents
                .sortedBy { it.id.toIntOrNull() ?: 99 }
                .mapNotNull { it.getString("imageBase64")?.takeIf(String::isNotBlank) }
            Result.success(sorted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun newArtworkId(): String = db.collection("artworks").document().id

    suspend fun publishArtwork(
        title: String,
        description: String,
        category: ArtCategory,
        creatorUsername: String,
        creatorAvatarUrl: String = "",
        imageUrl: String,
        videoUrl: String = "",
        mediaType: String = "image",
        madeWithAi: Boolean = false,
        matureContent: Boolean = false,
        hashtags: List<String> = emptyList(),
        externalLink: String = "",
        mediaHash: String = "",
        perceptualHash: String = "",
        encodedMedia: EncodedUploadMedia? = null,
        extraEncodedPhotos: List<EncodedUploadMedia> = emptyList(),
        artworkIdOverride: String? = null,
        extraImageUrls: List<String> = emptyList(),
        storagePaths: List<String> = emptyList(),
        fileSizeBytes: Long = 0L,
        mimeType: String = "",
        durationSecOverride: Long = 0L,
        aspectRatioOverride: Double? = null
    ): Result<String> {
        var path = "artworks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            val cleanImageUrl = imageUrl.trim()
            val cleanVideoUrl = videoUrl.trim()
            val cleanExternalLink = LinkSafetyHelper.normalizeExternalUrlOrNull(externalLink).orEmpty()
            val isVideo = mediaType.equals("video", ignoreCase = true)
            val cleanCreator = creatorUsername.trim().ifBlank { "Artist" }.take(40)
            val safeExtras = if (isVideo) emptyList() else extraEncodedPhotos.take(5)
            val safeExtraUrls = if (isVideo) emptyList() else extraImageUrls.map { it.trim() }
                .filter { it.startsWith("https://") || it.startsWith("http://") }
                .take(5)
            val safeStoragePaths = storagePaths.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(7)

            require(cleanTitle.length in 2..80) { "Title must be between 2 and 80 characters." }
            require(cleanDesc.length <= 600) { "Description must be 600 characters or fewer." }
            if (isVideo) {
                require(encodedMedia != null || cleanVideoUrl.startsWith("https://") || cleanVideoUrl.startsWith("http://")) {
                    "Please choose a video from your gallery or provide a valid https:// video URL."
                }
            } else {
                require(encodedMedia != null || cleanImageUrl.startsWith("https://") || cleanImageUrl.startsWith("http://")) {
                    "Please choose an image from your gallery or provide a valid https:// image URL."
                }
            }

            val artworkRef = if (!artworkIdOverride.isNullOrBlank()) {
                db.collection("artworks").document(artworkIdOverride)
            } else {
                db.collection("artworks").document()
            }
            val artworkId = artworkRef.id
            path = artworkRef.path

            val hasInline = encodedMedia != null
            val aspectRatio = aspectRatioOverride ?: encodedMedia?.aspectRatio ?: if (isVideo) 1.33 else 0.78
            val durationSec = if (durationSecOverride > 0L) durationSecOverride else (encodedMedia?.durationSec ?: 0L)

            val cleanHashtags = hashtags
                .map { HashtagHelper.normalizeTag(it) }
                .filter { it.length >= 2 }
                .distinct()
                .take(HashtagHelper.MAX_HASHTAGS)

            val safeCreatorAvatar = creatorAvatarUrl.trim().takeIf { ImageMediaHelper.isValidAvatarValue(it) }.orEmpty()
            val artworkPayload = buildMap<String, Any> {
                put("creatorId", uid)
                put("creatorUsername", if (cleanCreator.length < 2) "Artist" else cleanCreator)
                if (safeCreatorAvatar.isNotEmpty()) {
                    put("creatorAvatarUrl", safeCreatorAvatar)
                }
                put("title", cleanTitle)
                put("description", cleanDesc)
                put("category", category.label)
                put("imageUrl", if (hasInline) "" else cleanImageUrl.take(1000))
                put("videoUrl", if (isVideo && !hasInline) cleanVideoUrl.take(1000) else "")
                put("mediaType", if (isVideo) "video" else "image")
                put("durationSec", durationSec.coerceIn(0L, 7200L))
                put("hasInlineMedia", hasInline)
                if (encodedMedia != null && encodedMedia.thumbnailBase64.isNotBlank()) {
                    put("thumbnailBase64", encodedMedia.thumbnailBase64)
                }
                if (safeExtras.isNotEmpty()) {
                    put("extraThumbnailsBase64", safeExtras.map { it.thumbnailBase64 }.filter { it.isNotBlank() })
                    put("photoCount", (1 + safeExtras.size).toLong())
                } else if (safeExtraUrls.isNotEmpty()) {
                    put("extraImageUrls", safeExtraUrls.map { it.take(1000) })
                    put("photoCount", (1 + safeExtraUrls.size).toLong())
                }
                if (safeStoragePaths.isNotEmpty()) {
                    put("storagePaths", safeStoragePaths)
                }
                if (fileSizeBytes > 0L) {
                    put("fileSizeBytes", fileSizeBytes.coerceAtMost(FirebaseStorageMediaUploader.MAX_VIDEO_UPLOAD_BYTES))
                }
                if (mimeType.isNotBlank()) {
                    put("mimeType", mimeType.take(64))
                }
                if (cleanExternalLink.isNotEmpty()) {
                    put("externalLink", cleanExternalLink)
                }
                put("aspectRatio", aspectRatio.coerceIn(0.45, 2.5))
                put("madeWithAi", madeWithAi)
                put("matureContent", matureContent)
                put("hashtags", cleanHashtags)
                val finalMediaHash = (encodedMedia?.mediaHash?.takeIf { it.isNotBlank() } ?: mediaHash).take(64)
                val finalPerceptualHash = (encodedMedia?.perceptualHash?.takeIf { it.isNotBlank() } ?: perceptualHash).take(16)
                if (finalMediaHash.isNotBlank()) {
                    put("mediaHash", finalMediaHash)
                }
                if (finalPerceptualHash.isNotBlank()) {
                    put("perceptualHash", finalPerceptualHash)
                }
                put("moderationStatus", "approved")
                put("likeCount", 0L)
                put("saveCount", 0L)
                put("reportCount", 0L)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            if (encodedMedia != null) {
                val mediaRef = db.collection("artwork_media").document(artworkId)
                val payloadMap = mapOf(
                    "creatorId" to uid,
                    "mimeType" to encodedMedia.mimeType,
                    "imageBase64" to encodedMedia.fullBase64,
                    "widthPx" to encodedMedia.widthPx.toLong(),
                    "heightPx" to encodedMedia.heightPx.toLong(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                mediaRef.set(payloadMap).await()
            }

            artworkRef.set(artworkPayload).await()

            // Store HD copies of additional carousel photos in /artworks/{artworkId}/photos/{index}
            safeExtras.forEachIndexed { idx, extra ->
                try {
                    artworkRef.collection("photos").document("${idx + 1}").set(
                        mapOf(
                            "creatorId" to uid,
                            "mimeType" to extra.mimeType,
                            "imageBase64" to extra.fullBase64,
                            "widthPx" to extra.widthPx.toLong(),
                            "heightPx" to extra.heightPx.toLong(),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (_: Exception) {
                    // Best-effort HD upload; compact preview thumbnail is already stored on artwork doc
                }
            }
            Result.success(artworkId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateArtwork(
        artworkId: String,
        title: String,
        description: String,
        category: ArtCategory,
        madeWithAi: Boolean = false,
        matureContent: Boolean = false,
        hashtags: List<String> = emptyList(),
        externalLink: String = ""
    ): Result<Unit> {
        val path = "artworks/$artworkId"
        return try {
            requireUserId()
            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            val cleanExternalLink = LinkSafetyHelper.normalizeExternalUrlOrNull(externalLink)
                ?: throw IllegalArgumentException("Please enter a valid https:// website link.")
            val cleanHashtags = hashtags
                .map { HashtagHelper.normalizeTag(it) }
                .filter { it.length >= 2 }
                .distinct()
                .take(HashtagHelper.MAX_HASHTAGS)
            require(cleanTitle.length in 2..80) { "Title must be between 2 and 80 characters." }
            require(cleanDesc.length <= 600) { "Description must be 600 characters or fewer." }
            db.collection("artworks").document(artworkId).update(
                mapOf(
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "category" to category.label,
                    "externalLink" to cleanExternalLink,
                    "madeWithAi" to madeWithAi,
                    "matureContent" to matureContent,
                    "hashtags" to cleanHashtags,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteArtwork(
        artworkId: String,
        hasInlineMedia: Boolean,
        storagePaths: List<String> = emptyList()
    ): Result<Unit> {
        val path = "artworks/$artworkId"
        return try {
            requireUserId()
            db.collection("artworks").document(artworkId).delete().await()
            if (hasInlineMedia) {
                try {
                    db.collection("artwork_media").document(artworkId).delete().await()
                } catch (_: Exception) {
                    // Best-effort cleanup if media was already absent
                }
            }
            for (i in 1..5) {
                try {
                    db.collection("artworks").document(artworkId).collection("photos").document("$i").delete().await()
                } catch (_: Exception) {
                }
            }
            if (storagePaths.isNotEmpty()) {
                FirebaseStorageMediaUploader.deletePaths(storagePaths)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Likes & Saves ---

    suspend fun toggleLike(
        artwork: ArtworkItem,
        currentlyLiked: Boolean
    ): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/likes/${artwork.id}"
        return try {
            val uid = requireUserId()
            val likeRef = db.collection("users").document(uid).collection("likes").document(artwork.id)
            if (currentlyLiked) {
                likeRef.delete().await()
            } else {
                likeRef.set(
                    mapOf(
                        "userId" to uid,
                        "artworkId" to artwork.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (!artwork.isShowcase) {
                val delta = if (currentlyLiked) {
                    if (artwork.likeCount > 0L) -1L else 0L
                } else 1L
                if (delta != 0L) {
                    try {
                        db.collection("artworks").document(artwork.id).update(
                            mapOf(
                                "likeCount" to FieldValue.increment(delta),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } catch (e: Exception) {
                        handleFirestoreError(e, OperationType.UPDATE, "artworks/${artwork.id}")
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSave(
        artwork: ArtworkItem,
        currentlySaved: Boolean
    ): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saved/${artwork.id}"
        return try {
            val uid = requireUserId()
            val saveRef = db.collection("users").document(uid).collection("saved").document(artwork.id)
            if (currentlySaved) {
                saveRef.delete().await()
            } else {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("artworkId", artwork.id)
                    put("title", artwork.title.take(80).ifBlank { "Untitled" })
                    put("creatorUsername", artwork.creatorUsername.take(40).ifBlank { "Artist" })
                    val safeSavedAvatar = artwork.creatorAvatarUrl.trim().takeIf { ImageMediaHelper.isValidAvatarValue(it) }.orEmpty()
                    if (safeSavedAvatar.isNotEmpty()) {
                        put("creatorAvatarUrl", safeSavedAvatar)
                    }
                    put("creatorId", artwork.creatorId.take(128))
                    put("category", ArtCategory.fromLabel(artwork.category).label)
                    put("imageUrl", artwork.imageUrl.take(1000))
                    put("videoUrl", artwork.videoUrl.take(1000))
                    put("mediaType", if (artwork.isVideo) "video" else "image")
                    put("durationSec", artwork.durationSec.coerceIn(0L, 7200L))
                    put("hasInlineMedia", artwork.hasInlineMedia)
                    if (artwork.thumbnailBase64.isNotBlank()) {
                        put("thumbnailBase64", artwork.thumbnailBase64)
                    }
                    if (artwork.extraThumbnailsBase64.isNotEmpty()) {
                        put("extraThumbnailsBase64", artwork.extraThumbnailsBase64.take(5))
                        put("photoCount", artwork.totalPhotos.toLong())
                    }
                    if (artwork.externalLink.isNotBlank()) {
                        LinkSafetyHelper.normalizeExternalUrlOrNull(artwork.externalLink)
                            ?.takeIf { it.isNotEmpty() }
                            ?.let { put("externalLink", it) }
                    }
                    put("aspectRatio", artwork.aspectRatio.toDouble().coerceIn(0.45, 2.5))
                    put("madeWithAi", artwork.madeWithAi)
                    put("matureContent", artwork.matureContent)
                    put(
                        "hashtags",
                        artwork.hashtags
                            .map { HashtagHelper.normalizeTag(it) }
                            .filter { it.length >= 2 }
                            .distinct()
                            .take(HashtagHelper.MAX_HASHTAGS)
                    )
                    put("showcase", artwork.isShowcase)
                    if (artwork.showcaseKey.isNotBlank()) {
                        put("showcaseKey", artwork.showcaseKey.take(64))
                    }
                    put("createdAt", FieldValue.serverTimestamp())
                }
                saveRef.set(payload).await()
            }

            if (!artwork.isShowcase) {
                val delta = if (currentlySaved) {
                    if (artwork.saveCount > 0L) -1L else 0L
                } else 1L
                if (delta != 0L) {
                    try {
                        db.collection("artworks").document(artwork.id).update(
                            mapOf(
                                "saveCount" to FieldValue.increment(delta),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } catch (e: Exception) {
                        handleFirestoreError(e, OperationType.UPDATE, "artworks/${artwork.id}")
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Safety: Blocking & Reporting ---

    suspend fun blockUser(blockedUserId: String, blockedUsername: String): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/blocked/$blockedUserId"
        return try {
            val uid = requireUserId()
            require(blockedUserId != uid) { "You cannot block your own account." }
            db.collection("users").document(uid).collection("blocked").document(blockedUserId).set(
                mapOf(
                    "userId" to uid,
                    "blockedUserId" to blockedUserId,
                    "blockedUsername" to blockedUsername.take(40).ifBlank { "Creator" },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(blockedUserId: String): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/blocked/$blockedUserId"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("blocked").document(blockedUserId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        artwork: ArtworkItem,
        reason: ReportReason,
        details: String
    ): Result<Unit> {
        var path = "reports"
        return try {
            val uid = requireUserId()
            val cleanDetails = details.trim().take(500)
            val reportRef = db.collection("reports").document()
            path = reportRef.path
            reportRef.set(
                mapOf(
                    "reporterId" to uid,
                    "artworkId" to artwork.id,
                    "artworkTitle" to artwork.title.take(80).ifBlank { "Artwork" },
                    "creatorId" to artwork.creatorId.take(128),
                    "reason" to reason.label,
                    "details" to cleanDetails,
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (!artwork.isShowcase) {
                val nextCount = artwork.reportCount + 1L
                val statusUpdate = if (nextCount >= 3L) "flagged" else "approved"
                try {
                    db.collection("artworks").document(artwork.id).update(
                        mapOf(
                            "reportCount" to FieldValue.increment(1L),
                            "moderationStatus" to statusUpdate,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.UPDATE, "artworks/${artwork.id}")
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Account Deletion ---

    suspend fun deleteAccountData(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val userArtworks = db.collection("artworks")
                .whereEqualTo("creatorId", uid).get().await()
            for (doc in userArtworks.documents) {
                val hasMedia = doc.getBoolean("hasInlineMedia") ?: false
                doc.reference.delete().await()
                if (hasMedia) {
                    try {
                        db.collection("artwork_media").document(doc.id).delete().await()
                    } catch (_: Exception) {
                        // Best-effort media removal
                    }
                }
            }
            val likes = db.collection("users").document(uid).collection("likes").get().await()
            for (doc in likes.documents) doc.reference.delete().await()

            val saved = db.collection("users").document(uid).collection("saved").get().await()
            for (doc in saved.documents) doc.reference.delete().await()

            val collections = db.collection("users").document(uid).collection("collections").get().await()
            for (doc in collections.documents) doc.reference.delete().await()

            val blocked = db.collection("users").document(uid).collection("blocked").get().await()
            for (doc in blocked.documents) doc.reference.delete().await()

            val userComments = db.collection("comments")
                .whereEqualTo("authorId", uid).get().await()
            for (doc in userComments.documents) doc.reference.delete().await()

            val userEntries = db.collection("leaderboard_entries")
                .whereEqualTo("userId", uid).get().await()
            for (doc in userEntries.documents) doc.reference.delete().await()

            val userVotes = db.collection("users").document(uid).collection("leaderboard_votes").get().await()
            for (doc in userVotes.documents) doc.reference.delete().await()

            val myTraking = db.collection("users").document(uid).collection("traking").get().await()
            for (doc in myTraking.documents) doc.reference.delete().await()

            val notifications = db.collection("users").document(uid).collection("notifications").get().await()
            for (doc in notifications.documents) doc.reference.delete().await()

            try {
                db.collection("public_profiles").document(uid).delete().await()
            } catch (_: Exception) {
                // Best-effort public profile removal
            }

            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    // --- Comments ---

    suspend fun addComment(
        artworkId: String,
        authorUsername: String,
        authorAvatarUrl: String = "",
        text: String
    ): Result<Unit> {
        var path = "comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            val cleanAuthor = authorUsername.trim().ifBlank { "Artist" }.take(40)
            val safeAuthorAvatar = authorAvatarUrl.trim().takeIf { ImageMediaHelper.isValidAvatarValue(it) }.orEmpty()
            require(artworkId.isNotBlank()) { "Invalid artwork ID." }
            require(cleanText.length in 1..500) { "Comment must be between 1 and 500 characters." }

            val docRef = db.collection("comments").document()
            path = docRef.path
            docRef.set(
                buildMap<String, Any> {
                    put("artworkId", artworkId)
                    put("authorId", uid)
                    put("authorUsername", if (cleanAuthor.length < 2) "Artist" else cleanAuthor)
                    if (safeAuthorAvatar.isNotEmpty()) {
                        put("authorAvatarUrl", safeAuthorAvatar)
                    }
                    put("text", cleanText)
                    put("moderationStatus", "approved")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateComment(commentId: String, text: String): Result<Unit> {
        val path = "comments/$commentId"
        return try {
            requireUserId()
            val cleanText = text.trim()
            require(commentId.isNotBlank()) { "Invalid comment ID." }
            require(cleanText.length in 1..500) { "Comment must be between 1 and 500 characters." }
            db.collection("comments").document(commentId).update(
                mapOf(
                    "text" to cleanText,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(commentId: String): Result<Unit> {
        val path = "comments/$commentId"
        return try {
            requireUserId()
            require(commentId.isNotBlank()) { "Invalid comment ID." }
            db.collection("comments").document(commentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Weekly Leaderboard ---

    fun observeLeaderboardEntries(weekId: String): Flow<List<LeaderboardEntry>> =
        db.collection("leaderboard_entries")
            .whereEqualTo("weekId", weekId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "leaderboard_entries", auth.currentUser?.uid)
                throw error
            }

    fun observeUserLeaderboardVotes(userId: String): Flow<Set<String>> =
        db.collection("users").document(userId).collection("leaderboard_votes")
            .snapshots()
            .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
            .catch { error ->
                logIfFirestoreError(error, OperationType.LIST, "users/$userId/leaderboard_votes", userId)
                throw error
            }

    suspend fun joinWeeklyLeaderboard(
        weekId: String,
        username: String,
        avatarUrl: String,
        tagline: String
    ): Result<Unit> {
        var path = "leaderboard_entries"
        return try {
            val uid = requireUserId()
            val entryId = WeeklyPeriodUtil.entryDocId(weekId, uid)
            path = "leaderboard_entries/$entryId"
            val cleanName = username.trim().ifBlank { "Artist" }.take(40)
            val safeAvatar = avatarUrl.trim().takeIf { ImageMediaHelper.isValidAvatarValue(it) }.orEmpty()
            val cleanTagline = tagline.trim().take(120)

            db.collection("leaderboard_entries").document(entryId).set(
                mapOf(
                    "weekId" to weekId,
                    "userId" to uid,
                    "username" to if (cleanName.length < 2) "Artist" else cleanName,
                    "avatarUrl" to safeAvatar,
                    "tagline" to cleanTagline,
                    "likeCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLeaderboardEntry(
        entryId: String,
        username: String,
        avatarUrl: String,
        tagline: String
    ): Result<Unit> {
        val path = "leaderboard_entries/$entryId"
        return try {
            requireUserId()
            val cleanName = username.trim().ifBlank { "Artist" }.take(40)
            val safeAvatar = avatarUrl.trim().takeIf { ImageMediaHelper.isValidAvatarValue(it) }.orEmpty()
            val cleanTagline = tagline.trim().take(120)

            db.collection("leaderboard_entries").document(entryId).update(
                mapOf(
                    "username" to if (cleanName.length < 2) "Artist" else cleanName,
                    "avatarUrl" to safeAvatar,
                    "tagline" to cleanTagline,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveWeeklyLeaderboard(entryId: String): Result<Unit> {
        val path = "leaderboard_entries/$entryId"
        return try {
            requireUserId()
            db.collection("leaderboard_entries").document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLeaderboardVote(
        entry: LeaderboardEntry,
        currentlyVoted: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "leaderboard_entries/${entry.id}"
        return try {
            val userId = requireUserId()
            require(userId != entry.userId) { "You cannot vote for your own entry." }

            val voteRef = db.collection("users").document(userId)
                .collection("leaderboard_votes").document(entry.id)

            if (currentlyVoted) {
                voteRef.delete().await()
            } else {
                voteRef.set(
                    mapOf(
                        "userId" to userId,
                        "entryId" to entry.id,
                        "weekId" to entry.weekId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val delta = if (currentlyVoted) {
                if (entry.likeCount > 0L) -1L else 0L
            } else 1L

            if (delta != 0L) {
                db.collection("leaderboard_entries").document(entry.id).update(
                    mapOf(
                        "likeCount" to FieldValue.increment(delta),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$path (voter=${uid ?: "none"})")
            Result.failure(e)
        }
    }

    // --- Trak (Follow) System ---

    suspend fun toggleTrak(
        targetUserId: String,
        targetUsername: String,
        targetAvatarUrl: String,
        myUsername: String,
        myAvatarUrl: String,
        currentlyTraking: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "none"}/traking/$targetUserId"
        return try {
            val myUid = requireUserId()
            require(targetUserId.isNotBlank() && targetUserId != myUid) {
                "You cannot Trak your own account."
            }
            val safeTargetName = targetUsername.trim().ifBlank { "Creator" }.take(40)
                .let { if (it.length < 2) "Creator" else it }
            val safeTargetAvatar = targetAvatarUrl.trim().takeIf { ImageMediaHelper.isValidAvatarValue(it) }.orEmpty()
            val safeMyName = myUsername.trim().ifBlank { "Artist" }.take(40)
                .let { if (it.length < 2) "Artist" else it }
            val safeMyAvatar = myAvatarUrl.trim().takeIf { ImageMediaHelper.isValidAvatarValue(it) }.orEmpty()

            val myTrakingRef = db.collection("users").document(myUid)
                .collection("traking").document(targetUserId)
            val targetTrakerRef = db.collection("public_profiles").document(targetUserId)
                .collection("trakers").document(myUid)

            if (currentlyTraking) {
                myTrakingRef.delete().await()
                try {
                    targetTrakerRef.delete().await()
                } catch (_: Exception) {
                }
            } else {
                myTrakingRef.set(
                    mapOf(
                        "userId" to myUid,
                        "targetUserId" to targetUserId,
                        "targetUsername" to safeTargetName,
                        "targetAvatarUrl" to safeTargetAvatar,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                targetTrakerRef.set(
                    mapOf(
                        "targetUserId" to targetUserId,
                        "followerUserId" to myUid,
                        "followerUsername" to safeMyName,
                        "followerAvatarUrl" to safeMyAvatar,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val delta = if (currentlyTraking) -1L else 1L

            // Best-effort counter update on target's public profile if it exists
            try {
                val targetPubRef = db.collection("public_profiles").document(targetUserId)
                val targetSnap = targetPubRef.get().await()
                if (targetSnap.exists()) {
                    val currentCount = targetSnap.getLong("trakerCount") ?: 0L
                    val nextCount = (currentCount + delta).coerceAtLeast(0L)
                    if (nextCount != currentCount) {
                        targetPubRef.update(
                            mapOf(
                                "trakerCount" to nextCount,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, "public_profiles/$targetUserId")
            }

            // Best-effort counter update on current user's public profile
            try {
                val myPubRef = db.collection("public_profiles").document(myUid)
                val mySnap = myPubRef.get().await()
                if (!mySnap.exists()) {
                    val userSnap = try {
                        db.collection("users").document(myUid).get().await()
                    } catch (_: Exception) {
                        null
                    }
                    val existingLinks = (userSnap?.get("profileLinks") as? List<*>)
                        ?.mapNotNull { it as? String }
                        .orEmpty()
                    syncPublicProfile(myUid, safeMyName, safeMyAvatar, existingLinks)
                }
                val latestSnap = myPubRef.get().await()
                if (latestSnap.exists()) {
                    val currentCount = latestSnap.getLong("trakingCount") ?: 0L
                    val nextCount = (currentCount + delta).coerceAtLeast(0L)
                    if (nextCount != currentCount) {
                        myPubRef.update(
                            mapOf(
                                "trakingCount" to nextCount,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, "public_profiles/$myUid")
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Per-User Notification Inbox (3-Day Auto-Expiration) ---

    suspend fun saveNotification(notification: UserNotification): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications"
        return try {
            val uid = requireUserId()
            val safeId = notification.id
                .trim()
                .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                .take(128)
                .ifEmpty { "notif_${System.currentTimeMillis()}" }
            path = "users/$uid/notifications/$safeId"
            val docRef = db.collection("users").document(uid).collection("notifications").document(safeId)
            if (docRef.get().await().exists()) {
                return Result.success(Unit)
            }

            val createdMs = notification.createdAtMs.takeIf { it > 0L } ?: System.currentTimeMillis()
            val expiresMs = notification.expiresAtMs.takeIf { it > createdMs }
                ?: (createdMs + NotificationTtlPolicy.THREE_DAYS_MS)
            val safeType = when (notification.type) {
                NotificationTtlPolicy.TYPE_FOLLOWING_POST,
                NotificationTtlPolicy.TYPE_REMINDER,
                NotificationTtlPolicy.TYPE_SYSTEM -> notification.type
                else -> NotificationTtlPolicy.TYPE_SYSTEM
            }
            val safeTitle = notification.title.trim().ifBlank { "Artspace update" }.take(100)
            val safeBody = notification.body.trim().ifBlank { "Open Artspace to view." }.take(240)
            val safeCreatorAvatar = notification.creatorAvatarUrl.trim()
                .takeIf { ImageMediaHelper.isValidAvatarValue(it) }
                .orEmpty()
            val safeImageUrl = notification.artworkImageUrl.trim().take(1000)
                .let { if (it.startsWith("https://") || it.startsWith("http://")) it else "" }
            val safeThumb = notification.artworkThumbnailBase64.trim()
                .takeIf { it.isNotEmpty() && it.length <= 160000 }
                .orEmpty()

            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("type", safeType)
                put("title", safeTitle)
                put("body", safeBody)
                if (notification.creatorId.isNotBlank()) {
                    put("creatorId", notification.creatorId.trim().take(128))
                }
                if (notification.creatorUsername.isNotBlank()) {
                    put("creatorUsername", notification.creatorUsername.trim().take(40))
                }
                if (safeCreatorAvatar.isNotEmpty()) {
                    put("creatorAvatarUrl", safeCreatorAvatar)
                }
                if (notification.artworkId.isNotBlank()) {
                    put("artworkId", notification.artworkId.trim().take(128))
                }
                if (notification.artworkTitle.isNotBlank()) {
                    put("artworkTitle", notification.artworkTitle.trim().take(80))
                }
                if (safeThumb.isNotEmpty()) {
                    put("artworkThumbnailBase64", safeThumb)
                }
                if (safeImageUrl.isNotEmpty()) {
                    put("artworkImageUrl", safeImageUrl)
                }
                put("read", notification.read)
                put("createdAtMs", createdMs)
                put("expiresAtMs", expiresMs)
                put("createdAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String, read: Boolean = true): Result<Unit> {
        if (notificationId.isBlank()) return Result.success(Unit)
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/notifications/$notificationId"
            db.collection("users").document(uid).collection("notifications")
                .document(notificationId)
                .update("read", read)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(notificationIds: List<String>): Result<Unit> {
        val ids = notificationIds.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return Result.success(Unit)
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications"
        return try {
            val uid = requireUserId()
            path = "users/$uid/notifications"
            ids.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    val ref = db.collection("users").document(uid).collection("notifications").document(id)
                    batch.update(ref, "read", true)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> {
        if (notificationId.isBlank()) return Result.success(Unit)
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/notifications/$notificationId"
            db.collection("users").document(uid).collection("notifications")
                .document(notificationId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNotifications(notificationIds: List<String>): Result<Unit> {
        val ids = notificationIds.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return Result.success(Unit)
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notifications"
        return try {
            val uid = requireUserId()
            path = "users/$uid/notifications"
            ids.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    val ref = db.collection("users").document(uid).collection("notifications").document(id)
                    batch.delete(ref)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}

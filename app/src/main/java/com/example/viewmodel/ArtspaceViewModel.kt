package com.example.viewmodel

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AppSound
import com.example.data.ArtspaceRepository
import com.example.data.BirthdayAuthResult
import com.example.data.CopyrightDetector
import com.example.data.CopyrightWarningState
import com.example.data.FirebaseStorageMediaUploader
import com.example.data.GuestLocalStore
import com.example.data.GoogleAgeCheckOutcome
import com.example.data.GoogleAgeVerificationManager
import com.example.data.ImageMediaHelper
import com.example.data.LinkSafetyHelper
import com.example.data.MatureContentDetector
import com.example.data.MatureEnforcement
import com.example.data.MatureScanResult
import com.example.data.MatureWarningState
import com.example.data.NotificationSeenStore
import com.example.data.OnboardingPreferences
import com.example.data.ViewHistoryStore
import com.example.data.friendlyErrorMessage
import com.example.model.AgeSafetyPolicy
import com.example.model.ArtCategory
import com.example.model.Artwork
import com.example.model.ArtworkComment
import com.example.model.ArtworkItem
import com.example.model.BlockedUser
import com.example.model.ContentReport
import com.example.model.HashtagCategory
import com.example.model.HashtagHelper
import com.example.model.HomeFeedOrdering
import com.example.model.LeaderboardEntry
import com.example.model.NotificationTtlPolicy
import com.example.model.PublicProfile
import com.example.model.RankedLeaderboardEntry
import com.example.model.ReportReason
import com.example.model.SavedArtwork
import com.example.model.SavedCollection
import com.example.model.ShowcaseCatalog
import com.example.model.TrakerEntry
import com.example.model.TrakingEntry
import com.example.model.UiState
import com.example.model.UserNotification
import com.example.model.UserProfile
import com.example.model.WeeklyPeriodUtil
import com.example.model.toUiItem
import com.example.notifications.ArtspaceNotificationManager
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.storage.UploadTask
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UploadProgressState(
    val phaseLabel: String,
    val bytesTransferred: Long = 0L,
    val totalBytes: Long = 0L,
    val fraction: Float? = null
)

class ArtspaceViewModel(
    private val repository: ArtspaceRepository?,
    private val guestStore: GuestLocalStore? = null,
    private val viewHistoryStore: ViewHistoryStore? = null,
    val currentUserId: String,
    private val authDisplayName: String?,
    private val authEmail: String?,
    private val authPhotoUrl: String?,
    private val appContext: Context? = null
) : ViewModel() {

    val isGuestMode: Boolean = guestStore != null
    private val seenStore: NotificationSeenStore? =
        appContext?.applicationContext?.let { NotificationSeenStore(it) }
    private val inMemoryHandledArtworks = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private val inMemoryImportedReminders = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private val _clockTickMs = MutableStateFlow(System.currentTimeMillis())
    private val _notificationsLoaded = MutableStateFlow(guestStore != null)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _soundEvents = MutableSharedFlow<AppSound>(extraBufferCapacity = 16)
    val soundEvents: SharedFlow<AppSound> = _soundEvents.asSharedFlow()

    private val _savedPopupEvents = MutableSharedFlow<Long>(extraBufferCapacity = 8)
    val savedPopupEvents: SharedFlow<Long> = _savedPopupEvents.asSharedFlow()

    private suspend fun emitFeedback(message: String, sound: AppSound) {
        _soundEvents.emit(sound)
        _events.emit(message)
    }

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _userInterests = MutableStateFlow<Set<String>>(emptySet())
    val userInterests: StateFlow<Set<String>> = _userInterests.asStateFlow()

    fun loadUserInterests(context: Context, userId: String) {
        if (userId.isNotBlank()) {
            _userInterests.value = OnboardingPreferences.getSavedInterests(context, userId)
        }
    }

    fun saveUserInterests(context: Context, userId: String, interests: Set<String>) {
        _userInterests.value = interests
        if (userId.isNotBlank()) {
            OnboardingPreferences.saveInterests(context, userId, interests)
        }
    }

    private val _selectedCategory = MutableStateFlow<ArtCategory?>(null)
    val selectedCategory: StateFlow<ArtCategory?> = _selectedCategory.asStateFlow()

    private val _selectedHashtag = MutableStateFlow<String?>(null)
    val selectedHashtag: StateFlow<String?> = _selectedHashtag.asStateFlow()

    private val _isUploading = MutableStateFlow(false)
    val isUploading: StateFlow<Boolean> = _isUploading.asStateFlow()

    private val _isActionBusy = MutableStateFlow(false)
    val isActionBusy: StateFlow<Boolean> = _isActionBusy.asStateFlow()

    private val _isPostingComment = MutableStateFlow(false)
    val isPostingComment: StateFlow<Boolean> = _isPostingComment.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _refreshVersion = MutableStateFlow(0)
    val refreshVersion: StateFlow<Int> = _refreshVersion.asStateFlow()

    private val _showcaseShuffleSeed = MutableStateFlow(0L)
    private val _manuallyFetchedArtworks = MutableStateFlow<List<ArtworkItem>?>(null)

    private val _localViewCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val viewCountsFlow: StateFlow<Map<String, Int>> =
        viewHistoryStore?.viewCounts ?: _localViewCounts.asStateFlow()

    fun recordArtworkView(artworkId: String) {
        if (artworkId.isBlank()) return
        if (viewHistoryStore != null) {
            viewHistoryStore.recordView(artworkId)
        } else {
            val next = _localViewCounts.value.toMutableMap()
            next[artworkId] = (next[artworkId] ?: 0) + 1
            _localViewCounts.value = next
        }
    }

    // Cache of full-resolution base64 media fetched on demand for Artwork Details screen
    private val _fullMediaCache = MutableStateFlow<Map<String, String>>(emptyMap())
    val fullMediaCache: StateFlow<Map<String, String>> = _fullMediaCache.asStateFlow()

    // Cache of extra HD carousel photos (/artworks/{id}/photos/{index})
    private val _extraPhotosCache = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val extraPhotosCache: StateFlow<Map<String, List<String>>> = _extraPhotosCache.asStateFlow()

    private val _loadingMediaId = MutableStateFlow<String?>(null)
    val loadingMediaId: StateFlow<String?> = _loadingMediaId.asStateFlow()

    private val _copyrightWarning = MutableStateFlow<CopyrightWarningState?>(null)
    val copyrightWarning: StateFlow<CopyrightWarningState?> = _copyrightWarning.asStateFlow()

    private val _matureWarning = MutableStateFlow<MatureWarningState?>(null)
    val matureWarning: StateFlow<MatureWarningState?> = _matureWarning.asStateFlow()

    private val _isCheckingGoogleAge = MutableStateFlow(false)
    val isCheckingGoogleAge: StateFlow<Boolean> = _isCheckingGoogleAge.asStateFlow()

    private val _googleAgeCheckMessage = MutableStateFlow<String?>(null)
    val googleAgeCheckMessage: StateFlow<String?> = _googleAgeCheckMessage.asStateFlow()

    private val _isScanningContent = MutableStateFlow(false)
    val isScanningContent: StateFlow<Boolean> = _isScanningContent.asStateFlow()

    private val _uploadError = MutableStateFlow<String?>(null)
    val uploadError: StateFlow<String?> = _uploadError.asStateFlow()

    private val _uploadProgress = MutableStateFlow<UploadProgressState?>(null)
    val uploadProgress: StateFlow<UploadProgressState?> = _uploadProgress.asStateFlow()

    private var activeUploadJob: Job? = null
    private var activeUploadTask: UploadTask? = null

    private val _isNewAccountCreated = MutableStateFlow<Boolean?>(null)
    val isNewAccountCreated: StateFlow<Boolean?> = _isNewAccountCreated.asStateFlow()

    private var autoGoogleAgeCheckAttempted = false

    fun clearUploadError() {
        _uploadError.value = null
    }

    fun cancelUpload() {
        val hadUpload = _isUploading.value || activeUploadJob != null || activeUploadTask != null
        if (!hadUpload) return
        try {
            activeUploadTask?.cancel()
        } catch (_: Exception) {
        }
        activeUploadTask = null
        activeUploadJob?.cancel()
        activeUploadJob = null
        _isScanningContent.value = false
        _uploadProgress.value = null
        _isUploading.value = false
        _uploadError.value = null
        viewModelScope.launch {
            emitFeedback("Upload cancelled.", AppSound.CANCEL)
        }
    }

    fun dismissCopyrightWarning() {
        _copyrightWarning.value = null
    }

    fun dismissMatureWarning() {
        _matureWarning.value = null
    }

    val currentUserEmail: String = if (isGuestMode) "" else authEmail.orEmpty()

    init {
        if (repository != null) {
            viewModelScope.launch {
                repository.ensureUserProfile(
                    defaultDisplayName = authDisplayName ?: authEmail?.substringBefore("@"),
                    defaultAvatarUrl = authPhotoUrl
                ).onSuccess { isNewAccount ->
                    _isNewAccountCreated.value = isNewAccount
                }.onFailure { error ->
                    _isNewAccountCreated.value = false
                    Log.w(TAG, "Profile bootstrap failed", error)
                }
            }
        }
    }

    val userProfile: StateFlow<UiState<UserProfile?>> =
        if (guestStore != null) {
            guestStore.profile
                .map<UserProfile, UiState<UserProfile?>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(guestStore.profile.value))
        } else {
            repository!!.observeUserProfile(currentUserId)
                .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
                .catch { error -> handleStreamError(error, "Unable to load profile.") { emit(it) } }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
        }

    val isFamilyModeActive: StateFlow<Boolean> = userProfile
        .map { state ->
            val profile = (state as? UiState.Success)?.data
            AgeSafetyPolicy.isFamilyModeEnforced(profile)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    private val approvedArtworksStream: StateFlow<UiState<List<ArtworkItem>>> =
        if (guestStore != null) {
            guestStore.artworks
                .map<List<ArtworkItem>, UiState<List<ArtworkItem>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(guestStore.artworks.value))
        } else {
            repository!!.observeApprovedArtworks()
                .onEach { _manuallyFetchedArtworks.value = null }
                .map<List<Artwork>, UiState<List<ArtworkItem>>> { list -> UiState.Success(list.map { it.toUiItem() }) }
                .catch { error -> handleStreamError(error, "Unable to load artworks.") { emit(it) } }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
        }

    private fun applyLiveOwnerUsername(
        items: List<ArtworkItem>,
        profileState: UiState<UserProfile?>
    ): List<ArtworkItem> {
        val profile = (profileState as? UiState.Success)?.data
        val liveName = profile?.username?.trim().orEmpty()
        val liveAvatar = profile?.avatarUrl?.trim().orEmpty()
        if (liveName.length < 2 && liveAvatar.isEmpty()) return items
        return items.map { item ->
            if (!item.isShowcase && item.creatorId == currentUserId) {
                val resolvedName = if (liveName.length >= 2) liveName else item.creatorUsername
                val resolvedAvatar = if (liveAvatar.isNotEmpty() || profile != null) liveAvatar else item.creatorAvatarUrl
                if (resolvedName != item.creatorUsername || resolvedAvatar != item.creatorAvatarUrl) {
                    item.copy(creatorUsername = resolvedName, creatorAvatarUrl = resolvedAvatar)
                } else item
            } else item
        }
    }

    val userArtworks: StateFlow<UiState<List<ArtworkItem>>> =
        combine(
            if (guestStore != null) {
                guestStore.artworks.map<List<ArtworkItem>, UiState<List<ArtworkItem>>> { UiState.Success(it) }
            } else {
                repository!!.observeUserArtworks(currentUserId)
                    .map<List<Artwork>, UiState<List<ArtworkItem>>> { list -> UiState.Success(list.map { it.toUiItem() }) }
                    .catch { error -> handleStreamError(error, "Unable to load your uploads.") { emit(it) } }
            },
            userProfile
        ) { state, profileState ->
            when (state) {
                is UiState.Success -> UiState.Success(applyLiveOwnerUsername(state.data, profileState))
                else -> state
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            if (guestStore != null) UiState.Success(guestStore.artworks.value) else UiState.Loading
        )

    val likedIds: StateFlow<Set<String>> =
        if (guestStore != null) {
            guestStore.likedIds
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), guestStore.likedIds.value)
        } else {
            repository!!.observeLikedIds(currentUserId)
                .catch { error ->
                    if (isPureCancellation(error)) throw error
                    Log.w(TAG, "Error observing likes", error)
                    emit(emptySet())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())
        }

    val savedArtworks: StateFlow<UiState<List<ArtworkItem>>> =
        combine(
            if (guestStore != null) {
                guestStore.savedArtworks.map<List<ArtworkItem>, UiState<List<ArtworkItem>>> { UiState.Success(it) }
            } else {
                repository!!.observeSavedArtworks(currentUserId)
                    .map<List<SavedArtwork>, UiState<List<ArtworkItem>>> { list ->
                        UiState.Success(list.map { it.toUiItem() })
                    }
                    .catch { error -> handleStreamError(error, "Unable to load saved artwork.") { emit(it) } }
            },
            userProfile
        ) { state, profileState ->
            val profile = (profileState as? UiState.Success)?.data
            val familyOn = AgeSafetyPolicy.isFamilyModeEnforced(profile)
            when (state) {
                is UiState.Success -> {
                    val liveList = applyLiveOwnerUsername(state.data, profileState)
                    UiState.Success(
                        if (familyOn) liveList.filterNot { it.matureContent } else liveList
                    )
                }
                else -> state
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            if (guestStore != null) UiState.Success(guestStore.savedArtworks.value) else UiState.Loading
        )

    val savedIds: StateFlow<Set<String>> = savedArtworks
        .map { state ->
            if (state is UiState.Success) state.data.map { it.id }.toSet() else emptySet()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val savedCollections: StateFlow<List<SavedCollection>> =
        if (guestStore != null) {
            guestStore.savedCollections
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    guestStore.savedCollections.value
                )
        } else {
            repository!!.observeSavedCollections(currentUserId)
                .catch { error ->
                    if (isPureCancellation(error)) throw error
                    Log.w(TAG, "Error observing saved collections", error)
                    emit(emptyList())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
        }

    val blockedUsers: StateFlow<List<BlockedUser>> =
        if (guestStore != null) {
            guestStore.blockedUsers
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), guestStore.blockedUsers.value)
        } else {
            repository!!.observeBlockedUsers(currentUserId)
                .catch { error ->
                    if (isPureCancellation(error)) throw error
                    Log.w(TAG, "Error observing blocked users", error)
                    emit(emptyList())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
        }

    val userReports: StateFlow<List<ContentReport>> =
        if (guestStore != null) {
            guestStore.reports
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), guestStore.reports.value)
        } else {
            repository!!.observeUserReports(currentUserId)
                .catch { error ->
                    if (isPureCancellation(error)) throw error
                    Log.w(TAG, "Error observing reports", error)
                    emit(emptyList())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
        }

    val leaderboardVoteIds: StateFlow<Set<String>> =
        if (guestStore != null) {
            MutableStateFlow(emptySet<String>()).asStateFlow()
        } else {
            repository!!.observeUserLeaderboardVotes(currentUserId)
                .catch { error ->
                    if (isPureCancellation(error)) throw error
                    Log.w(TAG, "Error observing leaderboard votes", error)
                    emit(emptySet())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())
        }

    val myPublicProfile: StateFlow<PublicProfile?> =
        if (guestStore != null) {
            MutableStateFlow<PublicProfile?>(null).asStateFlow()
        } else {
            repository!!.observePublicProfile(currentUserId)
                .catch { error ->
                    if (isPureCancellation(error)) throw error
                    Log.w(TAG, "Error observing own public profile", error)
                    emit(null)
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)
        }

    val myTrakers: StateFlow<List<TrakerEntry>> =
        if (guestStore != null) {
            MutableStateFlow(emptyList<TrakerEntry>()).asStateFlow()
        } else {
            repository!!.observeTrakers(currentUserId)
                .catch { error ->
                    if (isPureCancellation(error)) throw error
                    Log.w(TAG, "Error observing own trakers", error)
                    emit(emptyList())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
        }

    val myTraking: StateFlow<List<TrakingEntry>> =
        if (guestStore != null) {
            guestStore.traking
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), guestStore.traking.value)
        } else {
            repository!!.observeMyTraking(currentUserId)
                .catch { error ->
                    if (isPureCancellation(error)) throw error
                    Log.w(TAG, "Error observing traking list", error)
                    emit(emptyList())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
        }

    val myTrakingIds: StateFlow<Set<String>> = myTraking
        .map { list -> list.map { it.targetUserId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    private val rawNotifications: StateFlow<List<UserNotification>> =
        if (guestStore != null) {
            guestStore.notifications
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), guestStore.notifications.value)
        } else {
            repository!!.observeNotifications(currentUserId)
                .onEach { _notificationsLoaded.value = true }
                .catch { error ->
                    _notificationsLoaded.value = true
                    if (isPureCancellation(error)) throw error
                    Log.w(TAG, "Error observing notifications", error)
                    emit(emptyList())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
        }

    val notifications: StateFlow<List<UserNotification>> =
        combine(rawNotifications, _clockTickMs) { list, nowMs ->
            list.filterNot { NotificationTtlPolicy.isExpired(it, nowMs) }
                .sortedByDescending { NotificationTtlPolicy.effectiveCreatedAtMs(it, nowMs) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val unreadNotificationCount: StateFlow<Int> =
        notifications
            .map { list -> list.count { !it.read } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    init {
        startNotificationObservers()
    }

    /**
     * Merged gallery feed:
     * - Initial load shows today's uploads first, then earlier uploads, then curated showcase.
     * - Manual refresh shuffles ALL posts randomly weighted by the user's most-viewed posts.
     */
    val galleryFeed: StateFlow<UiState<List<ArtworkItem>>> = combine(
        approvedArtworksStream,
        blockedUsers,
        ShowcaseCatalog.curatedPostsFlow,
        _manuallyFetchedArtworks,
        _showcaseShuffleSeed
    ) { artState, blocked, curatedPosts, manualSnapshot, shuffleSeed ->
        val blockedSet = blocked.map { it.blockedUserId }.toSet()
        val showcaseItems = ShowcaseCatalog.withCuratedPosts(curatedPosts)
            .filterNot { it.creatorId in blockedSet }
        val communityItems = when {
            manualSnapshot != null -> manualSnapshot
            artState is UiState.Success -> artState.data
            else -> emptyList()
        }.filterNot { it.creatorId in blockedSet }

        val todayStartMs = HomeFeedOrdering.startOfTodayEpochMs()
        UiState.Success(
            HomeFeedOrdering.sortTodayFirst(
                communityItems = communityItems,
                showcaseItems = showcaseItems,
                todayStartMs = todayStartMs,
                showcaseShuffleSeed = shuffleSeed,
                viewCounts = viewCountsFlow.value
            )
        )
    }.combine(userProfile) { state, profileState ->
        val profile = (profileState as? UiState.Success)?.data
        val familyOn = AgeSafetyPolicy.isFamilyModeEnforced(profile)
        when (state) {
            is UiState.Success -> {
                val liveList = applyLiveOwnerUsername(state.data, profileState)
                UiState.Success(
                    if (familyOn) liveList.filterNot { it.matureContent } else liveList
                )
            }
            else -> state
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun refreshHomeFeed(silent: Boolean = false) {
        if (!silent && _isRefreshing.value) return
        viewModelScope.launch {
            if (silent) {
                _showcaseShuffleSeed.value = System.nanoTime()
                _refreshVersion.value = _refreshVersion.value + 1
                if (guestStore != null) {
                    guestStore.reloadArtworksFromDisk()
                    _manuallyFetchedArtworks.value = guestStore.artworks.value
                } else if (repository != null) {
                    repository.fetchApprovedArtworksOnce()
                        .onSuccess { list ->
                            _manuallyFetchedArtworks.value = list.map { it.toUiItem() }
                        }
                        .onFailure { error ->
                            if (error is CancellationException) throw error
                            Log.w(TAG, "Category refresh failed", error)
                        }
                }
                return@launch
            }

            _isRefreshing.value = true
            val startedAt = System.currentTimeMillis()

            if (guestStore != null) {
                guestStore.reloadArtworksFromDisk()
                _manuallyFetchedArtworks.value = guestStore.artworks.value
            } else if (repository != null) {
                repository.fetchApprovedArtworksOnce()
                    .onSuccess { list ->
                        _manuallyFetchedArtworks.value = list.map { it.toUiItem() }
                    }
                    .onFailure { error ->
                        if (error is CancellationException) throw error
                        Log.w(TAG, "Home feed refresh failed", error)
                    }
            }

            val elapsed = System.currentTimeMillis() - startedAt
            val minSpinnerDurationMs = 500L
            if (elapsed < minSpinnerDurationMs) {
                delay(minSpinnerDurationMs - elapsed)
            }

            _showcaseShuffleSeed.value = System.nanoTime()
            _refreshVersion.value = _refreshVersion.value + 1
            _isRefreshing.value = false
        }
    }

    val trendingHashtagCategories: StateFlow<List<HashtagCategory>> = galleryFeed
        .map { state ->
            when (state) {
                is UiState.Success -> HashtagHelper.trendingCategories(state.data)
                else -> emptyList()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: ArtCategory?) {
        _selectedCategory.value = category
        if (category != null) {
            _selectedHashtag.value = null
        }
    }

    fun selectHashtag(tag: String?) {
        val clean = tag?.let { HashtagHelper.normalizeTag(it).takeIf(String::isNotEmpty) }
        _selectedHashtag.value = clean
        if (clean != null) {
            _selectedCategory.value = null
        }
    }

    fun findArtworkById(artworkId: String): ArtworkItem? {
        val profile = (userProfile.value as? UiState.Success)?.data
        val familyOn = AgeSafetyPolicy.isFamilyModeEnforced(profile)
        val candidate = ((galleryFeed.value as? UiState.Success)?.data.orEmpty().firstOrNull { it.id == artworkId })
            ?: ((userArtworks.value as? UiState.Success)?.data.orEmpty().firstOrNull { it.id == artworkId })
            ?: ((savedArtworks.value as? UiState.Success)?.data.orEmpty().firstOrNull { it.id == artworkId })
            ?: ShowcaseCatalog.items.firstOrNull { it.id == artworkId }
            ?: return null
        if (familyOn && candidate.matureContent && candidate.creatorId != currentUserId) {
            return null
        }
        return candidate
    }

    fun loadFullMediaIfNeeded(artwork: ArtworkItem) {
        val needsPrimary = artwork.hasInlineMedia && !_fullMediaCache.value.containsKey(artwork.id)
        val needsExtras = artwork.isMultiPhoto && !_extraPhotosCache.value.containsKey(artwork.id)
        if (!needsPrimary && !needsExtras) return
        if (_loadingMediaId.value == artwork.id) return
        viewModelScope.launch {
            _loadingMediaId.value = artwork.id
            if (needsPrimary) {
                if (guestStore != null) {
                    val b64 = guestStore.getFullMediaBase64(artwork.id)
                    if (!b64.isNullOrBlank()) {
                        _fullMediaCache.value = _fullMediaCache.value + (artwork.id to b64)
                    }
                } else {
                    repository?.getArtworkMedia(artwork.id)
                        ?.onSuccess { media ->
                            if (media != null && media.imageBase64.isNotBlank()) {
                                _fullMediaCache.value = _fullMediaCache.value + (artwork.id to media.imageBase64)
                            }
                        }
                }
            }
            if (needsExtras) {
                if (guestStore != null) {
                    val extras = guestStore.getExtraPhotosBase64(artwork.id)
                    if (extras.isNotEmpty()) {
                        _extraPhotosCache.value = _extraPhotosCache.value + (artwork.id to extras)
                    }
                } else {
                    repository?.getExtraArtworkPhotos(artwork.id)
                        ?.onSuccess { extras ->
                            if (extras.isNotEmpty()) {
                                _extraPhotosCache.value = _extraPhotosCache.value + (artwork.id to extras)
                            }
                        }
                }
            }
            _loadingMediaId.value = null
        }
    }

    fun publishArtwork(
        context: Context,
        selectedImageUri: Uri?,
        extraImageUris: List<Uri> = emptyList(),
        imageUrl: String,
        videoUrl: String = "",
        isVideo: Boolean = false,
        title: String,
        description: String,
        category: ArtCategory,
        madeWithAi: Boolean = false,
        matureContent: Boolean = false,
        hashtags: List<String> = emptyList(),
        externalLink: String = "",
        onPublished: (String) -> Unit
    ) {
        if (_isUploading.value) return
        val job = viewModelScope.launch {
            _isUploading.value = true
            _uploadError.value = null
            _uploadProgress.value = UploadProgressState(phaseLabel = "Preparing upload…", fraction = null)
            val uploadedStoragePaths = mutableListOf<String>()
            var committedToFirestore = false
            try {
                val activeProfile = (userProfile.value as? UiState.Success)?.data
                val canPostMature = AgeSafetyPolicy.canUploadMature(activeProfile)
                val normalizedLink = LinkSafetyHelper.normalizeExternalUrlOrNull(externalLink)
                if (normalizedLink == null) {
                    val msg = "Please enter a valid https:// website link."
                    _uploadError.value = msg
                    emitFeedback(msg, AppSound.DENIED)
                    return@launch
                }
                if (matureContent && !canPostMature) {
                    val message = if (activeProfile != null && AgeSafetyPolicy.isUnder18(activeProfile.birthYear)) {
                        "18+ uploads are restricted for users under 18."
                    } else {
                        "Please verify you are 18+ in Settings before uploading mature content."
                    }
                    _uploadError.value = message
                    emitFeedback(message, AppSound.DENIED)
                    return@launch
                }
                if (!canPostMature && AgeSafetyPolicy.hasMatureKeywords(title, description, hashtags)) {
                    val msg = "18+ mature terms are restricted unless your account is verified 18+."
                    _uploadError.value = msg
                    emitFeedback(msg, AppSound.DENIED)
                    return@launch
                }

                val useCloudStorage = guestStore == null && selectedImageUri != null
                if (useCloudStorage) {
                    // --- Signed-in Firebase Cloud Storage path (NO media blobs in Firestore) ---
                    val primaryUri = selectedImageUri!!
                    val primaryMetaResult = if (isVideo) {
                        FirebaseStorageMediaUploader.extractVideoMetadata(context, primaryUri)
                    } else {
                        FirebaseStorageMediaUploader.extractImageMetadata(context, primaryUri)
                    }
                    val primaryMeta = primaryMetaResult.getOrElse { err ->
                        val msg = FirebaseStorageMediaUploader.friendlyErrorMessage(
                            err,
                            if (isVideo) "Could not read selected video." else "Could not read selected image."
                        )
                        _uploadError.value = msg
                        emitFeedback(msg, AppSound.DENIED)
                        return@launch
                    }

                    val extraMetas = if (!isVideo && extraImageUris.isNotEmpty()) {
                        extraImageUris.take(5).map { extraUri ->
                            FirebaseStorageMediaUploader.extractImageMetadata(context, extraUri).getOrElse { err ->
                                val msg = FirebaseStorageMediaUploader.friendlyErrorMessage(
                                    err,
                                    "Could not read one of the selected photos."
                                )
                                _uploadError.value = msg
                                emitFeedback(msg, AppSound.DENIED)
                                return@launch
                            }
                        }
                    } else emptyList()

                    val candidateMediaHash = primaryMeta.mediaHash.ifBlank {
                        CopyrightDetector.sha256Hex(
                            CopyrightDetector.normalizeMediaUrl(if (isVideo) videoUrl else imageUrl)
                        )
                    }

                    val allExisting = (galleryFeed.value as? UiState.Success)?.data.orEmpty()
                    val match = CopyrightDetector.findMatch(
                        currentUserId = currentUserId,
                        candidateImageUrl = "",
                        candidateVideoUrl = "",
                        candidateMediaHash = candidateMediaHash,
                        candidatePerceptualHash = "",
                        existingArtworks = allExisting
                    )
                    if (match != null) {
                        val currentStrikes = (userProfile.value as? UiState.Success)?.data?.copyrightStrikes ?: 0L
                        val nextStrike = currentStrikes + 1L
                        val cappedStrike = nextStrike.coerceAtMost((CopyrightDetector.MAX_WARNINGS + 1).toLong())
                        repository!!.recordCopyrightStrike(
                            matchedArtwork = match.artwork,
                            newStrikeCount = cappedStrike,
                            matchReason = match.matchType
                        )
                        val deleteAccount = nextStrike > CopyrightDetector.MAX_WARNINGS
                        _copyrightWarning.value = CopyrightWarningState(
                            strikeNumber = cappedStrike.toInt(),
                            matchedTitle = match.artwork.title,
                            matchedCreator = match.artwork.creatorUsername,
                            matchType = match.matchType,
                            accountDeleted = deleteAccount
                        )
                        emitFeedback(
                            if (deleteAccount) {
                                "Repeated copyright violation. Your account is being deleted."
                            } else {
                                "Copyright warning $cappedStrike of ${CopyrightDetector.MAX_WARNINGS}: copied work detected."
                            },
                            AppSound.DENIED
                        )
                        return@launch
                    }

                    // Automatic 18+ safety scan using temporary in-memory thumbnail (NOT saved to Firestore)
                    _uploadProgress.value = UploadProgressState(phaseLabel = "Scanning for 18+ content…", fraction = null)
                    _isScanningContent.value = true
                    val scanResult = try {
                        MatureContentDetector.analyzeSubmission(
                            context = context,
                            title = title,
                            description = description,
                            categoryLabel = category.label,
                            hashtags = hashtags,
                            thumbnailBase64 = primaryMeta.scanThumbnailBase64,
                            extraThumbnailsBase64 = extraMetas.mapNotNull { it.scanThumbnailBase64 },
                            imageUrl = "",
                            isVideo = isVideo
                        )
                    } finally {
                        _isScanningContent.value = false
                    }

                    val effectiveMatureContent = when (scanResult) {
                        is MatureScanResult.Safe -> matureContent && canPostMature
                        is MatureScanResult.MatureDetected -> {
                            if (!matureContent) {
                                _uploadError.value = "Blocked: 18+ content detected (${scanResult.reason}). Turn on 18+ Mature before uploading."
                                handleUnflaggedMatureViolation(
                                    reason = scanResult.reason,
                                    artworkTitle = title
                                )
                                return@launch
                            }
                            if (!canPostMature) {
                                val blockMsg = if (activeProfile != null && AgeSafetyPolicy.isUnder18(activeProfile.birthYear)) {
                                    "Blocked: 18+ content detected (${scanResult.reason}). Under-18 accounts cannot upload mature posts."
                                } else {
                                    "Blocked: 18+ content detected (${scanResult.reason}). Verify your age as 18+ with Google first."
                                }
                                _uploadError.value = blockMsg
                                emitFeedback(blockMsg, AppSound.DENIED)
                                return@launch
                            }
                            true
                        }
                        is MatureScanResult.Error -> {
                            val msg = "Could not run automatic 18+ check: ${scanResult.message}"
                            _uploadError.value = msg
                            emitFeedback(msg, AppSound.DENIED)
                            return@launch
                        }
                    }

                    val uid = currentUserId.takeIf { it.isNotBlank() }
                        ?: run {
                            val msg = "Please sign in with Google before uploading."
                            _uploadError.value = msg
                            emitFeedback(msg, AppSound.DENIED)
                            return@launch
                        }
                    val artworkId = repository!!.newArtworkId()
                    val primaryExt = FirebaseStorageMediaUploader.fileExtensionForMime(primaryMeta.mimeType, isVideo)
                    val primaryFileName = if (isVideo) "video.$primaryExt" else "cover.$primaryExt"

                    val uploadLabel = if (isVideo) {
                        "Uploading video…"
                    } else if (extraMetas.isNotEmpty()) {
                        "Uploading photo 1 of ${1 + extraMetas.size}…"
                    } else {
                        "Uploading photo…"
                    }
                    _uploadProgress.value = UploadProgressState(
                        phaseLabel = uploadLabel,
                        bytesTransferred = 0L,
                        totalBytes = primaryMeta.fileSizeBytes,
                        fraction = 0f
                    )

                    val primaryUpload = FirebaseStorageMediaUploader.uploadFile(
                        userId = uid,
                        artworkId = artworkId,
                        fileName = primaryFileName,
                        uri = primaryUri,
                        mimeType = primaryMeta.mimeType,
                        knownSizeBytes = primaryMeta.fileSizeBytes,
                        onTaskCreated = { task -> activeUploadTask = task },
                        onProgress = { progress ->
                            _uploadProgress.value = UploadProgressState(
                                phaseLabel = uploadLabel,
                                bytesTransferred = progress.bytesTransferred,
                                totalBytes = progress.totalBytes,
                                fraction = progress.fraction
                            )
                        }
                    ).getOrElse { err ->
                        val msg = FirebaseStorageMediaUploader.friendlyErrorMessage(err)
                        _uploadError.value = msg
                        emitFeedback(msg, AppSound.DENIED)
                        return@launch
                    }
                    activeUploadTask = null
                    uploadedStoragePaths.add(primaryUpload.storagePath)

                    var finalImageUrl = if (isVideo) "" else primaryUpload.downloadUrl
                    val finalVideoUrl = if (isVideo) primaryUpload.downloadUrl else ""
                    val uploadedExtraUrls = mutableListOf<String>()

                    if (isVideo && primaryMeta.posterJpegBytes != null) {
                        _uploadProgress.value = UploadProgressState(
                            phaseLabel = "Uploading video cover…",
                            bytesTransferred = 0L,
                            totalBytes = primaryMeta.posterJpegBytes.size.toLong(),
                            fraction = 0f
                        )
                        val posterRes = FirebaseStorageMediaUploader.uploadBytes(
                            userId = uid,
                            artworkId = artworkId,
                            fileName = "poster.jpg",
                            bytes = primaryMeta.posterJpegBytes,
                            mimeType = "image/jpeg",
                            onTaskCreated = { task -> activeUploadTask = task },
                            onProgress = { progress ->
                                _uploadProgress.value = UploadProgressState(
                                    phaseLabel = "Uploading video cover…",
                                    bytesTransferred = progress.bytesTransferred,
                                    totalBytes = progress.totalBytes,
                                    fraction = progress.fraction
                                )
                            }
                        )
                        activeUploadTask = null
                        posterRes.onSuccess { uploadedPoster ->
                            finalImageUrl = uploadedPoster.downloadUrl
                            uploadedStoragePaths.add(uploadedPoster.storagePath)
                        }
                    } else if (!isVideo && extraMetas.isNotEmpty()) {
                        extraMetas.forEachIndexed { idx, extraMeta ->
                            val ext = FirebaseStorageMediaUploader.fileExtensionForMime(extraMeta.mimeType, false)
                            val label = "Uploading photo ${idx + 2} of ${1 + extraMetas.size}…"
                            _uploadProgress.value = UploadProgressState(
                                phaseLabel = label,
                                bytesTransferred = 0L,
                                totalBytes = extraMeta.fileSizeBytes,
                                fraction = 0f
                            )
                            val extraUpload = FirebaseStorageMediaUploader.uploadFile(
                                userId = uid,
                                artworkId = artworkId,
                                fileName = "photo_${idx + 1}.$ext",
                                uri = extraImageUris[idx],
                                mimeType = extraMeta.mimeType,
                                knownSizeBytes = extraMeta.fileSizeBytes,
                                onTaskCreated = { task -> activeUploadTask = task },
                                onProgress = { progress ->
                                    _uploadProgress.value = UploadProgressState(
                                        phaseLabel = label,
                                        bytesTransferred = progress.bytesTransferred,
                                        totalBytes = progress.totalBytes,
                                        fraction = progress.fraction
                                    )
                                }
                            ).getOrElse { err ->
                                val msg = FirebaseStorageMediaUploader.friendlyErrorMessage(err)
                                _uploadError.value = msg
                                emitFeedback(msg, AppSound.DENIED)
                                return@launch
                            }
                            activeUploadTask = null
                            uploadedStoragePaths.add(extraUpload.storagePath)
                            uploadedExtraUrls.add(extraUpload.downloadUrl)
                        }
                    }

                    _uploadProgress.value = UploadProgressState(phaseLabel = "Saving post…", fraction = null)
                    val profile = (userProfile.value as? UiState.Success)?.data
                    val creatorName = profile?.username?.takeIf { it.isNotBlank() }
                        ?: authDisplayName?.takeIf { it.isNotBlank() }
                        ?: "Artist"
                    val creatorAvatar = profile?.avatarUrl?.takeIf { it.isNotBlank() }
                        ?: authPhotoUrl.orEmpty()

                    repository!!.publishArtwork(
                        title = title,
                        description = description,
                        category = category,
                        creatorUsername = creatorName,
                        creatorAvatarUrl = creatorAvatar,
                        imageUrl = finalImageUrl,
                        videoUrl = finalVideoUrl,
                        mediaType = if (isVideo) "video" else "image",
                        madeWithAi = madeWithAi,
                        matureContent = effectiveMatureContent,
                        hashtags = hashtags,
                        externalLink = normalizedLink,
                        mediaHash = candidateMediaHash,
                        perceptualHash = "",
                        encodedMedia = null,
                        extraEncodedPhotos = emptyList(),
                        artworkIdOverride = artworkId,
                        extraImageUrls = uploadedExtraUrls,
                        storagePaths = uploadedStoragePaths.toList(),
                        fileSizeBytes = primaryMeta.fileSizeBytes,
                        mimeType = primaryMeta.mimeType,
                        durationSecOverride = primaryMeta.durationSec,
                        aspectRatioOverride = primaryMeta.aspectRatio
                    ).onSuccess { savedId ->
                        committedToFirestore = true
                        val msg = when {
                            isVideo -> "Video published to Artspace."
                            uploadedExtraUrls.isNotEmpty() -> "Published post with ${1 + uploadedExtraUrls.size} photos!"
                            else -> "Artwork published to Artspace."
                        }
                        emitFeedback(msg, AppSound.ACCEPT)
                        onPublished(savedId)
                    }.onFailure { error ->
                        val msg = friendlyErrorMessage(error, "Could not publish artwork.")
                        _uploadError.value = msg
                        emitFeedback(msg, AppSound.DENIED)
                    }
                    return@launch
                }

                // --- External URL or Guest Mode fallback path (preserved) ---
                val encodedMedia = if (selectedImageUri != null) {
                    val encResult = if (isVideo) {
                        ImageMediaHelper.encodeVideoForUpload(context, selectedImageUri)
                    } else {
                        ImageMediaHelper.encodeUriForUpload(context, selectedImageUri)
                    }
                    if (encResult.isFailure) {
                        val msg = encResult.exceptionOrNull()?.message
                            ?: if (isVideo) "Could not process selected video." else "Could not process selected image."
                        _uploadError.value = msg
                        emitFeedback(msg, AppSound.DENIED)
                        return@launch
                    }
                    encResult.getOrNull()
                } else null

                val extraEncodedPhotos = if (!isVideo && selectedImageUri != null && extraImageUris.isNotEmpty()) {
                    extraImageUris.take(5).mapNotNull { extraUri ->
                        val res = ImageMediaHelper.encodeExtraPhotoForUpload(context, extraUri)
                        if (res.isFailure) {
                            emitFeedback(
                                res.exceptionOrNull()?.message ?: "Could not process one of the selected photos.",
                                AppSound.DENIED
                            )
                            return@launch
                        }
                        res.getOrNull()
                    }
                } else emptyList()

                val candidateMediaHash = encodedMedia?.mediaHash?.takeIf { it.isNotBlank() }
                    ?: CopyrightDetector.sha256Hex(
                        CopyrightDetector.normalizeMediaUrl(if (isVideo) videoUrl else imageUrl)
                    )
                val candidatePerceptualHash = encodedMedia?.perceptualHash.orEmpty()

                val allExisting = (galleryFeed.value as? UiState.Success)?.data.orEmpty()
                val match = CopyrightDetector.findMatch(
                    currentUserId = currentUserId,
                    candidateImageUrl = if (isVideo) "" else imageUrl,
                    candidateVideoUrl = if (isVideo) videoUrl else "",
                    candidateMediaHash = candidateMediaHash,
                    candidatePerceptualHash = candidatePerceptualHash,
                    existingArtworks = allExisting
                )

                if (match != null) {
                    val currentStrikes = (userProfile.value as? UiState.Success)?.data?.copyrightStrikes ?: 0L
                    val nextStrike = currentStrikes + 1L
                    val cappedStrike = nextStrike.coerceAtMost((CopyrightDetector.MAX_WARNINGS + 1).toLong())

                    if (guestStore != null) {
                        guestStore.recordCopyrightStrike(
                            matchedTitle = match.artwork.title,
                            matchedCreator = match.artwork.creatorUsername,
                            newStrikeCount = cappedStrike
                        )
                    } else {
                        repository!!.recordCopyrightStrike(
                            matchedArtwork = match.artwork,
                            newStrikeCount = cappedStrike,
                            matchReason = match.matchType
                        )
                    }

                    val deleteAccount = nextStrike > CopyrightDetector.MAX_WARNINGS
                    _copyrightWarning.value = CopyrightWarningState(
                        strikeNumber = cappedStrike.toInt(),
                        matchedTitle = match.artwork.title,
                        matchedCreator = match.artwork.creatorUsername,
                        matchType = match.matchType,
                        accountDeleted = deleteAccount
                    )
                    emitFeedback(
                        if (deleteAccount) {
                            "Repeated copyright violation. Your account is being deleted."
                        } else {
                            "Copyright warning $cappedStrike of ${CopyrightDetector.MAX_WARNINGS}: copied work detected."
                        },
                        AppSound.DENIED
                    )
                    return@launch
                }

                // Automatic 18+ detection (multimodal Gemini vision + text via Firebase AI Logic)
                _uploadProgress.value = UploadProgressState(phaseLabel = "Scanning for 18+ content…", fraction = null)
                _isScanningContent.value = true
                val scanResult = try {
                    MatureContentDetector.analyzeSubmission(
                        context = context,
                        title = title,
                        description = description,
                        categoryLabel = category.label,
                        hashtags = hashtags,
                        thumbnailBase64 = encodedMedia?.thumbnailBase64,
                        extraThumbnailsBase64 = extraEncodedPhotos.map { it.thumbnailBase64 },
                        imageUrl = if (isVideo) "" else imageUrl,
                        isVideo = isVideo
                    )
                } finally {
                    _isScanningContent.value = false
                }

                val effectiveMatureContent = when (scanResult) {
                    is MatureScanResult.Safe -> matureContent && canPostMature
                    is MatureScanResult.MatureDetected -> {
                        if (!matureContent) {
                            _uploadError.value = "Blocked: 18+ content detected (${scanResult.reason}). Turn on 18+ Mature before uploading."
                            handleUnflaggedMatureViolation(
                                reason = scanResult.reason,
                                artworkTitle = title
                            )
                            return@launch
                        }
                        if (!canPostMature) {
                            val blockMsg = if (activeProfile != null && AgeSafetyPolicy.isUnder18(activeProfile.birthYear)) {
                                "Blocked: 18+ content detected (${scanResult.reason}). Under-18 accounts cannot upload mature posts."
                            } else {
                                "Blocked: 18+ content detected (${scanResult.reason}). Verify your age as 18+ with Google first."
                            }
                            _uploadError.value = blockMsg
                            emitFeedback(blockMsg, AppSound.DENIED)
                            return@launch
                        }
                        true
                    }
                    is MatureScanResult.Error -> {
                        if (scanResult.isUnavailable && guestStore != null) {
                            matureContent && canPostMature
                        } else {
                            val msg = "Could not run automatic 18+ check: ${scanResult.message}"
                            _uploadError.value = msg
                            emitFeedback(msg, AppSound.DENIED)
                            return@launch
                        }
                    }
                }

                if (guestStore != null) {
                    val id = guestStore.publishArtwork(
                        title = title,
                        description = description,
                        category = category,
                        imageUrl = if (isVideo) "" else imageUrl,
                        videoUrl = if (isVideo) videoUrl else "",
                        mediaType = if (isVideo) "video" else "image",
                        madeWithAi = madeWithAi,
                        matureContent = effectiveMatureContent,
                        hashtags = hashtags,
                        externalLink = normalizedLink,
                        mediaHash = candidateMediaHash,
                        perceptualHash = candidatePerceptualHash,
                        encodedMedia = encodedMedia,
                        extraEncodedPhotos = extraEncodedPhotos
                    )
                    committedToFirestore = true
                    val msg = when {
                        isVideo -> "Video saved locally (Guest Mode)."
                        extraEncodedPhotos.isNotEmpty() -> "${1 + extraEncodedPhotos.size} photos saved locally (Guest Mode)."
                        else -> "Artwork saved locally (Guest Mode)."
                    }
                    emitFeedback(msg, AppSound.ACCEPT)
                    onPublished(id)
                } else {
                    val profile = (userProfile.value as? UiState.Success)?.data
                    val creatorName = profile?.username
                        ?.takeIf { it.isNotBlank() }
                        ?: authDisplayName?.takeIf { it.isNotBlank() }
                        ?: "Artist"
                    val creatorAvatar = profile?.avatarUrl?.takeIf { it.isNotBlank() }
                        ?: authPhotoUrl.orEmpty()

                    repository!!.publishArtwork(
                        title = title,
                        description = description,
                        category = category,
                        creatorUsername = creatorName,
                        creatorAvatarUrl = creatorAvatar,
                        imageUrl = if (isVideo) "" else imageUrl,
                        videoUrl = if (isVideo) videoUrl else "",
                        mediaType = if (isVideo) "video" else "image",
                        madeWithAi = madeWithAi,
                        matureContent = effectiveMatureContent,
                        hashtags = hashtags,
                        externalLink = normalizedLink,
                        mediaHash = candidateMediaHash,
                        perceptualHash = candidatePerceptualHash,
                        encodedMedia = encodedMedia,
                        extraEncodedPhotos = extraEncodedPhotos
                    ).onSuccess { artworkId ->
                        committedToFirestore = true
                        val msg = when {
                            isVideo -> "Video published to Artspace."
                            extraEncodedPhotos.isNotEmpty() -> "Published post with ${1 + extraEncodedPhotos.size} photos!"
                            else -> "Artwork published to Artspace."
                        }
                        emitFeedback(msg, AppSound.ACCEPT)
                        onPublished(artworkId)
                    }.onFailure { error ->
                        val msg = friendlyErrorMessage(error, "Could not publish artwork.")
                        _uploadError.value = msg
                        emitFeedback(msg, AppSound.DENIED)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                if (!committedToFirestore && uploadedStoragePaths.isNotEmpty()) {
                    withContext(NonCancellable) {
                        FirebaseStorageMediaUploader.deletePaths(uploadedStoragePaths)
                    }
                }
                activeUploadTask = null
                activeUploadJob = null
                _isScanningContent.value = false
                _uploadProgress.value = null
                _isUploading.value = false
            }
        }
        activeUploadJob = job
    }

    fun updateArtwork(
        artworkId: String,
        title: String,
        description: String,
        category: ArtCategory,
        madeWithAi: Boolean = false,
        matureContent: Boolean = false,
        hashtags: List<String> = emptyList(),
        externalLink: String = "",
        context: Context? = null,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val activeProfile = (userProfile.value as? UiState.Success)?.data
            val canPostMature = AgeSafetyPolicy.canUploadMature(activeProfile)
            val normalizedLink = LinkSafetyHelper.normalizeExternalUrlOrNull(externalLink)
            if (normalizedLink == null) {
                emitFeedback("Please enter a valid https:// website link.", AppSound.DENIED)
                return@launch
            }
            if (matureContent && !canPostMature) {
                emitFeedback("18+ rating is restricted for users under 18.", AppSound.DENIED)
                return@launch
            }
            if (!canPostMature && AgeSafetyPolicy.hasMatureKeywords(title, description, hashtags)) {
                emitFeedback("18+ mature terms are restricted unless verified 18+.", AppSound.DENIED)
                return@launch
            }
            _isActionBusy.value = true
            try {
                val existingItem = findArtworkById(artworkId)
                _isScanningContent.value = true
                val scanResult = try {
                    MatureContentDetector.analyzeSubmission(
                        context = context,
                        title = title,
                        description = description,
                        categoryLabel = category.label,
                        hashtags = hashtags,
                        thumbnailBase64 = existingItem?.thumbnailBase64?.takeIf { it.isNotBlank() },
                        extraThumbnailsBase64 = existingItem?.extraThumbnailsBase64.orEmpty(),
                        imageUrl = if (existingItem?.isVideo == true) "" else existingItem?.imageUrl.orEmpty(),
                        isVideo = existingItem?.isVideo == true
                    )
                } finally {
                    _isScanningContent.value = false
                }

                val effectiveMatureContent = when (scanResult) {
                    is MatureScanResult.Safe -> matureContent && canPostMature
                    is MatureScanResult.MatureDetected -> {
                        if (!matureContent) {
                            handleUnflaggedMatureViolation(
                                reason = scanResult.reason,
                                artworkTitle = title
                            )
                            return@launch
                        }
                        if (!canPostMature) {
                            emitFeedback(
                                "Blocked: 18+ content detected (${scanResult.reason}). Verify as 18+ with Google first.",
                                AppSound.DENIED
                            )
                            return@launch
                        }
                        true
                    }
                    is MatureScanResult.Error -> {
                        if (scanResult.isUnavailable && guestStore != null) {
                            matureContent && canPostMature
                        } else {
                            emitFeedback(
                                "Could not run automatic 18+ check: ${scanResult.message}",
                                AppSound.DENIED
                            )
                            return@launch
                        }
                    }
                }

                if (guestStore != null) {
                    guestStore.updateArtwork(artworkId, title, description, category, madeWithAi, effectiveMatureContent, hashtags, normalizedLink)
                    emitFeedback("Artwork updated.", AppSound.ACCEPT)
                    onDone()
                } else {
                    repository!!.updateArtwork(artworkId, title, description, category, madeWithAi, effectiveMatureContent, hashtags, normalizedLink)
                        .onSuccess {
                            emitFeedback("Artwork updated.", AppSound.ACCEPT)
                            onDone()
                        }
                        .onFailure { error ->
                            emitFeedback(friendlyErrorMessage(error, "Could not update artwork."), AppSound.DENIED)
                        }
                }
            } finally {
                _isScanningContent.value = false
                _isActionBusy.value = false
            }
        }
    }

    fun deleteArtwork(artwork: ArtworkItem, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _isActionBusy.value = true
            if (guestStore != null) {
                guestStore.deleteArtwork(artwork.id)
                _fullMediaCache.value = _fullMediaCache.value - artwork.id
                emitFeedback("Artwork deleted.", AppSound.CANCEL)
                onDeleted()
            } else {
                repository!!.deleteArtwork(artwork.id, artwork.hasInlineMedia, artwork.storagePaths)
                    .onSuccess {
                        _fullMediaCache.value = _fullMediaCache.value - artwork.id
                        emitFeedback("Artwork deleted.", AppSound.CANCEL)
                        onDeleted()
                    }
                    .onFailure { error ->
                        emitFeedback(friendlyErrorMessage(error, "Could not delete artwork."), AppSound.DENIED)
                    }
            }
            _isActionBusy.value = false
        }
    }

    fun toggleLike(artwork: ArtworkItem) {
        if (guestStore != null) {
            val nowLiked = guestStore.toggleLike(artwork.id)
            _soundEvents.tryEmit(if (nowLiked) AppSound.ACCEPT else AppSound.CANCEL)
            return
        }
        val currentlyLiked = artwork.id in likedIds.value
        _soundEvents.tryEmit(if (currentlyLiked) AppSound.CANCEL else AppSound.ACCEPT)
        viewModelScope.launch {
            repository!!.toggleLike(artwork, currentlyLiked)
                .onFailure { error ->
                    emitFeedback(friendlyErrorMessage(error, "Could not update like."), AppSound.DENIED)
                }
        }
    }

    fun toggleSave(artwork: ArtworkItem) {
        if (guestStore != null) {
            val nowSaved = guestStore.toggleSave(artwork)
            viewModelScope.launch {
                emitFeedback(
                    if (nowSaved) "Saved on this device." else "Removed from Saved.",
                    if (nowSaved) AppSound.ACCEPT else AppSound.CANCEL
                )
            }
            return
        }
        val currentlySaved = artwork.id in savedIds.value
        viewModelScope.launch {
            repository!!.toggleSave(artwork, currentlySaved)
                .onSuccess {
                    emitFeedback(
                        if (currentlySaved) "Removed from Saved." else "Saved to your collection.",
                        if (currentlySaved) AppSound.CANCEL else AppSound.ACCEPT
                    )
                }
                .onFailure { error ->
                    emitFeedback(friendlyErrorMessage(error, "Could not update Saved list."), AppSound.DENIED)
                }
        }
    }

    fun downloadArtwork(context: Context, artwork: ArtworkItem) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val fullMedia = _fullMediaCache.value[artwork.id]
                ?: if (artwork.hasInlineMedia) {
                    if (guestStore != null) guestStore.getFullMediaBase64(artwork.id)
                    else repository?.getArtworkMedia(artwork.id)?.getOrNull()?.imageBase64
                } else null

            ImageMediaHelper.saveArtworkToGallery(context, artwork, fullMedia)
                .onSuccess {
                    _soundEvents.emit(AppSound.ACCEPT)
                    _savedPopupEvents.emit(System.currentTimeMillis())
                }
                .onFailure { error -> emitFeedback(error.message ?: "Download failed.", AppSound.DENIED) }
            _isActionBusy.value = false
        }
    }

    fun shareArtwork(context: Context, artwork: ArtworkItem) {
        viewModelScope.launch {
            ImageMediaHelper.shareArtwork(context, artwork)
                .onSuccess {
                    _soundEvents.emit(AppSound.ACCEPT)
                }
                .onFailure { error -> emitFeedback(error.message ?: "Could not share post link.", AppSound.DENIED) }
        }
    }

    fun reportArtwork(
        artwork: ArtworkItem,
        reason: ReportReason,
        details: String,
        onReported: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            if (guestStore != null) {
                guestStore.addReport(artwork, reason, details)
                emitFeedback("Report saved locally. Sign in with Google to submit to moderators.", AppSound.ACCEPT)
                onReported()
            } else {
                repository!!.submitReport(artwork, reason, details)
                    .onSuccess {
                        emitFeedback("Report submitted. Thank you for keeping Artspace safe.", AppSound.ACCEPT)
                        onReported()
                    }
                    .onFailure { error ->
                        emitFeedback(friendlyErrorMessage(error, "Could not submit report."), AppSound.DENIED)
                    }
            }
            _isActionBusy.value = false
        }
    }

    fun blockCreator(creatorId: String, creatorUsername: String, onBlocked: () -> Unit = {}) {
        viewModelScope.launch {
            if (guestStore != null) {
                guestStore.blockUser(creatorId, creatorUsername)
                emitFeedback("Blocked $creatorUsername.", AppSound.DENIED)
                onBlocked()
            } else {
                repository!!.blockUser(creatorId, creatorUsername)
                    .onSuccess {
                        emitFeedback("Blocked $creatorUsername.", AppSound.DENIED)
                        onBlocked()
                    }
                    .onFailure { error ->
                        emitFeedback(friendlyErrorMessage(error, "Could not block creator."), AppSound.DENIED)
                    }
            }
        }
    }

    fun unblockCreator(blockedUserId: String, username: String) {
        viewModelScope.launch {
            if (guestStore != null) {
                guestStore.unblockUser(blockedUserId)
                emitFeedback("Unblocked $username.", AppSound.ACCEPT)
            } else {
                repository!!.unblockUser(blockedUserId)
                    .onSuccess { emitFeedback("Unblocked $username.", AppSound.ACCEPT) }
                    .onFailure { error ->
                        emitFeedback(friendlyErrorMessage(error, "Could not unblock creator."), AppSound.DENIED)
                    }
            }
        }
    }

    fun updateProfile(
        username: String,
        bio: String,
        avatarUrl: String,
        profileLinks: List<String> = emptyList(),
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val cleanLinks = LinkSafetyHelper.sanitizeStoredLinks(profileLinks)
            if (guestStore != null) {
                guestStore.updateProfile(username, bio, avatarUrl, cleanLinks)
                emitFeedback("Profile updated on this device.", AppSound.ACCEPT)
                onDone()
            } else {
                repository!!.updateUserProfile(username, bio, avatarUrl, cleanLinks)
                    .onSuccess {
                        emitFeedback("Profile updated.", AppSound.ACCEPT)
                        onDone()
                    }
                    .onFailure { error ->
                        emitFeedback(friendlyErrorMessage(error, "Could not update profile."), AppSound.DENIED)
                    }
            }
            _isActionBusy.value = false
        }
    }

    fun updateAvatarFromGallery(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val encodedResult = ImageMediaHelper.encodeAvatarUriToDataUrl(context, uri)
            encodedResult
                .onSuccess { dataUrl ->
                    val current = (userProfile.value as? UiState.Success)?.data
                    val name = current?.username?.takeIf { it.length >= 2 }
                        ?: authDisplayName?.takeIf { it.length >= 2 }
                        ?: if (isGuestMode) "Guest Artist" else "Artist"
                    val bio = current?.bio.orEmpty()
                    val links = current?.profileLinks.orEmpty()
                    if (guestStore != null) {
                        guestStore.updateProfile(name, bio, dataUrl, links)
                        emitFeedback("Profile photo updated on this device.", AppSound.ACCEPT)
                    } else {
                        repository!!.updateUserProfile(name, bio, dataUrl, links)
                            .onSuccess {
                                emitFeedback("Profile photo updated · Visible on your posts & comments.", AppSound.ACCEPT)
                            }
                            .onFailure { error ->
                                emitFeedback(friendlyErrorMessage(error, "Could not save profile photo."), AppSound.DENIED)
                            }
                    }
                }
                .onFailure { error ->
                    emitFeedback(friendlyErrorMessage(error, "Could not read selected photo."), AppSound.DENIED)
                }
            _isActionBusy.value = false
        }
    }

    fun updatePrivacy(privateAccount: Boolean, hideActivity: Boolean) {
        viewModelScope.launch {
            if (guestStore != null) {
                guestStore.updatePrivacy(privateAccount, hideActivity)
                emitFeedback("Privacy settings saved locally.", AppSound.ACCEPT)
            } else {
                repository!!.updatePrivacySettings(privateAccount, hideActivity)
                    .onSuccess { emitFeedback("Privacy settings saved.", AppSound.ACCEPT) }
                    .onFailure { error ->
                        emitFeedback(friendlyErrorMessage(error, "Could not save privacy settings."), AppSound.DENIED)
                    }
            }
        }
    }

    fun updateAgeAndFamilyMode(
        birthYear: Long,
        familyMode: Boolean,
        verificationSource: String = AgeSafetyPolicy.SOURCE_GOOGLE_OAUTH,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val cleanYear = birthYear.toInt()
            if (!AgeSafetyPolicy.isValidBirthYear(cleanYear)) {
                emitFeedback("Please verify your age with Google first.", AppSound.DENIED)
                return@launch
            }
            val isAdult = AgeSafetyPolicy.isAdult(birthYear)
            val effectiveFamilyMode = if (isAdult) familyMode else true
            val feedbackMessage = when {
                birthYear == 0L -> "Family Mode is ON until your age is verified with Google."
                !isAdult -> "Under 18 account · Family Mode is locked ON and 18+ uploads are disabled."
                effectiveFamilyMode -> "Family Mode is ON · 18+ posts are hidden."
                else -> "Family Mode is OFF · 18+ posts are now visible."
            }
            if (guestStore != null) {
                guestStore.updateAgeAndFamilyMode(birthYear, effectiveFamilyMode, verificationSource)
                emitFeedback(feedbackMessage, if (effectiveFamilyMode) AppSound.ACCEPT else AppSound.CLICK)
                onDone()
            } else {
                repository!!.updateAgeAndFamilyMode(birthYear, effectiveFamilyMode, verificationSource)
                    .onSuccess {
                        emitFeedback(feedbackMessage, if (effectiveFamilyMode) AppSound.ACCEPT else AppSound.CLICK)
                        onDone()
                    }
                    .onFailure { error ->
                        emitFeedback(friendlyErrorMessage(error, "Could not update Family Mode settings."), AppSound.DENIED)
                    }
            }
        }
    }

    /**
     * Silent background check run once after sign-in if the user has already granted
     * birthday access previously. Never pops an unexpected consent dialog on launch.
     */
    fun tryAutoGoogleAgeCheckOnce(activity: Activity) {
        if (autoGoogleAgeCheckAttempted || isGuestMode) return
        val profile = (userProfile.value as? UiState.Success)?.data ?: return
        if (profile.birthYear > 0L && AgeSafetyPolicy.isGoogleVerifiedSource(profile.ageVerificationSource)) {
            autoGoogleAgeCheckAttempted = true
            return
        }
        autoGoogleAgeCheckAttempted = true
        viewModelScope.launch {
            when (val authResult = GoogleAgeVerificationManager.authorizeBirthdayAccess(activity)) {
                is BirthdayAuthResult.Authorized -> {
                    verifyAgeWithGoogleToken(authResult.accessToken, silent = true)
                }
                else -> Unit
            }
        }
    }

    /**
     * Interactive automatic age verification via Google OAuth (`user.birthday.read`)
     * and the Google People API. Works across devices, emulators, and regions.
     */
    fun startGoogleAgeCheck(
        activity: Activity,
        onNeedsConsent: (IntentSender) -> Unit
    ) {
        if (isGuestMode) {
            viewModelScope.launch {
                emitFeedback("Sign in with Google to verify your age automatically.", AppSound.DENIED)
            }
            return
        }
        if (_isCheckingGoogleAge.value) return
        viewModelScope.launch {
            _isCheckingGoogleAge.value = true
            _googleAgeCheckMessage.value = "Connecting to Google…"
            when (val authResult = GoogleAgeVerificationManager.authorizeBirthdayAccess(activity)) {
                is BirthdayAuthResult.Authorized -> {
                    verifyAgeWithGoogleToken(authResult.accessToken, silent = false)
                }
                is BirthdayAuthResult.NeedsConsent -> {
                    _googleAgeCheckMessage.value = "Waiting for Google permission…"
                    onNeedsConsent(authResult.intentSender)
                }
                is BirthdayAuthResult.Failed -> {
                    _googleAgeCheckMessage.value = authResult.message
                    _isCheckingGoogleAge.value = false
                    emitFeedback(authResult.message, AppSound.DENIED)
                }
            }
        }
    }

    fun handleGoogleAgeConsentResult(
        context: Context,
        data: Intent?,
        resultOk: Boolean
    ) {
        if (!resultOk) {
            _isCheckingGoogleAge.value = false
            val msg = "Google age verification was cancelled."
            _googleAgeCheckMessage.value = msg
            viewModelScope.launch { emitFeedback(msg, AppSound.CANCEL) }
            return
        }
        val token = GoogleAgeVerificationManager.extractAccessTokenFromIntent(context, data)
        if (token.isNullOrBlank()) {
            _isCheckingGoogleAge.value = false
            val msg = "Could not complete Google authorization. Please try again."
            _googleAgeCheckMessage.value = msg
            viewModelScope.launch { emitFeedback(msg, AppSound.DENIED) }
            return
        }
        viewModelScope.launch {
            verifyAgeWithGoogleToken(token, silent = false)
        }
    }

    fun reportGoogleAgeError(message: String) {
        _isCheckingGoogleAge.value = false
        _googleAgeCheckMessage.value = message
        viewModelScope.launch { emitFeedback(message, AppSound.DENIED) }
    }

    private suspend fun verifyAgeWithGoogleToken(accessToken: String, silent: Boolean) {
        _isCheckingGoogleAge.value = true
        if (!silent) {
            _googleAgeCheckMessage.value = "Checking your Google account birth year…"
        }
        when (val outcome = GoogleAgeVerificationManager.fetchGoogleAge(accessToken)) {
            is GoogleAgeCheckOutcome.VerifiedAdult -> {
                val currentFamily = (userProfile.value as? UiState.Success)?.data?.familyMode ?: true
                _googleAgeCheckMessage.value = outcome.statusLabel
                val result = if (guestStore != null) {
                    guestStore.updateAgeAndFamilyMode(
                        outcome.birthYear,
                        currentFamily,
                        AgeSafetyPolicy.SOURCE_GOOGLE_OAUTH
                    )
                    Result.success(Unit)
                } else {
                    repository!!.updateAgeAndFamilyMode(
                        outcome.birthYear,
                        currentFamily,
                        AgeSafetyPolicy.SOURCE_GOOGLE_OAUTH
                    )
                }
                result.onSuccess {
                    if (!silent) {
                        emitFeedback("${outcome.statusLabel}.", AppSound.ACCEPT)
                    }
                }.onFailure { error ->
                    val err = friendlyErrorMessage(error, "Could not save your verified age status.")
                    _googleAgeCheckMessage.value = err
                    if (!silent) emitFeedback(err, AppSound.DENIED)
                }
            }
            is GoogleAgeCheckOutcome.VerifiedMinor -> {
                _googleAgeCheckMessage.value = "${outcome.statusLabel} · Family Mode locked ON."
                val result = if (guestStore != null) {
                    guestStore.updateAgeAndFamilyMode(
                        outcome.birthYear,
                        true,
                        AgeSafetyPolicy.SOURCE_GOOGLE_OAUTH
                    )
                    Result.success(Unit)
                } else {
                    repository!!.updateAgeAndFamilyMode(
                        outcome.birthYear,
                        true,
                        AgeSafetyPolicy.SOURCE_GOOGLE_OAUTH
                    )
                }
                result.onSuccess {
                    if (!silent) {
                        emitFeedback("${outcome.statusLabel} · 18+ content & uploads locked.", AppSound.ACCEPT)
                    }
                }.onFailure { error ->
                    val err = friendlyErrorMessage(error, "Could not save your verified age status.")
                    _googleAgeCheckMessage.value = err
                    if (!silent) emitFeedback(err, AppSound.DENIED)
                }
            }
            is GoogleAgeCheckOutcome.Unavailable -> {
                _googleAgeCheckMessage.value = outcome.reason
                if (!silent) {
                    emitFeedback(outcome.reason, AppSound.DENIED)
                }
            }
        }
        _isCheckingGoogleAge.value = false
    }

    fun deleteAccount(onDataDeleted: () -> Unit) {
        viewModelScope.launch {
            _isActionBusy.value = true
            seenStore?.clearUser(currentUserId)
            if (guestStore != null) {
                guestStore.clearAllGuestData()
                _fullMediaCache.value = emptyMap()
                _soundEvents.emit(AppSound.CANCEL)
                onDataDeleted()
            } else {
                repository!!.deleteAccountData()
                    .onSuccess {
                        _soundEvents.emit(AppSound.CANCEL)
                        onDataDeleted()
                    }
                    .onFailure { error ->
                        emitFeedback(friendlyErrorMessage(error, "Could not delete account data."), AppSound.DENIED)
                    }
            }
            _isActionBusy.value = false
        }
    }

    // --- Comments ---

    fun observeComments(artworkId: String): StateFlow<UiState<List<ArtworkComment>>> {
        val source = if (guestStore != null) {
            guestStore.comments
                .map<List<ArtworkComment>, UiState<List<ArtworkComment>>> { all ->
                    UiState.Success(all.filter { it.artworkId == artworkId })
                }
        } else {
            repository?.observeComments(artworkId)
                ?.map<List<ArtworkComment>, UiState<List<ArtworkComment>>> { UiState.Success(it) }
                ?.catch { error ->
                    handleStreamError(error, "Unable to load comments.") { emit(it) }
                }
                ?: flowOf(UiState.Success(emptyList()))
        }

        return combine(source, blockedUsers, userProfile) { state, blocked, profileState ->
            val blockedSet = blocked.map { it.blockedUserId }.toSet()
            val profile = (profileState as? UiState.Success)?.data
            val liveName = profile?.username?.trim().orEmpty()
            val liveAvatar = profile?.avatarUrl?.trim().orEmpty()
            when (state) {
                is UiState.Success -> UiState.Success(
                    state.data
                        .filterNot { it.authorId in blockedSet }
                        .map { comment ->
                            if (comment.authorId == currentUserId) {
                                val resolvedName = if (liveName.length >= 2) liveName else comment.authorUsername
                                val resolvedAvatar = if (liveAvatar.isNotEmpty() || profile != null) liveAvatar else comment.authorAvatarUrl
                                if (resolvedName != comment.authorUsername || resolvedAvatar != comment.authorAvatarUrl) {
                                    comment.copy(authorUsername = resolvedName, authorAvatarUrl = resolvedAvatar)
                                } else comment
                            } else comment
                        }
                )
                else -> state
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    }

    fun addComment(artworkId: String, text: String, onSuccess: () -> Unit = {}) {
        if (_isPostingComment.value) return
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return
        viewModelScope.launch {
            _isPostingComment.value = true
            if (guestStore != null) {
                guestStore.addComment(artworkId, cleanText)
                onSuccess()
                emitFeedback("Comment saved locally.", AppSound.ACCEPT)
            } else {
                val profile = (userProfile.value as? UiState.Success)?.data
                val authorName = profile?.username
                    ?.takeIf { it.isNotBlank() }
                    ?: authDisplayName?.takeIf { it.isNotBlank() }
                    ?: "Artist"
                val authorAvatar = profile?.avatarUrl?.takeIf { it.isNotBlank() }
                    ?: authPhotoUrl.orEmpty()
                repository!!.addComment(artworkId, authorName, authorAvatar, cleanText)
                    .onSuccess {
                        onSuccess()
                        emitFeedback("Comment posted.", AppSound.ACCEPT)
                    }
                    .onFailure { error ->
                        emitFeedback(friendlyErrorMessage(error, "Could not post comment."), AppSound.DENIED)
                    }
            }
            _isPostingComment.value = false
        }
    }

    fun updateComment(commentId: String, text: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            if (guestStore != null) {
                guestStore.updateComment(commentId, text)
                onSuccess()
                emitFeedback("Comment updated.", AppSound.ACCEPT)
            } else {
                repository!!.updateComment(commentId, text)
                    .onSuccess {
                        onSuccess()
                        emitFeedback("Comment updated.", AppSound.ACCEPT)
                    }
                    .onFailure { error ->
                        emitFeedback(friendlyErrorMessage(error, "Could not update comment."), AppSound.DENIED)
                    }
            }
        }
    }

    fun deleteComment(commentId: String) {
        viewModelScope.launch {
            if (guestStore != null) {
                guestStore.deleteComment(commentId)
                emitFeedback("Comment deleted.", AppSound.CANCEL)
            } else {
                repository!!.deleteComment(commentId)
                    .onSuccess { emitFeedback("Comment deleted.", AppSound.CANCEL) }
                    .onFailure { error ->
                        emitFeedback(friendlyErrorMessage(error, "Could not delete comment."), AppSound.DENIED)
                    }
            }
        }
    }

    // --- Weekly Leaderboard ---

    fun observeWeeklyLeaderboard(weekId: String): StateFlow<UiState<List<RankedLeaderboardEntry>>> {
        if (guestStore != null) {
            return flowOf<UiState<List<RankedLeaderboardEntry>>>(UiState.Success(emptyList()))
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))
        }

        val (startMs, endExclusiveMs) = WeeklyPeriodUtil.weekWindowMs(weekId)
        val entriesFlow = repository!!.observeLeaderboardEntries(weekId)
            .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
            .catch { error ->
                handleStreamError(error, "Unable to load weekly leaderboard.") { emit(it) }
            }

        return combine(
            entriesFlow,
            approvedArtworksStream,
            leaderboardVoteIds,
            blockedUsers
        ) { entryState, artState, votedIds, blocked ->
            when (entryState) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> entryState
                is UiState.Success -> {
                    val blockedSet = blocked.map { it.blockedUserId }.toSet()
                    val artworks = (artState as? UiState.Success)?.data.orEmpty()
                    val weeklyArtworkLikesByCreator = artworks
                        .filter { art ->
                            val createdMs = art.createdAt?.toDate()?.time ?: return@filter false
                            createdMs in startMs until endExclusiveMs
                        }
                        .groupBy { it.creatorId }
                        .mapValues { (_, list) -> list.sumOf { it.likeCount.coerceAtLeast(0L) } }

                    val sorted = entryState.data
                        .filterNot { it.userId in blockedSet }
                        .sortedWith(
                            compareByDescending<LeaderboardEntry> { entry ->
                                entry.likeCount + (weeklyArtworkLikesByCreator[entry.userId] ?: 0L)
                            }.thenBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                        )

                    val ranked = sorted.mapIndexed { index, entry ->
                        RankedLeaderboardEntry(
                            entry = entry,
                            rank = index + 1,
                            artworkLikesThisWeek = weeklyArtworkLikesByCreator[entry.userId] ?: 0L,
                            isCurrentUser = entry.userId == currentUserId,
                            hasVoted = entry.id in votedIds
                        )
                    }
                    UiState.Success(ranked)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    }

    fun joinWeeklyLeaderboard(tagline: String, onDone: () -> Unit = {}) {
        if (guestStore != null) {
            viewModelScope.launch {
                emitFeedback("Sign in with Google to join the weekly leaderboard.", AppSound.DENIED)
            }
            return
        }
        viewModelScope.launch {
            _isActionBusy.value = true
            val profile = (userProfile.value as? UiState.Success)?.data
            val name = profile?.username?.takeIf { it.isNotBlank() }
                ?: authDisplayName?.takeIf { it.isNotBlank() }
                ?: "Artist"
            val avatar = profile?.avatarUrl?.takeIf { it.isNotBlank() } ?: authPhotoUrl.orEmpty()
            val weekId = WeeklyPeriodUtil.currentWeekId()
            repository!!.joinWeeklyLeaderboard(weekId, name, avatar, tagline)
                .onSuccess {
                    emitFeedback("You're in this week's leaderboard!", AppSound.ACCEPT)
                    onDone()
                }
                .onFailure { error ->
                    emitFeedback(friendlyErrorMessage(error, "Could not join the leaderboard."), AppSound.DENIED)
                }
            _isActionBusy.value = false
        }
    }

    fun updateLeaderboardTagline(entryId: String, tagline: String, onDone: () -> Unit = {}) {
        if (guestStore != null) return
        viewModelScope.launch {
            _isActionBusy.value = true
            val profile = (userProfile.value as? UiState.Success)?.data
            val name = profile?.username?.takeIf { it.isNotBlank() }
                ?: authDisplayName?.takeIf { it.isNotBlank() }
                ?: "Artist"
            val avatar = profile?.avatarUrl?.takeIf { it.isNotBlank() } ?: authPhotoUrl.orEmpty()
            repository!!.updateLeaderboardEntry(entryId, name, avatar, tagline)
                .onSuccess {
                    emitFeedback("Entry updated.", AppSound.ACCEPT)
                    onDone()
                }
                .onFailure { error ->
                    emitFeedback(friendlyErrorMessage(error, "Could not update entry."), AppSound.DENIED)
                }
            _isActionBusy.value = false
        }
    }

    fun leaveWeeklyLeaderboard(entryId: String) {
        if (guestStore != null) return
        viewModelScope.launch {
            _isActionBusy.value = true
            repository!!.leaveWeeklyLeaderboard(entryId)
                .onSuccess { emitFeedback("Left this week's leaderboard.", AppSound.CANCEL) }
                .onFailure { error ->
                    emitFeedback(friendlyErrorMessage(error, "Could not leave the leaderboard."), AppSound.DENIED)
                }
            _isActionBusy.value = false
        }
    }

    fun toggleLeaderboardVote(ranked: RankedLeaderboardEntry) {
        if (guestStore != null) {
            viewModelScope.launch {
                emitFeedback("Sign in with Google to vote on the leaderboard.", AppSound.DENIED)
            }
            return
        }
        if (ranked.isCurrentUser) {
            viewModelScope.launch {
                emitFeedback("You can't vote for your own entry.", AppSound.DENIED)
            }
            return
        }
        _soundEvents.tryEmit(if (ranked.hasVoted) AppSound.CANCEL else AppSound.ACCEPT)
        viewModelScope.launch {
            repository!!.toggleLeaderboardVote(ranked.entry, ranked.hasVoted)
                .onFailure { error ->
                    emitFeedback(friendlyErrorMessage(error, "Could not update your vote."), AppSound.DENIED)
                }
        }
    }

    // --- Public Creator Profiles & Trak / Traker / Traking ---

    fun observePublicProfile(userId: String): StateFlow<PublicProfile?> {
        if (guestStore != null || userId.isBlank()) {
            return flowOf<PublicProfile?>(null)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)
        }
        return repository!!.observePublicProfile(userId)
            .catch { error ->
                if (isPureCancellation(error)) throw error
                Log.w(TAG, "Error observing public profile $userId", error)
                emit(null)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)
    }

    fun observeTrakers(userId: String): StateFlow<List<TrakerEntry>> {
        if (guestStore != null || userId.isBlank()) {
            return flowOf<List<TrakerEntry>>(emptyList())
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
        }
        return repository!!.observeTrakers(userId)
            .catch { error ->
                if (isPureCancellation(error)) throw error
                Log.w(TAG, "Error observing trakers for $userId", error)
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
    }

    fun observeCreatorArtworks(creatorId: String): StateFlow<List<ArtworkItem>> {
        return combine(galleryFeed, userArtworks) { feedState, ownState ->
            val feedItems = (feedState as? UiState.Success)?.data.orEmpty()
                .filter { it.creatorId == creatorId }
            val combined = if (creatorId == currentUserId) {
                val ownItems = (ownState as? UiState.Success)?.data.orEmpty()
                (ownItems + feedItems).distinctBy { it.id }
            } else {
                feedItems.distinctBy { it.id }
            }
            combined
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
    }

    fun resolveCreatorFallback(creatorId: String): Pair<String, String> {
        if (creatorId == currentUserId) {
            val profile = (userProfile.value as? UiState.Success)?.data
            return (profile?.username?.ifBlank { authDisplayName ?: "Artist" } ?: "Artist") to
                (profile?.avatarUrl ?: authPhotoUrl.orEmpty())
        }
        val fromFeed = (galleryFeed.value as? UiState.Success)?.data.orEmpty()
            .firstOrNull { it.creatorId == creatorId }
        if (fromFeed != null) {
            return fromFeed.creatorUsername to fromFeed.creatorAvatarUrl
        }
        val fromSaved = (savedArtworks.value as? UiState.Success)?.data.orEmpty()
            .firstOrNull { it.creatorId == creatorId }
        if (fromSaved != null) {
            return fromSaved.creatorUsername to fromSaved.creatorAvatarUrl
        }
        val fromTraking = myTraking.value.firstOrNull { it.targetUserId == creatorId }
        if (fromTraking != null) {
            return fromTraking.targetUsername to fromTraking.targetAvatarUrl
        }
        val fromTrakers = myTrakers.value.firstOrNull { it.followerUserId == creatorId }
        if (fromTrakers != null) {
            return fromTrakers.followerUsername to fromTrakers.followerAvatarUrl
        }
        val fromShowcase = ShowcaseCatalog.items.firstOrNull { it.creatorId == creatorId }
        if (fromShowcase != null) {
            return fromShowcase.creatorUsername to fromShowcase.creatorAvatarUrl
        }
        return "Creator" to ""
    }

    fun toggleTrak(targetUserId: String, targetUsername: String, targetAvatarUrl: String) {
        if (targetUserId.isBlank() || targetUserId == currentUserId) return
        val currentlyTraking = targetUserId in myTrakingIds.value
        val displayName = targetUsername.ifBlank { "Creator" }
        if (guestStore != null) {
            val nowTraking = guestStore.toggleTrak(targetUserId, displayName, targetAvatarUrl)
            viewModelScope.launch {
                emitFeedback(
                    if (nowTraking) "Now Traking $displayName (local)." else "Stopped Traking $displayName.",
                    if (nowTraking) AppSound.ACCEPT else AppSound.CANCEL
                )
            }
            return
        }
        _soundEvents.tryEmit(if (currentlyTraking) AppSound.CANCEL else AppSound.ACCEPT)
        viewModelScope.launch {
            val profile = (userProfile.value as? UiState.Success)?.data
            val myName = profile?.username?.takeIf { it.isNotBlank() }
                ?: authDisplayName?.takeIf { it.isNotBlank() }
                ?: "Artist"
            val myAvatar = profile?.avatarUrl?.takeIf { it.isNotBlank() } ?: authPhotoUrl.orEmpty()
            repository!!.toggleTrak(
                targetUserId = targetUserId,
                targetUsername = displayName,
                targetAvatarUrl = targetAvatarUrl,
                myUsername = myName,
                myAvatarUrl = myAvatar,
                currentlyTraking = currentlyTraking
            ).onSuccess {
                _events.emit(
                    if (currentlyTraking) "Stopped Traking $displayName."
                    else "Now Traking $displayName."
                )
            }.onFailure { error ->
                emitFeedback(friendlyErrorMessage(error, "Could not update Trak status."), AppSound.DENIED)
            }
        }
    }

    private fun isPureCancellation(error: Throwable): Boolean {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return firestoreError == null && error is CancellationException
    }

    private suspend fun <T> handleStreamError(
        error: Throwable,
        fallback: String,
        emitState: suspend (UiState<T>) -> Unit
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallback, rootError)
        emitState(UiState.Error(friendlyErrorMessage(rootError, fallback)))
    }

    private suspend fun handleUnflaggedMatureViolation(
        reason: String,
        artworkTitle: String
    ) {
        val currentStrikes = (userProfile.value as? UiState.Success)?.data?.matureStrikes ?: 0L
        val nextStrike = currentStrikes + 1L
        val cappedStrike = nextStrike.coerceAtMost((MatureEnforcement.MAX_WARNINGS + 1).toLong())
        val safeReason = reason.ifBlank { "18+ mature content detected without enabling the 18+ option." }

        if (guestStore != null) {
            guestStore.recordMatureStrike(
                newStrikeCount = cappedStrike,
                reason = safeReason
            )
        } else {
            repository!!.recordMatureStrike(
                newStrikeCount = cappedStrike,
                reason = safeReason,
                artworkTitle = artworkTitle
            )
        }

        val deleteAccount = nextStrike > MatureEnforcement.MAX_WARNINGS
        _matureWarning.value = MatureWarningState(
            strikeNumber = cappedStrike.toInt(),
            reason = safeReason,
            accountDeleted = deleteAccount,
            artworkTitle = artworkTitle.trim().take(80)
        )
        emitFeedback(
            if (deleteAccount) {
                "Repeated unflagged 18+ violation. Your account is being permanently deleted and banned."
            } else {
                "18+ warning $cappedStrike of ${MatureEnforcement.MAX_WARNINGS}: turn on the 18+ option before uploading."
            },
            AppSound.DENIED
        )
    }

    suspend fun banCurrentUserAccount(reason: String) {
        if (guestStore == null && currentUserEmail.isNotBlank()) {
            repository?.banAccountByEmail(currentUserEmail, reason)
        }
    }

    fun createSavedCollection(
        name: String,
        initialArtworkIds: List<String> = emptyList(),
        onCreated: (String) -> Unit = {}
    ) {
        val cleanName = name.trim().take(40)
        if (cleanName.isBlank()) {
            viewModelScope.launch {
                emitFeedback("Please enter a collage name.", AppSound.DENIED)
            }
            return
        }
        viewModelScope.launch {
            if (guestStore != null) {
                val id = guestStore.createSavedCollection(cleanName, initialArtworkIds)
                if (id.isNotBlank()) {
                    emitFeedback("Created collage \"$cleanName\".", AppSound.ACCEPT)
                    onCreated(id)
                }
            } else {
                repository!!.createSavedCollection(cleanName, initialArtworkIds)
                    .onSuccess { id ->
                        emitFeedback("Created collage \"$cleanName\".", AppSound.ACCEPT)
                        onCreated(id)
                    }
                    .onFailure { error ->
                        emitFeedback(friendlyErrorMessage(error, "Could not create collage."), AppSound.DENIED)
                    }
            }
        }
    }

    fun renameSavedCollection(collectionId: String, newName: String) {
        val cleanName = newName.trim().take(40)
        if (cleanName.isBlank()) {
            viewModelScope.launch {
                emitFeedback("Collage name cannot be empty.", AppSound.DENIED)
            }
            return
        }
        viewModelScope.launch {
            if (guestStore != null) {
                guestStore.renameSavedCollection(collectionId, cleanName)
                emitFeedback("Renamed collage to \"$cleanName\".", AppSound.ACCEPT)
            } else {
                repository!!.renameSavedCollection(collectionId, cleanName)
                    .onSuccess {
                        emitFeedback("Renamed collage to \"$cleanName\".", AppSound.ACCEPT)
                    }
                    .onFailure { error ->
                        emitFeedback(friendlyErrorMessage(error, "Could not rename collage."), AppSound.DENIED)
                    }
            }
        }
    }

    fun setArtworkInCollection(collectionId: String, artworkId: String, include: Boolean) {
        viewModelScope.launch {
            if (guestStore != null) {
                guestStore.setArtworkInCollection(collectionId, artworkId, include)
                emitFeedback(
                    if (include) "Added to collage." else "Removed from collage.",
                    if (include) AppSound.ACCEPT else AppSound.CANCEL
                )
            } else {
                repository!!.setArtworkInCollection(collectionId, artworkId, include)
                    .onSuccess {
                        emitFeedback(
                            if (include) "Added to collage." else "Removed from collage.",
                            if (include) AppSound.ACCEPT else AppSound.CANCEL
                        )
                    }
                    .onFailure { error ->
                        emitFeedback(friendlyErrorMessage(error, "Could not update collage."), AppSound.DENIED)
                    }
            }
        }
    }

    fun deleteSavedCollection(collectionId: String, name: String = "collage") {
        viewModelScope.launch {
            if (guestStore != null) {
                guestStore.deleteSavedCollection(collectionId)
                emitFeedback("Deleted \"$name\".", AppSound.CANCEL)
            } else {
                repository!!.deleteSavedCollection(collectionId)
                    .onSuccess {
                        emitFeedback("Deleted \"$name\".", AppSound.CANCEL)
                    }
                    .onFailure { error ->
                        emitFeedback(friendlyErrorMessage(error, "Could not delete collage."), AppSound.DENIED)
                    }
            }
        }
    }

    // --- Notifications Inbox (Following Post Alerts & 3-Day Auto-Expiration) ---

    private fun startNotificationObservers() {
        viewModelScope.launch {
            while (true) {
                delay(60_000L)
                pruneExpiredNotifications()
            }
        }

        viewModelScope.launch {
            rawNotifications.collect { list ->
                val nowMs = System.currentTimeMillis()
                val expiredIds = list.filter { NotificationTtlPolicy.isExpired(it, nowMs) }
                    .map { it.id }
                    .filter { it.isNotBlank() }
                if (expiredIds.isNotEmpty()) {
                    if (guestStore != null) {
                        guestStore.pruneExpiredNotifications(nowMs)
                    } else {
                        repository?.deleteNotifications(expiredIds)
                    }
                }
            }
        }

        viewModelScope.launch {
            combine(
                ArtspaceNotificationManager.localReminderEvents,
                rawNotifications,
                _notificationsLoaded
            ) { events, existingNotifs, loaded ->
                Triple(events, existingNotifs, loaded)
            }.collect { (events, existingNotifs, loaded) ->
                if (!loaded) return@collect
                val nowMs = System.currentTimeMillis()
                val existingIds = existingNotifs.map { it.id }.toSet()
                events.forEach { ev ->
                    if (ev.createdAtMs <= 0L) return@forEach
                    if (nowMs - ev.createdAtMs >= NotificationTtlPolicy.THREE_DAYS_MS) return@forEach
                    if (ev.id in existingIds) return@forEach
                    if (seenStore?.hasImportedReminder(currentUserId, ev.id) == true) return@forEach
                    if (!inMemoryImportedReminders.add(ev.id)) return@forEach

                    seenStore?.markReminderImported(currentUserId, ev.id)
                    val notification = UserNotification(
                        id = ev.id,
                        userId = currentUserId,
                        type = NotificationTtlPolicy.TYPE_REMINDER,
                        title = ev.title,
                        body = ev.body,
                        read = false,
                        createdAtMs = ev.createdAtMs,
                        expiresAtMs = ev.createdAtMs + NotificationTtlPolicy.THREE_DAYS_MS,
                        createdAt = Timestamp(java.util.Date(ev.createdAtMs))
                    )
                    if (guestStore != null) {
                        guestStore.addNotification(notification, nowMs)
                    } else {
                        repository?.saveNotification(notification)
                    }
                }
            }
        }

        viewModelScope.launch {
            combine(
                approvedArtworksStream,
                myTraking,
                blockedUsers,
                userProfile,
                combine(rawNotifications, _notificationsLoaded) { list, loaded -> list to loaded }
            ) { artState, trakingList, blocked, profileState, notifPair ->
                if (artState !is UiState.Success || !notifPair.second || trakingList.isEmpty()) {
                    return@combine emptyList<Pair<ArtworkItem, Long>>()
                }
                val nowMs = System.currentTimeMillis()
                val trakingByCreatorId = trakingList.associateBy { it.targetUserId }
                val blockedSet = blocked.map { it.blockedUserId }.toSet()
                val profile = (profileState as? UiState.Success)?.data
                val familyOn = AgeSafetyPolicy.isFamilyModeEnforced(profile)
                val existingIds = notifPair.first.map { it.id }.toSet()

                artState.data.mapNotNull { artwork ->
                    if (artwork.isShowcase) return@mapNotNull null
                    if (artwork.creatorId == currentUserId) return@mapNotNull null
                    if (artwork.creatorId in blockedSet) return@mapNotNull null
                    if (familyOn && artwork.matureContent) return@mapNotNull null

                    val trakingEntry = trakingByCreatorId[artwork.creatorId] ?: return@mapNotNull null
                    val artworkCreatedMs = artwork.createdAt?.toDate()?.time ?: return@mapNotNull null
                    val trakingCreatedMs = trakingEntry.createdAt?.toDate()?.time ?: return@mapNotNull null
                    if (artworkCreatedMs <= 0L || trakingCreatedMs <= 0L) return@mapNotNull null
                    if (artworkCreatedMs < trakingCreatedMs - FOLLOW_SKEW_TOLERANCE_MS) return@mapNotNull null
                    if (nowMs - artworkCreatedMs >= NotificationTtlPolicy.THREE_DAYS_MS) return@mapNotNull null

                    val notifId = NotificationTtlPolicy.followingPostNotificationId(artwork.id)
                    if (notifId in existingIds) return@mapNotNull null
                    if (seenStore?.hasHandledArtwork(currentUserId, artwork.id) == true) return@mapNotNull null
                    if (artwork.id in inMemoryHandledArtworks) return@mapNotNull null

                    artwork to artworkCreatedMs
                }
            }.collect { pendingAlerts ->
                pendingAlerts.forEach { (artwork, artworkCreatedMs) ->
                    if (!inMemoryHandledArtworks.add(artwork.id)) return@forEach
                    seenStore?.markArtworkHandled(currentUserId, artwork.id)

                    val creatorName = artwork.creatorUsername.trim().ifBlank { "Creator" }.take(40)
                    val artworkTitle = artwork.title.trim().ifBlank { "New Artwork" }.take(80)
                    val notifId = NotificationTtlPolicy.followingPostNotificationId(artwork.id)
                    val notification = UserNotification(
                        id = notifId,
                        userId = currentUserId,
                        type = NotificationTtlPolicy.TYPE_FOLLOWING_POST,
                        title = "$creatorName shared a new post",
                        body = "\"$artworkTitle\" in ${artwork.category}",
                        creatorId = artwork.creatorId,
                        creatorUsername = creatorName,
                        creatorAvatarUrl = artwork.creatorAvatarUrl,
                        artworkId = artwork.id,
                        artworkTitle = artworkTitle,
                        artworkThumbnailBase64 = artwork.thumbnailBase64.takeIf { it.length <= 160000 }.orEmpty(),
                        artworkImageUrl = artwork.imageUrl,
                        read = false,
                        createdAtMs = artworkCreatedMs,
                        expiresAtMs = artworkCreatedMs + NotificationTtlPolicy.THREE_DAYS_MS,
                        createdAt = Timestamp(java.util.Date(artworkCreatedMs))
                    )

                    val savedOk = if (guestStore != null) {
                        guestStore.addNotification(notification)
                        true
                    } else {
                        repository?.saveNotification(notification)?.isSuccess == true
                    }

                    if (savedOk) {
                        appContext?.let { ctx ->
                            ArtspaceNotificationManager.showFollowingPostNotification(
                                context = ctx,
                                creatorUsername = creatorName,
                                artworkTitle = artworkTitle,
                                artworkId = artwork.id,
                                categoryLabel = artwork.category
                            )
                        }
                    }
                }
            }
        }
    }

    fun pruneExpiredNotifications() {
        val nowMs = System.currentTimeMillis()
        _clockTickMs.value = nowMs
        viewModelScope.launch {
            if (guestStore != null) {
                guestStore.pruneExpiredNotifications(nowMs)
            } else {
                val expiredIds = rawNotifications.value
                    .filter { NotificationTtlPolicy.isExpired(it, nowMs) }
                    .map { it.id }
                    .filter { it.isNotBlank() }
                if (expiredIds.isNotEmpty()) {
                    repository?.deleteNotifications(expiredIds)
                }
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        if (notificationId.isBlank()) return
        val target = rawNotifications.value.firstOrNull { it.id == notificationId } ?: return
        if (target.read) return
        viewModelScope.launch {
            if (guestStore != null) {
                guestStore.markNotificationRead(notificationId, read = true)
            } else {
                repository?.markNotificationRead(notificationId, read = true)
            }
        }
    }

    fun markAllNotificationsRead() {
        val unreadIds = notifications.value.filterNot { it.read }.map { it.id }.filter { it.isNotBlank() }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            if (guestStore != null) {
                guestStore.markAllNotificationsRead()
                emitFeedback("All notifications marked as read.", AppSound.ACCEPT)
            } else {
                repository?.markAllNotificationsRead(unreadIds)
                    ?.onSuccess { emitFeedback("All notifications marked as read.", AppSound.ACCEPT) }
                    ?.onFailure { err ->
                        emitFeedback(friendlyErrorMessage(err, "Could not mark notifications read."), AppSound.DENIED)
                    }
            }
        }
    }

    fun deleteNotification(notificationId: String) {
        if (notificationId.isBlank()) return
        viewModelScope.launch {
            if (guestStore != null) {
                guestStore.deleteNotification(notificationId)
                _soundEvents.emit(AppSound.CANCEL)
            } else {
                repository?.deleteNotification(notificationId)
                    ?.onSuccess { _soundEvents.emit(AppSound.CANCEL) }
                    ?.onFailure { err ->
                        emitFeedback(friendlyErrorMessage(err, "Could not delete notification."), AppSound.DENIED)
                    }
            }
        }
    }

    fun clearAllNotifications() {
        val ids = notifications.value.map { it.id }.filter { it.isNotBlank() }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            if (guestStore != null) {
                guestStore.clearAllNotifications()
                emitFeedback("Notifications cleared.", AppSound.CANCEL)
            } else {
                repository?.deleteNotifications(ids)
                    ?.onSuccess { emitFeedback("Notifications cleared.", AppSound.CANCEL) }
                    ?.onFailure { err ->
                        emitFeedback(friendlyErrorMessage(err, "Could not clear notifications."), AppSound.DENIED)
                    }
            }
        }
    }

    private companion object {
        const val TAG = "ArtspaceVM"
        const val STOP_TIMEOUT_MS = 5000L
        const val FOLLOW_SKEW_TOLERANCE_MS = 15_000L
    }
}

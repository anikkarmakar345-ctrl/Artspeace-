package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.audio.AppSoundManager
import com.example.audio.BackgroundMusicManager
import com.example.data.AppAccentPalette
import com.example.data.AppIconManager
import com.example.data.AppSeasonPreference
import com.example.data.AppThemeMode
import com.example.data.ArtspaceRepository
import com.example.data.GuestLocalStore
import com.example.data.MatureEnforcement
import com.example.data.OnboardingPreferences
import com.example.data.SearchHistoryStore
import com.example.data.ShareLinkHelper
import com.example.data.ThemePreferences
import com.example.data.ViewHistoryStore
import com.example.data.onGoogleSignInClicked
import com.example.data.signOutUser
import com.example.model.ArtworkItem
import com.example.ads.ArtspaceAdManager
import com.example.model.AgeSafetyPolicy
import com.example.model.RelatedArtworkFinder
import com.example.model.UiState
import com.example.model.WeeklyPeriodUtil
import com.example.notifications.ArtspaceNotificationManager
import com.example.ui.components.CopyrightWarningDialog
import com.example.ui.components.CreatorAvatarCircle
import com.example.ui.components.FloatingGlassNavBar
import com.example.ui.components.FloatingNavItem
import com.example.ui.components.MatureWarningDialog
import com.example.ui.components.ReportArtworkDialog
import com.example.ui.components.SavedSuccessPopup
import com.example.ui.components.SoftPinkHomeAccent
import com.example.ui.components.WelcomeAssistantDialog
import com.example.ui.components.InterestSelectionDialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.screens.ArtworkDetailScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreatorProfileScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SavedScreen
import com.example.ui.screens.SettingsSafetyScreen
import com.example.ui.screens.UploadScreen
import com.example.ui.theme.ArtspaceTheme
import com.example.ui.theme.GALLERY_TRANSITION_MS
import com.example.ui.theme.LocalSymbolRed
import com.example.ui.theme.resolveIsDarkTheme
import com.example.viewmodel.ArtspaceViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private object ArtspaceRoutes {
    const val HOME = "home"
    const val EXPLORE = "explore"
    const val UPLOAD = "upload"
    const val SAVED = "saved"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val LEADERBOARD = "leaderboard"
    const val NOTIFICATIONS = "notifications"
    const val DETAIL = "artwork/{artworkId}"
    const val CREATOR = "creator/{creatorId}"

    fun detail(artworkId: String) = "artwork/$artworkId"
    fun creator(creatorId: String) = "creator/${android.net.Uri.encode(creatorId)}"
}

private enum class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(ArtspaceRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    EXPLORE(ArtspaceRoutes.EXPLORE, "Explore", Icons.Filled.Explore, Icons.Outlined.Explore),
    UPLOAD(ArtspaceRoutes.UPLOAD, "Create", Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline),
    SAVED(ArtspaceRoutes.SAVED, "Saved", Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder),
    PROFILE(ArtspaceRoutes.PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person)
}

class MainActivity : ComponentActivity() {
    private val pendingDeepLinkArtworkId = androidx.compose.runtime.mutableStateOf<String?>(null)
    private val pendingOpenNotifications = androidx.compose.runtime.mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.data.configureAppCheck(this, intent)
        pendingDeepLinkArtworkId.value = ShareLinkHelper.parseArtworkId(intent)
        if (intent.getBooleanExtra(ArtspaceNotificationManager.EXTRA_OPEN_NOTIFICATIONS, false)) {
            pendingOpenNotifications.value = true
        }
        ThemePreferences.init(applicationContext)
        ThemePreferences.loadSeasonPreference(applicationContext)
        AppIconManager.init(applicationContext)
        AppSoundManager.init(applicationContext)
        BackgroundMusicManager.init(applicationContext)
        ArtspaceNotificationManager.init(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            val themeMode by ThemePreferences.themeMode.collectAsStateWithLifecycle()
            val accentPalette by ThemePreferences.accentPalette.collectAsStateWithLifecycle()
            val seasonPreference by ThemePreferences.seasonPreference.collectAsStateWithLifecycle()
            val isDark = resolveIsDarkTheme(themeMode)
            val deepLinkArtworkId by pendingDeepLinkArtworkId
            LaunchedEffect(isDark) {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }
            ArtspaceTheme(themeMode = themeMode, accentPalette = accentPalette) {
                ArtspaceAppRoot(
                    themeMode = themeMode,
                    accentPalette = accentPalette,
                    isDarkTheme = isDark,
                    seasonPreference = seasonPreference,
                    pendingDeepLinkArtworkId = deepLinkArtworkId,
                    pendingOpenNotifications = pendingOpenNotifications.value,
                    onConsumeDeepLink = { pendingDeepLinkArtworkId.value = null },
                    onConsumeOpenNotifications = { pendingOpenNotifications.value = false },
                    onThemeModeChange = { mode ->
                        ThemePreferences.setThemeMode(applicationContext, mode)
                    },
                    onAccentPaletteChange = { palette ->
                        ThemePreferences.setAccentPalette(applicationContext, palette)
                    },
                    onSeasonPreferenceChange = { pref ->
                        ThemePreferences.setSeasonPreference(applicationContext, pref)
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")) {
            com.example.data.configureAppCheck(this, intent)
        }
        ShareLinkHelper.parseArtworkId(intent)?.let { artworkId ->
            pendingDeepLinkArtworkId.value = artworkId
        }
        if (intent.getBooleanExtra(ArtspaceNotificationManager.EXTRA_OPEN_NOTIFICATIONS, false)) {
            pendingOpenNotifications.value = true
        }
    }

    override fun onResume() {
        super.onResume()
        BackgroundMusicManager.onAppResume()
    }

    override fun onPause() {
        BackgroundMusicManager.onAppPause()
        super.onPause()
    }

    override fun onDestroy() {
        if (isFinishing) {
            BackgroundMusicManager.release()
            AppSoundManager.release()
        }
        super.onDestroy()
    }
}

@Composable
private fun ArtspaceAppRoot(
    themeMode: AppThemeMode,
    accentPalette: AppAccentPalette,
    isDarkTheme: Boolean,
    seasonPreference: AppSeasonPreference,
    pendingDeepLinkArtworkId: String?,
    pendingOpenNotifications: Boolean,
    onConsumeDeepLink: () -> Unit,
    onConsumeOpenNotifications: () -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onAccentPaletteChange: (AppAccentPalette) -> Unit,
    onSeasonPreferenceChange: (AppSeasonPreference) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth: FirebaseAuth? = remember(context) {
        try {
            if (FirebaseApp.getApps(context).isNotEmpty()) Firebase.auth else null
        } catch (_: Exception) {
            null
        }
    }
    val guestStore = remember(context) { GuestLocalStore(context) }
    val viewHistoryStore = remember(context) { ViewHistoryStore(context.applicationContext) }
    val searchHistoryStore = remember(context) { SearchHistoryStore(context.applicationContext) }

    LaunchedEffect(context) {
        com.example.model.ShowcaseCatalog.ensureLoaded(context.applicationContext)
    }

    var currentUser by remember { mutableStateOf(auth?.currentUser) }
    var deletedReasonBanner by remember { mutableStateOf<String?>(null) }
    val isGuestActive by guestStore.isGuestActive.collectAsStateWithLifecycle()

    val userForAudio = currentUser
    val activeAudioUserId = when {
        userForAudio != null -> userForAudio.uid
        isGuestActive -> GuestLocalStore.GUEST_USER_ID
        else -> null
    }
    LaunchedEffect(activeAudioUserId) {
        BackgroundMusicManager.setActiveUser(context, activeAudioUserId)
    }

    LaunchedEffect(currentUser?.uid, currentUser?.email) {
        val signedIn = currentUser ?: return@LaunchedEffect
        val email = signedIn.email.orEmpty()
        if (email.isBlank()) return@LaunchedEffect
        val localBan = MatureEnforcement.isLocallyBanned(context, email)
        val cloudBan = if (localBan) {
            true
        } else {
            try {
                val databaseId = context.getString(R.string.firestore_database_id)
                val repo = ArtspaceRepository(FirebaseFirestore.getInstance(databaseId))
                repo.isAccountBanned(email)
            } catch (_: Exception) {
                false
            }
        }
        if (cloudBan) {
            MatureEnforcement.recordLocalBan(context, email)
            deletedReasonBanner = "This Google account is permanently banned due to repeated unflagged 18+ content violations."
            AppSoundManager.playDenied()
            BackgroundMusicManager.setActiveUser(context, null)
            signOutUser(CredentialManager.create(context), scope)
            currentUser = null
        }
    }

    DisposableEffect(auth) {
        val firebaseAuth = auth ?: return@DisposableEffect onDispose {}
        val listener = FirebaseAuth.AuthStateListener { state ->
            currentUser = state.currentUser
            if (state.currentUser != null) {
                guestStore.endGuestSession()
            } else if (!guestStore.isGuestActive.value) {
                BackgroundMusicManager.setActiveUser(context, null)
            }
        }
        firebaseAuth.addAuthStateListener(listener)
        onDispose { firebaseAuth.removeAuthStateListener(listener) }
    }

    val startGoogleSignIn: () -> Unit = {
        onGoogleSignInClicked(
            context = context,
            credentialManager = CredentialManager.create(context),
            scope = scope,
            onAuthSuccess = {
                AppSoundManager.playAccept()
                guestStore.endGuestSession()
                currentUser = auth?.currentUser
            },
            onAuthError = { message ->
                AppSoundManager.playDenied()
                android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
            },
            onAuthCancelled = {
                AppSoundManager.playCancel()
            }
        )
    }

    val user = currentUser
    when {
        user != null -> {
            // Key composition and ViewModel by UID so account switches tear down listeners cleanly
            key(user.uid) {
                val viewModel: ArtspaceViewModel = viewModel(
                    key = user.uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            ArtspaceViewModel(
                                repository = ArtspaceRepository(db),
                                guestStore = null,
                                viewHistoryStore = viewHistoryStore,
                                currentUserId = user.uid,
                                authDisplayName = user.displayName,
                                authEmail = user.email,
                                authPhotoUrl = user.photoUrl?.toString(),
                                appContext = app
                            )
                        }
                    }
                )
                ArtspaceShell(
                    viewModel = viewModel,
                    searchHistoryStore = searchHistoryStore,
                    themeMode = themeMode,
                    accentPalette = accentPalette,
                    isDarkTheme = isDarkTheme,
                    seasonPreference = seasonPreference,
                    pendingDeepLinkArtworkId = pendingDeepLinkArtworkId,
                    pendingOpenNotifications = pendingOpenNotifications,
                    onConsumeDeepLink = onConsumeDeepLink,
                    onConsumeOpenNotifications = onConsumeOpenNotifications,
                    onThemeModeChange = onThemeModeChange,
                    onAccentPaletteChange = onAccentPaletteChange,
                    onSeasonPreferenceChange = onSeasonPreferenceChange,
                    onExitGuest = {},
                    onAccountDeletedForCopyright = {
                        deletedReasonBanner = "Your previous account was permanently deleted after repeated copyright violations."
                    },
                    onAccountDeletedForMature = {
                        deletedReasonBanner = "Your account was permanently deleted and this Google account is banned after repeated unflagged 18+ uploads."
                    },
                    onRequestGoogleSignIn = startGoogleSignIn
                )
            }
        }
        isGuestActive -> {
            key(GuestLocalStore.GUEST_USER_ID) {
                val viewModel: ArtspaceViewModel = viewModel(
                    key = GuestLocalStore.GUEST_USER_ID,
                    factory = viewModelFactory {
                        initializer {
                            ArtspaceViewModel(
                                repository = null,
                                guestStore = guestStore,
                                viewHistoryStore = viewHistoryStore,
                                currentUserId = GuestLocalStore.GUEST_USER_ID,
                                authDisplayName = "Guest Artist",
                                authEmail = null,
                                authPhotoUrl = null,
                                appContext = context.applicationContext
                            )
                        }
                    }
                )
                ArtspaceShell(
                    viewModel = viewModel,
                    searchHistoryStore = searchHistoryStore,
                    themeMode = themeMode,
                    accentPalette = accentPalette,
                    isDarkTheme = isDarkTheme,
                    seasonPreference = seasonPreference,
                    pendingDeepLinkArtworkId = pendingDeepLinkArtworkId,
                    pendingOpenNotifications = pendingOpenNotifications,
                    onConsumeDeepLink = onConsumeDeepLink,
                    onConsumeOpenNotifications = onConsumeOpenNotifications,
                    onThemeModeChange = onThemeModeChange,
                    onAccentPaletteChange = onAccentPaletteChange,
                    onSeasonPreferenceChange = onSeasonPreferenceChange,
                    onExitGuest = {
                        BackgroundMusicManager.setActiveUser(context, null)
                        guestStore.endGuestSession()
                    },
                    onAccountDeletedForCopyright = {
                        deletedReasonBanner = "Your guest account and data were deleted after repeated copyright violations."
                    },
                    onAccountDeletedForMature = {
                        deletedReasonBanner = "Your guest account and data were permanently deleted after repeated unflagged 18+ uploads."
                    },
                    onRequestGoogleSignIn = startGoogleSignIn
                )
            }
        }
        else -> {
            AuthScreen(
                onAuthSuccess = {
                    deletedReasonBanner = null
                    guestStore.endGuestSession()
                    currentUser = auth?.currentUser
                },
                onContinueAsGuest = {
                    deletedReasonBanner = null
                    guestStore.startGuestSession()
                },
                deletedReasonBanner = deletedReasonBanner
            )
        }
    }
}

@Composable
private fun ArtspaceShell(
    viewModel: ArtspaceViewModel,
    searchHistoryStore: SearchHistoryStore,
    themeMode: AppThemeMode,
    accentPalette: AppAccentPalette,
    isDarkTheme: Boolean,
    seasonPreference: AppSeasonPreference,
    pendingDeepLinkArtworkId: String?,
    pendingOpenNotifications: Boolean,
    onConsumeDeepLink: () -> Unit,
    onConsumeOpenNotifications: () -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onAccentPaletteChange: (AppAccentPalette) -> Unit,
    onSeasonPreferenceChange: (AppSeasonPreference) -> Unit,
    onExitGuest: () -> Unit,
    onAccountDeletedForCopyright: () -> Unit,
    onAccountDeletedForMature: () -> Unit,
    onRequestGoogleSignIn: () -> Unit
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showChrome = currentRoute in BottomTab.entries.map { it.route } &&
        currentRoute != ArtspaceRoutes.UPLOAD

    val feedState by viewModel.galleryFeed.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val userArtworksState by viewModel.userArtworks.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedIds.collectAsStateWithLifecycle()
    val savedState by viewModel.savedArtworks.collectAsStateWithLifecycle()
    val savedIds by viewModel.savedIds.collectAsStateWithLifecycle()
    val savedCollections by viewModel.savedCollections.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()
    val userReports by viewModel.userReports.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedHashtag by viewModel.selectedHashtag.collectAsStateWithLifecycle()
    val trendingHashtagCategories by viewModel.trendingHashtagCategories.collectAsStateWithLifecycle()
    val isUploading by viewModel.isUploading.collectAsStateWithLifecycle()
    val isScanningContent by viewModel.isScanningContent.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
    val uploadError by viewModel.uploadError.collectAsStateWithLifecycle()
    val isBusy by viewModel.isActionBusy.collectAsStateWithLifecycle()
    val fullMediaCache by viewModel.fullMediaCache.collectAsStateWithLifecycle()
    val extraPhotosCache by viewModel.extraPhotosCache.collectAsStateWithLifecycle()
    val loadingMediaId by viewModel.loadingMediaId.collectAsStateWithLifecycle()
    val copyrightWarning by viewModel.copyrightWarning.collectAsStateWithLifecycle()
    val matureWarning by viewModel.matureWarning.collectAsStateWithLifecycle()
    val myPublicProfile by viewModel.myPublicProfile.collectAsStateWithLifecycle()
    val myTrakers by viewModel.myTrakers.collectAsStateWithLifecycle()
    val myTraking by viewModel.myTraking.collectAsStateWithLifecycle()
    val myTrakingIds by viewModel.myTrakingIds.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val unreadNotificationCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val isCheckingGoogleAge by viewModel.isCheckingGoogleAge.collectAsStateWithLifecycle()
    val googleAgeCheckMessage by viewModel.googleAgeCheckMessage.collectAsStateWithLifecycle()
    val isNewAccountCreated by viewModel.isNewAccountCreated.collectAsStateWithLifecycle()

    val userInterests by viewModel.userInterests.collectAsStateWithLifecycle()
    var showWelcomeAssistant by remember(viewModel.currentUserId) { mutableStateOf(false) }
    var showInterestSelection by remember(viewModel.currentUserId) { mutableStateOf(false) }

    LaunchedEffect(viewModel.currentUserId, viewModel.isGuestMode, isNewAccountCreated) {
        val userId = viewModel.currentUserId
        viewModel.loadUserInterests(context, userId)
        val seenWelcome = OnboardingPreferences.hasSeenWelcomeAssistant(context, userId)
        val completedInterests = OnboardingPreferences.hasCompletedInterestSelection(context, userId)

        if (!seenWelcome && (viewModel.isGuestMode || isNewAccountCreated == true)) {
            showWelcomeAssistant = true
        } else if (seenWelcome && !completedInterests && (viewModel.isGuestMode || isNewAccountCreated == true)) {
            showInterestSelection = true
        }
    }

    val googleAgeConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.handleGoogleAgeConsentResult(
            context = context,
            data = result.data,
            resultOk = result.resultCode == Activity.RESULT_OK
        )
    }

    val launchGoogleAgeVerification: () -> Unit = remember(context, viewModel) {
        {
            val activity = context.findActivity()
            if (activity == null) {
                viewModel.reportGoogleAgeError("Could not open Google verification right now.")
            } else {
                viewModel.startGoogleAgeCheck(activity) { intentSender ->
                    try {
                        googleAgeConsentLauncher.launch(
                            IntentSenderRequest.Builder(intentSender).build()
                        )
                    } catch (_: Throwable) {
                        viewModel.reportGoogleAgeError("Could not launch Google age consent prompt.")
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        ArtspaceAdManager.initialize(context, familyModeEnforced = true)
    }

    LaunchedEffect(userProfileState) {
        val profile = (userProfileState as? UiState.Success)?.data
        ArtspaceAdManager.updateAudienceSafety(AgeSafetyPolicy.isFamilyModeEnforced(profile))
        if (userProfileState is UiState.Success) {
            context.findActivity()?.let { activity ->
                viewModel.tryAutoGoogleAgeCheckOnce(activity)
            }
        }
    }

    var hasNotificationPermission by remember(context) {
        mutableStateOf(ArtspaceNotificationManager.hasNotificationPermission(context))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = ArtspaceNotificationManager.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted && ArtspaceNotificationManager.hasNotificationPermission(context)
        if (granted) {
            ArtspaceNotificationManager.setEnabled(context, true)
            AppSoundManager.playAccept()
            scope.launch {
                snackbarHostState.showSnackbar("Gallery reminders enabled every ${ArtspaceNotificationManager.interval.value.hours} hours")
            }
        } else {
            AppSoundManager.playDenied()
            scope.launch {
                snackbarHostState.showSnackbar("Notification permission denied · You can enable it anytime in Settings")
            }
        }
    }
    LaunchedEffect(context) {
        if (ArtspaceNotificationManager.shouldPromptRuntimePermission(context)) {
            ArtspaceNotificationManager.markRuntimePermissionPrompted(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.soundEvents.collect { sound ->
            AppSoundManager.play(sound)
        }
    }

    var showSavedPopup by remember { mutableStateOf(false) }
    var savedPopupToken by remember { mutableStateOf(0L) }
    LaunchedEffect(viewModel) {
        viewModel.savedPopupEvents.collect { token ->
            savedPopupToken = token
            showSavedPopup = true
        }
    }

    // Open shared post deep link once the gallery catalog/feed is loaded
    LaunchedEffect(pendingDeepLinkArtworkId, feedState) {
        val targetId = pendingDeepLinkArtworkId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val loaded = feedState is UiState.Success
        if (!loaded) return@LaunchedEffect
        val found = viewModel.findArtworkById(targetId)
        if (found != null) {
            onConsumeDeepLink()
            navController.navigate(ArtspaceRoutes.detail(found.id)) {
                launchSingleTop = true
            }
        } else {
            onConsumeDeepLink()
            snackbarHostState.showSnackbar("That shared post is unavailable or private.")
        }
    }

    // Open Notification Place inbox from push intent
    LaunchedEffect(pendingOpenNotifications) {
        if (pendingOpenNotifications) {
            onConsumeOpenNotifications()
            navController.navigate(ArtspaceRoutes.NOTIFICATIONS) {
                launchSingleTop = true
            }
        }
    }

    fun navigateToTab(route: String) {
        AppSoundManager.playClick()
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    var pendingReportArtwork by remember { mutableStateOf<ArtworkItem?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useNavRail = maxWidth >= 600.dp
        val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        val showFloatingPill = showChrome && !useNavRail && !isImeVisible
        val activeUserProfile = (userProfileState as? UiState.Success)?.data
        val navAvatarUrl = activeUserProfile?.avatarUrl.orEmpty()
        val navAvatarUsername = activeUserProfile?.username?.takeIf { it.isNotBlank() } ?: "Artist"
        val symbolRed = LocalSymbolRed.current
        val floatingNavItems = remember(navAvatarUrl, navAvatarUsername, isDarkTheme, symbolRed) {
            val homeActiveTint = if (isDarkTheme) SoftPinkHomeAccent else symbolRed
            val tabActiveTint = if (isDarkTheme) androidx.compose.ui.graphics.Color.White else androidx.compose.ui.graphics.Color(0xFF111111)
            BottomTab.entries.map { tab ->
                FloatingNavItem(
                    route = tab.route,
                    label = tab.label,
                    testTag = "nav_${tab.name.lowercase()}",
                    selectedIcon = tab.selectedIcon,
                    unselectedIcon = tab.unselectedIcon,
                    activeTint = if (tab == BottomTab.HOME) homeActiveTint else tabActiveTint,
                    showAvatar = tab == BottomTab.PROFILE,
                    avatarUrl = navAvatarUrl,
                    avatarUsername = navAvatarUsername
                )
            }
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (showFloatingPill) 82.dp else 0.dp)
                )
            }
        ) { innerPadding ->
            val layoutDirection = LocalLayoutDirection.current
            val isDetailRoute = currentRoute == ArtspaceRoutes.DETAIL
            val appliedPadding = androidx.compose.foundation.layout.PaddingValues(
                start = innerPadding.calculateStartPadding(layoutDirection),
                top = if (isDetailRoute) 0.dp else innerPadding.calculateTopPadding(),
                end = innerPadding.calculateEndPadding(layoutDirection),
                bottom = if (showFloatingPill || isDetailRoute) 0.dp else innerPadding.calculateBottomPadding()
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(appliedPadding)
                    .consumeWindowInsets(appliedPadding)
            ) {
                if (showChrome && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.background,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                    ) {
                        BottomTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    if (tab == BottomTab.PROFILE) {
                                        CreatorAvatarCircle(
                                            username = navAvatarUsername,
                                            avatarUrl = navAvatarUrl,
                                            size = 24.dp,
                                            backgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = LocalSymbolRed.current,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ArtspaceRoutes.HOME,
                        enterTransition = { fadeIn(animationSpec = tween(durationMillis = GALLERY_TRANSITION_MS)) },
                        exitTransition = { fadeOut(animationSpec = tween(durationMillis = GALLERY_TRANSITION_MS)) },
                        popEnterTransition = { fadeIn(animationSpec = tween(durationMillis = GALLERY_TRANSITION_MS)) },
                        popExitTransition = { fadeOut(animationSpec = tween(durationMillis = GALLERY_TRANSITION_MS)) }
                    ) {
                        composable(ArtspaceRoutes.HOME) {
                            val musicEnabled by BackgroundMusicManager.musicEnabled.collectAsStateWithLifecycle()
                            val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
                            val refreshVersion by viewModel.refreshVersion.collectAsStateWithLifecycle()
                            HomeScreen(
                                feedState = feedState,
                                savedIds = savedIds,
                                onArtworkClick = {
                                    AppSoundManager.playClick()
                                    navController.navigate(ArtspaceRoutes.detail(it.id))
                                },
                                onToggleSave = { viewModel.toggleSave(it) },
                                onOpenExplore = { navigateToTab(ArtspaceRoutes.EXPLORE) },
                                onOpenLeaderboard = {
                                    AppSoundManager.playClick()
                                    navController.navigate(ArtspaceRoutes.LEADERBOARD)
                                },
                                unreadNotificationCount = unreadNotificationCount,
                                onOpenNotifications = {
                                    AppSoundManager.playClick()
                                    navController.navigate(ArtspaceRoutes.NOTIFICATIONS)
                                },
                                trendingHashtagCategories = trendingHashtagCategories,
                                seasonPreference = seasonPreference,
                                isDarkTheme = isDarkTheme,
                                onSeasonPreferenceChange = onSeasonPreferenceChange,
                                musicEnabled = musicEnabled,
                                onToggleMusic = {
                                    val next = !musicEnabled
                                    BackgroundMusicManager.setMusicEnabled(context, next)
                                    if (next) AppSoundManager.playAccept() else AppSoundManager.playCancel()
                                },
                                isRefreshing = isRefreshing,
                                refreshVersion = refreshVersion,
                                onRefresh = { viewModel.refreshHomeFeed(silent = false) },
                                onCategoryRefresh = { viewModel.refreshHomeFeed(silent = true) },
                                onShareArtwork = { viewModel.shareArtwork(context, it) },
                                onDownloadArtwork = { viewModel.downloadArtwork(context, it) },
                                onReportArtwork = { pendingReportArtwork = it },
                                userInterests = userInterests
                            )
                        }

                        composable(ArtspaceRoutes.EXPLORE) {
                            val recentSearches by searchHistoryStore.recentSearches.collectAsStateWithLifecycle()
                            ExploreScreen(
                                feedState = feedState,
                                savedIds = savedIds,
                                searchQuery = searchQuery,
                                selectedHashtag = selectedHashtag,
                                recentSearches = recentSearches,
                                onSearchQueryChange = { viewModel.setSearchQuery(it) },
                                onSaveSearch = { searchHistoryStore.addSearch(it) },
                                onRemoveSearch = { searchHistoryStore.removeSearch(it) },
                                onClearSearchHistory = { searchHistoryStore.clearAll() },
                                onSelectHashtag = {
                                    AppSoundManager.playClick()
                                    viewModel.selectHashtag(it)
                                },
                                onArtworkClick = {
                                    AppSoundManager.playClick()
                                    navController.navigate(ArtspaceRoutes.detail(it.id))
                                },
                                onToggleSave = { viewModel.toggleSave(it) },
                                onShareArtwork = { viewModel.shareArtwork(context, it) },
                                onDownloadArtwork = { viewModel.downloadArtwork(context, it) },
                                onReportArtwork = { pendingReportArtwork = it },
                                userInterests = userInterests
                            )
                        }

                        composable(ArtspaceRoutes.UPLOAD) {
                            val profile = (userProfileState as? UiState.Success)?.data
                            UploadScreen(
                                isUploading = isUploading,
                                isScanningContent = isScanningContent,
                                uploadProgress = uploadProgress,
                                onCancelUpload = { viewModel.cancelUpload() },
                                uploadErrorMessage = uploadError,
                                onClearUploadError = { viewModel.clearUploadError() },
                                myArtworksState = userArtworksState,
                                userProfile = profile,
                                onBack = {
                                    AppSoundManager.playCancel()
                                    if (!navController.popBackStack()) {
                                        navigateToTab(ArtspaceRoutes.HOME)
                                    }
                                },
                                onRequestGoogleAgeCheck = launchGoogleAgeVerification,
                                onPublish = { uri, extraUris, url, vidUrl, isVideo, title, desc, category, madeWithAi, matureContent, hashtags, externalLink, onReset ->
                                    viewModel.publishArtwork(
                                        context = context,
                                        selectedImageUri = uri,
                                        extraImageUris = extraUris,
                                        imageUrl = url,
                                        videoUrl = vidUrl,
                                        isVideo = isVideo,
                                        title = title,
                                        description = desc,
                                        category = category,
                                        madeWithAi = madeWithAi,
                                        matureContent = matureContent,
                                        hashtags = hashtags,
                                        externalLink = externalLink
                                    ) { _ ->
                                        onReset()
                                        navigateToTab(ArtspaceRoutes.HOME)
                                    }
                                },
                                onDeleteArtwork = { viewModel.deleteArtwork(it) },
                                onOpenArtwork = {
                                    AppSoundManager.playClick()
                                    navController.navigate(ArtspaceRoutes.detail(it.id))
                                }
                            )
                        }

                        composable(ArtspaceRoutes.SAVED) {
                            SavedScreen(
                                savedState = savedState,
                                collections = savedCollections,
                                onArtworkClick = {
                                    AppSoundManager.playClick()
                                    navController.navigate(ArtspaceRoutes.detail(it.id))
                                },
                                onRemoveSaved = { viewModel.toggleSave(it) },
                                onExploreClick = { navigateToTab(ArtspaceRoutes.EXPLORE) },
                                onCreateCollection = { name, initialIds ->
                                    viewModel.createSavedCollection(name, initialIds)
                                },
                                onRenameCollection = { id, newName ->
                                    viewModel.renameSavedCollection(id, newName)
                                },
                                onDeleteCollection = { id, name ->
                                    viewModel.deleteSavedCollection(id, name)
                                },
                                onSetArtworkInCollection = { id, artworkId, include ->
                                    viewModel.setArtworkInCollection(id, artworkId, include)
                                },
                                onShareArtwork = { viewModel.shareArtwork(context, it) },
                                onDownloadArtwork = { viewModel.downloadArtwork(context, it) },
                                onReportArtwork = { pendingReportArtwork = it }
                            )
                        }

                        composable(ArtspaceRoutes.PROFILE) {
                            val myTrakerCount = maxOf(myPublicProfile?.trakerCount ?: 0L, myTrakers.size.toLong())
                            val myTrakingCount = maxOf(myPublicProfile?.trakingCount ?: 0L, myTraking.size.toLong())
                            ProfileScreen(
                                profileState = userProfileState,
                                userEmail = viewModel.currentUserEmail,
                                themeMode = themeMode,
                                onThemeModeChange = onThemeModeChange,
                                isGuestMode = viewModel.isGuestMode,
                                myArtworksState = userArtworksState,
                                savedCount = savedIds.size,
                                trakerCount = myTrakerCount,
                                trakingCount = myTrakingCount,
                                myTrakers = myTrakers,
                                myTraking = myTraking,
                                onOpenCreatorProfile = { targetId ->
                                    if (targetId == viewModel.currentUserId) {
                                        navigateToTab(ArtspaceRoutes.PROFILE)
                                    } else {
                                        navController.navigate(ArtspaceRoutes.creator(targetId))
                                    }
                                },
                                onEditProfile = { name, bio, avatar, links ->
                                    viewModel.updateProfile(name, bio, avatar, links)
                                },
                                onPickAvatarPhoto = { uri ->
                                    viewModel.updateAvatarFromGallery(context, uri)
                                },
                                onOpenSettings = {
                                    AppSoundManager.playClick()
                                    navController.navigate(ArtspaceRoutes.SETTINGS)
                                },
                                onSignInWithGoogle = onRequestGoogleSignIn,
                                onArtworkClick = {
                                    AppSoundManager.playClick()
                                    navController.navigate(ArtspaceRoutes.detail(it.id))
                                },
                                onDeleteArtwork = { viewModel.deleteArtwork(it) },
                                onUploadClick = { navigateToTab(ArtspaceRoutes.UPLOAD) }
                            )
                        }

                        composable(
                            route = ArtspaceRoutes.DETAIL,
                            arguments = listOf(navArgument("artworkId") { type = NavType.StringType })
                        ) { entry ->
                            val artworkId = entry.arguments?.getString("artworkId").orEmpty()
                            val artwork = viewModel.findArtworkById(artworkId)
                            if (artwork != null) {
                                val commentsFlow = remember(artwork.id) { viewModel.observeComments(artwork.id) }
                                val commentsState by commentsFlow.collectAsStateWithLifecycle()
                                val isPostingComment by viewModel.isPostingComment.collectAsStateWithLifecycle()
                                val relatedArtworks = remember(artwork.id, feedState) {
                                    RelatedArtworkFinder.findRelated(
                                        target = artwork,
                                        candidates = (feedState as? UiState.Success)?.data.orEmpty(),
                                        limit = 12
                                    )
                                }

                                LaunchedEffect(artwork.id) {
                                    viewModel.recordArtworkView(artwork.id)
                                }

                                ArtworkDetailScreen(
                                    artwork = artwork,
                                    currentUserId = viewModel.currentUserId,
                                    isLiked = artwork.id in likedIds,
                                    isSaved = artwork.id in savedIds,
                                    fullMediaBase64 = fullMediaCache[artwork.id],
                                    extraPhotosBase64 = extraPhotosCache[artwork.id].orEmpty(),
                                    isLoadingMedia = loadingMediaId == artwork.id,
                                    isBusy = isBusy,
                                    onLoadFullMedia = { viewModel.loadFullMediaIfNeeded(artwork) },
                                    onBack = {
                                        AppSoundManager.playCancel()
                                        navController.popBackStack()
                                    },
                                    onToggleLike = { viewModel.toggleLike(artwork) },
                                    onToggleSave = { viewModel.toggleSave(artwork) },
                                    onDownload = { viewModel.downloadArtwork(context, artwork) },
                                    onShare = { viewModel.shareArtwork(context, artwork) },
                                    onReport = { reason, details ->
                                        viewModel.reportArtwork(artwork, reason, details)
                                    },
                                    onBlockCreator = {
                                        viewModel.blockCreator(artwork.creatorId, artwork.creatorUsername) {
                                            navController.popBackStack()
                                        }
                                    },
                                    onEditArtwork = { title, desc, cat, madeWithAi, matureContent, hashtags, externalLink ->
                                        viewModel.updateArtwork(
                                            artworkId = artwork.id,
                                            title = title,
                                            description = desc,
                                            category = cat,
                                            madeWithAi = madeWithAi,
                                            matureContent = matureContent,
                                            hashtags = hashtags,
                                            externalLink = externalLink,
                                            context = context
                                        )
                                    },
                                    onDeleteArtwork = {
                                        viewModel.deleteArtwork(artwork) {
                                            navController.popBackStack()
                                        }
                                    },
                                    userProfile = (userProfileState as? UiState.Success)?.data,
                                    onRequestGoogleAgeCheck = launchGoogleAgeVerification,
                                    commentsState = commentsState,
                                    isPostingComment = isPostingComment,
                                    onAddComment = { text, onClear ->
                                        viewModel.addComment(artwork.id, text, onClear)
                                    },
                                    onUpdateComment = { commentId, text ->
                                        viewModel.updateComment(commentId, text)
                                    },
                                    onDeleteComment = { commentId ->
                                        viewModel.deleteComment(commentId)
                                    },
                                    onHashtagClick = { tag ->
                                        viewModel.selectHashtag(tag)
                                        navigateToTab(ArtspaceRoutes.EXPLORE)
                                    },
                                    relatedArtworks = relatedArtworks,
                                    savedIds = savedIds,
                                    onRelatedArtworkClick = { related ->
                                        AppSoundManager.playClick()
                                        navController.navigate(ArtspaceRoutes.detail(related.id))
                                    },
                                    onToggleSaveRelated = { related ->
                                        viewModel.toggleSave(related)
                                    },
                                    isTrakingCreator = artwork.creatorId in myTrakingIds,
                                    onToggleTrakCreator = {
                                        viewModel.toggleTrak(
                                            targetUserId = artwork.creatorId,
                                            targetUsername = artwork.creatorUsername,
                                            targetAvatarUrl = artwork.creatorAvatarUrl
                                        )
                                    },
                                    onOpenCreatorProfile = { targetId ->
                                        if (targetId == viewModel.currentUserId) {
                                            navigateToTab(ArtspaceRoutes.PROFILE)
                                        } else {
                                            navController.navigate(ArtspaceRoutes.creator(targetId))
                                        }
                                    }
                                )
                            } else {
                                LaunchedEffect(Unit) { navController.popBackStack() }
                            }
                        }

                        composable(
                            route = ArtspaceRoutes.CREATOR,
                            arguments = listOf(navArgument("creatorId") { type = NavType.StringType })
                        ) { entry ->
                            val rawId = entry.arguments?.getString("creatorId").orEmpty()
                            val creatorId = remember(rawId) { android.net.Uri.decode(rawId) }
                            val publicProfileFlow = remember(creatorId) { viewModel.observePublicProfile(creatorId) }
                            val trakersFlow = remember(creatorId) { viewModel.observeTrakers(creatorId) }
                            val artworksFlow = remember(creatorId) { viewModel.observeCreatorArtworks(creatorId) }

                            val creatorPublicProfile by publicProfileFlow.collectAsStateWithLifecycle()
                            val creatorTrakers by trakersFlow.collectAsStateWithLifecycle()
                            val creatorArtworks by artworksFlow.collectAsStateWithLifecycle()
                            val (fallbackName, fallbackAvatar) = remember(creatorId, feedState, savedState, myTraking, myTrakers) {
                                viewModel.resolveCreatorFallback(creatorId)
                            }

                            CreatorProfileScreen(
                                creatorId = creatorId,
                                fallbackName = fallbackName,
                                fallbackAvatarUrl = fallbackAvatar,
                                publicProfile = creatorPublicProfile,
                                trakers = creatorTrakers,
                                publishedArtworks = creatorArtworks,
                                savedIds = savedIds,
                                isSelf = creatorId == viewModel.currentUserId,
                                isTraking = creatorId in myTrakingIds,
                                selfTrakingCount = myTraking.size.toLong(),
                                onBack = {
                                    AppSoundManager.playCancel()
                                    navController.popBackStack()
                                },
                                onToggleTrak = { targetId, targetName, targetAvatar ->
                                    viewModel.toggleTrak(targetId, targetName, targetAvatar)
                                },
                                onOpenOwnProfile = { navigateToTab(ArtspaceRoutes.PROFILE) },
                                onOpenCreatorProfile = { nextId ->
                                    if (nextId == viewModel.currentUserId) {
                                        navigateToTab(ArtspaceRoutes.PROFILE)
                                    } else if (nextId != creatorId) {
                                        navController.navigate(ArtspaceRoutes.creator(nextId))
                                    }
                                },
                                onArtworkClick = { art ->
                                    AppSoundManager.playClick()
                                    navController.navigate(ArtspaceRoutes.detail(art.id))
                                },
                                onToggleSave = { art -> viewModel.toggleSave(art) },
                                onShareArtwork = { art -> viewModel.shareArtwork(context, art) },
                                onDownloadArtwork = { art -> viewModel.downloadArtwork(context, art) },
                                onReportArtwork = { art -> pendingReportArtwork = art }
                            )
                        }

                        composable(ArtspaceRoutes.LEADERBOARD) {
                            var isCurrentWeek by remember { mutableStateOf(true) }
                            val weekId = remember(isCurrentWeek) {
                                if (isCurrentWeek) WeeklyPeriodUtil.currentWeekId()
                                else WeeklyPeriodUtil.previousWeekId()
                            }
                            val leaderboardFlow = remember(weekId) {
                                viewModel.observeWeeklyLeaderboard(weekId)
                            }
                            val entriesState by leaderboardFlow.collectAsStateWithLifecycle()

                            LeaderboardScreen(
                                isGuestMode = viewModel.isGuestMode,
                                isCurrentWeekSelected = isCurrentWeek,
                                selectedWeekId = weekId,
                                entriesState = entriesState,
                                isBusy = isBusy,
                                onSelectWeekTab = {
                                    AppSoundManager.playClick()
                                    isCurrentWeek = it
                                },
                                onBack = {
                                    AppSoundManager.playCancel()
                                    navController.popBackStack()
                                },
                                onJoinLeaderboard = { tagline, onDone ->
                                    viewModel.joinWeeklyLeaderboard(tagline, onDone)
                                },
                                onUpdateTagline = { entryId, tagline, onDone ->
                                    viewModel.updateLeaderboardTagline(entryId, tagline, onDone)
                                },
                                onLeaveLeaderboard = { entryId ->
                                    viewModel.leaveWeeklyLeaderboard(entryId)
                                },
                                onVote = { entry -> viewModel.toggleLeaderboardVote(entry) },
                                onExploreCreator = { creatorName ->
                                    viewModel.setSearchQuery(creatorName)
                                    viewModel.selectCategory(null)
                                    navigateToTab(ArtspaceRoutes.EXPLORE)
                                },
                                onSignInWithGoogle = onRequestGoogleSignIn
                            )
                        }

                        composable(ArtspaceRoutes.NOTIFICATIONS) {
                            NotificationsScreen(
                                notifications = notifications,
                                unreadCount = unreadNotificationCount,
                                trakingCount = myTraking.size,
                                onBack = {
                                    AppSoundManager.playCancel()
                                    navController.popBackStack()
                                },
                                onNotificationClick = { item ->
                                    viewModel.markNotificationRead(item.id)
                                    if (item.artworkId.isNotBlank()) {
                                        navController.navigate(ArtspaceRoutes.detail(item.artworkId)) {
                                            launchSingleTop = true
                                        }
                                    } else if (item.creatorId.isNotBlank()) {
                                        if (item.creatorId == viewModel.currentUserId) {
                                            navigateToTab(ArtspaceRoutes.PROFILE)
                                        } else {
                                            navController.navigate(ArtspaceRoutes.creator(item.creatorId)) {
                                                launchSingleTop = true
                                            }
                                        }
                                    }
                                },
                                onMarkAllRead = { viewModel.markAllNotificationsRead() },
                                onDeleteNotification = { id -> viewModel.deleteNotification(id) },
                                onClearAll = { viewModel.clearAllNotifications() },
                                onExploreCreators = { navigateToTab(ArtspaceRoutes.EXPLORE) }
                            )
                        }

                        composable(ArtspaceRoutes.SETTINGS) {
                            val profile = (userProfileState as? UiState.Success)?.data
                            val soundEnabled by AppSoundManager.soundEnabled.collectAsStateWithLifecycle()
                            val musicEnabled by BackgroundMusicManager.musicEnabled.collectAsStateWithLifecycle()
                            val musicVolume by BackgroundMusicManager.musicVolume.collectAsStateWithLifecycle()
                            val customTrackName by BackgroundMusicManager.customTrackName.collectAsStateWithLifecycle()
                            var isLoadingCustomTrack by remember { mutableStateOf(false) }
                            val customAudioLauncher = rememberLauncherForActivityResult(
                                contract = ActivityResultContracts.OpenDocument()
                            ) { uri ->
                                if (uri != null) {
                                    isLoadingCustomTrack = true
                                    scope.launch {
                                        val result = BackgroundMusicManager.setCustomTrackFromUri(context, uri)
                                        isLoadingCustomTrack = false
                                        result.onSuccess { trackName ->
                                            AppSoundManager.playAccept()
                                            snackbarHostState.showSnackbar("Background music set to \"$trackName\"")
                                        }.onFailure { err ->
                                            AppSoundManager.playDenied()
                                            snackbarHostState.showSnackbar(
                                                err.message ?: "Could not load the selected audio file"
                                            )
                                        }
                                    }
                                }
                            }
                            val notificationsEnabled by ArtspaceNotificationManager.notificationsEnabled.collectAsStateWithLifecycle()
                            val notificationInterval by ArtspaceNotificationManager.interval.collectAsStateWithLifecycle()
                            val quietHoursEnabled by ArtspaceNotificationManager.quietHoursEnabled.collectAsStateWithLifecycle()
                            val lastNotificationAtMs by ArtspaceNotificationManager.lastSentAtMs.collectAsStateWithLifecycle()
                            val selectedAppIcon by AppIconManager.selectedIcon.collectAsStateWithLifecycle()
                            SettingsSafetyScreen(
                                profile = profile,
                                themeMode = themeMode,
                                onThemeModeChange = onThemeModeChange,
                                accentPalette = accentPalette,
                                onAccentPaletteChange = onAccentPaletteChange,
                                selectedAppIcon = selectedAppIcon,
                                onSelectAppIcon = { option ->
                                    val changed = AppIconManager.selectIcon(context, option)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (changed) {
                                                "App icon changed to ${option.label}"
                                            } else {
                                                "Saved ${option.label} icon preference"
                                            }
                                        )
                                    }
                                },
                                seasonPreference = seasonPreference,
                                isDarkTheme = isDarkTheme,
                                onSeasonPreferenceChange = onSeasonPreferenceChange,
                                soundEnabled = soundEnabled,
                                onToggleSound = { enabled ->
                                    AppSoundManager.setSoundEnabled(context, enabled)
                                },
                                onPreviewSound = { sound ->
                                    AppSoundManager.play(sound, ignoreRingerMode = false)
                                },
                                musicEnabled = musicEnabled,
                                musicVolume = musicVolume,
                                customTrackName = customTrackName,
                                isLoadingCustomTrack = isLoadingCustomTrack,
                                onToggleMusic = { enabled ->
                                    BackgroundMusicManager.setMusicEnabled(context, enabled)
                                    if (enabled) AppSoundManager.playAccept() else AppSoundManager.playCancel()
                                },
                                onMusicVolumeChange = { vol ->
                                    BackgroundMusicManager.setMusicVolume(context, vol)
                                },
                                onPickCustomAudio = {
                                    AppSoundManager.playClick()
                                    customAudioLauncher.launch(arrayOf("audio/*"))
                                },
                                onResetCustomAudio = {
                                    BackgroundMusicManager.clearCustomTrack(context)
                                    AppSoundManager.playCancel()
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Restored default peaceful gallery music")
                                    }
                                },
                                notificationsEnabled = notificationsEnabled,
                                hasNotificationPermission = hasNotificationPermission,
                                notificationInterval = notificationInterval,
                                quietHoursEnabled = quietHoursEnabled,
                                lastNotificationAtMs = lastNotificationAtMs,
                                unreadNotificationCount = unreadNotificationCount,
                                onOpenNotifications = {
                                    AppSoundManager.playClick()
                                    navController.navigate(ArtspaceRoutes.NOTIFICATIONS)
                                },
                                onToggleNotifications = { enabled ->
                                    ArtspaceNotificationManager.setEnabled(context, enabled)
                                    if (enabled) {
                                        AppSoundManager.playAccept()
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !ArtspaceNotificationManager.hasNotificationPermission(context)
                                        ) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    } else {
                                        AppSoundManager.playCancel()
                                    }
                                },
                                onSelectNotificationInterval = { interval ->
                                    ArtspaceNotificationManager.setInterval(context, interval)
                                    AppSoundManager.playClick()
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Reminders set to ${interval.subtitle.lowercase()}")
                                    }
                                },
                                onToggleQuietHours = { enabled ->
                                    ArtspaceNotificationManager.setQuietHoursEnabled(context, enabled)
                                    if (enabled) AppSoundManager.playAccept() else AppSoundManager.playCancel()
                                },
                                onRequestNotificationPermission = {
                                    AppSoundManager.playClick()
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        ArtspaceNotificationManager.openSystemNotificationSettings(context)
                                    }
                                },
                                onOpenNotificationSettings = {
                                    AppSoundManager.playClick()
                                    ArtspaceNotificationManager.openSystemNotificationSettings(context)
                                },
                                onSendTestNotification = {
                                    if (!ArtspaceNotificationManager.hasNotificationPermission(context)) {
                                        AppSoundManager.playDenied()
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            ArtspaceNotificationManager.openSystemNotificationSettings(context)
                                        }
                                    } else {
                                        val sent = ArtspaceNotificationManager.showReminderNotification(context, force = true)
                                        if (sent) {
                                            AppSoundManager.playAccept()
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Preview notification sent")
                                            }
                                        } else {
                                            AppSoundManager.playDenied()
                                        }
                                    }
                                },
                                isGuestMode = viewModel.isGuestMode,
                                blockedUsers = blockedUsers,
                                reports = userReports,
                                isBusy = isBusy,
                                onBack = {
                                    AppSoundManager.playCancel()
                                    navController.popBackStack()
                                },
                                onUpdatePrivacy = { priv, hide ->
                                    viewModel.updatePrivacy(priv, hide)
                                },
                                onUpdateAgeAndFamilyMode = { birthYear, familyMode ->
                                    val source = profile?.ageVerificationSource
                                        ?.takeIf { it.isNotBlank() }
                                        ?: com.example.model.AgeSafetyPolicy.SOURCE_GOOGLE_OAUTH
                                    viewModel.updateAgeAndFamilyMode(birthYear, familyMode, source)
                                },
                                isCheckingGoogleAge = isCheckingGoogleAge,
                                googleAgeCheckMessage = googleAgeCheckMessage,
                                onCheckAgeWithGoogle = if (viewModel.isGuestMode) null else launchGoogleAgeVerification,
                                onUnblockUser = { blocked ->
                                    viewModel.unblockCreator(blocked.blockedUserId, blocked.blockedUsername)
                                },
                                onSignInWithGoogle = onRequestGoogleSignIn,
                                onOpenWelcomeAssistant = {
                                    AppSoundManager.playClick()
                                    showWelcomeAssistant = true
                                },
                                selectedInterests = userInterests,
                                onEditInterests = {
                                    AppSoundManager.playClick()
                                    showInterestSelection = true
                                },
                                onSignOut = {
                                    AppSoundManager.playCancel()
                                    BackgroundMusicManager.setActiveUser(context, null)
                                    if (viewModel.isGuestMode) {
                                        onExitGuest()
                                    } else {
                                        signOutUser(CredentialManager.create(context), scope)
                                    }
                                },
                                onDeleteAccount = {
                                    val deletedUserId = viewModel.currentUserId
                                    viewModel.deleteAccount {
                                        OnboardingPreferences.clearWelcomeAssistantSeen(context, deletedUserId)
                                        BackgroundMusicManager.clearUserMusicData(context, deletedUserId)
                                        BackgroundMusicManager.setActiveUser(context, null)
                                        if (viewModel.isGuestMode) {
                                            onExitGuest()
                                        } else {
                                            scope.launch {
                                                try {
                                                    Firebase.auth.currentUser?.delete()?.await()
                                                } catch (_: Exception) {
                                                    // If recent-login required, sign out cleanly after deleting data
                                                } finally {
                                                    signOutUser(CredentialManager.create(context), scope)
                                                }
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        pendingReportArtwork?.let { target ->
            ReportArtworkDialog(
                artworkTitle = target.title,
                onDismiss = { pendingReportArtwork = null },
                onSubmit = { reason, details ->
                    viewModel.reportArtwork(target, reason, details)
                    pendingReportArtwork = null
                }
            )
        }

        if (showWelcomeAssistant) {
            WelcomeAssistantDialog(
                displayName = activeUserProfile?.username.orEmpty(),
                isGuestMode = viewModel.isGuestMode,
                onDismiss = {
                    OnboardingPreferences.markWelcomeAssistantSeen(context, viewModel.currentUserId)
                    showWelcomeAssistant = false
                    if (!OnboardingPreferences.hasCompletedInterestSelection(context, viewModel.currentUserId)) {
                        showInterestSelection = true
                    }
                }
            )
        }

        if (showInterestSelection) {
            InterestSelectionDialog(
                initialSelected = userInterests,
                onDismiss = { selected ->
                    viewModel.saveUserInterests(context, viewModel.currentUserId, selected)
                    showInterestSelection = false
                }
            )
        }

        copyrightWarning?.let { warning ->
            CopyrightWarningDialog(
                warning = warning,
                onDismiss = { viewModel.dismissCopyrightWarning() },
                onConfirmAccountDeleted = {
                    viewModel.dismissCopyrightWarning()
                    val deletedUserId = viewModel.currentUserId
                    viewModel.deleteAccount {
                        BackgroundMusicManager.clearUserMusicData(context, deletedUserId)
                        BackgroundMusicManager.setActiveUser(context, null)
                        onAccountDeletedForCopyright()
                        if (viewModel.isGuestMode) {
                            onExitGuest()
                        } else {
                            scope.launch {
                                try {
                                    Firebase.auth.currentUser?.delete()?.await()
                                } catch (_: Exception) {
                                    // If recent-login required, sign out cleanly after wiping Firestore data
                                } finally {
                                    signOutUser(CredentialManager.create(context), scope)
                                }
                            }
                        }
                    }
                }
            )
        }

        matureWarning?.let { warning ->
            MatureWarningDialog(
                warning = warning,
                onDismiss = { viewModel.dismissMatureWarning() },
                onConfirmAccountDeleted = {
                    viewModel.dismissMatureWarning()
                    val bannedEmail = viewModel.currentUserEmail
                    if (bannedEmail.isNotBlank()) {
                        MatureEnforcement.recordLocalBan(context, bannedEmail)
                    }
                    scope.launch {
                        if (!viewModel.isGuestMode && bannedEmail.isNotBlank()) {
                            viewModel.banCurrentUserAccount(warning.reason)
                        }
                        val deletedUserId = viewModel.currentUserId
                        viewModel.deleteAccount {
                            BackgroundMusicManager.clearUserMusicData(context, deletedUserId)
                            BackgroundMusicManager.setActiveUser(context, null)
                            onAccountDeletedForMature()
                            if (viewModel.isGuestMode) {
                                onExitGuest()
                            } else {
                                scope.launch {
                                    try {
                                        Firebase.auth.currentUser?.delete()?.await()
                                    } catch (_: Exception) {
                                        // If recent-login required, sign out cleanly after banning & wiping data
                                    } finally {
                                        signOutUser(CredentialManager.create(context), scope)
                                    }
                                }
                            }
                        }
                    }
                }
            )
        }

        AnimatedVisibility(
            visible = showFloatingPill,
            enter = fadeIn(animationSpec = tween(durationMillis = 200)) +
                slideInVertically(animationSpec = tween(durationMillis = 240)) { it / 2 },
            exit = fadeOut(animationSpec = tween(durationMillis = 160)) +
                slideOutVertically(animationSpec = tween(durationMillis = 200)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        ) {
            FloatingGlassNavBar(
                items = floatingNavItems,
                selectedRoute = currentRoute,
                onSelect = { navigateToTab(it) }
            )
        }

        SavedSuccessPopup(
            visible = showSavedPopup,
            eventToken = savedPopupToken,
            onDismiss = { showSavedPopup = false },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (showFloatingPill) 88.dp else 28.dp)
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

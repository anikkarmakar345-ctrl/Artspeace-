package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.AppSoundManager
import com.example.audio.BackgroundMusicManager
import com.example.data.attemptAutoSignIn
import com.example.data.onGoogleSignInClicked
import com.example.ui.components.ArtspaceGlassButton
import com.example.ui.components.ArtspacePrimaryButton
import com.example.ui.theme.DarkGalleryBg
import com.example.ui.theme.LocalSymbolRed
import com.example.ui.theme.PureCanvas
import com.example.ui.theme.SoftStone
import kotlinx.coroutines.delay

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onContinueAsGuest: () -> Unit,
    deletedReasonBanner: String? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showGuestConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // Let MainActivity finish its initial SurfaceSyncGroup frame before IPC
        withFrameNanos { }
        delay(350L)
        attemptAutoSignIn(
            context = context,
            credentialManager = CredentialManager.create(context),
            scope = scope,
            onAuthSuccess = { onAuthSuccess() },
            onUnauthenticated = {}
        )
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val blendTarget = if (isDark) DarkGalleryBg else PureCanvas
    val authBackgroundBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                0.0f to DarkGalleryBg,
                0.48f to DarkGalleryBg,
                1.0f to Color(0xFF0C0C0B)
            )
        } else {
            Brush.verticalGradient(
                0.0f to PureCanvas,
                0.52f to PureCanvas,
                1.0f to SoftStone
            )
        }
    }

    // Keep status bar icons crisp white over the dark upper animation hero
    if (!view.isInEditMode) {
        DisposableEffect(view, isDark) {
            val window = view.context.findAuthActivity()?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            controller?.isAppearanceLightStatusBars = false
            onDispose {
                controller?.isAppearanceLightStatusBars = !isDark
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(authBackgroundBrush)
    ) {
        val minViewportHeight = maxHeight
        val heroTopOffset = (maxHeight * 0.12f).coerceIn(36.dp, 108.dp)
        val heroVideoHeight = if (maxWidth > 540.dp) {
            340.dp
        } else {
            (maxWidth * 0.70f).coerceIn(230.dp, 310.dp)
        }
        val heroTotalHeight = heroTopOffset + heroVideoHeight

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minViewportHeight)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Full-bleed upper hero with logo animation and wordmark positioned in the middle
            Box(modifier = Modifier.fillMaxWidth()) {
                AuthLogoHeroBanner(
                    blendColor = blendTarget,
                    topOffset = heroTopOffset,
                    videoHeight = heroVideoHeight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroTotalHeight)
                        .align(Alignment.TopCenter)
                        .testTag("auth_logo_showcase")
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .align(Alignment.TopCenter)
                        .padding(top = heroTotalHeight - 24.dp)
                        .padding(horizontal = 24.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.free_community_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Static, timeless Artspace wordmark in crisp editorial ink with subtle crimson accent dot
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("auth_static_heading")
                        )

                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .padding(top = 18.dp)
                            .size(9.dp)
                            .clip(RoundedCornerShape(50))
                            .background(LocalSymbolRed.current)
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.width(120.dp)
                ) {
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        thickness = 0.75.dp,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .rotate(45f)
                            .background(LocalSymbolRed.current.copy(alpha = 0.85f))
                    )
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        thickness = 0.75.dp,
                        color = MaterialTheme.colorScheme.outline
                    )
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                }
            }

            Spacer(Modifier.weight(1f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 24.dp)
                    .padding(top = 36.dp, bottom = 28.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!deletedReasonBanner.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_copyright_deleted_banner")
                    ) {
                        Text(
                            text = deletedReasonBanner,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                if (errorMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                ArtspacePrimaryButton(
                    text = stringResource(R.string.sign_in_google),
                    leadingBadgeText = "G",
                    isLoading = isLoading,
                    loadingText = "Signing in…",
                    enabled = !isLoading,
                    shape = RoundedCornerShape(18.dp),
                    minHeight = 56.dp,
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = CredentialManager.create(context),
                            scope = scope,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            onAuthCancelled = {
                                isLoading = false
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("google_sign_in_button")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudDone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Saves your data in the cloud across reinstalls",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                ArtspaceGlassButton(
                    onClick = { showGuestConfirm = true },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(18.dp),
                    minHeight = 52.dp,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guest_sign_in_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PersonOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Continue as Guest",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhoneAndroid,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Guest data stays on this device and is lost if uninstalled",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Free, non-commercial creative community",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showGuestConfirm) {
        AlertDialog(
            onDismissRequest = { showGuestConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = {
                Text(
                    text = "Continue as Guest?",
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                Text(
                    text = "Your profile, uploads, likes, saved posts, and comments will only be saved on this phone. If you delete and reinstall Artspace, your guest data will be permanently lost.\n\nUse Continue with Google to keep your data backed up and recoverable anytime.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showGuestConfirm = false
                        onContinueAsGuest()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("confirm_guest_button")
                ) {
                    Text("Continue as Guest")
                }
            },
            dismissButton = {
                TextButton(onClick = { showGuestConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Full-width edge-to-edge upper hero animation for the Sign-In screen. Plays the looping
 * widescreen electric Artspace reveal video with center-crop scaling and a smooth multi-stop
 * downward blend into [blendColor].
 */
@Composable
private fun AuthLogoHeroBanner(
    blendColor: Color,
    topOffset: androidx.compose.ui.unit.Dp,
    videoHeight: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isInspection = LocalInspectionMode.current
    val heroSkyColor = Color(0xFF000709)
    val soundSettingEnabled by AppSoundManager.soundEnabled.collectAsStateWithLifecycle()

    var isHeroAudioMuted by remember(soundSettingEnabled) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val deviceSilent = audioManager != null && audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL
        mutableStateOf(!soundSettingEnabled || deviceSilent)
    }
    val currentHeroAudioMuted by rememberUpdatedState(isHeroAudioMuted)

    var videoReady by remember { mutableStateOf(false) }
    val videoAlpha by animateFloatAsState(
        targetValue = if (videoReady) 1f else 0f,
        animationSpec = tween(durationMillis = 360),
        label = "auth_logo_video_alpha"
    )

    val mediaPlayerHolder = remember { arrayOfNulls<MediaPlayer>(1) }
    val surfaceHolder = remember { arrayOfNulls<Surface>(1) }
    val preparedHolder = remember { BooleanArray(1) }

    LaunchedEffect(isHeroAudioMuted) {
        val mp = mediaPlayerHolder[0] ?: return@LaunchedEffect
        if (preparedHolder[0]) {
            val vol = if (isHeroAudioMuted) 0f else 0.9f
            runCatching { mp.setVolume(vol, vol) }
        }
    }

    DisposableEffect(Unit) {
        BackgroundMusicManager.pushTemporaryPause()
        onDispose {
            BackgroundMusicManager.popTemporaryPause()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val mp = mediaPlayerHolder[0] ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> runCatching { if (mp.isPlaying) mp.pause() }
                Lifecycle.Event.ON_RESUME -> runCatching {
                    if (preparedHolder[0] && !mp.isPlaying) mp.start()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            preparedHolder[0] = false
            mediaPlayerHolder[0]?.let { mp ->
                runCatching {
                    if (mp.isPlaying) mp.stop()
                    mp.release()
                }
            }
            mediaPlayerHolder[0] = null
            surfaceHolder[0]?.let { s -> runCatching { s.release() } }
            surfaceHolder[0] = null
        }
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .background(heroSkyColor)
            .testTag("auth_app_logo")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = topOffset)
                .height(videoHeight)
        ) {
            if (videoAlpha < 1f) {
                Image(
                    painter = painterResource(R.drawable.ic_artspace_mark_transparent),
                    contentDescription = "Artspace app logo",
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(Color.White),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(116.dp)
                        .graphicsLayer { alpha = 1f - videoAlpha }
                )
            }

            if (!isInspection) {
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            isOpaque = false
                            val videoDims = intArrayOf(960, 540)
                            fun updateCenterCropTransform() {
                                val viewW = width
                                val viewH = height
                                val vidW = videoDims[0]
                                val vidH = videoDims[1]
                                if (viewW <= 0 || viewH <= 0 || vidW <= 0 || vidH <= 0) return
                                val viewRatio = viewW.toFloat() / viewH.toFloat()
                                val videoRatio = vidW.toFloat() / vidH.toFloat()
                                val scaleX: Float
                                val scaleY: Float
                                if (videoRatio > viewRatio) {
                                    scaleX = videoRatio / viewRatio
                                    scaleY = 1f
                                } else {
                                    scaleX = 1f
                                    scaleY = viewRatio / videoRatio
                                }
                                setTransform(
                                    Matrix().apply {
                                        setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
                                    }
                                )
                            }
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(
                                    surfaceTexture: SurfaceTexture,
                                    width: Int,
                                    height: Int
                                ) {
                                    updateCenterCropTransform()
                                    val renderSurface = Surface(surfaceTexture)
                                    surfaceHolder[0] = renderSurface
                                    runCatching {
                                        val mp = MediaPlayer()
                                        mediaPlayerHolder[0] = mp
                                        mp.setAudioAttributes(
                                            AudioAttributes.Builder()
                                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                                .build()
                                        )
                                        ctx.resources.openRawResourceFd(R.raw.auth_logo_animation).use { afd ->
                                            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                                        }
                                        mp.setSurface(renderSurface)
                                        mp.isLooping = true
                                        val initialVol = if (currentHeroAudioMuted) 0f else 0.9f
                                        mp.setVolume(initialVol, initialVol)
                                        mp.setOnVideoSizeChangedListener { _, vw, vh ->
                                            if (vw > 0 && vh > 0) {
                                                videoDims[0] = vw
                                                videoDims[1] = vh
                                                updateCenterCropTransform()
                                            }
                                        }
                                        mp.setOnPreparedListener { player ->
                                            preparedHolder[0] = true
                                            val preparedVol = if (currentHeroAudioMuted) 0f else 0.9f
                                            runCatching { player.setVolume(preparedVol, preparedVol) }
                                            if (player.videoWidth > 0 && player.videoHeight > 0) {
                                                videoDims[0] = player.videoWidth
                                                videoDims[1] = player.videoHeight
                                            }
                                            updateCenterCropTransform()
                                            player.start()
                                        }
                                        mp.setOnInfoListener { _, what, _ ->
                                            if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                                videoReady = true
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                        mp.setOnErrorListener { _, _, _ ->
                                            videoReady = false
                                            true
                                        }
                                        mp.prepareAsync()
                                    }
                                }

                                override fun onSurfaceTextureSizeChanged(
                                    surfaceTexture: SurfaceTexture,
                                    width: Int,
                                    height: Int
                                ) {
                                    updateCenterCropTransform()
                                }

                                override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                                    preparedHolder[0] = false
                                    mediaPlayerHolder[0]?.let { mp ->
                                        runCatching {
                                            if (mp.isPlaying) mp.stop()
                                            mp.release()
                                        }
                                    }
                                    mediaPlayerHolder[0] = null
                                    surfaceHolder[0]?.let { s -> runCatching { s.release() } }
                                    surfaceHolder[0] = null
                                    return true
                                }

                                override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) {
                                    if (!videoReady) {
                                        videoReady = true
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = videoAlpha }
                )
            }

            // Feather top video boundary seamlessly into the upper hero sky
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(28.dp)
                    .background(
                        Brush.verticalGradient(
                            0.0f to heroSkyColor,
                            1.0f to Color.Transparent
                        )
                    )
            )
        }

        // Seamless multi-stop bottom fade blending the hero animation into the screen background
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(videoHeight * 0.44f)
                .background(
                    Brush.verticalGradient(
                        0.00f to Color.Transparent,
                        0.18f to blendColor.copy(alpha = 0.08f),
                        0.42f to blendColor.copy(alpha = 0.34f),
                        0.66f to blendColor.copy(alpha = 0.68f),
                        0.84f to blendColor.copy(alpha = 0.92f),
                        0.94f to blendColor.copy(alpha = 0.99f),
                        1.00f to blendColor
                    )
                )
        )

        IconButton(
            onClick = { isHeroAudioMuted = !isHeroAudioMuted },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 6.dp, end = 10.dp)
                .testTag("auth_animation_sound_toggle")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.48f))
            ) {
                Icon(
                    imageVector = if (isHeroAudioMuted) {
                        Icons.AutoMirrored.Outlined.VolumeOff
                    } else {
                        Icons.AutoMirrored.Outlined.VolumeUp
                    },
                    contentDescription = if (isHeroAudioMuted) {
                        "Unmute sign-in animation sound"
                    } else {
                        "Mute sign-in animation sound"
                    },
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private tailrec fun Context.findAuthActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findAuthActivity()
    else -> null
}


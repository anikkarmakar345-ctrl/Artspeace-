package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.luminance
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.attemptAutoSignIn
import com.example.data.onGoogleSignInClicked
import com.example.ui.components.ArtspaceGlassButton
import com.example.ui.components.ArtspacePrimaryButton
import com.example.ui.theme.LocalSymbolRed
import com.example.ui.theme.galleryAmbientGradient
import kotlinx.coroutines.delay

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onContinueAsGuest: () -> Unit,
    deletedReasonBanner: String? = null
) {
    val context = LocalContext.current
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

    val haloTransition = rememberInfiniteTransition(label = "logo_halo")
    val haloScale by haloTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_scale"
    )
    val glowAlpha by haloTransition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )
    val floatOffsetDp by haloTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_float"
    )
    val logoBreathScale by haloTransition.animateFloat(
        initialValue = 0.985f,
        targetValue = 1.028f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_breath"
    )
    val orbitAngle by haloTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "logo_orbit"
    )
    val shineProgress by haloTransition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, delayMillis = 500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "logo_shine"
    )

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(galleryAmbientGradient(isDark = isDark))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(12.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Frameless blended Artspace emblem
                PainterlyBlendedLogo(
                    haloScale = haloScale,
                    glowAlpha = glowAlpha,
                    floatOffsetDp = floatOffsetDp,
                    logoBreathScale = logoBreathScale,
                    orbitAngle = orbitAngle,
                    shineProgress = shineProgress,
                    modifier = Modifier
                        .size(220.dp)
                        .testTag("auth_logo_showcase")
                )

                Spacer(Modifier.height(10.dp))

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

                Spacer(Modifier.height(18.dp))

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

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 36.dp),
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
 * Renders the Artspace emblem without hard borders or card frames, using offscreen radial
 * alpha feathering and layered translucent pigment washes so it melts into the screen like
 * a hand-painted gouache and watercolor wash.
 */
@Composable
private fun PainterlyBlendedLogo(
    haloScale: Float,
    glowAlpha: Float,
    floatOffsetDp: Float,
    logoBreathScale: Float,
    orbitAngle: Float,
    shineProgress: Float,
    modifier: Modifier = Modifier
) {
    val accentColor = LocalSymbolRed.current
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val secondaryColor = MaterialTheme.colorScheme.onBackground
    val surfaceLowTint = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // 1. Soft overlapping ambient washes blending the floating emblem into the canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .scale(haloScale)
        ) {
            val w = size.width
            val h = size.height
            val center = Offset(w * 0.5f, h * 0.5f)

            // Soft accent base halo matching the user's chosen UI colour
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.16f + glowAlpha * 0.22f),
                        accentColor.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.50f, h * 0.50f),
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = Offset(w * 0.50f, h * 0.50f)
            )

            // Off-center subtle neutral charcoal shadow wash (top-right)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tertiaryColor.copy(alpha = 0.09f),
                        tertiaryColor.copy(alpha = 0.03f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.62f, h * 0.40f),
                    radius = w * 0.36f
                ),
                radius = w * 0.36f,
                center = Offset(w * 0.62f, h * 0.40f)
            )

            // Off-center soft warm stone mist (bottom-left)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryColor.copy(alpha = 0.22f),
                        secondaryColor.copy(alpha = 0.07f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.36f, h * 0.60f),
                    radius = w * 0.34f
                ),
                radius = w * 0.34f,
                center = Offset(w * 0.36f, h * 0.60f)
            )

            // Delicate subtle sweep arcs framing the blended mark
            val sweepPathTop = Path().apply {
                moveTo(w * 0.18f, h * 0.38f)
                cubicTo(w * 0.32f, h * 0.14f, w * 0.68f, h * 0.12f, w * 0.84f, h * 0.36f)
            }
            drawPath(
                path = sweepPathTop,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        accentColor.copy(alpha = 0.09f),
                        secondaryColor.copy(alpha = 0.06f),
                        Color.Transparent
                    )
                ),
                style = Stroke(width = w * 0.042f, cap = StrokeCap.Round)
            )

            val sweepPathBottom = Path().apply {
                moveTo(w * 0.16f, h * 0.66f)
                cubicTo(w * 0.34f, h * 0.86f, w * 0.66f, h * 0.88f, w * 0.85f, h * 0.64f)
            }
            drawPath(
                path = sweepPathBottom,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        secondaryColor.copy(alpha = 0.06f),
                        accentColor.copy(alpha = 0.08f),
                        Color.Transparent
                    )
                ),
                style = Stroke(width = w * 0.036f, cap = StrokeCap.Round)
            )

            // Delicate flecks around the soft halo
            val flecks = listOf(
                Triple(0.20f, 0.28f, 0.011f),
                Triple(0.79f, 0.25f, 0.009f),
                Triple(0.84f, 0.56f, 0.008f),
                Triple(0.16f, 0.54f, 0.010f),
                Triple(0.73f, 0.77f, 0.009f),
                Triple(0.28f, 0.79f, 0.007f),
                Triple(0.51f, 0.15f, 0.007f)
            )
            flecks.forEachIndexed { idx, (fx, fy, fr) ->
                val tint = if (idx % 2 == 0) accentColor else tertiaryColor
                drawCircle(
                    color = tint.copy(alpha = 0.18f),
                    radius = w * fr,
                    center = Offset(w * fx, h * fy)
                )
            }

            // Soft canvas lift behind emblem core for seamless blending
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        surfaceLowTint.copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = w * 0.36f
                ),
                radius = w * 0.36f,
                center = center
            )
        }

        // 1b. Slow orbiting luminous arc rings behind the emblem
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .rotate(orbitAngle)
        ) {
            val w = size.width
            val ringRadius = w * 0.41f
            val topLeft = Offset((w - ringRadius * 2f) / 2f, (size.height - ringRadius * 2f) / 2f)
            val arcSize = androidx.compose.ui.geometry.Size(ringRadius * 2f, ringRadius * 2f)
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color.Transparent,
                        accentColor.copy(alpha = 0.28f),
                        accentColor.copy(alpha = 0.05f),
                        Color.Transparent
                    )
                ),
                startAngle = 0f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = w * 0.008f, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color.Transparent,
                        secondaryColor.copy(alpha = 0.14f),
                        Color.Transparent
                    )
                ),
                startAngle = 195f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = w * 0.006f, cap = StrokeCap.Round)
            )
            // Orbiting tiny accent spark
            drawCircle(
                color = accentColor.copy(alpha = 0.55f),
                radius = w * 0.014f,
                center = Offset(w * 0.5f + ringRadius, size.height * 0.5f)
            )
        }

        // 2. Cleanly blended transparent geometric A emblem with subtle ambient float & shine
        Box(
            modifier = Modifier
                .size(164.dp)
                .graphicsLayer {
                    translationY = floatOffsetDp.dp.toPx()
                    scaleX = logoBreathScale
                    scaleY = logoBreathScale
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.ic_artspace_mark_transparent),
                contentDescription = "Artspace app logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        if (shineProgress in -0.25f..1.25f) {
                            val bandWidth = size.width * 0.42f
                            val startX = (size.width + bandWidth * 2f) * shineProgress - bandWidth
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.42f),
                                        Color.Transparent
                                    ),
                                    start = Offset(startX, 0f),
                                    end = Offset(startX + bandWidth, size.height)
                                ),
                                blendMode = BlendMode.SrcAtop
                            )
                        }
                    }
                    .testTag("auth_app_logo")
            )
        }
    }
}

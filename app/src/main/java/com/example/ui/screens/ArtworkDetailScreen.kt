package com.example.ui.screens

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloseFullscreen
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.data.ImageMediaHelper
import com.example.data.LinkSafetyHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.model.AgeSafetyPolicy
import com.example.model.ArtCategory
import com.example.model.ArtworkComment
import com.example.model.ArtworkItem
import com.example.model.ReportReason
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.formatVideoDuration
import com.example.ui.components.AiDisclosureBadge
import com.example.ui.components.ArtworkAsyncImage
import com.example.ui.components.ArtworkHashtagChipsRow
import com.example.ui.components.ArtworkMasonryCard
import com.example.ui.components.ArtspaceOrbitLoader
import com.example.ui.components.ArtspacePulseDotsLoader
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.ContentRatingSelector
import com.example.ui.components.CreatorAvatarCircle
import com.example.ui.components.HashtagInputSection
import com.example.ui.components.MadeWithAiSelector
import com.example.ui.components.MatureContentBadge
import com.example.ui.components.ReportArtworkDialog
import com.example.ui.components.TappedWebsiteLinkPopup
import com.example.ui.components.TrakButton
import com.example.ui.components.artspacePressScale
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.components.ZoomableImageBox
import com.example.ui.theme.GALLERY_TRANSITION_MS
import com.example.ui.theme.LocalSymbolRed
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArtworkDetailScreen(
    artwork: ArtworkItem,
    currentUserId: String,
    isLiked: Boolean,
    isSaved: Boolean,
    fullMediaBase64: String?,
    extraPhotosBase64: List<String> = emptyList(),
    isLoadingMedia: Boolean,
    isBusy: Boolean,
    onLoadFullMedia: () -> Unit,
    onBack: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleSave: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onReport: (ReportReason, String) -> Unit,
    onBlockCreator: () -> Unit,
    onEditArtwork: (String, String, ArtCategory, Boolean, Boolean, List<String>, String) -> Unit,
    onDeleteArtwork: () -> Unit,
    userProfile: UserProfile? = null,
    onRequestGoogleAgeCheck: () -> Unit = {},
    commentsState: UiState<List<ArtworkComment>>,
    isPostingComment: Boolean,
    onAddComment: (String, () -> Unit) -> Unit,
    onUpdateComment: (String, String) -> Unit,
    onDeleteComment: (String) -> Unit,
    onHashtagClick: (String) -> Unit = {},
    relatedArtworks: List<ArtworkItem> = emptyList(),
    savedIds: Set<String> = emptySet(),
    onRelatedArtworkClick: (ArtworkItem) -> Unit = {},
    onToggleSaveRelated: (ArtworkItem) -> Unit = {},
    isTrakingCreator: Boolean = false,
    onToggleTrakCreator: () -> Unit = {},
    onOpenCreatorProfile: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val scrollState = rememberScrollState()
    LaunchedEffect(artwork.id) {
        onLoadFullMedia()
        scrollState.scrollTo(0)
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isOwner = artwork.creatorId == currentUserId && !artwork.isShowcase
    val displayLikes = artwork.likeCount + if (isLiked && artwork.isShowcase) 1L else 0L
    val commentCount = (commentsState as? UiState.Success)?.data?.size ?: 0

    var showReportDialog by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showFullscreen by remember { mutableStateOf(false) }
    var isInlineZoomed by remember(artwork.id) { mutableStateOf(false) }
    var isInlinePinching by remember(artwork.id) { mutableStateOf(false) }
    var pinchOverlayActive by remember(artwork.id) { mutableStateOf(false) }
    var pinchOverlayScale by remember(artwork.id) { mutableFloatStateOf(1f) }
    var pinchOverlayOffset by remember(artwork.id) { mutableStateOf(Offset.Zero) }
    var doubleTapOverlayPage by remember(artwork.id) { mutableIntStateOf(0) }
    var doubleTapOverlayFocus by remember(artwork.id) { mutableStateOf<Offset?>(null) }
    var zoomResetSignal by remember(artwork.id) { mutableIntStateOf(0) }
    val safeExternalLink = remember(artwork.externalLink) {
        LinkSafetyHelper.normalizeExternalUrlOrNull(artwork.externalLink).orEmpty()
    }
    val hasWebsiteLink = safeExternalLink.isNotEmpty()
    var inlineLinkPopupOffset by remember(artwork.id, safeExternalLink) { mutableStateOf<Offset?>(null) }
    var editingComment by remember { mutableStateOf<ArtworkComment?>(null) }
    var deletingComment by remember { mutableStateOf<ArtworkComment?>(null) }
    var commentDraft by remember { mutableStateOf("") }

    // Combine cover + extra photos (prefer Cloud Storage HTTPS URLs, then HD base64, then compact thumbnails)
    val extraSlideCount = maxOf(extraPhotosBase64.size, artwork.extraThumbnailsBase64.size, artwork.extraImageUrls.size)
    val totalSlides = if (artwork.isVideo) 1 else 1 + extraSlideCount
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { totalSlides })

    val wholeScreenPinchVisible =
        !artwork.isVideo && doubleTapOverlayFocus == null && (isInlinePinching || pinchOverlayActive)
    val isAnyZoomOverlayVisible = wholeScreenPinchVisible || doubleTapOverlayFocus != null

    LaunchedEffect(pagerState.currentPage, isInlineZoomed, showFullscreen, isAnyZoomOverlayVisible) {
        if (showFullscreen || isInlineZoomed || isAnyZoomOverlayVisible) {
            inlineLinkPopupOffset = null
        }
    }

    BackHandler(enabled = doubleTapOverlayFocus != null || isInlineZoomed) {
        doubleTapOverlayFocus = null
        zoomResetSignal++
        isInlineZoomed = false
        pinchOverlayActive = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .verticalScroll(scrollState, enabled = !isInlineZoomed && !isAnyZoomOverlayVisible)
            .padding(bottom = 28.dp)
    ) {
        // Full-width hero artwork or video extending right up to the top edge with translucent overlay buttons
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                .background(
                    if (artwork.isVideo) Color.Black else MaterialTheme.colorScheme.surfaceVariant
                )
        ) {
            if (artwork.isVideo) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 56.dp, start = 8.dp, end = 8.dp, bottom = 10.dp)
                ) {
                    ArtworkVideoPlayerFrame(
                        artwork = artwork,
                        fullMediaBase64 = fullMediaBase64,
                        isLoadingMedia = isLoadingMedia,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !isInlineZoomed && !isAnyZoomOverlayVisible && totalSlides > 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(artwork.aspectRatio.coerceIn(0.54f, 1.42f))
                ) { page ->
                    ZoomableImageBox(
                        resetKey = "${artwork.id}_$page",
                        externalResetSignal = zoomResetSignal,
                        maxScale = 4.5f,
                        showInlineHint = page == 0 && !isAnyZoomOverlayVisible,
                        showBuiltInResetChip = false,
                        onZoomStateChange = { zoomed ->
                            if (page == pagerState.currentPage) {
                                isInlineZoomed = zoomed
                            }
                        },
                        onPinchActiveChange = { pinching ->
                            if (page == pagerState.currentPage) {
                                isInlinePinching = pinching
                            }
                        },
                        onZoomTransformChange = { active, scale, offset ->
                            if (page == pagerState.currentPage) {
                                pinchOverlayActive = active
                                pinchOverlayScale = scale
                                pinchOverlayOffset = offset
                            }
                        },
                        onDoubleTapZoomAt = { normalizedFocus ->
                            doubleTapOverlayPage = page
                            doubleTapOverlayFocus = normalizedFocus
                        },
                        onTapAt = { tapOffset ->
                            com.example.audio.AppSoundManager.playClick()
                            if (hasWebsiteLink) {
                                inlineLinkPopupOffset = tapOffset
                            } else if (!isInlineZoomed) {
                                showFullscreen = true
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        ArtworkSlideImage(
                            artwork = artwork,
                            slideIndex = page,
                            fullMediaBase64 = fullMediaBase64,
                            extraPhotosBase64 = extraPhotosBase64,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                if (hasWebsiteLink && inlineLinkPopupOffset != null) {
                    TappedWebsiteLinkPopup(
                        url = safeExternalLink,
                        localTapOffset = inlineLinkPopupOffset!!,
                        onDismiss = { inlineLinkPopupOffset = null },
                        secondaryActionLabel = "Fullscreen",
                        useFullscreenIcon = true,
                        onSecondaryAction = { showFullscreen = true }
                    )
                }

                if (totalSlides > 1 && !isInlineZoomed && !isAnyZoomOverlayVisible) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.56f),
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.32f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(14.dp)
                            .testTag("detail_photo_counter")
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1} / $totalSlides",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(totalSlides) { idx ->
                            val active = idx == pagerState.currentPage
                            Box(
                                modifier = Modifier
                                    .size(if (active) 7.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) Color.White else Color.White.copy(alpha = 0.45f)
                                    )
                            )
                        }
                    }
                }

                if (isLoadingMedia) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.56f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = if (totalSlides > 1) 48.dp else 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ArtspacePulseDotsLoader(
                                color = Color.White,
                                dotSize = 5.dp,
                                spacing = 4.dp
                            )
                            Text(
                                text = "Loading HD…",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Delicate top scrim so transparent controls stay crisp on both light and dark posts
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.38f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Floating translucent Back and Flag (or Edit/Delete for owner) buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TranslucentHeroIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    tag = "detail_back_button"
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isOwner) {
                        TranslucentHeroIconButton(
                            icon = Icons.Outlined.Edit,
                            contentDescription = "Edit artwork",
                            onClick = { showEditDialog = true },
                            tag = "detail_edit_button"
                        )
                        TranslucentHeroIconButton(
                            icon = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete artwork",
                            onClick = { showDeleteDialog = true },
                            tag = "detail_delete_button"
                        )
                    } else {
                        TranslucentHeroIconButton(
                            icon = Icons.Outlined.Flag,
                            contentDescription = "Report content",
                            onClick = { showReportDialog = true },
                            tag = "detail_report_button"
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Primary action row: Like, Save, Download, Share
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DetailActionPill(
                icon = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                label = if (displayLikes > 0L) "$displayLikes" else "Like",
                active = isLiked,
                onClick = onToggleLike,
                tag = "detail_like_button",
                modifier = Modifier.weight(1f)
            )
            DetailActionPill(
                icon = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                label = if (isSaved) "Saved" else "Save",
                active = isSaved,
                onClick = onToggleSave,
                tag = "detail_save_button",
                modifier = Modifier.weight(1f)
            )
            DetailActionPill(
                icon = Icons.Outlined.Download,
                label = "Download",
                active = false,
                enabled = !isBusy,
                onClick = onDownload,
                tag = "detail_download_button",
                modifier = Modifier.weight(1f)
            )
            DetailActionPill(
                icon = Icons.Outlined.Share,
                label = "Share",
                active = false,
                onClick = onShare,
                tag = "detail_share_button",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(20.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Category, AI disclosure & quick comment count row
            FlowRow(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = artwork.category,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                AiDisclosureBadge(madeWithAi = artwork.madeWithAi)
                if (artwork.matureContent) {
                    MatureContentBadge(
                        compact = false,
                        modifier = Modifier.testTag("detail_mature_badge")
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .testTag("detail_comment_button")
                        .clickable {
                            scope.launch { scrollState.animateScrollTo(scrollState.maxValue) }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "Jump to comments",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (commentCount > 0) "$commentCount" else "Comment",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Text(
                text = artwork.title,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )

            if (artwork.description.isNotBlank()) {
                Text(
                    text = artwork.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (artwork.externalLink.isNotBlank()) {
                val safeLink = remember(artwork.externalLink) {
                    LinkSafetyHelper.normalizeExternalUrlOrNull(artwork.externalLink).orEmpty()
                }
                if (safeLink.isNotEmpty()) {
                    val domain = remember(safeLink) { LinkSafetyHelper.extractDisplayDomain(safeLink) }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.85.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                com.example.audio.AppSoundManager.playClick()
                                LinkSafetyHelper.openExternalUrl(context, safeLink)
                            }
                            .testTag("detail_external_link_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Language,
                                    contentDescription = "Website link",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = domain,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = safeLink,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.OpenInNew,
                                contentDescription = "Open website",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            ArtworkHashtagChipsRow(
                hashtags = artwork.hashtags,
                onHashtagClick = onHashtagClick
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            // Creator card (tap to view public creator profile: name, photo, published posts)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .testTag("detail_creator_card")
                    .clickable {
                        com.example.audio.AppSoundManager.playClick()
                        onOpenCreatorProfile(artwork.creatorId)
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CreatorAvatarCircle(
                        username = artwork.creatorUsername,
                        avatarUrl = artwork.creatorAvatarUrl,
                        size = 44.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artwork.creatorUsername,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (artwork.isShowcase) "Featured Creator · View posts" else "View profile & posts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!isOwner) {
                        TrakButton(
                            isTraking = isTrakingCreator,
                            onClick = onToggleTrakCreator,
                            compact = true
                        )
                    }
                    if (!isOwner && !artwork.isShowcase) {
                        IconButton(
                            onClick = { showBlockDialog = true },
                            modifier = Modifier.testTag("detail_block_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Block,
                                contentDescription = "Block ${artwork.creatorUsername}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Free non-commercial copyright notice
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Shared freely for personal enjoyment. Respect creator copyright.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            // --- Comments Section ---
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (commentCount > 0) "Comments ($commentCount)" else "Comments",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Comment composer
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commentDraft,
                    onValueChange = { if (it.length <= 500) commentDraft = it },
                    placeholder = {
                        Text(
                            text = "Add a thoughtful comment…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    supportingText = {
                        if (commentDraft.isNotEmpty()) {
                            Text("${commentDraft.length}/500")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .bringIntoViewOnFocus(extraBottomPadding = 36.dp)
                        .testTag("comment_input")
                )

                Surface(
                    shape = CircleShape,
                    color = if (commentDraft.isNotBlank() && !isPostingComment) {
                        MaterialTheme.colorScheme.primary
                    } else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    IconButton(
                        onClick = {
                            val textToSend = commentDraft.trim()
                            if (textToSend.isNotEmpty()) {
                                onAddComment(textToSend) { commentDraft = "" }
                            }
                        },
                        enabled = commentDraft.isNotBlank() && !isPostingComment,
                        modifier = Modifier.testTag("send_comment_button")
                    ) {
                        if (isPostingComment) {
                            ArtspacePulseDotsLoader(
                                color = MaterialTheme.colorScheme.onPrimary,
                                dotSize = 5.dp,
                                spacing = 3.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                contentDescription = "Post comment",
                                tint = if (commentDraft.isNotBlank()) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Comment list
            when (commentsState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ArtspaceOrbitLoader(size = 38.dp)
                    }
                }
                is UiState.Error -> {
                    Text(
                        text = commentsState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                is UiState.Success -> {
                    if (commentsState.data.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No comments yet. Be the first to share your thoughts on this piece.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("comments_list")
                        ) {
                            commentsState.data.forEach { comment ->
                                CommentItemCard(
                                    comment = comment,
                                    isMine = comment.authorId == currentUserId,
                                    onEdit = { editingComment = comment },
                                    onDelete = { deletingComment = comment }
                                )
                            }
                        }
                    }
                }
            }

            // --- Related Posts Section ---
            if (relatedArtworks.isNotEmpty()) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("related_artworks_section"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Related Artwork",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Inspired by ${artwork.category}${
                                    if (artwork.hashtags.isNotEmpty()) " · similar tags" else ""
                                }",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    val leftColumn = remember(relatedArtworks) {
                        relatedArtworks.filterIndexed { index, _ -> index % 2 == 0 }
                    }
                    val rightColumn = remember(relatedArtworks) {
                        relatedArtworks.filterIndexed { index, _ -> index % 2 == 1 }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            leftColumn.forEach { item ->
                                ArtworkMasonryCard(
                                    artwork = item,
                                    isSaved = item.id in savedIds,
                                    onClick = { onRelatedArtworkClick(item) },
                                    onToggleSave = { onToggleSaveRelated(item) }
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            rightColumn.forEach { item ->
                                ArtworkMasonryCard(
                                    artwork = item,
                                    isSaved = item.id in savedIds,
                                    onClick = { onRelatedArtworkClick(item) },
                                    onToggleSave = { onToggleSaveRelated(item) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Whole-screen pinch-to-zoom overlay: covers status bar, nav bar, buttons & text cleanly
    // while fingers are pinching, then springs back smoothly the instant fingers leave the screen.
    if (wholeScreenPinchVisible) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(100f)
                .background(Color.Black)
                .testTag("zoom_guard_overlay")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = pinchOverlayScale
                        scaleY = pinchOverlayScale
                        translationX = pinchOverlayOffset.x
                        translationY = pinchOverlayOffset.y
                    }
            ) {
                ArtworkSlideImage(
                    artwork = artwork,
                    slideIndex = pagerState.currentPage,
                    fullMediaBase64 = fullMediaBase64,
                    extraPhotosBase64 = extraPhotosBase64,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    // Whole-screen double-tap zoom overlay: zooms right at the tapped point, covers the entire
    // screen edge-to-edge while panning freely, and returns to normal on the next double-tap.
    if (doubleTapOverlayFocus != null && !artwork.isVideo) {
        var closingDoubleTap by remember(doubleTapOverlayFocus) { mutableStateOf(false) }
        var overlayLinkPopupOffset by remember(doubleTapOverlayFocus, safeExternalLink) {
            mutableStateOf<Offset?>(null)
        }
        LaunchedEffect(closingDoubleTap) {
            if (closingDoubleTap) {
                kotlinx.coroutines.delay(180)
                doubleTapOverlayFocus = null
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(110f)
                .background(Color.Black)
                .testTag("double_tap_zoom_overlay")
        ) {
            ZoomableImageBox(
                resetKey = "${artwork.id}_dt_${doubleTapOverlayPage}_${doubleTapOverlayFocus}",
                initialFocusFraction = doubleTapOverlayFocus,
                maxScale = 5f,
                doubleTapScale = 2.5f,
                showBuiltInResetChip = true,
                onDoubleTapReset = { closingDoubleTap = true },
                onTapAt = { tapOffset ->
                    if (hasWebsiteLink) {
                        com.example.audio.AppSoundManager.playClick()
                        overlayLinkPopupOffset = tapOffset
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) {
                ArtworkSlideImage(
                    artwork = artwork,
                    slideIndex = doubleTapOverlayPage,
                    fullMediaBase64 = fullMediaBase64,
                    extraPhotosBase64 = extraPhotosBase64,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (hasWebsiteLink && overlayLinkPopupOffset != null) {
                TappedWebsiteLinkPopup(
                    url = safeExternalLink,
                    localTapOffset = overlayLinkPopupOffset!!,
                    onDismiss = { overlayLinkPopupOffset = null }
                )
            }
        }
    }
    }

    if (showFullscreen && !artwork.isVideo) {
        Dialog(
            onDismissRequest = { showFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            var isFullscreenZoomed by remember(artwork.id) { mutableStateOf(false) }
            var fullscreenLinkPopupOffset by remember(artwork.id, safeExternalLink) {
                mutableStateOf<Offset?>(null)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("fullscreen_artwork_dialog")
            ) {
                val fullscreenPagerState = rememberPagerState(
                    initialPage = pagerState.currentPage,
                    pageCount = { totalSlides }
                )
                LaunchedEffect(fullscreenPagerState.currentPage, isFullscreenZoomed) {
                    if (isFullscreenZoomed) {
                        fullscreenLinkPopupOffset = null
                    }
                }
                HorizontalPager(
                    state = fullscreenPagerState,
                    userScrollEnabled = totalSlides > 1 && !isFullscreenZoomed,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    ZoomableImageBox(
                        resetKey = "${artwork.id}_fs_$page",
                        maxScale = 5f,
                        doubleTapScale = 2.5f,
                        onZoomStateChange = { zoomed ->
                            if (page == fullscreenPagerState.currentPage) {
                                isFullscreenZoomed = zoomed
                            }
                        },
                        onTapAt = { tapOffset ->
                            if (hasWebsiteLink) {
                                com.example.audio.AppSoundManager.playClick()
                                fullscreenLinkPopupOffset = tapOffset
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        ArtworkSlideImage(
                            artwork = artwork,
                            slideIndex = page,
                            fullMediaBase64 = fullMediaBase64,
                            extraPhotosBase64 = extraPhotosBase64,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                if (hasWebsiteLink && fullscreenLinkPopupOffset != null) {
                    TappedWebsiteLinkPopup(
                        url = safeExternalLink,
                        localTapOffset = fullscreenLinkPopupOffset!!,
                        onDismiss = { fullscreenLinkPopupOffset = null }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = artwork.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = androidx.compose.ui.graphics.Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .weight(1f)
                    )
                    IconButton(
                        onClick = { showFullscreen = false },
                        modifier = Modifier.testTag("fullscreen_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close fullscreen view",
                            tint = androidx.compose.ui.graphics.Color.White
                        )
                    }
                }

                Text(
                    text = "Pinch or double-tap to zoom",
                    style = MaterialTheme.typography.labelMedium,
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 20.dp)
                )
            }
        }
    }

    if (showReportDialog) {
        ReportArtworkDialog(
            artworkTitle = artwork.title,
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                onReport(reason, details)
                showReportDialog = false
            }
        )
    }

    if (showBlockDialog) {
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Block ${artwork.creatorUsername}?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "Their artworks will be hidden from your Home and Explore feeds. You can unblock them anytime in Settings & Safety.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onBlockCreator()
                        showBlockDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Block")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showBlockDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Delete Artwork?", style = MaterialTheme.typography.headlineSmall) },
            text = { Text("This action permanently removes \"${artwork.title}\" from Artspace.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteArtwork()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showEditDialog) {
        EditArtworkDialog(
            initialTitle = artwork.title,
            initialDescription = artwork.description,
            initialCategory = ArtCategory.fromLabel(artwork.category),
            initialMadeWithAi = artwork.madeWithAi,
            initialMatureContent = artwork.matureContent,
            initialHashtags = artwork.hashtags,
            initialExternalLink = artwork.externalLink,
            userProfile = userProfile,
            onRequestGoogleAgeCheck = onRequestGoogleAgeCheck,
            onDismiss = { showEditDialog = false },
            onSave = { newTitle, newDesc, newCat, newMadeWithAi, newMature, newHashtags, newLink ->
                onEditArtwork(newTitle, newDesc, newCat, newMadeWithAi, newMature, newHashtags, newLink)
                showEditDialog = false
            }
        )
    }

    editingComment?.let { target ->
        EditCommentDialog(
            initialText = target.text,
            onDismiss = { editingComment = null },
            onSave = { updated ->
                onUpdateComment(target.id, updated)
                editingComment = null
            }
        )
    }

    deletingComment?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingComment = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Delete Comment?", style = MaterialTheme.typography.headlineSmall) },
            text = { Text("Remove your comment from \"${artwork.title}\"?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteComment(target.id)
                        deletingComment = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                OutlinedButton(onClick = { deletingComment = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ArtworkVideoPlayerFrame(
    artwork: ArtworkItem,
    fullMediaBase64: String?,
    isLoadingMedia: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPlayingRequested by remember(artwork.id) { mutableStateOf(false) }
    var isBuffering by remember(artwork.id) { mutableStateOf(false) }
    var playbackError by remember(artwork.id) { mutableStateOf<String?>(null) }

    androidx.compose.runtime.DisposableEffect(isPlayingRequested) {
        if (isPlayingRequested) {
            com.example.audio.BackgroundMusicManager.pushTemporaryPause()
        }
        onDispose {
            if (isPlayingRequested) {
                com.example.audio.BackgroundMusicManager.popTemporaryPause()
            }
        }
    }

    val playableUri by produceState<Uri?>(
        initialValue = artwork.videoUrl.takeIf { it.isNotBlank() }?.let { Uri.parse(it) },
        key1 = artwork.id,
        key2 = artwork.videoUrl,
        key3 = fullMediaBase64
    ) {
        value = when {
            artwork.videoUrl.isNotBlank() -> Uri.parse(artwork.videoUrl)
            !fullMediaBase64.isNullOrBlank() -> {
                val file = ImageMediaHelper.writeTempVideoForPlayback(context, artwork.id, fullMediaBase64)
                file?.let { Uri.fromFile(it) }
            }
            else -> null
        }
    }

    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            try {
                videoViewRef?.stopPlayback()
            } catch (_: Exception) {
            }
            videoViewRef = null
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.onBackground)
            .aspectRatio(artwork.aspectRatio.coerceIn(0.62f, 1.78f))
            .testTag("detail_video_container"),
        contentAlignment = Alignment.Center
    ) {
        val activeUri = playableUri
        if (isPlayingRequested && activeUri != null && playbackError == null) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        val controller = MediaController(ctx)
                        controller.setAnchorView(this)
                        setMediaController(controller)
                        setOnPreparedListener { mp ->
                            isBuffering = false
                            mp.isLooping = true
                            start()
                        }
                        setOnErrorListener { _, _, _ ->
                            isBuffering = false
                            playbackError = "Unable to play this video link."
                            true
                        }
                        isBuffering = true
                        tag = activeUri.toString()
                        setVideoURI(activeUri)
                        videoViewRef = this
                    }
                },
                update = { view ->
                    if (view.tag != activeUri.toString()) {
                        view.tag = activeUri.toString()
                        isBuffering = true
                        view.setVideoURI(activeUri)
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("detail_video_player")
            )
            if (isBuffering) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ArtspacePulseDotsLoader(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            dotSize = 5.dp,
                            spacing = 4.dp
                        )
                        Text(
                            text = "Buffering video…",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest
                        )
                    }
                }
            }
        } else {
            ArtworkAsyncImage(
                artwork = artwork,
                contentDescription = artwork.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.28f))
            )

            if (playbackError != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(20.dp)
                ) {
                    Text(
                        text = playbackError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest
                    )
                    Button(
                        onClick = {
                            playbackError = null
                            isPlayingRequested = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text("Retry")
                    }
                }
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(64.dp)
                        .testTag("play_video_button")
                        .clickable(enabled = !isLoadingMedia && activeUri != null) {
                            playbackError = null
                            isPlayingRequested = true
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isLoadingMedia || (artwork.hasInlineMedia && activeUri == null)) {
                            ArtspaceOrbitLoader(
                                size = 34.dp,
                                primaryColor = MaterialTheme.colorScheme.onPrimary,
                                accentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Play video",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }
                if (artwork.durationSec > 0L) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = formatVideoDuration(artwork.durationSec),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentItemCard(
    comment: ArtworkComment,
    isMine: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val timeLabel = remember(comment.createdAt) {
        val date = comment.createdAt?.toDate() ?: return@remember "Just now"
        val diffMs = (System.currentTimeMillis() - date.time).coerceAtLeast(0L)
        when {
            diffMs < TimeUnit.MINUTES.toMillis(1) -> "Just now"
            diffMs < TimeUnit.HOURS.toMillis(1) -> "${TimeUnit.MILLISECONDS.toMinutes(diffMs)}m ago"
            diffMs < TimeUnit.DAYS.toMillis(1) -> "${TimeUnit.MILLISECONDS.toHours(diffMs)}h ago"
            diffMs < TimeUnit.DAYS.toMillis(7) -> "${TimeUnit.MILLISECONDS.toDays(diffMs)}d ago"
            else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("comment_card_${comment.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CreatorAvatarCircle(
                    username = comment.authorUsername,
                    avatarUrl = comment.authorAvatarUrl,
                    size = 30.dp,
                    backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = comment.authorUsername,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isMine) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("edit_comment_${comment.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit comment",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_comment_${comment.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete comment",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 40.dp, end = 8.dp)
            )
        }
    }
}

@Composable
private fun EditCommentDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(decorFitsSystemWindows = false),
        modifier = Modifier
            .systemBarsPadding()
            .imePadding(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text("Edit Comment", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 500) text = it },
                    label = { Text("Comment") },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    supportingText = { Text("${text.length}/500") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("edit_comment_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(text.trim()) },
                enabled = text.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_comment_edit_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TranslucentHeroIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tag: String
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(tag)
    ) {
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.34f),
            border = BorderStroke(0.85.dp, Color.White.copy(alpha = 0.28f)),
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun DetailActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    tag: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val accent = LocalSymbolRed.current
    val interactionSource = remember { MutableInteractionSource() }
    val iconTint by animateColorAsState(
        targetValue = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = GALLERY_TRANSITION_MS),
        label = "detail_action_icon_tint"
    )
    val pillShape = RoundedCornerShape(18.dp)

    Column(
        modifier = modifier
            .artspacePressScale(interactionSource, pressedScale = 0.93f)
            .height(60.dp)
            .clip(pillShape)
            .background(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = pillShape
            )
            .border(
                border = BorderStroke(
                    width = 0.75.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                ),
                shape = pillShape
            )
            .testTag(tag)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                enabled = enabled,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun ArtworkSlideImage(
    artwork: ArtworkItem,
    slideIndex: Int,
    fullMediaBase64: String?,
    extraPhotosBase64: List<String>,
    contentScale: ContentScale,
    modifier: Modifier = Modifier
) {
    if (slideIndex == 0) {
        ArtworkAsyncImage(
            artwork = artwork,
            fullMediaBase64 = fullMediaBase64,
            contentDescription = artwork.title,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        val extraIdx = slideIndex - 1
        val remoteUrl = artwork.extraImageUrls.getOrNull(extraIdx).orEmpty()
        val hdBase64 = extraPhotosBase64.getOrNull(extraIdx).orEmpty()
        val thumbBase64 = artwork.extraThumbnailsBase64.getOrNull(extraIdx).orEmpty()
        val payload = hdBase64.ifBlank { thumbBase64 }
        val isHd = hdBase64.isNotBlank()
        val model by produceState<Any?>(
            initialValue = remoteUrl.takeIf { it.isNotBlank() },
            key1 = artwork.id,
            key2 = slideIndex,
            key3 = remoteUrl.ifBlank { payload }
        ) {
            value = when {
                remoteUrl.isNotBlank() -> remoteUrl
                payload.isNotBlank() -> withContext(Dispatchers.Default) {
                    val key = if (isHd) "extra_hd_${artwork.id}_$slideIndex" else "extra_${artwork.id}_$slideIndex"
                    ImageMediaHelper.decodeBase64Cached(key, payload)
                }
                else -> null
            }
        }
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (model != null) {
                AsyncImage(
                    model = model,
                    contentDescription = "${artwork.title} photo ${slideIndex + 1}",
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                ArtspaceOrbitLoader(size = 38.dp)
            }
        }
    }
}

@Composable
private fun EditArtworkDialog(
    initialTitle: String,
    initialDescription: String,
    initialCategory: ArtCategory,
    initialMadeWithAi: Boolean,
    initialMatureContent: Boolean,
    initialHashtags: List<String>,
    initialExternalLink: String,
    userProfile: UserProfile?,
    onRequestGoogleAgeCheck: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, ArtCategory, Boolean, Boolean, List<String>, String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var description by remember { mutableStateOf(initialDescription) }
    var category by remember { mutableStateOf(initialCategory) }
    var madeWithAi by remember { mutableStateOf(initialMadeWithAi) }
    var matureContent by remember { mutableStateOf(initialMatureContent) }
    var hashtags by remember { mutableStateOf(initialHashtags) }
    var externalLink by remember { mutableStateOf(initialExternalLink) }
    val isLinkValid = remember(externalLink) { LinkSafetyHelper.isValidOptionalUrl(externalLink) }
    val canUploadMature = remember(userProfile) { AgeSafetyPolicy.canUploadMature(userProfile) }
    val isUnder18 = remember(userProfile) { userProfile != null && AgeSafetyPolicy.isUnder18(userProfile.birthYear) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(decorFitsSystemWindows = false),
        modifier = Modifier
            .systemBarsPadding()
            .imePadding(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text("Edit Artwork", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 600) description = it },
                    label = { Text("Description") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                )
                OutlinedTextField(
                    value = externalLink,
                    onValueChange = { if (it.length <= LinkSafetyHelper.MAX_URL_LENGTH) externalLink = it },
                    label = { Text("Website Link (optional)") },
                    placeholder = { Text("https://example.com") },
                    leadingIcon = { Icon(Icons.Outlined.Language, contentDescription = null) },
                    singleLine = true,
                    isError = !isLinkValid,
                    supportingText = if (!isLinkValid) {
                        { Text("Enter a valid http:// or https:// website link") }
                    } else null,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("edit_artwork_link_input")
                )
                CategoryChipRow(
                    selectedCategory = category,
                    onSelectCategory = { if (it != null) category = it },
                    includeAll = false
                )
                MadeWithAiSelector(
                    madeWithAi = madeWithAi,
                    onSelect = { madeWithAi = it }
                )
                ContentRatingSelector(
                    matureContent = matureContent && canUploadMature,
                    canUploadMature = canUploadMature,
                    isUnder18 = isUnder18,
                    onSelect = { matureContent = it },
                    onRequestAgeCheck = {
                        if (!isUnder18) onRequestGoogleAgeCheck()
                    }
                )
                HashtagInputSection(
                    hashtags = hashtags,
                    onHashtagsChange = { hashtags = it },
                    showHelperNote = false
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normalizedLink = LinkSafetyHelper.normalizeExternalUrlOrNull(externalLink).orEmpty()
                    onSave(
                        title.trim(),
                        description.trim(),
                        category,
                        madeWithAi,
                        matureContent && canUploadMature,
                        hashtags,
                        normalizedLink
                    )
                },
                enabled = title.trim().length >= 2 && isLinkValid
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}


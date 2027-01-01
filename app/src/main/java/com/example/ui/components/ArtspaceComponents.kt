package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.ImageMediaHelper
import com.example.data.LinkSafetyHelper
import com.example.model.ArtCategory
import com.example.model.ArtworkItem
import com.example.model.formatVideoDuration
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalSymbolRed
import com.example.ui.theme.SwitchOffBorderDark
import com.example.ui.theme.SwitchOffBorderLight
import com.example.ui.theme.SwitchOffThumbDark
import com.example.ui.theme.SwitchOffThumbLight
import com.example.ui.theme.SwitchOffTrackDark
import com.example.ui.theme.SwitchOffTrackLight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Renders any Artspace artwork (local curated drawable, cached Base64 media, or HTTPS URL)
 * using Coil AsyncImage with a clean soft-stone fallback.
 */
@Composable
fun ArtworkAsyncImage(
    artwork: ArtworkItem,
    fullMediaBase64: String? = null,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    val previewPainter = if (isPreview && artwork.localDrawableRes != null) {
        painterResource(artwork.localDrawableRes)
    } else null

    val model by produceState<Any?>(
        initialValue = when {
            artwork.localDrawableRes != null -> artwork.localDrawableRes
            artwork.imageUrl.isNotBlank() && artwork.thumbnailBase64.isBlank() && fullMediaBase64.isNullOrBlank() ->
                artwork.imageUrl
            else -> null
        },
        key1 = artwork.id,
        key2 = artwork.localDrawableRes,
        key3 = fullMediaBase64 ?: artwork.thumbnailBase64
    ) {
        value = when {
            artwork.localDrawableRes != null -> artwork.localDrawableRes
            !fullMediaBase64.isNullOrBlank() -> withContext(Dispatchers.Default) {
                ImageMediaHelper.decodeBase64Cached("full_${artwork.id}", fullMediaBase64)
            }
            artwork.thumbnailBase64.isNotBlank() -> withContext(Dispatchers.Default) {
                ImageMediaHelper.decodeBase64Cached("thumb_${artwork.id}", artwork.thumbnailBase64)
            }
            artwork.imageUrl.isNotBlank() -> artwork.imageUrl
            else -> null
        }
    }

    val imageRequest = remember(context, model) {
        model?.let {
            ImageRequest.Builder(context)
                .data(it)
                .crossfade(true)
                .build()
        }
    }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = if (artwork.isVideo) Icons.Outlined.Videocam else Icons.Outlined.Palette,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

/**
 * Circular creator avatar supporting HTTPS/HTTP URLs, compact JPEG Base64 gallery data URLs,
 * and a clean monogram initial fallback.
 */
@Composable
fun CreatorAvatarCircle(
    username: String,
    avatarUrl: String,
    size: Dp,
    backgroundColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    border: BorderStroke? = null,
    shadowElevation: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cleanUrl = avatarUrl.trim()
    val isRemoteUrl = cleanUrl.startsWith("https://") || cleanUrl.startsWith("http://")
    val base64Payload = remember(cleanUrl) { ImageMediaHelper.extractAvatarBase64(cleanUrl) }

    val model by produceState<Any?>(
        initialValue = if (isRemoteUrl) cleanUrl else null,
        key1 = cleanUrl
    ) {
        value = when {
            base64Payload != null -> withContext(Dispatchers.Default) {
                val cacheKey = "avatar_${base64Payload.hashCode()}_${base64Payload.length}"
                ImageMediaHelper.decodeBase64Cached(cacheKey, base64Payload)
            }
            isRemoteUrl -> cleanUrl
            else -> null
        }
    }

    val imageRequest = remember(context, model) {
        model?.let {
            ImageRequest.Builder(context)
                .data(it)
                .crossfade(true)
                .build()
        }
    }

    val initialFontSize = remember(size) {
        when {
            size >= 72.dp -> 34.sp
            size >= 40.dp -> 18.sp
            size >= 28.dp -> 13.sp
            else -> 9.sp
        }
    }

    Surface(
        shape = CircleShape,
        color = backgroundColor,
        border = border,
        shadowElevation = shadowElevation,
        modifier = modifier.size(size)
    ) {
        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = "$username profile picture",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = username.firstOrNull()?.uppercase() ?: "A",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = initialFontSize,
                        fontWeight = FontWeight.Bold,
                        lineHeight = initialFontSize
                    ),
                    color = contentColor,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Lean Pinterest-inspired masonry artwork card showing the image/video, optional compact status
 * badges, and strictly the art title with a right-side three-dot menu under the post.
 */
@Composable
fun ArtworkMasonryCard(
    artwork: ArtworkItem,
    isSaved: Boolean,
    onClick: () -> Unit,
    onToggleSave: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onReport: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    showTodayBadge: Boolean = false,
    @Suppress("UNUSED_PARAMETER") transparentControls: Boolean = false,
    photoCycleTick: Int = 0,
    fixedImageAspectRatio: Float? = null,
    modifier: Modifier = Modifier
) {
    val cycleSlidesCount = if (artwork.isMultiPhoto) 1 + artwork.extraThumbnailsBase64.size else 1
    val activeSlideIndex = if (cycleSlidesCount > 1) photoCycleTick % cycleSlidesCount else 0
    val safeExternalUrl = remember(artwork.externalLink) {
        LinkSafetyHelper.normalizeExternalUrlOrNull(artwork.externalLink).orEmpty()
    }
    val hasExternalLink = safeExternalUrl.isNotEmpty()
    val externalDomain = remember(safeExternalUrl) {
        if (hasExternalLink) LinkSafetyHelper.extractDisplayDomain(safeExternalUrl) else ""
    }
    var tappedLinkPopupOffset by remember(artwork.id, safeExternalUrl) {
        mutableStateOf<Offset?>(null)
    }
    var showActionsPopup by remember(artwork.id) { mutableStateOf(false) }
    val hasMenuActions = onToggleSave != null ||
        onShare != null ||
        onDownload != null ||
        onReport != null ||
        onDelete != null

    Box(modifier = modifier.fillMaxWidth()) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("artwork_card_${artwork.id}")
            .then(
                if (hasExternalLink) {
                    Modifier.pointerInput(artwork.id, safeExternalUrl) {
                        detectTapGestures(
                            onTap = { tapOffset ->
                                com.example.audio.AppSoundManager.playClick()
                                tappedLinkPopupOffset = tapOffset
                            }
                        )
                    }
                } else {
                    Modifier.clickable(onClick = onClick)
                }
            )
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shadowElevation = 1.dp,
            border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
            ) {
                val cardAspect = fixedImageAspectRatio ?: artwork.aspectRatio.coerceIn(0.56f, 1.42f)
                if (cycleSlidesCount > 1) {
                    Crossfade(
                        targetState = activeSlideIndex,
                        animationSpec = tween(durationMillis = 480),
                        label = "masonry_photo_cycle_${artwork.id}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(cardAspect)
                    ) { slideIdx ->
                        if (slideIdx == 0) {
                            ArtworkAsyncImage(
                                artwork = artwork,
                                contentDescription = artwork.title,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            val extraBase64 = artwork.extraThumbnailsBase64.getOrNull(slideIdx - 1).orEmpty()
                            val extraBitmap by produceState<Any?>(
                                initialValue = null,
                                key1 = artwork.id,
                                key2 = slideIdx,
                                key3 = extraBase64
                            ) {
                                value = if (extraBase64.isNotBlank()) {
                                    withContext(Dispatchers.Default) {
                                        ImageMediaHelper.decodeBase64Cached(
                                            "extra_${artwork.id}_$slideIdx",
                                            extraBase64
                                        )
                                    }
                                } else null
                            }
                            if (extraBitmap != null) {
                                AsyncImage(
                                    model = extraBitmap,
                                    contentDescription = "${artwork.title} photo ${slideIdx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                ArtworkAsyncImage(
                                    artwork = artwork,
                                    contentDescription = artwork.title,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                } else {
                    ArtworkAsyncImage(
                        artwork = artwork,
                        contentDescription = artwork.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(cardAspect)
                    )
                }

                if (showTodayBadge || artwork.madeWithAi || artwork.matureContent) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (artwork.matureContent) {
                            MatureContentBadge(
                                compact = true,
                                modifier = Modifier.testTag("mature_badge_${artwork.id}")
                            )
                        }
                        if (showTodayBadge) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                modifier = Modifier.testTag("today_badge_${artwork.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Schedule,
                                        contentDescription = "Uploaded today",
                                        tint = LocalSymbolRed.current,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "Today",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        if (artwork.madeWithAi) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f),
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
                                modifier = Modifier.testTag("ai_badge_${artwork.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoAwesome,
                                        contentDescription = "AI-Generated artwork",
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "AI",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // Clean card imagery without floating Save overlay; all post actions live in the three-dot menu below.

                if (artwork.isVideo) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .testTag("video_badge_${artwork.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Video",
                                tint = MaterialTheme.colorScheme.surfaceContainerLowest,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = formatVideoDuration(artwork.durationSec),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest
                            )
                        }
                    }
                }

                if (artwork.isMultiPhoto) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.56f),
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.34f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .testTag("multi_photo_badge_${artwork.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Collections,
                                contentDescription = "${artwork.totalPhotos} photos",
                                tint = Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "${activeSlideIndex + 1}/${artwork.totalPhotos}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }
                }

                if (hasExternalLink) {
                    val linkBadgeAlignment = when {
                        !artwork.isVideo -> Alignment.BottomStart
                        !artwork.isMultiPhoto -> Alignment.BottomEnd
                        else -> Alignment.BottomEnd
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.62f),
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.36f)),
                        modifier = Modifier
                            .align(linkBadgeAlignment)
                            .padding(
                                start = 8.dp,
                                end = 8.dp,
                                bottom = if (artwork.isVideo && artwork.isMultiPhoto) 34.dp else 8.dp
                            )
                            .testTag("website_badge_${artwork.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 128.dp)
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Language,
                                contentDescription = "Website link",
                                tint = Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = externalDomain,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 3.dp, top = 1.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = artwork.title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 14.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (hasMenuActions) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val compactW = minOf(placeable.width, 32.dp.roundToPx())
                        val compactH = minOf(placeable.height, 20.dp.roundToPx())
                        layout(compactW, compactH) {
                            placeable.placeRelative(
                                (compactW - placeable.width) / 2,
                                (compactH - placeable.height) / 2
                            )
                        }
                    }
                ) {
                    IconButton(
                        onClick = {
                            com.example.audio.AppSoundManager.playClick()
                            showActionsPopup = true
                        },
                        modifier = Modifier.testTag("artwork_more_${artwork.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreHoriz,
                            contentDescription = "More options for ${artwork.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    if (showActionsPopup) {
                        ArtworkActionsPopup(
                            isSaved = isSaved,
                            onDismiss = { showActionsPopup = false },
                            onToggleSave = onToggleSave,
                            onShare = onShare,
                            onDownload = onDownload,
                            onReport = onReport,
                            onDelete = onDelete
                        )
                    }
                }
            }
        }
    }

    if (hasExternalLink && tappedLinkPopupOffset != null) {
        TappedWebsiteLinkPopup(
            url = safeExternalUrl,
            localTapOffset = tappedLinkPopupOffset!!,
            onDismiss = { tappedLinkPopupOffset = null },
            secondaryActionLabel = "Open Post",
            useFullscreenIcon = false,
            onSecondaryAction = onClick
        )
    }
    }
}

@Composable
fun ArtspaceSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    onSearch: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewOnFocus()
            .testTag("search_input"),
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onSearch,
                        modifier = Modifier.testTag("search_submit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.testTag("clear_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        shape = RoundedCornerShape(50),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            focusedBorderColor = MaterialTheme.colorScheme.onBackground,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            cursorColor = MaterialTheme.colorScheme.onBackground
        )
    )
}

@Composable
fun CategoryChipRow(
    selectedCategory: ArtCategory?,
    onSelectCategory: (ArtCategory?) -> Unit,
    includeAll: Boolean = true,
    transparentStyle: Boolean = false,
    extraTags: List<com.example.model.HashtagCategory> = emptyList(),
    selectedTag: String? = null,
    onSelectTag: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val normalizedCategoryLabels = remember {
        ArtCategory.entries.map { it.label.replace(" ", "").lowercase() }.toSet()
    }
    val uniqueExtraTags = remember(extraTags, normalizedCategoryLabels) {
        extraTags.filter { it.label.replace(" ", "").lowercase() !in normalizedCategoryLabels }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (includeAll) {
            val isAllSelected = selectedCategory == null && selectedTag == null
            if (transparentStyle) {
                GlassChipButton(
                    label = "All",
                    selected = isAllSelected,
                    onClick = { onSelectCategory(null) },
                    modifier = Modifier.testTag("category_chip_all")
                )
            } else {
                FilterChip(
                    selected = isAllSelected,
                    onClick = { onSelectCategory(null) },
                    label = {
                        Text(
                            text = "All",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isAllSelected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        )
                    },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondary,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isAllSelected,
                        borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                        selectedBorderColor = MaterialTheme.colorScheme.secondary,
                        borderWidth = 1.dp,
                        selectedBorderWidth = 1.dp
                    ),
                    modifier = Modifier.testTag("category_chip_all")
                )
            }
        }
        ArtCategory.entries.forEach { category ->
            val selected = selectedCategory == category
            if (transparentStyle) {
                GlassChipButton(
                    label = category.label,
                    selected = selected,
                    onClick = { onSelectCategory(if (selected && includeAll) null else category) },
                    modifier = Modifier.testTag("category_chip_${category.name.lowercase()}")
                )
            } else {
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCategory(if (selected && includeAll) null else category) },
                    label = {
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        )
                    },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondary,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                        selectedBorderColor = MaterialTheme.colorScheme.secondary,
                        borderWidth = 1.dp,
                        selectedBorderWidth = 1.dp
                    ),
                    modifier = Modifier.testTag("category_chip_${category.name.lowercase()}")
                )
            }
        }
        if (onSelectTag != null) {
            uniqueExtraTags.forEach { tagCategory ->
                val isSelected = selectedTag.equals(tagCategory.tag, ignoreCase = true)
                val cleanLabel = tagCategory.label.removePrefix("#")
                if (transparentStyle) {
                    GlassChipButton(
                        label = cleanLabel,
                        selected = isSelected,
                        onClick = { onSelectTag(tagCategory.tag) },
                        modifier = Modifier.testTag("category_chip_tag_${tagCategory.tag}")
                    )
                } else {
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectTag(tagCategory.tag) },
                        label = {
                            Text(
                                text = cleanLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            )
                        },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondary,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                            selectedBorderColor = MaterialTheme.colorScheme.secondary,
                            borderWidth = 1.dp,
                            selectedBorderWidth = 1.dp
                        ),
                        modifier = Modifier.testTag("category_chip_tag_${tagCategory.tag}")
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassChipButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val textColor = when {
        selected && isDark -> SoftPinkHomeAccent
        selected -> LocalSymbolRed.current
        isDark -> Color.White.copy(alpha = 0.92f)
        else -> Color(0xFF1C1C1C)
    }
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .artspaceGlassPill(shape = CircleShape, selected = selected, shadowElevation = if (selected) 8.dp else 4.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
fun EmptyGalleryState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.secondaryContainer
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Palette,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (action != null) {
            Spacer(Modifier.height(4.dp))
            action()
        }
    }
}

@Composable
fun LoadingGalleryState(
    message: String = "Preparing gallery…",
    showSkeleton: Boolean = true,
    modifier: Modifier = Modifier
) {
    ArtspaceLoadingView(
        message = message,
        showSkeleton = showSkeleton,
        modifier = modifier
    )
}

/**
 * Clickable row of validated external profile website links (strictly http/https).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileLinksRow(
    links: List<String>,
    modifier: Modifier = Modifier
) {
    val cleanLinks = remember(links) { LinkSafetyHelper.sanitizeStoredLinks(links) }
    if (cleanLinks.isEmpty()) return
    val context = LocalContext.current

    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        cleanLinks.forEachIndexed { index, url ->
            val domain = remember(url) { LinkSafetyHelper.extractDisplayDomain(url) }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable {
                        com.example.audio.AppSoundManager.playClick()
                        LinkSafetyHelper.openExternalUrl(context, url)
                    }
                    .testTag("profile_link_chip_$index")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = "Open link $domain",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = domain,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Shared high-contrast switch palette for Artspace toggles. Ensures the OFF state has
 * a clearly distinct track, inner thumb circle, and border instead of blending into one flat shape,
 * while the ON state stands out clearly with the active theme accent or gallery ink.
 */
@Composable
fun artspaceSwitchColors(): SwitchColors {
    val isDark = LocalIsDarkTheme.current
    val offTrack = if (isDark) SwitchOffTrackDark else SwitchOffTrackLight
    val offThumb = if (isDark) SwitchOffThumbDark else SwitchOffThumbLight
    val offBorder = if (isDark) SwitchOffBorderDark else SwitchOffBorderLight

    return SwitchDefaults.colors(
        checkedTrackColor = MaterialTheme.colorScheme.primary,
        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
        checkedBorderColor = MaterialTheme.colorScheme.primary,
        checkedIconColor = MaterialTheme.colorScheme.primary,
        uncheckedTrackColor = offTrack,
        uncheckedThumbColor = offThumb,
        uncheckedBorderColor = offBorder,
        uncheckedIconColor = offTrack,
        disabledCheckedTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
        disabledCheckedThumbColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.90f),
        disabledCheckedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
        disabledUncheckedTrackColor = offTrack.copy(alpha = 0.65f),
        disabledUncheckedThumbColor = offThumb.copy(alpha = 0.55f),
        disabledUncheckedBorderColor = offBorder.copy(alpha = 0.45f)
    )
}



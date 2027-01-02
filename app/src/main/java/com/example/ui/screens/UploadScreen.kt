package com.example.ui.screens

import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Publish
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import coil.compose.AsyncImage
import com.example.data.LinkSafetyHelper
import com.example.model.AgeSafetyPolicy
import com.example.model.ArtCategory
import com.example.model.ArtworkItem
import com.example.model.HashtagHelper
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.formatVideoDuration
import com.example.ui.components.ArtworkAsyncImage
import com.example.ui.components.ArtspacePrimaryButton
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.ContentRatingSelector
import com.example.ui.components.HashtagInputSection
import com.example.ui.components.MadeWithAiSelector
import com.example.ui.components.bringIntoViewOnFocus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_CLOUD_VIDEO_BYTES = 10L * 1024L * 1024L * 1024L // 10 GB

private enum class UploadSourceMode(val label: String) {
    GALLERY("Photo or Video"),
    IMAGE_URL("Image URL"),
    VIDEO_URL("Video URL")
}

private data class SelectedVideoInfo(
    val displayName: String,
    val sizeBytes: Long,
    val durationSec: Long
) {
    val exceedsInlineLimit: Boolean get() = sizeBytes > MAX_CLOUD_VIDEO_BYTES
}

private fun formatFileSizeLabel(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    else -> "${(bytes / 1024L).coerceAtLeast(1L)} KB"
}

private fun isVideoUri(context: android.content.Context, uri: Uri): Boolean {
    val mime = try {
        context.contentResolver.getType(uri)
    } catch (_: Exception) {
        null
    }
    if (mime != null) {
        if (mime.startsWith("video/", ignoreCase = true)) return true
        if (mime.startsWith("image/", ignoreCase = true)) return false
    }
    val lowerPath = uri.toString().lowercase()
    return listOf(".mp4", ".mov", ".webm", ".mkv", ".avi", ".3gp", ".m4v")
        .any { lowerPath.endsWith(it) }
}

@Composable
fun UploadScreen(
    isUploading: Boolean,
    isScanningContent: Boolean = false,
    uploadProgress: com.example.viewmodel.UploadProgressState? = null,
    onCancelUpload: () -> Unit = {},
    uploadErrorMessage: String? = null,
    onClearUploadError: () -> Unit = {},
    myArtworksState: UiState<List<ArtworkItem>>,
    userProfile: UserProfile? = null,
    onBack: (() -> Unit)? = null,
    onRequestGoogleAgeCheck: () -> Unit = {},
    onPublish: (
        selectedUri: Uri?,
        extraImageUris: List<Uri>,
        imageUrl: String,
        videoUrl: String,
        isVideo: Boolean,
        title: String,
        description: String,
        category: ArtCategory,
        madeWithAi: Boolean,
        matureContent: Boolean,
        hashtags: List<String>,
        externalLink: String,
        onReset: () -> Unit
    ) -> Unit,
    onDeleteArtwork: (ArtworkItem) -> Unit,
    onOpenArtwork: (ArtworkItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var sourceModeName by rememberSaveable { mutableStateOf(UploadSourceMode.GALLERY.name) }
    val sourceMode = remember(sourceModeName) {
        UploadSourceMode.entries.find { it.name == sourceModeName } ?: UploadSourceMode.GALLERY
    }

    var selectedPhotoUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var selectedVideoUri by remember { mutableStateOf<Uri?>(null) }
    val isVideoUpload = remember(sourceMode, selectedVideoUri) {
        when (sourceMode) {
            UploadSourceMode.VIDEO_URL -> true
            UploadSourceMode.GALLERY -> selectedVideoUri != null
            UploadSourceMode.IMAGE_URL -> false
        }
    }
    var imageUrl by rememberSaveable { mutableStateOf("") }
    var videoUrl by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var externalLink by rememberSaveable { mutableStateOf("") }
    var category by remember { mutableStateOf(ArtCategory.DIGITAL_PAINTINGS) }
    var madeWithAi by rememberSaveable { mutableStateOf(false) }
    var matureContent by rememberSaveable { mutableStateOf(false) }
    var hashtagsRaw by rememberSaveable { mutableStateOf("") }
    val hashtags = remember(hashtagsRaw) { HashtagHelper.parseTags(hashtagsRaw) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<ArtworkItem?>(null) }
    val canUploadMature = remember(userProfile) { AgeSafetyPolicy.canUploadMature(userProfile) }
    val isUnder18 = remember(userProfile) { userProfile != null && AgeSafetyPolicy.isUnder18(userProfile.birthYear) }

    val unifiedMediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val pickedVideos = uris.filter { isVideoUri(context, it) }
            val pickedPhotos = uris.filterNot { isVideoUri(context, it) }
            if (pickedVideos.isNotEmpty() && pickedPhotos.isEmpty()) {
                selectedVideoUri = pickedVideos.first()
                selectedPhotoUris = emptyList()
                sourceModeName = UploadSourceMode.GALLERY.name
                validationError = null
            } else if (pickedVideos.isNotEmpty() && pickedPhotos.isNotEmpty()) {
                selectedVideoUri = pickedVideos.first()
                selectedPhotoUris = emptyList()
                sourceModeName = UploadSourceMode.GALLERY.name
                validationError = "Video selected — photos and videos can't be mixed in one post."
            } else {
                selectedVideoUri = null
                selectedPhotoUris = pickedPhotos.distinct().take(6)
                sourceModeName = UploadSourceMode.GALLERY.name
                validationError = null
            }
            onClearUploadError()
        }
    }

    val addMorePhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val merged = (selectedPhotoUris + uris).distinct().take(6)
            selectedPhotoUris = merged
            selectedVideoUri = null
            sourceModeName = UploadSourceMode.GALLERY.name
            validationError = null
            onClearUploadError()
        }
    }

    val selectedVideoInfo by produceState<SelectedVideoInfo?>(initialValue = null, selectedVideoUri) {
        val uri = selectedVideoUri
        if (uri == null) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            var displayName = "Selected video"
            var sizeBytes = 0L
            try {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                            displayName = cursor.getString(nameIdx)
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                }
            } catch (_: Exception) {
            }

            if (sizeBytes <= 0L) {
                try {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        if (afd.length > 0L) sizeBytes = afd.length
                    }
                } catch (_: Exception) {
                }
            }

            val retriever = MediaMetadataRetriever()
            val durationSec = try {
                retriever.setDataSource(context, uri)
                val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                (ms / 1000L).coerceIn(0L, 7200L)
            } catch (_: Exception) {
                0L
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }

            SelectedVideoInfo(
                displayName = displayName,
                sizeBytes = sizeBytes,
                durationSec = durationSec
            )
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if (onBack != null) 8.dp else 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("upload_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Share Artwork",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Publish images or videos freely to the Artspace community",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Source mode toggle row (Photo or Video / Image URL / Video URL)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            UploadSourceMode.entries.forEach { mode ->
                val icon = when (mode) {
                    UploadSourceMode.GALLERY -> Icons.Outlined.AddPhotoAlternate
                    UploadSourceMode.IMAGE_URL -> Icons.Outlined.Link
                    UploadSourceMode.VIDEO_URL -> Icons.Outlined.Videocam
                }
                val tag = when (mode) {
                    UploadSourceMode.GALLERY -> "upload_mode_gallery"
                    UploadSourceMode.IMAGE_URL -> "upload_mode_url"
                    UploadSourceMode.VIDEO_URL -> "upload_mode_video_url"
                }
                FilterChip(
                    selected = sourceMode == mode,
                    onClick = {
                        sourceModeName = mode.name
                        validationError = null
                        onClearUploadError()
                    },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                    leadingIcon = { Icon(icon, null, Modifier.size(18.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag(tag)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Media selection / preview area
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            when (sourceMode) {
                UploadSourceMode.GALLERY -> {
                    val hasVideoSelected = selectedVideoUri != null
                    val hasPhotoSelected = selectedPhotoUris.isNotEmpty()
                    val videoTooLarge = hasVideoSelected && selectedVideoInfo?.exceedsInlineLimit == true

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (videoTooLarge) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .testTag("pick_image_card")
                            .clickable(enabled = !isUploading) {
                                unifiedMediaPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            }
                    ) {
                        when {
                            hasVideoSelected -> {
                                val info = selectedVideoInfo
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PlayArrow,
                                                contentDescription = "Selected video",
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = info?.displayName ?: "Video selected",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (info != null) {
                                            val sizeLabel = formatFileSizeLabel(info.sizeBytes)
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = "${formatVideoDuration(info.durationSec)} • $sizeLabel",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (info.exceedsInlineLimit) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                            if (info.exceedsInlineLimit) {
                                                Spacer(Modifier.height(6.dp))
                                                Text(
                                                    text = "Video exceeds the 10 GB upload limit. Choose a smaller video or use Video URL.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.error,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = "Tap to choose another photo or video",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.90f),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(12.dp)
                                    ) {
                                        Text(
                                            text = "Video",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            selectedVideoUri = null
                                            validationError = null
                                            onClearUploadError()
                                        },
                                        enabled = !isUploading,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .testTag("clear_selected_video")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.65f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = "Remove selected video",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            hasPhotoSelected -> {
                                val coverUri = selectedPhotoUris.first()
                                Box(modifier = Modifier.fillMaxSize()) {
                                    AsyncImage(
                                        model = coverUri,
                                        contentDescription = "Cover artwork preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color.Black.copy(alpha = 0.60f),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(12.dp)
                                    ) {
                                        Text(
                                            text = if (selectedPhotoUris.size > 1) {
                                                "Photo · ${selectedPhotoUris.size}/6"
                                            } else {
                                                "Photo · 1/6"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                    if (selectedPhotoUris.size < 6) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.90f),
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(12.dp)
                                        ) {
                                            Text(
                                                text = "Tap to change",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            else -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AddPhotoAlternate,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Icon(
                                            imageVector = Icons.Outlined.VideoLibrary,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(36.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = "Tap to choose photo or video",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Select up to 6 photos or a video clip — automatically detected",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    if (hasPhotoSelected) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            selectedPhotoUris.forEachIndexed { idx, uri ->
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                ) {
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = "Selected photo ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.68f),
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(4.dp)
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            selectedPhotoUris = selectedPhotoUris.filterIndexed { i, _ -> i != idx }
                                        },
                                        enabled = !isUploading,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .testTag("remove_selected_photo_$idx")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.72f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = "Remove photo ${idx + 1}",
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (selectedPhotoUris.size < 6) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clickable(enabled = !isUploading) {
                                            addMorePhotoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                        .testTag("add_more_photo_tile")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Add,
                                            contentDescription = "Add more photos",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                UploadSourceMode.IMAGE_URL -> {
                    OutlinedTextField(
                        value = imageUrl,
                        onValueChange = {
                            imageUrl = it
                            validationError = null
                            onClearUploadError()
                        },
                        label = { Text("Direct HTTPS Image URL") },
                        placeholder = { Text("https://example.com/artwork.jpg") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewOnFocus()
                            .testTag("upload_url_input")
                    )
                    if (imageUrl.startsWith("https://") || imageUrl.startsWith("http://")) {
                        Spacer(Modifier.height(10.dp))
                        AsyncImage(
                            model = imageUrl.trim(),
                            contentDescription = "URL artwork preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                    }
                }

                UploadSourceMode.VIDEO_URL -> {
                    OutlinedTextField(
                        value = videoUrl,
                        onValueChange = {
                            videoUrl = it
                            validationError = null
                            onClearUploadError()
                        },
                        label = { Text("Direct HTTPS Video URL") },
                        placeholder = { Text("https://example.com/reel.mp4") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        supportingText = { Text("Supports direct .mp4, .mov, or .webm links of any length") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewOnFocus()
                            .testTag("upload_video_url_input")
                    )
                    if (videoUrl.trim().startsWith("https://") || videoUrl.trim().startsWith("http://")) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Video URL ready to publish",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = videoUrl.trim(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = title,
                onValueChange = {
                    if (it.length <= 80) title = it
                    validationError = null
                    onClearUploadError()
                },
                label = { Text(if (isVideoUpload) "Video Title" else "Artwork Title") },
                placeholder = { Text("e.g., Warm Courtyard Shadows") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                supportingText = { Text("${title.length}/80") },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnFocus()
                    .testTag("upload_title_input")
            )

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = description,
                onValueChange = {
                    if (it.length <= 600) description = it
                    onClearUploadError()
                },
                label = { Text("Description & Medium") },
                placeholder = { Text("Share the story, tools, or inspiration behind this piece…") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                supportingText = { Text("${description.length}/600") },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnFocus()
                    .testTag("upload_description_input")
            )

            Spacer(Modifier.height(8.dp))

            val isExternalLinkValid = remember(externalLink) { LinkSafetyHelper.isValidOptionalUrl(externalLink) }
            OutlinedTextField(
                value = externalLink,
                onValueChange = {
                    if (it.length <= LinkSafetyHelper.MAX_URL_LENGTH) {
                        externalLink = it
                        validationError = null
                        onClearUploadError()
                    }
                },
                label = { Text("Website Link (optional)") },
                placeholder = { Text("https://portfolio.example.com") },
                leadingIcon = { Icon(Icons.Outlined.Language, contentDescription = null) },
                singleLine = true,
                isError = !isExternalLinkValid,
                supportingText = {
                    if (!isExternalLinkValid) {
                        Text("Enter a valid http:// or https:// URL")
                    } else {
                        Text("Attach a website, portfolio, or store link")
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnFocus()
                    .testTag("upload_external_link_input")
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Category",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        CategoryChipRow(
            selectedCategory = category,
            onSelectCategory = { if (it != null) category = it },
            includeAll = false,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MadeWithAiSelector(
                madeWithAi = madeWithAi,
                onSelect = { madeWithAi = it }
            )

            ContentRatingSelector(
                matureContent = matureContent && canUploadMature,
                canUploadMature = canUploadMature,
                isUnder18 = isUnder18,
                onSelect = { selected ->
                    matureContent = selected
                    validationError = null
                    onClearUploadError()
                },
                onRequestAgeCheck = {
                    if (isUnder18) {
                        validationError = "18+ uploads are restricted for users under 18."
                    } else {
                        onRequestGoogleAgeCheck()
                    }
                }
            )

            HashtagInputSection(
                hashtags = hashtags,
                onHashtagsChange = { updated ->
                    hashtagsRaw = updated.joinToString(",")
                    onClearUploadError()
                }
            )

            val triggerPublish: () -> Unit = {
                val cleanTitle = title.trim()
                val cleanImageUrl = imageUrl.trim()
                val cleanVideoUrl = videoUrl.trim()
                val normalizedExternalLink = LinkSafetyHelper.normalizeExternalUrlOrNull(externalLink)
                val error = when {
                    sourceMode == UploadSourceMode.GALLERY && selectedPhotoUris.isEmpty() && selectedVideoUri == null ->
                        "Please select a photo or video from your gallery."
                    sourceMode == UploadSourceMode.IMAGE_URL &&
                        !(cleanImageUrl.startsWith("https://") || cleanImageUrl.startsWith("http://")) ->
                        "Please enter a valid https:// image URL."
                    sourceMode == UploadSourceMode.GALLERY && selectedVideoUri != null &&
                        selectedVideoInfo?.exceedsInlineLimit == true ->
                        "Video exceeds the 10 GB upload limit. Choose a smaller video or use Video URL."
                    sourceMode == UploadSourceMode.VIDEO_URL &&
                        !(cleanVideoUrl.startsWith("https://") || cleanVideoUrl.startsWith("http://")) ->
                        "Please enter a valid https:// video URL."
                    cleanTitle.length < 2 ->
                        "Please enter a title (at least 2 characters)."
                    normalizedExternalLink == null ->
                        "Please enter a valid http:// or https:// website link."
                    matureContent && !canUploadMature ->
                        if (isUnder18) "18+ uploads are restricted for users under 18."
                        else "Please verify you are 18+ before uploading mature content."
                    !canUploadMature && AgeSafetyPolicy.hasMatureKeywords(cleanTitle, description, hashtags) ->
                        "18+ mature content and tags are restricted unless your account is verified 18+."
                    else -> null
                }
                if (error != null) {
                    com.example.audio.AppSoundManager.playDenied()
                    validationError = error
                } else {
                    validationError = null
                    onPublish(
                        when (sourceMode) {
                            UploadSourceMode.GALLERY -> selectedVideoUri ?: selectedPhotoUris.firstOrNull()
                            else -> null
                        },
                        if (sourceMode == UploadSourceMode.GALLERY && selectedVideoUri == null) {
                            selectedPhotoUris.drop(1)
                        } else emptyList(),
                        if (sourceMode == UploadSourceMode.IMAGE_URL) cleanImageUrl else "",
                        if (sourceMode == UploadSourceMode.VIDEO_URL) cleanVideoUrl else "",
                        isVideoUpload,
                        cleanTitle,
                        description.trim(),
                        category,
                        madeWithAi,
                        matureContent && canUploadMature,
                        hashtags,
                        normalizedExternalLink.orEmpty()
                    ) {
                        selectedPhotoUris = emptyList()
                        selectedVideoUri = null
                        imageUrl = ""
                        videoUrl = ""
                        title = ""
                        description = ""
                        externalLink = ""
                        madeWithAi = false
                        matureContent = false
                        hashtagsRaw = ""
                    }
                }
            }

            if (isUploading && uploadProgress != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_progress_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = uploadProgress.phaseLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val frac = uploadProgress.fraction
                                if (frac != null && uploadProgress.totalBytes > 0L) {
                                    val pct = (frac * 100f).toInt().coerceIn(0, 100)
                                    Text(
                                        text = "$pct% • ${formatFileSizeLabel(uploadProgress.bytesTransferred)} / ${formatFileSizeLabel(uploadProgress.totalBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(
                                onClick = onCancelUpload,
                                modifier = Modifier.testTag("cancel_upload_button")
                            ) {
                                Text("Cancel", color = MaterialTheme.colorScheme.error)
                            }
                        }
                        val progressFraction = uploadProgress.fraction
                        if (progressFraction != null) {
                            LinearProgressIndicator(
                                progress = { progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                        }
                    }
                }
            }

            val displayedError = validationError ?: uploadErrorMessage
            if (displayedError != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = displayedError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isUploading && uploadErrorMessage != null && validationError == null) {
                            TextButton(
                                onClick = {
                                    onClearUploadError()
                                    triggerPublish()
                                },
                                modifier = Modifier.testTag("retry_upload_button")
                            ) {
                                Text(
                                    text = "Retry",
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            ArtspacePrimaryButton(
                text = if (isVideoUpload) "Publish Video" else "Publish Artwork",
                leadingIcon = Icons.Outlined.Publish,
                isLoading = isUploading,
                loadingText = when {
                    isScanningContent -> "Scanning for 18+ content…"
                    uploadProgress != null -> uploadProgress.phaseLabel
                    else -> "Publishing…"
                },
                enabled = !isUploading,
                shape = RoundedCornerShape(18.dp),
                minHeight = 56.dp,
                onClick = triggerPublish,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("publish_artwork_button")
            )

            // Manage user's own uploads right from Upload screen
            val myItems = (myArtworksState as? UiState.Success)?.data.orEmpty()
            if (myItems.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Your Uploads (${myItems.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                myItems.forEach { artwork ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenArtwork(artwork) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                ArtworkAsyncImage(
                                    artwork = artwork,
                                    contentDescription = artwork.title,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (artwork.isVideo) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = "Video",
                                            tint = MaterialTheme.colorScheme.surfaceContainerLowest,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = artwork.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (artwork.isVideo) {
                                        "${artwork.category} • ${formatVideoDuration(artwork.durationSec)}"
                                    } else {
                                        artwork.category
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { pendingDelete = artwork },
                                modifier = Modifier.testTag("manage_delete_${artwork.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete ${artwork.title}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Delete Artwork?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "\"${target.title}\" will be permanently removed from Artspace.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteArtwork(target)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

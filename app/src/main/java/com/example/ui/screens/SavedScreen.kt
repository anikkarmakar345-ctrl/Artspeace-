package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ArtworkItem
import com.example.model.SavedCollection
import com.example.model.UiState
import com.example.ui.components.ArtworkAsyncImage
import com.example.ui.components.ArtworkMasonryCard
import com.example.ui.components.EmptyGalleryState
import com.example.ui.components.LoadingGalleryState
import com.example.ui.components.bringIntoViewOnFocus

private enum class SavedTab { ALL, COLLAGES }

@Composable
fun SavedScreen(
    savedState: UiState<List<ArtworkItem>>,
    collections: List<SavedCollection> = emptyList(),
    onArtworkClick: (ArtworkItem) -> Unit,
    onRemoveSaved: (ArtworkItem) -> Unit,
    onExploreClick: () -> Unit,
    onCreateCollection: (name: String, initialArtworkIds: List<String>) -> Unit = { _, _ -> },
    onRenameCollection: (collectionId: String, newName: String) -> Unit = { _, _ -> },
    onDeleteCollection: (collectionId: String, name: String) -> Unit = { _, _ -> },
    onSetArtworkInCollection: (collectionId: String, artworkId: String, include: Boolean) -> Unit = { _, _, _ -> },
    onShareArtwork: (ArtworkItem) -> Unit = {},
    onDownloadArtwork: (ArtworkItem) -> Unit = {},
    onReportArtwork: (ArtworkItem) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activeTab by rememberSaveable { mutableStateOf(SavedTab.ALL) }
    var openCollectionId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingArtworkForNewCollage by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<SavedCollection?>(null) }
    var deleteTarget by remember { mutableStateOf<SavedCollection?>(null) }
    var assignTarget by remember { mutableStateOf<ArtworkItem?>(null) }
    var showAddPostsPicker by remember { mutableStateOf(false) }

    val savedList = (savedState as? UiState.Success)?.data.orEmpty()
    val savedById = remember(savedList) { savedList.associateBy { it.id } }
    val activeCollection = remember(collections, openCollectionId) {
        openCollectionId?.let { id -> collections.firstOrNull { it.id == id } }
    }

    if (activeCollection != null) {
        BackHandler { openCollectionId = null }
        CollageDetailView(
            collection = activeCollection,
            savedById = savedById,
            onBack = { openCollectionId = null },
            onRename = { renameTarget = activeCollection },
            onDelete = { deleteTarget = activeCollection },
            onAddPosts = { showAddPostsPicker = true },
            onArtworkClick = onArtworkClick,
            onRemoveFromCollage = { artwork ->
                onSetArtworkInCollection(activeCollection.id, artwork.id, false)
            },
            modifier = modifier
        )
    } else {
        Column(modifier = modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Saved",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val countText = when {
                        activeTab == SavedTab.COLLAGES ->
                            if (collections.size == 1) "1 named collage" else "${collections.size} named collages"
                        savedState is UiState.Success ->
                            if (savedState.data.size == 1) "1 bookmarked artwork" else "${savedState.data.size} bookmarked artworks"
                        else -> "Your personal collection"
                    }
                    Text(
                        text = countText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedButton(
                    onClick = {
                        pendingArtworkForNewCollage = null
                        showCreateDialog = true
                    },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("saved_new_collage_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "New Collage",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }

            // Segmented Tabs: All Saved | Collages
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SavedTabPill(
                    label = "All Saved",
                    selected = activeTab == SavedTab.ALL,
                    onClick = { activeTab = SavedTab.ALL },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("saved_tab_all")
                )
                SavedTabPill(
                    label = if (collections.isEmpty()) "Collages" else "Collages (${collections.size})",
                    selected = activeTab == SavedTab.COLLAGES,
                    onClick = { activeTab = SavedTab.COLLAGES },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("saved_tab_collages")
                )
            }

            when (activeTab) {
                SavedTab.ALL -> {
                    when (savedState) {
                        is UiState.Loading -> LoadingGalleryState("Loading saved artwork…")
                        is UiState.Error -> EmptyGalleryState(
                            title = "Unable to load collection",
                            subtitle = savedState.message
                        )
                        is UiState.Success -> {
                            if (savedState.data.isEmpty()) {
                                EmptyGalleryState(
                                    title = "Your gallery is waiting",
                                    subtitle = "Bookmark pieces you love across Home and Explore to organize them into collages.",
                                    action = {
                                        Button(
                                            onClick = onExploreClick,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier.testTag("saved_explore_button")
                                        ) {
                                            Text("Explore Artwork")
                                        }
                                    }
                                )
                            } else {
                                LazyVerticalStaggeredGrid(
                                    columns = StaggeredGridCells.Adaptive(minSize = 160.dp),
                                    contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 24.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalItemSpacing = 2.dp,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("saved_masonry_grid")
                                ) {
                                    items(savedState.data, key = { it.id }) { artwork ->
                                        val memberCount = collections.count { artwork.id in it.artworkIds }
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            ArtworkMasonryCard(
                                                artwork = artwork,
                                                isSaved = true,
                                                onClick = { onArtworkClick(artwork) },
                                                onToggleSave = { onRemoveSaved(artwork) },
                                                onShare = { onShareArtwork(artwork) },
                                                onDownload = { onDownloadArtwork(artwork) },
                                                onReport = { onReportArtwork(artwork) }
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = if (memberCount > 0) {
                                                    MaterialTheme.colorScheme.secondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerLow
                                                },
                                                border = BorderStroke(
                                                    0.75.dp,
                                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                                ),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(50))
                                                    .clickable { assignTarget = artwork }
                                                    .testTag("add_to_collage_${artwork.id}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.AutoAwesomeMosaic,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = if (memberCount > 0) {
                                                            "In $memberCount collage${if (memberCount == 1) "" else "s"}"
                                                        } else {
                                                            "+ Collage"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = FontWeight.Medium
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                SavedTab.COLLAGES -> {
                    if (collections.isEmpty()) {
                        EmptyGalleryState(
                            title = "Create named collages",
                            subtitle = "Group your saved posts into custom moodboards like \"Portraits\", \"Color Ideas\", or \"Sketch Refs\".",
                            action = {
                                Button(
                                    onClick = {
                                        pendingArtworkForNewCollage = null
                                        showCreateDialog = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("saved_create_first_collage_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Create Collage")
                                }
                            }
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 158.dp),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("saved_collages_grid")
                        ) {
                            items(collections, key = { it.id }) { collection ->
                                val previewArtworks = remember(collection.artworkIds, savedById) {
                                    collection.artworkIds.mapNotNull { savedById[it] }.take(4)
                                }
                                SavedCollageCard(
                                    collection = collection,
                                    previewArtworks = previewArtworks,
                                    onClick = { openCollectionId = collection.id }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CollageNameDialog(
            title = "New Collage",
            initialName = "",
            confirmLabel = "Create",
            onDismiss = {
                showCreateDialog = false
                pendingArtworkForNewCollage = null
            },
            onConfirm = { name ->
                val initialIds = listOfNotNull(pendingArtworkForNewCollage)
                onCreateCollection(name, initialIds)
                showCreateDialog = false
                pendingArtworkForNewCollage = null
                if (initialIds.isEmpty()) {
                    activeTab = SavedTab.COLLAGES
                }
            }
        )
    }

    renameTarget?.let { target ->
        CollageNameDialog(
            title = "Rename Collage",
            initialName = target.name,
            confirmLabel = "Save",
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                onRenameCollection(target.id, newName)
                renameTarget = null
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = { Text("Delete \"${target.name}\"?") },
            text = {
                Text(
                    text = "This removes the collage group only. Your saved posts will stay in All Saved.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCollection(target.id, target.name)
                        if (openCollectionId == target.id) openCollectionId = null
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_collage_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    assignTarget?.let { artwork ->
        AddToCollageDialog(
            artwork = artwork,
            collections = collections,
            onToggleCollection = { collection, include ->
                onSetArtworkInCollection(collection.id, artwork.id, include)
            },
            onCreateNewWithArtwork = {
                assignTarget = null
                pendingArtworkForNewCollage = artwork.id
                showCreateDialog = true
            },
            onDismiss = { assignTarget = null }
        )
    }

    if (showAddPostsPicker && activeCollection != null) {
        AddPostsToCollageDialog(
            collection = activeCollection,
            savedArtworks = savedList,
            onToggleArtwork = { artworkId, include ->
                onSetArtworkInCollection(activeCollection.id, artworkId, include)
            },
            onDismiss = { showAddPostsPicker = false }
        )
    }
}

@Composable
private fun SavedTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SavedCollageCard(
    collection: SavedCollection,
    previewArtworks: List<ArtworkItem>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("collage_card_${collection.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            if (previewArtworks.isEmpty()) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Outlined.CollectionsBookmark,
                        contentDescription = collection.name,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(34.dp)
                    )
                }
            } else {
                // 2x2 collage mosaic preview
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        CollagePreviewCell(previewArtworks.getOrNull(0), Modifier.weight(1f))
                        CollagePreviewCell(previewArtworks.getOrNull(1), Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        CollagePreviewCell(previewArtworks.getOrNull(2), Modifier.weight(1f))
                        CollagePreviewCell(previewArtworks.getOrNull(3), Modifier.weight(1f))
                    }
                }
            }
        }

        Column(modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = collection.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (collection.artworkIds.size == 1) "1 post" else "${collection.artworkIds.size} posts",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CollagePreviewCell(artwork: ArtworkItem?, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (artwork != null) {
            ArtworkAsyncImage(
                artwork = artwork,
                contentDescription = artwork.title,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun CollageDetailView(
    collection: SavedCollection,
    savedById: Map<String, ArtworkItem>,
    onBack: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onAddPosts: () -> Unit,
    onArtworkClick: (ArtworkItem) -> Unit,
    onRemoveFromCollage: (ArtworkItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = remember(collection.artworkIds, savedById) {
        collection.artworkIds.mapNotNull { savedById[it] }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("collage_detail_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back to collages"
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = collection.name,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (items.size == 1) "1 saved post" else "${items.size} saved posts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onRename,
                modifier = Modifier.testTag("collage_detail_rename")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Rename collage"
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("collage_detail_delete")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete collage",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.End
        ) {
            OutlinedButton(
                onClick = onAddPosts,
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("collage_add_posts_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add / Manage Posts")
            }
        }

        if (items.isEmpty()) {
            EmptyGalleryState(
                title = "This collage is empty",
                subtitle = "Add any of your saved posts to start building \"${collection.name}\".",
                action = {
                    Button(
                        onClick = onAddPosts,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("collage_empty_add_posts_button")
                    ) {
                        Text("Add Saved Posts")
                    }
                }
            )
        } else {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Adaptive(minSize = 160.dp),
                contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalItemSpacing = 1.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("collage_detail_grid")
            ) {
                items(items, key = { it.id }) { artwork ->
                    ArtworkMasonryCard(
                        artwork = artwork,
                        isSaved = true,
                        onClick = { onArtworkClick(artwork) },
                        onDelete = { onRemoveFromCollage(artwork) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CollageNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    val clean = name.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .systemBarsPadding()
            .imePadding(),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Give your saved-post collage a memorable name.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text("Collage name") },
                    placeholder = { Text("e.g. Color Palettes, Sketch Refs") },
                    singleLine = true,
                    supportingText = { Text("${name.length}/40") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("collage_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(clean) },
                enabled = clean.isNotBlank(),
                modifier = Modifier.testTag("collage_name_confirm_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun AddToCollageDialog(
    artwork: ArtworkItem,
    collections: List<SavedCollection>,
    onToggleCollection: (SavedCollection, Boolean) -> Unit,
    onCreateNewWithArtwork: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .systemBarsPadding()
            .imePadding(),
        title = {
            Text(
                text = "Save to Collage",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Choose collages for \"${artwork.title}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                OutlinedButton(
                    onClick = onCreateNewWithArtwork,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_create_collage_with_artwork")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Named Collage")
                }
                if (collections.isEmpty()) {
                    Text(
                        text = "You don't have any collages yet. Tap above to create one!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                } else {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    collections.forEach { collection ->
                        val isMember = artwork.id in collection.artworkIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onToggleCollection(collection, !isMember) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Checkbox(
                                checked = isMember,
                                onCheckedChange = { checked -> onToggleCollection(collection, checked) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = collection.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (collection.artworkIds.size == 1) "1 post" else "${collection.artworkIds.size} posts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@Composable
private fun AddPostsToCollageDialog(
    collection: SavedCollection,
    savedArtworks: List<ArtworkItem>,
    onToggleArtwork: (artworkId: String, include: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .systemBarsPadding()
            .imePadding(),
        title = {
            Text(
                text = "Manage \"${collection.name}\"",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            if (savedArtworks.isEmpty()) {
                Text(
                    text = "Bookmark artworks first to add them to this collage.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    savedArtworks.forEach { artwork ->
                        val isMember = artwork.id in collection.artworkIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onToggleArtwork(artwork.id, !isMember) }
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            ) {
                                ArtworkAsyncImage(
                                    artwork = artwork,
                                    contentDescription = artwork.title,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (isMember) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(2.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = artwork.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = artwork.creatorUsername,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Checkbox(
                                checked = isMember,
                                onCheckedChange = { checked -> onToggleArtwork(artwork.id, checked) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

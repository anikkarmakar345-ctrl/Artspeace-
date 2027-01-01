package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.audio.AppSoundManager
import com.example.model.ArtCategory
import com.example.ui.theme.LocalSymbolRed

const val MAX_INTEREST_CATEGORY_SELECTIONS = 3

data class CategoryInterestOption(
    val category: ArtCategory,
    val title: String,
    val subtitle: String,
    @DrawableRes val drawableRes: Int
)

/**
 * Onboarding dialog appearing right after the Welcome Assistant, allowing new users
 * to pick up to 3 favorite art categories to personalize their Home and Explore feeds.
 */
@Composable
fun InterestSelectionDialog(
    initialSelected: Set<String> = emptySet(),
    onDismiss: (Set<String>) -> Unit
) {
    BackHandler(onBack = { onDismiss(initialSelected.take(MAX_INTEREST_CATEGORY_SELECTIONS).toSet()) })

    val options = remember {
        listOf(
            CategoryInterestOption(
                category = ArtCategory.ANIME_ART,
                title = "Anime Art",
                subtitle = "One Piece, Naruto & lantern scenes",
                drawableRes = R.drawable.art_anime_lantern_alley
            ),
            CategoryInterestOption(
                category = ArtCategory.SKETCHES,
                title = "Sketches",
                subtitle = "Charcoal, ink & graphite studies",
                drawableRes = R.drawable.img_art_botanical_sketch
            ),
            CategoryInterestOption(
                category = ArtCategory.DIGITAL_PAINTINGS,
                title = "Digital Paintings",
                subtitle = "Terracotta, light & atmosphere",
                drawableRes = R.drawable.img_art_terracotta_arch
            ),
            CategoryInterestOption(
                category = ArtCategory.WALLPAPERS,
                title = "Wallpapers",
                subtitle = "Minimalist mobile & desktop art",
                drawableRes = R.drawable.art_minimal_dunes_wallpaper
            ),
            CategoryInterestOption(
                category = ArtCategory.ILLUSTRATIONS,
                title = "Illustrations",
                subtitle = "Gouache, café & watercolor",
                drawableRes = R.drawable.art_coffee_cafe_illustration
            ),
            CategoryInterestOption(
                category = ArtCategory.PHOTOGRAPHY,
                title = "Photography",
                subtitle = "Stoneware, stills & editorial",
                drawableRes = R.drawable.img_art_ceramic_still_life
            ),
            CategoryInterestOption(
                category = ArtCategory.NATURE_ART,
                title = "Nature Art",
                subtitle = "Birch streams & amber dawn",
                drawableRes = R.drawable.img_art_misty_hills
            ),
            CategoryInterestOption(
                category = ArtCategory.MOTION_3D,
                title = "3D & Motion",
                subtitle = "Plaster forms & brass sculptures",
                drawableRes = R.drawable.art_sculptural_3d_forms
            ),
            CategoryInterestOption(
                category = ArtCategory.GAMING_VIDEO,
                title = "Gaming Video",
                subtitle = "Cozy setups & indie worlds",
                drawableRes = R.drawable.art_cozy_gaming_desk
            ),
            CategoryInterestOption(
                category = ArtCategory.ANIME_VIDEO,
                title = "Anime Video",
                subtitle = "Painterly reels & train skies",
                drawableRes = R.drawable.art_cinematic_train_window
            ),
            CategoryInterestOption(
                category = ArtCategory.NATURE_VIDEOS,
                title = "Nature Videos",
                subtitle = "Golden streams & quiet woods",
                drawableRes = R.drawable.art_golden_forest_stream
            ),
            CategoryInterestOption(
                category = ArtCategory.ART_TIMELAPSE,
                title = "Art Time-Lapse",
                subtitle = "Studio process & brushwork",
                drawableRes = R.drawable.art_artist_hands_sketch
            ),
            CategoryInterestOption(
                category = ArtCategory.EDITED_VIDEO,
                title = "Edited Video",
                subtitle = "Visual cuts & color grades",
                drawableRes = R.drawable.art_vintage_camera_reel
            ),
            CategoryInterestOption(
                category = ArtCategory.SHORT_FILMS,
                title = "Short Films",
                subtitle = "Narrative frames & cinema",
                drawableRes = R.drawable.art_cinematic_train_window
            ),
            CategoryInterestOption(
                category = ArtCategory.CINEMATIC_REELS,
                title = "Cinematic Reels",
                subtitle = "Storyboards & film atmosphere",
                drawableRes = R.drawable.art_vintage_camera_reel
            ),
            CategoryInterestOption(
                category = ArtCategory.OTHER,
                title = "Other",
                subtitle = "Mixed media & experimental",
                drawableRes = R.drawable.img_art_terracotta_arch
            )
        )
    }

    var selectedLabels by remember {
        mutableStateOf(
            options.map { it.category.label }
                .filter { it in initialSelected }
                .take(MAX_INTEREST_CATEGORY_SELECTIONS)
                .toSet()
        )
    }
    var limitReachedNotice by remember { mutableStateOf(false) }

    val accentRed = LocalSymbolRed.current

    Dialog(
        onDismissRequest = { onDismiss(selectedLabels) },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .heightIn(max = 700.dp)
                .testTag("interest_selection_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = accentRed,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Choose Up to $MAX_INTEREST_CATEGORY_SELECTIONS Categories",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = accentRed
                            )
                        }
                        Text(
                            text = "Your Art Interests",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = {
                            AppSoundManager.playCancel()
                            onDismiss(emptySet())
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("interest_selection_skip")
                    ) {
                        Text(
                            text = "Show All",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Pick up to 3 categories to personalize Home and Explore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selectedLabels.size == MAX_INTEREST_CATEGORY_SELECTIONS) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ) {
                        Text(
                            text = "${selectedLabels.size} / $MAX_INTEREST_CATEGORY_SELECTIONS",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (selectedLabels.size == MAX_INTEREST_CATEGORY_SELECTIONS) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("interest_selection_counter")
                        )
                    }
                }

                AnimatedVisibility(visible = limitReachedNotice) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("interest_limit_notice")
                    ) {
                        Text(
                            text = "You can choose only 3 categories. Deselect one to pick another.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Grid of all 16 app categories
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("interest_selection_grid")
                ) {
                    items(options, key = { it.category.name }) { option ->
                        val isSelected = option.category.label in selectedLabels
                        val isDimmed = !isSelected && selectedLabels.size >= MAX_INTEREST_CATEGORY_SELECTIONS
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 0.75.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(116.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    if (isSelected) {
                                        AppSoundManager.playClick()
                                        limitReachedNotice = false
                                        selectedLabels = selectedLabels - option.category.label
                                    } else if (selectedLabels.size < MAX_INTEREST_CATEGORY_SELECTIONS) {
                                        AppSoundManager.playClick()
                                        limitReachedNotice = false
                                        selectedLabels = selectedLabels + option.category.label
                                    } else {
                                        AppSoundManager.playCancel()
                                        limitReachedNotice = true
                                    }
                                }
                                .testTag("interest_card_${option.category.name.lowercase()}")
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Image(
                                    painter = painterResource(option.drawableRes),
                                    contentDescription = option.title,
                                    contentScale = ContentScale.Crop,
                                    alpha = if (isDimmed) 0.52f else 1f,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Black.copy(alpha = 0.12f),
                                                    Color.Black.copy(alpha = if (isDimmed) 0.88f else 0.80f)
                                                )
                                            )
                                        )
                                )

                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.primary
                                                    else Color.Black.copy(alpha = 0.45f)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }

                                    Column {
                                        Text(
                                            text = option.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = option.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.82f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Footer action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            AppSoundManager.playCancel()
                            limitReachedNotice = false
                            selectedLabels = emptySet()
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .weight(0.38f)
                            .testTag("interest_selection_clear")
                    ) {
                        Text("Clear", style = MaterialTheme.typography.labelLarge)
                    }

                    Button(
                        onClick = {
                            AppSoundManager.playAccept()
                            onDismiss(selectedLabels)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .weight(0.62f)
                            .testTag("interest_selection_confirm")
                    ) {
                        Text(
                            text = if (selectedLabels.isEmpty()) "Explore All" else "Continue (${selectedLabels.size}/3)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

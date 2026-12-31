package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.audio.AppSoundManager
import com.example.model.HashtagHelper

/**
 * Clean two-option toggle letting creators disclose whether artwork is Human-Made or AI-Generated.
 */
@Composable
fun MadeWithAiSelector(
    madeWithAi: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Made by AI?",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AiOptionCard(
                label = "Human-Made",
                icon = Icons.Outlined.Brush,
                selected = !madeWithAi,
                testTag = "upload_human_made_option",
                onClick = {
                    AppSoundManager.playClick()
                    onSelect(false)
                },
                modifier = Modifier.weight(1f)
            )
            AiOptionCard(
                label = "AI-Generated",
                icon = Icons.Outlined.AutoAwesome,
                selected = madeWithAi,
                testTag = "upload_ai_generated_option",
                onClick = {
                    AppSoundManager.playClick()
                    onSelect(true)
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AiOptionCard(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "ai_option_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurface,
        label = "ai_option_fg"
    )
    Surface(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(14.dp))
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = if (selected) null else BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = fg,
                maxLines = 1
            )
        }
    }
}

/**
 * Interactive hashtag input section supporting comma/space/enter entry and removable chips.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HashtagInputSection(
    hashtags: List<String>,
    onHashtagsChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    showHelperNote: Boolean = true
) {
    var input by remember { mutableStateOf("") }

    fun commitInput() {
        val parsed = HashtagHelper.parseTags(input)
        if (parsed.isEmpty()) {
            if (input.isNotBlank()) {
                AppSoundManager.playDenied()
            }
            return
        }
        val merged = (hashtags + parsed).distinct().take(HashtagHelper.MAX_HASHTAGS)
        if (merged.size == hashtags.size && parsed.isNotEmpty()) {
            AppSoundManager.playDenied()
        } else {
            AppSoundManager.playAccept()
        }
        onHashtagsChange(merged)
        input = ""
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Hashtags",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "${hashtags.size}/${HashtagHelper.MAX_HASHTAGS}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { raw ->
                    if (raw.contains(',') || raw.contains(' ')) {
                        val parsed = HashtagHelper.parseTags(raw)
                        if (parsed.isNotEmpty()) {
                            onHashtagsChange((hashtags + parsed).distinct().take(HashtagHelper.MAX_HASHTAGS))
                            AppSoundManager.playClick()
                        }
                        input = ""
                    } else if (raw.length <= HashtagHelper.MAX_TAG_LENGTH + 1) {
                        input = raw
                    }
                },
                placeholder = { Text("Add hashtags (e.g. sunset, cozy)") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Tag,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                },
                singleLine = true,
                enabled = hashtags.size < HashtagHelper.MAX_HASHTAGS,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commitInput() }),
                modifier = Modifier
                    .weight(1f)
                    .bringIntoViewOnFocus()
                    .testTag("upload_hashtag_input")
            )
            FilledTonalIconButton(
                onClick = { commitInput() },
                enabled = input.isNotBlank() && hashtags.size < HashtagHelper.MAX_HASHTAGS,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.testTag("upload_add_hashtag_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add hashtag")
            }
        }

        if (hashtags.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                hashtags.forEach { tag ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .testTag("hashtag_chip_remove_$tag")
                            .clickable {
                                AppSoundManager.playCancel()
                                onHashtagsChange(hashtags.filterNot { it == tag })
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Remove #$tag",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        if (showHelperNote) {
            Text(
                text = "Most-used hashtags automatically appear as new categories (without the # sign).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Full AI-Generated / Human-Made disclosure pill for Artwork Detail screen.
 */
@Composable
fun AiDisclosureBadge(
    madeWithAi: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = if (madeWithAi) {
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = 0.75.dp,
            color = if (madeWithAi) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (madeWithAi) Icons.Outlined.AutoAwesome else Icons.Outlined.Brush,
                contentDescription = null,
                tint = if (madeWithAi) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (madeWithAi) "AI-Generated" else "Human-Made",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (madeWithAi) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

/**
 * Clickable wrapping hashtag chips shown on Artwork Detail screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArtworkHashtagChipsRow(
    hashtags: List<String>,
    onHashtagClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (hashtags.isEmpty()) return
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        hashtags.forEach { tag ->
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .testTag("detail_hashtag_$tag")
                    .clickable { onHashtagClick(tag) }
            ) {
                Text(
                    text = "#$tag",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

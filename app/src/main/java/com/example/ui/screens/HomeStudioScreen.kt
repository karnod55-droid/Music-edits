package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.i18n.StudioStrings
import com.example.model.AudioTrackItem
import com.example.model.StudioDestination
import com.example.model.formatTimeMs
import com.example.ui.components.LiveEqualizerBars
import com.example.ui.components.StudioCard
import com.example.ui.theme.AquamarineDeep
import com.example.ui.theme.AquamarineGlow
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardHigh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StudioGold
import com.example.ui.theme.StudioGoldDeep

@Composable
fun HomeStudioScreen(
    strings: StudioStrings,
    isPlaying: Boolean,
    savedExports: List<AudioTrackItem>,
    onNavigate: (StudioDestination) -> Unit,
    onPlayTrack: (AudioTrackItem) -> Unit,
    onSendToTool: (AudioTrackItem, StudioDestination) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Obsidian Studio Hero Banner with generated studio artwork & live equalizer
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, AquamarineGlow.copy(alpha = 0.4f)),
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_studio_hero_banner_1797267505997),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        ObsidianVoid.copy(alpha = 0.94f),
                                        ObsidianVoid.copy(alpha = 0.72f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = StudioGoldDeep.copy(alpha = 0.9f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, StudioGold.copy(alpha = 0.7f))
                            ) {
                                Text(
                                    text = strings.heroBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioGold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            LiveEqualizerBars(
                                isPlaying = isPlaying,
                                barCount = 12,
                                contentDesc = strings.equaliserCd,
                                modifier = Modifier
                                    .width(86.dp)
                                    .height(28.dp)
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = strings.heroTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.heroDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Studio Tools Grid
        item {
            Text(
                text = strings.quickToolsTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StudioToolTile(
                        title = strings.toolVideoToMp3Title,
                        description = strings.toolVideoToMp3Desc,
                        icon = Icons.Filled.Movie,
                        accent = StudioGold,
                        accentBg = StudioGoldDeep,
                        testTag = "tile_video_mp3",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(StudioDestination.CONVERTER) }
                    )
                    StudioToolTile(
                        title = strings.toolConverterTitle,
                        description = strings.toolConverterDesc,
                        icon = Icons.Filled.SwapHoriz,
                        accent = AquamarineGlow,
                        accentBg = AquamarineDeep,
                        testTag = "tile_converter",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(StudioDestination.CONVERTER) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StudioToolTile(
                        title = strings.toolTrimmerTitle,
                        description = strings.toolTrimmerDesc,
                        icon = Icons.Filled.ContentCut,
                        accent = AquamarineGlow,
                        accentBg = AquamarineDeep,
                        testTag = "tile_trimmer",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(StudioDestination.TRIMMER) }
                    )
                    StudioToolTile(
                        title = strings.toolEffectsTitle,
                        description = strings.toolEffectsDesc,
                        icon = Icons.Filled.Tune,
                        accent = StudioGold,
                        accentBg = StudioGoldDeep,
                        testTag = "tile_effects",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(StudioDestination.EFFECTS) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StudioToolTile(
                        title = strings.toolMinusovkaTitle,
                        description = strings.toolMinusovkaDesc,
                        icon = Icons.Filled.MicOff,
                        accent = StudioGold,
                        accentBg = StudioGoldDeep,
                        testTag = "tile_minusovka",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(StudioDestination.MINUSOVKA) }
                    )
                    StudioToolTile(
                        title = strings.toolMergerTitle,
                        description = strings.toolMergerDesc,
                        icon = Icons.Filled.MergeType,
                        accent = AquamarineGlow,
                        accentBg = AquamarineDeep,
                        testTag = "tile_merger",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(StudioDestination.MERGER) }
                    )
                }

                // Wide Music Library Explorer Tile
                StudioCard(
                    borderColor = AquamarineGlow.copy(alpha = 0.5f),
                    containerColor = ObsidianCardHigh,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onNavigate(StudioDestination.LIBRARY) }
                        .testTag("tile_music_library")
                        .semantics { contentDescription = "${strings.toolLibraryTitle}. ${strings.toolLibraryDesc}" }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(AquamarineDeep),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LibraryMusic,
                                contentDescription = null,
                                tint = AquamarineGlow,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.toolLibraryTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.toolLibraryDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = StudioGold,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }

        // Recent Saved Audio in Music/KarnodAudio
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.recentExportsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (savedExports.isEmpty()) {
            item {
                StudioCard(borderColor = ObsidianBorder) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.noExportsYet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = strings.savedFolderHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioGold
                        )
                    }
                }
            }
        } else {
            items(savedExports.take(6), key = { it.id }) { track ->
                StudioCard(
                    contentPadding = PaddingValues(12.dp),
                    borderColor = ObsidianBorder
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(
                            onClick = { onPlayTrack(track) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AquamarineDeep)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "${strings.playerPlayCd} ${track.title}",
                                tint = AquamarineGlow
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${track.formatTag} • ${formatTimeMs(track.durationMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioGold
                            )
                        }
                        IconButton(
                            onClick = { onSendToTool(track, StudioDestination.TRIMMER) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCut,
                                contentDescription = "${strings.openInTrimmer} ${track.title}",
                                tint = AquamarineGlow
                            )
                        }
                        IconButton(
                            onClick = { onSendToTool(track, StudioDestination.MINUSOVKA) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MicOff,
                                contentDescription = "${strings.openInMinusovka} ${track.title}",
                                tint = StudioGold
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun StudioToolTile(
    title: String,
    description: String,
    icon: ImageVector,
    accent: Color,
    accentBg: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
            .heightIn(min = 136.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .semantics { contentDescription = "$title. $description" }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

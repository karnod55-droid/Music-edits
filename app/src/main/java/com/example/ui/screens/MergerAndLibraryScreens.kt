package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.i18n.StudioStrings
import com.example.model.AudioFormatOption
import com.example.model.AudioTrackItem
import com.example.model.BitrateOption
import com.example.model.LibraryCategory
import com.example.model.PlayerUiState
import com.example.model.ProcessingState
import com.example.model.SelectedSourceAudio
import com.example.model.StudioDestination
import com.example.model.TrackSourceType
import com.example.model.formatTimeMs
import com.example.ui.components.FormatAndBitrateSelector
import com.example.ui.components.ProcessingStatusBanner
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSelectableChip
import com.example.ui.theme.AquamarineDeep
import com.example.ui.theme.AquamarineGlow
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardHigh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StudioGold
import com.example.ui.theme.StudioGoldDeep

@Composable
fun MergerScreen(
    strings: StudioStrings,
    queue: List<SelectedSourceAudio>,
    smoothTransition: Boolean,
    selectedFormat: AudioFormatOption,
    selectedBitrate: BitrateOption,
    processingState: ProcessingState,
    onAddTracks: () -> Unit,
    onMoveTrack: (Int, Int) -> Unit,
    onRemoveTrack: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onToggleSmooth: (Boolean) -> Unit,
    onSelectFormat: (AudioFormatOption) -> Unit,
    onSelectBitrate: (BitrateOption) -> Unit,
    onMergeAndSave: () -> Unit,
    onPlayTrack: (AudioTrackItem) -> Unit,
    onDismissStatus: () -> Unit
) {
    val isBusy = processingState is ProcessingState.Working

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = strings.mergerHeader,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        item {
            ProcessingStatusBanner(
                state = processingState,
                strings = strings,
                onPlayTrack = onPlayTrack,
                onDismiss = onDismissStatus
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAddTracks,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("merger_add_tracks_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AquamarineGlow,
                        contentColor = ObsidianVoid
                    )
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.addTracksButton)
                }

                if (queue.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onClearQueue,
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("merger_clear_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ObsidianBorder)
                    ) {
                        Text(strings.clearTracksButton)
                    }
                }
            }
        }

        if (queue.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        text = strings.mergerEmptyHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            itemsIndexed(queue, key = { idx, item -> "${idx}_${item.uri}" }) { idx, item ->
                StudioCard(
                    contentPadding = PaddingValues(12.dp),
                    borderColor = AquamarineGlow.copy(alpha = 0.35f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = StudioGoldDeep,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StudioGold
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatTimeMs(item.durationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = AquamarineGlow
                            )
                        }
                        IconButton(
                            onClick = { onMoveTrack(idx, -1) },
                            enabled = idx > 0,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = strings.moveUpCd)
                        }
                        IconButton(
                            onClick = { onMoveTrack(idx, 1) },
                            enabled = idx < queue.lastIndex,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = strings.moveDownCd)
                        }
                        IconButton(
                            onClick = { onRemoveTrack(idx) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = strings.removeTrackCd,
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.smoothJoinLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = smoothTransition,
                            onCheckedChange = onToggleSmooth,
                            modifier = Modifier.testTag("merge_smooth_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianVoid,
                                checkedTrackColor = AquamarineGlow
                            )
                        )
                    }

                    FormatAndBitrateSelector(
                        selectedFormat = selectedFormat,
                        selectedBitrate = selectedBitrate,
                        strings = strings,
                        onSelectFormat = onSelectFormat,
                        onSelectBitrate = onSelectBitrate
                    )

                    Button(
                        onClick = onMergeAndSave,
                        enabled = queue.size >= 2 && !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .testTag("merge_tracks_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioGold,
                            contentColor = ObsidianVoid
                        )
                    ) {
                        Icon(Icons.Filled.MergeType, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.mergeTracksAction, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
fun MusicLibraryScreen(
    strings: StudioStrings,
    category: LibraryCategory,
    searchQuery: String,
    tracks: List<AudioTrackItem>,
    isLoading: Boolean,
    errorMessage: String?,
    downloadingTrackId: String?,
    hasAudioPermission: Boolean,
    playerState: PlayerUiState,
    processingState: ProcessingState,
    onSelectCategory: (LibraryCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onExecuteSearch: (String?) -> Unit,
    onRequestAudioPermission: () -> Unit,
    onPickFromFiles: () -> Unit,
    onPlayTrack: (AudioTrackItem) -> Unit,
    onDownloadTrack: (AudioTrackItem) -> Unit,
    onSendToTool: (AudioTrackItem, StudioDestination) -> Unit,
    onDismissStatus: () -> Unit
) {
    val filteredTracks = if (category == LibraryCategory.DEVICE && searchQuery.isNotBlank()) {
        tracks.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.artist.contains(searchQuery, ignoreCase = true)
        }
    } else {
        tracks
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = strings.libraryHeader,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        item {
            ProcessingStatusBanner(
                state = processingState,
                strings = strings,
                onPlayTrack = onPlayTrack,
                onDismiss = onDismissStatus
            )
        }

        // 3 Category Tabs: Uzbek / World / On Device
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryCategoryPill(
                    label = strings.tabUzbek,
                    selected = category == LibraryCategory.UZBEK,
                    tag = "lib_tab_uzbek",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectCategory(LibraryCategory.UZBEK) }
                )
                LibraryCategoryPill(
                    label = strings.tabWorld,
                    selected = category == LibraryCategory.WORLD,
                    tag = "lib_tab_world",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectCategory(LibraryCategory.WORLD) }
                )
                LibraryCategoryPill(
                    label = strings.tabTrending,
                    selected = category == LibraryCategory.TRENDING,
                    tag = "lib_tab_trending",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectCategory(LibraryCategory.TRENDING) }
                )
                LibraryCategoryPill(
                    label = strings.tabDevice,
                    selected = category == LibraryCategory.DEVICE,
                    tag = "lib_tab_device",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectCategory(LibraryCategory.DEVICE) }
                )
            }
        }

        // Search Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(strings.searchPlaceholder) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onExecuteSearch(null) }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("library_search_input"),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AquamarineGlow,
                        unfocusedBorderColor = ObsidianBorder
                    )
                )
                Button(
                    onClick = { onExecuteSearch(null) },
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("library_search_button"),
                    contentPadding = PaddingValues(0.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AquamarineGlow,
                        contentColor = ObsidianVoid
                    )
                ) {
                    Icon(Icons.Filled.Search, contentDescription = strings.searchActionCd)
                }
            }
        }

        // Curated Quick Chips for Uzbek / World open libraries
        if (category != LibraryCategory.DEVICE) {
            val chips = if (category == LibraryCategory.UZBEK) {
                listOf("Ozodbek Nazarbekov", "Shahzoda", "Rayhon", "Ulug'bek Rahmatullayev", "Jasur Umirov", "Yalla", "Sevara Nazarkhan", "Konsta", "Xamdam Sobirov")
            } else if (category == LibraryCategory.TRENDING) {
                listOf("TikTok viral", "Instagram Reels", "TikTok trending 2026", "TikTok remix", "Viral hits", "Uzbek TikTok")
            } else {
                listOf("Lo-Fi Beats", "Electronic", "Classical Piano", "Jazz", "Acoustic", "Ambient")
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    chips.forEach { chip ->
                        StudioSelectableChip(
                            label = chip,
                            selected = searchQuery.equals(chip, ignoreCase = true),
                            accentColor = StudioGold,
                            testTag = "lib_chip_${chip.lowercase().replace(" ", "_")}",
                            minHeight = 44.dp,
                            onClick = { onExecuteSearch(chip) }
                        )
                    }
                }
            }
        } else {
            // Device permission & manual file import card
            item {
                StudioCard(borderColor = StudioGold.copy(alpha = 0.45f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasAudioPermission) {
                            Text(
                                text = strings.grantAudioPermissionTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = StudioGold
                            )
                            Text(
                                text = strings.grantAudioPermissionDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onRequestAudioPermission,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("grant_audio_permission_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioGold,
                                    contentColor = ObsidianVoid
                                )
                            ) {
                                Text(strings.grantPermissionButton)
                            }
                        }
                        OutlinedButton(
                            onClick = onPickFromFiles,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("device_import_files_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, AquamarineGlow),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AquamarineGlow)
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.importFromFilesButton)
                        }
                    }
                }
            }
        }

        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = AquamarineGlow)
                        Text(
                            text = strings.loadingTracks,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (errorMessage != null) {
            item {
                StudioCard(borderColor = MaterialTheme.colorScheme.error) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Button(
                            onClick = { onExecuteSearch(null) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(strings.retryLabel)
                        }
                    }
                }
            }
        } else if (filteredTracks.isEmpty()) {
            item {
                StudioCard {
                    Text(
                        text = strings.noTracksFound,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredTracks, key = { it.id }) { track ->
                val isCurrentPlaying = playerState.currentTrack?.id == track.id && playerState.isPlaying
                val isDownloading = downloadingTrackId == track.id
                MusicTrackCard(
                    track = track,
                    strings = strings,
                    isPlaying = isCurrentPlaying,
                    isDownloading = isDownloading,
                    onPlay = { onPlayTrack(track) },
                    onDownload = { onDownloadTrack(track) },
                    onSendToTrim = { onSendToTool(track, StudioDestination.TRIMMER) },
                    onSendToMinusovka = { onSendToTool(track, StudioDestination.MINUSOVKA) },
                    onSendToEffects = { onSendToTool(track, StudioDestination.EFFECTS) }
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun LibraryCategoryPill(
    label: String,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) AquamarineGlow else ObsidianCardHigh,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (selected) AquamarineGlow else ObsidianBorder),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) ObsidianVoid else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MusicTrackCard(
    track: AudioTrackItem,
    strings: StudioStrings,
    isPlaying: Boolean,
    isDownloading: Boolean,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onSendToTrim: () -> Unit,
    onSendToMinusovka: () -> Unit,
    onSendToEffects: () -> Unit
) {
    val badgeText = when {
        track.sourceType == TrackSourceType.LOCAL_DEVICE || track.sourceType == TrackSourceType.STUDIO_SAVED ->
            "${strings.localBadge} • ${track.formatTag}"
        track.isFullLength -> "${strings.fullTrackBadge} • ${track.formatTag}"
        else -> "${strings.onlinePreviewBadge} • ${track.formatTag}"
    }

    StudioCard(
        borderColor = if (isPlaying) AquamarineGlow else ObsidianBorder,
        containerColor = if (isPlaying) ObsidianCardHigh else ObsidianCard,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianCardHigh)
                ) {
                    if (track.artworkUrl != null) {
                        AsyncImage(
                            model = track.artworkUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            placeholder = painterResource(R.drawable.img_vinyl_cover_art_1797267497207),
                            error = painterResource(R.drawable.img_vinyl_cover_art_1797267497207),
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(R.drawable.img_vinyl_cover_art_1797267497207),
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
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
                        text = track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$badgeText • ${formatTimeMs(track.durationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (track.isFullLength) StudioGold else AquamarineGlow
                    )
                }

                // Play / Pause Button (50dp target)
                Surface(
                    color = if (isPlaying) StudioGold else AquamarineDeep,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onPlay)
                        .semantics {
                            contentDescription = "${if (isPlaying) strings.playerPauseCd else strings.playerPlayCd}: ${track.title}"
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = if (isPlaying) ObsidianVoid else AquamarineGlow,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            // Action row: Download to Music/KarnodAudio + Send directly to Trim / Minusovka / Effects
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (track.localUri == null) {
                    OutlinedButton(
                        onClick = onDownload,
                        enabled = !isDownloading,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StudioGold.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioGold),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(
                                color = StudioGold,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(strings.downloadButton, style = MaterialTheme.typography.labelMedium)
                    }
                }

                OutlinedButton(
                    onClick = onSendToTrim,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AquamarineGlow.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AquamarineGlow),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Filled.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.openInTrimmer, style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = onSendToMinusovka,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StudioGold.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioGold),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Filled.MicOff, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.openInMinusovka, style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = onSendToEffects,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.openInEffects, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.i18n.StudioStrings
import com.example.model.AudioFormatOption
import com.example.model.AudioTrackItem
import com.example.model.BitrateOption
import com.example.model.ProcessingState
import com.example.model.SelectedSourceAudio
import com.example.ui.components.FormatAndBitrateSelector
import com.example.ui.components.ProcessingStatusBanner
import com.example.ui.components.SelectedFileBanner
import com.example.ui.components.StudioCard
import com.example.ui.theme.AquamarineGlow
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StudioGold

@Composable
fun ConverterScreen(
    strings: StudioStrings,
    source: SelectedSourceAudio?,
    selectedFormat: AudioFormatOption,
    selectedBitrate: BitrateOption,
    processingState: ProcessingState,
    onPickAudio: () -> Unit,
    onPickVideo: () -> Unit,
    onSelectFormat: (AudioFormatOption) -> Unit,
    onSelectBitrate: (BitrateOption) -> Unit,
    onExtractVideoMp3: () -> Unit,
    onConvertAudio: () -> Unit,
    onPlayTrack: (AudioTrackItem) -> Unit,
    onDismissStatus: () -> Unit
) {
    val isBusy = processingState is ProcessingState.Working

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = strings.converterHeader,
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
            SelectedFileBanner(
                source = source,
                strings = strings,
                onPickAudio = onPickAudio,
                onPickVideo = onPickVideo
            )
        }

        // Section 1: One-tap Video to MP3
        item {
            StudioCard(borderColor = StudioGold.copy(alpha = 0.5f)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = strings.videoToMp3Section,
                        style = MaterialTheme.typography.titleMedium,
                        color = StudioGold
                    )
                    Text(
                        text = strings.toolVideoToMp3Desc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            if (source == null) onPickVideo() else onExtractVideoMp3()
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("extract_video_mp3_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioGold,
                            contentColor = ObsidianVoid
                        )
                    ) {
                        Icon(Icons.Filled.Movie, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (source == null) strings.pickVideoFile else strings.videoToMp3Action,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }

        // Section 2: All-format audio converter (MP3, WAV, FLAC, AAC, M4A, OGG, OPUS)
        item {
            StudioCard(borderColor = AquamarineGlow.copy(alpha = 0.45f)) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        text = strings.audioConvertSection,
                        style = MaterialTheme.typography.titleMedium,
                        color = AquamarineGlow
                    )
                    FormatAndBitrateSelector(
                        selectedFormat = selectedFormat,
                        selectedBitrate = selectedBitrate,
                        strings = strings,
                        onSelectFormat = onSelectFormat,
                        onSelectBitrate = onSelectBitrate
                    )
                    Button(
                        onClick = onConvertAudio,
                        enabled = source != null && !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("convert_audio_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AquamarineGlow,
                            contentColor = ObsidianVoid
                        )
                    ) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${strings.convertAction} (${selectedFormat.label})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

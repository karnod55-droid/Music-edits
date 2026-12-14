package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.i18n.StudioStrings
import com.example.model.AppLanguage
import com.example.model.AudioFormatOption
import com.example.model.AudioTrackItem
import com.example.model.BitrateOption
import com.example.model.PlayerUiState
import com.example.model.ProcessingState
import com.example.model.SelectedSourceAudio
import com.example.model.formatTimeMs
import com.example.ui.theme.AquamarineDeep
import com.example.ui.theme.AquamarineGlow
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardHigh
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioGold
import com.example.ui.theme.StudioGoldDeep
import com.example.ui.theme.StudioSuccess
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun ObsidianTopBar(
    strings: StudioStrings,
    currentLanguage: AppLanguage,
    isPlaying: Boolean,
    onCycleLanguage: () -> Unit,
    onOpenTelegram: () -> Unit
) {
    Surface(
        color = ObsidianSurface,
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    LiveEqualizerBars(
                        isPlaying = isPlaying,
                        barCount = 5,
                        contentDesc = strings.equaliserCd,
                        modifier = Modifier
                            .width(28.dp)
                            .height(24.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = strings.appTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = strings.studioSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Instant Language Switcher (RU / UZ / EN)
                    Surface(
                        color = ObsidianCardHigh,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AquamarineGlow.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onCycleLanguage)
                            .testTag("language_switch_button")
                            .semantics { contentDescription = strings.langButtonCd }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = null,
                                tint = AquamarineGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = currentLanguage.shortLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Telegram Developer Channel (https://t.me/karnod55)
                    Surface(
                        color = StudioGoldDeep,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StudioGold.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenTelegram)
                            .testTag("telegram_channel_button")
                            .semantics { contentDescription = strings.telegramButtonCd }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                tint = StudioGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = strings.telegramLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = StudioGold
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                AquamarineGlow.copy(alpha = 0.5f),
                                StudioGold.copy(alpha = 0.4f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
    }
}

@Composable
fun LiveEqualizerBars(
    isPlaying: Boolean,
    barCount: Int = 18,
    contentDesc: String,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "obsidian_eq")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 950 else 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eq_phase"
    )

    Canvas(
        modifier = modifier.semantics { contentDescription = contentDesc }
    ) {
        val gap = (size.width / (barCount * 2.6f)).coerceAtLeast(2f)
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2.5f)
        val brush = Brush.verticalGradient(
            colors = listOf(StudioGold, AquamarineGlow, AquamarineDeep)
        )
        for (i in 0 until barCount) {
            val wave1 = sin(phase + i * 0.65f)
            val wave2 = sin(phase * 1.7f - i * 0.42f)
            val rawLevel = abs((wave1 + wave2) * 0.5f)
            val level = if (isPlaying) {
                (0.22f + rawLevel * 0.78f).coerceIn(0.18f, 1f)
            } else {
                (0.14f + rawLevel * 0.24f).coerceIn(0.12f, 0.42f)
            }
            val h = size.height * level
            val x = i * (barWidth + gap)
            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, size.height - h),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    borderColor: Color = ObsidianBorder,
    containerColor: Color = ObsidianCard,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

@Composable
fun SelectedFileBanner(
    source: SelectedSourceAudio?,
    strings: StudioStrings,
    onPickAudio: () -> Unit,
    onPickVideo: (() -> Unit)? = null
) {
    StudioCard(
        borderColor = if (source != null) AquamarineGlow.copy(alpha = 0.55f) else ObsidianBorder,
        containerColor = ObsidianCard
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (source != null) AquamarineDeep else ObsidianCardHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (source?.isVideo == true) Icons.Filled.VideoFile else Icons.Filled.AudioFile,
                        contentDescription = null,
                        tint = if (source != null) AquamarineGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.selectedFileLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioGold
                    )
                    Text(
                        text = source?.displayName ?: strings.noFileSelected,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (source != null && source.durationMs > 0) {
                        Text(
                            text = formatTimeMs(source.durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = AquamarineGlow
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPickAudio,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("pick_audio_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AquamarineGlow,
                        contentColor = ObsidianVoid
                    )
                ) {
                    Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.pickAudioFile, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                if (onPickVideo != null) {
                    OutlinedButton(
                        onClick = onPickVideo,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("pick_video_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StudioGold),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioGold)
                    ) {
                        Icon(Icons.Filled.VideoFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.pickVideoFile, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
fun FormatAndBitrateSelector(
    selectedFormat: AudioFormatOption,
    selectedBitrate: BitrateOption,
    strings: StudioStrings,
    onSelectFormat: (AudioFormatOption) -> Unit,
    onSelectBitrate: (BitrateOption) -> Unit,
    showBitrate: Boolean = true
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = strings.outputFormatLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AudioFormatOption.entries.forEach { fmt ->
                val isSelected = fmt == selectedFormat
                StudioSelectableChip(
                    label = fmt.label,
                    selected = isSelected,
                    accentColor = AquamarineGlow,
                    testTag = "format_chip_${fmt.extension}",
                    onClick = { onSelectFormat(fmt) }
                )
            }
        }

        if (showBitrate && selectedFormat.supportsBitrate) {
            Text(
                text = strings.bitrateLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BitrateOption.entries.forEach { br ->
                    StudioSelectableChip(
                        label = br.label,
                        selected = br == selectedBitrate,
                        accentColor = StudioGold,
                        testTag = "bitrate_chip_${br.kbps}",
                        onClick = { onSelectBitrate(br) }
                    )
                }
            }
        }
    }
}

@Composable
fun StudioSelectableChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit,
    minHeight: Dp = 48.dp
) {
    Surface(
        color = if (selected) accentColor.copy(alpha = 0.2f) else ObsidianCardHigh,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accentColor else ObsidianBorder
        ),
        modifier = Modifier
            .heightIn(min = minHeight)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun StudioMiniPlayer(
    playerState: PlayerUiState,
    strings: StudioStrings,
    onRewind10: () -> Unit,
    onTogglePlay: () -> Unit,
    onForward10: () -> Unit,
    onSeek: (Long) -> Unit,
    onClose: () -> Unit
) {
    val track = playerState.currentTrack ?: return
    val duration = playerState.durationMs.coerceAtLeast(1L)
    val sliderVal = (playerState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    Surface(
        color = ObsidianCardHigh,
        tonalElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        border = BorderStroke(1.dp, AquamarineGlow.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("studio_mini_player")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiveEqualizerBars(
                    isPlaying = playerState.isPlaying,
                    barCount = 6,
                    contentDesc = strings.equaliserCd,
                    modifier = Modifier
                        .width(34.dp)
                        .height(26.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (playerState.isBuffering) strings.playerBuffering else track.artist,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (playerState.isBuffering) StudioGold else AquamarineGlow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("player_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = strings.playerStopCd,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = formatTimeMs(playerState.positionMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = sliderVal,
                    onValueChange = { frac -> onSeek((frac * duration).toLong()) },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .testTag("player_seek_slider")
                        .semantics { contentDescription = strings.playerSeekBarCd },
                    colors = SliderDefaults.colors(
                        thumbColor = StudioGold,
                        activeTrackColor = AquamarineGlow,
                        inactiveTrackColor = ObsidianBorder
                    )
                )
                Text(
                    text = formatTimeMs(duration),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onRewind10,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("player_rewind_10")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Replay10,
                        contentDescription = strings.playerRewind10Cd,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(Modifier.width(18.dp))
                Surface(
                    color = AquamarineGlow,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlay)
                        .testTag("player_play_pause")
                        .semantics {
                            contentDescription = if (playerState.isPlaying) strings.playerPauseCd else strings.playerPlayCd
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (playerState.isBuffering) {
                            CircularProgressIndicator(
                                color = ObsidianVoid,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(24.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = ObsidianVoid,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.width(18.dp))
                IconButton(
                    onClick = onForward10,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("player_forward_10")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Forward10,
                        contentDescription = strings.playerForward10Cd,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ProcessingStatusBanner(
    state: ProcessingState,
    strings: StudioStrings,
    onPlayTrack: (AudioTrackItem) -> Unit,
    onDismiss: () -> Unit
) {
    when (state) {
        ProcessingState.Idle -> Unit
        is ProcessingState.Working -> {
            StudioCard(
                borderColor = AquamarineGlow,
                containerColor = ObsidianCardHigh,
                modifier = Modifier.testTag("processing_working_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.statusMessage,
                            style = MaterialTheme.typography.titleMedium,
                            color = AquamarineGlow,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${(state.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = StudioGold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { state.progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = AquamarineGlow,
                        trackColor = ObsidianBorder
                    )
                }
            }
        }
        is ProcessingState.Success -> {
            StudioCard(
                borderColor = StudioSuccess,
                containerColor = ObsidianCardHigh,
                modifier = Modifier.testTag("processing_success_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = StudioSuccess,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onPlayTrack(state.track) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("result_play_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AquamarineGlow,
                                contentColor = ObsidianVoid
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.playResult)
                        }
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("result_dismiss_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ObsidianBorder)
                        ) {
                            Text(strings.dismiss)
                        }
                    }
                }
            }
        }
        is ProcessingState.Error -> {
            StudioCard(
                borderColor = StudioError,
                containerColor = ObsidianCardHigh,
                modifier = Modifier.testTag("processing_error_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = StudioError,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioError,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = strings.dismiss, tint = StudioError)
                    }
                }
            }
        }
    }
}

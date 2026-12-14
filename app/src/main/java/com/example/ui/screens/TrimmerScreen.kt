package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.i18n.StudioStrings
import com.example.model.AudioFormatOption
import com.example.model.AudioTrackItem
import com.example.model.BitrateOption
import com.example.model.ProcessingState
import com.example.model.SelectedSourceAudio
import com.example.model.TrimConfig
import com.example.model.formatTimeMs
import com.example.ui.components.FormatAndBitrateSelector
import com.example.ui.components.ProcessingStatusBanner
import com.example.ui.components.SelectedFileBanner
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSelectableChip
import com.example.ui.theme.AquamarineDeep
import com.example.ui.theme.AquamarineGlow
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCardHigh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StudioGold

@Composable
fun TrimmerScreen(
    strings: StudioStrings,
    source: SelectedSourceAudio?,
    trimConfig: TrimConfig,
    selectedFormat: AudioFormatOption,
    selectedBitrate: BitrateOption,
    processingState: ProcessingState,
    onPickAudio: () -> Unit,
    onUpdateTrim: ((TrimConfig) -> TrimConfig) -> Unit,
    onPreviewSelection: () -> Unit,
    onSelectFormat: (AudioFormatOption) -> Unit,
    onSelectBitrate: (BitrateOption) -> Unit,
    onTrimAndSave: () -> Unit,
    onPlayTrack: (AudioTrackItem) -> Unit,
    onDismissStatus: () -> Unit
) {
    val totalDuration = (source?.durationMs ?: 60_000L).coerceAtLeast(1000L)
    val startFrac = (trimConfig.startMs.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
    val endFrac = (trimConfig.endMs.toFloat() / totalDuration.toFloat()).coerceIn(startFrac, 1f)
    val isBusy = processingState is ProcessingState.Working

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = strings.trimmerHeader,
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
                onPickAudio = onPickAudio
            )
        }

        // Waveform visualization & Range Slider
        item {
            StudioCard(borderColor = AquamarineGlow.copy(alpha = 0.45f)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.selectedDurationLabel}: ${formatTimeMs((trimConfig.endMs - trimConfig.startMs).coerceAtLeast(0L))}",
                            style = MaterialTheme.typography.labelMedium,
                            color = StudioGold
                        )
                        Text(
                            text = "${formatTimeMs(trimConfig.startMs)} → ${formatTimeMs(trimConfig.endMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = AquamarineGlow
                        )
                    }

                    WaveformRangeCanvas(
                        peaks = source?.waveformPeaks?.takeIf { it.isNotEmpty() }
                            ?: List(60) { 0.25f + (it % 7) * 0.1f },
                        startFraction = startFrac,
                        endFraction = endFrac,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(82.dp)
                    )

                    RangeSlider(
                        value = startFrac..endFrac,
                        onValueChange = { range ->
                            val newStart = (range.start * totalDuration).toLong()
                            val newEnd = (range.endInclusive * totalDuration).toLong()
                            onUpdateTrim { it.copy(startMs = newStart, endMs = newEnd) }
                        },
                        enabled = source != null,
                        colors = SliderDefaults.colors(
                            thumbColor = StudioGold,
                            activeTrackColor = AquamarineGlow,
                            inactiveTrackColor = ObsidianBorder
                        )
                    )

                    OutlinedButton(
                        onClick = onPreviewSelection,
                        enabled = source != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("trim_preview_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StudioGold),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioGold)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.previewSelection)
                    }
                }
            }
        }

        // Start Time Precision Controls (Min/Sec + -5s / -1s / +1s / +5s)
        item {
            TimePrecisionCard(
                label = strings.startTimeLabel,
                timeMs = trimConfig.startMs,
                accentColor = AquamarineGlow,
                strings = strings,
                tagPrefix = "start",
                onTimeChange = { updated -> onUpdateTrim { it.copy(startMs = updated) } }
            )
        }

        // End Time Precision Controls (Min/Sec + -5s / -1s / +1s / +5s)
        item {
            TimePrecisionCard(
                label = strings.endTimeLabel,
                timeMs = trimConfig.endMs,
                accentColor = StudioGold,
                strings = strings,
                tagPrefix = "end",
                onTimeChange = { updated -> onUpdateTrim { it.copy(endMs = updated) } }
            )
        }

        // Fade In & Fade Out Controls
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.fadeInLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(
                            checked = trimConfig.fadeInEnabled,
                            onCheckedChange = { checked -> onUpdateTrim { it.copy(fadeInEnabled = checked) } },
                            modifier = Modifier.testTag("fade_in_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianVoid,
                                checkedTrackColor = AquamarineGlow
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.fadeOutLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(
                            checked = trimConfig.fadeOutEnabled,
                            onCheckedChange = { checked -> onUpdateTrim { it.copy(fadeOutEnabled = checked) } },
                            modifier = Modifier.testTag("fade_out_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianVoid,
                                checkedTrackColor = StudioGold
                            )
                        )
                    }

                    if (trimConfig.fadeInEnabled || trimConfig.fadeOutEnabled) {
                        Text(
                            text = strings.fadeDurationLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1000L to "1s", 2000L to "2s", 3000L to "3s", 5000L to "5s").forEach { (ms, lbl) ->
                                StudioSelectableChip(
                                    label = lbl,
                                    selected = trimConfig.fadeDurationMs == ms,
                                    accentColor = AquamarineGlow,
                                    testTag = "fade_dur_$lbl",
                                    onClick = { onUpdateTrim { it.copy(fadeDurationMs = ms) } }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Format + Save CTA
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    FormatAndBitrateSelector(
                        selectedFormat = selectedFormat,
                        selectedBitrate = selectedBitrate,
                        strings = strings,
                        onSelectFormat = onSelectFormat,
                        onSelectBitrate = onSelectBitrate
                    )
                    Button(
                        onClick = onTrimAndSave,
                        enabled = source != null && !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .testTag("trim_save_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AquamarineGlow,
                            contentColor = ObsidianVoid
                        )
                    ) {
                        Icon(Icons.Filled.ContentCut, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.trimAction, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun WaveformRangeCanvas(
    peaks: List<Float>,
    startFraction: Float,
    endFraction: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val count = peaks.size.coerceAtLeast(1)
        val gap = 3f
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
        val startX = size.width * startFraction
        val endX = size.width * endFraction

        // Selected shaded region
        drawRoundRect(
            color = AquamarineDeep.copy(alpha = 0.55f),
            topLeft = Offset(startX, 0f),
            size = Size((endX - startX).coerceAtLeast(2f), size.height),
            cornerRadius = CornerRadius(10f, 10f)
        )

        peaks.forEachIndexed { idx, amp ->
            val x = idx * (barWidth + gap)
            val frac = idx.toFloat() / count.toFloat()
            val inside = frac in startFraction..endFraction
            val barH = (size.height * 0.84f * amp.coerceIn(0.1f, 1f))
            val top = (size.height - barH) / 2f
            drawRoundRect(
                color = if (inside) AquamarineGlow else ObsidianBorder,
                topLeft = Offset(x, top),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }

        // Start & End Gold vertical markers
        drawLine(
            color = StudioGold,
            start = Offset(startX, 0f),
            end = Offset(startX, size.height),
            strokeWidth = 4f
        )
        drawLine(
            color = StudioGold,
            start = Offset(endX, 0f),
            end = Offset(endX, size.height),
            strokeWidth = 4f
        )
    }
}

@Composable
private fun TimePrecisionCard(
    label: String,
    timeMs: Long,
    accentColor: androidx.compose.ui.graphics.Color,
    strings: StudioStrings,
    tagPrefix: String,
    onTimeChange: (Long) -> Unit
) {
    val totalSec = (timeMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSec / 60L
    val seconds = totalSec % 60L

    StudioCard(borderColor = accentColor.copy(alpha = 0.4f)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    color = accentColor
                )
                Text(
                    text = formatTimeMs(timeMs),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Direct Minute / Second numeric inputs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = minutes.toString(),
                    onValueChange = { txt ->
                        val m = txt.filter { it.isDigit() }.toLongOrNull()?.coerceIn(0L, 599L) ?: 0L
                        onTimeChange((m * 60L + seconds) * 1000L)
                    },
                    label = { Text(strings.minutesLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("${tagPrefix}_minutes_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedLabelColor = accentColor
                    )
                )
                OutlinedTextField(
                    value = seconds.toString(),
                    onValueChange = { txt ->
                        val s = txt.filter { it.isDigit() }.toLongOrNull()?.coerceIn(0L, 59L) ?: 0L
                        onTimeChange((minutes * 60L + s) * 1000L)
                    },
                    label = { Text(strings.secondsLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("${tagPrefix}_seconds_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedLabelColor = accentColor
                    )
                )
            }

            // Large accessible -5s / -1s / +1s / +5s step buttons (50dp height)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StepButton(
                    text = "-5s",
                    cd = "$label: ${strings.stepMinus5Cd}",
                    tag = "${tagPrefix}_minus_5s",
                    modifier = Modifier.weight(1f),
                    onClick = { onTimeChange((timeMs - 5000L).coerceAtLeast(0L)) }
                )
                StepButton(
                    text = "-1s",
                    cd = "$label: ${strings.stepMinus1Cd}",
                    tag = "${tagPrefix}_minus_1s",
                    modifier = Modifier.weight(1f),
                    onClick = { onTimeChange((timeMs - 1000L).coerceAtLeast(0L)) }
                )
                StepButton(
                    text = "+1s",
                    cd = "$label: ${strings.stepPlus1Cd}",
                    tag = "${tagPrefix}_plus_1s",
                    modifier = Modifier.weight(1f),
                    onClick = { onTimeChange(timeMs + 1000L) }
                )
                StepButton(
                    text = "+5s",
                    cd = "$label: ${strings.stepPlus5Cd}",
                    tag = "${tagPrefix}_plus_5s",
                    modifier = Modifier.weight(1f),
                    onClick = { onTimeChange(timeMs + 5000L) }
                )
            }
        }
    }
}

@Composable
private fun StepButton(
    text: String,
    cd: String,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 50.dp)
            .testTag(tag)
            .semantics { contentDescription = cd },
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = ObsidianCardHigh,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelMedium)
    }
}

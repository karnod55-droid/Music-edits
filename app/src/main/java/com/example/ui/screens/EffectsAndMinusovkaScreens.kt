package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.i18n.StudioStrings
import com.example.model.AudioEffectConfig
import com.example.model.AudioFormatOption
import com.example.model.AudioTrackItem
import com.example.model.BitrateOption
import com.example.model.MinusovkaConfig
import com.example.model.ProcessingState
import com.example.model.SelectedSourceAudio
import com.example.model.VocalRemovalMode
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
import com.example.ui.theme.StudioGoldDeep
import kotlin.math.roundToInt

@Composable
fun EffectsScreen(
    strings: StudioStrings,
    source: SelectedSourceAudio?,
    config: AudioEffectConfig,
    selectedFormat: AudioFormatOption,
    selectedBitrate: BitrateOption,
    processingState: ProcessingState,
    onPickAudio: () -> Unit,
    onUpdateConfig: ((AudioEffectConfig) -> AudioEffectConfig) -> Unit,
    onReset: () -> Unit,
    onSelectFormat: (AudioFormatOption) -> Unit,
    onSelectBitrate: (BitrateOption) -> Unit,
    onApplyAndSave: () -> Unit,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.effectsHeader,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("reset_effects_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ObsidianBorder)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.resetEffects)
                }
            }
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

        // Quick Studio Presets
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.presetsLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = StudioGold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StudioSelectableChip(
                            label = strings.presetOriginal,
                            selected = !config.echoEnabled && config.speedRatio == 1f && config.pitchSemitones == 0f && config.gainDb == 0f,
                            accentColor = AquamarineGlow,
                            testTag = "preset_original",
                            onClick = onReset
                        )
                        StudioSelectableChip(
                            label = strings.presetSlowedEcho,
                            selected = config.echoEnabled && config.speedRatio < 0.9f,
                            accentColor = StudioGold,
                            testTag = "preset_slowed_echo",
                            onClick = {
                                onUpdateConfig {
                                    AudioEffectConfig(
                                        echoEnabled = true,
                                        echoDelayMs = 340,
                                        echoDecay = 0.48f,
                                        speedRatio = 0.85f,
                                        pitchSemitones = -2f,
                                        gainDb = 1.5f
                                    )
                                }
                            }
                        )
                        StudioSelectableChip(
                            label = strings.presetNightcore,
                            selected = config.speedRatio > 1.15f && config.pitchSemitones > 1.5f,
                            accentColor = AquamarineGlow,
                            testTag = "preset_nightcore",
                            onClick = {
                                onUpdateConfig {
                                    AudioEffectConfig(
                                        echoEnabled = false,
                                        speedRatio = 1.25f,
                                        pitchSemitones = 3f,
                                        gainDb = 2f
                                    )
                                }
                            }
                        )
                        StudioSelectableChip(
                            label = strings.presetVocalBoost,
                            selected = config.gainDb >= 7f && !config.echoEnabled,
                            accentColor = StudioGold,
                            testTag = "preset_loud_boost",
                            onClick = {
                                onUpdateConfig {
                                    AudioEffectConfig(gainDb = 8f)
                                }
                            }
                        )
                        StudioSelectableChip(
                            label = strings.presetDeepBass,
                            selected = config.pitchSemitones <= -3f,
                            accentColor = AquamarineGlow,
                            testTag = "preset_deep_pitch",
                            onClick = {
                                onUpdateConfig {
                                    AudioEffectConfig(pitchSemitones = -4f, gainDb = 3f)
                                }
                            }
                        )
                    }
                }
            }
        }

        // Echo Controls
        item {
            StudioCard(borderColor = if (config.echoEnabled) AquamarineGlow.copy(alpha = 0.55f) else ObsidianBorder) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.echoLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(
                            checked = config.echoEnabled,
                            onCheckedChange = { checked -> onUpdateConfig { it.copy(echoEnabled = checked) } },
                            modifier = Modifier.testTag("echo_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianVoid,
                                checkedTrackColor = AquamarineGlow
                            )
                        )
                    }

                    if (config.echoEnabled) {
                        EffectSliderRow(
                            title = strings.echoDelayLabel,
                            valueText = "${config.echoDelayMs} ms",
                            value = config.echoDelayMs.toFloat(),
                            range = 100f..650f,
                            accent = AquamarineGlow,
                            tag = "echo_delay_slider",
                            onValueChange = { v -> onUpdateConfig { it.copy(echoDelayMs = v.roundToInt()) } }
                        )
                        EffectSliderRow(
                            title = strings.echoDecayLabel,
                            valueText = "${(config.echoDecay * 100).roundToInt()}%",
                            value = config.echoDecay,
                            range = 0.15f..0.70f,
                            accent = StudioGold,
                            tag = "echo_decay_slider",
                            onValueChange = { v -> onUpdateConfig { it.copy(echoDecay = v) } }
                        )
                    }
                }
            }
        }

        // Speed, Pitch & Volume Gain (dB)
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    EffectSliderRow(
                        title = strings.speedLabel,
                        valueText = "${"%.2f".format(config.speedRatio)}x",
                        value = config.speedRatio,
                        range = 0.50f..2.00f,
                        accent = AquamarineGlow,
                        tag = "speed_slider",
                        onValueChange = { v ->
                            val snapped = (v * 20f).roundToInt() / 20f
                            onUpdateConfig { it.copy(speedRatio = snapped) }
                        }
                    )

                    EffectSliderRow(
                        title = strings.pitchLabel,
                        valueText = "${if (config.pitchSemitones >= 0) "+" else ""}${"%.1f".format(config.pitchSemitones)} st",
                        value = config.pitchSemitones,
                        range = -6f..6f,
                        accent = StudioGold,
                        tag = "pitch_slider",
                        onValueChange = { v ->
                            val snapped = (v * 2f).roundToInt() / 2f
                            onUpdateConfig { it.copy(pitchSemitones = snapped) }
                        }
                    )

                    EffectSliderRow(
                        title = strings.volumeGainLabel,
                        valueText = "${if (config.gainDb >= 0) "+" else ""}${"%.1f".format(config.gainDb)} dB",
                        value = config.gainDb,
                        range = -12f..18f,
                        accent = AquamarineGlow,
                        tag = "gain_db_slider",
                        onValueChange = { v ->
                            val snapped = (v * 2f).roundToInt() / 2f
                            onUpdateConfig { it.copy(gainDb = snapped) }
                        }
                    )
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
                        onClick = onApplyAndSave,
                        enabled = source != null && !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .testTag("apply_effects_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioGold,
                            contentColor = ObsidianVoid
                        )
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.applyEffectsAction, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
fun MinusovkaScreen(
    strings: StudioStrings,
    source: SelectedSourceAudio?,
    config: MinusovkaConfig,
    selectedFormat: AudioFormatOption,
    selectedBitrate: BitrateOption,
    processingState: ProcessingState,
    onPickAudio: () -> Unit,
    onUpdateConfig: ((MinusovkaConfig) -> MinusovkaConfig) -> Unit,
    onSelectFormat: (AudioFormatOption) -> Unit,
    onSelectBitrate: (BitrateOption) -> Unit,
    onCreateMinusovka: () -> Unit,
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.minusovkaHeader,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    color = AquamarineDeep,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AquamarineGlow.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OfflineBolt,
                            contentDescription = null,
                            tint = AquamarineGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = strings.minusovkaOfflineBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = AquamarineGlow
                        )
                    }
                }
            }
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

        // Separation Mode Selection
        item {
            StudioCard(borderColor = StudioGold.copy(alpha = 0.45f)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.minusovkaModeLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = StudioGold
                    )
                    VocalRemovalMode.entries.forEach { mode ->
                        val selected = config.mode == mode
                        Surface(
                            color = if (selected) StudioGoldDeep.copy(alpha = 0.65f) else ObsidianCardHigh,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) StudioGold else ObsidianBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onUpdateConfig { it.copy(mode = mode) } }
                                .testTag("vocal_mode_${mode.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (selected) StudioGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.vocalModeTitle(mode),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = strings.vocalModeDesc(mode),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Fine-tune vocal strength & bass preservation
        item {
            StudioCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    EffectSliderRow(
                        title = strings.vocalStrengthLabel,
                        valueText = "${(config.strength * 100).roundToInt()}%",
                        value = config.strength,
                        range = 0.45f..1.0f,
                        accent = AquamarineGlow,
                        tag = "vocal_strength_slider",
                        onValueChange = { v -> onUpdateConfig { it.copy(strength = v) } }
                    )

                    EffectSliderRow(
                        title = strings.bassPreserveBoostLabel,
                        valueText = "+${"%.1f".format(config.bassBoostDb)} dB",
                        value = config.bassBoostDb,
                        range = 0f..6f,
                        accent = StudioGold,
                        tag = "bass_boost_slider",
                        onValueChange = { v -> onUpdateConfig { it.copy(bassBoostDb = (v * 2f).roundToInt() / 2f) } }
                    )
                }
            }
        }

        // Output Format + Action CTA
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
                        onClick = onCreateMinusovka,
                        enabled = source != null && !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .testTag("create_minusovka_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AquamarineGlow,
                            contentColor = ObsidianVoid
                        )
                    ) {
                        Icon(Icons.Filled.MicOff, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.createMinusovkaAction, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun EffectSliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: androidx.compose.ui.graphics.Color,
    tag: String,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(tag)
                .semantics { contentDescription = "$title: $valueText" },
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = ObsidianBorder
            )
        )
    }
}

package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorBorderMuted = ObsidianBorder.copy(alpha = 0.6f)

private val ObsidianColorScheme = darkColorScheme(
    primary = AquamarineGlow,
    onPrimary = ObsidianVoid,
    primaryContainer = AquamarineDeep,
    onPrimaryContainer = AquamarineGlow,
    secondary = StudioGold,
    onSecondary = ObsidianVoid,
    secondaryContainer = StudioGoldDeep,
    onSecondaryContainer = StudioGoldSoft,
    tertiary = AquamarineMuted,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerHigh = ObsidianCardHigh,
    outline = ObsidianBorder,
    outlineVariant = ColorBorderMuted,
    error = StudioError,
    onError = ObsidianVoid,
    errorContainer = StudioErrorContainer,
    onErrorContainer = StudioError
)

private val ObsidianShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MusicEditsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ObsidianColorScheme,
        typography = Typography,
        shapes = ObsidianShapes,
        content = content
    )
}

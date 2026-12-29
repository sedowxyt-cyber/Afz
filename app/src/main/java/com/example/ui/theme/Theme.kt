package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SosOpsDarkColorScheme = darkColorScheme(
    primary = SignalOrange,
    onPrimary = OnSignalOrange,
    primaryContainer = SignalOrangeContainer,
    onPrimaryContainer = OnSignalOrangeContainer,
    secondary = RadarCyan,
    onSecondary = OnRadarCyan,
    secondaryContainer = RadarCyanContainer,
    onSecondaryContainer = OnRadarCyanContainer,
    tertiary = CautionAmber,
    onTertiary = OnSignalOrange,
    tertiaryContainer = CautionAmberContainer,
    onTertiaryContainer = OnCautionAmberContainer,
    background = ObsidianBase,
    onBackground = InkPrimary,
    surface = SlateSurface,
    onSurface = InkPrimary,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ObsidianBase,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceVariant,
    surfaceContainerHigh = SlateSurfaceHigh,
    outline = SlateOutline,
    outlineVariant = SlateOutlineSubtle,
    error = AlertCrimson,
    onError = OnAlertCrimson,
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = OnAlertCrimsonContainer
)

private val SosOpsShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SosOpsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SosOpsDarkColorScheme,
        typography = SosOpsTypography,
        shapes = SosOpsShapes,
        content = content
    )
}

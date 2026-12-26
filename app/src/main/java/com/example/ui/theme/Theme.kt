package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PitchPadDarkColorScheme = darkColorScheme(
    primary = ElectricLime,
    onPrimary = PitchObsidian,
    primaryContainer = ElectricLimeDim,
    onPrimaryContainer = ElectricLime,
    secondary = TurboCyan,
    onSecondary = PitchObsidian,
    secondaryContainer = TurboCyanDim,
    onSecondaryContainer = TurboCyan,
    tertiary = ActionThrough,
    onTertiary = PitchObsidian,
    background = PitchObsidian,
    onBackground = FloodlightWhite,
    surface = PitchSurface,
    onSurface = FloodlightWhite,
    surfaceVariant = PitchCard,
    onSurfaceVariant = ChalkMuted,
    surfaceContainerLowest = PitchObsidian,
    surfaceContainerLow = PitchSurface,
    surfaceContainer = PitchCard,
    surfaceContainerHigh = PitchCardElevated,
    surfaceContainerHighest = PitchCardElevated,
    outline = PitchBorder,
    outlineVariant = PitchBorderBright,
    error = ActionShoot,
    onError = FloodlightWhite
)

private val PitchPadShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PitchPadTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PitchPadDarkColorScheme,
        typography = PitchPadTypography,
        shapes = PitchPadShapes,
        content = content
    )
}

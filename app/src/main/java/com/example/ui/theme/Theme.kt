package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ApexDarkColorScheme = darkColorScheme(
    primary = ApexRed,
    onPrimary = HudWhite,
    primaryContainer = ApexRedDark,
    onPrimaryContainer = HudWhite,
    secondary = NitroCyan,
    onSecondary = CarbonBg,
    secondaryContainer = CarbonSurfaceHigh,
    onSecondaryContainer = NitroCyan,
    tertiary = SignalAmber,
    onTertiary = CarbonBg,
    background = CarbonBg,
    onBackground = HudWhite,
    surface = CarbonSurface,
    onSurface = HudWhite,
    surfaceVariant = CarbonSurfaceHigh,
    onSurfaceVariant = HudMuted,
    outline = CarbonBorder,
    error = HudDanger,
    onError = HudWhite,
)

private val ApexShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ApexDarkColorScheme,
        typography = AppTypography,
        shapes = ApexShapes,
        content = content,
    )
}

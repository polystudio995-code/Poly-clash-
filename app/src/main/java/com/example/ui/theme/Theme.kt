package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorVariantDark = androidx.compose.ui.graphics.Color(0xFF1E304B)

private val WildClashColorScheme = darkColorScheme(
    primary = SunGold,
    onPrimary = ArenaDeepNavy,
    primaryContainer = SunAmber,
    onPrimaryContainer = ArenaDeepNavy,
    secondary = ElectricCyan,
    onSecondary = ArenaDeepNavy,
    secondaryContainer = ArenaSlate,
    onSecondaryContainer = TextPrimary,
    tertiary = StormMagenta,
    onTertiary = TextPrimary,
    background = ArenaDeepNavy,
    onBackground = TextPrimary,
    surface = ArenaSlate,
    onSurface = TextPrimary,
    surfaceVariant = ColorVariantDark,
    onSurfaceVariant = TextSecondary,
    error = ArenaCrimson,
    onError = TextPrimary
)

private val WildClashShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun WildClashTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = WildClashColorScheme,
        typography = WildClashTypography,
        shapes = WildClashShapes,
        content = content
    )
}

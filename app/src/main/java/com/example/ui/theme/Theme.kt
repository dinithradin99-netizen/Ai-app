package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val Color_CyanContainer = androidx.compose.ui.graphics.Color(0xFF072A36)

private val Cart3rDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = VoidBlack,
    primaryContainer = Color_CyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = InstitutionalBlue,
    onSecondary = TextPrimary,
    secondaryContainer = BlueSoft,
    onSecondaryContainer = TextPrimary,
    tertiary = LiquidityPurple,
    onTertiary = VoidBlack,
    background = DeepNavyBg,
    onBackground = TextPrimary,
    surface = NavySurface,
    onSurface = TextPrimary,
    surfaceVariant = NavySurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = NavySurface,
    surfaceContainer = NavySurfaceHigh,
    surfaceContainerHigh = NavySurfaceElevated,
    surfaceContainerHighest = NavyBorder,
    outline = NavyBorder,
    outlineVariant = NavyBorderSubtle,
    error = BearRed,
    onError = TextPrimary,
    errorContainer = BearSoftRed,
    onErrorContainer = BearRed
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun Cart3rTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = Cart3rDarkColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}

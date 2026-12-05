package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val NexvueLightColorScheme = lightColorScheme(
    primary = NexvueDeepNavy,
    onPrimary = ClinicalWhite,
    primaryContainer = Color(0xFFD6E4F8),
    onPrimaryContainer = NexvueDeepNavy,
    secondary = NexvueCyanAccent,
    onSecondary = ClinicalWhite,
    secondaryContainer = NexvueIceCyan,
    onSecondaryContainer = Color(0xFF003642),
    tertiary = NexvuePrimaryBlue,
    onTertiary = ClinicalWhite,
    background = ClinicalSurface,
    onBackground = InkPrimary,
    surface = ClinicalWhite,
    onSurface = InkPrimary,
    surfaceVariant = ClinicalSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = ClinicalOutline,
    outlineVariant = Color(0xFFE7EEF6),
    error = ClinicalCrimson,
    onError = ClinicalWhite,
    errorContainer = ClinicalCrimsonContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val NexvueDarkColorScheme = darkColorScheme(
    primary = NexvueLuminousCyan,
    onPrimary = DarkNavyBackground,
    primaryContainer = NexvueRoyalBlue,
    onPrimaryContainer = ClinicalWhite,
    secondary = NexvueCyanAccent,
    onSecondary = DarkNavyBackground,
    secondaryContainer = Color(0xFF08384D),
    onSecondaryContainer = NexvueIceCyan,
    tertiary = Color(0xFF60A5FA),
    onTertiary = DarkNavyBackground,
    background = DarkNavyBackground,
    onBackground = DarkInkPrimary,
    surface = DarkNavySurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkNavyElevated,
    onSurfaceVariant = DarkInkSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0xFF132C50),
    error = Color(0xFFF87171),
    onError = DarkNavyBackground,
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFECACA)
)

val NexvueShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun NexvueTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) NexvueDarkColorScheme else NexvueLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NexvueTypography,
        shapes = NexvueShapes,
        content = content
    )
}

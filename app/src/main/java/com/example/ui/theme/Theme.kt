package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CyberpunkColorScheme = darkColorScheme(
    primary = IndigoPrimaryDark,
    secondary = SkySecondaryDark,
    tertiary = RoseTertiaryDark,
    background = Slate900,
    surface = Slate800,
    onPrimary = PureWhite,
    onSecondary = PureWhite,
    onBackground = Slate50,
    onSurface = Slate50,
    surfaceVariant = Slate700,
    onSurfaceVariant = Slate400
)

private val CosmicColorScheme = darkColorScheme(
    primary = Color(0xFF8B5CF6),      // Deep Celestial Violet
    secondary = Color(0xFF06B6D4),    // Nebula Turquoise
    tertiary = Color(0xFFD946EF),     // Supernova Fuchsia
    background = Color(0xFF090514),   // Space dark
    surface = Color(0xFF160E2A),      // Nebula surface
    onPrimary = Color(0xFFFFFFFF),
    onSecondary = Color(0xFFFFFFFF),
    onBackground = Color(0xFFF5F3FF), 
    onSurface = Color(0xFFF5F3FF),
    surfaceVariant = Color(0xFF2E1A47),
    onSurfaceVariant = Color(0xFFA78BFA)
)

private val ForestColorScheme = darkColorScheme(
    primary = Color(0xFF10B981),      // Emerald Green
    secondary = Color(0xFF14B8A6),    // Mint Teal
    tertiary = Color(0xFF84CC16),     // Bright Lime
    background = Color(0xFF041E18),   // Deep Forest Dark
    surface = Color(0xFF063B30),      // Mossy Dark
    onPrimary = Color(0xFFFFFFFF),
    onSecondary = Color(0xFFFFFFFF),
    onBackground = Color(0xFFECFDF5),
    onSurface = Color(0xFFECFDF5),
    surfaceVariant = Color(0xFF0B4E41),
    onSurfaceVariant = Color(0xFF34D399)
)

private val SunsetColorScheme = darkColorScheme(
    primary = Color(0xFFF97316),      // Sunset Coral Orange
    secondary = Color(0xFFF59E0B),    // Golden Twilight Amber
    tertiary = Color(0xFFEF4444),     // Flare Rose/Red
    background = Color(0xFF1A0A01),   // Volcanic Earth
    surface = Color(0xFF331502),      // Warm Terracotta
    onPrimary = Color(0xFFFFFFFF),
    onSecondary = Color(0xFFFFFFFF),
    onBackground = Color(0xFFFFF7ED),
    onSurface = Color(0xFFFFF7ED),
    surfaceVariant = Color(0xFF4C1E04),
    onSurfaceVariant = Color(0xFFFBBF24)
)

@Composable
fun MyApplicationTheme(
    themeMode: String = "CYBERPUNK",
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode.uppercase()) {
        "COSMIC" -> CosmicColorScheme
        "FOREST" -> ForestColorScheme
        "SUNSET" -> SunsetColorScheme
        else -> CyberpunkColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

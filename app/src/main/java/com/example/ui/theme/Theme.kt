package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CosmicColorScheme = darkColorScheme(
    primary = CosmicNeonPurple,
    onPrimary = Color.White,
    primaryContainer = CosmicSurfaceHighlight,
    onPrimaryContainer = Color(0xFFF3E8FF),
    secondary = CosmicNeonMagenta,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF381447),
    onSecondaryContainer = Color(0xFFFCE7F3),
    tertiary = CosmicNeonCyan,
    background = CosmicBackground,
    onBackground = CosmicTextPrimary,
    surface = CosmicSurfaceSolid,
    onSurface = CosmicTextPrimary,
    surfaceVariant = CosmicSurfaceElevated,
    onSurfaceVariant = CosmicTextSecondary,
    outline = CosmicCardBorder,
    outlineVariant = CosmicGlassStroke
)

private val LightOfficeColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = VioletSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3E8FF),
    onSecondaryContainer = Color(0xFF3B0764),
    tertiary = Color(0xFF0284C7),
    background = Color(0xFFF4F6FB),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0)
)

@Composable
fun DocMasterTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) CosmicColorScheme else LightOfficeColorScheme,
        typography = Typography,
        content = content
    )
}

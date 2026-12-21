package com.ritik.musafir.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Colours from the UI design canvas: teal for primary actions and Day 1, saffron for Day 2.
object TravelColors {
    val Teal = Color(0xFF0E6B66)
    val TealSoft = Color(0xFFE3F0EE)
    val Saffron = Color(0xFFD9731F)
    val Ink = Color(0xFF1B2421)
    val Muted = Color(0xFF5B6661)
    val Ground = Color(0xFFF4F6F2)
    val Line = Color(0xFFD8DDD6)
}

private val LightColors = lightColorScheme(
    primary = TravelColors.Teal,
    onPrimary = Color.White,
    primaryContainer = TravelColors.TealSoft,
    onPrimaryContainer = Color(0xFF0B5A56),
    secondary = TravelColors.Saffron,
    onSecondary = Color.White,
    background = Color.White,
    onBackground = TravelColors.Ink,
    surface = Color.White,
    onSurface = TravelColors.Ink,
    surfaceVariant = TravelColors.Ground,
    onSurfaceVariant = TravelColors.Muted,
    outline = TravelColors.Line,
)

@Composable
fun TravelTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightColors, content = content)
}

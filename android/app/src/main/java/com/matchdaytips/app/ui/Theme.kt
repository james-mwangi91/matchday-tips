package com.matchdaytips.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Brand = Color(0xFF19C37D)
val Win = Color(0xFF19C37D)
val Loss = Color(0xFFE5484D)
val Gold = Color(0xFFF5B941)
val Muted = Color(0xFF8DA399)

private val Colors = darkColorScheme(
    primary = Brand,
    onPrimary = Color(0xFF00170C),
    secondary = Gold,
    background = Color(0xFF0B1410),
    onBackground = Color(0xFFE8F1EC),
    surface = Color(0xFF13201A),
    onSurface = Color(0xFFE8F1EC),
    surfaceVariant = Color(0xFF1B2B23),
    onSurfaceVariant = Muted,
    outline = Color(0xFF2A3D33),
    error = Loss,
)

@Composable
fun MatchdayTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}

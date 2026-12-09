package com.harumusic.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val HaruMusicColors = darkColorScheme(
    primary = Color(0xFF55A8FF),
    secondary = Color(0xFF1876D2),
    background = Color(0xFF080808),
    surface = Color(0xFF171717),
    surfaceVariant = Color(0xFF1B2736),
    onPrimary = Color.White,
    onBackground = Color(0xFFFFFFFF),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFFA0A0A0),
    outline = Color(0xFF304050)
)

@Composable
fun HaruMusicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HaruMusicColors,
        content = content
    )
}

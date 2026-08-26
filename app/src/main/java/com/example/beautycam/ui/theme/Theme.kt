package com.example.beautycam.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFFE0527E),
    onPrimary = Color.White,
    secondary = Color(0xFF7B61FF),
    background = Color(0xFFF7F7F9),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF1F1F4),
    onSurface = Color(0xFF1A1A1A),
    onSurfaceVariant = Color(0xFF6B6B6B)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF27EA4),
    onPrimary = Color.White,
    secondary = Color(0xFF9B8CFF),
    background = Color(0xFF141218),
    surface = Color(0xFF1E1B24),
    surfaceVariant = Color(0xFF2A2630),
    onSurface = Color(0xFFEDEBF0),
    onSurfaceVariant = Color(0xFFB0AAB8)
)

@Composable
fun BeautyCamTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}

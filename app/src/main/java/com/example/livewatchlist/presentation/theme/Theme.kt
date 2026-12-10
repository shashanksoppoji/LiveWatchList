package com.example.livewatchlist.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object MarketColors {
    val Up = Color(0xFF0ECB81)
    val Down = Color(0xFFF6465D)
    val Neutral = Color(0xFF848E9C)
    val Warning = Color(0xFFF0B90B)
}

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF0B90B),
    onPrimary = Color(0xFF1E2329),
    background = Color(0xFF0B0E11),
    onBackground = Color(0xFFEAECEF),
    surface = Color(0xFF0B0E11),
    onSurface = Color(0xFFEAECEF),
    surfaceVariant = Color(0xFF1E2329),
    onSurfaceVariant = Color(0xFF848E9C),
    surfaceContainer = Color(0xFF161A1E),
    outlineVariant = Color(0xFF2B3139),
)

@Composable
fun LiveWatchlistTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, content = content)
}

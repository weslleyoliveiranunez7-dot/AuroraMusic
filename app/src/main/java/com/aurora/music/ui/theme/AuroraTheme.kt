package com.aurora.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Paleta estilo Spotify: fundo quase preto, cartões cinza escuro, verde como única cor de destaque. */
object Sp {
    val Bg = Color(0xFF121212)
    val Card = Color(0xFF1E1E1E)
    val Chip = Color(0xFF2A2A2A)
    val Green = Color(0xFF1DB954)
    val Dim = Color(0xFFB3B3B3)
}

private val AuroraColors = darkColorScheme(
    primary = Sp.Green,
    onPrimary = Color.Black,
    background = Sp.Bg,
    surface = Sp.Card,
    surfaceContainer = Sp.Card,
    surfaceContainerHigh = Sp.Chip,
    onBackground = Color.White,
    onSurface = Color.White,
)

@Composable
fun AuroraTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AuroraColors, content = content)
}

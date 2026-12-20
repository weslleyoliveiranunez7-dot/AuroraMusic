package com.aurora.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AuroraColors = darkColorScheme(
    primary = Color(0xFFB794FF),
    onPrimary = Color(0xFF12082B),
    background = Color(0xFF07070D),
    surface = Color(0xFF0E0E18),
    onBackground = Color.White,
    onSurface = Color.White,
)

@Composable
fun AuroraTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AuroraColors, content = content)
}

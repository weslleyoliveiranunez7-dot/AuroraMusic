package com.aurora.music.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

// Efeitos de "vidro líquido", inspirados na biblioteca web glisse (MIT, Kelvin Zhang).

/** Encolhe ao toque e volta com efeito de mola. */
@Composable
fun Modifier.aperto(toque: MutableInteractionSource): Modifier {
    val apertado by toque.collectIsPressedAsState()
    val escala by animateFloatAsState(if (apertado) .93f else 1f, spring(dampingRatio = .4f, stiffness = 500f), label = "aperto")
    return graphicsLayer { scaleX = escala; scaleY = escala }
}

/** Borda com reflexo de luz em cima e embaixo. */
fun Modifier.borda(forma: Shape): Modifier = border(
    1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .65f), Color.White.copy(alpha = .05f), Color.White.copy(alpha = .35f))), forma,
)

/** Fundo translúcido com brilho. */
fun Modifier.vidro(forma: Shape): Modifier =
    background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .30f), Color.White.copy(alpha = .10f))), forma).borda(forma)

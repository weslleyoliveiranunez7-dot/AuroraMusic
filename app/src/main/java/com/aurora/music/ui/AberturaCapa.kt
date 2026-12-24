package com.aurora.music.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView

/** Guarda onde a capa estava na tela, para os detalhes crescerem a partir dela. */
class LugarDaCapa {
    private var centro: Offset? = null
    val medir: Modifier = Modifier.onGloballyPositioned { centro = it.boundsInWindow().center }
    fun marcar() { AberturaCapa.origem = centro }
}

object AberturaCapa {
    var origem: Offset? = null
}

/** A tela abre crescendo a partir da capa tocada (ou do meio). Parada no modo leve ou com animações reduzidas. */
@Composable
fun aberturaDaCapa(): Modifier {
    val view = LocalView.current
    val origem = remember {
        val o = AberturaCapa.origem
        AberturaCapa.origem = null
        o
    }
    val passo = remember { Animatable(if (Movimento.parado) 1f else 0f) }
    LaunchedEffect(Unit) { passo.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }
    return Modifier.graphicsLayer {
        val v = passo.value
        if (v < 1f) {
            val tela = view.rootView
            if (origem != null && tela.width > 0 && tela.height > 0) {
                transformOrigin = TransformOrigin((origem.x / tela.width).coerceIn(0f, 1f), (origem.y / tela.height).coerceIn(0f, 1f))
            }
            scaleX = .35f + .65f * v
            scaleY = .35f + .65f * v
            alpha = v
        }
    }
}

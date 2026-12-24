package com.aurora.music.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Abertura do app: o mesmo urso em prata dos filmes, um pouco mais rápido. */
@Composable
fun Intro() {
    var done by rememberSaveable { mutableStateOf(false) }
    if (done || Movimento.parado) return
    val tempo = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        tempo.animateTo(3.8f, tween(2700, easing = LinearEasing))
        fade.animateTo(0f, tween(400))
        done = true
    }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }.background(Color.Black).clickable { done = true }) {
        Vinheta(false, tempo.value)
        Text("Toque para pular ›", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp))
    }
}

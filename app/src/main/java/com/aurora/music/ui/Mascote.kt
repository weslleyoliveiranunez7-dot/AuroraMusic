package com.aurora.music.ui

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.R
import kotlinx.coroutines.delay

/** Mascote em pixel art. Cada humor é uma lista de quadros. */
enum class Humor(val quadros: List<Int>, val ms: Long) {
    PARADO(listOf(R.drawable.panda_idle_0, R.drawable.panda_idle_1, R.drawable.panda_idle_2, R.drawable.panda_idle_3), 900),
    CARREGANDO(listOf(R.drawable.panda_walk_0, R.drawable.panda_walk_1, R.drawable.panda_walk_2, R.drawable.panda_walk_3), 160),
    DANCANDO(listOf(R.drawable.panda_dance_0, R.drawable.panda_dance_1, R.drawable.panda_dance_2), 380),
    DORMINDO(listOf(R.drawable.panda_sleep_0), 1000),
    CHORANDO(listOf(R.drawable.panda_cry_0), 1000),
    ASSUSTADO(listOf(R.drawable.panda_oops_0), 1000),
    AMOR(listOf(R.drawable.panda_love_0), 1000),
}

@Composable
fun Mascote(humor: Humor, tamanho: Dp = 72.dp, modifier: Modifier = Modifier) {
    var passo by remember(humor) { mutableIntStateOf(0) }
    if (humor.quadros.size > 1 && !com.aurora.music.Leve.on) LaunchedEffect(humor) {
        while (true) { delay(humor.ms); passo++ }
    }
    // sem suavização, para os pixels ficarem nítidos
    val natal = remember { java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) == java.util.Calendar.DECEMBER }
    Box(modifier.size(tamanho)) {
        Image(
            ImageBitmap.imageResource(humor.quadros[passo % humor.quadros.size]), "Mascote Panda",
            Modifier.fillMaxSize(), filterQuality = FilterQuality.None,
        )
        if (natal && humor != Humor.DORMINDO) Image(
            ImageBitmap.imageResource(R.drawable.panda_gorro), null, Modifier.fillMaxSize(), filterQuality = FilterQuality.None,
        )
    }
}

/** Mascote com uma frase curta, para carregamento, lista vazia e erro. */
@Composable
fun MascoteAviso(humor: Humor, texto: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Mascote(humor, 80.dp)
        Text(texto, color = Color.LightGray, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

/** Blocos cinzas piscando no lugar do conteúdo que ainda não chegou. */
@Composable
fun Esqueleto(linhas: Int = 3) {
    val brilho by rememberInfiniteTransition(label = "esqueleto").animateFloat(
        .06f, .18f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "brilho",
    )
    val cor = Color.White.copy(alpha = if (com.aurora.music.Leve.on) .1f else brilho)
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(linhas) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(96.dp, 56.dp).clip(RoundedCornerShape(8.dp)).background(cor))
                Box(Modifier.padding(top = 18.dp).weight(1f).height(16.dp).clip(RoundedCornerShape(4.dp)).background(cor))
            }
        }
    }
}

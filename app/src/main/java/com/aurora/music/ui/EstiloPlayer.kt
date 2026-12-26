package com.aurora.music.ui

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.playback.ExtraSettings

val ESTILOS = listOf("Capa", "Vinil", "Fita", "Halo")

/** Nome, velocidade e tom. */
private val REMIX = listOf(
    Triple("Original", 1f, 1f), Triple("Slowed", .85f, .9f),
    Triple("Nightcore", 1.25f, 1.2f), Triple("Vaporwave", .75f, .8f),
)

object EstiloPlayer {
    var atual by mutableStateOf("Capa")
        private set
    fun init(c: Context) { atual = c.getSharedPreferences("player", 0).getString("estilo", "Capa") ?: "Capa" }
    fun escolher(c: Context, e: String) {
        atual = e
        c.getSharedPreferences("player", 0).edit().putString("estilo", e).apply()
    }
}

@Composable
private fun ChipPlayer(nome: String, ativo: Boolean, onClick: () -> Unit) {
    Text(
        nome, color = if (ativo) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.tvFocus().clip(CircleShape).background(if (ativo) Color.White else Color.White.copy(alpha = .14f))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp),
    )
}

/** Duas fileiras de atalhos: visual do player e modo de remix. */
@Composable
fun AtalhosPlayer() {
    val c = LocalContext.current
    remember { EstiloPlayer.init(c) }
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ESTILOS.forEach { e -> ChipPlayer(e, EstiloPlayer.atual == e) { EstiloPlayer.escolher(c, e) } }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            REMIX.forEach { (nome, v, tom) ->
                ChipPlayer(nome, ExtraSettings.speed == v && ExtraSettings.pitch == tom) { ExtraSettings.setSpeed(v); ExtraSettings.setPitch(tom) }
            }
        }
    }
}

/** Vinil, fita ou halo no lugar da capa simples. */
@Composable
fun ArteEstilizada(img: ImageBitmap?, tocando: Boolean, cor: Color) {
    val estilo = EstiloPlayer.atual
    val angulo = remember { Animatable(0f) }
    val gira = tocando && !Movimento.parado && !com.aurora.music.Leve.on
    LaunchedEffect(gira) {
        while (gira) {
            angulo.animateTo(angulo.value + 360f, tween(4_000, easing = LinearEasing))
            angulo.snapTo(angulo.value % 360f)
        }
    }
    val foto: @Composable (Modifier) -> Unit = { m ->
        if (img != null) Image(img, "Capa do álbum", m, contentScale = ContentScale.Crop) else Box(m.background(cor))
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (estilo) {
            "Vinil" -> Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = angulo.value }, contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Color(0xFF0C0C0C))
                    for (n in 0..7) drawCircle(Color.White.copy(alpha = .07f), size.minDimension * (.48f - n * .022f), style = Stroke(1.dp.toPx()))
                }
                foto(Modifier.fillMaxSize(.56f).clip(CircleShape))
                Box(Modifier.size(14.dp).clip(CircleShape).background(Color.Black))
            }
            "Fita" -> Box(Modifier.fillMaxWidth().aspectRatio(1.55f).clip(RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
                foto(Modifier.fillMaxSize())
                Canvas(Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    drawRect(Color.Black.copy(alpha = .35f))
                    drawRoundRect(Color(0xE6121212), Offset(w * .12f, h * .3f), Size(w * .76f, h * .4f), CornerRadius(h * .2f))
                    listOf(.3f, .7f).forEach { x ->
                        val centro = Offset(w * x, h * .5f)
                        drawCircle(Color.White, h * .13f, centro)
                        drawCircle(Color.Black, h * .06f, centro)
                        rotate(angulo.value, centro) {
                            for (n in 0..2) rotate(n * 60f, centro) {
                                drawLine(Color.White, centro - Offset(h * .08f, 0f), centro + Offset(h * .08f, 0f), 4.dp.toPx())
                            }
                        }
                    }
                }
            }
            else -> { // Halo
                Canvas(Modifier.fillMaxSize()) {
                    val pulso = if (gira) kotlin.math.sin(Math.toRadians(angulo.value * 4.0)).toFloat() * .012f else 0f
                    listOf(.50f to .10f, .45f to .20f, .40f to .40f).forEach { (r, a) ->
                        drawCircle(cor.copy(alpha = a), size.minDimension * (r + pulso))
                    }
                }
                foto(Modifier.fillMaxSize(.68f).clip(CircleShape))
            }
        }
    }
}

package com.aurora.music.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.Normalizer
import kotlin.math.sin

class AvisoLive(val texto: String, val cor: Color)
class Coracao(val lado: Int, val inicio: Float, val x: Float)

val FUNDO_DISPUTA = Brush.verticalGradient(listOf(Color(0xFF2A0710), Color(0xFF141414), Color.Black))

private fun limpo(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]+"), " ").trim()

/** Aceita "1", "111", "1️⃣", "time 2", "vai 2" ou um pedaço do nome da música ("bohemian"). */
fun ladoComentario(texto: String, a: String?, b: String?): Int? {
    val t = limpo(texto)
    val numero = t.removePrefix("time ").removePrefix("vai ").replace(" ", "")
    if (numero.isNotEmpty() && numero.all { it == '1' }) return 0
    if (numero.isNotEmpty() && numero.all { it == '2' }) return 1
    if (t.length < 4) return null
    fun cita(m: String?) = m != null && " ${limpo(m)} ".contains(" $t ")
    val um = cita(a)
    return if (um == cita(b)) null else if (um) 0 else 1
}

@Composable
fun BarraCabo(a: Int, b: Int, corA: Color, corB: Color) {
    val va = a.coerceAtLeast(0)
    val vb = b.coerceAtLeast(0)
    val parte by animateFloatAsState(if (va + vb == 0) .5f else va.toFloat() / (va + vb), label = "cabo")
    Canvas(Modifier.fillMaxWidth().padding(top = 8.dp).height(12.dp).clip(RoundedCornerShape(6.dp))) {
        drawRect(corB)
        drawRect(corA, size = Size(size.width * parte, size.height))
        drawRect(Color.White, Offset(size.width * parte - 3f, 0f), Size(6f, size.height))
    }
}

@Composable
fun Chamada(t: Float) {
    Text(
        "Comente 1 ou 2 · !musica nome · 🎁 poderes", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 8.dp).graphicsLayer { val s = 1f + .03f * sin(t * 4f); scaleX = s; scaleY = s }
            .clip(RoundedCornerShape(20.dp)).background(Color(0xFFE50914)).padding(horizontal = 14.dp, vertical = 6.dp),
    )
}

@Composable
fun BoxScope.Feed(avisos: List<AvisoLive>) {
    Column(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 64.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        avisos.forEach {
            Text(
                it.texto, color = Color.White, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xCC000000))
                    .drawBehind { drawRect(it.cor, size = Size(4.dp.toPx(), size.height)) }.padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
}

/** Corações subindo pelo lado do time que recebeu a curtida. */
@Composable
fun Coracoes(lista: List<Coracao>, t: Float, corA: Color, corB: Color) {
    Canvas(Modifier.fillMaxSize()) {
        val pincel = android.graphics.Paint().apply { isAntiAlias = true; textSize = 30.sp.toPx() }
        lista.forEach {
            val p = (t - it.inicio) / 2f
            if (p !in 0f..1f) return@forEach
            val cor = if (it.lado == 0) corA else corB
            pincel.color = android.graphics.Color.argb(((1 - p) * 255).toInt(), (cor.red * 255).toInt(), (cor.green * 255).toInt(), (cor.blue * 255).toInt())
            val x = size.width * (it.lado * .5f + .06f + it.x * .34f) + sin(p * 9f + it.x * 6f) * 20f
            drawContext.canvas.nativeCanvas.drawText("♥", x, size.height * (.95f - .6f * p), pincel)
        }
    }
}

@Composable
fun Confete(t: Float) {
    val cores = listOf(Color(0xFFE50914), Color(0xFFFFCB2B), Color(0xFF22C7F0), Color(0xFFFF3D7F), Color.White)
    Canvas(Modifier.fillMaxSize()) {
        repeat(70) { i ->
            val y = ((t * (.18f + (i % 5) * .04f) + i * .137f) % 1f) * size.height
            val x = ((i * .618f) % 1f) * size.width + sin(t * 3f + i) * 24f
            drawRect(cores[i % cores.size], Offset(x, y), Size(12f, 18f * (.3f + .7f * kotlin.math.abs(sin(t * 6f + i)))))
        }
    }
}

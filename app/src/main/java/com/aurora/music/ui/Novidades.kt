package com.aurora.music.ui

// Novidades da v19 num arquivo só: vinheta antes dos filmes, telas estilo streaming e controles do player.

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Share
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.aurora.music.R
import com.aurora.music.ui.addons.*
import com.aurora.music.ui.addons.Poster
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import androidx.compose.runtime.mutableStateListOf
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// ===== CENA-INICIO (Kotlin puro: desenho e som da vinheta, sem Android) =====

/** O mínimo que a cena precisa para ser desenhada. Cores em ARGB. */
interface Pincel {
    fun elipse(cx: Float, cy: Float, rx: Float, ry: Float, cor: Long)
    fun ret(x: Float, y: Float, w: Float, h: Float, raio: Float, cor: Long)
    fun linha(x1: Float, y1: Float, x2: Float, y2: Float, esp: Float, cor: Long)
    fun poli(p: FloatArray, cor: Long)
    fun brilho(cx: Float, cy: Float, r: Float, cor: Long)
    fun texto(s: String, cx: Float, base: Float, tam: Float, cor: Long)
    fun largura(s: String, tam: Float): Float
    fun salva()
    fun move(dx: Float, dy: Float)
    fun gira(graus: Float)
    fun escala(sx: Float, sy: Float)
    fun volta()
}

/** Ursinho panda chega, leva um choque, acende a lâmpada, leva a escada embora e aparece PANDA PLAY. Palco 1600 x 900. */
object Cena {
    const val DURACAO = 11.5f
    private const val CHAO = 780f
    private const val PRETO = 0xFF17171BL
    private const val BRANCO = 0xFFF4F1EAL

    private fun trecho(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
    private fun suave(v: Float) = v * v * (3 - 2 * v)
    private fun mistura(a: Float, b: Float, v: Float) = a + (b - a) * v
    private fun onda(v: Float) = kotlin.math.sin(v)
    private fun alfa(cor: Long, a: Float) = (cor and 0x00FFFFFFL) or ((255 * a.coerceIn(0f, 1f)).toLong() shl 24)
    private fun cor(a: Long, b: Long, v: Float): Long {
        var r = 0L
        for (s in intArrayOf(24, 16, 8, 0)) {
            val x = (a shr s) and 255
            val y = (b shr s) and 255
            r = r or ((x + ((y - x) * v).toLong()).coerceIn(0, 255) shl s)
        }
        return r
    }

    private enum class Olho { NORMAL, FELIZ, CHOQUE, TONTO }

    fun desenhar(p: Pincel, t: Float) {
        // luz: 0 apagada, 1 acesa (pisca durante o choque e ao ligar)
        val choque = t >= 5.1f && t < 6.15f
        val pisca = choque && ((t * 14).toInt() % 3 == 0)
        var luz = suave(trecho(t, 6.15f, 6.45f))
        if (t > 6.2f && t < 6.32f) luz = 0.15f
        if (pisca) luz = 0.7f

        cenario(p, t, luz)

        // escada parada embaixo da lâmpada até o ursinho pegar
        if (t < 7.5f) {
            p.salva(); p.move(800f, CHAO); if (choque) p.gira(onda(t * 90) * 1.5f); escada(p); p.volta()
        }

        lampada(p, t, luz, choque)
        urso(p, t, choque, pisca)

        if (choque) raios(p, t)
        if (pisca) p.ret(-2000f, -1000f, 5600f, 2900f, 0f, 0x55FFFFFFL)

        titulo(p, t)

        val preto = maxOf(1f - trecho(t, 0f, 0.5f), trecho(t, DURACAO - 0.5f, DURACAO))
        if (preto > 0f) p.ret(-2000f, -1000f, 5600f, 2900f, 0f, alfa(0xFF000000L, preto))
    }

    private fun cenario(p: Pincel, t: Float, luz: Float) {
        p.ret(-2000f, -1000f, 5600f, 2900f, 0f, cor(0xFF0A0B12L, 0xFF2B1B1CL, luz))
        p.ret(-2000f, CHAO, 5600f, 1000f, 0f, cor(0xFF06070BL, 0xFF3B2418L, luz))
        p.linha(-2000f, CHAO, 3600f, CHAO, 4f, cor(0xFF171A26L, 0xFF6B4228L, luz))
        // janela com lua, para o escuro não ficar chapado
        val moldura = cor(0xFF1C2033L, 0xFF5A3A28L, luz)
        p.ret(190f, 170f, 250f, 270f, 12f, moldura)
        p.ret(202f, 182f, 226f, 246f, 6f, 0xFF111A3AL)
        p.elipse(375f, 235f, 30f, 30f, 0xFFDCE3FFL)
        p.elipse(362f, 227f, 27f, 27f, 0xFF111A3AL)
        for ((x, y) in listOf(240f to 220f, 290f to 300f, 390f to 350f, 250f to 385f, 330f to 205f))
            p.elipse(x, y, 3f, 3f, alfa(0xFFFFFFFFL, 0.45f + 0.4f * onda(t * 3 + x)))
        p.linha(315f, 182f, 315f, 428f, 10f, moldura)
        p.linha(202f, 305f, 428f, 305f, 10f, moldura)
        if (luz > 0f) {
            p.brilho(800f, 270f, 900f, alfa(0xFFFFC65CL, 0.42f * luz))
            p.poli(floatArrayOf(765f, 270f, 835f, 270f, 1180f, CHAO, 420f, CHAO), alfa(0xFFFFD27AL, 0.09f * luz))
            p.elipse(800f, CHAO + 8, 380f, 34f, alfa(0xFFFFC65CL, 0.16f * luz))
        }
    }

    private fun lampada(p: Pincel, t: Float, luz: Float, choque: Boolean) {
        p.salva()
        p.move(800f, -40f)
        // balança quando ele mexe
        val mexe = if (t in 4.0f..5.1f) onda(t * 16) * 2.6f else if (choque) onda(t * 60) * 5f
        else if (t in 6.15f..8.0f) onda((t - 6.15f) * 7) * 4f * (1 - trecho(t, 6.15f, 8.0f)) else 0f
        p.gira(mexe)
        p.linha(0f, 0f, 0f, 242f, 7f, 0xFF3A3A44L)
        p.ret(-27f, 232f, 54f, 40f, 7f, 0xFF8D8F99L)
        p.linha(-27f, 245f, 27f, 249f, 3f, 0xFF55575FL)
        p.linha(-27f, 258f, 27f, 262f, 3f, 0xFF55575FL)
        if (luz > 0f) p.brilho(0f, 320f, 170f, alfa(0xFFFFE9A8L, 0.9f * luz))
        p.elipse(0f, 318f, 48f, 52f, cor(0xFF3C4150L, 0xFFFFF1B0L, luz))
        p.elipse(0f, 277f, 25f, 15f, cor(0xFF3C4150L, 0xFFFFF1B0L, luz))
        val fio = cor(0xFF747B8CL, 0xFFFF8A00L, luz)
        p.linha(-12f, 275f, -16f, 312f, 3f, fio); p.linha(12f, 275f, 16f, 312f, 3f, fio)
        p.linha(-16f, 312f, -6f, 302f, 3f, fio); p.linha(-6f, 302f, 4f, 314f, 3f, fio); p.linha(4f, 314f, 16f, 312f, 3f, fio)
        p.elipse(-20f, 298f, 7f, 15f, 0x66FFFFFFL)
        p.volta()
    }

    /** Escada de abrir, desenhada a partir do meio da base. */
    private fun escada(p: Pincel) {
        val claro = 0xFFD98E3CL
        val escuro = 0xFF8F5520L
        p.linha(30f, -300f, 115f, 0f, 16f, escuro)
        p.linha(-30f, -300f, 40f, 0f, 14f, escuro)
        p.linha(-105f, 0f, -35f, -300f, 18f, claro)
        p.linha(-20f, 0f, 30f, -300f, 18f, claro)
        for (i in 1..4) {
            val v = i / 5f
            p.linha(mistura(-105f, -35f, v), -300f * v, mistura(-20f, 30f, v), -300f * v, 13f, claro)
        }
        p.ret(-48f, -316f, 96f, 22f, 6f, claro)
    }

    private fun urso(p: Pincel, t: Float, choque: Boolean, esqueleto: Boolean) {
        var x: Float
        var y = CHAO
        var passo = 0f
        var andando = false
        var olho = Olho.NORMAL
        var maoE = floatArrayOf(-82f, -70f)
        var maoD = floatArrayOf(82f, -70f)
        var carregando = 0f
        var lado = 0f // para onde ele olha

        when {
            t < 0.8f -> return
            t < 2.6f -> { val v = trecho(t, 0.8f, 2.6f); x = mistura(-140f, 690f, v); passo = t * 11; andando = true; lado = 1f }
            t < 4.0f -> { // sobe a escada
                val v = trecho(t, 2.6f, 3.9f)
                x = mistura(690f, 742f, v); y = mistura(CHAO, 590f, v)
                val s = onda(v * 18)
                maoE = floatArrayOf(-55f, -150f - 45f * s); maoD = floatArrayOf(62f, -150f + 45f * s)
                passo = v * 18; andando = v < 1f
            }
            t < 5.1f -> { // estica o braço e mexe na lâmpada
                x = 742f; y = 590f
                val v = suave(trecho(t, 4.0f, 4.4f))
                val mex = if (t > 4.4f) onda(t * 22) * 9 else 0f
                maoD = floatArrayOf(mistura(82f, 56f, v) + mex, mistura(-70f, -262f, v) + mex * .4f)
                maoE = floatArrayOf(-70f, -95f); lado = 1f
            }
            t < 6.15f -> { x = 742f + onda(t * 97) * 9; y = 590f + onda(t * 83) * 6; olho = Olho.CHOQUE; maoD = floatArrayOf(56f, -262f); maoE = floatArrayOf(-108f, -170f) }
            t < 6.7f -> { x = 742f; y = 590f; olho = Olho.TONTO; maoD = floatArrayOf(80f, -90f) }
            t < 7.5f -> { // desce feliz
                val v = suave(trecho(t, 6.7f, 7.45f))
                x = mistura(742f, 690f, v); y = mistura(590f, CHAO, v); olho = Olho.FELIZ; passo = v * 14; andando = v < 1f
                maoE = floatArrayOf(-55f, -140f); maoD = floatArrayOf(60f, -150f)
            }
            t < 8.1f -> { // pega a escada
                val v = suave(trecho(t, 7.5f, 8.05f))
                x = mistura(690f, 790f, v); olho = Olho.FELIZ; carregando = v; lado = v
                maoE = floatArrayOf(-70f, mistura(-70f, -100f, v)); maoD = floatArrayOf(70f, mistura(-70f, -100f, v))
            }
            else -> {
                val v = trecho(t, 8.1f, 9.9f)
                if (v >= 1f) return
                x = mistura(790f, 2150f, v * v * 0.4f + v * 0.6f); passo = t * 12; andando = true; olho = Olho.FELIZ; carregando = 1f; lado = 1f
                maoE = floatArrayOf(-70f, -100f); maoD = floatArrayOf(70f, -100f)
            }
        }
        val pulo = if (andando) kotlin.math.abs(onda(passo)) * 9 else onda(t * 3) * 2

        p.elipse(x, if (t in 2.6f..7.45f) CHAO + 4 else y + 4, 80f, 13f, 0x55000000L)
        p.salva()
        p.move(x, y - pulo)

        val corpo = if (esqueleto) 0xFF05070FL else PRETO
        val pelo = if (esqueleto) 0xFF05070FL else BRANCO
        // pernas
        val abre = if (andando) onda(passo) * 30 else 0f
        for (s in intArrayOf(-1, 1)) {
            val pe = 34f * s + abre * s
            val alto = if (andando) maxOf(0f, onda(passo) * s) * 22 else 0f
            p.linha(26f * s, -60f, pe, -14f - alto, 38f, corpo)
            p.elipse(pe + 8 * lado, -11f - alto, 26f, 14f, corpo)
        }
        p.elipse(-58f, -66f, 17f, 17f, pelo) // rabinho
        p.elipse(0f, -90f, 66f, 68f, pelo)
        p.ret(-62f, -130f, 124f, 38f, 19f, corpo) // faixa dos braços

        // cabeça
        val cy = -190f
        for (s in intArrayOf(-1, 1)) {
            p.elipse(52f * s, cy - 54, 27f, 27f, corpo)
            p.elipse(52f * s, cy - 52, 13f, 13f, if (esqueleto) corpo else 0xFF3B3B44L)
        }
        if (choque && !esqueleto) for (i in 0 until 16) { // pelo arrepiado
            val a = i / 16f * 6.2832f + t * 3
            val c = kotlin.math.cos(a); val s = onda(a)
            p.poli(floatArrayOf(c * 64 - s * 12, cy + s * 60 + c * 12, c * 108, cy + s * 100, c * 64 + s * 12, cy + s * 60 - c * 12), BRANCO)
        }
        p.elipse(0f, cy, 74f, 68f, pelo)
        val fx = 10f * lado
        if (esqueleto) {
            val osso = 0xFFE8F6FFL
            p.elipse(0f, cy - 6, 44f, 40f, osso); p.ret(-22f, cy + 22, 44f, 26f, 8f, osso)
            p.elipse(-17f, cy - 4, 12f, 14f, corpo); p.elipse(17f, cy - 4, 12f, 14f, corpo)
            for (i in -1..1) p.linha(10f * i, cy + 30, 10f * i, cy + 46, 3f, corpo)
            p.linha(0f, -128f, 0f, -45f, 11f, osso)
            for (i in 0..3) p.linha(-36f, -118f + i * 20, 36f, -118f + i * 20, 7f, osso)
            p.linha(26f, -55f, 36f, -16f, 9f, osso); p.linha(-26f, -55f, -36f, -16f, 9f, osso)
        } else {
            for (s in intArrayOf(-1, 1)) {
                p.salva(); p.move(29f * s + fx, cy - 6); p.gira(30f * s); p.elipse(0f, 0f, 19f, 26f, corpo); p.volta()
                val ex = 27f * s + fx
                when (olho) {
                    Olho.NORMAL -> {
                        if ((t % 2.4f) < 0.11f) p.linha(ex - 9, cy - 8, ex + 9, cy - 8, 4f, BRANCO)
                        else { p.elipse(ex, cy - 9, 9f, 10f, BRANCO); p.elipse(ex + 3 * lado, cy - 8, 5f, 6f, corpo); p.elipse(ex + 3 * lado + 2, cy - 11, 2f, 2f, BRANCO) }
                    }
                    Olho.FELIZ -> { p.linha(ex - 9, cy - 5, ex, cy - 14, 5f, BRANCO); p.linha(ex, cy - 14, ex + 9, cy - 5, 5f, BRANCO) }
                    Olho.CHOQUE -> { p.elipse(ex, cy - 9, 14f, 15f, BRANCO); p.elipse(ex, cy - 9, 3f, 3f, corpo) }
                    Olho.TONTO -> { p.linha(ex - 8, cy - 16, ex + 8, cy - 1, 4f, BRANCO); p.linha(ex + 8, cy - 16, ex - 8, cy - 1, 4f, BRANCO) }
                }
            }
            p.elipse(fx, cy + 19, 12f, 8f, corpo)
            if (olho == Olho.CHOQUE || (t in 4.0f..5.1f)) p.elipse(fx, cy + 41, 9f, 11f, 0xFF7A2430L)
            else { p.linha(fx - 15, cy + 32, fx, cy + 41, 4f, corpo); p.linha(fx, cy + 41, fx + 15, cy + 32, 4f, corpo) }
            p.elipse(-52f + fx, cy + 24, 11f, 7f, 0x66FF6B81L); p.elipse(52f + fx, cy + 24, 11f, 7f, 0x66FF6B81L)
        }

        // escada carregada de lado, atrás das patas
        if (carregando > 0f) {
            p.salva()
            p.move(mistura(800f - x, 0f, carregando), mistura(pulo, -88f, carregando))
            p.gira(90f * carregando)
            p.move(0f, 158f * carregando)
            escada(p)
            p.volta()
        }

        // braços por último, por cima
        for ((s, mao) in listOf(-1 to maoE, 1 to maoD)) {
            p.linha(52f * s, -115f, mao[0], mao[1], 34f, corpo)
            p.elipse(mao[0], mao[1], 21f, 21f, corpo)
            if (esqueleto) p.linha(48f * s, -115f, mao[0], mao[1], 8f, 0xFFE8F6FFL)
        }
        if (olho == Olho.TONTO) for (i in 0 until 4) {
            val a = t * 9 + i * 1.5708f
            estrela(p, kotlin.math.cos(a) * 92, cy - 82 + onda(a) * 24, 15f, 0xFFFFD84AL)
        }
        if (t in 6.15f..7.3f) for (i in 0 until 5) { // fumacinha
            val v = ((t - 6.15f) * 1.3f + i * 0.2f) % 1f
            p.elipse(-40f + i * 20 + onda(v * 6 + i) * 12, cy - 70 - v * 120, 10 + v * 24, 10 + v * 24, alfa(0xFFBBBBC4L, 0.35f * (1 - v)))
        }
        p.volta()
    }

    private fun estrela(p: Pincel, x: Float, y: Float, r: Float, cor: Long) {
        val q = r * 0.3f
        p.poli(floatArrayOf(x, y - r, x + q, y - q, x + r, y, x + q, y + q, x, y + r, x - q, y + q, x - r, y, x - q, y - q), cor)
    }

    private fun raios(p: Pincel, t: Float) {
        val n = (t * 18).toInt()
        for (i in 0 until 7) {
            val a = i / 7f * 6.2832f + n * 0.7f
            val c = kotlin.math.cos(a); val s = onda(a)
            var px = 800f + c * 60; var py = 278f + s * 60
            for (k in 1..4) {
                val d = 60f + k * 42
                val j = onda((n * 13 + i * 7 + k * 31).toFloat()) * 30
                val nx = 800f + c * d - s * j; val ny = 278f + s * d + c * j
                p.linha(px, py, nx, ny, 13f - k * 2, 0x885AC8FFL)
                p.linha(px, py, nx, ny, 6f - k, 0xFFFFFFFFL)
                px = nx; py = ny
            }
        }
        p.brilho(800f, 278f, 220f, 0xAA9FE0FFL)
        p.texto("BZZZT!", 1060f + onda(t * 70) * 8, 250f, 84f, 0xFFFFE14AL)
    }

    private fun titulo(p: Pincel, t: Float) {
        if (t < 9.0f) return
        p.ret(-2000f, -1000f, 5600f, 2900f, 0f, alfa(0xFF000000L, 0.45f * trecho(t, 9.0f, 9.8f)))
        val letras = "PANDA PLAY"
        val tam = 188f
        val total = p.largura(letras, tam)
        var x = 800f - total / 2
        for ((i, ch) in letras.withIndex()) {
            val w = p.largura(ch.toString(), tam)
            val v = trecho(t, 9.15f + i * 0.07f, 9.5f + i * 0.07f)
            if (v > 0f && ch != ' ') {
                val k = v - 1
                val mola = 1 + 2.7f * k * k * k + 1.7f * k * k // passa um pouco e volta
                val cx = x + w / 2
                p.salva(); p.move(cx, 610f); p.escala(mistura(2.2f, 1f, mola), mistura(2.2f, 1f, mola))
                p.texto(ch.toString(), 5f, 7f, tam, alfa(0xFF000000L, v * .7f))
                p.texto(ch.toString(), 0f, 0f, tam, alfa(if (i < 5) 0xFFE50914L else 0xFFFFFFFFL, v))
                p.volta()
            }
            x += w
        }
        val traco = suave(trecho(t, 9.9f, 10.5f)) * total
        if (traco > 0) p.ret(800f - traco / 2, 650f, traco, 14f, 7f, 0xFFE50914L)
    }

    // ---------------- som, todo sintetizado (nada de arquivo de terceiros) ----------------
    const val TAXA = 22050

    fun som(): ShortArray {
        val buf = FloatArray((DURACAO * TAXA).toInt())
        var semente = 12345
        fun ruido(): Float { semente = semente * 1103515245 + 12345; return ((semente ushr 8) and 0xFFFF) / 32768f - 1f }
        fun tom(ini: Float, dur: Float, f0: Float, f1: Float, vol: Float, chiado: Float = 0f, quadrada: Boolean = false, queda: Float = 4f) {
            val a = (ini * TAXA).toInt()
            val n = (dur * TAXA).toInt()
            var fase = 0.0
            for (i in 0 until n) {
                if (a + i >= buf.size) break
                val v = i / n.toFloat()
                fase += 6.283185307 * (f0 + (f1 - f0) * v) / TAXA
                var s = kotlin.math.sin(fase).toFloat()
                if (quadrada) s = if (s > 0) 1f else -1f
                val env = minOf(1f, i / 90f) * kotlin.math.exp(-queda * v) * minOf(1f, (n - i) / 200f)
                buf[a + i] += (s * (1 - chiado) + ruido() * chiado) * env * vol
            }
        }
        for (i in 0 until 7) tom(0.9f + i * 0.27f, 0.12f, 120f, 60f, 0.35f, 0.25f) // passos
        for (i in 0 until 5) tom(2.65f + i * 0.27f, 0.1f, 320f + i * 40, 200f + i * 40, 0.3f, 0.15f) // degraus
        for (i in 0 until 4) tom(4.4f + i * 0.17f, 0.11f, 900f, 1500f, 0.16f, queda = 1f) // rosqueando
        tom(5.1f, 1.05f, 98f, 130f, 0.3f, 0.55f, true, 0.4f) // choque
        for (i in 0 until 12) tom(5.12f + i * 0.085f, 0.05f, 1800f - i * 60, 300f, 0.25f, 0.6f, true)
        tom(6.15f, 0.06f, 2000f, 500f, 0.35f, 0.5f) // clique
        tom(6.32f, 1.1f, 1318f, 1318f, 0.22f); tom(6.32f, 1.1f, 1976f, 1976f, 0.12f) // acendeu
        for (i in 0 until 3) tom(6.75f + i * 0.24f, 0.1f, 440f - i * 70, 260f - i * 40, 0.28f, 0.15f)
        tom(7.6f, 0.3f, 700f, 640f, 0.2f, 0.45f, queda = 7f) // escada
        for (i in 0 until 6) tom(8.2f + i * 0.23f, 0.11f, 120f, 60f, 0.32f * (1 - i * 0.12f), 0.25f)
        // tema final: grave + acorde subindo
        tom(9.2f, 2.3f, 73.4f, 73.4f, 0.42f, queda = 2.5f)
        listOf(293.7f, 370f, 440f, 587.3f, 880f).forEachIndexed { i, f ->
            tom(9.25f + i * 0.11f, 2.2f - i * 0.11f, f, f, 0.14f, queda = 2.8f)
            tom(9.25f + i * 0.11f, 1.4f, f * 2, f * 2, 0.04f)
        }
        return ShortArray(buf.size) { (buf[it].coerceIn(-1f, 1f) * 30000).toInt().toShort() }
    }
}
// ===== CENA-FIM =====

// ================================================================ preferências

/** Vinheta ligada, curtidas e buscas recentes, por perfil. */
object Gostos {
    private var prefs: SharedPreferences? = null
    private var dono = ""
    var vinheta by mutableStateOf(true)
        private set
    var curtidos by mutableStateOf<Set<String>>(emptySet())
        private set
    var ultimo by mutableStateOf<Meta?>(null) // último curtido, para "Porque você curtiu"
        private set
    var buscas by mutableStateOf<List<String>>(emptyList())
        private set

    fun init(context: Context) {
        val arquivo = Profiles.name("gostos")
        if (prefs != null && dono == arquivo) return
        val p = context.applicationContext.getSharedPreferences(arquivo, Context.MODE_PRIVATE)
        prefs = p; dono = arquivo
        vinheta = p.getBoolean("vinheta", true)
        curtidos = p.getStringSet("curtidos", emptySet()).orEmpty().toSet()
        ultimo = runCatching {
            val j = JSONObject(p.getString("ultimo", "") ?: "")
            Meta(j.getString("id"), j.getString("type"), j.getString("name"), j.optString("poster"))
        }.getOrNull()
        buscas = runCatching { JSONArray(p.getString("buscas", "[]")).let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrDefault(emptyList())
    }

    fun ligarVinheta(v: Boolean) { vinheta = v; prefs?.edit()?.putBoolean("vinheta", v)?.apply() }

    fun curtir(m: Meta) {
        val tirou = m.id in curtidos
        curtidos = if (tirou) curtidos - m.id else curtidos + m.id
        if (!tirou) ultimo = m else if (ultimo?.id == m.id) ultimo = null
        val j = ultimo?.let { JSONObject().put("id", it.id).put("type", it.type).put("name", it.name).put("poster", it.poster).toString() }.orEmpty()
        prefs?.edit()?.putStringSet("curtidos", curtidos)?.putString("ultimo", j)?.apply()
    }

    fun buscou(q: String) {
        if (q.length < 3) return
        // "bat", "batm", "batman" viram uma entrada só
        buscas = (listOf(q) + buscas.filter { !q.startsWith(it, true) && !it.equals(q, true) }).take(8)
        prefs?.edit()?.putString("buscas", JSONArray(buscas).toString())?.apply()
    }

    fun limparBuscas() { buscas = emptyList(); prefs?.edit()?.remove("buscas")?.apply() }
}

// ================================================================ vinheta

private class PincelAndroid(private val fonte: android.graphics.Typeface?) : Pincel {
    lateinit var c: android.graphics.Canvas
    private val tinta = Paint(Paint.ANTI_ALIAS_FLAG)
    private val caminho = android.graphics.Path()

    private fun cheia(cor: Long) = tinta.apply { reset(); isAntiAlias = true; color = cor.toInt(); style = Paint.Style.FILL }
    private fun letra(tam: Float, cor: Long) = cheia(cor).apply { typeface = fonte; textSize = tam; textAlign = Paint.Align.CENTER }

    override fun elipse(cx: Float, cy: Float, rx: Float, ry: Float, cor: Long) = c.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, cheia(cor))
    override fun ret(x: Float, y: Float, w: Float, h: Float, raio: Float, cor: Long) = c.drawRoundRect(x, y, x + w, y + h, raio, raio, cheia(cor))
    override fun linha(x1: Float, y1: Float, x2: Float, y2: Float, esp: Float, cor: Long) {
        c.drawLine(x1, y1, x2, y2, cheia(cor).apply { style = Paint.Style.STROKE; strokeWidth = esp; strokeCap = Paint.Cap.ROUND })
    }
    override fun poli(p: FloatArray, cor: Long) {
        caminho.reset(); caminho.moveTo(p[0], p[1])
        for (i in 2 until p.size step 2) caminho.lineTo(p[i], p[i + 1])
        caminho.close()
        c.drawPath(caminho, cheia(cor))
    }
    override fun brilho(cx: Float, cy: Float, r: Float, cor: Long) {
        val t = cheia(0xFF000000L).apply { shader = RadialGradient(cx, cy, r, cor.toInt(), (cor and 0x00FFFFFFL).toInt(), Shader.TileMode.CLAMP) }
        c.drawCircle(cx, cy, r, t)
    }
    override fun texto(s: String, cx: Float, base: Float, tam: Float, cor: Long) = c.drawText(s, cx, base, letra(tam, cor))
    override fun largura(s: String, tam: Float) = letra(tam, 0xFF000000L).measureText(s)
    override fun salva() { c.save() }
    override fun move(dx: Float, dy: Float) = c.translate(dx, dy)
    override fun gira(graus: Float) = c.rotate(graus)
    override fun escala(sx: Float, sy: Float) = c.scale(sx, sy)
    override fun volta() = c.restore()
}

/** Toca a vinheta por cima do player e chama [onFim] quando acaba ou quando a pessoa pula. */
@Composable
fun VinhetaFilme(onFim: () -> Unit) {
    val context = LocalContext.current
    val fim by rememberUpdatedState(onFim)
    var t by remember { mutableFloatStateOf(0f) }
    val infantil = remember { ProfileUi.area == "kids" }
    val foco = remember { FocusRequester() }

    var som by remember { mutableStateOf<AudioTrack?>(null) }
    DisposableEffect(Unit) { onDispose { som?.release(); som = null } }
    LaunchedEffect(Unit) {
        val pcm = withContext(Dispatchers.Default) { somDaVinheta(infantil) }
        // sem som (aparelho sem saída de áudio) a animação roda do mesmo jeito
        som = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(VINHETA_TAXA).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size * 2).build()
                .also { it.write(pcm, 0, pcm.size); it.play() }
        }.getOrNull()
        val inicio = withFrameNanos { it }
        while (t < VINHETA_SEGUNDOS) t = withFrameNanos { (it - inicio) / 1e9f }
        fim()
    }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } } // controle da TV já cai no "Pular"

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Vinheta(infantil, t)
        Row(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { Gostos.ligarVinheta(false); fim() }, Modifier.tvFocus(4)) { Text("Não mostrar mais", color = Color.LightGray) }
            OutlinedButton(
                onClick = { fim() }, shape = RoundedCornerShape(4.dp),
                modifier = Modifier.padding(start = 8.dp).focusRequester(foco).tvFocus(4),
            ) { Text("Pular abertura ›", color = Color.White) }
        }
    }
}

// ================================================================ telas estilo streaming

private val CANTO = RoundedCornerShape(4.dp)
private val VERMELHO = Color(0xFFE50914)

@Composable
internal fun TituloFileira(texto: String) =
    androidx.compose.foundation.layout.Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.padding(end = 8.dp).background(Color(0xFFE50914), RoundedCornerShape(2.dp)).padding(horizontal = 2.dp, vertical = 10.dp))
        Text(decifrado(texto), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }

@Composable
internal fun Capsula(texto: String, marcada: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.tvFocus(50).clip(RoundedCornerShape(50)).background(androidx.compose.animation.animateColorAsState(if (marcada) Color.White else Color.Transparent, label = "capsula").value)
            .border(1.dp, Color.White.copy(alpha = .55f), RoundedCornerShape(50)).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
    ) { Text(texto, color = if (marcada) Color.Black else Color.White, fontSize = 13.sp, maxLines = 1) }
}

/** Destaque grande: capa, gêneros e os três botões. Troca sozinho e para quando o controle está nele. */
@Composable
internal fun Destaque(tipo: String, onAbrir: (Meta, Boolean) -> Unit, topo: @Composable () -> Unit) {
    val picks by produceState<List<Pair<Meta, Info?>>>(emptyList(), AddonStore.addons.size, tipo) {
        value = emptyList()
        val quer = tipo.ifEmpty { "movie" }
        val a = AddonStore.addons.firstOrNull { ad -> ad.catalogs.any { !it.needsExtra && it.type == quer } } ?: return@produceState
        val c = a.catalogs.first { !it.needsExtra && it.type == quer }
        val metas = AddonStore.catalog(a, c).filter { it.poster.isNotBlank() }.shuffled().take(6)
        val out = mutableListOf<Pair<Meta, Info?>>()
        for (m in metas) {
            out += m to runCatching { AddonStore.info(m) }.getOrNull()
            value = out.toList()
        }
    }
    var index by remember(tipo) { mutableIntStateOf(0) }
    var parado by remember { mutableStateOf(false) }
    LaunchedEffect(picks.size, parado) {
        while (picks.size > 1 && !parado && !com.aurora.music.Leve.on) { delay(8_000); index++ }
    }
    val tela = androidx.compose.ui.platform.LocalConfiguration.current
    val deitado = tela.screenWidthDp > tela.screenHeightDp
    val altura = if (deitado) (tela.screenHeightDp * .78f).dp else minOf((tela.screenWidthDp * 1.4f).dp, 560.dp)
    Box(Modifier.fillMaxWidth().height(altura)) {
        val p = picks.getOrNull(if (picks.isEmpty()) 0 else index % picks.size)
        if (p != null) {
            val img = remoteImage((if (deitado) p.second?.background.orEmpty() else "").ifBlank { p.first.poster })
            androidx.compose.animation.Crossfade(img, animationSpec = androidx.compose.animation.core.tween(700), label = "destaque") {
                if (it != null) Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = .7f), .2f to Color.Transparent, .5f to Color.Transparent, .82f to Color.Black.copy(alpha = .8f), 1f to Color.Black)))
        if (p == null && AddonStore.addons.isNotEmpty()) Brilhando(Modifier.align(Alignment.BottomCenter).padding(24.dp).size(220.dp, 90.dp))
        topo()
        if (p != null) Column(Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(p.first.name, color = Color.White, fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            val generos = p.second?.genres.orEmpty().split(" · ").take(3).joinToString("  •  ")
            if (generos.isNotBlank()) Text(generos, color = Color(0xFFD2D2D2), fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
            val nota = listOf(p.second?.year.orEmpty(), p.second?.rating.orEmpty().let { if (it.isBlank()) "" else "★ $it" }).filter { it.isNotBlank() }.joinToString("   ")
            if (nota.isNotEmpty()) Text(nota, color = Color(0xFFF5C518), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            if (picks.size > 1) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(picks.size) { n ->
                    val atual = n == index % picks.size
                    Box(Modifier.size(if (atual) 16.dp else 5.dp, 5.dp).clip(CircleShape).background(if (atual) VERMELHO else Color.White.copy(alpha = .4f)))
                }
            }
            Row(
                Modifier.padding(top = 14.dp).onFocusChangedCompat { parado = it },
                horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                val salvo = LibraryStore.saved.any { it.id == p.first.id }
                AcaoIcone(if (salvo) Icons.Rounded.Check else Icons.Rounded.Add, "Minha lista") { LibraryStore.toggle(p.first) }
                Button(
                    onClick = { onAbrir(p.first, true) }, shape = CANTO, modifier = Modifier.tvFocus(4),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                ) {
                    Icon(Icons.Rounded.PlayArrow, null); Text("Assistir", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                AcaoIcone(Icons.Rounded.Info, "Saiba mais") { onAbrir(p.first, false) }
            }
        }
    }
}

private fun Modifier.onFocusChangedCompat(f: (Boolean) -> Unit): Modifier =
    this.then(Modifier.onFocusChanged { f(it.hasFocus) })

@Composable
internal fun AcaoIcone(icone: ImageVector, rotulo: String, cor: Color = Color.White, onClick: () -> Unit) {
    Column(Modifier.tvFocus(6).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icone, rotulo, tint = cor, modifier = Modifier.size(26.dp))
        Text(rotulo, color = Color(0xFFBBBBBB), fontSize = 10.sp, maxLines = 1)
    }
}

/** Fileira "Top 10" com o número grande vazado atrás da capa. */
@Composable
internal fun Top10(tipo: String, onOpen: (Meta) -> Unit) {
    val quer = tipo.ifEmpty { "movie" }
    val list by produceState(emptyList<Meta>(), AddonStore.addons.size, quer) {
        value = emptyList()
        val a = AddonStore.addons.firstOrNull { ad -> ad.catalogs.any { !it.needsExtra && it.type == quer } } ?: return@produceState
        value = AddonStore.catalog(a, a.catalogs.first { !it.needsExtra && it.type == quer }).take(10)
    }
    if (list.size < 5) return
    TituloFileira("Top 10 em ${if (quer == "series") "séries" else "filmes"}")
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        itemsIndexed(list) { i, m ->
            Row(verticalAlignment = Alignment.Bottom) {
                NumeroTop(i + 1)
                Poster(m) { onOpen(m) }
            }
        }
    }
}

@Composable
internal fun NumeroTop(n: Int) {
    val base = TextStyle(fontSize = 96.sp, lineHeight = 96.sp, fontWeight = FontWeight.Black, letterSpacing = (-8).sp)
    Box(Modifier.padding(bottom = 6.dp, end = 2.dp)) {
        Text("$n", color = Color.Black, style = base, maxLines = 1)
        Text("$n", color = Color(0xFF8C8C8C), style = base.copy(drawStyle = Stroke(width = 4f)), maxLines = 1)
    }
}

/** Continuar assistindo: capa com botão de play, barra vermelha e atalhos embaixo. */
@Composable
internal fun Continuar(tipo: String, onAbrir: (Progress, Boolean) -> Unit) {
    val list = LibraryStore.watching.filter { tipo.isEmpty() || it.meta.type == tipo }
    if (list.isEmpty()) return
    TituloFileira("Continuar assistindo")
    val w = AddonStore.posterWidth
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(list) { _, p ->
            Column(Modifier.width(w.dp).clip(CANTO).background(Color(0xFF181818))) {
                val img = remoteImage(p.meta.poster)
                Box(Modifier.size(w.dp, (w * 3 / 2).dp).tvFocus(4).clickable { onAbrir(p, true) }, contentAlignment = Alignment.Center) {
                    img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    Box(Modifier.size(46.dp).clip(CircleShape).background(Color.Black.copy(alpha = .55f)).border(2.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PlayArrow, "Continuar ${p.meta.name}", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }
                LinearProgressIndicator(
                    progress = { if (p.dur > 0) p.pos.toFloat() / p.dur else 0f }, color = VERMELHO,
                    trackColor = Color(0xFF555555), modifier = Modifier.fillMaxWidth().height(3.dp),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    IconButton(onClick = { onAbrir(p, false) }, Modifier.size(36.dp).tvFocus()) { Icon(Icons.Rounded.Info, "Detalhes", tint = Color.LightGray, modifier = Modifier.size(20.dp)) }
                    IconButton(onClick = { LibraryStore.esquecer(p.videoId) }, Modifier.size(36.dp).tvFocus()) { Icon(Icons.Rounded.Close, "Tirar da fileira", tint = Color.LightGray, modifier = Modifier.size(20.dp)) }
                }
            }
        }
    }
}

/** Todos os títulos de um gênero ou de uma busca em grade (dentro de um LazyColumn). */
internal fun androidx.compose.foundation.lazy.LazyListScope.grade(list: List<Meta>, colunas: Int, onOpen: (Meta) -> Unit) {
    val linhas = list.chunked(colunas)
    items(linhas.size) { i ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            linhas[i].forEach { m ->
                val img = remoteImage(m.poster)
                val lugar = remember(m.id) { LugarDaCapa() }
                Box(Modifier.weight(1f).aspectRatio(2f / 3f).then(lugar.medir).tvFocus(4).clip(CANTO).background(Color(0xFF222222)).clickable { lugar.marcar(); onOpen(m) }, contentAlignment = Alignment.Center) {
                    if (img != null) Image(img, m.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Text(m.name, color = Color.LightGray, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(4.dp))
                }
            }
            repeat(colunas - linhas[i].size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
internal fun colunas(): Int {
    val largura = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    // na TV desconta o menu lateral e usa capas maiores, para ler de longe
    return if (Tv.active) ((largura - 176) / 140).coerceIn(4, 8) else (largura / 118).coerceIn(3, 8)
}

/** Catálogos juntos, filtrados por tipo, gênero ou busca. */
@Composable
internal fun resultados(tipo: String, genero: String, busca: String): List<Meta>? {
    val list by produceState<List<Meta>?>(null, AddonStore.addons.size, tipo, genero, busca) {
        value = null
        val pedidos = AddonStore.addons.flatMap { a ->
            a.catalogs.filter {
                (tipo.isEmpty() || it.type == tipo) &&
                    if (busca.isNotEmpty()) it.search else !it.needsExtra && genero in it.genres
            }.map { a to it }
        }
        val out = mutableListOf<Meta>()
        for ((a, c) in pedidos) {
            out += AddonStore.catalog(a, c, busca, if (busca.isEmpty()) genero else "")
            value = out.distinctBy { it.id }
        }
        value = out.distinctBy { it.id }
    }
    return list
}

/** Sorteia um título dos catálogos. */
internal suspend fun sortear(tipo: String): Meta? {
    val pedidos = AddonStore.addons.flatMap { a ->
        a.catalogs.filter { !it.needsExtra && (tipo.isEmpty() || it.type == tipo) }.map { a to it }
    }.shuffled()
    for ((a, c) in pedidos) AddonStore.catalog(a, c).randomOrNull()?.let { return it }
    return null
}

internal fun compartilhar(context: Context, m: Meta) {
    val envio = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Olha esse no Panda Play: ${m.name}")
    runCatching { context.startActivity(Intent.createChooser(envio, "Compartilhar")) }
}

// ================================================================ pular abertura, resumo e créditos

/** Um pedaço que dá para pular, em milissegundos. [fim] nulo: vai até o final do vídeo. */
data class Trecho(val tipo: String, val ini: Long, val fim: Long?)

/** Tempos marcados à mão no aparelho ou vindos do TheIntroDB (banco feito pela comunidade). */
object Aberturas {
    private var prefs: SharedPreferences? = null
    var sozinho by mutableStateOf(false) // pula abertura e resumo sem perguntar
        private set
    var online by mutableStateOf(true)
        private set
    var marcas by mutableIntStateOf(0) // muda quando algo é marcado, para a tela reler
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("aberturas", Context.MODE_PRIVATE)
        prefs = p
        sozinho = p.getBoolean("sozinho", false)
        online = p.getBoolean("online", true)
    }

    fun ligarSozinho(v: Boolean) { sozinho = v; prefs?.edit()?.putBoolean("sozinho", v)?.apply() }
    fun ligarOnline(v: Boolean) { online = v; prefs?.edit()?.putBoolean("online", v)?.apply() }

    /** Na série vale para a temporada inteira; no filme, só para ele. */
    fun chave(videoId: String): String {
        val p = videoId.split(':')
        return if (p.size >= 3) p.dropLast(1).joinToString(":") else videoId
    }

    fun marcado(chave: String): Trecho? = prefs?.getString("m:$chave", null)?.split(',')?.let {
        Trecho("intro", it[0].toLong(), it[1].toLong())
    }

    fun marcar(chave: String, ini: Long, fim: Long) { prefs?.edit()?.putString("m:$chave", "$ini,$fim")?.apply(); marcas++ }
    fun apagar(chave: String) { prefs?.edit()?.remove("m:$chave")?.apply(); marcas++ }

    /** Só funciona com id do IMDb (tt...) ou do TMDB; para o resto devolve vazio. */
    suspend fun buscar(videoId: String, duracao: Long): List<Trecho> = withContext(Dispatchers.IO) {
        val p = videoId.split(':')
        val tmdb = p[0] == "tmdb" && p.size >= 2
        val resto = if (tmdb) p.drop(2) else p.drop(1)
        val id = when {
            tmdb -> "tmdb_id=" + p[1]
            p[0].matches(Regex("tt\\d+")) -> "imdb_id=" + p[0]
            else -> return@withContext emptyList()
        }
        val episodio = if (resto.size >= 2) "&season=${resto[0]}&episode=${resto[1]}" else ""
        runCatching {
            val c = java.net.URL("https://api.theintrodb.org/v4/media?$id$episodio&duration_ms=$duracao").openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 6_000
            c.readTimeout = 6_000
            try {
                val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                listOf("intro", "recap", "credits").flatMap { tipo ->
                    val a = j.optJSONArray(tipo) ?: JSONArray()
                    (0 until a.length()).map { i ->
                        val o = a.getJSONObject(i)
                        Trecho(tipo, if (o.isNull("start_ms")) 0L else o.getLong("start_ms"), if (o.isNull("end_ms")) null else o.getLong("end_ms"))
                    }
                }
            } finally {
                c.disconnect()
            }
        }.getOrDefault(emptyList())
    }
}

/** Botão do topo do player: toque quando a abertura começa e de novo quando termina. */
@Composable
fun MarcarAbertura(player: androidx.media3.common.Player, chave: String) {
    var inicio by remember(chave) { mutableStateOf<Long?>(null) }
    val marcado = remember(chave, Aberturas.marcas) { Aberturas.marcado(chave) }
    val ini = inicio
    TextButton(onClick = {
        val agora = player.currentPosition
        when {
            ini != null -> { if (agora > ini + 3_000) Aberturas.marcar(chave, ini, agora); inicio = null }
            marcado != null -> Aberturas.apagar(chave)
            else -> inicio = agora
        }
    }) {
        Text(if (ini != null) "Abertura acabou aqui ✓" else if (marcado != null) "Apagar marcação" else "Marcar abertura", color = Color.White)
    }
}

/** Mostra "Pular abertura / resumo / créditos" na hora certa. [proximo] é usado nos créditos de série. */
@Composable
fun PularTrechos(
    player: androidx.media3.common.Player, videoId: String, chave: String, serie: Boolean,
    modifier: Modifier = Modifier, proximo: (() -> Unit)? = null,
) {
    var posicao by remember(videoId) { mutableLongStateOf(0L) }
    var duracao by remember(videoId) { mutableLongStateOf(0L) }
    var tocando by remember(videoId) { mutableStateOf(false) }
    var achados by remember(videoId) { mutableStateOf<List<Trecho>>(emptyList()) }
    val pulados = remember(videoId) { mutableSetOf<Trecho>() } // voltou para assistir: não pula de novo
    LaunchedEffect(player, videoId) {
        while (true) {
            posicao = player.currentPosition
            duracao = player.duration.coerceAtLeast(0)
            tocando = player.isPlaying
            delay(500)
        }
    }
    LaunchedEffect(videoId, duracao > 0, Aberturas.online) {
        achados = if (duracao > 0 && Aberturas.online) Aberturas.buscar(videoId, duracao) else emptyList()
    }
    val meu = remember(chave, Aberturas.marcas) { Aberturas.marcado(chave) }
    // a marcação feita por você vale mais que a da internet
    val trechos = if (meu != null) listOf(meu) + achados.filter { it.tipo != "intro" } else achados
    val atual = trechos.firstOrNull { posicao >= it.ini && posicao < (it.fim ?: duracao) - 1_000 }

    fun pular(t: Trecho) {
        pulados.add(t)
        if (t.tipo == "credits" && t.fim == null && proximo != null) proximo()
        else player.seekTo(t.fim ?: duracao)
    }
    LaunchedEffect(atual, tocando, Aberturas.sozinho) {
        if (atual != null && tocando && Aberturas.sozinho && atual.tipo != "credits" && atual !in pulados) pular(atual)
    }

    val rotulo = when (atual?.tipo) { "intro" -> "Pular abertura"; "recap" -> "Pular resumo"; "credits" -> "Pular créditos"; else -> null }
    if (atual != null && rotulo != null) {
        Button(
            onClick = { pular(atual) }, shape = CANTO, modifier = modifier.tvFocus(4),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
        ) { Text("$rotulo ›", fontWeight = FontWeight.Bold) }
    } else if (serie && trechos.none { it.tipo == "intro" } && posicao < 300_000) {
        // sem tempo conhecido: salto fixo, dito com o nome certo
        OutlinedButton(onClick = { player.seekTo(player.currentPosition + 85_000) }, modifier = modifier) { Text("Avançar 1:25", color = Color.White) }
    }
}

// ================================================================ mais jogos de navegador e botões na tela

private class JogoWeb(val nome: String, val url: String, val icone: String, val cor: Long, val categoria: String)

private val CATEGORIAS = listOf("Todos", "Favoritos", "Ação", "Corrida", "Quebra-cabeça", "Palavras e desenho", "Multijogador", "Sites")

private val CATALOGO: List<JogoWeb> by lazy {
    com.aurora.music.ui.cloud.QUICK.map {
        JogoWeb(it.name, "https://poki.com/br/g/${it.slug}", it.face, it.color, if (it.name.contains("Moto") || it.name.contains("Drive")) "Corrida" else "Ação")
    } + listOf(
        JogoWeb("Minecraft Classic", "https://classic.minecraft.net", "⛏️", 0xFF166534, "Ação"),
        JogoWeb("Shell Shockers", "https://shellshock.io", "🥚", 0xFFCA8A04, "Multijogador"),
        JogoWeb("Krunker", "https://krunker.io", "🔫", 0xFF374151, "Multijogador"),
        JogoWeb("Slither", "https://slither.io", "🐍", 0xFF15803D, "Multijogador"),
        JogoWeb("Agar", "https://agar.io", "🟢", 0xFF0E7490, "Multijogador"),
        JogoWeb("TETR.IO", "https://tetr.io", "🧱", 0xFF4338CA, "Quebra-cabeça"),
        JogoWeb("2048", "https://play2048.co", "🔢", 0xFFC2410C, "Quebra-cabeça"),
        JogoWeb("Hextris", "https://hextris.io", "⬢", 0xFF9D174D, "Quebra-cabeça"),
        JogoWeb("Xadrez (Lichess)", "https://lichess.org", "♟️", 0xFF44403C, "Quebra-cabeça"),
        JogoWeb("Little Alchemy 2", "https://littlealchemy2.com", "⚗️", 0xFF6D28D9, "Quebra-cabeça"),
        JogoWeb("Termo", "https://term.ooo", "🔤", 0xFF065F46, "Palavras e desenho"),
        JogoWeb("Gartic Phone", "https://garticphone.com", "✏️", 0xFF1D4ED8, "Palavras e desenho"),
        JogoWeb("Skribbl", "https://skribbl.io", "🎨", 0xFF7C2D12, "Palavras e desenho"),
        JogoWeb("CrazyGames", "https://www.crazygames.com", "🎲", 0xFF5B21B6, "Sites"),
        JogoWeb("GamePix", "https://www.gamepix.com", "🕹️", 0xFF0369A1, "Sites"),
        JogoWeb("Y8", "https://www.y8.com", "👾", 0xFFB91C1C, "Sites"),
        JogoWeb("itch.io grátis", "https://itch.io/games/free/platform-web", "🧪", 0xFFBE185D, "Sites"),
        JogoWeb("Newgrounds", "https://www.newgrounds.com/games", "🔥", 0xFFA16207, "Sites"),
        JogoWeb("Coolmath Games", "https://www.coolmathgames.com", "🧠", 0xFF0F766E, "Sites"),
        JogoWeb("Todo o Poki", "https://poki.com/br", "🎮", 0xFF374151, "Sites"),
    )
}

/** Capa de cada jogo: a imagem que o próprio site publica para compartilhar (og:image). */
private object CapasDeJogo {
    private val achadas = java.util.concurrent.ConcurrentHashMap<String, String>()

    suspend fun de(context: Context, pagina: String): String = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences("capas_jogos", Context.MODE_PRIVATE)
        achadas[pagina] ?: prefs.getString(pagina, null) ?: runCatching {
            val c = java.net.URL(pagina).openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 7_000
            c.readTimeout = 7_000
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36")
            try {
                // o cabeçalho da página basta
                val html = c.inputStream.bufferedReader().use { r ->
                    val buf = CharArray(200_000)
                    var n = 0
                    while (n < buf.size) { val lidos = r.read(buf, n, buf.size - n); if (lidos < 0) break; n += lidos }
                    String(buf, 0, n)
                }
                val meta = Regex("<meta[^>]+og:image[\"'][^>]*>", RegexOption.IGNORE_CASE).find(html)?.value.orEmpty()
                val img = Regex("content=[\"']([^\"']+)[\"']").find(meta)?.groupValues?.get(1).orEmpty().replace("&amp;", "&")
                if (img.isEmpty()) "" else java.net.URL(java.net.URL(pagina), img).toString()
            } finally {
                c.disconnect()
            }
        }.getOrDefault("").also { achadas[pagina] = it; if (it.isNotEmpty()) prefs.edit().putString(pagina, it).apply() }
    }
}

/** Favoritos e últimos jogados da área gamer, por perfil. */
private class MemoriaGamer(context: Context) {
    private val p = context.getSharedPreferences(Profiles.name("gamer"), Context.MODE_PRIVATE)
    var favoritos by mutableStateOf(p.getStringSet("favoritos", emptySet()).orEmpty().toSet())
        private set
    var recentes by mutableStateOf(p.getString("recentes", "").orEmpty().split('\n').filter { it.isNotEmpty() })
        private set

    fun favoritar(url: String) {
        favoritos = if (url in favoritos) favoritos - url else favoritos + url
        p.edit().putStringSet("favoritos", favoritos).apply()
    }

    fun jogou(url: String) {
        recentes = (listOf(url) + recentes.filter { it != url }).take(10)
        p.edit().putString("recentes", recentes.joinToString("\n")).apply()
    }
}

/** Card 16:9 com capa, nome, categoria e coração. Sem capa, fica a cor com o desenho do jogo. */
@Composable
private fun CardJogo(j: JogoWeb, favorito: Boolean, onFavorito: () -> Unit, onJogar: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val capa by produceState("", j.url) { value = CapasDeJogo.de(context, j.url) }
    val img = remoteImage(capa)
    Box(
        modifier.aspectRatio(16f / 9f).tvFocus(10).clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(Color(j.cor), Color.Black))).clickable(onClick = onJogar),
    ) {
        if (img != null) Image(img, j.nome, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(j.icone, fontSize = 46.sp, modifier = Modifier.align(Alignment.Center))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = .92f))))
        Column(Modifier.align(Alignment.BottomStart).padding(8.dp)) {
            Text(j.nome, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(j.categoria, color = Color(0xFFBBBBBB), fontSize = 10.sp)
        }
        Box(Modifier.align(Alignment.TopEnd).size(38.dp).tvFocus().clickable(onClick = onFavorito), contentAlignment = Alignment.Center) {
            Text(if (favorito) "❤️" else "🤍", fontSize = 16.sp)
        }
    }
}

/** Área gamer: destaque que gira, busca, categorias, continuar jogando e grade de cards. */
@Composable
fun AreaGamer() {
    val context = LocalContext.current
    remember { Profiles.init(context) }
    val memoria = remember(Profiles.current) { MemoriaGamer(context) }
    var categoria by remember { mutableStateOf("Todos") }
    var busca by remember { mutableStateOf("") }
    var aberto by remember { mutableStateOf<JogoWeb?>(null) }
    var destaque by remember { mutableIntStateOf(0) }
    var trofeus by remember { mutableStateOf(false) }
    aberto?.let { ContarJogo(it.url, memoria.favoritos.size) }
    if (trofeus) ConquistasDialog(memoria.favoritos.size) { trofeus = false }
    fun jogar(j: JogoWeb) { memoria.jogou(j.url); aberto = j }

    val jogos = remember { CATALOGO.filter { it.categoria != "Sites" } }
    LaunchedEffect(Unit) { while (!com.aurora.music.Leve.on) { delay(6_000); destaque++ } }

    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(busca, { busca = it }, Modifier.weight(1f), singleLine = true, label = { Text("Buscar jogo") })
        OutlinedButton(onClick = { jogar(jogos.random()) }, Modifier.padding(start = 8.dp).tvFocus()) { Text("🎲", fontSize = 18.sp) }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CATEGORIAS.forEach { c -> Capsula(c, categoria == c) { categoria = c } }
    }

    OutlinedButton(onClick = { trofeus = true }, Modifier.padding(horizontal = 16.dp).tvFocus()) { Text("🏆 Minhas conquistas", color = Color.White) }
    if (categoria == "Todos" && busca.isEmpty()) {
        val d = jogos[destaque % jogos.size]
        Box(Modifier.padding(horizontal = 16.dp)) {
            CardJogo(d, d.url in memoria.favoritos, { memoria.favoritar(d.url) }, { jogar(d) }, Modifier.fillMaxWidth())
        }
        val recentes = memoria.recentes.mapNotNull { u -> CATALOGO.firstOrNull { it.url == u } }
        if (recentes.isNotEmpty()) {
            TituloFileira("Continuar jogando")
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(recentes) { _, j -> CardJogo(j, j.url in memoria.favoritos, { memoria.favoritar(j.url) }, { jogar(j) }, Modifier.width(190.dp)) }
            }
        }
    }

    val lista = CATALOGO.filter {
        it.nome.contains(busca, ignoreCase = true) && when (categoria) {
            "Todos" -> true
            "Favoritos" -> it.url in memoria.favoritos
            else -> it.categoria == categoria
        }
    }
    TituloFileira(if (categoria == "Todos") "Todos os jogos" else categoria)
    if (lista.isEmpty()) Text(
        if (categoria == "Favoritos") "Toque no coração de um jogo para guardar aqui." else "Nenhum jogo encontrado.",
        color = Color.LightGray, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp),
    )
    val colunas = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp / 180).coerceIn(2, 5)
    lista.chunked(colunas).forEach { linha ->
        Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            linha.forEach { j -> CardJogo(j, j.url in memoria.favoritos, { memoria.favoritar(j.url) }, { jogar(j) }, Modifier.weight(1f)) }
            repeat(colunas - linha.size) { Spacer(Modifier.weight(1f)) }
        }
    }

    aberto?.let { j ->
        if (j.url.startsWith("https://poki.com")) com.aurora.music.ui.cloud.PokiPlayer(j.url, false) { aberto = null }
        else JogoPlayer(j.url) { aberto = null }
    }
}

@android.annotation.SuppressLint("SetJavaScriptEnabled")
@Composable
private fun JogoPlayer(inicio: String, onClose: () -> Unit) {
    var web by remember { mutableStateOf<android.webkit.WebView?>(null) }
    var botoes by remember { mutableStateOf(false) }
    val casa = remember(inicio) { android.net.Uri.parse(inicio).host.orEmpty().removePrefix("www.").removePrefix("classic.") }
    fun voltar() { val w = web; if (w != null && w.canGoBack()) w.goBack() else onClose() }
    androidx.compose.ui.window.Dialog(::voltar, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        androidx.activity.compose.BackHandler { voltar() }
        Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onClose) { Text("✕ Sair do jogo", color = Color.White) }
                TextButton(onClick = { botoes = !botoes }) { Text(if (botoes) "Esconder botões" else "🎮 Botões", color = Color.White) }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                androidx.compose.ui.viewinterop.AndroidView(modifier = Modifier.fillMaxSize(), factory = { c ->
                    android.webkit.WebView(c).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.allowFileAccess = false
                        webViewClient = object : android.webkit.WebViewClient() {
                            // propaganda não consegue levar a tela para outro site
                            override fun shouldOverrideUrlLoading(view: android.webkit.WebView, request: android.webkit.WebResourceRequest): Boolean {
                                if (!request.isForMainFrame) return false
                                val h = request.url.host.orEmpty()
                                return !(request.url.scheme == "https" && (h == casa || h.endsWith(".$casa")))
                            }
                        }
                        loadUrl(inicio)
                        web = this
                    }
                }, onRelease = { it.destroy() })
                if (botoes) ControlesNaTela(web)
            }
        }
    }
}

/** Direcional e botões que mandam teclas para o jogo, para quem está sem teclado. */
@Composable
internal fun BoxScope.ControlesNaTela(web: android.webkit.WebView?) {
    var wasd by remember { mutableStateOf(false) }

    @Composable
    fun Tecla(rotulo: String, codigo: Int, tamanho: Int = 56) {
        val atual by rememberUpdatedState(codigo)
        Box(
            Modifier.size(tamanho.dp).clip(CircleShape).background(Color.Black.copy(alpha = .5f))
                .border(1.dp, Color.White.copy(alpha = .6f), CircleShape)
                .pointerInput(web) {
                    detectTapGestures(onPress = {
                        val enviado = atual
                        val quando = android.os.SystemClock.uptimeMillis()
                        web?.requestFocus()
                        web?.dispatchKeyEvent(android.view.KeyEvent(quando, quando, android.view.KeyEvent.ACTION_DOWN, enviado, 0))
                        try {
                            tryAwaitRelease()
                        } finally {
                            web?.dispatchKeyEvent(android.view.KeyEvent(quando, android.os.SystemClock.uptimeMillis(), android.view.KeyEvent.ACTION_UP, enviado, 0))
                        }
                    })
                },
            contentAlignment = Alignment.Center,
        ) { Text(rotulo, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
    }

    val k = if (wasd) intArrayOf(android.view.KeyEvent.KEYCODE_W, android.view.KeyEvent.KEYCODE_A, android.view.KeyEvent.KEYCODE_S, android.view.KeyEvent.KEYCODE_D)
    else intArrayOf(android.view.KeyEvent.KEYCODE_DPAD_UP, android.view.KeyEvent.KEYCODE_DPAD_LEFT, android.view.KeyEvent.KEYCODE_DPAD_DOWN, android.view.KeyEvent.KEYCODE_DPAD_RIGHT)
    Column(Modifier.align(Alignment.BottomStart).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Tecla("▲", k[0])
        Row { Tecla("◀", k[1]); Spacer(Modifier.width(56.dp)); Tecla("▶", k[3]) }
        Tecla("▼", k[2])
    }
    Column(Modifier.align(Alignment.BottomEnd).padding(12.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton(onClick = { wasd = !wasd }, Modifier.background(Color.Black.copy(alpha = .5f))) { Text(if (wasd) "WASD" else "Setas", color = Color.White) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tecla("E", android.view.KeyEvent.KEYCODE_E)
            Tecla("Enter", android.view.KeyEvent.KEYCODE_ENTER)
        }
        Tecla("Pulo", android.view.KeyEvent.KEYCODE_SPACE, 76)
    }
}

// ================================================================ trailers e cenas

private fun quadro(id: String, nome: String) = "https://i.ytimg.com/vi/$id/$nome.jpg"

/** Card 16:9 que vai passando cenas do trailer. */
@Composable
private fun CardCena(id: String, titulo: String, girar: Boolean, imagem: String, modifier: Modifier, onClick: () -> Unit) {
    var i by remember(id) { mutableIntStateOf(0) }
    if (girar) LaunchedEffect(id) { while (!com.aurora.music.Leve.on) { delay(1_600); i++ } }
    val nome = if (girar) listOf("hqdefault", "hq1", "hq2", "hq3")[i % 4] else imagem
    val img = remoteImage(quadro(id, nome))
    Column(modifier) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).tvFocus(6).clip(RoundedCornerShape(6.dp)).background(Color(0xFF222222)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
            androidx.compose.animation.Crossfade(img, label = "cena") { if (it != null) Image(it, titulo, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            Box(Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = .55f)).border(2.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PlayArrow, "Ver trailer", tint = Color.White)
            }
        }
        if (titulo.isNotEmpty()) Text(titulo, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Nos detalhes: os trailers e, embaixo, cenas tiradas deles. */
@Composable
internal fun TrailersECenas(trailers: List<String>) {
    if (trailers.isEmpty()) return
    var vendo by remember { mutableStateOf<String?>(null) }
    TituloFileira("Trailers")
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(trailers.take(4)) { n, id -> CardCena(id, "Trailer ${n + 1}", true, "", Modifier.width(230.dp)) { vendo = id } }
    }
    TituloFileira("Cenas")
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val cenas = trailers.take(3).flatMap { id -> listOf("hq1", "hq2", "hq3").map { id to it } }
        itemsIndexed(cenas) { _, c -> CardCena(c.first, "", false, c.second, Modifier.width(170.dp)) { vendo = c.first } }
    }
    vendo?.let { TrailerDialog(it) { vendo = null } }
}

/** Na tela inicial de filmes: trailers dos títulos do topo do catálogo. */
@Composable
internal fun FileiraTrailers(tipo: String, onOpen: (Meta) -> Unit) {
    val quer = tipo.ifEmpty { "movie" }
    val list by produceState(emptyList<Pair<Meta, String>>(), AddonStore.addons.size, quer) {
        value = emptyList()
        val a = AddonStore.addons.firstOrNull { ad -> ad.catalogs.any { !it.needsExtra && it.type == quer } } ?: return@produceState
        val out = mutableListOf<Pair<Meta, String>>()
        for (m in AddonStore.catalog(a, a.catalogs.first { !it.needsExtra && it.type == quer }).take(8)) {
            val id = runCatching { AddonStore.info(m) }.getOrNull()?.trailers?.firstOrNull() ?: continue
            out += m to id
            value = out.toList()
        }
    }
    if (list.isEmpty()) return
    var vendo by remember { mutableStateOf<String?>(null) }
    TituloFileira("Trailers em destaque")
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(list) { _, p ->
            Column(Modifier.width(250.dp)) {
                CardCena(p.second, "", true, "", Modifier.fillMaxWidth()) { vendo = p.second }
                Text("${p.first.name}  ›", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().tvFocus(4).clickable { onOpen(p.first) }.padding(vertical = 6.dp))
            }
        }
    }
    vendo?.let { TrailerDialog(it) { vendo = null } }
}

/** Toca o trailer no player oficial do YouTube. */
@android.annotation.SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun TrailerDialog(id: String, onClose: () -> Unit) {
    val context = LocalContext.current
    androidx.compose.ui.window.Dialog(onClose, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding(), verticalArrangement = Arrangement.Center) {
            androidx.compose.ui.viewinterop.AndroidView(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f), factory = { c ->
                android.webkit.WebView(c).apply {
                    settings.javaScriptEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.allowFileAccess = false
                    webChromeClient = android.webkit.WebChromeClient()
                    val pagina = "<html><body style='margin:0;background:#000'><iframe width='100%' height='100%' frameborder='0' " +
                        "allow='autoplay; encrypted-media' referrerpolicy='strict-origin-when-cross-origin' " +
                        "src='https://www.youtube-nocookie.com/embed/$id?autoplay=1&playsinline=1&rel=0'></iframe></body></html>"
                    loadDataWithBaseURL("https://com.aurora.music", pagina, "text/html", "utf-8", null)
                }
            }, onRelease = { it.destroy() })
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.Center) {
                TextButton(onClick = onClose, Modifier.tvFocus()) { Text("✕ Fechar", color = Color.White) }
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/watch?v=$id"))) }
                }, Modifier.tvFocus()) { Text("Abrir no YouTube", color = Color.White) }
            }
        }
    }
}

// ================================================================ acabamento: prévia ao segurar, carregando e transições

/** Bloco cinza com uma luz passando, no lugar do que ainda está carregando. */
@Composable
internal fun Brilhando(modifier: Modifier) {
    val x = if (com.aurora.music.Leve.on) 0f else {
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "brilho")
        val v by t.animateFloat(
            -400f, 1400f,
            androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1300, easing = androidx.compose.animation.core.LinearEasing)),
            label = "x",
        )
        v
    }
    Box(modifier.clip(CANTO).background(Brush.linearGradient(
        listOf(Color(0xFF1C1C1C), Color(0xFF333333), Color(0xFF1C1C1C)),
        start = androidx.compose.ui.geometry.Offset(x, 0f), end = androidx.compose.ui.geometry.Offset(x + 400f, 200f),
    )))
}

@Composable
internal fun FileiraCarregando() {
    val w = AddonStore.posterWidth
    Brilhando(Modifier.padding(start = 16.dp, top = 22.dp, bottom = 10.dp).size(150.dp, 16.dp))
    Row(Modifier.padding(start = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(5) { Brilhando(Modifier.size(w.dp, (w * 3 / 2).dp)) }
    }
}

/** A tela nova aparece subindo de leve, em vez de trocar de uma vez. */
@Composable
internal fun Modifier.entrada(chave: Any): Modifier {
    val a = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(chave) {
        if (com.aurora.music.Leve.on) return@LaunchedEffect
        a.snapTo(0f)
        a.animateTo(1f, androidx.compose.animation.core.tween(280))
    }
    return this.graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 36f }
}

/** Janela que sobe ao segurar uma capa: sinopse, cena do trailer e atalhos. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Previa(m: Meta, onAbrir: () -> Unit, onFechar: () -> Unit) {
    val context = LocalContext.current
    remember { Gostos.init(context); LibraryStore.init(context) }
    var info by remember(m.id) { mutableStateOf<Info?>(null) }
    LaunchedEffect(m.id) { info = runCatching { AddonStore.info(m) }.getOrNull() }
    ModalBottomSheet(onDismissRequest = onFechar, containerColor = Color(0xFF181818), shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            val trailer = info?.trailers?.firstOrNull()
            if (trailer != null) CardCena(trailer, "", true, "", Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/watch?v=$trailer"))) }
            }
            Row {
                val img = remoteImage(m.poster)
                Box(Modifier.size(96.dp, 144.dp).clip(CANTO).background(Color(0xFF2A2A2A))) {
                    img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(m.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val linha = listOf(info?.year.orEmpty(), info?.rating.orEmpty().let { if (it.isBlank()) "" else "★ $it" }).filter { it.isNotBlank() }.joinToString("   ")
                    Text(linha, color = Color(0xFFAAAAAA), fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
                    if (info == null) Brilhando(Modifier.fillMaxWidth().height(60.dp))
                    else Text(info?.description.orEmpty(), color = Color.White, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 6, overflow = TextOverflow.Ellipsis)
                }
            }
            Button(
                onClick = { onFechar(); onAbrir() }, shape = CANTO, modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            ) { Icon(Icons.Rounded.PlayArrow, null); Text("Ver e assistir", fontWeight = FontWeight.Bold) }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                val salvo = LibraryStore.saved.any { it.id == m.id }
                val curtido = m.id in Gostos.curtidos
                AcaoIcone(if (salvo) Icons.Rounded.Check else Icons.Rounded.Add, "Minha lista") { LibraryStore.toggle(m) }
                AcaoIcone(Icons.Rounded.ThumbUp, if (curtido) "Curtido" else "Gostei", if (curtido) VERMELHO else Color.White) { Gostos.curtir(m) }
                AcaoIcone(Icons.Rounded.Share, "Enviar") { compartilhar(context, m) }
            }
        }
    }
}

// ================================================================ 1. mini janela (picture-in-picture)

object Janelinha {
    var ativa by mutableStateOf(false) // o app está na janelinha agora
    var podeEntrar = false // há um vídeo tocando em tela cheia
    var naTela = true
    var pausar: (() -> Unit)? = null

    fun entrar(activity: android.app.Activity): Boolean {
        if (android.os.Build.VERSION.SDK_INT < 26) return false
        if (!activity.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) return false
        return runCatching {
            activity.enterPictureInPictureMode(android.app.PictureInPictureParams.Builder().setAspectRatio(android.util.Rational(16, 9)).build())
        }.getOrDefault(false)
    }

    fun atividade(context: Context): android.app.Activity? =
        generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }.filterIsInstance<android.app.Activity>().firstOrNull()
}

/** Enquanto este player existir, sair do app joga o vídeo para a janelinha. */
@Composable
internal fun JanelinhaEfeito(player: androidx.media3.common.Player) {
    DisposableEffect(player) {
        Janelinha.podeEntrar = true
        Janelinha.pausar = { player.pause() }
        onDispose { Janelinha.podeEntrar = false; Janelinha.pausar = null }
    }
}

// ================================================================ 2. aba Novidades e lembretes

class LembreteReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val nome = intent.getStringExtra("nome") ?: return
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(android.app.NotificationChannel("lembretes", "Lembretes", android.app.NotificationManager.IMPORTANCE_DEFAULT))
        }
        val abrir = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: context.packageManager.getLeanbackLaunchIntentForPackage(context.packageName) ?: return
        val aviso = androidx.core.app.NotificationCompat.Builder(context, "lembretes")
            .setSmallIcon(R.drawable.ic_w_play)
            .setContentTitle("Hora de assistir")
            .setContentText(nome)
            .setAutoCancel(true)
            .setContentIntent(android.app.PendingIntent.getActivity(context, 0, abrir, android.app.PendingIntent.FLAG_IMMUTABLE))
            .build()
        // sem permissão de notificação o aviso só não aparece
        runCatching { manager.notify(nome.hashCode(), aviso) }
    }
}

/** Lembrete para hoje às 20h (ou amanhã, se já passou). */
private object Lembretes {
    fun marcados(context: Context): Set<String> = context.getSharedPreferences("lembretes", 0).getStringSet("ids", emptySet()).orEmpty()

    fun alternar(context: Context, m: Meta): Set<String> {
        val antes = marcados(context)
        val ligar = m.id !in antes
        val pedido = android.app.PendingIntent.getBroadcast(
            context, m.id.hashCode(), Intent(context, LembreteReceiver::class.java).putExtra("nome", m.name),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val alarme = context.getSystemService(android.app.AlarmManager::class.java)
        if (ligar) {
            val hora = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, 20); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(java.util.Calendar.DAY_OF_YEAR, 1)
            }
            alarme.set(android.app.AlarmManager.RTC_WAKEUP, hora.timeInMillis, pedido)
        } else alarme.cancel(pedido)
        val depois = if (ligar) antes + m.id else antes - m.id
        context.getSharedPreferences("lembretes", 0).edit().putStringSet("ids", depois).apply()
        return depois
    }
}

/** Trailers em tela cheia, um por vez, deslizando para cima. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun NovidadesScreen(onAssistir: (Meta) -> Unit) {
    val context = LocalContext.current
    remember { Profiles.init(context); AddonStore.init(context); LibraryStore.init(context) }
    LaunchedEffect(Unit) { runCatching { AddonStore.installDefaults() } }
    var lembrados by remember { mutableStateOf(Lembretes.marcados(context)) }
    val itens by produceState<List<Pair<Meta, Info>>?>(null, AddonStore.addons.size) {
        val metas = AddonStore.addons.flatMap { a ->
            a.catalogs.filter { !it.needsExtra && (it.type == "movie" || it.type == "series") }.take(2).flatMap { AddonStore.catalog(a, it).take(8) }
        }.distinctBy { it.id }.shuffled().take(24)
        val out = mutableListOf<Pair<Meta, Info>>()
        for (m in metas) {
            val i = runCatching { AddonStore.info(m) }.getOrNull() ?: continue
            if (i.trailers.isEmpty()) continue
            out += m to i
            value = out.toList()
        }
        if (out.isEmpty()) value = emptyList()
    }
    val lista = itens
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (lista == null) Brilhando(Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(16f / 9f))
        else if (lista.isEmpty()) Text("Sem trailers agora. Confira a internet e os addons.", color = Color.White, modifier = Modifier.align(Alignment.Center).padding(24.dp))
        else {
            val pagina = androidx.compose.foundation.pager.rememberPagerState { itens?.size ?: 0 }
            androidx.compose.foundation.pager.VerticalPager(pagina, Modifier.fillMaxSize()) { n ->
                val (m, info) = lista[n]
                Column(Modifier.fillMaxSize().statusBarsPadding(), verticalArrangement = Arrangement.Center) {
                    val id = info.trailers.first()
                    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                        // só a página parada carrega o vídeo; começa sem som
                        if (pagina.settledPage == n && !com.aurora.music.Leve.on) androidx.compose.runtime.key(id) { VideoYouTube(id, mudo = true, Modifier.fillMaxSize()) }
                        else CardCena(id, "", false, "hqdefault", Modifier.fillMaxSize()) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/watch?v=$id"))) }
                        }
                    }
                    Column(Modifier.padding(16.dp)) {
                        Text(m.name, color = Color.White, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Black)
                        Text(listOf(info.year, info.genres).filter { it.isNotBlank() }.joinToString("   "), color = Color(0xFFAAAAAA), fontSize = 12.sp)
                        Text(info.description, color = Color.White, fontSize = 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = { onAssistir(m) }, shape = CANTO, modifier = Modifier.tvFocus(4),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)) {
                                Icon(Icons.Rounded.PlayArrow, null); Text("Assistir", fontWeight = FontWeight.Bold)
                            }
                            val salvo = LibraryStore.saved.any { it.id == m.id }
                            AcaoIcone(if (salvo) Icons.Rounded.Check else Icons.Rounded.Add, "Minha lista") { LibraryStore.toggle(m) }
                            AcaoIcone(Icons.Rounded.Info, if (m.id in lembrados) "Lembrete ✓" else "Me lembre") {
                                lembrados = Lembretes.alternar(context, m)
                                if (m.id in lembrados) com.aurora.music.ui.Avisos.mostrar("Vou te lembrar às 20h")
                            }
                        }
                        Text("Deslize para ver o próximo ↑", color = Color(0xFF777777), fontSize = 11.sp, modifier = Modifier.padding(top = 12.dp))
                    }
                }
            }
        }
    }
}

@android.annotation.SuppressLint("SetJavaScriptEnabled")
@Composable
private fun VideoYouTube(id: String, mudo: Boolean, modifier: Modifier) {
    androidx.compose.ui.viewinterop.AndroidView(modifier = modifier, factory = { c ->
        android.webkit.WebView(c).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.javaScriptEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.allowFileAccess = false
            webChromeClient = android.webkit.WebChromeClient()
            val pagina = "<html><body style='margin:0;background:#000'><iframe width='100%' height='100%' frameborder='0' " +
                "allow='autoplay; encrypted-media' referrerpolicy='strict-origin-when-cross-origin' " +
                "src='https://www.youtube-nocookie.com/embed/$id?autoplay=1&mute=${if (mudo) 1 else 0}&playsinline=1&rel=0'></iframe></body></html>"
            loadDataWithBaseURL("https://com.aurora.music", pagina, "text/html", "utf-8", null)
        }
    }, onRelease = { it.destroy() })
}

// ================================================================ 4. assistir junto

/** Sala pelo ntfy.sh (serviço público): vão o título, o ponto do vídeo e as reações. */
object Sala {
    var codigo by mutableStateOf("")
    var anfitriao by mutableStateOf(false)
    var dialogo by mutableStateOf(false)
    var player by mutableStateOf<androidx.media3.common.Player?>(null)
    var videoId = ""
    var meta: Meta? = null
    var titulo = ""
    val eu = (1..6).map { "abcdefghjkmnpqrstuvwxyz".random() }.joinToString("")
    fun url() = "https://ntfy.sh/pandaplay-sala-$codigo"

    suspend fun enviar(j: JSONObject) = withContext(Dispatchers.IO) {
        if (codigo.isEmpty()) return@withContext
        runCatching {
            val c = java.net.URL(url()).openConnection() as java.net.HttpURLConnection
            c.requestMethod = "POST"
            c.doOutput = true
            c.connectTimeout = 6_000
            c.outputStream.use { it.write(j.put("de", eu).toString().toByteArray()) }
            c.responseCode
            c.disconnect()
        }
        Unit
    }
}

private class Voando(val id: Long, val emoji: String)

/** Desenhada por cima do app inteiro: sincroniza, mostra reações e convida para o título do anfitrião. */
@Composable
fun AssistirJuntoCamada() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val voando = remember { mutableStateListOf<Voando>() }
    var convite by remember { mutableStateOf<JSONObject?>(null) }
    var pedidoEstado by remember { mutableIntStateOf(0) }
    var abrindo by remember { mutableStateOf(false) }
    val codigo = Sala.codigo

    fun mostrar(emoji: String) {
        val v = Voando(System.nanoTime(), emoji)
        voando.add(v)
        scope.launch { delay(2_600); voando.remove(v) }
    }

    fun seguir(j: JSONObject) {
        val p = Sala.player
        if (p == null || Sala.videoId != j.getString("video")) { convite = j; return }
        convite = null
        val tocando = j.getBoolean("tocando")
        val atraso = if (tocando) (System.currentTimeMillis() - j.getLong("quando")).coerceIn(0, 10_000) else 0
        val alvo = j.getLong("pos") + atraso
        if (kotlin.math.abs(p.currentPosition - alvo) > 2_500) p.seekTo(alvo)
        if (p.playWhenReady != tocando) p.playWhenReady = tocando
    }

    // recebe
    if (codigo.isNotEmpty()) LaunchedEffect(codigo) {
        if (!Sala.anfitriao) launch { delay(1_500); Sala.enviar(JSONObject().put("tipo", "oi")) }
        while (isActive) {
            runCatching {
                val c = java.net.URL(Sala.url() + "/json").openConnection() as java.net.HttpURLConnection
                c.readTimeout = 70_000
                try {
                    val r = withContext(Dispatchers.IO) { c.inputStream.bufferedReader() }
                    while (isActive) {
                        val linha = withContext(Dispatchers.IO) { r.readLine() } ?: break
                        val evento = JSONObject(linha)
                        if (evento.optString("event") != "message") continue
                        val j = runCatching { JSONObject(evento.getString("message")) }.getOrNull() ?: continue
                        if (j.optString("de") == Sala.eu) continue
                        when (j.optString("tipo")) {
                            "reacao" -> mostrar(j.optString("e").take(4))
                            "oi" -> if (Sala.anfitriao) pedidoEstado++
                            "estado" -> if (!Sala.anfitriao) runCatching { seguir(j) }
                        }
                    }
                } finally {
                    c.disconnect()
                }
            }
            delay(4_000)
        }
    }

    // anfitrião: avisa quando algo muda, e de minuto em minuto
    val player = Sala.player
    if (codigo.isNotEmpty() && Sala.anfitriao && player != null) LaunchedEffect(codigo, player, pedidoEstado) {
        var ultimoEnvio = 0L
        var tocava = false
        var posicao = 0L
        var primeiro = true
        while (isActive) {
            val agora = System.currentTimeMillis()
            val tocando = player.playWhenReady
            val pos = player.currentPosition
            val pulou = kotlin.math.abs(pos - (posicao + if (tocava) 1_000 else 0)) > 3_000
            val m = Sala.meta
            if (m != null && (primeiro || tocando != tocava || pulou || agora - ultimoEnvio > 60_000)) {
                Sala.enviar(JSONObject().put("tipo", "estado").put("video", Sala.videoId).put("titulo", Sala.titulo)
                    .put("id", m.id).put("tipoMeta", m.type).put("nome", m.name).put("poster", m.poster)
                    .put("pos", player.currentPosition).put("tocando", tocando).put("quando", System.currentTimeMillis()))
                ultimoEnvio = agora
                primeiro = false
            }
            tocava = tocando
            posicao = pos
            delay(1_000)
        }
    }

    if (Sala.dialogo) SalaDialog { Sala.dialogo = false }
    if (Janelinha.ativa || codigo.isEmpty()) return

    convite?.let { j ->
        AlertDialog(
            onDismissRequest = { convite = null },
            title = { com.aurora.music.ui.Escurecer(); Text("Assistir junto") },
            text = { Text("A sala está vendo ${j.optString("titulo")}.") },
            confirmButton = {
                TextButton(enabled = !abrindo, onClick = {
                    abrindo = true
                    scope.launch {
                        val m = Meta(j.getString("id"), j.getString("tipoMeta"), j.getString("nome"), j.optString("poster"))
                        val id = j.getString("video")
                        // cada aparelho usa os próprios addons para achar a fonte
                        val fonte = AddonStore.streams(m.type, id).firstOrNull()
                        abrindo = false
                        convite = null
                        if (fonte == null) android.widget.Toast.makeText(context, "Seus addons não têm uma fonte para este título.", android.widget.Toast.LENGTH_LONG).show()
                        else {
                            Playing.request = PlayRequest(m, id, j.getString("titulo"), fonte, emptyList(), start = j.getLong("pos"))
                            delay(3_000)
                            Sala.enviar(JSONObject().put("tipo", "oi"))
                        }
                    }
                }) { Text(if (abrindo) "Abrindo…" else "Entrar no vídeo") }
            },
            dismissButton = { TextButton(onClick = { convite = null }) { Text("Agora não") } },
        )
    }

    Box(Modifier.fillMaxSize()) {
        if (Sala.player != null) Row(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 90.dp)) {
            listOf("😂", "😱", "😍", "👏").forEach { e ->
                Text(e, fontSize = 22.sp, modifier = Modifier.tvFocus().clickable {
                    mostrar(e)
                    scope.launch { Sala.enviar(JSONObject().put("tipo", "reacao").put("e", e)) }
                }.padding(8.dp))
            }
        }
        voando.forEach { v ->
            androidx.compose.runtime.key(v.id) {
                val sobe = remember { androidx.compose.animation.core.Animatable(0f) }
                LaunchedEffect(Unit) { sobe.animateTo(1f, androidx.compose.animation.core.tween(2_500)) }
                Text(v.emoji, fontSize = 44.sp, modifier = Modifier.align(Alignment.BottomEnd)
                    .padding(end = (24 + (v.id % 90).toInt()).dp, bottom = 80.dp)
                    .graphicsLayer { translationY = -sobe.value * 500f; alpha = 1f - sobe.value * sobe.value })
            }
        }
    }
}

@Composable
private fun SalaDialog(onClose: () -> Unit) {
    var digitado by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { com.aurora.music.ui.Escurecer(); Text("Assistir junto") },
        text = {
            Column {
                if (Sala.codigo.isEmpty()) {
                    TextButton(modifier = Modifier.tvFocus(), onClick = {
                        Sala.anfitriao = true
                        Sala.codigo = (1..8).map { "abcdefghjkmnpqrstuvwxyz23456789".random() }.joinToString("")
                    }) { Text("Criar sala") }
                    OutlinedTextField(digitado, { digitado = it.lowercase().filter(Char::isLetterOrDigit).take(8) }, singleLine = true, label = { Text("Código do amigo") })
                    TextButton(modifier = Modifier.tvFocus(), enabled = digitado.length == 8, onClick = { Sala.anfitriao = false; Sala.codigo = digitado; onClose() }) { Text("Entrar") }
                } else {
                    Text(if (Sala.anfitriao) "Passe este código: ${Sala.codigo}\nQuem manda no play e na pausa é você." else "Você está na sala ${Sala.codigo}")
                    TextButton(modifier = Modifier.tvFocus(), onClick = { Sala.codigo = "" }) { Text("Sair da sala") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Fechar") } },
    )
}

// ================================================================ 5. retrospectiva de filmes

object Historico {
    private fun prefs(context: Context) = context.getSharedPreferences(Profiles.name("historico"), Context.MODE_PRIVATE)
    private fun ano() = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)

    fun ler(context: Context): JSONObject =
        runCatching { JSONObject(prefs(context).getString("a${ano()}", "{}") ?: "{}") }.getOrDefault(JSONObject())

    fun somar(context: Context, m: Meta, generos: String, segundos: Int) {
        val j = ler(context)
        val titulos = j.optJSONObject("titulos") ?: JSONObject()
        val t = titulos.optJSONObject(m.id) ?: JSONObject().put("nome", m.name).put("tipo", m.type)
        titulos.put(m.id, t.put("s", t.optInt("s") + segundos))
        val g = j.optJSONObject("generos") ?: JSONObject()
        generos.split(" · ").filter { it.isNotBlank() }.forEach { g.put(it, g.optInt(it) + segundos) }
        val dias = j.optJSONObject("dias") ?: JSONObject()
        dias.put(java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR).toString(), 1)
        j.put("titulos", titulos).put("generos", g).put("dias", dias).put("total", j.optInt("total") + segundos)
        prefs(context).edit().putString("a${ano()}", j.toString()).apply()
    }
}

/** Conta o tempo que o vídeo realmente ficou tocando. */
@Composable
internal fun ContarHistorico(player: androidx.media3.common.Player, m: Meta) {
    val context = LocalContext.current
    LaunchedEffect(player, m.id) {
        val generos = runCatching { AddonStore.info(m) }.getOrNull()?.genres.orEmpty()
        while (true) {
            delay(10_000)
            if (player.isPlaying) Historico.somar(context, m, generos, 10)
        }
    }
}

private fun tempo(s: Int) = if (s >= 3600) "${s / 3600}h ${s % 3600 / 60}min" else "${s / 60}min"

@Composable
fun RetrospectivaFilmes(onClose: () -> Unit) {
    val context = LocalContext.current
    val j = remember { Historico.ler(context) }
    fun objetos(nome: String) = j.optJSONObject(nome)?.let { o -> o.keys().asSequence().map { it to o.get(it) }.toList() }.orEmpty()
    val titulos = objetos("titulos").mapNotNull { it.second as? JSONObject }.sortedByDescending { it.optInt("s") }
    val generos = objetos("generos").map { it.first to (it.second as Number).toInt() }.sortedByDescending { it.second }.take(5)

    androidx.compose.ui.window.Dialog(onClose, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF4A0409), Color.Black)))
                .systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        ) {
            TextButton(onClick = onClose, Modifier.tvFocus()) { Text("✕ Fechar", color = Color.White) }
            Text("Seu ano de filmes", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
            if (j.optInt("total") == 0) {
                Text("Ainda não há nada. A contagem começa agora, conforme você assiste.", color = Color(0xFFCCCCCC), modifier = Modifier.padding(top = 12.dp))
            } else {
                Text(tempo(j.optInt("total")), color = VERMELHO, fontSize = 54.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 16.dp))
                Text("assistidos · ${titulos.count { it.optString("tipo") == "movie" }} filmes · ${titulos.count { it.optString("tipo") == "series" }} séries · ${j.optJSONObject("dias")?.length() ?: 0} dias com sessão",
                    color = Color.White, fontSize = 13.sp)
                Text("Mais assistidos", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 24.dp, bottom = 6.dp))
                titulos.take(5).forEachIndexed { i, t ->
                    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        NumeroTop(i + 1)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(t.optString("nome"), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(tempo(t.optInt("s")), color = Color(0xFFAAAAAA), fontSize = 12.sp)
                        }
                    }
                }
                if (generos.isNotEmpty()) Text("Gêneros favoritos", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 24.dp, bottom = 6.dp))
                generos.forEach { (nome, s) ->
                    Text(nome, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                    Box(Modifier.fillMaxWidth(s.toFloat() / generos.first().second).height(8.dp).clip(CANTO).background(VERMELHO))
                }
            }
        }
    }
}

// ================================================================ 6. conquistas gamer

private class Conquista(val icone: String, val nome: String, val como: String, val feito: Int, val meta: Int) {
    val ganha get() = feito >= meta
}

private object Trofeus {
    private fun prefs(context: Context) = context.getSharedPreferences(Profiles.name("trofeus"), Context.MODE_PRIVATE)

    fun tempos(context: Context): Map<String, Int> = prefs(context).all
        .filterKeys { it.startsWith("t:") }.map { it.key.removePrefix("t:") to (it.value as? Int ?: 0) }.toMap()

    fun dias(context: Context): Int = prefs(context).getStringSet("dias", emptySet()).orEmpty().size

    fun somar(context: Context, url: String, segundos: Int) {
        val p = prefs(context)
        val hoje = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        p.edit().putInt("t:$url", p.getInt("t:$url", 0) + segundos)
            .putStringSet("dias", p.getStringSet("dias", emptySet()).orEmpty() + hoje).apply()
    }

    fun lista(context: Context, favoritos: Int): List<Conquista> {
        val t = tempos(context)
        val total = t.values.sum()
        return listOf(
            Conquista("🎮", "Primeira partida", "Jogue por 1 minuto", total, 60),
            Conquista("⏱️", "Aquecendo", "1 hora de jogo no total", total, 3_600),
            Conquista("🔥", "Viciado", "10 horas de jogo no total", total, 36_000),
            Conquista("🧭", "Explorador", "Jogue 5 jogos diferentes", t.size, 5),
            Conquista("🌎", "Colecionador", "Jogue 15 jogos diferentes", t.size, 15),
            Conquista("📅", "Fiel", "Jogue em 7 dias diferentes", dias(context), 7),
            Conquista("❤️", "Curador", "Tenha 5 jogos favoritos", favoritos, 5),
            Conquista("👑", "Mestre de um jogo", "3 horas no mesmo jogo", t.values.maxOrNull() ?: 0, 10_800),
        )
    }

    fun medalha(segundos: Int) = when { segundos >= 18_000 -> "🥇"; segundos >= 3_600 -> "🥈"; segundos >= 600 -> "🥉"; else -> "" }
}

/** Conta o tempo de jogo e avisa quando sai uma conquista nova. */
@Composable
private fun ContarJogo(url: String, favoritos: Int) {
    val context = LocalContext.current
    LaunchedEffect(url) {
        var antes = Trofeus.lista(context, favoritos).filter { it.ganha }.map { it.nome }
        while (true) {
            delay(10_000)
            if (!Janelinha.naTela) continue
            Trofeus.somar(context, url, 10)
            val agora = Trofeus.lista(context, favoritos).filter { it.ganha }
            agora.filter { it.nome !in antes }.forEach {
                com.aurora.music.ui.Avisos.mostrar("🏆 Conquista: ${it.nome}")
            }
            antes = agora.map { it.nome }
        }
    }
}

@Composable
private fun ConquistasDialog(favoritos: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    val lista = remember { Trofeus.lista(context, favoritos) }
    val tempos = remember { Trofeus.tempos(context) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { com.aurora.music.ui.Escurecer(); Text("Conquistas ${lista.count { it.ganha }}/${lista.size}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                lista.forEach { c ->
                    Row(Modifier.padding(vertical = 6.dp).graphicsLayer { alpha = if (c.ganha) 1f else .5f }, verticalAlignment = Alignment.CenterVertically) {
                        Text(c.icone, fontSize = 26.sp)
                        Column(Modifier.padding(start = 10.dp).weight(1f)) {
                            Text(c.nome + if (c.ganha) " ✓" else "", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(c.como, fontSize = 11.sp)
                            LinearProgressIndicator(progress = { (c.feito.toFloat() / c.meta).coerceIn(0f, 1f) }, color = VERMELHO, modifier = Modifier.fillMaxWidth().height(3.dp))
                        }
                    }
                }
                if (tempos.isNotEmpty()) Text("Tempo por jogo", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                tempos.entries.sortedByDescending { it.value }.take(10).forEach { (url, s) ->
                    val nome = CATALOGO.firstOrNull { it.url == url }?.nome ?: url
                    Text("${Trofeus.medalha(s)} $nome: ${tempo(s)}", fontSize = 13.sp)
                }
                Text("Medalhas por jogo: 🥉 10 min · 🥈 1 h · 🥇 5 h", fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Fechar") } },
    )
}

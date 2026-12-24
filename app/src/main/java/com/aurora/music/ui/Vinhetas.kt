package com.aurora.music.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import android.graphics.*
import com.aurora.music.R
import kotlin.math.*

const val VINHETA_SEGUNDOS = 6f
const val VINHETA_TAXA = 22050

/** Notas curtas para cada abertura: subindo e alegres no Kids, um acorde grave e brilhante na prata. */
fun somDaVinheta(kids: Boolean): ShortArray {
    val pcm = FloatArray((VINHETA_TAXA * VINHETA_SEGUNDOS).toInt())
    fun nota(inicio: Float, hz: Float, dura: Float, forca: Float) {
        val a = (inicio * VINHETA_TAXA).toInt()
        for (i in 0 until (dura * VINHETA_TAXA).toInt()) {
            if (a + i >= pcm.size) break
            val t = i / VINHETA_TAXA.toFloat()
            val volume = min(1f, t * 60) * exp(-3f * t / dura)
            pcm[a + i] += forca * volume * (sin(2 * PI.toFloat() * hz * t) + .3f * sin(4 * PI.toFloat() * hz * t))
        }
    }
    if (kids) floatArrayOf(523f, 587f, 659f, 698f, 784f, 880f, 988f, 1047f, 1319f).forEachIndexed { i, hz -> nota(.25f + i * .22f, hz, .7f, .22f) }
    else {
        floatArrayOf(65f, 130f, 196f).forEach { nota(.1f, it, 3.2f, .2f) }
        floatArrayOf(262f, 392f, 523f, 784f).forEach { nota(2.4f, it, 2.6f, .16f) }
    }
    return ShortArray(pcm.size) { (pcm[it].coerceIn(-1f, 1f) * 28_000).toInt().toShort() }
}

private fun trecho(t: Float, de: Float, ate: Float) = ((t - de) / (ate - de)).coerceIn(0f, 1f)

/** Passa do ponto e volta, como um brinquedo caindo. */
private fun quicar(p: Float): Float { val q = p - 1; return 1 + 2.7f * q * q * q + 1.7f * q * q }

private val CORES = intArrayOf(0xFFFFC400.toInt(), 0xFF29B6F6.toInt(), 0xFFFF8A00.toInt(), 0xFF26D07C.toInt(), 0xFFB04DFF.toInt())

private fun listras(cor: Int) = LinearGradient(
    0f, 0f, 24f, 24f, intArrayOf(cor, cor, 0xFFFF6EBE.toInt(), 0xFFFF6EBE.toInt()),
    floatArrayOf(0f, .65f, .65f, 1f), Shader.TileMode.REPEAT,
)

private fun bolinhas(cor: Int): Shader {
    val b = Bitmap.createBitmap(28, 28, Bitmap.Config.ARGB_8888)
    android.graphics.Canvas(b).apply {
        drawColor(cor)
        drawCircle(14f, 14f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1E9BE8.toInt() })
    }
    return BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
}

private val ESTAMPAS: List<Shader> by lazy { CORES.mapIndexed { i, cor -> if (i % 2 == 0) listras(cor) else bolinhas(cor) } }

private fun escurecer(cor: Int) = Color.rgb(Color.red(cor) * 6 / 10, Color.green(cor) * 6 / 10, Color.blue(cor) * 6 / 10)

/** Kids: letras 3D caem e dançam. */
private fun kids(c: android.graphics.Canvas, p: Paint, t: Float) {
    c.drawColor(0xFFFF3D00.toInt())
    for (i in 0 until 6) {
        p.shader = ESTAMPAS[i % ESTAMPAS.size]
        val x = floatArrayOf(190f, 1390f, 260f, 1330f, 520f, 1120f)[i]
        val y = floatArrayOf(170f, 190f, 690f, 660f, 90f, 830f)[i] + 18f * sin(t * 2 + i)
        val r = (22f + (i % 3) * 8) * trecho(t, .1f, .7f)
        c.save()
        c.rotate(t * 35 + i * 31, x, y)
        if (i % 2 == 0) c.drawCircle(x, y, r, p) else c.drawRoundRect(x - r, y - r, x + r, y + r, 8f, 8f, p)
        c.restore()
    }
    p.textSize = 290f
    p.textAlign = Paint.Align.LEFT
    var n = 0
    listOf("panda" to 370f, "play" to 620f).forEach { (palavra, base) ->
        var x = 800f - p.measureText(palavra) / 2
        palavra.forEachIndexed { i, letra ->
            val texto = letra.toString()
            val largura = p.measureText(texto)
            val chega = trecho(t, .25f + n * .22f, .85f + n * .22f)
            if (chega > 0f) {
                // a palavra sobe em diagonal, como na referência
                val y = base + (palavra.length / 2f - i) * 22f - (1 - quicar(chega)) * 650f + 9f * sin(t * 5 + n)
                c.save()
                c.rotate((if (n % 2 == 0) -10f else 6f) + 3f * sin(t * 3 + n), x + largura / 2, y - 90f)
                p.shader = null
                p.color = escurecer(CORES[n % CORES.size])
                for (k in 20 downTo 2 step 2) c.drawText(texto, x + k, y + k, p)
                p.color = Color.WHITE
                p.shader = ESTAMPAS[n % ESTAMPAS.size]
                c.drawText(texto, x, y, p)
                c.restore()
            }
            x += largura + 4f
            n++
        }
    }
    p.shader = null
}

private val METAL = intArrayOf(0xFF8A9099.toInt(), 0xFFF5F7FA.toInt(), 0xFFAAB0BA.toInt(), 0xFFFFFFFF.toInt(), 0xFF8A9099.toInt())

/** Principal: fundo preto, o urso surge em prata e depois o nome. */
private fun prata(c: android.graphics.Canvas, p: Paint, logo: Bitmap, t: Float) {
    c.drawColor(Color.BLACK)
    val entra = trecho(t, .1f, 1.4f).let { 1 - (1 - it).pow(3) }
    val area = RectF(610f, 140f, 990f, 520f)
    c.save()
    c.scale(.9f + .1f * entra, .9f + .1f * entra, area.centerX(), area.centerY())
    // reflexo de vidro nas bordas, que some quando o urso assenta
    val vidro = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4f }
    listOf(-7f to 0xFF00C8FF.toInt(), 7f to 0xFFFF9A3D.toInt()).forEach { (dx, cor) ->
        vidro.color = cor
        vidro.alpha = (160 * entra * (1 - trecho(t, .9f, 2.2f))).toInt()
        c.drawOval(RectF(area).apply { offset(dx * (2 - entra), 0f) }, vidro)
    }
    val camada = c.saveLayerAlpha(area, (255 * entra).toInt())
    val cinza = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    cinza.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply {
        setSaturation(0f)
        postConcat(ColorMatrix().apply { setScale(1.15f, 1.15f, 1.17f, 1f) })
    })
    c.drawBitmap(logo, null, area, cinza)
    c.drawRect(area, Paint().apply {
        shader = LinearGradient(area.left, area.top, area.right, area.bottom, METAL, null, Shader.TileMode.CLAMP)
        xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
    })
    val x = 300f + 1000f * trecho(t, 1.2f, 2.6f)
    c.drawRect(area, Paint().apply {
        shader = LinearGradient(x, 140f, x + 150f, 230f, intArrayOf(0, 0xB0FFFFFF.toInt(), 0), null, Shader.TileMode.CLAMP)
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    })
    c.restoreToCount(camada)
    c.restore()
    val nome = trecho(t, 2.4f, 3.5f)
    if (nome > 0f) {
        p.textAlign = Paint.Align.CENTER
        p.textSize = 92f
        p.letterSpacing = .22f
        p.color = Color.WHITE
        p.shader = LinearGradient(440f, 0f, 1160f, 0f, METAL, null, Shader.TileMode.CLAMP)
        p.alpha = (255 * nome).toInt()
        c.drawText("PANDA PLAY", 810f, 690f + 18f * (1 - nome), p)
        p.shader = null
        p.alpha = 255
        p.letterSpacing = 0f
    }
}

/** Desenha numa tela de 1600 x 900 que se ajusta a qualquer aparelho. */
@Composable
fun Vinheta(infantil: Boolean, t: Float) {
    val context = LocalContext.current
    val logo = remember { BitmapFactory.decodeResource(context.resources, R.drawable.panda_logo) }
    val pincel = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = runCatching { ResourcesCompat.getFont(context, R.font.gotham_black) }.getOrNull() }
    }
    Canvas(Modifier.fillMaxSize()) {
        val escala = minOf(size.width / 1600f, size.height / 900f)
        drawIntoCanvas {
            val c = it.nativeCanvas
            // o fundo cobre a tela inteira, sem faixas pretas em pé
            c.drawColor(if (infantil) 0xFFFF3D00.toInt() else Color.BLACK)
            c.save()
            c.translate((size.width - 1600f * escala) / 2, (size.height - 900f * escala) / 2)
            c.scale(escala, escala)
            c.clipRect(0f, 0f, 1600f, 900f)
            pincel.alpha = 255
            if (infantil) kids(c, pincel, t) else prata(c, pincel, logo, t)
            c.restore()
        }
    }
}

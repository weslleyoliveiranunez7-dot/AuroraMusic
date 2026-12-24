package com.aurora.music.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.aurora.music.library.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.Color as AColor

/**
 * Capa grande para a tela Tocando agora.
 * [soft] é uma versão minúscula (32 px) usada como fundo: ao esticar na tela ela já fica desfocada,
 * em qualquer versão do Android e sem custo de blur.
 */
data class CoverData(
    val image: ImageBitmap?,
    val soft: ImageBitmap?,
    val accent: Color,
)

object CoverLoader {
    val DEFAULT_ACCENT = Color(0xFF7C3AED)

    // Capas grandes pesam (~4 MB cada); guarda só as últimas.
    private val cache = LruCache<Long, CoverData>(com.aurora.music.Leve.cache(4))

    fun get(id: Long): CoverData? = cache.get(id)

    suspend fun load(context: Context, track: Track, px: Int): CoverData {
        cache.get(track.id)?.let { return it }
        val data = withContext(Dispatchers.IO) { decode(track, px) }
        cache.put(track.id, data) // guarda também "sem capa" para não tentar de novo
        return data
    }

    private fun decode(track: Track, px: Int): CoverData {
        val src = track.coverUri?.path?.let { decodeSampled(it, px) }
            ?: return CoverData(null, null, DEFAULT_ACCENT)
        val small = Bitmap.createScaledBitmap(src, 32, 32, true)
        return CoverData(src.asImageBitmap(), small.asImageBitmap(), accentOf(small))
    }

    /** Cor de destaque: matiz mais presente (ponderado por saturação e brilho), com brilho/saturação garantidos. */
    private fun accentOf(small: Bitmap): Color {
        val w = small.width
        val h = small.height
        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)

        val weight = FloatArray(12)
        val hueSum = FloatArray(12)
        val satSum = FloatArray(12)
        val valSum = FloatArray(12)
        val hsv = FloatArray(3)
        for (p in pixels) {
            AColor.colorToHSV(p, hsv)
            val s = hsv[1]
            val v = hsv[2]
            if (s < 0.2f || v < 0.2f) continue
            val wgt = s * v
            val bin = (hsv[0] / 30f).toInt().coerceIn(0, 11)
            weight[bin] += wgt
            hueSum[bin] += hsv[0] * wgt
            satSum[bin] += s * wgt
            valSum[bin] += v * wgt
        }
        val best = weight.indices.maxByOrNull { weight[it] } ?: return DEFAULT_ACCENT
        if (weight[best] < 12f) return DEFAULT_ACCENT // capa quase cinza/escura

        val hue = hueSum[best] / weight[best]
        val sat = (satSum[best] / weight[best]).coerceAtLeast(0.55f)
        val value = (valSum[best] / weight[best]).coerceIn(0.6f, 0.95f)
        return Color(AColor.HSVToColor(floatArrayOf(hue, sat, value)))
    }
}

/** Carrega a capa da faixa (null se não há faixa). Use dentro de um bloco com chave por faixa. */
@Composable
fun rememberCover(track: Track?, px: Int): State<CoverData?> {
    val context = LocalContext.current
    return produceState<CoverData?>(
        initialValue = track?.let { CoverLoader.get(it.id) },
        key1 = track?.id,
        key2 = px,
    ) {
        value = if (track == null) null else CoverLoader.get(track.id) ?: CoverLoader.load(context, track, px)
    }
}

/** Decodifica já no tamanho necessário (nunca a imagem cheia). */
internal fun decodeSampled(path: String, px: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (bounds.outWidth > 0 && bounds.outWidth / (sample * 2) >= px) sample *= 2
    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
        inSampleSize = sample
        if (com.aurora.music.Leve.on) inPreferredConfig = Bitmap.Config.RGB_565
    })
}.getOrNull()

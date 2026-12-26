package com.aurora.music.ui.dj

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteOrder
import kotlin.math.*

enum class Curva(val nome: String) { SUAVE("Crossfade suave"), LINEAR("Fade"), SOBRE("Sobrepor"), CORTE("Corte"), MINHA("Desenhada") }

/** Volumes (saindo, entrando) no ponto t de 0 a 1 da transição. */
fun ganhos(c: Curva, t: Float): Pair<Float, Float> = when (c) {
    Curva.SUAVE -> cos(t * PI.toFloat() / 2) to sin(t * PI.toFloat() / 2)
    Curva.LINEAR -> (1 - t) to t
    Curva.SOBRE -> min(1f, (1 - t) * 4) to min(1f, t * 4)
    Curva.CORTE -> if (t < .5f) 1f to 0f else 0f to 1f
    Curva.MINHA -> (1 - t) to t // os pontos desenhados vêm em Mix
}

/** Volumes considerando a curva desenhada. */
fun volumes(c: Curva, t: Float, sai: FloatArray, entra: FloatArray) =
    if (c == Curva.MINHA) naCurva(sai, t) to naCurva(entra, t) else ganhos(c, t)

fun curvaPadrao(saindo: Boolean) = FloatArray(7) { if (saindo) 1 - it / 6f else it / 6f }

/** Decodifica o trecho [de, ate) em estéreo 44,1 kHz e entrega amostra por amostra. */
fun decodificar(c: Context, uri: Uri, de: Double, ate: Double, saida: (Short, Short) -> Unit) {
    if (ate <= de) return
    val ex = MediaExtractor()
    var codec: MediaCodec? = null
    try {
        ex.setDataSource(c, uri, null)
        val faixa = (0 until ex.trackCount).first { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("audio/") }
        val fmt = ex.getTrackFormat(faixa)
        ex.selectTrack(faixa)
        ex.seekTo((de * 1_000_000).toLong(), MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        val dec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
        codec = dec
        dec.configure(fmt, null, null, 0)
        dec.start()
        var taxa = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var canais = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        val info = MediaCodec.BufferInfo()
        var fimEntrada = false
        var proximo = de // tempo da próxima amostra de saída
        while (proximo < ate) {
            if (!fimEntrada) {
                val i = dec.dequeueInputBuffer(5_000)
                if (i >= 0) {
                    val n = ex.readSampleData(dec.getInputBuffer(i)!!, 0)
                    if (n < 0) {
                        dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        fimEntrada = true
                    } else {
                        dec.queueInputBuffer(i, 0, n, ex.sampleTime, 0)
                        ex.advance()
                    }
                }
            }
            val o = dec.dequeueOutputBuffer(info, 5_000)
            if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                taxa = dec.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                canais = dec.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else if (o >= 0) {
                val buf = dec.getOutputBuffer(o)!!
                buf.position(info.offset)
                buf.limit(info.offset + info.size)
                val s = buf.order(ByteOrder.nativeOrder()).asShortBuffer()
                val quadros = s.remaining() / canais
                val inicio = info.presentationTimeUs / 1_000_000.0
                while (proximo < ate) {
                    val q = ((proximo - inicio) * taxa).toInt().coerceAtLeast(0)
                    if (q >= quadros) break
                    saida(s.get(q * canais), s.get(q * canais + if (canais > 1) 1 else 0))
                    proximo += 1.0 / TAXA
                }
                dec.releaseOutputBuffer(o, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
        }
    } finally {
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        ex.release()
    }
}

class Analise(val onda: FloatArray, val bpm: Int, val tom: Tom?)

/** Onda (volume a cada 10 ms), BPM estimado pela repetição dos ataques e tom. [copia] recebe o áudio decodificado. */
fun analisar(c: Context, uri: Uri, duracao: Double, copia: ((Short, Short) -> Unit)? = null): Analise {
    val onda = ArrayList<Float>()
    var pico = 0
    var n = 0
    // para o tom: até 2 min em mono a 11 kHz
    val mono = FloatArray(11_025 * 120)
    var nMono = 0
    var soma4 = 0f
    var i4 = 0
    decodificar(c, uri, 0.0, duracao) { e, d ->
        copia?.invoke(e, d)
        soma4 += (e + d) / 65536f
        if (++i4 == 4) { if (nMono < mono.size) mono[nMono++] = soma4 / 4; soma4 = 0f; i4 = 0 }
        pico = maxOf(pico, abs(e.toInt()), abs(d.toInt()))
        if (++n == TAXA / 100) { onda += pico / 32768f; pico = 0; n = 0 }
    }
    val ataques = FloatArray(onda.size) { if (it == 0) 0f else max(0f, onda[it] - onda[it - 1]) }
    // atraso em blocos de 10 ms: 33 = 180 BPM, 86 = 70 BPM
    val melhor = (33..86).maxByOrNull { atraso ->
        var soma = 0f
        for (i in atraso until ataques.size) soma += ataques[i] * ataques[i - atraso]
        soma / max(1, ataques.size - atraso)
    } ?: 50
    return Analise(onda.toFloatArray(), (6000f / melhor).roundToInt(), estimarTom(mono.copyOf(nMono), 11_025))
}

class Mix(val a: Uri, val b: Uri, val saiA: Double, val entraB: Double, val dur: Int, val curva: Curva, val trocaGrave: Boolean,
    val ritmo: Float = 1f, val bpmA: Int = 120, val eco: Boolean = false, val filtro: Boolean = false,
    val sai: FloatArray = curvaPadrao(true), val entra: FloatArray = curvaPadrao(false))

/** Muda o andamento sem mudar o tom: emenda pedaços nos pontos mais parecidos (WSOLA). */
fun esticar(origem: ShortArray, r: Float, quadros: Int): ShortArray {
    val passo = 1024
    val saida = ShortArray(quadros * 2)
    val total = origem.size / 2
    var anterior = 0
    var bloco = 0
    while (bloco * passo < quadros) {
        val ideal = (bloco * passo * r).toInt()
        var melhor = ideal
        if (bloco > 0) {
            var nota = -Float.MAX_VALUE
            val seguir = anterior + passo
            for (p in maxOf(0, ideal - 512)..ideal + 512 step 8) {
                if (p + passo >= total || seguir + passo >= total) break
                var soma = 0f
                for (i in 0 until passo step 8) soma += origem[(p + i) * 2].toFloat() * origem[(seguir + i) * 2]
                if (soma > nota) { nota = soma; melhor = p }
            }
        }
        for (i in 0 until passo) {
            val q = bloco * passo + i
            val de = melhor + i
            val velho = anterior + passo + i
            if (q >= quadros || de >= total) break
            val peso = if (bloco == 0 || velho >= total) 1f else i / passo.toFloat()
            for (l in 0..1) {
                val fim = if (peso < 1f) origem[velho * 2 + l] * (1 - peso) else 0f
                saida[q * 2 + l] = (origem[de * 2 + l] * peso + fim).toInt().toShort()
            }
        }
        anterior = melhor
        bloco++
    }
    return saida
}

/** Gera A até o ponto de saída, a transição e depois B. Serve para a prévia e para exportar. */
fun renderizar(c: Context, m: Mix, antes: Double, depois: Double, saida: (Short, Short) -> Unit) {
    decodificar(c, m.a, max(0.0, m.saiA - antes), m.saiA, saida)
    val usado = transicao(c, m, saida)
    decodificar(c, m.b, m.entraB + usado, m.entraB + usado + depois, saida)
}

/** Só a transição. Devolve quantos segundos de B ela consumiu. */
fun transicao(c: Context, m: Mix, saida: (Short, Short) -> Unit): Double {
    val total = m.dur * TAXA
    fun trecho(u: Uri, de: Double, segundos: Double): ShortArray {
        val v = ShortArray((segundos * TAXA).toInt() * 2)
        var i = 0
        decodificar(c, u, de, de + segundos) { e, d -> if (i < v.size - 1) { v[i++] = e; v[i++] = d } }
        return v
    }
    val a = trecho(m.a, m.saiA, m.dur.toDouble())
    val usado = m.dur * m.ritmo.toDouble() // quanto de B a transição consome
    val b = if (m.ritmo == 1f) trecho(m.b, m.entraB, usado) else esticar(trecho(m.b, m.entraB, usado + .1), m.ritmo, total)
    // eco de 3/4 de batida e passa-altas, só na música que sai
    val atraso = (TAXA * 45 / m.bpmA).coerceAtLeast(1)
    val memoria = FloatArray(atraso * 2)
    val baixos = FloatArray(2)
    val k = (1 - exp(-2 * PI * 200 / TAXA)).toFloat() // passa-baixa em 200 Hz
    val graveA = FloatArray(2)
    val graveB = FloatArray(2)
    val par = ShortArray(2)
    for (q in 0 until total) {
        val t = q.toFloat() / total
        val (ga, gb) = volumes(m.curva, t, m.sai, m.entra)
        // troca de grave: o grave de A sai e o de B entra no meio da transição
        val passou = ((t - .4f) * 5f).coerceIn(0f, 1f)
        for (lado in 0..1) {
            var x = a[q * 2 + lado].toFloat()
            var y = b[q * 2 + lado].toFloat()
            graveA[lado] += k * (x - graveA[lado])
            graveB[lado] += k * (y - graveB[lado])
            if (m.filtro) {
                baixos[lado] += (.002f + .25f * t * t) * (x - baixos[lado])
                x -= baixos[lado] * t
            }
            if (m.eco) {
                val i = (q % atraso) * 2 + lado
                val repetido = memoria[i]
                memoria[i] = x * t + repetido * .5f
                x += repetido
            }
            if (m.trocaGrave) {
                x -= graveA[lado] * passou
                y -= graveB[lado] * (1 - passou)
            }
            par[lado] = (x * ga + y * gb).coerceIn(-32768f, 32767f).toInt().toShort()
        }
        saida(par[0], par[1])
    }
    return usado
}

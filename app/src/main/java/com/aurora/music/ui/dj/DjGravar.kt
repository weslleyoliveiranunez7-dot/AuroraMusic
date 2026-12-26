package com.aurora.music.ui.dj

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class Formato(val nome: String, val ext: String, val mime: String) {
    WAV("WAV", "wav", "audio/wav"),
    FLAC("FLAC", "flac", "audio/flac"),
    AAC("AAC", "m4a", "audio/mp4"),
}

private fun cabecalhoWav(bytes: Int): ByteArray {
    val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
    h.put("RIFF".toByteArray()).putInt(36 + bytes).put("WAVEfmt ".toByteArray()).putInt(16)
    h.putShort(1).putShort(2).putInt(TAXA).putInt(TAXA * 4).putShort(4).putShort(16)
    h.put("data".toByteArray()).putInt(bytes)
    return h.array()
}

/** Recebe amostra por amostra e escreve o arquivo, sem guardar o áudio na memória. */
private class Codificador(private val formato: Formato, private val arquivo: File) {
    private val bloco = ByteArray(8192)
    private var cheio = 0
    private var total = 0L // bytes PCM já entregues
    private val wavOuFlac = if (formato == Formato.AAC) null else arquivo.outputStream().buffered()
    private var codec: MediaCodec? = null
    private var muxer: MediaMuxer? = null
    private var faixa = -1
    private val info = MediaCodec.BufferInfo()
    private var semCabecalho = true

    init {
        if (formato == Formato.WAV) wavOuFlac!!.write(ByteArray(44))
        else {
            val mime = if (formato == Formato.AAC) MediaFormat.MIMETYPE_AUDIO_AAC else MediaFormat.MIMETYPE_AUDIO_FLAC
            val f = MediaFormat.createAudioFormat(mime, TAXA, 2)
            f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            if (formato == Formato.AAC) {
                f.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                f.setInteger(MediaFormat.KEY_BIT_RATE, 192_000)
                muxer = MediaMuxer(arquivo.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            } else f.setInteger(MediaFormat.KEY_FLAC_COMPRESSION_LEVEL, 5)
            codec = MediaCodec.createEncoderByType(mime).apply {
                configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
        }
    }

    fun amostra(e: Short, d: Short) {
        for (v in intArrayOf(e.toInt(), d.toInt())) {
            bloco[cheio++] = v.toByte()
            bloco[cheio++] = (v shr 8).toByte()
        }
        if (cheio == bloco.size) despejar()
    }

    private fun despejar() {
        val cod = codec
        if (cod == null) {
            wavOuFlac!!.write(bloco, 0, cheio)
            total += cheio
        } else {
            var de = 0
            while (de < cheio) {
                val i = cod.dequeueInputBuffer(10_000)
                if (i >= 0) {
                    val buf = cod.getInputBuffer(i)!!
                    buf.clear()
                    val n = minOf(buf.remaining(), cheio - de)
                    buf.put(bloco, de, n)
                    cod.queueInputBuffer(i, 0, n, total / 4 * 1_000_000 / TAXA, 0)
                    de += n
                    total += n
                }
                drenar(false)
            }
        }
        cheio = 0
    }

    private fun drenar(ateOFim: Boolean) {
        val cod = codec ?: return
        var esperas = 0
        while (true) {
            val o = cod.dequeueOutputBuffer(info, if (ateOFim) 10_000 else 0)
            if (o == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!ateOFim) return
                check(++esperas < 500) { "o codificador não terminou" }
            } else if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                muxer?.let { faixa = it.addTrack(cod.outputFormat); it.start() }
            } else if (o >= 0) {
                val buf = cod.getOutputBuffer(o)!!
                buf.position(info.offset)
                buf.limit(info.offset + info.size)
                val config = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                val m = muxer
                if (m != null) {
                    if (!config && info.size > 0) m.writeSampleData(faixa, buf, info)
                } else if (info.size > 0) {
                    val dados = ByteArray(info.size)
                    buf.get(dados)
                    if (semCabecalho) {
                        // o arquivo precisa começar com "fLaC"; alguns aparelhos só o entregam no formato
                        if (!String(dados, 0, minOf(4, dados.size)).startsWith("fLaC")) {
                            cod.outputFormat.getByteBuffer("csd-0")?.duplicate()?.let { c ->
                                wavOuFlac!!.write(ByteArray(c.remaining()).also { c.get(it) })
                            }
                        }
                        semCabecalho = false
                    }
                    wavOuFlac!!.write(dados)
                }
                cod.releaseOutputBuffer(o, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
            }
        }
    }

    fun fechar() {
        despejar()
        codec?.let { cod ->
            var i = -1
            var tentativas = 0
            while (i < 0) {
                i = cod.dequeueInputBuffer(10_000)
                if (i < 0) { drenar(false); check(++tentativas < 500) { "o codificador travou" } }
            }
            cod.queueInputBuffer(i, 0, 0, total / 4 * 1_000_000 / TAXA, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            drenar(true)
        }
        muxer?.stop()
        wavOuFlac?.close()
        if (formato == Formato.WAV) RandomAccessFile(arquivo, "rw").use { it.write(cabecalhoWav(total.toInt())) }
    }

    fun soltar() {
        runCatching { codec?.release() }
        runCatching { muxer?.release() }
        runCatching { wavOuFlac?.close() }
    }
}

/** [produzir] entrega o áudio estéreo 44,1 kHz; o resultado vai para [destino] no formato escolhido. */
fun salvarAudio(c: Context, destino: Uri, formato: Formato, produzir: ((Short, Short) -> Unit) -> Unit) {
    val temp = File.createTempFile("mix", ".${formato.ext}", c.cacheDir)
    try {
        val cod = Codificador(formato, temp)
        try {
            produzir(cod::amostra)
            cod.fechar()
        } finally {
            cod.soltar()
        }
        c.contentResolver.openOutputStream(destino)!!.use { saida -> temp.inputStream().use { it.copyTo(saida) } }
    } finally {
        temp.delete()
    }
}

@Composable
fun BotoesExportar(nome: String, ativo: Boolean, onDestino: (Uri, Formato) -> Unit) {
    val wav = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(Formato.WAV.mime)) { if (it != null) onDestino(it, Formato.WAV) }
    val flac = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(Formato.FLAC.mime)) { if (it != null) onDestino(it, Formato.FLAC) }
    val aac = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(Formato.AAC.mime)) { if (it != null) onDestino(it, Formato.AAC) }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Formato.WAV to wav, Formato.FLAC to flac, Formato.AAC to aac).forEach { (f, abrir) ->
            OutlinedButton({ abrir.launch("$nome.${f.ext}") }, enabled = ativo) { Text("Salvar ${f.nome}") }
        }
    }
}

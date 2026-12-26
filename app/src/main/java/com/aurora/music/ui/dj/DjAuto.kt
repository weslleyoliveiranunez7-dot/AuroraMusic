package com.aurora.music.ui.dj

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.library.Track
import com.aurora.music.playback.PlaybackController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/** Faixa analisada: onde o som começa e termina, ritmo e tom. */
private class Item(val t: Track, val bpm: Int, val tom: Tom?, val ini: Double, val fim: Double)

private class Parado : RuntimeException()

private fun preparar(c: Context, t: Track): Item {
    val a = analisar(c, t.uri, t.durationMs / 1000.0)
    // pula o silêncio do começo e do fim
    val primeiro = a.onda.indexOfFirst { it > .03f }.coerceAtLeast(0)
    val ultimo = a.onda.indexOfLast { it > .03f }.let { if (it < 0) a.onda.size else it + 1 }
    return Item(t, a.bpm, a.tom, primeiro / 100.0, ultimo / 100.0)
}

/** Toca as faixas em sequência, emendando cada par com crossfade, troca de grave e BPM sincronizado. */
private fun renderizarSet(c: Context, itens: List<Item>, dur: Int, saida: (Short, Short) -> Unit) {
    var ini = itens.first().ini
    for (i in itens.indices) {
        val a = itens[i]
        val b = itens.getOrNull(i + 1)
        if (b == null) { decodificar(c, a.t.uri, ini, a.fim, saida); return }
        val sai = maxOf(ini, a.fim - dur)
        decodificar(c, a.t.uri, ini, sai, saida)
        val m = Mix(a.t.uri, b.t.uri, sai, b.ini, dur, Curva.SUAVE, true, razao(a.bpm, b.bpm), a.bpm)
        ini = b.ini + transicao(c, m, saida)
    }
}

private fun tocarSet(c: Context, itens: List<Item>, dur: Int, parar: AtomicBoolean) {
    val som = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
        .setAudioFormat(AudioFormat.Builder().setSampleRate(TAXA).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
        .setBufferSizeInBytes(TAXA * 4) // 1 s de folga para preparar a próxima transição
        .build()
    val bloco = ShortArray(4096)
    var n = 0
    try {
        som.play()
        renderizarSet(c, itens, dur) { e, d ->
            bloco[n++] = e
            bloco[n++] = d
            if (n == bloco.size) {
                if (parar.get()) throw Parado()
                som.write(bloco, 0, n)
                n = 0
            }
        }
        som.write(bloco, 0, n)
        som.stop()
    } catch (_: Parado) {
        som.pause()
    } finally {
        som.release()
    }
}

@Composable
fun AutoMix(locais: List<Track>) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var escolhidas by remember { mutableStateOf(listOf<Track>()) }
    var itens by remember { mutableStateOf(listOf<Item>()) }
    var dur by remember { mutableIntStateOf(8) }
    var status by remember { mutableStateOf("") }
    var ocupado by remember { mutableStateOf(false) }
    var tocando by remember { mutableStateOf<AtomicBoolean?>(null) }
    var escolher by remember { mutableStateOf(false) }
    fun parar() { tocando?.set(true); tocando = null }
    DisposableEffect(Unit) { onDispose { tocando?.set(true) } }

    Text("Escolha as músicas. A primeira abre o set; as outras são ordenadas por ritmo e tom.", color = Color.Gray, fontSize = 12.sp)
    OutlinedButton({ escolher = true }, enabled = !ocupado) { Text("Escolher músicas (${escolhidas.size})") }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(4, 8, 16).forEach { s -> FilterChip(dur == s, { parar(); dur = s }, { Text("$s s") }) }
    }
    Button(enabled = escolhidas.size >= 2 && !ocupado, onClick = {
        parar()
        ocupado = true
        val lista = escolhidas
        scope.launch {
            val prontos = withContext(Dispatchers.Default) {
                lista.mapIndexedNotNull { i, t ->
                    ensureActive()
                    withContext(Dispatchers.Main) { status = "Analisando ${i + 1}/${lista.size}: ${t.title}" }
                    runCatching { preparar(c, t) }.getOrNull()?.takeIf { it.fim - it.ini > 40 }
                }
            }
            itens = ordenar(prontos.map { it.bpm }, prontos.map { it.tom }).map { prontos[it] }
            status = if (itens.size < 2) "Preciso de pelo menos 2 músicas com mais de 40 s."
            else if (itens.size < lista.size) "${lista.size - itens.size} ficaram de fora (curtas ou ilegíveis)." else ""
            ocupado = false
        }
    }) { Text("Montar mix") }
    if (status.isNotEmpty()) Text(status, color = Color.White)
    if (itens.size < 2) Unit else {
        itens.forEachIndexed { i, x ->
            Text("${i + 1}. ${x.t.title}  ·  ${x.bpm} BPM  ·  ${x.tom?.nome ?: "?"}", color = Color.White, fontSize = 13.sp, maxLines = 1)
        }
        Button(enabled = !ocupado, onClick = {
            if (tocando != null) parar() else {
                PlaybackController.instance?.let { if (it.state.value.isPlaying) it.togglePlay() }
                val bandeira = AtomicBoolean(false)
                tocando = bandeira
                val lista = itens
                val d = dur
                scope.launch {
                    val r = withContext(Dispatchers.IO) { runCatching { tocarSet(c, lista, d, bandeira) } }
                    if (r.isFailure) status = "Falha ao tocar."
                    if (tocando === bandeira) tocando = null
                }
            }
        }) { Text(if (tocando != null) "Parar" else "Tocar o set") }
        BotoesExportar("panda-set", !ocupado) { destino, formato ->
            parar()
            ocupado = true
            status = "Exportando o set (pode demorar)..."
            val lista = itens
            val d = dur
            scope.launch {
                val r = withContext(Dispatchers.IO) { runCatching { salvarAudio(c, destino, formato) { renderizarSet(c, lista, d, it) } } }
                status = if (r.isSuccess) "Set salvo." else "Falha ao exportar."
                ocupado = false
            }
        }
    }

    if (escolher) AlertDialog(
        onDismissRequest = { escolher = false },
        confirmButton = { TextButton({ escolher = false }) { Text("Pronto") } },
        title = { Text("Músicas do aparelho") },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(locais, key = { it.id }) { t ->
                    val n = escolhidas.indexOf(t)
                    Text((if (n >= 0) "${n + 1} ✓ " else "") + t.title, Modifier.fillMaxWidth().clickable {
                        parar()
                        itens = emptyList()
                        escolhidas = if (n >= 0) escolhidas - t else escolhidas + t
                    }.padding(vertical = 12.dp), color = if (n >= 0) Color(0xFFE50914) else Color.Unspecified)
                }
            }
        },
    )
}

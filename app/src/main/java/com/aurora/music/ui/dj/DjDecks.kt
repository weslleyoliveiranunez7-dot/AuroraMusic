package com.aurora.music.ui.dj

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.library.Track
import com.aurora.music.playback.PlaybackController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.atan2

private const val MAXIMO = 7 * 60 // segundos por deck: a música inteira fica na memória
private const val QUADROS = 512

/** Toca a mesa sem parar em uma thread própria e, se pedido, grava o que sai. */
private class SaidaAoVivo(private val mesa: Mesa, private val temp: File) {
    @Volatile private var viva = true
    @Volatile var gravando = false
    private val linha = thread(name = "panda-dj") {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val minimo = AudioTrack.getMinBufferSize(TAXA, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val som = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(TAXA).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setBufferSizeInBytes(maxOf(minimo, QUADROS * 8))
            .apply { if (Build.VERSION.SDK_INT >= 26) setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY) }
            .build()
        val bloco = ShortArray(QUADROS * 2)
        val bytes = ByteArray(QUADROS * 4)
        var arquivo: java.io.OutputStream? = null
        try {
            som.play()
            while (viva) {
                mesa.render(bloco, QUADROS)
                som.write(bloco, 0, bloco.size)
                if (gravando) {
                    val out = arquivo ?: temp.outputStream().buffered().also { arquivo = it }
                    for (i in bloco.indices) {
                        bytes[i * 2] = bloco[i].toInt().toByte()
                        bytes[i * 2 + 1] = (bloco[i].toInt() shr 8).toByte()
                    }
                    out.write(bytes)
                } else {
                    arquivo?.close()
                    arquivo = null
                }
            }
        } finally {
            arquivo?.close()
            som.release()
        }
    }

    fun fechar() { viva = false; linha.join(500) }
}

/** Lê a gravação crua (PCM 16 bits estéreo) e entrega amostra por amostra. */
private fun lerGravacao(f: File, saida: (Short, Short) -> Unit) {
    f.inputStream().buffered().use { e ->
        val q = ByteArray(4)
        while (true) {
            var n = 0
            while (n < 4) { val r = e.read(q, n, 4 - n); if (r < 0) return; n += r }
            saida(
                ((q[0].toInt() and 255) or (q[1].toInt() shl 8)).toShort(),
                ((q[2].toInt() and 255) or (q[3].toInt() shl 8)).toShort(),
            )
        }
    }
}

private fun carregarSom(c: Context, t: Track): Pair<DeckMotor.Som, Analise> {
    val segundos = minOf(t.durationMs / 1000.0, MAXIMO.toDouble())
    val pcm = ShortArray(((segundos + 1) * TAXA).toInt() * 2)
    var n = 0
    val info = analisar(c, t.uri, segundos) { e, d -> if (n < pcm.size - 1) { pcm[n++] = e; pcm[n++] = d } }
    return DeckMotor.Som(pcm, n / 2) to info
}

@Composable
fun Decks(locais: List<Track>) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val mesa = remember { Mesa() }
    val gravacao = remember { File(c.filesDir, "dj_gravacao.pcm") }
    val saida = remember { SaidaAoVivo(mesa, gravacao) }
    DisposableEffect(Unit) {
        PlaybackController.instance?.let { if (it.state.value.isPlaying) it.togglePlay() }
        onDispose { saida.fechar() }
    }
    var tique by remember { mutableIntStateOf(0) } // redesenha posições e botões
    LaunchedEffect(Unit) { while (true) { delay(60); tique++ } }

    var gravando by remember { mutableStateOf(false) }
    var temGravacao by remember { mutableStateOf(gravacao.length() > 0) }
    var limpar by remember { mutableStateOf(false) }
    var escolhendo by remember { mutableStateOf<DeckMotor?>(null) }
    var status by remember { mutableStateOf("") }
    var ocupado by remember { mutableStateOf(false) }
    val nomes = remember { mutableStateMapOf<DeckMotor, String>() }
    val infos = remember { mutableStateMapOf<DeckMotor, Analise>() }

    Painel("A", mesa.a, nomes[mesa.a], infos[mesa.a], tique, !ocupado) { escolhendo = mesa.a }

    var cross by remember { mutableFloatStateOf(.5f) }
    Text("Crossfader  A ◄ ► B", color = Color.White, fontSize = 12.sp)
    Slider(cross, { cross = it; mesa.cross = it })

    Painel("B", mesa.b, nomes[mesa.b], infos[mesa.b], tique, !ocupado) { escolhendo = mesa.b }

    Text("Sampler", color = Color.White, fontSize = 18.sp)
    Text("Pad vazio grava o loop (ou um compasso) do deck escolhido.", color = Color.Gray, fontSize = 12.sp)
    var fonteA by remember { mutableStateOf(true) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(fonteA, { fonteA = true }, { Text("Do A") })
        FilterChip(!fonteA, { fonteA = false }, { Text("Do B") })
        FilterChip(limpar, { limpar = !limpar }, { Text("Limpar pad") })
    }
    mesa.pads.toList().chunked(4).forEachIndexed { linha, pads ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pads.forEachIndexed { col, pad ->
                val cheio = tique >= 0 && pad.som != null
                Button(
                    onClick = {
                        when {
                            limpar -> { pad.som = null; pad.pos = -1; limpar = false }
                            pad.som != null -> pad.pos = 0
                            else -> mesa.capturar(pad, if (fonteA) mesa.a else mesa.b)
                        }
                    },
                    modifier = Modifier.weight(1f).height(64.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (cheio) Color(0xFFE50914) else Color(0xFF26262E)),
                    contentPadding = PaddingValues(0.dp),
                ) { Text("${linha * 4 + col + 1}") }
            }
        }
    }

    Text("Gravação", color = Color.White, fontSize = 18.sp)
    Button(enabled = !ocupado, onClick = {
        gravando = !gravando
        saida.gravando = gravando
        if (!gravando) temGravacao = true
    }) { Text(if (gravando) "■ Parar gravação" else "● Gravar") }
    if (gravando) Text("Gravando... uma nova gravação substitui a anterior.", color = Color(0xFFE50914), fontSize = 12.sp)
    BotoesExportar("panda-dj", temGravacao && !gravando && !ocupado) { destino, formato ->
        ocupado = true
        status = "Salvando a gravação..."
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { salvarAudio(c, destino, formato) { lerGravacao(gravacao, it) } } }
            status = if (r.isSuccess) "Gravação salva." else "Falha ao salvar."
            ocupado = false
        }
    }
    if (status.isNotEmpty()) Text(status, color = Color.White)

    escolhendo?.let { deck ->
        var busca by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { escolhendo = null },
            confirmButton = { TextButton({ escolhendo = null }) { Text("Cancelar") } },
            title = { OutlinedTextField(busca, { busca = it }, label = { Text("Buscar no aparelho") }, singleLine = true) },
            text = {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(locais.filter { "${it.title} ${it.artist.orEmpty()}".contains(busca, true) }, key = { it.id }) { t ->
                        Text("${t.title} · ${t.artist.orEmpty()}", Modifier.fillMaxWidth().clickable {
                            escolhendo = null
                            ocupado = true
                            status = "Carregando ${t.title}..."
                            deck.descarregar() // libera a memória da música anterior antes de carregar
                            nomes.remove(deck)
                            infos.remove(deck)
                            scope.launch {
                                // OutOfMemoryError também cai aqui (aparelho com pouca memória)
                                val r = withContext(Dispatchers.Default) { runCatching { carregarSom(c, t) } }
                                r.onSuccess { (som, info) ->
                                    deck.efeitos.bpm = info.bpm
                                    deck.carregar(som)
                                    nomes[deck] = t.title
                                    infos[deck] = info
                                }
                                status = if (r.isSuccess) "" else "Não consegui carregar (arquivo ou falta de memória)."
                                ocupado = false
                            }
                        }.padding(vertical = 12.dp))
                    }
                }
            },
        )
    }
}

@Composable
private fun Painel(letra: String, d: DeckMotor, nome: String?, info: Analise?, tique: Int, ativo: Boolean, onEscolher: () -> Unit) {
    OutlinedButton(onEscolher, enabled = ativo, modifier = Modifier.fillMaxWidth()) {
        Text(if (nome == null) "Escolher música $letra" else "$letra: $nome", maxLines = 1)
    }
    val som = d.som ?: return
    if (info == null) return
    var pitch by remember(som) { mutableFloatStateOf(0f) }
    var volume by remember { mutableFloatStateOf(d.volume) }
    var forca by remember { mutableFloatStateOf(d.efeitos.forca) }
    var cue by remember(som) { mutableDoubleStateOf(0.0) }
    val pos = if (tique >= 0) d.pos else 0.0
    Text(
        "${"%.1f".format(info.bpm * (1 + pitch / 100))} BPM · tom ${info.tom?.nome ?: "?"} · ${(pos / TAXA).toInt()}/${som.quadros / TAXA} s",
        color = Color.Gray, fontSize = 12.sp,
    )
    Canvas(Modifier.fillMaxWidth().height(48.dp).pointerInput(som) {
        detectTapGestures { d.pular(it.x.toDouble() / size.width * som.quadros) }
    }) {
        val barras = 160
        for (i in 0 until barras) {
            val v = info.onda.getOrElse(i * info.onda.size / barras) { 0f } * size.height / 2
            val x = (i + .5f) * size.width / barras
            drawLine(Color.White.copy(alpha = .7f), Offset(x, size.height / 2 - v), Offset(x, size.height / 2 + v), size.width / barras * .6f)
        }
        val x = (pos / som.quadros.coerceAtLeast(1)).toFloat() * size.width
        drawLine(Color(0xFFE50914), Offset(x, 0f), Offset(x, size.height), 3.dp.toPx())
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.Center) {
        // disco: arraste em círculo para fazer scratch (uma volta = 1,8 s, como em 33 rpm)
        Canvas(Modifier.size(180.dp).pointerInput(d) {
            awaitEachGesture {
                var toque = awaitFirstDown()
                fun angulo() = atan2(toque.position.y - size.height / 2f, toque.position.x - size.width / 2f)
                var antes = angulo()
                d.pegar()
                try {
                    while (toque.pressed) {
                        toque.consume()
                        val agora = angulo()
                        var delta = agora - antes
                        if (delta > PI) delta -= (2 * PI).toFloat()
                        if (delta < -PI) delta += (2 * PI).toFloat()
                        antes = agora
                        d.girar(delta / (2 * PI) * 1.8 * TAXA)
                        toque = awaitPointerEvent().changes.firstOrNull { it.id == toque.id } ?: break
                    }
                } finally {
                    d.soltar()
                }
            }
        }) {
            val r = size.minDimension / 2
            drawCircle(Color(0xFF1B1B22), r)
            drawCircle(Color(0xFF33333D), r * .7f)
            drawCircle(Color(0xFFE50914), r * .28f)
            val a = (pos / (1.8 * TAXA) * 2 * PI).toFloat()
            drawLine(Color.White, center, center + Offset(kotlin.math.cos(a) * r * .95f, kotlin.math.sin(a) * r * .95f), 3.dp.toPx())
        }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({
            if (!d.tocando && d.pos >= som.quadros - 2) d.pular(0.0)
            d.tocando = !d.tocando
        }) { Text(if (d.tocando) "Pausar" else "Tocar") }
        OutlinedButton({ cue = d.pos }) { Text("Marcar cue") }
        OutlinedButton({ d.loop = null; d.pular(cue) }) { Text("Ir ao cue") }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Loop", color = Color.White)
        listOf(.25 to "¼", .5 to "½", 1.0 to "1", 2.0 to "2", 4.0 to "4", 8.0 to "8").forEach { (b, rotulo) ->
            val tam = b * TAXA * 60 / info.bpm.coerceAtLeast(1)
            val l = d.loop
            FilterChip(l != null && kotlin.math.abs(l.second - l.first - tam) < 1, { d.alternarLoop(b) }, { Text(rotulo) })
        }
    }
    Text("Velocidade ${"%+.1f".format(pitch)}%", color = Color.White, fontSize = 12.sp)
    Slider(pitch, { pitch = it; d.velocidade = 1 + it / 100 }, valueRange = -16f..16f)
    Text("Volume", color = Color.White, fontSize = 12.sp)
    Slider(volume, { volume = it; d.volume = it })
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Efeito.entries.forEach { e -> FilterChip(tique >= 0 && d.efeitos.liga(e), { d.efeitos.alternar(e) }, { Text(e.nome) }) }
    }
    Text("Força dos efeitos", color = Color.White, fontSize = 12.sp)
    Slider(forca, { forca = it; d.efeitos.forca = it })
}

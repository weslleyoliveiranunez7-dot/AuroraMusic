package com.aurora.music.ui.dj

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.library.Track
import com.aurora.music.playback.PlaybackController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val LIMITE = 120.0 // segundos: a mixagem inteira fica na memória

/** Um trecho na linha do tempo. Cada um é uma faixa. */
private data class Trecho(
    val id: Long, val nome: String, val de: Double, val ate: Double, val em: Double = 0.0,
    val vol: Float = 1f, val mudo: Boolean = false, val fade: Boolean = false, val inverso: Boolean = false,
) {
    val dur get() = ate - de
}

/** Soma todos os trechos em um só áudio, sem estourar o volume. */
private fun mixar(c: Context, trechos: List<Trecho>, uris: Map<Long, Uri>): ShortArray {
    val fim = trechos.maxOf { it.em + it.dur }.coerceAtMost(LIMITE)
    val saida = ShortArray((fim * TAXA).toInt() * 2)
    trechos.filter { !it.mudo }.forEach { t ->
        val uri = uris[t.id] ?: return@forEach
        val som = ShortArray((t.dur.coerceAtMost(LIMITE) * TAXA).toInt() * 2)
        var n = 0
        decodificar(c, uri, t.de, t.de + t.dur) { e, d -> if (n < som.size - 1) { som[n++] = e; som[n++] = d } }
        val quadros = n / 2
        val base = (t.em * TAXA).toInt()
        for (q in 0 until quadros) {
            val destino = (base + q) * 2
            if (destino + 1 >= saida.size) break
            val origem = (if (t.inverso) quadros - 1 - q else q) * 2
            val rampa = if (t.fade) (minOf(q, quadros - q) / (TAXA * 2f)).coerceAtMost(1f) else 1f
            for (l in 0..1) saida[destino + l] = (saida[destino + l] + som[origem + l] * t.vol * rampa).toInt().coerceIn(-32768, 32767).toShort()
        }
    }
    return saida
}

@Composable
fun Multifaixa(locais: List<Track>) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { c.getSharedPreferences("dj_multi", 0) }
    var trechos by remember {
        mutableStateOf(prefs.getString("trechos", "").orEmpty().lines().mapNotNull { linha ->
            val p = linha.split(";")
            val t = locais.firstOrNull { it.id == p[0].toLongOrNull() }
            if (p.size < 8 || t == null) null
            else runCatching {
                Trecho(t.id * 1000 + p[1].toLong(), t.title, p[2].toDouble(), p[3].toDouble(), p[4].toDouble(), p[5].toFloat(), p[6].toBoolean(), p[7].toBoolean(), p.getOrNull(8).toBoolean())
            }.getOrNull()
        })
    }
    // de qual música veio cada trecho
    val musica = remember { mutableStateMapOf<Long, Track>() }
    remember {
        prefs.getString("trechos", "").orEmpty().lines().forEach { linha ->
            val p = linha.split(";")
            val t = locais.firstOrNull { it.id == p[0].toLongOrNull() } ?: return@forEach
            p.getOrNull(1)?.toLongOrNull()?.let { musica[t.id * 1000 + it] = t }
        }
    }
    var passado by remember { mutableStateOf(listOf<List<Trecho>>()) }
    var futuro by remember { mutableStateOf(listOf<List<Trecho>>()) }
    var sel by remember { mutableStateOf<Long?>(null) }
    var escolher by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var ocupado by remember { mutableStateOf(false) }
    var som by remember { mutableStateOf<AudioTrack?>(null) }
    fun parar() { som?.release(); som = null }
    DisposableEffect(Unit) { onDispose { som?.release() } }

    fun guardar(lista: List<Trecho>) {
        prefs.edit().putString("trechos", lista.joinToString("\n") {
            "${musica[it.id]?.id};${it.id % 1000};${it.de};${it.ate};${it.em};${it.vol};${it.mudo};${it.fade};${it.inverso}"
        }).apply()
    }
    fun mudar(novo: List<Trecho>) {
        parar()
        passado = (passado + listOf(trechos)).takeLast(30)
        futuro = emptyList()
        trechos = novo
        guardar(novo)
    }
    fun novoId(t: Track): Long {
        var n = 1L
        while (musica.containsKey(t.id * 1000 + n)) n++
        musica[t.id * 1000 + n] = t
        return t.id * 1000 + n
    }
    fun uris() = musica.mapValues { it.value.uri }

    Text("Multifaixa (até 2 min)", color = Color.White, fontSize = 18.sp)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ escolher = true }) { Text("+ Faixa") }
        OutlinedButton(enabled = passado.isNotEmpty(), onClick = {
            parar(); futuro = futuro + listOf(trechos); trechos = passado.last(); passado = passado.dropLast(1); guardar(trechos)
        }) { Text("Desfazer") }
        OutlinedButton(enabled = futuro.isNotEmpty(), onClick = {
            parar(); passado = passado + listOf(trechos); trechos = futuro.last(); futuro = futuro.dropLast(1); guardar(trechos)
        }) { Text("Refazer") }
    }
    val escala = (trechos.maxOfOrNull { it.em + it.dur } ?: 30.0).coerceAtLeast(30.0)
    trechos.forEach { t ->
        Text("${t.nome}  ·  ${"%.1f".format(t.de)}–${"%.1f".format(t.ate)} s", color = if (sel == t.id) Color.White else Color.Gray, fontSize = 12.sp, maxLines = 1)
        Canvas(Modifier.fillMaxWidth().height(32.dp).background(Color(0xFF15151B)).clickable { sel = t.id }) {
            drawRect(
                if (t.mudo) Color.DarkGray else if (sel == t.id) Color(0xFFE50914) else Color(0xFF4FC3F7),
                Offset((t.em / escala).toFloat() * size.width, 0f), Size((t.dur / escala).toFloat() * size.width, size.height),
            )
        }
    }
    trechos.firstOrNull { it.id == sel }?.let { t ->
        fun trocar(x: Trecho) = mudar(trechos.map { if (it.id == x.id) x else it })
        val maximo = (musica[t.id]?.durationMs ?: 0L) / 1000.0
        listOf("Início", "Fim", "Posição").forEach { campo ->
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(campo, color = Color.White, modifier = Modifier.width(64.dp))
                listOf(-5.0, -0.1, 0.1, 5.0).forEach { p ->
                    OutlinedButton(contentPadding = PaddingValues(6.dp), onClick = {
                        trocar(when (campo) {
                            "Início" -> t.copy(de = (t.de + p).coerceIn(0.0, t.ate - .1))
                            "Fim" -> t.copy(ate = (t.ate + p).coerceIn(t.de + .1, maxOf(maximo, t.de + .1)))
                            else -> t.copy(em = (t.em + p).coerceIn(0.0, LIMITE))
                        })
                    }) { Text("${if (p > 0) "+" else ""}$p", fontSize = 11.sp) }
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(t.mudo, { trocar(t.copy(mudo = !t.mudo)) }, { Text("Mudo") })
            FilterChip(t.fade, { trocar(t.copy(fade = !t.fade)) }, { Text("Fade") })
            FilterChip(t.inverso, { trocar(t.copy(inverso = !t.inverso)) }, { Text("Inverter") })
            listOf(.5f, 1f, 1.5f).forEach { v -> FilterChip(t.vol == v, { trocar(t.copy(vol = v)) }, { Text("${(v * 100).toInt()}%") }) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            musica[t.id]?.let { m ->
                OutlinedButton({ mudar(trechos + t.copy(id = novoId(m), em = t.em + t.dur)) }) { Text("Duplicar") }
                OutlinedButton({
                    val meio = t.de + t.dur / 2
                    mudar(trechos.map { if (it.id == t.id) t.copy(ate = meio) else it } + t.copy(id = novoId(m), de = meio, em = t.em + t.dur / 2))
                }) { Text("Dividir ao meio") }
            }
            OutlinedButton({ mudar(trechos.filter { it.id != t.id }) }) { Text("Excluir") }
        }
    }
    val pronto = trechos.isNotEmpty() && !ocupado
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(enabled = pronto, onClick = {
            if (som != null) parar() else {
                PlaybackController.instance?.let { if (it.state.value.isPlaying) it.togglePlay() }
                ocupado = true
                status = "Preparando..."
                val lista = trechos
                val mapa = uris()
                scope.launch {
                    val r = withContext(Dispatchers.Default) {
                        runCatching {
                            val dados = mixar(c, lista, mapa)
                            AudioTrack.Builder()
                                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
                                .setAudioFormat(AudioFormat.Builder().setSampleRate(TAXA).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                                .setTransferMode(AudioTrack.MODE_STATIC)
                                .setBufferSizeInBytes(dados.size * 2)
                                .build()
                                .also { it.write(dados, 0, dados.size); it.play() }
                        }
                    }
                    som = r.getOrNull()
                    status = if (r.isSuccess) "" else "Falha ao tocar."
                    ocupado = false
                }
            }
        }) { Text(if (som != null) "Parar" else "Ouvir remix") }
    }
    BotoesExportar("panda-remix", pronto) { destino, formato ->
        parar()
        ocupado = true
        status = "Exportando..."
        val lista = trechos
        val mapa = uris()
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val dados = mixar(c, lista, mapa)
                    salvarAudio(c, destino, formato) { saida -> for (i in dados.indices step 2) saida(dados[i], dados[i + 1]) }
                }
            }
            status = if (r.isSuccess) "Remix salvo." else "Falha ao exportar."
            ocupado = false
        }
    }
    if (status.isNotEmpty()) Text(status, color = Color.White)

    if (escolher) AlertDialog(
        onDismissRequest = { escolher = false },
        confirmButton = { TextButton({ escolher = false }) { Text("Cancelar") } },
        title = { Text("Músicas do aparelho") },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                locais.take(300).forEach { m ->
                    Text(m.title, Modifier.fillMaxWidth().clickable {
                        escolher = false
                        val id = novoId(m)
                        mudar(trechos + Trecho(id, m.title, 0.0, minOf(30.0, m.durationMs / 1000.0)))
                        sel = id
                    }.padding(vertical = 12.dp))
                }
            }
        },
    )
}

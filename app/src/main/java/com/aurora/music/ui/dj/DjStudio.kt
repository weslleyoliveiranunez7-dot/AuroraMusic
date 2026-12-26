package com.aurora.music.ui.dj

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aurora.music.library.Track
import com.aurora.music.playback.PlaybackController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

object DjStudio { var aberto by mutableStateOf(false) }

@Composable
fun JanelaDj(tracks: List<Track>) {
    if (!DjStudio.aberto) return
    Dialog({ DjStudio.aberto = false }, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF0B0B0F)) {
            // só arquivos do aparelho: nada é extraído de streaming
            Abas(tracks.filter { it.uri.scheme == "content" || it.uri.scheme == "file" })
        }
    }
}

@Composable
private fun Abas(locais: List<Track>) {
    var aba by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row {
            Text("DJ Studio", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f).padding(top = 12.dp))
            TextButton({ DjStudio.aberto = false }) { Text("Fechar") }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Transição", "Decks", "Multifaixa", "Auto mix").forEachIndexed { i, nome -> FilterChip(aba == i, { aba = i }, { Text(nome) }) }
        }
        key(aba) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (aba) {
                    0 -> Editor(locais)
                    1 -> Decks(locais)
                    2 -> Multifaixa(locais)
                    else -> AutoMix(locais)
                }
                Text("Exporte somente músicas que você tem direito de usar.", color = Color.Gray, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun Editor(locais: List<Track>) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var a by remember { mutableStateOf<Track?>(null) }
    var b by remember { mutableStateOf<Track?>(null) }
    var infoA by remember { mutableStateOf<Analise?>(null) }
    var infoB by remember { mutableStateOf<Analise?>(null) }
    var saiA by remember { mutableDoubleStateOf(0.0) }
    var entraB by remember { mutableDoubleStateOf(0.0) }
    var dur by remember { mutableIntStateOf(8) }
    var curva by remember { mutableStateOf(Curva.SUAVE) }
    var grave by remember { mutableStateOf(true) }
    var sinc by remember { mutableStateOf(false) }
    var eco by remember { mutableStateOf(false) }
    var filtro by remember { mutableStateOf(false) }
    var escolhendo by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf("") }
    var ocupado by remember { mutableStateOf(false) }
    var som by remember { mutableStateOf<AudioTrack?>(null) }
    var curvaSai by remember { mutableStateOf(curvaPadrao(true)) }
    var curvaEntra by remember { mutableStateOf(curvaPadrao(false)) }

    fun parar() { som?.release(); som = null }
    DisposableEffect(Unit) { onDispose { som?.release() } }

    val ritmo = if (sinc && infoA != null && infoB != null) razao(infoA!!.bpm, infoB!!.bpm) else 1f
    fun mix() = Mix(
        a!!.uri, b!!.uri, saiA, entraB, dur, curva, grave,
        if (sinc) razao(infoA!!.bpm, infoB!!.bpm) else 1f, infoA!!.bpm, eco, filtro, curvaSai, curvaEntra,
    )

    // projeto salvo sozinho e reaberto na próxima vez
    val guardado = remember { c.getSharedPreferences("dj_studio", 0) }
    var restaurado by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        dur = guardado.getInt("dur", 8)
        curva = Curva.entries.getOrElse(guardado.getInt("curva", 0)) { Curva.SUAVE }
        grave = guardado.getBoolean("grave", true)
        sinc = guardado.getBoolean("sinc", false)
        eco = guardado.getBoolean("eco", false)
        filtro = guardado.getBoolean("filtro", false)
        fun pontos(chave: String) = guardado.getString(chave, null)?.split(",")?.mapNotNull { it.toFloatOrNull() }?.takeIf { it.size == 7 }?.toFloatArray()
        pontos("curvaSai")?.let { curvaSai = it }
        pontos("curvaEntra")?.let { curvaEntra = it }
        ocupado = true
        for (lado in 1..2) {
            val t = locais.firstOrNull { it.id == guardado.getLong("id$lado", Long.MIN_VALUE) } ?: continue
            status = "Reabrindo ${t.title}..."
            val r = withContext(Dispatchers.Default) { runCatching { analisar(c, t.uri, t.durationMs / 1000.0) } }.getOrNull() ?: continue
            val ponto = guardado.getFloat("ponto$lado", 0f).toDouble()
            if (lado == 1) { a = t; infoA = r; saiA = ponto } else { b = t; infoB = r; entraB = ponto }
        }
        status = ""
        ocupado = false
        restaurado = true
    }
    LaunchedEffect(restaurado, a, b, saiA, entraB, dur, curva, grave, sinc, eco, filtro, curvaSai, curvaEntra) {
        if (!restaurado) return@LaunchedEffect
        guardado.edit()
            .putLong("id1", a?.id ?: Long.MIN_VALUE).putLong("id2", b?.id ?: Long.MIN_VALUE)
            .putFloat("ponto1", saiA.toFloat()).putFloat("ponto2", entraB.toFloat())
            .putInt("dur", dur).putInt("curva", curva.ordinal)
            .putBoolean("grave", grave).putBoolean("sinc", sinc).putBoolean("eco", eco).putBoolean("filtro", filtro)
            .putString("curvaSai", curvaSai.joinToString(",")).putString("curvaEntra", curvaEntra.joinToString(","))
            .apply()
    }

    fun carregar(lado: Int, t: Track) {
        parar()
        ocupado = true
        status = "Analisando ${t.title}..."
        scope.launch {
            val r = withContext(Dispatchers.Default) { runCatching { analisar(c, t.uri, t.durationMs / 1000.0) } }.getOrNull()
            if (r == null) status = "Não consegui ler esse áudio."
            else {
                if (lado == 1) { a = t; infoA = r; saiA = (r.onda.size / 100.0 - dur - 8).coerceAtLeast(0.0) }
                else { b = t; infoB = r; entraB = 0.0 }
                status = ""
            }
            ocupado = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Deck("A · sai", a, infoA, saiA, dur, curva, curvaSai, curvaEntra, true, !ocupado, { escolhendo = 1 }) { parar(); saiA = it }
        Deck("B · entra", b, infoB, entraB, dur, curva, curvaSai, curvaEntra, false, !ocupado, { escolhendo = 2 }) { parar(); entraB = it }
        Text("Toque na onda para marcar o ponto. Ajuste fino:", color = Color.Gray, fontSize = 12.sp)
        listOf("A" to true, "B" to false).forEach { (nome, deA) ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(-1.0, -0.1, 0.1, 1.0).forEach { passo ->
                    OutlinedButton({
                        parar()
                        if (deA) saiA = (saiA + passo).coerceAtLeast(0.0) else entraB = (entraB + passo).coerceAtLeast(0.0)
                    }, contentPadding = PaddingValues(8.dp)) { Text("$nome ${if (passo > 0) "+" else ""}${passo}s", fontSize = 11.sp) }
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(4, 8, 16, 30).forEach { s -> FilterChip(dur == s, { parar(); dur = s }, { Text("$s s") }) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Curva.entries.forEach { x -> FilterChip(curva == x, { parar(); curva = x }, { Text(x.nome) }) }
            FilterChip(grave, { parar(); grave = !grave }, { Text("Trocar grave") })
        }
        if (curva == Curva.MINHA) EditorCurva(curvaSai, curvaEntra, { parar(); curvaSai = it }) { parar(); curvaEntra = it }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(sinc, { parar(); sinc = !sinc }, { Text("Sincronizar BPM") })
            FilterChip(eco, { parar(); eco = !eco }, { Text("Eco") })
            FilterChip(filtro, { parar(); filtro = !filtro }, { Text("Filtro") })
        }
        if (sinc && a != null && b != null) Text(
            if (ritmo == 1f) "Sem ajuste: BPM igual ou diferença maior que 12%." else "B ajustada em ${"%.1f".format((ritmo - 1) * 100)}% durante a transição.",
            color = Color.Gray, fontSize = 12.sp,
        )
        val pronto = a != null && b != null && !ocupado
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = pronto, onClick = {
                if (som != null) parar() else {
                    PlaybackController.instance?.let { if (it.state.value.isPlaying) it.togglePlay() }
                    ocupado = true
                    status = "Preparando a prévia..."
                    val m = mix()
                    scope.launch {
                        val r = withContext(Dispatchers.Default) { runCatching { tocar(c, m) } }
                        som = r.getOrNull()
                        status = if (r.isSuccess) "" else "Falha na prévia."
                        ocupado = false
                    }
                }
            }) { Text(if (som != null) "Parar" else "Ouvir transição") }
        }
        BotoesExportar("panda-mix", pronto) { destino, formato ->
            parar()
            ocupado = true
            status = "Exportando a mixagem..."
            val m = mix()
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching { salvarAudio(c, destino, formato) { renderizar(c, m, m.saiA, 3_600.0, it) } }.isSuccess
                }
                status = if (ok) "Mixagem salva." else "Falha ao exportar."
                ocupado = false
            }
        }
        if (status.isNotEmpty()) Text(status, color = Color.White)
    }

    if (escolhendo != 0) {
        var busca by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { escolhendo = 0 },
            confirmButton = { TextButton({ escolhendo = 0 }) { Text("Cancelar") } },
            title = { OutlinedTextField(busca, { busca = it }, label = { Text("Buscar no aparelho") }, singleLine = true) },
            text = {
                val lista = locais.filter { "${it.title} ${it.artist.orEmpty()}".contains(busca, true) }
                if (lista.isEmpty()) Text("Nenhuma música do aparelho encontrada.")
                else LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(lista, key = { it.id }) { t ->
                        Text("${t.title} · ${t.artist.orEmpty()}", Modifier.fillMaxWidth().clickable { val lado = escolhendo; escolhendo = 0; carregar(lado, t) }.padding(vertical = 12.dp))
                    }
                }
            },
        )
    }
}

/** Onda real da faixa, com o trecho da transição e a curva de volume por cima. */
@Composable
private fun Deck(
    nome: String, t: Track?, info: Analise?, ponto: Double, dur: Int, curva: Curva, sai: FloatArray, entra: FloatArray, saindo: Boolean,
    ativo: Boolean, onEscolher: () -> Unit, onPonto: (Double) -> Unit,
) {
    OutlinedButton(onEscolher, enabled = ativo, modifier = Modifier.fillMaxWidth()) {
        Text(if (t == null) "Escolher música $nome" else "$nome: ${t.title}", maxLines = 1)
    }
    if (info == null) return
    val total = info.onda.size / 100.0
    Text("≈ ${info.bpm} BPM  ·  tom ${info.tom?.nome ?: "?"}  ·  ponto em ${"%.1f".format(ponto)} s de ${total.toInt()} s", color = Color.Gray, fontSize = 12.sp)
    Canvas(Modifier.fillMaxWidth().height(80.dp).background(Color(0xFF15151B)).pointerInput(info) {
        detectTapGestures { onPonto(it.x / size.width * total) }
    }) {
        val barras = 160
        for (i in 0 until barras) {
            val v = info.onda.getOrElse(i * info.onda.size / barras) { 0f } * size.height / 2
            val x = (i + .5f) * size.width / barras
            drawLine(Color.White.copy(alpha = .75f), Offset(x, size.height / 2 - v), Offset(x, size.height / 2 + v), size.width / barras * .6f)
        }
        val x0 = (ponto / total).toFloat() * size.width
        val largura = (dur / total).toFloat() * size.width
        drawRect(Color(0x55E50914), Offset(x0, 0f), size.copy(width = largura))
        var antes: Offset? = null
        for (n in 0..30) {
            val g = volumes(curva, n / 30f, sai, entra).let { if (saindo) it.first else it.second }
            val p = Offset(x0 + largura * n / 30f, size.height * (1 - g))
            antes?.let { drawLine(Color(0xFF4FC3F7), it, p, 3.dp.toPx()) }
            antes = p
        }
    }
}

/** Arraste os pontos: azul é o volume de A (sai), laranja o de B (entra). */
@Composable
private fun EditorCurva(sai: FloatArray, entra: FloatArray, onSai: (FloatArray) -> Unit, onEntra: (FloatArray) -> Unit) {
    var editandoA by remember { mutableStateOf(true) }
    val pontos by rememberUpdatedState(if (editandoA) sai else entra)
    val mudar by rememberUpdatedState(if (editandoA) onSai else onEntra)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(editandoA, { editandoA = true }, { Text("Desenhar A") })
        FilterChip(!editandoA, { editandoA = false }, { Text("Desenhar B") })
        TextButton({ onSai(curvaPadrao(true)); onEntra(curvaPadrao(false)) }) { Text("Zerar") }
    }
    Canvas(Modifier.fillMaxWidth().height(140.dp).background(Color(0xFF15151B)).pointerInput(Unit) {
        awaitEachGesture {
            var toque = awaitFirstDown()
            while (toque.pressed) {
                toque.consume()
                val i = (toque.position.x / size.width * 6).roundToInt().coerceIn(0, 6)
                mudar(pontos.copyOf().also { it[i] = (1 - toque.position.y / size.height).coerceIn(0f, 1f) })
                toque = awaitPointerEvent().changes.firstOrNull { it.id == toque.id } ?: break
            }
        }
    }) {
        listOf(sai to Color(0xFF4FC3F7), entra to Color(0xFFFFB74D)).forEach { (v, cor) ->
            var antes: Offset? = null
            v.forEachIndexed { i, y ->
                val p = Offset(size.width * i / 6, size.height * (1 - y))
                antes?.let { drawLine(cor, it, p, 3.dp.toPx()) }
                drawCircle(cor, 6.dp.toPx(), p)
                antes = p
            }
        }
    }
}

private fun tocar(c: android.content.Context, m: Mix): AudioTrack {
    val dados = ShortArray((m.dur + 12) * TAXA * 2)
    var n = 0
    renderizar(c, m, 6.0, 6.0) { e, d -> if (n < dados.size - 1) { dados[n++] = e; dados[n++] = d } }
    return AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
        .setAudioFormat(AudioFormat.Builder().setSampleRate(TAXA).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
        .setTransferMode(AudioTrack.MODE_STATIC)
        .setBufferSizeInBytes(n * 2)
        .build()
        .also { it.write(dados, 0, n); it.play() }
}

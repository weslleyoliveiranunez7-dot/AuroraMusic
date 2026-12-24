package com.aurora.music.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.library.Track
import com.aurora.music.playback.PlaybackController
import com.aurora.music.ui.addons.Profiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CARTAO = RoundedCornerShape(14.dp)
private val FUNDO = Color(0xFF181818)
private val VERMELHO = Color(0xFFE50914)

private fun baixar(url: String): JSONObject {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 8_000
    c.readTimeout = 8_000
    return try { JSONObject(c.inputStream.bufferedReader().readText()) } finally { c.disconnect() }
}

/** Tempo atual pela Open-Meteo (grátis, sem chave). */
private fun buscarClima(cidade: String): String {
    val nome = URLEncoder.encode(cidade, "UTF-8")
    val l = baixar("https://geocoding-api.open-meteo.com/v1/search?count=1&language=pt&name=$nome")
        .getJSONArray("results").getJSONObject(0)
    val a = baixar("https://api.open-meteo.com/v1/forecast?current=temperature_2m,weather_code&latitude=${l.getDouble("latitude")}&longitude=${l.getDouble("longitude")}")
        .getJSONObject("current")
    val ceu = when (a.getInt("weather_code")) {
        0 -> "☀️ Céu limpo"
        1, 2 -> "⛅ Poucas nuvens"
        3 -> "☁️ Nublado"
        45, 48 -> "🌫️ Neblina"
        in 51..67, in 80..82 -> "🌧️ Chuva"
        in 71..77, 85, 86 -> "❄️ Neve"
        else -> "⛈️ Temporal"
    }
    return "${Math.round(a.getDouble("temperature_2m"))}°  $ceu"
}

@Composable
fun ClimaRelogio(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("clima", Context.MODE_PRIVATE) }
    var cidade by remember { mutableStateOf(prefs.getString("cidade", "Caldas Brandão") ?: "") }
    var editar by remember { mutableStateOf(false) }
    var agora by remember { mutableStateOf(Date()) }
    var clima by remember { mutableStateOf(prefs.getString("ultimo", null) ?: "Buscando o tempo…") }
    LaunchedEffect(Unit) { while (true) { agora = Date(); delay(60_000 - System.currentTimeMillis() % 60_000) } }
    LaunchedEffect(cidade) {
        if (prefs.getString("de", null) != cidade) clima = "Buscando o tempo…"
        while (true) {
            val novo = withContext(Dispatchers.IO) { runCatching { buscarClima(cidade) }.getOrNull() }
            if (novo != null) {
                clima = novo
                prefs.edit().putString("ultimo", novo).putString("de", cidade).apply()
            } else if (prefs.getString("de", null) != cidade) clima = "Sem dados do tempo"
            delay(if (novo == null) 60_000L else 1_800_000L)
        }
    }
    val br = Locale("pt", "BR")
    Row(
        modifier.tvFocus(14).clip(CARTAO).clickable { editar = true }.padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(SimpleDateFormat("HH:mm", br).format(agora), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light)
        Column(Modifier.padding(start = 14.dp)) {
            Text(clima, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("$cidade, " + SimpleDateFormat("EEE d 'de' MMM", br).format(agora), color = Color.Gray, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (editar) Pergunta("Sua cidade", cidade, { editar = false }) {
        cidade = it
        prefs.edit().putString("cidade", it).apply()
    }
}

@Composable
private fun Pergunta(titulo: String, inicial: String, onFechar: () -> Unit, onOk: (String) -> Unit) {
    var texto by remember { mutableStateOf(inicial) }
    AlertDialog(
        onDismissRequest = onFechar,
        title = { com.aurora.music.ui.Escurecer(); Text(titulo) },
        text = { OutlinedTextField(texto, { texto = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { if (texto.isNotBlank()) onOk(texto.trim()); onFechar() }) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onFechar) { Text("Cancelar") } },
    )
}

/** Player em cartão: mostra a faixa atual ou sugere a última ouvida. */
@Composable
fun PlayerCartao(tracks: List<Track>, recent: List<Track>, onPlay: (List<Track>, Int) -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val player = PlaybackController.instance
    val som = player?.state?.collectAsState()?.value
    val tocando = som?.hasMedia == true
    val faixa = tracks.firstOrNull { it.id.toString() == som?.mediaId } ?: if (tocando) null else recent.firstOrNull() ?: tracks.firstOrNull()
    var parte by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(som?.mediaId, som?.durationMs, som?.isPlaying) {
        do {
            val total = som?.durationMs ?: 0L
            parte = if (total > 0) ((player?.positionMs() ?: 0L).toFloat() / total).coerceIn(0f, 1f) else 0f
            delay(1_000)
        } while (som?.isPlaying == true)
    }
    fun tocar() {
        if (tocando) player?.togglePlay()
        else if (faixa != null) {
            val lista = if (recent.isNotEmpty()) recent else tracks
            onPlay(lista, lista.indexOf(faixa).coerceAtLeast(0))
        }
    }
    Column(modifier.clip(CARTAO).background(FUNDO)) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).tvFocus(10).clickable { if (tocando) onOpen() else tocar() }, verticalAlignment = Alignment.CenterVertically) {
                TrackArtwork(faixa, 52.dp, 8.dp)
                Column(Modifier.padding(start = 12.dp)) {
                    Text((if (tocando) som?.title else faixa?.title) ?: "Nenhuma música ainda", color = Color.White, fontSize = 14.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text((if (tocando) som?.artist else faixa?.artist) ?: "", color = Color.Gray, fontSize = 12.sp, maxLines = 1)
                }
            }
            TextButton(onClick = { tocar() }, modifier = Modifier.tvFocus()) { Text(if (som?.isPlaying == true) "⏸" else "▶", fontSize = 22.sp, color = Color.White) }
            if (tocando) TextButton(onClick = { player?.next() }, modifier = Modifier.tvFocus()) { Text("⏭", fontSize = 18.sp, color = Color.White) }
        }
        LinearProgressIndicator(progress = { parte }, color = VERMELHO, trackColor = Color.Transparent, modifier = Modifier.fillMaxWidth().height(2.dp))
    }
}

private class Desejo(val nome: String, val tipo: String, val feito: Boolean)

private val TIPOS = listOf("🎵", "🎮", "🎬")

/** Músicas, jogos e filmes que a pessoa quer, salvos por perfil. */
@Composable
fun ListaDesejos() {
    val context = LocalContext.current
    val arquivo = Profiles.name("desejos")
    val prefs = remember(arquivo) { context.getSharedPreferences(arquivo, Context.MODE_PRIVATE) }
    var lista by remember(arquivo) {
        mutableStateOf(runCatching {
            val a = JSONArray(prefs.getString("list", "[]"))
            (0 until a.length()).map { a.getJSONObject(it) }.map { Desejo(it.getString("nome"), it.getString("tipo"), it.getBoolean("feito")) }
        }.getOrDefault(emptyList()))
    }
    fun salvar(nova: List<Desejo>) {
        lista = nova
        val a = JSONArray(nova.map { JSONObject().put("nome", it.nome).put("tipo", it.tipo).put("feito", it.feito) })
        prefs.edit().putString("list", a.toString()).apply()
        Desejos.carregar(context)
    }
    var novo by remember { mutableStateOf<String?>(null) }
    Column {
        TituloFileira("Lista de desejos")
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TIPOS.forEach { tipo ->
                Box(
                    Modifier.size(96.dp, 120.dp).tvFocus(10).clip(RoundedCornerShape(10.dp)).border(1.dp, Color.Gray, RoundedCornerShape(10.dp))
                        .clickable { novo = tipo },
                    contentAlignment = Alignment.Center,
                ) { Text("+ $tipo", color = Color.White, fontSize = 22.sp) }
            }
            lista.forEach { d ->
                Column(Modifier.size(132.dp, 120.dp).clip(RoundedCornerShape(10.dp)).background(FUNDO).padding(8.dp)) {
                    Text(d.tipo, fontSize = 18.sp)
                    Text(d.nome, color = if (d.feito) Color.Gray else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, textDecoration = if (d.feito) TextDecoration.LineThrough else null,
                        modifier = Modifier.weight(1f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("✓", color = if (d.feito) Color(0xFF46D369) else Color.White, fontSize = 18.sp,
                            modifier = Modifier.tvFocus(6).clickable { salvar(lista.map { if (it === d) Desejo(d.nome, d.tipo, !d.feito) else it }) }.padding(horizontal = 12.dp))
                        Text("✕", color = Color.Gray, fontSize = 18.sp,
                            modifier = Modifier.tvFocus(6).clickable { salvar(lista.filter { it !== d }) }.padding(horizontal = 12.dp))
                    }
                }
            }
        }
    }
    novo?.let { tipo -> Pergunta("Novo desejo $tipo", "", { novo = null }) { salvar(listOf(Desejo(it, tipo, false)) + lista) } }
}

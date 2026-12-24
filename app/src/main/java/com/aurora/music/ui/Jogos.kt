package com.aurora.music.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*

// Fonte: API pública (não oficial) da ESPN. Sem chave, mas pode mudar sem aviso.
private const val BASE = "https://site.api.espn.com/apis/site/v2/sports/soccer"
private val LIGAS = listOf("bra.1" to "Brasileirão", "bra.copa_do_brazil" to "Copa do Brasil", "conmebol.libertadores" to "Libertadores")

private data class Partida(
    val liga: String, val quando: Date, val estado: String, val relogio: String,
    val casa: String, val casaId: String, val golsCasa: String,
    val fora: String, val foraId: String, val golsFora: String,
)

private fun baixar(url: String): JSONObject {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 8_000
    c.readTimeout = 8_000
    return try { JSONObject(c.inputStream.bufferedReader().readText()) } finally { c.disconnect() }
}

/** Devolve null quando nenhuma liga respondeu. */
private fun partidas(): List<Partida>? {
    val dia = SimpleDateFormat("yyyyMMdd", Locale.US)
    fun daqui(d: Int) = dia.format(Calendar.getInstance().apply { add(Calendar.DATE, d) }.time)
    val data = SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    var respondeu = false
    val todas = LIGAS.flatMap { (id, nome) ->
        runCatching {
            val eventos = baixar("$BASE/$id/scoreboard?dates=${daqui(-1)}-${daqui(60)}&limit=200").getJSONArray("events")
            respondeu = true
            (0 until eventos.length()).mapNotNull { i ->
                runCatching {
                    val e = eventos.getJSONObject(i)
                    val status = e.getJSONObject("status")
                    val times = e.getJSONArray("competitions").getJSONObject(0).getJSONArray("competitors")
                    val doisLados = (0 until times.length()).map { times.getJSONObject(it) }
                    val casa = doisLados.first { it.getString("homeAway") == "home" }
                    val fora = doisLados.first { it.getString("homeAway") == "away" }
                    fun nomeDe(o: JSONObject) = o.getJSONObject("team").let { it.optString("shortDisplayName", it.optString("displayName")) }
                    Partida(nome, data.parse(e.getString("date"))!!, status.getJSONObject("type").getString("state"), status.optString("displayClock"),
                        nomeDe(casa), casa.getJSONObject("team").getString("id"), casa.optString("score"),
                        nomeDe(fora), fora.getJSONObject("team").getString("id"), fora.optString("score"))
                }.getOrNull()
            }
        }.getOrDefault(emptyList())
    }
    return if (respondeu) todas.sortedBy { it.quando } else null
}

private fun times(): List<Pair<String, String>> = runCatching {
    val lista = baixar("$BASE/bra.1/teams").getJSONArray("sports").getJSONObject(0).getJSONArray("leagues").getJSONObject(0).getJSONArray("teams")
    (0 until lista.length()).map { lista.getJSONObject(it).getJSONObject("team").let { t -> t.getString("id") to t.getString("displayName") } }.sortedBy { it.second }
}.getOrDefault(emptyList())

/** Meu time (horário e placar ao vivo) e próximos jogos. */
@Composable
fun ProximosJogos() {
    val prefs = LocalContext.current.getSharedPreferences("futebol", Context.MODE_PRIVATE)
    var meu by remember { mutableStateOf(prefs.getString("id", "").orEmpty()) }
    var meuNome by remember { mutableStateOf(prefs.getString("nome", "").orEmpty()) }
    var jogos by remember { mutableStateOf<List<Partida>?>(null) }
    var estado by remember { mutableStateOf("Carregando jogos…") }
    var escolher by remember { mutableStateOf(false) }
    var lista by remember { mutableStateOf<List<Pair<String, String>>?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            val novo = withContext(Dispatchers.IO) { partidas() }
            if (novo != null) jogos = novo
            estado = if (novo == null) "Sem conexão com os placares" else ""
            val aoVivo = jogos?.any { it.estado == "in" } == true
            delay(if (aoVivo) 30_000L else 300_000L)
        }
    }

    Column(Modifier.padding(horizontal = 16.dp).padding(top = 16.dp)) {
        TextButton(onClick = { escolher = true }, modifier = Modifier.tvFocus()) {
            Text(if (meu.isEmpty()) "★ Escolher meu time" else "★ $meuNome (trocar)", color = Color.White)
        }
        if (estado.isNotEmpty()) Text(estado, color = Color.Gray, fontSize = 12.sp)
        val todos = jogos.orEmpty()
        if (meu.isNotEmpty() && jogos != null) {
            val dele = todos.filter { it.casaId == meu || it.foraId == meu }
            val destaque = dele.firstOrNull { it.estado == "in" } ?: dele.firstOrNull { it.estado == "pre" } ?: dele.lastOrNull()
            if (destaque == null) Text("Sem jogos do $meuNome nos próximos 60 dias", color = Color.Gray, fontSize = 13.sp)
            else Cartao(destaque, true)
        }
        val proximos = todos.filter { it.estado != "post" }.take(6)
        if (jogos != null) {
            Text("Próximos jogos", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(vertical = 10.dp))
            if (proximos.isEmpty()) Text("Nenhum jogo marcado nos próximos 60 dias", color = Color.Gray, fontSize = 13.sp)
            proximos.forEach { Cartao(it, false) }
        }
    }

    if (escolher) {
        LaunchedEffect(Unit) { lista = null; lista = withContext(Dispatchers.IO) { times() } }
        AlertDialog(
            onDismissRequest = { escolher = false },
            title = { Escurecer(); Text("Meu time") },
            text = {
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    val opcoes = lista
                    if (opcoes.isNullOrEmpty()) item { Text(if (opcoes == null) "Carregando…" else "Não consegui baixar os times") }
                    else items(opcoes.size) { i ->
                        val (id, nome) = opcoes[i]
                        TextButton(modifier = Modifier.fillMaxWidth().tvFocus(), onClick = {
                            meu = id; meuNome = nome; escolher = false
                            prefs.edit().putString("id", id).putString("nome", nome).apply()
                        }) { Text(nome) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { escolher = false }) { Text("Fechar") } },
        )
    }
}

@Composable
private fun Cartao(p: Partida, destaque: Boolean) {
    val hora = remember(p.quando) { SimpleDateFormat("EEE, dd/MM 'às' HH:mm", Locale("pt", "BR")).format(p.quando) }
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)
        .background(if (destaque) Color(0xFF12402A) else Color(0xFF181818), RoundedCornerShape(10.dp)).padding(12.dp)) {
        Text(if (p.estado == "in") "AO VIVO ${p.relogio} · ${p.liga}" else if (p.estado == "post") "Encerrado · ${p.liga}" else "$hora · ${p.liga}",
            color = if (p.estado == "in") Color(0xFFFF5252) else Color.LightGray, fontSize = 11.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.casa, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (p.estado == "pre") Text("x", color = Color.Gray)
            else Rolando("${p.golsCasa} x ${p.golsFora}", Color.White, 20.sp)
            Text(p.fora, color = Color.White, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.weight(1f))
        }
    }
}

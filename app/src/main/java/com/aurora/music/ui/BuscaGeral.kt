package com.aurora.music.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aurora.music.iptv.IptvItem
import com.aurora.music.iptv.IptvStore
import com.aurora.music.iptv.Kind
import com.aurora.music.library.Track
import com.aurora.music.ui.addons.*
import com.aurora.music.ui.cloud.PokiPlayer
import com.aurora.music.ui.cloud.QUICK
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

/** Canais e jogos marcados com estrela, separados por perfil. */
class Fav(val game: Boolean, val name: String, val url: String)

object Favs {
    private var file = ""
    var list by mutableStateOf<List<Fav>>(emptyList())
        private set

    fun init(c: Context) {
        val name = Profiles.name("favs")
        if (name == file) return
        file = name
        list = runCatching {
            val a = JSONArray(c.getSharedPreferences(name, 0).getString("list", "[]"))
            (0 until a.length()).map { a.getJSONObject(it) }.map { Fav(it.getBoolean("game"), it.getString("name"), it.getString("url")) }
        }.getOrDefault(emptyList())
    }

    fun has(url: String) = list.any { it.url == url }

    fun toggle(c: Context, f: Fav) {
        list = if (has(f.url)) list.filter { it.url != f.url } else list + f
        val a = JSONArray(list.map { JSONObject().put("game", it.game).put("name", it.name).put("url", it.url) })
        c.getSharedPreferences(file, 0).edit().putString("list", a.toString()).apply()
    }
}

/** Busca única (mine = false) e Minha lista (mine = true). */
@Composable
fun BuscaGeral(
    mine: Boolean,
    tracks: List<Track>,
    favorites: List<Track>,
    onPlay: (List<Track>, Int) -> Unit,
    onVideo: (Meta) -> Unit,
    onChannel: (String, String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    remember { Profiles.init(context); AddonStore.init(context); LibraryStore.init(context); IptvStore.init(context); Favs.init(context) }
    var typed by remember { mutableStateOf("") }
    var videos by remember { mutableStateOf<List<Meta>>(emptyList()) }
    var channels by remember { mutableStateOf<List<IptvItem>>(emptyList()) }
    var poki by remember { mutableStateOf<String?>(null) }
    val q = typed.trim()

    if (!mine) LaunchedEffect(q) {
        videos = emptyList(); channels = emptyList()
        if (q.length < 2) return@LaunchedEffect
        delay(300)
        if (IptvStore.profile.ready) channels = runCatching { IptvStore.load(Kind.LIVE) }.getOrDefault(emptyList())
            .filter { it.url != null && com.aurora.music.library.combina(com.aurora.music.library.limpar(it.name), q) }.take(15)
        for (a in AddonStore.addons) for (c in a.catalogs.filter { it.search }) {
            videos = (videos + runCatching { AddonStore.catalog(a, c, q) }.getOrDefault(emptyList()).take(10)).distinctBy { it.id }
        }
    }

    val locais = if (q.length < 2) emptyList() else tracks.filter { com.aurora.music.library.combina(it.searchKey, q) }.take(20)
    val (online, buscando) = buscaOnline(if (mine) "" else q)
    val music = if (mine) favorites else juntar(locais, online).take(3)
    var video by remember { mutableStateOf<String?>(null) }
    val clipes by produceState(emptyList<com.aurora.music.online.OnlineTrack>(), q) {
        value = emptyList()
        if (mine || q.length < 2) return@produceState
        delay(450)
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { com.aurora.music.online.YouTube.searchVideos(q) }.getOrNull()
        }.orEmpty().take(3)
    }
    val alvo = com.aurora.music.library.limpar(q)
    val films = if (mine) LibraryStore.saved else videos.sortedBy { m ->
        val n = com.aurora.music.library.limpar(m.name)
        if (n == alvo) 0 else if (n.startsWith(alvo)) 1 else if (com.aurora.music.library.combina(n, q)) 2 else 3
    }
    val tv = if (mine) Favs.list.filter { !it.game } else channels.map { Fav(false, it.name, it.url.orEmpty()) }
    val games = if (mine) Favs.list.filter { it.game && "poki.com" !in it.url } else if (q.length < 2) emptyList()
        else emptyList<Fav>()

    // antes de digitar: o primeiro catálogo que responder vira "Em alta"
    var emAlta by remember { mutableStateOf<List<Meta>>(emptyList()) }
    var carregando by remember { mutableStateOf(!mine) }
    if (!mine) LaunchedEffect(Unit) {
        for (a in AddonStore.addons) {
            for (c in a.catalogs) {
                emAlta = runCatching { AddonStore.catalog(a, c) }.getOrDefault(emptyList()).take(10)
                if (emAlta.isNotEmpty()) break
            }
            if (emAlta.isNotEmpty()) break
        }
        carregando = false
    }
    val colunas = ((androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp - if (Tv.active && !mine) 280 else 0) / 124).coerceAtLeast(3)
    val nada = clipes.isEmpty() && music.isEmpty() && films.isEmpty() && tv.isEmpty() && games.isEmpty()

    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (mine) "Minha lista" else "Buscar", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                TextButton(modifier = Modifier.tvFocus(), onClick = onClose) { Text("✕", color = Color.White, fontSize = 20.sp) }
            }
            if (!mine && !Tv.active) OutlinedTextField(
                typed, { typed = it }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Música, filme, série, canal ou jogo", color = Color(0xFF999999)) },
                leadingIcon = { Text("🔍") },
                trailingIcon = { if (typed.isNotEmpty()) TextButton(modifier = Modifier.tvFocus(), onClick = { typed = "" }) { Text("✕", color = Color.White) } },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFF2B2B2B), unfocusedContainerColor = Color(0xFF2B2B2B),
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.White, unfocusedBorderColor = Color.Transparent,
                ),
            )
            if (mine && nada) Text("Vazio. Curta músicas, salve filmes e marque canais e jogos com a estrela na busca.", color = Color.Gray)
            Row(Modifier.weight(1f)) {
            if (!mine && Tv.active) TecladoTv(typed, { typed = it }, 6, Modifier.width(280.dp).padding(end = 16.dp))
            LazyColumn(Modifier.weight(1f)) {
                if (!mine && q.length < 2) {
                    item { Head("Em alta") }
                    if (carregando && emAlta.isEmpty()) items(5) {
                        Box(Modifier.padding(vertical = 4.dp).fillMaxWidth().height(72.dp).esqueleto())
                    }
                    items(emAlta) { m ->
                        Row(Modifier.padding(vertical = 3.dp).fillMaxWidth().background(Color(0xFF181818)), verticalAlignment = Alignment.CenterVertically) {
                            CapaSalva(m, Modifier.size(56.dp, 80.dp)) { onVideo(m); onClose() }
                            Line(m.name) { onVideo(m); onClose() }
                        }
                    }
                } else if (!mine && nada && buscando) item { Text("Procurando…", color = Color.Gray, modifier = Modifier.padding(top = 16.dp)) }
                else if (!mine && nada) item { Text("Nada encontrado para \"$q\" ainda.", color = Color.Gray, modifier = Modifier.padding(top = 16.dp)) }
                if (music.isNotEmpty()) item { Head("Músicas") }
                items(music) { t ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TrackArtwork(t, 52.dp, 4.dp)
                        Line(t.title) { onPlay(music, music.indexOf(t)); onClose() }
                        SeloLocal(t)
                    }
                }
                if (films.isNotEmpty()) item { Head("Filmes e séries") }
                items((if (mine) films else films.take(3)).chunked(colunas)) { linha ->
                    Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        linha.forEach { m -> CapaSalva(m, Modifier.weight(1f).aspectRatio(2f / 3f)) { onVideo(m); onClose() } }
                        repeat(colunas - linha.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                if (clipes.isNotEmpty()) item { Head("Vídeos") }
                items(clipes) { v -> Row(Modifier.padding(vertical = 4.dp)) { Line("▶  ${v.title}") { video = v.id } } }
                if (tv.isNotEmpty()) item { Head("Canais") }
                items(tv) { f -> Row { Line(f.name, f) { onChannel(f.name, f.url); onClose() } } }
                if (games.isNotEmpty()) item { Head("Jogos") }
                items(games) { f -> Row { Line(f.name, f) { poki = f.url } } }
            }
            }
        }
        video?.let { TrailerDialog(it) { video = null } }
        poki?.let { PokiPlayer(it, false) { poki = null } }
    }
}

@Composable
private fun Head(t: String) = Text(t, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))

@Composable
private fun RowScope.Line(name: String, fav: Fav? = null, onClick: () -> Unit) {
    val context = LocalContext.current
    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
        Text(name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).tvFocus(8).clickable(onClick = onClick).padding(10.dp))
        if (fav != null) TextButton(modifier = Modifier.tvFocus(), onClick = { Favs.toggle(context, fav) }) { Text(if (Favs.has(fav.url)) "★" else "☆", fontSize = 22.sp) }
    }
}

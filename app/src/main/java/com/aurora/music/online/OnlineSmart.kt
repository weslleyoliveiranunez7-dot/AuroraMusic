package com.aurora.music.online

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.ui.online.DownloadButton
import com.aurora.music.ui.online.OChip
import com.aurora.music.ui.online.OnlineRow
import com.aurora.music.ui.theme.Sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/*
 * PLAYLISTS INTELIGENTES ONLINE (Fase 9) — tudo que é novo fica neste arquivo só.
 *
 * Cada playlist é montada a partir de PLAYLISTS DO YOUTUBE: para um humor ou gênero o app procura as playlists
 * que o YouTube sugere, abre as melhores e junta as faixas (se vier pouco, completa com busca comum).
 * Também tem "Mix" (o mix automático do YouTube a partir de uma música que você ouviu) e playlists suas do
 * YouTube, importadas por link.
 */

enum class ThemeKind { MIX, MOOD, GENRE, YOUTUBE }

data class SmartTheme(
    val id: String,
    val kind: ThemeKind,
    val title: String,
    val subtitle: String,
    /** Texto usado para procurar playlists no YouTube (humor/gênero). */
    val query: String = "",
    /** Mix: id do vídeo. YouTube: id da playlist. */
    val ref: String = "",
)

class PlaylistRef(val id: String, val title: String)
class PlaylistData(val title: String?, val tracks: List<OnlineTrack>)

object OnlineSmart {
    val moods = listOf(
        SmartTheme("mood:animar", ThemeKind.MOOD, "Para animar", "Energia lá em cima", "playlist músicas animadas para animar o dia"),
        SmartTheme("mood:relaxar", ThemeKind.MOOD, "Para relaxar", "Som tranquilo", "playlist músicas para relaxar"),
        SmartTheme("mood:focar", ThemeKind.MOOD, "Para focar", "Estudo e trabalho", "playlist música para estudar e focar"),
        SmartTheme("mood:romantico", ThemeKind.MOOD, "Romântico", "Para ouvir a dois", "playlist músicas românticas"),
        SmartTheme("mood:festa", ThemeKind.MOOD, "Festa", "Para animar o rolê", "playlist músicas de festa"),
        SmartTheme("mood:nostalgia", ThemeKind.MOOD, "Saudade e nostalgia", "Outros tempos", "playlist músicas nostálgicas saudade"),
        SmartTheme("mood:treino", ThemeKind.MOOD, "Treino", "Para treinar", "playlist músicas para treinar academia"),
        SmartTheme("mood:dormir", ThemeKind.MOOD, "Para dormir", "Calma total", "playlist música para dormir"),
    )

    private fun genre(id: String, name: String, q: String = name) =
        SmartTheme("genre:$id", ThemeKind.GENRE, name, "Gênero", "playlist $q melhores músicas")

    val genres = listOf(
        genre("sertanejo", "Sertanejo"), genre("funk", "Funk"), genre("pagode", "Pagode"), genre("samba", "Samba"),
        genre("forro", "Forró"), genre("mpb", "MPB"), genre("rocknac", "Rock nacional"), genre("rock", "Rock"),
        genre("pop", "Pop"), genre("hiphop", "Hip Hop"), genre("rap", "Rap nacional"), genre("trap", "Trap"),
        genre("eletronica", "Eletrônica"), genre("lofi", "Lo-fi"), genre("jazz", "Jazz"), genre("reggae", "Reggae"),
        genre("gospel", "Gospel"), genre("classica", "Clássica", "música clássica"), genre("axe", "Axé"),
    )

    private val cache = ConcurrentHashMap<String, List<OnlineTrack>>()

    fun forget(id: String) { cache.remove(id) }

    /** Monta a lista de um tema (rede). Resultado fica em memória até fechar o app ou atualizar. */
    suspend fun load(t: SmartTheme): List<OnlineTrack> = withContext(Dispatchers.IO) {
        cache[t.id]?.let { return@withContext it }
        val found = LinkedHashMap<String, OnlineTrack>()
        fun addAll(list: List<OnlineTrack>?) { list?.forEach { found.putIfAbsent(it.id, it) } }
        when (t.kind) {
            ThemeKind.MIX -> addAll(YouTube.mix(t.ref))
            ThemeKind.YOUTUBE -> addAll(YouTube.playlist(t.ref)?.tracks)
            ThemeKind.MOOD, ThemeKind.GENRE -> {
                val lists = YouTube.searchPlaylists(t.query).orEmpty().filter { !it.id.startsWith("RD") }.take(3)
                for (p in lists) {
                    addAll(YouTube.playlist(p.id)?.tracks)
                    if (found.size >= 40) break
                }
                if (found.size < 20) addAll(YouTube.search(t.query.removePrefix("playlist ")))
            }
        }
        val musicOnly = t.kind != ThemeKind.YOUTUBE && OnlineSettings.musicOnly
        val out = found.values.filter { !musicOnly || Clean.musicScore(it) != null }.take(80)
        if (out.isNotEmpty()) cache[t.id] = out
        out
    }

    /** "Mix: …" a partir das últimas músicas online que você tocou (mix automático do YouTube). */
    fun mixThemes(entries: Map<String, OnlineEntry>): List<SmartTheme> =
        entries.values.toList().asReversed().sortedByDescending { it.at }.take(3).map {
            SmartTheme("mix:${it.t.id}", ThemeKind.MIX, "Mix: ${it.t.title}", it.t.artist.ifBlank { "Baseado no que você ouviu" }, ref = it.t.id)
        }

    // ---------- Playlists do YouTube importadas por link ----------

    private fun prefs() = OnlineStore.context().getSharedPreferences("online_smart", Context.MODE_PRIVATE)

    fun imported(): List<SmartTheme> = runCatching {
        val arr = JSONArray(prefs().getString("yt", "[]"))
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            SmartTheme("yt:${o.getString("id")}", ThemeKind.YOUTUBE, o.getString("title"), "Sua playlist do YouTube", ref = o.getString("id"))
        }
    }.getOrDefault(emptyList())

    private fun saveImported(list: List<SmartTheme>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.ref).put("title", it.title)) }
        prefs().edit().putString("yt", arr.toString()).apply()
    }

    fun addImported(id: String, title: String) {
        saveImported(imported().filter { it.ref != id } + SmartTheme("yt:$id", ThemeKind.YOUTUBE, title, "Sua playlist do YouTube", ref = id))
    }

    fun removeImported(id: String) {
        saveImported(imported().filter { it.ref != id })
        cache.remove("yt:$id")
    }

    /** Aceita o link inteiro (…?list=PL…) ou só o código da playlist. */
    fun parsePlaylistId(text: String): String? {
        val s = text.trim()
        Regex("[?&]list=([A-Za-z0-9_-]{10,})").find(s)?.let { return it.groupValues[1] }
        return s.takeIf { Regex("^(PL|OLAK5uy_|UU|FL|LL)[A-Za-z0-9_-]{8,}$").matches(it) }
    }
}

// =====================================================================================================
// Tela (aba "Inteligentes" dentro de Online)
// =====================================================================================================

private val palette = listOf(0xFFE13300, 0xFF1E3264, 0xFF8D67AB, 0xFF148A08, 0xFFBA5D07, 0xFFDC148C, 0xFF477D95, 0xFF509BF5)

@Composable
fun OnlineSmartSection(
    modifier: Modifier,
    currentMediaId: String?,
    entries: Map<String, OnlineEntry>,
    progress: Map<String, Int>,
    onPlayList: (List<OnlineTrack>, Int) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var imported by remember { mutableStateOf(OnlineSmart.imported()) }
    val mixes = remember(entries) { OnlineSmart.mixThemes(entries) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var link by rememberSaveable { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }

    val all = mixes + OnlineSmart.moods + OnlineSmart.genres + imported
    val open = all.firstOrNull { it.id == openId }

    BackHandler(enabled = open != null) { openId = null }

    if (open != null) {
        val list by produceState<List<OnlineTrack>?>(null, open.id, reload) {
            value = null
            value = OnlineSmart.load(open)
        }
        Column(modifier) {
            Row(Modifier.padding(start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { openId = null }) { Icon(Icons.Rounded.ArrowBack, "Voltar", tint = Color.White) }
                Column(Modifier.weight(1f)) {
                    Text(open.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(open.subtitle, color = Sp.Dim, fontSize = 12.sp, maxLines = 1)
                }
                IconButton(onClick = { OnlineSmart.forget(open.id); reload++ }) { Icon(Icons.Rounded.Refresh, "Atualizar", tint = Sp.Dim) }
                if (open.kind == ThemeKind.YOUTUBE) {
                    IconButton(onClick = {
                        OnlineSmart.removeImported(open.ref)
                        imported = OnlineSmart.imported()
                        openId = null
                    }) { Icon(Icons.Rounded.Delete, "Remover playlist", tint = Sp.Dim) }
                }
            }
            val tracks = list
            when {
                tracks == null -> Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Sp.Green, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Montando a playlist com o YouTube…", color = Sp.Dim, fontSize = 14.sp)
                }
                tracks.isEmpty() -> Text(
                    "Não consegui montar agora. Confira a internet e toque em atualizar.",
                    color = Sp.Dim, fontSize = 14.sp, modifier = Modifier.padding(24.dp),
                )
                else -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 16.dp)) {
                    item {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OChip("Tocar tudo", true) { onPlayList(tracks, 0) }
                            OChip("Aleatório", false) { onPlayList(tracks.shuffled(), 0) }
                            Text("${tracks.size} músicas", color = Sp.Dim, fontSize = 13.sp)
                        }
                    }
                    itemsIndexed(tracks, key = { _, t -> t.id }) { i, t ->
                        OnlineRow(t, playing = currentMediaId == t.trackId.toString(), onClick = { onPlayList(tracks, i) }) {
                            DownloadButton(entries[t.id]?.downloaded == true, progress[t.id], { OnlineStore.download(t) }, { OnlineStore.removeDownload(t.id) })
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(modifier, contentPadding = PaddingValues(bottom = 16.dp)) {
        if (mixes.isNotEmpty()) {
            item { Label("Baseado no que você ouviu") }
            item { ThemeGrid(mixes) { openId = it.id } }
        }
        item { Label("Humor") }
        item { ThemeGrid(OnlineSmart.moods) { openId = it.id } }
        item { Label("Gêneros") }
        item { ThemeGrid(OnlineSmart.genres) { openId = it.id } }
        item { Label("Suas playlists do YouTube") }
        if (imported.isNotEmpty()) item { ThemeGrid(imported) { openId = it.id } }
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Cole o link de uma playlist do YouTube para ela virar uma playlist aqui.", color = Sp.Dim, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(8.dp)).background(Color.White).padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (link.isEmpty()) Text("youtube.com/playlist?list=…", color = Color(0xFF6A6A6A), fontSize = 14.sp, maxLines = 1)
                        BasicTextField(
                            value = link, onValueChange = { link = it }, singleLine = true,
                            textStyle = TextStyle(color = Color.Black, fontSize = 14.sp),
                            cursorBrush = SolidColor(Color.Black), modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    OChip(if (adding) "…" else "Adicionar", true) {
                        if (adding) return@OChip
                        val id = OnlineSmart.parsePlaylistId(link)
                        if (id == null) {
                            Toast.makeText(context, "Link de playlist inválido", Toast.LENGTH_SHORT).show()
                            return@OChip
                        }
                        adding = true
                        scope.launch {
                            val data = withContext(Dispatchers.IO) { YouTube.playlist(id) }
                            adding = false
                            if (data == null) {
                                Toast.makeText(context, "Não consegui abrir essa playlist (ela é pública?)", Toast.LENGTH_LONG).show()
                            } else {
                                OnlineSmart.addImported(id, data.title ?: "Playlist do YouTube")
                                imported = OnlineSmart.imported()
                                link = ""
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp))
}

@Composable
private fun ThemeGrid(themes: List<SmartTheme>, onOpen: (SmartTheme) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        themes.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { t ->
                    val c = Color(palette[(t.id.hashCode() and Int.MAX_VALUE) % palette.size])
                    Box(
                        Modifier.weight(1f).height(84.dp).clip(RoundedCornerShape(8.dp))
                            .background(Brush.linearGradient(listOf(c, Color(0xFF1A1A1A))))
                            .clickable { onOpen(t) }.padding(12.dp),
                    ) {
                        Text(t.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.TopStart))
                        Text(t.subtitle, color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.BottomStart))
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

package com.aurora.music.ui.online

import androidx.compose.runtime.remember
import com.aurora.music.ui.tvFocus
import android.util.LruCache
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.library.Track
import com.aurora.music.online.CachedItem
import com.aurora.music.online.OnlineSearch
import com.aurora.music.online.OnlineSettings
import com.aurora.music.online.OnlineSmartSection
import com.aurora.music.online.OnlineStore
import com.aurora.music.online.OnlineTrack
import com.aurora.music.ui.decodeSampled
import com.aurora.music.ui.theme.Sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object ThumbCache {
    val lru = LruCache<String, ImageBitmap>(com.aurora.music.Leve.cache(90))
}

@Composable
private fun Thumb(id: String, size: Dp) {
    val bmp by produceState<ImageBitmap?>(ThumbCache.lru.get(id), id) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                OnlineStore.ensureThumb(id, false)
                decodeSampled(OnlineStore.thumbFile(id).path, 160)?.asImageBitmap()?.also { ThumbCache.lru.put(id, it) }
            }
        }
    }
    Box(Modifier.size(size).clip(RoundedCornerShape(6.dp)).background(Sp.Chip)) {
        bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

@Composable
internal fun OChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(if (selected) Color.White else Color.Transparent)
            .border(1.dp, if (selected) Color.Transparent else Color.White.copy(alpha = .35f), RoundedCornerShape(50))
            .tvFocus().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(label, color = if (selected) Color.Black else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

private fun mmss(s: Int) = "%d:%02d".format(s / 60, s % 60)
private fun fmtSize(b: Long) = if (b >= 1_000_000_000L) "%.1f GB".format(b / 1e9) else "%.0f MB".format(b / 1e6)

@Composable
internal fun OnlineRow(
    t: OnlineTrack,
    playing: Boolean,
    extra: String? = null,
    lrc: Boolean = false,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Thumb(t.id, 56.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                t.title, color = if (playing) Sp.Green else Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (lrc) {
                    Text(
                        "LRC", color = Sp.Green, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.border(1.dp, Sp.Green, RoundedCornerShape(3.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    listOfNotNull(t.artist.ifBlank { null }, mmss(t.seconds), extra).joinToString(" · "),
                    color = Sp.Dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing()
    }
}

@Composable
fun OnlineScreen(
    search: OnlineSearch,
    currentMediaId: String?,
    onPlay: (List<Track>, Int) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    var query by rememberSaveable { mutableStateOf("") }
    var section by rememberSaveable { mutableIntStateOf(0) }

    val entries by OnlineStore.entries.collectAsState()
    val progress by OnlineStore.progress.collectAsState()
    val version by OnlineStore.version.collectAsState()
    val error by OnlineStore.error.collectAsState()

    LaunchedEffect(error) {
        error?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            OnlineStore.error.value = null
        }
    }

    fun playList(list: List<OnlineTrack>, index: Int) {
        scope.launch {
            val tracks = withContext(Dispatchers.IO) {
                OnlineStore.register(list)
                OnlineStore.ensureThumb(list[index].id, true)
                list.map { OnlineStore.toTrack(it) }
            }
            onPlay(tracks, index)
            launch(Dispatchers.IO) { list.forEach { OnlineStore.ensureThumb(it.id, false) } }
        }
    }

    fun go() {
        keyboard?.hide()
        search.search(query)
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Online", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            OChip("Só som", !OnlineSettings.videoMode) { OnlineSettings.setVideoMode(false) }
            Spacer(Modifier.width(8.dp))
            OChip("Vídeo", OnlineSettings.videoMode) { OnlineSettings.setVideoMode(true) }
        }
        Row(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(50.dp).clip(RoundedCornerShape(50)).background(Sp.Chip).border(1.dp, Sp.Line, RoundedCornerShape(50)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = Sp.Green, modifier = Modifier.padding(horizontal = 14.dp).size(24.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) Text("Artista, música ou álbum", color = Sp.Dim, fontSize = 16.sp, maxLines = 1)
                BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                    cursorBrush = SolidColor(Sp.Green), modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { section = 0; go() }),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Limpar busca", tint = Sp.Dim) }
            }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OChip("Buscar", section == 0) { section = 0 }
            OChip("Baixadas", section == 1) { section = 1 }
            OChip("Cache", section == 2) { section = 2 }
            OChip("Inteligentes", section == 3) { section = 3 }
        }

        when (section) {
            0 -> {
                var sugestoes by remember { mutableStateOf(emptyList<String>()) }
                var escolhida by remember { mutableStateOf(query) }
                LaunchedEffect(query) {
                    sugestoes = emptyList()
                    if (query.length >= 2 && query != escolhida) {
                        kotlinx.coroutines.delay(300)
                        sugestoes = withContext(Dispatchers.IO) { com.aurora.music.online.YouTubeMusic.sugestoes(query) }
                    }
                }
                sugestoes.forEach { s ->
                    Text(s, color = Color.White, fontSize = 15.sp, maxLines = 1,
                        modifier = Modifier.fillMaxWidth().clickable { escolhida = s; query = s; search.search(s); keyboard?.hide() }.padding(horizontal = 24.dp, vertical = 9.dp))
                }
                Row(Modifier.padding(horizontal = 16.dp).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OChip("Só música", OnlineSettings.musicOnly) {
                        OnlineSettings.setMusicOnly(!OnlineSettings.musicOnly)
                        if (query.isNotBlank()) go()
                    }
                    OChip("Letra sincronizada", OnlineSettings.syncedOnly) {
                        OnlineSettings.setSyncedOnly(!OnlineSettings.syncedOnly)
                        if (OnlineSettings.syncedOnly) search.recheck()
                    }
                }
                val list = search.visible()
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                        itemsIndexed(list) { i, t ->
                            val pct = progress[t.id]
                            OnlineRow(
                                t, playing = currentMediaId == t.trackId.toString(),
                                lrc = search.synced[t.id] == true,
                                onClick = { playList(list, i) },
                            ) {
                                DownloadButton(entries[t.id]?.downloaded == true, pct, { OnlineStore.download(t) }, { OnlineStore.removeDownload(t.id) })
                            }
                        }
                        item {
                            val msg = when {
                                search.loading -> "Buscando…"
                                search.checking -> "Procurando letras sincronizadas…"
                                list.isEmpty() && search.message != null -> search.message
                                list.isEmpty() && query.isBlank() -> "Busque uma música para ouvir sem abrir o YouTube."
                                else -> null
                            }
                            if (msg != null) {
                                Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                    if (search.loading || search.checking) {
                                        CircularProgressIndicator(Modifier.size(18.dp), color = Sp.Green, strokeWidth = 2.dp)
                                        Spacer(Modifier.width(10.dp))
                                    }
                                    Text(msg, color = Sp.Dim, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
            }
            3 -> OnlineSmartSection(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                currentMediaId = currentMediaId,
                entries = entries,
                progress = progress,
                onPlayList = ::playList,
            )
            1 -> {
                val list by produceState(emptyList<CachedItem>(), version, entries) {
                    value = withContext(Dispatchers.IO) { OnlineStore.downloadedItems() }
                }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 16.dp)) {
                    itemsIndexed(list) { i, c ->
                        OnlineRow(
                            c.t, playing = currentMediaId == c.t.trackId.toString(), extra = fmtSize(c.bytes),
                            onClick = { playList(list.map { it.t }, i) },
                        ) {
                            IconButton(onClick = { OnlineStore.removeDownload(c.t.id) }) { Icon(Icons.Rounded.Delete, "Remover download", tint = Sp.Dim) }
                        }
                    }
                    if (list.isEmpty()) item { Text("Nenhuma música baixada ainda. Toque na seta ao lado de uma música.", color = Sp.Dim, fontSize = 14.sp, modifier = Modifier.padding(24.dp)) }
                }
            }
            else -> {
                val list by produceState(emptyList<CachedItem>(), version, entries) {
                    value = withContext(Dispatchers.IO) { OnlineStore.cachedItems() }
                }
                val total by produceState(0L, version, entries) { value = withContext(Dispatchers.IO) { OnlineStore.cacheSpace() } }
                Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp)) {
                    Text(
                        "Tudo que você escuta fica salvo aqui automaticamente (${fmtSize(total)} usados).",
                        color = Sp.Dim, fontSize = 13.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OChip("Limpar cache", false) { OnlineStore.clearCache() }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Limite (vale ao reabrir o app)", color = Sp.Dim, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(250 to "250 MB", 500 to "500 MB", 1024 to "1 GB", 2048 to "2 GB", 5120 to "5 GB").forEach { (mb, label) ->
                            OChip(label, OnlineSettings.cacheMb == mb) { OnlineSettings.cacheMb = mb; OnlineStore.version.value++ }
                        }
                    }
                }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 16.dp)) {
                    itemsIndexed(list) { i, c ->
                        OnlineRow(
                            c.t, playing = currentMediaId == c.t.trackId.toString(), extra = fmtSize(c.bytes),
                            onClick = { playList(list.map { it.t }, i) },
                        ) {
                            IconButton(onClick = { OnlineStore.removeCached(c.t.id) }) { Icon(Icons.Rounded.Delete, "Remover do cache", tint = Sp.Dim) }
                        }
                    }
                    if (list.isEmpty()) item { Text("O cache está vazio.", color = Sp.Dim, fontSize = 14.sp, modifier = Modifier.padding(24.dp)) }
                }
            }
        }
    }
}

@Composable
internal fun DownloadButton(downloaded: Boolean, pct: Int?, onDownload: () -> Unit, onRemove: () -> Unit) {
    when {
        pct != null -> Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(progress = { pct / 100f }, modifier = Modifier.size(22.dp), color = Sp.Green, strokeWidth = 2.dp)
        }
        downloaded -> IconButton(onClick = onRemove) { Icon(Icons.Rounded.DownloadDone, "Baixada (toque para remover)", tint = Sp.Green) }
        else -> IconButton(onClick = onDownload) { Icon(Icons.Rounded.Download, "Baixar", tint = Sp.Dim) }
    }
}

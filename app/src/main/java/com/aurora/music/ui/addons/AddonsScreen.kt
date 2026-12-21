package com.aurora.music.ui.addons

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.animation.Crossfade
import androidx.compose.ui.Alignment
import androidx.compose.foundation.border
import androidx.compose.ui.focus.onFocusChanged
import com.aurora.music.ui.Tv
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.ui.online.OChip
import com.aurora.music.ui.theme.Sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URL

private val cache = LruCache<String, ImageBitmap>(80)

@Composable
private fun remoteImage(url: String): ImageBitmap? {
    val img by produceState(cache.get(url), url) {
        value = cache.get(url)
        if (value == null && url.startsWith("http")) value = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                URL(url).openStream().use { BitmapFactory.decodeStream(it, null, opts) }?.asImageBitmap()
            }.getOrNull()?.also { cache.put(url, it) }
        }
    }
    return img
}

/** Borda branca quando o item está em foco (controle remoto da TV). Vai antes do clickable. */
@Composable
private fun Modifier.focusRing(): Modifier {
    var focused by remember { mutableStateOf(false) }
    return this.onFocusChanged { focused = it.isFocused }
        .border(if (focused) 3.dp else 0.dp, Color.White, RoundedCornerShape(14.dp))
}

/** Destaque no topo: até 6 filmes do primeiro catálogo, trocando sozinho a cada 8 segundos. */
@Composable
private fun Hero(onOpen: (Meta) -> Unit) {
    val picks by produceState<List<Pair<Meta, Info?>>>(emptyList(), AddonStore.addons.size) {
        val a = AddonStore.addons.firstOrNull { ad -> ad.catalogs.any { !it.needsExtra && it.type == "movie" } } ?: return@produceState
        val c = a.catalogs.first { !it.needsExtra && it.type == "movie" }
        val metas = AddonStore.catalog(a, c).filter { it.poster.isNotBlank() }.shuffled().take(6)
        val out = mutableListOf<Pair<Meta, Info?>>()
        for (m in metas) {
            out += m to runCatching { AddonStore.info(m) }.getOrNull()
            value = out.toList() // o primeiro aparece logo, os outros entram depois
        }
    }
    if (picks.isEmpty()) return
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(picks.size) {
        while (picks.size > 1) {
            delay(8_000)
            index = (index + 1) % picks.size
        }
    }
    val p = picks[index.coerceIn(0, picks.size - 1)]
    val img = remoteImage(p.second?.background.orEmpty().ifBlank { p.first.poster })
    Box(
        Modifier.fillMaxWidth().padding(top = 8.dp).height(if (Tv.active) 280.dp else 220.dp)
            .focusRing().clip(RoundedCornerShape(22.dp)).background(Sp.Card).clickable { onOpen(p.first) },
    ) {
        Crossfade(img, label = "hero") { shown ->
            if (shown != null) Image(shown, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f)))))
        Column(Modifier.align(androidx.compose.ui.Alignment.BottomStart).padding(18.dp)) {
            Text(p.first.name, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val line = listOf(p.second?.year.orEmpty(), p.second?.rating.orEmpty().let { if (it.isBlank()) "" else "★ $it" }, p.second?.genres.orEmpty())
                .filter { it.isNotBlank() }.joinToString("   ")
            if (line.isNotEmpty()) Text(line, color = Sp.Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            val d = p.second?.description.orEmpty()
            if (d.isNotBlank()) Text(d, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
        if (picks.size > 1) Row(Modifier.align(androidx.compose.ui.Alignment.TopEnd).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            picks.indices.forEach { i ->
                Box(Modifier.size(if (i == index) 18.dp else 6.dp, 6.dp).clip(RoundedCornerShape(3.dp)).background(if (i == index) Sp.Green else Color.White.copy(alpha = 0.4f)))
            }
        }
    }
}

@Composable
private fun Poster(m: Meta, onClick: () -> Unit) {
    val img = remoteImage(m.poster)
    val w = AddonStore.posterWidth
    Column(Modifier.width(w.dp).focusRing().clickable(onClick = onClick)) {
        Box(Modifier.size(w.dp, (w * 3 / 2).dp).clip(RoundedCornerShape(14.dp)).background(Sp.Card).border(1.dp, Sp.Line, RoundedCornerShape(14.dp))) {
            img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        Text(m.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun Heading(t: String) =
    Text(t, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(vertical = 10.dp))

@Composable
private fun CatalogRow(a: Addon, c: Catalog, query: String, onOpen: (Meta) -> Unit) {
    val list by produceState(emptyList<Meta>(), a.url, c.id, c.type, query) {
        value = emptyList()
        value = AddonStore.catalog(a, c, query)
    }
    if (list.isEmpty()) return
    Row(Modifier.padding(top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(4.dp, 20.dp).clip(RoundedCornerShape(2.dp)).background(Sp.Green))
        Text(c.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 10.dp))
        Text(if (c.type == "series") "Séries" else if (c.type == "movie") "Filmes" else c.type, color = Sp.Dim, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { items(list) { m -> Poster(m) { onOpen(m) } } }
}

@Composable
fun AddonsScreen() {
    val context = LocalContext.current
    remember { Profiles.init(context); AddonStore.init(context); LibraryStore.init(context); Extras.init(context); Sync.init(context); Servers.init(context); Downloads.init(context) }
    var resume by remember { mutableStateOf<Progress?>(null) }
    var open by remember { mutableStateOf<Meta?>(null) }
    var settings by remember { mutableStateOf(false) }
    var downloads by remember { mutableStateOf(false) }
    var servers by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    // primeira vez: instala o Cinemeta (catálogo e informações, sem vídeos)
    LaunchedEffect(Unit) {
        AddonStore.installDefaults()
        if (AddonStore.addons.isEmpty()) error = "Sem conexão. Abra os ajustes para instalar um addon."
    }
    LaunchedEffect(typed) { delay(600); query = typed.trim() }
    BackHandler(enabled = settings || downloads || open != null) { if (settings) settings = false else if (downloads) downloads = false else { open = null; resume = null } }

    val current = open
    when {
        settings -> Settings { settings = false }
        downloads -> DownloadsScreen { downloads = false }
        servers -> ServersScreen { servers = false }
        current != null -> Details(current, resume) { open = null; resume = null }
        else -> LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            item {
                OutlinedTextField(typed, { typed = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Buscar filmes e séries") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    OChip("+ Addons", true) { settings = true }
                    OChip("Servidores", false) { servers = true }
                    OChip("Baixados", false) { downloads = true }
                }
                if (error.isNotEmpty() && AddonStore.addons.isEmpty()) Text(error, color = Sp.Dim)
            }
            if (query.isEmpty() && AddonStore.addons.isNotEmpty()) item { Hero { open = it } }
            if (query.isEmpty() && LibraryStore.watching.isNotEmpty()) item {
                Heading("Continuar assistindo")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(LibraryStore.watching) { p ->
                        Column(Modifier.width(AddonStore.posterWidth.dp)) {
                            Poster(p.meta) { resume = p; open = p.meta }
                            LinearProgressIndicator(progress = { p.pos.toFloat() / p.dur }, modifier = Modifier.fillMaxWidth(), color = Sp.Green)
                        }
                    }
                }
            }
            if (query.isEmpty() && LibraryStore.saved.isNotEmpty()) item {
                Heading("Minha biblioteca")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { items(LibraryStore.saved) { m -> Poster(m) { open = m } } }
            }
            AddonStore.addons.forEach { a ->
                items(a.catalogs.filter { if (query.isEmpty()) !it.needsExtra && AddonStore.key(a, it) !in AddonStore.hidden else it.search }) { c -> CatalogRow(a, c, query) { open = it } }
            }
            if (query.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 24.dp)) {
                    Text("Quer mais catálogos ou fontes de vídeo?", color = Sp.Dim, fontSize = 13.sp)
                    Button(onClick = { settings = true }) { Text("Adicionar ou remover addons") }
                }
            }
        }
    }
}

@Composable
private fun Details(m: Meta, resume: Progress?, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var info by remember(m) { mutableStateOf<Info?>(null) }
    var loading by remember(m) { mutableStateOf(true) }
    var season by remember(m) { mutableIntStateOf(1) }
    var picked by remember(m) { mutableStateOf(resume?.let { it.videoId to it.title }) } // id, título
    var streams by remember(m) { mutableStateOf<List<Stream>?>(null) }
    var dlMessage by remember(m) { mutableStateOf("") }
    val context = androidx.compose.ui.platform.LocalContext.current

    // busca as legendas e abre o player
    fun play(id: String, title: String, s: Stream) {
        scope.launch {
            val subs = if (AddonStore.subtitle == "off") emptyList()
            else withTimeoutOrNull(6_000) { AddonStore.subtitles(m.type, id) }.orEmpty()
            val eps = info?.episodes.orEmpty()
            val i = eps.indexOfFirst { it.id == id }
            // temporada 0 é de extras: não entra na sequência
            val next = if (i < 0) emptyList() else eps.drop(i + 1).filter { it.season > 0 }
            Playing.request = PlayRequest(m, id, title, s, subs, next)
        }
    }

    var extra by remember(m) { mutableStateOf(Extra()) }
    LaunchedEffect(m) { extra = Extras.load(m) }
    LaunchedEffect(Unit) { Sync.loadWatched() } // o que o Trakt já marcou como visto
    val seen = Sync.watched[m.id].orEmpty()

    LaunchedEffect(m) {
        info = AddonStore.info(m)
        loading = false
        if (m.type != "series") picked = m.id to m.name
    }
    LaunchedEffect(picked) {
        val p = picked ?: return@LaunchedEffect
        streams = null
        val found = AddonStore.streams(m.type, p.first)
        streams = found
        if (AddonStore.autoPlay) found.firstOrNull()?.let { play(p.first, p.second, it) }
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            TextButton(onClick = onBack) { Text("‹ Voltar") }
            val back = if (AddonStore.backdrop) remoteImage(info?.background.orEmpty()) else null
            if (back != null) {
                Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(22.dp))) {
                    Image(back, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f)))))
                    Text(m.name, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2,
                        modifier = Modifier.align(Alignment.BottomStart).padding(18.dp))
                }
            } else Poster(m) {}
            OChip(if (LibraryStore.saved.any { it.id == m.id }) "✓ Na biblioteca" else "+ Biblioteca", false) { LibraryStore.toggle(m) }
            if (back == null) Heading(m.name)
            if ("filme" in seen) Text("✓ Já visto", color = Sp.Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            val facts = listOf(info?.year.orEmpty(), info?.rating.orEmpty().let { if (it.isBlank()) "" else "★ $it" }, info?.genres.orEmpty())
                .filter { it.isNotBlank() }.joinToString("   ")
            if (facts.isNotEmpty()) Text(facts, color = Sp.Green, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            if (resume != null && resume.pos > 0) {
                val sec = resume.pos / 1000
                Text("Continuar de %d:%02d".format(sec / 60, sec % 60), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            if (extra.ratings.isNotEmpty()) Text(extra.ratings, color = Color.White, fontSize = 12.sp)
            Text(extra.overview.ifBlank { info?.description.orEmpty() }, color = Sp.Dim, fontSize = 13.sp)
            if (extra.cast.isNotEmpty()) Text("Elenco: ${extra.cast}", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            if (extra.error.isNotEmpty()) Text(extra.error, color = Sp.Dim, fontSize = 12.sp)
            if (loading) CircularProgressIndicator(color = Sp.Green)
        }
        val eps = info?.episodes.orEmpty()
        if (m.type == "series" && picked == null) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 10.dp)) {
                    items(eps.map { it.season }.distinct()) { s -> OChip("Temporada $s", season == s) { season = s } }
                }
            }
            items(eps.filter { it.season == season }) { e ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).focusRing().clip(RoundedCornerShape(14.dp)).background(Sp.Card)
                        .clickable { picked = e.id to "${m.name} T${e.season}E${e.number}" }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${e.number}", color = Sp.Green, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(34.dp))
                    Text(e.title, color = Color.White, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if ("${e.season}:${e.number}" in seen) Text("✓", color = Sp.Green, fontWeight = FontWeight.Bold)
                }
            }
        } else if (picked != null) {
            item {
                if (m.type == "series") TextButton(onClick = { picked = null }) { Text("‹ Episódios") }
                Heading("Fontes")
                if (streams == null) CircularProgressIndicator(color = Sp.Green)
                if (streams?.isEmpty() == true) Text("Nenhuma fonte com link direto. Instale em Addons um addon de vídeo que você tenha direito de usar.", color = Sp.Dim)
            }
            items(streams.orEmpty()) { s ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(Sp.Card), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { picked?.let { play(it.first, it.second, s) } }.padding(14.dp)) {
                        Text("▶ ${s.label.substringBefore('\n')}", color = Sp.Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(s.label.substringAfter('\n', "Fonte").trim(), color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                    TextButton(onClick = { picked?.let { dlMessage = Downloads.start(context, m, it.first, it.second, s) } }) { Text("Baixar") }
                }
            }
            if (dlMessage.isNotEmpty()) item { Text(dlMessage, color = Sp.Dim, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun Settings(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            TextButton(onClick = onBack) { Text("‹ Voltar") }
            Heading("Instalar addon")
            OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Link do manifest.json") })
            Button(onClick = {
                status = "Instalando…"
                scope.launch {
                    status = runCatching { AddonStore.install(url) }.fold({ url = ""; "Instalado" }, { "Não consegui instalar. Confira o link." })
                }
            }, enabled = url.isNotBlank()) { Text("Instalar") }
            Text(status, color = Sp.Dim)
            Heading("Meus addons")
        }
        items(AddonStore.addons, key = { it.url }) { a ->
            Row(Modifier.fillMaxWidth()) {
                Text(a.name, color = Color.White, modifier = Modifier.weight(1f).padding(top = 14.dp))
                TextButton(onClick = { AddonStore.moveUp(a) }) { Text("↑") }
                TextButton(onClick = { AddonStore.remove(a) }) { Text("Remover") }
            }
        }
        item {
            Heading("Aparência")
            Text("Tamanho dos pôsteres", color = Sp.Dim)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(96 to "Pequeno", 116 to "Médio", 148 to "Grande").forEach { (v, l) ->
                    OChip(l, AddonStore.posterWidth == v) { AddonStore.choosePosterWidth(v) }
                }
            }
            Spacer(Modifier.height(10.dp))
            OChip("Imagem de fundo nos detalhes", AddonStore.backdrop) { AddonStore.chooseBackdrop(!AddonStore.backdrop) }
            Heading("Catálogos do início (marcados aparecem)")
        }
        AddonStore.addons.forEach { a ->
            items(a.catalogs.filter { !it.needsExtra }) { c ->
                val k = AddonStore.key(a, c)
                OChip("${a.name}: ${c.name} (${if (c.type == "series") "séries" else if (c.type == "movie") "filmes" else c.type})", k !in AddonStore.hidden) {
                    AddonStore.toggleCatalog(k)
                }
            }
        }
        item {
            Heading("Notas e informações")
            var t by remember { mutableStateOf(Extras.tmdb) }
            var mdb by remember { mutableStateOf(Extras.mdblist) }
            var ok by remember { mutableStateOf("") }
            OutlinedTextField(t, { t = it; ok = "" }, Modifier.fillMaxWidth(), singleLine = true,
                visualTransformation = PasswordVisualTransformation(), label = { Text("Chave do TMDB") })
            OutlinedTextField(mdb, { mdb = it; ok = "" }, Modifier.fillMaxWidth(), singleLine = true,
                visualTransformation = PasswordVisualTransformation(), label = { Text("Chave do MDBList") })
            Button(onClick = { Extras.save(t, mdb); ok = "Salvo" }) { Text("Salvar chaves") }
            Text(ok, color = Sp.Dim)
        }
        item { SyncSettings() }
        item { ProfileSettings() }
        item { BackupSettings() }
        item {
            Heading("Reprodução")
            Text("Qualidade preferida", color = Sp.Dim)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("2160p", "1080p", "720p").forEach { q -> OChip(q, AddonStore.quality == q) { AddonStore.chooseQuality(q) } }
            }
            Spacer(Modifier.height(10.dp))
            Text("Legendas", color = Sp.Dim)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("pt" to "Português", "en" to "Inglês", "off" to "Desligadas").forEach { (v, l) ->
                    OChip(l, AddonStore.subtitle == v) { AddonStore.chooseSubtitle(v) }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("Idioma do áudio", color = Sp.Dim)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("original" to "Original", "pt" to "Português", "en" to "Inglês").forEach { (v, l) ->
                    OChip(l, AddonStore.audio == v) { AddonStore.chooseAudio(v) }
                }
            }
            Spacer(Modifier.height(10.dp))
            OChip("Próximo episódio automático", AddonStore.autoNext) { AddonStore.chooseAutoNext(!AddonStore.autoNext) }
            OChip("Buffer grande (internet instável)", AddonStore.bigBuffer) { AddonStore.chooseBigBuffer(!AddonStore.bigBuffer) }
            OChip("Tocar a primeira fonte sozinho", AddonStore.autoPlay) { AddonStore.chooseAutoPlay(!AddonStore.autoPlay) }
        }
    }
}

/** Trakt e Simkl: chaves do próprio usuário e ligação por código. */
@Composable
private fun SyncSettings() {
    val scope = rememberCoroutineScope()
    val links = androidx.compose.ui.platform.LocalUriHandler.current
    var tId by remember { mutableStateOf(Sync.traktId) }
    var tSecret by remember { mutableStateOf(Sync.traktSecret) }
    var sId by remember { mutableStateOf(Sync.simklId) }
    var pairing by remember { mutableStateOf<Pairing?>(null) }
    var status by remember { mutableStateOf("") }

    fun connect(provider: String) {
        Sync.saveKeys(tId, tSecret, sId)
        status = "Pedindo o código…"
        scope.launch {
            val p = runCatching { Sync.start(provider) }.getOrNull()
            if (p == null) { status = "Não consegui. Confira as chaves e a internet."; return@launch }
            pairing = p
            status = "Digite o código no site e volte aqui."
            val ok = Sync.wait(p)
            pairing = null
            status = if (ok) "Conectado" else "Não deu certo ou o código expirou. Tente de novo."
            if (ok && provider == Sync.TRAKT) Sync.loadWatched()
        }
    }

    Heading("Trakt e Simkl")
    Text("Marca filmes e episódios como vistos. Crie seu app em trakt.tv/oauth/applications (redirect urn:ietf:wg:oauth:2.0:oob) e em simkl.com/settings/developer.", color = Sp.Dim, fontSize = 12.sp)
    OutlinedTextField(tId, { tId = it }, Modifier.fillMaxWidth(), singleLine = true,
        visualTransformation = PasswordVisualTransformation(), label = { Text("Trakt Client ID") })
    OutlinedTextField(tSecret, { tSecret = it }, Modifier.fillMaxWidth(), singleLine = true,
        visualTransformation = PasswordVisualTransformation(), label = { Text("Trakt Client Secret") })
    OutlinedTextField(sId, { sId = it }, Modifier.fillMaxWidth(), singleLine = true,
        visualTransformation = PasswordVisualTransformation(), label = { Text("Simkl Client ID") })
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (Sync.connected(Sync.TRAKT)) Button(onClick = { Sync.disconnect(Sync.TRAKT); status = "Trakt desconectado" }) { Text("Sair do Trakt") }
        else Button(onClick = { connect(Sync.TRAKT) }, enabled = tId.isNotBlank() && tSecret.isNotBlank()) { Text("Conectar Trakt") }
        if (Sync.connected(Sync.SIMKL)) Button(onClick = { Sync.disconnect(Sync.SIMKL); status = "Simkl desconectado" }) { Text("Sair do Simkl") }
        else Button(onClick = { connect(Sync.SIMKL) }, enabled = sId.isNotBlank()) { Text("Conectar Simkl") }
    }
    pairing?.let { p ->
        Text(p.code, color = Sp.Green, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 8.dp))
        TextButton(onClick = { runCatching { links.openUri(p.url) } }) { Text("Abrir ${p.url}") }
    }
    Text(status, color = Sp.Dim)
}

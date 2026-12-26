package com.aurora.music.ui.addons

import com.aurora.music.ui.MascoteAviso
import com.aurora.music.ui.Novidade
import com.aurora.music.ui.Mascote
import com.aurora.music.ui.Humor
import androidx.compose.foundation.horizontalScroll
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.runtime.saveable.rememberSaveable
import com.aurora.music.ui.AcaoIcone
import com.aurora.music.ui.Capsula
import com.aurora.music.ui.Continuar
import com.aurora.music.ui.Destaque
import com.aurora.music.ui.Gostos
import com.aurora.music.ui.TituloFileira
import com.aurora.music.ui.Top10
import com.aurora.music.ui.colunas
import com.aurora.music.ui.compartilhar
import com.aurora.music.ui.grade
import com.aurora.music.ui.resultados
import com.aurora.music.ui.sortear
import com.aurora.music.ui.tvFocus
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.animation.Crossfade
import androidx.compose.ui.Alignment
import androidx.compose.foundation.border
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import com.aurora.music.ui.Tv
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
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

// limite pelo tamanho das imagens (KB): 1/8 da memória do app, metade disso no modo leve
private val cache = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 1024 / if (com.aurora.music.Leve.on) 16 else 8).toInt()) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4 / 1024
}

@Composable
internal fun remoteImage(url: String): ImageBitmap? {
    val img by produceState(cache.get(url), url) {
        value = cache.get(url)
        if (value == null && url.startsWith("http")) value = withContext(Dispatchers.IO) {
            com.aurora.music.ui.ImageCache.load(url, 600)?.asImageBitmap()?.also { cache.put(url, it) }
        }
    }
    return img
}

/** Borda branca quando o item está em foco (controle remoto da TV). Vai antes do clickable. */
@Composable
private fun Modifier.focusRing(): Modifier {
    var focused by remember { mutableStateOf(false) }
    return this.onFocusChanged { focused = it.isFocused }
        .border(if (focused) 3.dp else 0.dp, if (focused) Color.White else Color.Transparent, RoundedCornerShape(4.dp))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Poster(m: Meta, onClick: () -> Unit) {
    val img = remoteImage(m.poster)
    val w = AddonStore.posterWidth
    val toque = remember { MutableInteractionSource() }
    val apertado by toque.collectIsPressedAsState()
    val escala by animateFloatAsState(if (apertado) .94f else 1f, label = "aperto")
    val visivel by animateFloatAsState(if (img != null) 1f else 0f, tween(350), label = "capa")
    var previa by remember { mutableStateOf(false) }
    val lugar = remember { com.aurora.music.ui.LugarDaCapa() }
    Box(
        Modifier.size(w.dp, (w * 3 / 2).dp).onFocusChanged { if (it.isFocused || it.hasFocus) SofaFoco.meta = m }.then(lugar.medir).graphicsLayer { scaleX = escala; scaleY = escala }.tvFocus(10)
            .clip(RoundedCornerShape(10.dp)).background(Sp.Card).border(1.dp, Color.White.copy(alpha = .10f), RoundedCornerShape(10.dp))
            .combinedClickable(interactionSource = toque, indication = null, onLongClick = { previa = true }, onClick = { lugar.marcar(); onClick() }),
        contentAlignment = Alignment.Center,
    ) {
        if (img != null) Image(img, m.name, Modifier.fillMaxSize().graphicsLayer { alpha = visivel }, contentScale = ContentScale.Crop)
        else Text(m.name, color = Color.LightGray, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(6.dp))
        // nome e tipo dentro da capa, sobre um degradê
        if (img != null) androidx.compose.foundation.layout.Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .92f))))
                .padding(start = 7.dp, end = 7.dp, top = 22.dp, bottom = 6.dp),
        ) {
            Text(m.name, color = Color.White, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(if (m.type == "series") "Série" else "Filme", color = Color(0xFFB8B8B8), fontSize = 10.sp)
        }
        if (m.id in Novidade.series) Text("NOVO EPISÓDIO", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black, maxLines = 1,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp).background(Color(0xFFE50914), RoundedCornerShape(2.dp)).padding(horizontal = 5.dp, vertical = 2.dp))
    }
    if (previa) com.aurora.music.ui.Previa(m, onClick) { previa = false }
}

/** Abas com o risco vermelho em cima da escolhida. */
@Composable
private fun Abas(nomes: List<String>, atual: String?, onEscolher: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        nomes.forEach { n ->
            Column(Modifier.width(IntrinsicSize.Max).tvFocus(4).clickable { onEscolher(n) }) {
                Box(Modifier.fillMaxWidth().height(4.dp).background(if (n == atual) Color(0xFFE50914) else Color.Transparent))
                Text(n, color = if (n == atual) Color.White else Sp.Dim, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
    }
}

/** Episódio com miniatura, progresso e sinopse. */
@Composable
private fun Episodio(e: Ep, visto: Boolean, novo: Boolean, onClick: () -> Unit) {
    val img = remoteImage(e.thumb)
    val parado = LibraryStore.watching.firstOrNull { it.videoId == e.id }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRing().clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(128.dp, 72.dp).clip(RoundedCornerShape(4.dp)).background(Sp.Card), contentAlignment = Alignment.Center) {
                img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(32.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .5f)))
                if (parado != null && parado.dur > 0) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth((parado.pos.toFloat() / parado.dur).coerceIn(0f, 1f)).height(3.dp).background(Color(0xFFE50914)))
            }
            Text("${e.number}. ${e.title}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 12.dp))
            if (novo && !visto) Text("NOVO", color = Color(0xFFE50914), fontSize = 11.sp, fontWeight = FontWeight.Black)
            if (visto) Text("✓", color = Sp.Green, fontWeight = FontWeight.Bold)
        }
        if (e.overview.isNotBlank()) Text(e.overview, color = Sp.Dim, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun Heading(t: String) =
    Text(t, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(vertical = 10.dp))

@Composable
internal fun CatalogRow(a: Addon, c: Catalog, query: String, onOpen: (Meta) -> Unit) {
    val carregado by produceState(AddonStore.emCache(a, c, query), a.url, c.id, c.type, query) {
        value = AddonStore.emCache(a, c, query)
        if (value == null) value = AddonStore.catalog(a, c, query)
    }
    val list = carregado
    if (list == null) com.aurora.music.ui.FileiraCarregando()
    if (list.isNullOrEmpty()) return
    TituloFileira("${c.name} · ${if (c.type == "series") "Séries" else if (c.type == "movie") "Filmes" else c.type}")
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(list) { m -> Poster(m) { onOpen(m) } } }
}

@Composable
fun AddonsScreen() {
    val context = LocalContext.current
    remember { Profiles.init(context); AddonStore.init(context); LibraryStore.init(context); Gostos.init(context); Extras.init(context); Sync.init(context); Servers.init(context); Downloads.init(context); Novidade.carregar(context) }
    var resume by remember { mutableStateOf<Progress?>(null) }
    var open by remember { mutableStateOf<Meta?>(null) }
    LaunchedEffect(Seguinte.abrir) { Seguinte.abrir?.let { open = it; Seguinte.abrir = null } }
    var settings by remember { mutableStateOf(false) }
    var downloads by remember { mutableStateOf(false) }
    var servers by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    var browser by remember { mutableStateOf(false) }
    if (browser) AddonBrowser { browser = false }
    var query by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    // primeira vez: instala o Cinemeta (catálogo e informações, sem vídeos)
    LaunchedEffect(Unit) {
        AddonStore.installDefaults()
        if (AddonStore.addons.isEmpty()) error = "Sem conexão. Abra os ajustes para instalar um addon."
    }
    val pending = com.aurora.music.ui.PendingResume.item
    LaunchedEffect(pending) {
        if (pending != null) {
            settings = false; downloads = false; servers = false
            resume = pending.takeIf { it.videoId.isNotEmpty() }; open = pending.meta
            com.aurora.music.ui.PendingResume.item = null
        }
    }
    LaunchedEffect(typed) { delay(600); query = typed.trim() }
    BackHandler(enabled = settings || downloads || open != null) { if (settings) settings = false else if (downloads) downloads = false else { open = null; resume = null } }

    var tipo by rememberSaveable { mutableStateOf("") } // "", "movie" ou "series"
    var genero by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var autoStart by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var genreMenu by remember { mutableStateOf(false) }
    var retro by remember { mutableStateOf(false) }
    if (retro) com.aurora.music.ui.RetrospectivaFilmes { retro = false }
    val scope = rememberCoroutineScope()
    fun abrir(m: Meta, tocar: Boolean) { resume = null; autoStart = tocar; open = m }
    fun fecharBusca() { searching = false; typed = ""; query = "" }
    BackHandler(enabled = open == null && !settings && !downloads && !servers && (searching || genero.isNotEmpty() || tipo.isNotEmpty())) {
        if (searching) fecharBusca() else if (genero.isNotEmpty()) genero = "" else tipo = ""
    }

    val topo: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("PANDA ", color = Color(0xFFE50914), fontSize = 20.sp, fontWeight = FontWeight.Black)
                Text("PLAY", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                IconButton(onClick = { if (searching) fecharBusca() else searching = true }, Modifier.tvFocus()) {
                    Icon(if (searching) Icons.Rounded.Close else Icons.Rounded.Search, "Buscar", tint = Color.White)
                }
                Box {
                    IconButton(onClick = { menu = true }, Modifier.tvFocus()) { Icon(Icons.Rounded.MoreVert, "Mais opções", tint = Color.White) }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text("Ajustes e addons") }, { menu = false; settings = true })
                        DropdownMenuItem({ Text("Procurar addons") }, { menu = false; browser = true })
                        DropdownMenuItem({ Text("Servidores") }, { menu = false; servers = true })
                        DropdownMenuItem({ Text("Baixados") }, { menu = false; downloads = true })
                        DropdownMenuItem({ Text("Assistir junto") }, { menu = false; com.aurora.music.ui.Sala.dialogo = true })
                        DropdownMenuItem({ Text("Retrospectiva de filmes") }, { menu = false; retro = true })
                    }
                }
            }
            Row(
                Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (tipo.isNotEmpty() || genero.isNotEmpty()) Capsula("✕", false) { tipo = ""; genero = "" }
                Capsula("Séries", tipo == "series") { tipo = "series"; genero = "" }
                Capsula("Filmes", tipo == "movie") { tipo = "movie"; genero = "" }
                Box {
                    Capsula(genero.ifEmpty { "Categorias" } + " ▾", genero.isNotEmpty()) { genreMenu = true }
                    val generos = AddonStore.addons.flatMap { a -> a.catalogs.filter { !it.needsExtra && (tipo.isEmpty() || it.type == tipo) }.flatMap { it.genres } }.distinct()
                    DropdownMenu(genreMenu, { genreMenu = false }, Modifier.heightIn(max = 360.dp)) {
                        if (generos.isEmpty()) DropdownMenuItem({ Text("Sem categorias nos addons") }, { genreMenu = false })
                        generos.forEach { g -> DropdownMenuItem({ Text(g) }, { genreMenu = false; genero = g }) }
                    }
                }
                Capsula("🎲 Surpresa", false) {
                    scope.launch {
                        val m = sortear(tipo)
                        if (m != null) abrir(m, false)
                        else android.widget.Toast.makeText(context, "Não achei agora. Confira a internet.", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    val current = open
    when {
        settings -> Settings { settings = false }
        downloads -> DownloadsScreen { downloads = false }
        servers -> ServersScreen { servers = false }
        current != null -> key(current.id) {
            Details(current, resume, onOpen = { abrir(it, false) }, autoStart = autoStart, onStarted = { autoStart = false }) { open = null; resume = null; autoStart = false }
        }
        searching -> {
            val found = if (query.isEmpty()) null else resultados("", "", query)
            val cols = colunas()
            LaunchedEffect(query, found?.size) { if (!found.isNullOrEmpty()) { delay(1_500); Gostos.buscou(query) } }
            LazyColumn(Modifier.fillMaxSize().background(Color.Black)) {
                item {
                    topo()
                    if (com.aurora.music.ui.Tv.active) com.aurora.music.ui.TecladoTv(typed, { typed = it }, 13, Modifier.fillMaxWidth().padding(16.dp, 8.dp))
                    else OutlinedTextField(typed, { typed = it }, Modifier.fillMaxWidth().padding(16.dp, 8.dp), singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, null) }, label = { Text("Filmes e séries") })
                    if (query.isEmpty() && Gostos.buscas.isNotEmpty()) {
                        TituloFileira("Buscas recentes")
                        Gostos.buscas.forEach { b -> Text(b, color = Color.White, fontSize = 15.sp, modifier = Modifier.fillMaxWidth().clickable { typed = b }.padding(16.dp, 10.dp)) }
                        TextButton(onClick = { Gostos.limparBuscas() }, Modifier.padding(start = 4.dp)) { Text("Limpar buscas") }
                    }
                    if (query.isNotEmpty() && found == null) com.aurora.music.ui.Esqueleto(3)
                    if (found?.isEmpty() == true) Text("Nada encontrado para \"$query\".", color = Sp.Dim, modifier = Modifier.padding(16.dp))
                }
                grade(found.orEmpty(), cols, { abrir(it, false) })
            }
        }
        genero.isNotEmpty() -> {
            val found = resultados(tipo, genero, "")
            val cols = colunas()
            LazyColumn(Modifier.fillMaxSize().background(Color.Black)) {
                item { topo(); TituloFileira(genero); if (found == null) com.aurora.music.ui.Esqueleto(3) }
                grade(found.orEmpty(), cols, { abrir(it, false) })
            }
        }
        else -> Column(Modifier.fillMaxSize().background(Color.Black)) {
        if (com.aurora.music.ui.Tv.active) SofaTv()
        LazyColumn(Modifier.fillMaxSize().background(Color.Black), contentPadding = PaddingValues(bottom = 24.dp)) {
            item { if (com.aurora.music.ui.Tv.active) topo() else Destaque(tipo, ::abrir, topo) }
            if (error.isNotEmpty() && AddonStore.addons.isEmpty()) item { Text(error, color = Sp.Dim, modifier = Modifier.padding(16.dp)) }
            item { Continuar(tipo) { p, tocar -> resume = p; autoStart = tocar; open = p.meta } }
            val lista = LibraryStore.saved.filter { tipo.isEmpty() || it.type == tipo }
            val comNovo = lista.filter { it.id in Novidade.series }
            if (comNovo.isNotEmpty()) item {
                TituloFileira("Episódios novos")
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(comNovo) { m -> Poster(m) { abrir(m, false) } } }
            }
            if (lista.isNotEmpty()) item {
                TituloFileira("Minha lista")
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(lista) { m -> Poster(m) { abrir(m, false) } } }
            }
            item { com.aurora.music.ui.FileiraTrailers(tipo) { abrir(it, false) } }
            item { ParaVoce(tipo) { abrir(it, false) } }
            item { Top10(tipo) { abrir(it, false) } }
            Gostos.ultimo?.takeIf { tipo.isEmpty() || it.type == tipo }?.let { u ->
                item { Semelhantes(u, "Porque você curtiu ${u.name}") { abrir(it, false) } }
            }
            AddonStore.addons.forEach { a ->
                items(a.catalogs.filter { (tipo.isEmpty() || it.type == tipo) && !it.needsExtra && AddonStore.key(a, it) !in AddonStore.hidden }) { c -> CatalogRow(a, c, "") { abrir(it, false) } }
            }
        }
        }
    }
}

/** Fileira com títulos do mesmo gênero. */
@Composable
private fun ParaVoce(tipo: String, onOpen: (Meta) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val r by produceState("" to emptyList<Meta>(), tipo, AddonStore.addons.size) { value = paraVoce(context, tipo) }
    if (r.second.isEmpty()) return
    Column {
        TituloFileira("Para você: ${r.first}")
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(r.second) { x -> Poster(x) { onOpen(x) } } }
    }
}

@Composable
private fun Semelhantes(m: Meta, titulo: String, onOpen: (Meta) -> Unit) {
    val list by produceState(emptyList<Meta>(), m.id, AddonStore.addons.size) {
        value = emptyList()
        val genero = runCatching { AddonStore.info(m) }.getOrNull()?.genres?.substringBefore(" · ").orEmpty()
        if (genero.isEmpty()) return@produceState
        for (a in AddonStore.addons) {
            val c = a.catalogs.firstOrNull { it.type == m.type && !it.needsExtra && genero in it.genres } ?: continue
            value = AddonStore.catalog(a, c, "", genero).filter { it.id != m.id }.take(20)
            if (value.isNotEmpty()) break
        }
    }
    if (list.isEmpty()) return
    TituloFileira(titulo)
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(list) { x -> Poster(x) { onOpen(x) } } }
}

@Composable
internal fun Details(
    m: Meta, resume: Progress?,
    onOpen: ((Meta) -> Unit)? = null, // nulo (áreas kids/anime): sem "Títulos semelhantes"
    autoStart: Boolean = false, onStarted: () -> Unit = {},
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var info by remember(m) { mutableStateOf<Info?>(null) }
    var loading by remember(m) { mutableStateOf(true) }
    var season by remember(m) { mutableIntStateOf(1) }
    var picked by remember(m) { mutableStateOf(resume?.let { it.videoId to it.title }) } // id, título
    var streams by remember(m) { mutableStateOf<List<Stream>?>(null) }
    var dlMessage by remember(m) { mutableStateOf("") }
    val context = androidx.compose.ui.platform.LocalContext.current

    var started by remember(m) { mutableStateOf(false) }
    var aba by rememberSaveable(m.id) { mutableStateOf("") }
    remember { Gostos.init(context) }
    val novos = remember(m) { Novidade.episodios(context, m.id) }
    LaunchedEffect(m) { Novidade.visto(context, m.id) }
    val naLista = LibraryStore.saved.any { it.id == m.id }
    LaunchedEffect(info, naLista) { if (naLista && m.type == "series") Novidade.registrar(context, m.id, info?.episodes.orEmpty()) }

    // busca as legendas e abre o player
    fun play(id: String, title: String, s: Stream, from: Long? = null) {
        scope.launch {
            val subs = if (AddonStore.subtitle == "off") emptyList()
            else withTimeoutOrNull(6_000) { AddonStore.subtitles(m.type, id) }.orEmpty()
            val eps = info?.episodes.orEmpty()
            val i = eps.indexOfFirst { it.id == id }
            // temporada 0 é de extras: não entra na sequência
            val next = if (i < 0) emptyList() else eps.drop(i + 1).filter { it.season > 0 }
            Playing.request = PlayRequest(m, id, title, s, subs, next, start = from)
        }
    }

    var extra by remember(m) { mutableStateOf(Extra()) }
    LaunchedEffect(m) { extra = Extras.load(m) }
    LaunchedEffect(Unit) { Sync.loadWatched() } // o que o Trakt já marcou como visto
    val seen = Sync.watched[m.id].orEmpty()

    LaunchedEffect(m) {
        info = AddonStore.info(m)
        loading = false
        // abre na temporada do episódio novo
        info?.episodes?.lastOrNull { it.id in novos }?.let { season = it.season }
        if (m.type != "series") picked = m.id to m.name
        // "Assistir" no destaque de uma série: começa pelo primeiro episódio
        else if (autoStart && picked == null) info?.episodes?.firstOrNull { it.season > 0 }?.let { season = it.season; picked = it.id to "${m.name} T${it.season}E${it.number}" }
    }
    LaunchedEffect(picked) {
        val p = picked ?: return@LaunchedEffect
        streams = null
        val found = AddonStore.streams(m.type, p.first)
        streams = found
        if (AddonStore.autoPlay || (autoStart && !started)) found.firstOrNull()?.let { started = true; onStarted(); play(p.first, p.second, it) }
    }

    val cols = colunas()
    val similarGenre = info?.genres?.substringBefore(" · ").orEmpty()
    val similar by produceState(emptyList<Meta>(), m.id, similarGenre) {
        if (onOpen == null || similarGenre.isEmpty()) return@produceState
        for (a in AddonStore.addons) {
            val c = a.catalogs.firstOrNull { it.type == m.type && !it.needsExtra && similarGenre in it.genres } ?: continue
            value = AddonStore.catalog(a, c, "", similarGenre).filter { it.id != m.id }.take(cols * 4)
            if (value.isNotEmpty()) break
        }
    }
    fun assistir(from: Long? = null) {
        val p = picked
        val s = streams?.firstOrNull()
        if (p != null && s != null) play(p.first, p.second, s, from)
        else if (m.type == "series") info?.episodes?.firstOrNull { it.season == season }?.let { picked = it.id to "${m.name} T${it.season}E${it.number}" }
    }

    fun LazyListScope.fontes() {
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                if (m.type == "series") TextButton(onClick = { picked = null }) { Text("‹ Episódios") }
                Heading("Fontes")
                if (streams == null) MascoteAviso(Humor.CARREGANDO, "Carregando…")
                if (streams?.isEmpty() == true) Text("Nenhuma fonte com link direto. Instale em Addons um addon de vídeo que você tenha direito de usar.", color = Sp.Dim)
            }
        }
        items(streams.orEmpty()) { s ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(6.dp)).background(Sp.Card), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).focusRing().clickable { picked?.let { play(it.first, it.second, s) } }.padding(14.dp)) {
                    Text("▶ ${s.label.substringBefore('\n')}", color = Sp.Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(s.label.substringAfter('\n', "Fonte").trim(), color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
                TextButton(onClick = { picked?.let { dlMessage = Downloads.start(context, m, it.first, it.second, s) } }) { Text("Baixar") }
            }
        }
    }

    // na TV o foco já começa no "Assistir", uma vez
    val focoAssistir = remember(m) { androidx.compose.ui.focus.FocusRequester() }
    var focou by remember(m) { mutableStateOf(false) }
    val podeAssistir = if (m.type == "series") info != null else !streams.isNullOrEmpty()
    LaunchedEffect(podeAssistir) {
        if (com.aurora.music.ui.Tv.active && podeAssistir && !focou) {
            delay(100)
            focou = runCatching { focoAssistir.requestFocus() }.isSuccess
        }
    }
    val abertura = com.aurora.music.ui.aberturaDaCapa()

    LazyColumn(Modifier.fillMaxSize().then(abertura).background(Color.Black)) {
        item {
            val back = remoteImage((if (AddonStore.backdrop) info?.background.orEmpty() else "").ifBlank { m.poster })
            Box(Modifier.fillMaxWidth().height(if (com.aurora.music.ui.Tv.active) 340.dp else 300.dp).background(Sp.Card)) {
                back?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(0.4f to Color.Transparent, 0.8f to Color.Black.copy(alpha = .75f), 1f to Color.Black)))
                IconButton(onClick = onBack, Modifier.align(Alignment.TopStart).padding(8.dp).tvFocus().clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .55f))) {
                    Icon(Icons.Rounded.ArrowBack, "Voltar", tint = Color.White)
                }
                Text(m.name, color = Color.White, fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Black, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp, vertical = 4.dp))
            }
            Column(Modifier.padding(horizontal = 16.dp)) {
                val facts = listOf(info?.year.orEmpty(), info?.rating.orEmpty().let { if (it.isBlank()) "" else "★ $it" }, info?.genres.orEmpty())
                    .filter { it.isNotBlank() }.joinToString("   ")
                if (facts.isNotEmpty()) Text(facts, color = Sp.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                if ("filme" in seen) Text("✓ Já visto", color = Sp.Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Button(
                    onClick = { assistir() },
                    enabled = podeAssistir,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).focusRequester(focoAssistir).tvFocus(4),
                ) {
                    val sec = (resume?.pos ?: 0L) / 1000
                    Icon(Icons.Rounded.PlayArrow, null)
                    Text(if (sec > 0) "Continuar de %d:%02d".format(sec / 60, sec % 60) else "Assistir", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Button(
                    onClick = { val p = picked; val s = streams?.firstOrNull(); if (p != null && s != null) dlMessage = Downloads.start(context, m, p.first, p.second, s) },
                    enabled = !streams.isNullOrEmpty(),
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B2B2B), contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().tvFocus(4),
                ) { Text("⤓  Baixar", fontWeight = FontWeight.Bold) }
                if (dlMessage.isNotEmpty()) Text(dlMessage, color = Sp.Dim, fontSize = 12.sp)
                if (extra.ratings.isNotEmpty()) Text(extra.ratings, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                Text(extra.overview.ifBlank { info?.description.orEmpty() }, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                if (extra.cast.isNotEmpty()) Text("Elenco: ${extra.cast}", color = Sp.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                if (extra.error.isNotEmpty()) Text(extra.error, color = Sp.Dim, fontSize = 12.sp)
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    val saved = LibraryStore.saved.any { it.id == m.id }
                    val liked = m.id in Gostos.curtidos
                    AcaoIcone(if (saved) Icons.Rounded.Check else Icons.Rounded.Add, "Minha lista") { LibraryStore.toggle(m) }
                    AcaoIcone(Icons.Rounded.ThumbUp, if (liked) "Curtido" else "Gostei", if (liked) Color(0xFFE50914) else Color.White) { Gostos.curtir(m) }
                    AcaoIcone(Icons.Rounded.Share, "Enviar") { compartilhar(context, m) }
                    if ((resume?.pos ?: 0L) > 0) AcaoIcone(Icons.Rounded.Replay, "Do começo") { assistir(0L) }
                }
                if (loading) com.aurora.music.ui.Esqueleto(4)
            }
        }
        val eps = info?.episodes.orEmpty()
        val trailers = info?.trailers.orEmpty()
        val serie = m.type == "series"
        // filme: as fontes ficam logo abaixo dos botões
        if (!serie && picked != null) {
            fontes()
        }
        val abas = listOfNotNull(
            "Episódios".takeIf { serie },
            "Semelhantes".takeIf { onOpen != null && similar.isNotEmpty() },
            "Trailers".takeIf { trailers.isNotEmpty() },
        )
        val atual = aba.takeIf { it in abas } ?: abas.firstOrNull()
        if (abas.isNotEmpty()) item { Abas(abas, atual) { aba = it } }
        when (atual) {
            "Episódios" -> if (picked == null) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 16.dp), modifier = Modifier.padding(vertical = 10.dp)) {
                        items(eps.map { it.season }.distinct()) { s -> OChip("Temporada $s", season == s) { season = s } }
                    }
                }
                items(eps.filter { it.season == season }) { e ->
                    Episodio(e, "${e.season}:${e.number}" in seen, e.id in novos) { picked = e.id to "${m.name} T${e.season}E${e.number}" }
                }
            } else {
                fontes()
            }
            "Semelhantes" -> onOpen?.let { grade(similar, cols, it) }
            "Trailers" -> item { com.aurora.music.ui.TrailersECenas(trailers) }
        }
        item { Spacer(Modifier.height(24.dp)) }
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
        item { BackupSettings() }
        item {
            Heading("Avisos")
            val c = LocalContext.current
            var ligado by remember { mutableStateOf(Novidade.ligado(c)) }
            var resultado by remember { mutableStateOf("") }
            OChip("Avisar episódio novo da Minha lista", ligado) { ligado = !ligado; Novidade.ligar(c, ligado) }
            OChip("Verificar agora", false) {
                resultado = "Verificando…"
                scope.launch {
                    val n = runCatching { Novidade.verificar(c, agora = true) }.getOrDefault(0)
                    resultado = if (n == 0) "Nenhuma série conferida. Veja se há séries na Minha lista e se a internet está ligada."
                    else "Séries conferidas: $n. Com episódio novo: ${Novidade.series.size}."
                }
            }
            if (resultado.isNotEmpty()) Text(resultado, color = Sp.Dim, fontSize = 12.sp)
        }
        item {
            Heading("Pular abertura")
            val pularCtx = LocalContext.current
            remember { com.aurora.music.ui.Aberturas.init(pularCtx) }
            OChip("Pular abertura e resumo sozinho", com.aurora.music.ui.Aberturas.sozinho) { com.aurora.music.ui.Aberturas.ligarSozinho(!com.aurora.music.ui.Aberturas.sozinho) }
            OChip("Buscar os tempos no TheIntroDB", com.aurora.music.ui.Aberturas.online) { com.aurora.music.ui.Aberturas.ligarOnline(!com.aurora.music.ui.Aberturas.online) }
            Heading("Vinheta")
            val ctx = LocalContext.current
            remember { Gostos.init(ctx) }
            var preview by remember { mutableStateOf(false) }
            OChip("Reduzir animações", com.aurora.music.ui.Movimento.reduzir) { com.aurora.music.ui.Movimento.ligar(!com.aurora.music.ui.Movimento.reduzir) }
            OChip("Ursinho antes dos filmes", Gostos.vinheta) { Gostos.ligarVinheta(!Gostos.vinheta) }
            OChip("Ver a vinheta agora", false) { preview = true }
            if (preview) androidx.compose.ui.window.Dialog({ preview = false }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
                com.aurora.music.ui.VinhetaFilme { preview = false }
            }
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
            if (AddonStore.autoNext) {
                Text("Contagem antes do próximo", color = Sp.Dim)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 8, 15).forEach { v -> OChip("$v s", AddonStore.espera == v) { AddonStore.chooseEspera(v) } }
                }
                Text("Perguntar se ainda está assistindo", color = Sp.Dim)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3 to "Após 3", 5 to "Após 5", 0 to "Nunca").forEach { (v, l) -> OChip(l, AddonStore.perguntar == v) { AddonStore.choosePerguntar(v) } }
                }
            }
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

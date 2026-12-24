package com.aurora.music.ui.iptv

import com.aurora.music.ui.ChannelOverlay
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.BitmapFactory
import android.util.LruCache
import android.view.LayoutInflater
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.aurora.music.R
import com.aurora.music.iptv.IptvEpisode
import com.aurora.music.iptv.IptvItem
import com.aurora.music.iptv.IptvProfile
import com.aurora.music.iptv.IptvStore
import com.aurora.music.iptv.Kind
import com.aurora.music.online.VideoHost
import com.aurora.music.ui.online.OChip
import com.aurora.music.ui.theme.Sp
import com.aurora.music.ui.TituloFileira
import com.aurora.music.ui.tvFocus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private val imgCache = LruCache<String, ImageBitmap>(com.aurora.music.Leve.cache(140))
private val imgGate = Semaphore(4)

private val sections = listOf("Filmes", "Séries", "TV ao vivo")

/** Filmes, séries e TV ao vivo do seu provedor IPTV (Xtream Codes ou lista M3U). */
@Composable
fun IptvScreen(onPlay: (title: String, url: String) -> Unit) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    remember { IptvStore.init(context) }
    val profile = IptvStore.profile

    var section by rememberSaveable { mutableIntStateOf(0) }
    var category by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf(false) }
    var openSeries by remember { mutableStateOf<IptvItem?>(null) }
    var all by remember { mutableStateOf<List<IptvItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val kind = Kind.values()[section]

    LaunchedEffect(profile, section, reload) {
        if (!profile.ready) return@LaunchedEffect
        loading = true; error = null; all = emptyList()
        try {
            all = IptvStore.load(kind)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.takeIf { it.startsWith("O servidor") } ?: "Não consegui carregar. Confira a internet e os dados do provedor."
        }
        loading = false
    }

    val categories = remember(all) { all.map { it.category }.distinct() }
    val filtered = remember(all, category, query) {
        val q = query.trim().lowercase()
        all.filter { (category.isEmpty() || it.category == category) && (q.isEmpty() || it.name.lowercase().contains(q)) }
    }

    BackHandler(enabled = category.isNotEmpty() && openSeries == null && !editing) { category = "" }
    BackHandler(enabled = openSeries != null) { openSeries = null }
    BackHandler(enabled = editing && profile.ready && openSeries == null) { editing = false }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(300.dp).background(Brush.verticalGradient(listOf(Color(0xFF6D28D9).copy(alpha = 0.30f), Color.Transparent))))
        if (!profile.ready || editing) {
            SetupForm(profile, canCancel = profile.ready, onCancel = { editing = false }) {
                IptvStore.save(it); editing = false; category = ""; query = ""
            }
        } else {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Filmes e TV", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                        Text("Seu provedor IPTV, dentro do app", color = Sp.Dim, fontSize = 13.sp)
                    }
                    IconButton(onClick = { editing = true }) { Icon(Icons.Rounded.Settings, "Provedor IPTV", tint = Color.White) }
                }
                Row(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(50.dp).clip(RoundedCornerShape(50))
                        .background(Sp.Chip).border(1.dp, Sp.Line, RoundedCornerShape(50)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Search, null, tint = Sp.Green, modifier = Modifier.padding(horizontal = 14.dp).size(22.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text("Buscar em ${sections[section].lowercase()}", color = Sp.Dim, fontSize = 15.sp, maxLines = 1)
                        BasicTextField(
                            value = query, onValueChange = { query = it }, singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                            cursorBrush = SolidColor(Sp.Green), modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                        )
                    }
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Limpar busca", tint = Sp.Dim) }
                }
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sections.forEachIndexed { i, s -> OChip(s, section == i) { section = i; category = ""; query = "" } }
                }
                if (categories.size > 1) {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { OChip("Todas", category.isEmpty()) { category = "" } }
                        itemsIndexed(categories.take(80)) { _, c -> OChip(c, category == c) { category = c } }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        loading -> Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = Sp.Green, strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Carregando ${sections[section].lowercase()}…", color = Sp.Dim, fontSize = 14.sp)
                        }
                        error != null -> Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(error.orEmpty(), color = Sp.Dim, fontSize = 14.sp)
                            Spacer(Modifier.height(12.dp))
                            OChip("Tentar de novo", false) { IptvStore.reset(); reload++ }
                        }
                        filtered.isEmpty() -> Text("Nada encontrado.", color = Sp.Dim, fontSize = 14.sp, modifier = Modifier.padding(24.dp))
                        category.isEmpty() && query.isBlank() -> Fileiras(filtered, kind, onCategory = { category = it }) { c ->
                            if (c.kind == Kind.SERIES && c.url == null) openSeries = c
                            else c.url?.let { onPlay(c.name, it) }
                        }
                        kind == Kind.LIVE -> LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                            items(filtered.size) { i ->
                                val c = filtered[i]
                                Row(
                                    Modifier.fillMaxWidth().clickable { c.url?.let { onPlay(c.name, it) } }.padding(horizontal = 16.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(Sp.Chip)) { RemoteImage(c.poster, Modifier.fillMaxSize(), 160) }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(c.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(c.category, color = Sp.Dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text("AO VIVO", color = Color.Black, fontSize = 9.sp, fontWeight = FontWeight.Black,
                                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Sp.Green).padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                            }
                        }
                        else -> LazyVerticalGrid(
                            columns = GridCells.Adaptive(104.dp),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(filtered.size) { i ->
                                val c = filtered[i]
                                PosterCard(c) {
                                    if (c.kind == Kind.SERIES && c.url == null) openSeries = c
                                    else c.url?.let { onPlay(c.name, it) }
                                }
                            }
                        }
                    }
                }
            }
        }
        openSeries?.let { s -> SeriesDetail(s, onBack = { openSeries = null }, onPlay = onPlay) }
    }
}

/** Início da TV no estilo streaming: um destaque e uma fileira por categoria. */
@Composable
private fun Fileiras(itens: List<IptvItem>, kind: Kind, onCategory: (String) -> Unit, onOpen: (IptvItem) -> Unit) {
    val grupos = remember(itens) { itens.groupBy { it.category }.toList() }
    // destaque: sorteado entre os mais bem avaliados que têm capa
    val destaque = remember(itens) {
        if (kind == Kind.LIVE) null
        else itens.filter { !it.poster.isNullOrBlank() }.sortedByDescending { it.rating?.toFloatOrNull() ?: 0f }.take(20).randomOrNull()
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        destaque?.let { d -> item { DestaqueIptv(d) { onOpen(d) } } }
        items(grupos.size) { n ->
            val (nome, lista) = grupos[n]
            Row(verticalAlignment = Alignment.Bottom) {
                Box(Modifier.weight(1f)) { TituloFileira(nome.ifBlank { "Outros" }) }
                if (nome.isNotEmpty()) Text("Ver tudo", color = Sp.Dim, fontSize = 13.sp,
                    modifier = Modifier.tvFocus().clickable { onCategory(nome) }.padding(horizontal = 16.dp, vertical = 8.dp))
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val visiveis = lista.take(25)
                items(visiveis.size) { i ->
                    val c = visiveis[i]
                    if (kind == Kind.LIVE) Column(Modifier.width(148.dp).tvFocus(6).clickable { onOpen(c) }) {
                        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(6.dp)).background(Sp.Chip)) {
                            RemoteImage(c.poster, Modifier.fillMaxSize().padding(8.dp), 240, ContentScale.Fit)
                        }
                        Text(c.name, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                    } else PosterCard(c, Modifier.width(112.dp)) { onOpen(c) }
                }
            }
        }
    }
}

@Composable
private fun DestaqueIptv(c: IptvItem, onClick: () -> Unit) {
    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(380.dp).clip(RoundedCornerShape(12.dp)).background(Sp.Chip)) {
        RemoteImage(c.poster, Modifier.fillMaxSize(), 800)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black)))
        Column(Modifier.align(Alignment.BottomCenter).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(c.name, color = Color.White, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Black, maxLines = 2,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Box(Modifier.padding(top = 12.dp).tvFocus(4).clip(RoundedCornerShape(4.dp)).background(Color.White).clickable(onClick = onClick)
                .padding(horizontal = 24.dp, vertical = 10.dp)) {
                Text(if (c.url == null) "Ver episódios" else "▶  Assistir", color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PosterCard(c: IptvItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.tvFocus(6).clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(6.dp)).background(Sp.Chip)) {
            RemoteImage(c.poster, Modifier.fillMaxSize(), 360)
            c.rating?.let {
                Text("★ $it", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.7f)).padding(horizontal = 7.dp, vertical = 3.dp))
            }
        }
        Text(c.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun SeriesDetail(series: IptvItem, onBack: () -> Unit, onPlay: (String, String) -> Unit) {
    var failed by remember(series.id) { mutableStateOf(false) }
    val episodes by produceState<List<IptvEpisode>?>(null, series.id) {
        value = try { IptvStore.episodes(series) } catch (e: CancellationException) { throw e } catch (e: Exception) { failed = true; emptyList() }
    }
    var season by rememberSaveable(series.id) { mutableIntStateOf(-1) }
    val list = episodes
    val seasons = remember(list) { list?.map { it.season }?.distinct().orEmpty() }
    val current = if (season in seasons) season else seasons.firstOrNull() ?: 1

    Column(Modifier.fillMaxSize().background(Sp.Bg).statusBarsPadding().clickable(enabled = false) {}) {
        Row(Modifier.padding(start = 4.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Voltar", tint = Color.White) }
            Text(series.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (seasons.size > 1) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(seasons) { _, s -> OChip("Temporada $s", current == s) { season = s } }
            }
        }
        when {
            list == null -> Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(Modifier.size(20.dp), color = Sp.Green, strokeWidth = 2.dp)
            }
            list.isEmpty() -> Text(if (failed) "Não consegui carregar os episódios." else "Sem episódios.", color = Sp.Dim, fontSize = 14.sp, modifier = Modifier.padding(24.dp))
            else -> {
                val eps = list.filter { it.season == current }
                LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(eps.size) { i ->
                        val e = eps[i]
                        Row(
                            Modifier.fillMaxWidth().clickable { onPlay("${series.name} · T${e.season}E${e.number}", e.url) }.padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.width(112.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(Sp.Chip)) { RemoteImage(e.image ?: series.poster, Modifier.fillMaxSize(), 320) }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("T${e.season} · E${e.number}", color = Sp.Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(e.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupForm(profile: IptvProfile, canCancel: Boolean, onCancel: () -> Unit, onSave: (IptvProfile) -> Unit) {
    val context = LocalContext.current
    var xtream by remember { mutableStateOf(profile.xtream) }
    var server by remember { mutableStateOf(profile.server) }
    var user by remember { mutableStateOf(profile.user) }
    var pass by remember { mutableStateOf(profile.pass) }
    var m3u by remember { mutableStateOf(profile.m3u) }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Filmes e TV", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(6.dp))
        Text(
            "Entre com o login do seu provedor IPTV (Xtream Codes) ou com o link de uma lista M3U. O app não vem com canais: você usa a sua própria assinatura.",
            color = Sp.Dim, fontSize = 13.sp,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OChip("Xtream Codes", xtream) { xtream = true }
            OChip("Lista M3U", !xtream) { xtream = false }
        }
        Spacer(Modifier.height(16.dp))
        if (xtream) {
            Field("Servidor (ex.: http://meuprovedor.com:8080)", server, { server = it })
            Spacer(Modifier.height(12.dp))
            Field("Usuário", user, { user = it })
            Spacer(Modifier.height(12.dp))
            Field("Senha", pass, { pass = it }, password = true)
        } else {
            Field("Link da lista M3U", m3u, { m3u = it })
        }
        Spacer(Modifier.height(20.dp))
        Box(
            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(50)).background(Sp.Green).clickable {
                val p = IptvProfile(xtream, server.trim(), user.trim(), pass.trim(), m3u.trim())
                if (p.ready) onSave(p) else Toast.makeText(context, "Preencha todos os campos", Toast.LENGTH_SHORT).show()
            },
            contentAlignment = Alignment.Center,
        ) { Text("Salvar e carregar", color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        if (canCancel) {
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(50)).clickable(onClick = onCancel), contentAlignment = Alignment.Center) {
                Text("Cancelar", color = Sp.Dim, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, password: Boolean = false) {
    Column {
        Text(label, color = Sp.Dim, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp, bottom = 4.dp))
        Box(
            Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(14.dp)).background(Sp.Chip)
                .border(1.dp, Sp.Line, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                cursorBrush = SolidColor(Sp.Green),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun RemoteImage(url: String?, modifier: Modifier, px: Int, scale: ContentScale = ContentScale.Crop) {
    val bmp by produceState<ImageBitmap?>(url?.let { imgCache.get(it) }, url) {
        if (url != null && value == null) {
            value = withContext(Dispatchers.IO) {
                imgGate.withPermit {
                    com.aurora.music.ui.ImageCache.load(url, px)?.asImageBitmap()?.also { imgCache.put(url, it) }
                }
            }
        }
    }
    bmp?.let { Image(it, null, modifier, contentScale = scale) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Player em tela cheia (paisagem) para filme, episódio ou canal. Canal .m3u8 que falha tenta .ts. */
@OptIn(UnstableApi::class)
@Composable
fun IptvPlayer(firstTitle: String, firstUrl: String, onClose: () -> Unit) {
    var channel by remember(firstUrl) { mutableStateOf(firstTitle to firstUrl) }
    val title = channel.first
    val url = channel.second
    val context = LocalContext.current
    val exo = remember { ExoPlayer.Builder(context).build().also { com.aurora.music.Economia.limit(it) } }
    var current by remember(url) { mutableStateOf(url) }
    var attempt by remember(url) { mutableIntStateOf(0) }
    var failed by remember(url) { mutableStateOf(false) }
    remember { com.aurora.music.ui.Gostos.init(context); com.aurora.music.ui.Aberturas.init(context) }
    var intro by remember(url) { mutableStateOf("/movie/" in url.lowercase() && com.aurora.music.ui.Gostos.vinheta) }

    // série: tira "S01E02" do nome para a marcação valer nos outros episódios
    val chaveAbertura = "iptv:" + if ("/series/" in url.lowercase()) title.replace(Regex("(?i)\\s*[-–|]?\\s*([ST]\\d+\\s*E\\d+|\\d+x\\d+).*"), "") else url

    BackHandler(onBack = onClose)

    DisposableEffect(Unit) {
        VideoHost.player?.pause()
        val act = context.findActivity()
        val old = act?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            exo.release()
            act?.requestedOrientation = old
        }
    }
    DisposableEffect(exo) {
        val l = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                if (current.endsWith(".m3u8")) current = current.removeSuffix(".m3u8") + ".ts" else failed = true
            }
        }
        exo.addListener(l)
        onDispose { exo.removeListener(l) }
    }
    LaunchedEffect(current, attempt) {
        failed = false
        exo.setMediaItem(MediaItem.fromUri(current))
        exo.prepare()
        exo.playWhenReady = !intro
    }

    com.aurora.music.ui.JanelinhaEfeito(exo)
    val small = com.aurora.music.ui.Janelinha.ativa

    Box(Modifier.fillMaxSize().background(Color.Black).clickable(enabled = false) {}) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.aurora_player_view, null, false) as PlayerView).apply {
                    useController = true
                    keepScreenOn = true
                    this.player = exo
                }
            },
            update = { it.useController = !small },
        )
        if (!small) ChannelOverlay(title, url) { n, u -> channel = n to u }
        if (!small) Row(
            Modifier.align(Alignment.TopStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent))).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            com.aurora.music.ui.CastButton(current, title, { exo.pause() })
            IconButton(onClick = onClose) { Icon(Icons.Rounded.ArrowBack, "Fechar", tint = Color.White) }
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if ("/movie/" in url.lowercase() || "/series/" in url.lowercase()) com.aurora.music.ui.MarcarAbertura(exo, chaveAbertura)
        }
        // IPTV não informa o id do filme: aqui valem só as marcações feitas por você
        if (!small && !intro && ("/movie/" in url.lowercase() || "/series/" in url.lowercase())) com.aurora.music.ui.PularTrechos(
            exo, "iptv:${url.hashCode()}", chaveAbertura, "/series/" in url.lowercase(),
            Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 84.dp),
        )
        if (failed) {
            Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Não foi possível reproduzir. Confira a assinatura e a internet.", color = Color.White, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                OChip("Tentar de novo", false) { current = url; attempt++ }
            }
        }
        if (intro) com.aurora.music.ui.VinhetaFilme { intro = false; exo.play() }
    }
}

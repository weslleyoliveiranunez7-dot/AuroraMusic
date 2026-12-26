package com.aurora.music.ui

import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.LinearProgressIndicator
import com.aurora.music.ui.addons.LibraryStore
import com.aurora.music.ui.addons.Progress
import com.aurora.music.ui.cloud.PokiPlayer
import com.aurora.music.ui.cloud.XboxAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.aurora.music.library.Track
import com.aurora.music.smart.SmartPlaylist
import kotlinx.coroutines.launch

// capas maiores na TV, vista de longe
private val POSTER_W get() = if (Tv.active) 144.dp else 112.dp
private val ROW_H get() = if (Tv.active) 216.dp else 168.dp
private val SHAPE = RoundedCornerShape(12.dp)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    tracks: List<Track>,
    recent: List<Track>,
    onPlay: (List<Track>, Int) -> Unit,
    onNotifications: () -> Unit,
    smart: List<SmartPlaylist> = emptyList(),
    onOpenSmart: (SmartPlaylist) -> Unit = {},
    topSection: @Composable () -> Unit = {},
    onEpisode: (Progress) -> Unit = {},
    onSearch: () -> Unit = {},
    onMyList: () -> Unit = {},
    onVoice: (String) -> Unit = {},
    onOpenPlayer: () -> Unit = {},
    onMenu: () -> Unit = {},
) {
    var aba by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) } // 0 tudo, 1 música, 2 jogos, 3 desejos, 4 meu panda
    var esportes by remember { mutableStateOf(false) }
    if (esportes) EsportesMultiview { esportes = false }
    val largo = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }
    // "Em alta" mistura o que foi ouvido há pouco com o resto da biblioteca.
    val base = remember(tracks, recent) { (recent.take(4) + tracks.shuffled()).distinctBy { it.id }.take(12) }
    val featured = base.filter { Avaliacao.nota(it) != -1 }
    val added = remember(tracks) { tracks.sortedByDescending { it.addedAt }.take(20) }
    val genres = remember(tracks) {
        tracks.groupBy { it.genre?.split('/', ';', ',')?.first()?.trim().orEmpty() }
            .filter { (g, l) -> g.isNotEmpty() && !g.startsWith("(") && g.toIntOrNull() == null && l.size >= 3 }
            .entries.sortedByDescending { it.value.size }.take(3)
            .map { it.key to it.value.shuffled().take(20) }
    }

    val contexto = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(com.aurora.music.ui.addons.Profiles.current) { Desejos.carregar(contexto); Avaliacao.carregar(contexto) }
    JanelaDetalhes(tracks, onPlay)
    val ultima = recent.firstOrNull()
    val porque = remember(tracks, ultima?.id) {
        if (ultima == null) emptyList() else tracks.filter {
            it.id != ultima.id && (it.artist == ultima.artist || (ultima.genre != null && it.genre == ultima.genre))
        }.sortedByDescending { it.artist == ultima.artist }.take(20)
    }

    val prefs = remember { contexto.getSharedPreferences("inicio", 0) }
    var ordem by remember {
        val salva = prefs.getString("ordem2", null)?.split("|").orEmpty().filter { it in FILEIRAS }
        mutableStateOf(salva + FILEIRAS.filter { it !in salva })
    }
    var organizar by remember { mutableStateOf(false) }

    val rolagem = androidx.compose.foundation.lazy.rememberLazyListState()
    val presa by remember { derivedStateOf { rolagem.firstVisibleItemIndex >= 1 } }
    LazyColumn(Modifier.fillMaxSize().background(Color.Black).elastico(), state = rolagem, contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Box {
                if (featured.isNotEmpty()) Billboard(featured, onPlay, onMyList) else Spacer(Modifier.height(96.dp))
                Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .85f), Color.Transparent)))) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                val som = remember { com.aurora.music.playback.PlaybackController.instance?.state }?.collectAsState()?.value
                var carinho by remember { mutableStateOf(false) }
                LaunchedEffect(carinho) { if (carinho) { kotlinx.coroutines.delay(1_500); carinho = false } }
                Mascote(
                    if (carinho) Humor.AMOR else if (som?.isPlaying == true) Humor.DANCANDO else Humor.PARADO,
                    38.dp, Modifier.padding(start = 16.dp).clickable { carinho = true },
                )
                Text(remember { saudacao() }, color = Color.White, fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 6.dp))
                VoiceButton(onVoice)
                IconButton(onClick = onSearch, modifier = Modifier.tvFocus()) { Icon(Icons.Rounded.Search, "Buscar em tudo", tint = Color.White) }
                IconButton(onClick = onNotifications, modifier = Modifier.tvFocus().padding(end = 6.dp)) { Icon(Icons.Rounded.Notifications, "Notificações", tint = Color.White) }
                IconButton(onClick = onMenu, modifier = Modifier.tvFocus().padding(end = 6.dp)) { Icon(Icons.Rounded.Menu, "Menu", tint = Color.White) }
            }
                }
            }
        }
        stickyHeader {
            LazyRow(Modifier.fillMaxWidth().background(if (presa) Color.Black.copy(alpha = .94f) else Color.Transparent).then(if (presa) Modifier.statusBarsPadding() else Modifier),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(0 to "Tudo", 5 to "Filmes", 1 to "Música", 2 to "Jogos", 4 to "Meu Panda")) { (n, nome) -> Capsula(nome, aba == n) { aba = n } }
                item { Capsula("⚽ Esportes", false) { esportes = true } }
                item { Capsula("🎲 Surpreenda-me", false) {
                    val sorteio = tracks.filter { Avaliacao.nota(it) != -1 }.shuffled()
                    if (sorteio.isNotEmpty()) onPlay(sorteio, 0)
                } }
            }
        }
        if (aba == 0 || aba == 5) item { InicioCinema() }
        if (aba <= 1) item { AcessoRapido((recent + tracks.sortedByDescending { Avaliacao.nota(it) }).distinctBy { it.id }.take(27), largo, onPlay) }
        if (aba <= 1) item {
            if (largo) Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                PlayerCartao(tracks, recent, onPlay, onOpenPlayer, Modifier.weight(1.6f).peso())
                ClimaRelogio(Modifier.weight(1f))
            } else Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ClimaRelogio(Modifier.fillMaxWidth())
                PlayerCartao(tracks, recent, onPlay, onOpenPlayer, Modifier.fillMaxWidth().peso())
            }
        }
        val curtidas = tracks.filter { Avaliacao.nota(it) > 0 }.sortedByDescending { Avaliacao.nota(it) }
        if (aba == 4) item { ContinueRow(recent, onPlay, onEpisode) }
        if ((aba <= 1 || aba == 4) && curtidas.isNotEmpty()) item { Shelf("Que você curtiu", curtidas, onPlay = onPlay) }
        if (aba == 4) item { MeuPanda(onEpisode) }
        ordem.forEach { fileira -> when (fileira) {
            "Continuar" -> if (aba == 0) item { ContinueRow(recent, onPlay, onEpisode) }
            "Top" -> if (aba <= 1 && featured.size >= 5) item { TopTen(featured.take(10), onPlay) }
            "Porque você ouviu" -> if (aba <= 1 && ultima != null && porque.isNotEmpty()) item { Shelf("Porque você ouviu ${ultima.title}", porque, onPlay = onPlay) }
            "Rádio do artista" -> if (aba <= 1 && ultima?.artist != null) item {
                val radio = tracks.filter { it.artist == ultima.artist }
                Box(Modifier.padding(16.dp, 16.dp, 16.dp, 0.dp).fillMaxWidth().tvFocus(10).clip(RoundedCornerShape(10.dp)).background(Color(0xFF181818))
                    .clickable { onPlay(radio.shuffled(), 0) }.padding(20.dp)) {
                    Text("📻  Rádio de ${ultima.artist}", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
            "Jogos" -> if (aba == 2) {
                if (com.aurora.music.ui.cloud.XboxAccount.connected) item { com.aurora.music.ui.cloud.GamesShelf() }
            }
            "Músicas" -> if (aba <= 1) {
        if (aba == 0) item { InicioTudo(recent, tracks, onPlay) }
        item { topSection() }
        item { Sugestoes(ultima, onPlay) }
        if (added.isNotEmpty()) item { Shelf("Adicionadas há pouco", added, com.aurora.music.R.drawable.selo_novo, onPlay) }
        if (smart.isNotEmpty()) item {
            Title("Feitas para você")
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(smart, key = { it.id }) { p ->
                    Box(Modifier.size(200.dp, 112.dp).tvFocus(8).clip(SHAPE).clickable { onOpenSmart(p) }) {
                        Cropped(p.tracks.firstOrNull(), 200.dp, 112.dp)
                        // leque com as próximas capas da lista
                        p.tracks.drop(1).take(3).forEachIndexed { n, f ->
                            Box(Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 30.dp)
                                .graphicsLayer { rotationZ = (n - 1) * 16f; translationX = (n - 1) * 36f; translationY = kotlin.math.abs(n - 1) * 12f }
                                .clip(RoundedCornerShape(6.dp)).border(1.dp, Color.White, RoundedCornerShape(6.dp))) { Cropped(f, 40.dp, 56.dp) }
                        }
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .9f)))))
                        Text(p.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2,
                            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp))
                    }
                }
            }
        }
        items(genres, key = { it.first }) { (name, list) -> Shelf(name, list, onPlay = onPlay) }
            }
            else -> {}
        } }
        item {
            androidx.compose.material3.TextButton(onClick = { organizar = true }, modifier = Modifier.padding(16.dp).tvFocus()) { Text("Organizar o início", color = Color.White) }
            if (organizar) Organizar(ordem, { organizar = false }) {
                ordem = it
                prefs.edit().putString("ordem2", it.joinToString("|")).apply()
            }
        }
        item { MascoteAviso(Humor.DORMINDO, "Você chegou ao fim.", Modifier.padding(top = 16.dp)) }
    }
}

/** Destaque grande no topo, como nos apps de filmes: capa inteira, degradê e botões. */
@Composable
private fun Billboard(list: List<Track>, onPlay: (List<Track>, Int) -> Unit, onMyList: () -> Unit) {
    var index by remember { mutableIntStateOf(0) }
    var focused by remember { mutableStateOf(false) }
    // troca sozinho, mas para enquanto o controle está nos botões
    val tempo = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(list, focused, index) {
        if (focused || com.aurora.music.Leve.on) tempo.snapTo(1f) else {
            tempo.snapTo(0f)
            tempo.animateTo(1f, androidx.compose.animation.core.tween(8_000, easing = androidx.compose.animation.core.LinearEasing))
            index++
        }
    }
    val i = index.mod(list.size)
    val deitado = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }
    val margem = if (deitado) Modifier else Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 64.dp)
    BoxWithConstraints(margem.fillMaxWidth()) {
        val width = maxWidth
        val screen = androidx.compose.ui.platform.LocalConfiguration.current
        // deitado (celular ou TV): o destaque ocupa a maior parte da altura, sem passar dela
        val height = if (screen.screenWidthDp > screen.screenHeightDp) (screen.screenHeightDp * 0.78f).dp
            else minOf(width * 1.25f, 520.dp)
        val canto = RoundedCornerShape(if (deitado) 0.dp else 16.dp)
        var arrasto by remember { mutableFloatStateOf(0f) }
        Box(Modifier.size(width, height).pointerInput(list) {
            detectHorizontalDragGestures(
                onDragStart = { arrasto = 0f },
                onDragEnd = { if (arrasto < -80f) index++ else if (arrasto > 80f) index-- },
            ) { _, d -> arrasto += d }
        }.clip(canto).border(1.dp, Color.White.copy(alpha = if (deitado) 0f else .25f), canto)) {
            androidx.compose.animation.Crossfade(list[i], animationSpec = androidx.compose.animation.core.tween(900), label = "destaque") {
                val zoom = remember { androidx.compose.animation.core.Animatable(1f) }
                LaunchedEffect(Unit) { if (!Movimento.parado) zoom.animateTo(1.12f, androidx.compose.animation.core.tween(9_000, easing = androidx.compose.animation.core.LinearEasing)) }
                Box(Modifier.graphicsLayer { scaleX = zoom.value; scaleY = zoom.value }) { Cropped(it, width, height) }
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 0.75f to Color.Black.copy(alpha = .75f), 1f to Color.Black)))
            if (deitado) Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black, 0.65f to Color.Transparent)))
            Column(
                Modifier.align(if (deitado) Alignment.BottomStart else Alignment.BottomCenter).fillMaxWidth(if (deitado) .5f else 1f).padding(24.dp),
                horizontalAlignment = if (deitado) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                val t = list[i]
                Text(t.title, color = Color.White, fontSize = if (deitado) 44.sp else 34.sp, lineHeight = if (deitado) 48.sp else 38.sp, fontWeight = FontWeight.Black,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = if (deitado) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.Center)
                if (i < 10 && list.size >= 5) Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("TOP\n10", color = Color.White, fontSize = 9.sp, lineHeight = 9.sp, fontWeight = FontWeight.Black,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.background(Color(0xFFE50914), RoundedCornerShape(3.dp)).padding(horizontal = 4.dp, vertical = 3.dp))
                    Text("Nº ${i + 1} para você hoje", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
                }
                Text(t.artist.orEmpty(), color = Color(0xFFD2D2D2), fontSize = 13.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                t.genre?.split('/', ';', ',')?.map { it.trim() }?.filter { it.isNotEmpty() && !it.startsWith("(") && it.toIntOrNull() == null }?.take(3)?.takeIf { it.isNotEmpty() }?.let {
                    Text(it.joinToString("  •  "), color = Color.White, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                }
                Row(
                    Modifier.padding(top = 14.dp).onFocusChanged { focused = it.hasFocus },
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HeroButton("▶  Tocar", Color.White, Color.Black) { onPlay(list, i) }
                    HeroButton("＋  Minha lista", Color.Transparent, Color.White, onMyList)
                    HeroButton("ⓘ", Color.Transparent, Color.White) { Detalhes.faixa = t }
                }
                // barrinhas: a atual enche até a próxima troca
                val total = minOf(list.size, 6)
                Row(Modifier.padding(top = 14.dp).width((total * 28).dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(total) { n ->
                        Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .3f))) {
                            if (n == i % total) Box(Modifier.fillMaxSize().graphicsLayer {
                                scaleX = tempo.value
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, .5f)
                            }.background(Color(0xFFE50914)))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroButton(label: String, back: Color, front: Color, onClick: () -> Unit) {
    val toque = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val forma = RoundedCornerShape(4.dp)
    Box(
        Modifier.aperto(toque).tvFocus().clip(forma)
            .background(if (back == Color.Transparent) Color(0xB36D6D6E) else back)
            .clickable(interactionSource = toque, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(label, color = front, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

/** Fileira com números grandes atrás das capas. */
@Composable
private fun TopTen(list: List<Track>, onPlay: (List<Track>, Int) -> Unit) {
    Title("Top ${list.size} para você")
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        itemsIndexed(list) { i, t ->
            Row(verticalAlignment = Alignment.Bottom) {
                NumeroTop(i + 1)
                Poster(t, com.aurora.music.R.drawable.selo_alta) { onPlay(list, i) }
            }
        }
    }
}

/** Capa que cresce quando o controle da TV passa por ela. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Poster(t: Track, selo: Int = 0, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val zoom by androidx.compose.animation.core.animateFloatAsState(if (focused) 1.14f else 1f,
        androidx.compose.animation.core.spring(dampingRatio = .65f, stiffness = 380f), label = "zoom")
    var previa by remember { mutableStateOf(false) }
    LaunchedEffect(focused) {
        previa = false
        if (focused) { kotlinx.coroutines.delay(2_000); previa = true }
    }
    if (previa) Previa(t) { previa = false }
    val toque = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(
        Modifier.aperto(toque).graphicsLayer { scaleX = zoom; scaleY = zoom }.size(POSTER_W, ROW_H).clip(SHAPE)
            .then(if (focused) Modifier.border(3.dp, Color.White, SHAPE) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .combinedClickable(interactionSource = toque, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick, onLongClick = { Detalhes.faixa = t }),
    ) {
        Cropped(t, POSTER_W, ROW_H)
        if (selo != 0) Selo(selo, if (selo == com.aurora.music.R.drawable.selo_alta) "Em alta" else "Novidade", Modifier.padding(start = 6.dp))
        if (Desejos.tem(t.title, t.artist, t.album)) Selo(com.aurora.music.R.drawable.selo_desejo, "Está na sua lista de desejos", Modifier.align(Alignment.TopEnd).padding(end = 6.dp))
        val nova = remember(t.id) { System.currentTimeMillis() / 1000 - (if (t.addedAt > 100_000_000_000L) t.addedAt / 1000 else t.addedAt) < 14 * 86_400 }
        if (nova && selo == 0) Text("Nova", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomCenter).background(Color(0xFFE50914), RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).padding(horizontal = 12.dp, vertical = 2.dp))
        if (previa) Text("♪ prévia", color = Color.White, fontSize = 11.sp, modifier = Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = .7f)).padding(6.dp))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black)))
        Text(t.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.BottomStart).padding(start = 8.dp, end = 8.dp, bottom = 20.dp))
    }
}

@Composable
private fun Shelf(title: String, list: List<Track>, selo: Int = 0, onPlay: (List<Track>, Int) -> Unit) {
    Title(title)
    val estado = androidx.compose.foundation.lazy.rememberLazyListState()
    LazyRow(state = estado, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(list) { i, t -> Box(Modifier.profundidade(estado, i)) { Poster(t, selo) { onPlay(list, i) } } }
    }
}

/** Capa quadrada recortada para preencher um retângulo. */
@Composable
internal fun Cropped(track: Track?, width: Dp, height: Dp) {
    Box(Modifier.size(width, height).clipToBounds(), contentAlignment = Alignment.Center) {
        val side = max(width, height)
        Box(Modifier.requiredSize(side)) { TrackArtwork(track, side, 0.dp) }
    }
}

@Composable
private fun Title(text: String) = TituloFileira(text)

/** Músicas, episódios e jogos recentes, intercalados numa fileira só. */
@Composable
private fun ContinueRow(recent: List<Track>, onPlay: (List<Track>, Int) -> Unit, onEpisode: (Progress) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    remember { LibraryStore.init(context) }
    RecentGames.init(context)
    var poki by remember { mutableStateOf<String?>(null) }
    val videos = LibraryStore.watching.take(6)
    val games = RecentGames.list.filter { !it.poki }.take(4)
    val music = recent.take(8)
    val all: List<Any> = (0 until 8).flatMap { listOfNotNull<Any>(music.getOrNull(it), videos.getOrNull(it), games.getOrNull(it)) }
    if (all.isNotEmpty()) {
        Title("Continuar")
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(all) { _, item ->
                Column(Modifier.width(POSTER_W).clip(SHAPE).background(Color(0xFF1C1820)).animateContentSize()) {
                Box(
                    Modifier.size(POSTER_W, ROW_H).background(Color(0xFF222222))
                        .then(if (item !is Track) Modifier.esqueleto() else Modifier).tvFocus(8).clickable {
                        when (item) {
                            is Track -> onPlay(music, music.indexOf(item))
                            is Progress -> onEpisode(item)
                            is PlayedGame -> {
                                if (item.poki) poki = item.url else XboxAccount.launchId = item.url
                                RecentGames.add(context, item)
                            }
                        }
                    },
                ) {
                    val image = (item as? Progress)?.meta?.poster ?: (item as? PlayedGame)?.image.orEmpty()
                    if (item is Track) Cropped(item, POSTER_W, ROW_H) else {
                        val bmp by produceState<ImageBitmap?>(null, image) {
                            value = if (image.startsWith("http")) withContext(Dispatchers.IO) { ImageCache.load(image, 336)?.asImageBitmap() } else null
                        }
                        bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                            ?: Text(if (item is PlayedGame) "🎮" else "🎬", fontSize = 40.sp, modifier = Modifier.align(Alignment.Center))
                    }
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black)))
                    val (kind, name) = when (item) {
                        is Track -> "Música" to item.title
                        is Progress -> "Vídeo" to item.title
                        else -> "Jogo" to (item as PlayedGame).name
                    }
                    Box(Modifier.align(Alignment.Center).size(48.dp).background(Color.Black.copy(alpha = .45f), RoundedCornerShape(50))
                        .border(2.dp, Color.White, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Column(Modifier.align(Alignment.BottomStart).padding(8.dp)) {
                        Text(kind, color = Color.LightGray, fontSize = 10.sp)
                        Text(name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (item is Progress && item.dur > 0) LinearProgressIndicator(progress = { item.pos.toFloat() / item.dur }, color = Color(0xFFE50914), trackColor = Color.White.copy(alpha = .25f), modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(3.dp))
                    }
                }
                    var info by remember { mutableStateOf(false) }
                    val nome = when (item) { is Track -> item.title; is Progress -> item.title; else -> (item as PlayedGame).name }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        androidx.compose.material3.TextButton(onClick = { info = !info }, modifier = Modifier.tvFocus()) { Text("ⓘ", color = Color.White, fontSize = 18.sp) }
                        if (item is Track) androidx.compose.material3.TextButton(onClick = { com.aurora.music.playback.PlaybackController.instance?.addToQueue(item) },
                            modifier = Modifier.tvFocus()) { Text("+ fila", color = Color.White, fontSize = 12.sp) }
                    }
                    // o cartão cresce e mostra os detalhes, sem abrir outra tela
                    if (info) Text(if (item is Track) listOfNotNull(item.title, item.artist, item.album, item.genre).joinToString("\n") else nome + "\n" + (if (item is Progress) "Vídeo" else "Jogo"),
                        color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
                }
            }
        }
    }
    poki?.let { PokiPlayer(it, false) { poki = null } }
}

private val FILEIRAS = listOf("Continuar", "Músicas", "Top", "Porque você ouviu", "Rádio do artista", "Jogos")

/** Uma frase do panda para cada hora do dia; sorteia outra cada vez que o início abre. */
private fun saudacao() = saudacaoSazonal() ?: when (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) {
    in 0..4 -> listOf("Madrugar hoje?", "Panda sem sono?", "Só mais uma música?", "Coruja ou panda?")
    in 5..10 -> listOf("Café da manhã com o panda", "Bom dia! Bora de música?", "Acordou animado?", "O panda já passou o café")
    in 11..13 -> listOf("Almoço com trilha sonora", "Pausa pro lanche?", "Fome de quê hoje?")
    in 14..17 -> listOf("Boa tarde! Um joguinho?", "Tarde de preguiça?", "Hora do intervalo")
    in 18..21 -> listOf("Boa noite! Bora assistir?", "Sessão noturna?", "Pipoca pronta?", "Assistir na noturna?")
    else -> listOf("Cineminha da noite?", "Última partida?", "Noite de maratona?")
}.random()

@Composable
private fun Organizar(ordem: List<String>, onFechar: () -> Unit, onMudar: (List<String>) -> Unit) {
    fun mover(de: Int, para: Int) = onMudar(ordem.toMutableList().apply { add(para, removeAt(de)) })
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onFechar,
        title = { com.aurora.music.ui.Escurecer(); Text("Organizar o início") },
        text = {
            Column {
                ordem.forEachIndexed { i, nome ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(nome, Modifier.weight(1f))
                        androidx.compose.material3.TextButton(enabled = i > 0, onClick = { mover(i, i - 1) }, modifier = Modifier.tvFocus()) { Text("↑") }
                        androidx.compose.material3.TextButton(enabled = i < ordem.lastIndex, onClick = { mover(i, i + 1) }, modifier = Modifier.tvFocus()) { Text("↓") }
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onFechar) { Text("Pronto") } },
    )
}

/** Online e aparelho separados, para a pasta local não dominar o início. */
@Composable
private fun InicioTudo(recent: List<Track>, tracks: List<Track>, onPlay: (List<Track>, Int) -> Unit) {
    val entradas by com.aurora.music.online.OnlineStore.entries.collectAsState()
    val online = remember(entradas) {
        entradas.values.filter { it.at > 0 }.sortedByDescending { it.at }.take(15)
            .map { com.aurora.music.online.OnlineStore.toTrack(it.t) }
    }
    val local = remember(recent, tracks) { (recent.filter { it.id >= 0 } + tracks).distinctBy { it.id }.take(15) }
    Column {
        if (online.isNotEmpty()) Shelf("Últimas ouvidas online", online, onPlay = onPlay)
        if (local.isNotEmpty()) Shelf("No aparelho (SnapTube e locais)", local, onPlay = onPlay)
    }
}

/** Músicas parecidas com a última ouvida, buscadas online. */
@Composable
private fun Sugestoes(ultima: Track?, onPlay: (List<Track>, Int) -> Unit) {
    var lista by remember { mutableStateOf<List<Track>>(emptyList()) }
    val base = ultima?.let { it.artist ?: it.title }
    LaunchedEffect(base) {
        if (base == null) return@LaunchedEffect
        lista = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val achadas = runCatching { com.aurora.music.online.YouTube.search(base) }.getOrNull().orEmpty()
                .filter { !it.title.equals(ultima.title, ignoreCase = true) }.take(12)
            com.aurora.music.online.OnlineStore.register(achadas)
            achadas.forEach { com.aurora.music.online.OnlineStore.ensureThumb(it.id, false) }
            achadas.map { com.aurora.music.online.OnlineStore.toTrack(it) }
        }
    }
    if (lista.isNotEmpty()) Shelf("Sugestões para você", lista, onPlay = onPlay)
}

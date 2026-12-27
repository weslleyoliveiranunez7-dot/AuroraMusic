package com.aurora.music.ui

import androidx.compose.foundation.horizontalScroll
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.ui.graphics.Brush
import com.aurora.music.ui.videos.VideosScreen
import com.aurora.music.ui.iptv.IptvPlayer
import com.aurora.music.ui.iptv.IptvScreen
import com.aurora.music.ui.cloud.CloudGamesScreen
import com.aurora.music.ui.cloud.CloudPlayer
import com.aurora.music.ui.radio.RadioScreen
import com.aurora.music.ui.addons.AddonsScreen
import com.aurora.music.ui.addons.AddonPlayer
import com.aurora.music.ui.addons.Playing
import com.aurora.music.ui.online.OChip
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.ambient.AmbientSettings
import com.aurora.music.data.MusicRepository
import com.aurora.music.library.LibraryState
import com.aurora.music.library.Track
import com.aurora.music.online.OnlineSearch
import com.aurora.music.online.OnlineSettings
import com.aurora.music.online.OnlineStore
import com.aurora.music.online.VideoHost
import com.aurora.music.ui.online.OnlineScreen
import com.aurora.music.playback.PlaybackUiState
import com.aurora.music.playback.SleepTimer
import com.aurora.music.smart.Play
import com.aurora.music.smart.SmartPlaylists
import com.aurora.music.ui.ambient.AmbientScreen
import com.aurora.music.ui.ambient.AmbientSettingsDialog
import com.aurora.music.ui.theme.Sp
import androidx.compose.material.icons.rounded.Notifications
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class NavTab(val label: String, val icon: ImageVector)

// Menu principal. As telas internas: 0 Início, 1 Buscar, 2 Biblioteca, 3 Online, 4 YouTube, 5 Filmes, 6 Jogos.
private val tabs = listOf(
    NavTab("Início", Icons.Rounded.Home),
    NavTab("Vídeos", Icons.Rounded.VideoLibrary),
    NavTab("Games", Icons.Rounded.SportsEsports),
    NavTab("Música", Icons.Rounded.LibraryMusic),
    NavTab("Notificações", Icons.Rounded.Notifications),
)

private fun groupOf(tab: Int) = when (tab) { 0 -> 0; 4, 5 -> 1; 6 -> 2; 7 -> 4; else -> 3 }

@Composable
fun AuroraApp(
    state: PlaybackUiState,
    lib: LibraryState,
    repository: MusicRepository,
    positionProvider: () -> Long,
    onPickFolder: () -> Unit,
    onRescan: () -> Unit,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    ambientFlat: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tracks = lib.tracks

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var carro by rememberSaveable { mutableStateOf(false) }
    var chip by rememberSaveable { mutableIntStateOf(0) }
    var openPlaylistId by rememberSaveable { mutableStateOf<Long?>(null) }
    var openSmartId by rememberSaveable { mutableStateOf<String?>(null) }
    var showTop by rememberSaveable { mutableStateOf(false) }
    var showPostId by rememberSaveable { mutableStateOf<Long?>(null) }
    var dialog by remember { mutableStateOf<AppDialog?>(null) }
    var showNow by rememberSaveable { mutableStateOf(false) }
    var showEq by rememberSaveable { mutableStateOf(false) }
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showAmbientSettings by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var cloudOpen by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val appCtx = androidx.compose.ui.platform.LocalContext.current
    remember { com.aurora.music.ui.cloud.XboxAccount.init(appCtx) }
    var lastVideo by rememberSaveable { mutableIntStateOf(4) }
    LaunchedEffect(com.aurora.music.ui.addons.Seguinte.abrir) { if (com.aurora.music.ui.addons.Seguinte.abrir != null) tab = 5 }
    var lastMusic by rememberSaveable { mutableIntStateOf(2) }
    if (tab == 4 || tab == 5) lastVideo = tab
    if (tab in 1..3) lastMusic = tab
    fun openGroup(g: Int) {
        tab = when (g) { 1 -> lastVideo; 2 -> 6; 3 -> lastMusic; 4 -> 7; else -> 0 }
        openPlaylistId = null; openSmartId = null; showTop = false
    }
    var showIptv by rememberSaveable { mutableStateOf(false) }
    var finder by remember { mutableIntStateOf(0) }
    val askNotify = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) { if (android.os.Build.VERSION.SDK_INT >= 33) askNotify.launch("android.permission.POST_NOTIFICATIONS") }
    var together by remember { mutableStateOf(false) }
    var retro by remember { mutableStateOf(false) }
    var channel24 by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    var party by remember { mutableStateOf(false) }
    var disputa by remember { mutableStateOf(false) }
    var radioOpen by remember { mutableStateOf(false) }
    var iptvTitle by rememberSaveable { mutableStateOf("") }
    var iptvUrl by rememberSaveable { mutableStateOf<String?>(null) }

    // Tela de descanso: liga ao deitar o celular tocando; "sair" vale até pegar o celular de novo.
    val ambientEnabled = AmbientSettings.enabled
    var ambientOn by remember { mutableStateOf(false) }
    var ambientDismissed by remember { mutableStateOf(false) }
    var ambientPreview by remember { mutableStateOf(false) }
    LaunchedEffect(ambientFlat, ambientEnabled, state.isPlaying) {
        if (!ambientFlat || !ambientEnabled) {
            ambientOn = false
            ambientDismissed = false
        } else if (state.isPlaying && !ambientDismissed) {
            ambientOn = true
        }
    }

    val favoriteIds by repository.favoriteIds.collectAsState(initial = emptyList())
    val historyIds by repository.historyIds.collectAsState(initial = emptyList())
    val plays by repository.plays.collectAsState(initial = emptyList())
    val playlists by repository.playlists.collectAsState(initial = emptyList())
    val entries by repository.playlistEntries.collectAsState(initial = emptyList())

    val onlineEntries by OnlineStore.entries.collectAsState()
    val onlineSearch = remember { OnlineSearch(context, scope) }
    // Músicas online conhecidas entram no mesmo mapa: favoritos, histórico e playlists funcionam com elas.
    val trackById = remember(tracks, onlineEntries) {
        tracks.associateBy { it.id } + onlineEntries.values.associate { it.t.trackId to OnlineStore.toTrack(it.t) }
    }
    val favoriteSet = remember(favoriteIds) { favoriteIds.toSet() }
    val currentTrack = remember(state.mediaId, trackById) { state.mediaId?.toLongOrNull()?.let { trackById[it] } }
    val recent = remember(historyIds, trackById) { historyIds.distinct().mapNotNull { trackById[it] }.take(15) }
    val artists = remember(tracks) {
        tracks.mapNotNull { it.artist }.groupingBy { it }.eachCount().entries
            .sortedByDescending { it.value }.take(30).map { it.key }
    }
    val results = remember(query, tracks) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList() else tracks.filter { com.aurora.music.library.combina(it.searchKey, q) }
    }
    val playList = remember(plays) { plays.map { Play(it.trackId, it.playedAt) } }
    val smart = remember(tracks, trackById, favoriteSet, playList) {
        SmartPlaylists.build(tracks, trackById, favoriteSet, playList, System.currentTimeMillis())
    }
    val top = rememberTop50(playList, trackById)
    val openSmart = smart.firstOrNull { it.id == openSmartId }
    val chipTracks = remember(chip, openPlaylistId, openSmart, tracks, favoriteIds, historyIds, entries) {
        when {
            openSmart != null -> openSmart.tracks
            openPlaylistId != null -> entries.filter { it.playlistId == openPlaylistId }
                .sortedBy { it.orderIndex }.mapNotNull { trackById[it.trackId] }
            chip == 1 -> favoriteIds.mapNotNull { trackById[it] }
            chip == 3 -> historyIds.distinct().mapNotNull { trackById[it] }
            else -> tracks
        }
    }
    val playlistCounts = remember(entries, trackById) {
        entries.filter { trackById.containsKey(it.trackId) }.groupingBy { it.playlistId }.eachCount()
    }
    val openPlaylist = playlists.firstOrNull { it.id == openPlaylistId }

    // Temporizador de sono (minutos restantes)
    val sleepEndsAt by SleepTimer.endsAt.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(sleepEndsAt) {
        while (sleepEndsAt != null) {
            now = System.currentTimeMillis()
            delay(15_000)
        }
    }
    val sleepMinutes = sleepEndsAt?.let { ((it - now + 59_999) / 60_000).coerceAtLeast(1) }

    fun openRadio() {
        if (state.isPlaying) onToggle()
        VideoHost.player?.pause()
        radioOpen = true
    }
    // Rádio 24h: favoritas primeiro na mistura, o resto embaralhado, repetindo a fila
    fun myRadio() {
        val liked = favoriteIds.mapNotNull { trackById[it] }.shuffled()
        val others = tracks.filter { it.id !in favoriteSet }.shuffled()
        val queue = (0 until maxOf(liked.size, others.size)).flatMap { listOfNotNull(liked.getOrNull(it), others.getOrNull(it)) }
        if (queue.isEmpty()) { Toast.makeText(context, "Curta ou adicione músicas primeiro", Toast.LENGTH_SHORT).show(); return }
        onPlayQueue(queue, 0)
        if (state.repeat != androidx.media3.common.Player.REPEAT_MODE_ALL) {
            onRepeat()
            if (state.repeat == androidx.media3.common.Player.REPEAT_MODE_ONE) onRepeat()
        }
    }
    fun voice(said: String) {
        val text = said.lowercase().removePrefix("panda").trim(' ', ',')
        val name = text.replace(Regex("^(coloca(r)?|colocar|toca(r)?|abre|abrir|liga(r)?|põe) (a |o |na |no )?"), "")
        when {
            "rádio" in name && ("minha" in name || "24" in name) -> myRadio()
            "rádio" in name -> openRadio()
            "meu canal" in name || "24 horas" in name -> channel24 = true
            else -> scope.launch {
                com.aurora.music.iptv.IptvStore.init(context)
                val live = if (!com.aurora.music.iptv.IptvStore.profile.ready) emptyList()
                    else runCatching { com.aurora.music.iptv.IptvStore.load(com.aurora.music.iptv.Kind.LIVE) }.getOrDefault(emptyList())
                val number = name.removePrefix("canal ").toIntOrNull()
                val tv = if (number != null) live.getOrNull(number - 1) else live.firstOrNull { it.name.contains(name.removePrefix("canal "), true) }
                val song = tracks.firstOrNull { com.aurora.music.library.combina(it.searchKey, name.removePrefix("música ")) }
                val url = tv?.url
                if (tv != null && url != null) { VideoHost.player?.pause(); iptvTitle = tv.name; iptvUrl = url }
                else if (song != null) onPlayQueue(listOf(song), 0)
                else Toast.makeText(context, "Não achei: $said", Toast.LENGTH_LONG).show()
            }
        }
    }
    JanelaImportar(repository)
    com.aurora.music.ui.dj.JanelaDj(tracks)
    BackHandler(enabled = !showNow && (tab != 0 || openPlaylistId != null || openSmartId != null)) {
        if (openPlaylistId != null) openPlaylistId = null
        else if (openSmartId != null) openSmartId = null
        else tab = 0
    }

    fun toggleFavorite(track: Track) {
        scope.launch { repository.toggleFavorite(track.id, track.id in favoriteSet) }
    }

    fun moreFor(track: Track) {
        val pid = openPlaylistId
        dialog = if (tab == 2 && pid != null) AppDialog.RemoveFromPlaylist(pid, track) else AppDialog.TrackActions(track)
    }

    val accent = currentTrack?.let { CoverLoader.get(it.id)?.accent } ?: CoverLoader.DEFAULT_ACCENT

    // Clipe na tela de descanso: liga o modo vídeo enquanto ela estiver aberta e volta ao normal depois.
    val ambientShowing = (ambientOn || ambientPreview) && currentTrack != null
    val isOnlineTrack = currentTrack?.uri?.scheme == "aurora"
    var autoVideo by remember { mutableStateOf(false) }
    LaunchedEffect(ambientShowing, AmbientSettings.clip, isOnlineTrack) {
        val want = ambientShowing && AmbientSettings.clip && isOnlineTrack
        VideoHost.ambientActive = want
        if (want && !OnlineSettings.videoMode) {
            OnlineSettings.setVideoMode(true)
            autoVideo = true
        }
        if (!want && autoVideo) {
            OnlineSettings.setVideoMode(false)
            autoVideo = false
        }
    }

    remember { Tv.init(context) }
    LaunchedEffect(Tv.active) { Tv.applyOrientation(context) }
    val isTv = Tv.active

    Box(Modifier.fillMaxSize().background(Sp.Bg)) {
        run {
            Row(Modifier.fillMaxSize()) {
            if (isTv) TvRail(tabs.map { it.label to it.icon } + ("Mais" to Icons.Rounded.MoreHoriz), groupOf(tab)) { if (it == tabs.size) menu = true else openGroup(it) }
            Column(Modifier.weight(1f).fillMaxSize()) {
                val group = groupOf(tab)
                val subBar = !showTop && (group == 1 || group == 3)
                if (subBar) Row(
                    Modifier.fillMaxWidth().statusBarsPadding().horizontalScroll(rememberScrollState()).padding(16.dp, 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (group == 1) {
                        OChip("YouTube", tab == 4) { tab = 4 }
                        OChip("Filmes e TV", tab == 5) { tab = 5 }
                    } else {
                        OChip("Biblioteca", tab == 2) { chip = 0; openPlaylistId = null; openSmartId = null; tab = 2 }
                        OChip("Buscar", tab == 1) { tab = 1 }
                        OChip("Online", tab == 3) { tab = 3 }
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth().then(if (subBar) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier).entrada(tab)) {
                    if (showTop) Top50Screen(
                        top = top,
                        currentMediaId = state.mediaId,
                        onClose = { showTop = false },
                        onPlay = onPlayQueue,
                        onOpenPost = { showPostId = it },
                    ) else when (tab) {
                        0 -> HomeScreen(
                            tracks = tracks,
                            recent = recent,
                            onPlay = onPlayQueue,
                            onNotifications = { tab = 7 },
                            smart = smart,
                            onOpenSmart = { chip = 4; openPlaylistId = null; openSmartId = it.id; tab = 2 },
                            onSearch = { finder = 1 },
                            onMyList = { finder = 2 },
                            onVoice = { voice(it) },
                            onMenu = { menu = true },
                            onOpenPlayer = { showNow = true },
                            onEpisode = { PendingResume.item = it; showIptv = false; tab = 5 },
                            topSection = { Top50HomeCards(top, onOpenTop = { showTop = true }, onOpenPost = { showPostId = it }) },
                        )
                        1 -> SearchScreen(
                            query = query,
                            onQuery = { query = it },
                            results = results,
                            artists = artists,
                            currentMediaId = state.mediaId,
                            favorites = favoriteSet,
                            onPlay = onPlayQueue,
                            onFavorite = { toggleFavorite(it) },
                            onMore = { moreFor(it) },
                        )
                        2 -> if (tracks.isEmpty() && !com.aurora.music.BuildConfig.TV_BUILD) EmptyLibrary(lib, onPickFolder) else LibraryScreen(
                            chip = chip,
                            onChip = { chip = it; openSmartId = null },
                            tracks = chipTracks,
                            playlists = playlists,
                            counts = playlistCounts,
                            openPlaylist = openPlaylist,
                            onOpenPlaylist = { openPlaylistId = it?.id },
                            currentMediaId = state.mediaId,
                            favorites = favoriteSet,
                            onPlay = onPlayQueue,
                            onFavorite = { toggleFavorite(it) },
                            onMore = { moreFor(it) },
                            onNewPlaylist = { dialog = AppDialog.NewPlaylist() },
                            onDeletePlaylist = { dialog = AppDialog.DeletePlaylist(it.id, it.name) },
                            smart = smart,
                            openSmart = openSmart,
                            onOpenSmart = { openSmartId = it?.id },
                            onSaveSmart = { sp ->
                                scope.launch {
                                    val id = repository.createPlaylist(sp.name)
                                    sp.tracks.forEach { repository.addToPlaylist(id, it.id) }
                                }
                                Toast.makeText(context, "Salva em Playlists: ${sp.name}", Toast.LENGTH_SHORT).show()
                            },
                        )
                        3 -> OnlineScreen(
                            search = onlineSearch,
                            currentMediaId = state.mediaId,
                            onPlay = onPlayQueue,
                        )
                        4 -> VideosScreen(
                            currentMediaId = state.mediaId,
                            onPlay = onPlayQueue,
                            onOpenPlayer = { showNow = true },
                        )
                        5 -> Column(Modifier.fillMaxSize()) {
                            Row(Modifier.statusBarsPadding().padding(16.dp, 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OChip("Streaming", !showIptv) { showIptv = false }
                                OChip("IPTV", showIptv) { showIptv = true }
                            }
                            Box(Modifier.weight(1f).consumeWindowInsets(WindowInsets.statusBars)) {
                                val play = { t: String, u: String -> VideoHost.player?.pause(); iptvTitle = t; iptvUrl = u }
                                if (showIptv) IptvScreen(onPlay = play) else AddonsScreen()
                            }
                        }
                        7 -> NotificacoesScreen { PendingResume.item = com.aurora.music.ui.addons.Progress(it, "", "", 0, 0); showIptv = false; tab = 5 }
                        else -> CloudGamesScreen(onPlay = { cloudOpen = true })
                    }
                    TemaSazonal(Modifier.statusBarsPadding())
                    if (lib.scanning) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(2.dp).align(Alignment.TopCenter),
                            color = Sp.Green,
                            trackColor = Color.Transparent,
                        )
                    }
                }
                OfflineBanner()
                if (state.hasMedia) {
                    MiniPlayer(
                        state = state,
                        track = currentTrack,
                        positionProvider = positionProvider,
                        isFavorite = currentTrack?.let { it.id in favoriteSet } == true,
                        onOpen = { showNow = true },
                        onToggle = onToggle,
                        onFavorite = { currentTrack?.let { toggleFavorite(it) } },
                    )
                }
                if (!isTv) BottomNav(groupOf(tab)) { g -> if (g == groupOf(tab)) tab = 0 else openGroup(g) }
            }
            }
        }

        NowPlayingScreen(
            visible = showNow && state.hasMedia,
            state = state,
            track = currentTrack,
            positionProvider = positionProvider,
            isFavorite = currentTrack?.let { it.id in favoriteSet } == true,
            sleepMinutes = sleepMinutes,
            onClose = { showNow = false },
            onToggle = onToggle,
            onNext = onNext,
            onPrevious = onPrevious,
            onSeek = onSeek,
            onFavorite = { currentTrack?.let { toggleFavorite(it) } },
            onShuffle = onShuffle,
            onRepeat = onRepeat,
            onLyrics = { showLyrics = true },
            onEqualizer = { showEq = true },
            onSleep = { dialog = AppDialog.Sleep },
            onAmbient = { showAmbientSettings = true },
            onAddToPlaylist = { currentTrack?.let { dialog = AppDialog.AddToPlaylist(it) } },
        )

        // Painéis por cima de tudo
        LyricsPanel(
            visible = showLyrics,
            track = currentTrack,
            accent = accent,
            isPlaying = state.isPlaying,
            positionProvider = positionProvider,
            onSeek = onSeek,
            onDismiss = { showLyrics = false },
        )
        EqualizerSheet(visible = showEq, accent = accent, onDismiss = { showEq = false })
        showPostId?.let { id ->
            top.posts.firstOrNull { it.weekKey == id }?.let { post ->
                Top5Show(post, top, onClose = { showPostId = null }, onPlay = onPlayQueue)
            }
        }
        AmbientScreen(
            visible = (ambientOn || ambientPreview) && currentTrack != null,
            track = currentTrack,
            state = state,
            positionProvider = positionProvider,
            onToggle = onToggle,
            onNext = onNext,
            onPrevious = onPrevious,
            onClose = {
                ambientOn = false
                ambientPreview = false
                ambientDismissed = true
            },
        )
        iptvUrl?.let { u -> IptvPlayer(iptvTitle, u) { iptvUrl = null } }
        if (cloudOpen || com.aurora.music.ui.cloud.XboxAccount.launchId != null) CloudPlayer { cloudOpen = false; com.aurora.music.ui.cloud.XboxAccount.launchId = null }
        Playing.request?.let { r -> AddonPlayer(r) { Playing.request = null } }
        AssistirJuntoCamada()
        if (channel24) Canal24 { channel24 = false }
        if (radioOpen) RadioScreen(onClose = { radioOpen = false }, onMinhaRadio = { myRadio() })
        if (party) FestaScreen(tracks) { party = false }
    }

    UpdatePrompt()
    if (menu) {
        fun lista(c: Int) { chip = c; openPlaylistId = null; openSmartId = null; showTop = false; tab = 2 }
        MenuPanda(
            listOf(
                "Principais" to listOf(
                    ItemMenu("Filmes e séries", Icons.Rounded.Tv) { showIptv = false; tab = 5 },
                    ItemMenu("Minhas músicas", Icons.Rounded.Headphones) { lista(0) },
                    ItemMenu("Buscar tudo", Icons.Rounded.Search) { finder = 1 },
                    ItemMenu("Modo DJ", Icons.Rounded.Album) { com.aurora.music.ui.dj.DjStudio.aberto = true },
                    ItemMenu("Modo carro", Icons.Rounded.Headphones) { carro = true },
                ),
                "Música" to listOf(
                    ItemMenu("Minha rádio 24h", Icons.Rounded.Podcasts) { myRadio() },
                    ItemMenu("Rádio", Icons.Rounded.Radio) { openRadio() },
                    ItemMenu("Curtidas", Icons.Rounded.Favorite) { lista(1) },
                    ItemMenu("Histórico", Icons.Rounded.History) { lista(3) },
                    ItemMenu("Importar playlist", Icons.Rounded.PlaylistAdd) { ImportarPlaylist.aberto = true },
                ),
                "Vídeos" to listOf(
                    ItemMenu("Canal 24h", Icons.Rounded.Tv) { channel24 = true },
                    ItemMenu("Escolhe pra mim", Icons.Rounded.Casino) { choosing = true },
                    ItemMenu("Kids", Icons.Rounded.ChildCare) { ProfileUi.area = "kids" },
                    ItemMenu("Anime", Icons.Rounded.Animation) { ProfileUi.area = "anime" },
                ),
                "Com a galera" to listOf(
                    ItemMenu("Modo Disputa", Icons.Rounded.SportsMma) { disputa = true },
                    ItemMenu("Modo Festa", Icons.Rounded.Celebration) { party = true },
                    ItemMenu("Ouvir junto", Icons.Rounded.Headphones) { together = true },
                    ItemMenu("Retrospectiva", Icons.Rounded.AutoAwesome) { retro = true },
                ),
                "App" to listOf(
                    ItemMenu("Notificações", Icons.Rounded.Notifications) { showTop = false; tab = 7 },
                    ItemMenu("Ajustes", Icons.Rounded.Settings) { showSettings = true },
                ),
            ),
        ) { menu = false }
    }
    if (carro) ModoCarro(currentTrack, state, onToggle, onNext, onPrevious, { voice(it) }) { carro = false }
    if (disputa) Disputa { disputa = false }
    if (choosing) Escolhe(
        onPick = { choosing = false; PendingResume.item = com.aurora.music.ui.addons.Progress(it, "", "", 0, 0); showIptv = false; tab = 5 },
        onClose = { choosing = false },
    )
    var openedLast by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!openedLast && LastChannel.autoOpen(context)) LastChannel.get(context)?.let { iptvTitle = it.first; iptvUrl = it.second }
        openedLast = true
    }
    // confere episódios ao abrir o app e ao trocar de perfil
    LaunchedEffect(com.aurora.music.ui.addons.Profiles.current) { runCatching { Novidade.verificar(context) } }
    // veio da notificação: fecha o que estiver por cima e abre a série
    val doAviso = Novidade.abrir
    LaunchedEffect(doAviso) {
        if (doAviso != null) {
            PendingResume.item = doAviso
            showIptv = false; tab = 5; showNow = false; showSettings = false; finder = 0; iptvUrl = null
            Novidade.abrir = null
        }
    }
    JuntoSync(tracks, currentTrack, state.isPlaying, positionProvider, onPlayQueue, onToggle, onSeek)
    if (together) JuntoDialog { together = false }
    if (retro) Retrospectiva(playList.map { it.trackId to it.playedAt }, trackById) { retro = false }

    if (finder != 0) BuscaGeral(
        mine = finder == 2,
        tracks = tracks,
        favorites = favoriteIds.mapNotNull { trackById[it] },
        onPlay = onPlayQueue,
        onVideo = { PendingResume.item = com.aurora.music.ui.addons.Progress(it, "", "", 0, 0); showIptv = false; tab = 5 },
        onChannel = { name, url -> VideoHost.player?.pause(); iptvTitle = name; iptvUrl = url },
        onClose = { finder = 0 },
    )

    AmbientSettingsDialog(
        visible = showAmbientSettings,
        onDismiss = { showAmbientSettings = false },
        onPreview = {
            if (currentTrack != null) ambientPreview = true
            else Toast.makeText(context, "Toque uma música primeiro", Toast.LENGTH_SHORT).show()
        },
    )

    if (showSettings) {
        SettingsDialog(
            lib = lib,
            onDismiss = { showSettings = false },
            onRescan = onRescan,
            onPickFolder = onPickFolder,
            onEqualizer = { showEq = true },
            onSleep = { dialog = AppDialog.Sleep },
            onAmbient = { showAmbientSettings = true },
            onStats = { dialog = AppDialog.Stats },
        )
    }

    when (val d = dialog) {
        null -> Unit

        is AppDialog.NewPlaylist -> NewPlaylistDialog(
            onCreate = { name ->
                scope.launch {
                    val id = repository.createPlaylist(name)
                    d.thenAdd?.let { repository.addToPlaylist(id, it.id) }
                }
                dialog = null
            },
            onDismiss = { dialog = null },
        )

        AppDialog.Sleep -> SleepTimerDialog(
            active = sleepEndsAt != null,
            onPick = { minutes ->
                SleepTimer.start(minutes)
                dialog = null
            },
            onCancelTimer = {
                SleepTimer.cancel()
                dialog = null
            },
            onDismiss = { dialog = null },
        )

        is AppDialog.TrackActions -> TrackActionsDialog(
            track = d.track,
            isFavorite = d.track.id in favoriteSet,
            onPlayNext = {
                com.aurora.music.playback.PlaybackController.instance?.playNext(d.track)
                android.widget.Toast.makeText(context, "Vai tocar a seguir", android.widget.Toast.LENGTH_SHORT).show()
            },
            onAddQueue = {
                com.aurora.music.playback.PlaybackController.instance?.addToQueue(d.track)
                android.widget.Toast.makeText(context, "Adicionada à fila", android.widget.Toast.LENGTH_SHORT).show()
            },
            onAddPlaylist = { dialog = AppDialog.AddToPlaylist(d.track) },
            onFavorite = { toggleFavorite(d.track) },
            onShare = {
                val text = "Ouvindo ${d.track.title}" + (d.track.artist?.let { " — $it" } ?: "") + " no Panda Play"
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_TEXT, text)
                }
                context.startActivity(android.content.Intent.createChooser(send, "Compartilhar").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            },
            onDismiss = { dialog = null },
        )

        AppDialog.Stats -> StatsDialog(plays = plays, trackById = trackById, onDismiss = { dialog = null })

        is AppDialog.AddToPlaylist -> AddToPlaylistDialog(
            track = d.track,
            playlists = playlists,
            onPick = { id ->
                scope.launch { repository.addToPlaylist(id, d.track.id) }
                dialog = null
            },
            onNew = { dialog = AppDialog.NewPlaylist(thenAdd = d.track) },
            onDismiss = { dialog = null },
        )

        is AppDialog.DeletePlaylist -> ConfirmDialog(
            title = "Excluir playlist",
            message = "Excluir \"${d.name}\"? As músicas não são apagadas do aparelho.",
            confirmLabel = "Excluir",
            onConfirm = {
                scope.launch { repository.deletePlaylist(d.id) }
                if (openPlaylistId == d.id) openPlaylistId = null
                dialog = null
            },
            onDismiss = { dialog = null },
        )

        is AppDialog.RemoveFromPlaylist -> ConfirmDialog(
            title = "Remover da playlist",
            message = "Remover \"${d.track.title}\" desta playlist?",
            confirmLabel = "Remover",
            onConfirm = {
                scope.launch { repository.removeFromPlaylist(d.playlistId, d.track.id) }
                dialog = null
            },
            onDismiss = { dialog = null },
        )
    }
}

/** Só três ícones: vídeo, música e jogo. Tocar no escolhido volta ao Início. */
@Composable
private fun BottomNav(selected: Int, onSelect: (Int) -> Unit) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 6.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
        Row(Modifier.clip(CircleShape).background(Color(0xE6141418)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            // o número é o grupo usado por openGroup
            listOf(1 to tabs[1], 3 to tabs[3], 2 to tabs[2]).forEach { (grupo, t) ->
                val ativo = grupo == selected
                Box(
                    Modifier.size(46.dp).clip(CircleShape).background(if (ativo) Color.White.copy(alpha = .10f) else Color.Transparent)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(grupo) },
                    contentAlignment = Alignment.Center,
                ) { Icon(t.icon, t.label, tint = if (ativo) Color.White else Color(0xFF8E8E98), modifier = Modifier.size(24.dp)) }
            }
        }
    }
}

@Composable
private fun SettingsDialog(
    lib: LibraryState,
    onDismiss: () -> Unit,
    onRescan: () -> Unit,
    onPickFolder: () -> Unit,
    onEqualizer: () -> Unit,
    onSleep: () -> Unit,
    onAmbient: () -> Unit,
    onStats: () -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var showQueue by remember { mutableStateOf(false) }
    var showTools by remember { mutableStateOf(false) }
    var showXbox by remember { mutableStateOf(false) }
    if (showXbox) com.aurora.music.ui.cloud.XboxLoginDialog { showXbox = false }
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            val ok = com.aurora.music.backup.BackupManager.export(ctx, uri)
            android.widget.Toast.makeText(ctx, if (ok) "Backup salvo" else "Não foi possível salvar o backup", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val n = com.aurora.music.backup.BackupManager.restore(ctx, uri)
            android.widget.Toast.makeText(
                ctx,
                if (n >= 0) "$n configurações restauradas. Reabra o app para aplicar tudo." else "Arquivo de backup inválido",
                android.widget.Toast.LENGTH_LONG,
            ).show()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { com.aurora.music.ui.Escurecer(); Text("Ajustes") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Grupo("Biblioteca") {
                    Text(
                        "Pasta: ${lib.folderName ?: "-"} • ${lib.tracks.size} músicas" +
                            if (lib.scanning) " (lendo ${lib.done}/${lib.total})" else "",
                        color = Sp.Dim, fontSize = 13.sp,
                    )
                    SettingRow("Reescanear pasta", Icons.Rounded.Refresh) { onDismiss(); onRescan() }
                    SettingRow("Trocar pasta", Icons.Rounded.FolderOpen) { onDismiss(); onPickFolder() }
                    SettingRow("Estatísticas", Icons.Rounded.BarChart) { onDismiss(); onStats() }
                }
                Grupo("Som e reprodução") {
                    SettingRow("Equalizador", Icons.Rounded.Equalizer) { onDismiss(); onEqualizer() }
                    SettingRow("Fila de reprodução", Icons.Rounded.QueueMusic) { showQueue = true }
                    SettingRow("Velocidade e ferramentas", Icons.Rounded.Speed) { showTools = true }
                    SettingRow("Temporizador de sono", Icons.Rounded.Bedtime) { onDismiss(); onSleep() }
                }
                Grupo("Aparência") {
                    Text("Cor do app", color = Sp.Dim, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        com.aurora.music.ui.theme.AppAppearance.accents.forEachIndexed { i, (_, c) ->
                            Box(
                                Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(
                                        if (com.aurora.music.ui.theme.AppAppearance.accentIdx == i) 3.dp else 0.dp,
                                        Color.White,
                                        CircleShape,
                                    )
                                    .clickable { com.aurora.music.ui.theme.AppAppearance.setAccent(i) },
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Fundo preto (AMOLED)", color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        androidx.compose.material3.Switch(
                            checked = com.aurora.music.ui.theme.AppAppearance.amoled,
                            onCheckedChange = { com.aurora.music.ui.theme.AppAppearance.setAmoled(it) },
                        )
                    }
                    SettingRow("Tela de descanso", Icons.Rounded.AutoAwesome) { onDismiss(); onAmbient() }
                    SettingRow("Restaurar visual padrão", Icons.Rounded.Refresh) {
                        com.aurora.music.ui.theme.AppAppearance.setAccent(0)
                        com.aurora.music.ui.theme.AppAppearance.setAmoled(false)
                        com.aurora.music.ambient.AmbientSettings.setWallpaper(com.aurora.music.ambient.AmbientWallpaper.COVER)
                        com.aurora.music.ambient.AmbientSettings.setAccent(0)
                        com.aurora.music.ambient.AmbientSettings.setDim(0.35f)
                        com.aurora.music.ambient.AmbientSettings.setClockScale(1f)
                        com.aurora.music.ambient.AmbientSettings.setParticles(true)
                        android.widget.Toast.makeText(ctx, "Visual restaurado", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
                Grupo("Desempenho e TV") {
                    SettingRow("Modo TV (controle remoto): ${Tv.label()}", Icons.Rounded.Tv) { Tv.cycle(ctx) }
                    var lastOn by remember { mutableStateOf(LastChannel.autoOpen(ctx)) }
                    SettingRow("Abrir no último canal: " + if (lastOn) "Ligado" else "Desligado", Icons.Rounded.Movie) { LastChannel.toggle(ctx); lastOn = !lastOn }
                    SettingRow("Modo leve (TV antiga): " + com.aurora.music.Leve.label(), Icons.Rounded.Speed) { com.aurora.music.Leve.cycle() }
                    SettingRow("Economia de dados no 4G: " + if (com.aurora.music.Economia.enabled) "Ligada" else "Desligada", Icons.Rounded.DataSaverOn) { com.aurora.music.Economia.toggle() }
                }
                Grupo("Contas e backup") {
                    SettingRow(if (com.aurora.music.ui.cloud.XboxAccount.connected) "Games: desconectar Microsoft" else "Games: entrar com Microsoft", Icons.Rounded.SportsEsports) {
                        if (com.aurora.music.ui.cloud.XboxAccount.connected) com.aurora.music.ui.cloud.XboxAccount.set(ctx, false) else showXbox = true
                    }
                    SettingRow("Backup das configurações", Icons.Rounded.Backup) { exportLauncher.launch("panda-play-backup.json") }
                    SettingRow("Restaurar backup", Icons.Rounded.Restore) { importLauncher.launch(arrayOf("application/json", "*/*")) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
    if (showQueue) QueueDialog { showQueue = false }
    if (showTools) PlaybackToolsDialog { showTools = false }
}

@Composable
private fun Grupo(titulo: String, conteudo: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = .06f)).padding(12.dp)) {
        Text(titulo, color = Sp.Dim, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        conteudo()
    }
}

@Composable
private fun SettingRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, color = Color.White, fontSize = 16.sp)
    }
}

package com.aurora.music.ui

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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class NavTab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    NavTab("Início", Icons.Rounded.Home),
    NavTab("Buscar", Icons.Rounded.Search),
    NavTab("Biblioteca", Icons.Rounded.LibraryMusic),
    NavTab("Online", Icons.Rounded.Public),
    NavTab("Vídeos", Icons.Rounded.VideoLibrary),
    NavTab("Filmes", Icons.Rounded.Movie),
    NavTab("Jogos", Icons.Rounded.SportsEsports),
)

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
    var showIptv by rememberSaveable { mutableStateOf(false) }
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
        if (q.isEmpty()) emptyList() else tracks.filter { it.searchKey.contains(q) }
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
            if (isTv) TvRail(tabs.map { it.label to it.icon }, tab) { tab = it; openPlaylistId = null; openSmartId = null; showTop = false }
            Column(Modifier.weight(1f).fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (showTop) Top50Screen(
                        top = top,
                        currentMediaId = state.mediaId,
                        onClose = { showTop = false },
                        onPlay = onPlayQueue,
                        onOpenPost = { showPostId = it },
                    ) else when (tab) {
                        0 -> if (tracks.isEmpty() && !com.aurora.music.BuildConfig.TV_BUILD) EmptyLibrary(lib, onPickFolder) else HomeScreen(
                            tracks = tracks,
                            recent = recent,
                            onPlay = onPlayQueue,
                            onFavorites = { chip = 1; openPlaylistId = null; openSmartId = null; tab = 2 },
                            onHistory = { chip = 3; openPlaylistId = null; openSmartId = null; tab = 2 },
                            onSettings = { showSettings = true },
                            smart = smart,
                            onOpenSmart = { chip = 4; openPlaylistId = null; openSmartId = it.id; tab = 2 },
                            onVideos = { tab = 4 },
                            onRadio = {
                                if (state.isPlaying) onToggle()
                                VideoHost.player?.pause()
                                radioOpen = true
                            },
                            topSection = { Top50HomeCards(top, onOpenTop = { showTop = true }, onOpenPost = { showPostId = it }) },
                        )
                        1 -> SearchScreen(
                            query = query,
                            onQuery = { query = it },
                            results = results,
                            artists = artists,
                            currentMediaId = state.mediaId,
                            favorites = favoriteSet,
                            onPlay = { onPlayQueue(results, it) },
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
                                OChip("Addons", !showIptv) { showIptv = false }
                                OChip("IPTV", showIptv) { showIptv = true }
                            }
                            Box(Modifier.weight(1f).consumeWindowInsets(WindowInsets.statusBars)) {
                                val play = { t: String, u: String -> VideoHost.player?.pause(); iptvTitle = t; iptvUrl = u }
                                if (showIptv) IptvScreen(onPlay = play) else AddonsScreen()
                            }
                        }
                        else -> CloudGamesScreen(onPlay = { cloudOpen = true })
                    }
                    if (lib.scanning) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(2.dp).align(Alignment.TopCenter),
                            color = Sp.Green,
                            trackColor = Color.Transparent,
                        )
                    }
                }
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
                if (!isTv) BottomNav(tab) { tab = it; openPlaylistId = null; openSmartId = null; showTop = false }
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
        if (cloudOpen) CloudPlayer { cloudOpen = false }
        Playing.request?.let { r -> AddonPlayer(r) { Playing.request = null } }
        if (radioOpen) RadioScreen { radioOpen = false }
    }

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

@Composable
private fun BottomNav(selected: Int, onSelect: (Int) -> Unit) {
    Box(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Sp.Bg.copy(alpha = 0.92f))))
            .navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Sp.Card.copy(alpha = 0.97f))
                .border(1.dp, Sp.Line, RoundedCornerShape(30.dp)).padding(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { i, t ->
                val sel = i == selected
                val w by animateFloatAsState(if (sel) 2.1f else 1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow), label = "navW")
                Row(
                    Modifier.weight(w).height(46.dp).clip(RoundedCornerShape(24.dp))
                        .background(if (sel) Sp.Green.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(t.icon, t.label, tint = if (sel) Sp.Green else Sp.Dim, modifier = Modifier.size(22.dp))
                    AnimatedVisibility(visible = sel) {
                        Text(
                            t.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 5.dp),
                        )
                    }
                }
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
        title = { Text("Ajustes") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Pasta: ${lib.folderName ?: "-"} • ${lib.tracks.size} músicas" +
                        if (lib.scanning) " (lendo ${lib.done}/${lib.total})" else "",
                    color = Sp.Dim, fontSize = 13.sp,
                )
                Spacer(Modifier.height(8.dp))
                SettingRow("Reescanear pasta", Icons.Rounded.Refresh) { onDismiss(); onRescan() }
                SettingRow("Trocar pasta", Icons.Rounded.FolderOpen) { onDismiss(); onPickFolder() }
                SettingRow("Tela de descanso", Icons.Rounded.AutoAwesome) { onDismiss(); onAmbient() }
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
                SettingRow("Modo TV (horizontal e controle remoto): ${Tv.label()}", Icons.Rounded.Movie) { Tv.cycle(ctx) }
                SettingRow("Equalizador", Icons.Rounded.Equalizer) { onDismiss(); onEqualizer() }
                SettingRow("Temporizador de sono", Icons.Rounded.Bedtime) { onDismiss(); onSleep() }
                SettingRow("Estatísticas", Icons.Rounded.Equalizer) { onDismiss(); onStats() }
                SettingRow("Fila de reprodução", Icons.Rounded.QueueMusic) { showQueue = true }
                SettingRow("Velocidade e ferramentas", Icons.Rounded.Speed) { showTools = true }
                SettingRow("Backup das configurações", Icons.Rounded.Backup) { exportLauncher.launch("panda-play-backup.json") }
                SettingRow("Restaurar backup", Icons.Rounded.Restore) { importLauncher.launch(arrayOf("application/json", "*/*")) }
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
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
    if (showQueue) QueueDialog { showQueue = false }
    if (showTools) PlaybackToolsDialog { showTools = false }
}

@Composable
private fun SettingRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, color = Color.White, fontSize = 16.sp)
    }
}

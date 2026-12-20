package com.aurora.music.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
    var dialog by remember { mutableStateOf<AppDialog?>(null) }
    var showNow by rememberSaveable { mutableStateOf(false) }
    var showEq by rememberSaveable { mutableStateOf(false) }
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showAmbientSettings by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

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
    val chipTracks = remember(chip, openPlaylistId, tracks, favoriteIds, historyIds, entries) {
        when {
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

    BackHandler(enabled = !showNow && (tab != 0 || openPlaylistId != null)) {
        if (openPlaylistId != null) openPlaylistId = null else tab = 0
    }

    fun toggleFavorite(track: Track) {
        scope.launch { repository.toggleFavorite(track.id, track.id in favoriteSet) }
    }

    fun moreFor(track: Track) {
        val pid = openPlaylistId
        dialog = if (tab == 2 && pid != null) AppDialog.RemoveFromPlaylist(pid, track) else AppDialog.AddToPlaylist(track)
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

    Box(Modifier.fillMaxSize().background(Sp.Bg)) {
        run {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (tab) {
                        0 -> if (tracks.isEmpty()) EmptyLibrary(lib, onPickFolder) else HomeScreen(
                            tracks = tracks,
                            recent = recent,
                            onPlay = onPlayQueue,
                            onFavorites = { chip = 1; openPlaylistId = null; tab = 2 },
                            onHistory = { chip = 3; openPlaylistId = null; tab = 2 },
                            onSettings = { showSettings = true },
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
                        2 -> if (tracks.isEmpty()) EmptyLibrary(lib, onPickFolder) else LibraryScreen(
                            chip = chip,
                            onChip = { chip = it },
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
                        )
                        else -> OnlineScreen(
                            search = onlineSearch,
                            currentMediaId = state.mediaId,
                            onPlay = onPlayQueue,
                        )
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
                BottomNav(tab) { tab = it; openPlaylistId = null }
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
    Row(Modifier.fillMaxWidth().background(Color(0xF2121212)).navigationBarsPadding().padding(vertical = 6.dp)) {
        tabs.forEachIndexed { i, t ->
            val sel = i == selected
            Column(
                Modifier.weight(1f)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(t.icon, null, tint = if (sel) Color.White else Sp.Dim, modifier = Modifier.size(26.dp))
                Text(t.label, color = if (sel) Color.White else Sp.Dim, fontSize = 11.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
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
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajustes") },
        text = {
            Column {
                Text(
                    "Pasta: ${lib.folderName ?: "-"} • ${lib.tracks.size} músicas" +
                        if (lib.scanning) " (lendo ${lib.done}/${lib.total})" else "",
                    color = Sp.Dim, fontSize = 13.sp,
                )
                Spacer(Modifier.height(8.dp))
                SettingRow("Reescanear pasta", Icons.Rounded.Refresh) { onDismiss(); onRescan() }
                SettingRow("Trocar pasta", Icons.Rounded.FolderOpen) { onDismiss(); onPickFolder() }
                SettingRow("Tela de descanso", Icons.Rounded.AutoAwesome) { onDismiss(); onAmbient() }
                SettingRow("Equalizador", Icons.Rounded.Equalizer) { onDismiss(); onEqualizer() }
                SettingRow("Temporizador de sono", Icons.Rounded.Bedtime) { onDismiss(); onSleep() }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}

@Composable
private fun SettingRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, color = Color.White, fontSize = 16.sp)
    }
}

package com.aurora.music.ui

import androidx.activity.compose.BackHandler
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.ambient.AmbientSettings
import com.aurora.music.data.MusicRepository
import com.aurora.music.library.Track
import com.aurora.music.playback.PlaybackUiState
import com.aurora.music.playback.SleepTimer
import com.aurora.music.ui.ambient.AmbientScreen
import com.aurora.music.ui.ambient.AmbientSettingsDialog
import com.aurora.music.ui.glass.GlassBar
import com.aurora.music.ui.glass.GlassButton
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class NavTab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    NavTab("Início", Icons.Rounded.Home),
    NavTab("Biblioteca", Icons.Rounded.LibraryMusic),
    NavTab("Favoritos", Icons.Rounded.Favorite),
    NavTab("Playlists", Icons.Rounded.QueueMusic),
    NavTab("Histórico", Icons.Rounded.History),
)

@Composable
fun AuroraApp(
    state: PlaybackUiState,
    tracks: List<Track>,
    hasAudioPermission: Boolean,
    repository: MusicRepository,
    positionProvider: () -> Long,
    onRequestPermission: () -> Unit,
    onAddFiles: () -> Unit,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    ambientFlat: Boolean = false,
) {
    val context = LocalContext.current
    val haze = rememberHazeState()
    val scope = rememberCoroutineScope()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var openPlaylistId by rememberSaveable { mutableStateOf<Long?>(null) }
    var dialog by remember { mutableStateOf<AppDialog?>(null) }
    var showEq by rememberSaveable { mutableStateOf(false) }
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showAmbientSettings by rememberSaveable { mutableStateOf(false) }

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

    val trackById = remember(tracks) { tracks.associateBy { it.id } }
    val favoriteSet = remember(favoriteIds) { favoriteIds.toSet() }
    val currentTrack = remember(state.mediaId, trackById) {
        state.mediaId?.toLongOrNull()?.let { trackById[it] }
    }

    val inPlaylistDetail = tab == 3 && openPlaylistId != null
    val searching = tab == 1 || tab == 2 || tab == 4
    val isListTab = searching || inPlaylistDetail

    val baseTracks = remember(tab, openPlaylistId, tracks, favoriteIds, historyIds, entries) {
        when {
            tab == 1 -> tracks
            tab == 2 -> favoriteIds.mapNotNull { trackById[it] }
            tab == 4 -> historyIds.distinct().mapNotNull { trackById[it] }
            tab == 3 && openPlaylistId != null -> entries
                .filter { it.playlistId == openPlaylistId }
                .sortedBy { it.orderIndex }
                .mapNotNull { trackById[it.trackId] }
            else -> emptyList()
        }
    }
    val filtered = remember(baseTracks, query, searching) {
        val q = query.trim()
        if (!searching || q.isEmpty()) baseTracks
        else baseTracks.filter {
            it.title.contains(q, ignoreCase = true) ||
                (it.artist?.contains(q, ignoreCase = true) == true) ||
                (it.album?.contains(q, ignoreCase = true) == true)
        }
    }
    val playlistCounts = remember(entries, trackById) {
        entries.filter { trackById.containsKey(it.trackId) }.groupingBy { it.playlistId }.eachCount()
    }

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

    BackHandler(enabled = tab != 0) {
        if (inPlaylistDetail) openPlaylistId = null else tab = 0
    }

    val listPadding = PaddingValues(
        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 80.dp,
        bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 200.dp,
    )

    fun toggleFavorite(track: Track) {
        scope.launch { repository.toggleFavorite(track.id, track.id in favoriteSet) }
    }

    Box(Modifier.fillMaxSize()) {
        // CAMADA 1 — fonte do blur (fundo + conteúdo que rola por baixo). Sem vidro aqui.
        Box(Modifier.fillMaxSize().hazeSource(haze)) {
            AuroraBackground()
            when {
                tab == 0 -> NowPlayingArt(state, currentTrack)

                tab == 3 && openPlaylistId == null -> PlaylistList(
                    playlists = playlists,
                    counts = playlistCounts,
                    contentPadding = listPadding,
                    onOpen = { openPlaylistId = it.id },
                    onLongClick = { dialog = AppDialog.DeletePlaylist(it.id, it.name) },
                )

                isListTab && hasAudioPermission -> LibraryList(
                    tracks = filtered,
                    currentMediaId = state.mediaId,
                    favoriteIds = favoriteSet,
                    contentPadding = listPadding,
                    onTrackClick = { index -> onPlayQueue(filtered, index) },
                    onFavoriteClick = { toggleFavorite(it) },
                    onTrackLongClick = { t ->
                        val pid = openPlaylistId
                        dialog = if (tab == 3 && pid != null) AppDialog.RemoveFromPlaylist(pid, t)
                        else AppDialog.AddToPlaylist(t)
                    },
                )
            }
        }

        // CAMADA 2 — vidro somente em barras e botões.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            // Topo
            when {
                tab == 0 -> Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassBar(haze, Modifier.weight(1f).height(56.dp)) {
                        Text(
                            if (sleepMinutes != null) "Dormir em $sleepMinutes min" else "Tocando agora",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    GlassButton(haze, { showEq = true }, "Equalizador", size = 44.dp) {
                        Icon(Icons.Rounded.Equalizer, contentDescription = null)
                    }
                    Spacer(Modifier.width(6.dp))
                    GlassButton(haze, { dialog = AppDialog.Sleep }, "Temporizador de sono", size = 44.dp) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = null)
                    }
                    Spacer(Modifier.width(6.dp))
                    GlassButton(haze, { showAmbientSettings = true }, "Tela de descanso", size = 44.dp) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                    }
                    Spacer(Modifier.width(6.dp))
                    GlassButton(haze, onAddFiles, "Adicionar arquivos de áudio", size = 44.dp) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                    }
                }

                tab == 3 && openPlaylistId == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassBar(haze, Modifier.weight(1f).height(56.dp)) {
                        Text(
                            "Playlists",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    GlassButton(haze, { dialog = AppDialog.NewPlaylist() }, "Nova playlist", size = 56.dp) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                    }
                }

                inPlaylistDetail -> Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassButton(haze, { openPlaylistId = null }, "Voltar", size = 56.dp) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = null)
                    }
                    Spacer(Modifier.width(12.dp))
                    val name = playlists.firstOrNull { it.id == openPlaylistId }?.name ?: "Playlist"
                    GlassBar(haze, Modifier.weight(1f).height(56.dp)) {
                        Text(
                            name,
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    GlassButton(
                        haze,
                        { openPlaylistId?.let { dialog = AppDialog.DeletePlaylist(it, name) } },
                        "Excluir playlist",
                        size = 56.dp,
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null)
                    }
                }

                else -> GlassBar(haze, Modifier.fillMaxWidth().height(56.dp)) {
                    Icon(Icons.Rounded.Search, null, Modifier.padding(horizontal = 10.dp).size(22.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                "Buscar músicas, artistas, álbuns",
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 16.sp,
                                maxLines = 1,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                            cursorBrush = SolidColor(Color.White),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Limpar busca", tint = Color.White)
                        }
                    }
                }
            }

            // Meio (mensagens / permissão)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when {
                    isListTab && !hasAudioPermission -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(32.dp),
                    ) {
                        Text(
                            "Para mostrar as músicas do seu aparelho, o Aurora precisa de acesso ao áudio.",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.size(16.dp))
                        GlassBar(
                            haze,
                            Modifier.height(52.dp).clip(RoundedCornerShape(32.dp)).clickable(onClick = onRequestPermission),
                        ) {
                            Text(
                                "Permitir acesso às músicas",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 18.dp),
                            )
                        }
                    }

                    isListTab && baseTracks.isEmpty() -> CenterMessage(
                        when {
                            inPlaylistDetail -> "Playlist vazia. Segure uma música na Biblioteca para adicionar."
                            tab == 1 -> "Nenhuma música encontrada no aparelho."
                            tab == 2 -> "Toque no coração de uma música para favoritar."
                            else -> "O histórico aparece aqui depois que você tocar algo."
                        },
                    )

                    isListTab && filtered.isEmpty() -> CenterMessage("Nada encontrado para \"$query\".")

                    tab == 3 && openPlaylistId == null && playlists.isEmpty() ->
                        CenterMessage("Crie sua primeira playlist com o botão +.")
                }
            }

            // Controles / mini-player
            if (tab == 0) {
                NowPlayingControls(
                    haze = haze,
                    state = state,
                    positionProvider = positionProvider,
                    onToggle = onToggle,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onSeek = onSeek,
                    isFavorite = currentTrack?.let { it.id in favoriteSet } == true,
                    onFavorite = { currentTrack?.let { toggleFavorite(it) } },
                    onAddToPlaylist = { currentTrack?.let { dialog = AppDialog.AddToPlaylist(it) } },
                    onLyrics = { showLyrics = true },
                )
            } else if (state.hasMedia) {
                MiniPlayer(haze, state, onOpen = { tab = 0 }, onToggle = onToggle, onNext = onNext)
            }

            Spacer(Modifier.size(20.dp))

            // Navegação inferior
            GlassBar(haze, Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { index, item ->
                    val selected = index == tab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (selected) Color.White.copy(alpha = 0.18f) else Color.Transparent)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                tab = index
                                openPlaylistId = null
                            }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            item.icon,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = if (selected) 1f else 0.65f),
                            modifier = Modifier.size(24.dp),
                        )
                        Text(
                            item.label,
                            color = Color.White.copy(alpha = if (selected) 1f else 0.65f),
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // CAMADA 3 — letras e equalizador (painel deslizante por cima de tudo, sem vidro)
        LyricsPanel(
            visible = showLyrics,
            track = currentTrack,
            accent = currentTrack?.let { CoverLoader.get(it.id)?.accent } ?: CoverLoader.DEFAULT_ACCENT,
            isPlaying = state.isPlaying,
            positionProvider = positionProvider,
            onSeek = onSeek,
            onDismiss = { showLyrics = false },
        )
        EqualizerSheet(
            visible = showEq,
            accent = currentTrack?.let { CoverLoader.get(it.id)?.accent } ?: CoverLoader.DEFAULT_ACCENT,
            onDismiss = { showEq = false },
        )

        // CAMADA 4 — tela de descanso (por cima de tudo)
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
            else Toast.makeText(context, "Toque uma música da Biblioteca primeiro", Toast.LENGTH_SHORT).show()
        },
    )

    // Diálogos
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
private fun CenterMessage(text: String) {
    Text(
        text,
        color = Color.White.copy(alpha = 0.7f),
        fontSize = 15.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(32.dp),
    )
}

/** Mini-player: uma barra de vidro (os ícones dentro NÃO são vidro, para não aninhar blur). */
@Composable
private fun MiniPlayer(
    haze: HazeState,
    state: PlaybackUiState,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
) {
    GlassBar(
        haze,
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(32.dp))
            .clickable(onClick = onOpen),
    ) {
        Icon(Icons.Rounded.MusicNote, null, Modifier.padding(horizontal = 12.dp).size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(
                state.title ?: "Faixa sem título",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                state.artist ?: "Artista desconhecido",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onToggle) {
            Icon(
                if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (state.isPlaying) "Pausar" else "Tocar",
                tint = Color.White,
            )
        }
        IconButton(onClick = onNext) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Próxima faixa", tint = Color.White)
        }
    }
}

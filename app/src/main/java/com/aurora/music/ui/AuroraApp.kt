package com.aurora.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.library.Track
import com.aurora.music.playback.PlaybackUiState
import com.aurora.music.ui.glass.GlassBar
import com.aurora.music.ui.glass.GlassButton
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

private data class NavTab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    NavTab("Início", Icons.Rounded.Home),
    NavTab("Biblioteca", Icons.Rounded.LibraryMusic),
    NavTab("Buscar", Icons.Rounded.Search),
    NavTab("Playlists", Icons.Rounded.QueueMusic),
    NavTab("Perfil", Icons.Rounded.Person),
)

@Composable
fun AuroraApp(
    state: PlaybackUiState,
    tracks: List<Track>,
    hasAudioPermission: Boolean,
    positionProvider: () -> Long,
    onRequestPermission: () -> Unit,
    onAddFiles: () -> Unit,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val haze = rememberHazeState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }

    val filtered = remember(tracks, query) {
        val q = query.trim()
        if (q.isEmpty()) tracks
        else tracks.filter {
            it.title.contains(q, ignoreCase = true) ||
                (it.artist?.contains(q, ignoreCase = true) == true) ||
                (it.album?.contains(q, ignoreCase = true) == true)
        }
    }

    val listPadding = PaddingValues(
        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 80.dp,
        bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 200.dp,
    )

    Box(Modifier.fillMaxSize()) {
        // CAMADA 1 — fonte do blur (fundo + conteúdo que rola por baixo). Sem vidro aqui.
        Box(Modifier.fillMaxSize().hazeSource(haze)) {
            AuroraBackground()
            when {
                tab == 0 -> NowPlayingArt(state)
                tab == 1 && hasAudioPermission -> LibraryList(
                    tracks = filtered,
                    currentMediaId = state.mediaId,
                    contentPadding = listPadding,
                    onTrackClick = { index -> onPlayQueue(filtered, index) },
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
            when (tab) {
                0 -> Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassBar(haze, Modifier.weight(1f).height(56.dp)) {
                        Text(
                            "Tocando agora",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    GlassButton(haze, onAddFiles, "Adicionar arquivos de áudio", size = 56.dp) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                    }
                }

                1 -> GlassBar(haze, Modifier.fillMaxWidth().height(56.dp)) {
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

                else -> GlassBar(haze, Modifier.fillMaxWidth().height(56.dp)) {
                    Text(
                        tabs[tab].label,
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }

            // Meio (mensagens / permissão)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when {
                    tab == 1 && !hasAudioPermission -> Column(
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
                        GlassBar(haze, Modifier.height(52.dp).clip(RoundedCornerShape(32.dp)).clickable(onClick = onRequestPermission)) {
                            Text(
                                "Permitir acesso às músicas",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 18.dp),
                            )
                        }
                    }

                    tab == 1 && tracks.isEmpty() -> CenterMessage("Nenhuma música encontrada no aparelho.")
                    tab == 1 && filtered.isEmpty() -> CenterMessage("Nada encontrado para \"$query\".")
                    tab >= 2 -> CenterMessage("Em breve — próxima parte da Fase 1.")
                }
            }

            // Controles / mini-player
            if (tab == 0) {
                NowPlayingControls(haze, state, positionProvider, onToggle, onNext, onPrevious, onSeek)
            } else if (state.hasMedia) {
                MiniPlayer(
                    haze = haze,
                    state = state,
                    onOpen = { tab = 0 },
                    onToggle = onToggle,
                    onNext = onNext,
                )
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
                            ) { tab = index }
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
    haze: dev.chrisbanes.haze.HazeState,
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

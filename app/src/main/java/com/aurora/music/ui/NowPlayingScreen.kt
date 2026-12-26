package com.aurora.music.ui

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import com.aurora.music.online.OnlineSettings
import com.aurora.music.online.VideoHost
import com.aurora.music.ui.online.VideoSurface
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.aurora.music.library.Track
import com.aurora.music.playback.PlaybackUiState
import com.aurora.music.ui.theme.Sp
import kotlinx.coroutines.delay
import java.util.Locale

/** Posição de reprodução; só "acorda" enquanto toca e na cadência pedida (leve). */
@Composable
fun rememberPosition(state: PlaybackUiState, positionProvider: () -> Long, intervalMs: Long): State<Long> =
    produceState(0L, state.isPlaying, state.mediaId) {
        value = positionProvider()
        while (state.isPlaying) {
            delay(intervalMs)
            value = positionProvider()
        }
    }

// ------------------------------------------------------------------ MINI-PLAYER

@Composable
fun MiniPlayer(
    state: PlaybackUiState,
    track: Track?,
    positionProvider: () -> Long,
    isFavorite: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onFavorite: () -> Unit,
) {
    val cover by rememberCover(track, 800)
    val accent = cover?.accent ?: CoverLoader.DEFAULT_ACCENT
    val bg by animateColorAsState(lerp(Color(0xFF1C1C1C), accent, 0.15f), tween(400), label = "miniBg")
    val position by rememberPosition(state, positionProvider, 1_000L)
    val fraction = if (state.durationMs > 0) (position.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f

    // o panda caminha junto com a barra de progresso
    Column {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Mascote(if (state.isPlaying) Humor.DANCANDO else Humor.DORMINDO, 32.dp, Modifier.offset(x = (maxWidth - 32.dp) * fraction))
    }
    val capsula = RoundedCornerShape(20.dp)
    Row(
        Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(64.dp).clip(capsula).background(bg)
            .border(1.dp, Color.White.copy(alpha = .12f), capsula).clickable(onClick = onOpen).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator(
                progress = { fraction }, modifier = Modifier.fillMaxSize(), color = Color(0xFFE50914),
                strokeWidth = 2.5.dp, trackColor = Color.White.copy(alpha = .15f),
            )
            TrackArtwork(track, 42.dp, 21.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(state.title ?: "Faixa sem título", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(state.artist ?: "Artista desconhecido", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onFavorite, modifier = Modifier.pulso(isFavorite)) {
            Icon(
                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (isFavorite) "Remover dos favoritos" else "Favoritar",
                tint = if (isFavorite) Sp.Green else Color.White,
            )
        }
        Box(Modifier.size(46.dp).clip(CircleShape).background(Color.White).clickable(onClick = onToggle), contentAlignment = Alignment.Center) {
            TrocaIcone(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (state.isPlaying) "Pausar" else "Tocar", Color.Black)
        }
    }
}
}

// ------------------------------------------------------------------ TOCANDO AGORA

@Composable
fun NowPlayingScreen(
    visible: Boolean,
    state: PlaybackUiState,
    track: Track?,
    positionProvider: () -> Long,
    isFavorite: Boolean,
    sleepMinutes: Long?,
    onClose: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onFavorite: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onLyrics: () -> Unit,
    onEqualizer: () -> Unit,
    onSleep: () -> Unit,
    onAmbient: () -> Unit,
    onAddToPlaylist: () -> Unit,
) {
    BackHandler(enabled = visible, onBack = onClose)
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(tween(280)) { it },
        exit = slideOutVertically(tween(240)) { it },
        modifier = Modifier.fillMaxSize(),
    ) {
        Content(
            state, track, positionProvider, isFavorite, sleepMinutes, onClose, onToggle, onNext, onPrevious,
            onSeek, onFavorite, onShuffle, onRepeat, onLyrics, onEqualizer, onSleep, onAmbient, onAddToPlaylist,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Content(
    state: PlaybackUiState,
    track: Track?,
    positionProvider: () -> Long,
    isFavorite: Boolean,
    sleepMinutes: Long?,
    onClose: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onFavorite: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onLyrics: () -> Unit,
    onEqualizer: () -> Unit,
    onSleep: () -> Unit,
    onAmbient: () -> Unit,
    onAddToPlaylist: () -> Unit,
) {
    val cover by rememberCover(track, 800)
    val accent = cover?.accent ?: CoverLoader.DEFAULT_ACCENT
    val top by animateColorAsState(lerp(Color(0xFF1A1A1A), accent, 0.5f), tween(500), label = "npTop")
    val position by rememberPosition(state, positionProvider, 500L)
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    var menu by remember { mutableStateOf(false) }
    val duration = state.durationMs
    val scale by animateFloatAsState(
        if (state.isPlaying) 1f else 0.92f,
        spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow),
        label = "coverScale",
    )

    val tv = Tv.active
    val play = remember { androidx.compose.ui.focus.FocusRequester() }
    // na TV o controle já começa no botão de tocar
    LaunchedEffect(tv) { if (tv) { kotlinx.coroutines.delay(350); runCatching { play.requestFocus() } } }
    val topo: @Composable () -> Unit = {
        // Topo
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Fechar", tint = Color.White, modifier = Modifier.size(32.dp)) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("TOCANDO AGORA", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
                Text(track?.album ?: "Panda Music", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
                if (track != null) TransmitirFaixa(track, { if (state.isPlaying) onToggle() }, positionProvider)
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Mais opções", tint = Color.White) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    MenuRow("Adicionar à playlist", Icons.Rounded.PlaylistAdd) { menu = false; onAddToPlaylist() }
                    MenuRow("Equalizador", Icons.Rounded.Equalizer) { menu = false; onEqualizer() }
                    MenuRow("Tela de descanso", Icons.Rounded.AutoAwesome) { menu = false; onAmbient() }
                    if (track?.uri?.scheme == "aurora") {
                        MenuRow(
                            if (OnlineSettings.videoMode) "Só som (economiza dados)" else "Ver o clipe",
                            Icons.Rounded.Videocam,
                        ) { menu = false; OnlineSettings.setVideoMode(!OnlineSettings.videoMode) }
                    }
                }
            }
        }

    }
    val capa: @Composable (Modifier) -> Unit = { area ->
        // Capa
        BoxWithConstraints(area.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            Box(
                Modifier.size(side).graphicsLayer { scaleX = scale; scaleY = scale }
                    .then(
                        if (EstiloPlayer.atual == "Capa" || OnlineSettings.videoMode) Modifier.shadow(24.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(Sp.Chip)
                        else Modifier
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (EstiloPlayer.atual != "Capa") ArteEstilizada(cover?.image, state.isPlaying, accent)
                else Crossfade(targetState = cover?.image, animationSpec = tween(300), label = "cover") { img ->
                    if (img != null) {
                        Image(img, "Capa do álbum", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.MusicNote, null, tint = Sp.Dim, modifier = Modifier.size(side / 3))
                        }
                    }
                }
                if (OnlineSettings.videoMode && track?.uri?.scheme == "aurora") {
                    VideoSurface(VideoHost.player, active = !VideoHost.ambientActive, zoom = false, modifier = Modifier.fillMaxSize())
                }
            }
        }

    }
    val controles: @Composable () -> Unit = {
        // Título + curtir
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(state.title ?: "Faixa sem título", color = Color.White, fontSize = if (tv) 34.sp else 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.artist ?: "Artista desconhecido", color = Sp.Dim, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onFavorite, modifier = Modifier.pulso(isFavorite)) {
                Icon(
                    if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (isFavorite) "Remover dos favoritos" else "Favoritar",
                    tint = if (isFavorite) Sp.Green else Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        // Progresso
        Slider(
            value = if (dragging) dragValue else if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
            onValueChange = { dragging = true; dragValue = it },
            onValueChangeFinished = {
                onSeek((dragValue * duration).toLong())
                dragging = false
            },
            enabled = duration > 0,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                disabledThumbColor = Color.White.copy(alpha = 0.3f),
                disabledActiveTrackColor = Color.White.copy(alpha = 0.2f),
                disabledInactiveTrackColor = Color.White.copy(alpha = 0.15f),
            ),
            thumb = { Box(Modifier.size(14.dp).clip(CircleShape).background(Color.White)) },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(if (dragging) (dragValue * duration).toLong() else position), color = Sp.Dim, fontSize = 12.sp)
            Text(formatTime(duration), color = Sp.Dim, fontSize = 12.sp)
        }

        // Controles
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onShuffle, modifier = Modifier.tvFocus()) {
                Icon(Icons.Rounded.Shuffle, "Aleatório", tint = if (state.shuffle) Sp.Green else Color.White)
            }
            IconButton(onClick = onPrevious, modifier = Modifier.size(56.dp).tvFocus().clip(CircleShape).background(Color.White.copy(alpha = .12f))) {
                Icon(Icons.Rounded.SkipPrevious, "Faixa anterior", tint = Color.White, modifier = Modifier.size(40.dp))
            }
            Box(Modifier.size(96.dp, 68.dp).focusRequester(play).tvFocus().clip(RoundedCornerShape(34.dp)).background(Color.White).clickable(onClick = onToggle), contentAlignment = Alignment.Center) {
                TrocaIcone(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (state.isPlaying) "Pausar" else "Tocar", Color.Black, modifier = Modifier.size(40.dp))
            }
            IconButton(onClick = onNext, modifier = Modifier.size(56.dp).tvFocus().clip(CircleShape).background(Color.White.copy(alpha = .12f))) {
                Icon(Icons.Rounded.SkipNext, "Próxima faixa", tint = Color.White, modifier = Modifier.size(40.dp))
            }
            IconButton(onClick = onRepeat, modifier = Modifier.tvFocus()) {
                Icon(
                    if (state.repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    "Repetir",
                    tint = if (state.repeat != Player.REPEAT_MODE_OFF) Sp.Green else Color.White,
                )
            }
        }

        AtalhosPlayer()

        // Rodapé
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Pill("Letras", Icons.Rounded.Subject, onLyrics)
            Pill(if (sleepMinutes != null) "$sleepMinutes min" else "Dormir", Icons.Rounded.Bedtime, onSleep)
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(Sp.Bg).clipToBounds()
            // capa miniatura esticada vira um fundo desfocado, sem custo de blur
            .drawBehind {
                cover?.soft?.let {
                    val lado = maxOf(size.width, size.height).toInt()
                    drawImage(it, dstOffset = IntOffset((size.width.toInt() - lado) / 2, (size.height.toInt() - lado) / 2), dstSize = IntSize(lado, lado))
                }
                drawRect(Brush.verticalGradient(listOf(top.copy(alpha = .55f), Sp.Bg.copy(alpha = .7f), Sp.Bg.copy(alpha = .96f))))
            }
            .pointerInput(Unit) { detectTapGestures { } } // não deixa toques passarem para trás
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = if (tv) 48.dp else 24.dp),
    ) {
        val deitado = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            topo()
            if (deitado) Row(Modifier.weight(1f).fillMaxWidth()) {
                // horizontal e TV: capa de um lado, controles do outro
                capa(Modifier.weight(0.8f).fillMaxHeight())
                Column(
                    Modifier.weight(1f).fillMaxHeight().padding(start = if (tv) 48.dp else 24.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) { controles() }
            } else {
                capa(Modifier.weight(1f).fillMaxWidth())
                controles()
            }
        }
    }
}

@Composable
private fun MenuRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, leadingIcon = { Icon(icon, null) }, onClick = onClick)
}

@Composable
private fun Pill(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

internal fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60)
}

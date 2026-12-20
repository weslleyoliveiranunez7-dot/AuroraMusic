package com.aurora.music.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import com.aurora.music.library.Track
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.playback.PlaybackUiState
import com.aurora.music.ui.glass.GlassButton
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Conteúdo da aba "Início" que vai NA CAMADA DE FUNDO (fonte do blur). Sem vidro.
 * Capa grande + fundo derivado da capa; troca de faixa faz crossfade.
 */
@Composable
fun NowPlayingArt(state: PlaybackUiState, track: Track?) {
    Crossfade(targetState = track, animationSpec = tween(600), label = "nowPlayingCover") { t ->
        CoverLayer(t, state)
    }
}

@Composable
private fun CoverLayer(track: Track?, state: PlaybackUiState) {
    val density = LocalDensity.current
    val screenWidthPx = with(density) { LocalConfiguration.current.screenWidthDp.dp.roundToPx() }
    val cover by rememberCover(track, screenWidthPx.coerceIn(480, 1080))
    val accent = cover?.accent ?: CoverLoader.DEFAULT_ACCENT

    Box(Modifier.fillMaxSize()) {
        // Fundo: miniatura da capa esticada (já fica desfocada) + escurecimento para legibilidade
        val soft = cover?.soft
        if (soft != null) {
            Image(
                bitmap = soft,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Low,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color(0xB307070D), Color(0x8007070D), Color(0xEB07070D)),
                    ),
                ),
            )
        }
        // Brilho na cor da capa
        Box(
            Modifier.fillMaxSize().background(
                Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(with(density) { 180.dp.toPx() }, with(density) { 300.dp.toPx() }),
                    radius = with(density) { 520.dp.toPx() },
                ),
            ),
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 88.dp, bottom = 352.dp, start = 24.dp, end = 24.dp),
        ) {
            val side = minOf(maxWidth, maxHeight - 88.dp).coerceAtLeast(140.dp)
            val shape = RoundedCornerShape(28.dp)
            // Estilo "premium": a capa encolhe levemente quando pausa.
            val scale by animateFloatAsState(
                targetValue = if (state.isPlaying) 1f else 0.9f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessLow),
                label = "coverScale",
            )
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(side)
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .shadow(36.dp, shape, ambientColor = accent, spotColor = accent)
                        .clip(shape)
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF4C1D95), Color(0xFFBE185D), Color(0xFFF59E0B))),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    val img = cover?.image
                    if (img != null) {
                        Image(
                            bitmap = img,
                            contentDescription = "Capa do álbum",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(side / 3))
                    }
                }
                Spacer(Modifier.size(24.dp))
                Text(
                    text = state.title ?: if (state.hasMedia) "Faixa sem título" else "Nada tocando",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = state.artist
                        ?: if (state.hasMedia) "Artista desconhecido" else "Abra a Biblioteca ou toque na pasta",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                track?.album?.takeIf { it.isNotBlank() }?.let { album ->
                    Text(
                        text = album,
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** Progresso + botões de vidro da aba "Início" (camada de cima). */
@Composable
fun NowPlayingControls(
    haze: HazeState,
    state: PlaybackUiState,
    positionProvider: () -> Long,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    isFavorite: Boolean,
    onFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onLyrics: () -> Unit,
) {
    var position by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(state.isPlaying, state.durationMs, state.mediaId, dragging) {
        position = positionProvider()
        while (state.isPlaying && !dragging) {
            delay(500)
            position = positionProvider()
        }
    }

    val duration = state.durationMs
    Column {
        Slider(
            value = if (dragging) dragValue
            else if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
            onValueChange = { dragging = true; dragValue = it },
            onValueChangeFinished = {
                onSeek((dragValue * duration).toLong())
                position = (dragValue * duration).toLong()
                dragging = false
            },
            enabled = duration > 0,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                disabledThumbColor = Color.White.copy(alpha = 0.3f),
                disabledActiveTrackColor = Color.White.copy(alpha = 0.2f),
                disabledInactiveTrackColor = Color.White.copy(alpha = 0.15f),
            ),
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val shown = if (dragging) (dragValue * duration).toLong() else position
            Text(formatTime(shown), color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
            IconButton(onClick = onLyrics, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Subject, contentDescription = "Letras", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Text(formatTime(duration), color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
        }

        Spacer(Modifier.size(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassButton(
                haze, onFavorite,
                if (isFavorite) "Remover dos favoritos" else "Favoritar",
                size = 44.dp,
            ) {
                Icon(
                    if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    null,
                    Modifier.size(22.dp),
                    tint = if (isFavorite) Color(0xFFFF5C8A) else Color.White,
                )
            }
            Spacer(Modifier.width(10.dp))
            GlassButton(haze, onPrevious, "Faixa anterior", size = 52.dp) {
                Icon(Icons.Rounded.SkipPrevious, null, Modifier.size(28.dp))
            }
            Spacer(Modifier.width(10.dp))
            GlassButton(haze, onToggle, if (state.isPlaying) "Pausar" else "Tocar", size = 80.dp, glow = 1.5f) {
                Icon(
                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    null,
                    Modifier.size(42.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            GlassButton(haze, onNext, "Próxima faixa", size = 52.dp) {
                Icon(Icons.Rounded.SkipNext, null, Modifier.size(28.dp))
            }
            Spacer(Modifier.width(10.dp))
            GlassButton(haze, onAddToPlaylist, "Adicionar à playlist", size = 44.dp) {
                Icon(Icons.Rounded.PlaylistAdd, null, Modifier.size(22.dp))
            }
        }
    }
}

@Composable
fun AuroraBackground() {
    val transition = rememberInfiniteTransition(label = "aurora")
    val p by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Reverse),
        label = "auroraPhase",
    )
    Canvas(Modifier.fillMaxSize().background(Color(0xFF07070D))) {
        val w = size.width
        val h = size.height
        fun blob(color: Color, cx: Float, cy: Float, r: Float) {
            drawCircle(
                brush = Brush.radialGradient(listOf(color, Color.Transparent), center = Offset(cx, cy), radius = r),
                radius = r,
                center = Offset(cx, cy),
            )
        }
        blob(Color(0xFF7C3AED).copy(alpha = 0.55f), w * (0.2f + 0.4f * p), h * (0.25f + 0.10f * p), w * 0.9f)
        blob(Color(0xFF06B6D4).copy(alpha = 0.40f), w * (0.9f - 0.5f * p), h * 0.55f, w * 0.8f)
        blob(Color(0xFFEC4899).copy(alpha = 0.40f), w * (0.3f + 0.3f * p), h * (0.9f - 0.2f * p), w * 0.85f)
    }
}

internal fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60)
}

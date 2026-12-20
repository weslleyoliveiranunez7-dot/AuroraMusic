package com.aurora.music.ui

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

/** Conteúdo da aba "Início" que vai NA CAMADA DE FUNDO (fonte do blur). Sem vidro. */
@Composable
fun NowPlayingArt(state: PlaybackUiState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 88.dp, bottom = 330.dp, start = 32.dp, end = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CoverPlaceholder()
        Spacer(Modifier.size(24.dp))
        Text(
            text = state.title ?: if (state.hasMedia) "Faixa sem título" else "Nada tocando",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = state.artist
                ?: if (state.hasMedia) "Artista desconhecido" else "Abra a Biblioteca ou toque na pasta",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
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
        ) {
            val shown = if (dragging) (dragValue * duration).toLong() else position
            Text(formatTime(shown), color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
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

@Composable
private fun CoverPlaceholder() {
    Box(
        modifier = Modifier
            .size(260.dp)
            .shadow(32.dp, RoundedCornerShape(36.dp), ambientColor = Color(0xFF7C3AED), spotColor = Color(0xFFEC4899))
            .clip(RoundedCornerShape(36.dp))
            .background(
                Brush.linearGradient(listOf(Color(0xFF4C1D95), Color(0xFFBE185D), Color(0xFFF59E0B))),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(96.dp))
    }
}

internal fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60)
}

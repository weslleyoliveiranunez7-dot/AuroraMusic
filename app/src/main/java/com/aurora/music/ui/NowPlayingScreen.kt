package com.aurora.music.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.playback.PlaybackUiState
import com.aurora.music.ui.glass.GlassBar
import com.aurora.music.ui.glass.GlassButton
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import java.util.Locale

private data class NavTab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    NavTab("Início", Icons.Rounded.Home),
    NavTab("Biblioteca", Icons.Rounded.LibraryMusic),
    NavTab("Buscar", Icons.Rounded.Search),
    NavTab("Playlists", Icons.Rounded.QueueMusic),
    NavTab("Perfil", Icons.Rounded.Person),
)

@Composable
fun NowPlayingScreen(
    state: PlaybackUiState,
    positionProvider: () -> Long,
    onAddMusic: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val haze = rememberHazeState()

    var position by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    var selectedTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(state.isPlaying, state.durationMs, dragging) {
        position = positionProvider()
        while (state.isPlaying && !dragging) {
            delay(500)
            position = positionProvider()
        }
    }

    Box(Modifier.fillMaxSize()) {
        // CAMADA 1 — fonte do blur: fundo + capa + textos. Sem vidro aqui.
        Box(Modifier.fillMaxSize().hazeSource(haze)) {
            AuroraBackground()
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
                    text = state.artist ?: if (state.hasMedia) "Artista desconhecido" else "Toque em  ▸ pasta para adicionar músicas",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassBar(haze, modifier = Modifier.weight(1f).height(56.dp)) {
                    Text(
                        text = "Tocando agora",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                GlassButton(haze, onAddMusic, "Adicionar músicas", size = 56.dp) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                }
            }

            Spacer(Modifier.weight(1f))

            // Progresso (fino, sem vidro)
            val duration = state.durationMs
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
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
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
                GlassButton(haze, onPrevious, "Faixa anterior", size = 60.dp) {
                    Icon(Icons.Rounded.SkipPrevious, null, Modifier.size(30.dp))
                }
                Spacer(Modifier.width(20.dp))
                GlassButton(haze, onToggle, if (state.isPlaying) "Pausar" else "Tocar", size = 84.dp, glow = 1.5f) {
                    Icon(
                        if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        null,
                        Modifier.size(44.dp),
                    )
                }
                Spacer(Modifier.width(20.dp))
                GlassButton(haze, onNext, "Próxima faixa", size = 60.dp) {
                    Icon(Icons.Rounded.SkipNext, null, Modifier.size(30.dp))
                }
            }

            Spacer(Modifier.size(20.dp))

            GlassBar(haze, modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { index, tab ->
                    val selected = index == selectedTab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (selected) Color.White.copy(alpha = 0.18f) else Color.Transparent)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { selectedTab = index }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            tab.icon,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = if (selected) 1f else 0.65f),
                            modifier = Modifier.size(24.dp),
                        )
                        Text(
                            tab.label,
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
private fun AuroraBackground() {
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

private fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60)
}

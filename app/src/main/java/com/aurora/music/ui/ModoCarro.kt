package com.aurora.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aurora.music.library.Track
import com.aurora.music.playback.PlaybackUiState

/** Tela para usar no carro: poucos botões, bem grandes, e a tela não apaga. */
@Composable
fun ModoCarro(
    track: Track?, state: PlaybackUiState, onToggle: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit,
    onVoice: (String) -> Unit, onClose: () -> Unit,
) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        val view = LocalView.current
        DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
        Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Modo carro", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                VoiceButton(onVoice)
                IconButton(onClose, Modifier.size(64.dp)) { Icon(Icons.Rounded.Close, "Sair", tint = Color.White, modifier = Modifier.size(36.dp)) }
            }
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                val tela = androidx.compose.ui.platform.LocalConfiguration.current
                if (tela.screenHeightDp > tela.screenWidthDp && track != null) {
                    TrackArtwork(track, 220.dp, 24.dp)
                    Spacer(Modifier.height(24.dp))
                }
                Text(track?.title ?: state.title ?: "Nada tocando", color = Color.White, fontSize = 34.sp, lineHeight = 40.sp,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(track?.artist ?: state.artist.orEmpty(), color = Color(0xFFBBBBBB), fontSize = 22.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 12.dp))
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Grande(Icons.Rounded.SkipPrevious, "Anterior", 88.dp, Color(0xFF222222), onPrevious)
                Grande(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Tocar ou pausar", 112.dp, Color(0xFFE50914), onToggle)
                Grande(Icons.Rounded.SkipNext, "Próxima", 88.dp, Color(0xFF222222), onNext)
            }
        }
    }
}

@Composable
private fun Grande(icone: ImageVector, nome: String, tamanho: Dp, cor: Color, onClick: () -> Unit) {
    Box(Modifier.size(tamanho).clip(CircleShape).background(cor).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icone, nome, tint = Color.White, modifier = Modifier.size(tamanho / 2))
    }
}

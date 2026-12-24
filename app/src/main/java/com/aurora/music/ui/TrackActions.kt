package com.aurora.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.data.PlayRow
import com.aurora.music.library.Track
import com.aurora.music.ui.theme.Sp
import java.util.Calendar

/** Menu de ações da faixa (toque longo na lista). */
@Composable
fun TrackActionsDialog(
    track: Track,
    isFavorite: Boolean,
    onPlayNext: () -> Unit,
    onAddQueue: () -> Unit,
    onAddPlaylist: () -> Unit,
    onFavorite: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    var info by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { com.aurora.music.ui.Escurecer(); Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 18.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ActionRow(Icons.Rounded.SkipNext, "Tocar a seguir") { onPlayNext(); onDismiss() }
                ActionRow(Icons.Rounded.QueueMusic, "Adicionar à fila") { onAddQueue(); onDismiss() }
                ActionRow(Icons.Rounded.PlaylistAdd, "Adicionar à playlist") { onAddPlaylist() }
                ActionRow(
                    if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (isFavorite) "Remover dos favoritos" else "Favoritar",
                ) { onFavorite(); onDismiss() }
                ActionRow(Icons.Rounded.Share, "Compartilhar") { onShare(); onDismiss() }
                ActionRow(Icons.Rounded.Info, "Informações") { info = true }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
    if (info) {
        AlertDialog(
            onDismissRequest = { info = false },
            title = { com.aurora.music.ui.Escurecer(); Text("Informações") },
            text = {
                Column {
                    InfoLine("Título", track.title)
                    InfoLine("Artista", track.artist ?: "Desconhecido")
                    InfoLine("Álbum", track.album ?: "Desconhecido")
                    track.genre?.let { InfoLine("Gênero", it) }
                    InfoLine("Duração", formatTime(track.durationMs))
                    InfoLine("Letra", if (track.lrcUri != null) "Sincronizada (.lrc) na pasta" else "Não encontrada na pasta")
                }
            },
            confirmButton = { TextButton(onClick = { info = false }) { Text("OK") } },
        )
    }
}

@Composable
private fun ActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, color = Color.White, fontSize = 16.sp)
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, color = Sp.Dim, fontSize = 12.sp)
        Text(value, color = Color.White, fontSize = 15.sp)
    }
}

/** Estatísticas de audição, calculadas do histórico (nada novo é salvo). */
@Composable
fun StatsDialog(plays: List<PlayRow>, trackById: Map<Long, Track>, onDismiss: () -> Unit) {
    val s = remember(plays, trackById) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val today = cal.timeInMillis
        val week = today - 6L * 24 * 3600 * 1000
        val minutes = plays.sumOf { trackById[it.trackId]?.durationMs ?: 0L } / 60_000L
        val topTracks = plays.groupingBy { it.trackId }.eachCount().entries
            .sortedByDescending { it.value }.take(5)
            .mapNotNull { e -> trackById[e.key]?.let { it.title to e.value } }
        val topArtists = plays.mapNotNull { trackById[it.trackId]?.artist }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(5)
            .map { it.key to it.value }
        Stats(
            total = plays.size,
            today = plays.count { it.playedAt >= today },
            week = plays.count { it.playedAt >= week },
            unique = plays.map { it.trackId }.distinct().size,
            hours = minutes / 60,
            mins = minutes % 60,
            topTracks = topTracks,
            topArtists = topArtists,
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { com.aurora.music.ui.Escurecer(); Text("Suas estatísticas") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (s.total == 0) {
                    Text("Ainda não há histórico. Ouça algumas músicas e volte aqui.", color = Sp.Dim)
                } else {
                    StatLine("Reproduções", "${s.total}")
                    StatLine("Hoje", "${s.today}")
                    StatLine("Últimos 7 dias", "${s.week}")
                    StatLine("Músicas diferentes", "${s.unique}")
                    StatLine("Tempo ouvido (estimado)", "${s.hours} h ${s.mins} min")
                    Spacer(Modifier.padding(top = 10.dp))
                    Text("Mais ouvidas", fontWeight = FontWeight.SemiBold)
                    s.topTracks.forEachIndexed { i, (t, n) -> StatLine("${i + 1}. $t", "$n×") }
                    Spacer(Modifier.padding(top = 10.dp))
                    Text("Artistas favoritos", fontWeight = FontWeight.SemiBold)
                    s.topArtists.forEachIndexed { i, (a, n) -> StatLine("${i + 1}. $a", "$n×") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}

private data class Stats(
    val total: Int, val today: Int, val week: Int, val unique: Int, val hours: Long, val mins: Long,
    val topTracks: List<Pair<String, Int>>, val topArtists: List<Pair<String, Int>>,
)

@Composable
private fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(value, color = Sp.Green, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

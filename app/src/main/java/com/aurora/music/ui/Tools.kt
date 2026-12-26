package com.aurora.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.playback.ExtraSettings
import com.aurora.music.playback.PlaybackController
import com.aurora.music.ui.theme.Sp

/** Fila de reprodução: toque toca, setas reordenam, X remove. */
@Composable
fun QueueDialog(onDismiss: () -> Unit) {
    val ctl = PlaybackController.instance
    if (ctl == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            text = { Text("O player ainda não está conectado.") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
        )
        return
    }
    val tick by ctl.queueTick.collectAsState()
    val q = remember(tick) { ctl.queue() }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        val cur = q.indexOfFirst { it.current }
        if (cur > 0) listState.scrollToItem(cur)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { com.aurora.music.ui.Escurecer(); Text("Fila (${q.size})") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { ctl.shuffleUpcoming() }) { Text("Embaralhar próximas", fontSize = 12.sp) }
                    TextButton(onClick = { ctl.clearUpcoming() }) { Text("Limpar próximas", fontSize = 12.sp) }
                }
                if (q.isEmpty()) {
                    Text("A fila está vazia.", color = Sp.Dim)
                } else {
                    LazyColumn(state = listState, modifier = Modifier.heightIn(max = 380.dp)) {
                        itemsIndexed(q) { i, e ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).clickable { ctl.playIndex(e.index) }.padding(vertical = 6.dp)) {
                                    Text(
                                        e.title, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        color = if (e.current) Sp.Green else Color.White,
                                        fontWeight = if (e.current) FontWeight.Bold else FontWeight.Normal,
                                    )
                                    Text(e.artist ?: "Artista desconhecido", fontSize = 11.sp, color = Sp.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { if (i > 0) ctl.moveItem(i, i - 1) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, "Subir", tint = Sp.Dim, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { if (i < q.lastIndex) ctl.moveItem(i, i + 1) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, "Descer", tint = Sp.Dim, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { ctl.removeItem(i) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Close, "Remover", tint = Sp.Dim, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}

/** Velocidade, tom, pausar ao fim da faixa, repetição A–B e pular 10 s. */
@Composable
fun PlaybackToolsDialog(onDismiss: () -> Unit) {
    val ctl = PlaybackController.instance
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { com.aurora.music.ui.Escurecer(); Text("Ferramentas de reprodução") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Velocidade: ${"%.2f".format(ExtraSettings.speed)}x", fontWeight = FontWeight.SemiBold)
                Slider(value = ExtraSettings.speed, onValueChange = { ExtraSettings.setSpeed(it) }, valueRange = 0.5f..2f)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { v ->
                        ToolChip("${v}x", ExtraSettings.speed == v) { ExtraSettings.setSpeed(v) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Tom: ${"%.2f".format(ExtraSettings.pitch)}", fontWeight = FontWeight.SemiBold)
                Slider(value = ExtraSettings.pitch, onValueChange = { ExtraSettings.setPitch(it) }, valueRange = 0.7f..1.3f)
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Pausar ao fim de cada faixa", modifier = Modifier.weight(1f))
                    Switch(checked = ExtraSettings.pauseAtEnd, onCheckedChange = { ExtraSettings.setPauseAtEnd(it) })
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Ao acabar a fila, tocar parecidas", modifier = Modifier.weight(1f))
                    Switch(checked = ExtraSettings.continuar, onCheckedChange = { ExtraSettings.setContinuar(it) })
                }
                Spacer(Modifier.height(8.dp))
                Text("Repetir trecho (A–B)", fontWeight = FontWeight.SemiBold)
                val a = ExtraSettings.loopA
                val b = ExtraSettings.loopB
                if (a >= 0) {
                    Text(
                        "A: ${formatTime(a)}" + if (b > a) "  •  B: ${formatTime(b)}" else "  •  marque o B",
                        color = Sp.Dim, fontSize = 12.sp,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToolChip("Marcar A", false) { ctl?.let { ExtraSettings.setLoopA(it.positionMs()); ExtraSettings.setLoopB(-1L) } }
                    ToolChip("Marcar B", false) {
                        ctl?.let { c -> if (ExtraSettings.loopA >= 0 && c.positionMs() > ExtraSettings.loopA) ExtraSettings.setLoopB(c.positionMs()) }
                    }
                    ToolChip("Limpar", false) { ExtraSettings.clearLoop() }
                }
                Spacer(Modifier.height(10.dp))
                Text("Pular", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToolChip("−10 s", false) { ctl?.skipBy(-10_000L) }
                    ToolChip("+10 s", false) { ctl?.skipBy(10_000L) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
        dismissButton = { TextButton(onClick = { ExtraSettings.resetPlayback() }) { Text("Restaurar padrão") } },
    )
}

@Composable
private fun ToolChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (selected) Color.White else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(label, color = if (selected) Color.Black else Color.White, fontSize = 13.sp, maxLines = 1)
    }
}

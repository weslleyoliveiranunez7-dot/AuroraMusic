package com.aurora.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.aurora.music.iptv.*

private val ESPORTE = Regex("sport|esporte|futebol|espn|premiere|combate|ufc|nba|nfl|band ?sports|caze", RegexOption.IGNORE_CASE)

/** Canais de esporte da lista IPTV em até 4 telas; o som é da tela escolhida. */
@Composable
internal fun EsportesMultiview(onClose: () -> Unit) {
    val context = LocalContext.current
    remember { IptvStore.init(context) }
    val maximo = if (com.aurora.music.Leve.on) 2 else 4
    var telas by remember { mutableStateOf(listOf<IptvItem>()) }
    var som by remember { mutableStateOf("") }
    val canais by produceState<List<IptvItem>?>(null) {
        value = if (!IptvStore.profile.ready) emptyList() else runCatching { IptvStore.load(Kind.LIVE) }.getOrDefault(emptyList())
            .filter { it.url != null && (ESPORTE.containsMatchIn(it.name) || ESPORTE.containsMatchIn(it.category)) }
    }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClose, Modifier.tvFocus()) { Text("‹ Voltar", color = Color.White) }
                Text("Esportes: até $maximo telas", color = Color.White)
            }
            telas.chunked(2).forEach { linha ->
                Row(Modifier.fillMaxWidth()) {
                    linha.forEach { c ->
                        key(c.id) {
                            Box(Modifier.weight(1f).aspectRatio(16f / 9f).border(2.dp, if (som == c.id) Color.White else Color.Black)) {
                                Tela(c.url!!, som == c.id)
                                // camada por cima: toque ou OK do controle passa o som
                                Box(Modifier.matchParentSize().tvFocus(4).clickable { som = c.id })
                            }
                        }
                    }
                    if (linha.size == 1 && telas.size > 1) Spacer(Modifier.weight(1f))
                }
            }
            val lista = canais
            if (lista == null) Text("Carregando canais…", color = Color.Gray, modifier = Modifier.padding(16.dp))
            else if (lista.isEmpty()) Text("Nenhum canal de esporte. Confira sua lista em Vídeos > Filmes e TV > IPTV.", color = Color.Gray, modifier = Modifier.padding(16.dp))
            else LazyColumn(Modifier.weight(1f)) {
                items(lista) { c ->
                    val aberto = telas.any { it.id == c.id }
                    Text((if (aberto) "✓ " else "+ ") + c.name, color = Color.White, modifier = Modifier.fillMaxWidth().tvFocus(8).clickable {
                        if (aberto) telas = telas.filter { it.id != c.id }
                        else if (telas.size < maximo) { telas = telas + c; som = c.id }
                        if (telas.none { it.id == som }) som = telas.firstOrNull()?.id.orEmpty()
                    }.padding(16.dp))
                }
            }
        }
    }
}

@Composable
private fun Tela(url: String, comSom: Boolean) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            // telas pequenas não precisam de alta resolução
            trackSelectionParameters = trackSelectionParameters.buildUpon().setMaxVideoSize(1280, 720).build()
            setMediaItem(MediaItem.fromUri(url)); prepare(); playWhenReady = true
        }
    }
    SideEffect { player.volume = if (comSom) 1f else 0f }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(factory = { PlayerView(it).apply { useController = false; isFocusable = false; this.player = player } }, modifier = Modifier.fillMaxSize())
}

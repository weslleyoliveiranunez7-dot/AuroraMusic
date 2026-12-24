@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.aurora.music.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.aurora.music.online.VideoHost
import com.aurora.music.ui.addons.*
import kotlinx.coroutines.delay

/** Canal próprio: sorteia filmes e episódios salvos e toca um atrás do outro. */
@Composable
fun Canal24(onClose: () -> Unit) {
    val context = LocalContext.current
    remember { Profiles.init(context); AddonStore.init(context); LibraryStore.init(context) }
    val http = remember { DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true) }
    val player = remember {
        ExoPlayer.Builder(context).setMediaSourceFactory(DefaultMediaSourceFactory(http)).build().also { com.aurora.music.Economia.limit(it) }
    }
    var turn by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("Montando seu canal…") }
    val order = remember { LibraryStore.saved.shuffled() }
    BackHandler(onBack = onClose)
    DisposableEffect(Unit) {
        VideoHost.player?.pause()
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_ENDED) turn++ }
            override fun onPlayerError(error: PlaybackException) { turn++ }
        }
        player.addListener(listener)
        onDispose { player.release() }
    }
    LaunchedEffect(turn) {
        player.stop()
        if (order.isEmpty()) { title = "Salve filmes e séries na biblioteca para montar o canal."; return@LaunchedEffect }
        // tenta no máximo uma volta inteira, para não ficar girando sem fonte de vídeo
        for (i in order.indices) {
            val m = order[(turn + i) % order.size]
            val episode = if (m.type == "series") runCatching { AddonStore.info(m) }.getOrNull()?.episodes?.filter { it.season > 0 }?.randomOrNull() else null
            val stream = runCatching { AddonStore.streams(m.type, episode?.id ?: m.id).firstOrNull() }.getOrNull()
            if (stream != null) {
                title = m.name + (episode?.let { " · T${it.season}E${it.number}" } ?: "")
                http.setDefaultRequestProperties(stream.headers)
                player.setMediaItem(MediaItem.fromUri(stream.url))
                player.prepare()
                player.play()
                return@LaunchedEffect
            }
            delay(300)
        }
        title = "Nenhuma fonte de vídeo encontrada. Instale um addon de fontes."
    }
    Box(Modifier.fillMaxSize().background(Color.Black).clickable(enabled = false) {}) {
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { PlayerView(it).apply { keepScreenOn = true; this.player = player } })
        Row(Modifier.align(Alignment.TopStart).statusBarsPadding().background(Color.Black.copy(alpha = .6f)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Seu canal: $title", color = Color.White, modifier = Modifier.weight(1f, fill = false))
            TextButton(modifier = Modifier.tvFocus(), onClick = { turn++ }) { Text("Próximo") }
            TextButton(modifier = Modifier.tvFocus(), onClick = onClose) { Text("✕") }
        }
    }
}

package com.aurora.music.ui.addons

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.aurora.music.online.VideoHost
import androidx.media3.exoplayer.DefaultLoadControl
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class PlayRequest(
    val meta: Meta, val videoId: String, val title: String, val stream: Stream, val subs: List<Sub>,
    val next: List<Ep> = emptyList(), // episódios seguintes
    val track: Boolean = true, // false: não entra em continuar assistindo nem no Trakt (servidores)
)

/** Pedido em andamento; o AuroraApp desenha o player por cima de tudo. */
object Playing {
    var request by mutableStateOf<PlayRequest?>(null)
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

@Composable
fun AddonPlayer(req: PlayRequest, onClose: () -> Unit) {
    val context = LocalContext.current
    var error by remember(req) { mutableStateOf(false) }
    var position by remember(req) { mutableLongStateOf(0L) }
    var ended by remember(req) { mutableStateOf(false) }
    var loadingNext by remember(req) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val player = remember(req) {
        val http = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setDefaultRequestProperties(req.stream.headers)
        val buffer = DefaultLoadControl.Builder().apply {
            if (AddonStore.bigBuffer) setBufferDurationsMs(60_000, 180_000, 2_500, 5_000)
        }.build()
        ExoPlayer.Builder(context).setMediaSourceFactory(DefaultMediaSourceFactory(androidx.media3.datasource.DefaultDataSource.Factory(context, http))).setLoadControl(buffer).build().apply {
            val audio = when (AddonStore.audio) { "pt" -> "pt"; "en" -> "en"; else -> null }
            if (audio != null) trackSelectionParameters = trackSelectionParameters.buildUpon().setPreferredAudioLanguage(audio).build()
            setPlaybackSpeed(AddonStore.speed)
            val wanted = AddonStore.subtitleCodes()
            val main = req.subs.firstOrNull { it.lang.lowercase() in wanted }
            val subs = req.subs.filter { it.lang.lowercase() in wanted }.take(8).map { s ->
                val path = s.url.substringBefore('?').lowercase()
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(s.url))
                    .setMimeType(if (path.endsWith(".vtt")) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP)
                    .setLanguage(s.lang)
                    .setSelectionFlags(if (s == main) C.SELECTION_FLAG_DEFAULT else 0)
                    .build()
            }
            setMediaItem(MediaItem.Builder().setUri(req.stream.url).setSubtitleConfigurations(subs).build())
            seekTo(LibraryStore.position(req.videoId))
            prepare()
            play()
        }
    }
    fun save() { if (req.track) LibraryStore.progress(Progress(req.meta, req.videoId, req.title, player.currentPosition, player.duration)) }

    // abre o episódio seguinte, de preferência pela mesma fonte (mesmo addon)
    fun playNext() {
        val ep = req.next.firstOrNull() ?: return
        if (loadingNext) return
        loadingNext = true
        scope.launch {
            val found = AddonStore.streams(req.meta.type, ep.id)
            val addon = req.stream.label.substringBefore('\n')
            val stream = found.firstOrNull { it.label.substringBefore('\n') == addon } ?: found.firstOrNull()
            if (stream == null) { onClose(); return@launch }
            val subs = if (AddonStore.subtitle == "off") emptyList()
            else withTimeoutOrNull(6_000) { AddonStore.subtitles(req.meta.type, ep.id) }.orEmpty()
            Playing.request = PlayRequest(req.meta, ep.id, "${req.meta.name} T${ep.season}E${ep.number}", stream, subs, req.next.drop(1))
        }
    }

    DisposableEffect(player) {
        VideoHost.player?.pause()
        val listener = object : Player.Listener {
            override fun onPlayerError(e: PlaybackException) { error = true }
            override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_ENDED) ended = true }
        }
        player.addListener(listener)
        val act = context.activity()
        val old = act?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        act?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            save()
            player.release()
            act?.requestedOrientation = old
            act?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    LaunchedEffect(player) {
        var ticks = 0
        while (true) {
            delay(1_000)
            position = player.currentPosition
            if (++ticks % 5 == 0) save()
        }
    }
    LaunchedEffect(ended) { if (ended && AddonStore.autoNext) playNext() }
    BackHandler(onBack = onClose)

    Box(Modifier.fillMaxSize().background(Color.Black).clickable(enabled = false) {}) {
        AndroidView(
            factory = { PlayerView(it).apply { setShowSubtitleButton(true) } },
            update = { it.player = player },
            modifier = Modifier.fillMaxSize(),
        )
        TextButton(onClick = onClose, modifier = Modifier.align(Alignment.TopStart)) { Text("‹ Voltar", color = Color.White) }
        Row(Modifier.align(Alignment.TopEnd)) {
            TextButton(onClick = { player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0)) }) { Text("−10s", color = Color.White) }
            TextButton(onClick = { player.seekTo(player.currentPosition + 10_000) }) { Text("+10s", color = Color.White) }
            // salto fixo: não há detecção da abertura
            if (req.next.isNotEmpty() || req.meta.type == "series") {
                if (position < 300_000) TextButton(onClick = { player.seekTo(player.currentPosition + 85_000) }) { Text("Pular abertura", color = Color.White) }
            }
            TextButton(onClick = {
                val v = when (AddonStore.speed) { 1f -> 1.25f; 1.25f -> 1.5f; 1.5f -> 2f; else -> 1f }
                AddonStore.chooseSpeed(v)
                player.setPlaybackSpeed(v)
            }) { Text("${AddonStore.speed}x", color = Color.White) }
            val nearEnd = player.duration > 0 && position > player.duration * 90 / 100
            if (req.next.isNotEmpty() && (nearEnd || ended)) {
                TextButton(onClick = { playNext() }) { Text(if (loadingNext) "Abrindo…" else "Próximo episódio ›", color = Color.White) }
            }
        }
        if (error) Text("Essa fonte não tocou. Volte e escolha outra.", color = Color.White, modifier = Modifier.align(Alignment.Center))
    }
}

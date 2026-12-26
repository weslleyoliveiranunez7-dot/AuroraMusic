package com.aurora.music.ui.addons

import android.app.Activity
import android.view.GestureDetector
import android.view.MotionEvent
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.ui.AspectRatioFrameLayout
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.font.FontWeight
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
    val start: Long? = null, // nulo: continua de onde parou
    val auto: Int = 0, // episódios seguidos sem ninguém tocar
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
    remember { com.aurora.music.ui.Gostos.init(context); com.aurora.music.ui.Aberturas.init(context) }
    // a vinheta do ursinho é só para filmes
    var intro by remember(req) { mutableStateOf(req.meta.type == "movie" && com.aurora.music.ui.Gostos.vinheta && com.aurora.music.ui.Sala.codigo.isEmpty()) }
    var locked by remember { mutableStateOf(false) }
    var resize by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var sleep by remember { mutableIntStateOf(0) } // minutos; 0 = desligado
    val parado = AddonStore.perguntar > 0 && req.auto >= AddonStore.perguntar
    var stillThere by remember(req) { mutableStateOf(parado) }
    val player = remember(req) {
        val http = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setDefaultRequestProperties(req.stream.headers)
        val buffer = DefaultLoadControl.Builder().apply {
            if (com.aurora.music.Leve.on) {
                setBufferDurationsMs(15_000, 30_000, 2_500, 5_000)
                setTargetBufferBytes(24 * 1024 * 1024) // teto de memória em aparelho fraco
            }
            else if (AddonStore.bigBuffer) setBufferDurationsMs(60_000, 180_000, 2_500, 5_000)
        }.build()
        ExoPlayer.Builder(context, androidx.media3.exoplayer.DefaultRenderersFactory(context).setEnableDecoderFallback(true).setExtensionRendererMode(androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON))
            // M2TS/TS: também lê as faixas DTS de Blu-ray
            .setMediaSourceFactory(DefaultMediaSourceFactory(androidx.media3.datasource.DefaultDataSource.Factory(context, http), androidx.media3.extractor.DefaultExtractorsFactory().setTsExtractorFlags(androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS)))
            .setAudioAttributes(androidx.media3.common.AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            .setHandleAudioBecomingNoisy(true).setLoadControl(buffer).build().apply {
            com.aurora.music.Economia.limit(this)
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
            seekTo(req.start ?: LibraryStore.position(req.videoId))
            prepare()
            // fica carregando enquanto a vinheta passa; só começa depois
            playWhenReady = !(req.meta.type == "movie" && com.aurora.music.ui.Gostos.vinheta && com.aurora.music.ui.Sala.codigo.isEmpty()) && !parado
        }
    }
    fun save() { if (req.track) LibraryStore.progress(Progress(req.meta, req.videoId, req.title, player.currentPosition, player.duration)) }

    // abre o episódio seguinte, de preferência pela mesma fonte (mesmo addon)
    fun playNext(auto: Boolean = false, indice: Int = 0) {
        val ep = req.next.getOrNull(indice) ?: return
        if (loadingNext) return
        loadingNext = true
        scope.launch {
            val found = AddonStore.streams(req.meta.type, ep.id)
            val addon = req.stream.label.substringBefore('\n')
            val stream = found.firstOrNull { it.label.substringBefore('\n') == addon } ?: found.firstOrNull()
            if (stream == null) { onClose(); return@launch }
            val subs = if (AddonStore.subtitle == "off") emptyList()
            else withTimeoutOrNull(6_000) { AddonStore.subtitles(req.meta.type, ep.id) }.orEmpty()
            Playing.request = PlayRequest(req.meta, ep.id, "${req.meta.name} T${ep.season}E${ep.number}", stream, subs, req.next.drop(indice + 1), auto = if (auto) req.auto + 1 else 0)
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
    var episodios by remember(req) { mutableStateOf(false) }
    // contagem antes do próximo, com chance de cancelar
    var cancelado by remember(req) { mutableStateOf(false) }
    val contando = ended && AddonStore.autoNext && req.next.isNotEmpty() && !cancelado && !loadingNext
    val contagem = remember(req) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(contando) {
        if (contando) {
            contagem.snapTo(0f)
            contagem.animateTo(1f, androidx.compose.animation.core.tween(AddonStore.espera * 1_000, easing = androidx.compose.animation.core.LinearEasing))
            playNext(auto = true)
        }
    }
    LaunchedEffect(sleep, player) { if (sleep > 0) { delay(sleep * 60_000L); player.pause(); sleep = 0 } }
    BackHandler(onBack = onClose)
    com.aurora.music.ui.JanelinhaEfeito(player)
    com.aurora.music.ui.ContarHistorico(player, req.meta)
    DisposableEffect(player) {
        com.aurora.music.ui.Sala.meta = req.meta
        com.aurora.music.ui.Sala.videoId = req.videoId
        com.aurora.music.ui.Sala.titulo = req.title
        com.aurora.music.ui.Sala.player = player
        onDispose { if (com.aurora.music.ui.Sala.player === player) com.aurora.music.ui.Sala.player = null }
    }
    val small = com.aurora.music.ui.Janelinha.ativa

    Box(Modifier.fillMaxSize().background(Color.Black).clickable(enabled = false) {}) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    setShowSubtitleButton(true)
                    // legenda limpa: branca, contorno preto, sem caixa atrás
                    subtitleView?.apply {
                        setApplyEmbeddedStyles(false)
                        setStyle(androidx.media3.ui.CaptionStyleCompat(
                            android.graphics.Color.WHITE, android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT,
                            androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_OUTLINE, android.graphics.Color.BLACK, android.graphics.Typeface.DEFAULT_BOLD,
                        ))
                        setFractionalTextSize(0.05f)
                    }
                    // toque duplo nas laterais volta ou avança 10 s
                    val view = this
                    val gestures = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
                        override fun onDown(e: MotionEvent) = true
                        override fun onSingleTapConfirmed(e: MotionEvent): Boolean { view.performClick(); return true }
                        override fun onDoubleTap(e: MotionEvent): Boolean {
                            val p = view.player ?: return false
                            p.seekTo((p.currentPosition + if (e.x < view.width / 2) -10_000 else 10_000).coerceAtLeast(0))
                            return true
                        }
                    })
                    setOnTouchListener { _, e -> gestures.onTouchEvent(e) }
                }
            },
            update = { it.player = player; it.resizeMode = resize; it.useController = !locked && !small },
            modifier = Modifier.fillMaxSize(),
        )
        if (small) Unit // na janelinha, só o vídeo
        else if (locked) {
            // tela travada: engole os toques; só o botão destrava
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } })
            TextButton(onClick = { locked = false }, modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp).background(Color.Black.copy(alpha = .6f))) {
                Text("🔒 Destravar", color = Color.White)
            }
        } else {
            Row(Modifier.align(Alignment.TopStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .7f), Color.Transparent))), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClose) { Text("‹ Voltar", color = Color.White) }
                Text(req.title, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Row(Modifier.weight(3f, fill = false).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                                com.aurora.music.ui.CastButton(req.stream.url, req.title, { player.pause() }, { player.currentPosition }, headers = req.stream.headers)
                    if (req.next.isNotEmpty()) TextButton(onClick = { episodios = true }) { Text("Episódios", color = Color.White) }
                    TextButton(onClick = { player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0)) }) { Text("−10s", color = Color.White) }
                    TextButton(onClick = { player.seekTo(player.currentPosition + 10_000) }) { Text("+10s", color = Color.White) }
                    TextButton(onClick = {
                        val v = when (AddonStore.speed) { 1f -> 1.25f; 1.25f -> 1.5f; 1.5f -> 2f; else -> 1f }
                        AddonStore.chooseSpeed(v)
                        player.setPlaybackSpeed(v)
                    }) { Text("${AddonStore.speed}x", color = Color.White) }
                    TextButton(onClick = {
                        resize = when (resize) {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    }) { Text(when (resize) { AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Tela: zoom"; AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Tela: esticar"; else -> "Tela: ajustar" }, color = Color.White) }
                    TextButton(onClick = { sleep = when (sleep) { 0 -> 15; 15 -> 30; 30 -> 60; else -> 0 } }) { Text(if (sleep == 0) "Dormir" else "Dormir: ${sleep} min", color = Color.White) }
                    com.aurora.music.ui.MarcarAbertura(player, com.aurora.music.ui.Aberturas.chave(req.videoId))
                    TextButton(onClick = { com.aurora.music.ui.Janelinha.atividade(context)?.let { com.aurora.music.ui.Janelinha.entrar(it) } }) { Text("Janelinha", color = Color.White) }
                    TextButton(onClick = { com.aurora.music.ui.Sala.dialogo = true }) { Text("👥 Junto", color = Color.White) }
                    TextButton(onClick = { locked = true }) { Text("Travar", color = Color.White) }
                }
            }
            val isSeries = req.next.isNotEmpty() || req.meta.type == "series"
            val nearEnd = player.duration > 0 && position > player.duration * 95 / 100
            Row(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 84.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!intro) com.aurora.music.ui.PularTrechos(
                    player, req.videoId, com.aurora.music.ui.Aberturas.chave(req.videoId), isSeries,
                    proximo = if (req.next.isNotEmpty()) ({ playNext() }) else null,
                )
                if (req.next.isNotEmpty() && (nearEnd || ended)) {
                    if (contando) Button(onClick = { cancelado = true }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xCC333333), contentColor = Color.White)) {
                        Text("Cancelar")
                    }
                    // o botão branco enche enquanto conta
                    Box(
                        Modifier.clip(RoundedCornerShape(4.dp)).background(if (contando) Color(0xFF8C8C8C) else Color.White)
                            .drawBehind { if (contando) drawRect(Color.White, size = size.copy(width = size.width * contagem.value)) }
                            .clickable { playNext() }.padding(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        Text(if (loadingNext) "Abrindo…" else "▶ Próximo episódio", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (!small && !locked && !intro && (nearEnd(player.duration, position) || ended)) EmSeguida(req, Modifier.align(Alignment.TopEnd).padding(top = 72.dp, end = 16.dp), { playNext() }, onClose)
        if (episodios && !small && !locked) Column(
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(340.dp).background(Color(0xF2141414)).padding(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Próximos episódios", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { episodios = false }) { Text("✕", color = Color.White) }
            }
            Column(Modifier.verticalScroll(rememberScrollState())) {
                req.next.forEachIndexed { i, ep ->
                    Column(Modifier.fillMaxWidth().clickable { episodios = false; playNext(indice = i) }.padding(vertical = 10.dp)) {
                        Text("T${ep.season}E${ep.number}  ${ep.title}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        if (ep.overview.isNotEmpty()) Text(ep.overview, color = Color(0xFFAAAAAA), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (stillThere) AlertDialog(
            onDismissRequest = onClose,
            title = { com.aurora.music.ui.Escurecer(); Text("Ainda está assistindo?") },
            confirmButton = { TextButton(onClick = { stillThere = false; player.play() }) { Text("Continuar") } },
            dismissButton = { TextButton(onClick = onClose) { Text("Sair") } },
        )
        if (intro) com.aurora.music.ui.VinhetaFilme { intro = false; if (!stillThere) player.play() }
        if (error) Text("Essa fonte não tocou. Volte e escolha outra.", color = Color.White, modifier = Modifier.align(Alignment.Center))
    }
}

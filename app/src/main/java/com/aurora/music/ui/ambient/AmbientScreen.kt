package com.aurora.music.ui.ambient

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.aurora.music.ambient.AmbientSettings
import com.aurora.music.ambient.AmbientPalette
import com.aurora.music.ambient.AmbientStyle
import com.aurora.music.ambient.AmbientWallpaper
import com.aurora.music.ambient.AmbientTimeline
import com.aurora.music.library.Track
import com.aurora.music.online.VideoHost
import com.aurora.music.ui.online.VideoSurface
import com.aurora.music.lyrics.LyricsState
import com.aurora.music.lyrics.LyricsStore
import com.aurora.music.playback.PlaybackUiState
import com.aurora.music.ui.CoverLoader
import com.aurora.music.ui.rememberCover
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.sin

private val MIX_ORDER = listOf(
    AmbientStyle.CONSTELLATION,
    AmbientStyle.MESSAGE,
    AmbientStyle.ONE_BY_ONE,
    AmbientStyle.POSTER,
    AmbientStyle.MAGAZINE,
    AmbientStyle.AURA,
)

/** Respeita "remover animações" do Android: sem giro, sem pulso, sem pisca. */
internal fun reducedMotion(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Tela de descanso: capa em tela cheia, luzes ao redor da tela, relógio e letras animadas.
 * Toque na tela mostra/oculta os controles (estilo, relógio, luzes, play/pause, sair).
 */
@Composable
fun AmbientScreen(
    visible: Boolean,
    track: Track?,
    state: PlaybackUiState,
    positionProvider: () -> Long,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(enabled = visible, onBack = onClose)
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(800)),
        exit = fadeOut(tween(500)),
        modifier = Modifier.fillMaxSize(),
    ) {
        AmbientContent(track, state, positionProvider, onToggle, onNext, onPrevious, onClose)
    }
}

@Composable
private fun AmbientContent(
    track: Track?,
    state: PlaybackUiState,
    positionProvider: () -> Long,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val calm = remember { reducedMotion(context) }

    // Tela acesa e barras do sistema escondidas enquanto durar.
    DisposableEffect(Unit) {
        val window = context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        view.keepScreenOn = true
        val oldBrightness = window?.attributes?.screenBrightness ?: -1f
        if (AmbientSettings.saver) window?.let { w -> w.attributes = w.attributes.also { it.screenBrightness = 0.12f } }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            window?.let { w -> w.attributes = w.attributes.also { it.screenBrightness = oldBrightness } }
            view.keepScreenOn = false
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val cover by rememberCover(track, 1024)
    val autoAccent = cover?.accent ?: CoverLoader.DEFAULT_ACCENT
    val accent = AmbientPalette.accents.getOrNull(AmbientSettings.accentIdx) ?: autoAccent

    // Letra: mesma fonte do painel de letras (cache/pasta/importada).
    val store = remember { LyricsStore(context) }
    val lyrics by produceState<LyricsState>(LyricsState.Loading, track?.id) {
        value = LyricsState.Loading
        value = if (track == null) LyricsState.None else store.load(track)
    }
    val offsetMs = remember(track?.id) { track?.let { store.offset(it.id) } ?: 0 }
    val timeline = remember(lyrics, state.durationMs) {
        (lyrics as? LyricsState.Found)?.let { AmbientTimeline.from(it.doc, state.durationMs) }
    }

    var pos by remember(timeline) { mutableStateOf(AmbientTimeline.Pos()) }
    LaunchedEffect(timeline, offsetMs, state.isPlaying) {
        val tl = timeline ?: return@LaunchedEffect
        while (true) {
            val p = tl.posAt(positionProvider() + offsetMs)
            if (p != pos) pos = p
            delay(if (state.isPlaying) 80L else 1_000L)
        }
    }

    var progress by remember { mutableStateOf(0f) }
    LaunchedEffect(state.durationMs, state.isPlaying) {
        while (true) {
            val d = state.durationMs
            progress = if (d > 0) (positionProvider().toFloat() / d).coerceIn(0f, 1f) else 0f
            delay(if (state.isPlaying) 500L else 2_000L)
        }
    }

    // Economia: pausado por 2 min → sai e deixa a tela apagar sozinha.
    if (AmbientSettings.saver) {
        LaunchedEffect(state.isPlaying) {
            if (!state.isPlaying) {
                delay(120_000L)
                onClose()
            }
        }
    }

    var controls by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(controls, tick) {
        if (controls) {
            delay(6_000L)
            controls = false
        }
    }

    // Anti "queimar" a tela OLED: o conteúdo anda uns pixels a cada minuto.
    val minute by produceState(0) {
        while (true) {
            value = ((System.currentTimeMillis() / 60_000L) % 8L).toInt()
            delay(30_000L)
        }
    }

    val meta = AmbientMeta(track?.title ?: state.title.orEmpty(), track?.artist ?: state.artist, track?.album)
    val showClock = AmbientSettings.showClock

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures {
                    controls = !controls
                    tick++
                }
            },
    ) {
        Backdrop(cover?.image ?: cover?.soft, accent, calm)
        // Clipe do YouTube no fundo (o AuroraApp liga o modo vídeo e entrega a imagem para cá).
        val showClip = AmbientSettings.clip && track?.uri?.scheme == "aurora" && VideoHost.ambientActive
        if (showClip) VideoSurface(VideoHost.player, active = true, zoom = true, modifier = Modifier.fillMaxSize())
        val dim = if (AmbientSettings.wallpaper == AmbientWallpaper.COVER || showClip) AmbientSettings.dim else AmbientSettings.dim * 0.3f
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        Color.Black.copy(alpha = (dim + 0.1f).coerceIn(0f, 1f)),
                        Color.Black.copy(alpha = (dim - 0.1f).coerceIn(0f, 1f)),
                        Color.Black.copy(alpha = (dim + 0.25f).coerceIn(0f, 1f)),
                    ),
                ),
            ),
        )
        Halo(accent, state.isPlaying && !calm && !com.aurora.music.Leve.on)
        if (AmbientSettings.particles && !calm) Particles(accent, state.isPlaying)
        if (AmbientSettings.lights) EdgeGlow(accent, state.isPlaying, calm)

        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .offset { IntOffset(((minute - 4) * 3).dp.roundToPx(), ((minute % 3) - 1) * 4.dp.roundToPx()) },
        ) {
            val boxMaxHeight = maxHeight
            val landscape = maxWidth > boxMaxHeight
            val clockScale = AmbientSettings.clockScale
            val lyricsPane: @Composable (Modifier) -> Unit = { mod ->
                Box(mod) {
                    val tl = timeline
                    if (tl == null) {
                        TitleFallback(meta, noLyrics = lyrics is LyricsState.None, showMeta = !landscape)
                    } else {
                        StyleHost(
                            tl = tl,
                            pos = pos,
                            style = AmbientSettings.style,
                            accent = accent,
                            meta = meta,
                            cover = cover?.image,
                            playing = state.isPlaying,
                            calm = calm,
                        )
                    }
                }
            }
            if (landscape) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                ) {
                    Column(
                        Modifier.weight(0.38f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        if (showClock) {
                            AmbientClock(Modifier, scale = clockScale * 0.7f)
                            Spacer(Modifier.height(14.dp))
                        }
                        CoverCard(cover?.image ?: cover?.soft, accent, state.isPlaying, calm, boxMaxHeight * (if (showClock) 0.4f else 0.55f))
                        Spacer(Modifier.height(14.dp))
                        NowPlayingMini(meta, progress, accent, big = true)
                    }
                    lyricsPane(Modifier.weight(0.62f).fillMaxHeight())
                }
            } else {
                if (showClock) AmbientClock(Modifier.align(Alignment.TopCenter).padding(top = 64.dp), scale = clockScale)
                lyricsPane(
                    Modifier
                        .fillMaxSize()
                        .padding(top = if (showClock) (64 + 126 * clockScale).dp else 64.dp, bottom = 120.dp),
                )
                NowPlayingMini(meta, progress, accent, big = false, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp, start = 32.dp, end = 32.dp))
            }
        }

        AnimatedVisibility(
            visible = controls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            ControlsBar(
                title = meta.title,
                artist = meta.artist,
                playing = state.isPlaying,
                onToggle = { tick++; onToggle() },
                onNext = { tick++; onNext() },
                onPrevious = { tick++; onPrevious() },
                onClose = onClose,
                onInteract = { tick++ },
            )
        }
    }
}

@Composable
private fun StyleHost(
    tl: AmbientTimeline,
    pos: AmbientTimeline.Pos,
    style: AmbientStyle,
    accent: Color,
    meta: AmbientMeta,
    cover: ImageBitmap?,
    playing: Boolean,
    calm: Boolean,
) {
    // "Misturar tudo": troca de animação a cada 2 linhas.
    val shown = if (style == AmbientStyle.MIX) MIX_ORDER[(pos.line.coerceAtLeast(0) / 2) % MIX_ORDER.size] else style
    AnimatedContent(
        targetState = shown,
        transitionSpec = {
            if (calm) {
                androidx.compose.animation.fadeIn(tween(0)) togetherWith androidx.compose.animation.fadeOut(tween(0))
            } else {
                (androidx.compose.animation.fadeIn(tween(700)) + scaleIn(tween(700), initialScale = 0.92f)) togetherWith
                    (androidx.compose.animation.fadeOut(tween(450)) + scaleOut(tween(450), targetScale = 1.06f))
            }
        },
        label = "style",
    ) { s ->
        when (s) {
            AmbientStyle.CONSTELLATION -> ConstellationStyle(tl, pos, accent, calm)
            AmbientStyle.MESSAGE -> MessageStyle(tl, pos, accent, meta, calm)
            AmbientStyle.MAGAZINE -> MagazineStyle(tl, pos, accent, calm)
            AmbientStyle.ONE_BY_ONE -> OneByOneStyle(tl, pos, accent, calm)
            AmbientStyle.POSTER -> PosterStyle(tl, pos, accent, calm)
            AmbientStyle.AURA -> AuraStyle(tl, pos, accent, cover, playing, calm)
            AmbientStyle.MIX -> Unit
        }
    }
}

/** Sem letra sincronizada: só título e artista grandes (as luzes e a capa continuam). */
@Composable
private fun TitleFallback(meta: AmbientMeta, noLyrics: Boolean, showMeta: Boolean = true) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (showMeta) Text(
            meta.title,
            color = Color.White,
            fontFamily = BabyDoll,
            fontSize = 46.sp,
            lineHeight = 50.sp,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        if (showMeta) meta.artist?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = Color.White.copy(alpha = 0.8f), fontFamily = BabyDoll, fontSize = 24.sp, textAlign = TextAlign.Center)
        }
        if (noLyrics) {
            Spacer(Modifier.height(18.dp))
            Text("sem letra sincronizada", color = Color.White.copy(alpha = 0.45f), fontSize = 12.sp)
        }
    }
}

@Composable
private fun Backdrop(image: ImageBitmap?, accent: Color, calm: Boolean) {
    Crossfade(targetState = AmbientSettings.wallpaper, animationSpec = tween(700), label = "wallpaper") { mode ->
        when (mode) {
            AmbientWallpaper.COVER -> CoverBackdrop(image, accent, calm)
            AmbientWallpaper.GRADIENT -> GradientBackdrop(
                AmbientPalette.gradients[AmbientSettings.gradientIdx.coerceIn(0, AmbientPalette.gradients.lastIndex)].second,
                calm,
            )
            AmbientWallpaper.SOLID -> {
                val c = AmbientPalette.solids[AmbientSettings.solidIdx.coerceIn(0, AmbientPalette.solids.lastIndex)]
                Box(Modifier.fillMaxSize().background(c)) {
                    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)))))
                }
            }
        }
    }
}

@Composable
private fun CoverBackdrop(image: ImageBitmap?, accent: Color, calm: Boolean) {
    val inf = rememberInfiniteTransition(label = "kenburns")
    val s by inf.animateFloat(
        initialValue = 1.06f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(26_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "scale",
    )
    val dx by inf.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(19_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dx",
    )
    Crossfade(targetState = image, animationSpec = tween(900), label = "cover") { img ->
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    val k = if (calm) 1.04f else s
                    scaleX = k
                    scaleY = k
                    translationX = if (calm) 0f else dx * 22f
                },
            )
        } else {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(accent.copy(alpha = 0.45f), Color(0xFF07070D))),
                ),
            )
        }
    }
}

/** Degradê que "respira": o ângulo e as manchas de luz deslizam devagar. */
@Composable
private fun GradientBackdrop(colors: List<Color>, calm: Boolean) {
    val inf = rememberInfiniteTransition(label = "grad")
    val t by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(18_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "t",
    )
    Canvas(Modifier.fillMaxSize()) {
        val k = if (calm) 0.5f else t
        val w = size.width
        val h = size.height
        drawRect(Brush.linearGradient(colors, start = Offset(w * 0.4f * k, 0f), end = Offset(w * (1f - 0.4f * k), h)))
        val c = Offset(w * (0.15f + 0.7f * k), h * (0.8f - 0.5f * k))
        drawCircle(
            brush = Brush.radialGradient(listOf(colors.last().copy(alpha = 0.40f), Color.Transparent), center = c, radius = w * 0.9f),
            radius = w * 0.9f,
            center = c,
        )
    }
}

/** Bolinhas de luz subindo devagar (bokeh). Só desenha quando as animações estão ligadas. */
@Composable
private fun Particles(accent: Color, playing: Boolean) {
    val inf = rememberInfiniteTransition(label = "particles")
    val t by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(60_000, easing = LinearEasing)),
        label = "t",
    )
    val level by animateFloatAsState(if (playing) 1f else 0.3f, tween(900), label = "level")
    val seeds = remember {
        List(22) { i ->
            val r = java.util.Random(i * 7919L + 13)
            floatArrayOf(r.nextFloat(), r.nextFloat(), (1 + r.nextInt(3)).toFloat(), 3f + r.nextFloat() * 8f, r.nextFloat())
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        for (sd in seeds) {
            val prog = (sd[4] + t * sd[2]) % 1f
            val y = size.height * (1f - prog)
            val x = size.width * sd[0] + sin((prog * 6.2832f + sd[1] * 6.2832f).toDouble()).toFloat() * 18.dp.toPx()
            val fade = sin((prog * 3.1416f).toDouble()).toFloat()
            drawCircle(
                color = accent.copy(alpha = ((0.04f + 0.22f * fade) * level).coerceIn(0f, 1f)),
                radius = sd[3].dp.toPx(),
                center = Offset(x, y),
            )
        }
    }
}

/** Capa em cartão com brilho da cor de destaque e "respiração" enquanto toca. */
@Composable
private fun CoverCard(image: ImageBitmap?, accent: Color, playing: Boolean, calm: Boolean, size: Dp) {
    val inf = rememberInfiniteTransition(label = "coverCard")
    val breathe by inf.animateFloat(
        initialValue = 1f,
        targetValue = 1.035f,
        animationSpec = infiniteRepeatable(tween(3_200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe",
    )
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .size(size)
            .graphicsLayer {
                val k = if (playing && !calm) breathe else 1f
                scaleX = k
                scaleY = k
            }
            .shadow(24.dp, shape, ambientColor = accent, spotColor = accent)
            .clip(shape)
            .background(accent.copy(alpha = 0.35f)),
    ) {
        if (image != null) {
            Image(bitmap = image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/** Título, artista e barra de progresso fina. */
@Composable
private fun NowPlayingMini(meta: AmbientMeta, progress: Float, accent: Color, big: Boolean, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress, tween(500, easing = LinearEasing), label = "progress")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            meta.title,
            color = Color.White,
            fontFamily = BabyDoll,
            fontSize = if (big) 26.sp else 18.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        meta.artist?.takeIf { it.isNotEmpty() }?.let {
            Text(it, color = Color.White.copy(alpha = 0.7f), fontSize = if (big) 15.sp else 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth(if (big) 0.9f else 0.7f).height(3.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.18f))) {
            Box(Modifier.fillMaxWidth(p).fillMaxHeight().background(accent))
        }
    }
}

/** Luz colorida girando pela borda da tela (camadas de traço = brilho suave, sem blur). */
@Composable
private fun EdgeGlow(accent: Color, playing: Boolean, calm: Boolean) {
    val inf = rememberInfiniteTransition(label = "glow")
    val angle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(10_000, easing = LinearEasing)),
        label = "angle",
    )
    val pulse by inf.animateFloat(
        initialValue = 0.7f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    val level by animateFloatAsState(if (playing) 1f else 0.35f, tween(900), label = "level")
    val matrix = remember { android.graphics.Matrix() }
    val colors = remember(accent) {
        intArrayOf(
            accent.toArgb(),
            accent.shiftHue(50f).toArgb(),
            accent.shiftHue(-50f).toArgb(),
            accent.toArgb(),
        )
    }
    val layers = remember { listOf(48f to 0.10f, 34f to 0.16f, 22f to 0.26f, 12f to 0.45f, 5f to 0.95f) }

    Canvas(Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val sweep = android.graphics.SweepGradient(cx, cy, colors, null)
        matrix.reset()
        matrix.postRotate(if (calm) 0f else angle, cx, cy)
        sweep.setLocalMatrix(matrix)
        val brush = ShaderBrush(sweep)

        val inset = 2.dp.toPx()
        val corner = 44.dp.toPx()
        val glowPulse = if (calm) 1f else 0.6f + 0.4f * pulse
        for ((w, a) in layers) {
            drawRoundRect(
                brush = brush,
                topLeft = Offset(inset, inset),
                size = Size(size.width - 2 * inset, size.height - 2 * inset),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = w.dp.toPx()),
                alpha = (a * level * glowPulse).coerceIn(0f, 1f),
            )
        }
    }
}

@Composable
private fun AmbientClock(modifier: Modifier, scale: Float = 1f) {
    val context = LocalContext.current
    val is24 = remember { DateFormat.is24HourFormat(context) }
    val datePattern = remember { DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEMMMMd") }
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
        }
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(
            targetState = now.format(DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm")),
            transitionSpec = {
                (slideInVertically(tween(500)) { it / 3 } + androidx.compose.animation.fadeIn(tween(500))) togetherWith
                    (slideOutVertically(tween(300)) { -it / 3 } + androidx.compose.animation.fadeOut(tween(300)))
            },
            label = "clock",
        ) { t ->
            Text(t, color = Color.White, fontFamily = BabyDoll, fontSize = (76 * scale).sp)
        }
        Text(
            now.format(DateTimeFormatter.ofPattern(datePattern, Locale.getDefault())),
            color = Color.White.copy(alpha = 0.8f),
            fontFamily = BabyDoll,
            fontSize = (20 * scale).sp,
        )
    }
}

@Composable
private fun ControlsBar(
    title: String,
    artist: String?,
    playing: Boolean,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClose: () -> Unit,
    onInteract: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))))
            .padding(horizontal = 16.dp)
            .padding(top = 36.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = Color.White, fontFamily = BabyDoll, fontSize = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!artist.isNullOrEmpty()) {
            Text(artist, color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconButton(onClick = onPrevious) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Anterior", tint = Color.White, modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = onToggle, modifier = Modifier.size(64.dp)) {
                Icon(
                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "Pausar" else "Tocar",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp),
                )
            }
            IconButton(onClick = onNext) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Próxima", tint = Color.White, modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Sair da tela de descanso", tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AmbientStyle.entries.toList()) { st ->
                Chip(st.label, AmbientSettings.style == st) {
                    AmbientSettings.setStyle(st)
                    onInteract()
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Relógio", AmbientSettings.showClock) {
                AmbientSettings.setShowClock(!AmbientSettings.showClock)
                onInteract()
            }
            Chip("Luzes ao redor", AmbientSettings.lights) {
                AmbientSettings.setLights(!AmbientSettings.lights)
                onInteract()
            }
            Chip("Fundo: ${AmbientSettings.wallpaper.label}", true) {
                val all = AmbientWallpaper.entries
                AmbientSettings.setWallpaper(all[(AmbientSettings.wallpaper.ordinal + 1) % all.size])
                onInteract()
            }
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Color.White else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(label, color = if (selected) Color.Black else Color.White, fontSize = 13.sp, maxLines = 1)
    }
}

/** Brilho suave na cor da capa que "respira" com a música, com as bordas escurecidas. */
@Composable
private fun Halo(cor: Color, vivo: Boolean) {
    var fase by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LaunchedEffect(vivo) {
        if (!vivo) return@LaunchedEffect
        while (true) androidx.compose.runtime.withFrameMillis { fase = (it % 9_000L) / 9_000f }
    }
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val onda = (kotlin.math.sin(fase * 2 * Math.PI).toFloat() + 1f) / 2f
        drawRect(Brush.radialGradient(listOf(cor.copy(alpha = .14f + .10f * onda), Color.Transparent), radius = size.maxDimension * (.45f + .08f * onda)))
        drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .6f)), radius = size.maxDimension * .72f))
    }
}

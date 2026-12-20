package com.aurora.music.ui.ambient

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.R
import com.aurora.music.ambient.AmbientLine
import com.aurora.music.ambient.AmbientTimeline
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import android.graphics.Color as AColor
import androidx.compose.runtime.withFrameNanos

/** Fonte pedida: Baby Doll (res/font/baby_doll.ttf). Todas as animações de letra usam ela. */
val BabyDoll = FontFamily(Font(R.font.baby_doll))

data class AmbientMeta(val title: String, val artist: String?, val album: String?)

private const val DONE = Int.MAX_VALUE / 2 // "todas as palavras já foram cantadas"

fun Color.shiftHue(deg: Float): Color {
    val hsv = FloatArray(3)
    AColor.colorToHSV(this.toArgb(), hsv)
    hsv[0] = (hsv[0] + deg + 360f) % 360f
    return Color(AColor.HSVToColor(hsv))
}

// ───────────────────────────── 1) CONSTELAÇÃO ─────────────────────────────

@Composable
fun ConstellationStyle(
    tl: AmbientTimeline,
    pos: AmbientTimeline.Pos,
    accent: Color,
    calm: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = pos.line,
        transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(400)) },
        modifier = modifier.fillMaxSize(),
        label = "constellation",
    ) { li ->
        ConstellationLine(
            line = tl.lines.getOrNull(li),
            activeWord = if (li == pos.line) pos.word else DONE,
            accent = accent,
            calm = calm,
        )
    }
}

@Composable
private fun ConstellationLine(line: AmbientLine?, activeWord: Int, accent: Color, calm: Boolean) {
    if (line == null || line.words.isEmpty()) return
    val words = line.words
    val points = remember(line) { constellationPoints(words.size, line.startMs xor line.text.hashCode().toLong()) }

    val target = (activeWord + 1).coerceIn(0, words.size).toFloat()
    val progress by animateFloatAsState(
        targetValue = target,
        animationSpec = if (calm) snap() else tween(260, easing = LinearEasing),
        label = "reveal",
    )
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.85f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse",
    )
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val past = remember(accent) { lerp(accent, Color.White, 0.55f) }

    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val pad = 28.dp.toPx()
        val pts = points.map { Offset(pad + it.x * (w - 2 * pad), h * 0.12f + it.y * h * 0.76f) }

        for (i in 0 until pts.lastIndex) {
            val f = (progress - (i + 1)).coerceIn(0f, 1f)
            if (f <= 0f) continue
            val a = pts[i]
            val b = pts[i + 1]
            drawLine(
                color = accent.copy(alpha = 0.8f),
                start = a,
                end = Offset(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f),
                strokeWidth = 1.6.dp.toPx(),
            )
        }

        for (i in pts.indices) {
            val a = (progress - i).coerceIn(0f, 1f)
            if (a <= 0f) continue
            val active = i == activeWord
            val p = pts[i]
            val r = (if (active) 6.dp else 3.5.dp).toPx() * (if (active && !calm) pulse else 1f)

            drawCircle(
                brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.55f * a), Color.Transparent), center = p, radius = r * 4f),
                radius = r * 4f,
                center = p,
            )
            val s = r * 1.9f
            val white = Color.White.copy(alpha = a)
            drawLine(white, Offset(p.x - s, p.y), Offset(p.x + s, p.y), strokeWidth = 1.5.dp.toPx())
            drawLine(white, Offset(p.x, p.y - s), Offset(p.x, p.y + s), strokeWidth = 1.5.dp.toPx())
            drawCircle(white, radius = r * 0.45f, center = p)

            val style = TextStyle(
                fontFamily = BabyDoll,
                fontSize = if (active) 30.sp else 22.sp,
                color = (if (active) Color.White else past).copy(alpha = a * (if (active) 1f else 0.8f)),
            )
            val layout = measurer.measure(words[i].text, style)
            val tx = (p.x - layout.size.width / 2f).coerceIn(8.dp.toPx(), maxOf(8.dp.toPx(), w - layout.size.width - 8.dp.toPx()))
            drawText(layout, topLeft = Offset(tx, p.y + r * 1.8f + 4.dp.toPx()))
        }
    }
}

/** Zigue-zague determinístico (mesma linha = mesma constelação). Mais de 7 palavras → duas fileiras. */
private fun constellationPoints(n: Int, seed: Long): List<Offset> {
    val rnd = java.util.Random(seed)
    val rows = if (n > 7) 2 else 1
    val per = (n + rows - 1) / rows
    return List(n) { i ->
        val r = i / per
        val k = i % per
        val x = (k + 0.5f) / per + (rnd.nextFloat() - 0.5f) * 0.2f / per
        val y0 = if (rows == 1) 0.05f else if (r == 0) 0.0f else 0.55f
        val y1 = if (rows == 1) 0.95f else if (r == 0) 0.4f else 0.95f
        val t = if (k % 2 == 0) rnd.nextFloat() * 0.35f else 0.65f + rnd.nextFloat() * 0.35f
        Offset(x.coerceIn(0f, 1f), y0 + t * (y1 - y0))
    }
}

// ───────────────────────────── 2) MENSAGEM ─────────────────────────────

@Composable
fun MessageStyle(
    tl: AmbientTimeline,
    pos: AmbientTimeline.Pos,
    accent: Color,
    meta: AmbientMeta,
    calm: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        NotificationCard(meta)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val li = pos.line
                if (li >= 0) {
                    for (i in (li - 2).coerceAtLeast(0)..li) {
                        val ln = tl.lines[i]
                        if (ln.text.isEmpty()) continue
                        key(i) {
                            ChatBubble(
                                line = ln,
                                current = i == li,
                                activeWord = pos.word,
                                right = i % 2 == 1,
                                accent = accent,
                                calm = calm,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(meta: AmbientMeta) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xCC1C1C1E))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
            Text("  AURORA", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(meta.title, color = Color.White, fontFamily = BabyDoll, fontSize = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val sub = listOfNotNull(meta.artist, meta.album).joinToString(" · ")
        if (sub.isNotEmpty()) {
            Text(sub, color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ChatBubble(
    line: AmbientLine,
    current: Boolean,
    activeWord: Int,
    right: Boolean,
    accent: Color,
    calm: Boolean,
) {
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    val shape = RoundedCornerShape(
        topStart = 22.dp,
        topEnd = 22.dp,
        bottomEnd = if (right) 4.dp else 22.dp,
        bottomStart = if (right) 22.dp else 4.dp,
    )
    AnimatedVisibility(
        visibleState = visibleState,
        enter = if (calm) fadeIn(snap()) else
            fadeIn(tween(260)) + expandVertically(tween(260)) +
                scaleIn(tween(260), initialScale = 0.85f, transformOrigin = TransformOrigin(if (right) 1f else 0f, 1f)),
    ) {
        Row(
            Modifier.fillMaxWidth().alpha(if (current) 1f else 0.5f),
            horizontalArrangement = if (right) Arrangement.End else Arrangement.Start,
        ) {
            Box(
                Modifier
                    .widthIn(max = 310.dp)
                    .clip(shape)
                    .background(if (right) accent else Color(0xE62B2B30))
                    .padding(horizontal = 16.dp, vertical = 11.dp),
            ) {
                Text(
                    text = spokenText(line, activeWord, current),
                    color = Color.White,
                    fontFamily = BabyDoll,
                    fontSize = if (current) 26.sp else 20.sp,
                    lineHeight = if (current) 31.sp else 24.sp,
                )
            }
        }
    }
}

private fun spokenText(line: AmbientLine, active: Int, current: Boolean): AnnotatedString = buildAnnotatedString {
    if (!current || line.words.isEmpty()) {
        append(line.text)
        return@buildAnnotatedString
    }
    line.words.forEachIndexed { i, w ->
        withStyle(SpanStyle(color = Color.White.copy(alpha = if (i <= active) 1f else 0.5f))) { append(w.text) }
        if (i < line.words.lastIndex) append(" ")
    }
}

// ───────────────────────────── 3) REVISTA ─────────────────────────────

@Composable
fun MagazineStyle(
    tl: AmbientTimeline,
    pos: AmbientTimeline.Pos,
    accent: Color,
    calm: Boolean,
    modifier: Modifier = Modifier,
) {
    Crossfade(
        targetState = pos.line,
        modifier = modifier.fillMaxSize(),
        animationSpec = tween(if (calm) 0 else 350),
        label = "magazine",
    ) { li ->
        if (li < 0) return@Crossfade
        val active = if (li == pos.line) pos.word else DONE
        Box(Modifier.fillMaxSize().padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
            Text(
                text = magazineText(tl, li, active, accent),
                color = Color.White,
                fontFamily = BabyDoll,
                fontSize = 40.sp,
                lineHeight = 46.sp,
                maxLines = 13,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun magazineText(tl: AmbientTimeline, li: Int, active: Int, accent: Color): AnnotatedString {
    val hiBg = lerp(accent, Color.White, 0.25f) // marca-texto
    val hiFg = if (hiBg.luminance() > 0.5f) Color.Black else Color.White
    return buildAnnotatedString {
        val from = (li - 2).coerceAtLeast(0)
        val to = (li + 3).coerceAtMost(tl.lines.lastIndex)
        for (i in from..to) {
            val ln = tl.lines[i]
            if (ln.text.isEmpty()) continue
            if (i == li) {
                ln.words.forEachIndexed { k, w ->
                    val st = when {
                        k == active -> SpanStyle(color = hiFg, background = hiBg)
                        k < active -> SpanStyle(color = Color.White)
                        else -> SpanStyle(color = Color.White.copy(alpha = 0.55f))
                    }
                    withStyle(st) { append(w.text) }
                    append(" ")
                }
            } else {
                withStyle(SpanStyle(color = Color.White.copy(alpha = 0.28f))) { append(ln.text) }
                append(" ")
            }
        }
    }
}

// ───────────────────────────── 4) UMA POR VEZ ─────────────────────────────

private data class WordKey(val line: Int, val word: Int)

@Composable
fun OneByOneStyle(
    tl: AmbientTimeline,
    pos: AmbientTimeline.Pos,
    accent: Color,
    calm: Boolean,
    modifier: Modifier = Modifier,
) {
    // O cartão só troca de cor por LINHA (não por palavra): evita pisca-pisca forte.
    val palette = remember(accent) {
        listOf(
            Color(0xFFD7FF3F) to Color(0xFF1B2BFF),
            accent to Color.White,
            Color.White to Color(0xFF111111),
            accent.shiftHue(150f) to Color.White,
            Color(0xFFFF6BD6) to Color(0xFF220033),
        )
    }
    val pair = palette[pos.line.coerceAtLeast(0) % palette.size]
    val bg by animateColorAsState(pair.first, tween(if (calm) 0 else 400), label = "bg")

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AnimatedContent(
            targetState = WordKey(pos.line, pos.word),
            transitionSpec = {
                if (calm) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                    (scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), initialScale = 0.6f) + fadeIn(tween(80))) togetherWith
                        fadeOut(tween(90))
                }
            },
            label = "oneByOne",
        ) { k ->
            val word = tl.lines.getOrNull(k.line)?.words?.getOrNull(k.word)?.text
            if (word != null) {
                val size = (96 - (word.length - 5).coerceAtLeast(0) * 6).coerceIn(42, 96)
                Box(
                    Modifier
                        .padding(horizontal = 24.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(bg)
                        .padding(horizontal = 28.dp, vertical = 22.dp),
                ) {
                    Text(
                        word,
                        color = pair.second,
                        fontFamily = BabyDoll,
                        fontSize = size.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

// ───────────────────────────── 5) PÔSTER (nova) ─────────────────────────────

@Composable
fun PosterStyle(
    tl: AmbientTimeline,
    pos: AmbientTimeline.Pos,
    accent: Color,
    calm: Boolean,
    modifier: Modifier = Modifier,
) {
    Crossfade(
        targetState = pos.line,
        modifier = modifier.fillMaxSize(),
        animationSpec = tween(if (calm) 0 else 300),
        label = "poster",
    ) { li ->
        val line = tl.lines.getOrNull(li)
        if (line == null || line.words.isEmpty()) return@Crossfade
        val active = if (li == pos.line) pos.word else DONE
        val past = lerp(accent, Color.White, 0.8f)

        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 22.dp), contentAlignment = Alignment.Center) {
            val rows = remember(line) { posterRows(line.words.map { it.text }) }
            val availW = maxWidth.value
            Column(Modifier.fillMaxWidth()) {
                rows.forEachIndexed { r, range ->
                    var len = 0
                    for (k in range) len += line.words[k].text.length + 1
                    len -= 1
                    val size = (availW / (len.coerceAtLeast(3) * 0.5f)).coerceIn(34f, 104f)
                    val text = buildAnnotatedString {
                        for (k in range) {
                            val color = when {
                                k == active -> Color.White
                                k < active -> past.copy(alpha = 0.85f)
                                else -> Color.Transparent // reserva o espaço; aparece quando é cantada
                            }
                            withStyle(SpanStyle(color = color)) { append(line.words[k].text) }
                            if (k < range.last) append(" ")
                        }
                    }
                    Text(
                        text = text,
                        color = Color.White,
                        fontFamily = BabyDoll,
                        fontSize = size.sp,
                        lineHeight = (size * 0.95f).sp,
                        textAlign = if (r % 2 == 0) TextAlign.Start else TextAlign.End,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

private fun posterRows(words: List<String>): List<IntRange> {
    val rows = ArrayList<IntRange>()
    var start = 0
    var len = 0
    for (i in words.indices) {
        val add = words[i].length + if (i > start) 1 else 0
        if (i > start && len + add > 12) {
            rows += start until i
            start = i
            len = words[i].length
        } else {
            len += add
        }
    }
    if (words.isNotEmpty()) rows += start until words.size
    return rows
}

// ───────────────────────────── 6) AURA (nova) ─────────────────────────────

@Composable
fun AuraStyle(
    tl: AmbientTimeline,
    pos: AmbientTimeline.Pos,
    accent: Color,
    cover: ImageBitmap?,
    playing: Boolean,
    calm: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AuraOrb(cover, accent, playing, calm, Modifier.size(290.dp))
        Spacer(Modifier.height(20.dp))
        Crossfade(
            targetState = pos.line,
            modifier = Modifier.fillMaxWidth().height(130.dp),
            animationSpec = tween(if (calm) 0 else 300),
            label = "auraText",
        ) { li ->
            val line = tl.lines.getOrNull(li)
            if (line == null || line.words.isEmpty()) return@Crossfade
            val active = if (li == pos.line) pos.word else DONE
            val text = buildAnnotatedString {
                line.words.forEachIndexed { k, w ->
                    val c = when {
                        k == active -> Color.White
                        k < active -> Color.White.copy(alpha = 0.85f)
                        else -> Color.White.copy(alpha = 0.4f)
                    }
                    withStyle(SpanStyle(color = c)) { append(w.text) }
                    if (k < line.words.lastIndex) append(" ")
                }
            }
            Box(Modifier.fillMaxSize().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
                Text(
                    text,
                    color = Color.White,
                    fontFamily = BabyDoll,
                    fontSize = 30.sp,
                    lineHeight = 34.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Disco da capa com barras radiais. As barras são animadas (não reagem ao áudio real). */
@Composable
private fun AuraOrb(cover: ImageBitmap?, accent: Color, playing: Boolean, calm: Boolean, modifier: Modifier) {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing, calm) {
        if (!playing || calm) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (now - last >= 33_000_000L) { // ~30 fps é suficiente e poupa bateria
                    last = now
                    time.floatValue = now / 1_000_000_000f
                }
            }
        }
    }
    val amp by animateFloatAsState(if (playing) 1f else 0.12f, tween(600), label = "amp")
    val tint = remember(accent) { lerp(accent, Color.White, 0.6f) }

    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val half = size.minDimension / 2f
            val coverR = size.minDimension * 0.30f
            val base = coverR + 10.dp.toPx()
            val maxLen = half - base - 2.dp.toPx()
            val t = time.floatValue

            drawCircle(
                brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.40f), Color.Transparent), center = c, radius = half),
                radius = half,
                center = c,
            )
            val bars = 72
            for (i in 0 until bars) {
                val a = i.toFloat() / bars * 2f * PI.toFloat()
                val n = abs(sin(t * 2.1f + i * 0.55f) * cos(t * 1.3f + i * 0.21f)) * 0.7f +
                    abs(sin(t * 3.3f - i * 0.9f)) * 0.3f
                val len = (0.12f + 0.88f * n) * amp * maxLen + 3.dp.toPx()
                val dx = cos(a)
                val dy = sin(a)
                drawLine(
                    color = if (i % 2 == 0) Color.White.copy(alpha = 0.9f) else tint,
                    start = Offset(c.x + dx * base, c.y + dy * base),
                    end = Offset(c.x + dx * (base + len), c.y + dy * (base + len)),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        Box(
            Modifier
                .fillMaxSize(0.6f)
                .graphicsLayer { rotationZ = if (calm) 0f else (time.floatValue * 8f) % 360f }
                .clip(CircleShape)
                .background(accent),
        ) {
            if (cover != null) {
                Image(
                    bitmap = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

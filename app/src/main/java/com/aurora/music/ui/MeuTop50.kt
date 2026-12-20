package com.aurora.music.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.library.Track
import com.aurora.music.smart.Play
import com.aurora.music.ui.theme.Sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/*
 * MEU TOP 50 (Fase 10) — tudo que é novo fica neste arquivo só.
 *
 *  - "Meu Top 50": as 50 músicas que mais tocaram para você (histórico de reprodução, local + online).
 *  - Post da semana: uma vez por semana (semana começa na segunda) o app guarda o top 5 dos últimos 7 dias
 *    e mostra um post no Início. Ele abre um mini show que revela o top 5 um por um, devagar: do 5º ao 1º.
 *  - Os posts antigos ficam guardados e podem ser revistos na tela do Top 50.
 */

data class Ranked(val track: Track, val plays: Int)
data class Post(val weekKey: Long, val label: String, val items: List<Ranked>)

private const val DAY_MS = 86_400_000L

/** Número da semana (segunda a domingo) no horário local. */
private fun weekKey(now: Long): Long {
    val localDay = (now + TimeZone.getDefault().getOffset(now)) / DAY_MS
    return (localDay + 3) / 7 // 01/01/1970 foi quinta-feira
}

private fun weekLabel(key: Long): String {
    val mondayMs = (key * 7 - 3) * DAY_MS
    val f = SimpleDateFormat("dd/MM", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }
    return "Semana de ${f.format(Date(mondayMs))}"
}

/** Ids mais tocados com a contagem; empate → quem tocou mais recentemente. */
private fun rawRank(plays: List<Play>): List<Pair<Long, Int>> {
    val count = HashMap<Long, Int>()
    val last = HashMap<Long, Long>()
    for (p in plays) {
        count[p.trackId] = (count[p.trackId] ?: 0) + 1
        if (p.playedAt > (last[p.trackId] ?: 0L)) last[p.trackId] = p.playedAt
    }
    return count.entries
        .sortedWith(compareByDescending<Map.Entry<Long, Int>> { it.value }.thenByDescending { last[it.key] ?: 0L })
        .map { it.key to it.value }
}

class Top50(val ranking: List<Ranked>, val posts: List<Post>, private val prefs: SharedPreferences?) {
    private var seen by mutableStateOf(prefs?.getStringSet("seen", emptySet()).orEmpty().toSet())

    val newest: Post? get() = posts.firstOrNull()

    fun isNew(p: Post) = p.weekKey.toString() !in seen

    fun markSeen(p: Post) {
        if (!isNew(p)) return
        seen = seen + p.weekKey.toString()
        prefs?.edit()?.putStringSet("seen", seen)?.apply()
    }
}

@Composable
fun rememberTop50(plays: List<Play>, lookup: Map<Long, Track>): Top50 {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("top50", Context.MODE_PRIVATE) }
    return remember(plays, lookup) {
        val now = System.currentTimeMillis()
        val ranking = rawRank(plays).mapNotNull { (id, n) -> lookup[id]?.let { Ranked(it, n) } }.take(50)

        // Post desta semana: congela o top 5 dos últimos 7 dias na primeira vez que houver músicas suficientes.
        val key = weekKey(now)
        if (!prefs.contains("snap_$key")) {
            val raw = rawRank(plays.filter { it.playedAt >= now - 7 * DAY_MS }).take(5)
            if (raw.size >= 3) {
                val arr = JSONArray()
                raw.forEach { arr.put(JSONArray().put(it.first).put(it.second)) }
                prefs.edit().putString("snap_$key", arr.toString()).apply()
            }
        }
        val posts = prefs.all.keys.filter { it.startsWith("snap_") }.mapNotNull { k ->
            val wk = k.removePrefix("snap_").toLongOrNull() ?: return@mapNotNull null
            val arr = runCatching { JSONArray(prefs.getString(k, null)) }.getOrNull() ?: return@mapNotNull null
            val items = (0 until arr.length()).mapNotNull { i ->
                val pair = arr.getJSONArray(i)
                lookup[pair.getLong(0)]?.let { Ranked(it, pair.getInt(1)) }
            }
            if (items.size >= 3) Post(wk, weekLabel(wk), items) else null
        }.sortedByDescending { it.weekKey }
        Top50(ranking.take(50), posts, prefs)
    }
}

// ------------------------------------------------------------------ cartões no Início

@Composable
fun Top50HomeCards(top: Top50, onOpenTop: () -> Unit, onOpenPost: (Long) -> Unit) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BigCard(
            "Meu Top 50",
            if (top.ranking.isEmpty()) "Toque músicas e ele se monta sozinho" else "As ${top.ranking.size} que mais tocaram pra você",
            0xFFE13300, 0xFF7A1F00, Icons.Rounded.EmojiEvents, null, onOpenTop,
        )
        top.newest?.let { p ->
            BigCard(
                "Seu top 5 da semana", "${p.label} • mini show",
                0xFF450AF5, 0xFFDC148C, Icons.Rounded.PlayCircle, if (top.isNew(p)) "NOVO" else null,
            ) { onOpenPost(p.weekKey) }
        }
    }
}

@Composable
private fun BigCard(title: String, sub: String, c1: Long, c2: Long, icon: ImageVector, badge: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(8.dp))
            .background(Brush.linearGradient(listOf(Color(c1), Color(c2)))).clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (badge != null) Pill(badge, true, null)
    }
}

@Composable
private fun Pill(text: String, filled: Boolean, onClick: (() -> Unit)?) {
    val base = Modifier.clip(RoundedCornerShape(50)).background(if (filled) Sp.Green else Sp.Chip)
    Text(
        text, color = if (filled) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = (if (onClick != null) base.clickable(onClick = onClick) else base).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

// ------------------------------------------------------------------ tela Meu Top 50

@Composable
fun Top50Screen(
    top: Top50,
    currentMediaId: String?,
    onClose: () -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onOpenPost: (Long) -> Unit,
) {
    BackHandler(onBack = onClose)
    val list = top.ranking
    val tracks = remember(list) { list.map { it.track } }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(start = 4.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.ArrowBack, "Voltar", tint = Color.White) }
            Text("Meu Top 50", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
        }
        if (list.isEmpty()) {
            EmptyMessage("Seu top 50 aparece aqui conforme você ouve músicas.")
            return@Column
        }
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)) {
            item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill("Tocar", true) { onPlay(tracks, 0) }
                    Pill("Aleatório", false) { onPlay(tracks.shuffled(), 0) }
                }
            }
            if (top.posts.isNotEmpty()) {
                item {
                    Text("Minis shows da semana", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 6.dp))
                }
                top.posts.forEach { p ->
                    item(key = "post_${p.weekKey}") {
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpenPost(p.weekKey) }.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.PlayCircle, null, tint = Sp.Green, modifier = Modifier.size(32.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Text("Nº 1: ${p.items.first().track.title}", color = Sp.Dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (top.isNew(p)) Pill("NOVO", true, null)
                        }
                    }
                }
                item { Text("Ranking", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp)) }
            }
            itemsIndexed(list, key = { _, r -> r.track.id }) { i, r ->
                val current = r.track.id.toString() == currentMediaId
                Row(
                    Modifier.fillMaxWidth().clickable { onPlay(tracks, i) }.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${i + 1}", color = if (i < 3) Sp.Green else Sp.Dim, fontSize = 18.sp, fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center, modifier = Modifier.width(36.dp),
                    )
                    TrackArtwork(r.track, 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.track.title, color = if (current) Sp.Green else Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(r.track.artist, if (r.plays == 1) "1 vez" else "${r.plays} vezes").joinToString(" • "),
                            color = Sp.Dim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ mini show

private val showColors = listOf(0xFFE13300, 0xFF8D67AB, 0xFF148A08, 0xFFBA5D07, 0xFFDC148C, 0xFF477D95, 0xFF509BF5)

/** Aparece suave e sobe um pouquinho — usado para revelar cada parte devagar. */
@Composable
private fun Modifier.revealed(show: Boolean): Modifier {
    val a by animateFloatAsState(if (show) 1f else 0f, tween(900))
    return this.graphicsLayer {
        alpha = a
        val s = 0.9f + 0.1f * a
        scaleX = s
        scaleY = s
        translationY = (1f - a) * 40f
    }
}

/**
 * Mini show em tela cheia: abertura → 5º → 4º → 3º → 2º → 1º → resumo.
 * Avança sozinho, devagar (o 1º fica mais tempo). Toque na direita = pula; toque na esquerda = volta.
 */
@Composable
fun Top5Show(post: Post, top: Top50, onClose: () -> Unit, onPlay: (List<Track>, Int) -> Unit) {
    BackHandler(onBack = onClose)
    LaunchedEffect(post.weekKey) { top.markSeen(post) }

    val n = post.items.size
    val last = n + 1
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(step) {
        if (step < last) {
            delay(if (step == 0) 3800L else if (step == n) 7500L else 6000L)
            step++
        }
    }

    val bgColor = if (step in 1..n) Color(showColors[(n - step) % showColors.size]) else Color(0xFF0B6B30)
    val bg by animateColorAsState(bgColor, tween(900))

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(bg, Color.Black)))
            .pointerInput(n) {
                detectTapGestures { off ->
                    if (off.x < size.width / 3f) { if (step > 0) step-- }
                    else if (step < last) step++
                }
            },
    ) {
        Crossfade(targetState = step, animationSpec = tween(600), modifier = Modifier.fillMaxSize()) { s ->
            when {
                s == 0 -> IntroPage(post)
                s <= n -> RevealPage(rank = n - s + 1, item = post.items[n - s])
                else -> FinalePage(post, onPlay = { onPlay(post.items.map { it.track }, 0); onClose() }, onClose = onClose)
            }
        }
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(last + 1) { i ->
                    Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = if (i <= step) 0.95f else 0.3f)))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Fechar", tint = Color.White) }
            }
        }
    }
}

@Composable
private fun IntroPage(post: Post) {
    var stage by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { for (s in 1..2) { delay(900); stage = s } }
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("🎬", fontSize = 64.sp, modifier = Modifier.revealed(true))
        Spacer(Modifier.height(16.dp))
        Text("Seu top 5 da semana", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.revealed(stage >= 1))
        Spacer(Modifier.height(10.dp))
        Text(post.label, color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp, modifier = Modifier.revealed(stage >= 1))
        Spacer(Modifier.height(28.dp))
        Text("Respira… vou revelar um por um", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, modifier = Modifier.revealed(stage >= 2))
    }
}

@Composable
private fun RevealPage(rank: Int, item: Ranked) {
    var stage by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { for (s in 1..3) { delay(800); stage = s } }
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(if (rank == 1) "O MAIS TOCADO" else "NÚMERO $rank", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
        Text("#$rank", color = Color.White, fontSize = 112.sp, fontWeight = FontWeight.Black)
        Box(Modifier.revealed(stage >= 1)) { TrackArtwork(item.track, 230.dp, 12.dp) }
        Spacer(Modifier.height(20.dp))
        Column(Modifier.revealed(stage >= 2), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(item.track.title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(item.track.artist ?: "Artista desconhecido", color = Color.White.copy(alpha = 0.8f), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            if (item.plays == 1) "tocou 1 vez" else "tocou ${item.plays} vezes",
            color = Sp.Green, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.revealed(stage >= 3),
        )
    }
}

@Composable
private fun FinalePage(post: Post, onPlay: () -> Unit, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text("Seu top 5", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
        Text(post.label, color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
        Spacer(Modifier.height(20.dp))
        post.items.forEachIndexed { i, r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", color = if (i == 0) Sp.Green else Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(32.dp))
                TrackArtwork(r.track, 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.track.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(r.track.artist, if (r.plays == 1) "1 vez" else "${r.plays} vezes").joinToString(" • "),
                        color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill("Tocar top 5", true, onPlay)
            Pill("Fechar", false, onClose)
        }
    }
}

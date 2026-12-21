package com.aurora.music.ui.videos

import android.util.LruCache
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.library.Track
import com.aurora.music.online.OnlineSettings
import com.aurora.music.online.OnlineStore
import com.aurora.music.online.OnlineTrack
import com.aurora.music.online.YouTube
import com.aurora.music.ui.decodeSampled
import com.aurora.music.ui.online.OChip
import com.aurora.music.ui.theme.Sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val thumbs = LruCache<String, ImageBitmap>(70)

private class Cat(val label: String, val query: String)

private val cats = listOf(
    Cat("Em alta", "vídeos em alta hoje brasil"),
    Cat("Música", "clipes oficiais mais populares"),
    Cat("Games", "gameplay melhores jogos"),
    Cat("Filmes e séries", "trailer oficial legendado"),
    Cat("Esportes", "melhores momentos futebol"),
    Cat("Humor", "vídeos engraçados melhores"),
    Cat("Notícias", "notícias de hoje"),
    Cat("Tecnologia", "review celular lançamento"),
    Cat("Culinária", "receitas fáceis e rápidas"),
    Cat("Aprender", "aula completa explicada"),
    Cat("Podcasts", "podcast completo"),
    Cat("Relaxar", "sons relaxantes para dormir"),
)

private fun mmss(s: Int) =
    if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)

/** Área de vídeos: busca clipes no YouTube sem sair do app e toca na tela "Tocando agora" em modo vídeo. */
@Composable
fun VideosScreen(
    currentMediaId: String?,
    onPlay: (List<Track>, Int) -> Unit,
    onOpenPlayer: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    var query by rememberSaveable { mutableStateOf("") }
    var cat by rememberSaveable { mutableIntStateOf(0) }
    var activeQuery by rememberSaveable { mutableStateOf(cats[0].query) }
    var items by remember { mutableStateOf<List<OnlineTrack>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    val cache = remember { HashMap<String, List<OnlineTrack>>() }

    LaunchedEffect(activeQuery) {
        val hit = cache[activeQuery]
        if (hit != null) {
            items = hit; loading = false; failed = false
            return@LaunchedEffect
        }
        loading = true; failed = false; items = emptyList()
        val r = withContext(Dispatchers.IO) { YouTube.searchVideos(activeQuery) }
        loading = false
        if (r == null) failed = true else { cache[activeQuery] = r; items = r }
    }

    fun play(i: Int) {
        val list = items
        if (i !in list.indices) return
        scope.launch {
            val tracks = withContext(Dispatchers.IO) {
                OnlineStore.register(list)
                OnlineStore.ensureThumb(list[i].id, true)
                list.map { OnlineStore.toTrack(it) }
            }
            OnlineSettings.setVideoMode(true)
            onPlay(tracks, i)
            onOpenPlayer()
        }
    }

    fun search() {
        val q = query.trim()
        if (q.isEmpty()) return
        keyboard?.hide()
        cat = -1
        activeQuery = q
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(300.dp).background(Brush.verticalGradient(listOf(Sp.Green.copy(alpha = 0.28f), Color.Transparent))))
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp)) {
                Text("Vídeos", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                Text("Todo tipo de vídeo, sem sair do app", color = Sp.Dim, fontSize = 13.sp)
            }
            Row(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(50.dp).clip(RoundedCornerShape(50))
                    .background(Sp.Chip).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(50)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = Sp.Green, modifier = Modifier.padding(horizontal = 14.dp).size(22.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text("Buscar qualquer vídeo", color = Sp.Dim, fontSize = 15.sp, maxLines = 1)
                    BasicTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                        cursorBrush = SolidColor(Sp.Green), modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { search() }),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Limpar busca", tint = Sp.Dim) }
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(cats) { i, c ->
                    OChip(c.label, cat == i) { cat = i; query = ""; activeQuery = c.query }
                }
            }

            val rest = if (items.size > 1) items.drop(1).chunked(2) else emptyList()
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (loading) {
                    item { Skeleton(Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(22.dp))) }
                    items(3) {
                        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            repeat(2) { Skeleton(Modifier.weight(1f).aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp))) }
                        }
                    }
                } else if (failed || items.isEmpty()) {
                    item {
                        Text(
                            if (failed) "Não consegui buscar agora. Confira a internet e tente de novo." else "Nada encontrado.",
                            color = Sp.Dim, fontSize = 14.sp, modifier = Modifier.padding(24.dp),
                        )
                    }
                } else {
                    item { HeroCard(items[0], currentMediaId == items[0].trackId.toString()) { play(0) } }
                    itemsIndexed(rest) { r, pair ->
                        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pair.forEachIndexed { c, t ->
                                VideoCard(t, currentMediaId == t.trackId.toString(), Modifier.weight(1f)) { play(1 + r * 2 + c) }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Thumb(id: String, modifier: Modifier, px: Int) {
    val bmp by produceState<ImageBitmap?>(thumbs.get(id), id) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                OnlineStore.ensureThumb(id, true)
                decodeSampled(OnlineStore.thumbFile(id).path, px)?.asImageBitmap()?.also { thumbs.put(id, it) }
            }
        }
    }
    bmp?.let { Image(it, null, modifier, contentScale = ContentScale.Crop) }
}

@Composable
private fun Skeleton(modifier: Modifier) {
    val a by rememberInfiniteTransition(label = "sk").animateFloat(
        initialValue = 0.35f, targetValue = 0.8f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "ska",
    )
    Box(modifier.background(Sp.Chip.copy(alpha = a)))
}

@Composable
private fun HeroCard(t: OnlineTrack, playing: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(22.dp)).background(Sp.Card).clickable(onClick = onClick),
    ) {
        Thumb(t.id, Modifier.fillMaxSize(), 900)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f)), startY = 140f)))
        Box(
            Modifier.align(Alignment.Center).size(60.dp).clip(CircleShape).background(Sp.Green.copy(alpha = 0.94f)),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.PlayArrow, "Assistir", tint = Color.Black, modifier = Modifier.size(36.dp)) }
        Text(
            if (playing) "TOCANDO" else "DESTAQUE", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.TopStart).padding(14.dp).clip(RoundedCornerShape(50)).background(Sp.Green).padding(horizontal = 10.dp, vertical = 4.dp),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(t.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(t.artist.ifBlank { null }, mmss(t.seconds)).joinToString(" · "),
                color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VideoCard(t: OnlineTrack, playing: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp)).background(Sp.Chip)) {
            Thumb(t.id, Modifier.fillMaxSize(), 480)
            Text(
                mmss(t.seconds), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.72f)).padding(horizontal = 6.dp, vertical = 2.dp),
            )
            if (playing) {
                Text(
                    "TOCANDO", color = Color.Black, fontSize = 9.sp, fontWeight = FontWeight.Black,
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp).clip(RoundedCornerShape(50)).background(Sp.Green).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Text(
            t.title, color = if (playing) Sp.Green else Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp),
        )
        Text(t.artist, color = Sp.Dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

package com.aurora.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.data.PlaylistEntity
import com.aurora.music.library.Track
import com.aurora.music.smart.SmartKind
import com.aurora.music.smart.SmartPlaylist
import com.aurora.music.ui.theme.Sp
import java.util.Calendar

// ------------------------------------------------------------------ INÍCIO

private class Quick(val title: String, val onClick: () -> Unit, val leading: @Composable () -> Unit)

@Composable
fun HomeScreen(
    tracks: List<Track>,
    recent: List<Track>,
    onPlay: (List<Track>, Int) -> Unit,
    onFavorites: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
    smart: List<SmartPlaylist> = emptyList(),
    onOpenSmart: (SmartPlaylist) -> Unit = {},
    topSection: @Composable () -> Unit = {},
    onVideos: () -> Unit = {},
    onRadio: () -> Unit = {},
) {
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 0..4 -> "Boa madrugada"
            in 5..11 -> "Bom dia"
            in 12..17 -> "Boa tarde"
            else -> "Boa noite"
        }
    }
    val mix = remember(tracks) { tracks.shuffled().take(12) }

    Box(Modifier.fillMaxSize()) {
    Box(Modifier.fillMaxWidth().height(380.dp).background(Brush.verticalGradient(listOf(Sp.Green.copy(alpha = 0.38f), Sp.Green.copy(alpha = 0.10f), Color.Transparent))))
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 4.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(greeting, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Black)
                    Text("${tracks.size} músicas na sua biblioteca", color = Sp.Dim, fontSize = 13.sp)
                }
                IconButton(onClick = onSettings) { Icon(Icons.Rounded.Settings, "Ajustes", tint = Color.White) }
            }
        }
        item {
            val quick = buildList {
                add(Quick("Músicas curtidas", onFavorites) { GradientTile(Icons.Rounded.Favorite, 0xFF450AF5, 0xFF8E8EE5) })
                add(Quick("Aleatório", { onPlay(tracks.shuffled(), 0) }) { GradientTile(Icons.Rounded.Shuffle, 0xFF1DB954, 0xFF0B6B30) })
                add(Quick("Histórico", onHistory) { GradientTile(Icons.Rounded.History, 0xFFB45309, 0xFFF59E0B) })
                recent.take(3).forEachIndexed { i, t -> add(Quick(t.title, { onPlay(recent, i) }) { TrackArtwork(t, 56.dp, 0.dp) }) }
            }
            Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                quick.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { QuickTile(it, Modifier.weight(1f)) }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        item { VideoBanner(onVideos) }
        item {
            androidx.compose.material3.Text(
                "📻  Rádio e vinil", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp)).background(Sp.Card).clickable(onClick = onRadio).padding(20.dp),
            )
        }
        item { topSection() }
        if (smart.isNotEmpty()) {
            item { SectionTitle("Playlists inteligentes") }
            item { SmartRow(smart, onOpenSmart) }
        }
        if (recent.isNotEmpty()) {
            item { SectionTitle("Tocadas recentemente") }
            item { CoverRow(recent, onPlay) }
        }
        if (mix.isNotEmpty()) {
            item { SectionTitle("Para você") }
            item { CoverRow(mix, onPlay) }
        }
    }
    }
}

@Composable
private fun VideoBanner(onClick: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().height(84.dp).clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(Sp.Green.copy(alpha = 0.85f), Color(0xFF6D28D9))))
            .clickable(onClick = onClick).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Área de Vídeos", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black)
            Text("Todo tipo de vídeo, sem sair do app", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        }
        Box(Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, "Abrir vídeos", tint = Color.White, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun GradientTile(icon: ImageVector, c1: Long, c2: Long) {
    Box(
        Modifier.size(58.dp).background(Brush.linearGradient(listOf(Color(c1), Color(c2)))),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp)) }
}

@Composable
private fun QuickTile(q: Quick, modifier: Modifier) {
    Row(
        modifier.height(58.dp).clip(RoundedCornerShape(14.dp)).background(Sp.Chip.copy(alpha = 0.85f)).border(1.dp, Sp.Line, RoundedCornerShape(14.dp)).clickable(onClick = q.onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        q.leading()
        Text(
            q.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 10.dp),
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(5.dp).height(24.dp).clip(RoundedCornerShape(50)).background(Brush.verticalGradient(listOf(Sp.Green, Sp.Green.copy(alpha = 0.3f)))))
        Spacer(Modifier.width(10.dp))
        Text(text, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun CoverRow(list: List<Track>, onPlay: (List<Track>, Int) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(list, key = { _, t -> t.id }) { i, t ->
            Column(Modifier.width(148.dp).clickable { onPlay(list, i) }) {
                TrackArtwork(t, 148.dp, 16.dp)
                Text(t.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                Text(t.artist ?: "Artista desconhecido", color = Sp.Dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ------------------------------------------------------------------ BUSCAR

private val tileColors = listOf(0xFFE13300, 0xFF1E3264, 0xFF8D67AB, 0xFF148A08, 0xFFBA5D07, 0xFFDC148C, 0xFF477D95, 0xFF509BF5)

@Composable
fun SearchScreen(
    query: String,
    onQuery: (String) -> Unit,
    results: List<Track>,
    artists: List<String>,
    currentMediaId: String?,
    favorites: Set<Long>,
    onPlay: (Int) -> Unit,
    onFavorite: (Track) -> Unit,
    onMore: (Track) -> Unit,
) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text("Buscar", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp))
        Row(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(50.dp).clip(RoundedCornerShape(50)).background(Sp.Chip).border(1.dp, Sp.Line, RoundedCornerShape(50)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = Sp.Green, modifier = Modifier.padding(horizontal = 14.dp).size(24.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) Text("O que você quer ouvir?", color = Sp.Dim, fontSize = 16.sp, maxLines = 1)
                BasicTextField(
                    value = query, onValueChange = onQuery, singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                    cursorBrush = SolidColor(Sp.Green), modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQuery("") }) { Icon(Icons.Rounded.Close, "Limpar busca", tint = Sp.Dim) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                query.isBlank() -> LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (artists.isNotEmpty()) {
                        item(span = { GridItemSpan(2) }) {
                            Text("Navegar por artistas", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    items(artists) { a ->
                        Box(
                            Modifier.height(92.dp).clip(RoundedCornerShape(8.dp))
                                .background(Color(tileColors[(a.hashCode() and Int.MAX_VALUE) % tileColors.size]))
                                .clickable { onQuery(a) }.padding(12.dp),
                        ) { Text(a, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }
                }
                results.isEmpty() -> EmptyMessage("Nada encontrado para \"$query\".")
                else -> LibraryList(results, currentMediaId, favorites, onPlay, onFavorite, onMore)
            }
        }
    }
}

// ------------------------------------------------------------------ BIBLIOTECA

private val chipLabels = listOf("Músicas", "Curtidas", "Playlists", "Histórico", "Inteligentes")

@Composable
fun LibraryScreen(
    chip: Int,
    onChip: (Int) -> Unit,
    tracks: List<Track>,
    playlists: List<PlaylistEntity>,
    counts: Map<Long, Int>,
    openPlaylist: PlaylistEntity?,
    onOpenPlaylist: (PlaylistEntity?) -> Unit,
    currentMediaId: String?,
    favorites: Set<Long>,
    onPlay: (List<Track>, Int) -> Unit,
    onFavorite: (Track) -> Unit,
    onMore: (Track) -> Unit,
    onNewPlaylist: () -> Unit,
    onDeletePlaylist: (PlaylistEntity) -> Unit,
    smart: List<SmartPlaylist> = emptyList(),
    openSmart: SmartPlaylist? = null,
    onOpenSmart: (SmartPlaylist?) -> Unit = {},
    onSaveSmart: (SmartPlaylist) -> Unit = {},
) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        if (openPlaylist != null) {
            Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onOpenPlaylist(null) }) { Icon(Icons.Rounded.ArrowBack, "Voltar", tint = Color.White) }
                Text(openPlaylist.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                IconButton(onClick = { onDeletePlaylist(openPlaylist) }) { Icon(Icons.Rounded.Delete, "Excluir playlist", tint = Sp.Dim) }
            }
        } else if (openSmart != null) {
            Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onOpenSmart(null) }) { Icon(Icons.Rounded.ArrowBack, "Voltar", tint = Color.White) }
                Text(openSmart.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                IconButton(onClick = { onSaveSmart(openSmart) }) { Icon(Icons.Rounded.Save, "Salvar como playlist", tint = Color.White) }
            }
        } else {
            Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Sua biblioteca", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (chip == 2) IconButton(onClick = onNewPlaylist) { Icon(Icons.Rounded.Add, "Nova playlist", tint = Color.White) }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) { chipLabels.forEachIndexed { i, l -> Chip(l, i == chip) { onChip(i) } } }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                openPlaylist == null && chip == 2 ->
                    if (playlists.isEmpty()) EmptyMessage("Crie sua primeira playlist com o botão +.")
                    else PlaylistList(playlists, counts, onOpen = { onOpenPlaylist(it) }, onLongClick = onDeletePlaylist)

                openSmart == null && chip == 4 ->
                    if (smart.isEmpty()) EmptyMessage("As playlists inteligentes aparecem aqui conforme você ouve suas músicas.")
                    else SmartPlaylistList(smart, onOpen = { onOpenSmart(it) })

                tracks.isEmpty() -> EmptyMessage(
                    when {
                        openSmart != null -> "Nada nesta playlist por enquanto."
                        openPlaylist != null -> "Playlist vazia. Use ⋮ em uma música para adicionar."
                        chip == 1 -> "Toque no coração de uma música para curtir."
                        chip == 3 -> "O histórico aparece aqui depois que você tocar algo."
                        else -> "Nenhuma música encontrada."
                    },
                )

                else -> LibraryList(
                    tracks, currentMediaId, favorites, { onPlay(tracks, it) }, onFavorite, onMore,
                    header = {
                        Column {
                            if (openSmart != null) {
                                Text(openSmart.description, color = Sp.Dim, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
                            }
                            PlayHeader(tracks.size, { onPlay(tracks, 0) }, { onPlay(tracks.shuffled(), 0) })
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Color.Black else Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (selected) Sp.Green else Sp.Chip)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp),
    )
}

@Composable
private fun PlayHeader(count: Int, onPlay: () -> Unit, onShuffle: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (count == 1) "1 música" else "$count músicas", color = Sp.Dim, fontSize = 13.sp, modifier = Modifier.weight(1f))
        IconButton(onClick = onShuffle) { Icon(Icons.Rounded.Shuffle, "Aleatório", tint = Sp.Dim) }
        Box(Modifier.size(48.dp).clip(CircleShape).background(Sp.Green).clickable(onClick = onPlay), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, "Tocar", tint = Color.Black, modifier = Modifier.size(30.dp))
        }
    }
}

// ------------------------------------------------------------------ PLAYLISTS INTELIGENTES

private fun smartIcon(kind: SmartKind): ImageVector = when (kind) {
    SmartKind.MIX -> Icons.Rounded.AutoAwesome
    SmartKind.TOP -> Icons.Rounded.Whatshot
    SmartKind.REDISCOVER -> Icons.Rounded.Replay
    SmartKind.UNPLAYED -> Icons.Rounded.MusicOff
    SmartKind.NEW -> Icons.Rounded.NewReleases
    SmartKind.SHORT, SmartKind.LONG -> Icons.Rounded.Timer
    SmartKind.ARTIST -> Icons.Rounded.Person
    SmartKind.MOOD -> Icons.Rounded.Mood
    SmartKind.GENRE -> Icons.Rounded.LibraryMusic
}

private fun smartColors(p: SmartPlaylist): Pair<Long, Long> = when (p.kind) {
    SmartKind.MIX -> 0xFF1DB954 to 0xFF0B6B30
    SmartKind.TOP -> 0xFFE13300 to 0xFFF59E0B
    SmartKind.REDISCOVER -> 0xFF450AF5 to 0xFF8E8EE5
    SmartKind.UNPLAYED -> 0xFF477D95 to 0xFF1E3264
    SmartKind.NEW -> 0xFFDC148C to 0xFF8D67AB
    SmartKind.SHORT -> 0xFF148A08 to 0xFF509BF5
    SmartKind.LONG -> 0xFFBA5D07 to 0xFF7A2E00
    SmartKind.ARTIST -> 0xFF8D67AB to 0xFF1E3264
    // Humores e gêneros: uma cor por nome, sempre a mesma.
    SmartKind.MOOD, SmartKind.GENRE -> tileColors[(p.id.hashCode() and Int.MAX_VALUE) % tileColors.size] to 0xFF1A1A1A
}

@Composable
private fun SmartRow(list: List<SmartPlaylist>, onOpen: (SmartPlaylist) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(list.size, key = { list[it].id }) { i ->
            val p = list[i]
            val (c1, c2) = smartColors(p)
            Column(Modifier.width(140.dp).clickable { onOpen(p) }) {
                Box(
                    Modifier.size(140.dp).clip(RoundedCornerShape(6.dp))
                        .background(Brush.linearGradient(listOf(Color(c1), Color(c2)))).padding(12.dp),
                ) {
                    Icon(smartIcon(p.kind), null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(30.dp).align(Alignment.TopStart))
                    Text(
                        p.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.BottomStart),
                    )
                }
                Text(
                    if (p.tracks.size == 1) "1 música" else "${p.tracks.size} músicas",
                    color = Sp.Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun SmartPlaylistList(list: List<SmartPlaylist>, onOpen: (SmartPlaylist) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        items(list.size, key = { list[it].id }) { i ->
            val p = list[i]
            val (c1, c2) = smartColors(p)
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(p) }.padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(56.dp).clip(RoundedCornerShape(4.dp))
                        .background(Brush.linearGradient(listOf(Color(c1), Color(c2)))),
                    contentAlignment = Alignment.Center,
                ) { Icon(smartIcon(p.kind), null, tint = Color.White, modifier = Modifier.size(28.dp)) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${if (p.tracks.size == 1) "1 música" else "${p.tracks.size} músicas"} • ${p.description}",
                        color = Sp.Dim, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

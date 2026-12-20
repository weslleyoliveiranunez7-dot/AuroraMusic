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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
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

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 4.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(greeting, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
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

@Composable
private fun GradientTile(icon: ImageVector, c1: Long, c2: Long) {
    Box(
        Modifier.size(56.dp).background(Brush.linearGradient(listOf(Color(c1), Color(c2)))),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp)) }
}

@Composable
private fun QuickTile(q: Quick, modifier: Modifier) {
    Row(
        modifier.height(56.dp).clip(RoundedCornerShape(4.dp)).background(Sp.Chip).clickable(onClick = q.onClick),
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
    Text(text, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp))
}

@Composable
private fun CoverRow(list: List<Track>, onPlay: (List<Track>, Int) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(list, key = { _, t -> t.id }) { i, t ->
            Column(Modifier.width(140.dp).clickable { onPlay(list, i) }) {
                TrackArtwork(t, 140.dp, 6.dp)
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
        Text("Buscar", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp))
        Row(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(8.dp)).background(Color.White),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = Color.Black, modifier = Modifier.padding(horizontal = 12.dp).size(24.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) Text("O que você quer ouvir?", color = Color(0xFF6A6A6A), fontSize = 16.sp, maxLines = 1)
                BasicTextField(
                    value = query, onValueChange = onQuery, singleLine = true,
                    textStyle = TextStyle(color = Color.Black, fontSize = 16.sp),
                    cursorBrush = SolidColor(Color.Black), modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQuery("") }) { Icon(Icons.Rounded.Close, "Limpar busca", tint = Color.Black) }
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

private val chipLabels = listOf("Músicas", "Curtidas", "Playlists", "Histórico")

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
) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        if (openPlaylist != null) {
            Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onOpenPlaylist(null) }) { Icon(Icons.Rounded.ArrowBack, "Voltar", tint = Color.White) }
                Text(openPlaylist.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                IconButton(onClick = { onDeletePlaylist(openPlaylist) }) { Icon(Icons.Rounded.Delete, "Excluir playlist", tint = Sp.Dim) }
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

                tracks.isEmpty() -> EmptyMessage(
                    when {
                        openPlaylist != null -> "Playlist vazia. Use ⋮ em uma música para adicionar."
                        chip == 1 -> "Toque no coração de uma música para curtir."
                        chip == 3 -> "O histórico aparece aqui depois que você tocar algo."
                        else -> "Nenhuma música encontrada."
                    },
                )

                else -> LibraryList(
                    tracks, currentMediaId, favorites, { onPlay(tracks, it) }, onFavorite, onMore,
                    header = { PlayHeader(tracks.size, { onPlay(tracks, 0) }, { onPlay(tracks.shuffled(), 0) }) },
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

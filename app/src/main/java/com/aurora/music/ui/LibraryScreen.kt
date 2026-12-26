package com.aurora.music.ui

import android.util.LruCache
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.data.PlaylistEntity
import com.aurora.music.library.Track
import com.aurora.music.ui.theme.Sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Lista de faixas estilo Spotify: capa quadrada pequena, título, artista, coração e menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryList(
    tracks: List<Track>,
    currentMediaId: String?,
    favoriteIds: Set<Long>,
    onTrackClick: (Int) -> Unit,
    onFavoriteClick: (Track) -> Unit,
    onMore: (Track) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    header: (@Composable () -> Unit)? = null,
) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = contentPadding) {
        if (header != null) item(key = "header", contentType = "header") { header() }
        itemsIndexed(tracks, key = { _, t -> t.id }, contentType = { _, _ -> "track" }) { index, track ->
            val current = track.id.toString() == currentMediaId
            val favorite = track.id in favoriteIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                    .background(if (current) Sp.Green.copy(alpha = .14f) else Color.Transparent)
                    .combinedClickable(onClick = { onTrackClick(index) }, onLongClick = { onMore(track) })
                    .padding(start = 8.dp, end = 0.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackArtwork(track, 54.dp, 10.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        track.title,
                        color = if (current) Sp.Green else Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                    SeloLocal(track)
                    Text(
                        listOfNotNull(track.artist, track.album).joinToString(" • ").ifEmpty { "Artista desconhecido" },
                        color = Sp.Dim,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    }
                }
                IconButton(onClick = { onFavoriteClick(track) }) {
                    Icon(
                        if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (favorite) "Remover dos favoritos" else "Favoritar",
                        tint = if (favorite) Sp.Green else Sp.Dim,
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(onClick = { onMore(track) }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Mais opções", tint = Sp.Dim, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlaylistList(
    playlists: List<PlaylistEntity>,
    counts: Map<Long, Int>,
    onOpen: (PlaylistEntity) -> Unit,
    onLongClick: (PlaylistEntity) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize()) {
        items(playlists, key = { it.id }) { p ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(onClick = { onOpen(p) }, onLongClick = { onLongClick(p) })
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(56.dp).clip(RoundedCornerShape(4.dp)).background(Sp.Chip),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.QueueMusic, null, tint = Sp.Dim, modifier = Modifier.size(28.dp)) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val n = counts[p.id] ?: 0
                    Text("Playlist • ${if (n == 1) "1 música" else "$n músicas"}", color = Sp.Dim, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun EmptyMessage(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = Sp.Dim, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(32.dp))
    }
}

/** Capa quadrada. Miniaturas pequenas, em cache; sem capa mostra o ícone de nota (como o Spotify). */
@Composable
fun TrackArtwork(track: Track?, size: Dp, corner: Dp = 4.dp) {
    val px = with(LocalDensity.current) { size.roundToPx() }
    val bmp by produceState<ImageBitmap?>(track?.let { ArtworkCache.get(it.id, px) }, track?.id, px) {
        value = if (track == null) null else ArtworkCache.get(track.id, px) ?: ArtworkCache.load(track, px)
    }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(corner)).background(Sp.Chip),
        contentAlignment = Alignment.Center,
    ) {
        val img = bmp
        if (img != null) {
            Image(img, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                filterQuality = androidx.compose.ui.graphics.FilterQuality.High)
        } else {
            Icon(Icons.Rounded.MusicNote, null, tint = Sp.Dim, modifier = Modifier.size(size / 2))
        }
    }
}

private object ArtworkCache {
    private val cache = LruCache<String, ImageBitmap>(com.aurora.music.Leve.cache(160))

    fun get(id: Long, px: Int): ImageBitmap? = cache.get("$id:$px")

    suspend fun load(track: Track, px: Int): ImageBitmap? {
        val path = track.coverUri?.path ?: return null
        val img = withContext(Dispatchers.IO) { decodeSampled(path, px)?.asImageBitmap() } ?: return null
        cache.put("${track.id}:$px", img)
        return img
    }
}

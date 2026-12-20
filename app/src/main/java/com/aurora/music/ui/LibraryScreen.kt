package com.aurora.music.ui

import android.os.Build
import android.util.LruCache
import android.util.Size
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
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.data.PlaylistEntity
import com.aurora.music.library.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Accent = Color(0xFFB794FF)
private val Pink = Color(0xFFFF5C8A)

/** Lista de faixas. Vive na camada de fundo: rola POR BAIXO das barras de vidro. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryList(
    tracks: List<Track>,
    currentMediaId: String?,
    favoriteIds: Set<Long>,
    contentPadding: PaddingValues,
    onTrackClick: (Int) -> Unit,
    onFavoriteClick: (Track) -> Unit,
    onTrackLongClick: (Track) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
        itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
            val current = track.id.toString() == currentMediaId
            val favorite = track.id in favoriteIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = { onTrackClick(index) },
                        onLongClick = { onTrackLongClick(track) },
                    )
                    .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackArtwork(track, 54.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        track.title,
                        color = if (current) Accent else Color.White,
                        fontSize = 16.sp,
                        fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(track.artist, track.album).joinToString(" • ").ifEmpty { "Artista desconhecido" },
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(formatTime(track.durationMs), color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
                IconButton(onClick = { onFavoriteClick(track) }) {
                    Icon(
                        if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (favorite) "Remover dos favoritos" else "Favoritar",
                        tint = if (favorite) Pink else Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(22.dp),
                    )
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
    contentPadding: PaddingValues,
    onOpen: (PlaylistEntity) -> Unit,
    onLongClick: (PlaylistEntity) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
        items(playlists, key = { it.id }) { p ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(onClick = { onOpen(p) }, onLongClick = { onLongClick(p) })
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF06B6D4), Color(0xFF7C3AED)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.QueueMusic, null, tint = Color.White, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        p.name,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val n = counts[p.id] ?: 0
                    Text(
                        if (n == 1) "1 música" else "$n músicas",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackArtwork(track: Track, size: Dp) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    val bitmap: State<ImageBitmap?> = produceState(
        initialValue = ArtworkCache.get(track.id),
        key1 = track.id,
    ) {
        if (value == null) value = ArtworkCache.load(context.contentResolver, track, px)
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF4C1D95), Color(0xFFBE185D)))),
        contentAlignment = Alignment.Center,
    ) {
        val img = bitmap.value
        if (img != null) {
            Image(img, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(24.dp))
        }
    }
}

/** Miniaturas já no tamanho da tela (nunca decodifica a capa cheia). */
private object ArtworkCache {
    private val cache = LruCache<Long, ImageBitmap>(120)
    private val missing = HashSet<Long>()

    fun get(id: Long): ImageBitmap? = cache.get(id)

    suspend fun load(resolver: android.content.ContentResolver, track: Track, px: Int): ImageBitmap? {
        if (Build.VERSION.SDK_INT < 29) return null
        synchronized(missing) { if (track.id in missing) return null }
        val bmp = withContext(Dispatchers.IO) {
            runCatching { resolver.loadThumbnail(track.uri, Size(px, px), null) }.getOrNull()
        }?.asImageBitmap()
        if (bmp != null) cache.put(track.id, bmp) else synchronized(missing) { missing += track.id }
        return bmp
    }
}

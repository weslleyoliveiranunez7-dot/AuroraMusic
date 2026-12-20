package com.aurora.music.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.aurora.music.library.Track
import com.aurora.music.online.VideoHost
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlaybackUiState(
    val hasMedia: Boolean = false,
    val isPlaying: Boolean = false,
    val mediaId: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeat: Int = Player.REPEAT_MODE_OFF,
)

/** A UI nunca fala com o ExoPlayer: só com este controlador (MediaController). */
class PlaybackController(context: Context) {

    private val appContext = context.applicationContext
    private var future: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = publish(player)
    }

    fun connect() {
        if (future != null) return
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val f = MediaController.Builder(appContext, token).buildAsync()
        future = f
        f.addListener({
            val c = runCatching { f.get() }.getOrNull() ?: return@addListener
            controller = c
            VideoHost.player = c
            c.addListener(listener)
            publish(c)
        }, ContextCompat.getMainExecutor(appContext))
    }

    fun release() {
        controller?.removeListener(listener)
        VideoHost.player = null
        future?.let { MediaController.releaseFuture(it) }
        controller = null
        future = null
    }

    /**
     * Toca a lista a partir de [startIndex], com metadados para notificação/Bluetooth.
     * Limita a fila enviada ao serviço (evita estourar o limite do Binder com
     * bibliotecas enormes). Na Fase 1B a fila passa a ser carregada pelo Room.
     */
    fun playQueue(tracks: List<Track>, startIndex: Int) {
        val c = controller ?: return
        if (tracks.isEmpty()) return
        val start = startIndex.coerceIn(0, tracks.lastIndex)
        val from = (start - 100).coerceAtLeast(0)
        val to = minOf(tracks.size, from + 400)
        val items = tracks.subList(from, to).map { t ->
            MediaItem.Builder()
                .setMediaId(t.id.toString())
                .setUri(t.uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(t.title)
                        .setArtist(t.artist)
                        .setAlbumTitle(t.album)
                        .setArtworkUri(t.artworkUri)
                        .build(),
                )
                .build()
        }
        c.setMediaItems(items, start - from, 0L)
        c.prepare()
        c.play()
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun next() { controller?.seekToNextMediaItem() }
    fun previous() { controller?.seekToPrevious() } // >3 s: volta ao início; senão, faixa anterior
    fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }
    fun seekTo(positionMs: Long) { controller?.seekTo(positionMs) }
    fun positionMs(): Long = controller?.currentPosition ?: 0L

    private fun publish(p: Player) {
        _state.value = PlaybackUiState(
            hasMedia = p.mediaItemCount > 0,
            isPlaying = p.isPlaying,
            mediaId = p.currentMediaItem?.mediaId?.takeIf { it.isNotEmpty() },
            title = p.mediaMetadata.title?.toString(),
            artist = p.mediaMetadata.artist?.toString(),
            durationMs = p.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L,
            shuffle = p.shuffleModeEnabled,
            repeat = p.repeatMode,
        )
    }
}

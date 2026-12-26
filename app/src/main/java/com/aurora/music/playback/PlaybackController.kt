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

data class QueueEntry(val index: Int, val title: String, val artist: String?, val current: Boolean)

/** A UI nunca fala com o ExoPlayer: só com este controlador (MediaController). */
class PlaybackController(context: Context) {

    private val appContext = context.applicationContext
    private var future: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    companion object {
        /** Instância conectada (a UI roda no mesmo processo). */
        @Volatile var instance: PlaybackController? = null
    }

    private val _queueTick = MutableStateFlow(0)
    /** Muda toda vez que a fila ou a faixa atual mudam. */
    val queueTick: StateFlow<Int> = _queueTick.asStateFlow()

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) { publish(player); _queueTick.value++ }
    }

    fun connect() {
        if (future != null) return
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val f = MediaController.Builder(appContext, token).buildAsync()
        future = f
        f.addListener({
            val c = runCatching { f.get() }.getOrNull() ?: return@addListener
            controller = c
            instance = this
            VideoHost.player = c
            c.addListener(listener)
            publish(c)
            setVideoTrackEnabled(true)
        }, ContextCompat.getMainExecutor(appContext))
    }

    fun release() {
        // App saiu da tela (tela apagada, outro app): sem imagem o som não depende do vídeo e gasta menos dados.
        setVideoTrackEnabled(false)
        controller?.removeListener(listener)
        VideoHost.player = null
        future?.let { MediaController.releaseFuture(it) }
        controller = null
        future = null
        if (instance === this) instance = null
    }

    /** Liga/desliga só a faixa de imagem do clipe (o player vive no mesmo processo, na thread principal). */
    private fun setVideoTrackEnabled(enabled: Boolean) {
        val p = PlaybackService.current ?: return
        runCatching {
            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !enabled)
                .build()
        }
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
    private fun itemOf(t: Track): MediaItem = MediaItem.Builder()
        .setMediaId(t.id.toString())
        .setUri(t.uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(t.title).setArtist(t.artist).setAlbumTitle(t.album).setArtworkUri(t.artworkUri)
                .build(),
        )
        .build()

    /** Toca logo depois da faixa atual (ou começa a tocar, se não há fila). */
    fun playNext(t: Track) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) { playQueue(listOf(t), 0); return }
        c.addMediaItem(c.currentMediaItemIndex + 1, itemOf(t))
    }

    /** Coloca no fim da fila. */
    fun addToQueue(t: Track) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) { playQueue(listOf(t), 0); return }
        c.addMediaItem(itemOf(t))
    }

    /** Na última faixa, junta à fila até 10 do mesmo artista ou gênero. */
    fun completarFila(biblioteca: List<Track>) {
        val c = controller ?: return
        if (!ExtraSettings.continuar || ExtraSettings.pauseAtEnd || c.repeatMode != Player.REPEAT_MODE_OFF) return
        if (c.mediaItemCount == 0 || c.hasNextMediaItem()) return
        val naFila = (0 until c.mediaItemCount).map { c.getMediaItemAt(it).mediaId }.toSet()
        val atual = biblioteca.firstOrNull { it.id.toString() == c.currentMediaItem?.mediaId }
        val artista = atual?.artist ?: c.mediaMetadata.artist?.toString()
        val livres = biblioteca.filter { it.id.toString() !in naFila }.shuffled()
        val doArtista = livres.filter { artista != null && it.artist == artista }.take(5)
        val doGenero = livres.filter { atual?.genre != null && it.genre == atual.genre && it !in doArtista }
        (doArtista + doGenero).take(10).forEach { c.addMediaItem(itemOf(it)) }
    }

    // ---------- Fila ----------
    fun queue(): List<QueueEntry> {
        val c = controller ?: return emptyList()
        return (0 until c.mediaItemCount).map { i ->
            val m = c.getMediaItemAt(i).mediaMetadata
            QueueEntry(i, m.title?.toString() ?: "Faixa sem título", m.artist?.toString(), i == c.currentMediaItemIndex)
        }
    }
    fun playIndex(i: Int) { controller?.let { it.seekTo(i, 0L); it.play() } }
    fun moveItem(from: Int, to: Int) { controller?.moveMediaItem(from, to) }
    fun removeItem(i: Int) { controller?.removeMediaItem(i) }
    fun shuffleUpcoming() {
        val c = controller ?: return
        val n = c.mediaItemCount
        for (i in (c.currentMediaItemIndex + 1) until n - 1) {
            val j = (i until n).random()
            if (j != i) c.moveMediaItem(j, i)
        }
    }
    fun clearUpcoming() {
        val c = controller ?: return
        val from = c.currentMediaItemIndex + 1
        if (from < c.mediaItemCount) c.removeMediaItems(from, c.mediaItemCount)
    }
    fun skipBy(ms: Long) { controller?.let { it.seekTo((it.currentPosition + ms).coerceAtLeast(0L)) } }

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

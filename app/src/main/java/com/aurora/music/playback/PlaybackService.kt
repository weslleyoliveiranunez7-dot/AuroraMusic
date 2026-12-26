@file:OptIn(UnstableApi::class)

package com.aurora.music.playback

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.compose.runtime.snapshotFlow
import com.aurora.music.widget.PandaWidget
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.aurora.music.data.AppDatabase
import com.aurora.music.data.HistoryEntity
import com.aurora.music.data.PlaybackStateEntity
import com.aurora.music.data.QueueItemEntity
import com.aurora.music.online.OnlineControls
import com.aurora.music.online.OnlineMediaSourceFactory
import com.aurora.music.online.OnlineSettings
import com.aurora.music.online.OnlineStore
import com.aurora.music.online.OnlineUris
import com.aurora.music.online.YouTube
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Dono do player e da sessão. Salva a fila/posição no Room e registra o histórico. */
class PlaybackService : MediaSessionService() {

    companion object {
        /** Player do serviço (mesmo processo) — usado pelo widget. */
        @Volatile var current: ExoPlayer? = null
    }

    private var session: MediaSession? = null
    private lateinit var player: ExoPlayer

    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val db get() = AppDatabase.get(this)

    private var effects: AudioEffectsEngine? = null
    private var lastLoggedId: Long? = null
    private var tickerJob: Job? = null

    // Reconexão automática (música online): tentativas, espera pela rede e pulo de faixas quebradas.
    private var retryAttempt = 0
    private var retryJob: Job? = null
    private var waitingForNetwork = false
    private var localSkips = 0
    private var stallJob: Job? = null
    private var stalls = 0
    private val connectivity by lazy { getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }

    private val netCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            mainScope.launch {
                val stuck = player.playWhenReady && player.playbackState == Player.STATE_IDLE && player.playerError != null
                if (waitingForNetwork || stuck) {
                    waitingForNetwork = false
                    resumePlayback()
                }
            }
        }
    }

    private fun hasNetwork(): Boolean {
        val cm = connectivity ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private val listener = object : Player.Listener {
        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) {
                saveQueue()
                savePosition()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            // música online presa carregando: pede um link novo e continua do mesmo ponto
            stallJob?.cancel()
            if (playbackState == Player.STATE_BUFFERING) stallJob = mainScope.launch {
                delay(12_000)
                val id = player.currentMediaItem?.localConfiguration?.uri?.let { OnlineUris.id(it) }
                if (id != null && player.playWhenReady && stalls < 3 && hasNetwork()) {
                    stalls++
                    YouTube.invalidate(id)
                    player.stop()
                    player.prepare()
                }
            }
            if (playbackState == Player.STATE_READY) {
                retryAttempt = 0
                waitingForNetwork = false
                localSkips = 0
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            retryJob?.cancel()
            retryAttempt = 0
            stalls = 0
            warmCache(mediaItem)
            // adianta a próxima: link e áudio já ficam prontos para a troca ser imediata
            if (player.hasNextMediaItem()) warmCache(player.getMediaItemAt(player.nextMediaItemIndex))
            maybeLogHistory()
            savePosition()
            ExtraSettings.clearLoop()
            updateWidget()
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) { updateWidget() }

        override fun onPlayerError(error: PlaybackException) {
            val item = player.currentMediaItem ?: return
            val isOnline = item.localConfiguration?.uri?.let { OnlineUris.id(it) } != null
            if (isOnline) scheduleRetry() else skipBroken()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updateWidget()
            if (isPlaying) {
                warmCache(player.currentMediaItem)
                maybeLogHistory()
                startTicker()
            } else {
                tickerJob?.cancel()
                savePosition()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(OnlineMediaSourceFactory(this))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            // Tela apagada: mantém CPU e Wi-Fi acordados enquanto toca (sem isso o Android corta a rede e a música para).
            .setWakeMode(C.WAKE_MODE_NETWORK)
            // Buffer maior: aguenta quedas curtas de internet sem engasgar.
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(30_000, 90_000, 700, 2_000)
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build(),
            )
            .build()
        player.addListener(listener)
        runCatching { connectivity?.registerDefaultNetworkCallback(netCallback) }
        AudioSettings.init(this)
        effects = AudioEffectsEngine(player, mainScope).also { it.start() }
        session = MediaSession.Builder(this, player).build()
        SleepTimer.attach(mainScope) { player.pause() }
        ExtraSettings.init(this)
        current = player
        mainScope.launch {
            snapshotFlow { ExtraSettings.speed to ExtraSettings.pitch }
                .collect { (sp, pt) -> player.playbackParameters = PlaybackParameters(sp, pt) }
        }
        mainScope.launch {
            snapshotFlow { ExtraSettings.pauseAtEnd }.collect { player.pauseAtEndOfMediaItems = it }
        }
        // Repetição A–B: só acorda rápido quando há um trecho marcado.
        mainScope.launch {
            while (isActive) {
                val a = ExtraSettings.loopA
                val b = ExtraSettings.loopB
                if (a >= 0 && b > a) {
                    delay(150)
                    if (player.isPlaying && player.currentPosition >= b) player.seekTo(a)
                } else {
                    delay(1_000)
                }
            }
        }
        restoreQueue()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        current = null
        retryJob?.cancel()
        runCatching { connectivity?.unregisterNetworkCallback(netCallback) }
        savePosition()
        effects?.release()
        effects = null
        SleepTimer.detach()
        tickerJob?.cancel()
        mainScope.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    private fun updateWidget() {
        PandaWidget.title = player.mediaMetadata.title?.toString() ?: "Panda Music"
        PandaWidget.artist = player.mediaMetadata.artist?.toString().orEmpty()
        PandaWidget.playing = player.isPlaying
        PandaWidget.refresh(this)
    }

    // ---------- Reconexão ----------

    /** Erro numa música online (rede caiu, link expirou...): espera um pouco, pede link novo e continua do mesmo ponto. */
    private fun scheduleRetry() {
        retryJob?.cancel()
        retryAttempt++
        player.currentMediaItem?.localConfiguration?.uri?.let { OnlineUris.id(it) }?.let { YouTube.invalidate(it) }
        retryJob = mainScope.launch {
            if (retryAttempt > 8 && hasNetwork()) {
                // Tem internet e continua falhando: essa faixa não abre. Segue para a próxima.
                retryAttempt = 0
                if (player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                    player.prepare()
                }
                return@launch
            }
            delay((1_000L shl (retryAttempt - 1).coerceAtMost(4)).coerceAtMost(15_000L))
            if (!hasNetwork()) {
                waitingForNetwork = true // o netCallback acorda quando a internet voltar
                return@launch
            }
            resumePlayback()
        }
    }

    private fun resumePlayback() {
        retryJob?.cancel()
        if (player.mediaItemCount == 0) return
        // O clipe é o que mais falha: depois de 2 tentativas, volta para só som.
        if (retryAttempt >= 2 && OnlineSettings.videoMode) {
            OnlineSettings.setVideoMode(false, apply = false)
            OnlineControls.apply(player, false)
        }
        val index = player.currentMediaItemIndex
        val pos = player.currentPosition.coerceAtLeast(0L)
        player.seekTo(index, pos)
        player.prepare() // playWhenReady continua como estava: se estava tocando, volta a tocar
    }

    /** Arquivo local sumiu/quebrou: pula para a próxima em vez de travar (no máximo 5 seguidas). */
    private fun skipBroken() {
        if (localSkips >= 5 || !player.hasNextMediaItem()) return
        localSkips++
        player.seekToNextMediaItem()
        player.prepare()
    }

    // ---------- Persistência ----------

    private fun restoreQueue() {
        mainScope.launch {
            val items = runCatching { db.queue().getQueue() }.getOrDefault(emptyList())
            // Se o usuário já tocou algo antes de a fila antiga carregar, não sobrescreve.
            if (items.isEmpty() || player.mediaItemCount > 0) return@launch
            val state = runCatching { db.queue().getState() }.getOrNull()
            val index = (state?.queueIndex ?: 0).coerceIn(0, items.lastIndex)
            player.setMediaItems(items.map { it.toMediaItem() }, index, state?.positionMs ?: 0L)
            player.prepare() // fica pausado; o usuário aperta play para retomar
        }
    }

    private fun saveQueue() {
        val entities = (0 until player.mediaItemCount).mapNotNull { i ->
            val item = player.getMediaItemAt(i)
            val uri = item.localConfiguration?.uri?.toString() ?: return@mapNotNull null
            val md = item.mediaMetadata
            QueueItemEntity(
                orderIndex = i,
                mediaId = item.mediaId,
                uri = uri,
                title = md.title?.toString(),
                artist = md.artist?.toString(),
                album = md.albumTitle?.toString(),
                artworkUri = md.artworkUri?.toString(),
            )
        }
        ioScope.launch { runCatching { db.queue().replaceQueue(entities) } }
    }

    private fun savePosition() {
        if (player.mediaItemCount == 0) return
        val state = PlaybackStateEntity(
            queueIndex = player.currentMediaItemIndex,
            positionMs = player.currentPosition.coerceAtLeast(0L),
        )
        ioScope.launch { runCatching { db.queue().saveState(state) } }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = mainScope.launch {
            while (isActive) {
                delay(10_000)
                savePosition()
            }
        }
    }

    /** Música online começou: baixa ela inteira para o cache automático (some sozinha quando passar do limite). */
    private fun warmCache(item: MediaItem?) {
        val id = item?.localConfiguration?.uri?.let { OnlineUris.id(it) } ?: return
        OnlineStore.warm(id)
    }

    private fun maybeLogHistory() {
        if (!player.playWhenReady) return
        val id = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        if (id == lastLoggedId) return
        lastLoggedId = id
        ioScope.launch {
            runCatching {
                db.history().insert(HistoryEntity(trackId = id, playedAt = System.currentTimeMillis()))
                db.history().trim()
            }
        }
    }
}

private fun QueueItemEntity.toMediaItem(): MediaItem =
    MediaItem.Builder()
        .setMediaId(mediaId)
        // Fila restaurada de músicas online segue o modo atual (só som / clipe), não o de quando foi salva.
        .setUri(
            Uri.parse(uri).let { u ->
                OnlineUris.id(u)?.let { OnlineUris.make(it, if (OnlineSettings.videoMode) 'm' else 'a') } ?: uri
            },
        )
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(artworkUri?.let { Uri.parse(it) })
                .build(),
        )
        .build()

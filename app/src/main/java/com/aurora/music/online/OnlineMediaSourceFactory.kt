@file:OptIn(UnstableApi::class)

package com.aurora.music.online

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy

/**
 * Músicas locais seguem pelo caminho normal do ExoPlayer; as aurora://yt/... passam pelas camadas de cache.
 * Modo vídeo (s=m): junta a imagem (s=v) com o som (s=a). O som vem primeiro para o item da fila continuar
 * com o id e os metadados da música.
 */
class OnlineMediaSourceFactory(context: Context) : MediaSource.Factory {
    private val local = DefaultMediaSourceFactory(context)
    // 8 tentativas por trecho (o padrão são 3): quedas curtas de internet não derrubam a música.
    private val online by lazy {
        ProgressiveMediaSource.Factory(OnlineStore.playbackFactory())
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(8))
    }

    override fun setDrmSessionManagerProvider(provider: DrmSessionManagerProvider): MediaSource.Factory {
        local.setDrmSessionManagerProvider(provider)
        return this
    }

    override fun setLoadErrorHandlingPolicy(policy: LoadErrorHandlingPolicy): MediaSource.Factory {
        local.setLoadErrorHandlingPolicy(policy)
        online.setLoadErrorHandlingPolicy(policy)
        return this
    }

    override fun getSupportedTypes(): IntArray = local.supportedTypes

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val uri = mediaItem.localConfiguration?.uri
        val id = uri?.let { OnlineUris.id(it) } ?: return local.createMediaSource(mediaItem)
        val audio = online.createMediaSource(mediaItem.buildUpon().setUri(OnlineUris.make(id, 'a')).build())
        if (OnlineUris.variant(uri) != "m") return audio
        // Cada qualidade tem sua própria entrada no cache: misturar pedaços de arquivos diferentes corrompe o vídeo.
        val quality = if (com.aurora.music.Economia.on) 360 else 480
        val video = online.createMediaSource(
            MediaItem.Builder().setUri(OnlineUris.make(id, 'v'))
                .setCustomCacheKey("${OnlineUris.make(id, 'v')}&h=$quality").build(),
        )
        return MergingMediaSource(audio, video)
    }
}

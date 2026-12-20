package com.aurora.music.online

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.Player

/** Ponte entre a UI e o player (mesmo processo): o PlayerView desenha o clipe a partir daqui. */
object VideoHost {
    var player by mutableStateOf<Player?>(null)
    /** true enquanto a tela de descanso é dona da imagem do clipe. */
    var ambientActive by mutableStateOf(false)
}

/** Endereços internos das músicas online: aurora://yt/<id>?s=a (só som) | v (só imagem) | m (som + imagem). */
object OnlineUris {
    fun make(id: String, s: Char) = "aurora://yt/$id?s=$s"
    fun id(uri: Uri): String? = if (uri.scheme == "aurora") uri.lastPathSegment else null
    fun variant(uri: Uri): String? = uri.getQueryParameter("s")
}

object OnlineControls {
    /** Troca TODAS as músicas online da fila entre "só som" e "som + clipe", mantendo a posição. */
    fun apply(player: Player, video: Boolean) {
        val cur = player.currentMediaItemIndex
        val pos = player.currentPosition
        var currentOnline = false
        for (i in 0 until player.mediaItemCount) {
            val item = player.getMediaItemAt(i)
            val id = item.localConfiguration?.uri?.let { OnlineUris.id(it) } ?: continue
            player.replaceMediaItem(i, item.buildUpon().setUri(OnlineUris.make(id, if (video) 'm' else 'a')).build())
            if (i == cur) currentOnline = true
        }
        if (currentOnline) player.seekTo(cur, pos)
    }
}

object OnlineSettings {
    private var prefs: SharedPreferences? = null
    private val videoState = mutableStateOf(false)
    private val musicOnlyState = mutableStateOf(true)
    private val syncedOnlyState = mutableStateOf(true)
    private val skipFolderState = mutableStateOf(false)

    val videoMode: Boolean get() = videoState.value
    val musicOnly: Boolean get() = musicOnlyState.value
    val syncedOnly: Boolean get() = syncedOnlyState.value
    val skipFolder: Boolean get() = skipFolderState.value
    /** Limite do cache automático em MB (vale na próxima abertura do app). */
    var cacheMb: Int
        get() = prefs?.getInt("cacheMb", 1024) ?: 1024
        set(v) { prefs?.edit()?.putInt("cacheMb", v)?.apply() }

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences("online", Context.MODE_PRIVATE)
        prefs = p
        videoState.value = p.getBoolean("video", false)
        musicOnlyState.value = p.getBoolean("musicOnly", true)
        syncedOnlyState.value = p.getBoolean("syncedOnly", true)
        skipFolderState.value = p.getBoolean("skipFolder", false)
    }

    fun setVideoMode(on: Boolean, apply: Boolean = true) {
        videoState.value = on
        prefs?.edit()?.putBoolean("video", on)?.apply()
        if (apply) VideoHost.player?.let { OnlineControls.apply(it, on) }
    }

    fun setMusicOnly(v: Boolean) { musicOnlyState.value = v; prefs?.edit()?.putBoolean("musicOnly", v)?.apply() }
    fun setSyncedOnly(v: Boolean) { syncedOnlyState.value = v; prefs?.edit()?.putBoolean("syncedOnly", v)?.apply() }
    fun setSkipFolder(v: Boolean) { skipFolderState.value = v; prefs?.edit()?.putBoolean("skipFolder", v)?.apply() }
}

package com.aurora.music.ui

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.aurora.music.library.Track
import com.aurora.music.playback.PlaybackController
import kotlinx.coroutines.delay

/** Trecho de 15 s. Não toca por cima de uma música que já está tocando. */
@Composable
fun Previa(track: Track, onFim: () -> Unit) {
    val context = LocalContext.current
    val fim by rememberUpdatedState(onFim)
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    DisposableEffect(track.id) { onDispose { player?.release(); player = null } }
    LaunchedEffect(track.id) {
        if (PlaybackController.instance?.state?.value?.isPlaying != true) {
            player = ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(track.uri), 30_000L)
                volume = 0.7f
                prepare()
                play()
            }
            delay(15_000)
        }
        fim()
    }
}

/** Nomes ainda não marcados na lista de desejos do perfil. */
object Desejos {
    var nomes by mutableStateOf<List<String>>(emptyList())

    fun carregar(c: Context) {
        val arquivo = com.aurora.music.ui.addons.Profiles.name("desejos")
        nomes = runCatching {
            val a = org.json.JSONArray(c.getSharedPreferences(arquivo, 0).getString("list", "[]"))
            (0 until a.length()).map { a.getJSONObject(it) }.filter { !it.getBoolean("feito") }.map { it.getString("nome") }
        }.getOrDefault(emptyList())
    }

    fun tem(vararg textos: String?) = nomes.any { n -> n.length >= 3 && textos.any { it?.contains(n, ignoreCase = true) == true } }
}

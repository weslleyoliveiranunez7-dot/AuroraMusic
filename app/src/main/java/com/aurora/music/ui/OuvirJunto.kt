package com.aurora.music.ui

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.aurora.music.library.Track
import com.aurora.music.online.OnlineStore
import com.aurora.music.online.YouTube
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Sala pelo ntfy.sh (serviço público gratuito): só vão o nome da música, o artista e o ponto. */
object Junto {
    var code by mutableStateOf("")
    var host by mutableStateOf(false)
    fun url() = "https://ntfy.sh/pandaplay-junto-$code"
}

@Composable
fun JuntoSync(
    tracks: List<Track>, track: Track?, playing: Boolean, position: () -> Long,
    onPlay: (List<Track>, Int) -> Unit, onToggle: () -> Unit, onSeek: (Long) -> Unit,
) {
    val library by rememberUpdatedState(tracks)
    val current by rememberUpdatedState(track)
    val isPlaying by rememberUpdatedState(playing)
    val play by rememberUpdatedState(onPlay)
    val toggle by rememberUpdatedState(onToggle)
    val seek by rememberUpdatedState(onSeek)
    val code = Junto.code
    if (code.isEmpty()) return

    if (Junto.host) LaunchedEffect(code, track?.id, playing) {
        val t = track ?: return@LaunchedEffect
        delay(1_000) // junta trocas rápidas numa mensagem só
        val body = JSONObject().put("title", t.title).put("artist", t.artist.orEmpty())
            .put("pos", position()).put("playing", playing).put("ts", System.currentTimeMillis()).toString()
        withContext(Dispatchers.IO) {
            runCatching {
                val c = URL(Junto.url()).openConnection() as HttpURLConnection
                c.requestMethod = "POST"
                c.doOutput = true
                c.outputStream.use { it.write(body.toByteArray()) }
                c.responseCode
                c.disconnect()
            }
        }
    } else LaunchedEffect(code) {
        while (isActive) {
            runCatching {
                val c = URL(Junto.url() + "/json?since=latest").openConnection() as HttpURLConnection
                c.readTimeout = 60_000
                val reader = withContext(Dispatchers.IO) { c.inputStream.bufferedReader() }
                try {
                    while (isActive) {
                        val line = withContext(Dispatchers.IO) { reader.readLine() } ?: break
                        val event = JSONObject(line)
                        if (event.optString("event") != "message") continue
                        val m = JSONObject(event.getString("message"))
                        val title = m.getString("title")
                        val artist = m.getString("artist")
                        if (!current?.title.equals(title, true)) {
                            val found = library.firstOrNull { it.title.equals(title, true) && it.artist.orEmpty().equals(artist, true) }
                                ?: withContext(Dispatchers.IO) { YouTube.search("$title $artist")?.firstOrNull() }
                                    ?.let { OnlineStore.register(listOf(it)); OnlineStore.toTrack(it) }
                            if (found == null) continue
                            play(listOf(found), 0)
                            delay(2_500)
                        }
                        val on = m.getBoolean("playing")
                        val late = if (on) (System.currentTimeMillis() - m.getLong("ts")).coerceAtLeast(0) else 0
                        seek(m.getLong("pos") + late)
                        if (on != isPlaying) toggle()
                    }
                } finally {
                    c.disconnect()
                }
            }
            delay(5_000)
        }
    }
}

@Composable
fun JuntoDialog(onClose: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { com.aurora.music.ui.Escurecer(); Text("Ouvir junto") },
        text = {
            androidx.compose.foundation.layout.Column {
                if (Junto.code.isEmpty()) {
                    TextButton(modifier = Modifier.tvFocus(), onClick = {
                        Junto.host = true
                        Junto.code = (1..8).map { "abcdefghjkmnpqrstuvwxyz23456789".random() }.joinToString("")
                    }) { Text("Criar sala") }
                    OutlinedTextField(typed, { typed = it.lowercase().filter(Char::isLetterOrDigit).take(8) }, singleLine = true, label = { Text("Código do amigo") })
                    TextButton(modifier = Modifier.tvFocus(), enabled = typed.length == 8, onClick = { Junto.host = false; Junto.code = typed }) { Text("Entrar") }
                } else {
                    Text(if (Junto.host) "Passe este código: ${Junto.code}\nDepois que o amigo entrar, pause e toque de novo." else "Ouvindo a sala ${Junto.code}")
                    TextButton(modifier = Modifier.tvFocus(), onClick = { Junto.code = "" }) { Text("Sair da sala") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Fechar") } },
    )
}

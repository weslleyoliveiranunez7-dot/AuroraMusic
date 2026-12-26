package com.aurora.music.ui

import android.content.Context
import android.widget.Toast
import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@Keep
class CastOptionsProvider : OptionsProvider {
    override fun getCastOptions(context: Context): CastOptions =
        CastOptions.Builder().setReceiverApplicationId(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID).build()

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}

private var noAr by mutableStateOf<Dlna.Aparelho?>(null)

/** Botão que manda o vídeo atual para um Chromecast. Só links http. */
@Suppress("DEPRECATION")
@Composable
fun CastButton(url: String, title: String, onSent: () -> Unit = {}, position: () -> Long = { 0L }, tipo: String? = null, headers: Map<String, String> = emptyMap()) {
    if (!url.startsWith("http")) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cast = remember { runCatching { CastContext.getSharedInstance(context.applicationContext) }.getOrNull() }
    var open by remember { mutableStateOf(false) }
    TextButton(modifier = Modifier.tvFocus(), onClick = { open = true }) { Text("Transmitir", color = Color.White) }
    val prefs = remember { context.getSharedPreferences("transmitir", 0) }
    var controle by remember { mutableStateOf<Dlna.Aparelho?>(null) }
    controle?.let { a ->
        var vol by remember { mutableFloatStateOf(30f) }
        fun mandar(f: () -> Unit) { scope.launch(Dispatchers.IO) { f() } }
        AlertDialog(
            onDismissRequest = { controle = null },
            title = { com.aurora.music.ui.Escurecer(); Text(a.nome) },
            text = {
                androidx.compose.foundation.layout.Column {
                    androidx.compose.foundation.layout.Row {
                        TextButton(modifier = Modifier.tvFocus(), onClick = { mandar { Dlna.pausar(a) } }) { Text("⏸ Pausar") }
                        TextButton(modifier = Modifier.tvFocus(), onClick = { mandar { Dlna.continuar(a) } }) { Text("▶ Continuar") }
                    }
                    if (a.som != null) {
                        Text("Volume")
                        Slider(vol, { vol = it }, valueRange = 0f..100f, onValueChangeFinished = { val v = vol.toInt(); mandar { Dlna.volume(a, v) } })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { controle = null }) { Text("Fechar") } },
        )
    }
    if (!open) return
    val router = remember { MediaRouter.getInstance(context) }
    val selector = remember {
        MediaRouteSelector.Builder().addControlCategory(CastMediaControlIntent.categoryForCast(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID)).build()
    }
    var routes by remember { mutableStateOf<List<MediaRouter.RouteInfo>>(emptyList()) }
    DisposableEffect(Unit) {
        val callback = object : MediaRouter.Callback() {}
        router.addCallback(selector, callback, MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY or MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN)
        onDispose { router.removeCallback(callback) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            routes = if (cast == null) emptyList() else router.routes.filter { !it.isDefault && it.matchesSelector(selector) }
            delay(1_000)
        }
    }
    var dlna by remember { mutableStateOf<List<Dlna.Aparelho>?>(null) }
    var busca by remember { mutableIntStateOf(0) }
    LaunchedEffect(busca) {
        dlna = null
        dlna = withContext(Dispatchers.IO) { Dlna.procurar() }
    }
    // olha só o caminho: links com ?token= continuam reconhecidos
    val caminho = url.substringBefore('?').substringBefore('#').lowercase()
    val type = tipo ?: when (caminho.substringAfterLast('.')) {
        "m3u8" -> "application/x-mpegURL"
        "mpd" -> "application/dash+xml"
        "ts" -> "video/mp2t"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "mp3" -> "audio/mpeg"
        "m4a", "aac" -> "audio/mp4"
        else -> "video/mp4"
    }
    fun enviarDlna(a: Dlna.Aparelho) {
        val onde = position()
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                // TVs antigas não abrem HTTPS: o celular repassa. Listas (HLS/DASH) vão direto.
                val direto = ServidorLocal.ehMeu(url) || type == "application/x-mpegURL" || type == "application/dash+xml"
                val link = if (direto) url else ServidorLocal.publicar(context, android.net.Uri.parse(url), type, headers)?.first ?: url
                Dlna.tocar(a, link, title, type, onde)
            }
            if (ok) {
                prefs.edit().putString("ultimo", a.nome).apply()
                controle = a
                noAr = a
            } else Toast.makeText(context, "A TV recusou este vídeo", Toast.LENGTH_SHORT).show()
            open = false
        }
    }
    fun send(route: MediaRouter.RouteInfo) {
        val sessoes = cast?.sessionManager ?: return
        scope.launch {
            router.selectRoute(route)
            prefs.edit().putString("ultimo", route.name).apply()
            var tries = 0
            while (sessoes.currentCastSession?.remoteMediaClient == null && tries++ < 30) delay(500)
            val client = sessoes.currentCastSession?.remoteMediaClient
            if (client == null) Toast.makeText(context, "Não consegui conectar", Toast.LENGTH_SHORT).show()
            else {
                val meta = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply { putString(MediaMetadata.KEY_TITLE, title) }
                val info = MediaInfo.Builder(url).setContentType(type).setStreamType(MediaInfo.STREAM_TYPE_BUFFERED).setMetadata(meta).build()
                client.load(MediaLoadRequestData.Builder().setMediaInfo(info).setCurrentTime(position()).setAutoplay(true).build())
                onSent()
            }
            open = false
        }
    }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { com.aurora.music.ui.Escurecer(); Text("Transmitir para") },
        text = {
            androidx.compose.foundation.layout.Column {
                if (routes.isEmpty() && dlna?.isEmpty() == true) Text("Nada encontrado. Confira se o celular e a TV estão no mesmo Wi-Fi.")
                noAr?.let { a -> TextButton(modifier = Modifier.tvFocus(), onClick = { controle = a; open = false }) { Text("Pausar e volume: ${a.nome}") } }
                if (dlna == null) Text("Procurando…")
                routes.sortedByDescending { it.name == prefs.getString("ultimo", null) }.forEach { r -> TextButton(modifier = Modifier.tvFocus(), onClick = { send(r) }) { Text("${r.name} (Chromecast)") } }
                dlna?.sortedByDescending { it.nome == prefs.getString("ultimo", null) }?.forEach { a -> TextButton(modifier = Modifier.tvFocus(), onClick = { enviarDlna(a) }) { Text("${a.nome} (DLNA)") } }
                if (dlna != null) TextButton(modifier = Modifier.tvFocus(), onClick = { busca++ }) { Text("Procurar de novo") }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text("Fechar") } },
    )
}

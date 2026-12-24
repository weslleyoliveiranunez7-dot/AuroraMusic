package com.aurora.music.ui

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.aurora.music.library.Track
import com.aurora.music.online.OnlineUris
import com.aurora.music.online.YouTube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.*
import kotlin.concurrent.thread

/** Entrega um arquivo do aparelho para a TV pela rede Wi-Fi. Só o link sorteado funciona. */
object ServidorLocal {
    private var server: ServerSocket? = null
    @Volatile private var atual: Pair<String, Uri>? = null
    @Volatile private var tipo = "audio/mpeg"

    fun publicar(c: Context, uri: Uri): Pair<String, String>? = runCatching {
        val app = c.applicationContext
        val ip = NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && (it.name.startsWith("wlan") || it.name.startsWith("eth")) }
            .flatMap { it.inetAddresses.toList() }.first { it is Inet4Address }.hostAddress
        tipo = app.contentResolver.getType(uri) ?: "audio/mpeg"
        val chave = "/" + java.util.UUID.randomUUID()
        atual = chave to uri
        val s = server ?: ServerSocket(0).also { novo ->
            server = novo
            thread(isDaemon = true) { while (true) { val k = novo.accept(); thread { runCatching { atender(app, k) }; k.close() } } }
        }
        "http://$ip:${s.localPort}$chave" to tipo
    }.getOrNull()

    private fun atender(c: Context, k: Socket) {
        val r = k.getInputStream().bufferedReader()
        val pedido = r.readLine().orEmpty().split(' ')
        var faixa: String? = null
        while (true) { val l = r.readLine(); if (l.isNullOrEmpty()) break; if (l.startsWith("Range:", true)) faixa = l.substringAfter('=') }
        val (chave, uri) = atual ?: return
        if (pedido.getOrNull(1) != chave) return
        c.contentResolver.openAssetFileDescriptor(uri, "r")?.use { fd ->
            val total = fd.length
            if (total <= 0) return
            val ini = faixa?.substringBefore('-')?.toLongOrNull()?.coerceIn(0, total - 1) ?: 0L
            val fim = faixa?.substringAfter('-')?.toLongOrNull()?.coerceIn(ini, total - 1) ?: (total - 1)
            val out = k.getOutputStream()
            out.write(("HTTP/1.1 ${if (faixa != null) "206 Partial Content" else "200 OK"}\r\nContent-Type: $tipo\r\nAccept-Ranges: bytes\r\n" +
                (if (faixa != null) "Content-Range: bytes $ini-$fim/$total\r\n" else "") +
                "Content-Length: ${fim - ini + 1}\r\nConnection: close\r\n\r\n").toByteArray())
            if (pedido[0] == "HEAD") return
            fd.createInputStream().use { e ->
                e.channel.position(fd.startOffset + ini)
                var falta = fim - ini + 1
                val b = ByteArray(65536)
                while (falta > 0) { val n = e.read(b, 0, minOf(falta, b.size.toLong()).toInt()); if (n < 0) break; out.write(b, 0, n); falta -= n }
            }
        }
    }
}

@Composable
fun TransmitirFaixa(track: Track, onSent: () -> Unit, position: () -> Long) {
    val c = LocalContext.current
    val alvo by produceState<Pair<String, String>?>(null, track.uri) {
        value = null
        value = withContext(Dispatchers.IO) {
            val id = OnlineUris.id(track.uri)
            if (id == null) ServidorLocal.publicar(c, track.uri)
            else runCatching {
                val s = YouTube.streams(id)!!
                if (OnlineUris.variant(track.uri) == "v") s.video!! to "video/mp4" else s.audio!! to "audio/mp4"
            }.getOrNull()
        }
    }
    alvo?.let { (url, t) -> CastButton(url, track.title, onSent, position, t) }
}

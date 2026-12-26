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
    @Volatile private var cabecalhos = emptyMap<String, String>()
    @Volatile private var ultimo = ""

    /** true se o link já é o do próprio celular (não repassar duas vezes). */
    fun ehMeu(url: String) = url == ultimo

    fun publicar(c: Context, uri: Uri, mime: String? = null, headers: Map<String, String> = emptyMap()): Pair<String, String>? = runCatching {
        cabecalhos = headers
        val app = c.applicationContext
        val ip = NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && (it.name.startsWith("wlan") || it.name.startsWith("eth")) }
            .flatMap { it.inetAddresses.toList() }.first { it is Inet4Address }.hostAddress
        tipo = mime ?: app.contentResolver.getType(uri) ?: "audio/mpeg"
        val chave = "/" + java.util.UUID.randomUUID()
        atual = chave to uri
        val s = server ?: ServerSocket(0).also { novo ->
            server = novo
            thread(isDaemon = true) { while (true) { val k = novo.accept(); thread { runCatching { atender(app, k) }; k.close() } } }
        }
        ultimo = "http://$ip:${s.localPort}$chave"
        ultimo to tipo
    }.getOrNull()

    /** Filmes, IPTV e outros links: repassa como o servidor responder, com os cabeçalhos do addon. */
    private fun encaminhar(url: String, faixa: String?, soCabecalho: Boolean, k: Socket) {
        val con = URL(url).openConnection() as HttpURLConnection
        try {
            con.connectTimeout = 10_000
            con.readTimeout = 30_000
            if (url.contains("googlevideo.com")) con.setRequestProperty("User-Agent", YouTube.userAgentFor(url))
            cabecalhos.forEach { (n, v) -> con.setRequestProperty(n, v) }
            if (faixa != null) con.setRequestProperty("Range", "bytes=$faixa")
            val codigo = con.responseCode
            if (codigo != 200 && codigo != 206) return
            val tamanho = con.getHeaderField("Content-Length")
            val trecho = con.getHeaderField("Content-Range")
            val out = k.getOutputStream()
            out.write(("HTTP/1.1 $codigo ${if (codigo == 206) "Partial Content" else "OK"}\r\nContent-Type: $tipo\r\n" +
                (if (tamanho != null) "Content-Length: $tamanho\r\n" else "") +
                (if (trecho != null) "Content-Range: $trecho\r\n" else "") +
                "Accept-Ranges: bytes\r\ntransferMode.dlna.org: Streaming\r\nConnection: close\r\n\r\n").toByteArray())
            if (!soCabecalho) con.inputStream.use { it.copyTo(out) }
        } finally {
            con.disconnect()
        }
    }

    /** Música online: o celular baixa do YouTube (em pedaços) e entrega à TV por HTTP simples. */
    private fun repassar(url: String, faixa: String?, soCabecalho: Boolean, k: Socket) {
        val total = Uri.parse(url).takeIf { it.host?.endsWith("googlevideo.com") == true }?.getQueryParameter("clen")?.toLongOrNull()
        if (total == null) {
            encaminhar(url, faixa, soCabecalho, k)
            return
        }
        val ini = faixa?.substringBefore('-')?.toLongOrNull()?.coerceIn(0, total - 1) ?: 0L
        val fim = faixa?.substringAfter('-')?.toLongOrNull()?.coerceIn(ini, total - 1) ?: (total - 1)
        val out = k.getOutputStream()
        out.write(("HTTP/1.1 ${if (faixa != null) "206 Partial Content" else "200 OK"}\r\nContent-Type: $tipo\r\nAccept-Ranges: bytes\r\n" +
            (if (faixa != null) "Content-Range: bytes $ini-$fim/$total\r\n" else "") +
            "transferMode.dlna.org: Streaming\r\nContent-Length: ${fim - ini + 1}\r\nConnection: close\r\n\r\n").toByteArray())
        if (soCabecalho) return
        var pos = ini
        while (pos <= fim) {
            val ate = minOf(pos + 2L * 1024 * 1024 - 1, fim)
            val con = URL(url).openConnection() as HttpURLConnection
            con.connectTimeout = 10_000
            con.readTimeout = 15_000
            con.setRequestProperty("User-Agent", YouTube.userAgentFor(url))
            con.setRequestProperty("Range", "bytes=$pos-$ate")
            try {
                if (con.responseCode != 206) {
                    if (con.responseCode == 403 || con.responseCode == 410) YouTube.reject(url)
                    return
                }
                val n = con.inputStream.use { it.copyTo(out) }
                if (n <= 0) return
                pos += n
            } finally {
                con.disconnect()
            }
        }
    }

    private fun atender(c: Context, k: Socket) {
        val r = k.getInputStream().bufferedReader()
        val pedido = r.readLine().orEmpty().split(' ')
        var faixa: String? = null
        while (true) { val l = r.readLine(); if (l.isNullOrEmpty()) break; if (l.startsWith("Range:", true)) faixa = l.substringAfter('=') }
        val (chave, uri) = atual ?: return
        if (pedido.getOrNull(1) != chave) return
        if (uri.scheme?.startsWith("http") == true) {
            repassar(uri.toString(), faixa, pedido[0] == "HEAD", k)
            return
        }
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
                // Clipe: usa o arquivo que já vem com imagem e som juntos; se não houver, vai só o áudio.
                val junto = s.muxed.takeIf { OnlineUris.variant(track.uri) != "a" }
                val (link, mime) = if (junto != null) junto to "video/mp4" else s.audio to "audio/mp4"
                ServidorLocal.publicar(c, Uri.parse(link), mime)!!
            }.getOrNull()
        }
    }
    alvo?.let { (url, t) -> CastButton(url, track.title, onSent, position, t) }
}

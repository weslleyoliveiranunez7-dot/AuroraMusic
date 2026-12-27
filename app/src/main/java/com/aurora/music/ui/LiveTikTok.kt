package com.aurora.music.ui

import android.net.Uri
import android.os.Handler
import android.os.Looper
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface EventoLive {
    class Comentario(val id: String, val nome: String, val texto: String) : EventoLive
    class Social(val id: String, val nome: String) : EventoLive
    class Curtida(val id: String, val quantas: Int) : EventoLive
    class Presente(val id: String, val nome: String, val diamantes: Int, val quantos: Int) : EventoLive
}

/** Comentários, curtidas e presentes de uma live pelo WebSocket do Euler Stream (serviço não oficial). */
class LiveTikTok(
    private val aoEvento: (EventoLive) -> Unit,
    private val aoEstado: (String) -> Unit,
) {
    private val tela = Handler(Looper.getMainLooper())
    private val http = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).build()
    private var ws: WebSocket? = null

    fun conectar(usuario: String, chave: String) {
        desconectar()
        val url = "wss://ws.eulerstream.com?uniqueId=" + Uri.encode(usuario.trim().removePrefix("@")) +
            "&apiKey=" + Uri.encode(chave.trim()) + "&schemaVersion=v1"
        abrir(url)
    }

    private fun abrir(url: String) {
        aoEstado("Conectando…")
        ws = http.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            // tudo volta para a thread da tela; respostas de conexões antigas são ignoradas
            fun naTela(w: WebSocket, f: () -> Unit) { tela.post { if (w === ws) f() } }

            override fun onOpen(webSocket: WebSocket, response: Response) = naTela(webSocket) { aoEstado("Live conectada") }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val eventos = runCatching { ler(text) }.getOrDefault(emptyList())
                naTela(webSocket) { eventos.forEach(aoEvento) }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                naTela(webSocket) {
                    when (code) {
                        4404 -> aoEstado("Esse perfil não está ao vivo")
                        4005 -> aoEstado("A live acabou")
                        4401 -> aoEstado("Chave ou @ inválido")
                        4429 -> aoEstado("Limite do plano atingido")
                        else -> religar(webSocket, url)
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = naTela(webSocket) {
                if (response?.code == 401 || response?.code == 403) aoEstado("Chave recusada") else religar(webSocket, url)
            }
        })
    }

    private fun religar(velho: WebSocket, url: String) {
        aoEstado("Live caiu, reconectando…")
        tela.postDelayed({ if (velho === ws) abrir(url) }, 5000)
    }

    fun desconectar() {
        ws?.close(1000, null)
        ws = null
    }

    private fun ler(texto: String): List<EventoLive> {
        val raiz = JSONObject(texto)
        val lista = raiz.optJSONArray("messages") ?: return listOfNotNull(um(raiz))
        return (0 until lista.length()).mapNotNull { i -> lista.optJSONObject(i)?.let(::um) }
    }

    private fun um(m: JSONObject): EventoLive? {
        val d = m.optJSONObject("data") ?: return null
        val u = d.optJSONObject("user") ?: return null
        val id = u.optString("uniqueId").ifEmpty { u.optString("userId") }
        if (id.isEmpty()) return null
        return when (m.optString("type")) {
            "WebcastChatMessage" -> EventoLive.Comentario(
                id, u.optString("nickname").ifEmpty { id }, d.optString("comment").ifEmpty { d.optString("content") },
            )
            // seguir ou compartilhar
            "WebcastSocialMessage" -> EventoLive.Social(id, u.optString("nickname").ifEmpty { id })
            "WebcastLikeMessage" -> EventoLive.Curtida(id, d.optInt("likeCount", d.optInt("count", 1)).coerceIn(1, 500))
            "WebcastGiftMessage" -> {
                val g = d.optJSONObject("giftDetails") ?: d.optJSONObject("gift") ?: JSONObject()
                val tipo = g.optInt("giftType", g.optInt("type"))
                val fim = d.optInt("repeatEnd") == 1 || d.optBoolean("repeatEnd")
                // presente em sequência (rosa, rosa, rosa…) só conta quando a sequência acaba
                if (tipo == 1 && !fim) null
                else EventoLive.Presente(id, u.optString("nickname").ifEmpty { id }, g.optInt("diamondCount", g.optInt("diamond_count", 1)), d.optInt("repeatCount", 1).coerceAtLeast(1))
            }
            else -> null
        }
    }
}

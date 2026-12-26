package com.aurora.music.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.aurora.music.library.Track
import com.aurora.music.playback.PlaybackController
import org.json.JSONArray
import org.json.JSONObject
import java.net.*
import java.util.concurrent.Executors

/** Servidor web mínimo do Modo Festa: só funciona no mesmo Wi-Fi e enquanto a tela está aberta. */
class FestaServer(context: Context, private val tracks: List<Track>, private val onChange: () -> Unit) {
    class Jogador(val nome: String, var pontos: Int = 0)

    private val main = Handler(Looper.getMainLooper())
    private val page = context.assets.open("festa.html").readBytes()
    private val pool = Executors.newFixedThreadPool(8)
    private var socket: ServerSocket? = null
    private val key = (1000..9999).random().toString()

    val jogadores = LinkedHashMap<String, Jogador>()
    var modo = "fila"
        private set
    var aviso = "Escolham as músicas!"
        private set
    var opcoes = listOf<String>()
        private set
    private var certa = -1
    private var impostor = ""
    private var palavra = ""
    private val respostas = LinkedHashMap<String, String>()
    private val pular = HashSet<String>()
    private var categoria = ""
    var tocando = ""
        private set
    private var aberta = false
    private var rodada = 0

    fun start(): String? {
        val ip = NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }.firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
            ?.hostAddress ?: return null
        val s = runCatching { ServerSocket(8765) }.getOrElse { ServerSocket(0) }
        socket = s
        Thread {
            while (!s.isClosed) runCatching {
                val c = s.accept()
                pool.execute { runCatching { handle(c) } }
            }
        }.start()
        return "http://$ip:${s.localPort}/?k=$key"
    }

    fun stop() {
        runCatching { socket?.close() }
        pool.shutdownNow()
    }

    private fun handle(c: Socket) = c.use {
        c.soTimeout = 4000
        val line = c.getInputStream().bufferedReader().readLine() ?: return@use
        val target = line.split(" ").getOrNull(1)?.take(600) ?: return@use
        val q = target.substringAfter('?', "").split('&').associate {
            it.substringBefore('=') to URLDecoder.decode(it.substringAfter('=', ""), "UTF-8")
        }
        var type = "application/json"
        val body = when {
            q["k"] != key -> "{}".toByteArray()
            target.startsWith("/?") -> { type = "text/html"; page }
            target.startsWith("/l?") -> busca(q["q"].orEmpty()).toByteArray()
            else -> synchronized(this) { act(q); estado(q["id"].orEmpty()) }.toByteArray()
        }
        c.getOutputStream().apply {
            write("HTTP/1.1 200 OK\r\nContent-Type: $type; charset=utf-8\r\nContent-Length: ${body.size}\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n".toByteArray())
            write(body)
            flush()
        }
    }

    private fun busca(text: String): String {
        val a = JSONArray()
        tracks.withIndex().filter { text.isBlank() || com.aurora.music.library.combina(it.value.searchKey, text) }.take(40).forEach { (i, t) ->
            a.put(JSONObject().put("i", i).put("t", t.title).put("a", t.artist.orEmpty()))
        }
        return a.toString()
    }

    private fun act(q: Map<String, String>) {
        val id = q["id"].orEmpty().take(20)
        if (id.isEmpty()) return
        val v = q["v"].orEmpty()
        when (q["act"]) {
            "entrar" -> if (id !in jogadores && jogadores.size < 20) {
                jogadores[id] = Jogador(v.trim().take(16).ifEmpty { "Convidado" })
            }
            "add" -> if (id in jogadores && modo == "fila") {
                val t = v.toIntOrNull()?.let { tracks.getOrNull(it) } ?: return
                aviso = "${jogadores[id]?.nome} pediu ${t.title}"
                main.post { PlaybackController.instance?.addToQueue(t) }
            }
            "pular" -> if (id in jogadores && modo == "fila" && tocando.isNotEmpty()) {
                pular.add(id)
                if (pular.size >= metade()) {
                    pular.clear(); aviso = "A galera pulou a música"
                    main.post { PlaybackController.instance?.next() }
                }
            }
            "responder" -> if (aberta && id in jogadores && q["r"] == "$rodada" && id !in respostas) {
                respostas[id] = v
                if (respostas.size >= jogadores.size) fechar()
            }
            else -> return
        }
        main.post(onChange)
    }

    private fun estado(id: String): String {
        val j = JSONObject().put("modo", modo).put("aviso", aviso).put("rodada", rodada)
            .put("dentro", id in jogadores).put("aberta", aberta).put("respondeu", id in respostas)
        j.put("tocando", tocando).put("pular", pular.size).put("precisa", metade()).put("votouPular", id in pular)
            .put("pontos", jogadores[id]?.pontos ?: 0).put("nome", jogadores[id]?.nome.orEmpty())
        if (modo == "impostor") j.put("categoria", categoria)
        if (modo == "musica") j.put("opcoes", JSONArray(opcoes))
        if (modo == "impostor" && id in jogadores) {
            j.put("segredo", if (id == impostor) "Você é o IMPOSTOR" else palavra)
            val o = JSONArray()
            jogadores.forEach { (k, p) -> if (k != id) o.put(JSONArray().put(k).put(p.nome)) }
            j.put("votos", o)
        }
        return j.toString()
    }

    private fun metade() = jogadores.size / 2 + 1

    /** A TV avisa quando a faixa muda; os votos para pular recomeçam. */
    @Synchronized fun tocando(titulo: String) {
        if (titulo != tocando) { tocando = titulo; pular.clear(); onChange() }
    }

    @Synchronized fun zerar() {
        jogadores.values.forEach { it.pontos = 0 }; aviso = "Placar zerado"; onChange()
    }

    val numero get() = rodada
    val valendo get() = aberta

    @Synchronized fun fila() {
        modo = "fila"; aberta = false; aviso = "Escolham as músicas!"; onChange()
    }

    /** "Qual é a música?": toca um trecho e os celulares escolhem entre 4 títulos. */
    @Synchronized fun novaMusica() {
        val sorteio = tracks.shuffled().distinctBy { it.title }.take(4)
        if (sorteio.size < 4) { aviso = "Precisa de pelo menos 4 músicas na biblioteca."; onChange(); return }
        certa = sorteio.indices.random()
        val t = sorteio[certa]
        opcoes = sorteio.map { it.title }
        novaRodada("musica", "Qual é a música?")
        main.post {
            PlaybackController.instance?.playQueue(listOf(t), 0)
            if (t.durationMs > 60_000) PlaybackController.instance?.seekTo(30_000)
        }
    }

    @Synchronized fun novoImpostor() {
        if (jogadores.size < 3) { aviso = "O impostor precisa de 3 jogadores ou mais."; onChange(); return }
        val temas = mapOf(
            "Lugar" to "Praia,Escola,Hospital,Cinema,Banco,Circo,Fazenda,Academia,Mercado,Aeroporto,Biblioteca,Zoológico",
            "Comida" to "Pizza,Feijoada,Brigadeiro,Sorvete,Pastel,Lasanha,Açaí,Pipoca,Coxinha,Tapioca",
            "Objeto" to "Guarda-chuva,Geladeira,Violão,Relógio,Tesoura,Travesseiro,Controle remoto,Mochila",
            "Animal" to "Cachorro,Girafa,Tubarão,Pinguim,Macaco,Jacaré,Coruja,Elefante",
        )
        categoria = temas.keys.random()
        palavra = temas.getValue(categoria).split(",").filter { it != palavra }.random()
        impostor = jogadores.keys.random()
        novaRodada("impostor", "Cada um fala uma pista. Depois, votem!")
    }

    private fun novaRodada(novo: String, texto: String) {
        modo = novo; aviso = texto; respostas.clear(); aberta = true; rodada++; onChange()
    }

    @Synchronized fun fechar() {
        if (!aberta) return
        aberta = false
        if (modo == "musica") {
            val ok = respostas.filterValues { it == "$certa" }.keys
            ok.forEachIndexed { n, id -> jogadores[id]?.let { it.pontos += if (n == 0) 3 else 1 } }
            aviso = "Era ${opcoes[certa]}! Acertaram (o primeiro ganha 3): " + ok.mapNotNull { jogadores[it]?.nome }.joinToString().ifEmpty { "ninguém" }
        } else {
            val contagem = respostas.values.groupingBy { it }.eachCount()
            val max = contagem.values.maxOrNull() ?: 0
            val pego = contagem.filterValues { it == max }.keys.singleOrNull() == impostor
            if (pego) jogadores.forEach { (k, p) -> if (k != impostor) p.pontos++ }
            else jogadores[impostor]?.let { it.pontos += 2 }
            aviso = "O impostor era ${jogadores[impostor]?.nome}. " + (if (pego) "Foi pego!" else "Escapou!") + " A palavra era $palavra."
        }
        onChange()
    }

    @Synchronized fun placar() = jogadores.values.sortedByDescending { it.pontos }.map { "${it.nome}  ${it.pontos}" }
}

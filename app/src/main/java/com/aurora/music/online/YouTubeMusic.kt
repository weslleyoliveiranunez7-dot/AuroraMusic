package com.aurora.music.online

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/** Catálogo do YouTube Music: só faixas, com várias páginas, e sugestões de busca. */
object YouTubeMusic {
    private const val BASE = "https://music.youtube.com/youtubei/v1/"
    private const val SO_MUSICAS = "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D"
    private val memoria = ConcurrentHashMap<String, List<OnlineTrack>>()

    private fun pedir(caminho: String, corpo: JSONObject): JSONObject? = runCatching {
        corpo.put("context", JSONObject().put("client", JSONObject()
            .put("clientName", "WEB_REMIX").put("clientVersion", "1.20250101.01.00").put("hl", "pt").put("gl", "BR")))
        val c = URL(BASE + caminho).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 6_000
            c.readTimeout = 8_000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Origin", "https://music.youtube.com")
            c.setRequestProperty("User-Agent", "Mozilla/5.0")
            c.outputStream.use { it.write(corpo.toString().toByteArray()) }
            JSONObject(c.inputStream.bufferedReader().readText())
        } finally { c.disconnect() }
    }.getOrNull()

    /** Todos os objetos com essa chave, em qualquer profundidade. */
    private fun achar(o: Any?, chave: String, saida: MutableList<JSONObject>) {
        if (o is JSONObject) {
            o.optJSONObject(chave)?.let { saida.add(it) }
            o.keys().forEach { achar(o.opt(it), chave, saida) }
        } else if (o is JSONArray) for (i in 0 until o.length()) achar(o.opt(i), chave, saida)
    }

    private fun textos(item: JSONObject, coluna: Int): List<String> {
        val runs = item.optJSONArray("flexColumns")?.optJSONObject(coluna)
            ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.optJSONObject("text")?.optJSONArray("runs")
        return (0 until (runs?.length() ?: 0)).map { runs!!.getJSONObject(it).optString("text") }
    }

    private fun ler(item: JSONObject): OnlineTrack? {
        val id = item.optJSONObject("playlistItemData")?.optString("videoId").orEmpty()
        val titulo = textos(item, 0).joinToString("")
        if (id.isEmpty() || titulo.isEmpty()) return null
        val resto = textos(item, 1)
        val tempo = resto.lastOrNull { it.matches(Regex("(\\d+:)?\\d+:\\d\\d")) }
        val segundos = tempo?.split(":")?.fold(0) { s, p -> s * 60 + p.toInt() } ?: 0
        return OnlineTrack(id, titulo, resto.firstOrNull().orEmpty(), segundos)
    }

    /** Até 3 páginas (cerca de 60 faixas). Chamar fora da thread principal. */
    fun buscar(busca: String): List<OnlineTrack> {
        memoria[busca.lowercase()]?.let { return it }
        val faixas = ArrayList<OnlineTrack>()
        var resposta = pedir("search?prettyPrint=false", JSONObject().put("query", busca).put("params", SO_MUSICAS))
        var pagina = 1
        while (resposta != null) {
            val itens = ArrayList<JSONObject>()
            achar(resposta, "musicResponsiveListItemRenderer", itens)
            faixas += itens.mapNotNull { ler(it) }
            val proxima = ArrayList<JSONObject>()
            achar(resposta, "nextContinuationData", proxima)
            val token = proxima.firstOrNull()?.optString("continuation").orEmpty()
            if (token.isEmpty() || pagina++ >= 3) break
            val t = URLEncoder.encode(token, "UTF-8")
            resposta = pedir("search?ctoken=$t&continuation=$t&type=next&prettyPrint=false", JSONObject())
        }
        return faixas.distinctBy { it.id }.also { if (it.isNotEmpty()) memoria[busca.lowercase()] = it }
    }

    /** Sugestões enquanto a pessoa digita. Chamar fora da thread principal. */
    fun sugestoes(texto: String): List<String> {
        val r = pedir("music/get_search_suggestions?prettyPrint=false", JSONObject().put("input", texto)) ?: return emptyList()
        val achados = ArrayList<JSONObject>()
        achar(r, "searchEndpoint", achados)
        return achados.map { it.optString("query") }.filter { it.isNotBlank() }.distinct().take(6)
    }
}

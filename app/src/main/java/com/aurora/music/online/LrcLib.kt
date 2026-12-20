package com.aurora.music.online

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

/** Letras sincronizadas (formato .lrc) do LRCLIB: gratuito e sem chave. */
object LrcLib {
    private fun get(url: String): String? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8_000
            c.readTimeout = 10_000
            c.setRequestProperty("User-Agent", "AuroraMusic/0.7 (app pessoal)")
            if (c.responseCode == 200) c.inputStream.bufferedReader().use { it.readText() } else null
        } finally {
            c.disconnect()
        }
    }.getOrNull()

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** Devolve o texto .lrc com tempos, ou null se não houver letra sincronizada. */
    fun find(title: String, artist: String?, seconds: Int): String? {
        val art = artist.orEmpty()
        if (art.isNotBlank()) {
            get("https://lrclib.net/api/get?artist_name=${enc(art)}&track_name=${enc(title)}&duration=$seconds")
                ?.let { runCatching { JSONObject(it).optString("syncedLyrics") }.getOrNull() }
                ?.takeIf { it.isNotBlank() && it != "null" }?.let { return it }
        }
        val body = get("https://lrclib.net/api/search?q=${enc("$art $title".trim())}") ?: return null
        val arr = runCatching { JSONArray(body) }.getOrNull() ?: return null
        var best: JSONObject? = null
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val lrc = o.optString("syncedLyrics")
            if (lrc.isBlank() || lrc == "null") continue
            if (abs(o.optDouble("duration", 0.0) - seconds) > 5) continue
            best = o
            break
        }
        return best?.optString("syncedLyrics")
    }
}

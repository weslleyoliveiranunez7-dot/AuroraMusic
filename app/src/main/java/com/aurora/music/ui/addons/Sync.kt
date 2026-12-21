package com.aurora.music.ui.addons

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant

/** Código que o usuário digita no site do Trakt ou do Simkl para liberar a conta. */
class Pairing(val provider: String, val code: String, val url: String, val interval: Int, val expires: Int, val device: String)

/**
 * Trakt e Simkl: envia o que foi assistido (filme ou episódio) e, no Trakt, lê o que já foi visto.
 * O usuário cria o próprio app em cada site e digita o Client ID (e o Secret, no Trakt). Entrada por código, sem navegador.
 */
object Sync {
    const val TRAKT = "trakt"
    const val SIMKL = "simkl"

    private var prefs: SharedPreferences? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var traktId by mutableStateOf("")
        private set
    var traktSecret by mutableStateOf("")
        private set
    var simklId by mutableStateOf("")
        private set
    var traktToken by mutableStateOf("")
        private set
    var traktRefresh by mutableStateOf("")
        private set
    var simklToken by mutableStateOf("")
        private set

    /** imdb -> episódios vistos ("1:2") ou "filme". Só vem do Trakt. */
    var watched by mutableStateOf<Map<String, Set<String>>>(emptyMap())
        private set

    private val sent = mutableSetOf<String>() // "trakt|tt1:1:2"
    private val inFlight = mutableSetOf<String>()

    fun reload(context: Context) {
        prefs = null
        synchronized(this) { sent.clear() }
        watched = emptyMap()
        init(context)
    }

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(Profiles.name("sync_accounts"), Context.MODE_PRIVATE)
        prefs = p
        traktId = p.getString("trakt_id", "").orEmpty()
        traktSecret = p.getString("trakt_secret", "").orEmpty()
        simklId = p.getString("simkl_id", "").orEmpty()
        traktToken = p.getString("trakt_token", "").orEmpty()
        traktRefresh = p.getString("trakt_refresh", "").orEmpty()
        simklToken = p.getString("simkl_token", "").orEmpty()
        sent += p.getStringSet("sent", emptySet()).orEmpty()
    }

    fun connected(provider: String) = if (provider == TRAKT) traktToken.isNotEmpty() else simklToken.isNotEmpty()

    fun saveKeys(trakt: String, secret: String, simkl: String) {
        traktId = trakt.trim()
        traktSecret = secret.trim()
        simklId = simkl.trim()
        prefs?.edit()?.putString("trakt_id", traktId)?.putString("trakt_secret", traktSecret)?.putString("simkl_id", simklId)?.apply()
    }

    private fun setTrakt(token: String, refresh: String) {
        traktToken = token
        traktRefresh = refresh
        prefs?.edit()?.putString("trakt_token", token)?.putString("trakt_refresh", refresh)?.apply()
    }

    private fun setSimkl(token: String) {
        simklToken = token
        prefs?.edit()?.putString("simkl_token", token)?.apply()
    }

    fun disconnect(provider: String) {
        if (provider == TRAKT) { setTrakt("", ""); watched = emptyMap() } else setSimkl("")
    }

    // ---------- rede ----------

    private fun call(method: String, url: String, headers: Map<String, String>, body: JSONObject? = null): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 8_000
        c.readTimeout = 12_000
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        try {
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val code = c.responseCode
            val text = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            return code to text
        } finally {
            c.disconnect()
        }
    }

    private fun traktHeaders(auth: Boolean) = buildMap {
        put("trakt-api-version", "2")
        put("trakt-api-key", traktId)
        if (auth) put("Authorization", "Bearer $traktToken")
    }

    private fun simklHeaders(auth: Boolean) = buildMap {
        put("simkl-api-key", simklId)
        if (auth) put("Authorization", "Bearer $simklToken")
    }

    // ---------- conectar por código ----------

    /** Pede o código. Lança erro se faltar a chave ou a internet. */
    suspend fun start(provider: String): Pairing = withContext(Dispatchers.IO) {
        if (provider == TRAKT) {
            require(traktId.isNotEmpty() && traktSecret.isNotEmpty())
            val (code, text) = call("POST", "https://api.trakt.tv/oauth/device/code", traktHeaders(false), JSONObject().put("client_id", traktId))
            check(code == 200)
            val j = JSONObject(text)
            Pairing(TRAKT, j.getString("user_code"), j.getString("verification_url"), j.optInt("interval", 5), j.optInt("expires_in", 600), j.getString("device_code"))
        } else {
            require(simklId.isNotEmpty())
            val (code, text) = call("GET", "https://api.simkl.com/oauth/pin?client_id=${URLEncoder.encode(simklId, "UTF-8")}", simklHeaders(false))
            check(code == 200)
            val j = JSONObject(text)
            check(j.optString("result") == "OK")
            Pairing(SIMKL, j.getString("user_code"), j.optString("verification_url", "https://simkl.com/pin"), j.optInt("interval", 5), j.optInt("expires_in", 900), "")
        }
    }

    /** Espera o usuário digitar o código no site. Devolve true quando a conta foi ligada. */
    suspend fun wait(p: Pairing): Boolean {
        var left = p.expires
        var every = maxOf(p.interval, 3)
        while (left > 0) {
            delay(every * 1_000L)
            left -= every
            val done = withContext(Dispatchers.IO) {
                runCatching {
                    if (p.provider == TRAKT) {
                        val body = JSONObject().put("code", p.device).put("client_id", traktId).put("client_secret", traktSecret)
                        val (code, text) = call("POST", "https://api.trakt.tv/oauth/device/token", traktHeaders(false), body)
                        when (code) {
                            200 -> { val j = JSONObject(text); setTrakt(j.getString("access_token"), j.optString("refresh_token")); 1 }
                            400 -> 0            // ainda não digitou
                            429 -> { every += 2; 0 } // devagar
                            else -> -1          // negado, expirado ou inválido
                        }
                    } else {
                        val enc = URLEncoder.encode(simklId, "UTF-8")
                        val (code, text) = call("GET", "https://api.simkl.com/oauth/pin/${p.code}?client_id=$enc", simklHeaders(false))
                        val j = JSONObject(text)
                        if (code == 200 && j.optString("result") == "OK" && j.optString("access_token").isNotEmpty()) { setSimkl(j.getString("access_token")); 1 } else 0
                    }
                }.getOrDefault(0)
            }
            if (done == 1) return true
            if (done == -1) return false
        }
        return false
    }

    // ---------- Trakt: renovar o token ----------

    private fun refreshTrakt(): Boolean {
        if (traktRefresh.isEmpty()) return false
        return runCatching { refreshTraktCall() }.getOrDefault(false)
    }

    private fun refreshTraktCall(): Boolean {
        val body = JSONObject().put("refresh_token", traktRefresh).put("client_id", traktId).put("client_secret", traktSecret)
            .put("redirect_uri", "urn:ietf:wg:oauth:2.0:oob").put("grant_type", "refresh_token")
        val (code, text) = call("POST", "https://api.trakt.tv/oauth/token", traktHeaders(false), body)
        if (code != 200) return false
        val j = JSONObject(text)
        setTrakt(j.getString("access_token"), j.optString("refresh_token", traktRefresh))
        return true
    }

    /** Chamada do Trakt com login; se o token venceu (401), renova e tenta de novo. */
    private fun traktAuthed(method: String, path: String, body: JSONObject? = null): Pair<Int, String> {
        var r = call(method, "https://api.trakt.tv$path", traktHeaders(true), body)
        if (r.first == 401 && refreshTrakt()) r = call(method, "https://api.trakt.tv$path", traktHeaders(true), body)
        return r
    }

    // ---------- enviar o que foi visto ----------

    private fun historyBody(type: String, videoId: String): JSONObject? {
        val parts = videoId.split(':')
        val imdb = parts[0]
        if (!imdb.startsWith("tt")) return null
        val ids = JSONObject().put("imdb", imdb)
        val now = Instant.now().toString()
        return if (type == "series") {
            val s = parts.getOrNull(1)?.toIntOrNull() ?: return null
            val e = parts.getOrNull(2)?.toIntOrNull() ?: return null
            if (s <= 0) return null
            val ep = JSONObject().put("number", e).put("watched_at", now)
            val season = JSONObject().put("number", s).put("episodes", JSONArray().put(ep))
            JSONObject().put("shows", JSONArray().put(JSONObject().put("ids", ids).put("seasons", JSONArray().put(season))))
        } else {
            JSONObject().put("movies", JSONArray().put(JSONObject().put("ids", ids).put("watched_at", now)))
        }
    }

    /** Chamado quando passa de 92% do filme ou episódio. Roda em segundo plano e não trava o player. */
    fun markWatched(m: Meta, videoId: String) {
        val body = historyBody(m.type, videoId) ?: return
        for (provider in listOf(TRAKT, SIMKL)) {
            if (!connected(provider)) continue
            val key = "$provider|$videoId"
            val free = synchronized(this) { if (key in sent || key in inFlight) false else { inFlight += key; true } }
            if (!free) continue
            scope.launch {
                val ok = runCatching {
                    val r = if (provider == TRAKT) traktAuthed("POST", "/sync/history", body)
                    else call("POST", "https://api.simkl.com/sync/history", simklHeaders(true), body)
                    r.first in 200..299
                }.getOrDefault(false)
                synchronized(this@Sync) {
                    inFlight -= key
                    if (ok) {
                        sent += key
                        prefs?.edit()?.putStringSet("sent", sent.toSet())?.apply()
                    }
                }
                if (ok && provider == TRAKT) {
                    val imdb = videoId.substringBefore(':')
                    val mark = if (m.type == "series") videoId.substringAfter(':') else "filme"
                    withContext(Dispatchers.Main) { watched = watched + (imdb to (watched[imdb].orEmpty() + mark)) }
                }
            }
        }
    }

    // ---------- Trakt: ler o que já foi visto ----------

    suspend fun loadWatched() {
        if (!connected(TRAKT)) return
        withContext(Dispatchers.IO) { loadWatchedNow() }
    }

    private suspend fun loadWatchedNow() {
        runCatching {
            val out = mutableMapOf<String, Set<String>>()
            val shows = JSONArray(traktAuthed("GET", "/sync/watched/shows").second)
            for (i in 0 until shows.length()) {
                val s = shows.getJSONObject(i)
                val imdb = s.getJSONObject("show").optJSONObject("ids")?.optString("imdb").orEmpty()
                if (imdb.isEmpty()) continue
                val eps = mutableSetOf<String>()
                val seasons = s.optJSONArray("seasons") ?: JSONArray()
                for (a in 0 until seasons.length()) {
                    val season = seasons.getJSONObject(a)
                    val list = season.optJSONArray("episodes") ?: continue
                    for (b in 0 until list.length()) eps += "${season.getInt("number")}:${list.getJSONObject(b).getInt("number")}"
                }
                out[imdb] = eps
            }
            val movies = JSONArray(traktAuthed("GET", "/sync/watched/movies").second)
            for (i in 0 until movies.length()) {
                val imdb = movies.getJSONObject(i).getJSONObject("movie").optJSONObject("ids")?.optString("imdb").orEmpty()
                if (imdb.isNotEmpty()) out[imdb] = setOf("filme")
            }
            withContext(Dispatchers.Main) { watched = out }
        }
    }
}

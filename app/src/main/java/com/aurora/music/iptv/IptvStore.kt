package com.aurora.music.iptv

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class Kind { MOVIE, SERIES, LIVE }

/** Login do provedor: Xtream Codes (servidor + usuário + senha) ou link de lista M3U. */
data class IptvProfile(
    val xtream: Boolean = true,
    val server: String = "",
    val user: String = "",
    val pass: String = "",
    val m3u: String = "",
) {
    val ready: Boolean get() = if (xtream) server.isNotBlank() && user.isNotBlank() && pass.isNotBlank() else m3u.isNotBlank()
}

data class IptvItem(
    val id: String,
    val name: String,
    val poster: String?,
    val category: String,
    val kind: Kind,
    /** null = série do Xtream (precisa abrir a lista de episódios antes). */
    val url: String?,
    val rating: String? = null,
)

data class IptvEpisode(val title: String, val season: Int, val number: Int, val url: String, val image: String?)

/**
 * Cliente IPTV (porte do iptv-uwp-vlc): Xtream Codes (player_api.php) e M3U.
 * Nenhum canal vem no app: o usuário usa a própria assinatura.
 */
object IptvStore {
    private var prefs: SharedPreferences? = null
    var profile by mutableStateOf(IptvProfile())
        private set

    private val cache = HashMap<Kind, List<IptvItem>>()
    private var m3uAll: List<IptvItem>? = null

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("iptv", Context.MODE_PRIVATE)
        prefs = p
        profile = IptvProfile(
            xtream = p.getBoolean("xtream", true),
            server = p.getString("server", "").orEmpty(),
            user = p.getString("user", "").orEmpty(),
            pass = p.getString("pass", "").orEmpty(),
            m3u = p.getString("m3u", "").orEmpty(),
        )
    }

    fun save(p: IptvProfile) {
        profile = p
        prefs?.edit()
            ?.putBoolean("xtream", p.xtream)?.putString("server", p.server.trim())?.putString("user", p.user.trim())
            ?.putString("pass", p.pass.trim())?.putString("m3u", p.m3u.trim())?.apply()
        reset()
    }

    fun reset() { cache.clear(); m3uAll = null }

    // ---------- Rede ----------

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 60_000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AuroraMusic")
        try {
            if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun base(p: IptvProfile): String {
        var s = p.server.trim().trimEnd('/')
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://$s"
        return s
    }

    private fun api(p: IptvProfile, action: String, extra: String = "") =
        "${base(p)}/player_api.php?username=${enc(p.user)}&password=${enc(p.pass)}&action=$action$extra"

    private fun img(s: String?): String? = s?.trim()?.takeIf { it.startsWith("http") }

    private fun rate(o: JSONObject): String? =
        o.optString("rating").trim().takeIf { it.isNotBlank() && it != "0" && it != "null" && it != "0.0" }?.take(4)

    // ---------- Listas ----------

    suspend fun load(kind: Kind): List<IptvItem> = withContext(Dispatchers.IO) {
        cache[kind]?.let { return@withContext it }
        val p = profile
        val out = if (p.xtream) loadXtream(p, kind) else loadM3u(p).filter { it.kind == kind }
        cache[kind] = out
        out
    }

    private fun loadXtream(p: IptvProfile, kind: Kind): List<IptvItem> {
        val (listAction, catAction) = when (kind) {
            Kind.MOVIE -> "get_vod_streams" to "get_vod_categories"
            Kind.SERIES -> "get_series" to "get_series_categories"
            Kind.LIVE -> "get_live_streams" to "get_live_categories"
        }
        val cats = HashMap<String, String>()
        runCatching {
            val a = JSONArray(get(api(p, catAction)))
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                cats[o.optString("category_id")] = o.optString("category_name")
            }
        }
        val arr = try {
            JSONArray(get(api(p, listAction)))
        } catch (e: org.json.JSONException) {
            throw IOException("O servidor não aceitou o login. Confira servidor, usuário e senha.")
        }
        val b = base(p)
        val u = enc(p.user)
        val pw = enc(p.pass)
        val out = ArrayList<IptvItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name").trim()
            if (name.isEmpty()) continue
            val cat = cats[o.optString("category_id")]?.ifBlank { null } ?: "Outros"
            when (kind) {
                Kind.MOVIE -> {
                    val id = o.optString("stream_id")
                    val ext = o.optString("container_extension").ifBlank { "mp4" }
                    out += IptvItem(id, name, img(o.optString("stream_icon")), cat, kind, "$b/movie/$u/$pw/$id.$ext", rate(o))
                }
                Kind.SERIES -> {
                    val id = o.optString("series_id")
                    out += IptvItem(id, name, img(o.optString("cover")), cat, kind, null, rate(o))
                }
                Kind.LIVE -> {
                    val id = o.optString("stream_id")
                    out += IptvItem(id, name, img(o.optString("stream_icon")), cat, kind, "$b/live/$u/$pw/$id.m3u8")
                }
            }
        }
        return out
    }

    suspend fun episodes(item: IptvItem): List<IptvEpisode> = withContext(Dispatchers.IO) {
        val p = profile
        val b = base(p)
        val u = enc(p.user)
        val pw = enc(p.pass)
        val root = JSONObject(get(api(p, "get_series_info", "&series_id=${enc(item.id)}")))
        val out = ArrayList<IptvEpisode>()
        fun readSeason(season: Int, a: JSONArray) {
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isEmpty()) continue
                val ext = o.optString("container_extension").ifBlank { "mp4" }
                val num = o.optInt("episode_num", i + 1)
                out += IptvEpisode(
                    title = o.optString("title").ifBlank { "Episódio $num" },
                    season = o.optString("season").toIntOrNull() ?: season,
                    number = num,
                    url = "$b/series/$u/$pw/$id.$ext",
                    image = img(o.optJSONObject("info")?.optString("movie_image")),
                )
            }
        }
        when (val e = root.opt("episodes")) {
            is JSONObject -> e.keys().forEach { k -> e.optJSONArray(k)?.let { readSeason(k.toIntOrNull() ?: 1, it) } }
            is JSONArray -> for (i in 0 until e.length()) e.optJSONArray(i)?.let { readSeason(i + 1, it) }
            else -> Unit
        }
        out.sortedWith(compareBy({ it.season }, { it.number }))
    }

    /** Programação de agora e a seguir (só Xtream, se o provedor enviar). */
    suspend fun guide(id: String): List<String> = withContext(Dispatchers.IO) {
        val p = profile
        if (!p.xtream) return@withContext emptyList()
        runCatching {
            val a = JSONObject(get(api(p, "get_short_epg", "&stream_id=$id&limit=3"))).getJSONArray("epg_listings")
            val hour = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
            (0 until a.length()).map { a.getJSONObject(it) }.map {
                val title = String(android.util.Base64.decode(it.getString("title"), android.util.Base64.DEFAULT))
                "${hour.format(java.util.Date(it.getLong("start_timestamp") * 1000))}  $title"
            }
        }.getOrDefault(emptyList())
    }

    // ---------- M3U ----------

    private fun loadM3u(p: IptvProfile): List<IptvItem> {
        m3uAll?.let { return it }
        val list = parseM3u(get(p.m3u.trim()))
        m3uAll = list
        return list
    }

    private val attrRegex = Regex("([\\w-]+)=\"([^\"]*)\"")

    private fun parseM3u(text: String): List<IptvItem> {
        val out = ArrayList<IptvItem>()
        var name: String? = null
        var logo: String? = null
        var group = "Outros"
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("#EXTINF")) {
                val attrs = attrRegex.findAll(line).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                logo = attrs["tvg-logo"]
                group = attrs["group-title"].orEmpty().ifBlank { "Outros" }
                name = line.substringAfterLast(',').trim().ifBlank { attrs["tvg-name"].orEmpty() }
            } else if (line.isNotEmpty() && !line.startsWith("#") && !name.isNullOrBlank()) {
                val low = line.lowercase()
                val kind = when {
                    "/movie/" in low -> Kind.MOVIE
                    "/series/" in low -> Kind.SERIES
                    else -> Kind.LIVE
                }
                out += IptvItem("m${out.size}", name, img(logo), group, kind, line)
                name = null; logo = null; group = "Outros"
            }
        }
        return out
    }
}

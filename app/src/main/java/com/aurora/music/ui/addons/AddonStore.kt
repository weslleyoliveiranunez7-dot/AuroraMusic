package com.aurora.music.ui.addons

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.util.LruCache
import com.aurora.music.ui.Tv
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// Cliente do protocolo de addons do Stremio, o mesmo que o Nuvio usa.
data class Meta(val id: String, val type: String, val name: String, val poster: String)
data class Ep(val id: String, val season: Int, val number: Int, val title: String, val thumb: String = "", val overview: String = "", val released: String = "")
data class Info(
    val description: String, val year: String, val episodes: List<Ep>,
    val background: String = "", val rating: String = "", val genres: String = "",
    val trailers: List<String> = emptyList(), // ids do YouTube
    val runtime: String = "", // duração, ex.: "120 min"
)
data class Stream(val label: String, val url: String, val headers: Map<String, String> = emptyMap())
data class Sub(val url: String, val lang: String)
class Catalog(val type: String, val id: String, val name: String, val search: Boolean, val needsExtra: Boolean, val genres: List<String> = emptyList())
class Addon(val url: String, val name: String, val manifest: JSONObject) {
    val base get() = url.removeSuffix("/manifest.json")

    val catalogs: List<Catalog> get() = manifest.optJSONArray("catalogs").objects().map { c ->
        val extra = c.optJSONArray("extra").objects()
        Catalog(
            c.optString("type"), c.optString("id"), c.optString("name", c.optString("id")),
            extra.any { it.optString("name") == "search" }, extra.any { it.optBoolean("isRequired") },
            extra.firstOrNull { it.optString("name") == "genre" }?.optJSONArray("options").strings(),
        )
    }

    /** O addon responde "meta" ou "stream" para este tipo e id? */
    fun handles(resource: String, type: String, id: String): Boolean {
        val list = manifest.optJSONArray("resources") ?: return false
        for (i in 0 until list.length()) {
            val r = list.opt(i)
            val obj = r as? JSONObject
            if ((obj?.optString("name") ?: r.toString()) != resource) continue
            val types = (obj?.optJSONArray("types") ?: manifest.optJSONArray("types")).strings()
            val prefixes = (obj?.optJSONArray("idPrefixes") ?: manifest.optJSONArray("idPrefixes")).strings()
            if (type in types && (prefixes.isEmpty() || prefixes.any { id.startsWith(it) })) return true
        }
        return false
    }
}

private fun JSONArray?.objects() = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
private fun JSONArray?.strings() = if (this == null) emptyList() else (0 until length()).map { optString(it) }

object AddonStore {
    private const val CINEMETA = "https://v3-cinemeta.strem.io/manifest.json"
    private var prefs: SharedPreferences? = null

    // respostas dos addons guardadas por 10 min: voltar a uma tela não baixa tudo de novo
    private const val VALIDADE = 10 * 60 * 1000L
    private val catalogos = LruCache<String, Pair<Long, List<Meta>>>(60)
    private val infos = LruCache<String, Pair<Long, Info>>(60)
    private fun <T> LruCache<String, Pair<Long, T>>.valido(k: String): T? =
        get(k)?.takeIf { System.currentTimeMillis() - it.first < VALIDADE }?.second
    private fun limparMemoria() { catalogos.evictAll(); infos.evictAll() }
    var addons by mutableStateOf<List<Addon>>(emptyList())
        private set
    var quality by mutableStateOf("1080p")
        private set
    var autoPlay by mutableStateOf(false)
        private set

    /** Troca de perfil: lê tudo de novo do arquivo do perfil atual. */
    fun reload(context: Context) { prefs = null; limparMemoria(); init(context) }

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(Profiles.name("addons"), Context.MODE_PRIVATE)
        prefs = p
        quality = p.getString("quality", "1080p") ?: "1080p"
        autoPlay = p.getBoolean("auto", false)
        subtitle = p.getString("subtitle", "pt") ?: "pt"
        hidden = p.getStringSet("hidden", emptySet()).orEmpty().toSet()
        Tv.init(context)
        posterWidth = p.getInt("poster", if (Tv.active) 148 else 116)
        backdrop = p.getBoolean("backdrop", true)
        speed = p.getFloat("speed", 1f)
        audio = p.getString("audio", "original") ?: "original"
        bigBuffer = p.getBoolean("buffer", false)
        autoNext = p.getBoolean("next", true)
        espera = p.getInt("espera", 8)
        perguntar = p.getInt("perguntar", 3)
        addons = runCatching {
            JSONArray(p.getString("list", "[]")).objects().map {
                Addon(it.getString("url"), it.getString("name"), it.getJSONObject("manifest"))
            }
        }.getOrDefault(emptyList())
    }

    private fun save(list: List<Addon>) {
        addons = list
        limparMemoria()
        val json = JSONArray(list.map { JSONObject().put("url", it.url).put("name", it.name).put("manifest", it.manifest) })
        prefs?.edit()?.putString("list", json.toString())?.apply()
    }

    fun chooseQuality(v: String) { quality = v; prefs?.edit()?.putString("quality", v)?.apply() }
    fun chooseAutoPlay(v: Boolean) { autoPlay = v; prefs?.edit()?.putBoolean("auto", v)?.apply() }
    var subtitle by mutableStateOf("pt")
        private set
    fun chooseSubtitle(v: String) { subtitle = v; prefs?.edit()?.putString("subtitle", v)?.apply() }
    var speed by mutableFloatStateOf(1f)
        private set
    var audio by mutableStateOf("original")
        private set
    var bigBuffer by mutableStateOf(false)
        private set
    var espera by mutableStateOf(8)
        private set
    fun chooseEspera(v: Int) { espera = v; prefs?.edit()?.putInt("espera", v)?.apply() }
    var perguntar by mutableStateOf(3) // 0 = nunca
        private set
    fun choosePerguntar(v: Int) { perguntar = v; prefs?.edit()?.putInt("perguntar", v)?.apply() }
    var autoNext by mutableStateOf(true)
        private set
    fun chooseSpeed(v: Float) { speed = v; prefs?.edit()?.putFloat("speed", v)?.apply() }
    fun chooseAudio(v: String) { audio = v; prefs?.edit()?.putString("audio", v)?.apply() }
    fun chooseBigBuffer(v: Boolean) { bigBuffer = v; prefs?.edit()?.putBoolean("buffer", v)?.apply() }
    fun chooseAutoNext(v: Boolean) { autoNext = v; prefs?.edit()?.putBoolean("next", v)?.apply() }

    var hidden by mutableStateOf<Set<String>>(emptySet())
        private set
    var posterWidth by mutableIntStateOf(116)
        private set
    var backdrop by mutableStateOf(true)
        private set
    fun key(a: Addon, c: Catalog) = "${a.url}|${c.type}|${c.id}"
    fun toggleCatalog(k: String) {
        hidden = if (k in hidden) hidden - k else hidden + k
        prefs?.edit()?.putStringSet("hidden", hidden)?.apply()
    }
    fun choosePosterWidth(v: Int) { posterWidth = v; prefs?.edit()?.putInt("poster", v)?.apply() }
    fun chooseBackdrop(v: Boolean) { backdrop = v; prefs?.edit()?.putBoolean("backdrop", v)?.apply() }

    fun subtitleCodes() = when (subtitle) {
        "pt" -> listOf("pob", "por", "pt", "pt-br")
        "en" -> listOf("eng", "en")
        else -> emptyList()
    }

    suspend fun subtitles(type: String, id: String): List<Sub> = coroutineScope {
        addons.filter { it.handles("subtitles", type, id) }.map { a ->
            async {
                runCatching {
                    get("${a.base}/subtitles/$type/${Uri.encode(id)}.json").optJSONArray("subtitles").objects()
                        .map { Sub(it.optString("url"), it.optString("lang")) }.filter { it.url.startsWith("http") }
                }.getOrDefault(emptyList())
            }
        }.awaitAll().flatten()
    }

    fun remove(a: Addon) = save(addons - a)
    fun moveUp(a: Addon) {
        val i = addons.indexOf(a)
        if (i > 0) save(addons.toMutableList().apply { removeAt(i); add(i - 1, a) })
    }

    private suspend fun get(url: String): JSONObject = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 20_000
        try {
            JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally {
            c.disconnect()
        }
    }

    // addons que já vêm instalados: Cinemeta e o TMDB (catálogo e informações, sem vídeos)
    private const val TMDB = "https://94c8cb9f702d-tmdb-addon.baby-beamup.club/manifest.json"

    /** Instala os padrões uma vez por perfil. Se o usuário remover um depois, não volta. */
    suspend fun installDefaults() {
        if (prefs?.getBoolean("seeded", false) == true) return
        for (u in listOf(CINEMETA, TMDB)) if (addons.none { it.url == u }) runCatching { install(u) }
        if (addons.any { it.url == CINEMETA } && addons.any { it.url == TMDB }) prefs?.edit()?.putBoolean("seeded", true)?.apply()
    }

    suspend fun install(input: String = CINEMETA) {
        var url = input.trim().replace("stremio://", "https://")
        if (!url.endsWith("/manifest.json")) url = url.trimEnd('/') + "/manifest.json"
        val m = get(url)
        val addon = Addon(url, m.getString("name"), m)
        save(addons.filter { it.url != url } + addon)
    }

    private fun endereco(a: Addon, c: Catalog, query: String, genre: String): String {
        val extra = if (query.isNotEmpty()) "/search=${Uri.encode(query)}" else if (genre.isNotEmpty()) "/genre=${Uri.encode(genre)}" else ""
        return "${a.base}/catalog/${c.type}/${Uri.encode(c.id)}$extra.json"
    }

    fun emCache(a: Addon, c: Catalog, query: String = "", genre: String = ""): List<Meta>? = catalogos.valido(endereco(a, c, query, genre))

    suspend fun catalog(a: Addon, c: Catalog, query: String = "", genre: String = ""): List<Meta> {
        val url = endereco(a, c, query, genre)
        catalogos.valido(url)?.let { return it }
        return runCatching {
            get(url).optJSONArray("metas").objects().map {
                Meta(it.optString("id"), it.optString("type", c.type), it.optString("name"), it.optString("poster"))
            }
        }.getOrDefault(emptyList()).also { if (it.isNotEmpty()) catalogos.put(url, System.currentTimeMillis() to it) }
    }

    /** [fresco] ignora a memória (usado na conferência de episódios). */
    suspend fun info(m: Meta, fresco: Boolean = false): Info? {
        val chave = "${m.type}/${m.id}"
        if (!fresco) infos.valido(chave)?.let { return it }
        for (a in addons.filter { it.handles("meta", m.type, m.id) }) {
            val j = runCatching { get("${a.base}/meta/${m.type}/${Uri.encode(m.id)}.json").optJSONObject("meta") }.getOrNull() ?: continue
            val eps = j.optJSONArray("videos").objects().map {
                Ep(it.optString("id"), it.optInt("season"), it.optInt("episode", it.optInt("number")), it.optString("title", it.optString("name")),
                    it.optString("thumbnail"), it.optString("overview", it.optString("description")),
                    it.optString("released", it.optString("firstAired")))
            }.sortedWith(compareBy({ it.season }, { it.number }))
            return Info(
                j.optString("description"), j.optString("releaseInfo"), eps,
                j.optString("background"), j.optString("imdbRating"), j.optJSONArray("genres").strings().joinToString(" · "),
                (j.optJSONArray("trailerStreams").objects().map { it.optString("ytId") } + j.optJSONArray("trailers").objects().map { it.optString("source") })
                    .filter { it.matches(Regex("[A-Za-z0-9_-]{11}")) }.distinct(),
                runtime = j.optString("runtime"),
            ).also { infos.put(chave, System.currentTimeMillis() to it) }
        }
        return null
    }

    /** Pergunta a todos os addons ao mesmo tempo; só links diretos (http). Torrent não é suportado. */
    suspend fun streams(type: String, id: String): List<Stream> = coroutineScope {
        addons.filter { it.handles("stream", type, id) }.map { a ->
            async {
                runCatching {
                    get("${a.base}/stream/$type/${Uri.encode(id)}.json").optJSONArray("streams").objects()
                        .filter { it.optString("url").startsWith("http") }
                        .map {
                            val text = listOf(it.optString("name"), it.optString("title", it.optString("description")))
                                .filter { s -> s.isNotBlank() }.joinToString("\n")
                            val h = it.optJSONObject("behaviorHints")?.optJSONObject("proxyHeaders")?.optJSONObject("request")
                            val headers = h?.keys()?.asSequence()?.associateWith { k -> h.optString(k) }.orEmpty()
                            Stream("${a.name}\n$text", it.getString("url"), headers)
                        }
                }.getOrDefault(emptyList())
            }
        }.awaitAll().flatten().sortedByDescending { it.label.contains(if (com.aurora.music.Economia.on) "480p" else quality, ignoreCase = true) }
    }
}

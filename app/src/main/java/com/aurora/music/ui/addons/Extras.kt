package com.aurora.music.ui.addons

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Extra(val overview: String = "", val cast: String = "", val ratings: String = "", val error: String = "")

/** TMDB (texto em português e elenco) e MDBList (notas). As chaves são do usuário e ficam só no aparelho. */
object Extras {
    private var prefs: SharedPreferences? = null
    var tmdb by mutableStateOf("")
        private set
    var mdblist by mutableStateOf("")
        private set

    fun reload(context: Context) { prefs = null; init(context) }

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(Profiles.name("extras_keys"), Context.MODE_PRIVATE)
        prefs = p
        tmdb = p.getString("tmdb", "").orEmpty()
        mdblist = p.getString("mdblist", "").orEmpty()
    }

    fun save(tmdbKey: String, mdbKey: String) {
        tmdb = tmdbKey.trim()
        mdblist = mdbKey.trim()
        prefs?.edit()?.putString("tmdb", tmdb)?.putString("mdblist", mdblist)?.apply()
    }

    private fun get(url: String, token: String? = null): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8_000
        c.readTimeout = 10_000
        if (token != null) c.setRequestProperty("Authorization", "Bearer $token")
        try {
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally {
            c.disconnect()
        }
    }

    // aceita a chave curta (v3) ou o token longo (v4)
    private fun tmdbGet(path: String, query: String): JSONObject {
        val long = tmdb.startsWith("eyJ")
        val key = if (long) "" else "&api_key=${Uri.encode(tmdb)}"
        return get("https://api.themoviedb.org/3/$path?language=pt-BR$query$key", if (long) tmdb else null)
    }

    suspend fun load(m: Meta): Extra = withContext(Dispatchers.IO) {
        if (!m.id.startsWith("tt")) return@withContext Extra()
        val series = m.type == "series"
        var out = Extra()
        val failed = mutableListOf<String>()
        if (tmdb.isNotEmpty()) runCatching {
            val found = tmdbGet("find/${m.id}", "&external_source=imdb_id")
                .optJSONArray(if (series) "tv_results" else "movie_results")?.optJSONObject(0)
            if (found != null) {
                out = out.copy(overview = found.optString("overview"))
                val cast = tmdbGet("${if (series) "tv" else "movie"}/${found.getInt("id")}/credits", "").optJSONArray("cast")
                if (cast != null) {
                    val names = (0 until minOf(cast.length(), 8)).map { cast.getJSONObject(it).optString("name") }
                    out = out.copy(cast = names.joinToString(", "))
                }
            }
        }.onFailure { failed += "TMDB" }
        if (mdblist.isNotEmpty()) runCatching {
            val a = get("https://api.mdblist.com/imdb/${if (series) "show" else "movie"}/${m.id}?apikey=${Uri.encode(mdblist)}")
                .getJSONArray("ratings")
            val list = (0 until a.length()).map { a.getJSONObject(it) }
                .filter { !it.isNull("value") }
                .map { "${it.optString("source")} ${it.opt("value")}" }
            out = out.copy(ratings = list.joinToString("  ·  "))
        }.onFailure { failed += "MDBList" }
        if (failed.isEmpty()) out else out.copy(error = "Não consegui consultar: ${failed.joinToString()}. Confira a chave.")
    }
}

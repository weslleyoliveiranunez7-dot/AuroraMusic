package com.aurora.music.ui.addons

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*
import org.json.JSONArray
import org.json.JSONObject

/** Um item assistido pela metade. videoId é o filme ou o episódio. */
data class Progress(val meta: Meta, val videoId: String, val title: String, val pos: Long, val dur: Long)

/** Biblioteca (salvos) e continuar assistindo, guardados no aparelho. */
object LibraryStore {
    private var prefs: SharedPreferences? = null
    var saved by mutableStateOf<List<Meta>>(emptyList())
        private set
    var watching by mutableStateOf<List<Progress>>(emptyList())
        private set

    fun reload(context: Context) { prefs = null; init(context) }

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(Profiles.name("library"), Context.MODE_PRIVATE)
        prefs = p
        saved = list(p.getString("saved", "[]")).map { meta(it) }
        watching = list(p.getString("watching", "[]")).map {
            Progress(meta(it), it.getString("video"), it.getString("title"), it.getLong("pos"), it.getLong("dur"))
        }
    }

    private fun list(s: String?) = runCatching {
        val a = JSONArray(s)
        (0 until a.length()).map { a.getJSONObject(it) }
    }.getOrDefault(emptyList())

    private fun meta(j: JSONObject) = Meta(j.getString("id"), j.getString("type"), j.getString("name"), j.optString("poster"))
    private fun json(m: Meta) = JSONObject().put("id", m.id).put("type", m.type).put("name", m.name).put("poster", m.poster)

    fun toggle(m: Meta) {
        saved = if (saved.any { it.id == m.id }) saved.filter { it.id != m.id } else listOf(m) + saved
        prefs?.edit()?.putString("saved", JSONArray(saved.map { json(it) }).toString())?.apply()
    }

    fun esquecer(videoId: String) {
        watching = watching.filter { it.videoId != videoId }
        gravar()
    }

    fun position(videoId: String) = watching.firstOrNull { it.videoId == videoId }?.pos ?: 0L

    /** Acima de 92% conta como visto e sai da fileira. */
    fun progress(p: Progress) {
        if (p.dur <= 0 || p.pos < 10_000) return
        val rest = watching.filter { it.meta.id != p.meta.id }
        val done = p.pos > p.dur * 92 / 100
        if (done) Sync.markWatched(p.meta, p.videoId) // Trakt e Simkl (se conectados)
        watching = if (done) rest else (listOf(p) + rest).take(30)
        gravar()
    }

    private fun gravar() {
        val out = watching.map { json(it.meta).put("video", it.videoId).put("title", it.title).put("pos", it.pos).put("dur", it.dur) }
        prefs?.edit()?.putString("watching", JSONArray(out).toString())?.apply()
    }
}

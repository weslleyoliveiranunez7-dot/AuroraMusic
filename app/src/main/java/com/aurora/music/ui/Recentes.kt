package com.aurora.music.ui

import android.content.Context
import androidx.compose.runtime.*
import com.aurora.music.ui.addons.Profiles
import com.aurora.music.ui.addons.Progress
import org.json.JSONArray
import org.json.JSONObject

class PlayedGame(val name: String, val url: String, val image: String, val poki: Boolean)

/** Últimos jogos abertos, separados por perfil. */
object RecentGames {
    private var file = ""
    private var context: Context? = null
    var list by mutableStateOf<List<PlayedGame>>(emptyList())
        private set

    fun init(c: Context) {
        context = c.applicationContext
        val name = Profiles.name("recent_games")
        if (name == file) return
        file = name
        list = runCatching {
            val a = JSONArray(c.getSharedPreferences(name, 0).getString("list", "[]"))
            (0 until a.length()).map { a.getJSONObject(it) }
                .map { PlayedGame(it.getString("name"), it.getString("url"), it.optString("image"), it.getBoolean("poki")) }
        }.getOrDefault(emptyList())
    }

    fun add(c: Context, g: PlayedGame) {
        init(c)
        list = (listOf(g) + list.filter { it.url != g.url }).take(8)
        val a = JSONArray(list.map { JSONObject().put("name", it.name).put("url", it.url).put("image", it.image).put("poki", it.poki) })
        context?.getSharedPreferences(file, 0)?.edit()?.putString("list", a.toString())?.apply()
    }
}

/** Episódio que a home pediu para a tela de Filmes abrir. */
object PendingResume {
    var item by mutableStateOf<Progress?>(null)
}

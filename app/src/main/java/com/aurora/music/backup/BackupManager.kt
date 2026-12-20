package com.aurora.music.backup

import android.content.Context
import android.net.Uri
import com.aurora.music.ambient.AmbientSettings
import com.aurora.music.playback.AudioSettings
import com.aurora.music.playback.ExtraSettings
import com.aurora.music.ui.theme.AppAppearance
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Backup das configurações (SharedPreferences) em um arquivo JSON. Dados sensíveis (token, cookie, login) ficam de fora. */
object BackupManager {
    private val SKIP = listOf("token", "cookie", "auth", "session", "crash", "androidx", "webview")

    private fun skip(name: String) = SKIP.any { name.contains(it, ignoreCase = true) }

    fun export(ctx: Context, uri: Uri): Boolean = runCatching {
        val dir = File(ctx.applicationInfo.dataDir, "shared_prefs")
        val all = JSONObject()
        dir.listFiles()?.forEach { f ->
            if (!f.name.endsWith(".xml")) return@forEach
            val name = f.name.removeSuffix(".xml")
            if (skip(name)) return@forEach
            val o = JSONObject()
            for ((k, v) in ctx.getSharedPreferences(name, Context.MODE_PRIVATE).all) {
                val e = JSONObject()
                when (v) {
                    is Boolean -> e.put("t", "b").put("v", v)
                    is Int -> e.put("t", "i").put("v", v)
                    is Long -> e.put("t", "l").put("v", v)
                    is Float -> e.put("t", "f").put("v", v.toDouble())
                    is String -> e.put("t", "s").put("v", v)
                    is Set<*> -> e.put("t", "set").put("v", JSONArray(v.map { it.toString() }))
                    else -> continue
                }
                o.put(k, e)
            }
            all.put(name, o)
        }
        val root = JSONObject().put("app", "PandaMusic").put("version", 1).put("prefs", all)
        ctx.contentResolver.openOutputStream(uri)?.use { it.write(root.toString(2).toByteArray()) } ?: error("sem saída")
        true
    }.getOrDefault(false)

    /** Retorna quantas configurações foram restauradas, ou -1 se o arquivo for inválido. */
    fun restore(ctx: Context, uri: Uri): Int = runCatching {
        val text = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
        val root = JSONObject(text)
        require(root.optString("app") == "PandaMusic")
        val all = root.getJSONObject("prefs")
        var n = 0
        for (name in all.keys()) {
            if (skip(name)) continue
            val o = all.getJSONObject(name)
            val ed = ctx.getSharedPreferences(name, Context.MODE_PRIVATE).edit()
            for (k in o.keys()) {
                val e = o.getJSONObject(k)
                when (e.getString("t")) {
                    "b" -> ed.putBoolean(k, e.getBoolean("v"))
                    "i" -> ed.putInt(k, e.getInt("v"))
                    "l" -> ed.putLong(k, e.getLong("v"))
                    "f" -> ed.putFloat(k, e.getDouble("v").toFloat())
                    "s" -> ed.putString(k, e.getString("v"))
                    "set" -> {
                        val a = e.getJSONArray("v")
                        ed.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet())
                    }
                    else -> continue
                }
                n++
            }
            ed.apply()
        }
        runCatching { AmbientSettings.init(ctx) }
        runCatching { AppAppearance.init(ctx) }
        runCatching { AudioSettings.init(ctx) }
        runCatching { ExtraSettings.init(ctx) }
        n
    }.getOrDefault(-1)
}

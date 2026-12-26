package com.aurora.music.ui.addons

import android.content.Context
import org.json.JSONObject

/** Aprende com o tempo assistido (deste ano e do anterior) e sugere o que ainda não foi visto. */
internal suspend fun paraVoce(context: Context, tipo: String): Pair<String, List<Meta>> {
    val p = context.getSharedPreferences(Profiles.name("historico"), Context.MODE_PRIVATE)
    val ano = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
    val pesos = mutableMapOf<String, Int>()
    val vistos = LibraryStore.watching.map { it.meta.id }.toMutableSet()
    for ((a, fator) in listOf(ano to 3, ano - 1 to 1)) {
        val j = runCatching { JSONObject(p.getString("a$a", "{}") ?: "{}") }.getOrDefault(JSONObject())
        j.optJSONObject("titulos")?.let { t -> t.keys().forEach { vistos.add(it) } }
        j.optJSONObject("generos")?.let { g -> g.keys().forEach { pesos[it] = (pesos[it] ?: 0) + g.optInt(it) * fator } }
    }
    val gostos = pesos.entries.sortedByDescending { it.value }.take(3).map { it.key }
    val listas = gostos.map { genero ->
        var achados = emptyList<Meta>()
        for (a in AddonStore.addons) {
            val c = a.catalogs.firstOrNull { (tipo.isEmpty() || it.type == tipo) && !it.needsExtra && genero in it.genres } ?: continue
            achados = runCatching { AddonStore.catalog(a, c, "", genero) }.getOrDefault(emptyList()).filter { it.id !in vistos }
            if (achados.isNotEmpty()) break
        }
        achados
    }
    // intercala os gêneros, com o favorito na frente
    val mistura = (0 until (listas.maxOfOrNull { it.size } ?: 0)).flatMap { i -> listas.mapNotNull { it.getOrNull(i) } }
    return gostos.take(2).joinToString(" e ") to mistura.distinctBy { it.id }.take(24)
}

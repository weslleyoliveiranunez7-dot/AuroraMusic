package com.aurora.music.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color

/** Personalização do app: cor de destaque e fundo preto puro (AMOLED). Estado do Compose, UI reage na hora. */
object AppAppearance {
    val accents: List<Pair<String, Color>> = listOf(
        "Verde" to Color(0xFF1DB954),
        "Roxo" to Color(0xFF7C3AED),
        "Azul" to Color(0xFF3FA9F5),
        "Rosa" to Color(0xFFFF4D6D),
        "Laranja" to Color(0xFFFF8A00),
        "Amarelo" to Color(0xFFFFD60A),
        "Limão" to Color(0xFFD7FF3F),
        "Vermelho" to Color(0xFFE50914),
    )

    private var prefs: SharedPreferences? = null
    private val accentState = mutableStateOf(accents.lastIndex)
    private val amoledState = mutableStateOf(false)

    val accentIdx: Int get() = accentState.value
    val accent: Color get() = accents[accentState.value.coerceIn(0, accents.lastIndex)].second
    val amoled: Boolean get() = amoledState.value

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences("appearance", Context.MODE_PRIVATE)
        prefs = p
        accentState.value = p.getInt("accent", accents.lastIndex).coerceIn(0, accents.lastIndex)
        amoledState.value = p.getBoolean("amoled", false)
    }

    fun setAccent(i: Int) { accentState.value = i; prefs?.edit()?.putInt("accent", i)?.apply() }
    fun setAmoled(v: Boolean) { amoledState.value = v; prefs?.edit()?.putBoolean("amoled", v)?.apply() }
}

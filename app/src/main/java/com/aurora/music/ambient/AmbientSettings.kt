package com.aurora.music.ambient

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf

/** Animações de letra da tela de descanso. [MIX] alterna entre as outras a cada 2 linhas. */
enum class AmbientStyle(val id: String, val label: String) {
    CONSTELLATION("constellation", "Constelação"),
    MESSAGE("message", "Mensagem"),
    MAGAZINE("magazine", "Revista"),
    ONE_BY_ONE("one", "Uma por vez"),
    POSTER("poster", "Pôster"),
    AURA("aura", "Aura"),
    MIX("mix", "Misturar tudo");

    companion object {
        fun fromId(id: String?): AmbientStyle = entries.firstOrNull { it.id == id } ?: MIX
    }
}

/**
 * Configurações da tela de descanso (SharedPreferences + estado do Compose, para a UI reagir).
 * Mesmo padrão do AudioSettings: UI e serviço vivem no mesmo processo.
 */
object AmbientSettings {
    private var prefs: SharedPreferences? = null

    private val enabledState = mutableStateOf(true)
    private val clockState = mutableStateOf(true)
    private val lightsState = mutableStateOf(true)
    private val saverState = mutableStateOf(true)
    private val styleState = mutableStateOf(AmbientStyle.MIX)
    private val clipState = mutableStateOf(false)

    val enabled: Boolean get() = enabledState.value
    val showClock: Boolean get() = clockState.value
    val lights: Boolean get() = lightsState.value
    val saver: Boolean get() = saverState.value
    val style: AmbientStyle get() = styleState.value
    /** Mostra o clipe do YouTube no fundo da tela de descanso (músicas online). */
    val clip: Boolean get() = clipState.value

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences("ambient", Context.MODE_PRIVATE)
        prefs = p
        enabledState.value = p.getBoolean("enabled", true)
        clockState.value = p.getBoolean("clock", true)
        lightsState.value = p.getBoolean("lights", true)
        saverState.value = p.getBoolean("saver", true)
        styleState.value = AmbientStyle.fromId(p.getString("style", null))
        clipState.value = p.getBoolean("clip", false)
    }

    fun setEnabled(v: Boolean) {
        enabledState.value = v
        prefs?.edit()?.putBoolean("enabled", v)?.apply()
    }

    fun setShowClock(v: Boolean) {
        clockState.value = v
        prefs?.edit()?.putBoolean("clock", v)?.apply()
    }

    fun setLights(v: Boolean) {
        lightsState.value = v
        prefs?.edit()?.putBoolean("lights", v)?.apply()
    }

    fun setSaver(v: Boolean) {
        saverState.value = v
        prefs?.edit()?.putBoolean("saver", v)?.apply()
    }

    fun setClip(v: Boolean) {
        clipState.value = v
        prefs?.edit()?.putBoolean("clip", v)?.apply()
    }

    fun setStyle(s: AmbientStyle) {
        styleState.value = s
        prefs?.edit()?.putString("style", s.id)?.apply()
    }
}

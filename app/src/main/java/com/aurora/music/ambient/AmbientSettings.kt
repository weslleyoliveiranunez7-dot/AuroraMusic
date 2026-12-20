package com.aurora.music.ambient

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color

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

/** Fundo da tela de descanso: capa do álbum, degradê animado ou cor sólida. */
enum class AmbientWallpaper(val id: String, val label: String) {
    COVER("cover", "Capa"),
    GRADIENT("gradient", "Degradê"),
    SOLID("solid", "Cor sólida");

    companion object {
        fun fromId(id: String?): AmbientWallpaper = entries.firstOrNull { it.id == id } ?: COVER
    }
}

/** Paletas oferecidas nas configurações. */
object AmbientPalette {
    val gradients: List<Pair<String, List<Color>>> = listOf(
        "Aurora" to listOf(Color(0xFF0F2027), Color(0xFF2C5364), Color(0xFF7C3AED)),
        "Pôr do sol" to listOf(Color(0xFF2B0B3A), Color(0xFFB5179E), Color(0xFFFF9E00)),
        "Oceano" to listOf(Color(0xFF020B1F), Color(0xFF0B3D91), Color(0xFF00C2D1)),
        "Floresta" to listOf(Color(0xFF04140E), Color(0xFF0B6B4B), Color(0xFFB8F27B)),
        "Chiclete" to listOf(Color(0xFF1B0B2E), Color(0xFFE63E8B), Color(0xFF5BC8FF)),
        "Brasa" to listOf(Color(0xFF120506), Color(0xFF8E1B1B), Color(0xFFFFB703)),
        "Noite" to listOf(Color(0xFF000000), Color(0xFF0D1B3E), Color(0xFF3A1C71)),
    )
    val solids: List<Color> = listOf(
        Color(0xFF000000), Color(0xFF0B1020), Color(0xFF1A0F2E), Color(0xFF0E2A24),
        Color(0xFF2B1111), Color(0xFF14213D), Color(0xFF7C3AED), Color(0xFF1DB954), Color(0xFFE63946),
    )
    /** Índice 0 = automático (cor da capa). */
    val accents: List<Color?> = listOf(
        null, Color(0xFF7C3AED), Color(0xFF1DB954), Color(0xFFFF4D6D),
        Color(0xFF3FA9F5), Color(0xFFFFB703), Color(0xFFD7FF3F), Color(0xFFFFFFFF),
    )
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
    private val wallpaperState = mutableStateOf(AmbientWallpaper.COVER)
    private val gradientState = mutableStateOf(0)
    private val solidState = mutableStateOf(0)
    private val accentState = mutableStateOf(0)
    private val dimState = mutableStateOf(0.35f)
    private val particlesState = mutableStateOf(true)
    private val clockScaleState = mutableStateOf(1f)

    val enabled: Boolean get() = enabledState.value
    val showClock: Boolean get() = clockState.value
    val lights: Boolean get() = lightsState.value
    val saver: Boolean get() = saverState.value
    val style: AmbientStyle get() = styleState.value
    /** Mostra o clipe do YouTube no fundo da tela de descanso (músicas online). */
    val clip: Boolean get() = clipState.value

    val wallpaper: AmbientWallpaper get() = wallpaperState.value
    val gradientIdx: Int get() = gradientState.value
    val solidIdx: Int get() = solidState.value
    /** 0 = automático (cor da capa). */
    val accentIdx: Int get() = accentState.value
    /** Quanto escurecer o fundo (0.1–0.8). */
    val dim: Float get() = dimState.value
    val particles: Boolean get() = particlesState.value
    val clockScale: Float get() = clockScaleState.value

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences("ambient", Context.MODE_PRIVATE)
        prefs = p
        enabledState.value = p.getBoolean("enabled", true)
        clockState.value = p.getBoolean("clock", true)
        lightsState.value = p.getBoolean("lights", true)
        saverState.value = p.getBoolean("saver", true)
        styleState.value = AmbientStyle.fromId(p.getString("style", null))
        clipState.value = p.getBoolean("clip", false)
        wallpaperState.value = AmbientWallpaper.fromId(p.getString("wallpaper", null))
        gradientState.value = p.getInt("gradient", 0).coerceIn(0, AmbientPalette.gradients.lastIndex)
        solidState.value = p.getInt("solid", 0).coerceIn(0, AmbientPalette.solids.lastIndex)
        accentState.value = p.getInt("accent", 0).coerceIn(0, AmbientPalette.accents.lastIndex)
        dimState.value = p.getFloat("dim", 0.35f).coerceIn(0.1f, 0.8f)
        particlesState.value = p.getBoolean("particles", true)
        clockScaleState.value = p.getFloat("clockScale", 1f).coerceIn(0.6f, 1.4f)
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

    fun setWallpaper(w: AmbientWallpaper) { wallpaperState.value = w; prefs?.edit()?.putString("wallpaper", w.id)?.apply() }
    fun setGradient(i: Int) { gradientState.value = i; prefs?.edit()?.putInt("gradient", i)?.apply() }
    fun setSolid(i: Int) { solidState.value = i; prefs?.edit()?.putInt("solid", i)?.apply() }
    fun setAccent(i: Int) { accentState.value = i; prefs?.edit()?.putInt("accent", i)?.apply() }
    fun setDim(v: Float) { dimState.value = v; prefs?.edit()?.putFloat("dim", v)?.apply() }
    fun setParticles(v: Boolean) { particlesState.value = v; prefs?.edit()?.putBoolean("particles", v)?.apply() }
    fun setClockScale(v: Float) { clockScaleState.value = v; prefs?.edit()?.putFloat("clockScale", v)?.apply() }
}

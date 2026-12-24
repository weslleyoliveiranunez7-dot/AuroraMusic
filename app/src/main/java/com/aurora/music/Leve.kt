package com.aurora.music

import android.app.ActivityManager
import android.content.Context
import androidx.compose.runtime.*

/** Modo leve para aparelho fraco (TV box antiga): menos memória, sem efeitos e vídeo até 720p. */
object Leve {
    private var app: Context? = null
    private var weak = false
    var mode by mutableStateOf("auto")
        private set
    val on: Boolean get() = mode == "on" || (mode == "auto" && weak)

    fun init(c: Context) {
        app = c.applicationContext
        val manager = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo().also { manager.getMemoryInfo(it) }
        val tv = c.resources.configuration.uiMode and 15 == 4
        weak = BuildConfig.TV_BUILD || tv || manager.isLowRamDevice || info.totalMem <= 2_500_000_000L
        mode = c.getSharedPreferences("leve", 0).getString("mode", "auto") ?: "auto"
    }

    fun cycle() {
        mode = when (mode) { "auto" -> "on"; "on" -> "off"; else -> "auto" }
        app?.getSharedPreferences("leve", 0)?.edit()?.putString("mode", mode)?.apply()
    }

    fun label() = when (mode) { "on" -> "Ligado"; "off" -> "Desligado"; else -> "Automático" }

    /** Quantos itens um cache de imagens pode guardar. */
    fun cache(normal: Int) = if (on) (normal / 4).coerceAtLeast(4) else normal
}

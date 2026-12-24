package com.aurora.music

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.runtime.*
import androidx.media3.common.Player

/** Baixa a qualidade do vídeo quando a rede é cobrada (dados móveis). */
object Economia {
    private var app: Context? = null
    var enabled by mutableStateOf(true)
        private set

    fun init(c: Context) {
        app = c.applicationContext
        enabled = c.getSharedPreferences("economia", 0).getBoolean("on", true)
    }

    fun toggle() {
        enabled = !enabled
        app?.getSharedPreferences("economia", 0)?.edit()?.putBoolean("on", enabled)?.apply()
    }

    val on: Boolean get() = enabled && (app?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager)?.isActiveNetworkMetered == true

    fun limit(p: Player) {
        if (Leve.on) p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setMaxVideoSize(1280, 720).build()
        if (on) p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setMaxVideoSize(854, 480).setMaxVideoBitrate(1_500_000).build()
    }
}

package com.aurora.music

import android.app.Application
import com.aurora.music.ambient.AmbientSettings
import com.aurora.music.crash.CrashLogger
import com.aurora.music.library.LibraryRepository
import com.aurora.music.online.OnlineStore
import com.aurora.music.playback.AudioSettings

class AuroraApplication : Application() {
    val library by lazy { LibraryRepository(this) }

    override fun onCreate() {
        super.onCreate()
        CrashLogger.install(this)
        Leve.init(this)
        Economia.init(this)
        com.aurora.music.ui.ImageCache.init(this)
        AudioSettings.init(this)
        AmbientSettings.init(this)
        com.aurora.music.ui.theme.AppAppearance.init(this)
        OnlineStore.init(this)
        com.aurora.music.ui.AvisoEpisodios.schedule(this)
    }
}

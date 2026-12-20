package com.aurora.music

import android.app.Application
import com.aurora.music.ambient.AmbientSettings
import com.aurora.music.crash.CrashLogger
import com.aurora.music.playback.AudioSettings

class AuroraApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLogger.install(this)
        AudioSettings.init(this)
        AmbientSettings.init(this)
    }
}

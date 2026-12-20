package com.aurora.music

import android.app.Application
import com.aurora.music.crash.CrashLogger

class AuroraApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLogger.install(this)
    }
}

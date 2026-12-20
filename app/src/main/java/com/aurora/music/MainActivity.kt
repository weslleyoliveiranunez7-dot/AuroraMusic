package com.aurora.music

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.aurora.music.playback.PlaybackController
import com.aurora.music.ui.NowPlayingScreen
import com.aurora.music.ui.theme.AuroraTheme

class MainActivity : ComponentActivity() {

    private val controller by lazy { PlaybackController(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AuroraTheme {
                val state by controller.state.collectAsState()

                val notificationPermission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { /* sem notificação o áudio ainda toca; só some o controle na barra */ }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= 33) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                val picker = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenMultipleDocuments(),
                ) { uris: List<Uri> ->
                    uris.forEach {
                        runCatching {
                            contentResolver.takePersistableUriPermission(
                                it, Intent.FLAG_GRANT_READ_URI_PERMISSION,
                            )
                        }
                    }
                    controller.playAll(uris)
                }

                NowPlayingScreen(
                    state = state,
                    positionProvider = controller::positionMs,
                    onAddMusic = { picker.launch(arrayOf("audio/*")) },
                    onToggle = controller::togglePlay,
                    onNext = controller::next,
                    onPrevious = controller::previous,
                    onSeek = controller::seekTo,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        controller.connect()
    }

    override fun onStop() {
        controller.release()
        super.onStop()
    }
}

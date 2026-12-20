package com.aurora.music

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.aurora.music.library.MediaStoreRepository
import com.aurora.music.library.Track
import com.aurora.music.playback.PlaybackController
import com.aurora.music.ui.AuroraApp
import com.aurora.music.ui.theme.AuroraTheme

class MainActivity : ComponentActivity() {

    private val controller by lazy { PlaybackController(this) }
    private val repository by lazy { MediaStoreRepository(this) }

    private fun hasAudioPermission() = ContextCompat.checkSelfPermission(
        this, MediaStoreRepository.requiredPermission(),
    ) == PackageManager.PERMISSION_GRANTED

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AuroraTheme {
                val state by controller.state.collectAsState()
                var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
                var audioGranted by remember { mutableStateOf(hasAudioPermission()) }

                val notificationPermission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { /* sem notificação o áudio ainda toca; só some o controle na barra */ }

                val audioPermission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { audioGranted = it }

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

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= 33) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                LaunchedEffect(audioGranted) {
                    if (audioGranted) tracks = repository.loadTracks()
                }

                AuroraApp(
                    state = state,
                    tracks = tracks,
                    hasAudioPermission = audioGranted,
                    positionProvider = controller::positionMs,
                    onRequestPermission = {
                        audioPermission.launch(MediaStoreRepository.requiredPermission())
                    },
                    onAddFiles = { picker.launch(arrayOf("audio/*")) },
                    onPlayQueue = controller::playQueue,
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

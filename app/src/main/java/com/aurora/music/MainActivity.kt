package com.aurora.music

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.aurora.music.ambient.AmbientSettings
import com.aurora.music.ambient.FlatDetector
import com.aurora.music.crash.CrashLogger
import com.aurora.music.crash.CrashScreen
import com.aurora.music.data.MusicRepository
import com.aurora.music.library.MediaStoreRepository
import com.aurora.music.library.Track
import com.aurora.music.playback.PlaybackController
import com.aurora.music.ui.AuroraApp
import com.aurora.music.ui.theme.AuroraTheme

class MainActivity : ComponentActivity() {

    private val controller by lazy { PlaybackController(this) }
    private val mediaStore by lazy { MediaStoreRepository(this) }
    private val musicRepository by lazy { MusicRepository(this) }

    private var refreshTick by mutableIntStateOf(0)

    // Tela de descanso: celular deitado (sensor só roda com o app na tela).
    private var isStarted by mutableStateOf(false)
    private var flat by mutableStateOf(false)

    private fun hasAudioPermission() = ContextCompat.checkSelfPermission(
        this, MediaStoreRepository.requiredPermission(),
    ) == PackageManager.PERMISSION_GRANTED

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AuroraTheme {
                var crashReport by remember { mutableStateOf(CrashLogger.read(this@MainActivity)) }
                val report = crashReport
                if (report != null) {
                    CrashScreen(
                        report = report,
                        onCopy = {
                            val cm = getSystemService(ClipboardManager::class.java)
                            cm?.setPrimaryClip(ClipData.newPlainText("Aurora crash", report))
                            Toast.makeText(this@MainActivity, "Erro copiado", Toast.LENGTH_SHORT).show()
                        },
                        onContinue = {
                            CrashLogger.clear(this@MainActivity)
                            crashReport = null
                        },
                    )
                } else {
                    MainContent()
                }
            }
        }
    }

    @Composable
    private fun MainContent() {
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
                    contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            controller.playAll(uris)
        }

        val ambientEnabled = AmbientSettings.enabled
        DisposableEffect(ambientEnabled, isStarted) {
            if (!ambientEnabled || !isStarted) {
                flat = false
                return@DisposableEffect onDispose { }
            }
            val detector = FlatDetector(this@MainActivity) { flat = it }
            detector.start()
            onDispose {
                detector.stop()
                flat = false
            }
        }

        LaunchedEffect(Unit) {
            if (Build.VERSION.SDK_INT >= 33) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // Recarrega ao permitir e toda vez que o app volta para a tela (músicas novas).
        LaunchedEffect(audioGranted, refreshTick) {
            if (audioGranted) tracks = mediaStore.loadTracks()
        }

        AuroraApp(
            state = state,
            tracks = tracks,
            hasAudioPermission = audioGranted,
            repository = musicRepository,
            positionProvider = controller::positionMs,
            onRequestPermission = { audioPermission.launch(MediaStoreRepository.requiredPermission()) },
            onAddFiles = { picker.launch(arrayOf("audio/*")) },
            onPlayQueue = controller::playQueue,
            onToggle = controller::togglePlay,
            onNext = controller::next,
            onPrevious = controller::previous,
            onSeek = controller::seekTo,
            ambientFlat = flat,
        )
    }

    override fun onStart() {
        super.onStart()
        controller.connect()
        refreshTick++
        isStarted = true
    }

    override fun onStop() {
        isStarted = false
        controller.release()
        super.onStop()
    }
}

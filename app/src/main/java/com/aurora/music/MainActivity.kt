package com.aurora.music

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.aurora.music.ambient.AmbientSettings
import com.aurora.music.online.OnlineSettings
import com.aurora.music.ambient.FlatDetector
import com.aurora.music.crash.CrashLogger
import com.aurora.music.crash.CrashScreen
import com.aurora.music.data.MusicRepository
import com.aurora.music.playback.PlaybackController
import com.aurora.music.ui.AuroraApp
import com.aurora.music.ui.FolderSetupScreen
import com.aurora.music.ui.theme.AuroraTheme

class MainActivity : ComponentActivity() {

    private val controller by lazy { PlaybackController(this) }
    private val library by lazy { (application as AuroraApplication).library }
    private val musicRepository by lazy { MusicRepository(this) }

    // Tela de descanso: celular deitado (sensor só roda com o app na tela).
    private var isStarted by mutableStateOf(false)
    private var flat by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Aurora) // sai do tema de abertura (logo) para o tema normal
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        library.load()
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
        val lib by library.state.collectAsState()

        val notificationPermission = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { /* sem notificação o áudio ainda toca; só some o controle na barra */ }

        // Escolha da pasta (uma vez): a permissão fica guardada e o Android lembra nas próximas aberturas.
        val folderPicker = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocumentTree(),
        ) { uri: Uri? ->
            if (uri != null) {
                runCatching {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                library.setFolder(uri)
            }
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
            if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        // TV box: nunca pede pasta, abre direto no modo online
        if (!BuildConfig.TV_BUILD && !lib.hasFolder && !OnlineSettings.skipFolder) {
            FolderSetupScreen(onPick = { folderPicker.launch(null) }, onSkip = { OnlineSettings.setSkipFolder(true) })
        } else {
            AuroraApp(
                state = state,
                lib = lib,
                repository = musicRepository,
                positionProvider = controller::positionMs,
                onPickFolder = {
                    if (BuildConfig.TV_BUILD) Toast.makeText(this@MainActivity, "Na TV box o app usa só o modo online", Toast.LENGTH_LONG).show()
                    else folderPicker.launch(null)
                },
                onRescan = library::refresh,
                onPlayQueue = controller::playQueue,
                onToggle = controller::togglePlay,
                onNext = controller::next,
                onPrevious = controller::previous,
                onSeek = controller::seekTo,
                onShuffle = controller::toggleShuffle,
                onRepeat = controller::cycleRepeat,
                ambientFlat = flat,
            )
        }
    }

    override fun onStart() {
        super.onStart()
        controller.connect()
        library.refreshIfStale()
        isStarted = true
    }

    override fun onStop() {
        isStarted = false
        controller.release()
        super.onStop()
    }
}

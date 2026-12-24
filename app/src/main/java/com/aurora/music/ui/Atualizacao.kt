package com.aurora.music.ui

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.aurora.music.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private class Release(val code: Int, val apk: String)

private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
    connectTimeout = 10_000
    readTimeout = 30_000
}

private fun latest(): Release? = runCatching {
    val json = JSONObject(open("https://api.github.com/repos/${BuildConfig.REPO}/releases/latest").inputStream.bufferedReader().use { it.readText() })
    val code = json.getString("tag_name").removePrefix("v").toInt()
    val wanted = if (BuildConfig.TV_BUILD) "panda-tv.apk" else "panda-celular.apk"
    val assets = json.getJSONArray("assets")
    val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.first { it.getString("name") == wanted }
    Release(code, apk.getString("browser_download_url"))
}.getOrNull()

private const val ACTION = "com.aurora.music.INSTALL_STATUS"
private var listening = false

/** Recebe a resposta do instalador; quando o Android pede confirmação, abre a tela dele. */
private fun listen(context: Context) {
    if (listening) return
    listening = true
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            if (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -999) != PackageInstaller.STATUS_PENDING_USER_ACTION) return
            @Suppress("DEPRECATION")
            val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
            runCatching { c.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
    ContextCompat.registerReceiver(context, receiver, IntentFilter(ACTION), ContextCompat.RECEIVER_NOT_EXPORTED)
}

private fun install(context: Context, url: String) {
    listen(context)
    val installer = context.packageManager.packageInstaller
    val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
    params.setAppPackageName(context.packageName)
    if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
    val id = installer.createSession(params)
    try {
        installer.openSession(id).use { session ->
            open(url).inputStream.use { input ->
                session.openWrite("panda.apk", 0, -1).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val status = PendingIntent.getBroadcast(context, id, Intent(ACTION).setPackage(context.packageName), flags)
            session.commit(status.intentSender)
        }
    } catch (e: Exception) {
        runCatching { installer.abandonSession(id) }
        throw e
    }
}

/** Ao abrir o app, avisa se há versão nova no GitHub. */
@Composable
fun UpdatePrompt() {
    if (!BuildConfig.SIGNED || BuildConfig.REPO.isEmpty()) return
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<Release?>(null) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        release = withContext(Dispatchers.IO) { latest() }?.takeIf { it.code > BuildConfig.VERSION_CODE }
    }
    val r = release ?: return
    AlertDialog(
        onDismissRequest = { release = null },
        title = { com.aurora.music.ui.Escurecer(); Text("Nova versão do Panda") },
        text = { Text(status.ifEmpty { "A versão ${r.code} está pronta. Atualizar agora?" }) },
        confirmButton = {
            TextButton(modifier = Modifier.tvFocus(), enabled = !busy, onClick = {
                if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
                    status = "Permita que o Panda instale apps, volte e toque em Atualizar."
                    val settings = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:${context.packageName}"))
                    runCatching { context.startActivity(settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                } else {
                    busy = true
                    status = "Baixando…"
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { runCatching { install(context, r.apk) }.isSuccess }
                        status = if (ok) "Instalando…" else "Não consegui baixar. Tente de novo."
                        busy = false
                    }
                }
            }) { Text("Atualizar") }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocus(), onClick = { release = null }) { Text("Depois") } },
    )
}

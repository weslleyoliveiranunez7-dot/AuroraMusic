package com.aurora.music.ui.addons

import com.aurora.music.ui.tvFocus
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

private const val HOME = "https://stremio-addons.net"

/** Navegador só para achar addons: links stremio:// e manifest.json viram "Instalar?". */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AddonBrowser(onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var web by remember { mutableStateOf<WebView?>(null) }
    var address by remember { mutableStateOf(HOME) }
    val focus = LocalFocusManager.current
    var pending by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("") }
    fun back() { val w = web; if (w != null && w.canGoBack()) w.goBack() else onClose() }

    Dialog(::back, DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler { back() }
        Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding().imePadding()) {
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(modifier = Modifier.tvFocus(), onClick = ::back) { Text("‹", fontSize = 24.sp) }
                OutlinedTextField(address, { address = it }, Modifier.weight(1f).onPreviewKeyEvent {
                    // o campo de texto prende o controle: cima/baixo saem dele
                    val dir = when (it.key) { Key.DirectionDown -> FocusDirection.Down; Key.DirectionUp -> FocusDirection.Up; else -> null }
                    if (dir != null && it.type == KeyEventType.KeyDown) focus.moveFocus(dir)
                    dir != null
                }, singleLine = true)
                TextButton(modifier = Modifier.tvFocus(), onClick = {
                    val a = address.trim()
                    if (a.startsWith("stremio://") || a.endsWith("/manifest.json")) pending = a
                    else web?.loadUrl(if (a.startsWith("http")) a else "https://$a")
                }) { Text("Ir") }
                TextButton(modifier = Modifier.tvFocus(), onClick = onClose) { Text("✕") }
            }
            if (status.isNotEmpty()) Text(status, color = Color.White, modifier = Modifier.padding(horizontal = 16.dp))
            AndroidView(modifier = Modifier.weight(1f).fillMaxWidth(), factory = { c ->
                WebView(c).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val url = request.url.toString()
                            if (request.url.scheme == "stremio" || request.url.path.orEmpty().endsWith("/manifest.json")) {
                                pending = url
                                return true
                            }
                            return request.url.scheme != "https" && request.url.scheme != "http"
                        }
                        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) { address = url }
                    }
                    isFocusable = true
                    isFocusableInTouchMode = true
                    loadUrl(HOME)
                    web = this
                }
            }, onRelease = { it.destroy() })
        }
        pending?.let { url ->
            AlertDialog(
                onDismissRequest = { pending = null },
                title = { com.aurora.music.ui.Escurecer(); Text("Instalar addon?") },
                text = { Text("De: ${Uri.parse(url).host}\nInstale só addons em que você confia e com conteúdo que tem direito de assistir.") },
                confirmButton = {
                    TextButton(onClick = {
                        pending = null
                        status = "Instalando…"
                        scope.launch {
                            status = runCatching { AddonStore.install(url) }.fold({ "Instalado" }, { "Não consegui instalar esse addon." })
                        }
                    }) { Text("Instalar") }
                },
                dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancelar") } },
            )
        }
    }
}

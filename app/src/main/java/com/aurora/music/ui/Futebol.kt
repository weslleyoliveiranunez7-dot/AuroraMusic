package com.aurora.music.ui

import android.annotation.SuppressLint
import android.view.View
import android.view.ViewGroup
import android.webkit.*
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

// Aba "Ao vivo" de cada canal oficial: o próprio YouTube mantém a lista em dia.
private val CANAIS = listOf("CazéTV" to "https://m.youtube.com/@CazeTV/streams", "ge tv" to "https://m.youtube.com/@getv/streams")

@Composable
fun AreaFutebol() {
    var canal by remember { mutableStateOf<Int?>(null) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text("Futebol ao vivo", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 20.dp, bottom = 10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CANAIS.forEachIndexed { i, (nome, _) ->
                Column(Modifier.weight(1f).tvFocus(10).clip(RoundedCornerShape(10.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF12603A), Color(0xFF06210F))))
                    .clickable { canal = i }.padding(16.dp)) {
                    Text("⚽ $nome", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Black)
                    Text("Últimas transmissões", color = Color.LightGray, fontSize = 12.sp)
                }
            }
        }
    }
    canal?.let { TelaFutebol(it) { canal = null } }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun TelaFutebol(inicial: Int, fechar: () -> Unit) {
    var atual by remember { mutableIntStateOf(inicial) }
    var web by remember { mutableStateOf<WebView?>(null) }
    var cheia by remember { mutableStateOf<View?>(null) }
    var sair by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    // o "voltar" fecha a tela cheia, depois volta a página, depois fecha a área
    Dialog({
        if (cheia != null) sair?.onCustomViewHidden() else if (web?.canGoBack() == true) web?.goBack() else fechar()
    }, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
            Column {
                Row {
                    CANAIS.forEachIndexed { i, (nome, url) ->
                        TextButton({ atual = i; web?.loadUrl(url) }, Modifier.tvFocus()) { Text(nome, color = if (i == atual) Color.White else Color.Gray, fontWeight = FontWeight.Bold) }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(fechar, Modifier.tvFocus()) { Text("✕", color = Color.White) }
                }
                AndroidView(
                    factory = { context ->
                        WebView(context).apply {
                            layoutParams = ViewGroup.LayoutParams(-1, -1)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewClient = object : WebViewClient() {
                                // fica dentro do app e não abre links "intent://"
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                                    request.url.scheme != "https"
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onShowCustomView(view: View, callback: CustomViewCallback) { cheia = view; sair = callback }
                                override fun onHideCustomView() { cheia = null }
                            }
                            loadUrl(CANAIS[inicial].second)
                            web = this
                        }
                    },
                    onRelease = { it.destroy() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            cheia?.let { v ->
                AndroidView({ FrameLayout(it).apply { setBackgroundColor(android.graphics.Color.BLACK); addView(v) } },
                    Modifier.fillMaxSize(), onRelease = { it.removeAllViews() })
            }
        }
    }
}

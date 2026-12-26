package com.aurora.music.ui.cloud

import com.aurora.music.ui.ControlesNaTela
import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private const val BASE = "https://poki.com/br"
internal class Quick(val name: String, val slug: String, val face: String, val color: Long)
internal val QUICK = listOf(
    Quick("Subway Surfers", "subway-surfers", "🛹", 0xFF0369A1), Quick("Temple Run 2", "temple-run-2", "🏃", 0xFF166534),
    Quick("Monkey Mart", "monkey-mart", "🐵", 0xFFA16207), Quick("Moto X3M", "moto-x3m", "🏍️", 0xFFB91C1C),
    Quick("Longcat", "longcat", "🐱", 0xFF7E22CE), Quick("Drive Mad", "drive-mad", "🚗", 0xFF0F766E),
)

/** Jogos HTML5 do Poki, no próprio site deles (com os anúncios). No Kids só abre os jogos desta lista. */
@Composable
fun PokiRow(kids: Boolean, query: String = "") {
    var url by remember { mutableStateOf<String?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    Column {
        Text("Jogos rápidos", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 10.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(QUICK.filter { it.name.contains(query, ignoreCase = true) }) { g -> Tile(g.name, g.face, g.color) {
                url = "$BASE/g/${g.slug}"
                com.aurora.music.ui.RecentGames.add(context, com.aurora.music.ui.PlayedGame(g.name, "$BASE/g/${g.slug}", "", true))
            } }
            if (!kids) item { Tile("Todos os jogos", "🎮", 0xFF374151) { url = BASE } }
        }
    }
    url?.let { PokiPlayer(it, kids) { url = null } }
}

@Composable
private fun Tile(name: String, face: String, color: Long, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier.size(136.dp, 136.dp).clip(RoundedCornerShape(20.dp))
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(color), androidx.compose.ui.graphics.lerp(Color(color), Color.Black, .55f))))
            .border(if (focused) 2.dp else 0.dp, if (focused) Color.White else Color.Transparent, RoundedCornerShape(20.dp))
            .onFocusChanged { focused = it.isFocused }.clickable(onClick = onClick).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        com.aurora.music.ui.Selo(if (com.aurora.music.ui.Desejos.tem(name)) com.aurora.music.R.drawable.selo_desejo else com.aurora.music.R.drawable.selo_jogo, "Jogo", Modifier.align(Alignment.End))
        Text(face, fontSize = 40.sp)
        Text(name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun PokiPlayer(start: String, kids: Boolean, onClose: () -> Unit) {
    var web by remember { mutableStateOf<WebView?>(null) }
    var botoes by remember { mutableStateOf(false) }
    var carregado by remember { mutableIntStateOf(0) }
    var falhou by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    fun back() { val w = web; if (!kids && w != null && w.canGoBack()) w.goBack() else onClose() }
    Dialog(::back, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler { back() }
        Column(Modifier.fillMaxSize().background(Color.Black)) {
            com.aurora.music.ui.TelaCheia()
            Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(modifier = Modifier.fillMaxSize(), factory = { c ->
                WebView(c).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.allowFileAccess = false
                    settings.databaseEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    // muitos jogos recusam o WebView: apresenta como Chrome
                    settings.userAgentString = settings.userAgentString.replace("; wv", "").replace("Version/4.0 ", "")
                    android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webChromeClient = object : android.webkit.WebChromeClient() {
                        override fun onProgressChanged(view: WebView, newProgress: Int) { carregado = newProgress }
                    }
                    isFocusableInTouchMode = true
                    requestFocus()
                    webViewClient = object : WebViewClient() {
                        // a página não sai do Poki; no Kids, não sai nem do jogo escolhido
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            if (!request.isForMainFrame) return false
                            val u = request.url
                            val poki = u.scheme == "https" && listOf("poki.com", "poki.com.br").any { u.host == it || u.host?.endsWith(".$it") == true }
                            return !poki || (kids && u.path?.trimEnd('/') != android.net.Uri.parse(start).path)
                        }
                        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
                            if (request.isForMainFrame) falhou = true
                        }
                        // o jogo estourou a memória: fecha o jogo em vez de derrubar o app
                        override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                            android.widget.Toast.makeText(view.context, "O jogo pesou demais para este aparelho.", android.widget.Toast.LENGTH_LONG).show()
                            web = null
                            onClose()
                            return true
                        }
                        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                            // o site troca de página sem recarregar: no Kids, volta ao jogo
                            if (kids && android.net.Uri.parse(url).path?.trimEnd('/') != android.net.Uri.parse(start).path) view.loadUrl(start)
                        }
                    }
                    loadUrl(start)
                    web = this
                }
            }, onRelease = { it.destroy() })
            if (carregado < 100 && !falhou) androidx.compose.material3.LinearProgressIndicator(
                progress = { carregado / 100f }, modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter), color = Color(0xFFE50914),
            )
            if (falhou) Column(Modifier.fillMaxSize().background(Color.Black), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text("O jogo não abriu. Confira a internet.", color = Color.White)
                TextButton(onClick = { falhou = false; web?.reload() }) { Text("Tentar de novo") }
            }
            if (botoes) ControlesNaTela(web)
            com.aurora.music.ui.BotoesSumidos(Modifier.align(Alignment.TopEnd)) {
                TextButton(onClick = { falhou = false; web?.reload() }) { Text("↻", color = Color.White, fontSize = 18.sp) }
                if (!kids) TextButton(onClick = {
                    runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(web?.url ?: start))) }
                }) { Text("Navegador", color = Color.White) }
                TextButton(onClick = { botoes = !botoes }) { Text("🎮", color = Color.White) }
                TextButton(onClick = onClose) { Text("✕", color = Color.White, fontSize = 18.sp) }
            }
            }
        }
    }
}

package com.aurora.music.ui.cloud

import com.aurora.music.ui.tvFocus
import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.graphics.Color as AColor
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.aurora.music.online.VideoHost
import com.aurora.music.ui.online.OChip
import com.aurora.music.ui.theme.Sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val XboxGreen = Color(0xFF107C10)

/** Escolhas da tela "Jogos": qualidade do vídeo e controles na tela (viram preferências do Better xCloud). */
object CloudSettings {
    private var prefs: SharedPreferences? = null
    var resolution by mutableStateOf("1080p")
        private set
    /** default = automático do xCloud | all = sempre | off = desligado */
    var touch by mutableStateOf("all")
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("cloud", Context.MODE_PRIVATE)
        prefs = p
        resolution = p.getString("res", "1080p") ?: "1080p"
        touch = p.getString("touch", "all") ?: "all"
    }

    fun updateResolution(v: String) { resolution = v; prefs?.edit()?.putString("res", v)?.apply() }
    fun updateTouch(v: String) { touch = v; prefs?.edit()?.putString("touch", v)?.apply() }
}

/** O script do Better xCloud (MIT) fica em assets e é lido uma vez só. */
private object CloudScript {
    @Volatile private var text: String? = null
    suspend fun get(ctx: Context): String = text ?: withContext(Dispatchers.IO) {
        ctx.assets.open("better-xcloud.user.js").bufferedReader().use { it.readText() }
    }.also { text = it }
}

private const val UA = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

// ------------------------------------------------------------------ TELA INICIAL DOS JOGOS

@Composable
fun CloudGamesScreen(onPlay: () -> Unit) {
    val context = LocalContext.current
    remember { CloudSettings.init(context) }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(340.dp).background(Brush.verticalGradient(listOf(XboxGreen.copy(alpha = 0.45f), Color.Transparent))))
        Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp)) {
                Text("Jogos", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                Text("Jogos de navegador e Xbox na nuvem", color = Sp.Dim, fontSize = 13.sp)
            }
            com.aurora.music.ui.AreaGamer()
            Spacer(Modifier.height(18.dp))
            Column(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF14A014), Color(0xFF0A3D0A))))
                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(24.dp)).padding(20.dp),
            ) {
                Icon(Icons.Rounded.SportsEsports, null, tint = Color.White, modifier = Modifier.size(40.dp))
                Spacer(Modifier.height(10.dp))
                Text("Jogue seus jogos do Xbox no celular", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(4.dp))
                Text("Entre com a sua conta Microsoft e jogue na nuvem, com controles na tela ou com um controle Bluetooth.", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(Color.White).tvFocus().clickable(onClick = onPlay).padding(horizontal = 28.dp, vertical = 13.dp),
                ) { Text("Jogar agora", color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Black) }
            }

            if (XboxAccount.connected) GamesShelf()

            Title("Qualidade do vídeo")
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("auto" to "Automática", "720p" to "720p", "1080p" to "1080p").forEach { (v, l) ->
                    OChip(l, CloudSettings.resolution == v) { CloudSettings.updateResolution(v) }
                }
            }
            Hint("720p gasta menos internet. 1080p fica mais nítido, mas pede uma boa conexão.")

            Title("Controles na tela")
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all" to "Sempre", "default" to "Automático", "off" to "Desligado").forEach { (v, l) ->
                    OChip(l, CloudSettings.touch == v) { CloudSettings.updateTouch(v) }
                }
            }
            Hint("Com controle Bluetooth conectado, é só jogar: o controle físico funciona direto.")

            Title("Antes de jogar")
            Tip(Icons.Rounded.Star, "Precisa de assinatura", "O Xbox Cloud Gaming exige Game Pass Ultimate (ou o plano com nuvem) na sua conta.")
            Tip(Icons.Rounded.Gamepad, "Controle Bluetooth", "Conecte antes de abrir o jogo para o app reconhecer.")
            Tip(Icons.Rounded.Wifi, "Internet", "Use Wi‑Fi de 5 GHz perto do roteador para menos atraso.")
            Spacer(Modifier.height(16.dp))
            Text("Melhorias da nuvem por Better xCloud (licença MIT).", color = Sp.Dim, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp))
        }
    }
}

@Composable
private fun Title(t: String) {
    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(5.dp).height(22.dp).clip(RoundedCornerShape(50)).background(Brush.verticalGradient(listOf(Sp.Green, Sp.Green.copy(alpha = 0.3f)))))
        Spacer(Modifier.width(10.dp))
        Text(t, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun Hint(t: String) = Text(t, color = Sp.Dim, fontSize = 12.sp, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp))

@Composable
private fun Tip(icon: ImageVector, title: String, body: String) {
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Sp.Card)
            .border(1.dp, Sp.Line, RoundedCornerShape(16.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(XboxGreen.copy(alpha = 0.3f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(body, color = Sp.Dim, fontSize = 12.sp)
        }
    }
}

// ------------------------------------------------------------------ PLAYER (WebView + Better xCloud)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Prefixo executado antes do Better xCloud: só roda em /play e /auth/msa, aplica as escolhas do usuário. */
private fun prefix(res: String, touch: String) = """
if(!/\/(play|auth\/msa)/.test(location.pathname)){throw new Error('bxc-skip');}
window.BX_FLAGS={CheckForUpdate:false,DeviceInfo:{deviceType:'android'}};
try{var __k='BetterXcloud',__s=JSON.parse(localStorage.getItem(__k)||'{}');__s['stream.video.resolution']='$res';__s['touchController.mode']='$touch';localStorage.setItem(__k,JSON.stringify(__s));}catch(e){}
try{var __g='BetterXcloud.Stream',__t=JSON.parse(localStorage.getItem(__g)||'{}');if(!__t['deviceVibration.mode']){__t['deviceVibration.mode']='auto';localStorage.setItem(__g,JSON.stringify(__t));}}catch(e){}
"""

@SuppressLint("SetJavaScriptEnabled")
private fun createWebView(ctx: Context, script: String, onMic: (PermissionRequest) -> Unit, onCrash: () -> Unit): WebView {
    val full = prefix(CloudSettings.resolution, CloudSettings.touch) + script
    // Botão B: o jogo recebe, e o Android não transforma em "Voltar"
    val w = object : WebView(ctx) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            val usado = super.dispatchKeyEvent(event)
            return usado || event.keyCode == KeyEvent.KEYCODE_BUTTON_B
        }
    }
    w.setBackgroundColor(AColor.BLACK)
    w.isFocusable = true
    w.isFocusableInTouchMode = true
    w.setLayerType(View.LAYER_TYPE_HARDWARE, null)
    w.settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        mediaPlaybackRequiresUserGesture = false
        userAgentString = UA
        useWideViewPort = true
        loadWithOverviewMode = true
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        setSupportZoom(false)
        builtInZoomControls = false
        displayZoomControls = false
    }
    CookieManager.getInstance().apply { setAcceptCookie(true); setAcceptThirdPartyCookies(w, true) }
    val docStart = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
    if (docStart) WebViewCompat.addDocumentStartJavaScript(w, full, setOf("https://www.xbox.com"))
    w.webViewClient = object : WebViewClient() {
        override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
            if (!docStart && url?.startsWith("https://www.xbox.com") == true) view.evaluateJavascript(full, null)
        }
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val s = request.url.scheme
            return s != "https" && s != "http"
        }
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            onCrash(); return true
        }
    }
    w.webChromeClient = object : WebChromeClient() {
        override fun onPermissionRequest(request: PermissionRequest) {
            // só o microfone, e só para o xbox.com
            val xbox = request.origin.scheme == "https" && request.origin.host == "www.xbox.com"
            if (xbox && PermissionRequest.RESOURCE_AUDIO_CAPTURE in request.resources) onMic(request) else request.deny()
        }
    }
    w.loadUrl(XboxAccount.launchId ?: "https://www.xbox.com/play")
    w.requestFocus()
    return w
}

/** Tela cheia em paisagem com o Xbox Cloud Gaming. Voltar abre o menu (Continuar / Recarregar / Sair). */
@Composable
fun CloudPlayer(onClose: () -> Unit) {
    val context = LocalContext.current
    var script by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var crashed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { script = CloudScript.get(context) }
    var pedidoMic by remember { mutableStateOf<PermissionRequest?>(null) }
    val pedirMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        pedidoMic?.let { if (ok) it.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) else it.deny() }
        pedidoMic = null
    }
    val web = remember(script) {
        script?.let { s ->
            createWebView(context, s, onMic = { r ->
                if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    r.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE))
                } else {
                    pedidoMic = r
                    pedirMic.launch(Manifest.permission.RECORD_AUDIO)
                }
            }) { crashed = true }
        }
    }

    BackHandler { menu = !menu }

    DisposableEffect(Unit) {
        VideoHost.player?.pause()
        val act = context.findActivity()
        val old = act?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        act?.window?.let { win ->
            WindowCompat.getInsetsController(win, win.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
            win.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            act?.requestedOrientation = old
            act?.window?.let { win ->
                WindowCompat.getInsetsController(win, win.decorView).show(WindowInsetsCompat.Type.systemBars())
                win.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }
    DisposableEffect(web) {
        web?.onResume()
        onDispose {
            web?.let {
                (it.parent as? ViewGroup)?.removeView(it)
                it.stopLoading(); it.loadUrl("about:blank"); it.destroy()
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black).clickable(enabled = false) {}) {
        web?.let { wv -> AndroidView(factory = { wv }, modifier = Modifier.fillMaxSize()) }
        if (web == null) Text("Abrindo o Xbox Cloud Gaming…", color = Sp.Dim, fontSize = 14.sp, modifier = Modifier.align(Alignment.Center))

        Box(
            Modifier.align(Alignment.TopStart).padding(10.dp).size(34.dp).clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.35f)).clickable { menu = true },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.MoreHoriz, "Menu", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(20.dp)) }

        if (menu || crashed) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable { if (!crashed) menu = false }, contentAlignment = Alignment.Center) {
                Column(
                    Modifier.width(300.dp).clip(RoundedCornerShape(24.dp)).background(Sp.Card).border(1.dp, Sp.Line, RoundedCornerShape(24.dp)).padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(if (crashed) "O jogo travou" else "Menu", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(14.dp))
                    if (!crashed) MenuButton("Continuar", true) { menu = false }
                    MenuButton("Recarregar", false) { crashed = false; menu = false; web?.loadUrl(XboxAccount.launchId ?: "https://www.xbox.com/play") }
                    MenuButton("Sair dos jogos", false, onClose)
                }
            }
        }
    }
}

@Composable
private fun MenuButton(label: String, primary: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(vertical = 4.dp).fillMaxWidth().height(46.dp).clip(RoundedCornerShape(50))
            .background(if (primary) Sp.Green else Sp.Chip).tvFocus(24).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (primary) Color.Black else Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
}

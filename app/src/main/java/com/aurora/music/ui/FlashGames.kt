package com.aurora.music.ui

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.*
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object FlashGames { var open by mutableStateOf(false) }

private data class Swf(val name: String, val uri: Uri, val cover: Uri?)

/** Lista os .swf da pasta (e subpastas). Uma imagem com o mesmo nome vira a capa. */
private fun listar(context: Context, tree: Uri): List<Swf> {
    val out = mutableListOf<Swf>()
    fun pasta(id: String, nivel: Int) {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id)
        val files = HashMap<String, Uri>()
        context.contentResolver.query(children, arrayOf("document_id", "_display_name", "mime_type"), null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val doc = c.getString(0)
                val name = c.getString(1) ?: continue
                if (c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) { if (nivel < 3) pasta(doc, nivel + 1) }
                else files[name.lowercase()] = DocumentsContract.buildDocumentUriUsingTree(tree, doc)
            }
        }
        files.filterKeys { it.endsWith(".swf") }.forEach { (n, uri) ->
            val base = n.removeSuffix(".swf")
            val title = base.replace('_', ' ').replace('-', ' ').replaceFirstChar { it.uppercase() }
            out.add(Swf(title, uri, files["$base.png"] ?: files["$base.jpg"]))
        }
    }
    pasta(DocumentsContract.getTreeDocumentId(tree), 0)
    return out.sortedBy { it.name }
}

@Composable
fun FlashScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("flash", Context.MODE_PRIVATE) }
    var folder by remember { mutableStateOf(prefs.getString("folder", null)) }
    var games by remember { mutableStateOf<List<Swf>?>(null) }
    var playing by remember { mutableStateOf<Swf?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            prefs.edit().putString("folder", uri.toString()).apply()
            folder = uri.toString()
        }
    }
    fun escolher() {
        runCatching { picker.launch(null) }.onFailure { Toast.makeText(context, "Este aparelho não tem seletor de pastas", Toast.LENGTH_LONG).show() }
    }
    LaunchedEffect(folder) {
        games = null
        games = withContext(Dispatchers.IO) { runCatching { folder?.let { listar(context, Uri.parse(it)) } }.getOrNull().orEmpty() }
    }
    BackHandler { if (playing != null) playing = null else onClose() }
    val current = playing
    if (current != null) {
        FlashPlayer(current) { playing = null }
        return
    }

    Column(Modifier.fillMaxSize().background(Color.Black).clickable(enabled = false) {}.statusBarsPadding()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(modifier = Modifier.tvFocus(), onClick = onClose) { Text("← Voltar", color = Color.White) }
            Text("Jogos Flash", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            Button(modifier = Modifier.tvFocus(), onClick = ::escolher) { Text("Pasta") }
        }
        val list = games
        if (list.isNullOrEmpty()) MascoteAviso(
            if (list == null) Humor.CARREGANDO else Humor.ASSUSTADO,
            if (list == null) "Procurando jogos…" else "Toque em Pasta e escolha onde estão os arquivos .swf.",
        ) else LazyVerticalGrid(
            GridCells.Adaptive(150.dp), contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(list) { game -> Capa(game) { playing = game } }
        }
    }
}

@Composable
private fun Capa(game: Swf, onClick: () -> Unit) {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, game.cover) {
        value = game.cover?.let { uri ->
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }
    val hue = ((game.name.hashCode() % 360 + 360) % 360).toFloat()
    Box(
        Modifier.height(200.dp).tvFocus(10).clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(Color.hsv(hue, .7f, .6f), Color.hsv(hue, .8f, .2f))))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        image?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        Text(
            game.name, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 3,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = .6f)).padding(8.dp),
        )
    }
}

/** Roda o jogo no Ruffle, todo dentro do aparelho: o endereço "panda.local" nunca vai para a internet. */
@Composable
private fun FlashPlayer(game: Swf, onClose: () -> Unit) {
    com.aurora.music.ui.TelaCheia()
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    keepScreenOn = true
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true // jogos salvos
                    settings.mediaPlaybackRequiresUserGesture = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                            if (request.url.host != "panda.local") return null
                            val path = request.url.path.orEmpty().removePrefix("/")
                            return runCatching {
                                if (path == "game.swf") WebResourceResponse("application/x-shockwave-flash", null, context.contentResolver.openInputStream(game.uri))
                                else {
                                    val type = when (path.substringAfterLast('.')) {
                                        "js" -> "text/javascript"; "wasm" -> "application/wasm"; else -> "text/html"
                                    }
                                    WebResourceResponse(type, null, context.assets.open(path))
                                }
                            }.getOrNull()
                        }
                    }
                    loadUrl("https://panda.local/flash.html")
                    requestFocus()
                }
            },
            onRelease = { it.destroy() },
        )
        com.aurora.music.ui.BotoesSumidos(Modifier.align(Alignment.TopEnd)) { TextButton(onClick = onClose) { Text("✕", color = Color.White, fontSize = 22.sp) } }
    }
}

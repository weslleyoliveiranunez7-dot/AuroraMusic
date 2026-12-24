package com.aurora.music.ui.cloud

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL

object XboxAccount {
    var connected by mutableStateOf(false)
        private set
    /** Jogo escolhido num pôster; enquanto não for nulo o player fica aberto. */
    var launchId by mutableStateOf<String?>(null)

    fun init(c: Context) { connected = c.getSharedPreferences("cloud", 0).getBoolean("connected", false) }
    fun set(c: Context, v: Boolean) {
        connected = v
        c.getSharedPreferences("cloud", 0).edit().putBoolean("connected", v).apply()
        if (!v) CookieManager.getInstance().removeAllCookies(null)
    }
}

/** Login na página oficial da Microsoft, dentro de um painel do app. A senha nunca passa pelo app. */
@Composable
fun XboxLoginDialog(onClose: () -> Unit) {
    var host by remember { mutableStateOf("login.live.com") }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Conectar conta Microsoft", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Página oficial: $host", color = Color.Gray, fontSize = 12.sp)
                }
                TextButton(onClick = onClose) { Text("Fechar") }
            }
            AndroidView(modifier = Modifier.weight(1f).fillMaxWidth(), factory = { c ->
                WebView(c).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    var sawLogin = false
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            val u = android.net.Uri.parse(url)
                            host = u.host.orEmpty()
                            if (host == "login.live.com" || host == "login.microsoftonline.com") sawLogin = true
                            if (sawLogin && host == "www.xbox.com" && u.path.orEmpty().trimEnd('/').endsWith("/play")) {
                                XboxAccount.set(c, true)
                                CookieManager.getInstance().flush()
                                onClose()
                            }
                        }
                    }
                    loadUrl("https://www.xbox.com/pt-BR/auth/msa?action=logIn&returnUrl=https%3A%2F%2Fwww.xbox.com%2Fpt-BR%2Fplay")
                }
            }, onRelease = { it.destroy() })
        }
    }
}

private data class Game(val id: String, val title: String, val image: String)

private const val GALLERY = "https://play.xbox.com/gallery/games"
/** Galeria "grátis com anúncios" (dez/2026); o que a página listar de novo é somado. */
private val FREE_IDS = "BT5P2X999VH2 9NNFG8BQRCXL 9ND8N4RW5GHX 9P4837D6TSFD 9P6LNN3KZ75R 9N8PMW7QMD3D 9PMFDKG5F9R7 9N872NBW5XG5 9N0QWXC09MPT 9N76QGDS5GJR 9PL3KW681MSD BX1DTCBD1HXJ 9PK8PHLCQDF6 9NZQPT0MWTD0 9NRMZXGKP4NM BPS3XF74B9V1 9NVJWR50KRXX BVM002M8HH0S 9PP5G1F0C2B6 BQF41W70ZLSV 9N4X0WFZ2STM C3B1V55CDL0C 9N7TFFRRZCC9 BR1ZD21DCXJR 9P41GS5W1C6L 9PGD71CMDS0Z 9N9L211HC9LQ 9N5NG663BKSF C2BD1F6CB3L5 9NSSDJRBX2HD 9PMR3T9NSF8W BQL8L17RV09Z BWC95BZPFBS7 9NLX1C7RRBRP 9NGN7D8GJN02 9P4909RMFJRC 9NBBQK8PR7D6 9N9XNDQB8CL1 9NNRNX65NKNB 9NHKG3JGD9Z3 9P96KKM6TFBN C1ZT6N30L1WH BP5HKF86C1NJ 9MTLHG50W87K 9MZL842T57QN 9NKVBTRRWH6V 9NHKL695M9F2".split(" ")
private val cache = java.util.concurrent.ConcurrentHashMap<Boolean, List<Game>>()

private val images = LruCache<String, Bitmap>(com.aurora.music.Leve.cache(60))

private fun freeIds(): List<String> = (FREE_IDS + runCatching {
    Regex("/products/([A-Z0-9]{12})/").findAll(URL(GALLERY).readText()).map { it.groupValues[1] }.toList()
}.getOrDefault(emptyList())).distinct()

private fun passIds(): List<String> {
    val list = org.json.JSONArray(URL("https://catalog.gamepass.com/sigls/v2?id=29a81209-df6f-41fd-a528-2ae6b91f719c&language=pt-br&market=BR").readText())
    return (0 until list.length()).mapNotNull { list.getJSONObject(it).optString("id").ifEmpty { null } }.take(40)
}

private fun details(ids: List<String>): List<Game> = ids.chunked(20).flatMap { part ->
    val products = JSONObject(URL("https://displaycatalog.mp.microsoft.com/v7.0/products?bigIds=${part.joinToString(",")}&market=BR&languages=pt-br&MS-CV=DGU1mcuYo0WMMp.1").readText()).getJSONArray("Products")
    (0 until products.length()).mapNotNull { i ->
        val p = products.getJSONObject(i)
        val info = p.getJSONArray("LocalizedProperties").getJSONObject(0)
        val imgs = info.getJSONArray("Images")
        val all = (0 until imgs.length()).map { imgs.getJSONObject(it) }
        val img = all.firstOrNull { it.optString("ImagePurpose") == "Poster" }
            ?: all.firstOrNull { it.optString("ImagePurpose") == "BoxArt" } ?: return@mapNotNull null
        Game(p.getString("ProductId"), info.getString("ProductTitle"), "https:" + img.getString("Uri").removePrefix("https:") + "?w=300")
    }
}

private suspend fun loadCatalog(free: Boolean): List<Game> = withContext(Dispatchers.IO) {
    cache[free] ?: runCatching {
        val ids = if (free) freeIds() else passIds()
        details(ids).sortedBy { ids.indexOf(it.id) }.also { cache[free] = it }
    }.getOrDefault(emptyList())
}

/** Fileira de pôsteres dos jogos da nuvem, no mesmo formato dos filmes. */
@Composable
fun GamesShelf() {
    Column {
        Shelf("Grátis com anúncios", true)
        TextButton(onClick = { XboxAccount.launchId = GALLERY }) { Text("Ver todos os jogos grátis") }
        Shelf("Game Pass (assinatura)", false)
    }
}

@Composable
internal fun Shelf(label: String, free: Boolean, query: String = "") {
    val context = androidx.compose.ui.platform.LocalContext.current
    var tries by remember { mutableIntStateOf(0) }
    val games by produceState<List<Game>?>(null, tries) { value = loadCatalog(free) }
    Column {
        Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 10.dp))
        val list = games?.filter { it.title.contains(query, ignoreCase = true) }
        if (list == null) Text("Carregando jogos…", color = Color.Gray, modifier = Modifier.padding(horizontal = 16.dp))
        else if (list.isEmpty() && query.isNotEmpty()) Text("Nada nesta lista.", color = Color.Gray, modifier = Modifier.padding(horizontal = 16.dp))
        else if (list.isEmpty()) TextButton(onClick = { tries++ }) { Text("Não carregou. Tentar de novo") }
        else LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(list, key = { it.id }) { g ->
                var focused by remember { mutableStateOf(false) }
                val bmp by produceState<Bitmap?>(images.get(g.image), g.image) {
                    if (value == null) value = withContext(Dispatchers.IO) {
                        com.aurora.music.ui.ImageCache.load(g.image, 336)
                    }?.also { images.put(g.image, it) }
                }
                Box(
                    Modifier.size(112.dp, 168.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF181818))
                        .border(if (focused) 2.dp else 0.dp, if (focused) Color.White else Color.Transparent, RoundedCornerShape(8.dp))
                        .onFocusChanged { focused = it.isFocused }.clickable {
                            val link = if (free) "https://play.xbox.com/products/${g.id}/jogo" else "https://www.xbox.com/pt-BR/play/launch/game/${g.id}"
                            com.aurora.music.ui.RecentGames.add(context, com.aurora.music.ui.PlayedGame(g.title, link, g.image, false))
                            XboxAccount.launchId = link
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    bmp?.let { Image(it.asImageBitmap(), g.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        ?: Text(g.title, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
                    com.aurora.music.ui.Selo(if (com.aurora.music.ui.Desejos.tem(g.title)) com.aurora.music.R.drawable.selo_desejo else com.aurora.music.R.drawable.selo_jogo, "Jogo", Modifier.align(Alignment.TopEnd).padding(end = 6.dp))
                    if (free) Text("Grátis", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp).background(Color.White, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
        }
    }
}

@Composable
fun GameResults(query: String) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        PokiRow(false, query)
        if (XboxAccount.connected) {
            Shelf("Grátis com anúncios", true, query)
            Shelf("Game Pass (assinatura)", false, query)
        }
    }
}

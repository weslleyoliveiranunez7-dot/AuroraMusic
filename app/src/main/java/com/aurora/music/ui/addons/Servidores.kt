package com.aurora.music.ui.addons

import com.aurora.music.ui.MascoteAviso
import com.aurora.music.ui.Mascote
import com.aurora.music.ui.Humor
import android.content.Context
import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.ui.theme.Sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

// Nuvio etapa 8: servidores próprios (Jellyfin, Plex) e Real-Debrid para links diretos. Tudo neste arquivo.
// Só entra o que o usuário tem conta ou servidor. Torrent/magnet/P2P continua fora.

/** Um item de servidor: pasta (open) ou vídeo (play). */
data class SItem(val title: String, val sub: String, val open: String?, val play: String?)

object Servers {
    const val JELLYFIN = "jf"
    const val PLEX = "plex"

    private var prefs: SharedPreferences? = null
    private var deviceId = ""

    var jfUrl by mutableStateOf(""); private set
    var jfToken by mutableStateOf(""); private set
    var jfUserId by mutableStateOf(""); private set
    var jfUserName by mutableStateOf(""); private set
    var plexUrl by mutableStateOf(""); private set
    var plexToken by mutableStateOf(""); private set
    var rdToken by mutableStateOf(""); private set

    fun reload(context: Context) { prefs = null; init(context) }

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(Profiles.name("servers"), Context.MODE_PRIVATE)
        prefs = p
        deviceId = p.getString("device", null) ?: UUID.randomUUID().toString().also { p.edit().putString("device", it).apply() }
        jfUrl = p.getString("jf_url", "").orEmpty()
        jfToken = p.getString("jf_token", "").orEmpty()
        jfUserId = p.getString("jf_uid", "").orEmpty()
        jfUserName = p.getString("jf_name", "").orEmpty()
        plexUrl = p.getString("plex_url", "").orEmpty()
        plexToken = p.getString("plex_token", "").orEmpty()
        rdToken = p.getString("rd", "").orEmpty()
    }

    fun connected(kind: String) = if (kind == JELLYFIN) jfToken.isNotEmpty() else plexToken.isNotEmpty() && plexUrl.isNotEmpty()

    private fun norm(url: String): String {
        val u = url.trim().trimEnd('/')
        return if (u.startsWith("http://") || u.startsWith("https://")) u else "http://$u"
    }

    private fun http(method: String, url: String, headers: Map<String, String> = emptyMap(), body: String? = null, type: String = "application/json"): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 8_000
        c.readTimeout = 15_000
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        try {
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", type)
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = c.responseCode
            val text = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            return code to text
        } finally {
            c.disconnect()
        }
    }

    private fun arr(j: JSONObject?, key: String): List<JSONObject> {
        val a = j?.optJSONArray(key) ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    }

    // ---------- Jellyfin ----------

    suspend fun jfLogin(url: String, user: String, pass: String) = withContext(Dispatchers.IO) {
        val base = norm(url)
        val auth = "MediaBrowser Client=\"Panda\", Device=\"Android\", DeviceId=\"$deviceId\", Version=\"0.15.0\""
        val body = JSONObject().put("Username", user.trim()).put("Pw", pass).toString()
        val (code, text) = http("POST", "$base/Users/AuthenticateByName", mapOf("X-Emby-Authorization" to auth), body)
        check(code == 200)
        val j = JSONObject(text)
        jfUrl = base
        jfToken = j.getString("AccessToken")
        jfUserId = j.getJSONObject("User").getString("Id")
        jfUserName = user.trim()
        prefs?.edit()?.putString("jf_url", jfUrl)?.putString("jf_token", jfToken)?.putString("jf_uid", jfUserId)?.putString("jf_name", jfUserName)?.apply()
    }

    fun jfLogout() {
        jfToken = ""; jfUserId = ""
        prefs?.edit()?.remove("jf_token")?.remove("jf_uid")?.apply()
    }

    private fun jfGet(path: String): JSONObject {
        val (code, text) = http("GET", "$jfUrl$path", mapOf("X-Emby-Token" to jfToken))
        check(code == 200)
        return JSONObject(text)
    }

    private fun jfRoots() = arr(jfGet("/Users/$jfUserId/Views"), "Items").map {
        SItem(it.optString("Name"), it.optString("CollectionType"), it.optString("Id"), null)
    }

    private fun jfChildren(id: String): List<SItem> {
        val q = "/Users/$jfUserId/Items?ParentId=${URLEncoder.encode(id, "UTF-8")}&SortBy=ParentIndexNumber,IndexNumber,SortName&Limit=500&Fields=ProductionYear"
        return arr(jfGet(q), "Items").map {
            val type = it.optString("Type")
            val itemId = it.optString("Id")
            val playable = type in setOf("Movie", "Episode", "Video", "MusicVideo", "Audio")
            val title = if (type == "Episode" && it.has("IndexNumber")) "${it.optInt("IndexNumber")}. ${it.optString("Name")}" else it.optString("Name")
            val sub = it.optString("SeriesName").ifEmpty { if (it.has("ProductionYear")) it.optInt("ProductionYear").toString() else "" }
            SItem(title, sub, if (playable) null else itemId, if (playable) "$jfUrl/Videos/$itemId/stream?static=true&api_key=$jfToken" else null)
        }
    }

    // ---------- Plex ----------

    private fun plexHeaders() = mapOf(
        "X-Plex-Client-Identifier" to deviceId, "X-Plex-Product" to "Panda", "Accept" to "application/json",
    )

    /** Pede o código para digitar em plex.tv/link. Devolve (id do pedido, código). */
    suspend fun plexStart(): Pair<Long, String> = withContext(Dispatchers.IO) {
        val (code, text) = http("POST", "https://plex.tv/api/v2/pins?strong=false", plexHeaders(), "")
        check(code in 200..201)
        val j = JSONObject(text)
        j.getLong("id") to j.getString("code")
    }

    suspend fun plexWait(id: Long, serverUrl: String): Boolean {
        repeat(100) { // até uns 5 minutos
            delay(3_000)
            val token = withContext(Dispatchers.IO) {
                runCatching {
                    val (code, text) = http("GET", "https://plex.tv/api/v2/pins/$id", plexHeaders())
                    val j = JSONObject(text)
                    if (code == 200 && !j.isNull("authToken")) j.getString("authToken") else ""
                }.getOrDefault("")
            }
            if (token.isNotEmpty()) {
                plexToken = token
                plexUrl = norm(serverUrl)
                prefs?.edit()?.putString("plex_token", plexToken)?.putString("plex_url", plexUrl)?.apply()
                return true
            }
        }
        return false
    }

    fun plexLogout() {
        plexToken = ""
        prefs?.edit()?.remove("plex_token")?.apply()
    }

    private fun plexGet(path: String): JSONObject {
        val sep = if ('?' in path) "&" else "?"
        val (code, text) = http("GET", "$plexUrl$path${sep}X-Plex-Token=$plexToken", mapOf("Accept" to "application/json"))
        check(code == 200)
        return JSONObject(text).getJSONObject("MediaContainer")
    }

    private fun plexRoots() = arr(plexGet("/library/sections"), "Directory").map {
        SItem(it.optString("title"), it.optString("type"), "/library/sections/${it.optString("key")}/all", null)
    }

    private fun plexChildren(path: String) = arr(plexGet(path), "Metadata").map {
        val part = arr(arr(it, "Media").firstOrNull(), "Part").firstOrNull()?.optString("key").orEmpty()
        val type = it.optString("type")
        val title = if (type == "episode" && it.has("index")) "${it.optInt("index")}. ${it.optString("title")}" else it.optString("title")
        val sub = it.optString("grandparentTitle").ifEmpty { if (it.has("year")) it.optInt("year").toString() else "" }
        if (part.isNotEmpty()) SItem(title, sub, null, "$plexUrl$part?X-Plex-Token=$plexToken")
        else SItem(title, sub, it.optString("key").ifEmpty { null }, null)
    }

    // ---------- navegar ----------

    suspend fun roots(kind: String): List<SItem> = withContext(Dispatchers.IO) { if (kind == JELLYFIN) jfRoots() else plexRoots() }

    suspend fun children(kind: String, open: String): List<SItem> =
        withContext(Dispatchers.IO) { if (kind == JELLYFIN) jfChildren(open) else plexChildren(open) }

    // ---------- Real-Debrid (link direto de hospedagem; o usuário usa a própria conta) ----------

    fun saveRd(token: String) {
        rdToken = token.trim()
        prefs?.edit()?.putString("rd", rdToken)?.apply()
    }

    suspend fun unrestrict(link: String): String = withContext(Dispatchers.IO) {
        val (code, text) = http(
            "POST", "https://api.real-debrid.com/rest/1.0/unrestrict/link",
            mapOf("Authorization" to "Bearer $rdToken"), "link=${URLEncoder.encode(link.trim(), "UTF-8")}", "application/x-www-form-urlencoded",
        )
        check(code == 200)
        JSONObject(text).getString("download")
    }
}

// ---------------------------------------------------------------- tela

private class Crumb(val kind: String, val open: String?, val title: String)

@Composable
private fun Head(t: String) =
    Text(t, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(vertical = 10.dp))

private fun playServer(title: String, url: String) {
    // não entra em "continuar assistindo" nem no Trakt: não é do catálogo dos addons
    val id = "srv:${url.hashCode()}"
    Playing.request = PlayRequest(Meta(id, "movie", title, ""), id, title, Stream("Servidor", url), emptyList(), track = false)
}

@Composable
fun ServersScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    remember { Servers.init(context) }
    val scope = rememberCoroutineScope()
    var stack by remember { mutableStateOf<List<Crumb>>(emptyList()) }
    var shown by remember { mutableStateOf<List<SItem>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    var jfUrl by remember { mutableStateOf(Servers.jfUrl) }
    var jfUser by remember { mutableStateOf(Servers.jfUserName) }
    var jfPass by remember { mutableStateOf("") }
    var plexUrl by remember { mutableStateOf(Servers.plexUrl) }
    var plexCode by remember { mutableStateOf("") }
    var rd by remember { mutableStateOf(Servers.rdToken) }
    var link by remember { mutableStateOf("") }

    BackHandler { if (stack.isNotEmpty()) stack = stack.dropLast(1) else onBack() }

    LaunchedEffect(stack) {
        val c = stack.lastOrNull() ?: return@LaunchedEffect
        shown = null
        failed = false
        val r = runCatching { if (c.open == null) Servers.roots(c.kind) else Servers.children(c.kind, c.open) }.getOrNull()
        if (r == null) failed = true
        shown = r ?: emptyList()
    }

    val top = stack.lastOrNull()
    if (top != null) {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            item {
                TextButton(onClick = { stack = stack.dropLast(1) }) { Text("‹ Voltar") }
                Head(top.title)
                if (shown == null) MascoteAviso(Humor.CARREGANDO, "Carregando…")
                if (failed) Text("Não consegui abrir. Confira o servidor e a internet.", color = Sp.Dim)
                else if (shown?.isEmpty() == true) Text("Vazio.", color = Sp.Dim)
            }
            items(shown.orEmpty()) { it ->
                Column(Modifier.fillMaxWidth().clickable {
                    val play = it.play
                    val open = it.open
                    if (play != null) playServer(it.title, play)
                    else if (open != null) stack = stack + Crumb(top.kind, open, it.title)
                }.padding(vertical = 10.dp)) {
                    Text(it.title, color = Color.White)
                    if (it.sub.isNotBlank()) Text(it.sub, color = Sp.Dim, fontSize = 12.sp)
                }
            }
        }
        return
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            TextButton(onClick = onBack) { Text("‹ Voltar") }
            Text("Seus servidores e sua conta. O app só toca o que você tem direito de ver.", color = Sp.Dim, fontSize = 12.sp)

            Head("Jellyfin")
            if (Servers.connected(Servers.JELLYFIN)) {
                Text("${Servers.jfUserName} em ${Servers.jfUrl}", color = Sp.Dim, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { stack = listOf(Crumb(Servers.JELLYFIN, null, "Jellyfin")) }) { Text("Abrir biblioteca") }
                    Button(onClick = { Servers.jfLogout(); status = "Jellyfin desconectado" }) { Text("Sair") }
                }
            } else {
                OutlinedTextField(jfUrl, { jfUrl = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Endereço (http://192.168.0.10:8096)") })
                OutlinedTextField(jfUser, { jfUser = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Usuário") })
                OutlinedTextField(jfPass, { jfPass = it }, Modifier.fillMaxWidth(), singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), label = { Text("Senha") })
                Button(onClick = {
                    status = "Entrando…"
                    scope.launch {
                        status = runCatching { Servers.jfLogin(jfUrl, jfUser, jfPass) }.fold({ jfPass = ""; "Jellyfin conectado" }, { "Não consegui entrar. Confira endereço, usuário e senha." })
                    }
                }, enabled = jfUrl.isNotBlank() && jfUser.isNotBlank()) { Text("Entrar") }
            }

            Head("Plex")
            if (Servers.connected(Servers.PLEX)) {
                Text(Servers.plexUrl, color = Sp.Dim, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { stack = listOf(Crumb(Servers.PLEX, null, "Plex")) }) { Text("Abrir biblioteca") }
                    Button(onClick = { Servers.plexLogout(); status = "Plex desconectado" }) { Text("Sair") }
                }
            } else {
                OutlinedTextField(plexUrl, { plexUrl = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Endereço (http://192.168.0.10:32400)") })
                Button(onClick = {
                    status = "Pedindo o código…"
                    scope.launch {
                        val p = runCatching { Servers.plexStart() }.getOrNull()
                        if (p == null) { status = "Não consegui falar com o plex.tv."; return@launch }
                        plexCode = p.second
                        status = "Digite o código em plex.tv/link e volte aqui."
                        val ok = Servers.plexWait(p.first, plexUrl)
                        plexCode = ""
                        status = if (ok) "Plex conectado" else "O código expirou. Tente de novo."
                    }
                }, enabled = plexUrl.isNotBlank()) { Text("Conectar com código") }
                if (plexCode.isNotEmpty()) Text(plexCode, color = Sp.Green, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            }

            Head("Real-Debrid")
            Text("Para links diretos de hospedagem, com a sua conta. Token em real-debrid.com/apitoken.", color = Sp.Dim, fontSize = 12.sp)
            OutlinedTextField(rd, { rd = it }, Modifier.fillMaxWidth(), singleLine = true,
                visualTransformation = PasswordVisualTransformation(), label = { Text("Token do Real-Debrid") })
            Button(onClick = { Servers.saveRd(rd); status = "Token salvo" }) { Text("Salvar token") }
            OutlinedTextField(link, { link = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Colar link") })
            Button(onClick = {
                status = "Desbloqueando…"
                scope.launch {
                    val url = runCatching { Servers.unrestrict(link) }.getOrNull()
                    if (url == null) status = "Não consegui. Confira o token e o link."
                    else { status = ""; playServer("Link", url) }
                }
            }, enabled = link.isNotBlank() && Servers.rdToken.isNotEmpty()) { Text("Tocar") }
            Text(status, color = Sp.Dim)
        }
    }
}

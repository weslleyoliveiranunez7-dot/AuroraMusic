package com.aurora.music.ui.addons

import androidx.compose.ui.graphics.graphicsLayer
import android.app.DownloadManager
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.ui.online.OChip
import com.aurora.music.ui.theme.Sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// Nuvio etapa 7: perfis, downloads e backup. Tudo neste arquivo.

// ---------------------------------------------------------------- perfis

data class Profile(val id: String, val name: String)

/**
 * Cada perfil tem seus próprios addons, biblioteca, contas Trakt/Simkl, chaves e downloads.
 * O perfil "main" usa os arquivos de antes, então nada do que já existe se perde.
 */
object Profiles {
    private var prefs: SharedPreferences? = null
    var list by mutableStateOf(listOf(Profile("main", "Principal")))
        private set
    var current by mutableStateOf("main")
        private set

    private val bases = listOf("addons", "library", "extras_keys", "sync_accounts", "servers", "downloads")
    val backupBases = listOf("addons", "library", "extras_keys", "sync_accounts", "servers", "desejos") // downloads são do aparelho

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("profiles", Context.MODE_PRIVATE)
        prefs = p
        val saved = runCatching {
            val a = JSONArray(p.getString("list", "[]"))
            (0 until a.length()).map { a.getJSONObject(it) }.map { Profile(it.getString("id"), it.getString("name")) }
        }.getOrDefault(emptyList())
        list = if (saved.any { it.id == "main" }) saved else listOf(Profile("main", "Principal")) + saved
        current = p.getString("current", "main").orEmpty().let { c -> if (list.any { it.id == c }) c else "main" }
    }

    private fun save() {
        val a = JSONArray(list.map { JSONObject().put("id", it.id).put("name", it.name) })
        prefs?.edit()?.putString("list", a.toString())?.putString("current", current)?.apply()
    }

    fun name(base: String, id: String = current) = if (id == "main") base else "${base}_$id"

    /** Todos os arquivos de configuração que entram no backup. */
    fun backupNames() = listOf("profiles") + list.flatMap { p -> backupBases.map { name(it, p.id) } }

    private fun reloadAll(context: Context) {
        AddonStore.reload(context)
        LibraryStore.reload(context)
        Extras.reload(context)
        Sync.reload(context)
        Servers.reload(context)
        Downloads.reload(context)
    }

    fun switchTo(context: Context, id: String) {
        if (list.none { it.id == id }) return
        current = id
        save()
        reloadAll(context)
    }

    fun create(context: Context, label: String) {
        val id = "p${System.currentTimeMillis()}"
        list = list + Profile(id, label.trim().ifEmpty { "Perfil" })
        switchTo(context, id)
    }

    fun rename(id: String, label: String) {
        list = list.map { if (it.id == id) it.copy(name = label.trim().ifEmpty { it.name }) else it }
        save()
    }

    fun delete(context: Context, id: String) {
        if (id == "main") return
        if (current == id) switchTo(context, "main")
        Downloads.purge(context, id)
        context.applicationContext.deleteDatabase(com.aurora.music.data.AppDatabase.fileName(id))
        list = list.filter { it.id != id }
        save()
        bases.forEach { context.applicationContext.deleteSharedPreferences(name(it, id)) }
    }
}

// ---------------------------------------------------------------- downloads

data class DownloadItem(val dmId: Long, val meta: Meta, val videoId: String, val title: String)
data class DownloadState(val status: Int, val done: Long, val total: Long, val uri: String)

/**
 * Baixa links diretos (mp4, mkv…) com o gerenciador de downloads do Android.
 * Transmissão HLS (.m3u8) não dá para baixar. Legendas não são baixadas.
 */
object Downloads {
    private var prefs: SharedPreferences? = null
    var items by mutableStateOf<List<DownloadItem>>(emptyList())
        private set

    fun reload(context: Context) { prefs = null; init(context) }

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(Profiles.name("downloads"), Context.MODE_PRIVATE)
        prefs = p
        items = parse(p)
    }

    private fun parse(p: SharedPreferences): List<DownloadItem> = runCatching {
        val a = JSONArray(p.getString("items", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map {
            DownloadItem(
                it.getLong("dm"), Meta(it.getString("id"), it.getString("type"), it.getString("name"), it.optString("poster")),
                it.getString("video"), it.getString("title"),
            )
        }
    }.getOrDefault(emptyList())

    private fun persist() {
        val a = JSONArray(items.map {
            JSONObject().put("dm", it.dmId).put("id", it.meta.id).put("type", it.meta.type).put("name", it.meta.name)
                .put("poster", it.meta.poster).put("video", it.videoId).put("title", it.title)
        })
        prefs?.edit()?.putString("items", a.toString())?.apply()
    }

    private fun manager(context: Context) = context.applicationContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    /** Devolve a mensagem para mostrar ao usuário. */
    fun start(context: Context, m: Meta, videoId: String, title: String, s: Stream): String {
        init(context)
        val path = s.url.substringBefore('?').lowercase()
        if (path.endsWith(".m3u8") || path.endsWith(".mpd")) return "Essa fonte é uma transmissão e não dá para baixar. Escolha outra."
        if (items.any { it.videoId == videoId }) return "Já está em Baixados."
        return runCatching {
            val ext = path.substringAfterLast('.', "").takeIf { it in listOf("mp4", "mkv", "webm", "avi", "mov") } ?: "mp4"
            val safe = videoId.replace(Regex("[^A-Za-z0-9]"), "_")
            val req = DownloadManager.Request(Uri.parse(s.url))
                .setTitle(title)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_MOVIES, "panda/$safe.$ext")
            s.headers.forEach { (k, v) -> req.addRequestHeader(k, v) }
            val id = manager(context).enqueue(req)
            items = listOf(DownloadItem(id, m, videoId, title)) + items
            persist()
            "Baixando. Acompanhe em Baixados."
        }.getOrDefault("Não consegui iniciar o download.")
    }

    fun state(context: Context, id: Long): DownloadState? {
        val c = manager(context).query(DownloadManager.Query().setFilterById(id)) ?: return null
        c.use {
            if (!it.moveToFirst()) return null
            return DownloadState(
                it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
                it.getString(it.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)).orEmpty(),
            )
        }
    }

    fun remove(context: Context, item: DownloadItem) {
        runCatching { manager(context).remove(item.dmId) } // apaga o arquivo também
        items = items.filter { it.dmId != item.dmId }
        persist()
    }

    /** Apaga os downloads de um perfil que está sendo removido (não é o perfil atual). */
    fun purge(context: Context, profileId: String) {
        val p = context.applicationContext.getSharedPreferences(Profiles.name("downloads", profileId), Context.MODE_PRIVATE)
        parse(p).forEach { runCatching { manager(context).remove(it.dmId) } }
    }
}

@Composable
private fun Title(t: String) =
    Text(t, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(vertical = 10.dp))

@Composable
private fun DownloadRow(item: DownloadItem) {
    val context = LocalContext.current
    val state by produceState<DownloadState?>(null, item.dmId) {
        while (true) {
            value = withContext(Dispatchers.IO) { runCatching { Downloads.state(context, item.dmId) }.getOrNull() }
            delay(1_000)
        }
    }
    val st = state
    val text = when {
        st == null -> "Removido"
        st.status == DownloadManager.STATUS_SUCCESSFUL -> "Pronto"
        st.status == DownloadManager.STATUS_FAILED -> "Falhou"
        st.status == DownloadManager.STATUS_PAUSED -> "Pausado (sem rede?)"
        st.status == DownloadManager.STATUS_PENDING -> "Na fila"
        st.total > 0 -> "Baixando ${st.done * 100 / st.total}%"
        else -> "Baixando…"
    }
    val dobra = remember(item.dmId) { androidx.compose.animation.core.Animatable(0f) }
    val escopo = androidx.compose.runtime.rememberCoroutineScope()
    Column(Modifier.graphicsLayer { rotationX = -90f * dobra.value; alpha = 1f - dobra.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 0f) }
        .fillMaxWidth().padding(vertical = 8.dp)) {
        Text(item.title, color = Color.White)
        if (st != null && st.status == DownloadManager.STATUS_SUCCESSFUL) Row { com.aurora.music.ui.CheckDesenhado(); Text(" $text", color = Sp.Dim, fontSize = 12.sp) }
        else com.aurora.music.ui.Rolando(text, Sp.Dim, 12.sp)
        if (st != null && st.status != DownloadManager.STATUS_SUCCESSFUL && st.status != DownloadManager.STATUS_FAILED && st.total > 0) {
            LinearProgressIndicator(progress = { st.done.toFloat() / st.total }, modifier = Modifier.fillMaxWidth(), color = Sp.Green)
        }
        Row {
            if (st != null && st.status == DownloadManager.STATUS_SUCCESSFUL && st.uri.isNotEmpty()) {
                TextButton(onClick = {
                    Playing.request = PlayRequest(item.meta, item.videoId, item.title, Stream("Baixado", st.uri), emptyList())
                }) { Text("Assistir") }
            }
            com.aurora.music.ui.SegurarApagar { escopo.launch { dobra.animateTo(1f, androidx.compose.animation.core.tween(450)); Downloads.remove(context, item) } }
        }
    }
}

@Composable
fun DownloadsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    remember { Downloads.init(context) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            TextButton(onClick = onBack) { Text("‹ Voltar") }
            Title("Baixados")
            if (Downloads.items.isEmpty()) Text("Nada baixado. Em Fontes, toque em Baixar.", color = Sp.Dim)
        }
        items(Downloads.items, key = { it.dmId }) { DownloadRow(it) }
    }
}

// ---------------------------------------------------------------- backup

object Backup {
    private val allowed = Regex("^(addons|library|extras_keys|sync_accounts|servers|profiles)(_[A-Za-z0-9]+)?$")

    fun write(context: Context, uri: Uri) {
        val root = JSONObject()
        for (name in Profiles.backupNames()) {
            val sp = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            val o = JSONObject()
            for ((k, v) in sp.all) {
                val e = JSONObject()
                when (v) {
                    is Boolean -> e.put("t", "b").put("v", v)
                    is Int -> e.put("t", "i").put("v", v)
                    is Long -> e.put("t", "l").put("v", v)
                    is Float -> e.put("t", "f").put("v", v.toDouble())
                    is String -> e.put("t", "s").put("v", v)
                    is Set<*> -> e.put("t", "a").put("v", JSONArray(v.map { it.toString() }))
                    else -> continue
                }
                o.put(k, e)
            }
            root.put(name, o)
        }
        context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(root.toString().toByteArray()) }
    }

    fun read(context: Context, uri: Uri) {
        val text = context.contentResolver.openInputStream(uri)!!.use { it.bufferedReader().readText() }
        val root = JSONObject(text)
        for (name in root.keys().asSequence().toList()) {
            if (!allowed.matches(name)) continue
            val o = root.getJSONObject(name)
            val e = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
            for (k in o.keys().asSequence().toList()) {
                val x = o.getJSONObject(k)
                when (x.getString("t")) {
                    "b" -> e.putBoolean(k, x.getBoolean("v"))
                    "i" -> e.putInt(k, x.getInt("v"))
                    "l" -> e.putLong(k, x.getLong("v"))
                    "f" -> e.putFloat(k, x.getDouble("v").toFloat())
                    "s" -> e.putString(k, x.getString("v"))
                    "a" -> {
                        val a = x.getJSONArray("v")
                        e.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet())
                    }
                }
            }
            e.commit()
        }
    }
}

// ---------------------------------------------------------------- telas de ajustes

@Composable
fun ProfileSettings() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var label by remember { mutableStateOf("") }
    // perfil novo começa sem addons: instala o Cinemeta de novo
    fun afterSwitch() {
        scope.launch { runCatching { AddonStore.installDefaults() } }
    }
    Title("Perfis")
    Text("Cada perfil tem seus addons, biblioteca, contas Trakt/Simkl, chaves e baixados.", color = Sp.Dim, fontSize = 12.sp)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
        items(Profiles.list, key = { it.id }) { p ->
            OChip(p.name, p.id == Profiles.current) { Profiles.switchTo(context, p.id); afterSwitch() }
        }
    }
    OutlinedTextField(label, { label = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Nome do novo perfil") })
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { Profiles.create(context, label); label = ""; afterSwitch() }, enabled = label.isNotBlank()) { Text("Criar perfil") }
        if (Profiles.current != "main") com.aurora.music.ui.Deslizar("Deslize para apagar este perfil") { Profiles.delete(context, Profiles.current) }
    }
}

@Composable
fun BackupSettings() {
    val context = LocalContext.current
    var status by remember { mutableStateOf("") }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) status = runCatching { Backup.write(context, uri); "Backup salvo" }.getOrElse { "Não consegui salvar o backup." }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) status = runCatching { Backup.read(context, uri); "Backup restaurado. Feche e abra o app para carregar." }
            .getOrElse { "Arquivo de backup inválido." }
    }
    Title("Backup")
    Text("Salva addons, biblioteca, o que está assistindo, perfis, contas e chaves (o arquivo tem suas chaves: guarde com cuidado). Baixados não entram.", color = Sp.Dim, fontSize = 12.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { export.launch("panda-backup.json") }) { Text("Salvar backup") }
        Button(onClick = { import.launch(arrayOf("*/*")) }) { Text("Restaurar backup") }
    }
    Text(status, color = Sp.Dim)
}

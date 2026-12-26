@file:OptIn(UnstableApi::class)

package com.aurora.music.online

import android.content.Context
import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.aurora.music.library.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

data class OnlineEntry(val t: OnlineTrack, val downloaded: Boolean = false, val at: Long = 0L)
data class CachedItem(val t: OnlineTrack, val bytes: Long, val downloaded: Boolean)

/** Transforma aurora://yt/<id>?s=... no link real, na hora de abrir (o link do YouTube expira, o endereço interno não). */
object OnlineResolver : ResolvingDataSource.Resolver {
    override fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
        val id = OnlineUris.id(dataSpec.uri) ?: return dataSpec
        val s = YouTube.streams(id) ?: throw IOException("Não consegui abrir este vídeo")
        val real = (if (OnlineUris.variant(dataSpec.uri) == "v") s.video else s.audio)
            ?: throw IOException("Sem esse formato")
        return dataSpec.withUri(Uri.parse(real))
            .withAdditionalHeaders(mapOf("User-Agent" to YouTube.userAgentFor(real)))
    }
}

/**
 * Dois caches em camadas:
 *  - automático (aurora_auto): tudo que você escuta entra aqui sozinho, com limite (apaga as mais antigas);
 *  - baixadas (aurora_dl): só o que você baixa; nunca é apagado sozinho.
 */
object OnlineStore {
    private lateinit var app: Context
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // Caches criados só quando precisam (e aquecidos em segundo plano): abrir o banco/pastas aqui
    // na thread principal atrasava a abertura do app.
    private val provider by lazy { StandaloneDatabaseProvider(app) }
    private val autoCache: SimpleCache? by lazy {
        runCatching {
            SimpleCache(File(app.filesDir, "aurora_auto").apply { mkdirs() }, LeastRecentlyUsedCacheEvictor(OnlineSettings.cacheMb * 1024L * 1024L), provider)
        }.getOrNull()
    }
    private val dlCache: SimpleCache? by lazy {
        runCatching {
            SimpleCache(File(app.filesDir, "aurora_dl").apply { mkdirs() }, NoOpCacheEvictor(), provider)
        }.getOrNull()
    }

    val entries = MutableStateFlow<Map<String, OnlineEntry>>(emptyMap())
    val progress = MutableStateFlow<Map<String, Int>>(emptyMap())
    val version = MutableStateFlow(0)
    val error = MutableStateFlow<String?>(null)
    private val warming = ConcurrentHashMap.newKeySet<String>()

    fun context(): Context = app

    @Synchronized
    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        OnlineSettings.init(app)
        io.launch {
            load()
            autoCache
            dlCache
        }
    }

    // ---------- Fábricas de leitura ----------

    private fun resolving(): DataSource.Factory = ResolvingDataSource.Factory(
        ChunkedDataSource.Factory(
            DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15_000).setReadTimeoutMs(20_000),
        ),
        OnlineResolver,
    )

    private fun autoLayer(): CacheDataSource.Factory? = autoCache?.let {
        CacheDataSource.Factory().setCache(it).setUpstreamDataSourceFactory(resolving())
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    /** O que o player usa: baixadas (só leitura) → cache automático (leitura + escrita) → internet. */
    fun playbackFactory(): DataSource.Factory {
        val auto = autoLayer() ?: return resolving()
        val dl = dlCache ?: return auto
        return CacheDataSource.Factory().setCache(dl).setUpstreamDataSourceFactory(auto)
            .setCacheWriteDataSinkFactory(null).setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    // ---------- Registro das faixas ----------

    private val jsonFile get() = File(app.filesDir, "online_tracks.json")

    private fun load() {
        runCatching {
            val arr = JSONArray(jsonFile.readText())
            val m = LinkedHashMap<String, OnlineEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val t = OnlineTrack(o.getString("id"), o.getString("title"), o.optString("artist"), o.optInt("sec"))
                m[t.id] = OnlineEntry(t, o.optBoolean("dl"), o.optLong("at"))
            }
            entries.value = m
        }
    }

    private fun save() {
        val snap = entries.value.values.toList()
        io.launch {
            runCatching {
                val arr = JSONArray()
                snap.forEach { e ->
                    arr.put(JSONObject().put("id", e.t.id).put("title", e.t.title).put("artist", e.t.artist)
                        .put("sec", e.t.seconds).put("dl", e.downloaded).put("at", e.at))
                }
                jsonFile.writeText(arr.toString())
            }
        }
    }

    fun register(list: List<OnlineTrack>) {
        val m = LinkedHashMap(entries.value)
        list.forEach { t ->
            val old = m.remove(t.id)
            m[t.id] = OnlineEntry(t, old?.downloaded ?: false, old?.at ?: 0L)
        }
        while (m.size > 1500) {
            val k = m.entries.firstOrNull { !it.value.downloaded }?.key ?: break
            m.remove(k)
        }
        entries.value = m
        save()
    }

    private fun mark(id: String, downloaded: Boolean? = null, touch: Boolean = false) {
        entries.update { m ->
            val e = m[id] ?: return@update m
            m + (id to e.copy(downloaded = downloaded ?: e.downloaded, at = if (touch) System.currentTimeMillis() else e.at))
        }
        save()
    }

    /** Faixa no formato que o resto do app já entende (id negativo estável + endereço aurora://). */
    fun toTrack(o: OnlineTrack): Track = Track(
        id = o.trackId,
        uri = Uri.parse(OnlineUris.make(o.id, if (OnlineSettings.videoMode) 'm' else 'a')),
        title = o.title,
        artist = o.artist.ifBlank { null },
        album = null,
        durationMs = o.seconds * 1000L,
        coverUri = Uri.fromFile(thumbFile(o.id)),
    )

    // ---------- Capas ----------

    fun thumbFile(id: String) = File(File(app.filesDir, "thumbs").apply { mkdirs() }, "$id.jpg")

    /** [hq] = capa grande (para a tela Tocando agora); senão a miniatura leve (lista). */
    fun ensureThumb(id: String, hq: Boolean) {
        val f = thumbFile(id)
        if (f.exists() && (!hq || f.length() > 25_000)) return
        val names = if (hq) listOf("hq720", "mqdefault") else listOf("mqdefault")
        for (n in names) if (fetch("https://i.ytimg.com/vi/$id/$n.jpg", f)) return
    }

    private fun fetch(url: String, to: File): Boolean {
        val tmp = File(to.path + ".tmp")
        return try {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 8_000
            c.readTimeout = 10_000
            if (c.responseCode != 200) { c.disconnect(); false } else {
                c.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                c.disconnect()
                tmp.renameTo(to)
            }
        } catch (_: Exception) {
            tmp.delete()
            false
        }
    }

    // ---------- Cache automático ----------

    /** Ao começar uma música online: baixa ela INTEIRA para o cache automático, em segundo plano. */
    fun warm(id: String) {
        val auto = autoCache ?: return
        if (!warming.add(id)) return
        mark(id, touch = true)
        io.launch {
            try {
                val ds = CacheDataSource.Factory().setCache(auto).setUpstreamDataSourceFactory(resolving()).createDataSource()
                CacheWriter(ds, DataSpec(Uri.parse(OnlineUris.make(id, 'a'))), null, null).cache()
            } catch (_: Exception) {
            } finally {
                warming.remove(id)
                version.update { it + 1 }
            }
        }
    }

    private fun bytes(c: SimpleCache, id: String): Long = c.getCachedSpans(OnlineUris.make(id, 'a')).sumOf { it.length }

    fun cacheSpace(): Long = autoCache?.cacheSpace ?: 0L

    fun cachedItems(): List<CachedItem> {
        val a = autoCache ?: return emptyList()
        return entries.value.values.mapNotNull { e ->
            val b = bytes(a, e.t.id)
            if (b > 0) e to b else null
        }.sortedByDescending { it.first.at }.map { (e, b) -> CachedItem(e.t, b, e.downloaded) }
    }

    fun removeCached(id: String) {
        autoCache?.let { c ->
            val a = OnlineUris.make(id, 'a'); val v = OnlineUris.make(id, 'v')
            c.keys.filter { it == a || it.startsWith(v) }.forEach { runCatching { c.removeResource(it) } }
        }
        version.update { it + 1 }
    }

    fun clearCache() {
        autoCache?.let { c -> c.keys.toList().forEach { runCatching { c.removeResource(it) } } }
        version.update { it + 1 }
    }

    // ---------- Baixadas ----------

    fun downloadedItems(): List<CachedItem> {
        val d = dlCache ?: return emptyList()
        return entries.value.values.filter { it.downloaded }.sortedByDescending { it.at }
            .map { CachedItem(it.t, bytes(d, it.t.id), true) }
    }

    fun download(t: OnlineTrack) {
        val dl = dlCache ?: return
        if (progress.value.containsKey(t.id)) return
        register(listOf(t))
        progress.update { it + (t.id to 0) }
        io.launch {
            try {
                val upstream: DataSource.Factory = autoLayer() ?: resolving()
                val ds = CacheDataSource.Factory().setCache(dl).setUpstreamDataSourceFactory(upstream).createDataSource()
                CacheWriter(ds, DataSpec(Uri.parse(OnlineUris.make(t.id, 'a'))), null) { len, done, _ ->
                    if (len > 0) progress.update { it + (t.id to (done * 100 / len).toInt()) }
                }.cache()
                mark(t.id, downloaded = true, touch = true)
            } catch (_: Exception) {
                error.value = "Não consegui baixar \"${t.title}\""
            } finally {
                progress.update { it - t.id }
                version.update { it + 1 }
            }
        }
    }

    fun removeDownload(id: String) {
        dlCache?.let { runCatching { it.removeResource(OnlineUris.make(id, 'a')) } }
        mark(id, downloaded = false)
        version.update { it + 1 }
    }
}

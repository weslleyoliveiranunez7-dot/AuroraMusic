package com.aurora.music.online

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/** Faixa encontrada no YouTube, já com título/artista limpos. */
data class OnlineTrack(val id: String, val title: String, val artist: String, val seconds: Int, val score: Int = 0) {
    /** Id estável e NEGATIVO: o resto do app (letras, favoritos, histórico) usa Long e nunca colide com o MediaStore. */
    val trackId: Long get() = fnv(id) or Long.MIN_VALUE

    private fun fnv(s: String): Long {
        var h = -3750763034362895579L
        for (c in s) { h = h xor c.code.toLong(); h *= 1099511628211L }
        return h
    }
}

class Streams(val audio: String, val video: String?, val expiresAt: Long, val muxed: String? = null)

/**
 * Porte do youtube.lua do NewTube: pergunta à API interna do YouTube como se fosse um app (VisionOS / Android VR / iOS),
 * que devolvem links prontos (sem JavaScript). Se um "cliente" falha, tenta o próximo.
 */
object YouTube {
    private const val UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15"
    private const val MAX_HEIGHT = 480

    private class Client(val name: String, val id: String, val version: String, val ua: String, val extra: Map<String, Any>) {
        fun ctx(): JSONObject = JSONObject()
            .put("clientName", name).put("clientVersion", version).put("userAgent", ua)
            .put("hl", "en").put("timeZone", "UTC").put("utcOffsetMinutes", 0)
            .also { o -> extra.forEach { (k, v) -> o.put(k, v) } }
    }

    private val clients = mapOf(
        "VISIONOS" to Client("VISIONOS", "101", "1.02", UA, mapOf("deviceMake" to "Apple", "deviceModel" to "RealityDevice17,1", "osName" to "visionOS", "osVersion" to "26.5.23O471")),
        "ANDROID_VR" to Client("ANDROID_VR", "28", "1.65.10", "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip", mapOf("deviceMake" to "Oculus", "deviceModel" to "Quest 3", "androidSdkVersion" to 32, "osName" to "Android", "osVersion" to "12L")),
        "IOS" to Client("IOS", "5", "21.26.4", "com.google.ios.youtube/21.26.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)", mapOf("deviceMake" to "Apple", "deviceModel" to "iPhone16,2", "osName" to "iPhone", "osVersion" to "18.3.2.22D82")),
    )
    private val order = mapOf(
        "player" to listOf("VISIONOS", "ANDROID_VR", "IOS"),
        "search" to listOf("VISIONOS", "ANDROID_VR"),
        "browse" to listOf("VISIONOS", "ANDROID_VR", "IOS"),
        "next" to listOf("VISIONOS", "ANDROID_VR", "IOS"),
    )
    private val working = ConcurrentHashMap<String, String>()
    @Volatile private var visitor: String? = null
    private val streamCache = ConcurrentHashMap<String, Streams>()

    // Clientes cujo link foi recusado (403/410): ficam no fim da fila por 10 minutos.
    private val refused = ConcurrentHashMap<String, Long>()

    private fun clientOf(url: String) = Regex("[?&]c=([A-Z_]+)").find(url)?.groupValues?.get(1)

    /** O googlevideo exige o mesmo User-Agent do cliente que gerou o link. */
    fun userAgentFor(url: String): String = clients[clientOf(url)]?.ua ?: UA

    /** O servidor recusou o link: esquece e passa a preferir outro cliente. */
    fun reject(url: String) {
        streamCache.entries.removeAll { it.value.audio == url || it.value.video == url }
        clientOf(url)?.let { refused[it] = System.currentTimeMillis() + 600_000 }
        working.remove("player")
        visitor = null
    }

    // ---------- HTTP ----------

    private fun http(method: String, url: String, headers: Map<String, String>, body: String?): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (body != null) {
                c.doOutput = true
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            return code to (stream?.bufferedReader()?.use { it.readText() } ?: "")
        } finally {
            c.disconnect()
        }
    }

    private fun visitorId(): String? {
        visitor?.let { return it }
        val (st, body) = runCatching {
            http("GET", "https://www.youtube.com/sw.js_data", mapOf("User-Agent" to UA, "Cookie" to "PREF=hl=en&tz=UTC; SOCS=CAI"), null)
        }.getOrDefault(0 to "")
        if (st != 200) return null
        val v = Regex("\"(Cg[\\w\\-%=]+)\"").find(body)?.groupValues?.get(1)
        if (v == null || v.length < 20) return null
        visitor = v
        return v
    }

    private fun <T : Any> ask(kind: String, fields: JSONObject, check: (JSONObject) -> T?): T? {
        for (round in 0..1) {
            val vis = visitorId() // sem visitor ainda dá para tentar
            var bot = false
            val names = buildList {
                working[kind]?.let { add(it) }
                order[kind].orEmpty().forEach { if (it !in this) add(it) }
            }
            val now = System.currentTimeMillis()
            val ordered = if (kind == "player") names.sortedBy { if ((refused[it] ?: 0L) > now) 1 else 0 } else names
            for (name in ordered) {
                val c = clients[name] ?: continue
                val body = JSONObject(fields.toString()).put("context", JSONObject().put("client", c.ctx()))
                val headers = mapOf(
                    "User-Agent" to c.ua, "Content-Type" to "application/json",
                    "X-Youtube-Client-Name" to c.id, "X-Youtube-Client-Version" to c.version,
                    "Origin" to "https://www.youtube.com",
                ) + (vis?.let { mapOf("X-Goog-Visitor-Id" to it) } ?: emptyMap())
                val (st, reply) = runCatching {
                    http("POST", "https://www.youtube.com/youtubei/v1/$kind?prettyPrint=false", headers, body.toString())
                }.getOrDefault(0 to "")
                if (reply.contains("LOGIN_REQUIRED")) bot = true
                if (st != 200) continue
                val json = runCatching { JSONObject(reply) }.getOrNull() ?: continue
                val out = runCatching { check(json) }.getOrNull()
                if (out != null) {
                    working[kind] = name
                    return out
                }
            }
            if (!bot) break
            visitor = null // "not a bot": um visitor novo, uma vez só
        }
        return null
    }

    // ---------- Busca ----------

    /** Modo "vídeos de tudo": mantém o título original e usa o canal como autor. */
    // ThreadLocal.withInitial só existe no Android 8+
    private val rawMode = object : ThreadLocal<Boolean>() {
        override fun initialValue() = false
    }

    fun searchVideos(query: String): List<OnlineTrack>? {
        rawMode.set(true)
        try { return search(query) } finally { rawMode.set(false) }
    }

    fun search(query: String): List<OnlineTrack>? =
        ask("search", JSONObject().put("query", query)) { r ->
            val found = ArrayList<OnlineTrack>()
            collect(r, found, 0)
            found.takeIf { it.isNotEmpty() }
        }?.distinctBy { it.id }

    private fun collect(o: Any?, out: MutableList<OnlineTrack>, depth: Int) {
        if (depth > 40) return
        when (o) {
            is JSONArray -> for (i in 0 until o.length()) collect(o.opt(i), out, depth + 1)
            is JSONObject -> {
                val lockup = o.optJSONObject("lockupViewModel")
                if (lockup != null && lockup.optString("contentType").isNotEmpty()) {
                    readLockup(lockup)?.let { out += it }
                    return
                }
                readVideo(o)?.let { out += it; return }
                val keys = o.keys()
                while (keys.hasNext()) collect(o.opt(keys.next()), out, depth + 1)
            }
        }
    }

    private fun txt(t: Any?): String = when (t) {
        is String -> t
        is JSONObject -> when {
            t.has("simpleText") -> t.optString("simpleText")
            t.has("runs") -> t.optJSONArray("runs")?.let { r -> (0 until r.length()).joinToString("") { r.optJSONObject(it)?.optString("text").orEmpty() } }.orEmpty()
            t.opt("content") is String -> t.optString("content")
            t.has("text") -> txt(t.opt("text"))
            else -> ""
        }
        else -> ""
    }

    private fun seconds(d: String): Int = Regex("\\d+").findAll(d).fold(0) { s, m -> s * 60 + m.value.toInt() }

    private fun make(id: String, title: String, channel: String, dur: String): OnlineTrack? {
        if (!dur.matches(Regex("^\\d+:\\d\\d(:\\d\\d)?$"))) return null // ao vivo / sem duração
        val secs = seconds(dur)
        if (secs <= 60) return null // sem Shorts
        val (artist, name) = if (rawMode.get() == true) Clean.artist(channel) to title else Clean.split(title, channel)
        val score = (if (channel.endsWith("- Topic")) 3 else 0) + (if (channel.contains("VEVO", true) || channel.contains("official", true)) 2 else 0)
        return OnlineTrack(id, name, artist, secs, score)
    }

    private fun readVideo(v: JSONObject): OnlineTrack? {
        val id = v.optString("videoId")
        if (id.length != 11) return null
        val title = txt(v.opt("title") ?: v.opt("headline"))
        if (title.isEmpty()) return null
        var dur = txt(v.opt("lengthText"))
        if (dur.isEmpty()) {
            val ov = v.optJSONArray("thumbnailOverlays")
            if (ov != null) for (i in 0 until ov.length()) {
                val t = ov.optJSONObject(i)?.optJSONObject("thumbnailOverlayTimeStatusRenderer") ?: continue
                dur = txt(t.opt("text"))
            }
        }
        val channel = txt(v.opt("ownerText") ?: v.opt("shortBylineText") ?: v.opt("longBylineText") ?: v.opt("bylineText"))
        return make(id, title, channel, dur)
    }

    private fun readLockup(o: JSONObject): OnlineTrack? {
        if (o.optString("contentType") != "LOCKUP_CONTENT_TYPE_VIDEO") return null
        val id = o.optString("contentId")
        val m = o.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel") ?: return null
        val title = txt(m.opt("title"))
        if (id.length != 11 || title.isEmpty()) return null
        var channel = ""
        val rows = m.optJSONObject("metadata")?.optJSONObject("contentMetadataViewModel")?.optJSONArray("metadataRows")
        if (rows != null) for (i in 0 until rows.length()) {
            val parts = rows.optJSONObject(i)?.optJSONArray("metadataParts") ?: continue
            for (j in 0 until parts.length()) {
                val p = txt(parts.optJSONObject(j)?.opt("text"))
                if (channel.isEmpty() && p.isNotEmpty() && !p.contains("view") && !p.contains("ago")) channel = p
            }
        }
        val dur = Regex("\"(\\d{1,2}:\\d{2}(?::\\d{2})?)\"").find(o.optJSONObject("contentImage")?.toString().orEmpty())?.groupValues?.get(1).orEmpty()
        return make(id, title, channel, dur)
    }

    // ---------- Playlists e mixes do YouTube ----------

    /** Playlists que o YouTube sugere para o texto (filtro "Playlists" da busca). */
    fun searchPlaylists(query: String): List<PlaylistRef>? =
        ask("search", JSONObject().put("query", query).put("params", "EgIQAw%3D%3D")) { r ->
            val found = ArrayList<PlaylistRef>()
            collectPlaylists(r, found, 0)
            found.takeIf { it.isNotEmpty() }
        }?.distinctBy { it.id }

    private fun collectPlaylists(o: Any?, out: MutableList<PlaylistRef>, depth: Int) {
        if (depth > 40) return
        when (o) {
            is JSONArray -> for (i in 0 until o.length()) collectPlaylists(o.opt(i), out, depth + 1)
            is JSONObject -> {
                val lockup = o.optJSONObject("lockupViewModel")
                if (lockup != null && lockup.optString("contentType") == "LOCKUP_CONTENT_TYPE_PLAYLIST") {
                    val id = lockup.optString("contentId")
                    val title = txt(lockup.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")?.opt("title"))
                    if (id.isNotEmpty() && title.isNotEmpty()) out += PlaylistRef(id, title)
                    return
                }
                val pid = o.optString("playlistId")
                if (pid.isNotEmpty() && o.has("title") && (o.has("videoCount") || o.has("videoCountText"))) {
                    val title = txt(o.opt("title"))
                    if (title.isNotEmpty()) out += PlaylistRef(pid, title)
                    return
                }
                val keys = o.keys()
                while (keys.hasNext()) collectPlaylists(o.opt(keys.next()), out, depth + 1)
            }
        }
    }

    /** Faixas de uma playlist pública do YouTube (as primeiras ~100). */
    fun playlist(id: String): PlaylistData? =
        ask("browse", JSONObject().put("browseId", "VL$id")) { r ->
            val found = ArrayList<OnlineTrack>()
            collect(r, found, 0)
            if (found.isEmpty()) null
            else PlaylistData(
                r.optJSONObject("metadata")?.optJSONObject("playlistMetadataRenderer")?.optString("title")?.takeIf { it.isNotBlank() },
                found.distinctBy { it.id },
            )
        }

    /** Mix automático do YouTube a partir de uma música. */
    fun mix(videoId: String): List<OnlineTrack>? =
        ask("next", JSONObject().put("videoId", videoId).put("playlistId", "RD$videoId")) { r ->
            val found = ArrayList<OnlineTrack>()
            collect(r, found, 0)
            found.takeIf { it.isNotEmpty() }
        }?.distinctBy { it.id }

    // ---------- Links de áudio/vídeo ----------

    /** Esquece o link guardado: o próximo pedido busca um novo (link expirado / 403). */
    fun invalidate(id: String) { streamCache.remove(id) }

    /** Links diretos (áudio AAC e vídeo H.264 só-imagem). Guardados em memória até perto de expirar. */
    fun streams(id: String): Streams? {
        streamCache[id]?.let { if (it.expiresAt > System.currentTimeMillis() + 120_000) return it }
        val fields = JSONObject().put("videoId", id).put("contentCheckOk", true).put("racyCheckOk", true)
        val s = ask("player", fields) { r -> readPlayer(r) } ?: return null
        streamCache[id] = s
        return s
    }

    private fun audioRank(f: JSONObject): Int {
        val t = f.optJSONObject("audioTrack") ?: return 1
        if (t.optBoolean("audioIsDefault")) return 3
        if (t.optString("displayName").lowercase().contains("original")) return 2
        return 0
    }

    private fun readPlayer(r: JSONObject): Streams? {
        if (r.optJSONObject("playabilityStatus")?.optString("status") != "OK") return null
        if (r.optJSONObject("videoDetails")?.optBoolean("isLive") == true) return null
        val fmts = r.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats") ?: return null
        var bestA: JSONObject? = null
        val videos = ArrayList<JSONObject>()
        for (i in 0 until fmts.length()) {
            val f = fmts.optJSONObject(i) ?: continue
            if (f.optString("url").isEmpty()) continue
            val mime = f.optString("mimeType")
            if (mime.startsWith("audio/mp4") && !f.optBoolean("isDrc")) {
                val b = bestA
                if (b == null || audioRank(f) > audioRank(b) || (audioRank(f) == audioRank(b) && f.optInt("bitrate") > b.optInt("bitrate"))) bestA = f
            } else if (mime.startsWith("video/mp4; codecs=\"avc1") && f.optInt("fps", 30) <= 30) {
                videos += f
            }
        }
        val audio = bestA?.optString("url") ?: return null
        val max = if (com.aurora.music.Economia.on) 360 else if (com.aurora.music.Leve.on) 480 else MAX_HEIGHT
        val ok = videos.filter { it.optInt("height") <= max }.maxByOrNull { it.optInt("height") * 10_000_000L + it.optInt("bitrate") }
            ?: videos.minByOrNull { it.optInt("height") }
        val video = ok?.optString("url")
        if (!linkWorks(audio)) return null
        val expire = Regex("[?&]expire=(\\d+)").find(audio)?.groupValues?.get(1)?.toLongOrNull()?.times(1000)
            ?: (System.currentTimeMillis() + 3 * 3_600_000L)
        val prontos = r.optJSONObject("streamingData")?.optJSONArray("formats")
        val muxed = (0 until (prontos?.length() ?: 0)).mapNotNull { prontos?.optJSONObject(it) }
            .firstOrNull { it.optString("mimeType").startsWith("video/mp4") && it.optString("url").isNotEmpty() }
            ?.optString("url")
        return Streams(audio, video, expire, muxed)
    }

    private fun linkWorks(url: String): Boolean = runCatching {
        val (st, _) = http("GET", url, mapOf("User-Agent" to userAgentFor(url), "Range" to "bytes=0-1"), null)
        st == 200 || st == 206
    }.getOrDefault(false)
}

/** Limpeza de título/artista do YouTube e heurística de "só música". */
object Clean {
    private val noise = Regex(
        "\\s*[(\\[{][^)\\]}]*(official|video|vídeo|audio|áudio|lyric|letra|clipe|clip|hd|4k|visuali[sz]er|remaster|legendado|tradução|ao vivo|live)[^)\\]}]*[)\\]}]",
        RegexOption.IGNORE_CASE,
    )

    fun artist(channel: String) = channel.removeSuffix(" - Topic").replace(Regex("VEVO\$", RegexOption.IGNORE_CASE), "").trim()

    fun split(rawTitle: String, channel: String): Pair<String, String> {
        val t = rawTitle.replace(noise, "").replace(Regex("\\s{2,}"), " ").trim().ifEmpty { rawTitle }
        val parts = t.split(" - ")
        return if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) parts[0].trim() to parts[1].trim()
        else artist(channel) to t
    }

    private val notMusic = Regex(
        "podcast|reaction|reagindo|react\\b|tutorial|how to|review|gameplay|walkthrough|trailer|episod|aula|vlog|notícias|news|entrevista|interview|full movie|filme completo|stand.?up|cortes|resumo|ao vivo na tv",
        RegexOption.IGNORE_CASE,
    )

    /** Pontua o quanto parece música de verdade (null = descartar). */
    fun musicScore(t: OnlineTrack): Int? {
        if (t.seconds !in 90..900) return null
        if (notMusic.containsMatchIn(t.title)) return null
        return t.score
    }
}

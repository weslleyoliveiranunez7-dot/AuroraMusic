package com.aurora.music.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.provider.DocumentsContract
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.text.Collator
import java.util.concurrent.atomic.AtomicInteger

data class LibraryState(
    val hasFolder: Boolean,
    val folderName: String? = null,
    val tracks: List<Track> = emptyList(),
    val scanning: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
)

private data class Row(
    val docId: String,
    val modified: Long,
    val size: Long,
    val title: String,
    val artist: String?,
    val album: String?,
    val dur: Long,
    val full: Boolean,
    val lrcId: String?,
    val cover: String?,
    val genre: String? = null,
)

private class Doc(val docId: String, val name: String, val modified: Long, val size: Long)
private class Found(
    val audios: List<Pair<String, Doc>>,
    val lrcs: Map<String, List<Doc>>,
    val covers: Map<String, Doc>,
)

/**
 * Biblioteca = UMA pasta escolhida pelo usuário (SAF, sem permissão de armazenamento).
 * Dentro dela: áudios, .lrc (mesmo nome do áudio) e capas. Subpastas entram.
 * Leve: o índice fica em cache (abre instantâneo), só arquivos novos/alterados são relidos,
 * e as capas viram JPEGs pequenos locais.
 */
class LibraryRepository(context: Context) {

    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("aurora_library", Context.MODE_PRIVATE)
    private val cacheFile = File(app.filesDir, "library_v2.tsv")
    private val coverDir = File(app.filesDir, "covers").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var rows: Map<String, Row> = emptyMap()
    private var scanJob: Job? = null
    private var lastScan = 0L
    private var loaded = false

    private val _state = MutableStateFlow(LibraryState(hasFolder = folderUri() != null, folderName = folderName(folderUri())))
    val state: StateFlow<LibraryState> = _state.asStateFlow()

    fun folderUri(): Uri? = prefs.getString("tree", null)?.let { Uri.parse(it) }

    /** Chame uma vez ao abrir o app: mostra o cache na hora e atualiza em segundo plano. */
    fun load() {
        if (loaded) return
        loaded = true
        val tree = folderUri() ?: return
        // Leitura do cache e ordenação saem da thread principal: o app abre na hora.
        _state.update { it.copy(scanning = true) }
        scope.launch {
            rows = readCache()
            publish(tree)
            _state.update { it.copy(scanning = false) }
            refresh()
        }
    }

    fun setFolder(uri: Uri) {
        prefs.edit().putString("tree", uri.toString()).apply()
        scanJob?.cancel()
        rows = emptyMap()
        runCatching { cacheFile.delete() }
        coverDir.listFiles()?.forEach { it.delete() }
        loaded = true
        _state.value = LibraryState(hasFolder = true, folderName = folderName(uri))
        refresh()
    }

    fun refreshIfStale() {
        if (SystemClock.elapsedRealtime() - lastScan > 5 * 60_000L) refresh()
    }

    fun refresh() {
        val tree = folderUri() ?: return
        if (scanJob?.isActive == true) return
        scanJob = scope.launch {
            _state.update { it.copy(scanning = true, done = 0, total = 0) }
            runCatching { scan(tree) }
            lastScan = SystemClock.elapsedRealtime()
            _state.update { it.copy(scanning = false) }
        }
    }

    // ---------------------------------------------------------------- varredura

    private suspend fun scan(tree: Uri) = coroutineScope {
        val found = walk(tree)

        // Capa da pasta (cover.jpg, folder.jpg...) → JPEG pequeno, uma vez por pasta.
        val folderCovers = HashMap<String, String>()
        found.covers.forEach { (dirId, doc) ->
            val name = "d_${stableId(dirId)}.jpg"
            val f = File(coverDir, name)
            if (f.exists() || saveFolderCover(tree, doc.docId, f)) folderCovers[dirId] = name
        }
        val lrcIndex = found.lrcs.mapValues { (_, l) -> l.associate { norm(it.name.substringBeforeLast('.')) to it.docId } }

        fun link(dirId: String, doc: Doc, r: Row): Row {
            val idx = lrcIndex[dirId]
            val lrc = idx?.let {
                it[norm(doc.name.substringBeforeLast('.'))]
                    ?: it[norm(r.title)]
                    ?: it[norm("${r.artist.orEmpty()}${r.title}")]
                    ?: it[norm("${r.title}${r.artist.orEmpty()}")]
            }
            val own = "${stableId(doc.docId)}.jpg"
            val cover = if (File(coverDir, own).exists()) own else folderCovers[dirId]
            return r.copy(lrcId = lrc, cover = cover)
        }

        // 1) Lista provisória (cache ou nome do arquivo) → o app já aparece.
        val dirOf = HashMap<String, String>()
        val provisional = found.audios.map { (dirId, d) ->
            dirOf[d.docId] = dirId
            val old = rows[d.docId]
            val base = if (old != null && old.modified == d.modified && old.size == d.size) old else fromName(d)
            link(dirId, d, base)
        }
        rows = provisional.associateBy { it.docId }
        publish(tree)

        // 2) Só lê as tags dos arquivos novos/alterados (3 por vez).
        val docs = found.audios.associate { it.second.docId to it.second }
        val need = provisional.filter { !it.full }
        if (need.isNotEmpty()) {
            _state.update { it.copy(total = need.size, done = 0) }
            val counter = AtomicInteger()
            val gate = Semaphore(3)
            val updated = need.map { r ->
                async {
                    gate.withPermit {
                        val d = docs.getValue(r.docId)
                        val res = link(dirOf.getValue(r.docId), d, readMeta(tree, r))
                        val n = counter.incrementAndGet()
                        if (n % 10 == 0 || n == need.size) _state.update { it.copy(done = n) }
                        res
                    }
                }
            }.awaitAll()
            rows = rows + updated.associateBy { it.docId }
            publish(tree)
        }
        writeCache()

        val keep = HashSet<String>(folderCovers.values)
        rows.keys.forEach { keep += "${stableId(it)}.jpg" }
        coverDir.listFiles()?.forEach { if (it.name !in keep) it.delete() }
    }

    private fun walk(tree: Uri): Found {
        val audios = ArrayList<Pair<String, Doc>>()
        val lrcs = HashMap<String, MutableList<Doc>>()
        val covers = HashMap<String, Doc>()
        val stack = ArrayDeque<Pair<String, Int>>()
        stack.add(DocumentsContract.getTreeDocumentId(tree) to 0)
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        while (stack.isNotEmpty()) {
            val (dirId, depth) = stack.removeLast()
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, dirId)
            runCatching {
                app.contentResolver.query(children, cols, null, null, null)?.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getString(0) ?: continue
                        val name = c.getString(1) ?: continue
                        val mime = c.getString(2).orEmpty()
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (depth < 8 && !name.startsWith(".")) stack.add(id to depth + 1)
                            continue
                        }
                        val doc = Doc(id, name, c.getLong(4), c.getLong(3))
                        val ext = name.substringAfterLast('.', "").lowercase()
                        when {
                            ext == "lrc" -> lrcs.getOrPut(dirId) { ArrayList() }.add(doc)
                            mime.startsWith("audio/") || ext in AUDIO_EXT -> audios.add(dirId to doc)
                            ext in IMAGE_EXT && name.substringBeforeLast('.').lowercase() in COVER_NAMES ->
                                covers.putIfAbsent(dirId, doc)
                        }
                    }
                }
            }
        }
        return Found(audios, lrcs, covers)
    }

    private fun fromName(d: Doc): Row {
        var base = d.name.substringBeforeLast('.').replace('_', ' ').trim()
        base = base.replace(Regex("^\\d{1,3}\\s*[-._]\\s*"), "")
        val parts = base.split(" - ", limit = 2)
        val (artist, title) = if (parts.size == 2) parts[0].trim() to parts[1].trim() else null to base
        return Row(d.docId, d.modified, d.size, title.ifEmpty { d.name }, artist, null, 0L, false, null, null)
    }

    private fun readMeta(tree: Uri, r: Row): Row {
        val r2 = MediaMetadataRetriever()
        return try {
            r2.setDataSource(app, DocumentsContract.buildDocumentUriUsingTree(tree, r.docId))
            fun tag(k: Int) = r2.extractMetadata(k)?.trim()?.replace('\t', ' ')?.replace('\n', ' ')?.takeIf { it.isNotEmpty() }
            r2.embeddedPicture?.let { runCatching { saveCover(it, File(coverDir, "${stableId(r.docId)}.jpg")) } }
            r.copy(
                title = tag(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: r.title,
                artist = tag(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?: tag(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST) ?: r.artist,
                album = tag(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                genre = tag(MediaMetadataRetriever.METADATA_KEY_GENRE),
                dur = tag(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L,
                full = true,
            )
        } catch (_: Exception) {
            r.copy(full = true) // não tenta de novo a cada abertura
        } finally {
            runCatching { r2.release() }
        }
    }

    private fun saveFolderCover(tree: Uri, docId: String, out: File): Boolean = runCatching {
        val bytes = app.contentResolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, docId))
            ?.use { it.readBytes() } ?: return false
        if (bytes.size > 12_000_000) return false
        saveCover(bytes, out)
        out.exists()
    }.getOrDefault(false)

    private fun saveCover(bytes: ByteArray, out: File) {
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, b)
        var s = 1
        while (b.outWidth / (s * 2) >= COVER_PX) s *= 2
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = s }) ?: return
        val scaled = if (bmp.width > COVER_PX) {
            Bitmap.createScaledBitmap(bmp, COVER_PX, (bmp.height * COVER_PX.toFloat() / bmp.width).toInt().coerceAtLeast(1), true)
        } else bmp
        out.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        if (scaled !== bmp) scaled.recycle()
        bmp.recycle()
    }

    // ---------------------------------------------------------------- estado / cache

    private fun publish(tree: Uri) {
        val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }
        val tracks = rows.values.map { r ->
            Track(
                id = stableId(r.docId),
                uri = DocumentsContract.buildDocumentUriUsingTree(tree, r.docId),
                title = r.title,
                artist = r.artist,
                album = r.album,
                durationMs = r.dur,
                coverUri = r.cover?.let { Uri.fromFile(File(coverDir, it)) },
                lrcUri = r.lrcId?.let { DocumentsContract.buildDocumentUriUsingTree(tree, it) },
                addedAt = r.modified,
                genre = r.genre,
            )
        }.sortedWith { a, b -> collator.compare(a.title, b.title) }
        _state.update { it.copy(hasFolder = true, folderName = folderName(tree), tracks = tracks) }
    }

    private fun writeCache() {
        runCatching {
            cacheFile.writeText(
                rows.values.filter { it.full }.joinToString("\n") { r ->
                    listOf(
                        r.docId, r.modified, r.size, r.title, r.artist.orEmpty(), r.album.orEmpty(),
                        r.dur, r.lrcId.orEmpty(), r.cover.orEmpty(), r.genre.orEmpty(),
                    ).joinToString("\t")
                },
            )
        }
    }

    private fun readCache(): Map<String, Row> = runCatching {
        cacheFile.useLines { lines ->
            lines.mapNotNull { l ->
                val p = l.split('\t')
                if (p.size < 9) null
                else p[0] to Row(
                    p[0], p[1].toLong(), p[2].toLong(), p[3], p[4].ifEmpty { null }, p[5].ifEmpty { null },
                    // Cache antigo (9 colunas) não tem gênero: volta como "não lido" e é relido uma vez.
                    p[6].toLong(), p.size > 9, p[7].ifEmpty { null }, p[8].ifEmpty { null }, p.getOrNull(9)?.ifEmpty { null },
                )
            }.toMap()
        }
    }.getOrDefault(emptyMap())

    private fun folderName(tree: Uri?): String? = tree?.let {
        runCatching { DocumentsContract.getTreeDocumentId(it).substringAfterLast(':').substringAfterLast('/') }
            .getOrNull()?.ifEmpty { null } ?: "Pasta"
    }

    companion object {
        private const val COVER_PX = 800
        private val AUDIO_EXT = setOf("mp3", "flac", "m4a", "aac", "ogg", "oga", "opus", "wav", "wma", "amr", "mka")
        private val IMAGE_EXT = setOf("jpg", "jpeg", "png", "webp")
        private val COVER_NAMES = setOf("cover", "folder", "front", "album", "albumart", "artwork")

        private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

        /** Id estável de 64 bits (FNV-1a) a partir do documento: favoritos/playlists sobrevivem a reescaneamentos. */
        fun stableId(s: String): Long {
            var h = -3750763034362895579L
            for (c in s) {
                h = h xor c.code.toLong()
                h *= 1099511628211L
            }
            return h and Long.MAX_VALUE
        }
    }
}

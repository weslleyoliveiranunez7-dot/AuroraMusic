package com.aurora.music.lyrics

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.aurora.music.library.Track
import com.aurora.music.online.LrcLib
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

sealed interface LyricsState {
    data object Loading : LyricsState
    data object None : LyricsState
    data class Found(val doc: LyricsDoc, val source: String) : LyricsState
}

/**
 * Letras só vêm de arquivos do próprio usuário (nada de internet, nada de raspagem):
 *  - arquivo .lrc/.txt importado;
 *  - texto colado/editado;
 *  - uma "pasta de letras" escolhida pelo usuário (procura "Título.lrc" ou "Artista - Título.lrc").
 * Cada letra fica em cache em filesDir/lyrics/<id>.txt, com origem e data guardadas em preferências.
 */
class LyricsStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("aurora_lyrics", Context.MODE_PRIVATE)
    private val dir = File(appContext.filesDir, "lyrics").apply { mkdirs() }

    private fun file(id: Long) = File(dir, "$id.txt")

    // ---------- Leitura ----------

    suspend fun load(track: Track): LyricsState = withContext(Dispatchers.IO) {
        var raw = raw(track.id)
        var source = prefs.getString("src_${track.id}", null) ?: "salva no aparelho"
        if (raw == null && !prefs.getBoolean("skip_${track.id}", false)) {
            val beside = track.lrcUri?.let { readText(it) } // .lrc ao lado do áudio (lido ao vivo)
            if (beside != null) {
                raw = beside
                source = "arquivo .lrc da pasta"
            } else {
                raw = findInFolder(track)
                if (raw != null) {
                    source = "pasta de letras"
                    save(track.id, raw, source)
                } else if (track.uri.scheme == "aurora") {
                    // Música online: letra sincronizada do LRCLIB (fica salva depois da primeira vez).
                    raw = LrcLib.find(track.title, track.artist, (track.durationMs / 1000).toInt())
                    if (raw != null) {
                        source = "LRCLIB"
                        save(track.id, raw, source)
                    }
                }
            }
        }
        if (raw == null) return@withContext LyricsState.None
        val doc = LrcParser.parse(raw)
        if (doc.lines.isEmpty()) LyricsState.None else LyricsState.Found(doc, source)
    }

    fun raw(id: Long): String? = runCatching { file(id).takeIf { it.exists() }?.readText() }.getOrNull()

    // ---------- Escrita ----------

    fun save(id: Long, text: String, source: String) {
        val clean = text.trim()
        if (clean.isEmpty()) {
            delete(id)
            return
        }
        runCatching { file(id).writeText(clean) }
        prefs.edit()
            .putString("src_$id", source)
            .putLong("at_$id", System.currentTimeMillis())
            .remove("skip_$id")
            .apply()
    }

    /** Remove e impede que a pasta de letras a traga de volta automaticamente. */
    fun delete(id: Long) {
        runCatching { file(id).delete() }
        prefs.edit().remove("src_$id").remove("at_$id").putBoolean("skip_$id", true).apply()
    }

    fun clearSkip(id: Long) = prefs.edit().remove("skip_$id").apply()

    // ---------- Ajustes por faixa / globais ----------

    fun offset(id: Long): Int = prefs.getInt("off_$id", 0)
    fun setOffset(id: Long, ms: Int) = prefs.edit().putInt("off_$id", ms).apply()

    fun fontSp(): Int = prefs.getInt("fontSp", 26)
    fun setFontSp(sp: Int) = prefs.edit().putInt("fontSp", sp.coerceIn(18, 40)).apply()

    fun setFolder(uri: Uri) = prefs.edit().putString("folder", uri.toString()).apply()
    fun hasFolder(): Boolean = prefs.getString("folder", null) != null

    // ---------- Arquivos do usuário ----------

    /** Lê um arquivo de texto (até 1 MB). UTF-8; se não for UTF-8 válido, tenta Latin-1. */
    suspend fun readText(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@runCatching null
            if (bytes.size > 1_000_000) return@runCatching null
            try {
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString()
            } catch (e: CharacterCodingException) {
                String(bytes, Charsets.ISO_8859_1)
            }
        }.getOrNull()
    }

    /** Procura só no nível principal da pasta escolhida (não entra em subpastas). */
    private suspend fun findInFolder(track: Track): String? {
        val tree = prefs.getString("folder", null)?.let { Uri.parse(it) } ?: return null
        val wanted = buildList {
            add("${track.title}.lrc")
            track.artist?.let {
                add("$it - ${track.title}.lrc")
                add("${track.title} - $it.lrc")
            }
        }.map { it.lowercase() }.toSet()

        val found: Uri? = runCatching {
            val docId = DocumentsContract.getTreeDocumentId(tree)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
            appContext.contentResolver.query(
                children,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                ),
                null, null, null,
            )?.use { c ->
                var hit: Uri? = null
                while (hit == null && c.moveToNext()) {
                    val name = c.getString(1)?.lowercase() ?: continue
                    if (name in wanted) hit = DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0))
                }
                hit
            }
        }.getOrNull()

        return found?.let { readText(it) }
    }
}

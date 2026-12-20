package com.aurora.music.library

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator

/** Varredura das músicas do aparelho via MediaStore (sem copiar nada). */
class MediaStoreRepository(private val context: Context) {

    suspend fun loadTracks(): List<Track> = withContext(Dispatchers.IO) {
        val collection = if (Build.VERSION.SDK_INT >= 29) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"

        val result = ArrayList<Track>()
        try {
            // Sem sortOrder: o Android 10+ recusa "COLLATE LOCALIZED" e derrubava o app.
            context.contentResolver.query(collection, projection, selection, null, null)?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    result += Track(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        title = c.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Faixa sem título",
                        artist = c.getString(artistCol).cleanUnknown(),
                        album = c.getString(albumCol).cleanUnknown(),
                        albumId = c.getLong(albumIdCol),
                        durationMs = c.getLong(durCol),
                    )
                }
            }
        } catch (_: Exception) {
            // Biblioteca vazia é melhor que um crash; a tela mostra "nenhuma música".
        }

        val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }
        result.sortWith { a, b -> collator.compare(a.title, b.title) }
        result
    }

    companion object {
        /** Permissão de áudio correta para a versão do Android. */
        fun requiredPermission(): String =
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
            else Manifest.permission.READ_EXTERNAL_STORAGE
    }
}

private fun String?.cleanUnknown(): String? =
    this?.takeIf { it.isNotBlank() && it != "<unknown>" }

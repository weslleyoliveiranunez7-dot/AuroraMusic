package com.aurora.music.library

import android.net.Uri

/** Faixa da pasta escolhida. [coverUri] é um arquivo local pequeno; [lrcUri] é o .lrc ao lado do áudio. */
data class Track(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String?,
    val album: String?,
    val durationMs: Long,
    val coverUri: Uri? = null,
    val lrcUri: Uri? = null,
    /** Data de modificação do arquivo (ms); 0 se desconhecida (ex.: faixa online). */
    val addedAt: Long = 0L,
    /** Gênero como está na tag do arquivo (pode vir como "Rock/Pop" ou "(13)"). */
    val genre: String? = null,
) {
    val artworkUri: Uri? get() = coverUri

    /** Texto minúsculo pré-calculado: a busca vira um simples `contains`. */
    val searchKey: String = "$title ${artist.orEmpty()} ${album.orEmpty()}".lowercase()
}

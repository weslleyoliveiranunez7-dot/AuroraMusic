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
) {
    val artworkUri: Uri? get() = coverUri

    /** Texto minúsculo pré-calculado: a busca vira um simples `contains`. */
    val searchKey: String = "$title ${artist.orEmpty()} ${album.orEmpty()}".lowercase()
}

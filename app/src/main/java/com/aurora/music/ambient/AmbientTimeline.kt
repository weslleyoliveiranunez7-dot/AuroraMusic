package com.aurora.music.ambient

import com.aurora.music.lyrics.LyricLine
import com.aurora.music.lyrics.LyricsDoc

data class AmbientWord(val startMs: Long, val text: String)

/** [endMs] = início da próxima linha (ou fim da música). Linha vazia = pausa instrumental. */
data class AmbientLine(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val words: List<AmbientWord>,
)

/**
 * Linha do tempo pronta para as animações: toda linha tem lista de palavras com tempo.
 * Se o LRC não traz tempo por palavra, distribui as palavras dentro da linha (proporcional ao tamanho).
 * Só funciona com letra sincronizada; texto simples devolve null.
 * Funções puras (sem Android) para poder testar.
 */
class AmbientTimeline(val lines: List<AmbientLine>) {

    /** [line]/[word] = -1 enquanto não começou. */
    data class Pos(val line: Int = -1, val word: Int = -1)

    fun lineAt(timeMs: Long): Int {
        var lo = 0
        var hi = lines.size - 1
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].startMs <= timeMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }

    fun posAt(timeMs: Long): Pos {
        val li = lineAt(timeMs)
        if (li < 0) return Pos()
        val words = lines[li].words
        var wi = -1
        for (i in words.indices) {
            if (words[i].startMs <= timeMs) wi = i else break
        }
        return Pos(li, wi)
    }

    companion object {
        fun from(doc: LyricsDoc, durationMs: Long): AmbientTimeline? {
            if (!doc.synced || doc.lines.isEmpty()) return null
            val src = doc.lines
            val out = ArrayList<AmbientLine>(src.size)
            for (i in src.indices) {
                val l = src[i]
                val start = l.startMs
                val rawEnd = src.getOrNull(i + 1)?.startMs
                    ?: if (durationMs > start) durationMs else start + 5_000L
                val end = maxOf(rawEnd, start + 1)
                out += AmbientLine(start, end, l.text.trim(), buildWords(l, start, end))
            }
            return AmbientTimeline(out)
        }

        private fun buildWords(l: LyricLine, start: Long, end: Long): List<AmbientWord> {
            val timed = l.words
                .map { AmbientWord(it.startMs, it.text.trim()) }
                .filter { it.text.isNotEmpty() }
            if (timed.isNotEmpty()) return timed

            val parts = l.text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (parts.isEmpty()) return emptyList()

            // Canta as palavras dentro de um trecho razoável (não estica numa pausa longa).
            val span = minOf(end - start, maxOf(1_200L, parts.size * 450L))
            val weights = parts.map { it.length.coerceAtLeast(2) + 1 }
            val total = weights.sum()
            var acc = 0
            return parts.mapIndexed { i, p ->
                val t = start + span * acc / total
                acc += weights[i]
                AmbientWord(t, p)
            }
        }
    }
}

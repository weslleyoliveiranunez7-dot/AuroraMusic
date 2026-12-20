package com.aurora.music.lyrics

/** Linha e palavra ativas (-1 = ainda não começou / sem palavra). */
data class LyricsPos(val line: Int = -1, val word: Int = -1)

/**
 * Funções puras: recebem o tempo (posição do player + ajuste manual) e dizem o que destacar.
 * Quem chama decide quando perguntar; [nextDelayMs] diz quando vale a pena perguntar de novo,
 * evitando polling agressivo.
 */
object LyricsEngine {

    /** Índice da última linha com início <= [timeMs]; -1 antes da primeira. */
    fun lineIndexAt(lines: List<LyricLine>, timeMs: Long): Int {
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

    fun positionAt(doc: LyricsDoc, timeMs: Long): LyricsPos {
        if (!doc.synced) return LyricsPos()
        val li = lineIndexAt(doc.lines, timeMs)
        if (li < 0) return LyricsPos()
        val words = doc.lines[li].words
        var wi = -1
        for (i in words.indices) if (words[i].startMs <= timeMs) wi = i else break
        return LyricsPos(li, wi)
    }

    /** Quanto esperar até a próxima mudança possível (linha ou palavra), entre 30 e 500 ms. */
    fun nextDelayMs(doc: LyricsDoc, timeMs: Long, playing: Boolean): Long {
        if (!playing) return 300L
        val li = lineIndexAt(doc.lines, timeMs)
        var next = Long.MAX_VALUE
        doc.lines.getOrNull(li + 1)?.let { next = minOf(next, it.startMs) }
        doc.lines.getOrNull(li)?.words?.firstOrNull { it.startMs > timeMs }?.let { next = minOf(next, it.startMs) }
        if (next == Long.MAX_VALUE) return 500L
        return (next - timeMs).coerceIn(30L, 500L)
    }
}

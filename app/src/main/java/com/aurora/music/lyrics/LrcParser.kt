package com.aurora.music.lyrics

data class LyricWord(val startMs: Long, val text: String)

/** [words] só vem preenchido em LRC "enhanced" (tempo por palavra). Linha sem tempo tem startMs = 0. */
data class LyricLine(val startMs: Long, val text: String, val words: List<LyricWord> = emptyList())

data class LyricsDoc(val lines: List<LyricLine>, val synced: Boolean)

/**
 * Lê LRC: [mm:ss.xx]linha, vários tempos na mesma linha, [offset:+/-ms],
 * e tempo por palavra no formato <mm:ss.xx>palavra. Sem nenhum tempo, vira texto simples.
 * Tolerante: linhas malformadas viram texto em vez de derrubar o parser.
 */
object LrcParser {
    private val LEADING_TAG = Regex("^\\s*\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?\\]")
    private val WORD_TAG = Regex("<(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?>")
    private val OFFSET_TAG = Regex("^\\s*\\[offset:\\s*([+-]?\\d+)\\s*\\]", RegexOption.IGNORE_CASE)
    private val META_TAG = Regex("^\\s*\\[[A-Za-z#]+:[^\\]]*\\]\\s*$")

    fun parse(raw: String): LyricsDoc {
        val rows = raw.removePrefix("\uFEFF").split("\n").map { it.trimEnd('\r') }
        var offset = 0L
        val timed = ArrayList<LyricLine>()
        val plain = ArrayList<String>()

        for (row in rows) {
            val off = OFFSET_TAG.find(row)
            if (off != null) {
                offset = off.groupValues[1].toLongOrNull() ?: 0L
                continue
            }
            var rest = row
            val stamps = ArrayList<Long>()
            while (true) {
                val m = LEADING_TAG.find(rest) ?: break
                stamps += toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3])
                rest = rest.substring(m.range.last + 1)
            }
            if (stamps.isEmpty()) {
                if (!META_TAG.matches(row)) plain += row.trim()
                continue
            }
            val text = WORD_TAG.replace(rest, "").trim()
            val words = if (stamps.size == 1) parseWords(rest) else emptyList()
            for (s in stamps) timed += LyricLine(s, text, words)
        }

        if (timed.isNotEmpty()) {
            val lines = timed.sortedBy { it.startMs }.map { l ->
                LyricLine(
                    startMs = (l.startMs - offset).coerceAtLeast(0L),
                    text = l.text,
                    words = l.words.map { w -> LyricWord((w.startMs - offset).coerceAtLeast(0L), w.text) },
                )
            }
            return LyricsDoc(lines, synced = true)
        }

        val trimmed = plain.dropWhile { it.isEmpty() }.dropLastWhile { it.isEmpty() }
        return LyricsDoc(trimmed.map { LyricLine(0L, it) }, synced = false)
    }

    private fun parseWords(rest: String): List<LyricWord> {
        val matches = WORD_TAG.findAll(rest).toList()
        if (matches.isEmpty()) return emptyList()
        val lead = rest.substring(0, matches[0].range.first)
        val out = ArrayList<LyricWord>()
        matches.forEachIndexed { i, m ->
            val end = if (i + 1 < matches.size) matches[i + 1].range.first else rest.length
            var seg = rest.substring(m.range.last + 1, end)
            if (i == 0) seg = lead + seg
            if (seg.isNotEmpty()) {
                out += LyricWord(toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3]), seg)
            }
        }
        return out
    }

    private fun toMs(min: String, sec: String, frac: String): Long {
        val fracMs = when (frac.length) {
            0 -> 0L
            1 -> frac.toLong() * 100
            2 -> frac.toLong() * 10
            else -> frac.take(3).toLong()
        }
        return min.toLong() * 60_000L + sec.toLong() * 1_000L + fracMs
    }
}

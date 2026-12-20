package com.aurora.music.smart

import com.aurora.music.library.Track
import java.text.Normalizer

/**
 * Playlists inteligentes por GÊNERO (tag do arquivo) e por HUMOR.
 *
 * O humor é uma estimativa: o app não analisa o áudio, ele olha o gênero da tag e palavras do
 * título/álbum (ex.: "amor", "party", "saudade"). Uma música pode cair em mais de um humor.
 * Tudo neste arquivo é novo da Fase 8 — fica junto de propósito (um arquivo só).
 */
object SmartMoods {
    private const val MIN_TRACKS = 3
    private const val MAX_GENRES = 10

    private class Mood(
        val id: String,
        val name: String,
        val description: String,
        val genreWords: List<String>,
        val textWords: List<String>,
    )

    private val moods = listOf(
        Mood(
            "animar", "Para animar", "Energia lá em cima",
            listOf("rock", "metal", "punk", "hardcore", "dance", "electro", "eletron", "house", "techno", "trance", "edm",
                "funk", "hiphop", "rap", "trap", "drumandbass", "bass", "reggaeton", "grunge", "ska", "hard"),
            listOf("energy", "energia", "power", "fire", "bora", "pump", "wild", "loud"),
        ),
        Mood(
            "relaxar", "Para relaxar", "Som tranquilo para desacelerar",
            listOf("ambient", "chill", "lounge", "lofi", "newage", "classic", "classica", "jazz", "bossa", "acoustic",
                "acustic", "easylistening", "soft", "relax", "meditat", "instrumental", "piano"),
            listOf("relax", "calm", "calma", "chill", "sleep", "dormir", "soft", "quiet", "peace", "paz"),
        ),
        Mood(
            "focar", "Para focar", "Instrumental e sem distração",
            listOf("instrumental", "classic", "classica", "ambient", "lofi", "piano", "soundtrack", "trilha", "score",
                "postrock", "newage", "study", "focus"),
            listOf("study", "estudo", "focus", "foco", "concentr", "instrumental"),
        ),
        Mood(
            "romantico", "Romântico", "Para ouvir a dois",
            listOf("romantic", "love", "amor", "rnb", "soul", "bolero", "ballad", "serenata", "sertanejo"),
            listOf("love", "amor", "paixao", "coracao", "heart", "kiss", "beijo", "teamo", "darling", "querida", "meuamor"),
        ),
        Mood(
            "festa", "Festa", "Para animar o rolê",
            listOf("party", "festa", "baile", "funk", "pagode", "samba", "axe", "forro", "reggaeton", "dance",
                "carnaval", "eurodance", "disco", "pop"),
            listOf("party", "festa", "baile", "dance", "danca", "rebola", "carnaval", "noite", "night"),
        ),
        Mood(
            "nostalgia", "Saudade e nostalgia", "Para lembrar de outros tempos",
            listOf("blues", "oldies", "retro", "sofrencia", "70s", "80s", "90s", "country", "folk"),
            listOf("saudade", "triste", "sad", "chorar", "lagrima", "tears", "cry", "alone", "sozinho", "solidao",
                "goodbye", "adeus", "memories", "lembranca", "yesterday", "ontem"),
        ),
    )

    fun build(catalog: List<Track>): List<SmartPlaylist> {
        val out = ArrayList<SmartPlaylist>()

        // ----- Humores (um passe por faixa)
        val buckets = HashMap<String, MutableList<Track>>()
        for (t in catalog) {
            val genreKeys = genres(t.genre).map { it.first }
            val text = squash("${t.title} ${t.album.orEmpty()}")
            for (m in moods) {
                val byGenre = genreKeys.any { g -> m.genreWords.any { g.contains(it) } }
                val byText = m.textWords.any { text.contains(it) }
                if (byGenre || byText) buckets.getOrPut(m.id) { ArrayList() }.add(t)
            }
        }
        for (m in moods) {
            val list = buckets[m.id].orEmpty()
            if (list.size >= MIN_TRACKS) out += SmartPlaylist("mood:${m.id}", SmartKind.MOOD, m.name, m.description, list)
        }

        // ----- Gêneros (os mais comuns da sua pasta)
        val display = HashMap<String, String>()
        val byGenre = HashMap<String, MutableList<Track>>()
        for (t in catalog) {
            for ((key, name) in genres(t.genre)) {
                display.putIfAbsent(key, name)
                byGenre.getOrPut(key) { ArrayList() }.add(t)
            }
        }
        byGenre.entries
            .filter { it.value.size >= MIN_TRACKS }
            .sortedByDescending { it.value.size }
            .take(MAX_GENRES)
            .forEach { (key, list) ->
                val name = display.getValue(key)
                out += SmartPlaylist("genre:$key", SmartKind.GENRE, name, "Gênero: $name", list)
            }
        return out
    }

    /** Gêneros de uma tag: separa "Rock/Pop", traduz códigos ID3 como "(13)" e junta grafias iguais. Retorna (chave, nome). */
    fun genres(raw: String?): List<Pair<String, String>> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(';', '/', ',', '\u0000')
            .mapNotNull { part ->
                var s = part.trim()
                Regex("^\\(?(\\d{1,3})\\)?(.*)$").matchEntire(s)?.let { m ->
                    val rest = m.groupValues[2].trim()
                    s = if (rest.isNotEmpty()) rest else ID3.getOrNull(m.groupValues[1].toInt()) ?: ""
                }
                val key = squash(s)
                if (key.isEmpty() || key == "other" || key == "unknown" || key == "outros") null else key to titleCase(s)
            }
            .distinctBy { it.first }
    }

    /** Minúsculas, sem acento e só letras/números: "Hip-Hop", "hip hop" e "HipHop" viram "hiphop". */
    private fun squash(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .filter { it.isLetterOrDigit() }

    private fun titleCase(s: String): String =
        s.trim().split(' ').filter { it.isNotEmpty() }
            .joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.titlecase() } }

    // Tabela padrão de gêneros ID3v1 (0..79).
    private val ID3 = listOf(
        "Blues", "Classic Rock", "Country", "Dance", "Disco", "Funk", "Grunge", "Hip-Hop", "Jazz", "Metal",
        "New Age", "Oldies", "Other", "Pop", "R&B", "Rap", "Reggae", "Rock", "Techno", "Industrial",
        "Alternative", "Ska", "Death Metal", "Pranks", "Soundtrack", "Euro-Techno", "Ambient", "Trip-Hop", "Vocal", "Jazz+Funk",
        "Fusion", "Trance", "Classical", "Instrumental", "Acid", "House", "Game", "Sound Clip", "Gospel", "Noise",
        "Alternative Rock", "Bass", "Soul", "Punk", "Space", "Meditative", "Instrumental Pop", "Instrumental Rock", "Ethnic", "Gothic",
        "Darkwave", "Techno-Industrial", "Electronic", "Pop-Folk", "Eurodance", "Dream", "Southern Rock", "Comedy", "Cult", "Gangsta",
        "Top 40", "Christian Rap", "Pop/Funk", "Jungle", "Native American", "Cabaret", "New Wave", "Psychedelic", "Rave", "Showtunes",
        "Trailer", "Lo-Fi", "Tribal", "Acid Punk", "Acid Jazz", "Polka", "Retro", "Musical", "Rock & Roll", "Hard Rock",
    )
}

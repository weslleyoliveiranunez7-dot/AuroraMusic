package com.aurora.music.smart

import com.aurora.music.library.Track
import kotlin.math.ln
import kotlin.random.Random

/** Uma reprodução registrada no histórico. */
data class Play(val trackId: Long, val playedAt: Long)

enum class SmartKind { MIX, TOP, REDISCOVER, UNPLAYED, NEW, SHORT, LONG, ARTIST, MOOD, GENRE }

/** Playlist que se monta sozinha a partir de regras (histórico, curtidas, duração, data...). */
data class SmartPlaylist(
    val id: String,
    val kind: SmartKind,
    val name: String,
    val description: String,
    val tracks: List<Track>,
)

/**
 * Gera as playlists inteligentes. Tudo é calculado na hora a partir do que o app já guarda:
 * biblioteca, curtidas e histórico. Nada novo é salvo no aparelho.
 */
object SmartPlaylists {
    private const val MIN_TRACKS = 3
    private const val DAY_MS = 86_400_000L
    private const val SHORT_MS = 3 * 60_000L
    private const val LONG_MS = 6 * 60_000L

    /**
     * @param catalog músicas da pasta (para regras que olham o acervo todo)
     * @param lookup  todas as faixas conhecidas por id, inclusive online (para regras de histórico)
     * @param favorites ids curtidos
     * @param plays histórico completo
     * @param now agora, em ms
     */
    fun build(
        catalog: List<Track>,
        lookup: Map<Long, Track>,
        favorites: Set<Long>,
        plays: List<Play>,
        now: Long,
    ): List<SmartPlaylist> {
        if (catalog.isEmpty()) return emptyList()

        val counts = HashMap<Long, Int>()
        val last = HashMap<Long, Long>()
        for (p in plays) {
            counts[p.trackId] = (counts[p.trackId] ?: 0) + 1
            if (p.playedAt > (last[p.trackId] ?: 0L)) last[p.trackId] = p.playedAt
        }
        val day = now / DAY_MS
        val out = ArrayList<SmartPlaylist>()

        fun add(id: String, kind: SmartKind, name: String, desc: String, list: List<Track>) {
            if (list.size >= MIN_TRACKS) out += SmartPlaylist(id, kind, name, desc, list)
        }

        // 1) Mix do dia: muda a cada dia; curtidas e mais ouvidas pesam mais, mas entra novidade também.
        val rnd = Random(day)
        val mix = catalog
            .map { t ->
                val weight = 1.0 + (if (t.id in favorites) 3.0 else 0.0) + minOf(counts[t.id] ?: 0, 8) * 0.4
                // Sorteio ponderado (Efraimidis-Spirakis): menor chave = mais chance de entrar.
                t to (-ln(rnd.nextDouble().coerceAtLeast(1e-12)) / weight)
            }
            .sortedBy { it.second }
            .take(30).map { it.first }
        add("mix", SmartKind.MIX, "Mix do dia", "Muda todo dia: suas curtidas e mais ouvidas com um pouco de novidade", mix)

        // 2) Mais tocadas
        val top = counts.entries.sortedByDescending { it.value }.mapNotNull { lookup[it.key] }.take(50)
        add("top", SmartKind.TOP, "Mais tocadas", "As que você mais ouviu", top)

        // 3) Redescobrir: curtidas ou muito ouvidas que não toca há mais de 30 dias
        val cutoff = now - 30 * DAY_MS
        val rediscover = catalog
            .filter { t ->
                val c = counts[t.id] ?: 0
                (t.id in favorites || c >= 2) && (last[t.id] ?: 0L) < cutoff
            }
            .sortedWith(compareByDescending<Track> { it.id in favorites }.thenByDescending { counts[it.id] ?: 0 })
            .take(50)
        add("rediscover", SmartKind.REDISCOVER, "Redescobrir", "Curtidas e queridinhas que você não toca há mais de 30 dias", rediscover)

        // 4) Nunca tocadas (embaralhadas por dia, para não ser sempre a mesma ordem)
        val unplayed = catalog.filter { (counts[it.id] ?: 0) == 0 }.shuffled(Random(day + 1)).take(100)
        add("unplayed", SmartKind.UNPLAYED, "Nunca tocadas", "Músicas da sua pasta que ainda não passaram por aqui", unplayed)

        // 5) Novidades: arquivos mais recentes da pasta
        val fresh = catalog.filter { it.addedAt > 0 }.sortedByDescending { it.addedAt }.take(50)
        add("new", SmartKind.NEW, "Novidades", "Os arquivos mais recentes da sua pasta", fresh)

        // 6) Por duração
        val short = catalog.filter { it.durationMs in 1 until SHORT_MS }.shuffled(Random(day + 2)).take(100)
        add("short", SmartKind.SHORT, "Até 3 minutos", "Músicas curtinhas", short)
        val long = catalog.filter { it.durationMs >= LONG_MS }.sortedByDescending { it.durationMs }.take(100)
        add("long", SmartKind.LONG, "6 minutos ou mais", "Para ouvir sem pressa", long)

        // 7) Mix dos artistas que você mais ouve (ou, sem histórico, com mais músicas)
        val byArtist = catalog.filter { !it.artist.isNullOrBlank() }.groupBy { it.artist!! }
        byArtist.entries
            .map { (artist, list) -> Triple(artist, list, list.sumOf { counts[it.id] ?: 0 }) }
            .filter { it.second.size >= MIN_TRACKS }
            .sortedWith(compareByDescending<Triple<String, List<Track>, Int>> { it.third }.thenByDescending { it.second.size })
            .take(3)
            .forEach { (artist, list, _) ->
                add(
                    "artist:$artist", SmartKind.ARTIST, "Mix $artist", "Só $artist",
                    list.sortedByDescending { counts[it.id] ?: 0 }.take(50),
                )
            }

        // 8) Humor e gêneros (ver SmartMoods.kt)
        out += SmartMoods.build(catalog)
        return out
    }
}

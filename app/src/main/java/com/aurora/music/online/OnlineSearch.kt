package com.aurora.music.online

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aurora.music.lyrics.LyricsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Busca no YouTube + filtro de "só música" + verificação de letra sincronizada (LRCLIB).
 * Quando a letra é encontrada ela já é salva no app, então abre instantânea no player.
 */
class OnlineSearch(context: Context, private val scope: CoroutineScope) {
    var items by mutableStateOf<List<OnlineTrack>>(emptyList()); private set
    var loading by mutableStateOf(false); private set
    var checking by mutableStateOf(false); private set
    var message by mutableStateOf<String?>(null); private set
    val synced = mutableStateMapOf<String, Boolean>()

    private val lyrics = LyricsStore(context)
    private val gate = Semaphore(4)
    private var job: Job? = null

    /** O que a lista mostra: com "letra sincronizada" ligado, só quem tem letra com tempo. */
    fun visible(): List<OnlineTrack> =
        if (OnlineSettings.syncedOnly) items.filter { synced[it.id] == true } else items

    fun search(raw: String) {
        val q = raw.trim()
        job?.cancel()
        items = emptyList()
        synced.clear()
        message = null
        checking = false
        if (q.isEmpty()) { loading = false; return }
        loading = true
        job = scope.launch {
            val music = OnlineSettings.musicOnly
            // catálogo de músicas aparece primeiro; a busca de vídeos completa depois
            val musicas = withContext(Dispatchers.IO) { YouTubeMusic.buscar(q) }
            if (musicas.isNotEmpty()) { items = musicas; loading = false }
            val first = withContext(Dispatchers.IO) { YouTube.search(q) }
            loading = false
            if (first == null && musicas.isEmpty()) {
                message = "Não consegui buscar agora. Confira a internet e tente de novo."
                return@launch
            }
            items = (musicas + prepare(first.orEmpty(), music)).distinctBy { it.id }
            if (items.isEmpty()) { message = "Nada encontrado."; return@launch }
            if (!OnlineSettings.syncedOnly) return@launch
            checking = true
            verify(items)
            // Poucas com letra? amplia a busca com variações que costumam achar a faixa original.
            for (extra in listOf("$q official audio", "$q letra")) {
                if (synced.values.count { it } >= 8) break
                val more = withContext(Dispatchers.IO) { YouTube.search(extra) } ?: continue
                val fresh = prepare(more, music).filter { n -> items.none { it.id == n.id } }
                items = items + fresh
                verify(fresh)
            }
            checking = false
        }
    }

    /** Chamado ao ligar "letra sincronizada" depois de já ter resultados. */
    fun recheck() {
        if (!OnlineSettings.syncedOnly || items.isEmpty()) return
        scope.launch {
            checking = true
            verify(items)
            checking = false
        }
    }

    private fun prepare(list: List<OnlineTrack>, music: Boolean): List<OnlineTrack> =
        if (!music) list
        else list.mapNotNull { t -> Clean.musicScore(t)?.let { t to it } }.sortedByDescending { it.second }.map { it.first }

    private suspend fun verify(list: List<OnlineTrack>) {
        coroutineScope {
            list.filter { it.id !in synced }.map { t ->
                async(Dispatchers.IO) {
                    gate.withPermit {
                        val lrc = LrcLib.find(t.title, t.artist, t.seconds)
                        if (lrc != null) lyrics.save(t.trackId, lrc, "LRCLIB")
                        synced[t.id] = lrc != null
                    }
                }
            }.awaitAll()
        }
    }
}

package com.aurora.music.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aurora.music.library.Track
import com.aurora.music.online.OnlineStore
import com.aurora.music.online.YouTube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val Track.local: Boolean get() = uri.scheme != "aurora"

/** Ícone mostrado só nas músicas guardadas no aparelho. */
@Composable
fun SeloLocal(t: Track) {
    if (t.local) Icon(Icons.Rounded.PhoneAndroid, "No aparelho", tint = Color(0xFF9E9E9E), modifier = Modifier.padding(end = 4.dp).size(14.dp))
}

/** Locais primeiro (aparecem na hora), depois as online que ainda não estão na lista. */
fun juntar(locais: List<Track>, online: List<Track>): List<Track> {
    val nomes = locais.map { it.title.trim().lowercase() to it.artist?.trim()?.lowercase() }.toSet()
    return (locais + online.filter { (it.title.trim().lowercase() to it.artist?.trim()?.lowercase()) !in nomes }).distinctBy { it.id }
}

/** Busca online com espera curta. O segundo valor diz se ainda está procurando. */
@Composable
fun buscaOnline(q: String): Pair<List<Track>, Boolean> {
    var achadas by remember { mutableStateOf<List<Track>>(emptyList()) }
    var buscando by remember { mutableStateOf(false) }
    LaunchedEffect(q) {
        achadas = emptyList()
        buscando = q.length >= 2
        if (!buscando) return@LaunchedEffect
        delay(450)
        val lista = withContext(Dispatchers.IO) { runCatching { YouTube.search(q) }.getOrNull() }.orEmpty().take(20)
        OnlineStore.register(lista)
        achadas = lista.map { OnlineStore.toTrack(it) }
        buscando = false
        // capas em segundo plano, sem segurar a lista
        launch(Dispatchers.IO) { lista.forEach { OnlineStore.ensureThumb(it.id, false) } }
    }
    return achadas to buscando
}

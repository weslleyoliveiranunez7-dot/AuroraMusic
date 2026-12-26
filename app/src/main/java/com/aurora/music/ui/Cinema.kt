package com.aurora.music.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aurora.music.ui.addons.*

/** Início com filmes e séries dos addons: Top 10 e sugestões. */
@Composable
internal fun InicioCinema() {
    val context = LocalContext.current
    remember { AddonStore.init(context); LibraryStore.init(context) }
    val abrir = { m: Meta -> Seguinte.abrir = m }
    if (AddonStore.addons.isEmpty()) {
        Text("Para ver filmes aqui, adicione um addon em Vídeos > Filmes e TV.", color = Color.Gray, modifier = Modifier.padding(16.dp))
        return
    }
    val sugestoes by produceState(emptyList<Meta>(), AddonStore.addons.size) {
        value = runCatching {
            AddonStore.addons.flatMap { a -> a.catalogs.filter { !it.needsExtra && (it.type == "movie" || it.type == "series") }.take(2).map { a to it } }
                .take(4).flatMap { (a, c) -> runCatching { AddonStore.catalog(a, c).drop(10).take(12) }.getOrDefault(emptyList()) }
                .distinctBy { it.id }.shuffled().take(20)
        }.getOrDefault(emptyList())
    }
    Column {
        Top10("movie", abrir)
        Top10("series", abrir)
        if (sugestoes.isNotEmpty()) {
            TituloFileira("Sugestões para você")
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sugestoes, key = { it.id }) { m -> CapaSalva(m) { abrir(m) } }
            }
        }
    }
}

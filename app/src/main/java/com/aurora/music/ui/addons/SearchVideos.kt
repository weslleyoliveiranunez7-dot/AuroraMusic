package com.aurora.music.ui.addons

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aurora.music.ui.theme.Sp
import kotlinx.coroutines.delay

/** Filmes, séries e animes dos addons do perfil, usando o mesmo campo da busca. */
@Composable
fun VideoResults(query: String) {
    val context = LocalContext.current
    remember { Profiles.init(context); AddonStore.init(context); LibraryStore.init(context); Extras.init(context); Sync.init(context); Servers.init(context); Downloads.init(context) }
    LaunchedEffect(Unit) { runCatching { AddonStore.installDefaults() } }
    var settled by remember { mutableStateOf(query) }
    LaunchedEffect(query) { delay(600); settled = query }
    var open by remember { mutableStateOf<Meta?>(null) }
    BackHandler(open != null) { open = null }
    val current = open
    when {
        current != null -> Details(current, null) { open = null }
        settled.isEmpty() -> Text("Digite o nome de um filme, série ou anime.", color = Sp.Dim, modifier = Modifier.padding(16.dp))
        else -> LazyColumn(Modifier.fillMaxSize()) {
            AddonStore.addons.forEach { a ->
                items(a.catalogs.filter { it.search }) { c -> CatalogRow(a, c, settled) { open = it } }
            }
        }
    }
}

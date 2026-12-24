package com.aurora.music.ui.addons

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun t(id: String, name: String, type: String = "series") =
    Meta(id, type, name, "https://images.metahub.space/poster/medium/$id/img")
private fun f(id: String, name: String) = t(id, name, "movie")

/** Listas escolhidas à mão: no Kids nada entra por busca automática. */
private val KIDS = listOf(
    "Desenhos favoritos" to listOf(t("tt7678620", "Bluey"), t("tt0426769", "Peppa Pig"), t("tt3121722", "Patrulha Canina"),
        t("tt0206512", "Bob Esponja"), t("tt0168366", "Pokémon")),
    "Filmes para a família" to listOf(f("tt0114709", "Toy Story"), f("tt2294629", "Frozen"), f("tt3521164", "Moana"),
        f("tt6718170", "Super Mario Bros."), f("tt2293640", "Minions"), f("tt0441773", "Kung Fu Panda"),
        f("tt0126029", "Shrek"), f("tt0096283", "Meu Amigo Totoro")),
)
private val ANIME = listOf(
    "Animes populares" to listOf(t("tt0409591", "Naruto"), t("tt0388629", "One Piece"), t("tt0214341", "Dragon Ball Z"),
        t("tt9335498", "Demon Slayer"), t("tt12343534", "Jujutsu Kaisen"), t("tt2560140", "Attack on Titan"),
        t("tt5626028", "My Hero Academia"), t("tt13706018", "Spy x Family"), t("tt0877057", "Death Note")),
    "Filmes de anime" to listOf(f("tt0245429", "A Viagem de Chihiro"), f("tt5311514", "Your Name"), f("tt0096283", "Meu Amigo Totoro")),
)

@Composable
fun SpecialArea(kids: Boolean, onExit: () -> Unit) {
    val context = LocalContext.current
    remember { Profiles.init(context); AddonStore.init(context); LibraryStore.init(context); Extras.init(context); Sync.init(context); Servers.init(context); Downloads.init(context) }
    LaunchedEffect(Unit) { runCatching { AddonStore.installDefaults() } }
    var open by remember { mutableStateOf<Meta?>(null) }
    BackHandler { if (open != null) open = null else onExit() }
    val top = if (kids) Color(0xFF1565C0) else Color(0xFF4A148C)

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, Color.Black))).systemBarsPadding()) {
        val current = open
        if (current != null) Details(current, null) { open = null }
        else LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            item {
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Text(if (kids) "Panda Kids" else "Anime", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                    TextButton(onClick = onExit) { Text("Sair", color = Color.White) }
                }
            }
            if (kids) item { com.aurora.music.ui.cloud.PokiRow(true) }
            items(if (kids) KIDS else ANIME) { (title, list) ->
                Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { items(list) { m -> Poster(m) { open = m } } }
            }
        }
    }
    Playing.request?.let { r -> AddonPlayer(r) { Playing.request = null } }
}

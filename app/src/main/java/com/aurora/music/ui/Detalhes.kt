package com.aurora.music.ui

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.aurora.music.library.Track

/** Avaliações por perfil: -1 não gostei, 1 gostei, 2 amei. */
object Avaliacao {
    var notas by mutableStateOf<Map<String, Int>>(emptyMap())
        private set

    private fun prefs(c: Context) = c.getSharedPreferences(com.aurora.music.ui.addons.Profiles.name("avaliacoes"), Context.MODE_PRIVATE)

    fun carregar(c: Context) {
        notas = prefs(c).all.mapNotNull { (k, v) -> (v as? Int)?.let { k to it } }.toMap()
    }

    fun nota(t: Track) = notas[t.id.toString()] ?: 0

    fun avaliar(c: Context, t: Track, n: Int) {
        val nova = if (nota(t) == n) 0 else n
        prefs(c).edit().putInt(t.id.toString(), nova).apply()
        notas = notas + (t.id.toString() to nova)
    }
}

/** Qual faixa está com a janela de detalhes aberta. */
object Detalhes {
    var faixa by mutableStateOf<Track?>(null)
}

@Composable
internal fun JanelaDetalhes(tracks: List<Track>, onPlay: (List<Track>, Int) -> Unit) {
    val t = Detalhes.faixa ?: return
    val c = androidx.compose.ui.platform.LocalContext.current
    val parecidas = remember(t.id, tracks) {
        tracks.filter { it.id != t.id && (it.artist == t.artist || (t.genre != null && it.genre == t.genre)) }.take(12)
    }
    Dialog(onDismissRequest = { Detalhes.faixa = null }) {
        Column(Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF181818)).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally)) { TrackArtwork(t, 220.dp, 8.dp) }
            Text(t.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 12.dp))
            Text(listOfNotNull(t.artist, t.album, t.genre).joinToString("\n"), color = Color.LightGray, fontSize = 13.sp)
            TextButton(
                onClick = { Detalhes.faixa = null; onPlay(listOf(t) + parecidas, 0) },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).tvFocus().clip(RoundedCornerShape(4.dp)).background(Color.White),
            ) { Text("▶  Tocar", color = Color.Black, fontWeight = FontWeight.Bold) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf(-1 to "👎 Não gostei", 1 to "👍 Gostei", 2 to "❤ Amei").forEach { (n, nome) ->
                    TextButton(onClick = { Avaliacao.avaliar(c, t, n) }, modifier = Modifier.tvFocus()) {
                        Text(nome, color = if (Avaliacao.nota(t) == n) Color(0xFFE50914) else Color.White, fontSize = 12.sp)
                    }
                }
            }
            if (parecidas.isNotEmpty()) {
                Text("Títulos semelhantes", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(parecidas) { _, p ->
                        Box(Modifier.tvFocus().clickable { Detalhes.faixa = p }) { TrackArtwork(p, 88.dp, 6.dp) }
                    }
                }
            }
        }
    }
}

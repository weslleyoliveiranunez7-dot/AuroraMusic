package com.aurora.music.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aurora.music.data.MusicRepository
import com.aurora.music.online.OnlineStore
import com.aurora.music.online.OnlineTrack
import com.aurora.music.online.YouTube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object ImportarPlaylist { var aberto by mutableStateOf(false) }

/** Importa um link de playlist do YouTube (Music) ou uma lista "Artista - Música", uma por linha. */
@Composable
fun JanelaImportar(repository: MusicRepository) {
    if (!ImportarPlaylist.aberto) return
    val scope = rememberCoroutineScope()
    var nome by remember { mutableStateOf("") }
    var texto by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var ocupado by remember { mutableStateOf(false) }
    val fechar = { ImportarPlaylist.aberto = false }

    suspend fun importar() {
        var titulo: String? = null
        val id = Regex("[?&]list=([A-Za-z0-9_-]+)").find(texto)?.groupValues?.get(1)
        val faixas = ArrayList<OnlineTrack>()
        if (id != null) {
            status = "Lendo a playlist..."
            val dados = withContext(Dispatchers.IO) { YouTube.playlist(id) }
            titulo = dados?.title
            faixas += dados?.tracks.orEmpty()
        } else {
            val linhas = texto.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(200)
            linhas.forEachIndexed { n, linha ->
                status = "Procurando ${n + 1} de ${linhas.size}..."
                withContext(Dispatchers.IO) { YouTube.search(linha)?.firstOrNull() }?.let { faixas += it }
            }
        }
        if (faixas.isEmpty()) { status = "Não encontrei nada. Confira o link (a playlist precisa ser pública) e a internet."; return }
        OnlineStore.register(faixas)
        val playlist = repository.createPlaylist(nome.ifBlank { titulo ?: "Importada" })
        faixas.distinctBy { it.id }.forEach {
            repository.addToPlaylist(playlist, OnlineStore.toTrack(it).id)
            OnlineStore.ensureThumb(it.id, false)
        }
        fechar()
    }

    AlertDialog(
        onDismissRequest = { if (!ocupado) fechar() },
        title = { Text("Importar playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nome, { nome = it }, label = { Text("Nome (opcional)") }, singleLine = true, enabled = !ocupado, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(texto, { texto = it }, label = { Text("Link do YouTube ou Artista - Música") }, minLines = 3, maxLines = 6, enabled = !ocupado, modifier = Modifier.fillMaxWidth())
                if (status.isNotEmpty()) Text(status)
            }
        },
        confirmButton = {
            TextButton(enabled = !ocupado && texto.isNotBlank(), onClick = {
                ocupado = true
                scope.launch { importar(); ocupado = false }
            }) { Text("Importar") }
        },
        dismissButton = { TextButton(enabled = !ocupado, onClick = fechar) { Text("Cancelar") } },
    )
}

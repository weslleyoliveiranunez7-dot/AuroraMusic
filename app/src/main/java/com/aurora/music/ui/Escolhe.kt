package com.aurora.music.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.aurora.music.ui.addons.*
import kotlinx.coroutines.launch

/** Escolhe pra mim: tempo livre + clima = um sorteio do catálogo. */
@Composable
fun Escolhe(onPick: (Meta) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    remember { Profiles.init(context); AddonStore.init(context) }
    var short by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun pick(genre: String) {
        busy = true
        status = "Sorteando…"
        scope.launch {
            val type = if (short) "series" else "movie"
            val all = runCatching {
                AddonStore.installDefaults()
                AddonStore.addons.flatMap { a ->
                    a.catalogs.filter { it.type == type && !it.needsExtra }.take(2).flatMap { AddonStore.catalog(a, it) }
                }
            }.getOrDefault(emptyList()).distinctBy { it.id }.shuffled()
            var found: Meta? = null
            for (m in all.take(15)) {
                if (runCatching { AddonStore.info(m) }.getOrNull()?.genres?.contains(genre, true) == true) { found = m; break }
            }
            busy = false
            val result = found
            if (result == null) status = "Não achei agora. Tente de novo." else onPick(result)
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { com.aurora.music.ui.Escurecer(); Text("Escolhe pra mim") },
        text = {
            Column {
                Row {
                    TextButton(modifier = Modifier.tvFocus(), onClick = { short = true }) { Text(if (short) "● Pouco tempo (série)" else "Pouco tempo (série)") }
                    TextButton(modifier = Modifier.tvFocus(), onClick = { short = false }) { Text(if (short) "Filme" else "● Filme") }
                }
                Text("Qual o clima?")
                listOf("Comedy" to "Quero rir", "Action" to "Ação", "Horror" to "Levar susto", "Family" to "Para a família").forEach { (g, l) ->
                    TextButton(modifier = Modifier.tvFocus(), enabled = !busy, onClick = { pick(g) }) { Text(l) }
                }
                if (status.isNotEmpty()) MascoteAviso(if (busy) Humor.CARREGANDO else Humor.ASSUSTADO, status)
            }
        },
        confirmButton = { TextButton(modifier = Modifier.tvFocus(), onClick = onClose) { Text("Fechar") } },
    )
}

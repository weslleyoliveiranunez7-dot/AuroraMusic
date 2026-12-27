package com.aurora.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sin

/** O que dura a noite toda: pedidos, ranking e a chave do mata-mata. */
class Noite {
    val curtidas = mutableStateMapOf<String, Int>()
    val presentes = mutableStateMapOf<String, Int>()
    val vitorias = mutableStateMapOf<String, Int>()
    fun somar(m: MutableMap<String, Int>, nome: String, n: Int) { if (nome.isNotEmpty()) m[nome] = (m[nome] ?: 0) + n }

    private val pedidos = mutableMapOf<String, String>() // pessoa -> música
    private val comando = Regex("^!m[uú]sica\\s+", RegexOption.IGNORE_CASE)

    fun pedir(id: String, texto: String): Boolean {
        val t = texto.trim()
        val achou = comando.find(t) ?: return false
        val musica = t.substring(achou.range.last + 1).trim().take(40)
        if (musica.length >= 3) pedidos[id] = musica
        return true
    }

    fun proximoPedido(): String? {
        val maisPedida = pedidos.values.groupBy { it.lowercase() }.maxByOrNull { it.value.size } ?: return null
        pedidos.values.removeAll { it.lowercase() == maisPedida.key }
        return maisPedida.value.first()
    }

    var chave by mutableStateOf<List<String>>(emptyList())
        private set
    private val passaram = mutableListOf<String>()
    var campeaoDaChave by mutableStateOf<String?>(null)
        private set

    fun limpar() { curtidas.clear(); presentes.clear(); vitorias.clear(); pedidos.clear() }

    fun zerarChave() { chave = emptyList(); passaram.clear(); campeaoDaChave = null }

    fun montar(sortear: () -> String) {
        if (campeaoDaChave != null) zerarChave()
        if (chave.isEmpty()) chave = List(8) { sortear() }
        else if (passaram.size * 2 == chave.size) { chave = passaram.toList(); passaram.clear() }
    }

    fun duelo() = chave[passaram.size * 2] to chave[passaram.size * 2 + 1]

    fun avancar(nome: String) {
        passaram += nome
        if (chave.size == 2) campeaoDaChave = nome
    }

    fun etapa() = when (chave.size) { 8 -> "Quartas ${passaram.size + 1}/4"; 4 -> "Semifinal ${passaram.size + 1}/2"; else -> "Final" }
}

@Composable
fun Chave(etapa: String, nomes: List<String>) {
    Column(Modifier.padding(horizontal = 20.dp)) {
        Text(etapa, color = Color(0xFFE50914), fontSize = 22.sp, fontWeight = FontWeight.Black)
        nomes.forEachIndexed { i, n ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", color = Color(0xFF777777), fontSize = 30.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(36.dp))
                Text(n, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Moldura vermelha piscando nos últimos 10 segundos. */
@Composable
fun BoxScope.RetaFinal(t: Float) {
    Box(Modifier.fillMaxSize().border(8.dp, Color(0xFFE50914).copy(alpha = .5f + .5f * sin(t * 9f))))
    Text(
        "RETA FINAL · VOTO VALE 2", color = Color.White, fontWeight = FontWeight.Black,
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 58.dp).background(Color(0xFFE50914)).padding(horizontal = 16.dp, vertical = 6.dp),
    )
}

@Composable
fun Ranking(noite: Noite, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Ranking da noite") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                listOf("Venceu mais" to noite.vitorias, "Curtiu mais" to noite.curtidas, "Mais presentes (💎)" to noite.presentes).forEach { (titulo, m) ->
                    Text(titulo, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 10.dp))
                    m.entries.sortedByDescending { it.value }.take(5).forEachIndexed { i, e ->
                        Text("${if (i == 0) "👑" else "${i + 1}."} ${e.key} · ${e.value}")
                    }
                }
            }
        },
        confirmButton = { TextButton(modifier = Modifier.tvFocus(), onClick = onClose) { Text("Fechar") } },
    )
}

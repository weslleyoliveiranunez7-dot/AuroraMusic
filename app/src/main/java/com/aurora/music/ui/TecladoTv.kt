package com.aurora.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Teclado na própria tela, para buscar com o controle remoto sem abrir o teclado do sistema. */
@Composable
fun TecladoTv(texto: String, onTexto: (String) -> Unit, colunas: Int, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(texto.ifEmpty { "Buscar" }, color = if (texto.isEmpty()) Color.Gray else Color.White,
            fontSize = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 8.dp))
        "ABCDEFGHIJKLMNOPQRSTUVWXYZ1234567890".chunked(colunas).forEach { linha ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                linha.forEach { c -> Tecla(c.toString(), Modifier.weight(1f)) { onTexto(texto + c.lowercaseChar()) } }
                repeat(colunas - linha.length) { Spacer(Modifier.weight(1f)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Tecla("Espaço", Modifier.weight(1f)) { onTexto("$texto ") }
            Tecla("⌫", Modifier.weight(1f)) { onTexto(texto.dropLast(1)) }
            Tecla("Limpar", Modifier.weight(1f)) { onTexto("") }
        }
    }
}

@Composable
private fun Tecla(nome: String, modifier: Modifier, onClick: () -> Unit) {
    var foco by remember { mutableStateOf(false) }
    Box(
        modifier.height(36.dp).onFocusChanged { foco = it.isFocused }.clip(RoundedCornerShape(4.dp))
            .background(if (foco) Color.White else Color(0xFF222222)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(nome, color = if (foco) Color.Black else Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

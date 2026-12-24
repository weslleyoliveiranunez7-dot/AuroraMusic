package com.aurora.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Botões por cima do jogo: somem após 3 s e viram um ponto discreto; tocar nele mostra de novo. */
@Composable
fun BotoesSumidos(modifier: Modifier, botoes: @Composable RowScope.() -> Unit) {
    var aberto by remember { mutableStateOf(true) }
    LaunchedEffect(aberto) { if (aberto) { delay(3_000); aberto = false } }
    Row(modifier.padding(6.dp).background(Color.Black.copy(alpha = if (aberto) .45f else .15f), RoundedCornerShape(50))) {
        if (aberto) botoes()
        else TextButton(modifier = Modifier.size(36.dp).tvFocus(), contentPadding = PaddingValues(0.dp), onClick = { aberto = true }) {
            Text("•", color = Color.White.copy(alpha = .5f))
        }
    }
}

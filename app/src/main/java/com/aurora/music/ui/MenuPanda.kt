package com.aurora.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

class ItemMenu(val nome: String, val icone: ImageVector, val abrir: () -> Unit)

/** Tudo que não cabe na barra de baixo, separado por assunto. */
@Composable
fun MenuPanda(secoes: List<Pair<String, List<ItemMenu>>>, onClose: () -> Unit) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Color.Black) {
            val colunas = (LocalConfiguration.current.screenWidthDp / 120).coerceIn(3, 6)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Menu", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                    IconButton(onClose, Modifier.tvFocus()) { Icon(Icons.Rounded.Close, "Fechar", tint = Color.White) }
                }
                secoes.forEachIndexed { n, (titulo, itens) ->
                    val cor = listOf(Color(0xFFE50914), Color(0xFF3B82F6), Color(0xFF22C55E), Color(0xFFF59E0B), Color(0xFFA78BFA))[n % 5]
                    Text(titulo, color = Color(0xFF8E8E98), fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
                    itens.chunked(colunas).forEach { linha ->
                        Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            linha.forEach { item ->
                                Column(
                                    Modifier.weight(1f).height(96.dp).tvFocus(16).clip(RoundedCornerShape(16.dp)).background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF1E1E26), Color(0xFF121217))))
                                        .clickable { onClose(); item.abrir() }.padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(item.icone, null, tint = cor, modifier = Modifier.clip(RoundedCornerShape(50)).background(cor.copy(alpha = .16f)).padding(8.dp).size(24.dp))
                                    Text(item.nome, color = Color.White, fontSize = 12.sp, lineHeight = 14.sp, textAlign = TextAlign.Center, maxLines = 2,
                                        modifier = Modifier.padding(top = 6.dp))
                                }
                            }
                            repeat(colunas - linha.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

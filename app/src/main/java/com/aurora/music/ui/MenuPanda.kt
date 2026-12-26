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
                secoes.forEach { (titulo, itens) ->
                    Text(titulo, color = Color(0xFF8E8E98), fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
                    itens.chunked(colunas).forEach { linha ->
                        Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            linha.forEach { item ->
                                Column(
                                    Modifier.weight(1f).height(88.dp).tvFocus(16).clip(RoundedCornerShape(16.dp)).background(Color(0xFF16161C))
                                        .clickable { onClose(); item.abrir() }.padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(item.icone, null, tint = Color.White, modifier = Modifier.size(26.dp))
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

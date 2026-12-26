package com.aurora.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.library.Track

/** Grade 3x3 de capas, em páginas, com as ouvidas há pouco na frente. */
@Composable
fun AcessoRapido(faixas: List<Track>, largo: Boolean, onPlay: (List<Track>, Int) -> Unit) {
    if (faixas.size < 3) return
    val colunas = if (largo) 6 else 3
    val porPagina = if (largo) 12 else 9
    val paginas = faixas.chunked(porPagina)
    val pager = rememberPagerState { paginas.size }
    Column(Modifier.padding(bottom = 12.dp)) {
        Text("Acesso rápido", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(16.dp, 8.dp))
        HorizontalPager(pager, contentPadding = PaddingValues(horizontal = 16.dp), pageSpacing = 8.dp, verticalAlignment = Alignment.Top) { p ->
            BoxWithConstraints {
                val lado = (maxWidth - 8.dp * (colunas - 1)) / colunas
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    paginas[p].chunked(colunas).forEachIndexed { l, linha ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            linha.forEachIndexed { c, t ->
                                Box(Modifier.size(lado).tvFocus(10).clip(RoundedCornerShape(12.dp))
                                    .clickable { onPlay(faixas, p * porPagina + l * colunas + c) }) {
                                    Cropped(t, lado, lado)
                                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = .85f))))
                                    Text(t.title, color = Color.White, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        if (paginas.size > 1) Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center) {
            repeat(paginas.size) {
                Box(Modifier.padding(horizontal = 3.dp).size(7.dp).clip(CircleShape)
                    .background(if (it == pager.currentPage) Color.White else Color.White.copy(alpha = .3f)))
            }
        }
    }
}

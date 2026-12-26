package com.aurora.music.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.ui.addons.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Fundo com brilho passando enquanto a capa carrega (parado no modo leve). */
@Composable
fun Modifier.esqueleto(): Modifier {
    val base = Color(0xFF1F1F1F)
    if (com.aurora.music.Leve.on || Movimento.parado) return background(base)
    val x by rememberInfiniteTransition(label = "esq").animateFloat(
        -1f, 2f, infiniteRepeatable(tween(1_200, easing = LinearEasing)), label = "x",
    )
    return drawBehind {
        drawRect(Brush.linearGradient(
            listOf(base, Color(0xFF333333), base),
            start = Offset(size.width * x - size.width, 0f), end = Offset(size.width * x, size.height),
        ))
    }
}

/** Capa de filme ou série: esqueleto, depois aparece suave. */
@Composable
internal fun CapaSalva(m: Meta, modifier: Modifier = Modifier.size(112.dp, 168.dp), onClick: () -> Unit) {
    var falhou by remember(m.poster) { mutableStateOf(!m.poster.startsWith("http")) }
    val bmp by produceState<ImageBitmap?>(null, m.poster) {
        if (m.poster.startsWith("http")) {
            value = withContext(Dispatchers.IO) { ImageCache.load(m.poster, 336)?.asImageBitmap() }
            falhou = value == null
        }
    }
    val alfa by animateFloatAsState(if (bmp != null) 1f else 0f, tween(350), label = "alfa")
    Box(
        modifier.tvFocus(10).clip(RoundedCornerShape(10.dp)).androidx.compose.foundation.border(1.dp, Color.White.copy(alpha = .10f), RoundedCornerShape(10.dp))
            .then(if (bmp == null && !falhou) Modifier.esqueleto() else Modifier.background(Color(0xFF1F1F1F)))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        bmp?.let { Image(it, m.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = alfa) }
        if (falhou) Text(m.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(8.dp))
    }
}

@Composable
private fun FileiraSalvos(titulo: String, lista: List<Meta>, vazio: String, onOpen: (Meta) -> Unit) {
    TituloFileira(titulo)
    if (lista.isEmpty()) Text(vazio, color = Color(0xFF999999), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp))
    else LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(lista, key = { it.id }) { m -> CapaSalva(m) { onOpen(m) } }
    }
}

/** Aba "Meu Panda": minha lista e baixados. Tocar numa capa abre os detalhes. */
@Composable
fun MeuPanda(onEpisode: (Progress) -> Unit) {
    val context = LocalContext.current
    remember(Profiles.current) { LibraryStore.init(context); Downloads.init(context) }
    val abrir = { m: Meta -> onEpisode(Progress(m, "", m.name, 0, 0)) }
    Column {
        FileiraSalvos("Minha lista", LibraryStore.saved, "Salve filmes e séries para ver aqui.", abrir)
        FileiraSalvos("Baixados", Downloads.items.map { it.meta }.distinctBy { it.id }, "Nada baixado ainda.", abrir)
    }
}

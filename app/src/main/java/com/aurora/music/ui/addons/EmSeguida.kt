package com.aurora.music.ui.addons

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/** Filme escolhido no cartão "Em seguida"; a tela de filmes abre os detalhes. */
object Seguinte { var abrir by mutableStateOf<Meta?>(null) }

fun nearEnd(duracao: Long, posicao: Long) = duracao > 0 && posicao > duracao * 95 / 100

/** Cartão pequeno com trailer mudo. Série: próximo episódio. Filme: uma sugestão. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EmSeguida(req: PlayRequest, modifier: Modifier, onProximo: () -> Unit, onSair: () -> Unit) {
    var fechado by remember(req) { mutableStateOf(false) }
    val ep = req.next.firstOrNull()
    // nas áreas Kids e Anime não sugere filme de fora
    if (fechado || (ep == null && (req.meta.type != "movie" || com.aurora.music.ui.ProfileUi.area != null))) return
    val alvo by produceState<Pair<Meta, String?>?>(null, req) {
        val m = if (ep != null) req.meta else runCatching {
            val a = AddonStore.addons.first { x -> x.catalogs.any { it.type == "movie" && !it.needsExtra } }
            AddonStore.catalog(a, a.catalogs.first { it.type == "movie" && !it.needsExtra }).filter { it.id != req.meta.id }.take(10).random()
        }.getOrNull() ?: return@produceState
        // TV fraca ou economia de dados: cartão sem trailer, para não travar o episódio
        val leve = com.aurora.music.Leve.on || com.aurora.music.Economia.on
        value = m to if (leve) null else runCatching { AddonStore.info(m)?.trailers?.firstOrNull() }.getOrNull()
    }
    val (meta, trailer) = alvo ?: return
    Column(modifier.width(240.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xF2141414)).border(1.dp, Color.White.copy(alpha = .35f), RoundedCornerShape(8.dp)).padding(10.dp)) {
        if (trailer != null) AndroidView(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            factory = { c ->
                WebView(c).apply {
                    settings.javaScriptEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.allowFileAccess = false
                    isFocusable = false
                    loadDataWithBaseURL("https://com.aurora.music", "<body style='margin:0;background:#000'><iframe width='100%' height='100%' frameborder='0' allow='autoplay' " +
                        "src='https://www.youtube-nocookie.com/embed/$trailer?autoplay=1&mute=1&playsinline=1&controls=0'></iframe>", "text/html", "utf-8", null)
                }
            },
            onRelease = { it.destroy() },
        )
        Text("Em seguida", color = Color.Gray)
        Text(if (ep != null) "T${ep.season}E${ep.number} ${ep.title}" else meta.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row {
            TextButton(onClick = { if (ep != null) onProximo() else { Seguinte.abrir = meta; onSair() } }) { Text("▶ Assistir", color = Color.White) }
            TextButton(onClick = { fechado = true }) { Text("✕ Tirar", color = Color.White) }
        }
    }
}

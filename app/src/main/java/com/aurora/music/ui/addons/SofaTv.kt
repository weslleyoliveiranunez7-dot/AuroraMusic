package com.aurora.music.ui.addons

import android.view.LayoutInflater
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.aurora.music.R
import com.aurora.music.online.YouTube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Título selecionado com o controle, mostrado no destaque de cima. */
object SofaFoco { var meta by mutableStateOf<Meta?>(null) }

private fun terminaAs(runtime: String): String? {
    val min = Regex("\\d+").find(runtime)?.value?.toIntOrNull() ?: return null
    val fim = java.util.Date(System.currentTimeMillis() + min * 60_000L)
    return "$min min · termina às " + java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(fim)
}

/** Destaque estilo TV: fundo, resumo, horário de término e trailer sem som. */
@Composable
fun SofaTv() {
    val context = LocalContext.current
    val m = SofaFoco.meta
    var info by remember { mutableStateOf<Info?>(null) }
    var video by remember { mutableStateOf<String?>(null) }
    // trailer só em aparelho com memória sobrando
    val comTrailer = remember {
        val am = context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val mem = android.app.ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        com.aurora.music.Leve.mode != "on" && !am.isLowRamDevice && mem.totalMem > 1_600_000_000L
    }
    LaunchedEffect(m?.id) {
        info = null; video = null
        if (m == null) return@LaunchedEffect
        delay(400) // passando rápido pelos cartões, não busca nada
        info = runCatching { AddonStore.info(m) }.getOrNull()
        val trailer = info?.trailers?.firstOrNull() ?: return@LaunchedEffect
        if (!comTrailer) return@LaunchedEffect
        delay(2_000)
        video = withContext(Dispatchers.IO) { runCatching { YouTube.streams(trailer)?.video }.getOrNull() }
    }
    val altura = (LocalConfiguration.current.screenHeightDp * .46f).dp
    Box(Modifier.fillMaxWidth().height(altura).background(Color.Black)) {
        val fundo = info?.background?.takeIf { it.isNotEmpty() }?.let { remoteImage(it) }
        Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(.65f)) {
            if (fundo != null) Image(fundo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            video?.let { Trailer(it) }
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black, .5f to Color.Transparent)))
        }
        Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(.48f).padding(start = 24.dp)) {
            Text(m?.name ?: "Escolha um título", color = Color.White, fontSize = 30.sp, lineHeight = 34.sp,
                fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
            info?.let { i ->
                val linha = listOfNotNull(i.year.ifEmpty { null }, i.rating.ifEmpty { null }?.let { "★ $it" },
                    if (m?.type == "movie") terminaAs(i.runtime) else null).joinToString("   ")
                Text(linha, color = Color(0xFFBBBBBB), fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                Text(i.description, color = Color(0xFFDDDDDD), fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
private fun Trailer(url: String) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            play()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(
        factory = { (LayoutInflater.from(it).inflate(R.layout.aurora_player_view, null, false) as PlayerView).apply { useController = false; isFocusable = false } },
        update = { it.player = player },
        modifier = Modifier.fillMaxSize(),
    )
}

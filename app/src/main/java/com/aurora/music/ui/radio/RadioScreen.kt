package com.aurora.music.ui.radio

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.aurora.music.ui.theme.Sp
import kotlinx.coroutines.delay

// Rádio com disco de vinil. Estações do catálogo do XPlayer.
private class Estacao(val nome: String, val url: String)

private fun hunter(nome: String, id: String) = Estacao("Hunter FM $nome", "https://live.hunter.fm/${id}_stream?ag=mp3")
private const val STW = "https://playerservices.streamtheworld.com/api/livestream-redirect/"

private val estacoes = listOf(
    Estacao("Rádio Cajá 87.5 FM", "https://server21.srvsh.com.br:8590/stream"),
    hunter("Sertanejo", "sertanejo"), hunter("Pisadinha", "pisadinha"), hunter("Pagode", "pagode"),
    hunter("Pop", "pop"), hunter("Rock", "rock"), hunter("Gospel", "gospel"), hunter("MPB", "mpb"),
    hunter("Anos 80", "80s"), hunter("Lo-fi", "lofi"),
    Estacao("Mix FM São Paulo", "${STW}MIXFM_SAOPAULO.mp3"),
    Estacao("CBN Rio", "${STW}CBN_RJ.mp3"),
    Estacao("Saudade FM", "${STW}SAUDADE_FM.mp3"),
)

@Composable
fun RadioScreen(onClose: () -> Unit, onMinhaRadio: () -> Unit = {}) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("radio", android.content.Context.MODE_PRIVATE) }
    var favoritas by remember { mutableStateOf(prefs.getStringSet("favoritas", emptySet()).orEmpty().toSet()) }
    var atual by remember { mutableIntStateOf(0) }
    var tocando by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Escolha uma rádio") }
    var timer by remember { mutableIntStateOf(0) } // minutos; 0 = desligado
    var angulo by remember { mutableFloatStateOf(0f) }

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            // foco de áudio: se outro som começar, a rádio pausa
            setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true,
            )
            setWakeMode(C.WAKE_MODE_NETWORK)
        }
    }
    DisposableEffect(player) {
        val ouvinte = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                tocando = isPlaying
                if (isPlaying) status = "Ao vivo"
                else if (status == "Ao vivo") status = "Pausada"
            }
            override fun onPlayerError(error: PlaybackException) { status = "Sem sinal" }
        }
        player.addListener(ouvinte)
        onDispose { player.removeListener(ouvinte); player.release() }
    }

    fun tocar(i: Int) {
        atual = Math.floorMod(i, estacoes.size)
        status = "Conectando…"
        player.setMediaItem(MediaItem.fromUri(estacoes[atual].url))
        player.prepare()
        player.play()
    }

    LaunchedEffect(timer) {
        if (timer > 0) {
            delay(timer * 60_000L)
            player.pause()
            timer = 0
        }
    }
    LaunchedEffect(tocando) {
        var antes = 0L
        while (tocando) withInfiniteAnimationFrameMillis { agora ->
            if (antes != 0L) angulo = (angulo + (agora - antes) * 0.2f) % 360f // 33 rpm
            antes = agora
        }
    }
    BackHandler(onBack = onClose)

    Column(
        Modifier.fillMaxSize().background(Sp.Bg).clickable(enabled = false) {}.statusBarsPadding().navigationBarsPadding().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Rádio e vinil", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            Botao("✕", onClose)
        }
        Canvas(Modifier.size(200.dp)) {
            val r = size.minDimension / 2
            rotate(angulo) {
                drawCircle(Color(0xFF0B0B0D), r)
                for (k in 4..9) drawCircle(Color(0xFF26262B), r * k / 10f, style = Stroke(1f))
                drawCircle(Sp.Green, r * 0.32f)
                drawCircle(Color.White, r * 0.05f, Offset(center.x, center.y - r * 0.2f))
                drawCircle(Color.Black, r * 0.04f)
            }
            // braço: encosta no disco quando está tocando
            val ponta = if (tocando) Offset(size.width * 0.75f, size.height * 0.68f) else Offset(size.width * 0.98f, size.height * 0.62f)
            drawLine(Color(0xFFB9C6D0), Offset(size.width * 0.96f, size.height * 0.06f), ponta, 7f)
            drawCircle(Color(0xFFB9C6D0), 11f, ponta)
        }
        Spacer(Modifier.height(8.dp))
        Text(estacoes[atual].nome, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(status, color = Sp.Dim, fontSize = 13.sp)
        Row {
            Botao("⏮") { tocar(atual - 1) }
            Botao(if (tocando) "⏸" else "▶") { if (tocando) player.pause() else tocar(atual) }
            Botao("⏭") { tocar(atual + 1) }
            Botao(if (timer == 0) "⏲" else "⏲ $timer min") {
                timer = when (timer) { 0 -> 15; 15 -> 30; 30 -> 60; else -> 0 }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item {
                Text("📻  Minha rádio 24h (suas músicas)", color = Color.White, fontSize = 15.sp,
                    modifier = Modifier.fillMaxWidth().clickable { player.pause(); onClose(); onMinhaRadio() }.padding(vertical = 12.dp))
            }
            val grupos = listOf(
                "★ Favoritas" to estacoes.filter { it.nome in favoritas },
                "Música" to estacoes.filter { it.nome !in favoritas && "CBN" !in it.nome },
                "Notícias" to estacoes.filter { it.nome !in favoritas && "CBN" in it.nome },
            )
            grupos.filter { it.second.isNotEmpty() }.forEach { (titulo, lista) ->
                item { Text(titulo, color = Sp.Dim, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp)) }
                items(lista) { e ->
                    val i = estacoes.indexOf(e)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            e.nome, color = if (i == atual) Sp.Green else Color.White, fontSize = 15.sp,
                            modifier = Modifier.weight(1f).clickable { tocar(i) }.padding(vertical = 12.dp),
                        )
                        Botao(if (e.nome in favoritas) "★" else "☆") {
                            favoritas = if (e.nome in favoritas) favoritas - e.nome else favoritas + e.nome
                            prefs.edit().putStringSet("favoritas", favoritas).apply()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Botao(texto: String, onClick: () -> Unit) =
    Text(texto, color = Color.White, fontSize = 22.sp, modifier = Modifier.clickable(onClick = onClick).padding(14.dp))

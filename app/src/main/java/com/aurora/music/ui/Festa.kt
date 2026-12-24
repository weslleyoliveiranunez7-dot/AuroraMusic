package com.aurora.music.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.library.Track
import com.aurora.music.playback.PlaybackController
import kotlinx.coroutines.delay
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

private fun qr(text: String): Bitmap {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 480, 480)
    val px = IntArray(480 * 480) { if (m.get(it % 480, it / 480)) -0x1000000 else -0x1 }
    return Bitmap.createBitmap(px, 480, 480, Bitmap.Config.ARGB_8888)
}

/** Tela da TV: QR code, jogos e placar. */
@Composable
fun FestaScreen(tracks: List<Track>, onClose: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    var tick by remember { mutableIntStateOf(0) }
    val server = remember { FestaServer(context.applicationContext, tracks) { tick++ } }
    var url by remember { mutableStateOf<String?>(null) }
    var code by remember { mutableStateOf<Bitmap?>(null) }
    BackHandler(onBack = onClose)
    DisposableEffect(Unit) {
        url = runCatching { server.start() }.getOrNull()
        code = url?.let(::qr)
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false; server.stop() }
    }
    val flow = remember { PlaybackController.instance?.state }
    val titulo = flow?.collectAsState()?.value?.title.orEmpty()
    LaunchedEffect(titulo) { server.tocando(titulo) }
    var tempo by remember { mutableIntStateOf(0) }
    val rodada = tick.let { server.numero }
    LaunchedEffect(rodada) {
        if (rodada == 0) return@LaunchedEffect
        tempo = if (server.modo == "musica") 20 else 90
        while (tempo > 0 && server.valendo) { delay(1_000); tempo-- }
        server.fechar()
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF2B1055), Color(0xFF0B0B14))))
            .clickable(enabled = false) {}.statusBarsPadding().padding(20.dp),
    ) {
        val larga = maxWidth > 700.dp
        val convite: @Composable () -> Unit = {
            Cartao {
                Text("Entre na festa", color = Color.White, fontWeight = FontWeight.Bold)
                code?.let { Image(it.asImageBitmap(), "QR code da festa", Modifier.size(180.dp).clip(RoundedCornerShape(12.dp))) }
                Text(url ?: "Conecte ao Wi-Fi e abra de novo.", color = Color.LightGray, fontSize = 12.sp)
            }
        }
        val jogo: @Composable () -> Unit = {
            if (url == null) MascoteAviso(Humor.ASSUSTADO, "Sem Wi-Fi não tem festa.")
            else Mascote(if (server.valendo) Humor.CARREGANDO else Humor.DANCANDO, 80.dp)
            key(tick, tempo) {
                Cartao {
                    Text(server.aviso, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    if (server.valendo) Text("⏱ $tempo s", color = Color(0xFFFFD166), fontSize = 22.sp)
                    if (server.modo == "musica") server.opcoes.forEachIndexed { i, o ->
                        Text(o, Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Cores[i]).padding(12.dp), color = Color.White, fontSize = 18.sp)
                    }
                    if (server.modo == "fila" && server.tocando.isNotEmpty()) Text("♪ ${server.tocando}", color = Color.LightGray)
                }
                Cartao {
                    Text("🏆 Placar", color = Color.White, fontWeight = FontWeight.Bold)
                    server.placar().ifEmpty { listOf("Ninguém entrou ainda") }.take(8).forEach { Text(it, color = Color(0xFF7CF5B0), fontSize = 18.sp) }
                }
            }
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(modifier = Modifier.tvFocus(), onClick = onClose) { Text("← Voltar", color = Color.White) }
                Text("🎉 Modo Festa", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf<Pair<String, () -> Unit>>(
                    "🎵 Fila" to { server.fila() },
                    "🎧 Qual é a música?" to { server.novaMusica() },
                    "🕵 Impostor" to { server.novoImpostor() },
                    "Revelar" to { server.fechar() },
                    "Zerar placar" to { server.zerar() },
                ).forEach { (label, action) -> Button(modifier = Modifier.tvFocus(), onClick = action) { Text(label) } }
            }
            if (larga) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.width(240.dp).verticalScroll(rememberScrollState())) { convite() }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) { jogo() }
            } else Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) { convite(); jogo() }
        }
    }
}

private val Cores = listOf(Color(0xFFD7263D), Color(0xFF1B6CA8), Color(0xFFB7791F), Color(0xFF2E8B57))

@Composable
private fun Cartao(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = .08f)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

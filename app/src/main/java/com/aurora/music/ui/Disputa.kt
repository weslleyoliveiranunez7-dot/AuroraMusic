@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.aurora.music.ui

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import kotlinx.coroutines.launch
import androidx.media3.common.PlaybackException
import androidx.compose.ui.graphics.graphicsLayer
import android.content.ContextWrapper
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.aurora.music.online.OnlineMediaSourceFactory
import com.aurora.music.online.OnlineTrack
import com.aurora.music.online.OnlineUris
import com.aurora.music.online.YouTube
import com.aurora.music.playback.PlaybackController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private val FAMOSAS = listOf(
    "David Bowie Heroes", "Bob Marley Could You Be Loved", "Jorge Ben Jor Mas Que Nada",
    "Linkin Park Numb", "Rita Lee Lança Perfume", "Gusttavo Lima Cem Mil",
    "The Beatles Come Together", "Bruno Mars Uptown Funk", "Eminem Till I Collapse",
    "Maroon 5 Girls Like You", "Gusttavo Lima Zé da Recaída", "Bon Jovi It's My Life",
    "Caetano Veloso Sozinho", "Ed Sheeran Shape of You", "Marisa Monte Ainda Bem",
    "Charlie Brown Jr. Proibida pra Mim", "Michel Teló Ai Se Eu Te Pego", "Tim Maia Não Quero Dinheiro",
    "Imagine Dragons Thunder", "Zezé Di Camargo e Luciano É o Amor", "Michael Jackson Thriller",
    "Marília Mendonça Infiel", "Queen We Are the Champions", "Imagine Dragons Believer",
    "Adele Someone Like You", "Whitney Houston I Will Always Love You", "Bon Jovi Livin' on a Prayer",
    "Henrique e Juliano Liberdade Provisória", "Rihanna Diamonds", "Justin Bieber Peaches",
    "Lady Gaga Shallow", "Billie Eilish Birds of a Feather", "Gilberto Gil Aquele Abraço",
    "Paralamas do Sucesso Meu Erro", "Coldplay Fix You", "Charlie Brown Jr. Só os Loucos Sabem",
    "Skank Vou Deixar", "Eagles Hotel California", "Luis Fonsi Despacito",
    "A-ha Take On Me", "Guns N' Roses November Rain", "Taylor Swift Anti-Hero",
    "ABBA Dancing Queen", "Bob Marley Three Little Birds", "Luan Santana Meteoro",
    "The Beatles Let It Be", "Coldplay Viva la Vida", "Mamonas Assassinas Pelados em Santos",
    "Ed Sheeran Perfect", "The Weeknd Save Your Tears", "Lady Gaga Poker Face",
    "Toto Africa", "Anitta Show das Poderosas", "Cazuza Exagerado",
    "Queen We Will Rock You", "Queen Don't Stop Me Now", "Madonna Like a Virgin",
    "Ivete Sangalo Festa", "Guns N' Roses Sweet Child O' Mine", "Legião Urbana Faroeste Caboclo",
    "Ivete Sangalo Sorte Grande", "Rihanna Stay", "Eminem Lose Yourself",
    "Capital Inicial Primeiros Erros", "Michael Jackson Billie Jean", "Michael Jackson Smooth Criminal",
    "Marisa Monte Amor I Love You", "Avicii Wake Me Up", "Queen Another One Bites the Dust",
    "The Weeknd Blinding Lights", "Legião Urbana Tempo Perdido", "Adele Rolling in the Deep",
    "AC/DC Highway to Hell", "Céline Dion My Heart Will Go On", "Michael Jackson Beat It",
    "Dua Lipa Don't Start Now", "Madonna Like a Prayer", "AC/DC Back in Black",
    "ABBA Mamma Mia", "Rita Lee Ovelha Negra", "Taylor Swift Cruel Summer",
    "Legião Urbana Que País É Este", "Seu Jorge Burguesinha", "AC/DC Thunderstruck",
    "Bruno Mars Just the Way You Are", "Chitãozinho e Xororó Fio de Cabelo", "Anitta Vai Malandra",
    "MC Fioti Bum Bum Tam Tam", "Beyoncé Halo", "Skank Sutilmente",
    "Bee Gees Stayin' Alive", "Mamonas Assassinas Vira-Vira", "The Beatles Hey Jude",
    "The Police Every Breath You Take", "Imagine Dragons Radioactive", "Anitta Envolver",
    "Queen Bohemian Rhapsody", "IZA Pesadão", "Jorge e Mateus Propaganda",
    "Nirvana Smells Like Teen Spirit", "Zeca Pagodinho Deixa a Vida Me Levar", "Maroon 5 Sugar",
    "The Weeknd Starboy", "Charlie Brown Jr. Céu Azul", "Chitãozinho e Xororó Evidências",
    "O Rappa Pescador de Ilusões", "Legião Urbana Pais e Filhos", "MC Kevinho Pega a Receita",
    "Daniel Meu Reino Encantado", "Alcione Não Deixe o Samba Morrer", "Fábio Jr. Vida",
    "Alok All the Lies", "Racionais MC's Negro Drama", "Paula Fernandes Traidor",
    "Só Pra Contrariar Dói Demais", "Ferrugem Atrasadinha", "Roupa Nova Volta pra Mim",
    "Raça Negra Volta", "Roberto Carlos Amigo", "Nando Reis All Star",
    "Djavan Meu Bem Querer", "Dilsinho Pouco a Pouco", "Exaltasamba Livre pra Voar",
    "MC Hariel Lei do Retorno", "Ludmilla Din Din Din", "Jota Quest Sempre Assim",
    "Sorriso Maroto A Primeira Namorada", "Jão Essa Eu Fiz pro Nosso Amor", "Emicida Passarinhos",
    "Chico Buarque A Banda", "Vanessa da Mata Só Você e Eu", "Claudia Leitte Extravasa",
    "Pabllo Vittar Corpo Sensual", "Dennis DJ Deixa de Onda", "Simone Mendes Erro Gostoso",
    "Elis Regina Alô Alô Marciano", "MC Kevinho O Grave Bater", "O Rappa Lado B Lado A",
    "Alcione Você Me Vira a Cabeça", "Michel Teló Fugidinha", "IZA Mó Paz",
    "Capital Inicial Tudo Que Vai", "Zeca Pagodinho Verdade", "Jorge e Mateus Amo Noite e Dia",
    "Seu Jorge Felicidade", "Jorge Ben Jor País Tropical", "MC Fioti Lá Vem o Alok",
    "Raça Negra É Tarde Demais", "Roupa Nova A Viagem", "Zezé Di Camargo e Luciano Pão de Mel",
    "Fábio Jr. 20 e Poucos Anos", "Roberto Carlos Detalhes", "Djavan Açaí",
    "Caetano Veloso Tigresa", "Só Pra Contrariar Essa Tal Liberdade", "Cazuza O Tempo Não Para",
    "Tim Maia Primavera", "Marília Mendonça Todo Mundo Vai Sofrer", "Gilberto Gil Drão",
    "Paula Fernandes Seio de Minas", "MC Hariel Até o Sol Raiar", "Ferrugem Eu Juro",
    "Paralamas do Sucesso Uma Brasileira", "Alok Never Let Me Go", "Pabllo Vittar Problema Seu",
    "Katy Perry E.T.", "Daft Punk Aerodynamic", "Nirvana Heart-Shaped Box",
    "Eurythmics When Tomorrow Comes", "Santana Smooth", "Frank Sinatra Come Fly with Me",
    "Katy Perry Firework", "Toto Home of the Brave", "Drake Nice for What",
    "Eurythmics Missionary Man", "Whitney Houston Where Do Broken Hearts Go", "Cher Believe",
    "J Balvin Qué Más Pues?", "Sia Snowman", "Bad Bunny Me Porto Bonito",
    "Ricky Martin Tal Vez", "Oasis Cigarettes & Alcohol", "Prince I Would Die 4 U",
    "Elvis Presley Always on My Mind", "Tina Turner Private Dancer", "Avicii The Days",
    "Beyoncé Break My Soul", "Tina Turner Proud Mary", "Santana Europa",
    "Bee Gees Too Much Heaven", "Metallica Enter Sandman", "Prince Sign o' the Times",
    "Justin Bieber Beauty and a Beat", "Stevie Wonder You Are the Sunshine of My Life", "Ariana Grande Side to Side",
    "Elton John I'm Still Standing", "The Rolling Stones You Can't Always Get What You Want", "Metallica Nothing Else Matters",
    "Ariana Grande Thank U, Next", "Fleetwood Mac Dreams",
)

private val COR_A = Color(0xFFFF3D7F)
private val COR_B = Color(0xFF22C7F0)

private class Musica(val nome: String, val faixa: OnlineTrack, val capa: Bitmap?)
private enum class Fase { CARREGANDO, CONTAGEM, VOTACAO, FOGUETE, BRIGA, VENCEDOR, ERRO }

/** Busca pelo nome e testa vários resultados até achar um que toque. */
private fun buscar(nome: String, ruins: Set<String>): Musica? {
    for (termo in listOf("$nome official audio", nome, "$nome letra")) {
        val achadas = runCatching { YouTube.search(termo) }.getOrNull().orEmpty()
            .filter { it.seconds in 90..480 && it.id !in ruins }.take(4)
        for (faixa in achadas) {
            if (runCatching { YouTube.streams(faixa.id) }.getOrNull() == null) continue
            return Musica(nome, faixa, ImageCache.load("https://i.ytimg.com/vi/${faixa.id}/hqdefault.jpg", 480))
        }
    }
    return null
}

private class Bomba(val de: Int, val inicio: Float)

private fun sortear(usadas: MutableSet<String>, ruins: Set<String>): Musica? {
    repeat(6) {
        val nome = FAMOSAS.filter { it !in usadas }.ifEmpty { usadas.clear(); FAMOSAS }.random()
        usadas += nome
        buscar(nome, ruins)?.let { return it }
    }
    return null
}

private fun Context.dono(): LifecycleOwner? =
    this as? LifecycleOwner ?: (this as? ContextWrapper)?.baseContext?.dono()

/** Modo Disputa: duas músicas, a galera vota por 60 s e os times resolvem na porrada. */
@Composable
fun Disputa(onClose: () -> Unit) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        DisposableEffect(Unit) {
            val janela = (view.parent as? DialogWindowProvider)?.window
            if (janela != null) {
                janela.setLayout(-1, -1)
                janela.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                WindowCompat.setDecorFitsSystemWindows(janela, false)
                WindowInsetsControllerCompat(janela, view).apply {
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsetsCompat.Type.systemBars())
                }
            }
            onDispose { }
        }
        Arena(onClose)
    }
}

@Composable
private fun Arena(onClose: () -> Unit) {
    val context = LocalContext.current
    val dono = remember { context.dono() }
    fun ativo() = dono?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) != false

    val tocadores = remember {
        List(2) {
            ExoPlayer.Builder(context).setMediaSourceFactory(OnlineMediaSourceFactory(context)).build()
                .apply { repeatMode = Player.REPEAT_MODE_ONE }
        }
    }
    DisposableEffect(Unit) {
        PlaybackController.instance?.let { if (it.state.value.isPlaying) it.togglePlay() }
        onDispose { tocadores.forEach { it.release() } }
    }

    val usadas = remember { mutableSetOf<String>() }
    val ruins = remember { mutableSetOf<String>() }
    val escopo = rememberCoroutineScope()
    var rodada by remember { mutableIntStateOf(1) }
    var campeao by remember { mutableStateOf<Musica?>(null) }
    var a by remember { mutableStateOf<Musica?>(null) }
    var b by remember { mutableStateOf<Musica?>(null) }
    var fase by remember { mutableStateOf(Fase.CARREGANDO) }
    var contagem by remember { mutableIntStateOf(3) }
    var restante by remember { mutableIntStateOf(60) }
    var tocando by remember { mutableIntStateOf(0) }
    var mostraB by remember { mutableStateOf(false) }
    var votosA by remember { mutableIntStateOf(0) }
    var votosB by remember { mutableIntStateOf(0) }
    var fogueteA by remember { mutableStateOf(false) }
    var fogueteB by remember { mutableStateOf(false) }
    var baixasA by remember { mutableIntStateOf(0) }
    var baixasB by remember { mutableIntStateOf(0) }
    var vencedor by remember { mutableIntStateOf(0) }
    var sorte by remember { mutableStateOf(false) }
    var progresso by remember { mutableFloatStateOf(0f) }
    var tempo by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { tempo = (it % 600_000L) / 1000f } }

    // link quebrou no meio: procura outra versão da mesma música
    DisposableEffect(Unit) {
        val ouvintes = tocadores.mapIndexed { i, p ->
            object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    val atual = (if (i == 0) a else b) ?: return
                    ruins += atual.faixa.id
                    YouTube.invalidate(atual.faixa.id)
                    escopo.launch {
                        val nova = withContext(Dispatchers.IO) { buscar(atual.nome, ruins.toSet()) } ?: return@launch
                        if ((if (i == 0) a else b) !== atual) return@launch
                        if (i == 0) a = nova else b = nova
                        p.setMediaItem(MediaItem.fromUri(OnlineUris.make(nova.faixa.id, 'a')), 40_000L)
                        p.prepare()
                    }
                }
            }.also { p.addListener(it) }
        }
        onDispose { tocadores.forEachIndexed { i, p -> p.removeListener(ouvintes[i]) } }
    }

    fun tocar(i: Int) {
        tocando = i
        tocadores[1 - i].pause()
        tocadores[i].play()
    }

    suspend fun animar(ms: Int) {
        var t = 0
        progresso = 0f
        while (t < ms) {
            delay(16)
            if (ativo()) t += 16
            progresso = (t.toFloat() / ms).coerceAtMost(1f)
        }
    }

    // ---------- Live do TikTok ----------
    val escolhas = remember { mutableMapOf<String, Int>() }
    val nomesA = remember { mutableStateMapOf<String, String>() }
    val nomesB = remember { mutableStateMapOf<String, String>() }
    var coracoesA by remember { mutableIntStateOf(0) }
    var coracoesB by remember { mutableIntStateOf(0) }
    var bombas by remember { mutableStateOf<List<Bomba>>(emptyList()) }
    var estadoLive by remember { mutableStateOf("") }
    var pedindoLive by remember { mutableStateOf(false) }

    var avisos by remember { mutableStateOf<List<AvisoLive>>(emptyList()) }
    var chuva by remember { mutableStateOf<List<Coracao>>(emptyList()) }
    val diamantes = remember { mutableStateMapOf<String, Int>() }
    var teste by remember { mutableStateOf(false) }
    val noite = remember { Noite() }
    val pesos = remember { mutableMapOf<String, Int>() }
    val vips = remember { mutableStateListOf<String>() }
    var escudoA by remember { mutableIntStateOf(0) }
    var escudoB by remember { mutableIntStateOf(0) }
    var geloA by remember { mutableIntStateOf(99) } // congelado enquanto restante > gelo
    var geloB by remember { mutableIntStateOf(99) }
    var mataMata by remember { mutableStateOf(false) }
    var sequencia by remember { mutableIntStateOf(0) }
    var verRanking by remember { mutableStateOf(false) }
    fun peso() = if (restante <= 10) 2 else 1
    fun congelado(l: Int) = geloA != 99 && l == 0 && restante > geloA || geloB != 99 && l == 1 && restante > geloB
    fun avisar(texto: String, cor: Color) { avisos = (avisos + AvisoLive(texto, cor)).takeLast(4) }

    fun escolher(id: String, nome: String, lado: Int) {
        val antes = escolhas[id]
        if (antes == lado || congelado(lado)) return
        val velho = pesos[id] ?: 1
        if (antes == 0) { votosA -= velho; nomesA.remove(id) }
        if (antes == 1) { votosB -= velho; nomesB.remove(id) }
        escolhas[id] = lado
        val p = peso()
        pesos[id] = p
        if (lado == 0) { votosA += p; nomesA[id] = nome } else { votosB += p; nomesB[id] = nome }
        avisar("${nome.take(14)} entrou no time ${lado + 1}", if (lado == 0) COR_A else COR_B)
    }

    fun receber(e: EventoLive) {
        // pedidos e boas-vindas valem a qualquer momento
        if (e is EventoLive.Social) {
            if (e.nome.take(9) !in vips) { vips.add(e.nome.take(9)); avisar("👑 Bem-vindo, ${e.nome.take(14)}!", Color(0xFFFFCB2B)) }
            return
        }
        if (e is EventoLive.Comentario && noite.pedir(e.id, e.texto)) { avisar("🎵 ${e.nome.take(14)} pediu música", Color.White); return }
        if (fase != Fase.VOTACAO) return
        when (e) {
            is EventoLive.Social -> {}
            is EventoLive.Comentario -> ladoComentario(e.texto, a?.nome, b?.nome)?.let { escolher(e.id, e.nome, it) }
            // curtida só vira coração de quem já escolheu uma música
            is EventoLive.Curtida -> escolhas[e.id]?.let { de ->
                if (de == 0) coracoesA += e.quantas else coracoesB += e.quantas
                noite.somar(noite.curtidas, (nomesA[e.id] ?: nomesB[e.id]).orEmpty(), e.quantas)
                chuva = chuva.filter { tempo - it.inicio in 0f..2f }.takeLast(30) + Coracao(de, tempo, (0..100).random() / 100f)
            }
            is EventoLive.Presente -> {
                val de = escolhas[e.id]
                if (de == null) {
                    avisar("${e.nome.take(14)}, comente 1 ou 2 pra usar o presente!", Color(0xFFFFCB2B))
                    return
                }
                val cor = if (de == 0) COR_A else COR_B
                val valor = e.diamantes * e.quantos
                val quem = e.nome.take(14)
                noite.somar(noite.presentes, e.nome, valor)
                when {
                    valor >= 200 -> {
                        if (de == 0) geloB = (restante - 10).coerceAtLeast(0) else geloA = (restante - 10).coerceAtLeast(0)
                        avisar("❄️ $quem congelou o rival!", cor)
                    }
                    valor >= 50 -> { if (de == 0) baixasA = 0 else baixasB = 0; avisar("✨ $quem reviveu o time!", cor) }
                    valor >= 10 -> { if (de == 0) escudoA += 10 else escudoB += 10; avisar("🛡️ $quem deu escudo!", cor) }
                    else -> {
                        var dano = e.quantos.coerceAtMost(10)
                        val defesa = minOf(dano, if (de == 0) escudoB else escudoA)
                        dano -= defesa
                        if (de == 0) { escudoB -= defesa; baixasB = (baixasB + dano).coerceAtMost(votosB) }
                        else { escudoA -= defesa; baixasA = (baixasA + dano).coerceAtMost(votosA) }
                        bombas = bombas.filter { tempo - it.inicio < 1.6f } + Bomba(de, tempo)
                        avisar("💣 $quem mandou bomba!", cor)
                    }
                }
                diamantes[e.nome] = (diamantes[e.nome] ?: 0) + e.diamantes * e.quantos
            }
        }
    }

    val live = remember { LiveTikTok(aoEvento = { receber(it) }, aoEstado = { estadoLive = it }) }

    // ensaio: galera de mentira, pra testar sem estar ao vivo
    LaunchedEffect(teste) {
        val galera = listOf("Ana", "Bia", "Caio", "Duda", "Edu", "Fê", "Gabi", "Hugo", "Iara", "João", "Lia", "Malu", "Nina", "Otto", "Rafa", "Theo")
        while (teste) {
            delay(600)
            val n = galera.random()
            when ((0..11).random()) {
                10 -> receber(EventoLive.Social(n, n))
                11 -> receber(EventoLive.Comentario(n, n, "!musica " + FAMOSAS.random()))
                0 -> receber(EventoLive.Presente(n, n, listOf(1, 1, 10, 50, 200).random(), 1))
                1, 2, 3 -> receber(EventoLive.Curtida(n, (1..20).random()))
                else -> receber(EventoLive.Comentario(n, n, listOf("1", "2").random()))
            }
        }
    }
    DisposableEffect(Unit) { onDispose { live.desconectar() } }

    val bipe = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 70) }
    DisposableEffect(Unit) { onDispose { bipe.release() } }

    LaunchedEffect(rodada) {
        fase = Fase.CARREGANDO
        tocadores.forEach { it.stop() }
        votosA = 0; votosB = 0; fogueteA = false; fogueteB = false; baixasA = 0; baixasB = 0
        escolhas.clear(); nomesA.clear(); nomesB.clear(); coracoesA = 0; coracoesB = 0; bombas = emptyList(); avisos = emptyList(); chuva = emptyList(); diamantes.clear(); pesos.clear(); escudoA = 0; escudoB = 0; geloA = 99; geloB = 99
        mostraB = false; restante = 60; sorte = false
        suspend fun nova(pedido: String?) = withContext(Dispatchers.IO) { pedido?.let { buscar(it, ruins) } ?: sortear(usadas, ruins) }
        val um: Musica?
        val dois: Musica?
        if (mataMata) {
            noite.montar { noite.proximoPedido() ?: FAMOSAS.filter { it !in usadas }.random().also { usadas += it } }
            val (x, y) = noite.duelo()
            um = nova(x); dois = nova(y)
        } else {
            um = campeao ?: nova(noite.proximoPedido())
            dois = nova(noite.proximoPedido())
        }
        if (um == null || dois == null) { fase = Fase.ERRO; return@LaunchedEffect }
        a = um; b = dois
        listOf(um, dois).forEachIndexed { i, m ->
            tocadores[i].setMediaItem(MediaItem.fromUri(OnlineUris.make(m.faixa.id, 'a')), 40_000L)
            tocadores[i].prepare()
        }
        fase = Fase.CONTAGEM
        for (n in 3 downTo 1) { contagem = n; delay(1000) }

        fase = Fase.VOTACAO
        tocar(0)
        var ms = 0
        var trocas = 0
        while (ms < 60_000) {
            delay(100)
            if (!ativo()) { tocadores.forEach { it.pause() }; continue }
            if (!tocadores[tocando].playWhenReady) tocadores[tocando].play()
            ms += 100
            val antes = restante
            restante = (60_000 - ms + 999) / 1000
            if (restante != antes && restante in 1..10) bipe.startTone(ToneGenerator.TONE_PROP_BEEP, 80)
            if (ms / 7000 > trocas) { trocas = ms / 7000; mostraB = true; tocar(trocas % 2) }
        }
        tocadores.forEach { it.pause() }

        if (fogueteA || fogueteB) {
            fase = Fase.FOGUETE
            animar(2600)
            // a bomba derruba um quarto do time rival (no mínimo 1)
            if (fogueteB && votosA > baixasA) baixasA += maxOf(1, (votosA - baixasA) / 4)
            if (fogueteA && votosB > baixasB) baixasB += maxOf(1, (votosB - baixasB) / 4)
        }
        val vivosA = (votosA - baixasA).coerceAtLeast(0)
        val vivosB = (votosB - baixasB).coerceAtLeast(0)
        sorte = vivosA == vivosB
        vencedor = when { vivosA > vivosB -> 0; vivosB > vivosA -> 1; else -> (0..1).random() }
        fase = Fase.BRIGA
        animar(6000)

        val ganhou = if (vencedor == 0) a else b
        sequencia = if (ganhou?.nome == campeao?.nome) sequencia + 1 else 1
        campeao = ganhou
        (if (vencedor == 0) nomesA else nomesB).values.forEach { noite.somar(noite.vitorias, it, 1) }
        if (mataMata) ganhou?.let { noite.avancar(it.nome) }
        fase = Fase.VENCEDOR
        tocar(vencedor)
        animar(10_000)
        rodada++
    }

    Box(Modifier.fillMaxSize().background(FUNDO_DISPUTA)) {
        when (fase) {
            Fase.CARREGANDO -> Aviso("Escolhendo as músicas…")
            Fase.CONTAGEM -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                val zoom = remember { Animatable(1f) }
                LaunchedEffect(contagem) { zoom.snapTo(1.7f); zoom.animateTo(1f, spring(dampingRatio = .45f)) }
                Text("$contagem", color = Color.White, fontSize = 160.sp, fontWeight = FontWeight.Black, modifier = Modifier.graphicsLayer { scaleX = zoom.value; scaleY = zoom.value })
                if (mataMata) Chave(noite.etapa(), noite.chave)
            }
            Fase.ERRO -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Não consegui carregar as músicas. Confira a internet.", color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
                BotaoBranco("Tentar de novo") { rodada++ }
            }
            Fase.VENCEDOR -> {
                val m = if (vencedor == 0) a else b
                Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 56.dp, bottom = 56.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(if (sorte) "Empate! Ganhou no sorteio" else "Ganhou!", color = Color(0xFFFFCB2B), fontSize = 32.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                    if (mataMata && noite.campeaoDaChave != null) Text("🏆 Campeã do mata-mata!", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    else if (!mataMata && sequencia >= 2) Text("🔥 $sequencia vitórias seguidas", color = Color(0xFFFF9F1C), fontWeight = FontWeight.Bold)
                    val entrada = remember { Animatable(.4f) }
                    LaunchedEffect(Unit) { entrada.animateTo(1f, spring(dampingRatio = .5f, stiffness = 200f)) }
                    Capa(m, true, Modifier.graphicsLayer { scaleX = entrada.value; scaleY = entrada.value }.padding(12.dp).weight(1f, fill = false).aspectRatio(1.4f))
                    Text(m?.faixa?.title.orEmpty(), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
                    Text(m?.faixa?.artist.orEmpty(), color = Color.Gray, maxLines = 1)
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                        Text("$votosA votos", color = COR_A, fontSize = 22.sp, fontWeight = FontWeight.Black)
                        Text("$votosB votos", color = COR_B, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    }
                    Text("♥ ${if (vencedor == 0) coracoesA else coracoesB}", color = Color.Gray, fontSize = 13.sp)
                    diamantes.maxByOrNull { it.value }?.let { Text("👑 MVP: ${it.key} · ${it.value} 💎", color = Color(0xFFFFCB2B), fontWeight = FontWeight.Bold) }
                    Canvas(Modifier.fillMaxWidth().height(190.dp)) {
                        val vivos = if (vencedor == 0) votosA - baixasA else votosB - baixasB
                        val n = vivos.coerceIn(3, 7)
                        val alt = minOf(size.height * .8f, size.width / n * 1.5f)
                        repeat(n) { i ->
                            boneco(size.width * (i + .5f) / n, size.height - 8f, alt, if (vencedor == 0) COR_A else COR_B, i, tempo, Pose.DANCA)
                        }
                    }
                }
            }
            else -> Column(Modifier.fillMaxSize().padding(start = 10.dp, end = 10.dp, top = 16.dp, bottom = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    when (fase) { Fase.FOGUETE -> "Foguete!"; Fase.BRIGA -> "Porrada!"; else -> "${restante}s" },
                    color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black,
                )
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val votando = fase == Fase.VOTACAO
                    Lado(a, COR_A, votando && tocando == 0, votando, votosA, coracoesA, fogueteA, { if (!congelado(0)) votosA += peso() }, { fogueteA = true }, Modifier.weight(1f))
                    if (mostraB) Lado(b, COR_B, votando && tocando == 1, votando, votosB, coracoesB, fogueteB, { if (!congelado(1)) votosB += peso() }, { fogueteB = true }, Modifier.weight(1f))
                    else Spacer(Modifier.weight(1f))
                }
                BarraCabo(votosA - baixasA, votosB - baixasB, COR_A, COR_B)
                if (fase == Fase.VOTACAO) Chamada(tempo)
                Canvas(Modifier.fillMaxWidth().weight(1f)) {
                    val briga = fase == Fase.BRIGA
                    val vivosA = (votosA - baixasA).coerceAtLeast(0)
                    val vivosB = (votosB - baixasB).coerceAtLeast(0)
                    time(vivosA, 0, COR_A, tempo, if (briga) progresso else -1f, if (vencedor == 0) vivosA else 0, nomesA.values.toList(), vips)
                    time(vivosB, 1, COR_B, tempo, if (briga) progresso else -1f, if (vencedor == 1) vivosB else 0, nomesB.values.toList(), vips)
                    if (briga && progresso in .2f..0.92f) poeira(tempo)
                    bombas.forEach {
                        val p = (tempo - it.inicio) / 1.6f
                        if (p in 0f..1f) foguete(it.de, p, if (it.de == 0) COR_A else COR_B)
                    }
                    if (fase == Fase.FOGUETE) {
                        if (fogueteA) foguete(0, progresso, COR_A)
                        if (fogueteB) foguete(1, progresso, COR_B)
                    }
                }
            }
        }
        if (fase == Fase.VOTACAO) { Coracoes(chuva, tempo, COR_A, COR_B); Feed(avisos) }
        if (fase == Fase.VENCEDOR) Confete(tempo)
        if (fase == Fase.VOTACAO && restante <= 10) RetaFinal(tempo)
        Row(Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xE6222222))) {
            TextButton({ verRanking = true }, Modifier.tvFocus()) { Text("🏆 Ranking", color = Color.White, fontSize = 12.sp) }
            TextButton({ mataMata = !mataMata; noite.zerarChave(); campeao = null; rodada++ }, Modifier.tvFocus()) {
                Text(if (mataMata) "Sair do mata-mata" else "Mata-mata", color = Color.White, fontSize = 12.sp)
            }
        }
        if (verRanking) Ranking(noite) { verRanking = false }
        TextButton({ pedindoLive = true }, Modifier.align(Alignment.TopStart).padding(8.dp).tvFocus()) {
            Text(if (teste) "● Ensaio" else if (estadoLive == "Live conectada") "● AO VIVO" else estadoLive.ifEmpty { "Conectar live" }, color = if (teste || estadoLive == "Live conectada") Color(0xFFE50914) else Color.Gray, fontSize = 12.sp, maxLines = 2, modifier = Modifier.widthIn(max = 120.dp))
        }
        if (pedindoLive) PedirLive(live, teste, { if (teste) noite.limpar(); teste = !teste; pedindoLive = false }) { pedindoLive = false }
        IconButton(onClose, Modifier.align(Alignment.TopEnd).padding(8.dp).tvFocus()) { Icon(Icons.Rounded.Close, "Sair", tint = Color.White) }
    }
}

@Composable
private fun BoxScope.Aviso(texto: String) {
    Text(texto, color = Color.White, fontSize = 20.sp, modifier = Modifier.align(Alignment.Center))
}

/** Capa com o CD saindo pela direita; o CD gira enquanto a música toca. */
@Composable
private fun Capa(m: Musica?, gira: Boolean, modifier: Modifier, borda: Color = Color.Transparent) {
    val img = remember(m) { m?.capa?.asImageBitmap() }
    var angulo by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(gira) {
        var antes = 0L
        while (gira) withFrameMillis {
            if (antes != 0L) angulo = (angulo + (it - antes) * .12f) % 360f
            antes = it
        }
    }
    BoxWithConstraints(modifier) {
        val lado = minOf(maxHeight, maxWidth / 1.4f)
        Box(Modifier.align(Alignment.Center).size(lado * 1.4f, lado)) {
            Box(
                Modifier.align(Alignment.CenterEnd).size(lado * .96f).graphicsLayer { rotationZ = angulo }
                    .clip(CircleShape).background(Color(0xFFB9BCC6)),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    for (k in 4..9) drawCircle(Color(0x55555560), size.minDimension * k / 20f, style = Stroke(2f))
                    drawArc(Color(0xAAFFFFFF), 200f, 40f, true)
                    drawArc(Color(0x8880E8FF), 20f, 35f, true)
                }
                Box(Modifier.size(lado * .36f).clip(CircleShape).background(Color(0xFF26262E))) {
                    if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Box(Modifier.size(lado * .09f).clip(CircleShape).background(Color.Black))
            }
            Box(Modifier.size(lado).clip(RoundedCornerShape(14.dp)).background(Color(0xFF26262E)).border(3.dp, borda, RoundedCornerShape(14.dp))) {
                if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
    }
}

@Composable
private fun BotaoBranco(texto: String, ligado: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.tvFocus(28).clip(RoundedCornerShape(28.dp)).background(if (ligado) Color.White else Color(0xFF55555C))
            .clickable(enabled = ligado, onClick = onClick).padding(horizontal = 30.dp, vertical = 14.dp),
    ) { Text(texto, color = Color.Black, fontSize = 18.sp, fontWeight = FontWeight.Black) }
}

@Composable
private fun Lado(
    m: Musica?, cor: Color, tocando: Boolean, votando: Boolean, votos: Int, coracoes: Int, armado: Boolean,
    onVoto: () -> Unit, onFoguete: () -> Unit, modifier: Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Capa(m, tocando, Modifier.heightIn(max = 140.dp).aspectRatio(1.4f), if (tocando) cor else Color.Transparent)
        Text(m?.faixa?.title.orEmpty(), color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(m?.faixa?.artist.orEmpty(), color = Color.Gray, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val salto = remember { Animatable(1f) }
        LaunchedEffect(votos) { salto.snapTo(1.35f); salto.animateTo(1f, spring(dampingRatio = .4f)) }
        Text("$votos", color = cor, fontSize = 34.sp, fontWeight = FontWeight.Black, modifier = Modifier.graphicsLayer { scaleX = salto.value; scaleY = salto.value })
        Text("♥ $coracoes", color = Color.Gray, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotaoBranco("Votar", votando, onVoto)
            Box(
                Modifier.size(40.dp).tvFocus(20).clip(CircleShape).background(if (armado) cor else Color(0xFF26262E))
                    .clickable(enabled = votando && !armado, onClick = onFoguete),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.RocketLaunch, "Foguete", tint = Color.White, modifier = Modifier.size(22.dp)) }
        }
    }
}

@Composable
private fun PedirLive(live: LiveTikTok, teste: Boolean, onTeste: () -> Unit, onClose: () -> Unit) {
    val prefs = LocalContext.current.getSharedPreferences("disputa_live", 0)
    var usuario by remember { mutableStateOf(prefs.getString("usuario", "").orEmpty()) }
    var chave by remember { mutableStateOf(prefs.getString("chave", "").orEmpty()) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Conectar à live") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(usuario, { usuario = it }, label = { Text("@ do TikTok") }, singleLine = true)
                OutlinedTextField(chave, { chave = it }, label = { Text("Chave do Euler Stream") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                Text("Crie a chave grátis em eulerstream.com. Comente 1 ou 2 para entrar no time e !musica nome para pedir.", fontSize = 12.sp)
                TextButton(onTeste, Modifier.tvFocus()) { Text(if (teste) "Parar ensaio" else "Testar sem live") }
            }
        },
        confirmButton = {
            TextButton(modifier = Modifier.tvFocus(), enabled = usuario.isNotBlank() && chave.isNotBlank(), onClick = {
                prefs.edit().putString("usuario", usuario).putString("chave", chave).apply()
                live.conectar(usuario, chave)
                onClose()
            }) { Text("Conectar") }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocus(), onClick = onClose) { Text("Fechar") } },
    )
}

// ---------- Bonequinhos ----------

private enum class Pose { PARADO, DANCA, SOCO, CAIDO }

private val PELES = listOf(Color(0xFF8D5A3B), Color(0xFFF2C29B), Color(0xFFC98A5E), Color(0xFF6B4129))
private val CABELOS = listOf(Color(0xFF15100E), Color(0xFF4A2E1C), Color(0xFFD9D4D0), Color(0xFF2B1A12))
private val TRACO = Color(0xFF1B1418)

/** Cabeção, olhos grandes, fone e camisa do time. [y] é o chão e [h] a altura total. */
private fun DrawScope.boneco(x: Float, y: Float, h: Float, camisa: Color, i: Int, t: Float, pose: Pose) {
    val fase = t * 8f + i * 1.7f
    val pulo = when (pose) { Pose.DANCA -> abs(sin(fase)) * h * .09f; Pose.PARADO -> abs(sin(fase * .5f)) * h * .025f; else -> 0f }
    val giro = when (pose) { Pose.DANCA -> sin(fase * .5f) * 9f; else -> 0f }
    val base = y - pulo
    rotate(giro, Offset(x, base)) {
        val r = h * .25f
        val cab = Offset(x, base - h + r * 1.15f)
        val ombro = base - h * .48f
        val quadril = base - h * .25f
        val grosso = h * .075f
        for (l in listOf(-1f, 1f)) {
            val passo = if (pose == Pose.DANCA) sin(fase + l) * h * .05f else 0f
            drawLine(Color(0xFF3B4A6B), Offset(x + l * h * .07f, quadril), Offset(x + l * h * .09f + passo, base), grosso, StrokeCap.Round)
            val mao = when (pose) {
                Pose.DANCA -> Offset(x + l * h * .27f, ombro - h * (.10f + .14f * sin(fase + l * 1.5f)))
                Pose.SOCO -> {
                    val soco = if (sin(t * 18f + i + l * 1.6f) > 0f) .36f else .16f
                    Offset(x + l * h * soco, ombro + h * .02f)
                }
                else -> Offset(x + l * h * .21f, quadril)
            }
            drawLine(PELES[i % 4], Offset(x + l * h * .11f, ombro + h * .03f), mao, grosso * .85f, StrokeCap.Round)
            if (pose == Pose.SOCO) drawCircle(PELES[i % 4], grosso * .75f, mao)
        }
        drawRoundRect(camisa, Offset(x - h * .14f, ombro), Size(h * .28f, quadril - ombro + h * .02f), androidx.compose.ui.geometry.CornerRadius(h * .07f))
        drawCircle(TRACO, r * 1.06f, cab)
        drawCircle(PELES[i % 4], r, cab)
        drawArc(CABELOS[i % 4], 180f, 180f, true, Offset(cab.x - r, cab.y - r), Size(r * 2, r * 1.5f))
        drawArc(Color(0xFFFF6B57), 185f, 170f, false, Offset(cab.x - r * 1.12f, cab.y - r * 1.15f), Size(r * 2.24f, r * 2.2f), style = Stroke(r * .14f))
        for (l in listOf(-1f, 1f)) {
            drawRoundRect(Color(0xFFFF6B57), Offset(cab.x + l * r * 1.05f - r * .16f, cab.y - r * .1f), Size(r * .32f, r * .55f), androidx.compose.ui.geometry.CornerRadius(r * .14f))
            val olho = Offset(cab.x + l * r * .38f, cab.y + r * .15f)
            drawCircle(Color.White, r * .27f, olho)
            if (pose == Pose.CAIDO) {
                val k = r * .17f
                drawLine(TRACO, olho - Offset(k, k), olho + Offset(k, k), r * .09f, StrokeCap.Round)
                drawLine(TRACO, olho + Offset(-k, k), olho + Offset(k, -k), r * .09f, StrokeCap.Round)
            } else {
                drawCircle(TRACO, r * .17f, olho)
                drawCircle(Color.White, r * .06f, olho + Offset(r * .06f, -r * .06f))
            }
        }
        drawOval(Color(0xFF7A1F25), Offset(cab.x - r * .14f, cab.y + r * .52f), Size(r * .28f, r * if (pose == Pose.DANCA) .34f else .2f))
    }
}

/** Desenha um time. [briga] < 0 = esperando; de 0 a 1 = luta. Só [sobram] ficam de pé no fim. */
private fun DrawScope.time(total: Int, lado: Int, cor: Color, t: Float, briga: Float, sobram: Int, nomes: List<String>, vips: List<String>) {
    // acima de 30 a tela lota: desenha 30, o número em cima mostra o total
    val n = total.coerceAtMost(30)
    if (n <= 0) return
    val meia = size.width / 2
    val colunas = if (n <= 4) 2 else if (n <= 12) 3 else 5
    val linhas = (n + colunas - 1) / colunas
    val alt = minOf(meia / colunas * 1.45f, size.height / (1f + (linhas - 1) * .5f) * .85f)
    val letra = android.graphics.Paint().apply {
        color = android.graphics.Color.WHITE
        textAlign = android.graphics.Paint.Align.CENTER
        textSize = minOf(11.sp.toPx(), meia / colunas * .24f)
        isAntiAlias = true
    }
    val ultimos = nomes.takeLast(n)
    val ficam = if (sobram <= 0) 0 else (sobram * n / total).coerceAtLeast(1)
    for (i in 0 until n) {
        val linha = i / colunas
        var x = lado * meia + meia * (i % colunas + .5f) / colunas
        var y = size.height - 6f - (linhas - 1 - linha) * alt * .5f
        var pose = Pose.PARADO
        var queda = 0f
        if (briga >= 0f) {
            val ida = (briga * 4f).coerceAtMost(1f)
            val alvo = meia + (if (lado == 0) -1 else 1) * (alt * .2f + (i % colunas) * alt * .17f)
            x += (alvo - x) * ida
            pose = Pose.SOCO
            val cai = if (i >= ficam) .3f + .6f * (i - ficam + 1f) / (n - ficam) else 2f
            if (briga > cai) {
                queda = ((briga - cai) * 7f).coerceAtMost(1f)
                pose = Pose.CAIDO
                x += (if (lado == 0) -1 else 1) * queda * meia * (.35f + (i % 4) * .15f)
                y -= sin(queda * PI.toFloat()) * alt
            } else if (briga > .92f) pose = Pose.DANCA
        }
        rotate((if (lado == 0) -90f else 90f) * queda, Offset(x, y - alt * .3f)) {
            boneco(x, y, alt, cor, i + lado, t, pose)
            ultimos.getOrNull(i)?.let { drawContext.canvas.nativeCanvas.drawText(if (it.take(9) in vips) "👑" + it.take(9) else it.take(9), x, y - alt - 2f, letra) }
        }
    }
}

private fun DrawScope.poeira(t: Float) {
    val c = Offset(size.width / 2, size.height * .72f)
    val r = size.width * .07f
    repeat(9) { i ->
        val o = Offset(sin(t * 7f + i * 2.3f) * r * 1.6f, sin(t * 9f + i * 1.1f) * r)
        drawCircle(Color(0xCCD9D3CC), r * (.45f + (i % 3) * .15f), c + o)
    }
    repeat(6) { i ->
        val o = Offset(sin(t * 11f + i) * r * 3f, sin(t * 13f + i * 2f) * r * 2f)
        drawCircle(Color(0xFFFFCB2B), r * .14f, c + o)
    }
}

private fun DrawScope.foguete(de: Int, p: Float, cor: Color) {
    val x0 = size.width * if (de == 0) .2f else .8f
    val x1 = size.width - x0
    val chao = size.height * .8f
    if (p < .7f) {
        val q = p / .7f
        fun ponto(k: Float) = Offset(x0 + (x1 - x0) * k, chao * k + size.height * .15f * (1 - k) - sin(k * PI.toFloat()) * size.height * .2f)
        for (s in 1..8) drawCircle(Color(0xFFFF9F1C).copy(alpha = 1f - s / 9f), size.width * .025f, ponto((q - s * .025f).coerceAtLeast(0f)))
        drawCircle(cor, size.width * .045f, ponto(q))
        drawCircle(Color.White, size.width * .025f, ponto(q))
    } else {
        val q = (p - .7f) / .3f
        val c = Offset(x1, chao)
        drawCircle(Color(0xFFFF5A1F).copy(alpha = 1f - q), size.width * (.08f + .3f * q), c)
        drawCircle(Color(0xFFFFCB2B).copy(alpha = 1f - q), size.width * (.05f + .18f * q), c)
    }
}

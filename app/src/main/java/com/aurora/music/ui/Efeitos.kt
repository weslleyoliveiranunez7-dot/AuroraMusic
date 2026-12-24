package com.aurora.music.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import androidx.compose.ui.window.Popup
import androidx.compose.foundation.lazy.LazyListState

private val R12 = RoundedCornerShape(12.dp)

/** Texto que se decifra letra por letra. */
@Composable
internal fun decifrado(texto: String): String {
    var saida by remember(texto) { mutableStateOf(texto) }
    LaunchedEffect(texto) {
        if (Movimento.parado) return@LaunchedEffect
        for (n in 0..texto.length) {
            saida = texto.take(n) + texto.drop(n).map { if (it == ' ') ' ' else "#%&@$*?+=".random() }.joinToString("")
            delay(35)
        }
    }
    return saida
}

/** Contador que rola: cada dígito sobe quando muda. */
@Composable
internal fun Rolando(texto: String, cor: Color, tamanho: TextUnit) = Row {
    texto.forEachIndexed { i, d ->
        key(texto.length - i) {
            AnimatedContent(d, transitionSpec = { slideInVertically { it } togetherWith slideOutVertically { -it } }, label = "rola") {
                Text(it.toString(), color = cor, fontSize = tamanho)
            }
        }
    }
}

@Composable
internal fun CheckDesenhado() {
    var feito by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { feito = true }
    val traco by animateFloatAsState(if (feito) 1f else 0f, tween(700), label = "check")
            Canvas(Modifier.size(20.dp)) {
                val a = Offset(size.width * .2f, size.height * .55f)
                val b = Offset(size.width * .42f, size.height * .75f)
                val c = Offset(size.width * .82f, size.height * .28f)
                drawCircle(Color.White.copy(.2f))
                val p = (traco * 2).coerceAtMost(1f)
                val q = (traco * 2 - 1).coerceAtLeast(0f)
                if (p > 0) drawLine(Color(0xFF26D07C), a, a + (b - a) * p, 5f, StrokeCap.Round)
                if (q > 0) drawLine(Color(0xFF26D07C), b, b + (c - b) * q, 5f, StrokeCap.Round)
            }
}

/** Segure para mexer: o cartão acompanha com peso e volta na mola. */
@Composable
internal fun Modifier.peso(): Modifier {
    val pos = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val escopo = rememberCoroutineScope()
    return offset { IntOffset(pos.value.x.roundToInt(), pos.value.y.roundToInt()) }
        .graphicsLayer { rotationZ = (pos.value.x / 40f).coerceIn(-8f, 8f) }
        .pointerInput(Unit) {
            val volta: () -> Unit = { escopo.launch { pos.animateTo(Offset.Zero, spring(.45f, 120f)) } }
            detectDragGesturesAfterLongPress(onDragEnd = volta, onDragCancel = volta) { c, d -> c.consume(); escopo.launch { pos.snapTo(pos.value + d * .7f) } }
        }
}

/** Profundidade de carrossel: quem está perto da borda encolhe e inclina. */
internal fun Modifier.profundidade(estado: LazyListState, i: Int): Modifier = if (Movimento.parado) this else graphicsLayer {
    val info = estado.layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == i } ?: return@graphicsLayer
    val meio = (info.viewportStartOffset + info.viewportEndOffset) / 2f
    val d = ((item.offset + item.size / 2f - meio) / (meio - info.viewportStartOffset).coerceAtLeast(1f)).coerceIn(-1f, 1f)
    val escala = 1f - .12f * d.absoluteValue
    scaleX = escala
    scaleY = escala
    rotationY = -18f * d
}

/** Deslizar para ação. */
@Composable
internal fun Deslizar(texto: String, acao: () -> Unit) {
    var x by remember { mutableFloatStateOf(0f) }
    var fim by remember { mutableFloatStateOf(1f) }
    val agir by rememberUpdatedState(acao)
    val bola = with(androidx.compose.ui.platform.LocalDensity.current) { 52.dp.toPx() }
    BoxWithConstraints(Modifier.fillMaxWidth().height(52.dp).background(Color(0xFF3A0D12), RoundedCornerShape(50))) {
        fim = constraints.maxWidth - bola
        Text(texto, color = Color.White, fontSize = 13.sp, modifier = Modifier.align(Alignment.Center))
        // no controle da TV, o OK também aciona
        Box(Modifier.offset { IntOffset(x.roundToInt(), 0) }.size(52.dp).tvFocus().background(Color(0xFFE50914), RoundedCornerShape(50))
            .onKeyEvent { k -> (k.type == KeyEventType.KeyUp && k.key == Key.DirectionCenter).also { if (it) agir() } }
            .focusable()
            .draggable(rememberDraggableState { x = (x + it).coerceIn(0f, fim) }, Orientation.Horizontal, onDragStopped = { if (x > fim * .85f) agir(); x = 0f }),
            Alignment.Center) { Text("›", color = Color.White, fontSize = 24.sp) }
    }
}

/** Segurar para excluir. No controle da TV, o OK apaga direto. */
@Composable
internal fun SegurarApagar(apagar: () -> Unit) {
    val carga = remember { Animatable(0f) }
    val escopo = rememberCoroutineScope()
    val remover by rememberUpdatedState(apagar)
    Box(Modifier.tvFocus().clip(R12).drawBehind { drawRect(Color(0xFFE50914), size = size.copy(width = size.width * carga.value)) }
        .border(1.dp, Color(0xFFE50914), R12)
        .onKeyEvent { k -> (k.type == KeyEventType.KeyUp && k.key == Key.DirectionCenter).also { if (it) remover() } }
        .focusable()
        .pointerInput(Unit) {
            detectTapGestures(onPress = {
                val enche = escopo.launch { carga.animateTo(1f, tween(1200, easing = LinearEasing)); remover() }
                tryAwaitRelease()
                if (carga.value < 1f) { enche.cancel(); escopo.launch { carga.animateTo(0f) } }
            })
        }.padding(horizontal = 14.dp, vertical = 8.dp)) { Text("Segure para apagar", color = Color.White, fontSize = 12.sp) }
}

/** Pilha de avisos dentro do app. */
object Avisos {
    val lista = mutableStateListOf<String>()
    fun mostrar(texto: String) { lista.add(0, texto) }
}

@Composable
fun PilhaAvisos() {
    val lista = Avisos.lista
    if (lista.isEmpty()) return
    LaunchedEffect(lista.size) { delay(3_500); lista.removeLastOrNullCompat() }
    Popup(Alignment.TopCenter) {
        Box(Modifier.statusBarsPadding().padding(16.dp).width(300.dp).clickable { lista.clear() }) {
            (minOf(lista.size, 3) - 1 downTo 0).forEach { i ->
                Box(Modifier.padding(top = (i * 9).dp, start = (i * 8).dp, end = (i * 8).dp).fillMaxWidth()
                    .background(Color(0xFF2A2A32), R12).border(1.dp, Color.White.copy(.25f), R12).padding(16.dp)) {
                    Text(lista.getOrElse(i) { "" }, color = Color.White, maxLines = 2)
                }
            }
        }
    }
}

private fun MutableList<String>.removeLastOrNullCompat() { if (isNotEmpty()) removeAt(lastIndex) }

/** Tema que escorre: ao trocar a cor, uma onda se espalha pela tela. */
@Composable
fun TemaEscorre() {
    val cor = com.aurora.music.ui.theme.AppAppearance.accent
    val inicial = remember { cor }
    var trocou by remember { mutableStateOf(false) }
    val onda = remember { Animatable(1f) }
    LaunchedEffect(cor) {
        if (cor != inicial) trocou = true
        if (trocou) { onda.snapTo(0f); onda.animateTo(1f, tween(900)) }
    }
    if (!Movimento.parado && onda.value < 1f) Canvas(Modifier.fillMaxSize()) {
        drawCircle(cor.copy(alpha = .7f * (1f - onda.value)), size.maxDimension * 1.4f * onda.value, Offset(size.width, 0f))
    }
}

/** Pulsa quando o valor muda, para confirmar a ação. */
@Composable
internal fun Modifier.pulso(valor: Any): Modifier {
    val onda = remember { Animatable(1f) }
    val inicial = remember { valor }
    var mudou by remember { mutableStateOf(false) }
    LaunchedEffect(valor) {
        if (valor != inicial) mudou = true
        if (mudou) { onda.snapTo(0f); onda.animateTo(1f, tween(600)) }
    }
    return if (Movimento.parado) this else drawBehind {
        if (onda.value < 1f) drawCircle(Color.White.copy(alpha = .5f * (1f - onda.value)), size.minDimension * (.3f + .5f * onda.value))
    }.graphicsLayer {
        val s = 1f + .3f * kotlin.math.sin(onda.value * Math.PI).toFloat()
        scaleX = s
        scaleY = s
    }
}

/** Troca de ícone com desfoque (o desfoque aparece no Android 12 ou mais novo). */
@Composable
internal fun TrocaIcone(icone: androidx.compose.ui.graphics.vector.ImageVector, descricao: String?, cor: Color, modifier: Modifier = Modifier) {
    AnimatedContent(icone, transitionSpec = { (fadeIn(tween(280)) + scaleIn(initialScale = .6f)) togetherWith (fadeOut(tween(200)) + scaleOut(targetScale = .6f)) }, label = "icone") { atual ->
        val desfoque by transition.animateDp(label = "desfoque") { if (it == EnterExitState.Visible) 0.dp else 8.dp }
        Icon(atual, descricao, tint = cor, modifier = modifier.blur(desfoque, BlurredEdgeTreatment.Unbounded))
    }
}

/** Puxou além do fim: a tela estica e volta como elástico. */
@Composable
internal fun Modifier.elastico(): Modifier {
    val puxada = remember { Animatable(0f) }
    val escopo = rememberCoroutineScope()
    val conexao = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
                if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput && available.y != 0f)
                    escopo.launch { puxada.snapTo((puxada.value + available.y * .25f).coerceIn(-180f, 180f)) }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                escopo.launch { puxada.animateTo(0f, spring(.4f, 300f)) }
                return Velocity.Zero
            }
        }
    }
    return if (Movimento.parado) this else nestedScroll(conexao).graphicsLayer {
        translationY = puxada.value * .5f
        scaleY = 1f + puxada.value.absoluteValue / 3000f
    }
}

/** Escurece bem o fundo quando uma janela abre. */
@Composable
fun Escurecer() {
    val janela = (androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
    SideEffect { janela?.setDimAmount(.82f) }
}

/** Ajuste "Reduzir animações". */
object Movimento {
    var reduzir by mutableStateOf(false)
        private set
    private var prefs: android.content.SharedPreferences? = null
    fun init(c: android.content.Context) {
        prefs = c.applicationContext.getSharedPreferences("efeitos", android.content.Context.MODE_PRIVATE)
        reduzir = prefs?.getBoolean("reduzir", false) == true
    }
    fun ligar(v: Boolean) { reduzir = v; prefs?.edit()?.putBoolean("reduzir", v)?.apply() }
    val parado: Boolean get() = reduzir || com.aurora.music.Leve.on
}

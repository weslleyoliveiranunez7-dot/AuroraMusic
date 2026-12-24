package com.aurora.music.ui

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.library.Track
import com.aurora.music.lyrics.LyricsDoc
import com.aurora.music.lyrics.LyricsEngine
import com.aurora.music.lyrics.LyricsPos
import com.aurora.music.lyrics.LyricsState
import com.aurora.music.lyrics.LyricsStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Tela cheia de letras. Só compõe (e só carrega a letra) enquanto está visível. */
@Composable
fun LyricsPanel(
    visible: Boolean,
    track: Track?,
    accent: Color,
    isPlaying: Boolean,
    positionProvider: () -> Long,
    onSeek: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(enabled = visible, onBack = onDismiss)
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 6 },
        exit = fadeOut() + slideOutVertically { it / 6 },
        modifier = Modifier.fillMaxSize(),
    ) {
        LyricsContent(track, accent, isPlaying, positionProvider, onSeek, onDismiss)
    }
}

@Composable
private fun LyricsContent(
    track: Track?,
    accent: Color,
    isPlaying: Boolean,
    positionProvider: () -> Long,
    onSeek: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember { LyricsStore(context) }
    val scope = rememberCoroutineScope()
    val trackId = track?.id

    var reload by remember { mutableIntStateOf(0) }
    var offsetMs by remember(trackId) { mutableIntStateOf(trackId?.let { store.offset(it) } ?: 0) }
    var fontSp by remember { mutableIntStateOf(store.fontSp()) }
    var menuOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }

    val loaded by produceState<LyricsState>(LyricsState.Loading, trackId, reload) {
        value = LyricsState.Loading
        value = if (track == null) LyricsState.None else store.load(track)
    }
    val found = loaded as? LyricsState.Found
    val doc = found?.doc

    // Relógio das letras: só acorda quando pode haver mudança de linha/palavra.
    var pos by remember(trackId) { mutableStateOf(LyricsPos()) }
    LaunchedEffect(doc, offsetMs, isPlaying) {
        if (doc == null || !doc.synced) return@LaunchedEffect
        while (true) {
            val t = positionProvider() + offsetMs
            val p = LyricsEngine.positionAt(doc, t)
            if (p != pos) pos = p
            delay(LyricsEngine.nextDelayMs(doc, t, isPlaying))
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && track != null) {
            scope.launch {
                val text = store.readText(uri)
                if (text == null) {
                    Toast.makeText(context, "Não consegui ler esse arquivo", Toast.LENGTH_SHORT).show()
                } else {
                    store.save(track.id, text, "arquivo importado")
                    reload++
                }
            }
        }
    }
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            store.setFolder(uri)
            track?.let { store.clearSkip(it.id) }
            reload++
            Toast.makeText(context, "Pasta de letras definida", Toast.LENGTH_SHORT).show()
        }
    }
    fun importFile() = importLauncher.launch(arrayOf("*/*"))
    fun pickFolder() {
        // TV box não tem seletor de pastas
        if (!com.aurora.music.BuildConfig.TV_BUILD) folderLauncher.launch(null)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF07070D))
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        // Fundo derivado da capa
        val soft = trackId?.let { CoverLoader.get(it)?.soft }
        if (soft != null) {
            Image(
                bitmap = soft,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Low,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.22f), Color(0xF207070D)),
                ),
            ),
        )

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // Cabeçalho
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Fechar letras", tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        track?.title ?: "Nada tocando",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        track?.artist ?: "",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Opções da letra", tint = Color.White)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Importar arquivo .lrc") },
                            onClick = { menuOpen = false; importFile() },
                        )
                        DropdownMenuItem(
                            text = { Text("Colar ou editar texto") },
                            onClick = { menuOpen = false; editing = true },
                        )
                        DropdownMenuItem(
                            text = { Text(if (store.hasFolder()) "Trocar pasta de letras" else "Escolher pasta de letras") },
                            onClick = { menuOpen = false; pickFolder() },
                        )
                        if (found != null) {
                            DropdownMenuItem(
                                text = { Text("Remover letra") },
                                onClick = {
                                    menuOpen = false
                                    trackId?.let { store.delete(it) }
                                    reload++
                                },
                            )
                        }
                    }
                }
            }

            // Corpo
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    track == null -> Message("Toque uma música da Biblioteca para ver a letra.")
                    loaded is LyricsState.Loading -> Unit
                    doc == null -> NoLyrics(
                        hasFolder = store.hasFolder(),
                        onImport = ::importFile,
                        onPaste = { editing = true },
                        onFolder = ::pickFolder,
                    )
                    doc.synced -> SyncedLyrics(doc, pos, fontSp, offsetMs, accent, onSeek)
                    else -> PlainLyrics(doc, fontSp)
                }
            }

            // Controles de sincronia e tamanho
            if (doc != null) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (doc.synced) {
                        Pill("−0,1 s", "Adiantar letras 100 milissegundos") {
                            offsetMs -= 100; trackId?.let { store.setOffset(it, offsetMs) }
                        }
                        Text(
                            if (offsetMs == 0) "Sincronia" else "${if (offsetMs > 0) "+" else "−"}${abs(offsetMs)} ms",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 13.sp,
                            modifier = Modifier.width(88.dp).clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                offsetMs = 0; trackId?.let { store.setOffset(it, 0) }
                            },
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        Pill("+0,1 s", "Atrasar letras 100 milissegundos") {
                            offsetMs += 100; trackId?.let { store.setOffset(it, offsetMs) }
                        }
                        Spacer(Modifier.width(16.dp))
                    }
                    Pill("A−", "Diminuir texto") { fontSp = (fontSp - 2).coerceAtLeast(18); store.setFontSp(fontSp) }
                    Spacer(Modifier.width(8.dp))
                    Pill("A+", "Aumentar texto") { fontSp = (fontSp + 2).coerceAtMost(40); store.setFontSp(fontSp) }
                }
                Text(
                    buildString {
                        append("Letra: ").append(found?.source ?: "")
                        if (doc.synced) append(" • toque numa linha para ir até ela") else append(" • sem sincronia")
                    },
                    color = Color.White.copy(alpha = 0.4f),
                    fontSize = 11.sp,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }

    if (editing && track != null) {
        var text by remember { mutableStateOf(store.raw(track.id) ?: "") }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { com.aurora.music.ui.Escurecer(); Text("Letra (LRC ou texto)") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth().height(280.dp),
                    placeholder = { Text("[00:12.00]Primeira linha\n[00:15.50]Segunda linha") },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    store.save(track.id, text, "digitada/colada")
                    editing = false
                    reload++
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun SyncedLyrics(
    doc: LyricsDoc,
    pos: LyricsPos,
    fontSp: Int,
    offsetMs: Int,
    accent: Color,
    onSeek: (Long) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val reduceMotion = remember {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }

    // Mantém a linha atual perto do centro.
    LaunchedEffect(pos.line, fontSp) {
        if (pos.line < 0) return@LaunchedEffect
        val viewport = listState.layoutInfo.viewportSize.height
        val offsetPx = -(viewport / 2 - with(density) { 70.dp.roundToPx() })
        if (reduceMotion) listState.scrollToItem(pos.line, offsetPx)
        else listState.animateScrollToItem(pos.line, offsetPx)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 180.dp),
    ) {
        itemsIndexed(doc.lines) { i, line ->
            val distance = if (pos.line < 0) i + 1 else abs(i - pos.line)
            val targetAlpha = when (distance) { 0 -> 1f; 1 -> 0.55f; 2 -> 0.38f; else -> 0.25f }
            val lineAlpha by animateFloatAsState(targetAlpha, tween(if (reduceMotion) 0 else 300), label = "lyricAlpha")
            val scale by animateFloatAsState(
                if (distance == 0) 1f else 0.94f,
                tween(if (reduceMotion) 0 else 300),
                label = "lyricScale",
            )
            val shown = line.text.ifEmpty { "♪" }
            val current = i == pos.line
            val text = if (current && line.words.isNotEmpty() && pos.word >= 0) {
                buildAnnotatedString {
                    line.words.forEachIndexed { wi, w ->
                        val color = if (wi <= pos.word) accent.lighten() else Color.White.copy(alpha = 0.55f)
                        withStyle(SpanStyle(color = color)) { append(w.text) }
                    }
                }
            } else {
                buildAnnotatedString { append(shown) }
            }
            Text(
                text = text,
                color = Color.White,
                fontSize = fontSp.sp,
                lineHeight = (fontSp * 1.25f).sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        this.alpha = lineAlpha
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onSeek((line.startMs - offsetMs).coerceAtLeast(0L)) }
                    .padding(horizontal = 24.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun PlainLyrics(doc: LyricsDoc, fontSp: Int) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp)) {
        itemsIndexed(doc.lines) { _, line ->
            Text(
                line.text.ifEmpty { " " },
                color = Color.White.copy(alpha = 0.9f),
                fontSize = (fontSp - 4).coerceAtLeast(16).sp,
                lineHeight = ((fontSp - 4).coerceAtLeast(16) * 1.35f).sp,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun NoLyrics(hasFolder: Boolean, onImport: () -> Unit, onPaste: () -> Unit, onFolder: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "Sem letra para esta música.",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (hasFolder) "Não achei \"Título.lrc\" nem \"Artista - Título.lrc\" na sua pasta de letras."
            else "Adicione um arquivo .lrc seu, cole o texto ou escolha uma pasta com seus arquivos de letra.",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 14.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Pill("Importar .lrc", "Importar arquivo de letra", onImport)
        Spacer(Modifier.height(10.dp))
        Pill("Colar texto", "Colar ou digitar letra", onPaste)
        Spacer(Modifier.height(10.dp))
        Pill(if (hasFolder) "Trocar pasta de letras" else "Escolher pasta de letras", "Escolher pasta de letras", onFolder)
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp)
    }
}

@Composable
private fun Pill(label: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .semantics { contentDescription = description }
            .background(Color.White.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

/** Clareia a cor de destaque para ter contraste com o fundo escuro. */
private fun Color.lighten(): Color = Color(
    red = red + (1f - red) * 0.45f,
    green = green + (1f - green) * 0.45f,
    blue = blue + (1f - blue) * 0.45f,
    alpha = 1f,
)

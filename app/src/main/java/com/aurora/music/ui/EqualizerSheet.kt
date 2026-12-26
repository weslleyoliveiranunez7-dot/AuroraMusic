package com.aurora.music.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.playback.AudioSettings
import java.util.Locale
import kotlin.math.roundToInt

private val SheetBg = Color(0xFF11111B)
private val SLIDER_H = 200.dp
private val SLIDER_PAD = 14.dp

/** Painel do equalizador + transição entre faixas. Deslizante, sem vidro (não aninha blur). */
@Composable
fun EqualizerSheet(visible: Boolean, accent: Color, onDismiss: () -> Unit) {
    BackHandler(enabled = visible, onBack = onDismiss)

    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )
    }
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            SheetContent(accent, onDismiss)
        }
    }
}

@Composable
private fun SheetContent(accent: Color, onDismiss: () -> Unit) {
    val s by AudioSettings.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.9f)
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(SheetBg)
            .pointerInput(Unit) { detectTapGestures { } } // não deixa o toque "vazar" para o fundo
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        // Cabeçalho
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Equalizador",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = s.eqEnabled,
                onCheckedChange = AudioSettings::setEqEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = accent,
                ),
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = Color.White)
            }
        }

        // Presets
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (s.presetId == AudioSettings.CUSTOM_ID) PresetChip("Personalizado", true, accent) { }
            AudioSettings.presets.forEach { p ->
                PresetChip(p.name, selected = s.eqEnabled && s.presetId == p.id, accent) {
                    AudioSettings.applyPreset(p.id)
                }
            }
        }

        Column(Modifier.horizontalScroll(rememberScrollState())) { Column(Modifier.width(660.dp)) {
        // Valores em dB
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth()) {
            s.bands.forEach { g ->
                Text(
                    formatDb(g),
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 12.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Curva + sliders verticais (a curva passa exatamente sobre cada slider)
        Box(
            Modifier
                .fillMaxWidth()
                .height(SLIDER_H)
                .alpha(if (s.eqEnabled) 1f else 0.45f),
        ) {
            EqCurve(s.bands, accent, Modifier.fillMaxSize())
            Row(Modifier.fillMaxSize()) {
                s.bands.forEachIndexed { i, g ->
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        VerticalBandSlider(
                            value = g,
                            accent = accent,
                            label = "Banda de ${freqLabel(AudioSettings.BAND_FREQS[i])}",
                            onChange = { AudioSettings.setBand(i, it) },
                        )
                    }
                }
            }
        }

        // Frequências
        Row(Modifier.fillMaxWidth()) {
            AudioSettings.BAND_FREQS.forEach { f ->
                Text(
                    freqLabel(f),
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 12.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        } }

        // Pré-amp
        Spacer(Modifier.height(20.dp))
        LabeledValue("Pré-amplificador", formatDb(s.preampDb) + " dB")
        Slider(
            value = s.preampDb,
            onValueChange = AudioSettings::setPreamp,
            valueRange = -AudioSettings.MAX_DB..AudioSettings.MAX_DB,
            colors = sliderColors(accent),
        )

        TextButton(onClick = AudioSettings::resetEq) {
            Text("Restaurar equalizador", color = accent)
        }

        // Transição entre faixas
        Spacer(Modifier.height(12.dp))
        Text(
            "Transição entre faixas",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        LabeledValue("Fade", if (s.fadeSec == 0) "Desligado" else "${s.fadeSec} s")
        Slider(
            value = s.fadeSec.toFloat(),
            onValueChange = { AudioSettings.setFadeSec(it.roundToInt()) },
            valueRange = 0f..AudioSettings.MAX_FADE_SEC.toFloat(),
            steps = AudioSettings.MAX_FADE_SEC - 1,
            colors = sliderColors(accent),
        )
        Text(
            "O volume desce no fim de cada faixa e sobe no começo da próxima. " +
                "Não é sobreposição. Com o fade desligado, as faixas tocam em gapless " +
                "(sem pausa entre elas, quando o arquivo traz essa informação).",
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 12.sp,
            lineHeight = 16.sp,
        )

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Pular silêncio", color = Color.White, fontSize = 15.sp)
                Text(
                    "Corta trechos mudos no meio e no fim das faixas.",
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                )
            }
            Switch(
                checked = s.skipSilence,
                onCheckedChange = AudioSettings::setSkipSilence,
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent),
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun LabeledValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.White, fontSize = 15.sp)
        Text(value, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
    }
}

@Composable
private fun sliderColors(accent: Color) = SliderDefaults.colors(
    thumbColor = Color.White,
    activeTrackColor = accent,
    inactiveTrackColor = Color.White.copy(alpha = 0.2f),
    activeTickColor = Color.White.copy(alpha = 0.5f),
    inactiveTickColor = Color.White.copy(alpha = 0.3f),
)

@Composable
private fun PresetChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) accent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

/** Curva suave que passa pelos 5 ganhos, alinhada com os sliders. */
@Composable
private fun EqCurve(bands: List<Float>, accent: Color, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val pad = SLIDER_PAD.toPx()
        val max = AudioSettings.MAX_DB
        fun y(g: Float) = pad + (1f - (g + max) / (2f * max)) * (h - 2f * pad)

        for (db in listOf(-12f, -6f, 0f, 6f, 12f)) {
            drawLine(
                color = Color.White.copy(alpha = if (db == 0f) 0.28f else 0.08f),
                start = Offset(0f, y(db)),
                end = Offset(w, y(db)),
                strokeWidth = 1.dp.toPx(),
            )
        }

        val n = bands.size
        if (n < 2) return@Canvas
        val xs = FloatArray(n) { w * (it + 0.5f) / n }
        val curve = Path().apply {
            moveTo(xs[0], y(bands[0]))
            for (i in 1 until n) {
                val mx = (xs[i - 1] + xs[i]) / 2f
                cubicTo(mx, y(bands[i - 1]), mx, y(bands[i]), xs[i], y(bands[i]))
            }
        }
        val fill = Path().apply {
            addPath(curve)
            lineTo(xs[n - 1], y(0f))
            lineTo(xs[0], y(0f))
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(accent.copy(alpha = 0.35f), Color.Transparent)))
        drawPath(curve, accent, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Slider vertical: toque ou arraste. -12 dB embaixo, +12 dB em cima. */
@Composable
private fun VerticalBandSlider(value: Float, accent: Color, label: String, onChange: (Float) -> Unit) {
    val currentOnChange by rememberUpdatedState(onChange)
    Canvas(
        Modifier
            .width(44.dp)
            .fillMaxHeight()
            .semantics {
                contentDescription = label
                stateDescription = formatDb(value) + " dB"
            }
            .pointerInput(Unit) {
                val pad = SLIDER_PAD.toPx()
                fun toDb(y: Float): Float {
                    val f = ((y - pad) / (size.height - 2f * pad)).coerceIn(0f, 1f)
                    return (1f - 2f * f) * AudioSettings.MAX_DB
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    currentOnChange(toDb(down.position.y))
                    drag(down.id) { change ->
                        currentOnChange(toDb(change.position.y))
                        change.consume()
                    }
                }
            },
    ) {
        val pad = SLIDER_PAD.toPx()
        val max = AudioSettings.MAX_DB
        fun y(g: Float) = pad + (1f - (g + max) / (2f * max)) * (size.height - 2f * pad)
        val cx = size.width / 2f
        val trackW = 4.dp.toPx()

        drawLine(Color.White.copy(alpha = 0.15f), Offset(cx, pad), Offset(cx, size.height - pad), trackW, StrokeCap.Round)
        drawLine(accent, Offset(cx, y(0f)), Offset(cx, y(value)), trackW, StrokeCap.Round)
        drawCircle(accent.copy(alpha = 0.35f), radius = 14.dp.toPx(), center = Offset(cx, y(value)))
        drawCircle(Color.White, radius = 8.dp.toPx(), center = Offset(cx, y(value)))
    }
}

private fun formatDb(g: Float): String = String.format(Locale.ROOT, "%+.1f", g).replace('.', ',')

private fun freqLabel(hz: Int): String =
    if (hz >= 1000) {
        val k = hz / 1000f
        (if (k == k.toInt().toFloat()) "${k.toInt()} kHz" else String.format(Locale.ROOT, "%.1f kHz", k).replace('.', ','))
    } else {
        "$hz Hz"
    }

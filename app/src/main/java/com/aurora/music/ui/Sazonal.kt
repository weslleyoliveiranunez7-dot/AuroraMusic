package com.aurora.music.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

enum class Epoca { NATAL, ANO_NOVO }

/** Natal em 24 e 25/12; Ano Novo em 31/12 e 1/1, pela data do aparelho. */
fun epocaHoje(c: Calendar = Calendar.getInstance()): Epoca? {
    val mes = c.get(Calendar.MONTH)
    val dia = c.get(Calendar.DAY_OF_MONTH)
    return when {
        mes == Calendar.DECEMBER && (dia == 24 || dia == 25) -> Epoca.NATAL
        (mes == Calendar.DECEMBER && dia == 31) || (mes == Calendar.JANUARY && dia == 1) -> Epoca.ANO_NOVO
        else -> null
    }
}

/** Frase do topo do início nas datas festivas. */
fun saudacaoSazonal(): String? = when (epocaHoje()) {
    Epoca.NATAL -> "🎄 Feliz Natal!"
    Epoca.ANO_NOVO ->
        if (Calendar.getInstance().get(Calendar.MONTH) == Calendar.DECEMBER) "🎆 Boa virada!"
        else "🎆 Feliz Ano Novo!"
    null -> null
}

private val LUZES = listOf(Color(0xFFE50914), Color(0xFF2ECC71), Color(0xFFFFC53D), Color(0xFF4DA3FF))
private val FOGOS = listOf(Color(0xFFFFD54A), Color(0xFFFF5C8A), Color(0xFF5CE1FF), Color(0xFFB98CFF), Color.White)

/** Enfeite desenhado por cima das telas. Não recebe toques. */
@Composable
fun TemaSazonal(modifier: Modifier = Modifier) {
    // confere de minuto em minuto, para virar à meia-noite com o app aberto
    var epoca by remember { mutableStateOf(epocaHoje()) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); epoca = epocaHoje() } }
    val atual = epoca ?: return

    val parado = Movimento.parado || com.aurora.music.Leve.on
    var tempo by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(parado) {
        if (parado) return@LaunchedEffect
        val inicio = withFrameMillis { it }
        while (true) withFrameMillis { tempo = (it - inicio) / 1000f }
    }

    Canvas(modifier.fillMaxSize()) {
        val t = tempo
        when (atual) {
            Epoca.NATAL -> {
                // pisca-pisca no alto
                val n = (size.width / 36.dp.toPx()).toInt().coerceAtLeast(6)
                val passo = size.width / n
                for (i in 0 until n) {
                    val x = passo * (i + .5f)
                    val y = 6.dp.toPx() + if (i % 2 == 0) 0f else 5.dp.toPx()
                    val brilho = if (parado) 1f else .45f + .55f * ((sin(t * 3f + i * 1.7f) + 1f) / 2f)
                    val cor = LUZES[i % LUZES.size]
                    drawCircle(cor.copy(alpha = .22f * brilho), 9.dp.toPx(), Offset(x, y))
                    drawCircle(cor.copy(alpha = brilho), 3.dp.toPx(), Offset(x, y))
                }
                // neve
                if (!parado) for (i in 0 until 55) {
                    val velocidade = .035f + (i % 7) * .008f
                    val y = ((i * .137f + t * velocidade) % 1f) * size.height
                    val x = ((i * .618f) % 1f) * size.width + sin(t + i) * 12.dp.toPx()
                    drawCircle(Color.White.copy(alpha = .25f + (i % 4) * .12f), (1 + i % 3).dp.toPx(), Offset(x, y))
                }
            }
            Epoca.ANO_NOVO -> if (!parado) {
                // quatro fogos se revezando no céu
                for (f in 0 until 4) {
                    val relogio = t / 2.6f + f * .27f
                    val volta = relogio.toInt()
                    val p = relogio - volta
                    if (p > .7f) continue
                    val k = p / .7f
                    val centro = Offset(
                        size.width * (.12f + ((f * .31f + volta * .47f) % .76f)),
                        size.height * (.08f + ((f * .19f + volta * .29f) % .34f)),
                    )
                    val raio = 90.dp.toPx() * (1f - (1f - k) * (1f - k))
                    val cor = FOGOS[(f + volta) % FOGOS.size].copy(alpha = (1f - k) * .85f)
                    for (r in 0 until 16) {
                        val a = (r / 16f) * 2f * PI.toFloat()
                        val queda = Offset(0f, 30.dp.toPx() * k * k)
                        val dir = Offset(cos(a), sin(a))
                        drawLine(cor, centro + dir * (raio * .75f) + queda, centro + dir * raio + queda, 2.5.dp.toPx(), StrokeCap.Round)
                    }
                }
            } else {
                // sem animação: só um fio de confete no alto
                for (i in 0 until 24) drawCircle(FOGOS[i % FOGOS.size].copy(alpha = .8f), 3.dp.toPx(),
                    Offset(size.width * (i + .5f) / 24f, (6 + (i % 3) * 4).dp.toPx()))
            }
        }
    }
}

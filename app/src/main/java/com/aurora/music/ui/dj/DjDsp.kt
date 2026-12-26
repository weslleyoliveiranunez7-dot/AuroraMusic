package com.aurora.music.ui.dj

// Só Kotlin puro (sem Android): motor dos decks, efeitos, tonalidade e ordem do mix automático.

import kotlin.math.*

const val TAXA = 44_100

/* ---------- curva desenhada ---------- */

/** Volume no ponto t (0 a 1) de uma curva com pontos igualmente espaçados. */
fun naCurva(pontos: FloatArray, t: Float): Float {
    val x = t.coerceIn(0f, 1f) * (pontos.size - 1)
    val i = x.toInt().coerceAtMost(pontos.size - 2)
    return pontos[i] + (pontos[i + 1] - pontos[i]) * (x - i)
}

/* ---------- efeitos ---------- */

enum class Efeito(val nome: String) {
    ECO("Eco"), REVERB("Reverb"), FLANGER("Flanger"), PHASER("Phaser"), CHORUS("Chorus"), DISTORCAO("Distorção"),
    CRUSH("Bitcrusher"), GRAVES("Só graves"), AGUDOS("Só agudos"), TREMOLO("Tremolo"), GATE("Gate"), PAN("Auto-pan")
}

/** Cadeia de efeitos estéreo. A interface liga e desliga; só a thread de áudio chama [processar]. */
class Efeitos {
    @Volatile var ligados = 0
    @Volatile var forca = .5f
    @Volatile var bpm = 120

    private val eco = FloatArray(TAXA * 2)
    private var iEco = 0
    private val combs = Array(2) { l -> intArrayOf(1557, 1617, 1491, 1422).map { FloatArray(it + l * 23) }.toTypedArray() }
    private val iComb = Array(2) { IntArray(4) }
    private val passa = Array(2) { l -> arrayOf(FloatArray(225 + l * 23), FloatArray(556 + l * 23)) }
    private val iPassa = Array(2) { IntArray(2) }
    private val mod = Array(2) { FloatArray(2048) }
    private var iMod = 0
    private val fase = Array(2) { FloatArray(4) }
    private val lp = Array(2) { FloatArray(2) }
    private val hp = Array(2) { FloatArray(2) }
    private val preso = FloatArray(2)
    private var cont = 0
    private var n = 0L

    fun liga(e: Efeito) = ligados and (1 shl e.ordinal) != 0
    fun alternar(e: Efeito) { ligados = ligados xor (1 shl e.ordinal) }

    private fun atrasado(buf: FloatArray, atraso: Float): Float {
        var p = iMod - atraso
        if (p < 0) p += buf.size
        val i = p.toInt()
        val f = p - i
        return buf[i % buf.size] * (1 - f) + buf[(i + 1) % buf.size] * f
    }

    /** [b] tem amostras estéreo intercaladas na escala -32768..32767. */
    fun processar(b: FloatArray, quadros: Int) {
        val m = ligados
        if (m == 0) return
        fun on(e: Efeito) = m and (1 shl e.ordinal) != 0
        val f = forca.coerceIn(0f, 1f)
        val batida = TAXA * 60 / bpm.coerceIn(60, 200)
        val atrasoEco = (batida * 3 / 4).coerceIn(1, eco.size / 2 - 1) * 2
        for (q in 0 until quadros) {
            val seg = n.toDouble() / TAXA
            for (l in 0..1) {
                var x = b[q * 2 + l]
                if (on(Efeito.DISTORCAO)) x = tanh(x / 32768f * (1 + 12 * f)) * 32768f * (1 - .4f * f)
                if (on(Efeito.CRUSH)) {
                    if (cont == 0) preso[l] = x
                    val degrau = 64f + 2000f * f
                    x = (preso[l] / degrau).roundToInt() * degrau
                }
                if (on(Efeito.GRAVES)) {
                    val k = .6f * (1 - f) * (1 - f) + .012f
                    lp[l][0] += k * (x - lp[l][0]); lp[l][1] += k * (lp[l][0] - lp[l][1]); x = lp[l][1]
                }
                if (on(Efeito.AGUDOS)) {
                    val k = .01f + .45f * f * f
                    hp[l][0] += k * (x - hp[l][0]); x -= hp[l][0]
                    hp[l][1] += k * (x - hp[l][1]); x -= hp[l][1]
                }
                if (on(Efeito.PHASER)) {
                    val c = (.2 + .6 * (.5 + .5 * sin(2 * PI * .4 * seg + l))).toFloat()
                    var y = x
                    for (s in 0..3) {
                        val saida = -c * y + fase[l][s]
                        fase[l][s] = y + c * saida
                        y = saida
                    }
                    x = x * (1 - f / 2) + y * (f / 2)
                }
                mod[l][iMod] = x
                if (on(Efeito.FLANGER)) {
                    val d = (20 + 200 * (.5 + .5 * sin(2 * PI * .25 * seg))).toFloat()
                    x = (x + atrasado(mod[l], d) * f) / (1 + f * .5f)
                }
                if (on(Efeito.CHORUS)) {
                    val d = (900 + 250 * sin(2 * PI * 1.1 * seg + l * 2)).toFloat()
                    x = (x + atrasado(mod[l], d) * f) / (1 + f * .5f)
                }
                if (on(Efeito.ECO)) {
                    val i = (iEco + l) % atrasoEco
                    val r = eco[i]
                    eco[i] = x + r * (.3f + .5f * f)
                    x += r * f
                }
                if (on(Efeito.REVERB)) {
                    var soma = 0f
                    for (c in 0..3) {
                        val buf = combs[l][c]
                        val i = iComb[l][c]
                        val y = buf[i]
                        buf[i] = x + y * (.7f + .22f * f)
                        iComb[l][c] = (i + 1) % buf.size
                        soma += y
                    }
                    soma /= 4
                    for (a in 0..1) {
                        val buf = passa[l][a]
                        val i = iPassa[l][a]
                        val y = buf[i]
                        buf[i] = soma + y * .5f
                        iPassa[l][a] = (i + 1) % buf.size
                        soma = y - soma * .5f
                    }
                    x = x * (1 - f * .3f) + soma * f * .7f
                }
                val tempo = (n % batida).toFloat() / batida
                if (on(Efeito.TREMOLO)) x *= 1 - f * (.5f + .5f * cos(2 * PI.toFloat() * tempo * 2))
                if (on(Efeito.GATE) && (tempo * 4) % 1f > .5f) x *= 1 - f
                if (on(Efeito.PAN)) {
                    val p = (.5 + .5 * sin(2 * PI * n / (batida * 4.0))).toFloat()
                    x *= 1 - f * (if (l == 0) p else 1 - p)
                }
                b[q * 2 + l] = x
            }
            iMod = (iMod + 1) % mod[0].size
            iEco = (iEco + 2) % atrasoEco
            cont = (cont + 1) % (1 + (f * 20).toInt())
            n++
        }
    }
}

/* ---------- decks e sampler ---------- */

/** Música inteira na memória, lida em qualquer velocidade (inclusive para trás, no scratch). */
class DeckMotor {
    class Som(val pcm: ShortArray, val quadros: Int)

    @Volatile var som: Som? = null
        private set
    @Volatile var pos = 0.0
        private set
    @Volatile private var salto = -1.0
    @Volatile var tocando = false
    @Volatile var velocidade = 1f
    @Volatile var volume = 1f
    @Volatile var arranhando = false
        private set
    @Volatile private var alvo = 0.0
    /** Início e fim do loop em quadros; nulo = sem loop. */
    @Volatile var loop: Pair<Double, Double>? = null
    val efeitos = Efeitos()

    fun carregar(s: Som) { tocando = false; loop = null; velocidade = 1f; som = s; pular(0.0) }
    fun descarregar() { tocando = false; loop = null; som = null }
    fun pular(p: Double) { salto = p.coerceAtLeast(0.0); pos = salto }
    fun pegar() { alvo = pos; arranhando = true }
    fun girar(quadros: Double) { alvo = (alvo + quadros).coerceIn(0.0, (som?.quadros ?: 1) - 1.0) }
    fun soltar() { arranhando = false }

    /** Liga um loop de [batidas] a partir de onde está; tocar de novo no mesmo tamanho desliga. */
    fun alternarLoop(batidas: Double) {
        val tam = batidas * TAXA * 60 / efeitos.bpm.coerceAtLeast(1)
        val atual = loop
        loop = if (atual != null && abs(atual.second - atual.first - tam) < 1) null
        else (atual?.first ?: pos).let { it to it + tam }
    }

    fun ler(b: FloatArray, quadros: Int) {
        b.fill(0f, 0, quadros * 2)
        val s = som ?: return
        var p = pos
        val pulo = salto
        if (pulo >= 0) { p = pulo; salto = -1.0 }
        val mao = arranhando
        if (mao || tocando) {
            val passo = if (mao) ((alvo - p) / (quadros * 1.5)).coerceIn(-8.0, 8.0) else velocidade.toDouble()
            // disco quase parado na mão não faz som
            val ganho = if (mao) min(1.0, abs(passo) * 10).toFloat() else 1f
            val l = if (mao) null else loop
            for (q in 0 until quadros) {
                if (l != null && p >= l.second) p = l.first + (p - l.second) % (l.second - l.first)
                val i = p.toInt()
                if (i >= 0 && i < s.quadros - 1) {
                    val f = (p - i).toFloat()
                    for (c in 0..1) b[q * 2 + c] = (s.pcm[i * 2 + c] * (1 - f) + s.pcm[i * 2 + 2 + c] * f) * ganho
                } else if (!mao && i >= s.quadros - 1) tocando = false
                p = (p + passo).coerceIn(0.0, s.quadros.toDouble())
            }
        }
        if (salto < 0) pos = p // um pulo pedido durante o bloco não é sobrescrito
    }
}

class Pad {
    @Volatile var som: ShortArray? = null
    @Volatile var pos = -1
}

class Mesa {
    val a = DeckMotor()
    val b = DeckMotor()
    val pads = Array(8) { Pad() }
    /** 0 = só A, 1 = só B. */
    @Volatile var cross = .5f
    private val ba = FloatArray(8192)
    private val bb = FloatArray(8192)

    /** Copia o loop atual (ou um compasso a partir da posição) do deck para o pad. */
    fun capturar(pad: Pad, d: DeckMotor): Boolean {
        val s = d.som ?: return false
        val l = d.loop
        val ini = (l?.first ?: d.pos).toInt().coerceIn(0, s.quadros)
        val fim = (l?.second?.toInt() ?: (ini + TAXA * 240 / d.efeitos.bpm.coerceAtLeast(1))).coerceAtMost(s.quadros)
        if (fim <= ini) return false
        pad.pos = -1
        pad.som = s.pcm.copyOfRange(ini * 2, fim * 2)
        return true
    }

    /** Gera [quadros] (até 4096) da saída estéreo. */
    fun render(saida: ShortArray, quadros: Int) {
        a.ler(ba, quadros)
        b.ler(bb, quadros)
        a.efeitos.processar(ba, quadros)
        b.efeitos.processar(bb, quadros)
        // no meio os dois ficam cheios; só o lado oposto vai baixando
        val x = cross
        val ga = a.volume * min(1f, (1 - x) * 2)
        val gb = b.volume * min(1f, x * 2)
        for (i in 0 until quadros * 2) ba[i] = ba[i] * ga + bb[i] * gb
        for (pad in pads) {
            val s = pad.som ?: continue
            var p = pad.pos
            if (p < 0) continue
            var i = 0
            while (i < quadros * 2 && p < s.size) ba[i++] += s[p++].toFloat()
            pad.pos = if (p >= s.size) -1 else p
        }
        for (i in 0 until quadros * 2) saida[i] = ba[i].coerceIn(-32768f, 32767f).toInt().toShort()
    }
}

/* ---------- tonalidade ---------- */

private val NOTAS = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
private val MAIOR = doubleArrayOf(6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88)
private val MENOR = doubleArrayOf(6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17)

class Tom(val nota: Int, val menor: Boolean) {
    /** Número e letra da roda Camelot (8B = Dó maior, 8A = Lá menor). */
    val numero = (((if (menor) nota + 3 else nota) % 12) * 7 + 7) % 12 + 1
    val camelot = "$numero${if (menor) "A" else "B"}"
    val nome = "${NOTAS[nota]}${if (menor) "m" else ""} ($camelot)"

    fun distancia(o: Tom): Int {
        val d = abs(numero - o.numero)
        return min(d, 12 - d) + if (menor != o.menor) 1 else 0
    }
}

/** Estima o tom de um áudio mono a [taxa] Hz: energia por nota comparada com os perfis maior e menor. */
fun estimarTom(mono: FloatArray, taxa: Int): Tom? {
    val bloco = 4096
    if (mono.size < bloco) return null
    val janela = FloatArray(bloco) { (.5 - .5 * cos(2 * PI * it / (bloco - 1))).toFloat() }
    val notas = IntArray(48) { 36 + it } // Dó2 a Si5
    val coef = DoubleArray(48) { 2 * cos(2 * PI * 440.0 * 2.0.pow((notas[it] - 69) / 12.0) / taxa) }
    val croma = DoubleArray(12)
    val x = DoubleArray(bloco)
    var ini = 0
    while (ini + bloco <= mono.size) {
        for (i in 0 until bloco) x[i] = (mono[ini + i] * janela[i]).toDouble()
        for (k in notas.indices) {
            var s1 = 0.0
            var s2 = 0.0
            for (v in x) { val s = v + coef[k] * s1 - s2; s2 = s1; s1 = s }
            croma[notas[k] % 12] += sqrt(max(0.0, s1 * s1 + s2 * s2 - coef[k] * s1 * s2))
        }
        ini += bloco
    }
    if (croma.sum() < 1e-3) return null
    val media = croma.average()
    fun correlacao(perfil: DoubleArray, t: Int): Double {
        val mp = perfil.average()
        var s = 0.0
        var a = 0.0
        var b = 0.0
        for (i in 0..11) {
            val u = croma[(i + t) % 12] - media
            val v = perfil[i] - mp
            s += u * v; a += u * u; b += v * v
        }
        return s / sqrt(a * b + 1e-12)
    }
    return (0..23).map { Tom(it % 12, it >= 12) }
        .maxByOrNull { correlacao(if (it.menor) MENOR else MAIOR, it.nota) }
}

/* ---------- mix automático ---------- */

/** Quanto acelerar B para casar com A; 1 se a diferença passar de 12%. */
fun razao(bpmA: Int, bpmB: Int): Float {
    var r = bpmA.toFloat() / bpmB
    if (r > 1.5f) r /= 2 else if (r < .67f) r *= 2
    return if (r in .88f..1.12f) r else 1f
}

private fun custo(bpmA: Int, tomA: Tom?, bpmB: Int, tomB: Tom?): Float {
    var r = bpmA.toFloat() / bpmB.coerceAtLeast(1)
    if (r > 1.5f) r /= 2 else if (r < .67f) r *= 2
    return abs(r - 1) * 25 + (if (tomA != null && tomB != null) tomA.distancia(tomB) else 3)
}

/** Ordem de reprodução: começa na primeira e escolhe sempre a mais parecida em ritmo e tom. */
fun ordenar(bpms: List<Int>, tons: List<Tom?>): List<Int> {
    if (bpms.isEmpty()) return emptyList()
    val ordem = mutableListOf(0)
    val resto = (1 until bpms.size).toMutableList()
    while (resto.isNotEmpty()) {
        val u = ordem.last()
        val prox = resto.minByOrNull { custo(bpms[u], tons[u], bpms[it], tons[it]) }!!
        ordem += prox
        resto.remove(prox)
    }
    return ordem
}

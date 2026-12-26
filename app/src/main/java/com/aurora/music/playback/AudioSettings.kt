package com.aurora.music.playback

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.ln
import kotlin.math.roundToInt

data class EqPreset(val id: String, val name: String, val gains: List<Float>)

data class AudioSettingsState(
    val eqEnabled: Boolean = false,
    val presetId: String = "flat",
    /** Ganho em dB das 5 bandas fixas da interface (ver [AudioSettings.BAND_FREQS]). */
    val bands: List<Float> = List(AudioSettings.BAND_COUNT) { 0f },
    /** Pré-amplificador em dB (-12..+12). */
    val preampDb: Float = 0f,
    /** Fade de volume no fim/início de cada faixa, em segundos (0 = desligado). */
    val fadeSec: Int = 0,
    val skipSilence: Boolean = false,
)

/**
 * Configurações de áudio (equalizador, fade, pular silêncio), salvas em SharedPreferences.
 * UI e serviço rodam no mesmo processo, então compartilham este objeto (mesmo padrão do SleepTimer).
 *
 * O equalizador da interface tem 5 bandas fixas; o [AudioEffectsEngine] converte para as bandas
 * reais de cada aparelho por interpolação de frequência. Assim presets e ajustes valem em qualquer celular.
 */
object AudioSettings {
    const val BAND_COUNT = 15
    val BAND_FREQS = intArrayOf(25, 40, 63, 100, 160, 250, 400, 630, 1000, 1600, 2500, 4000, 6300, 10000, 16000)
    private val ANTIGAS = intArrayOf(60, 230, 910, 3600, 14000)
    const val MAX_DB = 12f
    const val MAX_FADE_SEC = 10
    const val CUSTOM_ID = "custom"

    val presets: List<EqPreset> = listOf(
        EqPreset("flat", "Plano", expandir(listOf(0f, 0f, 0f, 0f, 0f))),
        EqPreset("bass", "Graves", expandir(listOf(6f, 4f, 0f, 0f, 0f))),
        EqPreset("treble", "Agudos", expandir(listOf(0f, 0f, 0f, 3f, 6f))),
        EqPreset("rock", "Rock", expandir(listOf(4f, 2f, -2f, 3f, 5f))),
        EqPreset("pop", "Pop", expandir(listOf(-1f, 2f, 4f, 2f, -1f))),
        EqPreset("electronic", "Eletrônica", expandir(listOf(5f, 3f, -1f, 2f, 4f))),
        EqPreset("hiphop", "Hip-Hop", expandir(listOf(5f, 4f, 0f, 1f, 3f))),
        EqPreset("jazz", "Jazz", expandir(listOf(3f, 1f, -1f, 2f, 3f))),
        EqPreset("classical", "Clássica", expandir(listOf(3f, 2f, -1f, 2f, 3f))),
        EqPreset("vocal", "Vocal", expandir(listOf(-2f, 0f, 3f, 3f, 1f))),
    )

    private const val PREFS = "aurora_audio"
    private var prefs: SharedPreferences? = null

    private val _state = MutableStateFlow(AudioSettingsState())
    val state: StateFlow<AudioSettingsState> = _state.asStateFlow()

    /** Pode ser chamado várias vezes; só a primeira vale. */
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        _state.value = load(p)
    }

    // ---------- Alterações (qualquer ajuste de equalizador liga o equalizador) ----------

    fun setEqEnabled(enabled: Boolean) = commit(_state.value.copy(eqEnabled = enabled))

    fun applyPreset(id: String) {
        val preset = presets.firstOrNull { it.id == id } ?: return
        commit(_state.value.copy(eqEnabled = true, presetId = preset.id, bands = preset.gains))
    }

    fun setBand(index: Int, db: Float) {
        if (index !in 0 until BAND_COUNT) return
        val rounded = ((db.coerceIn(-MAX_DB, MAX_DB)) * 2f).roundToInt() / 2f
        val current = _state.value
        if (current.bands[index] == rounded) return
        val bands = current.bands.toMutableList().also { it[index] = rounded }
        commit(current.copy(eqEnabled = true, bands = bands, presetId = matchPreset(bands)))
    }

    fun setPreamp(db: Float) {
        val rounded = (db.coerceIn(-MAX_DB, MAX_DB) * 2f).roundToInt() / 2f
        if (_state.value.preampDb == rounded) return
        commit(_state.value.copy(eqEnabled = true, preampDb = rounded))
    }

    fun resetEq() = commit(_state.value.copy(presetId = "flat", bands = List(BAND_COUNT) { 0f }, preampDb = 0f))

    fun setFadeSec(sec: Int) = commit(_state.value.copy(fadeSec = sec.coerceIn(0, MAX_FADE_SEC)))

    fun setSkipSilence(enabled: Boolean) = commit(_state.value.copy(skipSilence = enabled))

    // ---------- Utilitário usado pelo motor e pela UI ----------

    /** Ganho (dB) na frequência [hz], interpolando as bandas em escala logarítmica. */
    fun gainAtFrequency(hz: Float, bands: List<Float>): Float =
        if (bands.size != BAND_COUNT) 0f else interpolar(hz, BAND_FREQS, bands)

    private fun interpolar(hz: Float, freqs: IntArray, ganhos: List<Float>): Float {
        if (hz <= freqs.first()) return ganhos.first()
        for (i in 0 until freqs.size - 1) {
            val lo = freqs[i].toFloat()
            val hi = freqs[i + 1].toFloat()
            if (hz <= hi) return ganhos[i] + (ganhos[i + 1] - ganhos[i]) * (ln(hz) - ln(lo)) / (ln(hi) - ln(lo))
        }
        return ganhos.last()
    }

    /** Converte um ajuste antigo de 5 bandas para as 15 atuais (passos de 0,5 dB). */
    private fun expandir(g: List<Float>): List<Float> =
        BAND_FREQS.map { (interpolar(it.toFloat(), ANTIGAS, g) * 2f).roundToInt() / 2f }

    // ---------- Interno ----------

    private fun matchPreset(bands: List<Float>): String =
        presets.firstOrNull { it.gains == bands }?.id ?: CUSTOM_ID

    private fun commit(next: AudioSettingsState) {
        _state.value = next
        val p = prefs ?: return
        p.edit()
            .putBoolean("eqEnabled", next.eqEnabled)
            .putString("preset", next.presetId)
            .putString("bands", next.bands.joinToString(","))
            .putFloat("preamp", next.preampDb)
            .putInt("fadeSec", next.fadeSec)
            .putBoolean("skipSilence", next.skipSilence)
            .apply()
    }

    private fun load(p: SharedPreferences): AudioSettingsState {
        val bands = p.getString("bands", null)
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?.let { if (it.size == ANTIGAS.size) expandir(it) else it }
            ?.takeIf { it.size == BAND_COUNT }
            ?.map { it.coerceIn(-MAX_DB, MAX_DB) }
            ?: List(BAND_COUNT) { 0f }
        return AudioSettingsState(
            eqEnabled = p.getBoolean("eqEnabled", false),
            presetId = p.getString("preset", null) ?: matchPreset(bands),
            bands = bands,
            preampDb = p.getFloat("preamp", 0f).coerceIn(-MAX_DB, MAX_DB),
            fadeSec = p.getInt("fadeSec", 0).coerceIn(0, MAX_FADE_SEC),
            skipSilence = p.getBoolean("skipSilence", false),
        )
    }
}

package com.aurora.music.playback

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import kotlin.math.roundToInt

/** Ferramentas de reprodução: velocidade, tom, pausar ao fim da faixa e repetição A–B. UI e serviço dividem este objeto. */
object ExtraSettings {
    private var prefs: SharedPreferences? = null
    private val speedState = mutableStateOf(1f)
    private val pitchState = mutableStateOf(1f)
    private val pauseState = mutableStateOf(false)
    private val loopAState = mutableStateOf(-1L)
    private val loopBState = mutableStateOf(-1L)

    private val continuarState = mutableStateOf(false)
    /** Fim da fila: seguir com músicas parecidas. */
    val continuar: Boolean get() = continuarState.value
    fun setContinuar(v: Boolean) { continuarState.value = v; prefs?.edit()?.putBoolean("continuar", v)?.apply() }
    val speed: Float get() = speedState.value
    val pitch: Float get() = pitchState.value
    val pauseAtEnd: Boolean get() = pauseState.value
    val loopA: Long get() = loopAState.value
    val loopB: Long get() = loopBState.value

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences("extra_playback", Context.MODE_PRIVATE)
        prefs = p
        continuarState.value = p.getBoolean("continuar", false)
        speedState.value = p.getFloat("speed", 1f).coerceIn(0.5f, 2f)
        pitchState.value = p.getFloat("pitch", 1f).coerceIn(0.7f, 1.3f)
    }

    private fun step(v: Float) = (v * 20f).roundToInt() / 20f

    fun setSpeed(v: Float) { val x = step(v.coerceIn(0.5f, 2f)); speedState.value = x; prefs?.edit()?.putFloat("speed", x)?.apply() }
    fun setPitch(v: Float) { val x = step(v.coerceIn(0.7f, 1.3f)); pitchState.value = x; prefs?.edit()?.putFloat("pitch", x)?.apply() }
    fun setPauseAtEnd(v: Boolean) { pauseState.value = v }
    fun setLoopA(ms: Long) { loopAState.value = ms }
    fun setLoopB(ms: Long) { loopBState.value = ms }
    fun clearLoop() { loopAState.value = -1L; loopBState.value = -1L }
    fun resetPlayback() { setSpeed(1f); setPitch(1f); setPauseAtEnd(false); clearLoop() }
}

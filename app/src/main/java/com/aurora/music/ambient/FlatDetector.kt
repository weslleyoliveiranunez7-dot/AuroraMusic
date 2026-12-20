package com.aurora.music.ambient

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.sqrt

/**
 * Avisa quando o celular está deitado com a tela para cima (acelerômetro, sem permissão).
 * Histerese + tempo mínimo evitam disparar ao pegar/mexer no aparelho:
 *  - entra: inclinação < ~21° por 1,5 s
 *  - sai: inclinação > ~37° por 0,5 s
 * Os callbacks chegam na thread principal.
 */
class FlatDetector(
    context: Context,
    private val onChange: (Boolean) -> Unit,
) : SensorEventListener {

    private val manager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor: Sensor? = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var fx = 0f
    private var fy = 0f
    private var fz = 0f
    private var primed = false
    private var flat = false
    private var pendingSince = 0L

    fun start(): Boolean {
        val s = sensor ?: return false
        return manager.registerListener(this, s, SensorManager.SENSOR_DELAY_NORMAL)
    }

    fun stop() {
        manager.unregisterListener(this)
        primed = false
        pendingSince = 0L
        flat = false
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onSensorChanged(event: SensorEvent) {
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        if (!primed) {
            fx = x; fy = y; fz = z
            primed = true
        } else {
            fx += ALPHA * (x - fx)
            fy += ALPHA * (y - fy)
            fz += ALPHA * (z - fz)
        }
        val g = sqrt(fx * fx + fy * fy + fz * fz)
        if (g < 1f) return // queda livre / leitura inválida

        val r = fz / g // 1 = deitado com a tela para cima
        val wantFlip = if (flat) r < EXIT_R else r > ENTER_R
        if (!wantFlip) {
            pendingSince = 0L
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (pendingSince == 0L) pendingSince = now
        val need = if (flat) EXIT_HOLD_MS else ENTER_HOLD_MS
        if (now - pendingSince >= need) {
            flat = !flat
            pendingSince = 0L
            onChange(flat)
        }
    }

    companion object {
        private const val ALPHA = 0.15f
        private const val ENTER_R = 0.93f
        private const val EXIT_R = 0.80f
        private const val ENTER_HOLD_MS = 1_500L
        private const val EXIT_HOLD_MS = 500L

        fun isSupported(context: Context): Boolean {
            val sm = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            return sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
        }
    }
}

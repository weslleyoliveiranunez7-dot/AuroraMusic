package com.aurora.music.playback

import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Aplica no ExoPlayer as configurações de [AudioSettings]:
 *  - equalizador (android.media.audiofx.Equalizer) ligado à sessão de áudio do player;
 *  - pré-amplificador: parte positiva via LoudnessEnhancer, parte negativa via volume do player;
 *  - fade de volume no fim/início de cada faixa (não é sobreposição);
 *  - pular silêncio.
 *
 * Gapless NÃO precisa de código aqui: o ExoPlayer já emenda faixas da fila sem pausa
 * (usa a informação de gapless do arquivo quando existe).
 *
 * Tudo roda na thread principal (o [scope] do serviço é Main).
 */
class AudioEffectsEngine(
    private val player: ExoPlayer,
    private val scope: CoroutineScope,
) {
    private var equalizer: Equalizer? = null
    private var dinamico: android.media.audiofx.DynamicsProcessing? = null
    private var loudness: LoudnessEnhancer? = null
    private var effectSession = C.AUDIO_SESSION_ID_UNSET

    private var settings = AudioSettings.state.value
    private var collectJob: Job? = null
    private var fadeJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            releaseEffects()
            applyEffects()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) = refreshFadeLoop()

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = updateVolume()
    }

    fun start() {
        player.addListener(listener)
        collectJob = scope.launch {
            AudioSettings.state.collect { s ->
                settings = s
                player.skipSilenceEnabled = s.skipSilence
                applyEffects()
                refreshFadeLoop()
            }
        }
    }

    fun release() {
        collectJob?.cancel()
        fadeJob?.cancel()
        collectJob = null
        fadeJob = null
        player.removeListener(listener)
        releaseEffects()
    }

    // ---------- Equalizador ----------

    private fun applyEffects() {
        val s = settings
        if (!s.eqEnabled) {
            releaseEffects()
            return
        }
        val session = player.audioSessionId
        if (session == C.AUDIO_SESSION_ID_UNSET) return
        if ((equalizer == null && dinamico == null) || session != effectSession) {
            releaseEffects()
            dinamico = criarDinamico(session)
            // aparelhos antigos (ou que recusam) ficam com o equalizador comum
            if (dinamico == null) equalizer = runCatching { Equalizer(0, session).also { it.setEnabled(true) } }.getOrNull()
            loudness = runCatching { LoudnessEnhancer(session) }.getOrNull()
            effectSession = session
        }
        applyBands(s)
        val gainMb = (max(s.preampDb, 0f) * 100f).roundToInt()
        loudness?.let {
            runCatching {
                it.setTargetGain(gainMb)
                it.setEnabled(gainMb > 0)
            }
        }
    }

    private fun criarDinamico(session: Int): android.media.audiofx.DynamicsProcessing? {
        if (android.os.Build.VERSION.SDK_INT < 28) return null
        return runCatching {
            val config = android.media.audiofx.DynamicsProcessing.Config.Builder(
                android.media.audiofx.DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2, true, AudioSettings.BAND_COUNT, false, 0, false, 0, true,
            ).build()
            android.media.audiofx.DynamicsProcessing(0, session, config).also { it.setEnabled(true) }
        }.getOrNull()
    }

    private fun applyBands(s: AudioSettingsState) {
        val d = dinamico
        if (d != null && android.os.Build.VERSION.SDK_INT >= 28) {
            val f = AudioSettings.BAND_FREQS
            runCatching {
                for (i in f.indices) {
                    // o limite de cada banda fica no meio do caminho até a próxima
                    val corte = if (i < f.lastIndex) kotlin.math.sqrt(f[i].toFloat() * f[i + 1]) else 20_000f
                    d.setPreEqBandAllChannelsTo(i, android.media.audiofx.DynamicsProcessing.EqBand(true, corte, s.bands[i]))
                }
            }
            return
        }
        val eq = equalizer ?: return
        runCatching {
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            for (band in 0 until eq.numberOfBands.toInt()) {
                val hz = eq.getCenterFreq(band.toShort()) / 1000f
                val mb = (AudioSettings.gainAtFrequency(hz, s.bands) * 100f)
                    .roundToInt()
                    .coerceIn(minMb, maxMb)
                eq.setBandLevel(band.toShort(), mb.toShort())
            }
        }
    }

    private fun releaseEffects() {
        if (android.os.Build.VERSION.SDK_INT >= 28) runCatching { dinamico?.release() }
        dinamico = null
        runCatching { equalizer?.release() }
        runCatching { loudness?.release() }
        equalizer = null
        loudness = null
        effectSession = C.AUDIO_SESSION_ID_UNSET
    }

    // ---------- Volume: pré-amp negativo + fade ----------

    private fun refreshFadeLoop() {
        fadeJob?.cancel()
        fadeJob = null
        if (settings.fadeSec > 0 && player.isPlaying) {
            fadeJob = scope.launch {
                while (isActive) {
                    updateVolume()
                    delay(100)
                }
            }
        }
        updateVolume()
    }

    private fun updateVolume() {
        val s = settings
        val preamp = if (s.eqEnabled && s.preampDb < 0f) 10f.pow(s.preampDb / 20f) else 1f
        player.volume = (preamp * fadeFactor(s.fadeSec)).coerceIn(0f, 1f)
    }

    /** 1 no meio da faixa; desce suavemente (smoothstep) nos primeiros e últimos [sec] segundos. */
    private fun fadeFactor(sec: Int): Float {
        if (sec <= 0) return 1f
        val duration = player.duration
        if (duration == C.TIME_UNSET || duration <= 0L) return 1f
        val fadeMs = minOf(sec * 1000L, duration / 2)
        if (fadeMs <= 0L) return 1f
        val pos = player.currentPosition.coerceIn(0L, duration)
        val x = (minOf(pos, duration - pos).toFloat() / fadeMs).coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }
}

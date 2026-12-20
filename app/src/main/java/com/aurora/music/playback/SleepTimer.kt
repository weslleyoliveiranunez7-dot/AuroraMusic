package com.aurora.music.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Temporizador de sono. Roda dentro do serviço, então continua com a tela bloqueada. */
object SleepTimer {
    private val _endsAt = MutableStateFlow<Long?>(null)
    val endsAt: StateFlow<Long?> = _endsAt.asStateFlow()

    private var scope: CoroutineScope? = null
    private var onFinish: (() -> Unit)? = null
    private var job: Job? = null

    fun attach(scope: CoroutineScope, onFinish: () -> Unit) {
        this.scope = scope
        this.onFinish = onFinish
    }

    fun detach() {
        cancel()
        scope = null
        onFinish = null
    }

    /** @return false se o player ainda não está ativo (nada para pausar). */
    fun start(minutes: Int): Boolean {
        val s = scope ?: return false
        job?.cancel()
        val ms = minutes * 60_000L
        _endsAt.value = System.currentTimeMillis() + ms
        job = s.launch {
            delay(ms)
            onFinish?.invoke()
            _endsAt.value = null
        }
        return true
    }

    fun cancel() {
        job?.cancel()
        job = null
        _endsAt.value = null
    }
}

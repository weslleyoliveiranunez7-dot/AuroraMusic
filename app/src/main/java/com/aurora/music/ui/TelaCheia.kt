package com.aurora.music.ui

import android.app.Activity
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** Esconde as barras do sistema e mantém a tela acesa enquanto o jogo está aberto. */
@Composable
fun TelaCheia() {
    val view = LocalView.current
    // o Android traz as barras de volta ao tocar ou deslizar: esconde de novo
    LaunchedEffect(view) {
        while (true) {
            kotlinx.coroutines.delay(2_500)
            var c = view.context
            while (c !is Activity && c is ContextWrapper) c = c.baseContext
            val janela = (view.parent as? DialogWindowProvider)?.window ?: (c as? Activity)?.window
            janela?.let { WindowCompat.getInsetsController(it, view).hide(WindowInsetsCompat.Type.systemBars()) }
        }
    }
    DisposableEffect(view) {
        var c = view.context
        while (c !is Activity && c is ContextWrapper) c = c.baseContext
        // dentro de um diálogo, a janela é a do diálogo
        val janela = (view.parent as? DialogWindowProvider)?.window ?: (c as? Activity)?.window
        val barras = janela?.let { WindowCompat.getInsetsController(it, view) }
        barras?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        barras?.hide(WindowInsetsCompat.Type.systemBars())
        janela?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            barras?.show(WindowInsetsCompat.Type.systemBars())
            janela?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

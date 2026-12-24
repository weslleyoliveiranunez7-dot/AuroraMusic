package com.aurora.music.ui

import androidx.compose.ui.graphics.graphicsLayer
import android.app.Activity
import android.app.UiModeManager
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.ui.theme.Sp

/**
 * Modo TV box: horizontal, menu lateral e foco pelo controle remoto.
 * "Automático" detecta TV ou aparelho sem tela de toque; dá para forçar em Ajustes.
 */
object Tv {
    private var prefs: SharedPreferences? = null
    private var locked = false

    var mode by mutableStateOf("auto")
        private set
    var active by mutableStateOf(false)
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("tv_mode", Context.MODE_PRIVATE)
        prefs = p
        mode = p.getString("mode", if (com.aurora.music.BuildConfig.TV_BUILD) "on" else "auto") ?: "auto"
        refresh(context)
    }

    private fun detect(context: Context): Boolean {
        val ui = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        return ui?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            !context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    }

    private fun refresh(context: Context) {
        active = when (mode) { "on" -> true; "off" -> false; else -> detect(context) }
    }

    fun cycle(context: Context) {
        mode = when (mode) { "auto" -> "on"; "on" -> "off"; else -> "auto" }
        prefs?.edit()?.putString("mode", mode)?.apply()
        refresh(context)
    }

    fun label() = when (mode) { "on" -> "Ligado"; "off" -> "Desligado"; else -> "Automático" }

    private tailrec fun Context.activity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.activity()
        else -> null
    }

    /** Trava na horizontal no modo TV; ao desligar o modo, devolve a orientação livre. */
    fun applyOrientation(context: Context) {
        val act = context.activity() ?: return
        if (active) {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            locked = true
        } else if (locked) {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            locked = false
        }
    }
}

/** Menu lateral para o controle remoto: sem animação, com borda branca no item em foco. */
@Composable
fun TvRail(items: List<Pair<String, ImageVector>>, selected: Int, onSelect: (Int) -> Unit) {
    Column(
        Modifier.fillMaxHeight().width(176.dp).background(Sp.Card).verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Panda Play", color = Sp.Green, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(8.dp, 8.dp, 8.dp, 14.dp))
        items.forEachIndexed { i, (label, icon) ->
            var focused by remember { mutableStateOf(false) }
            val sel = i == selected
            val shape = RoundedCornerShape(14.dp)
            Row(
                Modifier.fillMaxWidth().height(50.dp).clip(shape)
                    .background(if (focused) Sp.Green.copy(alpha = 0.35f) else if (sel) Sp.Green.copy(alpha = 0.18f) else Color.Transparent)
                    .border(if (focused) 2.dp else 0.dp, Color.White, shape)
                    .onFocusChanged { focused = it.isFocused }
                    .clickable { onSelect(i) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, label, tint = if (sel || focused) Sp.Green else Sp.Dim, modifier = Modifier.size(24.dp))
                Text(label, color = Color.White, fontSize = 15.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, maxLines = 1, modifier = Modifier.padding(start = 12.dp))
            }
        }
    }
}

/** Item em foco (controle remoto) cresce e ganha borda branca. Vai antes do clickable. */
@Composable
fun Modifier.tvFocus(radius: Int = 50): Modifier {
    var focused by remember { mutableStateOf(false) }
    val zoom by androidx.compose.animation.core.animateFloatAsState(if (focused) 1.06f else 1f, label = "foco")
    return this.graphicsLayer { scaleX = zoom; scaleY = zoom }
        .onFocusChanged { focused = it.isFocused }
        .border(2.dp, if (focused) Color.White else Color.Transparent, RoundedCornerShape(radius))
}

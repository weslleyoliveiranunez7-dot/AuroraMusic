package com.aurora.music.ui

import android.content.Context
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.iptv.IptvStore
import com.aurora.music.iptv.Kind
import kotlinx.coroutines.delay

/** Teclas do controle remoto que o player atual quer receber (ver MainActivity). */
object TvKeys {
    var handler: ((Int) -> Boolean)? = null
}

object LastChannel {
    private fun prefs(c: Context) = c.getSharedPreferences("last_channel", 0)
    fun save(c: Context, name: String, url: String) = prefs(c).edit().putString("name", name).putString("url", url).apply()
    fun get(c: Context): Pair<String, String>? = prefs(c).getString("url", null)?.let { prefs(c).getString("name", "").orEmpty() to it }
    fun autoOpen(c: Context) = prefs(c).getBoolean("auto", Tv.active)
    fun toggle(c: Context) = prefs(c).edit().putBoolean("auto", !autoOpen(c)).apply()
}

/** Número do canal, programação e troca por números ou CH+/CH-. Só age em canais ao vivo. */
@Composable
fun BoxScope.ChannelOverlay(title: String, url: String, onChange: (String, String) -> Unit) {
    val context = LocalContext.current
    var channels by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var ids by remember { mutableStateOf<List<String>>(emptyList()) }
    var typed by remember { mutableStateOf("") }
    var guide by remember { mutableStateOf<List<String>>(emptyList()) }
    var show by remember { mutableStateOf(true) }
    val index = channels.indexOfFirst { it.second == url }
    val change by rememberUpdatedState(onChange)

    LaunchedEffect(Unit) {
        IptvStore.init(context)
        if (IptvStore.profile.ready) {
            val live = runCatching { IptvStore.load(Kind.LIVE) }.getOrDefault(emptyList()).filter { it.url != null }
            ids = live.map { it.id }
            channels = live.map { it.name to it.url.orEmpty() }
        }
    }
    LaunchedEffect(url, index) {
        guide = emptyList()
        if (index < 0) return@LaunchedEffect
        LastChannel.save(context, title, url)
        show = true
        guide = IptvStore.guide(ids[index])
        delay(8_000)
        show = false
    }
    LaunchedEffect(typed) {
        if (typed.isEmpty()) return@LaunchedEffect
        delay(2_000)
        channels.getOrNull((typed.toIntOrNull() ?: 0) - 1)?.let { change(it.first, it.second) }
        typed = ""
    }
    DisposableEffect(channels, index) {
        TvKeys.handler = handler@{ key ->
            if (index < 0) return@handler false
            val digit = when (key) {
                in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> key - KeyEvent.KEYCODE_0
                in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> key - KeyEvent.KEYCODE_NUMPAD_0
                else -> null
            }
            val step = when (key) { KeyEvent.KEYCODE_CHANNEL_UP -> 1; KeyEvent.KEYCODE_CHANNEL_DOWN -> -1; else -> 0 }
            if (digit != null) typed = (typed + digit).takeLast(4)
            if (step != 0) channels[(index + step + channels.size) % channels.size].let { change(it.first, it.second) }
            digit != null || step != 0
        }
        onDispose { TvKeys.handler = null }
    }

    if (typed.isNotEmpty()) Text(typed, color = Color.White, fontSize = 48.sp,
        modifier = Modifier.align(androidx.compose.ui.Alignment.TopEnd).background(Color.Black.copy(alpha = .7f)).padding(20.dp))
    if (show && index >= 0) Column(
        Modifier.align(androidx.compose.ui.Alignment.CenterStart).padding(16.dp).background(Color.Black.copy(alpha = .7f)).padding(12.dp),
    ) {
        Text("${index + 1}  $title", color = Color.White, fontSize = 20.sp)
        guide.forEach { Text(it, color = Color.LightGray, fontSize = 14.sp) }
    }
}

package com.aurora.music.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.aurora.music.ui.addons.Playing
import kotlinx.coroutines.delay
import java.time.LocalDate

object KidsTime {
    private fun prefs(c: Context) = c.getSharedPreferences("kids_time", 0)
    fun limit(c: Context, id: String) = prefs(c).getInt("limit_$id", 0) // minutos; 0 = sem limite
    fun setLimit(c: Context, id: String, v: Int) = prefs(c).edit().putInt("limit_$id", v).apply()
    private fun key(id: String) = "used_${id}_${LocalDate.now()}"
    fun used(c: Context, id: String) = prefs(c).getInt(key(id), 0)
    fun add(c: Context, id: String, v: Int) = prefs(c).edit().putInt(key(id), used(c, id) + v).apply()
}

/** Conta o tempo do perfil infantil e bloqueia no limite; o PIN libera mais 15 minutos. */
@Composable
fun KidsLimit(id: String, onExit: () -> Unit, content: @Composable () -> Unit) {
    val context = LocalContext.current
    var used by remember(id) { mutableIntStateOf(KidsTime.used(context, id)) }
    val limit = KidsTime.limit(context, id)
    val over = limit > 0 && used >= limit
    LaunchedEffect(id, over) {
        while (!over) {
            delay(60_000)
            val visible = (context as? LifecycleOwner)?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) != false
            if (visible) { KidsTime.add(context, id, 1); used = KidsTime.used(context, id) }
        }
    }
    if (!over) { content(); return }
    LaunchedEffect(Unit) { Playing.request = null }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().background(Color(0xFF101010)).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text("O tempo de hoje acabou", color = Color.White, fontSize = 24.sp)
        OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(4) }, singleLine = true, label = { Text("PIN do responsável") })
        if (error.isNotEmpty()) Text(error, color = Color.Gray)
        Button(modifier = Modifier.tvFocus(), onClick = {
            val wrong = ProfileUi.tryPin(context, pin)
            if (wrong == null) { KidsTime.add(context, id, limit - used - 15); used = limit - 15 } else error = wrong
            pin = ""
        }) { Text("Liberar 15 minutos") }
        TextButton(modifier = Modifier.tvFocus(), onClick = onExit) { Text("Trocar perfil") }
    }
}

package com.aurora.music.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Faixa de aviso enquanto o aparelho está sem internet. */
@Composable
fun OfflineBanner() {
    val context = LocalContext.current
    var online by remember { mutableStateOf(true) }
    DisposableEffect(Unit) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        online = cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { online = true }
            override fun onLost(network: Network) { online = false }
        }
        cm.registerDefaultNetworkCallback(callback)
        onDispose { cm.unregisterNetworkCallback(callback) }
    }
    if (!online) androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().background(Color(0xFFFFC107)), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Mascote(Humor.ASSUSTADO, 40.dp)
        Text(
        "Sem internet. As músicas do aparelho e os vídeos baixados continuam funcionando.",
        color = Color.Black, fontSize = 12.sp, textAlign = TextAlign.Center,
        modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

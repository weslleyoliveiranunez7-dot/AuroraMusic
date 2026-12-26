package com.aurora.music.ui

import androidx.compose.runtime.*

/** O app tem um só usuário. [area] abre o espaço Kids ou Anime por cima ("kids", "anime" ou null). */
object ProfileUi {
    var area by mutableStateOf<String?>(null)
}

@Composable
fun ProfileGate(content: @Composable () -> Unit) {
    val area = ProfileUi.area
    if (area != null) com.aurora.music.ui.addons.SpecialArea(area == "kids") { ProfileUi.area = null }
    else content()
}

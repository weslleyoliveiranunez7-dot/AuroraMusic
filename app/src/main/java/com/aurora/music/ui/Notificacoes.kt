package com.aurora.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.ui.addons.LibraryStore
import com.aurora.music.ui.addons.Meta

@Composable
fun NotificacoesScreen(onAbrir: (Meta) -> Unit) {
    val c = LocalContext.current
    remember { LibraryStore.init(c); Novidade.carregar(c) }
    val novas = LibraryStore.saved.filter { it.id in Novidade.series }
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp)) {
        item { Text("Notificações", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        if (novas.isEmpty()) item { Text("Nada novo. Episódios novos da sua lista aparecem aqui.", color = Color.Gray, modifier = Modifier.padding(top = 16.dp)) }
        items(novas) { m ->
            Text("Episódio novo: ${m.name}", color = Color.White, modifier = Modifier.fillMaxWidth().tvFocus(12).clickable { onAbrir(m) }.padding(16.dp))
        }
    }
}

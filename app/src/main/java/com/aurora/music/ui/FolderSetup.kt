package com.aurora.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.library.LibraryState
import com.aurora.music.ui.theme.Sp

/** Primeira abertura: o usuário escolhe a pasta uma única vez (áudios + .lrc ficam dentro dela). */
@Composable
fun FolderSetupScreen(onPick: () -> Unit, onSkip: () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().background(Sp.Bg).statusBarsPadding().navigationBarsPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(96.dp).clip(CircleShape).background(Sp.Green), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MusicNote, null, tint = Color.Black, modifier = Modifier.size(52.dp))
        }
        Spacer(Modifier.height(28.dp))
        Text("Aurora Music", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text(
            "Escolha a pasta das suas músicas. O app encontra sozinho os áudios e as letras (.lrc) que estão dentro dela, inclusive nas subpastas.",
            color = Sp.Dim, fontSize = 15.sp, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(32.dp))
        PickButton("Escolher pasta", onPick)
        Spacer(Modifier.height(14.dp))
        Text("Dica: deixe o .lrc com o mesmo nome do áudio.", color = Sp.Dim, fontSize = 12.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        TextButton(onClick = onSkip) { Text("Usar só músicas online por enquanto", color = Sp.Green) }
    }
}

/** Pasta escolhida mas ainda sem músicas: mostra o progresso da leitura ou o aviso de pasta vazia. */
@Composable
fun EmptyLibrary(lib: LibraryState, onPick: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (lib.scanning) {
            CircularProgressIndicator(color = Sp.Green)
            Spacer(Modifier.height(20.dp))
            Text("Lendo músicas…", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            if (lib.total > 0) Text("${lib.done} de ${lib.total}", color = Sp.Dim, fontSize = 14.sp)
        } else {
            Text("Nenhuma música em \"${lib.folderName ?: "pasta"}\"", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            PickButton("Trocar pasta", onPick)
        }
    }
}

@Composable
private fun PickButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = Sp.Green, contentColor = Color.Black),
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        Icon(Icons.Rounded.FolderOpen, null)
        Spacer(Modifier.width(8.dp))
        Text(label, fontWeight = FontWeight.Bold)
    }
}

package com.aurora.music.crash

import com.aurora.music.ui.MascoteAviso
import com.aurora.music.ui.Mascote
import com.aurora.music.ui.Humor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CrashScreen(report: String, onCopy: () -> Unit, onContinue: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF07070D))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
    ) {
        Mascote(Humor.CHORANDO, 88.dp)
        Text("O app fechou inesperadamente", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.size(6.dp))
        Text("Toque em \"Copiar erro\" e cole na conversa com o Claude.", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
        Spacer(Modifier.size(12.dp))
        SelectionContainer(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            Text(report.take(6000), color = Color(0xFFE5E7EB), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
        Spacer(Modifier.size(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onCopy, modifier = Modifier.weight(1f)) { Text("Copiar erro") }
            OutlinedButton(onClick = onContinue, modifier = Modifier.weight(1f)) { Text("Continuar") }
        }
    }
}

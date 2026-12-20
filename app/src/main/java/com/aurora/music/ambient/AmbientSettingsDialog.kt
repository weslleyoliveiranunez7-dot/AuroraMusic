package com.aurora.music.ui.ambient

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.ambient.AmbientSettings
import com.aurora.music.ambient.AmbientStyle
import com.aurora.music.ambient.FlatDetector

@Composable
fun AmbientSettingsDialog(visible: Boolean, onDismiss: () -> Unit, onPreview: () -> Unit) {
    if (!visible) return
    val context = LocalContext.current
    val supported = remember { FlatDetector.isSupported(context) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tela de descanso") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SwitchRow("Ativar ao deitar o celular", AmbientSettings.enabled) { AmbientSettings.setEnabled(it) }
                if (!supported) {
                    Text(
                        "Este aparelho não tem acelerômetro; use \"Testar agora\".",
                        fontSize = 12.sp,
                        color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.6f),
                    )
                }
                SwitchRow("Mostrar relógio", AmbientSettings.showClock) { AmbientSettings.setShowClock(it) }
                SwitchRow("Luzes ao redor da tela", AmbientSettings.lights) { AmbientSettings.setLights(it) }
                SwitchRow("Clipe de fundo (músicas online)", AmbientSettings.clip) { AmbientSettings.setClip(it) }
                SwitchRow("Economizar bateria (escurece e sai ao pausar)", AmbientSettings.saver) { AmbientSettings.setSaver(it) }
                Spacer(Modifier.height(12.dp))
                Text("Animação das letras", fontWeight = FontWeight.SemiBold)
                AmbientStyle.entries.forEach { st ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { AmbientSettings.setStyle(st) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = AmbientSettings.style == st, onClick = { AmbientSettings.setStyle(st) })
                        Text(st.label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDismiss(); onPreview() }) { Text("Testar agora") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

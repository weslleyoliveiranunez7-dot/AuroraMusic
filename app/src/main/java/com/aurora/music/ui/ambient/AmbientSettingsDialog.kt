package com.aurora.music.ui.ambient

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Slider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.aurora.music.ambient.AmbientPalette
import com.aurora.music.ambient.AmbientWallpaper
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
        title = { com.aurora.music.ui.Escurecer(); Text("Tela de descanso") },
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
                SwitchRow("Economizar bateria (escurece e sai ao pausar)", AmbientSettings.saver) { AmbientSettings.setSaver(it) }
                SwitchRow("Partículas flutuantes", AmbientSettings.particles) { AmbientSettings.setParticles(it) }
                SwitchRow("Assistir o clipe no fundo (músicas online)", AmbientSettings.clip) { AmbientSettings.setClip(it) }
                if (AmbientSettings.clip) {
                    Text(
                        "Usa mais dados e bateria. Ao apagar a tela, volta a tocar só o som.",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.6f),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text("Papel de parede", fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AmbientWallpaper.entries.forEach { w ->
                        val sel = AmbientSettings.wallpaper == w
                        Box(
                            Modifier.clip(CircleShape)
                                .background(if (sel) Color.White else Color.White.copy(alpha = 0.14f))
                                .clickable { AmbientSettings.setWallpaper(w) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) { Text(w.label, color = if (sel) Color.Black else Color.White, fontSize = 13.sp) }
                    }
                }
                when (AmbientSettings.wallpaper) {
                    AmbientWallpaper.GRADIENT -> {
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AmbientPalette.gradients.forEachIndexed { i, (_, cols) ->
                                Swatch(Brush.linearGradient(cols), AmbientSettings.gradientIdx == i) { AmbientSettings.setGradient(i) }
                            }
                        }
                    }
                    AmbientWallpaper.SOLID -> {
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AmbientPalette.solids.forEachIndexed { i, c ->
                                Swatch(Brush.linearGradient(listOf(c, c)), AmbientSettings.solidIdx == i) { AmbientSettings.setSolid(i) }
                            }
                        }
                    }
                    AmbientWallpaper.COVER -> Unit
                }
                Spacer(Modifier.height(8.dp))
                Text("Escurecer o fundo", fontSize = 13.sp)
                Slider(value = AmbientSettings.dim, onValueChange = { AmbientSettings.setDim(it) }, valueRange = 0.1f..0.8f)
                Text("Tamanho do relógio", fontSize = 13.sp)
                Slider(value = AmbientSettings.clockScale, onValueChange = { AmbientSettings.setClockScale(it) }, valueRange = 0.6f..1.4f)
                Text("Cor de destaque (luzes e letras)", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AmbientPalette.accents.forEachIndexed { i, c ->
                        val brush = if (c == null) Brush.linearGradient(listOf(Color(0xFFFF4D6D), Color(0xFFFFB703), Color(0xFF3FA9F5))) else Brush.linearGradient(listOf(c, c))
                        Swatch(brush, AmbientSettings.accentIdx == i) { AmbientSettings.setAccent(i) }
                    }
                }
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

@Composable
private fun Swatch(brush: Brush, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(brush)
            .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else Color.White.copy(alpha = 0.3f), CircleShape)
            .clickable(onClick = onClick),
    )
}

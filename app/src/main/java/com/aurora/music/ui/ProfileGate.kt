package com.aurora.music.ui

import androidx.compose.ui.res.imageResource
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.focus.focusRequester
import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aurora.music.ui.addons.AddonStore
import com.aurora.music.ui.addons.Profile
import com.aurora.music.ui.addons.Profiles
import kotlinx.coroutines.launch

private val AVATARS = listOf("🐼" to 0xFF2E7D5B, "🦊" to 0xFFC2410C, "🐸" to 0xFF4D7C0F, "🐙" to 0xFF9D174D, "🦁" to 0xFFB45309, "🤖" to 0xFF1D4ED8,
    "#idle" to 0xFF14532D, "#love" to 0xFF9F1239, "#dance" to 0xFF5B21B6, "#oculos" to 0xFF0F4C81, "#pirata" to 0xFF7F1D1D)

object ProfileUi {
    var open by mutableStateOf(false)
    /** "kids", "anime" ou null. */
    var area by mutableStateOf<String?>(null)
    fun isKids(c: Context, id: String) = prefs(c).getBoolean("kids_$id", false)
    fun setKids(c: Context, id: String, v: Boolean) = prefs(c).edit().putBoolean("kids_$id", v).apply()
    fun pin(c: Context) = prefs(c).getString("pin", "").orEmpty()
    fun setPin(c: Context, v: String) = prefs(c).edit().putString("pin", v).remove("fails").remove("until").apply()

    /** 5 erros seguidos travam por 1 minuto (vale mesmo se o app for fechado). */
    fun tryPin(c: Context, v: String): String? {
        val p = prefs(c)
        val wait = (p.getLong("until", 0) - System.currentTimeMillis()) / 1000
        if (wait > 0) return "Espere $wait s para tentar de novo"
        if (v == pin(c)) { p.edit().remove("fails").apply(); return null }
        val fails = p.getInt("fails", 0) + 1
        if (fails >= 5) p.edit().putInt("fails", 0).putLong("until", System.currentTimeMillis() + 60_000).apply()
        else p.edit().putInt("fails", fails).apply()
        return if (fails >= 5) "Muitas tentativas. Espere 1 minuto" else "PIN errado"
    }

    private fun prefs(c: Context) = c.getSharedPreferences("profile_avatars", 0)
    fun avatar(c: Context, id: String) = prefs(c).getInt(id, (id.hashCode() and 0x7fffffff) % AVATARS.size).coerceIn(AVATARS.indices)
    fun setAvatar(c: Context, id: String, i: Int) = prefs(c).edit().putInt(id, i).apply()
}

@Composable
fun Avatar(index: Int, size: Int, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val (face, color) = AVATARS[index]
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape((size / 12).dp))
            .background(Brush.linearGradient(listOf(Color(color), Color(color).copy(alpha = .55f))))
            .border(if (focused) 3.dp else 0.dp, if (focused) Color.White else Color.Transparent, RoundedCornerShape((size / 12).dp))
            .onFocusChanged { focused = it.isFocused }.clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val panda = when (face) {
            "#idle" -> com.aurora.music.R.drawable.panda_idle_0
            "#love" -> com.aurora.music.R.drawable.panda_love_0
            "#dance" -> com.aurora.music.R.drawable.panda_dance_2
            "#oculos" -> com.aurora.music.R.drawable.panda_oculos
            "#pirata" -> com.aurora.music.R.drawable.panda_pirata
            else -> null
        }
        if (panda == null) Text(face, fontSize = (size * .55f).sp)
        else androidx.compose.foundation.Image(
            androidx.compose.ui.graphics.ImageBitmap.imageResource(panda), null, Modifier.fillMaxSize(.9f),
            filterQuality = androidx.compose.ui.graphics.FilterQuality.None,
        )
    }
}

/** Mostra "Quem está assistindo?" ao abrir o app e quando o usuário pede para trocar. */
@Composable
fun ProfileGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    remember { Profiles.init(context) }
    // um perfil só (e não infantil): entra direto
    var chosen by rememberSaveable { mutableStateOf(Profiles.list.size == 1 && !ProfileUi.isKids(context, Profiles.current)) }
    var locked by remember { mutableStateOf<(() -> Unit)?>(null) }
    // com PIN definido e algum perfil infantil, sair do mundo kids pede o PIN
    fun guard(action: () -> Unit) {
        if (ProfileUi.pin(context).isNotEmpty() && Profiles.list.any { ProfileUi.isKids(context, it.id) }) locked = action else action()
    }
    if (chosen && !ProfileUi.open) {
        val kidsProfile = ProfileUi.isKids(context, Profiles.current)
        val area = ProfileUi.area
        when {
            kidsProfile -> KidsLimit(Profiles.current, { ProfileUi.open = true }) { com.aurora.music.ui.addons.SpecialArea(true) { ProfileUi.open = true } }
            area != null -> com.aurora.music.ui.addons.SpecialArea(area == "kids") { ProfileUi.area = null }
            else -> content()
        }
        return
    }
    // "Esqueci o PIN": quem sabe a senha do aparelho pode criar outro
    var resetting by remember { mutableStateOf(false) }
    val deviceLock = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { if (it.resultCode == android.app.Activity.RESULT_OK) resetting = true }
    if (resetting) {
        var novo by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { resetting = false },
            title = { com.aurora.music.ui.Escurecer(); Text("Novo PIN") },
            text = { OutlinedTextField(novo, { novo = it.filter(Char::isDigit).take(4) }, singleLine = true) },
            confirmButton = { TextButton(enabled = novo.length == 4, onClick = { ProfileUi.setPin(context, novo); resetting = false }) { Text("Salvar") } },
        )
    }
    locked?.let { action ->
        var typed by remember { mutableStateOf("") }
        var error by remember { mutableStateOf("") }
        val keyguard = context.getSystemService(android.app.KeyguardManager::class.java)
        AlertDialog(
            onDismissRequest = { locked = null },
            title = { com.aurora.music.ui.Escurecer(); Text("PIN dos pais") },
            text = {
                Column {
                    OutlinedTextField(typed, { typed = it.filter(Char::isDigit).take(4) }, singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                    if (error.isNotEmpty()) Text(error, color = Color(0xFFFF6B6B))
                    if (keyguard?.isDeviceSecure == true) TextButton(onClick = {
                        @Suppress("DEPRECATION")
                        keyguard.createConfirmDeviceCredentialIntent("Recuperar PIN", "Confirme a senha do aparelho")?.let { locked = null; deviceLock.launch(it) }
                    }) { Text("Esqueci o PIN") }
                }
            },
            confirmButton = { TextButton(onClick = {
                val e = ProfileUi.tryPin(context, typed)
                if (e == null) { locked = null; action() } else { error = e; typed = "" }
            }) { Text("Entrar") } },
            dismissButton = { TextButton(onClick = { locked = null }) { Text("Cancelar") } },
        )
    }

    var managing by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Profile?>(null) }
    var adding by remember { mutableStateOf(false) }

    // perfil sem addons recebe os padrões
    fun installDefaults() { scope.launch { runCatching { AddonStore.installDefaults() } } }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF101010)).systemBarsPadding().verticalScroll(rememberScrollState()).padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (managing) "Gerenciar perfis" else "Quem está assistindo?", color = Color.White, fontSize = 28.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        // dois por linha cabe em qualquer celular
        (Profiles.list.map<Profile, Profile?> { it } + null).chunked(if (LocalContext.current.resources.configuration.screenWidthDp >= 600) 5 else 2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(bottom = 20.dp)) {
                row.forEach { p ->
                    Column(Modifier.width(112.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (p == null) {
                            Box(Modifier.size(112.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF222222)).tvFocus(9).clickable { guard { adding = true } },
                                contentAlignment = Alignment.Center) { Text("+", color = Color.Gray, fontSize = 56.sp) }
                        } else {
                            val first = remember { androidx.compose.ui.focus.FocusRequester() }
                            if (p.id == Profiles.current) LaunchedEffect(Tv.active) { if (Tv.active) runCatching { first.requestFocus() } }
                            Box(Modifier.focusRequester(first)) { Avatar(ProfileUi.avatar(context, p.id), 112) {
                                val enter = {
                                    if (p.id != Profiles.current) { Profiles.switchTo(context, p.id); installDefaults() }
                                    chosen = true
                                    ProfileUi.open = false
                                    ProfileUi.area = null
                                }
                                when {
                                    managing -> editing = p
                                    ProfileUi.isKids(context, p.id) -> enter()
                                    else -> guard(enter)
                                }
                            } }
                        }
                        Text(if (p == null) "Adicionar" else if (managing) "✎ ${p.name}" else p.name, color = Color.LightGray,
                            fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
        OutlinedButton(modifier = Modifier.tvFocus(), onClick = { if (managing) managing = false else guard { managing = true } }, shape = RoundedCornerShape(2.dp)) {
            Text(if (managing) "Concluir" else "Gerenciar perfis", color = Color.LightGray)
        }
    }

    if (adding || editing != null) {
        val p = editing
        var name by remember(p) { mutableStateOf(p?.name.orEmpty()) }
        var avatar by remember(p) { mutableIntStateOf(if (p == null) Profiles.list.size % AVATARS.size else ProfileUi.avatar(context, p.id)) }
        var kids by remember(p) { mutableStateOf(p != null && ProfileUi.isKids(context, p.id)) }
        var pin by remember(p) { mutableStateOf("") }
        var minutes by remember(p) { mutableIntStateOf(if (p == null) 0 else KidsTime.limit(context, p.id)) }
        val needsPin = kids && ProfileUi.pin(context).isEmpty()
        var confirmDelete by remember(p) { mutableStateOf(false) }
        fun close() { adding = false; editing = null }
        AlertDialog(
            onDismissRequest = ::close,
            title = { com.aurora.music.ui.Escurecer(); Text(if (p == null) "Novo perfil" else "Editar perfil") },
            text = {
                Column {
                    OutlinedTextField(name, { name = it.take(20) }, singleLine = true, label = { Text("Nome") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Perfil infantil", Modifier.weight(1f))
                        Switch(kids, { kids = it })
                    }
                    if (kids) {
                        Text("Tempo por dia")
                        Row {
                            listOf(0 to "Livre", 30 to "30 min", 60 to "1 h", 120 to "2 h").forEach { (v, l) ->
                                TextButton(modifier = Modifier.tvFocus(), onClick = { minutes = v }) { Text(if (minutes == v) "● $l" else l) }
                            }
                        }
                    }
                    if (needsPin) OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(4) }, singleLine = true, label = { Text("Crie um PIN de 4 números") })
                    AVATARS.indices.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
                            row.forEach { i ->
                                Box(Modifier.border(2.dp, if (i == avatar) Color.White else Color.Transparent, RoundedCornerShape(6.dp)).padding(3.dp)) {
                                    Avatar(i, 56) { avatar = i }
                                }
                            }
                        }
                    }
                    if (p != null && p.id != "main") TextButton(onClick = {
                        if (confirmDelete) { Profiles.delete(context, p.id); close() } else confirmDelete = true
                    }) { Text(if (confirmDelete) "Toque de novo para apagar tudo deste perfil" else "Apagar perfil", color = Color(0xFFFF6B6B)) }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && (!needsPin || pin.length == 4), onClick = {
                    if (p == null) { Profiles.create(context, name); installDefaults() } else Profiles.rename(p.id, name)
                    ProfileUi.setAvatar(context, p?.id ?: Profiles.current, avatar)
                    ProfileUi.setKids(context, p?.id ?: Profiles.current, kids)
                    KidsTime.setLimit(context, p?.id ?: Profiles.current, if (kids) minutes else 0)
                    if (needsPin) ProfileUi.setPin(context, pin)
                    close()
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = ::close) { Text("Cancelar") } },
        )
    }
}

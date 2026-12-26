package com.aurora.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.aurora.music.R

/** Paleta estilo Spotify: fundo quase preto, cartões cinza escuro, verde como única cor de destaque. */
object Sp {
    val Bg: Color get() = if (AppAppearance.amoled) Color.Black else Color(0xFF050505)
    val Card: Color get() = if (AppAppearance.amoled) Color(0xFF0B0B0F) else Color(0xFF181818)
    val Chip: Color get() = if (AppAppearance.amoled) Color(0xFF18181F) else Color(0xFF2A2A2A)
    /** Cor de destaque do app (personalizável em Ajustes). */
    val Green: Color get() = AppAppearance.accent
    val Dim = Color(0xFFB3B3C0)
    /** Contorno fino de luz usado em cartões, barras e chips. */
    val Line = Color.White.copy(alpha = 0.09f)
}

/** Gotham (a fonte do Spotify): Light, Book, Medium, Bold e Black. */
val Gotham = FontFamily(
    Font(R.font.gotham_light, FontWeight.Light),
    Font(R.font.gotham_book, FontWeight.Normal),
    Font(R.font.gotham_medium, FontWeight.Medium),
    Font(R.font.gotham_medium, FontWeight.SemiBold),
    Font(R.font.gotham_bold, FontWeight.Bold),
    Font(R.font.gotham_black, FontWeight.ExtraBold),
    Font(R.font.gotham_black, FontWeight.Black),
)

private fun Typography.withFont(f: FontFamily) = copy(
    displayLarge = displayLarge.copy(fontFamily = f),
    displayMedium = displayMedium.copy(fontFamily = f),
    displaySmall = displaySmall.copy(fontFamily = f),
    headlineLarge = headlineLarge.copy(fontFamily = f),
    headlineMedium = headlineMedium.copy(fontFamily = f),
    headlineSmall = headlineSmall.copy(fontFamily = f),
    titleLarge = titleLarge.copy(fontFamily = f),
    titleMedium = titleMedium.copy(fontFamily = f),
    titleSmall = titleSmall.copy(fontFamily = f),
    bodyLarge = bodyLarge.copy(fontFamily = f),
    bodyMedium = bodyMedium.copy(fontFamily = f),
    bodySmall = bodySmall.copy(fontFamily = f),
    labelLarge = labelLarge.copy(fontFamily = f),
    labelMedium = labelMedium.copy(fontFamily = f),
    labelSmall = labelSmall.copy(fontFamily = f),
)

private fun auroraColors() = darkColorScheme(
    primary = Sp.Green,
    onPrimary = if (Sp.Green == Color(0xFFE50914)) Color.White else Color.Black,
    background = Sp.Bg,
    surface = Sp.Card,
    surfaceContainer = Sp.Card,
    surfaceContainerHigh = Sp.Chip,
    onBackground = Color.White,
    onSurface = Color.White,
)

@Composable
fun AuroraTheme(content: @Composable () -> Unit) {
    // cantos arredondados em menus, janelas e campos
    val cantos = androidx.compose.material3.Shapes(
        extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
        small = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
        medium = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        large = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
    )
    MaterialTheme(colorScheme = auroraColors(), shapes = cantos, typography = Typography().withFont(Gotham)) {
        ProvideTextStyle(TextStyle(fontFamily = Gotham)) {
            androidx.compose.foundation.layout.Box {
                content()
                val ctx = androidx.compose.ui.platform.LocalContext.current
                androidx.compose.runtime.remember { com.aurora.music.ui.Movimento.init(ctx) }
                com.aurora.music.ui.TemaEscorre()
                com.aurora.music.ui.PilhaAvisos()
                com.aurora.music.ui.Intro()
            }
        }
    }
}

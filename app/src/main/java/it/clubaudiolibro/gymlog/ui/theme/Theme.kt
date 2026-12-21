package it.clubaudiolibro.gymlog.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.clubaudiolibro.gymlog.R

/** Direzione «Pista»: grafite e lime. Tema unico scuro, niente colori dinamici. */
object Pista {
    val Bg = Color(0xFF0E1012)
    val Surface = Color(0xFF181B1E)
    val Line = Color(0xFF262A2E)
    val LineStrong = Color(0xFF3A3F44)
    val Text = Color(0xFFF1F3F0)
    val TextDim = Color(0xFF8C949B)
    val FutureDay = Color(0xFF7C848B)
    val Lime = Color(0xFFC6F432)
    val OnLime = Color(0xFF0E1012)
    val Cyan = Color(0xFF4FD1E0)
    val Amber = Color(0xFFFFC15C)
    val AmberBg = Color(0xFF2A1E0A)
    val Danger = Color(0xFFFF7A6B)
    /** Lime attenuato: spunta di un esercizio già fatto. */
    val LimeDim = Color(0xFF7E9A1B)
}

val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
)

val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
    Font(R.font.barlow_condensed_extrabold, FontWeight.ExtraBold),
)

/** Stili del progetto: titoli ed etichette in condensed MAIUSCOLO (il maiuscolo lo mette chi scrive il testo). */
object Tk {
    val title = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.ExtraBold, fontSize = 36.sp, lineHeight = 38.sp, letterSpacing = 0.5.sp)
    val heading = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 28.sp, letterSpacing = 0.5.sp)
    val name = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 22.sp, letterSpacing = 0.3.sp)
    val label = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 16.sp, letterSpacing = 1.2.sp)
    val tab = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 14.sp, letterSpacing = 0.4.sp)
    val button = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 20.sp, letterSpacing = 1.sp)
    val weight = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 26.sp)
    val number = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 34.sp)
    val timer = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.ExtraBold, fontSize = 56.sp, lineHeight = 58.sp)
    val body = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp)
    val bodyMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp)
    val caption = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 19.sp)
}

private val colors = darkColorScheme(
    primary = Pista.Lime, onPrimary = Pista.OnLime,
    secondary = Pista.Cyan, onSecondary = Pista.OnLime,
    tertiary = Pista.Amber, onTertiary = Pista.OnLime,
    background = Pista.Bg, onBackground = Pista.Text,
    surface = Pista.Surface, onSurface = Pista.Text,
    surfaceVariant = Pista.Surface, onSurfaceVariant = Pista.TextDim,
    surfaceContainer = Pista.Surface, surfaceContainerHigh = Pista.Surface, surfaceContainerLow = Pista.Surface,
    surfaceContainerHighest = Pista.Surface, surfaceContainerLowest = Pista.Bg,
    outline = Pista.LineStrong, outlineVariant = Pista.Line,
    error = Pista.Danger, onError = Pista.OnLime,
)

private val typography = Typography(
    bodyLarge = Tk.body, bodyMedium = Tk.caption, bodySmall = Tk.caption,
    titleLarge = Tk.heading, titleMedium = Tk.name, titleSmall = Tk.label,
    labelLarge = Tk.button, labelMedium = Tk.label, labelSmall = Tk.tab,
    headlineLarge = Tk.title, headlineMedium = Tk.heading, headlineSmall = Tk.name,
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp), large = RoundedCornerShape(8.dp), extraLarge = RoundedCornerShape(12.dp),
)

/** Vero se nelle impostazioni di sistema le animazioni sono disattivate («rimuovi animazioni»). */
val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
fun GymLogTheme(reduceMotion: Boolean = false, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
        MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes, content = content)
    }
}

val TkShape = RoundedCornerShape(8.dp)
val TkShapeSmall = RoundedCornerShape(6.dp)
val ScreenMargin = 20.dp

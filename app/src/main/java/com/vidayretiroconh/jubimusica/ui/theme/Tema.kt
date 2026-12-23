package com.vidayretiroconh.jubimusica.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.R

/**
 * Paleta: negro profundo con un toque cálido, cristal y un color de ACENTO
 * que el usuario elige (oro por defecto). Toda la app lee el acento en vivo:
 * al cambiarlo en Ajustes, todo se repinta al instante.
 */
object Jc {
    private val acentoEstado = mutableStateOf(Color(0xFFDFBE7A))
    fun ponerAcento(c: Color) { if (acentoEstado.value != c) acentoEstado.value = c }

    val Fondo = Color(0xFF0C0B0A)
    val Fondo2 = Color(0xFF131210)
    val Tarjeta = Color(0xFF1A1916)
    val Tarjeta2 = Color(0xFF23211D)
    val Cristal = Color(0x14FFFFFF)        // superficie tipo vidrio
    val BordeCristal = Color(0x1FFFFFFF)
    val Texto = Color(0xFFF6F2EB)
    val TextoSuave = Color(0xFFA8A296)
    val Rojo = Color(0xFFFF6B6B)
    val Verde = Color(0xFF7BD389)
    val Azul = Color(0xFF3D6FE0)
    val AzulMarino = Color(0xFF0B1F4D)

    // ── Acento (los nombres "Oro" se conservan: es el oro por defecto) ──
    val Oro: Color get() = acentoEstado.value
    val OroClaro: Color get() = lerp(Oro, Color.White, .45f)
    val OroFuerte: Color get() = lerp(Oro, Color.Black, .08f)
    val OroOscuro: Color get() = lerp(Oro, Color.Black, .45f)
    val Linea: Color get() = Oro.copy(alpha = .20f)
    val Dorado: Brush get() = Brush.linearGradient(listOf(OroClaro, Oro, OroOscuro))
    val FondoBrillo: Brush get() = Brush.radialGradient(listOf(lerp(Fondo, Oro, .16f), Fondo), radius = 1500f)

    /** Texto legible encima de un color (negro sobre claros, blanco sobre oscuros). */
    fun sobre(c: Color): Color = if (c.red * .299f + c.green * .587f + c.blue * .114f > .6f) Fondo else Color.White
}

@OptIn(ExperimentalTextApi::class)
private fun variable(id: Int, peso: Int) =
    Font(id, FontWeight(peso), variationSettings = FontVariation.Settings(FontVariation.weight(peso)))

/** Outfit para títulos (moderna, geométrica) y Manrope para todo lo demás (limpia, juvenil). */
val Titulos = FontFamily(
    variable(R.font.outfit, 300), variable(R.font.outfit, 400), variable(R.font.outfit, 500),
    variable(R.font.outfit, 600), variable(R.font.outfit, 700), variable(R.font.outfit, 800),
)
val Cuerpo = FontFamily(
    variable(R.font.manrope, 300), variable(R.font.manrope, 400), variable(R.font.manrope, 500),
    variable(R.font.manrope, 600), variable(R.font.manrope, 700), variable(R.font.manrope, 800),
)

private val tipografia = Typography(
    displaySmall = TextStyle(fontFamily = Titulos, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-.4).sp),
    headlineMedium = TextStyle(fontFamily = Titulos, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-.3).sp),
    headlineSmall = TextStyle(fontFamily = Titulos, fontWeight = FontWeight.Medium, fontSize = 21.sp, lineHeight = 27.sp),
    titleLarge = TextStyle(fontFamily = Titulos, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 25.sp),
    titleMedium = TextStyle(fontFamily = Cuerpo, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = Cuerpo, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = Cuerpo, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = Cuerpo, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = Cuerpo, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
)

/** [escala] es el tamaño de letra elegido en Ajustes. El acento lo pone la Activity con Jc.ponerAcento. */
@Composable
fun TemaJubi(escala: Float, contenido: @Composable () -> Unit) {
    val esquema = darkColorScheme(
        primary = Jc.Oro,
        onPrimary = Jc.sobre(Jc.Oro),
        primaryContainer = Jc.Tarjeta2,
        onPrimaryContainer = Jc.OroClaro,
        secondary = Jc.Azul,
        onSecondary = Color.White,
        background = Jc.Fondo,
        onBackground = Jc.Texto,
        surface = Jc.Fondo2,
        onSurface = Jc.Texto,
        surfaceVariant = Jc.Tarjeta,
        onSurfaceVariant = Jc.TextoSuave,
        surfaceContainer = Jc.Tarjeta,
        surfaceContainerHigh = Jc.Tarjeta2,
        surfaceContainerHighest = Jc.Tarjeta2,
        surfaceContainerLow = Jc.Fondo2,
        outline = Jc.Linea,
        error = Jc.Rojo,
    )
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * escala)) {
        MaterialTheme(colorScheme = esquema, typography = tipografia, content = contenido)
    }
}

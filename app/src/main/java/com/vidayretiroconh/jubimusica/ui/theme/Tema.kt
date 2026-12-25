package com.vidayretiroconh.jubimusica.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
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
import com.vidayretiroconh.jubimusica.data.Ajustes
import com.vidayretiroconh.jubimusica.data.Ambiente
import com.vidayretiroconh.jubimusica.data.Paleta

/**
 * Paleta: negro profundo con un toque cálido, cristal y un color de ACENTO
 * que el usuario elige (oro por defecto). Toda la app lee el acento en vivo:
 * al cambiarlo en Ajustes, todo se repinta al instante.
 */
object Jc {
    private val acentoEstado = mutableStateOf(Color(0xFFDFBE7A))
    fun ponerAcento(c: Color) { if (acentoEstado.value != c) acentoEstado.value = c }

    // ── Ambiente vivo: la paleta del momento del día (la pone la Activity cada medio minuto) ──
    private val paletaEstado = mutableStateOf(Ambiente.presets.first { it.id == "dorado_jubi" })
    private val vistaPreviaEstado = mutableStateOf<Paleta?>(null)
    private val intensidadEstado = mutableFloatStateOf(.85f)
    private val acentoDelAmbiente = mutableStateOf(false)
    private val neonModoEstado = mutableStateOf(com.vidayretiroconh.jubimusica.data.Neon.AMBIENTE)
    private val neonPropios = mutableStateOf<List<Long>>(emptyList())
    private val neonGrosorEstado = mutableFloatStateOf(2.5f)
    private val neonBrilloEstado = mutableFloatStateOf(.8f)
    private val neonMovimientoEstado = mutableStateOf(false)

    /** La paleta que se ve ahorita (la vista previa de Ajustes manda mientras se usa). */
    val paleta: Paleta get() = vistaPreviaEstado.value ?: paletaEstado.value
    val paletaReal: Paleta get() = paletaEstado.value

    fun ponerPaleta(p: Paleta) { if (paletaEstado.value != p) paletaEstado.value = p }
    fun vistaPrevia(p: Paleta?) { if (vistaPreviaEstado.value != p) vistaPreviaEstado.value = p }

    fun ponerAjustesAmbiente(a: Ajustes) {
        if (intensidadEstado.floatValue != a.intensidadAmbiente) intensidadEstado.floatValue = a.intensidadAmbiente
        if (acentoDelAmbiente.value != a.acentoAmbiente) acentoDelAmbiente.value = a.acentoAmbiente
        if (neonModoEstado.value != a.neonModo) neonModoEstado.value = a.neonModo
        if (neonPropios.value != a.neonColores) neonPropios.value = a.neonColores
        if (neonGrosorEstado.floatValue != a.neonGrosor) neonGrosorEstado.floatValue = a.neonGrosor
        if (neonBrilloEstado.floatValue != a.neonBrillo) neonBrilloEstado.floatValue = a.neonBrillo
        if (neonMovimientoEstado.value != a.neonMovimiento) neonMovimientoEstado.value = a.neonMovimiento
    }

    private val tinte: Color get() = Color(paleta.cielo[1])
    val Cielo1: Color get() = Color(paleta.cielo[0])
    val Cielo2: Color get() = Color(paleta.cielo[1])
    val Cielo3: Color get() = Color(paleta.cielo[2])
    val Intensidad: Float get() = intensidadEstado.floatValue

    val Fondo: Color get() = lerp(Color(0xFF0C0B0A), tinte, .09f)
    val Fondo2: Color get() = lerp(Color(0xFF131210), tinte, .11f)
    val Tarjeta: Color get() = lerp(Color(0xFF1A1916), tinte, .13f)
    val Tarjeta2: Color get() = lerp(Color(0xFF23211D), tinte, .15f)
    val Cristal = Color(0x14FFFFFF)        // superficie tipo vidrio
    val BordeCristal = Color(0x1FFFFFFF)
    val Texto = Color(0xFFF6F2EB)
    val TextoSuave: Color get() = lerp(Color(0xFFA8A296), Color(paleta.cielo[2]), .16f)
    val Rojo = Color(0xFFFF6B6B)
    val Verde = Color(0xFF7BD389)
    val Azul = Color(0xFF3D6FE0)
    val AzulMarino = Color(0xFF0B1F4D)

    // ── Acento (los nombres "Oro" se conservan: es el oro por defecto) ──
    val Oro: Color get() = if (acentoDelAmbiente.value) Color(paleta.acento) else acentoEstado.value
    val OroClaro: Color get() = lerp(Oro, Color.White, .45f)
    val OroFuerte: Color get() = lerp(Oro, Color.Black, .08f)
    val OroOscuro: Color get() = lerp(Oro, Color.Black, .45f)
    val Linea: Color get() = Oro.copy(alpha = .20f)
    val Dorado: Brush get() = Brush.linearGradient(listOf(OroClaro, Oro, OroOscuro))

    /** El cielo del momento: vivo arriba y se va apagando hacia un fondo oscuro para leer cómodo. */
    val FondoBrillo: Brush get() {
        val f = Fondo; val k = Intensidad
        return Brush.verticalGradient(
            0f to lerp(f, Cielo1, .80f * k),
            .17f to lerp(f, Cielo2, .62f * k),
            .36f to lerp(f, Cielo3, .30f * k),
            .58f to lerp(f, Cielo2, .07f * k),
            1f to f,
        )
    }

    // ── Neón de las carpetas ──
    val Neon: List<Color> get() = when (neonModoEstado.value) {
        com.vidayretiroconh.jubimusica.data.Neon.APAGADO -> emptyList()
        com.vidayretiroconh.jubimusica.data.Neon.AMBIENTE -> paleta.neon.map { Color(it) }
        com.vidayretiroconh.jubimusica.data.Neon.UN_COLOR -> listOf(Color(neonPropios.value.firstOrNull() ?: paleta.acento))
        com.vidayretiroconh.jubimusica.data.Neon.VARIOS -> neonPropios.value.ifEmpty { paleta.neon }.map { Color(it) }
    }
    val NeonGrosor: Float get() = neonGrosorEstado.floatValue
    val NeonBrillo: Float get() = neonBrilloEstado.floatValue
    val NeonMovimiento: Boolean get() = neonMovimientoEstado.value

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
/** La letra gordita de COCOTEANDO (Titan One): para los títulos de secciones, que se lean bien y combinen con la marca. */
val Caricatura = FontFamily(androidx.compose.ui.text.font.Font(R.font.titan_one))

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

package com.vidayretiroconh.jubimusica.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp

// Paleta cálida oscura de la marca (la misma del modo oscuro de la página)
object Jc {
    val Fondo = Color(0xFF171512)
    val Fondo2 = Color(0xFF1E1B16)
    val Tarjeta = Color(0xFF26221B)
    val Tarjeta2 = Color(0xFF302A21)
    val Oro = Color(0xFFDFBE7A)
    val OroFuerte = Color(0xFFD4AF37)
    val OroClaro = Color(0xFFF5E6A3)
    val OroOscuro = Color(0xFF9C7414)
    val Azul = Color(0xFF2C5CC0)
    val AzulMarino = Color(0xFF0B1F4D)
    val Texto = Color(0xFFF3EBDD)
    val TextoSuave = Color(0xFFB9AE9A)
    val Linea = Color(0x33DFBE7A)
    val Rojo = Color(0xFFE57373)
    val Verde = Color(0xFF7BC47F)

    val Dorado = Brush.linearGradient(listOf(OroClaro, OroFuerte, OroOscuro))
    val FondoBrillo = Brush.radialGradient(listOf(Color(0xFF3A2C12), Fondo), radius = 1400f)
}

private val esquema = darkColorScheme(
    primary = Jc.Oro,
    onPrimary = Jc.Fondo,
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
    outline = Jc.Linea,
    error = Jc.Rojo,
)

private val serif = FontFamily.Serif
private val sans = FontFamily.SansSerif

private val tipografia = Typography(
    displaySmall = TextStyle(fontFamily = serif, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = serif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp),
    headlineSmall = TextStyle(fontFamily = serif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = sans, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 25.sp),
    bodyLarge = TextStyle(fontFamily = sans, fontSize = 18.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = sans, fontSize = 16.sp, lineHeight = 23.sp),
    labelLarge = TextStyle(fontFamily = sans, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 22.sp),
    labelMedium = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
)

/** [escala] es el tamaño de letra elegido en Ajustes (se suma al del sistema). */
@Composable
fun TemaJubi(escala: Float, contenido: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * escala)) {
        MaterialTheme(colorScheme = esquema, typography = tipografia, content = contenido)
    }
}

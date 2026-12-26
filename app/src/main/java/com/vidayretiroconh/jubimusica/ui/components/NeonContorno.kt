package com.vidayretiroconh.jubimusica.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import com.vidayretiroconh.jubimusica.ui.theme.Jc

/**
 * Contorno de neón para las carpetas: uno o varios colores que dan la vuelta,
 * con resplandor y un pulso suave. Sigue al Ambiente vivo si así se eligió.
 * [colores], [grosorDp], [brillo] y [movimiento] permiten vistas previas con otros valores.
 */
fun Modifier.contornoNeon(
    radio: Dp,
    colores: List<Color>? = null,
    grosorDp: Float? = null,
    brillo: Float? = null,
    movimiento: Boolean? = null,
    forma: androidx.compose.ui.graphics.Shape? = null,   // si la carpeta tiene otra forma (círculo, corazón…), el neón la sigue
): Modifier = composed {
    val cols = colores ?: Jc.Neon
    if (cols.isEmpty()) return@composed this
    val g = grosorDp ?: Jc.NeonGrosor
    val b = brillo ?: Jc.NeonBrillo
    val mov = movimiento ?: Jc.NeonMovimiento
    // reloj suave a 15 cuadros por segundo (no 120): se ve fluido y casi no gasta batería.
    // Sin movimiento no hay reloj: se dibuja una sola vez.
    val reloj = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    if (mov) androidx.compose.runtime.LaunchedEffect(Unit) {
        val inicio = System.nanoTime()
        // espera un cuadro de pantalla (si la app no se ve, no hay cuadros y el reloj se detiene solo)
        while (true) { androidx.compose.runtime.withFrameNanos { reloj.floatValue = (it - inicio) / 1e9f }; kotlinx.coroutines.delay(55) }
    }
    drawBehind {
        val tt = reloj.floatValue
        val giro = if (mov) (tt * 360f / 7f) % 360f else 30f
        val pulso = if (mov) .89f + .11f * kotlin.math.sin(tt * 2f * Math.PI.toFloat() / 3.4f) else 1f
        if (forma == null) dibujarNeon(radio.toPx(), cols, g, b, giro, pulso)
        else {
            val contorno = forma.createOutline(size, layoutDirection, this)
            val ruta = androidx.compose.ui.graphics.Path().apply { addOutline(contorno) }
            dibujarNeonRuta(ruta, cols, g, b, giro, pulso)
        }
    }
}

fun DrawScope.dibujarNeon(radioPx: Float, cols: List<Color>, grosorDp: Float, brillo: Float, giro: Float, pulso: Float, tam: androidx.compose.ui.geometry.Size = size) {
    val grosor = grosorDp * density
    val brocha: Brush = if (cols.size == 1) SolidColor(cols[0]) else {
        val lista = (cols + cols.first()).map { it.toArgb() }.toIntArray()
        val sombreador = android.graphics.SweepGradient(tam.width / 2f, tam.height / 2f, lista, null)
        sombreador.setLocalMatrix(android.graphics.Matrix().apply { setRotate(giro, tam.width / 2f, tam.height / 2f) })
        ShaderBrush(sombreador)
    }
    val esquina = CornerRadius(radioPx)
    // resplandor (de afuera hacia adentro)
    if (brillo > 0f) {
        for ((ancho, alfa) in listOf(5.2f to .08f, 3.4f to .14f, 2.1f to .26f)) {
            drawRoundRect(brocha, Offset.Zero, tam, esquina, alpha = (alfa * brillo * pulso).coerceIn(0f, 1f), style = Stroke(grosor * ancho))
        }
    }
    // el tubo de neón y su brillo blanco del centro
    drawRoundRect(brocha, Offset.Zero, tam, esquina, style = Stroke(grosor))
    drawRoundRect(Color.White, Offset.Zero, tam, esquina, alpha = .55f * pulso, style = Stroke(grosor * .32f))
}


/** El mismo neón, siguiendo cualquier forma. */
fun DrawScope.dibujarNeonRuta(ruta: androidx.compose.ui.graphics.Path, cols: List<Color>, grosorDp: Float, brillo: Float, giro: Float, pulso: Float) {
    val grosor = grosorDp * density
    val brocha: Brush = if (cols.size == 1) SolidColor(cols[0]) else {
        val lista = (cols + cols.first()).map { it.toArgb() }.toIntArray()
        val sombreador = android.graphics.SweepGradient(size.width / 2f, size.height / 2f, lista, null)
        sombreador.setLocalMatrix(android.graphics.Matrix().apply { setRotate(giro, size.width / 2f, size.height / 2f) })
        ShaderBrush(sombreador)
    }
    if (brillo > 0f) for ((ancho, alfa) in listOf(5.2f to .08f, 3.4f to .14f, 2.1f to .26f))
        drawPath(ruta, brocha, alpha = (alfa * brillo * pulso).coerceIn(0f, 1f), style = Stroke(grosor * ancho))
    drawPath(ruta, brocha, style = Stroke(grosor))
    drawPath(ruta, Color.White, alpha = .55f * pulso, style = Stroke(grosor * .32f))
}

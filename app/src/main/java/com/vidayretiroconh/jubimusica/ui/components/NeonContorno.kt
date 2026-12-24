package com.vidayretiroconh.jubimusica.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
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
): Modifier = composed {
    val cols = colores ?: Jc.Neon
    if (cols.isEmpty()) return@composed this
    val g = grosorDp ?: Jc.NeonGrosor
    val b = brillo ?: Jc.NeonBrillo
    val mov = movimiento ?: Jc.NeonMovimiento
    val t = rememberInfiniteTransition(label = "neon")
    val giro by t.animateFloat(0f, 360f, infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "giro")
    val pulso by t.animateFloat(.78f, 1f, infiniteRepeatable(tween(1700), RepeatMode.Reverse), label = "pulso")
    drawBehind { dibujarNeon(radio.toPx(), cols, g, b, if (mov) giro else 30f, if (mov) pulso else 1f) }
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

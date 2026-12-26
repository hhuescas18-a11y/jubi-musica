package com.vidayretiroconh.jubimusica.ui.components

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Las formas que puede tener una carpeta en el inicio (todas: las tuyas y las que Jubi arma sola).
 * 0 = la de siempre (cada sección trae la suya: cuadro con curvitas o círculo en los artistas).
 */
object FormasCarpeta {
    val nombres = listOf("La de siempre", "Círculo", "Curvitas", "Cuadrada", "Arco", "Hexágono", "Flor", "Corazón")

    /** Estas se ven mejor como una figura con el nombre abajo (no como tarjeta). */
    fun esFigura(i: Int) = i == 1 || i >= 4

    private val hexagono = GenericShape { s, _ ->
        val cx = s.width / 2; val cy = s.height / 2; val r = min(s.width, s.height) / 2
        for (k in 0 until 6) {
            val a = PI / 3 * k - PI / 2
            val x = cx + r * cos(a).toFloat(); val y = cy + r * sin(a).toFloat()
            if (k == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    /** Como galleta o flor: la orilla ondula suave (8 pétalos). */
    private val flor = GenericShape { s, _ ->
        val cx = s.width / 2; val cy = s.height / 2; val r = min(s.width, s.height) / 2
        val pasos = 160
        for (k in 0..pasos) {
            val a = 2 * PI * k / pasos
            val rr = r * (.9f + .1f * cos(8 * a).toFloat())
            val x = cx + rr * cos(a).toFloat(); val y = cy + rr * sin(a).toFloat()
            if (k == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    private val corazon = GenericShape { s, _ ->
        val w = s.width; val h = s.height
        moveTo(w * .5f, h * .96f)
        cubicTo(w * .14f, h * .70f, -w * .04f, h * .42f, w * .10f, h * .20f)
        cubicTo(w * .22f, h * .02f, w * .44f, h * .04f, w * .5f, h * .24f)
        cubicTo(w * .56f, h * .04f, w * .78f, h * .02f, w * .90f, h * .20f)
        cubicTo(w * 1.04f, h * .42f, w * .86f, h * .70f, w * .5f, h * .96f)
        close()
    }

    fun forma(i: Int, defecto: Shape): Shape = when (i) {
        1 -> CircleShape
        2 -> RoundedCornerShape(26)
        3 -> RoundedCornerShape(6)
        4 -> RoundedCornerShape(topStartPercent = 50, topEndPercent = 50, bottomEndPercent = 12, bottomStartPercent = 12)
        5 -> hexagono
        6 -> flor
        7 -> corazon
        else -> defecto
    }
}

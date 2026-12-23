package com.vidayretiroconh.jubimusica.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.media3.common.util.UnstableApi
import com.vidayretiroconh.jubimusica.data.Ondas
import com.vidayretiroconh.jubimusica.playback.AnalizadorAudio
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Fondo que reacciona a la música real (lee el sonido del reproductor, sin micrófono).
 * Ondas: anillos que salen del centro con cada golpe de graves.
 * Barras: espectro elegante abajo, con reflejo.
 * Aura: manchas de luz suaves que respiran con la música.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun FondoMusical(estilo: Ondas, sonando: Boolean, modifier: Modifier, color2: Color = Jc.Azul) {
    if (estilo == Ondas.APAGADAS) return
    var bandas by remember { mutableStateOf(FloatArray(AnalizadorAudio.NUM_BANDAS)) }
    var nivel by remember { mutableFloatStateOf(0f) }
    var graves by remember { mutableFloatStateOf(0f) }
    var t by remember { mutableFloatStateOf(0f) }
    val anillos = remember { ArrayDeque<FloatArray>() } // [radio relativo, fuerza]
    var ultimoGolpe by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(sonando) {
        var antes = 0L
        while (true) {
            withFrameNanos { ahora ->
                val dt = if (antes == 0L) 0f else ((ahora - antes) / 1e9f).coerceAtMost(.05f)
                antes = ahora
                if (!sonando) AnalizadorAudio.apagarSuave()
                bandas = AnalizadorAudio.bandas
                nivel = AnalizadorAudio.nivel
                graves = AnalizadorAudio.graves
                t += dt
                // un anillo nuevo en cada golpe de graves
                if (graves > .42f && graves - ultimoGolpe > .06f && (anillos.lastOrNull()?.get(0) ?: 1f) > .12f) {
                    anillos.addLast(floatArrayOf(0f, graves))
                }
                ultimoGolpe = graves
                val it = anillos.iterator()
                while (it.hasNext()) { val a = it.next(); a[0] += dt * .45f; if (a[0] > 1.1f) it.remove() }
            }
        }
    }

    val acento = Jc.Oro
    Canvas(modifier) {
        val w = size.width; val h = size.height
        when (estilo) {
            Ondas.ONDAS -> {
                val centro = Offset(w / 2f, h * .5f)
                val rMax = maxOf(w, h) * .62f
                drawCircle(
                    Brush.radialGradient(listOf(acento.copy(alpha = .10f + graves * .22f), Color.Transparent), centro, rMax * (.35f + graves * .25f)),
                    rMax, centro,
                )
                anillos.forEach { a ->
                    val r = a[0] * rMax
                    val alfa = ((1f - a[0]) * .55f * a[1]).coerceIn(0f, .6f)
                    drawCircle(acento.copy(alpha = alfa), r, centro, style = Stroke(width = (2f + a[1] * 6f) * density))
                }
                // corona que vibra con todas las bandas
                val rBase = minOf(w, h) * .22f
                val n = bandas.size
                for (i in 0 until n * 2) {
                    val b = bandas[if (i < n) i else 2 * n - 1 - i]
                    val ang = (i / (n * 2f)) * 2 * PI + t * .15
                    val r1 = rBase; val r2 = rBase + b * rBase * .9f
                    drawLine(
                        lerp(acento, Color.White, b * .5f).copy(alpha = .25f + b * .5f),
                        Offset(centro.x + (cos(ang) * r1).toFloat(), centro.y + (sin(ang) * r1).toFloat()),
                        Offset(centro.x + (cos(ang) * r2).toFloat(), centro.y + (sin(ang) * r2).toFloat()),
                        strokeWidth = 3f * density, cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    )
                }
            }
            Ondas.BARRAS -> {
                val n = bandas.size
                val ancho = w / (n * 1.45f)
                val hueco = ancho * .45f
                val inicio = (w - n * (ancho + hueco) + hueco) / 2f
                val base = h * .86f
                for (i in 0 until n) {
                    val b = bandas[i]
                    val alto = (h * .32f) * (.04f + b)
                    val x = inicio + i * (ancho + hueco)
                    drawRoundRect(
                        Brush.verticalGradient(listOf(lerp(acento, Color.White, .4f), acento, acento.copy(alpha = .2f)), base - alto, base),
                        Offset(x, base - alto), Size(ancho, alto), CornerRadius(ancho / 2),
                    )
                    // reflejo
                    drawRoundRect(
                        Brush.verticalGradient(listOf(acento.copy(alpha = .22f), Color.Transparent), base + 4f, base + alto * .5f),
                        Offset(x, base + 4f), Size(ancho, alto * .5f), CornerRadius(ancho / 2),
                    )
                }
            }
            Ondas.AURA -> {
                val manchas = listOf(
                    Triple(.25f, .30f, acento), Triple(.75f, .40f, color2), Triple(.50f, .75f, lerp(acento, Color(0xFFFF5E7E), .5f)),
                )
                manchas.forEachIndexed { i, (fx, fy, col) ->
                    val b = bandas[(i * 7) % bandas.size]
                    val cx = w * fx + cos(t * .3f + i * 2f) * w * .08f
                    val cy = h * fy + sin(t * .25f + i) * h * .06f
                    val r = maxOf(w, h) * (.28f + b * .22f + nivel * .1f)
                    drawCircle(Brush.radialGradient(listOf(col.copy(alpha = .16f + b * .22f), Color.Transparent), Offset(cx, cy), r), r, Offset(cx, cy))
                }
            }
            Ondas.APAGADAS -> Unit
        }
    }
}

/** Tres barritas animadas al ritmo (para la canción que está sonando en las listas). */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun BarritasRitmo(sonando: Boolean, modifier: Modifier, color: Color = Jc.Oro) {
    var b by remember { mutableStateOf(floatArrayOf(.3f, .6f, .4f)) }
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(sonando) {
        while (true) {
            withFrameNanos { n ->
                t = n / 1e9f
                val bd = AnalizadorAudio.bandas
                b = if (sonando) floatArrayOf(
                    (.25f + bd[2] * .9f + sin(t * 9f) * .08f).coerceIn(.15f, 1f),
                    (.25f + bd[9] * .9f + sin(t * 11f + 1f) * .08f).coerceIn(.15f, 1f),
                    (.25f + bd[16] * .9f + sin(t * 7f + 2f) * .08f).coerceIn(.15f, 1f),
                ) else floatArrayOf(.2f, .2f, .2f)
            }
        }
    }
    Canvas(modifier) {
        val ancho = size.width / 5f
        for (i in 0..2) {
            val alto = size.height * b[i]
            drawRoundRect(color, Offset(ancho * (i * 2), size.height - alto), Size(ancho, alto), CornerRadius(ancho / 2))
        }
    }
}

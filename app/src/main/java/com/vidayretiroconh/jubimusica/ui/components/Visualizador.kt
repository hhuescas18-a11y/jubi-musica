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
import com.vidayretiroconh.jubimusica.playback.AnalizadorAudio
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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

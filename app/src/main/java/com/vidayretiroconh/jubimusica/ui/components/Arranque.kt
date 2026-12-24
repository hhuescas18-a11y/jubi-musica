package com.vidayretiroconh.jubimusica.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.R
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

/**
 * Entrada de la app (1.3 s): el cielo del ambiente de ahorita, Jubi y los cocos
 * entran rebotando con confeti y aparece COCOTEANDO ATM. Se salta con un toque.
 */
@Composable
fun PantallaArranque(alTerminar: () -> Unit) {
    val salto = remember { Animatable(0f) }
    val texto = remember { Animatable(0f) }
    val confeti = remember { Animatable(0f) }
    val salida = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        launch { confeti.animateTo(1f, tween(1500, easing = LinearEasing)) }
        launch { salto.animateTo(1f, spring(dampingRatio = .42f, stiffness = Spring.StiffnessLow)) }
        delay(260)
        texto.animateTo(1f, spring(dampingRatio = .5f, stiffness = Spring.StiffnessMediumLow))
        delay(520)
        salida.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
        alTerminar()
    }
    val pal = Jc.paleta
    val piezas = remember {
        val r = java.util.Random(11)
        List(46) { floatArrayOf(r.nextFloat(), r.nextFloat() * .5f, r.nextFloat() * 360f, .6f + r.nextFloat() * .8f, r.nextInt(6).toFloat()) }
    }
    val colores = listOf(Color(0xFFFFD34E), Color(0xFF5FD3C9), Color(0xFFFF6FB0), Color.White, Color(0xFFB48CFF), Color(0xFFFFB23F))
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = salida.value }
            .background(Brush.verticalGradient(listOf(Color(pal.cielo[0]), Color(pal.cielo[1]), Color(pal.cielo[2]))))
            .clickable(remember { MutableInteractionSource() }, null) { alTerminar() },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val t = confeti.value
            piezas.forEach { p ->
                val x = p[0] * size.width + sin((t * 6 + p[2]).toDouble()).toFloat() * 18.dp.toPx()
                val y = (p[1] - .55f + t * 1.4f * p[3]) * size.height
                rotate(p[2] + t * 540f * p[3], Offset(x, y)) {
                    drawRect(colores[p[4].toInt()], Offset(x - 7f, y - 4f), Size(16.dp.toPx() * .7f, 8.dp.toPx() * .7f))
                }
            }
        }
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painterResource(R.drawable.jubi_fiesta), "Jubi y los cocos",
                Modifier.size(230.dp).graphicsLayer {
                    val k = salto.value
                    scaleX = .3f + .7f * k; scaleY = .3f + .7f * k
                    translationY = (1f - k) * 220f
                    rotationZ = (1f - k) * -14f
                },
            )
            Box(Modifier.padding(top = 6.dp).graphicsLayer {
                val k = texto.value
                alpha = k.coerceIn(0f, 1f); scaleX = .6f + .4f * k; scaleY = .6f + .4f * k
            }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TextoCaricatura("COCOTEANDO", 40.sp, Color(0xFFFFD6F0), grosor = 12f)
                    CalcomaniaATM(20.sp, Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}

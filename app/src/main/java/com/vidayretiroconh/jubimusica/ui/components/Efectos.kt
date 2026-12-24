package com.vidayretiroconh.jubimusica.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.media3.common.util.UnstableApi
import com.vidayretiroconh.jubimusica.data.Ajustes
import com.vidayretiroconh.jubimusica.data.ColorEfecto
import com.vidayretiroconh.jubimusica.data.Efecto
import com.vidayretiroconh.jubimusica.playback.AnalizadorAudio
import com.vidayretiroconh.jubimusica.ui.screens.ModoCaptura
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Nombre y frase de cada efecto (para el selector). */
fun nombreEfecto(e: Efecto) = when (e) {
    Efecto.NINGUNO -> "Ninguno"
    Efecto.AGUA -> "Agua"
    Efecto.AURORA -> "Aurora"
    Efecto.SEDA -> "Seda"
    Efecto.HALO -> "Halo"
    Efecto.ESTRELLAS -> "Polvo de estrellas"
    Efecto.LAVA -> "Lava"
    Efecto.CRISTAL -> "Cristal"
    Efecto.ECLIPSE -> "Eclipse"
    Efecto.BRUMA -> "Nebulosa"
    Efecto.ONDA -> "Onda de choque"
    Efecto.CONCIERTO -> "Concierto"
    Efecto.CONFETI -> "Fiesta de confeti"
}

fun fraseEfecto(e: Efecto) = when (e) {
    Efecto.NINGUNO -> "Solo tu letra, limpio y sin distracciones."
    Efecto.AGUA -> "Cada golpe del bajo cae como una gota sobre agua oscura y abre anillos que reflejan la luz."
    Efecto.AURORA -> "Tres cortinas de luz boreal: la de abajo baila con los graves, la de en medio con la voz y la de arriba con los agudos."
    Efecto.SEDA -> "Decenas de hilos de seda que ondulan juntos; cada frecuencia de la canción mueve una parte de la tela."
    Efecto.HALO -> "Un anillo de 120 filamentos de luz que dibuja todo el espectro de la canción alrededor del centro."
    Efecto.ESTRELLAS -> "Viajas entre estrellas: el bajo te acelera hasta el salto a la velocidad de la luz y los agudos las hacen titilar."
    Efecto.LAVA -> "Gotas líquidas que flotan, se funden entre sí y se inflan con cada golpe del bajo."
    Efecto.CRISTAL -> "Ecualizador de vidrio en espejo: graves al centro, picos que caen con gravedad y reflejo en el piso."
    Efecto.ECLIPSE -> "Un sol negro con corona de fuego que respira con el bajo; sus llamaradas crecen con los agudos."
    Efecto.BRUMA -> "Humo cósmico que se dobla sobre sí mismo; la energía de la canción lo enciende."
    Efecto.ONDA -> "Cada golpe del bombo suelta una onda expansiva de luz; la tarola dispara destellos y un anillo de partículas baila con todo el espectro."
    Efecto.CONCIERTO -> "Luces de escenario que barren de lado a lado, humo abajo y estrobos que disparan con el bombo y la tarola. Como estar en primera fila."
    Efecto.CONFETI -> "Explosiones de confeti y serpentinas con cada golpe de la canción, con los colores de tu ambiente. ¡Puro Cocoteando!"
}

/** Los efectos que usan la tarjeta gráfica (Android 13 en adelante). */
private fun fuenteDe(e: Efecto): String? = when (e) {
    Efecto.AGUA -> Sombreadores.AGUA
    Efecto.AURORA -> Sombreadores.AURORA
    Efecto.LAVA -> Sombreadores.LAVA
    Efecto.ECLIPSE -> Sombreadores.ECLIPSE
    Efecto.BRUMA -> Sombreadores.BRUMA
    else -> null
}

/**
 * Lo que "oye" el efecto en cada cuadro: bandas, graves, medios, agudos y golpes del bajo.
 * Si [demo] es verdadero inventa una canción de 112 pulsos por minuto (para las vistas previas).
 */
@androidx.annotation.OptIn(UnstableApi::class)
class Musica {
    val bandas = FloatArray(AnalizadorAudio.NUM_BANDAS)
    var nivel = 0f; var graves = 0f; var medios = 0f; var agudos = 0f
    var t = 0f
    var golpe = 0f
    /** Golpe de tarola o palmas (más corto y brillante que el del bombo). */
    var chasquido = 0f
    /** Cuántos golpes de bombo van (para efectos que cambian algo en cada golpe). */
    var cuentaGolpes = 0
    private val oido = AnalizadorAudio.Instante()
    /** 8 gotas para el efecto Agua: x, y, momento, fuerza. */
    val gotas = FloatArray(32) { if (it % 4 == 2) -100f else 0f }
    private var siguienteGota = 0
    private var promGraves = 0f
    private var ultimoGolpe = -10f
    private var faseDemo = 0f
    private val azar = Random(7)
    var aspecto = 1f

    fun avanzar(dt: Float, sonando: Boolean, demo: Boolean) {
        val real = sonando && !demo
        t += dt * if (real || demo) 1f else .45f
        if (demo) {
            faseDemo += dt * 112f / 60f
            val f = faseDemo - floor(faseDemo)
            val kick = exp(-f * 7f)
            val hat = exp(-((faseDemo * 2f) - floor(faseDemo * 2f)) * 10f)
            for (i in bandas.indices) {
                val u = i / (bandas.size - 1f)
                bandas[i] = (when {
                    u < .2f -> .18f + .7f * kick
                    u < .65f -> .32f + .22f * sin(t * 2.7f + i * .7f) + .12f * kick
                    else -> .2f + .35f * hat * (.6f + .4f * sin(t * 5f + i))
                }).coerceIn(0f, 1f)
            }
            nivel = .45f + .3f * kick
            if (f < dt * 112f / 60f + .001f) nuevoGolpe(.6f + .4f * abs(sin(faseDemo * .37f)))
            if (((faseDemo * 2f) - floor(faseDemo * 2f)) < dt * 112f / 30f + .001f && (floor(faseDemo * 2f).toInt() % 2 == 1)) chasquido = max(chasquido, .8f)
        } else {
            if (!sonando) AnalizadorAudio.apagarSuave()
            // lo que se oye EN ESTE MOMENTO (sincronizado con la bocina o el Bluetooth)
            AnalizadorAudio.alOido(oido)
            for (i in bandas.indices) bandas[i] = oido.bandas.getOrElse(i) { 0f }
            nivel = oido.nivel
            if (sonando && oido.golpe > 0f) nuevoGolpe(oido.golpe)
            if (sonando && oido.chasquido > 0f) chasquido = max(chasquido, oido.chasquido)
        }
        graves = (bandas[0] + bandas[1] + bandas[2] + bandas[3] + bandas[4]) / 5f
        medios = (8..15).sumOf { bandas[it].toDouble() }.toFloat() / 8f
        agudos = (17..23).sumOf { bandas[it].toDouble() }.toFloat() / 7f
        golpe *= exp(-dt * 5f)
        chasquido *= exp(-dt * 9f)
    }

    private fun nuevoGolpe(fuerza: Float) {
        ultimoGolpe = t
        cuentaGolpes++
        golpe = max(golpe, fuerza)
        val k = (siguienteGota % 8) * 4
        val centro = siguienteGota == 0
        gotas[k] = if (centro) 0f else (azar.nextFloat() - .5f) * .8f * aspecto
        gotas[k + 1] = if (centro) 0f else (azar.nextFloat() - .5f) * .7f
        gotas[k + 2] = t
        gotas[k + 3] = fuerza
        siguienteGota++
    }

    /** Valor suave en cualquier punto del espectro (0 = graves, 1 = agudos). */
    fun espectro(u: Float): Float {
        val x = u.coerceIn(0f, 1f) * (bandas.size - 1)
        val i = x.toInt().coerceAtMost(bandas.size - 2)
        val f = x - i
        val s = f * f * (3 - 2 * f)
        return bandas[i] * (1 - s) + bandas[i + 1] * s
    }
}

private fun girarTono(c: Color, grados: Float, sat: Float = 1f, luz: Float = 1f): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    hsv[0] = ((hsv[0] + grados) % 360f + 360f) % 360f
    hsv[1] = (hsv[1] * sat).coerceIn(0f, 1f)
    hsv[2] = (hsv[2] * luz).coerceIn(0f, 1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun coloresDe(modo: ColorEfecto, acento: Color, t: Float): Pair<Color, Color> = when (modo) {
    ColorEfecto.ACENTO -> acento to girarTono(acento, -14f, .7f, 1.25f)
    ColorEfecto.DUO -> acento to girarTono(acento, 165f, 1.1f, 1.1f)
    ColorEfecto.ARCOIRIS -> {
        val h = (t * 18f) % 360f
        Color.hsv(h, .62f, 1f) to Color.hsv((h + 70f) % 360f, .7f, 1f)
    }
}

/** Atajo: dibuja el efecto que el usuario eligió en Ajustes. */
@Composable
fun FondoMusical(a: Ajustes, sonando: Boolean, modifier: Modifier) =
    FondoMusical(a.efecto, sonando, modifier, a.intensidadEfecto, a.colorEfecto)

/**
 * Fondo que reacciona a la música real (lee el sonido del reproductor, sin micrófono).
 * Cuando la música está en pausa, el efecto sigue respirando muy lento.
 */
@Composable
fun FondoMusical(
    efectoGuardado: Efecto, sonando: Boolean, modifier: Modifier,
    intensidad: Float = .7f, modoColor: ColorEfecto = ColorEfecto.ACENTO, demo: Boolean = false,
) {
    val efecto = when (efectoGuardado) { Efecto.LAVA -> Efecto.ONDA; Efecto.BRUMA -> Efecto.CONCIERTO; else -> efectoGuardado }
    if (efecto == Efecto.NINGUNO) return
    val m = remember { Musica() }
    var cuadro by remember { mutableIntStateOf(0) }
    val suena by rememberUpdatedState(sonando)
    val esDemo = demo || ModoCaptura.activo
    LaunchedEffect(esDemo) {
        var antes = 0L
        while (true) {
            withFrameNanos { ahora ->
                val dt = if (antes == 0L) .016f else ((ahora - antes) / 1e9f).coerceIn(0f, .05f)
                antes = ahora
                m.avanzar(dt, suena, esDemo)
                cuadro++
            }
        }
    }
    val fuente = fuenteDe(efecto)
    val sombreador = remember(efecto) {
        if (fuente != null && Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(fuente) }.getOrNull() else null
    }
    val estrellas = remember(efecto) { if (efecto == Efecto.ESTRELLAS) Estrellas() else null }
    val ondas = remember(efecto) { if (efecto == Efecto.ONDA) Ondas() else null }
    val confeti = remember(efecto) { if (efecto == Efecto.CONFETI) Confeti() else null }
    val neon = Jc.Neon.ifEmpty { Jc.paleta.neon.map { Color(it) } }
    val picos = remember(efecto) { FloatArray(33) }
    val acento = Jc.Oro
    val k = intensidad.coerceIn(.05f, 1f)

    Canvas(modifier) {
        if (cuadro < 0) return@Canvas // leerlo hace que se redibuje en cada cuadro
        m.aspecto = size.width / max(1f, size.height)
        val (c1, c2) = coloresDe(modoColor, acento, m.t)
        // la tarjeta gráfica solo puede usarse si la pantalla se dibuja con aceleración (siempre en el celular)
        val conGrafica = drawContext.canvas.nativeCanvas.isHardwareAccelerated || ModoCaptura.activo
        if (sombreador != null && Build.VERSION.SDK_INT >= 33 && conGrafica) {
            if (!dibujarSombreador(sombreador, m, c1, c2, k)) dibujarAuraSimple(m, c1, c2, k)
        } else when (efecto) {
            Efecto.SEDA -> dibujarSeda(m, c1, c2, k)
            Efecto.HALO -> dibujarHalo(m, c1, c2, k)
            Efecto.ESTRELLAS -> estrellas?.dibujar(this, m, c1, c2, k)
            Efecto.CRISTAL -> dibujarCristal(m, c1, c2, k, picos)
            Efecto.ONDA -> ondas?.dibujar(this, m, c1, c2, k)
            Efecto.CONCIERTO -> dibujarConcierto(m, c1, c2, k)
            Efecto.CONFETI -> confeti?.dibujar(this, m, c1, c2, k, neon)
            else -> dibujarAuraSimple(m, c1, c2, k) // celulares con Android 12 o menos
        }
    }
}

private fun DrawScope.dibujarSombreador(s: RuntimeShader, m: Musica, c1: Color, c2: Color, k: Float): Boolean {
    if (Build.VERSION.SDK_INT < 33) return false
    fun f(n: String, vararg v: Float) = runCatching { s.setFloatUniform(n, v) }
    f("res", size.width, size.height)
    f("t", m.t)
    f("inten", k)
    f("c1", c1.red, c1.green, c1.blue)
    f("c2", c2.red, c2.green, c2.blue)
    f("graves", m.graves); f("medios", m.medios); f("agudos", m.agudos)
    f("energia", m.nivel); f("golpe", m.golpe)
    for (i in 0 until 8) f("g$i", m.gotas[i * 4], m.gotas[i * 4 + 1], m.gotas[i * 4 + 2], m.gotas[i * 4 + 3])
    return runCatching { drawRect(ShaderBrush(s)) }.isSuccess
}

// ───────────────────────── efectos dibujados a mano ─────────────────────────

/** SEDA: 34 hilos que ondulan juntos como una tela; cada parte del ancho escucha una frecuencia. */
private fun DrawScope.dibujarSeda(m: Musica, c1: Color, c2: Color, k: Float) {
    val w = size.width; val h = size.height
    val n = 34
    val puntos = 64
    drawRect(Brush.radialGradient(listOf(c1.copy(alpha = .10f * k + m.graves * .12f * k), Color.Transparent), Offset(w / 2, h / 2), max(w, h) * .6f))
    for (hilo in 0 until n) {
        val f = hilo / (n - 1f)
        val p = Path()
        for (j in 0..puntos) {
            val u = j / puntos.toFloat()
            val campana = exp(-((u - .5f) * 2.4f).pow(2))
            val banda = (m.espectro(abs(u - .5f) * 2f) * .6f + m.graves * .25f + m.medios * .15f)
            val amp = h * (.05f + .16f * banda) * (.7f + m.nivel * .5f) * (.35f + .65f * campana)
            val y = h * .5f + (f - .5f) * h * .24f +
                sin(u * 6.283f + m.t * .6f + f * 2.2f) * amp * .5f +
                sin(u * 14.4f - m.t * .9f + f * 1.3f) * amp * .22f * (.5f + m.medios) +
                sin(u * 31f + m.t * 1.7f + f * 4f) * amp * .05f * (.3f + m.agudos)
            if (j == 0) p.moveTo(0f, y) else p.lineTo(u * w, y)
        }
        val col = lerp(c1, c2, f)
        val brillante = hilo % 6 == 3
        val alfa = ((.30f + .30f * m.nivel) * k).coerceIn(0f, 1f)
        val pincel = Brush.horizontalGradient(listOf(Color.Transparent, col.copy(alpha = alfa), lerp(col, Color.White, .35f).copy(alpha = alfa * 1.3f), col.copy(alpha = alfa), Color.Transparent))
        if (brillante) drawPath(p, Brush.horizontalGradient(listOf(Color.Transparent, col.copy(alpha = alfa * .45f), Color.Transparent)), style = Stroke(9f * density, cap = StrokeCap.Round))
        drawPath(p, pincel, style = Stroke((if (brillante) 1.8f else 1.1f) * density, cap = StrokeCap.Round))
    }
}

/** HALO: anillo de filamentos de luz con todo el espectro, en espejo; late con el bajo. */
private fun DrawScope.dibujarHalo(m: Musica, c1: Color, c2: Color, k: Float) {
    val w = size.width; val h = size.height
    val centro = Offset(w / 2, h / 2)
    val base = min(w, h) * .21f * (1f + m.golpe * .07f)
    drawCircle(Brush.radialGradient(listOf(c1.copy(alpha = (.22f + m.graves * .3f) * k), c2.copy(alpha = .06f * k), Color.Transparent), centro, base * 2.6f), base * 2.6f, centro)
    val n = 120
    for (pase in 0..1) {
        for (i in 0 until n) {
            val u = i / n.toFloat()
            val espejo = if (u < .5f) u * 2f else (1f - u) * 2f
            val b = m.espectro(espejo)
            val ang = u * 2f * PI.toFloat() + m.t * .08f - PI.toFloat() / 2f
            val largo = base * (.06f + b * .85f)
            val r1 = base; val r2 = base + largo
            val cx = cos(ang); val sy = sin(ang)
            val col = lerp(lerp(c1, c2, espejo), Color.White, b * .55f)
            if (pase == 0) drawLine(col.copy(alpha = .07f * k), Offset(centro.x + cx * r1, centro.y + sy * r1), Offset(centro.x + cx * r2, centro.y + sy * r2), 7f * density, StrokeCap.Round)
            else drawLine(col.copy(alpha = ((.35f + .6f * b) * k).coerceAtMost(1f)), Offset(centro.x + cx * r1, centro.y + sy * r1), Offset(centro.x + cx * r2, centro.y + sy * r2), 2.2f * density, StrokeCap.Round)
        }
    }
    drawCircle(c2.copy(alpha = .5f * k), base * .97f, centro, style = Stroke(1.4f * density))
    // corona interior de puntos que gira al revés con los agudos
    for (i in 0 until 60) {
        val ang = i / 60f * 2f * PI.toFloat() - m.t * .2f
        val r = base * .84f
        drawCircle(Color.White.copy(alpha = (.15f + m.agudos * .6f) * k), (1f + m.agudos * 1.8f) * density, Offset(centro.x + cos(ang) * r, centro.y + sin(ang) * r))
    }
    drawCircle(c1.copy(alpha = .10f * k), base * 1.9f, centro, style = Stroke(.8f * density))
}

/** CRISTAL: ecualizador de vidrio en espejo, con picos que caen y reflejo. */
private fun DrawScope.dibujarCristal(m: Musica, c1: Color, c2: Color, k: Float, picos: FloatArray) {
    val w = size.width; val h = size.height
    val n = picos.size
    val total = w * .86f
    val paso = total / n
    val ancho = paso * .56f
    val inicio = (w - total) / 2f + (paso - ancho) / 2f
    val piso = h * .68f
    val altoMax = h * .32f
    drawLine(
        Brush.horizontalGradient(listOf(Color.Transparent, c1.copy(alpha = .5f * k), Color.Transparent)),
        Offset(w * .05f, piso + 3f * density), Offset(w * .95f, piso + 3f * density), 1f * density,
    )
    for (i in 0 until n) {
        val u = abs(i - (n - 1) / 2f) / ((n - 1) / 2f)
        val v = m.espectro(u)
        val alto = altoMax * (.03f + v)
        picos[i] = max(picos[i] - .006f, v)
        val x = inicio + i * paso
        val col = lerp(c1, c2, u)
        // resplandor
        drawRoundRect(col.copy(alpha = .10f * k), Offset(x - ancho * .6f, piso - alto - ancho * .3f), Size(ancho * 2.2f, alto + ancho * .6f), CornerRadius(ancho))
        // barra de vidrio
        drawRoundRect(
            Brush.verticalGradient(listOf(lerp(col, Color.White, .55f).copy(alpha = .95f * k), col.copy(alpha = .85f * k), col.copy(alpha = .35f * k)), piso - alto, piso),
            Offset(x, piso - alto), Size(ancho, alto), CornerRadius(ancho / 2),
        )
        // brillo del vidrio
        drawRoundRect(Color.White.copy(alpha = .28f * k), Offset(x + ancho * .18f, piso - alto + ancho * .3f), Size(ancho * .16f, max(0f, alto - ancho * .6f)), CornerRadius(ancho))
        // pico que cae con gravedad
        val yPico = piso - altoMax * (.03f + picos[i]) - 5f * density
        drawRoundRect(Color.White.copy(alpha = .85f * k), Offset(x, yPico - 2.5f * density), Size(ancho, 2.5f * density), CornerRadius(2f * density))
        // reflejo en el piso
        drawRoundRect(
            Brush.verticalGradient(listOf(col.copy(alpha = .28f * k), Color.Transparent), piso + 6f * density, piso + 6f * density + alto * .5f),
            Offset(x, piso + 6f * density), Size(ancho, alto * .5f), CornerRadius(ancho / 2),
        )
    }
}

/** POLVO DE ESTRELLAS: 260 estrellas en 3D que vienen hacia ti. */
private class Estrellas {
    private val n = 420
    private val x = FloatArray(n); private val y = FloatArray(n); private val z = FloatArray(n)
    private val tono = FloatArray(n)
    private val azar = Random(11)
    init { for (i in 0 until n) nueva(i, azar.nextFloat()) }
    private fun nueva(i: Int, zz: Float) {
        x[i] = azar.nextFloat() * 2f - 1f; y[i] = azar.nextFloat() * 2f - 1f; z[i] = .05f + zz * .95f; tono[i] = azar.nextFloat()
    }
    private var antes = 0f

    fun dibujar(d: DrawScope, m: Musica, c1: Color, c2: Color, k: Float) = with(d) {
        val w = size.width; val h = size.height
        val dt = (m.t - antes).coerceIn(0f, .05f); antes = m.t
        val vel = .09f + m.nivel * .22f + m.golpe * .9f
        val centro = Offset(w / 2, h / 2)
        drawCircle(Brush.radialGradient(listOf(c1.copy(alpha = (.12f + m.graves * .2f) * k), Color.Transparent), centro, max(w, h) * .5f), max(w, h) * .5f, centro)
        val esc = max(w, h) * .42f
        for (i in 0 until n) {
            z[i] -= vel * dt
            if (z[i] < .03f) { nueva(i, 1f) }
            val px = centro.x + x[i] / z[i] * esc
            val py = centro.y + y[i] / z[i] * esc
            if (px < -20 || px > w + 20 || py < -20 || py > h + 20) { nueva(i, 1f); continue }
            val zAntes = (z[i] + vel * .06f).coerceAtMost(1f)
            val qx = centro.x + x[i] / zAntes * esc
            val qy = centro.y + y[i] / zAntes * esc
            val cerca = (1f - z[i]).pow(1.1f).coerceAtLeast(.18f)
            val titila = .75f + .25f * sin(m.t * 9f + i) * (.4f + m.agudos)
            val col = when {
                tono[i] < .45f -> lerp(c1, Color.White, .4f)
                tono[i] < .8f -> lerp(c2, Color.White, .3f)
                else -> Color.White
            }.copy(alpha = (cerca * titila * k).coerceIn(0f, 1f))
            drawLine(
                Brush.linearGradient(listOf(col.copy(alpha = 0f), col), Offset(qx, qy), Offset(px, py)),
                Offset(qx, qy), Offset(px, py), (.6f + cerca * 2.2f) * density, StrokeCap.Round,
            )
        }
    }
}

/** Respaldo para celulares sin Android 13: manchas de luz que respiran. */
private fun DrawScope.dibujarAuraSimple(m: Musica, c1: Color, c2: Color, k: Float) {
    val w = size.width; val h = size.height
    listOf(Triple(.28f, .32f, c1), Triple(.72f, .45f, c2), Triple(.5f, .74f, lerp(c1, c2, .5f))).forEachIndexed { i, (fx, fy, col) ->
        val b = m.bandas[(i * 7) % m.bandas.size]
        val cx = w * fx + cos(m.t * .3f + i * 2f) * w * .08f
        val cy = h * fy + sin(m.t * .25f + i) * h * .06f
        val r = max(w, h) * (.28f + b * .22f + m.nivel * .1f)
        drawCircle(Brush.radialGradient(listOf(col.copy(alpha = (.16f + b * .25f) * k), Color.Transparent), Offset(cx, cy), r), r, Offset(cx, cy))
    }
}


// ───────────────────────── efectos que laten con el ritmo (v8) ─────────────────────────

/** ONDA DE CHOQUE: anillos que salen del centro con cada golpe, destellos con la tarola y partículas en círculo. */
private class Ondas {
    private val nace = FloatArray(10) { -100f }
    private val fuerza = FloatArray(10)
    private var siguiente = 0
    private var vistos = 0
    private var chas = -100f

    fun dibujar(d: DrawScope, m: Musica, c1: Color, c2: Color, k: Float) = with(d) {
        val w = size.width; val h = size.height
        val centro = Offset(w / 2, h / 2)
        val maxR = kotlin.math.hypot(w, h) * .55f
        if (m.cuentaGolpes != vistos) {
            vistos = m.cuentaGolpes
            nace[siguiente % nace.size] = m.t; fuerza[siguiente % nace.size] = m.golpe.coerceAtLeast(.4f); siguiente++
        }
        if (m.chasquido > .55f && m.t - chas > .12f) chas = m.t
        // pulso de fondo
        drawCircle(Brush.radialGradient(listOf(c1.copy(alpha = (.10f + .30f * m.golpe) * k), c2.copy(alpha = .05f * k), Color.Transparent), centro, maxR), maxR, centro)
        // anillos
        for (i in nace.indices) {
            val edad = m.t - nace[i]
            if (edad < 0f || edad > 1.6f) continue
            val p = edad / 1.6f
            val r = maxR * (1f - (1f - p).pow(2.2f))
            val a = (1f - p).pow(1.4f) * fuerza[i] * k
            val col = lerp(c1, c2, p)
            drawCircle(col.copy(alpha = .16f * a), r, centro, style = Stroke((26f * (1f - p) + 6f) * density))
            drawCircle(lerp(col, Color.White, .5f).copy(alpha = .75f * a), r, centro, style = Stroke((3.2f * (1f - p) + .8f) * density))
        }
        // destello de la tarola
        val ec = m.t - chas
        if (ec in 0f..0.25f) {
            val p = ec / .25f
            drawCircle(Color.White.copy(alpha = .45f * (1f - p) * k), min(w, h) * (.18f + .5f * p), centro, style = Stroke(1.6f * density))
            drawRect(Color.White.copy(alpha = .06f * (1f - p) * k))
        }
        // anillo de partículas con el espectro
        val base = min(w, h) * (.2f + .05f * m.golpe)
        val n = 96
        for (i in 0 until n) {
            val u = i / n.toFloat()
            val espejo = if (u < .5f) u * 2f else (1f - u) * 2f
            val b = m.espectro(espejo)
            val ang = u * 6.2832f + m.t * .15f
            val r = base * (1f + b * .7f + m.golpe * .25f)
            val col = lerp(lerp(c1, c2, espejo), Color.White, b * .5f)
            drawCircle(col.copy(alpha = ((.35f + .65f * b) * k).coerceAtMost(1f)), (1.2f + b * 2.6f) * density, Offset(centro.x + cos(ang) * r, centro.y + sin(ang) * r))
        }
    }
}

/** CONCIERTO: reflectores que barren, humo abajo y estrobos con cada golpe. */
private fun DrawScope.dibujarConcierto(m: Musica, c1: Color, c2: Color, k: Float) {
    val w = size.width; val h = size.height
    // humo del escenario
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, c1.copy(alpha = .10f * k), lerp(c1, c2, .5f).copy(alpha = (.22f + .2f * m.graves) * k)), h * .45f, h))
    val haces = 7
    for (i in 0 until haces) {
        val u = i / (haces - 1f)
        val x0 = w * (.08f + .84f * u)
        val bnd = m.espectro(abs(u - .5f) * 2f)
        val ang = sin(m.t * (.45f + .12f * i) + i * 1.7f) * .55f + (u - .5f) * .5f
        val largo = h * 1.25f
        val ancho = w * (.035f + .05f * bnd + .03f * m.golpe)
        val x1 = x0 + sin(ang) * largo; val y1 = cos(ang) * largo
        val col = if (i % 2 == 0) c1 else c2
        val a = ((.10f + .35f * bnd + .45f * m.golpe) * k).coerceAtMost(1f)
        val p = Path().apply {
            moveTo(x0 - ancho * .15f, -4f); lineTo(x0 + ancho * .15f, -4f)
            lineTo(x1 + ancho, y1); lineTo(x1 - ancho, y1); close()
        }
        drawPath(p, Brush.linearGradient(listOf(lerp(col, Color.White, .4f).copy(alpha = a), col.copy(alpha = a * .35f), Color.Transparent), Offset(x0, 0f), Offset(x1, y1)))
        // foco
        drawCircle(lerp(col, Color.White, .6f).copy(alpha = (.5f + .5f * m.golpe) * k), (3f + 4f * m.golpe) * density, Offset(x0, 2f * density))
    }
    // contraluces desde abajo con la voz
    for (lado in listOf(-1f, 1f)) {
        val x0 = if (lado < 0) 0f else w
        val ang = (.6f + .25f * sin(m.t * .7f + lado)) * -lado
        val largo = h * .9f
        val x1 = x0 + sin(ang) * largo; val y1 = h - cos(ang) * largo
        val a = ((.08f + .3f * m.medios) * k)
        drawLine(Brush.linearGradient(listOf(c2.copy(alpha = a), Color.Transparent), Offset(x0, h), Offset(x1, y1)), Offset(x0, h), Offset(x1, y1), w * .09f, StrokeCap.Round)
    }
    // estrobo: bombo (color) y tarola (blanco)
    if (m.golpe > .55f) drawRect(c1.copy(alpha = (m.golpe - .55f) * .35f * k))
    if (m.chasquido > .5f) drawRect(Color.White.copy(alpha = (m.chasquido - .5f) * .3f * k))
}

/** FIESTA DE CONFETI: explosiones de confeti y serpentinas con cada golpe, con los colores del ambiente. */
private class Confeti {
    private val n = 420
    private val x = FloatArray(n); private val y = FloatArray(n)
    private val vx = FloatArray(n); private val vy = FloatArray(n)
    private val giro = FloatArray(n); private val vg = FloatArray(n)
    private val vida = FloatArray(n); private val col = IntArray(n); private val forma = IntArray(n)
    private var siguiente = 0
    private var vistos = 0
    private var vistosChas = 0f
    private var antes = 0f
    private val azar = Random(5)

    private fun lanzar(cx: Float, cy: Float, cuantos: Int, fuerza: Float, colores: Int, lluvia: Boolean = false) {
        repeat(cuantos) {
            val i = siguiente % n; siguiente++
            if (lluvia) {
                // cae desde arriba, de todo el ancho
                x[i] = azar.nextFloat(); y[i] = -.05f - azar.nextFloat() * .1f
                vx[i] = (azar.nextFloat() - .5f) * .4f; vy[i] = azar.nextFloat() * .3f
            } else {
                val ang = (-90f + (azar.nextFloat() - .5f) * 100f) * PI.toFloat() / 180f
                val v = (.9f + azar.nextFloat() * .6f) * fuerza
                x[i] = cx; y[i] = cy
                vx[i] = cos(ang) * v; vy[i] = sin(ang) * v
            }
            giro[i] = azar.nextFloat() * 360f; vg[i] = (azar.nextFloat() - .5f) * 900f
            vida[i] = 2.6f + azar.nextFloat(); col[i] = azar.nextInt(colores); forma[i] = azar.nextInt(3)
        }
    }

    fun dibujar(d: DrawScope, m: Musica, c1: Color, c2: Color, k: Float, neon: List<Color>) = with(d) {
        val w = size.width; val h = size.height
        val dt = (m.t - antes).coerceIn(0f, .05f); antes = m.t
        val paleta = (neon + listOf(c1, c2, Color.White, Color(0xFFFFD34E))).take(7)
        drawRect(Brush.radialGradient(listOf(c1.copy(alpha = (.08f + .18f * m.golpe) * k), Color.Transparent), Offset(w / 2, h), max(w, h) * .8f))
        if (m.cuentaGolpes != vistos) {
            vistos = m.cuentaGolpes
            val cx = w * (.2f + .6f * azar.nextFloat())
            lanzar(cx / w, 1.05f, (18 + 30 * m.golpe * k).toInt(), 1.6f + .4f * m.golpe, paleta.size)
        }
        if (m.chasquido > .6f && m.t - vistosChas > .15f) {
            vistosChas = m.t
            lanzar(0f, 0f, (10 * k).toInt() + 5, 1f, paleta.size, lluvia = true)
        }
        val esc = min(w, h)
        for (i in 0 until n) {
            if (vida[i] <= 0f) continue
            vida[i] -= dt
            vy[i] += 1.15f * dt               // gravedad
            vx[i] *= (1f - .6f * dt); vy[i] *= (1f - .35f * dt)
            x[i] += vx[i] * dt * (h / w) * .55f; y[i] += vy[i] * dt * .55f
            giro[i] += vg[i] * dt
            if (y[i] > 1.2f) { vida[i] = 0f; continue }
            val px = x[i] * w; val py = y[i] * h
            val a = (vida[i].coerceAtMost(1f) * k).coerceIn(0f, 1f)
            val c = paleta[col[i] % paleta.size].copy(alpha = a)
            val s = esc * .016f
            rotate(giro[i], Offset(px, py)) {
                when (forma[i]) {
                    0 -> drawRect(c, Offset(px - s, py - s * .45f), Size(s * 2f, s * .9f))
                    1 -> drawCircle(c, s * .6f, Offset(px, py))
                    else -> drawLine(c, Offset(px - s * 1.6f, py), Offset(px + s * 1.6f, py), s * .45f, StrokeCap.Round)
                }
            }
        }
    }
}

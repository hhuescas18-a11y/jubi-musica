package com.vidayretiroconh.jubimusica.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.Canvas
import com.vidayretiroconh.jubimusica.data.AdnActual
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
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
    Efecto.ESTRELLAS -> "Estrellas"
    Efecto.LAVA -> "Lava"
    Efecto.CRISTAL -> "Cristal"
    Efecto.ECLIPSE -> "Eclipse"
    Efecto.BRUMA -> "Nebulosa"
    Efecto.ONDA -> "Onda de choque"
    Efecto.CONCIERTO -> "Concierto"
    Efecto.CONFETI -> "Fiesta de confeti"
    Efecto.FUEGO -> "Fuego"
    Efecto.CONSTELACIONES -> "Constelaciones"
    Efecto.GALAXIA -> "Galaxia"
    Efecto.VELAS -> "Velas"
}

fun fraseEfecto(e: Efecto) = when (e) {
    Efecto.NINGUNO -> "Solo tu letra, limpio y sin distracciones."
    Efecto.FUEGO -> "Una fogata que vive tu canción: cada golpe es una llamarada, el bajo le da cuerpo, la voz la levanta y los platillos sueltan chispas. En el rock arde violenta; en la balada, lenta y cálida."
    Efecto.SEDA -> "Cintas de satín: el golpe las sacude como látigo, el bajo les da peso, la voz las levanta y respiran con ella. En el rock son tiesas y truenan; en la balada, fluidas."
    Efecto.AGUA -> "Un lago de noche con luna: cada golpe cae como gota, el bajo levanta las olas, la voz enciende el reflejo de la luna y los platillos hacen brillar el agua. Tormenta solo en las canciones fuertes."
    Efecto.CONCIERTO -> "Primera fila de un concierto: los reflectores cambian de figura en cada golpe, se prenden más conforme sube la canción y el reflector del cantante se enciende con la voz."
    Efecto.ESTRELLAS -> "Viajas entre estrellas: cada golpe te da un salto de velocidad, la voz hace brillar todo y en el clímax entras al hiperespacio."
    Efecto.AURORA -> "Auroras boreales sobre montañas nevadas: cada golpe manda una ola de luz, la voz las levanta y en el clímax se abre una corona en el cielo."
    Efecto.ECLIPSE -> "Un eclipse total: cada golpe saca una llamarada del borde, la voz enciende el anillo y en el clímax aparece el anillo de diamante."
    Efecto.HALO -> "Un anillo de filamentos de luz: abajo escucha el bajo, a los lados la voz y arriba los platillos; el golpe los estira todos."
    Efecto.CRISTAL -> "Ecualizador de vidrio en espejo: graves al centro, agudos a las orillas, tapitas que caen con gravedad y reflejo en el piso."
    Efecto.ONDA -> "Cada golpe suelta una onda de choque de luz; el núcleo late con el bajo y se enciende con la voz."
    Efecto.CONSTELACIONES -> "Cada golpe enciende una estrella y la une con una línea a la anterior; cada seis, una constelación nueva."
    Efecto.GALAXIA -> "Una galaxia en espiral: cada golpe enciende el núcleo y manda una ola de luz por los brazos; la voz los ilumina."
    Efecto.VELAS -> "Velas encendidas: la llama brinca con cada golpe y sube con la voz; en el clímax suben farolitos al cielo."
    Efecto.LAVA, Efecto.BRUMA, Efecto.CONFETI -> "Este efecto se retiró."
}

/** Los efectos que usan la tarjeta gráfica (Android 13 en adelante). */
private fun fuenteDe(e: Efecto): String? = when (e) {
    Efecto.FUEGO -> Sombreadores.FUEGO
    Efecto.CONCIERTO -> Sombreadores.CONCIERTO
    Efecto.SEDA -> Sombreadores.SEDA
    Efecto.ESTRELLAS -> Sombreadores.ESTRELLAS
    Efecto.AGUA -> Sombreadores.AGUA
    Efecto.AURORA -> Sombreadores.AURORA
    Efecto.ECLIPSE -> Sombreadores.ECLIPSE
    Efecto.HALO -> Sombreadores.HALO
    Efecto.CRISTAL -> Sombreadores.CRISTAL
    Efecto.ONDA -> Sombreadores.ONDA
    Efecto.CONSTELACIONES -> Sombreadores.CONSTELACIONES
    Efecto.GALAXIA -> Sombreadores.GALAXIA
    Efecto.VELAS -> Sombreadores.VELAS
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
    private var promGraves = 0f
    private var ultimoGolpe = -10f
    private var faseDemo = 0f
    private val azar = Random(7)
    var aspecto = 1f

    // ── el "corazón" de cada canción: aprende su tempo y late a tiempo aunque un golpe no se detecte ──
    /** Pulsos por minuto que va aprendiendo de la canción (empieza en 100). */
    var bpm = 100f; private set
    /** Qué tan seguro está del tempo (0 = no hay ritmo claro, 1 = ritmo muy marcado). */
    var confianza = 0f; private set
    /** Dónde va dentro del pulso: 0 justo en el golpe, 1 justo antes del siguiente. */
    var fase = 0f; private set
    /** Cuántos pulsos van (para cambiar algo cada 1, 2 o 4 tiempos: un compás). */
    var pulsos = 0; private set
    /** Latido: 1 en cada golpe (detectado o esperado por el tempo) y se apaga antes del siguiente. */
    var latido = 0f; private set
    /** Reloj MUSICAL: corre lento en canciones tranquilas y rápido en las movidas. Úsalo para mover todo. */
    var tm = 0f; private set
    /** Energía de los últimos segundos (0 = balada suave, 1 = canción a todo). */
    var euforia = 0f; private set
    /** Graves, medios y agudos con subida instantánea y bajada suave (no tiemblan). */
    var gS = 0f; var mS = 0f; var aS = 0f
    /** Brillo del sonido: 0 = canción con mucho bajo, 1 = canción brillante (agudos). */
    var brillo = .5f; private set
    /** Coro: positivo cuando la canción está más fuerte que su promedio de los últimos ~30 s (estrofa = negativo). */
    var realce = 0f; private set
    private var euforiaLarga = 0f
    /** Cuánto "has viajado": avanza más rápido con la energía y en cada latido (para el viaje entre estrellas). */
    var viaje = 0f; private set
    /** Va de 0 a 1 y de regreso cada compás (4 pulsos), suave: sirve para alternar colores con la canción. */
    var vaiven = 0f; private set
    private val intervalos = FloatArray(12); private var nIntervalos = 0; private var iIntervalo = 0

    // ── lo que ven TODOS los efectos (igual en todos): golpe, bajo, voz, platillos e intensidad ──
    // Si la canción ya tiene su ADN, salen de ahí (exactos, sin retraso); si no, de lo que se oye en vivo.
    var uGolpe = 0f; private set
    var uFase = 9f; private set
    var uPulso = 0f; private set
    var uBajo = 0f; private set
    var uVoz = 0f; private set
    var uPlatillos = 0f; private set
    var uIntensidad = 0f; private set
    // la personalidad de la canción (ADN)
    var caracter = .5f; private set
    var bailable = .3f; private set
    var semillaAdn = 0f; private set
    var avance = 0f; private set
    var climax = 0f; private set
    var silencio = 0f; private set
    var clima = 0f; private set
    var fuerzaAhora = .5f; private set
    /** Las últimas 4 ondas (para «Onda de choque»): momento en que nacieron (reloj t), fuerza, lado y nada. */
    val ondas = Array(4) { floatArrayOf(-99f, 0f, 0f, 0f) }
    /**
     * Impacto: la música regresa de golpe (después de un silencio, un corte o un «drop») o entra un momento
     * mucho más fuerte. Vale 1 en ese instante y se apaga en ~1 s: todos los efectos lo sienten a la vez.
     */
    var impacto = 0f; private set
    private var promCorto = 0f; private var promLargo = 0f; private var ultimoImpacto = -10f
    private var ultimoIndiceAdn = Int.MIN_VALUE
    private var ultimaCuentaVivo = 0
    private var platVivo = 0f

    private fun nuevaOnda(fuerza: Float, lado: Float) {
        for (i in 3 downTo 1) ondas[i] = ondas[i - 1]
        ondas[0] = floatArrayOf(t, fuerza.coerceIn(0f, 1f), lado, 0f)
    }

    /** Llena los valores que ven los efectos: del ADN si la canción lo tiene; si no, de lo que se oye. */
    private fun mezclarAdn(dt: Float, real: Boolean) {
        val adn = if (real) AdnActual.adn else null
        val pos = if (adn != null) runCatching { AdnActual.posicion() }.getOrDefault(-1L) else -1L
        if (adn != null && pos >= 0) {
            val ts = pos / 1000f
            val ig = adn.indiceGolpe(ts)
            if (ig >= 0) {
                val edad = ts - adn.golpesT[ig]
                uGolpe = (adn.golpesV[ig].coerceAtMost(1f) * exp(-edad * 7f)).coerceIn(0f, 1f); uFase = edad
            } else { uGolpe = 0f; uFase = 9f }
            if (ig != ultimoIndiceAdn) {
                if (ig > ultimoIndiceAdn && ig >= 0 && ultimoIndiceAdn != Int.MIN_VALUE && adn.golpesV[ig] > .12f)
                    nuevaOnda(adn.golpesV[ig] * 1.2f, if (adn.baile > .45f) (if (ig % 2 == 0) adn.baile else -adn.baile) else 0f)
                ultimoIndiceAdn = ig
            }
            uPulso = max(0, ig) + min(uFase * 2f, .99f)
            val ip = adn.indiceGolpe(ts, adn.platT)
            uPlatillos = if (ip >= 0) (adn.platV[ip].coerceAtMost(1f) * exp(-(ts - adn.platT[ip]) * 9f)) else 0f
            uBajo = adn.pista(adn.bajo, ts)
            uIntensidad = adn.pista(adn.intensidad, ts)
            uVoz = if (adn.voz != null) adn.pista(adn.voz, ts) else mS.coerceIn(0f, 1f) * .8f
            caracter = adn.fuerza; bailable = adn.baile; semillaAdn = adn.semilla
            avance = (ts / max(1f, adn.dur)).coerceIn(0f, 1f)
            climax = (1f - (abs(ts - adn.climax) - 5f) / 2f).coerceIn(0f, 1f)
            silencio = adn.pista(adn.silencio, ts)
            val mom = adn.pista(adn.momento, ts)
            fuerzaAhora = (adn.fuerza + (mom - .5f) * .5f).coerceIn(0f, 1f)
            // el clima se carga 1.5 s ANTES de que la canción suba (anticipa el coro)
            val meta = adn.pista(adn.alto, ts + 1.5f) * (.35f + .65f * adn.fuerza)
            clima += (meta - clima) * min(1f, dt * 1.2f)
        } else {
            // sin ADN todavía: lo que se oye en vivo
            uGolpe = latido; uFase = fase * 60f / bpm.coerceIn(55f, 190f); uPulso = pulsos + fase
            if (cuentaGolpes != ultimaCuentaVivo) { if (golpe > .12f) nuevaOnda(golpe, 0f); ultimaCuentaVivo = cuentaGolpes }
            uBajo = gS; uIntensidad = max(nivel, euforia).coerceIn(0f, 1f)
            platVivo = max(platVivo * exp(-dt * 9f), chasquido * .7f + aS * .3f)
            uPlatillos = platVivo.coerceIn(0f, 1f)
            uVoz = mS.coerceIn(0f, 1f) * .8f
            caracter = .5f; bailable = (confianza * .55f).coerceIn(0f, 1f); semillaAdn = 0f; avance = 0f; climax = 0f
            silencio = if (real && nivel < .02f) min(1f, silencio + dt * 2f) else max(0f, silencio - dt * 4f)
            fuerzaAhora = .4f + .3f * euforia
            clima += (max(realce, 0f) - clima) * min(1f, dt * 1.2f)
        }
    }
    private var ultimoReal = -10f

    private fun aprenderTempo(ahora: Float) {
        var d = ahora - ultimoReal
        ultimoReal = ahora
        if (d <= 0f || d > 2.5f) return
        while (d < .32f) d *= 2f          // golpes muy seguidos: se cuenta el pulso, no cada nota
        while (d > 1.05f) d /= 2f
        // golpe perdido (2 o 3 tiempos) o contratiempo (medio tiempo): se acomoda al tempo que ya se conoce
        if (confianza > .3f) {
            val p = 60f / bpm
            val r = kotlin.math.round(d / p)
            if (r >= 2f && abs(d / r - p) / p < .15f) d /= r
            else if (abs(d * 2f - p) / p < .15f) d *= 2f
        }
        intervalos[iIntervalo] = d; iIntervalo = (iIntervalo + 1) % intervalos.size
        if (nIntervalos < intervalos.size) nIntervalos++
        if (nIntervalos < 3) return
        val v = intervalos.copyOf(nIntervalos).sorted()
        val mediana = v[nIntervalos / 2]
        var desv = 0f
        for (x in v) desv += abs(x - mediana)
        desv /= nIntervalos
        val nuevo = 60f / mediana
        bpm = if (confianza < .2f) nuevo else bpm * .8f + nuevo * .2f
        confianza = (1f - desv / mediana * 4f).coerceIn(0f, 1f)
        // ajustar la fase: si el golpe llegó cerca de donde se esperaba, se jala suave; si no, se reinicia
        val cerca = min(fase, 1f - fase)
        fase = if (cerca < .3f) (if (fase > .5f) fase + (1f - fase) * .6f else fase * .4f) % 1f else 0f
    }

    private fun latir(dt: Float, real: Boolean) {
        val periodo = 60f / bpm.coerceIn(55f, 190f)
        fase += dt / periodo
        if (fase >= 1f) { fase -= 1f; pulsos++ }
        // sin golpes en 4 s: la canción no tiene ritmo marcado (balada, intro)
        if (t - ultimoReal > 4f) confianza = max(0f, confianza - dt * .5f)
        val esperado = exp(-fase * 7f) * confianza * (.45f + .55f * euforia)
        latido = max(golpe, esperado).coerceIn(0f, 1f)
        val e = nivel.coerceIn(0f, 1f)
        euforia += (e - euforia) * min(1f, dt * (if (e > euforia) .9f else .35f))
        fun seguir(actual: Float, nuevo: Float) = if (nuevo > actual) actual + (nuevo - actual) * min(1f, dt * 30f) else actual + (nuevo - actual) * min(1f, dt * 4f)
        gS = seguir(gS, graves); mS = seguir(mS, medios); aS = seguir(aS, agudos)
        brillo += ((agudos + .02f) / (graves + agudos + .04f) - brillo) * min(1f, dt * .5f)
        // el reloj musical: tranquilo = lento, movido = rápido (pero nunca se congela)
        val ritmo = (bpm / 110f).coerceIn(.6f, 1.6f)
        val vel = if (real) (.22f + 1.25f * euforia + .5f * latido) * (.55f + .45f * ritmo * (.4f + .6f * confianza)) else .18f
        tm += dt * vel
        euforiaLarga += (e - euforiaLarga) * min(1f, dt * .04f)
        realce = if (real) ((euforia - euforiaLarga) * 4f).coerceIn(-1f, 1f) else realce * (1f - min(1f, dt))
        viaje += dt * (if (real) .05f + .25f * euforia + .9f * latido else .03f)
        val meta = if (confianza > .25f) ((pulsos / 4) % 2).toFloat() else (.5f + .5f * sin(tm * .2f))
        vaiven += (meta - vaiven) * min(1f, dt * 2.2f)
    }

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
        latir(dt, real || demo)
        mezclarAdn(dt, real)
        vivirMomentos(dt, real)
    }

    /** Más vida en los momentos fuertes: regresos después de un silencio, drops, y picos de bajo o de voz. */
    private fun vivirMomentos(dt: Float, real: Boolean) {
        val e = uIntensidad
        promCorto += (e - promCorto) * min(1f, dt * 9f)      // lo de este instante (~0.1 s)
        promLargo += (e - promLargo) * min(1f, dt * .7f)     // lo de hace un momento (~1.5 s)
        if (real) {
            val salto = promCorto - promLargo
            // de casi nada a fuerte: regreso después de un silencio o un corte (el momento que más se siente)
            val regreso = promLargo < .22f && promCorto > .5f
            if ((salto > .26f || regreso) && t - ultimoImpacto > 1.1f) {
                impacto = (salto * 2.2f + if (regreso) .45f else .2f).coerceIn(.45f, 1f)
                ultimoImpacto = t
                nuevaOnda(impacto, 0f)
                golpe = max(golpe, impacto); chasquido = max(chasquido, impacto * .6f)
            }
        }
        impacto *= exp(-dt * 2.4f)
        // los picos de bajo y de voz se marcan más (lo suave queda suave, lo fuerte se nota de verdad)
        fun picos(x: Float) = (x * (.82f + .5f * x)).coerceIn(0f, 1f)
        uBajo = picos(uBajo); uVoz = picos(uVoz)
        if (impacto > .01f) {
            uGolpe = max(uGolpe, impacto * .95f)
            uPlatillos = max(uPlatillos, impacto * .7f)
            uIntensidad = min(1f, uIntensidad + impacto * .35f)
            uBajo = max(uBajo, impacto * .8f)
        }
    }

    private fun nuevoGolpe(fuerza: Float) {
        aprenderTempo(t)
        ultimoGolpe = t
        cuentaGolpes++
        golpe = max(golpe, fuerza)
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
fun FondoMusical(a: Ajustes, sonando: Boolean, modifier: Modifier, semilla: Int = 0) =
    FondoMusical(a.efecto, sonando, modifier, a.intensidadEfecto, a.colorEfecto, semilla = semilla, calidad = a.calidadEfecto)

/**
 * Fondo que reacciona a la música real (lee el sonido del reproductor, sin micrófono).
 * Cuando la música está en pausa, el efecto sigue respirando muy lento.
 */
@Composable
fun FondoMusical(
    efectoGuardado: Efecto, sonando: Boolean, modifier: Modifier,
    intensidad: Float = .7f, modoColor: ColorEfecto = ColorEfecto.ACENTO, demo: Boolean = false,
    semilla: Int = 0,   // cada canción mueve un poco el segundo color: ninguna se ve igual a otra
    calidad: Int = 0,   // 0 automática (según la gama del celular) · 1 máxima · 2 cuida la batería
) {
    val efecto = when (efectoGuardado) { Efecto.LAVA -> Efecto.ONDA; Efecto.BRUMA -> Efecto.CONCIERTO; Efecto.CONFETI -> Efecto.CONCIERTO; else -> efectoGuardado }
    if (efecto == Efecto.NINGUNO) return
    val m = remember { Musica() }
    var cuadro by remember { mutableIntStateOf(0) }
    val suena by rememberUpdatedState(sonando)
    val esDemo = demo || ModoCaptura.activo
    // «Máxima»: en pantallas de 120 Hz se pinta a 120 cuadros (lo más fluido); si no, a 60 (cuida batería, igual de suave)
    val cada by rememberUpdatedState(if (calidad == 1) 7_000_000L else 15_500_000L)
    LaunchedEffect(esDemo) {
        var antes = 0L
        var ultimoDibujo = 0L
        // en pausa el efecto se congela (frena suave en ~0.3 s) y revive al darle play
        var vida = if (suena || esDemo) 1f else 0f
        while (true) {
            if (!esDemo && !suena && vida <= .01f) {
                // congelado: no gasta nada mientras está en pausa; espera al play
                androidx.compose.runtime.snapshotFlow { suena }.first { it }
                antes = 0L
            }
            withFrameNanos { ahora ->
                val dt = if (antes == 0L) .016f else ((ahora - antes) / 1e9f).coerceIn(0f, .05f)
                antes = ahora
                vida = if (suena || esDemo) min(1f, vida + dt * 5f) else max(0f, vida - dt * 3.5f)
                val d = dt * vida
                m.avanzar(d, suena || (vida > .01f && !esDemo), esDemo)
                if (ahora - ultimoDibujo >= cada) { ultimoDibujo = ahora; cuadro++ }
            }
        }
    }
    val fuente = fuenteDe(efecto)
    val sombreador = remember(efecto) {
        if (fuente != null && Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(fuente) }.getOrNull() else null
    }
    val estrellas = remember(efecto) { if (efecto == Efecto.ESTRELLAS) Estrellas() else null }
    val ondas = remember(efecto) { if (efecto == Efecto.ONDA) Ondas() else null }
    val agua = remember(efecto) { if (efecto == Efecto.AGUA) Agua() else null }
    val concierto = remember(efecto) { if (efecto == Efecto.CONCIERTO) Concierto() else null }
    val gotas = remember(efecto) { if (efecto == Efecto.AGUA) GotasLago() else null }
    val barras = remember(efecto) { if (efecto == Efecto.CRISTAL) BarrasCristal() else null }
    val picos = remember(efecto) { FloatArray(33) }
    val acento = Jc.Oro
    val k = intensidad.coerceIn(.05f, 1f)
    // la resolución según la gama del celular: en uno de gama alta/ultra (como el S26 Ultra) se pinta completo, nítido
    // y sin cuadritos; en los más sencillos se pinta más chico y se amplía suave para cuidar batería y que no se trabe.
    // Si el celular se calienta o está en ahorro de batería, baja un escalón solito.
    val ctxEf = androidx.compose.ui.platform.LocalContext.current
    var escalon by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { escalon = GamaCelular.escalonExtra(ctxEf); kotlinx.coroutines.delay(10_000) } }
    val escala = remember(efecto, calidad, escalon) { GamaCelular.escala(ctxEf, efecto, calidad, escalon) }
    val usaGrafica = sombreador != null && Build.VERSION.SDK_INT >= 33 && !ModoCaptura.activo && escala < .999f
    val modCanvas = if (usaGrafica) Modifier.fillMaxSize(escala).graphicsLayer {
        scaleX = 1f / escala; scaleY = 1f / escala
        transformOrigin = TransformOrigin(0f, 0f)
        compositingStrategy = CompositingStrategy.Offscreen
    } else Modifier.fillMaxSize()

    Box(modifier) {
        Canvas(modCanvas) {
            if (cuadro < 0) return@Canvas // leerlo hace que se redibuje en cada cuadro
            m.aspecto = size.width / max(1f, size.height)
            val (c1, c2base) = coloresDe(modoColor, acento, m.t)
            val c2 = if (semilla == 0) c2base else girarTono(c2base, ((semilla % 50 + 50) % 50 - 25).toFloat())
            // la tarjeta gráfica solo puede usarse si la pantalla se dibuja con aceleración (siempre en el celular)
            val conGrafica = drawContext.canvas.nativeCanvas.isHardwareAccelerated || ModoCaptura.activo
            if (sombreador != null && Build.VERSION.SDK_INT >= 33 && conGrafica) {
                // lo que cada efecto le manda aparte a la tarjeta gráfica
                concierto?.let { co ->
                    co.mover(m)
                    runCatching { sombreador.setFloatUniform("angA", co.angulo(0), co.angulo(1), co.angulo(2), co.angulo(3)) }
                    runCatching { sombreador.setFloatUniform("angB", co.angulo(4), co.angulo(5), co.angulo(6), 0f) }
                }
                gotas?.let { g ->
                    g.avanzar(m)
                    for (i in 0 until 6) runCatching { sombreador.setFloatUniform("g$i", g.x[i], g.z[i], g.nace[i], g.fuerza[i]) }
                }
                if (efecto == Efecto.ONDA) for (i in 0 until 4) runCatching { sombreador.setFloatUniform("o$i", m.ondas[i][0], m.ondas[i][1], m.ondas[i][2], m.ondas[i][3]) }
                barras?.let { b ->
                    b.avanzar(m)
                    for (i in 0 until 4) {
                        runCatching { sombreador.setFloatUniform("b$i", b.v[i * 4], b.v[i * 4 + 1], b.v[i * 4 + 2], b.v[i * 4 + 3]) }
                        runCatching { sombreador.setFloatUniform("p$i", b.p[i * 4], b.p[i * 4 + 1], b.p[i * 4 + 2], b.p[i * 4 + 3]) }
                    }
                }
                if (!dibujarSombreador(sombreador, m, c1, c2, k)) dibujarAuraSimple(m, c1, c2, k)
            } else when (efecto) {
                Efecto.AGUA -> agua?.dibujar(this, m, c1, c2, k)
                Efecto.FUEGO, Efecto.VELAS -> dibujarAuraSimple(m, Color(0xFFFF6A1A), c1, k)
                Efecto.SEDA -> dibujarSeda(m, c1, c2, k)
                Efecto.HALO -> dibujarHalo(m, c1, c2, k)
                Efecto.ESTRELLAS, Efecto.CONSTELACIONES, Efecto.GALAXIA -> estrellas?.dibujar(this, m, c1, c2, k) ?: dibujarAuraSimple(m, c1, c2, k)
                Efecto.CRISTAL -> dibujarCristal(m, c1, c2, k, picos)
                Efecto.ONDA -> ondas?.dibujar(this, m, c1, c2, k)
                Efecto.CONCIERTO -> concierto?.dibujar(this, m, c1, c2, k)
                else -> dibujarAuraSimple(m, c1, c2, k) // celulares con Android 12 o menos
            }
        }
    }
}

/**
 * La gama del celular decide qué tan fino se pinta cada efecto:
 * ultra = resolución completa · alta = 85 % · media = 70 % · básica = 55 % (se amplía suave, sin cuadritos).
 */
object GamaCelular {
    enum class Gama(val nombre: String, val escala: Float) { BASICA("básica", .55f), MEDIA("media", .7f), ALTA("alta", .85f), ULTRA("ultra", 1f) }
    @Volatile private var cache: Gama? = null

    fun de(ctx: android.content.Context): Gama = cache ?: run {
        val am = ctx.getSystemService(android.app.ActivityManager::class.java)
        val mi = android.app.ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
        val gb = mi.totalMem / 1_000_000_000.0
        val clase = if (Build.VERSION.SDK_INT >= 31) Build.VERSION.MEDIA_PERFORMANCE_CLASS else 0
        val nucleos = Runtime.getRuntime().availableProcessors()
        val g = when {
            am?.isLowRamDevice == true || gb < 3.6 || nucleos <= 4 -> Gama.BASICA
            gb < 5.6 -> Gama.MEDIA
            gb >= 9.5 && Build.VERSION.SDK_INT >= 34 || clase >= 34 -> Gama.ULTRA
            else -> Gama.ALTA
        }
        cache = g; g
    }

    /** 1 escalón abajo si el celular está en ahorro de batería o calentándose; 2 si ya está muy caliente. */
    fun escalonExtra(ctx: android.content.Context): Int = runCatching {
        val pm = ctx.getSystemService(android.os.PowerManager::class.java) ?: return 0
        val calor = pm.currentThermalStatus
        when {
            calor >= android.os.PowerManager.THERMAL_STATUS_SEVERE -> 2
            calor >= android.os.PowerManager.THERMAL_STATUS_MODERATE || pm.isPowerSaveMode -> 1
            else -> 0
        }
    }.getOrDefault(0)

    fun escala(ctx: android.content.Context, e: Efecto, calidad: Int, escalon: Int): Float {
        val base = when (calidad) {
            1 -> 1f
            2 -> .55f
            else -> Gama.entries[(de(ctx).ordinal - escalon).coerceAtLeast(0)].escala
        }
        // las líneas finas (Cristal, Constelaciones, Halo) nunca bajan de 3/4
        return if (e == Efecto.CRISTAL || e == Efecto.CONSTELACIONES || e == Efecto.HALO) max(base, .75f) else base
    }
}

private fun DrawScope.dibujarSombreador(s: RuntimeShader, m: Musica, c1: Color, c2: Color, k: Float): Boolean {
    if (Build.VERSION.SDK_INT < 33) return false
    fun f(n: String, vararg v: Float) = runCatching { s.setFloatUniform(n, v) }
    f("res", size.width, size.height)
    f("t", m.tm)
    f("inten", k)
    f("c1", c1.red, c1.green, c1.blue)
    f("c2", c2.red, c2.green, c2.blue)
    // los 4 sonidos que se ven igual en todos los efectos (del ADN si la canción ya lo tiene; si no, de lo que se oye)
    f("graves", m.uBajo); f("medios", m.mS); f("agudos", m.uPlatillos)
    f("energia", m.uIntensidad); f("golpe", m.uGolpe); f("voz", m.uVoz)
    f("treal", m.t); f("fase", m.uFase); f("realce", m.realce); f("vaiven", m.vaiven); f("viaje", m.viaje); f("chasquido", m.chasquido)
    // la personalidad de la canción
    f("caracter", m.caracter); f("baile", m.bailable); f("semilla", m.semillaAdn); f("avance", m.avance); f("climax", m.climax)
    f("pulso", m.uPulso); f("coro", m.clima); f("fuerza", m.fuerzaAhora); f("silencio", m.silencio); f("clima", m.clima); f("linea", -100f)
    return runCatching { drawRect(ShaderBrush(s)) }.isSuccess
}

/** Las 16 barras de Cristal: suben al instante y bajan con gravedad; las tapitas esperan y caen. */
private class BarrasCristal {
    val v = FloatArray(16); val p = FloatArray(16)
    private val espera = FloatArray(16); private val vel = FloatArray(16)
    private var antes = -1f
    fun avanzar(m: Musica) {
        val dt = if (antes < 0f) .016f else (m.t - antes).coerceIn(0f, .05f)
        antes = m.t
        for (i in 0 until 16) {
            val x = m.espectro(i / 15f) * (.75f + .35f * m.uIntensidad)
            v[i] = if (x > v[i]) x else max(x, v[i] - 1.6f * dt)
            if (v[i] > p[i]) { p[i] = v[i]; espera[i] = .3f; vel[i] = 0f }
            else { espera[i] -= dt; if (espera[i] <= 0f) { vel[i] += 2.5f * dt; p[i] = max(v[i], p[i] - vel[i] * dt) } }
        }
    }
}

// ───────────────────────── efectos dibujados a mano ─────────────────────────

/** SEDA: 40 hilos que ondulan al paso de la canción; cada golpe abre una ola desde el centro y cada compás cambia el color. */
private fun DrawScope.dibujarSeda(m: Musica, c1: Color, c2: Color, k: Float) {
    val w = size.width; val h = size.height
    val n = 40
    val puntos = 72
    val tm = m.tm
    val lat = m.latido
    drawRect(Brush.radialGradient(listOf(c1.copy(alpha = ((.10f + .16f * m.gS + .14f * lat) * k).coerceAtMost(1f)), Color.Transparent), Offset(w / 2, h / 2), max(w, h) * (.55f + .1f * lat)))
    // la ola del golpe: sale del centro hacia los lados
    val frente = m.fase * 1.4f
    for (hilo in 0 until n) {
        val f = hilo / (n - 1f)
        val lado = (f - .5f) * 2f
        val p = Path()
        for (j in 0..puntos) {
            val u = j / puntos.toFloat()
            val dc = abs(u - .5f) * 2f
            val campana = exp(-((u - .5f) * 2.4f).pow(2))
            val banda = m.espectro(dc) * .6f + m.gS * .25f + m.mS * .15f
            val amp = h * (.035f + .17f * banda) * (.55f + .65f * m.euforia) * (.35f + .65f * campana) * (1f + .4f * lat)
            val ola = exp(-((dc - frente) * 4.5f).pow(2)) * lat * h * .07f * (.4f + .6f * campana)
            val y = h * .5f + lado * h * (.10f + .05f * lat) +
                sin(u * 6.283f + tm * 1.1f + f * 2.2f) * amp * .5f +
                sin(u * 14.4f - tm * 1.7f + f * 1.3f) * amp * .22f * (.5f + m.mS) +
                sin(u * 31f + tm * 3.2f + f * 4f) * amp * .05f * (.3f + m.aS) +
                ola * lado
            if (j == 0) p.moveTo(0f, y) else p.lineTo(u * w, y)
        }
        val base = lerp(lerp(c1, c2, f), lerp(c2, c1, f), m.vaiven)
        val brillante = hilo % 6 == 3
        val col = if (brillante) lerp(base, Color.White, m.chasquido * .7f) else base
        val alfa = ((.26f + .30f * m.euforia + .28f * lat) * k).coerceIn(0f, 1f)
        val pincel = Brush.horizontalGradient(listOf(Color.Transparent, col.copy(alpha = alfa), lerp(col, Color.White, .35f).copy(alpha = (alfa * 1.3f).coerceAtMost(1f)), col.copy(alpha = alfa), Color.Transparent))
        if (brillante) drawPath(p, Brush.horizontalGradient(listOf(Color.Transparent, col.copy(alpha = alfa * (.4f + .4f * lat)), Color.Transparent)), style = Stroke((8f + 6f * lat) * density, cap = StrokeCap.Round))
        drawPath(p, pincel, style = Stroke((if (brillante) 1.9f else 1.1f) * density, cap = StrokeCap.Round))
    }
}

/** HALO: anillo de filamentos de luz con todo el espectro, en espejo; late con el bajo. */
private fun DrawScope.dibujarHalo(m: Musica, c1: Color, c2: Color, k: Float) {
    val w = size.width; val h = size.height
    val centro = Offset(w / 2, h / 2)
    val base = min(w, h) * .21f * (1f + m.latido * .09f)
    drawCircle(Brush.radialGradient(listOf(c1.copy(alpha = (.22f + m.graves * .3f) * k), c2.copy(alpha = .06f * k), Color.Transparent), centro, base * 2.6f), base * 2.6f, centro)
    val n = 120
    for (pase in 0..1) {
        for (i in 0 until n) {
            val u = i / n.toFloat()
            val espejo = if (u < .5f) u * 2f else (1f - u) * 2f
            val b = m.espectro(espejo)
            val ang = u * 2f * PI.toFloat() + m.tm * .12f - PI.toFloat() / 2f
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
        val ang = i / 60f * 2f * PI.toFloat() - m.tm * .3f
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

/** POLVO DE ESTRELLAS: 420 estrellas en 3D; cada golpe te empuja y los golpes fuertes te lanzan a la velocidad de la luz. */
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
    private var vel = .08f
    private var destello = 0f
    private var vistos = 0

    fun dibujar(d: DrawScope, m: Musica, c1: Color, c2: Color, k: Float) = with(d) {
        val w = size.width; val h = size.height
        val dt = (m.t - antes).coerceIn(0f, .05f); antes = m.t
        if (m.cuentaGolpes != vistos) { vistos = m.cuentaGolpes; if (m.golpe > .75f) destello = 1f }
        destello *= exp(-dt * 4f)
        // velocidad: crucero según la energía, empujón en cada latido, salto en los golpes fuertes
        val meta = .04f + m.euforia * .18f + m.latido * .45f * (.4f + .6f * m.confianza) + destello * .9f
        vel += (meta - vel) * min(1f, dt * (if (meta > vel) 14f else 3f))
        val centro = Offset(w / 2, h / 2)
        val ca = lerp(c1, c2, m.vaiven); val cb = lerp(c2, c1, m.vaiven)
        drawCircle(Brush.radialGradient(listOf(ca.copy(alpha = ((.10f + m.gS * .2f + m.latido * .16f + destello * .25f) * k).coerceAtMost(1f)), Color.Transparent), centro, max(w, h) * .5f), max(w, h) * .5f, centro)
        val esc = max(w, h) * .42f
        val giro = sin(m.tm * .12f) * .18f
        val cg = cos(giro); val sg = sin(giro)
        val estela = (.03f + vel * .55f).coerceAtMost(.5f)
        for (i in 0 until n) {
            z[i] -= vel * dt
            if (z[i] < .03f) { nueva(i, 1f) }
            val rx = x[i] * cg - y[i] * sg; val ry = x[i] * sg + y[i] * cg
            val px = centro.x + rx / z[i] * esc
            val py = centro.y + ry / z[i] * esc
            if (px < -20 || px > w + 20 || py < -20 || py > h + 20) { nueva(i, 1f); continue }
            val zAntes = (z[i] + estela * .12f).coerceAtMost(1f)
            val qx = centro.x + rx / zAntes * esc
            val qy = centro.y + ry / zAntes * esc
            val cerca = (1f - z[i]).pow(1.1f).coerceAtLeast(.18f)
            val titila = .72f + .28f * sin(m.t * 9f + i) * (.3f + m.aS * 1.4f)
            val chispa = if (m.chasquido > .4f && (i + m.pulsos) % 9 == 0) m.chasquido * .8f else 0f
            val col = when {
                tono[i] < .45f -> lerp(ca, Color.White, .4f + chispa)
                tono[i] < .8f -> lerp(cb, Color.White, .3f + chispa)
                else -> Color.White
            }.copy(alpha = ((cerca * titila + chispa) * k).coerceIn(0f, 1f))
            drawLine(
                Brush.linearGradient(listOf(col.copy(alpha = 0f), col), Offset(qx, qy), Offset(px, py)),
                Offset(qx, qy), Offset(px, py), (.6f + cerca * 2.3f + chispa * 2f) * density, StrokeCap.Round,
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
        drawCircle(Brush.radialGradient(listOf(c1.copy(alpha = ((.10f + .30f * m.latido) * k).coerceAtMost(1f)), c2.copy(alpha = .05f * k), Color.Transparent), centro, maxR), maxR, centro)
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
            val ang = u * 6.2832f + m.tm * .22f
            val r = base * (1f + b * .7f + m.golpe * .25f)
            val col = lerp(lerp(c1, c2, espejo), Color.White, b * .5f)
            drawCircle(col.copy(alpha = ((.35f + .65f * b) * k).coerceAtMost(1f)), (1.2f + b * 2.6f) * density, Offset(centro.x + cos(ang) * r, centro.y + sin(ang) * r))
        }
    }
}

/**
 * CONCIERTO: reflectores que cambian de posición EN CADA GOLPE (como los de un show programado),
 * público que brinca al ritmo, humo abajo y estrobos. En baladas los reflectores barren lento.
 */
private class Concierto {
    private val haces = 7
    private val ang = FloatArray(haces) { (it - 3) * .12f }
    private val objetivo = FloatArray(haces)
    private var vistos = -1
    private var antes = 0f
    private val azar = Random(3)
    private val personas = 22
    private val px = FloatArray(personas) { (it + Random(it).nextFloat() * .6f) / personas }
    private val tamano = FloatArray(personas) { .8f + Random(it * 7).nextFloat() * .45f }
    private val manos = IntArray(personas) { Random(it * 13).nextInt(4) }

    /** Cada golpe, una figura nueva: abanico, todos a un lado, cruzados, en V, o al azar. */
    private fun figura(pulso: Int, rapida: Boolean) {
        // en canciones muy rápidas cambia cada 2 golpes (si no, marea); en las demás, en CADA golpe
        val f = (if (rapida) pulso / 2 else pulso) % 5
        val lado = if ((pulso / 4) % 2 == 0) 1f else -1f
        for (i in 0 until haces) {
            val u = i / (haces - 1f) - .5f
            objetivo[i] = when (f) {
                0 -> u * 1.1f
                1 -> lado * .45f + u * .15f
                2 -> -u * 1.2f
                3 -> abs(u) * lado * 1.4f - .2f * lado
                else -> (azar.nextFloat() - .5f) * 1.1f
            }
        }
    }

    /** Mueve los reflectores (en cada golpe, una figura nueva). Lo usa también la versión de la tarjeta gráfica. */
    fun mover(m: Musica) {
        val dt = (m.t - antes).coerceIn(0f, .05f); antes = m.t
        val conRitmo = m.confianza > .3f
        if (conRitmo && m.pulsos != vistos) { vistos = m.pulsos; figura(m.pulsos, m.bpm > 140f) }
        val rapidez = 2.5f + 7f * m.euforia + (m.bpm - 90f).coerceAtLeast(0f) * .04f
        for (i in 0 until haces) {
            val meta = if (conRitmo) objetivo[i] else sin(m.tm * (.35f + .08f * i) + i * 1.7f) * .55f + (i / (haces - 1f) - .5f) * .5f
            ang[i] += (meta - ang[i]) * min(1f, dt * rapidez)
        }
    }
    fun angulo(i: Int) = ang[i]

    fun dibujar(d: DrawScope, m: Musica, c1: Color, c2: Color, k: Float) = with(d) {
        val w = size.width; val h = size.height
        mover(m)
        val cA = lerp(c1, c2, m.vaiven); val cB = lerp(c2, c1, m.vaiven)
        // humo del escenario
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, cA.copy(alpha = .10f * k), lerp(cA, cB, .5f).copy(alpha = ((.20f + .22f * m.gS + .10f * m.latido) * k).coerceAtMost(1f))), h * .42f, h))
        for (i in 0 until haces) {
            val u = i / (haces - 1f)
            val x0 = w * (.08f + .84f * u)
            val bnd = m.espectro(abs(u - .5f) * 2f)
            val largo = h * 1.25f
            val ancho = w * (.03f + .045f * bnd + .035f * m.latido)
            val x1 = x0 + sin(ang[i]) * largo; val y1 = cos(ang[i]) * largo
            val col = if (i % 2 == 0) cA else cB
            val a = ((.10f + .30f * bnd + .45f * m.latido) * k).coerceAtMost(1f)
            val p = Path().apply {
                moveTo(x0 - ancho * .15f, -4f); lineTo(x0 + ancho * .15f, -4f)
                lineTo(x1 + ancho, y1); lineTo(x1 - ancho, y1); close()
            }
            drawPath(p, Brush.linearGradient(listOf(lerp(col, Color.White, .45f).copy(alpha = a), col.copy(alpha = a * .35f), Color.Transparent), Offset(x0, 0f), Offset(x1, y1)))
            drawCircle(lerp(col, Color.White, .6f).copy(alpha = ((.5f + .5f * m.latido) * k).coerceAtMost(1f)), (3f + 4.5f * m.latido) * density, Offset(x0, 2f * density))
        }
        // contraluces desde abajo con la voz
        for (lado in listOf(-1f, 1f)) {
            val x0 = if (lado < 0) 0f else w
            val an = (.6f + .25f * sin(m.tm * .7f + lado)) * -lado
            val largo = h * .9f
            val x1 = x0 + sin(an) * largo; val y1 = h - cos(an) * largo
            drawLine(Brush.linearGradient(listOf(cB.copy(alpha = (.08f + .3f * m.mS) * k), Color.Transparent), Offset(x0, h), Offset(x1, y1)), Offset(x0, h), Offset(x1, y1), w * .09f, StrokeCap.Round)
        }
        publico(d, m, k)
        // estrobo: bombo (color) y tarola (blanco)
        if (m.golpe > .55f) drawRect(cA.copy(alpha = (m.golpe - .55f) * .35f * k))
        if (m.chasquido > .5f) drawRect(Color.White.copy(alpha = (m.chasquido - .5f) * .28f * k))
    }

    /** El público: siluetas que brincan con el ritmo (cada quien a su manera). Va encima de las luces. */
    fun publico(d: DrawScope, m: Musica, k: Float) = with(d) {
        val w = size.width; val h = size.height
        val base = h * 1.005f
        val cabeza = min(w, h) * .034f
        val sombra = Color.Black.copy(alpha = (.62f * k + .2f).coerceAtMost(.85f))
        for (i in 0 until personas) {
            val tam = tamano[i]
            val r = cabeza * tam
            val retraso = ((i * 37) % 10) / 10f * .25f
            val brinco = exp(-((m.fase + 1f - retraso) % 1f) * 5f) * m.confianza * (.3f + .7f * m.euforia)
            val cx = w * px[i]
            val cy = base - r * 3.2f - brinco * r * 1.4f
            drawRoundRect(sombra, Offset(cx - r * 1.6f, cy + r * .9f), Size(r * 3.2f, base - cy), CornerRadius(r * 1.2f))
            drawCircle(sombra, r, Offset(cx, cy))
            val arriba = manos[i] == 0 || (manos[i] == 1 && m.chasquido > .45f)
            if (arriba) {
                val sube = r * (2.6f + 1.2f * brinco)
                drawLine(sombra, Offset(cx + r * 1.1f, cy + r * 1.3f), Offset(cx + r * 1.7f, cy - sube), r * .55f, StrokeCap.Round)
                if (i % 3 == 0) drawLine(sombra, Offset(cx - r * 1.1f, cy + r * 1.3f), Offset(cx - r * 1.7f, cy - sube), r * .55f, StrokeCap.Round)
            }
        }
    }
}

/**
 * AGUA: un lago de noche visto de lado. Cada golpe deja caer una gota que salpica
 * y abre anillos de luz en perspectiva; los destellos de la superficie bailan con la voz.
 */
private class Agua {
    private val cuantas = 10
    private val gx = FloatArray(cuantas); private val gy = FloatArray(cuantas)
    private val nace = FloatArray(cuantas) { -100f }; private val fuerza = FloatArray(cuantas)
    private var siguiente = 0
    private var vistos = 0
    private var vistosPulso = 0
    private var antes = 0f
    private val azar = Random(17)
    // gotitas de la salpicadura
    private val sN = 60
    private val sx = FloatArray(sN); private val sy = FloatArray(sN); private val svx = FloatArray(sN); private val svy = FloatArray(sN); private val sv = FloatArray(sN)
    private var sSig = 0

    private fun gota(t: Float, f: Float, centro: Boolean) {
        val i = siguiente % cuantas; siguiente++
        gx[i] = if (centro) .5f else .12f + azar.nextFloat() * .76f
        gy[i] = if (centro) .7f else .52f + azar.nextFloat() * .4f
        nace[i] = t; fuerza[i] = f
        repeat((4 + 6 * f).toInt()) {
            val j = sSig % sN; sSig++
            sx[j] = gx[i]; sy[j] = gy[i]
            val a = (azar.nextFloat() - .5f) * 2.2f
            svx[j] = sin(a) * (.05f + .08f * azar.nextFloat()); svy[j] = -(.35f + .45f * azar.nextFloat()) * (.6f + .5f * f)
            sv[j] = 1f
        }
    }

    fun dibujar(d: DrawScope, m: Musica, c1: Color, c2: Color, k: Float) = with(d) {
        val w = size.width; val h = size.height
        val dt = (m.t - antes).coerceIn(0f, .05f); antes = m.t
        if (m.cuentaGolpes != vistos) { vistos = m.cuentaGolpes; gota(m.t, m.golpe.coerceAtLeast(.45f), siguiente == 0 || m.golpe > .9f) }
        else if (m.pulsos != vistosPulso && m.confianza > .6f && m.golpe < .15f) gota(m.t, .35f, false)
        vistosPulso = m.pulsos
        val horizonte = h * .42f
        // cielo oscuro y agua: el lago oscurece abajo para que los anillos brillen
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .28f * k)), horizonte, h), Offset(0f, horizonte), Size(w, h - horizonte))
        // luna reflejada: una columna de luz que tiembla con los agudos
        val lunaX = w * (.5f + .18f * sin(m.tm * .05f))
        drawCircle(Brush.radialGradient(listOf(lerp(c1, Color.White, .7f).copy(alpha = .55f * k), Color.Transparent), Offset(lunaX, horizonte * .55f), min(w, h) * .09f), min(w, h) * .09f, Offset(lunaX, horizonte * .55f))
        val filas = 26
        for (r in 0 until filas) {
            val v = r / (filas - 1f)
            val y = horizonte + (h - horizonte) * v.pow(1.6f)
            val ancho = w * (.03f + .16f * v) * (.7f + .6f * m.mS)
            val mueve = sin(m.tm * 2.2f + r * 1.7f) * ancho * (.3f + m.aS)
            val a = ((.10f + .35f * (1f - v)) * (.45f + .55f * m.mS + .3f * m.latido) * k).coerceAtMost(1f)
            drawLine(lerp(c1, Color.White, .55f).copy(alpha = a), Offset(lunaX - ancho + mueve, y), Offset(lunaX + ancho + mueve, y), (1f + 2.2f * v) * density, StrokeCap.Round)
        }
        // destellos sueltos en la superficie (bailan con la voz)
        for (i in 0 until 40) {
            val v = ((i * 0.618f) % 1f)
            val y = horizonte + (h - horizonte) * v.pow(1.4f)
            val x = ((i * 0.377f + m.tm * (.02f + .01f * (i % 3))) % 1f) * w
            val b = (.5f + .5f * sin(m.t * 3f + i * 2.1f)) * m.mS
            if (b < .15f) continue
            drawLine(lerp(c2, Color.White, .5f).copy(alpha = (b * .6f * k).coerceAtMost(1f)), Offset(x - 6f * density * (.5f + v), y), Offset(x + 6f * density * (.5f + v), y), (.8f + 1.6f * v) * density, StrokeCap.Round)
        }
        // anillos de cada gota, en perspectiva (óvalos)
        val vel = .16f + .10f * (m.bpm / 120f).coerceIn(.6f, 1.6f)
        for (i in 0 until cuantas) {
            val edad = m.t - nace[i]
            if (edad < 0f || edad > 3.2f) continue
            val cx = gx[i] * w; val cy = horizonte + (h - horizonte) * (gy[i] - .42f) / .58f
            val prof = ((cy - horizonte) / (h - horizonte)).coerceIn(.1f, 1f)
            for (anillo in 0 until 3) {
                val e = edad - anillo * .18f
                if (e <= 0f) continue
                val r = w * vel * e * (.5f + .7f * prof) * (1f + .2f * fuerza[i])
                val a = (exp(-e * 1.1f) * fuerza[i] * (1f - anillo * .25f) * k).coerceIn(0f, 1f)
                val col = lerp(lerp(c1, c2, anillo / 2f), Color.White, .35f)
                val tam = Size(r * 2f, r * 2f * .36f)
                val o = Offset(cx - r, cy - r * .36f)
                drawOval(col.copy(alpha = a * .22f), o, tam, style = Stroke((10f * exp(-e) + 3f) * density))
                drawOval(col.copy(alpha = a * .9f), o, tam, style = Stroke((1.6f + 1.2f * prof) * density))
                // brillo de la luz en el lado de enfrente del anillo
                drawArc(Color.White.copy(alpha = a * .8f), 20f, 140f, false, o, tam, style = Stroke((1.2f + 1.4f * prof) * density, cap = StrokeCap.Round))
            }
            // destello justo donde cae
            if (edad < .25f) drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = (1f - edad * 4f) * .7f * k), Color.Transparent), Offset(cx, cy), w * .06f), w * .06f, Offset(cx, cy))
        }
        // salpicaduras
        for (j in 0 until sN) {
            if (sv[j] <= 0f) continue
            svy[j] += 1.6f * dt
            sx[j] += svx[j] * dt; sy[j] += svy[j] * dt * .5f
            sv[j] -= dt * .9f
            val x = sx[j] * w; val y = horizonte + (h - horizonte) * (sy[j] - .42f) / .58f
            drawCircle(lerp(c1, Color.White, .6f).copy(alpha = (sv[j] * .9f * k).coerceIn(0f, 1f)), (1.4f + 1.4f * sv[j]) * density, Offset(x, y))
        }
    }
}

/** Las gotas que caen al lago en cada golpe (para la versión de la tarjeta gráfica del efecto Agua). */
private class GotasLago {
    val x = FloatArray(6); val z = FloatArray(6); val nace = FloatArray(6) { -100f }; val fuerza = FloatArray(6)
    private var siguiente = 0
    private var vistos = 0
    private var vistosPulso = 0
    private val azar = Random(21)
    fun avanzar(m: Musica) {
        val nueva = m.cuentaGolpes != vistos || (m.pulsos != vistosPulso && m.confianza > .6f && m.golpe < .15f)
        val f = if (m.cuentaGolpes != vistos) m.golpe.coerceAtLeast(.45f) else .35f
        vistos = m.cuentaGolpes; vistosPulso = m.pulsos
        if (!nueva) return
        val i = siguiente % 6; siguiente++
        val zz = .5f + azar.nextFloat() * 2.2f
        z[i] = zz; x[i] = (azar.nextFloat() - .5f) * .8f * zz; nace[i] = m.t; fuerza[i] = (f * (.7f + .5f * max(0f, m.realce))).coerceAtMost(1.2f)
    }
}

/** Chispas del FUEGO: suben flotando, más con los agudos y en ráfaga con cada golpe. */
private class Chispas {
    private val n = 140
    private val x = FloatArray(n); private val y = FloatArray(n); private val vx = FloatArray(n); private val vy = FloatArray(n); private val vida = FloatArray(n)
    private var sig = 0
    private var antes = 0f
    private var vistos = 0
    private var acumula = 0f
    private val azar = Random(23)
    private fun soltar(f: Float) {
        val i = sig % n; sig++
        x[i] = azar.nextFloat(); y[i] = 1.02f
        vx[i] = (azar.nextFloat() - .5f) * .08f; vy[i] = -(.18f + .35f * azar.nextFloat()) * (.7f + .6f * f)
        vida[i] = 1.6f + azar.nextFloat() * 1.4f
    }
    fun dibujar(d: DrawScope, m: Musica, c1: Color, k: Float) = with(d) {
        val w = size.width; val h = size.height
        val dt = (m.t - antes).coerceIn(0f, .05f); antes = m.t
        acumula += dt * (4f + 30f * m.aS + 10f * m.euforia)
        while (acumula > 1f) { soltar(m.euforia); acumula -= 1f }
        if (m.cuentaGolpes != vistos) { vistos = m.cuentaGolpes; repeat((6 + 14 * m.golpe).toInt()) { soltar(1f + m.golpe) } }
        val calor = lerp(Color(0xFFFFB347), c1, .3f)
        for (i in 0 until n) {
            if (vida[i] <= 0f) continue
            vida[i] -= dt
            vx[i] += sin(m.t * 3f + i) * .05f * dt
            x[i] += vx[i] * dt; y[i] += vy[i] * dt
            val a = (vida[i].coerceAtMost(1f) * k).coerceIn(0f, 1f)
            val p = Offset(x[i] * w, y[i] * h)
            drawCircle(calor.copy(alpha = a * .25f), 5f * density, p)
            drawCircle(lerp(calor, Color.White, .5f).copy(alpha = a), (1.1f + .8f * a) * density, p)
        }
    }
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

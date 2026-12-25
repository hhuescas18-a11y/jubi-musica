package com.vidayretiroconh.jubimusica.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.exp
import kotlin.math.log10

/**
 * Lo que el usuario eligió para el sonido. La pantalla lo cambia y el procesador lo lee al vuelo.
 * Todo se calcula dentro de la app, así suena igual con bocina, audífonos o Bluetooth.
 */
object Sonido {
    /** Frecuencias de las 10 bandas (Hz). */
    val FRECUENCIAS = intArrayOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
    @Volatile var bandas = FloatArray(10)   // ganancia de cada banda en dB (-12 a +12)
    @Volatile var graves = 0f               // refuerzo de graves 0..1 (hasta +9 dB debajo de 90 Hz)
    @Volatile var espacio = 0f              // estéreo más amplio 0..1
    @Volatile var parejo = false            // volumen parejo entre canciones
    @Volatile var encendido = true
    @Volatile var version = 0
    // Karaoke: cuánto se oye la voz del cantante y cuánto la música (0 a 1.5)
    @Volatile var voz = 0f
    @Volatile var musica = 1f
    /** Cuántos canales llegaron en la última canción (4 = versión karaoke). Lo usa la autoprueba. */
    @Volatile var canalesEntrada = 0

    fun poner(bandas: FloatArray, graves: Float, espacio: Float, parejo: Boolean, encendido: Boolean) {
        this.bandas = bandas.copyOf(); this.graves = graves; this.espacio = espacio
        this.parejo = parejo; this.encendido = encendido
        version++
    }
}

/** Filtro de segundo orden (fórmulas clásicas de R. Bristow-Johnson). */
internal class Biquad {
    var b0 = 1.0; var b1 = 0.0; var b2 = 0.0; var a1 = 0.0; var a2 = 0.0
    private val z1 = DoubleArray(8); private val z2 = DoubleArray(8)

    private fun poner(nb0: Double, nb1: Double, nb2: Double, na0: Double, na1: Double, na2: Double) {
        b0 = nb0 / na0; b1 = nb1 / na0; b2 = nb2 / na0; a1 = na1 / na0; a2 = na2 / na0
    }

    fun pico(f: Double, fs: Double, db: Double, q: Double) {
        val a = 10.0.pow(db / 40.0)
        val w = 2 * PI * f / fs
        val alfa = sin(w) / (2 * q)
        val c = cos(w)
        poner(1 + alfa * a, -2 * c, 1 - alfa * a, 1 + alfa / a, -2 * c, 1 - alfa / a)
    }

    /** Estante (bajo o alto) con pendiente suave S = 0.9. */
    fun estante(f: Double, fs: Double, db: Double, alto: Boolean) {
        val a = 10.0.pow(db / 40.0)
        val w = 2 * PI * f / fs
        val c = cos(w); val s = sin(w)
        val alfa = s / 2 * sqrt((a + 1 / a) * (1 / .9 - 1) + 2)
        val raiz = 2 * sqrt(a) * alfa
        if (!alto) poner(
            a * ((a + 1) - (a - 1) * c + raiz), 2 * a * ((a - 1) - (a + 1) * c), a * ((a + 1) - (a - 1) * c - raiz),
            (a + 1) + (a - 1) * c + raiz, -2 * ((a - 1) + (a + 1) * c), (a + 1) + (a - 1) * c - raiz,
        ) else poner(
            a * ((a + 1) + (a - 1) * c + raiz), -2 * a * ((a - 1) + (a + 1) * c), a * ((a + 1) + (a - 1) * c - raiz),
            (a + 1) - (a - 1) * c + raiz, 2 * ((a - 1) - (a + 1) * c), (a + 1) - (a - 1) * c - raiz,
        )
    }

    /** Pasa-altos (quita lo que no se oye, para que los graves no se desperdicien). */
    fun pasaAltos(f: Double, fs: Double, q: Double = .707) {
        val w = 2 * PI * f / fs
        val c = cos(w); val alfa = sin(w) / (2 * q)
        poner((1 + c) / 2, -(1 + c), (1 + c) / 2, 1 + alfa, -2 * c, 1 - alfa)
    }

    /** Pasa-bajos. */
    fun pasaBajos(f: Double, fs: Double, q: Double = .707) {
        val w = 2 * PI * f / fs
        val c = cos(w); val alfa = sin(w) / (2 * q)
        poner((1 - c) / 2, 1 - c, (1 - c) / 2, 1 + alfa, -2 * c, 1 - alfa)
    }

    /** Pasa-todo: no cambia el volumen de nada, solo «mueve» la fase (para abrir el estéreo sin eco). */
    fun pasaTodo(f: Double, fs: Double, q: Double = .7) {
        val w = 2 * PI * f / fs
        val c = cos(w); val alfa = sin(w) / (2 * q)
        poner(1 - alfa, -2 * c, 1 + alfa, 1 + alfa, -2 * c, 1 - alfa)
    }

    /** Ganancia (dB) de este filtro en la frecuencia f. */
    fun respuestaDb(f: Double, fs: Double): Double {
        val w = 2 * PI * f / fs
        val c1 = cos(w); val s1 = sin(w); val c2 = cos(2 * w); val s2 = sin(2 * w)
        val nr = b0 + b1 * c1 + b2 * c2; val ni = -(b1 * s1 + b2 * s2)
        val dr = 1 + a1 * c1 + a2 * c2; val di = -(a1 * s1 + a2 * s2)
        return 10 * log10((nr * nr + ni * ni) / (dr * dr + di * di) + 1e-30)
    }

    fun limpiar() { z1.fill(0.0); z2.fill(0.0) }

    fun paso(x: Double, ch: Int): Double {
        val y = b0 * x + z1[ch]
        z1[ch] = b1 * x - a1 * y + z2[ch]
        z2[ch] = b2 * x - a2 * y
        return y
    }
}

/**
 * Cadena de sonido profesional:
 *  volumen parejo → ecualizador de 10 bandas exacto → graves → espacio → limitador con anticipación.
 *
 * - El ecualizador corrige la suma de sus filtros: lo que pones en cada barra es lo que de verdad suena.
 * - Ya no se baja el volumen a lo bruto ni se «aplasta» la música: un limitador que ve 4 ms adelante
 *   baja el volumen solo en el instante de un pico, sin distorsión.
 * - Con todo en cero el sonido sale idéntico al original.
 * Va antes del analizador de los efectos, así las ondas reflejan lo que de verdad oyes.
 */
@UnstableApi
class ProcesadorSonido : BaseAudioProcessor() {
    private val filtros = Array(10) { Biquad() }
    private val bajo = Biquad()
    private val sub = Biquad()
    private var activos = BooleanArray(10)
    private var conGraves = false
    private var hayEq = false
    private var versionVista = -1
    private var fs = 44100.0
    private var canales = 2
    private var codificacion = C.ENCODING_PCM_16BIT
    private var karaoke = false      // entrada de 4 canales: voz izq/der + música izq/der
    private var vozSuave = 0.0       // las barras se mueven sin "clics"
    private var musicaSuave = 1.0
    private var preamp = 1.0
    // volumen parejo
    private var energia = .025
    private var ganancia = 1.0
    private var objetivo = 1.0
    private var cuenta = 0
    // espacio: el lado (lo que es distinto entre izquierda y derecha) sin los graves
    private var ladoBajo = 0.0
    // graves que se SIENTEN hasta en bocinas chicas: armónicos del bajo (el oído «completa» la nota grave)
    private val bajoSolo = Biquad(); private val bajoSolo2 = Biquad(); private val armonicos = Biquad(); private val armonicos2 = Biquad()
    // espacio: dos pasa-todo distintos (izquierda y derecha) abren canciones casi mono sin eco
    private val decorIzq = Biquad(); private val decorDer = Biquad()
    private var ladoEnergia = 0.0; private var medioEnergia = 1e-6
    // limitador con anticipación
    private var retraso = 176
    private var anillo = DoubleArray(176 * 2)
    private var posAnillo = 0
    private var sostener = 1.0
    private var quedan = 0
    private var gLim = 1.0
    private var ataque = .03
    private var suelta = .0002

    override fun onConfigure(entrada: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (entrada.encoding != C.ENCODING_PCM_16BIT && entrada.encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(entrada)
        }
        fs = entrada.sampleRate.toDouble()
        codificacion = entrada.encoding
        versionVista = -1
        Sonido.canalesEntrada = entrada.channelCount
        karaoke = entrada.channelCount == 4
        canales = if (karaoke) 2 else entrada.channelCount
        vozSuave = Sonido.voz.toDouble(); musicaSuave = Sonido.musica.toDouble()
        retraso = (fs * .004).toInt().coerceAtLeast(16)
        anillo = DoubleArray(retraso * min(canales, 8))
        posAnillo = 0; sostener = 1.0; quedan = 0; gLim = 1.0
        ataque = 1 - exp(-5.0 / retraso)
        suelta = 1 - exp(-1.0 / (fs * .12))
        return if (karaoke) AudioProcessor.AudioFormat(entrada.sampleRate, 2, entrada.encoding) else entrada
    }

    private fun recalcular() {
        val b = Sonido.bandas
        val f = Sonido.FRECUENCIAS
        // 1) ganancias de cada filtro, corregidas para que la suma dé lo que pide cada barra
        val meta = DoubleArray(10) { b[it].toDouble() }
        val g = meta.copyOf()
        hayEq = meta.any { abs(it) > .05 }
        if (hayEq) {
            repeat(14) {
                for (i in 0 until 10) ponerBanda(i, g[i])
                for (i in 0 until 10) {
                    if (f[i] >= fs * .45) continue
                    var suma = 0.0
                    for (k in 0 until 10) if (f[k] < fs * .45) suma += filtros[k].respuestaDb(f[i].toDouble(), fs)
                    g[i] = (g[i] + (meta[i] - suma) * .7).coerceIn(-18.0, 18.0)
                }
            }
            for (i in 0 until 10) ponerBanda(i, g[i])
        }
        for (i in 0 until 10) activos[i] = hayEq && f[i] < fs * .45
        // 2) graves: estante a 105 Hz (hasta +10 dB) y fuera lo que no se oye (debajo de 24 Hz)
        val gr = Sonido.graves * 10.0
        conGraves = gr > .1
        if (conGraves) {
            bajo.estante(105.0, fs, gr * .7, alto = false); sub.pasaAltos(24.0, fs)
            bajoSolo.pasaBajos(120.0, fs); bajoSolo2.pasaBajos(120.0, fs)
            armonicos.pasaAltos(140.0, fs); armonicos2.pasaBajos(480.0, fs)
        }
        decorIzq.pasaTodo(700.0, fs, .5); decorDer.pasaTodo(1900.0, fs, .5)
        // 3) margen: la mitad del refuerzo más alto (lo demás lo cuida el limitador sin distorsionar)
        var pico = 0.0
        if (hayEq || conGraves) {
            var fr = 20.0
            while (fr < min(20000.0, fs * .45)) {
                var r = 0.0
                for (i in 0 until 10) if (activos[i]) r += filtros[i].respuestaDb(fr, fs)
                if (conGraves) r += bajo.respuestaDb(fr, fs)
                pico = max(pico, r)
                fr *= 1.12
            }
        }
        preamp = 10.0.pow(-pico * .5 / 20.0)
        versionVista = Sonido.version
    }

    private fun ponerBanda(i: Int, db: Double) {
        val f = Sonido.FRECUENCIAS[i].toDouble()
        when (i) {
            0 -> filtros[i].estante(f * 1.4, fs, db, alto = false)
            9 -> filtros[i].estante(f * .75, fs, db, alto = true)
            else -> filtros[i].pico(f, fs, db, 1.25)
        }
    }

    override fun queueInput(entrada: ByteBuffer) {
        val bytes = entrada.remaining()
        if (bytes == 0) return
        if (versionVista != Sonido.version) recalcular()
        val salida = replaceOutputBuffer(if (karaoke) bytes / 2 else bytes)
        val e = entrada.order(ByteOrder.nativeOrder())
        val s = salida.order(ByteOrder.nativeOrder())
        val todo = Sonido.encendido
        val conEspacio = todo && Sonido.espacio > .02f && canales == 2
        val parejo = Sonido.parejo && todo
        val muestra = if (codificacion == C.ENCODING_PCM_FLOAT) 4 else 2
        val nc = min(canales, 8)
        val cuadro = DoubleArray(canales)
        val vozMeta = Sonido.voz.toDouble(); val musicaMeta = Sonido.musica.toDouble()
        val porCuadro = if (karaoke) 4 else canales
        // con todo apagado (o todo en cero) el sonido pasa idéntico
        val procesar = karaoke || (todo && (hayEq || conGraves || conEspacio || parejo))
        val ancho = Sonido.espacio * 1.3
        val kLado = 1 - exp(-2 * PI * 280.0 / fs)
        val kEnergia = 1 - exp(-1.0 / (fs * 2.0))
        val kGanancia = 1 - exp(-1.0 / (fs * 1.5))
        val techo = .955
        while (e.remaining() >= muestra * porCuadro) {
            if (karaoke) {
                // mezcla en vivo: voz y música, cada una con su barra
                vozSuave += (vozMeta - vozSuave) * .0005; musicaSuave += (musicaMeta - musicaSuave) * .0005
                val vl = if (muestra == 4) e.float.toDouble() else e.short / 32768.0
                val vr = if (muestra == 4) e.float.toDouble() else e.short / 32768.0
                val ml = if (muestra == 4) e.float.toDouble() else e.short / 32768.0
                val mr = if (muestra == 4) e.float.toDouble() else e.short / 32768.0
                cuadro[0] = vl * vozSuave + ml * musicaSuave
                cuadro[1] = vr * vozSuave + mr * musicaSuave
            } else for (ch in 0 until canales) {
                cuadro[ch] = if (muestra == 4) e.float.toDouble() else e.short / 32768.0
            }
            if (!procesar) {
                for (ch in 0 until canales) {
                    if (muestra == 4) s.putFloat(cuadro[ch].toFloat())
                    else s.putShort((cuadro[ch] * 32768.0).coerceIn(-32768.0, 32767.0).toInt().toShort())
                }
                continue
            }
            if (todo) {
                if (parejo) {
                    // nivel de la canción en los últimos segundos (sin contar silencios)
                    var p = 0.0
                    for (ch in 0 until canales) p += cuadro[ch] * cuadro[ch]
                    p /= canales
                    if (p > 1e-5) energia += (p - energia) * kEnergia
                    if (++cuenta >= 256) {
                        cuenta = 0
                        val db = (-17.0 - 10 * log10(energia + 1e-9)).coerceIn(-6.0, 9.0)
                        objetivo = 10.0.pow(db / 20.0)
                    }
                    ganancia += (objetivo - ganancia) * kGanancia
                    for (ch in 0 until canales) cuadro[ch] *= ganancia
                }
                for (ch in 0 until nc) {
                    var x = cuadro[ch] * preamp
                    if (conGraves) {
                        // armónicos del bajo (2.º y 3.º) que las bocinas chicas sí pueden tocar
                        val b = bajoSolo2.paso(bajoSolo.paso(x, ch), ch)
                        val h = kotlin.math.tanh(b * 6.0) / 6.0 * 2.2 + abs(b) * 1.4
                        val ha = armonicos2.paso(armonicos.paso(h, ch), ch)
                        x = bajo.paso(sub.paso(x, ch), ch) + ha * Sonido.graves * 1.6
                    }
                    for (i in 0 until 10) if (activos[i]) x = filtros[i].paso(x, ch)
                    cuadro[ch] = x
                }
                if (conEspacio) {
                    // se abre el estéreo solo arriba de 280 Hz: los graves siguen al centro y firmes
                    val m = (cuadro[0] + cuadro[1]) * .5
                    val d = (cuadro[0] - cuadro[1]) * .5
                    ladoBajo += (d - ladoBajo) * kLado
                    val dAlto = d - ladoBajo
                    // si la canción viene casi en mono, se crea un «lado» nuevo con la fase (sin eco) para que sí se abra
                    ladoEnergia += (dAlto * dAlto - ladoEnergia) * .0005; medioEnergia += (m * m - medioEnergia) * .0005
                    val angosta = (1.0 - sqrt(ladoEnergia / (medioEnergia + 1e-9)) * 3.0).coerceIn(0.0, 1.0)
                    val mAlto = m - (m - dAlto) * 0.0
                    val sintetico = (decorIzq.paso(mAlto, 0) - decorDer.paso(mAlto, 1)) * .5 * Sonido.espacio * (.18 + .32 * angosta)
                    val nd = ladoBajo + (dAlto + sintetico) * (1 + ancho)
                    val nm = m * (1 - Sonido.espacio * .12)
                    cuadro[0] = nm + nd; cuadro[1] = nm - nd
                }
            }
            // limitador con anticipación: ve el pico 4 ms antes y baja el volumen justo a tiempo
            var pico = 0.0
            for (ch in 0 until nc) pico = max(pico, abs(cuadro[ch]))
            val meta = if (pico > techo) techo / pico else 1.0
            if (meta <= sostener) { sostener = meta; quedan = retraso } else if (quedan > 0) quedan-- else sostener = meta
            gLim += (sostener - gLim) * (if (sostener < gLim) ataque else suelta)
            val base = posAnillo * nc
            for (ch in 0 until nc) {
                val viejo = anillo[base + ch]
                anillo[base + ch] = cuadro[ch]
                cuadro[ch] = (viejo * gLim).coerceIn(-1.0, 1.0)
            }
            posAnillo = (posAnillo + 1) % retraso
            for (ch in 0 until canales) {
                if (muestra == 4) s.putFloat(cuadro[ch].toFloat())
                else s.putShort((cuadro[ch] * 32768.0).coerceIn(-32768.0, 32767.0).toInt().toShort())
            }
        }
        entrada.position(entrada.limit())
        salida.flip()
    }

    override fun onFlush() {
        filtros.forEach { it.limpiar() }; bajo.limpiar(); sub.limpiar()
        bajoSolo.limpiar(); bajoSolo2.limpiar(); armonicos.limpiar(); armonicos2.limpiar(); decorIzq.limpiar(); decorDer.limpiar()
        anillo.fill(0.0); posAnillo = 0; sostener = 1.0; quedan = 0; gLim = 1.0; ladoBajo = 0.0
    }

    override fun onReset() {
        onFlush(); energia = .025; ganancia = 1.0; objetivo = 1.0
    }
}

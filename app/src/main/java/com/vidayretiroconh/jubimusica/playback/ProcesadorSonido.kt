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
import kotlin.math.tanh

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
private class Biquad {
    var b0 = 1.0; var b1 = 0.0; var b2 = 0.0; var a1 = 0.0; var a2 = 0.0
    private val z1 = DoubleArray(8); private val z2 = DoubleArray(8)

    fun pico(f: Double, fs: Double, db: Double, q: Double = 1.41) {
        val a = 10.0.pow(db / 40.0)
        val w = 2 * PI * f / fs
        val alfa = sin(w) / (2 * q)
        val c = cos(w)
        val a0 = 1 + alfa / a
        b0 = (1 + alfa * a) / a0; b1 = -2 * c / a0; b2 = (1 - alfa * a) / a0
        a1 = -2 * c / a0; a2 = (1 - alfa / a) / a0
    }

    fun estanteBajo(f: Double, fs: Double, db: Double) {
        val a = 10.0.pow(db / 40.0)
        val w = 2 * PI * f / fs
        val c = cos(w); val s = sin(w)
        val alfa = s / 2 * sqrt(2.0)
        val raiz = 2 * sqrt(a) * alfa
        val a0 = (a + 1) + (a - 1) * c + raiz
        b0 = a * ((a + 1) - (a - 1) * c + raiz) / a0
        b1 = 2 * a * ((a - 1) - (a + 1) * c) / a0
        b2 = a * ((a + 1) - (a - 1) * c - raiz) / a0
        a1 = -2 * ((a - 1) + (a + 1) * c) / a0
        a2 = ((a + 1) + (a - 1) * c - raiz) / a0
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
 * Ecualizador de 10 bandas + refuerzo de graves + estéreo amplio + volumen parejo + limitador suave.
 * Va antes del analizador de los efectos, así las ondas reflejan lo que de verdad oyes.
 */
@UnstableApi
class ProcesadorSonido : BaseAudioProcessor() {
    private val filtros = Array(10) { Biquad() }
    private val bajo = Biquad()
    private var activos = BooleanArray(10)
    private var conGraves = false
    private var versionVista = -1
    private var fs = 44100.0
    private var canales = 2
    private var codificacion = C.ENCODING_PCM_16BIT
    private var karaoke = false      // entrada de 4 canales: voz izq/der + música izq/der
    private var vozSuave = 0.0       // las barras se mueven sin "clics"
    private var musicaSuave = 1.0
    private var preamp = 1.0
    // volumen parejo
    private var energia = 0.01
    private var ganancia = 1.0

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
        return if (karaoke) AudioProcessor.AudioFormat(entrada.sampleRate, 2, entrada.encoding) else entrada
    }

    private fun recalcular() {
        val b = Sonido.bandas
        var maximo = 0f
        for (i in 0 until 10) {
            val f = Sonido.FRECUENCIAS[i].toDouble()
            activos[i] = abs(b[i]) > .05f && f < fs * .45
            if (activos[i]) filtros[i].pico(f, fs, b[i].toDouble())
            maximo = max(maximo, b[i])
        }
        val g = Sonido.graves * 9f
        conGraves = g > .1f
        if (conGraves) bajo.estanteBajo(90.0, fs, g.toDouble())
        // se baja un poco el volumen de entrada si hay refuerzos, para que nunca truene
        preamp = 10.0.pow(-(max(maximo, 0f) + g * .7f) * .55 / 20.0)
        versionVista = Sonido.version
    }

    override fun queueInput(entrada: ByteBuffer) {
        val bytes = entrada.remaining()
        if (bytes == 0) return
        if (versionVista != Sonido.version) recalcular()
        val salida = replaceOutputBuffer(if (karaoke) bytes / 2 else bytes)
        val e = entrada.order(ByteOrder.nativeOrder())
        val s = salida.order(ByteOrder.nativeOrder())
        val conEspacio = Sonido.espacio > .02f && canales == 2
        val todo = Sonido.encendido
        val parejo = Sonido.parejo && todo
        val ancho = 1.0 + Sonido.espacio * 1.1
        val muestra = if (codificacion == C.ENCODING_PCM_FLOAT) 4 else 2
        val cuadro = DoubleArray(canales)
        val vozMeta = Sonido.voz.toDouble(); val musicaMeta = Sonido.musica.toDouble()
        val porCuadro = if (karaoke) 4 else canales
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
            if (todo) {
                for (ch in 0 until min(canales, 8)) {
                    var x = cuadro[ch] * preamp
                    if (conGraves) x = bajo.paso(x, ch)
                    for (i in 0 until 10) if (activos[i]) x = filtros[i].paso(x, ch)
                    cuadro[ch] = x
                }
                if (conEspacio) {
                    val m = (cuadro[0] + cuadro[1]) * .5
                    val d = (cuadro[0] - cuadro[1]) * .5 * ancho
                    cuadro[0] = m + d; cuadro[1] = m - d
                }
                if (parejo) {
                    var p = 0.0
                    for (ch in 0 until canales) p += cuadro[ch] * cuadro[ch]
                    energia = energia * .99995 + p / canales * .00005
                    val objetivo = (.16 / sqrt(energia + 1e-6)).coerceIn(.4, 3.5)
                    ganancia += (objetivo - ganancia) * .00002
                    for (ch in 0 until canales) cuadro[ch] *= ganancia
                }
            }
            if (todo || karaoke) {
                // limitador suave: nada pasa de 1.0 (sin distorsión fea)
                for (ch in 0 until canales) {
                    val x = cuadro[ch]
                    cuadro[ch] = if (abs(x) < .8) x else (if (x > 0) 1.0 else -1.0) * (.8 + .2 * tanh((abs(x) - .8) / .2))
                }
            }
            for (ch in 0 until canales) {
                if (muestra == 4) s.putFloat(cuadro[ch].toFloat())
                else s.putShort((cuadro[ch] * 32767.0).coerceIn(-32768.0, 32767.0).toInt().toShort())
            }
        }
        entrada.position(entrada.limit())
        salida.flip()
    }

    override fun onFlush() {
        filtros.forEach { it.limpiar() }; bajo.limpiar()
    }

    override fun onReset() {
        onFlush(); energia = .01; ganancia = 1.0
    }
}

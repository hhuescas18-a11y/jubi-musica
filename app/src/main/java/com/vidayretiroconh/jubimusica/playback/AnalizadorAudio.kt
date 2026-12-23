package com.vidayretiroconh.jubimusica.playback

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Escucha el sonido que sale del reproductor (no usa el micrófono ni pide permisos)
 * y calcula, unas 40 veces por segundo, la fuerza de 24 bandas de graves a agudos.
 * Las ondas, barras y auras de la pantalla leen [bandas] y [nivel].
 */
@UnstableApi
object AnalizadorAudio : TeeAudioProcessor.AudioBufferSink {
    const val NUM_BANDAS = 24
    private const val N = 1024

    /** Fuerza de cada banda, de 0 a 1 (suavizada para que se vea fluido). */
    @Volatile var bandas = FloatArray(NUM_BANDAS); private set
    /** Volumen general de 0 a 1. */
    @Volatile var nivel = 0f; private set
    /** Golpe de graves (para "latidos"), de 0 a 1. */
    @Volatile var graves = 0f; private set

    private var canales = 2
    private var codificacion = C.ENCODING_PCM_16BIT
    private val muestras = FloatArray(N)
    private var llenas = 0
    private val re = FloatArray(N)
    private val im = FloatArray(N)
    private val ventana = FloatArray(N) { (0.5 - 0.5 * cos(2 * PI * it / (N - 1))).toFloat() }
    private val suaves = FloatArray(NUM_BANDAS)

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        canales = max(1, channelCount)
        codificacion = encoding
        llenas = 0
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        val b = buffer.duplicate().order(ByteOrder.nativeOrder())
        when (codificacion) {
            C.ENCODING_PCM_16BIT -> {
                while (b.remaining() >= 2 * canales) {
                    var suma = 0f
                    repeat(canales) { suma += b.short / 32768f }
                    agregar(suma / canales)
                }
            }
            C.ENCODING_PCM_FLOAT -> {
                while (b.remaining() >= 4 * canales) {
                    var suma = 0f
                    repeat(canales) { suma += b.float }
                    agregar(suma / canales)
                }
            }
            else -> Unit
        }
    }

    private fun agregar(m: Float) {
        muestras[llenas++] = m
        if (llenas == N) {
            analizar()
            llenas = 0
        }
    }

    /** Transformada rápida de Fourier (radix-2) y agrupación en bandas logarítmicas. */
    private fun analizar() {
        var energia = 0f
        for (i in 0 until N) {
            re[i] = muestras[i] * ventana[i]; im[i] = 0f
            energia += muestras[i] * muestras[i]
        }
        // reordenar bits
        var j = 0
        for (i in 1 until N) {
            var bit = N shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) { val t = re[i]; re[i] = re[j]; re[j] = t }
        }
        var largo = 2
        while (largo <= N) {
            val ang = -2.0 * PI / largo
            val wr = cos(ang).toFloat(); val wi = sin(ang).toFloat()
            var i = 0
            while (i < N) {
                var cr = 1f; var ci = 0f
                for (k in 0 until largo / 2) {
                    val a = i + k; val c = a + largo / 2
                    val tr = re[c] * cr - im[c] * ci
                    val ti = re[c] * ci + im[c] * cr
                    re[c] = re[a] - tr; im[c] = im[a] - ti
                    re[a] += tr; im[a] += ti
                    val ncr = cr * wr - ci * wi; ci = cr * wi + ci * wr; cr = ncr
                }
                i += largo
            }
            largo = largo shl 1
        }
        // bandas en escala logarítmica (graves a agudos)
        val nuevas = FloatArray(NUM_BANDAS)
        val mitad = N / 2
        for (bnd in 0 until NUM_BANDAS) {
            val desde = max(1, (Math.pow(mitad.toDouble(), bnd.toDouble() / NUM_BANDAS)).toInt())
            val hasta = max(desde + 1, (Math.pow(mitad.toDouble(), (bnd + 1).toDouble() / NUM_BANDAS)).toInt())
            var s = 0f
            for (k in desde until min(hasta, mitad)) s += sqrt(re[k] * re[k] + im[k] * im[k])
            val prom = s / (hasta - desde)
            val db = (ln(1f + prom) / 3.2f).coerceIn(0f, 1f)
            // sube rápido, baja suave
            suaves[bnd] = if (db > suaves[bnd]) suaves[bnd] * .35f + db * .65f else suaves[bnd] * .82f + db * .18f
            nuevas[bnd] = suaves[bnd]
        }
        bandas = nuevas
        val rms = sqrt(energia / N)
        nivel = nivel * .7f + min(1f, rms * 3.2f) * .3f
        graves = (nuevas[0] + nuevas[1] + nuevas[2] + nuevas[3]) / 4f
    }

    /** Cuando se pausa, las ondas se apagan poco a poco. */
    fun apagarSuave() {
        for (i in suaves.indices) suaves[i] *= .9f
        bandas = suaves.copyOf()
        nivel *= .9f; graves *= .9f
    }
}

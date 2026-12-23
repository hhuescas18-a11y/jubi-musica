package com.vidayretiroconh.jubimusica.data

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Transformada rápida de Fourier de tamaño fijo (potencia de 2), sin librerías.
 * Se usa para pasar el sonido a "espectro" (frecuencias) y regresarlo, como hace el modelo Spleeter.
 */
class Fft(val n: Int) {
    private val bits = Integer.numberOfTrailingZeros(n)
    private val inv = IntArray(n) { Integer.reverse(it) ushr (32 - bits) }
    private val cosT = FloatArray(n / 2) { cos(2 * PI * it / n).toFloat() }
    private val sinT = FloatArray(n / 2) { sin(2 * PI * it / n).toFloat() }

    /** FFT compleja en el lugar. [inversa] = true calcula la inversa (sin dividir entre n). */
    fun compleja(re: FloatArray, im: FloatArray, inversa: Boolean = false) {
        for (i in 0 until n) {
            val j = inv[i]
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        val signo = if (inversa) 1f else -1f
        var largo = 2
        while (largo <= n) {
            val mitad = largo / 2
            val paso = n / largo
            var i = 0
            while (i < n) {
                var k = 0
                for (j in i until i + mitad) {
                    val wr = cosT[k]; val wi = signo * sinT[k]
                    val l = j + mitad
                    val tr = re[l] * wr - im[l] * wi
                    val ti = re[l] * wi + im[l] * wr
                    re[l] = re[j] - tr; im[l] = im[j] - ti
                    re[j] += tr; im[j] += ti
                    k += paso
                }
                i += largo
            }
            largo = largo shl 1
        }
    }
}

/**
 * Espectro de corto tiempo (STFT) y su inversa con ventana Hann, como Spleeter:
 * ventana de 4096 muestras, salto de 1024, sin relleno al centro.
 */
class Stft(val nFft: Int = 4096, val salto: Int = 1024) {
    val bins = nFft / 2 + 1
    val ventana = FloatArray(nFft) { (0.5 - 0.5 * cos(2 * PI * it / nFft)).toFloat() } // Hann periódica
    private val fft = Fft(nFft)
    private val re = FloatArray(nFft)
    private val im = FloatArray(nFft)

    /** Un cuadro: [senal] desde [inicio] (lo que falte se toma como silencio). Devuelve re/im de los bins. */
    fun cuadro(senal: (Int) -> Float, inicio: Int, salidaRe: FloatArray, salidaIm: FloatArray, desde: Int) {
        for (i in 0 until nFft) { re[i] = senal(inicio + i) * ventana[i]; im[i] = 0f }
        fft.compleja(re, im)
        System.arraycopy(re, 0, salidaRe, desde, bins)
        System.arraycopy(im, 0, salidaIm, desde, bins)
    }

    /** Inversa de un cuadro: del espectro (bins) a [nFft] muestras ya multiplicadas por la ventana. */
    fun inversa(espRe: FloatArray, espIm: FloatArray, desde: Int, salida: FloatArray) {
        for (k in 0 until bins) { re[k] = espRe[desde + k]; im[k] = espIm[desde + k] }
        for (k in bins until nFft) { re[k] = espRe[desde + nFft - k]; im[k] = -espIm[desde + nFft - k] }
        fft.compleja(re, im, inversa = true)
        val escala = 1f / nFft
        for (i in 0 until nFft) salida[i] = re[i] * escala * ventana[i]
    }
}

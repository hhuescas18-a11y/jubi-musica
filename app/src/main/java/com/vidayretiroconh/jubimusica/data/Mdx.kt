package com.vidayretiroconh.jubimusica.data

import kotlinx.coroutines.ensureActive
import java.io.File
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Transformada rápida de Fourier para tamaños 3·2^k (aquí 6144 = 3 × 2048), ida y vuelta.
 */
class Fft3(val n: Int) {
    /** n = r · 2^k con r chiquito (3 para 6144, 5 para 5120): r transformadas de 2^k y se juntan. */
    private val r = n shr Integer.numberOfTrailingZeros(n)
    private val m = n / r
    private val bits = Integer.numberOfTrailingZeros(m)
    private val rev = IntArray(m) { Integer.reverse(it) ushr (32 - bits) }
    private val cm = DoubleArray(m / 2) { cos(2 * PI * it / m) }
    private val sm = DoubleArray(m / 2) { -sin(2 * PI * it / m) }
    private val cn = DoubleArray(n) { cos(2 * PI * it / n) }
    private val sn = DoubleArray(n) { -sin(2 * PI * it / n) }
    private val sr = Array(r) { DoubleArray(m) }
    private val si = Array(r) { DoubleArray(m) }

    init { require(r in 1..7 && m * r == n && Integer.bitCount(m) == 1) { "tamaño $n no se puede" } }

    private fun fft2(re: DoubleArray, im: DoubleArray, inversa: Boolean) {
        for (i in 0 until m) { val j = rev[i]; if (j > i) { var t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t } }
        var tam = 2
        while (tam <= m) {
            val mitad = tam / 2; val paso = m / tam
            var i = 0
            while (i < m) {
                var k = 0
                for (j in i until i + mitad) {
                    val wr = cm[k]; val wi = if (inversa) -sm[k] else sm[k]
                    val xr = re[j + mitad] * wr - im[j + mitad] * wi
                    val xi = re[j + mitad] * wi + im[j + mitad] * wr
                    re[j + mitad] = re[j] - xr; im[j + mitad] = im[j] - xi
                    re[j] += xr; im[j] += xi
                    k += paso
                }
                i += tam
            }
            tam *= 2
        }
    }

    /** Transformada compleja (in = out permitido). La inversa ya viene dividida entre n. */
    fun transformar(xr: DoubleArray, xi: DoubleArray, yr: DoubleArray, yi: DoubleArray, inversa: Boolean) {
        for (q in 0 until r) {
            val a = sr[q]; val b = si[q]
            for (j in 0 until m) { a[j] = xr[r * j + q]; b[j] = xi[r * j + q] }
            fft2(a, b, inversa)
        }
        val s = if (inversa) 1.0 / n else 1.0
        for (k in 0 until n) {
            val kk = k % m
            var outR = sr[0][kk]; var outI = si[0][kk]
            for (q in 1 until r) {
                val idx = (q * k) % n
                val wr = cn[idx]; val wi = if (inversa) -sn[idx] else sn[idx]
                val ar = sr[q][kk]; val ai = si[q][kk]
                outR += ar * wr - ai * wi; outI += ar * wi + ai * wr
            }
            yr[k] = outR * s; yi[k] = outI * s
        }
    }
}

/**
 * Karaoke de calidad estudio con UVR-MDX-NET Voc_FT (el modelo de voz más usado por los ingenieros de
 * Ultimate Vocal Remover; versión ONNX publicada por sherpa-onnx). La voz sale del modelo y la música es
 * el original menos la voz, así juntas siempre suman exactamente la canción.
 *
 * Por pedazos de ~5.8 s con 70 ms de contexto a cada lado (el modelo ve qué viene antes y después).
 */
object Mdx {
    const val N_FFT = 6144
    const val SALTO = 1024
    const val DIM_T = 256
    const val DIM_F = 3072
    const val RECORTE = N_FFT / 2
    const val PEDAZO = SALTO * (DIM_T - 1)            // 261 120 muestras que ve el modelo
    const val UTIL = PEDAZO - 2 * RECORTE              // 254 976 muestras útiles por pedazo
    const val COMPENSAR = 1.021                        // ajuste oficial del modelo Voc_FT
    private const val BINS = N_FFT / 2 + 1

    private val ventana = DoubleArray(N_FFT) { .5 - .5 * cos(2 * PI * it / N_FFT) }   // Hann periódica (como PyTorch)

    /**
     * [modelo] recibe [1, 4, 3072, 256] (izq real, izq imag, der real, der imag) y regresa lo mismo, pero solo la voz.
     * [doble] = pasada extra con la señal invertida para quitar el «siseo» del modelo (más lento, más limpio).
     */
    suspend fun separar(pcm: ShortArray, salida: File, doble: Boolean, modelo: (FloatArray) -> FloatArray, avance: (Float) -> Unit) {
        val n = pcm.size / 2
        val relleno = UTIL - n % UTIL
        val total = RECORTE + n + relleno + RECORTE
        val pedazos = (n + relleno) / UTIL
        val fft = Fft3(N_FFT)
        val entrada = FloatArray(4 * DIM_F * DIM_T)
        val negada = if (doble) FloatArray(entrada.size) else null
        // espectro completo de cada canal (para reconstruir)
        val buf = Array(2) { DoubleArray(PEDAZO) }
        val tr = DoubleArray(N_FFT); val ti = DoubleArray(N_FFT)
        val ola = DoubleArray(PEDAZO + N_FFT); val pesos = DoubleArray(PEDAZO + N_FFT)
        // suma de ventana² (igual en todos los pedazos)
        for (t in 0 until DIM_T) for (i in 0 until N_FFT) pesos[t * SALTO + i] += ventana[i] * ventana[i]
        val voz = Array(2) { DoubleArray(UTIL) }

        EscritorWav(salida, 4, SeparadorVoz.TASA).use { wav ->
            for (p in 0 until pedazos) {
                coroutineContext.ensureActive()
                // 1) las muestras de este pedazo (con ceros antes del inicio y después del final)
                val inicio = p * UTIL
                for (ch in 0..1) {
                    val b = buf[ch]
                    for (i in 0 until PEDAZO) {
                        val idx = inicio + i - RECORTE
                        b[i] = if (idx in 0 until n) pcm[idx * 2 + ch] / 32768.0 else 0.0
                    }
                }
                // 2) espectro (centrado, con reflejo en las orillas, como PyTorch)
                for (ch in 0..1) {
                    val b = buf[ch]
                    val baseR = (ch * 2) * DIM_F * DIM_T; val baseI = (ch * 2 + 1) * DIM_F * DIM_T
                    for (t in 0 until DIM_T) {
                        val c0 = t * SALTO - N_FFT / 2
                        for (i in 0 until N_FFT) {
                            var j = c0 + i
                            if (j < 0) j = -j
                            if (j >= PEDAZO) j = 2 * (PEDAZO - 1) - j
                            tr[i] = b[j] * ventana[i]; ti[i] = 0.0
                        }
                        fft.transformar(tr, ti, tr, ti, false)
                        for (f in 0 until DIM_F) {
                            entrada[baseR + f * DIM_T + t] = tr[f].toFloat()
                            entrada[baseI + f * DIM_T + t] = ti[f].toFloat()
                        }
                    }
                }
                avance((p + .15f) / pedazos)
                // 3) la inteligencia artificial encuentra la voz
                var sal = modelo(entrada)
                if (negada != null) {
                    for (i in entrada.indices) negada[i] = -entrada[i]
                    val sal2 = modelo(negada)
                    val prom = FloatArray(sal.size)
                    for (i in prom.indices) prom[i] = (sal[i] - sal2[i]) * .5f
                    sal = prom
                }
                coroutineContext.ensureActive()
                // 4) de regreso a sonido (las frecuencias arriba de 3072 van en cero, como en el original)
                for (ch in 0..1) {
                    java.util.Arrays.fill(ola, 0.0)
                    val baseR = (ch * 2) * DIM_F * DIM_T; val baseI = (ch * 2 + 1) * DIM_F * DIM_T
                    for (t in 0 until DIM_T) {
                        for (f in 0 until BINS) {
                            if (f < DIM_F) { tr[f] = sal[baseR + f * DIM_T + t].toDouble(); ti[f] = sal[baseI + f * DIM_T + t].toDouble() }
                            else { tr[f] = 0.0; ti[f] = 0.0 }
                        }
                        ti[0] = 0.0; ti[N_FFT / 2] = 0.0
                        for (f in 1 until N_FFT / 2) { tr[N_FFT - f] = tr[f]; ti[N_FFT - f] = -ti[f] }
                        fft.transformar(tr, ti, tr, ti, true)
                        val o = t * SALTO
                        for (i in 0 until N_FFT) ola[o + i] += tr[i] * ventana[i]
                    }
                    // quita el centrado (N/2) y el contexto (RECORTE): quedan las muestras útiles
                    val v = voz[ch]
                    for (i in 0 until UTIL) {
                        val k = N_FFT / 2 + RECORTE + i
                        v[i] = ola[k] / pesos[k] * COMPENSAR
                    }
                }
                // 5) se guardan voz y música (= original − voz), 4 canales
                val cuantas = min(UTIL, n - inicio)
                if (cuantas > 0) {
                    val bloque = ShortArray(cuantas * 4)
                    for (i in 0 until cuantas) {
                        val l = pcm[(inicio + i) * 2] / 32768.0; val r = pcm[(inicio + i) * 2 + 1] / 32768.0
                        val vl = voz[0][i]; val vr = voz[1][i]
                        bloque[i * 4] = corto(vl); bloque[i * 4 + 1] = corto(vr)
                        bloque[i * 4 + 2] = corto(l - vl); bloque[i * 4 + 3] = corto(r - vr)
                    }
                    wav.escribir(bloque)
                }
                avance((p + 1f) / pedazos)
            }
        }
    }

    /**
     * Solo mide qué tan fuerte suena la voz en cada momento (para el ADN de los efectos), sin reconstruir el sonido.
     * Regresa la energía de la voz y la de toda la canción, 43 cuadros por segundo (salto de 1024 a 44 100 Hz).
     */
    suspend fun energiaVoz(pcm: ShortArray, modelo: (FloatArray) -> FloatArray, avance: (Float) -> Unit): Pair<FloatArray, FloatArray> {
        val n = pcm.size / 2
        val relleno = UTIL - n % UTIL
        val pedazos = (n + relleno) / UTIL
        val fft = Fft3(N_FFT)
        val entrada = FloatArray(4 * DIM_F * DIM_T)
        val buf = Array(2) { DoubleArray(PEDAZO) }
        val tr = DoubleArray(N_FFT); val ti = DoubleArray(N_FFT)
        val k0 = RECORTE / SALTO; val k1 = k0 + UTIL / SALTO
        val voz = FloatArray(pedazos * (k1 - k0)); val todo = FloatArray(voz.size)
        var o = 0
        for (p in 0 until pedazos) {
            coroutineContext.ensureActive()
            val inicio = p * UTIL
            for (ch in 0..1) {
                val b = buf[ch]
                for (i in 0 until PEDAZO) {
                    val idx = inicio + i - RECORTE
                    b[i] = if (idx in 0 until n) pcm[idx * 2 + ch] / 32768.0 else 0.0
                }
            }
            for (ch in 0..1) {
                val b = buf[ch]
                val baseR = (ch * 2) * DIM_F * DIM_T; val baseI = (ch * 2 + 1) * DIM_F * DIM_T
                for (t in 0 until DIM_T) {
                    val c0 = t * SALTO - N_FFT / 2
                    for (i in 0 until N_FFT) {
                        var j = c0 + i
                        if (j < 0) j = -j
                        if (j >= PEDAZO) j = 2 * (PEDAZO - 1) - j
                        tr[i] = b[j] * ventana[i]; ti[i] = 0.0
                    }
                    fft.transformar(tr, ti, tr, ti, false)
                    for (f in 0 until DIM_F) {
                        entrada[baseR + f * DIM_T + t] = tr[f].toFloat()
                        entrada[baseI + f * DIM_T + t] = ti[f].toFloat()
                    }
                }
            }
            val sal = modelo(entrada)
            for (t in k0 until k1) {
                var ev = 0.0; var et = 0.0
                for (c in 0 until 4) {
                    val base = c * DIM_F * DIM_T + t
                    for (f in 0 until DIM_F) {
                        val a = sal[base + f * DIM_T]; ev += a * a
                        val e = entrada[base + f * DIM_T]; et += e * e
                    }
                }
                voz[o] = ev.toFloat(); todo[o] = et.toFloat(); o++
            }
            avance((p + 1f) / pedazos)
        }
        val cuadros = min(o, n / SALTO)
        return voz.copyOf(cuadros) to todo.copyOf(cuadros)
    }

    private fun corto(x: Double): Short = (x * 32768.0).toInt().coerceIn(-32768, 32767).toShort()
}

/** Un modelo MDX: su tamaño de ventana, cuántas frecuencias ve y si regresa la voz o la música. */
class ModeloMdx(val archivo: String, val nFft: Int, val dimF: Int, val compensar: Double, val daVoz: Boolean) {
    companion object {
        /** UVR-MDX-NET Voc_FT: saca la VOZ. */
        val VOZ_FT = ModeloMdx("voc_ft.onnx", 6144, 3072, 1.021, true)
        /** UVR-MDX-NET Inst_HQ_4: saca la MÚSICA. En pruebas con pistas reales separadas dejó la música más limpia que Voc_FT. */
        val MUSICA_HQ4 = ModeloMdx("inst_hq4.onnx", 5120, 2560, 1.02, false)
    }
    val forma = longArrayOf(1, 4, dimF.toLong(), Mdx.DIM_T.toLong())
}

object MdxV2 {
    /**
     * La voz que encuentra [mo] en toda la canción (estéreo intercalado, 16 bits). Por pedazos de ~5.8 s con
     * contexto a cada lado. Si el modelo regresa la música, la voz es lo que sobra (original − música).
     * [doble] = pasada extra con la señal invertida (quita el siseo del modelo).
     */
    suspend fun voz(pcm: ShortArray, mo: ModeloMdx, doble: Boolean, modelo: (FloatArray) -> FloatArray, avance: (Float) -> Unit): ShortArray {
        val nF = mo.nFft; val dimF = mo.dimF; val T = Mdx.DIM_T; val salto = Mdx.SALTO
        val pedazo = salto * (T - 1); val recorte = nF / 2; val util = pedazo - 2 * recorte
        val bins = nF / 2 + 1
        val ventana = DoubleArray(nF) { .5 - .5 * cos(2 * PI * it / nF) }
        val n = pcm.size / 2
        val pedazos = (n + util - 1) / util
        val fft = Fft3(nF)
        val entrada = FloatArray(4 * dimF * T)
        val negada = if (doble) FloatArray(entrada.size) else null
        val buf = Array(2) { DoubleArray(pedazo) }
        val tr = DoubleArray(nF); val ti = DoubleArray(nF)
        val ola = DoubleArray(pedazo + nF); val pesos = DoubleArray(pedazo + nF)
        for (t in 0 until T) for (i in 0 until nF) pesos[t * salto + i] += ventana[i] * ventana[i]
        val res = ShortArray(pcm.size)
        for (p in 0 until pedazos) {
            coroutineContext.ensureActive()
            val inicio = p * util
            for (ch in 0..1) { val b = buf[ch]; for (i in 0 until pedazo) { val idx = inicio + i - recorte; b[i] = if (idx in 0 until n) pcm[idx * 2 + ch] / 32768.0 else 0.0 } }
            for (ch in 0..1) {
                val b = buf[ch]; val baseR = (ch * 2) * dimF * T; val baseI = (ch * 2 + 1) * dimF * T
                for (t in 0 until T) {
                    val c0 = t * salto - nF / 2
                    for (i in 0 until nF) { var j = c0 + i; if (j < 0) j = -j; if (j >= pedazo) j = 2 * (pedazo - 1) - j; tr[i] = b[j] * ventana[i]; ti[i] = 0.0 }
                    fft.transformar(tr, ti, tr, ti, false)
                    for (f in 0 until dimF) { entrada[baseR + f * T + t] = tr[f].toFloat(); entrada[baseI + f * T + t] = ti[f].toFloat() }
                }
            }
            avance((p + .15f) / pedazos)
            var sal = modelo(entrada)
            if (negada != null) {
                for (i in entrada.indices) negada[i] = -entrada[i]
                val sal2 = modelo(negada)
                val prom = FloatArray(sal.size); for (i in prom.indices) prom[i] = (sal[i] - sal2[i]) * .5f; sal = prom
            }
            coroutineContext.ensureActive()
            val cuantas = min(util, n - inicio)
            for (ch in 0..1) {
                java.util.Arrays.fill(ola, 0.0)
                val baseR = (ch * 2) * dimF * T; val baseI = (ch * 2 + 1) * dimF * T
                for (t in 0 until T) {
                    for (f in 0 until bins) { if (f < dimF) { tr[f] = sal[baseR + f * T + t].toDouble(); ti[f] = sal[baseI + f * T + t].toDouble() } else { tr[f] = 0.0; ti[f] = 0.0 } }
                    ti[0] = 0.0; ti[nF / 2] = 0.0
                    for (f in 1 until nF / 2) { tr[nF - f] = tr[f]; ti[nF - f] = -ti[f] }
                    fft.transformar(tr, ti, tr, ti, true)
                    val o = t * salto
                    for (i in 0 until nF) ola[o + i] += tr[i] * ventana[i]
                }
                for (i in 0 until cuantas) {
                    val k = nF / 2 + recorte + i
                    val est = ola[k] / pesos[k] * mo.compensar
                    val orig = pcm[(inicio + i) * 2 + ch] / 32768.0
                    val v = if (mo.daVoz) est else orig - est
                    res[(inicio + i) * 2 + ch] = (v * 32768.0).toInt().coerceIn(-32768, 32767).toShort()
                }
            }
            avance((p + 1f) / pedazos)
        }
        return res
    }

    /** Guarda el karaoke: voz (mezcla de las que haya, con sus pesos) y música = original − voz, en 4 canales. */
    fun escribir(pcm: ShortArray, voces: List<ShortArray>, salida: File, pesos: List<Float> = List(voces.size) { 1f / voces.size }) {
        EscritorWav(salida, 4, SeparadorVoz.TASA).use { wav ->
            val n = pcm.size / 2; val bloque = 8192
            var i0 = 0
            while (i0 < n) {
                val c = min(bloque, n - i0)
                val out = ShortArray(c * 4)
                for (i in 0 until c) for (ch in 0..1) {
                    var v = 0f
                    for (q in voces.indices) v += voces[q][(i0 + i) * 2 + ch] * pesos[q]
                    val voz = v.toInt()
                    val orig = pcm[(i0 + i) * 2 + ch].toInt()
                    out[i * 4 + ch] = voz.coerceIn(-32768, 32767).toShort()
                    out[i * 4 + 2 + ch] = (orig - voz).coerceIn(-32768, 32767).toShort()
                }
                wav.escribir(out); i0 += c
            }
        }
    }
}

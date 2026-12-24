package com.vidayretiroconh.jubimusica.data

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Huella de sonido: un resumen del audio (32 bits cada 11.6 ms) que es igual para la misma grabación
 * aunque el archivo tenga otro nombre, otro formato, otra calidad o le hayan cortado el inicio.
 * Así la app reconoce canciones repetidas. Todo se calcula en el celular, sin internet.
 * (Método clásico de huellas de audio: diferencias de energía entre bandas vecinas y entre momentos.)
 */
object Huella {
    const val PASO_MS = 11.6
    private const val N = 2048
    private const val BANDAS = 33
    private const val SEGUNDOS = 120

    data class Coincidencia(val parecido: Float, val desfaseMs: Long)

    private fun archivo(ctx: Context, id: String) = File(File(ctx.filesDir, "huellas").apply { mkdirs() }, "$id.bin")

    fun guardar(ctx: Context, id: String, h: IntArray) = runCatching {
        DataOutputStream(archivo(ctx, id).outputStream().buffered()).use { o -> o.writeInt(h.size); h.forEach { o.writeInt(it) } }
    }

    fun leer(ctx: Context, id: String): IntArray? = runCatching {
        val f = archivo(ctx, id)
        if (!f.exists()) return null
        DataInputStream(f.inputStream().buffered()).use { i -> IntArray(i.readInt()) { i.readInt() } }
    }.getOrNull()

    fun borrar(ctx: Context, id: String) { archivo(ctx, id).delete() }

    /** Calcula la huella de los primeros [SEGUNDOS] segundos del audio (de una canción o un video). */
    fun calcular(ctx: Context, uri: Uri): IntArray? = calcularCon(ctx, uri).first

    /** La huella y, de paso, el ritmo y la energía de la canción (para las mezclas automáticas). */
    fun calcularCon(ctx: Context, uri: Uri): Pair<IntArray?, Analisis?> {
        val (crudo, tasaOriginal) = decodificarMono(ctx, uri) ?: return null to null
        if (crudo.size < tasaOriginal * 5) return null to null
        // se baja a ~5.5 kHz (con filtro, sin «ecos» falsos): ahí viven las bandas de 300 a 2000 Hz
        val d = max(1, Math.round(tasaOriginal / 5512.5).toInt())
        val pcm = diezmar(crudo, d)
        val tasa = tasaOriginal.toFloat() / d
        val analisis = runCatching { Organizador.analizar(pcm, tasa) }.getOrNull()
        val salto = max(1, Math.round(tasa * .0116f))
        val cuadros = (pcm.size - N) / salto
        if (cuadros < 300) return null to analisis
        val ventana = FloatArray(N) { (.5 - .5 * cos(2 * PI * it / N)).toFloat() }
        // 34 bordes de banda entre 300 y 2000 Hz (escala logarítmica)
        val bordes = IntArray(BANDAS + 1) { b -> (300.0 * (2000.0 / 300.0).pow(b / BANDAS.toDouble()) * N / tasa).toInt().coerceIn(1, N / 2 - 1) }
        val re = FloatArray(N); val im = FloatArray(N)
        val antes = FloatArray(BANDAS); val ahora = FloatArray(BANDAS)
        val h = IntArray(cuadros)
        for (c in 0 until cuadros) {
            val o = c * salto
            for (i in 0 until N) { re[i] = pcm[o + i] * ventana[i]; im[i] = 0f }
            fft(re, im)
            for (b in 0 until BANDAS) {
                var e = 0f
                for (k in bordes[b] until max(bordes[b] + 1, bordes[b + 1])) e += re[k] * re[k] + im[k] * im[k]
                ahora[b] = ln(1e-9f + e)
            }
            var bits = 0
            for (b in 0 until 32) {
                val dd = (ahora[b] - ahora[b + 1]) - (antes[b] - antes[b + 1])
                if (dd > 0) bits = bits or (1 shl b)
            }
            h[c] = bits
            System.arraycopy(ahora, 0, antes, 0, BANDAS)
        }
        return (if (h.size > 1) h.copyOfRange(1, h.size) else h) to analisis
    }

    /** Filtro pasa-bajos (63 coeficientes) y se queda con una de cada [d] muestras. */
    private fun diezmar(x: FloatArray, d: Int): FloatArray {
        if (d <= 1) return x
        val m = 63; val corte = .9 / d
        val c = FloatArray(m) { n ->
            val k = n - (m - 1) / 2.0
            val s = if (k == 0.0) corte else sin(PI * corte * k) / (PI * k)
            (s * (.54 - .46 * cos(2 * PI * n / (m - 1)))).toFloat()
        }
        val suma = c.sum(); for (i in c.indices) c[i] /= suma
        val n = x.size / d
        val y = FloatArray(n)
        for (i in 0 until n) {
            val centro = i * d
            var acc = 0f
            for (k in 0 until m) { val j = centro + k - (m - 1) / 2; if (j >= 0 && j < x.size) acc += x[j] * c[k] }
            y[i] = acc
        }
        return y
    }

    /**
     * ¿Es la misma grabación? Toma 3 pedazos de 3 segundos de [nueva] y los busca en [vieja]
     * (en cualquier momento, así se encuentra aunque una tenga el intro cortado).
     * Devuelve qué tanto se parecen (1 = idénticas) y cuánto está recorrida una de otra; null si no es la misma.
     */
    fun comparar(nueva: IntArray, vieja: IntArray): Coincidencia? {
        val largo = 256
        if (nueva.size < largo * 2 || vieja.size < largo * 2) return null
        val posiciones = listOf(.45f, .25f, .7f).map { (it * (nueva.size - largo)).toInt() }
        val resultados = ArrayList<Pair<Float, Int>>()
        for ((k, p) in posiciones.withIndex()) {
            var mejor = 1f; var mejorD = 0
            var d = 0
            while (d + largo <= vieja.size) {
                var dif = 0
                var i = 0
                while (i < largo) { dif += Integer.bitCount(nueva[p + i] xor vieja[d + i]); i++; if (i == 64 && dif > 64 * 32 * .42f) break }
                val ber = dif / (i * 32f)
                if (i == largo && ber < mejor) { mejor = ber; mejorD = d - p }
                d++
            }
            resultados += mejor to mejorD
            // el primer pedazo decide si vale la pena seguir
            if (k == 0 && mejor > .33f) return null
        }
        val bers = resultados.map { it.first }.sorted()
        val mediana = bers[1]
        // los pedazos que coinciden deben estar recorridos lo mismo (es la misma grabación, no solo el mismo coro)
        val buenos = resultados.filter { it.first < .3f }
        if (mediana > .3f || buenos.size < 2) return null
        val desfases = buenos.map { it.second }.sorted()
        if (desfases.last() - desfases.first() > 6) return null
        return Coincidencia(1f - mediana, (desfases[desfases.size / 2] * PASO_MS).toLong())
    }

    private fun fft(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) { val t = re[i]; re[i] = re[j]; re[j] = t }
        }
        var largo = 2
        while (largo <= n) {
            val ang = -2.0 * PI / largo
            val wr = cos(ang).toFloat(); val wi = sin(ang).toFloat()
            var i = 0
            while (i < n) {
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
    }

    /** Audio en mono (los primeros [SEGUNDOS] s), a su frecuencia original. */
    private fun decodificarMono(ctx: Context, uri: Uri): Pair<FloatArray, Int>? {
        val ex = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            ex.setDataSource(ctx, uri, null)
            val pista = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true } ?: return null
            ex.selectTrack(pista)
            val fmt = ex.getTrackFormat(pista)
            codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(fmt, null, null, 0)
            codec.start()
            var tasa = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var canales = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var flotante = false
            val maxMuestras = tasa * SEGUNDOS
            var datos = FloatArray(maxMuestras); var usados = 0
            val info = MediaCodec.BufferInfo()
            var finEntrada = false; var finSalida = false
            while (!finSalida && usados < datos.size) {
                if (!finEntrada) {
                    val i = codec.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val buf = codec.getInputBuffer(i)!!
                        val leidos = ex.readSampleData(buf, 0)
                        if (leidos < 0) { codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); finEntrada = true }
                        else { codec.queueInputBuffer(i, 0, leidos, ex.sampleTime, 0); ex.advance() }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 10_000)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val f = codec.outputFormat
                    val nueva = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    if (nueva != tasa) { tasa = nueva; if (usados == 0) datos = FloatArray(tasa * SEGUNDOS) }
                    canales = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    flotante = f.containsKey(MediaFormat.KEY_PCM_ENCODING) && f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                } else if (o >= 0) {
                    val b = codec.getOutputBuffer(o)!!.order(ByteOrder.nativeOrder())
                    b.position(info.offset); b.limit(info.offset + info.size)
                    val cuadros = info.size / ((if (flotante) 4 else 2) * max(1, canales))
                    for (q in 0 until cuadros) {
                        var s = 0f
                        for (c in 0 until canales) s += if (flotante) b.float else b.short / 32768f
                        if (usados < datos.size) datos[usados++] = s / max(1, canales)
                    }
                    codec.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) finSalida = true
                }
            }
            return datos.copyOf(usados) to tasa
        } catch (e: Exception) {
            return null
        } finally {
            runCatching { codec?.stop() }; runCatching { codec?.release() }; ex.release()
        }
    }

    @Suppress("unused") private fun rms(x: FloatArray) = sqrt(x.fold(0f) { a, v -> a + v * v } / max(1, x.size)).let { min(1f, it) }
}

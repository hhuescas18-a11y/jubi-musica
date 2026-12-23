package com.vidayretiroconh.jubimusica.data

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.job
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Karaoke con IA, dentro del celular y sin internet:
 * el modelo Spleeter (de Deezer, licencia MIT; versión ONNX de sherpa-onnx) separa la VOZ de la MÚSICA.
 * El resultado se guarda en un solo archivo de 4 canales (voz izq, voz der, música izq, música der),
 * así al escucharlo se mezclan en vivo con dos barras, siempre perfectamente juntas.
 */
object SeparadorVoz {
    const val TASA = 44100
    private const val CUADROS = 512     // cuadros por pedazo (lo que pide el modelo)
    private const val BINS_MODELO = 1024

    fun carpeta(ctx: Context): File = (ctx.getExternalFilesDir("karaoke") ?: File(ctx.filesDir, "karaoke")).apply { mkdirs() }
    fun archivo(ctx: Context, id: String) = File(carpeta(ctx), "$id.wav")
    fun listo(ctx: Context, id: String) = archivo(ctx, id).let { it.exists() && it.length() > 1000 }
    fun espacioUsado(ctx: Context): Pair<Int, Long> = carpeta(ctx).listFiles { f -> f.name.endsWith(".wav") }
        ?.let { l -> l.size to l.sumOf { it.length() } } ?: (0 to 0L)
    fun borrar(ctx: Context, id: String) = archivo(ctx, id).delete()
    fun borrarTodo(ctx: Context) = carpeta(ctx).listFiles()?.forEach { it.delete() }

    /**
     * Prepara el karaoke de una canción. [progreso] recibe la etapa y el avance de 0 a 1.
     * Devuelve un mensaje de error o null si todo salió bien.
     */
    suspend fun preparar(ctx: Context, mediaUri: String, id: String, progreso: (String, Float) -> Unit): String? = withContext(Dispatchers.Default) {
        progreso("Leyendo la canción", 0f)
        val pcm = try {
            decodificar(ctx, Uri.parse(mediaUri)) { f -> progreso("Leyendo la canción", f * .12f) }
        } catch (e: OutOfMemoryError) {
            return@withContext "La canción es demasiado larga para separarla en este celular."
        } ?: return@withContext "No pude leer el sonido de esta canción."
        if (pcm.size < 2 * 8192) return@withContext "La canción es demasiado corta."
        coroutineContext.ensureActive()
        progreso("Despertando la inteligencia artificial", .12f)
        val env = OrtEnvironment.getEnvironment()
        val opciones = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(max(2, min(4, Runtime.getRuntime().availableProcessors() - 2)))
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        }
        val voz = runCatching { env.createSession(ctx.assets.open("spleeter/vocals.onnx").use { it.readBytes() }, opciones) }.getOrNull()
            ?: return@withContext "Falta el modelo de voz dentro de la app."
        val musica = runCatching { env.createSession(ctx.assets.open("spleeter/accompaniment.onnx").use { it.readBytes() }, opciones) }.getOrNull()
            ?: run { voz.close(); return@withContext "Falta el modelo de música dentro de la app." }
        val tmp = File(carpeta(ctx), "$id.tmp")
        val trabajo = coroutineContext.job
        try {
            separar(pcm, tmp, { x -> correr(env, voz, x) }, { x -> correr(env, musica, x) }) { f ->
                trabajo.ensureActive() // si tocas «Detener», se para aquí mismo
                progreso("Separando la voz de la música", .12f + f * .86f)
            }
            val final = archivo(ctx, id)
            final.delete()
            if (!tmp.renameTo(final)) return@withContext "No pude guardar el karaoke."
            progreso("¡Listo!", 1f)
            null
        } catch (e: OutOfMemoryError) {
            "La canción es demasiado larga para separarla en este celular."
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            "No se pudo separar esta canción (${e.javaClass.simpleName})."
        } finally {
            tmp.delete(); voz.close(); musica.close()
        }
    }

    private fun correr(env: OrtEnvironment, s: OrtSession, x: FloatArray): FloatArray {
        val nombre = s.inputNames.first()
        OnnxTensor.createTensor(env, FloatBuffer.wrap(x), longArrayOf(2, 1, CUADROS.toLong(), BINS_MODELO.toLong())).use { t ->
            s.run(mapOf(nombre to t)).use { r ->
                val fb = (r[0] as OnnxTensor).floatBuffer
                val out = FloatArray(fb.remaining()); fb.get(out); return out
            }
        }
    }

    /**
     * El corazón: espectro → modelo → máscaras → de regreso a sonido, por pedazos de ~12 segundos
     * (así no se acaba la memoria). [modeloVoz] y [modeloMusica] reciben [2, 1, 512, 1024] magnitudes.
     * Es público para poder probarlo sin el modelo.
     */
    suspend fun separar(pcm: ShortArray, salida: File, modeloVoz: (FloatArray) -> FloatArray, modeloMusica: (FloatArray) -> FloatArray, avance: (Float) -> Unit) {
        val st = Stft()
        val nFft = st.nFft; val salto = st.salto; val bins = st.bins
        val n = pcm.size / 2
        val totalCuadros = if (n <= nFft) 1 else 1 + ceil((n - nFft).toDouble() / salto).toInt()
        val pedazos = ceil(totalCuadros / CUADROS.toDouble()).toInt()
        val re = Array(2) { FloatArray(CUADROS * bins) }
        val im = Array(2) { FloatArray(CUADROS * bins) }
        val entrada = FloatArray(2 * CUADROS * BINS_MODELO)
        val largo = CUADROS * salto + nFft
        val acum = Array(2) { Array(2) { FloatArray(largo) } } // [voz/música][canal]
        val pesos = FloatArray(largo)
        val tmpRe = FloatArray(bins); val tmpIm = FloatArray(bins); val cuadro = FloatArray(nFft)
        val v2 = st.ventana.map { it * it }.toFloatArray()

        EscritorWav(salida, 4, TASA).use { wav ->
            for (k in 0 until pedazos) {
                coroutineContext.ensureActive()
                val m = min(CUADROS, totalCuadros - k * CUADROS)
                entrada.fill(0f)
                for (ch in 0..1) {
                    for (j in 0 until m) {
                        val inicio = (k * CUADROS + j) * salto
                        st.cuadro({ idx -> if (idx < n) pcm[idx * 2 + ch] / 32768f else 0f }, inicio, re[ch], im[ch], j * bins)
                        val base = ch * CUADROS * BINS_MODELO + j * BINS_MODELO
                        val b0 = j * bins
                        for (b in 0 until BINS_MODELO) {
                            val r = re[ch][b0 + b]; val i = im[ch][b0 + b]
                            entrada[base + b] = sqrt(r * r + i * i)
                        }
                    }
                }
                val ev = modeloVoz(entrada)
                val em = modeloMusica(entrada)
                // máscaras suaves (cuánto de cada frecuencia es voz y cuánto música)
                for (ch in 0..1) for (j in 0 until m) {
                    val base = ch * CUADROS * BINS_MODELO + j * BINS_MODELO
                    val b0 = j * bins
                    var promV = 0f; var promM = 0f
                    for (s in 0..1) {
                        for (b in 0 until bins) {
                            val mask: Float = if (b < BINS_MODELO) {
                                val vv = ev[base + b] * ev[base + b]; val mm = em[base + b] * em[base + b]
                                val suma = vv + mm + 1e-10f
                                val x = if (s == 0) (vv + 5e-11f) / suma else (mm + 5e-11f) / suma
                                if (b >= 900) { if (s == 0) promV += x else promM += x }
                                x
                            } else (if (s == 0) promV else promM) / 124f // arriba de 11 kHz: la máscara promedio de lo más agudo
                            tmpRe[b] = re[ch][b0 + b] * mask
                            tmpIm[b] = im[ch][b0 + b] * mask
                        }
                        st.inversa(tmpRe, tmpIm, 0, cuadro)
                        val dest = acum[s][ch]
                        val p = j * salto
                        for (i in 0 until nFft) dest[p + i] += cuadro[i]
                    }
                    if (ch == 0) { val p = j * salto; for (i in 0 until nFft) pesos[p + i] += v2[i] }
                }
                // lo que ya no recibirá más cuadros se escribe
                val listos = if (k == pedazos - 1) min(largo, n - k * CUADROS * salto) else CUADROS * salto
                val bloque = ShortArray(listos * 4)
                for (i in 0 until listos) {
                    val w = max(pesos[i], .1f)
                    bloque[i * 4] = aCorto(acum[0][0][i] / w)
                    bloque[i * 4 + 1] = aCorto(acum[0][1][i] / w)
                    bloque[i * 4 + 2] = aCorto(acum[1][0][i] / w)
                    bloque[i * 4 + 3] = aCorto(acum[1][1][i] / w)
                }
                wav.escribir(bloque)
                // se recorre la memoria para el siguiente pedazo
                val corrido = CUADROS * salto
                for (s in 0..1) for (ch in 0..1) {
                    val a = acum[s][ch]
                    System.arraycopy(a, corrido, a, 0, largo - corrido); a.fill(0f, largo - corrido, largo)
                }
                System.arraycopy(pesos, corrido, pesos, 0, largo - corrido); pesos.fill(0f, largo - corrido, largo)
                avance((k + 1f) / pedazos)
            }
        }
    }

    private fun aCorto(x: Float): Short = (x * 32767f).toInt().coerceIn(-32768, 32767).toShort()

    /** Decodifica el audio (de una canción o video) a PCM estéreo de 16 bits a 44 100 Hz. */
    fun decodificar(ctx: Context, uri: Uri, avance: (Float) -> Unit): ShortArray? {
        val ex = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            ex.setDataSource(ctx, uri, null)
            val pista = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true } ?: return null
            ex.selectTrack(pista)
            val fmt = ex.getTrackFormat(pista)
            val dur = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else 0L
            codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(fmt, null, null, 0)
            codec.start()
            var tasa = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var canales = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var flotante = false
            // se aparta la memoria de una vez (según la duración) para no duplicarla al crecer
            var datos = ShortArray(if (dur > 0) (dur / 1_000_000.0 * tasa * 2 * 1.03).toInt() + 8192 else 1 shl 20); var usados = 0
            val info = MediaCodec.BufferInfo()
            var finEntrada = false; var finSalida = false
            while (!finSalida) {
                if (!finEntrada) {
                    val i = codec.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val buf = codec.getInputBuffer(i)!!
                        val leidos = ex.readSampleData(buf, 0)
                        if (leidos < 0) { codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); finEntrada = true }
                        else { codec.queueInputBuffer(i, 0, leidos, ex.sampleTime, 0); if (dur > 0) avance((ex.sampleTime.toFloat() / dur).coerceIn(0f, 1f)); ex.advance() }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 10_000)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val f = codec.outputFormat
                    tasa = f.getInteger(MediaFormat.KEY_SAMPLE_RATE); canales = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    flotante = f.containsKey(MediaFormat.KEY_PCM_ENCODING) && f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                } else if (o >= 0) {
                    val b = codec.getOutputBuffer(o)!!.order(ByteOrder.nativeOrder())
                    b.position(info.offset); b.limit(info.offset + info.size)
                    val cuadros = info.size / ((if (flotante) 4 else 2) * canales)
                    if (usados + cuadros * 2 > datos.size) datos = datos.copyOf(max(datos.size * 2, usados + cuadros * 2))
                    for (q in 0 until cuadros) {
                        var l = 0f; var r = 0f
                        for (c in 0 until canales) {
                            val x = if (flotante) b.float else b.short / 32768f
                            if (c == 0) l = x else if (c == 1) r = x
                        }
                        if (canales == 1) r = l
                        datos[usados++] = (l * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                        datos[usados++] = (r * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                    }
                    codec.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) finSalida = true
                }
            }
            val pcm = datos.copyOf(usados)
            return if (tasa == TASA) pcm else remuestrear(pcm, tasa, TASA)
        } catch (e: Exception) {
            return null
        } finally {
            runCatching { codec?.stop() }; runCatching { codec?.release() }; ex.release()
        }
    }

    /** Cambia la frecuencia de muestreo (p. ej. 48 000 → 44 100) con interpolación lineal. */
    private fun remuestrear(pcm: ShortArray, de: Int, a: Int): ShortArray {
        val n = pcm.size / 2
        val m = (n.toLong() * a / de).toInt()
        val r = ShortArray(m * 2)
        val paso = de.toDouble() / a
        for (i in 0 until m) {
            val x = i * paso; val k = x.toInt(); val f = (x - k).toFloat()
            val k2 = min(k + 1, n - 1)
            for (c in 0..1) r[i * 2 + c] = (pcm[k * 2 + c] * (1 - f) + pcm[k2 * 2 + c] * f).toInt().toShort()
        }
        return r
    }
}

/** Escribe un WAV de 16 bits con varios canales; la cabecera se corrige al cerrar. */
class EscritorWav(private val archivo: File, private val canales: Int, private val tasa: Int) : AutoCloseable {
    private val salida = BufferedOutputStream(FileOutputStream(archivo), 1 shl 16)
    private var bytes = 0L
    init { salida.write(cabecera(0)) }

    fun escribir(muestras: ShortArray) {
        val b = ByteBuffer.allocate(muestras.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        b.asShortBuffer().put(muestras)
        salida.write(b.array())
        bytes += muestras.size * 2L
    }

    private fun cabecera(datos: Long): ByteArray = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
        put("RIFF".toByteArray()); putInt((36 + datos).toInt()); put("WAVE".toByteArray())
        put("fmt ".toByteArray()); putInt(16); putShort(1); putShort(canales.toShort()); putInt(tasa)
        putInt(tasa * canales * 2); putShort((canales * 2).toShort()); putShort(16)
        put("data".toByteArray()); putInt(datos.toInt())
    }.array()

    override fun close() {
        salida.close()
        RandomAccessFile(archivo, "rw").use { it.seek(0); it.write(cabecera(bytes)) }
    }
}

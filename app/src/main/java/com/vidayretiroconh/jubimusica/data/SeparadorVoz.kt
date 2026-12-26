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
 * el modelo UVR-MDX-NET Voc_FT (ver [Mdx]) separa la VOZ de la MÚSICA.
 * El resultado se guarda en un solo archivo de 4 canales (voz izq, voz der, música izq, música der),
 * así al escucharlo se mezclan en vivo con dos barras, siempre perfectamente juntas.
 */
object SeparadorVoz {
    const val TASA = 44100

    fun carpeta(ctx: Context): File = (ctx.getExternalFilesDir("karaoke") ?: File(ctx.filesDir, "karaoke")).apply { mkdirs() }
    fun archivo(ctx: Context, id: String) = File(carpeta(ctx), "$id.wav")
    fun listo(ctx: Context, id: String) = archivo(ctx, id).let { it.exists() && it.length() > 1000 }
    fun espacioUsado(ctx: Context): Pair<Int, Long> = carpeta(ctx).listFiles { f -> f.name.endsWith(".wav") }
        ?.let { l -> l.size to l.sumOf { it.length() } } ?: (0 to 0L)
    fun borrar(ctx: Context, id: String) { File(carpeta(ctx), "$id.v2").delete(); archivo(ctx, id).delete() }
    /** ¿Se hizo con la IA nueva (Inst_HQ_4)? Las de antes se pueden rehacer más finas. */
    fun esNueva(ctx: Context, id: String) = File(carpeta(ctx), "$id.v2").exists()
    fun borrarTodo(ctx: Context) = carpeta(ctx).listFiles()?.forEach { it.delete() }

    /**
     * Motor de la IA: el procesador (con los hilos que el celular puede dar sin trabarse) o, si el celular lo tiene,
     * su chip de inteligencia artificial (NNAPI). (El acelerado XNNPACK se probó y gastaba demasiada memoria: se quitó.)
     */
    private fun abrir(env: OrtEnvironment, ruta: File, chip: Boolean = false): OrtSession? = runCatching {
        val nucleos = Runtime.getRuntime().availableProcessors()
        val opciones = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(min(6, max(2, nucleos - 2)))
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            runCatching { setMemoryPatternOptimization(true) }
            // con el chip: en precisión completa (FP32), para que salga igual de fino que con el procesador
            if (chip) addNnapi()
        }
        env.createSession(ruta.absolutePath, opciones)
    }.getOrNull()

    private fun correr(env: OrtEnvironment, s: OrtSession, x: FloatArray, forma: LongArray): FloatArray =
        OnnxTensor.createTensor(env, FloatBuffer.wrap(x), forma).use { t ->
            s.run(mapOf(s.inputNames.first() to t)).use { r -> val fb = (r[0] as OnnxTensor).floatBuffer; FloatArray(fb.remaining()).also { fb.get(it) } }
        }

    private val esEmulador = android.os.Build.FINGERPRINT.contains("generic") || android.os.Build.HARDWARE.contains("ranchu") || android.os.Build.HARDWARE.contains("goldfish")

    /** Lo que se midió en TU celular: qué motor se usa y cuánto más rápido es (para decirlo con la verdad). */
    data class Medicion(val chip: Boolean, val msProcesador: Long, val msChip: Long)
    fun medicion(ctx: Context): Medicion? {
        val p = ctx.getSharedPreferences("motor_ia", Context.MODE_PRIVATE)
        val m = p.getInt("motor_v1", -1); if (m < 0) return null
        return Medicion(m == 1, p.getLong("ms_cpu", 0), p.getLong("ms_chip", 0))
    }

    /**
     * La primera vez se mide en TU celular: el mismo pedazo de canción con el procesador y con el chip de IA.
     * Se queda el chip solo si de verdad es más rápido Y sale igual (diferencia menor al 1 %). Si no, el procesador.
     */
    private fun calibrar(ctx: Context, env: OrtEnvironment, ruta: File, cpu: OrtSession, x: FloatArray, forma: LongArray): Pair<OrtSession, FloatArray> {
        val prefs = ctx.getSharedPreferences("motor_ia", Context.MODE_PRIVATE)
        val t0 = android.os.SystemClock.elapsedRealtime()
        val r1 = correr(env, cpu, x, forma)
        val msCpu = android.os.SystemClock.elapsedRealtime() - t0
        var elegida = cpu; var msChip = 0L; var usaChip = false
        if (!esEmulador && android.os.Build.VERSION.SDK_INT >= 27) {
            val nn = abrir(env, ruta, chip = true)
            if (nn != null) runCatching {
                correr(env, nn, x, forma)                       // la primera vez el chip se prepara (no cuenta)
                val t1 = android.os.SystemClock.elapsedRealtime()
                val r2 = correr(env, nn, x, forma)
                msChip = android.os.SystemClock.elapsedRealtime() - t1
                var dif = 0.0; var tot = 0.0
                for (i in r1.indices step 7) { dif += kotlin.math.abs(r1[i] - r2[i]); tot += kotlin.math.abs(r1[i]) }
                if (dif / max(tot, 1e-9) < .01 && msChip < msCpu * .85) { usaChip = true; elegida = nn }
            }
            if (!usaChip) runCatching { nn?.close() }
        }
        prefs.edit().putInt("motor_v1", if (usaChip) 1 else 0).putLong("ms_cpu", msCpu).putLong("ms_chip", msChip).apply()
        if (usaChip) runCatching { cpu.close() }
        return elegida to r1
    }

    /** El modelo va dentro de la app; la primera vez se copia a una carpeta privada para abrirlo sin gastar memoria. */
    private fun rutaModelo(ctx: Context, archivo: String = "voc_ft.onnx"): File? = runCatching {
        val destino = File(ctx.noBackupFilesDir, archivo)
        val tam = ctx.assets.openFd("mdx/$archivo").use { it.length }
        if (!destino.exists() || destino.length() != tam) {
            val tmp = File(ctx.noBackupFilesDir, "$archivo.tmp")
            ctx.assets.open("mdx/$archivo").use { e -> FileOutputStream(tmp).use { s -> e.copyTo(s, 1 shl 16) } }
            tmp.renameTo(destino)
        }
        destino
    }.getOrNull()

    /**
     * Prepara el karaoke de una canción. [progreso] recibe la etapa y el avance de 0 a 1.
     * Normal: el modelo de MÚSICA (Inst_HQ_4), el que dejó la música más limpia en las pruebas.
     * [doble] = calidad máxima: además el modelo de VOZ (Voc_FT) y se promedian los dos (tarda como el doble).
     * Devuelve un mensaje de error o null si todo salió bien.
     */
    suspend fun preparar(ctx: Context, mediaUri: String, id: String, doble: Boolean = false, progreso: (String, Float) -> Unit): String? = withContext(Dispatchers.Default) {
        progreso("Leyendo la canción", 0f)
        val pcm = try {
            decodificar(ctx, Uri.parse(mediaUri)) { f -> progreso("Leyendo la canción", f * .08f) }
        } catch (e: OutOfMemoryError) {
            return@withContext "La canción es demasiado larga para separarla en este celular."
        } ?: return@withContext "No pude leer el sonido de esta canción."
        if (pcm.size < 2 * 8192) return@withContext "La canción es demasiado corta."
        coroutineContext.ensureActive()
        progreso("Despertando la inteligencia artificial", .08f)
        val modelos = if (doble) listOf(ModeloMdx.MUSICA_HQ4, ModeloMdx.VOZ_FT) else listOf(ModeloMdx.MUSICA_HQ4)
        val env = OrtEnvironment.getEnvironment()
        val tmp = File(carpeta(ctx), "$id.tmp")
        val trabajo = coroutineContext.job
        val voces = ArrayList<ShortArray>()
        var sesion: OrtSession? = null
        try {
            modelos.forEachIndexed { k, mo ->
                val ruta = rutaModelo(ctx, mo.archivo) ?: return@withContext "Falta el modelo de voz dentro de la app."
                val medido = medicion(ctx)
                sesion = (if (medido?.chip == true) abrir(env, ruta, chip = true) else null) ?: abrir(env, ruta) ?: return@withContext "No se pudo abrir el modelo de voz."
                var porCalibrar = medido == null && k == 0
                val etapa = if (modelos.size == 1) "Separando la voz de la música" else "Separando la voz de la música (${k + 1} de ${modelos.size})"
                voces += MdxV2.voz(pcm, mo, false, { x ->
                    trabajo.ensureActive()
                    if (porCalibrar) {
                        porCalibrar = false
                        val (s2, r) = calibrar(ctx, env, ruta, sesion!!, x, mo.forma); sesion = s2; r
                    } else correr(env, sesion!!, x, mo.forma)
                }) { f ->
                    trabajo.ensureActive() // si tocas «Detener», se para aquí mismo
                    progreso(etapa, .08f + (k + f) / modelos.size * .88f)
                }
                runCatching { sesion?.close() }; sesion = null
            }
            progreso("Guardando", .97f)
            // pesos medidos con pistas de estudio reales: 80 % la IA de música y 20 % la de voz fue lo más fino
            MdxV2.escribir(pcm, voces, tmp, if (voces.size == 2) listOf(.8f, .2f) else listOf(1f))
            val final = archivo(ctx, id)
            final.delete()
            if (!tmp.renameTo(final)) return@withContext "No pude guardar el karaoke."
            runCatching { File(carpeta(ctx), "$id.v2").writeText(if (doble) "maxima" else "normal") }
            progreso("¡Listo!", 1f)
            null
        } catch (e: OutOfMemoryError) {
            "La canción es demasiado larga para separarla en este celular."
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            "No se pudo separar esta canción (${e.javaClass.simpleName})."
        } finally {
            tmp.delete(); runCatching { sesion?.close() }
        }
    }

    /** Fuerza de la voz momento a momento (para el ADN de los efectos). Null si no se pudo. */
    suspend fun energiaVoz(ctx: Context, pcm: ShortArray): Pair<FloatArray, FloatArray>? = withContext(Dispatchers.Default) {
        val ruta = rutaModelo(ctx) ?: return@withContext null
        val env = OrtEnvironment.getEnvironment()
        val sesion = abrir(env, ruta) ?: return@withContext null
        val nombre = sesion.inputNames.first()
        val forma = longArrayOf(1, 4, Mdx.DIM_F.toLong(), Mdx.DIM_T.toLong())
        try {
            Mdx.energiaVoz(pcm, { x ->
                OnnxTensor.createTensor(env, FloatBuffer.wrap(x), forma).use { t ->
                    sesion.run(mapOf(nombre to t)).use { r ->
                        val fb = (r[0] as OnnxTensor).floatBuffer
                        FloatArray(fb.remaining()).also { fb.get(it) }
                    }
                }
            }) {}
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            null
        } finally {
            sesion.close()
        }
    }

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

    /** Cambia la frecuencia de muestreo (p. ej. 48 000 → 44 100) con un filtro sinc de alta calidad (sin «metalizar» el sonido). */
    private fun remuestrear(pcm: ShortArray, de: Int, a: Int): ShortArray {
        val n = pcm.size / 2
        val m = (n.toLong() * a / de).toInt()
        val r = ShortArray(m * 2)
        val paso = de.toDouble() / a
        val corte = min(1.0, a.toDouble() / de) * .97
        val lado = 24
        // tabla del filtro (sinc con ventana de Blackman), 256 fases entre muestra y muestra
        val fases = 256
        val tabla = FloatArray((2 * lado) * (fases + 1))
        for (ph in 0..fases) for (k in 0 until 2 * lado) {
            val x = (k - lado + 1) - ph.toDouble() / fases
            val s = if (x == 0.0) corte else kotlin.math.sin(Math.PI * corte * x) / (Math.PI * x)
            val w = (x + lado) / (2 * lado)
            val bl = if (w <= 0 || w >= 1) 0.0 else .42 - .5 * kotlin.math.cos(2 * Math.PI * w) + .08 * kotlin.math.cos(4 * Math.PI * w)
            tabla[ph * 2 * lado + k] = (s * bl).toFloat()
        }
        for (i in 0 until m) {
            val x = i * paso; val k0 = x.toInt(); val fr = x - k0
            val ph = (fr * fases).toInt().coerceIn(0, fases)
            val base = ph * 2 * lado
            var l = 0f; var rr = 0f
            for (k in 0 until 2 * lado) {
                val idx = k0 + k - lado + 1
                if (idx < 0 || idx >= n) continue
                val w = tabla[base + k]
                l += pcm[idx * 2] * w; rr += pcm[idx * 2 + 1] * w
            }
            r[i * 2] = l.toInt().coerceIn(-32768, 32767).toShort()
            r[i * 2 + 1] = rr.toInt().coerceIn(-32768, 32767).toShort()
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

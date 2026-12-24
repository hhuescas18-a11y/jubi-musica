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
    fun borrar(ctx: Context, id: String) = archivo(ctx, id).delete()
    fun borrarTodo(ctx: Context) = carpeta(ctx).listFiles()?.forEach { it.delete() }

    private fun opciones(xnn: Boolean): OrtSession.SessionOptions {
        val nucleos = Runtime.getRuntime().availableProcessors()
        val hilos = min(6, max(2, nucleos - 2))
        return OrtSession.SessionOptions().apply {
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            runCatching { setMemoryPatternOptimization(true) }
            if (xnn) { setIntraOpNumThreads(hilos); addXnnpack(mapOf("intra_op_num_threads" to hilos.toString())) }
            else setIntraOpNumThreads(hilos)
        }
    }

    /**
     * La primera vez se mide cuál de los dos motores de la IA es más rápido en ESTE celular
     * (el normal o el acelerado XNNPACK) y se recuerda. Así cada celular usa lo mejor que tiene.
     */
    private fun abrirMasRapida(ctx: Context, env: OrtEnvironment, ruta: File, avisar: () -> Unit): OrtSession? {
        val sp = ctx.getSharedPreferences("karaoke_motor", Context.MODE_PRIVATE)
        val guardado = sp.getString("motor", null)
        if (guardado != null) {
            return runCatching { env.createSession(ruta.absolutePath, opciones(guardado == "xnn")) }.getOrNull()
                ?: runCatching { env.createSession(ruta.absolutePath, opciones(false)) }.getOrNull()
        }
        avisar()
        val prueba = FloatArray(4 * Mdx.DIM_F * Mdx.DIM_T) { ((it * 7919) % 2001 - 1000) / 20000f }
        fun medir(s: OrtSession): Long = runCatching {
            val nombre = s.inputNames.first()
            val forma = longArrayOf(1, 4, Mdx.DIM_F.toLong(), Mdx.DIM_T.toLong())
            fun una() = OnnxTensor.createTensor(env, FloatBuffer.wrap(prueba), forma).use { t -> s.run(mapOf(nombre to t)).use { } }
            una()   // calentar
            val t0 = System.nanoTime(); una(); (System.nanoTime() - t0) / 1_000_000
        }.getOrDefault(Long.MAX_VALUE)
        // de uno en uno (para no tener dos modelos en memoria a la vez)
        val normal = runCatching { env.createSession(ruta.absolutePath, opciones(false)) }.getOrNull() ?: return null
        val tNormal = medir(normal)
        normal.close()
        val rapida = runCatching { env.createSession(ruta.absolutePath, opciones(true)) }.getOrNull()
        val tRapida = rapida?.let { medir(it) } ?: Long.MAX_VALUE
        android.util.Log.w("JUBI_AUTOPRUEBA", "motor IA: normal=$tNormal ms · acelerado=$tRapida ms por pedazo")
        if (rapida != null && tRapida < tNormal * .92) { sp.edit().putString("motor", "xnn").apply(); return rapida }
        rapida?.close()
        sp.edit().putString("motor", "cpu").apply()
        return runCatching { env.createSession(ruta.absolutePath, opciones(false)) }.getOrNull()
    }

    /** El modelo va dentro de la app; la primera vez se copia a una carpeta privada para abrirlo sin gastar memoria. */
    private fun rutaModelo(ctx: Context): File? = runCatching {
        val destino = File(ctx.noBackupFilesDir, "voc_ft.onnx")
        val tam = ctx.assets.openFd("mdx/voc_ft.onnx").use { it.length }
        if (!destino.exists() || destino.length() != tam) {
            val tmp = File(ctx.noBackupFilesDir, "voc_ft.tmp")
            ctx.assets.open("mdx/voc_ft.onnx").use { e -> FileOutputStream(tmp).use { s -> e.copyTo(s, 1 shl 16) } }
            tmp.renameTo(destino)
        }
        destino
    }.getOrNull()

    /**
     * Prepara el karaoke de una canción. [progreso] recibe la etapa y el avance de 0 a 1.
     * [doble] = calidad máxima (una segunda pasada que limpia el siseo; tarda el doble).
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
        val ruta = rutaModelo(ctx) ?: return@withContext "Falta el modelo de voz dentro de la app."
        val env = OrtEnvironment.getEnvironment()
        val sesion = abrirMasRapida(ctx, env, ruta) { progreso("Afinando la IA para tu celular (solo la primera vez)", .08f) }
            ?: return@withContext "No se pudo abrir el modelo de voz."
        val tmp = File(carpeta(ctx), "$id.tmp")
        val trabajo = coroutineContext.job
        val nombre = sesion.inputNames.first()
        val forma = longArrayOf(1, 4, Mdx.DIM_F.toLong(), Mdx.DIM_T.toLong())
        try {
            Mdx.separar(pcm, tmp, doble, { x ->
                trabajo.ensureActive()
                OnnxTensor.createTensor(env, FloatBuffer.wrap(x), forma).use { t ->
                    sesion.run(mapOf(nombre to t)).use { r ->
                        val fb = (r[0] as OnnxTensor).floatBuffer
                        FloatArray(fb.remaining()).also { fb.get(it) }
                    }
                }
            }) { f ->
                trabajo.ensureActive() // si tocas «Detener», se para aquí mismo
                progreso("Separando la voz de la música", .08f + f * .91f)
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
            tmp.delete(); sesion.close()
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

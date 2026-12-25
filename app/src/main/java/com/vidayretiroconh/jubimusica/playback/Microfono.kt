package com.vidayretiroconh.jubimusica.playback

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTimestamp
import android.media.MediaRecorder
import android.os.Process
import android.os.SystemClock
import kotlin.concurrent.thread

/**
 * El micrófono para calibrar la fiesta: escucha CUÁNDO sale de verdad el golpe de cada bocina.
 *
 * Privacidad: lo grabado se queda en la memoria del celular solo unos segundos para buscar los golpes
 * y se borra. No se guarda en ningún archivo ni sale del celular.
 */
object Microfono {

    const val TASA = 48_000

    /** Una grabación andando. Se sabe la hora exacta (reloj del celular) de cada muestra. */
    class Grabacion internal constructor(private val rec: AudioRecord) {
        @Volatile private var andando = true
        private var datos = ShortArray(TASA * 12)
        @Volatile var total = 0; private set
        /** Referencias muestra → hora (ns del reloj del celular). */
        private var refMuestra = -1L
        private var refNs = 0L
        @Volatile var conHoraExacta = false; private set
        private val hilo: Thread

        init {
            hilo = thread(isDaemon = true, name = "microfono") {
                runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }
                val tmp = ShortArray(960)
                val ts = AudioTimestamp()
                while (andando) {
                    val n = rec.read(tmp, 0, tmp.size)
                    if (n <= 0) { if (n < 0) break else continue }
                    val ahoraNs = SystemClock.elapsedRealtimeNanos()
                    synchronized(this) {
                        if (total + n > datos.size) datos = datos.copyOf(datos.size * 2)
                        System.arraycopy(tmp, 0, datos, total, n)
                        total += n
                        // hora exacta del micrófono si el celular la da; si no, la hora en que llegó el pedazo
                        if (rec.getTimestamp(ts, AudioTimestamp.TIMEBASE_BOOTTIME) == AudioRecord.SUCCESS && ts.framePosition > 0) {
                            refMuestra = ts.framePosition; refNs = ts.nanoTime; conHoraExacta = true
                        } else if (!conHoraExacta) {
                            refMuestra = total.toLong(); refNs = ahoraNs
                        }
                    }
                }
            }
        }

        /** Hora (ms, reloj del celular, con decimales) de la muestra [i]. */
        @Synchronized fun horaDe(i: Int): Double = (refNs + (i - refMuestra) * 1e9 / TASA) / 1e6

        /** Qué muestra corresponde a la hora [ms]. */
        @Synchronized fun muestraDe(ms: Double): Int = (refMuestra + (ms * 1e6 - refNs) * TASA / 1e9).toInt()

        @Synchronized fun copia(): ShortArray = datos.copyOf(total)

        fun parar() {
            andando = false
            runCatching { rec.stop() }
            runCatching { hilo.join(500) }
            runCatching { rec.release() }
        }

        /** Se borra lo grabado (privacidad). */
        @Synchronized fun borrar() { datos = ShortArray(0); total = 0 }
    }

    /** Empieza a escuchar. null si no hay permiso o el micrófono está ocupado. */
    @SuppressLint("MissingPermission")
    fun empezar(am: AudioManager?): Grabacion? = try { abrir(am) } catch (_: Throwable) { null }

    @SuppressLint("MissingPermission")
    private fun abrir(am: AudioManager?): Grabacion? {
        // sin procesar (sin quitarle ruido ni subirle volumen): así el golpe llega con su forma real
        val sinProcesar = am?.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
        val fuente = if (sinProcesar) MediaRecorder.AudioSource.UNPROCESSED else MediaRecorder.AudioSource.VOICE_RECOGNITION
        val min = AudioRecord.getMinBufferSize(TASA, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val r = AudioRecord(fuente, TASA, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min * 4, TASA / 5 * 2))
        if (r.state != AudioRecord.STATE_INITIALIZED) { r.release(); return null }
        r.startRecording()
        if (r.recordingState != AudioRecord.RECORDSTATE_RECORDING) { r.release(); return null }
        return Grabacion(r)
    }

    /**
     * Busca el PRIMER golpe dentro de [desde, hasta) y regresa la muestra exacta donde empieza.
     * Se le quita lo grave (ruido de fondo), se mide la energía en pedacitos de 1 ms y se busca
     * dónde sube de golpe muy por encima del ruido. null si no hay un golpe claro.
     */
    fun inicioGolpe(x: ShortArray, desde: Int, hasta: Int, tasa: Int = TASA): Int? {
        val a = desde.coerceIn(1, x.size); val b = hasta.coerceIn(a, x.size)
        val bloque = (tasa / 1000).coerceAtLeast(8)
        val nb = (b - a) / bloque
        if (nb < 30) return null
        val e = DoubleArray(nb)
        for (k in 0 until nb) {
            var s = 0.0
            val i0 = a + k * bloque
            for (i in i0 until i0 + bloque) { val d = (x[i] - x[i - 1]).toDouble(); s += d * d }
            e[k] = s
        }
        val ordenado = e.sorted()
        val piso = ordenado[nb / 5].coerceAtLeast(1.0)
        val pico = ordenado[nb - 1]
        if (pico < piso * 12) return null                       // no se distingue de lo que suena alrededor
        val umbral = maxOf(piso * 6, pico * .04)
        val k = (0 until nb).firstOrNull { e[it] > umbral } ?: return null
        // dentro de ese milisegundo, la primera muestra que de verdad brinca
        val i0 = a + k * bloque
        val nivel = Math.sqrt(umbral / bloque) * .6
        for (i in maxOf(a, i0 - bloque) until minOf(b, i0 + bloque)) {
            if (Math.abs((x[i] - x[i - 1]).toDouble()) > nivel) return i
        }
        return i0
    }

    /** Golpes para calibrar: silencio y luego 4 golpecitos secos (a los 2, 3, 4 y 5 segundos). */
    val golpesMs = longArrayOf(2000, 3000, 4000, 5000)

    fun archivoGolpes(dir: java.io.File): java.io.File {
        val f = java.io.File(dir, "fiesta_calibrar.wav")
        if (f.exists() && f.length() > 1000) return f
        val tasa = 44100; val n = tasa * 7
        val datos = java.nio.ByteBuffer.allocate(44 + n * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        datos.put("RIFF".toByteArray()).putInt(36 + n * 4).put("WAVE".toByteArray()).put("fmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(2).putInt(tasa).putInt(tasa * 4).putShort(4).putShort(16).put("data".toByteArray()).putInt(n * 4)
        val rnd = java.util.Random(11)
        val inicios = golpesMs.map { (it * tasa / 1000).toInt() }
        for (i in 0 until n) {
            var v = 0.0
            for (s in inicios) {
                val t = i - s
                if (t in 0 until 600) {
                    // ataque instantáneo, ruido brillante que se apaga en ~5 ms (fácil de ubicar al milisegundo)
                    val env = Math.exp(-t / 90.0)
                    v += env * ((rnd.nextDouble() * 2 - 1) * .75 + Math.sin(2 * Math.PI * 3150.0 * t / tasa) * .25)
                }
            }
            val s = (v * 32000).toInt().coerceIn(-32767, 32767).toShort()
            datos.putShort(s); datos.putShort(s)
        }
        f.writeBytes(datos.array())
        return f
    }
}

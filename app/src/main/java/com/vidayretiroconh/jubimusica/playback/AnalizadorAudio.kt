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
    @Volatile private var _bandas = FloatArray(NUM_BANDAS)
    /** Fuerza de cada banda. Leerla avisa que hay algo en pantalla usándola. */
    val bandas: FloatArray get() { visto = android.os.SystemClock.uptimeMillis(); return _bandas }
    /**
     * Última vez que algo en pantalla usó el análisis. Si nadie lo ve (pantalla apagada, app cerrada o
     * efecto «Ninguno»), NO se calcula nada: cero gasto de batería.
     */
    @Volatile private var visto = 0L
    private fun enUso() = android.os.SystemClock.uptimeMillis() - visto < 1500
    /** Volumen general de 0 a 1. */
    @Volatile var nivel = 0f; private set
    /** Golpe de graves (para "latidos"), de 0 a 1. */
    @Volatile var graves = 0f; private set

    // ── Sincronía: el sonido se analiza ~0.3 s ANTES de que se oiga (lo que tarda en salir por la bocina
    //    o el Bluetooth). Cada análisis se guarda con su tiempo de la canción y se entrega justo cuando se oye. ──
    @Volatile private var marcaUs = -1L        // tiempo (de la canción) del pedazo que está entrando
    private var desdeMarca = 0                 // muestras desde esa marca
    private var tasa = 44100
    @Volatile var oidoUs = -1L; private set    // lo que se está oyendo ahorita (tiempo de la canción)
    @Volatile private var oidoReloj = 0L       // cuándo se midió (reloj del celular)

    private const val HISTORIA = 96
    private val hTiempo = LongArray(HISTORIA) { Long.MIN_VALUE }
    private val hBandas = Array(HISTORIA) { FloatArray(NUM_BANDAS) }
    private val hNivel = FloatArray(HISTORIA)
    private val hGolpe = FloatArray(HISTORIA)      // golpe de bombo/bajo en ese momento (0 = nada)
    private val hChasquido = FloatArray(HISTORIA)  // golpe de tarola / palmas
    private var hPos = 0
    private val candado = Any()

    // detector de golpes (flujo espectral con umbral que se adapta a la canción)
    private val magAntes = FloatArray(N / 2)
    private val flujoBajo = FloatArray(43); private val flujoMedio = FloatArray(43)
    private var fPos = 0
    private var ultimoBajo = 0L; private var ultimoMedio = 0L
    private var cuadros = 0L

    /** El sink de audio avisa el tiempo de cada pedazo que entra. */
    fun marcarEntrada(us: Long) { marcaUs = us; desdeMarca = 0 }

    /** El sink avisa qué se está oyendo (ya con el retraso de la bocina o el Bluetooth). */
    fun marcarOido(us: Long) { oidoUs = us; oidoReloj = System.nanoTime() }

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
        tasa = max(8000, sampleRateHz)
        llenas = 0
        synchronized(candado) { for (i in 0 until HISTORIA) hTiempo[i] = Long.MIN_VALUE }
        magAntes.fill(0f)
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        if (!enUso()) {
            // nadie lo está viendo: solo se lleva la cuenta del tiempo (para seguir sincronizado al volver)
            val porCuadro = (if (codificacion == C.ENCODING_PCM_FLOAT) 4 else 2) * max(1, canales)
            desdeMarca += buffer.remaining() / porCuadro
            llenas = 0
            return
        }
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
        desdeMarca++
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
        _bandas = nuevas
        val rms = sqrt(energia / N)
        nivel = nivel * .7f + min(1f, rms * 3.2f) * .3f
        graves = (nuevas[0] + nuevas[1] + nuevas[2] + nuevas[3]) / 4f

        // ── golpes: cuánto CRECIÓ la energía en los graves (bombo, bajo) y en los medios (tarola, palmas) ──
        val hz = tasa.toFloat() / N
        val b0 = max(1, (35 / hz).toInt()); val b1 = max(b0 + 1, (160 / hz).toInt())
        val m0 = (1500 / hz).toInt(); val m1 = min(N / 2, (6000 / hz).toInt())
        var fb = 0f; var fm = 0f
        for (k in 1 until N / 2) {
            val mag = ln(1f + 40f * sqrt(re[k] * re[k] + im[k] * im[k]))
            val d = mag - magAntes[k]
            if (d > 0) { if (k in b0 until b1) fb += d else if (k in m0 until m1) fm += d }
            magAntes[k] = mag
        }
        fb /= (b1 - b0); fm /= max(1, m1 - m0)
        flujoBajo[fPos] = fb; flujoMedio[fPos] = fm; fPos = (fPos + 1) % flujoBajo.size
        cuadros++
        fun umbral(h: FloatArray): Pair<Float, Float> {
            var s = 0f; var s2 = 0f
            for (x in h) { s += x; s2 += x * x }
            val prom = s / h.size
            return prom to sqrt(max(0f, s2 / h.size - prom * prom))
        }
        val (pb, db) = umbral(flujoBajo); val (pm, dm) = umbral(flujoMedio)
        val ms = cuadros * N * 1000L / tasa
        var golpe = 0f; var chasquido = 0f
        if (fb > pb + 1.6f * db && fb > .02f && ms - ultimoBajo > 230) { golpe = ((fb - pb) / (3f * db + 1e-4f)).coerceIn(.35f, 1f); ultimoBajo = ms }
        if (fm > pm + 1.8f * dm && fm > .015f && ms - ultimoMedio > 140) { chasquido = ((fm - pm) / (3f * dm + 1e-4f)).coerceIn(.3f, 1f); ultimoMedio = ms }

        // se guarda con su tiempo de la canción (el centro del pedazo analizado)
        val marca = marcaUs
        val t = if (marca >= 0) marca + (desdeMarca - N / 2).toLong() * 1_000_000L / tasa else Long.MIN_VALUE
        synchronized(candado) {
            hTiempo[hPos] = t
            System.arraycopy(nuevas, 0, hBandas[hPos], 0, NUM_BANDAS)
            hNivel[hPos] = nivel; hGolpe[hPos] = golpe; hChasquido[hPos] = chasquido
            hPos = (hPos + 1) % HISTORIA
        }
    }

    /** Lo que se oye EN ESTE INSTANTE (ya sincronizado con la bocina o el Bluetooth). */
    class Instante {
        val bandas = FloatArray(NUM_BANDAS)
        var nivel = 0f
        var golpe = 0f        // el golpe más fuerte que sonó desde la última lectura
        var chasquido = 0f
        var valido = false
        internal var ultimoLeido = Long.MIN_VALUE
    }

    /**
     * Copia en [i] lo que corresponde a lo que se oye ahorita. Si todavía no hay tiempos
     * (por ejemplo, justo al empezar), usa lo último que se analizó.
     */
    fun alOido(i: Instante) {
        visto = android.os.SystemClock.uptimeMillis()
        val oido = oidoUs
        val ahora = if (oido >= 0) oido + (System.nanoTime() - oidoReloj) / 1000 else -1L
        synchronized(candado) {
            var mejor = -1; var mejorT = Long.MIN_VALUE
            for (k in 0 until HISTORIA) {
                val t = hTiempo[k]
                if (t == Long.MIN_VALUE || ahora < 0 || t > ahora) continue
                if (t > mejorT) { mejorT = t; mejor = k }
            }
            if (mejor < 0 || ahora - mejorT > 400_000) {
                // sin tiempos todavía: lo más reciente (como antes)
                System.arraycopy(bandas, 0, i.bandas, 0, NUM_BANDAS); i.nivel = nivel; i.golpe = 0f; i.chasquido = 0f
                i.valido = false
                return
            }
            // primera lectura, o la canción brincó hacia atrás: se empieza a contar desde aquí
            if (i.ultimoLeido == Long.MIN_VALUE || i.ultimoLeido > mejorT + 300_000) i.ultimoLeido = mejorT
            var golpe = 0f; var chas = 0f
            for (k in 0 until HISTORIA) {
                val t = hTiempo[k]
                if (t == Long.MIN_VALUE || t <= i.ultimoLeido || t > mejorT) continue
                golpe = max(golpe, hGolpe[k]); chas = max(chas, hChasquido[k])
            }
            System.arraycopy(hBandas[mejor], 0, i.bandas, 0, NUM_BANDAS)
            i.nivel = hNivel[mejor]; i.golpe = golpe; i.chasquido = chas
            i.ultimoLeido = mejorT
            i.valido = true
        }
    }

    /** Cuando se pausa, las ondas se apagan poco a poco. */
    fun apagarSuave() {
        for (i in suaves.indices) suaves[i] *= .9f
        _bandas = suaves.copyOf()
        nivel *= .9f; graves *= .9f
    }
}

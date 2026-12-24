package com.vidayretiroconh.jubimusica.playback

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs

/**
 * «Fiesta en toda la casa»: la misma canción en varios aparatos del Wi-Fi a la vez, sincronizados.
 * El [Sincronizador] hace las cuentas; aquí se habla con cada aparato.
 */
object Fiesta {

    /** Un aparato dentro de la fiesta. */
    abstract class Miembro(val id: String, val nombre: String, val emoji: String) {
        abstract val puedeBrincar: Boolean
        abstract val puedeVelocidad: Boolean
        abstract val precisionMs: Int
        /** Lectura de posición: dónde iba ([posMs]) en el instante [medidoEn] del reloj del celular. */
        data class Lectura(val posMs: Long, val medidoEn: Long, val sonando: Boolean, val termino: Boolean)
        abstract suspend fun conectar(): Boolean
        /** Deja la canción cargada y en pausa en [posMs] (si el aparato puede). */
        abstract suspend fun cargar(url: String, mime: String, titulo: String, artista: String, portada: String?, durMs: Long, posMs: Long): Boolean
        abstract suspend fun tocar()
        abstract suspend fun pausar()
        abstract suspend fun brincar(ms: Long)
        open suspend fun velocidad(v: Double) {}
        abstract suspend fun leer(): Lectura?
        abstract suspend fun volumen(v: Float)
        abstract suspend fun leerVolumen(): Float?
        abstract suspend fun terminar()
        @Volatile var vol: Float = .5f
        @Volatile var vivo = true
    }

    // ───────── aparato de Google, hablado directo ─────────
    class MiembroGoogle(id: String, nombre: String, emoji: String, host: String, puerto: Int) : Miembro(id, nombre, emoji) {
        private val c = CastDirecto(host, puerto)
        override val puedeBrincar = true
        override var puedeVelocidad = true
        override val precisionMs = 15
        override suspend fun conectar() = c.conectar() && c.abrirReproductor()
        override suspend fun cargar(url: String, mime: String, titulo: String, artista: String, portada: String?, durMs: Long, posMs: Long): Boolean {
            if (!c.cargar(url, mime, titulo, artista, portada, durMs, posMs, tocarYa = false)) return false
            // espera a que el aparato tenga la canción lista (en pausa)
            repeat(40) { val e = c.consultar(); if (e != null && (e.estado == "PAUSED" || e.estado == "PLAYING")) { puedeVelocidad = e.puedeVelocidad || puedeVelocidad; return true }; delay(150) }
            return true
        }
        override suspend fun tocar() = c.tocar()
        override suspend fun pausar() = c.pausar()
        override suspend fun brincar(ms: Long) = c.brincar(ms, seguir = true)
        override suspend fun velocidad(v: Double) {
            // si el aparato no acepta cambiar la velocidad, de ahí en adelante se corrige brincando
            if (!c.velocidad(v) && kotlin.math.abs(v - 1.0) > .001) puedeVelocidad = false
        }
        override suspend fun leer(): Lectura? {
            if (!c.abierto) { vivo = false; return null }
            val e = c.consultar() ?: return null
            return Lectura(e.posMs, e.medidoEn, e.estado == "PLAYING", e.estado == "IDLE" && e.idleReason == "FINISHED")
        }
        override suspend fun volumen(v: Float) { vol = v; c.volumen(v) }
        override suspend fun leerVolumen() = c.volumenActual()
        override suspend fun terminar() = c.terminar()
    }

    // ───────── tele DLNA ─────────
    class MiembroDlna(val t: Dlna.Tele) : Miembro("t:" + t.udn, t.nombre, "📺") {
        override val puedeBrincar = true
        override val puedeVelocidad = false
        override val precisionMs = 120
        override suspend fun conectar() = true
        override suspend fun cargar(url: String, mime: String, titulo: String, artista: String, portada: String?, durMs: Long, posMs: Long): Boolean {
            runCatching { Dlna.detener(t) }
            return runCatching { Dlna.ponerUri(t, url, mime, titulo, artista, portada, durMs) }.getOrDefault(false)
        }
        override suspend fun tocar() { runCatching { Dlna.play(t) } }
        override suspend fun pausar() { runCatching { Dlna.pausa(t) } }
        override suspend fun brincar(ms: Long) { runCatching { Dlna.irA(t, ms, fino = true); Dlna.play(t) } }

        /**
         * Las teles DLNA solo dicen segundos enteros. Truco: se pregunta seguido hasta ver el CAMBIO de segundo;
         * ese instante es exactamente «X.000 s» (con ±50 ms), mucho más fino que el segundo entero.
         */
        override suspend fun leer(): Lectura? {
            var antes: Long? = null; var tAntes = 0L
            val fin = SystemClock.elapsedRealtime() + 1400
            while (SystemClock.elapsedRealtime() < fin) {
                val t0 = SystemClock.elapsedRealtime()
                val p = runCatching { Dlna.posicion(t) }.getOrNull() ?: return null
                val t1 = SystemClock.elapsedRealtime()
                val medio = (t0 + t1) / 2
                if (antes != null && p.first > antes) {
                    // el cambio pasó entre la lectura anterior y esta: se toma el punto medio
                    return Lectura(p.first, (tAntes + medio) / 2, true, false)
                }
                antes = p.first; tAntes = medio
                delay(60)
            }
            val st = runCatching { Dlna.estado(t) }.getOrNull()
            return Lectura(antes ?: 0, tAntes, st == "PLAYING", st == "STOPPED" || st == "NO_MEDIA_PRESENT")
        }
        override suspend fun volumen(v: Float) { vol = v; runCatching { Dlna.ponerVolumen(t, (v * 100).toInt()) } }
        override suspend fun leerVolumen() = runCatching { Dlna.volumen(t) }.getOrNull()?.let { it / 100f }
        override suspend fun terminar() { runCatching { Dlna.detener(t) } }
    }

    // ───────── tele Roku (líder: no brinca) ─────────
    class MiembroRoku(val t: Roku.Tele) : Miembro("r:" + t.id, t.nombre, "📺") {
        override val puedeBrincar = false
        override val puedeVelocidad = false
        override val precisionMs = 30
        private var pendiente: (() -> Boolean)? = null
        override suspend fun conectar() = Roku.estado(t) != null
        override suspend fun cargar(url: String, mime: String, titulo: String, artista: String, portada: String?, durMs: Long, posMs: Long): Boolean {
            pendiente = { Roku.tocar(t, url, mime, titulo, artista, portada) }; return true
        }
        override suspend fun tocar() {
            val p = pendiente
            if (p != null) { pendiente = null; runCatching { p() } } else runCatching { Roku.playPausa(t) }
        }
        override suspend fun pausar() { runCatching { Roku.playPausa(t) } }
        override suspend fun brincar(ms: Long) {}
        override suspend fun leer(): Lectura? {
            val t0 = SystemClock.elapsedRealtime()
            val r = Roku.estado(t) ?: return null
            val t1 = SystemClock.elapsedRealtime()
            return Lectura(r.posMs, (t0 + t1) / 2, r.estado == "play", r.estado == "stop" || r.estado == "close")
        }
        override suspend fun volumen(v: Float) {}
        override suspend fun leerVolumen(): Float? = null
        override suspend fun terminar() { runCatching { Roku.detener(t) } }
    }

    // ───────────────────────── estado para la pantalla ─────────────────────────

    data class EstadoMiembro(val id: String, val nombre: String, val emoji: String, val errorMs: Int?, val volumen: Float, val ajusteMs: Long, val lider: Boolean, val vivo: Boolean, val velocidad: Double)
    data class Estado(val activa: Boolean = false, val miembros: List<EstadoMiembro> = emptyList(), val prueba: Boolean = false)

    private val _estado = MutableStateFlow(Estado())
    val estado: StateFlow<Estado> = _estado.asStateFlow()

    // ───────────────────────── el motor ─────────────────────────

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val candado = Mutex()
    private var sinc = Sincronizador()
    private var miembros: List<Miembro> = emptyList()
    private var vigilante: Job? = null
    private var cambiando = false
    @Volatile private var sonando = false
    @Volatile private var durActual = 0L
    private lateinit var app: Context

    /** Para avisarle a [Transmision] (qué suena, dónde va, si se acabó la canción…). */
    var alTerminarCancion: (() -> Unit)? = null
    var alAvisar: ((String) -> Unit)? = null

    fun reloj() = SystemClock.elapsedRealtime()
    fun posicion(): Long = sinc.esperada(reloj()).coerceAtLeast(0)
    fun estaSonando() = sonando

    private fun prefs() = app.getSharedPreferences("fiesta", Context.MODE_PRIVATE)

    /** Conecta con todos. Regresa cuántos sí contestaron. */
    suspend fun empezar(ctx: Context, lista: List<Miembro>): Int {
        app = ctx.applicationContext
        terminar()
        val ok = lista.map { m -> alcance.async { m to runCatching { m.conectar() }.getOrDefault(false) } }.awaitAll()
        val vivos = ok.filter { it.second }.map { it.first }
        ok.filter { !it.second }.forEach { (m, _) -> alAvisar?.invoke("${m.nombre} no contestó; la fiesta sigue sin él.") }
        miembros = vivos
        sinc = Sincronizador()
        vivos.forEach { m ->
            sinc.miembros[m.id] = Sincronizador.Miembro(m.id, m.puedeBrincar, m.puedeVelocidad, m.precisionMs).apply {
                ajusteMs = prefs().getLong("ajuste_" + m.id, 0)
                retrasoBrinco = prefs().getFloat("brinco_" + m.id, retrasoBrinco.toFloat()).toDouble()
            }
            m.leerVolumen()?.let { m.vol = it }
        }
        _estado.value = Estado(activa = vivos.isNotEmpty())
        publicar()
        return vivos.size
    }

    /** Carga la canción en todos y la arranca al mismo instante en [posMs]. */
    suspend fun cancion(url: (Miembro) -> String?, mime: String, titulo: String, artista: String, portada: String?, durMs: Long, posMs: Long, tocarYa: Boolean = true) = candado.withLock {
        cambiando = true
        durActual = durMs
        sonando = false
        miembros.map { m ->
            alcance.async { runCatching { url(m)?.let { u -> m.cargar(u, mime, titulo, artista, portada, durMs, posMs) } } }
        }.awaitAll()
        if (tocarYa) arrancarTodos(posMs) else sinc.pausaEn = posMs
        cambiando = false
        vigilar()
    }

    /**
     * Arranca a todos en el mismo instante: a cada uno se le manda «tocar» antes, según lo que tarda en sonar.
     * Si hay una Roku, ella arranca primero y los demás la siguen (no puede brincar).
     */
    private suspend fun arrancarTodos(posMs: Long) {
        val margen = 700L
        val ahora = reloj()
        sinc.arrancar(posMs, ahora, margen)
        val lider = miembros.firstOrNull { !it.puedeBrincar }
        miembros.map { m ->
            alcance.async {
                val sm = sinc.miembros[m.id] ?: return@async
                if (lider != null && m !== lider) {
                    // se espera a la Roku: el sincronizador los hará brincar a donde vaya ella
                    return@async
                }
                val espera = (ahora + margen - sm.retrasoInicio.toLong() - sm.ajusteMs) - reloj()
                if (espera > 0) delay(espera)
                m.tocar()
            }
        }.awaitAll()
        sonando = true
        if (lider != null) {
            // en cuanto la Roku diga dónde va, los demás brincan ahí
            alcance.launch {
                repeat(60) {
                    val l = lider.leer()
                    if (l != null && l.sonando && l.posMs > 0) {
                        sinc.lectura(lider.id, l.posMs, l.medidoEn, true)
                        miembros.filter { it !== lider }.forEach { m ->
                            val sm = sinc.miembros[m.id] ?: return@forEach
                            alcance.launch { m.brincar(sinc.destinoBrinco(sm, reloj())) }
                        }
                        return@launch
                    }
                    delay(200)
                }
            }
        }
    }

    /** Lee a cada aparato seguido y lo corrige. */
    private fun vigilar() {
        if (vigilante?.isActive == true) return
        vigilante = alcance.launch {
            val ultima = HashMap<String, Long>()
            val leyendo = java.util.Collections.synchronizedSet(HashSet<String>())
            val paradoDesde = java.util.concurrent.ConcurrentHashMap<String, Long>()
            while (isActive && _estado.value.activa) {
                delay(120)
                if (cambiando || !sonando) { publicar(); continue }
                for (m in miembros) {
                    val sm = sinc.miembros[m.id] ?: continue
                    val cada = if (m.precisionMs >= 100) 3000L else if (sm.lider) 700L else 450L
                    if (reloj() - (ultima[m.id] ?: 0) < cada) continue
                    // una lectura a la vez por aparato (si la red está lenta no se amontonan)
                    if (!leyendo.add(m.id)) continue
                    ultima[m.id] = reloj()
                    alcance.launch {
                        val l = try { runCatching { m.leer() }.getOrNull() } finally { leyendo.remove(m.id) }
                        if (l == null) return@launch
                        // un aparato que se quedó parado mientras los demás suenan: se le manda a su lugar
                        if (!l.sonando && !l.termino && sonando && !sm.lider) {
                            val desde = paradoDesde.getOrPut(m.id) { reloj() }
                            if (reloj() - desde > 3000) { paradoDesde.remove(m.id); m.brincar(sinc.destinoBrinco(sm, reloj())) }
                        } else paradoDesde.remove(m.id)
                        val acc = sinc.lectura(m.id, l.posMs, l.medidoEn, l.sonando)
                        for (a in acc) when (a) {
                            is Sincronizador.Accion.Brincar -> {
                                m.brincar(a.posMs)
                                prefs().edit().putFloat("brinco_" + m.id, sm.retrasoBrinco.toFloat()).apply()
                            }
                            is Sincronizador.Accion.Velocidad -> { m.velocidad(a.v); sm.puedeVelocidad = m.puedeVelocidad }
                        }
                        // se acabó la canción (el líder manda; si no hay, el reloj de la casa)
                        if (l.termino && sonando && posicion() > 5000 && (sm.lider || (sinc.lider() == null && durActual <= 0 && m is MiembroGoogle))) {
                            sonando = false; alTerminarCancion?.invoke()
                        }
                    }
                }
                if (sinc.lider() == null && durActual > 0 && posicion() >= durActual && sonando) {
                    sonando = false; alTerminarCancion?.invoke()
                }
                publicar()
            }
        }
    }

    private fun publicar() {
        _estado.value = _estado.value.copy(miembros = miembros.map { m ->
            val sm = sinc.miembros[m.id]
            EstadoMiembro(m.id, m.nombre, m.emoji, sm?.error?.let { Math.round(it).toInt() }, m.vol, sm?.ajusteMs ?: 0, sm?.lider == true, m.vivo, sm?.velocidad ?: 1.0)
        })
    }

    // ───────────────────────── controles ─────────────────────────

    suspend fun pausar() {
        if (!sonando) return
        sonando = false
        sinc.pausar(reloj())
        miembros.map { m -> alcance.async { runCatching { m.pausar() } } }.awaitAll()
        miembros.forEach { m -> if (m.puedeVelocidad) runCatching { m.velocidad(1.0) } }
    }

    suspend fun seguir() {
        if (sonando) return
        val pos = sinc.pausaEn
        if (miembros.any { !it.puedeBrincar }) {
            // con Roku: ella sigue y los demás brincan a donde vaya
            miembros.first { !it.puedeBrincar }.tocar()
            sinc.arrancar(pos, reloj(), 400)
            sonando = true
            miembros.filter { it.puedeBrincar }.forEach { m -> sinc.miembros[m.id]?.let { sm -> alcance.launch { m.brincar(sinc.destinoBrinco(sm, reloj())) } } }
        } else arrancarTodos(pos)
    }

    /** Brinca todos al mismo punto. */
    suspend fun irA(ms: Long): Boolean {
        if (miembros.any { !it.puedeBrincar }) return false
        val ahora = reloj()
        sinc.arrancar(ms, ahora, 0)
        sonando = true
        miembros.map { m -> alcance.async { sinc.miembros[m.id]?.let { sm -> m.brincar(sinc.destinoBrinco(sm, reloj())) } } }.awaitAll()
        return true
    }

    fun volumen(id: String, v: Float) {
        val m = miembros.firstOrNull { it.id == id } ?: return
        m.vol = v.coerceIn(0f, 1f); publicar()
        alcance.launch { runCatching { m.volumen(m.vol) } }
    }

    /** Volumen de toda la fiesta (cada aparato conserva su proporción). [factor] multiplica a todos. */
    fun volumenTodos(factor: Float, base: Map<String, Float>) {
        miembros.forEach { m -> val b = base[m.id] ?: m.vol; alcance.launch { runCatching { m.volumen((b * factor).coerceIn(0f, 1f)) } } }
    }

    fun volumenes(): Map<String, Float> = miembros.associate { it.id to it.vol }

    /** Ajuste fino de un aparato (se guarda para la próxima fiesta). */
    fun ajuste(id: String, ms: Long) {
        val sm = sinc.miembros[id] ?: return
        sm.ajusteMs = ms.coerceIn(-1000, 1000)
        if (::app.isInitialized) prefs().edit().putLong("ajuste_$id", sm.ajusteMs).apply()
        publicar()
    }

    suspend fun terminar() {
        vigilante?.cancel(); vigilante = null
        val ms = miembros
        miembros = emptyList()
        sonando = false
        ms.map { m -> alcance.async { runCatching { m.terminar() } } }.awaitAll()
        _estado.value = Estado()
    }

    fun marcarPrueba(si: Boolean) { _estado.value = _estado.value.copy(prueba = si) }

    /** Para las fotos de prueba. */
    internal fun demo(e: Estado) { _estado.value = e }

    /** Aplausos para empatar de oído: un golpe cada segundo (y uno más fuerte cada 4). 40 segundos. */
    fun archivoAplausos(ctx: Context): java.io.File {
        val f = java.io.File(ctx.cacheDir, "fiesta_aplausos.wav")
        if (f.exists() && f.length() > 1000) return f
        val tasa = 44100; val seg = 40
        val n = tasa * seg
        val datos = java.nio.ByteBuffer.allocate(44 + n * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        datos.put("RIFF".toByteArray()).putInt(36 + n * 4).put("WAVE".toByteArray()).put("fmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(2).putInt(tasa).putInt(tasa * 4).putShort(4).putShort(16).put("data".toByteArray()).putInt(n * 4)
        val rnd = java.util.Random(5)
        for (i in 0 until n) {
            val t = i % tasa
            val fuerte = (i / tasa) % 4 == 0
            var v = 0.0
            if (t < 900) {
                val env = Math.exp(-t / 120.0)
                v = env * (rnd.nextDouble() * 2 - 1) * .7 + env * Math.sin(2 * Math.PI * (if (fuerte) 1800.0 else 1200.0) * t / tasa) * .3
                v *= if (fuerte) 1.0 else .6
            }
            val s = (v * 30000).toInt().coerceIn(-32767, 32767).toShort()
            datos.putShort(s); datos.putShort(s)
        }
        f.writeBytes(datos.array())
        return f
    }
}

package com.vidayretiroconh.jubimusica.playback

import android.content.Context
import android.os.Process
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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
import kotlin.concurrent.thread
import kotlin.math.abs

/**
 * «Fiesta en toda la casa» (v10, rehecha): la misma canción en varios aparatos del Wi-Fi, al mismo tiempo.
 *
 * Cómo arranca cada canción (la idea de Horacio):
 *  1. Se carga en TODOS en pausa, en el mismo punto.
 *  2. Se espera a que TODOS digan «listo» (la pantalla muestra «2 de 3 listos»).
 *  3. Se dispara «tocar» a cada uno en su milisegundo exacto (con un hilo propio que no se distrae).
 *  4. Se mide a cada uno con lecturas finas; si alguno quedó fuera, SOLO ese se vuelve a preparar y se
 *     dispara otra vez. Lo medido se aprende para la siguiente canción.
 *
 * El [Sincronizador] hace las cuentas; aquí se habla con cada aparato.
 */
object Fiesta {

    enum class Fase { CONECTANDO, CARGANDO, LISTO, SONANDO, AFINANDO, JUNTOS, PAUSA, FALLO }

    /** Un aparato dentro de la fiesta. */
    abstract class Miembro(val id: String, val nombre: String, val emoji: String) {
        /** Se puede dejar en pausa en un punto exacto y dispararlo (la Roku no). */
        abstract val puedePreparar: Boolean
        abstract val precisionMs: Int
        /** Lectura: el aparato dijo [posMs]; la pregunta salió en [enviado] y la respuesta llegó en [recibido]. */
        data class Lectura(val posMs: Long, val enviado: Long, val recibido: Long, val sonando: Boolean, val termino: Boolean, val enPausa: Boolean)
        abstract suspend fun conectar(): Boolean
        /** Deja la canción cargada y en PAUSA en [posMs] (la Roku solo la guarda para arrancarla). */
        abstract suspend fun cargar(url: String, mime: String, titulo: String, artista: String, portada: String?, durMs: Long, posMs: Long): Boolean
        /** Deja la canción en pausa en [ms] (lista para dispararse). */
        abstract suspend fun prepararEn(ms: Long)
        /** Manda «tocar» en este instante (se llama desde el hilo del disparo: no debe tardar en salir). */
        abstract fun tocarAhora()
        abstract suspend fun pausar()
        abstract suspend fun leer(): Lectura?
        abstract suspend fun volumen(v: Float)
        abstract suspend fun leerVolumen(): Float?
        abstract suspend fun terminar()
        @Volatile var vol: Float = .5f
        @Volatile var vivo = true
        @Volatile var fase = Fase.CONECTANDO
    }

    // ───────── aparato de Google, hablado directo ─────────
    class MiembroGoogle(id: String, nombre: String, emoji: String, host: String, puerto: Int) : Miembro(id, nombre, emoji) {
        private val c = CastDirecto(host, puerto)
        override val puedePreparar = true
        override val precisionMs = 10
        override suspend fun conectar() = c.conectar() && c.abrirReproductor()
        override suspend fun cargar(url: String, mime: String, titulo: String, artista: String, portada: String?, durMs: Long, posMs: Long): Boolean =
            c.cargar(url, mime, titulo, artista, portada, durMs, posMs, tocarYa = false)
        override suspend fun prepararEn(ms: Long) = c.prepararEn(ms)
        override fun tocarAhora() { c.tocarAhora() }
        override suspend fun pausar() = c.pausar()
        override suspend fun leer(): Lectura? {
            if (!c.abierto) { vivo = false; return null }
            val e = c.medir() ?: return null
            return Lectura(e.posMs, e.enviado, e.recibido, e.estado == "PLAYING", e.estado == "IDLE" && e.idleReason == "FINISHED", e.estado == "PAUSED")
        }
        override suspend fun volumen(v: Float) { vol = v; c.volumen(v) }
        override suspend fun leerVolumen() = c.volumenActual()
        override suspend fun terminar() = c.terminar()
    }

    // ───────── tele DLNA ─────────
    class MiembroDlna(val t: Dlna.Tele) : Miembro("t:" + t.udn, t.nombre, "📺") {
        override val puedePreparar = true
        override val precisionMs = 120
        override suspend fun conectar() = true

        /**
         * Las teles DLNA tardan en arrancar desde «detenida» (tienen que llenar su memoria). Truco: se pone la
         * canción, se toca SIN volumen un momento, se pausa y se lleva al punto. Así queda lista de verdad.
         */
        override suspend fun cargar(url: String, mime: String, titulo: String, artista: String, portada: String?, durMs: Long, posMs: Long): Boolean {
            runCatching { Dlna.detener(t) }
            if (!runCatching { Dlna.ponerUri(t, url, mime, titulo, artista, portada, durMs) }.getOrDefault(false)) return false
            val antes = runCatching { Dlna.volumen(t) }.getOrNull()
            runCatching { Dlna.ponerVolumen(t, 0) }
            try {
                runCatching { Dlna.play(t) }
                val fin = SystemClock.elapsedRealtime() + 8000
                while (SystemClock.elapsedRealtime() < fin && runCatching { Dlna.estado(t) }.getOrNull() != "PLAYING") delay(150)
                runCatching { Dlna.pausa(t) }
                runCatching { Dlna.irA(t, posMs, fino = true) }
            } finally {
                antes?.let { v -> runCatching { Dlna.ponerVolumen(t, v) } }
            }
            return true
        }
        override suspend fun prepararEn(ms: Long) { runCatching { Dlna.pausa(t) }; runCatching { Dlna.irA(t, ms, fino = true) } }
        override fun tocarAhora() { runCatching { Dlna.play(t) } }
        override suspend fun pausar() { runCatching { Dlna.pausa(t) } }

        /**
         * Las teles DLNA solo dicen segundos enteros. Truco: se pregunta seguido hasta ver el CAMBIO de segundo;
         * ese instante es exactamente «X.000 s» (con ±40 ms), mucho más fino que el segundo entero.
         */
        override suspend fun leer(): Lectura? {
            var antes: Long? = null; var tAntes = 0L
            val fin = SystemClock.elapsedRealtime() + 1400
            while (SystemClock.elapsedRealtime() < fin) {
                val t0 = SystemClock.elapsedRealtime()
                val p = runCatching { Dlna.posicion(t) }.getOrNull() ?: return null
                val t1 = SystemClock.elapsedRealtime()
                if (antes != null && p.first > antes) {
                    // el cambio pasó entre la lectura anterior y esta: el punto medio es «p.first exacto»
                    val m = (tAntes + t1) / 2
                    return Lectura(p.first, m, m, true, false, false)
                }
                antes = p.first; tAntes = t0
                delay(40)
            }
            val st = runCatching { Dlna.estado(t) }.getOrNull()
            val ahora = SystemClock.elapsedRealtime()
            return Lectura(0, ahora, ahora, false, st == "STOPPED" || st == "NO_MEDIA_PRESENT", st == "PAUSED_PLAYBACK")
        }
        override suspend fun volumen(v: Float) { vol = v; runCatching { Dlna.ponerVolumen(t, (v * 100).toInt()) } }
        override suspend fun leerVolumen() = runCatching { Dlna.volumen(t) }.getOrNull()?.let { it / 100f }
        override suspend fun terminar() { runCatching { Dlna.detener(t) } }
    }

    // ───────── tele Roku (líder: arranca ella y los demás le caen exacto) ─────────
    class MiembroRoku(val t: Roku.Tele) : Miembro("r:" + t.id, t.nombre, "📺") {
        override val puedePreparar = false
        override val precisionMs = 30
        @Volatile private var pendiente: (() -> Boolean)? = null
        override suspend fun conectar() = Roku.estado(t) != null
        override suspend fun cargar(url: String, mime: String, titulo: String, artista: String, portada: String?, durMs: Long, posMs: Long): Boolean {
            pendiente = { Roku.tocar(t, url, mime, titulo, artista, portada) }; return true
        }
        override suspend fun prepararEn(ms: Long) {}
        override fun tocarAhora() {
            val p = pendiente
            if (p != null) { pendiente = null; runCatching { p() } } else runCatching { Roku.playPausa(t) }
        }
        override suspend fun pausar() { runCatching { Roku.playPausa(t) } }
        override suspend fun leer(): Lectura? {
            val t0 = SystemClock.elapsedRealtime()
            val r = Roku.estado(t) ?: return null
            val t1 = SystemClock.elapsedRealtime()
            return Lectura(r.posMs, t0, t1, r.estado == "play", r.estado == "stop" || r.estado == "close", r.estado == "pause")
        }
        override suspend fun volumen(v: Float) {}
        override suspend fun leerVolumen(): Float? = null
        override suspend fun terminar() { runCatching { Roku.detener(t) } }
    }

    // ───────────────────────── estado para la pantalla ─────────────────────────

    data class EstadoMiembro(
        val id: String, val nombre: String, val emoji: String, val errorMs: Int?, val volumen: Float,
        val ajusteMs: Long, val lider: Boolean, val vivo: Boolean, val fase: Fase,
    )
    data class Estado(
        val activa: Boolean = false,
        val miembros: List<EstadoMiembro> = emptyList(),
        val prueba: Boolean = false,
        /** Mientras se prepara una canción: cuántos ya dijeron «listo». */
        val preparando: Boolean = false,
        val listos: Int = 0,
        /** Calibración con micrófono andando: qué está haciendo (null = no). */
        val calibrando: String? = null,
    )

    private val _estado = MutableStateFlow(Estado())
    val estado: StateFlow<Estado> = _estado.asStateFlow()

    // ───────────────────────── el motor ─────────────────────────

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val candado = Mutex()
    private var sinc = Sincronizador()
    @Volatile private var miembros: List<Miembro> = emptyList()
    private var vigilante: Job? = null
    @Volatile private var cambiando = false
    @Volatile private var sonando = false
    @Volatile private var durActual = 0L
    /** Cambia con cada canción/pausa: los trabajos viejos se dan cuenta y se detienen. */
    @Volatile private var generacion = 0
    private val afinando = java.util.Collections.synchronizedSet(HashSet<String>())
    private lateinit var app: Context

    /** Para avisarle a [Transmision] (si se acabó la canción, avisos…). */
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
        miembros = lista
        lista.forEach { it.fase = Fase.CONECTANDO }
        _estado.value = Estado(activa = true, preparando = true)
        publicar()
        val ok = lista.map { m -> alcance.async { m to runCatching { m.conectar() }.getOrDefault(false) } }.awaitAll()
        val vivos = ok.filter { it.second }.map { it.first }
        ok.filter { !it.second }.forEach { (m, _) -> alAvisar?.invoke("${m.nombre} no contestó; la fiesta sigue sin él.") }
        miembros = vivos
        sinc = Sincronizador()
        vivos.forEach { m ->
            sinc.miembros[m.id] = Sincronizador.Miembro(m.id, m.puedePreparar, m.precisionMs).apply {
                ajusteMs = prefs().getLong("ajuste_" + m.id, 0)
                retrasoInicio = prefs().getFloat("inicio_" + m.id, retrasoInicio.toFloat()).toDouble()
            }
            runCatching { m.leerVolumen() }.getOrNull()?.let { m.vol = it }
        }
        _estado.value = Estado(activa = vivos.isNotEmpty(), preparando = true)
        publicar()
        return vivos.size
    }

    /** Espera a que el aparato diga «listo» (en pausa, en [posMs]). La Roku siempre está lista. */
    private suspend fun esperarListo(m: Miembro, posMs: Long, hasta: Long): Boolean {
        if (!m.puedePreparar) return true
        var primero: Long? = null
        while (reloj() < hasta) {
            val l = runCatching { m.leer() }.getOrNull()
            if (l != null && l.enPausa && (m.precisionMs >= 100 || abs(l.posMs - posMs) < 150)) {
                // ya está en pausa en su punto: un respiro más para que termine de llenar su memoria
                val p = primero ?: reloj().also { primero = it }
                if (reloj() - p >= 250) return true
            } else primero = null
            delay(if (m.precisionMs >= 100) 200 else 90)
        }
        return false
    }

    /** Carga la canción en todos (en pausa), espera a que TODOS digan «listo» y los arranca juntos. */
    suspend fun cancion(url: (Miembro) -> String?, mime: String, titulo: String, artista: String, portada: String?, durMs: Long, posMs: Long, tocarYa: Boolean = true) = candado.withLock {
        val gen = ++generacion
        cambiando = true
        durActual = durMs
        sonando = false
        sinc.cancionNueva(); sinc.inicio = null; sinc.pausaEn = posMs
        miembros.forEach { if (it.vivo) it.fase = Fase.CARGANDO }
        _estado.value = _estado.value.copy(preparando = true)
        publicar()
        val listos = miembros.map { m ->
            alcance.async {
                val u = url(m) ?: return@async m to false
                val cargo = runCatching { m.cargar(u, mime, titulo, artista, portada, durMs, posMs) }.getOrDefault(false)
                val ok = cargo && esperarListo(m, posMs, reloj() + if (m.precisionMs >= 100) 15_000 else 12_000)
                m.fase = if (ok) Fase.LISTO else Fase.FALLO
                publicar()
                m to ok
            }
        }.awaitAll()
        if (gen != generacion) { cambiando = false; _estado.value = _estado.value.copy(preparando = false); return@withLock }
        listos.filter { !it.second }.forEach { (m, _) -> alAvisar?.invoke("${m.nombre} no dijo «listo» a tiempo; la canción arranca en los demás y lo vuelvo a intentar con la siguiente.") }
        if (tocarYa) arrancarJuntos(posMs, gen) else { sinc.pausaEn = posMs; miembros.forEach { if (it.fase == Fase.LISTO) it.fase = Fase.PAUSA } }
        cambiando = false
        _estado.value = _estado.value.copy(preparando = false)
        publicar()
        vigilar()
    }

    /** Todos listos: a cada uno se le manda «tocar» en su milisegundo. Con Roku, ella arranca y los demás la esperan. */
    private fun arrancarJuntos(posMs: Long, gen: Int) {
        val listos = miembros.filter { it.fase == Fase.LISTO || it.fase == Fase.PAUSA }
        val lider = listos.firstOrNull { !it.puedePreparar }
        if (lider == null) {
            val plan = sinc.planArranque(posMs, reloj())
            listos.forEach { m -> plan[m.id]?.let { en -> sinc.tocado(m.id, en); disparar(m, en, gen) } }
        } else {
            // la Roku arranca cuando ella pueda; en cuanto se sepa su reloj, los demás le caen exacto
            sinc.inicio = reloj() + 1500 - posMs; sinc.liderFijo = false
            disparar(lider, reloj() + 5, gen)
            listos.filter { it !== lider }.forEach { it.fase = Fase.LISTO }
        }
        sonando = true
    }

    /**
     * Manda «tocar» en el milisegundo [en]: un hilo propio duerme hasta casi el momento y los últimos
     * milisegundos los cuenta sin dormirse (dormir no es exacto).
     */
    private fun disparar(m: Miembro, en: Long, gen: Int) {
        thread(isDaemon = true, name = "disparo-${m.id}") {
            runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }
            val metaNs = en * 1_000_000L
            while (true) {
                val falta = metaNs - SystemClock.elapsedRealtimeNanos()
                if (falta <= 0) break
                if (falta > 4_000_000) Thread.sleep(falta / 1_000_000 - 3) else Thread.yield()
            }
            if (gen != generacion) return@thread
            val t = reloj()
            m.tocarAhora()
            sinc.tocado(m.id, t)
            if (m.fase != Fase.FALLO) m.fase = if (m.puedePreparar) Fase.SONANDO else Fase.JUNTOS
            publicar()
        }
    }

    /** Vuelve a preparar SOLO a este aparato y lo dispara en su instante (los demás siguen sonando). */
    private fun redisparar(m: Miembro) {
        if (!m.puedePreparar || m.fase == Fase.FALLO || !afinando.add(m.id)) return
        val gen = generacion
        alcance.launch {
            try {
                m.fase = Fase.AFINANDO; publicar()
                repeat(3) {
                    if (gen != generacion || !sonando) return@launch
                    val colchon = if (m.precisionMs >= 100) 3500L else 1600L
                    val (pos, en) = sinc.planRedisparo(m.id, reloj(), colchon) ?: return@launch
                    runCatching { m.prepararEn(pos) }
                    val listo = esperarListo(m, pos, en - 30)
                    if (gen != generacion || !sonando) return@launch
                    if (listo && reloj() < en - 3) {
                        disparar(m, en, gen)
                        delay(en - reloj() + 50)
                        return@launch
                    }
                }
                alAvisar?.invoke("${m.nombre} tarda mucho en contestar; lo sigo intentando.")
            } finally { afinando.remove(m.id) }
        }
    }

    /** Lee a cada aparato y, si alguno se salió, lo vuelve a disparar. */
    private fun vigilar() {
        if (vigilante?.isActive == true) return
        vigilante = alcance.launch {
            val ultima = HashMap<String, Long>()
            val leyendo = java.util.Collections.synchronizedSet(HashSet<String>())
            val paradoDesde = java.util.concurrent.ConcurrentHashMap<String, Long>()
            while (isActive && _estado.value.activa) {
                delay(80)
                if (cambiando || !sonando) { publicar(); continue }
                val gen = generacion
                for (m in miembros) {
                    if (m.fase == Fase.FALLO || m.id in afinando) continue
                    val sm = sinc.miembros[m.id] ?: continue
                    val desdeTocar = reloj() - sm.tocadoEn
                    if (m.puedePreparar && desdeTocar < 700) continue          // recién disparado: que arranque
                    if (m.puedePreparar && sinc.lider() != null && !sinc.liderFijo) continue
                    val midiendo = sm.muestras.size < 8 || sm.error == null
                    val cada = when {
                        m.precisionMs >= 100 -> if (midiendo) 0L else 6000L     // la DLNA ya tarda ~1 s en cada lectura
                        sm.lider -> if (sinc.liderFijo) 2500L else 250L
                        midiendo -> 220L
                        else -> 3000L                                           // ya están juntos: solo se vigila
                    }
                    if (reloj() - (ultima[m.id] ?: 0) < cada) continue
                    if (!leyendo.add(m.id)) continue
                    ultima[m.id] = reloj()
                    alcance.launch {
                        val l = try { runCatching { m.leer() }.getOrNull() } finally { leyendo.remove(m.id) }
                        if (l == null || gen != generacion || !sonando) return@launch
                        // un aparato que se quedó parado mientras los demás suenan: se vuelve a disparar
                        if (!l.sonando && !l.termino && m.puedePreparar && m.id !in afinando) {
                            val desde = paradoDesde.getOrPut(m.id) { reloj() }
                            if (reloj() - desde > 2500) { paradoDesde.remove(m.id); redisparar(m) }
                            return@launch
                        } else paradoDesde.remove(m.id)
                        val yaSabia = sm.aprendido
                        val acc = sinc.lectura(m.id, l.posMs, l.enviado, l.recibido, l.sonando)
                        if (!yaSabia && sm.aprendido && ::app.isInitialized) prefs().edit().putFloat("inicio_" + m.id, sm.retrasoInicio.toFloat()).apply()
                        if (m.puedePreparar && sm.error != null && m.id !in afinando) {
                            m.fase = if (abs(sm.error!!) <= sm.tolerancia) Fase.JUNTOS else Fase.SONANDO
                        }
                        for (a in acc) when (a) {
                            is Sincronizador.Accion.Redisparar -> miembros.firstOrNull { it.id == a.id }?.let { redisparar(it) }
                        }
                        // se acabó la canción (el líder manda; si no hay, un aparato de Google que diga «terminé»)
                        if (l.termino && sonando && posicion() > 5000 && (sm.lider || (sinc.lider() == null && durActual <= 0 && m is MiembroGoogle))) {
                            sonando = false; alTerminarCancion?.invoke()
                        }
                        publicar()
                    }
                }
                if (sinc.lider() == null && durActual > 0 && posicion() >= durActual + 300 && sonando) {
                    sonando = false; alTerminarCancion?.invoke()
                }
                publicar()
            }
        }
    }

    private fun publicar() {
        val ms = miembros
        _estado.value = _estado.value.copy(
            listos = ms.count { it.fase == Fase.LISTO || it.fase == Fase.SONANDO || it.fase == Fase.JUNTOS || it.fase == Fase.AFINANDO || it.fase == Fase.PAUSA },
            miembros = ms.map { m ->
                val sm = sinc.miembros[m.id]
                EstadoMiembro(m.id, m.nombre, m.emoji, sm?.error?.let { Math.round(it).toInt() }, m.vol, sm?.ajusteMs ?: 0, sm?.lider == true, m.vivo, m.fase)
            },
        )
    }

    // ───────────────────────── controles ─────────────────────────

    suspend fun pausar() {
        if (!sonando) return
        generacion++
        sonando = false
        sinc.pausar(reloj())
        miembros.map { m -> alcance.async { runCatching { m.pausar() } } }.awaitAll()
        miembros.forEach { if (it.fase != Fase.FALLO) it.fase = Fase.PAUSA }
        publicar()
    }

    /** Sigue desde la pausa: todos se acomodan en el mismo punto, dicen «listo» y arrancan juntos. */
    suspend fun seguir() = candado.withLock {
        if (sonando) return@withLock
        val gen = ++generacion
        val pos = sinc.pausaEn
        cambiando = true
        sinc.cancionNueva()
        val lider = miembros.firstOrNull { !it.puedePreparar }
        miembros.filter { it.puedePreparar && it.fase != Fase.FALLO }.map { m ->
            alcance.async {
                runCatching { m.prepararEn(pos) }
                m.fase = if (esperarListo(m, pos, reloj() + 8000)) Fase.LISTO else Fase.FALLO
                publicar()
            }
        }.awaitAll()
        if (gen != generacion) { cambiando = false; return@withLock }
        if (lider != null) lider.fase = Fase.LISTO
        arrancarJuntos(pos, gen)
        cambiando = false
        publicar()
        vigilar()
    }

    /** Brinca todos al mismo punto (preparados y disparados juntos). Con Roku no se puede. */
    suspend fun irA(ms: Long): Boolean {
        if (miembros.any { !it.puedePreparar }) return false
        if (sonando) { generacion++; sonando = false }
        sinc.pausaEn = ms.coerceAtLeast(0); sinc.inicio = null
        seguir()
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

    /** Ajuste fino de un aparato (se guarda para la próxima fiesta). Al cambiarlo, ese aparato se vuelve a disparar. */
    fun ajuste(id: String, ms: Long) {
        val sm = sinc.miembros[id] ?: return
        val nuevo = ms.coerceIn(-1500, 1500)
        if (nuevo == sm.ajusteMs) return
        sm.ajusteMs = nuevo
        if (::app.isInitialized) prefs().edit().putLong("ajuste_$id", sm.ajusteMs).apply()
        publicar()
        ajustePendiente?.cancel()
        // se espera a que deje de mover la barra para volverlo a disparar una sola vez
        ajustePendiente = alcance.launch {
            delay(700)
            if (!sonando) return@launch
            val m = miembros.firstOrNull { it.id == id } ?: return@launch
            if (sm.lider) { sinc.liderFijo = false; sm.muestras.clear() } else redisparar(m)
        }
    }
    private var ajustePendiente: Job? = null

    suspend fun terminar() {
        generacion++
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

    // ───────────────────────── calibrar con el micrófono ─────────────────────────

    /** Resultado de calibrar un aparato: lo que tarda su bocina (ms) o por qué no se pudo. */
    data class Calibracion(val id: String, val nombre: String, val retrasoMs: Long?, val nota: String)

    /**
     * Pone 4 golpecitos en UN aparato a la vez, los escucha con el micrófono del celular y mide CUÁNDO
     * salen de verdad por su bocina (comparado con dónde dice el aparato que va la canción). Con eso se
     * pone solo el ajuste fino de cada uno. Lo grabado no se guarda: se analiza y se borra.
     */
    suspend fun calibrar(ctx: Context, url: (Miembro) -> String?): List<Calibracion> = candado.withLock {
        val gen = ++generacion
        sonando = false
        cambiando = true
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
        val res = ArrayList<Calibracion>()
        try {
            miembros.map { m -> alcance.async { runCatching { m.pausar() } } }.awaitAll()
            val lista = miembros.filter { it.fase != Fase.FALLO }
            for ((n, m) in lista.withIndex()) {
                if (gen != generacion) break
                aviso("🎤 Escuchando a ${m.nombre} (${n + 1} de ${lista.size})…")
                res += calibrarUno(m, url(m), am, gen)
            }
            // el ajuste de cada uno es lo que tarda MÁS que el más rápido (así ninguno se adelanta de más)
            val buenos = res.filter { it.retrasoMs != null }
            if (buenos.isNotEmpty()) {
                val base = buenos.minOf { it.retrasoMs!! }
                buenos.forEach { c ->
                    sinc.miembros[c.id]?.let { sm ->
                        sm.ajusteMs = (c.retrasoMs!! - base).coerceIn(-1500, 1500)
                        if (::app.isInitialized) prefs().edit().putLong("ajuste_${c.id}", sm.ajusteMs).apply()
                    }
                }
            }
        } finally {
            cambiando = false
            _estado.value = _estado.value.copy(calibrando = null)
            publicar()
        }
        res
    }

    private fun aviso(t: String) { _estado.value = _estado.value.copy(calibrando = t) }

    private suspend fun calibrarUno(m: Miembro, u: String?, am: android.media.AudioManager?, gen: Int): Calibracion {
        if (u == null) return Calibracion(m.id, m.nombre, null, "No pude preparar los golpes.")
        val g = Microfono.empezar(am) ?: return Calibracion(m.id, m.nombre, null, "No pude usar el micrófono (¿le diste permiso?).")
        try {
            if (!runCatching { m.cargar(u, "audio/wav", "Calibrando la fiesta", "Cocoteando ATM", null, 7000, 0) }.getOrDefault(false))
                return Calibracion(m.id, m.nombre, null, "No quiso cargar los golpes.")
            if (!esperarListo(m, 0, reloj() + 12_000)) return Calibracion(m.id, m.nombre, null, "No dijo «listo» a tiempo.")
            delay(300)
            m.tocarAhora()
            // se mide dónde va (lecturas finas) mientras suenan los golpes
            val muestras = ArrayList<Sincronizador.Muestra>()
            val fin = reloj() + 6800
            while (reloj() < fin && gen == generacion) {
                runCatching { m.leer() }.getOrNull()?.let { l -> if (l.sonando && l.posMs > 0 && l.recibido - l.enviado < 400) muestras += Sincronizador.Muestra(l.posMs, l.enviado, l.recibido) }
                delay(if (m.precisionMs >= 100) 50 else 150)
            }
            runCatching { m.pausar() }
            val cero = Sincronizador.ceroDe(muestras, temprano = !m.puedePreparar)
                ?: return Calibracion(m.id, m.nombre, null, "No me dijo bien dónde iba la canción.")
            val audio = g.copia()
            val retrasos = Microfono.golpesMs.toList().mapNotNull { c ->
                val desde = g.muestraDe(cero + c - 120)
                val hasta = g.muestraDe(cero + c + 900)
                if (desde < 1 || hasta > audio.size) return@mapNotNull null
                Microfono.inicioGolpe(audio, desde, hasta)?.let { i -> g.horaDe(i) - cero - c }
            }.sorted()
            if (retrasos.size < 3) return Calibracion(m.id, m.nombre, null, "No se oyeron bien sus golpes: súbele el volumen o acércate a esa bocina.")
            // los golpes deben coincidir entre sí; si no, algo sonó encima
            val medio = retrasos.subList(retrasos.size / 2 - (if (retrasos.size % 2 == 0) 1 else 0), retrasos.size / 2 + 1).average()
            val dispersos = retrasos.count { abs(it - medio) > 15 }
            if (dispersos > 1) return Calibracion(m.id, m.nombre, null, "Hubo ruido encima de sus golpes; repite en silencio.")
            return Calibracion(m.id, m.nombre, Math.round(medio), "Su bocina tarda ${Math.round(medio)} ms en sacar el sonido.")
        } finally {
            g.parar(); g.borrar()
        }
    }

    /** Aplausos para comprobar de oído: un golpe cada segundo (y uno más fuerte cada 4). 40 segundos. */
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

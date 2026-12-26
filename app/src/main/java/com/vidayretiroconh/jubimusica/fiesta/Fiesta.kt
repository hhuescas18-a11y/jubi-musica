package com.vidayretiroconh.jubimusica.fiesta

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.vidayretiroconh.jubimusica.data.AdnCancion
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.data.Letra
import com.vidayretiroconh.jubimusica.playback.ServidorLocal
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Fiesta Cocoteando: todos tus amigos ven la letra en su celular, al mismo tiempo que tú.
 * Tú (el celular que pone la música) eres «DJ Cocoteando»; ellos solo miran y reaccionan.
 */
object Fiesta {

    data class Invitado(val id: String, val nombre: String, val silenciado: Boolean)

    data class Resumen(val duracionMs: Long, val canciones: Int, val invitados: Int, val reacciones: Int, val masCoreada: String?)

    data class Estado(
        val activa: Boolean = false,
        val codigo: String = "",
        val url: String? = null,
        val red: String? = null,
        val conectados: Int = 0,
        val invitados: List<Invitado> = emptyList(),
        val pedidos: List<ServidorFiesta.Pedido> = emptyList(),
        val reacciones: Boolean = true,
        val pedidosAbiertos: Boolean = true,
        val portadas: Boolean = true,
        val puertaCerrada: Boolean = false,
        val oculta: Boolean = false,
        val retrasoBocinaMs: Int = 0,
        val cerrarTrasMin: Int = 30,
        val inicio: Long = 0L,
        val totalReacciones: Int = 0,
        val ultimoResumen: Resumen? = null,
        val ruleta: String? = null,
        val sinNadieAunMin: Int = 0,
    )

    private val _estado = MutableStateFlow(Estado())
    val estado: StateFlow<Estado> = _estado.asStateFlow()
    private val _reacciones = MutableSharedFlow<ServidorFiesta.Reaccion>(extraBufferCapacity = 64)
    /** Las reacciones que mandan tus amigos (para que floten en tu pantalla). */
    val reacciones: SharedFlow<ServidorFiesta.Reaccion> = _reacciones.asSharedFlow()
    private val _avisos = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val avisos: SharedFlow<String> = _avisos.asSharedFlow()

    val activa: Boolean get() = _estado.value.activa

    private var servidor: ServidorFiesta? = null
    private var app: Context? = null
    private val principal = Handler(Looper.getMainLooper())
    private val apagarLuego = Runnable { if (!activa) { servidor?.apagar(); servidor = null } }

    /** Para servir la portada de la canción que suena (la pone el ViewModel). */
    @Volatile var portadaDe: (String) -> ByteArray? = { null }

    /** Lo que la pantalla ya tiene de la canción (letra editada, traducción, karaoke). Si la pantalla se cerró, se lee del disco. */
    class Extra(val letra: Letra?, val traduccion: List<String>?, val karaoke: Boolean)
    @Volatile var extraDe: ((String) -> Extra?)? = null

    private val alcance = kotlinx.coroutines.MainScope()
    private var bucle: kotlinx.coroutines.Job? = null

    /**
     * Mientras dure la fiesta: cada ratito revisa qué suena y en qué segundo va, directo del reproductor.
     * Vive en la app (no en la pantalla): sigue aunque salgas de Cocoteando, abras otra app o apagues la pantalla,
     * mientras suene la música. Solo manda algo cuando cambia (canción, pausa, adelantar) y un recordatorio cada 5 s.
     */
    fun arrancar(ctx: Context) {
        val a = ctx.applicationContext
        bucle?.cancel()
        bucle = alcance.launch {
            val jubi = a as? com.vidayretiroconh.jubimusica.JubiApp
            val player = com.vidayretiroconh.jubimusica.playback.Reproductor.obtener(a)
            var firma = ""
            var idLetra: String? = null; var letraDisco: Letra? = null; var trDisco: List<String>? = null
            var idAdn: String? = null; var adnDisco: AdnCancion? = null
            var ultPos = 0L; var ultReloj = 0L; var ultSon = false; var ultVel = 1f; var ultEnvio = 0L; var ultRetraso = Int.MIN_VALUE
            while (activa) {
                runCatching {
                    val trans = com.vidayretiroconh.jubimusica.playback.Transmision.activa
                    val te = com.vidayretiroconh.jubimusica.playback.Transmision.estado.value
                    val id = (if (trans) te.cancionId else null) ?: player.currentMediaItem?.mediaId
                    val c = id?.let { i -> jubi?.biblioteca?.estado?.value?.canciones?.firstOrNull { it.id == i } }
                    val extra = id?.let { extraDe?.invoke(it) }
                    if (c != null && extra == null && idLetra != c.id) {
                        idLetra = c.id
                        letraDisco = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { jubi?.biblioteca?.leerLetra(c) }.getOrNull() }
                        trDisco = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching { java.io.File(a.filesDir, "traducciones/${c.id}-es.txt").takeIf { it.exists() }?.readLines()?.drop(1) }.getOrNull()
                        }
                    }
                    val letra = extra?.letra ?: letraDisco?.takeIf { idLetra == c?.id }
                    val tr = (extra?.traduccion ?: trDisco?.takeIf { idLetra == c?.id })?.takeIf { letra != null && it.size == letra.lineas.size }
                    val kar = extra?.karaoke ?: false
                    // el ADN: el que ya tiene la pantalla o, si no, el guardado en el celular (se lee una vez por canción)
                    if (c != null && idAdn != c.id) { idAdn = c.id; adnDisco = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.vidayretiroconh.jubimusica.data.ServicioAdn.leer(a, c.id) } }
                    val adn = com.vidayretiroconh.jubimusica.data.AdnActual.adn?.takeIf { com.vidayretiroconh.jubimusica.data.AdnActual.id == c?.id } ?: adnDisco?.takeIf { idAdn == c?.id }
                    val f = "${c?.id}|${letra?.lineas?.size}|${letra?.lineas?.firstOrNull()?.tiempoMs}|${letra?.sincronizada}|${tr?.size}|$kar|${adn != null}|${_estado.value.portadas}"
                    if (f != firma && c != null) { firma = f; publicarCancion(c, letra, tr, kar, adn); ultEnvio = 0L }
                    val reloj = SystemClock.elapsedRealtime()
                    val pos = if (trans) com.vidayretiroconh.jubimusica.playback.Transmision.posicionAhora() else player.currentPosition
                    val son = if (trans) te.sonando else player.isPlaying
                    val vel = player.playbackParameters.speed
                    val esperado = ultPos + if (ultSon) ((reloj - ultReloj) * ultVel).toLong() else 0L
                    val retraso = _estado.value.retrasoBocinaMs
                    if (son != ultSon || kotlin.math.abs(pos - esperado) > 250 || vel != ultVel || reloj - ultEnvio > 5000 || retraso != ultRetraso) {
                        publicarTiempo(pos, reloj, son, vel)
                        ultEnvio = reloj; ultRetraso = retraso
                    }
                    ultPos = pos; ultReloj = reloj; ultSon = son; ultVel = vel
                    latido(son, pos)
                }
                kotlinx.coroutines.delay(300)
            }
        }
    }

    // estadísticas de la fiesta (se guardan por si la app se cierra y revive)
    private val canciones = LinkedHashMap<String, String>()   // id → título
    private val reacPorCancion = HashMap<String, Int>()
    private val invitadosVistos = HashSet<String>()
    @Volatile private var cancionActual: Pair<String, String>? = null
    private var callado = 0L
    private var ultimoGuardado = 0L

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("fiesta", Context.MODE_PRIVATE)

    /** ¿La fiesta se cortó de golpe (la app se cerró) hace poco? Entonces revive con el mismo código. */
    fun debeRevivir(ctx: Context): String? {
        val p = prefs(ctx)
        if (!p.getBoolean("activa", false)) return null
        val vivo = p.getLong("vivo", 0L)
        if (System.currentTimeMillis() - vivo > 60 * 60_000L) { p.edit().putBoolean("activa", false).apply(); return null }
        return p.getString("codigo", null)
    }

    /** Abre la fiesta. Regresa false si no se pudo prender el servidor. */
    fun abrir(ctx: Context, codigoGuardado: String? = null): Boolean {
        app = ctx.applicationContext
        principal.removeCallbacks(apagarLuego)
        val p = prefs(ctx)
        val revive = codigoGuardado != null
        val codigo = codigoGuardado ?: ServidorFiesta.codigoNuevo()
        val s = servidor ?: ServidorFiesta(Proveedor(ctx.applicationContext)).also { servidor = it }
        val e0 = _estado.value
        s.reacciones = p.getBoolean("op_reac", true)
        s.pedidos = p.getBoolean("op_ped", true)
        s.portadas = p.getBoolean("op_por", true)
        s.puertaCerrada = false
        if (!s.encender(codigo)) return false
        if (!revive) {
            canciones.clear(); reacPorCancion.clear(); invitadosVistos.clear()
        } else restaurarStats(p)
        val inicio = if (revive) p.getLong("inicio", System.currentTimeMillis()) else System.currentTimeMillis()
        p.edit().putBoolean("activa", true).putString("codigo", codigo).putLong("inicio", inicio).putLong("vivo", System.currentTimeMillis()).apply()
        _estado.value = e0.copy(
            activa = true, codigo = codigo, inicio = inicio, oculta = false, puertaCerrada = false,
            reacciones = s.reacciones, pedidosAbiertos = s.pedidos, portadas = s.portadas,
            retrasoBocinaMs = p.getInt("op_retraso", 0), cerrarTrasMin = p.getInt("op_cerrar", 30),
            conectados = 0, invitados = emptyList(), pedidos = emptyList(), ruleta = null, sinNadieAunMin = 0,
        )
        refrescarRed()
        callado = 0L
        return true
    }

    /** Termina la fiesta: a todos les sale la despedida con el resumen. */
    fun terminar(ctx: Context? = app): Resumen? {
        val s = servidor ?: return null
        if (!activa) return null
        val r = resumen()
        val fin = "{\"dur\":${r.duracionMs},\"can\":${r.canciones},\"inv\":${r.invitados},\"reac\":${r.reacciones},\"top\":${r.masCoreada?.let { ServidorFiesta.texto(it) } ?: "null"}}"
        s.terminar(fin)
        ctx?.let { prefs(it).edit().putBoolean("activa", false).apply() }
        bucle?.cancel(); bucle = null
        _estado.value = _estado.value.copy(activa = false, ultimoResumen = r, conectados = 0, invitados = emptyList(), pedidos = emptyList(), ruleta = null)
        // el link sigue enseñando la despedida un rato; luego se apaga solo
        principal.removeCallbacks(apagarLuego)
        principal.postDelayed(apagarLuego, 30 * 60_000L)
        // la red de la fiesta se apaga un minuto después, para que todos alcancen a ver la despedida
        principal.postDelayed({ if (!activa) WifiFiesta.apagar() }, 60_000L)
        return r
    }

    fun resumen(): Resumen {
        val e = _estado.value
        val top = reacPorCancion.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key?.let { canciones[it] }
        return Resumen(System.currentTimeMillis() - e.inicio, canciones.size, invitadosVistos.size, servidor?.totalReacciones?.plus(reacGuardadas) ?: 0, top)
    }
    private var reacGuardadas = 0

    // ───────────── lo que suena ─────────────

    /** Manda la canción nueva (con su letra, traducción y coros) a todos. */
    fun publicarCancion(c: Cancion?, letra: Letra?, traduccion: List<String>?, karaoke: Boolean, adn: AdnCancion?) {
        val s = servidor ?: return
        if (!activa) return
        if (c == null) return
        cancionActual = c.id to c.titulo
        val sb = StringBuilder("{")
        sb.append("\"id\":").append(ServidorFiesta.texto(c.id))
        sb.append(",\"ti\":").append(ServidorFiesta.texto(c.titulo))
        sb.append(",\"ar\":").append(ServidorFiesta.texto(c.artista))
        sb.append(",\"dur\":").append(c.duracionMs)
        sb.append(",\"por\":").append(s.portadas && c.portadaUri != null)
        sb.append(",\"kar\":").append(karaoke)
        val lineas = letra?.lineas?.filter { it.texto.isNotBlank() || letra.sincronizada }
        if (lineas.isNullOrEmpty()) sb.append(",\"l\":null") else {
            sb.append(",\"sinc\":").append(letra.sincronizada)
            sb.append(",\"l\":[")
            lineas.forEachIndexed { i, l -> if (i > 0) sb.append(','); sb.append('[').append(l.tiempoMs).append(',').append(ServidorFiesta.texto(l.texto)).append(']') }
            sb.append(']')
            if (traduccion != null && traduccion.size == letra.lineas.size) {
                val tr = letra.lineas.indices.filter { letra.lineas[it].texto.isNotBlank() || letra.sincronizada }.map { traduccion[it] }
                sb.append(",\"tr\":[").append(tr.joinToString(",") { ServidorFiesta.texto(it) }).append(']')
            }
        }
        sb.append(",\"coros\":[").append(coros(adn).joinToString(",") { "[${it.first},${it.second}]" }).append("]")
        // el ADN de la canción: con él, los efectos de fondo de tus amigos laten con ESTA canción (aunque su celular no la oiga)
        if (adn != null) sb.append(",\"adn\":").append(adnJson(adn))
        sb.append('}')
        s.publicarCancion(sb.toString())
    }

    private fun adnJson(a: AdnCancion): String {
        val b64 = java.util.Base64.getEncoder()
        fun fl(x: FloatArray, dec: Int) = x.joinToString(",") { if (dec == 2) ((it * 100).toInt() / 100f).toString() else ((it * 1000).toInt() / 1000f).toString() }
        fun pista(p: ByteArray?) = if (p == null) "null" else "\"" + b64.encodeToString(p) + "\""
        return "{\"fps\":${AdnCancion.FPS},\"d\":${a.dur},\"f\":${a.fuerza},\"b\":${a.baile},\"c\":${a.climax},\"s\":${a.semilla}," +
            "\"gt\":[${fl(a.golpesT, 3)}],\"gv\":[${fl(a.golpesV, 2)}],\"pt\":[${fl(a.platT, 3)}],\"pv\":[${fl(a.platV, 2)}]," +
            "\"ba\":${pista(a.bajo)},\"in\":${pista(a.intensidad)},\"mo\":${pista(a.momento)},\"al\":${pista(a.alto)},\"si\":${pista(a.silencio)},\"vo\":${pista(a.voz)}}"
    }

    /** Manda en qué segundo va la canción, medido con el reloj del DJ. */
    fun publicarTiempo(posMs: Long, relojMs: Long, sonando: Boolean, velocidad: Float) {
        val s = servidor ?: return
        if (!activa) return
        val d = _estado.value.retrasoBocinaMs
        s.publicarTiempo("{\"p\":$posMs,\"e\":$relojMs,\"s\":$sonando,\"r\":$velocidad,\"d\":${-d}}")
    }

    /** Cada ratito: cuenta las canciones, guarda por si la app se cierra y cierra la fiesta si nadie la usa. */
    fun latido(sonando: Boolean, posMs: Long) {
        if (!activa) return
        val ahora = SystemClock.elapsedRealtime()
        cancionActual?.let { (id, ti) -> if (sonando && posMs > 20_000 && id !in canciones) canciones[id] = ti }
        if (sonando) callado = 0L else if (callado == 0L) callado = ahora
        val e = _estado.value
        if (callado != 0L && ahora - callado > e.cerrarTrasMin * 60_000L) { terminar(); _avisos.tryEmit("La fiesta se cerró sola: la música estuvo parada ${e.cerrarTrasMin} minutos."); return }
        val min = ((System.currentTimeMillis() - e.inicio) / 60_000L).toInt()
        if (e.conectados == 0 && invitadosVistos.isEmpty() && min != e.sinNadieAunMin) _estado.value = e.copy(sinNadieAunMin = min)
        if (ahora - ultimoGuardado > 30_000L) { ultimoGuardado = ahora; app?.let { guardarStats(prefs(it)) } }
    }

    // ───────────── controles del DJ ─────────────

    fun ponerReacciones(si: Boolean) { servidor?.reacciones = si; guardarOp("op_reac", si); servidor?.enviarInfo(); _estado.value = _estado.value.copy(reacciones = si) }
    fun ponerPedidos(si: Boolean) { servidor?.pedidos = si; guardarOp("op_ped", si); servidor?.enviarInfo(); _estado.value = _estado.value.copy(pedidosAbiertos = si) }
    fun ponerPortadas(si: Boolean) { servidor?.portadas = si; guardarOp("op_por", si); _estado.value = _estado.value.copy(portadas = si) }
    fun cerrarPuerta(si: Boolean) { servidor?.puertaCerrada = si; _estado.value = _estado.value.copy(puertaCerrada = si) }
    fun ocultar(si: Boolean) { servidor?.publicarModo(if (si) "oculta" else "vivo"); _estado.value = _estado.value.copy(oculta = si) }
    fun ponerRetraso(ms: Int) { app?.let { prefs(it).edit().putInt("op_retraso", ms).apply() }; _estado.value = _estado.value.copy(retrasoBocinaMs = ms) }
    fun ponerCierre(min: Int) { app?.let { prefs(it).edit().putInt("op_cerrar", min).apply() }; _estado.value = _estado.value.copy(cerrarTrasMin = min) }
    fun silenciar(id: String, si: Boolean) { servidor?.silenciar(id, si); refrescarInvitados() }
    fun sacar(id: String) { servidor?.sacar(id); refrescarInvitados() }
    fun quitarPedido(num: Long) { servidor?.quitarPedido(num) }

    /** «Listo»: a quien lo pidió (y solo a esa persona) le sale que el DJ ya vio su pedido; ya puede pedir otra. */
    fun pedidoVisto(p: ServidorFiesta.Pedido) {
        val s = servidor ?: return
        s.avisarA(p.invitadoId, aviso("visto", "DJ Cocoteando ya vio tu pedido 👀", "«${p.cancion}»" + (if (p.dedica.isNotBlank()) " · 💌 para ${p.dedica}" else "")))
        s.quitarPedido(p.num)
    }

    private fun aviso(tipo: String, titulo: String, texto: String) =
        "{\"tipo\":\"$tipo\",\"titulo\":${ServidorFiesta.texto(titulo)},\"texto\":${ServidorFiesta.texto(texto)}}"

    /**
     * «¿A quién le toca cantar?»: a quien le toca le sale en SU celular «¡Diego, te toca a ti!»
     * y a todos los demás «¡Le toca a Diego!». Sin [id], se escoge al azar.
     */
    fun ruleta(id: String? = null): String? {
        val s = servidor ?: return null
        val lista = _estado.value.invitados
        val n = (if (id != null) lista.firstOrNull { it.id == id } else (lista.filter { it.nombre.isNotBlank() }.ifEmpty { lista }).randomOrNull()) ?: return null
        val nombre = n.nombre.ifBlank { "alguien de la fiesta" }
        s.avisarA(n.id, aviso("tetoca", if (n.nombre.isNotBlank()) "¡${n.nombre}, te toca a ti!" else "¡Te toca a ti!", "Escoge la que sigue y ¡a cantar! Todos te están viendo 👀"))
        s.avisarMenos(n.id, aviso("ruleta", "¡Le toca a $nombre!", "Échenle porras 👏"))
        _estado.value = _estado.value.copy(ruleta = nombre)
        return nombre
    }

    /** «¡Todos a cantar juntos!»: a todos les sale el aviso grande. */
    fun todosACantar() { servidor?.avisar(aviso("todos", "¡Todos a cantar juntos!", "Esta nos la sabemos todos 🍻")) }

    /**
     * Enseña la dedicatoria de un pedido en todas las pantallas: con el nombre de quien la mandó o anónima (tú decides).
     */
    fun dedicar(p: ServidorFiesta.Pedido, anonima: Boolean) {
        val s = servidor ?: return
        s.avisar(aviso("dedica", tituloDedicatoria(p, anonima), textoDedicatoria(p)))
    }
    fun tituloDedicatoria(p: ServidorFiesta.Pedido, anonima: Boolean) =
        if (anonima || p.nombre.isBlank()) "Alguien dedica esta canción" else "${p.nombre} dedica esta canción"
    fun textoDedicatoria(p: ServidorFiesta.Pedido): String {
        // «para la culera de mi ex», «a Ana», «Ana»: siempre queda «para …» una sola vez
        val d = p.dedica.trim().replace(Regex("^(para|pa'|pa|a)\\s+", RegexOption.IGNORE_CASE), "")
        return "«${p.cancion}» para ${d.ifBlank { "todos" }}"
    }

    /** Un mensaje tuyo con la letra de Cocoteando: para todos ([id] nulo) o solo para una persona. */
    fun mensaje(texto: String, id: String?): Boolean {
        val s = servidor ?: return false
        val t = ServidorFiesta.limpiar(texto, 140)
        if (t.isBlank()) return false
        return if (id == null) { s.avisar(aviso("mensaje", "DJ Cocoteando dice:", t)); true }
        else {
            val n = _estado.value.invitados.firstOrNull { it.id == id }?.nombre?.ifBlank { null }
            s.avisarA(id, aviso("mensaje", if (n != null) "$n, DJ Cocoteando te dice:" else "DJ Cocoteando te dice:", t))
        }
    }

    // ───────────── red y link ─────────────

    @Volatile var ipPuntoDeAcceso: java.net.InetAddress? = null

    /** El link de la fiesta y la red por la que van a entrar. */
    fun refrescarRed() {
        val s = servidor ?: return
        val ip = ipPuntoDeAcceso ?: ipDeFiesta()
        val url = ip?.let { "http://${it.hostAddress}:${s.puerto}/?c=${_estado.value.codigo}" }
        _estado.value = _estado.value.copy(url = url, red = ip?.hostAddress)
    }

    /** La dirección del celular en el Wi-Fi o en su punto de acceso (la que los invitados pueden alcanzar). */
    private fun ipDeFiesta(): java.net.InetAddress? = runCatching {
        val todas = NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { i -> i.inetAddresses.toList().filter { it is Inet4Address && it.isSiteLocalAddress }.map { i.name to it } }
        (todas.firstOrNull { it.first.startsWith("wlan") } ?: todas.firstOrNull { it.first.startsWith("ap") || it.first.startsWith("swlan") }
            ?: todas.firstOrNull { !it.first.startsWith("rmnet") && !it.first.startsWith("ccmni") } ?: ServidorLocal.miIp()?.let { "x" to it })?.second
    }.getOrNull()

    // ───────────── interno ─────────────

    private fun coros(adn: AdnCancion?): List<Pair<Long, Long>> {
        val a = adn?.alto ?: return emptyList()
        val fps = AdnCancion.FPS
        val res = ArrayList<Pair<Long, Long>>()
        var ini = -1
        for (i in 0..a.size) {
            val alto = i < a.size && (a[i].toInt() and 0xff) > 127
            if (alto && ini < 0) ini = i
            if (!alto && ini >= 0) {
                val dur = (i - ini) / fps
                if (dur >= 6f) res += (ini / fps * 1000).toLong() to (i / fps * 1000).toLong()
                ini = -1
            }
        }
        return res
    }

    private fun refrescarInvitados() {
        val s = servidor ?: return
        val lista = s.invitados.values.sortedBy { it.llego }.map { Invitado(it.id, it.nombre, s.estaSilenciado(it.id)) }
        invitadosVistos.addAll(s.invitados.keys)
        _estado.value = _estado.value.copy(conectados = s.conectados, invitados = lista, pedidos = s.pedidosPendientes.toList(), totalReacciones = s.totalReacciones + reacGuardadas)
    }

    private fun guardarOp(k: String, v: Boolean) { app?.let { prefs(it).edit().putBoolean(k, v).apply() } }

    private fun guardarStats(p: android.content.SharedPreferences) {
        val can = canciones.entries.joinToString("\u0001") { it.key + "\u0002" + it.value }
        val rc = reacPorCancion.entries.joinToString("\u0001") { it.key + "\u0002" + it.value }
        p.edit().putLong("vivo", System.currentTimeMillis()).putString("st_can", can).putString("st_rc", rc)
            .putStringSet("st_inv", HashSet(invitadosVistos)).putInt("st_reac", (servidor?.totalReacciones ?: 0) + reacGuardadas).apply()
    }

    private fun restaurarStats(p: android.content.SharedPreferences) {
        canciones.clear(); reacPorCancion.clear(); invitadosVistos.clear()
        p.getString("st_can", "")!!.split('\u0001').filter { it.contains('\u0002') }.forEach { canciones[it.substringBefore('\u0002')] = it.substringAfter('\u0002') }
        p.getString("st_rc", "")!!.split('\u0001').filter { it.contains('\u0002') }.forEach { reacPorCancion[it.substringBefore('\u0002')] = it.substringAfter('\u0002').toIntOrNull() ?: 0 }
        invitadosVistos.addAll(p.getStringSet("st_inv", emptySet()) ?: emptySet())
        reacGuardadas = p.getInt("st_reac", 0)
    }

    /** Los efectos que viajan a los celulares de los invitados (los que no necesitan nada extra de la app). */
    val PARA_INVITADOS = listOf("FUEGO", "GALAXIA", "AURORA", "ESTRELLAS", "SEDA", "ECLIPSE", "HALO", "VELAS", "CONSTELACIONES")

    private class Proveedor(val ctx: Context) : ServidorFiesta.Proveedor {
        private val cacheArchivos = HashMap<String, ByteArray>()
        private val cachePortadas = LinkedHashMap<String, ByteArray>()
        override fun archivo(nombre: String): ByteArray? = synchronized(cacheArchivos) {
            cacheArchivos[nombre] ?: runCatching { ctx.assets.open("fiesta/$nombre").use { it.readBytes() } }.getOrNull()?.also { if (nombre != "index.html") cacheArchivos[nombre] = it }
        }
        override fun portada(id: String): ByteArray? = synchronized(cachePortadas) {
            cachePortadas[id] ?: runCatching { portadaDe(id) }.getOrNull()?.also { cachePortadas[id] = it; if (cachePortadas.size > 4) cachePortadas.remove(cachePortadas.keys.first()) }
        }
        override fun reloj(): Long = SystemClock.elapsedRealtime()
        /** Los mismos efectos de la app (su código de luz), para el fondo de los invitados. */
        override fun sombreador(nombre: String): String? =
            if (nombre in PARA_INVITADOS) com.vidayretiroconh.jubimusica.ui.components.Sombreadores.TODOS.firstOrNull { it.first == nombre }?.second else null
        override fun cambio(tipo: String, dato: Any?) {
            principal.post {
                when (tipo) {
                    "reaccion" -> (dato as? ServidorFiesta.Reaccion)?.let { r ->
                        _reacciones.tryEmit(r)
                        cancionActual?.first?.let { reacPorCancion[it] = (reacPorCancion[it] ?: 0) + 1 }
                    }
                    "pedido" -> (dato as? ServidorFiesta.Pedido)?.let { _avisos.tryEmit("🙋 ${it.nombre.ifBlank { "Alguien" }} pidió «${it.cancion}»") }
                    "invitados" -> (dato as? String)?.takeIf { it.isNotBlank() }?.let { _avisos.tryEmit("🥥 $it llegó a la fiesta") }
                }
                refrescarInvitados()
            }
        }
    }
}

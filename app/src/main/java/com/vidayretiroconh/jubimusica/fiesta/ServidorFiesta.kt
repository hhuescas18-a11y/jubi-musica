package com.vidayretiroconh.jubimusica.fiesta

import java.io.BufferedInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * El servidor de la Fiesta Cocoteando: le manda a los celulares de los invitados la letra y el segundo
 * exacto de la canción. Nunca manda la pantalla del DJ ni nada más de su celular.
 *
 * Seguridad:
 * - Solo atiende a aparatos de tu misma red (Wi-Fi de casa o tu punto de acceso): nadie de internet entra.
 * - Cada fiesta tiene un código nuevo al azar; sin el código no se recibe nada.
 * - Los invitados solo pueden LEER la letra y mandar reacciones o pedidos (con límite). No pueden cambiar nada.
 * - Solo sirve sus propios archivos (la página, Jubi, las letras de la casa) y la portada de la canción que suena.
 *
 * No usa nada de Android, para poder probarlo completo en la computadora.
 */
class ServidorFiesta(private val prov: Proveedor) {

    interface Proveedor {
        /** Un archivo de la página (index.html, imágenes, letras de la casa). */
        fun archivo(nombre: String): ByteArray?
        /** La portada (jpg chiquito) de una canción, si el DJ deja compartir portadas. */
        fun portada(id: String): ByteArray?
        /** El reloj del DJ en milisegundos (nunca va para atrás). */
        fun reloj(): Long
        /** Algo cambió (invitados, reacciones, pedidos): para refrescar la pantalla del DJ. */
        fun cambio(tipo: String, dato: Any? = null)
        /** El código de luz de un efecto de la app (para el fondo de los invitados). */
        fun sombreador(nombre: String): String? = null
    }

    class Invitado(val id: String, @Volatile var nombre: String, val llego: Long)
    class Pedido(val num: Long, val invitadoId: String, val nombre: String, val cancion: String, val dedica: String, val hora: Long)
    class Reaccion(val emoji: String, val nombre: String, val invitadoId: String)

    private class Cliente(val id: String, val socket: Socket, val sal: OutputStream)

    @Volatile var codigo: String = ""; private set
    @Volatile var activa = false; private set
    @Volatile var reacciones = true
    @Volatile var pedidos = true
    @Volatile var portadas = true
    @Volatile var puertaCerrada = false

    /** Lo último que se mandó de cada cosa: a quien llega se le manda luego luego. */
    @Volatile private var jsonCancion: String? = null
    @Volatile private var jsonTiempo: String? = null
    @Volatile private var modo = "vivo"
    @Volatile private var codigoAnterior = ""
    @Volatile private var finAnterior: String? = null

    val invitados = ConcurrentHashMap<String, Invitado>()
    private val clientes = CopyOnWriteArrayList<Cliente>()
    private val silenciados = ConcurrentHashMap.newKeySet<String>()
    private val sacados = ConcurrentHashMap.newKeySet<String>()
    private val ultimaReaccion = ConcurrentHashMap<String, Long>()
    val pedidosPendientes = CopyOnWriteArrayList<Pedido>()
    @Volatile var totalReacciones = 0; private set
    @Volatile var maxConectados = 0; private set
    private var numPedido = 0L

    private var socket: ServerSocket? = null
    private var hilos = Executors.newCachedThreadPool()
    private var latido: ScheduledExecutorService? = null

    val puerto: Int get() = socket?.localPort ?: 0
    val conectados: Int get() = clientes.map { it.id }.toSet().size

    /** Prende la fiesta con [codigo]. Intenta siempre el mismo puerto para que el link no cambie. */
    @Synchronized
    fun encender(codigo: String, puertoPreferido: Int = PUERTO): Boolean {
        if (socket?.isClosed == false) {
            // el servidor sigue prendido (fiesta que revive o fiesta nueva al ratito de terminar otra)
            this.codigo = codigo; activa = true; modo = "vivo"
            if (latido == null) latido = Executors.newSingleThreadScheduledExecutor().also { l -> l.scheduleAtFixedRate({ enviarATodos(": k\n\n") }, 15, 15, TimeUnit.SECONDS) }
            return true
        }
        val s = runCatching { ServerSocket().apply { reuseAddress = true; bind(java.net.InetSocketAddress(puertoPreferido), 50) } }.getOrNull()
            ?: runCatching { ServerSocket(0, 50) }.getOrNull() ?: return false
        if (hilos.isShutdown) hilos = Executors.newCachedThreadPool()
        socket = s
        this.codigo = codigo
        activa = true
        modo = "vivo"
        hilos.execute {
            while (!s.isClosed) {
                val cli = runCatching { s.accept() }.getOrNull() ?: break
                hilos.execute { atender(cli) }
            }
        }
        latido = Executors.newSingleThreadScheduledExecutor().also { l ->
            l.scheduleAtFixedRate({ enviarATodos(": k\n\n") }, 15, 15, TimeUnit.SECONDS)
        }
        return true
    }

    /** Termina la fiesta: a todos les llega la pantalla de despedida con [finJson] y se cierra todo. */
    @Synchronized
    fun terminar(finJson: String) {
        codigoAnterior = codigo
        finAnterior = finJson
        enviarATodos(evento("fin", finJson))
        activa = false
        Thread.sleep(250)
        clientes.forEach { runCatching { it.socket.close() } }
        clientes.clear()
        latido?.shutdownNow(); latido = null
        jsonCancion = null; jsonTiempo = null
        invitados.clear(); silenciados.clear(); sacados.clear(); ultimaReaccion.clear(); pedidosPendientes.clear()
        totalReacciones = 0; maxConectados = 0
        // el servidor se queda prendido un ratito para que quien abra el link vea la despedida
    }

    /** Apaga del todo (al cerrar la app o pasado un rato de terminar). */
    @Synchronized
    fun apagar() {
        activa = false
        clientes.forEach { runCatching { it.socket.close() } }
        clientes.clear()
        latido?.shutdownNow(); latido = null
        runCatching { socket?.close() }
        socket = null
        runCatching { hilos.shutdownNow() }
    }

    fun publicarCancion(json: String) { jsonCancion = json; enviarATodos(evento("cancion", json)) }
    fun publicarTiempo(json: String) { jsonTiempo = json; enviarATodos(evento("tiempo", json)) }
    fun publicarModo(nuevo: String) { modo = nuevo; enviarInfo() }
    fun avisar(json: String) = enviarATodos(evento("aviso", json))

    /** Un aviso solo para un invitado (solo a sus conexiones; nadie más lo ve). Regresa false si ya no está. */
    fun avisarA(id: String, json: String): Boolean {
        val suyos = clientes.filter { it.id == id }
        if (suyos.isEmpty()) return false
        val txt = evento("aviso", json)
        suyos.forEach { c -> if (!escribir(c, txt)) { clientes.remove(c); runCatching { c.socket.close() } } }
        return true
    }

    /** Un aviso para todos menos uno (por ejemplo: a todos «le toca a Diego», y a Diego «¡te toca a ti!»). */
    fun avisarMenos(id: String, json: String) {
        val txt = evento("aviso", json)
        clientes.filter { it.id != id }.forEach { c -> if (!escribir(c, txt)) { clientes.remove(c); runCatching { c.socket.close() } } }
    }
    fun enviarInfo() = enviarATodos(evento("info", info()))

    fun silenciar(id: String, si: Boolean) { if (si) silenciados.add(id) else silenciados.remove(id) }
    fun estaSilenciado(id: String) = id in silenciados
    fun sacar(id: String) {
        sacados.add(id)
        clientes.filter { it.id == id }.forEach { c -> runCatching { escribir(c, evento("nada", "{\"sacado\":true}")); c.socket.close() }; clientes.remove(c) }
        invitados.remove(id)
        enviarInfo(); prov.cambio("invitados")
    }
    fun quitarPedido(num: Long) { pedidosPendientes.removeAll { it.num == num }; prov.cambio("pedidos") }

    private fun info() = "{\"n\":$conectados,\"modo\":\"$modo\",\"reac\":$reacciones,\"ped\":$pedidos}"

    // ───────────────────────── HTTP ─────────────────────────

    private fun deCasa(a: InetAddress) = a.isSiteLocalAddress || a.isLoopbackAddress || a.isLinkLocalAddress

    private fun atender(s: Socket) {
        var seQueda = false
        try {
            s.soTimeout = 15_000
            if (!deCasa(s.inetAddress)) { s.close(); return }
            val ent = BufferedInputStream(s.getInputStream())
            val primera = leerLinea(ent) ?: run { s.close(); return }
            val cab = HashMap<String, String>()
            while (true) {
                val l = leerLinea(ent) ?: break
                if (l.isEmpty()) break
                val i = l.indexOf(':'); if (i > 0) cab[l.substring(0, i).trim().lowercase()] = l.substring(i + 1).trim()
            }
            val partes = primera.split(" ")
            val metodo = partes.getOrNull(0) ?: ""
            val ruta = partes.getOrNull(1) ?: "/"
            val camino = ruta.substringBefore('?')
            val q = parametros(ruta.substringAfter('?', ""))
            val sal = s.getOutputStream()
            val largo = cab["content-length"]?.toIntOrNull()?.coerceIn(0, 4096) ?: 0
            val cuerpo = if (metodo == "POST" && largo > 0) ByteArray(largo).also { b -> var n = 0; while (n < largo) { val r = ent.read(b, n, largo - n); if (r < 0) break; n += r } }.toString(Charsets.UTF_8) else ""

            when {
                metodo == "GET" && (camino == "/" || camino == "/fiesta") -> archivo(sal, "index.html", "text/html; charset=utf-8", pagina = true)
                metodo == "GET" && camino.startsWith("/a/") -> {
                    val n = camino.removePrefix("/a/")
                    if (!Regex("[a-z0-9_]+\\.(png|jpg|ttf|mp4|css|js)").matches(n)) responder(sal, 404, "text/plain", "no".toByteArray())
                    else archivo(sal, n, tipoDe(n))
                }
                metodo == "GET" && camino.startsWith("/sh/") -> {
                    val n = camino.removePrefix("/sh/")
                    val src = if (Regex("[A-Z]{3,16}").matches(n)) prov.sombreador(n) else null
                    if (src == null) responder(sal, 404, "text/plain", "no".toByteArray()) else responder(sal, 200, "text/plain; charset=utf-8", src.toByteArray())
                }
                metodo == "GET" && camino == "/hora" -> responder(sal, 200, "text/plain", prov.reloj().toString().toByteArray(), sinCache = true)
                metodo == "GET" && camino == "/e" -> { seQueda = eventos(s, sal, q) }
                metodo == "GET" && camino == "/por" -> {
                    val b = if (activa && q["c"] == codigo && portadas) q["id"]?.let { prov.portada(it) } else null
                    if (b == null) responder(sal, 404, "text/plain", "no".toByteArray()) else responder(sal, 200, "image/jpeg", b)
                }
                metodo == "POST" && camino == "/r" -> responder(sal, reaccion(q), "text/plain", "ok".toByteArray(), sinCache = true)
                metodo == "POST" && camino == "/p" -> responder(sal, pedido(q, cuerpo), "text/plain", "ok".toByteArray(), sinCache = true)
                else -> responder(sal, 404, "text/plain", "no".toByteArray())
            }
        } catch (_: Throwable) {
        } finally {
            if (!seQueda) runCatching { s.close() }
        }
    }

    /** Conexión en vivo con un invitado (Server-Sent Events). Regresa true si se queda abierta. */
    private fun eventos(s: Socket, sal: OutputStream, q: Map<String, String>): Boolean {
        val id = (q["id"] ?: "").take(40).filter { it.isLetterOrDigit() }
        val nombre = limpiar(q["n"] ?: "", 18)
        val cab = "HTTP/1.1 200 OK\r\nContent-Type: text/event-stream; charset=utf-8\r\nCache-Control: no-store\r\nX-Accel-Buffering: no\r\nConnection: keep-alive\r\n\r\nretry: 2000\n\n"
        sal.write(cab.toByteArray(Charsets.UTF_8)); sal.flush()
        val codigoPedido = q["c"] ?: ""
        if (!activa || codigoPedido != codigo || id.isEmpty()) {
            val fin = if (codigoPedido.isNotEmpty() && codigoPedido == codigoAnterior) finAnterior else null
            sal.write((if (fin != null) evento("fin", fin) else evento("nada", "{}")).toByteArray(Charsets.UTF_8)); sal.flush()
            return false
        }
        if (id in sacados || (puertaCerrada && !invitados.containsKey(id))) {
            sal.write(evento("nada", if (id in sacados) "{\"sacado\":true}" else "{\"cerrada\":true}").toByteArray(Charsets.UTF_8)); sal.flush()
            return false
        }
        s.soTimeout = 0
        runCatching { s.tcpNoDelay = true }
        val nuevo = !invitados.containsKey(id)
        invitados.getOrPut(id) { Invitado(id, nombre, prov.reloj()) }.also { if (nombre.isNotEmpty()) it.nombre = nombre }
        // el mismo invitado puede tener la página abierta dos veces (dos pestañas): las dos reciben, y cuenta como uno.
        // (antes la nueva cerraba la vieja y las dos se peleaban: el contador brincaba 1-0-1-0)
        val c = Cliente(id, s, sal)
        // se registra y recibe lo de ahorita de un jalón (nadie le escribe en medio)
        val ok = synchronized(c) {
            clientes.add(c)
            val inicio = StringBuilder()
            inicio.append(evento("info", info()))
            jsonCancion?.let { inicio.append(evento("cancion", it)) }
            jsonTiempo?.let { inicio.append(evento("tiempo", it)) }
            runCatching { sal.write(inicio.toString().toByteArray(Charsets.UTF_8)); sal.flush() }.isSuccess
        }
        if (!ok) { clientes.remove(c); return false }
        maxConectados = maxOf(maxConectados, conectados)
        enviarInfo()
        prov.cambio("invitados", if (nuevo) nombre else null)
        // vigila cuando el invitado se va (el navegador cierra la conexión)
        hilos.execute {
            runCatching { val i = s.getInputStream(); while (i.read() >= 0) { } }
            clientes.remove(c)
            runCatching { s.close() }
            if (activa) { enviarInfo(); prov.cambio("invitados") }
        }
        return true
    }

    private fun reaccion(q: Map<String, String>): Int {
        if (!activa || q["c"] != codigo) return 404
        val id = (q["id"] ?: "").take(40).filter { it.isLetterOrDigit() }
        if (id.isEmpty() || id in sacados) return 403
        if (!reacciones) return 403
        val e = (q["e"] ?: "").take(16)
        if (e !in EMOJIS) return 400
        val ahora = prov.reloj()
        val antes = ultimaReaccion[id] ?: 0L
        if (ahora - antes < 500) return 429
        ultimaReaccion[id] = ahora
        if (id in silenciados) return 200
        val nombre = invitados[id]?.nombre?.takeIf { it.isNotEmpty() } ?: limpiar(q["n"] ?: "", 18)
        totalReacciones++
        enviarATodos(evento("reac", "{\"e\":\"$e\",\"de\":${texto(nombre)},\"id\":${texto(id)}}"))
        prov.cambio("reaccion", Reaccion(e, nombre, id))
        return 200
    }

    private fun pedido(q: Map<String, String>, cuerpo: String): Int {
        if (!activa || q["c"] != codigo) return 404
        val id = (q["id"] ?: "").take(40).filter { it.isLetterOrDigit() }
        if (id.isEmpty() || id in sacados || !pedidos) return 403
        if (pedidosPendientes.any { it.invitadoId == id }) return 429
        val cancion = limpiar(campo(cuerpo, "c"), 80)
        if (cancion.isEmpty()) return 400
        val dedica = limpiar(campo(cuerpo, "d"), 40)
        val nombre = invitados[id]?.nombre?.takeIf { it.isNotEmpty() } ?: limpiar(q["n"] ?: "", 18)
        val p = synchronized(this) { Pedido(++numPedido, id, nombre, cancion, dedica, prov.reloj()) }
        pedidosPendientes.add(p)
        prov.cambio("pedido", p)
        return 200
    }

    // ───────────────────────── envío ─────────────────────────

    private fun enviarATodos(txt: String) {
        if (clientes.isEmpty()) return
        for (c in clientes) if (!escribir(c, txt)) { clientes.remove(c); runCatching { c.socket.close() } }
    }

    private fun escribir(c: Cliente, txt: String): Boolean = runCatching {
        synchronized(c) { c.sal.write(txt.toByteArray(Charsets.UTF_8)); c.sal.flush() }
        true
    }.getOrDefault(false)

    private fun archivo(sal: OutputStream, nombre: String, tipo: String, pagina: Boolean = false) {
        val b = prov.archivo(nombre) ?: return responder(sal, 404, "text/plain", "no".toByteArray())
        responder(sal, 200, tipo, b, pagina = pagina, sinCache = pagina)
    }

    private fun responder(sal: OutputStream, codigo: Int, tipo: String, cuerpo: ByteArray, pagina: Boolean = false, sinCache: Boolean = false) {
        val sb = StringBuilder("HTTP/1.1 $codigo ${if (codigo == 200) "OK" else "X"}\r\n")
        sb.append("Content-Type: ").append(tipo).append("\r\n")
        sb.append("Content-Length: ").append(cuerpo.size).append("\r\n")
        sb.append("X-Content-Type-Options: nosniff\r\nReferrer-Policy: no-referrer\r\n")
        if (pagina) sb.append("Content-Security-Policy: default-src 'self'; img-src 'self'; media-src 'self'; style-src 'self' 'unsafe-inline'; script-src 'self' 'unsafe-inline'; connect-src 'self'; font-src 'self'; frame-ancestors 'none'\r\nX-Frame-Options: DENY\r\n")
        sb.append(if (sinCache) "Cache-Control: no-store\r\n" else "Cache-Control: max-age=86400\r\n")
        sb.append("Connection: close\r\n\r\n")
        sal.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
        sal.write(cuerpo)
        sal.flush()
    }

    private fun leerLinea(i: InputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val c = i.read()
            if (c < 0) return if (sb.isEmpty()) null else sb.toString()
            if (c == '\n'.code) return sb.toString().trimEnd('\r')
            if (sb.length > 8192) return null
            sb.append(c.toChar())
        }
    }

    companion object {
        const val PUERTO = 8765
        val EMOJIS = setOf(
            "🍻", "🔥", "👏", "😂", "🤣", "❤️", "❤️‍🔥", "💯", "🎤", "💃", "🕺", "🥳", "🤩", "😍", "🥰", "😘", "😚", "☺️", "😁", "😄",
            "🤠", "🥵", "😈", "🫦", "🫠", "🫶", "🫰", "🙌", "🤘", "🥂", "🍺", "🥥", "🎉", "😢", "😭", "🥺", "💔", "❤️‍🩹",
        )
        private val AZAR = java.security.SecureRandom()
        private const val LETRAS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

        /** Un código nuevo para cada fiesta (sin letras que se confunden como O/0 o I/1). */
        fun codigoNuevo(): String = (1..6).map { LETRAS[AZAR.nextInt(LETRAS.length)] }.joinToString("")

        fun evento(nombre: String, json: String) = "event: $nombre\ndata: $json\n\n"

        /** Texto listo para JSON (con comillas y todo escapado). */
        fun texto(s: String): String {
            val sb = StringBuilder("\"")
            for (ch in s) when {
                ch == '"' -> sb.append("\\\"")
                ch == '\\' -> sb.append("\\\\")
                ch == '\n' -> sb.append("\\n")
                ch == '\r' -> sb.append("\\r")
                ch == '\t' -> sb.append("\\t")
                ch < ' ' || ch == '\u2028' || ch == '\u2029' -> sb.append("\\u%04x".format(ch.code))
                else -> sb.append(ch)
            }
            return sb.append('"').toString()
        }

        /** Quita saltos y caracteres raros y recorta. */
        fun limpiar(s: String, max: Int): String = s.filter { it >= ' ' && it != '\u2028' && it != '\u2029' }.trim().take(max)

        fun parametros(q: String): Map<String, String> = q.split('&').filter { it.contains('=') }.associate {
            val k = it.substringBefore('='); val v = it.substringAfter('=')
            k to (runCatching { URLDecoder.decode(v, "UTF-8") }.getOrDefault(""))
        }

        /** Lee un campo de texto de un JSON chiquito {"c":"...","d":"..."} sin librerías. */
        fun campo(json: String, k: String): String {
            val m = Regex("\"" + Regex.escape(k) + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(json) ?: return ""
            return m.groupValues[1].replace(Regex("\\\\u([0-9a-fA-F]{4})")) { it.groupValues[1].toInt(16).toChar().toString() }
                .replace("\\\"", "\"").replace("\\n", " ").replace("\\\\", "\\")
        }

        fun tipoDe(n: String) = when (n.substringAfterLast('.')) {
            "png" -> "image/png"; "jpg" -> "image/jpeg"; "ttf" -> "font/ttf"; "mp4" -> "video/mp4"
            "css" -> "text/css"; "js" -> "text/javascript"; else -> "application/octet-stream"
        }
    }
}

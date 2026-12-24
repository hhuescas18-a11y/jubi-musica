package com.vidayretiroconh.jubimusica.playback

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Servidor pequeñito que vive SOLO mientras mandas música a la tele.
 *
 * Seguridad:
 * - Solo atiende a aparatos de tu misma red de casa (direcciones privadas): nadie de internet entra.
 * - Cada canción tiene una llave secreta al azar (128 bits) en su dirección: sin la llave no se sirve nada.
 * - Solo sirve las canciones que tú mandaste a la tele, nada más de tu celular.
 * - Se apaga y olvida todas las llaves al dejar de transmitir.
 */
object ServidorLocal {

    /** Algo que se puede servir: una canción, su portada o su versión karaoke. */
    class Entrada(val mime: String, val abrir: () -> Fuente)

    /** Un archivo abierto, con su tamaño y la forma de leer desde cualquier punto. */
    class Fuente(val tamano: Long, val leerDesde: (Long) -> InputStream)

    private val entradas = ConcurrentHashMap<String, Entrada>()
    private var socket: ServerSocket? = null
    private var hilos = Executors.newCachedThreadPool()
    private val azar = SecureRandom()

    val puerto: Int get() = socket?.localPort ?: 0

    @Synchronized
    fun encender(): Boolean {
        if (socket?.isClosed == false) return true
        return runCatching {
            if (hilos.isShutdown) hilos = Executors.newCachedThreadPool()
            val s = ServerSocket(0, 32)
            socket = s
            hilos.execute {
                while (!s.isClosed) {
                    val cliente = runCatching { s.accept() }.getOrNull() ?: break
                    hilos.execute { atender(cliente) }
                }
            }
            true
        }.getOrDefault(false)
    }

    @Synchronized
    fun apagar() {
        entradas.clear()
        runCatching { socket?.close() }
        socket = null
        runCatching { hilos.shutdownNow() }
    }

    /** Registra algo para servir y regresa su dirección completa (con la llave secreta). */
    fun publicar(nombre: String, entrada: Entrada, ipFija: InetAddress? = null): String? {
        val ip = ipFija ?: miIp() ?: return null
        if (!encender()) return null
        val b = ByteArray(16).also(azar::nextBytes)
        val llave = b.joinToString("") { "%02x".format(it) }
        entradas[llave] = entrada
        val limpio = nombre.replace(Regex("[^A-Za-z0-9._-]"), "_").take(40).ifBlank { "pista" }
        return "http://${ip.hostAddress}:$puerto/m/$llave/$limpio"
    }

    /** Archivo del celular (content:// o file://) listo para servirse. */
    fun deUri(ctx: Context, uri: String): () -> Fuente = {
        val u = Uri.parse(uri)
        if (u.scheme == "file" || u.scheme == null) deArchivo(File(u.path ?: uri))()
        else {
            val cr = ctx.applicationContext.contentResolver
            val tam = cr.openAssetFileDescriptor(u, "r")?.use { d -> if (d.length >= 0) d.length else d.parcelFileDescriptor.statSize } ?: -1L
            Fuente(tam) { desde ->
                val d = cr.openAssetFileDescriptor(u, "r") ?: error("No se pudo abrir")
                val f = d.createInputStream()
                f.channel.position(d.startOffset + desde)
                f
            }
        }
    }

    fun deArchivo(f: File): () -> Fuente = {
        Fuente(f.length()) { desde -> FileInputStream(f).also { it.channel.position(desde) } }
    }

    /** La dirección del celular en tu Wi-Fi (privada, de casa). */
    fun miIp(): InetAddress? = runCatching {
        val todas = NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual }
            .flatMap { i -> i.inetAddresses.toList().filter { it is Inet4Address && it.isSiteLocalAddress }.map { i.name to it } }
        (todas.firstOrNull { it.first.startsWith("wlan") } ?: todas.firstOrNull { it.first.startsWith("ap") || it.first.startsWith("eth") } ?: todas.firstOrNull())?.second
    }.getOrNull()

    private fun deCasa(a: InetAddress) = a.isSiteLocalAddress || a.isLoopbackAddress || a.isLinkLocalAddress

    private fun atender(s: Socket) = runCatching {
        s.use { cli ->
            cli.soTimeout = 20_000
            if (!deCasa(cli.inetAddress)) return@use
            val ent = BufferedInputStream(cli.getInputStream())
            val primera = leerLinea(ent) ?: return@use
            val cab = HashMap<String, String>()
            while (true) {
                val l = leerLinea(ent) ?: break
                if (l.isEmpty()) break
                val i = l.indexOf(':'); if (i > 0) cab[l.substring(0, i).trim().lowercase()] = l.substring(i + 1).trim()
            }
            val partes = primera.split(" ")
            val metodo = partes.getOrNull(0) ?: ""
            val ruta = partes.getOrNull(1) ?: ""
            val sal = cli.getOutputStream()
            if (metodo == "OPTIONS") { responder(sal, 200, "OK", mapOf("Content-Length" to "0")); return@use }
            val llave = ruta.removePrefix("/m/").substringBefore('/')
            val e = if (ruta.startsWith("/m/")) entradas[llave] else null
            if (e == null || (metodo != "GET" && metodo != "HEAD")) { responder(sal, 404, "Not Found", mapOf("Content-Length" to "0")); return@use }
            val f = e.abrir()
            val tam = f.tamano
            var desde = 0L
            var hasta = tam - 1
            val rango = cab["range"]
            val parcial = rango != null && rango.startsWith("bytes=") && tam > 0
            if (parcial) {
                val r = rango!!.removePrefix("bytes=").substringBefore(',')
                val a = r.substringBefore('-').trim()
                val b = r.substringAfter('-').trim()
                if (a.isEmpty() && b.isNotEmpty()) { desde = (tam - b.toLong()).coerceAtLeast(0) }
                else { desde = a.toLongOrNull() ?: 0; if (b.isNotEmpty()) hasta = minOf(b.toLong(), tam - 1) }
                if (desde >= tam) {
                    responder(sal, 416, "Range Not Satisfiable", mapOf("Content-Range" to "bytes */$tam", "Content-Length" to "0")); return@use
                }
            }
            val largo = hasta - desde + 1
            val h = linkedMapOf(
                "Content-Type" to e.mime,
                "Accept-Ranges" to "bytes",
                "Content-Length" to largo.toString(),
                "Access-Control-Allow-Origin" to "*",
                "transferMode.dlna.org" to "Streaming",
                "contentFeatures.dlna.org" to "DLNA.ORG_OP=01;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=01700000000000000000000000000000",
            )
            if (parcial) h["Content-Range"] = "bytes $desde-$hasta/$tam"
            responder(sal, if (parcial) 206 else 200, if (parcial) "Partial Content" else "OK", h)
            if (metodo == "HEAD") return@use
            f.leerDesde(desde).use { inp ->
                val buf = ByteArray(64 * 1024)
                var falta = largo
                while (falta > 0) {
                    val n = inp.read(buf, 0, minOf(buf.size.toLong(), falta).toInt())
                    if (n <= 0) break
                    sal.write(buf, 0, n); falta -= n
                }
            }
            sal.flush()
        }
    }

    private fun responder(sal: OutputStream, codigo: Int, texto: String, cab: Map<String, String>) {
        val sb = StringBuilder("HTTP/1.1 $codigo $texto\r\n")
        cab.forEach { (k, v) -> sb.append(k).append(": ").append(v).append("\r\n") }
        sb.append("Connection: close\r\n\r\n")
        sal.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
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

    /** El tipo de archivo, según su extensión. */
    fun mimeDe(nombre: String, esVideo: Boolean): String = when (nombre.substringAfterLast('.', "").lowercase()) {
        "mp3" -> "audio/mpeg"
        "m4a", "mp4a", "aac" -> if (esVideo) "video/mp4" else "audio/mp4"
        "flac" -> "audio/flac"
        "ogg", "oga", "opus" -> "audio/ogg"
        "wav" -> "audio/wav"
        "mp4", "m4v" -> "video/mp4"
        "webm" -> if (esVideo) "video/webm" else "audio/webm"
        "mkv" -> "video/x-matroska"
        "3gp" -> "video/3gpp"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> if (esVideo) "video/mp4" else "audio/mpeg"
    }
}

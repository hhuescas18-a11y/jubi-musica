package com.vidayretiroconh.jubimusica.playback

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.Socket
import java.net.URL
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/**
 * Teles que no son de Google (Samsung, LG, Sony, Hisense…): casi todas aceptan música
 * por el sistema DLNA. Aquí se encuentran en tu Wi-Fi y se les dan las órdenes.
 * Solo se habla con aparatos de tu red de casa.
 */
object Dlna {

    data class Tele(
        val udn: String,
        val nombre: String,
        val modelo: String,
        val transporte: String,     // dirección para tocar, pausar, adelantar…
        val volumenUrl: String?,    // dirección para el volumen (si la tele lo permite)
    )

    // ───────── búsqueda (SSDP) ─────────

    private const val GRUPO = "239.255.255.250"

    /** Grita en tu Wi-Fi «¿quién puede tocar música?» y junta las respuestas durante [ms]. */
    fun buscar(ms: Int = 3000, alEncontrar: (Tele) -> Unit) =
        ssdp("urn:schemas-upnp-org:device:MediaRenderer:1", ms) { loc -> describir(loc)?.let(alEncontrar) }

    /** Pregunta en el Wi-Fi por un tipo de aparato [st] y avisa cada dirección nueva que responde. */
    fun ssdp(st: String, ms: Int, alResponder: (String) -> Unit) {
        val vistos = HashSet<String>()
        runCatching {
            MulticastSocket(null).use { s ->
                s.reuseAddress = true
                // por el Wi-Fi SIEMPRE: si el celular también tiene datos móviles, el grito podía irse por ahí y no llegarle a nadie
                val ip = ServidorLocal.miIp()
                s.bind(InetSocketAddress(ip, 0))
                runCatching { java.net.NetworkInterface.getByInetAddress(ip)?.let { s.networkInterface = it } }
                s.soTimeout = 400
                s.timeToLive = 4
                val pedido = ("M-SEARCH * HTTP/1.1\r\n" +
                    "HOST: $GRUPO:1900\r\n" +
                    "MAN: \"ssdp:discover\"\r\n" +
                    "MX: 2\r\n" +
                    "ST: $st\r\n\r\n").toByteArray()
                val destino = InetSocketAddress(InetAddress.getByName(GRUPO), 1900)
                val fin = System.currentTimeMillis() + ms
                var enviado = 0L
                val buf = ByteArray(4096)
                while (System.currentTimeMillis() < fin) {
                    if (System.currentTimeMillis() - enviado > 1000) { runCatching { s.send(DatagramPacket(pedido, pedido.size, destino)) }; enviado = System.currentTimeMillis() }
                    val p = DatagramPacket(buf, buf.size)
                    val ok = runCatching { s.receive(p) }.isSuccess
                    if (!ok) continue
                    if (!(p.address.isSiteLocalAddress || p.address.isLinkLocalAddress)) continue
                    val loc = ubicacion(String(p.data, 0, p.length, Charsets.ISO_8859_1)) ?: continue
                    if (!vistos.add(loc)) continue
                    alResponder(loc)
                }
            }
        }
    }

    /** Lee la dirección LOCATION de una respuesta SSDP. */
    fun ubicacion(respuesta: String): String? =
        respuesta.lineSequence().firstOrNull { it.startsWith("location:", ignoreCase = true) }
            ?.substringAfter(':')?.trim()?.takeIf { it.startsWith("http://") }

    /** Baja la descripción de la tele y saca su nombre y sus direcciones de control. */
    fun describir(ubic: String): Tele? = runCatching {
        val r = http(ubic, "GET", emptyMap(), null)
        if (r.codigo != 200) return null
        leerDescripcion(r.cuerpo, ubic)
    }.getOrNull()

    fun leerDescripcion(xml: String, ubic: String): Tele? {
        val f = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            isExpandEntityReferences = false
        }
        val doc = f.newDocumentBuilder().parse(xml.byteInputStream())
        fun texto(e: Element, tag: String) = e.getElementsByTagName(tag).item(0)?.textContent?.trim()
        val raiz = doc.documentElement
        val base = texto(raiz, "URLBase")?.takeIf { it.isNotBlank() } ?: ubic
        val dispositivo = raiz.getElementsByTagName("device").item(0) as? Element ?: return null
        val servicios = raiz.getElementsByTagName("service")
        var trans: String? = null
        var vol: String? = null
        for (i in 0 until servicios.length) {
            val s = servicios.item(i) as Element
            val tipo = texto(s, "serviceType") ?: continue
            val ctl = texto(s, "controlURL") ?: continue
            val abs = runCatching { URL(URL(base), ctl).toString() }.getOrNull() ?: continue
            if (tipo.contains("AVTransport")) trans = abs
            if (tipo.contains("RenderingControl")) vol = abs
        }
        if (trans == null) return null
        return Tele(
            udn = texto(dispositivo, "UDN") ?: ubic,
            nombre = texto(dispositivo, "friendlyName") ?: "Tele",
            modelo = listOfNotNull(texto(dispositivo, "manufacturer"), texto(dispositivo, "modelName")).joinToString(" "),
            transporte = trans, volumenUrl = vol,
        )
    }

    // ───────── órdenes (SOAP) ─────────

    private fun soap(url: String, servicio: String, accion: String, args: List<Pair<String, String>>): String? {
        val cuerpo = buildString {
            append("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            append("<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body>")
            append("<u:$accion xmlns:u=\"urn:schemas-upnp-org:service:$servicio:1\">")
            args.forEach { (k, v) -> append("<$k>").append(xml(v)).append("</$k>") }
            append("</u:$accion></s:Body></s:Envelope>")
        }
        val r = runCatching {
            http(url, "POST", mapOf(
                "Content-Type" to "text/xml; charset=\"utf-8\"",
                "SOAPACTION" to "\"urn:schemas-upnp-org:service:$servicio:1#$accion\"",
            ), cuerpo.toByteArray(Charsets.UTF_8))
        }.getOrNull() ?: return null
        return if (r.codigo in 200..299) r.cuerpo else null
    }

    private fun tr(t: Tele, accion: String, vararg extra: Pair<String, String>) =
        soap(t.transporte, "AVTransport", accion, listOf("InstanceID" to "0") + extra)

    /** Le manda la canción a la tele (con nombre, artista y portada) y la empieza a tocar. */
    fun tocar(t: Tele, url: String, mime: String, titulo: String, artista: String, portada: String?, duracionMs: Long): Boolean {
        tr(t, "Stop")
        val ok = tr(t, "SetAVTransportURI", "CurrentURI" to url, "CurrentURIMetaData" to didl(url, mime, titulo, artista, portada, duracionMs)) != null
        if (!ok) return false
        return tr(t, "Play", "Speed" to "1") != null
    }

    /** Solo deja la canción puesta (sin tocar), para arrancar a todos juntos. */
    fun ponerUri(t: Tele, url: String, mime: String, titulo: String, artista: String, portada: String?, duracionMs: Long): Boolean =
        tr(t, "SetAVTransportURI", "CurrentURI" to url, "CurrentURIMetaData" to didl(url, mime, titulo, artista, portada, duracionMs)) != null

    fun play(t: Tele) = tr(t, "Play", "Speed" to "1") != null
    fun pausa(t: Tele) = tr(t, "Pause") != null
    fun detener(t: Tele) = tr(t, "Stop") != null
    fun irA(t: Tele, ms: Long, fino: Boolean = false): Boolean {
        // con milésimas (H:MM:SS.mmm) si la tele las acepta; si no, en segundos
        if (fino && tr(t, "Seek", "Unit" to "REL_TIME", "Target" to hhmmss(ms) + ".%03d".format(ms.coerceAtLeast(0) % 1000)) != null) return true
        return tr(t, "Seek", "Unit" to "REL_TIME", "Target" to hhmmss(ms)) != null
    }

    /** Estado de la tele: PLAYING, PAUSED_PLAYBACK, STOPPED, TRANSITIONING o NO_MEDIA_PRESENT. */
    fun estado(t: Tele): String? = tr(t, "GetTransportInfo")?.let { etiqueta(it, "CurrentTransportState") }

    /** Dónde va y cuánto dura (en milisegundos). */
    fun posicion(t: Tele): Pair<Long, Long>? = tr(t, "GetPositionInfo")?.let { x ->
        val rel = etiqueta(x, "RelTime")?.let(::aMs) ?: return@let null
        rel to (etiqueta(x, "TrackDuration")?.let(::aMs) ?: 0L)
    }

    fun volumen(t: Tele): Int? = t.volumenUrl?.let { u ->
        soap(u, "RenderingControl", "GetVolume", listOf("InstanceID" to "0", "Channel" to "Master"))?.let { etiqueta(it, "CurrentVolume")?.toIntOrNull() }
    }

    fun ponerVolumen(t: Tele, v: Int) = t.volumenUrl?.let { u ->
        soap(u, "RenderingControl", "SetVolume", listOf("InstanceID" to "0", "Channel" to "Master", "DesiredVolume" to v.coerceIn(0, 100).toString())) != null
    } ?: false

    // ───────── ayudantes ─────────

    fun didl(url: String, mime: String, titulo: String, artista: String, portada: String?, duracionMs: Long): String {
        val clase = if (mime.startsWith("video")) "object.item.videoItem" else "object.item.audioItem.musicTrack"
        val dur = if (duracionMs > 0) " duration=\"${hhmmss(duracionMs)}.000\"" else ""
        return "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\" " +
            "xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\">" +
            "<item id=\"1\" parentID=\"0\" restricted=\"1\">" +
            "<dc:title>${xml(titulo)}</dc:title>" +
            (if (artista.isNotBlank()) "<upnp:artist>${xml(artista)}</upnp:artist><dc:creator>${xml(artista)}</dc:creator>" else "") +
            (if (portada != null) "<upnp:albumArtURI>${xml(portada)}</upnp:albumArtURI>" else "") +
            "<upnp:class>$clase</upnp:class>" +
            "<res protocolInfo=\"http-get:*:$mime:DLNA.ORG_OP=01;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=01700000000000000000000000000000\"$dur>${xml(url)}</res>" +
            "</item></DIDL-Lite>"
    }

    fun xml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")

    fun etiqueta(x: String, nombre: String): String? =
        Regex("<(?:[A-Za-z0-9]+:)?$nombre[^>]*>([^<]*)</(?:[A-Za-z0-9]+:)?$nombre>").find(x)?.groupValues?.get(1)?.trim()

    fun hhmmss(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60)
    }

    fun aMs(t: String): Long? {
        if (t.isBlank() || t.startsWith("NOT_IMPLEMENTED")) return null
        val p = t.substringBefore('.').split(":").mapNotNull { it.toLongOrNull() }
        if (p.isEmpty()) return null
        return p.fold(0L) { a, n -> a * 60 + n } * 1000
    }

    // ───────── HTTP sencillo, solo para aparatos de tu casa ─────────

    class Respuesta(val codigo: Int, val cuerpo: String)

    /** Habla HTTP directo con la tele. Se niega a salir de tu red de casa. */
    fun http(url: String, metodo: String, cab: Map<String, String>, cuerpo: ByteArray?): Respuesta {
        val u = URL(url)
        val dir = InetAddress.getByName(u.host)
        require(dir.isSiteLocalAddress || dir.isLinkLocalAddress || dir.isLoopbackAddress) { "Solo aparatos de tu casa" }
        val puerto = if (u.port > 0) u.port else 80
        Socket().use { s ->
            s.connect(InetSocketAddress(dir, puerto), 3000)
            s.soTimeout = 5000
            val ruta = (u.path.ifEmpty { "/" }) + (u.query?.let { "?$it" } ?: "")
            val sb = StringBuilder("$metodo $ruta HTTP/1.1\r\nHost: ${u.host}:$puerto\r\nConnection: close\r\nUser-Agent: CocoteandoATM/1.0\r\n")
            cab.forEach { (k, v) -> sb.append(k).append(": ").append(v).append("\r\n") }
            if (cuerpo != null) sb.append("Content-Length: ").append(cuerpo.size).append("\r\n")
            sb.append("\r\n")
            val sal = s.getOutputStream()
            sal.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
            if (cuerpo != null) sal.write(cuerpo)
            sal.flush()
            val ent = BufferedInputStream(s.getInputStream())
            val estado = linea(ent) ?: error("Sin respuesta")
            val codigo = estado.split(" ").getOrNull(1)?.toIntOrNull() ?: 0
            val h = HashMap<String, String>()
            while (true) {
                val l = linea(ent) ?: break
                if (l.isEmpty()) break
                val i = l.indexOf(':'); if (i > 0) h[l.substring(0, i).trim().lowercase()] = l.substring(i + 1).trim()
            }
            val datos = when {
                h["transfer-encoding"]?.contains("chunked", true) == true -> trozos(ent)
                h["content-length"] != null -> leerN(ent, h["content-length"]!!.toInt().coerceAtMost(2_000_000))
                else -> ent.readBytesLimitado()
            }
            return Respuesta(codigo, String(datos, Charsets.UTF_8))
        }
    }

    private fun InputStream.readBytesLimitado(): ByteArray {
        val o = ByteArrayOutputStream(); val b = ByteArray(8192)
        while (o.size() < 2_000_000) { val n = read(b); if (n <= 0) break; o.write(b, 0, n) }
        return o.toByteArray()
    }

    private fun leerN(i: InputStream, n: Int): ByteArray {
        val b = ByteArray(n); var hecho = 0
        while (hecho < n) { val r = i.read(b, hecho, n - hecho); if (r <= 0) break; hecho += r }
        return if (hecho == n) b else b.copyOf(hecho)
    }

    private fun trozos(i: InputStream): ByteArray {
        val o = ByteArrayOutputStream()
        while (o.size() < 2_000_000) {
            val l = linea(i) ?: break
            val n = l.substringBefore(';').trim().toIntOrNull(16) ?: break
            if (n == 0) break
            o.write(leerN(i, n)); linea(i)
        }
        return o.toByteArray()
    }

    private fun linea(i: InputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val c = i.read()
            if (c < 0) return if (sb.isEmpty()) null else sb.toString()
            if (c == '\n'.code) return sb.toString().trimEnd('\r')
            if (sb.length > 8192) return null
            sb.append(c.toChar())
        }
    }
}

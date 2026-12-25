package com.vidayretiroconh.jubimusica.playback

import java.net.URLEncoder

/**
 * Teles Roku (Hisense, TCL, HKPRO, Sharp con Roku…). No usan el sistema de Google ni DLNA:
 * tienen su propio control por Wi-Fi (ECP, puerto 8060). La música se abre en el reproductor
 * «Play on Roku» que traen todas. Solo se habla con aparatos de tu casa.
 */
object Roku {

    data class Tele(val id: String, val nombre: String, val modelo: String, val base: String)

    /** Canal «Play on Roku» que viene en todas las Roku. */
    private const val CANAL = "15985"

    fun buscar(ms: Int = 3000, alEncontrar: (Tele) -> Unit) =
        Dlna.ssdp("roku:ecp", ms) { loc -> describir(loc)?.let(alEncontrar) }

    fun describir(ubic: String): Tele? {
        val base = ubic.trimEnd('/').let { u -> Regex("^(http://[^/]+)").find(u)?.groupValues?.get(1) ?: u }
        runCatching {
            val r = Dlna.http("$base/query/device-info", "GET", emptyMap(), null)
            if (r.codigo == 200 && r.cuerpo.contains("device-info")) return leerInfo(r.cuerpo, base)
        }
        // si la Roku no deja preguntar sus datos («Control por apps móviles» limitado), su nombre sale de otra puerta (DIAL)
        runCatching {
            val r = Dlna.http("$base/dial/dd.xml", "GET", emptyMap(), null)
            if (r.codigo == 200) {
                val nombre = Dlna.etiqueta(r.cuerpo, "friendlyName") ?: "Tele Roku"
                val modelo = listOfNotNull(Dlna.etiqueta(r.cuerpo, "manufacturer"), Dlna.etiqueta(r.cuerpo, "modelName")).joinToString(" ").ifBlank { "Roku" }
                return Tele(Dlna.etiqueta(r.cuerpo, "serialNumber") ?: Dlna.etiqueta(r.cuerpo, "UDN") ?: base, nombre, modelo, base)
            }
        }
        // último recurso: si responde en su puerto de Roku, se agrega con un nombre genérico
        return runCatching {
            val r = Dlna.http("$base/", "GET", emptyMap(), null)
            if (r.codigo in 200..499 && (r.cuerpo.contains("roku", true) || r.codigo == 200)) Tele(base, "Tele Roku (" + base.substringAfter("//").substringBefore(':') + ")", "Roku", base) else null
        }.getOrNull()
    }

    /**
     * Búsqueda profunda: toca la puerta 8060 de cada aparato de tu red (de 1 a 254), muchos a la vez.
     * Encuentra la Roku aunque el router no deje pasar el grito de búsqueda (SSDP). Tarda 1-2 segundos.
     */
    fun buscarPorRed(alEncontrar: (Tele) -> Unit) { puertasAbiertas().forEach { host -> describir("http://$host:8060/")?.let(alEncontrar) } }

    /**
     * Qué direcciones de tu red tienen abierta la puerta de las Roku (8060). Usa el tamaño REAL de tu red
     * (algunos módems reparten direcciones en 192.168.0.x y 192.168.1.x a la vez), hasta 1,022 direcciones.
     */
    fun puertasAbiertas(puerto: Int = 8060): List<String> {
        val ip = ServidorLocal.miIp() ?: return emptyList()
        val prefijo = runCatching {
            java.net.NetworkInterface.getByInetAddress(ip)?.interfaceAddresses?.firstOrNull { it.address == ip }?.networkPrefixLength?.toInt()
        }.getOrNull() ?: 24
        val bits = prefijo.coerceIn(22, 30)
        val b = ip.address
        val propio = ((b[0].toInt() and 0xFF) shl 24) or ((b[1].toInt() and 0xFF) shl 16) or ((b[2].toInt() and 0xFF) shl 8) or (b[3].toInt() and 0xFF)
        val mascara = (-1 shl (32 - bits))
        val red = propio and mascara
        val total = (1 shl (32 - bits)) - 2
        val abiertos = java.util.Collections.synchronizedList(ArrayList<String>())
        val pool = java.util.concurrent.Executors.newFixedThreadPool(64)
        try {
            val tareas = (1..total).map { red + it }.filter { it != propio }.map { n ->
                pool.submit {
                    val host = "${(n ushr 24) and 0xFF}.${(n ushr 16) and 0xFF}.${(n ushr 8) and 0xFF}.${n and 0xFF}"
                    val ok = runCatching { java.net.Socket().use { it.connect(java.net.InetSocketAddress(host, puerto), 400); true } }.getOrDefault(false)
                    if (ok) abiertos += host
                }
            }
            tareas.forEach { runCatching { it.get(10, java.util.concurrent.TimeUnit.SECONDS) } }
        } finally { pool.shutdownNow() }
        return abiertos.sorted()
    }

    fun leerInfo(xml: String, base: String): Tele {
        fun t(n: String) = Dlna.etiqueta(xml, n)?.takeIf { it.isNotBlank() }
        val nombre = t("user-device-name") ?: t("friendly-device-name") ?: t("default-device-name") ?: "Tele Roku"
        val modelo = listOfNotNull(t("vendor-name"), t("friendly-model-name") ?: t("model-name")).joinToString(" ").ifBlank { "Roku" }
        return Tele(t("device-id") ?: t("serial-number") ?: base, nombre, modelo, base)
    }

    private fun e(s: String) = URLEncoder.encode(s, "UTF-8")

    /** Formato que entiende la Roku, según el tipo de archivo. */
    fun formato(mime: String): String = when {
        mime.contains("mpeg") -> "mp3"
        mime.contains("wav") -> "wav"
        mime.contains("flac") -> "flac"
        mime.startsWith("video/mp4") -> "mp4"
        mime.contains("mp4") || mime.contains("aac") -> "aac"
        mime.contains("matroska") -> "mkv"
        mime.contains("webm") -> if (mime.startsWith("video")) "mkv" else "mka"
        mime.contains("ogg") -> "mka"
        else -> "mp3"
    }

    /** Arma la orden para abrir la canción en la Roku (con nombre, artista y portada). */
    fun ordenTocar(url: String, mime: String, titulo: String, artista: String, portada: String?): String =
        if (mime.startsWith("video")) "/input/$CANAL?t=v&u=${e(url)}&k=(null)&videoName=${e(titulo)}&videoFormat=${formato(mime)}"
        else "/input/$CANAL?t=a&u=${e(url)}&k=(null)&songName=${e(titulo)}&artistName=${e(artista)}&songFormat=${formato(mime)}" +
            (portada?.let { "&albumArtUrl=${e(it)}" } ?: "")

    fun tocar(t: Tele, url: String, mime: String, titulo: String, artista: String, portada: String?): Boolean =
        tocarCodigo(t, url, mime, titulo, artista, portada) in 200..299

    /** Igual que [tocar] pero dice QUÉ contestó la tele: 200 bien, 403 la tele bloquea a las apps, −1 no contestó. */
    fun tocarCodigo(t: Tele, url: String, mime: String, titulo: String, artista: String, portada: String?): Int =
        codigo(t, ordenTocar(url, mime, titulo, artista, portada))

    /** Play y pausa es el mismo botón en la Roku. */
    fun playPausa(t: Tele) = tecla(t, "Play")
    fun detener(t: Tele) = tecla(t, "Back")
    fun volumen(t: Tele, subir: Boolean) = tecla(t, if (subir) "VolumeUp" else "VolumeDown")
    fun tecla(t: Tele, k: String) = post(t, "/keypress/$k")
    fun teclaCodigo(t: Tele, k: String) = codigo(t, "/keypress/$k")

    private fun post(t: Tele, ruta: String): Boolean = codigo(t, ruta) in 200..299

    /** Código de respuesta de la tele a una orden (−1 = no contestó). */
    fun codigo(t: Tele, ruta: String, metodo: String = "POST"): Int = runCatching {
        Dlna.http(t.base + ruta, metodo, emptyMap(), if (metodo == "POST") ByteArray(0) else null).codigo
    }.getOrDefault(-1)

    /** Abre en la tele la página para instalar «Play on Roku» (el canal que recibe la música). */
    fun instalarPlayOnRoku(t: Tele) = codigo(t, "/launch/11?contentID=$CANAL")

    /** Revisión completa de una Roku para el diagnóstico. */
    data class Revision(
        val base: String, val codigoInfo: Int, val nombre: String?, val modelo: String?, val version: String?,
        val modoControl: String?, val tienePlayOnRoku: Boolean?, val codigoReproductor: Int,
    )

    fun revisar(base: String): Revision {
        val info = runCatching { Dlna.http("$base/query/device-info", "GET", emptyMap(), null) }.getOrNull()
        val x = info?.takeIf { it.codigo == 200 }?.cuerpo
        fun t(n: String) = x?.let { Dlna.etiqueta(it, n)?.takeIf { v -> v.isNotBlank() } }
        val rep = runCatching { Dlna.http("$base/query/media-player", "GET", emptyMap(), null).codigo }.getOrDefault(-1)
        return Revision(
            base, info?.codigo ?: -1,
            t("user-device-name") ?: t("friendly-device-name") ?: t("default-device-name"),
            listOfNotNull(t("vendor-name"), t("friendly-model-name") ?: t("model-name")).joinToString(" ").ifBlank { null },
            t("software-version"),
            t("ecp-setting-mode") ?: t("ecp-mode"),
            t("has-play-on-roku")?.equals("true", true),
            rep,
        )
    }

    /** Estado y código de la pregunta (para saber si la tele no contesta o solo no deja preguntar). */
    fun consultar(t: Tele): Pair<Int, Estado?> = runCatching {
        val r = Dlna.http(t.base + "/query/media-player", "GET", emptyMap(), null)
        r.codigo to (if (r.codigo == 200) leerEstado(r.cuerpo) else null)
    }.getOrDefault(-1 to null)

    /** Estado: play, pause, buffer, startup, stop, close… con posición y duración en milisegundos. */
    data class Estado(val estado: String, val posMs: Long, val durMs: Long)

    fun estado(t: Tele): Estado? = runCatching {
        val r = Dlna.http(t.base + "/query/media-player", "GET", emptyMap(), null)
        if (r.codigo != 200) return null
        leerEstado(r.cuerpo)
    }.getOrNull()

    fun leerEstado(x: String): Estado {
        val st = Regex("<player[^>]*state=\"([^\"]+)\"").find(x)?.groupValues?.get(1) ?: "close"
        fun ms(n: String) = Dlna.etiqueta(x, n)?.filter { it.isDigit() }?.toLongOrNull() ?: 0L
        return Estado(st, ms("position"), ms("duration"))
    }
}

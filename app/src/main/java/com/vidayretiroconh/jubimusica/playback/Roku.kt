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
    fun buscarPorRed(alEncontrar: (Tele) -> Unit) {
        val ip = ServidorLocal.miIp() ?: return
        val b = ip.address
        val pool = java.util.concurrent.Executors.newFixedThreadPool(48)
        try {
            val tareas = (1..254).filter { it != (b[3].toInt() and 0xFF) }.map { n ->
                pool.submit {
                    val host = "${b[0].toInt() and 0xFF}.${b[1].toInt() and 0xFF}.${b[2].toInt() and 0xFF}.$n"
                    val abierto = runCatching { java.net.Socket().use { it.connect(java.net.InetSocketAddress(host, 8060), 350); true } }.getOrDefault(false)
                    if (abierto) describir("http://$host:8060/")?.let(alEncontrar)
                }
            }
            tareas.forEach { runCatching { it.get(6, java.util.concurrent.TimeUnit.SECONDS) } }
        } finally { pool.shutdownNow() }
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
        post(t, ordenTocar(url, mime, titulo, artista, portada))

    /** Play y pausa es el mismo botón en la Roku. */
    fun playPausa(t: Tele) = tecla(t, "Play")
    fun detener(t: Tele) = tecla(t, "Back")
    fun volumen(t: Tele, subir: Boolean) = tecla(t, if (subir) "VolumeUp" else "VolumeDown")
    fun tecla(t: Tele, k: String) = post(t, "/keypress/$k")

    private fun post(t: Tele, ruta: String): Boolean = runCatching {
        Dlna.http(t.base + ruta, "POST", emptyMap(), ByteArray(0)).codigo in 200..299
    }.getOrDefault(false)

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

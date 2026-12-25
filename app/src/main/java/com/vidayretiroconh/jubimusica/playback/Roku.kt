package com.vidayretiroconh.jubimusica.playback

import java.net.URLEncoder

/**
 * Teles Roku (Hisense, TCL, HKPRO, Sharp con Roku…). No usan el sistema de Google ni DLNA:
 * tienen su propio control por Wi-Fi (ECP, puerto 8060). Desde 2022 Roku cerró su reproductor
 * «Play on Roku» a las apps de otras empresas, así que la música se abre en «Media Assistant»:
 * un canal GRATIS de la tienda de Roku (de código abierto) que recibe canciones por dirección.
 * Las teles viejas que todavía traen «Play on Roku» siguen funcionando con él.
 * Solo se habla con aparatos de tu casa.
 */
object Roku {

    data class Tele(val id: String, val nombre: String, val modelo: String, val base: String)

    /** Canal «Play on Roku» (solo teles viejas, antes del sistema 11.5). */
    private const val CANAL = "15985"
    /** Canal «Media Assistant» de la tienda de Roku: el que recibe la música hoy. */
    const val ASISTENTE = "782875"
    /** Código especial: a la tele le falta «Media Assistant». */
    const val FALTA_ASISTENTE = 412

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

    /**
     * La orden para «Media Assistant» (nombre, artista y portada en la pantalla de la tele).
     * Si el canal YA está abierto se usa «input» (cambia la canción sin reiniciar el canal); si no, «launch».
     * OJO: su «timeOffset» NO adelanta la canción (solo cambia el reloj que se ve en la tele y apaga el adelantar):
     * por eso ya no se usa; para adelantar o atrasar se usan las teclas ⏩ ⏪ (10 segundos cada una).
     */
    fun ordenAsistente(url: String, mime: String, titulo: String, artista: String, portada: String?, yaAbierto: Boolean = false): String =
        (if (yaAbierto) "/input/$ASISTENTE?" else "/launch/$ASISTENTE?") +
        (if (mime.startsWith("video")) "u=${e(url)}&t=v&videoName=${e(titulo)}&videoFormat=${formato(mime)}"
        else "u=${e(url)}&t=a&songName=${e(titulo)}&artistName=${e(artista)}&songFormat=${formato(mime)}" +
            (portada?.let { "&albumArt=${e(it)}" } ?: ""))

    /** Qué canal está abierto ahorita en la tele (su número), o null si no contesta. */
    fun canalActivo(t: Tele): String? = runCatching {
        val r = Dlna.http(t.base + "/query/active-app", "GET", emptyMap(), null)
        if (r.codigo != 200) null else Regex("<app[^>]*\\sid=\"([^\"]+)\"").find(r.cuerpo)?.groupValues?.get(1)
    }.getOrNull()

    /** Qué canales tiene la tele (código de la pregunta y los números de canal). */
    fun canales(t: Tele): Pair<Int, Set<String>> = runCatching {
        val r = Dlna.http(t.base + "/query/apps", "GET", emptyMap(), null)
        r.codigo to (if (r.codigo == 200) Regex("<app[^>]*\\sid=\"([^\"]+)\"").findAll(r.cuerpo).map { it.groupValues[1] }.toSet() else emptySet())
    }.getOrDefault(-1 to emptySet())

    fun tocar(t: Tele, url: String, mime: String, titulo: String, artista: String, portada: String?): Boolean =
        tocarCodigo(t, url, mime, titulo, artista, portada) in 200..299

    /**
     * Abre la canción en la tele y dice QUÉ pasó: 200 bien, 403 la tele bloquea a las apps,
     * [FALTA_ASISTENTE] le falta el canal «Media Assistant», −1 no contestó.
     */
    fun tocarCodigo(t: Tele, url: String, mime: String, titulo: String, artista: String, portada: String?): Int {
        val (cod, ids) = canales(t)
        if (ASISTENTE in ids) {
            // si Media Assistant ya está abierto, la canción nueva entra sin reiniciar el canal
            val abierto = canalActivo(t) == ASISTENTE
            val r = codigo(t, ordenAsistente(url, mime, titulo, artista, portada, yaAbierto = abierto))
            return if (abierto && r !in 200..299) codigo(t, ordenAsistente(url, mime, titulo, artista, portada)) else r
        }
        if (cod == 200) {
            // sabemos qué canales tiene: si es una tele vieja con «Play on Roku», por ahí; si no, falta el canal
            return if (CANAL in ids && sistemaViejo(t)) codigo(t, ordenTocar(url, mime, titulo, artista, portada)) else FALTA_ASISTENTE
        }
        if (cod == -1) return -1
        // no deja ver la lista de canales: se intenta con «Media Assistant» y, si no, con el viejo
        val a = codigo(t, ordenAsistente(url, mime, titulo, artista, portada))
        if (a in 200..299) return a
        val b = codigo(t, ordenTocar(url, mime, titulo, artista, portada))
        return if (b in 200..299) b else if (a == 403 || b == 403) 403 else FALTA_ASISTENTE
    }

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

    private val viejas = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    /** ¿La tele tiene un sistema anterior al 11.5 (cuando «Play on Roku» todavía aceptaba otras apps)? */
    fun sistemaViejo(t: Tele): Boolean = viejas.getOrPut(t.base) {
        val v = runCatching { Dlna.http(t.base + "/query/device-info", "GET", emptyMap(), null) }.getOrNull()
            ?.takeIf { it.codigo == 200 }?.let { Dlna.etiqueta(it.cuerpo, "software-version") } ?: return@getOrPut false
        esViejo(v)
    }

    /** «11.0.0» → viejo; «11.5.0», «14.5.4» → nuevo. */
    fun esViejo(version: String): Boolean {
        val p = version.split('.').mapNotNull { it.trim().toIntOrNull() }
        val may = p.getOrNull(0) ?: return false; val men = p.getOrNull(1) ?: 0
        return may < 11 || (may == 11 && men < 5)
    }

    /** Abre en la tele la tienda de Roku justo en «Media Assistant» (el canal gratis que recibe la música). */
    fun instalarAsistente(t: Tele) = codigo(t, "/launch/11?contentID=$ASISTENTE")

    /** Revisión completa de una Roku para el diagnóstico. */
    data class Revision(
        val base: String, val codigoInfo: Int, val nombre: String?, val modelo: String?, val version: String?,
        val modoControl: String?, val tieneAsistente: Boolean?, val codigoReproductor: Int,
    )

    fun revisar(base: String): Revision {
        val info = runCatching { Dlna.http("$base/query/device-info", "GET", emptyMap(), null) }.getOrNull()
        val x = info?.takeIf { it.codigo == 200 }?.cuerpo
        fun t(n: String) = x?.let { Dlna.etiqueta(it, n)?.takeIf { v -> v.isNotBlank() } }
        val rep = runCatching { Dlna.http("$base/query/media-player", "GET", emptyMap(), null).codigo }.getOrDefault(-1)
        val (codApps, ids) = canales(Tele(base, "", "", base))
        return Revision(
            base, info?.codigo ?: -1,
            t("user-device-name") ?: t("friendly-device-name") ?: t("default-device-name"),
            listOfNotNull(t("vendor-name"), t("friendly-model-name") ?: t("model-name")).joinToString(" ").ifBlank { null },
            t("software-version"),
            t("ecp-setting-mode") ?: t("ecp-mode"),
            if (codApps == 200) (ASISTENTE in ids || CANAL in ids) else null,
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

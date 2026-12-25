package com.vidayretiroconh.jubimusica.playback

import android.os.SystemClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager
import kotlin.concurrent.thread

/**
 * Habla directo con un aparato de Google (Nest Audio, Nest Hub, Chromecast, Google TV) por su
 * protocolo de Cast, sin pasar por la sesión única del sistema. Así la fiesta puede controlar
 * VARIOS aparatos a la vez, cada uno con su propio reloj, volumen y corrección.
 *
 * Usa el reproductor estándar de Google (sin registro ni pago).
 * Seguridad: solo se conecta a direcciones de tu red de casa, encontradas en tu Wi-Fi.
 */
class CastDirecto(
    val host: String,
    val puerto: Int = 8009,
    /** Para las pruebas: abre la conexión sin cifrado. */
    private val abrir: ((String, Int) -> Socket)? = null,
) {
    /** Lo que el aparato dice de la canción en un momento. */
    data class Estado(
        val estado: String,           // IDLE, BUFFERING, PAUSED, PLAYING
        val posMs: Long,              // dónde va la canción según el aparato
        val medidoEn: Long,           // cuándo (reloj del celular) era cierta esa posición
        val velocidad: Double,
        val idleReason: String?,
        val duracionMs: Long,
        val puedeVelocidad: Boolean,
    )

    @Volatile var abierto = false; private set
    @Volatile var ultimo: Estado? = null; private set
    @Volatile var alCambiar: ((Estado) -> Unit)? = null
    /** Ida y vuelta de un mensaje (ms), medido en cada consulta: sirve para saber CUÁNDO midió el aparato. */
    @Volatile var idaVueltaMs: Double = 30.0; private set

    private var sock: Socket? = null
    private var sal: DataOutputStream? = null
    private val pedidos = ConcurrentHashMap<Int, CompletableDeferred<JSONObject>>()
    private val enviadoEn = ConcurrentHashMap<Int, Long>()
    private val numero = AtomicInteger(1)
    private var transporte: String? = null
    private var sesionMedia: Int = -1
    private var sesionApp: String? = null

    companion object {
        const val APP = "CC1AD845" // reproductor estándar de Google
        private const val NS_CON = "urn:x-cast:com.google.cast.tp.connection"
        private const val NS_LATIDO = "urn:x-cast:com.google.cast.tp.heartbeat"
        private const val NS_RECEPTOR = "urn:x-cast:com.google.cast.receiver"
        private const val NS_MEDIA = "urn:x-cast:com.google.cast.media"
        private const val YO = "sender-cocoteando"

        // ───── mensaje de Cast (protobuf hecho a mano: 6 campos) ─────
        fun codificar(origen: String, destino: String, ns: String, texto: String): ByteArray {
            val o = ByteArrayOutputStream()
            fun varint(v: Long) { var x = v; while (true) { if (x and 0x7FL.inv() == 0L) { o.write(x.toInt()); return }; o.write(((x and 0x7F) or 0x80).toInt()); x = x ushr 7 } }
            fun cadena(campo: Int, s: String) { val b = s.toByteArray(Charsets.UTF_8); varint(((campo shl 3) or 2).toLong()); varint(b.size.toLong()); o.write(b) }
            varint((1 shl 3).toLong()); varint(0)          // protocol_version = CASTV2_1_0
            cadena(2, origen); cadena(3, destino); cadena(4, ns)
            varint((5 shl 3).toLong()); varint(0)          // payload_type = STRING
            cadena(6, texto)
            return o.toByteArray()
        }

        /** Regresa (origen, destino, espacio, texto). */
        fun decodificar(b: ByteArray): List<String> {
            val r = arrayOf("", "", "", "")
            var i = 0
            fun varint(): Long { var v = 0L; var s = 0; while (true) { val x = b[i++].toInt() and 0xFF; v = v or ((x and 0x7F).toLong() shl s); if (x and 0x80 == 0) return v; s += 7 } }
            while (i < b.size) {
                val tag = varint().toInt(); val campo = tag ushr 3
                when (tag and 7) {
                    0 -> varint()
                    2 -> { val n = varint().toInt(); val s = String(b, i, n, Charsets.UTF_8); i += n
                        when (campo) { 2 -> r[0] = s; 3 -> r[1] = s; 4 -> r[2] = s; 6 -> r[3] = s } }
                    else -> return r.toList()
                }
            }
            return r.toList()
        }

        private fun confiarEnCasa(): SSLContext {
            // Los aparatos Cast usan certificados propios (no de internet). Solo se acepta porque
            // la dirección ya se revisó que sea de tu casa.
            val tm = object : X509TrustManager {
                override fun checkClientTrusted(c: Array<out X509Certificate>?, a: String?) {}
                override fun checkServerTrusted(c: Array<out X509Certificate>?, a: String?) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            }
            return SSLContext.getInstance("TLS").apply { init(null, arrayOf(tm), null) }
        }
    }

    // ───────────────────────── conexión ─────────────────────────

    fun conectar(): Boolean = runCatching {
        val dir = InetAddress.getByName(host)
        require(dir.isSiteLocalAddress || dir.isLinkLocalAddress || dir.isLoopbackAddress) { "Solo aparatos de tu casa" }
        val s = abrir?.invoke(host, puerto) ?: run {
            val base = Socket().apply { connect(InetSocketAddress(dir, puerto), 4000); tcpNoDelay = true }
            (confiarEnCasa().socketFactory.createSocket(base, host, puerto, true) as javax.net.ssl.SSLSocket).apply { startHandshake() }
        }
        s.soTimeout = 0
        sock = s; sal = DataOutputStream(s.getOutputStream())
        abierto = true
        enviar("receiver-0", NS_CON, JSONObject().put("type", "CONNECT"))
        thread(isDaemon = true, name = "cast-$host") { leer(s.getInputStream()) }
        thread(isDaemon = true, name = "latido-$host") {
            while (abierto) { runCatching { enviar("receiver-0", NS_LATIDO, JSONObject().put("type", "PING")) }; Thread.sleep(5000) }
        }
        true
    }.getOrElse { cerrar(); false }

    fun cerrar() {
        abierto = false
        runCatching { sock?.close() }
        pedidos.values.forEach { it.cancel() }; pedidos.clear()
    }

    @Synchronized private fun enviar(destino: String, ns: String, j: JSONObject) {
        val b = codificar(YO, destino, ns, j.toString())
        val o = sal ?: error("sin conexión")
        o.writeInt(b.size); o.write(b); o.flush()
    }

    private suspend fun pedir(destino: String, ns: String, j: JSONObject, espera: Long = 5000): JSONObject? {
        val id = numero.getAndIncrement()
        val d = CompletableDeferred<JSONObject>()
        pedidos[id] = d
        enviadoEn[id] = SystemClock.elapsedRealtime()
        runCatching { enviar(destino, ns, j.put("requestId", id)) }.onFailure { pedidos.remove(id); return null }
        return withTimeoutOrNull(espera) { d.await() }.also { pedidos.remove(id); enviadoEn.remove(id) }
    }

    private fun leer(i: InputStream) {
        val d = DataInputStream(i)
        while (abierto) {
            val n = runCatching { d.readInt() }.getOrNull() ?: break
            if (n <= 0 || n > 1_000_000) break
            val b = ByteArray(n); runCatching { d.readFully(b) }.onFailure { abierto = false }
            if (!abierto) break
            val llegada = SystemClock.elapsedRealtime()
            val (origen, _, ns, texto) = decodificar(b)
            val j = runCatching { JSONObject(texto) }.getOrNull() ?: continue
            when {
                ns == NS_LATIDO && j.optString("type") == "PING" -> runCatching { enviar(origen, NS_LATIDO, JSONObject().put("type", "PONG")) }
                ns == NS_CON && j.optString("type") == "CLOSE" && origen == transporte -> { transporte = null }
                ns == NS_MEDIA && j.optString("type") == "MEDIA_STATUS" -> leerMedia(j, llegada)
            }
            val rid = j.optInt("requestId", 0)
            if (rid != 0) {
                runCatching { j.put("_llegada", llegada) }
                enviadoEn[rid]?.let { t0 -> idaVueltaMs = idaVueltaMs * .7 + (llegada - t0) * .3 }
                pedidos[rid]?.complete(j)
            }
        }
        abierto = false
        pedidos.values.forEach { it.cancel() }
    }

    private fun leerMedia(j: JSONObject, llegada: Long) {
        val st = j.optJSONArray("status")?.optJSONObject(0) ?: return
        sesionMedia = st.optInt("mediaSessionId", sesionMedia)
        val pos = (st.optDouble("currentTime", 0.0) * 1000).toLong()
        val dur = st.optJSONObject("media")?.optDouble("duration", 0.0)?.let { (it * 1000).toLong() } ?: ultimo?.duracionMs ?: 0L
        val cmds = st.optInt("supportedMediaCommands", 0)
        // el aparato midió la posición más o menos a la mitad del viaje de regreso
        val e = Estado(
            estado = st.optString("playerState", "IDLE"), posMs = pos,
            medidoEn = llegada - (idaVueltaMs / 2).toLong(),
            velocidad = st.optDouble("playbackRate", 1.0),
            idleReason = st.optString("idleReason").takeIf { it.isNotBlank() },
            duracionMs = dur, puedeVelocidad = cmds and 8192 != 0,
        )
        ultimo = e
        alCambiar?.invoke(e)
    }

    // ───────────────────────── receptor ─────────────────────────

    /** Abre el reproductor estándar de Google en el aparato (o usa el que ya está abierto). */
    suspend fun abrirReproductor(): Boolean {
        val st = pedir("receiver-0", NS_RECEPTOR, JSONObject().put("type", "GET_STATUS")) ?: return false
        var app = appDe(st)
        if (app == null) {
            val r = pedir("receiver-0", NS_RECEPTOR, JSONObject().put("type", "LAUNCH").put("appId", APP), 12000) ?: return false
            app = appDe(r)
            var intentos = 0
            while (app == null && intentos++ < 10) {
                kotlinx.coroutines.delay(500)
                app = pedir("receiver-0", NS_RECEPTOR, JSONObject().put("type", "GET_STATUS"))?.let(::appDe)
            }
        }
        if (app == null) return false
        transporte = app.optString("transportId"); sesionApp = app.optString("sessionId")
        enviar(transporte!!, NS_CON, JSONObject().put("type", "CONNECT"))
        return true
    }

    private fun appDe(j: JSONObject): JSONObject? {
        val apps = j.optJSONObject("status")?.optJSONArray("applications") ?: return null
        for (i in 0 until apps.length()) { val a = apps.getJSONObject(i); if (a.optString("appId") == APP) return a }
        return null
    }

    suspend fun volumen(nivel: Float) {
        pedir("receiver-0", NS_RECEPTOR, JSONObject().put("type", "SET_VOLUME").put("volume", JSONObject().put("level", nivel.coerceIn(0f, 1f).toDouble())), 3000)
    }

    suspend fun volumenActual(): Float? =
        pedir("receiver-0", NS_RECEPTOR, JSONObject().put("type", "GET_STATUS"))?.optJSONObject("status")?.optJSONObject("volume")?.optDouble("level")?.toFloat()

    /** Cierra el reproductor en el aparato y la conexión. */
    suspend fun terminar() {
        sesionApp?.let { pedir("receiver-0", NS_RECEPTOR, JSONObject().put("type", "STOP").put("sessionId", it), 2000) }
        cerrar()
    }

    // ───────────────────────── canción ─────────────────────────

    /** Carga la canción en pausa, lista en [posMs]. Regresa cuando el aparato ya la tiene cargada. */
    suspend fun cargar(url: String, mime: String, titulo: String, artista: String, portada: String?, duracionMs: Long, posMs: Long, tocarYa: Boolean = false): Boolean {
        val t = transporte ?: return false
        val md = JSONObject().put("metadataType", if (mime.startsWith("video")) 0 else 3).put("title", titulo)
        if (artista.isNotBlank()) md.put("artist", artista).put("subtitle", artista)
        if (portada != null) md.put("images", JSONArray().put(JSONObject().put("url", portada)))
        val media = JSONObject().put("contentId", url).put("contentUrl", url).put("streamType", "BUFFERED").put("contentType", mime).put("metadata", md)
        if (duracionMs > 0) media.put("duration", duracionMs / 1000.0)
        val r = pedir(t, NS_MEDIA, JSONObject().put("type", "LOAD").put("media", media).put("autoplay", tocarYa).put("currentTime", posMs / 1000.0), 15000)
            ?: return false
        if (r.optString("type") == "LOAD_FAILED" || r.optString("type") == "INVALID_REQUEST") return false
        return true
    }

    private fun media(tipo: String) = JSONObject().put("type", tipo).put("mediaSessionId", sesionMedia)

    suspend fun tocar() { transporte?.let { pedir(it, NS_MEDIA, media("PLAY"), 3000) } }
    suspend fun pausar() { transporte?.let { pedir(it, NS_MEDIA, media("PAUSE"), 3000) } }

    /** Brinca a [ms]. Si [seguir] sigue tocando, si no queda en pausa. */
    suspend fun brincar(ms: Long, seguir: Boolean = true) {
        transporte?.let { pedir(it, NS_MEDIA, media("SEEK").put("currentTime", ms.coerceAtLeast(0) / 1000.0).put("resumeState", if (seguir) "PLAYBACK_START" else "PLAYBACK_PAUSE"), 4000) }
    }

    /** Toca un poquito más rápido o más lento (corrige sin que se note un brinco). */
    suspend fun velocidad(v: Double): Boolean {
        val t = transporte ?: return false
        val r = pedir(t, NS_MEDIA, media("SET_PLAYBACK_RATE").put("playbackRate", v), 3000) ?: return false
        if (r.optString("type") != "MEDIA_STATUS") return false
        val real = r.optJSONArray("status")?.optJSONObject(0)?.optDouble("playbackRate", 1.0) ?: 1.0
        return kotlin.math.abs(real - v) < .002
    }

    /** Una medición exacta: qué dijo el aparato, cuándo salió la pregunta y cuándo llegó la respuesta. */
    data class Medicion(val estado: String, val posMs: Long, val enviado: Long, val recibido: Long, val idleReason: String?)

    /** Pregunta dónde va, con la hora exacta de ida y de vuelta (para medir fino). */
    suspend fun medir(): Medicion? {
        val t = transporte ?: return null
        val t0 = SystemClock.elapsedRealtime()
        val r = pedir(t, NS_MEDIA, JSONObject().put("type", "GET_STATUS"), 3000) ?: return null
        val st = r.optJSONArray("status")?.optJSONObject(0) ?: return null
        return Medicion(
            st.optString("playerState", "IDLE"), (st.optDouble("currentTime", 0.0) * 1000).toLong(),
            t0, r.optLong("_llegada", SystemClock.elapsedRealtime()), st.optString("idleReason").takeIf { it.isNotBlank() },
        )
    }

    /** Manda «tocar» YA, sin esperar respuesta (para dispararlo en el milisegundo exacto). */
    fun tocarAhora(): Boolean {
        val t = transporte ?: return false
        return runCatching { enviar(t, NS_MEDIA, media("PLAY").put("requestId", numero.getAndIncrement())); true }.getOrDefault(false)
    }

    /** Deja la canción en pausa en [ms] (lista para dispararse). */
    suspend fun prepararEn(ms: Long) {
        transporte?.let { pedir(it, NS_MEDIA, media("SEEK").put("currentTime", ms.coerceAtLeast(0) / 1000.0).put("resumeState", "PLAYBACK_PAUSE"), 4000) }
    }

    /** Pregunta dónde va (y mide cuánto tarda la respuesta). */
    suspend fun consultar(): Estado? {
        val t = transporte ?: return null
        pedir(t, NS_MEDIA, JSONObject().put("type", "GET_STATUS"), 3000) ?: return null
        return ultimo
    }
}

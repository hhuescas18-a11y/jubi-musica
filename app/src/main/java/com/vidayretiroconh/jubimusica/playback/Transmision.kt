package com.vidayretiroconh.jubimusica.playback

import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.SystemClock
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.CastDevice
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaQueueItem
import com.google.android.gms.cast.MediaSeekOptions
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.common.images.WebImage
import com.vidayretiroconh.jubimusica.data.Cancion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap

/**
 * «Mandar a…»: toca tu música en la tele, el Nest Hub, las bocinas Nest o un Chromecast
 * (sistema de Google) o en teles Samsung, LG, Sony… (sistema DLNA). Todo por tu mismo Wi-Fi.
 *
 * El celular se vuelve el control remoto: la canción la toca el aparato, y aquí se ve la letra,
 * se pausa, se adelanta y se sube o baja el volumen.
 */
object Transmision {

    enum class Tipo { GOOGLE, TELE }

    data class Aparato(
        val id: String,
        val nombre: String,
        val detalle: String,
        val tipo: Tipo,
        val pantalla: Boolean,     // ¿tiene pantalla? (tele, Nest Hub) o solo bocina
    ) {
        val emoji: String get() = when {
            !pantalla -> "🔊"
            detalle.contains("hub", true) -> "🖼️"
            else -> "📺"
        }
    }

    data class Estado(
        val aparato: Aparato? = null,
        val conectando: Boolean = false,
        val sonando: Boolean = false,
        val posicionMs: Long = 0,
        val duracionMs: Long = 0,
        val cancionId: String? = null,
        val volumen: Float = -1f,           // 0 a 1 (−1 = no se sabe)
        val medidoEn: Long = 0,             // cuándo se midió la posición (para avanzarla suave)
    )

    /** Una canción lista para mandarse. */
    class Pista(val cancion: Cancion, val karaokeWav: File?)

    private val _aparatos = MutableStateFlow<List<Aparato>>(emptyList())
    val aparatos: StateFlow<List<Aparato>> = _aparatos.asStateFlow()
    private val _buscando = MutableStateFlow(false)
    val buscando: StateFlow<Boolean> = _buscando.asStateFlow()
    private val _estado = MutableStateFlow(Estado())
    val estado: StateFlow<Estado> = _estado.asStateFlow()
    private val _aviso = MutableStateFlow<String?>(null)
    /** Un mensaje para mostrar (se borra al leerlo). */
    val aviso: StateFlow<String?> = _aviso.asStateFlow()
    fun avisoVisto() { _aviso.value = null }

    val activa: Boolean get() = _estado.value.aparato != null

    /** La app se entera cuando el aparato cambia de canción (para mostrar su letra). */
    @Volatile var alCambiarCancion: ((String) -> Unit)? = null
    /** La app se entera cuando se cortó (desde la tele, o se perdió el Wi-Fi). */
    @Volatile var alTerminar: ((String?, Long) -> Unit)? = null

    private val alcance = MainScope()
    private lateinit var app: Context

    // ───────────────────────── búsqueda ─────────────────────────

    private var router: MediaRouter? = null
    private val teles = ConcurrentHashMap<String, Dlna.Tele>()
    private var trabajoBusqueda: Job? = null
    private var candado: WifiManager.MulticastLock? = null

    private val selector by lazy {
        MediaRouteSelector.Builder()
            .addControlCategory(CastMediaControlIntent.categoryForCast(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID))
            .build()
    }

    private fun castContext(): CastContext? = if (!::app.isInitialized) null else runCatching {
        @Suppress("DEPRECATION")
        CastContext.getSharedInstance(app)
    }.getOrNull()

    /** ¿Están los servicios de Google para hablar con Nest y Chromecast? */
    fun googleDisponible(ctx: Context): Boolean { app = ctx.applicationContext; return castContext() != null }

    private val oyenteRutas = object : MediaRouter.Callback() {
        override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = juntar()
        override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = juntar()
        override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = juntar()
    }

    private fun rutasGoogle(): List<MediaRouter.RouteInfo> =
        router?.routes?.filter { !it.isDefault && !it.isBluetooth && it.isEnabled && it.matchesSelector(selector) } ?: emptyList()

    private fun juntar() {
        val g = rutasGoogle().map { r ->
            val d = runCatching { CastDevice.getFromBundle(r.extras) }.getOrNull()
            Aparato(
                id = "g:" + r.id, nombre = r.name,
                detalle = d?.modelName ?: (r.description ?: "Google"),
                tipo = Tipo.GOOGLE,
                pantalla = d?.hasCapability(CastDevice.CAPABILITY_VIDEO_OUT) ?: true,
            )
        }
        val t = teles.values.map { Aparato("t:" + it.udn, it.nombre, it.modelo.ifBlank { "Tele" }, Tipo.TELE, true) }
        // una tele con Chromecast integrado puede aparecer dos veces: se prefiere el sistema de Google
        val nombresG = g.map { it.nombre.lowercase() }.toSet()
        _aparatos.value = (g + t.filter { it.nombre.lowercase() !in nombresG }).sortedBy { it.nombre.lowercase() }
    }

    /** Empieza a buscar en tu Wi-Fi (mientras está abierta la ventana «Mandar a…»). */
    fun buscar(ctx: Context) {
        app = ctx.applicationContext
        castContext()
        runCatching {
            val r = MediaRouter.getInstance(app)
            router = r
            r.addCallback(selector, oyenteRutas, MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY or MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN)
        }
        juntar()
        if (trabajoBusqueda?.isActive == true) return
        trabajoBusqueda = alcance.launch {
            _buscando.value = true
            runCatching {
                val wifi = app.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                candado = wifi?.createMulticastLock("cocoteando")?.apply { setReferenceCounted(false); acquire() }
            }
            repeat(3) {
                withContext(Dispatchers.IO) { Dlna.buscar(3000) { t -> teles[t.udn] = t; alcance.launch { juntar() } } }
                juntar()
            }
            runCatching { candado?.release() }
            _buscando.value = false
        }
    }

    fun dejarDeBuscar() {
        runCatching { router?.removeCallback(oyenteRutas) }
        trabajoBusqueda?.cancel(); trabajoBusqueda = null
        runCatching { candado?.release() }
        _buscando.value = false
    }

    // ───────────────────────── conectar ─────────────────────────

    private var pistas: List<Pista> = emptyList()
    private var urls = HashMap<String, String>()
    private var indice = 0
    private var posInicial = 0L
    private var sesion: CastSession? = null
    private var tele: Dlna.Tele? = null
    private var trabajoReloj: Job? = null

    /** Conecta con el aparato y le manda la lista, empezando por la primera en [posMs]. */
    fun conectar(ctx: Context, a: Aparato, lista: List<Pista>, posMs: Long) {
        app = ctx.applicationContext
        if (lista.isEmpty()) return
        if (ServidorLocal.miIp() == null) { _aviso.value = "Conéctate a tu Wi-Fi para mandar la música."; return }
        if (activa) desconectar(avisar = false)
        pistas = lista; indice = 0; posInicial = posMs; urls.clear()
        _estado.value = Estado(aparato = a, conectando = true, cancionId = lista[0].cancion.id)
        when (a.tipo) {
            Tipo.GOOGLE -> conectarGoogle(a)
            Tipo.TELE -> conectarTele(a)
        }
        // mantiene vivo el celular (pantalla apagada) para que la tele pueda pedir cada canción
        if (activa) ServicioTele.iniciar(app)
    }

    /** La canción que está sonando en el aparato. */
    fun pistaActual(): Cancion? = _estado.value.cancionId?.let { id -> pistas.firstOrNull { it.cancion.id == id }?.cancion }

    /** Desde la notificación: corta y avisa a la app para que el celular quede en el mismo lugar. */
    fun regresarAlCelular() {
        if (!activa) return
        val (id, pos) = desconectar()
        alTerminar?.invoke(id, pos)
    }

    /** Vuelve a mandar la lista (por ejemplo, al prender o apagar el karaoke). */
    fun recargar(lista: List<Pista>, posMs: Long) {
        if (!activa || lista.isEmpty()) return
        pistas = lista; indice = 0; posInicial = posMs; urls.clear()
        when (_estado.value.aparato?.tipo) {
            Tipo.GOOGLE -> sesion?.let { cargarGoogle(it) }
            Tipo.TELE -> tocarTele(0, posMs)
            null -> {}
        }
    }

    /** Corta y regresa la música al celular. Regresa qué canción iba y en qué segundo. */
    fun desconectar(avisar: Boolean = true): Pair<String?, Long> {
        val e = _estado.value
        val pos = posicionAhora()
        trabajoReloj?.cancel(); trabajoReloj = null
        when (e.aparato?.tipo) {
            Tipo.GOOGLE -> runCatching {
                castContext()?.sessionManager?.removeSessionManagerListener(oyenteSesion, CastSession::class.java)
                castContext()?.sessionManager?.endCurrentSession(true)
                router?.let { r -> r.selectRoute(r.defaultRoute) }
            }
            Tipo.TELE -> tele?.let { t -> alcance.launch(Dispatchers.IO) { runCatching { Dlna.detener(t) } } }
            null -> {}
        }
        sesion = null; tele = null
        ServidorLocal.apagar()
        if (::app.isInitialized) runCatching { File(app.cacheDir, "tele").deleteRecursively() }
        _estado.value = Estado()
        if (avisar && e.aparato != null) _aviso.value = "Listo, la música regresó a tu celular."
        return e.cancionId to pos
    }

    /** Si el aparato se desconectó solo (lo apagaron, se fue el Wi-Fi…). */
    private fun cortado(motivo: String) {
        if (!activa) return
        val (id, pos) = desconectar(avisar = false)
        _aviso.value = motivo
        alTerminar?.invoke(id, pos)
    }

    // ───────────────────────── direcciones de cada canción ─────────────────────────

    private fun urlDe(p: Pista): String? = urls.getOrPut(p.cancion.id) {
        val c = p.cancion
        val wav = p.karaokeWav?.takeIf { it.exists() && !c.esVideo }
        // la versión sin voz se prepara de una vez en segundo plano, para que la tele no espere
        if (wav != null) alcance.launch(Dispatchers.IO) { runCatching { soloMusica(wav, c.id) } }
        val e = if (wav != null) ServidorLocal.Entrada("audio/wav") { ServidorLocal.deArchivo(soloMusica(wav, c.id))() }
        else ServidorLocal.Entrada(ServidorLocal.mimeDe(c.nombreArchivo, c.esVideo), ServidorLocal.deUri(app, c.mediaUri))
        ServidorLocal.publicar(if (wav != null) "${c.id}.wav" else c.nombreArchivo, e) ?: return null
    }

    private fun mimeDe(p: Pista): String =
        if (p.karaokeWav?.exists() == true && !p.cancion.esVideo) "audio/wav" else ServidorLocal.mimeDe(p.cancion.nombreArchivo, p.cancion.esVideo)

    private fun portadaDe(c: Cancion): String? {
        val u = c.portadaUri?.substringBefore('#') ?: return null
        val ext = u.substringAfterLast('.', "").lowercase()
        val mime = if (ext in setOf("jpg", "jpeg", "png", "webp")) ServidorLocal.mimeDe(u, false) else "image/jpeg"
        return ServidorLocal.publicar("portada.${if (mime == "image/png") "png" else "jpg"}", ServidorLocal.Entrada(mime, ServidorLocal.deUri(app, u)))
    }

    /**
     * El karaoke se guarda con 4 canales (voz y música separadas). La tele necesita 2:
     * se sacan solo los de la música (sin la voz). Se hace una vez y se borra al terminar.
     */
    @Synchronized
    fun soloMusica(wav4: File, id: String, destino: File? = null): File {
        val listo = destino ?: File(File(app.cacheDir, "tele").apply { mkdirs() }, "$id.wav")
        if (listo.exists() && listo.length() > 44) return listo
        val sal = File(listo.parentFile, listo.name + ".tmp")
        DataInputStream(BufferedInputStream(FileInputStream(wav4), 1 shl 16)).use { ent ->
            fun le32(): Int { val b = ByteArray(4); ent.readFully(b); return ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).int }
            fun le16(): Int { val b = ByteArray(2); ent.readFully(b); return ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF }
            val riff = ByteArray(4); ent.readFully(riff); le32(); val wave = ByteArray(4); ent.readFully(wave)
            require(String(riff) == "RIFF" && String(wave) == "WAVE") { "No es WAV" }
            var canales = 0; var tasa = 0; var bits = 16; var datos = -1L
            while (datos < 0) {
                val id4 = ByteArray(4); ent.readFully(id4); val tam = le32().toLong() and 0xFFFFFFFFL
                when (String(id4)) {
                    "fmt " -> { le16(); canales = le16(); tasa = le32(); le32(); le16(); bits = le16(); ent.skipBytes((tam - 16).toInt()) }
                    "data" -> datos = tam
                    else -> ent.skipBytes(tam.toInt())
                }
            }
            require(bits == 16 && canales >= 2) { "Formato no esperado" }
            val (izq, der) = if (canales >= 4) 2 to 3 else 0 to 1
            val cuadro = canales * 2
            val cuadros = if (datos in 1..0xFFFFFFF0L) datos / cuadro else (wav4.length() - 44) / cuadro
            val bytesSal = cuadros * 4
            BufferedOutputStream(FileOutputStream(sal), 1 shl 16).use { o ->
                val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
                h.put("RIFF".toByteArray()).putInt((36 + bytesSal).toInt()).put("WAVE".toByteArray())
                h.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(2).putInt(tasa).putInt(tasa * 4).putShort(4).putShort(16)
                h.put("data".toByteArray()).putInt(bytesSal.toInt())
                o.write(h.array())
                val ent2 = ByteArray(cuadro * 4096); val sal2 = ByteArray(4 * 4096)
                var falta = cuadros
                while (falta > 0) {
                    val n = minOf(4096L, falta).toInt()
                    ent.readFully(ent2, 0, n * cuadro)
                    for (i in 0 until n) {
                        val b = i * cuadro
                        sal2[i * 4] = ent2[b + izq * 2]; sal2[i * 4 + 1] = ent2[b + izq * 2 + 1]
                        sal2[i * 4 + 2] = ent2[b + der * 2]; sal2[i * 4 + 3] = ent2[b + der * 2 + 1]
                    }
                    o.write(sal2, 0, n * 4); falta -= n
                }
            }
        }
        sal.renameTo(listo)
        return listo
    }

    // ───────────────────────── aparatos de Google ─────────────────────────

    private val oyenteSesion = object : SessionManagerListener<CastSession> {
        override fun onSessionStarted(s: CastSession, id: String) { sesion = s; cargarGoogle(s) }
        override fun onSessionResumed(s: CastSession, ok: Boolean) { sesion = s; cargarGoogle(s) }
        override fun onSessionStartFailed(s: CastSession, error: Int) = cortado("No pude conectar con el aparato. Revisa que esté prendido y en tu mismo Wi-Fi.")
        override fun onSessionEnded(s: CastSession, error: Int) = cortado("Se desconectó el aparato. La música regresó a tu celular.")
        override fun onSessionSuspended(s: CastSession, reason: Int) {}
        override fun onSessionStarting(s: CastSession) {}
        override fun onSessionEnding(s: CastSession) {}
        override fun onSessionResuming(s: CastSession, id: String) {}
        override fun onSessionResumeFailed(s: CastSession, error: Int) = cortado("Se perdió la conexión con el aparato.")
    }

    private fun conectarGoogle(a: Aparato) {
        val cc = castContext()
        val r = router
        val ruta = rutasGoogle().firstOrNull { "g:" + it.id == a.id }
        if (cc == null || r == null || ruta == null) { _estado.value = Estado(); _aviso.value = "No encontré ese aparato. Vuelve a buscar."; return }
        cc.sessionManager.addSessionManagerListener(oyenteSesion, CastSession::class.java)
        r.selectRoute(ruta)
    }

    private fun item(p: Pista): MediaQueueItem? {
        val c = p.cancion
        val url = urlDe(p) ?: return null
        val tipo = if (c.esVideo) MediaMetadata.MEDIA_TYPE_MOVIE else MediaMetadata.MEDIA_TYPE_MUSIC_TRACK
        val md = MediaMetadata(tipo).apply {
            putString(MediaMetadata.KEY_TITLE, c.titulo)
            if (c.artista.isNotBlank()) putString(MediaMetadata.KEY_ARTIST, c.artista)
            if (c.album.isNotBlank() && !c.esVideo) putString(MediaMetadata.KEY_ALBUM_TITLE, c.album)
            putString(MediaMetadata.KEY_SUBTITLE, if (c.artista.isNotBlank()) c.artista else "Cocoteando ATM")
            portadaDe(c)?.let { addImage(WebImage(Uri.parse(it))) }
        }
        val info = MediaInfo.Builder(url)
            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
            .setContentType(mimeDe(p))
            .setMetadata(md)
            .apply { if (c.duracionMs > 0) setStreamDuration(c.duracionMs) }
            .setCustomData(JSONObject().put("id", c.id))
            .build()
        return MediaQueueItem.Builder(info).setAutoplay(true).setPreloadTime(8.0).setCustomData(JSONObject().put("id", c.id)).build()
    }

    private const val LOTE = 25
    private var enviadas = 0

    @Suppress("DEPRECATION")
    private fun cargarGoogle(s: CastSession) {
        val rmc = s.remoteMediaClient ?: return cortado("El aparato no aceptó la música.")
        rmc.unregisterCallback(oyenteRemoto)
        rmc.registerCallback(oyenteRemoto)
        val primeras = pistas.take(LOTE).mapNotNull(::item)
        if (primeras.isEmpty()) return cortado("No pude preparar la canción para mandarla.")
        enviadas = minOf(LOTE, pistas.size)
        rmc.queueLoad(primeras.toTypedArray(), 0, MediaStatus.REPEAT_MODE_REPEAT_OFF, posInicial, null)
            .setResultCallback { r -> if (!r.status.isSuccess) _aviso.value = "El aparato no pudo tocar esta canción (formato no compatible)." }
        _estado.value = _estado.value.copy(conectando = false, volumen = runCatching { s.volume.toFloat() }.getOrDefault(-1f))
        relojGoogle(rmc)
    }

    private val oyenteRemoto = object : RemoteMediaClient.Callback() {
        override fun onStatusUpdated() { sesion?.remoteMediaClient?.let(::leerGoogle) }
        override fun onQueueStatusUpdated() { sesion?.remoteMediaClient?.let(::leerGoogle) }
    }

    @Suppress("DEPRECATION")
    private fun leerGoogle(rmc: RemoteMediaClient) {
        val st = rmc.mediaStatus ?: return
        val id = st.getQueueItemById(st.currentItemId)?.customData?.optString("id")?.takeIf { it.isNotBlank() }
            ?: rmc.mediaInfo?.customData?.optString("id")
        val i = pistas.indexOfFirst { it.cancion.id == id }
        if (i >= 0 && i != indice) {
            indice = i
            alCambiarCancion?.invoke(pistas[i].cancion.id)
            // se acerca el final de lo enviado: se mandan las siguientes
            if (enviadas < pistas.size && i >= enviadas - 4) {
                val mas = pistas.subList(enviadas, minOf(pistas.size, enviadas + LOTE)).mapNotNull(::item)
                enviadas = minOf(pistas.size, enviadas + LOTE)
                if (mas.isNotEmpty()) rmc.queueInsertItems(mas.toTypedArray(), MediaQueueItem.INVALID_ITEM_ID, null)
            }
        }
        val sonando = st.playerState == MediaStatus.PLAYER_STATE_PLAYING || st.playerState == MediaStatus.PLAYER_STATE_BUFFERING
        _estado.value = _estado.value.copy(
            sonando = sonando,
            cancionId = if (i >= 0) pistas[i].cancion.id else _estado.value.cancionId,
            posicionMs = rmc.approximateStreamPosition, duracionMs = rmc.streamDuration.takeIf { it > 0 } ?: _estado.value.duracionMs,
            medidoEn = SystemClock.elapsedRealtime(),
            volumen = runCatching { sesion?.volume?.toFloat() }.getOrNull() ?: _estado.value.volumen,
        )
    }

    private fun relojGoogle(rmc: RemoteMediaClient) {
        trabajoReloj?.cancel()
        trabajoReloj = alcance.launch { while (isActive) { leerGoogle(rmc); delay(700) } }
    }

    // ───────────────────────── teles DLNA ─────────────────────────

    @Volatile private var ordenPropiaHasta = 0L

    private fun conectarTele(a: Aparato) {
        val t = teles[a.id.removePrefix("t:")] ?: run { _estado.value = Estado(); _aviso.value = "No encontré esa tele. Vuelve a buscar."; return }
        tele = t
        alcance.launch {
            val v = withContext(Dispatchers.IO) { runCatching { Dlna.volumen(t) }.getOrNull() }
            _estado.value = _estado.value.copy(volumen = v?.let { it / 100f } ?: -1f)
        }
        tocarTele(0, posInicial)
        trabajoReloj?.cancel()
        trabajoReloj = alcance.launch {
            var antes: String? = null
            var ultimaPos = 0L; var ultimaDur = 0L
            var fallas = 0
            while (isActive) {
                delay(1000)
                val tt = tele ?: break
                val (st, pd) = withContext(Dispatchers.IO) { runCatching { Dlna.estado(tt) }.getOrNull() to runCatching { Dlna.posicion(tt) }.getOrNull() }
                if (st == null) { if (++fallas >= 8) { cortado("Se perdió la conexión con la tele. La música regresó a tu celular."); break } else continue }
                fallas = 0
                pd?.let { (p, d) -> ultimaPos = p; if (d > 0) ultimaDur = d }
                _estado.value = _estado.value.copy(
                    conectando = st == "TRANSITIONING" && _estado.value.conectando,
                    sonando = st == "PLAYING" || st == "TRANSITIONING",
                    posicionMs = ultimaPos, duracionMs = ultimaDur.takeIf { it > 0 } ?: pistas.getOrNull(indice)?.cancion?.duracionMs ?: 0,
                    medidoEn = SystemClock.elapsedRealtime(),
                )
                if (st == "PLAYING") _estado.value = _estado.value.copy(conectando = false)
                // terminó la canción sola: sigue la siguiente
                val terminoSola = antes == "PLAYING" && (st == "STOPPED" || st == "NO_MEDIA_PRESENT") &&
                    SystemClock.elapsedRealtime() > ordenPropiaHasta && (ultimaDur == 0L || ultimaPos + 5000 >= ultimaDur)
                if (terminoSola) {
                    if (indice + 1 < pistas.size) tocarTele(indice + 1, 0) else _estado.value = _estado.value.copy(sonando = false)
                }
                antes = st
            }
        }
    }

    private fun tocarTele(i: Int, posMs: Long) {
        val t = tele ?: return
        val p = pistas.getOrNull(i) ?: return
        indice = i
        ordenPropiaHasta = SystemClock.elapsedRealtime() + 4000
        _estado.value = _estado.value.copy(cancionId = p.cancion.id, posicionMs = posMs, duracionMs = p.cancion.duracionMs, conectando = true, medidoEn = SystemClock.elapsedRealtime())
        alCambiarCancion?.invoke(p.cancion.id)
        alcance.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val url = urlDe(p) ?: return@runCatching false
                    val ok = Dlna.tocar(t, url, mimeDe(p), p.cancion.titulo, p.cancion.artista, portadaDe(p.cancion), p.cancion.duracionMs)
                    if (ok && posMs > 1500) { delay(1500); Dlna.irA(t, posMs) }
                    ok
                }.getOrDefault(false)
            }
            if (!ok) {
                _estado.value = _estado.value.copy(conectando = false)
                _aviso.value = "La tele no aceptó «${p.cancion.titulo}». Puede que no lea ese formato."
            }
        }
    }

    // ───────────────────────── controles ─────────────────────────

    /** Posición calculada al momento (entre una medición y otra avanza sola). */
    fun posicionAhora(): Long {
        val e = _estado.value
        if (!e.sonando || e.medidoEn == 0L) return e.posicionMs
        val p = e.posicionMs + (SystemClock.elapsedRealtime() - e.medidoEn)
        return if (e.duracionMs > 0) p.coerceAtMost(e.duracionMs) else p
    }

    fun playPausa() {
        val e = _estado.value
        when (e.aparato?.tipo) {
            Tipo.GOOGLE -> sesion?.remoteMediaClient?.let { if (e.sonando) it.pause() else it.play() }
            Tipo.TELE -> tele?.let { t ->
                _estado.value = e.copy(sonando = !e.sonando, posicionMs = posicionAhora(), medidoEn = SystemClock.elapsedRealtime())
                alcance.launch(Dispatchers.IO) { runCatching { if (e.sonando) Dlna.pausa(t) else Dlna.play(t) } }
            }
            null -> {}
        }
    }

    fun pausar() { if (_estado.value.sonando) playPausa() }

    @Suppress("DEPRECATION")
    fun siguiente() {
        when (_estado.value.aparato?.tipo) {
            Tipo.GOOGLE -> sesion?.remoteMediaClient?.queueNext(null)
            Tipo.TELE -> if (indice + 1 < pistas.size) tocarTele(indice + 1, 0)
            null -> {}
        }
    }

    @Suppress("DEPRECATION")
    fun anterior() {
        if (posicionAhora() > 3000) { irA(0); return }
        when (_estado.value.aparato?.tipo) {
            Tipo.GOOGLE -> sesion?.remoteMediaClient?.queuePrev(null)
            Tipo.TELE -> tocarTele((indice - 1).coerceAtLeast(0), 0)
            null -> {}
        }
    }

    fun irA(ms: Long) {
        val e = _estado.value
        _estado.value = e.copy(posicionMs = ms, medidoEn = SystemClock.elapsedRealtime())
        when (e.aparato?.tipo) {
            Tipo.GOOGLE -> sesion?.remoteMediaClient?.seek(MediaSeekOptions.Builder().setPosition(ms).build())
            Tipo.TELE -> tele?.let { t -> alcance.launch(Dispatchers.IO) { runCatching { Dlna.irA(t, ms) } } }
            null -> {}
        }
    }

    /** Brinca a una canción de la lista. */
    @Suppress("DEPRECATION")
    fun saltarA(cancionId: String) {
        val i = pistas.indexOfFirst { it.cancion.id == cancionId }
        if (i < 0) return
        when (_estado.value.aparato?.tipo) {
            Tipo.GOOGLE -> sesion?.remoteMediaClient?.let { rmc ->
                val st = rmc.mediaStatus
                val item = st?.queueItems?.firstOrNull { it.customData?.optString("id") == cancionId }
                if (item != null) rmc.queueJumpToItem(item.itemId, null)
                else { pistas = pistas.drop(i); indice = 0; posInicial = 0; sesion?.let(::cargarGoogle) }
            }
            Tipo.TELE -> tocarTele(i, 0)
            null -> {}
        }
    }

    fun ponerVolumen(v: Float) {
        val x = v.coerceIn(0f, 1f)
        _estado.value = _estado.value.copy(volumen = x)
        when (_estado.value.aparato?.tipo) {
            Tipo.GOOGLE -> runCatching { sesion?.volume = x.toDouble() }
            Tipo.TELE -> tele?.let { t -> alcance.launch(Dispatchers.IO) { runCatching { Dlna.ponerVolumen(t, (x * 100).toInt()) } } }
            null -> {}
        }
    }

    fun subirVolumen(paso: Float) {
        val v = _estado.value.volumen.takeIf { it >= 0f } ?: .5f
        ponerVolumen(v + paso)
    }

    // ───────────────────────── solo para las fotos de prueba ─────────────────────────
    internal fun demo(aparatos: List<Aparato>, estado: Estado, buscando: Boolean = false) {
        _aparatos.value = aparatos; _estado.value = estado; _buscando.value = buscando
    }
}

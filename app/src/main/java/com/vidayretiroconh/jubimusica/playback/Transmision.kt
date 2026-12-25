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

    enum class Tipo { GOOGLE, TELE, ROKU, FIESTA }

    data class Aparato(
        val id: String,
        val nombre: String,
        val detalle: String,
        val tipo: Tipo,
        val pantalla: Boolean,     // ¿tiene pantalla? (tele, Nest Hub) o solo bocina
    ) {
        val emoji: String get() = when {
            tipo == Tipo.FIESTA -> "🎉"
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
    private val rokus = ConcurrentHashMap<String, Roku.Tele>()
    /** Dirección de cada aparato de Google (para la fiesta, que les habla directo). */
    private val direcciones = ConcurrentHashMap<String, Pair<String, Int>>()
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
            d?.inetAddress?.hostAddress?.let { h -> direcciones["g:" + r.id] = h to (d.servicePort.takeIf { it > 0 } ?: 8009) }
            Aparato(
                id = "g:" + r.id, nombre = r.name,
                detalle = d?.modelName ?: (r.description ?: "Google"),
                tipo = Tipo.GOOGLE,
                pantalla = d?.hasCapability(CastDevice.CAPABILITY_VIDEO_OUT) ?: true,
            )
        }
        val t = teles.values.map { Aparato("t:" + it.udn, it.nombre, it.modelo.ifBlank { "Tele" }, Tipo.TELE, true) }
        val r = rokus.values.map { Aparato("r:" + it.base, it.nombre, it.modelo, Tipo.ROKU, true) }
        // una tele puede aparecer por dos caminos: se prefiere Google, luego Roku, luego DLNA
        val nombresG = g.map { it.nombre.lowercase() }.toSet()
        val rr = r.filter { it.nombre.lowercase() !in nombresG }
        val nombresR = nombresG + rr.map { it.nombre.lowercase() }
        _aparatos.value = (g + rr + t.filter { it.nombre.lowercase() !in nombresR }).sortedBy { it.nombre.lowercase() }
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
            // cada vez que se busca se empieza de cero: así en otra casa (otro Wi-Fi) aparecen sus aparatos, no los de antes
            teles.clear(); rokus.clear(); juntar()
            repeat(3) { vuelta ->
                withContext(Dispatchers.IO) {
                    kotlinx.coroutines.coroutineScope {
                        launch { Dlna.buscar(3000) { t -> teles[t.udn] = t; alcance.launch { juntar() } } }
                        launch { Roku.buscar(3000) { r -> rokus[r.base] = r; alcance.launch { juntar() } } }
                        // búsqueda profunda (una vez): puerta por puerta en tu red, para las Roku que no contestan al grito
                        if (vuelta == 0) launch { Roku.buscarPorRed { r -> if (rokus.values.none { it.base == r.base }) { rokus[r.base] = r; alcance.launch { juntar() } } } }
                    }
                }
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
            Tipo.ROKU -> conectarRoku(a)
            Tipo.FIESTA -> {}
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
            Tipo.ROKU -> tocarRoku(0)
            Tipo.FIESTA -> tocarFiesta(0, posMs)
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
            Tipo.ROKU -> roku?.let { t -> alcance.launch(Dispatchers.IO) { runCatching { Roku.detener(t) } } }
            Tipo.FIESTA -> { Fiesta.alTerminarCancion = null; alcance.launch(Dispatchers.IO) { runCatching { Fiesta.terminar() } } }
            null -> {}
        }
        volFiesta = null; prueba = null
        sesion = null; tele = null; roku = null
        volUsuario = -1f; atenuacion = 1f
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

    // ───────────────────────── teles Roku ─────────────────────────

    private var roku: Roku.Tele? = null

    private fun conectarRoku(a: Aparato) {
        val t = rokus[a.id.removePrefix("r:")] ?: run { _estado.value = Estado(); _aviso.value = "No encontré esa tele Roku. Vuelve a buscar."; return }
        roku = t
        tocarRoku(0)
        if (posInicial > 5000) _aviso.value = "En las teles Roku la canción empieza desde el principio."
        trabajoReloj?.cancel()
        trabajoReloj = alcance.launch {
            var antes: String? = null
            var ultimaPos = 0L; var ultimaDur = 0L
            var fallas = 0
            var avisoLimitado = false
            while (isActive) {
                delay(1000)
                val tt = roku ?: break
                val (cod, r) = withContext(Dispatchers.IO) { Roku.consultar(tt) }
                if (cod == -1) { if (++fallas >= 8) { cortado("Se perdió la conexión con la tele Roku. La música regresó a tu celular."); break } else continue }
                fallas = 0
                if (r == null) {
                    // la tele contesta pero no deja preguntar dónde va (modo «limitado»): la app lleva la cuenta con su propio reloj
                    if (!avisoLimitado && cod == 403) {
                        avisoLimitado = true
                        _aviso.value = "Tu Roku no deja que la app vea dónde va la canción. Suena igual; para controlarla al 100 %: en la tele, Configuración → Sistema → Configuración avanzada del sistema → Control por aplicaciones móviles → Activado."
                    }
                    val e = _estado.value
                    if (e.sonando && !e.conectando) {
                        val pos = e.posicionMs + (SystemClock.elapsedRealtime() - e.medidoEn)
                        val dur = pistas.getOrNull(indice)?.cancion?.duracionMs ?: 0
                        if (dur > 0 && pos >= dur + 1500) { if (indice + 1 < pistas.size) tocarRoku(indice + 1) else _estado.value = e.copy(sonando = false) }
                        else _estado.value = e.copy(posicionMs = pos, medidoEn = SystemClock.elapsedRealtime())
                    }
                    continue
                }
                val propia = SystemClock.elapsedRealtime() < ordenPropiaHasta
                if (r.posMs > 0) ultimaPos = r.posMs
                if (r.durMs > 0) ultimaDur = r.durMs
                val sonando = r.estado == "play" || r.estado == "buffer" || r.estado == "startup"
                if (!propia) _estado.value = _estado.value.copy(
                    conectando = (r.estado == "startup" || r.estado == "buffer") && _estado.value.conectando,
                    sonando = sonando, posicionMs = ultimaPos,
                    duracionMs = ultimaDur.takeIf { it > 0 } ?: pistas.getOrNull(indice)?.cancion?.duracionMs ?: 0,
                    medidoEn = SystemClock.elapsedRealtime(),
                )
                if (r.estado == "play") _estado.value = _estado.value.copy(conectando = false)
                val dur = ultimaDur.takeIf { it > 0 } ?: pistas.getOrNull(indice)?.cancion?.duracionMs ?: 0
                val terminoSola = antes == "play" && r.estado != "play" && r.estado != "pause" && r.estado != "buffer" &&
                    !propia && (dur == 0L || ultimaPos + 5000 >= dur)
                if (terminoSola) {
                    if (indice + 1 < pistas.size) tocarRoku(indice + 1) else _estado.value = _estado.value.copy(sonando = false)
                }
                antes = r.estado
            }
        }
    }

    private fun tocarRoku(i: Int) {
        val t = roku ?: return
        val p = pistas.getOrNull(i) ?: return
        indice = i
        ordenPropiaHasta = SystemClock.elapsedRealtime() + 5000
        _estado.value = _estado.value.copy(cancionId = p.cancion.id, posicionMs = 0, duracionMs = p.cancion.duracionMs, conectando = true, sonando = true, medidoEn = SystemClock.elapsedRealtime())
        alCambiarCancion?.invoke(p.cancion.id)
        alcance.launch {
            val cod = withContext(Dispatchers.IO) {
                runCatching {
                    val url = urlDe(p) ?: return@runCatching -2
                    Roku.tocarCodigo(t, url, mimeDe(p), p.cancion.titulo, p.cancion.artista, portadaDe(p.cancion))
                }.getOrDefault(-1)
            }
            if (cod in 200..299) {
                // la tele aceptó: se cuenta desde ya (si luego dice dónde va, se corrige con eso)
                _estado.value = _estado.value.copy(conectando = false, sonando = true, posicionMs = 0, medidoEn = SystemClock.elapsedRealtime())
            } else {
                _estado.value = _estado.value.copy(conectando = false, sonando = false)
                _aviso.value = mensajeRoku(cod, p.cancion.titulo)
            }
        }
    }

    /** Qué decirle a Horacio según lo que contestó la Roku. */
    private fun mensajeRoku(cod: Int, titulo: String): String = when (cod) {
        403 -> "La tele Roku está bloqueando a las apps. En la tele: Configuración → Sistema → Configuración avanzada del sistema → Control por aplicaciones móviles → Activado (o «Acceso a la red: Predeterminado»). Luego vuelve a tocar la tele aquí."
        404 -> "A tu tele le falta «Play on Roku» (el canal que recibe la música). Abre «Revisar mi tele» y toca «Instalar Play on Roku»."
        -1 -> "La tele no contestó. Revisa que esté prendida (no en reposo) y en el mismo Wi-Fi, y vuelve a intentar."
        -2 -> "No pude preparar «$titulo» para mandarla."
        else -> "La tele Roku no aceptó «$titulo» (respondió $cod). Abre «Revisar mi tele» para ver qué pasa."
    }

    // ───────────────────────── revisar mi tele (diagnóstico) ─────────────────────────

    /** Un renglón del diagnóstico: ✓ (bien), ✗ (aquí está el problema) o • (dato). */
    data class Paso(val titulo: String, val bien: Boolean?, val detalle: String)
    data class Diagnostico(
        val pasos: List<Paso> = emptyList(), val andando: Boolean = false, val avance: String = "",
        val rokus: List<Roku.Revision> = emptyList(), val conclusion: String = "",
    )

    private val _diagnostico = MutableStateFlow(Diagnostico())
    val diagnostico: StateFlow<Diagnostico> = _diagnostico.asStateFlow()

    /** Revisa paso a paso por qué no aparece o no suena la tele, y dice qué hacer. */
    fun diagnosticar(ctx: Context) {
        if (_diagnostico.value.andando) return
        app = ctx.applicationContext
        val pasos = ArrayList<Paso>()
        fun publicar(avance: String) { _diagnostico.value = Diagnostico(pasos.toList(), true, avance) }
        publicar("Revisando tu Wi-Fi…")
        alcance.launch(Dispatchers.IO) {
            val ip = ServidorLocal.miIp()
            val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            val caps = runCatching { cm?.getNetworkCapabilities(cm.activeNetwork) }.getOrNull()
            val vpn = caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) == true
            if (ip == null) {
                pasos += Paso("Wi-Fi", false, "Tu celular no está en un Wi-Fi de casa. Conéctate al mismo Wi-Fi de la tele.")
                _diagnostico.value = Diagnostico(pasos.toList(), false, "", conclusion = "Primero conéctate al Wi-Fi."); return@launch
            }
            val prefijo = runCatching { java.net.NetworkInterface.getByInetAddress(ip)?.interfaceAddresses?.firstOrNull { it.address == ip }?.networkPrefixLength?.toInt() }.getOrNull()
            pasos += Paso("Wi-Fi", true, "Tu celular está en la red ${ip.hostAddress}" + (prefijo?.let { " (/$it)" } ?: ""))
            if (vpn) pasos += Paso("VPN", false, "Tienes una VPN prendida: puede esconder los aparatos de tu casa. Apágala un momento y vuelve a revisar.")
            publicar("Preguntando en el Wi-Fi quién está…")
            val roku = java.util.Collections.synchronizedSet(LinkedHashSet<String>())
            val todos = java.util.Collections.synchronizedSet(HashSet<String>())
            val h1 = kotlin.concurrent.thread { Dlna.ssdp("roku:ecp", 3500) { loc -> roku += loc } }
            val h2 = kotlin.concurrent.thread { Dlna.ssdp("ssdp:all", 3500) { loc -> todos += loc.substringAfter("//").substringBefore('/').substringBefore(':') } }
            h1.join(); h2.join()
            pasos += Paso("Búsqueda en el Wi-Fi", todos.isNotEmpty(),
                if (todos.isEmpty()) "Nadie contestó la búsqueda. Tu módem puede estar bloqueando la búsqueda entre aparatos (aislamiento de clientes / red de invitados)."
                else "Contestaron ${todos.size} aparato(s) de tu red." + (if (roku.isEmpty()) " Ninguno se presentó como Roku." else " ${roku.size} es Roku."))
            publicar("Tocando la puerta de cada dirección de tu red…")
            val puertas = Roku.puertasAbiertas()
            val bases = (roku.map { it.trimEnd('/').let { u -> Regex("^(http://[^/]+)").find(u)?.groupValues?.get(1) ?: u } } +
                puertas.map { "http://$it:8060" }).distinct()
            pasos += Paso("Puerta de las Roku (8060)", puertas.isNotEmpty(),
                if (puertas.isEmpty()) "Ningún aparato de tu red tiene abierta la puerta de las Roku. La tele está apagada/en reposo profundo, en otro Wi-Fi, o el módem separa los aparatos."
                else "Abierta en: " + puertas.joinToString(", "))
            val revisiones = ArrayList<Roku.Revision>()
            for (b in bases) {
                publicar("Revisando la Roku en ${b.removePrefix("http://")}…")
                val r = Roku.revisar(b); revisiones += r
                val nom = r.nombre ?: "Roku en ${b.removePrefix("http://")}"
                when {
                    r.codigoInfo == 200 -> pasos += Paso(nom, true, listOfNotNull(r.modelo, r.version?.let { "sistema $it" }, r.modoControl?.let { "control por apps: $it" }).joinToString(" · ").ifBlank { "Contesta bien" })
                    r.codigoInfo == 403 -> pasos += Paso(nom, false, "La tele CONTESTA pero BLOQUEA a las apps (403). En la tele: Configuración → Sistema → Configuración avanzada del sistema → Control por aplicaciones móviles → Activado.")
                    else -> pasos += Paso(nom, false, "La tele no contestó bien (${r.codigoInfo}).")
                }
                if (r.tienePlayOnRoku == false) pasos += Paso("Play on Roku", false, "A esta tele le falta «Play on Roku», el canal que recibe la música. Toca «Instalar Play on Roku».")
                if (r.codigoReproductor == 403 && r.codigoInfo == 200) pasos += Paso("Ver dónde va la canción", false, "La tele no deja preguntar dónde va la canción (modo limitado). La música sí suena; para controlarla al 100 % pon «Control por aplicaciones móviles» en Activado.")
            }
            val conclusion = when {
                vpn -> "Apaga la VPN y vuelve a revisar."
                bases.isEmpty() && todos.isEmpty() -> "Tu celular no ve a NINGÚN aparato: casi seguro el módem separa los aparatos (red de invitados o aislamiento). Conecta el celular a la red principal, no a la de invitados."
                bases.isEmpty() -> "Tu celular ve otros aparatos, pero ninguna Roku. Prende la tele con el control (que no esté en reposo) y revisa que esté en este mismo Wi-Fi: en la tele, Configuración → Red → Acerca de."
                revisiones.any { it.codigoInfo == 403 } -> "Encontré tu Roku pero bloquea a las apps. Cambia «Control por aplicaciones móviles» a Activado y toca «Probar sonido en la tele»."
                revisiones.any { it.tienePlayOnRoku == false } -> "Encontré tu Roku pero le falta «Play on Roku». Toca «Instalar Play on Roku»."
                else -> "Tu Roku se ve bien. Toca «Probar sonido en la tele» para confirmar que suena."
            }
            // las Roku que se encontraron quedan en la lista para escogerlas
            revisiones.filter { it.codigoInfo in 200..499 }.forEach { r ->
                if (rokus.values.none { it.base == r.base }) rokus[r.base] = Roku.Tele(r.base, r.nombre ?: "Tele Roku (${r.base.removePrefix("http://").substringBefore(':')})", r.modelo ?: "Roku", r.base)
            }
            withContext(Dispatchers.Main) { juntar() }
            _diagnostico.value = Diagnostico(pasos.toList(), false, "", revisiones, conclusion)
        }
    }

    /** Suena un «ding» corto en la Roku para comprobar que sí llega el sonido. */
    fun probarSonidoRoku(base: String) {
        alcance.launch(Dispatchers.IO) {
            val t = rokus[base] ?: Roku.Tele(base, "Tele Roku", "Roku", base)
            val f = archivoDing(app)
            val url = ServidorLocal.publicar("prueba.wav", ServidorLocal.Entrada("audio/wav", ServidorLocal.deArchivo(f)))
            val cod = if (url == null) -2 else Roku.tocarCodigo(t, url, "audio/wav", "Prueba de Cocoteando", "Cocoteando ATM", null)
            _aviso.value = if (cod in 200..299) "Listo: la tele aceptó la prueba. Debe sonar un «ding» en unos segundos. Si suena, ya puedes mandar tu música."
            else mensajeRoku(cod, "la prueba")
        }
    }

    fun instalarPlayOnRoku(base: String) {
        alcance.launch(Dispatchers.IO) {
            val t = rokus[base] ?: Roku.Tele(base, "Tele Roku", "Roku", base)
            val cod = Roku.instalarPlayOnRoku(t)
            _aviso.value = if (cod in 200..299) "Mira la tele: se abrió la tienda en «Play on Roku». Dale «Agregar canal» con el control y vuelve a probar."
            else mensajeRoku(cod, "la instalación")
        }
    }

    fun diagnosticoVisto() { if (!_diagnostico.value.andando) _diagnostico.value = Diagnostico() }

    private fun archivoDing(ctx: Context): java.io.File {
        val f = java.io.File(ctx.cacheDir, "prueba_ding.wav")
        if (f.exists() && f.length() > 1000) return f
        val tasa = 44100; val n = tasa * 3
        val d = java.nio.ByteBuffer.allocate(44 + n * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        d.put("RIFF".toByteArray()).putInt(36 + n * 4).put("WAVE".toByteArray()).put("fmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(2).putInt(tasa).putInt(tasa * 4).putShort(4).putShort(16).put("data".toByteArray()).putInt(n * 4)
        for (i in 0 until n) {
            val t = i.toDouble() / tasa
            // dos campanitas (como el «ding-dong» de una tienda)
            var v = 0.0
            for ((ini, fr) in listOf(.3 to 1318.5, 1.0 to 1046.5)) if (t >= ini) { val x = t - ini; v += Math.exp(-x * 3.2) * (Math.sin(2 * Math.PI * fr * x) + .3 * Math.sin(4 * Math.PI * fr * x)) }
            val s = (v * 9000).toInt().coerceIn(-32767, 32767).toShort()
            d.putShort(s); d.putShort(s)
        }
        f.writeBytes(d.array())
        return f
    }

    // ───────────────────────── fiesta en toda la casa ─────────────────────────

    /** Arma la fiesta con los aparatos escogidos y empieza en la primera canción. */
    fun empezarFiesta(ctx: Context, escogidos: List<Aparato>, lista: List<Pista>, posMs: Long) {
        app = ctx.applicationContext
        if (lista.isEmpty() || escogidos.isEmpty()) return
        if (ServidorLocal.miIp() == null) { _aviso.value = "Conéctate a tu Wi-Fi para hacer la fiesta."; return }
        if (activa) desconectar(avisar = false)
        val miembros = escogidos.mapNotNull { a ->
            when (a.tipo) {
                Tipo.GOOGLE -> direcciones[a.id]?.let { (h, pto) -> Fiesta.MiembroGoogle(a.id, a.nombre, a.emoji, h, pto) }
                Tipo.TELE -> teles[a.id.removePrefix("t:")]?.let { Fiesta.MiembroDlna(it) }
                Tipo.ROKU -> rokus[a.id.removePrefix("r:")]?.let { Fiesta.MiembroRoku(it) }
                Tipo.FIESTA -> null
            }
        }
        if (miembros.isEmpty()) { _aviso.value = "No encontré esos aparatos. Vuelve a buscar."; return }
        pistas = lista; indice = 0; posInicial = posMs; urls.clear()
        val fiesta = Aparato("fiesta", "Fiesta: ${miembros.size} aparatos", miembros.joinToString(" · ") { it.nombre }, Tipo.FIESTA, true)
        _estado.value = Estado(aparato = fiesta, conectando = true, cancionId = lista[0].cancion.id, volumen = -1f)
        Fiesta.alAvisar = { t -> _aviso.value = t }
        Fiesta.alTerminarCancion = {
            alcance.launch {
                if (prueba != null) tocarAplausos()
                else if (indice + 1 < pistas.size) tocarFiesta(indice + 1, 0)
                else _estado.value = _estado.value.copy(sonando = false)
            }
        }
        ServicioTele.iniciar(app)
        alcance.launch {
            val n = withContext(Dispatchers.IO) { Fiesta.empezar(app, miembros) }
            if (n == 0) { cortado("Ningún aparato contestó. Revisa que estén prendidos y en tu mismo Wi-Fi."); return@launch }
            if (n < miembros.size) _estado.value = _estado.value.copy(aparato = fiesta.copy(nombre = "Fiesta: $n aparatos"))
            tocarFiesta(0, posInicial)
            trabajoReloj?.cancel()
            trabajoReloj = alcance.launch {
                while (isActive && _estado.value.aparato?.tipo == Tipo.FIESTA) {
                    _estado.value = _estado.value.copy(
                        sonando = Fiesta.estaSonando(), posicionMs = Fiesta.posicion(),
                        medidoEn = SystemClock.elapsedRealtime(),
                        conectando = _estado.value.conectando && !Fiesta.estaSonando(),
                    )
                    delay(250)
                }
            }
        }
    }

    private fun tocarFiesta(i: Int, posMs: Long) {
        val p = pistas.getOrNull(i) ?: return
        indice = i
        _estado.value = _estado.value.copy(cancionId = p.cancion.id, posicionMs = posMs, duracionMs = p.cancion.duracionMs, conectando = true, medidoEn = SystemClock.elapsedRealtime())
        alCambiarCancion?.invoke(p.cancion.id)
        alcance.launch(Dispatchers.IO) {
            val url = urlDe(p)
            if (url == null) { _aviso.value = "No pude preparar «${p.cancion.titulo}»."; return@launch }
            Fiesta.cancion({ url }, mimeDe(p), p.cancion.titulo, p.cancion.artista, portadaDe(p.cancion), p.cancion.duracionMs, posMs)
            _estado.value = _estado.value.copy(conectando = false)
        }
    }

    // ── prueba de aplausos: para empatar las bocinas de oído ──
    private var prueba: Pair<Int, Long>? = null
    private var urlAplausos: String? = null

    fun pruebaAplausos(si: Boolean) {
        if (_estado.value.aparato?.tipo != Tipo.FIESTA) return
        if (si && prueba == null) {
            prueba = indice to posicionAhora()
            Fiesta.marcarPrueba(true)
            alcance.launch { tocarAplausos() }
        } else if (!si && prueba != null) {
            val (i, pos) = prueba!!
            prueba = null
            Fiesta.marcarPrueba(false)
            tocarFiesta(i, pos)
        }
    }

    private suspend fun tocarAplausos() = withContext(Dispatchers.IO) {
        val f = Fiesta.archivoAplausos(app)
        val url = urlAplausos ?: ServidorLocal.publicar("aplausos.wav", ServidorLocal.Entrada("audio/wav", ServidorLocal.deArchivo(f)))?.also { urlAplausos = it } ?: return@withContext
        Fiesta.cancion({ url }, "audio/wav", "Prueba de aplausos", "Cocoteando ATM", null, 40_000, 0)
    }

    // ── calibrar con el micrófono: mide cuánto tarda cada bocina y pone su ajuste fino solo ──
    private var urlGolpes: String? = null
    private val _calibracion = MutableStateFlow<List<Fiesta.Calibracion>?>(null)
    /** Lo que salió de la última calibración (para enseñarlo en pantalla). */
    val calibracion: StateFlow<List<Fiesta.Calibracion>?> = _calibracion.asStateFlow()
    fun calibracionVista() { _calibracion.value = null }

    fun calibrarFiesta() {
        if (_estado.value.aparato?.tipo != Tipo.FIESTA || Fiesta.estado.value.calibrando != null) return
        val volver = indice to posicionAhora()
        if (prueba != null) { prueba = null; Fiesta.marcarPrueba(false) }
        _estado.value = _estado.value.copy(sonando = false)
        alcance.launch(Dispatchers.IO) {
            val f = Microfono.archivoGolpes(app.cacheDir)
            val url = urlGolpes ?: ServidorLocal.publicar("calibrar.wav", ServidorLocal.Entrada("audio/wav", ServidorLocal.deArchivo(f)))?.also { urlGolpes = it }
            if (url == null) { _aviso.value = "No pude preparar los golpes para calibrar."; return@launch }
            val r = runCatching { Fiesta.calibrar(app) { url } }.getOrDefault(emptyList())
            _calibracion.value = r
            // la música sigue donde iba, ya con los ajustes nuevos
            withContext(Dispatchers.Main) { if (_estado.value.aparato?.tipo == Tipo.FIESTA) tocarFiesta(volver.first, volver.second) }
        }
    }

    private var volFiesta: Map<String, Float>? = null
    private var ultimoFiesta = 0L

    private fun atenuarFiesta(f: Float) {
        val x = f.coerceIn(0f, 1f)
        if (x >= 1f) {
            volFiesta?.let { base -> Fiesta.volumenTodos(1f, base); base.forEach { (id, v) -> Fiesta.volumen(id, v) } }
            volFiesta = null; return
        }
        val base = volFiesta ?: Fiesta.volumenes().also { volFiesta = it }
        val ahora = SystemClock.elapsedRealtime()
        if (ahora - ultimoFiesta < 400 && x > 0f) return
        ultimoFiesta = ahora
        Fiesta.volumenTodos(x, base)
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
            Tipo.ROKU -> roku?.let { t ->
                _estado.value = e.copy(sonando = !e.sonando, posicionMs = posicionAhora(), medidoEn = SystemClock.elapsedRealtime())
                ordenPropiaHasta = SystemClock.elapsedRealtime() + 2500
                alcance.launch(Dispatchers.IO) {
                    val cod = Roku.teclaCodigo(t, "Play")
                    if (cod !in 200..299) {
                        // la tele no dejó: se regresa como estaba y se dice por qué
                        _estado.value = _estado.value.copy(sonando = e.sonando, posicionMs = posicionAhora(), medidoEn = SystemClock.elapsedRealtime())
                        _aviso.value = if (cod == 403) "Tu Roku no deja pausar desde apps. En la tele: Configuración → Sistema → Configuración avanzada del sistema → Control por aplicaciones móviles → Activado. Mientras, usa el control de la tele."
                        else mensajeRoku(cod, "la pausa")
                    }
                }
            }
            Tipo.FIESTA -> alcance.launch { if (Fiesta.estaSonando()) Fiesta.pausar() else Fiesta.seguir() }
            null -> {}
        }
    }

    fun pausar() { if (_estado.value.sonando) playPausa() }

    @Suppress("DEPRECATION")
    fun siguiente() {
        when (_estado.value.aparato?.tipo) {
            Tipo.GOOGLE -> sesion?.remoteMediaClient?.queueNext(null)
            Tipo.TELE -> if (indice + 1 < pistas.size) tocarTele(indice + 1, 0)
            Tipo.ROKU -> if (indice + 1 < pistas.size) tocarRoku(indice + 1)
            Tipo.FIESTA -> if (indice + 1 < pistas.size) tocarFiesta(indice + 1, 0)
            null -> {}
        }
    }

    @Suppress("DEPRECATION")
    fun anterior() {
        if (posicionAhora() > 3000) { irA(0); return }
        when (_estado.value.aparato?.tipo) {
            Tipo.GOOGLE -> sesion?.remoteMediaClient?.queuePrev(null)
            Tipo.TELE -> tocarTele((indice - 1).coerceAtLeast(0), 0)
            Tipo.ROKU -> tocarRoku((indice - 1).coerceAtLeast(0))
            Tipo.FIESTA -> tocarFiesta((indice - 1).coerceAtLeast(0), 0)
            null -> {}
        }
    }

    fun irA(ms: Long) {
        val e = _estado.value
        if (e.aparato?.tipo == Tipo.ROKU) {
            // la Roku no deja brincar a un segundo exacto: solo volver a empezar la canción
            if (ms < 1500) tocarRoku(indice) else _aviso.value = "En las teles Roku no se puede adelantar a un segundo exacto; sí puedes cambiar de canción."
            return
        }
        if (e.aparato?.tipo == Tipo.FIESTA) {
            alcance.launch { if (!Fiesta.irA(ms)) _aviso.value = "Con una tele Roku en la fiesta no se puede adelantar a un segundo exacto; sí puedes cambiar de canción." }
            return
        }
        _estado.value = e.copy(posicionMs = ms, medidoEn = SystemClock.elapsedRealtime())
        when (e.aparato?.tipo) {
            Tipo.GOOGLE -> sesion?.remoteMediaClient?.seek(MediaSeekOptions.Builder().setPosition(ms).build())
            Tipo.TELE -> tele?.let { t -> alcance.launch(Dispatchers.IO) { runCatching { Dlna.irA(t, ms) } } }
            else -> {}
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
            Tipo.ROKU -> tocarRoku(i)
            Tipo.FIESTA -> tocarFiesta(i, 0)
            null -> {}
        }
    }

    /** Volumen que tú escoges (0 a 1). */
    fun ponerVolumen(v: Float) {
        val x = v.coerceIn(0f, 1f)
        if (atenuacion < 1f) { volUsuario = x; enviarVolumen(x * atenuacion) } else enviarVolumen(x)
    }

    private fun enviarVolumen(x: Float) {
        _estado.value = _estado.value.copy(volumen = x)
        when (_estado.value.aparato?.tipo) {
            Tipo.GOOGLE -> runCatching { sesion?.volume = x.toDouble() }
            Tipo.TELE -> tele?.let { t -> alcance.launch(Dispatchers.IO) { runCatching { Dlna.ponerVolumen(t, (x * 100).toInt()) } } }
            else -> {}
        }
    }

    fun subirVolumen(paso: Float) {
        if (_estado.value.aparato?.tipo == Tipo.FIESTA) {
            Fiesta.volumenes().forEach { (id, v) -> Fiesta.volumen(id, v + paso) }
            return
        }
        if (_estado.value.aparato?.tipo == Tipo.ROKU) {
            roku?.let { t ->
                alcance.launch(Dispatchers.IO) {
                    repeat(2) {
                        val cod = Roku.teclaCodigo(t, if (paso > 0) "VolumeUp" else "VolumeDown")
                        if (cod == 403) { _aviso.value = "Tu Roku no deja cambiar el volumen desde apps (Control por aplicaciones móviles → Activado). Usa el control de la tele."; return@launch }
                    }
                }
            }
            return
        }
        val v = (if (atenuacion < 1f && volUsuario >= 0f) volUsuario else _estado.value.volumen).takeIf { it >= 0f } ?: .5f
        ponerVolumen(v + paso)
    }

    // ───────── temporizador para dormir: el volumen del aparato baja poco a poco ─────────
    private var volUsuario = -1f
    private var atenuacion = 1f
    private var ultimoEnvioVol = -1_000_000L

    /**
     * Baja (o regresa) el volumen del aparato: [f] = 1 es tu volumen normal, 0 es silencio.
     * Se manda cuando el cambio se nota y como mucho 2–3 veces por segundo (para no saturar al aparato).
     * Las teles Roku no dejan poner un volumen exacto: ahí solo se pausa al final.
     */
    fun atenuar(f: Float) {
        if (!activa || _estado.value.aparato?.tipo == Tipo.ROKU) return
        if (_estado.value.aparato?.tipo == Tipo.FIESTA) { atenuarFiesta(f); return }
        val x = f.coerceIn(0f, 1f)
        if (x >= 1f) {
            if (atenuacion < 1f) { val base = volUsuario; atenuacion = 1f; volUsuario = -1f; if (base >= 0f) enviarVolumen(base) }
            return
        }
        if (volUsuario < 0f) volUsuario = _estado.value.volumen.takeIf { it >= 0f } ?: return
        val ahora = SystemClock.elapsedRealtime()
        if (kotlin.math.abs(x - atenuacion) < .01f || (ahora - ultimoEnvioVol < 350 && x > 0f)) return
        atenuacion = x; ultimoEnvioVol = ahora
        enviarVolumen(volUsuario * x)
    }

    // ───────────────────────── solo para las fotos de prueba ─────────────────────────
    internal fun demo(aparatos: List<Aparato>, estado: Estado, buscando: Boolean = false) {
        _aparatos.value = aparatos; _estado.value = estado; _buscando.value = buscando
        volUsuario = -1f; atenuacion = 1f; ultimoEnvioVol = -1_000_000L
    }
}

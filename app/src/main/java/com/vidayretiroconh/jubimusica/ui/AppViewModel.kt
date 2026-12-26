package com.vidayretiroconh.jubimusica.ui

import com.vidayretiroconh.jubimusica.data.AdnActual
import com.vidayretiroconh.jubimusica.data.AdnCancion
import com.vidayretiroconh.jubimusica.data.ServicioAdn

import kotlinx.coroutines.sync.withLock
import com.vidayretiroconh.jubimusica.data.plural
import com.vidayretiroconh.jubimusica.data.Mezcla
import com.vidayretiroconh.jubimusica.data.Genero
import com.vidayretiroconh.jubimusica.data.Organizador
import kotlin.math.pow
import android.app.Application
import android.net.Uri
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.vidayretiroconh.jubimusica.JubiApp
import com.vidayretiroconh.jubimusica.data.Ajustes
import com.vidayretiroconh.jubimusica.data.OrdenCanciones
import com.vidayretiroconh.jubimusica.data.nombreOrden
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.data.Carpeta
import com.vidayretiroconh.jubimusica.data.EstadoBiblioteca
import com.vidayretiroconh.jubimusica.data.EstadoLetra
import com.vidayretiroconh.jubimusica.data.Letra
import com.vidayretiroconh.jubimusica.data.Lrc
import com.vidayretiroconh.jubimusica.data.ResultadoLetra
import com.vidayretiroconh.jubimusica.playback.Reproductor
import com.vidayretiroconh.jubimusica.playback.Transmision
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import com.vidayretiroconh.jubimusica.data.RecortarVideo
import com.vidayretiroconh.jubimusica.data.Traductor
import com.vidayretiroconh.jubimusica.data.SeparadorVoz
import com.vidayretiroconh.jubimusica.data.AfinadorLetra
import com.vidayretiroconh.jubimusica.data.BuscadorLetras
import com.vidayretiroconh.jubimusica.data.Conexion
import com.vidayretiroconh.jubimusica.data.AlTerminar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Pantallas de la app (navegación sencilla con "regresar"). */
sealed class Pantalla {
    data object Bienvenida : Pantalla()
    data object Inicio : Pantalla()
    data class VerCarpeta(val id: String) : Pantalla()
    data object Reproduciendo : Pantalla()
    data class Sincronizar(val cancionId: String) : Pantalla()
    data object Ajustes : Pantalla()
    data object Novedades : Pantalla()
    data object Resumen : Pantalla()
    data object Buscar : Pantalla()
    data object Ambiente : Pantalla()
    data object Fiesta : Pantalla()
    /** Acomodar la portada de una carpeta (foto o video nuevos, o la que ya tiene). */
    data class EditarPortada(val carpetaId: String, val uri: String, val esVideo: Boolean) : Pantalla()
}

/** Carpetas automáticas (no se pueden borrar). */
object Especial {
    /** Lo que todavía no está en ninguna carpeta tuya (ahí llega todo lo nuevo). */
    const val ACOMODAR = "@acomodar"
    const val SIN_GENERO = "@sin_genero"
    const val ARTISTA = "@art:"
    const val GENERO = "@gen:"
    const val MEZCLA = "@mix:"
    const val PROPIA = "@mia:"

    /** Carpetas que Jubi arma sola pero que tú puedes ajustar a mano (agregar y quitar). */
    fun ajustable(id: String) = id.startsWith(ARTISTA) || id.startsWith(GENERO) || id.startsWith(MEZCLA) || id.startsWith(PROPIA)
    const val TODAS = "@todas"
    const val FAVORITAS = "@favoritas"
    const val MAS = "@mas"
    const val RECIENTES = "@recientes"
    const val VIDEOS = "@videos"
    /** Se llena sola con cada canción que ya convertiste en karaoke. */
    const val KARAOKE = "@karaoke"
}

data class EstadoReproduccion(
    val cancion: Cancion? = null,
    val sonando: Boolean = false,
    val posicionMs: Long = 0,
    val duracionMs: Long = 0,
    val aleatorio: Boolean = false,
    val repetir: Int = Player.REPEAT_MODE_OFF,
    val hayAnterior: Boolean = false,
    val haySiguiente: Boolean = false,
    val cargando: Boolean = false,
)

/** Una canción en la cola, con su lugar real en la lista del reproductor. */
/** Lo que está haciendo el karaoke: qué canción prepara, en qué etapa y cuánto lleva. */
data class EstadoKaraoke(val preparando: String? = null, val etapa: String = "", val avance: Float = 0f, val pendientes: Int = 0, val inicio: Long = 0L) {
    /** Cuánto falta (segundos), calculado con lo que lleva. null = todavía no se sabe. */
    fun faltaSeg(): Long? {
        if (preparando == null || avance < .03f || inicio == 0L) return null
        val lleva = android.os.SystemClock.elapsedRealtime() - inicio
        return ((lleva * (1 - avance) / avance) / 1000).toLong().coerceAtLeast(1)
    }
}

data class EntradaCola(val indice: Int, val cancion: Cancion)

/** Resultado de buscar: por título/artista o por un pedazo de la letra (con el momento exacto). */
data class Coincidencia(val cancion: Cancion, val linea: String?, val ms: Long)

data class ProgresoImportacion(val hecho: Int, val total: Int, val nombre: String, val fase: String)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val jubi = app as JubiApp
    private val biblio = jubi.biblioteca
    private val prefs = jubi.prefs

    val ajustes: StateFlow<Ajustes> = prefs.ajustes
    val biblioteca: StateFlow<EstadoBiblioteca> = biblio.estado

    val pila = mutableStateListOf<Pantalla>()

    private val _repro = MutableStateFlow(EstadoReproduccion())
    val repro: StateFlow<EstadoReproduccion> = _repro.asStateFlow()

    private val _letra = MutableStateFlow<Letra?>(null)
    val letra: StateFlow<Letra?> = _letra.asStateFlow()

    // ── Traducción de la letra ──
    private val _traduccion = MutableStateFlow<List<String>?>(null)
    /** La letra traducida, línea por línea (misma cantidad de líneas que la original). */
    val traduccion: StateFlow<List<String>?> = _traduccion.asStateFlow()
    private val _idiomaLetra = MutableStateFlow<String?>(null)
    val idiomaLetra: StateFlow<String?> = _idiomaLetra.asStateFlow()
    private val _traduciendo = MutableStateFlow(false)
    val traduciendo: StateFlow<Boolean> = _traduciendo.asStateFlow()

    private val _buscandoLetra = MutableStateFlow(false)
    val buscandoLetra: StateFlow<Boolean> = _buscandoLetra.asStateFlow()

    private val _mensaje = MutableStateFlow<String?>(null)
    val mensaje: StateFlow<String?> = _mensaje.asStateFlow()

    private val _importando = MutableStateFlow<ProgresoImportacion?>(null)
    // (acomodo inteligente: se declara antes del init porque se carga al arrancar)
    private val _org = MutableStateFlow(Organizador.Memoria())
    val organizacion: StateFlow<Organizador.Memoria> = _org.asStateFlow()
    private val candadoOrg = kotlinx.coroutines.sync.Mutex()
    private val _organizando = MutableStateFlow(false)
    val organizando: StateFlow<Boolean> = _organizando.asStateFlow()
    val importando: StateFlow<ProgresoImportacion?> = _importando.asStateFlow()

    private val _dormirEn = MutableStateFlow<Long?>(null) // hora (ms) en que se apaga
    val dormirEn: StateFlow<Long?> = _dormirEn.asStateFlow()
    private var trabajoDormir: Job? = null
    private var trabajoAdn: Job? = null
    @Volatile private var volTimer = 1f // se declara antes del init: el mezclador de volumen lo usa desde el arranque

    private val player get() = Reproductor.obtener(getApplication())

    // ── Karaoke (se declara antes del init: el oyente del reproductor lo usa) ──
    private val _karaokeEncendido = MutableStateFlow(false)
    val karaokeEncendido: StateFlow<Boolean> = _karaokeEncendido.asStateFlow()
    // la fila del karaoke vive fuera de la pantalla (sigue aunque cierres la app)
    private val _karaoke = com.vidayretiroconh.jubimusica.data.ColaKaraoke.estado
    val karaoke: StateFlow<EstadoKaraoke> = _karaoke.asStateFlow()
    private val _karaokeListos = MutableStateFlow<Set<String>>(emptySet())
    /** Canciones que ya tienen su karaoke preparado. */
    val karaokeListos: StateFlow<Set<String>> = _karaokeListos.asStateFlow()
    private var idEnKaraoke: String? = null

    // (se declara antes del init: refrescar() la usa desde el arranque)
    private val _cola = MutableStateFlow<List<EntradaCola>>(emptyList())
    /** Lo que sigue después de la canción actual (en el orden real, también en aleatorio). */
    val cola: StateFlow<List<EntradaCola>> = _cola.asStateFlow()

    /** Velocidad de reproducción (0.1× a 4×). Vuelve a 1× cada vez que se abre la app. */
    private val _velocidad = MutableStateFlow(1f)
    val velocidad: StateFlow<Float> = _velocidad.asStateFlow()
    fun cambiarVelocidad(v: Float) {
        _velocidad.value = (Math.round(v * 100f) / 100f).coerceIn(.1f, 4f)
        aplicarVelocidad()
    }
    fun cambiarTono(natural: Boolean) {
        prefs.cambiar { it.copy(tonoNatural = natural) }
        aplicarVelocidad()
    }
    private fun aplicarVelocidad() {
        if (demoActivo) return
        val v = _velocidad.value
        player.playbackParameters = androidx.media3.common.PlaybackParameters(v, if (prefs.ajustes.value.tonoNatural) 1f else v)
    }

    /** Solo para las fotos automáticas de revisión. */
    private var demoLetra: Letra? = null
    private var demoActivo = false
    fun demo(
        canciones: List<Cancion>, carpetas: List<Carpeta>, actual: Cancion?, letra: Letra?, posMs: Long, sonando: Boolean,
        especiales: Map<String, Carpeta> = emptyMap(),
        traduccion: List<String>? = null, idioma: String? = null,
    ) {
        demoActivo = true
        _karaokeListos.value = setOf("1")
        _cola.value = canciones.filter { it.id != actual?.id }.take(4).mapIndexed { i, c -> EntradaCola(i + 1, c) }
        _traduccion.value = traduccion
        _idiomaLetra.value = idioma
        biblio.demo(canciones, carpetas, especiales)
        demoLetra = letra
        _letra.value = letra
        _repro.value = EstadoReproduccion(
            cancion = actual, sonando = sonando, posicionMs = posMs,
            duracionMs = actual?.duracionMs ?: 0, haySiguiente = true, hayAnterior = true,
        )
    }

    /** Tiempo escuchado aún no guardado (se declara antes del init: el reloj lo usa desde el arranque). */
    private val pendienteTiempo = mutableMapOf<String, Long>()

    /**
     * Red de seguridad: si algo falla en segundo plano (un archivo que ya no existe, un permiso que se perdió…),
     * la app NO se cierra: avisa con calma y sigue funcionando.
     */
    private val _seguir = MutableStateFlow<com.vidayretiroconh.jubimusica.playback.Recuerdo.Ultima?>(null)
    private val seguro = kotlinx.coroutines.CoroutineExceptionHandler { _, e ->
        android.util.Log.w("Jubi", "Falla atrapada", e)
        _mensaje.value = "Algo no salió como esperaba. Inténtalo otra vez."
    }
    private var idSonando: String? = null
    private val oyente = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            refrescar()
            if (!demoActivo && events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_POSITION_DISCONTINUITY))
                com.vidayretiroconh.jubimusica.playback.Recuerdo.guardar(getApplication(), player, ya = !player.isPlaying || events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION))
            if (player.isPlaying) _seguir.value = null
        }
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId ?: return
            if (Transmision.activa && !espejo && reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) Transmision.saltarA(id)
            val antes = idSonando
            idSonando = id
            // al cambiar a la versión karaoke (o regresar) es la misma canción: no cuenta como «otra escucha»
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED && id == antes) return
            viewModelScope.launch(seguro) { biblio.sumarEscucha(id) }
            if (_karaokeEncendido.value) viewModelScope.launch(seguro) { aplicarKaraoke() }
        }
    }

    init {
        // la única puerta a internet sabe siempre lo que elegiste (Nunca / Solo Wi-Fi / Wi-Fi y datos)
        com.vidayretiroconh.jubimusica.data.Red.app = getApplication<Application>()
        com.vidayretiroconh.jubimusica.data.Red.politica = prefs.ajustes.value.conexion
        viewModelScope.launch(seguro) { prefs.ajustes.collect { com.vidayretiroconh.jubimusica.data.Red.politica = it.conexion } }
        pila += if (prefs.ajustes.value.bienvenidaHecha && prefs.ajustes.value.raiz != null) Pantalla.Inicio else Pantalla.Bienvenida
        viewModelScope.launch(Dispatchers.IO + seguro) { _org.value = Organizador.leer(getApplication()) }
        if (prefs.ajustes.value.raiz != null) huellasEnSegundoPlano()
        viewModelScope.launch(seguro) { biblio.cargar() }
        player.addListener(oyente)
        // sigue donde te quedaste (la canción y el segundo exacto), en pausa, con su tarjeta «Seguir escuchando»
        if (com.vidayretiroconh.jubimusica.playback.Recuerdo.restaurar(getApplication(), player))
            _seguir.value = com.vidayretiroconh.jubimusica.playback.Recuerdo.ultima(getApplication())
        conectarTransmision()
        refrescar()
        mezclarVolumen()
        refrescarKaraokeListos()
        // Reloj de la posición (para que la letra avance) y medidor del tiempo escuchado
        viewModelScope.launch(seguro) {
            var ultimo = android.os.SystemClock.elapsedRealtime()
            var ultimoGuardado = ultimo
            while (isActive) {
                val ahora = android.os.SystemClock.elapsedRealtime()
                val p = player
                if (Transmision.activa) {
                    val t = Transmision.estado.value
                    _repro.value = _repro.value.copy(
                        sonando = t.sonando, posicionMs = Transmision.posicionAhora(),
                        duracionMs = t.duracionMs.takeIf { it > 0 } ?: _repro.value.duracionMs,
                        cargando = t.conectando,
                    )
                } else if (p.isPlaying) {
                    _repro.value = _repro.value.copy(
                        posicionMs = p.currentPosition,
                        duracionMs = p.duration.takeIf { it > 0 } ?: _repro.value.duracionMs,
                    )
                    // se cuenta el tiempo real (si escuchas al doble de velocidad, cuenta el tiempo de tu vida)
                    p.currentMediaItem?.mediaId?.let { id ->
                        pendienteTiempo[id] = (pendienteTiempo[id] ?: 0L) + (ahora - ultimo).coerceIn(0, 2000)
                    }
                }
                ultimo = ahora
                if (ahora - ultimoGuardado > 20_000 || (!p.isPlaying && pendienteTiempo.isNotEmpty())) {
                    ultimoGuardado = ahora
                    guardarTiempo()
                }
                delay(120)
            }
        }
        // la fila del karaoke: cada canción que termina (aunque haya sido con la app cerrada) y retomar si quedó pendiente
        viewModelScope.launch(seguro) { com.vidayretiroconh.jubimusica.data.ColaKaraoke.terminadas.collect { (id, err) -> alTerminarKaraoke(id, err) } }
        if (!demoActivo) runCatching { com.vidayretiroconh.jubimusica.data.ColaKaraoke.arrancar(getApplication()) }
        // El ADN de la canción que suena (para que los efectos la vivan): se lee del disco o se estudia ahorita mismo
        AdnActual.posicion = { runCatching { posicionAhora() }.getOrDefault(-1L) }
        viewModelScope.launch(seguro) {
            _repro.map { it.cancion?.id }.distinctUntilChanged().collect { id ->
                trabajoAdn?.cancel()
                AdnActual.id = id; AdnActual.adn = null
                if (id == null || demoActivo) return@collect
                trabajoAdn = viewModelScope.launch(Dispatchers.IO + seguro) {
                    val c = biblio.estado.value.canciones.firstOrNull { it.id == id } ?: return@launch
                    val adn = ServicioAdn.leer(getApplication(), id) ?: ServicioAdn.basico(getApplication(), c)
                    if (AdnActual.id == id) AdnActual.adn = adn
                }
            }
        }
        // Fiesta Cocoteando: la pantalla le presta la portada, la letra y la traducción que ya tiene
        com.vidayretiroconh.jubimusica.fiesta.Fiesta.portadaDe = { id -> portadaChica(id) }
        com.vidayretiroconh.jubimusica.fiesta.Fiesta.extraDe = { id ->
            if (_repro.value.cancion?.id == id && !demoActivo)
                com.vidayretiroconh.jubimusica.fiesta.Fiesta.Extra(_letra.value, _traduccion.value, _karaokeEncendido.value && id in _karaokeListos.value)
            else null
        }
        viewModelScope.launch(seguro) { com.vidayretiroconh.jubimusica.fiesta.Fiesta.avisos.collect { aviso(it) } }
        // Cargar la letra cada vez que cambia la canción o su letra
        viewModelScope.launch(seguro) {
            combine(_repro.map { it.cancion?.id }.distinctUntilChanged(), biblio.estado) { id, e ->
                e.canciones.firstOrNull { it.id == id }
            }.map { c -> c?.let { Triple(it.id, it.letraUri, it.estadoLetra) } to c }
                .distinctUntilChanged { a, b -> a.first == b.first }
                .collect { (_, c) ->
                    _letra.value = demoLetra ?: c?.let { biblio.leerLetra(it) }
                    if (!demoActivo) prepararTraduccion(c, _letra.value)
                    // Si la canción aún no tiene letra, se busca sola (si hay internet y está permitido)
                    if (c != null && c.estadoLetra == EstadoLetra.PENDIENTE && !prefs.ajustes.value.sinInternet) {
                        buscarLetra(c.id, silencioso = true)
                    }
                }
        }
    }

    // ───────────── Fiesta Cocoteando ─────────────

    /** Abre la fiesta: tus amigos ven la letra en su celular. Regresa false si no se pudo. */
    fun abrirFiesta(): Boolean {
        if (demoActivo) return false
        val ok = com.vidayretiroconh.jubimusica.fiesta.Fiesta.abrir(getApplication())
        if (ok) arrancarFiesta() else aviso("No pude abrir la fiesta. Revisa que estés en un Wi-Fi o con tu punto de acceso prendido.")
        return ok
    }

    fun terminarFiesta() {
        com.vidayretiroconh.jubimusica.fiesta.Fiesta.terminar(getApplication())
    }

    private fun arrancarFiesta() {
        com.vidayretiroconh.jubimusica.fiesta.Fiesta.arrancar(getApplication())
    }

    /** La portada de una canción, chiquita (para los celulares de la fiesta). */
    private fun portadaChica(id: String): ByteArray? {
        val c = biblio.estado.value.canciones.firstOrNull { it.id == id } ?: return null
        val u = c.portadaUri?.substringBefore('#') ?: return null
        val cr = getApplication<Application>().contentResolver
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(Uri.parse(u))?.use { android.graphics.BitmapFactory.decodeStream(it, null, o) }
        var m = 1; while (o.outWidth / (m * 2) >= 300 && o.outHeight / (m * 2) >= 300) m *= 2
        val b = cr.openInputStream(Uri.parse(u))?.use { android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = m }) } ?: return null
        val lado = minOf(b.width, b.height)
        val cuadro = android.graphics.Bitmap.createBitmap(b, (b.width - lado) / 2, (b.height - lado) / 2, lado, lado)
        val chico = android.graphics.Bitmap.createScaledBitmap(cuadro, 256, 256, true)
        return java.io.ByteArrayOutputStream().use { chico.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, it); it.toByteArray() }
    }

    // ───────────── karaoke con IA ─────────────
    fun refrescarKaraokeListos() {
        if (demoActivo) return
        viewModelScope.launch(Dispatchers.IO + seguro) {
            val ids = SeparadorVoz.carpeta(getApplication()).listFiles { f -> f.name.endsWith(".wav") }?.map { it.name.removeSuffix(".wav") }?.toSet() ?: emptySet()
            _karaokeListos.value = ids
        }
    }

    /** Prepara el karaoke de una o varias canciones, una tras otra, aunque cierres la app (con su notificación). */
    fun prepararKaraoke(ids: List<String>) {
        if (demoActivo) return
        com.vidayretiroconh.jubimusica.data.ColaKaraoke.agregar(getApplication(), ids.filter { it !in _karaokeListos.value })
    }

    /** Lo que pasa al terminar cada canción de la fila (aunque se haya preparado con la app cerrada). */
    private fun alTerminarKaraoke(id: String, error: String?) {
        val c = biblio.estado.value.canciones.firstOrNull { it.id == id }
        if (error != null) { aviso("«${c?.titulo ?: "Una canción"}»: $error"); return }
        _karaokeListos.value = _karaokeListos.value + id
        if (cancionActual()?.id == id) { _karaokeEncendido.value = true; aplicarKaraoke(); aviso("¡Karaoke listo! Mueve las barras de voz y música.") }
        // con la voz ya separada, la letra se afina sola (o porque lo pediste)
        afinarLetra(id, solo = id !in pendienteAfinar); pendienteAfinar -= id
    }

    /** Solo para las fotos de revisión. */
    fun demoKaraoke(estado: EstadoKaraoke) { _karaoke.value = estado }

    /** Rehace el karaoke con la IA nueva: mientras, sigue sonando el de antes. */
    fun rehacerKaraoke(id: String) {
        if (demoActivo) return
        val ctx = getApplication<android.app.Application>()
        // se borra el de antes y se forma en la fila (al terminar se prende solo si es la que suena)
        if (cancionActual()?.id == id && _karaokeEncendido.value) { _karaokeEncendido.value = false; aplicarKaraoke() }
        SeparadorVoz.borrar(ctx, id); _karaokeListos.value = _karaokeListos.value - id
        com.vidayretiroconh.jubimusica.data.ColaKaraoke.agregar(ctx, listOf(id))
    }

    fun cancelarKaraoke() { com.vidayretiroconh.jubimusica.data.ColaKaraoke.cancelar(getApplication()) }

    /** Desde la carpeta «Karaoke»: suena directo sin la voz para cantar (en el reproductor se le puede regresar). */
    fun cantar(lista: List<Cancion>, i: Int, aleatorio: Boolean = false) {
        tocar(lista, i, aleatorio)
        if (lista.isNotEmpty()) alternarKaraoke(true)
    }

    fun alternarKaraoke(encender: Boolean) {
        _karaokeEncendido.value = encender
        espejo = Transmision.activa
        aplicarKaraoke()
        espejo = false
        // en la tele: se vuelve a mandar con (o sin) la voz, en el mismo segundo
        if (Transmision.activa) Transmision.recargar(pistasDesdeActual().first, Transmision.posicionAhora())
    }

    fun borrarKaraoke(id: String) {
        if (idEnKaraoke == id) { _karaokeEncendido.value = false; aplicarKaraoke() }
        SeparadorVoz.borrar(getApplication(), id)
        _karaokeListos.value = _karaokeListos.value - id
    }

    fun borrarTodoKaraoke() {
        _karaokeEncendido.value = false; aplicarKaraoke()
        SeparadorVoz.borrarTodo(getApplication())
        _karaokeListos.value = emptySet()
    }

    /** Pone (o quita) la versión karaoke de la canción que suena. */
    private fun aplicarKaraoke() {
        if (demoActivo) return
        val p = player
        val id = p.currentMediaItem?.mediaId ?: return
        val c = biblio.estado.value.canciones.firstOrNull { it.id == id } ?: return
        val ctx = getApplication<Application>()
        val quiere = _karaokeEncendido.value && SeparadorVoz.listo(ctx, id)
        // la canción anterior regresa a su versión normal (así nunca se queda «sin voz» por sorpresa)
        idEnKaraoke?.takeIf { it != id || !quiere }?.let { viejo ->
            val i = (0 until p.mediaItemCount).firstOrNull { p.getMediaItemAt(it).mediaId == viejo }
            val cv = biblio.estado.value.canciones.firstOrNull { it.id == viejo }
            if (i != null && cv != null) Reproductor.cambiarKaraoke(ctx, i, cv, null)
            idEnKaraoke = null
        }
        if (quiere && idEnKaraoke != id) {
            Reproductor.cambiarKaraoke(ctx, p.currentMediaItemIndex, c, SeparadorVoz.archivo(ctx, id)); idEnKaraoke = id
        }
        refrescar()
    }

    // ───────────── cola de reproducción ─────────────

    private fun calcularCola(p: Player): List<EntradaCola> {
        val porId = biblio.estado.value.canciones.associateBy { it.id }
        val tl = p.currentTimeline
        if (tl.isEmpty) return emptyList()
        val res = mutableListOf<EntradaCola>()
        var i = p.currentMediaItemIndex
        repeat(minOf(200, p.mediaItemCount)) {
            i = tl.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, p.shuffleModeEnabled)
            if (i == androidx.media3.common.C.INDEX_UNSET) return res
            porId[p.getMediaItemAt(i).mediaId]?.let { res += EntradaCola(i, it) }
        }
        return res
    }

    fun reproducirDespues(c: Cancion) {
        val p = player
        if (p.mediaItemCount == 0) { tocar(listOf(c), 0, abrir = false); return }
        p.addMediaItem(p.currentMediaItemIndex + 1, Reproductor.item(c))
        refrescar(); aviso("«${c.titulo}» suena a continuación.")
    }

    fun agregarACola(c: Cancion) {
        val p = player
        if (p.mediaItemCount == 0) { tocar(listOf(c), 0, abrir = false); return }
        p.addMediaItem(Reproductor.item(c))
        refrescar(); aviso("«${c.titulo}» agregada a la cola.")
    }

    fun quitarDeCola(indice: Int) { runCatching { player.removeMediaItem(indice) }; refrescar() }
    fun moverEnCola(desde: Int, hacia: Int) { runCatching { player.moveMediaItem(desde, hacia) }; refrescar() }
    fun saltarA(indice: Int) {
        if (Transmision.activa) { runCatching { player.getMediaItemAt(indice).mediaId }.getOrNull()?.let(Transmision::saltarA); return }
        runCatching { player.seekTo(indice, 0) }; refrescar()
    }

    /** Empieza una canción en un momento exacto (para «buscar por letra» y las historias). */
    fun tocarDesde(c: Cancion, ms: Long, abrir: Boolean = true) {
        espejo = Transmision.activa
        Reproductor.tocar(getApplication(), listOf(c), 0)
        player.seekTo(0, ms.coerceAtLeast(0))
        if (Transmision.activa) { player.pause(); espejo = false; Transmision.recargar(pistasDesdeActual().first, ms.coerceAtLeast(0)) }
        espejo = false
        refrescar()
        if (abrir && pila.lastOrNull() != Pantalla.Reproduciendo) ir(Pantalla.Reproduciendo)
    }

    // ───────────── Tu Resumen ─────────────
    suspend fun resumen(periodo: com.vidayretiroconh.jubimusica.data.Periodo) =
        com.vidayretiroconh.jubimusica.data.CalculoResumen.calcular(periodo, biblio.estado.value.canciones, biblio.estadisticas())

    fun demoEstadisticas(o: org.json.JSONObject) { biblio.estadisticasDemo = o }

    // ───────────── buscar por título, artista o un pedazo de la letra ─────────────
    private val indiceLetras = HashMap<String, Pair<String, List<com.vidayretiroconh.jubimusica.data.LineaLetra>>>()
    private var indiceCargado = false
    private val archivoIndiceLetras get() = java.io.File(getApplication<Application>().filesDir, "indice-letras.json")

    private fun normal(s: String) = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("""\p{M}"""), "").replace(Regex("""[^\p{L}\p{N} ]"""), " ").replace(Regex(" +"), " ").trim()

    private suspend fun asegurarIndice() = withContext(Dispatchers.IO) {
        if (!indiceCargado) {
            runCatching {
                val o = org.json.JSONObject(archivoIndiceLetras.readText())
                for (id in o.keys()) {
                    val e = o.getJSONObject(id); val arr = e.getJSONArray("l")
                    indiceLetras[id] = e.getString("u") to List(arr.length()) { k ->
                        val x = arr.getJSONArray(k); com.vidayretiroconh.jubimusica.data.LineaLetra(x.getLong(0), x.getString(1))
                    }
                }
            }
            indiceCargado = true
        }
        var cambio = false
        for (c in biblio.estado.value.canciones) {
            val u = c.letraUri ?: continue
            if (indiceLetras[c.id]?.first == u) continue
            val l = runCatching { biblio.leerLetra(c) }.getOrNull() ?: continue
            indiceLetras[c.id] = u to l.lineas.filter { it.texto.isNotBlank() }
            cambio = true
        }
        demoLetra?.let { l -> _repro.value.cancion?.let { indiceLetras[it.id] = "demo" to l.lineas } }
        if (cambio) runCatching {
            val o = org.json.JSONObject()
            indiceLetras.forEach { (id, p) ->
                o.put(id, org.json.JSONObject().put("u", p.first).put("l", org.json.JSONArray(p.second.map { org.json.JSONArray().put(it.tiempoMs).put(it.texto) })))
            }
            archivoIndiceLetras.writeText(o.toString())
        }
    }

    suspend fun buscar(texto: String): List<Coincidencia> {
        val q = normal(texto)
        if (q.length < 2) return emptyList()
        asegurarIndice()
        val canciones = biblio.estado.value.canciones
        val porNombre = canciones.filter { normal(it.titulo + " " + it.artista).contains(q) }.map { Coincidencia(it, null, 0) }
        val porLetra = canciones.mapNotNull { c ->
            val lineas = indiceLetras[c.id]?.second ?: return@mapNotNull null
            lineas.firstOrNull { normal(it.texto).contains(q) }?.let { Coincidencia(c, it.texto, it.tiempoMs) }
        }
        return (porNombre + porLetra.filter { r -> porNombre.none { it.cancion.id == r.cancion.id } || r.linea != null }).take(60)
    }

    // ───────────── traducción ─────────────
    private fun archivoTraduccion(id: String) = java.io.File(getApplication<Application>().filesDir, "traducciones/$id-es.txt")
    private var trabajoTraduccion: Job? = null

    private fun prepararTraduccion(c: Cancion?, l: Letra?) {
        trabajoTraduccion?.cancel()
        _traduccion.value = null; _idiomaLetra.value = null; _traduciendo.value = false
        if (c == null || l == null || l.lineas.isEmpty()) return
        trabajoTraduccion = viewModelScope.launch(seguro) {
            val f = archivoTraduccion(c.id)
            if (f.exists()) {
                val lineas = withContext(Dispatchers.IO) { f.readLines() }
                // primera línea del archivo: el idioma original
                if (lineas.size == l.lineas.size + 1) { _idiomaLetra.value = lineas[0]; _traduccion.value = lineas.drop(1); return@launch }
            }
            val idioma = Traductor.idioma(l.lineas.joinToString(" ") { it.texto })
            _idiomaLetra.value = idioma
            if (idioma != null && idioma != "es" && prefs.ajustes.value.traducirSolo) traducirAhora(c, l, idioma, silencioso = true)
        }
    }

    /** Desde el menú: traducir la letra de la canción que suena. */
    fun traducirLetra() {
        val c = cancionActual() ?: return
        val l = _letra.value ?: return
        viewModelScope.launch(seguro) {
            val idioma = _idiomaLetra.value ?: Traductor.idioma(l.lineas.joinToString(" ") { it.texto }).also { _idiomaLetra.value = it }
            if (idioma == null) { aviso("No pude reconocer el idioma de esta letra."); return@launch }
            if (idioma == "es") { aviso("Esta letra ya está en español."); return@launch }
            traducirAhora(c, l, idioma, silencioso = false)
        }
    }

    private suspend fun traducirAhora(c: Cancion, l: Letra, idioma: String, silencioso: Boolean) {
        if (!Traductor.soportado(idioma)) { if (!silencioso) aviso("El traductor todavía no conoce el ${Traductor.nombre(idioma).lowercase()}."); return }
        val a = prefs.ajustes.value
        if (!BuscadorLetras.permitido(getApplication(), a.conexion) && !silencioso) {
            aviso("La primera vez hay que bajar el idioma (unos 30 MB). Revisa tu internet o permítelo en Ajustes › Internet.")
        }
        _traduciendo.value = true
        val res = withContext(Dispatchers.IO) {
            Traductor.traducir(l.lineas.map { it.texto }, idioma, "es", soloWifi = a.conexion != Conexion.TODAS)
        }
        _traduciendo.value = false
        if (res == null || res.size != l.lineas.size) {
            if (!silencioso) aviso("No se pudo traducir ahorita. La primera vez necesita internet para bajar el idioma.")
            return
        }
        if (cancionActual()?.id != c.id) return
        _traduccion.value = res
        withContext(Dispatchers.IO) {
            archivoTraduccion(c.id).apply { parentFile?.mkdirs() }.writeText((listOf(idioma) + res).joinToString("\n"))
        }
        if (!silencioso) aviso("Traducida del ${Traductor.nombre(idioma).lowercase()} al español.")
    }

    // ───────────── tiempo escuchado ─────────────
    private fun guardarTiempo() {
        if (pendienteTiempo.isEmpty()) return
        val copia = pendienteTiempo.toMap()
        pendienteTiempo.clear()
        val dia = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        viewModelScope.launch(seguro) {
            biblio.sumarTiempo(copia, dia)
            copia.keys.forEach { biblio.guardarInfoDe(it) }
        }
    }

    private fun refrescar() {
        if (demoActivo) return
        val p = player
        _cola.value = calcularCola(p)
        val id = p.currentMediaItem?.mediaId
        val c = biblio.estado.value.canciones.firstOrNull { it.id == id }
        _repro.value = EstadoReproduccion(
            cancion = c,
            sonando = p.isPlaying,
            posicionMs = p.currentPosition,
            duracionMs = p.duration.takeIf { it > 0 } ?: (c?.duracionMs ?: 0),
            aleatorio = p.shuffleModeEnabled,
            repetir = p.repeatMode,
            hayAnterior = p.hasPreviousMediaItem() || p.currentPosition > 3000,
            haySiguiente = p.hasNextMediaItem(),
            cargando = p.playbackState == Player.STATE_BUFFERING,
        )
        if (Transmision.activa) {
            val t = Transmision.estado.value
            _repro.value = _repro.value.copy(
                sonando = t.sonando, posicionMs = Transmision.posicionAhora(),
                duracionMs = t.duracionMs.takeIf { it > 0 } ?: _repro.value.duracionMs, cargando = t.conectando,
                hayAnterior = true,
            )
        }
    }

    // ───────────── «Mandar a…» la tele, el Nest Hub o las bocinas ─────────────
    val transmision: StateFlow<Transmision.Estado> = Transmision.estado
    val aparatos: StateFlow<List<Transmision.Aparato>> = Transmision.aparatos
    val buscandoAparatos: StateFlow<Boolean> = Transmision.buscando
    /** true mientras la app mueve el reproductor del celular solo para seguir a la tele (no es una orden tuya). */
    private var espejo: Boolean
        get() = Reproductor.moviendoParaTele
        set(v) { Reproductor.moviendoParaTele = v }

    private fun conectarTransmision() {
        Transmision.alCambiarCancion = { id -> viewModelScope.launch(seguro) { espejar(id) } }
        Transmision.alTerminar = { id, pos -> viewModelScope.launch(seguro) { volverAlCelular(id, pos) } }
        viewModelScope.launch(seguro) { Transmision.aviso.collect { t -> if (t != null) { aviso(t); Transmision.avisoVisto() } } }
        viewModelScope.launch(seguro) { Transmision.estado.collect { refrescar() } }
    }

    /** El celular sigue a la tele (callado y en pausa) para mostrar la letra de lo que suena allá. */
    private fun espejar(id: String) {
        val p = player
        if (p.currentMediaItem?.mediaId == id) { refrescar(); return }
        val i = (0 until p.mediaItemCount).firstOrNull { p.getMediaItemAt(it).mediaId == id } ?: return
        espejo = true
        runCatching { p.seekTo(i, 0); p.pause() }
        espejo = false
        refrescar()
    }

    private fun volverAlCelular(id: String?, pos: Long) {
        val p = player
        val i = id?.let { x -> (0 until p.mediaItemCount).firstOrNull { p.getMediaItemAt(it).mediaId == x } }
        espejo = true
        if (i != null) runCatching { p.seekTo(i, pos.coerceAtLeast(0)) }
        espejo = false
        refrescar()
    }

    /** La lista en el orden en que va a sonar, empezando por la actual (con karaoke si está prendido). */
    private fun pistasDesdeActual(): Pair<List<Transmision.Pista>, Long> {
        val p = player
        val tl = p.currentTimeline
        if (tl.isEmpty || p.mediaItemCount == 0) return emptyList<Transmision.Pista>() to 0L
        val orden = mutableListOf(p.currentMediaItemIndex)
        var i = p.currentMediaItemIndex
        while (orden.size < 500) {
            i = tl.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, p.shuffleModeEnabled)
            if (i == androidx.media3.common.C.INDEX_UNSET) break
            orden += i
        }
        val porId = biblio.estado.value.canciones.associateBy { it.id }
        val ctx = getApplication<Application>()
        val karaoke = _karaokeEncendido.value
        val lista = orden.mapNotNull { porId[p.getMediaItemAt(it).mediaId] }.distinctBy { it.id }.map { c ->
            Transmision.Pista(c, if (karaoke && SeparadorVoz.listo(ctx, c.id)) SeparadorVoz.archivo(ctx, c.id) else null)
        }
        return lista to p.currentPosition
    }

    fun buscarAparatos() { if (!demoActivo) Transmision.buscar(getApplication()) }
    fun dejarDeBuscarAparatos() { if (!demoActivo) Transmision.dejarDeBuscar() }

    /** Manda lo que suena (y lo que sigue) al aparato que escogiste. */
    fun transmitir(a: Transmision.Aparato) {
        if (demoActivo) return
        val (lista, pos) = pistasDesdeActual()
        if (lista.isEmpty()) { aviso("Primero pon una canción y luego la mandas a ${a.nombre}."); return }
        espejo = true; player.pause(); espejo = false
        Transmision.conectar(getApplication(), a, lista, pos)
        aviso("Conectando con ${a.nombre}…")
    }

    /** Regresa la música al celular (queda en pausa en el mismo segundo). */
    fun dejarDeTransmitir() {
        val (id, pos) = Transmision.desconectar()
        volverAlCelular(id, pos)
    }

    val diagnostico = Transmision.diagnostico
    fun diagnosticarTele() = Transmision.diagnosticar(getApplication<Application>())
    fun diagnosticoVisto() = Transmision.diagnosticoVisto()
    fun probarSonidoRoku(base: String) = Transmision.probarSonidoRoku(base)
    fun instalarAsistenteRoku(base: String) = Transmision.instalarAsistente(base)

    fun volumenTele(paso: Float) = Transmision.subirVolumen(paso)
    fun ponerVolumenTele(v: Float) = Transmision.ponerVolumen(v)

    // ───────────── navegación ─────────────
    fun ir(p: Pantalla) { pila += p }
    fun regresar(): Boolean {
        if (pila.size <= 1) return false
        pila.removeAt(pila.lastIndex)
        return true
    }
    fun aInicio() { pila.clear(); pila += Pantalla.Inicio }

    fun aviso(t: String) { _mensaje.value = t }
    fun avisoVisto() { _mensaje.value = null }

    // Canciones compartidas antes de elegir la carpeta
    private var pendientes: List<Uri> = emptyList()

    // ───────────── bienvenida y ajustes ─────────────
    fun guardarNombre(n: String) = prefs.cambiar { it.copy(nombre = n.trim()) }

    fun usarCarpeta(uri: Uri) = viewModelScope.launch(seguro) {
        runCatching { biblio.usarCarpeta(uri) }
            .onSuccess {
                prefs.cambiar { it.copy(bienvenidaHecha = true) }
                val n = biblio.estado.value.canciones.size
                aInicio()
                aviso(if (n > 0) "¡Listo! Encontré $n canciones en tu carpeta." else "¡Listo! Tu carpeta de música está preparada.")
                if (pendientes.isNotEmpty()) { val p = pendientes; pendientes = emptyList(); agregar(p) }
            }
            .onFailure { aviso("No pude usar esa carpeta. Intenta con otra (por ejemplo, dentro de Música).") }
    }

    fun cambiarAjustes(f: (Ajustes) -> Ajustes) = prefs.cambiar(f)

    // ── desde el widget ──
    private val _pedirKaraoke = MutableStateFlow(false)
    val pedirKaraoke: StateFlow<Boolean> = _pedirKaraoke.asStateFlow()
    fun karaokePedidoAtendido() { _pedirKaraoke.value = false }

    fun abrirDesdeWidget(destino: String) {
        if (pila.lastOrNull() == Pantalla.Bienvenida) return
        val hayCancion = cancionActual() != null
        when {
            destino == "reproductor" -> if (hayCancion && pila.lastOrNull() != Pantalla.Reproduciendo) ir(Pantalla.Reproduciendo)
            destino == "karaoke" -> if (hayCancion) { if (pila.lastOrNull() != Pantalla.Reproduciendo) ir(Pantalla.Reproduciendo); _pedirKaraoke.value = true }
            destino.startsWith("carpeta:") -> ir(Pantalla.VerCarpeta(destino.removePrefix("carpeta:")))
            destino == "ambiente" -> ir(Pantalla.Ambiente)
        }
    }

    /** Guarda un tema propio (nuevo o editado). */
    fun guardarTema(p: com.vidayretiroconh.jubimusica.data.Paleta) = prefs.cambiar { a ->
        val id = if (p.id == "nuevo" || p.id.isBlank()) "propio_" + System.currentTimeMillis() else p.id
        val tema = p.copy(id = id, propia = true, grupo = "Mis temas")
        val lista = if (a.temasPropios.any { it.id == id }) a.temasPropios.map { if (it.id == id) tema else it } else a.temasPropios + tema
        a.copy(temasPropios = lista.take(40))
    }

    /** Borra un tema propio; si estaba en uso, vuelve a los de siempre. */
    fun borrarTema(id: String) = prefs.cambiar { a ->
        val d = Ajustes()
        a.copy(
            temasPropios = a.temasPropios.filter { it.id != id },
            ambienteManana = if (a.ambienteManana == id) d.ambienteManana else a.ambienteManana,
            ambienteTarde = if (a.ambienteTarde == id) d.ambienteTarde else a.ambienteTarde,
            ambienteNoche = if (a.ambienteNoche == id) d.ambienteNoche else a.ambienteNoche,
            ambienteFijo = if (a.ambienteFijo == id) d.ambienteFijo else a.ambienteFijo,
        )
    }

    fun reconstruir() = viewModelScope.launch(seguro) {
        biblio.reconstruir()
        aviso("Biblioteca revisada: " + com.vidayretiroconh.jubimusica.data.plural(biblio.estado.value.canciones.size, "canción", "canciones") + ".")
    }

    // ───────────── acomodo inteligente: artistas, géneros y mezclas ─────────────

    private suspend fun cambiarOrg(f: (Organizador.Memoria) -> Organizador.Memoria) = candadoOrg.withLock {
        val n = f(_org.value)
        _org.value = n
        withContext(Dispatchers.IO) { Organizador.guardar(getApplication(), n) }
    }

    /** Junta el ritmo y la energía recién medidos. */
    private suspend fun recogerAnalisis() {
        if (biblio.analisisNuevos.isEmpty()) return
        val nuevos = HashMap(biblio.analisisNuevos)
        cambiarOrg { it.copy(analisis = it.analisis + nuevos) }
        nuevos.keys.forEach { biblio.analisisNuevos.remove(it) }
    }

    /**
     * Acomoda la biblioteca: lee la etiqueta de género de cada archivo, pregunta (si se permite internet)
     * el género de los artistas que no conoce, y mide el ritmo y la energía de las que faltan.
     */
    fun organizar(medir: Boolean = true) = viewModelScope.launch(seguro) {
        if (_organizando.value) return@launch
        _organizando.value = true
        try {
            val ctx = getApplication<android.app.Application>()
            recogerAnalisis()
            // 1) etiquetas de los archivos
            val sinLeer = biblio.estado.value.canciones.filter { it.id !in _org.value.etiquetaLeida }
            if (sinLeer.isNotEmpty()) {
                val leidas = withContext(Dispatchers.IO) { sinLeer.associate { it.id to Organizador.generoDelArchivo(ctx, it) } }
                cambiarOrg { m -> m.copy(generoCancion = m.generoCancion + leidas.filterValues { it != null }.mapValues { it.value!! }, etiquetaLeida = m.etiquetaLeida + leidas.keys) }
            }
            // 2) artistas que no se conocen: se pregunta a internet (si el usuario lo permite)
            val a = prefs.ajustes.value
            if (BuscadorLetras.permitido(ctx, a.conexion)) {
                val m0 = _org.value
                val porPreguntar = biblio.estado.value.canciones
                    .filter { Organizador.generoDe(it, m0) == null }
                    .flatMap { Organizador.artistasDe(it).take(1) }
                    .distinctBy { Organizador.clave(it) }
                    .filter { Organizador.clave(it) !in m0.artistaBuscado }
                    .take(60)
                for (art in porPreguntar) {
                    val g = withContext(Dispatchers.IO) { Organizador.generoEnInternet(art) }
                    cambiarOrg { m -> m.copy(generoArtista = if (g != null) m.generoArtista + (Organizador.clave(art) to g) else m.generoArtista, artistaBuscado = m.artistaBuscado + Organizador.clave(art)) }
                    delay(350)
                }
            }
            // 3) ritmo y energía de las que faltan (junto con su huella)
            if (medir) {
                biblio.completarHuellas(_org.value.analisis.keys)
                recogerAnalisis()
            }
        } finally { _organizando.value = false }
    }

    /** Solo para las fotos de prueba. */
    internal fun demoOrganizacion(m: Organizador.Memoria) { _org.value = m }

    /** Tú eliges el género (de esta canción o de todas las de su artista). */
    fun ponerGenero(c: Cancion, g: Genero?, todoElArtista: Boolean) = viewModelScope.launch(seguro) {
        cambiarOrg { m ->
            if (todoElArtista) {
                val arts = Organizador.artistasDe(c).take(1).map { Organizador.clave(it) }
                val ids = biblio.estado.value.canciones.filter { x -> Organizador.artistasDe(x).take(1).any { Organizador.clave(it) in arts } }.map { it.id }
                m.copy(
                    generoArtista = if (g != null) m.generoArtista + arts.associateWith { g } else m.generoArtista - arts.toSet(),
                    generoPropio = if (g != null) m.generoPropio + ids.associateWith { g } else m.generoPropio - ids.toSet(),
                )
            } else m.copy(generoPropio = if (g != null) m.generoPropio + (c.id to g) else m.generoPropio - c.id)
        }
        aviso(if (g == null) "Listo." else "Listo: ${g.emoji} ${g.nombre}.")
    }

    // ───────────── tus cambios a mano en las carpetas automáticas ─────────────

    /** Agregas canciones a una mezcla, artista o género: se quedan aunque Jubi no las hubiera escogido. */
    fun agregarAAutomatica(id: String, ids: List<String>) = viewModelScope.launch(seguro) {
        if (ids.isEmpty()) return@launch
        val sugeridas = sugeridasDe(id, biblio.estado.value).map { it.id }.toSet()
        cambiarOrg { m ->
            val nuevasFijas = (m.fijas[id].orEmpty() + ids.filter { it !in sugeridas }).distinct()
            m.copy(
                fijas = m.fijas + (id to nuevasFijas),
                fuera = m.fuera + (id to (m.fuera[id].orEmpty() - ids.toSet())),
            )
        }
        aviso("Listo: ${plural(ids.size, "canción agregada", "canciones agregadas")}. Jubi respeta tu cambio aunque siga acomodando sola.")
    }

    /** Quitas una canción de una carpeta automática: ya no vuelve a entrar, aunque Jubi la escogería. */
    fun quitarDeAutomatica(id: String, cancionId: String) = viewModelScope.launch(seguro) {
        val sugerida = sugeridasDe(id, biblio.estado.value).any { it.id == cancionId }
        cambiarOrg { m ->
            m.copy(
                fijas = m.fijas + (id to (m.fijas[id].orEmpty() - cancionId)),
                fuera = if (sugerida) m.fuera + (id to (m.fuera[id].orEmpty() + cancionId)) else m.fuera,
            )
        }
        aviso(if (id == Especial.ACOMODAR) "Lista, ya no aparece en «Por acomodar»." else "Quitada. Ya no vuelve a entrar aquí, aunque tenga el ritmo.")
    }

    /** Regresas una canción que habías quitado. */
    fun regresarAAutomatica(id: String, cancionId: String) = viewModelScope.launch(seguro) {
        cambiarOrg { m -> m.copy(fuera = m.fuera + (id to (m.fuera[id].orEmpty() - cancionId))) }
    }

    /** Mueve una canción que agregaste a mano (arriba o abajo entre tus agregadas). */
    fun moverFija(id: String, cancionId: String, d: Int) = viewModelScope.launch(seguro) {
        cambiarOrg { m ->
            val l = m.fijas[id].orEmpty().toMutableList()
            val i = l.indexOf(cancionId); val j = i + d
            if (i < 0 || j !in l.indices) m else { l.add(j, l.removeAt(i)); m.copy(fijas = m.fijas + (id to l)) }
        }
    }

    /** Deja la carpeta automática como Jubi la arma (borra tus agregadas y quitadas). */
    fun deshacerCambiosAutomatica(id: String) = viewModelScope.launch(seguro) {
        cambiarOrg { m -> m.copy(fijas = m.fijas - id, fuera = m.fuera - id) }
        aviso("Listo, quedó como Jubi la arma.")
    }

    // ───────────── tus mezclas con tus reglas ─────────────

    fun guardarMezclaPropia(p: com.vidayretiroconh.jubimusica.data.MezclaPropia) = viewModelScope.launch(seguro) {
        val nueva = _org.value.propias.none { it.id == p.id }
        cambiarOrg { m -> m.copy(propias = if (nueva) m.propias + p else m.propias.map { if (it.id == p.id) p else it }) }
        aviso(if (nueva) "Tu mezcla «${p.nombre}» ya se arma sola." else "Mezcla «${p.nombre}» actualizada.")
    }

    fun borrarMezclaPropia(mezclaId: String) = viewModelScope.launch(seguro) {
        val id = Especial.PROPIA + mezclaId
        cambiarOrg { m -> m.copy(propias = m.propias.filterNot { it.id == mezclaId }, fijas = m.fijas - id, fuera = m.fuera - id) }
        regresar()
        aviso("Mezcla borrada. Tus canciones siguen intactas.")
    }

    /** Cuántas canciones entrarían con estas reglas (para verlo mientras la creas). */
    fun contarMezclaPropia(p: com.vidayretiroconh.jubimusica.data.MezclaPropia): List<Cancion> =
        Organizador.mezclaPropia(p, biblio.estado.value.canciones, _org.value)

    /** Convierte una carpeta automática (artista, género o mezcla) en una carpeta tuya, para personalizarla. */
    fun guardarComoCarpeta(id: String, nombre: String, emoji: String, color: Long) = viewModelScope.launch(seguro) {
        val ids = cancionesDe(id, biblio.estado.value).map { it.id }
        val c = biblio.crearCarpeta(nombre, color, emoji)
        if (ids.isNotEmpty()) biblio.agregarACarpeta(c.id, ids)
        aviso("Carpeta «${c.nombre}» creada con ${plural(ids.size, "canción", "canciones")}. Ya es tuya: agrégale o quítale lo que quieras.")
    }

    // ───────────── canciones repetidas (huella de sonido) ─────────────
    private val _dudosas = MutableStateFlow<List<com.vidayretiroconh.jubimusica.data.Dudosa>>(emptyList())
    /** Canciones nuevas que suenan igual a otra que ya tienes: esperan tu decisión. */
    val dudosas: StateFlow<List<com.vidayretiroconh.jubimusica.data.Dudosa>> = _dudosas.asStateFlow()
    private val carpetaDeDudosa = mutableMapOf<String, String?>()

    /** "nueva" = me quedo con la nueva (reemplaza el archivo), "vieja" = no agregar, "ambas" = guardar las dos. */
    fun resolverDudosa(d: com.vidayretiroconh.jubimusica.data.Dudosa, accion: String) = viewModelScope.launch(seguro) {
        _dudosas.value = _dudosas.value.filterNot { it.uri == d.uri }
        val carpeta = carpetaDeDudosa.remove(d.uri)
        when (accion) {
            "ambas" -> {
                val r = biblio.importar(listOf(Uri.parse(d.uri)), forzar = true) { _, _, _ -> }
                if (carpeta != null && !carpeta.startsWith("@") && r.agregadas.isNotEmpty()) biblio.agregarACarpeta(carpeta, r.agregadas.map { it.id })
                r.agregadas.firstOrNull()?.let { buscarLetra(it.id, silencioso = true) }
                if (r.agregadas.isNotEmpty()) runCatching { ServicioAdn.programar(getApplication(), ahora = true) }
                aviso(if (r.agregadas.isNotEmpty()) "Guardé las dos." else "No pude guardar la nueva.")
            }
            "vieja" -> {
                if (carpeta != null && !carpeta.startsWith("@")) biblio.agregarACarpeta(carpeta, listOf(d.existenteId))
                aviso("Listo: te quedaste con la que ya tenías.")
            }
            "nueva" -> {
                val nueva = runCatching { biblio.reemplazarArchivo(d.existenteId, Uri.parse(d.uri), d.desfaseMs) }.getOrNull()
                if (nueva == null) { aviso("No pude cambiar el archivo. Inténtalo otra vez."); return@launch }
                withContext(Dispatchers.IO) { SeparadorVoz.borrar(getApplication(), nueva.id) }
                _karaokeListos.value = _karaokeListos.value - nueva.id
                // si está en el reproductor o en la cola, suena ya la nueva
                val p = player
                for (i in 0 until p.mediaItemCount) if (p.getMediaItemAt(i).mediaId == nueva.id) p.replaceMediaItem(i, Reproductor.item(nueva))
                if (carpeta != null && !carpeta.startsWith("@")) biblio.agregarACarpeta(carpeta, listOf(nueva.id))
                if (_repro.value.cancion?.id == nueva.id) recargarLetra()
                aviso("Listo: te quedaste con la nueva. Tus carpetas, letra y estadísticas siguen igual.")
            }
        }
    }

    private val _parejas = MutableStateFlow<List<Triple<String, String, com.vidayretiroconh.jubimusica.data.Huella.Coincidencia>>>(emptyList())
    /** Repetidas que ya estaban dentro de tu biblioteca. */
    val parejas: StateFlow<List<Triple<String, String, com.vidayretiroconh.jubimusica.data.Huella.Coincidencia>>> = _parejas.asStateFlow()

    fun buscarRepetidasEnBiblioteca() = viewModelScope.launch(seguro) {
        if (_importando.value != null) return@launch
        biblio.completarHuellas { i, n -> _importando.value = ProgresoImportacion(i, n, "", "Escuchando tus canciones") }
        _importando.value = ProgresoImportacion(0, 1, "", "Comparando")
        val r = biblio.buscarRepetidas()
        _importando.value = null
        _parejas.value = r
        aviso(if (r.isEmpty()) "¡Todo limpio! No tienes canciones repetidas." else if (r.size == 1) "Encontré 1 canción repetida." else "Encontré ${r.size} canciones repetidas.")
    }

    /** De una pareja repetida: [borrar] = id que se borra (null = dejar las dos). */
    fun resolverPareja(a: String, b: String, borrar: String?) {
        _parejas.value = _parejas.value.filterNot { it.first == a && it.second == b }
        if (borrar != null) borrarCancion(borrar)
    }

    /** Huellas de las canciones que ya estaban (una vez por sesión, sin estorbar). */
    private fun huellasEnSegundoPlano() = viewModelScope.launch(Dispatchers.IO + seguro) {
        delay(25_000)
        while (_importando.value != null || _karaoke.value.preparando != null) delay(10_000)
        // con el buscador nuevo, se vuelven a buscar (calladito) las letras que no se habían encontrado
        val a = prefs.ajustes.value
        if (a.buscarLetrasAlAgregar && BuscadorLetras.permitido(getApplication(), a.conexion)) {
            val faltan = biblio.estado.value.canciones.filter { it.estadoLetra == EstadoLetra.NINGUNA || it.estadoLetra == EstadoLetra.PENDIENTE }
            var halladas = 0
            for (c in faltan) {
                val r = runCatching { biblio.buscarLetra(c.id) }.getOrNull()
                if (r is ResultadoLetra.Sincronizada || (r is ResultadoLetra.Simple && c.estadoLetra != EstadoLetra.SIMPLE)) halladas++
                if (r is ResultadoLetra.SinInternet) break
            }
            if (halladas > 0) { aviso(if (halladas == 1) "Encontré 1 letra que faltaba." else "Encontré $halladas letras que faltaban."); recargarLetra() }
        }
        organizar(medir = false).join()
        biblio.completarHuellas(_org.value.analisis.keys)
        recogerAnalisis()
        // revisa sola si hay repetidas y deja el aviso en Inicio (no interrumpe)
        val r = runCatching { biblio.buscarRepetidas() }.getOrDefault(emptyList())
        _repetidasEncontradas.value = r
    }

    private val _repetidasEncontradas = MutableStateFlow<List<Triple<String, String, com.vidayretiroconh.jubimusica.data.Huella.Coincidencia>>>(emptyList())
    /** Repetidas que la app encontró sola (se muestran como tarjeta en Inicio). */
    val repetidasEncontradas: StateFlow<List<Triple<String, String, com.vidayretiroconh.jubimusica.data.Huella.Coincidencia>>> = _repetidasEncontradas.asStateFlow()
    fun revisarRepetidasEncontradas() { _parejas.value = _repetidasEncontradas.value; _repetidasEncontradas.value = emptyList() }

    // ───────────── agregar canciones ─────────────
    fun agregar(uris: List<Uri>, aCarpeta: String? = null) {
        if (uris.isEmpty()) return
        if (prefs.ajustes.value.raiz == null) {
            pendientes = uris
            aviso("Primero elige dónde guardar tu música; enseguida agrego tus canciones.")
            return
        }
        viewModelScope.launch(seguro) {
            val r = biblio.importar(uris) { hecho, total, nombre ->
                _importando.value = ProgresoImportacion(hecho, total, nombre, "Revisando y guardando en tu celular")
            }
            if (r.dudosas.isNotEmpty()) {
                r.dudosas.forEach { carpetaDeDudosa[it.uri] = aCarpeta }
                _dudosas.value = _dudosas.value + r.dudosas
            }
            if (aCarpeta != null && !aCarpeta.startsWith("@") && r.agregadas.isNotEmpty()) {
                biblio.agregarACarpeta(aCarpeta, r.agregadas.map { it.id })
            }
            val partes = buildList {
                if (r.agregadas.isNotEmpty()) add(if (r.agregadas.size == 1) "Se agregó 1 canción" else "Se agregaron ${r.agregadas.size} canciones")
                if (r.repetidas > 0) add(if (r.repetidas == 1) "1 ya estaba en tu app" else "${r.repetidas} ya estaban en tu app")
                if (r.dudosas.isNotEmpty()) add(if (r.dudosas.size == 1) "1 suena igual a una que ya tienes" else "${r.dudosas.size} suenan igual a otras que ya tienes")
                if (r.fallidas.isNotEmpty()) add("${r.fallidas.size} no se pudieron leer")
            }
            aviso(partes.joinToString(" · ").ifBlank { "No se agregó nada." })
            if (r.agregadas.isNotEmpty()) organizar(medir = false)
            // Letras: se buscan enseguida si hay internet y el usuario lo permite
            val a = prefs.ajustes.value
            if (r.agregadas.isNotEmpty() && a.buscarLetrasAlAgregar && !a.sinInternet) {
                var encontradas = 0
                r.agregadas.forEachIndexed { i, c ->
                    _importando.value = ProgresoImportacion(i, r.agregadas.size, c.titulo, "Buscando letras")
                    val res = biblio.buscarLetra(c.id)
                    if (res is ResultadoLetra.Sincronizada || res is ResultadoLetra.Simple) encontradas++
                    if (res is ResultadoLetra.SinInternet) return@forEachIndexed
                }
                if (encontradas > 0) aviso("Letras encontradas: $encontradas de ${r.agregadas.size}")
            }
            _importando.value = null
        }
    }

    fun buscarLetra(id: String, silencioso: Boolean = false) = viewModelScope.launch(seguro) {
        if (_buscandoLetra.value) return@launch
        _buscandoLetra.value = true
        val r = biblio.buscarLetra(id)
        _buscandoLetra.value = false
        // con la voz ya separada, una letra sin tiempos (o con otra duración) se acomoda sola
        val conKaraoke = SeparadorVoz.listo(getApplication(), id)
        if (conKaraoke && (r is ResultadoLetra.Simple || r is ResultadoLetra.Sincronizada)) afinarLetra(id, solo = true)
        if (!silencioso) aviso(
            when (r) {
                is ResultadoLetra.Sincronizada -> "¡Letra encontrada y sincronizada!"
                is ResultadoLetra.Simple -> if (conKaraoke) "Encontré la letra y la estoy sincronizando con la voz…" else "Encontré la letra sin tiempos. Toca «Sincronizar sola con IA» y la acomodo con la voz del cantante."
                ResultadoLetra.NoEncontrada -> "No la encontré con ese nombre. Toca «Buscar con otro nombre» o pégala y la sincronizo con la voz."
                ResultadoLetra.SinInternet -> when (prefs.ajustes.value.conexion) {
                    com.vidayretiroconh.jubimusica.data.Conexion.NUNCA -> "Elegiste que Jubi nunca use internet. Cámbialo en Ajustes → Internet."
                    com.vidayretiroconh.jubimusica.data.Conexion.WIFI -> "Elegiste buscar letras solo con Wi-Fi, y ahora no estás en Wi-Fi."
                    else -> "No hay internet en este momento."
                }
                is ResultadoLetra.Error -> "No se pudo buscar la letra ahora. Intenta más tarde."
            },
        )
        recargarLetra()
    }

    /** Busca, una por una, las letras de las canciones que aún no tienen. */
    fun buscarLetrasFaltantes() {
        if (_importando.value != null) return
        viewModelScope.launch(seguro) {
            val faltan = biblio.estado.value.canciones.filter {
                it.estadoLetra == EstadoLetra.PENDIENTE || it.estadoLetra == EstadoLetra.NINGUNA
            }
            var encontradas = 0
            for ((i, c) in faltan.withIndex()) {
                _importando.value = ProgresoImportacion(i, faltan.size, c.titulo, "Buscando letras")
                val res = biblio.buscarLetra(c.id)
                if (res is ResultadoLetra.Sincronizada || res is ResultadoLetra.Simple) encontradas++
                if (res is ResultadoLetra.SinInternet) { aviso("Se perdió el internet. Intenta más tarde."); break }
            }
            _importando.value = null
            aviso("Letras encontradas: $encontradas de ${faltan.size}")
            recargarLetra()
        }
    }

    suspend fun leerLetraDe(id: String): Letra? =
        biblio.estado.value.canciones.firstOrNull { it.id == id }?.let { biblio.leerLetra(it) }

    private suspend fun recargarLetra() {
        val c = cancionActual() ?: return
        _letra.value = biblio.leerLetra(c)
    }

    fun guardarLetra(id: String, l: Letra) = viewModelScope.launch(seguro) {
        biblio.guardarLetra(id, l)
        if (_repro.value.cancion?.id == id) _letra.value = l
        aviso("Letra guardada en tu celular.")
    }

    private val _afinando = MutableStateFlow(false)
    val afinando: StateFlow<Boolean> = _afinando.asStateFlow()

    /**
     * Afina la letra con la voz del cantante (necesita el karaoke de la canción).
     * [solo] = automático después de preparar el karaoke: no avisa si no hay nada que hacer.
     */
    fun afinarLetra(id: String, solo: Boolean = false, fino: Boolean = false) = viewModelScope.launch(seguro) {
        val ctx = getApplication<android.app.Application>()
        // ⚡ al instante: sin IA, directo de la canción (segundos). Si ya hay voz separada, se usa esa (más fina).
        if (!SeparadorVoz.listo(ctx, id) && !fino && !solo) { afinarRapido(id); return@launch }
        if (!SeparadorVoz.listo(ctx, id)) {
            if (!solo) {
                val yaVa = _karaoke.value.preparando == id || id in com.vidayretiroconh.jubimusica.data.ColaKaraoke.ids(ctx)
                aviso(if (yaVa) "Ya estoy separando la voz de esta canción. Mira el avance en ⋮ → Letra; al terminar afino la letra sola."
                    else "Paso 1 de 2: separo la voz con IA (la primera vez tarda unos minutos). Mira el avance en ⋮ → Letra; al terminar afino la letra sola.")
                pendienteAfinar += id; prepararKaraoke(listOf(id))
            }
            return@launch
        }
        val l = leerLetraDe(id)
        if (l == null || l.lineas.none { it.texto.isNotBlank() }) { if (!solo) aviso("Esta canción todavía no tiene letra: búscala o pégala y la sincronizo con la voz."); return@launch }
        if (solo && l.palabraPorPalabra) return@launch
        _afinando.value = true
        try {
            val env = withContext(Dispatchers.IO) { AfinadorLetra.envolvente(SeparadorVoz.archivo(ctx, id)) }
            if (env == null) { if (!solo) aviso("No pude escuchar la voz de esta canción."); return@launch }
            // sin tiempos: la IA la sincroniza completa; con tiempos: la afina
            val nueva = withContext(Dispatchers.Default) { if (!l.sincronizada) AfinadorLetra.sincronizarSimple(l, env) ?: l else AfinadorLetra.afinar(l, env) }
            if (nueva === l) { if (!solo) aviso("La voz casi no se oye en esta canción: dejé la letra como estaba."); return@launch }
            biblio.guardarLetra(id, nueva)
            if (_repro.value.cancion?.id == id) _letra.value = nueva
            aviso(if (!l.sincronizada) "🎤 Letra sincronizada con la voz del cantante, sola y sin internet." else "🎤 Letra afinada con la voz: cada palabra cae justo cuando se canta.")
        } finally { _afinando.value = false }
    }
    private val pendienteAfinar = mutableSetOf<String>()

    // ───────────── portada en alta calidad (catálogo de Apple Music) ─────────────
    data class EstadoPortadas(
        val id: String? = null, val buscando: Boolean = false,
        val opciones: List<com.vidayretiroconh.jubimusica.data.Portadas.Opcion> = emptyList(),
        val mensaje: String? = null, val guardando: String? = null,
    )
    private val _portadas = MutableStateFlow(EstadoPortadas())
    val portadasHD: StateFlow<EstadoPortadas> = _portadas.asStateFlow()

    /** ¿Se puede usar internet ahorita? (para enseñarlo claro en pantalla) */
    fun internetPermitido() = com.vidayretiroconh.jubimusica.data.Red.permitido()

    fun buscarPortadas(id: String) = viewModelScope.launch(seguro) {
        val c = biblio.estado.value.canciones.firstOrNull { it.id == id } ?: return@launch
        if (!com.vidayretiroconh.jubimusica.data.Red.permitido()) {
            _portadas.value = EstadoPortadas(id, mensaje = when (prefs.ajustes.value.conexion) {
                com.vidayretiroconh.jubimusica.data.Conexion.NUNCA -> "Elegiste que la app nunca use internet. Puedes cambiarlo en Ajustes › Internet y datos."
                com.vidayretiroconh.jubimusica.data.Conexion.WIFI -> "Estás en «Solo Wi-Fi» y ahorita no hay un Wi-Fi con internet. Conéctate a uno (tus datos no se tocan) o cámbialo en Ajustes › Internet y datos."
                else -> "No hay internet ahorita."
            }); return@launch
        }
        _portadas.value = EstadoPortadas(id, buscando = true)
        val r = withContext(Dispatchers.IO) { runCatching { com.vidayretiroconh.jubimusica.data.Portadas.buscar(c.titulo, c.artista) } }
        _portadas.value = r.fold(
            { l -> EstadoPortadas(id, opciones = l, mensaje = if (l.isEmpty()) "No encontré la portada oficial de «${c.titulo}». Si es un video o una versión en vivo, puede que no exista como disco." else null) },
            { EstadoPortadas(id, mensaje = "No pude buscar ahorita (revisa tu conexión) y vuelve a intentar.") },
        )
    }

    fun usarPortada(id: String, o: com.vidayretiroconh.jubimusica.data.Portadas.Opcion) = viewModelScope.launch(seguro) {
        _portadas.value = _portadas.value.copy(guardando = o.grande)
        val jpg = withContext(Dispatchers.IO) { com.vidayretiroconh.jubimusica.data.Portadas.bajar(o) }
        if (jpg == null) { _portadas.value = _portadas.value.copy(guardando = null); aviso("No pude bajar esa portada. Revisa tu conexión y vuelve a intentar."); return@launch }
        val ok = biblio.cambiarPortadaCancion(id, jpg)
        _portadas.value = EstadoPortadas()
        if (ok) {
            // el reproductor, la notificación y el widget toman la nueva
            if (_repro.value.cancion?.id == id) refrescar()
            aviso("✅ Portada en alta calidad guardada (${com.vidayretiroconh.jubimusica.data.Portadas.LADO} × ${com.vidayretiroconh.jubimusica.data.Portadas.LADO}, ${jpg.size / 1024} KB). Así también se ve en la tele.")
        } else aviso("No pude guardar la portada en la carpeta de la canción.")
    }

    fun cerrarPortadas() { _portadas.value = EstadoPortadas() }

    /** Afinar al instante (sin IA): lee la canción, escucha dónde entra la voz y acomoda la letra. Segundos. */
    private suspend fun afinarRapido(id: String) {
        val ctx = getApplication<android.app.Application>()
        val c = biblio.estado.value.canciones.firstOrNull { it.id == id } ?: return
        val l = leerLetraDe(id)
        if (l == null || l.lineas.none { it.texto.isNotBlank() }) { aviso("Esta canción todavía no tiene letra: búscala o pégala y la sincronizo con la voz."); return }
        if (_afinando.value) return
        _afinando.value = true
        val inicio = android.os.SystemClock.elapsedRealtime()
        try {
            val env = withContext(Dispatchers.Default) {
                val pcm = SeparadorVoz.decodificar(ctx, android.net.Uri.parse(c.mediaUri)) {} ?: return@withContext null
                AfinadorLetra.envolventeRapida(pcm)
            }
            if (env == null) { aviso("No pude leer el sonido de esta canción."); return }
            val nueva = withContext(Dispatchers.Default) { if (!l.sincronizada) AfinadorLetra.sincronizarSimple(l, env) ?: l else AfinadorLetra.afinar(l, env) }
            val seg = (android.os.SystemClock.elapsedRealtime() - inicio) / 1000.0
            if (nueva === l) { aviso("No distinguí bien la voz en esta canción (está muy mezclada). Prueba «Afinar fino con IA» o «Sincronizar al instante»."); return }
            biblio.guardarLetra(id, nueva)
            if (_repro.value.cancion?.id == id) _letra.value = nueva
            aviso("⚡ Letra afinada en %.1f s. Si alguna línea quedó corrida, usa «Afinar fino con IA».".format(seg))
        } finally { _afinando.value = false }
    }

    // ───────────── seguir escuchando ─────────────
    /** Lo que estabas oyendo la vez pasada (se quita en cuanto le das play o pones otra). */
    val seguir: StateFlow<com.vidayretiroconh.jubimusica.playback.Recuerdo.Ultima?> = _seguir.asStateFlow()
    fun seguirEscuchando() { _seguir.value = null; playPausa(); if (pila.lastOrNull() != Pantalla.Reproduciendo) ir(Pantalla.Reproduciendo) }
    fun descartarSeguir() { _seguir.value = null }
    /** Para las fotos de revisión. */
    fun demoSeguir(u: com.vidayretiroconh.jubimusica.playback.Recuerdo.Ultima?) { _seguir.value = u }

    /** ¿Está en la fila del karaoke (esperando su turno)? Regresa cuántas van antes, o null. */
    fun enFilaKaraoke(id: String): Int? {
        if (_karaoke.value.preparando == id) return null
        val fila = com.vidayretiroconh.jubimusica.data.ColaKaraoke.ids(getApplication()).filter { it != _karaoke.value.preparando }
        return fila.indexOf(id).takeIf { it >= 0 }?.let { it + if (_karaoke.value.preparando != null) 1 else 0 }
    }

    // ───────────── sincronizar al instante: tocas cuando empieza a cantar ─────────────
    data class EstadoToque(val activo: Boolean = false, val toques: Int = 0, val corregidoMs: Long = 0, val ultimoMs: Long? = null)
    private val _toque = MutableStateFlow(EstadoToque())
    val toque: StateFlow<EstadoToque> = _toque.asStateFlow()

    fun empezarToque() { _toque.value = EstadoToque(activo = true) }
    fun terminarToque() {
        val t = _toque.value
        _toque.value = EstadoToque()
        if (t.toques > 0) aviso("Listo: la letra se movió %+.2f s y se guardó en la canción.".format(t.corregidoMs / 1000f))
    }

    /**
     * Tocaste justo cuando el cantante empezó una línea: se busca la línea que debía empezar más cerca
     * de ese momento y se mueve TODA la letra lo que estaba desfasada. El primer toque corrige completo;
     * los siguientes promedian (así un toque un poquito tarde no la descompone).
     */
    fun toqueSincronizar() {
        val l = _letra.value?.takeIf { it.sincronizada } ?: run { aviso("Esta letra todavía no tiene tiempos."); return }
        val pos = posicionAhora()
        val inicios = l.lineas.filter { it.texto.isNotBlank() }.map { it.tiempoMs }
        val cerca = inicios.minByOrNull { kotlin.math.abs(it - pos) } ?: return
        val delta = pos - cerca
        if (kotlin.math.abs(delta) > 4000) { aviso("Ese toque quedó muy lejos de cualquier línea; toca justo cuando empiece a cantar."); return }
        val t = _toque.value
        val mover = if (t.toques == 0) delta else delta / 2
        if (kotlin.math.abs(mover) >= 10) moverLetra(mover)
        _toque.value = t.copy(toques = t.toques + 1, corregidoMs = t.corregidoMs + (if (kotlin.math.abs(mover) >= 10) mover else 0), ultimoMs = delta)
    }

    /** Corrige toda la letra si va adelantada o atrasada. */
    fun moverLetra(deltaMs: Long) {
        val c = cancionActual() ?: return
        val l = _letra.value?.takeIf { it.sincronizada } ?: return
        val nueva = Lrc.desplazar(l, deltaMs)
        _letra.value = nueva
        if (demoActivo) return
        viewModelScope.launch(seguro) { biblio.guardarLetra(c.id, nueva); biblio.sumarDesfase(c.id, deltaMs) }
    }

    // ───────────── reproducción ─────────────
    fun cancionActual(): Cancion? = _repro.value.cancion?.let { c ->
        biblio.estado.value.canciones.firstOrNull { it.id == c.id } ?: c
    }

    fun tocar(lista: List<Cancion>, i: Int, aleatorio: Boolean = false, abrir: Boolean = true) {
        if (Transmision.activa) {
            espejo = true
            Reproductor.tocar(getApplication(), lista, i, aleatorio); player.pause()
            espejo = false
            val (pistas, _) = pistasDesdeActual()
            Transmision.recargar(pistas, 0)
        } else Reproductor.tocar(getApplication(), lista, i, aleatorio)
        refrescar()
        if (abrir && pila.lastOrNull() != Pantalla.Reproduciendo) ir(Pantalla.Reproduciendo)
    }

    fun playPausa() {
        if (trabajoDormir == null && volTimer < 1f) volTimer = 1f // se quita el «seguir bajito»
        if (Transmision.activa) { Transmision.playPausa(); return }
        val p = player
        if (p.mediaItemCount == 0) return
        if (p.playbackState == Player.STATE_ENDED) p.seekTo(0, 0)
        if (p.isPlaying) p.pause() else { p.prepare(); p.play() }
    }
    fun siguiente() { if (Transmision.activa) Transmision.siguiente() else player.seekToNext() }
    fun anterior() { if (Transmision.activa) Transmision.anterior() else player.seekToPrevious() }
    fun irA(ms: Long) {
        if (Transmision.activa) { Transmision.irA(ms.coerceAtLeast(0)); _repro.value = _repro.value.copy(posicionMs = ms); return }
        player.seekTo(ms.coerceAtLeast(0))
        _repro.value = _repro.value.copy(posicionMs = ms)
        if (!player.isPlaying) { player.prepare(); player.play() }
    }
    fun saltar(deltaMs: Long) = irA(posicionAhora() + deltaMs)
    fun alternarAleatorio() { player.shuffleModeEnabled = !player.shuffleModeEnabled }
    fun alternarRepetir() {
        player.repeatMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }
    fun posicionAhora(): Long = if (Transmision.activa) Transmision.posicionAhora() else player.currentPosition

    /** ¿Debe flotar el video al salir de la app? (ventana flotante) */
    fun debeFlotar(): Boolean {
        val c = _repro.value.cancion ?: return false
        return prefs.ajustes.value.ventanaFlotante && c.esVideo && player.isPlaying && pila.lastOrNull() == Pantalla.Reproduciendo
    }

    fun recordarColor(c: Long) = prefs.recordarColor(c)

    /** Color propio para una carpeta automática (Favoritas, Las que más escucho…). */
    fun colorEspecial(id: String, c: Long?) = prefs.cambiar { a ->
        a.copy(coloresEspeciales = if (c == null) a.coloresEspeciales - id else a.coloresEspeciales + (id to c))
    }
    fun pausar() { if (Transmision.activa) Transmision.pausar() else player.pause() }

    // ───────────── temporizador para dormir ─────────────
    private val _dormirCanciones = MutableStateFlow<Int?>(null)
    /** Si el temporizador es por canciones: cuántas faltan (contando la que suena). */
    val dormirCanciones: StateFlow<Int?> = _dormirCanciones.asStateFlow()
    private val _cerrarApp = MutableStateFlow(false)
    val cerrarApp: StateFlow<Boolean> = _cerrarApp.asStateFlow()
    /** Compatibilidad: minutos enteros (null = apagar). */
    fun dormir(minutos: Int?) = if (minutos == null) apagarDormir() else dormirPor(minutos * 60_000L)

    fun dormirPor(ms: Long) {
        val t = ms.coerceIn(1000L, 60 * 60_000L)
        iniciarDormir(System.currentTimeMillis() + t, null)
        val min = t / 60_000; val seg = (t % 60_000) / 1000
        aviso("La música se apagará en " + listOfNotNull(min.takeIf { it > 0 }?.let { "$it min" }, seg.takeIf { it > 0 }?.let { "$it s" }).joinToString(" ") + ".")
    }

    fun dormirAlTerminar(canciones: Int) {
        iniciarDormir(null, canciones.coerceIn(1, 10))
        aviso(if (canciones == 1) "Se apagará al terminar esta canción." else "Se apagará al terminar $canciones canciones.")
    }

    fun sumarDormir(ms: Long) {
        val fin = _dormirEn.value ?: return
        if (_dormirCanciones.value != null) return
        iniciarDormir(minOf(fin + ms, System.currentTimeMillis() + 60 * 60_000L), null)
    }

    fun apagarDormir() {
        trabajoDormir?.cancel(); trabajoDormir = null
        _dormirEn.value = null; _dormirCanciones.value = null
        volTimer = 1f
        player.pauseAtEndOfMediaItems = false
        aviso("Temporizador apagado.")
    }

    fun cierreAtendido() { _cerrarApp.value = false }

    private fun iniciarDormir(finFijo: Long?, canciones: Int?) {
        trabajoDormir?.cancel()
        volTimer = 1f
        val p0 = player
        p0.pauseAtEndOfMediaItems = false
        _dormirCanciones.value = canciones
        trabajoDormir = viewModelScope.launch(seguro) {
            var restantes = canciones ?: 0
            var idAnterior = p0.currentMediaItem?.mediaId
            while (isActive) {
                val p = player
                val a = prefs.ajustes.value
                val ahora = System.currentTimeMillis()
                val restanteMs: Long = if (finFijo != null) finFijo - ahora else {
                    val id = p.currentMediaItem?.mediaId
                    if (id != idAnterior) { idAnterior = id; restantes--; _dormirCanciones.value = restantes.coerceAtLeast(0) }
                    val enTele = Transmision.activa
                    // en la última canción, el reproductor se detiene solo al terminarla (en la tele se pausa al llegar al final)
                    p.pauseAtEndOfMediaItems = restantes <= 1 && !enTele
                    if (restantes <= 0) 0L else {
                        val vel = if (enTele) 1f else p.playbackParameters.speed.coerceAtLeast(.1f)
                        val durAhora = if (enTele) Transmision.estado.value.duracionMs else p.duration
                        var r = ((durAhora.coerceAtLeast(0) - posicionAhora()) / vel).toLong().coerceAtLeast(0)
                        if (enTele && restantes == 1 && durAhora > 0 && r < 700) r = 0
                        for (k in 1 until restantes) {
                            val idx = p.currentMediaItemIndex + k
                            if (idx >= p.mediaItemCount) break
                            val mid = p.getMediaItemAt(idx).mediaId
                            r += ((biblio.estado.value.canciones.firstOrNull { it.id == mid }?.duracionMs ?: 0L) / vel).toLong()
                        }
                        // ya terminó la última (quedó en pausa al final)
                        if (!enTele && restantes == 1 && !p.isPlaying && p.duration > 0 && p.duration - p.currentPosition < 600) 0L else r
                    }
                }
                _dormirEn.value = ahora + restanteMs.coerceAtLeast(0)
                val fade = a.desvanecerSeg * 1000L
                volTimer = if (a.desvanecer && restanteMs < fade && fade > 0) curvaDormir(restanteMs.toFloat() / fade, a.volumenFinal) else 1f
                if (restanteMs <= 0) {
                    val enTele = Transmision.activa
                    when (a.alTerminar) {
                        AlTerminar.PAUSAR -> { pausar(); if (enTele) regresarVolumenTele() else volTimer = 1f }
                        AlTerminar.CERRAR -> { pausar(); if (enTele) regresarVolumenTele() else volTimer = 1f; _cerrarApp.value = true }
                        AlTerminar.BAJITO -> volTimer = a.volumenFinal.coerceAtLeast(.05f)
                    }
                    p.pauseAtEndOfMediaItems = false
                    _dormirEn.value = null; _dormirCanciones.value = null
                    trabajoDormir = null
                    break
                }
                delay(200)
            }
        }
    }

    /**
     * Cómo baja el volumen al dormir. [f] = lo que falta del desvanecido (1 = empieza, 0 = termina).
     * Baja en decibeles parejos de principio a fin: todo el tiempo que elegiste se oye bajar poquito a poquito,
     * en lugar de casi no cambiar al principio y desplomarse al final.
     */
    internal fun curvaDormir(f: Float, volumenFinal: Float): Float {
        val k = (1f - f.coerceIn(0f, 1f))
        val finalDb = if (volumenFinal <= .001f) -58f else 20f * kotlin.math.log10(volumenFinal)
        if (k >= 1f) return volumenFinal.coerceAtLeast(0f)
        val db = finalDb * k
        return 10f.pow(db / 20f)
    }

    /** Ya en pausa, el aparato regresa a tu volumen (con calma, para que no se oiga un brinco). */
    private fun regresarVolumenTele() = viewModelScope.launch(seguro) { delay(1500); volTimer = 1f }

    // ───────────── volumen: temporizador + transición suave entre canciones ─────────────
    private fun mezclarVolumen() = viewModelScope.launch(seguro) {
        while (isActive) {
            val p = player
            val a = prefs.ajustes.value
            if (Transmision.activa) {
                // suena en la tele: el temporizador le baja el volumen a la tele poco a poco
                Transmision.atenuar(volTimer)
                delay(120)
                continue
            }
            var vt = 1f
            if (a.transicionSeg > 0 && p.isPlaying) {
                val t = a.transicionSeg * 1000L
                val pos = p.currentPosition; val dur = p.duration
                if (dur > 0 && p.hasNextMediaItem() && dur - pos < t) vt = curvaDormir(((dur - pos).toFloat() / t).coerceIn(0f, 1f), 0f)
                if (pos < t / 2) vt = minOf(vt, curvaDormir((pos.toFloat() / (t / 2)).coerceIn(0f, 1f), .02f))
            }
            val v = (volTimer * vt).coerceIn(0f, 1f)
            // el oído mide en decibeles: el cambio se aplica cuando se nota (≥ 0.25 dB), no por pasos fijos
            val antes = p.volume
            if (v != antes && (v == 0f || antes == 0f || kotlin.math.abs(20 * kotlin.math.log10(v / antes)) > .25f)) p.volume = v
            delay(if (volTimer < 1f || vt < 1f) 35 else 90)
        }
    }

    /** Abre el panel de efectos de sonido del celular (en Samsung: Dolby Atmos, ecualizador, Adapt Sound). */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun abrirEfectosDelSistema(actividad: android.app.Activity): Boolean {
        val i = android.content.Intent(android.media.audiofx.AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
            .putExtra(android.media.audiofx.AudioEffect.EXTRA_AUDIO_SESSION, player.audioSessionId)
            .putExtra(android.media.audiofx.AudioEffect.EXTRA_PACKAGE_NAME, actividad.packageName)
            .putExtra(android.media.audiofx.AudioEffect.EXTRA_CONTENT_TYPE, android.media.audiofx.AudioEffect.CONTENT_TYPE_MUSIC)
        return runCatching { actividad.startActivityForResult(i, 77); true }.getOrDefault(false)
    }

    // ───────────── canciones y carpetas ─────────────
    fun favorita(id: String) = viewModelScope.launch(seguro) { biblio.alternarFavorita(id) }
    fun borrarCancion(id: String) = viewModelScope.launch(seguro) { borrarCancionSilencio(id); refrescar(); aviso("Canción borrada de tu app.") }

    private suspend fun borrarCancionSilencio(id: String) {
        // se quita del reproductor y de la cola (todas las veces que aparezca)
        val p = player
        for (i in p.mediaItemCount - 1 downTo 0) if (p.getMediaItemAt(i).mediaId == id) p.removeMediaItem(i)
        if (idEnKaraoke == id) idEnKaraoke = null
        // y todo lo que se había preparado para ella: karaoke y traducción
        withContext(Dispatchers.IO) { SeparadorVoz.borrar(getApplication(), id); archivoTraduccion(id).delete() }
        _karaokeListos.value = _karaokeListos.value - id
        withContext(Dispatchers.IO) { AdnCancion.archivo(getApplication(), id).delete() }
        biblio.borrarCancion(id)
    }
    fun editarDatos(id: String, t: String, a: String) = viewModelScope.launch(seguro) { biblio.editarDatos(id, t, a); aviso("Datos actualizados.") }
    /** Corrige el nombre y vuelve a buscar la letra con él. */
    fun buscarConNombre(id: String, t: String, a: String) = viewModelScope.launch(seguro) { biblio.editarDatos(id, t, a); buscarLetra(id) }

    fun crearCarpeta(n: String, color: Long, emoji: String, conCanciones: List<String> = emptyList()) = viewModelScope.launch(seguro) {
        val c = biblio.crearCarpeta(n, color, emoji)
        if (conCanciones.isNotEmpty()) biblio.agregarACarpeta(c.id, conCanciones)
        aviso("Carpeta «${c.nombre}» creada.")
    }
    fun editarCarpeta(id: String, n: String, color: Long, emoji: String) = viewModelScope.launch(seguro) { biblio.editarCarpeta(id, n, color, emoji) }
    fun portadaCarpeta(id: String, uri: Uri?) = viewModelScope.launch(seguro) { biblio.portadaCarpeta(id, uri) }

    // ───────────── portadas vivas de las carpetas ─────────────
    private val _preparandoVideo = MutableStateFlow<Float?>(null)
    /** Avance (0 a 1) mientras el celular recorta el video de una portada; null si no está trabajando. */
    val preparandoVideo: StateFlow<Float?> = _preparandoVideo.asStateFlow()

    fun fotoCarpeta(id: String, uri: Uri, escala: Float, x: Float, y: Float) = viewModelScope.launch(seguro) {
        biblio.portadaCarpeta(id, uri, escala, x, y); aviso("Portada lista.")
    }
    fun encuadreCarpeta(id: String, escala: Float, x: Float, y: Float) = viewModelScope.launch(seguro) { biblio.encuadreCarpeta(id, escala, x, y) }
    fun quitarPortada(id: String) = viewModelScope.launch(seguro) { biblio.portadaCarpeta(id, null) }
    fun formaCarpeta(id: String, forma: Int) = viewModelScope.launch(seguro) { biblio.formaCarpeta(id, forma) }
    fun videoCarpeta(id: String, uri: Uri, inicioMs: Long, finMs: Long, escala: Float, x: Float, y: Float, alTerminar: (Boolean) -> Unit) =
        viewModelScope.launch(seguro) {
            _preparandoVideo.value = 0f
            val archivo = RecortarVideo.cortar(getApplication(), uri, inicioMs, finMs) { _preparandoVideo.value = it }
            if (archivo != null) {
                biblio.videoCarpeta(id, archivo, escala, x, y)
                archivo.delete()
                aviso("¡Tu carpeta cobró vida!")
            } else aviso("No se pudo preparar ese video. Prueba con otro momento u otro video.")
            _preparandoVideo.value = null
            alTerminar(archivo != null)
        }
    fun borrarCarpeta(id: String) = viewModelScope.launch(seguro) {
        biblio.borrarCarpeta(id); regresar(); aviso("Carpeta borrada. Tus canciones siguen en tu app y en sus géneros.")
    }
    fun moverCarpeta(id: String, d: Int) = viewModelScope.launch(seguro) { biblio.moverCarpeta(id, d) }

    /** Trae canciones a una carpeta tuya. Copiar = también aparecen aquí (el archivo no se duplica). Mover = salen de tus otras carpetas. */
    fun traerACarpeta(destino: Carpeta, ids: List<String>, mover: Boolean, origenes: Set<String>) = viewModelScope.launch(seguro) {
        if (ids.isEmpty()) return@launch
        biblio.agregarACarpeta(destino.id, ids)
        var salieron = 0
        if (mover) {
            val mias = biblio.estado.value.carpetas.filter { it.id != destino.id }
            // por carpeta: salen de las carpetas que elegiste (si son tuyas); por canción: de todas tus otras carpetas
            val de = if (origenes.isNotEmpty()) mias.filter { it.id in origenes } else mias
            for (c in de) for (id in ids) if (id in c.canciones) { biblio.quitarDeCarpeta(c.id, id); salieron++ }
        }
        aviso((if (mover) "Movidas a «${destino.nombre}»: " else "Copiadas a «${destino.nombre}»: ") + plural(ids.size, "canción", "canciones") +
            if (mover && salieron == 0) ". (Venían de carpetas automáticas: ahí siguen, porque Jubi las arma sola.)" else ".")
    }

    /** Borra una carpeta y sus canciones; las que también están en otra carpeta tuya se salvan. */
    fun borrarCarpetaConCanciones(id: String) = viewModelScope.launch(seguro) {
        val e = biblio.estado.value
        val carpeta = e.carpetas.firstOrNull { it.id == id } ?: return@launch
        val borrar = carpeta.canciones.filter { cid -> e.carpetas.none { it.id != id && cid in it.canciones } }
        biblio.borrarCarpeta(id)
        for (cid in borrar) borrarCancionSilencio(cid)
        refrescar(); regresar()
        aviso("Carpeta borrada con ${plural(borrar.size, "canción", "canciones")}." + if (borrar.size < carpeta.canciones.size) " Las que estaban en otras carpetas tuyas se salvaron." else "")
    }
    fun agregarACarpeta(carpeta: Carpeta, ids: List<String>) = viewModelScope.launch(seguro) {
        biblio.agregarACarpeta(carpeta.id, ids); aviso("Agregada a «${carpeta.nombre}».")
    }
    fun quitarDeCarpeta(carpetaId: String, id: String) = viewModelScope.launch(seguro) { biblio.quitarDeCarpeta(carpetaId, id) }
    fun moverEnCarpeta(carpetaId: String, id: String, d: Int) = viewModelScope.launch(seguro) {
        // para acomodar a mano, la carpeta pasa a «Como las acomodé» (y se mueve sobre lo que ves en pantalla)
        if (ordenDe(carpetaId) != OrdenCanciones.MANUAL) {
            val vista = cancionesDe(carpetaId, biblio.estado.value).map { it.id }
            biblio.reacomodarCarpeta(carpetaId, vista)
            prefs.cambiar { a -> a.copy(ordenCarpetas = a.ordenCarpetas + (carpetaId to OrdenCanciones.MANUAL)) }
            aviso("Esta carpeta pasó a «Como las acomodé» para que la ordenes a tu gusto.")
        }
        biblio.moverEnCarpeta(carpetaId, id, d)
    }

    /** Canciones de una carpeta (normal o automática), con tus cambios a mano y en el orden que elegiste. */
    fun cancionesDe(id: String, e: EstadoBiblioteca): List<Cancion> = ordenar(cancionesSinOrden(id, e), ordenDe(id))

    // ───────────── orden de las canciones en cada carpeta ─────────────
    /** Las que tienen su propio orden por naturaleza (las más escuchadas, las recientes y las mezclas) no se reordenan. */
    fun sePuedeOrdenar(id: String) = !(id == Especial.MAS || id == Especial.RECIENTES || id.startsWith(Especial.MEZCLA) || id.startsWith(Especial.PROPIA))
    fun ordenDe(id: String, a: Ajustes = ajustes.value): OrdenCanciones =
        if (!sePuedeOrdenar(id)) OrdenCanciones.MANUAL else a.ordenCarpetas[id] ?: a.ordenTodas
    private val comparaNombres by lazy { java.text.Collator.getInstance(java.util.Locale("es", "MX")).apply { strength = java.text.Collator.PRIMARY } }
    fun ordenar(lista: List<Cancion>, o: OrdenCanciones): List<Cancion> = when (o) {
        OrdenCanciones.MANUAL -> lista
        OrdenCanciones.AZ -> lista.sortedWith { x, y -> comparaNombres.compare(x.titulo.trim(), y.titulo.trim()).takeIf { it != 0 } ?: comparaNombres.compare(x.artista, y.artista) }
        OrdenCanciones.ZA -> lista.sortedWith { x, y -> comparaNombres.compare(y.titulo.trim(), x.titulo.trim()).takeIf { it != 0 } ?: comparaNombres.compare(y.artista, x.artista) }
        OrdenCanciones.NUEVAS -> lista.sortedByDescending { it.agregadaEn }
        OrdenCanciones.VIEJAS -> lista.sortedBy { it.agregadaEn }
    }
    /** [donde] = carpetas elegidas; null = todas (y las que crees después nacen así). */
    fun cambiarOrden(o: OrdenCanciones, donde: Set<String>?) = prefs.cambiar { a ->
        if (donde == null) a.copy(ordenTodas = o, ordenCarpetas = emptyMap())
        else a.copy(ordenCarpetas = a.ordenCarpetas + donde.associateWith { o })
    }.also {
        aviso(when {
            donde == null -> "Listo: todas tus carpetas (y las nuevas) en «${nombreOrden(o)}»."
            donde.size == 1 -> "Ordenada: ${nombreOrden(o)}."
            else -> "Listo: ${donde.size} carpetas en «${nombreOrden(o)}»."
        })
    }

    private fun cancionesSinOrden(id: String, e: EstadoBiblioteca): List<Cancion> {
        if (Especial.ajustable(id)) return Organizador.conTusCambios(id, sugeridasDe(id, e), e.canciones, _org.value)
        if (id == Especial.ACOMODAR) {
            val fuera = _org.value.fuera[id].orEmpty()
            return sugeridasDe(id, e).filter { it.id !in fuera }
        }
        return sugeridasDe(id, e)
    }

    /** Lo que Jubi pondría sola (sin tus cambios a mano). */
    fun sugeridasDe(id: String, e: EstadoBiblioteca): List<Cancion> {
        val todas = e.canciones
        val m = _org.value
        when {
            id == Especial.ACOMODAR -> {
                val acomodadas = e.carpetas.flatMap { it.canciones }.toSet()
                return todas.filter { it.id !in acomodadas }.sortedByDescending { it.agregadaEn }
            }
            id == Especial.SIN_GENERO -> return todas.filter { Organizador.generoDe(it, m) == null }.sortedBy { it.artista.lowercase() }
            id == Especial.KARAOKE -> { val listos = _karaokeListos.value; return todas.filter { it.id in listos }.sortedBy { it.titulo.lowercase() } }
            id.startsWith(Especial.ARTISTA) -> {
                val k = Organizador.clave(id.removePrefix(Especial.ARTISTA))
                return todas.filter { c -> Organizador.artistasDe(c).any { Organizador.clave(it) == k } }.sortedBy { it.titulo.lowercase() }
            }
            id.startsWith(Especial.GENERO) -> {
                val g = runCatching { Genero.valueOf(id.removePrefix(Especial.GENERO)) }.getOrNull() ?: return emptyList()
                return todas.filter { Organizador.generoDe(it, m) == g }.sortedBy { it.artista.lowercase() }
            }
            id.startsWith(Especial.MEZCLA) -> {
                val x = runCatching { Mezcla.valueOf(id.removePrefix(Especial.MEZCLA)) }.getOrNull() ?: return emptyList()
                return Organizador.mezcla(x, todas, m)
            }
            id.startsWith(Especial.PROPIA) -> {
                val p = m.propias.firstOrNull { it.id == id.removePrefix(Especial.PROPIA) } ?: return emptyList()
                return Organizador.mezclaPropia(p, todas, m)
            }
        }
        return when (id) {
            Especial.TODAS -> todas.sortedBy { it.titulo.lowercase() }
            Especial.FAVORITAS -> todas.filter { it.favorita }.sortedBy { it.titulo.lowercase() }
            Especial.MAS -> todas.filter { it.vecesEscuchada > 0 || it.msEscuchado > 0 }
                .sortedWith(compareByDescending<Cancion> { it.msEscuchado }.thenByDescending { it.vecesEscuchada }).take(20)
            Especial.RECIENTES -> todas.sortedByDescending { it.agregadaEn }.take(50)
            Especial.VIDEOS -> todas.filter { it.esVideo }.sortedBy { it.titulo.lowercase() }
            else -> {
                val porId = todas.associateBy { it.id }
                e.carpetas.firstOrNull { it.id == id }?.canciones?.mapNotNull { porId[it] } ?: emptyList()
            }
        }
    }

    override fun onCleared() {
        // la fiesta sigue sin la pantalla: lee la letra del disco
        com.vidayretiroconh.jubimusica.fiesta.Fiesta.extraDe = null
        if (!demoActivo) com.vidayretiroconh.jubimusica.playback.Recuerdo.guardar(getApplication(), player, ya = true)
        Transmision.alCambiarCancion = null
        Transmision.alTerminar = null
        guardarTiempo()
        player.removeListener(oyente)
        super.onCleared()
    }
}

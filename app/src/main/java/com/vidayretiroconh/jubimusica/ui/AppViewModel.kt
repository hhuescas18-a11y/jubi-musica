package com.vidayretiroconh.jubimusica.ui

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
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.data.Carpeta
import com.vidayretiroconh.jubimusica.data.EstadoBiblioteca
import com.vidayretiroconh.jubimusica.data.EstadoLetra
import com.vidayretiroconh.jubimusica.data.Letra
import com.vidayretiroconh.jubimusica.data.Lrc
import com.vidayretiroconh.jubimusica.data.ResultadoLetra
import com.vidayretiroconh.jubimusica.playback.Reproductor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import com.vidayretiroconh.jubimusica.data.RecortarVideo
import com.vidayretiroconh.jubimusica.data.Traductor
import com.vidayretiroconh.jubimusica.data.SeparadorVoz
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
    /** Acomodar la portada de una carpeta (foto o video nuevos, o la que ya tiene). */
    data class EditarPortada(val carpetaId: String, val uri: String, val esVideo: Boolean) : Pantalla()
}

/** Carpetas automáticas (no se pueden borrar). */
object Especial {
    const val TODAS = "@todas"
    const val FAVORITAS = "@favoritas"
    const val MAS = "@mas"
    const val RECIENTES = "@recientes"
    const val VIDEOS = "@videos"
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
data class EstadoKaraoke(val preparando: String? = null, val etapa: String = "", val avance: Float = 0f, val pendientes: Int = 0)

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
    val importando: StateFlow<ProgresoImportacion?> = _importando.asStateFlow()

    private val _dormirEn = MutableStateFlow<Long?>(null) // hora (ms) en que se apaga
    val dormirEn: StateFlow<Long?> = _dormirEn.asStateFlow()
    private var trabajoDormir: Job? = null
    @Volatile private var volTimer = 1f // se declara antes del init: el mezclador de volumen lo usa desde el arranque

    private val player get() = Reproductor.obtener(getApplication())

    // ── Karaoke (se declara antes del init: el oyente del reproductor lo usa) ──
    private val _karaokeEncendido = MutableStateFlow(false)
    val karaokeEncendido: StateFlow<Boolean> = _karaokeEncendido.asStateFlow()
    private val _karaoke = MutableStateFlow(EstadoKaraoke())
    val karaoke: StateFlow<EstadoKaraoke> = _karaoke.asStateFlow()
    private val _karaokeListos = MutableStateFlow<Set<String>>(emptySet())
    /** Canciones que ya tienen su karaoke preparado. */
    val karaokeListos: StateFlow<Set<String>> = _karaokeListos.asStateFlow()
    private var idEnKaraoke: String? = null
    private val colaKaraoke = ArrayDeque<String>()
    private var trabajoKaraoke: Job? = null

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
    private val seguro = kotlinx.coroutines.CoroutineExceptionHandler { _, e ->
        android.util.Log.w("Jubi", "Falla atrapada", e)
        _mensaje.value = "Algo no salió como esperaba. Inténtalo otra vez."
    }
    private var idSonando: String? = null
    private val oyente = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = refrescar()
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId ?: return
            val antes = idSonando
            idSonando = id
            // al cambiar a la versión karaoke (o regresar) es la misma canción: no cuenta como «otra escucha»
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED && id == antes) return
            viewModelScope.launch(seguro) { biblio.sumarEscucha(id) }
            if (_karaokeEncendido.value) viewModelScope.launch(seguro) { aplicarKaraoke() }
        }
    }

    init {
        pila += if (prefs.ajustes.value.bienvenidaHecha && prefs.ajustes.value.raiz != null) Pantalla.Inicio else Pantalla.Bienvenida
        viewModelScope.launch(seguro) { biblio.cargar() }
        player.addListener(oyente)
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
                if (p.isPlaying) {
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

    // ───────────── karaoke con IA ─────────────
    fun refrescarKaraokeListos() {
        if (demoActivo) return
        viewModelScope.launch(Dispatchers.IO + seguro) {
            val ids = SeparadorVoz.carpeta(getApplication()).listFiles { f -> f.name.endsWith(".wav") }?.map { it.name.removeSuffix(".wav") }?.toSet() ?: emptySet()
            _karaokeListos.value = ids
        }
    }

    /** Prepara el karaoke de una o varias canciones, una tras otra (aunque cierres el reproductor). */
    fun prepararKaraoke(ids: List<String>) {
        ids.filter { it !in _karaokeListos.value && it !in colaKaraoke && it != _karaoke.value.preparando }.forEach { colaKaraoke.addLast(it) }
        _karaoke.value = _karaoke.value.copy(pendientes = colaKaraoke.size)
        if (trabajoKaraoke?.isActive == true) return
        trabajoKaraoke = viewModelScope.launch(seguro) {
            while (colaKaraoke.isNotEmpty()) {
                val id = colaKaraoke.removeFirst()
                val c = biblio.estado.value.canciones.firstOrNull { it.id == id } ?: continue
                _karaoke.value = EstadoKaraoke(id, "Empezando", 0f, colaKaraoke.size)
                val error = SeparadorVoz.preparar(getApplication(), c.mediaUri, id, doble = prefs.ajustes.value.karaokeMaxima) { etapa, f ->
                    _karaoke.value = EstadoKaraoke(id, etapa, f, colaKaraoke.size)
                }
                if (error != null) aviso("«${c.titulo}»: $error")
                else {
                    _karaokeListos.value = _karaokeListos.value + id
                    if (cancionActual()?.id == id) { _karaokeEncendido.value = true; aplicarKaraoke(); aviso("¡Karaoke listo! Mueve las barras de voz y música.") }
                }
            }
            _karaoke.value = EstadoKaraoke()
        }
    }

    /** Solo para las fotos de revisión. */
    fun demoKaraoke(estado: EstadoKaraoke) { _karaoke.value = estado }

    fun cancelarKaraoke() {
        colaKaraoke.clear(); trabajoKaraoke?.cancel(); trabajoKaraoke = null; _karaoke.value = EstadoKaraoke()
    }

    fun alternarKaraoke(encender: Boolean) {
        _karaokeEncendido.value = encender
        aplicarKaraoke()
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
    fun saltarA(indice: Int) { runCatching { player.seekTo(indice, 0) }; refrescar() }

    /** Empieza una canción en un momento exacto (para «buscar por letra» y las historias). */
    fun tocarDesde(c: Cancion, ms: Long, abrir: Boolean = true) {
        Reproductor.tocar(getApplication(), listOf(c), 0)
        player.seekTo(0, ms.coerceAtLeast(0))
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
    }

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
                _importando.value = ProgresoImportacion(hecho, total, nombre, "Guardando en tu celular")
            }
            if (aCarpeta != null && !aCarpeta.startsWith("@") && r.agregadas.isNotEmpty()) {
                biblio.agregarACarpeta(aCarpeta, r.agregadas.map { it.id })
            }
            val partes = buildList {
                if (r.agregadas.isNotEmpty()) add(if (r.agregadas.size == 1) "Se agregó 1 canción" else "Se agregaron ${r.agregadas.size} canciones")
                if (r.repetidas > 0) add(if (r.repetidas == 1) "1 ya estaba en tu app" else "${r.repetidas} ya estaban en tu app")
                if (r.fallidas.isNotEmpty()) add("${r.fallidas.size} no se pudieron leer")
            }
            aviso(partes.joinToString(" · ").ifBlank { "No se agregó nada." })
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
        if (!silencioso) aviso(
            when (r) {
                is ResultadoLetra.Sincronizada -> "¡Letra encontrada y sincronizada!"
                is ResultadoLetra.Simple -> "Encontré la letra, pero sin tiempos. Puedes sincronizarla tú con «Toca al ritmo»."
                ResultadoLetra.NoEncontrada -> "No encontré la letra. Puedes pegarla y sincronizarla con «Toca al ritmo»."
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
        Reproductor.tocar(getApplication(), lista, i, aleatorio)
        refrescar()
        if (abrir && pila.lastOrNull() != Pantalla.Reproduciendo) ir(Pantalla.Reproduciendo)
    }

    fun playPausa() {
        if (trabajoDormir == null && volTimer < 1f) volTimer = 1f // se quita el «seguir bajito»
        val p = player
        if (p.mediaItemCount == 0) return
        if (p.playbackState == Player.STATE_ENDED) p.seekTo(0, 0)
        if (p.isPlaying) p.pause() else { p.prepare(); p.play() }
    }
    fun siguiente() = player.seekToNext()
    fun anterior() = player.seekToPrevious()
    fun irA(ms: Long) {
        player.seekTo(ms.coerceAtLeast(0))
        _repro.value = _repro.value.copy(posicionMs = ms)
        if (!player.isPlaying) { player.prepare(); player.play() }
    }
    fun saltar(deltaMs: Long) = irA(player.currentPosition + deltaMs)
    fun alternarAleatorio() { player.shuffleModeEnabled = !player.shuffleModeEnabled }
    fun alternarRepetir() {
        player.repeatMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }
    fun posicionAhora(): Long = player.currentPosition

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
    fun pausar() = player.pause()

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
                    // en la última canción, el reproductor se detiene solo al terminarla
                    p.pauseAtEndOfMediaItems = restantes <= 1
                    if (restantes <= 0) 0L else {
                        val vel = p.playbackParameters.speed.coerceAtLeast(.1f)
                        var r = ((p.duration.coerceAtLeast(0) - p.currentPosition) / vel).toLong().coerceAtLeast(0)
                        for (k in 1 until restantes) {
                            val idx = p.currentMediaItemIndex + k
                            if (idx >= p.mediaItemCount) break
                            val mid = p.getMediaItemAt(idx).mediaId
                            r += ((biblio.estado.value.canciones.firstOrNull { it.id == mid }?.duracionMs ?: 0L) / vel).toLong()
                        }
                        // ya terminó la última (quedó en pausa al final)
                        if (restantes == 1 && !p.isPlaying && p.duration > 0 && p.duration - p.currentPosition < 600) 0L else r
                    }
                }
                _dormirEn.value = ahora + restanteMs.coerceAtLeast(0)
                val fade = a.desvanecerSeg * 1000L
                volTimer = if (a.desvanecer && restanteMs < fade && fade > 0) curvaDormir(restanteMs.toFloat() / fade, a.volumenFinal) else 1f
                if (restanteMs <= 0) {
                    when (a.alTerminar) {
                        AlTerminar.PAUSAR -> { p.pause(); volTimer = 1f }
                        AlTerminar.CERRAR -> { p.pause(); volTimer = 1f; _cerrarApp.value = true }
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

    // ───────────── volumen: temporizador + transición suave entre canciones ─────────────
    private fun mezclarVolumen() = viewModelScope.launch(seguro) {
        while (isActive) {
            val p = player
            val a = prefs.ajustes.value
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
    fun borrarCancion(id: String) = viewModelScope.launch(seguro) {
        // se quita del reproductor y de la cola (todas las veces que aparezca)
        val p = player
        for (i in p.mediaItemCount - 1 downTo 0) if (p.getMediaItemAt(i).mediaId == id) p.removeMediaItem(i)
        if (idEnKaraoke == id) idEnKaraoke = null
        // y todo lo que se había preparado para ella: karaoke y traducción
        withContext(Dispatchers.IO) { SeparadorVoz.borrar(getApplication(), id); archivoTraduccion(id).delete() }
        _karaokeListos.value = _karaokeListos.value - id
        biblio.borrarCancion(id); refrescar(); aviso("Canción borrada de tu app.")
    }
    fun editarDatos(id: String, t: String, a: String) = viewModelScope.launch(seguro) { biblio.editarDatos(id, t, a); aviso("Datos actualizados.") }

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
        biblio.borrarCarpeta(id); regresar(); aviso("Carpeta borrada. Tus canciones siguen en «Todas mis canciones».")
    }
    fun moverCarpeta(id: String, d: Int) = viewModelScope.launch(seguro) { biblio.moverCarpeta(id, d) }
    fun agregarACarpeta(carpeta: Carpeta, ids: List<String>) = viewModelScope.launch(seguro) {
        biblio.agregarACarpeta(carpeta.id, ids); aviso("Agregada a «${carpeta.nombre}».")
    }
    fun quitarDeCarpeta(carpetaId: String, id: String) = viewModelScope.launch(seguro) { biblio.quitarDeCarpeta(carpetaId, id) }
    fun moverEnCarpeta(carpetaId: String, id: String, d: Int) = viewModelScope.launch(seguro) { biblio.moverEnCarpeta(carpetaId, id, d) }

    /** Canciones de una carpeta (normal o automática). */
    fun cancionesDe(id: String, e: EstadoBiblioteca): List<Cancion> {
        val todas = e.canciones
        return when (id) {
            Especial.TODAS -> todas.sortedBy { it.titulo.lowercase() }
            Especial.FAVORITAS -> todas.filter { it.favorita }.sortedBy { it.titulo.lowercase() }
            Especial.MAS -> todas.filter { it.vecesEscuchada > 0 || it.msEscuchado > 0 }
                .sortedWith(compareByDescending<Cancion> { it.msEscuchado }.thenByDescending { it.vecesEscuchada }).take(100)
            Especial.RECIENTES -> todas.sortedByDescending { it.agregadaEn }.take(50)
            Especial.VIDEOS -> todas.filter { it.esVideo }.sortedBy { it.titulo.lowercase() }
            else -> {
                val porId = todas.associateBy { it.id }
                e.carpetas.firstOrNull { it.id == id }?.canciones?.mapNotNull { porId[it] } ?: emptyList()
            }
        }
    }

    override fun onCleared() {
        guardarTiempo()
        player.removeListener(oyente)
        super.onCleared()
    }
}

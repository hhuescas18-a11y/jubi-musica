package com.vidayretiroconh.jubimusica.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.Normalizer
import java.util.UUID
import kotlin.math.abs

data class EstadoBiblioteca(
    val canciones: List<Cancion> = emptyList(),
    val carpetas: List<Carpeta> = emptyList(),
    val lista: Boolean = false,
    /** Portadas (foto o video y su encuadre) de las carpetas automáticas: Favoritas, Las que más escucho… */
    val especiales: Map<String, Carpeta> = emptyMap(),
) {
    /** La apariencia de cualquier carpeta, normal o automática. */
    fun apariencia(id: String): Carpeta? = if (id.startsWith("@")) especiales[id] else carpetas.firstOrNull { it.id == id }
}

data class ResultadoImportacion(
    val agregadas: List<Cancion>,
    val repetidas: Int,
    val fallidas: List<String>,
    /** Canciones que suenan IGUAL a una que ya tienes (aunque se llamen distinto): el usuario decide. */
    val dudosas: List<Dudosa> = emptyList(),
)

/** Una canción nueva que parece repetida (misma grabación) de [existenteId]. */
data class Dudosa(
    val uri: String,
    val nombreArchivo: String,
    val titulo: String,
    val artista: String,
    val duracionMs: Long,
    val esVideo: Boolean,
    val existenteId: String,
    val parecido: Float,
    /** Cuánto está recorrida la que ya tienes respecto a la nueva (para afinar la letra si se cambia). */
    val desfaseMs: Long,
)

/**
 * La biblioteca vive en la carpeta que el usuario eligió:
 *
 *   <su carpeta>/
 *     canciones/<Artista - Título>/original.mp3 · letra.lrc · portada.jpg · info.json
 *     portadas-carpetas/<id>.jpg
 *     biblioteca.json        ← carpetas, colores y qué canciones lleva cada una
 *
 * Así, si se desinstala la app o se cambia de celular, todo se recupera eligiendo
 * la misma carpeta. Además se guarda un índice rápido dentro de la app.
 */
class Biblioteca(private val ctx: Context, private val prefs: Preferencias) {
    private val cr = ctx.contentResolver
    private val mutex = Mutex()
    private val _estado = MutableStateFlow(EstadoBiblioteca())
    val estado: StateFlow<EstadoBiblioteca> = _estado.asStateFlow()

    private val indiceLocal = File(ctx.filesDir, "indice.json")

    private val tree: Uri? get() = prefs.ajustes.value.raiz?.let(Uri::parse)

    /** Solo para las fotos automáticas de revisión: llena la biblioteca con datos de ejemplo. */
    fun demo(canciones: List<Cancion>, carpetas: List<Carpeta>, especiales: Map<String, Carpeta> = emptyMap()) {
        _estado.value = EstadoBiblioteca(canciones, carpetas, lista = true, especiales = especiales)
    }

    // ───────────────────────── arranque y restauración ─────────────────────────

    suspend fun cargar() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val t = tree
            if (t == null) { _estado.value = EstadoBiblioteca(lista = true); return@withLock }
            val desdeIndice = leerIndiceLocal(t.toString())
            if (desdeIndice != null && desdeIndice.canciones.isNotEmpty()) {
                _estado.value = desdeIndice.copy(lista = true)
            } else {
                // si se perdió el permiso de la carpeta (o ya no existe), la app abre vacía en vez de cerrarse
                _estado.value = runCatching { restaurarSinCandado(t) }.getOrElse { EstadoBiblioteca() }.copy(lista = true)
                runCatching { guardarSinCandado() }
            }
        }
    }

    /** El usuario eligió (o volvió a elegir) la carpeta de su música. */
    suspend fun usarCarpeta(nueva: Uri) = withContext(Dispatchers.IO) {
        cr.takePersistableUriPermission(
            nueva, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        prefs.cambiar { it.copy(raiz = nueva.toString()) }
        mutex.withLock {
            val r = Saf.raiz(nueva)
            Saf.carpeta(cr, nueva, r, CANCIONES)
            Saf.carpeta(cr, nueva, r, PORTADAS)
            _estado.value = restaurarSinCandado(nueva).copy(lista = true)
            guardarSinCandado()
        }
    }

    /** Vuelve a leer todo desde la carpeta (sirve si se copiaron canciones a mano). */
    suspend fun reconstruir() = withContext(Dispatchers.IO) {
        val t = tree ?: return@withContext
        mutex.withLock {
            _estado.value = restaurarSinCandado(t).copy(lista = true)
            guardarSinCandado()
        }
    }

    private fun restaurarSinCandado(t: Uri): EstadoBiblioteca {
        val raiz = Saf.raiz(t)
        val dirCanciones = Saf.carpeta(cr, t, raiz, CANCIONES)
        val canciones = mutableListOf<Cancion>()
        for (dir in Saf.hijos(cr, t, dirCanciones).filter { it.esCarpeta }) {
            runCatching { leerPaquete(t, dir) }.getOrNull()?.let { canciones += it }
        }
        // Carpetas del usuario
        val dirPortadas = Saf.carpeta(cr, t, raiz, PORTADAS)
        val portadas = Saf.hijos(cr, t, dirPortadas).associateBy { it.nombre }
        val ids = canciones.map { it.id }.toSet()
        val json = Saf.buscar(cr, t, raiz, BIBLIOTECA)?.let { Saf.leerTexto(cr, it.uri) }
            ?.let { runCatching { JSONObject(it) }.getOrNull() }
        fun leerLista(clave: String): List<Carpeta> = runCatching {
            val arr = json?.optJSONArray(clave) ?: JSONArray()
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val c = Carpeta.desde(o)
                c.copy(
                    canciones = c.canciones.filter { it in ids },
                    portadaUri = o.optStringONull("portadaArchivo")?.let { portadas[it]?.uri?.toString() },
                    videoUri = o.optStringONull("videoArchivo")?.let { portadas[it]?.uri?.toString() },
                )
            }
        }.getOrDefault(emptyList())
        val carpetas = leerLista("carpetas")
        val especiales = leerLista("especiales").associateBy { it.id }
        return EstadoBiblioteca(canciones.sortedByDescending { it.agregadaEn }, carpetas.sortedBy { it.orden }, especiales = especiales)
    }

    private fun leerPaquete(t: Uri, dir: Saf.Hijo): Cancion? {
        val archivos = Saf.hijos(cr, t, dir.uri).associateBy { it.nombre }
        val info = archivos[INFO]?.let { Saf.leerTexto(cr, it.uri) }?.let { JSONObject(it) }
        val media = info?.optString("archivo")?.let { archivos[it] }
            ?: archivos.values.firstOrNull { it.nombre.startsWith("original.") }
            ?: archivos.values.firstOrNull { it.mime.startsWith("audio/") || it.mime.startsWith("video/") }
            ?: return null
        val letra = archivos[LETRA_LRC] ?: archivos[LETRA_TXT]
        val (artistaArchivo, tituloArchivo) = Limpieza.deNombreArchivo(dir.nombre + ".x")
        return Cancion(
            id = info?.optString("id")?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
            carpetaNombre = dir.nombre,
            carpetaUri = dir.uri.toString(),
            mediaUri = media.uri.toString(),
            nombreArchivo = media.nombre,
            titulo = info?.optString("titulo")?.takeIf { it.isNotBlank() } ?: tituloArchivo,
            artista = info?.optString("artista") ?: artistaArchivo,
            album = info?.optString("album") ?: "",
            duracionMs = info?.optLong("duracionMs") ?: 0,
            esVideo = info?.optBoolean("esVideo") ?: media.mime.startsWith("video/"),
            portadaUri = archivos[PORTADA]?.uri?.toString(),
            letraUri = letra?.uri?.toString(),
            estadoLetra = when {
                archivos[LETRA_LRC] != null -> EstadoLetra.SINCRONIZADA
                archivos[LETRA_TXT] != null -> EstadoLetra.SIMPLE
                else -> info?.optString("estadoLetra")?.let { s ->
                    runCatching { EstadoLetra.valueOf(s) }.getOrNull()
                }?.takeIf { it == EstadoLetra.NINGUNA } ?: EstadoLetra.PENDIENTE
            },
            agregadaEn = info?.optLong("agregadaEn") ?: System.currentTimeMillis(),
            vecesEscuchada = info?.optInt("vecesEscuchada") ?: 0,
            msEscuchado = info?.optLong("msEscuchado") ?: 0,
            favorita = info?.optBoolean("favorita") ?: false,
            desfaseMs = info?.optLong("desfaseMs") ?: 0L,
        )
    }

    // ───────────────────────── guardar ─────────────────────────

    private fun leerIndiceLocal(raiz: String): EstadoBiblioteca? = runCatching {
        if (!indiceLocal.exists()) return null
        val o = JSONObject(indiceLocal.readText())
        if (o.optString("raiz") != raiz) return null
        val c = o.getJSONArray("canciones")
        val f = o.getJSONArray("carpetas")
        val esp = o.optJSONArray("especiales") ?: JSONArray()
        EstadoBiblioteca(
            canciones = List(c.length()) { Cancion.desdeIndice(c.getJSONObject(it)) },
            carpetas = List(f.length()) { Carpeta.desde(f.getJSONObject(it)) }.sortedBy { it.orden },
            especiales = List(esp.length()) { Carpeta.desde(esp.getJSONObject(it)) }.associateBy { it.id },
        )
    }.getOrNull()

    private fun guardarSinCandado() {
        val t = tree ?: return
        val e = _estado.value
        // 1) Índice rápido dentro de la app
        val o = JSONObject()
            .put("raiz", t.toString())
            .put("canciones", JSONArray(e.canciones.map { it.indiceJson() }))
            .put("carpetas", JSONArray(e.carpetas.map { it.json() }))
            .put("especiales", JSONArray(e.especiales.values.map { it.json() }))
        indiceLocal.writeText(o.toString())
        // 2) biblioteca.json en la carpeta del usuario (para restaurar algún día)
        runCatching {
            fun paraGuardar(c: Carpeta) = c.json()
                .put("portadaArchivo", if (c.portadaUri != null) "${c.id}.jpg" else JSONObject.NULL)
                .put("videoArchivo", if (c.videoUri != null) "${c.id}.mp4" else JSONObject.NULL)
                .put("portadaUri", JSONObject.NULL).put("videoUri", JSONObject.NULL)
            val carp = JSONArray(e.carpetas.map(::paraGuardar))
            val esp = JSONArray(e.especiales.values.map(::paraGuardar))
            val b = JSONObject().put("version", 1).put("app", "Jubi Música")
                .put("guardado", System.currentTimeMillis()).put("carpetas", carp).put("especiales", esp)
            Saf.escribir(cr, t, Saf.raiz(t), BIBLIOTECA, b.toString(2).toByteArray())
        }
    }

    private fun guardarInfo(c: Cancion) {
        val t = tree ?: return
        runCatching { Saf.escribir(cr, t, Uri.parse(c.carpetaUri), INFO, c.infoJson().toString(2).toByteArray()) }
    }

    private fun actualizar(id: String, f: (Cancion) -> Cancion): Cancion? {
        var nueva: Cancion? = null
        _estado.value = _estado.value.let { e ->
            e.copy(canciones = e.canciones.map { if (it.id == id) f(it).also { n -> nueva = n } else it })
        }
        return nueva
    }

    // ───────────────────────── agregar canciones ─────────────────────────

    suspend fun importar(
        uris: List<Uri>,
        forzar: Boolean = false,
        progreso: suspend (hecho: Int, total: Int, nombre: String) -> Unit,
    ): ResultadoImportacion = withContext(Dispatchers.IO) {
        val t = tree ?: return@withContext ResultadoImportacion(emptyList(), 0, uris.map { "Primero elige tu carpeta de música" })
        val agregadas = mutableListOf<Cancion>()
        val fallidas = mutableListOf<String>()
        var repetidas = 0
        val dudosas = mutableListOf<Dudosa>()
        mutex.withLock {
            val raiz = Saf.raiz(t)
            val dirCanciones = Saf.carpeta(cr, t, raiz, CANCIONES)
            val nombresUsados = Saf.hijos(cr, t, dirCanciones).map { it.nombre.lowercase() }.toMutableSet()
            uris.forEachIndexed { i, src ->
                val visible = nombreVisible(src)
                progreso(i, uris.size, visible)
                try {
                    val meta = leerMetadatos(src, visible)
                    val existentes = _estado.value.canciones + agregadas
                    // huella de sonido: reconoce la misma grabación aunque se llame distinto
                    val (huella, analisis) = runCatching { Huella.calcularCon(ctx, src) }.getOrDefault(null to null)
                    if (!forzar) {
                        val igual = existentes.firstOrNull { esMisma(it, meta) }
                        val porSonido = if (huella == null) null else existentes.asSequence()
                            .filter { it.duracionMs == 0L || meta.duracionMs == 0L || abs(it.duracionMs - meta.duracionMs) < 75_000 }
                            .mapNotNull { e -> (Huella.leer(ctx, e.id) ?: return@mapNotNull null).let { h -> Huella.comparar(huella, h)?.let { e to it } } }
                            .maxByOrNull { it.second.parecido }
                        if (igual != null || porSonido != null) {
                            val e = porSonido?.first ?: igual!!
                            dudosas += Dudosa(
                                src.toString(), visible, meta.titulo, meta.artista, meta.duracionMs, meta.esVideo,
                                e.id, porSonido?.second?.parecido ?: 1f, porSonido?.second?.desfaseMs ?: 0L,
                            )
                            return@forEachIndexed
                        }
                    }

                    var base = Limpieza.nombreSeguro(
                        if (meta.artista.isNotBlank()) "${meta.artista} - ${meta.titulo}" else meta.titulo,
                    )
                    var n = 2
                    val original = base
                    while (base.lowercase() in nombresUsados) base = "$original ($n)".also { n++ }
                    nombresUsados += base.lowercase()

                    val dir = Saf.crearCarpetaNueva(cr, dirCanciones, base)
                    val ext = extension(visible, cr.getType(src), meta.esVideo)
                    val nombreArchivo = "original.$ext"
                    val destino = Saf.crearArchivo(cr, dir, nombreArchivo)
                    cr.openInputStream(src).use { entrada ->
                        requireNotNull(entrada) { "no se pudo abrir" }
                        cr.openOutputStream(destino, "wt").use { salida ->
                            requireNotNull(salida) { "no se pudo guardar" }
                            entrada.copyTo(salida, 256 * 1024)
                        }
                    }
                    val portada = meta.portada?.let { Saf.escribir(cr, t, dir, PORTADA, it) }
                    val c = Cancion(
                        id = UUID.randomUUID().toString(),
                        carpetaNombre = base,
                        carpetaUri = dir.toString(),
                        mediaUri = destino.toString(),
                        nombreArchivo = nombreArchivo,
                        titulo = meta.titulo,
                        artista = meta.artista,
                        album = meta.album,
                        duracionMs = meta.duracionMs,
                        esVideo = meta.esVideo,
                        portadaUri = portada?.toString(),
                        estadoLetra = EstadoLetra.PENDIENTE,
                    )
                    Saf.escribir(cr, t, dir, INFO, c.infoJson().toString(2).toByteArray())
                    if (huella != null) Huella.guardar(ctx, c.id, huella)
                    if (analisis != null) analisisNuevos[c.id] = analisis
                    agregadas += c
                } catch (e: Exception) {
                    fallidas += visible
                }
            }
            progreso(uris.size, uris.size, "")
            if (agregadas.isNotEmpty()) {
                _estado.value = _estado.value.let { it.copy(canciones = agregadas.reversed() + it.canciones) }
                guardarSinCandado()
            }
        }
        ResultadoImportacion(agregadas, repetidas, fallidas, dudosas)
    }

    /**
     * Cambia el archivo de una canción por otro (la misma grabación, por ejemplo de mejor calidad),
     * conservando carpetas, letra, estadísticas y favoritos. La letra se recorre [desfaseMs] si la nueva
     * empieza antes o después.
     */
    suspend fun reemplazarArchivo(id: String, src: Uri, desfaseMs: Long): Cancion? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val t = tree ?: return@withLock null
            val c = _estado.value.canciones.firstOrNull { it.id == id } ?: return@withLock null
            val visible = nombreVisible(src)
            val meta = leerMetadatos(src, visible)
            val dir = Uri.parse(c.carpetaUri)
            val ext = extension(visible, cr.getType(src), meta.esVideo)
            val nombre = "original-${System.currentTimeMillis() % 1_000_000}.$ext"
            val destino = Saf.crearArchivo(cr, dir, nombre)
            cr.openInputStream(src).use { e ->
                requireNotNull(e) { "no se pudo abrir" }
                cr.openOutputStream(destino, "wt").use { s -> requireNotNull(s); e.copyTo(s, 256 * 1024) }
            }
            runCatching { Saf.borrar(cr, Uri.parse(c.mediaUri)) }
            val nueva = c.copy(mediaUri = destino.toString(), nombreArchivo = nombre, duracionMs = meta.duracionMs.takeIf { it > 0 } ?: c.duracionMs, esVideo = meta.esVideo)
            _estado.value = _estado.value.let { e -> e.copy(canciones = e.canciones.map { if (it.id == id) nueva else it }) }
            guardarSinCandado()
            // la letra se acomoda al nuevo inicio
            if (abs(desfaseMs) > 80) runCatching {
                val l = c.letraUri?.let { u -> Saf.leerTexto(cr, Uri.parse(u)) }?.let { txt -> if (c.estadoLetra == EstadoLetra.SIMPLE) null else Lrc.leer(txt) }
                if (l != null && l.sincronizada) {
                    val u = Saf.escribir(cr, t, dir, LETRA_LRC, Lrc.escribir(Lrc.desplazar(l, -desfaseMs), c.titulo, c.artista).toByteArray())
                    if (u != null) _estado.value = _estado.value.let { e -> e.copy(canciones = e.canciones.map { if (it.id == id) it.copy(letraUri = u.toString()) else it }) }
                }
            }
            runCatching { Huella.calcular(ctx, destino)?.let { Huella.guardar(ctx, id, it) } }
            _estado.value.canciones.firstOrNull { it.id == id }
        }
    }

    /** Ritmo y energía recién medidos (el organizador los recoge y los guarda). */
    val analisisNuevos = java.util.concurrent.ConcurrentHashMap<String, Analisis>()

    /**
     * Calcula (de una en una) las huellas de las canciones que todavía no tienen, y el ritmo y la energía
     * de las que no se han medido ([yaMedidas]). Devuelve cuántas hizo.
     */
    suspend fun completarHuellas(yaMedidas: Set<String> = emptySet(), avance: (Int, Int) -> Unit = { _, _ -> }): Int = withContext(Dispatchers.IO) {
        val faltan = _estado.value.canciones.filter { Huella.leer(ctx, it.id) == null || (it.id !in yaMedidas && !analisisNuevos.containsKey(it.id)) }
        faltan.forEachIndexed { i, c ->
            avance(i, faltan.size)
            runCatching {
                val (h, a) = Huella.calcularCon(ctx, Uri.parse(c.mediaUri))
                if (h != null) Huella.guardar(ctx, c.id, h)
                if (a != null) analisisNuevos[c.id] = a
            }
        }
        faltan.size
    }

    /** Parejas de canciones que suenan igual dentro de tu biblioteca. */
    suspend fun buscarRepetidas(): List<Triple<String, String, Huella.Coincidencia>> = withContext(Dispatchers.Default) {
        val lista = _estado.value.canciones.mapNotNull { c -> Huella.leer(ctx, c.id)?.let { c to it } }
        val res = mutableListOf<Triple<String, String, Huella.Coincidencia>>()
        val ya = mutableSetOf<String>()
        for (i in lista.indices) for (j in i + 1 until lista.size) {
            val (a, ha) = lista[i]; val (b, hb) = lista[j]
            if (a.id in ya || b.id in ya) continue
            if (a.duracionMs > 0 && b.duracionMs > 0 && abs(a.duracionMs - b.duracionMs) > 75_000) continue
            Huella.comparar(hb, ha)?.let { res += Triple(a.id, b.id, it); ya += b.id }
        }
        res
    }

    private data class Meta(
        val titulo: String, val artista: String, val album: String,
        val duracionMs: Long, val esVideo: Boolean, val portada: ByteArray?,
    )

    private fun leerMetadatos(src: Uri, visible: String): Meta {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, src)
            val (artArchivo, titArchivo) = Limpieza.deNombreArchivo(visible)
            val titulo = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.trim()
                ?.takeIf { it.isNotBlank() }?.let(Limpieza::tituloParaBuscar) ?: titArchivo
            val artista = (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?: r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST))
                ?.trim()?.takeIf { it.isNotBlank() } ?: artArchivo
            val album = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.trim() ?: ""
            val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val esVideo = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            val portada = r.embeddedPicture?.let(::reducirImagen)
                ?: if (esVideo) runCatching {
                    r.getFrameAtTime(dur * 1000 / 3, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let(::aJpg)
                }.getOrNull() else null
            return Meta(titulo, artista, album, dur, esVideo, portada)
        } finally {
            runCatching { r.release() }
        }
    }

    private fun reducirImagen(bytes: ByteArray): ByteArray {
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return bytes
        return aJpg(bmp)
    }

    private fun aJpg(bmp: Bitmap, lado: Int = 1200): ByteArray {
        val escala = minOf(1f, lado.toFloat() / maxOf(bmp.width, bmp.height))
        val b = if (escala < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * escala).toInt(), (bmp.height * escala).toInt(), true) else bmp
        return ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
    }

    private fun esMisma(c: Cancion, m: Meta): Boolean =
        normal(c.titulo) == normal(m.titulo) && normal(c.artista) == normal(m.artista) &&
            (c.duracionMs == 0L || m.duracionMs == 0L || abs(c.duracionMs - m.duracionMs) < 2500)

    private fun normal(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("""\p{M}"""), "").replace(Regex("""[^a-z0-9]"""), "")

    private fun nombreVisible(uri: Uri): String = runCatching {
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "cancion"

    private fun extension(nombre: String, mime: String?, esVideo: Boolean): String {
        val porNombre = nombre.substringAfterLast('.', "").lowercase().takeIf { it.length in 2..5 && it.all(Char::isLetterOrDigit) }
        if (porNombre != null) return porNombre
        return when (mime) {
            "audio/mpeg" -> "mp3"
            "audio/mp4", "audio/aac", "audio/x-m4a" -> "m4a"
            "audio/ogg" -> "ogg"
            "audio/flac", "audio/x-flac" -> "flac"
            "audio/wav", "audio/x-wav" -> "wav"
            "video/mp4" -> "mp4"
            "video/webm" -> "webm"
            "video/3gpp" -> "3gp"
            else -> if (esVideo) "mp4" else "mp3"
        }
    }

    // ───────────────────────── letras ─────────────────────────

    suspend fun leerLetra(c: Cancion): Letra? = withContext(Dispatchers.IO) {
        val u = c.letraUri ?: return@withContext null
        val txt = Saf.leerTexto(cr, Uri.parse(u)) ?: return@withContext null
        if (u.endsWith(Uri.encode(LETRA_TXT)) || c.estadoLetra == EstadoLetra.SIMPLE) Lrc.simple(txt) else Lrc.leer(txt)
    }

    /** Busca la letra en internet y la deja guardada en el paquete. */
    suspend fun buscarLetra(id: String): ResultadoLetra = withContext(Dispatchers.IO) {
        val c = _estado.value.canciones.firstOrNull { it.id == id } ?: return@withContext ResultadoLetra.NoEncontrada
        if (!BuscadorLetras.permitido(ctx, prefs.ajustes.value.conexion)) return@withContext ResultadoLetra.SinInternet
        val r = BuscadorLetras.buscar(ctx, c.titulo, c.artista, c.duracionMs)
        mutex.withLock {
            val t = tree ?: return@withLock
            val dir = Uri.parse(c.carpetaUri)
            when (r) {
                is ResultadoLetra.Sincronizada -> {
                    val u = Saf.escribir(cr, t, dir, LETRA_LRC, r.lrc.toByteArray())
                    Saf.buscar(cr, t, dir, LETRA_TXT)?.let { Saf.borrar(cr, it.uri) }
                    actualizar(id) { it.copy(letraUri = u.toString(), estadoLetra = EstadoLetra.SINCRONIZADA) }?.let(::guardarInfo)
                }
                is ResultadoLetra.Simple -> {
                    val u = Saf.escribir(cr, t, dir, LETRA_TXT, r.texto.toByteArray())
                    actualizar(id) { it.copy(letraUri = u.toString(), estadoLetra = EstadoLetra.SIMPLE) }?.let(::guardarInfo)
                }
                ResultadoLetra.NoEncontrada ->
                    actualizar(id) { it.copy(estadoLetra = EstadoLetra.NINGUNA) }?.let(::guardarInfo)
                else -> Unit
            }
            guardarSinCandado()
        }
        r
    }

    /** Cambia la portada de una canción (p. ej. por la oficial en alta calidad). Se guarda en su carpeta. */
    suspend fun cambiarPortadaCancion(id: String, jpg: ByteArray): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            val t = tree ?: return@withLock false
            val c = _estado.value.canciones.firstOrNull { it.id == id } ?: return@withLock false
            val u = runCatching { Saf.escribir(cr, t, Uri.parse(c.carpetaUri), PORTADA, jpg) }.getOrNull() ?: return@withLock false
            // la marca de tiempo hace que todas las pantallas vean la nueva (no la que tenían guardada)
            actualizar(id) { it.copy(portadaUri = u.toString() + "#" + System.currentTimeMillis()) }?.let(::guardarInfo)
            guardarSinCandado()
            true
        }
    }

    /** Guarda una letra hecha o corregida a mano (editor "toca al ritmo" o ajustes de tiempo). */
    suspend fun guardarLetra(id: String, letra: Letra) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val t = tree ?: return@withLock
            val c = _estado.value.canciones.firstOrNull { it.id == id } ?: return@withLock
            val dir = Uri.parse(c.carpetaUri)
            if (letra.sincronizada) {
                val u = Saf.escribir(cr, t, dir, LETRA_LRC, Lrc.escribir(letra, c.titulo, c.artista).toByteArray())
                Saf.buscar(cr, t, dir, LETRA_TXT)?.let { Saf.borrar(cr, it.uri) }
                actualizar(id) { it.copy(letraUri = u.toString(), estadoLetra = EstadoLetra.SINCRONIZADA) }?.let(::guardarInfo)
            } else {
                val u = Saf.escribir(cr, t, dir, LETRA_TXT, letra.lineas.joinToString("\n") { it.texto }.toByteArray())
                actualizar(id) { it.copy(letraUri = u.toString(), estadoLetra = EstadoLetra.SIMPLE) }?.let(::guardarInfo)
            }
            guardarSinCandado()
        }
    }

    // ───────────────────────── tiempo escuchado ─────────────────────────

    private val archivoStats = File(ctx.filesDir, "estadisticas.json")
    /** Solo para las fotos de revisión. */
    var estadisticasDemo: JSONObject? = null

    /** Todo lo escuchado por día, por hora y por día de la semana (para «Tu Resumen»). */
    suspend fun estadisticas(): JSONObject = withContext(Dispatchers.IO) {
        estadisticasDemo ?: runCatching { JSONObject(archivoStats.readText()) }.getOrNull() ?: JSONObject()
    }

    /**
     * Suma el tiempo realmente escuchado (en milisegundos) por canción y por día.
     * Se guarda en el índice de la app y en estadisticas.json dentro de la carpeta de música,
     * para que «Tu Resumen» tenga datos reales y sobrevivan a un cambio de celular.
     */
    suspend fun sumarTiempo(deltas: Map<String, Long>, dia: String) = withContext(Dispatchers.IO) {
        if (deltas.isEmpty()) return@withContext
        mutex.withLock {
            _estado.value = _estado.value.let { e ->
                e.copy(canciones = e.canciones.map { c -> deltas[c.id]?.let { c.copy(msEscuchado = c.msEscuchado + it) } ?: c })
            }
            // estadísticas por día
            val stats = runCatching { JSONObject(archivoStats.readText()) }.getOrNull() ?: JSONObject().put("version", 1)
            val dias = stats.optJSONObject("dias") ?: JSONObject().also { stats.put("dias", it) }
            val hoy = dias.optJSONObject(dia) ?: JSONObject().also { dias.put(dia, it) }
            deltas.forEach { (id, ms) -> hoy.put(id, hoy.optLong(id) + ms) }
            // también por hora del día y día de la semana (para «Tu Resumen»)
            val cal = java.util.Calendar.getInstance()
            val total = deltas.values.sum()
            val horas = stats.optJSONObject("horas") ?: JSONObject().also { stats.put("horas", it) }
            val h = cal.get(java.util.Calendar.HOUR_OF_DAY).toString()
            horas.put(h, horas.optLong(h) + total)
            val semana = stats.optJSONObject("semana") ?: JSONObject().also { stats.put("semana", it) }
            val d = cal.get(java.util.Calendar.DAY_OF_WEEK).toString()
            semana.put(d, semana.optLong(d) + total)
            archivoStats.writeText(stats.toString())
            val t = tree
            if (t != null) runCatching { Saf.escribir(cr, t, Saf.raiz(t), ESTADISTICAS, stats.toString().toByteArray()) }
            // índice rápido (sin reescribir biblioteca.json)
            runCatching {
                val e = _estado.value
                indiceLocal.writeText(
                    JSONObject().put("raiz", t.toString())
                        .put("canciones", JSONArray(e.canciones.map { it.indiceJson() }))
                        .put("carpetas", JSONArray(e.carpetas.map { it.json() }))
                        .put("especiales", JSONArray(e.especiales.values.map { it.json() })).toString(),
                )
            }
        }
    }

    /** Guarda el info.json de una canción (para que su tiempo escuchado sobreviva a una restauración). */
    /** Lleva la cuenta de cuánto se ha movido la letra de una canción (para el medidor). */
    suspend fun sumarDesfase(id: String, deltaMs: Long) = withContext(Dispatchers.IO) {
        mutex.withLock {
            actualizar(id) { it.copy(desfaseMs = it.desfaseMs + deltaMs) }?.let(::guardarInfo)
            guardarSinCandado()
        }
    }

    suspend fun guardarInfoDe(id: String) = withContext(Dispatchers.IO) {
        _estado.value.canciones.firstOrNull { it.id == id }?.let(::guardarInfo)
    }

    // ───────────────────────── canciones ─────────────────────────

    suspend fun editarDatos(id: String, titulo: String, artista: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            actualizar(id) { it.copy(titulo = titulo.trim(), artista = artista.trim(), estadoLetra = if (it.letraUri == null) EstadoLetra.PENDIENTE else it.estadoLetra) }
                ?.let(::guardarInfo)
            guardarSinCandado()
        }
    }

    suspend fun sumarEscucha(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            actualizar(id) { it.copy(vecesEscuchada = it.vecesEscuchada + 1) }?.let(::guardarInfo)
            guardarSinCandado()
        }
    }

    suspend fun alternarFavorita(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            actualizar(id) { it.copy(favorita = !it.favorita) }?.let(::guardarInfo)
            guardarSinCandado()
        }
    }

    suspend fun borrarCancion(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val c = _estado.value.canciones.firstOrNull { it.id == id } ?: return@withLock
            Saf.borrar(cr, Uri.parse(c.carpetaUri))
            _estado.value = _estado.value.let { e ->
                e.copy(
                    canciones = e.canciones.filterNot { it.id == id },
                    carpetas = e.carpetas.map { f -> f.copy(canciones = f.canciones - id) },
                )
            }
            guardarSinCandado()
        }
    }

    // ───────────────────────── carpetas ─────────────────────────

    suspend fun crearCarpeta(nombre: String, color: Long, emoji: String): Carpeta = withContext(Dispatchers.IO) {
        mutex.withLock {
            val c = Carpeta(
                id = UUID.randomUUID().toString().take(12), nombre = nombre.trim().ifBlank { "Mi carpeta" },
                color = color, emoji = emoji, orden = (_estado.value.carpetas.maxOfOrNull { it.orden } ?: 0) + 1,
            )
            _estado.value = _estado.value.let { it.copy(carpetas = it.carpetas + c) }
            guardarSinCandado()
            c
        }
    }

    suspend fun editarCarpeta(id: String, nombre: String, color: Long, emoji: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            cambiarCarpeta(id) { it.copy(nombre = nombre.trim().ifBlank { it.nombre }, color = color, emoji = emoji) }
            guardarSinCandado()
        }
    }

    /** Foto nueva para la portada (borra el video si había) y encuadre de inicio. */
    suspend fun portadaCarpeta(id: String, imagen: Uri?, escala: Float = 1f, x: Float = 0f, y: Float = 0f) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val t = tree ?: return@withLock
            val dirP = Saf.carpeta(cr, t, Saf.raiz(t), PORTADAS)
            Saf.buscar(cr, t, dirP, "$id.mp4")?.let { Saf.borrar(cr, it.uri) }
            if (imagen == null) {
                Saf.buscar(cr, t, dirP, "$id.jpg")?.let { Saf.borrar(cr, it.uri) }
                cambiarApariencia(id) { it.copy(portadaUri = null, videoUri = null, escala = 1f, despX = 0f, despY = 0f) }
            } else {
                val bytes = cr.openInputStream(imagen)?.use { it.readBytes() } ?: return@withLock
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withLock
                val u = Saf.escribir(cr, t, dirP, "$id.jpg", aJpg(bmp, 1440))
                // se agrega una marca para que la imagen se refresque en pantalla
                cambiarApariencia(id) { it.copy(portadaUri = u.toString() + "#" + System.currentTimeMillis(), videoUri = null, escala = escala, despX = x, despY = y) }
            }
            guardarSinCandado()
        }
    }

    /** Video corto ya recortado (mp4 sin sonido) + su primer cuadro como foto de respaldo. */
    suspend fun videoCarpeta(id: String, mp4: java.io.File, escala: Float, x: Float, y: Float) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val t = tree ?: return@withLock
            val dirP = Saf.carpeta(cr, t, Saf.raiz(t), PORTADAS)
            val poster = runCatching {
                val r = android.media.MediaMetadataRetriever()
                try { r.setDataSource(mp4.absolutePath); r.getFrameAtTime(0) } finally { r.release() }
            }.getOrNull()
            val uFoto = poster?.let { Saf.escribir(cr, t, dirP, "$id.jpg", aJpg(it, 1280)) }
            val uVideo = Saf.escribir(cr, t, dirP, "$id.mp4", mp4.readBytes())
            val marca = "#" + System.currentTimeMillis()
            cambiarApariencia(id) {
                it.copy(portadaUri = uFoto?.toString()?.plus(marca), videoUri = uVideo.toString() + marca, escala = escala, despX = x, despY = y)
            }
            guardarSinCandado()
        }
    }

    /** La forma con la que se ve la carpeta en el inicio (círculo, corazón, flor…). Sirve en todas, también las automáticas. */
    suspend fun formaCarpeta(id: String, forma: Int) = withContext(Dispatchers.IO) {
        mutex.withLock {
            cambiarApariencia(id) { it.copy(forma = forma) }
            guardarSinCandado()
        }
    }

    suspend fun encuadreCarpeta(id: String, escala: Float, x: Float, y: Float) = withContext(Dispatchers.IO) {
        mutex.withLock {
            cambiarApariencia(id) { it.copy(escala = escala, despX = x, despY = y) }
            guardarSinCandado()
        }
    }

    private fun cambiarApariencia(id: String, f: (Carpeta) -> Carpeta) {
        if (id.startsWith("@")) {
            _estado.value = _estado.value.let { e ->
                val actual = e.especiales[id] ?: Carpeta(id = id, nombre = "", color = 0)
                e.copy(especiales = e.especiales + (id to f(actual)))
            }
        } else cambiarCarpeta(id, f)
    }

    suspend fun borrarCarpeta(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            _estado.value = _estado.value.let { e -> e.copy(carpetas = e.carpetas.filterNot { it.id == id }) }
            guardarSinCandado()
        }
    }

    suspend fun moverCarpeta(id: String, delta: Int) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val lista = _estado.value.carpetas.sortedBy { it.orden }.toMutableList()
            val i = lista.indexOfFirst { it.id == id }
            val j = i + delta
            if (i < 0 || j !in lista.indices) return@withLock
            val tmp = lista[i]; lista[i] = lista[j]; lista[j] = tmp
            _estado.value = _estado.value.copy(carpetas = lista.mapIndexed { k, c -> c.copy(orden = k) })
            guardarSinCandado()
        }
    }

    suspend fun agregarACarpeta(carpetaId: String, ids: List<String>) = withContext(Dispatchers.IO) {
        mutex.withLock {
            cambiarCarpeta(carpetaId) { it.copy(canciones = (it.canciones + ids).distinct()) }
            guardarSinCandado()
        }
    }

    suspend fun quitarDeCarpeta(carpetaId: String, id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            cambiarCarpeta(carpetaId) { it.copy(canciones = it.canciones - id) }
            guardarSinCandado()
        }
    }

    suspend fun moverEnCarpeta(carpetaId: String, id: String, delta: Int) = withContext(Dispatchers.IO) {
        mutex.withLock {
            cambiarCarpeta(carpetaId) { c ->
                val l = c.canciones.toMutableList()
                val i = l.indexOf(id); val j = i + delta
                if (i >= 0 && j in l.indices) { l[i] = l[j]; l[j] = id }
                c.copy(canciones = l)
            }
            guardarSinCandado()
        }
    }

    /** Deja la carpeta en el orden dado (el que se ve en pantalla), sin perder ninguna canción. */
    suspend fun reacomodarCarpeta(carpetaId: String, orden: List<String>) = withContext(Dispatchers.IO) {
        mutex.withLock {
            cambiarCarpeta(carpetaId) { c ->
                val dentro = c.canciones.toSet()
                val nuevo = orden.filter { it in dentro }
                c.copy(canciones = nuevo + c.canciones.filter { it !in nuevo.toSet() })
            }
            guardarSinCandado()
        }
    }

    private fun cambiarCarpeta(id: String, f: (Carpeta) -> Carpeta) {
        _estado.value = _estado.value.let { e -> e.copy(carpetas = e.carpetas.map { if (it.id == id) f(it) else it }) }
    }

    companion object {
        const val CANCIONES = "canciones"
        const val PORTADAS = "portadas-carpetas"
        const val BIBLIOTECA = "biblioteca.json"
        const val INFO = "info.json"
        const val LETRA_LRC = "letra.lrc"
        const val LETRA_TXT = "letra.txt"
        const val PORTADA = "portada.jpg"
        const val ESTADISTICAS = "estadisticas.json"
    }
}

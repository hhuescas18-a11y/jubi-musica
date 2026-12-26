package com.vidayretiroconh.jubimusica.data

import org.json.JSONArray
import org.json.JSONObject

/** Estado de la letra de una canción. */
enum class EstadoLetra { SINCRONIZADA, SIMPLE, NINGUNA, PENDIENTE }

/**
 * Una canción guardada como "paquete": una carpeta con el archivo original,
 * la letra, la portada e info.json. Todo vive en el celular.
 */
data class Cancion(
    val id: String,
    val carpetaNombre: String,      // nombre de su carpeta dentro de "canciones/"
    val carpetaUri: String,         // uri del documento de su carpeta
    val mediaUri: String,           // uri del archivo de audio o video
    val nombreArchivo: String,      // p. ej. original.mp3
    val titulo: String,
    val artista: String,
    val album: String = "",
    val duracionMs: Long = 0,
    val esVideo: Boolean = false,
    val portadaUri: String? = null,
    val letraUri: String? = null,   // letra.lrc o letra.txt
    val estadoLetra: EstadoLetra = EstadoLetra.PENDIENTE,
    val agregadaEn: Long = System.currentTimeMillis(),
    val vecesEscuchada: Int = 0,
    val msEscuchado: Long = 0,      // tiempo real escuchado, medido segundo a segundo
    val favorita: Boolean = false,
    val desfaseMs: Long = 0,        // cuánto se ha movido la letra a mano (solo para mostrarlo)
) {
    /** Lo que se guarda en info.json dentro del paquete (sin uris: así se puede restaurar). */
    fun infoJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("titulo", titulo)
        .put("artista", artista)
        .put("album", album)
        .put("duracionMs", duracionMs)
        .put("esVideo", esVideo)
        .put("archivo", nombreArchivo)
        .put("estadoLetra", estadoLetra.name)
        .put("agregadaEn", agregadaEn)
        .put("vecesEscuchada", vecesEscuchada)
        .put("msEscuchado", msEscuchado)
        .put("favorita", favorita)
        .put("desfaseMs", desfaseMs)
        .put("version", 1)

    /** Copia completa para el índice rápido del celular (incluye uris). */
    fun indiceJson(): JSONObject = infoJson()
        .put("carpetaNombre", carpetaNombre)
        .put("carpetaUri", carpetaUri)
        .put("mediaUri", mediaUri)
        .put("portadaUri", portadaUri ?: JSONObject.NULL)
        .put("letraUri", letraUri ?: JSONObject.NULL)

    companion object {
        fun desdeIndice(o: JSONObject) = Cancion(
            id = o.getString("id"),
            carpetaNombre = o.getString("carpetaNombre"),
            carpetaUri = o.getString("carpetaUri"),
            mediaUri = o.getString("mediaUri"),
            nombreArchivo = o.optString("archivo"),
            titulo = o.optString("titulo"),
            artista = o.optString("artista"),
            album = o.optString("album"),
            duracionMs = o.optLong("duracionMs"),
            esVideo = o.optBoolean("esVideo"),
            portadaUri = o.optStringONull("portadaUri"),
            letraUri = o.optStringONull("letraUri"),
            estadoLetra = runCatching { EstadoLetra.valueOf(o.optString("estadoLetra")) }
                .getOrDefault(EstadoLetra.PENDIENTE),
            agregadaEn = o.optLong("agregadaEn", System.currentTimeMillis()),
            vecesEscuchada = o.optInt("vecesEscuchada"),
            msEscuchado = o.optLong("msEscuchado"),
            favorita = o.optBoolean("favorita"),
            desfaseMs = o.optLong("desfaseMs"),
        )
    }
}

/** Una carpeta creada por el usuario. Una canción puede estar en varias carpetas. */
data class Carpeta(
    val id: String,
    val nombre: String,
    val color: Long,                // ARGB
    val emoji: String = "🎵",
    val portadaUri: String? = null, // foto propia (o el primer cuadro del video), copiada a la biblioteca
    val canciones: List<String> = emptyList(),
    val orden: Int = 0,
    val videoUri: String? = null,   // video corto (hasta 10 s, sin sonido) que da vida a la portada
    val escala: Float = 1f,         // encuadre: 1 = llena el recuadro; menos de 1 = se ve completa
    val despX: Float = 0f,          // encuadre: movimiento horizontal (parte del ancho)
    val despY: Float = 0f,          // encuadre: movimiento vertical (parte del alto)
    val forma: Int = 0,             // forma en el inicio: 0 la de siempre · 1 círculo · 2 curvitas · 3 cuadrada · 4 arco · 5 hexágono · 6 flor · 7 corazón
) {
    val tienePortada get() = portadaUri != null || videoUri != null

    fun json(): JSONObject = JSONObject()
        .put("id", id).put("nombre", nombre).put("color", color).put("emoji", emoji)
        .put("portadaUri", portadaUri ?: JSONObject.NULL)
        .put("videoUri", videoUri ?: JSONObject.NULL)
        .put("escala", escala.toDouble()).put("despX", despX.toDouble()).put("despY", despY.toDouble())
        .put("canciones", JSONArray(canciones))
        .put("orden", orden).put("forma", forma)

    companion object {
        fun desde(o: JSONObject): Carpeta {
            val arr = o.optJSONArray("canciones") ?: JSONArray()
            return Carpeta(
                id = o.getString("id"),
                nombre = o.optString("nombre"),
                color = o.optLong("color", 0xFFDFBE7A),
                emoji = o.optString("emoji", "🎵"),
                portadaUri = o.optStringONull("portadaUri"),
                canciones = List(arr.length()) { arr.getString(it) },
                orden = o.optInt("orden"),
                videoUri = o.optStringONull("videoUri"),
                escala = o.optDouble("escala", 1.0).toFloat(),
                despX = o.optDouble("despX", 0.0).toFloat(),
                despY = o.optDouble("despY", 0.0).toFloat(),
                forma = o.optInt("forma", 0),
            )
        }
    }
}

/** Una palabra con el momento en que se canta. */
data class Palabra(val ms: Long, val texto: String)

/** Una línea de letra con su tiempo de inicio (y, si se conocen, los tiempos de cada palabra). */
data class LineaLetra(val tiempoMs: Long, val texto: String, val palabras: List<Palabra> = emptyList())

data class Letra(val lineas: List<LineaLetra>, val sincronizada: Boolean) {
    /** ¿Trae tiempos reales palabra por palabra (LRC mejorado)? */
    val palabraPorPalabra: Boolean get() = lineas.any { it.palabras.isNotEmpty() }

    /**
     * Las palabras de una línea con su momento. Si la letra no los trae, se calculan:
     * el tiempo de la línea se reparte entre sus palabras según lo largas que son.
     * Devuelve también cuándo termina de cantarse la línea.
     */
    fun palabrasDe(i: Int): Pair<List<Palabra>, Long> {
        val l = lineas.getOrNull(i) ?: return emptyList<Palabra>() to 0L
        val siguiente = lineas.getOrNull(i + 1)?.tiempoMs
        val dur = ((siguiente ?: (l.tiempoMs + 4000)) - l.tiempoMs).coerceIn(600, 7000)
        if (l.palabras.isNotEmpty()) {
            val fin = siguiente?.let { minOf(it, l.palabras.last().ms + 1200) } ?: (l.palabras.last().ms + 1200)
            return l.palabras to fin
        }
        val trozos = l.texto.split(' ').filter { it.isNotBlank() }
        if (trozos.isEmpty()) return emptyList<Palabra>() to l.tiempoMs + dur
        val canto = (dur * .88f).toLong()
        // por sílabas (así se canta): «corazón» pesa 3, «y» pesa 1
        val pesos = trozos.map { w -> AfinadorLetra.silabas(w) + .35f }
        val total = pesos.sum()
        var t = l.tiempoMs.toFloat()
        val res = trozos.mapIndexed { k, w -> Palabra(t.toLong(), w).also { t += canto * pesos[k] / total } }
        return res to l.tiempoMs + canto
    }

    /** Índice de la línea que se está cantando en [posMs]; -1 antes de la primera. */
    fun indiceEn(posMs: Long): Int {
        if (!sincronizada || lineas.isEmpty()) return -1
        var lo = 0
        var hi = lineas.size - 1
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            if (lineas[mid].tiempoMs <= posMs) { ans = mid; lo = mid + 1 } else hi = mid - 1
        }
        return ans
    }
}

/** Colores premium para las carpetas. */
val ColoresCarpeta: List<Long> = listOf(
    0xFFDFBE7A, // oro
    0xFF2C5CC0, // azul Jubi
    0xFF0B1F4D, // azul marino
    0xFF7A1F2B, // vino
    0xFF1F6B4A, // esmeralda
    0xFF0E7C86, // turquesa
    0xFF5B3A8C, // morado
    0xFFB5532E, // terracota
    0xFFC2185B, // rosa mexicano
    0xFF8D6E63, // café
    0xFF455A64, // acero
    0xFF2E2A24, // negro con oro
)

val EmojisCarpeta: List<String> = listOf(
    "🎵", "🎺", "🤠", "🎸", "❤️", "💃", "🚗", "🌙", "☀️", "🎤", "⭐", "🙏",
    "🎉", "🍺", "🌹", "🐎", "🏠", "😢", "🔥", "🌵", "🎻", "🥁", "💍", "👴",
)

internal fun JSONObject.optStringONull(key: String): String? =
    if (isNull(key) || !has(key)) null else optString(key).takeIf { it.isNotBlank() }


/** «1 canción», «2 canciones»: el número con la palabra bien escrita. */
fun plural(n: Int, singular: String, varios: String) = "$n ${if (n == 1) singular else varios}"

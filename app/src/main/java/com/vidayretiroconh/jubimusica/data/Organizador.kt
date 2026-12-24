package com.vidayretiroconh.jubimusica.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Géneros con los que Jubi acomoda tu música (pensados para lo que se escucha en México). */
enum class Genero(val nombre: String, val emoji: String, val color: Long) {
    BANDA("Banda", "🎺", 0xFFB8860B),
    NORTENO("Norteño", "🪗", 0xFF1F6B4A),
    CORRIDOS("Corridos", "🤠", 0xFF6B3A1F),
    SIERRENO("Sierreño", "🪕", 0xFF8C5A2B),
    MARIACHI("Mariachi y ranchera", "🎻", 0xFF9E1B1B),
    REGIONAL("Regional mexicano", "🇲🇽", 0xFF2E7D32),
    GRUPERA("Grupera", "💫", 0xFF5B3A8C),
    CUMBIA("Cumbia", "💃", 0xFFD9481E),
    SALSA("Salsa", "🔥", 0xFFC2263A),
    BACHATA("Bachata", "🌹", 0xFFB8264A),
    MERENGUE("Merengue", "🥁", 0xFFE0A100),
    URBANO("Reggaetón y urbano", "🎧", 0xFF3D1A78),
    POP_LATINO("Pop latino", "🌟", 0xFFE36FB8),
    BALADA("Baladas y boleros", "💕", 0xFFA98BEA),
    ROCK("Rock", "🎸", 0xFF26272C),
    POP("Pop", "🎤", 0xFF0077B6),
    HIPHOP("Hip hop y rap", "🎙️", 0xFF455A64),
    ELECTRONICA("Electrónica", "🎛️", 0xFF00838F),
    CRISTIANA("Cristiana", "🙏", 0xFF7AA2FF),
    OTRO("Otros", "🎵", 0xFF5A5A5A),
}

/** Mezclas que se arman solas escuchando el ritmo y la energía de cada canción. */
enum class Mezcla(val nombre: String, val emoji: String, val detalle: String, val color: Long) {
    PESAS("Pesas", "🏋️", "Mucha energía y golpe fuerte", 0xFF8C1C1C),
    CARDIO("Cardio", "🏃", "Ritmo rápido y constante", 0xFFD9481E),
    BAILAR("Para bailar", "💃", "Salsa, cumbia, bachata y más", 0xFFC2207E),
    TRANQUILAS("Tranquilas", "😌", "Baladas y canciones suaves", 0xFF3B5BA9),
}

/**
 * Una mezcla que tú inventas con tus reglas: géneros, ritmo (pulsos por minuto) y energía.
 * La energía se mide de 0 a 1 contra TU propia música. Se arma sola para siempre.
 */
data class MezclaPropia(
    val id: String,
    val nombre: String,
    val emoji: String = "🎧",
    val color: Long = 0xFF7A1FA2,
    val generos: Set<Genero> = emptySet(),      // vacío = cualquier género
    val bpmMin: Float = 60f,
    val bpmMax: Float = 200f,
    val energiaMin: Float = 0f,
    val energiaMax: Float = 1f,
)

/** Lo que Jubi midió de una canción: pulsos por minuto y energía (0 a 1). */
data class Analisis(val bpm: Float, val energia: Float)

object Organizador {
    // ───────── artistas ─────────
    private val separadores = Regex("""\s*(,|&|;|/|\s+feat\.?\s+|\s+ft\.?\s+|\s+featuring\s+|\s+x\s+|\s+con\s+)\s*""", RegexOption.IGNORE_CASE)

    /** Todos los artistas de una canción («Grupo Frontera, Bad Bunny» → los dos). */
    fun artistasDe(c: Cancion): List<String> =
        c.artista.split(separadores).map { it.trim() }.filter { it.length >= 2 }.distinctBy { BuscadorLetras.normal(it) }

    fun clave(nombre: String) = BuscadorLetras.normal(nombre)

    // ───────── géneros: lo que trae el archivo, lo que se sabe del artista y lo que tú elegiste ─────────
    /** Artistas conocidos y su estilo (sugerencia; siempre se puede cambiar). */
    private val conocidos: Map<String, Genero> = buildMap {
        fun g(gen: Genero, vararg n: String) = n.forEach { put(BuscadorLetras.normal(it), gen) }
        g(Genero.BANDA, "Banda MS", "Banda Sinaloense MS", "Banda El Recodo", "Banda El Recodo de Cruz Lizárraga", "La Arrolladora Banda El Limón", "La Arrolladora", "Banda Los Recoditos", "Banda Carnaval", "El Limón", "La Adictiva", "Julión Álvarez", "Julión Álvarez y su Norteño Banda", "Remmy Valenzuela", "Grupo Firme", "El Mimoso", "Espinoza Paz", "Banda Cuisillos", "La Original Banda El Limón", "Edwin Luna", "Cristian Jacobo", "Joss Favela", "Alfredo Olivas", "Luis Ángel El Flaco", "Banda Machos", "Banda El Mexicano")
        g(Genero.CORRIDOS, "Peso Pluma", "Natanael Cano", "Junior H", "Fuerza Regida", "Gabito Ballesteros", "Tito Double P", "Óscar Maydon", "Oscar Maydon", "Luis R Conriquez", "Xavi", "Chino Pacas", "Gerardo Ortiz", "El Komander", "Herencia de Patrones", "Legado 7", "T3R Elemento", "Grupo Arriesgado", "Jasiel Núñez", "Marca MP", "Hernán Hernández")
        g(Genero.NORTENO, "Los Tigres del Norte", "Ramón Ayala", "Intocable", "Los Invasores de Nuevo León", "Grupo Frontera", "Calibre 50", "Los Dos Carnales", "Conjunto Primavera", "Pesado", "La Maquinaria Norteña", "Los Cadetes de Linares", "Los Huracanes del Norte", "Los Rieleros del Norte", "Duelo", "Siggno", "Carin León", "Lenin Ramírez", "Los Tucanes de Tijuana", "Grupo Pesado", "Polo Urías", "El Fantasma", "Grupo Marca Registrada")
        g(Genero.SIERRENO, "Ariel Camacho", "Ariel Camacho y Los Plebes Del Rancho", "Los Plebes del Rancho", "Los Plebes del Rancho de Ariel Camacho", "Eslabon Armado", "Iván Cornejo", "Ivan Cornejo", "Codiciado", "Los Dareyes de la Sierra", "Arsenal Efectivo")
        g(Genero.MARIACHI, "Vicente Fernández", "Alejandro Fernández", "Pedro Fernández", "Pepe Aguilar", "Christian Nodal", "Jorge Negrete", "Pedro Infante", "Javier Solís", "Antonio Aguilar", "Ángela Aguilar", "Lola Beltrán", "José Alfredo Jiménez", "Mariachi Vargas de Tecalitlán", "Lucha Villa", "Aida Cuevas", "Rocío Dúrcal", "Juan Gabriel", "Majo Aguilar")
        g(Genero.GRUPERA, "Bronco", "Los Temerarios", "Los Bukis", "Marco Antonio Solís", "Los Yonic's", "Grupo Bryndis", "Liberación", "Los Acosta", "Los Mier", "Mazz")
        g(Genero.CUMBIA, "Los Ángeles Azules", "Celso Piña", "Los Askis", "Grupo Kual", "Los Socios del Ritmo", "Sonora Dinamita", "La Sonora Dinamita", "Grupo Cañaveral", "Rayito Colombiano", "Grupo Soñador", "Los Caminantes", "Bronco y Los Ángeles Azules", "Grupo Néctar", "Los Mirlos", "Agua Marina", "Corazón Serrano", "Kumbia Kings", "A.B. Quintanilla", "Selena")
        g(Genero.SALSA, "Marc Anthony", "Celia Cruz", "Héctor Lavoe", "Willie Colón", "Rubén Blades", "Gilberto Santa Rosa", "Víctor Manuelle", "Eddie Santiago", "Frankie Ruiz", "Grupo Niche", "Oscar D'León", "Jerry Rivera", "La India", "El Gran Combo de Puerto Rico", "Tito Rojas", "Maelo Ruiz", "Luis Enrique", "Tito Nieves", "Lalo Rodríguez", "Joe Arroyo", "Fruko y sus Tesos", "Sonora Ponceña", "Rey Ruiz")
        g(Genero.BACHATA, "Romeo Santos", "Aventura", "Prince Royce", "Juan Luis Guerra", "Frank Reyes", "Anthony Santos", "Zacarías Ferreira", "Monchy & Alexandra", "Xtreme", "Toby Love", "Grupo Extra")
        g(Genero.MERENGUE, "Elvis Crespo", "Olga Tañón", "Wilfrido Vargas", "Proyecto Uno", "Los Hermanos Rosario", "Milly Quezada", "Eddy Herrera", "Sergio Vargas", "Fernando Villalona")
        g(Genero.URBANO, "Bad Bunny", "J Balvin", "Daddy Yankee", "Karol G", "Ozuna", "Anuel AA", "Maluma", "Feid", "Rauw Alejandro", "Myke Towers", "Farruko", "Nicky Jam", "Wisin & Yandel", "Don Omar", "Arcángel", "Sech", "Jhayco", "Bizarrap", "Quevedo", "Young Miko", "Tainy", "Dímelo Flow", "Manuel Turizo", "Blessd", "Ryan Castro")
        g(Genero.POP_LATINO, "Luis Miguel", "Shakira", "Ricky Martin", "Enrique Iglesias", "Thalía", "Paulina Rubio", "Alejandro Sanz", "Carlos Vives", "Juanes", "Sebastián Yatra", "Camilo", "Reik", "Sin Bandera", "Jesse & Joy", "Ha*Ash", "Camila", "Río Roma", "Kany García", "Morat", "Danna Paola", "Gloria Trevi", "Yuridia", "Natalia Lafourcade", "Carlos Rivera", "Cristian Castro", "Chayanne", "Franco de Vita", "Ricardo Arjona", "Laura Pausini", "Alejandro Fernández y Christian Nodal")
        g(Genero.BALADA, "José José", "Camilo Sesto", "Raphael", "Roberto Carlos", "José Luis Perales", "Emmanuel", "Mijares", "Yuri", "Rocío Jurado", "Armando Manzanero", "Los Panchos", "Julio Iglesias", "Ana Gabriel", "Lupita D'Alessio", "Dyango", "Nino Bravo")
        g(Genero.ROCK, "Maná", "Caifanes", "Café Tacvba", "Molotov", "El Tri", "Soda Stereo", "Héroes del Silencio", "Enanitos Verdes", "Los Prisioneros", "Zoé", "Jaguares", "Panteón Rococó", "Metallica", "AC/DC", "Queen", "Guns N' Roses", "Linkin Park", "Nirvana", "Bon Jovi", "Red Hot Chili Peppers", "Foo Fighters", "Imagine Dragons", "Coldplay", "Green Day", "The Rolling Stones", "Led Zeppelin", "Pink Floyd", "Iron Maiden", "Mägo de Oz", "Rammstein", "System of a Down", "Bring Me The Horizon", "Arctic Monkeys", "Kings of Leon", "Muse")
        g(Genero.POP, "Taylor Swift", "Dua Lipa", "The Weeknd", "Ed Sheeran", "Bruno Mars", "Ariana Grande", "Justin Bieber", "Billie Eilish", "Harry Styles", "Michael Jackson", "Madonna", "Lady Gaga", "Katy Perry", "Rihanna", "Adele", "Sia", "Beyoncé", "Miley Cyrus", "Olivia Rodrigo", "Sabrina Carpenter")
        g(Genero.HIPHOP, "Eminem", "Drake", "Kendrick Lamar", "Travis Scott", "50 Cent", "Snoop Dogg", "Kanye West", "Cartel de Santa", "Santa Fe Klan", "C-Kan", "Gera MX", "Akapellah", "Canserbero", "Residente", "Calle 13", "Tupac", "2Pac", "Dr. Dre")
        g(Genero.ELECTRONICA, "David Guetta", "Calvin Harris", "Avicii", "Martin Garrix", "Tiësto", "Marshmello", "Daft Punk", "Kygo", "Alan Walker", "Skrillex", "Steve Aoki", "Swedish House Mafia", "Zedd")
        g(Genero.CRISTIANA, "Marcos Witt", "Marco Barrientos", "Jesús Adrián Romero", "Hillsong en Español", "Christine D'Clario", "Alex Campos", "Danilo Montero", "Miel San Marcos", "Evan Craft", "Redimi2")
    }

    /** Convierte cualquier nombre de género (del archivo o de internet) en uno de los de Jubi. */
    fun deTexto(t: String?): Genero? {
        val s = BuscadorLetras.normal(t ?: return null)
        if (s.isBlank()) return null
        return when {
            "sierre" in s -> Genero.SIERRENO
            "corrido" in s -> Genero.CORRIDOS
            "banda" in s || "duranguense" in s -> Genero.BANDA
            "norte" in s || "tejano" in s -> Genero.NORTENO
            "mariachi" in s || "ranchera" in s || "ranchero" in s -> Genero.MARIACHI
            "grupero" in s || "grupera" in s -> Genero.GRUPERA
            "cumbia" in s -> Genero.CUMBIA
            "bachata" in s -> Genero.BACHATA
            "merengue" in s -> Genero.MERENGUE
            "salsa" in s || "tropical" in s || "son cubano" in s -> Genero.SALSA
            "reggaet" in s || "urban" in s || "trap" in s || "dembow" in s -> Genero.URBANO
            "regional" in s || "mexican" in s || "musica mexicana" in s -> Genero.REGIONAL
            "bolero" in s || "balada" in s || "ballad" in s || "romantic" in s -> Genero.BALADA
            "cristian" in s || "christian" in s || "gospel" in s || "worship" in s -> Genero.CRISTIANA
            "hip hop" in s || "hiphop" in s || "rap" in s -> Genero.HIPHOP
            "rock" in s || "metal" in s || "punk" in s || "alternativ" in s || "grunge" in s -> Genero.ROCK
            "electr" in s || "dance" in s || "house" in s || "techno" in s || "edm" in s || "trance" in s -> Genero.ELECTRONICA
            "latin" in s && "pop" in s -> Genero.POP_LATINO
            "latin" in s || "latino" in s || "latina" in s -> Genero.POP_LATINO
            "pop" in s -> Genero.POP
            else -> null
        }
    }

    // ───────── memoria (en el celular) ─────────
    private fun archivo(ctx: Context) = File(ctx.filesDir, "organizador.json")

    /** Lo que se recuerda: género por canción (del archivo o elegido por ti), por artista (de internet o elegido) y el análisis. */
    data class Memoria(
        val generoCancion: Map<String, Genero> = emptyMap(),
        val generoPropio: Map<String, Genero> = emptyMap(),        // canción → elegido a mano (manda sobre todo)
        val generoArtista: Map<String, Genero> = emptyMap(),        // clave de artista → género
        val artistaBuscado: Set<String> = emptySet(),               // ya se preguntó en internet (aunque no hubo respuesta)
        val analisis: Map<String, Analisis> = emptyMap(),
        val etiquetaLeida: Set<String> = emptySet(),             // canciones cuya etiqueta de género ya se leyó
        val fijas: Map<String, List<String>> = emptyMap(),        // carpeta automática → canciones que TÚ agregaste
        val fuera: Map<String, Set<String>> = emptyMap(),         // carpeta automática → canciones que TÚ quitaste
        val propias: List<MezclaPropia> = emptyList(),            // tus mezclas con tus reglas
    )

    fun leer(ctx: Context): Memoria = runCatching {
        val o = JSONObject(archivo(ctx).readText())
        fun mapa(n: String): Map<String, Genero> = o.optJSONObject(n)?.let { m -> m.keys().asSequence().mapNotNull { k -> runCatching { k to Genero.valueOf(m.getString(k)) }.getOrNull() }.toMap() } ?: emptyMap()
        val an = o.optJSONObject("analisis")?.let { m ->
            m.keys().asSequence().mapNotNull { k -> m.optJSONArray(k)?.let { a -> k to Analisis(a.getDouble(0).toFloat(), a.getDouble(1).toFloat()) } }.toMap()
        } ?: emptyMap()
        fun conjunto(n: String) = o.optJSONArray(n)?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet()
        fun listas(n: String): Map<String, List<String>> = o.optJSONObject(n)?.let { m ->
            m.keys().asSequence().map { k -> val a = m.getJSONArray(k); k to (0 until a.length()).map { a.getString(it) } }.toMap()
        } ?: emptyMap()
        val propias = o.optJSONArray("propias")?.let { a ->
            (0 until a.length()).mapNotNull { i ->
                runCatching {
                    val j = a.getJSONObject(i)
                    val gs = j.optJSONArray("generos")?.let { g -> (0 until g.length()).mapNotNull { runCatching { Genero.valueOf(g.getString(it)) }.getOrNull() }.toSet() } ?: emptySet()
                    MezclaPropia(
                        j.getString("id"), j.getString("nombre"), j.optString("emoji", "🎧"), j.optLong("color", 0xFF7A1FA2),
                        gs, j.optDouble("bpmMin", 60.0).toFloat(), j.optDouble("bpmMax", 200.0).toFloat(),
                        j.optDouble("eMin", 0.0).toFloat(), j.optDouble("eMax", 1.0).toFloat(),
                    )
                }.getOrNull()
            }
        } ?: emptyList()
        Memoria(
            mapa("cancion"), mapa("propio"), mapa("artista"), conjunto("buscados"), an, conjunto("leidas"),
            listas("fijas"), listas("fuera").mapValues { it.value.toSet() }, propias,
        )
    }.getOrDefault(Memoria())

    @Synchronized fun guardar(ctx: Context, m: Memoria) = runCatching {
        val o = JSONObject()
        fun mapa(x: Map<String, Genero>) = JSONObject().also { j -> x.forEach { (k, v) -> j.put(k, v.name) } }
        o.put("cancion", mapa(m.generoCancion)).put("propio", mapa(m.generoPropio)).put("artista", mapa(m.generoArtista))
        o.put("buscados", org.json.JSONArray(m.artistaBuscado.toList()))
        o.put("leidas", org.json.JSONArray(m.etiquetaLeida.toList()))
        o.put("fijas", JSONObject().also { j -> m.fijas.forEach { (k, v) -> if (v.isNotEmpty()) j.put(k, org.json.JSONArray(v)) } })
        o.put("fuera", JSONObject().also { j -> m.fuera.forEach { (k, v) -> if (v.isNotEmpty()) j.put(k, org.json.JSONArray(v.toList())) } })
        o.put("propias", org.json.JSONArray().also { a ->
            m.propias.forEach { p ->
                a.put(JSONObject().put("id", p.id).put("nombre", p.nombre).put("emoji", p.emoji).put("color", p.color)
                    .put("generos", org.json.JSONArray(p.generos.map { it.name }))
                    .put("bpmMin", p.bpmMin.toDouble()).put("bpmMax", p.bpmMax.toDouble())
                    .put("eMin", p.energiaMin.toDouble()).put("eMax", p.energiaMax.toDouble()))
            }
        })
        o.put("analisis", JSONObject().also { j -> m.analisis.forEach { (k, v) -> j.put(k, org.json.JSONArray(listOf(v.bpm.toDouble(), v.energia.toDouble()))) } })
        val tmp = File(ctx.filesDir, "organizador.tmp"); tmp.writeText(o.toString()); tmp.renameTo(archivo(ctx))
    }

    /** El género de una canción: lo que elegiste > lo que trae el archivo > el artista conocido > lo que dijo internet. */
    fun generoDe(c: Cancion, m: Memoria): Genero? {
        m.generoPropio[c.id]?.let { return it }
        val porArtista = artistasDe(c).firstNotNullOfOrNull { a -> m.generoArtista[clave(a)] ?: conocidos[clave(a)] }
        val delArchivo = m.generoCancion[c.id]
        // el archivo dice algo genérico («Regional mexicano», «Latin»): el artista conocido lo precisa
        if (delArchivo != null && delArchivo != Genero.REGIONAL && delArchivo != Genero.POP_LATINO && delArchivo != Genero.OTRO) return delArchivo
        if (porArtista != null) return porArtista
        return delArchivo
    }

    /** Lee la etiqueta de género del archivo (si trae). */
    fun generoDelArchivo(ctx: Context, c: Cancion): Genero? = runCatching {
        val r = MediaMetadataRetriever()
        try { r.setDataSource(ctx, Uri.parse(c.mediaUri)); deTexto(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)) } finally { runCatching { r.release() } }
    }.getOrNull()

    /** Pregunta el género del artista a iTunes (gratis, sin cuenta). Solo si el usuario permite internet. */
    fun generoEnInternet(artista: String): Genero? = runCatching {
        val url = "https://itunes.apple.com/search?term=${URLEncoder.encode(artista, "UTF-8")}&entity=musicArtist&country=mx&limit=3"
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 12_000
        try {
            if (c.responseCode != 200) return null
            val o = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val r = o.optJSONArray("results") ?: return null
            val buscado = BuscadorLetras.normal(artista)
            (0 until r.length()).map { r.getJSONObject(it) }
                .firstOrNull { BuscadorLetras.normal(it.optString("artistName")).let { n -> n == buscado || n.contains(buscado) || buscado.contains(n) } }
                ?.optString("primaryGenreName")?.let { deTexto(it) }
        } finally { c.disconnect() }
    }.getOrNull()

    // ───────── análisis del sonido: ritmo (BPM) y energía ─────────
    /**
     * Con el audio ya bajado a ~5.5 kHz (el mismo que usa la huella): la «envolvente de golpes» cada 11.6 ms,
     * su autocorrelación da el pulso; la fuerza de los golpes y el volumen dan la energía.
     */
    fun analizar(pcm: FloatArray, tasa: Float): Analisis? {
        val salto = max(1, (tasa * .0116f).toInt())
        val n = pcm.size / salto - 1
        if (n < 600) return null
        val e = FloatArray(n)
        for (i in 0 until n) { var s = 0f; val o = i * salto; for (k in 0 until salto) { val v = pcm[o + k]; s += v * v }; e[i] = ln(1e-7f + s / salto) }
        val golpes = FloatArray(n)
        for (i in 2 until n) golpes[i] = max(0f, e[i] - (e[i - 1] + e[i - 2]) / 2)
        val prom = golpes.average().toFloat()
        for (i in golpes.indices) golpes[i] = max(0f, golpes[i] - prom)
        val dt = salto / tasa
        val minLag = (60f / 190f / dt).toInt(); val maxLag = (60f / 60f / dt).toInt()
        var mejor = 0f; var mejorLag = 0
        for (lag in minLag..min(maxLag, n / 3)) {
            var s = 0f
            for (i in lag until n) s += golpes[i] * golpes[i - lag]
            // se prefieren los pulsos de 90 a 150 (los que se sienten al bailar)
            val bpm = 60f / (lag * dt)
            val peso = (1f - abs(ln(bpm / 120f)) * .35f).coerceAtLeast(.4f)
            if (s * peso > mejor) { mejor = s * peso; mejorLag = lag }
        }
        if (mejorLag == 0) return null
        var bpm = 60f / (mejorLag * dt)
        while (bpm < 75) bpm *= 2
        while (bpm > 180) bpm /= 2
        var rms = 0.0
        for (v in pcm) rms += v * v
        val volumen = sqrt(rms / pcm.size).toFloat()
        val fuerza = golpes.average().toFloat()
        val energia = (fuerza * 6f + (ln(volumen + 1e-4f) + 4f) / 4f * .5f).coerceIn(0f, 1f)
        return Analisis(bpm, energia)
    }

    // ───────── las mezclas ─────────
    fun mezcla(tipo: Mezcla, canciones: List<Cancion>, m: Memoria): List<Cancion> {
        val conAnalisis = canciones.filter { m.analisis[it.id] != null }
        if (conAnalisis.isEmpty()) return emptyList()
        // la energía se compara contra TU música (así funciona igual si escuchas puro banda o puro rock)
        val orden = conAnalisis.map { m.analisis[it.id]!!.energia }.sorted()
        fun percentil(c: Cancion): Float {
            val x = m.analisis[c.id]!!.energia
            val i = orden.binarySearch(x).let { if (it < 0) -it - 1 else it }
            return i / max(1f, orden.size - 1f)
        }
        val g = { c: Cancion -> generoDe(c, m) }
        val bailables = setOf(Genero.SALSA, Genero.BACHATA, Genero.CUMBIA, Genero.MERENGUE, Genero.URBANO, Genero.BANDA, Genero.POP_LATINO, Genero.NORTENO)
        return when (tipo) {
            Mezcla.PESAS -> conAnalisis.filter { percentil(it) >= .55f && g(it) != Genero.BALADA }
                .sortedByDescending { percentil(it) }
            Mezcla.CARDIO -> conAnalisis.filter { val b = m.analisis[it.id]!!.bpm; (b in 118f..165f) && percentil(it) >= .4f && g(it) != Genero.BALADA }
                .sortedBy { abs(m.analisis[it.id]!!.bpm - 135f) }
            Mezcla.BAILAR -> conAnalisis.filter { c -> g(c) in bailables || (g(c) == null && m.analisis[c.id]!!.bpm in 95f..135f && percentil(c) >= .35f) }
                .sortedByDescending { percentil(it) }
            Mezcla.TRANQUILAS -> conAnalisis.filter { g(it) == Genero.BALADA || percentil(it) <= .25f }
                .sortedBy { percentil(it) }
        }
    }

    /** El lugar (0 a 1) de la energía de cada canción comparada con toda TU música. */
    fun percentiles(canciones: List<Cancion>, m: Memoria): Map<String, Float> {
        val con = canciones.filter { m.analisis[it.id] != null }
        if (con.isEmpty()) return emptyMap()
        val orden = con.map { m.analisis[it.id]!!.energia }.sorted()
        return con.associate { c ->
            val x = m.analisis[c.id]!!.energia
            val i = orden.binarySearch(x).let { if (it < 0) -it - 1 else it }
            c.id to i / max(1f, orden.size - 1f)
        }
    }

    /**
     * Tu mezcla con tus reglas. Si pediste géneros, la canción debe ser de alguno.
     * El ritmo y la energía solo se exigen si ya se midieron; si no cerraste el rango (todo abierto), no estorban.
     */
    fun mezclaPropia(p: MezclaPropia, canciones: List<Cancion>, m: Memoria): List<Cancion> {
        val pct = percentiles(canciones, m)
        val ritmoAbierto = p.bpmMin <= 60f && p.bpmMax >= 200f
        val energiaAbierta = p.energiaMin <= 0f && p.energiaMax >= 1f
        return canciones.filter { c ->
            if (p.generos.isNotEmpty() && generoDe(c, m) !in p.generos) return@filter false
            val a = m.analisis[c.id]
            if (a == null) return@filter ritmoAbierto && energiaAbierta
            // un ritmo puede medirse al doble o a la mitad: se acepta si cualquiera cae en el rango
            val bpmOk = ritmoAbierto || listOf(a.bpm, a.bpm * 2f, a.bpm / 2f).any { it in p.bpmMin..p.bpmMax }
            val e = pct[c.id] ?: 0f
            bpmOk && (energiaAbierta || e in p.energiaMin..p.energiaMax)
        }.sortedByDescending { pct[it.id] ?: 0f }
    }

    /**
     * Respeta lo que tú decidiste en una carpeta automática:
     * primero las que agregaste a mano (en tu orden), luego las de Jubi, sin las que quitaste.
     */
    fun conTusCambios(id: String, auto: List<Cancion>, todas: List<Cancion>, m: Memoria): List<Cancion> {
        val fuera = m.fuera[id].orEmpty()
        val fijasIds = m.fijas[id].orEmpty()
        if (fuera.isEmpty() && fijasIds.isEmpty()) return auto
        val porId = todas.associateBy { it.id }
        val fijas = fijasIds.mapNotNull { porId[it] }.filter { it.id !in fuera }
        val yaFijas = fijas.map { it.id }.toSet()
        return fijas + auto.filter { it.id !in fuera && it.id !in yaFijas }
    }
}

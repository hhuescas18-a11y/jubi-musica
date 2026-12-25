package com.vidayretiroconh.jubimusica.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

/** Resultado de buscar una letra en internet. */
sealed class ResultadoLetra {
    data class Sincronizada(val lrc: String) : ResultadoLetra()
    data class Simple(val texto: String) : ResultadoLetra()
    data object NoEncontrada : ResultadoLetra()
    data object SinInternet : ResultadoLetra()
    data class Error(val motivo: String) : ResultadoLetra()
}

/**
 * Busca letras en LRCLIB (lrclib.net): servicio comunitario, sin costo, sin publicidad
 * y sin cuenta. Solo se usa cuando hay internet y el "Modo sin datos" está apagado.
 */
object BuscadorLetras {
    private const val BASE = "https://lrclib.net/api"
    private const val AGENTE = "CocoteandoATM/8 (app personal; https://vidayretiroconh.com)"

    /** ¿Puede usarse internet ahora, según lo que eligió el usuario (nunca / solo Wi-Fi / siempre)? */
    fun permitido(context: Context, conexion: Conexion): Boolean {
        if (Red.app == null) Red.app = context.applicationContext
        Red.politica = conexion
        if (conexion == Conexion.NUNCA) return false
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return false
        return conexion == Conexion.TODAS ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    fun hayInternet(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    /** Quita acentos, signos y mayúsculas para comparar nombres. */
    fun normal(s: String) = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("""\p{M}"""), "").replace(Regex("""[^a-z0-9 ]"""), " ").replace(Regex("""\s+"""), " ").trim()

    /** "Grupo Frontera, Adelaido Solís III" → ["Grupo Frontera, Adelaido Solís III", "Grupo Frontera"]. */
    fun variantesArtista(a: String): List<String> {
        val limpio = a.trim()
        if (limpio.isEmpty()) return emptyList()
        val principal = limpio.split(Regex("""\s*(,|&|;|/|\s+feat\.?\s+|\s+ft\.?\s+|\s+featuring\s+|\s+x\s+|\s+y\s+|\s+con\s+)\s*""", RegexOption.IGNORE_CASE)).first().trim()
        return listOf(limpio, principal).filter { it.isNotBlank() }.distinct()
    }

    /** Variantes del título: tal cual, sin «(feat …)», sin «- Remastered», sin apóstrofos. */
    fun variantesTitulo(t: String): List<String> {
        val base = Limpieza.tituloParaBuscar(t)
        val sinFeat = base.replace(Regex("""[(\[]\s*(feat|ft|con|with)\.?[^)\]]*[)\]]""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+-\s+.*(remaster|version|versión|en vivo|live|remix|edit).*$""", RegexOption.IGNORE_CASE), "").trim()
        val sinSignos = sinFeat.replace("'", "").replace("’", "")
        return listOf(base, sinFeat, sinSignos).filter { it.isNotBlank() }.distinct()
    }

    /**
     * Busca la letra probando de todo: título y artista completos, solo el artista principal,
     * sin «feat», sin apóstrofos, y por texto libre. Prefiere la letra con tiempos y de la misma duración.
     * Si no hay en LRCLIB, intenta una segunda fuente (solo texto) para que ninguna canción se quede sin letra.
     */
    suspend fun buscar(context: Context, titulo: String, artista: String, duracionMs: Long): ResultadoLetra =
        withContext(Dispatchers.IO) {
            if (!hayInternet(context)) return@withContext ResultadoLetra.SinInternet
            val seg = duracionMs / 1000
            val titulos = variantesTitulo(titulo)
            val artistas = variantesArtista(artista)
            val principal = artistas.lastOrNull().orEmpty()
            val candidatos = mutableListOf<JSONObject>()
            val vistos = mutableSetOf<Long>()
            fun juntar(o: JSONObject) { val id = o.optLong("id", -1); if (id < 0 || vistos.add(id)) candidatos += o }
            fun conTiempos() = candidatos.any { it.optStringONull("syncedLyrics") != null && (seg <= 0 || abs(it.optDouble("duration", 0.0) - seg) <= 3) }
            var errores = 0
            fun intentar(url: String, lista: Boolean) {
                try {
                    val txt = pedir(url) ?: return
                    if (lista) JSONArray(txt).let { a -> for (i in 0 until a.length()) juntar(a.getJSONObject(i)) } else juntar(JSONObject(txt))
                } catch (e: Exception) { errores++ }
            }
            // 1) exacta (título + artista + duración)
            if (seg > 0) for (a in artistas) for (t in titulos.take(2)) { if (conTiempos()) break; intentar("$BASE/get?track_name=${enc(t)}&artist_name=${enc(a)}&duration=$seg", false) }
            // 2) búsqueda por campos
            if (!conTiempos()) for (a in artistas) for (t in titulos) { if (conTiempos()) break; intentar("$BASE/search?track_name=${enc(t)}&artist_name=${enc(a)}", true) }
            // 3) texto libre (título + artista principal) y solo el título
            if (!conTiempos()) for (t in titulos) { intentar("$BASE/search?q=${enc("$t $principal".trim())}", true); if (conTiempos()) break }
            if (!conTiempos()) for (t in titulos) intentar("$BASE/search?q=${enc(t)}", true)
            // solo las que son de verdad esta canción (título parecido y, si se sabe, el mismo artista)
            val tNorm = titulos.map { normal(it) }
            val aNorm = normal(principal)
            val buenas = candidatos.filter { o ->
                val nt = normal(o.optString("trackName")); val na = normal(o.optString("artistName"))
                val tituloOk = tNorm.any { t -> nt == t || nt.startsWith(t) || t.startsWith(nt) && nt.length >= 4 }
                val artistaOk = aNorm.isEmpty() || na.contains(aNorm) || aNorm.contains(na) && na.length >= 3 ||
                    aNorm.split(' ').filter { it.length >= 4 }.any { na.contains(it) }
                tituloOk && artistaOk
            }
            elegir(buenas, seg)?.let { return@withContext it }
            // 4) segunda fuente: solo texto (después la IA puede sincronizarla con la voz)
            for (a in artistas.reversed()) for (t in titulos) {
                runCatching { pedir("https://api.lyrics.ovh/v1/${encRuta(a)}/${encRuta(t)}") }.getOrNull()?.let { txt ->
                    val letra = runCatching { JSONObject(txt).optString("lyrics") }.getOrNull()?.trim()
                    if (!letra.isNullOrBlank() && letra.lines().count { it.isNotBlank() } >= 4) {
                        return@withContext ResultadoLetra.Simple(letra.replace(Regex("""^Paroles de la chanson.*\n"""), "").trim())
                    }
                }
            }
            if (errores > 0 && candidatos.isEmpty()) ResultadoLetra.Error("no se pudo conectar") else ResultadoLetra.NoEncontrada
        }

    private fun elegir(items: List<JSONObject>, seg: Long): ResultadoLetra? {
        fun dif(o: JSONObject) = if (seg > 0) abs(o.optDouble("duration", 0.0) - seg) else 0.0
        val validos = items.filter { !it.optBoolean("instrumental", false) }
        // con tiempos: misma duración (±15 s; si es otra edición, el afinador con IA corrige el desfase)
        val conSync = validos.filter { it.optStringONull("syncedLyrics") != null }
            .filter { seg <= 0 || dif(it) <= 15 }
            .minByOrNull { dif(it) }
        if (conSync != null) return ResultadoLetra.Sincronizada(conSync.getString("syncedLyrics"))
        val conTexto = validos.filter { it.optStringONull("plainLyrics") != null || it.optStringONull("syncedLyrics") != null }.minByOrNull { dif(it) }
        if (conTexto != null) return ResultadoLetra.Simple(conTexto.optStringONull("plainLyrics") ?: conTexto.getString("syncedLyrics").replace(Regex("""\[[0-9:.]+\]\s*"""), ""))
        return null
    }

    private fun pedir(url: String): String? {
        val c = Red.abrirHttp(url)
        c.connectTimeout = 12_000
        c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", AGENTE)
        c.setRequestProperty("Lrclib-Client", AGENTE)
        return try {
            when (c.responseCode) {
                200 -> c.inputStream.bufferedReader().use { it.readText() }
                404 -> null
                else -> throw IllegalStateException("respuesta ${c.responseCode}")
            }
        } finally {
            c.disconnect()
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun encRuta(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}

/** Limpia títulos de archivo para que la búsqueda encuentre la canción. */
object Limpieza {
    private val basura = Regex(
        """[(\[]\s*(video\s*oficial|official\s*(music\s*)?video|video\s*lyric|lyric\s*video|letra|lyrics?|audio\s*oficial|official\s*audio|en\s*vivo|live|hd|hq|4k|visualizer|videoclip|clip\s*oficial)[^)\]]*[)\]]""",
        RegexOption.IGNORE_CASE,
    )

    fun tituloParaBuscar(t: String): String =
        t.replace(basura, "").replace(Regex("""\s{2,}"""), " ").trim().trim('-', '–', ' ')

    /** "Artista - Título" → par (artista, título) cuando el archivo no trae etiquetas. */
    fun deNombreArchivo(nombre: String): Pair<String, String> {
        val base = nombre.substringBeforeLast('.').replace('_', ' ').trim()
        val partes = base.split(Regex("""\s+[-–—]\s+"""), limit = 2)
        return if (partes.size == 2) partes[0].trim() to tituloParaBuscar(partes[1])
        else "" to tituloParaBuscar(base)
    }

    /** Nombre seguro para una carpeta del sistema de archivos. */
    fun nombreSeguro(s: String): String =
        s.replace(Regex("""[\\/:*?"<>|#%&{}$!'@+`=]"""), " ")
            .replace(Regex("""\s{2,}"""), " ").trim().take(80).ifBlank { "Cancion" }
}

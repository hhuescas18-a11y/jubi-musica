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
    private const val AGENTE = "JubiMusica/1.0 (app personal; https://vidayretiroconh.com)"

    /** ¿Puede usarse internet ahora, según lo que eligió el usuario (nunca / solo Wi-Fi / siempre)? */
    fun permitido(context: Context, conexion: Conexion): Boolean {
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

    suspend fun buscar(context: Context, titulo: String, artista: String, duracionMs: Long): ResultadoLetra =
        withContext(Dispatchers.IO) {
            if (!hayInternet(context)) return@withContext ResultadoLetra.SinInternet
            val t = Limpieza.tituloParaBuscar(titulo)
            val a = artista.trim()
            val seg = duracionMs / 1000
            try {
                // 1) Búsqueda exacta por título, artista y duración
                if (a.isNotEmpty() && seg > 0) {
                    val url = "$BASE/get?track_name=${enc(t)}&artist_name=${enc(a)}&duration=$seg"
                    pedir(url)?.let { txt ->
                        elegir(listOf(JSONObject(txt)), seg)?.let { return@withContext it }
                    }
                }
                // 2) Búsqueda amplia y se elige la de duración más parecida
                val url2 = if (a.isNotEmpty()) "$BASE/search?track_name=${enc(t)}&artist_name=${enc(a)}"
                else "$BASE/search?q=${enc(t)}"
                val lista = pedir(url2)?.let { JSONArray(it) }
                if (lista != null && lista.length() > 0) {
                    elegir(List(lista.length()) { lista.getJSONObject(it) }, seg)?.let { return@withContext it }
                }
                // 3) Último intento: título + artista como texto libre
                if (a.isNotEmpty()) {
                    val lista3 = pedir("$BASE/search?q=${enc("$a $t")}")?.let { JSONArray(it) }
                    if (lista3 != null && lista3.length() > 0) {
                        elegir(List(lista3.length()) { lista3.getJSONObject(it) }, seg)?.let { return@withContext it }
                    }
                }
                ResultadoLetra.NoEncontrada
            } catch (e: Exception) {
                ResultadoLetra.Error(e.message ?: "error de red")
            }
        }

    private fun elegir(items: List<JSONObject>, seg: Long): ResultadoLetra? {
        fun dif(o: JSONObject) = if (seg > 0) abs(o.optDouble("duration", 0.0) - seg) else 0.0
        val validos = items.filter { !it.optBoolean("instrumental", false) }
        val conSync = validos.filter { it.optStringONull("syncedLyrics") != null }
            .filter { seg <= 0 || dif(it) <= 8 }
            .minByOrNull { dif(it) }
        if (conSync != null) return ResultadoLetra.Sincronizada(conSync.getString("syncedLyrics"))
        val conTexto = validos.filter { it.optStringONull("plainLyrics") != null }.minByOrNull { dif(it) }
        if (conTexto != null) return ResultadoLetra.Simple(conTexto.getString("plainLyrics"))
        return null
    }

    private fun pedir(url: String): String? {
        val c = URL(url).openConnection() as HttpURLConnection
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

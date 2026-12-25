package com.vidayretiroconh.jubimusica.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URLEncoder

/**
 * Portadas en alta calidad: busca la portada OFICIAL del disco en el catálogo público de Apple Music
 * (gratis, sin cuenta y sin anuncios) y la baja grande (1 500 × 1 500). Solo cuando TÚ la pides,
 * y siempre respetando Ajustes › Internet y datos.
 *
 * Cuánto gasta: buscar ≈ 10–20 KB; cada portada que escoges ≈ 300–600 KB.
 */
object Portadas {

    /** Una portada que encontró: de qué canción y disco, y sus direcciones (chica para ver, grande para guardar). */
    data class Opcion(val cancion: String, val artista: String, val disco: String, val chica: String, val grande: String, val parecido: Float)

    /** El tamaño que se guarda: más nítido que lo que ocupa la portada en una tele 4K, sin llenar tu celular. */
    const val LADO = 1500

    /** Busca hasta 8 portadas para esa canción, la más parecida primero. Gasta muy poco (solo texto). */
    fun buscar(titulo: String, artista: String): List<Opcion> {
        val limpio = titulo.replace(Regex("""\((?:[^)]*(?:video|letra|lyric|oficial|official|audio|en vivo|live)[^)]*)\)""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\[[^]]*]"""), "").replace(Regex("""\s+"""), " ").trim()
        val termino = (artista.takeIf { it.isNotBlank() && !it.equals("desconocido", true) }?.let { "$it " } ?: "") + limpio
        val url = "https://itunes.apple.com/search?term=${URLEncoder.encode(termino, "UTF-8")}&entity=song&country=mx&limit=15"
        val c = Red.abrirHttp(url)
        c.connectTimeout = 10_000; c.readTimeout = 12_000
        val texto = try { if (c.responseCode != 200) return emptyList(); c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
        val r = JSONObject(texto).optJSONArray("results") ?: return emptyList()
        val buscadoT = BuscadorLetras.normal(limpio); val buscadoA = BuscadorLetras.normal(artista)
        return (0 until r.length()).map { r.getJSONObject(it) }.mapNotNull { o ->
            val arte = o.optString("artworkUrl100").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val t = o.optString("trackName"); val a = o.optString("artistName")
            val nt = BuscadorLetras.normal(t); val na = BuscadorLetras.normal(a)
            var p = 0f
            if (nt == buscadoT) p += 2f else if (nt.contains(buscadoT) || buscadoT.contains(nt)) p += 1f
            if (buscadoA.isNotBlank() && (na == buscadoA || na.contains(buscadoA) || buscadoA.contains(na))) p += 1.5f
            Opcion(t, a, o.optString("collectionName"), arte.replace("100x100bb", "400x400bb"), arte.replace("100x100bb", "${LADO}x${LADO}bb"), p)
        }.distinctBy { it.grande }.sortedByDescending { it.parecido }.take(8)
    }

    /** Baja la portada grande y la deja lista para guardar (JPG de alta calidad). */
    fun bajar(o: Opcion): ByteArray? = runCatching {
        val c = Red.abrirHttp(o.grande)
        c.connectTimeout = 10_000; c.readTimeout = 20_000
        val bytes = try { if (c.responseCode != 200) return null; c.inputStream.use { it.readBytes() } } finally { c.disconnect() }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val lado = maxOf(bmp.width, bmp.height)
        val b = if (lado > LADO) Bitmap.createScaledBitmap(bmp, bmp.width * LADO / lado, bmp.height * LADO / lado, true) else bmp
        ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }.toByteArray()
    }.getOrNull()
}

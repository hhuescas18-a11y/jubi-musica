package com.vidayretiroconh.jubimusica.playback

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * La app recuerda lo que estabas oyendo: la lista, la canción y el segundo exacto.
 * Al volver a abrir la app (o al tocar play en el widget con la app cerrada) sigue donde te quedaste.
 * Se guarda en el celular, en un archivo chiquito de la app; nada sale a internet.
 */
object Recuerdo {

    data class Ultima(val id: String, val titulo: String, val artista: String, val portada: String?, val posMs: Long, val durMs: Long)

    private fun archivo(ctx: Context) = File(ctx.applicationContext.filesDir, "ultima_cancion.json")
    @Volatile private var ultimoGuardado = 0L

    /** Guarda (como mucho cada 4 segundos, salvo que [ya]). */
    fun guardar(ctx: Context, p: Player, ya: Boolean = false) {
        if (p.mediaItemCount == 0) return
        val ahora = SystemClock.elapsedRealtime()
        if (!ya && ahora - ultimoGuardado < 4000) return
        ultimoGuardado = ahora
        runCatching {
            val n = p.mediaItemCount
            val actual = p.currentMediaItemIndex.coerceIn(0, n - 1)
            // se guardan hasta 500 canciones alrededor de la actual
            val desde = (actual - 250).coerceAtLeast(0)
            val hasta = (desde + 500).coerceAtMost(n)
            val items = JSONArray()
            for (i in desde until hasta) {
                val m = p.getMediaItemAt(i)
                val md = m.mediaMetadata
                items.put(JSONObject()
                    .put("id", m.mediaId)
                    .put("uri", m.localConfiguration?.uri?.toString() ?: continue)
                    .put("t", md.title?.toString() ?: "")
                    .put("a", md.artist?.toString() ?: "")
                    .put("al", md.albumTitle?.toString() ?: "")
                    .put("art", md.artworkUri?.toString() ?: ""))
            }
            val o = JSONObject()
                .put("items", items)
                .put("indice", actual - desde)
                .put("pos", p.currentPosition.coerceAtLeast(0))
                .put("dur", p.duration.takeIf { it > 0 } ?: 0L)
                .put("aleatorio", p.shuffleModeEnabled)
                .put("repetir", p.repeatMode)
            val f = archivo(ctx)
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(o.toString())
            tmp.renameTo(f)
        }
    }

    private fun leer(ctx: Context): JSONObject? = runCatching { JSONObject(archivo(ctx).readText()) }.getOrNull()

    /** Lo último que sonaba (para el widget y la tarjeta «Seguir escuchando»). */
    fun ultima(ctx: Context): Ultima? {
        val o = leer(ctx) ?: return null
        val items = o.optJSONArray("items") ?: return null
        val i = o.optInt("indice", 0).coerceIn(0, (items.length() - 1).coerceAtLeast(0))
        val it = items.optJSONObject(i) ?: return null
        return Ultima(it.optString("id"), it.optString("t"), it.optString("a"), it.optString("art").takeIf { s -> s.isNotBlank() }, o.optLong("pos"), o.optLong("dur"))
    }

    /**
     * Si el reproductor está vacío, le pone la lista que tenías, en la canción y el segundo exactos (en pausa).
     * Regresa true si restauró algo.
     */
    fun restaurar(ctx: Context, p: Player): Boolean {
        if (p.mediaItemCount > 0) return false
        val o = leer(ctx) ?: return false
        val arr = o.optJSONArray("items") ?: return false
        val items = (0 until arr.length()).mapNotNull { k ->
            val j = arr.optJSONObject(k) ?: return@mapNotNull null
            val uri = j.optString("uri").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            MediaItem.Builder().setMediaId(j.optString("id")).setUri(Uri.parse(uri))
                .setMediaMetadata(MediaMetadata.Builder()
                    .setTitle(j.optString("t")).setArtist(j.optString("a").ifBlank { null })
                    .setAlbumTitle(j.optString("al").ifBlank { null })
                    .setArtworkUri(j.optString("art").takeIf { it.isNotBlank() }?.let(Uri::parse))
                    .setIsPlayable(true).setIsBrowsable(false).build())
                .build()
        }
        if (items.isEmpty()) return false
        val i = o.optInt("indice", 0).coerceIn(items.indices)
        return runCatching {
            p.shuffleModeEnabled = o.optBoolean("aleatorio", false)
            p.repeatMode = o.optInt("repetir", Player.REPEAT_MODE_OFF)
            p.setMediaItems(items, i, o.optLong("pos", 0))
            p.prepare()
            true
        }.getOrDefault(false)
    }

    /** Quita de lo guardado las canciones que ya no existen (si borraste alguna). */
    fun olvidar(ctx: Context) { runCatching { archivo(ctx).delete() } }
}

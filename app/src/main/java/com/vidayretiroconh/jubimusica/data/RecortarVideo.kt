package com.vidayretiroconh.jubimusica.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

/** Datos de un video: duración y proporción (ancho/alto ya girado). */
data class InfoVideo(val duracionMs: Long, val aspecto: Float)

object RecortarVideo {

    fun info(ctx: Context, uri: Uri): InfoVideo? = runCatching {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, uri)
            val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toFloatOrNull() ?: 16f
            val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toFloatOrNull() ?: 9f
            val giro = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            InfoVideo(dur, if (giro == 90 || giro == 270) h / w else w / h)
        } finally { r.release() }
    }.getOrNull()

    /** Cuadritos del video repartidos a lo largo (para la tira donde se eligen los 10 segundos). */
    fun cuadros(ctx: Context, uri: Uri, cuantos: Int, duracionMs: Long): List<Bitmap> = runCatching {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, uri)
            (0 until cuantos).mapNotNull { i ->
                val us = (duracionMs * 1000L * (i + .5f) / cuantos).toLong()
                if (android.os.Build.VERSION.SDK_INT >= 27) r.getScaledFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 160, 160)
                else r.getFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
        } finally { r.release() }
    }.getOrDefault(emptyList())

    /**
     * Corta el pedazo elegido (máximo 10 s), le quita el sonido y lo deja ligero (720 de alto).
     * Lo hace el propio celular, sin internet. Devuelve el archivo o null si falló.
     */
    @androidx.annotation.OptIn(UnstableApi::class)
    suspend fun cortar(ctx: Context, fuente: Uri, inicioMs: Long, finMs: Long, alProgreso: (Float) -> Unit): File? = withContext(Dispatchers.Main) {
        val salida = File(ctx.cacheDir, "portada-${System.currentTimeMillis()}.mp4")
        val ok = suspendCancellableCoroutine { cont ->
            val item = MediaItem.Builder().setUri(fuente)
                .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(inicioMs).setEndPositionMs(finMs).build())
                .build()
            val editado = EditedMediaItem.Builder(item)
                .setRemoveAudio(true)
                .setEffects(Effects(emptyList(), listOf(Presentation.createForHeight(720))))
                .build()
            val tr = Transformer.Builder(ctx)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        if (cont.isActive) cont.resume(true)
                    }
                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        if (cont.isActive) cont.resume(false)
                    }
                })
                .build()
            runCatching { tr.start(editado, salida.absolutePath) }.onFailure { if (cont.isActive) cont.resume(false) }
            val mano = Handler(Looper.getMainLooper())
            val avance = ProgressHolder()
            val reloj = object : Runnable {
                override fun run() {
                    if (!cont.isActive) return
                    if (tr.getProgress(avance) == Transformer.PROGRESS_STATE_AVAILABLE) alProgreso(avance.progress / 100f)
                    mano.postDelayed(this, 200)
                }
            }
            mano.post(reloj)
            cont.invokeOnCancellation { runCatching { tr.cancel() } }
        }
        if (ok && salida.length() > 0) salida else { salida.delete(); null }
    }
}

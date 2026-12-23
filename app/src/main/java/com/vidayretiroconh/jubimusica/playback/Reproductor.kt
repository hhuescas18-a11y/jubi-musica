package com.vidayretiroconh.jubimusica.playback

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import com.vidayretiroconh.jubimusica.data.Cancion

/**
 * Un solo reproductor para toda la app. La pantalla lo usa directo y el servicio
 * lo comparte con la pantalla de bloqueo, el Bluetooth y los audífonos.
 */
object Reproductor {
    @Volatile
    private var instancia: ExoPlayer? = null

    /** Los "renderers" llevan un procesador que copia el sonido al analizador de las ondas. */
    @androidx.annotation.OptIn(UnstableApi::class)
    private fun fabrica(context: Context) = object : DefaultRenderersFactory(context) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean,
        ): AudioSink = DefaultAudioSink.Builder(context)
            // primero el ecualizador y los efectos; después el analizador (así las ondas ven lo que oyes)
            .setAudioProcessors(arrayOf(ProcesadorSonido(), TeeAudioProcessor(AnalizadorAudio)))
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .build()
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    fun obtener(context: Context): ExoPlayer =
        instancia ?: synchronized(this) {
            instancia ?: ExoPlayer.Builder(context.applicationContext, fabrica(context.applicationContext))
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    /* handleAudioFocus = */ true,
                )
                .setHandleAudioBecomingNoisy(true) // se pausa si desconectas los audífonos
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .setSeekBackIncrementMs(10_000)
                .setSeekForwardIncrementMs(10_000)
                .build()
                .also { instancia = it }
        }

    fun liberar() {
        synchronized(this) {
            instancia?.release()
            instancia = null
        }
    }

    fun item(c: Cancion): MediaItem = MediaItem.Builder()
        .setMediaId(c.id)
        .setUri(Uri.parse(c.mediaUri))
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(c.titulo)
                .setArtist(c.artista.ifBlank { null })
                .setAlbumTitle(c.album.ifBlank { null })
                .setArtworkUri(c.portadaUri?.substringBefore('#')?.let(Uri::parse))
                .setIsPlayable(true)
                .setIsBrowsable(false)
                .build(),
        )
        .build()

    /**
     * Fuente de karaoke: la canción original (para el video y los datos) + el archivo de 4 canales
     * (voz y música separadas). Se prefiere el audio del archivo de karaoke.
     */
    @androidx.annotation.OptIn(UnstableApi::class)
    fun fuenteKaraoke(context: Context, c: Cancion, wav: java.io.File): androidx.media3.exoplayer.source.MediaSource {
        val fabrica = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(context)
        val original = fabrica.createMediaSource(item(c))
        val karaoke = androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(androidx.media3.datasource.DefaultDataSource.Factory(context))
            .createMediaSource(MediaItem.fromUri(Uri.fromFile(wav)))
        return androidx.media3.exoplayer.source.MergingMediaSource(true, true, original, karaoke)
    }

    /** Cambia la canción [indice] por su versión karaoke (o regresa a la normal) sin perder el lugar. */
    @androidx.annotation.OptIn(UnstableApi::class)
    fun cambiarKaraoke(context: Context, indice: Int, c: Cancion, wav: java.io.File?) {
        val p = obtener(context)
        if (indice !in 0 until p.mediaItemCount) return
        val actual = indice == p.currentMediaItemIndex
        val pos = if (actual) p.currentPosition else 0L
        val sonaba = p.isPlaying
        // si hay dos sonidos (original y karaoke) se prefiere el de karaoke; con uno solo no cambia nada
        if (wav != null) p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .setPreferredAudioMimeType(androidx.media3.common.MimeTypes.AUDIO_RAW).build()
        if (wav != null) p.addMediaSource(indice + 1, fuenteKaraoke(context, c, wav)) else p.addMediaItem(indice + 1, item(c))
        p.removeMediaItem(indice)
        if (actual) { p.seekTo(indice, pos); if (sonaba) p.play() }
    }

    /** Pone una lista y empieza en la canción [inicio]. */
    fun tocar(context: Context, lista: List<Cancion>, inicio: Int, aleatorio: Boolean = false) {
        if (lista.isEmpty()) return
        val p = obtener(context)
        p.shuffleModeEnabled = aleatorio
        p.setMediaItems(lista.map(::item), inicio.coerceIn(lista.indices), 0L)
        p.repeatMode = Player.REPEAT_MODE_OFF
        p.prepare()
        p.play()
    }
}

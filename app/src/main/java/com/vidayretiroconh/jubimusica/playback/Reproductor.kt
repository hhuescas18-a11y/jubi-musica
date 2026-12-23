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

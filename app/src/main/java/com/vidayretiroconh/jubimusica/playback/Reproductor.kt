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
        ): AudioSink {
            val real = DefaultAudioSink.Builder(context)
                // primero el ecualizador y los efectos; después el analizador (así las ondas ven lo que oyes)
                .setAudioProcessors(arrayOf(ProcesadorSonido(), TeeAudioProcessor(AnalizadorAudio)))
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .build()
            // le avisa al analizador el tiempo de lo que entra y de lo que ya se oye,
            // para que los efectos latan EXACTO con la música (la bocina y el Bluetooth tardan en sonar)
            return object : androidx.media3.exoplayer.audio.ForwardingAudioSink(real) {
                private var ultimaMarca = Long.MIN_VALUE
                override fun handleBuffer(buffer: java.nio.ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
                    if (presentationTimeUs != ultimaMarca) { ultimaMarca = presentationTimeUs; AnalizadorAudio.marcarEntrada(presentationTimeUs) }
                    return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
                }
                override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
                    val p = super.getCurrentPositionUs(sourceEnded)
                    if (p != AudioSink.CURRENT_POSITION_NOT_SET) AnalizadorAudio.marcarOido(p)
                    return p
                }
                override fun flush() { ultimaMarca = Long.MIN_VALUE; super.flush() }
            }
        }
    }

    /** El reproductor solo si ya existe (el widget no debe crearlo de la nada). */
    fun siExiste(): ExoPlayer? = instancia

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
                .also { it.addListener(guardiaTele); instancia = it }
        }

    /** true mientras la app mueve el reproductor del celular solo para seguir a la tele (no es una orden tuya). */
    @Volatile var moviendoParaTele = false

    /**
     * Mientras suena en la tele, el celular no toca: si alguien da «play» aquí (notificación,
     * audífonos, reloj, widget…) la orden se le manda a la tele.
     */
    private val guardiaTele = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying && Transmision.activa && !moviendoParaTele) {
                instancia?.pause()
                if (!Transmision.estado.value.sonando) Transmision.playPausa()
            }
        }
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
     * Fuente de karaoke.
     * - Canción de solo audio: se toca directo el archivo de 4 canales (voz y música separadas).
     * - Video: el video original + el sonido de karaoke, y se elige a la fuerza el sonido de 4 canales.
     */
    @androidx.annotation.OptIn(UnstableApi::class)
    fun fuenteKaraoke(context: Context, c: Cancion, wav: java.io.File): androidx.media3.exoplayer.source.MediaSource {
        val karaokeItem = item(c).buildUpon().setUri(Uri.fromFile(wav)).build()
        val karaoke = androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(androidx.media3.datasource.DefaultDataSource.Factory(context))
            .createMediaSource(karaokeItem)
        if (!c.esVideo) return karaoke
        val original = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(context).createMediaSource(item(c))
        return androidx.media3.exoplayer.source.MergingMediaSource(true, true, original, karaoke)
    }

    /** En un video con dos sonidos, escoge el de 4 canales (karaoke) en cuanto el reproductor los conoce. */
    @androidx.annotation.OptIn(UnstableApi::class)
    private val elegirSonidoKaraoke = object : Player.Listener {
        override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
            val p = instancia ?: return
            val grupo = tracks.groups.firstOrNull { g ->
                g.type == C.TRACK_TYPE_AUDIO && (0 until g.length).any { g.getTrackFormat(it).channelCount == 4 }
            } ?: return
            if (grupo.isSelected) return
            val pista = (0 until grupo.length).first { grupo.getTrackFormat(it).channelCount == 4 }
            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                .setOverrideForType(androidx.media3.common.TrackSelectionOverride(grupo.mediaTrackGroup, pista)).build()
        }
    }

    /** Cambia la canción [indice] por su versión karaoke (o regresa a la normal) sin perder el lugar. */
    @androidx.annotation.OptIn(UnstableApi::class)
    fun cambiarKaraoke(context: Context, indice: Int, c: Cancion, wav: java.io.File?) {
        val p = obtener(context)
        if (indice !in 0 until p.mediaItemCount) return
        val actual = indice == p.currentMediaItemIndex
        val pos = if (actual) p.currentPosition else 0L
        val sonaba = p.isPlaying
        p.removeListener(elegirSonidoKaraoke)
        if (wav != null) {
            if (c.esVideo) p.addListener(elegirSonidoKaraoke)
            p.addMediaSource(indice + 1, fuenteKaraoke(context, c, wav))
        } else {
            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_AUDIO).build()
            p.addMediaItem(indice + 1, item(c))
        }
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

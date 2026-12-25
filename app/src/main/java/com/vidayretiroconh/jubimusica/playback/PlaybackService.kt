package com.vidayretiroconh.jubimusica.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import com.vidayretiroconh.jubimusica.widget.Widgets
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.media3.session.MediaSessionService
import com.vidayretiroconh.jubimusica.MainActivity

/**
 * Servicio que mantiene la música sonando con la pantalla apagada y muestra los
 * controles en la notificación, la pantalla de bloqueo, el reloj y el coche.
 */
class PlaybackService : MediaSessionService() {
    private var sesion: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val abrirApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val p = Reproductor.obtener(this)
        // con la app cerrada (por ejemplo, play desde el widget): sigue donde te quedaste
        Recuerdo.restaurar(this, p)
        sesion = MediaSession.Builder(this, p)
            .setSessionActivity(abrirApp)
            .setCallback(object : MediaSession.Callback {
                // el sistema (panel de música, audífonos) pide «seguir con lo último»
                override fun onPlaybackResumption(
                    mediaSession: MediaSession, controller: MediaSession.ControllerInfo,
                ): com.google.common.util.concurrent.ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                    val pl = mediaSession.player
                    if (pl.mediaItemCount == 0) Recuerdo.restaurar(this@PlaybackService, pl)
                    val items = (0 until pl.mediaItemCount).map { pl.getMediaItemAt(it) }
                    return com.google.common.util.concurrent.Futures.immediateFuture(
                        MediaSession.MediaItemsWithStartPosition(items, pl.currentMediaItemIndex.coerceAtLeast(0), pl.currentPosition),
                    )
                }
            })
            .build()
        // el widget se entera al instante de cada cambio, y mientras suena avanza la letra y la barra
        p.addListener(oyente)
        reloj = alcance.launch {
            while (true) {
                if ((p.isPlaying || Transmision.estado.value.sonando) && Widgets.hay(this@PlaybackService)) Widgets.latido(this@PlaybackService)
                if (p.isPlaying) Recuerdo.guardar(this@PlaybackService, p)
                delay(1000)
            }
        }
        Widgets.actualizar(this)
    }

    private val alcance = MainScope()
    private var reloj: Job? = null
    private val oyente = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(
                    Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_MEDIA_METADATA_CHANGED, Player.EVENT_PLAYBACK_STATE_CHANGED,
                )
            ) Widgets.actualizar(this@PlaybackService)
            // se guarda al cambiar de canción o al pausar (así no se pierde dónde ibas)
            if (events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_POSITION_DISCONTINUITY))
                Recuerdo.guardar(this@PlaybackService, player, ya = !player.isPlaying || events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION))
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = sesion

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = sesion?.player
        p?.let { Recuerdo.guardar(this, it, ya = true) }
        // Si no está sonando nada al cerrar la app, se apaga todo para no gastar batería
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        reloj?.cancel()
        runCatching { Reproductor.siExiste()?.removeListener(oyente) }
        Widgets.actualizar(this)
        sesion?.run {
            release()
        }
        sesion = null
        // El reproductor no se libera aquí: la pantalla puede seguir usándolo.
        super.onDestroy()
    }
}

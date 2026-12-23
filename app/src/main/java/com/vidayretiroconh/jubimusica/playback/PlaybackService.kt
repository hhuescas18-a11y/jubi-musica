package com.vidayretiroconh.jubimusica.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.session.MediaSession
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
        sesion = MediaSession.Builder(this, Reproductor.obtener(this))
            .setSessionActivity(abrirApp)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = sesion

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = sesion?.player
        // Si no está sonando nada al cerrar la app, se apaga todo para no gastar batería
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        sesion?.run {
            release()
        }
        sesion = null
        // El reproductor no se libera aquí: la pantalla puede seguir usándolo.
        super.onDestroy()
    }
}

package com.vidayretiroconh.jubimusica.playback

import android.content.Context
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionProvider
import com.google.android.gms.cast.framework.media.CastMediaOptions

/**
 * Cómo se conecta la app con los aparatos de Google (Nest Hub, bocinas Nest, Chromecast, Google TV).
 * Usa el reproductor estándar de Google: no requiere registro ni pago.
 */
class OpcionesCast : OptionsProvider {
    override fun getCastOptions(context: Context): CastOptions {
        // la notificación con los controles la pone la app (ServicioTele), para que no salgan dos
        val medios = CastMediaOptions.Builder()
            .setNotificationOptions(null)
            .build()
        return CastOptions.Builder()
            .setReceiverApplicationId(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID)
            .setCastMediaOptions(medios)
            .setStopReceiverApplicationWhenEndingSession(true)
            .build()
    }

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}

package com.vidayretiroconh.jubimusica.playback

import android.content.Context
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionProvider
import com.google.android.gms.cast.framework.media.CastMediaOptions
import com.google.android.gms.cast.framework.media.NotificationOptions
import com.vidayretiroconh.jubimusica.MainActivity

/**
 * Cómo se conecta la app con los aparatos de Google (Nest Hub, bocinas Nest, Chromecast, Google TV).
 * Usa el reproductor estándar de Google: no requiere registro ni pago.
 */
class OpcionesCast : OptionsProvider {
    override fun getCastOptions(context: Context): CastOptions {
        val aviso = NotificationOptions.Builder()
            .setTargetActivityClassName(MainActivity::class.java.name)
            .build()
        val medios = CastMediaOptions.Builder()
            .setNotificationOptions(aviso)
            .setExpandedControllerActivityClassName(MainActivity::class.java.name)
            .build()
        return CastOptions.Builder()
            .setReceiverApplicationId(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID)
            .setCastMediaOptions(medios)
            .setStopReceiverApplicationWhenEndingSession(true)
            .build()
    }

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}

package com.vidayretiroconh.jubimusica.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.vidayretiroconh.jubimusica.MainActivity
import com.vidayretiroconh.jubimusica.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Mientras la música suena en la tele, este servicio mantiene vivo el celular
 * (aunque apagues la pantalla o cambies de app) para que la tele pueda pedir cada canción.
 * Muestra una notificación con los controles y «Regresar al celular».
 */
class ServicioTele : Service() {

    private val alcance = MainScope()
    private var observando: Job? = null
    private var despierto: PowerManager.WakeLock? = null
    private var wifi: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            TOCAR -> Transmision.playPausa()
            SIGUIENTE -> Transmision.siguiente()
            ANTERIOR -> Transmision.anterior()
            REGRESAR -> { Transmision.regresarAlCelular(); terminar(); return START_NOT_STICKY }
        }
        if (!Transmision.activa) { terminar(); return START_NOT_STICKY }
        canal(this)
        runCatching {
            ServiceCompat.startForeground(
                this, ID, aviso(),
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0,
            )
        }.onFailure { terminar(); return START_NOT_STICKY }
        if (despierto == null) runCatching {
            despierto = (getSystemService(Context.POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "cocoteando:tele").apply { setReferenceCounted(false); acquire(6 * 60 * 60 * 1000L) }
            @Suppress("DEPRECATION")
            wifi = (applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager)
                .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "cocoteando:tele").apply { setReferenceCounted(false); acquire() }
        }
        if (observando == null) observando = alcance.launch {
            Transmision.estado.map { Triple(it.aparato?.nombre, it.cancionId, it.sonando to it.conectando) }.distinctUntilChanged().collect {
                if (!Transmision.activa) terminar()
                else runCatching { (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(ID, aviso()) }
            }
        }
        return START_NOT_STICKY
    }

    private fun terminar() {
        runCatching { despierto?.release() }; despierto = null
        runCatching { wifi?.release() }; wifi = null
        observando?.cancel(); observando = null
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    override fun onDestroy() {
        runCatching { despierto?.release() }
        runCatching { wifi?.release() }
        alcance.cancel()
        super.onDestroy()
    }

    private fun orden(accion: String, codigo: Int): PendingIntent = PendingIntent.getService(
        this, codigo, Intent(this, ServicioTele::class.java).setAction(accion),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun aviso(): Notification {
        val e = Transmision.estado.value
        val a = e.aparato
        val c = Transmision.pistaActual()
        val abrir = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(R.drawable.n_tele)
            .setContentTitle(c?.titulo ?: "Cocoteando ATM")
            .setContentText(
                (if (e.conectando) "Conectando con " else "${a?.emoji ?: "📺"} Sonando en ") + (a?.nombre ?: "la tele") +
                    (c?.artista?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
            )
            .setContentIntent(abrir)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(R.drawable.w_anterior, "Anterior", orden(ANTERIOR, 1))
            .addAction(if (e.sonando) R.drawable.w_pausa else R.drawable.w_play, if (e.sonando) "Pausa" else "Tocar", orden(TOCAR, 2))
            .addAction(R.drawable.w_siguiente, "Siguiente", orden(SIGUIENTE, 3))
            .addAction(R.drawable.n_tele, "Regresar al celular", orden(REGRESAR, 4))
            .build()
    }

    companion object {
        private const val CANAL = "tele"
        private const val ID = 7
        const val TOCAR = "tele.TOCAR"
        const val SIGUIENTE = "tele.SIGUIENTE"
        const val ANTERIOR = "tele.ANTERIOR"
        const val REGRESAR = "tele.REGRESAR"

        private fun canal(ctx: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CANAL) == null) {
                nm.createNotificationChannel(NotificationChannel(CANAL, "Música en la tele", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Controles mientras tu música suena en la tele, el Nest Hub o las bocinas"
                    setShowBadge(false)
                })
            }
        }

        fun iniciar(ctx: Context) {
            runCatching { ContextCompat.startForegroundService(ctx, Intent(ctx, ServicioTele::class.java)) }
        }
    }
}

package com.vidayretiroconh.jubimusica.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.vidayretiroconh.jubimusica.JubiApp
import com.vidayretiroconh.jubimusica.R
import com.vidayretiroconh.jubimusica.ui.EstadoKaraoke
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * La fila de canciones que se están convirtiendo en karaoke. Vive fuera de la pantalla:
 * se guarda en el celular y la trabaja [TrabajoKaraoke] con su notificación, así sigue aunque cierres la app
 * (y si el celular la detiene, retoma donde se quedó).
 */
object ColaKaraoke {
    /** Lo que se está preparando ahorita (la pantalla lo enseña). */
    val estado = MutableStateFlow(EstadoKaraoke())
    /** Cada canción que termina: (id, error o null si quedó lista). */
    val terminadas = MutableSharedFlow<Pair<String, String?>>(extraBufferCapacity = 64)

    private const val TRABAJO = "karaoke_fila"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("karaoke_cola", Context.MODE_PRIVATE)

    @Synchronized fun ids(ctx: Context): List<String> =
        prefs(ctx).getString("cola", "").orEmpty().split('\n').filter { it.isNotBlank() }

    @Synchronized private fun guardar(ctx: Context, l: List<String>) { prefs(ctx).edit().putString("cola", l.joinToString("\n")).apply() }

    /** Agrega canciones al final de la fila (sin repetir) y arranca el trabajo si no estaba corriendo. */
    @Synchronized fun agregar(ctx: Context, nuevas: List<String>) {
        val l = ids(ctx).toMutableList()
        nuevas.forEach { if (it !in l && !SeparadorVoz.listo(ctx, it)) l += it }
        guardar(ctx, l)
        estado.value = estado.value.copy(pendientes = (l.size - if (estado.value.preparando != null) 1 else 0).coerceAtLeast(0))
        arrancar(ctx)
    }

    @Synchronized fun quitar(ctx: Context, id: String) { guardar(ctx, ids(ctx) - id) }

    /** Cuánto tarda TU celular por cada minuto de canción (medido de verdad); null si todavía no se sabe. */
    fun ritmo(ctx: Context, maxima: Boolean): Float? = prefs(ctx).getFloat(if (maxima) "ritmo_max" else "ritmo", -1f).takeIf { it > 0f }

    fun medir(ctx: Context, maxima: Boolean, tardoMs: Long, duracionMs: Long) {
        if (duracionMs < 20_000 || tardoMs <= 0) return
        val r = tardoMs.toFloat() / duracionMs
        val k = if (maxima) "ritmo_max" else "ritmo"
        val antes = prefs(ctx).getFloat(k, -1f)
        prefs(ctx).edit().putFloat(k, if (antes > 0f) antes * .6f + r * .4f else r).apply()
    }

    /** Detiene todo y vacía la fila. */
    @Synchronized fun cancelar(ctx: Context) {
        guardar(ctx, emptyList())
        WorkManager.getInstance(ctx).cancelUniqueWork(TRABAJO)
        estado.value = EstadoKaraoke()
    }

    fun arrancar(ctx: Context) {
        if (ids(ctx).isEmpty()) return
        val w = OneTimeWorkRequestBuilder<TrabajoKaraoke>()
            .setBackoffCriteria(androidx.work.BackoffPolicy.LINEAR, 20, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        // si ya hay uno corriendo, este se forma detrás (así nunca se pierde una canción que llegó justo al terminar)
        WorkManager.getInstance(ctx).enqueueUniqueWork(TRABAJO, ExistingWorkPolicy.APPEND_OR_REPLACE, w)
    }

    // ── notificación ──
    const val CANAL = "karaoke"
    const val NOTIF = 4107

    fun notificacion(ctx: Context, titulo: String, texto: String, avance: Float): android.app.Notification {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CANAL) == null)
            nm.createNotificationChannel(NotificationChannel(CANAL, "Preparando karaoke", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Avance de las canciones que se están convirtiendo en karaoke"; setShowBadge(false)
            })
        val abrir = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.let {
            PendingIntent.getActivity(ctx, 41, it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        }
        return NotificationCompat.Builder(ctx, CANAL)
            .setSmallIcon(R.drawable.n_karaoke)
            .setContentTitle(titulo).setContentText(texto)
            .apply { if (avance < 1f) setProgress(1000, (avance * 1000).toInt().coerceIn(0, 1000), avance <= 0f) }
            .setOngoing(avance < 1f).setOnlyAlertOnce(true).setSilent(true)
            .setContentIntent(abrir)
            .build()
    }

    fun infoPrimerPlano(ctx: Context, titulo: String, texto: String, avance: Float): ForegroundInfo {
        val n = notificacion(ctx, titulo, texto, avance)
        return when {
            Build.VERSION.SDK_INT >= 35 -> ForegroundInfo(NOTIF, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING)
            Build.VERSION.SDK_INT >= 29 -> ForegroundInfo(NOTIF, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else -> ForegroundInfo(NOTIF, n)
        }
    }
}

/** Trabaja la fila del karaoke de una en una, con su notificación de avance. */
class TrabajoKaraoke(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun getForegroundInfo(): ForegroundInfo =
        ColaKaraoke.infoPrimerPlano(applicationContext, "Preparando karaoke 🎤", "Separando la voz de la música…", 0f)

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val app = ctx as? JubiApp ?: return Result.success()
        // con su notificación, Android lo deja trabajar el tiempo que haga falta (si no se puede, trabaja igual por turnos)
        runCatching { setForeground(getForegroundInfo()) }
        if (!app.biblioteca.estado.value.lista) runCatching { app.biblioteca.cargar() }
        var hechas = 0
        try {
            while (true) {
                val fila = ColaKaraoke.ids(ctx)
                val id = fila.firstOrNull() ?: break
                val c = app.biblioteca.estado.value.canciones.firstOrNull { it.id == id }
                if (c == null || SeparadorVoz.listo(ctx, id)) { ColaKaraoke.quitar(ctx, id); continue }
                val inicio = SystemClock.elapsedRealtime()
                val faltan = fila.size - 1
                ColaKaraoke.estado.value = EstadoKaraoke(id, "Empezando", 0f, faltan, inicio)
                var ultimaNotif = 0L
                val error = SeparadorVoz.preparar(ctx, c.mediaUri, id, doble = app.prefs.ajustes.value.karaokeMaxima) { etapa, f ->
                    val pend = (ColaKaraoke.ids(ctx).size - 1).coerceAtLeast(0)
                    ColaKaraoke.estado.value = EstadoKaraoke(id, etapa, f, pend, inicio)
                    val ahora = SystemClock.elapsedRealtime()
                    if (ahora - ultimaNotif > 1500) {
                        ultimaNotif = ahora
                        val t = "«${c.titulo}» · ${(f * 100).toInt()} %" + if (pend > 0) " · faltan $pend" else ""
                        runCatching { setForegroundAsync(ColaKaraoke.infoPrimerPlano(ctx, "Preparando karaoke 🎤", t, f)) }
                    }
                }
                ColaKaraoke.quitar(ctx, id)
                if (error == null) { hechas++; ColaKaraoke.medir(ctx, app.prefs.ajustes.value.karaokeMaxima, SystemClock.elapsedRealtime() - inicio, c.duracionMs) }
                ColaKaraoke.terminadas.tryEmit(id to error)
            }
        } finally {
            ColaKaraoke.estado.value = EstadoKaraoke()
        }
        // aviso final (se puede quitar con el dedo)
        if (hechas > 0) runCatching {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            val n = ColaKaraoke.notificacion(ctx, "¡Karaoke listo! 🍻", if (hechas == 1) "1 canción lista para cantar" else "$hechas canciones listas para cantar", 1f)
            nm.notify(ColaKaraoke.NOTIF + 1, n)
        }
        return Result.success()
    }
}

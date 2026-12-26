package com.vidayretiroconh.jubimusica.data

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import android.content.Context
import android.net.Uri
import android.os.BatteryManager
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.vidayretiroconh.jubimusica.JubiApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * Estudia el ADN de las canciones solito, sin que el usuario haga nada:
 * - la canción que está sonando, en cuanto empieza (unos segundos);
 * - todas las demás en segundo plano;
 * - la voz (la parte pesada, con la IA del karaoke) solo mientras el celular se carga.
 */
object ServicioAdn {
    private val candado = Mutex()
    /** En las pruebas automáticas (Robolectric) no hay sonido real que estudiar: no se hace nada. */
    private val enPrueba = android.os.Build.FINGERPRINT?.contains("robolectric", ignoreCase = true) == true

    /**
     * Tiene ADN de verdad: el archivo existe Y es de la versión actual. (Antes bastaba con que existiera,
     * y las canciones estudiadas con una versión vieja se quedaban para siempre sin ADN nuevo.)
     */
    fun tiene(ctx: Context, id: String) = AdnCancion.valido(AdnCancion.archivo(ctx, id))
    fun leer(ctx: Context, id: String): AdnCancion? = AdnCancion.leer(AdnCancion.archivo(ctx, id))

    /** Avance real: cuántas canciones ya tienen su ADN listo de cuántas hay, y si se está estudiando ahorita. */
    data class Avance(val listas: Int = 0, val total: Int = 0, val estudiando: Boolean = false, val actual: String = "")
    val avance = kotlinx.coroutines.flow.MutableStateFlow(Avance())

    /** Cuenta (sin estudiar nada) cuántas ya están listas. */
    fun contar(ctx: Context, ids: List<String>) {
        val n = ids.count { tiene(ctx, it) }
        avance.value = avance.value.copy(listas = n, total = ids.size)
    }

    fun cargando(ctx: Context): Boolean {
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return false
        return bm.isCharging
    }

    /** El ADN sin la voz (rápido). */
    suspend fun basico(ctx: Context, c: Cancion): AdnCancion? = if (enPrueba) null else candado.withLock {
        withContext(Dispatchers.Default) {
            leer(ctx, c.id)?.let { return@withContext it }
            val pcm = runCatching { SeparadorVoz.decodificar(ctx, Uri.parse(c.mediaUri)) {} }.getOrNull() ?: return@withContext null
            val trabajo = coroutineContext.job
            val adn = runCatching { EstudioAdn.estudiar(pcm) { !trabajo.isActive } }.getOrNull() ?: return@withContext null
            // si ya tiene karaoke hecho, la voz sale gratis de ahí
            vozDeKaraoke(ctx, c.id)?.let { (v, t) -> EstudioAdn.agregarVoz(adn, v, t) }
            adn.guardar(AdnCancion.archivo(ctx, c.id))
            val a = avance.value; if (a.total > 0) avance.value = a.copy(listas = (a.listas + 1).coerceAtMost(a.total))
            adn
        }
    }

    /** Agrega la fuerza de la voz (con la IA). Pesado: solo se llama cargando. */
    suspend fun voz(ctx: Context, c: Cancion): Boolean = if (enPrueba) false else candado.withLock {
        withContext(Dispatchers.Default) {
            val adn = leer(ctx, c.id) ?: return@withContext false
            if (adn.voz != null) return@withContext true
            val (v, t) = vozDeKaraoke(ctx, c.id) ?: run {
                val pcm = runCatching { SeparadorVoz.decodificar(ctx, Uri.parse(c.mediaUri)) {} }.getOrNull() ?: return@withContext false
                SeparadorVoz.energiaVoz(ctx, pcm) ?: return@withContext false
            }
            EstudioAdn.agregarVoz(adn, v, t)
            adn.guardar(AdnCancion.archivo(ctx, c.id))
            if (AdnActual.id == c.id) AdnActual.adn = adn
            true
        }
    }

    /** Si la canción ya tiene karaoke (voz y música separadas), la energía se mide directo del archivo. */
    private fun vozDeKaraoke(ctx: Context, id: String): Pair<FloatArray, FloatArray>? = runCatching {
        val f = SeparadorVoz.archivo(ctx, id)
        if (!f.exists() || f.length() < 1000) return null
        RandomAccessFile(f, "r").use { r ->
            val datos = ((r.length() - 44) / 8).toInt()          // 4 canales de 16 bits
            val cuadros = datos / 1024
            val voz = FloatArray(cuadros); val todo = FloatArray(cuadros)
            val buf = ByteArray(1024 * 8)
            r.seek(44)
            for (k in 0 until cuadros) {
                r.readFully(buf)
                val sb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                var ev = 0.0; var et = 0.0
                for (i in 0 until 1024) {
                    val vl = sb.get(i * 4) / 32768.0; val vr = sb.get(i * 4 + 1) / 32768.0
                    val ml = sb.get(i * 4 + 2) / 32768.0; val mr = sb.get(i * 4 + 3) / 32768.0
                    ev += vl * vl + vr * vr; et += (vl + ml) * (vl + ml) + (vr + mr) * (vr + mr)
                }
                voz[k] = ev.toFloat(); todo[k] = et.toFloat()
            }
            voz to todo
        }
    }.getOrNull()

    /** Programa el trabajo en segundo plano (se llama al abrir la app y al importar canciones). */
    fun programar(ctx: Context, ahora: Boolean = false) {
        if (enPrueba) return
        val wm = WorkManager.getInstance(ctx)
        val basico = OneTimeWorkRequestBuilder<TrabajoAdn>()
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            // si se acaba su turno (Android da ~10 min por vez), vuelve a los pocos segundos a seguir donde se quedó
            .setBackoffCriteria(androidx.work.BackoffPolicy.LINEAR, 15, TimeUnit.SECONDS)
            .build()
        wm.enqueueUniqueWork("adn_basico", if (ahora) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, basico)
        val conVoz = PeriodicWorkRequestBuilder<TrabajoAdn>(6, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiresCharging(true).setRequiresBatteryNotLow(true).build())
            .build()
        wm.enqueueUniquePeriodicWork("adn_voz", ExistingPeriodicWorkPolicy.KEEP, conVoz)
    }
}

/** El trabajo de fondo: primero el ADN rápido de todas; luego, si el celular se está cargando, la voz. */
class TrabajoAdn(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? JubiApp ?: return Result.success()
        val biblio = app.biblioteca
        if (!biblio.estado.value.lista) runCatching { biblio.cargar() }
        // primero las que más escuchas y las recién agregadas: son las que vas a poner
        val canciones = biblio.estado.value.canciones
            .sortedWith(compareByDescending<Cancion> { it.msEscuchado }.thenByDescending { it.agregadaEn })
        ServicioAdn.contar(applicationContext, canciones.map { it.id })
        val inicio = android.os.SystemClock.elapsedRealtime()
        // turno de 8 minutos: Android corta a los 10; mejor pausar limpio y volver enseguida
        val turnoMs = 8 * 60_000L
        try {
            for (c in canciones) {
                coroutineContext.ensureActive()
                if (ServicioAdn.tiene(applicationContext, c.id)) continue
                if (android.os.SystemClock.elapsedRealtime() - inicio > turnoMs) return Result.retry()
                ServicioAdn.avance.value = ServicioAdn.avance.value.copy(estudiando = true, actual = c.titulo)
                ServicioAdn.basico(applicationContext, c)
            }
            ServicioAdn.contar(applicationContext, canciones.map { it.id })
            for (c in canciones) {
                coroutineContext.ensureActive()
                if (!ServicioAdn.cargando(applicationContext)) break
                if (android.os.SystemClock.elapsedRealtime() - inicio > turnoMs) return Result.retry()
                ServicioAdn.voz(applicationContext, c)
            }
        } finally {
            ServicioAdn.avance.value = ServicioAdn.avance.value.copy(estudiando = false, actual = "")
        }
        return Result.success()
    }
}

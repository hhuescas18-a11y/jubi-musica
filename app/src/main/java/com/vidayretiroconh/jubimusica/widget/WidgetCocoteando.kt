package com.vidayretiroconh.jubimusica.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.vidayretiroconh.jubimusica.JubiApp
import com.vidayretiroconh.jubimusica.MainActivity
import com.vidayretiroconh.jubimusica.R
import com.vidayretiroconh.jubimusica.data.Ambiente
import com.vidayretiroconh.jubimusica.data.Letra
import com.vidayretiroconh.jubimusica.data.Paleta
import com.vidayretiroconh.jubimusica.playback.PlaybackService
import com.vidayretiroconh.jubimusica.playback.Reproductor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/**
 * Widget de la pantalla de inicio: chico (2×2), mediano (4×2) y grande (4×4) en uno solo que se acomoda
 * al tamaño. Toma los colores del Ambiente vivo de la hora (sin internet), muestra la portada, la letra
 * que se está cantando, controles, karaoke y tus carpetas. Lleva el nombre Cocoteando ATM.
 */
class WidgetCocoteando : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = Widgets.actualizar(ctx)

    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, opciones: Bundle) = Widgets.actualizar(ctx)

    override fun onEnabled(ctx: Context) = Widgets.programarReloj(ctx, true)
    override fun onDisabled(ctx: Context) = Widgets.programarReloj(ctx, false)

    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            Widgets.TOCAR, Widgets.SIGUIENTE, Widgets.ANTERIOR, Widgets.ATRAS10, Widgets.ADELANTE10 -> Widgets.mandar(ctx, intent.action!!, goAsync())
            Widgets.BUSCAR -> Widgets.mandar(ctx, Widgets.BUSCAR, goAsync(), intent.getIntExtra(Widgets.EXTRA_PARTE, 0))
            Widgets.RELOJ -> Widgets.actualizar(ctx)
            else -> super.onReceive(ctx, intent)
        }
    }
}

object Widgets {
    const val TOCAR = "com.vidayretiroconh.jubimusica.widget.TOCAR"
    const val SIGUIENTE = "com.vidayretiroconh.jubimusica.widget.SIGUIENTE"
    const val ANTERIOR = "com.vidayretiroconh.jubimusica.widget.ANTERIOR"
    const val RELOJ = "com.vidayretiroconh.jubimusica.widget.RELOJ"
    const val ATRAS10 = "com.vidayretiroconh.jubimusica.widget.ATRAS10"
    const val ADELANTE10 = "com.vidayretiroconh.jubimusica.widget.ADELANTE10"
    const val BUSCAR = "com.vidayretiroconh.jubimusica.widget.BUSCAR"
    const val EXTRA_PARTE = "parte"
    private val segmentos = intArrayOf(R.id.w_s0, R.id.w_s1, R.id.w_s2, R.id.w_s3, R.id.w_s4, R.id.w_s5, R.id.w_s6, R.id.w_s7, R.id.w_s8, R.id.w_s9)
    const val EXTRA_DESTINO = "widget_destino"

    private val alcance = MainScope()
    private var letraId: String? = null
    private var letra: Letra? = null
    private var portadaUri: String? = null
    private var portada: Bitmap? = null
    private var ultimaLinea = -2
    private var ultimaPaleta = ""
    private var ultimoCompleto = 0L

    private fun ids(ctx: Context): IntArray =
        AppWidgetManager.getInstance(ctx).getAppWidgetIds(ComponentName(ctx, WidgetCocoteando::class.java))

    fun hay(ctx: Context) = runCatching { ids(ctx).isNotEmpty() }.getOrDefault(false)

    /** Cada 15 minutos (sin despertar el celular) se revisan los colores de la hora. */
    fun programarReloj(ctx: Context, prender: Boolean) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(ctx, 9, Intent(ctx, WidgetCocoteando::class.java).setAction(RELOJ), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (prender) am.setInexactRepeating(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + AlarmManager.INTERVAL_FIFTEEN_MINUTES, AlarmManager.INTERVAL_FIFTEEN_MINUTES, pi)
        else am.cancel(pi)
    }

    /** Los botones del widget mandan la orden por la sesión de música (así arranca bien aunque la app esté cerrada). */
    fun mandar(ctx: Context, accion: String, pendiente: android.content.BroadcastReceiver.PendingResult, parte: Int = 0) {
        val app = ctx.applicationContext
        val tv = com.vidayretiroconh.jubimusica.playback.Transmision
        if (tv.activa) {
            // suena en la tele: los botones del widget le mandan la orden a la tele
            val dur = tv.estado.value.duracionMs
            when (accion) {
                TOCAR -> tv.playPausa(); SIGUIENTE -> tv.siguiente(); ANTERIOR -> tv.anterior()
                ATRAS10 -> tv.irA((tv.posicionAhora() - 10_000).coerceAtLeast(0))
                ADELANTE10 -> tv.irA(if (dur > 0) (tv.posicionAhora() + 10_000).coerceAtMost(dur - 1000) else tv.posicionAhora() + 10_000)
                BUSCAR -> if (dur > 0) tv.irA(dur * parte.coerceIn(0, 9) / 10)
            }
            actualizar(app); pendiente.finish(); return
        }
        val p = Reproductor.siExiste()
        if ((p == null || p.mediaItemCount == 0) && com.vidayretiroconh.jubimusica.playback.Recuerdo.ultima(app) == null) {
            // no hay nada cargado ni nada guardado: se abre la app
            app.startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(EXTRA_DESTINO, "inicio"))
            pendiente.finish(); return
        }
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val futuro = MediaController.Builder(app, token).buildAsync()
        futuro.addListener({
            val c = runCatching { futuro.get() }.getOrNull()
            if (c != null) {
                when (accion) {
                    TOCAR -> if (c.isPlaying) c.pause() else { if (c.playbackState == Player.STATE_IDLE) c.prepare(); c.play() }
                    SIGUIENTE -> c.seekToNextMediaItem()
                    ANTERIOR -> if (c.currentPosition > 3000) c.seekTo(0) else c.seekToPreviousMediaItem()
                    ATRAS10 -> c.seekTo((c.currentPosition - 10_000).coerceAtLeast(0))
                    ADELANTE10 -> { val d = c.duration; c.seekTo(if (d > 0) (c.currentPosition + 10_000).coerceAtMost(d - 1000) else c.currentPosition + 10_000) }
                    BUSCAR -> { val d = c.duration; if (d > 0) c.seekTo(d * parte.coerceIn(0, 9) / 10) }
                }
                c.release()
            }
            actualizar(app)
            pendiente.finish()
        }, MoreExecutors.directExecutor())
    }

    internal fun abrir(ctx: Context, codigo: Int, destino: String): PendingIntent =
        PendingIntent.getActivity(
            ctx, 100 + codigo,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra(EXTRA_DESTINO, destino),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun buscar(ctx: Context, parte: Int): PendingIntent =
        PendingIntent.getBroadcast(ctx, 40 + parte, Intent(ctx, WidgetCocoteando::class.java).setAction(BUSCAR).putExtra(EXTRA_PARTE, parte), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun orden(ctx: Context, accion: String, codigo: Int): PendingIntent =
        PendingIntent.getBroadcast(ctx, codigo, Intent(ctx, WidgetCocoteando::class.java).setAction(accion), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /**
     * Redibuja todos los widgets. Se llama al cambiar de canción, al tocar/pausar, al cambiar de línea
     * de letra y cada cuarto de hora para los colores. Debe llamarse en el hilo principal.
     */
    fun actualizar(ctx: Context) {
        val app = ctx.applicationContext
        val todos = runCatching { ids(app) }.getOrNull() ?: return
        if (todos.isEmpty()) return
        val mgr = AppWidgetManager.getInstance(app)
        val datos = runCatching { leerDatos(app) }.getOrNull() ?: return
        for (id in todos) runCatching { mgr.updateAppWidget(id, vistas(app, mgr, id, datos)) }
        WidgetsCarpetas.actualizar(app)
    }

    /** Solo la letra y la barra (cada segundo mientras suena y la pantalla está prendida). */
    fun latido(ctx: Context) {
        val app = ctx.applicationContext
        if (!(app.getSystemService(PowerManager::class.java)?.isInteractive ?: true)) return
        val todos = runCatching { ids(app) }.getOrNull() ?: return
        if (todos.isEmpty()) return
        val d = runCatching { leerDatos(app) }.getOrNull() ?: return
        val pal = d.paleta.nombre + d.paleta.cielo[1]
        if (pal != ultimaPaleta && SystemClock.elapsedRealtime() - ultimoCompleto > 60_000) { actualizar(app); return }
        val mgr = AppWidgetManager.getInstance(app)
        val cambioLinea = d.linea != ultimaLinea
        ultimaLinea = d.linea
        for (id in todos) runCatching {
            val lay = disenoPara(mgr.getAppWidgetOptions(id))
            if (lay == R.layout.widget_chico) return@runCatching
            val v = RemoteViews(app.packageName, lay)
            v.setProgressBar(R.id.w_progreso, 1000, d.progreso, false)
            if (cambioLinea && d.conLetra) {
                v.setTextViewText(R.id.w_letra, d.textoLinea)
                if (lay == R.layout.widget_grande) v.setTextViewText(R.id.w_letra2, d.textoSiguiente)
            }
            if (lay == R.layout.widget_grande) v.setTextViewText(R.id.w_hora, d.hora)
            mgr.partiallyUpdateAppWidget(id, v)
        }
    }

    private class Datos(
        val titulo: String, val artista: String, val sonando: Boolean, val hay: Boolean,
        val textoLinea: String, val textoSiguiente: String, val linea: Int, val progreso: Int, val hora: String,
        val paleta: Paleta, val carpetas: List<Triple<String, String, Long>>,
        val opacidad: Float = 1f, val conLetra: Boolean = true, val fondoPortada: Boolean = false,
        val diseno: Int = 0,
        val barra: Boolean = true, val diez: Boolean = true, val pasar: Boolean = true, val mic: Boolean = true, val cristal: Boolean = true,
    )

    private fun leerDatos(app: Context): Datos {
        val ja = app as? JubiApp
        val ajustes = ja?.prefs?.ajustes?.value
        val paleta0 = if (ajustes != null) Ambiente.ahora(ajustes) else Ambiente.presets[0]
        // color fijo: el widget siempre del mismo color, aunque cambie tu ambiente
        val fijo = ajustes?.widgetColor ?: 0L
        val paleta = if (fijo == 0L) paleta0 else {
            fun osc(c: Long, f: Float): Long { val r = ((c shr 16) and 0xFF) * f; val g = ((c shr 8) and 0xFF) * f; val b = (c and 0xFF) * f
                return 0xFF000000L or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong() }
            paleta0.copy(cielo = listOf(fijo, osc(fijo, .55f), osc(fijo, .22f)), acento = fijo, neon = listOf(fijo, osc(fijo, .7f)))
        }
        val p = Reproductor.siExiste()
        val item = p?.currentMediaItem
        val md = p?.mediaMetadata ?: androidx.media3.common.MediaMetadata.EMPTY
        // con la app cerrada, el widget enseña lo último que estabas oyendo
        val rec = if (item == null) com.vidayretiroconh.jubimusica.playback.Recuerdo.ultima(app) else null
        val id = item?.mediaId ?: rec?.id
        val c = id?.let { cid -> ja?.biblioteca?.estado?.value?.canciones?.firstOrNull { it.id == cid } }
        // portada (se guarda la última para no leerla cada vez)
        val uriPortada = c?.portadaUri?.substringBefore('#') ?: md.artworkUri?.toString() ?: rec?.portada?.substringBefore('#')
        if (uriPortada != portadaUri) {
            portadaUri = uriPortada; portada = null
            if (uriPortada != null) alcance.launch {
                val b = withContext(Dispatchers.IO) { cargarPortada(app, Uri.parse(uriPortada)) }
                if (portadaUri == uriPortada) { portada = b; actualizar(app) }
            }
        }
        // letra de la canción que suena
        if (id != letraId) {
            letraId = id; letra = null; ultimaLinea = -2
            if (c != null && ja != null) alcance.launch {
                val l = runCatching { ja.biblioteca.leerLetra(c) }.getOrNull()
                if (letraId == id) { letra = l; latido(app) }
            }
        }
        val tv = com.vidayretiroconh.jubimusica.playback.Transmision
        val enTele = tv.activa
        val pos = if (enTele) tv.posicionAhora() else if (item != null) p?.currentPosition ?: 0L else rec?.posMs ?: 0L
        val l = letra
        var linea = -1
        if (l != null && l.sincronizada) for (i in l.lineas.indices) { if (l.lineas[i].tiempoMs <= pos + 150) linea = i else break }
        val txt = if (l == null) "" else if (!l.sincronizada) "" else l.lineas.getOrNull(linea)?.texto?.ifBlank { "♪" } ?: "♪"
        val sig = l?.takeIf { it.sincronizada }?.lineas?.getOrNull(linea + 1)?.texto ?: ""
        val dur = if (enTele) tv.estado.value.duracionMs else if (item != null) p?.duration ?: 0L else rec?.durMs ?: 0L
        val prog = if (dur > 0) (pos * 1000 / dur).toInt().coerceIn(0, 1000) else 0
        val hora = if (dur > 0) "%d:%02d / %d:%02d".format(pos / 60000, pos / 1000 % 60, dur / 60000, dur / 1000 % 60) else ""
        val est = ja?.biblioteca?.estado?.value
        val carpetas = if (est == null || ajustes?.widgetCarpetas == 2) emptyList() else if (ajustes?.widgetCarpetas == 0)
            est.carpetas.sortedBy { it.orden }.take(6).map { Triple(it.id, "${it.emoji} ${it.nombre}", it.color) }
        else {
            // las que más escuchas: cuenta el tiempo real escuchado de las canciones de cada carpeta
            val porId = est.canciones.associateBy { it.id }
            val tuyas = est.carpetas.map { cp -> Triple(cp.id, "${cp.emoji} ${cp.nombre}", cp.color) to cp.canciones.sumOf { porId[it]?.msEscuchado ?: 0L } }
            val favs = est.canciones.filter { it.favorita }
            val especiales = listOfNotNull(
                (Triple(com.vidayretiroconh.jubimusica.ui.Especial.MAS, "🔥 Las que más escucho", 0xFFB5532EL) to Long.MAX_VALUE).takeIf { est.canciones.any { it.msEscuchado > 0 } },
                (Triple(com.vidayretiroconh.jubimusica.ui.Especial.FAVORITAS, "❤️ Favoritas", 0xFFC2185BL) to favs.sumOf { it.msEscuchado }).takeIf { favs.isNotEmpty() },
            )
            (especiales + tuyas.filter { it.second > 0 }.sortedByDescending { it.second } + tuyas.filter { it.second == 0L })
                .map { it.first }.distinctBy { it.first }.take(6)
        }
        return Datos(
            titulo = md.title?.toString() ?: c?.titulo ?: rec?.titulo ?: "Cocoteando ATM",
            artista = md.artist?.toString() ?: c?.artista ?: rec?.artista ?: if (item == null) "Toca para abrir tu música" else "",
            sonando = if (enTele) tv.estado.value.sonando else p?.isPlaying == true, hay = item != null || rec != null,
            textoLinea = txt, textoSiguiente = sig, linea = linea, progreso = prog, hora = hora,
            paleta = paleta, carpetas = carpetas,
            opacidad = (ajustes?.widgetOpacidad ?: 1f).coerceIn(.2f, 1f), conLetra = ajustes?.widgetLetra ?: true, fondoPortada = ajustes?.widgetFondoPortada ?: false, diseno = ajustes?.widgetDiseno ?: 0,
            barra = ajustes?.widgetBarra ?: true, diez = ajustes?.widgetDiez ?: true, pasar = ajustes?.widgetPasar ?: true, mic = ajustes?.widgetMic ?: true, cristal = ajustes?.widgetBotonesCristal ?: true,
        )
    }

    /** Para las fotos automáticas: el widget con datos de ejemplo. */
    internal fun demo(app: Context, lay: Int, wDp: Int, hDp: Int, p: Paleta): RemoteViews = armar(
        app, lay, wDp, hDp,
        Datos(
            "Te Metiste", "Ariel Camacho y Los Plebes Del Rancho", true, true,
            "Te metiste en mi cabeza", "y no te puedo sacar", 4, 420, "1:12 / 2:51", p,
            listOf(Triple("a", "🎺 Banda MS", 0xFF1F6B4A), Triple("b", "🔥 Para el gimnasio", 0xFFB8264A), Triple("c", "💃 Para bailar", 0xFF5B3A8C)),
        ),
    )

    private fun disenoPara(op: Bundle): Int {
        val w = op.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 250)
        val h = op.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 120)
        return when {
            w < 200 -> R.layout.widget_chico
            h < 230 -> R.layout.widget_mediano
            else -> R.layout.widget_grande
        }
    }

    /** Un solo diseño según el tamaño que tiene el widget (así las imágenes caben en la memoria del widget). */
    private fun vistas(app: Context, mgr: AppWidgetManager, id: Int, d: Datos): RemoteViews {
        val op = mgr.getAppWidgetOptions(id)
        ultimaPaleta = d.paleta.nombre + d.paleta.cielo[1]
        ultimoCompleto = SystemClock.elapsedRealtime()
        val lay = disenoPara(op)
        val w = op.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 250)
        val h = op.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 120)
        return armar(app, lay, w, h, d)
    }

    private fun armar(app: Context, lay: Int, wDp: Int, hDp: Int, d: Datos): RemoteViews {
        val v = RemoteViews(app.packageName, lay)
        val dens = app.resources.displayMetrics.density
        val escala = min(1f, 360f / (max(wDp, hDp) * dens))   // imágenes chicas: el widget tiene límite de memoria
        val fw = (wDp * dens * escala).toInt().coerceAtLeast(60); val fh = (hDp * dens * escala).toInt().coerceAtLeast(60)
        v.setImageViewBitmap(R.id.w_fondo, fondo(d.paleta, fw, fh, 22 * dens * escala, if (d.fondoPortada) portada else null, d.diseno))
        v.setInt(R.id.w_fondo, "setImageAlpha", (d.opacidad * 255).toInt().coerceIn(40, 255))
        v.setImageViewBitmap(R.id.w_portada, redonda(app, portada, d.paleta, 200, d.diseno))
        v.setTextViewText(R.id.w_titulo, d.titulo)
        v.setTextViewText(R.id.w_marca, "🥥 Cocoteando ATM · ${d.paleta.emoji} ${d.paleta.nombre}")
        v.setImageViewBitmap(R.id.w_play_fondo, circulo(d.paleta.acento, 96))
        v.setImageViewResource(R.id.w_play, if (d.sonando) R.drawable.w_pausa else R.drawable.w_play)
        val icono = if (claro(d.paleta.acento)) 0xFF1E1233.toInt() else 0xFFFFFFFF.toInt()
        v.setInt(R.id.w_play, "setColorFilter", icono)
        v.setOnClickPendingIntent(R.id.w_play, orden(app, TOCAR, 1))
        v.setOnClickPendingIntent(R.id.w_raiz, abrir(app, 0, "reproductor"))
        v.setOnClickPendingIntent(R.id.w_portada, abrir(app, 0, "reproductor"))
        if (lay != R.layout.widget_chico) {
            v.setTextViewText(R.id.w_artista, d.artista)
            v.setTextViewText(R.id.w_letra, d.textoLinea)
            v.setViewVisibility(R.id.w_letra, if (d.conLetra) android.view.View.VISIBLE else android.view.View.INVISIBLE)
            v.setProgressBar(R.id.w_progreso, 1000, d.progreso, false)
            // la barra se toca para brincar: 10 pedacitos (0 %, 10 %, … 90 %)
            segmentos.forEachIndexed { i, s -> v.setOnClickPendingIntent(s, buscar(app, i)) }
            v.setOnClickPendingIntent(R.id.w_atras10, orden(app, ATRAS10, 4))
            v.setOnClickPendingIntent(R.id.w_adelante10, orden(app, ADELANTE10, 5))
            v.setOnClickPendingIntent(R.id.w_siguiente, orden(app, SIGUIENTE, 2))
            v.setOnClickPendingIntent(R.id.w_anterior, orden(app, ANTERIOR, 3))
            v.setOnClickPendingIntent(R.id.w_karaoke, abrir(app, 1, "karaoke"))
            // tú escoges qué botones lleva
            fun ver(id: Int, si: Boolean) = v.setViewVisibility(id, if (si) android.view.View.VISIBLE else android.view.View.GONE)
            ver(R.id.w_barra_caja, d.barra); ver(R.id.w_atras10, d.diez); ver(R.id.w_adelante10, d.diez)
            ver(R.id.w_anterior, d.pasar); ver(R.id.w_siguiente, d.pasar); ver(R.id.w_karaoke, d.mic)
            // botones redondos de cristal, como los del reproductor
            listOf(R.id.w_anterior, R.id.w_atras10, R.id.w_adelante10, R.id.w_siguiente, R.id.w_karaoke).forEach {
                v.setInt(it, "setBackgroundResource", if (d.cristal) R.drawable.w_boton_cristal else android.R.color.transparent)
            }
        }
        if (lay == R.layout.widget_grande) {
            v.setTextViewText(R.id.w_letra2, d.textoSiguiente)
            v.setViewVisibility(R.id.w_letra2, if (d.conLetra) android.view.View.VISIBLE else android.view.View.GONE)
            v.setTextViewText(R.id.w_hora, d.hora)
            v.setViewVisibility(R.id.w_hora, if (d.barra) android.view.View.VISIBLE else android.view.View.GONE)
            val celdas = listOf(R.id.w_c1, R.id.w_c2, R.id.w_c3, R.id.w_c4, R.id.w_c5, R.id.w_c6)
            celdas.forEachIndexed { i, celda ->
                val c = d.carpetas.getOrNull(i)
                if (c == null) { v.setViewVisibility(celda, android.view.View.INVISIBLE) } else {
                    v.setViewVisibility(celda, android.view.View.VISIBLE)
                    v.setTextViewText(celda, c.second)
                    v.setInt(celda, "setBackgroundResource", R.drawable.w_celda)
                    if (android.os.Build.VERSION.SDK_INT >= 31)
                        v.setColorStateList(celda, "setBackgroundTintList", android.content.res.ColorStateList.valueOf(((c.third and 0x00FFFFFF) or 0xFF000000).toInt()))
                    v.setOnClickPendingIntent(celda, abrir(app, 10 + i, "carpeta:${c.first}"))
                }
            }
            // la segunda fila solo si hay más de 3 y el widget es alto
            v.setViewVisibility(R.id.w_carpetas2, if (d.carpetas.size > 3 && hDp >= 330) android.view.View.VISIBLE else android.view.View.GONE)
            if (d.carpetas.isEmpty()) v.setViewVisibility(R.id.w_carpetas, android.view.View.GONE)
        }
        return v
    }

    private fun claro(c: Long): Boolean {
        val r = (c shr 16 and 0xFF) / 255f; val g = (c shr 8 and 0xFF) / 255f; val b = (c and 0xFF) / 255f
        return r * .299f + g * .587f + b * .114f > .6f
    }

    /** Fondo: el cielo del ambiente de la hora, un velo oscuro abajo para leer y el contorno de neón. */
    internal fun fondo(p: Paleta, w: Int, h: Int, radio0: Float, foto: Bitmap? = null, diseno: Int = 0): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b)
        val r = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val pinta = Paint(Paint.ANTI_ALIAS_FLAG)
        val radio = when (diseno) { 4 -> radio0 * .45f; 5 -> radio0 * 1.3f; else -> radio0 }
        if (foto == null && diseno != 0) { disenoEspecial(cv, p, w, h, radio, diseno); return b }
        if (foto != null) {
            // la portada borrosa (se encoge mucho y se vuelve a estirar) recortada con esquinas redondas
            val chica = Bitmap.createScaledBitmap(foto, 12, (12f * h / w).toInt().coerceAtLeast(6), true)
            val grande = Bitmap.createScaledBitmap(chica, w, h, true)
            pinta.shader = BitmapShader(grande, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            cv.drawRoundRect(r, radio, radio, pinta)
            pinta.shader = null; pinta.color = 0x59000000
            cv.drawRoundRect(r, radio, radio, pinta)
        } else {
            pinta.shader = LinearGradient(0f, 0f, w * .35f, h.toFloat(), intArrayOf(p.cielo[0].toInt(), p.cielo[1].toInt(), p.cielo[2].toInt()), null, Shader.TileMode.CLAMP)
            cv.drawRoundRect(r, radio, radio, pinta)
        }
        pinta.shader = LinearGradient(0f, h * .35f, 0f, h.toFloat(), intArrayOf(0x00000000, 0x8C0C0B0A.toInt()), null, Shader.TileMode.CLAMP)
        cv.drawRoundRect(r, radio, radio, pinta)
        // neón
        val g = max(2f, w / 150f)
        val neon = (p.neon + p.neon.first()).map { it.toInt() }.toIntArray()
        val borde = RectF(g, g, w - g, h - g)
        pinta.shader = SweepGradient(w / 2f, h / 2f, neon, null)
        pinta.style = Paint.Style.STROKE
        for ((ancho, alfa) in listOf(4f to 50, 2.2f to 110, 1f to 255)) {
            pinta.strokeWidth = g * ancho; pinta.alpha = alfa
            cv.drawRoundRect(borde, radio - g, radio - g, pinta)
        }
        pinta.shader = null; pinta.color = 0xFFFFFFFF.toInt(); pinta.alpha = 140; pinta.strokeWidth = g * .35f
        cv.drawRoundRect(borde, radio - g, radio - g, pinta)
        return b
    }

    /** Los otros diseños del widget: Neón, Playa, Vinilo, Casete y Mínimo. */
    private fun disenoEspecial(cv: Canvas, p: Paleta, w: Int, h: Int, radio: Float, diseno: Int) {
        val r = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val pinta = Paint(Paint.ANTI_ALIAS_FLAG)
        val g = max(2f, w / 150f)
        val acento = p.acento.toInt()
        when (diseno) {
            1 -> { // NEÓN: negro profundo, tubo de neón doble que brilla
                pinta.color = 0xF00A0710.toInt(); cv.drawRoundRect(r, radio, radio, pinta)
                pinta.style = Paint.Style.STROKE
                val borde = RectF(g * 2, g * 2, w - g * 2, h - g * 2)
                for ((ancho, alfa) in listOf(7f to 40, 4f to 80, 2f to 200, 1f to 255)) {
                    pinta.strokeWidth = g * ancho; pinta.color = acento; pinta.alpha = alfa
                    cv.drawRoundRect(borde, radio, radio, pinta)
                }
                pinta.color = p.neon.getOrElse(1) { p.acento }.toInt(); pinta.alpha = 200; pinta.strokeWidth = g
                cv.drawRoundRect(RectF(g * 5, g * 5, w - g * 5, h - g * 5), radio * .8f, radio * .8f, pinta)
            }
            2 -> { // PLAYA: cielo, sol, mar y arena
                cv.save(); val camino = android.graphics.Path().apply { addRoundRect(r, radio, radio, android.graphics.Path.Direction.CW) }; cv.clipPath(camino)
                pinta.shader = LinearGradient(0f, 0f, 0f, h * .6f, p.cielo[0].toInt(), p.cielo[2].toInt(), Shader.TileMode.CLAMP); cv.drawRect(0f, 0f, w.toFloat(), h * .6f, pinta)
                pinta.shader = null; pinta.color = 0xFFFFE9A8.toInt(); cv.drawCircle(w * .82f, h * .32f, h * .12f, pinta)
                pinta.shader = LinearGradient(0f, h * .6f, 0f, h * .82f, 0xFF1597D8.toInt(), 0xFF0B5F95.toInt(), Shader.TileMode.CLAMP); cv.drawRect(0f, h * .6f, w.toFloat(), h * .82f, pinta)
                pinta.shader = LinearGradient(0f, h * .8f, 0f, h.toFloat(), 0xFFFFD9A0.toInt(), 0xFFE0A866.toInt(), Shader.TileMode.CLAMP); cv.drawRect(0f, h * .8f, w.toFloat(), h.toFloat(), pinta)
                pinta.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(0x00000000, 0x66000000), null, Shader.TileMode.CLAMP); cv.drawRect(r, pinta)
                cv.restore()
            }
            3 -> { // VINILO: negro con surcos de disco
                pinta.color = 0xF2121214.toInt(); cv.drawRoundRect(r, radio, radio, pinta)
                pinta.style = Paint.Style.STROKE; pinta.strokeWidth = 1f
                val cx = w * .18f; val cy = h / 2f
                var rr = h * .12f
                while (rr < w * 1.1f) { pinta.color = if ((rr / 3).toInt() % 2 == 0) 0x22FFFFFF else 0x11FFFFFF; cv.drawCircle(cx, cy, rr, pinta); rr += max(2f, w / 160f) }
                pinta.style = Paint.Style.FILL; pinta.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), intArrayOf(0x00FFFFFF, 0x22FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
                cv.drawRoundRect(r, radio, radio, pinta); pinta.shader = null
                pinta.style = Paint.Style.STROKE; pinta.strokeWidth = g; pinta.color = acento; cv.drawRoundRect(RectF(g, g, w - g, h - g), radio, radio, pinta)
            }
            4 -> { // CASETE: carcasa con etiqueta y dos carretes
                pinta.color = 0xF02A2430.toInt(); cv.drawRoundRect(r, radio, radio, pinta)
                pinta.color = acento; pinta.alpha = 235; cv.drawRoundRect(RectF(w * .05f, h * .08f, w * .95f, h * .55f), radio * .6f, radio * .6f, pinta)
                pinta.color = 0x33FFFFFF; for (k in 0 until 3) cv.drawRect(w * .08f, h * (.16f + k * .1f), w * .92f, h * (.16f + k * .1f) + g * .6f, pinta)
                pinta.color = 0xFF1A161E.toInt(); cv.drawRoundRect(RectF(w * .28f, h * .62f, w * .72f, h * .9f), radio * .5f, radio * .5f, pinta)
                pinta.color = 0xFFDDDDDD.toInt(); cv.drawCircle(w * .38f, h * .76f, h * .08f, pinta); cv.drawCircle(w * .62f, h * .76f, h * .08f, pinta)
                pinta.color = 0xFF1A161E.toInt(); cv.drawCircle(w * .38f, h * .76f, h * .035f, pinta); cv.drawCircle(w * .62f, h * .76f, h * .035f, pinta)
            }
            else -> { // MÍNIMO: un solo color elegante con una línea fina
                pinta.color = (p.cielo[2] and 0x00FFFFFF or 0xF0000000).toInt(); cv.drawRoundRect(r, radio, radio, pinta)
                pinta.shader = LinearGradient(0f, 0f, w.toFloat(), 0f, intArrayOf(0x00000000, 0x33000000), null, Shader.TileMode.CLAMP); cv.drawRoundRect(r, radio, radio, pinta); pinta.shader = null
                pinta.color = acento; cv.drawRect(radio, h - g * 2.5f, w - radio, h - g * 1.5f, pinta)
            }
        }
    }

    internal fun circulo(c: Long, tam: Int): Bitmap {
        val b = Bitmap.createBitmap(tam, tam, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.toInt() }
        Canvas(b).drawCircle(tam / 2f, tam / 2f, tam / 2f - 1, p)
        return b
    }

    /** Portada con esquinas redondas; si no hay, Jubi y los cocos sobre el color del ambiente. */
    private fun redonda(ctx: Context, fuente: Bitmap?, p: Paleta, tam: Int, diseno: Int = 0): Bitmap {
        if (diseno == 3 && fuente != null) {
            // vinilo: la portada como etiqueta al centro de un disco
            val b = Bitmap.createBitmap(tam, tam, Bitmap.Config.ARGB_8888); val cv = Canvas(b)
            val pinta = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            pinta.color = 0xFF0C0C0E.toInt(); cv.drawCircle(tam / 2f, tam / 2f, tam / 2f, pinta)
            pinta.style = Paint.Style.STROKE; pinta.strokeWidth = 1f
            var rr = tam * .3f; while (rr < tam / 2f) { pinta.color = 0x26FFFFFF; cv.drawCircle(tam / 2f, tam / 2f, rr, pinta); rr += 3f }
            pinta.style = Paint.Style.FILL
            val lado = min(fuente.width, fuente.height)
            val esc = Bitmap.createScaledBitmap(Bitmap.createBitmap(fuente, (fuente.width - lado) / 2, (fuente.height - lado) / 2, lado, lado), (tam * .56f).toInt(), (tam * .56f).toInt(), true)
            pinta.shader = BitmapShader(esc, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            cv.save(); cv.translate(tam * .22f, tam * .22f); cv.drawCircle(tam * .28f, tam * .28f, tam * .28f, pinta); cv.restore()
            pinta.shader = null; pinta.color = 0xFF0C0C0E.toInt(); cv.drawCircle(tam / 2f, tam / 2f, tam * .035f, pinta)
            return b
        }
        val b = Bitmap.createBitmap(tam, tam, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b)
        val r = RectF(0f, 0f, tam.toFloat(), tam.toFloat())
        val pinta = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (fuente != null) {
            val lado = min(fuente.width, fuente.height)
            val recorte = Bitmap.createBitmap(fuente, (fuente.width - lado) / 2, (fuente.height - lado) / 2, lado, lado)
            val esc = Bitmap.createScaledBitmap(recorte, tam, tam, true)
            pinta.shader = BitmapShader(esc, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            cv.drawRoundRect(r, tam * .14f, tam * .14f, pinta)
        } else {
            pinta.color = (p.cielo[1] and 0x00FFFFFF or 0x66000000).toInt()
            cv.drawRoundRect(r, tam * .14f, tam * .14f, pinta)
            val j = jubi ?: runCatching { BitmapFactory.decodeResource(ctx.resources, R.drawable.jubi_fiesta) }.getOrNull()?.also { jubi = it }
            if (j != null) {
                val k = tam * .86f / max(j.width, j.height)
                val w = j.width * k; val h = j.height * k
                cv.drawBitmap(j, null, RectF((tam - w) / 2, (tam - h) / 2, (tam + w) / 2, (tam + h) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
            }
        }
        return b
    }

    private var jubi: Bitmap? = null

    internal fun cargarPortada(ctx: Context, uri: Uri): Bitmap? = runCatching {
        val op = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, op) }
        var s = 1
        while (max(op.outWidth, op.outHeight) / (s * 2) >= 260) s *= 2
        val op2 = BitmapFactory.Options().apply { inSampleSize = s }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, op2) }
    }.getOrNull()
}

package com.vidayretiroconh.jubimusica.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.Bundle
import android.widget.RemoteViews
import com.vidayretiroconh.jubimusica.JubiApp
import com.vidayretiroconh.jubimusica.R
import com.vidayretiroconh.jubimusica.data.Ambiente
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Widget «Tus carpetas»: las 4 que más escuchas (como el de Spotify, pero con tu estilo). */
class WidgetCarpetas : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = WidgetsCarpetas.actualizar(ctx)
    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, opciones: Bundle) = WidgetsCarpetas.actualizar(ctx)
}

object WidgetsCarpetas {
    private val alcance = MainScope()
    private val fotos = HashMap<String, Bitmap?>()
    private var ultima = ""
    private val celdas = listOf(
        Triple(R.id.wc_0, R.id.wc_0_img, R.id.wc_0_txt), Triple(R.id.wc_1, R.id.wc_1_img, R.id.wc_1_txt),
        Triple(R.id.wc_2, R.id.wc_2_img, R.id.wc_2_txt), Triple(R.id.wc_3, R.id.wc_3_img, R.id.wc_3_txt),
    )

    private class Celda(val id: String, val nombre: String, val color: Long, val foto: String?)

    fun actualizar(ctx: Context) {
        val app = ctx.applicationContext
        val mgr = AppWidgetManager.getInstance(app)
        val ids = runCatching { mgr.getAppWidgetIds(ComponentName(app, WidgetCarpetas::class.java)) }.getOrNull() ?: return
        if (ids.isEmpty()) return
        val ja = app as? JubiApp ?: return
        val e = ja.biblioteca.estado.value
        val porId = e.canciones.associateBy { it.id }
        // las que más escuchas: suma del tiempo escuchado de sus canciones (si empatan, tu orden)
        val elegidas = e.carpetas.sortedWith(compareByDescending<com.vidayretiroconh.jubimusica.data.Carpeta> { c -> c.canciones.sumOf { porId[it]?.msEscuchado ?: 0L } }.thenBy { it.orden })
            .take(4).map { c -> Celda(c.id, "${c.emoji} ${c.nombre}", c.color, c.portadaUri ?: c.canciones.firstNotNullOfOrNull { porId[it]?.portadaUri }) }
        val paleta = Ambiente.ahora(ja.prefs.ajustes.value)
        val firma = elegidas.joinToString { it.id + it.nombre + it.foto } + paleta.nombre
        alcance.launch {
            // las fotos se leen fuera del hilo principal, chiquitas (el widget tiene poca memoria)
            withContext(Dispatchers.IO) {
                for (c in elegidas) { val f = c.foto ?: continue; if (f !in fotos) fotos[f] = Widgets.cargarPortada(app, Uri.parse(f.substringBefore('#'))) }
                if (fotos.size > 24) fotos.keys.filter { k -> elegidas.none { it.foto == k } }.forEach { fotos.remove(it) }
            }
            for (id in ids) runCatching {
                val v = RemoteViews(app.packageName, R.layout.widget_carpetas)
                val op = mgr.getAppWidgetOptions(id)
                val dens = app.resources.displayMetrics.density
                val w = op.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 300); val h = op.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180)
                val esc = minOf(1f, 360f / (maxOf(w, h) * dens))
                v.setImageViewBitmap(R.id.w_fondo, Widgets.fondo(paleta, (w * dens * esc).toInt().coerceAtLeast(60), (h * dens * esc).toInt().coerceAtLeast(60), 22 * dens * esc))
                v.setInt(R.id.w_fondo, "setImageAlpha", ((ja.prefs.ajustes.value.widgetOpacidad).coerceIn(.2f, 1f) * 255).toInt())
                v.setOnClickPendingIntent(R.id.w_raiz, Widgets.abrir(app, 30, "inicio"))
                celdas.forEachIndexed { i, (marco, img, txt) ->
                    val c = elegidas.getOrNull(i)
                    if (c == null) { v.setViewVisibility(marco, android.view.View.INVISIBLE); return@forEachIndexed }
                    v.setViewVisibility(marco, android.view.View.VISIBLE)
                    v.setImageViewBitmap(img, tarjeta(fotos[c.foto ?: ""], c.color, 220, 150))
                    v.setTextViewText(txt, c.nombre)
                    v.setOnClickPendingIntent(marco, Widgets.abrir(app, 31 + i, "carpeta:${c.id}"))
                }
                if (elegidas.isEmpty()) {
                    v.setViewVisibility(R.id.wc_0, android.view.View.VISIBLE)
                    v.setImageViewBitmap(R.id.wc_0_img, tarjeta(null, paleta.acento, 220, 150))
                    v.setTextViewText(R.id.wc_0_txt, "Crea tu primera carpeta")
                    v.setOnClickPendingIntent(R.id.wc_0, Widgets.abrir(app, 31, "inicio"))
                }
                mgr.updateAppWidget(id, v)
            }
            ultima = firma
        }
    }

    /** Fondo de cada carpeta: su portada (o su color con brillo) con esquinas redondas y un velo abajo para leer. */
    private fun tarjeta(foto: Bitmap?, color: Long, w: Int, h: Int): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b)
        val r = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (foto != null) {
            val lado = minOf(foto.width, foto.height * w / h)
            val alto = lado * h / w
            val recorte = Bitmap.createBitmap(foto, (foto.width - lado) / 2, (foto.height - alto) / 2, lado.coerceAtLeast(1), alto.coerceAtLeast(1))
            p.shader = BitmapShader(Bitmap.createScaledBitmap(recorte, w, h, true), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        } else {
            val c = color.toInt()
            p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), c, android.graphics.Color.argb(255, (android.graphics.Color.red(c) * .45f).toInt(), (android.graphics.Color.green(c) * .45f).toInt(), (android.graphics.Color.blue(c) * .45f).toInt()), Shader.TileMode.CLAMP)
        }
        cv.drawRoundRect(r, 18f, 18f, p)
        p.shader = LinearGradient(0f, h * .45f, 0f, h.toFloat(), 0x00000000, 0xB3000000.toInt(), Shader.TileMode.CLAMP)
        cv.drawRoundRect(r, 18f, 18f, p)
        return b
    }
}

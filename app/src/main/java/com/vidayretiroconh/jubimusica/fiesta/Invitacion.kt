package com.vidayretiroconh.jubimusica.fiesta

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.vidayretiroconh.jubimusica.R
import java.io.File
import kotlin.random.Random

/** Las imágenes de la fiesta: el QR, la invitación para WhatsApp y el recuerdo del final. */
object Invitacion {

    private const val TINTA = 0xFF2A1238.toInt()
    private const val ORO = 0xFFFFC83D.toInt()
    private const val ROSA = 0xFFFFD6EC.toInt()
    private const val ORO_CLARO = 0xFFFFE07A.toInt()

    /** Un código QR (negro sobre blanco) del tamaño pedido. */
    fun qr(texto: String, tam: Int, oscuro: Int = 0xFF1B0F2E.toInt()): Bitmap {
        val m = QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, tam, tam, mapOf(EncodeHintType.MARGIN to 1, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M))
        val px = IntArray(tam * tam) { if (m[it % tam, it / tam]) oscuro else Color.WHITE }
        return Bitmap.createBitmap(px, tam, tam, Bitmap.Config.ARGB_8888)
    }

    /** El texto del Wi-Fi para que con un QR se conecten sin escribir la contraseña. */
    fun qrWifi(red: String, clave: String): String {
        fun esc(s: String) = s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace(":", "\\:").replace("\"", "\\\"")
        return "WIFI:T:WPA;S:${esc(red)};P:${esc(clave)};;"
    }

    private fun fuente(ctx: Context, id: Int): Typeface = runCatching { ResourcesCompat.getFont(ctx, id) }.getOrNull() ?: Typeface.DEFAULT_BOLD

    private fun fondo(c: Canvas, w: Int, h: Int, semilla: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(0xFFC2185B.toInt(), 0xFFA64BC4.toInt(), 0xFF7F8CF0.toInt()), floatArrayOf(0f, .52f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null; p.color = 0x16FFFFFF
        for ((x, ang) in listOf(80f to 18f, 480f to -8f, 820f to -24f)) {
            c.save(); c.rotate(ang, x, 0f); c.drawRect(x - 110f, -100f, x + 110f, h * 1.3f, p); c.restore()
        }
        val r = Random(semilla)
        val colores = intArrayOf(ORO, 0xFF5FE3C0.toInt(), Color.WHITE, 0xFFFF9EC7.toInt())
        repeat(26) {
            p.color = colores[it % colores.size]
            val x = r.nextFloat() * w; val y = r.nextFloat() * h * .62f
            c.save(); c.rotate(r.nextFloat() * 180f, x, y); c.drawRoundRect(x - 13f, y - 6f, x + 13f, y + 6f, 4f, 4f, p); c.restore()
        }
    }

    /** Texto con contorno oscuro y sombrita, como el letrero de Cocoteando. */
    private fun letrero(c: Canvas, t: String, x: Float, y: Float, p: Paint, relleno: Int, grosor: Float) {
        p.style = Paint.Style.FILL; p.color = TINTA
        c.drawText(t, x, y + grosor * .9f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = grosor; p.strokeJoin = Paint.Join.ROUND; p.color = TINTA
        c.drawText(t, x, y, p)
        p.style = Paint.Style.FILL; p.color = relleno
        c.drawText(t, x, y, p)
    }

    private fun marca(ctx: Context, c: Canvas, w: Int, yBase: Float, tam: Float) {
        val titan = fuente(ctx, R.font.titan_one)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = titan; textSize = tam; textAlign = Paint.Align.CENTER }
        letrero(c, "COCOTEANDO", w / 2f, yBase, p, ROSA, tam * .09f)
        // la placa «ATM»
        val pa = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = titan; textSize = tam * .42f; textAlign = Paint.Align.CENTER }
        val ancho = pa.measureText("ATM") + tam * .34f
        val cx = w / 2f + tam * 1.35f; val cy = yBase + tam * .42f
        c.save(); c.rotate(-6f, cx, cy)
        val r = RectF(cx - ancho / 2, cy - tam * .3f, cx + ancho / 2, cy + tam * .3f)
        val fondo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TINTA }
        c.drawRoundRect(RectF(r.left, r.top + 6f, r.right, r.bottom + 6f), 16f, 16f, fondo)
        fondo.color = ORO; c.drawRoundRect(r, 16f, 16f, fondo)
        fondo.style = Paint.Style.STROKE; fondo.strokeWidth = 5f; fondo.color = TINTA; c.drawRoundRect(r, 16f, 16f, fondo)
        pa.color = TINTA; c.drawText("ATM", cx, cy + tam * .15f, pa)
        c.restore()
    }

    private fun jubi(ctx: Context, c: Canvas, w: Int, y: Float, ancho: Float) {
        val b = BitmapFactory.decodeResource(ctx.resources, R.drawable.jubi_fiesta) ?: return
        val alto = ancho * b.height / b.width
        c.drawBitmap(b, null, RectF((w - ancho) / 2f, y, (w + ancho) / 2f, y + alto), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        b.recycle()
    }

    private fun parrafo(c: Canvas, t: String, x: Float, y: Float, ancho: Int, p: TextPaint): Float {
        val l = StaticLayout.Builder.obtain(t, 0, t.length, p, ancho).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.12f).build()
        c.save(); c.translate(x, y); l.draw(c); c.restore()
        return l.height.toFloat()
    }

    /** La invitación para WhatsApp: «¡Vente a la fiesta!» con Jubi, los cocos y el QR de esta fiesta. */
    fun invitacion(ctx: Context, url: String): Bitmap {
        val w = 1080; val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        fondo(c, w, h, url.hashCode())
        val titan = fuente(ctx, R.font.titan_one)
        // título
        val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = titan; textSize = 84f }
        val a = "¡Vente a la "; val b = "fiesta!"; val e = " 🍻"
        val pe = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 76f }
        val total = pt.measureText(a) + pt.measureText(b) + pe.measureText(e)
        c.save(); c.rotate(-3f, w / 2f, 120f)
        var x = (w - total) / 2f
        letrero(c, a, x, 140f, pt, Color.WHITE, 9f); x += pt.measureText(a)
        letrero(c, b, x, 140f, pt, ORO_CLARO, 9f); x += pt.measureText(b)
        c.drawText(e, x, 136f, pe)
        c.restore()
        jubi(ctx, c, w, 190f, 640f)
        marca(ctx, c, w, 860f, 116f)
        // tarjeta de abajo con el QR
        val card = RectF(44f, 1010f, w - 44f, h - 44f)
        val pc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xD91A0F30.toInt() }
        c.drawRoundRect(card, 44f, 44f, pc)
        pc.style = Paint.Style.STROKE; pc.strokeWidth = 5f; pc.color = ORO; c.drawRoundRect(card, 44f, 44f, pc)
        val q = qr(url, 236)
        val qx = card.left + 28f; val qy = card.top + (card.height() - 256f) / 2f
        val blanco = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        c.drawRoundRect(qx, qy, qx + 256f, qy + 256f, 24f, 24f, blanco)
        c.drawBitmap(q, qx + 10f, qy + 10f, null)
        val tx = qx + 256f + 34f
        val anchoTxt = (card.right - 28f - tx).toInt()
        val t1 = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fuente(ctx, R.font.outfit); textSize = 40f; color = Color.WHITE; isFakeBoldText = true }
        var y = card.top + 40f
        y += parrafo(c, "Hoy pone la música", tx, y, anchoTxt, t1)
        val t2 = TextPaint(t1).apply { color = ORO_CLARO; textSize = 44f }
        y += parrafo(c, "🎧 DJ Cocoteando", tx, y, anchoTxt, t2) + 14f
        val t3 = TextPaint(t1).apply { isFakeBoldText = false; textSize = 30f; color = 0xFFEDE2FF.toInt() }
        parrafo(c, "Toca el link o escanea el código y canta con la letra en tu celular 🎤", tx, y, anchoTxt, t3)
        return bmp
    }

    /** El recuerdo de la fiesta: el resumen con Jubi y los cocos, listo para WhatsApp o Instagram. */
    fun recuerdo(ctx: Context, r: Fiesta.Resumen): Bitmap {
        val w = 1080; val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        fondo(c, w, h, r.duracionMs.toInt())
        val titan = fuente(ctx, R.font.titan_one)
        jubi(ctx, c, w, 40f, 520f)
        marca(ctx, c, w, 580f, 100f)
        val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = titan; textSize = 62f; textAlign = Paint.Align.CENTER }
        val pe = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 56f }
        val anchoT = pt.measureText("¡Estuvo buena la fiesta!")
        letrero(c, "¡Estuvo buena la fiesta!", w / 2f - 34f, 730f, pt, ORO_CLARO, 7f)
        c.drawText("🍻", w / 2f - 34f + anchoT / 2f + 12f, 726f, pe)
        val dur = r.duracionMs.let { if (it >= 3_600_000) "${it / 3_600_000} h ${it % 3_600_000 / 60_000} m" else "${(it / 60_000).coerceAtLeast(1)} min" }
        val celdas = listOf(r.canciones.toString() to "canciones", dur to "de fiesta", r.invitados.toString() to "cocos en la fiesta", "${r.reacciones} 🍻" to "reacciones")
        val pc = Paint(Paint.ANTI_ALIAS_FLAG)
        val pn = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = titan; textSize = 64f; color = ORO; textAlign = Paint.Align.CENTER }
        val pl = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fuente(ctx, R.font.outfit); textSize = 30f; color = 0xFFE9DCFF.toInt(); textAlign = Paint.Align.CENTER }
        celdas.forEachIndexed { i, (n, l) ->
            val cx = 60f + (i % 2) * 490f; val cy = 790f + (i / 2) * 190f
            val rc = RectF(cx, cy, cx + 470f, cy + 170f)
            pc.style = Paint.Style.FILL; pc.color = 0xB31A0F30.toInt(); c.drawRoundRect(rc, 34f, 34f, pc)
            pc.style = Paint.Style.STROKE; pc.strokeWidth = 4f; pc.color = 0x99FFC83D.toInt(); c.drawRoundRect(rc, 34f, 34f, pc)
            c.drawText(n, rc.centerX(), cy + 90f, pn); c.drawText(l, rc.centerX(), cy + 140f, pl)
        }
        val pf = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fuente(ctx, R.font.outfit); textSize = 36f; color = Color.WHITE; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        r.masCoreada?.let { c.drawText("🏆 La más coreada: ${it.take(34)}", w / 2f, 1210f, pf) }
        pf.textSize = 30f; pf.isFakeBoldText = false; pf.color = 0xFFF3EAFF.toInt()
        c.drawText("Fiesta Cocoteando · con DJ Cocoteando 🎧", w / 2f, 1290f, pf)
        return bmp
    }

    /** Manda la imagen con su texto: primero intenta WhatsApp; si no está, el menú normal de compartir. */
    fun compartir(ctx: Context, bmp: Bitmap, texto: String, nombre: String, soloWhatsApp: Boolean) {
        val dir = File(ctx.cacheDir, "compartir").apply { mkdirs() }
        val f = File(dir, "$nombre.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".archivos", f)
        val base = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_TEXT, texto)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        if (soloWhatsApp) for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            if (runCatching { ctx.startActivity(Intent(base).setPackage(pkg)); true }.getOrDefault(false)) return
        }
        ctx.startActivity(Intent.createChooser(base, "Invitar a la fiesta").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

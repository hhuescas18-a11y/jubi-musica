package com.vidayretiroconh.jubimusica.ui.compartir

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.vidayretiroconh.jubimusica.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Las imágenes para compartir en redes. Cada una lleva 3 cosas únicas de SU canción:
 * la onda real del sonido, los colores de su portada y la línea de la letra que iba sonando.
 * La marca COCOTEANDO ATM va SIEMPRE (no se puede quitar).
 */
object Tarjetas {
    enum class Diseno(val nombre: String, val estrofa: Boolean = false) {
        VINILO("Vinilo neón"), LETRA("Tu línea"), BOLETO("Boleto"), POLAROID("Polaroid"),
        ONDA("Onda gigante"), CASETE("Casete"), REVISTA("Revista"), LETRERO("Letrero de neón"),
        LED("Marquesina"), ELEGANTE("Elegante"), STICKERS("Stickers"), RADIO("Radio Coco FM"),
        HOJA("Hoja de letra", true), CITA("Cita", true), ESCENARIO("Escenario", true),
        MURO("Muro de letra", true), PANTALLA("Tu pantalla");

        companion object {
            val sueltos = entries.filter { !it.estrofa && it != PANTALLA }
            val deEstrofa = entries.filter { it.estrofa && it != MURO }
        }
    }

    enum class Fondo(val nombre: String) { PORTADA("Portada"), AMBIENTE("Mi ambiente"), DEGRADADO("Degradado"), NEGRO("Negro"), PANTALLA("Mi pantalla con el efecto") }

    /** Cómo se pinta la letra: normal, neón, fiesta (arcoíris), degradado o con contorno. */
    enum class EstiloLetra(val nombre: String) { NORMAL("Normal"), NEON("✨ Neón"), FIESTA("🎉 Fiesta"), DEGRADADO("Degradado"), CONTORNO("Contorno") }

    /** Un sticker pegado: posición y tamaño como fracción de la imagen (así se ve igual en la vista y en la final). */
    data class Pegado(val emoji: String, val x: Float, val y: Float, val tam: Float = .12f, val giro: Float = 0f)

    data class Edicion(
        val fondo: Fondo = Fondo.PORTADA, val neon: Boolean = true, val texto: Float = 1f, val color: Int? = null,
        val acento: Int? = null,                       // color principal del diseño (si no, el de la portada)
        val textoPropio: String = "", val textoX: Float = .5f, val textoY: Float = .5f, val textoTam: Float = .07f,
        val textoFuente: Int = 0, val textoColor: Int = Color.WHITE,
        val pegados: List<Pegado> = emptyList(),
        // la marca: null = Jubi la pone sola donde no estorbe; si la mueves, se queda donde la dejes
        val marcaX: Float? = null, val marcaY: Float? = null, val marcaEsc: Float = 1f, val marcaGiro: Float = 0f,
        val estiloLetra: EstiloLetra = EstiloLetra.NORMAL,
    )

    val fuentesTexto = listOf("Gordita", "Moderna", "Elegante", "Sencilla")
    val stickers = listOf("🔥", "❤️", "⭐", "🎶", "🥥", "😍", "💃", "🎤", "✨", "👑", "🌴", "🍹", "🎉", "💯", "😭", "🙌")

    class Datos(
        val titulo: String, val artista: String,
        val linea: String, val antes: String, val despues: String,
        val posMs: Long, val durMs: Long,
        val portada: Bitmap?, val onda: FloatArray,
        val estrofa: List<String>, val actual: Int,
        val acento: Int,
        val captura: Bitmap? = null,          // la pantalla del reproductor (con el efecto y la letra) congelada al tocar compartir
        val todas: List<String> = emptyList(), // toda la letra (para el «Muro de letra»)
        val indiceTodas: Int = 0,
    ) { val avance get() = if (durMs > 0) (posMs.toFloat() / durMs).coerceIn(0f, 1f) else .35f }

    /** 3 diseños para esta canción (siempre los mismos para la misma canción; «Otros 3» avanza la tanda). */
    fun tresPara(id: String, tanda: Int, estrofa: Boolean): List<Diseno> {
        val lista = if (estrofa) Diseno.deEstrofa else Diseno.sueltos
        if (estrofa) return lista
        val r = Random(id.hashCode())
        val revuelta = lista.shuffled(r)
        val inicio = (tanda * 3) % revuelta.size
        return List(3) { revuelta[(inicio + it) % revuelta.size] }
    }

    // ───────────────────────── herramientas ─────────────────────────
    private var titan: Typeface? = null; private var outfit: Typeface? = null; private var manrope: Typeface? = null
    private var logo: Bitmap? = null
    private fun fuentes(ctx: Context) {
        if (titan == null) titan = runCatching { ResourcesCompat.getFont(ctx, R.font.titan_one) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        if (outfit == null) outfit = runCatching { ResourcesCompat.getFont(ctx, R.font.outfit) }.getOrNull() ?: Typeface.DEFAULT
        if (manrope == null) manrope = runCatching { ResourcesCompat.getFont(ctx, R.font.manrope) }.getOrNull() ?: Typeface.DEFAULT
        if (logo == null) logo = runCatching { BitmapFactory.decodeResource(ctx.resources, R.drawable.jubi_fiesta) }.getOrNull()
    }
    /** Una letra con su grosor real: Outfit y Manrope son fuentes variables (el grosor se elige con 'wght'). */
    class Fuente(val tf: Typeface, val w: Int, val italica: Boolean)
    private fun peso(t: Typeface?, w: Int, italica: Boolean = false) = Fuente(t ?: Typeface.DEFAULT, w, italica)
    private fun aplicar(p: Paint, f: Fuente) {
        p.typeface = f.tf
        runCatching { p.fontVariationSettings = "'wght' ${f.w}" }
        p.textSkewX = if (f.italica) -.18f else 0f
    }

    /** Vivo, oscuro y claro sacados de la portada. */
    private class Paleta(val vivo: Int, val oscuro: Int, val claro: Int)
    private fun paleta(d: Datos): Paleta {
        val p = d.portada ?: return Paleta(d.acento, mezclar(d.acento, Color.BLACK, .8f), mezclar(d.acento, Color.WHITE, .7f))
        val chica = Bitmap.createScaledBitmap(p, 24, 24, true)
        val px = IntArray(24 * 24); chica.getPixels(px, 0, 24, 0, 0, 24, 24)
        val hsv = FloatArray(3)
        val porViveza = px.sortedByDescending { Color.colorToHSV(it, hsv); hsv[1] * hsv[2] }
        val porLuz = px.sortedBy { Color.red(it) + Color.green(it) + Color.blue(it) }
        fun prom(l: List<Int>): Int = Color.rgb(l.sumOf { Color.red(it) } / l.size, l.sumOf { Color.green(it) } / l.size, l.sumOf { Color.blue(it) } / l.size)
        var vivo = prom(porViveza.take(60))
        Color.colorToHSV(vivo, hsv); hsv[1] = min(1f, hsv[1] * 1.15f); hsv[2] = max(.78f, hsv[2]); vivo = Color.HSVToColor(hsv)
        val oscuro = mezclar(prom(porLuz.take(150)), Color.BLACK, .3f)
        val claro = prom(porLuz.takeLast(70))
        return Paleta(vivo, oscuro, claro)
    }

    fun mezclar(a: Int, b: Int, t: Float): Int = Color.argb(
        (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t).toInt(),
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt(),
    )
    private fun alfa(c: Int, a: Float) = Color.argb((a * 255).toInt().coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))

    /** Dibuja la portada recortada al centro dentro de [dst]. */
    private fun portadaEn(c: Canvas, b: Bitmap, dst: RectF, paint: Paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)) {
        val ar = dst.width() / dst.height()
        val bw = b.width.toFloat(); val bh = b.height.toFloat()
        val src = if (bw / bh > ar) { val w = bh * ar; Rect(((bw - w) / 2).toInt(), 0, ((bw + w) / 2).toInt(), bh.toInt()) }
            else { val h = bw / ar; Rect(0, ((bh - h) / 2).toInt(), bw.toInt(), ((bh + h) / 2).toInt()) }
        c.drawBitmap(b, src, dst, paint)
    }

    /** El fondo elegido en el editor (portada borrosa, el color de tu ambiente, degradado o negro). */
    /** Dibuja [b] llenando todo el lienzo (recorta lo que sobra, sin deformar). */
    private fun recortarLlenando(c: Canvas, b: Bitmap, W: Int, H: Int) {
        val esc = max(W / b.width.toFloat(), H / b.height.toFloat())
        val w = b.width * esc; val h = b.height * esc
        c.drawBitmap(b, null, RectF((W - w) / 2, (H - h) / 2, (W + w) / 2, (H + h) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun fondo(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, oscuro: Float = .55f) {
        val base = ed.color ?: pal.vivo
        val p = d.portada
        val cap = d.captura
        when {
            (ed.fondo == Fondo.PANTALLA && cap != null) -> {
                recortarLlenando(c, cap, W, H)
                c.drawColor(alfa(Color.BLACK, oscuro * .55f))
            }
            ed.fondo == Fondo.PORTADA && p != null -> {
                val chico = Bitmap.createBitmap(max(16, W / 12), max(16, H / 12), Bitmap.Config.ARGB_8888)
                portadaEn(Canvas(chico), p, RectF(0f, 0f, chico.width.toFloat(), chico.height.toFloat()))
                desenfocar(chico, max(3, chico.width / 14))
                val medio = Bitmap.createScaledBitmap(chico, W / 4, H / 4, true)
                val grande = Bitmap.createScaledBitmap(medio, W / 2, H / 2, true)
                // un poco más de color, como en las muestras
                val viveza = Paint(Paint.FILTER_BITMAP_FLAG); viveza.colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(1.3f) })
                c.drawBitmap(grande, null, RectF(0f, 0f, W.toFloat(), H.toFloat()), viveza)
                c.drawColor(alfa(Color.BLACK, oscuro))
            }
            ed.fondo == Fondo.NEGRO -> c.drawColor(Color.rgb(10, 8, 14))
            ed.fondo == Fondo.DEGRADADO -> {
                val p = Paint(); p.shader = LinearGradient(0f, 0f, W * .4f, H.toFloat(), mezclar(base, Color.BLACK, .25f), mezclar(pal.oscuro, Color.BLACK, .5f), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), p)
            }
            else -> { // mi ambiente (o portada sin foto)
                val p = Paint(); p.shader = RadialGradient(W * .5f, H * .3f, max(W, H) * .9f, mezclar(base, Color.BLACK, .35f), Color.rgb(12, 8, 18), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), p)
            }
        }
    }

    /** Desenfoque de caja (3 pasadas ≈ gaussiano) sobre una imagen chiquita. */
    private fun desenfocar(b: Bitmap, r: Int) {
        val w = b.width; val h = b.height
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        repeat(3) {
            for (y in 0 until h) for (x in 0 until w) {
                var rr = 0; var gg = 0; var bb = 0; var n = 0
                for (k in -r..r) { val xx = (x + k).coerceIn(0, w - 1); val c = px[y * w + xx]; rr += (c shr 16) and 255; gg += (c shr 8) and 255; bb += c and 255; n++ }
                tmp[y * w + x] = (255 shl 24) or ((rr / n) shl 16) or ((gg / n) shl 8) or (bb / n)
            }
            for (y in 0 until h) for (x in 0 until w) {
                var rr = 0; var gg = 0; var bb = 0; var n = 0
                for (k in -r..r) { val yy = (y + k).coerceIn(0, h - 1); val c = tmp[yy * w + x]; rr += (c shr 16) and 255; gg += (c shr 8) and 255; bb += c and 255; n++ }
                px[y * w + x] = (255 shl 24) or ((rr / n) shl 16) or ((gg / n) shl 8) or (bb / n)
            }
        }
        b.setPixels(px, 0, w, 0, 0, w, h)
    }

    private fun luz(c: Canvas, x: Float, y: Float, r: Float, col: Int, a: Float) {
        val p = Paint(); p.shader = RadialGradient(x, y, r, alfa(col, a), alfa(col, 0f), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r, p)
    }

    private fun texto(tam: Float, color: Int, tf: Typeface, neon: Int? = null, radio: Float = 0f) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = tam; this.color = color; typeface = tf
        if (neon != null && radio > 0f) setShadowLayer(radio, 0f, 0f, neon)
        estilizar(this)
    }
    private fun texto(tam: Float, color: Int, f: Fuente, neon: Int? = null, radio: Float = 0f) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = tam; this.color = color; aplicar(this, f)
        if (neon != null && radio > 0f) setShadowLayer(radio, 0f, 0f, neon)
        estilizar(this)
    }

    // el estilo de letra que escogiste se aplica a los textos grandes (la letra y el título), no a los detalles chiquitos
    private var estilo = EstiloLetra.NORMAL; private var estiloAcento = Color.WHITE; private var estiloW = 1080; private var estiloK = 1f
    private fun estilizar(p: TextPaint) {
        if (estilo == EstiloLetra.NORMAL || p.textSize < 38f * estiloK) return
        val claro = Color.luminance(p.color) > .5f
        when (estilo) {
            EstiloLetra.NEON -> p.setShadowLayer(p.textSize * .45f, 0f, 0f, estiloAcento)
            EstiloLetra.FIESTA -> if (claro) p.shader = LinearGradient(0f, 0f, estiloW.toFloat(), p.textSize * 2f,
                intArrayOf(Color.rgb(255, 79, 163), Color.rgb(255, 226, 122), Color.rgb(77, 232, 176), Color.rgb(58, 215, 255), Color.rgb(166, 107, 255)), null, Shader.TileMode.MIRROR)
            EstiloLetra.DEGRADADO -> if (claro) p.shader = LinearGradient(0f, 0f, 0f, p.textSize * 1.2f, Color.WHITE, estiloAcento, Shader.TileMode.MIRROR)
            EstiloLetra.CONTORNO -> { p.style = Paint.Style.FILL_AND_STROKE; p.strokeWidth = p.textSize * .045f; p.setShadowLayer(p.textSize * .08f, 0f, p.textSize * .04f, Color.argb(230, 0, 0, 0)) }
            else -> {}
        }
    }

    /** Párrafo centrado (o alineado) que se achica hasta caber en [maxLineas]. Devuelve el alto usado. */
    private fun parrafo(c: Canvas, s: String, x: Float, y: Float, ancho: Float, p: TextPaint, maxLineas: Int = 4,
                        alin: Layout.Alignment = Layout.Alignment.ALIGN_CENTER, inter: Float = 1.05f, minimo: Float = .55f): Float {
        if (s.isBlank()) return 0f
        val original = p.textSize
        var lay: StaticLayout
        while (true) {
            lay = StaticLayout.Builder.obtain(s, 0, s.length, p, ancho.toInt().coerceAtLeast(10)).setAlignment(alin).setLineSpacing(0f, inter).setIncludePad(false).build()
            if (lay.lineCount <= maxLineas || p.textSize < original * minimo) break
            p.textSize *= .92f
        }
        c.save(); c.translate(x, y); lay.draw(c); c.restore()
        val alto = lay.height.toFloat()
        p.textSize = original
        return alto
    }

    private fun centrado(c: Canvas, s: String, cx: Float, y: Float, p: Paint, maxAncho: Float = Float.MAX_VALUE) {
        val original = p.textSize
        while (p.measureText(s) > maxAncho && p.textSize > original * .5f) p.textSize *= .93f
        c.drawText(s, cx - p.measureText(s) / 2f, y, p)
        p.textSize = original
    }

    private fun mmss(ms: Long): String { val s = ms / 1000; return "%d:%02d".format(s / 60, s % 60) }

    /** La onda real de la canción: lo que ya sonó en color, lo que falta tenue. */
    private fun onda(c: Canvas, v: FloatArray, x: Float, y: Float, w: Float, h: Float, avance: Float, on: Int, off: Int, n: Int = 90, espejo: Boolean = true, gruesa: Float = .62f, brillo: Boolean = false) {
        val valores = muestrear(v, n)
        val paso = w / n
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until n) {
            val bh = max(h * valores[i], paso * .6f)
            val bx = x + i * paso + paso * (1 - gruesa) / 2
            val by = if (espejo) y + (h - bh) / 2 else y + h - bh
            val hecho = i / n.toFloat() <= avance
            p.color = if (hecho) on else off
            if (brillo && hecho) p.setShadowLayer(paso * 1.2f, 0f, 0f, on) else p.clearShadowLayer()
            c.drawRoundRect(RectF(bx, by, bx + paso * gruesa, by + bh), paso * gruesa / 2, paso * gruesa / 2, p)
        }
    }

    fun muestrear(v: FloatArray, n: Int): FloatArray {
        if (v.isEmpty()) return FloatArray(n) { .25f + .75f * abs(sin(it * .37f)) * (.55f + .45f * ((it * 7919) % 13) / 13f) }
        val r = FloatArray(n)
        for (i in 0 until n) {
            val a = (i.toFloat() / n * v.size).toInt(); val b = max(a + 1, ((i + 1f) / n * v.size).toInt()).coerceAtMost(v.size)
            var m = 0f; for (k in a until b) m = max(m, v[k]); r[i] = m
        }
        val tope = r.maxOrNull()?.takeIf { it > 0f } ?: 1f
        for (i in 0 until n) r[i] = (r[i] / tope).coerceIn(.06f, 1f)
        return r
    }

    private var diferirMarca = false
    private var marcaPendiente: Triple<Float, Float, Float>? = null

    /** Jubi + COCOTEANDO + ATM, centrado en [cx]. Va SIEMPRE y SIEMPRE encima de lo que agregues. */
    private fun marca(c: Canvas, cx: Float, y: Float, esc: Float, claro: Boolean = true) {
        if (diferirMarca) { marcaPendiente = Triple(cx, y, esc); return }
        dibujarMarca(c, cx, y, esc, claro)
    }

    private fun dibujarMarca(c: Canvas, cx: Float, y: Float, esc: Float, claro: Boolean = true) {
        val lg = logo
        val lh = 150f * esc
        val lw = if (lg != null) lg.width * lh / lg.height else 0f
        val pt = texto(78f * esc, if (claro) Color.rgb(250, 222, 240) else Color.rgb(45, 25, 80), titan ?: Typeface.DEFAULT_BOLD)
        pt.setShadowLayer(0.1f, 0f, 6f * esc, Color.argb(200, 40, 10, 50))
        val tw = pt.measureText("COCOTEANDO")
        val total = lw + 18f * esc + tw
        val x0 = cx - total / 2
        if (lg != null) c.drawBitmap(lg, null, RectF(x0, y, x0 + lw, y + lh), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        val tx = x0 + lw + 18f * esc
        val ty = y + lh * .42f
        val fm = pt.fontMetrics
        c.drawText("COCOTEANDO", tx, ty - (fm.ascent + fm.descent) / 2, pt)
        val pa = texto(36f * esc, Color.rgb(45, 25, 80), titan ?: Typeface.DEFAULT_BOLD)
        val aw = pa.measureText("ATM") + 40f * esc
        val ah = 52f * esc
        val ax = tx + tw - aw + 10f * esc
        val ay = ty + 32f * esc
        val pp = Paint(Paint.ANTI_ALIAS_FLAG)
        pp.color = Color.rgb(35, 20, 60); c.drawRoundRect(RectF(ax - 4 * esc, ay - 4 * esc, ax + aw + 4 * esc, ay + ah + 4 * esc), ah, ah, pp)
        pp.color = Color.rgb(240, 196, 70); c.drawRoundRect(RectF(ax, ay, ax + aw, ay + ah), ah, ah, pp)
        val fa = pa.fontMetrics
        c.drawText("ATM", ax + aw / 2 - pa.measureText("ATM") / 2, ay + ah / 2 - (fa.ascent + fa.descent) / 2, pa)
    }

    private fun grano(c: Canvas, W: Int, H: Int, fuerza: Float = .05f, semilla: Int = 2) {
        val r = Random(semilla); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        repeat((W * H / 900).coerceAtMost(3000)) {
            p.color = alfa(Color.WHITE, r.nextFloat() * fuerza)
            c.drawCircle(r.nextFloat() * W, r.nextFloat() * H, r.nextFloat() * 2f * W / 1080f, p)
        }
    }

    // ───────────────────────── dibujar ─────────────────────────
    /** La imagen final: el diseño, encima lo que agregaste (texto y stickers) y hasta arriba la marca. */
    fun dibujar(ctx: Context, dis: Diseno, d: Datos, ed: Edicion, W: Int, H: Int): Bitmap {
        val (base, lugar) = capas(ctx, dis, d, ed, W, H)
        val c = Canvas(base)
        encima(c, ed, W, H)
        marcaEncima(c, ed, lugar, W, H)
        return base
    }

    /** Dónde va la marca si tú no la mueves: centro (fracción de la imagen) y tamaño. */
    data class LugarMarca(val x: Float, val y: Float, val esc: Float)

    /**
     * Para el editor: el diseño sin marca y el lugar donde la marca NO estorba.
     * Jubi prueba varios lugares (abajo, arriba, esquinas) y escoge el más tranquilo de la imagen (sin letra encima).
     */
    @Synchronized
    fun capas(ctx: Context, dis: Diseno, d: Datos, ed: Edicion, W: Int, H: Int): Pair<Bitmap, LugarMarca> {
        diferirMarca = true; marcaPendiente = null
        estilo = ed.estiloLetra; estiloAcento = ed.acento ?: paleta(d).vivo; estiloW = W; estiloK = W / 1080f
        val base = try { soloDiseno(ctx, dis, d, ed, W, H) } finally { diferirMarca = false; estilo = EstiloLetra.NORMAL }
        val k = W / 1080f
        val (cx0, y0, esc0) = marcaPendiente ?: Triple(W / 2f, H - 220f * k, k * .8f)
        val anchoM = 760f * esc0; val altoM = 170f * esc0
        // candidatos: donde la puso el diseño, abajo, arriba y las 4 esquinas (más chica)
        val candidatos = listOf(
            Triple(cx0, y0 + altoM / 2, esc0), Triple(W / 2f, H - 60f * k - altoM / 2, esc0), Triple(W / 2f, 60f * k + altoM / 2, esc0),
            Triple(W * .27f, H - 50f * k - altoM * .35f, esc0 * .62f), Triple(W * .73f, H - 50f * k - altoM * .35f, esc0 * .62f),
            Triple(W * .27f, 50f * k + altoM * .35f, esc0 * .62f), Triple(W * .73f, 50f * k + altoM * .35f, esc0 * .62f),
        )
        fun ocupado(cx: Float, cy: Float, e: Float): Float {
            val w = 760f * e; val h = 170f * e
            var suma = 0.0; var n = 0; var prev = -1f
            val x0 = (cx - w / 2).toInt().coerceIn(0, W - 1); val x1 = (cx + w / 2).toInt().coerceIn(0, W - 1)
            val ya = (cy - h / 2).toInt().coerceIn(0, H - 1); val yb = (cy + h / 2).toInt().coerceIn(0, H - 1)
            val paso = max(2, (w / 40).toInt())
            var y = ya
            while (y <= yb) {
                var x = x0; prev = -1f
                while (x <= x1) {
                    val px = base.getPixel(x, y)
                    val l = (Color.red(px) * .3f + Color.green(px) * .59f + Color.blue(px) * .11f) / 255f
                    if (prev >= 0f) { suma += abs(l - prev); n++ }   // bordes = letra o dibujo
                    prev = l; x += paso
                }
                y += paso
            }
            val salirse = if (cx - w / 2 < 0 || cx + w / 2 > W || cy - h / 2 < 0 || cy + h / 2 > H) 10f else 0f
            return (suma / max(1, n)).toFloat() + salirse
        }
        // el lugar del diseño tiene ventaja (se ve mejor ahí) si no tapa nada
        val mejor = candidatos.withIndex().minBy { (i, t) -> ocupado(t.first, t.second, t.third) * (if (i == 0) .7f else 1f) }.value
        return base to LugarMarca(mejor.first / W, mejor.second / H, mejor.third / k)
    }

    /** La marca, siempre hasta arriba: donde Jubi la acomodó o donde tú la dejaste (agrandada o girada). */
    fun marcaEncima(c: Canvas, ed: Edicion, lugar: LugarMarca, W: Int, H: Int) {
        val k = W / 1080f
        val cx = (ed.marcaX ?: lugar.x) * W; val cy = (ed.marcaY ?: lugar.y) * H
        val esc = lugar.esc * k * ed.marcaEsc.coerceAtLeast(1f)
        c.save(); c.rotate(ed.marcaGiro, cx, cy)
        val sombra = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(cx, cy, 520f * esc, Color.argb(110, 0, 0, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP) }
        c.drawRect(cx - 560f * esc, cy - 150f * esc, cx + 560f * esc, cy + 150f * esc, sombra)
        dibujarMarca(c, cx, cy - 75f * esc, esc)
        c.restore()
    }

    /** Centro y tamaño (en fracción de la imagen) que ocupa la marca: para tocarla y moverla con el dedo. */
    fun cajaMarca(ed: Edicion, lugar: LugarMarca, W: Int, H: Int): FloatArray {
        val esc = lugar.esc * (W / 1080f) * ed.marcaEsc.coerceAtLeast(1f)
        return floatArrayOf(ed.marcaX ?: lugar.x, ed.marcaY ?: lugar.y, 760f * esc / W, 170f * esc / H)
    }

    /** Lo que agregaste tú: tu texto y tus stickers. */
    fun encima(c: Canvas, ed: Edicion, W: Int, H: Int) {
        for (p in ed.pegados) {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = p.tam * W; setShadowLayer(p.tam * W * .08f, 0f, p.tam * W * .04f, Color.argb(120, 0, 0, 0)) }
            val fm = tp.fontMetrics
            c.save(); c.rotate(p.giro, p.x * W, p.y * H)
            c.drawText(p.emoji, p.x * W - tp.measureText(p.emoji) / 2, p.y * H - (fm.ascent + fm.descent) / 2, tp)
            c.restore()
        }
        if (ed.textoPropio.isNotBlank()) {
            val f = when (ed.textoFuente) { 0 -> Fuente(titan ?: Typeface.DEFAULT_BOLD, 400, false); 1 -> peso(outfit, 800); 2 -> peso(outfit, 300, true); else -> peso(manrope, 700) }
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = ed.textoTam * W; color = ed.textoColor; aplicar(this, f)
                setShadowLayer(ed.textoTam * W * .12f, 0f, ed.textoTam * W * .05f, Color.argb(170, 0, 0, 0))
            }
            val ancho = (W * .86f).toInt()
            val lay = StaticLayout.Builder.obtain(ed.textoPropio, 0, ed.textoPropio.length, tp, ancho).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.02f).build()
            c.save(); c.translate(ed.textoX * W - ancho / 2f, ed.textoY * H - lay.height / 2f); lay.draw(c); c.restore()
        }
    }

    private fun soloDiseno(ctx: Context, dis: Diseno, d: Datos, ed: Edicion, W: Int, H: Int): Bitmap {
        fuentes(ctx)
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pal = paleta(d).let { if (ed.acento != null) Paleta(ed.acento, it.oscuro, mezclar(ed.acento, Color.WHITE, .6f)) else it }
        val k = W / 1080f
        val alto = H / 1920f   // 1 en historia, ~0.7 en publicación
        val t = ed.texto
        val neon = ed.neon
        when (dis) {
            Diseno.VINILO -> vinilo(c, d, ed, pal, W, H, k, alto, t, neon)
            Diseno.LETRA -> lineaGrande(c, d, ed, pal, W, H, k, alto, t, neon)
            Diseno.BOLETO -> boleto(c, d, ed, pal, W, H, k, alto, t)
            Diseno.POLAROID -> polaroid(c, d, ed, pal, W, H, k, alto, t)
            Diseno.ONDA -> ondaGigante(c, d, ed, pal, W, H, k, alto, t, neon)
            Diseno.CASETE -> casete(c, d, ed, pal, W, H, k, alto, t)
            Diseno.REVISTA -> revista(c, d, ed, pal, W, H, k, alto, t)
            Diseno.LETRERO -> letrero(c, d, ed, pal, W, H, k, alto, t, neon)
            Diseno.LED -> led(c, d, ed, pal, W, H, k, alto, t, neon)
            Diseno.ELEGANTE -> elegante(c, d, ed, pal, W, H, k, alto, t)
            Diseno.STICKERS -> stickers(c, d, ed, pal, W, H, k, alto, t)
            Diseno.RADIO -> radio(c, d, ed, pal, W, H, k, alto, t, neon)
            Diseno.HOJA -> hoja(c, d, ed, pal, W, H, k, alto, t)
            Diseno.CITA -> cita(c, d, ed, pal, W, H, k, alto, t, neon)
            Diseno.ESCENARIO -> escenario(c, d, ed, pal, W, H, k, alto, t, neon)
            Diseno.MURO -> muro(c, d, ed, pal, W, H, k, alto, t, neon)
            Diseno.PANTALLA -> pantalla(c, d, ed, pal, W, H, k, alto, t)
        }
        return bmp
    }

    private fun tituloArtista(c: Canvas, d: Datos, cx: Float, y: Float, ancho: Float, k: Float, t: Float, color: Int = Color.WHITE, sub: Int = alfa(Color.WHITE, .75f)) {
        centrado(c, d.titulo, cx, y, texto(54f * k * t, color, peso(outfit, 800)), ancho)
        if (d.artista.isNotBlank()) centrado(c, d.artista, cx, y + 58f * k * t, texto(34f * k * t, sub, peso(manrope, 600)), ancho)
    }

    // 1. VINILO NEÓN: el disco gira con tu portada al centro y luces de neón detrás
    private fun vinilo(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float, neon: Boolean) {
        fondo(c, d, ed, pal, W, H, .62f)
        if (neon) {
            luz(c, W * .15f, H * .2f, W * .7f, Color.rgb(255, 43, 214), .38f)
            luz(c, W * .9f, H * .55f, W * .8f, Color.rgb(58, 215, 255), .34f)
            luz(c, W * .4f, H * .95f, W * .6f, pal.vivo, .4f)
        }
        val cx = W / 2f; val cy = H * .36f; val r = min(W * .40f, H * .24f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.argb(120, 0, 0, 0); p.maskFilter = BlurMaskFilter(30f * k, BlurMaskFilter.Blur.NORMAL); c.drawCircle(cx + 10 * k, cy + 24 * k, r, p); p.maskFilter = null
        p.color = Color.rgb(14, 12, 18); c.drawCircle(cx, cy, r, p)
        p.style = Paint.Style.STROKE
        for (i in 0 until 26) { p.strokeWidth = 1.4f * k; p.color = Color.argb(if (i % 3 == 0) 60 else 28, 255, 255, 255); c.drawCircle(cx, cy, r * (.42f + i * .022f), p) }
        p.style = Paint.Style.FILL
        // reflejo del disco
        p.shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, intArrayOf(Color.TRANSPARENT, Color.argb(46, 255, 255, 255), Color.TRANSPARENT), floatArrayOf(.3f, .5f, .7f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, p); p.shader = null
        val et = RectF(cx - r * .38f, cy - r * .38f, cx + r * .38f, cy + r * .38f)
        c.save(); val camino = Path(); camino.addOval(et, Path.Direction.CW); c.clipPath(camino)
        if (d.portada != null) portadaEn(c, d.portada, et) else { p.color = pal.vivo; c.drawOval(et, p) }
        c.restore()
        p.color = Color.rgb(14, 12, 18); c.drawCircle(cx, cy, 10f * k, p)
        if (neon) { p.style = Paint.Style.STROKE; p.strokeWidth = 5f * k; p.color = pal.vivo; p.setShadowLayer(26f * k, 0f, 0f, pal.vivo); c.drawCircle(cx, cy, r + 8f * k, p); p.clearShadowLayer(); p.style = Paint.Style.FILL }
        var y = cy + r + 110f * k * alto.coerceAtLeast(.75f)
        tituloArtista(c, d, cx, y, W * .86f, k, t)
        y += 130f * k * t
        val pl = texto(46f * k * t, Color.WHITE, peso(outfit, 600, true), if (neon) pal.vivo else null, 18f * k)
        y += parrafo(c, "«${d.linea}»", W * .08f, y, W * .84f, pl, 3) + 50f * k
        onda(c, d.onda, W * .1f, y, W * .8f, 90f * k, d.avance, pal.vivo, Color.argb(70, 255, 255, 255), brillo = neon)
        val ptm = texto(26f * k, Color.argb(190, 255, 255, 255), peso(manrope, 700))
        c.drawText(mmss(d.posMs), W * .1f, y + 130f * k, ptm)
        c.drawText(mmss(d.durMs), W * .9f - ptm.measureText(mmss(d.durMs)), y + 130f * k, ptm)
        marca(c, cx, H - 220f * k * alto.coerceAtLeast(.7f), k * .8f)
        grano(c, W, H, .04f)
    }

    // 2. TU LÍNEA: la línea de la canción en grande, con la de antes y la de después
    private fun lineaGrande(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float, neon: Boolean) {
        fondo(c, d, ed, pal, W, H, .66f)
        luz(c, W * .5f, H * .45f, W * .9f, pal.vivo, .28f)
        val x = W * .09f; val ancho = W * .82f
        var y = H * .22f
        if (d.antes.isNotBlank()) y += parrafo(c, d.antes, x, y, ancho, texto(40f * k * t, Color.argb(110, 255, 255, 255), peso(outfit, 500)), 2, Layout.Alignment.ALIGN_NORMAL) + 40f * k
        val pc = texto(150f * k, pal.vivo, peso(outfit, 800))
        c.drawText("“", x - 6f * k, y + 100f * k, pc)
        y += 60f * k
        val pl = texto(86f * k * t, Color.WHITE, peso(outfit, 800), if (neon) pal.vivo else null, 28f * k)
        y += parrafo(c, d.linea, x, y, ancho, pl, 5, Layout.Alignment.ALIGN_NORMAL, 1.0f) + 44f * k
        if (d.despues.isNotBlank()) y += parrafo(c, d.despues, x, y, ancho, texto(40f * k * t, Color.argb(110, 255, 255, 255), peso(outfit, 500)), 2, Layout.Alignment.ALIGN_NORMAL) + 40f * k
        // ficha de la canción
        val fy = max(y + 40f * k, H * .66f)
        val lado = 150f * k
        val r = RectF(x, fy, x + lado, fy + lado)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.save(); val cam = Path(); cam.addRoundRect(r, 24f * k, 24f * k, Path.Direction.CW); c.clipPath(cam)
        if (d.portada != null) portadaEn(c, d.portada, r) else { p.color = pal.vivo; c.drawRect(r, p) }
        c.restore()
        c.drawText(d.titulo.take(34), x + lado + 30f * k, fy + 62f * k, texto(44f * k * t, Color.WHITE, peso(outfit, 800)))
        c.drawText(d.artista.take(40), x + lado + 30f * k, fy + 112f * k, texto(32f * k * t, Color.argb(190, 255, 255, 255), peso(manrope, 600)))
        onda(c, d.onda, x, fy + lado + 50f * k, ancho, 70f * k, d.avance, pal.vivo, Color.argb(60, 255, 255, 255), n = 70)
        marca(c, W / 2f, H - 220f * k * alto.coerceAtLeast(.7f), k * .8f)
    }

    // 3. BOLETO: boleto de concierto con talón perforado
    private fun boleto(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float) {
        fondo(c, d, ed, pal, W, H, .6f)
        val bw = W * .84f; val bh = min(H * .56f, 1060f * k)
        val x = (W - bw) / 2; val y = H * .14f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.argb(140, 0, 0, 0); p.maskFilter = BlurMaskFilter(34f * k, BlurMaskFilter.Blur.NORMAL); c.drawRoundRect(RectF(x + 12 * k, y + 28 * k, x + bw + 12 * k, y + bh + 28 * k), 40f * k, 40f * k, p); p.maskFilter = null
        p.color = Color.rgb(250, 246, 236); c.drawRoundRect(RectF(x, y, x + bw, y + bh), 40f * k, 40f * k, p)
        val foto = RectF(x + 36f * k, y + 36f * k, x + bw - 36f * k, y + bh * .52f)
        c.save(); val cam = Path(); cam.addRoundRect(foto, 26f * k, 26f * k, Path.Direction.CW); c.clipPath(cam)
        if (d.portada != null) portadaEn(c, d.portada, foto) else { p.color = pal.vivo; c.drawRect(foto, p) }
        c.restore()
        val tinta = mezclar(pal.oscuro, Color.BLACK, .4f)
        val pe = texto(26f * k, pal.vivo, peso(manrope, 800)); pe.letterSpacing = .25f
        c.drawText("PASE · PRIMERA FILA", x + 50f * k, foto.bottom + 66f * k, pe)
        var yy = foto.bottom + 90f * k
        yy += parrafo(c, d.titulo, x + 50f * k, yy, bw - 100f * k, texto(58f * k * t, tinta, peso(outfit, 800)), 2, Layout.Alignment.ALIGN_NORMAL, 1f)
        c.drawText(d.artista.take(38), x + 50f * k, yy + 46f * k, texto(34f * k * t, alfa(tinta, .7f), peso(manrope, 600)))
        // perforación
        val py = y + bh * .80f
        p.color = Color.argb(255, 20, 14, 26)
        c.drawCircle(x, py, 30f * k, p); c.drawCircle(x + bw, py, 30f * k, p)
        p.color = alfa(tinta, .35f); p.strokeWidth = 4f * k
        var dx = x + 50f * k; while (dx < x + bw - 50f * k) { c.drawLine(dx, py, dx + 18f * k, py, p); dx += 34f * k }
        val pt = texto(30f * k, tinta, peso(manrope, 700))
        c.drawText("MINUTO ${mmss(d.posMs)}", x + 50f * k, py + 76f * k, pt)
        val asiento = "ASIENTO " + (1 + abs(d.titulo.hashCode()) % 48) + "-" + ('A' + abs(d.artista.hashCode()) % 12)
        c.drawText(asiento, x + bw - 50f * k - pt.measureText(asiento), py + 76f * k, pt)
        onda(c, d.onda, x + 50f * k, py + 100f * k, bw - 100f * k, bh * .2f - 110f * k, 1f, alfa(tinta, .85f), alfa(tinta, .3f), n = 60, gruesa = .4f)
        val pl = texto(44f * k * t, Color.WHITE, peso(outfit, 600, true))
        parrafo(c, "«${d.linea}»", W * .1f, y + bh + 70f * k, W * .8f, pl, 3)
        marca(c, W / 2f, H - 220f * k * alto.coerceAtLeast(.7f), k * .8f)
    }

    // 4. POLAROID: la foto pegada con cinta y tu línea escrita abajo
    private fun polaroid(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float) {
        fondo(c, d, ed, pal, W, H, .5f)
        grano(c, W, H, .06f, 9)
        centrado(c, "MI CANCIÓN DE HOY", W / 2f, 120f * k * alto.coerceAtLeast(.7f), texto(30f * k, Color.argb(215, 255, 255, 255), peso(manrope, 800)).apply { letterSpacing = .2f })
        val pw = 760f * k; val ph = min(900f * k, H * .55f)
        val fx = (W - pw) / 2; val fy = H * .15f
        c.save(); c.rotate(-4f, W / 2f, fy + ph / 2)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.argb(150, 0, 0, 0); p.maskFilter = BlurMaskFilter(26f * k, BlurMaskFilter.Blur.NORMAL); c.drawRect(fx + 16 * k, fy + 34 * k, fx + pw + 16 * k, fy + ph + 34 * k, p); p.maskFilter = null
        p.color = Color.rgb(250, 247, 240); c.drawRect(fx, fy, fx + pw, fy + ph, p)
        val lado = min(pw - 70f * k, ph - 230f * k)
        val foto = RectF(fx + (pw - lado) / 2, fy + 35f * k, fx + (pw + lado) / 2, fy + 35f * k + lado)
        if (d.portada != null) portadaEn(c, d.portada, foto) else { p.color = pal.vivo; c.drawRect(foto, p) }
        parrafo(c, "«${d.linea}»", fx + 40f * k, foto.bottom + 30f * k, pw - 80f * k, texto(42f * k * t, Color.rgb(60, 40, 55), peso(outfit, 500)), 2)
        centrado(c, "${d.titulo} · ${d.artista}", W / 2f, fy + ph - 36f * k, texto(24f * k, mezclar(pal.vivo, Color.BLACK, .4f), peso(manrope, 700)), pw - 60f * k)
        c.restore()
        // cinta adhesiva
        for ((cx, ang) in listOf(W * .35f to -20f, W * .68f to 16f)) {
            c.save(); c.rotate(ang, cx, fy + 6f * k)
            p.color = alfa(pal.claro, .55f); c.drawRect(cx - 95f * k, fy - 22f * k, cx + 95f * k, fy + 34f * k, p)
            c.restore()
        }
        val oy = fy + ph + 90f * k
        onda(c, d.onda, 130f * k, oy, W - 260f * k, 110f * k, d.avance, pal.vivo, Color.argb(72, 255, 255, 255))
        centrado(c, "${mmss(d.posMs)}  ·  aquí voy  ·  ${mmss(d.durMs)}", W / 2f, oy + 160f * k, texto(26f * k, Color.argb(190, 255, 255, 255), peso(manrope, 700)))
        marca(c, W / 2f, H - 230f * k * alto.coerceAtLeast(.7f), k * .85f)
    }

    // 5. ONDA GIGANTE: la huella del sonido de la canción ocupa todo
    private fun ondaGigante(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float, neon: Boolean) {
        fondo(c, d, ed, pal, W, H, .7f)
        luz(c, W * .5f, H * .42f, W * .8f, pal.vivo, .3f)
        val pt = texto(30f * k, pal.vivo, peso(manrope, 800)); pt.letterSpacing = .3f
        c.drawText("LA HUELLA DE MI CANCIÓN", W * .08f, H * .12f, pt)
        var y = H * .12f + 40f * k
        y += parrafo(c, d.titulo, W * .08f, y, W * .84f, texto(96f * k * t, Color.WHITE, titan ?: Typeface.DEFAULT_BOLD), 3, Layout.Alignment.ALIGN_NORMAL, 1f)
        c.drawText(d.artista.take(40), W * .08f, y + 56f * k, texto(40f * k * t, Color.argb(200, 255, 255, 255), peso(outfit, 600)))
        val oy = H * .40f; val oh = H * .26f
        onda(c, d.onda, W * .06f, oy, W * .88f, oh, d.avance, pal.vivo, Color.argb(55, 255, 255, 255), n = 64, gruesa = .7f, brillo = neon)
        // marcador de "aquí voy"
        val mx = W * .06f + W * .88f * d.avance
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.color = Color.WHITE; p.strokeWidth = 4f * k
        c.drawLine(mx, oy - 30f * k, mx, oy + oh + 30f * k, p)
        c.drawCircle(mx, oy - 30f * k, 12f * k, p)
        val ptm = texto(30f * k, Color.WHITE, peso(manrope, 800))
        val etiqueta = "aquí voy · ${mmss(d.posMs)}"
        c.drawText(etiqueta, (mx - ptm.measureText(etiqueta) / 2).coerceIn(W * .06f, W * .94f - ptm.measureText(etiqueta)), oy - 56f * k, ptm)
        parrafo(c, "«${d.linea}»", W * .1f, oy + oh + 80f * k, W * .8f, texto(46f * k * t, Color.WHITE, peso(outfit, 600, true), if (neon) pal.vivo else null, 16f * k), 3)
        marca(c, W / 2f, H - 220f * k * alto.coerceAtLeast(.7f), k * .8f)
    }

    // 6. CASETE: tu canción grabada en un casete
    private fun casete(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float) {
        fondo(c, d, ed, pal, W, H, .6f)
        val cw = W * .86f; val ch = cw * .63f
        val x = (W - cw) / 2; val y = H * .2f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.argb(150, 0, 0, 0); p.maskFilter = BlurMaskFilter(30f * k, BlurMaskFilter.Blur.NORMAL); c.drawRoundRect(RectF(x + 10 * k, y + 26 * k, x + cw + 10 * k, y + ch + 26 * k), 36f * k, 36f * k, p); p.maskFilter = null
        p.shader = LinearGradient(x, y, x, y + ch, mezclar(pal.oscuro, Color.WHITE, .12f), mezclar(pal.oscuro, Color.BLACK, .3f), Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(x, y, x + cw, y + ch), 36f * k, 36f * k, p); p.shader = null
        // etiqueta
        val et = RectF(x + 40f * k, y + 40f * k, x + cw - 40f * k, y + ch * .62f)
        p.color = Color.rgb(248, 240, 222); c.drawRoundRect(et, 18f * k, 18f * k, p)
        p.color = pal.vivo; c.drawRect(et.left, et.top + 60f * k, et.right, et.top + 74f * k, p)
        p.color = mezclar(pal.vivo, Color.WHITE, .4f); c.drawRect(et.left, et.top + 80f * k, et.right, et.top + 88f * k, p)
        c.drawText("LADO A", et.left + 26f * k, et.top + 44f * k, texto(28f * k, Color.rgb(70, 50, 60), peso(manrope, 800)))
        parrafo(c, d.titulo, et.left + 26f * k, et.top + 104f * k, et.width() - 52f * k, texto(50f * k * t, Color.rgb(40, 28, 44), peso(outfit, 800)), 2, Layout.Alignment.ALIGN_NORMAL, 1f)
        // ventana con los carretes
        val vw = RectF(x + cw * .25f, y + ch * .66f, x + cw * .75f, y + ch * .88f)
        p.color = Color.argb(200, 10, 8, 14); c.drawRoundRect(vw, 40f * k, 40f * k, p)
        val rr = vw.height() * .36f
        for ((cx, lleno) in listOf(vw.left + vw.height() * .55f to (1f - d.avance), vw.right - vw.height() * .55f to d.avance)) {
            p.color = Color.rgb(60, 40, 30); c.drawCircle(cx, vw.centerY(), rr * (.45f + .55f * lleno), p)
            p.color = Color.rgb(235, 228, 215); c.drawCircle(cx, vw.centerY(), rr * .38f, p)
            p.color = Color.rgb(30, 22, 26)
            for (j in 0 until 6) { val a = j * PI.toFloat() / 3; c.drawCircle(cx + cos(a) * rr * .24f, vw.centerY() + sin(a) * rr * .24f, rr * .07f, p) }
        }
        c.drawText(d.artista.take(36), x + 46f * k, y + ch - 30f * k, texto(30f * k * t, Color.argb(220, 255, 255, 255), peso(manrope, 700)))
        var yy = y + ch + 90f * k
        yy += parrafo(c, "«${d.linea}»", W * .1f, yy, W * .8f, texto(48f * k * t, Color.WHITE, peso(outfit, 600, true)), 3) + 40f * k
        onda(c, d.onda, W * .12f, yy, W * .76f, 80f * k, d.avance, pal.vivo, Color.argb(66, 255, 255, 255), n = 70)
        marca(c, W / 2f, H - 220f * k * alto.coerceAtLeast(.7f), k * .8f)
    }

    // 7. REVISTA: tu portada como portada de revista con titular
    private fun revista(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val todo = RectF(0f, 0f, W.toFloat(), H.toFloat())
        if (d.portada != null && ed.fondo == Fondo.PORTADA) portadaEn(c, d.portada, todo) else fondo(c, d, ed, pal, W, H, .2f)
        p.shader = LinearGradient(0f, H * .35f, 0f, H.toFloat(), Color.TRANSPARENT, Color.argb(235, 0, 0, 0), Shader.TileMode.CLAMP); c.drawRect(todo, p); p.shader = null
        p.shader = LinearGradient(0f, 0f, 0f, H * .25f, Color.argb(160, 0, 0, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP); c.drawRect(todo, p); p.shader = null
        val cab = texto(150f * k, Color.WHITE, titan ?: Typeface.DEFAULT_BOLD)
        centrado(c, "COCOTEANDO", W / 2f, 190f * k, cab, W * .92f)
        val sub = texto(26f * k, pal.vivo, peso(manrope, 800)); sub.letterSpacing = .3f
        centrado(c, "EDICIÓN ESPECIAL · ${mmss(d.posMs)}", W / 2f, 240f * k, sub)
        var y = H * .55f
        val pe = texto(30f * k, Color.BLACK, peso(manrope, 800))
        val ew = pe.measureText("EXCLUSIVA") + 40f * k
        p.color = pal.vivo; c.drawRect(W * .07f, y, W * .07f + ew, y + 52f * k, p)
        c.drawText("EXCLUSIVA", W * .07f + 20f * k, y + 38f * k, pe)
        y += 80f * k
        y += parrafo(c, "«${d.linea}»", W * .07f, y, W * .86f, texto(84f * k * t, Color.WHITE, peso(outfit, 900)), 4, Layout.Alignment.ALIGN_NORMAL, .98f) + 30f * k
        c.drawText("${d.titulo} — ${d.artista}".take(52), W * .07f, y + 30f * k, texto(34f * k * t, Color.argb(220, 255, 255, 255), peso(manrope, 700)))
        marca(c, W / 2f, H - 200f * k * alto.coerceAtLeast(.7f), k * .75f)
    }

    // 8. LETRERO DE NEÓN: tu línea brillando en tubos de neón sobre una pared oscura
    private fun letrero(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float, neon: Boolean) {
        if (ed.fondo == Fondo.PORTADA) c.drawColor(Color.rgb(16, 12, 20)) else fondo(c, d, ed, pal, W, H, .75f)
        // ladrillos
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.color = Color.argb(30, 255, 255, 255); p.strokeWidth = 2f * k
        val lh = 70f * k; var fila = 0; var y = 0f
        while (y < H) { c.drawLine(0f, y, W.toFloat(), y, p); var x = if (fila % 2 == 0) 0f else 75f * k; while (x < W) { c.drawLine(x, y, x, y + lh, p); x += 150f * k }; y += lh; fila++ }
        val col = ed.color ?: pal.vivo
        luz(c, W / 2f, H * .42f, W * .9f, col, .35f)
        val tubo = texto(92f * k * t, mezclar(col, Color.WHITE, .55f), peso(outfit, 700), col, if (neon) 34f * k else 0f)
        val alto1 = parrafo(c, d.linea, W * .08f, H * .26f, W * .84f, tubo, 5, inter = 1.08f)
        if (neon) { tubo.setShadowLayer(12f * k, 0f, 0f, col); parrafo(c, d.linea, W * .08f, H * .26f, W * .84f, tubo, 5, inter = 1.08f) }
        val y2 = H * .26f + alto1 + 80f * k
        val pt = texto(40f * k * t, Color.argb(220, 255, 255, 255), peso(manrope, 700), if (neon) col else null, 14f * k)
        centrado(c, "${d.titulo} · ${d.artista}", W / 2f, y2, pt, W * .86f)
        onda(c, d.onda, W * .15f, y2 + 50f * k, W * .7f, 70f * k, d.avance, col, Color.argb(50, 255, 255, 255), n = 60, brillo = neon)
        marca(c, W / 2f, H - 220f * k * alto.coerceAtLeast(.7f), k * .8f)
    }

    // 9. MARQUESINA LED: la canción en foquitos como en la entrada del teatro
    private fun led(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float, neon: Boolean) {
        fondo(c, d, ed, pal, W, H, .72f)
        val col = ed.color ?: pal.vivo
        val mx = W * .06f; val my = H * .18f; val mw = W * .88f; val mh = H * .36f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(18, 14, 22); c.drawRoundRect(RectF(mx, my, mx + mw, my + mh), 30f * k, 30f * k, p)
        // foquitos alrededor
        val paso = 42f * k
        var i = 0
        fun foco(x: Float, y: Float) { p.color = if (i++ % 2 == 0) Color.rgb(255, 226, 140) else mezclar(col, Color.WHITE, .3f); if (neon) p.setShadowLayer(12f * k, 0f, 0f, p.color); c.drawCircle(x, y, 9f * k, p); p.clearShadowLayer() }
        var x = mx + 24f * k; while (x < mx + mw - 10f * k) { foco(x, my + 22f * k); foco(x, my + mh - 22f * k); x += paso }
        var y = my + 22f * k + paso; while (y < my + mh - 30f * k) { foco(mx + 22f * k, y); foco(mx + mw - 22f * k, y); y += paso }
        val pl = texto(26f * k, col, peso(manrope, 800)); pl.letterSpacing = .3f
        centrado(c, "HOY SUENA", W / 2f, my + 90f * k, pl)
        val pt = texto(80f * k * t, Color.rgb(255, 236, 170), titan ?: Typeface.DEFAULT_BOLD, if (neon) Color.rgb(255, 180, 60) else null, 22f * k)
        val altoT = parrafo(c, d.titulo.uppercase(), mx + 60f * k, my + 120f * k, mw - 120f * k, pt, 3, inter = 1f)
        centrado(c, d.artista.uppercase(), W / 2f, my + 120f * k + altoT + 60f * k, texto(36f * k * t, Color.WHITE, peso(manrope, 800)), mw - 120f * k)
        // patas
        p.color = Color.rgb(30, 24, 36); c.drawRect(mx + mw * .2f, my + mh, mx + mw * .2f + 24f * k, my + mh + 60f * k, p); c.drawRect(mx + mw * .8f - 24f * k, my + mh, mx + mw * .8f, my + mh + 60f * k, p)
        var yy = my + mh + 140f * k
        yy += parrafo(c, "«${d.linea}»", W * .1f, yy, W * .8f, texto(48f * k * t, Color.WHITE, peso(outfit, 600, true)), 3) + 40f * k
        onda(c, d.onda, W * .12f, yy, W * .76f, 80f * k, d.avance, col, Color.argb(60, 255, 255, 255), n = 70, brillo = neon)
        marca(c, W / 2f, H - 220f * k * alto.coerceAtLeast(.7f), k * .8f)
    }

    // 10. ELEGANTE: limpio, con líneas doradas
    private fun elegante(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float) {
        if (ed.fondo == Fondo.PORTADA) c.drawColor(Color.rgb(14, 12, 16)) else fondo(c, d, ed, pal, W, H, .8f)
        val oro = Color.rgb(223, 190, 122)
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.style = Paint.Style.STROKE; p.strokeWidth = 2f * k; p.color = alfa(oro, .7f)
        c.drawRect(W * .05f, H * .03f, W * .95f, H * .97f, p)
        c.drawRect(W * .065f, H * .038f, W * .935f, H * .962f, p)
        p.style = Paint.Style.FILL
        val lado = min(W * .62f, H * .36f)
        val foto = RectF((W - lado) / 2, H * .12f, (W + lado) / 2, H * .12f + lado)
        if (d.portada != null) portadaEn(c, d.portada, foto) else { p.color = pal.vivo; c.drawRect(foto, p) }
        p.style = Paint.Style.STROKE; p.color = oro; c.drawRect(foto, p); p.style = Paint.Style.FILL
        var y = foto.bottom + 110f * k
        y += parrafo(c, d.linea, W * .12f, y, W * .76f, texto(56f * k * t, Color.rgb(245, 238, 225), peso(outfit, 300, true)), 4, inter = 1.15f) + 50f * k
        p.color = oro; p.strokeWidth = 2f * k; c.drawLine(W * .42f, y, W * .58f, y, p)
        y += 70f * k
        val pt = texto(32f * k * t, oro, peso(manrope, 700)); pt.letterSpacing = .25f
        centrado(c, d.titulo.uppercase(), W / 2f, y, pt, W * .8f)
        centrado(c, d.artista, W / 2f, y + 52f * k, texto(30f * k * t, Color.argb(170, 255, 255, 255), peso(outfit, 400)), W * .8f)
        onda(c, d.onda, W * .2f, y + 100f * k, W * .6f, 50f * k, d.avance, oro, alfa(oro, .2f), n = 80, gruesa = .4f)
        marca(c, W / 2f, H - 210f * k * alto.coerceAtLeast(.7f), k * .7f)
    }

    // 11. STICKERS: tu portada rodeada de stickers divertidos
    private fun stickers(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float) {
        fondo(c, d, ed, pal, W, H, .45f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val lado = W * .68f
        val foto = RectF((W - lado) / 2, H * .16f, (W + lado) / 2, H * .16f + lado)
        c.save(); c.rotate(3f, foto.centerX(), foto.centerY())
        p.color = Color.WHITE; c.drawRoundRect(RectF(foto.left - 18 * k, foto.top - 18 * k, foto.right + 18 * k, foto.bottom + 18 * k), 40f * k, 40f * k, p)
        c.save(); val cam = Path(); cam.addRoundRect(foto, 28f * k, 28f * k, Path.Direction.CW); c.clipPath(cam)
        if (d.portada != null) portadaEn(c, d.portada, foto) else { p.color = pal.vivo; c.drawRect(foto, p) }
        c.restore(); c.restore()
        // stickers
        fun pegatina(rotulo: String, x: Float, y: Float, ang: Float, fondoCol: Int, tinta: Int, tam: Float) {
            val pt = texto(tam * k, tinta, titan ?: Typeface.DEFAULT_BOLD)
            val w = pt.measureText(rotulo) + 50f * k; val h = tam * k * 1.5f
            c.save(); c.rotate(ang, x, y)
            p.color = Color.WHITE; c.drawRoundRect(RectF(x - w / 2 - 8 * k, y - h / 2 - 8 * k, x + w / 2 + 8 * k, y + h / 2 + 8 * k), h, h, p)
            p.color = fondoCol; c.drawRoundRect(RectF(x - w / 2, y - h / 2, x + w / 2, y + h / 2), h, h, p)
            val fm = pt.fontMetrics; c.drawText(rotulo, x - pt.measureText(rotulo) / 2, y - (fm.ascent + fm.descent) / 2, pt)
            c.restore()
        }
        pegatina("¡TEMAZO!", foto.left + 40f * k, foto.top + 10f * k, -14f, Color.rgb(255, 214, 64), Color.rgb(45, 25, 80), 46f)
        pegatina("EN REPEAT", foto.right - 30f * k, foto.top + lado * .35f, 12f, pal.vivo, Color.WHITE, 36f)
        pegatina("♥ ${mmss(d.posMs)}", foto.left + 60f * k, foto.bottom - 20f * k, 8f, Color.rgb(255, 77, 141), Color.WHITE, 40f)
        pegatina("🔥🔥🔥", foto.right - 70f * k, foto.bottom + 30f * k, -10f, Color.rgb(40, 24, 60), Color.WHITE, 40f)
        var y = foto.bottom + 130f * k
        y += parrafo(c, d.titulo, W * .08f, y, W * .84f, texto(64f * k * t, Color.WHITE, titan ?: Typeface.DEFAULT_BOLD).apply { setShadowLayer(0.1f, 0f, 6f * k, Color.argb(180, 20, 10, 30)) }, 2, inter = 1f)
        centrado(c, d.artista, W / 2f, y + 50f * k, texto(34f * k * t, Color.WHITE, peso(manrope, 700)), W * .84f)
        parrafo(c, "«${d.linea}»", W * .1f, y + 100f * k, W * .8f, texto(42f * k * t, Color.WHITE, peso(outfit, 600, true)), 2)
        marca(c, W / 2f, H - 220f * k * alto.coerceAtLeast(.7f), k * .8f)
    }

    // 12. RADIO COCO FM: radio antiguo con el dial en el minuto exacto
    private fun radio(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float, neon: Boolean) {
        fondo(c, d, ed, pal, W, H, .65f)
        val rw = W * .86f; val rh = rw * .72f
        val x = (W - rw) / 2; val y = H * .14f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.argb(150, 0, 0, 0); p.maskFilter = BlurMaskFilter(30f * k, BlurMaskFilter.Blur.NORMAL); c.drawRoundRect(RectF(x + 10 * k, y + 26 * k, x + rw + 10 * k, y + rh + 26 * k), 60f * k, 60f * k, p); p.maskFilter = null
        p.shader = LinearGradient(x, y, x, y + rh, Color.rgb(120, 70, 40), Color.rgb(70, 38, 22), Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(x, y, x + rw, y + rh), 60f * k, 60f * k, p); p.shader = null
        // bocina con la portada
        val bocina = RectF(x + 40f * k, y + 40f * k, x + rw * .46f, y + rh - 40f * k)
        c.save(); val cam = Path(); cam.addRoundRect(bocina, 40f * k, 40f * k, Path.Direction.CW); c.clipPath(cam)
        if (d.portada != null) portadaEn(c, d.portada, bocina) else { p.color = pal.vivo; c.drawRect(bocina, p) }
        p.color = Color.argb(90, 30, 15, 8); var gy = bocina.top + 10f * k; while (gy < bocina.bottom) { c.drawRect(bocina.left, gy, bocina.right, gy + 6f * k, p); gy += 20f * k }
        c.restore()
        // dial
        val dial = RectF(x + rw * .5f, y + 50f * k, x + rw - 40f * k, y + rh * .48f)
        p.color = Color.rgb(250, 232, 190); c.drawRoundRect(dial, 20f * k, 20f * k, p)
        val pd = texto(22f * k, Color.rgb(90, 60, 40), peso(manrope, 700))
        for (i in 0..4) { val fx = dial.left + 20f * k + (dial.width() - 40f * k) * i / 4f; c.drawText((88 + i * 5).toString(), fx - 12f * k, dial.bottom - 18f * k, pd); p.color = Color.rgb(90, 60, 40); c.drawRect(fx - 1.5f * k, dial.top + 20f * k, fx + 1.5f * k, dial.top + 50f * k, p) }
        val aguja = dial.left + 20f * k + (dial.width() - 40f * k) * d.avance
        p.color = Color.rgb(220, 40, 30); if (neon) p.setShadowLayer(10f * k, 0f, 0f, Color.RED); c.drawRect(aguja - 3f * k, dial.top + 10f * k, aguja + 3f * k, dial.bottom - 10f * k, p); p.clearShadowLayer()
        c.drawText("COCO FM", dial.left, dial.bottom + 60f * k, texto(46f * k, Color.rgb(250, 222, 160), titan ?: Typeface.DEFAULT_BOLD))
        // perillas
        for (i in 0..1) { val cx = dial.left + dial.width() * (.25f + .5f * i); val cy = y + rh - 90f * k; p.color = Color.rgb(40, 22, 14); c.drawCircle(cx, cy, 46f * k, p); p.color = Color.rgb(200, 170, 120); c.drawCircle(cx, cy, 36f * k, p) }
        var yy = y + rh + 100f * k
        tituloArtista(c, d, W / 2f, yy, W * .86f, k, t)
        yy += 140f * k * t
        yy += parrafo(c, "«${d.linea}»", W * .1f, yy, W * .8f, texto(46f * k * t, Color.WHITE, peso(outfit, 600, true)), 3) + 30f * k
        onda(c, d.onda, W * .12f, yy, W * .76f, 70f * k, d.avance, Color.rgb(250, 222, 160), Color.argb(60, 255, 255, 255), n = 70)
        marca(c, W / 2f, H - 220f * k * alto.coerceAtLeast(.7f), k * .8f)
    }

    // ───────────── estrofas (las líneas que escogiste) ─────────────
    private fun lineasEstrofa(d: Datos) = d.estrofa.ifEmpty { listOf(d.linea) }.take(12)

    // E1. HOJA DE LETRA: cuaderno con tus líneas; la que sonaba resaltada
    private fun hoja(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float) {
        fondo(c, d, ed, pal, W, H, .55f)
        val hx = W * .07f; val hy = H * .1f; val hw = W * .86f; val hh = H * .68f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.argb(140, 0, 0, 0); p.maskFilter = BlurMaskFilter(30f * k, BlurMaskFilter.Blur.NORMAL); c.drawRect(hx + 10 * k, hy + 24 * k, hx + hw + 10 * k, hy + hh + 24 * k, p); p.maskFilter = null
        p.color = Color.rgb(252, 249, 240); c.drawRoundRect(RectF(hx, hy, hx + hw, hy + hh), 18f * k, 18f * k, p)
        p.color = Color.argb(60, 80, 120, 200); p.strokeWidth = 2f * k
        var ly = hy + 170f * k; while (ly < hy + hh - 20f * k) { c.drawLine(hx + 20f * k, ly, hx + hw - 20f * k, ly, p); ly += 64f * k }
        p.color = Color.argb(120, 230, 80, 80); c.drawLine(hx + 110f * k, hy, hx + 110f * k, hy + hh, p)
        c.drawText(d.titulo.take(30), hx + 140f * k, hy + 100f * k, texto(48f * k * t, Color.rgb(40, 30, 50), peso(outfit, 800)))
        c.drawText(d.artista.take(34), hx + 140f * k, hy + 145f * k, texto(28f * k, Color.rgb(110, 90, 110), peso(manrope, 600)))
        var y = hy + 200f * k
        lineasEstrofa(d).forEachIndexed { i, l ->
            val es = i == d.actual
            val pt = texto((if (es) 46f else 40f) * k * t, if (es) Color.rgb(30, 20, 40) else Color.rgb(80, 70, 90), peso(outfit, if (es) 800 else 500))
            val h = StaticLayout.Builder.obtain(l, 0, l.length, pt, (hw - 180f * k).toInt()).build().height.toFloat()
            if (y + h > hy + hh - 30f * k) return@forEachIndexed
            if (es) { p.color = alfa(pal.vivo, .45f); c.drawRoundRect(RectF(hx + 128f * k, y - 6f * k, hx + hw - 30f * k, y + h + 6f * k), 10f * k, 10f * k, p) }
            y += parrafo(c, l, hx + 140f * k, y, hw - 180f * k, pt, 3, Layout.Alignment.ALIGN_NORMAL) + 22f * k
        }
        onda(c, d.onda, W * .12f, hy + hh + 70f * k, W * .76f, 70f * k, d.avance, pal.vivo, Color.argb(60, 255, 255, 255), n = 70)
        marca(c, W / 2f, H - 210f * k * alto.coerceAtLeast(.7f), k * .75f)
    }

    // E2. CITA: tus líneas como una cita grande
    private fun cita(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float, neon: Boolean) {
        fondo(c, d, ed, pal, W, H, .7f)
        luz(c, W * .2f, H * .3f, W * .8f, pal.vivo, .3f)
        c.drawText("“", W * .07f, H * .2f, texto(300f * k, alfa(pal.vivo, .9f), peso(outfit, 800)))
        var y = H * .22f
        val lineas = lineasEstrofa(d)
        val tam = when { lineas.size <= 2 -> 72f; lineas.size <= 4 -> 58f; else -> 46f }
        lineas.forEachIndexed { i, l ->
            val es = i == d.actual
            val pt = texto(tam * k * t, if (es) Color.WHITE else Color.argb(170, 255, 255, 255), peso(outfit, if (es) 800 else 500), if (es && neon) pal.vivo else null, 20f * k)
            y += parrafo(c, l, W * .1f, y, W * .8f, pt, 3, Layout.Alignment.ALIGN_NORMAL, 1.02f) + 18f * k
        }
        y += 40f * k
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.color = pal.vivo; c.drawRect(W * .1f, y, W * .1f + 80f * k, y + 6f * k, p)
        c.drawText("${d.titulo} — ${d.artista}".take(44), W * .1f, y + 60f * k, texto(34f * k * t, Color.WHITE, peso(manrope, 700)))
        onda(c, d.onda, W * .1f, y + 100f * k, W * .8f, 60f * k, d.avance, pal.vivo, Color.argb(60, 255, 255, 255), n = 70)
        marca(c, W / 2f, H - 220f * k * alto.coerceAtLeast(.7f), k * .8f)
    }

    // E3. ESCENARIO: tus líneas en la pantalla gigante del concierto, con reflectores
    private fun escenario(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float, neon: Boolean) {
        fondo(c, d, ed, pal, W, H, .78f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 5) {
            val x0 = W * (.1f + .2f * i); val ang = (i - 2) * .18f
            val x1 = x0 + sin(ang) * H; val y1 = cos(ang) * H
            val col = if (i % 2 == 0) pal.vivo else Color.rgb(58, 215, 255)
            p.shader = LinearGradient(x0, 0f, x1, y1, alfa(mezclar(col, Color.WHITE, .4f), .35f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            val cam = Path(); cam.moveTo(x0 - 6f * k, 0f); cam.lineTo(x0 + 6f * k, 0f); cam.lineTo(x1 + 90f * k, y1); cam.lineTo(x1 - 90f * k, y1); cam.close()
            c.drawPath(cam, p)
        }
        p.shader = null
        val pan = RectF(W * .06f, H * .14f, W * .94f, H * .62f)
        p.color = Color.argb(225, 8, 6, 12); c.drawRoundRect(pan, 24f * k, 24f * k, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 4f * k; p.color = pal.vivo; if (neon) p.setShadowLayer(24f * k, 0f, 0f, pal.vivo); c.drawRoundRect(pan, 24f * k, 24f * k, p); p.clearShadowLayer(); p.style = Paint.Style.FILL
        var y = pan.top + 60f * k
        val lineas = lineasEstrofa(d)
        val tam = when { lineas.size <= 2 -> 64f; lineas.size <= 4 -> 52f; else -> 42f }
        lineas.forEachIndexed { i, l ->
            val es = i == d.actual
            val pt = texto(tam * k * t, if (es) pal.vivo else Color.argb(200, 255, 255, 255), peso(outfit, if (es) 800 else 600), if (es && neon) pal.vivo else null, 22f * k)
            if (y < pan.bottom - 60f * k) y += parrafo(c, l, pan.left + 40f * k, y, pan.width() - 80f * k, pt, 3) + 16f * k
        }
        // público
        p.color = Color.argb(235, 0, 0, 0)
        val r = Random(5)
        for (i in 0 until 18) { val cx = W * (i + r.nextFloat() * .6f) / 18f; val rr = 30f * k * (.85f + r.nextFloat() * .4f); val cy = H * .74f + r.nextFloat() * 30f * k; c.drawCircle(cx, cy, rr, p); c.drawRoundRect(RectF(cx - rr * 1.6f, cy + rr * .8f, cx + rr * 1.6f, H * .84f), rr, rr, p) }
        p.color = Color.argb(235, 0, 0, 0); c.drawRect(0f, H * .82f, W.toFloat(), H.toFloat(), p)
        tituloArtista(c, d, W / 2f, pan.bottom + 90f * k, W * .86f, k, t)
        marca(c, W / 2f, H - 200f * k * alto.coerceAtLeast(.7f), k * .75f)
    }

    // E4. MURO DE LETRA: toda la letra llena la imagen; la línea que sonaba brilla
    private fun muro(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float, neon: Boolean) {
        fondo(c, d, ed, pal, W, H, .78f)
        val todas = d.todas.ifEmpty { lineasEstrofa(d) }
        val actual = if (d.todas.isEmpty()) d.actual else d.indiceTodas
        val arriba = 150f * k; val abajo = H - 330f * k * alto.coerceAtLeast(.7f)
        // tamaño que hace caber TODA la letra (entre 18 y 64 puntos de 1080)
        var tam = 64f
        fun medir(tm: Float): Float { var h = 0f; todas.forEachIndexed { i, l -> val pt = texto(tm * k * t, Color.WHITE, peso(outfit, if (i == actual) 800 else 600)); h += StaticLayout.Builder.obtain(l, 0, l.length, pt, (W * .86f).toInt()).build().height + 8f * k }; return h }
        while (tam > 18f && medir(tam) > abajo - arriba) tam -= 2f
        c.drawText(d.titulo.take(34), W * .07f, arriba - 40f * k, texto(44f * k * t, pal.vivo, peso(outfit, 800)))
        var y = arriba
        todas.forEachIndexed { i, l ->
            if (y > abajo) return@forEachIndexed
            val es = i == actual
            val pt = texto(tam * k * t * (if (es) 1.12f else 1f), if (es) Color.WHITE else Color.argb(150, 255, 255, 255), peso(outfit, if (es) 800 else 600), if (es && neon) pal.vivo else null, 18f * k)
            if (es) { val p = Paint(Paint.ANTI_ALIAS_FLAG); p.color = alfa(pal.vivo, .28f); val h = StaticLayout.Builder.obtain(l, 0, l.length, pt, (W * .86f).toInt()).build().height; c.drawRoundRect(RectF(W * .05f, y - 6f * k, W * .95f, y + h + 6f * k), 14f * k, 14f * k, p) }
            y += parrafo(c, l, W * .07f, y, W * .86f, pt, 3, Layout.Alignment.ALIGN_NORMAL, 1.0f) + 8f * k
        }
        marca(c, W / 2f, H - 210f * k * alto.coerceAtLeast(.7f), k * .75f)
    }

    // 13. TU PANTALLA: lo que estabas viendo (tu efecto y tu letra) congelado, con un marco elegante
    private fun pantalla(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, alto: Float, t: Float) {
        val cap = d.captura
        if (cap == null) { fondo(c, d, ed, pal, W, H, .6f) } else {
            recortarLlenando(c, cap, W, H)
            val p = Paint(); p.shader = LinearGradient(0f, H * .6f, 0f, H.toFloat(), Color.TRANSPARENT, Color.argb(210, 0, 0, 0), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), p)
        }
        tituloArtista(c, d, W / 2f, H - 380f * k * alto.coerceAtLeast(.7f), W * .86f, k, t)
        onda(c, d.onda, W * .12f, H - 290f * k * alto.coerceAtLeast(.7f), W * .76f, 50f * k, d.avance, pal.vivo, Color.argb(60, 255, 255, 255), n = 70)
        marca(c, W / 2f, H - 200f * k * alto.coerceAtLeast(.7f), k * .7f)
    }
}

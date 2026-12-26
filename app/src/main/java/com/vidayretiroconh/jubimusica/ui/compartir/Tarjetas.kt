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
        MURO("Muro de letra", true), PANTALLA("Tu pantalla"),
        LIBRE("✏️ Libre: tú lo armas", true), NOTA("Nota del celular", true), CHAT("Chat", true), RECIBO("Ticket de la peda", true),
        PIZARRON("Pizarrón de cantina", true), PALENQUE("Cartel de palenque", true), LADRILLO("Neón en la pared", true),
        ATARDECER("Atardecer", true), DISCO("Lado A del disco", true), POSTAL("Postal", true), KARAOKE("Pantalla de karaoke", true),
        CINE("Película", true), PERIODICO("Periódico", true), NOCHE("Noche estrellada", true);

        companion object {
            val sueltos = entries.filter { !it.estrofa && it != PANTALLA }
            /** Los que sirven con una o varias líneas (Libre primero). */
            val deEstrofa = listOf(LIBRE) + entries.filter { it.estrofa && it != MURO && it != LIBRE }
        }
    }

    enum class Fondo(val nombre: String) { PORTADA("Portada"), AMBIENTE("Mi ambiente"), DEGRADADO("Degradado"), NEGRO("Negro"), PANTALLA("Mi pantalla con el efecto"), FOTO("📷 Tu foto"), EXTRA("Repertorio") }

    /** El repertorio de fondos (todos dibujados por la app: originales de Cocoteando). */
    val fondosExtra = listOf(
        "🌅 Atardecer", "🌴 Palmeras", "🥥 Cocos", "🎶 Notas", "🎉 Confeti", "✨ Destellos", "🌌 Galaxia", "⭐ Estrellas",
        "🟣 Synthwave", "☀️ Rayos de sol", "🌊 Mar", "🔥 Fuego", "🍬 Pastel", "🏆 Oro", "🌿 Selva", "⚪ Lunares",
        "📏 Rayas retro", "🏁 Cuadros", "〰️ Ondas", "💗 Corazones", "🪩 Bola disco", "🧱 Ladrillo", "🎸 Escenario", "🍹 Coctel",
    )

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
        val textoGiro: Float = 0f,
        val fondoExtra: Int = 0,                       // cuál del repertorio (si fondo = EXTRA)
        // modo Libre: la letra, el título y la portada se mueven, agrandan y giran como stickers
        val letraX: Float = .5f, val letraY: Float = .42f, val letraEsc: Float = 1f, val letraGiro: Float = 0f,
        val tituloX: Float = .5f, val tituloY: Float = .7f, val tituloEsc: Float = 1f, val tituloGiro: Float = 0f,
        val portadaX: Float = .5f, val portadaY: Float = .2f, val portadaEsc: Float = 1f, val portadaGiro: Float = 0f,
        val conPortada: Boolean = true, val fuenteLetra: Int = 0, val colorLetra: Int = Color.WHITE,
    )

    val fuentesTexto = listOf("Gordita", "Moderna", "Elegante", "Sencilla", "Delgada", "Máquina")
    val stickers = listOf(
        "🔥", "❤️", "❤️‍🔥", "💔", "❤️‍🩹", "💯", "😍", "🥰", "😘", "😚", "🤩", "🥳", "🤠", "🥵", "😈", "🫦", "🫠", "🫶", "🫰",
        "🤣", "😁", "😄", "☺️", "😢", "😭", "🥺", "🙌", "👏", "🤘", "💃", "🕺", "🎤", "🎶", "🎧", "🎸", "🥁", "🎺",
        "🍻", "🍺", "🥂", "🍹", "🍾", "🥃", "🥥", "🌴", "🌊", "🌅", "🌙", "⭐", "✨", "🎉", "🎊", "🪩", "👑", "💎", "🌹", "🌺",
    )

    /** La zona que ninguna red recorta (historias y publicaciones): ahí vive siempre la marca. [izq, arriba, der, abajo] en fracción. */
    fun zona(W: Int, H: Int): FloatArray = if (H.toFloat() / W > 1.5f) floatArrayOf(.06f, .16f, .94f, .80f) else floatArrayOf(.07f, .07f, .93f, .93f)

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
        val foto: Bitmap? = null,              // tu foto de la galería (fondo «Tu foto»)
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
            ed.fondo == Fondo.EXTRA -> { fondoRepertorio(c, ed.fondoExtra, pal, W, H); c.drawColor(alfa(Color.BLACK, oscuro * .35f)) }
            ed.fondo == Fondo.FOTO && d.foto != null -> { recortarLlenando(c, d.foto, W, H); c.drawColor(alfa(Color.BLACK, oscuro * .6f)) }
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
    /** El diseño le apartó a la marca un lugar ya pensado para la zona segura (los diseños nuevos). */
    private var marcaFija = false
    private fun marcaAqui(c: Canvas, cx: Float, y: Float, esc: Float) { marcaFija = true; marca(c, cx, y, esc) }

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
        encima(c, ed, W, H, d, dis == Diseno.LIBRE)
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
        diferirMarca = true; marcaPendiente = null; marcaFija = false
        estilo = ed.estiloLetra; estiloAcento = ed.acento ?: paleta(d).vivo; estiloW = W; estiloK = W / 1080f
        val base = try { soloDiseno(ctx, dis, d, ed, W, H) } finally { diferirMarca = false; estilo = EstiloLetra.NORMAL }
        val k = W / 1080f
        val (cx0, y0, esc0Diseno) = marcaPendiente ?: Triple(W / 2f, H - 220f * k, k * .8f)
        // el tamaño de siempre es el mínimo: nunca más chica que esto
        val esc0 = max(esc0Diseno, k * .7f)
        val z = zona(W, H)
        val zl = z[0] * W; val zt = z[1] * H; val zr = z[2] * W; val zb = z[3] * H
        val anchoM = 760f * esc0; val altoM = 170f * esc0
        fun ocupado(cx: Float, cy: Float, e: Float): Float {
            val w = 760f * e; val h = 170f * e
            var suma = 0.0; var n = 0; var prev: Float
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
            return (suma / max(1, n)).toFloat()
        }
        // SIEMPRE dentro de la zona que no se recorta: se prueban lugares ahí y se escoge el más tranquilo (sin tapar letra)
        val candidatos = mutableListOf<Pair<Float, Float>>()
        val ys = generateSequence(zt + altoM / 2) { it + 34f * k }.takeWhile { it <= zb - altoM / 2 }.toList()
        val xs = listOf(W / 2f, zl + anchoM / 2, zr - anchoM / 2).filter { it - anchoM / 2 >= zl - 1 && it + anchoM / 2 <= zr + 1 }.distinct()
        for (y in ys) for (x in xs) candidatos += x to y
        // donde el diseño la quería, metida a la zona
        val propio = cx0.coerceIn(zl + anchoM / 2, zr - anchoM / 2) to (y0 + altoM / 2).coerceIn(zt + altoM / 2, zb - altoM / 2)
        candidatos += propio
        val zc = (zt + zb) / 2
        // si el diseño ya le apartó su lugar, ahí va (metido a la zona segura); si no, se busca el hueco más tranquilo
        val mejor = if (marcaFija && marcaPendiente != null) propio else candidatos.minBy { (x, y) ->
            ocupado(x, y, esc0) * (if (x to y == propio) (if (marcaPendiente != null) .55f else .8f) else 1f) + abs(y - zc) / H * .02f + abs(x - W / 2f) / W * .01f
        }
        return base to LugarMarca(mejor.first / W, mejor.second / H, esc0 / k)
    }

    /** Medio ancho y medio alto (fracción de la imagen) que ocupa la marca girada: para no salirse de la zona. */
    fun mitadesMarca(ed: Edicion, lugar: LugarMarca, W: Int, H: Int): Pair<Float, Float> {
        val esc = lugar.esc * (W / 1080f) * ed.marcaEsc.coerceAtLeast(1f)
        val w = 760f * esc; val h = 190f * esc
        val a = Math.toRadians(ed.marcaGiro.toDouble())
        val ca = abs(cos(a)).toFloat(); val sa = abs(sin(a)).toFloat()
        return ((w / 2 * ca + h / 2 * sa) / W) to ((w / 2 * sa + h / 2 * ca) / H)
    }

    /** Mete la marca a la zona que no se recorta (y la achica si giraste y ya no cabe, sin bajar de su tamaño normal). */
    fun acomodarMarca(ed: Edicion, lugar: LugarMarca, W: Int, H: Int): Edicion {
        val z = zona(W, H)
        var e = ed.copy(marcaEsc = ed.marcaEsc.coerceIn(1f, 3f))
        while (e.marcaEsc > 1f) {
            val (mw, mh) = mitadesMarca(e, lugar, W, H)
            if (mw * 2 <= z[2] - z[0] && mh * 2 <= z[3] - z[1]) break
            e = e.copy(marcaEsc = max(1f, e.marcaEsc * .97f))
        }
        val (mw, mh) = mitadesMarca(e, lugar, W, H)
        fun dentro(v: Float, a: Float, b: Float) = if (a <= b) v.coerceIn(a, b) else (a + b) / 2
        return e.copy(
            marcaX = dentro(e.marcaX ?: lugar.x, z[0] + mw, z[2] - mw),
            marcaY = dentro(e.marcaY ?: lugar.y, z[1] + mh, z[3] - mh),
        )
    }

    /** La marca, siempre hasta arriba: donde Jubi la acomodó o donde tú la dejaste (agrandada o girada). */
    fun marcaEncima(c: Canvas, edOriginal: Edicion, lugar: LugarMarca, W: Int, H: Int) {
        val ed = if (edOriginal.marcaX == null && edOriginal.marcaGiro == 0f && edOriginal.marcaEsc == 1f) edOriginal else acomodarMarca(edOriginal, lugar, W, H)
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
    fun cajaMarca(edOriginal: Edicion, lugar: LugarMarca, W: Int, H: Int): FloatArray {
        val ed = if (edOriginal.marcaX == null && edOriginal.marcaGiro == 0f && edOriginal.marcaEsc == 1f) edOriginal else acomodarMarca(edOriginal, lugar, W, H)
        val esc = lugar.esc * (W / 1080f) * ed.marcaEsc.coerceAtLeast(1f)
        return floatArrayOf(ed.marcaX ?: lugar.x, ed.marcaY ?: lugar.y, 760f * esc / W, 170f * esc / H)
    }

    /** Lo que agregaste tú: (en Libre) tu portada, la letra y el título; luego tus stickers y tu texto. */
    fun encima(c: Canvas, ed: Edicion, W: Int, H: Int, d: Datos? = null, libre: Boolean = false) {
        if (libre && d != null) libreEncima(c, ed, d, W, H)
        for (p in ed.pegados) {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = p.tam * W; setShadowLayer(p.tam * W * .08f, 0f, p.tam * W * .04f, Color.argb(120, 0, 0, 0)) }
            val fm = tp.fontMetrics
            c.save(); c.rotate(p.giro, p.x * W, p.y * H)
            c.drawText(p.emoji, p.x * W - tp.measureText(p.emoji) / 2, p.y * H - (fm.ascent + fm.descent) / 2, tp)
            c.restore()
        }
        if (ed.textoPropio.isNotBlank()) {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = ed.textoTam * W; color = ed.textoColor; aplicar(this, fuenteDe(ed.textoFuente))
                setShadowLayer(ed.textoTam * W * .12f, 0f, ed.textoTam * W * .05f, Color.argb(170, 0, 0, 0))
            }
            val ancho = (W * .86f).toInt()
            val lay = StaticLayout.Builder.obtain(ed.textoPropio, 0, ed.textoPropio.length, tp, ancho).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.02f).build()
            c.save(); c.rotate(ed.textoGiro, ed.textoX * W, ed.textoY * H)
            c.translate(ed.textoX * W - ancho / 2f, ed.textoY * H - lay.height / 2f); lay.draw(c); c.restore()
        }
    }

    private fun fuenteDe(i: Int): Fuente = when (i) {
        0 -> Fuente(titan ?: Typeface.DEFAULT_BOLD, 400, false)
        1 -> peso(outfit, 800)
        2 -> peso(outfit, 300, true)
        3 -> peso(manrope, 700)
        4 -> peso(outfit, 200)
        else -> Fuente(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD), 700, false)
    }

    /** Modo Libre: la portada, la letra y el título donde tú los pongas (con su tamaño y su giro). */
    private fun libreEncima(c: Canvas, ed: Edicion, d: Datos, W: Int, H: Int) {
        val k = W / 1080f
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val acento = ed.acento ?: paleta(d).vivo
        if (ed.conPortada && d.portada != null) {
            val lado = W * .42f * ed.portadaEsc
            val cx = ed.portadaX * W; val cy = ed.portadaY * H
            c.save(); c.rotate(ed.portadaGiro, cx, cy)
            val r = RectF(cx - lado / 2, cy - lado / 2, cx + lado / 2, cy + lado / 2)
            p.color = Color.argb(150, 0, 0, 0); p.maskFilter = BlurMaskFilter(28f * k, BlurMaskFilter.Blur.NORMAL)
            c.drawRoundRect(RectF(r.left + 8 * k, r.top + 18 * k, r.right + 8 * k, r.bottom + 18 * k), 28f * k, 28f * k, p); p.maskFilter = null
            c.save(); val ruta = Path().apply { addRoundRect(r, 28f * k * ed.portadaEsc, 28f * k * ed.portadaEsc, Path.Direction.CW) }; c.clipPath(ruta)
            portadaEn(c, d.portada, r); c.restore()
            c.restore()
        }
        // la letra: un bloque que se acomoda solo
        val lineas = lineasEstrofa(d)
        val ancho = W * .84f * ed.letraEsc
        val base = (if (lineas.size <= 1) 78f else if (lineas.size <= 4) 60f else 46f) * k * ed.texto * ed.letraEsc
        val f = fuenteDe(ed.fuenteLetra)
        val lays = lineas.mapIndexed { i, l ->
            val es = i == d.actual || lineas.size == 1
            val tp = texto(base * (if (es) 1.08f else 1f), if (es) ed.colorLetra else alfa(ed.colorLetra, .72f), f, if (es && ed.neon) acento else null, 22f * k)
            tp.setShadowLayer(if (es && ed.neon) 22f * k else 10f * k, 0f, if (es && ed.neon) 0f else 4f * k, if (es && ed.neon) acento else Color.argb(160, 0, 0, 0))
            StaticLayout.Builder.obtain(l, 0, l.length, tp, ancho.toInt().coerceAtLeast(20)).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.02f).setIncludePad(false).build()
        }
        val total = lays.sumOf { it.height } + (lays.size - 1) * 14f * k * ed.letraEsc
        c.save(); c.rotate(ed.letraGiro, ed.letraX * W, ed.letraY * H)
        var y = ed.letraY * H - total / 2
        for (l in lays) { c.save(); c.translate(ed.letraX * W - ancho / 2, y); l.draw(c); c.restore(); y += l.height + 14f * k * ed.letraEsc }
        c.restore()
        // el título y el artista
        c.save(); c.rotate(ed.tituloGiro, ed.tituloX * W, ed.tituloY * H)
        val e = ed.tituloEsc
        centrado(c, d.titulo, ed.tituloX * W, ed.tituloY * H, texto(54f * k * e, Color.WHITE, peso(outfit, 800)), W * .9f * e)
        if (d.artista.isNotBlank()) centrado(c, d.artista, ed.tituloX * W, ed.tituloY * H + 52f * k * e, texto(34f * k * e, acento, peso(manrope, 700)), W * .9f * e)
        c.restore()
    }

    /** Caja (centro y medio tamaño, en fracción) de cada elemento del modo Libre: para tocarlo. */
    fun cajaLibre(cual: Int, ed: Edicion, d: Datos, W: Int, H: Int): FloatArray = when (cual) {
        0 -> floatArrayOf(ed.letraX, ed.letraY, .42f * ed.letraEsc, (lineasEstrofa(d).size * .045f + .03f) * ed.letraEsc * W / H * 1.78f)
        1 -> floatArrayOf(ed.tituloX, ed.tituloY + .012f, .42f * ed.tituloEsc, .045f * ed.tituloEsc)
        else -> floatArrayOf(ed.portadaX, ed.portadaY, .21f * ed.portadaEsc, .21f * ed.portadaEsc * W / H)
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
            Diseno.LIBRE -> { fondo(c, d, ed, pal, W, H, .45f); marcaAqui(c, W / 2f, H.toFloat(), k * .75f) }       // lo demás lo acomodas tú (va encima)
            Diseno.NOTA -> nota(c, d, ed, pal, W, H, k, t)
            Diseno.CHAT -> chat(c, d, ed, pal, W, H, k, t)
            Diseno.RECIBO -> recibo(c, d, ed, pal, W, H, k, t)
            Diseno.PIZARRON -> pizarron(c, d, ed, pal, W, H, k, t)
            Diseno.PALENQUE -> palenque(c, d, ed, pal, W, H, k, t)
            Diseno.LADRILLO -> ladrillo(c, d, ed, pal, W, H, k, t, neon)
            Diseno.ATARDECER -> atardecer(c, d, ed, pal, W, H, k, t)
            Diseno.DISCO -> disco(c, d, ed, pal, W, H, k, t)
            Diseno.POSTAL -> postal(c, d, ed, pal, W, H, k, t)
            Diseno.KARAOKE -> pantallaKaraoke(c, d, ed, pal, W, H, k, t, neon)
            Diseno.CINE -> cine(c, d, ed, pal, W, H, k, t)
            Diseno.PERIODICO -> periodico(c, d, ed, pal, W, H, k, t)
            Diseno.NOCHE -> noche(c, d, ed, pal, W, H, k, t, neon)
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

    // ───────────────────────── el repertorio de fondos ─────────────────────────
    private fun fondoRepertorio(c: Canvas, i: Int, pal: Paleta, W: Int, H: Int) {
        val w = W.toFloat(); val h = H.toFloat(); val k = W / 1080f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        fun degradado(vararg cols: Int, x1: Float = 0f, y1: Float = h) { p.shader = LinearGradient(0f, 0f, x1, y1, cols, null, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w, h, p); p.shader = null }
        fun patron(s: String, tam: Float, paso: Float, alfaV: Float, giro: Float = 0f) {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = tam; alpha = (alfaV * 255).toInt() }
            var fila = 0; var y = -paso / 2
            while (y < h + paso) { var x = if (fila % 2 == 0) 0f else paso / 2
                while (x < w + paso) { c.save(); c.rotate(giro + (if ((fila + (x / paso).toInt()) % 2 == 0) 12f else -12f), x, y); c.drawText(s, x - tam / 2, y + tam / 3, tp); c.restore(); x += paso }
                y += paso * .8f; fila++ }
        }
        val r = Random(i * 31 + 7)
        when (i % fondosExtra.size) {
            0 -> { degradado(Color.rgb(46, 20, 90), Color.rgb(214, 64, 120), Color.rgb(255, 160, 80))
                luz(c, w / 2, h * .62f, w * .42f, Color.rgb(255, 214, 120), .95f) }
            1 -> { degradado(Color.rgb(255, 120, 90), Color.rgb(120, 40, 120), Color.rgb(20, 12, 40))
                p.color = Color.rgb(12, 6, 20)
                for (lado in listOf(-1, 1)) { val bx = if (lado < 0) w * .12f else w * .88f
                    p.strokeWidth = 26f * k; p.style = Paint.Style.STROKE; c.drawLine(bx, h, bx + lado * -60f * k, h * .45f, p); p.style = Paint.Style.FILL
                    for (j in 0 until 7) { val ang = (j / 6f - .5f) * 2.6f; val hoja = Path(); val tx = bx + lado * -60f * k; val ty = h * .45f
                        hoja.moveTo(tx, ty); hoja.quadTo(tx + cos(ang) * 200f * k, ty - 80f * k + sin(ang) * 60f * k, tx + cos(ang) * 330f * k, ty + 60f * k + abs(sin(ang)) * 90f * k)
                        hoja.quadTo(tx + cos(ang) * 180f * k, ty + 10f * k, tx, ty); c.drawPath(hoja, p) } }
                c.drawRect(0f, h * .9f, w, h, p) }
            2 -> { degradado(Color.rgb(32, 110, 90), Color.rgb(16, 50, 60)); patron("🥥", 90f * k, 200f * k, .55f) }
            3 -> { degradado(pal.oscuro, mezclar(pal.vivo, Color.BLACK, .4f)); patron("♪", 110f * k, 190f * k, .25f) ; patron("♫", 70f * k, 260f * k, .18f, 20f) }
            4 -> { degradado(Color.rgb(30, 14, 52), Color.rgb(70, 20, 90))
                val cols = intArrayOf(Color.rgb(255, 79, 163), Color.rgb(255, 226, 122), Color.rgb(77, 232, 176), Color.rgb(58, 215, 255), Color.rgb(166, 107, 255))
                repeat(260) { p.color = cols[it % cols.size]; val x = r.nextFloat() * w; val y = r.nextFloat() * h; c.save(); c.rotate(r.nextFloat() * 360f, x, y)
                    if (it % 3 == 0) c.drawCircle(x, y, 9f * k, p) else c.drawRect(x - 7f * k, y - 15f * k, x + 7f * k, y + 15f * k, p); c.restore() } }
            5 -> { degradado(Color.rgb(16, 10, 28), mezclar(pal.vivo, Color.BLACK, .6f))
                repeat(60) { luz(c, r.nextFloat() * w, r.nextFloat() * h, (30f + r.nextFloat() * 120f) * k, if (it % 2 == 0) pal.vivo else Color.rgb(255, 220, 160), .18f + r.nextFloat() * .3f) } }
            6 -> { degradado(Color.rgb(8, 6, 26), Color.rgb(36, 12, 60))
                luz(c, w * .3f, h * .35f, w * .8f, Color.rgb(140, 60, 220), .45f); luz(c, w * .75f, h * .6f, w * .7f, Color.rgb(40, 140, 255), .35f)
                p.color = Color.WHITE; repeat(400) { p.alpha = 60 + r.nextInt(195); c.drawCircle(r.nextFloat() * w, r.nextFloat() * h, r.nextFloat() * 2.4f * k, p) } }
            7 -> { degradado(Color.rgb(6, 8, 30), Color.rgb(20, 24, 70)); p.color = Color.WHITE
                repeat(320) { p.alpha = 80 + r.nextInt(175); val x = r.nextFloat() * w; val y = r.nextFloat() * h; val s = r.nextFloat() * 3f * k; c.drawCircle(x, y, s, p) }
                repeat(14) { val x = r.nextFloat() * w; val y = r.nextFloat() * h; luz(c, x, y, 26f * k, Color.WHITE, .8f) } }
            8 -> { degradado(Color.rgb(20, 4, 40), Color.rgb(90, 10, 110), Color.rgb(255, 60, 160))
                p.shader = LinearGradient(0f, h * .3f, 0f, h * .55f, intArrayOf(Color.rgb(255, 230, 90), Color.rgb(255, 60, 140)), null, Shader.TileMode.CLAMP)
                c.drawCircle(w / 2, h * .42f, w * .3f, p); p.shader = null; p.color = Color.rgb(20, 4, 40)
                for (j in 0 until 7) c.drawRect(0f, h * (.42f + .02f * j * j * .5f), w, h * (.42f + .02f * j * j * .5f) + (4f + j * 3f) * k, p)
                c.drawRect(0f, h * .58f, w, h, p); p.color = Color.rgb(255, 60, 200); p.strokeWidth = 3f * k
                for (j in 0..14) { val y = h * .58f + (j * j) * 4f * k; c.drawLine(0f, y, w, y, p) }
                for (j in -10..10) c.drawLine(w / 2 + j * 30f * k, h * .58f, w / 2 + j * 220f * k, h, p) }
            9 -> { degradado(Color.rgb(255, 196, 60), Color.rgb(255, 110, 50)); p.color = Color.argb(60, 255, 255, 255)
                for (j in 0 until 24 step 2) { val a0 = j * 15f; val ruta = Path(); ruta.moveTo(w / 2, h * .4f)
                    ruta.lineTo(w / 2 + cos(Math.toRadians(a0.toDouble())).toFloat() * h * 2, h * .4f + sin(Math.toRadians(a0.toDouble())).toFloat() * h * 2)
                    ruta.lineTo(w / 2 + cos(Math.toRadians((a0 + 15).toDouble())).toFloat() * h * 2, h * .4f + sin(Math.toRadians((a0 + 15).toDouble())).toFloat() * h * 2); ruta.close(); c.drawPath(ruta, p) } }
            10 -> { degradado(Color.rgb(20, 160, 200), Color.rgb(10, 60, 110), Color.rgb(5, 20, 50))
                p.style = Paint.Style.STROKE; p.strokeWidth = 5f * k
                for (j in 0 until 18) { p.color = Color.argb(30 + j * 3, 255, 255, 255); val ruta = Path(); val y0 = h * (.15f + j * .05f); ruta.moveTo(0f, y0)
                    var x = 0f; while (x <= w) { ruta.lineTo(x, y0 + sin(x / w * 6.28f * 2 + j) * 22f * k); x += 20f * k }; c.drawPath(ruta, p) }
                p.style = Paint.Style.FILL }
            11 -> { degradado(Color.rgb(40, 0, 0), Color.rgb(200, 40, 10), Color.rgb(255, 170, 30))
                repeat(40) { luz(c, r.nextFloat() * w, h * (.55f + r.nextFloat() * .5f), (60f + r.nextFloat() * 160f) * k, Color.rgb(255, 120 + r.nextInt(100), 20), .25f) } }
            12 -> { degradado(Color.rgb(255, 205, 225), Color.rgb(205, 190, 255), Color.rgb(170, 225, 255)); repeat(10) { luz(c, r.nextFloat() * w, r.nextFloat() * h, 260f * k, Color.WHITE, .35f) } }
            13 -> { degradado(Color.rgb(60, 40, 10), Color.rgb(200, 150, 60), Color.rgb(255, 230, 150), Color.rgb(150, 100, 30), x1 = w, y1 = h)
                p.color = Color.argb(40, 255, 255, 255); repeat(30) { c.drawCircle(r.nextFloat() * w, r.nextFloat() * h, r.nextFloat() * 6f * k, p) } }
            14 -> { degradado(Color.rgb(10, 50, 30), Color.rgb(30, 110, 60)); p.color = Color.argb(70, 0, 30, 10)
                repeat(40) { val x = r.nextFloat() * w; val y = r.nextFloat() * h; val ruta = Path(); ruta.moveTo(x, y); ruta.quadTo(x + 120f * k, y - 160f * k, x + 40f * k, y - 320f * k); ruta.quadTo(x - 30f * k, y - 150f * k, x, y); c.drawPath(ruta, p) } }
            15 -> { c.drawColor(mezclar(pal.vivo, Color.BLACK, .25f)); p.color = Color.argb(70, 255, 255, 255)
                var y = 0f; var fila = 0; while (y < h + 80f * k) { var x = if (fila % 2 == 0) 0f else 60f * k; while (x < w + 60f * k) { c.drawCircle(x, y, 22f * k, p); x += 120f * k }; y += 100f * k; fila++ } }
            16 -> { val cols = intArrayOf(Color.rgb(250, 210, 120), Color.rgb(240, 120, 60), Color.rgb(200, 60, 70), Color.rgb(90, 40, 80))
                val alto = h / 16; for (j in 0 until 16) { p.color = cols[j % 4]; c.drawRect(0f, j * alto, w, (j + 1) * alto, p) } }
            17 -> { val lado = 90f * k; var y = 0f; var f = 0; while (y < h) { var x = 0f; var col = f; while (x < w) { p.color = if (col % 2 == 0) Color.rgb(25, 18, 40) else mezclar(pal.vivo, Color.BLACK, .35f); c.drawRect(x, y, x + lado, y + lado, p); x += lado; col++ }; y += lado; f++ } }
            18 -> { degradado(mezclar(pal.vivo, Color.BLACK, .2f), Color.rgb(20, 12, 40)); p.style = Paint.Style.STROKE; p.strokeWidth = 14f * k
                for (j in 0 until 14) { p.color = Color.argb(40 + j * 6, 255, 255, 255); val ruta = Path(); val y0 = h * j / 13f; ruta.moveTo(0f, y0); var x = 0f
                    while (x <= w) { ruta.lineTo(x, y0 + sin(x / w * 9.4f + j * .7f) * 60f * k); x += 18f * k }; c.drawPath(ruta, p) }; p.style = Paint.Style.FILL }
            19 -> { degradado(Color.rgb(255, 90, 140), Color.rgb(140, 20, 70)); patron("♥", 70f * k, 160f * k, .3f) }
            20 -> { degradado(Color.rgb(16, 8, 30), Color.rgb(40, 16, 70)); val cx = w / 2; val cy = h * .3f; val rr = w * .26f
                for (fy in -8..8) for (fx in -8..8) { val dx = fx / 8f; val dy = fy / 8f; if (dx * dx + dy * dy > 1f) continue
                    p.color = Color.rgb(140 + r.nextInt(115), 140 + r.nextInt(115), 160 + r.nextInt(95)); c.drawRect(cx + dx * rr - 13f * k, cy + dy * rr - 13f * k, cx + dx * rr + 13f * k, cy + dy * rr + 13f * k, p) }
                repeat(30) { luz(c, r.nextFloat() * w, r.nextFloat() * h, 40f * k, if (it % 2 == 0) Color.rgb(255, 80, 200) else Color.rgb(80, 220, 255), .5f) } }
            21 -> ladrillos(c, W, H, k)
            22 -> { c.drawColor(Color.rgb(10, 6, 16))
                for (j in 0 until 5) { val x0 = w * (.1f + .2f * j); val col = if (j % 2 == 0) pal.vivo else Color.rgb(58, 215, 255)
                    p.shader = LinearGradient(x0, 0f, x0 + (j - 2) * 140f * k, h, alfa(col, .45f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    val cam = Path(); cam.moveTo(x0 - 8f * k, 0f); cam.lineTo(x0 + 8f * k, 0f); cam.lineTo(x0 + (j - 2) * 140f * k + 200f * k, h); cam.lineTo(x0 + (j - 2) * 140f * k - 200f * k, h); cam.close(); c.drawPath(cam, p) }
                p.shader = null }
            else -> { degradado(Color.rgb(255, 150, 60), Color.rgb(255, 80, 120), Color.rgb(120, 40, 160)); patron("🍹", 80f * k, 220f * k, .35f) }
        }
    }

    private fun ladrillos(c: Canvas, W: Int, H: Int, k: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG); c.drawColor(Color.rgb(40, 18, 16))
        val bw = 150f * k; val bh = 62f * k; val r = Random(3); var y = 0f; var f = 0
        while (y < H) { var x = if (f % 2 == 0) 0f else -bw / 2
            while (x < W) { p.color = Color.rgb(90 + r.nextInt(40), 36 + r.nextInt(20), 30 + r.nextInt(14)); c.drawRect(x + 4f * k, y + 4f * k, x + bw - 4f * k, y + bh - 4f * k, p); x += bw }
            y += bh; f++ }
        c.drawColor(Color.argb(110, 0, 0, 0))
    }

    // ───────────────────────── bloque de letra (sirve para 1 o 12 líneas) ─────────────────────────
    /**
     * Pinta las líneas dentro de [caja], achicando la letra hasta que quepan todas.
     * [color] para las normales, [colorYa] para la que sonaba. Devuelve dónde terminó (y).
     */
    private fun bloque(c: Canvas, d: Datos, caja: RectF, tam0: Float, color: Int, colorYa: Int, f: Fuente, fYa: Fuente = f,
                       alin: Layout.Alignment = Layout.Alignment.ALIGN_CENTER, brillo: Int? = null, inter: Float = 14f,
                       fondoYa: ((RectF) -> Unit)? = null): Float {
        val lineas = lineasEstrofa(d)
        val actual = if (lineas.size == 1) 0 else d.actual
        var tam = tam0 * (if (lineas.size == 1) 1.35f else if (lineas.size <= 3) 1.1f else 1f)
        fun armar(t: Float) = lineas.mapIndexed { i, l ->
            val es = i == actual
            val tp = texto(t * (if (es && lineas.size > 1) 1.06f else 1f), if (es) colorYa else color, if (es) fYa else f, if (es) brillo else null, t * .4f)
            StaticLayout.Builder.obtain(l, 0, l.length, tp, caja.width().toInt().coerceAtLeast(20)).setAlignment(alin).setLineSpacing(0f, 1.02f).setIncludePad(false).build()
        }
        var lays = armar(tam)
        while (tam > tam0 * .35f && lays.sumOf { it.height } + inter * (lays.size - 1) > caja.height()) { tam *= .92f; lays = armar(tam) }
        val total = lays.sumOf { it.height } + inter * (lays.size - 1)
        // un poco arriba (no al centro): así abajo queda un hueco limpio para la marca, dentro de la zona segura
        var y = caja.top + max(0f, (caja.height() - total) * .22f)
        lays.forEachIndexed { i, l ->
            if (i == actual && fondoYa != null) fondoYa(RectF(caja.left - 14f, y - 8f, caja.right + 14f, y + l.height + 8f))
            c.save(); c.translate(caja.left, y); l.draw(c); c.restore()
            y += l.height + inter
        }
        return y
    }

    private fun sombraCaja(c: Canvas, r: RectF, k: Float, radio: Float = 24f) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.color = Color.argb(150, 0, 0, 0); p.maskFilter = BlurMaskFilter(34f * k, BlurMaskFilter.Blur.NORMAL)
        c.drawRoundRect(RectF(r.left + 8f * k, r.top + 22f * k, r.right + 8f * k, r.bottom + 22f * k), radio * k, radio * k, p)
    }

    // N1. NOTA DEL CELULAR
    private fun nota(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, t: Float) {
        fondo(c, d, ed, pal, W, H, .5f)
        val r = RectF(W * .07f, H * .17f, W * .93f, H * .78f); sombraCaja(c, r, k, 40f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.color = Color.rgb(255, 248, 214); c.drawRoundRect(r, 40f * k, 40f * k, p)
        c.drawText("‹ Mis canciones", r.left + 40f * k, r.top + 80f * k, texto(34f * k, Color.rgb(214, 160, 20), peso(manrope, 700)))
        c.drawText("${d.titulo}".take(28), r.left + 40f * k, r.top + 170f * k, texto(56f * k * t, Color.rgb(30, 24, 20), peso(outfit, 800)))
        c.drawText(d.artista.take(36), r.left + 40f * k, r.top + 220f * k, texto(30f * k, Color.rgb(140, 120, 90), peso(manrope, 600)))
        marcaAqui(c, W / 2f, r.bottom - 190f * k, k * .75f)
        bloque(c, d, RectF(r.left + 40f * k, r.top + 270f * k, r.right - 40f * k, r.bottom - 220f * k), 44f * k * t, Color.rgb(70, 60, 50), Color.rgb(20, 16, 12),
            peso(outfit, 500), peso(outfit, 800), Layout.Alignment.ALIGN_NORMAL, fondoYa = { rr -> p.color = Color.argb(120, 255, 214, 80); c.drawRoundRect(rr, 10f * k, 10f * k, p) })
    }

    // N2. CHAT: cada línea es un mensaje
    private fun chat(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, t: Float) {
        fondo(c, d, ed, pal, W, H, .72f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val cab = RectF(0f, H * .16f, W.toFloat(), H * .16f + 130f * k); p.color = Color.argb(200, 20, 16, 30); c.drawRect(cab, p)
        val av = RectF(40f * k, cab.top + 20f * k, 130f * k, cab.top + 110f * k)
        if (d.portada != null) { c.save(); c.clipPath(Path().apply { addOval(av, Path.Direction.CW) }); portadaEn(c, d.portada, av); c.restore() } else { p.color = pal.vivo; c.drawOval(av, p) }
        c.drawText(d.artista.ifBlank { d.titulo }.take(26), 160f * k, cab.top + 62f * k, texto(40f * k, Color.WHITE, peso(outfit, 700)))
        c.drawText("cantando ahorita…", 160f * k, cab.top + 104f * k, texto(28f * k, alfa(pal.vivo, .95f), peso(manrope, 600)))
        val lineas = lineasEstrofa(d)
        var y = cab.bottom + 40f * k
        val tam = (if (lineas.size <= 3) 46f else if (lineas.size <= 6) 38f else 30f) * k * t
        lineas.forEachIndexed { i, l ->
            val mio = i % 2 == 1
            val tp = texto(tam, if (mio) Color.rgb(20, 16, 24) else Color.WHITE, peso(outfit, if (i == d.actual) 800 else 500))
            val ancho = (W * .62f).toInt()
            val lay = StaticLayout.Builder.obtain(l, 0, l.length, tp, ancho).setIncludePad(false).build()
            val wReal = (0 until lay.lineCount).maxOf { lay.getLineWidth(it) } + 60f * k
            val x = if (mio) W - 50f * k - wReal else 50f * k
            if (y + lay.height + 50f * k > H * .66f) return@forEachIndexed
            val b = RectF(x, y, x + wReal, y + lay.height + 44f * k)
            p.color = if (mio) mezclar(pal.vivo, Color.WHITE, .25f) else Color.argb(235, 52, 46, 66); c.drawRoundRect(b, 34f * k, 34f * k, p)
            c.save(); c.translate(x + 30f * k, y + 22f * k); lay.draw(c); c.restore()
            if (mio) c.drawText("✓✓", b.right - 60f * k, b.bottom + 30f * k, texto(24f * k, Color.rgb(90, 200, 255), peso(manrope, 700)))
            y = b.bottom + 38f * k
        }
        marcaAqui(c, W / 2f, H.toFloat(), k * .75f)   // abajo, dentro de la zona segura
    }

    // N3. TICKET DE LA PEDA
    private fun recibo(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, t: Float) {
        fondo(c, d, ed, pal, W, H, .55f)
        val r = RectF(W * .12f, H * .16f, W * .88f, H * .8f); sombraCaja(c, r, k, 6f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.color = Color.rgb(250, 248, 242)
        val ruta = Path(); ruta.moveTo(r.left, r.top); ruta.lineTo(r.right, r.top); ruta.lineTo(r.right, r.bottom)
        var x = r.right; var abajo = true; while (x > r.left) { x -= 22f * k; ruta.lineTo(max(x, r.left), if (abajo) r.bottom + 18f * k else r.bottom); abajo = !abajo }
        ruta.close(); c.drawPath(ruta, p)
        val tinta = Color.rgb(40, 36, 40)
        val mono = Fuente(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD), 700, false)
        val monoN = Fuente(Typeface.MONOSPACE, 400, false)
        centrado(c, "COCOTEANDO ATM", W / 2f, r.top + 80f * k, texto(44f * k, tinta, mono))
        centrado(c, "TICKET DE LA PEDA", W / 2f, r.top + 128f * k, texto(28f * k, tinta, monoN))
        val f = java.text.SimpleDateFormat("dd/MM/yyyy  HH:mm", java.util.Locale("es", "MX")).format(java.util.Date())
        centrado(c, f, W / 2f, r.top + 170f * k, texto(26f * k, tinta, monoN))
        p.color = tinta; p.strokeWidth = 2f * k; p.pathEffect = android.graphics.DashPathEffect(floatArrayOf(10f * k, 8f * k), 0f)
        c.drawLine(r.left + 40f * k, r.top + 200f * k, r.right - 40f * k, r.top + 200f * k, p)
        centrado(c, d.titulo.uppercase().take(26), W / 2f, r.top + 255f * k, texto(36f * k * t, tinta, mono), r.width() - 80f * k)
        marcaAqui(c, W / 2f, r.bottom - 445f * k, k * .72f)
        val fin = bloque(c, d, RectF(r.left + 50f * k, r.top + 290f * k, r.right - 50f * k, r.bottom - 460f * k), 34f * k * t, Color.rgb(90, 84, 90), tinta, monoN, mono, Layout.Alignment.ALIGN_NORMAL, inter = 12f * k)
        c.drawLine(r.left + 40f * k, r.bottom - 270f * k, r.right - 40f * k, r.bottom - 270f * k, p); p.pathEffect = null
        c.drawText("TOTAL", r.left + 50f * k, r.bottom - 210f * k, texto(36f * k, tinta, mono))
        val tot = "💯 PURO SENTIMIENTO"; c.drawText(tot, r.right - 50f * k - texto(30f * k, tinta, mono).measureText(tot), r.bottom - 210f * k, texto(30f * k, tinta, mono))
        val rb = Random(d.titulo.hashCode()); var bx = r.left + 80f * k
        while (bx < r.right - 80f * k) { val bwid = (2 + rb.nextInt(6)) * k * 1.6f; c.drawRect(bx, r.bottom - 160f * k, bx + bwid, r.bottom - 60f * k, Paint().apply { color = tinta }); bx += bwid + (2 + rb.nextInt(5)) * k * 1.6f }
        @Suppress("UNUSED_VARIABLE") val u = fin
    }

    // N4. PIZARRÓN DE CANTINA
    private fun pizarron(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, t: Float) {
        fondo(c, d, ed, pal, W, H, .6f)
        val marco = RectF(W * .06f, H * .17f, W * .94f, H * .79f); sombraCaja(c, marco, k, 12f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.shader = LinearGradient(marco.left, 0f, marco.right, 0f, intArrayOf(Color.rgb(120, 70, 30), Color.rgb(160, 100, 50), Color.rgb(110, 60, 25)), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(marco, 16f * k, 16f * k, p); p.shader = null
        val tabla = RectF(marco.left + 34f * k, marco.top + 34f * k, marco.right - 34f * k, marco.bottom - 34f * k)
        p.color = Color.rgb(32, 52, 40); c.drawRect(tabla, p)
        val rr = Random(9); p.color = Color.argb(18, 255, 255, 255); repeat(900) { c.drawCircle(tabla.left + rr.nextFloat() * tabla.width(), tabla.top + rr.nextFloat() * tabla.height(), rr.nextFloat() * 3f * k, p) }
        val tiza = Color.rgb(240, 236, 220); val tizaAm = Color.rgb(255, 222, 120)
        centrado(c, "♪ ${d.titulo} ♪", W / 2f, tabla.top + 100f * k, texto(52f * k * t, tizaAm, peso(outfit, 600)), tabla.width() - 60f * k)
        centrado(c, d.artista, W / 2f, tabla.top + 150f * k, texto(32f * k, alfa(tiza, .8f), peso(outfit, 300, true)), tabla.width() - 60f * k)
        bloque(c, d, RectF(tabla.left + 50f * k, tabla.top + 190f * k, tabla.right - 50f * k, tabla.bottom - 210f * k), 48f * k * t, alfa(tiza, .78f), tiza, peso(outfit, 400), peso(outfit, 700))
        marcaAqui(c, W / 2f, tabla.bottom - 185f * k, k * .75f)
    }

    // N5. CARTEL DE PALENQUE
    private fun palenque(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, t: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, H.toFloat(), intArrayOf(Color.rgb(255, 214, 60), Color.rgb(255, 120, 40), Color.rgb(200, 30, 60)), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), p); p.shader = null
        if (ed.fondo != Fondo.PORTADA) fondo(c, d, ed, pal, W, H, .2f)
        // focos alrededor
        p.color = Color.rgb(255, 250, 200); val m = 40f * k
        var x = m; while (x < W - m) { luz(c, x, m, 26f * k, Color.WHITE, .9f); luz(c, x, H - m, 26f * k, Color.WHITE, .9f); x += 70f * k }
        var y = m; while (y < H - m) { luz(c, m, y, 26f * k, Color.WHITE, .9f); luz(c, W - m, y, 26f * k, Color.WHITE, .9f); y += 70f * k }
        centrado(c, "★ ¡HOY! ★", W / 2f, H * .22f, texto(64f * k, Color.rgb(60, 10, 30), titan ?: Typeface.DEFAULT_BOLD))
        val tit = texto(110f * k * t, Color.WHITE, titan ?: Typeface.DEFAULT_BOLD); tit.setShadowLayer(0.1f, 8f * k, 10f * k, Color.rgb(60, 10, 30))
        val hT = parrafo(c, d.titulo.uppercase(), W * .08f, H * .25f, W * .84f, tit, 2)
        centrado(c, d.artista.uppercase(), W / 2f, H * .25f + hT + 70f * k, texto(46f * k, Color.rgb(60, 10, 30), peso(outfit, 800)), W * .84f)
        val banda = RectF(W * .06f, H * .25f + hT + 110f * k, W * .94f, H * .78f)
        p.color = Color.argb(235, 255, 250, 235); c.drawRoundRect(banda, 20f * k, 20f * k, p)
        bloque(c, d, RectF(banda.left + 40f * k, banda.top + 30f * k, banda.right - 40f * k, banda.bottom - 200f * k), 46f * k * t, Color.rgb(90, 40, 50), Color.rgb(200, 30, 60), peso(outfit, 600), peso(outfit, 900))
        marcaAqui(c, W / 2f, banda.bottom - 175f * k, k * .75f)   // su lugar: abajo de la banda (dentro de la zona segura)
    }

    // N6. NEÓN EN LA PARED
    private fun ladrillo(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, t: Float, neon: Boolean) {
        if (ed.fondo == Fondo.PORTADA) ladrillos(c, W, H, k) else fondo(c, d, ed, pal, W, H, .5f)
        val rosa = Color.rgb(255, 79, 200); val cian = Color.rgb(80, 230, 255)
        val tt = texto(62f * k * t, Color.rgb(255, 235, 250), peso(outfit, 600), rosa, 34f * k)
        centrado(c, d.titulo, W / 2f, H * .24f, tt, W * .86f)
        val lineas = lineasEstrofa(d)
        val caja = RectF(W * .08f, H * .28f, W * .92f, H * .62f)
        var tam = (if (lineas.size == 1) 86f else if (lineas.size <= 4) 62f else 46f) * k * t
        fun alto(tm: Float) = lineas.sumOf { StaticLayout.Builder.obtain(it, 0, it.length, texto(tm, Color.WHITE, peso(outfit, 600)), caja.width().toInt()).build().height.toInt() } + (lineas.size - 1) * 30f * k
        while (alto(tam) > caja.height() && tam > 20f * k) tam *= .92f
        var y = caja.top + max(0f, (caja.height() - alto(tam)) / 2)
        lineas.forEachIndexed { i, l ->
            val col = if (i % 2 == 0) rosa else cian
            val es = i == d.actual || lineas.size == 1
            val tp = texto(tam, if (es) Color.WHITE else mezclar(col, Color.WHITE, .5f), peso(outfit, if (es) 800 else 600), if (neon || es) col else null, (if (es) 40f else 24f) * k)
            y += parrafo(c, l, caja.left, y, caja.width(), tp, 3) + 30f * k
        }
        centrado(c, d.artista, W / 2f, H * .66f, texto(36f * k, cian, peso(outfit, 600), cian, 20f * k), W * .86f)
        marcaAqui(c, W / 2f, H.toFloat(), k * .75f)   // abajo, dentro de la zona segura
    }

    // N7. ATARDECER
    private fun atardecer(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, t: Float) {
        if (ed.fondo == Fondo.PORTADA) fondoRepertorio(c, 1, pal, W, H) else fondo(c, d, ed, pal, W, H, .4f)
        luz(c, W / 2f, H * .5f, W * .35f, Color.rgb(255, 210, 120), .7f)
        bloque(c, d, RectF(W * .1f, H * .19f, W * .9f, H * .6f), 54f * k * t, alfa(Color.WHITE, .85f), Color.WHITE, peso(outfit, 600), peso(outfit, 900))
        tituloArtista(c, d, W / 2f, H * .66f, W * .86f, k, t, Color.WHITE, Color.rgb(255, 214, 150))
        marcaAqui(c, W / 2f, H.toFloat(), k * .75f)   // abajo, dentro de la zona segura
    }

    // N8. LADO A DEL DISCO: tus líneas como la lista de canciones de un disco
    private fun disco(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, t: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        if (ed.fondo == Fondo.PORTADA) c.drawColor(Color.rgb(236, 226, 205)) else fondo(c, d, ed, pal, W, H, .3f)
        val r = RectF(W * .07f, H * .17f, W * .93f, H * .79f)
        p.color = Color.rgb(244, 236, 218); c.drawRect(r, p); p.style = Paint.Style.STROKE; p.strokeWidth = 4f * k; p.color = Color.rgb(60, 40, 30); c.drawRect(r, p); p.style = Paint.Style.FILL
        // el disco asomándose
        p.color = Color.rgb(20, 18, 20); c.drawCircle(r.right - 40f * k, r.top + 190f * k, 150f * k, p)
        p.color = pal.vivo; c.drawCircle(r.right - 40f * k, r.top + 190f * k, 50f * k, p)
        c.drawText("LADO A", r.left + 50f * k, r.top + 90f * k, texto(36f * k, Color.rgb(180, 60, 40), peso(outfit, 900)))
        c.drawText(d.titulo.uppercase().take(20), r.left + 50f * k, r.top + 160f * k, texto(56f * k * t, Color.rgb(40, 28, 24), titan ?: Typeface.DEFAULT_BOLD))
        c.drawText(d.artista.take(30), r.left + 50f * k, r.top + 210f * k, texto(32f * k, Color.rgb(110, 80, 60), peso(manrope, 700)))
        val lineas = lineasEstrofa(d)
        var y = r.top + 300f * k
        val tam = (if (lineas.size <= 4) 40f else if (lineas.size <= 8) 32f else 26f) * k * t
        lineas.forEachIndexed { i, l ->
            if (y > r.bottom - 240f * k) return@forEachIndexed
            val es = i == d.actual
            val seg = (d.posMs / 1000 + (i - d.actual) * 4).coerceAtLeast(0)
            val col = if (es) Color.rgb(180, 60, 40) else Color.rgb(50, 36, 30)
            c.drawText("${i + 1}.", r.left + 50f * k, y + tam, texto(tam, col, peso(outfit, 800)))
            val tp = texto(tam, col, peso(outfit, if (es) 800 else 500))
            val hh = parrafo(c, l, r.left + 120f * k, y, r.width() - 300f * k, tp, 2, Layout.Alignment.ALIGN_NORMAL)
            c.drawText("%d:%02d".format(seg / 60, seg % 60), r.right - 150f * k, y + tam, texto(tam * .85f, alfa(col, .7f), peso(manrope, 600)))
            y += hh + 22f * k
        }
        marcaAqui(c, W / 2f, r.bottom - 200f * k, k * .72f)
    }

    // N9. POSTAL
    private fun postal(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, t: Float) {
        fondo(c, d, ed, pal, W, H, .5f)
        c.save(); c.rotate(-3f, W / 2f, H / 2f)
        val r = RectF(W * .07f, H * .17f, W * .93f, H * .67f); sombraCaja(c, r, k, 10f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.color = Color.rgb(252, 248, 238); c.drawRoundRect(r, 10f * k, 10f * k, p)
        val foto = RectF(r.left + 30f * k, r.top + 30f * k, r.right - 30f * k, r.top + r.height() * .42f)
        if (d.portada != null) portadaEn(c, d.portada, foto) else { p.color = pal.vivo; c.drawRect(foto, p) }
        c.drawText("Saludos desde la fiesta 🌴", foto.left + 20f * k, foto.bottom - 26f * k, texto(44f * k, Color.WHITE, titan ?: Typeface.DEFAULT_BOLD).apply { setShadowLayer(8f * k, 0f, 4f * k, Color.BLACK) })
        // estampilla
        val st = RectF(r.right - 170f * k, foto.bottom + 30f * k, r.right - 40f * k, foto.bottom + 190f * k)
        p.color = pal.vivo; c.drawRect(st, p); c.drawText("🥥", st.left + 28f * k, st.top + 105f * k, texto(70f * k, Color.WHITE, peso(outfit, 400)))
        bloque(c, d, RectF(r.left + 40f * k, foto.bottom + 40f * k, r.right - 200f * k, r.bottom - 120f * k), 42f * k * t, Color.rgb(60, 50, 70), Color.rgb(30, 20, 50), peso(outfit, 300, true), peso(outfit, 700, true), Layout.Alignment.ALIGN_NORMAL)
        c.drawText("— ${d.titulo}, ${d.artista}".take(40), r.left + 40f * k, r.bottom - 50f * k, texto(28f * k, Color.rgb(120, 100, 110), peso(manrope, 600)))
        c.restore()
        marcaAqui(c, W / 2f, H.toFloat(), k * .75f)   // abajo, dentro de la zona segura
    }

    // N10. PANTALLA DE KARAOKE
    private fun pantallaKaraoke(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, t: Float, neon: Boolean) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        if (ed.fondo == Fondo.PORTADA) { p.shader = LinearGradient(0f, 0f, 0f, H.toFloat(), intArrayOf(Color.rgb(10, 20, 90), Color.rgb(40, 10, 110), Color.rgb(5, 5, 40)), null, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), p); p.shader = null }
        else fondo(c, d, ed, pal, W, H, .55f)
        val rr = Random(4); repeat(50) { luz(c, rr.nextFloat() * W, rr.nextFloat() * H, (10f + rr.nextFloat() * 40f) * k, Color.WHITE, .5f) }
        centrado(c, "🎤 ${d.titulo}", W / 2f, H * .22f, texto(50f * k * t, Color.rgb(255, 230, 120), peso(outfit, 800)), W * .86f)
        val lineas = lineasEstrofa(d)
        val actual = if (lineas.size == 1) 0 else d.actual
        val caja = RectF(W * .07f, H * .27f, W * .93f, H * .62f)
        var tam = (if (lineas.size == 1) 84f else if (lineas.size <= 4) 60f else 44f) * k * t
        fun lay(i: Int, tm: Float, col: Int) = StaticLayout.Builder.obtain(lineas[i], 0, lineas[i].length, texto(tm, col, peso(outfit, 800), Color.BLACK, 6f * k).apply { setShadowLayer(6f * k, 0f, 4f * k, Color.BLACK) }, caja.width().toInt()).setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false).build()
        while (lineas.indices.sumOf { lay(it, tam, Color.WHITE).height } + 26f * k * lineas.size > caja.height() && tam > 20f * k) tam *= .92f
        var y = caja.top + max(0f, (caja.height() - lineas.indices.sumOf { lay(it, tam, Color.WHITE).height } - 26f * k * lineas.size) / 2)
        lineas.indices.forEach { i ->
            val blanco = lay(i, tam, Color.WHITE)
            c.save(); c.translate(caja.left, y); blanco.draw(c); c.restore()
            if (i == actual) {
                // el relleno de color de karaoke, hasta la mitad de la línea
                val lleno = lay(i, tam, if (neon) pal.vivo else Color.rgb(80, 200, 255))
                c.save(); c.clipRect(caja.left, y, caja.left + caja.width() * .58f, y + lleno.height); c.translate(caja.left, y); lleno.draw(c); c.restore()
            } else if (i < actual) { val ya = lay(i, tam, alfa(Color.rgb(80, 200, 255), .9f)); c.save(); c.translate(caja.left, y); ya.draw(c); c.restore() }
            y += blanco.height + 26f * k
        }
        val barra = RectF(W * .1f, H * .66f, W * .9f, H * .66f + 14f * k); p.color = Color.argb(90, 255, 255, 255); c.drawRoundRect(barra, 7f * k, 7f * k, p)
        p.color = Color.rgb(255, 230, 120); c.drawRoundRect(RectF(barra.left, barra.top, barra.left + barra.width() * d.avance, barra.bottom), 7f * k, 7f * k, p)
        c.drawText("♪ 98 pts", barra.right - 170f * k, barra.top - 18f * k, texto(32f * k, Color.rgb(255, 230, 120), peso(outfit, 800)))
        marcaAqui(c, W / 2f, H.toFloat(), k * .75f)   // abajo, dentro de la zona segura
    }

    // N11. PELÍCULA: tus líneas como subtítulos
    private fun cine(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, t: Float) {
        fondo(c, d, ed, pal, W, H, .35f)
        val p = Paint(); p.color = Color.BLACK
        c.drawRect(0f, 0f, W.toFloat(), H * .2f, p); c.drawRect(0f, H * .8f, W.toFloat(), H.toFloat(), p)
        centrado(c, "UNA CANCIÓN DE", W / 2f, H * .26f, texto(28f * k, alfa(Color.WHITE, .8f), peso(manrope, 600)))
        centrado(c, d.artista.uppercase().ifBlank { "COCOTEANDO" }, W / 2f, H * .31f, texto(54f * k, Color.WHITE, peso(outfit, 300)), W * .86f)
        centrado(c, "« ${d.titulo} »", W / 2f, H * .36f, texto(40f * k * t, Color.rgb(255, 225, 140), peso(outfit, 700, true)), W * .86f)
        marcaAqui(c, W / 2f, H.toFloat(), k * .72f)
        bloque(c, d, RectF(W * .08f, H * .44f, W * .92f, H * .68f), 44f * k * t, alfa(Color.rgb(255, 240, 160), .8f), Color.rgb(255, 240, 160), peso(manrope, 600), peso(manrope, 800)).also { }
    }

    // N12. PERIÓDICO
    private fun periodico(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, t: Float) {
        fondo(c, d, ed, pal, W, H, .55f)
        val r = RectF(W * .07f, H * .17f, W * .93f, H * .79f); sombraCaja(c, r, k, 4f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.color = Color.rgb(238, 232, 218); c.drawRect(r, p)
        val tinta = Color.rgb(30, 28, 26)
        val serif = Fuente(Typeface.create(Typeface.SERIF, Typeface.BOLD), 700, false); val serifN = Fuente(Typeface.SERIF, 400, false)
        centrado(c, "EL COCOTERO", W / 2f, r.top + 100f * k, texto(78f * k, tinta, serif))
        p.color = tinta; c.drawRect(r.left + 40f * k, r.top + 125f * k, r.right - 40f * k, r.top + 129f * k, p)
        c.drawText("EDICIÓN DE LA FIESTA", r.left + 40f * k, r.top + 165f * k, texto(24f * k, tinta, serifN))
        val tit = texto(70f * k * t, tinta, serif); val hT = parrafo(c, d.titulo.uppercase(), r.left + 40f * k, r.top + 190f * k, r.width() - 80f * k, tit, 2, Layout.Alignment.ALIGN_NORMAL)
        c.drawText("Por ${d.artista}".take(40), r.left + 40f * k, r.top + 230f * k + hT, texto(30f * k, tinta, Fuente(Typeface.create(Typeface.SERIF, Typeface.ITALIC), 400, false)))
        val foto = RectF(r.left + 40f * k, r.top + 270f * k + hT, r.left + r.width() * .45f, r.top + 270f * k + hT + r.width() * .4f)
        if (d.portada != null) { val gris = Paint(Paint.FILTER_BITMAP_FLAG); gris.colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) }); portadaEn(c, d.portada, foto, gris) }
        marcaAqui(c, W / 2f, r.bottom - 190f * k, k * .72f)
        bloque(c, d, RectF(foto.right + 30f * k, foto.top, r.right - 40f * k, r.bottom - 220f * k), 36f * k * t, Color.rgb(70, 66, 62), tinta, serifN, serif, Layout.Alignment.ALIGN_NORMAL, inter = 10f * k)
    }

    // N13. NOCHE ESTRELLADA
    private fun noche(c: Canvas, d: Datos, ed: Edicion, pal: Paleta, W: Int, H: Int, k: Float, t: Float, neon: Boolean) {
        if (ed.fondo == Fondo.PORTADA) fondoRepertorio(c, 7, pal, W, H) else fondo(c, d, ed, pal, W, H, .5f)
        luz(c, W * .78f, H * .2f, 120f * k, Color.rgb(255, 250, 220), .9f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.color = Color.rgb(255, 250, 225); c.drawCircle(W * .78f, H * .2f, 56f * k, p)
        bloque(c, d, RectF(W * .1f, H * .28f, W * .9f, H * .58f), 52f * k * t, alfa(Color.WHITE, .7f), Color.WHITE, peso(outfit, 300), peso(outfit, 700), brillo = if (neon) Color.rgb(160, 200, 255) else null)
        tituloArtista(c, d, W / 2f, H * .64f, W * .86f, k, t, Color.WHITE, Color.rgb(170, 200, 255))
        marcaAqui(c, W / 2f, H.toFloat(), k * .75f)   // abajo, dentro de la zona segura
    }
}

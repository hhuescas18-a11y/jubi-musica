@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.vidayretiroconh.jubimusica.ui.compartir

import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.data.Letra
import com.vidayretiroconh.jubimusica.data.SeparadorVoz
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonOro
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.components.sinMarca
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.sqrt

/** Lo pesado (portada en buena calidad y la onda real del sonido) se carga una vez por canción. */
object CargaCompartir {
    private var idPortada: String? = null; private var portada: Bitmap? = null
    private val ondas = HashMap<String, FloatArray>()

    fun portada(ctx: Context, c: Cancion): Bitmap? {
        val uri = c.portadaUri ?: return null
        if (idPortada == uri) return portada
        val b = runCatching {
            val u = Uri.parse(sinMarca(uri))
            val op = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, op) }
            var muestra = 1
            while (maxOf(op.outWidth, op.outHeight) / (muestra * 2) >= 1200) muestra *= 2
            ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestra }) }
        }.getOrNull()
        idPortada = uri; portada = b
        return b
    }

    /** La huella del sonido: volumen real en 160 pedacitos de la canción. */
    fun onda(ctx: Context, c: Cancion): FloatArray {
        ondas[c.id]?.let { return it }
        val pcm = runCatching { SeparadorVoz.decodificar(ctx, Uri.parse(c.mediaUri)) {} }.getOrNull() ?: return FloatArray(0)
        val n = 160
        val r = FloatArray(n)
        val porParte = (pcm.size / n).coerceAtLeast(1)
        for (i in 0 until n) {
            var s = 0.0; val a = i * porParte; val b = minOf(pcm.size, a + porParte)
            var j = a; while (j < b) { val x = pcm[j] / 32768.0; s += x * x; j += 4 }
            r[i] = sqrt(s / ((b - a) / 4).coerceAtLeast(1)).toFloat()
        }
        if (ondas.size > 6) ondas.clear()
        ondas[c.id] = r
        return r
    }
}

private enum class Formato(val nombre: String, val w: Int, val h: Int) { HISTORIA("Historia", 1080, 1920), PUBLICACION("Publicación", 1080, 1350) }

/** Lo que se toca dentro de la imagen para moverlo, agrandarlo o girarlo con los dedos. */
private sealed class Tocado {
    data class Sticker(val i: Int) : Tocado(); object Texto : Tocado(); object Marca : Tocado()
    object Letra : Tocado(); object Titulo : Tocado(); object PortadaL : Tocado()
}

/** Las secciones de herramientas del editor (como en las apps de diseño). */
private enum class Seccion(val nombre: String) { DISENOS("🎨 Diseños"), FONDOS("🖼️ Fondos"), LETRA("🔤 Letra"), STICKERS("😍 Stickers"), TEXTO("✍️ Texto"), LIBRE("✏️ Libre"), MARCA("🥥 Marca") }

/** Imanes del giro: 0°, 45°, 90°… (a 4° de distancia se pega solito). */
private fun imanGiro(g: Float): Pair<Float, Boolean> {
    val m = (Math.round(g / 45f) * 45f)
    return if (kotlin.math.abs(g - m) < 4f) m to true else g to false
}

/**
 * Compartir en redes: un editor completo.
 * Arriba la imagen (todo se mueve con los dedos: un dedo arrastra, dos dedos agrandan y giran, como en Instagram);
 * abajo las herramientas por secciones: diseños, fondos, letra, stickers, tu texto, modo libre y la marca.
 * La marca COCOTEANDO ATM va siempre dentro de la zona que ninguna red recorta, y nunca más chica que su tamaño normal.
 */
@Composable
fun PantallaCompartir(c: Cancion, letra: Letra?, posMs: Long, durMs: Long, captura: Bitmap? = null, alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val vibrar = LocalVibrar.current
    val alcance = rememberCoroutineScope()
    var mensajeGuardado by remember { mutableStateOf<String?>(null) }
    // todo se congela aquí: aunque cambie la canción, esta imagen es de ESTE momento
    val lineas = remember { letra?.lineas?.map { it.texto.trim() }?.filter { it.isNotBlank() }.orEmpty() }
    val actual = remember {
        val l = letra?.lineas?.filter { it.texto.isNotBlank() }.orEmpty()
        if (letra?.sincronizada == true) l.indexOfLast { it.tiempoMs <= posMs }.coerceAtLeast(0) else 0
    }
    var cuanta by remember { mutableIntStateOf(1) }
    var formato by remember { mutableStateOf(Formato.HISTORIA) }
    var seccion by remember { mutableStateOf(Seccion.DISENOS) }
    var edicionActual by remember { mutableStateOf(Tarjetas.Edicion()) }
    val escogidas = remember { mutableStateListOf<Int>() }
    var aMano by remember { mutableStateOf(false) }
    var escogiendo by remember { mutableStateOf(false) }
    var portada by remember { mutableStateOf<Bitmap?>(null) }
    var onda by remember { mutableStateOf<FloatArray?>(null) }
    var foto by remember { mutableStateOf<Bitmap?>(null) }
    var vista by remember { mutableStateOf<Pair<ImageBitmap, Tarjetas.LugarMarca>?>(null) }
    val historial = remember { mutableStateListOf<Tarjetas.Edicion>() }
    val rehacer = remember { mutableStateListOf<Tarjetas.Edicion>() }
    var tocado by remember { mutableStateOf<Tocado?>(null) }
    var guias by remember { mutableStateOf(Triple(false, false, false)) }   // centro vertical, centro horizontal, zona de la marca
    var ocupado by remember { mutableStateOf(false) }
    val acento = Jc.Oro.toArgb()

    fun guardarPaso(antes: Tarjetas.Edicion) { historial.add(antes); if (historial.size > 80) historial.removeAt(0); rehacer.clear() }
    fun cambiar(nueva: Tarjetas.Edicion) { if (nueva == edicionActual) return; guardarPaso(edicionActual); edicionActual = nueva }
    fun ventana(n: Int): List<Int> {
        if (lineas.isEmpty()) return emptyList()
        if (n >= 99) return lineas.indices.toList()
        val ini = (actual - (n - 1) / 2).coerceIn(0, (lineas.size - n).coerceAtLeast(0))
        return (ini until (ini + n).coerceAtMost(lineas.size)).toList()
    }
    val estrofa = cuanta > 1 && lineas.isNotEmpty()
    val disenos = remember(estrofa, cuanta, captura) {
        val todos = Tarjetas.Diseno.deEstrofa + (if (!estrofa) Tarjetas.Diseno.sueltos else emptyList())
        when {
            cuanta >= 99 -> listOf(Tarjetas.Diseno.MURO) + todos
            !estrofa && captura != null -> listOf(Tarjetas.Diseno.PANTALLA) + todos
            else -> todos
        }
    }
    var elegido by remember { mutableStateOf(Tarjetas.Diseno.ESCENARIO) }
    val diseno = if (elegido in disenos) elegido else disenos.first()
    val libre = diseno == Tarjetas.Diseno.LIBRE
    // lo que se dibuja como diseño; lo que tú mueves (texto, stickers, marca y en Libre la letra, el título y la portada) va encima al instante
    val d0 = Tarjetas.Edicion()
    val edicionBase = edicionActual.copy(
        textoPropio = "", pegados = emptyList(), marcaX = null, marcaY = null, marcaEsc = 1f, marcaGiro = 0f, textoGiro = 0f,
        letraX = d0.letraX, letraY = d0.letraY, letraEsc = 1f, letraGiro = 0f, tituloX = d0.tituloX, tituloY = d0.tituloY, tituloEsc = 1f, tituloGiro = 0f,
        portadaX = d0.portadaX, portadaY = d0.portadaY, portadaEsc = 1f, portadaGiro = 0f, conPortada = true, fuenteLetra = 0, colorLetra = d0.colorLetra,
    )

    LaunchedEffect(c.id) {
        portada = withContext(Dispatchers.IO) { CargaCompartir.portada(ctx, c) }
        onda = withContext(Dispatchers.Default) { CargaCompartir.onda(ctx, c) }
    }
    val elegirFoto = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) alcance.launch {
            foto = withContext(Dispatchers.IO) { leerFoto(ctx, uri) }
            if (foto != null) cambiar(edicionActual.copy(fondo = Tarjetas.Fondo.FOTO))
        }
    }

    fun datos(): Tarjetas.Datos {
        val orden = (if (aMano && escogidas.isNotEmpty()) escogidas.toList() else ventana(cuanta)).sorted()
        return Tarjetas.Datos(
            titulo = c.titulo, artista = c.artista,
            linea = lineas.getOrNull(actual) ?: c.titulo,
            antes = lineas.getOrNull(actual - 1).orEmpty(), despues = lineas.getOrNull(actual + 1).orEmpty(),
            posMs = posMs, durMs = durMs, portada = portada, onda = onda ?: FloatArray(0),
            estrofa = orden.map { lineas[it] }, actual = orden.indexOf(actual), acento = acento,
            captura = captura, todas = lineas, indiceTodas = actual, foto = foto,
        )
    }
    val wv = formato.w / 2; val hv = formato.h / 2
    LaunchedEffect(diseno, edicionBase, formato, portada, onda, foto, escogidas.toList(), cuanta, aMano) {
        val d = datos()
        vista = withContext(Dispatchers.Default) { Tarjetas.capas(ctx, diseno, d, edicionBase, wv, hv).let { (b, l) -> b.asImageBitmap() to l } }
    }
    fun final(): Bitmap = Tarjetas.dibujar(ctx, diseno, datos(), edicionActual, formato.w, formato.h)

    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Jc.Fondo).windowInsetsPadding(WindowInsets.safeDrawing).padding(bottom = 8.dp)) {
            // ── arriba: cerrar, título, deshacer y rehacer ──
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = alCerrar, modifier = Modifier.size(52.dp)) { Icon(Icons.Rounded.Close, "Cerrar", tint = Jc.Texto, modifier = Modifier.size(28.dp)) }
                Column(Modifier.weight(1f)) {
                    Text("Compartir en redes", fontFamily = Titulos, fontSize = 20.sp, color = Jc.Texto, maxLines = 1)
                    Text("Momento congelado: ${c.titulo} · ${tiempoCorto(posMs)}", fontSize = 12.sp, color = Jc.Oro, maxLines = 1)
                }
                IconButton(onClick = { if (historial.isNotEmpty()) { vibrar(Toque.CLIC); rehacer.add(edicionActual); edicionActual = historial.removeAt(historial.size - 1) } }, enabled = historial.isNotEmpty()) {
                    Icon(Icons.Rounded.Undo, "Deshacer", tint = if (historial.isNotEmpty()) Jc.Texto else Jc.TextoSuave.copy(alpha = .4f))
                }
                IconButton(onClick = { if (rehacer.isNotEmpty()) { vibrar(Toque.CLIC); historial.add(edicionActual); edicionActual = rehacer.removeAt(rehacer.size - 1) } }, enabled = rehacer.isNotEmpty()) {
                    Icon(Icons.Rounded.Redo, "Rehacer", tint = if (rehacer.isNotEmpty()) Jc.Texto else Jc.TextoSuave.copy(alpha = .4f))
                }
            }
            // ── cuánta letra y medida ──
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val opciones = if (lineas.isEmpty()) listOf(1) else listOf(1, 2, 4, 6, 8, 12, 99).filter { it == 99 || it <= lineas.size }
                opciones.forEach { n -> Ficha(when (n) { 1 -> "Una línea"; 99 -> "📜 Toda"; else -> "$n líneas" }, cuanta == n) { vibrar(Toque.CLIC); cuanta = n; aMano = false; escogidas.clear() } }
                Formato.entries.forEach { f -> Ficha(f.nombre, formato == f) { vibrar(Toque.CLIC); formato = f } }
            }
            // ── la imagen: se toca, se mueve, se agranda y se gira ──
            Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                val v = vista
                Box(
                    Modifier.aspectRatio(formato.w.toFloat() / formato.h).clip(RoundedCornerShape(16.dp)).background(Color.Black)
                        .pointerInput(formato, v, libre) {
                            val lugar = v?.second ?: return@pointerInput
                            awaitEachGesture {
                                val primero = awaitFirstDown(requireUnconsumed = false)
                                primero.consume()
                                val fx = primero.position.x / size.width; val fy = primero.position.y / size.height
                                val e0 = edicionActual
                                val d = datos()
                                val asp = formato.h.toFloat() / formato.w
                                // ¿qué hay bajo el dedo? gana lo más chico (lo más específico)
                                val candidatos = mutableListOf<Pair<Tocado, Float>>()
                                e0.pegados.forEachIndexed { k, pg ->
                                    val r = maxOf(pg.tam * .75f, .07f)
                                    if (kotlin.math.hypot(fx - pg.x, (fy - pg.y) * asp) < r) candidatos += Tocado.Sticker(k) to r
                                }
                                if (e0.textoPropio.isNotBlank() && kotlin.math.abs(fx - e0.textoX) < .45f && kotlin.math.abs(fy - e0.textoY) < e0.textoTam * 1.6f + .03f) candidatos += Tocado.Texto to .4f
                                if (libre) {
                                    listOf(Tocado.Titulo to 1, Tocado.Letra to 0, Tocado.PortadaL to 2).forEach { (t, i) ->
                                        if (i == 2 && (!e0.conPortada || d.portada == null)) return@forEach
                                        val b = Tarjetas.cajaLibre(i, e0, d, formato.w, formato.h)
                                        if (kotlin.math.abs(fx - b[0]) < b[2] + .02f && kotlin.math.abs(fy - b[1]) < b[3] + .02f) candidatos += t to b[2] * b[3]
                                    }
                                }
                                val m = Tarjetas.cajaMarca(e0, lugar, wv, hv)
                                if (kotlin.math.abs(fx - m[0]) < m[2] / 2 + .04f && kotlin.math.abs(fy - m[1]) < m[3] / 2 + .04f) candidatos += Tocado.Marca to m[2] * m[3]
                                var objetivo: Tocado? = candidatos.minByOrNull { it.second }?.first
                                if (objetivo != null && objetivo != tocado) { tocado = objetivo; vibrar(Toque.LIGERO) }
                                // valores «crudos» del gesto (sin imanes): así girar poquito a poco sí funciona
                                fun valores(t: Tocado, e: Tarjetas.Edicion): FloatArray = when (t) {
                                    is Tocado.Sticker -> e.pegados.getOrNull(t.i)?.let { floatArrayOf(it.x, it.y, it.tam, it.giro) } ?: floatArrayOf(.5f, .5f, .1f, 0f)
                                    Tocado.Texto -> floatArrayOf(e.textoX, e.textoY, e.textoTam, e.textoGiro)
                                    Tocado.Marca -> floatArrayOf(e.marcaX ?: lugar.x, e.marcaY ?: lugar.y, e.marcaEsc, e.marcaGiro)
                                    Tocado.Letra -> floatArrayOf(e.letraX, e.letraY, e.letraEsc, e.letraGiro)
                                    Tocado.Titulo -> floatArrayOf(e.tituloX, e.tituloY, e.tituloEsc, e.tituloGiro)
                                    Tocado.PortadaL -> floatArrayOf(e.portadaX, e.portadaY, e.portadaEsc, e.portadaGiro)
                                }
                                var crudo = objetivo?.let { valores(it, e0) }
                                var movio = false; var enImanGiro = true; var enImanX = false; var enImanY = false
                                do {
                                    val ev = awaitPointerEvent()
                                    // con dos dedos, si el primero no cayó sobre nada, se mueve lo que ya tenías escogido
                                    if (objetivo == null && ev.changes.count { it.pressed } >= 2 && tocado != null) { objetivo = tocado; crudo = valores(objetivo!!, edicionActual) }
                                    val t = objetivo
                                    val cr = crudo
                                    if (t != null && cr != null) {
                                        val zoom = ev.calculateZoom(); val giro = ev.calculateRotation(); val pan = ev.calculatePan()
                                        if (zoom != 1f || giro != 0f || pan != androidx.compose.ui.geometry.Offset.Zero) {
                                            movio = true
                                            cr[0] += pan.x / size.width; cr[1] += pan.y / size.height; cr[2] *= zoom; cr[3] += giro
                                            val (g, pegadoG) = imanGiro(cr[3])
                                            if (pegadoG && !enImanGiro) vibrar(Toque.LIGERO); enImanGiro = pegadoG
                                            val pegX = kotlin.math.abs(cr[0] - .5f) < .012f; val pegY = kotlin.math.abs(cr[1] - .5f) < .010f
                                            if ((pegX && !enImanX) || (pegY && !enImanY)) vibrar(Toque.LIGERO); enImanX = pegX; enImanY = pegY
                                            val x = if (pegX) .5f else cr[0]; val y = if (pegY) .5f else cr[1]
                                            val e = edicionActual
                                            edicionActual = when (t) {
                                                is Tocado.Sticker -> e.copy(pegados = e.pegados.mapIndexed { k, pg -> if (k == t.i) pg.copy(x = x.coerceIn(0f, 1f), y = y.coerceIn(0f, 1f), tam = cr[2].coerceIn(.04f, .6f), giro = g) else pg })
                                                Tocado.Texto -> e.copy(textoX = x.coerceIn(.03f, .97f), textoY = y.coerceIn(.03f, .97f), textoTam = cr[2].coerceIn(.025f, .2f), textoGiro = g)
                                                Tocado.Letra -> e.copy(letraX = x.coerceIn(0f, 1f), letraY = y.coerceIn(0f, 1f), letraEsc = cr[2].coerceIn(.35f, 2.2f), letraGiro = g)
                                                Tocado.Titulo -> e.copy(tituloX = x.coerceIn(0f, 1f), tituloY = y.coerceIn(0f, 1f), tituloEsc = cr[2].coerceIn(.4f, 3f), tituloGiro = g)
                                                Tocado.PortadaL -> e.copy(portadaX = x.coerceIn(0f, 1f), portadaY = y.coerceIn(0f, 1f), portadaEsc = cr[2].coerceIn(.3f, 2.3f), portadaGiro = g)
                                                // la marca: nunca más chica que su tamaño normal y siempre dentro de la zona que no se recorta
                                                Tocado.Marca -> Tarjetas.acomodarMarca(e.copy(marcaX = x, marcaY = y, marcaEsc = cr[2].coerceIn(1f, 3f), marcaGiro = g), lugar, wv, hv)
                                            }
                                            if (t == Tocado.Marca && cr[2] < 1f) { if (cr[2] < .97f) vibrar(Toque.TOPE); cr[2] = 1f }
                                            guias = Triple(pegX, pegY, t == Tocado.Marca)
                                        }
                                        ev.changes.forEach { it.consume() }
                                    }
                                } while (ev.changes.any { it.pressed })
                                guias = Triple(false, false, false)
                                if (movio && e0 != edicionActual) guardarPaso(e0)
                                if (!movio && objetivo == null) tocado = null      // tocaste en lo vacío: se suelta lo escogido
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (v != null) {
                        Image(v.first, "Vista previa", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        val d = datos()
                        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                            drawIntoCanvas { lienzo ->
                                val nc = lienzo.nativeCanvas
                                nc.save(); nc.scale(size.width / wv, size.height / hv)
                                Tarjetas.encima(nc, edicionActual, wv, hv, d, libre)
                                Tarjetas.marcaEncima(nc, edicionActual, v.second, wv, hv)
                                nc.restore()
                            }
                            val (gx, gy, gz) = guias
                            val linea = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                            if (gx) drawLine(Color(0xFFFF4FA3), androidx.compose.ui.geometry.Offset(size.width / 2, 0f), androidx.compose.ui.geometry.Offset(size.width / 2, size.height), 2.dp.toPx(), pathEffect = linea)
                            if (gy) drawLine(Color(0xFFFF4FA3), androidx.compose.ui.geometry.Offset(0f, size.height / 2), androidx.compose.ui.geometry.Offset(size.width, size.height / 2), 2.dp.toPx(), pathEffect = linea)
                            if (gz) {
                                val z = Tarjetas.zona(formato.w, formato.h)
                                drawRect(Color(0xFFFFE27A), androidx.compose.ui.geometry.Offset(z[0] * size.width, z[1] * size.height),
                                    androidx.compose.ui.geometry.Size((z[2] - z[0]) * size.width, (z[3] - z[1]) * size.height),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx(), pathEffect = linea))
                            }
                            // lo que tienes escogido lleva su marquito
                            val sel = tocado
                            val caja: FloatArray? = when (sel) {
                                is Tocado.Sticker -> edicionActual.pegados.getOrNull(sel.i)?.let { floatArrayOf(it.x, it.y, it.tam * .62f, it.tam * .62f * formato.w / formato.h, it.giro) }
                                Tocado.Texto -> if (edicionActual.textoPropio.isNotBlank()) floatArrayOf(edicionActual.textoX, edicionActual.textoY, .44f, edicionActual.textoTam * 1.3f * formato.w / formato.h, edicionActual.textoGiro) else null
                                Tocado.Marca -> Tarjetas.cajaMarca(edicionActual, v.second, wv, hv).let { floatArrayOf(it[0], it[1], it[2] / 2 + .01f, it[3] / 2 + .01f, edicionActual.marcaGiro) }
                                Tocado.Letra, Tocado.Titulo, Tocado.PortadaL -> if (!libre) null else {
                                    val i = when (sel) { Tocado.Letra -> 0; Tocado.Titulo -> 1; else -> 2 }
                                    val b = Tarjetas.cajaLibre(i, edicionActual, d, formato.w, formato.h)
                                    floatArrayOf(b[0], b[1], b[2], b[3], when (sel) { Tocado.Letra -> edicionActual.letraGiro; Tocado.Titulo -> edicionActual.tituloGiro; else -> edicionActual.portadaGiro })
                                }
                                null -> null
                            }
                            if (caja != null) {
                                val cx = caja[0] * size.width; val cy = caja[1] * size.height
                                rotate(caja[4], androidx.compose.ui.geometry.Offset(cx, cy)) {
                                    drawRoundRect(Color.White.copy(alpha = .9f), androidx.compose.ui.geometry.Offset(cx - caja[2] * size.width, cy - caja[3] * size.height),
                                        androidx.compose.ui.geometry.Size(caja[2] * 2 * size.width, caja[3] * 2 * size.height), androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()),
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx(), pathEffect = linea))
                                }
                            }
                        }
                    } else CircularProgressIndicator(color = Jc.Oro)
                }
            }
            Text(
                when (tocado) {
                    null -> "Toca algo para escogerlo. Un dedo lo mueve; con dos dedos lo agrandas y lo giras (se pega solito derecho o en diagonal)."
                    Tocado.Marca -> "La marca: muévela, agrándala o gírala. Siempre se queda en la zona que ninguna red recorta."
                    else -> "Escogido. Con dos dedos en cualquier parte de la imagen lo agrandas y lo giras."
                },
                fontSize = 12.sp, lineHeight = 15.sp, color = Jc.TextoSuave, maxLines = 2, modifier = Modifier.padding(horizontal = 16.dp),
            )
            // ── las secciones de herramientas ──
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Seccion.entries.filter { it != Seccion.LIBRE || libre }.forEach { s -> Ficha(s.nombre, seccion == s) { vibrar(Toque.CLIC); seccion = s } }
            }
            Column(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 230.dp).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                when (if (seccion == Seccion.LIBRE && !libre) Seccion.DISENOS else seccion) {
                    Seccion.DISENOS -> {
                        Text("${disenos.size} diseños · desliza para ver todos", fontSize = 12.sp, color = Jc.TextoSuave)
                        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp)) {
                            items(disenos.size) { i ->
                                val dis = disenos[i]
                                val mini by androidx.compose.runtime.produceState<ImageBitmap?>(null, dis, edicionBase, formato, portada, onda, foto, cuanta, escogidas.toList()) {
                                    val d = datos()
                                    value = withContext(Dispatchers.Default) { Tarjetas.capas(ctx, dis, d, edicionBase, formato.w / 6, formato.h / 6).first.asImageBitmap() }
                                }
                                Column(Modifier.width(86.dp).clip(RoundedCornerShape(12.dp)).clickable { vibrar(Toque.CLIC); elegido = dis; if (dis == Tarjetas.Diseno.LIBRE) seccion = Seccion.LIBRE }
                                    .then(if (dis == diseno) Modifier.border(2.dp, Jc.Oro, RoundedCornerShape(12.dp)) else Modifier).padding(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(Modifier.fillMaxWidth().aspectRatio(formato.w.toFloat() / formato.h).clip(RoundedCornerShape(8.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                                        mini?.let { Image(it, dis.nombre, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) } ?: CircularProgressIndicator(color = Jc.Oro, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    }
                                    Text(dis.nombre, fontSize = 11.sp, lineHeight = 13.sp, color = if (dis == diseno) Jc.Oro else Jc.TextoSuave, fontWeight = FontWeight.SemiBold, maxLines = 2,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 3.dp))
                                }
                            }
                        }
                        if (estrofa && cuanta < 99) {
                            Ficha(if (escogiendo) "✓ Listo con las líneas" else "Escoger las líneas a mano", escogiendo) {
                                vibrar(Toque.CLIC)
                                if (!escogiendo && !aMano) { escogidas.clear(); escogidas.addAll(ventana(cuanta)) }
                                escogiendo = !escogiendo; aMano = true
                            }
                            if (escogiendo) lineas.forEachIndexed { i, l ->
                                val marcada = i in escogidas
                                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                                    .clickable { vibrar(Toque.CLIC); if (marcada) escogidas.remove(i) else if (escogidas.size < 12) escogidas.add(i) }
                                    .background(if (i == actual) Jc.Oro.copy(alpha = .10f) else Color.Transparent).padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (marcada) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, null, tint = if (marcada) Jc.Oro else Jc.TextoSuave, modifier = Modifier.size(24.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(l, fontSize = 16.sp, color = if (i == actual) Jc.Oro else Jc.Texto, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    Seccion.FONDOS -> {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Ficha("📷 Tu foto", edicionActual.fondo == Tarjetas.Fondo.FOTO) {
                                vibrar(Toque.CLIC)
                                if (foto == null) elegirFoto.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                                else cambiar(edicionActual.copy(fondo = Tarjetas.Fondo.FOTO))
                            }
                            if (foto != null) Ficha("Cambiar foto", false) { elegirFoto.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                            Tarjetas.Fondo.entries.filter { it != Tarjetas.Fondo.EXTRA && it != Tarjetas.Fondo.FOTO && (it != Tarjetas.Fondo.PANTALLA || captura != null) }.forEach { f ->
                                Ficha(f.nombre, edicionActual.fondo == f) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(fondo = f, color = if (f == Tarjetas.Fondo.AMBIENTE) acento else null)) }
                            }
                        }
                        Text("Repertorio de fondos", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(top = 4.dp))
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Tarjetas.fondosExtra.forEachIndexed { i, n -> Ficha(n, edicionActual.fondo == Tarjetas.Fondo.EXTRA && edicionActual.fondoExtra == i) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(fondo = Tarjetas.Fondo.EXTRA, fondoExtra = i)) } }
                        }
                        Ficha(if (edicionActual.neon) "✨ Luces de neón: sí" else "Luces de neón: no", edicionActual.neon) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(neon = !edicionActual.neon)) }
                    }
                    Seccion.LETRA -> {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Tarjetas.EstiloLetra.entries.forEach { st -> Ficha(st.nombre, edicionActual.estiloLetra == st) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(estiloLetra = st)) } }
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Ficha("A− Más chica", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(texto = (edicionActual.texto - .1f).coerceAtLeast(.6f))) }
                            Ficha("A+ Más grande", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(texto = (edicionActual.texto + .1f).coerceAtMost(1.6f))) }
                        }
                        Text("Color del diseño", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(top = 4.dp))
                        FilaColores(edicionActual.acento, conPortada = true) { col -> vibrar(Toque.CLIC); cambiar(edicionActual.copy(acento = col)) }
                    }
                    Seccion.STICKERS -> {
                        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Tarjetas.stickers.forEach { em ->
                                Text(em, fontSize = 28.sp, modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Jc.Fondo2).clickable {
                                    vibrar(Toque.CLIC)
                                    val n = edicionActual.pegados.size
                                    cambiar(edicionActual.copy(pegados = edicionActual.pegados + Tarjetas.Pegado(em, .3f + (n % 3) * .2f, .3f + (n / 3 % 3) * .12f)))
                                    tocado = Tocado.Sticker(n)
                                }.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                        val sel = (tocado as? Tocado.Sticker)?.let { edicionActual.pegados.getOrNull(it.i) }
                        if (sel != null) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            val k = (tocado as Tocado.Sticker).i
                            Text("${sel.emoji}:", fontSize = 18.sp, color = Jc.Texto)
                            Ficha("Duplicar", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(pegados = edicionActual.pegados + sel.copy(x = (sel.x + .08f).coerceAtMost(.95f), y = (sel.y + .05f).coerceAtMost(.95f)))) }
                            Ficha("Enderezar", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(pegados = edicionActual.pegados.mapIndexed { j, p -> if (j == k) p.copy(giro = 0f) else p })) }
                            Ficha("Quitar", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(pegados = edicionActual.pegados.filterIndexed { j, _ -> j != k })); tocado = null }
                        }
                    }
                    Seccion.TEXTO -> {
                        androidx.compose.material3.OutlinedTextField(
                            edicionActual.textoPropio, { t -> edicionActual = edicionActual.copy(textoPropio = t.take(90)); if (t.isNotBlank()) tocado = Tocado.Texto },
                            placeholder = { Text("Ej.: Mi canción del día 💛", color = Jc.TextoSuave) },
                            modifier = Modifier.fillMaxWidth(), singleLine = false, maxLines = 3,
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedTextColor = Jc.Texto, unfocusedTextColor = Jc.Texto, focusedBorderColor = Jc.Oro, cursorColor = Jc.Oro),
                        )
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Tarjetas.fuentesTexto.forEachIndexed { k, nf -> Ficha(nf, edicionActual.textoFuente == k) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(textoFuente = k)) } }
                            Ficha("Enderezar", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(textoGiro = 0f)) }
                        }
                        FilaColores(edicionActual.textoColor, conPortada = false) { col -> vibrar(Toque.CLIC); cambiar(edicionActual.copy(textoColor = col ?: android.graphics.Color.WHITE)) }
                    }
                    Seccion.LIBRE -> {
                        Text("En Libre tú acomodas todo: toca la letra, el título o la portada y muévelos, agrándalos o gíralos.", fontSize = 12.sp, lineHeight = 16.sp, color = Jc.TextoSuave)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Ficha(if (edicionActual.conPortada) "🖼️ Portada: sí" else "🖼️ Portada: no", edicionActual.conPortada) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(conPortada = !edicionActual.conPortada)) }
                            Ficha("Acomodar todo de nuevo", false) { vibrar(Toque.CLIC); val d1 = Tarjetas.Edicion(); cambiar(edicionActual.copy(letraX = d1.letraX, letraY = d1.letraY, letraEsc = 1f, letraGiro = 0f, tituloX = d1.tituloX, tituloY = d1.tituloY, tituloEsc = 1f, tituloGiro = 0f, portadaX = d1.portadaX, portadaY = d1.portadaY, portadaEsc = 1f, portadaGiro = 0f)) }
                        }
                        Text("Letra de las líneas", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Jc.Oro)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Tarjetas.fuentesTexto.forEachIndexed { k, nf -> Ficha(nf, edicionActual.fuenteLetra == k) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(fuenteLetra = k)) } }
                        }
                        FilaColores(edicionActual.colorLetra, conPortada = false) { col -> vibrar(Toque.CLIC); cambiar(edicionActual.copy(colorLetra = col ?: android.graphics.Color.WHITE)) }
                    }
                    Seccion.MARCA -> {
                        Text("La marca COCOTEANDO ATM va siempre dentro de la zona que ninguna red recorta (la línea amarilla que ves al moverla). Puedes agrandarla y girarla; más chica que su tamaño normal, no.",
                            fontSize = 12.sp, lineHeight = 16.sp, color = Jc.TextoSuave)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Ficha("Escogerla", tocado == Tocado.Marca) { vibrar(Toque.CLIC); tocado = Tocado.Marca }
                            listOf(0f to "Derecha", -30f to "↗ Diagonal", 30f to "↘ Diagonal inversa", -90f to "Vertical").forEach { (g, n) ->
                                Ficha(n, kotlin.math.abs(edicionActual.marcaGiro - g) < .5f) {
                                    vibrar(Toque.CLIC); val l = vista?.second
                                    if (l != null) cambiar(Tarjetas.acomodarMarca(edicionActual.copy(marcaGiro = g, marcaX = edicionActual.marcaX ?: l.x, marcaY = edicionActual.marcaY ?: l.y), l, wv, hv))
                                    tocado = Tocado.Marca
                                }
                            }
                            Ficha("Que Jubi la acomode", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(marcaX = null, marcaY = null, marcaEsc = 1f, marcaGiro = 0f)) }
                        }
                        if (edicionActual != Tarjetas.Edicion()) Ficha("Empezar todo de nuevo", false) { vibrar(Toque.CLIC); cambiar(Tarjetas.Edicion()); tocado = null }
                    }
                }
            }
            // ── abajo: compartir y guardar ──
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonOro(if (ocupado) "Preparando…" else "Compartir", Icons.Rounded.Share, Modifier.weight(1f), habilitado = !ocupado && vista != null) {
                    ocupado = true
                    alcance.launch {
                        val f = withContext(Dispatchers.Default) { guardarTemporal(ctx, final()) }
                        ocupado = false
                        compartir(ctx, f)
                    }
                }
                BotonBorde("Guardar", Icons.Rounded.Download, Modifier.weight(1f)) {
                    if (ocupado) return@BotonBorde
                    ocupado = true
                    alcance.launch {
                        val ok = withContext(Dispatchers.IO) { guardarEnGaleria(ctx, final(), c.titulo) }
                        ocupado = false
                        mensajeGuardado = if (ok) "✅ Guardada en tu galería (carpeta Cocoteando)." else "No pude guardarla. Intenta otra vez."
                    }
                }
            }
            // directo a tu red favorita (solo salen las que tienes instaladas)
            val redes = remember {
                listOf("com.whatsapp" to "WhatsApp", "com.instagram.android" to "Instagram", "com.facebook.katana" to "Facebook", "com.zhiliaoapp.musically" to "TikTok", "com.twitter.android" to "X")
                    .filter { (pq, _) -> runCatching { ctx.packageManager.getPackageInfo(pq, 0); true }.getOrDefault(false) }
            }
            if (redes.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                redes.forEach { (pq, n) ->
                    Ficha("→ $n", false) {
                        if (ocupado) return@Ficha
                        ocupado = true
                        alcance.launch {
                            val f = withContext(Dispatchers.Default) { guardarTemporal(ctx, final()) }
                            ocupado = false
                            compartir(ctx, f, pq)
                        }
                    }
                }
            }
            mensajeGuardado?.let { m ->
                LaunchedEffect(m) { kotlinx.coroutines.delay(3500); mensajeGuardado = null }
                Text(m, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Jc.Oro, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            // algunos celulares (barras de botones personalizadas) no avisan cuánto mide su barra de abajo:
            // se deja siempre un mínimo de aire para que los botones nunca queden debajo de ella
            val barraAbajo = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            Spacer(Modifier.height((52.dp - barraAbajo).coerceAtLeast(0.dp)))
        }
    }
}

/** Fila de colores: null = el de la portada. */
@Composable
private fun FilaColores(actual: Int?, conPortada: Boolean, alElegir: (Int?) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (conPortada) Ficha("De la portada", actual == null) { alElegir(null) }
        listOf(0xFFFFFFFF, 0xFFDFBE7A, 0xFFFFE27A, 0xFFFF4FA3, 0xFFFF2D95, 0xFF3AD7FF, 0xFF4DE8B0, 0xFFA66BFF, 0xFFFF8A3D, 0xFFFF3B3B, 0xFF7CFF4F, 0xFF1E1233, 0xFF000000).forEach { col ->
            val ci = col.toInt()
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(50)).background(Color(ci))
                .border(if (actual == ci) 3.dp else 1.dp, if (actual == ci) Jc.Oro else Color.White.copy(alpha = .3f), RoundedCornerShape(50))
                .clickable { alElegir(ci) })
        }
    }
}

/** Tu foto de la galería, ya chica (para que no gaste memoria). */
private fun leerFoto(ctx: Context, uri: Uri): Bitmap? = runCatching {
    val op = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, op) }
    var muestra = 1
    while (maxOf(op.outWidth, op.outHeight) / (muestra * 2) >= 1600) muestra *= 2
    val b = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestra }) } ?: return null
    // respeta cómo se tomó la foto (de lado o de cabeza)
    val giro = ctx.contentResolver.openInputStream(uri)?.use { androidx.exifinterface.media.ExifInterface(it).rotationDegrees } ?: 0
    if (giro == 0) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, android.graphics.Matrix().apply { postRotate(giro.toFloat()) }, true)
}.getOrNull()

private fun tiempoCorto(ms: Long): String { val s = ms / 1000; return "${s / 60}:${(s % 60).toString().padStart(2, '0')}" }

@Composable
private fun Ficha(texto: String, activa: Boolean, onClick: () -> Unit) {
    Text(
        texto, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
        color = if (activa) Jc.sobre(Jc.Oro) else Jc.Texto,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (activa) Jc.Oro else Jc.Fondo2)
            .clickable(onClick = onClick).heightIn(min = 44.dp).padding(horizontal = 16.dp, vertical = 11.dp),
    )
}

private fun guardarTemporal(ctx: Context, b: Bitmap): File {
    val dir = File(ctx.cacheDir, "compartir").apply { mkdirs() }
    val f = File(dir, "cocoteando.jpg")
    f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }
    return f
}

private fun compartir(ctx: Context, f: File, paquete: String? = null) {
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".archivos", f)
    val i = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    if (paquete != null && runCatching { ctx.startActivity(Intent(i).setPackage(paquete).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    ctx.startActivity(Intent.createChooser(i, "Compartir").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** Sin permisos extra: Android 10+ deja guardar fotos propias en la galería. */
private fun guardarEnGaleria(ctx: Context, b: Bitmap, titulo: String): Boolean = runCatching { guardarEnGaleriaSinCuidar(ctx, b, titulo) }.getOrDefault(false)

private fun guardarEnGaleriaSinCuidar(ctx: Context, b: Bitmap, titulo: String): Boolean {
    val nombre = "Cocoteando " + titulo.replace(Regex("[^\\p{L}\\p{N} ]"), "").take(40) + " " + System.currentTimeMillis() / 1000 + ".jpg"
    val v = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, nombre)
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Cocoteando")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val r = ctx.contentResolver
    val uri = r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return false
    r.openOutputStream(uri)?.use { b.compress(Bitmap.CompressFormat.JPEG, 94, it) } ?: return false
    v.clear(); v.put(MediaStore.Images.Media.IS_PENDING, 0); r.update(uri, v, null, null)
    return true
}

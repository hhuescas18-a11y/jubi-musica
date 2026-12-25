package com.vidayretiroconh.jubimusica.ui.compartir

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
private sealed class Tocado { data class Sticker(val i: Int) : Tocado(); object Texto : Tocado(); object Marca : Tocado() }

/**
 * Compartir en redes. El momento se CONGELA al tocar compartir (canción, letra y pantalla), aunque siga sonando la música.
 * Tú escoges cuánta letra (de una línea a toda), el diseño, el fondo (hasta tu pantalla con el efecto), el estilo de la letra,
 * tu texto y stickers que mueves, agrandas y giras directo con los dedos. La marca también se mueve, pero nunca se achica
 * ni se sale de la imagen. Deshacer, rehacer y empezar de nuevo.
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
    // cuánta letra: 1, 2, 4, 6, 8, 12 líneas o TODA (99)
    var cuanta by remember { mutableIntStateOf(1) }
    var formato by remember { mutableStateOf(Formato.HISTORIA) }
    var tanda by remember { mutableIntStateOf(0) }
    var elegido by remember { mutableIntStateOf(0) }
    var edicionActual by remember { mutableStateOf(Tarjetas.Edicion(fondo = if (captura != null) Tarjetas.Fondo.PORTADA else Tarjetas.Fondo.PORTADA)) }
    val escogidas = remember { mutableStateListOf<Int>() }
    var aMano by remember { mutableStateOf(false) }       // ¿escogiste las líneas tú?
    var escogiendo by remember { mutableStateOf(false) }
    var portada by remember { mutableStateOf<Bitmap?>(null) }
    var onda by remember { mutableStateOf<FloatArray?>(null) }
    var vistas by remember { mutableStateOf<List<Pair<ImageBitmap, Tarjetas.LugarMarca>>>(emptyList()) }
    val historial = remember { mutableStateListOf<Tarjetas.Edicion>() }
    val rehacer = remember { mutableStateListOf<Tarjetas.Edicion>() }
    var tocado by remember { mutableStateOf<Tocado?>(null) }
    var ocupado by remember { mutableStateOf(false) }
    val acento = Jc.Oro.toArgb()

    fun guardarPaso(antes: Tarjetas.Edicion) { historial.add(antes); if (historial.size > 60) historial.removeAt(0); rehacer.clear() }
    fun cambiar(nueva: Tarjetas.Edicion) { if (nueva == edicionActual) return; guardarPaso(edicionActual); edicionActual = nueva }
    // las líneas que entran: alrededor de la que sonaba (o las que tú escogiste)
    fun ventana(n: Int): List<Int> {
        if (lineas.isEmpty()) return emptyList()
        if (n >= 99) return lineas.indices.toList()
        val ini = (actual - (n - 1) / 2).coerceIn(0, (lineas.size - n).coerceAtLeast(0))
        return (ini until (ini + n).coerceAtMost(lineas.size)).toList()
    }
    val estrofa = cuanta > 1 && lineas.isNotEmpty()
    // lo que se dibuja como diseño (sin tu texto, stickers ni marca: esos se mueven al instante encima)
    val edicionBase = edicionActual.copy(textoPropio = "", pegados = emptyList(), marcaX = null, marcaY = null, marcaEsc = 1f, marcaGiro = 0f)

    LaunchedEffect(c.id) {
        portada = withContext(Dispatchers.IO) { CargaCompartir.portada(ctx, c) }
        onda = withContext(Dispatchers.Default) { CargaCompartir.onda(ctx, c) }
    }
    val disenos = remember(tanda, estrofa, cuanta, captura) {
        val base = Tarjetas.tresPara(c.id, tanda, estrofa)
        when {
            cuanta >= 99 -> listOf(Tarjetas.Diseno.MURO) + base
            !estrofa && captura != null -> listOf(Tarjetas.Diseno.PANTALLA) + base
            else -> base
        }
    }

    fun datos(): Tarjetas.Datos {
        val orden = (if (aMano && escogidas.isNotEmpty()) escogidas.toList() else ventana(cuanta)).sorted()
        val est = orden.map { lineas[it] }
        return Tarjetas.Datos(
            titulo = c.titulo, artista = c.artista,
            linea = lineas.getOrNull(actual) ?: c.titulo,
            antes = lineas.getOrNull(actual - 1).orEmpty(), despues = lineas.getOrNull(actual + 1).orEmpty(),
            posMs = posMs, durMs = durMs, portada = portada, onda = onda ?: FloatArray(0),
            estrofa = est, actual = orden.indexOf(actual), acento = acento,
            captura = captura, todas = lineas, indiceTodas = actual,
        )
    }

    // vistas previas (a media resolución, rápido)
    LaunchedEffect(disenos, edicionBase, formato, portada, onda, escogidas.toList(), cuanta, aMano) {
        val d = datos()
        vistas = withContext(Dispatchers.Default) {
            disenos.map { Tarjetas.capas(ctx, it, d, edicionBase, formato.w / 2, formato.h / 2).let { (b, lugar) -> b.asImageBitmap() to lugar } }
        }
        if (elegido >= vistas.size) elegido = 0
    }

    fun final(): Bitmap = Tarjetas.dibujar(ctx, disenos[elegido.coerceIn(0, disenos.size - 1)], datos(), edicionActual, formato.w, formato.h)

    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Jc.Fondo).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = alCerrar, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.Close, "Cerrar", tint = Jc.Texto, modifier = Modifier.size(30.dp)) }
                Column(Modifier.weight(1f)) {
                    Text("Compartir en redes", fontFamily = Titulos, fontSize = 22.sp, color = Jc.Texto)
                    Text("Momento congelado: ${c.titulo} · ${tiempoCorto(posMs)}", fontSize = 12.sp, color = Jc.Oro, maxLines = 1)
                }
                // deshacer y rehacer siempre a la mano
                IconButton(onClick = { if (historial.isNotEmpty()) { vibrar(Toque.CLIC); rehacer.add(edicionActual); edicionActual = historial.removeAt(historial.size - 1) } }, enabled = historial.isNotEmpty()) {
                    Icon(Icons.Rounded.Undo, "Deshacer", tint = if (historial.isNotEmpty()) Jc.Texto else Jc.TextoSuave.copy(alpha = .4f))
                }
                IconButton(onClick = { if (rehacer.isNotEmpty()) { vibrar(Toque.CLIC); historial.add(edicionActual); edicionActual = rehacer.removeAt(rehacer.size - 1) } }, enabled = rehacer.isNotEmpty()) {
                    Icon(Icons.Rounded.Redo, "Rehacer", tint = if (rehacer.isNotEmpty()) Jc.Texto else Jc.TextoSuave.copy(alpha = .4f))
                }
            }
            // cuánta letra · historia o publicación
            Text("¿Cuánta letra?", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(horizontal = 16.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val opciones = if (lineas.isEmpty()) listOf(1) else listOf(1, 2, 4, 6, 8, 12, 99).filter { it == 99 || it <= lineas.size }
                opciones.forEach { n ->
                    Ficha(when (n) { 1 -> "Una línea"; 99 -> "📜 Toda la letra"; else -> "$n líneas" }, cuanta == n) { vibrar(Toque.CLIC); cuanta = n; aMano = false; escogidas.clear(); elegido = 0 }
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Formato.entries.forEach { f -> Ficha(f.nombre, formato == f) { vibrar(Toque.CLIC); formato = f } }
            }
            Spacer(Modifier.height(12.dp))
            // la vista grande: el diseño; encima tu texto y stickers, y hasta arriba la marca (todo se mueve con los dedos)
            Box(Modifier.fillMaxWidth().padding(horizontal = 40.dp), contentAlignment = Alignment.Center) {
                val v = vistas.getOrNull(elegido)
                val wv = formato.w / 2; val hv = formato.h / 2
                Box(
                    Modifier.fillMaxWidth().aspectRatio(formato.w.toFloat() / formato.h).clip(RoundedCornerShape(18.dp)).background(Color.Black)
                        .pointerInput(formato, v) {
                            val lugar = v?.second ?: return@pointerInput
                            awaitEachGesture {
                                val primero = awaitFirstDown(requireUnconsumed = false)
                                val fx = primero.position.x / size.width; val fy = primero.position.y / size.height
                                val e0 = edicionActual
                                // ¿qué tocaste? lo más cercano bajo el dedo: un sticker, tu texto o la marca
                                var cual: Tocado? = null; var dist = 1f
                                e0.pegados.forEachIndexed { k, pg ->
                                    val dd = kotlin.math.hypot(fx - pg.x, (fy - pg.y) * formato.h / formato.w)
                                    if (dd < maxOf(pg.tam * .8f, .07f) && dd < dist) { dist = dd; cual = Tocado.Sticker(k) }
                                }
                                if (cual == null && e0.textoPropio.isNotBlank() && kotlin.math.abs(fx - e0.textoX) < .45f && kotlin.math.abs(fy - e0.textoY) < e0.textoTam * 2.2f) cual = Tocado.Texto
                                if (cual == null) {
                                    val m = Tarjetas.cajaMarca(e0, lugar, wv, hv)
                                    if (kotlin.math.abs(fx - m[0]) < m[2] / 2 + .03f && kotlin.math.abs(fy - m[1]) < m[3] / 2 + .03f) cual = Tocado.Marca
                                }
                                val elegidoAhora = cual ?: return@awaitEachGesture
                                tocado = elegidoAhora; vibrar(Toque.LIGERO)
                                var movio = false
                                do {
                                    val ev = awaitPointerEvent()
                                    val zoom = ev.calculateZoom(); val giro = ev.calculateRotation(); val pan = ev.calculatePan()
                                    if (zoom != 1f || giro != 0f || pan != androidx.compose.ui.geometry.Offset.Zero) {
                                        movio = true
                                        val dx = pan.x / size.width; val dy = pan.y / size.height
                                        val e = edicionActual
                                        edicionActual = when (val t = elegidoAhora) {
                                            is Tocado.Sticker -> e.copy(pegados = e.pegados.mapIndexed { k, pg ->
                                                if (k == t.i) pg.copy(x = (pg.x + dx).coerceIn(0f, 1f), y = (pg.y + dy).coerceIn(0f, 1f), tam = (pg.tam * zoom).coerceIn(.04f, .5f), giro = pg.giro + giro) else pg })
                                            Tocado.Texto -> e.copy(textoX = (e.textoX + dx).coerceIn(.05f, .95f), textoY = (e.textoY + dy).coerceIn(.04f, .96f), textoTam = (e.textoTam * zoom).coerceIn(.03f, .16f))
                                            Tocado.Marca -> {
                                                val esc = (e.marcaEsc * zoom).coerceIn(1f, 2.6f)   // nunca más chica que su tamaño original
                                                val caja = Tarjetas.cajaMarca(e.copy(marcaEsc = esc), lugar, wv, hv)
                                                val mx = ((e.marcaX ?: lugar.x) + dx).coerceIn(caja[2] / 2, 1f - caja[2] / 2)
                                                val my = ((e.marcaY ?: lugar.y) + dy).coerceIn(caja[3] / 2, 1f - caja[3] / 2)
                                                e.copy(marcaX = mx, marcaY = my, marcaEsc = esc, marcaGiro = (e.marcaGiro + giro).let { g -> if (kotlin.math.abs(g) < 3f) 0f else g })
                                            }
                                        }
                                        ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                    }
                                } while (ev.changes.any { it.pressed })
                                if (movio && e0 != edicionActual) guardarPaso(e0)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (v != null) {
                        Image(v.first, "Vista previa", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                            drawIntoCanvas { lienzo ->
                                val nc = lienzo.nativeCanvas
                                nc.save(); nc.scale(size.width / wv, size.height / hv)
                                Tarjetas.encima(nc, edicionActual, wv, hv)
                                Tarjetas.marcaEncima(nc, edicionActual, v.second, wv, hv)
                                nc.restore()
                            }
                        }
                    } else CircularProgressIndicator(color = Jc.Oro)
                }
            }
            Text("Con los dedos: arrastra para mover, pellizca para agrandar y gira con dos dedos cualquier sticker, tu texto o la marca.",
                fontSize = 12.sp, color = Jc.TextoSuave, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            Spacer(Modifier.height(8.dp))
            // los diseños de esta canción
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                disenos.forEachIndexed { i, dis ->
                    Column(Modifier.width(104.dp).clip(RoundedCornerShape(14.dp)).clickable { vibrar(Toque.CLIC); elegido = i }
                        .then(if (i == elegido) Modifier.border(2.dp, Jc.Oro, RoundedCornerShape(14.dp)) else Modifier).padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        val v = vistas.getOrNull(i)
                        Box(Modifier.fillMaxWidth().aspectRatio(formato.w.toFloat() / formato.h).clip(RoundedCornerShape(10.dp)).background(Color.Black)) {
                            if (v != null) Image(v.first, dis.nombre, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        }
                        Text(dis.nombre, fontSize = 12.sp, color = if (i == elegido) Jc.Oro else Jc.TextoSuave, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            if (!estrofa) {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.padding(horizontal = 16.dp)) { Ficha("🔀 Otros diseños", false) { vibrar(Toque.CLIC); tanda++; elegido = 0 } }
            }
            if (estrofa && cuanta < 99) {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.padding(horizontal = 16.dp)) {
                    Ficha(if (escogiendo) "Listo con las líneas" else "Escoger las líneas a mano", escogiendo) {
                        vibrar(Toque.CLIC)
                        if (!escogiendo && !aMano) { escogidas.clear(); escogidas.addAll(ventana(cuanta)) }
                        escogiendo = !escogiendo; aMano = true
                    }
                }
                if (escogiendo) Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    lineas.forEachIndexed { i, l ->
                        val marcada = i in escogidas
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp))
                            .clickable { vibrar(Toque.CLIC); if (marcada) escogidas.remove(i) else if (escogidas.size < 12) escogidas.add(i) }
                            .background(if (i == actual) Jc.Oro.copy(alpha = .10f) else Color.Transparent).padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (marcada) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, null, tint = if (marcada) Jc.Oro else Jc.TextoSuave, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(l, fontSize = 17.sp, color = if (i == actual) Jc.Oro else Jc.Texto, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            // estilo de la letra
            Spacer(Modifier.height(14.dp))
            Text("Estilo de la letra", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(horizontal = 16.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tarjetas.EstiloLetra.entries.forEach { st -> Ficha(st.nombre, edicionActual.estiloLetra == st) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(estiloLetra = st)) } }
                Ficha("Letra más chica", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(texto = (edicionActual.texto - .1f).coerceAtLeast(.6f))) }
                Ficha("Letra más grande", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(texto = (edicionActual.texto + .1f).coerceAtMost(1.5f))) }
            }
            Text("Fondo", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tarjetas.Fondo.entries.filter { it != Tarjetas.Fondo.PANTALLA || captura != null }.forEach { f ->
                    Ficha(f.nombre, edicionActual.fondo == f) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(fondo = f, color = if (f == Tarjetas.Fondo.AMBIENTE) acento else null)) }
                }
                Ficha(if (edicionActual.neon) "✨ Luces de neón: sí" else "Luces de neón: no", edicionActual.neon) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(neon = !edicionActual.neon)) }
            }
            // color principal del diseño
            Text("Color del diseño", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Ficha("De la portada", edicionActual.acento == null) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(acento = null)) }
                listOf(0xFFDFBE7A, 0xFFFF4FA3, 0xFF3AD7FF, 0xFF4DE8B0, 0xFFA66BFF, 0xFFFF8A3D, 0xFFFF3B3B, 0xFFFFE27A, 0xFFFFFFFF).forEach { col ->
                    val ci = col.toInt()
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(50)).background(Color(ci))
                        .border(if (edicionActual.acento == ci) 3.dp else 1.dp, if (edicionActual.acento == ci) Jc.Texto else Color.White.copy(alpha = .3f), RoundedCornerShape(50))
                        .clickable { vibrar(Toque.CLIC); cambiar(edicionActual.copy(acento = ci)) })
                }
            }
            // tu propio texto
            Text("Tu texto (opcional)", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            androidx.compose.material3.OutlinedTextField(
                edicionActual.textoPropio, { t -> edicionActual = edicionActual.copy(textoPropio = t.take(90)) },
                placeholder = { Text("Ej.: Mi canción del día 💛", color = Jc.TextoSuave) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = false, maxLines = 3,
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedTextColor = Jc.Texto, unfocusedTextColor = Jc.Texto, focusedBorderColor = Jc.Oro, cursorColor = Jc.Oro),
            )
            if (edicionActual.textoPropio.isNotBlank()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tarjetas.fuentesTexto.forEachIndexed { k, nf -> Ficha(nf, edicionActual.textoFuente == k) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(textoFuente = k)) } }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(0xFFFFFFFF, 0xFFDFBE7A, 0xFFFFE27A, 0xFFFF4FA3, 0xFF3AD7FF, 0xFF4DE8B0, 0xFFFF3B3B, 0xFF1E1233).forEach { col ->
                        val ci = col.toInt()
                        Box(Modifier.size(34.dp).clip(RoundedCornerShape(50)).background(Color(ci))
                            .border(if (edicionActual.textoColor == ci) 3.dp else 1.dp, if (edicionActual.textoColor == ci) Jc.Oro else Color.White.copy(alpha = .3f), RoundedCornerShape(50))
                            .clickable { vibrar(Toque.CLIC); cambiar(edicionActual.copy(textoColor = ci)) })
                    }
                }
            }
            // stickers: se pegan y luego se mueven, agrandan y giran directo con los dedos
            Text("Stickers", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tarjetas.stickers.forEach { em ->
                    Text(em, fontSize = 28.sp, modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Jc.Fondo2).clickable {
                        vibrar(Toque.CLIC)
                        val n = edicionActual.pegados.size
                        cambiar(edicionActual.copy(pegados = edicionActual.pegados + Tarjetas.Pegado(em, .3f + (n % 3) * .2f, .3f + (n / 3 % 3) * .12f)))
                        tocado = Tocado.Sticker(n)
                    }.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
            val sel = (tocado as? Tocado.Sticker)?.let { edicionActual.pegados.getOrNull(it.i) }
            if (sel != null) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Sticker ${sel.emoji}:", fontSize = 15.sp, color = Jc.Texto)
                    val k = (tocado as Tocado.Sticker).i
                    Ficha("Duplicar", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(pegados = edicionActual.pegados + sel.copy(x = (sel.x + .08f).coerceAtMost(.95f), y = (sel.y + .05f).coerceAtMost(.95f)))) }
                    Ficha("Quitar", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(pegados = edicionActual.pegados.filterIndexed { j, _ -> j != k })); tocado = null }
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (edicionActual.marcaX != null || edicionActual.marcaEsc != 1f || edicionActual.marcaGiro != 0f)
                    Ficha("Marca: que Jubi la acomode", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(marcaX = null, marcaY = null, marcaEsc = 1f, marcaGiro = 0f)) }
                if (edicionActual != Tarjetas.Edicion()) Ficha("Empezar de nuevo", false) { vibrar(Toque.CLIC); cambiar(Tarjetas.Edicion()); tocado = null }
            }
            Text("La marca COCOTEANDO ATM va siempre: Jubi la pone donde no tape tu letra, y tú la puedes mover o agrandar.", fontSize = 12.sp, color = Jc.TextoSuave, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            Spacer(Modifier.height(10.dp))
            Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BotonOro(if (ocupado) "Preparando…" else "Compartir", Icons.Rounded.Share, Modifier.fillMaxWidth(), habilitado = !ocupado && vistas.isNotEmpty()) {
                    ocupado = true
                    alcance.launch {
                        val f = withContext(Dispatchers.Default) { guardarTemporal(ctx, final()) }
                        ocupado = false
                        compartir(ctx, f)
                    }
                }
                BotonBorde("Guardar en mi galería", Icons.Rounded.Download, Modifier.fillMaxWidth()) {
                    if (ocupado) return@BotonBorde
                    ocupado = true
                    alcance.launch {
                        val ok = withContext(Dispatchers.IO) { guardarEnGaleria(ctx, final(), c.titulo) }
                        ocupado = false
                        mensajeGuardado = if (ok) "✅ Guardada en tu galería (carpeta Cocoteando)." else "No pude guardarla. Intenta otra vez."
                    }
                }
                mensajeGuardado?.let { m ->
                    LaunchedEffect(m) { kotlinx.coroutines.delay(3500); mensajeGuardado = null }
                    Text(m, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Jc.Oro, modifier = Modifier.fillMaxWidth().padding(top = 2.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
    }
}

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

private fun compartir(ctx: Context, f: File) {
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".archivos", f)
    val i = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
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

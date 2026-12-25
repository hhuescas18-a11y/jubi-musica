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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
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

/**
 * Compartir en redes: 3 diseños para ESTA canción (🔀 trae otros 3), una línea o una estrofa que tú escoges,
 * y un editor: fondo, color, neón, tamaño de letra, tu propio texto y stickers que mueves con el dedo, con deshacer.
 * La marca va siempre y siempre encima de todo.
 */
@Composable
fun PantallaCompartir(c: Cancion, letra: Letra?, posMs: Long, durMs: Long, alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val vibrar = LocalVibrar.current
    val alcance = rememberCoroutineScope()
    val lineas = remember(letra) { letra?.lineas?.map { it.texto.trim() }?.filter { it.isNotBlank() }.orEmpty() }
    val actual = remember(letra, posMs) {
        val l = letra?.lineas?.filter { it.texto.isNotBlank() }.orEmpty()
        if (letra?.sincronizada == true) l.indexOfLast { it.tiempoMs <= posMs }.coerceAtLeast(0) else 0
    }
    var estrofa by remember { mutableStateOf(false) }
    var formato by remember { mutableStateOf(Formato.HISTORIA) }
    var tanda by remember { mutableIntStateOf(0) }
    var elegido by remember { mutableIntStateOf(0) }
    var edicionActual by remember { mutableStateOf(Tarjetas.Edicion()) }
    // cada cambio se guarda para poder deshacerlo
    val escogidas = remember { mutableStateListOf<Int>().apply { if (lineas.isNotEmpty()) addAll(listOf(actual - 1, actual, actual + 1).filter { it in lineas.indices }) } }
    var escogiendo by remember { mutableStateOf(false) }
    var portada by remember { mutableStateOf<Bitmap?>(null) }
    var onda by remember { mutableStateOf<FloatArray?>(null) }
    var vistas by remember { mutableStateOf<List<Pair<ImageBitmap, ImageBitmap>>>(emptyList()) }
    val historial = remember { mutableStateListOf<Tarjetas.Edicion>() }
    var elegidoEnImagen by remember { mutableIntStateOf(-1) }   // -1 = tu texto; 0.. = un sticker
    var ocupado by remember { mutableStateOf(false) }
    val acento = Jc.Oro.toArgb()

    fun cambiar(nueva: Tarjetas.Edicion) {
        if (nueva == edicionActual) return
        historial.add(edicionActual); if (historial.size > 40) historial.removeAt(0)
        edicionActual = nueva
    }
    // lo que se dibuja como diseño (sin tu texto ni stickers: esos se mueven al instante encima)
    val edicionBase = edicionActual.copy(textoPropio = "", pegados = emptyList())

    LaunchedEffect(c.id) {
        portada = withContext(Dispatchers.IO) { CargaCompartir.portada(ctx, c) }
        onda = withContext(Dispatchers.Default) { CargaCompartir.onda(ctx, c) }
    }
    val disenos = Tarjetas.tresPara(c.id, tanda, estrofa)

    fun datos(): Tarjetas.Datos {
        val orden = escogidas.sorted()
        val est = orden.map { lineas[it] }
        return Tarjetas.Datos(
            titulo = c.titulo, artista = c.artista,
            linea = lineas.getOrNull(actual) ?: c.titulo,
            antes = lineas.getOrNull(actual - 1).orEmpty(), despues = lineas.getOrNull(actual + 1).orEmpty(),
            posMs = posMs, durMs = durMs, portada = portada, onda = onda ?: FloatArray(0),
            estrofa = est, actual = orden.indexOf(actual), acento = acento,
        )
    }

    // vistas previas (a media resolución, rápido)
    LaunchedEffect(disenos, edicionBase, formato, portada, onda, escogidas.toList()) {
        val d = datos()
        vistas = withContext(Dispatchers.Default) {
            disenos.map { Tarjetas.capas(ctx, it, d, edicionBase, formato.w / 2, formato.h / 2).let { (b, m) -> b.asImageBitmap() to m.asImageBitmap() } }
        }
        if (elegido >= vistas.size) elegido = 0
    }

    fun final(): Bitmap = Tarjetas.dibujar(ctx, disenos[elegido.coerceIn(0, disenos.size - 1)], datos(), edicionActual, formato.w, formato.h)

    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Jc.Fondo).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = alCerrar, modifier = Modifier.size(56.dp)) { Icon(Icons.Rounded.Close, "Cerrar", tint = Jc.Texto, modifier = Modifier.size(30.dp)) }
                Text("Compartir en redes", fontFamily = Titulos, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, modifier = Modifier.weight(1f))
            }
            // una línea o una estrofa · historia o publicación
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Ficha("Una línea", !estrofa) { vibrar(Toque.CLIC); estrofa = false; elegido = 0 }
                if (lineas.isNotEmpty()) Ficha("Estrofa", estrofa) { vibrar(Toque.CLIC); estrofa = true; elegido = 0 }
                Spacer(Modifier.width(8.dp))
                Formato.entries.forEach { f -> Ficha(f.nombre, formato == f) { vibrar(Toque.CLIC); formato = f } }
            }
            Spacer(Modifier.height(12.dp))
            // la vista grande: el diseño, encima tu texto y stickers (los mueves con el dedo) y hasta arriba la marca
            Box(Modifier.fillMaxWidth().padding(horizontal = 40.dp), contentAlignment = Alignment.Center) {
                val v = vistas.getOrNull(elegido)
                val wv = formato.w / 2; val hv = formato.h / 2
                Box(
                    Modifier.fillMaxWidth().aspectRatio(formato.w.toFloat() / formato.h).clip(RoundedCornerShape(18.dp)).background(Color.Black)
                        .pointerInput(formato) {
                            detectTapGestures { o ->
                                // tocar elige lo más cercano: tu texto o un sticker
                                val fx = o.x / size.width; val fy = o.y / size.height
                                var mejor = -2; var dist = .12f
                                if (edicionActual.textoPropio.isNotBlank()) { val dd = kotlin.math.hypot(fx - edicionActual.textoX, fy - edicionActual.textoY); if (dd < dist) { dist = dd; mejor = -1 } }
                                edicionActual.pegados.forEachIndexed { k, pg -> val dd = kotlin.math.hypot(fx - pg.x, fy - pg.y); if (dd < dist) { dist = dd; mejor = k } }
                                if (mejor != -2) { vibrar(Toque.CLIC); elegidoEnImagen = mejor }
                            }
                        }
                        .pointerInput(formato) {
                            var inicio: Tarjetas.Edicion? = null
                            detectDragGestures(
                                onDragStart = { inicio = edicionActual },
                                onDragEnd = { inicio?.let { if (it != edicionActual) { historial.add(it); if (historial.size > 40) historial.removeAt(0) } }; inicio = null },
                            ) { cambio, arrastre ->
                                cambio.consume()
                                val dx = arrastre.x / size.width; val dy = arrastre.y / size.height
                                val e = edicionActual
                                edicionActual = if (elegidoEnImagen >= 0 && elegidoEnImagen < e.pegados.size) {
                                    e.copy(pegados = e.pegados.mapIndexed { k, pg -> if (k == elegidoEnImagen) pg.copy(x = (pg.x + dx).coerceIn(0f, 1f), y = (pg.y + dy).coerceIn(0f, 1f)) else pg })
                                } else if (e.textoPropio.isNotBlank()) e.copy(textoX = (e.textoX + dx).coerceIn(.05f, .95f), textoY = (e.textoY + dy).coerceIn(.04f, .96f)) else e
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
                                nc.restore()
                            }
                        }
                        Image(v.second, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    } else CircularProgressIndicator(color = Jc.Oro)
                }
            }
            if (edicionActual.textoPropio.isNotBlank() || edicionActual.pegados.isNotEmpty())
                Text("Arrastra con el dedo para mover lo que agregaste. Toca un sticker o tu texto para elegirlo.", fontSize = 12.sp, color = Jc.TextoSuave, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            Spacer(Modifier.height(12.dp))
            // los 3 diseños de esta canción
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                disenos.forEachIndexed { i, dis ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { vibrar(Toque.CLIC); elegido = i }
                        .then(if (i == elegido) Modifier.border(2.dp, Jc.Oro, RoundedCornerShape(14.dp)) else Modifier).padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        val v = vistas.getOrNull(i)
                        Box(Modifier.fillMaxWidth().aspectRatio(formato.w.toFloat() / formato.h).clip(RoundedCornerShape(10.dp)).background(Color.Black)) {
                            if (v != null) { Image(v.first, dis.nombre, Modifier.fillMaxSize(), contentScale = ContentScale.Fit); Image(v.second, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                        }
                        Text(dis.nombre, fontSize = 13.sp, color = if (i == elegido) Jc.Oro else Jc.TextoSuave, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            if (!estrofa) {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.padding(horizontal = 16.dp)) { Ficha("🔀 Otros 3 diseños", false) { vibrar(Toque.CLIC); tanda++; elegido = 0 } }
            }
            if (estrofa) {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.padding(horizontal = 16.dp)) { Ficha(if (escogiendo) "Listo con las líneas" else "Escoger las líneas (${escogidas.size} de máx. 8)", escogiendo) { vibrar(Toque.CLIC); escogiendo = !escogiendo } }
                if (escogiendo) Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    lineas.forEachIndexed { i, l ->
                        val marcada = i in escogidas
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp))
                            .clickable { vibrar(Toque.CLIC); if (marcada) escogidas.remove(i) else if (escogidas.size < 8) escogidas.add(i) }
                            .background(if (i == actual) Jc.Oro.copy(alpha = .10f) else Color.Transparent).padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (marcada) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, null, tint = if (marcada) Jc.Oro else Jc.TextoSuave, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(l, fontSize = 17.sp, color = if (i == actual) Jc.Oro else Jc.Texto, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            // editor sencillo
            Spacer(Modifier.height(14.dp))
            Text("Fondo", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(horizontal = 16.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tarjetas.Fondo.entries.forEach { f -> Ficha(f.nombre, edicionActual.fondo == f) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(fondo = f, color = if (f == Tarjetas.Fondo.AMBIENTE) acento else null)) } }
            }
            Text("Detalles", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Ficha(if (edicionActual.neon) "✨ Neón: sí" else "Neón: no", edicionActual.neon) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(neon = !edicionActual.neon)) }
                Ficha("Letra más chica", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(texto = (edicionActual.texto - .1f).coerceAtLeast(.7f))) }
                Ficha("Letra más grande", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(texto = (edicionActual.texto + .1f).coerceAtMost(1.4f))) }
            }
            // color principal del diseño
            Text("Color del diseño", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Ficha("De la portada", edicionActual.acento == null) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(acento = null)) }
                listOf(0xFFDFBE7A, 0xFFFF4FA3, 0xFF3AD7FF, 0xFF4DE8B0, 0xFFA66BFF, 0xFFFF8A3D, 0xFFFFFFFF).forEach { col ->
                    val ci = col.toInt()
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(50)).background(Color(ci))
                        .border(if (edicionActual.acento == ci) 3.dp else 1.dp, if (edicionActual.acento == ci) Jc.Texto else Color.White.copy(alpha = .3f), RoundedCornerShape(50))
                        .clickable { vibrar(Toque.CLIC); cambiar(edicionActual.copy(acento = ci)) })
                }
            }
            // tu propio texto
            Text("Tu texto (opcional)", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            androidx.compose.material3.OutlinedTextField(
                edicionActual.textoPropio, { t -> edicionActual = edicionActual.copy(textoPropio = t.take(90)); elegidoEnImagen = -1 },
                placeholder = { Text("Ej.: Mi canción del día 💛", color = Jc.TextoSuave) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = false, maxLines = 3,
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedTextColor = Jc.Texto, unfocusedTextColor = Jc.Texto, focusedBorderColor = Jc.Oro, cursorColor = Jc.Oro),
            )
            if (edicionActual.textoPropio.isNotBlank()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tarjetas.fuentesTexto.forEachIndexed { k, nf -> Ficha(nf, edicionActual.textoFuente == k) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(textoFuente = k)); elegidoEnImagen = -1 } }
                    Ficha("A−", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(textoTam = (edicionActual.textoTam - .01f).coerceAtLeast(.035f))) }
                    Ficha("A+", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(textoTam = (edicionActual.textoTam + .01f).coerceAtMost(.14f))) }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(0xFFFFFFFF, 0xFFDFBE7A, 0xFFFFE27A, 0xFFFF4FA3, 0xFF3AD7FF, 0xFF1E1233).forEach { col ->
                        val ci = col.toInt()
                        Box(Modifier.size(34.dp).clip(RoundedCornerShape(50)).background(Color(ci))
                            .border(if (edicionActual.textoColor == ci) 3.dp else 1.dp, if (edicionActual.textoColor == ci) Jc.Oro else Color.White.copy(alpha = .3f), RoundedCornerShape(50))
                            .clickable { vibrar(Toque.CLIC); cambiar(edicionActual.copy(textoColor = ci)) })
                    }
                }
            }
            // stickers
            Text("Stickers", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tarjetas.stickers.forEach { em ->
                    Text(em, fontSize = 28.sp, modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Jc.Fondo2).clickable {
                        vibrar(Toque.CLIC)
                        val n = edicionActual.pegados.size
                        cambiar(edicionActual.copy(pegados = edicionActual.pegados + Tarjetas.Pegado(em, .3f + (n % 3) * .2f, .3f + (n / 3 % 3) * .12f)))
                        elegidoEnImagen = n
                    }.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
            val sel = edicionActual.pegados.getOrNull(elegidoEnImagen)
            if (sel != null) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Sticker ${sel.emoji}:", fontSize = 15.sp, color = Jc.Texto)
                    fun cambiarSel(f: (Tarjetas.Pegado) -> Tarjetas.Pegado) = cambiar(edicionActual.copy(pegados = edicionActual.pegados.mapIndexed { k, pg -> if (k == elegidoEnImagen) f(pg) else pg }))
                    Ficha("Más chico", false) { vibrar(Toque.CLIC); cambiarSel { it.copy(tam = (it.tam * .85f).coerceAtLeast(.04f)) } }
                    Ficha("Más grande", false) { vibrar(Toque.CLIC); cambiarSel { it.copy(tam = (it.tam * 1.18f).coerceAtMost(.4f)) } }
                    Ficha("Girar", false) { vibrar(Toque.CLIC); cambiarSel { it.copy(giro = (it.giro + 15f) % 360f) } }
                    Ficha("Quitar", false) { vibrar(Toque.CLIC); cambiar(edicionActual.copy(pegados = edicionActual.pegados.filterIndexed { k, _ -> k != elegidoEnImagen })); elegidoEnImagen = -1 }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (historial.isNotEmpty()) Ficha("↶ Deshacer", false) { vibrar(Toque.CLIC); edicionActual = historial.removeAt(historial.size - 1) }
                if (edicionActual != Tarjetas.Edicion()) Ficha("Empezar de nuevo", false) { vibrar(Toque.CLIC); cambiar(Tarjetas.Edicion()); elegidoEnImagen = -1 }
            }
            Text("La marca COCOTEANDO ATM va siempre en tu imagen, y siempre encima de lo que agregues.", fontSize = 12.sp, color = Jc.TextoSuave, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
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
                        android.widget.Toast.makeText(ctx, if (ok) "Guardada en tu galería (carpeta Cocoteando)." else "No pude guardarla. Intenta otra vez.", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}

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

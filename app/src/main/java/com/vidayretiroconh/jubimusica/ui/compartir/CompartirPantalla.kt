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
 * y un editor sencillo (fondo, neón y tamaño de letra). La marca va siempre.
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
    var edicion by remember { mutableStateOf(Tarjetas.Edicion()) }
    val escogidas = remember { mutableStateListOf<Int>().apply { if (lineas.isNotEmpty()) addAll(listOf(actual - 1, actual, actual + 1).filter { it in lineas.indices }) } }
    var escogiendo by remember { mutableStateOf(false) }
    var portada by remember { mutableStateOf<Bitmap?>(null) }
    var onda by remember { mutableStateOf<FloatArray?>(null) }
    var vistas by remember { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    var ocupado by remember { mutableStateOf(false) }
    val acento = Jc.Oro.toArgb()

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
    LaunchedEffect(disenos, edicion, formato, portada, onda, escogidas.toList()) {
        val d = datos()
        vistas = withContext(Dispatchers.Default) {
            disenos.map { Tarjetas.dibujar(ctx, it, d, edicion, formato.w / 2, formato.h / 2).asImageBitmap() }
        }
        if (elegido >= vistas.size) elegido = 0
    }

    fun final(): Bitmap = Tarjetas.dibujar(ctx, disenos[elegido.coerceIn(0, disenos.size - 1)], datos(), edicion, formato.w, formato.h)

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
            // la vista grande
            Box(Modifier.fillMaxWidth().padding(horizontal = 40.dp), contentAlignment = Alignment.Center) {
                val v = vistas.getOrNull(elegido)
                Box(Modifier.fillMaxWidth().aspectRatio(formato.w.toFloat() / formato.h).clip(RoundedCornerShape(18.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                    if (v != null) Image(v, "Vista previa", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    else CircularProgressIndicator(color = Jc.Oro)
                }
            }
            Spacer(Modifier.height(12.dp))
            // los 3 diseños de esta canción
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                disenos.forEachIndexed { i, dis ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { vibrar(Toque.CLIC); elegido = i }
                        .then(if (i == elegido) Modifier.border(2.dp, Jc.Oro, RoundedCornerShape(14.dp)) else Modifier).padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        val v = vistas.getOrNull(i)
                        Box(Modifier.fillMaxWidth().aspectRatio(formato.w.toFloat() / formato.h).clip(RoundedCornerShape(10.dp)).background(Color.Black)) {
                            if (v != null) Image(v, dis.nombre, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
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
                Tarjetas.Fondo.entries.forEach { f -> Ficha(f.nombre, edicion.fondo == f) { vibrar(Toque.CLIC); edicion = edicion.copy(fondo = f, color = if (f == Tarjetas.Fondo.AMBIENTE) acento else null) } }
            }
            Text("Detalles", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Ficha(if (edicion.neon) "✨ Neón: sí" else "Neón: no", edicion.neon) { vibrar(Toque.CLIC); edicion = edicion.copy(neon = !edicion.neon) }
                Ficha("Letra más chica", false) { vibrar(Toque.CLIC); edicion = edicion.copy(texto = (edicion.texto - .1f).coerceAtLeast(.7f)) }
                Ficha("Letra más grande", false) { vibrar(Toque.CLIC); edicion = edicion.copy(texto = (edicion.texto + .1f).coerceAtMost(1.4f)) }
            }
            Text("La marca COCOTEANDO ATM va siempre en tu imagen.", fontSize = 12.sp, color = Jc.TextoSuave, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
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

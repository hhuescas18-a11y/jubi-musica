package com.vidayretiroconh.jubimusica.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.data.InfoVideo
import com.vidayretiroconh.jubimusica.data.RecortarVideo
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.components.BotonOro
import com.vidayretiroconh.jubimusica.ui.components.DeslizadorOro
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.MediaEncuadrada
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.components.cristal
import com.vidayretiroconh.jubimusica.ui.components.sinMarca
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Proporción del encabezado de la carpeta (ancho / alto): la portada se acomoda pensando en él. */
const val PROPORCION_ENCABEZADO = 1.45f
const val MAX_VIDEO_MS = 10_000L
private const val MIN_VIDEO_MS = 1000L

/**
 * Editor de la portada: pellizcar para acercar o alejar, arrastrar para acomodar,
 * doble toque para alternar «Llenar» y «Completa». Si es video, se elige el momento (hasta 10 s).
 */
@Composable
fun PantallaPortada(vm: AppViewModel, id: String, uri: String, esVideo: Boolean) {
    val e by vm.biblioteca.collectAsState()
    val a by vm.ajustes.collectAsState()
    val preparando by vm.preparandoVideo.collectAsState()
    val ctx = LocalContext.current
    val vibrar = LocalVibrar.current
    val actual = e.apariencia(id)
    // ¿Es la portada que ya tiene? Entonces solo se acomoda (el video ya está recortado).
    val yaGuardada = uri == actual?.videoUri || uri == actual?.portadaUri
    val orgP by vm.organizacion.collectAsState()
    val (titulo, emoji, color) = datosCarpeta(id, e.carpetas.firstOrNull { it.id == id }, a, orgP.propias)

    var escala by remember { mutableFloatStateOf(if (yaGuardada) actual!!.escala else 1f) }
    var dx by remember { mutableFloatStateOf(if (yaGuardada) actual!!.despX else 0f) }
    var dy by remember { mutableFloatStateOf(if (yaGuardada) actual!!.despY else 0f) }
    var aspecto by remember { mutableFloatStateOf(16f / 9f) }
    var info by remember { mutableStateOf<InfoVideo?>(null) }
    var cuadros by remember { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    var inicio by remember { mutableLongStateOf(0L) }
    var fin by remember { mutableLongStateOf(MAX_VIDEO_MS) }
    // lo que se ve en la vista previa (se actualiza al soltar la tira, para no trabar el video)
    var inicioVista by remember { mutableLongStateOf(0L) }
    var finVista by remember { mutableLongStateOf(MAX_VIDEO_MS) }

    LaunchedEffect(uri) {
        withContext(Dispatchers.IO) {
            val u = Uri.parse(sinMarca(uri))
            if (esVideo) {
                val i = RecortarVideo.info(ctx, u)
                info = i
                if (i != null) {
                    aspecto = i.aspecto
                    val f = min(MAX_VIDEO_MS, i.duracionMs.coerceAtLeast(MIN_VIDEO_MS))
                    fin = f; finVista = if (yaGuardada) androidx.media3.common.C.TIME_END_OF_SOURCE else f
                    if (!yaGuardada) cuadros = RecortarVideo.cuadros(ctx, u, 10, i.duracionMs).map { it.asImageBitmap() }
                }
            } else runCatching {
                val op = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, op) }
                if (op.outWidth > 0 && op.outHeight > 0) aspecto = op.outWidth.toFloat() / op.outHeight
            }
        }
    }
    // «Completa»: la escala con la que se ve toda la foto o el video dentro del encabezado
    val completa = 1f / max(PROPORCION_ENCABEZADO / aspecto, aspecto / PROPORCION_ENCABEZADO)
    val minEscala = completa * .8f
    val foto = if (esVideo) actual?.portadaUri?.takeIf { yaGuardada } else uri
    val video = if (esVideo) uri else null

    fun guardar() {
        vibrar(Toque.EXITO)
        when {
            yaGuardada -> { vm.encuadreCarpeta(id, escala, dx, dy); vm.regresar() }
            esVideo -> vm.videoCarpeta(id, Uri.parse(uri), inicio, fin, escala, dx, dy) { ok -> if (ok) vm.regresar() }
            else -> { vm.fotoCarpeta(id, Uri.parse(uri), escala, dx, dy); vm.regresar() }
        }
    }
    BackHandler(enabled = preparando != null) { }

    Box(Modifier.fillMaxSize().background(Jc.Fondo)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 18.dp).padding(bottom = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 620.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.regresar() }) { Icon(Icons.Rounded.Close, "Cancelar", tint = Jc.Texto, modifier = Modifier.size(28.dp)) }
                    Text("Portada", fontFamily = Titulos, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, modifier = Modifier.weight(1f))
                    BotonOro("Guardar", Icons.Rounded.Check, Modifier.width(150.dp), habilitado = preparando == null) { guardar() }
                }
                Text(
                    "Pellizca para acercar o alejar y arrastra para acomodarla. Dos toques: llenar ↔ completa.",
                    fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave, modifier = Modifier.padding(vertical = 8.dp),
                )

                // ── Vista grande: así se ve el encabezado de la carpeta ──
                val forma = RoundedCornerShape(24.dp)
                Box(
                    Modifier.fillMaxWidth().aspectRatio(PROPORCION_ENCABEZADO).clip(forma)
                        .background(Brush.verticalGradient(listOf(color, color.copy(alpha = .35f), Jc.Fondo)))
                        .border(1.dp, Jc.BordeCristal, forma)
                        .pointerInput(minEscala) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                escala = (escala * zoom).coerceIn(minEscala, 4f)
                                dx = (dx + pan.x / size.width).coerceIn(-1f, 1f)
                                dy = (dy + pan.y / size.height).coerceIn(-1f, 1f)
                            }
                        }
                        .pointerInput(completa) {
                            detectTapGestures(onDoubleTap = {
                                vibrar(Toque.LIGERO)
                                escala = if (abs(escala - 1f) < .02f) completa else 1f; dx = 0f; dy = 0f
                            })
                        },
                ) {
                    MediaEncuadrada(foto, video, escala, dx, dy, Modifier.matchParentSize(), inicioVista, finVista)
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.Transparent, .55f to Color.Transparent, 1f to Color.Black.copy(alpha = .7f))))
                    Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                        Text(emoji, fontSize = 30.sp)
                        Text(titulo, fontFamily = Titulos, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // ── Vista chica: la tarjeta de Inicio ──
                    val formaT = RoundedCornerShape(18.dp)
                    Box(
                        Modifier.width(104.dp).aspectRatio(.92f).clip(formaT)
                            .background(Brush.linearGradient(listOf(color, color.copy(alpha = .4f), Jc.Fondo2)))
                            .border(1.dp, Jc.BordeCristal, formaT),
                    ) {
                        MediaEncuadrada(foto, video, escala, dx, dy, Modifier.matchParentSize(), inicioVista, finVista)
                        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .8f)))))
                        Text(titulo, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Así se verá en Inicio", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
                        Text(
                            if (esVideo) "El video se repite solo, en silencio, sin interrumpir tu música." else "La foto se guarda en tu carpeta de música.",
                            fontSize = 12.sp, lineHeight = 16.sp, color = Jc.TextoSuave,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                TituloHoja(if (abs(escala - 1f) < .02f) "Tamaño: llena el recuadro" else if (escala < 1f) "Tamaño: ${(escala * 100).roundToInt()} % (se ve más completa)" else "Tamaño: ${(escala * 100).roundToInt()} % (acercada)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipElegir("Llenar", abs(escala - 1f) < .02f && dx == 0f && dy == 0f, Modifier.weight(1f)) { vibrar(Toque.LIGERO); escala = 1f; dx = 0f; dy = 0f }
                    ChipElegir("Completa", abs(escala - completa) < .02f, Modifier.weight(1f)) { vibrar(Toque.LIGERO); escala = completa; dx = 0f; dy = 0f }
                    ChipElegir("Centrar", false, Modifier.weight(1f)) { vibrar(Toque.LIGERO); dx = 0f; dy = 0f }
                }
                DeslizadorOro(escala, minEscala..4f) { v -> escala = v }

                // ── El momento del video ──
                val i = info
                if (esVideo && !yaGuardada && i != null) {
                    Spacer(Modifier.height(14.dp))
                    TituloHoja("Elige el momento (hasta 10 segundos)")
                    TiraRecorte(
                        duracionMs = i.duracionMs, inicioMs = inicio, finMs = fin, cuadros = cuadros,
                        alMover = { a0, b0 -> inicio = a0; fin = b0 },
                        alSoltar = { inicioVista = inicio; finVista = fin; vibrar(Toque.LIGERO) },
                    )
                    Text(
                        "${segundos(inicio)}  →  ${segundos(fin)}   ·   ${"%.1f".format((fin - inicio) / 1000f)} s",
                        fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro, modifier = Modifier.padding(top = 8.dp),
                    )
                    Text(
                        "Arrastra la ventana para escoger el momento; jala sus orillas para hacerlo más corto. Se guarda sin sonido y ligero.",
                        fontSize = 12.sp, lineHeight = 16.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }

        // ── Trabajando: el celular recorta el video ──
        preparando?.let { p ->
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .72f)).pointerInput(Unit) { detectTapGestures { } }, contentAlignment = Alignment.Center) {
                Column(Modifier.cristal(RoundedCornerShape(26.dp), activo = true).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val acento = Jc.Oro
                    Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.matchParentSize()) {
                            val g = 7.dp.toPx()
                            drawCircle(Color.White.copy(alpha = .12f), size.minDimension / 2 - g / 2, style = Stroke(g))
                            drawArc(acento, -90f, 360f * p, false, Offset(g / 2, g / 2), Size(size.width - g, size.height - g), style = Stroke(g, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                        }
                        Text("${(p * 100).roundToInt()} %", fontFamily = Titulos, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Preparando tu video…", fontFamily = Titulos, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
                    Text("Lo hace tu celular, sin internet.", fontSize = 13.sp, color = Jc.TextoSuave, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

private fun segundos(ms: Long): String {
    val s = ms / 1000f
    val m = (s / 60).toInt()
    return "%d:%04.1f".format(m, s - m * 60)
}

/** Tira de cuadros del video con una ventana (máximo 10 s) que se arrastra y se estira. */
@Composable
private fun TiraRecorte(
    duracionMs: Long, inicioMs: Long, finMs: Long, cuadros: List<ImageBitmap>,
    alMover: (Long, Long) -> Unit, alSoltar: () -> Unit,
) {
    val acento = Jc.Oro
    val claro = Jc.OroClaro
    val ini by rememberUpdatedState(inicioMs)
    val fn by rememberUpdatedState(finMs)
    val dur = duracionMs.coerceAtLeast(MIN_VIDEO_MS)
    Canvas(
        Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF111116))
            .pointerInput(dur) {
                awaitEachGesture {
                    val abajo = awaitFirstDown()
                    val w = size.width.toFloat()
                    fun msEn(x: Float) = (x / w * dur).toLong()
                    val xa = ini.toFloat() / dur * w; val xb = fn.toFloat() / dur * w
                    val margen = 22.dp.toPx()
                    // 0 = mover ventana · 1 = orilla izquierda · 2 = orilla derecha
                    val modo = when {
                        abs(abajo.position.x - xa) < margen -> 1
                        abs(abajo.position.x - xb) < margen -> 2
                        else -> 0
                    }
                    if (modo == 0 && (abajo.position.x < xa || abajo.position.x > xb)) {
                        // tocar fuera: la ventana brinca ahí
                        val largo = fn - ini
                        val a0 = (msEn(abajo.position.x) - largo / 2).coerceIn(0L, dur - largo)
                        alMover(a0, a0 + largo)
                    }
                    var ultimo = abajo.position.x
                    do {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.first()
                        val d = msEn(ch.position.x) - msEn(ultimo)
                        ultimo = ch.position.x
                        when (modo) {
                            0 -> { val largo = fn - ini; val a0 = (ini + d).coerceIn(0L, dur - largo); alMover(a0, a0 + largo) }
                            1 -> { val a0 = (ini + d).coerceIn(max(0L, fn - MAX_VIDEO_MS), fn - MIN_VIDEO_MS); alMover(a0, fn) }
                            2 -> { val b0 = (fn + d).coerceIn(ini + MIN_VIDEO_MS, min(dur, ini + MAX_VIDEO_MS)); alMover(ini, b0) }
                        }
                        ch.consume()
                    } while (ev.changes.any { it.pressed })
                    alSoltar()
                }
            },
    ) {
        val w = size.width; val h = size.height
        if (cuadros.isNotEmpty()) {
            val ancho = w / cuadros.size
            cuadros.forEachIndexed { k, img ->
                // cada cuadro recortado al centro para llenar su espacio
                val prop = ancho / h
                val srcW: Int; val srcH: Int
                if (img.width.toFloat() / img.height > prop) { srcH = img.height; srcW = (img.height * prop).toInt().coerceAtLeast(1) }
                else { srcW = img.width; srcH = (img.width / prop).toInt().coerceAtLeast(1) }
                drawImage(
                    img, IntOffset((img.width - srcW) / 2, (img.height - srcH) / 2), IntSize(srcW, srcH),
                    IntOffset((k * ancho).toInt(), 0), IntSize(ancho.toInt() + 1, h.toInt()),
                )
            }
        }
        val xa = inicioMs.toFloat() / dur * w; val xb = finMs.toFloat() / dur * w
        drawRect(Color.Black.copy(alpha = .62f), Offset.Zero, Size(xa, h))
        drawRect(Color.Black.copy(alpha = .62f), Offset(xb, 0f), Size(w - xb, h))
        val g = 3.dp.toPx()
        drawRoundRect(acento, Offset(xa + g / 2, g / 2), Size(xb - xa - g, h - g), CornerRadius(10.dp.toPx()), style = Stroke(g))
        // agarraderas
        listOf(xa, xb).forEach { x ->
            drawRoundRect(claro, Offset(x - 4.dp.toPx(), h * .25f), Size(8.dp.toPx(), h * .5f), CornerRadius(4.dp.toPx()))
        }
    }
}

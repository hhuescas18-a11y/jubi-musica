package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.data.Ajustes
import com.vidayretiroconh.jubimusica.data.ColorEfecto
import com.vidayretiroconh.jubimusica.data.Efecto
import com.vidayretiroconh.jubimusica.data.Escena
import com.vidayretiroconh.jubimusica.data.Resalte
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.components.BordeOro
import com.vidayretiroconh.jubimusica.ui.components.DeslizadorOro
import com.vidayretiroconh.jubimusica.ui.components.FondoMusical
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.components.fraseEfecto
import com.vidayretiroconh.jubimusica.ui.components.nombreEfecto
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun TituloHoja(t: String) = Text(t, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro, modifier = Modifier.padding(bottom = 4.dp))

@Composable
private fun Explica(t: String) = Text(t, fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp))

// ───────────────────────── hoja «Vista» del reproductor ─────────────────────────

@Composable
fun HojaEscenas(a: Ajustes, horizontal: Boolean, esVideo: Boolean, vm: AppViewModel) {
    val vibrar = LocalVibrar.current
    val elegida = if (horizontal) a.escenaHorizontal else a.escenaVertical
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp)) {
            Text("Vista", fontFamily = Titulos, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
            Text(
                if (horizontal) "Se guarda para cuando tengas el celular acostado." else "Se guarda para cuando tengas el celular de pie.",
                fontSize = 13.sp, color = Jc.TextoSuave,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Escena.entries.forEach { esc ->
                    MiniaturaEscena(esc, horizontal, esc == elegida, a, esVideo, Modifier.weight(1f)) {
                        vibrar(Toque.LIGERO)
                        vm.cambiarAjustes { if (horizontal) it.copy(escenaHorizontal = esc) else it.copy(escenaVertical = esc) }
                    }
                }
            }
            when {
                elegida == Escena.VIDEO_LETRA -> { Spacer(Modifier.height(18.dp)); OpcionesVideoLetra(a, horizontal, vm) }
                esVideo && (elegida == Escena.SOLO_VIDEO || elegida == Escena.SUBTITULO) -> { Spacer(Modifier.height(18.dp)); OpcionesTamanoVideo(a, horizontal, vm) }
            }
            if (elegida != Escena.SOLO_VIDEO) { Separacion(); PanelResalte(a, vm) }
            Separacion()
            PanelEfectos(a, vm)
            if (esVideo) { Separacion(); PanelLuz(a, vm) }
            if (esVideo) Text("Tip: pellizca el video con dos dedos para acercarlo a tu gusto.", fontSize = 12.sp, color = Jc.Oro, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

@Composable
private fun Separacion() = Box(Modifier.padding(vertical = 18.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .07f)))

/** Video y letra: cuánto espacio se lleva el video. */
@Composable
fun OpcionesVideoLetra(a: Ajustes, horizontal: Boolean, vm: AppViewModel) {
    val vibrar = LocalVibrar.current
    if (horizontal) {
        TituloHoja("Espacio para el video: ${(a.videoHorizontal * 100).roundToInt()} %")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(.5f to "50 / 50", .6f to "60 / 40", .7f to "70 / 30").forEach { (p, t) ->
                ChipElegir(t, abs(a.videoHorizontal - p) < .01f, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(videoHorizontal = p) } }
            }
        }
        DeslizadorOro(a.videoHorizontal, .4f..0.75f, pasos = 7) { v -> vm.cambiarAjustes { it.copy(videoHorizontal = v) } }
        Spacer(Modifier.height(6.dp))
        TituloHoja("La letra va del lado…")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChipElegir("Izquierdo", a.letraIzquierda, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(letraIzquierda = true) } }
            ChipElegir("Derecho", !a.letraIzquierda, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(letraIzquierda = false) } }
        }
    } else {
        TituloHoja(
            when {
                a.videoVertical <= 0f -> "Tamaño del video: automático"
                a.videoVertical < .3f -> "Tamaño del video: chico (más letra)"
                else -> "Tamaño del video: ${(a.videoVertical * 100).roundToInt()} % de la pantalla"
            },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(.2f to "Chico", 0f to "Auto", .4f to "40 %", .6f to "60 %", .75f to "75 %", .9f to "90 %").forEach { (p, t) ->
                ChipElegir(t, abs(a.videoVertical - p) < .01f, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(videoVertical = p) } }
            }
        }
        if (a.videoVertical > 0f) DeslizadorOro(a.videoVertical, .2f..0.9f, pasos = 14) { v -> vm.cambiarAjustes { it.copy(videoVertical = v) } }
        Explica(
            when {
                a.videoVertical <= 0f -> "«Auto»: el video usa todo el ancho y el resto es para la letra."
                a.videoVertical < .3f -> "«Chico»: el video se hace más pequeño para que veas más letra."
                a.videoVertical >= .7f -> "Con el video tan grande, la letra se acomoda sola: siempre verás 3 líneas, la que ya pasó, la que se canta en medio y la que sigue."
                else -> "Con más espacio, el video llena su recuadro recortando un poco los lados (como TikTok). La línea que se canta siempre queda en medio."
            },
        )
    }
}

/** Solo video y Con subtítulo: del tamaño justo hasta cubrir toda la pantalla. */
@Composable
fun OpcionesTamanoVideo(a: Ajustes, horizontal: Boolean, vm: AppViewModel) {
    val vibrar = LocalVibrar.current
    val v = if (horizontal) a.videoSoloH else a.videoSoloV
    fun poner(x: Float) = vm.cambiarAjustes { if (horizontal) it.copy(videoSoloH = x) else it.copy(videoSoloV = x) }
    TituloHoja(if (v <= 0f) "Tamaño del video: ajustado (se ve completo)" else "Tamaño del video: ${(v * 100).roundToInt()} % de la pantalla")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0f to "Ajustar", .5f to "50 %", .75f to "75 %", 1f to "100 %").forEach { (p, t) ->
            ChipElegir(t, abs(v - p) < .01f, Modifier.weight(1f)) { vibrar(if (p == 1f) Toque.TOPE else Toque.LIGERO); poner(p) }
        }
    }
    DeslizadorOro(if (v <= 0f) .3f else v, .3f..1f, pasos = 14) { x -> poner(x) }
    Explica(
        if (v >= .99f) "100 %: el video cubre absolutamente toda la pantalla. Para lograrlo recorta un poco las orillas del video."
        else if (v <= 0f) "«Ajustar»: ves el video completo, sin recortar nada. Mueve la barra para hacerlo más grande."
        else "Entre más grande, más recorta las orillas para llenar el espacio. Si el video ya era más grande que el porcentaje, se queda completo.",
    )
}

// ───────────────────────── resaltar la línea que se canta ─────────────────────────

fun nombreResalte(r: Resalte) = when (r) {
    Resalte.NINGUNO -> "Ninguno"; Resalte.SOMBRA -> "Sombra"; Resalte.CAPSULA -> "Cápsula"; Resalte.RESPLANDOR -> "Resplandor"
}

@Composable
fun PanelResalte(a: Ajustes, vm: AppViewModel) {
    val vibrar = LocalVibrar.current
    TituloHoja("Resaltar la línea que se canta")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Resalte.entries.forEach { r ->
            val elegido = a.resalte == r
            val forma = RoundedCornerShape(14.dp)
            val acento = Jc.Oro
            val claro = Jc.OroClaro
            Column(
                Modifier.weight(1f).clip(forma).background(if (elegido) Jc.Oro.copy(alpha = .14f) else Jc.Cristal)
                    .border(if (elegido) 1.5.dp else 1.dp, if (elegido) BordeOro else Brush.linearGradient(listOf(Jc.BordeCristal, Jc.BordeCristal)), forma)
                    .clickable { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(resalte = r) } }.padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(1.3f).clip(RoundedCornerShape(9.dp)).background(Color(0xFF0E0F14))) {
                    val w = size.width; val h = size.height
                    val y = h * .5f
                    dibujarResalte(r, a.resalteFuerza.coerceAtLeast(.5f), Offset(w * .08f, y - h * .13f), Size(w * .84f, h * .26f), acento, w)
                    drawRoundRect(Color.White.copy(alpha = .3f), Offset(w * .22f, h * .2f), Size(w * .56f, h * .05f), CornerRadius(4f))
                    drawRoundRect(claro, Offset(w * .16f, y - h * .04f), Size(w * .68f, h * .08f), CornerRadius(4f))
                    drawRoundRect(Color.White.copy(alpha = .45f), Offset(w * .26f, h * .75f), Size(w * .48f, h * .05f), CornerRadius(4f))
                }
                Spacer(Modifier.height(5.dp))
                Text(nombreResalte(r), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (elegido) Jc.OroClaro else Jc.Texto, maxLines = 1)
            }
        }
    }
    if (a.resalte != Resalte.NINGUNO) {
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Fuerza", fontSize = 13.sp, color = Jc.TextoSuave, modifier = Modifier.width(60.dp))
            DeslizadorOro(a.resalteFuerza, .2f..1f, Modifier.weight(1f), pasos = 8) { v -> vm.cambiarAjustes { it.copy(resalteFuerza = v) } }
            Text("${(a.resalteFuerza * 100).roundToInt()} %", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro, modifier = Modifier.width(48.dp), textAlign = TextAlign.End)
        }
    }
    Explica(
        when (a.resalte) {
            Resalte.NINGUNO -> "La línea solo cambia de color y crece un poco."
            Resalte.SOMBRA -> "Una franja de sombra suave detrás de la línea: se lee perfecto aunque el video sea muy claro."
            Resalte.CAPSULA -> "Una cápsula de cristal oscuro abraza la línea que se canta."
            Resalte.RESPLANDOR -> "Un brillo de tu color detrás de la línea, como luz de escenario."
        },
    )
}

/** Dibuja el fondo que resalta una línea (se usa en la letra, el subtítulo y la vista previa). */
fun DrawScope.dibujarResalte(r: Resalte, fuerza: Float, pos: Offset, tam: Size, acento: Color, anchoTotal: Float = size.width) {
    val f = fuerza.coerceIn(0f, 1f)
    when (r) {
        Resalte.NINGUNO -> Unit
        Resalte.SOMBRA -> {
            // sombra ovalada y muy difuminada: oscurece detrás de la línea sin orillas duras
            val c = Offset(pos.x + tam.width / 2, pos.y + tam.height / 2)
            val rx = tam.width * .58f; val ry = tam.height * 1.05f
            withTransform({ scale(rx / ry, 1f, c) }) {
                drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = .82f * f), Color.Black.copy(alpha = .55f * f), Color.Transparent), c, ry), ry, c)
            }
        }
        Resalte.CAPSULA -> {
            val rad = CornerRadius(tam.height * .5f)
            drawRoundRect(Color.Black.copy(alpha = .62f * f + .1f), pos, tam, rad)
            drawRoundRect(Color.White.copy(alpha = .16f * f), pos, tam, rad, style = Stroke(1.2f * density))
        }
        Resalte.RESPLANDOR -> {
            val c = Offset(pos.x + tam.width / 2, pos.y + tam.height / 2)
            val rx = tam.width * .62f; val ry = tam.height * 1.3f
            withTransform({ scale(rx / ry, 1f, c) }) {
                drawCircle(Brush.radialGradient(listOf(acento.copy(alpha = .5f * f), acento.copy(alpha = .2f * f), Color.Transparent), c, ry), ry, c)
            }
            drawRoundRect(Color.Black.copy(alpha = .25f * f), pos, tam, CornerRadius(tam.height * .5f))
        }
    }
}

// ───────────────────────── efectos con la música ─────────────────────────

/**
 * Cuántas canciones ya tienen su ADN (el estudio de golpes, bajo, voz y platillos que mueve los efectos).
 * Solo sale mientras falten: cuando todas están listas, no estorba.
 */
@Composable
fun AvanceAdn(vm: AppViewModel) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val e by vm.biblioteca.collectAsState()
    val av by com.vidayretiroconh.jubimusica.data.ServicioAdn.avance.collectAsState()
    LaunchedEffect(e.canciones.size) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.vidayretiroconh.jubimusica.data.ServicioAdn.contar(ctx, e.canciones.map { it.id })
        }
    }
    if (av.total == 0 || av.listas >= av.total) return
    Column(
        Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(16.dp)).background(Jc.Cristal)
            .border(1.dp, Jc.BordeCristal, RoundedCornerShape(16.dp)).padding(12.dp),
    ) {
        Text("🧬 ADN listo en ${av.listas} de ${av.total} canciones", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
        Spacer(Modifier.height(6.dp))
        androidx.compose.material3.LinearProgressIndicator(
            progress = { av.listas / av.total.toFloat() }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = Jc.Oro, trackColor = Color.White.copy(alpha = .12f),
        )
        Text(
            if (av.estudiando && av.actual.isNotBlank()) "Estudiando «${av.actual}»… Las demás siguen solas, aunque cierres la app."
            else "Se estudian solas en segundo plano, aunque cierres la app. La que pongas se estudia al momento.",
            fontSize = 12.sp, lineHeight = 16.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp), maxLines = 3,
        )
    }
}

@Composable
fun PanelEfectos(a: Ajustes, vm: AppViewModel) {
    val vibrar = LocalVibrar.current
    TituloHoja("Efecto con la música")
    Text("Cada uno escucha la canción de verdad y late justo con el bombo y la tarola, ya sincronizado con tu bocina o tus audífonos Bluetooth.", fontSize = 12.sp, color = Jc.TextoSuave, modifier = Modifier.padding(bottom = 10.dp))
    AvanceAdn(vm)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columnas = if (maxWidth > 520.dp) 3 else 2
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Efecto.disponibles.chunked(columnas).forEach { fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    fila.forEach { e ->
                        TarjetaEfecto(e, a, a.efecto == e, Modifier.weight(1f)) {
                            vibrar(Toque.CLIC); vm.cambiarAjustes { it.copy(efecto = e) }
                        }
                    }
                    repeat(columnas - fila.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    Text(fraseEfecto(a.efecto), fontSize = 13.sp, lineHeight = 18.sp, color = Jc.Texto, modifier = Modifier.padding(top = 10.dp))
    if (a.efecto != Efecto.NINGUNO) {
        Spacer(Modifier.height(14.dp))
        TituloHoja("Intensidad visual: ${(a.intensidadEfecto * 100).roundToInt()} %")
        DeslizadorOro(a.intensidadEfecto, .1f..1f, pasos = 18) { v -> vm.cambiarAjustes { it.copy(intensidadEfecto = v) } }
        Row(Modifier.fillMaxWidth()) {
            Text("Sutil", fontSize = 11.sp, color = Jc.TextoSuave, modifier = Modifier.weight(1f))
            Text("Al máximo", fontSize = 11.sp, color = Jc.TextoSuave)
        }
        Spacer(Modifier.height(10.dp))
        val ctxG = androidx.compose.ui.platform.LocalContext.current
        val gama = remember { com.vidayretiroconh.jubimusica.ui.components.GamaCelular.de(ctxG) }
        TituloHoja("Calidad del efecto")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "Auto", 1 to "Máxima", 2 to "Ahorro").forEach { (n, t) ->
                ChipElegir(t, a.calidadEfecto == n, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(calidadEfecto = n) } }
            }
        }
        Text(
            when (a.calidadEfecto) {
                1 -> "Siempre a resolución completa, lo más nítido. Gasta un poco más de batería."
                2 -> "Se pinta más chico y se amplía suave: dura más la batería."
                else -> "Tu celular es de gama ${gama.nombre}: " + (if (gama.escala >= 1f) "se pinta a resolución completa, nítido." else "se pinta al ${(gama.escala * 100).roundToInt()} % y se amplía suave.") +
                    " Si se calienta o activas el ahorro de batería, baja solito."
            },
            fontSize = 12.sp, lineHeight = 16.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
        )
        TituloHoja("Colores del efecto")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(ColorEfecto.ACENTO to "Tu color", ColorEfecto.DUO to "Dúo", ColorEfecto.ARCOIRIS to "Arcoíris").forEach { (m, t) ->
                ChipColorEfecto(m, t, a.colorEfecto == m, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(colorEfecto = m) } }
            }
        }
    }
}

@Composable
private fun TarjetaEfecto(e: Efecto, a: Ajustes, elegido: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val forma = RoundedCornerShape(18.dp)
    val escala by animateFloatAsState(if (elegido) 1f else .965f, tween(260), label = "esc")
    val borde by animateColorAsState(if (elegido) Jc.OroClaro else Jc.BordeCristal, tween(260), label = "borde")
    Box(
        modifier.graphicsLayer { scaleX = escala; scaleY = escala }.aspectRatio(1.3f).clip(forma)
            .background(Brush.verticalGradient(listOf(Color(0xFF0B0C12), Color(0xFF050507))))
            .border(if (elegido) 2.dp else 1.dp, if (elegido) BordeOro else Brush.linearGradient(listOf(borde, borde)), forma)
            .clickable(onClick = onClick),
    ) {
        if (e == Efecto.NINGUNO) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width; val h = size.height
                listOf(.3f to .5f, .42f to .7f, .56f to .62f, .7f to .45f).forEachIndexed { i, (y, l) ->
                    drawRoundRect(if (i == 2) Color.White.copy(alpha = .85f) else Color.White.copy(alpha = .25f), Offset(w * (1 - l) / 2, h * y), Size(w * l, h * .045f), CornerRadius(4f))
                }
            }
        } else {
            FondoMusical(e, true, Modifier.matchParentSize(), intensidad = a.intensidadEfecto.coerceAtLeast(.45f), modoColor = a.colorEfecto, demo = true)
        }
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.Transparent, .62f to Color.Transparent, 1f to Color.Black.copy(alpha = .75f))))
        Text(
            nombreEfecto(e), fontFamily = Titulos, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            color = if (elegido) Jc.OroClaro else Color.White, modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 7.dp),
        )
        if (elegido) Box(
            Modifier.align(Alignment.TopEnd).padding(7.dp).size(22.dp).clip(CircleShape).background(Jc.Dorado),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Check, null, tint = Jc.sobre(Jc.Oro), modifier = Modifier.size(15.dp)) }
    }
}

@Composable
private fun ChipColorEfecto(m: ColorEfecto, texto: String, elegido: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    val acento = Jc.Oro
    var t by remember { mutableFloatStateOf(0f) }
    if (m == ColorEfecto.ARCOIRIS) LaunchedEffect(Unit) { while (true) withFrameNanos { t = it / 1e9f } }
    Row(
        modifier.heightIn(min = 44.dp).clip(forma)
            .background(if (elegido) Jc.Oro.copy(alpha = .16f) else Jc.Cristal)
            .border(if (elegido) 1.5.dp else 1.dp, if (elegido) BordeOro else Brush.linearGradient(listOf(Jc.BordeCristal, Jc.BordeCristal)), forma)
            .clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.size(18.dp)) {
            val cols = when (m) {
                ColorEfecto.ACENTO -> listOf(acento, lerp(acento, Color.White, .4f))
                ColorEfecto.DUO -> listOf(acento, Color(0xFF3D9BE0))
                ColorEfecto.ARCOIRIS -> List(4) { Color.hsv((t * 40f + it * 90f) % 360f, .65f, 1f) }
            }
            drawCircle(Brush.sweepGradient(cols + cols.first()))
        }
        Spacer(Modifier.width(6.dp))
        Text(texto, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (elegido) Jc.OroClaro else Jc.Texto, maxLines = 1)
    }
}

// ───────────────────────── luz ambiental ─────────────────────────

@Composable
fun PanelLuz(a: Ajustes, vm: AppViewModel) {
    val vibrar = LocalVibrar.current
    TituloHoja(if (a.luzAmbiental) "Luz ambiental: ${(a.luzIntensidad * 100).roundToInt()} %" else "Luz ambiental: apagada")
    Row(verticalAlignment = Alignment.CenterVertically) {
        VistaPreviaLuz(a.luzIntensidad, Modifier.width(120.dp).aspectRatio(1.5f))
        Spacer(Modifier.width(12.dp))
        Text(
            "Lo negro alrededor del video se ilumina con los colores de sus orillas, en vivo, como las pantallas con luz trasera. Se nota más cuando el video no llena la pantalla.",
            fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0f to "Apagada", .45f to "Suave", .8f to "Viva", 1f to "Máxima").forEach { (p, t) ->
            ChipElegir(t, abs(a.luzIntensidad - p) < .01f, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(luzIntensidad = p) } }
        }
    }
    DeslizadorOro(a.luzIntensidad, 0f..1f, pasos = 20) { v -> vm.cambiarAjustes { it.copy(luzIntensidad = v) } }
}

/** Mini demostración: un video que cambia de color y su luz derramándose alrededor. */
@Composable
private fun VistaPreviaLuz(intensidad: Float, modifier: Modifier) {
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { t = it / 1e9f } }
    Canvas(modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF050507))) {
        val w = size.width; val h = size.height
        val izq = Color.hsv((t * 30f) % 360f, .8f, 1f)
        val der = Color.hsv((t * 30f + 140f) % 360f, .8f, 1f)
        val k = intensidad.coerceIn(0f, 1f)
        drawRect(Brush.horizontalGradient(listOf(izq.copy(alpha = .75f * k), Color.Transparent, Color.Transparent, der.copy(alpha = .75f * k))))
        val vw = w * .62f; val vh = vw * 9f / 16f
        val x = (w - vw) / 2; val y = (h - vh) / 2
        drawRect(Brush.horizontalGradient(listOf(izq, lerp(izq, der, .5f), der), x, x + vw), Offset(x, y), Size(vw, vh))
        drawRect(Color.Black.copy(alpha = .15f), Offset(x, y), Size(vw, vh))
        val tri = Path().apply { moveTo(w / 2 - 6f, h / 2 - 9f); lineTo(w / 2 + 9f, h / 2); lineTo(w / 2 - 6f, h / 2 + 9f); close() }
        drawPath(tri, Color.White.copy(alpha = .9f))
    }
}

// ───────────────────────── piezas comunes ─────────────────────────

@Composable
fun ChipElegir(texto: String, elegido: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    Box(
        modifier.heightIn(min = 44.dp).clip(forma)
            .background(if (elegido) Jc.Dorado else Brush.linearGradient(listOf(Jc.Cristal, Jc.Cristal)))
            .border(1.dp, if (elegido) Brush.linearGradient(listOf(Jc.OroClaro, Jc.Oro)) else Brush.linearGradient(listOf(Jc.BordeCristal, Jc.BordeCristal)), forma)
            .clickable(onClick = onClick).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) { Text(texto, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (elegido) Jc.sobre(Jc.Oro) else Jc.Texto, maxLines = 1, textAlign = TextAlign.Center) }
}

/** Dibujo pequeño de cada escena (cómo se verá). */
@Composable
fun MiniaturaEscena(esc: Escena, horizontal: Boolean, elegida: Boolean, a: Ajustes, esVideo: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    val acento = Jc.Oro
    val acentoClaro = Jc.OroClaro
    Column(
        modifier.clip(forma).background(if (elegida) Jc.Oro.copy(alpha = .14f) else Jc.Cristal)
            .border(if (elegida) 1.5.dp else 1.dp, if (elegida) BordeOro else Brush.linearGradient(listOf(Jc.BordeCristal, Jc.BordeCristal)), forma)
            .clickable(onClick = onClick).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(if (horizontal) 1.7f else .56f)) {
            dibujarEscena(esc, horizontal, a, acento, acentoClaro)
        }
        Spacer(Modifier.height(6.dp))
        Text(nombreEscena(esc, esVideo), fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold, color = if (elegida) Jc.OroClaro else Jc.Texto, textAlign = TextAlign.Center, maxLines = 2)
    }
}

fun DrawScope.dibujarEscena(esc: Escena, horizontal: Boolean, a: Ajustes, acento: Color, acentoClaro: Color) {
    val w = size.width; val h = size.height
    val marco = CornerRadius(w * .08f)
    drawRoundRect(Color(0xFF07070A), cornerRadius = marco)
    drawRoundRect(acento.copy(alpha = .45f), cornerRadius = marco, style = Stroke(1.5f))
    val videoColor = Color(0xFF3D6FE0).copy(alpha = .9f)
    fun video(x: Float, y: Float, ww: Float, hh: Float) {
        drawRoundRect(videoColor, Offset(x, y), Size(ww, hh), CornerRadius(5f))
        val cx = x + ww / 2; val cy = y + hh / 2; val t = minOf(ww, hh) * .16f
        val p = Path().apply { moveTo(cx - t * .6f, cy - t); lineTo(cx + t, cy); lineTo(cx - t * .6f, cy + t); close() }
        drawPath(p, Color.White.copy(alpha = .85f))
    }
    fun lineas(x: Float, y: Float, ww: Float, hh: Float, n: Int = 6) {
        val paso = hh / (n + 1)
        for (k in 1..n) {
            val largo = ww * listOf(.7f, .55f, .9f, .65f, .5f, .75f, .6f, .8f)[(k - 1) % 8]
            val actual = k == (n + 1) / 2
            drawRoundRect(
                if (actual) acentoClaro else Color.White.copy(alpha = .38f),
                Offset(x + (ww - largo) / 2, y + paso * k - (if (actual) 3f else 2f)), Size(largo, if (actual) 5.5f else 3.5f), CornerRadius(3f),
            )
        }
    }
    val m = w * .06f
    // tamaño del video en Solo video / Con subtítulo
    fun videoSolo() {
        if (horizontal) {
            val nat = (h - 2 * m) * 16f / 9f
            val ww = max(nat, (w - 2 * m) * a.videoSoloH).coerceAtMost(w - 2 * m)
            video((w - ww) / 2, m, ww, h - 2 * m)
        } else {
            val nat = (w - 2 * m) * 9f / 16f
            val hh = max(nat, (h - 2 * m) * a.videoSoloV).coerceAtMost(h - 2 * m)
            video(m, (h - hh) / 2, w - 2 * m, hh)
        }
    }
    when (esc) {
        Escena.SOLO_VIDEO -> videoSolo()
        Escena.SUBTITULO -> {
            videoSolo()
            drawRoundRect(Color.Black.copy(alpha = .65f), Offset(w * .16f, h * .78f), Size(w * .68f, h * .07f), CornerRadius(5f))
            drawRoundRect(acentoClaro, Offset(w * .22f, h * .805f), Size(w * .56f, 4.5f), CornerRadius(3f))
        }
        Escena.SOLO_LETRA -> {
            drawRoundRect(videoColor.copy(alpha = .18f), Offset(m, m), Size(w - 2 * m, h - 2 * m), CornerRadius(5f))
            lineas(m * 2, m, w - 4 * m, h - 2 * m, if (horizontal) 5 else 9)
        }
        Escena.VIDEO_LETRA -> if (horizontal) {
            val pv = a.videoHorizontal.coerceIn(.4f, .75f)
            val vw = (w - 2 * m) * pv
            if (a.letraIzquierda) {
                lineas(m, m, w - 2 * m - vw - m / 2, h - 2 * m, 5); video(w - m - vw + m / 2, m, vw - m / 2, h - 2 * m)
            } else {
                video(m, m, vw - m / 2, h - 2 * m); lineas(m + vw + m / 2, m, w - 2 * m - vw - m / 2, h - 2 * m, 5)
            }
        } else {
            val vh = if (a.videoVertical <= 0f) (w - 2 * m) * 9f / 16f else (h - 2 * m) * a.videoVertical
            video(m, m, w - 2 * m, vh)
            lineas(m, m + vh, w - 2 * m, h - 2 * m - vh, if (a.videoVertical >= .7f) 3 else 7)
        }
    }
}

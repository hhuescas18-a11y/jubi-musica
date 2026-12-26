@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.R
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.Pantalla
import com.vidayretiroconh.jubimusica.ui.components.Portada
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.sin

/**
 * La tele de Cocoteando: una tele de verdad (marco brillante, antenas, bocina y patitas) con la PLAYA viva de fondo
 * (el cielo cambia con la hora: día, atardecer o noche). Adentro va todo acomodado: tu saludo, tus canciones,
 * tu ambiente, la canción con ⏮ ▶ ⏭ y abajo los 3 botones (buscar, agregar, ajustes) solo con su ícono.
 * Si nunca has escuchado nada, en la pantalla sale la portada de Cocoteando ATM en la playa.
 */
@Composable
fun TeleInicio(vm: AppViewModel, saludo: String, cuantas: Int, alAgregar: () -> Unit) {
    val r by vm.repro.collectAsState()
    val seguir by vm.seguir.collectAsState()
    val e by vm.biblioteca.collectAsState()
    val c = r.cancion ?: seguir?.let { u -> e.canciones.firstOrNull { it.id == u.id } }
    val pal = Jc.paleta
    val hora = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val momento = when (hora) { in 6..16 -> 0; in 17..19 -> 1; else -> 2 }   // día, atardecer, noche
    val anim = rememberInfiniteTransition(label = "playa")
    val t by anim.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart), label = "t")
    // dónde quedó cada cosa, para que el sol o la luna salgan en el hueco libre y nunca detrás de un texto o del ambiente
    var pantallaRaiz by remember { mutableStateOf(Offset.Zero) }
    var textosIzq by remember { mutableFloatStateOf(0f) }
    var anchoSaludo by remember { mutableFloatStateOf(0f) }
    var anchoCuenta by remember { mutableFloatStateOf(0f) }
    var cajaAmbiente by remember { mutableStateOf(Rect.Zero) }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // antenas de conejo: base redonda y dos varillas con tramos (como las teles de los 90)
        Canvas(Modifier.fillMaxWidth().height(46.dp)) {
            val cx = size.width / 2; val y = size.height
            val metal = Brush.linearGradient(listOf(Color(0xFFE8E4EE), Color(0xFF8F8A99), Color(0xFFD6D1DE)))
            fun varilla(fin: Offset) {
                val ini = Offset(cx, y - 10.dp.toPx())
                drawLine(Color(0xFF6E6878), ini, fin, 3.2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(metal, ini, fin, 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                // los tramos que se estiran
                for (k in 1..3) { val f = k / 4f; val p = Offset(ini.x + (fin.x - ini.x) * f, ini.y + (fin.y - ini.y) * f); drawCircle(Color(0xFFBDB7C7), 2.4.dp.toPx(), p) }
                drawCircle(Color(0xFF3A3442), 4.5.dp.toPx(), fin); drawCircle(Color(0xFFD9D4E1), 3.dp.toPx(), fin)
            }
            varilla(Offset(cx - 84.dp.toPx(), 3.dp.toPx())); varilla(Offset(cx + 72.dp.toPx(), 0f))
            drawArc(Brush.verticalGradient(listOf(Color(0xFF4A4454), Color(0xFF221E28))), 180f, 180f, true, Offset(cx - 26.dp.toPx(), y - 22.dp.toPx()), Size(52.dp.toPx(), 44.dp.toPx()))
            drawRoundRect(Color(0xFF1B1820), Offset(cx - 34.dp.toPx(), y - 4.dp.toPx()), Size(68.dp.toPx(), 6.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(4f))
        }
        // el marco de la tele
        val marco = RoundedCornerShape(28.dp)
        Box(
            Modifier.fillMaxWidth().shadow(22.dp, marco, spotColor = Jc.OroFuerte).clip(marco)
                // plástico gris grafito, con brillo arriba como las teles de los 90
                .background(Brush.verticalGradient(listOf(Color(0xFF4A4552), Color(0xFF2B2731), Color(0xFF1F1B24), Color(0xFF2A262F))))
                .border(2.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .38f), Color.White.copy(alpha = .06f), Color.Black.copy(alpha = .5f))), marco)
                .padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
          Column {
            // el tubo: un marco hundido alrededor de la pantalla curva
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF0E0C11), Color(0xFF26222C))))
                    .border(1.5.dp, Brush.verticalGradient(listOf(Color.Black.copy(alpha = .8f), Color.White.copy(alpha = .18f))), RoundedCornerShape(30.dp))
                    .padding(7.dp),
            ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // la pantalla (esquinas de tubo, como una tele de verdad)
                val pantalla = RoundedCornerShape(26.dp)
                Box(Modifier.weight(1f).clip(pantalla).border(1.dp, Color.Black.copy(alpha = .6f), pantalla).onGloballyPositioned { pantallaRaiz = it.positionInRoot() }) {
                    Canvas(Modifier.matchParentSize()) {
                        // el hueco entre tus textos y el ambiente: ahí va el astro, del tamaño que quepa
                        val chip = cajaAmbiente.translate(-pantallaRaiz.x, -pantallaRaiz.y)
                        val izq = textosIzq - pantallaRaiz.x + maxOf(anchoSaludo, anchoCuenta) + 10.dp.toPx()
                        val der = chip.left - 10.dp.toPx()
                        val radio = minOf(size.height * .075f, (der - izq) / 2f)
                        val astro = when {
                            cajaAmbiente == Rect.Zero -> null
                            radio >= 9.dp.toPx() -> Astro(Offset((izq + der) / 2f, chip.center.y), radio, true)
                            else -> Astro(chip.center, size.height * .075f, false)   // sin espacio: solo su luz detrás del ambiente
                        }
                        playa(momento, t, Color(pal.acento), astro)
                    }
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).onGloballyPositioned { textosIzq = it.positionInRoot().x }) {
                                Text(saludo, fontFamily = Titulos, fontSize = 20.sp, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = .6f), Offset(0f, 3f), 8f)),
                                    onTextLayout = { lay -> anchoSaludo = (0 until lay.lineCount).maxOfOrNull { lay.getLineRight(it) } ?: 0f })
                                Text(if (cuantas == 0) "Vamos a llenar tu rocola" else "$cuantas ${if (cuantas == 1) "canción guardada" else "canciones guardadas"}",
                                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = .9f),
                                    onTextLayout = { lay -> anchoCuenta = (0 until lay.lineCount).maxOfOrNull { lay.getLineRight(it) } ?: 0f })
                            }
                            // el ambiente de ahorita: toca para cambiarlo
                            Column(
                                Modifier.onGloballyPositioned { cajaAmbiente = it.boundsInRoot() }
                                    .clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = .32f))
                                    .border(1.dp, Color.White.copy(alpha = .25f), RoundedCornerShape(14.dp))
                                    .clickable { vm.ir(Pantalla.Ambiente) }.padding(horizontal = 9.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(pal.emoji, fontSize = 18.sp)
                                Text(pal.nombre, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        // la canción: portada (o Cocoteando en la playa), nombre y ⏮ ▶ ⏭
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.Black.copy(alpha = .38f))
                                .border(1.dp, Color.White.copy(alpha = .18f), RoundedCornerShape(18.dp))
                                .clickable(enabled = c != null) { if (r.cancion != null) vm.ir(Pantalla.Reproduciendo) else vm.seguirEscuchando() }.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (c != null) Portada(c, Modifier.size(58.dp), 12.dp)
                            else Image(painterResource(R.drawable.logo_cocoteando), "Cocoteando ATM", Modifier.size(58.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c?.titulo ?: "Cocoteando ATM", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1,
                                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 2500, repeatDelayMillis = 3000))
                                Text(c?.artista?.ifBlank { null } ?: if (c == null) "Tu rocola en la playa" else "", fontSize = 12.sp, color = Jc.OroClaro, maxLines = 1,
                                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 3500, repeatDelayMillis = 3000))
                            }
                            if (r.cancion != null) {
                                BotonTele(Icons.Rounded.SkipPrevious, "Anterior", 38.dp, r.hayAnterior) { vm.anterior() }
                                BotonTele(if (r.sonando) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (r.sonando) "Pausa" else "Reproducir", 48.dp, true, principal = true) { vm.playPausa() }
                                BotonTele(Icons.Rounded.SkipNext, "Siguiente", 38.dp, r.haySiguiente) { vm.siguiente() }
                            } else if (seguir != null) {
                                BotonTele(Icons.Rounded.PlayArrow, "Seguir escuchando", 48.dp, true, principal = true) { vm.seguirEscuchando() }
                            }
                        }
                        if (r.cancion != null) {
                            val dur = r.duracionMs.coerceAtLeast(1)
                            Box(Modifier.padding(top = 6.dp, start = 6.dp, end = 6.dp).fillMaxWidth().height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = .2f))) {
                                Box(Modifier.fillMaxWidth((r.posicionMs.toFloat() / dur).coerceIn(0f, 1f)).height(3.dp).background(Jc.Oro))
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        // los 3 botones juntos, solo con su ícono
                        Row(
                            Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .35f))
                                .border(1.dp, Color.White.copy(alpha = .22f), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BotonTele(Icons.Rounded.Search, "Buscar canción o un pedazo de la letra", 46.dp, true) { vm.ir(Pantalla.Buscar) }
                            BotonTele(Icons.Rounded.LibraryAdd, "Agregar canciones", 52.dp, true, principal = true) { alAgregar() }
                            BotonTele(Icons.Rounded.Settings, "Ajustes", 46.dp, true) { vm.ir(Pantalla.Ajustes) }
                        }
                    }
                    // el vidrio de tubo: orillas más oscuras (curvatura), líneas finitas y el reflejo
                    Canvas(Modifier.matchParentSize()) {
                        drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = .38f)), center, size.maxDimension * .72f))
                        var y = 0f; val paso = 3.dp.toPx()
                        while (y < size.height) { drawLine(Color.Black.copy(alpha = .07f), Offset(0f, y), Offset(size.width, y), 1f); y += paso }
                        val p = Path().apply { moveTo(0f, 0f); lineTo(size.width * .55f, 0f); lineTo(size.width * .25f, size.height); lineTo(0f, size.height); close() }
                        drawPath(p, Brush.linearGradient(listOf(Color.White.copy(alpha = .10f), Color.Transparent), Offset.Zero, Offset(size.width * .5f, size.height)))
                        drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = .16f), Color.Transparent), 0f, size.height * .18f),
                            Offset(size.width * .06f, size.height * .02f), Size(size.width * .5f, size.height * .1f), androidx.compose.ui.geometry.CornerRadius(40f))
                    }
                }
            }
            }
            // el panel de abajo: rejilla de la bocina, la placa de la marca, las perillas y el foquito
            Row(Modifier.fillMaxWidth().padding(top = 10.dp, start = 6.dp, end = 6.dp).height(30.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.weight(1f).fillMaxHeight()) {
                    var x = 0f; val paso = 6.dp.toPx()
                    while (x < size.width) {
                        drawRoundRect(Color.Black.copy(alpha = .55f), Offset(x, size.height * .18f), Size(2.6.dp.toPx(), size.height * .64f), androidx.compose.ui.geometry.CornerRadius(4f))
                        drawRoundRect(Color.White.copy(alpha = .07f), Offset(x + 2.6.dp.toPx(), size.height * .18f), Size(1.dp.toPx(), size.height * .64f))
                        x += paso
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text("COCOTEANDO", fontFamily = com.vidayretiroconh.jubimusica.ui.theme.Caricatura, fontSize = 11.sp, color = Color(0xFFD9D2E4), maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(Brush.verticalGradient(listOf(Color(0xFF5A5464), Color(0xFF2E2A35)))).padding(horizontal = 7.dp, vertical = 2.dp))
                Spacer(Modifier.width(10.dp))
                repeat(2) { k ->
                    Canvas(Modifier.size(24.dp)) {
                        drawCircle(Color.Black.copy(alpha = .5f), size.minDimension / 2, center + Offset(0f, 2f))
                        drawCircle(Brush.radialGradient(listOf(Color(0xFFE9E5EF), Color(0xFF8A8494), Color(0xFF4A4552)), center - Offset(4f, 5f), size.minDimension * .7f), size.minDimension / 2 - 1f)
                        rotate(if (k == 0) -35f else 50f) { drawLine(Color(0xFF2A262F), center, Offset(center.x, 3.dp.toPx()), 2.dp.toPx()) }
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (r.sonando) Color(0xFF4DE8B0) else Color(0xFFFF6B6B)).border(1.dp, Color.Black.copy(alpha = .4f), CircleShape))
            }
          }
        }
        // patitas
        Row(Modifier.fillMaxWidth().padding(horizontal = 44.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            repeat(2) { Box(Modifier.width(34.dp).height(10.dp).clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)).background(Brush.verticalGradient(listOf(Color(0xFF1B1820), Color(0xFF34303A))))) }
        }
    }
}

@Composable
private fun BotonTele(icono: ImageVector, desc: String, tam: Dp, activo: Boolean, principal: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(tam).clip(CircleShape)
            .background(if (principal) Brush.radialGradient(listOf(Jc.OroClaro, Jc.Oro)) else Brush.radialGradient(listOf(Color.White.copy(alpha = .14f), Color.White.copy(alpha = .06f))))
            .clickable(enabled = activo, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icono, desc, tint = if (principal) Jc.sobre(Jc.Oro) else Color.White.copy(alpha = if (activo) 1f else .35f), modifier = Modifier.size(tam * .56f))
    }
}

/** La playa viva: cielo por hora, sol o luna, mar con olas que se mueven, arena y palmeras. */
/** Dónde va el sol o la luna; [disco] = false cuando no cabe: entonces solo se ve su luz. */
private class Astro(val centro: Offset, val radio: Float, val disco: Boolean)

private fun DrawScope.playa(momento: Int, t: Float, acento: Color, astroLugar: Astro?) {
    val w = size.width; val h = size.height
    val cielo = when (momento) {
        0 -> listOf(Color(0xFF39B6FF), Color(0xFF8ED8FF), Color(0xFFFFE6F3))
        1 -> listOf(Color(0xFF5B2A86), Color(0xFFFF6A5C), Color(0xFFFFC46B))
        else -> listOf(Color(0xFF0B0B2E), Color(0xFF2A1859), Color(0xFF5B2A86))
    }
    val horizonte = h * .58f
    drawRect(Brush.verticalGradient(cielo, 0f, horizonte), size = Size(w, horizonte))
    // estrellas de noche
    if (momento == 2) for (i in 0 until 26) {
        val x = ((i * 97) % 100) / 100f * w; val y = ((i * 53) % 100) / 100f * horizonte * .8f
        drawCircle(Color.White.copy(alpha = .4f + .4f * sin((t * 2 * PI + i).toFloat()).coerceAtLeast(0f)), 1.6f, Offset(x, y))
    }
    // sol o luna
    val astro = astroLugar?.centro ?: Offset(w * .62f, horizonte * .3f)
    val colAstro = when (momento) { 0 -> Color(0xFFFFF3B0); 1 -> Color(0xFFFFB347); else -> Color(0xFFF4F1FF) }
    if (astroLugar != null) {
        val rr = astroLugar.radio
        drawCircle(Brush.radialGradient(listOf(colAstro.copy(alpha = if (astroLugar.disco) .5f else .38f), Color.Transparent), astro, rr * 3.6f), rr * 3.6f, astro)
        if (astroLugar.disco) {
            drawCircle(Brush.radialGradient(listOf(Color.White, colAstro), Offset(astro.x - rr * .3f, astro.y - rr * .3f), rr * 1.3f), rr, astro)
            if (momento == 2) {
                // cráteres suaves de la luna
                drawCircle(Color(0xFFD9D3F0), rr * .22f, Offset(astro.x + rr * .25f, astro.y - rr * .15f))
                drawCircle(Color(0xFFDCD6F2), rr * .14f, Offset(astro.x - rr * .3f, astro.y + rr * .3f))
                drawCircle(Color(0xFFE2DDF5), rr * .1f, Offset(astro.x + rr * .05f, astro.y + rr * .45f))
            }
        }
    }
    // mar
    val mar = when (momento) { 0 -> listOf(Color(0xFF1597D8), Color(0xFF0B6FA8)); 1 -> listOf(Color(0xFFB0476A), Color(0xFF3E2A6E)); else -> listOf(Color(0xFF1B1446), Color(0xFF0A0820)) }
    drawRect(Brush.verticalGradient(mar, horizonte, h * .82f), Offset(0f, horizonte), Size(w, h * .82f - horizonte))
    // reflejo del astro en el agua
    for (k in 0 until 7) {
        val y = horizonte + 6f + k * (h * .033f)
        val ancho = w * (.05f + k * .02f) * (0.7f + .3f * sin((t * 2 * PI * 2 + k).toFloat()))
        drawRoundRect(colAstro.copy(alpha = .45f - k * .05f), Offset(astro.x - ancho / 2, y), Size(ancho, 3f), androidx.compose.ui.geometry.CornerRadius(2f))
    }
    // olas que se mueven
    for (k in 0 until 3) {
        val y0 = horizonte + (h * .82f - horizonte) * (.35f + k * .25f)
        val p = Path()
        p.moveTo(0f, y0)
        var x = 0f
        while (x <= w) {
            p.lineTo(x, y0 + sin((x / w * 6 * PI + t * 2 * PI * (k + 1) + k).toFloat()) * 3f)
            x += 8f
        }
        drawPath(p, Color.White.copy(alpha = .25f - k * .05f), style = Stroke(2f))
    }
    // arena
    val arena = Path().apply {
        moveTo(0f, h * .80f); cubicTo(w * .3f, h * .76f, w * .6f, h * .86f, w, h * .79f); lineTo(w, h); lineTo(0f, h); close()
    }
    drawPath(arena, Brush.verticalGradient(when (momento) { 2 -> listOf(Color(0xFF5A4466), Color(0xFF2E2238)); else -> listOf(Color(0xFFFFD9A0), Color(0xFFE8B070)) }, h * .76f, h))
    // espuma
    drawPath(Path().apply { moveTo(0f, h * .80f); cubicTo(w * .3f, h * .76f, w * .6f, h * .86f, w, h * .79f) }, Color.White.copy(alpha = .55f), style = Stroke(3f))
    // palmeras en silueta
    palmera(Offset(w * .08f, h * .98f), h * .62f, -.18f, t)
    palmera(Offset(w * .93f, h * .99f), h * .48f, .2f, t + .3f)
    // un toque del color de tu ambiente
    drawRect(Brush.verticalGradient(listOf(acento.copy(alpha = .10f), Color.Transparent, Color.Black.copy(alpha = .28f))), size = size)
}

private fun DrawScope.palmera(base: Offset, alto: Float, inclina: Float, t: Float) {
    val col = Color(0xFF1C1326)
    val tope = Offset(base.x + alto * inclina, base.y - alto)
    val tronco = Path().apply { moveTo(base.x - 6f, base.y); quadraticBezierTo(base.x + alto * inclina * .2f, base.y - alto * .5f, tope.x, tope.y); lineTo(tope.x + 4f, tope.y + 4f); quadraticBezierTo(base.x + alto * inclina * .25f + 8f, base.y - alto * .5f, base.x + 6f, base.y); close() }
    drawPath(tronco, col)
    val mece = sin((t * 2 * PI).toFloat()) * 4f
    for (k in 0 until 6) {
        val ang = -150f + k * 52f + mece
        rotate(ang, tope) {
            val hoja = Path().apply { moveTo(tope.x, tope.y); quadraticBezierTo(tope.x + alto * .25f, tope.y - alto * .12f, tope.x + alto * .42f, tope.y + alto * .05f); quadraticBezierTo(tope.x + alto * .22f, tope.y - alto * .02f, tope.x, tope.y); close() }
            drawPath(hoja, col)
        }
    }
    drawCircle(Color(0xFF3B2A1C), alto * .03f, Offset(tope.x + 6f, tope.y + 8f))
    drawCircle(Color(0xFF3B2A1C), alto * .03f, Offset(tope.x - 6f, tope.y + 10f))
}

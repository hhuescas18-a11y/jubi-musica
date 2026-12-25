package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.ui.graphics.drawscope.clipPath

import com.vidayretiroconh.jubimusica.data.plural
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.vidayretiroconh.jubimusica.data.CalculoResumen
import com.vidayretiroconh.jubimusica.data.Periodo
import com.vidayretiroconh.jubimusica.data.Resumen
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonOro
import com.vidayretiroconh.jubimusica.ui.components.FondoMusical
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Portada
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.components.cristal
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

private val DIAS = listOf("D", "L", "M", "M", "J", "V", "S")
private val DIAS_LARGOS = listOf("domingo", "lunes", "martes", "miércoles", "jueves", "viernes", "sábado")

private fun nombrePeriodo(p: Periodo) = when (p) { Periodo.SEMANA -> "esta semana"; Periodo.MES -> "este mes"; Periodo.ANIO -> "este año"; Periodo.SIEMPRE -> "desde siempre" }

private fun horaBonita(h: Int) = when {
    h == 0 -> "12 a. m."; h < 12 -> "$h a. m."; h == 12 -> "12 p. m."; else -> "${h - 12} p. m."
}

private fun personalidad(h: Int) = when (h) {
    in 5..10 -> "Madrugador: la música te despierta" to "🌅"
    in 11..17 -> "De día: la música te acompaña en la chamba" to "☀️"
    in 18..22 -> "De noche: tu mejor momento es al caer el sol" to "🌙"
    else -> "Búho de madrugada: la música te desvela" to "🦉"
}

@Composable
fun PantallaResumen(vm: AppViewModel) {
    val e by vm.biblioteca.collectAsState()
    val a by vm.ajustes.collectAsState()
    val vibrar = LocalVibrar.current
    val ctx = LocalContext.current
    val alcance = rememberCoroutineScope()
    var periodo by remember { mutableStateOf(Periodo.MES) }
    var r by remember { mutableStateOf<Resumen?>(null) }
    var historias by remember { mutableStateOf(false) }
    LaunchedEffect(periodo, e.canciones.size) { r = vm.resumen(periodo) }
    val capa = rememberGraphicsLayer()

    Box(Modifier.fillMaxSize().background(Jc.FondoBrillo)) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.regresar() }) { Icon(Icons.Rounded.ArrowBack, "Regresar", tint = Jc.Texto, modifier = Modifier.size(28.dp)) }
                    Text("Tu Resumen", fontFamily = Titulos, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Periodo.SEMANA to "Semana", Periodo.MES to "Mes", Periodo.ANIO to "Año", Periodo.SIEMPRE to "Siempre").forEach { (p, t) ->
                        ChipElegir(t, periodo == p, Modifier.weight(1f)) { vibrar(Toque.LIGERO); periodo = p }
                    }
                }
            }
            val res = r
            when {
                res == null -> item { Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Jc.Oro) } }
                res.totalMs < 60_000 -> item {
                    Column(Modifier.fillMaxWidth().cristal(RoundedCornerShape(22.dp)).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        JubiFlotando(130)
                        Text("Todavía no hay suficiente música ${nombrePeriodo(periodo)}.", fontFamily = Titulos, fontSize = 20.sp, color = Jc.Texto, textAlign = TextAlign.Center)
                        Text("Cada segundo que escuchas se cuenta. Vuelve en unos días y aquí estará tu historia.", fontSize = 14.sp, color = Jc.TextoSuave, textAlign = TextAlign.Center)
                    }
                }
                else -> {
                    item {
                        // ── Tarjeta principal (es la que se comparte) ──
                        Column(
                            Modifier.fillMaxWidth()
                                // se dibuja normal y, aparte, se guarda una copia para «Compartir»
                                .drawWithContent { drawContent(); if (!ModoCaptura.activo) runCatching { capa.record { this@drawWithContent.drawContent() } } }
                                .clip(RoundedCornerShape(26.dp))
                                .background(Brush.linearGradient(listOf(lerp(Jc.Oro, Color.Black, .25f), Jc.OroOscuro, Color(0xFF0B0B0E))))
                                .padding(22.dp),
                        ) {
                            Text("Escuchaste ${nombrePeriodo(periodo)}", fontSize = 15.sp, color = Color.White.copy(alpha = .85f))
                            val cuenta = remember(res.totalMs) { androidx.compose.animation.core.Animatable(0f) }
                            LaunchedEffect(res.totalMs) { cuenta.animateTo(1f, androidx.compose.animation.core.tween(1600, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
                            Text(CalculoResumen.texto((res.totalMs * cuenta.value).toLong()), fontFamily = Titulos, fontSize = 48.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(plural(res.distintas, "canción", "canciones distintas") + " · música " + "${res.diasEscuchados} de ${res.diasDelPeriodo} días", fontSize = 14.sp, color = Color.White.copy(alpha = .85f))
                            res.canciones.firstOrNull()?.let { t ->
                                Spacer(Modifier.height(16.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Portada(t.cancion, Modifier.size(64.dp), 14.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("Tu canción número 1", fontSize = 12.sp, color = Color.White.copy(alpha = .75f))
                                        Text(t.cancion.titulo, fontFamily = Titulos, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(t.cancion.artista, fontSize = 13.sp, color = Color.White.copy(alpha = .8f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            res.artistas.firstOrNull()?.let { ar ->
                                Spacer(Modifier.height(10.dp))
                                Text("Tu artista: ${ar.nombre} · ${CalculoResumen.texto(ar.ms)}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            }
                            Spacer(Modifier.height(12.dp))
                            Text("Cocoteando ATM", fontFamily = Titulos, fontSize = 12.sp, color = Color.White.copy(alpha = .6f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BotonOro("Mi historia", Icons.Rounded.AutoAwesome, Modifier.weight(1f)) { vibrar(Toque.CLIC); historias = true }
                            BotonBorde("Compartir", Icons.Rounded.Share, Modifier.weight(1f)) {
                                vibrar(Toque.CLIC)
                                alcance.launch {
                                    runCatching { compartirImagen(ctx, capa.toImageBitmap().asAndroidBitmap(), "Mi música ${nombrePeriodo(periodo)} en Cocoteando ATM 🥥🎶") }
                                }
                            }
                        }
                    }
                    item { CorazonMusical(vm, res) }
                    item { AdnMusical(vm, res) }
                    item {
                        Tarjeta("Es como…") {
                            CalculoResumen.equivalencias(res.totalMs, res.canciones.firstOrNull()?.cancion).forEach {
                                Text("• $it", fontSize = 14.sp, lineHeight = 20.sp, color = Jc.Texto, modifier = Modifier.padding(vertical = 2.dp))
                            }
                        }
                    }
                    item {
                        Tarjeta(if (res.canciones.size >= 10) "Tus 10 canciones" else if (res.canciones.size == 1) "Tu canción" else "Tus ${res.canciones.size} canciones") {
                            val max = res.canciones.firstOrNull()?.ms ?: 1
                            res.canciones.forEachIndexed { i, t ->
                                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${i + 1}", fontFamily = Titulos, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (i < 3) Jc.OroClaro else Jc.TextoSuave, modifier = Modifier.width(30.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(t.cancion.titulo, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Barra(t.ms.toFloat() / max)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(CalculoResumen.texto(t.ms), fontSize = 12.sp, color = Jc.TextoSuave, textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 74.dp))
                                }
                            }
                        }
                    }
                    if (res.artistas.isNotEmpty()) item {
                        Tarjeta("Tus artistas") {
                            val max = res.artistas.first().ms
                            res.artistas.forEachIndexed { i, ar ->
                                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${i + 1}", fontFamily = Titulos, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (i == 0) Jc.OroClaro else Jc.TextoSuave, modifier = Modifier.width(30.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(ar.nombre, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text("${ar.canciones} ${if (ar.canciones == 1) "canción" else "canciones"}", fontSize = 12.sp, color = Jc.TextoSuave)
                                        Barra(ar.ms.toFloat() / max)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(CalculoResumen.texto(ar.ms), fontSize = 12.sp, color = Jc.TextoSuave, textAlign = TextAlign.End, modifier = Modifier.widthIn(min = 74.dp))
                                }
                            }
                        }
                    }
                    res.obsesion?.let { (c, dia, ms) ->
                        item {
                            val fecha = runCatching { SimpleDateFormat("d 'de' MMMM", Locale("es", "MX")).format(SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dia)!!) }.getOrDefault(dia)
                            Tarjeta("Tu obsesión 🔁") {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Portada(c, Modifier.size(56.dp), 12.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        "El $fecha escuchaste «${c.titulo}» ${CalculoResumen.texto(ms)}" +
                                            (if (c.duracionMs > 0) ", como " + plural((ms / c.duracionMs).coerceAtLeast(1).toInt(), "vez", "veces seguidas") + "." else "."),
                                        fontSize = 15.sp, lineHeight = 21.sp, color = Jc.Texto, modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                    item {
                        val (frase, emoji) = personalidad(res.horaFavorita)
                        Tarjeta("Tu reloj musical $emoji") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Reloj(res.horas, Modifier.size(150.dp))
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Tu hora: ${horaBonita(res.horaFavorita)}", fontFamily = Titulos, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Jc.OroClaro)
                                    Text(frase, fontSize = 14.sp, lineHeight = 20.sp, color = Jc.Texto)
                                }
                            }
                        }
                    }
                    item {
                        Tarjeta("Tu semana") {
                            Semana(res.semana, res.diaFavorito)
                            Text("Tu día más musical: el ${DIAS_LARGOS[res.diaFavorito]}.", fontSize = 14.sp, color = Jc.Texto, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                    item {
                        Tarjeta("Tus últimas 12 semanas") {
                            Calendario(res.calendario)
                            Row(Modifier.padding(top = 10.dp)) {
                                Dato("${res.rachaActual}", if (res.rachaActual == 1) "día seguido ahora" else "días seguidos ahora", Modifier.weight(1f))
                                Dato("${res.mejorRacha}", "tu mejor racha", Modifier.weight(1f))
                            }
                        }
                    }
                    if (periodo == Periodo.ANIO || periodo == Periodo.SIEMPRE) item {
                        Tarjeta("La canción de cada mes") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(res.porMes) { (mes, t) ->
                                    Column(Modifier.width(84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(mes.replaceFirstChar { it.titlecase() }, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
                                        if (t != null) {
                                            Portada(t.cancion, Modifier.size(70.dp), 12.dp)
                                            Text(t.cancion.titulo, fontSize = 11.sp, color = Jc.Texto, maxLines = 2, textAlign = TextAlign.Center)
                                        } else Box(Modifier.size(70.dp).clip(RoundedCornerShape(12.dp)).background(Jc.Cristal), contentAlignment = Alignment.Center) { Text("—", color = Jc.TextoSuave) }
                                    }
                                }
                            }
                        }
                    }
                    res.redescubierta?.let { t ->
                        item {
                            Tarjeta("La redescubriste ✨") {
                                Text("«${t.cancion.titulo}» llevaba tiempo guardada y ${nombrePeriodo(periodo)} volvió con todo: ${CalculoResumen.texto(t.ms)}.", fontSize = 15.sp, lineHeight = 21.sp, color = Jc.Texto)
                            }
                        }
                    }
                    res.casiNuncaTerminas?.let { c ->
                        item {
                            Tarjeta("La que casi nunca terminas ⏭️") {
                                Text("«${c.titulo}»: la empiezas seguido, pero casi siempre la cambias antes de que acabe.", fontSize = 15.sp, lineHeight = 21.sp, color = Jc.Texto)
                            }
                        }
                    }
                }
            }
        }
        val res = r
        if (historias && res != null) Historias(res, periodo, vm, a) { historias = false }
    }
}

@Composable
private fun Tarjeta(titulo: String, contenido: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().cristal(RoundedCornerShape(22.dp)).padding(18.dp)) {
        Text(titulo, fontFamily = Titulos, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Jc.OroClaro)
        Spacer(Modifier.height(10.dp))
        contenido()
    }
}

@Composable
private fun Barra(f: Float) {
    val acento = Jc.Oro
    Canvas(Modifier.fillMaxWidth().height(6.dp).padding(top = 2.dp)) {
        drawRoundRect(Color(0x1FFFFFFF), cornerRadius = CornerRadius(3.dp.toPx()))
        drawRoundRect(Brush.horizontalGradient(listOf(acento, lerp(acento, Color.White, .4f))), size = Size(size.width * f.coerceIn(.02f, 1f), size.height), cornerRadius = CornerRadius(3.dp.toPx()))
    }
}

@Composable
private fun Dato(numero: String, texto: String, modifier: Modifier) {
    Column(modifier) {
        Text(numero, fontFamily = Titulos, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
        Text(texto, fontSize = 12.sp, color = Jc.TextoSuave)
    }
}

/** Reloj de 24 horas: cada rayo es una hora, más largo entre más música. */
@Composable
private fun Reloj(horas: LongArray, modifier: Modifier) {
    val acento = Jc.Oro
    val claro = Jc.OroClaro
    Canvas(modifier) {
        val c = center; val r0 = size.minDimension * .22f; val r1 = size.minDimension * .48f
        val max = (horas.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
        drawCircle(Color.White.copy(alpha = .06f), r1, c)
        for (h in 0 until 24) {
            val ang = Math.toRadians((h * 15 - 90).toDouble())
            val f = horas[h] / max
            val l = r0 + (r1 - r0) * (.08f + .92f * f)
            val dx = kotlin.math.cos(ang).toFloat(); val dy = kotlin.math.sin(ang).toFloat()
            drawLine(lerp(acento, claro, f).copy(alpha = .35f + .65f * f), Offset(c.x + dx * r0, c.y + dy * r0), Offset(c.x + dx * l, c.y + dy * l), 5.dp.toPx(), StrokeCap.Round)
        }
        drawCircle(Color.Black.copy(alpha = .5f), r0 * .85f, c)
    }
}

@Composable
private fun Semana(semana: LongArray, favorito: Int) {
    val acento = Jc.Oro
    val max = (semana.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
    Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
        semana.forEachIndexed { i, v ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom, modifier = Modifier.weight(1f)) {
                Box(
                    Modifier.width(18.dp).height((80 * (v / max).coerceIn(.04f, 1f)).dp).clip(RoundedCornerShape(9.dp))
                        .background(if (i == favorito) Brush.verticalGradient(listOf(Jc.OroClaro, acento)) else Brush.verticalGradient(listOf(Color.White.copy(alpha = .35f), Color.White.copy(alpha = .15f)))),
                )
                Spacer(Modifier.height(4.dp))
                Text(DIAS[i], fontSize = 12.sp, fontWeight = if (i == favorito) FontWeight.Bold else FontWeight.Normal, color = if (i == favorito) Jc.OroClaro else Jc.TextoSuave)
            }
        }
    }
}

/** Cuadrícula de 12 semanas: más brillo = más música ese día. */
@Composable
private fun Calendario(dias: List<Pair<String, Long>>) {
    val acento = Jc.Oro
    val max = (dias.maxOfOrNull { it.second } ?: 1L).coerceAtLeast(1L).toFloat()
    Canvas(Modifier.fillMaxWidth().aspectRatio(12f / 7f)) {
        val celda = size.width / 12f
        dias.forEachIndexed { k, (_, ms) ->
            val col = k / 7; val fila = k % 7
            val f = ms / max
            drawRoundRect(
                if (ms <= 0) Color.White.copy(alpha = .06f) else acento.copy(alpha = .2f + .8f * f),
                Offset(col * celda + celda * .1f, fila * celda + celda * .1f), Size(celda * .8f, celda * .8f), CornerRadius(celda * .2f),
            )
        }
    }
}

/** Historias a pantalla completa, con tu canción número 1 de fondo (desde la mitad, donde suele ir el coro). */
@Composable
private fun Historias(r: Resumen, periodo: Periodo, vm: AppViewModel, a: com.vidayretiroconh.jubimusica.data.Ajustes, alCerrar: () -> Unit) {
    val vibrar = LocalVibrar.current
    val diapositivas = buildList<Pair<String, String>> {
        add("Tu música ${nombrePeriodo(periodo)}" to CalculoResumen.texto(r.totalMs))
        r.canciones.firstOrNull()?.let { add("Tu canción número 1" to it.cancion.titulo) }
        r.artistas.firstOrNull()?.let { add("Tu artista" to it.nombre) }
        r.obsesion?.let { add("Tu obsesión" to "«${it.first.titulo}», ${CalculoResumen.texto(it.third)} en un solo día") }
        add("Tu hora" to horaBonita(r.horaFavorita) + " " + personalidad(r.horaFavorita).second)
        add("Tu mejor racha" to plural(r.mejorRacha, "día", "días seguidos"))
        add("Gracias por tanta música" to "Jubi te acompaña 🎶")
    }
    var i by remember { mutableIntStateOf(0) }
    val avance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        r.canciones.firstOrNull()?.cancion?.let { c -> vm.tocarDesde(c, (c.duracionMs * .35f).toLong(), abrir = false) }
    }
    LaunchedEffect(i) {
        avance.snapTo(0f)
        avance.animateTo(1f, tween(5200, easing = LinearEasing))
        if (i < diapositivas.size - 1) i++ else alCerrar()
    }
    BackHandler { alCerrar() }
    Box(
        Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) {
            detectTapGestures { o -> vibrar(Toque.LIGERO); if (o.x < size.width / 3f) { if (i > 0) i-- } else if (i < diapositivas.size - 1) i++ else alCerrar() }
        },
    ) {
        FondoMusical(a.efecto, true, Modifier.matchParentSize(), intensidad = .85f, modoColor = a.colorEfecto)
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            diapositivas.indices.forEach { k ->
                Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = .25f))) {
                    Box(Modifier.fillMaxWidth(if (k < i) 1f else if (k == i) avance.value else 0f).height(3.dp).background(Color.White))
                }
            }
        }
        IconButton(onClick = alCerrar, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 18.dp)) { Icon(Icons.Rounded.Close, "Cerrar", tint = Color.White) }
        AnimatedContent(i, Modifier.align(Alignment.Center), transitionSpec = { (fadeIn(tween(400)) + scaleIn(tween(500), .85f)) togetherWith fadeOut(tween(250)) }, label = "historia") { k ->
            val (t1, t2) = diapositivas[k]
            Column(Modifier.widthIn(max = 520.dp).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (k == 1) r.canciones.firstOrNull()?.let { Portada(it.cancion, Modifier.size(200.dp), 26.dp); Spacer(Modifier.height(20.dp)) }
                Text(t1, fontSize = 18.sp, color = Color.White.copy(alpha = .85f), textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Text(t2, fontFamily = Titulos, fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro, textAlign = TextAlign.Center)
            }
        }
        Text("Toca a la derecha para seguir · a la izquierda para regresar", fontSize = 12.sp, color = Color.White.copy(alpha = .5f), modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
    }
}

private fun compartirImagen(ctx: Context, bmp: Bitmap, texto: String) {
    val dir = File(ctx.cacheDir, "compartir").apply { mkdirs() }
    val f = File(dir, "mi-resumen.png")
    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".archivos", f)
    val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_TEXT, texto)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(i, "Compartir mi resumen").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}


/** Tu corazón musical: un corazón pintado con los colores de tus géneros, según cuánto escuchas cada uno. */
@Composable
private fun CorazonMusical(vm: AppViewModel, res: Resumen) {
    val org by vm.organizacion.collectAsState()
    val partes = remember(res, org) {
        val tot = res.canciones.sumOf { it.ms }.coerceAtLeast(1)
        res.canciones.groupBy { com.vidayretiroconh.jubimusica.data.Organizador.generoDe(it.cancion, org) }
            .map { (g, l) -> g to l.sumOf { it.ms }.toFloat() / tot }.sortedByDescending { it.second }.take(6)
    }
    if (partes.isEmpty()) return
    val anim = remember(res) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(res) { anim.animateTo(1f, androidx.compose.animation.core.tween(1400)) }
    Tarjeta("Tu corazón musical") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.Canvas(Modifier.size(130.dp)) {
                val w = size.width; val h = size.height
                val corazon = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w / 2, h * .92f)
                    cubicTo(w * -.15f, h * .55f, w * .05f, h * .02f, w / 2, h * .28f)
                    cubicTo(w * .95f, h * .02f, w * 1.15f, h * .55f, w / 2, h * .92f); close()
                }
                clipPath(corazon) {
                    var y = h
                    partes.forEach { (g, f) ->
                        val alto = h * f * anim.value
                        drawRect(Color(g?.color ?: 0xFF888888), androidx.compose.ui.geometry.Offset(0f, y - alto), androidx.compose.ui.geometry.Size(w, alto + 1f))
                        y -= alto
                    }
                }
                drawPath(corazon, Color.White.copy(alpha = .5f), style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                partes.forEach { (g, f) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                        Box(Modifier.size(12.dp).clip(RoundedCornerShape(50)).background(Color(g?.color ?: 0xFF888888)))
                        Spacer(Modifier.width(6.dp))
                        Text((g?.emoji ?: "🎵") + " " + (g?.nombre ?: "Sin género"), fontSize = 14.sp, color = Jc.Texto, modifier = Modifier.weight(1f), maxLines = 1)
                        Text("${(f * 100).toInt()} %", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Jc.Oro)
                    }
                }
            }
        }
        val g0 = partes.first().first
        Text(if (g0 != null) "Tu corazón late a ritmo de ${g0.nombre.lowercase()}: ${(partes.first().second * 100).toInt()} % de lo que escuchas." else "Tu música es de todo un poco.",
            fontSize = 14.sp, lineHeight = 19.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 8.dp))
    }
}

/** Tu ADN musical: lo que Jubi aprendió estudiando el sonido de TUS canciones (no los nombres). */
@Composable
private fun AdnMusical(vm: AppViewModel, res: Resumen) {
    @Suppress("UNUSED_VARIABLE") val _v = vm
    val ctx = LocalContext.current
    val datos by androidx.compose.runtime.produceState<List<Pair<com.vidayretiroconh.jubimusica.data.TopCancion, com.vidayretiroconh.jubimusica.data.AdnCancion>>?>(null, res) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            res.canciones.take(40).mapNotNull { t -> com.vidayretiroconh.jubimusica.data.ServicioAdn.leer(ctx, t.cancion.id)?.let { t to it } }
        }
    }
    val d = datos ?: return
    Tarjeta("Tu ADN musical") {
        if (d.size < 3) {
            Text("Jubi está estudiando el sonido de tus canciones (${d.size} de ${res.canciones.take(40).size} listas). Pronto verás aquí si eres de fiesta, de rock o romántico.",
                fontSize = 14.sp, lineHeight = 19.sp, color = Jc.TextoSuave)
            return@Tarjeta
        }
        val tot = d.sumOf { it.first.ms }.toFloat().coerceAtLeast(1f)
        fun pct(f: (com.vidayretiroconh.jubimusica.data.AdnCancion) -> Boolean) = d.filter { f(it.second) }.sumOf { it.first.ms } / tot
        val fiesta = pct { it.baile >= .5f }
        val fuerte = pct { it.baile < .5f && it.fuerza >= .6f }
        val suave = pct { it.baile < .5f && it.fuerza < .45f }
        val medio = (1f - fiesta - fuerte - suave).coerceAtLeast(0f)
        val (titulo, frase) = listOf(
            fiesta to ("💃 Alma de fiesta" to "Lo tuyo es bailar: casi todo lo que escuchas tiene un pulso que no deja estar quieto."),
            fuerte to ("🤘 Corazón rockero" to "Te gusta la música con fuerza: golpes duros, guitarras y energía al máximo."),
            suave to ("🌹 Romántico de verdad" to "Tu música se siente: baladas, voces que llegan y canciones para cantar con el alma."),
            medio to ("🎧 De todo un poco" to "Ni muy suave ni muy fuerte: tienes un gusto equilibrado."),
        ).maxBy { it.first }.second
        Text(titulo, fontFamily = Titulos, fontSize = 22.sp, color = Jc.Texto)
        Text(frase, fontSize = 14.sp, lineHeight = 19.sp, color = Jc.TextoSuave)
        Spacer(Modifier.height(10.dp))
        listOf("Para bailar" to fiesta, "Con fuerza" to fuerte, "Suave y romántica" to suave, "En medio" to medio).forEach { (n, f) ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                Text(n, fontSize = 13.sp, color = Jc.Texto, modifier = Modifier.width(130.dp))
                Box(Modifier.weight(1f)) { Barra(f) }
                Text(" ${(f * 100).toInt()} %", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Jc.Oro)
            }
        }
        val masBailable = d.maxBy { it.second.baile }
        val masIntensa = d.maxBy { it.second.fuerza }
        Spacer(Modifier.height(8.dp))
        Text("La más bailable de tu música: «${masBailable.first.cancion.titulo}». La más intensa: «${masIntensa.first.cancion.titulo}».",
            fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave)
    }
}

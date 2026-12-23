package com.vidayretiroconh.jubimusica.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.data.Karaoke
import com.vidayretiroconh.jubimusica.data.Letra
import com.vidayretiroconh.jubimusica.data.LineaLetra
import com.vidayretiroconh.jubimusica.data.Palabra
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonOro
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.components.cristal
import com.vidayretiroconh.jubimusica.ui.components.tiempo
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import kotlinx.coroutines.delay

/** Cada "toque" marca el inicio de un renglón o, en modo fino, de una palabra. */
private data class Unidad(val linea: Int, val palabra: Int, val texto: String)

/**
 * «Toca al ritmo», rehecho:
 * 1) Tutorial animado y la letra (la que ya tiene o pegada).
 * 2) Modo por renglón o palabra por palabra, y velocidad para practicar (1×, 0.75×, 0.5×).
 * 3) Cuenta regresiva 3-2-1 y el botón gigante «¡AHORA!».
 * 4) Revisión: la escuchas con la letra avanzando, la corriges un poquito y la guardas.
 */
@Composable
fun PantallaSincronizar(vm: AppViewModel, cancionId: String) {
    val e by vm.biblioteca.collectAsState()
    val r by vm.repro.collectAsState()
    val a by vm.ajustes.collectAsState()
    val c = e.canciones.firstOrNull { it.id == cancionId }
    val vibrar = LocalVibrar.current
    var paso by remember { mutableIntStateOf(0) } // 0 preparar · 1 cuenta regresiva · 2 tocar · 3 revisar
    var texto by remember { mutableStateOf("") }
    var cargado by remember { mutableStateOf(false) }
    var porPalabra by remember { mutableStateOf(false) }
    var velocidad by remember { mutableFloatStateOf(1f) }
    var tutorial by remember { mutableStateOf(true) }
    val unidades = remember { mutableStateListOf<Unidad>() }
    val tiempos = remember { mutableStateListOf<Long>() }
    var ajuste by remember { mutableIntStateOf(0) } // corrección fina al revisar (ms)

    LaunchedEffect(cancionId) {
        if (!cargado) {
            texto = c?.let { vm.leerLetraDe(it.id) }?.lineas?.joinToString("\n") { it.texto }?.trim() ?: ""
            cargado = true
        }
    }
    // al salir, la velocidad vuelve a la normal
    DisposableEffect(Unit) { onDispose { vm.cambiarVelocidad(1f) } }
    BackHandler(enabled = paso in 1..3) { vm.pausar(); paso = 0 }

    val renglones = texto.lines().map { it.trim() }.filter { it.isNotEmpty() }
    fun armar(): List<Unidad> = if (porPalabra) renglones.flatMapIndexed { li, l ->
        l.split(' ').filter { it.isNotBlank() }.mapIndexed { pi, p -> Unidad(li, pi, p) }
    } else renglones.mapIndexed { li, l -> Unidad(li, 0, l) }

    fun letraFinal(): Letra {
        val porLinea = unidades.indices.groupBy { unidades[it].linea }
        val lineas = renglones.indices.mapNotNull { li ->
            val idx = porLinea[li] ?: return@mapNotNull null
            val t0 = tiempos.getOrNull(idx.first()) ?: return@mapNotNull null
            val palabras = if (porPalabra) idx.mapNotNull { k -> tiempos.getOrNull(k)?.let { Palabra(it + ajuste, unidades[k].texto) } } else emptyList()
            LineaLetra((t0 + ajuste).coerceAtLeast(0), renglones[li], palabras)
        }
        return Letra(lineas, true)
    }

    Column(Modifier.fillMaxSize().background(Jc.FondoBrillo).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.pausar(); if (paso == 0) vm.regresar() else paso = 0 }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Rounded.ArrowBack, "Regresar", tint = Jc.Texto, modifier = Modifier.size(28.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("Toca al ritmo", fontFamily = Titulos, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
                Text(c?.titulo ?: "", fontSize = 14.sp, color = Jc.Oro, maxLines = 1)
            }
            if (paso == 0) IconButton(onClick = { tutorial = !tutorial }) { Icon(Icons.Rounded.HelpOutline, "Cómo funciona", tint = Jc.TextoSuave) }
        }
        if (c != null) when (paso) {
            // ── 1. Preparar ──
            0 -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                AnimatedVisibility(tutorial) { Tutorial() }
                Spacer(Modifier.height(14.dp))
                TituloHoja("La letra")
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 200.dp).cristal(RoundedCornerShape(18.dp)).padding(14.dp),
                ) {
                    if (texto.isEmpty()) Text("Pega aquí la letra: un renglón por línea…", fontSize = 16.sp, color = Jc.TextoSuave)
                    BasicTextField(
                        value = texto, onValueChange = { texto = it },
                        textStyle = TextStyle(fontSize = 17.sp, lineHeight = 25.sp, color = Jc.Texto),
                        cursorBrush = SolidColor(Jc.Oro), modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text("${renglones.size} renglones", fontSize = 12.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(14.dp))
                TituloHoja("¿Qué tan fino?")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipElegir("Por renglón", !porPalabra, Modifier.weight(1f)) { vibrar(Toque.LIGERO); porPalabra = false }
                    ChipElegir("Palabra por palabra", porPalabra, Modifier.weight(1f)) { vibrar(Toque.LIGERO); porPalabra = true }
                }
                Text(
                    if (porPalabra) "Tocas al empezar CADA palabra: queda un karaoke perfecto, palabra por palabra. Toma más tiempo; usa la velocidad lenta."
                    else "Tocas al empezar cada renglón. Rápido y suficiente para la mayoría de las canciones.",
                    fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp),
                )
                Spacer(Modifier.height(14.dp))
                TituloHoja("Velocidad para practicar")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1f to "Normal", .75f to "0.75×", .5f to "0.5× (lenta)").forEach { (v, t) ->
                        ChipElegir(t, velocidad == v, Modifier.weight(1f)) { vibrar(Toque.LIGERO); velocidad = v }
                    }
                }
                Text("La voz conserva su tono aunque vaya lenta. Los tiempos se guardan correctos a velocidad normal.", fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(18.dp))
                BotonOro(
                    if (renglones.isEmpty()) "Primero pega la letra" else "Empezar",
                    Icons.Rounded.PlayArrow, Modifier.fillMaxWidth(), habilitado = renglones.isNotEmpty(),
                ) {
                    unidades.clear(); unidades.addAll(armar()); tiempos.clear(); ajuste = 0
                    vm.tocar(listOf(c), 0, abrir = false)
                    vm.pausar(); vm.irA(0)
                    vm.cambiarVelocidad(velocidad)
                    paso = 1
                }
                Spacer(Modifier.height(24.dp))
            }

            // ── 2. Cuenta regresiva ──
            1 -> {
                var n by remember { mutableIntStateOf(3) }
                LaunchedEffect(Unit) {
                    for (k in 3 downTo 1) { n = k; vibrar(Toque.LIGERO); delay(800) }
                    vm.irA(0); vm.playPausa(); paso = 2
                }
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Prepárate…", fontSize = 18.sp, color = Jc.TextoSuave)
                        AnimatedContent(n, transitionSpec = { (scaleIn(tween(300)) + fadeIn()) togetherWith fadeOut(tween(200)) }, label = "cuenta") { k ->
                            Text("$k", fontFamily = Titulos, fontSize = 120.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
                        }
                        Text("Toca cuando el cantante empiece:", fontSize = 15.sp, color = Jc.TextoSuave)
                        Text(unidades.firstOrNull()?.let { renglones[it.linea] } ?: "", fontFamily = Titulos, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
                    }
                }
            }

            // ── 3. Tocar ──
            2 -> Column(Modifier.weight(1f).padding(horizontal = 20.dp)) {
                val i = tiempos.size
                val total = unidades.size.coerceAtLeast(1)
                Canvas(Modifier.fillMaxWidth().height(8.dp)) {
                    drawRoundRect(Color(0x26FFFFFF), cornerRadius = CornerRadius(4.dp.toPx()))
                    drawRoundRect(Brush.horizontalGradient(listOf(Jc.OroOscuro, Jc.Oro, Jc.OroClaro)), size = Size(size.width * i / total, size.height), cornerRadius = CornerRadius(4.dp.toPx()))
                }
                Spacer(Modifier.height(6.dp))
                Row {
                    Text(if (porPalabra) "Palabra ${minOf(i + 1, total)} de $total" else "Renglón ${minOf(i + 1, total)} de $total", fontSize = 14.sp, color = Jc.TextoSuave)
                    Spacer(Modifier.weight(1f))
                    Text(tiempo(r.posicionMs) + if (velocidad != 1f) "  ·  ${formatoVelocidad(velocidad)}" else "", fontSize = 14.sp, color = Jc.Oro)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    val u = unidades.getOrNull(i)
                    val lineaActual = u?.linea ?: (renglones.size - 1)
                    if (lineaActual > 0) Text(renglones[lineaActual - 1], fontSize = 17.sp, color = Jc.Texto.copy(alpha = .35f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(14.dp))
                    Text(if (porPalabra) "Toca cuando diga la palabra marcada:" else "Toca cuando empiece:", fontSize = 14.sp, color = Jc.Oro, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    val renglon = renglones.getOrElse(lineaActual) { "" }
                    if (porPalabra && u != null) {
                        val palabras = renglon.split(' ').filter { it.isNotBlank() }
                        Text(
                            buildAnnotatedString {
                                palabras.forEachIndexed { k, p ->
                                    withStyle(
                                        SpanStyle(
                                            color = when { k < u.palabra -> Jc.OroClaro; k == u.palabra -> Jc.sobre(Jc.Oro); else -> Jc.Texto.copy(alpha = .7f) },
                                            background = if (k == u.palabra) Jc.Oro else Color.Transparent,
                                        ),
                                    ) { append(" $p ") }
                                }
                            },
                            fontFamily = Titulos, fontSize = 28.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                        )
                    } else Text(renglon, fontFamily = Titulos, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(14.dp))
                    if (lineaActual + 1 < renglones.size) Text(renglones[lineaActual + 1], fontSize = 18.sp, color = Jc.Texto.copy(alpha = .6f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                BotonAhora {
                    vibrar(Toque.FUERTE)
                    // se restan 150 ms (lo que tardamos en reaccionar al oír), medidos a velocidad normal
                    tiempos.add((vm.posicionAhora() - (150 * velocidad).toLong()).coerceAtLeast(0))
                    if (tiempos.size >= unidades.size) { vm.pausar(); vm.cambiarVelocidad(1f); paso = 3 }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BotonBorde("Deshacer", Icons.Rounded.Undo, Modifier.weight(1f)) {
                        if (tiempos.isNotEmpty()) {
                            tiempos.removeAt(tiempos.lastIndex)
                            vm.irA(((tiempos.lastOrNull() ?: 0L) - 1500).coerceAtLeast(0))
                        }
                    }
                    BotonBorde(if (r.sonando) "Pausa" else "Seguir", if (r.sonando) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, Modifier.weight(1f)) { vm.playPausa() }
                    BotonBorde("Otra vez", Icons.Rounded.Replay, Modifier.weight(1f)) { tiempos.clear(); vm.pausar(); paso = 1 }
                }
                Spacer(Modifier.height(14.dp))
            }

            // ── 4. Revisar ──
            else -> Column(Modifier.weight(1f).padding(horizontal = 20.dp)) {
                val prueba = remember(tiempos.size, ajuste) { letraFinal() }
                Text("¡Listo! Escúchala con la letra:", fontFamily = Titulos, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.weight(1f).fillMaxWidth().cristal(RoundedCornerShape(20.dp)).padding(14.dp), contentAlignment = Alignment.Center) {
                    val i = prueba.indiceEn(r.posicionMs)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (i > 0) Text(prueba.lineas[i - 1].texto, fontSize = 16.sp, color = Jc.Texto.copy(alpha = .4f), textAlign = TextAlign.Center)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (i >= 0) textoCantado(prueba, i, r.posicionMs, if (porPalabra) Karaoke.RELLENO else a.estiloKaraoke, Jc.Texto.copy(alpha = .9f), Jc.OroClaro)
                            else buildAnnotatedString { append("♪") },
                            fontFamily = Titulos, fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(10.dp))
                        prueba.lineas.getOrNull(i + 1)?.let { Text(it.texto, fontSize = 17.sp, color = Jc.Texto.copy(alpha = .65f), textAlign = TextAlign.Center) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Corrección fina", fontSize = 13.sp, color = Jc.TextoSuave, modifier = Modifier.weight(1f))
                    Text("%+.1f s".format(ajuste / 1000f), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    listOf(-300 to "Antes 0.3", -100 to "‹ 0.1", 100 to "0.1 ›", 300 to "Después 0.3").forEach { (d, t) ->
                        ChipElegir(t, false, Modifier.weight(1f)) { vibrar(Toque.LIGERO); ajuste += d }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BotonBorde(if (r.sonando) "Pausa" else "Escuchar", if (r.sonando) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, Modifier.weight(1f)) {
                        if (!r.sonando && r.posicionMs >= (c.duracionMs - 1000).coerceAtLeast(0)) vm.irA(0)
                        vm.playPausa()
                    }
                    BotonBorde("Repetir", Icons.Rounded.Replay, Modifier.weight(1f)) { tiempos.clear(); vm.pausar(); vm.cambiarVelocidad(velocidad); paso = 1 }
                }
                Spacer(Modifier.height(10.dp))
                BotonOro("Guardar letra", Icons.Rounded.Check, Modifier.fillMaxWidth()) {
                    vibrar(Toque.EXITO)
                    vm.guardarLetra(c.id, letraFinal())
                    vm.regresar()
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
    // la revisión arranca sola desde el inicio
    LaunchedEffect(paso) { if (paso == 3) { vm.irA(0); vm.playPausa() } }
}

/** El botón gigante, con un pulso que invita a tocar. */
@Composable
private fun BotonAhora(onClick: () -> Unit) {
    val pulso by rememberInfiniteTransition(label = "pulso").animateFloat(1f, 1.04f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "p")
    Box(
        Modifier.fillMaxWidth().height(150.dp).graphicsLayer { scaleX = pulso; scaleY = pulso }
            .shadow(18.dp, RoundedCornerShape(36.dp), spotColor = Jc.OroFuerte)
            .clip(RoundedCornerShape(36.dp)).background(Jc.Dorado)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.TouchApp, null, tint = Jc.sobre(Jc.Oro), modifier = Modifier.size(46.dp))
            Spacer(Modifier.width(8.dp))
            Text("¡AHORA!", fontFamily = Titulos, fontSize = 38.sp, fontWeight = FontWeight.Black, color = Jc.sobre(Jc.Oro))
        }
    }
}

/** Tutorial animado: un dedito que toca justo cuando empieza cada renglón. */
@Composable
private fun Tutorial() {
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { t = (it / 1e9f) % 6f } }
    val acento = Jc.Oro
    val claro = Jc.OroClaro
    Column(Modifier.fillMaxWidth().cristal(RoundedCornerShape(20.dp)).padding(16.dp)) {
        Text("Cómo funciona", fontFamily = Titulos, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Jc.OroClaro)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.width(120.dp).height(96.dp)) {
                val w = size.width; val h = size.height
                val linea = (t / 2f).toInt() % 3
                for (k in 0..2) {
                    val y = h * (.2f + k * .22f)
                    drawRoundRect(if (k == linea) claro else Color.White.copy(alpha = .25f), Offset(w * .05f, y), Size(w * (if (k == 1) .8f else .65f), 7f), CornerRadius(4f))
                }
                // el dedito toca al inicio de cada renglón
                val f = (t % 2f)
                val toque = f < .25f
                val c = Offset(w * .78f, h * .86f)
                drawCircle(acento.copy(alpha = if (toque) .45f else .15f), if (toque) 22f + f * 60f else 18f, c)
                drawCircle(if (toque) Color.White else claro, 9f, c)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                listOf("① Pega la letra (o usa la que ya tiene).", "② Toca «¡AHORA!» cuando el cantante empiece cada renglón.", "③ Escúchala, corrígela un poquito y guárdala.").forEach {
                    Text(it, fontSize = 13.sp, lineHeight = 18.sp, color = Jc.Texto, modifier = Modifier.padding(bottom = 4.dp))
                }
            }
        }
        Text("Consejo: si va muy rápido, practica a 0.5×. Si te equivocas, «Deshacer» regresa un renglón.", fontSize = 12.sp, lineHeight = 16.sp, color = Jc.TextoSuave)
    }
}

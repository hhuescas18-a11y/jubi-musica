package com.vidayretiroconh.jubimusica.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowDown
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.vidayretiroconh.jubimusica.data.AjusteVideo
import com.vidayretiroconh.jubimusica.data.Ajustes
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.data.DistLetra
import com.vidayretiroconh.jubimusica.data.Letra
import com.vidayretiroconh.jubimusica.playback.Reproductor
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.EstadoReproduccion
import com.vidayretiroconh.jubimusica.ui.Pantalla
import com.vidayretiroconh.jubimusica.ui.Vista
import com.vidayretiroconh.jubimusica.ui.components.BarraProgreso
import com.vidayretiroconh.jubimusica.ui.components.BordeOro
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonRedondo
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Pildora
import com.vidayretiroconh.jubimusica.ui.components.Portada
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.components.tiempo
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import kotlinx.coroutines.delay

/** Busca la Activity aunque el contexto venga envuelto. */
tailrec fun Context.buscarActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.buscarActivity()
    else -> null
}

/** Distribución que se usa según la orientación (en vertical no hay "a un lado"). */
fun distribucionPara(a: Ajustes, horizontal: Boolean): DistLetra =
    if (horizontal) a.distHorizontal
    else when (a.distVertical) { DistLetra.IZQUIERDA, DistLetra.DERECHA -> DistLetra.DEBAJO; else -> a.distVertical }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaReproductor(vm: AppViewModel) {
    val r by vm.repro.collectAsState()
    val e by vm.biblioteca.collectAsState()
    val letra by vm.letra.collectAsState()
    val vista by vm.vista.collectAsState()
    val a by vm.ajustes.collectAsState()
    val buscando by vm.buscandoLetra.collectAsState()
    val dormirEn by vm.dormirEn.collectAsState()
    val c = r.cancion?.let { rc -> e.canciones.firstOrNull { it.id == rc.id } ?: rc }
    val vibrar = LocalVibrar.current

    val horizontal = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val dist = distribucionPara(a, horizontal)
    val actividad = LocalContext.current.buscarActivity()
    val vistaAndroid = LocalView.current

    var menu by remember { mutableStateOf(false) }
    var hojaLetra by remember { mutableStateOf(false) }
    var aCarpeta by remember { mutableStateOf(false) }
    var crearCon by remember { mutableStateOf(false) }
    var giroFijo by remember { mutableStateOf(false) }

    // ── Controles que se esconden solos ──
    var mostrar by remember { mutableStateOf(true) }
    var ultimoToque by remember { mutableLongStateOf(System.currentTimeMillis()) }
    fun tocado() { ultimoToque = System.currentTimeMillis(); mostrar = true }
    LaunchedEffect(mostrar, ultimoToque, r.sonando, a.ocultarControlesSeg, menu, hojaLetra) {
        if (mostrar && r.sonando && a.ocultarControlesSeg > 0 && !menu && !hojaLetra) {
            delay(a.ocultarControlesSeg * 1000L)
            mostrar = false
        }
    }

    // ── Pantalla completa de verdad (sin barra de la hora ni botones de Android) ──
    DisposableEffect(a.pantallaCompleta, actividad) {
        val ventana = actividad?.window
        val control = ventana?.let { WindowCompat.getInsetsController(it, vistaAndroid) }
        if (a.pantallaCompleta && control != null) {
            control.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            control.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { control?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    // Al salir del reproductor, el giro vuelve a ser automático
    DisposableEffect(actividad) {
        onDispose { actividad?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    // La pantalla no se apaga mientras ves un video o cantas con la letra
    DisposableEffect(vista, r.sonando, c?.esVideo) {
        vistaAndroid.keepScreenOn = r.sonando && (vista == Vista.CON_LETRA || c?.esVideo == true)
        onDispose { vistaAndroid.keepScreenOn = false }
    }

    // Alturas de los paneles, para que la letra no quede debajo de los botones
    val densidad = LocalDensity.current
    var altoArribaPx by remember { mutableIntStateOf(0) }
    var altoAbajoPx by remember { mutableIntStateOf(0) }
    val padArriba by animateDpAsState(if (mostrar) with(densidad) { altoArribaPx.toDp() } else 18.dp, tween(380), label = "pa")
    val padAbajo by animateDpAsState(if (mostrar) with(densidad) { altoAbajoPx.toDp() } else 24.dp, tween(380), label = "pb")

    // Indicador de doble toque (-10 s / +10 s)
    var salto by remember { mutableIntStateOf(0) }
    var saltoMarca by remember { mutableLongStateOf(0L) }
    LaunchedEffect(saltoMarca) { if (saltoMarca > 0) { delay(700); salto = 0 } }

    // El video se crea una sola vez y se mueve entre acomodos sin parpadear
    val video = remember { movableContentOf { m: Modifier, ajuste: AjusteVideo -> VideoJubi(m, ajuste) } }

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF241D11), Jc.Fondo, Color(0xFF100E0B))))
            .then(if (a.pantallaCompleta) Modifier else Modifier.windowInsetsPadding(WindowInsets.systemBars)),
    ) {
        if (c == null) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text("Elige una canción para empezar.", fontSize = 20.sp, color = Jc.TextoSuave)
                Spacer(Modifier.height(16.dp))
                BotonBorde("Regresar", Icons.Rounded.KeyboardArrowDown) { vm.regresar() }
            }
        } else {

        // ── 1. Contenido (video, portada y letra) ──
        Box(
            Modifier.fillMaxSize().pointerInput(a.dobleToque, mostrar) {
                detectTapGestures(
                    onTap = { if (mostrar) mostrar = false else tocado() },
                    onDoubleTap = if (a.dobleToque) { o ->
                        val izquierda = o.x < size.width / 2f
                        vm.saltar(if (izquierda) -10_000 else 10_000)
                        salto = if (izquierda) -1 else 1
                        saltoMarca = System.currentTimeMillis()
                        vibrar(Toque.LIGERO)
                    } else null,
                )
            },
        ) {
            val vistaLetra: @Composable (Modifier, Boolean) -> Unit = { m, centrada ->
                VistaLetra(
                    letra = letra, posMs = r.posicionMs, escala = a.tamanoLetraCancion,
                    buscando = buscando, sinDatos = a.modoSinDatos,
                    padArriba = padArriba, padAbajo = padAbajo, centrada = centrada, modifier = m,
                    alTocarLinea = { vm.irA(it); vibrar(Toque.LIGERO) },
                    alBuscar = { vm.buscarLetra(c.id) },
                    alSincronizar = { vm.ir(Pantalla.Sincronizar(c.id)) },
                )
            }

            when {
                // Solo video o portada
                vista == Vista.NORMAL -> {
                    if (c.esVideo) video(Modifier.fillMaxSize(), a.ajusteVideo)
                    else PortadaGrande(c, horizontal, padArriba, padAbajo)
                }
                dist == DistLetra.SOLO_LETRA -> {
                    PortadaDeFondo(c)
                    vistaLetra(Modifier.fillMaxSize(), true)
                }
                dist == DistLetra.ENCIMA -> {
                    if (c.esVideo) video(Modifier.fillMaxSize(), a.ajusteVideo) else PortadaDeFondo(c, opaca = false)
                    Subtitulo(letra, r.posicionMs, a.tamanoLetraCancion, padAbajo, Modifier.align(Alignment.BottomCenter))
                }
                dist == DistLetra.IZQUIERDA || dist == DistLetra.DERECHA -> {
                    Row(Modifier.fillMaxSize()) {
                        val visual: @Composable () -> Unit = {
                            Box(Modifier.weight(a.proporcionVideo).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                if (c.esVideo) video(Modifier.fillMaxSize(), a.ajusteVideo)
                                else Portada(c, Modifier.padding(24.dp).fillMaxHeight(.7f).aspectRatio(1f), 24.dp)
                            }
                        }
                        val texto: @Composable () -> Unit = {
                            Box(Modifier.weight(1f - a.proporcionVideo).fillMaxHeight()) { vistaLetra(Modifier.fillMaxSize(), false) }
                        }
                        if (dist == DistLetra.IZQUIERDA) { texto(); visual() } else { visual(); texto() }
                    }
                }
                else -> { // DEBAJO
                    Column(Modifier.fillMaxSize()) {
                        if (c.esVideo) {
                            Spacer(Modifier.height(if (horizontal) 0.dp else padArriba))
                            video(
                                Modifier.fillMaxWidth().then(if (horizontal) Modifier.fillMaxHeight(.55f) else Modifier.aspectRatio(16f / 9f)),
                                a.ajusteVideo,
                            )
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                VistaLetra(
                                    letra = letra, posMs = r.posicionMs, escala = a.tamanoLetraCancion,
                                    buscando = buscando, sinDatos = a.modoSinDatos,
                                    padArriba = 16.dp, padAbajo = padAbajo, centrada = false, modifier = Modifier.fillMaxSize(),
                                    alTocarLinea = { vm.irA(it); vibrar(Toque.LIGERO) },
                                    alBuscar = { vm.buscarLetra(c.id) },
                                    alSincronizar = { vm.ir(Pantalla.Sincronizar(c.id)) },
                                )
                            }
                        } else {
                            Spacer(Modifier.height(padArriba))
                            Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Portada(c, Modifier.size(62.dp), 14.dp)
                                Spacer(Modifier.width(14.dp))
                                TituloCancion(c, centrado = false, chico = true)
                            }
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                VistaLetra(
                                    letra = letra, posMs = r.posicionMs, escala = a.tamanoLetraCancion,
                                    buscando = buscando, sinDatos = a.modoSinDatos,
                                    padArriba = 16.dp, padAbajo = padAbajo, centrada = false, modifier = Modifier.fillMaxSize(),
                                    alTocarLinea = { vm.irA(it); vibrar(Toque.LIGERO) },
                                    alBuscar = { vm.buscarLetra(c.id) },
                                    alSincronizar = { vm.ir(Pantalla.Sincronizar(c.id)) },
                                )
                            }
                        }
                    }
                }
            }

            // Burbuja del doble toque
            if (salto != 0) {
                Box(
                    Modifier.align(if (salto < 0) Alignment.CenterStart else Alignment.CenterEnd).padding(horizontal = 40.dp)
                        .clip(RoundedCornerShape(30.dp)).background(Color.Black.copy(alpha = .55f))
                        .border(1.dp, BordeOro, RoundedCornerShape(30.dp)).padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text(if (salto < 0) "«  10 s" else "10 s  »", color = Jc.OroClaro, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                }
            }
        }

        // ── 2. Panel de arriba ──
        AnimatedVisibility(
            visible = mostrar,
            enter = fadeIn(tween(250)) + slideInVertically(tween(300)) { -it / 2 },
            exit = fadeOut(tween(300)) + slideOutVertically(tween(350)) { -it / 2 },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .78f), Color.Black.copy(alpha = .45f), Color.Transparent)))
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    .padding(bottom = 14.dp)
                    .onSizeChanged { altoArribaPx = it.height },
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vibrar(Toque.CLIC); vm.regresar() }, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Rounded.KeyboardArrowDown, "Regresar", tint = Jc.Texto, modifier = Modifier.size(40.dp))
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("REPRODUCIENDO", fontSize = 12.sp, letterSpacing = 2.5.sp, color = Jc.Oro, fontWeight = FontWeight.Bold)
                        Text(
                            c.titulo + if (c.artista.isNotBlank()) " · ${c.artista}" else "",
                            fontSize = 14.sp, color = Jc.Texto.copy(alpha = .85f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        if (dormirEn != null) Pildora("🌙 Temporizador activo", Jc.OroClaro, Modifier.padding(top = 2.dp))
                    }
                    IconButton(
                        onClick = {
                            vibrar(Toque.CLIC); tocado()
                            giroFijo = true
                            actividad?.requestedOrientation =
                                if (horizontal) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        },
                        modifier = Modifier.size(56.dp),
                    ) { Icon(Icons.Rounded.ScreenRotation, "Girar pantalla", tint = Jc.Texto, modifier = Modifier.size(28.dp)) }
                    IconButton(onClick = { vibrar(Toque.CLIC); menu = true }, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Rounded.MoreVert, "Más opciones", tint = Jc.Texto, modifier = Modifier.size(32.dp))
                    }
                }
                // Modos + dónde va la letra
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChipModo("Normal", vista == Vista.NORMAL, Modifier.weight(1f)) { vibrar(Toque.LIGERO); tocado(); vm.cambiarVista(Vista.NORMAL) }
                    ChipModo("Con letra", vista == Vista.CON_LETRA, Modifier.weight(1f)) { vibrar(Toque.LIGERO); tocado(); vm.cambiarVista(Vista.CON_LETRA) }
                    ChipModo("Karaoke", false, Modifier.weight(1f), etiqueta = "Fase 2", habilitado = false) {}
                    if (vista == Vista.CON_LETRA) {
                        Box(
                            Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Jc.Tarjeta)
                                .border(1.2.dp, BordeOro, RoundedCornerShape(16.dp))
                                .clickable { vibrar(Toque.CLIC); hojaLetra = true },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.ViewQuilt, "Dónde va la letra", tint = Jc.Oro, modifier = Modifier.size(28.dp)) }
                    }
                }
            }
        }

        // ── 3. Panel de abajo ──
        AnimatedVisibility(
            visible = mostrar,
            enter = fadeIn(tween(250)) + slideInVertically(tween(300)) { it / 2 },
            exit = fadeOut(tween(300)) + slideOutVertically(tween(350)) { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .55f), Color.Black.copy(alpha = .85f))))
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    .padding(top = 10.dp)
                    .onSizeChanged { altoAbajoPx = it.height },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Flechita para esconder a mano
                Box(
                    Modifier.clip(RoundedCornerShape(50)).clickable { vibrar(Toque.LIGERO); mostrar = false }
                        .padding(horizontal = 22.dp, vertical = 2.dp),
                ) { Icon(Icons.Rounded.KeyboardDoubleArrowDown, "Esconder controles", tint = Jc.Oro.copy(alpha = .8f), modifier = Modifier.size(30.dp)) }
                Controles(vm, r, c, a, horizontal, alTocar = { tocado() })
            }
        }

        // ── 4. Flechita para volver a mostrar ──
        AnimatedVisibility(
            visible = !mostrar && a.flechitaVisible,
            enter = fadeIn(tween(500, delayMillis = 300)), exit = fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.displayCutout).padding(bottom = 10.dp),
        ) {
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .35f))
                    .border(1.dp, Jc.Oro.copy(alpha = .35f), RoundedCornerShape(50))
                    .clickable { vibrar(Toque.LIGERO); tocado() }
                    .padding(horizontal = 26.dp, vertical = 4.dp),
            ) { Icon(Icons.Rounded.KeyboardArrowUp, "Mostrar controles", tint = Jc.OroClaro.copy(alpha = .8f), modifier = Modifier.size(32.dp)) }
        }
        }
    }

    // ── Hoja: dónde va la letra ──
    if (hojaLetra) {
        val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { hojaLetra = false; tocado() }, sheetState = hoja, containerColor = Jc.Fondo2) {
            HojaDistribucion(a, horizontal, vm)
        }
    }

    // ── Menú de más opciones ──
    if (menu) {
        val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { menu = false; tocado() }, sheetState = hoja, containerColor = Jc.Fondo2) {
            Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 18.dp)) {
                Text("Temporizador para dormir", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
                Text("En la Tanda 3 llega el temporizador completo que diseñamos.", fontSize = 14.sp, color = Jc.TextoSuave)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 45, 60).forEach { m -> BotonBorde("$m", null, Modifier.weight(1f)) { vm.dormir(m); menu = false } }
                }
                if (dormirEn != null) OpcionMenu(Icons.Rounded.Bedtime, "Apagar temporizador") { vm.dormir(null); menu = false }
                Spacer(Modifier.height(12.dp))
                Text("Tamaño de la letra de la canción", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BotonBorde("Más chica", Icons.Rounded.Remove, Modifier.weight(1f)) {
                        vm.cambiarAjustes { it.copy(tamanoLetraCancion = (it.tamanoLetraCancion - .1f).coerceAtLeast(.7f)) }
                    }
                    BotonBorde("Más grande", Icons.Rounded.Add, Modifier.weight(1f)) {
                        vm.cambiarAjustes { it.copy(tamanoLetraCancion = (it.tamanoLetraCancion + .1f).coerceAtMost(2f)) }
                    }
                }
                if (letra?.sincronizada == true) {
                    Spacer(Modifier.height(12.dp))
                    Text("¿La letra va desfasada?", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
                    Text("Cada toque mueve toda la letra medio segundo.", fontSize = 15.sp, color = Jc.TextoSuave)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BotonBorde("Antes", Icons.Rounded.FastRewind, Modifier.weight(1f)) { vm.moverLetra(-500) }
                        BotonBorde("Después", Icons.Rounded.FastForward, Modifier.weight(1f)) { vm.moverLetra(500) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (giroFijo) OpcionMenu(Icons.Rounded.ScreenLockRotation, "Volver al giro automático") {
                    actividad?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED; giroFijo = false; menu = false
                }
                OpcionMenu(Icons.Rounded.Search, "Buscar la letra en internet") { vm.buscarLetra(c?.id ?: return@OpcionMenu); menu = false }
                OpcionMenu(Icons.Rounded.TouchApp, "Sincronizar letra: «Toca al ritmo»") { menu = false; c?.let { vm.ir(Pantalla.Sincronizar(it.id)) } }
                OpcionMenu(Icons.Rounded.PlaylistAdd, "Agregar a una carpeta") { menu = false; aCarpeta = true }
                OpcionMenu(Icons.Rounded.Settings, "Ajustes del reproductor") { menu = false; vm.ir(Pantalla.Ajustes) }
            }
        }
    }
    if (aCarpeta && c != null) DialogoElegirCarpeta(
        e.carpetas, { aCarpeta = false }, { vm.agregarACarpeta(it, listOf(c.id)) }, { aCarpeta = false; crearCon = true },
    )
    if (crearCon && c != null) DialogoCarpeta(null, { crearCon = false }) { n, col, em -> vm.crearCarpeta(n, col, em, listOf(c.id)) }
}

// ───────────────────────── piezas del reproductor ─────────────────────────

@Composable
private fun TituloCancion(c: Cancion, centrado: Boolean, chico: Boolean = false) {
    Column(horizontalAlignment = if (centrado) Alignment.CenterHorizontally else Alignment.Start) {
        Text(
            c.titulo, fontSize = if (chico) 19.sp else 27.sp, fontWeight = FontWeight.ExtraBold, color = Jc.Texto,
            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = if (centrado) TextAlign.Center else TextAlign.Start,
            lineHeight = if (chico) 23.sp else 32.sp,
        )
        if (c.artista.isNotBlank()) Text(c.artista, fontSize = if (chico) 15.sp else 19.sp, color = Jc.Oro, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Portada grande para canciones sin video (modo Normal). */
@Composable
private fun PortadaGrande(c: Cancion, horizontal: Boolean, padArriba: Dp, padAbajo: Dp) {
    Box(Modifier.fillMaxSize()) {
        PortadaDeFondo(c)
        if (horizontal) {
            Row(
                Modifier.fillMaxSize().padding(top = padArriba, bottom = padAbajo).padding(horizontal = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Portada(c, Modifier.fillMaxHeight(.9f).aspectRatio(1f), 24.dp)
                Spacer(Modifier.width(30.dp))
                TituloCancion(c, centrado = false)
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(top = padArriba, bottom = padAbajo).padding(horizontal = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Portada(c, Modifier.fillMaxWidth(.88f).aspectRatio(1f), 26.dp)
                Spacer(Modifier.height(22.dp))
                TituloCancion(c, centrado = true)
            }
        }
    }
}

/** La portada difuminada de fondo, para que la pantalla se vea viva. */
@Composable
private fun BoxScope.PortadaDeFondo(c: Cancion, opaca: Boolean = true) {
    if (c.portadaUri != null) {
        AsyncImage(
            c.portadaUri, null, contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize().blur(if (opaca) 40.dp else 6.dp),
        )
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = if (opaca) .62f else .35f)))
    }
}

@Composable
private fun ChipModo(texto: String, activo: Boolean, modifier: Modifier, etiqueta: String? = null, habilitado: Boolean = true, onClick: () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    Column(
        modifier.heightIn(min = 52.dp).clip(forma)
            .background(if (activo) Jc.Dorado else Brush.verticalGradient(listOf(Jc.Tarjeta2.copy(alpha = .9f), Jc.Tarjeta.copy(alpha = .9f))))
            .border(1.dp, if (activo) Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)) else Brush.linearGradient(listOf(Jc.Oro.copy(alpha = .3f), Jc.Oro.copy(alpha = .1f))), forma)
            .clickable(enabled = habilitado, onClick = onClick).padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text(
            texto, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            color = when { activo -> Jc.Fondo; habilitado -> Jc.Texto; else -> Jc.TextoSuave.copy(alpha = .55f) },
        )
        if (etiqueta != null) Text(etiqueta, fontSize = 11.sp, color = Jc.Oro.copy(alpha = .8f))
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoJubi(modifier: Modifier, ajuste: AjusteVideo) {
    AndroidView(
        modifier = modifier.background(Color.Black),
        factory = { ctx ->
            PlayerView(ctx).apply {
                player = Reproductor.obtener(ctx)
                useController = false
                setShutterBackgroundColor(android.graphics.Color.BLACK)
            }
        },
        update = {
            it.resizeMode = if (ajuste == AjusteVideo.LLENAR) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            else AspectRatioFrameLayout.RESIZE_MODE_FIT
        },
        onRelease = { it.player = null },
    )
}

/** Letra encima del video, estilo subtítulo de cine: renglón actual y el siguiente. */
@Composable
private fun Subtitulo(letra: Letra?, posMs: Long, escala: Float, padAbajo: Dp, modifier: Modifier) {
    val l = letra?.takeIf { it.sincronizada && it.lineas.isNotEmpty() } ?: return
    val i = l.indiceEn(posMs)
    val actual = l.lineas.getOrNull(i)?.texto.orEmpty()
    val siguiente = l.lineas.getOrNull(i + 1)?.texto.orEmpty()
    val sombra = Shadow(Color.Black, Offset(0f, 3f), 10f)
    Column(
        modifier.fillMaxWidth().padding(bottom = padAbajo + 12.dp).padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedContent(
            targetState = actual,
            transitionSpec = { (fadeIn(tween(250)) + slideInVertically(tween(300)) { it / 3 }) togetherWith fadeOut(tween(180)) },
            label = "sub",
        ) { t ->
            if (t.isNotBlank()) Text(
                t, textAlign = TextAlign.Center, fontWeight = FontWeight.ExtraBold,
                style = TextStyle(fontSize = (26 * escala).sp, lineHeight = (33 * escala).sp, color = Jc.OroClaro, shadow = sombra),
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = .45f)).padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
        if (siguiente.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                siguiente, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontSize = (18 * escala).sp, color = Color.White.copy(alpha = .78f), shadow = sombra),
            )
        }
    }
}

/** La letra que avanza sola, como en Spotify: la línea actual se ilumina en dorado. */
@Composable
private fun VistaLetra(
    letra: Letra?, posMs: Long, escala: Float, buscando: Boolean, sinDatos: Boolean,
    padArriba: Dp, padAbajo: Dp, centrada: Boolean, modifier: Modifier,
    alTocarLinea: (Long) -> Unit, alBuscar: () -> Unit, alSincronizar: () -> Unit,
) {
    if (letra == null || letra.lineas.isEmpty()) {
        Column(
            modifier.padding(top = padArriba, bottom = padAbajo).padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            if (buscando) {
                CircularProgressIndicator(color = Jc.Oro, modifier = Modifier.size(54.dp))
                Spacer(Modifier.height(14.dp))
                Text("Buscando la letra…", fontSize = 20.sp, color = Jc.Texto)
            } else {
                Text("🎤", fontSize = 44.sp)
                Text("Esta canción todavía no tiene letra", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                if (!sinDatos) BotonBorde("Buscar en internet", Icons.Rounded.Search, Modifier.fillMaxWidth()) { alBuscar() }
                Spacer(Modifier.height(10.dp))
                BotonBorde("Pegarla y sincronizarla", Icons.Rounded.TouchApp, Modifier.fillMaxWidth()) { alSincronizar() }
            }
        }
        return
    }

    val estado = rememberLazyListState()
    val actual = letra.indiceEn(posMs)
    var pausaHasta by remember { mutableLongStateOf(0L) }
    var autoMoviendo by remember { mutableStateOf(false) }

    LaunchedEffect(estado.isScrollInProgress) {
        if (estado.isScrollInProgress && !autoMoviendo) pausaHasta = System.currentTimeMillis() + 4000
    }
    LaunchedEffect(actual, letra) {
        if (!letra.sincronizada || actual < 0) return@LaunchedEffect
        val espera = pausaHasta - System.currentTimeMillis()
        if (espera > 0) delay(espera)
        autoMoviendo = true
        runCatching { estado.animateScrollToItem((actual - 2).coerceAtLeast(0)) }
        autoMoviendo = false
    }

    LazyColumn(
        state = estado,
        modifier = modifier,
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = padArriba + 12.dp, bottom = padAbajo + 180.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = if (centrada) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        if (!letra.sincronizada) item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Jc.Tarjeta).padding(14.dp)) {
                Text("Esta letra no tiene tiempos, por eso no avanza sola.", fontSize = 16.sp, color = Jc.OroClaro)
                Spacer(Modifier.height(8.dp))
                BotonBorde("Sincronizarla", Icons.Rounded.TouchApp, Modifier.fillMaxWidth()) { alSincronizar() }
            }
        }
        itemsIndexed(letra.lineas) { i, l ->
            val esActual = letra.sincronizada && i == actual
            val yaPaso = letra.sincronizada && i < actual
            val color by animateColorAsState(
                when { !letra.sincronizada -> Jc.Texto; esActual -> Jc.OroClaro; yaPaso -> Jc.Texto.copy(alpha = .38f); else -> Jc.Texto.copy(alpha = .72f) },
                tween(350), label = "c",
            )
            val tam by animateFloatAsState(if (esActual) 1.14f else 1f, tween(350), label = "t")
            val base = 25f * escala
            Text(
                l.texto.ifBlank { "♪" },
                fontSize = (base * tam).sp, lineHeight = (base * tam * 1.3f).sp,
                fontWeight = if (esActual) FontWeight.ExtraBold else FontWeight.Bold,
                color = color,
                textAlign = if (centrada) TextAlign.Center else TextAlign.Start,
                style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = .6f), Offset(0f, 2f), 8f)),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .then(if (letra.sincronizada) Modifier.clickable { alTocarLinea(l.tiempoMs) } else Modifier)
                    .padding(vertical = 4.dp, horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun Controles(
    vm: AppViewModel, r: EstadoReproduccion, c: Cancion, a: Ajustes, horizontal: Boolean, alTocar: () -> Unit,
) {
    val k = a.escalaControles.coerceIn(.7f, 1.3f)
    val dur = r.duracionMs.coerceAtLeast(1)
    val progreso = (r.posicionMs.toFloat() / dur).coerceIn(0f, 1f)
    val vibrar = LocalVibrar.current

    Column(
        Modifier.fillMaxWidth().padding(horizontal = if (horizontal) 36.dp else 18.dp).padding(bottom = 10.dp),
    ) {
        BarraProgreso(progreso, r.duracionMs, k) { f -> alTocar(); vm.irA((f * dur).toLong()) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Text(tiempo(r.posicionMs), fontSize = (15 * k).sp, color = Jc.TextoSuave)
            Spacer(Modifier.weight(1f))
            Text(
                if (a.tiempoRestante) "-" + tiempo((r.duracionMs - r.posicionMs).coerceAtLeast(0)) else tiempo(r.duracionMs),
                fontSize = (15 * k).sp, color = if (a.tiempoRestante) Jc.Oro else Jc.TextoSuave,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                    vibrar(Toque.LIGERO); alTocar(); vm.cambiarAjustes { it.copy(tiempoRestante = !it.tiempoRestante) }
                }.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = if (horizontal) Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally) else Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BotonRedondo(Icons.Rounded.Shuffle, if (r.aleatorio) "Aleatorio encendido" else "Aleatorio apagado", 50.dp * k, encendido = r.aleatorio) { alTocar(); vm.alternarAleatorio() }
            BotonRedondo(Icons.Rounded.SkipPrevious, "Anterior", 62.dp * k) { alTocar(); vm.anterior() }
            Box(contentAlignment = Alignment.Center) {
                BotonRedondo(if (r.sonando) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (r.sonando) "Pausa" else "Reproducir", 84.dp * k, principal = true) { alTocar(); vm.playPausa() }
                if (r.cargando) CircularProgressIndicator(color = Jc.OroClaro, modifier = Modifier.size(92.dp * k), strokeWidth = 3.dp)
            }
            BotonRedondo(Icons.Rounded.SkipNext, "Siguiente", 62.dp * k, activo = r.haySiguiente) { alTocar(); vm.siguiente() }
            BotonRedondo(
                if (r.repetir == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                when (r.repetir) { Player.REPEAT_MODE_ONE -> "Repetir esta canción"; Player.REPEAT_MODE_ALL -> "Repetir todo"; else -> "No repetir" },
                50.dp * k, encendido = r.repetir != Player.REPEAT_MODE_OFF,
            ) { alTocar(); vm.alternarRepetir() }
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    r.aleatorio && r.repetir != Player.REPEAT_MODE_OFF -> "Al azar · repitiendo"
                    r.aleatorio -> "Al azar"
                    r.repetir == Player.REPEAT_MODE_ONE -> "Repite esta canción"
                    r.repetir == Player.REPEAT_MODE_ALL -> "Repite la lista"
                    else -> ""
                },
                fontSize = 14.sp, color = Jc.Oro, modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { vibrar(Toque.CLIC); alTocar(); vm.favorita(c.id) }, modifier = Modifier.size(52.dp)) {
                Icon(
                    if (c.favorita) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (c.favorita) "Quitar de favoritas" else "Agregar a favoritas",
                    tint = if (c.favorita) Color(0xFFFF6F91) else Jc.TextoSuave, modifier = Modifier.size((32 * k).dp),
                )
            }
        }
    }
}

// ───────────────────────── hoja: dónde va la letra ─────────────────────────

@Composable
fun HojaDistribucion(a: Ajustes, horizontal: Boolean, vm: AppViewModel) {
    val vibrar = LocalVibrar.current
    val opciones = if (horizontal) listOf(DistLetra.DERECHA, DistLetra.IZQUIERDA, DistLetra.DEBAJO, DistLetra.ENCIMA, DistLetra.SOLO_LETRA)
    else listOf(DistLetra.DEBAJO, DistLetra.ENCIMA, DistLetra.SOLO_LETRA)
    val elegida = distribucionPara(a, horizontal)
    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 20.dp)) {
        Text("¿Dónde quieres la letra?", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Jc.Oro)
        Text(
            if (horizontal) "Esta elección se guarda para cuando tengas el celular acostado."
            else "Esta elección se guarda para cuando tengas el celular de pie.",
            fontSize = 15.sp, color = Jc.TextoSuave,
        )
        Spacer(Modifier.height(14.dp))
        opciones.chunked(if (horizontal) 3 else 3).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                fila.forEach { d ->
                    MiniaturaDist(d, horizontal, d == elegida, a.proporcionVideo, Modifier.weight(1f)) {
                        vibrar(Toque.LIGERO)
                        vm.cambiarAjustes { if (horizontal) it.copy(distHorizontal = d) else it.copy(distVertical = d) }
                        vm.cambiarVista(Vista.CON_LETRA)
                    }
                }
                repeat(3 - fila.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (horizontal && (elegida == DistLetra.IZQUIERDA || elegida == DistLetra.DERECHA)) {
            Spacer(Modifier.height(6.dp))
            Text("¿Cuánto espacio para el video?", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(.4f to "40 / 60", .5f to "50 / 50", .6f to "60 / 40").forEach { (p, t) ->
                    MiniaturaProporcion(p, t, kotlin.math.abs(a.proporcionVideo - p) < .01f, elegida == DistLetra.IZQUIERDA, Modifier.weight(1f)) {
                        vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(proporcionVideo = p) }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Videos", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OpcionTexto("Completo", "Se ve todo el video", a.ajusteVideo == AjusteVideo.COMPLETO, Modifier.weight(1f)) {
                vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(ajusteVideo = AjusteVideo.COMPLETO) }
            }
            OpcionTexto("Llenar pantalla", "Sin franjas negras (recorta un poco)", a.ajusteVideo == AjusteVideo.LLENAR, Modifier.weight(1f)) {
                vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(ajusteVideo = AjusteVideo.LLENAR) }
            }
        }
    }
}

fun nombreDist(d: DistLetra) = when (d) {
    DistLetra.DEBAJO -> "Debajo"
    DistLetra.ENCIMA -> "Encima (subtítulo)"
    DistLetra.IZQUIERDA -> "A la izquierda"
    DistLetra.DERECHA -> "A la derecha"
    DistLetra.SOLO_LETRA -> "Solo letra"
}

/** Dibujo pequeño de cómo se verá cada acomodo. */
@Composable
fun MiniaturaDist(d: DistLetra, horizontal: Boolean, elegida: Boolean, proporcion: Float, modifier: Modifier, onClick: () -> Unit) {
    val forma = RoundedCornerShape(18.dp)
    Column(
        modifier.clip(forma).background(if (elegida) Jc.Oro.copy(alpha = .14f) else Jc.Tarjeta)
            .border(if (elegida) 2.dp else 1.dp, if (elegida) BordeOro else Brush.linearGradient(listOf(Jc.Linea, Jc.Linea)), forma)
            .clickable(onClick = onClick).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(if (horizontal) 1.6f else .62f)) { dibujarDist(d, proporcion) }
        Spacer(Modifier.height(6.dp))
        Text(nombreDist(d), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (elegida) Jc.OroClaro else Jc.Texto, textAlign = TextAlign.Center, maxLines = 2)
    }
}

private fun DrawScope.dibujarDist(d: DistLetra, prop: Float) {
    val w = size.width; val h = size.height
    val marco = CornerRadius(w * .06f)
    drawRoundRect(Color(0xFF0E0C09), cornerRadius = marco)
    drawRoundRect(Jc.Oro.copy(alpha = .5f), cornerRadius = marco, style = Stroke(2f))
    val videoColor = Color(0xFF2C5CC0).copy(alpha = .85f)
    fun video(x: Float, y: Float, ww: Float, hh: Float) {
        drawRoundRect(videoColor, Offset(x, y), Size(ww, hh), CornerRadius(6f))
        // triangulito de "play"
        val cx = x + ww / 2; val cy = y + hh / 2; val t = minOf(ww, hh) * .16f
        val p = androidx.compose.ui.graphics.Path().apply { moveTo(cx - t * .6f, cy - t); lineTo(cx + t, cy); lineTo(cx - t * .6f, cy + t); close() }
        drawPath(p, Color.White.copy(alpha = .8f))
    }
    fun lineas(x: Float, y: Float, ww: Float, hh: Float, centro: Boolean = false) {
        val n = 5; val paso = hh / (n + 1)
        for (k in 1..n) {
            val largo = ww * (if (k == 3) .9f else listOf(.7f, .55f, .9f, .65f, .5f)[k - 1])
            val xx = if (centro) x + (ww - largo) / 2 else x
            drawRoundRect(
                if (k == 3) Jc.OroClaro else Color.White.copy(alpha = .4f),
                Offset(xx, y + paso * k - (if (k == 3) 3f else 2f)), Size(largo, if (k == 3) 6f else 4f), CornerRadius(3f),
            )
        }
    }
    val m = w * .07f
    when (d) {
        DistLetra.DEBAJO -> { val vh = (h - 2 * m) * .42f; video(m, m, w - 2 * m, vh); lineas(m, m + vh, w - 2 * m, h - 2 * m - vh) }
        DistLetra.ENCIMA -> {
            video(m, m, w - 2 * m, h - 2 * m)
            drawRoundRect(Color.Black.copy(alpha = .6f), Offset(w * .18f, h * .72f), Size(w * .64f, h * .1f), CornerRadius(6f))
            drawRoundRect(Jc.OroClaro, Offset(w * .24f, h * .755f), Size(w * .52f, 5f), CornerRadius(3f))
        }
        DistLetra.SOLO_LETRA -> lineas(m * 2, m, w - 4 * m, h - 2 * m, centro = true)
        DistLetra.IZQUIERDA, DistLetra.DERECHA -> {
            val vw = (w - 2 * m) * prop
            if (d == DistLetra.DERECHA) { video(m, m, vw - m / 2, h - 2 * m); lineas(m + vw + m / 2, m, w - 2 * m - vw - m / 2, h - 2 * m) }
            else { lineas(m, m, w - 2 * m - vw - m / 2, h - 2 * m); video(w - m - vw + m / 2, m, vw - m / 2, h - 2 * m) }
        }
    }
}

@Composable
private fun MiniaturaProporcion(p: Float, texto: String, elegida: Boolean, letraIzquierda: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    Column(
        modifier.clip(forma).background(if (elegida) Jc.Oro.copy(alpha = .14f) else Jc.Tarjeta)
            .border(if (elegida) 2.dp else 1.dp, if (elegida) BordeOro else Brush.linearGradient(listOf(Jc.Linea, Jc.Linea)), forma)
            .clickable(onClick = onClick).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1.7f)) {
            dibujarDist(if (letraIzquierda) DistLetra.IZQUIERDA else DistLetra.DERECHA, p)
        }
        Spacer(Modifier.height(4.dp))
        Text(texto, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (elegida) Jc.OroClaro else Jc.Texto)
    }
}

@Composable
fun OpcionTexto(titulo: String, detalle: String, elegida: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    Column(
        modifier.clip(forma).background(if (elegida) Jc.Oro.copy(alpha = .14f) else Jc.Tarjeta)
            .border(if (elegida) 2.dp else 1.dp, if (elegida) BordeOro else Brush.linearGradient(listOf(Jc.Linea, Jc.Linea)), forma)
            .clickable(onClick = onClick).padding(12.dp),
    ) {
        Text(titulo, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (elegida) Jc.OroClaro else Jc.Texto)
        Text(detalle, fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave)
    }
}

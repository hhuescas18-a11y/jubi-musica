package com.vidayretiroconh.jubimusica.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.media.AudioManager
import android.provider.Settings
import android.view.LayoutInflater
import android.view.TextureView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ZoomOutMap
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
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
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.vidayretiroconh.jubimusica.R
import com.vidayretiroconh.jubimusica.data.Ajustes
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.data.Escena
import com.vidayretiroconh.jubimusica.data.Letra
import com.vidayretiroconh.jubimusica.data.Ondas
import com.vidayretiroconh.jubimusica.playback.Reproductor
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.EstadoReproduccion
import com.vidayretiroconh.jubimusica.ui.Pantalla
import com.vidayretiroconh.jubimusica.ui.components.BarraProgreso
import com.vidayretiroconh.jubimusica.ui.components.BordeOro
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonRedondo
import com.vidayretiroconh.jubimusica.ui.components.DeslizadorOro
import com.vidayretiroconh.jubimusica.ui.components.FondoMusical
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Pildora
import com.vidayretiroconh.jubimusica.ui.components.Portada
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.components.cristal
import com.vidayretiroconh.jubimusica.ui.components.tiempo
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/** Busca la Activity aunque el contexto venga envuelto. */
tailrec fun Context.buscarActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.buscarActivity()
    else -> null
}

fun nombreEscena(e: Escena, esVideo: Boolean = true) = when (e) {
    Escena.SOLO_VIDEO -> if (esVideo) "Solo video" else "Solo portada"
    Escena.SUBTITULO -> "Con subtítulo"
    Escena.VIDEO_LETRA -> if (esVideo) "Video y letra" else "Portada y letra"
    Escena.SOLO_LETRA -> "Solo letra"
}

private enum class Lado { IZQ, DER }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaReproductor(vm: AppViewModel) {
    val r by vm.repro.collectAsState()
    val e by vm.biblioteca.collectAsState()
    val letra by vm.letra.collectAsState()
    val a by vm.ajustes.collectAsState()
    val buscando by vm.buscandoLetra.collectAsState()
    val dormirEn by vm.dormirEn.collectAsState()
    val c = r.cancion?.let { rc -> e.canciones.firstOrNull { it.id == rc.id } ?: rc }
    val vibrar = LocalVibrar.current
    val ctx = LocalContext.current

    val horizontal = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val escena = if (horizontal) a.escenaHorizontal else a.escenaVertical
    val dividida = horizontal && escena == Escena.VIDEO_LETRA
    val actividad = ctx.buscarActivity()
    val vistaAndroid = LocalView.current

    var menu by remember { mutableStateOf(false) }
    var hojaVista by remember { mutableStateOf(false) }
    var aCarpeta by remember { mutableStateOf(false) }
    var crearCon by remember { mutableStateOf(false) }
    var giroFijo by remember { mutableStateOf(false) }
    var bloqueado by remember { mutableStateOf(false) }
    var verCandado by remember { mutableLongStateOf(0L) }

    // ── Controles que se esconden solos ──
    var mostrar by remember { mutableStateOf(true) }
    var ultimoToque by remember { mutableLongStateOf(System.currentTimeMillis()) }
    fun tocado() { ultimoToque = System.currentTimeMillis(); mostrar = true }
    LaunchedEffect(mostrar, ultimoToque, r.sonando, a.ocultarControlesSeg, menu, hojaVista) {
        if (mostrar && r.sonando && a.ocultarControlesSeg > 0 && !menu && !hojaVista) {
            delay(a.ocultarControlesSeg * 1000L)
            mostrar = false
        }
    }
    LaunchedEffect(bloqueado) { if (bloqueado) mostrar = false }

    // ── Pantalla completa de verdad ──
    DisposableEffect(a.pantallaCompleta, actividad) {
        val control = actividad?.window?.let { WindowCompat.getInsetsController(it, vistaAndroid) }
        if (a.pantallaCompleta && control != null) {
            control.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            control.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { control?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    // Al salir: giro automático y brillo del sistema
    DisposableEffect(actividad) {
        onDispose {
            actividad?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            actividad?.window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = -1f } }
        }
    }
    DisposableEffect(r.sonando) {
        vistaAndroid.keepScreenOn = r.sonando
        onDispose { vistaAndroid.keepScreenOn = false }
    }

    // Alturas de los paneles, para que la letra no quede debajo de los botones
    val densidad = LocalDensity.current
    var altoArribaPx by remember { mutableIntStateOf(0) }
    var altoAbajoPx by remember { mutableIntStateOf(0) }
    val panelesEncima = !dividida
    val padArriba by animateDpAsState(if (mostrar && panelesEncima) with(densidad) { altoArribaPx.toDp() } else 20.dp, tween(380), label = "pa")
    val padAbajo by animateDpAsState(if (mostrar && panelesEncima) with(densidad) { altoAbajoPx.toDp() } else 28.dp, tween(380), label = "pb")

    // Doble toque, gestos y zoom
    var salto by remember { mutableIntStateOf(0) }
    var saltoMarca by remember { mutableLongStateOf(0L) }
    LaunchedEffect(saltoMarca) { if (saltoMarca > 0) { delay(750); salto = 0 } }
    var zoom by remember(c?.id) { mutableFloatStateOf(1f) }
    var desX by remember(c?.id) { mutableFloatStateOf(0f) }
    var desY by remember(c?.id) { mutableFloatStateOf(0f) }
    var indicador by remember { mutableStateOf<Pair<Lado, Float>?>(null) }
    var indicadorMarca by remember { mutableLongStateOf(0L) }
    LaunchedEffect(indicadorMarca) { if (indicadorMarca > 0) { delay(900); indicador = null } }

    // Luz ambiental: colores de las orillas del video
    var luzArriba by remember { mutableStateOf(Jc.Fondo) }
    var luzAbajo by remember { mutableStateOf(Jc.Fondo) }
    val luzA by animateColorAsState(if (a.luzAmbiental && c?.esVideo == true) luzArriba else Jc.Fondo, tween(900), label = "la")
    val luzB by animateColorAsState(if (a.luzAmbiental && c?.esVideo == true) luzAbajo else Jc.Fondo, tween(900), label = "lb")

    val audio = remember { ctx.getSystemService(AudioManager::class.java) }
    var volumenFr by remember { mutableFloatStateOf(0f) }
    var brilloFr by remember { mutableFloatStateOf(-1f) }
    fun deslizar(lado: Lado, delta: Float) {
        if (lado == Lado.DER && audio != null) {
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (indicador?.first != Lado.DER) volumenFr = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat()
            volumenFr = (volumenFr + delta * 1.3f).coerceIn(0f, 1f)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (volumenFr * max).roundToInt(), 0)
            indicador = Lado.DER to volumenFr
        } else if (lado == Lado.IZQ && actividad != null) {
            if (brilloFr < 0f || indicador?.first != Lado.IZQ) {
                val actual = actividad.window.attributes.screenBrightness
                brilloFr = if (actual >= 0f) actual else runCatching {
                    Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
                }.getOrDefault(.5f)
            }
            brilloFr = (brilloFr + delta * 1.3f).coerceIn(.02f, 1f)
            actividad.window.attributes = actividad.window.attributes.apply { screenBrightness = brilloFr }
            indicador = Lado.IZQ to brilloFr
        }
        indicadorMarca = System.currentTimeMillis()
    }

    // El video se crea una sola vez y se mueve entre escenas sin parpadear
    val alColor: (Color, Color) -> Unit = { arriba, abajo -> luzArriba = arriba; luzAbajo = abajo }
    val video = remember { movableContentOf { m: Modifier, conLuz: Boolean, llenar: Boolean -> VideoJubi(m, if (conLuz) alColor else null, llenar) } }

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(lerp(Jc.Fondo, luzA, .55f), Jc.Fondo, lerp(Jc.Fondo, luzB, .55f))))
            .then(if (a.pantallaCompleta) Modifier else Modifier.windowInsetsPadding(WindowInsets.systemBars))
            .pointerInput(a.dobleToque, a.saltoSeg, mostrar, bloqueado) {
                if (bloqueado) return@pointerInput
                detectTapGestures(
                    onTap = { if (mostrar) mostrar = false else tocado() },
                    onDoubleTap = if (a.dobleToque) { o ->
                        val izquierda = o.x < size.width / 2f
                        vm.saltar(if (izquierda) -a.saltoSeg * 1000L else a.saltoSeg * 1000L)
                        salto = if (izquierda) -1 else 1
                        saltoMarca = System.currentTimeMillis()
                        vibrar(Toque.LIGERO)
                    } else null,
                )
            },
    ) {
        if (c == null) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text("Elige una canción para empezar.", fontSize = 18.sp, color = Jc.TextoSuave)
                Spacer(Modifier.height(16.dp))
                BotonBorde("Regresar", Icons.Rounded.KeyboardArrowDown) { vm.regresar() }
            }
        } else {
            // ── Piezas reutilizables de la escena ──
            val gestos: Modifier = Modifier.pointerInput(a.gestosVideo, bloqueado, c.id) {
                if (bloqueado) return@pointerInput
                awaitEachGesture {
                    val primero = awaitFirstDown(requireUnconsumed = false)
                    val lado = if (primero.position.x < size.width / 2f) Lado.IZQ else Lado.DER
                    var modo = 0 // 0 por decidir · 1 zoom · 2 volumen/brillo · 3 mover zoom
                    var totalX = 0f; var totalY = 0f
                    do {
                        val ev = awaitPointerEvent()
                        val dedos = ev.changes.count { it.pressed }
                        if (dedos >= 2 && c.esVideo) {
                            modo = 1
                            val z = ev.calculateZoom(); val p = ev.calculatePan()
                            zoom = (zoom * z).coerceIn(1f, 4f)
                            val limX = (zoom - 1f) * size.width / 2f; val limY = (zoom - 1f) * size.height / 2f
                            desX = (desX + p.x).coerceIn(-limX, limX); desY = (desY + p.y).coerceIn(-limY, limY)
                            ev.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (modo != 1) {
                            val ch = ev.changes.firstOrNull { it.id == primero.id } ?: ev.changes.first()
                            val d = ch.positionChange()
                            totalX += d.x; totalY += d.y
                            if (modo == 0) {
                                val lejos = abs(totalX) > viewConfiguration.touchSlop || abs(totalY) > viewConfiguration.touchSlop
                                if (lejos && zoom > 1.02f && c.esVideo) modo = 3
                                else if (lejos && a.gestosVideo && abs(totalY) > abs(totalX) * 1.4f) modo = 2
                            }
                            if (modo == 2) { deslizar(lado, -d.y / size.height); ch.consume() }
                            if (modo == 3) {
                                val limX = (zoom - 1f) * size.width / 2f; val limY = (zoom - 1f) * size.height / 2f
                                desX = (desX + d.x).coerceIn(-limX, limX); desY = (desY + d.y).coerceIn(-limY, limY)
                                ch.consume()
                            }
                        }
                    } while (ev.changes.any { it.pressed })
                }
            }
            val visual: @Composable (Modifier, Boolean, Boolean) -> Unit = { m, grande, llenar ->
                Box(m.clipToBounds().then(gestos), contentAlignment = Alignment.Center) {
                    if (c.esVideo) {
                        video(
                            Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = desX; translationY = desY },
                            a.luzAmbiental, llenar,
                        )
                    } else {
                        PortadaConOndas(c, a.ondas, r.sonando, grande, horizontal)
                    }
                }
            }
            val vistaLetra: @Composable (Modifier, Boolean, Dp, Dp) -> Unit = { m, centrada, pa, pb ->
                VistaLetra(
                    letra = letra, posMs = r.posicionMs, escala = a.tamanoLetraCancion,
                    buscando = buscando, sinDatos = a.sinInternet, padArriba = pa, padAbajo = pb,
                    centrada = centrada, tocarSalta = a.tocarLetraSalta, modifier = m,
                    alTocarLinea = { vm.irA(it); vibrar(Toque.LIGERO) },
                    alBuscar = { vm.buscarLetra(c.id) },
                    alSincronizar = { vm.ir(Pantalla.Sincronizar(c.id)) },
                )
            }

            // ── 1. La escena ──
            when (escena) {
                Escena.SOLO_VIDEO -> visual(Modifier.fillMaxSize(), true, false)
                Escena.SUBTITULO -> {
                    visual(Modifier.fillMaxSize(), true, false)
                    Subtitulo(letra, r.posicionMs, a.tamanoLetraCancion, padAbajo, Modifier.align(Alignment.BottomCenter))
                }
                Escena.SOLO_LETRA -> {
                    // de fondo, el video o la portada borrosos y oscurecidos
                    if (c.esVideo) {
                        video(Modifier.fillMaxSize().blur(28.dp).graphicsLayer { alpha = .55f }, false, true)
                        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = .35f)))
                    } else PortadaDeFondo(c)
                    FondoMusical(a.ondas, r.sonando, Modifier.matchParentSize())
                    vistaLetra(Modifier.fillMaxSize(), true, padArriba, padAbajo)
                }
                Escena.VIDEO_LETRA -> if (horizontal) {
                    Row(Modifier.fillMaxSize()) {
                        val pv = a.videoHorizontal.coerceIn(.4f, .75f)
                        val ladoVideo: @Composable () -> Unit = {
                            Box(Modifier.weight(pv).fillMaxHeight()) {
                                visual(Modifier.fillMaxSize(), false, false)
                                // En pantalla dividida, los controles viven solo sobre el video
                                Paneles(
                                    vm, r, c, a, horizontal = true, mostrar = mostrar, dormirEn = dormirEn,
                                    alTocar = { tocado() }, alOcultar = { mostrar = false },
                                    alVista = { hojaVista = true }, alMenu = { menu = true },
                                    alGirar = { giroFijo = true; girar(actividad, horizontal) },
                                    alBloquear = { bloqueado = true; verCandado = System.currentTimeMillis() },
                                    alAltoArriba = {}, alAltoAbajo = {},
                                )
                            }
                        }
                        val ladoLetra: @Composable () -> Unit = {
                            Box(Modifier.weight(1f - pv).fillMaxHeight().background(Color.Black.copy(alpha = .25f))) {
                                FondoMusical(a.ondas, r.sonando, Modifier.matchParentSize())
                                vistaLetra(Modifier.fillMaxSize(), false, 8.dp, 8.dp)
                            }
                        }
                        if (a.letraIzquierda) { ladoLetra(); ladoVideo() } else { ladoVideo(); ladoLetra() }
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        val alturaVideo = if (a.videoVertical <= 0f) {
                            Modifier.fillMaxWidth().then(if (c.esVideo) Modifier.aspectRatio(16f / 9f) else Modifier.fillMaxHeight(.42f))
                        } else Modifier.fillMaxWidth().fillMaxHeight(a.videoVertical.coerceIn(.2f, .75f))
                        if (c.esVideo) Spacer(Modifier.height(if (a.videoVertical <= 0f) padArriba else 0.dp))
                        // con más espacio que su tamaño natural, el video llena su caja recortando los lados (como TikTok)
                        visual(alturaVideo, false, a.videoVertical >= .3f)
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            FondoMusical(a.ondas, r.sonando, Modifier.matchParentSize())
                            vistaLetra(Modifier.fillMaxSize(), true, 4.dp, padAbajo)
                        }
                    }
                }
            }

            // Burbuja del doble toque
            if (salto != 0) {
                Box(
                    Modifier.align(if (salto < 0) Alignment.CenterStart else Alignment.CenterEnd).padding(horizontal = 40.dp)
                        .cristal(RoundedCornerShape(30.dp), activo = true).padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text(if (salto < 0) "«  ${a.saltoSeg} s" else "${a.saltoSeg} s  »", color = Jc.OroClaro, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
            // Indicador de volumen o brillo
            indicador?.let { (lado, valor) -> IndicadorGesto(lado, valor, Modifier.align(Alignment.Center)) }
            // Zoom activo
            if (zoom > 1.02f && c.esVideo) {
                Row(
                    Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.displayCutout).padding(top = if (mostrar) 120.dp else 16.dp)
                        .cristal(RoundedCornerShape(50)).clickable { zoom = 1f; desX = 0f; desY = 0f; vibrar(Toque.LIGERO) }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.ZoomOutMap, null, tint = Jc.OroClaro, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Zoom ${"%.1f".format(zoom)}× · tocar para quitar", fontSize = 13.sp, color = Jc.Texto)
                }
            }

            // ── 2. Paneles sobre toda la pantalla (excepto en pantalla dividida) ──
            if (!dividida) {
                Paneles(
                    vm, r, c, a, horizontal = horizontal, mostrar = mostrar, dormirEn = dormirEn,
                    alTocar = { tocado() }, alOcultar = { mostrar = false },
                    alVista = { hojaVista = true }, alMenu = { menu = true },
                    alGirar = { giroFijo = true; girar(actividad, horizontal) },
                    alBloquear = { bloqueado = true; verCandado = System.currentTimeMillis() },
                    alAltoArriba = { altoArribaPx = it }, alAltoAbajo = { altoAbajoPx = it },
                )
            }

            // ── 3. Flechita para volver a mostrar ──
            AnimatedVisibility(
                visible = !mostrar && a.flechitaVisible && !bloqueado,
                enter = fadeIn(tween(500, delayMillis = 300)), exit = fadeOut(tween(150)),
                modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.displayCutout).padding(bottom = 10.dp),
            ) {
                Box(
                    Modifier.cristal(RoundedCornerShape(50)).clickable { vibrar(Toque.LIGERO); tocado() }
                        .padding(horizontal = 24.dp, vertical = 3.dp),
                ) { Icon(Icons.Rounded.KeyboardArrowUp, "Mostrar controles", tint = Jc.OroClaro.copy(alpha = .8f), modifier = Modifier.size(28.dp)) }
            }

            // ── 4. Candado ──
            if (bloqueado) {
                Box(
                    Modifier.fillMaxSize().pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { verCandado = System.currentTimeMillis() },
                            onLongPress = { bloqueado = false; vibrar(Toque.EXITO); tocado() },
                        )
                    },
                ) {
                    var visibleCandado by remember { mutableStateOf(true) }
                    LaunchedEffect(verCandado) { visibleCandado = true; delay(2500); visibleCandado = false }
                    AnimatedVisibility(visibleCandado, Modifier.align(Alignment.TopCenter).padding(top = 30.dp), enter = fadeIn(), exit = fadeOut()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(64.dp).cristal(CircleShape, activo = true), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Lock, null, tint = Jc.OroClaro, modifier = Modifier.size(30.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Pantalla bloqueada · mantén presionado para desbloquear", fontSize = 13.sp, color = Jc.Texto,
                                modifier = Modifier.cristal(RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 5.dp))
                        }
                    }
                }
            }
        }
    }

    // ── Hoja: Vista (escenas) ──
    if (hojaVista && c != null) {
        val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { hojaVista = false; tocado() }, sheetState = hoja, containerColor = Jc.Fondo2) {
            HojaEscenas(a, horizontal, c.esVideo, vm)
        }
    }

    // ── Menú de más opciones ──
    if (menu) {
        val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { menu = false; tocado() }, sheetState = hoja, containerColor = Jc.Fondo2) {
            Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 18.dp)) {
                TituloHoja("Temporizador para dormir")
                Text("En la Tanda 3 llega el temporizador completo que diseñamos.", fontSize = 13.sp, color = Jc.TextoSuave)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 45, 60).forEach { m -> BotonBorde("$m min", null, Modifier.weight(1f)) { vm.dormir(m); menu = false } }
                }
                if (dormirEn != null) OpcionMenu(Icons.Rounded.Bedtime, "Apagar temporizador") { vm.dormir(null); menu = false }
                Spacer(Modifier.height(16.dp))
                TituloHoja("Tamaño de la letra de la canción")
                Medidor(a.tamanoLetraCancion, .5f, 2f)
                DeslizadorOro(a.tamanoLetraCancion, .5f..2f, pasos = 15) { v -> vm.cambiarAjustes { it.copy(tamanoLetraCancion = v) } }
                if (letra?.sincronizada == true) {
                    Spacer(Modifier.height(12.dp))
                    TituloHoja("¿La letra va desfasada?")
                    Text("Cada toque mueve toda la letra medio segundo. (En la Tanda 2 llega el medidor con explicación.)", fontSize = 13.sp, color = Jc.TextoSuave)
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
                c?.let { cc ->
                    OpcionMenu(Icons.Rounded.Search, "Buscar la letra en internet") { vm.buscarLetra(cc.id); menu = false }
                    OpcionMenu(Icons.Rounded.TouchApp, "Sincronizar letra: «Toca al ritmo»") { menu = false; vm.ir(Pantalla.Sincronizar(cc.id)) }
                }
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

private fun girar(actividad: Activity?, horizontal: Boolean) {
    actividad?.requestedOrientation =
        if (horizontal) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
}

@Composable
private fun TituloHoja(t: String) = Text(t, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro, modifier = Modifier.padding(bottom = 4.dp))

// ───────────────────────── paneles (arriba y abajo) ─────────────────────────

@Composable
private fun BoxScope.Paneles(
    vm: AppViewModel, r: EstadoReproduccion, c: Cancion, a: Ajustes, horizontal: Boolean, mostrar: Boolean, dormirEn: Long?,
    alTocar: () -> Unit, alOcultar: () -> Unit, alVista: () -> Unit, alMenu: () -> Unit, alGirar: () -> Unit, alBloquear: () -> Unit,
    alAltoArriba: (Int) -> Unit, alAltoAbajo: (Int) -> Unit,
) {
    val vibrar = LocalVibrar.current
    AnimatedVisibility(
        visible = mostrar,
        enter = fadeIn(tween(250)) + slideInVertically(tween(300)) { -it / 2 },
        exit = fadeOut(tween(300)) + slideOutVertically(tween(350)) { -it / 2 },
        modifier = Modifier.align(Alignment.TopCenter),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .75f), Color.Black.copy(alpha = .35f), Color.Transparent)))
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(horizontal = 4.dp, vertical = 6.dp).padding(bottom = 10.dp)
                .onSizeChanged { alAltoArriba(it.height) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BotonBarra(Icons.Rounded.KeyboardArrowDown, "Regresar", 34.dp) { vibrar(Toque.CLIC); vm.regresar() }
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    c.titulo, fontFamily = Titulos, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (c.artista.isNotBlank()) Text(c.artista, fontSize = 13.sp, color = Jc.Oro, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (dormirEn != null) { Spacer(Modifier.width(6.dp)); Pildora("🌙", Jc.OroClaro) }
                }
            }
            if (c.esVideo) BotonBarra(Icons.Rounded.LockOpen, "Bloquear la pantalla", 24.dp) { vibrar(Toque.CLIC); alBloquear() }
            BotonBarra(Icons.Rounded.ViewQuilt, "Vista: cómo acomodar video y letra", 26.dp, resaltado = true) { vibrar(Toque.CLIC); alTocar(); alVista() }
            BotonBarra(Icons.Rounded.ScreenRotation, "Girar pantalla", 24.dp) { vibrar(Toque.CLIC); alTocar(); alGirar() }
            BotonBarra(Icons.Rounded.MoreVert, "Más opciones", 28.dp) { vibrar(Toque.CLIC); alMenu() }
        }
    }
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
                .padding(top = 8.dp)
                .onSizeChanged { alAltoAbajo(it.height) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.clip(RoundedCornerShape(50)).clickable { vibrar(Toque.LIGERO); alOcultar() }.padding(horizontal = 22.dp),
            ) { Icon(Icons.Rounded.KeyboardDoubleArrowDown, "Esconder controles", tint = Jc.Oro.copy(alpha = .75f), modifier = Modifier.size(26.dp)) }
            Controles(vm, r, c, a, horizontal, alTocar)
        }
    }
}

@Composable
private fun BotonBarra(icono: androidx.compose.ui.graphics.vector.ImageVector, desc: String, tam: Dp, resaltado: Boolean = false, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Box(
            Modifier.size(40.dp).then(if (resaltado) Modifier.cristal(CircleShape, activo = true) else Modifier),
            contentAlignment = Alignment.Center,
        ) { Icon(icono, desc, tint = if (resaltado) Jc.OroClaro else Jc.Texto, modifier = Modifier.size(tam)) }
    }
}

@Composable
private fun Controles(vm: AppViewModel, r: EstadoReproduccion, c: Cancion, a: Ajustes, horizontal: Boolean, alTocar: () -> Unit) {
    val k = a.escalaControles.coerceIn(.5f, 1.3f) * if (horizontal) .88f else 1f
    val dur = r.duracionMs.coerceAtLeast(1)
    val progreso = (r.posicionMs.toFloat() / dur).coerceIn(0f, 1f)
    val vibrar = LocalVibrar.current

    Column(Modifier.fillMaxWidth().padding(horizontal = if (horizontal) 28.dp else 18.dp).padding(bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tiempo(r.posicionMs), fontSize = (13 * k).sp, color = Jc.TextoSuave, modifier = Modifier.widthIn(min = 44.dp))
            BarraProgreso(progreso, r.duracionMs, k, Modifier.weight(1f)) { f -> alTocar(); vm.irA((f * dur).toLong()) }
            Text(
                if (a.tiempoRestante) "-" + tiempo((r.duracionMs - r.posicionMs).coerceAtLeast(0)) else tiempo(r.duracionMs),
                fontSize = (13 * k).sp, color = if (a.tiempoRestante) Jc.Oro else Jc.TextoSuave, textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = 44.dp).clip(RoundedCornerShape(8.dp)).clickable {
                    vibrar(Toque.LIGERO); alTocar(); vm.cambiarAjustes { it.copy(tiempoRestante = !it.tiempoRestante) }
                },
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (horizontal) 22.dp else 6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BotonRedondo(Icons.Rounded.Shuffle, if (r.aleatorio) "Aleatorio encendido" else "Aleatorio apagado", 46.dp * k, encendido = r.aleatorio) { alTocar(); vm.alternarAleatorio() }
            if (!horizontal) Spacer(Modifier.weight(1f))
            BotonRedondo(Icons.Rounded.SkipPrevious, "Anterior", 58.dp * k) { alTocar(); vm.anterior() }
            if (!horizontal) Spacer(Modifier.width(10.dp))
            Box(contentAlignment = Alignment.Center) {
                BotonRedondo(if (r.sonando) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (r.sonando) "Pausa" else "Reproducir", 76.dp * k, principal = true) { alTocar(); vm.playPausa() }
                if (r.cargando) CircularProgressIndicator(color = Jc.OroClaro, modifier = Modifier.size(84.dp * k), strokeWidth = 2.dp)
            }
            if (!horizontal) Spacer(Modifier.width(10.dp))
            BotonRedondo(Icons.Rounded.SkipNext, "Siguiente", 58.dp * k, activo = r.haySiguiente) { alTocar(); vm.siguiente() }
            if (!horizontal) Spacer(Modifier.weight(1f))
            BotonRedondo(
                if (r.repetir == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                when (r.repetir) { Player.REPEAT_MODE_ONE -> "Repetir esta canción"; Player.REPEAT_MODE_ALL -> "Repetir todo"; else -> "No repetir" },
                46.dp * k, encendido = r.repetir != Player.REPEAT_MODE_OFF,
            ) { alTocar(); vm.alternarRepetir() }
            if (horizontal) {
                IconButton(onClick = { vibrar(Toque.CLIC); alTocar(); vm.favorita(c.id) }) {
                    Icon(if (c.favorita) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorita",
                        tint = if (c.favorita) Color(0xFFFF6F91) else Jc.TextoSuave, modifier = Modifier.size((26 * k).dp))
                }
            }
        }
        if (!horizontal) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    r.aleatorio && r.repetir != Player.REPEAT_MODE_OFF -> "Al azar · repitiendo"
                    r.aleatorio -> "Al azar"
                    r.repetir == Player.REPEAT_MODE_ONE -> "Repite esta canción"
                    r.repetir == Player.REPEAT_MODE_ALL -> "Repite la lista"
                    else -> ""
                },
                fontSize = 13.sp, color = Jc.Oro, modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { vibrar(Toque.CLIC); alTocar(); vm.favorita(c.id) }) {
                Icon(
                    if (c.favorita) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (c.favorita) "Quitar de favoritas" else "Agregar a favoritas",
                    tint = if (c.favorita) Color(0xFFFF6F91) else Jc.TextoSuave, modifier = Modifier.size((28 * k).dp),
                )
            }
        }
    }
}

// ───────────────────────── video, portada, letra ─────────────────────────

/**
 * El video vive en un TextureView: se puede mover, achicar, difuminar y acercar sin fallas.
 * Si [alColor] no es nulo, cada medio segundo lee los colores de las orillas (luz ambiental).
 */
/** Solo para las fotos automáticas de revisión (el simulador no puede dibujar video real). */
object ModoCaptura { @Volatile var activo = false }

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoJubi(modifier: Modifier, alColor: ((Color, Color) -> Unit)?, llenar: Boolean = false) {
    if (ModoCaptura.activo) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Box(
                (if (llenar) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                    .background(Brush.linearGradient(listOf(Color(0xFF1C2A4A), Color(0xFF4A2C1C), Color(0xFF12301E)))),
                contentAlignment = Alignment.Center,
            ) { Text("VIDEO 16:9", color = Color.White.copy(alpha = .6f), fontSize = 14.sp, fontWeight = FontWeight.Bold) }
        }
        return
    }
    var vista by remember { mutableStateOf<PlayerView?>(null) }
    val color by rememberUpdatedState(alColor)
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            (LayoutInflater.from(ctx).inflate(R.layout.video_jubi, null) as PlayerView).apply {
                player = Reproductor.obtener(ctx)
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                vista = this
            }
        },
        update = {
            it.resizeMode = if (llenar) androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            else androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
        },
        onRelease = { it.player = null; vista = null },
    )
    LaunchedEffect(vista, alColor != null) {
        if (alColor == null) return@LaunchedEffect
        while (true) {
            delay(500)
            val tv = vista?.videoSurfaceView as? TextureView ?: continue
            if (!tv.isAvailable) continue
            val b: Bitmap = runCatching { tv.getBitmap(16, 9) }.getOrNull() ?: continue
            fun prom(filas: IntRange): Color {
                var rr = 0f; var gg = 0f; var bb = 0f; var n = 0
                for (y in filas) for (x in 0 until b.width) {
                    val p = b.getPixel(x, y)
                    rr += android.graphics.Color.red(p); gg += android.graphics.Color.green(p); bb += android.graphics.Color.blue(p); n++
                }
                if (n == 0) return Jc.Fondo
                return Color(rr / n / 255f, gg / n / 255f, bb / n / 255f)
            }
            color?.invoke(prom(0..1), prom(b.height - 2 until b.height))
            b.recycle()
        }
    }
}

/** Portada para canciones sin video, con las ondas de la música detrás. */
@Composable
private fun BoxScope.PortadaConOndas(c: Cancion, ondas: Ondas, sonando: Boolean, grande: Boolean, horizontal: Boolean) {
    PortadaDeFondo(c)
    FondoMusical(ondas, sonando, Modifier.matchParentSize())
    val latido by animateFloatAsState(if (sonando) 1f else .94f, tween(600), label = "latido")
    if (grande) {
        if (horizontal) {
            Row(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 70.dp), verticalAlignment = Alignment.CenterVertically) {
                Portada(c, Modifier.fillMaxHeight().aspectRatio(1f).graphicsLayer { scaleX = latido; scaleY = latido }, 22.dp)
                Spacer(Modifier.width(30.dp))
                TituloCancion(c, centrado = false)
            }
        } else {
            Column(Modifier.fillMaxSize().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Portada(c, Modifier.fillMaxWidth(.82f).aspectRatio(1f).graphicsLayer { scaleX = latido; scaleY = latido }, 24.dp)
                Spacer(Modifier.height(24.dp))
                TituloCancion(c, centrado = true)
            }
        }
    } else {
        Portada(c, Modifier.padding(18.dp).fillMaxHeight(.82f).aspectRatio(1f).graphicsLayer { scaleX = latido; scaleY = latido }, 20.dp)
    }
}

@Composable
private fun TituloCancion(c: Cancion, centrado: Boolean) {
    Column(horizontalAlignment = if (centrado) Alignment.CenterHorizontally else Alignment.Start) {
        Text(
            c.titulo, fontFamily = Titulos, fontSize = 25.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto,
            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = if (centrado) TextAlign.Center else TextAlign.Start, lineHeight = 30.sp,
        )
        if (c.artista.isNotBlank()) Text(c.artista, fontSize = 16.sp, color = Jc.Oro, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** La portada difuminada de fondo, para que la pantalla se vea viva. */
@Composable
private fun BoxScope.PortadaDeFondo(c: Cancion) {
    if (c.portadaUri != null) {
        AsyncImage(c.portadaUri, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize().blur(44.dp))
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = .6f)))
    }
}

/** Letra encima del video, estilo cine: el renglón actual y el siguiente, sin encimarse. */
@Composable
private fun Subtitulo(letra: Letra?, posMs: Long, escala: Float, padAbajo: Dp, modifier: Modifier) {
    val l = letra?.takeIf { it.sincronizada && it.lineas.isNotEmpty() } ?: return
    val i = l.indiceEn(posMs)
    val actual = l.lineas.getOrNull(i)?.texto.orEmpty()
    val siguiente = l.lineas.getOrNull(i + 1)?.texto.orEmpty()
    val sombra = Shadow(Color.Black, Offset(0f, 3f), 12f)
    Column(
        modifier.fillMaxWidth().padding(bottom = padAbajo + 10.dp).padding(horizontal = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedContent(
            targetState = actual,
            transitionSpec = {
                (fadeIn(tween(260, delayMillis = 90)) + slideInVertically(tween(320)) { it / 2 }) togetherWith
                    (fadeOut(tween(140)) + slideOutVertically(tween(220)) { -it / 2 }) using SizeTransform(clip = false)
            },
            contentAlignment = Alignment.BottomCenter,
            label = "sub",
        ) { t ->
            if (t.isNotBlank()) Text(
                t, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontFamily = Titulos,
                style = TextStyle(fontSize = (24 * escala).sp, lineHeight = (31 * escala).sp, color = Jc.OroClaro, shadow = sombra),
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = .42f)).padding(horizontal = 14.dp, vertical = 6.dp),
            ) else Spacer(Modifier.height(1.dp))
        }
        if (siguiente.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                siguiente, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium,
                style = TextStyle(fontSize = (16 * escala).sp, color = Color.White.copy(alpha = .75f), shadow = sombra),
            )
        }
    }
}

/**
 * La letra que avanza sola: la línea actual se ilumina y crece.
 * Solo el texto responde al toque; tocar a los lados muestra los controles.
 * El tamaño se ajusta solo al ancho disponible (en pantalla dividida no "agandalla").
 */
@Composable
private fun VistaLetra(
    letra: Letra?, posMs: Long, escala: Float, buscando: Boolean, sinDatos: Boolean,
    padArriba: Dp, padAbajo: Dp, centrada: Boolean, tocarSalta: Boolean, modifier: Modifier,
    alTocarLinea: (Long) -> Unit, alBuscar: () -> Unit, alSincronizar: () -> Unit,
) {
    if (letra == null || letra.lineas.isEmpty()) {
        Column(
            modifier.padding(top = padArriba, bottom = padAbajo).padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            if (buscando) {
                CircularProgressIndicator(color = Jc.Oro, modifier = Modifier.size(46.dp), strokeWidth = 3.dp)
                Spacer(Modifier.height(14.dp))
                Text("Buscando la letra…", fontSize = 17.sp, color = Jc.Texto)
            } else {
                Text("Esta canción todavía no tiene letra", fontFamily = Titulos, fontSize = 19.sp, fontWeight = FontWeight.Medium, color = Jc.Texto, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                if (!sinDatos) BotonBorde("Buscar en internet", Icons.Rounded.Search, Modifier.widthIn(max = 320.dp).fillMaxWidth()) { alBuscar() }
                Spacer(Modifier.height(10.dp))
                BotonBorde("Pegarla y sincronizarla", Icons.Rounded.TouchApp, Modifier.widthIn(max = 320.dp).fillMaxWidth()) { alSincronizar() }
            }
        }
        return
    }

    BoxWithConstraints(
        modifier.padding(top = padArriba, bottom = padAbajo)
            // orillas que se desvanecen (arriba y abajo), como en los reproductores premium
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(0f to Color.Transparent, .09f to Color.Black, .86f to Color.Black, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        // tamaño automático según el ancho: una pantalla angosta usa letra más chica
        val auto = (maxWidth.value / 400f).coerceIn(.6f, 1f)
        val base = 23f * escala * auto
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
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 18.dp, bottom = maxHeight * .55f),
            verticalArrangement = Arrangement.spacedBy((10 * auto).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!letra.sincronizada) item {
                Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().cristal(RoundedCornerShape(16.dp)).padding(14.dp)) {
                    Text("Esta letra no tiene tiempos, por eso no avanza sola.", fontSize = 14.sp, color = Jc.OroClaro)
                    Spacer(Modifier.height(8.dp))
                    BotonBorde("Sincronizarla", Icons.Rounded.TouchApp, Modifier.fillMaxWidth()) { alSincronizar() }
                }
            }
            itemsIndexed(letra.lineas) { i, l ->
                val esActual = letra.sincronizada && i == actual
                val yaPaso = letra.sincronizada && i < actual
                val color by animateColorAsState(
                    when { !letra.sincronizada -> Jc.Texto; esActual -> Jc.OroClaro; yaPaso -> Jc.Texto.copy(alpha = .34f); else -> Jc.Texto.copy(alpha = .68f) },
                    tween(350), label = "c",
                )
                val tam by animateFloatAsState(if (esActual) 1.16f else 1f, tween(380), label = "t")
                // la fila ocupa el ancho, pero solo el texto es tocable
                Box(
                    Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                    contentAlignment = if (centrada) Alignment.Center else Alignment.CenterStart,
                ) {
                    Text(
                        l.texto.ifBlank { "♪" },
                        fontFamily = Titulos,
                        fontSize = (base * tam).sp, lineHeight = (base * tam * 1.28f).sp,
                        fontWeight = if (esActual) FontWeight.Bold else FontWeight.Medium,
                        color = color,
                        textAlign = if (centrada) TextAlign.Center else TextAlign.Start,
                        style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = .55f), Offset(0f, 2f), 10f)),
                        modifier = Modifier.clip(RoundedCornerShape(10.dp))
                            .then(if (letra.sincronizada && tocarSalta) Modifier.clickable { alTocarLinea(l.tiempoMs) } else Modifier)
                            .padding(vertical = 3.dp, horizontal = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun IndicadorGesto(lado: Lado, valor: Float, modifier: Modifier) {
    Row(
        modifier.cristal(RoundedCornerShape(50), activo = true).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (lado == Lado.DER) Icons.Rounded.VolumeUp else Icons.Rounded.BrightnessMedium, null, tint = Jc.OroClaro, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Box(Modifier.width(140.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x33FFFFFF))) {
            Box(Modifier.fillMaxWidth(valor.coerceIn(0f, 1f)).height(6.dp).background(Jc.Dorado))
        }
        Spacer(Modifier.width(12.dp))
        Text("${(valor * 100).roundToInt()} %", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
    }
}

// ───────────────────────── hoja de escenas ─────────────────────────

@Composable
fun HojaEscenas(a: Ajustes, horizontal: Boolean, esVideo: Boolean, vm: AppViewModel) {
    val vibrar = LocalVibrar.current
    val elegida = if (horizontal) a.escenaHorizontal else a.escenaVertical
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Column(Modifier.widthIn(max = 620.dp)) {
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
        if (elegida == Escena.VIDEO_LETRA) {
            Spacer(Modifier.height(18.dp))
            OpcionesVideoLetra(a, horizontal, vm)
        }
        Spacer(Modifier.height(18.dp))
        TituloHoja("Efecto con la música")
        SelectorOndas(a.ondas) { o -> vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(ondas = o) } }
        if (esVideo) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Luz ambiental", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
                    Text("Las franjas negras toman los colores del video", fontSize = 12.sp, color = Jc.TextoSuave)
                }
                androidx.compose.material3.Switch(
                    a.luzAmbiental, { v -> vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(luzAmbiental = v) } },
                    colors = androidx.compose.material3.SwitchDefaults.colors(checkedThumbColor = Jc.sobre(Jc.Oro), checkedTrackColor = Jc.Oro, uncheckedTrackColor = Jc.Tarjeta2),
                )
            }
            Text("Tip: pellizca el video con dos dedos para acercarlo a tu gusto.", fontSize = 12.sp, color = Jc.Oro, modifier = Modifier.padding(top = 8.dp))
        }
      }
    }
}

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
            listOf(.2f to "Chico", 0f to "Auto", .4f to "40 %", .5f to "50 %", .6f to "60 %", .7f to "70 %").forEach { (p, t) ->
                ChipElegir(t, abs(a.videoVertical - p) < .01f, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(videoVertical = p) } }
            }
        }
        if (a.videoVertical > 0f) DeslizadorOro(a.videoVertical, .2f..0.75f, pasos = 11) { v -> vm.cambiarAjustes { it.copy(videoVertical = v) } }
        Text(
            when {
                a.videoVertical <= 0f -> "«Auto»: el video usa todo el ancho y el resto es para la letra."
                a.videoVertical < .3f -> "«Chico»: el video se hace más pequeño para que veas más letra."
                else -> "Con más espacio, el video llena su recuadro recortando un poco los lados (como TikTok)."
            },
            fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
fun SelectorOndas(actual: Ondas, alElegir: (Ondas) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Ondas.APAGADAS to "Ninguno", Ondas.AURA to "Aura", Ondas.ONDAS to "Ondas", Ondas.BARRAS to "Barras").forEach { (o, t) ->
            ChipElegir(t, actual == o, Modifier.weight(1f)) { alElegir(o) }
        }
    }
}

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
    when (esc) {
        Escena.SOLO_VIDEO -> if (horizontal) video(m, m, w - 2 * m, h - 2 * m) else video(m, h * .34f, w - 2 * m, (w - 2 * m) * 9f / 16f)
        Escena.SUBTITULO -> {
            if (horizontal) video(m, m, w - 2 * m, h - 2 * m) else video(m, h * .34f, w - 2 * m, (w - 2 * m) * 9f / 16f)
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
            lineas(m, m + vh, w - 2 * m, h - 2 * m - vh, 7)
        }
    }
}

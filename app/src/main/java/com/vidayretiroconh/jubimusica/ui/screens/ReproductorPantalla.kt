@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.vidayretiroconh.jubimusica.ui.screens

import kotlinx.coroutines.launch

import androidx.compose.material.icons.rounded.AutoAwesome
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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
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
import com.vidayretiroconh.jubimusica.data.Presets
import com.vidayretiroconh.jubimusica.data.Resalte
import com.vidayretiroconh.jubimusica.playback.Reproductor
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.EstadoReproduccion
import com.vidayretiroconh.jubimusica.ui.Pantalla
import com.vidayretiroconh.jubimusica.ui.components.BarraProgreso
import com.vidayretiroconh.jubimusica.ui.components.BordeOro
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonOro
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
    val velocidad by vm.velocidad.collectAsState()
    val traduccion by vm.traduccion.collectAsState()
    val idiomaLetra by vm.idiomaLetra.collectAsState()
    val traduciendo by vm.traduciendo.collectAsState()
    val estilo = estiloLetraDe(a, traduccion)
    var hojaLetra by remember { mutableStateOf(false) }
    var hojaSonido by remember { mutableStateOf(false) }
    var hojaDormir by remember { mutableStateOf(false) }
    var hojaTele by remember { mutableStateOf(false) }
    var hojaCola by remember { mutableStateOf(false) }
    var hojaKaraoke by remember { mutableStateOf(false) }
    val karaokeOn by vm.karaokeEncendido.collectAsState()
    // el botón de micrófono del widget abre directo el karaoke
    val pedirKaraoke by vm.pedirKaraoke.collectAsState()
    LaunchedEffect(pedirKaraoke) { if (pedirKaraoke) { hojaKaraoke = true; vm.karaokePedidoAtendido() } }
    var hojaVelocidad by remember { mutableStateOf(false) }
    var hojaPortada by remember { mutableStateOf(false) }
    // el momento que se va a compartir, CONGELADO al tocar compartir (aunque la canción cambie, la imagen no)
    var compartirEn by remember { mutableStateOf<MomentoCompartir?>(null) }
    val c = r.cancion?.let { rc -> e.canciones.firstOrNull { it.id == rc.id } ?: rc }
    val vibrar = LocalVibrar.current
    val ctx = LocalContext.current

    val horizontal = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val escena = if (horizontal) a.escenaHorizontal else a.escenaVertical
    // Con el video muy grande (de pie, 70 % o más) los controles viven sobre el video para no tapar las 3 líneas de letra
    val videoGrande = !horizontal && escena == Escena.VIDEO_LETRA && a.videoVertical >= .7f
    val dividida = (horizontal && escena == Escena.VIDEO_LETRA) || videoGrande
    val actividad = ctx.buscarActivity()
    val vistaAndroid = LocalView.current

    var menu by remember { mutableStateOf(false) }
    var otroNombre by remember { mutableStateOf(false) }
    var hojaVista by remember { mutableStateOf(false) }
    var aCarpeta by remember { mutableStateOf(false) }
    var crearCon by remember { mutableStateOf(false) }
    var giroFijo by remember { mutableStateOf(false) }
    var bloqueado by remember { mutableStateOf(false) }
    var verCandado by remember { mutableLongStateOf(0L) }

    // ── Controles que se esconden solos ──
    var mostrar by remember { mutableStateOf(true) }
    val alcanceCompartir = androidx.compose.runtime.rememberCoroutineScope()
    fun abrirCompartir(cc: Cancion) {
        val momento = MomentoCompartir(cc, letra, r.posicionMs, r.duracionMs.takeIf { it > 0 } ?: cc.duracionMs)
        alcanceCompartir.launch {
            mostrar = false
            kotlinx.coroutines.delay(420)
            val foto = capturarPantalla(actividad)
            compartirEn = momento.copy(captura = foto)
        }
    }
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

    // Luz ambiental: una imagen diminuta del video que se derrama, difuminada, alrededor
    val luz = remember { LuzVideo() }
    // El aviso del zoom se esconde solo a los 2.5 segundos
    var zoomVisible by remember { mutableStateOf(false) }
    LaunchedEffect(zoom) { if (zoom > 1.02f) { zoomVisible = true; delay(2500); zoomVisible = false } else zoomVisible = false }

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
    val video = remember { movableContentOf { m: Modifier, conLuz: Boolean, llenar: Boolean -> VideoJubi(m, if (conLuz) luz else null, llenar) } }
    val aspecto = rememberAspectoVideo()

    Box(
        Modifier.fillMaxSize()
            .background(Jc.Fondo)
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
                        PortadaConOndas(c, a, r.sonando, grande, horizontal)
                    }
                }
            }
            val vistaLetra: @Composable (Modifier, Boolean, Dp, Dp) -> Unit = { m, centrada, pa, pb ->
                VistaLetra(
                    letra = letra, posMs = r.posicionMs, escala = a.tamanoLetraCancion,
                    buscando = buscando, sinDatos = a.sinInternet, padArriba = pa, padAbajo = pb,
                    centrada = centrada && !a.alinearIzquierda, tocarSalta = a.tocarLetraSalta, est = estilo, modifier = m,
                    alTocarLinea = { vm.irA(it); vibrar(Toque.LIGERO) },
                    alBuscar = { vm.buscarLetra(c.id) },
                    alSincronizar = { vm.ir(Pantalla.Sincronizar(c.id)) },
                    alIA = { vm.afinarLetra(c.id) },
                    alOtroNombre = { otroNombre = true },
                )
            }

            // ── 0. Luz ambiental ──
            if (c.esVideo && a.luzAmbiental && escena != Escena.SOLO_LETRA) {
                LuzAmbiental(luz, a.luzIntensidad, Modifier.matchParentSize())
            }
            // Solo video y Con subtítulo: del tamaño justo hasta cubrir el 100 % de la pantalla
            val videoAjustable: @Composable () -> Unit = {
                if (!c.esVideo) visual(Modifier.fillMaxSize(), true, false)
                else BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val ar = aspecto.coerceIn(.3f, 3f)
                    val f = if (horizontal) a.videoSoloH else a.videoSoloV
                    when {
                        f <= 0f -> visual(Modifier.fillMaxSize(), true, false)
                        horizontal -> {
                            val natural = maxHeight * ar
                            val ancho = maxOf(natural, maxWidth * f).coerceAtMost(maxWidth)
                            visual(Modifier.width(ancho).fillMaxHeight(), true, ancho > natural + 1.dp)
                        }
                        else -> {
                            val natural = maxWidth / ar
                            val alto = maxOf(natural, maxHeight * f).coerceAtMost(maxHeight)
                            visual(Modifier.fillMaxWidth().height(alto), true, alto > natural + 1.dp)
                        }
                    }
                }
            }

            // ── 1. La escena ──
            when (escena) {
                Escena.SOLO_VIDEO -> videoAjustable()
                Escena.SUBTITULO -> {
                    videoAjustable()
                    Subtitulo(letra, r.posicionMs, a.tamanoLetraCancion, padAbajo, estilo, Modifier.align(Alignment.BottomCenter))
                }
                Escena.SOLO_LETRA -> {
                    // de fondo, el video o la portada borrosos y oscurecidos
                    if (c.esVideo) {
                        video(Modifier.fillMaxSize().blur(28.dp).graphicsLayer { alpha = .55f }, false, true)
                        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = .35f)))
                    } else PortadaDeFondo(c)
                    FondoMusical(a, r.sonando, Modifier.matchParentSize(), semilla = r.cancion?.id?.hashCode() ?: 0)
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
                                    velocidad = velocidad, alVelocidad = { hojaVelocidad = true },
                                    alTocar = { tocado() }, alOcultar = { mostrar = false },
                                    alVista = { hojaVista = true }, alMenu = { menu = true },
                                    alGirar = { giroFijo = true; girar(actividad, horizontal) },
                                    alBloquear = { bloqueado = true; verCandado = System.currentTimeMillis() },
                                    karaoke = karaokeOn, alKaraoke = { hojaKaraoke = true },
                                    alCompartir = { c?.let { cc -> abrirCompartir(cc) } },
                                    alAltoArriba = {}, alAltoAbajo = {},
                                )
                            }
                        }
                        val ladoLetra: @Composable () -> Unit = {
                            Box(Modifier.weight(1f - pv).fillMaxHeight().background(Color.Black.copy(alpha = .25f))) {
                                FondoMusical(a, r.sonando, Modifier.matchParentSize(), semilla = r.cancion?.id?.hashCode() ?: 0)
                                vistaLetra(Modifier.fillMaxSize(), false, 8.dp, 8.dp)
                            }
                        }
                        if (a.letraIzquierda) { ladoLetra(); ladoVideo() } else { ladoVideo(); ladoLetra() }
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        val alturaVideo = if (a.videoVertical <= 0f) {
                            Modifier.fillMaxWidth().then(if (c.esVideo) Modifier.aspectRatio(16f / 9f) else Modifier.fillMaxHeight(.42f))
                        } else Modifier.fillMaxWidth().fillMaxHeight(a.videoVertical.coerceIn(.2f, .9f))
                        if (c.esVideo) Spacer(Modifier.height(if (a.videoVertical <= 0f) padArriba else 0.dp))
                        // con más espacio que su tamaño natural, el video llena su caja recortando los lados (como TikTok)
                        if (videoGrande) {
                            Box(alturaVideo) {
                                visual(Modifier.fillMaxSize(), false, true)
                                Paneles(
                                    vm, r, c, a, horizontal = false, mostrar = mostrar, dormirEn = dormirEn,
                                    velocidad = velocidad, alVelocidad = { hojaVelocidad = true },
                                    alTocar = { tocado() }, alOcultar = { mostrar = false },
                                    alVista = { hojaVista = true }, alMenu = { menu = true },
                                    alGirar = { giroFijo = true; girar(actividad, horizontal) },
                                    alBloquear = { bloqueado = true; verCandado = System.currentTimeMillis() },
                                    karaoke = karaokeOn, alKaraoke = { hojaKaraoke = true },
                                    alCompartir = { c?.let { cc -> abrirCompartir(cc) } },
                                    alAltoArriba = {}, alAltoAbajo = {},
                                )
                            }
                        } else visual(alturaVideo, false, a.videoVertical >= .3f)
                        Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black.copy(alpha = .28f))) {
                            FondoMusical(a, r.sonando, Modifier.matchParentSize(), semilla = r.cancion?.id?.hashCode() ?: 0)
                            vistaLetra(Modifier.fillMaxSize(), true, 4.dp, if (videoGrande) 6.dp else padAbajo)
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
            AnimatedVisibility(
                (zoomVisible || mostrar) && zoom > 1.02f && c.esVideo && !bloqueado,
                Modifier.align(Alignment.TopCenter), enter = fadeIn(tween(200)), exit = fadeOut(tween(450)),
            ) {
                Row(
                    Modifier.windowInsetsPadding(WindowInsets.displayCutout).padding(top = if (mostrar) 120.dp else 16.dp)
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
                    velocidad = velocidad, alVelocidad = { hojaVelocidad = true },
                    alTocar = { tocado() }, alOcultar = { mostrar = false },
                    alVista = { hojaVista = true }, alMenu = { menu = true },
                    alGirar = { giroFijo = true; girar(actividad, horizontal) },
                    alBloquear = { bloqueado = true; verCandado = System.currentTimeMillis() },
                                    karaoke = karaokeOn, alKaraoke = { hojaKaraoke = true },
                                    alCompartir = { c?.let { cc -> abrirCompartir(cc) } },
                    alAltoArriba = { altoArribaPx = it }, alAltoAbajo = { altoAbajoPx = it },
                    alTele = { hojaTele = true },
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

            // ── 4. Candado: se mantiene presionado 2.5 s; un anillo se llena para que sepas cuánto falta ──
            if (bloqueado) Candado(verCandado, alTocar = { verCandado = System.currentTimeMillis() }) {
                bloqueado = false; vibrar(Toque.EXITO); tocado()
            }

            // ── 5. Fiesta Cocoteando: las reacciones de tus amigos flotan aquí ──
            ReaccionesFiesta(conChip = !mostrar)
        }
    }

    // ── Hoja: Vista (escenas) ──
    if (hojaVista && c != null) {
        val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { hojaVista = false; tocado() }, sheetState = hoja, containerColor = Jc.Fondo2) {
            HojaEscenas(a, horizontal, c.esVideo, vm)
        }
    }

    // ── Mandar a la tele, el Nest Hub o las bocinas ──
    if (hojaTele) HojaTransmitir(vm) { hojaTele = false; tocado() }

    // ── sincronizar al instante: un botón grande para tocar cuando empieza a cantar ──
    val toque by vm.toque.collectAsState()
    if (toque.activo) {
        androidx.compose.ui.window.Popup(alignment = Alignment.BottomCenter, onDismissRequest = {}) {
            PanelToque(vm, toque, letra)
        }
    }

    // ── Menú de más opciones ──
    if (menu) {
        val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val listos by vm.karaokeListos.collectAsState()
        val colaV by vm.cola.collectAsState()
        ModalBottomSheet(onDismissRequest = { menu = false; tocado() }, sheetState = hoja, containerColor = Jc.Fondo2) {
            MenuReproductor(
                vm = vm, c = c, a = a, letra = letra, velocidad = velocidad, dormirEn = dormirEn,
                karaokeListo = c != null && c.id in listos, karaokeOn = karaokeOn, enCola = colaV.size,
                carpetas = c?.let { cc -> e.carpetas.filter { cc.id in it.canciones }.map { it.emoji + " " + it.nombre } } ?: emptyList(),
                giroFijo = giroFijo,
                alElegir = { op ->
                    menu = false
                    when (op) {
                        "letra" -> hojaLetra = true
                        "karaoke" -> hojaKaraoke = true
                        "sonido" -> hojaSonido = true
                        "velocidad" -> hojaVelocidad = true
                        "dormir" -> hojaDormir = true
                        "cola" -> hojaCola = true
                        "carpeta" -> aCarpeta = true
                        "ambiente" -> vm.ir(Pantalla.Ambiente)
                        "fiesta" -> vm.ir(Pantalla.Fiesta)
                        "tele" -> hojaTele = true
                        "ajustes" -> vm.ir(Pantalla.Ajustes)
                        "buscar" -> c?.let { vm.buscarLetra(it.id) }
                        "sincronizar" -> c?.let { vm.ir(Pantalla.Sincronizar(it.id)) }
                        "portada" -> c?.let { hojaPortada = true; vm.buscarPortadas(it.id) }
                        "compartir" -> if (c != null) abrirCompartir(c)
                        "giro" -> { actividad?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED; giroFijo = false }
                    }
                },
            )
        }
    }
    // ── Hoja: Letra (estilo, traducción, desfase) ──
    if (hojaLetra && c != null) {
        val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { hojaLetra = false; tocado() }, sheetState = hoja, containerColor = Jc.Fondo2) {
            HojaLetra(a, vm, c, letra, idiomaLetra, traduccion != null, traduciendo) { hojaLetra = false; tocado() }
        }
    }
    if (hojaKaraoke && c != null) {
        val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { hojaKaraoke = false; tocado() }, sheetState = hoja, containerColor = Jc.Fondo2) { HojaKaraoke(vm, c, a) }
    }
    if (hojaCola) {
        val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { hojaCola = false; tocado() }, sheetState = hoja, containerColor = Jc.Fondo2) { HojaCola(vm) }
    }
    // ── Hojas: Sonido y Temporizador ──
    if (hojaSonido) {
        val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { hojaSonido = false; tocado() }, sheetState = hoja, containerColor = Jc.Fondo2) { HojaSonido(a, vm) }
    }
    if (hojaDormir) {
        val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { hojaDormir = false; tocado() }, sheetState = hoja, containerColor = Jc.Fondo2) { HojaTemporizador(a, vm) }
    }
    // ── Hoja: Velocidad ──
    if (hojaVelocidad) {
        val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { hojaVelocidad = false; tocado() }, sheetState = hoja, containerColor = Jc.Fondo2) {
            PanelVelocidad(velocidad, a.tonoNatural, vm)
        }
    }
    // ── Hoja: portada en alta calidad ──
    compartirEn?.let { m ->
        com.vidayretiroconh.jubimusica.ui.compartir.PantallaCompartir(m.cancion, m.letra, m.ms, m.dur, m.captura) { compartirEn = null; tocado() }
    }
    if (hojaPortada && c != null) {
        val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { hojaPortada = false; vm.cerrarPortadas(); tocado() }, sheetState = hoja, containerColor = Jc.Fondo2) {
            val st by vm.portadasHD.collectAsState()
            HojaPortadaHD(c, st, a.conexion, Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()),
                alBuscar = { vm.buscarPortadas(c.id) }, alUsar = { vm.usarPortada(c.id, it) },
                alAjustes = { hojaPortada = false; vm.cerrarPortadas(); vm.ir(Pantalla.Ajustes) })
            LaunchedEffect(st.id, st.guardando, st.buscando, st.opciones.isEmpty(), st.mensaje) {
                // al guardar, el estado se limpia: se cierra la hoja
                if (st.id == null && !st.buscando) hojaPortada = false
            }
        }
    }
    if (aCarpeta && c != null) DialogoElegirCarpeta(
        e.carpetas, { aCarpeta = false }, { vm.agregarACarpeta(it, listOf(c.id)) }, { aCarpeta = false; crearCon = true },
    )
    if (otroNombre && c != null) DialogoDatos(c.titulo, c.artista, { otroNombre = false }) { t, ar ->
        otroNombre = false; vm.buscarConNombre(c.id, t, ar)
    }
    if (crearCon && c != null) DialogoCarpeta(null, { crearCon = false }) { n, col, em -> vm.crearCarpeta(n, col, em, listOf(c.id)) }
}

private fun girar(actividad: Activity?, horizontal: Boolean) {
    actividad?.requestedOrientation =
        if (horizontal) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
}


// ───────────────────────── paneles (arriba y abajo) ─────────────────────────

@Composable
private fun BoxScope.Paneles(
    vm: AppViewModel, r: EstadoReproduccion, c: Cancion, a: Ajustes, horizontal: Boolean, mostrar: Boolean, dormirEn: Long?,
    velocidad: Float, alVelocidad: () -> Unit,
    alTocar: () -> Unit, alOcultar: () -> Unit, alVista: () -> Unit, alMenu: () -> Unit, alGirar: () -> Unit, alBloquear: () -> Unit,
    alAltoArriba: (Int) -> Unit, alAltoAbajo: (Int) -> Unit,
    karaoke: Boolean = false, alKaraoke: () -> Unit = {},
    alTele: () -> Unit = alMenu,
    alCompartir: () -> Unit = {},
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
                // si el nombre no cabe, se desliza solito (como en las pantallas de los autos)
                Text(
                    c.titulo, fontFamily = Titulos, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto,
                    maxLines = 1, modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 2500, repeatDelayMillis = 3000),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (c.artista.isNotBlank()) Text(c.artista, fontSize = 13.sp, color = Jc.Oro, maxLines = 1, modifier = Modifier.weight(1f, fill = false).basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 3500, repeatDelayMillis = 3000))
                    if (dormirEn != null) {
                        Spacer(Modifier.width(6.dp))
                        // cuenta regresiva que avanza cada segundo; con menos de 10 min muestra los segundos
                        var ahora by remember { mutableStateOf(System.currentTimeMillis()) }
                        LaunchedEffect(dormirEn) { while (true) { ahora = System.currentTimeMillis(); kotlinx.coroutines.delay(1000) } }
                        val faltaS = ((dormirEn - ahora) / 1000).coerceAtLeast(0)
                        val bajando = a.desvanecer && faltaS < a.desvanecerSeg
                        Pildora(
                            (if (bajando) "🌙↘ " else "🌙 ") + if (faltaS >= 600) "${faltaS / 60} min" else "%d:%02d".format(faltaS / 60, faltaS % 60),
                            Jc.OroClaro,
                        )
                    }
                    if (velocidad != 1f) {
                        Spacer(Modifier.width(6.dp))
                        Pildora(formatoVelocidad(velocidad), Jc.OroClaro, Modifier.clip(RoundedCornerShape(50)).clickable { vibrar(Toque.CLIC); alVelocidad() })
                    }
                    // la IA trabajando en esta canción: se ve el avance sin abrir nada
                    val karP by vm.karaoke.collectAsState()
                    val afinandoP by vm.afinando.collectAsState()
                    if (karP.preparando == c.id || afinandoP) {
                        Spacer(Modifier.width(6.dp))
                        Pildora(if (karP.preparando == c.id) "🎤 IA ${(karP.avance * 100).toInt()} %" else "🎤 afinando…", Jc.OroClaro)
                    }
                }
            }
            if (c.esVideo) BotonBarra(Icons.Rounded.LockOpen, "Bloquear la pantalla", 24.dp) { vibrar(Toque.CLIC); alBloquear() }
            BotonBarra(Icons.Rounded.Mic, if (karaoke) "Karaoke encendido" else "Karaoke", 24.dp, resaltado = karaoke) { vibrar(Toque.CLIC); alTocar(); alKaraoke() }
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
            BarraTransmision(vm, alTele)
            Controles(vm, r, c, a, horizontal, alTocar, alCompartir)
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
private fun Controles(vm: AppViewModel, r: EstadoReproduccion, c: Cancion, a: Ajustes, horizontal: Boolean, alTocar: () -> Unit, alCompartir: () -> Unit = {}) {
    val k = a.escalaControles.coerceIn(.5f, 1.3f) * if (horizontal) .88f else 1f
    val dur = r.duracionMs.coerceAtLeast(1)
    val progreso = (r.posicionMs.toFloat() / dur).coerceIn(0f, 1f)
    val vibrar = LocalVibrar.current
    val ctxOnda = LocalContext.current
    val eb = a.estiloBotones
    // la huella real del sonido de la canción (se calcula una vez por canción, fuera del hilo principal)
    val onda by androidx.compose.runtime.produceState<FloatArray?>(null, c.id, a.estiloBarra) {
        value = if (a.estiloBarra == com.vidayretiroconh.jubimusica.data.EstiloBarra.ONDA)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { com.vidayretiroconh.jubimusica.ui.compartir.CargaCompartir.onda(ctxOnda, c) }
        else null
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = if (horizontal) 28.dp else 18.dp).padding(bottom = 8.dp)) {
        // ── como en Spotify: la foto, el nombre y el corazón arriba de la barra (lejos del dedo al salir) ──
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            com.vidayretiroconh.jubimusica.ui.components.Portada(c, Modifier.size((46 * k).dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c.titulo, fontSize = (17 * k).sp, fontWeight = FontWeight.Bold, color = Jc.Texto, maxLines = 1, modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 2500, repeatDelayMillis = 3000))
                if (c.artista.isNotBlank()) Text(c.artista, fontSize = (13 * k).sp, color = Jc.Oro, maxLines = 1, modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 3500, repeatDelayMillis = 3000))
            }
            CorazonFavorita(c.favorita, k) { vibrar(Toque.CLIC); alTocar(); vm.favorita(c.id) }
            IconButton(onClick = { vibrar(Toque.CLIC); alTocar(); alCompartir() }, modifier = Modifier.size((48 * k).dp)) {
                Icon(Icons.Rounded.Share, "Compartir este momento en redes", tint = Jc.Texto.copy(alpha = .85f), modifier = Modifier.size((27 * k).dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tiempo(r.posicionMs), fontSize = (13 * k).sp, color = Jc.TextoSuave, modifier = Modifier.widthIn(min = 44.dp))
            BarraProgreso(progreso, r.duracionMs, k, Modifier.weight(1f), estilo = a.estiloBarra, onda = onda) { f -> alTocar(); vm.irA((f * dur).toLong()) }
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
            BotonRedondo(Icons.Rounded.Shuffle, if (r.aleatorio) "Aleatorio encendido" else "Aleatorio apagado", 46.dp * k, encendido = r.aleatorio, estilo = eb) { alTocar(); vm.alternarAleatorio() }
            if (!horizontal) Spacer(Modifier.weight(1f))
            BotonRedondo(Icons.Rounded.SkipPrevious, "Anterior", 58.dp * k, estilo = eb) { alTocar(); vm.anterior() }
            if (!horizontal) Spacer(Modifier.width(10.dp))
            Box(contentAlignment = Alignment.Center) {
                BotonRedondo(if (r.sonando) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (r.sonando) "Pausa" else "Reproducir", 76.dp * k, principal = true, estilo = eb, anillo = progreso) { alTocar(); vm.playPausa() }
                if (r.cargando) CircularProgressIndicator(color = Jc.OroClaro, modifier = Modifier.size(84.dp * k), strokeWidth = 2.dp)
            }
            if (!horizontal) Spacer(Modifier.width(10.dp))
            BotonRedondo(Icons.Rounded.SkipNext, "Siguiente", 58.dp * k, activo = r.haySiguiente, estilo = eb) { alTocar(); vm.siguiente() }
            if (!horizontal) Spacer(Modifier.weight(1f))
            BotonRedondo(
                if (r.repetir == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                when (r.repetir) { Player.REPEAT_MODE_ONE -> "Repetir esta canción"; Player.REPEAT_MODE_ALL -> "Repetir todo"; else -> "No repetir" },
                46.dp * k, encendido = r.repetir != Player.REPEAT_MODE_OFF, estilo = eb,
            ) { alTocar(); vm.alternarRepetir() }
        }
        val modo = when {
            r.aleatorio && r.repetir != Player.REPEAT_MODE_OFF -> "Al azar · repitiendo"
            r.aleatorio -> "Al azar"
            r.repetir == Player.REPEAT_MODE_ONE -> "Repite esta canción"
            r.repetir == Player.REPEAT_MODE_ALL -> "Repite la lista"
            else -> ""
        }
        if (!horizontal && modo.isNotEmpty()) Text(modo, fontSize = 13.sp, color = Jc.Oro, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    }
}

/** El corazón de «me encanta»: late al tocarlo y se llena de rosa. */
@Composable
private fun CorazonFavorita(favorita: Boolean, k: Float, onClick: () -> Unit) {
    var golpe by remember { mutableStateOf(0) }
    val escala by androidx.compose.animation.core.animateFloatAsState(
        if (golpe % 2 == 1) 1.28f else 1f,
        androidx.compose.animation.core.spring(dampingRatio = .35f, stiffness = 600f), label = "corazon",
        finishedListener = { if (golpe % 2 == 1) golpe++ },
    )
    IconButton(onClick = { golpe++; onClick() }, modifier = Modifier.size((48 * k).dp)) {
        Icon(
            if (favorita) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            if (favorita) "Quitar de favoritas" else "Me encanta (agregar a favoritas)",
            tint = if (favorita) Color(0xFFFF4F8B) else Jc.Texto.copy(alpha = .8f),
            modifier = Modifier.size((30 * k).dp).graphicsLayer { scaleX = escala; scaleY = escala },
        )
    }
}

// ───────────────────────── video, portada, letra ─────────────────────────

/** Solo para las fotos automáticas de revisión (el simulador no puede dibujar video real). */
object ModoCaptura { @Volatile var activo = false }

/**
 * Luz ambiental: una copia diminuta (32×18) del video que se actualiza 12 veces por segundo
 * y se derrama, suave y difuminada, sobre lo negro alrededor del video.
 */
class LuzVideo {
    val ancho = 32
    val alto = 18
    private val meta = FloatArray(ancho * alto * 3)
    private val actual = FloatArray(ancho * alto * 3)
    private val pix = IntArray(ancho * alto)
    val imagen: Bitmap = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888)
    var hayImagen = false; private set

    fun recibir(b: Bitmap) {
        b.getPixels(pix, 0, ancho, 0, 0, ancho, alto)
        for (i in pix.indices) {
            val c = pix[i]
            meta[i * 3] = ((c shr 16) and 255) / 255f
            meta[i * 3 + 1] = ((c shr 8) and 255) / 255f
            meta[i * 3 + 2] = (c and 255) / 255f
        }
        if (!hayImagen) { meta.copyInto(actual); hayImagen = true }
    }

    /** Se acerca poco a poco a la imagen nueva (así la luz cambia sin brincos). */
    fun avanzar(dt: Float) {
        if (!hayImagen) return
        val k = (dt * 5f).coerceIn(0f, 1f)
        for (i in actual.indices) actual[i] += (meta[i] - actual[i]) * k
        for (i in pix.indices) {
            val r = (actual[i * 3] * 255).toInt().coerceIn(0, 255)
            val g = (actual[i * 3 + 1] * 255).toInt().coerceIn(0, 255)
            val bb = (actual[i * 3 + 2] * 255).toInt().coerceIn(0, 255)
            pix[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bb
        }
        imagen.setPixels(pix, 0, ancho, 0, 0, ancho, alto)
    }

    /** Para las fotos de revisión: colores parecidos al video de muestra. */
    fun muestra() {
        val tmp = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888)
        for (x in 0 until ancho) for (y in 0 until alto) {
            val f = x / (ancho - 1f)
            val c = when {
                f < .5f -> lerp(Color(0xFF2B4BD0), Color(0xFFD06A2B), f * 2f)
                else -> lerp(Color(0xFFD06A2B), Color(0xFF1FB06A), (f - .5f) * 2f)
            }
            tmp.setPixel(x, y, c.toArgb())
        }
        recibir(tmp); avanzar(1f)
    }
}

@Composable
private fun LuzAmbiental(luz: LuzVideo, intensidad: Float, modifier: Modifier) {
    var cuadro by remember { mutableIntStateOf(0) }
    LaunchedEffect(luz) {
        if (ModoCaptura.activo) luz.muestra()
        var antes = 0L
        while (true) withFrameNanos { n ->
            val dt = if (antes == 0L) .016f else ((n - antes) / 1e9f).coerceIn(0f, .1f)
            antes = n
            luz.avanzar(dt); cuadro++
        }
    }
    val k = intensidad.coerceIn(0f, 1f)
    Canvas(modifier.then(if (android.os.Build.VERSION.SDK_INT >= 31) Modifier.blur(36.dp) else Modifier)) {
        if (cuadro < 0 || !luz.hayImagen) return@Canvas
        drawImage(
            luz.imagen.asImageBitmap(), dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
            alpha = (.35f + .65f * k) * k, filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
        )
        // orillas de la pantalla un poco más oscuras: la luz parece salir del video
        drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .45f)), center, maxOf(size.width, size.height) * .75f))
    }
}

/** Proporción real del video que suena (ancho / alto). */
@Composable
private fun rememberAspectoVideo(): Float {
    val ctx = LocalContext.current
    var ar by remember { mutableFloatStateOf(16f / 9f) }
    if (!ModoCaptura.activo) DisposableEffect(Unit) {
        val p = Reproductor.obtener(ctx)
        fun leer(v: androidx.media3.common.VideoSize) { if (v.width > 0 && v.height > 0) ar = v.width * v.pixelWidthHeightRatio / v.height }
        leer(p.videoSize)
        val oyente = object : Player.Listener { override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) = leer(videoSize) }
        p.addListener(oyente)
        onDispose { p.removeListener(oyente) }
    }
    return ar
}

/**
 * El video vive en un TextureView: se puede mover, achicar, difuminar y acercar sin fallas.
 * Si [luz] no es nulo, 12 veces por segundo copia una imagen diminuta del video (luz ambiental).
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoJubi(modifier: Modifier, luz: LuzVideo?, llenar: Boolean = false) {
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
    LaunchedEffect(vista, luz) {
        if (luz == null) return@LaunchedEffect
        val copia = Bitmap.createBitmap(luz.ancho, luz.alto, Bitmap.Config.ARGB_8888)
        while (true) {
            delay(83)
            val tv = vista?.videoSurfaceView as? TextureView ?: continue
            if (!tv.isAvailable) continue
            val b = runCatching { tv.getBitmap(copia) }.getOrNull() ?: continue
            luz.recibir(b)
        }
    }
}

/** Portada para canciones sin video, con las ondas de la música detrás. */
@Composable
private fun BoxScope.PortadaConOndas(c: Cancion, a: Ajustes, sonando: Boolean, grande: Boolean, horizontal: Boolean) {
    PortadaDeFondo(c)
    FondoMusical(a, sonando, Modifier.matchParentSize(), semilla = c.id.hashCode())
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
        if (c.artista.isNotBlank()) Text(c.artista, fontSize = 16.sp, color = Jc.Oro, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** La portada difuminada de fondo, para que la pantalla se vea viva. */
@Composable
private fun BoxScope.PortadaDeFondo(c: Cancion) {
    if (c.portadaUri != null) {
        AsyncImage(com.vidayretiroconh.jubimusica.ui.components.pedirFoto(androidx.compose.ui.platform.LocalContext.current, c.portadaUri), null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize().blur(44.dp))
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = .6f)))
    }
}

/** Letra encima del video, estilo cine: el renglón actual (con su relleno) y el siguiente o su traducción. */
@Composable
private fun Subtitulo(letra: Letra?, posMs: Long, escala: Float, padAbajo: Dp, est: EstiloLetra, modifier: Modifier) {
    val l = letra?.takeIf { it.sincronizada && it.lineas.isNotEmpty() } ?: return
    val i = l.indiceEn(posMs)
    val (principal, secundario) = est.textos(l, i)
    val siguiente = if (secundario == null) est.textos(l, i + 1).first else ""
    val sombra = Shadow(Color.Black, Offset(0f, 3f), 12f)
    val acento = Jc.Oro
    Column(
        modifier.fillMaxWidth().padding(bottom = padAbajo + 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedContent(
            targetState = i,
            transitionSpec = {
                (fadeIn(tween(260, delayMillis = 90)) + slideInVertically(tween(320)) { it / 2 }) togetherWith
                    (fadeOut(tween(140)) + slideOutVertically(tween(220)) { -it / 2 }) using SizeTransform(clip = false)
            },
            contentAlignment = Alignment.BottomCenter,
            label = "sub",
        ) { k ->
            val (p0, s0) = est.textos(l, k)
            if (p0.isNotBlank()) Box(
                Modifier.fillMaxWidth().drawBehind {
                    if (est.resalte == Resalte.SOMBRA || est.resalte == Resalte.RESPLANDOR) {
                        val alto = size.height * .62f
                        dibujarResalte(est.resalte, est.fuerza, Offset(size.width * .1f, (size.height - alto) / 2), Size(size.width * .8f, alto), acento)
                    }
                },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier.padding(horizontal = 26.dp)
                        .drawBehind { if (est.resalte == Resalte.CAPSULA) dibujarResalte(est.resalte, est.fuerza, Offset.Zero, size, acento) }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val texto = if (est.principalOriginal) est.cantado(l, k, posMs, Color.White.copy(alpha = .92f))
                        else AnnotatedString(p0, SpanStyle(color = est.colorActual))
                    TextoLetra(
                        texto, est,
                        TextStyle(fontSize = (24 * escala).sp, lineHeight = (31 * escala).sp, shadow = est.sombraTexto ?: sombra, textAlign = TextAlign.Center, fontWeight = est.peso, fontFamily = est.fuente),
                    )
                    if (s0 != null) Text(
                        s0, textAlign = TextAlign.Center, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Medium,
                        style = TextStyle(fontSize = (15 * escala).sp, lineHeight = (20 * escala).sp, color = Color.White.copy(alpha = .78f), shadow = sombra),
                    )
                }
            } else Spacer(Modifier.height(1.dp))
        }
        if (siguiente.isNotBlank() && principal.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                siguiente, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium, fontFamily = est.fuente,
                style = TextStyle(fontSize = (16 * escala).sp, color = Color.White.copy(alpha = .75f), shadow = sombra),
                modifier = Modifier.padding(horizontal = 26.dp),
            )
        }
    }
}

/**
 * La letra que avanza sola. La línea que se canta queda SIEMPRE en medio: arriba la que ya pasó,
 * abajo la que sigue. Si el espacio es muy chico (video muy grande), cambia a modo compacto:
 * exactamente 3 líneas que se acomodan solas a la altura disponible.
 * Solo el texto responde al toque; tocar a los lados muestra los controles.
 */
@Composable
private fun VistaLetra(
    letra: Letra?, posMs: Long, escala: Float, buscando: Boolean, sinDatos: Boolean,
    padArriba: Dp, padAbajo: Dp, centrada: Boolean, tocarSalta: Boolean, est: EstiloLetra, modifier: Modifier,
    alTocarLinea: (Long) -> Unit, alBuscar: () -> Unit, alSincronizar: () -> Unit,
    alIA: () -> Unit = {}, alOtroNombre: () -> Unit = {},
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
                if (!sinDatos) {
                    BotonBorde("Buscar con otro nombre", Icons.Rounded.Edit, Modifier.widthIn(max = 320.dp).fillMaxWidth()) { alOtroNombre() }
                    Spacer(Modifier.height(10.dp))
                }
                BotonBorde("Pegarla y sincronizarla", Icons.Rounded.TouchApp, Modifier.widthIn(max = 320.dp).fillMaxWidth()) { alSincronizar() }
            }
        }
        return
    }

    BoxWithConstraints(modifier) {
        val auto = (maxWidth.value / 400f).coerceIn(.6f, 1f)
        val base = 23f * escala * auto
        // ¿Cabe la lista normal? Si no caben ~5 líneas, modo compacto de 3 líneas.
        val compacto = letra.sincronizada && maxHeight < (base * 1.35f * 5.6f).dp + 40.dp
        // en modo compacto, si los controles taparían casi todo, la letra se queda en su lugar (los controles se esconden solos)
        val pb = if (compacto && maxHeight - padArriba - padAbajo < 64.dp) 4.dp else padAbajo
        val pa = if (compacto && maxHeight - padArriba - pb < 64.dp) 4.dp else padArriba
        val marco = Modifier.fillMaxSize().padding(top = pa, bottom = pb)
            // orillas que se desvanecen (arriba y abajo), como en los reproductores premium
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(0f to Color.Transparent, (if (compacto) .04f else .09f) to Color.Black, (if (compacto) .96f else .88f) to Color.Black, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            }
        if (compacto) LetraCompacta(letra, posMs, base, centrada, tocarSalta, est, marco, alTocarLinea)
        else LetraLista(letra, posMs, base, auto, centrada, tocarSalta, est, marco, alTocarLinea, alSincronizar, alIA)
    }
}

@Composable
private fun LetraLista(
    letra: Letra, posMs: Long, base: Float, auto: Float, centrada: Boolean, tocarSalta: Boolean,
    est: EstiloLetra, modifier: Modifier, alTocarLinea: (Long) -> Unit, alSincronizar: () -> Unit, alIA: () -> Unit = {},
) {
    BoxWithConstraints(modifier) {
        val estado = rememberLazyListState()
        val actual = letra.indiceEn(posMs)
        var pausaHasta by remember { mutableLongStateOf(0L) }
        var autoMoviendo by remember { mutableStateOf(false) }
        val mitad = maxHeight / 2
        val densidad = LocalDensity.current
        val acento = Jc.Oro

        LaunchedEffect(estado.isScrollInProgress) {
            if (estado.isScrollInProgress && !autoMoviendo) pausaHasta = System.currentTimeMillis() + 4000
        }
        // La línea que se canta se lleva al centro exacto
        LaunchedEffect(actual, letra, maxHeight, est.modo, est.traduccion != null) {
            if (!letra.sincronizada) return@LaunchedEffect
            val espera = pausaHasta - System.currentTimeMillis()
            if (espera > 0) delay(espera)
            autoMoviendo = true
            val i = actual.coerceAtLeast(0)
            val altoItem = estado.layoutInfo.visibleItemsInfo.firstOrNull { it.index == i }?.size
                ?: with(densidad) { (base * 1.16f * 1.28f).dp.roundToPx() + 6.dp.roundToPx() }
            runCatching { estado.animateScrollToItem(i, altoItem / 2) }
            autoMoviendo = false
        }

        LazyColumn(
            state = estado,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = if (letra.sincronizada) mitad else 18.dp, bottom = mitad),
            verticalArrangement = Arrangement.spacedBy((10 * auto).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!letra.sincronizada) item {
                Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().cristal(RoundedCornerShape(16.dp)).padding(14.dp)) {
                    Text("Esta letra no tiene tiempos, por eso no avanza sola.", fontSize = 14.sp, color = Jc.OroClaro)
                    Spacer(Modifier.height(8.dp))
                    BotonOro("Sincronizar sola con IA", Icons.Rounded.AutoAwesome, Modifier.fillMaxWidth()) { alIA() }
                    Spacer(Modifier.height(8.dp))
                    BotonBorde("Sincronizarla yo («Toca al ritmo»)", Icons.Rounded.TouchApp, Modifier.fillMaxWidth()) { alSincronizar() }
                }
            }
            itemsIndexed(letra.lineas) { i, l ->
                val esActual = letra.sincronizada && i == actual
                val yaPaso = letra.sincronizada && i < actual
                val (principal, secundario) = est.textos(letra, i)
                val color by animateColorAsState(
                    when {
                        !letra.sincronizada -> Jc.Texto
                        esActual -> est.colorActual
                        yaPaso -> Jc.Texto.copy(alpha = est.opacidad * .5f)
                        else -> Jc.Texto.copy(alpha = est.opacidad)
                    },
                    tween(350), label = "c",
                )
                val tam by animateFloatAsState(if (esActual) 1.16f else 1f, tween(380), label = "t")
                val luzResalte by animateFloatAsState(if (esActual) est.fuerza else 0f, tween(420), label = "r")
                // la fila ocupa el ancho, pero solo el texto es tocable
                Box(
                    Modifier.widthIn(max = 640.dp).fillMaxWidth().drawBehind {
                        if (luzResalte > .01f && (est.resalte == Resalte.SOMBRA || est.resalte == Resalte.RESPLANDOR)) {
                            dibujarResalte(est.resalte, luzResalte, Offset(size.width * .04f, 0f), Size(size.width * .92f, size.height), acento)
                        }
                    },
                    contentAlignment = if (centrada) Alignment.Center else Alignment.CenterStart,
                ) {
                    Column(
                        Modifier
                            .drawBehind { if (luzResalte > .01f && est.resalte == Resalte.CAPSULA) dibujarResalte(est.resalte, luzResalte, Offset.Zero, size, acento) }
                            .clip(RoundedCornerShape(12.dp))
                            .then(if (letra.sincronizada && tocarSalta) Modifier.clickable { alTocarLinea(l.tiempoMs) } else Modifier)
                            .padding(vertical = 4.dp, horizontal = 10.dp),
                        horizontalAlignment = if (centrada) Alignment.CenterHorizontally else Alignment.Start,
                    ) {
                        val texto = if (esActual && est.principalOriginal) est.cantado(letra, i, posMs, Jc.Texto.copy(alpha = .9f))
                            else AnnotatedString(principal.ifBlank { "♪" }, SpanStyle(color = color))
                        val estilo = TextStyle(
                            fontFamily = est.fuente, fontSize = (base * tam).sp, lineHeight = (base * tam * 1.28f).sp,
                            fontWeight = if (esActual) est.peso else est.pesoOtras,
                            textAlign = if (centrada) TextAlign.Center else TextAlign.Start,
                            shadow = est.sombraTexto,
                        )
                        if (esActual) TextoLetra(texto, est, estilo) else Text(texto, style = estilo)
                        if (secundario != null) Text(
                            secundario,
                            fontSize = (base * .64f).sp, lineHeight = (base * .82f).sp, fontStyle = FontStyle.Italic,
                            color = (if (esActual) Color(0xFFBFD8FF) else Jc.Texto).copy(alpha = if (esActual) .92f else est.opacidad * .7f),
                            textAlign = if (centrada) TextAlign.Center else TextAlign.Start,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Modo compacto: 3 líneas exactas (la que pasó, la que se canta en medio y la que sigue), del tamaño que quepa. */
@Composable
private fun LetraCompacta(
    letra: Letra, posMs: Long, base: Float, centrada: Boolean, tocarSalta: Boolean,
    est: EstiloLetra, modifier: Modifier, alTocarLinea: (Long) -> Unit,
) {
    val actual = letra.indiceEn(posMs)
    val acento = Jc.Oro
    BoxWithConstraints(modifier.padding(horizontal = 16.dp)) {
        // alto de cada renglón: la de en medio un poco más grande; cada una puede usar 2 renglones
        val unidad = maxHeight.value / (1f + 1.25f + 1f)
        val chica = minOf(base, unidad / (2f * 1.22f)).coerceAtLeast(8f)
        val grande = minOf(base * 1.16f, unidad * 1.25f / (2f * 1.22f)).coerceAtLeast(9f)
        AnimatedContent(
            targetState = actual,
            transitionSpec = {
                (fadeIn(tween(300)) + slideInVertically(tween(360)) { it / 3 }) togetherWith
                    (fadeOut(tween(200)) + slideOutVertically(tween(360)) { -it / 3 })
            },
            label = "compacta",
        ) { i ->
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                listOf(i - 1, i, i + 1).forEachIndexed { k, idx ->
                    val linea = letra.lineas.getOrNull(idx)
                    val esActual = k == 1
                    Box(
                        Modifier.fillMaxWidth().weight(if (esActual) 1.25f else 1f).drawBehind {
                            if (esActual && linea != null && (est.resalte == Resalte.SOMBRA || est.resalte == Resalte.RESPLANDOR)) {
                                dibujarResalte(est.resalte, est.fuerza, Offset(size.width * .03f, size.height * .12f), Size(size.width * .94f, size.height * .76f), acento)
                            }
                        },
                        contentAlignment = if (centrada) Alignment.Center else Alignment.CenterStart,
                    ) {
                        if (linea != null) {
                            val principal = est.textos(letra, idx).first.ifBlank { "♪" }
                            val colorBase = when (k) { 0 -> Jc.Texto.copy(alpha = est.opacidad * .55f); 1 -> est.colorActual; else -> Jc.Texto.copy(alpha = est.opacidad) }
                            val texto = if (esActual && est.principalOriginal) est.cantado(letra, idx, posMs, Jc.Texto.copy(alpha = .9f))
                                else AnnotatedString(principal, SpanStyle(color = colorBase))
                            TextoLetra(
                                texto, est,
                                TextStyle(
                                    fontFamily = est.fuente,
                                    fontSize = (if (esActual) grande else chica).sp,
                                    lineHeight = ((if (esActual) grande else chica) * 1.2f).sp,
                                    fontWeight = if (esActual) est.peso else est.pesoOtras,
                                    textAlign = if (centrada) TextAlign.Center else TextAlign.Start,
                                    shadow = est.sombraTexto,
                                ),
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .drawBehind { if (esActual && est.resalte == Resalte.CAPSULA) dibujarResalte(est.resalte, est.fuerza, Offset.Zero, size, acento) }
                                    .clip(RoundedCornerShape(10.dp))
                                    .then(if (tocarSalta) Modifier.clickable { alTocarLinea(linea.tiempoMs) } else Modifier)
                                    .padding(horizontal = 10.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pantalla bloqueada. Para desbloquear se mantiene presionado (en cualquier parte) 2.5 segundos:
 * un anillo se va llenando y vibra suave a cada cuarto, así sabes cuánto falta.
 */
@Composable
private fun Candado(verCandado: Long, alTocar: () -> Unit, alDesbloquear: () -> Unit) {
    val vibrar = LocalVibrar.current
    val progreso = remember { Animatable(0f) }
    var presionado by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(verCandado, presionado) {
        visible = true
        if (!presionado) { delay(2500); visible = false }
    }
    LaunchedEffect(presionado) {
        if (presionado) {
            var cuarto = 0
            progreso.animateTo(1f, tween(((1f - progreso.value) * 2500).toInt().coerceAtLeast(1), easing = LinearEasing)) {
                val q = (value * 4).toInt()
                if (q > cuarto && q < 4) { cuarto = q; vibrar(Toque.LIGERO) }
            }
            if (progreso.value >= .999f) { progreso.snapTo(0f); alDesbloquear() }
        } else progreso.animateTo(0f, tween(320))
    }
    val tocar by rememberUpdatedState(alTocar)
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                presionado = true; tocar()
                do { val ev = awaitPointerEvent() } while (ev.changes.any { it.pressed })
                presionado = false
            }
        },
    ) {
        AnimatedVisibility(visible || progreso.value > 0f, Modifier.align(Alignment.TopCenter).padding(top = 30.dp), enter = fadeIn(), exit = fadeOut()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val acento = Jc.Oro
                val claro = Jc.OroClaro
                Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.matchParentSize()) {
                        val grueso = 5.dp.toPx()
                        drawCircle(Color.Black.copy(alpha = .55f))
                        drawCircle(Color.White.copy(alpha = .14f), radius = size.minDimension / 2 - grueso / 2, style = Stroke(grueso))
                        drawArc(
                            Brush.sweepGradient(listOf(acento, claro, Color.White, acento)), -90f, 360f * progreso.value, false,
                            topLeft = Offset(grueso / 2, grueso / 2), size = Size(size.width - grueso, size.height - grueso),
                            style = Stroke(grueso, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                        )
                    }
                    Icon(if (progreso.value > .97f) Icons.Rounded.LockOpen else Icons.Rounded.Lock, null, tint = claro, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.height(10.dp))
                val falta = 2.5f * (1f - progreso.value)
                Text(
                    if (progreso.value > 0f) "Sigue presionando… %.1f s".format(falta) else "Pantalla bloqueada · mantén presionado 2.5 s para desbloquear",
                    fontSize = 13.sp, color = Jc.Texto,
                    modifier = Modifier.cristal(RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** Todo lo de la letra en una hoja: tamaño, estilo, traducción y desfase. */
@Composable
fun HojaLetra(a: Ajustes, vm: AppViewModel, c: Cancion, letra: Letra?, idioma: String?, hayTraduccion: Boolean, traduciendo: Boolean, alCerrar: () -> Unit = {}) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 620.dp)) {
            Text("Letra", fontFamily = Titulos, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
            Text("Así se ve la letra en todas tus canciones.", fontSize = 13.sp, color = Jc.TextoSuave)
            Spacer(Modifier.height(14.dp))
            if (letra?.sincronizada == true) {
                // ── al instante: tocas cuando empieza a cantar ──
                val formaT = RoundedCornerShape(20.dp)
                Column(
                    Modifier.fillMaxWidth().clip(formaT)
                        .background(Brush.linearGradient(listOf(Color(0xFF00E5FF).copy(alpha = .22f), Jc.Tarjeta)))
                        .border(1.dp, Color(0xFF00E5FF).copy(alpha = .5f), formaT).padding(16.dp),
                ) {
                    Text("👆 Sincronizar al instante", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
                    Text(
                        "Para cuando la letra va adelantada o atrasada. Mientras suena, toca un botón justo cuando el cantante " +
                            "EMPIECE cualquier línea: la letra completa se mueve a ese momento al instante. Con 3 o 4 toques queda al milisegundo.",
                        fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                    )
                    BotonOro("Empezar a tocar", Icons.Rounded.TouchApp, Modifier.fillMaxWidth()) { vm.empezarToque(); alCerrar() }
                }
                Spacer(Modifier.height(12.dp))
                // afinar con IA: escucha la voz separada y pega cada palabra a cuando se canta
                val afinando by vm.afinando.collectAsState()
                val kar by vm.karaoke.collectAsState()
                val forma = RoundedCornerShape(20.dp)
                Column(
                    Modifier.fillMaxWidth().clip(forma)
                        .background(Brush.linearGradient(listOf(Jc.Oro.copy(alpha = .28f), Jc.Tarjeta)))
                        .border(1.dp, Jc.Oro.copy(alpha = .5f), forma).padding(16.dp),
                ) {
                    Text("🎤 Afinar la letra con la voz", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
                    Text(
                        "⚡ Al instante (segundos): escucha dónde entra el cantante y acomoda cada línea y palabra. " +
                            "🎤 Fino con IA (minutos): primero separa la voz de los instrumentos; es lo más preciso y queda guardado.",
                        fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                    )
                    val fila = if (kar.preparando != c.id) vm.enFilaKaraoke(c.id) else null
                    if (kar.preparando == c.id) {
                        // paso 1: separar la voz (es lo que más tarda)
                        var tic by remember { mutableStateOf(0) }
                        LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1000); tic++ } }
                        val falta = remember(tic, kar) { kar.faltaSeg() }
                        Text("Paso 1 de 2 · separando la voz con IA · ${(kar.avance * 100).toInt()} %", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Jc.OroClaro)
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { kar.avance.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).height(8.dp).clip(RoundedCornerShape(50)),
                            color = Jc.Oro, trackColor = Jc.Linea,
                        )
                        Text(
                            (if (falta == null) "Calculando cuánto falta…" else if (falta >= 90) "Faltan como ${(falta + 30) / 60} min" else "Faltan como $falta s") +
                                " · puedes seguir oyendo música; al terminar afino la letra sola y te aviso.",
                            fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave,
                        )
                    } else if (fila != null) {
                        Text("En la fila: ${if (fila <= 1) "es la que sigue" else "faltan $fila canciones antes"}. Al llegar su turno separo la voz y afino la letra sola.",
                            fontSize = 14.sp, lineHeight = 19.sp, color = Jc.OroClaro)
                    } else if (afinando) Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = Jc.Oro, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Escuchando la voz y acomodando cada palabra…", fontSize = 14.sp, color = Jc.OroClaro)
                    } else {
                        BotonOro("⚡ Afinar al instante", Icons.Rounded.AutoAwesome, Modifier.fillMaxWidth()) { vm.afinarLetra(c.id) }
                        Spacer(Modifier.height(8.dp))
                        BotonBorde("🎤 Afinar fino con IA (unos minutos)", null, Modifier.fillMaxWidth()) { vm.afinarLetra(c.id, fino = true) }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            TituloHoja("Tamaño de la letra")
            Medidor(a.tamanoLetraCancion, .5f, 2f)
            DeslizadorOro(a.tamanoLetraCancion, .5f..2f, pasos = 15) { v -> vm.cambiarAjustes { it.copy(tamanoLetraCancion = v) } }
            Spacer(Modifier.height(10.dp))
            PanelEstiloLetra(a, vm)
            Box(Modifier.padding(vertical = 18.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .07f)))
            PanelTraduccion(a, vm, idioma, hayTraduccion, traduciendo)
            if (letra?.sincronizada == true) {
                Box(Modifier.padding(vertical = 18.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .07f)))
                PanelDesfase(c.desfaseMs, vm)
            }
        }
    }
}

fun formatoVelocidad(v: Float): String =
    if (abs(v - Math.round(v)) < .001f) "${Math.round(v)}×" else "%.2f×".format(v).replace(".00", "").replace(Regex("0×$"), "×")

/** Velocidad de reproducción: de 0.1× (cámara muy lenta) a 4×, con tono natural o tono de disco. */
@Composable
fun PanelVelocidad(v: Float, tonoNatural: Boolean, vm: AppViewModel) {
    val vibrar = LocalVibrar.current
    fun poner(x: Float) {
        val n = (Math.round(x * 20f) / 20f).coerceIn(.1f, 4f).let { if (x in .1f..0.12f) .1f else it }
        vibrar(if (n <= .1f || n >= 4f) Toque.TOPE else Toque.LIGERO)
        vm.cambiarVelocidad(n)
    }
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 620.dp)) {
            Text("Velocidad", fontFamily = Titulos, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
            Text("Para el video y la música. Vuelve a 1× al cerrar la app.", fontSize = 13.sp, color = Jc.TextoSuave)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                BotonRedondo(Icons.Rounded.Remove, "Más lento", 54.dp, activo = v > .1f) { poner(v - .05f) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(formatoVelocidad(v), fontFamily = Titulos, fontSize = 44.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
                    Text(
                        when {
                            v < .3f -> "Cámara súper lenta"; v < .8f -> "Cámara lenta"; v < .99f -> "Un poco más lento"
                            v < 1.01f -> "Normal"; v < 1.6f -> "Un poco más rápido"; v < 2.6f -> "Rápido"; else -> "Muy rápido"
                        },
                        fontSize = 13.sp, color = Jc.TextoSuave,
                    )
                }
                BotonRedondo(Icons.Rounded.Add, "Más rápido", 54.dp, activo = v < 4f) { poner(v + .05f) }
            }
            DeslizadorOro(v, .1f..4f, pasos = 78) { x -> vm.cambiarVelocidad(x) }
            Row(Modifier.fillMaxWidth()) {
                Text("0.1×", fontSize = 11.sp, color = Jc.TextoSuave, modifier = Modifier.weight(1f))
                Text("4×", fontSize = 11.sp, color = Jc.TextoSuave)
            }
            Spacer(Modifier.height(10.dp))
            listOf(listOf(.25f, .5f, .75f, 1f), listOf(1.25f, 1.5f, 2f, 3f)).forEach { fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    fila.forEach { x -> ChipElegir(formatoVelocidad(x), abs(v - x) < .01f, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarVelocidad(x) } }
                }
            }
            Spacer(Modifier.height(6.dp))
            TituloHoja("Tono de la voz")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChipElegir("Natural", tonoNatural, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarTono(true) }
                ChipElegir("De disco", !tonoNatural, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarTono(false) }
            }
            Text(
                if (tonoNatural) "Natural: la voz conserva su tono aunque vaya lenta o rápida."
                else "De disco: como un tocadiscos, lento se oye grave y rápido se oye agudo (efecto ardilla).",
                fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp),
            )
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



/**
 * Menú del reproductor: una cuadrícula de mosaicos con el estado de cada cosa en vivo
 * (qué sonido, cuánto falta para dormir, si el karaoke está listo, en qué carpetas está…).
 */
@Composable
private fun MenuReproductor(
    vm: AppViewModel, c: Cancion?, a: Ajustes, letra: Letra?, velocidad: Float, dormirEn: Long?,
    karaokeListo: Boolean, karaokeOn: Boolean, enCola: Int, carpetas: List<String>, giroFijo: Boolean,
    alElegir: (String) -> Unit,
) {
    val vibrar = LocalVibrar.current
    // alto FIJO: aunque cambien los textos (el temporizador cuenta cada segundo), la hoja no se mueve ni «vibra»
    Column(Modifier.fillMaxHeight(.86f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 18.dp)) {
        // encabezado: la canción
        if (c != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 14.dp)) {
            com.vidayretiroconh.jubimusica.ui.components.Portada(c, Modifier.size(54.dp), 12.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c.titulo, fontFamily = Titulos, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (c.artista.isNotBlank()) Text(c.artista, fontSize = 13.sp, color = Jc.Oro, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        val falta = dormirEn?.let { ((it - System.currentTimeMillis()) / 1000).coerceAtLeast(0) }
        val mosaicos = listOf(
            Mosaico("letra", Icons.Rounded.Subtitles, "Letra", when {
                letra == null -> "Sin letra todavía"
                !letra.sincronizada -> "Sin tiempos · ${nombreKaraoke(a.estiloKaraoke)}"
                else -> "Sincronizada · ${nombreKaraoke(a.estiloKaraoke)}"
            }, letra?.sincronizada == true),
            Mosaico("karaoke", Icons.Rounded.Mic, "Karaoke", when {
                karaokeOn -> "Encendido · voz ${(a.karaokeVoz * 100).roundToInt()} %"
                karaokeListo -> "Listo para cantar"
                else -> "Prepararlo con IA"
            }, karaokeOn),
            Mosaico("sonido", Icons.Rounded.GraphicEq, "Sonido", if (a.eqEncendido) Presets.nombreDe(a.eqBandas, a.misSonidos) + (if (a.refuerzoGraves > .01f) " · graves" else "") else "Apagado (original)", a.eqEncendido),
            Mosaico("dormir", Icons.Rounded.Bedtime, "Dormir", if (falta == null) "Apagado" else if (falta >= 600) "Faltan ${falta / 60} min" else "Faltan %d:%02d".format(falta / 60, falta % 60), dormirEn != null),
            Mosaico("velocidad", Icons.Rounded.Speed, "Velocidad", formatoVelocidad(velocidad), velocidad != 1f),
            Mosaico("cola", Icons.Rounded.QueueMusic, "Lo que sigue", if (enCola == 0) "Nada en cola" else if (enCola == 1) "1 canción" else "$enCola canciones", enCola > 0),
            Mosaico("carpeta", Icons.Rounded.PlaylistAdd, "Agregar a carpeta", if (carpetas.isEmpty()) "En ninguna carpeta" else "Está en: " + carpetas.joinToString(", "), carpetas.isNotEmpty()),
            Mosaico("ambiente", Icons.Rounded.Palette, "Ambiente vivo", Jc.paleta.emoji + " " + Jc.paleta.nombre, true),
        )
        TarjetaFiestaMenu { vibrar(Toque.CLIC); alElegir("fiesta") }
        Spacer(Modifier.height(10.dp))
        val tele by vm.transmision.collectAsState()
        TarjetaTele(tele) { vibrar(Toque.CLIC); alElegir("tele") }
        mosaicos.chunked(2).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                fila.forEach { m -> TarjetaMosaico(m, Modifier.weight(1f)) { vibrar(Toque.CLIC); alElegir(m.id) } }
                if (fila.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(4.dp))
        if (giroFijo) OpcionMenu(Icons.Rounded.ScreenLockRotation, "Volver al giro automático") { alElegir("giro") }
        if (c != null) {
            OpcionMenu(Icons.Rounded.Search, "Buscar la letra en internet") { alElegir("buscar") }
            OpcionMenu(Icons.Rounded.TouchApp, "Sincronizar letra: «Toca al ritmo»") { alElegir("sincronizar") }
            OpcionMenu(Icons.Rounded.Share, "Compartir en redes (imagen con tu línea)") { alElegir("compartir") }
            OpcionMenu(Icons.Rounded.Image, "Portada en alta calidad (oficial)") { alElegir("portada") }
        }
        OpcionMenu(Icons.Rounded.Settings, "Todos los ajustes") { alElegir("ajustes") }
    }
}

/** Mosaico ancho: dónde está sonando (este celular, la tele, el Nest Hub…). */
@Composable
private fun TarjetaTele(e: com.vidayretiroconh.jubimusica.playback.Transmision.Estado, onClick: () -> Unit) {
    val a = e.aparato
    val forma = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(forma)
            .background(Brush.linearGradient(listOf(Jc.Oro.copy(alpha = if (a != null) .55f else .28f), Jc.Tarjeta)))
            .border(1.dp, if (a != null) Jc.Oro else Jc.BordeCristal, forma)
            .clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(a?.emoji ?: "📺", fontSize = 30.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(if (a != null) "Sonando en ${a.nombre}" else "Mandar a la tele o bocina", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(if (a != null) "Toca para cambiar o regresarla al celular" else "Nest Hub, Chromecast, Google TV, teles Samsung, LG…", fontSize = 13.sp, lineHeight = 17.sp, color = Jc.TextoSuave, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(if (a != null) Icons.Rounded.CastConnected else Icons.Rounded.Cast, null, tint = Jc.OroClaro, modifier = Modifier.size(28.dp))
    }
}

private class Mosaico(val id: String, val icono: androidx.compose.ui.graphics.vector.ImageVector, val titulo: String, val estado: String, val activo: Boolean)

@Composable
private fun TarjetaMosaico(m: Mosaico, modifier: Modifier, onClick: () -> Unit) {
    val forma = RoundedCornerShape(20.dp)
    val p = Jc.paleta
    Column(
        modifier.heightIn(min = 112.dp).clip(forma)
            .background(
                if (m.activo) Brush.linearGradient(listOf(Color(p.cielo[1]).copy(alpha = .38f), Color(p.cielo[2]).copy(alpha = .14f), Jc.Tarjeta))
                else Brush.linearGradient(listOf(Jc.Tarjeta2, Jc.Tarjeta)),
            )
            .border(1.dp, if (m.activo) Jc.Oro.copy(alpha = .55f) else Jc.BordeCristal, forma)
            .clickable(onClick = onClick).padding(14.dp),
    ) {
        Box(
            Modifier.size(42.dp).clip(CircleShape)
                .background(if (m.activo) Jc.Dorado else Brush.linearGradient(listOf(Jc.Cristal, Jc.Cristal))),
            contentAlignment = Alignment.Center,
        ) { Icon(m.icono, null, tint = if (m.activo) Jc.sobre(Jc.Oro) else Jc.Oro, modifier = Modifier.size(24.dp)) }
        Spacer(Modifier.height(10.dp))
        Text(m.titulo, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, minLines = 1, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(m.estado, fontSize = 12.sp, lineHeight = 15.sp, color = if (m.activo) Jc.OroClaro else Jc.TextoSuave, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** El panel de «Sincronizar al instante»: tocas ¡YA! cuando el cantante empieza una línea. */
@Composable
internal fun PanelToque(vm: AppViewModel, t: AppViewModel.EstadoToque, letra: Letra?) {
    val vibrar = LocalVibrar.current
    var tic by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(100); tic++ } }
    val pos = remember(tic) { vm.posicionAhora() }
    // la línea que viene (para saber qué esperar)
    val siguiente = letra?.lineas?.filter { it.texto.isNotBlank() }?.firstOrNull { it.tiempoMs > pos - 250 }
    val forma = RoundedCornerShape(26.dp)
    Column(
        Modifier.navigationBarsPadding().padding(12.dp).widthIn(max = 560.dp).fillMaxWidth().clip(forma)
            .background(Brush.verticalGradient(listOf(Color(0xF2201A2A), Color(0xF2120E18))))
            .border(1.dp, Color(0xFF00E5FF).copy(alpha = .6f), forma).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("👆 Toca «¡YA!» justo cuando el cantante EMPIECE cualquier línea", fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, textAlign = TextAlign.Center)
        if (siguiente != null) Text("Viene: «${siguiente.texto}»", fontSize = 13.sp, color = Jc.TextoSuave, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(12.dp))
        var golpe by remember { mutableStateOf(0) }
        val escala by androidx.compose.animation.core.animateFloatAsState(if (golpe % 2 == 1) .92f else 1f, androidx.compose.animation.core.tween(90), label = "ya")
        Box(
            Modifier.size(128.dp).graphicsLayer { scaleX = escala; scaleY = escala }.clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFF7CF7FF), Color(0xFF00B8D4), Color(0xFF006978))))
                .border(3.dp, Color.White.copy(alpha = .8f), CircleShape)
                .pointerInput(Unit) {
                    // se cuenta al TOCAR (no al soltar): así no se pierden milisegundos
                    awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); if (e.changes.any { it.pressed && !it.previousPressed }) { vm.toqueSincronizar(); vibrar(Toque.CLIC); golpe++ } } }
                },
            contentAlignment = Alignment.Center,
        ) { Text("¡YA!", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color(0xFF00242A)) }
        Spacer(Modifier.height(10.dp))
        Text(
            if (t.toques == 0) "Escucha y toca cuando empiece a cantar. El primer toque corrige todo; los demás afinan."
            else "Toques: ${t.toques} · este toque: %+.2f s · movida en total: %+.2f s".format((t.ultimoMs ?: 0) / 1000f, t.corregidoMs / 1000f),
            fontSize = 13.sp, lineHeight = 18.sp, color = if (t.toques == 0) Jc.TextoSuave else Jc.OroClaro, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (t.toques > 0) BotonBorde("Deshacer", null, Modifier.weight(1f)) { vm.moverLetra(-t.corregidoMs); vm.empezarToque() }
            BotonOro("Listo", Icons.Rounded.Check, Modifier.weight(1f)) { vm.terminarToque() }
        }
    }
}

/** Portadas oficiales en alta calidad para escoger (catálogo de Apple Music). */
@Composable
fun HojaPortadaHD(
    c: Cancion, st: com.vidayretiroconh.jubimusica.ui.AppViewModel.EstadoPortadas, conexion: com.vidayretiroconh.jubimusica.data.Conexion, modifier: Modifier,
    alBuscar: () -> Unit, alUsar: (com.vidayretiroconh.jubimusica.data.Portadas.Opcion) -> Unit, alAjustes: () -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(modifier.padding(horizontal = 18.dp).padding(bottom = 22.dp)) {
        Text("🖼️ Portada en alta calidad", fontFamily = Titulos, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
        Text("Busco la portada OFICIAL del disco en el catálogo de Apple Music y la guardo en ${com.vidayretiroconh.jubimusica.data.Portadas.LADO} × ${com.vidayretiroconh.jubimusica.data.Portadas.LADO} (se ve nítida hasta en la tele). Escoge la correcta.",
            fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp))
        // de dónde sale el internet: claro y a la vista
        val forma = RoundedCornerShape(14.dp)
        Row(Modifier.padding(top = 10.dp).fillMaxWidth().clip(forma).background(Jc.Cristal).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🌐", fontSize = 18.sp)
            Spacer(Modifier.width(8.dp))
            Text(
                "Usa internet: " + when (conexion) {
                    com.vidayretiroconh.jubimusica.data.Conexion.NUNCA -> "apagado (nunca)"
                    com.vidayretiroconh.jubimusica.data.Conexion.WIFI -> "solo Wi-Fi · tus datos no se tocan"
                    com.vidayretiroconh.jubimusica.data.Conexion.TODAS -> "Wi-Fi primero, y datos si no hay Wi-Fi"
                } + " · buscar ≈ 15 KB, cada portada ≈ 300–600 KB",
                fontSize = 12.sp, lineHeight = 16.sp, color = Jc.Texto, modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(12.dp))
        // la de ahorita
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.vidayretiroconh.jubimusica.ui.components.Portada(c, Modifier.size(64.dp), 12.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("La de ahorita", fontSize = 12.sp, color = Jc.TextoSuave)
                Text(c.titulo, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (c.artista.isNotBlank()) Text(c.artista, fontSize = 13.sp, color = Jc.Oro, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(14.dp))
        when {
            st.buscando -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = Jc.Oro, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text("Buscando la portada oficial…", fontSize = 14.sp, color = Jc.OroClaro)
            }
            st.mensaje != null -> {
                Text(st.mensaje, fontSize = 14.sp, lineHeight = 19.sp, color = Jc.Texto)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BotonBorde("Buscar otra vez", Icons.Rounded.Refresh, Modifier.weight(1f)) { alBuscar() }
                    BotonBorde("Ajustes de internet", null, Modifier.weight(1f)) { alAjustes() }
                }
            }
            else -> st.opciones.chunked(2).forEachIndexed { fi, fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                    fila.forEachIndexed { ci, o ->
                        val primera = fi == 0 && ci == 0
                        val f = RoundedCornerShape(16.dp)
                        Column(
                            Modifier.weight(1f).clip(f).background(Jc.Cristal)
                                .border(if (primera) 1.5.dp else 1.dp, if (primera) Jc.Oro else Jc.BordeCristal, f)
                                .clickable(enabled = st.guardando == null) { alUsar(o) }.padding(8.dp),
                        ) {
                            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(Jc.Tarjeta2), contentAlignment = Alignment.Center) {
                                AsyncImage(o.chica, null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                                if (st.guardando == o.grande) {
                                    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = .5f)))
                                    CircularProgressIndicator(color = Jc.Oro, strokeWidth = 3.dp, modifier = Modifier.size(34.dp))
                                }
                                if (primera) Text("La más parecida", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Jc.sobre(Jc.Oro),
                                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp).clip(RoundedCornerShape(50)).background(Jc.Oro).padding(horizontal = 8.dp, vertical = 2.dp))
                            }
                            Text(o.disco.ifBlank { o.cancion }, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                            Text(o.artista, fontSize = 12.sp, color = Jc.TextoSuave, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (fila.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        if (!st.buscando && st.opciones.isNotEmpty())
            Text("Toca la correcta y se guarda en la carpeta de la canción (reemplaza la de ahorita).", fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave)
        @Suppress("UNUSED_VARIABLE") val x = ctx
    }
}

/** El momento congelado que se comparte: la canción, su letra, el segundo exacto y la duración. */
data class MomentoCompartir(val cancion: Cancion, val letra: com.vidayretiroconh.jubimusica.data.Letra?, val ms: Long, val dur: Long, val captura: android.graphics.Bitmap? = null)

/** Una foto de lo que se ve en la pantalla (el efecto, el video y la letra) para usarla de fondo al compartir. */
suspend fun capturarPantalla(actividad: android.app.Activity?): android.graphics.Bitmap? {
    val ventana = actividad?.window ?: return null
    val vista = ventana.decorView
    val w = vista.width; val h = vista.height
    if (w <= 0 || h <= 0) return null
    val esc = (1080f / w).coerceAtMost(1f)
    val bmp = runCatching { android.graphics.Bitmap.createBitmap((w * esc).toInt(), (h * esc).toInt(), android.graphics.Bitmap.Config.ARGB_8888) }.getOrNull() ?: return null
    return kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        runCatching {
            android.view.PixelCopy.request(ventana, bmp, { r -> if (cont.isActive) cont.resumeWith(Result.success(if (r == android.view.PixelCopy.SUCCESS) bmp else null)) },
                android.os.Handler(android.os.Looper.getMainLooper()))
        }.onFailure { if (cont.isActive) cont.resumeWith(Result.success(null)) }
    }
}

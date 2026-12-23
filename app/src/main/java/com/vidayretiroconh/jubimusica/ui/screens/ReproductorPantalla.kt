package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.data.Letra
import com.vidayretiroconh.jubimusica.playback.Reproductor
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.Pantalla
import com.vidayretiroconh.jubimusica.ui.Vista
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonRedondo
import com.vidayretiroconh.jubimusica.ui.components.Pildora
import com.vidayretiroconh.jubimusica.ui.components.Portada
import com.vidayretiroconh.jubimusica.ui.components.tiempo
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@androidx.compose.runtime.Composable
fun PantallaReproductor(vm: AppViewModel) {
    val r by vm.repro.collectAsState()
    val e by vm.biblioteca.collectAsState()
    val letra by vm.letra.collectAsState()
    val vista by vm.vista.collectAsState()
    val ajustes by vm.ajustes.collectAsState()
    val buscando by vm.buscandoLetra.collectAsState()
    val dormirEn by vm.dormirEn.collectAsState()
    val c = r.cancion?.let { rc -> e.canciones.firstOrNull { it.id == rc.id } ?: rc }
    var menu by remember { mutableStateOf(false) }
    var aCarpeta by remember { mutableStateOf(false) }
    var crearCon by remember { mutableStateOf(false) }

    // Con letra y sonando, la pantalla no se apaga (para poder cantar)
    val vistaAndroid = LocalView.current
    DisposableEffect(vista, r.sonando) {
        vistaAndroid.keepScreenOn = vista == Vista.CON_LETRA && r.sonando
        onDispose { vistaAndroid.keepScreenOn = false }
    }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2A2212), Jc.Fondo, Jc.Fondo)))
            .statusBarsPadding().navigationBarsPadding(),
    ) {
        // ── Barra superior ──
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.regresar() }, modifier = Modifier.size(60.dp)) {
                Icon(Icons.Rounded.KeyboardArrowDown, "Regresar", tint = Jc.Texto, modifier = Modifier.size(42.dp))
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("REPRODUCIENDO", fontSize = 13.sp, letterSpacing = 2.sp, color = Jc.Oro, fontWeight = FontWeight.Bold)
                if (dormirEn != null) Pildora("🌙 Temporizador activo", Jc.OroClaro)
            }
            IconButton(onClick = { menu = true }, modifier = Modifier.size(60.dp)) {
                Icon(Icons.Rounded.MoreVert, "Más opciones", tint = Jc.Texto, modifier = Modifier.size(34.dp))
            }
        }

        if (c == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Elige una canción para empezar.", fontSize = 20.sp, color = Jc.TextoSuave)
            }
        } else {

        // ── Selector de modo ──
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChipModo("Normal", vista == Vista.NORMAL, Modifier.weight(1f)) { vm.cambiarVista(Vista.NORMAL) }
            ChipModo("Con letra", vista == Vista.CON_LETRA, Modifier.weight(1f)) { vm.cambiarVista(Vista.CON_LETRA) }
            ChipModo("Karaoke", false, Modifier.weight(1f), etiqueta = "Fase 2", habilitado = false) {}
        }

        // ── Contenido central ──
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (vista == Vista.NORMAL) {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (c.esVideo) VideoJubi(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp)))
                    else Portada(c, Modifier.fillMaxWidth(.86f).aspectRatio(1f), 26.dp)
                    Spacer(Modifier.height(22.dp))
                    TituloCancion(c, centrado = true)
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    if (c.esVideo) {
                        VideoJubi(Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp)))
                        Spacer(Modifier.height(6.dp))
                    } else {
                        Row(Modifier.padding(horizontal = 18.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Portada(c, Modifier.size(58.dp), 12.dp)
                            Spacer(Modifier.width(12.dp))
                            TituloCancion(c, centrado = false, chico = true)
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        VistaLetra(
                            letra = letra, posMs = r.posicionMs, escala = ajustes.tamanoLetraCancion,
                            buscando = buscando, sinDatos = ajustes.modoSinDatos,
                            alTocarLinea = { vm.irA(it) },
                            alBuscar = { vm.buscarLetra(c.id) },
                            alSincronizar = { vm.ir(Pantalla.Sincronizar(c.id)) },
                        )
                    }
                }
            }
        }

        // ── Controles ──
        Controles(vm, c)
        }
    }

    if (menu && c != null) {
        val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { menu = false }, sheetState = hoja, containerColor = Jc.Fondo2) {
            Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 18.dp)) {
                Text("Temporizador para dormir", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 45, 60).forEach { m ->
                        BotonBorde("$m", null, Modifier.weight(1f)) { vm.dormir(m); menu = false }
                    }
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
                        BotonBorde("Más temprano", Icons.Rounded.FastRewind, Modifier.weight(1f)) { vm.moverLetra(-500) }
                        BotonBorde("Más tarde", Icons.Rounded.FastForward, Modifier.weight(1f)) { vm.moverLetra(500) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OpcionMenu(Icons.Rounded.Search, "Buscar la letra en internet") { vm.buscarLetra(c.id); menu = false }
                OpcionMenu(Icons.Rounded.TouchApp, "Sincronizar letra: «Toca al ritmo»") { menu = false; vm.ir(Pantalla.Sincronizar(c.id)) }
                OpcionMenu(Icons.Rounded.Favorite, "Agregar a una carpeta") { menu = false; aCarpeta = true }
            }
        }
    }
    if (aCarpeta && c != null) DialogoElegirCarpeta(
        e.carpetas, { aCarpeta = false }, { vm.agregarACarpeta(it, listOf(c.id)) }, { aCarpeta = false; crearCon = true },
    )
    if (crearCon && c != null) DialogoCarpeta(null, { crearCon = false }) { n, col, em -> vm.crearCarpeta(n, col, em, listOf(c.id)) }
}

@Composable
private fun TituloCancion(c: Cancion, centrado: Boolean, chico: Boolean = false) {
    Column(horizontalAlignment = if (centrado) Alignment.CenterHorizontally else Alignment.Start) {
        Text(
            c.titulo, fontSize = if (chico) 19.sp else 26.sp, fontWeight = FontWeight.ExtraBold, color = Jc.Texto,
            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = if (centrado) TextAlign.Center else TextAlign.Start,
            lineHeight = if (chico) 23.sp else 31.sp,
        )
        if (c.artista.isNotBlank()) Text(c.artista, fontSize = if (chico) 15.sp else 19.sp, color = Jc.Oro, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ChipModo(texto: String, activo: Boolean, modifier: Modifier, etiqueta: String? = null, habilitado: Boolean = true, onClick: () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    Column(
        modifier.heightIn(min = 54.dp).clip(forma)
            .background(if (activo) Jc.Dorado else Brush.linearGradient(listOf(Jc.Tarjeta, Jc.Tarjeta)))
            .border(1.dp, if (activo) Color.Transparent else Jc.Linea, forma)
            .clickable(enabled = habilitado, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text(
            texto, fontSize = 17.sp, fontWeight = FontWeight.Bold,
            color = when { activo -> Jc.Fondo; habilitado -> Jc.Texto; else -> Jc.TextoSuave.copy(alpha = .6f) },
        )
        if (etiqueta != null) Text(etiqueta, fontSize = 11.sp, color = Jc.Oro.copy(alpha = .8f))
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoJubi(modifier: Modifier) {
    AndroidView(
        modifier = modifier.background(Color.Black),
        factory = { ctx ->
            PlayerView(ctx).apply {
                player = Reproductor.obtener(ctx)
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShutterBackgroundColor(android.graphics.Color.BLACK)
            }
        },
        onRelease = { it.player = null },
    )
}

/** La letra que avanza sola, como en Spotify: la línea actual se ilumina en dorado. */
@Composable
private fun VistaLetra(
    letra: Letra?, posMs: Long, escala: Float, buscando: Boolean, sinDatos: Boolean,
    alTocarLinea: (Long) -> Unit, alBuscar: () -> Unit, alSincronizar: () -> Unit,
) {
    if (letra == null || letra.lineas.isEmpty()) {
        Column(
            Modifier.fillMaxSize().padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            if (buscando) {
                CircularProgressIndicator(color = Jc.Oro, modifier = Modifier.size(54.dp))
                Spacer(Modifier.height(14.dp))
                Text("Buscando la letra…", fontSize = 20.sp, color = Jc.Texto)
            } else {
                Text("🎤", fontSize = 48.sp)
                Text("Esta canción todavía no tiene letra", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                if (!sinDatos) BotonBorde("Buscar en internet", Icons.Rounded.Search, Modifier.fillMaxWidth()) { alBuscar() }
                Spacer(Modifier.height(10.dp))
                BotonBorde("Pegarla y sincronizarla yo", Icons.Rounded.TouchApp, Modifier.fillMaxWidth()) { alSincronizar() }
            }
        }
        return
    }

    val estado = rememberLazyListState()
    val actual = letra.indiceEn(posMs)
    var pausaHasta by remember { mutableLongStateOf(0L) }
    var autoMoviendo by remember { mutableStateOf(false) }

    // Si el usuario mueve la letra con el dedo, se deja de seguir 4 segundos
    LaunchedEffect(estado.isScrollInProgress) {
        if (estado.isScrollInProgress && !autoMoviendo) pausaHasta = System.currentTimeMillis() + 4000
    }
    LaunchedEffect(actual, letra) {
        if (!letra.sincronizada || actual < 0) return@LaunchedEffect
        if (System.currentTimeMillis() < pausaHasta) {
            delay(pausaHasta - System.currentTimeMillis())
        }
        autoMoviendo = true
        runCatching { estado.animateScrollToItem((actual - 2).coerceAtLeast(0)) }
        autoMoviendo = false
    }

    LazyColumn(
        state = estado,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 260.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (!letra.sincronizada) item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Jc.Tarjeta).padding(14.dp),
            ) {
                Text("Esta letra no tiene tiempos, por eso no avanza sola.", fontSize = 16.sp, color = Jc.OroClaro)
                Spacer(Modifier.height(8.dp))
                BotonBorde("Sincronizarla: «Toca al ritmo»", Icons.Rounded.TouchApp, Modifier.fillMaxWidth()) { alSincronizar() }
            }
        }
        itemsIndexed(letra.lineas) { i, l ->
            val esActual = letra.sincronizada && i == actual
            val yaPaso = letra.sincronizada && i < actual
            val color by animateColorAsState(
                when { !letra.sincronizada -> Jc.Texto; esActual -> Jc.OroClaro; yaPaso -> Jc.Texto.copy(alpha = .38f); else -> Jc.Texto.copy(alpha = .72f) },
                tween(350), label = "c",
            )
            val tam by animateFloatAsState(if (esActual) 1.12f else 1f, tween(350), label = "t")
            val base = 25f * escala
            Text(
                l.texto.ifBlank { "♪" },
                fontSize = (base * tam).sp, lineHeight = (base * tam * 1.3f).sp,
                fontWeight = if (esActual) FontWeight.ExtraBold else FontWeight.Bold,
                color = color,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .then(if (letra.sincronizada) Modifier.clickable { alTocarLinea(l.tiempoMs) } else Modifier)
                    .padding(vertical = 4.dp, horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun Controles(vm: AppViewModel, c: Cancion) {
    val r by vm.repro.collectAsState()
    var arrastrando by remember { mutableStateOf(false) }
    var valor by remember { mutableFloatStateOf(0f) }
    val dur = r.duracionMs.coerceAtLeast(1)
    val progreso = if (arrastrando) valor else (r.posicionMs.toFloat() / dur).coerceIn(0f, 1f)

    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 10.dp)) {
        Slider(
            value = progreso,
            onValueChange = { arrastrando = true; valor = it },
            onValueChangeFinished = { vm.irA((valor * dur).toLong()); arrastrando = false },
            colors = SliderDefaults.colors(thumbColor = Jc.OroClaro, activeTrackColor = Jc.Oro, inactiveTrackColor = Jc.Tarjeta2),
            modifier = Modifier.fillMaxWidth().height(40.dp),
        )
        Row(Modifier.fillMaxWidth()) {
            Text(tiempo((progreso * dur).toLong()), fontSize = 15.sp, color = Jc.TextoSuave)
            Spacer(Modifier.weight(1f))
            Text(tiempo(r.duracionMs), fontSize = 15.sp, color = Jc.TextoSuave)
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            BotonRedondo(
                Icons.Rounded.Shuffle, if (r.aleatorio) "Aleatorio encendido" else "Aleatorio apagado", 52.dp,
                activo = true,
            ) { vm.alternarAleatorio() }
            BotonRedondo(Icons.Rounded.SkipPrevious, "Anterior", 64.dp) { vm.anterior() }
            Box(contentAlignment = Alignment.Center) {
                BotonRedondo(if (r.sonando) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (r.sonando) "Pausa" else "Reproducir", 88.dp, principal = true) { vm.playPausa() }
                if (r.cargando) CircularProgressIndicator(color = Jc.OroClaro, modifier = Modifier.size(96.dp), strokeWidth = 3.dp)
            }
            BotonRedondo(Icons.Rounded.SkipNext, "Siguiente", 64.dp, activo = r.haySiguiente) { vm.siguiente() }
            BotonRedondo(
                if (r.repetir == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                when (r.repetir) { Player.REPEAT_MODE_ONE -> "Repetir esta canción"; Player.REPEAT_MODE_ALL -> "Repetir todo"; else -> "No repetir" },
                52.dp,
            ) { vm.alternarRepetir() }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                when { r.aleatorio && r.repetir != Player.REPEAT_MODE_OFF -> "Al azar · repitiendo"; r.aleatorio -> "Al azar"; r.repetir == Player.REPEAT_MODE_ONE -> "Repite esta canción"; r.repetir == Player.REPEAT_MODE_ALL -> "Repite la lista"; else -> "" },
                fontSize = 14.sp, color = Jc.Oro,
            )
            IconButton(onClick = { vm.favorita(c.id) }, modifier = Modifier.size(56.dp)) {
                Icon(
                    if (c.favorita) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (c.favorita) "Quitar de favoritas" else "Agregar a favoritas",
                    tint = if (c.favorita) Color(0xFFFF6F91) else Jc.TextoSuave, modifier = Modifier.size(34.dp),
                )
            }
        }
    }
}

package com.vidayretiroconh.jubimusica.ui.screens

import com.vidayretiroconh.jubimusica.data.plural
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.vidayretiroconh.jubimusica.ui.components.contornoNeon
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.vidayretiroconh.jubimusica.ui.components.MediaEncuadrada
import com.vidayretiroconh.jubimusica.R
import com.vidayretiroconh.jubimusica.data.Carpeta
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.Especial
import com.vidayretiroconh.jubimusica.ui.Pantalla
import com.vidayretiroconh.jubimusica.ui.ProgresoImportacion
import com.vidayretiroconh.jubimusica.ui.components.BotonOro
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import java.util.Calendar

private data class Acceso(val id: String, val nombre: String, val emoji: String, val cuantas: Int, val color: Color, val apariencia: Carpeta? = null)

@Composable
fun PantallaInicio(vm: AppViewModel, espacioAbajo: Int) {
    val e by vm.biblioteca.collectAsState()
    val a by vm.ajustes.collectAsState()
    val imp by vm.importando.collectAsState()
    var nueva by remember { mutableStateOf(false) }
    val agregar = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        vm.agregar(uris)
    }

    fun colorDe(id: String, def: Color) = a.coloresEspeciales[id]?.let { Color(it) } ?: def
    val org by vm.organizacion.collectAsState()
    val porAcomodar = remember(e) { vm.cancionesDe(Especial.ACOMODAR, e).size }
    val listosKaraoke by vm.karaokeListos.collectAsState()
    val accesos = buildList {
        if (porAcomodar > 0 && e.carpetas.isNotEmpty()) add(Acceso(Especial.ACOMODAR, "Por acomodar", "📥", porAcomodar, colorDe(Especial.ACOMODAR, Color(0xFF00838F)), e.especiales[Especial.ACOMODAR]))
        add(Acceso(Especial.TODAS, "Todas mis canciones", "🎶", e.canciones.size, colorDe(Especial.TODAS, Jc.OroFuerte), e.especiales[Especial.TODAS]))
        add(Acceso(Especial.FAVORITAS, "Favoritas", "❤️", e.canciones.count { it.favorita }, colorDe(Especial.FAVORITAS, Color(0xFFC2185B)), e.especiales[Especial.FAVORITAS]))
        // tus canciones ya convertidas en karaoke: se llena sola
        add(Acceso(Especial.KARAOKE, "Karaoke", "🍻", e.canciones.count { it.id in listosKaraoke }, colorDe(Especial.KARAOKE, Color(0xFFD98A0B)), e.especiales[Especial.KARAOKE]))
        add(Acceso(Especial.MAS, "Las que más escucho", "🔥", minOf(20, e.canciones.count { it.vecesEscuchada > 0 || it.msEscuchado > 0 }), colorDe(Especial.MAS, Color(0xFFB5532E)), e.especiales[Especial.MAS]))
        add(Acceso(Especial.RECIENTES, "Recién agregadas", "✨", minOf(50, e.canciones.size), colorDe(Especial.RECIENTES, Jc.Azul), e.especiales[Especial.RECIENTES]))
        val v = e.canciones.count { it.esVideo }
        if (v > 0) add(Acceso(Especial.VIDEOS, "Videos", "🎬", v, colorDe(Especial.VIDEOS, Color(0xFF5B3A8C)), e.especiales[Especial.VIDEOS]))
    }

    val estadoGrid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    LaunchedEffect(estadoGrid) {
        androidx.compose.runtime.snapshotFlow { estadoGrid.firstVisibleItemIndex == 0 && estadoGrid.firstVisibleItemScrollOffset < 900 }
            .collect { com.vidayretiroconh.jubimusica.ui.components.TeleVisible.visible.value = it }
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { com.vidayretiroconh.jubimusica.ui.components.TeleVisible.visible.value = false } }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = estadoGrid,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = (espacioAbajo + 24).dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                // el título, más grande y al centro
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    com.vidayretiroconh.jubimusica.ui.components.MarcaCocoteando(tamLetra = 34.sp)
                }
                Spacer(Modifier.height(6.dp))
                // la tele con la playa: saludo, canciones, ambiente, la canción con ⏮ ▶ ⏭ y los 3 botones
                TeleInicio(
                    vm, saludo() + (a.nombre.takeIf { it.isNotBlank() }?.let { ", $it" } ?: ""), e.canciones.size,
                ) { agregar.launch(arrayOf("audio/*", "video/*")) }
                // la fiesta: todos con la letra en su celular
                if (e.canciones.isNotEmpty()) { Spacer(Modifier.height(12.dp)); TarjetaFiestaMenu { vm.ir(Pantalla.Fiesta) } }
                imp?.let { TarjetaProgreso(it) }
                // la app encontró canciones repetidas (misma grabación con distinto nombre)
                val repetidas by vm.repetidasEncontradas.collectAsState()
                if (repetidas.isNotEmpty()) Row(
                    Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(Jc.Oro.copy(alpha = .35f), Jc.Tarjeta)))
                        .border(1.dp, Jc.Oro.copy(alpha = .6f), RoundedCornerShape(20.dp))
                        .clickable { vm.revisarRepetidasEncontradas() }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("🔍", fontSize = 28.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (repetidas.size == 1) "Encontré 1 canción repetida" else "Encontré ${repetidas.size} canciones repetidas", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
                        Text("Son la misma grabación con distinto nombre. Toca para escucharlas y elegir cuál dejar.", fontSize = 13.sp, lineHeight = 17.sp, color = Jc.TextoSuave)
                    }
                }
            }
        }

        if (e.lista && e.canciones.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { Vacio() }
        } else {
            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 9.dp)) {
                    items(accesos, key = { it.id }) { ac -> TarjetaAcceso(ac) { vm.ir(Pantalla.VerCarpeta(ac.id)) } }
                }
            }
        }

        // ── Acomodo inteligente: mezclas por ritmo y energía, artistas y géneros (se arman solos) ──
        if (e.canciones.size >= 2) item(span = { GridItemSpan(maxLineSpan) }) {
            AcomodoInteligente(vm, e, org)
        }

        if (e.canciones.any { it.msEscuchado > 0 }) item(span = { GridItemSpan(maxLineSpan) }) {
            TarjetaResumen(e.canciones) { vm.ir(Pantalla.Resumen) }
        }
        if (e.canciones.any { it.msEscuchado > 0 }) item(span = { GridItemSpan(maxLineSpan) }) {
            com.vidayretiroconh.jubimusica.ui.screens.ParaTiEnLaRed(e.canciones)
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Text("Mis carpetas", fontFamily = com.vidayretiroconh.jubimusica.ui.theme.Caricatura, fontSize = 21.sp, color = Color(0xFFFFE3F3), modifier = Modifier.padding(top = 6.dp))
        }
        items(e.carpetas, key = { it.id }) { c ->
            TarjetaCarpeta(c) { vm.ir(Pantalla.VerCarpeta(c.id)) }
        }
        item { TarjetaNueva { nueva = true } }
    }

    if (nueva) DialogoCarpeta(null, { nueva = false }) { n, col, em -> vm.crearCarpeta(n, col, em) }
}

/** Entrada a «Tu Resumen»: tiempo total escuchado y tu canción número 1. */
@Composable
private fun TarjetaResumen(canciones: List<com.vidayretiroconh.jubimusica.data.Cancion>, onClick: () -> Unit) {
    val total = canciones.sumOf { it.msEscuchado }
    val top = canciones.maxByOrNull { it.msEscuchado }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Jc.OroOscuro, Color(0xFF1A1410), Jc.Tarjeta)))
            .border(1.dp, Jc.Linea, RoundedCornerShape(24.dp)).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("✨ Tu Resumen", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Jc.OroClaro)
            Text(com.vidayretiroconh.jubimusica.data.CalculoResumen.texto(total) + " de música" + (top?.let { " · tu nº 1: ${it.titulo}" } ?: ""), fontSize = 13.sp, color = Jc.Texto, maxLines = 2)
            Text("Tus canciones, artistas, tu hora, tus rachas y tu historia para compartir.", fontSize = 12.sp, color = Jc.TextoSuave, maxLines = 2)
        }
        Spacer(Modifier.width(10.dp))
        if (top != null) com.vidayretiroconh.jubimusica.ui.components.Portada(top, Modifier.size(64.dp), 14.dp)
    }
}

private fun saludo(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Buenos días"
    in 12..18 -> "Buenas tardes"
    else -> "Buenas noches"
}

@Composable
fun TarjetaProgreso(p: ProgresoImportacion) {
    Column(
        Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Jc.Tarjeta)
            .border(1.dp, Jc.Linea, RoundedCornerShape(18.dp)).padding(16.dp),
    ) {
        Text("${p.fase}… ${minOf(p.hecho + 1, p.total)} de ${p.total}", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Jc.OroClaro)
        if (p.nombre.isNotBlank()) Text(p.nombre, fontSize = 15.sp, color = Jc.TextoSuave, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { if (p.total == 0) 0f else p.hecho.toFloat() / p.total },
            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
            color = Jc.Oro, trackColor = Jc.Tarjeta2,
        )
    }
}

@Composable
private fun Vacio() {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Jc.Tarjeta).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        JubiFlotando(150)
        Text("Tu rocola está vacía", style = MaterialTheme.typography.headlineSmall, color = Jc.Oro)
        Spacer(Modifier.height(10.dp))
        Text(
            "Hay dos formas de agregar música:\n\n" +
                "① Toca «Agregar canciones» y elige tus archivos MP3 o MP4.\n\n" +
                "② Desde otra app (Mis archivos, WhatsApp, Drive) mantén presionada la canción, " +
                "toca «Compartir» y elige «Cocoteando ATM».",
            fontSize = 17.sp, lineHeight = 25.sp, color = Jc.Texto,
        )
    }
}

@Composable
private fun TarjetaAcceso(a: Acceso, onClick: () -> Unit) {
    val f = a.apariencia?.forma ?: 0
    if (com.vidayretiroconh.jubimusica.ui.components.FormasCarpeta.esFigura(f)) {
        TarjetaFigura(com.vidayretiroconh.jubimusica.ui.components.FormasCarpeta.forma(f, CircleShape), a.apariencia, a.emoji, a.nombre, "${a.cuantas}", a.color, Modifier.width(124.dp), null, onClick)
        return
    }
    val forma = com.vidayretiroconh.jubimusica.ui.components.FormasCarpeta.forma(f, RoundedCornerShape(22.dp))
    // con letra grande la tarjeta crece para que el nombre y el número siempre se vean completos
    val escala = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 2f)
    Box(
        Modifier.width(150.dp * (1f + (escala - 1f) * .5f)).height(132.dp * escala).contornoNeon(22.dp, forma = if (f == 0) null else forma).clip(forma)
            .background(Brush.linearGradient(listOf(a.color.copy(alpha = .85f), a.color.copy(alpha = .25f), Jc.Tarjeta)))
            .border(1.dp, if (Jc.Neon.isEmpty()) Color.White.copy(alpha = .12f) else Color.Transparent, forma)
            .clickable(onClick = onClick),
    ) {
        val ap = a.apariencia
        if (ap != null && ap.tienePortada) {
            MediaEncuadrada(ap.portadaUri, ap.videoUri, ap.escala, ap.despX, ap.despY, Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .15f), Color.Black.copy(alpha = .78f)))))
        }
        Column(Modifier.matchParentSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(a.emoji, fontSize = 30.sp)
            Column {
                Text(a.nombre, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 19.sp, color = Color.White, maxLines = 2)
                Text("${a.cuantas}", fontSize = 14.sp, color = Color.White.copy(alpha = .8f))
            }
        }
    }
}

@Composable
fun TarjetaCarpeta(c: Carpeta, onClick: () -> Unit) {
    if (com.vidayretiroconh.jubimusica.ui.components.FormasCarpeta.esFigura(c.forma)) {
        TarjetaFigura(com.vidayretiroconh.jubimusica.ui.components.FormasCarpeta.forma(c.forma, CircleShape), c, c.emoji, c.nombre, plural(c.canciones.size, "canción", "canciones"), Color(c.color), Modifier.fillMaxWidth(), null, onClick)
        return
    }
    val forma = com.vidayretiroconh.jubimusica.ui.components.FormasCarpeta.forma(c.forma, RoundedCornerShape(24.dp))
    Box(
        Modifier.fillMaxWidth().aspectRatio(.92f)
            .contornoNeon(24.dp, forma = if (c.forma == 0) null else forma)
            .clip(forma)
            .background(Brush.linearGradient(listOf(Color(c.color), Color(c.color).copy(alpha = .4f), Jc.Fondo2)))
            .border(1.dp, if (Jc.Neon.isEmpty()) Color.White.copy(alpha = .14f) else Color.Transparent, forma)
            .clickable(onClick = onClick),
    ) {
        if (c.tienePortada) {
            MediaEncuadrada(c.portadaUri, c.videoUri, c.escala, c.despX, c.despY, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .85f)))))
        } else {
            Text(c.emoji, fontSize = 64.sp, modifier = Modifier.align(Alignment.Center).padding(bottom = 30.dp))
        }
        Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
            if (c.tienePortada) Text(c.emoji, fontSize = 22.sp)
            Text(c.nombre, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, lineHeight = 22.sp, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(if (c.canciones.size == 1) "1 canción" else "${c.canciones.size} canciones", fontSize = 14.sp, color = Color.White.copy(alpha = .8f))
        }
    }
}

@Composable
private fun TarjetaNueva(onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().aspectRatio(.92f).clip(RoundedCornerShape(24.dp))
            .drawBehind {
                drawRoundRect(
                    color = Jc.Oro.copy(alpha = .6f), cornerRadius = CornerRadius(24.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))),
                )
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.Add, null, tint = Jc.Oro, modifier = Modifier.size(52.dp))
            Text("Nueva carpeta", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Jc.Oro)
        }
    }
}


/**
 * Lo que Jubi acomoda solo: mezclas para tu vida (por ritmo y energía), tus artistas (de 2 canciones
 * para arriba) y tus géneros. Todo se actualiza con cada canción que agregas.
 */
@Composable
private fun AcomodoInteligente(vm: AppViewModel, e: com.vidayretiroconh.jubimusica.data.EstadoBiblioteca, org: com.vidayretiroconh.jubimusica.data.Organizador.Memoria) {
    val organizando by vm.organizando.collectAsState()
    val artistas = remember(e) {
        e.canciones.flatMap { c -> com.vidayretiroconh.jubimusica.data.Organizador.artistasDe(c).map { it to c } }
            .groupBy { com.vidayretiroconh.jubimusica.data.Organizador.clave(it.first) }
            .filter { it.value.size >= 2 }
            .map { (_, l) -> Triple(l.first().first, l.size, l.first().second) }
            .sortedByDescending { it.second }
    }
    val generos = remember(e, org) {
        e.canciones.groupBy { com.vidayretiroconh.jubimusica.data.Organizador.generoDe(it, org) }
            .map { it.key to it.value.size }.sortedByDescending { it.second }
    }
    val propias = remember(e, org) { org.propias.map { it to vm.cancionesDe(Especial.PROPIA + it.id, e).size } }
    var crearMezcla by remember { mutableStateOf(false) }
    val medidas = org.analisis.size
    Column {
        Titulo("💪 Mezclas para tu vida", if (propias.isEmpty()) "Tú las creas: escoges géneros, ritmo y energía, y se llenan solas con tu música" else "Las que tú creaste · se llenan solas y también agregas o quitas")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 9.dp)) {
            item(key = "crear") {
                TarjetaAuto("➕", "Crear mi mezcla", "Tú pones las reglas: géneros, ritmo y energía", Jc.OroFuerte) { crearMezcla = true }
            }
            items(propias, key = { "p" + it.first.id }) { (mp, n) ->
                TarjetaAuto(mp.emoji, mp.nombre, "${plural(n, "canción", "canciones")} · tu mezcla", Color(mp.color), e.apariencia(Especial.PROPIA + mp.id)) {
                    vm.ir(Pantalla.VerCarpeta(Especial.PROPIA + mp.id))
                }
            }
        }
        if (artistas.isNotEmpty()) {
            Titulo("🎤 Tus artistas", "Una carpeta por artista con 2 canciones o más")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 9.dp)) {
                items(artistas, key = { com.vidayretiroconh.jubimusica.data.Organizador.clave(it.first) }) { (nombre, n, c) ->
                    TarjetaArtista(nombre, n, c, e.apariencia(Especial.ARTISTA + nombre)) { vm.ir(Pantalla.VerCarpeta(Especial.ARTISTA + nombre)) }
                }
            }
        }
        if (generos.any { it.first != null }) {
            Titulo("🎺 Tus géneros", if (organizando) "Acomodando por género…" else "Si alguna está mal, cámbiala con un toque (⋮ → Género)")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 9.dp)) {
                items(generos, key = { it.first?.name ?: "ninguno" }) { (g, n) ->
                    if (g != null) TarjetaAuto(g.emoji, g.nombre, plural(n, "canción", "canciones"), Color(g.color), e.apariencia(Especial.GENERO + g.name)) { vm.ir(Pantalla.VerCarpeta(Especial.GENERO + g.name)) }
                    else TarjetaAuto("❔", "Sin género", "${plural(n, "canción", "canciones")} · ponles uno", Color(0xFF5A5A5A), e.apariencia(Especial.SIN_GENERO)) { vm.ir(Pantalla.VerCarpeta(Especial.SIN_GENERO)) }
                }
            }
        }
    }
    if (crearMezcla) EditorMezclaPropia(vm, null, { crearMezcla = false }) { p ->
        vm.guardarMezclaPropia(p); crearMezcla = false
        vm.ir(Pantalla.VerCarpeta(Especial.PROPIA + p.id))
    }
}

@Composable
private fun Titulo(t: String, sub: String) {
    Column(Modifier.padding(top = 4.dp)) {
        Text(t, fontFamily = com.vidayretiroconh.jubimusica.ui.theme.Caricatura, fontSize = 21.sp, color = Color(0xFFFFE3F3),
            style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = .5f), androidx.compose.ui.geometry.Offset(0f, 3f), 6f)))
        Text(sub, fontSize = 13.sp, lineHeight = 17.sp, color = Jc.Texto.copy(alpha = .75f))
    }
}

@Composable
private fun TarjetaAuto(emoji: String, nombre: String, detalle: String, color: Color, ap: Carpeta? = null, onClick: () -> Unit) {
    val f = ap?.forma ?: 0
    if (com.vidayretiroconh.jubimusica.ui.components.FormasCarpeta.esFigura(f)) {
        TarjetaFigura(com.vidayretiroconh.jubimusica.ui.components.FormasCarpeta.forma(f, CircleShape), ap, emoji, nombre, detalle, color, Modifier.width(130.dp), null, onClick)
        return
    }
    // con letra grande la tarjeta crece en vez de cortar el texto
    val escala = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 2f)
    val forma = com.vidayretiroconh.jubimusica.ui.components.FormasCarpeta.forma(f, RoundedCornerShape(22.dp))
    Box(
        Modifier.width(156.dp * (1f + (escala - 1f) * .5f)).height(146.dp * escala).contornoNeon(22.dp, forma = if (f == 0) null else forma).clip(forma)
            .background(Brush.linearGradient(listOf(color.copy(alpha = .9f), color.copy(alpha = .3f), Jc.Tarjeta)))
            .clickable(onClick = onClick),
    ) {
        if (ap != null && ap.tienePortada) {
            MediaEncuadrada(ap.portadaUri, ap.videoUri, ap.escala, ap.despX, ap.despY, Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .15f), Color.Black.copy(alpha = .78f)))))
        }
        Column(Modifier.matchParentSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(emoji, fontSize = 28.sp)
            Column {
                Text(nombre, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 19.sp, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(detalle, fontSize = 12.sp, lineHeight = 15.sp, color = Color.White.copy(alpha = .85f), maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun TarjetaArtista(nombre: String, n: Int, c: com.vidayretiroconh.jubimusica.data.Cancion, ap: Carpeta?, onClick: () -> Unit) {
    // su foto: la que tú escojas (foto o video) o, si no, la portada de una de sus canciones
    TarjetaFigura(com.vidayretiroconh.jubimusica.ui.components.FormasCarpeta.forma(ap?.forma ?: 0, CircleShape), ap, "🎤", nombre, plural(n, "canción", "canciones"), Jc.Tarjeta2, Modifier.width(120.dp), c, onClick)
}

/** Una carpeta como figura (círculo, corazón, flor, hexágono…) con su nombre abajo. */
@Composable
private fun TarjetaFigura(
    forma: androidx.compose.ui.graphics.Shape, ap: Carpeta?, emoji: String, nombre: String, detalle: String, color: Color,
    modifier: Modifier, cancion: com.vidayretiroconh.jubimusica.data.Cancion?, onClick: () -> Unit,
) {
    Column(modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp).aspectRatio(1f).contornoNeon(54.dp, forma = forma).clip(forma)
                .background(Brush.linearGradient(listOf(color.copy(alpha = .9f), color.copy(alpha = .35f), Jc.Tarjeta))),
            contentAlignment = Alignment.Center,
        ) {
            when {
                ap != null && ap.tienePortada -> MediaEncuadrada(ap.portadaUri, ap.videoUri, ap.escala, ap.despX, ap.despY, Modifier.matchParentSize())
                cancion != null -> com.vidayretiroconh.jubimusica.ui.components.Portada(cancion, Modifier.matchParentSize(), 0.dp)
                else -> Text(emoji, fontSize = 44.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(nombre, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 17.sp, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(detalle, fontSize = 12.sp, lineHeight = 15.sp, color = Jc.TextoSuave, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** «Seguir escuchando»: la canción de la vez pasada, con su portada, y dónde ibas. */
@Composable
fun TarjetaSeguir(u: com.vidayretiroconh.jubimusica.playback.Recuerdo.Ultima, c: com.vidayretiroconh.jubimusica.data.Cancion?, alTocar: () -> Unit, alCerrar: () -> Unit) {
    val forma = RoundedCornerShape(24.dp)
    Row(
        Modifier.padding(top = 16.dp).fillMaxWidth().clip(forma)
            .background(Brush.linearGradient(listOf(Jc.Oro.copy(alpha = .42f), Jc.Tarjeta.copy(alpha = .92f))))
            .border(1.dp, Jc.Oro.copy(alpha = .7f), forma)
            .clickable(onClick = alTocar).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (c != null) com.vidayretiroconh.jubimusica.ui.components.Portada(c, Modifier.size(66.dp))
        else Box(Modifier.size(66.dp).clip(RoundedCornerShape(14.dp)).background(Jc.Tarjeta2), contentAlignment = Alignment.Center) { Text("🎵", fontSize = 28.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("SEGUIR ESCUCHANDO", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Jc.OroClaro, letterSpacing = 1.sp)
            Text(u.titulo, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(
                listOfNotNull(u.artista.takeIf { it.isNotBlank() }, if (u.durMs > 0) "%d:%02d de %d:%02d".format(u.posMs / 60000, u.posMs / 1000 % 60, u.durMs / 60000, u.durMs / 1000 % 60) else null).joinToString(" · "),
                fontSize = 13.sp, color = Jc.TextoSuave, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            if (u.durMs > 0) Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .15f))) {
                Box(Modifier.fillMaxWidth((u.posMs.toFloat() / u.durMs).coerceIn(0f, 1f)).height(4.dp).background(Jc.Oro))
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(52.dp).clip(CircleShape).background(Jc.Oro), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, "Seguir", tint = Color(0xFF1A1026), modifier = Modifier.size(34.dp))
        }
        Box(Modifier.size(36.dp).clip(CircleShape).clickable(onClick = alCerrar), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Close, "Quitar", tint = Jc.TextoSuave, modifier = Modifier.size(20.dp))
        }
    }
}

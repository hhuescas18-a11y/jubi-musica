package com.vidayretiroconh.jubimusica.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.data.Carpeta
import com.vidayretiroconh.jubimusica.data.EstadoLetra
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.Especial
import com.vidayretiroconh.jubimusica.ui.Pantalla
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonOro
import com.vidayretiroconh.jubimusica.ui.components.Pildora
import com.vidayretiroconh.jubimusica.ui.components.Portada
import com.vidayretiroconh.jubimusica.ui.components.tiempo
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import com.vidayretiroconh.jubimusica.ui.components.BarritasRitmo
import com.vidayretiroconh.jubimusica.ui.components.DialogoColor
import com.vidayretiroconh.jubimusica.ui.components.cristal
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.AddToQueue
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.CheckCircle
import com.vidayretiroconh.jubimusica.data.plural
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicVideo
import androidx.compose.material.icons.rounded.Crop
import com.vidayretiroconh.jubimusica.ui.components.MediaEncuadrada
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.toArgb
import java.text.Normalizer

/** Nombre, emoji y color de cualquier carpeta (las automáticas tienen los suyos). */
fun datosCarpeta(id: String, carpeta: Carpeta?, a: com.vidayretiroconh.jubimusica.data.Ajustes, propias: List<com.vidayretiroconh.jubimusica.data.MezclaPropia> = emptyList()): Triple<String, String, Color> {
    // carpetas que Jubi arma sola
    val gen = if (id.startsWith(Especial.GENERO)) runCatching { com.vidayretiroconh.jubimusica.data.Genero.valueOf(id.removePrefix(Especial.GENERO)) }.getOrNull() else null
    val mez = if (id.startsWith(Especial.MEZCLA)) runCatching { com.vidayretiroconh.jubimusica.data.Mezcla.valueOf(id.removePrefix(Especial.MEZCLA)) }.getOrNull() else null
    val propio = a.coloresEspeciales[id]?.let { Color(it) }
    when {
        id == Especial.ACOMODAR -> return Triple("Por acomodar", "📥", propio ?: Color(0xFF00838F))
        id == Especial.SIN_GENERO -> return Triple("Sin género", "❔", propio ?: Color(0xFF5A5A5A))
        id.startsWith(Especial.ARTISTA) -> return Triple(id.removePrefix(Especial.ARTISTA), "🎤", propio ?: Color(0xFF6B3A8C))
        gen != null -> return Triple(gen.nombre, gen.emoji, propio ?: Color(gen.color))
        mez != null -> return Triple(mez.nombre, mez.emoji, propio ?: Color(mez.color))
        id.startsWith(Especial.PROPIA) -> {
            val p = propias.firstOrNull { it.id == id.removePrefix(Especial.PROPIA) }
            return Triple(p?.nombre ?: "Mi mezcla", p?.emoji ?: "🎧", propio ?: Color(p?.color ?: 0xFF7A1FA2))
        }
    }
    val titulo = when (id) {
        Especial.TODAS -> "Todas mis canciones"
        Especial.FAVORITAS -> "Favoritas"
        Especial.MAS -> "Las que más escucho"
        Especial.RECIENTES -> "Recién agregadas"
        Especial.VIDEOS -> "Videos"
        Especial.KARAOKE -> "Karaoke"
        else -> carpeta?.nombre ?: "Carpeta"
    }
    val emoji = when (id) {
        Especial.TODAS -> "🎶"; Especial.FAVORITAS -> "❤️"; Especial.MAS -> "🔥"
        Especial.RECIENTES -> "✨"; Especial.VIDEOS -> "🎬"; Especial.KARAOKE -> "🍻"; else -> carpeta?.emoji ?: "🎵"
    }
    val color = carpeta?.color?.let { Color(it) } ?: a.coloresEspeciales[id]?.let { Color(it) } ?: when (id) {
        Especial.FAVORITAS -> Color(0xFFC2185B); Especial.MAS -> Color(0xFFB5532E)
        Especial.RECIENTES -> Jc.Azul; Especial.VIDEOS -> Color(0xFF5B3A8C); Especial.KARAOKE -> Color(0xFFD98A0B); else -> Jc.OroFuerte
    }
    return Triple(titulo, emoji, color)
}

private fun sinAcentos(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("""\p{M}"""), "")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaCarpeta(vm: AppViewModel, id: String, espacioAbajo: Int) {
    val e by vm.biblioteca.collectAsState()
    val repro by vm.repro.collectAsState()
    val carpeta = e.carpetas.firstOrNull { it.id == id }
    val esEspecial = id.startsWith("@")
    val ajustes by vm.ajustes.collectAsState()
    val apariencia = e.apariencia(id)
    var colorEspecial by remember { mutableStateOf(false) }
    var hojaPortada by remember { mutableStateOf(false) }
    var busqueda by remember { mutableStateOf("") }
    val org by vm.organizacion.collectAsState()
    val (titulo, emoji, color) = datosCarpeta(id, carpeta, ajustes, org.propias)
    val ordenActual = vm.ordenDe(id, ajustes)
    val listosKaraoke by vm.karaokeListos.collectAsState()
    val esKaraoke = id == Especial.KARAOKE
    val todas = remember(id, e, org, ordenActual, if (esKaraoke) listosKaraoke else null) { vm.cancionesDe(id, e) }
    // en «Karaoke» todo suena directo sin la voz, para cantar
    val tocarAqui: (List<Cancion>, Int, Boolean) -> Unit = { l, i, az -> if (esKaraoke) vm.cantar(l, i, az) else vm.tocar(l, i, az) }
    var hojaOrden by remember { mutableStateOf(false) }
    val automatica = id == Especial.ACOMODAR || id == Especial.SIN_GENERO || esKaraoke || Especial.ajustable(id)
    val ajustable = Especial.ajustable(id)
    val fijas = org.fijas[id].orEmpty().toSet()
    val quitadas = remember(id, e, org) { org.fuera[id].orEmpty().let { f -> e.canciones.filter { it.id in f } } }
    val miMezcla = if (id.startsWith(Especial.PROPIA)) org.propias.firstOrNull { it.id == id.removePrefix(Especial.PROPIA) } else null
    var editarMezcla by remember { mutableStateOf(false) }
    var borrarMezcla by remember { mutableStateOf(false) }
    var verQuitadas by remember { mutableStateOf(false) }
    var deshacer by remember { mutableStateOf(false) }
    var generoDe by remember { mutableStateOf<Cancion?>(null) }
    val lista = if (busqueda.isBlank()) todas else todas.filter {
        sinAcentos(it.titulo + " " + it.artista).contains(sinAcentos(busqueda.trim()))
    }

    var menuDe by remember { mutableStateOf<Cancion?>(null) }
    var elegirCarpetaPara by remember { mutableStateOf<List<String>?>(null) }
    var crearCon by remember { mutableStateOf<List<String>?>(null) }
    var editar by remember { mutableStateOf(false) }
    var borrarCarpeta by remember { mutableStateOf(false) }
    var borrarCancion by remember { mutableStateOf<Cancion?>(null) }
    var datosDe by remember { mutableStateOf<Cancion?>(null) }
    var deBiblioteca by remember { mutableStateOf(false) }
    var lugarCarpeta by remember { mutableStateOf(false) }

    val agregarArchivos = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        vm.agregar(uris, aCarpeta = id)
    }
    val elegirFoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.ir(Pantalla.EditarPortada(id, uri.toString(), esVideo = false))
    }
    val elegirVideo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.ir(Pantalla.EditarPortada(id, uri.toString(), esVideo = true))
    }
    var deMisVideos by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().background(Jc.Fondo),
        contentPadding = PaddingValues(bottom = (espacioAbajo + 24).dp),
    ) {
        item {
            // ── Encabezado con color o foto de la carpeta ──
            Box(Modifier.fillMaxWidth().heightIn(min = 250.dp)) {
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(color, color.copy(alpha = .35f), Jc.Fondo))))
                if (apariencia != null && apariencia.tienePortada) {
                    MediaEncuadrada(apariencia.portadaUri, apariencia.videoUri, apariencia.escala, apariencia.despX, apariencia.despY, Modifier.matchParentSize())
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .25f), Color.Transparent, Jc.Fondo))))
                }
                Column(Modifier.statusBarsPadding().padding(horizontal = 18.dp).padding(top = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { vm.regresar() }, modifier = Modifier.size(58.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .3f))) {
                            Icon(Icons.Rounded.ArrowBack, "Regresar", tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { hojaPortada = true }, modifier = Modifier.size(58.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .3f))) {
                            Icon(Icons.Rounded.Wallpaper, "Portada de la carpeta: foto o video", tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        if (esEspecial) {
                            IconButton(onClick = { colorEspecial = true }, modifier = Modifier.size(58.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .3f))) {
                                Icon(Icons.Rounded.Palette, "Color de la carpeta", tint = Color.White, modifier = Modifier.size(26.dp))
                            }
                        }
                        if (!esEspecial && carpeta != null) {
                            IconButton(onClick = { editar = true }, modifier = Modifier.size(58.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .3f))) {
                                Icon(Icons.Rounded.Edit, "Editar carpeta", tint = Color.White, modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(emoji, fontSize = 50.sp)
                    Text(titulo, style = MaterialTheme.typography.displaySmall, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val dur = todas.sumOf { it.duracionMs }
                    Text(
                        "${if (todas.size == 1) "1 canción" else "${todas.size} canciones"}${if (dur > 0) " · " + duracionLarga(dur) else ""}",
                        fontSize = 16.sp, color = Color.White.copy(alpha = .85f),
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BotonOro(if (esKaraoke) "¡A cantar!" else "Reproducir", if (esKaraoke) Icons.Rounded.Mic else Icons.Rounded.PlayArrow, Modifier.weight(1f), habilitado = lista.isNotEmpty()) { tocarAqui(lista, 0, false) }
                        BotonBorde("Al azar", Icons.Rounded.Shuffle, Modifier.weight(1f)) {
                            if (lista.isNotEmpty()) tocarAqui(lista, lista.indices.random(), true)
                        }
                    }
                    if (vm.sePuedeOrdenar(id) && todas.size > 1) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .32f))
                                .clickable { hojaOrden = true }.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Sort, null, tint = Jc.Oro, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Orden: " + com.vidayretiroconh.jubimusica.data.nombreOrden(ordenActual), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        }
                    }
                    if (automatica) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            when {
                                id == Especial.ACOMODAR -> "Aquí llega todo lo nuevo. Se va vaciando sola cuando acomodas cada canción en una carpeta tuya."
                                id == Especial.SIN_GENERO -> "No supe su género. Toca ⋮ en una canción → Género, y se lo pongo a todas las de ese artista."
                                esKaraoke -> "Se llena sola con cada canción que conviertes en karaoke. Aquí suenan directo sin la voz para que cantes tú; en el reproductor (🎤) le regresas la voz cuando quieras."
                                id.startsWith(Especial.MEZCLA) -> "Jubi la arma sola escuchando el ritmo y la energía de tu música. Tú también mandas: agrega o quita canciones y Jubi respeta tus cambios."
                                miMezcla != null -> "Tu mezcla con tus reglas: " + reglasTexto(miMezcla) + ". Se arma sola, y aun así puedes agregar o quitar a mano."
                                else -> "Jubi la arma sola y se actualiza con cada canción nueva. Tú también mandas: agrega o quita canciones a mano."
                            },
                            fontSize = 13.sp, lineHeight = 18.sp, color = Color.White.copy(alpha = .85f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        if (!esEspecial && carpeta != null) item {
            // Acciones compactas en una sola fila (se desliza si no caben)
            androidx.compose.foundation.lazy.LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 6.dp),
            ) {
                item { AccionChip(Icons.Rounded.PlaylistAdd, "Agregar canciones") { deBiblioteca = true } }
                item { AccionChip(Icons.Rounded.LibraryAdd, "Archivos") { agregarArchivos.launch(arrayOf("audio/*", "video/*")) } }
                item { AccionChip(Icons.Rounded.Wallpaper, "Portada") { hojaPortada = true } }
                item { AccionChip(Icons.Rounded.SwapVert, "Su lugar en Mis carpetas") { lugarCarpeta = true } }
            }
        }

        if (ajustable) item {
            androidx.compose.foundation.lazy.LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 10.dp, bottom = 6.dp),
            ) {
                item { AccionChip(Icons.Rounded.PlaylistAdd, "Agregar canciones") { deBiblioteca = true } }
                if (miMezcla != null) item { AccionChip(Icons.Rounded.Tune, "Cambiar reglas") { editarMezcla = true } }
                if (quitadas.isNotEmpty()) item { AccionChip(Icons.Rounded.RemoveCircleOutline, "Quitadas (${quitadas.size})") { verQuitadas = true } }
                if (fijas.isNotEmpty() || quitadas.isNotEmpty()) item { AccionChip(Icons.Rounded.Restore, "Como la arma Jubi") { deshacer = true } }
                item { AccionChip(Icons.Rounded.Wallpaper, "Portada") { hojaPortada = true } }
                if (miMezcla != null) item { AccionChip(Icons.Rounded.Delete, "Borrar mezcla") { borrarMezcla = true } }
            }
        }

        if (todas.size > 8 || busqueda.isNotEmpty()) item {
            OutlinedTextField(
                value = busqueda, onValueChange = { busqueda = it }, singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Jc.Oro, modifier = Modifier.size(28.dp)) },
                placeholder = { Text("Buscar canción o artista", fontSize = 18.sp) },
                textStyle = TextStyle(fontSize = 19.sp, color = Jc.Texto),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Jc.Oro, unfocusedBorderColor = Jc.Linea, cursorColor = Jc.Oro),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }

        if (todas.isEmpty()) item {
            Text(
                when (id) {
                    Especial.FAVORITAS -> "Aún no tienes favoritas. Toca el corazón ♡ de una canción para guardarla aquí."
                    Especial.MAS -> "Aquí aparecerán las canciones que más escuches."
                    Especial.KARAOKE -> "Todavía no conviertes ninguna canción en karaoke. Abre una canción, toca 🎤 y luego «Preparar el karaoke»: en cuanto quede lista aparece aquí solita. 🍻"
                    else -> if (ajustable) "Todavía no hay canciones que cumplan. Toca «Agregar canciones» para ponerlas tú, o espera a que Jubi termine de escuchar tu música." else "Esta carpeta está vacía. Agrega canciones con los botones de arriba."
                },
                fontSize = 18.sp, lineHeight = 26.sp, color = Jc.TextoSuave, modifier = Modifier.padding(24.dp),
            )
        }

        itemsIndexed(lista, key = { _, c -> c.id }) { i, c ->
            if (ajustable && c.id in fijas && (i == 0 || lista[i - 1].id !in fijas)) {
                Text("📌 Las que agregaste tú", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(start = 22.dp, top = 6.dp))
            }
            if (ajustable && fijas.isNotEmpty() && c.id !in fijas && i > 0 && lista[i - 1].id in fijas) {
                Text("✨ Las que escogió Jubi", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(start = 22.dp, top = 10.dp))
            }
            FilaCancion(
                c = c, sonando = repro.cancion?.id == c.id, numero = i + 1,
                ranking = id == Especial.MAS, reproduciendo = repro.sonando,
                onClick = { tocarAqui(lista, i, false) },
                onCorazon = { vm.favorita(c.id) },
                onMenu = { menuDe = c },
            )
        }
    }

    // ── Ordenar las canciones (aquí, en todas o en las que escojas) ──
    if (hojaOrden) {
        val especiales = listOf(Especial.TODAS, Especial.FAVORITAS, Especial.KARAOKE, Especial.VIDEOS)
        val todasLasCarpetas = e.carpetas.sortedBy { it.orden }.map { c -> CarpetaParaOrdenar(c.id, c.nombre, c.emoji, vm.ordenDe(c.id, ajustes)) } +
            especiales.map { sid -> val (t, em, _) = datosCarpeta(sid, null, ajustes, org.propias); CarpetaParaOrdenar(sid, t, em, vm.ordenDe(sid, ajustes)) }
        val actualPrimero = todasLasCarpetas.sortedBy { if (it.id == id) 0 else 1 }.let { l -> if (l.any { it.id == id }) l else listOf(CarpetaParaOrdenar(id, titulo, emoji, ordenActual)) + l }
        HojaOrdenar(
            titulo = titulo, idActual = id, actual = ordenActual,
            textoManual = if (esEspecial) "Como la arma Jubi" else "Tu propio orden (⋮ → Subir o Bajar en la lista)",
            carpetas = actualPrimero,
            alCerrar = { hojaOrden = false },
            alListo = { o, donde -> vm.cambiarOrden(o, donde) },
        )
    }

    // ── Portada: foto, video, un momento de mis videos, acomodar o quitar ──
    if (hojaPortada) {
        val estadoHoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { hojaPortada = false }, sheetState = estadoHoja, containerColor = Jc.Fondo2) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 18.dp)) {
                Text("Portada de «$titulo»", fontFamily = Titulos, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
                Text("Una foto o un video de hasta 10 segundos que da vida a la carpeta. Después la acomodas a tu gusto.", fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave)
                Spacer(Modifier.height(12.dp))
                // la forma con la que se ve en el inicio
                Text("Forma en el inicio", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Jc.Oro)
                val formaActual = apariencia?.forma ?: 0
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    com.vidayretiroconh.jubimusica.ui.components.FormasCarpeta.nombres.forEachIndexed { i, n ->
                        val defecto = if (id.startsWith(Especial.ARTISTA)) androidx.compose.foundation.shape.CircleShape else RoundedCornerShape(18.dp)
                        val f = com.vidayretiroconh.jubimusica.ui.components.FormasCarpeta.forma(i, defecto)
                        val elegida = formaActual == i
                        Column(Modifier.width(66.dp).clickable { vm.formaCarpeta(id, i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(58.dp).clip(f).background(Brush.linearGradient(listOf(color, color.copy(alpha = .4f))))
                                    .border(if (elegida) 3.dp else 1.dp, if (elegida) Jc.Oro else Color.White.copy(alpha = .25f), f),
                            ) {
                                if (apariencia != null && apariencia.tienePortada) MediaEncuadrada(apariencia.portadaUri, null, apariencia.escala, apariencia.despX, apariencia.despY, Modifier.matchParentSize())
                            }
                            Text(n, fontSize = 11.sp, lineHeight = 13.sp, color = if (elegida) Jc.Oro else Jc.TextoSuave, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                OpcionMenu(Icons.Rounded.Image, "Foto de tu galería") {
                    hojaPortada = false; elegirFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                OpcionMenu(Icons.Rounded.Movie, "Video de tu galería (hasta 10 s)") {
                    hojaPortada = false; elegirVideo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                }
                if (e.canciones.any { it.esVideo }) OpcionMenu(Icons.Rounded.MusicVideo, "Un momento de tus videos musicales") { hojaPortada = false; deMisVideos = true }
                if (apariencia != null && apariencia.tienePortada) {
                    OpcionMenu(Icons.Rounded.Crop, "Acomodar la portada actual") {
                        hojaPortada = false
                        val v = apariencia.videoUri
                        vm.ir(Pantalla.EditarPortada(id, v ?: apariencia.portadaUri ?: "", esVideo = v != null))
                    }
                    OpcionMenu(Icons.Rounded.HideImage, "Quitar la portada") { hojaPortada = false; vm.quitarPortada(id) }
                }
            }
        }
    }
    if (deMisVideos) {
        val estadoHoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { deMisVideos = false }, sheetState = estadoHoja, containerColor = Jc.Fondo2) {
            Text("Elige un video", fontFamily = Titulos, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, modifier = Modifier.padding(horizontal = 18.dp))
            LazyColumn(Modifier.navigationBarsPadding().padding(bottom = 12.dp)) {
                items(e.canciones.filter { it.esVideo }, key = { it.id }) { c ->
                    Row(
                        Modifier.fillMaxWidth().clickable { deMisVideos = false; vm.ir(Pantalla.EditarPortada(id, c.mediaUri, esVideo = true)) }
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Portada(c, Modifier.size(52.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.titulo, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(c.artista, fontSize = 13.sp, color = Jc.Oro, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    // ── Menú de una canción (grande, desde abajo) ──
    menuDe?.let { c ->
        val estado = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { menuDe = null }, sheetState = estado, containerColor = Jc.Fondo2) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Portada(c, Modifier.size(64.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(c.titulo, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, maxLines = 2)
                        if (c.artista.isNotBlank()) Text(c.artista, fontSize = 16.sp, color = Jc.TextoSuave)
                    }
                }
                Spacer(Modifier.height(12.dp))
                fun cerrar() { menuDe = null }
                OpcionMenu(Icons.Rounded.QueuePlayNext, "Reproducir a continuación") { vm.reproducirDespues(c); cerrar() }
                OpcionMenu(Icons.Rounded.AddToQueue, "Agregar a la cola") { vm.agregarACola(c); cerrar() }
                OpcionMenu(Icons.Rounded.PlaylistAdd, "Agregar a una carpeta") { elegirCarpetaPara = listOf(c.id); cerrar() }
                if (!esEspecial && carpeta != null) {
                    OpcionMenu(Icons.Rounded.ArrowUpward, "Subir en la lista") { vm.moverEnCarpeta(carpeta.id, c.id, -1) }
                    OpcionMenu(Icons.Rounded.ArrowDownward, "Bajar en la lista") { vm.moverEnCarpeta(carpeta.id, c.id, 1) }
                    OpcionMenu(Icons.Rounded.RemoveCircleOutline, "Quitar de esta carpeta") { vm.quitarDeCarpeta(carpeta.id, c.id); cerrar() }
                }
                if (ajustable) {
                    if (c.id in fijas) {
                        Text("📌 La agregaste tú a mano", fontSize = 13.sp, color = Jc.Oro, modifier = Modifier.padding(start = 6.dp, bottom = 4.dp))
                        OpcionMenu(Icons.Rounded.ArrowUpward, "Subir entre mis agregadas") { vm.moverFija(id, c.id, -1) }
                        OpcionMenu(Icons.Rounded.ArrowDownward, "Bajar entre mis agregadas") { vm.moverFija(id, c.id, 1) }
                    }
                    OpcionMenu(Icons.Rounded.RemoveCircleOutline, if (id.startsWith(Especial.ARTISTA) || id.startsWith(Especial.GENERO)) "Quitar de esta carpeta" else "Quitar de esta mezcla") { vm.quitarDeAutomatica(id, c.id); cerrar() }
                }
                if (id == Especial.ACOMODAR) {
                    OpcionMenu(Icons.Rounded.CheckCircle, "Ya está acomodada (sacarla de aquí)") { vm.quitarDeAutomatica(id, c.id); cerrar() }
                }
                OpcionMenu(if (c.favorita) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (c.favorita) "Quitar de favoritas" else "Agregar a favoritas") { vm.favorita(c.id); cerrar() }
                OpcionMenu(Icons.Rounded.Search, "Buscar la letra en internet") { vm.buscarLetra(c.id); cerrar() }
                OpcionMenu(Icons.Rounded.TouchApp, "Sincronizar letra: «Toca al ritmo»") { vm.ir(Pantalla.Sincronizar(c.id)); cerrar() }
                OpcionMenu(Icons.Rounded.Edit, "Corregir nombre y artista") { datosDe = c; cerrar() }
                val gActual = com.vidayretiroconh.jubimusica.data.Organizador.generoDe(c, org)
                OpcionMenu(Icons.Rounded.Category, "Género: " + (gActual?.let { "${it.emoji} ${it.nombre}" } ?: "sin género") + " · cambiar") { generoDe = c; cerrar() }
                OpcionMenu(Icons.Rounded.Delete, "Borrar de mi app", Jc.Rojo) { borrarCancion = c; cerrar() }
            }
        }
    }

    generoDe?.let { c ->
        DialogoGenero(c, com.vidayretiroconh.jubimusica.data.Organizador.generoDe(c, org), { generoDe = null }) { g, todo -> vm.ponerGenero(c, g, todo); generoDe = null }
    }
    elegirCarpetaPara?.let { ids ->
        DialogoElegirCarpeta(
            carpetas = e.carpetas, alCerrar = { elegirCarpetaPara = null },
            alElegir = { vm.agregarACarpeta(it, ids) },
            alCrearNueva = { crearCon = ids; elegirCarpetaPara = null },
        )
    }
    crearCon?.let { ids ->
        DialogoCarpeta(null, { crearCon = null }) { n, col, em -> vm.crearCarpeta(n, col, em, ids) }
    }
    if (colorEspecial) DialogoColor("Color de «$titulo»", ajustes.coloresEspeciales[id] ?: (color.toArgb().toLong() and 0xFFFFFFFF), ajustes.coloresRecientes, { colorEspecial = false }) { c ->
        vm.colorEspecial(id, c); vm.recordarColor(c)
    }
    if (editar && carpeta != null) {
        DialogoCarpeta(carpeta, { editar = false }, alBorrar = { editar = false; borrarCarpeta = true }) { n, col, em ->
            vm.editarCarpeta(carpeta.id, n, col, em)
        }
    }
    if (borrarCarpeta && carpeta != null) DialogoBorrarCarpeta(vm, carpeta) { borrarCarpeta = false }
    borrarCancion?.let { c ->
        DialogoConfirmar(
            "¿Borrar «${c.titulo}»?",
            "Se borra de tu app y de tu celular (con su letra). Si la quieres de nuevo, tendrás que volver a agregarla.",
            "Borrar", { borrarCancion = null },
        ) { vm.borrarCancion(c.id) }
    }
    datosDe?.let { c -> DialogoDatos(c.titulo, c.artista, { datosDe = null }) { t, a -> vm.editarDatos(c.id, t, a) } }
    if (deBiblioteca && ajustable) {
        HojaAgregarCanciones(vm, id, titulo, todas.map { it.id }.toSet(), permiteMover = false, alCerrar = { deBiblioteca = false }) { ids, _, _ ->
            vm.agregarAAutomatica(id, ids)
        }
    }
    if (verQuitadas) {
        val estadoHoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { verQuitadas = false }, sheetState = estadoHoja, containerColor = Jc.Fondo2) {
            Text("Las que quitaste", fontFamily = Titulos, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, modifier = Modifier.padding(horizontal = 18.dp))
            Text("No vuelven a entrar aunque Jubi las escogería. Regrésalas cuando quieras.", fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave, modifier = Modifier.padding(horizontal = 18.dp))
            LazyColumn(Modifier.navigationBarsPadding().padding(bottom = 12.dp)) {
                items(quitadas, key = { it.id }) { c ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Portada(c, Modifier.size(52.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.titulo, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(c.artista, fontSize = 13.sp, color = Jc.Oro, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { vm.regresarAAutomatica(id, c.id); if (quitadas.size <= 1) verQuitadas = false }) {
                            Text("Regresarla", color = Jc.Oro, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
    }
    if (deshacer) {
        DialogoConfirmar(
            "¿Dejarla como la arma Jubi?",
            "Se borran tus ${plural(fijas.size, "agregada", "agregadas")} y tus ${plural(quitadas.size, "quitada", "quitadas")} de aquí. Tus canciones no se borran.",
            "Sí, dejarla así", { deshacer = false },
        ) { vm.deshacerCambiosAutomatica(id) }
    }
    if (editarMezcla && miMezcla != null) {
        EditorMezclaPropia(vm, miMezcla, { editarMezcla = false }) { vm.guardarMezclaPropia(it); editarMezcla = false }
    }
    if (borrarMezcla && miMezcla != null) {
        DialogoConfirmar(
            "¿Borrar la mezcla «${miMezcla.nombre}»?",
            "Solo se borra la mezcla y sus reglas. Tus canciones NO se borran.",
            "Borrar mezcla", { borrarMezcla = false },
        ) { vm.borrarMezclaPropia(miMezcla.id) }
    }
    if (deBiblioteca && carpeta != null) {
        HojaAgregarCanciones(vm, carpeta.id, carpeta.nombre, carpeta.canciones.toSet(), permiteMover = true, alCerrar = { deBiblioteca = false }) { ids, mover, origenes ->
            vm.traerACarpeta(carpeta, ids, mover, origenes)
        }
    }
    if (lugarCarpeta && carpeta != null) DialogoLugarCarpeta(vm, carpeta.id) { lugarCarpeta = false }
}


private fun duracionLarga(ms: Long): String {
    val min = ms / 60_000
    return if (min < 60) "$min min" else "${min / 60} h ${min % 60} min"
}

@Composable
fun FilaCancion(
    c: Cancion, sonando: Boolean, numero: Int, onClick: () -> Unit, onCorazon: () -> Unit, onMenu: () -> Unit,
    ranking: Boolean = false, reproduciendo: Boolean = false,
) {
    val forma = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp)
            .then(if (sonando) Modifier.cristal(forma, activo = true) else Modifier.clip(forma))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (ranking) {
            Text(
                "$numero", fontFamily = Titulos, fontSize = if (numero <= 3) 26.sp else 19.sp, fontWeight = FontWeight.Bold,
                color = if (numero <= 3) Jc.Oro else Jc.TextoSuave, textAlign = TextAlign.Center, modifier = Modifier.width(38.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Box(contentAlignment = Alignment.Center) {
            Portada(c, Modifier.size(58.dp), 14.dp)
            if (sonando) {
                Box(Modifier.size(58.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = .5f)))
                BarritasRitmo(reproduciendo, Modifier.size(22.dp, 20.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                c.titulo, fontFamily = Titulos, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = if (sonando) Jc.OroClaro else Jc.Texto,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (c.artista.isNotBlank()) Text(c.artista, fontSize = 13.sp, color = Jc.TextoSuave, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (ranking) {
                Text(
                    tiempoLargo(c.msEscuchado) + " · " + (if (c.vecesEscuchada == 1) "1 vez" else "${c.vecesEscuchada} veces"),
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Jc.Oro,
                )
            } else Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 3.dp)) {
                if (c.estadoLetra == EstadoLetra.SINCRONIZADA) Pildora("Letra")
                if (c.estadoLetra == EstadoLetra.SIMPLE) Pildora("Letra sin tiempos", Jc.TextoSuave)
                if (c.esVideo) Pildora("Video", Color(0xFFB39DDB))
                if (c.duracionMs > 0) Text(tiempo(c.duracionMs), fontSize = 12.sp, color = Jc.TextoSuave)
            }
        }
        IconButton(onClick = onCorazon, modifier = Modifier.size(44.dp)) {
            Icon(
                if (c.favorita) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (c.favorita) "Quitar de favoritas" else "Agregar a favoritas",
                tint = if (c.favorita) Color(0xFFFF6F91) else Jc.TextoSuave, modifier = Modifier.size(24.dp),
            )
        }
        IconButton(onClick = onMenu, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Rounded.MoreVert, "Más opciones", tint = Jc.Texto, modifier = Modifier.size(24.dp))
        }
    }
}

/** 2 h 13 min 05 s · tiempo real escuchado. */
fun tiempoLargo(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600; val m = (s % 3600) / 60; val ss = s % 60
    return when {
        h > 0 -> "%d h %02d min %02d s".format(h, m, ss)
        m > 0 -> "%d min %02d s".format(m, ss)
        else -> "$ss s"
    }
}

@Composable
private fun AccionChip(icono: ImageVector, texto: String, onClick: () -> Unit) {
    val vibrar = com.vidayretiroconh.jubimusica.ui.components.LocalVibrar.current
    Row(
        Modifier.cristal(RoundedCornerShape(50)).clickable { vibrar(com.vidayretiroconh.jubimusica.ui.components.Toque.CLIC); onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icono, null, tint = Jc.Oro, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(texto, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
    }
}

@Composable
fun OpcionMenu(icono: ImageVector, texto: String, color: Color = Jc.Texto, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icono, null, tint = if (color == Jc.Texto) Jc.Oro else color, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(16.dp))
        Text(texto, fontSize = 19.sp, color = color, fontWeight = FontWeight.SemiBold)
    }
}

/** Elegir varias canciones que ya están en la app para meterlas a una carpeta. */
@Composable
fun DialogoElegirCanciones(todas: List<Cancion>, alCerrar: () -> Unit, alListo: (List<String>) -> Unit) {
    val elegidas = remember { mutableStateListOf<String>() }
    var filtro by remember { mutableStateOf("") }
    val lista = if (filtro.isBlank()) todas else todas.filter { sinAcentos(it.titulo + " " + it.artista).contains(sinAcentos(filtro)) }
    AlertDialog(
        onDismissRequest = alCerrar,
        containerColor = Jc.Fondo2,
        title = { Text("Elige canciones", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Jc.Oro) },
        text = {
            Column {
                CampoTexto(filtro, { filtro = it }, "Buscar")
                Spacer(Modifier.height(8.dp))
                if (todas.isEmpty()) Text("Todas tus canciones ya están en esta carpeta.", fontSize = 17.sp, color = Jc.TextoSuave)
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(lista, key = { it.id }) { c ->
                        val marcada = c.id in elegidas
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .clickable { if (marcada) elegidas.remove(c.id) else elegidas.add(c.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(marcada, { if (it) elegidas.add(c.id) else elegidas.remove(c.id) }, colors = CheckboxDefaults.colors(checkedColor = Jc.Oro, checkmarkColor = Jc.sobre(Jc.Oro)))
                            Portada(c, Modifier.size(46.dp), 10.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.titulo, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (c.artista.isNotBlank()) Text(c.artista, fontSize = 14.sp, color = Jc.TextoSuave, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { alListo(elegidas.toList()); alCerrar() }, enabled = elegidas.isNotEmpty()) {
                Text("Agregar (${elegidas.size})", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = if (elegidas.isEmpty()) Jc.TextoSuave else Jc.Oro)
            }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar", fontSize = 18.sp, color = Jc.TextoSuave) } },
    )
}


/** Elegir el género de una canción (y si se aplica a todas las de su artista). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun DialogoGenero(c: Cancion, actual: com.vidayretiroconh.jubimusica.data.Genero?, alCerrar: () -> Unit, alElegir: (com.vidayretiroconh.jubimusica.data.Genero?, Boolean) -> Unit) {
    var todo by remember { mutableStateOf(true) }
    val artista = com.vidayretiroconh.jubimusica.data.Organizador.artistasDe(c).firstOrNull()
    AlertDialog(
        onDismissRequest = alCerrar,
        containerColor = Jc.Fondo2,
        title = { Text("Género de «${c.titulo}»", fontSize = 20.sp, color = Jc.Texto) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.vidayretiroconh.jubimusica.data.Genero.entries.forEach { g ->
                        val elegido = g == actual
                        Box(
                            Modifier.clip(RoundedCornerShape(14.dp))
                                .background(if (elegido) Color(g.color) else Jc.Cristal)
                                .border(1.dp, if (elegido) Color.White else Jc.BordeCristal, RoundedCornerShape(14.dp))
                                .clickable { alElegir(g, todo && artista != null) }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) { Text("${g.emoji} ${g.nombre}", fontSize = 15.sp, color = Jc.Texto) }
                    }
                }
                if (artista != null) Row(Modifier.padding(top = 14.dp).clickable { todo = !todo }, verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(todo, { todo = it }, colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = Jc.Oro))
                    Text("Ponérselo a todas las de $artista", fontSize = 15.sp, color = Jc.Texto)
                }
            }
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text("Cerrar", color = Jc.Oro, fontSize = 16.sp) } },
        dismissButton = { if (actual != null) TextButton(onClick = { alElegir(null, false) }) { Text("Quitar el que puse", color = Jc.TextoSuave, fontSize = 14.sp) } },
    )
}

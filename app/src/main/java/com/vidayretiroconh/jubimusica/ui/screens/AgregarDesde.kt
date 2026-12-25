package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.data.Organizador
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.Especial
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import com.vidayretiroconh.jubimusica.ui.components.Portada
import com.vidayretiroconh.jubimusica.data.plural

private fun sinAcentos(s: String) = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("""\p{M}"""), "")

/** Cómo se acomodan las listas del selector. */
enum class OrdenSelector(val texto: String) { AZ("A → Z"), ZA("Z → A"), RECIENTE("Más reciente"), ANTIGUA("Más antigua") }

/** Una carpeta de donde se pueden traer canciones (tuya o de las que Jubi arma sola). */
data class Origen(val id: String, val nombre: String, val emoji: String, val canciones: List<Cancion>, val tuya: Boolean) {
    val reciente: Long get() = canciones.maxOfOrNull { it.agregadaEn } ?: 0L
}

/**
 * Agregar canciones a una carpeta desde CUALQUIER carpeta:
 * 1) ¿Copiar o mover?  2) ¿Por carpeta o por canción?  3) Elegir (ordenadas A-Z, Z-A, más reciente, más antigua).
 * Copiar nunca duplica el archivo: la canción solo aparece también aquí. Mover la saca de tus otras carpetas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaAgregarCanciones(
    vm: AppViewModel,
    destinoId: String,
    destinoNombre: String,
    yaEstan: Set<String>,
    permiteMover: Boolean,
    alCerrar: () -> Unit,
    alListo: (ids: List<String>, mover: Boolean, origenes: Set<String>) -> Unit,
) {
    val e by vm.biblioteca.collectAsState()
    val org by vm.organizacion.collectAsState()
    var paso by remember { mutableStateOf(if (permiteMover) 0 else 1) }
    var mover by remember { mutableStateOf(false) }
    var porCarpeta by remember { mutableStateOf(true) }
    var orden by remember { mutableStateOf(OrdenSelector.AZ) }
    var filtro by remember { mutableStateOf("") }
    val carpetasElegidas = remember { mutableStateListOf<String>() }
    val cancionesElegidas = remember { mutableStateListOf<String>() }
    val estado = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val listosKaraoke by vm.karaokeListos.collectAsState()
    val origenes = remember(e, org, listosKaraoke) {
        val tuyas = e.carpetas.filter { it.id != destinoId }.map { c -> Origen(c.id, c.nombre, c.emoji, e.canciones.filter { it.id in c.canciones }, true) }
        val generos = e.canciones.groupBy { Organizador.generoDe(it, org) }.filterKeys { it != null }
            .map { (g, l) -> Origen(Especial.GENERO + g!!.name, g.nombre, g.emoji, l, false) }.filter { it.id != destinoId }
        // tus canciones ya convertidas en karaoke, para traerlas de un jalón
        val karaoke = e.canciones.filter { it.id in listosKaraoke }.takeIf { it.isNotEmpty() && destinoId != Especial.KARAOKE }
            ?.let { listOf(Origen(Especial.KARAOKE, "Karaoke", "🍻", it, false)) }.orEmpty()
        tuyas + karaoke + generos
    }
    fun <T> ordenar(l: List<T>, nombre: (T) -> String, fecha: (T) -> Long) = when (orden) {
        OrdenSelector.AZ -> l.sortedBy { sinAcentos(nombre(it)).lowercase() }
        OrdenSelector.ZA -> l.sortedByDescending { sinAcentos(nombre(it)).lowercase() }
        OrdenSelector.RECIENTE -> l.sortedByDescending(fecha)
        OrdenSelector.ANTIGUA -> l.sortedBy(fecha)
    }

    ModalBottomSheet(onDismissRequest = alCerrar, sheetState = estado, containerColor = Jc.Fondo2) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (paso > (if (permiteMover) 0 else 1)) IconButton(onClick = { paso-- }) { Icon(Icons.Rounded.ArrowBack, "Atrás", tint = Jc.Oro) }
                Column(Modifier.weight(1f)) {
                    Text("Agregar a «$destinoNombre»", fontFamily = Titulos, fontSize = 22.sp, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        when (paso) { 0 -> "Paso 1 de 3: ¿copiar o mover?"; 1 -> "Paso 2 de 3: ¿de dónde?"; else -> "Paso 3 de 3: elige" },
                        fontSize = 13.sp, color = Jc.TextoSuave,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            when (paso) {
                0 -> {
                    OpcionGrande(Icons.Rounded.ContentCopy, "Copiar", "La canción se queda donde está y también aparece aquí. No se duplica el archivo: es la misma canción.") { mover = false; paso = 1 }
                    Spacer(Modifier.height(10.dp))
                    OpcionGrande(Icons.Rounded.DriveFileMove, "Mover", "La canción se viene aquí y sale de tus otras carpetas.") { mover = true; paso = 1 }
                }
                1 -> {
                    OpcionGrande(Icons.Rounded.Folder, "Por carpeta", "Traes todas las canciones de una o varias carpetas (tuyas o de tus géneros).") { porCarpeta = true; paso = 2 }
                    Spacer(Modifier.height(10.dp))
                    OpcionGrande(Icons.Rounded.MusicNote, "Por canción", "Escoges una por una de toda tu música.") { porCarpeta = false; paso = 2 }
                }
                else -> {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
                        items(OrdenSelector.entries) { o ->
                            val sel = o == orden
                            Box(
                                Modifier.clip(RoundedCornerShape(50)).background(if (sel) Jc.Oro else Jc.Tarjeta)
                                    .border(1.dp, if (sel) Jc.Oro else Jc.Linea, RoundedCornerShape(50))
                                    .clickable { orden = o }.padding(horizontal = 14.dp, vertical = 9.dp),
                            ) { Text(o.texto, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (sel) Jc.sobre(Jc.Oro) else Jc.Texto) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    CampoTexto(filtro, { filtro = it }, "Buscar")
                    Spacer(Modifier.height(8.dp))
                    if (porCarpeta) {
                        val lista = ordenar(origenes.filter { filtro.isBlank() || sinAcentos(it.nombre).contains(sinAcentos(filtro)) }, { it.nombre }, { it.reciente })
                        LazyColumn(Modifier.heightIn(max = 430.dp)) {
                            items(lista, key = { it.id }) { o ->
                                val marcada = o.id in carpetasElegidas
                                val nuevas = o.canciones.count { it.id !in yaEstan }
                                FilaElegible(marcada, { if (marcada) carpetasElegidas.remove(o.id) else carpetasElegidas.add(o.id) }) {
                                    Text(o.emoji, fontSize = 28.sp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(o.nombre, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text((if (o.tuya) "Tu carpeta · " else if (o.id == Especial.KARAOKE) "Ya convertidas en karaoke · " else "Tu género · ") + plural(o.canciones.size, "canción", "canciones") + if (nuevas < o.canciones.size) " · $nuevas nuevas aquí" else "",
                                            fontSize = 13.sp, color = Jc.TextoSuave, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    } else {
                        val lista = ordenar(e.canciones.filter { it.id !in yaEstan && (filtro.isBlank() || sinAcentos(it.titulo + " " + it.artista).contains(sinAcentos(filtro))) }, { it.titulo }, { it.agregadaEn })
                        if (lista.isEmpty()) Text("Todas tus canciones ya están en esta carpeta.", fontSize = 16.sp, color = Jc.TextoSuave)
                        LazyColumn(Modifier.heightIn(max = 430.dp)) {
                            items(lista, key = { it.id }) { c ->
                                val marcada = c.id in cancionesElegidas
                                FilaElegible(marcada, { if (marcada) cancionesElegidas.remove(c.id) else cancionesElegidas.add(c.id) }) {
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
                    Spacer(Modifier.height(10.dp))
                    val ids = if (porCarpeta) origenes.filter { it.id in carpetasElegidas }.flatMap { o -> o.canciones.map { it.id } }.distinct().filter { it !in yaEstan }
                              else cancionesElegidas.toList()
                    val listo = ids.isNotEmpty()
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(18.dp))
                            .background(if (listo) Jc.Oro else Jc.Tarjeta)
                            .clickable(enabled = listo) { alListo(ids, mover, if (porCarpeta) carpetasElegidas.toSet() else emptySet()); alCerrar() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (!listo) "Elige al menos una" else (if (mover) "Mover " else "Copiar ") + plural(ids.size, "canción", "canciones"),
                            fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (listo) Jc.sobre(Jc.Oro) else Jc.TextoSuave,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OpcionGrande(icono: ImageVector, titulo: String, texto: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Jc.Tarjeta).border(1.dp, Jc.Linea, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Jc.Oro.copy(alpha = .18f)), contentAlignment = Alignment.Center) {
            Icon(icono, null, tint = Jc.Oro, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, fontFamily = Titulos, fontSize = 20.sp, color = Jc.Texto)
            Text(texto, fontSize = 14.sp, lineHeight = 19.sp, color = Jc.TextoSuave)
        }
    }
}

@Composable
private fun FilaElegible(marcada: Boolean, alTocar: () -> Unit, contenido: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (marcada) Jc.Oro.copy(alpha = .10f) else Color.Transparent)
            .clickable(onClick = alTocar).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(marcada, { alTocar() }, colors = CheckboxDefaults.colors(checkedColor = Jc.Oro, checkmarkColor = Jc.sobre(Jc.Oro)))
        contenido()
    }
}

/**
 * Borrar una carpeta tuya: tú decides.
 * - Solo la carpeta: las canciones se quedan en tu app y regresan solitas a sus géneros (nunca se duplican).
 * - Carpeta y canciones: se borran para siempre; las que también están en otra carpeta tuya se salvan.
 */
@Composable
fun DialogoBorrarCarpeta(vm: AppViewModel, carpeta: com.vidayretiroconh.jubimusica.data.Carpeta, alCerrar: () -> Unit) {
    val e by vm.biblioteca.collectAsState()
    var seguro by remember { mutableStateOf(false) }
    val enOtras = carpeta.canciones.count { id -> e.carpetas.any { it.id != carpeta.id && id in it.canciones } }
    val seBorran = carpeta.canciones.size - enOtras
    androidx.compose.material3.AlertDialog(
        onDismissRequest = alCerrar,
        containerColor = Jc.Fondo2,
        title = { Text(if (!seguro) "¿Borrar «${carpeta.nombre}»?" else "¿Seguro? No se puede deshacer", fontFamily = Titulos, fontSize = 22.sp, color = Jc.Oro) },
        text = {
            Column {
                if (!seguro) {
                    OpcionGrande(Icons.Rounded.Folder, "Solo la carpeta", "Tus ${plural(carpeta.canciones.size, "canción se queda", "canciones se quedan")} en tu app y regresan solitas a sus géneros. Nada se duplica.") {
                        vm.borrarCarpeta(carpeta.id); alCerrar()
                    }
                    Spacer(Modifier.height(10.dp))
                    val detalle = when {
                        seBorran == 0 -> "No se borra ninguna: " + (if (enOtras == 1) "tu canción está" else "las $enOtras están") + " también en otra carpeta tuya y se salva" + (if (enOtras == 1) "." else "n.")
                        enOtras == 0 -> "Se borran de tu app y de tu celular " + plural(seBorran, "canción", "canciones") + "."
                        else -> "Se borran de tu app y de tu celular " + plural(seBorran, "canción", "canciones") + ". " +
                            (if (enOtras == 1) "Otra está" else "Otras $enOtras están") + " también en otra carpeta tuya: esa" + (if (enOtras == 1) "" else "s") + " se salva" + (if (enOtras == 1) "." else "n.")
                    }
                    OpcionGrande(Icons.Rounded.MusicNote, "Carpeta y canciones", detalle) {
                        if (seBorran == 0) { vm.borrarCarpeta(carpeta.id); alCerrar() } else seguro = true
                    }
                } else {
                    Text("Se borran para siempre ${plural(seBorran, "canción", "canciones")} (con su letra y su karaoke). Si las quieres de nuevo, tendrás que volver a agregarlas.",
                        fontSize = 17.sp, lineHeight = 24.sp, color = Jc.Texto)
                }
            }
        },
        confirmButton = {
            if (seguro) androidx.compose.material3.TextButton(onClick = { vm.borrarCarpetaConCanciones(carpeta.id); alCerrar() }) {
                Text("Sí, borrar todo", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF6B6B))
            }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = alCerrar) { Text("Cancelar", fontSize = 18.sp, color = Jc.TextoSuave) } },
    )
}

/** El lugar de esta carpeta en «Mis carpetas» del inicio: la ves moverse en la lista mientras la subes o la bajas. */
@Composable
fun DialogoLugarCarpeta(vm: AppViewModel, id: String, alCerrar: () -> Unit) {
    val e by vm.biblioteca.collectAsState()
    val lista = e.carpetas.sortedBy { it.orden }
    val i = lista.indexOfFirst { it.id == id }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = alCerrar,
        containerColor = Jc.Fondo2,
        title = { Text("Su lugar en «Mis carpetas»", fontFamily = Titulos, fontSize = 22.sp, color = Jc.Oro) },
        text = {
            Column {
                Text("Así se ven en tu inicio. Súbela o bájala:", fontSize = 15.sp, color = Jc.TextoSuave)
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    items(lista, key = { it.id }) { c ->
                        val esta = c.id == id
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (esta) Jc.Oro.copy(alpha = .22f) else Jc.Tarjeta).padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${lista.indexOf(c) + 1}.", fontSize = 15.sp, color = Jc.TextoSuave, modifier = Modifier.width(28.dp))
                            Text(c.emoji, fontSize = 20.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(c.nombre, fontSize = 16.sp, fontWeight = if (esta) FontWeight.Bold else FontWeight.Normal, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        dismissButton = {
            Row {
                androidx.compose.material3.TextButton(onClick = { vm.moverCarpeta(id, -1) }, enabled = i > 0) { Text("↑ Subir", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (i > 0) Jc.Oro else Jc.TextoSuave) }
                androidx.compose.material3.TextButton(onClick = { vm.moverCarpeta(id, 1) }, enabled = i < lista.size - 1) { Text("↓ Bajar", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (i < lista.size - 1) Jc.Oro else Jc.TextoSuave) }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = alCerrar) { Text("Listo", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Jc.Texto) } },
    )
}

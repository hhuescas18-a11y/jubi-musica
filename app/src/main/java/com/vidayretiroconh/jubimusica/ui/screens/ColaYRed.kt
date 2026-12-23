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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.data.Red
import com.vidayretiroconh.jubimusica.data.TipoRed
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Portada
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.components.cristal
import com.vidayretiroconh.jubimusica.ui.components.tiempo
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos

// ───────────────────────── Cola de reproducción ─────────────────────────

@Composable
fun HojaCola(vm: AppViewModel) {
    val cola by vm.cola.collectAsState()
    val r by vm.repro.collectAsState()
    val vibrar = LocalVibrar.current
    Column(Modifier.navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 16.dp)) {
        Text("Lo que sigue", fontFamily = Titulos, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
        r.cancion?.let { Text("Sonando: ${it.titulo}", fontSize = 13.sp, color = Jc.Oro, maxLines = 1) }
        Spacer(Modifier.height(10.dp))
        if (cola.isEmpty()) Text("No hay más canciones en la cola. Desde cualquier lista, en ⋮ de una canción: «Reproducir a continuación» o «Agregar a la cola».", fontSize = 14.sp, lineHeight = 20.sp, color = Jc.TextoSuave)
        LazyColumn(Modifier.heightIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(cola, key = { _, e -> e.indice.toString() + e.cancion.id }) { k, e ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { vibrar(Toque.CLIC); vm.saltarA(e.indice) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${k + 1}", fontSize = 13.sp, color = Jc.TextoSuave, modifier = Modifier.width(26.dp))
                    Portada(e.cancion, Modifier.size(44.dp), 10.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.cancion.titulo, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(e.cancion.artista, fontSize = 12.sp, color = Jc.TextoSuave, maxLines = 1)
                    }
                    // cada flecha tiene su lugar fijo (aunque no se muestre) para que todo quede alineado
                    if (k > 0) IconButton(onClick = { vibrar(Toque.LIGERO); vm.moverEnCola(e.indice, cola[k - 1].indice) }, modifier = Modifier.size(38.dp)) { Icon(Icons.Rounded.ArrowUpward, "Subir", tint = Jc.TextoSuave, modifier = Modifier.size(20.dp)) }
                    else Spacer(Modifier.size(38.dp))
                    if (k < cola.size - 1) IconButton(onClick = { vibrar(Toque.LIGERO); vm.moverEnCola(e.indice, cola[k + 1].indice) }, modifier = Modifier.size(38.dp)) { Icon(Icons.Rounded.ArrowDownward, "Bajar", tint = Jc.TextoSuave, modifier = Modifier.size(20.dp)) }
                    else Spacer(Modifier.size(38.dp))
                    IconButton(onClick = { vibrar(Toque.LIGERO); vm.quitarDeCola(e.indice) }, modifier = Modifier.size(38.dp)) { Icon(Icons.Rounded.Close, "Quitar de la cola", tint = Jc.TextoSuave, modifier = Modifier.size(20.dp)) }
                }
            }
        }
    }
}

// ───────────────────────── Para ti en la red ─────────────────────────

/** Una sugerencia que abre YouTube (en Brave, sin anuncios). */
data class Sugerencia(val titulo: String, val detalle: String, val emoji: String, val url: String, val color: Color)

/** Ideas según lo que más escuchas. Se arman dentro del celular; solo al tocar se usa internet. */
fun sugerencias(canciones: List<Cancion>): List<Sugerencia> {
    val top = canciones.filter { it.msEscuchado > 0 || it.vecesEscuchada > 0 }
        .sortedWith(compareByDescending<Cancion> { it.msEscuchado }.thenByDescending { it.vecesEscuchada })
    val artistas = top.map { it.artista.trim() }.filter { it.isNotBlank() }.distinct().take(3)
    val colores = listOf(Color(0xFFC2185B), Color(0xFF2C5CC0), Color(0xFFB5532E), Color(0xFF1F6B4A), Color(0xFF5B3A8C), Color(0xFF0E7C86))
    val r = mutableListOf<Sugerencia>()
    artistas.forEachIndexed { i, a ->
        r += Sugerencia("Lo más nuevo de $a", "Lo último que subió, primero", "🆕", Red.youtube("$a", recientes = true), colores[i % colores.size])
        r += Sugerencia("$a en vivo", "Conciertos y presentaciones", "🎤", Red.youtube("$a en vivo"), colores[(i + 3) % colores.size])
    }
    artistas.firstOrNull()?.let { r += Sugerencia("Si te gusta $it…", "Artistas parecidos", "🧭", Red.youtube("artistas parecidos a $it"), Color(0xFF7A1F2B)) }
    top.take(2).forEach { c -> r += Sugerencia("Versiones de «${c.titulo}»", "Covers, acústicos y en vivo", "🎸", Red.youtube("${c.titulo} ${c.artista} cover en vivo acústico"), Color(0xFF455A64)) }
    return r
}

@Composable
fun ParaTiEnLaRed(canciones: List<Cancion>) {
    val lista = remember(canciones.size, canciones.firstOrNull()?.msEscuchado) { sugerencias(canciones) }
    if (lista.isEmpty()) return
    val ctx = LocalContext.current
    val vibrar = LocalVibrar.current
    var elegida by remember { mutableStateOf<Sugerencia?>(null) }
    Column {
        Text("Para ti en la red", fontFamily = Titulos, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Jc.Oro)
        Text("Según lo que más escuchas. Se abre en YouTube con Brave (sin anuncios).", fontSize = 13.sp, color = Jc.TextoSuave)
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(end = 8.dp)) {
            items(lista, key = { it.url }) { s ->
                Column(
                    Modifier.width(186.dp).heightIn(min = 140.dp).clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(s.color, s.color.copy(alpha = .35f), Jc.Tarjeta)))
                        .border(1.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(20.dp))
                        .clickable { vibrar(Toque.CLIC); elegida = s }.padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.emoji, fontSize = 22.sp)
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Rounded.OpenInNew, null, tint = Color.White.copy(alpha = .7f), modifier = Modifier.size(16.dp))
                    }
                    Column {
                        Spacer(Modifier.height(8.dp))
                        Text(s.titulo, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Text(s.detalle, fontSize = 11.sp, lineHeight = 14.sp, color = Color.White.copy(alpha = .8f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    elegida?.let { s ->
        val red = remember { Red.tipo(ctx) }
        val brave = remember { Red.hayBrave(ctx) }
        AlertDialog(
            onDismissRequest = { elegida = null },
            containerColor = Jc.Fondo2,
            icon = {
                Icon(
                    when (red) { TipoRed.WIFI -> Icons.Rounded.Wifi; TipoRed.DATOS -> Icons.Rounded.SignalCellularAlt; TipoRed.NINGUNA -> Icons.Rounded.WifiOff },
                    null, tint = if (red == TipoRed.DATOS) Color(0xFFFFB74D) else Jc.OroClaro,
                )
            },
            title = { Text(s.titulo, fontFamily = Titulos, color = Jc.Texto) },
            text = {
                Text(
                    when (red) {
                        TipoRed.WIFI -> "Estás conectado a Wi-Fi: no gastas tus datos."
                        TipoRed.DATOS -> "Ojo: estás usando tus DATOS MÓVILES. Ver videos gasta bastantes megas. Si puedes, conéctate a Wi-Fi."
                        TipoRed.NINGUNA -> "Ahorita no tienes internet. Conéctate a Wi-Fi o a tus datos para abrirlo."
                    } + if (brave) "\n\nSe abrirá en Brave." else "\n\nNo encontré Brave; se abrirá en tu navegador. Te recomiendo instalar Brave: bloquea los anuncios.",
                    fontSize = 15.sp, lineHeight = 21.sp, color = Jc.Texto,
                )
            },
            confirmButton = {
                TextButton(onClick = { Red.abrir(ctx, s.url); elegida = null }, enabled = red != TipoRed.NINGUNA) {
                    Text(if (red == TipoRed.DATOS) "Abrir con mis datos" else "Abrir", color = Jc.Oro, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    if (!brave) TextButton(onClick = { Red.instalarBrave(ctx); elegida = null }) { Text("Instalar Brave", color = Jc.TextoSuave) }
                    TextButton(onClick = { elegida = null }) { Text("Cancelar", color = Jc.TextoSuave) }
                }
            },
        )
    }
}

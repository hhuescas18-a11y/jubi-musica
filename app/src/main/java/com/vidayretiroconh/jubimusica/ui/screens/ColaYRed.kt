@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.material.icons.rounded.PlayArrow

import androidx.compose.foundation.layout.fillMaxSize

import androidx.compose.foundation.layout.offset

import androidx.compose.foundation.layout.aspectRatio

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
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
data class Sugerencia(val titulo: String, val detalle: String, val emoji: String, val url: String, val color: Color, val portada: Cancion? = null, val busqueda: String = "")

/** Ideas según lo que más escuchas. Se arman dentro del celular; solo al tocar se usa internet. */
fun sugerencias(canciones: List<Cancion>): List<Sugerencia> {
    val top = canciones.filter { it.msEscuchado > 0 || it.vecesEscuchada > 0 }
        .sortedWith(compareByDescending<Cancion> { it.msEscuchado }.thenByDescending { it.vecesEscuchada })
    val artistas = top.map { it.artista.trim() }.filter { it.isNotBlank() }.distinct().take(3)
    val colores = listOf(Color(0xFFC2185B), Color(0xFF2C5CC0), Color(0xFFB5532E), Color(0xFF1F6B4A), Color(0xFF5B3A8C), Color(0xFF0E7C86))
    val r = mutableListOf<Sugerencia>()
    fun portadaDe(a: String) = top.firstOrNull { it.artista.trim() == a && it.portadaUri != null } ?: top.firstOrNull { it.artista.trim() == a }
    artistas.forEachIndexed { i, a ->
        r += Sugerencia("Lo más nuevo de $a", "Lo último que subió, primero", "🆕", Red.youtube("$a", recientes = true), colores[i % colores.size], portadaDe(a), a)
        r += Sugerencia("$a en vivo", "Conciertos y presentaciones", "🎤", Red.youtube("$a en vivo"), colores[(i + 3) % colores.size], portadaDe(a), "$a en vivo")
    }
    artistas.firstOrNull()?.let { r += Sugerencia("Si te gusta $it…", "Artistas parecidos", "🧭", Red.youtube("artistas parecidos a $it"), Color(0xFF7A1F2B), portadaDe(it), "artistas parecidos a $it") }
    top.take(2).forEach { c -> r += Sugerencia("Versiones de «${c.titulo}»", "Covers, acústicos y en vivo", "🎸", Red.youtube("${c.titulo} ${c.artista} cover en vivo acústico"), Color(0xFF455A64), c, "${c.titulo} cover") }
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
        Text("🌐 Para ti en la red", fontFamily = com.vidayretiroconh.jubimusica.ui.theme.Caricatura, fontSize = 21.sp, color = Color(0xFFFFE3F3))
        Text("Según lo que más escuchas: cada monitor te lleva directo a YouTube (en Brave, sin anuncios).", fontSize = 13.sp, color = Jc.TextoSuave)
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(end = 8.dp)) {
            items(lista, key = { it.url }) { s -> Monitor(s) { vibrar(Toque.CLIC); elegida = s } }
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


/** Un monitor de computadora de verdad: marco, cámara, foquito de encendido, base, y en la pantalla el navegador con YouTube y la portada. */
@Composable
private fun Monitor(s: Sugerencia, alTocar: () -> Unit) {
    Column(Modifier.width(210.dp).clickable(onClick = alTocar), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF3B3B45), Color(0xFF15151B))))
                .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = .35f), Color.Transparent)), RoundedCornerShape(14.dp))
                .padding(start = 7.dp, end = 7.dp, top = 9.dp, bottom = 12.dp),
        ) {
            Column {
                // la camarita arriba
                Box(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 4.dp).size(4.dp).clip(RoundedCornerShape(50)).background(Color(0xFF0E0E14)))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Color(0xFF0F0F0F))) {
                    // barra del navegador
                    Row(Modifier.fillMaxWidth().background(Color(0xFF2B2B33)).padding(horizontal = 5.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf(Color(0xFFFF5F57), Color(0xFFFFBD2E), Color(0xFF28C840)).forEach { Box(Modifier.padding(end = 3.dp).size(5.dp).clip(RoundedCornerShape(50)).background(it)) }
                        Spacer(Modifier.width(4.dp))
                        Box(Modifier.weight(1f).clip(RoundedCornerShape(50)).background(Color(0xFF16161C)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                            Text("youtube.com/" + s.busqueda.lowercase().replace(' ', '+').take(18), fontSize = 7.sp, color = Color.White.copy(alpha = .7f), maxLines = 1)
                        }
                    }
                    // la pantalla: portada grande con el botón de reproducir rojo, como en el video
                    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Brush.linearGradient(listOf(s.color, Color.Black))), contentAlignment = Alignment.Center) {
                        if (s.portada != null) com.vidayretiroconh.jubimusica.ui.components.Portada(s.portada, Modifier.fillMaxSize(), 0.dp)
                        else Text(s.emoji, fontSize = 40.sp)
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .55f)))))
                        Box(Modifier.size(width = 38.dp, height = 27.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFFF0033)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.PlayArrow, "Ver en YouTube", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        Text(s.emoji, fontSize = 14.sp, modifier = Modifier.align(Alignment.TopStart).padding(4.dp))
                        // barrita de reproducción
                        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = .25f))) {
                            Box(Modifier.fillMaxWidth(.35f).height(2.dp).background(Color(0xFFFF0033)))
                        }
                    }
                    Text(s.titulo, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp).basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 3000, repeatDelayMillis = 3000))
                }
            }
            // el foquito de encendido
            Box(Modifier.align(Alignment.BottomEnd).offset(y = 8.dp).size(4.dp).clip(RoundedCornerShape(50)).background(Color(0xFF4DE8B0)))
        }
        // el cuello y la base
        Box(Modifier.width(26.dp).height(14.dp).background(Brush.horizontalGradient(listOf(Color(0xFF26262E), Color(0xFF4A4A55), Color(0xFF26262E)))))
        Box(Modifier.width(92.dp).height(6.dp).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF2A2A33), Color(0xFF5A5A66), Color(0xFF2A2A33)))))
        Spacer(Modifier.height(6.dp))
        Text(s.titulo, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Text(s.detalle, fontSize = 11.sp, lineHeight = 14.sp, color = Jc.TextoSuave, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

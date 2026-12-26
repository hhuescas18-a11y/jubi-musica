package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.data.ColaKaraoke
import com.vidayretiroconh.jubimusica.data.Organizador
import com.vidayretiroconh.jubimusica.data.plural
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.Especial
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Portada
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos

private fun sinAcento(s: String) = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("""\p{M}"""), "")

/** «22 min», «1 h 15 min»: tiempo aproximado para que el usuario sepa a qué atenerse. */
fun duracionAprox(ms: Long): String {
    val min = (ms / 60_000).coerceAtLeast(1)
    return if (min < 60) "$min min" else "${min / 60} h" + if (min % 60 > 0) " ${min % 60} min" else ""
}

/**
 * «Preparar más karaokes»: escoges por carpeta o canción por canción.
 * Las que ya tienen karaoke se ven apagadas (nunca se hacen dos veces); las que faltan, iluminadas.
 */
@Composable
fun ElegirKaraokes(vm: AppViewModel, alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val vibrar = LocalVibrar.current
    val e by vm.biblioteca.collectAsState()
    val org by vm.organizacion.collectAsState()
    val listos by vm.karaokeListos.collectAsState()
    val estado by vm.karaoke.collectAsState()
    val a by vm.ajustes.collectAsState()
    val enFila = remember(estado) { ColaKaraoke.ids(ctx).toSet() }
    var vista by remember { mutableStateOf("inicio") }      // inicio · carpeta · todas
    var carpeta by remember { mutableStateOf<Origen?>(null) }
    var filtro by remember { mutableStateOf("") }
    val elegidas = remember { mutableStateListOf<String>() }
    fun falta(c: Cancion) = c.id !in listos && c.id !in enFila && c.id != estado.preparando

    val origenes = remember(e, org) {
        val auto = listOf(
            Origen(Especial.MAS, "Las que más escucho", "🔥", vm.cancionesDe(Especial.MAS, e), false),
            Origen(Especial.FAVORITAS, "Favoritas", "❤️", vm.cancionesDe(Especial.FAVORITAS, e), false),
            Origen(Especial.RECIENTES, "Recién agregadas", "✨", vm.cancionesDe(Especial.RECIENTES, e), false),
            Origen(Especial.VIDEOS, "Videos", "🎬", vm.cancionesDe(Especial.VIDEOS, e), false),
        ).filter { it.canciones.isNotEmpty() }
        val tuyas = e.carpetas.map { c -> Origen(c.id, c.nombre, c.emoji, e.canciones.filter { it.id in c.canciones }, true) }
        val generos = e.canciones.groupBy { Organizador.generoDe(it, org) }.filterKeys { it != null }
            .map { (g, l) -> Origen(Especial.GENERO + g!!.name, g.nombre, g.emoji, l, false) }
        tuyas + auto + generos.sortedBy { it.nombre }
    }

    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            Modifier.fillMaxSize().background(Jc.Fondo2)
                // a salvo de la barra de arriba y de los botones/gestos de abajo (en todos los celulares)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp).padding(bottom = 12.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (vista == "inicio") alCerrar() else { vista = "inicio"; filtro = "" } }, modifier = Modifier.size(52.dp)) {
                    Icon(if (vista == "inicio") Icons.Rounded.Close else Icons.Rounded.ArrowBack, if (vista == "inicio") "Cerrar" else "Atrás", tint = Jc.Texto)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        when (vista) { "carpeta" -> "${carpeta?.emoji} ${carpeta?.nombre}"; "todas" -> "Canción por canción"; else -> "Preparar más karaokes 🍻" },
                        fontFamily = Titulos, fontSize = 21.sp, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Text("Iluminadas: les falta karaoke · Apagadas: ya lo tienen", fontSize = 12.sp, color = Jc.TextoSuave, maxLines = 2)
                }
                // ✓ Aceptar arriba, siempre a la vista
                if (elegidas.isNotEmpty()) Box(
                    Modifier.padding(start = 8.dp).clip(RoundedCornerShape(50)).background(Jc.Oro)
                        .clickable { vibrar(Toque.EXITO); vm.prepararKaraoke(elegidas.toList()); alCerrar() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) { Text("✓ Preparar ${elegidas.size}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Jc.sobre(Jc.Oro), maxLines = 1) }
            }
            if (vista != "inicio") { CampoTexto(filtro, { filtro = it }, "Buscar"); Spacer(Modifier.height(6.dp)) }

            Box(Modifier.weight(1f)) {
                when (vista) {
                    "inicio" -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                        item {
                            OpcionCarpetaKaraoke("🎵", "Todas mis canciones, una por una", "Escoge de toda tu música", e.canciones.count(::falta), e.canciones.size) { vista = "todas" }
                        }
                        item { Text("O por carpeta", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(top = 8.dp, start = 4.dp)) }
                        items(origenes, key = { it.id }) { o ->
                            val faltan = o.canciones.count(::falta)
                            val elegidasAqui = o.canciones.count { it.id in elegidas }
                            OpcionCarpetaKaraoke(o.emoji, o.nombre, if (elegidasAqui > 0) "✓ $elegidasAqui escogidas" else null, faltan, o.canciones.size) { carpeta = o; vista = "carpeta"; filtro = "" }
                        }
                    }
                    else -> {
                        val base = if (vista == "carpeta") carpeta?.canciones.orEmpty() else e.canciones.sortedBy { sinAcento(it.titulo) }
                        val lista = base.filter { filtro.isBlank() || sinAcento(it.titulo + " " + it.artista).contains(sinAcento(filtro)) }
                        // las que faltan primero (iluminadas), las que ya tienen karaoke al final (apagadas)
                        val orden = lista.sortedBy { if (falta(it)) 0 else 1 }
                        val faltan = orden.filter(::falta)
                        LazyColumn(contentPadding = PaddingValues(vertical = 4.dp)) {
                            if (faltan.isNotEmpty()) item {
                                val todas = faltan.all { it.id in elegidas }
                                Row(
                                    Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(16.dp)).background(Jc.Oro.copy(alpha = .14f))
                                        .border(1.dp, Jc.Oro.copy(alpha = .6f), RoundedCornerShape(16.dp))
                                        .clickable { vibrar(Toque.LIGERO); if (todas) elegidas.removeAll(faltan.map { it.id }.toSet()) else faltan.forEach { if (it.id !in elegidas) elegidas.add(it.id) } }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(todas, null, colors = CheckboxDefaults.colors(checkedColor = Jc.Oro, checkmarkColor = Jc.sobre(Jc.Oro)))
                                    Text("Escoger todas las que faltan (${faltan.size})", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
                                }
                            }
                            if (orden.isEmpty()) item { Text("No hay canciones aquí.", fontSize = 15.sp, color = Jc.TextoSuave, modifier = Modifier.padding(12.dp)) }
                            items(orden, key = { it.id }) { c ->
                                val disponible = falta(c)
                                val marcada = c.id in elegidas
                                Row(
                                    Modifier.fillMaxWidth().alpha(if (disponible) 1f else .42f).clip(RoundedCornerShape(12.dp))
                                        .background(if (marcada) Jc.Oro.copy(alpha = .10f) else Color.Transparent)
                                        .clickable(enabled = disponible) { if (marcada) elegidas.remove(c.id) else elegidas.add(c.id) }
                                        .padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val alCambiar: ((Boolean) -> Unit)? = if (disponible) { v -> if (v) { if (c.id !in elegidas) elegidas.add(c.id) } else elegidas.remove(c.id) } else null
                                    Checkbox(marcada, alCambiar, enabled = disponible,
                                        colors = CheckboxDefaults.colors(checkedColor = Jc.Oro, checkmarkColor = Jc.sobre(Jc.Oro)))
                                    Portada(c, Modifier.size(44.dp), 10.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(c.titulo, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            when {
                                                c.id in listos -> "🍻 Ya tiene karaoke"
                                                c.id == estado.preparando -> "🎤 Preparándose ahorita"
                                                c.id in enFila -> "⏳ Ya está en la fila"
                                                else -> c.artista.ifBlank { " " }
                                            },
                                            fontSize = 13.sp, color = if (disponible) Jc.TextoSuave else Jc.Oro, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ── abajo: cuántas y cuánto tardan (medido en TU celular) ──
            val ids = elegidas.toList()
            val ms = e.canciones.filter { it.id in elegidas }.sumOf { it.duracionMs }
            val ritmo = ColaKaraoke.ritmo(ctx, a.karaokeMaxima)
            Text(
                when {
                    ids.isEmpty() -> "Escoge canciones o una carpeta completa."
                    ritmo != null -> "Tiempo aproximado: ${duracionAprox((ms * ritmo).toLong())} (medido en tu celular). Siguen aunque cierres la app."
                    else -> "Se preparan una tras otra, aunque cierres la app. Después de la primera te digo cuánto tarda tu celular."
                },
                fontSize = 12.sp, lineHeight = 16.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
            )
            Box(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(bottom = 10.dp).clip(RoundedCornerShape(18.dp))
                    .background(if (ids.isNotEmpty()) Jc.Oro else Jc.Tarjeta)
                    .clickable(enabled = ids.isNotEmpty()) { vibrar(Toque.EXITO); vm.prepararKaraoke(ids); alCerrar() },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (ids.isEmpty()) "Escoge al menos una" else "✓ Preparar " + plural(ids.size, "canción", "canciones") + " (se forman en la fila)",
                    fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (ids.isNotEmpty()) Jc.sobre(Jc.Oro) else Jc.TextoSuave,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
            // algunos celulares (barras de botones personalizadas) no avisan cuánto mide su barra de abajo:
            // se deja siempre un mínimo de aire para que los botones nunca queden debajo de ella
            val barraAbajo = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            Spacer(Modifier.height((52.dp - barraAbajo).coerceAtLeast(0.dp)))
        }
    }
}

@Composable
private fun OpcionCarpetaKaraoke(emoji: String, nombre: String, nota: String?, faltan: Int, total: Int, onClick: () -> Unit) {
    val completa = faltan == 0
    Row(
        Modifier.fillMaxWidth().alpha(if (completa) .5f else 1f).clip(RoundedCornerShape(18.dp))
            .background(if (completa) Jc.Tarjeta else Jc.Tarjeta2).border(1.dp, if (completa) Jc.Linea else Jc.Oro.copy(alpha = .45f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(emoji, fontSize = 28.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(nombre, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                if (completa) "🍻 Todas tienen karaoke" else "Les falta a $faltan de $total",
                fontSize = 13.sp, color = if (completa) Jc.Oro else Jc.TextoSuave, maxLines = 2,
            )
            if (nota != null) Text(nota, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro, maxLines = 1)
        }
    }
}

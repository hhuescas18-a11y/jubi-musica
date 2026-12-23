package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.data.Letra
import com.vidayretiroconh.jubimusica.data.LineaLetra
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonOro
import com.vidayretiroconh.jubimusica.ui.components.tiempo
import com.vidayretiroconh.jubimusica.ui.theme.Jc

/**
 * «Toca al ritmo»: el usuario pega la letra, pone la canción y toca el botón
 * cada vez que empieza un renglón. Así queda sincronizada para siempre.
 */
@Composable
fun PantallaSincronizar(vm: AppViewModel, cancionId: String) {
    val e by vm.biblioteca.collectAsState()
    val r by vm.repro.collectAsState()
    val c = e.canciones.firstOrNull { it.id == cancionId }
    var paso by remember { mutableIntStateOf(0) } // 0 = pegar letra, 1 = tocar, 2 = listo
    var texto by remember { mutableStateOf("") }
    var cargado by remember { mutableStateOf(false) }
    val lineas = remember { mutableStateListOf<String>() }
    val tiempos = remember { mutableStateListOf<Long>() }
    val h = LocalHapticFeedback.current

    LaunchedEffect(cancionId) {
        if (!cargado) {
            texto = c?.let { vm.leerLetraDe(it.id) }?.lineas?.joinToString("\n") { it.texto }?.trim() ?: ""
            cargado = true
        }
    }

    Column(
        Modifier.fillMaxSize().background(Jc.FondoBrillo).statusBarsPadding().navigationBarsPadding().imePadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.regresar() }, modifier = Modifier.size(58.dp)) {
                Icon(Icons.Rounded.ArrowBack, "Regresar", tint = Jc.Texto, modifier = Modifier.size(32.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("Toca al ritmo", style = MaterialTheme.typography.headlineSmall, color = Jc.Oro)
                Text(c?.titulo ?: "", fontSize = 16.sp, color = Jc.TextoSuave, maxLines = 1)
            }
        }
        if (c != null) when (paso) {
            0 -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                Text(
                    "1. Pega o escribe la letra aquí abajo. Cada renglón será una línea.\n" +
                        "2. Toca «Empezar». La canción sonará desde el inicio.\n" +
                        "3. Cada vez que el cantante empiece un renglón, toca el botón grande.",
                    fontSize = 17.sp, lineHeight = 26.sp, color = Jc.Texto,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = texto, onValueChange = { texto = it },
                    placeholder = { Text("Pega aquí la letra…", fontSize = 18.sp) },
                    textStyle = TextStyle(fontSize = 19.sp, lineHeight = 27.sp, color = Jc.Texto),
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Jc.Oro, unfocusedBorderColor = Jc.Linea, cursorColor = Jc.Oro),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 280.dp),
                )
                Spacer(Modifier.height(16.dp))
                val listas = texto.lines().map { it.trim() }.filter { it.isNotEmpty() }
                BotonOro(
                    if (listas.isEmpty()) "Primero pega la letra" else "Empezar (${listas.size} renglones)",
                    Icons.Rounded.PlayArrow, Modifier.fillMaxWidth(), habilitado = listas.isNotEmpty(),
                ) {
                    lineas.clear(); lineas.addAll(listas); tiempos.clear()
                    vm.tocar(listOf(c), 0, abrir = false)
                    vm.irA(0)
                    paso = 1
                }
                Spacer(Modifier.height(24.dp))
            }

            1 -> Column(Modifier.weight(1f).padding(horizontal = 20.dp)) {
                val i = tiempos.size
                LinearProgressIndicator(
                    progress = { i.toFloat() / lineas.size.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                    color = Jc.Oro, trackColor = Jc.Tarjeta2,
                )
                Spacer(Modifier.height(6.dp))
                Row {
                    Text("Renglón ${minOf(i + 1, lineas.size)} de ${lineas.size}", fontSize = 16.sp, color = Jc.TextoSuave)
                    Spacer(Modifier.weight(1f))
                    Text(tiempo(r.posicionMs), fontSize = 16.sp, color = Jc.Oro)
                }
                Spacer(Modifier.height(18.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                    if (i > 0) Text(lineas[i - 1], fontSize = 18.sp, color = Jc.Texto.copy(alpha = .35f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    Text("Toca cuando empiece:", fontSize = 15.sp, color = Jc.Oro, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Text(
                        lineas.getOrElse(i) { "" }, fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold,
                        color = Jc.OroClaro, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    if (i + 1 < lineas.size) Text(lineas[i + 1], fontSize = 19.sp, color = Jc.Texto.copy(alpha = .6f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                // Botón gigante
                Box(
                    Modifier.fillMaxWidth().height(150.dp)
                        .shadow(16.dp, RoundedCornerShape(32.dp), spotColor = Jc.OroFuerte)
                        .clip(RoundedCornerShape(32.dp)).background(Jc.Dorado)
                        .clickable {
                            h.performHapticFeedback(HapticFeedbackType.LongPress)
                            // se restan 150 ms: es lo que tardamos en reaccionar al oír
                            tiempos.add((vm.posicionAhora() - 150).coerceAtLeast(0))
                            if (tiempos.size >= lineas.size) { vm.pausar(); paso = 2 }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.TouchApp, null, tint = Jc.Fondo, modifier = Modifier.size(48.dp))
                        Text("¡AHORA!", fontSize = 36.sp, fontWeight = FontWeight.Black, color = Jc.Fondo)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BotonBorde("Deshacer", Icons.Rounded.Undo, Modifier.weight(1f)) {
                        if (tiempos.isNotEmpty()) {
                            tiempos.removeAt(tiempos.lastIndex)
                            vm.irA(((tiempos.lastOrNull() ?: 0L) - 1500).coerceAtLeast(0))
                        }
                    }
                    BotonBorde(if (r.sonando) "Pausa" else "Seguir", if (r.sonando) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, Modifier.weight(1f)) { vm.playPausa() }
                    BotonBorde("Otra vez", Icons.Rounded.Replay, Modifier.weight(1f)) { tiempos.clear(); vm.irA(0) }
                }
                Spacer(Modifier.height(14.dp))
            }

            else -> Column(
                Modifier.weight(1f).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                JubiFlotando(170)
                Text("¡Quedó sincronizada!", style = MaterialTheme.typography.headlineMedium, color = Jc.Oro, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Text("Guárdala y la letra avanzará sola cada vez que escuches esta canción, aun sin internet.", fontSize = 18.sp, lineHeight = 26.sp, color = Jc.Texto, textAlign = TextAlign.Center)
                Spacer(Modifier.height(22.dp))
                BotonOro("Guardar letra", Icons.Rounded.Check, Modifier.fillMaxWidth()) {
                    vm.guardarLetra(c.id, Letra(lineas.mapIndexed { k, t -> LineaLetra(tiempos[k], t) }, true))
                    vm.regresar()
                }
                Spacer(Modifier.height(10.dp))
                BotonBorde("Repetir desde el inicio", Icons.Rounded.Replay, Modifier.fillMaxWidth()) { tiempos.clear(); vm.irA(0); paso = 1 }
            }
        }
    }
}

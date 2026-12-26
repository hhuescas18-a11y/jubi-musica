package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vidayretiroconh.jubimusica.data.Ajustes
import com.vidayretiroconh.jubimusica.data.Ambiente
import com.vidayretiroconh.jubimusica.data.ModoAmbiente
import com.vidayretiroconh.jubimusica.data.Momento
import com.vidayretiroconh.jubimusica.data.Neon
import com.vidayretiroconh.jubimusica.data.Paleta
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonOro
import com.vidayretiroconh.jubimusica.ui.components.DeslizadorOro
import com.vidayretiroconh.jubimusica.ui.components.DialogoColor
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.components.contornoNeon
import com.vidayretiroconh.jubimusica.ui.components.cristal
import com.vidayretiroconh.jubimusica.ui.components.dibujarNeon
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.roundToInt

/** Combinaciones listas para el neón de las carpetas. */
private val combosNeon: List<Pair<String, List<Long>>> = listOf(
    "Arcoíris" to listOf(0xFFFF3B3B, 0xFFFFB13B, 0xFFFFF03B, 0xFF3BFF6A, 0xFF3BC8FF, 0xFFB03BFF),
    "Miami" to listOf(0xFFFF3FD0, 0xFF3FF5FF),
    "Fuego" to listOf(0xFFFF3B1A, 0xFFFFB21A, 0xFFFF2E6A),
    "Hielo" to listOf(0xFF7FE9FF, 0xFFFFFFFF, 0xFF7F9BFF),
    "Oro" to listOf(0xFFFFD27A, 0xFFFFF1B8, 0xFFC99A3E),
    "Tóxico" to listOf(0xFF7CFF00, 0xFF00FFB2),
    "México" to listOf(0xFF2EE87A, 0xFFFFFFFF, 0xFFFF3550),
)

private val emojisTema = listOf("🎨", "🔥", "💜", "🌸", "🥥", "🌴", "🪩", "🎺", "🌙", "⭐", "🍹", "🎸", "🏎️", "🐺", "👑", "💎", "🦋", "⚡", "🍓", "🌊")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaAmbiente(vm: AppViewModel) {
    val a by vm.ajustes.collectAsState()
    val vibrar = LocalVibrar.current
    val ctx = LocalContext.current
    val alcance = rememberCoroutineScope()
    var minutoVista by remember { mutableStateOf<Int?>(null) }
    var paseo by remember { mutableStateOf<Job?>(null) }
    var eligiendo by remember { mutableStateOf<Momento?>(null) }
    var eligiendoExtra by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var eligiendoFijo by remember { mutableStateOf(false) }
    var editando by remember { mutableStateOf<Paleta?>(null) }
    var creando by remember { mutableStateOf(false) }
    var ciudades by remember { mutableStateOf(false) }
    var colorNeon by remember { mutableIntStateOf(-1) }   // índice del color de neón que se edita (-2 = nuevo)

    DisposableEffect(Unit) { onDispose { Jc.vistaPrevia(null) } }

    fun verHora(min: Int?) {
        minutoVista = min
        Jc.vistaPrevia(min?.let { Ambiente.paletaEn(vm.ajustes.value, it) })
    }

    Column(
        Modifier.fillMaxSize().background(Jc.FondoBrillo).windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()).padding(bottom = 30.dp),
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vibrar(Toque.CLIC); vm.regresar() }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Rounded.ArrowBack, "Regresar", tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("Ambiente vivo", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text("Los colores cambian solos con la hora", fontSize = 14.sp, color = Color.White.copy(alpha = .85f))
            }
        }

        // ───────── Tu día ─────────
        Bloque("Así se ve tu día", "Sin internet ni ubicación: solo el reloj de tu celular.") {
            val ahora = Ambiente.minutoAhora()
            val visto = minutoVista ?: ahora
            val pal = Jc.paleta
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(pal.emoji, fontSize = 30.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        (if (minutoVista == null) "Ahorita · " else "A las ") + Ambiente.hora(visto),
                        fontSize = 13.sp, color = Jc.TextoSuave,
                    )
                    Text(pal.nombre, fontFamily = Titulos, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, maxLines = 2)
                }
            }
            Spacer(Modifier.height(12.dp))
            LineaDelDia(a, ahora, minutoVista)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("12 a. m.", "6 a. m.", "12 p. m.", "6 p. m.", "12 a. m.").forEach { Text(it, fontSize = 11.sp, color = Jc.TextoSuave) }
            }
            Spacer(Modifier.height(10.dp))
            Text("Mueve el sol para ver cómo se ve a cualquier hora", fontSize = 13.sp, color = Jc.TextoSuave)
            DeslizadorOro(visto.toFloat(), 0f..1439f) { v ->
                paseo?.cancel(); verHora((v / 5f).roundToInt() * 5)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonBorde("Ver mi día en 12 segundos", Icons.Rounded.PlayArrow, Modifier.fillMaxWidth()) {
                    paseo?.cancel()
                    paseo = alcance.launch {
                        val inicio = Ambiente.minutoAhora()
                        for (i in 0..288) { verHora((inicio + i * 5) % 1440); delay(40) }
                        verHora(null)
                    }
                }
                if (minutoVista != null) BotonBorde("Volver a ahora", Icons.Rounded.Schedule, Modifier.fillMaxWidth()) {
                    paseo?.cancel(); verHora(null)
                }
            }
        }

        // ───────── Cómo cambia ─────────
        Bloque("¿Cómo quieres que cambie?", null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OpcionModo("🕒", "Por horario", "Tú pones las horas", a.ambienteModo == ModoAmbiente.HORARIO, Modifier.weight(1f)) {
                    vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(ambienteModo = ModoAmbiente.HORARIO) }
                }
                OpcionModo("☀️", "Según el sol", "Sale y se mete en tu ciudad", a.ambienteModo == ModoAmbiente.SOL, Modifier.weight(1f)) {
                    vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(ambienteModo = ModoAmbiente.SOL) }
                }
                OpcionModo("🎨", "Un solo tema", "Todo el día igual", a.ambienteModo == ModoAmbiente.FIJO, Modifier.weight(1f)) {
                    vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(ambienteModo = ModoAmbiente.FIJO) }
                }
            }
            Spacer(Modifier.height(16.dp))
            when (a.ambienteModo) {
                ModoAmbiente.FIJO -> {
                    FilaMomento("🎨", "Todo el día", null, Ambiente.paleta(a, a.ambienteFijo), alHora = null) { eligiendoFijo = true }
                }
                else -> {
                    val cal = Calendar.getInstance()
                    val (m, t, n) = Ambiente.limites(a, cal)
                    if (a.ambienteModo == ModoAmbiente.SOL) {
                        val (sale, pone) = Ambiente.sol(Ambiente.ciudad(a.ciudadSol), cal)
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Jc.Cristal)
                                .clickable { ciudades = true }.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("📍", fontSize = 22.sp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(a.ciudadSol, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
                                Text("Hoy sale el sol a las ${Ambiente.hora(sale)} y se mete a las ${Ambiente.hora(pone)}", fontSize = 13.sp, color = Jc.TextoSuave)
                            }
                            Text("Cambiar", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Jc.Oro)
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    val editable = a.ambienteModo == ModoAmbiente.HORARIO
                    fun pedirHora(actual: Int, poner: (Int) -> Unit) {
                        android.app.TimePickerDialog(ctx, { _, h, mm -> poner(h * 60 + mm) }, actual / 60, actual % 60, false).show()
                    }
                    FilaMomento(Momento.MANANA.emoji, "Mañana" + (if (editable) " · hasta las " + Ambiente.hora(Ambiente.hastaDe(a, a.horaManana)) else ""), "Desde las " + Ambiente.hora(m), Ambiente.paleta(a, a.ambienteManana),
                        alHora = if (editable) ({ pedirHora(a.horaManana) { v -> vm.cambiarAjustes { it.copy(horaManana = v) } } }) else null) { eligiendo = Momento.MANANA }
                    Spacer(Modifier.height(10.dp))
                    FilaMomento(Momento.TARDE.emoji, "Tarde" + (if (editable) " · hasta las " + Ambiente.hora(Ambiente.hastaDe(a, a.horaTarde)) else ""), "Desde las " + Ambiente.hora(t), Ambiente.paleta(a, a.ambienteTarde),
                        alHora = if (editable) ({ pedirHora(a.horaTarde) { v -> vm.cambiarAjustes { it.copy(horaTarde = v) } } }) else null) { eligiendo = Momento.TARDE }
                    Spacer(Modifier.height(10.dp))
                    FilaMomento(Momento.NOCHE.emoji, "Noche" + (if (editable) " · hasta las " + Ambiente.hora(Ambiente.hastaDe(a, a.horaNoche)) else ""), "Desde las " + Ambiente.hora(n), Ambiente.paleta(a, a.ambienteNoche),
                        alHora = if (editable) ({ pedirHora(a.horaNoche) { v -> vm.cambiarAjustes { it.copy(horaNoche = v) } } }) else null) { eligiendo = Momento.NOCHE }
                    // ── horarios que agregas tú ──
                    if (editable) a.horariosExtra.sortedBy { it.first }.forEach { (min, id) ->
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) {
                                FilaMomento("⏰", "Tu horario · hasta las " + Ambiente.hora(Ambiente.hastaDe(a, min)), "Desde las " + Ambiente.hora(min), Ambiente.paleta(a, id),
                                    alHora = { pedirHora(min) { v -> vm.cambiarAjustes { aj -> aj.copy(horariosExtra = aj.horariosExtra.map { if (it.first == min && it.second == id) v to id else it }) } } }) { eligiendoExtra = min to id }
                            }
                            Box(Modifier.padding(start = 6.dp).size(40.dp).clip(CircleShape).background(Jc.Cristal).clickable {
                                vm.cambiarAjustes { aj -> aj.copy(horariosExtra = aj.horariosExtra.filterNot { it.first == min && it.second == id }) }
                            }, contentAlignment = Alignment.Center) { Text("✕", fontSize = 18.sp, color = Jc.TextoSuave) }
                        }
                    }
                    if (editable && a.horariosExtra.size < 9) {
                        Spacer(Modifier.height(10.dp))
                        BotonBorde("➕ Agregar otro horario", null, Modifier.fillMaxWidth()) {
                            // reloj sencillo: escoges desde qué hora; dura hasta el siguiente horario
                            val sugerida = ((Ambiente.minutoAhora() / 60 + 1) % 24) * 60
                            pedirHora(sugerida) { v ->
                                if (Ambiente.horarios(a).any { it.first == v }) vm.aviso("Ya hay un horario que empieza a esa hora.")
                                else { vm.cambiarAjustes { aj -> aj.copy(horariosExtra = aj.horariosExtra + (v to "coco_loco")) }; eligiendoExtra = v to "coco_loco" }
                            }
                        }
                    }
                    if (editable) Text("Toca la hora para cambiarla y el tema para elegir otro. Cada horario dura hasta que empieza el siguiente.", fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }

        // ───────── Ajustes finos ─────────
        Bloque("Ajustes finos", null) {
            Etiqueta("Qué tan vivo se ve el cielo de arriba", "${(a.intensidadAmbiente * 100).roundToInt()} %")
            DeslizadorOro(a.intensidadAmbiente, .2f..1f, pasos = 16) { v -> vm.cambiarAjustes { it.copy(intensidadAmbiente = v) } }
            if (a.ambienteModo != ModoAmbiente.FIJO) {
                Spacer(Modifier.height(6.dp))
                Etiqueta("Cambio de un momento a otro", if (a.transicionMin == 0) "De golpe" else "Poco a poco en ${a.transicionMin} min")
                DeslizadorOro(a.transicionMin.toFloat(), 0f..90f, pasos = 9) { v -> vm.cambiarAjustes { it.copy(transicionMin = v.roundToInt()) } }
            }
            Spacer(Modifier.height(8.dp))
            FilaInterruptor(
                "Botones del color del ambiente",
                if (a.acentoAmbiente) "Botones, barras y detalles cambian con la hora." else "Usan tu color de acento fijo (en Ajustes → Apariencia).",
                a.acentoAmbiente,
            ) { v -> vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(acentoAmbiente = v) } }
        }

        // ───────── Mis temas ─────────
        Bloque("Mis temas", "Crea los tuyos con la rueda de color.") {
            if (a.temasPropios.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    a.temasPropios.forEach { p ->
                        MiniaturaPaleta(p, false, Modifier.width(132.dp)) { editando = p }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            BotonOro("Crear mi propio tema", Icons.Rounded.AutoAwesome, Modifier.fillMaxWidth()) { creando = true }
        }

        // ───────── Neón de las carpetas ─────────
        Bloque("Neón de las carpetas", "Un contorno que brilla alrededor de cada carpeta.") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp)) {
                CarpetaMuestra("🔥", "Para el gimnasio", Color(0xFFB8264A), Modifier.weight(1f))
                CarpetaMuestra("🎺", "Banda MS", Color(0xFF1F6B4A), Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChipElegir("Apagado", a.neonModo == Neon.APAGADO, Modifier.weight(1f)) { vm.cambiarAjustes { it.copy(neonModo = Neon.APAGADO) } }
                ChipElegir("Del ambiente", a.neonModo == Neon.AMBIENTE, Modifier.weight(1f)) { vm.cambiarAjustes { it.copy(neonModo = Neon.AMBIENTE) } }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChipElegir("Un color", a.neonModo == Neon.UN_COLOR, Modifier.weight(1f)) { vm.cambiarAjustes { it.copy(neonModo = Neon.UN_COLOR) } }
                ChipElegir("Varios colores", a.neonModo == Neon.VARIOS, Modifier.weight(1f)) { vm.cambiarAjustes { it.copy(neonModo = Neon.VARIOS) } }
            }
            if (a.neonModo == Neon.AMBIENTE) Text("Toma los colores de neón del tema de cada hora.", fontSize = 12.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 8.dp))
            if (a.neonModo == Neon.UN_COLOR || a.neonModo == Neon.VARIOS) {
                Spacer(Modifier.height(14.dp))
                Etiqueta(if (a.neonModo == Neon.UN_COLOR) "Tu color" else "Tus colores (hasta 6)", null)
                val lista = if (a.neonModo == Neon.UN_COLOR) a.neonColores.take(1) else a.neonColores
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    lista.forEachIndexed { i, c ->
                        Box {
                            Muestra(c, 46) { colorNeon = i }
                            if (a.neonModo == Neon.VARIOS && lista.size > 2) {
                                Box(
                                    Modifier.align(Alignment.TopEnd).size(20.dp).clip(CircleShape).background(Jc.Fondo)
                                        .border(1.dp, Color.White.copy(alpha = .3f), CircleShape)
                                        .clickable { vm.cambiarAjustes { it.copy(neonColores = it.neonColores.filterIndexed { k, _ -> k != i }) } },
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Icons.Rounded.Close, "Quitar color", tint = Jc.Texto, modifier = Modifier.size(13.dp)) }
                            }
                        }
                    }
                    if (a.neonModo == Neon.VARIOS && lista.size < 6) {
                        Box(
                            Modifier.size(46.dp).clip(CircleShape).background(Jc.Cristal).border(1.dp, Jc.Linea, CircleShape).clickable { colorNeon = -2 },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Add, "Agregar color", tint = Jc.Oro) }
                    }
                }
                if (a.neonModo == Neon.VARIOS) {
                    Spacer(Modifier.height(12.dp))
                    Etiqueta("Combinaciones listas", null)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        combosNeon.forEach { (nombre, cols) ->
                            Column(
                                Modifier.clip(RoundedCornerShape(14.dp)).background(Jc.Cristal)
                                    .clickable { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(neonColores = cols) } }.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(Modifier.width(70.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Brush.horizontalGradient(cols.map { Color(it) })))
                                Text(nombre, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            }
            if (a.neonModo != Neon.APAGADO) {
                Spacer(Modifier.height(14.dp))
                Etiqueta("Grosor", "%.1f".format(a.neonGrosor))
                DeslizadorOro(a.neonGrosor, 1f..6f, pasos = 10) { v -> vm.cambiarAjustes { it.copy(neonGrosor = v) } }
                Etiqueta("Resplandor", "${(a.neonBrillo * 100).roundToInt()} %")
                DeslizadorOro(a.neonBrillo, 0f..1f, pasos = 10) { v -> vm.cambiarAjustes { it.copy(neonBrillo = v) } }
                FilaInterruptor("Con movimiento", "Los colores giran alrededor y el brillo late suavecito. Gasta un poco más de batería.", a.neonMovimiento) { v ->
                    vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(neonMovimiento = v) }
                }
            }
        }
        Text(
            "🥥 Cocoteando ATM", fontSize = 12.sp, color = Jc.TextoSuave.copy(alpha = .7f),
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp), textAlign = TextAlign.Center,
        )
    }

    // ───────── Ventanas ─────────
    eligiendo?.let { mom ->
        val actual = when (mom) { Momento.MANANA -> a.ambienteManana; Momento.TARDE -> a.ambienteTarde; Momento.NOCHE -> a.ambienteNoche }
        HojaElegirTema("Tema de la ${mom.nombre.lowercase()} ${mom.emoji}", actual, a, alCrear = { eligiendo = null; creando = true }, alCerrar = { eligiendo = null; Jc.vistaPrevia(null) }) { p ->
            vm.cambiarAjustes {
                when (mom) {
                    Momento.MANANA -> it.copy(ambienteManana = p.id)
                    Momento.TARDE -> it.copy(ambienteTarde = p.id)
                    Momento.NOCHE -> it.copy(ambienteNoche = p.id)
                }
            }
        }
    }
    eligiendoExtra?.let { (min, id) ->
        HojaElegirTema("Tema desde las ${Ambiente.hora(min)} ⏰", id, a, alCrear = { eligiendoExtra = null; creando = true }, alCerrar = { eligiendoExtra = null; Jc.vistaPrevia(null) }) { p ->
            vm.cambiarAjustes { aj -> aj.copy(horariosExtra = aj.horariosExtra.map { if (it.first == min) min to p.id else it }) }
            eligiendoExtra = min to p.id
        }
    }
    if (eligiendoFijo) HojaElegirTema("Tu tema de todo el día", a.ambienteFijo, a, alCrear = { eligiendoFijo = false; creando = true }, alCerrar = { eligiendoFijo = false; Jc.vistaPrevia(null) }) { p ->
        vm.cambiarAjustes { it.copy(ambienteFijo = p.id) }
    }
    if (creando || editando != null) EditorTema(editando, a, vm) { creando = false; editando = null }
    if (ciudades) AlertDialog(
        onDismissRequest = { ciudades = false },
        containerColor = Jc.Fondo2,
        title = { Text("¿En qué ciudad estás?", fontSize = 20.sp, color = Jc.Texto) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(Ambiente.ciudades) { c ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable { vm.cambiarAjustes { it.copy(ciudadSol = c.nombre) }; ciudades = false }.padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(c.nombre, fontSize = 17.sp, color = Jc.Texto, modifier = Modifier.weight(1f))
                        if (c.nombre == a.ciudadSol) Icon(Icons.Rounded.Check, null, tint = Jc.Oro)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { ciudades = false }) { Text("Cerrar", color = Jc.Oro, fontSize = 16.sp) } },
    )
    if (colorNeon != -1) {
        val i = colorNeon
        val inicial = a.neonColores.getOrNull(i) ?: Jc.paleta.acento
        DialogoColor("Color del neón", inicial, a.coloresRecientes, { colorNeon = -1 }) { c ->
            vm.recordarColor(c)
            vm.cambiarAjustes { aj ->
                val l = aj.neonColores.toMutableList()
                if (i in l.indices) l[i] = c else l.add(c)
                aj.copy(neonColores = l.take(6))
            }
            colorNeon = -1
        }
    }
}

// ───────────────────────── piezas ─────────────────────────

@Composable
private fun Bloque(titulo: String, subtitulo: String?, contenido: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 14.dp, vertical = 7.dp).fillMaxWidth().cristal(RoundedCornerShape(24.dp)).background(Jc.Fondo.copy(alpha = .55f), RoundedCornerShape(24.dp)).padding(18.dp)) {
        Text(titulo, fontFamily = Titulos, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
        if (subtitulo != null) Text(subtitulo, fontSize = 13.sp, color = Jc.TextoSuave)
        Spacer(Modifier.height(14.dp))
        contenido()
    }
}

@Composable
private fun Etiqueta(t: String, valor: String?) {
    Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(t, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro, modifier = Modifier.weight(1f))
        if (valor != null) Text(valor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
    }
}

@Composable
private fun Muestra(c: Long, tam: Int, onClick: () -> Unit) {
    Box(
        Modifier.size(tam.dp).clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(c), Color(c).copy(alpha = .7f))))
            .border(2.dp, Color.White.copy(alpha = .35f), CircleShape)
            .clickable(onClick = onClick),
    )
}

@Composable
private fun OpcionModo(emoji: String, titulo: String, detalle: String, elegido: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val forma = RoundedCornerShape(18.dp)
    Column(
        modifier.heightIn(min = 112.dp).clip(forma)
            .background(if (elegido) Brush.verticalGradient(listOf(Jc.Oro.copy(alpha = .45f), Jc.Oro.copy(alpha = .12f))) else Brush.linearGradient(listOf(Jc.Cristal, Jc.Cristal)))
            .border(if (elegido) 2.dp else 1.dp, if (elegido) Jc.Oro else Jc.BordeCristal, forma)
            .clickable(onClick = onClick).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(emoji, fontSize = 26.sp)
        Text(titulo, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, textAlign = TextAlign.Center, lineHeight = 17.sp)
        Text(detalle, fontSize = 11.sp, color = Jc.TextoSuave, textAlign = TextAlign.Center, lineHeight = 14.sp)
    }
}

@Composable
private fun FilaMomento(emoji: String, titulo: String, desde: String?, p: Paleta, alHora: (() -> Unit)?, alTema: () -> Unit) {
    val forma = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().clip(forma)
            .background(Brush.horizontalGradient(listOf(Color(p.cielo[0]), Color(p.cielo[1]), Color(p.cielo[2]).copy(alpha = .8f))))
            .border(1.dp, Color.White.copy(alpha = .2f), forma)
            .clickable(onClick = alTema).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(emoji, fontSize = 28.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = .85f))
            Text("${p.emoji} ${p.nombre}", fontSize = 17.sp, lineHeight = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (desde != null) {
            Box(
                Modifier.clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = .35f))
                    .then(if (alHora != null) Modifier.clickable(onClick = alHora) else Modifier)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) { Text(desde.removePrefix("Desde las "), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White) }
        }
    }
}

/** La barra de 24 horas con los colores de cada momento y el sol/luna de ahorita. */
@Composable
private fun LineaDelDia(a: Ajustes, ahora: Int, visto: Int?) {
    val cal = remember(a) { Calendar.getInstance() }
    val colores = remember(a) { List(96) { i -> Ambiente.paletaEn(a, i * 15, cal).let { p -> Ambiente.mezclar(p.cielo[0], p.cielo[1], .5f) } } }
    Canvas(Modifier.fillMaxWidth().height(34.dp)) {
        val alto = 18.dp.toPx(); val y = (size.height - alto) / 2
        val w = size.width / colores.size
        clipRect {
            colores.forEachIndexed { i, c -> drawRect(Color(c), Offset(i * w, y), Size(w + 1f, alto)) }
        }
        drawRoundRect(Color.White.copy(alpha = .25f), Offset(0f, y), Size(size.width, alto), CornerRadius(alto / 2), style = Stroke(1.dp.toPx()))
        fun marca(min: Int, color: Color, r: Float) {
            val x = min / 1440f * size.width
            drawCircle(Color.Black.copy(alpha = .35f), r + 3.dp.toPx(), Offset(x, size.height / 2))
            drawCircle(color, r, Offset(x, size.height / 2))
        }
        marca(ahora, Color.White, 8.dp.toPx())
        if (visto != null) marca(visto, Jc.Oro, 10.dp.toPx())
    }
}

/** Miniatura de un tema: cielo, una carpeta con su neón y un botón con su acento. */
@Composable
fun MiniaturaPaleta(p: Paleta, elegida: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val forma = RoundedCornerShape(18.dp)
    Column(modifier) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(.78f).clip(forma)
                .border(if (elegida) 3.dp else 1.dp, if (elegida) Color.White else Color.White.copy(alpha = .15f), forma)
                .clickable(onClick = onClick),
        ) {
            Canvas(Modifier.fillMaxSize()) { dibujarMiniatura(p) }
            if (elegida) Box(
                Modifier.align(Alignment.TopEnd).padding(8.dp).size(26.dp).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Check, null, tint = Color.Black, modifier = Modifier.size(18.dp)) }
            Text(p.emoji, fontSize = 22.sp, modifier = Modifier.align(Alignment.TopStart).padding(8.dp))
        }
        Text(p.nombre, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, maxLines = 2, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp, start = 2.dp))
    }
}

private fun DrawScope.dibujarMiniatura(p: Paleta) {
    val fondo = Color(Ambiente.mezclar(0xFF0C0B0A, p.cielo[1], .09f))
    fun mix(c: Long, k: Float) = Color(Ambiente.mezclar(Ambiente.mezclar(0xFF0C0B0A, p.cielo[1], .09f), c, k))
    drawRect(
        Brush.verticalGradient(
            0f to mix(p.cielo[0], .8f), .2f to mix(p.cielo[1], .62f), .42f to mix(p.cielo[2], .3f), .7f to fondo, 1f to fondo,
        ),
    )
    // dos carpetas con neón
    val m = size.width * .1f
    val cw = (size.width - m * 3) / 2; val ch = cw * 1.05f; val y = size.height * .4f
    val neon = p.neon.map { Color(it) }
    for (k in 0..1) {
        val x = m + k * (cw + m)
        translate(x, y) {
            drawRoundRect(Color(p.cielo[k + 1]).copy(alpha = .75f), Offset.Zero, Size(cw, ch), CornerRadius(cw * .18f))
            dibujarNeon(cw * .18f, neon, 1.6f, .8f, 40f * k, 1f, Size(cw, ch))
        }
    }
    // botón de acento
    val bh = size.height * .085f
    drawRoundRect(Color(p.acento), Offset(m, size.height - bh - m * .9f), Size(size.width - 2 * m, bh), CornerRadius(bh / 2))
}

@Composable
private fun CarpetaMuestra(emoji: String, nombre: String, color: Color, modifier: Modifier) {
    val forma = RoundedCornerShape(22.dp)
    Box(
        modifier.aspectRatio(1.05f).contornoNeon(22.dp).clip(forma)
            .background(Brush.linearGradient(listOf(color, color.copy(alpha = .4f), Jc.Fondo2))),
    ) {
        Text(emoji, fontSize = 38.sp, modifier = Modifier.align(Alignment.Center).padding(bottom = 22.dp))
        Text(nombre, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.align(Alignment.BottomStart).padding(12.dp))
    }
}

/** Hoja para elegir un tema, con grupos y vista previa en vivo de toda la app. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HojaElegirTema(titulo: String, elegidoId: String, a: Ajustes, alCrear: () -> Unit, alCerrar: () -> Unit, alElegir: (Paleta) -> Unit) {
    val estado = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val vibrar = LocalVibrar.current
    var grupo by remember { mutableStateOf("Todos") }
    var elegido by remember { mutableStateOf(elegidoId) }
    val grupos = listOf("Todos") + Ambiente.grupos + (if (a.temasPropios.isNotEmpty()) listOf("Mis temas") else emptyList())
    val lista = Ambiente.todas(a).filter { grupo == "Todos" || it.grupo == grupo }
    ModalBottomSheet(onDismissRequest = alCerrar, sheetState = estado, containerColor = Jc.Fondo2) {
        Column(Modifier.fillMaxHeight(.92f).padding(horizontal = 16.dp)) {
            Text(titulo, fontFamily = Titulos, fontSize = 21.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
            Text("Toca uno y mira cómo se pinta toda la app.", fontSize = 13.sp, color = Jc.TextoSuave)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                grupos.forEach { g -> ChipElegir(g, g == grupo, Modifier.padding(horizontal = 0.dp).width(if (g.length > 9) 130.dp else 96.dp)) { grupo = g } }
            }
            Spacer(Modifier.height(10.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(104.dp),
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 30.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(
                        Modifier.fillMaxWidth().aspectRatio(.78f).clip(RoundedCornerShape(18.dp)).background(Jc.Cristal)
                            .border(1.dp, Jc.Linea, RoundedCornerShape(18.dp)).clickable(onClick = alCrear),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = Jc.Oro, modifier = Modifier.size(34.dp))
                        Text("Crear el mío", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, textAlign = TextAlign.Center)
                    }
                }
                items(lista, key = { it.id }) { p ->
                    MiniaturaPaleta(p, p.id == elegido, Modifier.fillMaxWidth()) {
                        vibrar(Toque.LIGERO); elegido = p.id; Jc.vistaPrevia(p); alElegir(p)
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(4.dp)) }
            }
        }
    }
}

/** Crear o editar un tema propio con la rueda de color. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorTema(inicial: Paleta?, a: Ajustes, vm: AppViewModel, alCerrar: () -> Unit) {
    val vibrar = LocalVibrar.current
    val base = inicial ?: Jc.paleta
    var nombre by remember { mutableStateOf(inicial?.nombre ?: "") }
    var emoji by remember { mutableStateOf(inicial?.emoji ?: "🎨") }
    var cielo by remember { mutableStateOf(base.cielo) }
    var acento by remember { mutableStateOf(base.acento) }
    var neon by remember { mutableStateOf(base.neon) }
    var editandoColor by remember { mutableStateOf<String?>(null) }   // "c0".."c2", "ac", "n0".."n3", "n+"
    var borrar by remember { mutableStateOf(false) }
    val vista = Paleta(inicial?.id ?: "nuevo", nombre.ifBlank { "Mi tema" }, emoji, cielo, acento, neon, propia = true)

    fun alAzar() {
        val r = java.util.Random()
        val h = r.nextInt(360).toFloat()
        val oscuro = r.nextBoolean()
        fun hsv(hh: Float, s: Float, v: Float) = android.graphics.Color.HSVToColor(floatArrayOf((hh + 360f) % 360f, s, v)).toLong() and 0xFFFFFFFFL
        val salto = 20f + r.nextInt(40)
        cielo = listOf(hsv(h, .85f, if (oscuro) .35f else .78f), hsv(h + salto, .75f, if (oscuro) .55f else .9f), hsv(h + salto * 2, .55f, .95f))
        acento = hsv(h + salto, .6f, 1f)
        neon = listOf(hsv(h + 180f, 1f, 1f), hsv(h + salto, 1f, 1f), hsv(h + 90f, .9f, 1f))
        vibrar(Toque.FUERTE)
    }

    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            Modifier.fillMaxSize().background(Jc.Fondo2).windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState()).padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (inicial == null) "Crear mi tema" else "Editar mi tema", fontFamily = Titulos, fontSize = 23.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, modifier = Modifier.weight(1f))
                IconButton(onClick = alCerrar) { Icon(Icons.Rounded.Close, "Cerrar", tint = Jc.Texto) }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Top) {
                MiniaturaPaleta(vista, false, Modifier.width(150.dp)) {}
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    BotonBorde("Sorpréndeme", Icons.Rounded.Casino, Modifier.fillMaxWidth()) { alAzar() }
                    Spacer(Modifier.height(8.dp))
                    Text("Combina colores al azar que se ven bien juntos. Tócalo las veces que quieras.", fontSize = 12.sp, lineHeight = 16.sp, color = Jc.TextoSuave)
                }
            }
            Spacer(Modifier.height(16.dp))
            CampoTexto(nombre, { nombre = it.take(28) }, "Nombre de tu tema")
            Spacer(Modifier.height(14.dp))
            Etiqueta("Su emoji", null)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                emojisTema.forEach { e ->
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (e == emoji) Jc.Oro.copy(alpha = .35f) else Jc.Cristal)
                            .border(1.dp, if (e == emoji) Jc.Oro else Color.Transparent, RoundedCornerShape(12.dp))
                            .clickable { emoji = e },
                        contentAlignment = Alignment.Center,
                    ) { Text(e, fontSize = 22.sp) }
                }
            }
            Spacer(Modifier.height(16.dp))
            Etiqueta("El cielo de arriba (3 colores)", null)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                cielo.forEachIndexed { i, c -> Muestra(c, 52) { editandoColor = "c$i" } }
            }
            Spacer(Modifier.height(16.dp))
            Etiqueta("Botones y detalles", null)
            Muestra(acento, 52) { editandoColor = "ac" }
            Spacer(Modifier.height(16.dp))
            Etiqueta("Neón de las carpetas", null)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                neon.forEachIndexed { i, c -> Muestra(c, 46) { editandoColor = "n$i" } }
                if (neon.size < 4) Box(
                    Modifier.size(46.dp).clip(CircleShape).background(Jc.Cristal).border(1.dp, Jc.Linea, CircleShape).clickable { editandoColor = "n+" },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Add, "Agregar color", tint = Jc.Oro) }
                if (neon.size > 1) Box(
                    Modifier.size(46.dp).clip(CircleShape).background(Jc.Cristal).clickable { neon = neon.dropLast(1) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Close, "Quitar el último", tint = Jc.TextoSuave) }
            }
            Spacer(Modifier.height(22.dp))
            BotonOro(if (inicial == null) "Guardar mi tema" else "Guardar cambios", Icons.Rounded.Check, Modifier.fillMaxWidth()) {
                vm.guardarTema(vista.copy(nombre = nombre.ifBlank { "Mi tema" }))
                alCerrar()
            }
            if (inicial != null) {
                Spacer(Modifier.height(10.dp))
                BotonBorde("Borrar este tema", Icons.Rounded.Delete, Modifier.fillMaxWidth()) { borrar = true }
            }
        }
    }
    editandoColor?.let { cual ->
        val ini = when {
            cual.startsWith("c") -> cielo[cual.drop(1).toInt()]
            cual == "ac" -> acento
            cual == "n+" -> neon.last()
            else -> neon[cual.drop(1).toInt()]
        }
        DialogoColor("Elige el color", ini, a.coloresRecientes, { editandoColor = null }) { c ->
            vm.recordarColor(c)
            when {
                cual.startsWith("c") -> cielo = cielo.toMutableList().also { it[cual.drop(1).toInt()] = c }
                cual == "ac" -> acento = c
                cual == "n+" -> neon = neon + c
                else -> neon = neon.toMutableList().also { it[cual.drop(1).toInt()] = c }
            }
            editandoColor = null
        }
    }
    if (borrar && inicial != null) AlertDialog(
        onDismissRequest = { borrar = false },
        containerColor = Jc.Fondo2,
        title = { Text("¿Borrar «${inicial.nombre}»?", color = Jc.Texto) },
        text = { Text("Si lo usabas en algún momento del día, se pone el tema de siempre.", color = Jc.TextoSuave) },
        confirmButton = { TextButton(onClick = { vm.borrarTema(inicial.id); borrar = false; alCerrar() }) { Text("Borrar", color = Jc.Rojo, fontSize = 16.sp) } },
        dismissButton = { TextButton(onClick = { borrar = false }) { Text("Cancelar", color = Jc.TextoSuave, fontSize = 16.sp) } },
    )
}

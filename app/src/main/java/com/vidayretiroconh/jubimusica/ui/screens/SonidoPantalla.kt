@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.SettingsInputComponent
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import com.vidayretiroconh.jubimusica.data.AlTerminar
import com.vidayretiroconh.jubimusica.data.Ajustes
import com.vidayretiroconh.jubimusica.data.Presets
import com.vidayretiroconh.jubimusica.playback.AnalizadorAudio
import com.vidayretiroconh.jubimusica.playback.Sonido
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.components.BordeOro
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonOro
import com.vidayretiroconh.jubimusica.ui.components.DeslizadorOro
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.components.cristal
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val ETIQUETAS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

// ───────────────────────── Sonido ─────────────────────────

@Composable
fun HojaSonido(a: Ajustes, vm: AppViewModel) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp)) {
            Text("Sonido", fontFamily = Titulos, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
            Text("Todo se procesa dentro de la app: suena igual en la bocina, audífonos o Bluetooth.", fontSize = 13.sp, color = Jc.TextoSuave)
            Spacer(Modifier.height(14.dp))
            PanelSonido(a, vm)
        }
    }
}

@Composable
fun PanelSonido(a: Ajustes, vm: AppViewModel) {
    val vibrar = LocalVibrar.current
    val ctx = LocalContext.current
    // ── qué está escogido y si se está editando ──
    val elegido = Presets.elegido(a)
    val manualValores = if (a.eqManual.all { it == 0f } && a.eqElegido.isBlank() && elegido == Presets.MANUAL) a.eqBandas else a.eqManual
    var editando by remember { mutableStateOf<String?>(null) }          // nombre del que se edita (no Manual)
    var original by remember { mutableStateOf<List<Float>>(emptyList()) } // cómo estaba antes de editar
    // copia local mientras se arrastra (se oye al instante y se guarda al soltar)
    var bandas by remember(a.eqBandas) { mutableStateOf(a.eqBandas) }
    var pedirNombre by remember { mutableStateOf<List<Float>?>(null) }
    var menuMio by remember { mutableStateOf<String?>(null) }
    val enManual = elegido == Presets.MANUAL && editando == null
    val movible = enManual || editando != null
    fun oir(v: List<Float>) = Sonido.poner(v.toFloatArray(), a.refuerzoGraves, a.espacio, a.volumenParejo, a.eqEncendido)
    fun escoger(n: String, v: List<Float>) {
        vibrar(Toque.LIGERO)
        if (editando != null) vm.aviso("Dejé «$editando» como estaba (no guardaste los cambios).")
        editando = null; bandas = v
        vm.cambiarAjustes { it.copy(eqBandas = v, eqElegido = n, eqEncendido = true) }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.GraphicEq, null, tint = Jc.OroClaro, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text("Ecualizador de 10 bandas", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
            Text(
                if (!a.eqEncendido) "Apagado (sonido original)" else if (editando != null) "Editando «$editando»" else if (enManual) "Manual · muévelo con el dedo" else "$elegido · toca «Editar» para moverlo",
                fontSize = 13.sp, color = Jc.TextoSuave,
            )
        }
        Switch(
            a.eqEncendido, { v -> vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(eqEncendido = v) } },
            colors = SwitchDefaults.colors(checkedThumbColor = Jc.sobre(Jc.Oro), checkedTrackColor = Jc.Oro, uncheckedTrackColor = Jc.Tarjeta2),
        )
    }
    Spacer(Modifier.height(10.dp))
    BotonComparar(a.eqEncendido)
    Spacer(Modifier.height(10.dp))
    EditorEcualizador(
        bandas, encendido = a.eqEncendido, bloqueado = !movible,
        alMover = { nb -> bandas = nb; oir(nb) },
        alSoltar = {
            if (enManual) vm.cambiarAjustes { it.copy(eqBandas = bandas, eqManual = bandas, eqElegido = Presets.MANUAL) }
            else vm.cambiarAjustes { it.copy(eqBandas = bandas) }
        },
        alTocarBloqueado = { vibrar(Toque.TOPE); vm.aviso("Para moverlo, escoge «Manual» o toca «Editar». Así no se mueve por error.") },
    )

    // ── barra de edición (solo mientras editas) ──
    if (editando != null) {
        val nombreEd = editando!!
        val esMio = a.misSonidos.containsKey(nombreEd)
        Column(
            Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Jc.Oro.copy(alpha = .14f))
                .border(1.dp, Jc.Oro.copy(alpha = .5f), RoundedCornerShape(18.dp)).padding(12.dp),
        ) {
            Text("✏️ Editando «$nombreEd»", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
            Spacer(Modifier.height(8.dp))
            BotonMantener("👂 Mantén para oír cómo estaba", Modifier.fillMaxWidth(), alApretar = { oir(original) }, alSoltar = { oir(bandas) })
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonBorde("Restablecer", Icons.Rounded.Restore, Modifier.weight(1f)) {
                    vibrar(Toque.CLIC); bandas = original; oir(original); vm.cambiarAjustes { it.copy(eqBandas = original) }
                }
                BotonBorde("Cancelar", null, Modifier.weight(1f)) {
                    vibrar(Toque.CLIC); bandas = original; editando = null; vm.cambiarAjustes { it.copy(eqBandas = original) }
                }
            }
            Spacer(Modifier.height(8.dp))
            val guardarMio: @Composable (Modifier) -> Unit = { m ->
                BotonOro("Guardar «$nombreEd»", Icons.Rounded.Check, m) {
                    vibrar(Toque.EXITO); val v = bandas
                    vm.cambiarAjustes { it.copy(misSonidos = it.misSonidos + (nombreEd to v), eqBandas = v, eqElegido = nombreEd) }
                    editando = null; vm.aviso("«$nombreEd» guardado.")
                }
            }
            val guardarNuevo: @Composable (Modifier) -> Unit = { m -> BotonOro("Guardar como nuevo", Icons.Rounded.SaveAlt, m) { pedirNombre = bandas } }
            ParDeBotones(if (esMio) guardarMio else null, guardarNuevo)
        }
    } else if (a.eqEncendido) {
        Spacer(Modifier.height(10.dp))
        if (!enManual) BotonBorde("✏️ Editar «$elegido»", null, Modifier.fillMaxWidth()) {
            vibrar(Toque.CLIC); original = Presets.valoresDe(elegido, a) ?: bandas; bandas = original; editando = elegido
        } else {
            val restablecer: @Composable (Modifier) -> Unit = { m ->
                BotonBorde("Restablecer (plano)", Icons.Rounded.Restore, m) {
                    vibrar(Toque.CLIC); val cero = List(10) { 0f }; bandas = cero
                    vm.cambiarAjustes { it.copy(eqBandas = cero, eqManual = cero, eqElegido = Presets.MANUAL) }
                }
            }
            val guardarNuevo: @Composable (Modifier) -> Unit = { m -> BotonBorde("Guardar como nuevo", Icons.Rounded.SaveAlt, m) { pedirNombre = bandas } }
            ParDeBotones(restablecer, guardarNuevo)
        }
    }

    // ── los sonidos: Manual primero, luego los tuyos (máximo 10) y los de la app ──
    Spacer(Modifier.height(10.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 8.dp)) {
        val todos = listOf(Presets.MANUAL to manualValores) + a.misSonidos.entries.map { it.key to it.value } + Presets.lista
        items(todos, key = { it.first }) { (n, v) ->
            val esEste = n == (editando ?: elegido)
            val esMio = a.misSonidos.containsKey(n)
            val forma = RoundedCornerShape(14.dp)
            Column(
                Modifier.width(112.dp).clip(forma).background(if (esEste) Jc.Oro.copy(alpha = .16f) else Jc.Cristal)
                    .border(if (esEste) 1.5.dp else 1.dp, if (esEste) BordeOro else Brush.linearGradient(listOf(Jc.BordeCristal, Jc.BordeCristal)), forma)
                    .combinedClickable(onLongClick = if (esMio) ({ vibrar(Toque.CLIC); menuMio = n }) else null) { escoger(n, v) }
                    .padding(8.dp),
            ) {
                if (n == Presets.MANUAL) Text("✋", fontSize = 20.sp, modifier = Modifier.height(26.dp)) else MiniCurva(v, esEste)
                Spacer(Modifier.height(4.dp))
                Text(if (esMio) "⭐ $n" else n, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, color = if (esEste) Jc.OroClaro else Jc.Texto, maxLines = 2)
            }
        }
    }
    Text(
        "«Manual» es el único que se mueve con el dedo. Los demás se mueven con «Editar». Tuyos: ${a.misSonidos.size} de ${Presets.MAXIMO_MIOS} (mantén presionado uno tuyo para cambiarle el nombre o borrarlo).",
        fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp),
    )

    pedirNombre?.let { valores ->
        if (a.misSonidos.size >= Presets.MAXIMO_MIOS) {
            DialogoConfirmar("Ya tienes ${Presets.MAXIMO_MIOS} sonidos tuyos", "Para guardar otro, borra uno de los tuyos (mantenlo presionado → Borrar).", "Entendido", { pedirNombre = null }) { pedirNombre = null }
        } else DialogoNombreSonido("Mi sonido ${a.misSonidos.size + 1}", a.misSonidos.keys + Presets.lista.map { it.first } + Presets.MANUAL, { pedirNombre = null }) { nombre ->
            vibrar(Toque.EXITO)
            vm.cambiarAjustes { it.copy(misSonidos = it.misSonidos + (nombre to valores), eqBandas = valores, eqElegido = nombre) }
            editando = null; pedirNombre = null; bandas = valores
            vm.aviso("Guardado como «$nombre».")
        }
    }
    menuMio?.let { n ->
        var renombrar by remember { mutableStateOf(false) }
        if (renombrar) DialogoNombreSonido(n, a.misSonidos.keys - n + Presets.lista.map { it.first } + Presets.MANUAL, { menuMio = null }) { nuevo ->
            vm.cambiarAjustes { aj ->
                val m = LinkedHashMap<String, List<Float>>(); aj.misSonidos.forEach { (k, v) -> m[if (k == n) nuevo else k] = v }
                aj.copy(misSonidos = m, eqElegido = if (aj.eqElegido == n) nuevo else aj.eqElegido)
            }
            menuMio = null
        } else androidx.compose.material3.AlertDialog(
            onDismissRequest = { menuMio = null }, containerColor = Jc.Fondo2,
            title = { Text("⭐ $n", color = Jc.Texto) },
            text = { Text("¿Qué quieres hacer con este sonido tuyo?", color = Jc.TextoSuave) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { renombrar = true }) { Text("Cambiar nombre", color = Jc.Oro) } },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = {
                    vm.cambiarAjustes { it.copy(misSonidos = it.misSonidos - n, eqElegido = if (it.eqElegido == n) Presets.MANUAL else it.eqElegido) }
                    menuMio = null; vm.aviso("Borré «$n».")
                }) { Text("Borrar", color = Jc.Rojo) }
            },
        )
    }
    Spacer(Modifier.height(16.dp))
    TituloHoja("Refuerzo de graves: ${(a.refuerzoGraves * 100).roundToInt()} %")
    DeslizadorOro(a.refuerzoGraves, 0f..1f, pasos = 20) { v -> vm.cambiarAjustes { it.copy(refuerzoGraves = v) } }
    Text("Más cuerpo en la tuba, el tololoche y el bajo. Sin distorsión: un limitador profesional cuida cada pico.", fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave)
    Spacer(Modifier.height(12.dp))
    TituloHoja("Espacio: ${(a.espacio * 100).roundToInt()} %")
    DeslizadorOro(a.espacio, 0f..1f, pasos = 20) { v -> vm.cambiarAjustes { it.copy(espacio = v) } }
    Text("Abre el sonido a los lados, como si la banda estuviera alrededor tuyo. Los graves se quedan firmes al centro. Se nota más con audífonos.", fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave)
    Spacer(Modifier.height(12.dp))
    FilaInterruptor("Volumen parejo", "Las canciones grabadas muy bajito o muy fuerte suenan al mismo nivel.", a.volumenParejo) { v ->
        vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(volumenParejo = v) }
    }
    Spacer(Modifier.height(12.dp))
    TituloHoja("Transición entre canciones")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(0 to "Sin", 3 to "3 s", 6 to "6 s", 9 to "9 s", 12 to "12 s").forEach { (s, t) ->
            ChipElegir(t, a.transicionSeg == s, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(transicionSeg = s) } }
        }
    }
    Text(
        if (a.transicionSeg == 0) "Cada canción termina y empieza tal cual." else "Al final de cada canción el volumen baja suave y la siguiente entra igual de suave.",
        fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp),
    )
    Spacer(Modifier.height(16.dp))
    BotonBorde("Efectos de tu Samsung", Icons.Rounded.SettingsInputComponent, Modifier.fillMaxWidth()) {
        vibrar(Toque.CLIC)
        val act = ctx.buscarActivity()
        if (act == null || !vm.abrirEfectosDelSistema(act)) vm.aviso("Tu celular no tiene panel de efectos. En Samsung, Dolby Atmos se prende desde el panel rápido (desliza hacia abajo).")
    }
    Text("Dolby Atmos, Adapt Sound y los del celular. Se suman a los de la app. Consejo: si usas Dolby Atmos, deja el ecualizador de la app en «Plano» o suave.", fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp))
}

/** Mientras lo mantienes presionado suena el original, sin nada de la app: para comparar al instante. */
@Composable
private fun BotonComparar(encendido: Boolean) {
    val vibrar = LocalVibrar.current
    var presionado by remember { mutableStateOf(false) }
    val forma = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(forma)
            .background(if (presionado) Jc.Oro.copy(alpha = .28f) else Jc.Cristal)
            .border(1.dp, if (presionado) Jc.Oro else Jc.BordeCristal, forma)
            .pointerInput(encendido) {
                detectTapGestures(onPress = {
                    presionado = true; vibrar(Toque.LIGERO)
                    Sonido.encendido = false
                    try { tryAwaitRelease() } finally {
                        Sonido.encendido = encendido
                        presionado = false
                    }
                })
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (presionado) "👂" else "🎧", fontSize = 22.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(if (presionado) "Escuchando el original…" else "Comparar", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
            Text(if (presionado) "Suelta para volver a tu sonido" else "Mantén presionado para oír la canción sin ajustes", fontSize = 12.sp, color = Jc.TextoSuave)
        }
    }
}

/** Dibujo pequeño de una ecualización (para los botones de presets). */
@Composable
private fun MiniCurva(v: List<Float>, elegido: Boolean) {
    val acento = Jc.Oro
    Canvas(Modifier.fillMaxWidth().height(30.dp)) {
        val w = size.width; val h = size.height
        drawLine(Color.White.copy(alpha = .15f), Offset(0f, h / 2), Offset(w, h / 2), 1f)
        val p = Path()
        v.forEachIndexed { i, g ->
            val x = w * (i + .5f) / v.size; val y = h / 2 - g / 12f * h / 2 * .9f
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        drawPath(p, if (elegido) acento else Color.White.copy(alpha = .6f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
}

/**
 * Ecualizador que se arrastra con el dedo: cada columna es una banda (de +12 a −12 dB).
 * Detrás se ve, en vivo, lo que está sonando.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun EditorEcualizador(
    bandas: List<Float>, encendido: Boolean, alMover: (List<Float>) -> Unit, alSoltar: () -> Unit,
    bloqueado: Boolean = false, alTocarBloqueado: () -> Unit = {},
) {
    val bloqueadoAhora by rememberUpdatedState(bloqueado)
    val avisarBloqueo by rememberUpdatedState(alTocarBloqueado)
    val vibrar = LocalVibrar.current
    val actuales by rememberUpdatedState(bandas)
    val mover by rememberUpdatedState(alMover)
    val soltar by rememberUpdatedState(alSoltar)
    var tocando by remember { mutableIntStateOf(-1) }
    var cuadro by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { cuadro++ } }
    val acento = Jc.Oro
    val claro = Jc.OroClaro
    val alfa = if (encendido) 1f else .35f
    Column {
        Canvas(
            Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(20.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF15161C), Color(0xFF0A0A0D))))
                .border(1.dp, Jc.BordeCristal, RoundedCornerShape(20.dp))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val abajo = awaitFirstDown()
                        if (bloqueadoAhora) {
                            // bloqueado: un toque por error no mueve nada
                            do { val ev = awaitPointerEvent() } while (ev.changes.any { it.pressed })
                            avisarBloqueo()
                            return@awaitEachGesture
                        }
                        fun valor(y: Float): Float {
                            val m = 18.dp.toPx()
                            val f = ((y - m) / (size.height - 2 * m)).coerceIn(0f, 1f)
                            return (Math.round((12f - f * 24f) * 2f) / 2f)
                        }
                        fun columna(x: Float) = (x / size.width * 10).toInt().coerceIn(0, 9)
                        var col = columna(abajo.position.x)
                        tocando = col
                        fun poner(y: Float) {
                            val v = valor(y)
                            if (actuales[col] != v) {
                                vibrar(if (v == 0f || abs(v) >= 12f) Toque.TOPE else Toque.LIGERO)
                                mover(actuales.toMutableList().also { it[col] = v })
                            }
                        }
                        poner(abajo.position.y)
                        do {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.first()
                            col = columna(ch.position.x).also { if (it != tocando) tocando = it }
                            poner(ch.position.y)
                            ch.consume()
                        } while (ev.changes.any { it.pressed })
                        tocando = -1
                        soltar()
                    }
                },
        ) {
            if (cuadro < 0) return@Canvas
            val w = size.width; val h = size.height
            val m = 18.dp.toPx()
            fun y(db: Float) = m + (12f - db) / 24f * (h - 2 * m)
            // espectro en vivo, muy tenue
            val bd = AnalizadorAudio.bandas
            val n = bd.size
            for (i in 0 until n) {
                val v = bd[i]
                val bw = w / n
                drawRect(acento.copy(alpha = .10f + v * .12f), Offset(i * bw + bw * .2f, h - v * h * .85f), Size(bw * .6f, v * h * .85f))
            }
            // rejilla: +12, +6, 0, −6, −12
            listOf(12f, 6f, 0f, -6f, -12f).forEach { db ->
                drawLine(Color.White.copy(alpha = if (db == 0f) .22f else .07f), Offset(0f, y(db)), Offset(w, y(db)), 1.dp.toPx())
            }
            // curva suave entre las 10 bandas
            val pts = bandas.mapIndexed { i, g -> Offset(w * (i + .5f) / 10f, y(g)) }
            val curva = Path().apply {
                moveTo(0f, pts.first().y)
                lineTo(pts.first().x, pts.first().y)
                for (i in 1 until pts.size) {
                    val a0 = pts[i - 1]; val b0 = pts[i]
                    val cx = (a0.x + b0.x) / 2
                    cubicTo(cx, a0.y, cx, b0.y, b0.x, b0.y)
                }
                lineTo(w, pts.last().y)
            }
            val relleno = Path().apply { addPath(curva); lineTo(w, h); lineTo(0f, h); close() }
            drawPath(relleno, Brush.verticalGradient(listOf(acento.copy(alpha = .35f * alfa), Color.Transparent)))
            drawPath(curva, acento.copy(alpha = .25f * alfa), style = Stroke(10.dp.toPx(), cap = StrokeCap.Round))
            drawPath(curva, Brush.horizontalGradient(listOf(acento, claro, acento)), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round), alpha = alfa)
            pts.forEachIndexed { i, p ->
                val activa = i == tocando
                drawLine(Color.White.copy(alpha = .06f), Offset(p.x, m), Offset(p.x, h - m), 1.dp.toPx())
                if (activa) drawCircle(claro.copy(alpha = .25f), 20.dp.toPx(), p)
                drawCircle(Brush.radialGradient(listOf(Color.White, claro, acento), p, 9.dp.toPx()), (if (activa) 9 else 6).dp.toPx(), p, alpha = alfa)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            ETIQUETAS.forEachIndexed { i, t ->
                Text(
                    if (i == tocando) "%+.1f".format(bandas[i]) else t,
                    fontSize = 10.sp, fontWeight = if (i == tocando) FontWeight.Bold else FontWeight.Normal,
                    color = if (i == tocando) Jc.OroClaro else Jc.TextoSuave, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

// ───────────────────────── Temporizador ─────────────────────────

@Composable
fun HojaTemporizador(a: Ajustes, vm: AppViewModel) {
    val vibrar = LocalVibrar.current
    val dormirEn by vm.dormirEn.collectAsState()
    val canciones by vm.dormirCanciones.collectAsState()
    var min by remember { mutableIntStateOf(20) }
    var seg by remember { mutableIntStateOf(0) }
    var ahora by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { ahora = (System.currentTimeMillis() / 1000).toFloat() } }
    val hora = SimpleDateFormat("h:mm a", Locale("es", "MX"))
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 620.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bedtime, null, tint = Jc.OroClaro, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text("Temporizador para dormir", fontFamily = Titulos, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
            }
            Spacer(Modifier.height(12.dp))
            // ── Activo ──
            dormirEn?.let { fin ->
                if (ahora < 0f) Unit
                val falta = (fin - System.currentTimeMillis()).coerceAtLeast(0)
                Column(Modifier.fillMaxWidth().cristal(RoundedCornerShape(20.dp), activo = true).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("%d:%02d".format(falta / 60_000, (falta / 1000) % 60), fontFamily = Titulos, fontSize = 44.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
                    Text(
                        (if (canciones != null) (if (canciones == 1) "Al terminar esta canción · " else "Al terminar $canciones canciones · ") else "") + "se apaga a las ${hora.format(Date(fin))}",
                        fontSize = 13.sp, color = Jc.Texto, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (canciones == null) BotonBorde("+5 min", Icons.Rounded.Add, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.sumarDormir(5 * 60_000L) }
                        BotonBorde("Apagar", Icons.Rounded.Remove, Modifier.weight(1f)) { vibrar(Toque.CLIC); vm.apagarDormir() }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            TituloHoja("En cuánto tiempo")
            listOf(listOf(3, 10, 15, 30), listOf(45, 50, 60)).forEach { fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    fila.forEach { m -> ChipElegir("$m min", false, Modifier.weight(1f)) { vibrar(Toque.CLIC); vm.dormirPor(m * 60_000L) } }
                    if (fila.size < 4) Spacer(Modifier.weight(1f))
                }
            }
            TituloHoja("A tu medida (hasta 60 min)")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Paso(min, "min", Modifier.weight(1f), { min = (min - 1).coerceAtLeast(0) }) { min = (min + 1).coerceAtMost(60); if (min == 60) seg = 0 }
                Paso(seg, "s", Modifier.weight(1f), { seg = (seg - 5).coerceAtLeast(0) }) { if (min < 60) seg = (seg + 5).coerceAtMost(55) }
            }
            Spacer(Modifier.height(8.dp))
            BotonOro("Empezar ${min}:${"%02d".format(seg)}", Icons.Rounded.Bedtime, Modifier.fillMaxWidth(), habilitado = min * 60 + seg > 0) {
                vibrar(Toque.EXITO); vm.dormirPor((min * 60 + seg) * 1000L)
            }
            Spacer(Modifier.height(14.dp))
            TituloHoja("Al terminar canciones")
            listOf(listOf(1, 2, 3, 4, 5), listOf(6, 7, 8, 9, 10)).forEach { fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                    fila.forEach { n -> ChipElegir(if (n == 1) "Esta" else "$n", canciones == n, Modifier.weight(1f)) { vibrar(Toque.CLIC); vm.dormirAlTerminar(n) } }
                }
            }
            Spacer(Modifier.height(10.dp))
            FilaInterruptor("Bajar el volumen poco a poco", "Así no te despierta un corte de golpe.", a.desvanecer) { v ->
                vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(desvanecer = v) }
            }
            if (a.desvanecer) {
                Spacer(Modifier.height(8.dp))
                Text("Empieza a bajar", fontSize = 13.sp, color = Jc.TextoSuave)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    listOf(10 to "10 s", 30 to "30 s", 60 to "1 min", 120 to "2 min", 300 to "5 min").forEach { (s, t) ->
                        ChipElegir(t, a.desvanecerSeg == s, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(desvanecerSeg = s) } }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Hasta el volumen: ${(a.volumenFinal * 100).roundToInt()} %", fontSize = 13.sp, color = Jc.TextoSuave)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    listOf(0f to "0 %", .2f to "20 %", .3f to "30 %").forEach { (v, t) ->
                        ChipElegir(t, abs(a.volumenFinal - v) < .01f, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(volumenFinal = v) } }
                    }
                }
                DeslizadorOro(a.volumenFinal, 0f..0.8f, pasos = 16) { v -> vm.cambiarAjustes { it.copy(volumenFinal = v) } }
            }
            Spacer(Modifier.height(8.dp))
            TituloHoja("Al final")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(AlTerminar.PAUSAR to "Pausar", AlTerminar.CERRAR to "Pausar y cerrar", AlTerminar.BAJITO to "Seguir bajito").forEach { (m, t) ->
                    ChipElegir(t, a.alTerminar == m, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(alTerminar = m) } }
                }
            }
            Text(
                when (a.alTerminar) {
                    AlTerminar.PAUSAR -> "La música se pausa y el volumen regresa a la normalidad para mañana."
                    AlTerminar.CERRAR -> "Se pausa y la app se cierra sola."
                    AlTerminar.BAJITO -> "La música sigue, pero bajita (al volumen que elegiste). Se quita al pausar o al volver a reproducir."
                },
                fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun Paso(valor: Int, unidad: String, modifier: Modifier, menos: () -> Unit, mas: () -> Unit) {
    val vibrar = LocalVibrar.current
    Row(modifier.cristal(RoundedCornerShape(16.dp)), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { vibrar(Toque.LIGERO); menos() }) { Icon(Icons.Rounded.Remove, "Menos", tint = Jc.Oro) }
        Text("$valor $unidad", fontFamily = Titulos, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        IconButton(onClick = { vibrar(Toque.LIGERO); mas() }) { Icon(Icons.Rounded.Add, "Más", tint = Jc.Oro) }
    }
}

/** Botón que hace algo mientras lo mantienes presionado (y lo deshace al soltar). */
@Composable
private fun BotonMantener(texto: String, modifier: Modifier, alApretar: () -> Unit, alSoltar: () -> Unit) {
    var apretado by remember { mutableStateOf(false) }
    val forma = RoundedCornerShape(14.dp)
    Box(
        modifier.clip(forma).background(if (apretado) Jc.Oro else Jc.Cristal).border(1.dp, Jc.Oro.copy(alpha = .6f), forma)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(); apretado = true; alApretar()
                    do { val ev = awaitPointerEvent() } while (ev.changes.any { it.pressed })
                    apretado = false; alSoltar()
                }
            }.padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(if (apretado) "Así estaba…" else texto, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (apretado) Jc.sobre(Jc.Oro) else Jc.Texto) }
}

/** Pide el nombre para guardar un sonido tuyo (sin repetir nombres). */
@Composable
private fun DialogoNombreSonido(sugerido: String, ocupados: Collection<String>, alCerrar: () -> Unit, alGuardar: (String) -> Unit) {
    var t by remember { mutableStateOf(sugerido) }
    val limpio = t.trim().replace(";", "").replace("=", "").take(28)
    val repetido = ocupados.any { it.equals(limpio, ignoreCase = true) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = alCerrar, containerColor = Jc.Fondo2,
        title = { Text("Nombre de tu sonido", color = Jc.Texto) },
        text = {
            Column {
                androidx.compose.material3.OutlinedTextField(t, { t = it.take(28) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (repetido) Text("Ya hay uno con ese nombre.", fontSize = 12.sp, color = Jc.Rojo, modifier = Modifier.padding(top = 4.dp))
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(enabled = limpio.isNotBlank() && !repetido, onClick = { alGuardar(limpio) }) { Text("Guardar", color = Jc.Oro) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = alCerrar) { Text("Cancelar", color = Jc.TextoSuave) } },
    )
}

/** Dos botones lado a lado; con letra grande van uno abajo del otro para que su texto nunca se corte. */
@Composable
private fun ParDeBotones(vararg botones: (@Composable (Modifier) -> Unit)?) {
    val lista = botones.filterNotNull()
    if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.15f || lista.size == 1) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { lista.forEach { it(Modifier.fillMaxWidth()) } }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { lista.forEach { it(Modifier.weight(1f)) } }
    }
}

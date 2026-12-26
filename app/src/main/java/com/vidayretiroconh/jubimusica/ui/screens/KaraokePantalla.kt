package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlaylistAddCheck
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.data.Ajustes
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.data.SeparadorVoz
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.Especial
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonOro
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.components.cristal
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import kotlin.math.abs
import kotlin.math.roundToInt

private val MEZCLAS = listOf(
    Triple("Karaoke", 0f, 1f), Triple("Con guía", .2f, 1f), Triple("Original", 1f, 1f),
    Triple("Voz al frente", 1.3f, .6f), Triple("Solo voz", 1f, 0f), Triple("Solo música", 0f, 1.2f),
)

/** Hoja del karaoke: preparar con IA y mezclar en vivo la voz del cantante y la música. */
@Composable
fun HojaKaraoke(vm: AppViewModel, c: Cancion, a: Ajustes) {
    val vibrar = LocalVibrar.current
    val ctx = LocalContext.current
    val estado by vm.karaoke.collectAsState()
    val listos by vm.karaokeListos.collectAsState()
    val encendido by vm.karaokeEncendido.collectAsState()
    val e by vm.biblioteca.collectAsState()
    val listo = c.id in listos
    val preparandoEsta = estado.preparando == c.id

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 620.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Mic, null, tint = Jc.OroClaro, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Karaoke", fontFamily = Titulos, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
                    Text(c.titulo, fontSize = 13.sp, color = Jc.Oro, maxLines = 1)
                }
                if (listo) Switch(
                    encendido, { v -> vibrar(Toque.CLIC); vm.alternarKaraoke(v) },
                    colors = SwitchDefaults.colors(checkedThumbColor = Jc.sobre(Jc.Oro), checkedTrackColor = Jc.Oro, uncheckedTrackColor = Jc.Tarjeta2),
                )
            }
            Spacer(Modifier.height(14.dp))
            when {
                preparandoEsta -> Preparando(estado.etapa, estado.avance, estado.pendientes) { vibrar(Toque.CLIC); vm.cancelarKaraoke() }
                !listo -> {
                    Column(Modifier.fillMaxWidth().cristal(RoundedCornerShape(22.dp)).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Separacion(Modifier.fillMaxWidth().height(90.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Separa la voz de la música", fontFamily = Titulos, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, textAlign = TextAlign.Center)
                        Text(
                            "Tu celular, con inteligencia artificial y sin internet, separa la voz del cantante de los instrumentos. Se hace una sola vez por canción (unos minutos, según la canción y tu celular) y queda lista para siempre.",
                            fontSize = 14.sp, lineHeight = 20.sp, color = Jc.TextoSuave, textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        BotonOro("Preparar el karaoke", Icons.Rounded.AutoAwesome, Modifier.fillMaxWidth(), habilitado = estado.preparando == null) {
                            vibrar(Toque.EXITO); vm.prepararKaraoke(listOf(c.id))
                        }
                        if (estado.preparando != null) Text("Primero termino con otra canción (${estado.pendientes + 1} en espera).", fontSize = 12.sp, color = Jc.Oro, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                else -> {
                    Mezclador(a.karaokeVoz, a.karaokeMusica, encendido,
                        alVoz = { v -> vm.cambiarAjustes { it.copy(karaokeVoz = v) } },
                        alMusica = { v -> vm.cambiarAjustes { it.copy(karaokeMusica = v) } },
                    )
                    Spacer(Modifier.height(12.dp))
                    MEZCLAS.chunked(3).forEach { fila ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                            fila.forEach { (n, v, m) ->
                                ChipElegir(n, abs(a.karaokeVoz - v) < .02f && abs(a.karaokeMusica - m) < .02f, Modifier.weight(1f)) {
                                    vibrar(Toque.LIGERO)
                                    vm.cambiarAjustes { it.copy(karaokeVoz = v, karaokeMusica = m) }
                                    if (!encendido) vm.alternarKaraoke(true)
                                }
                            }
                        }
                    }
                    if (!encendido) Text("El karaoke está apagado: suena la canción original. Prende el interruptor o elige una mezcla.", fontSize = 12.sp, lineHeight = 17.sp, color = Jc.Oro)
                }
            }
            Spacer(Modifier.height(16.dp))
            // ── Preparar varias de una vez: tú escoges cuáles (por carpeta o canción por canción) ──
            var eligiendo by remember { mutableStateOf(false) }
            if (eligiendo) ElegirKaraokes(vm) { eligiendo = false }
            val faltanTodas = e.canciones.count { it.id !in listos }
            if (faltanTodas > 0) {
                BotonBorde("Preparar más karaokes", Icons.Rounded.PlaylistAddCheck, Modifier.fillMaxWidth()) { eligiendo = true }
                Text(
                    if (estado.preparando != null && !preparandoEsta) "Preparando otra canción… faltan ${estado.pendientes + 1}. Las que escojas se forman en la fila."
                    else "Escoge por carpeta o canción por canción. Se preparan una tras otra aunque cierres la app.",
                    fontSize = 12.sp, lineHeight = 16.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp),
                )
            } else Text("🍻 Todas tus canciones ya tienen karaoke.", fontSize = 13.sp, color = Jc.Oro)
            Spacer(Modifier.height(14.dp))
            FilaInterruptor(
                "Calidad estudio máxima",
                if (a.karaokeMaxima) "Dos inteligencias artificiales distintas (una escucha la voz y otra la música) y se juntan: lo más fino que hay. Tarda como el doble." else "Una inteligencia artificial que escucha la música: rápida y muy limpia.",
                a.karaokeMaxima,
            ) { v -> vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(karaokeMaxima = v) } }
            Spacer(Modifier.height(14.dp))
            val med = remember(listos, estado.preparando) { SeparadorVoz.medicion(ctx) }
            if (med != null) Text(
                if (med.chip && med.msChip > 0) "⚡ Tu celular usa su chip de inteligencia artificial: ${"%.1f".format(med.msProcesador.toFloat() / med.msChip)} veces más rápido que el procesador, con la misma calidad (medido aquí mismo)."
                else "Tu celular trabaja con su procesador: en la prueba, su chip de IA no salió más rápido o no daba el mismo resultado exacto.",
                fontSize = 12.sp, lineHeight = 16.sp, color = Jc.Oro, modifier = Modifier.padding(bottom = 8.dp),
            )
            val (cuantas, bytes) = remember(listos) { SeparadorVoz.espacioUsado(ctx) }
            Text(
                (if (cuantas == 0) "Todavía ninguna canción tiene karaoke." else "Karaoke listo en $cuantas ${if (cuantas == 1) "canción" else "canciones"} · ${"%.0f".format(bytes / 1_048_576.0)} MB.") +
                    " Cada minuto de canción ocupa unos 21 MB en tu celular.",
                fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave,
            )
            if (listo) {
                Spacer(Modifier.height(8.dp))
                if (!remember(listos) { SeparadorVoz.esNueva(ctx, c.id) } && estado.preparando == null) {
                    BotonBorde("✨ Rehacerla con la IA nueva (más fina)", Icons.Rounded.AutoAwesome, Modifier.fillMaxWidth()) { vibrar(Toque.CLIC); vm.rehacerKaraoke(c.id) }
                    Text("Esta se hizo con la IA de antes. La nueva deja la música más limpia (medido con pistas de estudio).", fontSize = 12.sp, lineHeight = 16.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
                }
                BotonBorde("Borrar el karaoke de esta canción", Icons.Rounded.DeleteOutline, Modifier.fillMaxWidth()) { vibrar(Toque.CLIC); vm.borrarKaraoke(c.id) }
            }
        }
    }
}

@Composable
private fun Preparando(etapa: String, avance: Float, pendientes: Int, alCancelar: () -> Unit) {
    val acento = Jc.Oro
    val claro = Jc.OroClaro
    Column(Modifier.fillMaxWidth().cristal(RoundedCornerShape(22.dp), activo = true).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(130.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.matchParentSize()) {
                val g = 9.dp.toPx()
                drawCircle(Color.White.copy(alpha = .1f), size.minDimension / 2 - g / 2, style = Stroke(g))
                drawArc(Brush.sweepGradient(listOf(acento, claro, acento)), -90f, 360f * avance, false, Offset(g / 2, g / 2), Size(size.width - g, size.height - g), style = Stroke(g, cap = StrokeCap.Round))
            }
            Text("${(avance * 100).roundToInt()} %", fontFamily = Titulos, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = claro)
        }
        Spacer(Modifier.height(10.dp))
        Text(etapa, fontFamily = Titulos, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
        Text("Todo pasa dentro de tu celular, sin internet." + if (pendientes > 0) " Después siguen $pendientes más." else "", fontSize = 13.sp, color = Jc.TextoSuave, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        BotonBorde("Detener", Icons.Rounded.Close, Modifier.fillMaxWidth(), onClick = alCancelar)
    }
}

/** Dibujo: una onda que se abre en dos (voz y música). */
@Composable
private fun Separacion(modifier: Modifier) {
    val t by rememberInfiniteTransition(label = "sep").animateFloat(0f, 6.283f, infiniteRepeatable(tween(4000)), label = "t")
    val acento = Jc.Oro
    Canvas(modifier) {
        val w = size.width; val h = size.height
        for (k in 0..2) {
            val desp = k / 2f
            for (lado in listOf(-1f, 1f)) {
                var prev: Offset? = null
                for (i in 0..80) {
                    val u = i / 80f
                    val abre = ((u - .45f) / .55f).coerceIn(0f, 1f)
                    val y = h / 2 + lado * abre * abre * h * .32f + kotlin.math.sin(u * 18f + t + desp * 2f) * h * .1f * (1f - abre * .5f)
                    val p = Offset(u * w, y)
                    val col = if (abre < .05f) acento else if (lado < 0) Color(0xFF7FB2FF) else acento
                    prev?.let { drawLine(col.copy(alpha = .3f + .4f * (1 - desp)), it, p, 2.dp.toPx(), StrokeCap.Round) }
                    prev = p
                }
            }
        }
    }
}

/** Mezclador tipo consola: dos barras verticales (voz y música) de 0 a 150 %. */
@Composable
private fun Mezclador(voz: Float, musica: Float, encendido: Boolean, alVoz: (Float) -> Unit, alMusica: (Float) -> Unit) {
    Row(
        Modifier.fillMaxWidth().cristal(RoundedCornerShape(24.dp), activo = encendido).padding(vertical = 16.dp, horizontal = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        Fader("Voz del cantante", Icons.Rounded.Mic, voz, Color(0xFF7FB2FF), encendido, alVoz)
        Fader("Música", Icons.Rounded.MusicNote, musica, Jc.Oro, encendido, alMusica)
    }
}

@Composable
private fun Fader(titulo: String, icono: ImageVector, valor: Float, color: Color, activo: Boolean, alCambiar: (Float) -> Unit) {
    val vibrar = LocalVibrar.current
    val cambiar by rememberUpdatedState(alCambiar)
    var local by remember(valor) { mutableFloatStateOf(valor) }
    val alfa = if (activo) 1f else .45f
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(130.dp)) {
        Icon(icono, null, tint = color.copy(alpha = alfa), modifier = Modifier.size(26.dp))
        Text(titulo, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto.copy(alpha = alfa), textAlign = TextAlign.Center)
        Text(
            when { valor < .01f -> "Apagada"; abs(valor - 1f) < .01f -> "100 % · original"; else -> "${(valor * 100).roundToInt()} %" },
            fontFamily = Titulos, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = lerp(Jc.Texto, color, .6f).copy(alpha = alfa),
        )
        Spacer(Modifier.height(8.dp))
        Canvas(
            Modifier.width(70.dp).height(210.dp).pointerInput(Unit) {
                awaitEachGesture {
                    val d = awaitFirstDown()
                    fun poner(y: Float) {
                        val m = 14.dp.toPx()
                        val f = (1f - (y - m) / (size.height - 2 * m)).coerceIn(0f, 1f)
                        var v = (f * 1.5f * 20).roundToInt() / 20f // pasos de 5 %
                        if (abs(v - 1f) < .04f) v = 1f // se "pega" al 100 %
                        if (v != local) { vibrar(if (v == 0f || v == 1f || v == 1.5f) Toque.TOPE else Toque.LIGERO); local = v; cambiar(v) }
                    }
                    poner(d.position.y)
                    do { val ev = awaitPointerEvent(); val ch = ev.changes.first(); poner(ch.position.y); ch.consume() } while (ev.changes.any { it.pressed })
                }
            },
        ) {
            val w = size.width; val h = size.height; val m = 14.dp.toPx()
            val pista = 10.dp.toPx()
            val x = w / 2
            fun y(v: Float) = m + (1f - v / 1.5f) * (h - 2 * m)
            drawRoundRect(Color.White.copy(alpha = .08f), Offset(x - pista / 2, m), Size(pista, h - 2 * m), CornerRadius(pista / 2))
            // marcas: 0, 50, 100 (original), 150
            listOf(0f, .5f, 1f, 1.5f).forEach { v ->
                drawLine(Color.White.copy(alpha = if (v == 1f) .5f else .2f), Offset(x - 22.dp.toPx(), y(v)), Offset(x - 12.dp.toPx(), y(v)), 1.5.dp.toPx())
            }
            drawRoundRect(
                Brush.verticalGradient(listOf(lerp(color, Color.White, .4f), color, color.copy(alpha = .4f)), y(local), h - m),
                Offset(x - pista / 2, y(local)), Size(pista, h - m - y(local)), CornerRadius(pista / 2), alpha = alfa,
            )
            // perilla
            val py = y(local)
            drawRoundRect(Color.Black.copy(alpha = .4f), Offset(x - 26.dp.toPx(), py - 10.dp.toPx() + 3f), Size(52.dp.toPx(), 20.dp.toPx()), CornerRadius(7.dp.toPx()))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF3A3A44), Color(0xFF1C1C22)), py - 10.dp.toPx(), py + 10.dp.toPx()), Offset(x - 26.dp.toPx(), py - 10.dp.toPx()), Size(52.dp.toPx(), 20.dp.toPx()), CornerRadius(7.dp.toPx()))
            drawLine(color.copy(alpha = alfa), Offset(x - 18.dp.toPx(), py), Offset(x + 18.dp.toPx(), py), 2.5.dp.toPx(), StrokeCap.Round)
        }
    }
}

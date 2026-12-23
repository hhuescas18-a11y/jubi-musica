package com.vidayretiroconh.jubimusica.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.data.DistLetra
import com.vidayretiroconh.jubimusica.data.EstadoLetra
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.Pantalla
import com.vidayretiroconh.jubimusica.ui.components.BarraProgreso
import com.vidayretiroconh.jubimusica.ui.components.BordeOro
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonRedondo
import com.vidayretiroconh.jubimusica.ui.components.Haptica
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import java.net.URLDecoder
import kotlin.math.roundToInt

@Composable
fun PantallaAjustes(vm: AppViewModel) {
    val a by vm.ajustes.collectAsState()
    val e by vm.biblioteca.collectAsState()
    val imp by vm.importando.collectAsState()
    var nombre by remember { mutableStateOf(a.nombre) }
    val vibrar = LocalVibrar.current
    val ctx = LocalContext.current
    val cambiarCarpeta = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.usarCarpeta(uri)
    }

    Column(
        Modifier.fillMaxSize().background(Jc.Fondo).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(bottom = 30.dp),
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vibrar(Toque.CLIC); vm.regresar() }, modifier = Modifier.size(58.dp)) {
                Icon(Icons.Rounded.ArrowBack, "Regresar", tint = Jc.Texto, modifier = Modifier.size(32.dp))
            }
            Text("Ajustes", style = MaterialTheme.typography.headlineMedium, color = Jc.Oro)
        }

        // ───────── Reproductor ─────────
        Seccion("Reproductor", "Cómo se ve y se comporta la pantalla de la canción") {
            FilaInterruptor(
                "Pantalla completa",
                "Esconde la barra de la hora y los botones de Android mientras escuchas.",
                a.pantallaCompleta,
            ) { v -> vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(pantallaCompleta = v) } }

            Linea()
            Titulo("Esconder los controles")
            Text("Mientras suena la música, los botones se esconden solos. Toca la pantalla para verlos.", fontSize = 15.sp, lineHeight = 21.sp, color = Jc.TextoSuave)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 1, 2, 3, 5, 7, 10).forEach { s ->
                    ChipValor(if (s == 0) "Nunca" else "$s s", a.ocultarControlesSeg == s, Modifier.weight(if (s == 0) 1.5f else 1f)) {
                        vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(ocultarControlesSeg = s) }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (a.ocultarControlesSeg == 0) "Los controles se quedan siempre a la vista."
                else "Se esconden ${if (a.ocultarControlesSeg == 1) "1 segundo" else "${a.ocultarControlesSeg} segundos"} después de tu último toque.",
                fontSize = 15.sp, color = Jc.Oro,
            )
            Spacer(Modifier.height(12.dp))
            FilaInterruptor(
                "Flechita para volver a mostrarlos",
                "Una flechita discreta abajo cuando los controles están escondidos.",
                a.flechitaVisible,
            ) { v -> vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(flechitaVisible = v) } }
            Spacer(Modifier.height(10.dp))
            FilaInterruptor(
                "Doble toque para saltar 10 s",
                "Dos toques rápidos a la izquierda regresan 10 segundos; a la derecha, adelantan 10.",
                a.dobleToque,
            ) { v -> vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(dobleToque = v) } }

            Linea()
            Titulo("Tamaño de los controles")
            Medidor(a.escalaControles, .7f, 1.3f)
            Slider(
                value = a.escalaControles,
                onValueChange = { v ->
                    val n = (v * 20).roundToInt() / 20f
                    if (n != a.escalaControles) { vibrar(if (n <= .7f || n >= 1.3f) Toque.TOPE else Toque.LIGERO); vm.cambiarAjustes { it.copy(escalaControles = n) } }
                },
                valueRange = .7f..1.3f,
                colors = SliderDefaults.colors(thumbColor = Jc.OroClaro, activeTrackColor = Jc.Oro, inactiveTrackColor = Jc.Tarjeta2),
            )
            VistaPreviaControles(a.escalaControles)

            Linea()
            Titulo("Vibración al tocar")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Apagada", 1 to "Suave", 2 to "Normal", 3 to "Fuerte").forEach { (n, t) ->
                    ChipValor(t, a.vibracion == n, Modifier.weight(1f)) {
                        vm.cambiarAjustes { it.copy(vibracion = n) }
                        Haptica.vibrar(ctx, n, Toque.FUERTE)
                    }
                }
            }
            Text("Cada tipo de botón vibra distinto: suave al pasar opciones, firme al reproducir y doble al llegar a un tope.", fontSize = 14.sp, lineHeight = 20.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp))

            Linea()
            Titulo("Dónde va la letra")
            Text("Celular de pie", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(DistLetra.DEBAJO, DistLetra.ENCIMA, DistLetra.SOLO_LETRA).forEach { d ->
                    MiniaturaDist(d, false, distribucionPara(a, false) == d, a.proporcionVideo, Modifier.weight(1f)) {
                        vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(distVertical = d) }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Celular acostado", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
            Spacer(Modifier.height(8.dp))
            listOf(
                listOf(DistLetra.DERECHA, DistLetra.IZQUIERDA, DistLetra.DEBAJO),
                listOf(DistLetra.ENCIMA, DistLetra.SOLO_LETRA),
            ).forEach { fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    fila.forEach { d ->
                        MiniaturaDist(d, true, a.distHorizontal == d, a.proporcionVideo, Modifier.weight(1f)) {
                            vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(distHorizontal = d) }
                        }
                    }
                    if (fila.size < 3) Spacer(Modifier.weight(1f))
                }
            }
            Text("También lo cambias en el reproductor con el botón ▦ junto a «Con letra».", fontSize = 14.sp, color = Jc.TextoSuave)
        }

        // ───────── Letra ─────────
        Seccion("Tamaño de la letra", "Para leer cómodo en toda la app") {
            Medidor(a.escalaLetra, .9f, 1.6f)
            Slider(
                value = a.escalaLetra, onValueChange = { v -> vm.cambiarAjustes { it.copy(escalaLetra = v) } },
                valueRange = .9f..1.6f, steps = 6,
                colors = SliderDefaults.colors(thumbColor = Jc.OroClaro, activeTrackColor = Jc.Oro, inactiveTrackColor = Jc.Tarjeta2),
            )
            Text("Así se ve la letra de la app", fontSize = 18.sp, color = Jc.Texto, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            Titulo("Letra de las canciones")
            Medidor(a.tamanoLetraCancion, .7f, 2f)
            Slider(
                value = a.tamanoLetraCancion, onValueChange = { v -> vm.cambiarAjustes { it.copy(tamanoLetraCancion = v) } },
                valueRange = .7f..2f,
                colors = SliderDefaults.colors(thumbColor = Jc.OroClaro, activeTrackColor = Jc.Oro, inactiveTrackColor = Jc.Tarjeta2),
            )
            Text("Y así la de las canciones", fontSize = (25 * a.tamanoLetraCancion).sp, lineHeight = (32 * a.tamanoLetraCancion).sp, color = Jc.OroClaro, fontWeight = FontWeight.ExtraBold)
        }

        Seccion("Tu nombre", null) {
            CampoTexto(nombre, { nombre = it.take(30); vm.guardarNombre(nombre) }, "Cómo te digo")
        }

        Seccion("Internet", "La app solo lo usa para buscar letras") {
            FilaInterruptor(
                "Modo sin datos",
                "Encendido: la app nunca usa internet, ni para buscar letras.",
                a.modoSinDatos,
            ) { v -> vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(modoSinDatos = v) } }
            Spacer(Modifier.height(10.dp))
            FilaInterruptor(
                "Buscar letras al agregar",
                "Al agregar canciones, busca su letra en internet (si hay señal).",
                a.buscarLetrasAlAgregar,
            ) { v -> vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(buscarLetrasAlAgregar = v) } }
            imp?.let { TarjetaProgreso(it) }
            val faltan = e.canciones.count { it.estadoLetra == EstadoLetra.PENDIENTE || it.estadoLetra == EstadoLetra.NINGUNA }
            if (faltan > 0 && !a.modoSinDatos) {
                Spacer(Modifier.height(12.dp))
                BotonBorde("Buscar letras que faltan ($faltan)", Icons.Rounded.Refresh, Modifier.fillMaxWidth()) {
                    vm.buscarLetrasFaltantes()
                }
            }
        }

        Seccion("Dónde vive tu música", null) {
            val ruta = a.raiz?.let { runCatching { URLDecoder.decode(it.substringAfterLast("/tree/"), "UTF-8") }.getOrNull() }
                ?.replace("primary:", "Almacenamiento interno / ") ?: "Sin elegir"
            Text(ruta, fontSize = 17.sp, color = Jc.Texto)
            Text("${e.canciones.size} canciones · ${e.carpetas.size} carpetas", fontSize = 15.sp, color = Jc.TextoSuave)
            Spacer(Modifier.height(12.dp))
            BotonBorde("Revisar mi carpeta otra vez", Icons.Rounded.Refresh, Modifier.fillMaxWidth()) { vm.reconstruir() }
            Spacer(Modifier.height(10.dp))
            BotonBorde("Usar otra carpeta", Icons.Rounded.FolderOpen, Modifier.fillMaxWidth()) { cambiarCarpeta.launch(null) }
        }

        Seccion("Acerca de", null) {
            val v = Versiones.actual
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Jc.Dorado).padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Text("v${v.nombre}", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = Jc.Fondo)
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Jubi Música", fontSize = 18.sp, color = Jc.Texto, fontWeight = FontWeight.Bold)
                    Text(v.titulo, fontSize = 14.sp, color = Jc.TextoSuave)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Hecha a la medida para Horacio Huescas.\n" +
                    "Sin publicidad. Sin suscripciones. Tu música vive en tu celular.\n" +
                    "Letras: LRCLIB (servicio comunitario sin costo).",
                fontSize = 15.sp, lineHeight = 22.sp, color = Jc.TextoSuave,
            )
            Spacer(Modifier.height(12.dp))
            BotonBorde("Novedades de cada versión", Icons.Rounded.AutoAwesome, Modifier.fillMaxWidth()) { vm.ir(Pantalla.Novedades) }
        }
    }
}

@Composable
private fun Seccion(titulo: String, subtitulo: String?, contenido: @Composable () -> Unit) {
    val forma = RoundedCornerShape(24.dp)
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
            .clip(forma).background(Brush.verticalGradient(listOf(Jc.Tarjeta2, Jc.Tarjeta)))
            .border(1.dp, Jc.Oro.copy(alpha = .14f), forma)
            .padding(18.dp),
    ) {
        Text(titulo, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Jc.Oro)
        if (subtitulo != null) Text(subtitulo, fontSize = 14.sp, color = Jc.TextoSuave)
        Spacer(Modifier.height(12.dp))
        contenido()
    }
}

@Composable
private fun Titulo(t: String) = Text(t, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro, modifier = Modifier.padding(bottom = 4.dp))

@Composable
private fun Linea() = Box(Modifier.padding(vertical = 16.dp).fillMaxWidth().height(1.dp).background(Jc.Oro.copy(alpha = .14f)))

/** Medidor visual: porcentaje, rayitas que se llenan y aviso al llegar al tope. */
@Composable
fun Medidor(valor: Float, min: Float, max: Float) {
    val f = ((valor - min) / (max - min)).coerceIn(0f, 1f)
    val n = 14
    val llenas = (f * n).roundToInt()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${(valor * 100).roundToInt()} %", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Jc.OroClaro, modifier = Modifier.width(76.dp))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
            repeat(n) { i ->
                Box(
                    Modifier.weight(1f).height((10 + i * 1.6f).dp).clip(RoundedCornerShape(3.dp))
                        .background(if (i < llenas) Jc.Dorado else Brush.linearGradient(listOf(Jc.Tarjeta2, Jc.Tarjeta2))),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            when { f >= .999f -> "Máximo"; f <= .001f -> "Mínimo"; else -> "" },
            fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.width(62.dp), textAlign = TextAlign.End,
        )
    }
}

/** Vista previa en vivo de los controles con el tamaño elegido. */
@Composable
private fun VistaPreviaControles(k: Float) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Jc.Fondo).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text("Vista previa", fontSize = 13.sp, color = Jc.TextoSuave)
        BarraProgreso(.35f, 217_000, k) { }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            BotonRedondo(Icons.Rounded.Shuffle, "Aleatorio", 50.dp * k) {}
            BotonRedondo(Icons.Rounded.SkipPrevious, "Anterior", 62.dp * k) {}
            BotonRedondo(Icons.Rounded.Pause, "Pausa", 84.dp * k, principal = true) {}
            BotonRedondo(Icons.Rounded.SkipNext, "Siguiente", 62.dp * k) {}
            BotonRedondo(Icons.Rounded.Repeat, "Repetir", 50.dp * k, encendido = true) {}
        }
    }
}

@Composable
private fun ChipValor(texto: String, elegido: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    Box(
        modifier.heightIn(min = 48.dp).clip(forma)
            .background(if (elegido) Jc.Dorado else Brush.linearGradient(listOf(Jc.Fondo2, Jc.Fondo2)))
            .border(1.dp, if (elegido) Brush.linearGradient(listOf(Jc.OroClaro, Jc.OroClaro)) else Brush.linearGradient(listOf(Jc.Linea, Jc.Linea)), forma)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(texto, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (elegido) Jc.Fondo else Jc.Texto, maxLines = 1)
    }
}

@Composable
private fun FilaInterruptor(titulo: String, detalle: String, valor: Boolean, cambio: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(titulo, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
            Text(detalle, fontSize = 15.sp, lineHeight = 21.sp, color = Jc.TextoSuave)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = valor, onCheckedChange = cambio,
            colors = SwitchDefaults.colors(checkedThumbColor = Jc.Fondo, checkedTrackColor = Jc.Oro, uncheckedTrackColor = Jc.Tarjeta2),
        )
    }
}

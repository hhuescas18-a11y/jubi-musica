package com.vidayretiroconh.jubimusica.ui.screens

import com.vidayretiroconh.jubimusica.data.plural
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.data.Conexion
import com.vidayretiroconh.jubimusica.data.Escena
import com.vidayretiroconh.jubimusica.data.EstadoLetra
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.Pantalla
import com.vidayretiroconh.jubimusica.ui.components.BarraProgreso
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonRedondo
import com.vidayretiroconh.jubimusica.ui.components.ColoresPremium
import com.vidayretiroconh.jubimusica.ui.components.DeslizadorOro
import com.vidayretiroconh.jubimusica.ui.components.DialogoColor
import com.vidayretiroconh.jubimusica.ui.components.FilaMuestras
import com.vidayretiroconh.jubimusica.ui.components.Haptica
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.components.cristal
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import java.net.URLDecoder
import kotlin.math.roundToInt

@Composable
fun PantallaAjustes(vm: AppViewModel) {
    val a by vm.ajustes.collectAsState()
    val e by vm.biblioteca.collectAsState()
    val imp by vm.importando.collectAsState()
    var nombre by remember { mutableStateOf(a.nombre) }
    var rueda by remember { mutableStateOf(false) }
    val vibrar = LocalVibrar.current
    val ctx = LocalContext.current
    val cambiarCarpeta = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.usarCarpeta(uri)
    }

    Column(
        Modifier.fillMaxSize().background(Jc.FondoBrillo).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(bottom = 30.dp),
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vibrar(Toque.CLIC); vm.regresar() }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Rounded.ArrowBack, "Regresar", tint = Jc.Texto, modifier = Modifier.size(28.dp))
            }
            Text("Ajustes", style = MaterialTheme.typography.headlineMedium, color = Jc.Texto)
        }

        // ───────── Apariencia ─────────
        Seccion("Apariencia", "Colores vivos, efectos y luz") {
            TarjetaAmbiente { vm.ir(Pantalla.Ambiente) }
            Spacer(Modifier.height(14.dp))
            Titulo(if (a.acentoAmbiente) "Color de acento (cuando no sigue al ambiente)" else "Color de acento")
            FilaMuestras(ColoresPremium.take(12), a.acento) { c -> vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(acento = c) } }
            Spacer(Modifier.height(10.dp))
            BotonBorde("Personalizar con la rueda de color", Icons.Rounded.Palette, Modifier.fillMaxWidth()) { rueda = true }
            Linea()
            PanelEfectos(a, vm)
            Linea()
            PanelResalte(a, vm)
            Linea()
            PanelLuz(a, vm)
        }

        // ───────── Sonido ─────────
        Seccion("Sonido", "Ecualizador de 10 bandas, graves, espacio y transiciones") {
            PanelSonido(a, vm)
        }

        // ───────── Letra de las canciones ─────────
        Seccion("Letra de las canciones", "Cómo avanza el color, tipografía y traducción") {
            PanelEstiloLetra(a, vm)
            Linea()
            PanelTraduccion(a, vm, null, false, false, general = true)
        }

        // ───────── Vista por defecto ─────────
        Seccion("Vista del reproductor", "Cómo se acomodan video y letra. También se cambia con ▦ en el reproductor.") {
            Titulo("Celular de pie")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Escena.entries.forEach { esc ->
                    MiniaturaEscena(esc, false, a.escenaVertical == esc, a, true, Modifier.weight(1f)) {
                        vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(escenaVertical = esc) }
                    }
                }
            }
            if (a.escenaVertical == Escena.VIDEO_LETRA) { Spacer(Modifier.height(10.dp)); OpcionesVideoLetra(a, false, vm) }
            if (a.escenaVertical == Escena.SOLO_VIDEO || a.escenaVertical == Escena.SUBTITULO) { Spacer(Modifier.height(10.dp)); OpcionesTamanoVideo(a, false, vm) }
            Linea()
            Titulo("Celular acostado")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Escena.entries.forEach { esc ->
                    MiniaturaEscena(esc, true, a.escenaHorizontal == esc, a, true, Modifier.weight(1f)) {
                        vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(escenaHorizontal = esc) }
                    }
                }
            }
            if (a.escenaHorizontal == Escena.VIDEO_LETRA) { Spacer(Modifier.height(10.dp)); OpcionesVideoLetra(a, true, vm) }
            if (a.escenaHorizontal == Escena.SOLO_VIDEO || a.escenaHorizontal == Escena.SUBTITULO) { Spacer(Modifier.height(10.dp)); OpcionesTamanoVideo(a, true, vm) }
        }

        // ───────── Widgets ─────────
        Seccion("Widgets", "Los de tu pantalla de inicio: «Cocoteando ATM» (música) y «Tus carpetas». Mantén el dedo en la pantalla de inicio → Widgets para agregarlos.") {
            val ctxW = androidx.compose.ui.platform.LocalContext.current
            fun refrescar() = com.vidayretiroconh.jubimusica.widget.Widgets.actualizar(ctxW)
            Titulo("Qué tan sólido se ve el fondo")
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(1f to "Sólido", .8f to "80 %", .6f to "60 %", .4f to "40 %", .25f to "Casi nada").forEach { (o, t) ->
                    ChipElegir(t, kotlin.math.abs(a.widgetOpacidad - o) < .03f, Modifier.weight(if (o == 1f || o == .25f) 1.4f else 1f)) {
                        vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(widgetOpacidad = o) }; refrescar()
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            FilaInterruptor("Letra en el widget", "La línea que se está cantando, en vivo (solo con la pantalla prendida: no gasta batería con la pantalla apagada).", a.widgetLetra) { v ->
                vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(widgetLetra = v) }; refrescar()
            }
            Titulo("Diseño del widget")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("💎 Cristal", "🌈 Neón", "🏖️ Playa", "💿 Vinilo", "📼 Casete", "▫️ Mínimo").forEachIndexed { k, n ->
                    ChipElegir(n, a.widgetDiseno == k, Modifier) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(widgetDiseno = k) }; refrescar() }
                }
            }
            Spacer(Modifier.height(10.dp))
            Titulo("Color del widget")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                ChipElegir("Mi ambiente", a.widgetColor == 0L, Modifier) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(widgetColor = 0L) }; refrescar() }
                listOf(0xFFFF4FA3, 0xFF3AD7FF, 0xFFDFBE7A, 0xFF4DE8B0, 0xFFA66BFF, 0xFFFF8A3D, 0xFFFF3B3B).forEach { col ->
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(50)).background(Color(col))
                        .border(if (a.widgetColor == col) 3.dp else 1.dp, if (a.widgetColor == col) Jc.Texto else Color.White.copy(alpha = .3f), RoundedCornerShape(50))
                        .clickable { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(widgetColor = col) }; refrescar() })
                }
            }
            Spacer(Modifier.height(10.dp))
            FilaInterruptor("Portada de fondo", "La portada de la canción, borrosa, de fondo del widget en vez de los colores del ambiente.", a.widgetFondoPortada) { v ->
                vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(widgetFondoPortada = v) }; refrescar()
            }
            Spacer(Modifier.height(10.dp))
            Titulo("Botones del widget")
            Text("Escoge qué lleva. Si lo pones grande, caben todos.", fontSize = 13.sp, color = Jc.TextoSuave)
            FilaInterruptor("Línea de tiempo", "Se toca para brincar a cualquier parte de la canción.", a.widgetBarra) { v -> vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(widgetBarra = v) }; refrescar() }
            FilaInterruptor("−10 s y +10 s", "Regresar o adelantar 10 segundos.", a.widgetDiez) { v -> vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(widgetDiez = v) }; refrescar() }
            FilaInterruptor("⏮ Anterior y ⏭ Siguiente", "Pasar de canción.", a.widgetPasar) { v -> vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(widgetPasar = v) }; refrescar() }
            FilaInterruptor("🎤 Karaoke", "Abre el karaoke de la canción que suena.", a.widgetMic) { v -> vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(widgetMic = v) }; refrescar() }
            FilaInterruptor("Botones de cristal", "Redondos y brillantes, como los del reproductor.", a.widgetBotonesCristal) { v -> vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(widgetBotonesCristal = v) }; refrescar() }
            Spacer(Modifier.height(10.dp))
            Titulo("Carpetas en el widget grande")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1 to "🔥 Las que más escucho", 0 to "📁 Mis carpetas en su orden", 2 to "Sin carpetas").forEach { (n, t) ->
                    ChipElegir(t, a.widgetCarpetas == n, Modifier.fillMaxWidth()) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(widgetCarpetas = n) }; refrescar() }
                }
            }
            Text("Hasta 6 carpetas, para abrirlas de un toque (como en Spotify, pero con tu ambiente).", fontSize = 12.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp))
        }

        // ───────── Reproductor ─────────
        Seccion("Reproductor", "Controles, gestos y toques") {
            Titulo("Estilo de los botones")
            com.vidayretiroconh.jubimusica.data.EstiloBotones.entries.forEach { est ->
                FilaEstilo(est.nombre, est.detalle, a.estiloBotones == est, {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        com.vidayretiroconh.jubimusica.ui.components.BotonRedondo(Icons.Rounded.SkipPrevious, "Anterior", 38.dp, estilo = est) {}
                        com.vidayretiroconh.jubimusica.ui.components.BotonRedondo(Icons.Rounded.Pause, "Pausa", 50.dp, principal = true, estilo = est, anillo = .42f) {}
                        com.vidayretiroconh.jubimusica.ui.components.BotonRedondo(Icons.Rounded.SkipNext, "Siguiente", 38.dp, estilo = est) {}
                    }
                }) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(estiloBotones = est) } }
            }
            Linea()
            Titulo("Línea del tiempo")
            com.vidayretiroconh.jubimusica.data.EstiloBarra.entries.forEach { est ->
                FilaEstilo(est.nombre, est.detalle, a.estiloBarra == est, {
                    val muestra = remember { FloatArray(160) { i -> (.25f + .75f * kotlin.math.abs(kotlin.math.sin(i * .37f))) * (if (i in 45..80 || i in 105..140) 1f else .55f) } }
                    com.vidayretiroconh.jubimusica.ui.components.BarraProgreso(.42f, 271_000, .8f, Modifier.width(150.dp), estilo = est, onda = muestra) {}
                }) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(estiloBarra = est) } }
            }
            Linea()
            FilaInterruptor("Pantalla completa", "Esconde la barra de la hora y los botones de Android mientras escuchas.", a.pantallaCompleta) { v ->
                vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(pantallaCompleta = v) }
            }
            Linea()
            Titulo("Esconder los controles")
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(0, 1, 2, 3, 5, 7, 10).forEach { s ->
                    ChipElegir(if (s == 0) "Nunca" else "$s s", a.ocultarControlesSeg == s, Modifier.weight(if (s == 0) 1.5f else 1f)) {
                        vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(ocultarControlesSeg = s) }
                    }
                }
            }
            Text(
                if (a.ocultarControlesSeg == 0) "Los controles se quedan siempre a la vista."
                else "Se esconden ${if (a.ocultarControlesSeg == 1) "1 segundo" else "${a.ocultarControlesSeg} segundos"} después de tu último toque.",
                fontSize = 13.sp, color = Jc.Oro, modifier = Modifier.padding(top = 6.dp),
            )
            Spacer(Modifier.height(10.dp))
            FilaInterruptor("Flechita para mostrarlos", "Una flechita discreta abajo cuando los controles están escondidos.", a.flechitaVisible) { v ->
                vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(flechitaVisible = v) }
            }
            Linea()
            FilaInterruptor("Doble toque para saltar", "Dos toques rápidos a la izquierda regresan; a la derecha, adelantan.", a.dobleToque) { v ->
                vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(dobleToque = v) }
            }
            if (a.dobleToque) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    listOf(5, 10, 15, 30).forEach { s ->
                        ChipElegir("$s s", a.saltoSeg == s, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(saltoSeg = s) } }
                        Spacer(Modifier.width(5.dp))
                    }
                    Contador(a.saltoSeg, 1, 60, Modifier.weight(2.2f)) { n -> vm.cambiarAjustes { it.copy(saltoSeg = n) } }
                }
                Text("Cada doble toque mueve ${a.saltoSeg} ${if (a.saltoSeg == 1) "segundo" else "segundos"} (de 1 a 60).", fontSize = 13.sp, color = Jc.Oro, modifier = Modifier.padding(top = 6.dp))
            }
            Linea()
            FilaInterruptor("Gestos en el video", "Desliza hacia arriba o abajo: a la derecha el volumen, a la izquierda el brillo.", a.gestosVideo) { v ->
                vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(gestosVideo = v) }
            }
            Spacer(Modifier.height(10.dp))
            FilaInterruptor("Ventana flotante", "Si sales de la app mientras ves un video, sigue en una ventanita encima de lo que abras.", a.ventanaFlotante) { v ->
                vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(ventanaFlotante = v) }
            }
            Spacer(Modifier.height(10.dp))
            FilaInterruptor("Tocar la letra para saltar", "Al tocar un renglón, la canción va a ese momento.", a.tocarLetraSalta) { v ->
                vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(tocarLetraSalta = v) }
            }
            Linea()
            Titulo("Tamaño de los controles")
            Medidor(a.escalaControles, .5f, 1.3f)
            DeslizadorOro(a.escalaControles, .5f..1.3f, pasos = 16) { v -> vm.cambiarAjustes { it.copy(escalaControles = v) } }
            VistaPreviaControles(a.escalaControles)
            Linea()
            Titulo("Vibración al tocar")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0 to "Apagada", 1 to "Suave", 2 to "Normal", 3 to "Fuerte").forEach { (n, t) ->
                    ChipElegir(t, a.vibracion == n, Modifier.weight(1f)) {
                        vm.cambiarAjustes { it.copy(vibracion = n) }
                        Haptica.vibrar(ctx, n, Toque.FUERTE)
                    }
                }
            }
            Text("Cada tipo de botón vibra distinto: suave al pasar opciones, firme al reproducir y doble al llegar a un tope.", fontSize = 13.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp))
        }

        // ───────── Letra ─────────
        Seccion("Tamaño de la letra", null) {
            Titulo("Letra de la app")
            Medidor(a.escalaLetra, .8f, 1.6f)
            DeslizadorOro(a.escalaLetra, .8f..1.6f, pasos = 16) { v -> vm.cambiarAjustes { it.copy(escalaLetra = v) } }
            Text("Así se ve la letra de la app", fontSize = 16.sp, color = Jc.Texto, fontWeight = FontWeight.SemiBold)
            Linea()
            Titulo("Letra de las canciones")
            Medidor(a.tamanoLetraCancion, .5f, 2f)
            DeslizadorOro(a.tamanoLetraCancion, .5f..2f, pasos = 15) { v -> vm.cambiarAjustes { it.copy(tamanoLetraCancion = v) } }
            Text("Y así la de las canciones", fontFamily = Titulos, fontSize = (23 * a.tamanoLetraCancion).sp, lineHeight = (29 * a.tamanoLetraCancion).sp, color = Jc.OroClaro, fontWeight = FontWeight.Bold)
        }

        // ───────── Internet ─────────
        Seccion("Internet y datos", "Tú decides si la app puede usar internet y por dónde. Tu música nunca lo necesita.") {
            // cómo estás conectado ahorita (para que se vea claro)
            val ctxRed = androidx.compose.ui.platform.LocalContext.current
            val ahora = remember(a.conexion) { com.vidayretiroconh.jubimusica.data.Red.tipo(ctxRed) }
            Text(
                "Ahorita estás con: " + when (ahora) {
                    com.vidayretiroconh.jubimusica.data.TipoRed.WIFI -> "📶 Wi-Fi"
                    com.vidayretiroconh.jubimusica.data.TipoRed.DATOS -> "📱 datos móviles"
                    com.vidayretiroconh.jubimusica.data.TipoRed.NINGUNA -> "sin conexión"
                } + " · la app " + when {
                    a.conexion == Conexion.NUNCA -> "NO usa internet"
                    a.conexion == Conexion.WIFI && ahora != com.vidayretiroconh.jubimusica.data.TipoRed.WIFI -> "NO usa internet (solo Wi-Fi)"
                    else -> "puede usar internet"
                },
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, modifier = Modifier.padding(bottom = 8.dp),
            )
            Titulo("¿Cuándo puede usar internet?")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(Conexion.NUNCA to "Nunca", Conexion.WIFI to "Solo Wi-Fi", Conexion.TODAS to "Wi-Fi y datos").forEach { (cx, t) ->
                    ChipElegir(t, a.conexion == cx, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(conexion = cx) } }
                }
            }
            Text(
                when (a.conexion) {
                    Conexion.NUNCA -> "La app nunca se conecta. Tus canciones, el karaoke, las letras que ya tienes y la tele siguen funcionando igual."
                    Conexion.WIFI -> "✅ Recomendado. Solo usa un Wi-Fi con internet; tus datos móviles NUNCA se tocan, aunque el Wi-Fi se caiga a medio camino."
                    Conexion.TODAS -> "Usa el Wi-Fi primero y, solo si no hay, tus datos móviles. Si tus datos están apagados, no los usa."
                },
                fontSize = 13.sp, lineHeight = 19.sp, color = Jc.Oro, modifier = Modifier.padding(top = 6.dp),
            )
            // qué usa internet y cuánto (sin letra chiquita)
            Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Jc.Cristal).padding(14.dp)) {
                Text("Lo ÚNICO que usa internet", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
                listOf(
                    "🎤 Buscar letras (LRCLIB): unos 5–20 KB por canción.",
                    "🖼️ Portadas en alta calidad (Apple Music): ≈15 KB al buscar y 300–600 KB por portada, solo cuando tú la pides.",
                    "🎵 Saber el género de artistas nuevos (Apple Music): unos pocos KB.",
                    "🌍 Traductor: baja cada idioma UNA vez (≈30 MB); después traduce sin internet.",
                ).forEach { Text(it, fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 5.dp)) }
                Text("Nunca usa internet", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, modifier = Modifier.padding(top = 10.dp))
                Text("Tu música, el karaoke con IA, afinar la letra, el ecualizador, los efectos, los widgets y mandar a la tele (eso usa el Wi-Fi de la casa, no internet). Sin anuncios y sin rastreo.",
                    fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 5.dp))
            }
            if (!a.sinInternet) {
                Spacer(Modifier.height(10.dp))
                FilaInterruptor("Buscar letras al agregar", "Cuando agregas canciones, Jubi busca su letra en ese momento.", a.buscarLetrasAlAgregar) { v ->
                    vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(buscarLetrasAlAgregar = v) }
                }
            }
            imp?.let { TarjetaProgreso(it) }
            val faltan = e.canciones.count { it.estadoLetra == EstadoLetra.PENDIENTE || it.estadoLetra == EstadoLetra.NINGUNA }
            if (faltan > 0 && !a.sinInternet) {
                Spacer(Modifier.height(12.dp))
                BotonBorde("Buscar letras que faltan ($faltan)", Icons.Rounded.Refresh, Modifier.fillMaxWidth()) { vm.buscarLetrasFaltantes() }
            }
        }

        Seccion("Tu nombre", null) {
            CampoTexto(nombre, { nombre = it.take(30); vm.guardarNombre(nombre) }, "Cómo te digo")
        }

        Seccion("Dónde vive tu música", null) {
            val ruta = a.raiz?.let { runCatching { URLDecoder.decode(it.substringAfterLast("/tree/"), "UTF-8") }.getOrNull() }
                ?.replace("primary:", "Almacenamiento interno / ") ?: "Sin elegir"
            Text(ruta, fontSize = 15.sp, color = Jc.Texto)
            Text(plural(e.canciones.size, "canción", "canciones") + " · " + plural(e.carpetas.size, "carpeta", "carpetas"), fontSize = 13.sp, color = Jc.TextoSuave)
            Spacer(Modifier.height(12.dp))
            BotonBorde("Buscar canciones repetidas", Icons.Rounded.Search, Modifier.fillMaxWidth()) { vm.buscarRepetidasEnBiblioteca() }
            Text("Escucha tus canciones y encuentra las que son la misma grabación aunque se llamen distinto.", fontSize = 12.sp, lineHeight = 16.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
            BotonBorde("Revisar mi carpeta otra vez", Icons.Rounded.Refresh, Modifier.fillMaxWidth()) { vm.reconstruir() }
            Spacer(Modifier.height(10.dp))
            BotonBorde("Usar otra carpeta", Icons.Rounded.FolderOpen, Modifier.fillMaxWidth()) { cambiarCarpeta.launch(null) }
        }

        Seccion("Karaoke", "La voz y la música separadas con IA") {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val listos by vm.karaokeListos.collectAsState()
            val (n, bytes) = androidx.compose.runtime.remember(listos) { com.vidayretiroconh.jubimusica.data.SeparadorVoz.espacioUsado(ctx) }
            Text(if (n == 0) "Todavía ninguna canción con karaoke" else "$n ${if (n == 1) "canción lista" else "canciones listas"} · ${"%.0f".format(bytes / 1_048_576.0)} MB", fontSize = 15.sp, color = Jc.Texto)
            Text("Prepara una canción desde el micrófono del reproductor. Todo se hace dentro de tu celular.", fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave)
            if (n > 0) {
                Spacer(Modifier.height(12.dp))
                BotonBorde("Borrar todo el karaoke", Icons.Rounded.DeleteOutline, Modifier.fillMaxWidth()) { vm.borrarTodoKaraoke() }
            }
        }

        Seccion("Seguridad", "Lo que protege a tu app") {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val estado = androidx.compose.runtime.remember { com.vidayretiroconh.jubimusica.Seguridad.estado(ctx) }
            estado.forEach { (t, ok) ->
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (ok) "✓" else "•", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (ok) Color(0xFF6BD39A) else Jc.TextoSuave, modifier = Modifier.width(24.dp))
                    Text(t, fontSize = 14.sp, lineHeight = 19.sp, color = Jc.Texto)
                }
            }
            Text(
                "Además: solo tú tienes la llave que firma la app (nadie puede instalar una «actualización» falsa encima de la tuya) y el código fuente vive en tu repositorio privado.",
                fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp),
            )
        }

        Seccion("Acerca de", null) {
            val v = Versiones.actual
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Jc.Dorado).padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Text("v${v.nombre}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Jc.sobre(Jc.Oro))
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Cocoteando ATM", fontFamily = Titulos, fontSize = 18.sp, color = Jc.Texto, fontWeight = FontWeight.SemiBold)
                    Text(v.titulo, fontSize = 13.sp, color = Jc.TextoSuave)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Hecha a la medida para Horacio Huescas.\nSin publicidad. Sin suscripciones. Tu música vive en tu celular.\n" +
                    "Letras: LRCLIB (servicio comunitario sin costo). Tipografías: Outfit y Manrope (licencia libre OFL).",
                fontSize = 13.sp, lineHeight = 19.sp, color = Jc.TextoSuave,
            )
            Spacer(Modifier.height(12.dp))
            BotonBorde("Novedades de cada versión", Icons.Rounded.AutoAwesome, Modifier.fillMaxWidth()) { vm.ir(Pantalla.Novedades) }
        }
    }

    if (rueda) DialogoColor("Color de acento", a.acento, a.coloresRecientes, { rueda = false }) { c ->
        vm.cambiarAjustes { it.copy(acento = c) }; vm.recordarColor(c)
    }
}

@Composable
private fun Seccion(titulo: String, subtitulo: String?, contenido: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 14.dp, vertical = 7.dp).fillMaxWidth().cristal(RoundedCornerShape(24.dp)).padding(18.dp)) {
        Text(titulo, fontFamily = com.vidayretiroconh.jubimusica.ui.theme.Caricatura, fontSize = 22.sp, color = Color(0xFFFFE3F3),
            style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = .55f), androidx.compose.ui.geometry.Offset(0f, 3f), 6f)))
        if (subtitulo != null) Text(subtitulo, fontSize = 13.sp, lineHeight = 18.sp, color = Jc.Texto.copy(alpha = .78f))
        Spacer(Modifier.height(12.dp))
        contenido()
    }
}

@Composable
private fun Titulo(t: String) = Text(t, fontFamily = com.vidayretiroconh.jubimusica.ui.theme.Caricatura, fontSize = 16.sp, color = Jc.OroClaro, modifier = Modifier.padding(bottom = 6.dp))

@Composable
private fun Linea() = Box(Modifier.padding(vertical = 16.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .07f)))

/** Medidor visual: porcentaje, rayitas que se llenan y aviso al llegar al tope. */
@Composable
fun Medidor(valor: Float, min: Float, max: Float) {
    val f = ((valor - min) / (max - min)).coerceIn(0f, 1f)
    val n = 16
    val llenas = (f * n).roundToInt()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${(valor * 100).roundToInt()} %", fontFamily = Titulos, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro, modifier = Modifier.width(70.dp))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
            repeat(n) { i ->
                Box(
                    Modifier.weight(1f).height((8 + i * 1.3f).dp).clip(RoundedCornerShape(3.dp))
                        .background(if (i < llenas) Jc.Dorado else Brush.linearGradient(listOf(Color(0x24FFFFFF), Color(0x24FFFFFF)))),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            when { f >= .999f -> "Máximo"; f <= .001f -> "Mínimo"; else -> "" },
            fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.width(58.dp), textAlign = TextAlign.End,
        )
    }
}

/** Botones − y + con el número en medio (para escoger cualquier valor). */
@Composable
fun Contador(valor: Int, min: Int, max: Int, modifier: Modifier, alCambiar: (Int) -> Unit) {
    val vibrar = LocalVibrar.current
    Row(modifier.cristal(RoundedCornerShape(14.dp)), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { if (valor > min) { vibrar(if (valor - 1 == min) Toque.TOPE else Toque.LIGERO); alCambiar(valor - 1) } }, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Rounded.Remove, "Menos", tint = if (valor > min) Jc.Oro else Jc.TextoSuave.copy(alpha = .4f))
        }
        Text("$valor s", fontFamily = Titulos, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        IconButton(onClick = { if (valor < max) { vibrar(if (valor + 1 == max) Toque.TOPE else Toque.LIGERO); alCambiar(valor + 1) } }, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Rounded.Add, "Más", tint = if (valor < max) Jc.Oro else Jc.TextoSuave.copy(alpha = .4f))
        }
    }
}

/** Vista previa en vivo de los controles con el tamaño elegido. */
@Composable
private fun VistaPreviaControles(k: Float) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = .35f)).padding(horizontal = 10.dp, vertical = 8.dp)) {
        Text("Vista previa", fontSize = 12.sp, color = Jc.TextoSuave)
        BarraProgreso(.35f, 217_000, k) { }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            BotonRedondo(Icons.Rounded.Shuffle, "Aleatorio", 46.dp * k) {}
            BotonRedondo(Icons.Rounded.SkipPrevious, "Anterior", 58.dp * k) {}
            BotonRedondo(Icons.Rounded.Pause, "Pausa", 76.dp * k, principal = true) {}
            BotonRedondo(Icons.Rounded.SkipNext, "Siguiente", 58.dp * k) {}
            BotonRedondo(Icons.Rounded.Repeat, "Repetir", 46.dp * k, encendido = true) {}
        }
    }
}

/** Entrada al Ambiente vivo: muestra el tema de ahorita. */
@Composable
private fun TarjetaAmbiente(onClick: () -> Unit) {
    val p = Jc.paleta
    val forma = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth().clip(forma)
            .background(Brush.linearGradient(listOf(Color(p.cielo[0]), Color(p.cielo[1]), Color(p.cielo[2]))))
            .border(1.dp, Color.White.copy(alpha = .25f), forma)
            .clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(p.emoji, fontSize = 34.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Ambiente vivo ✨", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text("Ahorita: ${p.nombre}. Temas por hora, según el sol, los tuyos y el neón de las carpetas.", fontSize = 13.sp, lineHeight = 17.sp, color = Color.White.copy(alpha = .9f))
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = Color.White, modifier = Modifier.size(28.dp))
    }
}

/** Una opción de estilo con su vista en miniatura (se toca toda la fila para elegirla). */
@Composable
private fun FilaEstilo(titulo: String, detalle: String, elegido: Boolean, vista: @Composable () -> Unit, alElegir: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp))
            .border(if (elegido) 2.dp else 1.dp, if (elegido) Jc.Oro else Jc.Texto.copy(alpha = .12f), RoundedCornerShape(16.dp))
            .clickable(onClick = alElegir).padding(12.dp),
    ) {
        Text((if (elegido) "✓ " else "") + titulo, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (elegido) Jc.Oro else Jc.Texto)
        Text(detalle, fontSize = 13.sp, lineHeight = 17.sp, color = Jc.TextoSuave)
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { vista() }
    }
}

@Composable
fun FilaInterruptor(titulo: String, detalle: String, valor: Boolean, cambio: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(titulo, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
            Text(detalle, fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = valor, onCheckedChange = cambio,
            colors = SwitchDefaults.colors(checkedThumbColor = Jc.sobre(Jc.Oro), checkedTrackColor = Jc.Oro, uncheckedTrackColor = Jc.Tarjeta2, uncheckedBorderColor = Color(0x33FFFFFF)),
        )
    }
}

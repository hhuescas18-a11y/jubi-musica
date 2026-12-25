package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.playback.Transmision
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.cristal
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import kotlin.math.roundToInt

/** Ventana «Mandar a…»: busca en tu Wi-Fi y te deja escoger dónde suena. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaTransmitir(vm: AppViewModel, alCerrar: () -> Unit) {
    val aparatos by vm.aparatos.collectAsState()
    val buscando by vm.buscandoAparatos.collectAsState()
    val estado by vm.transmision.collectAsState()
    val fiesta by vm.fiesta.collectAsState()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val calibracion by vm.calibracion.collectAsState()
    var revisando by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val pedirMicro = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { si ->
        if (si) vm.calibrarFiesta() else vm.aviso("Sin el micrófono no puedo escuchar las bocinas. Puedes usar «Comprobar de oído» y mover el ajuste fino a mano.")
    }
    DisposableEffect(Unit) {
        vm.buscarAparatos()
        onDispose { vm.dejarDeBuscarAparatos() }
    }
    val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = alCerrar, sheetState = hoja, containerColor = Jc.Fondo2) {
        ContenidoTransmitir(
            aparatos, buscando, estado,
            Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()),
            alElegir = { a -> if (estado.aparato?.id != a.id) vm.transmitir(a) },
            alCelular = { if (estado.aparato != null) vm.dejarDeTransmitir(); alCerrar() },
            alBuscar = { vm.buscarAparatos() },
            alVolumen = { vm.ponerVolumenTele(it) },
            alBluetooth = { abrirBluetooth(ctx) },
            fiesta = fiesta,
            alFiesta = { vm.empezarFiesta(it) },
            alFiestaVolumen = { id, v -> vm.fiestaVolumen(id, v) },
            alFiestaAjuste = { id, ms -> vm.fiestaAjuste(id, ms) },
            alAplausos = { vm.pruebaAplausos(it) },
            alCalibrar = {
                // el micrófono se pide solo aquí, cuando tú lo usas
                if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) vm.calibrarFiesta()
                else pedirMicro.launch(android.Manifest.permission.RECORD_AUDIO)
            },
            calibracion = calibracion,
            alCalibracionVista = { vm.calibracionVista() },
            alRevisar = { revisando = true; vm.diagnosticarTele() },
        )
    }
    if (revisando) HojaRevisarTele(vm, ctx) { revisando = false; vm.diagnosticoVisto() }
}

/** «Revisar mi tele»: paso a paso por qué no aparece o no suena, y qué hacer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HojaRevisarTele(vm: AppViewModel, ctx: android.content.Context, alCerrar: () -> Unit) {
    val d by vm.diagnostico.collectAsState()
    val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = alCerrar, sheetState = hoja, containerColor = Jc.Fondo2) {
        ContenidoRevisarTele(
            d, Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()),
            alOtraVez = { vm.diagnosticarTele() },
            alProbar = { vm.probarSonidoRoku(it) },
            alInstalar = { vm.instalarPlayOnRoku(it) },
            alSmartView = { abrirSmartView(ctx) },
            alCopiar = {
                val texto = d.pasos.joinToString("\n") { (if (it.bien == true) "✓ " else if (it.bien == false) "✗ " else "• ") + it.titulo + ": " + it.detalle } + "\n→ " + d.conclusion
                runCatching {
                    (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                        .setPrimaryClip(android.content.ClipData.newPlainText("Revisión de mi tele", texto))
                }
                vm.aviso("Copiado. Pégalo en el chat para que lo revisemos.")
            },
        )
    }
}

@Composable
fun ContenidoRevisarTele(
    d: Transmision.Diagnostico, modifier: Modifier,
    alOtraVez: () -> Unit, alProbar: (String) -> Unit, alInstalar: (String) -> Unit, alSmartView: () -> Unit, alCopiar: () -> Unit,
) {
    val verde = Color(0xFF5BE38A)
    Column(modifier.padding(horizontal = 18.dp).padding(bottom = 22.dp)) {
        Text("🔍 Revisar mi tele", fontFamily = Titulos, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
        Text("Reviso tu Wi-Fi paso a paso y te digo qué pasa y qué hacer.", fontSize = 13.sp, lineHeight = 17.sp, color = Jc.TextoSuave)
        if (d.andando) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(50)), color = Jc.Oro, trackColor = Jc.Linea)
            Text(d.avance, fontSize = 14.sp, color = Jc.Texto, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(10.dp))
        d.pasos.forEach { p ->
            val forma = RoundedCornerShape(16.dp)
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(forma).background(Jc.Cristal).border(1.dp, when (p.bien) { true -> verde.copy(alpha = .5f); false -> Jc.Rojo.copy(alpha = .6f); null -> Jc.BordeCristal }, forma).padding(12.dp)) {
                Text(when (p.bien) { true -> "✓"; false -> "✗"; null -> "•" }, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = when (p.bien) { true -> verde; false -> Jc.Rojo; null -> Jc.TextoSuave }, modifier = Modifier.width(28.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.titulo, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
                    Text(p.detalle, fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave)
                }
            }
        }
        if (!d.andando && d.conclusion.isNotBlank()) {
            val forma = RoundedCornerShape(18.dp)
            Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(forma).background(Jc.Oro.copy(alpha = .14f)).border(1.dp, Jc.Oro.copy(alpha = .5f), forma).padding(14.dp)) {
                Text("👉 Qué hacer", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
                Text(d.conclusion, fontSize = 14.sp, lineHeight = 19.sp, color = Jc.Texto, modifier = Modifier.padding(top = 4.dp))
            }
            d.rokus.filter { it.codigoInfo != -1 }.forEach { r ->
                Text(r.nombre ?: r.base.removePrefix("http://"), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Jc.Oro, modifier = Modifier.padding(top = 12.dp))
                com.vidayretiroconh.jubimusica.ui.components.BotonOro("🔔 Probar sonido en la tele", null, Modifier.fillMaxWidth().padding(top = 6.dp)) { alProbar(r.base) }
                if (r.tienePlayOnRoku != true) BotonBorde("Instalar Play on Roku", null, Modifier.fillMaxWidth().padding(top = 8.dp)) { alInstalar(r.base) }
            }
            Spacer(Modifier.height(12.dp))
            BotonBorde("📱 Plan B: duplicar pantalla (Smart View)", null, Modifier.fillMaxWidth()) { alSmartView() }
            Text("Smart View manda tu pantalla completa (con el sonido) a la Roku. Siempre funciona en Samsung, aunque la app no pueda controlarla.",
                fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp))
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotonBorde("Revisar otra vez", Icons.Rounded.Refresh, Modifier.weight(1f)) { alOtraVez() }
                BotonBorde("Copiar resultado", null, Modifier.weight(1f)) { alCopiar() }
            }
        }
    }
}

/** Abre Smart View de Samsung (o la pantalla de transmitir de Android si no hay). */
fun abrirSmartView(ctx: android.content.Context) {
    val pm = ctx.packageManager
    val intentos = listOfNotNull(
        pm.getLaunchIntentForPackage("com.samsung.android.smartmirroring"),
        android.content.Intent("android.settings.CAST_SETTINGS"),
        android.content.Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS),
    )
    for (i in intentos) {
        if (runCatching { ctx.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)) return
    }
}

@Composable
fun ContenidoTransmitir(
    aparatos: List<Transmision.Aparato>, buscando: Boolean, estado: Transmision.Estado, modifier: Modifier,
    alElegir: (Transmision.Aparato) -> Unit, alCelular: () -> Unit, alBuscar: () -> Unit, alVolumen: (Float) -> Unit,
    alBluetooth: () -> Unit = {},
    fiesta: com.vidayretiroconh.jubimusica.playback.Fiesta.Estado = com.vidayretiroconh.jubimusica.playback.Fiesta.Estado(),
    alFiesta: (List<Transmision.Aparato>) -> Unit = {},
    alFiestaVolumen: (String, Float) -> Unit = { _, _ -> },
    alFiestaAjuste: (String, Long) -> Unit = { _, _ -> },
    alAplausos: (Boolean) -> Unit = {},
    alCalibrar: () -> Unit = {},
    calibracion: List<com.vidayretiroconh.jubimusica.playback.Fiesta.Calibracion>? = null,
    alCalibracionVista: () -> Unit = {},
    alRevisar: () -> Unit = {},
    armandoInicial: Boolean = false,
    escogidosIniciales: Set<String> = emptySet(),
) {
    if (estado.aparato?.tipo == Transmision.Tipo.FIESTA) {
        PanelFiesta(estado, fiesta, modifier, alCelular, alFiestaVolumen, alFiestaAjuste, alAplausos, alCalibrar, calibracion, alCalibracionVista)
        return
    }
    var armando by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(armandoInicial) }
    var escogidos by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(escogidosIniciales) }
    Column(modifier.padding(horizontal = 18.dp).padding(bottom = 22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (estado.aparato != null) Icons.Rounded.CastConnected else Icons.Rounded.Cast, null, tint = Jc.Oro, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Mandar a…", fontFamily = Titulos, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
                Text("Tus teles, Nest Hub y bocinas de este Wi-Fi", fontSize = 13.sp, lineHeight = 17.sp, color = Jc.TextoSuave)
            }
            if (!buscando) IconButton(onClick = alBuscar) { Icon(Icons.Rounded.Refresh, "Buscar otra vez", tint = Jc.Oro, modifier = Modifier.size(28.dp)) }
        }
        Spacer(Modifier.height(10.dp))
        if (buscando) {
            LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)), color = Jc.Oro, trackColor = Jc.Linea)
            Text("Buscando en tu Wi-Fi…", fontSize = 13.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(6.dp))
        }

        // ── este celular ──
        FilaAparato(
            emoji = "📱", nombre = "Este celular", detalle = if (estado.aparato == null) "Aquí suena ahora" else "Regresar la música aquí",
            marca = null, elegido = estado.aparato == null, conectando = false, alTocar = alCelular,
        )
        // ── fiesta en toda la casa ──
        if (aparatos.size >= 2) {
            val forma = RoundedCornerShape(20.dp)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(forma)
                    .background(Brush.linearGradient(listOf(Color(0xFFE040FB).copy(alpha = if (armando) .55f else .32f), Color(0xFFFFB300).copy(alpha = .25f), Jc.Tarjeta)))
                    .border(1.dp, if (armando) Jc.Oro else Jc.BordeCristal, forma)
                    .clickable { armando = !armando }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("🎉", fontSize = 30.sp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Fiesta en toda la casa", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
                    Text(if (armando) "Escoge los aparatos y empieza la fiesta" else "La misma canción en varios aparatos a la vez, sincronizados",
                        fontSize = 13.sp, lineHeight = 17.sp, color = Jc.TextoSuave)
                }
            }
        }
        aparatos.forEach { a ->
            val esEste = estado.aparato?.id == a.id
            FilaAparato(
                emoji = a.emoji, nombre = a.nombre,
                detalle = if (esEste) (if (estado.conectando) "Conectando…" else if (estado.sonando) "Sonando aquí" else "Conectado · en pausa") else a.detalle,
                marca = when (a.tipo) { Transmision.Tipo.GOOGLE -> "Google"; Transmision.Tipo.ROKU -> "Roku"; Transmision.Tipo.TELE -> "Tele"; Transmision.Tipo.FIESTA -> "Fiesta" },
                elegido = if (armando) a.id in escogidos else esEste,
                conectando = !armando && esEste && estado.conectando,
                marcado = if (armando) a.id in escogidos else null,
                alTocar = { if (armando) escogidos = if (a.id in escogidos) escogidos - a.id else escogidos + a.id else alElegir(a) },
            )
        }
        if (armando) {
            val lista = aparatos.filter { it.id in escogidos }
            if (lista.isNotEmpty() && lista.all { it.tipo == Transmision.Tipo.GOOGLE }) {
                Text(
                    "💡 Solo con aparatos de Google: si armas un grupo en la app Google Home, Google los sincroniza perfecto y el grupo sale en esta lista como un aparato más.",
                    fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            com.vidayretiroconh.jubimusica.ui.components.BotonOro(
                if (lista.size < 2) "Escoge 2 o más aparatos" else "🎉 Empezar la fiesta (${lista.size})", null, Modifier.fillMaxWidth(), habilitado = lista.size >= 2,
            ) { alFiesta(lista); armando = false; escogidos = emptySet() }
            Text("La Alexa (Echo) no puede entrar a la fiesta: solo funciona por Bluetooth.", fontSize = 12.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp))
        }

        // ── Bluetooth: Alexa/Echo, bocinas y audífonos ──
        FilaAparato(
            emoji = "🔵", nombre = "Bluetooth: Alexa, bocinas y audífonos",
            detalle = "Echo Dot y bocinas se conectan por Bluetooth. Ahí sí funcionan el ecualizador, los efectos y todo.",
            marca = null, elegido = false, conectando = false, alTocar = alBluetooth,
        )
        Text(
            "Para tu Echo: dile «Alexa, empareja» y luego escógela en la lista de Bluetooth de tu celular.",
            fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 4.dp),
        )

        // ── revisar mi tele ──
        FilaAparato(
            emoji = "🔍", nombre = "¿No aparece o no suena tu tele? Revísala",
            detalle = "Te digo paso a paso qué pasa en tu Wi-Fi y qué hacer (Roku, Samsung, LG…).",
            marca = null, elegido = false, conectando = false, alTocar = alRevisar,
        )

        // ── volumen del aparato ──
        AnimatedVisibility(estado.aparato != null && estado.volumen >= 0f) {
            Column(Modifier.padding(top = 12.dp)) {
                Text("Volumen de ${estado.aparato?.nombre ?: ""}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Jc.Oro)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VolumeDown, null, tint = Jc.TextoSuave)
                    Slider(
                        value = estado.volumen.coerceIn(0f, 1f), onValueChange = alVolumen, modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = Jc.Oro, activeTrackColor = Jc.Oro, inactiveTrackColor = Jc.Linea),
                    )
                    Icon(Icons.Rounded.VolumeUp, null, tint = Jc.TextoSuave)
                    Text("${(estado.volumen * 100).roundToInt()} %", fontSize = 13.sp, color = Jc.Texto, modifier = Modifier.padding(start = 6.dp))
                }
                Text("También puedes usar los botones de volumen de tu celular.", fontSize = 12.sp, color = Jc.TextoSuave)
            }
        }

        // ── no aparece nada (o falta alguno) ──
        var ayuda by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        if (!buscando && aparatos.isNotEmpty() && !ayuda) {
            Text(
                "¿No aparece algún aparato? Ver ayuda", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Jc.Oro,
                modifier = Modifier.padding(top = 10.dp).clip(RoundedCornerShape(8.dp)).clickable { ayuda = true }.padding(6.dp),
            )
        }
        if (!buscando && (aparatos.isEmpty() || ayuda)) {
            Column(
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Jc.Cristal).padding(14.dp),
            ) {
                Text("¿No aparece tu aparato?", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
                listOf(
                    "Revisa que tu celular y el aparato estén en el mismo Wi-Fi.",
                    "Prende la tele (no basta con el modo de espera en algunas).",
                    "En teles Samsung: Configuración → Conexión → Administrador de dispositivos externos → permite compartir contenido.",
                    "En teles Roku: Configuración → Sistema → Configuración avanzada del sistema → Control por aplicaciones móviles → Activado (y «Acceso a la red: Predeterminado»).",
                    "Si nada funciona, usa Smart View desde la cortina de tu celular: se ve tu pantalla completa en la tele.",
                ).forEach { Text("• $it", fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp)) }
                Spacer(Modifier.height(10.dp))
                BotonBorde("Buscar otra vez", Icons.Rounded.Refresh, Modifier.fillMaxWidth()) { alBuscar() }
            }
        }

        // ── lo que hay que saber ──
        Column(Modifier.padding(top = 14.dp)) {
            listOf(
                "🎮 El aparato toca la música y tu celular es el control: pausa, adelanta y ve la letra aquí.",
                "🎤 Con el karaoke prendido se manda sin la voz.",
                "🎚️ El ecualizador, los efectos de sonido y la velocidad se quedan en el celular.",
            ).forEach { Text(it, fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp)) }
        }
    }
}

@Composable
private fun FilaAparato(emoji: String, nombre: String, detalle: String, marca: String?, elegido: Boolean, conectando: Boolean, marcado: Boolean? = null, alTocar: () -> Unit) {
    val forma = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(forma)
            .background(if (elegido) Brush.linearGradient(listOf(Jc.Oro.copy(alpha = .35f), Jc.Tarjeta)) else Brush.linearGradient(listOf(Jc.Cristal, Jc.Cristal)))
            .border(1.dp, if (elegido) Jc.Oro else Jc.BordeCristal, forma)
            .clickable(onClick = alTocar).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(50.dp).clip(CircleShape).background(Jc.Tarjeta2), contentAlignment = Alignment.Center) { Text(emoji, fontSize = 26.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(nombre, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (marca != null) {
                    Text(marca, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Jc.Oro,
                        modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, Jc.Oro.copy(alpha = .6f), RoundedCornerShape(50)).padding(horizontal = 7.dp, vertical = 1.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(detalle, fontSize = 13.sp, lineHeight = 17.sp, color = Jc.TextoSuave, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
        }
        when {
            marcado != null -> Icon(
                if (marcado) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                if (marcado) "En la fiesta" else "Fuera de la fiesta", tint = if (marcado) Jc.Oro else Jc.TextoSuave, modifier = Modifier.size(28.dp),
            )
            conectando -> CircularProgressIndicator(Modifier.size(24.dp), color = Jc.Oro, strokeWidth = 3.dp)
            elegido -> Icon(Icons.Rounded.CheckCircle, "Aquí suena", tint = Jc.Oro, modifier = Modifier.size(28.dp))
        }
    }
}

/** Franja que se ve en el reproductor mientras la música suena en otro aparato. */
@Composable
fun BarraTransmision(vm: AppViewModel, alAbrir: () -> Unit) {
    val e by vm.transmision.collectAsState()
    val a = e.aparato ?: return
    Row(
        Modifier.padding(horizontal = 14.dp, vertical = 4.dp).fillMaxWidth().cristal(RoundedCornerShape(50), activo = true)
            .clickable(onClick = alAbrir).padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(a.emoji, fontSize = 18.sp)
        Spacer(Modifier.width(6.dp))
        Text(
            if (e.conectando) "Conectando con ${a.nombre}…" else "Sonando en ${a.nombre}",
            fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { vm.volumenTele(-.05f) }, modifier = Modifier.size(40.dp)) { Icon(Icons.Rounded.VolumeDown, "Bajar volumen de la tele", tint = Jc.OroClaro) }
        IconButton(onClick = { vm.volumenTele(.05f) }, modifier = Modifier.size(40.dp)) { Icon(Icons.Rounded.VolumeUp, "Subir volumen de la tele", tint = Jc.OroClaro) }
    }
}

/** Abre la lista de Bluetooth del celular (para conectar una Alexa/Echo, bocinas o audífonos). */
fun abrirBluetooth(ctx: android.content.Context) {
    runCatching {
        ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** La fiesta andando: «listos X de N», cómo va cada aparato, calibrar con micrófono y comprobar de oído. */
@Composable
private fun PanelFiesta(
    estado: Transmision.Estado, fiesta: com.vidayretiroconh.jubimusica.playback.Fiesta.Estado, modifier: Modifier,
    alTerminar: () -> Unit, alVolumen: (String, Float) -> Unit, alAjuste: (String, Long) -> Unit, alAplausos: (Boolean) -> Unit,
    alCalibrar: () -> Unit, calibracion: List<com.vidayretiroconh.jubimusica.playback.Fiesta.Calibracion>?, alCalibracionVista: () -> Unit,
) {
    val total = fiesta.miembros.size
    val verde = Color(0xFF5BE38A)
    Column(modifier.padding(horizontal = 18.dp).padding(bottom = 22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🎉", fontSize = 34.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Fiesta en $total aparatos", fontFamily = Titulos, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
                Text("Todos cargan la canción en pausa, esperan a que TODOS digan «listo» y arrancan en el mismo milisegundo.",
                    fontSize = 13.sp, lineHeight = 17.sp, color = Jc.TextoSuave)
            }
        }

        // ── preparando: listos X de N ──
        if (fiesta.preparando && fiesta.calibrando == null) {
            val forma = RoundedCornerShape(20.dp)
            Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(forma).background(Jc.Oro.copy(alpha = .12f)).border(1.dp, Jc.Oro.copy(alpha = .45f), forma).padding(14.dp)) {
                Text(if (fiesta.listos >= total && total > 0) "¡Todos listos! Arrancando juntos…" else "Listos: ${fiesta.listos} de $total",
                    fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Jc.OroClaro)
                LinearProgressIndicator(
                    progress = { if (total == 0) 0f else fiesta.listos / total.toFloat() },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).height(8.dp).clip(RoundedCornerShape(50)), color = Jc.Oro, trackColor = Jc.Linea,
                )
                Text("Nadie arranca hasta que todos estén listos.", fontSize = 13.sp, color = Jc.TextoSuave)
            }
        }
        // ── calibrando con micrófono ──
        fiesta.calibrando?.let { t ->
            val forma = RoundedCornerShape(20.dp)
            Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(forma).background(Color(0xFF3A7BFF).copy(alpha = .14f)).border(1.dp, Color(0xFF7FA8FF).copy(alpha = .5f), forma).padding(14.dp)) {
                Text(t, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(50)), color = Color(0xFF7FA8FF), trackColor = Jc.Linea)
                Text("🤫 Silencio por favor: no hables y deja el celular quieto donde vas a estar.", fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave)
            }
        }
        // ── resultado de la calibración ──
        calibracion?.let { r ->
            val forma = RoundedCornerShape(20.dp)
            Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(forma).background(Jc.Cristal).border(1.dp, verde.copy(alpha = .5f), forma).padding(14.dp)) {
                val bien = r.count { it.retrasoMs != null }
                Text(if (bien == r.size && bien > 0) "🎤 Calibración lista" else "🎤 Calibración: $bien de ${r.size}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
                r.forEach { c ->
                    Text((if (c.retrasoMs != null) "✓ " else "⚠️ ") + c.nombre + ": " + c.nota, fontSize = 13.sp, lineHeight = 18.sp,
                        color = if (c.retrasoMs != null) Jc.Texto else Jc.Rojo, modifier = Modifier.padding(top = 4.dp))
                }
                if (bien > 0) Text("Ya puse el ajuste fino de cada una. La música sigue donde iba.", fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp))
                BotonBorde("Entendido", null, Modifier.fillMaxWidth().padding(top = 8.dp)) { alCalibracionVista() }
            }
        }

        Spacer(Modifier.height(8.dp))
        val hayLider = fiesta.miembros.any { it.lider }
        fiesta.miembros.forEach { m -> TarjetaMiembro(m, hayLider, alVolumen, alAjuste) }

        // ── calibrar con micrófono (lo más preciso) ──
        if (fiesta.calibrando == null) Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Jc.Cristal).padding(14.dp)) {
            Text("🎤 Calibrar con el micrófono", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
            Text(
                "Cada bocina tarda distinto en sacar el sonido (eso no lo puede decir ningún aparato). Párate donde vas a estar, " +
                    "en silencio: suenan 4 golpecitos en cada bocina, una por una, el celular escucha cuándo salen de verdad y pone solo el ajuste fino de cada una. " +
                    "Toma unos 10 segundos por bocina. No se graba ni se guarda nada.",
                fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
            )
            com.vidayretiroconh.jubimusica.ui.components.BotonOro("Calibrar ahora", null, Modifier.fillMaxWidth(), habilitado = !fiesta.preparando) { alCalibrar() }
        }

        // ── comprobar de oído ──
        Column(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Jc.Cristal).padding(14.dp)) {
            Text("👂 Comprobar de oído", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
            Text(
                "Suena un golpe cada segundo en todas. Si una se oye DESPUÉS, súbele su «ajuste fino»; si se oye ANTES, bájaselo, hasta oír un solo golpe. Se guarda para la próxima fiesta.",
                fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
            )
            if (fiesta.prueba) com.vidayretiroconh.jubimusica.ui.components.BotonOro("Terminar la prueba y volver a la música", null, Modifier.fillMaxWidth()) { alAplausos(false) }
            else BotonBorde("👏 Poner los golpes", null, Modifier.fillMaxWidth()) { alAplausos(true) }
        }
        Spacer(Modifier.height(12.dp))
        BotonBorde("Terminar la fiesta (regresar al celular)", null, Modifier.fillMaxWidth()) { alTerminar() }
        Text(
            "🎚️ El ecualizador y los efectos de sonido se quedan en el celular. La Alexa (Echo) solo funciona por Bluetooth.",
            fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 10.dp),
        )
    }
}

@Composable
private fun TarjetaMiembro(
    m: com.vidayretiroconh.jubimusica.playback.Fiesta.EstadoMiembro, hayLider: Boolean,
    alVolumen: (String, Float) -> Unit, alAjuste: (String, Long) -> Unit,
) {
    val e = m.errorMs
    val verde = Color(0xFF5BE38A); val amarillo = Color(0xFFFFC857)
    val (texto, color) = when {
        !m.vivo || m.fase == com.vidayretiroconh.jubimusica.playback.Fiesta.Fase.FALLO -> "⚠️ No contestó (sigue la fiesta sin él)" to Jc.Rojo
        m.fase == com.vidayretiroconh.jubimusica.playback.Fiesta.Fase.CONECTANDO -> "🔌 Conectando…" to Jc.TextoSuave
        m.fase == com.vidayretiroconh.jubimusica.playback.Fiesta.Fase.CARGANDO -> "⏳ Cargando la canción…" to Jc.TextoSuave
        m.fase == com.vidayretiroconh.jubimusica.playback.Fiesta.Fase.PAUSA -> "⏸ En pausa" to Jc.TextoSuave
        m.lider -> "👑 Marca el ritmo: los demás le caen exacto" to Jc.Oro
        m.fase == com.vidayretiroconh.jubimusica.playback.Fiesta.Fase.LISTO -> (if (hayLider) "✅ Listo · esperando a la Roku" else "✅ Listo · esperando a los demás") to verde
        m.fase == com.vidayretiroconh.jubimusica.playback.Fiesta.Fase.AFINANDO -> "🎯 Afinando: vuelve en un segundo" to amarillo
        m.fase == com.vidayretiroconh.jubimusica.playback.Fiesta.Fase.JUNTOS && e != null -> "✓ Juntos · ±${kotlin.math.abs(e)} ms" to verde
        else -> "🎵 Sonando · midiendo…" to amarillo
    }
    val forma = RoundedCornerShape(20.dp)
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(forma).background(Jc.Cristal).border(1.dp, Jc.BordeCristal, forma).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(Jc.Tarjeta2), contentAlignment = Alignment.Center) { Text(m.emoji, fontSize = 22.sp) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(m.nombre, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(texto, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, color = color, maxLines = 3)
            }
        }
        if (!m.id.startsWith("r:")) Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.VolumeDown, null, tint = Jc.TextoSuave, modifier = Modifier.size(20.dp))
            Slider(m.volumen.coerceIn(0f, 1f), { alVolumen(m.id, it) }, Modifier.weight(1f),
                colors = SliderDefaults.colors(thumbColor = Jc.Oro, activeTrackColor = Jc.Oro, inactiveTrackColor = Jc.Linea))
            Text("${(m.volumen * 100).roundToInt()} %", fontSize = 12.sp, color = Jc.Texto, modifier = Modifier.width(44.dp))
        } else Text("Volumen: con el control de la tele.", fontSize = 12.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp))
        Text(
            "Ajuste fino: ${if (m.ajusteMs > 0) "+" else ""}${m.ajusteMs} ms" + when {
                m.ajusteMs > 0 -> " (su bocina tarda más: arranca antes)"; m.ajusteMs < 0 -> " (arranca después)"; else -> ""
            },
            fontSize = 13.sp, lineHeight = 17.sp, color = Jc.Texto, modifier = Modifier.padding(top = 2.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("−", fontSize = 22.sp, color = Jc.Oro, modifier = Modifier.clip(CircleShape).clickable { alAjuste(m.id, m.ajusteMs - 5) }.padding(horizontal = 12.dp))
            Slider(m.ajusteMs.toFloat().coerceIn(-500f, 1000f), { alAjuste(m.id, (it / 5).roundToInt() * 5L) }, Modifier.weight(1f), valueRange = -500f..1000f,
                colors = SliderDefaults.colors(thumbColor = Jc.OroClaro, activeTrackColor = Jc.OroClaro.copy(alpha = .6f), inactiveTrackColor = Jc.Linea))
            Text("+", fontSize = 22.sp, color = Jc.Oro, modifier = Modifier.clip(CircleShape).clickable { alAjuste(m.id, m.ajusteMs + 5) }.padding(horizontal = 12.dp))
        }
    }
}

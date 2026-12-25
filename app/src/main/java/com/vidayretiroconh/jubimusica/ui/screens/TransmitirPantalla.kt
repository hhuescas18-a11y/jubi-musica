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
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var revisando by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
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
            alInstalar = { vm.instalarAsistenteRoku(it) },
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
                if (r.tieneAsistente != true) BotonBorde("Instalar Media Assistant (gratis)", null, Modifier.fillMaxWidth().padding(top = 8.dp)) { alInstalar(r.base) }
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
    alRevisar: () -> Unit = {},
) {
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
        aparatos.forEach { a ->
            val esEste = estado.aparato?.id == a.id
            FilaAparato(
                emoji = a.emoji, nombre = a.nombre,
                detalle = if (esEste) (if (estado.conectando) "Conectando…" else if (estado.sonando) "Sonando aquí" else "Conectado · en pausa") else a.detalle,
                marca = when (a.tipo) { Transmision.Tipo.GOOGLE -> "Google"; Transmision.Tipo.ROKU -> "Roku"; Transmision.Tipo.TELE -> "Tele" },
                elegido = esEste,
                conectando = esEste && estado.conectando,
                alTocar = { alElegir(a) },
            )
        }
        // ── Bluetooth: bocinas y audífonos ──
        FilaAparato(
            emoji = "🔵", nombre = "Bluetooth: bocinas y audífonos",
            detalle = "Abre la lista de Bluetooth de tu celular para conectarlos. Por Bluetooth funcionan el ecualizador y los efectos.",
            marca = null, elegido = false, conectando = false, alTocar = alBluetooth,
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
                if (marcado) "Escogido" else "Sin escoger", tint = if (marcado) Jc.Oro else Jc.TextoSuave, modifier = Modifier.size(28.dp),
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

/** Abre la lista de Bluetooth del celular (para conectar bocinas o audífonos). */
fun abrirBluetooth(ctx: android.content.Context) {
    runCatching {
        ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

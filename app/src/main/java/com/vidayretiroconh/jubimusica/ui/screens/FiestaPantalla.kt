@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.vidayretiroconh.jubimusica.ui.screens

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vidayretiroconh.jubimusica.R
import com.vidayretiroconh.jubimusica.fiesta.Fiesta
import com.vidayretiroconh.jubimusica.fiesta.Invitacion
import com.vidayretiroconh.jubimusica.fiesta.ServidorFiesta
import com.vidayretiroconh.jubimusica.fiesta.WifiFiesta
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonOro
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.components.cristal
import com.vidayretiroconh.jubimusica.ui.theme.Caricatura
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import kotlinx.coroutines.delay

/**
 * La pantalla del DJ: abrir la fiesta, el QR, invitar por WhatsApp, ver quién llegó,
 * los pedidos, la ruleta y terminarla. Tus amigos solo ven la letra; tú controlas todo.
 */
@Composable
fun PantallaFiesta(vm: AppViewModel) {
    val f by Fiesta.estado.collectAsState()
    val wifi by WifiFiesta.estado.collectAsState()
    val ctx = LocalContext.current
    val vibrar = LocalVibrar.current
    var confirmarFin by remember { mutableStateOf(false) }
    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.all { it }) WifiFiesta.prender(ctx) else vm.aviso("Sin ese permiso no puedo crear el Wi-Fi de la fiesta.")
    }
    // la dirección cambia si te conectas o desconectas del Wi-Fi: se revisa sola
    LaunchedEffect(f.activa) { while (f.activa) { Fiesta.refrescarRed(); delay(4000) } }

    Box(Modifier.fillMaxSize().background(Jc.FondoBrillo)) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.regresar() }) { Icon(Icons.Rounded.ArrowBack, "Regresar", tint = Jc.Texto, modifier = Modifier.size(28.dp)) }
                    Text("Fiesta Cocoteando 🍻", fontFamily = Caricatura, fontSize = 24.sp, color = Color(0xFFFFD6EC), modifier = Modifier.weight(1f))
                }
            }
            if (!f.activa) {
                // el resumen solo si de verdad hubo fiesta (alguien entró o sonaron canciones)
                val ultima = f.ultimoResumen?.takeIf { it.canciones > 0 || it.invitados > 0 }
                item { Portada(ultima != null) }
                ultima?.let { r ->
                    item { TarjetaResumen(r) { Invitacion.compartir(ctx, Invitacion.recuerdo(ctx, r), "¡Estuvo buena la fiesta con Cocoteando ATM! 🍻🎤", "recuerdo-fiesta", soloWhatsApp = false) } }
                }
                item {
                    BotonOro(if (ultima != null) "¡Otra fiesta!" else "¡Arma la fiesta!", null, Modifier.fillMaxWidth()) {
                        vibrar(Toque.EXITO); vm.abrirFiesta()
                    }
                }
                item { ComoFunciona() }
            } else {
                item { TarjetaQr(f, wifi, ctx) { vm.aviso(it) } }
                item { RedDeLaFiesta(f, wifi, ctx, pedirPermiso) }
                item { BateriaYSueno(ctx) }
                item { Invitados(f) }
                if (f.pedidos.isNotEmpty()) item { Pedidos(f.pedidos) }
                item { Acciones(f) { vm.aviso(it) } }
                item { Mensajes(f) { vm.aviso(it) } }
                item { Opciones(f) }
                item {
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xFFFF5F86))
                            .border(3.dp, Color(0xFF2A1238), RoundedCornerShape(22.dp))
                            .clickable { vibrar(Toque.CLIC); confirmarFin = true }.padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("Terminar la fiesta", fontFamily = Caricatura, fontSize = 19.sp, color = Color.White) }
                }
            }
        }
    }
    if (confirmarFin) AlertDialog(
        onDismissRequest = { confirmarFin = false },
        containerColor = Jc.Tarjeta,
        title = { Text("¿Terminar la fiesta?", fontFamily = Caricatura, fontSize = 22.sp, color = Jc.OroClaro) },
        text = { Text("A todos les sale la despedida con el resumen de la noche. Para otra fiesta se crea un QR nuevo.", fontSize = 16.sp, color = Jc.Texto) },
        confirmButton = { TextButton(onClick = { confirmarFin = false; vm.terminarFiesta() }) { Text("Sí, terminarla", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF7E9B)) } },
        dismissButton = { TextButton(onClick = { confirmarFin = false }) { Text("Seguir la fiesta", fontSize = 17.sp, color = Jc.Texto) } },
    )
}

@Composable
private fun Portada(despues: Boolean) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.jubi_fiesta), "Jubi y los cocos", Modifier.fillMaxWidth(.78f))
        Text(
            if (despues) "¿Le seguimos?" else "Todos con la letra en su celular",
            fontFamily = Caricatura, fontSize = 24.sp, color = Color(0xFFFFD6EC), textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Tus amigos escanean tu QR y ven la letra de lo que suena, al mismo tiempo que tú. Hoy pone la música 🎧 DJ Cocoteando.",
            fontSize = 15.sp, lineHeight = 21.sp, color = Jc.TextoSuave, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ComoFunciona() {
    Column(Modifier.fillMaxWidth().cristal(RoundedCornerShape(22.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Así funciona", fontFamily = Caricatura, fontSize = 18.sp, color = Jc.OroClaro)
        listOf(
            "📶" to "Todos en el mismo Wi-Fi que tú, o en «el Wi-Fi de la fiesta» que crea tu celular (no gasta tus datos).",
            "📲" to "Escanean tu QR o les mandas la invitación por WhatsApp. No instalan nada.",
            "🔒" to "Solo ven la letra. Nunca tu menú, tus notificaciones ni nada más de tu celular.",
            "🎨" to "Cada quien acomoda su pantalla: tamaño de letra, fondo y colores. Eso no cambia la tuya.",
            "🍻" to "Mandan reacciones y piden canciones; tú decides qué se pone.",
            "🔋" to "Sigue aunque salgas de la app o apagues la pantalla, mientras suene la música.",
        ).forEach { (e, t) ->
            Row { Text(e, fontSize = 20.sp); Spacer(Modifier.width(10.dp)); Text(t, fontSize = 14.5.sp, lineHeight = 20.sp, color = Jc.Texto) }
        }
    }
}

@Composable
private fun TarjetaResumen(r: Fiesta.Resumen, compartir: () -> Unit) {
    Column(Modifier.fillMaxWidth().cristal(RoundedCornerShape(22.dp), activo = true).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("¡Estuvo buena la fiesta! 🍻", fontFamily = Caricatura, fontSize = 21.sp, color = Jc.OroClaro, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        val dur = r.duracionMs.let { if (it >= 3_600_000) "${it / 3_600_000} h ${it % 3_600_000 / 60_000} m" else "${(it / 60_000).coerceAtLeast(1)} min" }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Dato(r.canciones.toString(), "canciones", Modifier.weight(1f)); Dato(dur, "de fiesta", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Dato(r.invitados.toString(), "cocos en la fiesta", Modifier.weight(1f)); Dato("${r.reacciones} 🍻", "reacciones", Modifier.weight(1f))
        }
        r.masCoreada?.let { Spacer(Modifier.height(8.dp)); Text("🏆 La más coreada: $it", fontSize = 15.sp, color = Jc.Texto, textAlign = TextAlign.Center) }
        Spacer(Modifier.height(12.dp))
        BotonBorde("Compartir el recuerdo", Icons.Rounded.Share, Modifier.fillMaxWidth(), onClick = compartir)
    }
}

@Composable
private fun Dato(n: String, t: String, m: Modifier) {
    Column(m.clip(RoundedCornerShape(16.dp)).background(Color(0x99231540)).border(1.dp, Color(0x66FFC83D), RoundedCornerShape(16.dp)).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(n, fontFamily = Caricatura, fontSize = 22.sp, color = Jc.Oro, maxLines = 1)
        Text(t, fontSize = 12.5.sp, color = Jc.TextoSuave, textAlign = TextAlign.Center)
    }
}

@Composable
private fun TarjetaQr(f: Fiesta.Estado, wifi: WifiFiesta.Estado, ctx: Context, aviso: (String) -> Unit) {
    val vibrar = LocalVibrar.current
    Column(Modifier.fillMaxWidth().cristal(RoundedCornerShape(24.dp), activo = true).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFFF4F7E)))
            Spacer(Modifier.width(8.dp))
            Text("EN VIVO · ${f.conectados} ${if (f.conectados == 1) "coco" else "cocos"} en la fiesta", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFD0DC))
        }
        Spacer(Modifier.height(12.dp))
        val url = f.url
        val wifiRed = (wifi as? WifiFiesta.Estado.Prendido)?.red
        if (url == null) {
            Text("📶 Conéctate a un Wi-Fi o crea «el Wi-Fi de la fiesta» (abajo) para que tus amigos puedan entrar.", fontSize = 15.sp, lineHeight = 21.sp, color = Jc.Texto, textAlign = TextAlign.Center)
        } else {
            if (wifiRed != null) {
                // primero se conectan a la red de la fiesta, luego entran
                Text("1 · Conéctense al Wi-Fi de la fiesta", fontFamily = Caricatura, fontSize = 17.sp, color = Jc.OroClaro)
                Spacer(Modifier.height(8.dp))
                Qr(Invitacion.qrWifi(wifiRed.nombre, wifiRed.clave), 200)
                Text("Red: ${wifiRed.nombre} · Clave: ${wifiRed.clave}", fontSize = 13.sp, color = Jc.TextoSuave, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(14.dp))
                Text("2 · Entren a la fiesta", fontFamily = Caricatura, fontSize = 17.sp, color = Jc.OroClaro)
                Spacer(Modifier.height(8.dp))
            } else {
                Text("Que lo escaneen con la cámara", fontFamily = Caricatura, fontSize = 18.sp, color = Jc.OroClaro)
                Spacer(Modifier.height(8.dp))
            }
            Qr(url, 240)
            Spacer(Modifier.height(8.dp))
            Text("Código de la fiesta: ${f.codigo}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
            Spacer(Modifier.height(14.dp))
            BotonOro("Invitar por WhatsApp", Icons.Rounded.Share, Modifier.fillMaxWidth()) {
                vibrar(Toque.CLIC)
                val texto = buildString {
                    append("¡Vente a cantar! 🎤🍻 Entra aquí a la fiesta de Cocoteando ATM:\n").append(url)
                    if (wifiRed != null) append("\n\n📶 Conéctate antes al Wi-Fi «${wifiRed.nombre}» (clave: ${wifiRed.clave})")
                    else append("\n\n📶 Conéctate antes a mi mismo Wi-Fi")
                }
                runCatching { Invitacion.compartir(ctx, Invitacion.invitacion(ctx, url), texto, "invitacion-fiesta", soloWhatsApp = true) }
                    .onFailure { aviso("No pude abrir WhatsApp.") }
            }
            Spacer(Modifier.height(8.dp))
            BotonBorde("Copiar el link", Icons.Rounded.ContentCopy, Modifier.fillMaxWidth()) {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Fiesta Cocoteando", url)); aviso("Link copiado.")
            }
        }
    }
}

@Composable
private fun Qr(texto: String, tam: Int) {
    val bmp = remember(texto) { runCatching { Invitacion.qr(texto, 600) }.getOrNull() }
    Box(Modifier.size(tam.dp).clip(RoundedCornerShape(20.dp)).background(Color.White).border(4.dp, Jc.Oro, RoundedCornerShape(20.dp)).padding(10.dp)) {
        bmp?.let { Image(it.asImageBitmap(), "Código QR", Modifier.fillMaxSize()) }
    }
}

@Composable
private fun RedDeLaFiesta(f: Fiesta.Estado, wifi: WifiFiesta.Estado, ctx: Context, pedir: androidx.activity.result.ActivityResultLauncher<Array<String>>) {
    Column(Modifier.fillMaxWidth().cristal(RoundedCornerShape(22.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("📶 La red de la fiesta", fontFamily = Caricatura, fontSize = 17.sp, color = Jc.OroClaro)
        when (wifi) {
            is WifiFiesta.Estado.Prendido -> {
                Text("Tu celular creó «${wifi.red.nombre}». Es solo para la fiesta: no comparte tu internet y nadie gasta tus datos.", fontSize = 14.sp, lineHeight = 19.sp, color = Jc.Texto)
                Text("Si a alguien su celular le dice que esa red no tiene internet, que toque «Mantener conexión».", fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave)
                BotonBorde("Apagar el Wi-Fi de la fiesta", null, Modifier.fillMaxWidth()) { WifiFiesta.apagar() }
            }
            WifiFiesta.Estado.Prendiendo -> Text("Creando la red de la fiesta…", fontSize = 14.sp, color = Jc.Texto)
            else -> {
                Text(
                    if (f.red != null) "Tus amigos entran por tu Wi-Fi (${f.red}). Si el Wi-Fi del lugar no deja que los celulares se vean (pasa en hoteles y restaurantes), crea el Wi-Fi de la fiesta."
                    else "No estás en ningún Wi-Fi. Crea «el Wi-Fi de la fiesta» y tus amigos se conectan con un QR.",
                    fontSize = 14.sp, lineHeight = 19.sp, color = Jc.Texto,
                )
                (wifi as? WifiFiesta.Estado.Fallo)?.let { Text("⚠️ ${it.porque}", fontSize = 13.sp, color = Color(0xFFFFB4A8)) }
                BotonBorde("Crear el Wi-Fi de la fiesta", null, Modifier.fillMaxWidth()) {
                    val faltan = WifiFiesta.permisos().filter { ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED }
                    if (faltan.isEmpty()) WifiFiesta.prender(ctx) else pedir.launch(faltan.toTypedArray())
                }
            }
        }
        if (f.conectados == 0 && f.sinNadieAunMin >= 2 && wifi !is WifiFiesta.Estado.Prendido) {
            Text("💡 ¿A nadie le abre? Puede que el Wi-Fi del lugar no deje que los celulares se vean entre sí. Crea el Wi-Fi de la fiesta y vuelve a invitar.", fontSize = 13.5.sp, lineHeight = 19.sp, color = Jc.OroClaro)
        }
    }
}

@Composable
private fun BateriaYSueno(ctx: Context) {
    var bateria by remember { mutableIntStateOf(100) }
    var duerme by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            bateria = (ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
            duerme = (ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isIgnoringBatteryOptimizations(ctx.packageName) == false
            delay(30_000)
        }
    }
    if (bateria in 1..20) Text("🔋 Te queda $bateria % de batería: conéctate para que no se acabe la fiesta.", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFB4A8))
    if (duerme) Column(Modifier.fillMaxWidth().cristal(RoundedCornerShape(18.dp)).padding(14.dp)) {
        Text("😴 Para que la fiesta no se corte, deja que Cocoteando no se duerma", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
        Spacer(Modifier.height(8.dp))
        BotonBorde("Permitir", null, Modifier.fillMaxWidth()) {
            runCatching { ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))) }
                .onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
        }
    }
}

@Composable
private fun Invitados(f: Fiesta.Estado) {
    if (f.invitados.isEmpty()) return
    var elegido by remember { mutableStateOf<Fiesta.Invitado?>(null) }
    Column(Modifier.fillMaxWidth().cristal(RoundedCornerShape(22.dp)).padding(16.dp)) {
        Text("🥥 En la fiesta", fontFamily = Caricatura, fontSize = 17.sp, color = Jc.OroClaro)
        Spacer(Modifier.height(8.dp))
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            f.invitados.forEach { i ->
                Text(
                    (if (i.silenciado) "🔇 " else "") + i.nombre.ifBlank { "Sin nombre" },
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0x332A1A50)).border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(14.dp))
                        .clickable { elegido = i }.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
    elegido?.let { i ->
        AlertDialog(
            onDismissRequest = { elegido = null }, containerColor = Jc.Tarjeta,
            title = { Text(i.nombre.ifBlank { "Invitado sin nombre" }, fontFamily = Caricatura, fontSize = 21.sp, color = Jc.OroClaro) },
            text = { Text("Silenciar: sus reacciones ya no salen. Sacar: deja de ver la letra y ya no puede volver a esta fiesta.", fontSize = 15.sp, color = Jc.Texto) },
            confirmButton = { TextButton(onClick = { Fiesta.sacar(i.id); elegido = null }) { Text("Sacar", color = Color(0xFFFF7E9B), fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { Fiesta.silenciar(i.id, !i.silenciado); elegido = null }) { Text(if (i.silenciado) "Quitar silencio" else "Silenciar", color = Jc.Texto) } },
        )
    }
}

@Composable
private fun Pedidos(lista: List<ServidorFiesta.Pedido>) {
    var dedicando by remember { mutableStateOf<ServidorFiesta.Pedido?>(null) }
    dedicando?.let { p ->
        AlertDialog(
            onDismissRequest = { dedicando = null }, containerColor = Jc.Tarjeta,
            title = { Text("💌 ¿Cómo la enseño?", fontFamily = Caricatura, fontSize = 21.sp, color = Jc.OroClaro) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Así le va a salir a todos:", fontSize = 14.sp, color = Jc.TextoSuave)
                    listOf(false, true).forEach { anonima ->
                        if (!anonima && p.nombre.isBlank()) return@forEach
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0x55231540))
                                .border(1.5.dp, Jc.Oro.copy(alpha = .6f), RoundedCornerShape(16.dp))
                                .clickable { Fiesta.dedicar(p, anonima); dedicando = null }.padding(12.dp),
                        ) {
                            Text(if (anonima) "🕶️ Anónima" else "🙋 Con su nombre", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Jc.Oro)
                            Text(Fiesta.tituloDedicatoria(p, anonima), fontFamily = Caricatura, fontSize = 17.sp, color = Color(0xFFFFD6EC))
                            Text(Fiesta.textoDedicatoria(p), fontSize = 14.sp, color = Jc.Texto)
                        }
                    }
                }
            },
            confirmButton = {}, dismissButton = { TextButton(onClick = { dedicando = null }) { Text("Cancelar", color = Jc.Texto) } },
        )
    }
    Column(Modifier.fillMaxWidth().cristal(RoundedCornerShape(22.dp), activo = true).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("🙋 Te pidieron", fontFamily = Caricatura, fontSize = 17.sp, color = Jc.OroClaro)
        lista.forEach { p ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0x55231540)).padding(12.dp)) {
                Text("«${p.cancion}»", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
                Text("Pedida por ${p.nombre.ifBlank { "alguien" }}" + (if (p.dedica.isNotBlank()) " · 💌 para ${p.dedica}" else ""), fontSize = 13.sp, color = Jc.TextoSuave)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (p.dedica.isNotBlank()) TextButton(onClick = { dedicando = p }) { Text("💌 Enseñar la dedicatoria", color = Jc.Oro, fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { Fiesta.pedidoVisto(p) }) { Text("✓ Listo", color = Jc.Texto, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun Acciones(f: Fiesta.Estado, aviso: (String) -> Unit) {
    val vibrar = LocalVibrar.current
    var escogiendo by remember { mutableStateOf(false) }
    if (escogiendo) AlertDialog(
        onDismissRequest = { escogiendo = false }, containerColor = Jc.Tarjeta,
        title = { Text("🎰 ¿A quién le toca?", fontFamily = Caricatura, fontSize = 21.sp, color = Jc.OroClaro) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("A esa persona le sale en SU celular «¡te toca a ti!» y a los demás «¡le toca a…!».", fontSize = 14.sp, lineHeight = 19.sp, color = Jc.TextoSuave)
                Text(
                    "🎲 Al azar", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2A1238),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Jc.Oro)
                        .clickable { vibrar(Toque.EXITO); val n = Fiesta.ruleta(); escogiendo = false; n?.let { aviso("¡Le toca a $it! 🎤") } }.padding(12.dp),
                    textAlign = TextAlign.Center,
                )
                f.invitados.forEach { i ->
                    Text(
                        "🥥 " + i.nombre.ifBlank { "Sin nombre" }, fontSize = 16.sp, color = Jc.Texto,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0x33FFFFFF))
                            .clickable { vibrar(Toque.EXITO); val n = Fiesta.ruleta(i.id); escogiendo = false; n?.let { aviso("¡Le toca a $it! 🎤") } }.padding(12.dp),
                    )
                }
            }
        },
        confirmButton = {}, dismissButton = { TextButton(onClick = { escogiendo = false }) { Text("Cancelar", color = Jc.Texto) } },
    )
    Column(Modifier.fillMaxWidth().cristal(RoundedCornerShape(22.dp), activo = true).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("🎤 ¿A quién le toca cantar?", fontFamily = Caricatura, fontSize = 17.sp, color = Jc.OroClaro)
        Text("Le sale en su celular «¡te toca a ti!» y a los demás «¡le toca a…!».", fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotonBorde("🎲 Al azar", null, Modifier.weight(1f)) {
                if (f.invitados.isEmpty()) aviso("Todavía no hay nadie en la fiesta.")
                else { vibrar(Toque.EXITO); Fiesta.ruleta()?.let { aviso("¡Le toca a $it! 🎤") } }
            }
            BotonBorde("👉 Escoger a alguien", null, Modifier.weight(1f)) {
                if (f.invitados.isEmpty()) aviso("Todavía no hay nadie en la fiesta.") else escogiendo = true
            }
        }
        BotonOro("¡Todos a cantar juntos!", Icons.Rounded.Groups, Modifier.fillMaxWidth()) {
            vibrar(Toque.EXITO); Fiesta.todosACantar(); aviso("A todos les salió: «¡Todos a cantar juntos!»")
        }
    }
    Spacer(Modifier.height(14.dp))
    BotonBorde(if (f.oculta) "👀 Volver a compartir la letra" else "🙈 Pausar compartir (escucho algo solo yo)", null, Modifier.fillMaxWidth()) {
        Fiesta.ocultar(!f.oculta)
    }
    if (f.oculta) Text("Tus amigos ven «DJ Cocoteando está escogiendo la que sigue».", fontSize = 13.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun Opciones(f: Fiesta.Estado) {
    Column(Modifier.fillMaxWidth().cristal(RoundedCornerShape(22.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("⚙️ Opciones de la fiesta", fontFamily = Caricatura, fontSize = 17.sp, color = Jc.OroClaro)
        FilaInterruptor("Reacciones 🍻🔥👏", "Tus amigos mandan emojis que flotan en todas las pantallas.", f.reacciones) { Fiesta.ponerReacciones(it) }
        FilaInterruptor("Pedir canción y dedicatorias", "Te llegan como sugerencia; tú decides si la pones.", f.pedidosAbiertos) { Fiesta.ponerPedidos(it) }
        FilaInterruptor("Enseñar las portadas", "Si lo apagas, solo viaja el texto (todavía más ligero).", f.portadas) { Fiesta.ponerPortadas(it) }
        FilaInterruptor("Cerrar la puerta", "Ya no entran invitados nuevos; los que están se quedan.", f.puertaCerrada) { Fiesta.cerrarPuerta(it) }
        Column {
            Text("Mi bocina tiene retraso: ${f.retrasoBocinaMs} ms", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
            Text("Si la música sale por una bocina Bluetooth y la letra de todos va adelantada, súbelo.", fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave)
            Slider(
                value = f.retrasoBocinaMs.toFloat(), onValueChange = { Fiesta.ponerRetraso((it / 50).toInt() * 50) }, valueRange = 0f..600f,
                colors = SliderDefaults.colors(thumbColor = Jc.Oro, activeTrackColor = Jc.Oro),
            )
        }
        Column {
            Text("Si la música se para, cerrar la fiesta a los…", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 60).forEach { m -> ChipElegir("$m min", f.cerrarTrasMin == m, Modifier.weight(1f)) { Fiesta.ponerCierre(m) } }
            }
        }
    }
}


/** La tarjeta del menú del reproductor: abre la Fiesta Cocoteando (y dice cuántos hay si ya está abierta). */
@Composable
fun TarjetaFiestaMenu(onClick: () -> Unit) {
    val f by Fiesta.estado.collectAsState()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFC2185B), Color(0xFFA64BC4), Color(0xFF7F8CF0))))
            .border(2.dp, Jc.Oro.copy(alpha = .7f), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.jubi_audifonos), null, Modifier.size(54.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Fiesta Cocoteando 🍻", fontFamily = Caricatura, fontSize = 18.sp, color = Color.White)
            Text(
                if (f.activa) "En vivo · ${f.conectados} ${if (f.conectados == 1) "coco" else "cocos"} con la letra" else "Que todos tengan la letra en su celular",
                fontSize = 13.sp, lineHeight = 17.sp, color = Color(0xFFFFF0F8),
            )
        }
    }
}

/** Mientras hay fiesta: las reacciones de tus amigos flotan sobre tu pantalla, con su nombre. */
@Composable
fun ReaccionesFiesta(modifier: Modifier = Modifier, conChip: Boolean = true) {
    val f by Fiesta.estado.collectAsState()
    if (!f.activa) return
    val flotando = remember { mutableStateListOf<Triple<Long, String, String>>() }
    LaunchedEffect(Unit) {
        Fiesta.reacciones.collect { r ->
            val k = System.nanoTime()
            if (flotando.size < 14) flotando += Triple(k, r.emoji, r.nombre)
        }
    }
    Box(modifier.fillMaxSize()) {
        flotando.toList().forEach { (k, e, n) ->
            key(k) {
                val sube = remember { androidx.compose.animation.core.Animatable(0f) }
                val x = remember { (k % 70).toFloat() / 100f + .12f }
                LaunchedEffect(k) { sube.animateTo(1f, androidx.compose.animation.core.tween(3000)); flotando.removeAll { it.first == k } }
                Column(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth(x).wrapContentWidth(Alignment.End)
                        .offset(y = (-80 - 420 * sube.value).dp)
                        .graphicsLayerAlpha(1f - sube.value * sube.value),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(e, fontSize = 30.sp)
                    if (n.isNotBlank()) Text(n, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xB31A0F30)).padding(horizontal = 6.dp, vertical = 1.dp))
                }
            }
        }
        if (conChip) Row(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp).clip(RoundedCornerShape(20.dp))
                .background(Color(0xCC1A0F30)).border(1.dp, Color(0x99FF5A82), RoundedCornerShape(20.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFFF4F7E)))
            Spacer(Modifier.width(6.dp))
            Text("🍻 ${f.conectados} en la fiesta" + if (f.oculta) " · pausada" else "", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFD0DC))
        }
    }
}

private fun Modifier.graphicsLayerAlpha(a: Float) = this.then(Modifier.graphicsLayer { alpha = a.coerceIn(0f, 1f) })

/** Mandar un mensaje con la letra de Cocoteando: a todos o solo a una persona (a nadie más le llega). */
@Composable
private fun Mensajes(f: Fiesta.Estado, aviso: (String) -> Unit) {
    val vibrar = LocalVibrar.current
    var texto by remember { mutableStateOf("") }
    var para by remember { mutableStateOf<String?>(null) }   // null = todos
    if (para != null && f.invitados.none { it.id == para }) para = null
    Column(Modifier.fillMaxWidth().cristal(RoundedCornerShape(22.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("📣 Mandar un mensaje", fontFamily = Caricatura, fontSize = 17.sp, color = Jc.OroClaro)
        OutlinedTextField(
            value = texto, onValueChange = { texto = it.take(140) }, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Escribe tu mensaje…", color = Jc.TextoSuave) }, maxLines = 3,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Jc.Oro, unfocusedBorderColor = Color(0x66FFFFFF), focusedTextColor = Jc.Texto, unfocusedTextColor = Jc.Texto, cursorColor = Jc.Oro),
            supportingText = { Text("${texto.length}/140", color = Jc.TextoSuave) },
        )
        Text("Frases rápidas", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Jc.TextoSuave)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("¡Qué buena fiesta! 🍻", "¡Más fuerte! 🎤", "¡Ese coro! 🔥", "Ahí viene una buena 😎", "¡Salud! 🥥", "¡Nadie se va temprano! 🌙").forEach { fr ->
                Text(fr, fontSize = 13.5.sp, color = Jc.Texto, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0x332A1A50))
                    .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(14.dp)).clickable { texto = fr }.padding(horizontal = 10.dp, vertical = 6.dp))
            }
        }
        Text("¿Para quién?", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Jc.TextoSuave)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChipElegir("👥 Todos", para == null, Modifier) { para = null }
            f.invitados.forEach { i -> ChipElegir("🥥 " + i.nombre.ifBlank { "Sin nombre" }, para == i.id, Modifier) { para = i.id } }
        }
        val destino = para?.let { id -> f.invitados.firstOrNull { it.id == id }?.nombre?.ifBlank { "esa persona" } }
        BotonOro(if (destino == null) "Enviar a todos" else "Enviar solo a $destino", null, Modifier.fillMaxWidth(), habilitado = texto.isNotBlank()) {
            vibrar(Toque.EXITO)
            if (Fiesta.mensaje(texto, para)) { aviso(if (destino == null) "Mensaje enviado a todos." else "Mensaje enviado solo a $destino."); texto = "" }
            else aviso("No se pudo enviar: esa persona ya no está conectada.")
        }
    }
}

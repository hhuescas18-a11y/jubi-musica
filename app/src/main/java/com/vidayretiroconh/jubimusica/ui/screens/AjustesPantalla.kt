package com.vidayretiroconh.jubimusica.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.data.EstadoLetra
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import java.net.URLDecoder

@Composable
fun PantallaAjustes(vm: AppViewModel) {
    val a by vm.ajustes.collectAsState()
    val e by vm.biblioteca.collectAsState()
    val imp by vm.importando.collectAsState()
    var nombre by remember { mutableStateOf(a.nombre) }
    val cambiarCarpeta = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.usarCarpeta(uri)
    }

    Column(
        Modifier.fillMaxSize().background(Jc.Fondo).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(bottom = 30.dp),
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.regresar() }, modifier = Modifier.size(58.dp)) {
                Icon(Icons.Rounded.ArrowBack, "Regresar", tint = Jc.Texto, modifier = Modifier.size(32.dp))
            }
            Text("Ajustes", style = MaterialTheme.typography.headlineMedium, color = Jc.Oro)
        }

        Seccion("Tamaño de la letra") {
            Text("Mueve la barra hasta que leas cómodo.", fontSize = 16.sp, color = Jc.TextoSuave)
            Slider(
                value = a.escalaLetra, onValueChange = { v -> vm.cambiarAjustes { it.copy(escalaLetra = v) } },
                valueRange = .9f..1.6f, steps = 6,
                colors = SliderDefaults.colors(thumbColor = Jc.OroClaro, activeTrackColor = Jc.Oro, inactiveTrackColor = Jc.Tarjeta2),
            )
            Text("Así se ve la letra de la app", fontSize = 18.sp, color = Jc.Texto, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            Text("Letra de las canciones", fontSize = 17.sp, color = Jc.OroClaro, fontWeight = FontWeight.Bold)
            Slider(
                value = a.tamanoLetraCancion, onValueChange = { v -> vm.cambiarAjustes { it.copy(tamanoLetraCancion = v) } },
                valueRange = .7f..2f,
                colors = SliderDefaults.colors(thumbColor = Jc.OroClaro, activeTrackColor = Jc.Oro, inactiveTrackColor = Jc.Tarjeta2),
            )
            Text("Y así la de las canciones", fontSize = (25 * a.tamanoLetraCancion).sp, lineHeight = (32 * a.tamanoLetraCancion).sp, color = Jc.OroClaro, fontWeight = FontWeight.ExtraBold)
        }

        Seccion("Tu nombre") {
            CampoTexto(nombre, { nombre = it.take(30); vm.guardarNombre(nombre) }, "Cómo te digo")
        }

        Seccion("Internet") {
            FilaInterruptor(
                "Modo sin datos",
                "Encendido: la app nunca usa internet, ni para buscar letras.",
                a.modoSinDatos,
            ) { v -> vm.cambiarAjustes { it.copy(modoSinDatos = v) } }
            Spacer(Modifier.height(10.dp))
            FilaInterruptor(
                "Buscar letras al agregar",
                "Al agregar canciones, busca su letra en internet (si hay señal).",
                a.buscarLetrasAlAgregar,
            ) { v -> vm.cambiarAjustes { it.copy(buscarLetrasAlAgregar = v) } }
            imp?.let { TarjetaProgreso(it) }
            val faltan = e.canciones.count { it.estadoLetra == EstadoLetra.PENDIENTE || it.estadoLetra == EstadoLetra.NINGUNA }
            if (faltan > 0 && !a.modoSinDatos) {
                Spacer(Modifier.height(12.dp))
                BotonBorde("Buscar letras que faltan ($faltan)", Icons.Rounded.Refresh, Modifier.fillMaxWidth()) {
                    vm.buscarLetrasFaltantes()
                }
            }
        }

        Seccion("Dónde vive tu música") {
            val ruta = a.raiz?.let { runCatching { URLDecoder.decode(it.substringAfterLast("/tree/"), "UTF-8") }.getOrNull() }
                ?.replace("primary:", "Almacenamiento interno / ") ?: "Sin elegir"
            Text(ruta, fontSize = 17.sp, color = Jc.Texto)
            Text("${e.canciones.size} canciones · ${e.carpetas.size} carpetas", fontSize = 15.sp, color = Jc.TextoSuave)
            Spacer(Modifier.height(12.dp))
            BotonBorde("Revisar mi carpeta otra vez", Icons.Rounded.Refresh, Modifier.fillMaxWidth()) { vm.reconstruir() }
            Spacer(Modifier.height(10.dp))
            BotonBorde("Usar otra carpeta", Icons.Rounded.FolderOpen, Modifier.fillMaxWidth()) { cambiarCarpeta.launch(null) }
        }

        Seccion("Acerca de") {
            Text("Jubi Música · versión 1.0 (Fase 1)", fontSize = 17.sp, color = Jc.Texto, fontWeight = FontWeight.Bold)
            Text(
                "Hecha a la medida para Horacio Huescas · Vida y Retiro con H.\n" +
                    "Sin publicidad. Sin suscripciones. Tu música vive en tu celular.\n" +
                    "Letras: LRCLIB (servicio comunitario sin costo).",
                fontSize = 15.sp, lineHeight = 22.sp, color = Jc.TextoSuave,
            )
            Spacer(Modifier.height(8.dp))
            Text("Próximamente: modo karaoke (Fase 2) y subtítulos en español para canciones en inglés (Fase 3).", fontSize = 15.sp, color = Jc.Oro)
        }
    }
}

@Composable
private fun Seccion(titulo: String, contenido: @Composable () -> Unit) {
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
            .clip(RoundedCornerShape(22.dp)).background(Jc.Tarjeta).padding(18.dp),
    ) {
        Text(titulo, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Jc.Oro)
        Spacer(Modifier.height(10.dp))
        contenido()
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

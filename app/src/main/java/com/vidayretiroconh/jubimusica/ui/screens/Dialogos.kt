package com.vidayretiroconh.jubimusica.ui.screens

import com.vidayretiroconh.jubimusica.data.plural
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.data.Carpeta
import androidx.compose.material.icons.rounded.Palette
import com.vidayretiroconh.jubimusica.ui.components.ColoresPremium
import com.vidayretiroconh.jubimusica.ui.components.DialogoColor
import com.vidayretiroconh.jubimusica.ui.components.FilaMuestras
import com.vidayretiroconh.jubimusica.data.EmojisCarpeta
import com.vidayretiroconh.jubimusica.ui.theme.Jc

@Composable
fun CampoTexto(valor: String, cambio: (String) -> Unit, etiqueta: String, modifier: Modifier = Modifier) {
    // La etiqueta va arriba como texto aparte (no flotando dentro del borde): dentro de las ventanas de diálogo
    // la etiqueta flotante obligaba a medir y volver a medir sin parar.
    Column(modifier.fillMaxWidth()) {
        Text(etiqueta, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Jc.OroClaro, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        OutlinedTextField(
            value = valor, onValueChange = cambio, singleLine = true,
            placeholder = { Text(etiqueta, fontSize = 18.sp, color = Jc.TextoSuave.copy(alpha = .6f)) },
            textStyle = TextStyle(fontSize = 20.sp, color = Jc.Texto),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Jc.Oro, unfocusedBorderColor = Jc.Linea, cursorColor = Jc.Oro),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Crear o editar una carpeta: nombre, color y emoji. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialogoCarpeta(
    inicial: Carpeta?,
    alCerrar: () -> Unit,
    alBorrar: (() -> Unit)? = null,
    alGuardar: (nombre: String, color: Long, emoji: String) -> Unit,
) {
    var nombre by remember { mutableStateOf(inicial?.nombre ?: "") }
    var color by remember { mutableLongStateOf(inicial?.color ?: ColoresPremium.first()) }
    var emoji by remember { mutableStateOf(inicial?.emoji ?: "🎵") }
    var rueda by remember { mutableStateOf(false) }
    if (rueda) DialogoColor("Color de la carpeta", color, emptyList(), { rueda = false }) { color = it }
    AlertDialog(
        onDismissRequest = alCerrar,
        containerColor = Jc.Fondo2,
        title = { Text(if (inicial == null) "Nueva carpeta" else "Editar carpeta", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Jc.Oro) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                // Vista previa
                Box(
                    Modifier.fillMaxWidth().height(90.dp).clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(Color(color), Color(color).copy(alpha = .45f), Jc.Fondo))),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(emoji, fontSize = 40.sp)
                        Spacer(Modifier.width(12.dp))
                        Text(nombre.ifBlank { "Mi carpeta" }, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
                Spacer(Modifier.height(14.dp))
                CampoTexto(nombre, { nombre = it.take(40) }, "Nombre de la carpeta")
                Spacer(Modifier.height(14.dp))
                Text("Color", color = Jc.OroClaro, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                FilaMuestras(ColoresPremium, color) { color = it }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { rueda = true }) {
                    Icon(Icons.Rounded.Palette, null, tint = Jc.Oro, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Más colores: rueda de color", color = Jc.Oro, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(14.dp))
                Text("Dibujo", color = Jc.OroClaro, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EmojisCarpeta.forEach { e ->
                        Box(
                            Modifier.size(50.dp).clip(RoundedCornerShape(14.dp))
                                .background(if (e == emoji) Jc.Oro.copy(alpha = .3f) else Jc.Tarjeta)
                                .border(if (e == emoji) 2.dp else 1.dp, if (e == emoji) Jc.Oro else Jc.Linea, RoundedCornerShape(14.dp))
                                .clickable { emoji = e },
                            contentAlignment = Alignment.Center,
                        ) { Text(e, fontSize = 26.sp) }
                    }
                }
                if (alBorrar != null) {
                    Spacer(Modifier.height(18.dp))
                    TextButton(onClick = alBorrar) {
                        Icon(Icons.Rounded.Delete, null, tint = Jc.Rojo, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Borrar esta carpeta", color = Jc.Rojo, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { alGuardar(nombre, color, emoji); alCerrar() }) {
                Text("Guardar", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Jc.Oro)
            }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar", fontSize = 18.sp, color = Jc.TextoSuave) } },
    )
}

/** Elegir a qué carpeta agregar una canción (o crear una nueva). */
@Composable
fun DialogoElegirCarpeta(
    carpetas: List<Carpeta>,
    alCerrar: () -> Unit,
    alElegir: (Carpeta) -> Unit,
    alCrearNueva: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = alCerrar,
        containerColor = Jc.Fondo2,
        title = { Text("¿A qué carpeta?", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Jc.Oro) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.5.dp, Jc.Oro, RoundedCornerShape(16.dp))
                            .clickable { alCrearNueva() }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = Jc.Oro, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Crear carpeta nueva", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Jc.Oro)
                    }
                }
                items(carpetas, key = { it.id }) { c ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(Brush.horizontalGradient(listOf(Color(c.color).copy(alpha = .55f), Jc.Tarjeta)))
                            .clickable { alElegir(c); alCerrar() }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(c.emoji, fontSize = 28.sp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(c.nombre, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(plural(c.canciones.size, "canción", "canciones"), fontSize = 14.sp, color = Jc.Texto.copy(alpha = .8f))
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cerrar", fontSize = 18.sp, color = Jc.TextoSuave) } },
    )
}

@Composable
fun DialogoConfirmar(titulo: String, texto: String, boton: String, alCerrar: () -> Unit, alConfirmar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCerrar,
        containerColor = Jc.Fondo2,
        title = { Text(titulo, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Jc.Oro) },
        text = { Text(texto, fontSize = 18.sp, lineHeight = 26.sp, color = Jc.Texto) },
        confirmButton = {
            TextButton(onClick = { alConfirmar(); alCerrar() }) { Text(boton, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Jc.Rojo) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar", fontSize = 18.sp, color = Jc.TextoSuave) } },
    )
}

@Composable
fun DialogoDatos(titulo: String, artista: String, alCerrar: () -> Unit, alGuardar: (String, String) -> Unit) {
    var t by remember { mutableStateOf(titulo) }
    var a by remember { mutableStateOf(artista) }
    AlertDialog(
        onDismissRequest = alCerrar,
        containerColor = Jc.Fondo2,
        title = { Text("Nombre de la canción", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Jc.Oro) },
        text = {
            Column {
                Text("Si el nombre está bien escrito, la letra se encuentra más fácil.", fontSize = 16.sp, color = Jc.TextoSuave)
                Spacer(Modifier.height(12.dp))
                CampoTexto(t, { t = it }, "Canción")
                Spacer(Modifier.height(10.dp))
                CampoTexto(a, { a = it }, "Artista o grupo")
            }
        },
        confirmButton = {
            TextButton(onClick = { alGuardar(t, a); alCerrar() }) { Text("Guardar", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Jc.Oro) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar", fontSize = 18.sp, color = Jc.TextoSuave) } },
    )
}

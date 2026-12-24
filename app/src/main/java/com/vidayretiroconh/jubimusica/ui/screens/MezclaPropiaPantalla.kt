package com.vidayretiroconh.jubimusica.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.data.Genero
import com.vidayretiroconh.jubimusica.data.MezclaPropia
import com.vidayretiroconh.jubimusica.data.plural
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonOro
import com.vidayretiroconh.jubimusica.ui.components.Portada
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import kotlin.math.roundToInt

/** Ideas listas para empezar: las tocas y ajustas lo que quieras. */
private val plantillas = listOf(
    MezclaPropia("", "Gimnasio de corridos", "🏋️", 0xFF8C1C1C, setOf(Genero.CORRIDOS, Genero.BANDA, Genero.NORTENO, Genero.SIERRENO), 60f, 200f, .55f, 1f),
    MezclaPropia("", "Salsa cardio", "🏃", 0xFFC2263A, setOf(Genero.SALSA, Genero.MERENGUE, Genero.CUMBIA), 120f, 180f, .35f, 1f),
    MezclaPropia("", "Fiesta total", "🎉", 0xFFC2207E, setOf(Genero.BANDA, Genero.CUMBIA, Genero.URBANO, Genero.SALSA, Genero.BACHATA, Genero.MERENGUE), 95f, 200f, .45f, 1f),
    MezclaPropia("", "Para el carro", "🚗", 0xFF0077B6, emptySet(), 60f, 200f, .3f, .85f),
    MezclaPropia("", "Románticas", "🌹", 0xFFB8264A, setOf(Genero.BALADA, Genero.BACHATA, Genero.GRUPERA, Genero.MARIACHI), 60f, 200f, 0f, .6f),
    MezclaPropia("", "Rock pesado", "🎸", 0xFF26272C, setOf(Genero.ROCK), 60f, 200f, .5f, 1f),
)

private val emojis = listOf("🎧", "🔥", "💪", "🏋️", "🏃", "💃", "🎉", "🚗", "🌹", "😌", "🍻", "🌮", "🤠", "🎸", "🎺", "🥥", "🌙", "☀️", "⚡", "👑")
private val colores = listOf(0xFF7A1FA2, 0xFF8C1C1C, 0xFFD9481E, 0xFFC2207E, 0xFFB8860B, 0xFF1F6B4A, 0xFF0077B6, 0xFF3B5BA9, 0xFF26272C, 0xFF00838F)

private fun nivel(e: Float) = when {
    e < .2f -> "muy suave"; e < .4f -> "suave"; e < .6f -> "media"; e < .8f -> "fuerte"; else -> "a todo"
}

/** Las reglas dichas en palabras. */
fun reglasTexto(p: MezclaPropia): String {
    val partes = mutableListOf<String>()
    partes += if (p.generos.isEmpty()) "cualquier género" else p.generos.joinToString(", ") { it.nombre.lowercase() }
    if (!(p.bpmMin <= 60f && p.bpmMax >= 200f)) partes += "${p.bpmMin.roundToInt()} a ${p.bpmMax.roundToInt()} pulsos por minuto"
    if (!(p.energiaMin <= 0f && p.energiaMax >= 1f)) partes += "energía de ${nivel(p.energiaMin)} a ${nivel(p.energiaMax)}"
    return partes.joinToString(" · ")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorMezclaPropia(vm: AppViewModel, inicial: MezclaPropia?, alCerrar: () -> Unit, alGuardar: (MezclaPropia) -> Unit) {
    val estado = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = alCerrar, sheetState = estado, containerColor = Jc.Fondo2) {
        ContenidoEditorMezcla(vm, inicial, Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()), alCerrar, alGuardar)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContenidoEditorMezcla(vm: AppViewModel, inicial: MezclaPropia?, modifier: Modifier, alCerrar: () -> Unit, alGuardar: (MezclaPropia) -> Unit) {
    val nueva = inicial == null
    var p by remember { mutableStateOf(inicial ?: MezclaPropia(id = "m" + System.currentTimeMillis().toString(36), nombre = "")) }
    val entran = remember(p) { vm.contarMezclaPropia(p) }
    run {
        Column(modifier.padding(horizontal = 18.dp).padding(bottom = 22.dp)) {
            Text(if (nueva) "Crea tu mezcla" else "Reglas de «${p.nombre}»", fontFamily = Titulos, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
            Text("Tú pones las reglas y se arma sola para siempre, con cada canción nueva que agregues.", fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave)

            if (nueva) {
                Seccion("Empieza con una idea (opcional)")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    plantillas.forEach { t ->
                        Chip("${t.emoji} ${t.nombre}", p.nombre == t.nombre, Color(t.color)) { p = t.copy(id = p.id) }
                    }
                }
            }

            Seccion("Nombre")
            OutlinedTextField(
                value = p.nombre, onValueChange = { p = p.copy(nombre = it.take(40)) }, singleLine = true,
                placeholder = { Text("Ej. «Gimnasio de la mañana»", fontSize = 17.sp) },
                textStyle = TextStyle(fontSize = 18.sp, color = Jc.Texto),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Jc.Oro, unfocusedBorderColor = Jc.Linea, cursorColor = Jc.Oro),
                modifier = Modifier.fillMaxWidth(),
            )

            Seccion("Emoji y color")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                emojis.forEach { em ->
                    Box(
                        Modifier.size(44.dp).clip(CircleShape)
                            .background(if (p.emoji == em) Color(p.color) else Jc.Cristal)
                            .border(1.dp, if (p.emoji == em) Color.White else Jc.BordeCristal, CircleShape)
                            .clickable { p = p.copy(emoji = em) },
                        contentAlignment = Alignment.Center,
                    ) { Text(em, fontSize = 21.sp) }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                colores.forEach { c ->
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(Color(c))
                            .border(if (p.color == c) 3.dp else 1.dp, if (p.color == c) Color.White else Jc.BordeCristal, CircleShape)
                            .clickable { p = p.copy(color = c) },
                        contentAlignment = Alignment.Center,
                    ) { if (p.color == c) androidx.compose.material3.Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                }
            }

            Seccion("Géneros", if (p.generos.isEmpty()) "Sin elegir = entra cualquier género" else plural(p.generos.size, "género elegido", "géneros elegidos"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Genero.entries.forEach { g ->
                    val si = g in p.generos
                    Chip("${g.emoji} ${g.nombre}", si, Color(g.color)) { p = p.copy(generos = if (si) p.generos - g else p.generos + g) }
                }
            }

            Seccion("Ritmo", if (p.bpmMin <= 60f && p.bpmMax >= 200f) "Cualquier ritmo" else "De ${p.bpmMin.roundToInt()} a ${p.bpmMax.roundToInt()} pulsos por minuto")
            RangeSlider(
                value = p.bpmMin..p.bpmMax, onValueChange = { r -> p = p.copy(bpmMin = r.start.roundToInt().toFloat(), bpmMax = r.endInclusive.roundToInt().toFloat()) },
                valueRange = 60f..200f, colors = SliderDefaults.colors(thumbColor = Jc.Oro, activeTrackColor = Jc.Oro, inactiveTrackColor = Jc.Linea),
            )
            Row { Text("🐢 Lento", fontSize = 12.sp, color = Jc.TextoSuave, modifier = Modifier.weight(1f)); Text("Rápido 🐇", fontSize = 12.sp, color = Jc.TextoSuave) }
            Text("Caminar ≈ 100 · trotar ≈ 140 · correr ≈ 165", fontSize = 12.sp, color = Jc.TextoSuave)

            Seccion("Energía", if (p.energiaMin <= 0f && p.energiaMax >= 1f) "Cualquier energía" else "De ${nivel(p.energiaMin)} a ${nivel(p.energiaMax)} (comparada con tu propia música)")
            RangeSlider(
                value = p.energiaMin..p.energiaMax, onValueChange = { r -> p = p.copy(energiaMin = (r.start * 20).roundToInt() / 20f, energiaMax = (r.endInclusive * 20).roundToInt() / 20f) },
                valueRange = 0f..1f, colors = SliderDefaults.colors(thumbColor = Jc.Oro, activeTrackColor = Jc.Oro, inactiveTrackColor = Jc.Linea),
            )
            Row { Text("😌 Suave", fontSize = 12.sp, color = Jc.TextoSuave, modifier = Modifier.weight(1f)); Text("A todo 🔥", fontSize = 12.sp, color = Jc.TextoSuave) }

            // ── Así quedaría (en vivo) ──
            Spacer(Modifier.height(16.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(Color(p.color).copy(alpha = .75f), Color(p.color).copy(alpha = .2f), Jc.Tarjeta)))
                    .padding(14.dp),
            ) {
                Text("${p.emoji} Así quedaría: ${plural(entran.size, "canción", "canciones")}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
                if (entran.isEmpty()) Text("Ninguna cumple todavía. Abre un poco el ritmo o la energía, o agrégalas tú después a mano.", fontSize = 13.sp, lineHeight = 18.sp, color = Color.White.copy(alpha = .85f))
                entran.take(4).forEach { c ->
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Portada(c, Modifier.size(38.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.titulo, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(c.artista, fontSize = 12.sp, color = Color.White.copy(alpha = .8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (entran.size > 4) Text("y ${entran.size - 4} más…", fontSize = 13.sp, color = Color.White.copy(alpha = .85f), modifier = Modifier.padding(top = 6.dp))
            }

            Spacer(Modifier.height(16.dp))
            BotonOro(if (nueva) "Crear mi mezcla" else "Guardar cambios", Icons.Rounded.Check, Modifier.fillMaxWidth(), habilitado = p.nombre.isNotBlank()) {
                alGuardar(p.copy(nombre = p.nombre.trim()))
            }
            Spacer(Modifier.height(8.dp))
            BotonBorde("Cancelar", null, Modifier.fillMaxWidth()) { alCerrar() }
        }
    }
}

@Composable
private fun Seccion(t: String, sub: String? = null) {
    Spacer(Modifier.height(16.dp))
    Text(t, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jc.Oro)
    if (sub != null) Text(sub, fontSize = 13.sp, lineHeight = 17.sp, color = Jc.TextoSuave)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Chip(texto: String, elegido: Boolean, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(14.dp))
            .background(if (elegido) color else Jc.Cristal)
            .border(1.dp, if (elegido) Color.White else Jc.BordeCristal, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) { Text(texto, fontSize = 15.sp, color = Jc.Texto) }
}

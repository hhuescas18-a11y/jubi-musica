package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.data.OrdenCanciones
import com.vidayretiroconh.jubimusica.data.nombreOrden
import com.vidayretiroconh.jubimusica.ui.components.BotonOro
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos

/** Una carpeta en la lista de «Escoger en cuáles». */
data class CarpetaParaOrdenar(val id: String, val nombre: String, val emoji: String, val orden: OrdenCanciones)

private enum class Donde { ESTA, TODAS, ESCOGER }

/**
 * Hoja para ordenar las canciones de una carpeta: A→Z, Z→A, más nuevas o más viejas (por cuándo
 * las descargaste), y dónde aplicarlo: solo aquí, en todas (también las nuevas) o en las que escojas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaOrdenar(
    titulo: String,
    idActual: String,
    actual: OrdenCanciones,
    textoManual: String,
    carpetas: List<CarpetaParaOrdenar>,
    alCerrar: () -> Unit,
    alListo: (OrdenCanciones, Set<String>?) -> Unit,
) {
    val vibrar = LocalVibrar.current
    var orden by remember { mutableStateOf(actual) }
    var donde by remember { mutableStateOf(Donde.ESTA) }
    val elegidas = remember { mutableStateListOf(idActual) }
    val estado = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = alCerrar, sheetState = estado, containerColor = Jc.Fondo2) {
        Column(
            Modifier.navigationBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp).padding(bottom = 18.dp),
        ) {
            Text("Ordenar «$titulo»", fontFamily = Titulos, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
            Spacer(Modifier.height(10.dp))
            val opciones = listOf(
                OrdenCanciones.MANUAL to textoManual,
                OrdenCanciones.AZ to "Por el nombre de la canción",
                OrdenCanciones.ZA to "Por el nombre, al revés",
                OrdenCanciones.NUEVAS to "Las últimas que descargaste, arriba",
                OrdenCanciones.VIEJAS to "Las primeras que agregaste, arriba",
            )
            opciones.forEach { (o, sub) ->
                Opcion(nombreOrden(o), sub, o == orden) { vibrar(Toque.CLIC); orden = o }
            }

            Spacer(Modifier.height(14.dp))
            Text("¿Dónde lo aplico?", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jc.Oro)
            Spacer(Modifier.height(6.dp))
            Opcion("Solo en esta carpeta", null, donde == Donde.ESTA) { vibrar(Toque.CLIC); donde = Donde.ESTA }
            Opcion("En todas mis carpetas", "Y las carpetas nuevas que crees ya nacen así", donde == Donde.TODAS) { vibrar(Toque.CLIC); donde = Donde.TODAS }
            Opcion("Escoger en cuáles", null, donde == Donde.ESCOGER) { vibrar(Toque.CLIC); donde = Donde.ESCOGER }

            if (donde == Donde.ESCOGER) {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pastilla("Marcar todas") { elegidas.clear(); elegidas.addAll(carpetas.map { it.id }) }
                    Pastilla("Ninguna") { elegidas.clear() }
                }
                carpetas.forEach { c ->
                    val marcada = c.id in elegidas
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(14.dp))
                            .clickable { vibrar(Toque.CLIC); if (marcada) elegidas.remove(c.id) else elegidas.add(c.id) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(if (marcada) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, null, tint = if (marcada) Jc.Oro else Jc.TextoSuave, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(c.emoji, fontSize = 22.sp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.nombre, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
                            Text("Ahora: " + nombreOrden(c.orden), fontSize = 13.sp, color = Jc.TextoSuave)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            val listo = donde != Donde.ESCOGER || elegidas.isNotEmpty()
            BotonOro(
                when (donde) {
                    Donde.ESTA -> "Listo"
                    Donde.TODAS -> "Aplicar a todas"
                    Donde.ESCOGER -> if (elegidas.size == 1) "Aplicar a 1 carpeta" else "Aplicar a ${elegidas.size} carpetas"
                },
                modifier = Modifier.fillMaxWidth(), habilitado = listo,
            ) {
                alListo(orden, when (donde) {
                    Donde.ESTA -> setOf(idActual)
                    Donde.TODAS -> null
                    Donde.ESCOGER -> elegidas.toSet()
                })
                alCerrar()
            }
        }
    }
}

@Composable
private fun Opcion(texto: String, sub: String?, marcada: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(14.dp))
            .then(if (marcada) Modifier.border(1.5.dp, Jc.Oro.copy(alpha = .7f), RoundedCornerShape(14.dp)) else Modifier)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (marcada) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (marcada) Jc.Oro else Jc.TextoSuave, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(texto, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
            if (sub != null) Text(sub, fontSize = 13.sp, lineHeight = 17.sp, color = Jc.TextoSuave)
        }
    }
}

@Composable
private fun Pastilla(texto: String, onClick: () -> Unit) {
    Text(
        texto, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Jc.Oro,
        modifier = Modifier.clip(RoundedCornerShape(50)).border(1.dp, Jc.Oro.copy(alpha = .6f), RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

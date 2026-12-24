package com.vidayretiroconh.jubimusica.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** Colores premium listos para usar. */
val ColoresPremium: List<Long> = listOf(
    0xFFDFBE7A, 0xFFE8C872, 0xFFC9A227, 0xFFE5B8A0, 0xFFB76E79, 0xFFC2185B,
    0xFFFF5E7E, 0xFFFF7A45, 0xFFB5532E, 0xFF7A1F2B, 0xFF9B5DE5, 0xFF5B3A8C,
    0xFF3D6FE0, 0xFF00B4D8, 0xFF0E7C86, 0xFF2EC4B6, 0xFF1F6B4A, 0xFF7BD389,
    0xFFB8F2E6, 0xFFE0E0E0, 0xFF9AA5B1, 0xFF455A64, 0xFF2E2A24, 0xFF0B1F4D,
)

private fun hsv(c: Color): FloatArray = FloatArray(3).also { android.graphics.Color.colorToHSV(c.toArgb(), it) }
private fun deHsv(h: Float, s: Float, v: Float): Color = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))

/**
 * Rueda de color profesional: el tono alrededor, la intensidad hacia el centro,
 * y una barra de brillo. Con vista previa, colores premium y tus últimos colores.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialogoColor(
    titulo: String,
    inicial: Long,
    recientes: List<Long>,
    alCerrar: () -> Unit,
    alElegir: (Long) -> Unit,
) {
    val vibrar = LocalVibrar.current
    val base = remember { hsv(Color(inicial)) }
    var tono by remember { mutableFloatStateOf(base[0]) }
    var sat by remember { mutableFloatStateOf(base[1]) }
    var brillo by remember { mutableFloatStateOf(base[2].coerceAtLeast(.15f)) }
    val color = deHsv(tono, sat, brillo)
    fun poner(c: Long) { val h = hsv(Color(c)); tono = h[0]; sat = h[1]; brillo = h[2]; vibrar(Toque.LIGERO) }

    AlertDialog(
        onDismissRequest = alCerrar,
        containerColor = Jc.Fondo2,
        title = { Text(titulo, fontSize = 21.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                // Vista previa
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(56.dp).clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(color, color.copy(alpha = .45f))))
                            .border(1.dp, Color.White.copy(alpha = .25f), RoundedCornerShape(16.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("#%06X".format(color.toArgb() and 0xFFFFFF), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Jc.Texto)
                        Text("Mueve el dedo por la rueda", fontSize = 13.sp, color = Jc.TextoSuave)
                    }
                }
                Spacer(Modifier.height(14.dp))
                // Rueda
                Canvas(
                    Modifier.fillMaxWidth().aspectRatio(1f).padding(10.dp)
                        .pointerInput(Unit) {
                            fun elegir(p: Offset) {
                                val cx = size.width / 2f; val cy = size.height / 2f
                                val r = min(cx, cy)
                                val ang = Math.toDegrees(atan2((p.y - cy).toDouble(), (p.x - cx).toDouble())).toFloat()
                                tono = (ang + 360f) % 360f
                                sat = (hypot(p.x - cx, p.y - cy) / r).coerceIn(0f, 1f)
                            }
                            detectTapGestures { p -> elegir(p); vibrar(Toque.LIGERO) }
                        }
                        .pointerInput(Unit) {
                            fun elegir(p: Offset) {
                                val cx = size.width / 2f; val cy = size.height / 2f
                                val r = min(cx, cy)
                                val ang = Math.toDegrees(atan2((p.y - cy).toDouble(), (p.x - cx).toDouble())).toFloat()
                                tono = (ang + 360f) % 360f
                                sat = (hypot(p.x - cx, p.y - cy) / r).coerceIn(0f, 1f)
                            }
                            detectDragGestures(onDragStart = { elegir(it) }) { cambio, _ -> elegir(cambio.position) }
                        },
                ) {
                    val r = size.minDimension / 2f
                    val centro = Offset(size.width / 2f, size.height / 2f)
                    val tonos = List(13) { deHsv((it * 30f) % 360f, 1f, brillo) }
                    drawCircle(Brush.sweepGradient(tonos, centro), r, centro)
                    drawCircle(Brush.radialGradient(listOf(deHsv(0f, 0f, brillo), Color.Transparent), centro, r), r, centro)
                    // marcador
                    val a = Math.toRadians(tono.toDouble())
                    val p = Offset(centro.x + (cos(a) * sat * r).toFloat(), centro.y + (sin(a) * sat * r).toFloat())
                    drawCircle(Color.Black.copy(alpha = .35f), 16.dp.toPx(), p)
                    drawCircle(color, 13.dp.toPx(), p)
                    drawCircle(Color.White, 13.dp.toPx(), p, style = Stroke(3.dp.toPx()))
                }
                Text("Brillo", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Jc.TextoSuave)
                DeslizadorOro(brillo, .15f..1f) { brillo = it }
                Text("Intensidad", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Jc.TextoSuave)
                DeslizadorOro(sat, 0f..1f) { sat = it }
                if (recientes.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Tus últimos colores", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Jc.TextoSuave)
                    Spacer(Modifier.height(6.dp))
                    FilaMuestras(recientes, color.toArgb().toLong() and 0xFFFFFFFF) { poner(it) }
                }
                Spacer(Modifier.height(10.dp))
                Text("Colores de lujo", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Jc.TextoSuave)
                Spacer(Modifier.height(6.dp))
                FilaMuestras(ColoresPremium, color.toArgb().toLong() and 0xFFFFFFFF) { poner(it) }
            }
        },
        confirmButton = {
            TextButton(onClick = { vibrar(Toque.EXITO); alElegir(color.toArgb().toLong() and 0xFFFFFFFF); alCerrar() }) {
                Text("Usar este color", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jc.Oro)
            }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar", fontSize = 16.sp, color = Jc.TextoSuave) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilaMuestras(colores: List<Long>, elegido: Long?, alTocar: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        colores.forEach { c ->
            val sel = elegido != null && (c and 0xFFFFFFFF) == (elegido and 0xFFFFFFFF)
            Box(
                Modifier.size(38.dp).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(c), Color(c).copy(alpha = .6f))))
                    .border(if (sel) 2.5.dp else 1.dp, if (sel) Color.White else Color.White.copy(alpha = .18f), CircleShape)
                    .clickable { alTocar(c) },
                contentAlignment = Alignment.Center,
            ) { if (sel) Icon(Icons.Rounded.Check, null, tint = Jc.sobre(Color(c)), modifier = Modifier.size(20.dp)) }
        }
    }
}

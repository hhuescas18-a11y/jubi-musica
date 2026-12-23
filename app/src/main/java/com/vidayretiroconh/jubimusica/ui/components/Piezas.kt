package com.vidayretiroconh.jubimusica.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.ui.theme.Jc

/** Botón grande dorado: mínimo 64 dp de alto, vibra al tocarlo. */
@Composable
fun BotonOro(
    texto: String,
    icono: ImageVector? = null,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    onClick: () -> Unit,
) {
    val h = LocalHapticFeedback.current
    val forma = RoundedCornerShape(22.dp)
    Row(
        modifier
            .defaultMinSize(minHeight = 64.dp)
            .shadow(if (habilitado) 10.dp else 0.dp, forma, ambientColor = Jc.OroFuerte, spotColor = Jc.OroFuerte)
            .clip(forma)
            .background(if (habilitado) Jc.Dorado else Brush.linearGradient(listOf(Jc.Tarjeta2, Jc.Tarjeta2)))
            .clickable(enabled = habilitado) { h.performHapticFeedback(HapticFeedbackType.LongPress); onClick() }
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val color = if (habilitado) Jc.Fondo else Jc.TextoSuave
        if (icono != null) {
            Icon(icono, null, tint = color, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(12.dp))
        }
        Text(texto, color = color, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, textAlign = TextAlign.Center)
    }
}

/** Botón grande con borde dorado (secundario). */
@Composable
fun BotonBorde(
    texto: String,
    icono: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val h = LocalHapticFeedback.current
    val forma = RoundedCornerShape(22.dp)
    Row(
        modifier
            .defaultMinSize(minHeight = 60.dp)
            .clip(forma)
            .background(Jc.Tarjeta)
            .border(1.5.dp, Jc.Oro.copy(alpha = .7f), forma)
            .clickable { h.performHapticFeedback(HapticFeedbackType.LongPress); onClick() }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icono != null) {
            Icon(icono, null, tint = Jc.Oro, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(texto, color = Jc.Texto, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}

/** Botón redondo grande (controles del reproductor). */
@Composable
fun BotonRedondo(
    icono: ImageVector,
    descripcion: String,
    tamano: Dp = 64.dp,
    principal: Boolean = false,
    activo: Boolean = true,
    onClick: () -> Unit,
) {
    val h = LocalHapticFeedback.current
    Box(
        Modifier
            .size(tamano)
            .shadow(if (principal) 14.dp else 0.dp, CircleShape, spotColor = Jc.OroFuerte)
            .clip(CircleShape)
            .background(if (principal) Jc.Dorado else Brush.linearGradient(listOf(Jc.Tarjeta2, Jc.Tarjeta)))
            .then(if (principal) Modifier else Modifier.border(1.dp, Jc.Linea, CircleShape))
            .clickable(enabled = activo) { h.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icono, descripcion,
            tint = when { principal -> Jc.Fondo; activo -> Jc.Texto; else -> Jc.TextoSuave.copy(alpha = .4f) },
            modifier = Modifier.size(tamano * .5f),
        )
    }
}

/** Portada de una canción; si no tiene, un degradado con nota musical. */
@Composable
fun Portada(c: Cancion?, modifier: Modifier = Modifier, redondez: Dp = 14.dp) {
    val forma = RoundedCornerShape(redondez)
    Box(modifier.clip(forma).background(Jc.Tarjeta2), contentAlignment = Alignment.Center) {
        val vacia: @Composable () -> Unit = {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.linearGradient(listOf(Jc.AzulMarino, Color(0xFF2A2214))),
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (c?.esVideo == true) Icons.Rounded.Videocam else Icons.Rounded.MusicNote, null,
                    tint = Jc.Oro, modifier = Modifier.fillMaxSize(.45f),
                )
            }
        }
        if (c?.portadaUri == null) vacia() else SubcomposeAsyncImage(
            model = c.portadaUri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            error = { vacia() },
            loading = { vacia() },
        )
    }
}

/** Etiqueta pequeña tipo píldora. */
@Composable
fun Pildora(texto: String, color: Color = Jc.Oro, modifier: Modifier = Modifier) {
    Text(
        texto,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = .16f))
            .border(1.dp, color.copy(alpha = .5f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp),
        color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold,
    )
}

fun tiempo(ms: Long): String {
    if (ms <= 0) return "0:00"
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
fun Separador() = Spacer(Modifier.fillMaxWidth().padding(vertical = 6.dp))

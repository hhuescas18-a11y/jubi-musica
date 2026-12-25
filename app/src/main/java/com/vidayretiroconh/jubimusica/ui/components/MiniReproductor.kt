@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.vidayretiroconh.jubimusica.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.Pantalla
import com.vidayretiroconh.jubimusica.ui.theme.Jc

/** Barra fija abajo con la canción que suena. Alto aproximado: 96 dp. */
/** En el inicio la tele ya trae el reproductor: el de abajo solo aparece al bajar (cuando la tele ya no se ve). */
object TeleVisible { val visible = androidx.compose.runtime.mutableStateOf(false) }

@Composable
fun MiniReproductorSiHaceFalta(vm: AppViewModel, enInicio: Boolean, modifier: Modifier = Modifier) {
    if (enInicio && TeleVisible.visible.value) return
    MiniReproductor(vm, modifier)
}

@Composable
fun MiniReproductor(vm: AppViewModel, modifier: Modifier = Modifier) {
    val r by vm.repro.collectAsState()
    val c = r.cancion ?: return
    val forma = RoundedCornerShape(24.dp)
    Column(
        modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth()
            .shadow(18.dp, forma, spotColor = Jc.OroFuerte)
            .clip(forma)
            .background(Brush.horizontalGradient(listOf(Jc.Tarjeta2, Jc.Fondo2)))
            .border(1.dp, Jc.Linea, forma)
            .clickable { vm.ir(Pantalla.Reproduciendo) },
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Portada(c, Modifier.size(58.dp), 12.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                // nombres largos: se deslizan completos en vez de cortarse
                Text(c.titulo, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 2500, repeatDelayMillis = 3000))
                if (c.artista.isNotBlank()) Text(c.artista, fontSize = 15.sp, color = Jc.Oro, maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 3500, repeatDelayMillis = 3000))
            }
            BotonRedondo(Icons.Rounded.SkipPrevious, "Anterior", 46.dp, activo = r.hayAnterior) { vm.anterior() }
            Spacer(Modifier.width(6.dp))
            BotonRedondo(if (r.sonando) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (r.sonando) "Pausa" else "Reproducir", 58.dp, principal = true) { vm.playPausa() }
            Spacer(Modifier.width(6.dp))
            BotonRedondo(Icons.Rounded.SkipNext, "Siguiente", 46.dp, activo = r.haySiguiente) { vm.siguiente() }
        }
        val dur = r.duracionMs.coerceAtLeast(1)
        Box(Modifier.fillMaxWidth().height(4.dp).background(Jc.Tarjeta)) {
            Box(Modifier.fillMaxWidth((r.posicionMs.toFloat() / dur).coerceIn(0f, 1f)).height(4.dp).background(Jc.Dorado))
        }
    }
}

package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.data.Dudosa
import com.vidayretiroconh.jubimusica.playback.Reproductor
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.BotonOro
import com.vidayretiroconh.jubimusica.ui.components.DeslizadorOro
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.components.tiempo
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Lo que se sabe de un archivo de música para comparar dos versiones. */
private data class InfoArchivo(val duracionMs: Long, val kbps: Int, val mb: Double, val formato: String)

private suspend fun leerInfo(ctx: Context, uri: Uri, nombre: String): InfoArchivo = withContext(Dispatchers.IO) {
    val r = MediaMetadataRetriever()
    try {
        runCatching { r.setDataSource(ctx, uri) }
        val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        var kbps = (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L).div(1000).toInt()
        val bytes = runCatching {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c -> if (c.moveToFirst()) c.getLong(0) else null }
        }.getOrNull() ?: 0L
        if (kbps <= 0 && dur > 0 && bytes > 0) kbps = (bytes * 8 / dur).toInt()
        val formato = nombre.substringAfterLast('.', "").uppercase().ifBlank { (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) ?: "").substringAfter('/').uppercase() }
        InfoArchivo(dur, kbps, bytes / 1_048_576.0, formato)
    } finally { runCatching { r.release() } }
}

/** Un lado de la comparación. */
private class LadoComparar(val etiqueta: String, val titulo: String, val artista: String, val archivo: String, val uri: Uri)

/**
 * Ventanas de repetidas: una canción nueva que suena igual a otra que ya tienes,
 * o dos de tu biblioteca que son la misma grabación. Se pueden escuchar las dos y decidir.
 */
@Composable
fun VentanasRepetidas(vm: AppViewModel) {
    val dudosas by vm.dudosas.collectAsState()
    val parejas by vm.parejas.collectAsState()
    val e by vm.biblioteca.collectAsState()
    val d = dudosas.firstOrNull()
    if (d != null) {
        val vieja = e.canciones.firstOrNull { it.id == d.existenteId }
        if (vieja == null) { LaunchedEffect(d) { vm.resolverDudosa(d, "ambas") }; return }
        key(d.uri) { Comparador(
            titulo = "Esta canción ya la tienes",
            subtitulo = "Suenan igual en un ${(d.parecido * 100).roundToInt()} % aunque se llamen distinto. Escúchalas y decide.",
            cuenta = if (dudosas.size > 1) "1 de ${dudosas.size}" else null,
            a = LadoComparar("La que ya tienes", vieja.titulo, vieja.artista, vieja.nombreArchivo, Uri.parse(vieja.mediaUri)),
            b = LadoComparar("La nueva", d.titulo, d.artista, d.nombreArchivo, Uri.parse(d.uri)),
            desfaseMs = d.desfaseMs,
            opciones = listOf(
                Triple("Quedarme con la nueva", "Borro la que tenía. Tus carpetas, letra y estadísticas pasan a la nueva.", "nueva"),
                Triple("Quedarme con la que ya tenía", "No agrego la nueva.", "vieja"),
                Triple("Guardar las dos", "Quedan las dos en tu app.", "ambas"),
            ),
        ) { op -> vm.resolverDudosa(d, op) } }
        return
    }
    val p = parejas.firstOrNull() ?: return
    val ca = e.canciones.firstOrNull { it.id == p.first }; val cb = e.canciones.firstOrNull { it.id == p.second }
    if (ca == null || cb == null) { LaunchedEffect(p) { vm.resolverPareja(p.first, p.second, null) }; return }
    key(p.first + p.second) { Comparador(
        titulo = "Estas dos son la misma canción",
        subtitulo = "Suenan igual en un ${(p.third.parecido * 100).roundToInt()} %. Escúchalas y quédate con la mejor.",
        cuenta = if (parejas.size > 1) "1 de ${parejas.size}" else null,
        a = LadoComparar("Primera", ca.titulo, ca.artista, ca.nombreArchivo, Uri.parse(ca.mediaUri)),
        b = LadoComparar("Segunda", cb.titulo, cb.artista, cb.nombreArchivo, Uri.parse(cb.mediaUri)),
        desfaseMs = p.third.desfaseMs,
        opciones = listOf(
            Triple("Borrar la segunda", "«${cb.titulo}» se borra de tu app.", "b"),
            Triple("Borrar la primera", "«${ca.titulo}» se borra de tu app.", "a"),
            Triple("Dejar las dos", "No borro nada.", "ninguna"),
        ),
    ) { op -> vm.resolverPareja(p.first, p.second, when (op) { "a" -> ca.id; "b" -> cb.id; else -> null }) } }
}

@Composable
private fun Comparador(
    titulo: String, subtitulo: String, cuenta: String?, a: LadoComparar, b: LadoComparar, desfaseMs: Long,
    opciones: List<Triple<String, String, String>>, alElegir: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val vibrar = LocalVibrar.current
    // reproductor propio para comparar (la música principal se pausa)
    val prueba = remember { ExoPlayer.Builder(ctx).build() }
    var cual by remember { mutableStateOf<Int?>(null) }    // 0 = a, 1 = b
    var sonando by remember { mutableStateOf(false) }
    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    DisposableEffect(Unit) {
        val oyente = object : Player.Listener { override fun onIsPlayingChanged(isPlaying: Boolean) { sonando = isPlaying } }
        prueba.addListener(oyente)
        onDispose { prueba.removeListener(oyente); prueba.release() }
    }
    LaunchedEffect(Unit) { while (true) { pos = prueba.currentPosition; dur = prueba.duration.coerceAtLeast(0); delay(250) } }
    fun tocar(i: Int, desde: Long? = null) {
        Reproductor.siExiste()?.pause()
        if (cual != i) {
            prueba.setMediaItem(MediaItem.fromUri(if (i == 0) a.uri else b.uri))
            prueba.prepare()
            cual = i
            prueba.seekTo((desde ?: 0L).coerceAtLeast(0))
            prueba.play()
        } else if (prueba.isPlaying) prueba.pause() else prueba.play()
    }
    val infoA by produceState<InfoArchivo?>(null, a.uri) { value = runCatching { leerInfo(ctx, a.uri, a.archivo) }.getOrNull() }
    val infoB by produceState<InfoArchivo?>(null, b.uri) { value = runCatching { leerInfo(ctx, b.uri, b.archivo) }.getOrNull() }
    val mejor = when {
        infoA == null || infoB == null -> null
        infoA!!.kbps > infoB!!.kbps * 1.1 -> 0
        infoB!!.kbps > infoA!!.kbps * 1.1 -> 1
        else -> null
    }

    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false, dismissOnBackPress = false)) {
        Column(
            Modifier.fillMaxSize().background(Jc.FondoBrillo).windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState()).padding(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🔍", fontSize = 30.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(titulo, fontFamily = Titulos, fontSize = 23.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    if (cuenta != null) Text(cuenta, fontSize = 12.sp, color = Color.White.copy(alpha = .8f))
                }
            }
            Text(subtitulo, fontSize = 14.sp, lineHeight = 19.sp, color = Color.White.copy(alpha = .9f), modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
            listOf(a to infoA, b to infoB).forEachIndexed { i, (lado, info) ->
                val activo = cual == i
                val forma = RoundedCornerShape(22.dp)
                Column(
                    Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(forma)
                        .background(if (activo) Brush.linearGradient(listOf(Jc.Oro.copy(alpha = .3f), Jc.Tarjeta)) else Brush.linearGradient(listOf(Jc.Tarjeta2, Jc.Tarjeta)))
                        .border(if (activo) 2.dp else 1.dp, if (activo) Jc.Oro else Jc.BordeCristal, forma).padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(lado.etiqueta, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro, modifier = Modifier.weight(1f))
                        if (mejor == i) Text("⭐ Mejor calidad", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFD34E))
                    }
                    Text(lado.titulo, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Jc.Texto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (lado.artista.isNotBlank()) Text(lado.artista, fontSize = 14.sp, color = Jc.TextoSuave, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(lado.archivo, fontSize = 11.sp, color = Jc.TextoSuave.copy(alpha = .8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (info == null) "Leyendo el archivo…" else listOfNotNull(
                            info.duracionMs.takeIf { it > 0 }?.let { tiempo(it) },
                            info.formato.ifBlank { null },
                            info.kbps.takeIf { it > 0 }?.let { "$it kbps" },
                            info.mb.takeIf { it > 0 }?.let { "%.1f MB".format(it) },
                        ).joinToString(" · "),
                        fontSize = 13.sp, color = Jc.Texto,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(52.dp).clip(CircleShape).background(Jc.Dorado).clickable { vibrar(Toque.CLIC); tocar(i) },
                            contentAlignment = Alignment.Center,
                        ) { Icon(if (activo && sonando) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (activo && sonando) "Pausar" else "Escuchar", tint = Jc.sobre(Jc.Oro), modifier = Modifier.size(30.dp)) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            if (activo && dur > 0) {
                                DeslizadorOro(pos.toFloat(), 0f..dur.toFloat()) { v -> prueba.seekTo(v.toLong()); pos = v.toLong() }
                                Text("${tiempo(pos)} / ${tiempo(dur)}", fontSize = 12.sp, color = Jc.TextoSuave)
                            } else Text("Toca ▶ para escucharla y adelanta o regresa con la barra.", fontSize = 12.sp, lineHeight = 16.sp, color = Jc.TextoSuave)
                        }
                    }
                }
            }
            if (cual != null) BotonBorde("Escuchar el mismo momento en la otra", Icons.Rounded.SwapHoriz, Modifier.fillMaxWidth()) {
                val otra = 1 - cual!!
                // la misma parte de la canción, aunque una tenga el intro cortado
                val desde = if (otra == 0) pos + desfaseMs else pos - desfaseMs
                tocar(otra, desde)
            }
            Spacer(Modifier.height(16.dp))
            opciones.forEachIndexed { k, (t, detalle, op) ->
                if (k == 0) BotonOro(t, Icons.Rounded.Check, Modifier.fillMaxWidth()) { prueba.stop(); alElegir(op) }
                else BotonBorde(t, if (op == "ambas" || op == "ninguna") Icons.Rounded.ContentCopy else Icons.Rounded.Delete, Modifier.fillMaxWidth()) { prueba.stop(); alElegir(op) }
                Text(detalle, fontSize = 12.sp, lineHeight = 16.sp, color = Color.White.copy(alpha = .8f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp))
            }
            // aire extra abajo: la última opción nunca queda en la zona de los gestos de atrás/inicio
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Suppress("unused") private fun nada(c: Cancion) = c

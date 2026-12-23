package com.vidayretiroconh.jubimusica.ui.components

import android.content.Context
import android.net.Uri
import android.view.LayoutInflater
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.vidayretiroconh.jubimusica.R
import com.vidayretiroconh.jubimusica.ui.screens.ModoCaptura

/** Las portadas guardadas llevan "#marca" para refrescarse; el archivo real es lo de antes del #. */
fun sinMarca(uri: String): String = uri.substringBefore('#')

/** Pide una foto sin la marca, pero recordándola con la marca (así se refresca al cambiarla). */
fun pedirFoto(ctx: Context, uri: String): ImageRequest = ImageRequest.Builder(ctx)
    .data(Uri.parse(sinMarca(uri)))
    .memoryCacheKey(uri).diskCacheKey(uri)
    .crossfade(true)
    .build()

/**
 * Foto o video de portada con su encuadre: [escala] 1 = llena el recuadro (recortando lo que sobre),
 * menos de 1 = se ve completa; [x] y [y] la mueven (parte del ancho y del alto).
 * El video se repite en silencio, sin tocar la música que suena.
 */
@Composable
fun MediaEncuadrada(
    foto: String?, video: String?, escala: Float, x: Float, y: Float, modifier: Modifier,
    inicioMs: Long = 0L, finMs: Long = C.TIME_END_OF_SOURCE,
) {
    val ctx = LocalContext.current
    Box(modifier.clipToBounds()) {
        val capa = Modifier.fillMaxSize().graphicsLayer {
            scaleX = escala; scaleY = escala
            translationX = x * size.width; translationY = y * size.height
        }
        if (foto != null) AsyncImage(pedirFoto(ctx, foto), null, contentScale = ContentScale.Crop, modifier = capa)
        if (video != null) VideoBucle(video, capa, inicioMs, finMs)
    }
}

/** Video corto en bucle, mudo, con su propio reproductor ligero (se pausa si sales de la app). */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoBucle(uri: String, modifier: Modifier, inicioMs: Long = 0L, finMs: Long = C.TIME_END_OF_SOURCE) {
    if (ModoCaptura.activo) return
    val ctx = LocalContext.current
    val jugador = remember(uri) {
        ExoPlayer.Builder(ctx).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            trackSelectionParameters = trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).build()
        }
    }
    var listo by remember(uri) { mutableStateOf(false) }
    LaunchedEffect(jugador, inicioMs, finMs) {
        val item = MediaItem.Builder().setUri(Uri.parse(sinMarca(uri)))
            .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(inicioMs).setEndPositionMs(finMs).build())
            .build()
        jugador.setMediaItem(item)
        jugador.prepare()
        jugador.play()
    }
    DisposableEffect(jugador) {
        val oyente = object : Player.Listener { override fun onRenderedFirstFrame() { listo = true } }
        jugador.addListener(oyente)
        onDispose { jugador.removeListener(oyente); jugador.release() }
    }
    val ciclo = LocalLifecycleOwner.current
    DisposableEffect(ciclo, jugador) {
        val o = LifecycleEventObserver { _, ev ->
            when (ev) {
                Lifecycle.Event.ON_STOP -> jugador.pause()
                Lifecycle.Event.ON_START -> jugador.play()
                else -> Unit
            }
        }
        ciclo.lifecycle.addObserver(o)
        onDispose { ciclo.lifecycle.removeObserver(o) }
    }
    AndroidView(
        modifier = modifier.graphicsLayer { alpha = if (listo) 1f else 0f },
        factory = { c ->
            (LayoutInflater.from(c).inflate(R.layout.video_jubi, null) as PlayerView).apply {
                player = jugador
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
            }
        },
        onRelease = { it.player = null },
    )
}

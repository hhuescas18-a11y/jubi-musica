package com.vidayretiroconh.jubimusica.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import kotlin.math.roundToInt

/** Borde del color de acento con brillo (como luz que pega en metal). Se recalcula si cambia el acento. */
val BordeOro: Brush get() = bordeAcento()

fun bordeAcento(): Brush = Brush.linearGradient(
    listOf(Jc.OroClaro.copy(alpha = .95f), Jc.Oro.copy(alpha = .25f), Jc.OroFuerte.copy(alpha = .8f)),
)

/** Efecto de "se hunde un poquito" al presionar, con rebote suave al soltar. */
@Composable
fun Modifier.efectoPresion(fuente: MutableInteractionSource, hundir: Float = .94f): Modifier {
    val presionado by fuente.collectIsPressedAsState()
    val escala by animateFloatAsState(
        if (presionado) hundir else 1f,
        spring(dampingRatio = .5f, stiffness = Spring.StiffnessMedium), label = "presion",
    )
    return this.graphicsLayer { scaleX = escala; scaleY = escala }
}

/** Botón grande dorado: mínimo 64 dp de alto, se hunde y vibra al tocarlo. */
@Composable
fun BotonOro(
    texto: String,
    icono: ImageVector? = null,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    onClick: () -> Unit,
) {
    val vibrar = LocalVibrar.current
    val fuente = remember { MutableInteractionSource() }
    val forma = RoundedCornerShape(22.dp)
    Row(
        modifier
            .efectoPresion(fuente)
            .defaultMinSize(minHeight = 58.dp)
            .shadow(if (habilitado) 12.dp else 0.dp, forma, ambientColor = Jc.OroFuerte, spotColor = Jc.OroFuerte)
            .clip(forma)
            .background(if (habilitado) Jc.Dorado else Brush.linearGradient(listOf(Jc.Tarjeta2, Jc.Tarjeta2)))
            .drawBehind {
                // brillo superior, como laca
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = .28f), Color.Transparent), endY = size.height * .55f),
                    cornerRadius = CornerRadius(22.dp.toPx()),
                )
            }
            .clickable(interactionSource = fuente, indication = LocalIndication.current, enabled = habilitado) {
                vibrar(Toque.FUERTE); onClick()
            }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val color = if (habilitado) Jc.sobre(Jc.Oro) else Jc.TextoSuave
        if (icono != null) {
            Icon(icono, null, tint = color, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(
            // con letra grande el texto baja a un segundo renglón en vez de cortarse
            texto, color = color, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 20.sp,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Botón grande con borde de oro (secundario). */
@Composable
fun BotonBorde(
    texto: String,
    icono: ImageVector? = null,
    modifier: Modifier = Modifier,
    activo: Boolean = true,
    onClick: () -> Unit,
) {
    val vibrar = LocalVibrar.current
    val fuente = remember { MutableInteractionSource() }
    val forma = RoundedCornerShape(20.dp)
    Row(
        modifier
            .efectoPresion(fuente)
            .defaultMinSize(minHeight = 52.dp)
            .clip(forma)
            .background(Jc.Cristal)
            .border(1.dp, if (activo) bordeAcento() else Brush.linearGradient(listOf(Jc.BordeCristal, Jc.BordeCristal)), forma)
            .clickable(interactionSource = fuente, indication = LocalIndication.current, enabled = activo) {
                vibrar(Toque.CLIC); onClick()
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icono != null) {
            Icon(icono, null, tint = if (activo) Jc.Oro else Jc.TextoSuave.copy(alpha = .5f), modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            texto, color = if (activo) Jc.Texto else Jc.TextoSuave.copy(alpha = .5f),
            fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 18.sp, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Botón redondo premium (controles del reproductor). */
@Composable
fun BotonRedondo(
    icono: ImageVector,
    descripcion: String,
    tamano: Dp = 64.dp,
    principal: Boolean = false,
    activo: Boolean = true,
    encendido: Boolean = false,   // para aleatorio/repetir: brilla en dorado cuando está activo
    onClick: () -> Unit,
) {
    val vibrar = LocalVibrar.current
    val fuente = remember { MutableInteractionSource() }
    Box(
        Modifier
            .efectoPresion(fuente, if (principal) .9f else .88f)
            .size(tamano)
            .shadow(if (principal) 18.dp else 0.dp, CircleShape, ambientColor = Jc.OroFuerte, spotColor = Jc.OroFuerte)
            .clip(CircleShape)
            .background(
                when {
                    principal -> Jc.Dorado
                    encendido -> Brush.radialGradient(listOf(Jc.Oro.copy(alpha = .35f), Jc.Tarjeta2))
                    else -> Brush.verticalGradient(listOf(Color(0x2EFFFFFF), Color(0x0FFFFFFF)))
                },
            )
            .drawBehind {
                // reflejo de luz arriba
                drawCircle(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = if (principal) .30f else .07f), Color.Transparent),
                        endY = size.height * .6f,
                    ),
                    radius = size.minDimension / 2f * .96f,
                )
            }
            .then(
                if (principal) Modifier
                else Modifier.border(1.dp, if (encendido) BordeOro else Brush.linearGradient(listOf(Jc.Oro.copy(alpha = .28f), Jc.Oro.copy(alpha = .08f))), CircleShape),
            )
            .clickable(interactionSource = fuente, indication = LocalIndication.current, enabled = activo) {
                vibrar(if (principal) Toque.FUERTE else Toque.CLIC); onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icono, descripcion,
            tint = when {
                principal -> Jc.sobre(Jc.Oro)
                encendido -> Jc.OroClaro
                activo -> Jc.Texto
                else -> Jc.TextoSuave.copy(alpha = .35f)
            },
            modifier = Modifier.size(tamano * if (principal) .48f else .44f),
        )
    }
}

/**
 * Barra de avance propia: pista fina, relleno dorado, perilla con brillo.
 * Al arrastrar, la perilla crece y aparece una burbuja con el tiempo.
 */
@Composable
fun BarraProgreso(
    progreso: Float,
    duracionMs: Long,
    escala: Float = 1f,
    modifier: Modifier = Modifier,
    alSoltar: (Float) -> Unit,
) {
    val vibrar = LocalVibrar.current
    var arrastrando by remember { mutableStateOf(false) }
    var valor by remember { mutableFloatStateOf(0f) }
    val soltar by rememberUpdatedState(alSoltar)
    val mostrado = if (arrastrando) valor else progreso.coerceIn(0f, 1f)
    val radio by animateDpAsState(if (arrastrando) 13.dp * escala else 8.dp * escala, label = "perilla")
    val alto = 6.dp * escala

    BoxWithConstraints(modifier.fillMaxWidth().height(48.dp * escala)) {
        val anchoPx = with(LocalDensity.current) { maxWidth.toPx() }
        Canvas(
            Modifier.fillMaxSize()
                .pointerTapYArrastre(
                    alTocar = { f -> vibrar(Toque.LIGERO); soltar(f) },
                    alEmpezar = { f -> arrastrando = true; valor = f; vibrar(Toque.LIGERO) },
                    alMover = { f -> valor = f },
                    alTerminar = { soltar(valor); arrastrando = false },
                ),
        ) {
            val y = size.height / 2f
            val h = alto.toPx()
            val r = radio.toPx()
            val x = (mostrado * size.width).coerceIn(r, size.width - r)
            // pista
            drawRoundRect(Color(0xFF3A332A), Offset(0f, y - h / 2), Size(size.width, h), CornerRadius(h / 2))
            // relleno dorado
            drawRoundRect(
                Brush.horizontalGradient(listOf(Jc.OroOscuro, Jc.OroFuerte, Jc.OroClaro), endX = x.coerceAtLeast(1f)),
                Offset(0f, y - h / 2), Size(x, h), CornerRadius(h / 2),
            )
            // halo y perilla
            drawCircle(Jc.OroClaro.copy(alpha = if (arrastrando) .22f else .12f), r * 2.1f, Offset(x, y))
            drawCircle(Brush.radialGradient(listOf(Color.White, Jc.OroClaro, Jc.OroFuerte), Offset(x - r * .3f, y - r * .3f), r * 1.4f), r, Offset(x, y))
        }
        if (arrastrando && duracionMs > 0) {
            val xBurbuja = (mostrado * anchoPx).roundToInt()
            Text(
                tiempo((mostrado * duracionMs).toLong()),
                color = Jc.sobre(Jc.Oro), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp,
                modifier = Modifier
                    .offset { IntOffset((xBurbuja - 70).coerceIn(0, (anchoPx - 140).toInt().coerceAtLeast(0)), (-48 * escala * density).roundToInt()) }
                    .clip(RoundedCornerShape(12.dp)).background(Jc.Dorado)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

/**
 * Deslizador propio (reemplaza al de Android): pista fina, relleno del acento y perilla con brillo.
 * Devuelve el valor mientras se arrastra. [pasos] > 0 lo hace saltar en escalones (vibra en cada uno).
 */
@Composable
fun DeslizadorOro(
    valor: Float,
    rango: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    pasos: Int = 0,
    alCambiar: (Float) -> Unit,
) {
    val vibrar = LocalVibrar.current
    var arrastrando by remember { mutableStateOf(false) }
    val cambiar by rememberUpdatedState(alCambiar)
    val actual by rememberUpdatedState(valor)
    fun aValor(f: Float): Float {
        val v = rango.start + f.coerceIn(0f, 1f) * (rango.endInclusive - rango.start)
        if (pasos <= 0) return v
        val paso = (rango.endInclusive - rango.start) / pasos
        return (rango.start + Math.round((v - rango.start) / paso) * paso).coerceIn(rango.start, rango.endInclusive)
    }
    fun mover(f: Float) {
        val n = aValor(f)
        if (n != actual) {
            vibrar(if (n <= rango.start || n >= rango.endInclusive) Toque.TOPE else Toque.LIGERO)
            cambiar(n)
        }
    }
    val fr = ((valor - rango.start) / (rango.endInclusive - rango.start)).coerceIn(0f, 1f)
    val radio by animateDpAsState(if (arrastrando) 13.dp else 10.dp, label = "perilla")
    Canvas(
        modifier.fillMaxWidth().height(44.dp)
            .pointerTapYArrastre(
                alTocar = { f -> mover(f) },
                alEmpezar = { f -> arrastrando = true; mover(f) },
                alMover = { f -> mover(f) },
                alTerminar = { arrastrando = false },
            ),
    ) {
        val y = size.height / 2f
        val h = 6.dp.toPx()
        val r = radio.toPx()
        val x = (fr * size.width).coerceIn(r, size.width - r)
        drawRoundRect(Color(0x26FFFFFF), Offset(0f, y - h / 2), Size(size.width, h), CornerRadius(h / 2))
        if (pasos in 1..20) for (k in 0..pasos) {
            val xx = (k.toFloat() / pasos * size.width).coerceIn(r, size.width - r)
            drawCircle(Color(0x40FFFFFF), 2.dp.toPx(), Offset(xx, y))
        }
        drawRoundRect(
            Brush.horizontalGradient(listOf(Jc.OroOscuro, Jc.Oro, Jc.OroClaro), endX = x.coerceAtLeast(1f)),
            Offset(0f, y - h / 2), Size(x, h), CornerRadius(h / 2),
        )
        drawCircle(Jc.OroClaro.copy(alpha = if (arrastrando) .25f else .12f), r * 2f, Offset(x, y))
        drawCircle(Brush.radialGradient(listOf(Color.White, Jc.OroClaro, Jc.Oro), Offset(x - r * .3f, y - r * .3f), r * 1.4f), r, Offset(x, y))
    }
}

/** Superficie de cristal: fondo translúcido + borde de luz. */
fun Modifier.cristal(forma: androidx.compose.ui.graphics.Shape = RoundedCornerShape(22.dp), activo: Boolean = false): Modifier =
    this.clip(forma)
        .background(Brush.verticalGradient(listOf(Color(0x1AFFFFFF), Color(0x0AFFFFFF))))
        .border(1.dp, if (activo) bordeAcento() else Brush.linearGradient(listOf(Color(0x29FFFFFF), Color(0x0DFFFFFF))), forma)

/** Tocar para saltar o arrastrar para buscar (devuelve fracciones 0..1). */
@Composable
private fun Modifier.pointerTapYArrastre(
    alTocar: (Float) -> Unit,
    alEmpezar: (Float) -> Unit,
    alMover: (Float) -> Unit,
    alTerminar: () -> Unit,
): Modifier {
    val tocar by rememberUpdatedState(alTocar)
    val empezar by rememberUpdatedState(alEmpezar)
    val mover by rememberUpdatedState(alMover)
    val terminar by rememberUpdatedState(alTerminar)
    return this
        .then(
            Modifier.pointerInput("toque") {
                detectTapGestures(onTap = { o -> tocar((o.x / size.width).coerceIn(0f, 1f)) })
            },
        )
        .then(
            Modifier.pointerInput("arrastre") {
                detectHorizontalDragGestures(
                    onDragStart = { o -> empezar((o.x / size.width).coerceIn(0f, 1f)) },
                    onDragEnd = { terminar() },
                    onDragCancel = { terminar() },
                    onHorizontalDrag = { cambio, _ -> mover((cambio.position.x / size.width).coerceIn(0f, 1f)) },
                )
            },
        )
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
            model = pedirFoto(androidx.compose.ui.platform.LocalContext.current, c.portadaUri),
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
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
    else "%d:%02d".format(s / 60, s % 60)
}

@Composable
fun Separador() = Spacer(Modifier.fillMaxWidth().padding(vertical = 6.dp))

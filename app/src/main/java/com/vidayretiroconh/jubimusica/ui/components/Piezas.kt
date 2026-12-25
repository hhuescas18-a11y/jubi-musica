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
import com.vidayretiroconh.jubimusica.data.EstiloBarra
import com.vidayretiroconh.jubimusica.data.EstiloBotones
import kotlin.math.abs
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
            textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis,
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
            maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Botón redondo premium (controles del reproductor) en 4 estilos: Joya dorada, Cristal, Minimal y Neón.
 * En Minimal, el botón principal lleva alrededor un anillo con lo que va de la canción ([anillo] 0..1).
 */
@Composable
fun BotonRedondo(
    icono: ImageVector,
    descripcion: String,
    tamano: Dp = 64.dp,
    principal: Boolean = false,
    activo: Boolean = true,
    encendido: Boolean = false,   // para aleatorio/repetir: brilla cuando está activo
    estilo: EstiloBotones = EstiloBotones.JOYA,
    anillo: Float? = null,
    onClick: () -> Unit,
) {
    val vibrar = LocalVibrar.current
    val fuente = remember { MutableInteractionSource() }
    val neon = Jc.Neon.ifEmpty { listOf(Jc.OroClaro, Jc.Oro) }
    val colNeon = if (principal) neon.first() else neon.getOrElse(1) { neon.first() }
    Box(
        Modifier
            .efectoPresion(fuente, if (principal) .9f else .88f)
            .size(tamano)
            .then(
                when {
                    estilo == EstiloBotones.JOYA && principal -> Modifier.shadow(18.dp, CircleShape, ambientColor = Jc.OroFuerte, spotColor = Jc.OroFuerte)
                    else -> Modifier
                },
            )
            .drawBehind {
                val r = size.minDimension / 2f
                val c = Offset(size.width / 2f, size.height / 2f)
                when (estilo) {
                    EstiloBotones.JOYA -> {
                        if (principal) {
                            drawCircle(Brush.radialGradient(listOf(Jc.OroClaro, Jc.Oro, Jc.OroOscuro), Offset(c.x - r * .35f, c.y - r * .4f), r * 1.25f), r, c)
                            drawCircle(Color.White.copy(alpha = .35f), r - 2.dp.toPx(), c, style = Stroke(1.5.dp.toPx()))
                        } else {
                            drawCircle(
                                if (encendido) Brush.radialGradient(listOf(Jc.Oro.copy(alpha = .35f), Jc.Tarjeta2), c, r)
                                else Brush.verticalGradient(listOf(Color(0x2EFFFFFF), Color(0x0FFFFFFF))), r, c,
                            )
                            drawCircle(Brush.linearGradient(listOf(Jc.OroClaro.copy(alpha = if (encendido) .9f else .7f), Jc.OroOscuro.copy(alpha = .25f)), Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r)), r - .6.dp.toPx(), c, style = Stroke(1.4.dp.toPx()))
                        }
                        drawCircle(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (principal) .30f else .07f), Color.Transparent), endY = size.height * .6f), r * .96f, c)
                    }
                    EstiloBotones.CRISTAL -> {
                        if (principal) drawCircle(Brush.radialGradient(listOf(colNeon.copy(alpha = .45f), Color.Transparent), c, r * 1.9f), r * 1.9f, c)
                        drawCircle(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (principal) .30f else .14f), Color.White.copy(alpha = if (principal) .10f else .05f))), r, c)
                        drawCircle(Color.White.copy(alpha = if (principal) .55f else if (encendido) .7f else .32f), r - .7.dp.toPx(), c, style = Stroke(if (principal) 2.dp.toPx() else 1.3.dp.toPx()))
                        drawCircle(Brush.verticalGradient(listOf(Color.White.copy(alpha = .45f), Color.Transparent), startY = c.y - r, endY = c.y), r * .62f, Offset(c.x, c.y - r * .38f))
                    }
                    EstiloBotones.MINIMAL -> {
                        if (principal) {
                            drawCircle(Color.White.copy(alpha = .16f), r - 2.dp.toPx(), c, style = Stroke(2.dp.toPx()))
                            val a = (anillo ?: 0f).coerceIn(0f, 1f)
                            if (a > 0f) drawArc(Jc.Oro, -90f, 360f * a, false, Offset(c.x - r + 2.dp.toPx(), c.y - r + 2.dp.toPx()), Size((r - 2.dp.toPx()) * 2, (r - 2.dp.toPx()) * 2), style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round))
                        } else if (encendido) drawCircle(Jc.Oro, 2.5.dp.toPx(), Offset(c.x, c.y + r * .78f))
                    }
                    EstiloBotones.NEON -> {
                        val col = if (encendido) Jc.OroClaro else colNeon
                        drawCircle(Brush.radialGradient(listOf(col.copy(alpha = .16f), Color.Transparent), c, r), r, c)
                        for ((ancho, alfa) in listOf(10f to .10f, 6f to .22f, 2.2f to .95f)) drawCircle(col.copy(alpha = alfa), r - 6.dp.toPx(), c, style = Stroke(ancho.dp.toPx() * if (principal) 1f else .8f))
                        drawCircle(Color.White.copy(alpha = .7f), r - 6.dp.toPx(), c, style = Stroke(.8.dp.toPx()))
                    }
                }
            }
            .clip(CircleShape)
            .clickable(interactionSource = fuente, indication = LocalIndication.current, enabled = activo) {
                vibrar(if (principal) Toque.FUERTE else Toque.CLIC); onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icono, descripcion,
            tint = when {
                !activo -> Jc.TextoSuave.copy(alpha = .35f)
                estilo == EstiloBotones.JOYA && principal -> Jc.sobre(Jc.Oro)
                estilo == EstiloBotones.NEON -> androidx.compose.ui.graphics.lerp(if (encendido) Jc.OroClaro else colNeon, Color.White, .55f)
                encendido -> Jc.OroClaro
                estilo == EstiloBotones.MINIMAL && !principal -> Jc.Texto.copy(alpha = .85f)
                else -> Jc.Texto
            },
            modifier = Modifier.size(tamano * if (principal) .48f else .44f),
        )
    }
}

/**
 * Barra de avance (la línea del tiempo) en 5 estilos: la onda real de la canción, hilo de oro, cápsula de cristal,
 * neón o perlas. Se toca para brincar o se arrastra; al arrastrar aparece una burbuja con el tiempo.
 * Si la onda de la canción todavía no está lista, se ve como hilo (nunca se inventa una onda).
 */
@Composable
fun BarraProgreso(
    progreso: Float,
    duracionMs: Long,
    escala: Float = 1f,
    modifier: Modifier = Modifier,
    estilo: EstiloBarra = EstiloBarra.HILO,
    onda: FloatArray? = null,
    alSoltar: (Float) -> Unit,
) {
    val vibrar = LocalVibrar.current
    var arrastrando by remember { mutableStateOf(false) }
    var valor by remember { mutableFloatStateOf(0f) }
    val soltar by rememberUpdatedState(alSoltar)
    val mostrado = if (arrastrando) valor else progreso.coerceIn(0f, 1f)
    val radio by animateDpAsState(if (arrastrando) 13.dp * escala else 8.dp * escala, label = "perilla")
    val tipo = if (estilo == EstiloBarra.ONDA && (onda == null || onda.isEmpty())) EstiloBarra.HILO else estilo
    val barras = remember(onda) { onda?.takeIf { it.isNotEmpty() }?.let { com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.muestrear(it, 56) } }
    val neon = Jc.Neon.ifEmpty { listOf(Jc.OroClaro, Jc.Oro) }
    val alto = 6.dp * escala

    BoxWithConstraints(modifier.fillMaxWidth().height((if (tipo == EstiloBarra.ONDA) 56.dp else 48.dp) * escala)) {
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
            when (tipo) {
                EstiloBarra.ONDA -> {
                    val v = barras ?: FloatArray(0)
                    val n = v.size.coerceAtLeast(1)
                    val paso = size.width / n
                    for (i in v.indices) {
                        val bh = (size.height * .78f * v[i]).coerceAtLeast(paso * .6f)
                        val bx = i * paso + paso * .2f
                        val hecho = (i + .5f) / n <= mostrado
                        drawRoundRect(
                            if (hecho) Brush.verticalGradient(listOf(Jc.OroClaro, Jc.OroOscuro), y - bh / 2, y + bh / 2) else Brush.verticalGradient(listOf(Color.White.copy(alpha = .24f), Color.White.copy(alpha = .16f))),
                            Offset(bx, y - bh / 2), Size(paso * .6f, bh), CornerRadius(paso * .3f),
                        )
                    }
                    drawRect(Color.White, Offset(x - 1.5.dp.toPx(), y - size.height * .42f), Size(3.dp.toPx(), size.height * .84f))
                    drawCircle(Color.White, (if (arrastrando) 7.dp else 5.dp).toPx(), Offset(x, y - size.height * .42f))
                }
                EstiloBarra.HILO -> {
                    drawRoundRect(Color(0xFF3A332A), Offset(0f, y - h / 2), Size(size.width, h), CornerRadius(h / 2))
                    drawRoundRect(Brush.horizontalGradient(listOf(Jc.OroOscuro, Jc.OroFuerte, Jc.OroClaro), endX = x.coerceAtLeast(1f)), Offset(0f, y - h / 2), Size(x, h), CornerRadius(h / 2))
                    drawCircle(Jc.OroClaro.copy(alpha = if (arrastrando) .22f else .12f), r * 2.1f, Offset(x, y))
                    drawCircle(Brush.radialGradient(listOf(Color.White, Jc.OroClaro, Jc.OroFuerte), Offset(x - r * .3f, y - r * .3f), r * 1.4f), r, Offset(x, y))
                }
                EstiloBarra.CAPSULA -> {
                    val ch = 22.dp.toPx() * escala
                    drawRoundRect(Color.White.copy(alpha = .10f), Offset(0f, y - ch / 2), Size(size.width, ch), CornerRadius(ch / 2))
                    drawRoundRect(Brush.horizontalGradient(listOf(Jc.OroOscuro.copy(alpha = .75f), Jc.OroClaro), endX = x.coerceAtLeast(ch)), Offset(0f, y - ch / 2), Size(x.coerceAtLeast(ch), ch), CornerRadius(ch / 2))
                    drawRoundRect(Color.White.copy(alpha = .28f), Offset(ch * .3f, y - ch * .36f), Size((x - ch * .6f).coerceAtLeast(0f), ch * .22f), CornerRadius(ch * .11f))
                    drawRoundRect(Color.White.copy(alpha = .32f), Offset(0f, y - ch / 2), Size(size.width, ch), CornerRadius(ch / 2), style = Stroke(1.dp.toPx()))
                }
                EstiloBarra.NEON -> {
                    val a = neon.getOrElse(1) { neon.first() }; val b = neon.first()
                    drawLine(Color.White.copy(alpha = .12f), Offset(0f, y), Offset(size.width, y), 2.dp.toPx(), StrokeCap.Round)
                    for ((ancho, alfa) in listOf(10f to .10f, 5f to .25f, 2.5f to 1f)) {
                        drawLine(Brush.horizontalGradient(listOf(a.copy(alpha = alfa), b.copy(alpha = alfa)), endX = x.coerceAtLeast(1f)), Offset(0f, y), Offset(x, y), ancho.dp.toPx() * escala, StrokeCap.Round)
                    }
                    drawCircle(Brush.radialGradient(listOf(b.copy(alpha = .6f), Color.Transparent), Offset(x, y), r * 3f), r * 3f, Offset(x, y))
                    drawCircle(Color.White, r * .55f, Offset(x, y))
                    for ((dx, dy, rr) in listOf(Triple(-1.7f, -.9f, .22f), Triple(-2.6f, .7f, .16f), Triple(-1.2f, 1.1f, .18f))) drawCircle(lerpColor(b, Color.White, .6f).copy(alpha = .8f), r * rr, Offset(x + r * dx, y + r * dy))
                }
                EstiloBarra.PERLAS -> {
                    val n = (size.width / (9.dp.toPx() * escala)).toInt().coerceIn(12, 48)
                    val paso = size.width / (n - 1)
                    for (i in 0 until n) {
                        val px = i * paso; val t = i / (n - 1f)
                        val hecho = t <= mostrado
                        val actual = abs(t - mostrado) < .5f / (n - 1)
                        val rr = (if (actual) 6.5f else if (hecho) 4.2f else 2.8f).dp.toPx() * escala
                        if (actual) drawCircle(Jc.OroClaro.copy(alpha = .35f), rr * 2.4f, Offset(px, y))
                        if (hecho) drawCircle(Brush.radialGradient(listOf(Color.White, Jc.Oro), Offset(px - rr * .3f, py(y, rr)), rr * 1.3f), rr, Offset(px, y))
                        else drawCircle(Color.White.copy(alpha = .2f), rr, Offset(px, y))
                    }
                }
            }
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

private fun py(y: Float, rr: Float) = y - rr * .3f
private fun lerpColor(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)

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

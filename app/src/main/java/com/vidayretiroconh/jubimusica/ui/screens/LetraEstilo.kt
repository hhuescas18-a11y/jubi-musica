package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.em
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import com.vidayretiroconh.jubimusica.data.Ajustes
import com.vidayretiroconh.jubimusica.data.FuenteLetra
import com.vidayretiroconh.jubimusica.data.Karaoke
import com.vidayretiroconh.jubimusica.data.Letra
import com.vidayretiroconh.jubimusica.data.Resalte
import com.vidayretiroconh.jubimusica.data.Traductor
import com.vidayretiroconh.jubimusica.data.Traduccion
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.components.BordeOro
import com.vidayretiroconh.jubimusica.ui.components.BotonBorde
import com.vidayretiroconh.jubimusica.ui.components.ColoresPremium
import com.vidayretiroconh.jubimusica.ui.components.DeslizadorOro
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.components.cristal
import com.vidayretiroconh.jubimusica.ui.theme.Cuerpo
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import kotlin.math.abs
import kotlin.math.roundToInt

fun familiaDe(f: FuenteLetra): FontFamily = when (f) {
    FuenteLetra.MODERNA -> Titulos
    FuenteLetra.SUAVE -> Cuerpo
    FuenteLetra.CLASICA -> FontFamily.Serif
    FuenteLetra.MANUSCRITA -> FontFamily.Cursive
    FuenteLetra.FIESTA -> com.vidayretiroconh.jubimusica.ui.components.LetraMarca
}

fun nombreFuente(f: FuenteLetra) = when (f) {
    FuenteLetra.MODERNA -> "Moderna"; FuenteLetra.SUAVE -> "Suave"; FuenteLetra.CLASICA -> "Clásica"; FuenteLetra.MANUSCRITA -> "A mano"; FuenteLetra.FIESTA -> "Fiesta"
}

fun nombreKaraoke(k: Karaoke) = when (k) {
    Karaoke.RELLENO -> "Relleno"; Karaoke.PALABRA -> "Palabra"; Karaoke.LINEA -> "Línea"; Karaoke.BRINCO -> "Brinco"; Karaoke.ARCOIRIS -> "Arcoíris"
}

/** Todo lo que decide cómo se ve la letra (se arma una vez con los Ajustes). */
class EstiloLetra(
    val fuente: FontFamily,
    val colorActual: Color,
    val opacidad: Float,
    val karaoke: Karaoke,
    val resalte: Resalte,
    val fuerza: Float,
    val traduccion: List<String>?,
    val modo: Traduccion,
    val peso: FontWeight = FontWeight.Bold,
    val contorno: Float = 0f,
    val colorContorno: Color = Color.Black,
    val sombra: Float = .55f,
    val brillo: Float = .55f,
    val arcoiris: List<Color> = emptyList(),
) {
    /** Las líneas que no se cantan: un poco más delgadas que la actual. */
    val pesoOtras: FontWeight get() = FontWeight((peso.weight - 200).coerceIn(300, 700))
    /** Sombra debajo de las letras (para leer sobre cualquier fondo). */
    val sombraTexto: Shadow? get() = if (sombra <= .01f) null else Shadow(Color.Black.copy(alpha = (.25f + .65f * sombra).coerceAtMost(1f)), Offset(0f, 1f + 2.5f * sombra), 3f + 12f * sombra)

    /** Texto principal y secundario de una línea, según el modo de traducción. */
    fun textos(letra: Letra, i: Int): Pair<String, String?> {
        val orig = letra.lineas.getOrNull(i)?.texto.orEmpty()
        val trad = traduccion?.getOrNull(i)?.takeIf { it.isNotBlank() && !it.equals(orig, ignoreCase = true) }
        return when {
            trad == null -> orig to null
            modo == Traduccion.ORIGINAL -> orig to null
            modo == Traduccion.TRADUCIDA -> trad to null
            modo == Traduccion.AMBAS -> orig to trad
            else -> trad to orig
        }
    }
    /** ¿El texto principal es el original? (solo entonces se rellena palabra por palabra) */
    val principalOriginal get() = traduccion == null || modo == Traduccion.ORIGINAL || modo == Traduccion.AMBAS

    /** La línea que se canta, con todo el estilo elegido. */
    fun cantado(letra: Letra, i: Int, posMs: Long, base: Color): AnnotatedString =
        textoCantado(letra, i, posMs, karaoke, base, colorActual, brillo, arcoiris)
}

/** Color de la línea que se canta, con su intensidad (menos intensidad = más claro, tipo pastel). */
fun colorDeLetra(a: Ajustes, acento: Color): Color {
    val c = if (a.colorLetra == 0L) acento else Color(a.colorLetra)
    return lerp(Color.White, c, a.intensidadColor.coerceIn(.15f, 1f))
}

@Composable
fun estiloLetraDe(a: Ajustes, traduccion: List<String>?): EstiloLetra = EstiloLetra(
    fuente = familiaDe(a.fuenteLetra),
    colorActual = colorDeLetra(a, Jc.OroClaro),
    opacidad = a.opacidadOtras.coerceIn(.2f, 1f),
    karaoke = a.estiloKaraoke,
    resalte = a.resalte,
    fuerza = a.resalteFuerza,
    traduccion = traduccion,
    modo = a.modoTraduccion,
    peso = FontWeight(a.grosorLetra.coerceIn(300, 800)),   // las fuentes llegan hasta 800 (extra gruesa)
    contorno = a.contornoLetra,
    colorContorno = Color(a.colorContorno),
    sombra = a.sombraLetra,
    brillo = a.brilloLetra,
    arcoiris = Jc.Neon.ifEmpty { Jc.paleta.neon.map { Color(it) } }.let { if (it.size >= 2) it else listOf(Color(0xFFFF3FA4), Color(0xFF3FE0FF), Color(0xFFFFE45C)) },
)

/**
 * Texto de letra con contorno opcional: se dibuja primero el contorno (mismo texto, solo la orilla)
 * y encima el relleno. Así se lee perfecto sobre cualquier video.
 */
@Composable
fun TextoLetra(
    texto: AnnotatedString, est: EstiloLetra, style: TextStyle, modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE, overflow: androidx.compose.ui.text.style.TextOverflow = androidx.compose.ui.text.style.TextOverflow.Clip,
) {
    Box(modifier) {
        if (est.contorno > .01f) {
            val px = with(androidx.compose.ui.platform.LocalDensity.current) { (.8.dp + 3.dp * est.contorno).toPx() }
            val soloOrilla = remember(texto, est.colorContorno) {
                AnnotatedString(texto.text, texto.spanStyles.map { r -> AnnotatedString.Range(r.item.copy(color = est.colorContorno, shadow = null), r.start, r.end) })
            }
            Text(
                soloOrilla, maxLines = maxLines, overflow = overflow,
                style = style.copy(color = est.colorContorno, shadow = est.sombraTexto, drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(px, join = androidx.compose.ui.graphics.StrokeJoin.Round)),
            )
        }
        Text(texto, maxLines = maxLines, overflow = overflow, style = if (est.contorno > .01f) style.copy(shadow = null) else style)
    }
}

private fun colorArcoiris(cols: List<Color>, f: Float): Color {
    if (cols.isEmpty()) return Color.White
    if (cols.size == 1) return cols[0]
    val x = ((f % 1f) + 1f) % 1f * cols.size
    val i = x.toInt() % cols.size
    return lerp(cols[i], cols[(i + 1) % cols.size], x - x.toInt())
}

/**
 * La línea que se canta, con el color avanzando:
 * RELLENO letra por letra (suave), PALABRA palabra por palabra con brillo, LINEA toda de una vez,
 * BRINCO la palabra que se canta crece y regresa, ARCOIRIS el color avanza con los colores del neón.
 */
fun textoCantado(
    letra: Letra, i: Int, posMs: Long, modo: Karaoke, base: Color, lleno: Color,
    brilloF: Float = .55f, arco: List<Color> = emptyList(),
): AnnotatedString {
    val texto = letra.lineas.getOrNull(i)?.texto.orEmpty().ifBlank { "♪" }
    if (modo == Karaoke.LINEA || !letra.sincronizada) return AnnotatedString(texto, SpanStyle(color = lleno))
    val (pal, fin) = letra.palabrasDe(i)
    if (pal.isEmpty()) return AnnotatedString(texto, SpanStyle(color = lleno))
    val brillo = if (brilloF > .01f) Shadow(lleno.copy(alpha = (.2f + .7f * brilloF).coerceAtMost(1f)), Offset.Zero, 6f + 20f * brilloF) else null
    val total = texto.length.coerceAtLeast(1)
    val giro = (posMs % 4000) / 4000f
    var pos = 0
    val b = AnnotatedString.Builder()
    pal.forEachIndexed { k, w ->
        val ini = w.ms
        val f = pal.getOrNull(k + 1)?.ms ?: fin
        val prog = ((posMs - ini).toFloat() / (f - ini).coerceAtLeast(1)).coerceIn(0f, 1f)
        val actual = posMs in ini until f
        when (modo) {
            Karaoke.PALABRA -> {
                val col = if (posMs >= ini) lleno else base
                b.pushStyle(SpanStyle(color = col, shadow = if (actual) Shadow(lleno.copy(alpha = .9f), Offset.Zero, 10f + 24f * brilloF) else if (posMs >= ini) brillo else null))
                b.append(w.texto); b.pop()
            }
            else -> {
                val n = w.texto.length
                val llenas = prog * n
                // brinco: la palabra que se canta crece rápido y regresa suave
                val crece = if (modo == Karaoke.BRINCO && actual) 1f + .2f * kotlin.math.sin(Math.PI * minOf(1f, prog * 1.8f)).toFloat() else 1f
                if (crece != 1f) b.pushStyle(SpanStyle(fontSize = crece.em))
                w.texto.forEachIndexed { idx, ch ->
                    val c = (llenas - idx).coerceIn(0f, 1f)
                    val destino = if (modo == Karaoke.ARCOIRIS) colorArcoiris(arco, (pos + idx).toFloat() / total * .9f - giro) else lleno
                    b.pushStyle(SpanStyle(color = lerp(base, destino, c), shadow = if (c > .5f) (if (modo == Karaoke.ARCOIRIS && brilloF > .01f) Shadow(destino.copy(alpha = .6f + .3f * brilloF), Offset.Zero, 6f + 18f * brilloF) else brillo) else null))
                    b.append(ch); b.pop()
                }
                if (crece != 1f) b.pop()
            }
        }
        pos += w.texto.length + 1
        if (k < pal.size - 1) {
            b.pushStyle(SpanStyle(color = if (posMs >= f) lleno else base)); b.append(' '); b.pop()
        }
    }
    return b.toAnnotatedString()
}

// ───────────────────────── panel: estilo de la letra ─────────────────────────

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun PanelEstiloLetra(a: Ajustes, vm: AppViewModel) {
    val vibrar = LocalVibrar.current
    var rueda by remember { mutableStateOf<String?>(null) }   // "letra" o "contorno"
    // ── vista previa en vivo con todo lo elegido ──
    VistaPreviaLetra(a)
    Spacer(Modifier.height(14.dp))
    TituloHoja("Cómo avanza el color")
    val tipos = listOf(Karaoke.RELLENO, Karaoke.PALABRA, Karaoke.BRINCO, Karaoke.ARCOIRIS, Karaoke.LINEA)
    tipos.chunked(3).forEach { fila ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            fila.forEach { k -> TarjetaKaraoke(k, nombreKaraoke(k), a, a.estiloKaraoke == k, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(estiloKaraoke = k) } } }
            repeat(3 - fila.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    Text(
        when (a.estiloKaraoke) {
            Karaoke.RELLENO -> "Relleno: el color llena la línea letra por letra, al ritmo de la voz, como en un karaoke profesional."
            Karaoke.PALABRA -> "Palabra: cada palabra se enciende con brillo justo cuando se canta."
            Karaoke.BRINCO -> "Brinco: la palabra que se canta da un saltito y se llena de color. Puro ambiente."
            Karaoke.ARCOIRIS -> "Arcoíris: el color avanza con los colores del neón de tu ambiente, y se mueven."
            Karaoke.LINEA -> "Línea: toda la línea se ilumina de una vez."
        },
        fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave,
    )
    Spacer(Modifier.height(14.dp))
    TituloHoja("Tipografía")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FuenteLetra.entries.forEach { f ->
            val elegido = a.fuenteLetra == f
            val forma = RoundedCornerShape(14.dp)
            Column(
                Modifier.weight(1f).clip(forma).background(if (elegido) Jc.Oro.copy(alpha = .14f) else Jc.Cristal)
                    .border(if (elegido) 1.5.dp else 1.dp, if (elegido) BordeOro else Brush.linearGradient(listOf(Jc.BordeCristal, Jc.BordeCristal)), forma)
                    .clickable { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(fuenteLetra = f) } }.padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Aa", fontFamily = familiaDe(f), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = if (elegido) Jc.OroClaro else Jc.Texto)
                Text(nombreFuente(f), fontSize = 11.sp, color = Jc.TextoSuave, maxLines = 1)
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    TituloHoja("Grosor de la letra: " + when { a.grosorLetra <= 450 -> "normal"; a.grosorLetra <= 550 -> "media"; a.grosorLetra <= 650 -> "seminegrita"; a.grosorLetra <= 750 -> "negrita"; else -> "extra gruesa" })
    DeslizadorOro(a.grosorLetra.toFloat(), 400f..800f, pasos = 4) { v -> vm.cambiarAjustes { it.copy(grosorLetra = v.roundToInt()) } }
    Spacer(Modifier.height(10.dp))
    TituloHoja("Color de la línea que se canta")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val opciones = listOf(0L, 0xFFFFFFFF) + ColoresPremium.take(8)
        opciones.forEach { c ->
            val elegido = a.colorLetra == c
            val col = if (c == 0L) Jc.OroClaro else Color(c)
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(col)
                    .border(if (elegido) 3.dp else 1.dp, if (elegido) Color.White else Color.White.copy(alpha = .25f), CircleShape)
                    .clickable { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(colorLetra = c) } },
                contentAlignment = Alignment.Center,
            ) { if (c == 0L) Text("A", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Jc.sobre(col)) }
        }
        // rueda de color: cualquier color que quieras
        val propio = a.colorLetra != 0L && a.colorLetra != 0xFFFFFFFF && a.colorLetra !in ColoresPremium.take(8)
        Box(
            Modifier.size(36.dp).clip(CircleShape)
                .background(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                .border(if (propio) 3.dp else 1.dp, if (propio) Color.White else Color.White.copy(alpha = .25f), CircleShape)
                .clickable { rueda = "letra" },
            contentAlignment = Alignment.Center,
        ) { if (propio) Box(Modifier.size(18.dp).clip(CircleShape).background(Color(a.colorLetra)).border(1.5.dp, Color.White, CircleShape)) }
    }
    Text("«A» = el color de tu ambiente. El círculo de colores abre la rueda para elegir cualquiera.", fontSize = 11.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp))
    Spacer(Modifier.height(10.dp))
    TituloHoja("Intensidad del color: ${(a.intensidadColor * 100).roundToInt()} %")
    DeslizadorOro(a.intensidadColor, .2f..1f, pasos = 16) { v -> vm.cambiarAjustes { it.copy(intensidadColor = v) } }
    TituloHoja("Brillo de lo que ya se cantó: ${(a.brilloLetra * 100).roundToInt()} %")
    DeslizadorOro(a.brilloLetra, 0f..1f, pasos = 20) { v -> vm.cambiarAjustes { it.copy(brilloLetra = v) } }
    TituloHoja("Sombra de las letras: ${(a.sombraLetra * 100).roundToInt()} %")
    DeslizadorOro(a.sombraLetra, 0f..1f, pasos = 20) { v -> vm.cambiarAjustes { it.copy(sombraLetra = v) } }
    TituloHoja(if (a.contornoLetra < .01f) "Contorno: sin contorno" else "Contorno: ${(a.contornoLetra * 100).roundToInt()} %")
    DeslizadorOro(a.contornoLetra, 0f..1f, pasos = 20) { v -> vm.cambiarAjustes { it.copy(contornoLetra = v) } }
    if (a.contornoLetra >= .01f) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Color del contorno", fontSize = 13.sp, color = Jc.TextoSuave, modifier = Modifier.weight(1f))
        listOf(0xFF000000, 0xFFFFFFFF, 0xFF1E1233, Jc.paleta.acento).forEach { c ->
            val elegido = a.colorContorno == c
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(Color(c))
                    .border(if (elegido) 3.dp else 1.dp, if (elegido) Jc.Oro else Color.White.copy(alpha = .3f), CircleShape)
                    .clickable { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(colorContorno = c) } },
            )
        }
        Box(
            Modifier.size(32.dp).clip(CircleShape)
                .background(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                .border(1.dp, Color.White.copy(alpha = .3f), CircleShape).clickable { rueda = "contorno" },
        )
    }
    Spacer(Modifier.height(10.dp))
    TituloHoja("Las demás líneas: ${(a.opacidadOtras * 100).roundToInt()} % visibles")
    DeslizadorOro(a.opacidadOtras, .2f..1f, pasos = 16) { v -> vm.cambiarAjustes { it.copy(opacidadOtras = v) } }
    Spacer(Modifier.height(6.dp))
    TituloHoja("Acomodo")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChipElegir("Al centro", !a.alinearIzquierda, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(alinearIzquierda = false) } }
        ChipElegir("A la izquierda", a.alinearIzquierda, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(alinearIzquierda = true) } }
    }
    rueda?.let { cual ->
        com.vidayretiroconh.jubimusica.ui.components.DialogoColor(
            if (cual == "letra") "Color de la línea que se canta" else "Color del contorno",
            if (cual == "letra") (if (a.colorLetra == 0L) Jc.paleta.acento else a.colorLetra) else a.colorContorno,
            a.coloresRecientes, { rueda = null },
        ) { c ->
            vm.recordarColor(c)
            vm.cambiarAjustes { if (cual == "letra") it.copy(colorLetra = c) else it.copy(colorContorno = c) }
            rueda = null
        }
    }
}

/** Una línea de ejemplo que se canta en bucle con todo el estilo elegido (fuente, grosor, color, brillo, sombra y contorno). */
@Composable
private fun VistaPreviaLetra(a: Ajustes) {
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { t = (it / 1e9f) % 4.2f } }
    val demo = remember {
        Letra(listOf(
            com.vidayretiroconh.jubimusica.data.LineaLetra(0, "Y ahora que te tengo aquí"),
            com.vidayretiroconh.jubimusica.data.LineaLetra(3400, ""),
        ), true)
    }
    val est = estiloLetraDe(a, null)
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF2A2F3A), Color(0xFF7A8496), Color(0xFF3A3F4A))))
            .padding(vertical = 18.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Así se verá (sobre un video claro)", fontSize = 11.sp, color = Color.White.copy(alpha = .7f))
            Spacer(Modifier.height(6.dp))
            TextoLetra(
                est.cantado(demo, 0, (t * 1000).toLong(), Color.White.copy(alpha = .92f)), est,
                TextStyle(fontFamily = est.fuente, fontSize = 25.sp, lineHeight = 31.sp, fontWeight = est.peso, textAlign = TextAlign.Center, shadow = est.sombraTexto),
            )
        }
    }
}

/** Mini demostración animada de cada forma de avanzar el color. */
@Composable
private fun TarjetaKaraoke(k: Karaoke, titulo: String, a: Ajustes, elegido: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { t = (it / 1e9f) % 3.2f } }
    val demo = remember { Letra(listOf(com.vidayretiroconh.jubimusica.data.LineaLetra(0, "Te quiero"), com.vidayretiroconh.jubimusica.data.LineaLetra(2600, "")), true) }
    val lleno = colorDeLetra(a, Jc.OroClaro)
    val arco = Jc.Neon.ifEmpty { listOf(Color(0xFFFF3FA4), Color(0xFF3FE0FF), Color(0xFFFFE45C)) }
    Column(
        modifier.clip(forma).background(if (elegido) Jc.Oro.copy(alpha = .14f) else Jc.Cristal)
            .border(if (elegido) 1.5.dp else 1.dp, if (elegido) BordeOro else Brush.linearGradient(listOf(Jc.BordeCristal, Jc.BordeCristal)), forma)
            .clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            textoCantado(demo, 0, (t * 1000).toLong(), k, Color.White.copy(alpha = .55f), lleno, a.brilloLetra, arco),
            fontFamily = familiaDe(a.fuenteLetra), fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1,
        )
        Spacer(Modifier.height(4.dp))
        Text(titulo, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (elegido) Jc.OroClaro else Jc.Texto)
    }
}

// ───────────────────────── panel: traducción ─────────────────────────

@Composable
fun PanelTraduccion(a: Ajustes, vm: AppViewModel, idioma: String?, hayTraduccion: Boolean, traduciendo: Boolean, general: Boolean = false) {
    val vibrar = LocalVibrar.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Translate, null, tint = Jc.OroClaro, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        TituloHoja("Traducción de la letra")
    }
    if (general) Text(
        "Las canciones en otro idioma se traducen al español dentro de tu celular (gratis, sin anuncios). La primera vez se baja cada idioma (unos 30 MB).",
        fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave,
    ) else Text(
        when {
            traduciendo -> "Traduciendo…"
            idioma == null -> "Todavía no sé en qué idioma está la letra."
            idioma == "es" -> "Esta letra ya está en español."
            hayTraduccion -> "Del ${Traductor.nombre(idioma).lowercase()} al español, hecha dentro de tu celular."
            else -> "La letra está en ${Traductor.nombre(idioma).lowercase()}. Puedo traducirla dentro de tu celular."
        },
        fontSize = 13.sp, lineHeight = 18.sp, color = Jc.TextoSuave,
    )
    if (traduciendo) CircularProgressIndicator(color = Jc.Oro, strokeWidth = 2.dp, modifier = Modifier.padding(top = 8.dp).size(26.dp))
    if (!general && idioma != null && idioma != "es" && !hayTraduccion && !traduciendo) {
        Spacer(Modifier.height(8.dp))
        BotonBorde("Traducir al español", Icons.Rounded.Translate, Modifier.fillMaxWidth()) { vibrar(Toque.CLIC); vm.traducirLetra() }
        Text("La primera vez baja el idioma (unos 30 MB, gratis y sin anuncios). Después funciona sin internet.", fontSize = 11.sp, lineHeight = 15.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp))
    }
    Spacer(Modifier.height(10.dp))
    Text("Cómo verla", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Traduccion.AMBAS to "Original y abajo traducida", Traduccion.AMBAS_INVERTIDA to "Traducida y abajo original",
            Traduccion.TRADUCIDA to "Solo traducida", Traduccion.ORIGINAL to "Solo original",
        ).forEach { (m, t) ->
            TarjetaTraduccion(m, t, a.modoTraduccion == m, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(modoTraduccion = m) } }
        }
    }
    Spacer(Modifier.height(8.dp))
    FilaInterruptor("Traducir sola", "Si una canción está en otro idioma, la traduce sin que se lo pidas.", a.traducirSolo) { v ->
        vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(traducirSolo = v) }
    }
}

@Composable
private fun TarjetaTraduccion(m: Traduccion, titulo: String, elegido: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    val acento = Jc.OroClaro
    Column(
        modifier.clip(forma).background(if (elegido) Jc.Oro.copy(alpha = .14f) else Jc.Cristal)
            .border(if (elegido) 1.5.dp else 1.dp, if (elegido) BordeOro else Brush.linearGradient(listOf(Jc.BordeCristal, Jc.BordeCristal)), forma)
            .clickable(onClick = onClick).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1.3f).clip(RoundedCornerShape(9.dp)).background(Color(0xFF0E0F14))) {
            val w = size.width; val h = size.height
            fun linea(y: Float, ancho: Float, grueso: Float, c: Color) = drawRoundRect(c, Offset((w - w * ancho) / 2, y), Size(w * ancho, grueso), CornerRadius(grueso / 2))
            val azul = Color(0xFF7FB2FF)
            when (m) {
                Traduccion.AMBAS -> { linea(h * .36f, .7f, h * .09f, acento); linea(h * .56f, .55f, h * .05f, azul.copy(alpha = .8f)) }
                Traduccion.AMBAS_INVERTIDA -> { linea(h * .36f, .7f, h * .09f, azul); linea(h * .56f, .55f, h * .05f, acento.copy(alpha = .7f)) }
                Traduccion.TRADUCIDA -> linea(h * .45f, .7f, h * .09f, azul)
                Traduccion.ORIGINAL -> linea(h * .45f, .7f, h * .09f, acento)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(titulo, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.SemiBold, color = if (elegido) Jc.OroClaro else Jc.Texto, textAlign = TextAlign.Center, maxLines = 3)
    }
}

// ───────────────────────── panel: ¿la letra va desfasada? ─────────────────────────

@Composable
fun PanelDesfase(desfaseMs: Long, vm: AppViewModel) {
    val vibrar = LocalVibrar.current
    var ayuda by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TituloHoja("¿La letra va desfasada?")
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(34.dp).clip(CircleShape).clickable { ayuda = !ayuda }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Info, "Qué es esto", tint = if (ayuda) Jc.OroClaro else Jc.TextoSuave, modifier = Modifier.size(22.dp))
        }
    }
    AnimatedVisibility(ayuda) {
        Text(
            "Si la letra aparece ANTES de que la canten, tócale a «Después». Si aparece TARDE, tócale a «Antes». " +
                "Cada toque chico la mueve una décima de segundo y el grande medio segundo. Se guarda en la canción para siempre.",
            fontSize = 12.sp, lineHeight = 17.sp, color = Jc.Texto,
            modifier = Modifier.fillMaxWidth().cristal(RoundedCornerShape(14.dp)).padding(12.dp),
        )
    }
    Spacer(Modifier.height(6.dp))
    // Medidor: dónde está la letra respecto a la canción (de -3 s a +3 s)
    val f = (desfaseMs / 3000f).coerceIn(-1f, 1f)
    val acento = Jc.Oro
    Canvas(Modifier.fillMaxWidth().height(30.dp)) {
        val w = size.width; val y = size.height / 2
        drawRoundRect(Color(0x26FFFFFF), Offset(0f, y - 3.dp.toPx()), Size(w, 6.dp.toPx()), CornerRadius(3.dp.toPx()))
        for (k in -6..6) {
            val x = w / 2 + k / 6f * w / 2 * .98f
            drawLine(Color.White.copy(alpha = if (k == 0) .7f else .25f), Offset(x, y - (if (k == 0) 11f else 6f) * density), Offset(x, y + (if (k == 0) 11f else 6f) * density), 1.2f * density)
        }
        val x = w / 2 + f * w / 2 * .98f
        drawLine(acento, Offset(w / 2, y), Offset(x, y), 6.dp.toPx())
        drawCircle(Brush.radialGradient(listOf(Color.White, acento)), 9.dp.toPx(), Offset(x, y))
    }
    Row(Modifier.fillMaxWidth()) {
        Text("Antes", fontSize = 11.sp, color = Jc.TextoSuave, modifier = Modifier.weight(1f))
        Text(
            if (abs(desfaseMs) < 50) "En su lugar original" else "%+.1f s".format(desfaseMs / 1000f),
            fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro,
        )
        Text("Después", fontSize = 11.sp, color = Jc.TextoSuave, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
    }
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(-500L to "« 0.5", -100L to "‹ 0.1", 100L to "0.1 ›", 500L to "0.5 »").forEach { (d, t) ->
            ChipElegir(t, false, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.moverLetra(d) }
        }
    }
    if (abs(desfaseMs) >= 50) {
        Spacer(Modifier.height(6.dp))
        ChipElegir("Regresar a su lugar original", false, Modifier.fillMaxWidth()) { vibrar(Toque.CLIC); vm.moverLetra(-desfaseMs) }
    }
}

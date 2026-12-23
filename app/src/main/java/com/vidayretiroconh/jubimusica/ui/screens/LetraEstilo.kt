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
}

fun nombreFuente(f: FuenteLetra) = when (f) {
    FuenteLetra.MODERNA -> "Moderna"; FuenteLetra.SUAVE -> "Suave"; FuenteLetra.CLASICA -> "Clásica"; FuenteLetra.MANUSCRITA -> "A mano"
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
) {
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
}

@Composable
fun estiloLetraDe(a: Ajustes, traduccion: List<String>?): EstiloLetra = EstiloLetra(
    fuente = familiaDe(a.fuenteLetra),
    colorActual = if (a.colorLetra == 0L) Jc.OroClaro else Color(a.colorLetra),
    opacidad = a.opacidadOtras.coerceIn(.2f, 1f),
    karaoke = a.estiloKaraoke,
    resalte = a.resalte,
    fuerza = a.resalteFuerza,
    traduccion = traduccion,
    modo = a.modoTraduccion,
)

/**
 * La línea que se canta, con el color avanzando:
 * RELLENO letra por letra (suave), PALABRA palabra por palabra con brillo, LINEA toda de una vez.
 */
fun textoCantado(letra: Letra, i: Int, posMs: Long, modo: Karaoke, base: Color, lleno: Color): AnnotatedString {
    val texto = letra.lineas.getOrNull(i)?.texto.orEmpty().ifBlank { "♪" }
    if (modo == Karaoke.LINEA || !letra.sincronizada) return AnnotatedString(texto, SpanStyle(color = lleno))
    val (pal, fin) = letra.palabrasDe(i)
    if (pal.isEmpty()) return AnnotatedString(texto, SpanStyle(color = lleno))
    val brillo = Shadow(lleno.copy(alpha = .55f), Offset.Zero, 14f)
    val b = AnnotatedString.Builder()
    pal.forEachIndexed { k, w ->
        val ini = w.ms
        val f = pal.getOrNull(k + 1)?.ms ?: fin
        val prog = ((posMs - ini).toFloat() / (f - ini).coerceAtLeast(1)).coerceIn(0f, 1f)
        when (modo) {
            Karaoke.PALABRA -> {
                val actual = posMs in ini until f
                val col = if (posMs >= ini) lleno else base
                b.pushStyle(SpanStyle(color = col, shadow = if (actual) Shadow(lleno.copy(alpha = .9f), Offset.Zero, 22f) else null))
                b.append(w.texto); b.pop()
            }
            else -> {
                val n = w.texto.length
                val llenas = prog * n
                w.texto.forEachIndexed { idx, ch ->
                    val c = (llenas - idx).coerceIn(0f, 1f)
                    b.pushStyle(SpanStyle(color = lerp(base, lleno, c), shadow = if (c > .5f) brillo else null))
                    b.append(ch); b.pop()
                }
            }
        }
        if (k < pal.size - 1) {
            b.pushStyle(SpanStyle(color = if (posMs >= f) lleno else base)); b.append(' '); b.pop()
        }
    }
    return b.toAnnotatedString()
}

// ───────────────────────── panel: estilo de la letra ─────────────────────────

@Composable
fun PanelEstiloLetra(a: Ajustes, vm: AppViewModel) {
    val vibrar = LocalVibrar.current
    TituloHoja("Cómo avanza el color")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Karaoke.RELLENO to "Relleno", Karaoke.PALABRA to "Palabra", Karaoke.LINEA to "Línea").forEach { (k, t) ->
            TarjetaKaraoke(k, t, a, a.estiloKaraoke == k, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(estiloKaraoke = k) } }
        }
    }
    Text(
        when (a.estiloKaraoke) {
            Karaoke.RELLENO -> "Relleno: el color llena la línea letra por letra, al ritmo de la voz, como en un karaoke profesional."
            Karaoke.PALABRA -> "Palabra: cada palabra se enciende con brillo justo cuando se canta."
            Karaoke.LINEA -> "Línea: toda la línea se ilumina de una vez."
        },
        fontSize = 12.sp, lineHeight = 17.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 6.dp),
    )
    Spacer(Modifier.height(14.dp))
    TituloHoja("Tipografía")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FuenteLetra.entries.forEach { f ->
            val elegido = a.fuenteLetra == f
            val forma = RoundedCornerShape(14.dp)
            Column(
                Modifier.weight(1f).clip(forma).background(if (elegido) Jc.Oro.copy(alpha = .14f) else Jc.Cristal)
                    .border(if (elegido) 1.5.dp else 1.dp, if (elegido) BordeOro else Brush.linearGradient(listOf(Jc.BordeCristal, Jc.BordeCristal)), forma)
                    .clickable { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(fuenteLetra = f) } }.padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Aa", fontFamily = familiaDe(f), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = if (elegido) Jc.OroClaro else Jc.Texto)
                Text(nombreFuente(f), fontSize = 12.sp, color = Jc.TextoSuave)
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    TituloHoja("Color de la línea que se canta")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        val opciones = listOf(0L, 0xFFFFFFFF) + ColoresPremium.take(6)
        opciones.forEach { c ->
            val elegido = a.colorLetra == c
            val col = if (c == 0L) Jc.OroClaro else Color(c)
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(col)
                    .border(if (elegido) 3.dp else 1.dp, if (elegido) Color.White else Color.White.copy(alpha = .25f), CircleShape)
                    .clickable { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(colorLetra = c) } },
                contentAlignment = Alignment.Center,
            ) { if (c == 0L) Text("A", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Jc.sobre(col)) }
        }
    }
    Text("«A» = tu color de acento.", fontSize = 11.sp, color = Jc.TextoSuave, modifier = Modifier.padding(top = 4.dp))
    Spacer(Modifier.height(12.dp))
    TituloHoja("Las demás líneas: ${(a.opacidadOtras * 100).roundToInt()} % visibles")
    DeslizadorOro(a.opacidadOtras, .2f..1f, pasos = 16) { v -> vm.cambiarAjustes { it.copy(opacidadOtras = v) } }
    Spacer(Modifier.height(6.dp))
    TituloHoja("Acomodo")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChipElegir("Al centro", !a.alinearIzquierda, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(alinearIzquierda = false) } }
        ChipElegir("A la izquierda", a.alinearIzquierda, Modifier.weight(1f)) { vibrar(Toque.LIGERO); vm.cambiarAjustes { it.copy(alinearIzquierda = true) } }
    }
}

/** Mini demostración animada de cada forma de avanzar el color. */
@Composable
private fun TarjetaKaraoke(k: Karaoke, titulo: String, a: Ajustes, elegido: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { t = (it / 1e9f) % 3.2f } }
    val demo = remember { Letra(listOf(com.vidayretiroconh.jubimusica.data.LineaLetra(0, "Te quiero"), com.vidayretiroconh.jubimusica.data.LineaLetra(2600, "")), true) }
    val lleno = if (a.colorLetra == 0L) Jc.OroClaro else Color(a.colorLetra)
    Column(
        modifier.clip(forma).background(if (elegido) Jc.Oro.copy(alpha = .14f) else Jc.Cristal)
            .border(if (elegido) 1.5.dp else 1.dp, if (elegido) BordeOro else Brush.linearGradient(listOf(Jc.BordeCristal, Jc.BordeCristal)), forma)
            .clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            textoCantado(demo, 0, (t * 1000).toLong(), k, Color.White.copy(alpha = .55f), lleno),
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

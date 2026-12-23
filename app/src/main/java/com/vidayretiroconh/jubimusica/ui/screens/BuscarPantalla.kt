package com.vidayretiroconh.jubimusica.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.Coincidencia
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.components.Portada
import com.vidayretiroconh.jubimusica.ui.components.Toque
import com.vidayretiroconh.jubimusica.ui.components.cristal
import com.vidayretiroconh.jubimusica.ui.components.tiempo
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.Titulos
import kotlinx.coroutines.delay
import java.text.Normalizer

/**
 * Buscar por título, artista… o por un pedazo de la letra que traes en la cabeza.
 * Si la encuentra en la letra, al tocarla empieza justo en esa parte.
 */
@Composable
fun PantallaBuscar(vm: AppViewModel, inicial: String = "") {
    val vibrar = LocalVibrar.current
    var q by remember { mutableStateOf(inicial) }
    var res by remember { mutableStateOf<List<Coincidencia>?>(null) }
    var buscando by remember { mutableStateOf(false) }
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
    LaunchedEffect(q) {
        if (q.trim().length < 2) { res = null; return@LaunchedEffect }
        delay(250)
        buscando = true
        res = vm.buscar(q)
        buscando = false
    }

    Column(Modifier.fillMaxSize().background(Jc.FondoBrillo).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.regresar() }) { Icon(Icons.Rounded.ArrowBack, "Regresar", tint = Jc.Texto, modifier = Modifier.size(28.dp)) }
            Row(
                Modifier.weight(1f).cristal(RoundedCornerShape(50), activo = true).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = Jc.Oro, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (q.isEmpty()) Text("Canción, artista o un pedazo de la letra", fontSize = 16.sp, color = Jc.TextoSuave, maxLines = 1)
                    BasicTextField(
                        q, { q = it }, singleLine = true,
                        textStyle = TextStyle(fontSize = 17.sp, color = Jc.Texto), cursorBrush = SolidColor(Jc.Oro),
                        modifier = Modifier.fillMaxWidth().focusRequester(foco),
                    )
                }
                if (q.isNotEmpty()) Icon(Icons.Rounded.Close, "Borrar", tint = Jc.TextoSuave, modifier = Modifier.size(20.dp).clickable { q = "" })
            }
        }
        if (buscando) Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Jc.Oro, strokeWidth = 2.dp, modifier = Modifier.size(22.dp)) }
        val lista = res
        when {
            lista == null -> Column(Modifier.padding(24.dp)) {
                Icon(Icons.Rounded.FormatQuote, null, tint = Jc.Oro, modifier = Modifier.size(40.dp))
                Text("¿Traes una canción en la cabeza pero no sabes cómo se llama?", fontFamily = Titulos, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto)
                Spacer(Modifier.height(8.dp))
                Text("Escribe un pedacito de lo que dice. La busco en las letras de todas tus canciones y, si la encuentro, empieza justo en esa parte.", fontSize = 15.sp, lineHeight = 22.sp, color = Jc.TextoSuave)
            }
            lista.isEmpty() -> Text("No encontré nada con «$q».", fontSize = 16.sp, color = Jc.TextoSuave, modifier = Modifier.padding(24.dp))
            else -> LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(lista, key = { it.cancion.id + (it.linea ?: "") }) { r ->
                    Row(
                        Modifier.fillMaxWidth().cristal(RoundedCornerShape(18.dp))
                            .clickable {
                                vibrar(Toque.CLIC)
                                if (r.linea != null) vm.tocarDesde(r.cancion, (r.ms - 400).coerceAtLeast(0)) else vm.tocar(listOf(r.cancion), 0)
                            }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Portada(r.cancion, Modifier.size(54.dp), 12.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.cancion.titulo, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Jc.Texto, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(r.cancion.artista, fontSize = 13.sp, color = Jc.Oro, maxLines = 1)
                            r.linea?.let { l ->
                                Text(resaltar(l, q), fontSize = 13.sp, fontStyle = FontStyle.Italic, color = Jc.Texto.copy(alpha = .8f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (r.linea != null) Text(tiempo(r.ms), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Jc.OroClaro)
                    }
                }
            }
        }
    }
}

private fun sinAcentosBusqueda(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("""\p{M}"""), "")

/** Marca en la línea las palabras que buscaste. */
private fun resaltar(linea: String, q: String) = buildAnnotatedString {
    val base = sinAcentosBusqueda(linea)
    val buscado = sinAcentosBusqueda(q.trim())
    val i = base.indexOf(buscado)
    if (i < 0 || buscado.isEmpty() || base.length != linea.length) { append("«$linea»"); return@buildAnnotatedString }
    append("«"); append(linea.substring(0, i))
    withStyle(SpanStyle(color = Jc.OroClaro, fontWeight = FontWeight.Bold)) { append(linea.substring(i, i + buscado.length)) }
    append(linea.substring(i + buscado.length)); append("»")
}

package com.vidayretiroconh.jubimusica.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.R
import com.vidayretiroconh.jubimusica.ui.theme.Jc

/** Letras gorditas del logo. */
val LetraMarca = FontFamily(Font(R.font.titan_one))

/** Color del contorno de caricatura del logo. */
val ContornoMarca = Color(0xFF1E1233)

/** Texto con contorno grueso, como el logo (se dibuja dos veces: el contorno y el relleno). */
@Composable
fun TextoCaricatura(
    texto: String, tam: TextUnit, relleno: Color, modifier: Modifier = Modifier,
    contorno: Color = ContornoMarca, grosor: Float = 9f, sombra: Boolean = true,
) {
    Box(modifier) {
        if (sombra) Text(texto, Modifier.offset(2.dp, 3.dp), style = TextStyle(fontFamily = LetraMarca, fontSize = tam, color = contorno, drawStyle = Stroke(grosor * 1.4f)))
        Text(texto, style = TextStyle(fontFamily = LetraMarca, fontSize = tam, color = contorno, drawStyle = Stroke(grosor)))
        Text(texto, style = TextStyle(fontFamily = LetraMarca, fontSize = tam, color = relleno))
    }
}

/** Calcomanía dorada «ATM». */
@Composable
fun CalcomaniaATM(tam: TextUnit = 13.sp, modifier: Modifier = Modifier) {
    Box(
        modifier.rotate(-7f)
            .background(Color(0xFFF2C14E), RoundedCornerShape(50))
            .border(2.dp, ContornoMarca, RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 1.dp),
    ) { Text("ATM", style = TextStyle(fontFamily = LetraMarca, fontSize = tam, color = Color(0xFF2A1550))) }
}

/** Logo de la app en el encabezado: Jubi con los cocos + COCOTEANDO ATM. */
@Composable
fun MarcaCocoteando(modifier: Modifier = Modifier, tamLetra: TextUnit = 25.sp) {
    androidx.compose.foundation.layout.Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.jubi_fiesta), "Jubi y los cocos", Modifier.size(64.dp))
        Column(Modifier.padding(start = 6.dp)) {
            TextoCaricatura("COCOTEANDO", tamLetra, Color(0xFFFFD6F0))
            CalcomaniaATM(modifier = Modifier.align(Alignment.End).offset(y = (-4).dp))
        }
    }
}

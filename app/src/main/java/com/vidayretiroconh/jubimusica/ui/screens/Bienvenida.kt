package com.vidayretiroconh.jubimusica.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidayretiroconh.jubimusica.R
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.components.BotonOro
import com.vidayretiroconh.jubimusica.ui.theme.Jc

@Composable
fun JubiFlotando(tamano: Int = 200) {
    val t = rememberInfiniteTransition(label = "jubi")
    val y by t.animateFloat(0f, -14f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "y")
    val r by t.animateFloat(-3f, 3f, infiniteRepeatable(tween(2200), RepeatMode.Reverse), label = "r")
    Image(
        painterResource(R.drawable.jubi_fiesta), contentDescription = "Jubi y los cocos de fiesta",
        modifier = Modifier.size(tamano.dp).graphicsLayer { translationY = y * density; rotationZ = r },
    )
}

@Composable
fun PantallaBienvenida(vm: AppViewModel) {
    var paso by rememberSaveable { mutableIntStateOf(0) }
    var nombre by rememberSaveable { mutableStateOf(vm.ajustes.value.nombre) }
    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.usarCarpeta(uri)
    }
    Column(
        Modifier.fillMaxSize().background(Jc.FondoBrillo).systemBarsPadding()
            .verticalScroll(rememberScrollState()).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(Modifier.height(12.dp))
        JubiFlotando(210)
        Spacer(Modifier.height(10.dp))
        if (paso == 0) {
            Text("¡Hola! Soy Jubi", style = androidx.compose.material3.MaterialTheme.typography.displaySmall, color = Jc.Oro, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Text(
                "Esta es tu rocola personal: tu música guardada en tu celular, con letra para cantar, " +
                    "sin publicidad, sin mensualidades y sin gastar datos.",
                color = Jc.Texto, fontSize = 19.sp, lineHeight = 28.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(26.dp))
            Text("¿Cómo te gusta que te diga?", color = Jc.OroClaro, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = nombre, onValueChange = { nombre = it.take(30) },
                singleLine = true, placeholder = { Text("Por ejemplo: Horacio", fontSize = 20.sp) },
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, color = Jc.Texto),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Jc.Oro, unfocusedBorderColor = Jc.Linea, cursorColor = Jc.Oro),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
            BotonOro("Continuar", Icons.Rounded.ArrowForward, Modifier.fillMaxWidth()) {
                vm.guardarNombre(nombre); paso = 1
            }
        } else {
            Text("¿Dónde guardo tu música?", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = Jc.Oro, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Text(
                "Elige una carpeta de tu celular. Ahí quedarán tus canciones, sus letras y tus carpetas.\n\n" +
                    "Así, aunque borres la app o cambies de celular, eliges la misma carpeta y todo regresa.",
                color = Jc.Texto, fontSize = 18.sp, lineHeight = 27.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Column(
                Modifier.fillMaxWidth().background(Jc.Tarjeta, RoundedCornerShape(18.dp)).padding(18.dp),
            ) {
                Text("Te recomiendo:", color = Jc.OroClaro, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    "1. Entra a la carpeta «Music» (Música).\n" +
                        "2. Toca «Nueva carpeta» y ponle «Cocoteando ATM».\n" +
                        "3. Ábrela y toca «Usar esta carpeta» → «Permitir».",
                    color = Jc.Texto, fontSize = 17.sp, lineHeight = 26.sp,
                )
            }
            Spacer(Modifier.height(24.dp))
            BotonOro("Elegir mi carpeta", Icons.Rounded.FolderOpen, Modifier.fillMaxWidth()) { elegir.launch(null) }
            Spacer(Modifier.height(12.dp))
            Text(
                "Si ya usabas la app (antes Jubi Música), elige la misma carpeta y recupero todo.",
                color = Jc.TextoSuave, fontSize = 15.sp, textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(20.dp))
    }
}

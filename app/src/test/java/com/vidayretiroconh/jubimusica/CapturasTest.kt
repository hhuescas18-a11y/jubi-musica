package com.vidayretiroconh.jubimusica

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.data.Carpeta
import com.vidayretiroconh.jubimusica.data.Escena
import com.vidayretiroconh.jubimusica.data.EstadoLetra
import com.vidayretiroconh.jubimusica.data.Letra
import com.vidayretiroconh.jubimusica.data.LineaLetra
import com.vidayretiroconh.jubimusica.data.Ondas
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.Especial
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.screens.HojaEscenas
import com.vidayretiroconh.jubimusica.ui.screens.PantallaAjustes
import com.vidayretiroconh.jubimusica.ui.screens.PantallaCarpeta
import com.vidayretiroconh.jubimusica.ui.screens.PantallaInicio
import com.vidayretiroconh.jubimusica.ui.screens.PantallaReproductor
import com.vidayretiroconh.jubimusica.ui.theme.Jc
import com.vidayretiroconh.jubimusica.ui.theme.TemaJubi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

private const val DE_PIE = "w411dp-h891dp-port-xxhdpi"
private const val ACOSTADO = "w891dp-h411dp-land-xxhdpi"
private const val LARGO = "w411dp-h2400dp-port-xxhdpi"

/**
 * Fotos automáticas de cada pantalla, para revisarlas antes de entregar una versión.
 * Se ejecutan en GitHub y las imágenes se suben a la rama «capturas-<rama>».
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class CapturasTest {
    @get:Rule val regla = createAndroidComposeRule<ComponentActivity>()

    private val canciones = listOf(
        cancion("1", "Te Metiste", "Ariel Camacho y Los Plebes Del Rancho", 217_000, true, 3_725_000, 14, true),
        cancion("2", "Sonne", "Rammstein", 272_000, true, 2_150_000, 9, false),
        cancion("3", "Ya Supérame", "Grupo Firme", 198_000, false, 1_480_000, 7, true),
        cancion("4", "Te Hubieras Ido Antes", "Julión Álvarez y su Norteño Banda", 231_000, false, 960_000, 5, false),
        cancion("5", "Amor Tumbado", "Natanael Cano", 174_000, false, 305_000, 2, false),
        cancion("6", "Mi Vecinita", "Plan B", 205_000, true, 0, 0, false),
    )
    private val carpetas = listOf(
        Carpeta("a", "Para el camino", 0xFF3D6FE0, "🚗", null, listOf("1", "3", "4"), 0),
        Carpeta("b", "Corridos", 0xFF7A1F2B, "🤠", null, listOf("1", "5"), 1),
        Carpeta("c", "Para cantar", 0xFF9B5DE5, "🎤", null, listOf("2", "3"), 2),
        Carpeta("d", "De noche", 0xFF0E7C86, "🌙", null, listOf("4"), 3),
    )
    private val letra = Letra(
        listOf(
            "No hay un momento que no esté pensando en ti", "Y te metiste como el agua entre mis manos",
            "Para quedarte siempre, siempre junto a mí", "Y te metiste así como no queriendo",
            "Me ilusionaste, me enamoraste y hoy soy solo para ti", "Tú te entregas totalmente",
            "Me demuestras que eres solo para mí", "¿Cómo te digo?", "¿Cómo te pago todas las noches?",
            "Todas las veces que me has hecho tan feliz",
        ).mapIndexed { i, t -> LineaLetra(i * 6000L, t) },
        sincronizada = true,
    )

    private fun cancion(id: String, t: String, ar: String, dur: Long, video: Boolean, ms: Long, veces: Int, fav: Boolean) = Cancion(
        id = id, carpetaNombre = t, carpetaUri = "", mediaUri = "", nombreArchivo = "original.mp4",
        titulo = t, artista = ar, duracionMs = dur, esVideo = video, estadoLetra = EstadoLetra.SINCRONIZADA,
        vecesEscuchada = veces, msEscuchado = ms, favorita = fav,
    )

    private fun vm(actual: Cancion? = canciones[0]): AppViewModel {
        com.vidayretiroconh.jubimusica.ui.screens.ModoCaptura.activo = true
        val v = AppViewModel(ApplicationProvider.getApplicationContext())
        Thread.sleep(400) // deja terminar la carga inicial (sin carpeta) antes de poner los datos de ejemplo
        regla.waitForIdle()
        v.demo(canciones, carpetas, actual, letra, 26_500, sonando = false)
        v.cambiarAjustes { it.copy(nombre = "Horacio", ondas = Ondas.AURA) }
        return v
    }

    private fun foto(nombre: String, contenido: @Composable () -> Unit) {
        // las ondas se animan sin fin: el reloj avanza a mano para poder tomar la foto
        regla.mainClock.autoAdvance = false
        regla.setContent {
            TemaJubi(1f) {
                CompositionLocalProvider(LocalVibrar provides {}) {
                    Box(Modifier.fillMaxSize().background(Jc.Fondo)) { contenido() }
                }
            }
        }
        regla.mainClock.advanceTimeBy(1600)
        var bmp: Bitmap? = null
        regla.runOnUiThread {
            val vista = regla.activity.window.decorView
            bmp = Bitmap.createBitmap(vista.width, vista.height, Bitmap.Config.ARGB_8888).also { vista.draw(Canvas(it)) }
        }
        val img = bmp ?: return
        val dir = File("build/capturas").apply { mkdirs() }
        FileOutputStream(File(dir, "$nombre.png")).use { img.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun escena(v: AppViewModel, vertical: Escena? = null, horizontal: Escena? = null) =
        v.cambiarAjustes { it.copy(escenaVertical = vertical ?: it.escenaVertical, escenaHorizontal = horizontal ?: it.escenaHorizontal) }

    // ── De pie ──
    @Test @Config(qualifiers = DE_PIE) fun p01_inicio() { val v = vm(); foto("p01_inicio") { PantallaInicio(v, 110) } }
    @Test @Config(qualifiers = DE_PIE) fun p02_las_que_mas_escucho() { val v = vm(); foto("p02_mas_escucho") { PantallaCarpeta(v, Especial.MAS, 0) } }
    @Test @Config(qualifiers = DE_PIE) fun p03_carpeta() { val v = vm(); foto("p03_carpeta") { PantallaCarpeta(v, "a", 0) } }
    @Test @Config(qualifiers = DE_PIE) fun p10_video_y_letra() { val v = vm(); escena(v, vertical = Escena.VIDEO_LETRA); foto("p10_video_y_letra") { PantallaReproductor(v) } }
    @Test @Config(qualifiers = DE_PIE) fun p11_subtitulo() { val v = vm(); escena(v, vertical = Escena.SUBTITULO); foto("p11_subtitulo") { PantallaReproductor(v) } }
    @Test @Config(qualifiers = DE_PIE) fun p12_solo_letra() { val v = vm(); escena(v, vertical = Escena.SOLO_LETRA); foto("p12_solo_letra") { PantallaReproductor(v) } }
    @Test @Config(qualifiers = DE_PIE) fun p13_solo_video() { val v = vm(); escena(v, vertical = Escena.SOLO_VIDEO); foto("p13_solo_video") { PantallaReproductor(v) } }
    @Test @Config(qualifiers = DE_PIE) fun p14_cancion_sin_video() { val v = vm(canciones[2]); escena(v, vertical = Escena.SOLO_VIDEO); foto("p14_portada") { PantallaReproductor(v) } }
    @Test @Config(qualifiers = DE_PIE) fun p15_video_y_letra_60() {
        val v = vm(); escena(v, vertical = Escena.VIDEO_LETRA); v.cambiarAjustes { it.copy(videoVertical = .6f) }
        foto("p15_video_y_letra_60") { PantallaReproductor(v) }
    }
    @Test @Config(qualifiers = DE_PIE) fun p16_video_chico() {
        val v = vm(); escena(v, vertical = Escena.VIDEO_LETRA); v.cambiarAjustes { it.copy(videoVertical = .2f) }
        foto("p16_video_chico") { PantallaReproductor(v) }
    }
    @Test @Config(qualifiers = DE_PIE) fun p20_hoja_vista() { val v = vm(); foto("p20_hoja_vista") { HojaEscenas(v.ajustes.value, false, true, v) } }
    @Test @Config(qualifiers = LARGO) fun p30_ajustes_completo() { val v = vm(); foto("p30_ajustes") { PantallaAjustes(v) } }

    // ── Acostado ──
    @Test @Config(qualifiers = ACOSTADO) fun h10_dividida_60() { val v = vm(); escena(v, horizontal = Escena.VIDEO_LETRA); foto("h10_dividida_60") { PantallaReproductor(v) } }
    @Test @Config(qualifiers = ACOSTADO) fun h11_dividida_70_izquierda() {
        val v = vm(); escena(v, horizontal = Escena.VIDEO_LETRA); v.cambiarAjustes { it.copy(videoHorizontal = .7f, letraIzquierda = true) }
        foto("h11_dividida_70_izq") { PantallaReproductor(v) }
    }
    @Test @Config(qualifiers = ACOSTADO) fun h12_subtitulo() { val v = vm(); escena(v, horizontal = Escena.SUBTITULO); foto("h12_subtitulo") { PantallaReproductor(v) } }
    @Test @Config(qualifiers = ACOSTADO) fun h13_solo_letra() { val v = vm(); escena(v, horizontal = Escena.SOLO_LETRA); foto("h13_solo_letra") { PantallaReproductor(v) } }
    @Test @Config(qualifiers = ACOSTADO) fun h14_hoja_vista() { val v = vm(); escena(v, horizontal = Escena.VIDEO_LETRA); foto("h14_hoja_vista") { HojaEscenas(v.ajustes.value, true, true, v) } }
}

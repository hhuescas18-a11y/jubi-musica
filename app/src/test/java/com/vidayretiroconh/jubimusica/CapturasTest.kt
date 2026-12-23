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
import com.vidayretiroconh.jubimusica.data.Efecto
import com.vidayretiroconh.jubimusica.data.Resalte
import com.vidayretiroconh.jubimusica.ui.components.FondoMusical
import com.vidayretiroconh.jubimusica.ui.screens.PanelVelocidad
import com.vidayretiroconh.jubimusica.ui.screens.PantallaPortada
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

    private val sonne = Letra(
        listOf(
            "Alle warten auf das Licht", "Fürchtet euch, fürchtet euch nicht", "Die Sonne scheint mir aus den Augen",
            "Sie wird heut Nacht nicht untergehen", "Und die Welt zählt laut bis zehn", "Eins, hier kommt die Sonne",
            "Zwei, hier kommt die Sonne", "Drei, sie ist der hellste Stern von allen",
        ).mapIndexed { i, t -> LineaLetra(i * 5000L, t) },
        sincronizada = true,
    )
    private val sonneEs = listOf(
        "Todos esperan la luz", "No tengan miedo, no tengan miedo", "El sol me brilla en los ojos",
        "Hoy en la noche no se pondrá", "Y el mundo cuenta en voz alta hasta diez", "Uno, aquí viene el sol",
        "Dos, aquí viene el sol", "Tres, es la estrella más brillante de todas",
    )

    private fun cancion(id: String, t: String, ar: String, dur: Long, video: Boolean, ms: Long, veces: Int, fav: Boolean) = Cancion(
        id = id, carpetaNombre = t, carpetaUri = "", mediaUri = "", nombreArchivo = "original.mp4",
        titulo = t, artista = ar, duracionMs = dur, esVideo = video, estadoLetra = EstadoLetra.SINCRONIZADA,
        vecesEscuchada = veces, msEscuchado = ms, favorita = fav,
    )

    private fun vm(actual: Cancion? = canciones[0], l: Letra = letra, trad: List<String>? = null, pos: Long = 26_500): AppViewModel {
        com.vidayretiroconh.jubimusica.ui.screens.ModoCaptura.activo = true
        val v = AppViewModel(ApplicationProvider.getApplicationContext())
        Thread.sleep(400) // deja terminar la carga inicial (sin carpeta) antes de poner los datos de ejemplo
        regla.waitForIdle()
        v.demo(canciones, carpetas, actual, l, pos, sonando = false, traduccion = trad, idioma = if (trad != null) "de" else null)
        v.cambiarAjustes { it.copy(nombre = "Horacio", efecto = Efecto.AGUA, resalte = Resalte.SOMBRA) }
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
        // un respiro para que terminen de cargar las imágenes
        repeat(3) { Thread.sleep(150); regla.mainClock.advanceTimeBy(100) }
        var bmp: Bitmap? = null
        regla.runOnUiThread {
            val vista = regla.activity.window.decorView
            bmp = Bitmap.createBitmap(vista.width, vista.height, Bitmap.Config.ARGB_8888).also {
                val lienzo = Canvas(it)
                // permite dibujar los efectos de la tarjeta gráfica (RuntimeShader) en el simulador
                runCatching { lienzo.javaClass.getMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).invoke(lienzo, true) }
                vista.draw(lienzo)
            }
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

    // ── v3: tamaños de video, letra compacta, efectos, velocidad y portadas ──
    @Test @Config(qualifiers = DE_PIE) fun p17_solo_video_100() {
        val v = vm(); escena(v, vertical = Escena.SOLO_VIDEO); v.cambiarAjustes { it.copy(videoSoloV = 1f) }
        foto("p17_solo_video_100") { PantallaReproductor(v) }
    }
    @Test @Config(qualifiers = DE_PIE) fun p18_video_letra_90() {
        val v = vm(); escena(v, vertical = Escena.VIDEO_LETRA); v.cambiarAjustes { it.copy(videoVertical = .9f) }
        foto("p18_video_letra_90") { PantallaReproductor(v) }
    }
    @Test @Config(qualifiers = DE_PIE) fun p19_video_letra_75_capsula() {
        val v = vm(); escena(v, vertical = Escena.VIDEO_LETRA); v.cambiarAjustes { it.copy(videoVertical = .75f, resalte = Resalte.CAPSULA) }
        foto("p19_video_letra_75_capsula") { PantallaReproductor(v) }
    }
    @Test @Config(qualifiers = DE_PIE) fun p21_solo_letra_resplandor() {
        val v = vm(); escena(v, vertical = Escena.SOLO_LETRA); v.cambiarAjustes { it.copy(resalte = Resalte.RESPLANDOR, efecto = Efecto.AURORA) }
        foto("p21_solo_letra_resplandor") { PantallaReproductor(v) }
    }
    @Test @Config(qualifiers = DE_PIE) fun p22_portada_con_halo() {
        val v = vm(canciones[2]); escena(v, vertical = Escena.SOLO_VIDEO); v.cambiarAjustes { it.copy(efecto = Efecto.HALO) }
        foto("p22_portada_con_halo") { PantallaReproductor(v) }
    }
    @Test @Config(qualifiers = DE_PIE) fun p23_velocidad() { val v = vm(); foto("p23_velocidad") { PanelVelocidad(1.5f, true, v) } }
    @Test @Config(qualifiers = DE_PIE) fun p24_editor_portada() {
        val v = vm(); foto("p24_editor_portada") { PantallaPortada(v, "a", "android.resource://com.vidayretiroconh.jubimusica/drawable/jubi_audifonos", false) }
    }
    @Test @Config(qualifiers = LARGO) fun p25_hoja_vista_completa() { val v = vm(); foto("p25_hoja_vista_completa") { HojaEscenas(v.ajustes.value, false, true, v) } }

    private fun efecto(nombre: String, e: Efecto) = foto(nombre) {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
            FondoMusical(e, true, Modifier.fillMaxSize(), intensidad = .85f, demo = true)
        }
    }
    @Test @Config(qualifiers = DE_PIE) fun e01_agua() { vm(); efecto("e01_agua", Efecto.AGUA) }
    @Test @Config(qualifiers = DE_PIE) fun e02_aurora() { vm(); efecto("e02_aurora", Efecto.AURORA) }
    @Test @Config(qualifiers = DE_PIE) fun e03_seda() { vm(); efecto("e03_seda", Efecto.SEDA) }
    @Test @Config(qualifiers = DE_PIE) fun e04_halo() { vm(); efecto("e04_halo", Efecto.HALO) }
    @Test @Config(qualifiers = DE_PIE) fun e05_estrellas() { vm(); efecto("e05_estrellas", Efecto.ESTRELLAS) }
    @Test @Config(qualifiers = DE_PIE) fun e06_lava() { vm(); efecto("e06_lava", Efecto.LAVA) }
    @Test @Config(qualifiers = DE_PIE) fun e07_cristal() { vm(); efecto("e07_cristal", Efecto.CRISTAL) }
    @Test @Config(qualifiers = DE_PIE) fun e08_eclipse() { vm(); efecto("e08_eclipse", Efecto.ECLIPSE) }
    @Test @Config(qualifiers = DE_PIE) fun e09_nebulosa() { vm(); efecto("e09_nebulosa", Efecto.BRUMA) }

    // ── v4: letra de lujo ──
    @Test @Config(qualifiers = DE_PIE) fun p26_relleno_karaoke() {
        val v = vm(); escena(v, vertical = Escena.SOLO_LETRA); v.cambiarAjustes { it.copy(efecto = Efecto.BRUMA) }
        foto("p26_relleno_karaoke") { PantallaReproductor(v) }
    }
    @Test @Config(qualifiers = DE_PIE) fun p27_traduccion_ambas() {
        val v = vm(canciones[1], sonne, sonneEs, 27_800); escena(v, vertical = Escena.VIDEO_LETRA); v.cambiarAjustes { it.copy(videoVertical = .4f) }
        foto("p27_traduccion_ambas") { PantallaReproductor(v) }
    }
    @Test @Config(qualifiers = DE_PIE) fun p28_palabra_clasica_izq() {
        val v = vm(); escena(v, vertical = Escena.SOLO_LETRA)
        v.cambiarAjustes { it.copy(estiloKaraoke = com.vidayretiroconh.jubimusica.data.Karaoke.PALABRA, fuenteLetra = com.vidayretiroconh.jubimusica.data.FuenteLetra.CLASICA, alinearIzquierda = true, colorLetra = 0xFFFFFFFF, efecto = Efecto.HALO) }
        foto("p28_palabra_clasica_izq") { PantallaReproductor(v) }
    }
    @Test @Config(qualifiers = LARGO) fun p29_hoja_letra() {
        val v = vm(canciones[1], sonne, sonneEs, 27_800)
        foto("p29_hoja_letra") { com.vidayretiroconh.jubimusica.ui.screens.HojaLetra(v.ajustes.value, v, canciones[1], sonne, "de", true, false) }
    }
    @Test @Config(qualifiers = DE_PIE) fun p31_toca_al_ritmo() { val v = vm(); foto("p31_toca_al_ritmo") { com.vidayretiroconh.jubimusica.ui.screens.PantallaSincronizar(v, "1") } }

    // ── v5: sonido ──
    @Test @Config(qualifiers = LARGO) fun p32_sonido() {
        val v = vm(); v.cambiarAjustes { it.copy(eqBandas = com.vidayretiroconh.jubimusica.data.Presets.lista[1].second, refuerzoGraves = .4f, transicionSeg = 6) }
        foto("p32_sonido") { com.vidayretiroconh.jubimusica.ui.screens.HojaSonido(v.ajustes.value, v) }
    }
    @Test @Config(qualifiers = LARGO) fun p33_temporizador() {
        val v = vm(); v.dormirPor(23 * 60_000L)
        foto("p33_temporizador") { com.vidayretiroconh.jubimusica.ui.screens.HojaTemporizador(v.ajustes.value, v) }
    }

    // ── v6: tu mundo ──
    private fun estadisticas(): org.json.JSONObject {
        val dias = org.json.JSONObject()
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val rnd = java.util.Random(3)
        for (k in 0 until 80) {
            if (k % 9 == 4) continue
            val c = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -k) }
            val o = org.json.JSONObject()
            canciones.forEachIndexed { i, cc -> if (rnd.nextInt(3) > 0) o.put(cc.id, (60_000L * (8 - i) * (1 + rnd.nextInt(4)))) }
            dias.put(fmt.format(c.time), o)
        }
        val horas = org.json.JSONObject(); for (h in 0 until 24) horas.put(h.toString(), (if (h in 19..23) 9 else 2) * 600_000L + h * 10_000L)
        val semana = org.json.JSONObject(); for (d in 1..7) semana.put(d.toString(), d * 1_000_000L + (if (d == 6) 9_000_000L else 0))
        return org.json.JSONObject().put("dias", dias).put("horas", horas).put("semana", semana)
    }
    @Test @Config(qualifiers = LARGO) fun p34_resumen() {
        val v = vm(); v.demoEstadisticas(estadisticas())
        foto("p34_resumen") { com.vidayretiroconh.jubimusica.ui.screens.PantallaResumen(v) }
    }
    @Test @Config(qualifiers = DE_PIE) fun p35_buscar() { val v = vm(); foto("p35_buscar") { com.vidayretiroconh.jubimusica.ui.screens.PantallaBuscar(v, "enamoraste") } }
    @Test @Config(qualifiers = DE_PIE) fun p36_cola() { val v = vm(); foto("p36_cola") { com.vidayretiroconh.jubimusica.ui.screens.HojaCola(v) } }
    @Test @Config(qualifiers = LARGO) fun p37_inicio_completo() { val v = vm(); foto("p37_inicio_completo") { PantallaInicio(v, 110) } }

    // ── v7: karaoke con IA ──
    @Test @Config(qualifiers = LARGO) fun p38_karaoke_mezclador() {
        val v = vm(); v.alternarKaraoke(true); v.cambiarAjustes { it.copy(karaokeVoz = .2f, karaokeMusica = 1f) }
        foto("p38_karaoke_mezclador") { com.vidayretiroconh.jubimusica.ui.screens.HojaKaraoke(v, canciones[0], v.ajustes.value) }
    }
    @Test @Config(qualifiers = DE_PIE) fun p41_reproductor_karaoke() { val v = vm(); v.alternarKaraoke(true); escena(v, vertical = Escena.VIDEO_LETRA); foto("p41_reproductor_karaoke") { PantallaReproductor(v) } }
    @Test @Config(qualifiers = LARGO) fun p39_karaoke_preparar() {
        val v = vm(canciones[1])
        foto("p39_karaoke_preparar") { com.vidayretiroconh.jubimusica.ui.screens.HojaKaraoke(v, canciones[1], v.ajustes.value) }
    }
    @Test @Config(qualifiers = LARGO) fun p40_karaoke_preparando() {
        val v = vm(canciones[1]); v.demoKaraoke(com.vidayretiroconh.jubimusica.ui.EstadoKaraoke("2", "Separando la voz de la música", .64f, 3))
        foto("p40_karaoke_preparando") { com.vidayretiroconh.jubimusica.ui.screens.HojaKaraoke(v, canciones[1], v.ajustes.value) }
    }

    // ── Acostado ──
    @Test @Config(qualifiers = ACOSTADO) fun h10_dividida_60() { val v = vm(); escena(v, horizontal = Escena.VIDEO_LETRA); foto("h10_dividida_60") { PantallaReproductor(v) } }
    @Test @Config(qualifiers = ACOSTADO) fun h11_dividida_70_izquierda() {
        val v = vm(); escena(v, horizontal = Escena.VIDEO_LETRA); v.cambiarAjustes { it.copy(videoHorizontal = .7f, letraIzquierda = true) }
        foto("h11_dividida_70_izq") { PantallaReproductor(v) }
    }
    @Test @Config(qualifiers = ACOSTADO) fun h12_subtitulo() { val v = vm(); escena(v, horizontal = Escena.SUBTITULO); foto("h12_subtitulo") { PantallaReproductor(v) } }
    @Test @Config(qualifiers = ACOSTADO) fun h13_solo_letra() { val v = vm(); escena(v, horizontal = Escena.SOLO_LETRA); foto("h13_solo_letra") { PantallaReproductor(v) } }
    @Test @Config(qualifiers = ACOSTADO) fun h15_solo_video_100() {
        val v = vm(); escena(v, horizontal = Escena.SOLO_VIDEO); v.cambiarAjustes { it.copy(videoSoloH = 1f) }
        foto("h15_solo_video_100") { PantallaReproductor(v) }
    }
    @Test @Config(qualifiers = ACOSTADO) fun h16_subtitulo_luz() {
        val v = vm(); escena(v, horizontal = Escena.SUBTITULO); v.cambiarAjustes { it.copy(luzIntensidad = 1f) }
        foto("h16_subtitulo_luz") { PantallaReproductor(v) }
    }
    @Test @Config(qualifiers = ACOSTADO) fun h17_subtitulo_traducido() {
        val v = vm(canciones[1], sonne, sonneEs, 27_800); escena(v, horizontal = Escena.SUBTITULO)
        v.cambiarAjustes { it.copy(resalte = Resalte.CAPSULA) }
        foto("h17_subtitulo_traducido") { PantallaReproductor(v) }
    }
    @Test @Config(qualifiers = ACOSTADO) fun h14_hoja_vista() { val v = vm(); escena(v, horizontal = Escena.VIDEO_LETRA); foto("h14_hoja_vista") { HojaEscenas(v.ajustes.value, true, true, v) } }
}

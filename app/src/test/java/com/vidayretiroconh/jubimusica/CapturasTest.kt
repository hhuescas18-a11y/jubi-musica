package com.vidayretiroconh.jubimusica

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Repeat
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

    private val canciones = Demo.canciones
    private val carpetas = Demo.carpetas
    private val letra = Demo.letra
    private val sonne = Demo.sonne
    private val sonneEs = Demo.sonneEs

    private fun vm(actual: Cancion? = canciones[0], l: Letra = letra, trad: List<String>? = null, pos: Long = 26_500): AppViewModel {
        com.vidayretiroconh.jubimusica.ui.screens.ModoCaptura.activo = true
        val v = AppViewModel(ApplicationProvider.getApplicationContext())
        Thread.sleep(400) // deja terminar la carga inicial (sin carpeta) antes de poner los datos de ejemplo
        regla.waitForIdle()
        v.demo(canciones, carpetas, actual, l, pos, sonando = false, traduccion = trad, idioma = if (trad != null) "de" else null)
        v.cambiarAjustes { it.copy(nombre = "Ana", efecto = Efecto.AGUA, resalte = Resalte.SOMBRA) }
        amb(v, "dorado_jubi")
        return v
    }

    /** Pone un ambiente (como lo haría la app a esa hora). */
    private fun amb(v: AppViewModel, id: String) {
        Jc.vistaPrevia(null)
        Jc.ponerPaleta(com.vidayretiroconh.jubimusica.data.Ambiente.paleta(v.ajustes.value, id))
        Jc.ponerAjustesAmbiente(v.ajustes.value)
    }

    private fun foto(nombre: String, respiros: Int = 3, contenido: @Composable () -> Unit) {
        // las ondas se animan sin fin: el reloj avanza a mano para poder tomar la foto
        regla.mainClock.autoAdvance = false
        regla.setContent {
            TemaJubi(1f) {
                CompositionLocalProvider(LocalVibrar provides {}) {
                    Box(Modifier.fillMaxSize().background(Jc.FondoBrillo)) { contenido() }
                }
            }
        }
        regla.mainClock.advanceTimeBy(1600)
        // un respiro para que terminen de cargar las imágenes
        repeat(respiros) { Thread.sleep(150); regla.mainClock.advanceTimeBy(100) }
        var bmp: Bitmap? = null
        regla.runOnUiThread {
            val vista = regla.activity.window.decorView
            bmp = Bitmap.createBitmap(vista.width, vista.height, Bitmap.Config.ARGB_8888).also {
                val lienzo = Canvas(it)
                // permite dibujar los efectos de la tarjeta gráfica (RuntimeShader) en el simulador
                runCatching { lienzo.javaClass.getMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).invoke(lienzo, true) }
                vista.draw(lienzo)
                // hojas y ventanitas (agregar, borrar, acomodar) viven en otras ventanas: se dibujan encima
                for (o in otrasVentanas()) if (o !== vista && o.width > 0) {
                    val pos = IntArray(2).also { o.getLocationOnScreen(it) }
                    lienzo.save(); lienzo.translate(pos[0].toFloat(), pos[1].toFloat()); runCatching { o.draw(lienzo) }; lienzo.restore()
                }
            }
        }
        val img = bmp ?: return
        val dir = File("build/capturas").apply { mkdirs() }
        FileOutputStream(File(dir, "$nombre.png")).use { img.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Suppress("UNCHECKED_CAST")
    private fun otrasVentanas(): List<android.view.View> = runCatching {
        val c = Class.forName("android.view.WindowManagerGlobal")
        val g = c.getMethod("getInstance").invoke(null)
        val f = c.getDeclaredField("mViews").apply { isAccessible = true }
        (f.get(g) as List<android.view.View>).toList()
    }.getOrDefault(emptyList())

    /** Lo mismo pero con la letra del celular en grande (como la usan muchas personas). */
    @Composable
    private fun LetraGrande(escala: Float, contenido: @Composable () -> Unit) {
        val d = androidx.compose.ui.platform.LocalDensity.current
        CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, escala)) { contenido() }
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
    @Test @Config(qualifiers = DE_PIE) fun e10_concierto() { vm(); efecto("e10_concierto", Efecto.CONCIERTO) }
    @Test @Config(qualifiers = DE_PIE) fun e11_fuego() { vm(); efecto("e11_fuego", Efecto.FUEGO) }
    @Test @Config(qualifiers = DE_PIE) fun e12_onda() { vm(); efecto("e12_onda", Efecto.ONDA) }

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
    @Test @Config(qualifiers = LARGO) fun p30_hoja_letra_ia_avance() {
        val v = vm(); amb(v, "noche_neon")
        v.demoKaraoke(com.vidayretiroconh.jubimusica.ui.EstadoKaraoke(canciones[1].id, "Separando la voz", .37f, 0, android.os.SystemClock.elapsedRealtime() - 70_000))
        foto("p30_hoja_letra_ia_avance") { com.vidayretiroconh.jubimusica.ui.screens.HojaLetra(v.ajustes.value, v, canciones[1], sonne, "de", true, false) }
    }
    @Test @Config(qualifiers = DE_PIE) fun p31_sincronizar_al_instante() {
        val v = vm(); amb(v, "rosa_fiesta")
        v.empezarToque()
        foto("p31_sincronizar_al_instante") { com.vidayretiroconh.jubimusica.ui.screens.PanelToque(v, com.vidayretiroconh.jubimusica.ui.AppViewModel.EstadoToque(true, 3, 640, 120), sonne) }
    }
    @Test @Config(qualifiers = DE_PIE) fun p31_toca_al_ritmo() { val v = vm(); foto("p31_toca_al_ritmo") { com.vidayretiroconh.jubimusica.ui.screens.PantallaSincronizar(v, "1") } }

    // ── v5: sonido ──
    @Test @Config(qualifiers = LARGO) fun p32_sonido() {
        val v = vm(); v.cambiarAjustes { it.copy(eqBandas = com.vidayretiroconh.jubimusica.data.Presets.lista[1].second, refuerzoGraves = .4f, transicionSeg = 6) }
        foto("p32_sonido") { com.vidayretiroconh.jubimusica.ui.screens.HojaSonido(v.ajustes.value, v) }
    }
    // ── v10 ──
    @Test @Config(qualifiers = LARGO) fun v10_portada_alta_calidad() {
        val v = vm(); amb(v, "noche_neon")
        val st = com.vidayretiroconh.jubimusica.ui.AppViewModel.EstadoPortadas("x", opciones = listOf(
            com.vidayretiroconh.jubimusica.data.Portadas.Opcion(canciones[0].titulo, canciones[0].artista, "Éxitos (Edición especial)", "", "a", 3f),
            com.vidayretiroconh.jubimusica.data.Portadas.Opcion(canciones[0].titulo, canciones[0].artista, "En vivo desde el Auditorio", "", "b", 2f),
            com.vidayretiroconh.jubimusica.data.Portadas.Opcion(canciones[0].titulo, canciones[0].artista, "Sencillo", "", "c", 1f),
        ))
        foto("v10_portada_alta_calidad") { com.vidayretiroconh.jubimusica.ui.screens.HojaPortadaHD(canciones[0], st, com.vidayretiroconh.jubimusica.data.Conexion.WIFI, Modifier, {}, {}, {}) }
    }
    @Test @Config(qualifiers = LARGO) fun v10_ecualizador_manual() {
        val v = vm(); v.cambiarAjustes { it.copy(eqManual = listOf(4f, 3f, 1f, 0f, -1f, 0f, 1f, 2f, 3f, 4f), eqBandas = listOf(4f, 3f, 1f, 0f, -1f, 0f, 1f, 2f, 3f, 4f), eqElegido = "Manual") }
        foto("v10_ecualizador_manual") { com.vidayretiroconh.jubimusica.ui.screens.HojaSonido(v.ajustes.value, v) }
    }
    @Test @Config(qualifiers = LARGO) fun v10_ecualizador_preset_bloqueado() {
        val v = vm(); val p = com.vidayretiroconh.jubimusica.data.Presets.lista[1]
        v.cambiarAjustes { it.copy(eqBandas = p.second, eqElegido = p.first, misSonidos = mapOf("Mi troca" to List(10) { i -> (i - 5) / 2f })) }
        foto("v10_ecualizador_preset_bloqueado") { com.vidayretiroconh.jubimusica.ui.screens.HojaSonido(v.ajustes.value, v) }
    }
    @Test @Config(qualifiers = DE_PIE) fun v10_inicio_seguir_escuchando() {
        val v = vm()
        v.demoSeguir(com.vidayretiroconh.jubimusica.playback.Recuerdo.Ultima(canciones[0].id, canciones[0].titulo, canciones[0].artista, null, 83_000, 214_000))
        foto("v10_inicio_seguir_escuchando") { PantallaInicio(v, 110) }
    }
    @Test @Config(qualifiers = LARGO) fun v10_ambiente_mas_horarios() {
        val v = vm(); amb(v, "atardecer")
        v.cambiarAjustes { it.copy(horariosExtra = listOf(13 * 60 to "coco_loco", 23 * 60 + 30 to "troca")) }
        foto("v10_ambiente_mas_horarios") { com.vidayretiroconh.jubimusica.ui.screens.PantallaAmbiente(v) }
    }
    @Test fun v10_ambiente_horarios_extra_cuentas() {
        val a = com.vidayretiroconh.jubimusica.data.Ajustes(horariosExtra = listOf(13 * 60 to "coco_loco"))
        // la tarde (17:00) ahora dura hasta la noche (20:00); el de la 1 p. m. dura hasta las 5 p. m.
        org.junit.Assert.assertEquals(17 * 60, com.vidayretiroconh.jubimusica.data.Ambiente.hastaDe(a, 13 * 60))
        org.junit.Assert.assertEquals(13 * 60, com.vidayretiroconh.jubimusica.data.Ambiente.hastaDe(a, 6 * 60))
        org.junit.Assert.assertEquals("coco_loco", com.vidayretiroconh.jubimusica.data.Ambiente.paletaEn(a, 15 * 60).id)
        org.junit.Assert.assertEquals(a.ambienteNoche, com.vidayretiroconh.jubimusica.data.Ambiente.paletaEn(a, 2 * 60).id)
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
        foto("p34_resumen", respiros = 16) { com.vidayretiroconh.jubimusica.ui.screens.PantallaResumen(v) }
    }
    @Test @Config(qualifiers = DE_PIE) fun p35_buscar() { val v = vm(); foto("p35_buscar") { com.vidayretiroconh.jubimusica.ui.screens.PantallaBuscar(v, "enamoraste") } }
    @Test @Config(qualifiers = DE_PIE) fun p36_cola() { val v = vm(); foto("p36_cola") { com.vidayretiroconh.jubimusica.ui.screens.HojaCola(v) } }
    @Test @Config(qualifiers = LARGO) fun p37_inicio_completo() { val v = vm(); foto("p37_inicio_completo") { PantallaInicio(v, 110) } }

    // ── v11: agregar desde cualquier carpeta, borrar y acomodar carpetas ──
    @Test @Config(qualifiers = DE_PIE) fun q01_agregar_copiar_o_mover() {
        val v = vm(); foto("q01_agregar_copiar_o_mover") { com.vidayretiroconh.jubimusica.ui.screens.HojaAgregarCanciones(v, "d", "De noche", setOf("4"), true, {}, { _, _, _ -> }) }
    }
    @Test @Config(qualifiers = DE_PIE) fun q02_agregar_por_carpeta() {
        val v = vm(); foto("q02_agregar_por_carpeta") { com.vidayretiroconh.jubimusica.ui.screens.HojaAgregarCanciones(v, "d", "De noche", setOf("4"), false, {}, { _, _, _ -> }) }
    }
    @Test @Config(qualifiers = DE_PIE, fontScale = 1.5f) fun q03_agregar_letra_grande() {
        val v = vm(); foto("q03_agregar_letra_grande") { com.vidayretiroconh.jubimusica.ui.screens.HojaAgregarCanciones(v, "d", "De noche", setOf("4"), false, {}, { _, _, _ -> }) }
    }
    @Test @Config(qualifiers = DE_PIE, fontScale = 1.5f) fun q03b_borrar_carpeta_letra_grande() {
        val v = vm(); foto("q03b_borrar_carpeta_letra_grande") { com.vidayretiroconh.jubimusica.ui.screens.DialogoBorrarCarpeta(v, carpetas[1]) {} }
    }
    @Test @Config(qualifiers = DE_PIE) fun q08_carpeta_karaoke() {
        val v = vm(); foto("q08_carpeta_karaoke") { PantallaCarpeta(v, com.vidayretiroconh.jubimusica.ui.Especial.KARAOKE, 0) }
    }
    // ── Fiesta Cocoteando ──
    @Test @Config(qualifiers = LARGO) fun q09_fiesta_antes() {
        val v = vm(); foto("q09_fiesta_antes") { com.vidayretiroconh.jubimusica.ui.screens.PantallaFiesta(v) }
    }
    @Test @Config(qualifiers = LARGO) fun q10_fiesta_en_vivo() {
        val v = vm()
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        org.junit.Assert.assertTrue("la fiesta debe abrir", com.vidayretiroconh.jubimusica.fiesta.Fiesta.abrir(ctx))
        foto("q10_fiesta_en_vivo") { com.vidayretiroconh.jubimusica.ui.screens.PantallaFiesta(v) }
        com.vidayretiroconh.jubimusica.fiesta.Fiesta.terminar(ctx)
    }
    @Test @Config(qualifiers = DE_PIE) fun q11_menu_con_fiesta() {
        val v = vm(); foto("q11_menu_con_fiesta") { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp)) { com.vidayretiroconh.jubimusica.ui.screens.TarjetaFiestaMenu {} } }
    }

    @Test @Config(qualifiers = DE_PIE) fun q04_borrar_carpeta() {
        val v = vm(); foto("q04_borrar_carpeta") { com.vidayretiroconh.jubimusica.ui.screens.DialogoBorrarCarpeta(v, carpetas[0]) {} }
    }
    @Test @Config(qualifiers = DE_PIE) fun q05_lugar_de_la_carpeta() {
        val v = vm(); foto("q05_lugar_de_la_carpeta") { com.vidayretiroconh.jubimusica.ui.screens.DialogoLugarCarpeta(v, "b") {} }
    }
    @Test @Config(qualifiers = DE_PIE) fun q06_inicio_letra_grande() {
        val v = vm(); foto("q06_inicio_letra_grande") { LetraGrande(1.5f) { PantallaInicio(v, 110) } }
    }
    @Test @Config(qualifiers = LARGO) fun q07_sonido_manual_letra_grande() {
        val v = vm(); v.cambiarAjustes { it.copy(eqEncendido = true, eqElegido = com.vidayretiroconh.jubimusica.data.Presets.MANUAL) }
        foto("q07_sonido_manual_letra_grande") { LetraGrande(1.5f) { com.vidayretiroconh.jubimusica.ui.screens.HojaSonido(v.ajustes.value, v) } }
    }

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

    // ── Ambiente vivo ──
    @Test @Config(qualifiers = DE_PIE) fun a01_inicio_rosa_fiesta() { val v = vm(); amb(v, "rosa_fiesta"); foto("a01_inicio_rosa_fiesta") { PantallaInicio(v, 110) } }
    @Test @Config(qualifiers = DE_PIE) fun a02_inicio_atardecer() { val v = vm(); amb(v, "atardecer"); foto("a02_inicio_atardecer") { PantallaInicio(v, 110) } }
    @Test @Config(qualifiers = DE_PIE) fun a03_inicio_noche_neon() { val v = vm(); amb(v, "noche_neon"); foto("a03_inicio_noche_neon") { PantallaInicio(v, 110) } }
    @Test @Config(qualifiers = DE_PIE) fun a04_inicio_troca_negra() { val v = vm(); amb(v, "troca"); foto("a04_inicio_troca_negra") { PantallaInicio(v, 110) } }
    @Test @Config(qualifiers = DE_PIE) fun a05_inicio_algodon() { val v = vm(); amb(v, "algodon"); foto("a05_inicio_algodon") { PantallaInicio(v, 110) } }
    @Test @Config(qualifiers = DE_PIE) fun a06_inicio_mariachi() { val v = vm(); amb(v, "mariachi"); foto("a06_inicio_mariachi") { PantallaInicio(v, 110) } }
    @Test @Config(qualifiers = DE_PIE) fun a07_inicio_coco_loco() { val v = vm(); amb(v, "coco_loco"); foto("a07_inicio_coco_loco") { PantallaInicio(v, 110) } }
    @Test @Config(qualifiers = DE_PIE) fun a08_reproductor_noche() { val v = vm(); amb(v, "noche_neon"); escena(v, vertical = Escena.VIDEO_LETRA); foto("a08_reproductor_noche") { PantallaReproductor(v) } }
    @Test @Config(qualifiers = LARGO) fun a10_ambiente() { val v = vm(); amb(v, "rosa_fiesta"); foto("a10_ambiente") { com.vidayretiroconh.jubimusica.ui.screens.PantallaAmbiente(v) } }
    @Test @Config(qualifiers = LARGO) fun a11_ambiente_sol_neon_varios() {
        val v = vm(); v.cambiarAjustes { it.copy(ambienteModo = com.vidayretiroconh.jubimusica.data.ModoAmbiente.SOL, neonModo = com.vidayretiroconh.jubimusica.data.Neon.VARIOS) }
        amb(v, "antro"); foto("a11_ambiente_sol_neon_varios") { com.vidayretiroconh.jubimusica.ui.screens.PantallaAmbiente(v) }
    }
    @Test @Config(qualifiers = LARGO) fun a12_ambiente_un_tema() {
        val v = vm(); v.cambiarAjustes { it.copy(ambienteModo = com.vidayretiroconh.jubimusica.data.ModoAmbiente.FIJO, neonModo = com.vidayretiroconh.jubimusica.data.Neon.UN_COLOR) }
        amb(v, "coco_loco"); foto("a12_ambiente_un_tema") { com.vidayretiroconh.jubimusica.ui.screens.PantallaAmbiente(v) }
    }
    @Test @Config(qualifiers = DE_PIE) fun a13_ajustes_atardecer() { val v = vm(); amb(v, "atardecer"); foto("a13_ajustes_atardecer") { PantallaAjustes(v) } }
    @Test @Config(qualifiers = LARGO) fun a14_galeria_temas() {
        val v = vm(); amb(v, "noche_neon")
        foto("a14_galeria_temas") {
            androidx.compose.foundation.layout.Column(Modifier.background(Jc.Fondo2)) {
                com.vidayretiroconh.jubimusica.data.Ambiente.presets.chunked(3).forEach { fila ->
                    androidx.compose.foundation.layout.Row {
                        fila.forEach { p -> com.vidayretiroconh.jubimusica.ui.screens.MiniaturaPaleta(p, false, Modifier.weight(1f).padding(6.dp)) {} }
                    }
                }
            }
        }
    }
    /** Los widgets se arman igual que en la pantalla de inicio y se fotografían. */
    /** Los 4 estilos de botones y los 5 de línea del tiempo, uno debajo del otro. */
    @Test @Config(qualifiers = DE_PIE) fun v11_botones_y_barras() { vm(); foto("v11_botones_y_barras") {
        val onda = FloatArray(160) { i -> (.25f + .75f * kotlin.math.abs(kotlin.math.sin(i * .37f))) * (if (i in 45..80 || i in 105..140) 1f else .55f) }
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
            com.vidayretiroconh.jubimusica.data.EstiloBotones.entries.forEach { est ->
                androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    com.vidayretiroconh.jubimusica.ui.components.BotonRedondo(androidx.compose.material.icons.Icons.Rounded.Shuffle, "a", 40.dp, encendido = true, estilo = est) {}
                    com.vidayretiroconh.jubimusica.ui.components.BotonRedondo(androidx.compose.material.icons.Icons.Rounded.SkipPrevious, "b", 52.dp, estilo = est) {}
                    com.vidayretiroconh.jubimusica.ui.components.BotonRedondo(androidx.compose.material.icons.Icons.Rounded.Pause, "c", 70.dp, principal = true, estilo = est, anillo = .42f) {}
                    com.vidayretiroconh.jubimusica.ui.components.BotonRedondo(androidx.compose.material.icons.Icons.Rounded.SkipNext, "d", 52.dp, estilo = est) {}
                    com.vidayretiroconh.jubimusica.ui.components.BotonRedondo(androidx.compose.material.icons.Icons.Rounded.Repeat, "e", 40.dp, estilo = est) {}
                }
            }
            com.vidayretiroconh.jubimusica.data.EstiloBarra.entries.forEach { est ->
                com.vidayretiroconh.jubimusica.ui.components.BarraProgreso(.42f, 271_000, 1f, androidx.compose.ui.Modifier, estilo = est, onda = onda) {}
            }
        }
    } }

    /** Las 15 imágenes para compartir en redes (12 diseños + 3 de estrofa), con una portada inventada. */
    @Test @Config(qualifiers = DE_PIE) fun z01_compartir_todos() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val port = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)
        val lz = Canvas(port)
        val pinta = android.graphics.Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, 600f, 600f, 0xFF0F6F8F.toInt(), 0xFFFF5A8A.toInt(), android.graphics.Shader.TileMode.CLAMP) }
        lz.drawRect(0f, 0f, 600f, 600f, pinta)
        pinta.shader = null; pinta.color = 0xFFFFF1B8.toInt(); lz.drawCircle(420f, 180f, 80f, pinta)
        val onda = FloatArray(160) { i -> (.2f + .8f * kotlin.math.abs(kotlin.math.sin(i * .21f)) * (if (i in 40..70 || i in 100..130) 1f else .55f)) }
        val d = com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Datos(
            titulo = "Mar de Fondo", artista = "Los Del Puerto", linea = "Me llevas como la marea",
            antes = "Te vi llegar de madrugada", despues = "Y no me quiero regresar", posMs = 112_000, durMs = 224_000,
            portada = port, onda = onda, estrofa = listOf("Te vi llegar de madrugada", "Me llevas como la marea", "Y no me quiero regresar", "Contigo hasta que salga el sol"),
            actual = 1, acento = 0xFFDFBE7A.toInt(),
        )
        val dir = File("build/capturas").apply { mkdirs() }
        com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Diseno.entries.forEachIndexed { i, dis ->
            val b = com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.dibujar(ctx, dis, d, com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Edicion(), 540, 960)
            FileOutputStream(File(dir, "z%02d_compartir_%s.png".format(i + 1, dis.name.lowercase()))).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val b = com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.dibujar(ctx, com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Diseno.VINILO, d, com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Edicion(), 540, 675)
        FileOutputStream(File(dir, "z16_compartir_publicacion.png")).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** El repertorio de fondos (en modo Libre) y Libre con todo movido y la marca girada; más los diseños nuevos con una sola línea. */
    /** Carpetas con distintas formas en el inicio (círculo, curvitas, hexágono, flor, corazón…). */
    @Test @Config(qualifiers = DE_PIE) fun z03_inicio_formas() {
        val v = vm(); org(v)
        carpetas.forEachIndexed { i, c -> v.formaCarpeta(c.id, 1 + i % 7) }
        v.formaCarpeta(Especial.ARTISTA + "Ariel Camacho y Los Plebes Del Rancho", 7)
        Thread.sleep(600); regla.waitForIdle()
        foto("z70_inicio_formas") { PantallaInicio(v, 110) }
    }
    @Test @Config(qualifiers = DE_PIE) fun z02_compartir_fondos_y_libre() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val port = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)
        Canvas(port).drawColor(0xFF2E7DA8.toInt())
        val d = com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Datos(titulo = "Mar de Fondo", artista = "Los Del Puerto", linea = "Me llevas como la marea", antes = "", despues = "",
            posMs = 112_000, durMs = 224_000, portada = port, onda = FloatArray(0), estrofa = listOf("Te vi llegar de madrugada", "Me llevas como la marea", "Y no me quiero regresar"),
            actual = 1, acento = 0xFFDFBE7A.toInt())
        val dir = File("build/capturas").apply { mkdirs() }
        com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.fondosExtra.indices.forEach { i ->
            val b = com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.dibujar(ctx, com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Diseno.LIBRE, d, com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Edicion(fondo = com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Fondo.EXTRA, fondoExtra = i), 270, 480)
            FileOutputStream(File(dir, "z5%02d_fondo.png".format(i))).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val movida = com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Edicion(fondo = com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Fondo.EXTRA, fondoExtra = 0, letraX = .45f, letraY = .55f, letraGiro = -8f, letraEsc = 1.2f, tituloY = .78f, tituloGiro = 5f,
            portadaX = .7f, portadaY = .25f, portadaGiro = 12f, marcaX = .5f, marcaY = .2f, marcaGiro = -30f, marcaEsc = 1.4f,
            pegados = listOf(com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Pegado("🔥", .15f, .3f, .14f, -15f), com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Pegado("❤️‍🔥", .85f, .62f, .12f, 20f)), textoPropio = "Mi canción del día 💛", textoY = .9f, textoGiro = -4f)
        val b = com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.dibujar(ctx, com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Diseno.LIBRE, d, movida, 540, 960)
        FileOutputStream(File(dir, "z40_compartir_libre_movido.png")).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // la marca jalada fuera de la zona: debe regresar adentro
        val afuera = com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.dibujar(ctx, com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Diseno.ESCENARIO, d, com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Edicion(marcaX = .5f, marcaY = .97f, marcaGiro = 45f, marcaEsc = 3f), 540, 960)
        FileOutputStream(File(dir, "z41_compartir_marca_en_zona.png")).use { afuera.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val una = com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Datos(titulo = "Mar de Fondo", artista = "Los Del Puerto", linea = "Me llevas como la marea", antes = "", despues = "",
            posMs = 112_000, durMs = 224_000, portada = port, onda = FloatArray(0), estrofa = listOf("Me llevas como la marea"), actual = 0, acento = 0xFFDFBE7A.toInt())
        listOf(com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Diseno.NOTA, com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Diseno.CHAT, com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Diseno.RECIBO, com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Diseno.KARAOKE, com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Diseno.LADRILLO, com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Diseno.PALENQUE).forEachIndexed { i, dis ->
            val bb = com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.dibujar(ctx, dis, una, com.vidayretiroconh.jubimusica.ui.compartir.Tarjetas.Edicion(), 540, 675)
            FileOutputStream(File(dir, "z6%d_una_linea_%s.png".format(i, dis.name.lowercase()))).use { bb.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun fotoWidget(nombre: String, lay: Int, wDp: Int, hDp: Int, id: String) {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val p = com.vidayretiroconh.jubimusica.data.Ambiente.presets.first { it.id == id }
        val rv = com.vidayretiroconh.jubimusica.widget.Widgets.demo(ctx, lay, wDp, hDp, p)
        val d = ctx.resources.displayMetrics.density
        val padre = android.widget.FrameLayout(ctx)
        val v = rv.apply(ctx, padre)
        val w = (wDp * d).toInt(); val h = (hDp * d).toInt()
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val lienzo = Canvas(bmp); lienzo.drawColor(0xFF2B2F38.toInt()); v.draw(lienzo)
        val dir = File("build/capturas").apply { mkdirs() }
        FileOutputStream(File(dir, "$nombre.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    @Test @Config(qualifiers = DE_PIE) fun w01_widget_chico() { fotoWidget("w01_widget_chico_rosa", com.vidayretiroconh.jubimusica.R.layout.widget_chico, 170, 170, "rosa_fiesta") }
    @Test @Config(qualifiers = DE_PIE) fun w02_widget_mediano() { fotoWidget("w02_widget_mediano_atardecer", com.vidayretiroconh.jubimusica.R.layout.widget_mediano, 360, 180, "atardecer") }
    @Test @Config(qualifiers = DE_PIE) fun w03_widget_grande() { fotoWidget("w03_widget_grande_noche", com.vidayretiroconh.jubimusica.R.layout.widget_grande, 360, 380, "noche_neon") }
    @Test @Config(qualifiers = DE_PIE) fun w04_widget_mediano_troca() { fotoWidget("w04_widget_mediano_troca", com.vidayretiroconh.jubimusica.R.layout.widget_mediano, 360, 180, "troca") }

    // ── nuevas pantallas v8 ──
    @Test @Config(qualifiers = LARGO) fun b01_estilo_letra() {
        val v = vm(); amb(v, "noche_neon"); v.cambiarAjustes { it.copy(contornoLetra = .5f, estiloKaraoke = com.vidayretiroconh.jubimusica.data.Karaoke.ARCOIRIS, grosorLetra = 800) }
        foto("b01_estilo_letra") { androidx.compose.foundation.layout.Column(Modifier.padding(16.dp)) { com.vidayretiroconh.jubimusica.ui.screens.PanelEstiloLetra(v.ajustes.value, v) } }
    }
    @Test @Config(qualifiers = DE_PIE) fun b02_letra_contorno() {
        val v = vm(); amb(v, "atardecer"); escena(v, vertical = Escena.VIDEO_LETRA)
        v.cambiarAjustes { it.copy(contornoLetra = .6f, grosorLetra = 900, estiloKaraoke = com.vidayretiroconh.jubimusica.data.Karaoke.BRINCO, colorLetra = 0xFFFFE45C) }
        foto("b02_letra_contorno") { PantallaReproductor(v) }
    }
    @Test @Config(qualifiers = LARGO) fun b03_efectos() { val v = vm(); amb(v, "antro"); v.cambiarAjustes { it.copy(efecto = Efecto.CONCIERTO) }; foto("b03_efectos") { androidx.compose.foundation.layout.Column(Modifier.padding(16.dp)) { com.vidayretiroconh.jubimusica.ui.screens.PanelEfectos(v.ajustes.value, v) } } }
    @Test @Config(qualifiers = DE_PIE) fun b04_concierto() { val v = vm(); amb(v, "antro"); escena(v, vertical = Escena.SOLO_LETRA); v.cambiarAjustes { it.copy(efecto = Efecto.CONCIERTO) }; foto("b04_concierto") { PantallaReproductor(v) } }
    @Test @Config(qualifiers = DE_PIE) fun b05_onda() { val v = vm(); amb(v, "noche_neon"); escena(v, vertical = Escena.SOLO_LETRA); v.cambiarAjustes { it.copy(efecto = Efecto.ONDA) }; foto("b05_onda") { PantallaReproductor(v) } }
    @Test @Config(qualifiers = DE_PIE) fun b06_velas() { val v = vm(); amb(v, "rosa_fiesta"); escena(v, vertical = Escena.SOLO_LETRA); v.cambiarAjustes { it.copy(efecto = Efecto.VELAS) }; foto("b06_velas") { PantallaReproductor(v) } }
    @Test @Config(qualifiers = LARGO) fun b07_sonido_comparar() { val v = vm(); amb(v, "coco_loco"); foto("b07_sonido") { androidx.compose.foundation.layout.Column(Modifier.padding(16.dp)) { com.vidayretiroconh.jubimusica.ui.screens.PanelSonido(v.ajustes.value, v) } } }

    // ── acomodo inteligente ──
    private fun org(v: AppViewModel) {
        val O = com.vidayretiroconh.jubimusica.data.Organizador
        val r = java.util.Random(3)
        v.demoOrganizacion(com.vidayretiroconh.jubimusica.data.Organizador.Memoria(
            analisis = canciones.associate { it.id to com.vidayretiroconh.jubimusica.data.Analisis(90f + r.nextInt(70), r.nextFloat()) },
            generoArtista = mapOf(O.clave("Julión Álvarez") to com.vidayretiroconh.jubimusica.data.Genero.BANDA),
        ))
    }
    @Test @Config(qualifiers = LARGO) fun c01_inicio_acomodo() { val v = vm(); amb(v, "coco_loco"); org(v); foto("c01_inicio_acomodo") { PantallaInicio(v, 110) } }
    @Test @Config(qualifiers = DE_PIE) fun c02_mezcla_pesas() { val v = vm(); amb(v, "troca"); org(v); foto("c02_mezcla_pesas") { PantallaCarpeta(v, Especial.MEZCLA + "PESAS", 0) } }
    @Test @Config(qualifiers = DE_PIE) fun c03_artista() { val v = vm(); amb(v, "mariachi"); org(v); foto("c03_artista") { PantallaCarpeta(v, Especial.ARTISTA + "Ariel Camacho y Los Plebes Del Rancho", 0) } }
    private fun cambiosAMano(v: AppViewModel): String {
        val id = Especial.MEZCLA + "PESAS"
        val sug = v.sugeridasDe(id, v.biblioteca.value)
        val fuera = sug.first().id
        val fija = canciones.first { c -> sug.none { it.id == c.id } }.id
        v.demoOrganizacion(v.organizacion.value.copy(fijas = mapOf(id to listOf(fija)), fuera = mapOf(id to setOf(fuera))))
        return id
    }
    @Test @Config(qualifiers = DE_PIE) fun c05_mezcla_a_mano() { val v = vm(); amb(v, "troca"); org(v); val id = cambiosAMano(v); foto("c05_mezcla_a_mano") { PantallaCarpeta(v, id, 0) } }
    private val gym = com.vidayretiroconh.jubimusica.data.MezclaPropia("gym", "Gimnasio de corridos", "🏋️", 0xFF8C1C1C,
        setOf(com.vidayretiroconh.jubimusica.data.Genero.BANDA, com.vidayretiroconh.jubimusica.data.Genero.CORRIDOS, com.vidayretiroconh.jubimusica.data.Genero.SIERRENO), 60f, 200f, .3f, 1f)
    @Test @Config(qualifiers = LARGO) fun c06_editor_mezcla() {
        val v = vm(); amb(v, "noche_neon"); org(v)
        foto("c06_editor_mezcla") { com.vidayretiroconh.jubimusica.ui.screens.ContenidoEditorMezcla(v, gym, Modifier, {}) {} }
    }
    @Test @Config(qualifiers = LARGO) fun c07_editor_nueva() {
        val v = vm(); amb(v, "rosa_fiesta"); org(v)
        foto("c07_editor_nueva") { com.vidayretiroconh.jubimusica.ui.screens.ContenidoEditorMezcla(v, null, Modifier, {}) {} }
    }
    @Test @Config(qualifiers = DE_PIE) fun c08_mi_mezcla() {
        val v = vm(); amb(v, "mariachi"); org(v); v.demoOrganizacion(v.organizacion.value.copy(propias = listOf(gym)))
        foto("c08_mi_mezcla") { PantallaCarpeta(v, Especial.PROPIA + "gym", 0) }
    }
    @Test @Config(qualifiers = LARGO) fun c09_inicio_mis_mezclas() {
        val v = vm(); amb(v, "atardecer"); org(v); v.demoOrganizacion(v.organizacion.value.copy(propias = listOf(gym)))
        foto("c09_inicio_mis_mezclas") { PantallaInicio(v, 110) }
    }
    @Test fun c10_logica_a_mano() {
        val v = vm(); org(v)
        val id = Especial.MEZCLA + "PESAS"
        val e = v.biblioteca.value
        val sug = v.sugeridasDe(id, e)
        check(sug.isNotEmpty()) { "la mezcla de prueba salió vacía" }
        val fuera = sug.first().id
        val fija = canciones.first { c -> sug.none { it.id == c.id } }.id
        val m = v.organizacion.value.copy(fijas = mapOf(id to listOf(fija)), fuera = mapOf(id to setOf(fuera)), propias = listOf(gym))
        v.demoOrganizacion(m)
        val r = v.cancionesDe(id, e)
        check(r.first().id == fija) { "la agregada a mano no salió primero" }
        check(r.none { it.id == fuera }) { "la quitada a mano volvió a salir" }
        check(r.size == sug.size) { "cuenta mal: ${r.size} vs ${sug.size}" }
        // se guarda y se lee igual
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        com.vidayretiroconh.jubimusica.data.Organizador.guardar(ctx, m)
        val l = com.vidayretiroconh.jubimusica.data.Organizador.leer(ctx)
        check(l.fijas == m.fijas && l.fuera == m.fuera && l.propias == m.propias) { "no se guardó igual: $l" }
        // la mezcla propia solo trae los géneros pedidos
        val mia = v.cancionesDe(Especial.PROPIA + "gym", e)
        check(mia.all { com.vidayretiroconh.jubimusica.data.Organizador.generoDe(it, m) in gym.generos }) { "se coló otro género" }
        println("A MANO: sugeridas=${sug.size} final=${r.size} propia=${mia.size}")
    }
    // ── «Mandar a…» la tele ──
    private val demoAparatos = listOf(
        com.vidayretiroconh.jubimusica.playback.Transmision.Aparato("g:1", "Nest Hub de la cocina", "Google Nest Hub", com.vidayretiroconh.jubimusica.playback.Transmision.Tipo.GOOGLE, true),
        com.vidayretiroconh.jubimusica.playback.Transmision.Aparato("g:2", "Tele de la sala", "Chromecast con Google TV", com.vidayretiroconh.jubimusica.playback.Transmision.Tipo.GOOGLE, true),
        com.vidayretiroconh.jubimusica.playback.Transmision.Aparato("g:3", "Bocina del cuarto", "Google Nest Mini", com.vidayretiroconh.jubimusica.playback.Transmision.Tipo.GOOGLE, false),
        com.vidayretiroconh.jubimusica.playback.Transmision.Aparato("t:4", "[TV] Samsung 7 Series (55)", "Samsung QN55Q70", com.vidayretiroconh.jubimusica.playback.Transmision.Tipo.TELE, true),
    )
    @Test @Config(qualifiers = LARGO) fun t01_mandar_a() {
        val v = vm(); amb(v, "noche_neon")
        com.vidayretiroconh.jubimusica.playback.Transmision.demo(demoAparatos, com.vidayretiroconh.jubimusica.playback.Transmision.Estado(aparato = demoAparatos[1], sonando = true, volumen = .42f, cancionId = canciones[0].id))
        try { foto("t01_mandar_a") { com.vidayretiroconh.jubimusica.ui.screens.ContenidoTransmitir(com.vidayretiroconh.jubimusica.playback.Transmision.aparatos.value, false, com.vidayretiroconh.jubimusica.playback.Transmision.estado.value, Modifier, {}, {}, {}, {}) } }
        finally { com.vidayretiroconh.jubimusica.playback.Transmision.demo(emptyList(), com.vidayretiroconh.jubimusica.playback.Transmision.Estado()) }
    }
    @Test @Config(qualifiers = LARGO) fun t05_revisar_mi_tele() {
        val v = vm(); amb(v, "noche_neon")
        val d = com.vidayretiroconh.jubimusica.playback.Transmision.Diagnostico(listOf(
            com.vidayretiroconh.jubimusica.playback.Transmision.Paso("Wi-Fi", true, "Tu celular está en la red 192.168.1.71 (/24)"),
            com.vidayretiroconh.jubimusica.playback.Transmision.Paso("Búsqueda en el Wi-Fi", true, "Contestaron 6 aparato(s) de tu red. 1 es Roku."),
            com.vidayretiroconh.jubimusica.playback.Transmision.Paso("Puerta de las Roku (8060)", true, "Abierta en: 192.168.1.80"),
            com.vidayretiroconh.jubimusica.playback.Transmision.Paso("40\" HKPRO Roku TV", true, "HKPRO 40\" Roku TV · sistema 14.5.4 · control por apps: enabled"),
            com.vidayretiroconh.jubimusica.playback.Transmision.Paso("Media Assistant", false, "Falta el canal GRATIS «Media Assistant» (Roku cerró su reproductor viejo a otras apps en 2022). Toca «Instalar Media Assistant»: se abre la tienda en la tele y le das «Agregar canal»."),
            com.vidayretiroconh.jubimusica.playback.Transmision.Paso("Ver dónde va la canción", false, "La tele no deja preguntar dónde va la canción (modo limitado). La música sí suena; para controlarla al 100 % pon «Control por aplicaciones móviles» en Activado."),
        ), false, "", listOf(com.vidayretiroconh.jubimusica.playback.Roku.Revision("http://192.168.1.80:8060", 200, "40\" HKPRO Roku TV", "HKPRO", "14.5.4", "limited", false, 403)),
            "Encontré tu Roku, ya acepta a la app, pero le falta el canal gratis «Media Assistant». Toca «Instalar Media Assistant», agrégalo con el control y luego «Probar sonido en la tele».")
        foto("t05_revisar_mi_tele") { com.vidayretiroconh.jubimusica.ui.screens.ContenidoRevisarTele(d, Modifier, {}, {}, {}, {}, {}) }
    }
    @Test @Config(qualifiers = LARGO) fun t02_mandar_buscando() {
        val v = vm(); amb(v, "atardecer")
        com.vidayretiroconh.jubimusica.playback.Transmision.demo(emptyList(), com.vidayretiroconh.jubimusica.playback.Transmision.Estado(), buscando = true)
        try { foto("t02_mandar_buscando") { com.vidayretiroconh.jubimusica.ui.screens.ContenidoTransmitir(emptyList(), true, com.vidayretiroconh.jubimusica.playback.Transmision.Estado(), Modifier, {}, {}, {}, {}) } }
        finally { com.vidayretiroconh.jubimusica.playback.Transmision.demo(emptyList(), com.vidayretiroconh.jubimusica.playback.Transmision.Estado()) }
    }
    @Test @Config(qualifiers = LARGO) fun t03_mandar_no_aparece() {
        val v = vm(); amb(v, "rosa_fiesta")
        foto("t03_mandar_no_aparece") { com.vidayretiroconh.jubimusica.ui.screens.ContenidoTransmitir(emptyList(), false, com.vidayretiroconh.jubimusica.playback.Transmision.Estado(), Modifier, {}, {}, {}, {}) }
    }
    @Test @Config(qualifiers = DE_PIE) fun t04_reproductor_en_la_tele() {
        val v = vm(); amb(v, "noche_neon"); escena(v, vertical = Escena.SOLO_LETRA)
        com.vidayretiroconh.jubimusica.playback.Transmision.demo(demoAparatos, com.vidayretiroconh.jubimusica.playback.Transmision.Estado(aparato = demoAparatos[0], sonando = true, posicionMs = 30_000, duracionMs = 195_000, volumen = .5f, cancionId = canciones[0].id, medidoEn = android.os.SystemClock.elapsedRealtime()))
        try { foto("t04_reproductor_en_la_tele") { PantallaReproductor(v) } }
        finally { com.vidayretiroconh.jubimusica.playback.Transmision.demo(emptyList(), com.vidayretiroconh.jubimusica.playback.Transmision.Estado()) }
    }

    @Test @Config(qualifiers = DE_PIE) fun c04_dialogo_genero() { val v = vm(); amb(v, "noche_neon"); org(v); foto("c04_dialogo_genero") { com.vidayretiroconh.jubimusica.ui.screens.DialogoGenero(canciones[0], null, {}) { _, _ -> } } }

    @Test fun a20_ambiente_horas() {
        // la mañana, la tarde y la noche caen donde deben y la transición mezcla
        val a = com.vidayretiroconh.jubimusica.data.Ajustes()
        val A = com.vidayretiroconh.jubimusica.data.Ambiente
        org.junit.Assert.assertEquals("rosa_fiesta", A.paletaEn(a, 10 * 60).id)
        org.junit.Assert.assertEquals("atardecer", A.paletaEn(a, 18 * 60 + 30).id)
        org.junit.Assert.assertEquals("noche_neon", A.paletaEn(a, 23 * 60).id)
        org.junit.Assert.assertEquals("noche_neon", A.paletaEn(a, 3 * 60).id)
        org.junit.Assert.assertEquals("mezcla", A.paletaEn(a, 17 * 60).id)
        org.junit.Assert.assertEquals("mezcla", A.paletaEn(a, 6 * 60 + 5).id)
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("America/Mexico_City")).apply { set(2026, 11, 24, 12, 0) }
        val (sale, pone) = A.sol(A.ciudad("Guadalajara"), cal)
        // Guadalajara en diciembre: el sol sale como a las 7:20 y se mete como a las 6:10 p. m.
        org.junit.Assert.assertTrue("sale $sale", sale in 7 * 60..7 * 60 + 40)
        org.junit.Assert.assertTrue("pone $pone", pone in 17 * 60 + 50..18 * 60 + 30)
        java.io.File("build/capturas").mkdirs()
        java.io.File("build/capturas/zz-sol.txt").writeText("Guadalajara 24 dic: sale ${A.hora(sale)}, se mete ${A.hora(pone)}\n")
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

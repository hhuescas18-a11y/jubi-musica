package com.vidayretiroconh.jubimusica

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.vidayretiroconh.jubimusica.data.Ajustes
import com.vidayretiroconh.jubimusica.data.Efecto
import com.vidayretiroconh.jubimusica.data.Escena
import com.vidayretiroconh.jubimusica.data.Resalte
import com.vidayretiroconh.jubimusica.ui.AppViewModel
import com.vidayretiroconh.jubimusica.ui.Pantalla
import com.vidayretiroconh.jubimusica.ui.components.LocalVibrar
import com.vidayretiroconh.jubimusica.ui.screens.ModoCaptura
import com.vidayretiroconh.jubimusica.ui.screens.Versiones
import com.vidayretiroconh.jubimusica.ui.theme.TemaJubi
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Recorrido automático: un «robot» abre la app (con canciones de ejemplo) y toca TODO lo que se puede tocar,
 * pantalla por pantalla y menú por menú, hasta cierta profundidad. En cada estado nuevo:
 *  - si algo truena, lo anota (con el camino exacto para repetirlo),
 *  - revisa los textos: si se cortan con «…», si no caben o si se salen de la pantalla,
 *  - toma una foto chiquita para revisarla.
 * El reporte queda en build/capturas/recorrido-<nombre>/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class RecorridoTest {
    @get:Rule val regla = createAndroidComposeRule<ComponentActivity>()

    private data class Nodo(val firma: String, val id: Int, val n: SemanticsNode)

    private lateinit var vm: AppViewModel
    private lateinit var inicial: Ajustes
    private val reinicio = mutableIntStateOf(0)
    private lateinit var dir: File
    private val reporte = StringBuilder()
    private val textos = linkedMapOf<String, String>() // problema → dónde se vio primero
    private val fallas = mutableListOf<String>()
    /** Ventanas con campo de texto que el simulador no logra «dejar quietas»: se prueban en el celular virtual. */
    private val sinReposo = linkedSetOf<String>()
    private var acciones = 0
    private var fotos = 0

    // ───────────── preparar ─────────────
    private fun arrancar(nombre: String, escalaSistema: Float, pantalla: Pantalla, conVideo: Boolean = true, vacia: Boolean = false) {
        dir = File("build/capturas/recorrido-$nombre").apply { deleteRecursively(); mkdirs() }
        ModoCaptura.activo = true
        vm = AppViewModel(ApplicationProvider.getApplicationContext())
        Thread.sleep(400)
        regla.waitForIdle()
        val actual = if (conVideo) Demo.canciones[0] else Demo.canciones[2]
        if (vacia) vm.demo(emptyList(), emptyList(), null, null, 0, sonando = false)
        else vm.demo(Demo.canciones, Demo.carpetas, actual, Demo.letra, 26_500, sonando = false)
        vm.cambiarAjustes {
            it.copy(
                nombre = "Horacio", efecto = Efecto.AGUA, resalte = Resalte.SOMBRA, bienvenidaHecha = true,
                ultimaVersionVista = Versiones.actual.numero, escenaVertical = Escena.VIDEO_LETRA,
            )
        }
        inicial = vm.ajustes.value
        regla.mainClock.autoAdvance = false
        regla.setContent {
            val a by vm.ajustes.collectAsState()
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, escalaSistema)) {
                TemaJubi(a.escalaLetra) {
                    CompositionLocalProvider(LocalVibrar provides {}) {
                        key(reinicio.intValue) { Raiz(vm) }
                    }
                }
            }
        }
        this.inicio = pantalla
        reiniciar()
    }

    private var inicio: Pantalla = Pantalla.Inicio

    /** Vuelve al punto de partida: misma pantalla, mismos ajustes, sin hojas abiertas. */
    private fun reiniciar() {
        regla.runOnUiThread {
            vm.cambiarAjustes { inicial }
            vm.pila.clear(); vm.pila += Pantalla.Inicio
            if (inicio != Pantalla.Inicio) vm.pila += inicio
            reinicio.intValue++
        }
        avanzar(700)
    }

    private fun avanzar(ms: Long) {
        regla.mainClock.advanceTimeBy(ms)
        Thread.sleep(15)
        regla.mainClock.advanceTimeBy(32)
    }

    // ───────────── leer lo que hay en pantalla ─────────────
    private fun raizArriba(sinUnir: Boolean = false): SemanticsNode =
        regla.onAllNodes(isRoot(), useUnmergedTree = sinUnir).fetchSemanticsNodes(atLeastOneRootRequired = false).last()

    private fun etiqueta(n: SemanticsNode): String {
        val t = n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }.orEmpty()
        val d = n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ").orEmpty()
        val s = n.config.getOrNull(SemanticsProperties.StateDescription).orEmpty()
        return listOf(d, t, s).filter { it.isNotBlank() }.joinToString(" | ").replace("\n", " ").take(70).ifBlank { "(sin nombre)" }
    }

    private fun clicables(): List<Nodo> {
        val lista = mutableListOf<SemanticsNode>()
        fun rec(n: SemanticsNode) {
            if (n.config.contains(SemanticsActions.OnClick) && !n.config.contains(SemanticsProperties.Disabled)) lista += n
            n.children.forEach(::rec)
        }
        rec(raizArriba())
        val vistas = mutableMapOf<String, Int>()
        return lista.map { n ->
            val base = etiqueta(n)
            val k = vistas.merge(base, 1, Int::plus)!!
            Nodo(if (k > 1) "$base #$k" else base, n.id, n)
        }
    }

    private fun pantallaActual() = vm.pila.lastOrNull()?.let { it::class.simpleName ?: it.toString() } ?: "?"

    private fun firmaEstado(c: List<Nodo>) = pantallaActual() + "::" + c.map { it.firma }.sorted().joinToString("¦").hashCode()

    // ───────────── revisar textos ─────────────
    private fun revisarTextos(donde: String) {
        val ancho = regla.activity.window.decorView.width.toFloat()
        fun dentroDeCarrusel(n: SemanticsNode): Boolean {
            var p = n.parent
            while (p != null) {
                if (p.config.contains(SemanticsProperties.HorizontalScrollAxisRange)) return true
                p = p.parent
            }
            return false
        }
        fun rec(n: SemanticsNode) {
            n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.let { f ->
                val r = mutableListOf<TextLayoutResult>()
                runCatching { f(r) }
                r.firstOrNull()?.let { t ->
                    val texto = t.layoutInput.text.text.replace("\n", " ").take(80)
                    val cortado = (0 until t.lineCount).any { t.isLineEllipsized(it) }
                    if (cortado) textos.putIfAbsent("CORTADO «…»: $texto", donde)
                    val b = n.boundsInWindow
                    if (b.width > 0 && (b.left < -1 || b.right > ancho + 1) && !dentroDeCarrusel(n)) textos.putIfAbsent("SE SALE DE LA PANTALLA: $texto", donde)
                }
            }
            n.children.forEach(::rec)
        }
        runCatching { rec(raizArriba(sinUnir = true)) }
    }

    // ───────────── foto chiquita del estado ─────────────
    private fun foto(nombre: String) {
        if (fotos >= 220) return
        fotos++
        runCatching {
            regla.runOnUiThread {
                val decor = regla.activity.window.decorView
                val bmp = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
                val lienzo = Canvas(bmp)
                runCatching { lienzo.javaClass.getMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).invoke(lienzo, true) }
                decor.draw(lienzo)
                // hojas y menús viven en otras ventanas: se dibujan encima
                for (v in ventanas()) if (v !== decor && v.width > 0) {
                    val pos = IntArray(2).also { v.getLocationOnScreen(it) }
                    lienzo.save(); lienzo.translate(pos[0].toFloat(), pos[1].toFloat()); runCatching { v.draw(lienzo) }; lienzo.restore()
                }
                val chica = Bitmap.createScaledBitmap(bmp, bmp.width / 3, bmp.height / 3, true)
                FileOutputStream(File(dir, "$nombre.jpg")).use { chica.compress(Bitmap.CompressFormat.JPEG, 72, it) }
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun ventanas(): List<View> = runCatching {
        val c = Class.forName("android.view.WindowManagerGlobal")
        val g = c.getMethod("getInstance").invoke(null)
        val f = c.getDeclaredField("mViews").apply { isAccessible = true }
        (f.get(g) as List<View>).toList()
    }.getOrDefault(emptyList())

    // ───────────── tocar ─────────────
    private fun tocar(firma: String): Boolean {
        if (firma in sinReposo) return false
        val nodo = clicables().firstOrNull { it.firma == firma } ?: return false
        return try {
            regla.onAllNodes(SemanticsMatcher("nodo ${nodo.id}") { it.id == nodo.id && it.boundsInWindow == nodo.n.boundsInWindow })
                .onLast().performSemanticsAction(SemanticsActions.OnClick)
            acciones++
            avanzar(950) // deja terminar las animaciones de cambio de pantalla
            true
        } catch (e: AssertionError) { false }
    }

    private fun repetir(camino: List<String>): Boolean {
        reiniciar()
        for (paso in camino) if (!tocar(paso)) return false
        return true
    }

    /** Recorre a lo ancho todos los caminos de toques hasta [profundidad], sin repetir estados iguales. */
    private fun explorar(nombre: String, profundidad: Int, maxAcciones: Int) {
        val vistos = HashSet<String>()
        val cola = ArrayDeque<List<String>>().apply { add(emptyList()) }
        var estados = 0
        var seguidas = 0
        while (cola.isNotEmpty() && acciones < maxAcciones) {
            val camino = cola.removeFirst()
            try {
                if (!repetir(camino)) continue
                val c = clicables()
                val firma = firmaEstado(c)
                if (!vistos.add(firma)) continue
                estados++
                val donde = (listOf(pantallaActual()) + camino).joinToString(" › ")
                reporte.append("\n[$estados] $donde\n")
                c.forEach { reporte.append("     · ${it.firma}\n") }
                revisarTextos(donde)
                foto("%03d".format(estados))
                reporte.append("     (foto %03d)\n".format(estados))
                if (camino.size < profundidad) c.forEach { cola.add(camino + it.firma) }
                seguidas = 0
            } catch (t: Throwable) {
                if (t is AssertionError) continue
                val donde = (listOf(inicio.toString()) + camino).joinToString(" › ")
                if (t.javaClass.simpleName == "AppNotIdleException") { sinReposo += camino.lastOrNull().orEmpty(); runCatching { reiniciar() }; continue }
                fallas += "FALLA en: $donde\n" + t.stackTraceToString().lines().take(18).joinToString("\n")
                seguidas++
                if (seguidas > 6) break // la app quedó en mal estado: se detiene para no llenar el reporte
                runCatching { reiniciar() }
            }
        }
        reporte.insert(0, "Recorrido «$nombre»: $estados estados distintos, $acciones toques, ${fallas.size} fallas, ${cola.size} caminos sin visitar\n")
    }

    /** Toques y gestos al azar (deslizar, mover barras, regresar) para encontrar combinaciones raras. */
    private fun alAzar(semilla: Int, pasos: Int) {
        val rnd = java.util.Random(semilla.toLong())
        reiniciar()
        val camino = mutableListOf<String>()
        repeat(pasos) {
            try {
                val c = clicables()
                val dado = rnd.nextInt(100)
                when (dado) {
                    in 0..74 -> if (c.isNotEmpty()) { val n = c[rnd.nextInt(c.size)]; camino += n.firma; tocar(n.firma) }
                    in 75..82 -> { camino += "⟵ regresar"; regla.runOnUiThread { regla.activity.onBackPressedDispatcher.onBackPressed() }; avanzar(400) }
                    in 83..94 -> {
                        val w = regla.activity.window.decorView.width.toFloat(); val h = regla.activity.window.decorView.height.toFloat()
                        val a = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h); val b = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h)
                        camino += "deslizar"
                        regla.onAllNodes(isRoot()).onLast().performTouchInput { swipe(a, b, 250 + rnd.nextInt(400).toLong()) }
                        avanzar(400)
                    }
                    else -> {
                        val barras = mutableListOf<SemanticsNode>()
                        fun rec(n: SemanticsNode) { if (n.config.contains(SemanticsActions.SetProgress)) barras += n; n.children.forEach(::rec) }
                        rec(raizArriba())
                        barras.randomOrNull()?.let { b ->
                            val r = b.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)?.range ?: 0f..1f
                            val v = r.start + rnd.nextFloat() * (r.endInclusive - r.start)
                            camino += "barra ${etiqueta(b)} = $v"
                            regla.onAllNodes(SemanticsMatcher("barra") { it.id == b.id }).onLast()
                                .performSemanticsAction(SemanticsActions.SetProgress) { it(v) }
                            avanzar(300)
                        }
                    }
                }
                if (dado == 99) { revisarTextos("al azar ${camino.takeLast(4)}") }
            } catch (t: Throwable) {
                if (t is AssertionError) return@repeat
                if (t.javaClass.simpleName == "AppNotIdleException") { sinReposo += camino.lastOrNull().orEmpty(); runCatching { reiniciar() }; return@repeat }
                fallas += "FALLA al azar (semilla $semilla) después de: ${camino.takeLast(12).joinToString(" › ")}\n" +
                    t.stackTraceToString().lines().take(18).joinToString("\n")
                runCatching { reiniciar() }
            }
            if (vm.pila.isEmpty() || camino.size % 60 == 59) runCatching { reiniciar() }
        }
        reporte.append("\nAl azar (semilla $semilla): $pasos pasos\n")
    }

    private fun terminar(nombre: String) {
        File(dir, "recorrido.txt").writeText(
            reporte.toString() +
                "\n\n══════ TEXTOS QUE NO CABEN O SE CORTAN (${textos.size}) ══════\n" +
                textos.entries.joinToString("\n") { "${it.key}\n      en: ${it.value}" } +
                "\n\n══════ VENTANAS CON CAMPO DE TEXTO (se prueban en el celular virtual): ${sinReposo.joinToString()} ══════" +
                "\n\n══════ FALLAS (${fallas.size}) ══════\n" + fallas.joinToString("\n\n"),
        )
        File("build/capturas").mkdirs()
        File("build/capturas/zz-recorrido-$nombre.txt").writeText("Ver la carpeta recorrido-$nombre. Fallas: ${fallas.size}. Textos: ${textos.size}\n" + fallas.joinToString("\n\n"))
        assertTrue("Fallas en el recorrido «$nombre»:\n" + fallas.joinToString("\n\n"), fallas.isEmpty())
    }

    // ───────────── los recorridos ─────────────
    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun r1_inicio_y_todo_lo_que_abre() {
        arrancar("inicio", 1f, Pantalla.Inicio)
        explorar("inicio", profundidad = 3, maxAcciones = 2600)
        alAzar(1, 350)
        terminar("inicio")
    }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun r2_reproductor_y_sus_menus() {
        arrancar("reproductor", 1f, Pantalla.Reproduciendo)
        explorar("reproductor", profundidad = 3, maxAcciones = 2600)
        alAzar(2, 350)
        terminar("reproductor")
    }

    @Test @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun r3_reproductor_acostado() {
        arrancar("acostado", 1f, Pantalla.Reproduciendo)
        explorar("acostado", profundidad = 2, maxAcciones = 1200)
        alAzar(3, 250)
        terminar("acostado")
    }

    @Test @Config(qualifiers = "w360dp-h740dp-port-xhdpi")
    fun r4_celular_chico_letra_grande() {
        arrancar("chico-letra-grande", 1.3f, Pantalla.Inicio)
        explorar("chico-letra-grande", profundidad = 2, maxAcciones = 1500)
        terminar("chico-letra-grande")
    }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun r5_ajustes_con_letra_enorme() {
        arrancar("ajustes-letra-enorme", 1.6f, Pantalla.Ajustes)
        explorar("ajustes-letra-enorme", profundidad = 2, maxAcciones = 1200)
        terminar("ajustes-letra-enorme")
    }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun r6_reproductor_audio_sin_video() {
        arrancar("audio", 1f, Pantalla.Reproduciendo, conVideo = false)
        explorar("audio", profundidad = 2, maxAcciones = 1200)
        terminar("audio")
    }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun r7_app_recien_instalada_sin_canciones() {
        arrancar("sin-canciones", 1f, Pantalla.Inicio, vacia = true)
        explorar("sin-canciones", profundidad = 3, maxAcciones = 1200)
        terminar("sin-canciones")
    }

    @Test @Config(qualifiers = "w411dp-h891dp-port-xxhdpi")
    fun r8_bienvenida() {
        arrancar("bienvenida", 1f, Pantalla.Bienvenida, vacia = true)
        explorar("bienvenida", profundidad = 3, maxAcciones = 600)
        terminar("bienvenida")
    }
}

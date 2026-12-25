package com.vidayretiroconh.jubimusica

import com.vidayretiroconh.jubimusica.playback.Microfono
import com.vidayretiroconh.jubimusica.playback.Sincronizador
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Random
import kotlin.math.abs

/**
 * La fiesta v10 con aparatos simulados (el mismo cuento que en la casa de verdad):
 * - cada aparato tarda distinto en arrancar al recibir «tocar» (y varía un poquito cada vez);
 * - el Wi-Fi a veces retrasa un mensaje hasta 250 ms (también el de «tocar»);
 * - las lecturas llegan con ida y vuelta variable; las teles DLNA solo dicen segundos (con el truco ±40 ms);
 * - la Roku a veces contesta con una posición vieja.
 * Se mide el error REAL al final (no el que cree el sincronizador).
 */
class FiestaTest {

    private fun anota(t: String) { File("build/capturas").mkdirs(); File("build/capturas/zz-fiesta.txt").appendText(t + "\n") }

    private class Aparato(val id: String, val rnd: Random, val arranque: Double, val variacion: Double, val dlna: Boolean, val roku: Boolean = false) {
        var cero: Double? = null          // reloj (ms) en que su canción estaba en 0 (la verdad)
        var ultimaLectura = -1e9
        fun ida(): Double { var r = 4 + rnd.nextDouble() * 21; if (rnd.nextDouble() < .15) r += 30 + rnd.nextDouble() * 220; return r }
        /** Se le manda «tocar» en [t] estando preparado en [pos]. */
        fun tocar(t: Double, pos: Long) { cero = t + ida() / 2 + arranque + rnd.nextGaussian() * variacion - pos }
        fun leer(t: Double): Triple<Long, Long, Long> {
            val r = ida()
            val z = cero!!
            return when {
                dlna -> { val m = t + (rnd.nextDouble() * 80 - 40); Triple((t - z).toLong(), m.toLong(), m.toLong()) }
                roku -> {
                    // a veces la Roku contesta con una posición de hace un rato
                    val vieja = if (rnd.nextDouble() < .3) rnd.nextDouble() * 300 else 0.0
                    Triple((t + r * .5 - vieja - z).toLong(), t.toLong(), (t + r).toLong())
                }
                else -> Triple((t + r * (.3 + rnd.nextDouble() * .4) - z).toLong(), t.toLong(), (t + r).toLong())
            }
        }
    }

    /** Corre una fiesta de [canciones] canciones de 40 s y regresa el error real final de cada aparato (ms). */
    private fun fiesta(aparatos: List<Aparato>, canciones: Int = 3): List<Map<String, Double>> {
        val s = Sincronizador()
        aparatos.forEach { a -> s.miembros[a.id] = Sincronizador.Miembro(a.id, !a.roku, if (a.dlna) 120 else if (a.roku) 30 else 10) }
        var t = 0.0
        val res = ArrayList<Map<String, Double>>()
        repeat(canciones) {
            t += 5000
            s.cancionNueva()
            val pendientes = HashMap<String, Pair<Long, Long>>()      // id → (posición preparada, cuándo tocar)
            val roku = aparatos.firstOrNull { it.roku }
            if (roku == null) {
                val plan = s.planArranque(0, t.toLong())
                aparatos.forEach { a -> pendientes[a.id] = 0L to plan.getValue(a.id) }
            } else {
                s.inicio = t.toLong() + 1500; s.liderFijo = false
                roku.tocar(t, 0)
            }
            val fin = t + 40_000
            while (t < fin) {
                t += 20.0
                for (a in aparatos) {
                    pendientes[a.id]?.let { (pos, en) -> if (t >= en) { a.tocar(en.toDouble(), pos); s.tocado(a.id, en); pendientes.remove(a.id) } }
                    if (a.id in pendientes || a.cero == null) continue
                    val sm = s.miembros.getValue(a.id)
                    if (!a.roku && roku != null && !s.liderFijo) continue
                    val midiendo = sm.muestras.size < 8 || sm.error == null
                    val cada = when { a.dlna -> if (midiendo) 1400.0 else 6000.0; a.roku -> if (s.liderFijo) 2500.0 else 250.0; midiendo -> 220.0; else -> 3000.0 }
                    if (t - a.ultimaLectura < cada || t - sm.tocadoEn < 700) continue
                    a.ultimaLectura = t
                    val (p, e, r) = a.leer(t)
                    for (acc in s.lectura(a.id, p, e, r, true)) {
                        val plan = s.planRedisparo(acc.id, t.toLong(), if (aparatos.first { it.id == acc.id }.dlna) 3500 else 1600) ?: continue
                        pendientes[acc.id] = plan
                    }
                }
            }
            val i0 = s.inicio!!.toDouble()
            res += aparatos.filter { !it.roku }.associate { a -> a.id to (i0 - a.cero!!) } +
                (roku?.let { mapOf("lider" to (i0 - roku.cero!!)) } ?: emptyMap())
        }
        return res
    }

    @Test fun tres_aparatos_de_google_quedan_juntos() {
        var total = 0; var bien = 0; var peor = 0.0; val errores = ArrayList<Double>()
        for (semilla in 1..150) {
            val rnd = Random(semilla.toLong())
            val ap = listOf("Nest 1", "Nest 2", "Chromecast").map { Aparato(it, rnd, 40 + rnd.nextDouble() * 220, 6.0, dlna = false) }
            for (c in fiesta(ap)) for ((_, e) in c) { total++; if (abs(e) <= 12) bien++; peor = maxOf(peor, abs(e)); errores += abs(e) }
        }
        val prom = errores.average()
        anota("Fiesta v10 · 3 aparatos de Google, 150 casas × 3 canciones (Wi-Fi con retrasos de hasta 250 ms):")
        anota("   ${bien} de ${total} quedaron a ±12 ms o menos (${"%.1f".format(bien * 100.0 / total)} %) · promedio ${"%.1f".format(prom)} ms · peor ${"%.0f".format(peor)} ms")
        assertTrue("muy pocos juntos: $bien de $total", bien >= total * 0.97)
        assertTrue("promedio alto: $prom", prom < 8)
    }

    @Test fun tele_dlna_con_nest() {
        var total = 0; var bien = 0
        for (semilla in 1..120) {
            val rnd = Random(1000L + semilla)
            val ap = listOf(Aparato("Nest", rnd, 60 + rnd.nextDouble() * 200, 6.0, false), Aparato("Tele", rnd, 400 + rnd.nextDouble() * 1100, 50.0, true))
            for (c in fiesta(ap)) { total++; if (abs(c.getValue("Tele")) <= 100 && abs(c.getValue("Nest")) <= 12) bien++ }
        }
        anota("Fiesta v10 · Tele DLNA + Nest: $bien de $total canciones con la tele a ±100 ms y el Nest a ±12 ms (la tele solo dice segundos)")
        assertTrue("$bien de $total", bien >= total * 0.85)
    }

    @Test fun roku_lider_los_demas_le_caen_exacto() {
        var total = 0; var bien = 0; var peor = 0.0
        for (semilla in 1..120) {
            val rnd = Random(5000L + semilla)
            val ap = listOf(
                Aparato("Roku", rnd, 300 + rnd.nextDouble() * 900, 80.0, false, roku = true),
                Aparato("Nest 1", rnd, 60 + rnd.nextDouble() * 200, 6.0, false),
                Aparato("Nest 2", rnd, 60 + rnd.nextDouble() * 200, 6.0, false),
            )
            for (c in fiesta(ap)) {
                // lo que importa: que los demás estén con la Roku (no contra un reloj inventado)
                val lider = c.getValue("lider")
                for (n in listOf("Nest 1", "Nest 2")) { total++; val e = c.getValue(n) - lider; peor = maxOf(peor, abs(e)); if (abs(e) <= 25) bien++ }
            }
        }
        anota("Fiesta v10 · Roku como líder + 2 Nest: $bien de $total a ±25 ms de la Roku · peor ${"%.0f".format(peor)} ms (la Roku a veces contesta con posición vieja)")
        assertTrue("$bien de $total", bien >= total * 0.85)
    }

    // ───────── micrófono: encontrar el golpe al milisegundo ─────────

    @Test fun microfono_encuentra_el_golpe() {
        val rnd = Random(7)
        val tasa = Microfono.TASA
        var peor = 0.0; var encontrados = 0; val n = 120
        repeat(n) {
            val x = ShortArray(tasa * 3)
            val ruido = 20 + rnd.nextDouble() * 200
            for (i in x.indices) x[i] = (rnd.nextGaussian() * ruido + 1500 * Math.sin(2 * Math.PI * 120 * i / tasa)).toInt().coerceIn(-32767, 32767).toShort()
            val t0 = (tasa * (1.0 + rnd.nextDouble() * .8)).toInt()
            val amp = 2500 + rnd.nextDouble() * 9000
            for (k in 0 until 2000) {
                val g = Math.exp(-k / 98.0) * (rnd.nextGaussian() * .75 + Math.sin(2 * Math.PI * 3150 * k / tasa) * .25) * amp
                for ((d, f) in listOf(0 to 1.0, 700 to .4)) { val i = t0 + k + d; x[i] = (x[i] + g * f).toInt().coerceIn(-32767, 32767).toShort() }
            }
            val r = Microfono.inicioGolpe(x, tasa / 2, (tasa * 2.5).toInt())
            if (r != null) { encontrados++; peor = maxOf(peor, abs(r - t0) * 1000.0 / tasa) }
        }
        anota("Micrófono: encontró $encontrados de $n golpes (con ruido de cuarto y eco) · peor error ${"%.2f".format(peor)} ms")
        assertTrue(encontrados >= n * 0.9)
        assertTrue("error $peor ms", peor <= 3.0)
    }

    @Test fun microfono_no_inventa_golpes_en_silencio() {
        val rnd = Random(9)
        val tasa = Microfono.TASA
        var falsos = 0
        repeat(60) {
            val x = ShortArray(tasa * 3) { i -> (rnd.nextGaussian() * (20 + rnd.nextDouble() * 200) + 1500 * Math.sin(2 * Math.PI * 120 * i / tasa)).toInt().toShort() }
            if (Microfono.inicioGolpe(x, tasa / 2, (tasa * 2.5).toInt()) != null) falsos++
        }
        anota("Micrófono: golpes inventados en puro ruido: $falsos de 60")
        assertEquals(0, falsos)
    }

    @Test fun cero_robusto_con_lecturas_lentas() {
        // 6 lecturas buenas (cero en 1000) y 3 con ida y vuelta lenta que traen la hora corrida
        val m = (0 until 6).map { Sincronizador.Muestra(5000L + it * 100, 6000L + it * 100, 6010L + it * 100) } +
            (0 until 3).map { Sincronizador.Muestra(8000, 9000, 9300) }
        val z = Sincronizador.ceroDe(m, temprano = false)
        assertNotNull(z); assertTrue("cero $z", abs(z!! - 1005) < 1)
        assertNull(Sincronizador.ceroDe(m.take(2), false))
    }
}

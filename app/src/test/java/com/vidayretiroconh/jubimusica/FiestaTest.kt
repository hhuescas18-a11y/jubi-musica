package com.vidayretiroconh.jubimusica

import com.vidayretiroconh.jubimusica.playback.Sincronizador
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Random
import kotlin.math.abs

/**
 * La fiesta con aparatos simulados: cada uno arranca con un retraso distinto, su reloj se adelanta o se
 * atrasa, tarda distinto en brincar y sus lecturas llegan con ruido de red. Se mide qué tan juntos
 * quedan de verdad (contra el reloj de la casa).
 */
class FiestaTest {

    private fun anota(t: String) { File("build/capturas").mkdirs(); File("build/capturas/zz-fiesta.txt").appendText(t + "\n") }

    /** Un aparato simulado. */
    private class Simulado(
        val id: String, val rnd: Random,
        val retrasoInicio: Double, val retrasoBrinco: Double, val variacionBrinco: Double,
        val deriva: Double, val ruidoLectura: Double, val cadaMs: Long, val cuantizaSeg: Boolean,
        val puedeBrincar: Boolean, val puedeVelocidad: Boolean,
    ) {
        var sonando = false
        var basePos = 0.0; var baseT = 0L; var vel = 1.0
        var brincoEn = -1L; var brincoA = 0L
        var arrancaEn = -1L
        var proxLectura = 0L
        fun pos(t: Long): Double = if (!sonando) basePos else basePos + (t - baseT) * vel * (1 + deriva)
        fun paso(t: Long) {
            if (arrancaEn in 0..t) { sonando = true; basePos = 0.0; baseT = t; arrancaEn = -1 }
            if (brincoEn in 0..t) { basePos = brincoA.toDouble(); baseT = t; sonando = true; brincoEn = -1 }
        }
        fun velocidad(t: Long, v: Double) { basePos = pos(t); baseT = t; vel = v }
        fun brincar(t: Long, a: Long) {
            val lat = retrasoBrinco + rnd.nextGaussian() * variacionBrinco
            basePos = pos(t); baseT = t
            brincoEn = t + lat.toLong(); brincoA = a
        }
    }

    private class Resultado(val medio: Double, val peor: Double)

    private fun simular(nombre: String, aparatos: List<Simulado>, conLider: Boolean, semilla: Long): Map<String, Resultado> {
        val s = Sincronizador()
        aparatos.forEach { a -> s.miembros[a.id] = Sincronizador.Miembro(a.id, a.puedeBrincar, a.puedeVelocidad, if (a.cuantizaSeg) 120 else 15) }
        val rnd = Random(semilla)
        // arranque: todos reciben «tocar» y cada uno tarda distinto en sonar
        val t0 = 1000L
        s.arrancar(0, t0, 600)
        aparatos.forEach { it.arrancaEn = t0 + 600 - s.miembros[it.id]!!.retrasoInicio.toLong() + it.retrasoInicio.toLong() }
        val errores = aparatos.associate { it.id to ArrayList<Double>() }
        var t = t0
        val fin = t0 + 120_000
        while (t < fin) {
            aparatos.forEach { it.paso(t) }
            for (a in aparatos) {
                if (t >= a.proxLectura && a.sonando && a.brincoEn < 0) {
                    a.proxLectura = t + a.cadaMs
                    var p = a.pos(t)
                    // teles DLNA: solo dicen segundos; el aparato real detecta el cambio de segundo (±50 ms)
                    if (a.cuantizaSeg) p += rnd.nextGaussian() * 40
                    val medido = t + (rnd.nextGaussian() * a.ruidoLectura).toLong()
                    val acc = s.lectura(a.id, p.toLong(), medido, true)
                    for (x in acc) when (x) {
                        is Sincronizador.Accion.Brincar -> a.brincar(t + 30, x.posMs)
                        is Sincronizador.Accion.Velocidad -> a.velocidad(t + 40, x.v)
                    }
                }
            }
            // error real (lo que se oye) en los últimos 60 s
            if (t > fin - 60_000 && t % 50 == 0L) {
                val ref = if (conLider) aparatos.first { !it.puedeBrincar }.pos(t) else (t - s.inicio!!).toDouble()
                aparatos.filter { !conLider || it.puedeBrincar }.forEach { a -> errores[a.id]!!.add(a.pos(t) - ref) }
            }
            t += 10
        }
        val res = errores.filterValues { it.isNotEmpty() }.mapValues { (_, l) -> Resultado(l.map { abs(it) }.average(), l.maxOf { abs(it) }) }
        anota("$nombre:")
        res.forEach { (id, r) -> anota("   %-28s desfase promedio %5.1f ms · peor %5.1f ms · brinco aprendido %4.0f ms".format(id, r.medio, r.peor, s.miembros[id]!!.retrasoBrinco)) }
        return res
    }

    @Test fun nest_y_chromecast_se_empatan() {
        val r = Random(1)
        val res = simular(
            "Tres aparatos de Google (arrancan 90, 260 y 410 ms tarde; relojes ±0.05 %)",
            listOf(
                Simulado("Nest Audio", r, 90.0, 260.0, 25.0, .0004, 8.0, 500, false, true, true),
                Simulado("Nest Hub", r, 260.0, 340.0, 30.0, -.0003, 12.0, 500, false, true, true),
                Simulado("Chromecast", r, 410.0, 180.0, 20.0, .0005, 10.0, 500, false, true, true),
            ), conLider = false, semilla = 7,
        )
        res.values.forEach { assertTrue("desfase promedio ${it.medio}", it.medio < 12) }
    }

    @Test fun aparato_sin_velocidad_brinca_preciso() {
        val r = Random(2)
        val res = simular(
            "Aparato que solo puede brincar (aprende su retraso)",
            listOf(Simulado("Solo brinco", r, 300.0, 420.0, 15.0, .0005, 8.0, 500, false, true, false)),
            conLider = false, semilla = 9,
        )
        res.values.forEach { assertTrue("desfase promedio ${it.medio}", it.medio < 45) }
    }

    @Test fun tele_dlna_y_nest_juntas() {
        val r = Random(3)
        val res = simular(
            "Tele Samsung (DLNA, lee segundos) con un Nest Audio",
            listOf(
                Simulado("Tele Samsung", r, 700.0, 900.0, 60.0, .0002, 30.0, 1500, true, true, false),
                Simulado("Nest Audio", r, 90.0, 260.0, 25.0, .0004, 8.0, 500, false, true, true),
            ), conLider = false, semilla = 11,
        )
        assertTrue(res["Nest Audio"]!!.medio < 12)
        assertTrue(res["Tele Samsung"]!!.medio < 150)
    }

    @Test fun roku_lider_los_demas_la_siguen() {
        val r = Random(4)
        val res = simular(
            "Roku de líder (no brinca) con dos Nest que la siguen",
            listOf(
                Simulado("Roku", r, 1400.0, 0.0, 0.0, .0006, 20.0, 700, false, false, false),
                Simulado("Nest Audio", r, 90.0, 260.0, 25.0, -.0004, 8.0, 500, false, true, true),
                Simulado("Nest Hub", r, 260.0, 340.0, 30.0, .0003, 12.0, 500, false, true, true),
            ), conLider = true, semilla = 13,
        )
        res.values.forEach { assertTrue("desfase promedio ${it.medio}", it.medio < 25) }
    }
}

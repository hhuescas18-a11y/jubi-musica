package com.vidayretiroconh.jubimusica

import com.vidayretiroconh.jubimusica.ui.components.Musica
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Los efectos aprenden el tempo de la canción y laten a tiempo. */
class EfectosTest {
    @Test fun aprende_el_tempo_y_late_a_tiempo() {
        val m = Musica()
        val dt = 1f / 60f
        var latidosAltos = 0
        var cuadros = 0
        repeat(60 * 20) { // 20 segundos de la canción de prueba (112 pulsos por minuto)
            m.avanzar(dt, sonando = true, demo = true)
            if (it > 60 * 8) { cuadros++; if (m.latido > .5f) latidosAltos++ }
        }
        println("tempo aprendido: ${m.bpm} (real 112) · confianza ${m.confianza} · reloj musical ${m.tm} s en 20 s")
        assertTrue("tempo ${m.bpm}", abs(m.bpm - 112f) < 4f)
        assertTrue("confianza ${m.confianza}", m.confianza > .6f)
        // el latido se enciende solo un rato en cada pulso (no se queda prendido)
        val parte = latidosAltos.toFloat() / cuadros
        assertTrue("latido prendido $parte del tiempo", parte in .05f..0.45f)
        assertTrue(m.tm > 2f)
    }
}

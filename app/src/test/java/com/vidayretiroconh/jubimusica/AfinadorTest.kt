package com.vidayretiroconh.jubimusica

import com.vidayretiroconh.jubimusica.data.AfinadorLetra
import com.vidayretiroconh.jubimusica.data.Letra
import com.vidayretiroconh.jubimusica.data.LineaLetra
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.ln

/** El afinador corrige una letra atrasada medio segundo y pega las palabras a las sílabas. */
class AfinadorTest {
    @Test fun silabas_en_espanol() {
        assertEquals(3, AfinadorLetra.silabas("corazón"))
        assertEquals(1, AfinadorLetra.silabas("y"))
        assertEquals(2, AfinadorLetra.silabas("quiero"))
        assertEquals(3, AfinadorLetra.silabas("poeta"))
        assertEquals(4, AfinadorLetra.silabas("enamoraste".take(7)))   // enamora
    }

    @Test fun corrige_desfase_y_palabras() {
        // voz real: cada línea empieza 520 ms DESPUÉS de lo que dice la letra; cada sílaba es un golpe de 180 ms
        val textos = listOf("te quiero tanto mi amor", "y no te puedo olvidar", "eres todo lo que tengo", "mi vida mi corazón", "no me dejes nunca más", "te quiero tanto mi amor")
        val letraTiempos = textos.indices.map { 2000L + it * 4000L }
        val n = 30_000 / 10
        val env = FloatArray(n) { ln(1e-4f + .001f) }
        val silabasReales = mutableListOf<Int>()
        textos.forEachIndexed { i, t ->
            var c = ((letraTiempos[i] + 520) / 10).toInt()
            t.split(' ').forEach { w ->
                silabasReales += c
                repeat(AfinadorLetra.silabas(w)) { repeat(16) { k -> if (c + k < n) env[c + k] = ln(1e-4f + .2f) }; c += 18 }
                c += 4
            }
        }
        val letra = Letra(textos.mapIndexed { i, t -> LineaLetra(letraTiempos[i], t) }, true)
        val afinada = AfinadorLetra.afinar(letra, env)
        var errLinea = 0L; var errPal = 0L
        afinada.lineas.forEachIndexed { i, l -> errLinea = maxOf(errLinea, abs(l.tiempoMs - (letraTiempos[i] + 520))) }
        val pals = afinada.lineas.flatMap { it.palabras }
        pals.forEachIndexed { k, p -> errPal = maxOf(errPal, abs(p.ms - silabasReales[k] * 10L)) }
        File("build/capturas").mkdirs()
        File("build/capturas/zz-afinador.txt").writeText("Letra atrasada 520 ms → error de líneas después de afinar: $errLinea ms; peor palabra: $errPal ms\n")
        assertTrue("líneas: $errLinea ms", errLinea <= 40)
        assertTrue("palabras: $errPal ms", errPal <= 120)
    }
}

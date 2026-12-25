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

    /**
     * ⚡ Al instante, sin IA: una «canción» de 40 s con voz al centro (tono con armónicos que cambia de nota),
     * guitarras/teclados abiertos a los lados, bajo y bombo al centro, y ruido. La letra viene 900 ms adelantada.
     */
    @Test fun al_instante_sin_ia() {
        val tasa = 44100; val seg = 40
        val n = tasa * seg
        val pcm = ShortArray(n * 2)
        val rnd = java.util.Random(4)
        val textos = listOf("bajo el sol de la mañana", "te busqué entre la gente", "y tus ojos me dijeron", "que esta noche es para dos", "no me sueltes de la mano", "que se acabe el mundo entero")
        val reales = textos.indices.map { 3000L + it * 5600L }          // cuándo de verdad entra la voz
        val letraT = reales.map { it - 900 }                                // la letra está adelantada 900 ms
        val voz = FloatArray(n)
        textos.forEachIndexed { li, t ->
            var pos = (reales[li] * tasa / 1000).toInt()
            t.split(' ').forEach { w ->
                repeat(AfinadorLetra.silabas(w)) {
                    val f0 = 180.0 + rnd.nextInt(5) * 25
                    val largo = (tasa * .19).toInt()
                    for (k in 0 until largo) {
                        if (pos + k >= n) break
                        val env = Math.min(1.0, k / 300.0) * Math.min(1.0, (largo - k) / 600.0)
                        var v = 0.0
                        for (h in 1..12) { val fh = f0 * h; val formante = Math.exp(-Math.pow((fh - 700) / 500.0, 2.0)) + .7 * Math.exp(-Math.pow((fh - 1800) / 700.0, 2.0)) + .05; v += formante * Math.sin(2 * Math.PI * fh * (pos + k) / tasa) / h }
                        voz[pos + k] = (v * env * 5000).toFloat()
                    }
                    pos += (tasa * .21).toInt()
                }
                pos += (tasa * .05).toInt()
            }
        }
        for (i in 0 until n) {
            val t = i.toDouble() / tasa
            // instrumentos abiertos (distintos en cada lado), bajo y bombo al centro, un poco de ruido
            val izq = 2200 * Math.sin(2 * Math.PI * 330 * t) * (0.6 + .4 * Math.sin(2 * Math.PI * 1.5 * t)) + 1500 * Math.sin(2 * Math.PI * 1320 * t + 1)
            val der = 2200 * Math.sin(2 * Math.PI * 440 * t + .5) * (0.6 + .4 * Math.cos(2 * Math.PI * 2 * t)) + 1500 * Math.sin(2 * Math.PI * 990 * t)
            val beat = (i % (tasa / 2))
            val bombo = if (beat < 4000) 9000 * Math.exp(-beat / 900.0) * Math.sin(2 * Math.PI * 60 * beat / tasa) else 0.0
            val bajo = 2500 * Math.sin(2 * Math.PI * 82 * t)
            val ruido = rnd.nextGaussian() * 300
            val centro = voz[i] + bombo + bajo
            pcm[2 * i] = (centro + izq + ruido).toInt().coerceIn(-32767, 32767).toShort()
            pcm[2 * i + 1] = (centro + der + ruido).toInt().coerceIn(-32767, 32767).toShort()
        }
        val t0 = System.nanoTime()
        val env = AfinadorLetra.envolventeRapida(pcm)
        val ms = (System.nanoTime() - t0) / 1_000_000
        val letra = Letra(textos.mapIndexed { i, t -> LineaLetra(letraT[i], t) }, true)
        val afinada = AfinadorLetra.afinar(letra, env)
        val errores = afinada.lineas.mapIndexed { i, l -> abs(l.tiempoMs - reales[i]) }
        File("build/capturas").mkdirs()
        File("build/capturas/zz-afinador.txt").appendText("⚡ Al instante sin IA (40 s de canción, letra adelantada 900 ms): envolvente en $ms ms en la compu de pruebas · error por línea: ${errores.joinToString(", ")} ms · peor ${errores.max()} ms\n")
        assertTrue("errores $errores", errores.all { it <= 80 })
    }
}

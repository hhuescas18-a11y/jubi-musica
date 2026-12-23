package com.vidayretiroconh.jubimusica

import com.vidayretiroconh.jubimusica.data.SeparadorVoz
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Prueba de la «tubería» del karaoke sin el modelo: si el modelo dijera que voz y música pesan igual,
 * cada una debe salir exactamente a la mitad del sonido original (el espectro y su regreso no deben dañar nada).
 */
class SeparadorTest {
    @Test fun espectro_ida_y_vuelta_perfecto(): Unit = runBlocking {
        val n = 44100 * 15 // 15 segundos (más de un pedazo de 512 cuadros)
        val pcm = ShortArray(n * 2) { i ->
            val t = (i / 2) / 44100.0
            val x = .3 * sin(2 * PI * 220 * t) + .2 * sin(2 * PI * 1375 * t + (i % 2)) + .1 * sin(2 * PI * 7000 * t)
            (x * 32767).toInt().toShort()
        }
        val f = File.createTempFile("karaoke", ".wav")
        SeparadorVoz.separar(pcm, f, { it.copyOf() }, { it.copyOf() }) { }
        val b = ByteBuffer.wrap(f.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        b.position(44)
        val s = b.asShortBuffer()
        val cuadros = s.remaining() / 4
        assertTrue("salieron $cuadros cuadros de $n", abs(cuadros - n) < 8)
        var peor = 0.0
        for (i in 8192 until n - 8192 step 7) {
            for (c in 0..1) {
                val orig = pcm[i * 2 + c] / 32767.0
                val voz = s.get(i * 4 + c) / 32767.0
                val mus = s.get(i * 4 + 2 + c) / 32767.0
                peor = maxOf(peor, abs(voz - orig / 2), abs(mus - orig / 2), abs(voz + mus - orig))
            }
        }
        println("Peor error: $peor")
        assertTrue("error demasiado grande: $peor", peor < 0.01)
        f.delete()
    }
}

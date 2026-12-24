package com.vidayretiroconh.jubimusica

import com.vidayretiroconh.jubimusica.data.Fft3
import com.vidayretiroconh.jubimusica.data.Mdx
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
 * Prueba de la «tubería» del karaoke sin el modelo:
 *  - la transformada de 6144 puntos va y regresa exacta;
 *  - si el «modelo» devolviera todo como voz, la voz debe ser la canción (y la música casi nada);
 *  - si devolviera cero, la música debe ser la canción completa.
 */
class SeparadorTest {
    private val n = 44100 * 15 // 15 segundos: 3 pedazos
    private val pcm = ShortArray(n * 2) { i ->
        val t = (i / 2) / 44100.0
        val x = .3 * sin(2 * PI * 220 * t) + .2 * sin(2 * PI * 1375 * t + (i % 2)) + .1 * sin(2 * PI * 7000 * t)
        (x * 32767).toInt().toShort()
    }

    private fun leer(f: File): java.nio.ShortBuffer {
        val b = ByteBuffer.wrap(f.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        b.position(44)
        return b.asShortBuffer()
    }

    @Test fun fft_6144_ida_y_vuelta() {
        val f = Fft3(6144)
        val r = java.util.Random(1)
        val xr = DoubleArray(6144) { r.nextGaussian() }; val xi = DoubleArray(6144) { r.nextGaussian() }
        val yr = xr.copyOf(); val yi = xi.copyOf()
        f.transformar(yr, yi, yr, yi, false)
        // compara una frecuencia con la DFT directa
        for (k in listOf(0, 1, 37, 2048, 3072, 6000)) {
            var sr = 0.0; var si = 0.0
            for (t in 0 until 6144) { val a = -2 * PI * k * t / 6144; sr += xr[t] * kotlin.math.cos(a) - xi[t] * kotlin.math.sin(a); si += xr[t] * kotlin.math.sin(a) + xi[t] * kotlin.math.cos(a) }
            assertTrue("bin $k", abs(sr - yr[k]) < 1e-6 && abs(si - yi[k]) < 1e-6)
        }
        f.transformar(yr, yi, yr, yi, true)
        for (t in 0 until 6144) assertTrue(abs(yr[t] - xr[t]) < 1e-9 && abs(yi[t] - xi[t]) < 1e-9)
    }

    @Test fun todo_voz_y_nada_de_voz(): Unit = runBlocking {
        val f = File.createTempFile("karaoke", ".wav")
        Mdx.separar(pcm, f, doble = true, modelo = { it.copyOf() }) { }
        var s = leer(f)
        val cuadros = s.remaining() / 4
        assertTrue("salieron $cuadros cuadros de $n", cuadros == n)
        var peor = 0.0
        for (i in 0 until n step 3) for (c in 0..1) {
            val orig = pcm[i * 2 + c] / 32768.0
            val voz = s.get(i * 4 + c) / 32768.0
            val mus = s.get(i * 4 + 2 + c) / 32768.0
            peor = maxOf(peor, abs(voz - orig * Mdx.COMPENSAR), abs(voz + mus - orig))
        }
        println("Todo voz: peor error $peor")
        assertTrue("error demasiado grande: $peor", peor < 0.002)

        Mdx.separar(pcm, f, doble = false, modelo = { FloatArray(it.size) }) { }
        s = leer(f)
        peor = 0.0
        for (i in 0 until n step 3) for (c in 0..1) {
            val orig = pcm[i * 2 + c] / 32768.0
            peor = maxOf(peor, abs(s.get(i * 4 + c) / 32768.0), abs(s.get(i * 4 + 2 + c) / 32768.0 - orig))
        }
        println("Nada de voz: peor error $peor")
        assertTrue("error demasiado grande: $peor", peor < 0.0005)
        f.delete()
    }
}

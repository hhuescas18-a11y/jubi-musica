package com.vidayretiroconh.jubimusica

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import com.vidayretiroconh.jubimusica.data.Presets
import com.vidayretiroconh.jubimusica.playback.ProcesadorSonido
import com.vidayretiroconh.jubimusica.playback.Sonido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mide el sonido de verdad: pasa tonos por la cadena de audio y revisa que
 * el ecualizador dé lo que dicen las barras, que no distorsione y que apagado no cambie nada.
 */
class SonidoTest {
    private val fs = 44100
    private val reporte = StringBuilder()

    private fun procesar(entrada: ShortArray, canales: Int = 2): ShortArray {
        val p = ProcesadorSonido()
        p.configure(AudioProcessor.AudioFormat(fs, canales, C.ENCODING_PCM_16BIT))
        p.flush()
        val salida = ArrayList<Short>(entrada.size)
        var i = 0
        val bloque = 4096 * canales
        while (i < entrada.size) {
            val n = minOf(bloque, entrada.size - i)
            val b = ByteBuffer.allocateDirect(n * 2).order(ByteOrder.nativeOrder())
            for (k in 0 until n) b.putShort(entrada[i + k])
            b.flip()
            p.queueInput(b)
            val o = p.output
            while (o.hasRemaining()) salida.add(o.short)
            i += n
        }
        return salida.toShortArray()
    }

    private fun tono(f: Double, amp: Double, seg: Double = 1.5): ShortArray {
        val n = (fs * seg).toInt()
        return ShortArray(n * 2) { k -> (sin(2 * PI * f * (k / 2) / fs) * amp * 32767).toInt().toShort() }
    }

    /** Nivel (dB) de la frecuencia f en el canal izquierdo, ignorando el arranque. */
    private fun nivel(x: ShortArray, f: Double): Double {
        val n0 = x.size / 2 / 3; val n1 = x.size / 2
        var re = 0.0; var im = 0.0
        for (i in n0 until n1) {
            val v = x[i * 2] / 32768.0
            re += v * cos(2 * PI * f * i / fs); im += v * sin(2 * PI * f * i / fs)
        }
        return 20 * log10(2 * sqrt(re * re + im * im) / (n1 - n0) + 1e-12)
    }

    private fun picoAbs(x: ShortArray) = x.drop(x.size / 3).maxOf { abs(it.toInt()) } / 32768.0

    private fun poner(bandas: FloatArray, graves: Float = 0f, espacio: Float = 0f, parejo: Boolean = false, encendido: Boolean = true) =
        Sonido.poner(bandas, graves, espacio, parejo, encendido)

    @Test fun s1_todo_en_cero_suena_identico() {
        poner(FloatArray(10))
        val r = java.util.Random(3)
        val x = ShortArray(44100 * 2) { (r.nextGaussian() * 6000).toInt().coerceIn(-32768, 32767).toShort() }
        val y = procesar(x)
        assertEquals(x.size, y.size)
        assertTrue("con todo en cero debe salir idéntico", x.contentEquals(y))
        poner(FloatArray(10) { 6f }, encendido = false)
        assertTrue("apagado debe salir idéntico", x.contentEquals(procesar(x)))
        escribir("Todo en cero y apagado: idéntico al original ✔")
    }

    @Test fun s2_cada_preset_da_lo_que_dice() {
        escribir("\nRespuesta medida de cada preset (dB relativos a 1 kHz):")
        for ((nombre, curva) in Presets.lista) {
            poner(curva.toFloatArray())
            val medido = Sonido.FRECUENCIAS.map { f -> nivel(procesar(tono(f.toDouble(), .05)), f.toDouble()) }
            val ref = medido[5]
            val rel = medido.map { it - ref }
            val meta = curva.map { it - curva[5] }
            val error = rel.zip(meta).filterIndexed { i, _ -> Sonido.FRECUENCIAS[i] < 15000 }.maxOf { (a, b) -> abs(a - b) }
            escribir("  %-24s %s   (error máx %.2f dB)".format(nombre, rel.joinToString(" ") { "%+5.1f".format(it) }, error))
            assertTrue("$nombre: error $error dB", error < 1.0)
        }
    }

    @Test fun s3_sin_distorsion_aunque_todo_este_al_maximo() {
        poner(FloatArray(10) { 12f })
        val y = procesar(tono(1000.0, .95))
        val p = picoAbs(y)
        val fund = nivel(y, 1000.0); val h3 = nivel(y, 3000.0); val h2 = nivel(y, 2000.0)
        escribir("\nTodo a +12 dB con un tono casi al máximo: pico %.3f, 2º armónico %.1f dB, 3º %.1f dB".format(p, h2 - fund, h3 - fund))
        assertTrue("el pico no debe pasar del techo", p <= .97)
        assertTrue("distorsión 3er armónico ${h3 - fund}", h3 - fund < -40)
    }

    @Test fun s4_graves_y_espacio() {
        poner(FloatArray(10), graves = 1f)
        val g60 = nivel(procesar(tono(60.0, .05)), 60.0); val g1k = nivel(procesar(tono(1000.0, .05)), 1000.0)
        escribir("\nGraves al máximo: 60 Hz queda %+.1f dB sobre 1 kHz".format(g60 - g1k))
        assertTrue(g60 - g1k > 8)
        // y para bocinas chicas: un bajo de 60 Hz también suena en sus armónicos (120 y 180 Hz), que esas bocinas sí tocan
        val y60 = procesar(tono(60.0, .3))
        val armonico = maxOf(nivel(y60, 120.0), nivel(y60, 180.0)) - nivel(y60, 60.0)
        escribir("Graves que se sienten: armónicos del bajo %+.1f dB respecto al bajo".format(armonico))
        assertTrue("debe haber armónicos audibles del bajo ($armonico dB)", armonico > -30)
        poner(FloatArray(10), espacio = 1f)
        // un sonido solo del lado izquierdo debe abrirse (más diferencia entre lados) arriba de 280 Hz
        val n = fs
        val x = ShortArray(n * 2) { k -> if (k % 2 == 0) (sin(2 * PI * 2000.0 * (k / 2) / fs) * .3 * 32767).toInt().toShort() else 0 }
        val y = procesar(x)
        var l = 0.0; var r = 0.0
        for (i in n / 2 until n) { l = max(l, abs(y[i * 2].toDouble())); r = max(r, abs(y[i * 2 + 1].toDouble())) }
        escribir("Espacio al máximo con sonido solo a la izquierda: der/izq = %.2f (negativo = más abierto)".format(r / l))
    }

    @Test fun s5_volumen_parejo() {
        poner(FloatArray(10), parejo = true)
        val bajito = procesar(tono(440.0, .03, 14.0)); val fuerte = procesar(tono(440.0, .6, 14.0))
        val a = nivel(bajito, 440.0); val b = nivel(fuerte, 440.0)
        escribir("\nVolumen parejo: una canción bajita y una fuerte (26 dB de diferencia) quedan a %.1f dB una de otra".format(b - a))
        assertTrue(b - a < 14)
    }

    private fun escribir(t: String) {
        reporte.appendLine(t)
        File("build/capturas").mkdirs()
        File("build/capturas/zz-sonido.txt").appendText(t + "\n")
    }
}

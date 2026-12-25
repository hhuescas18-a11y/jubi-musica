package com.vidayretiroconh.jubimusica.data

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Afinador automático de la letra: escucha SOLO la voz del cantante (la que separó el karaoke con IA)
 * y acomoda cada línea y cada palabra justo cuando se canta. Sin internet y sin que tengas que hacer nada.
 *
 * 1) Corrige el desfase general (letras que van adelantadas o atrasadas).
 * 2) Cada línea se pega al momento en que de verdad empieza la voz.
 * 3) Las palabras se reparten por sílabas y se pegan a los golpes de voz de cada sílaba.
 */
object AfinadorLetra {
    private const val PASO_MS = 10            // una medición cada 10 ms

    /** Sílabas de una palabra en español (aproximación muy buena para repartir el tiempo). */
    fun silabas(palabra: String): Int {
        val w = palabra.lowercase().filter { it.isLetter() }
        if (w.isEmpty()) return 1
        val fuertes = "aeoáéóíú"
        val vocales = "aeiouáéíóúü"
        var n = 0
        var i = 0
        while (i < w.length) {
            if (w[i] in vocales) {
                n++
                var j = i + 1
                // diptongos: débil+fuerte, fuerte+débil o débil+débil se quedan juntos; fuerte+fuerte se separa (hiato)
                while (j < w.length && w[j] in vocales) {
                    val a = w[j - 1]; val b = w[j]
                    if (a in fuertes && b in fuertes) n++
                    j++
                }
                i = j
            } else i++
        }
        return max(1, n)
    }

    /** Energía de la voz cada 10 ms, leída del archivo de karaoke (canales 0 y 1 = voz). */
    fun envolvente(wav: File): FloatArray? = runCatching {
        RandomAccessFile(wav, "r").use { f ->
            val canales = 4
            val total = ((f.length() - 44) / 2 / canales).toInt()
            val porPaso = 44100 * PASO_MS / 1000
            val n = total / porPaso
            val env = FloatArray(n)
            val buf = ByteArray(porPaso * canales * 2)
            f.seek(44)
            for (k in 0 until n) {
                f.readFully(buf)
                val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
                var s = 0.0
                for (q in 0 until porPaso) {
                    val l = bb.short / 32768.0; val r = bb.short / 32768.0
                    bb.short; bb.short
                    val v = (l + r) * .5
                    s += v * v
                }
                env[k] = ln(1e-4 + sqrt(s / porPaso)).toFloat()
            }
            env
        }
    }.getOrNull()

    /**
     * Energía de la VOZ cada 10 ms, directo de la canción y SIN IA (tarda segundos, no minutos).
     *
     * Truco: en casi todas las grabaciones la voz va al CENTRO (igual en las dos bocinas) y en el rango de la voz
     * humana (≈ 250–3 800 Hz), mientras la mayoría de los instrumentos van más a los lados o en otras frecuencias.
     * Se compara, frecuencia por frecuencia, lo que es igual en los dos lados (centro) contra lo que es distinto
     * (lados) y solo se cuenta lo que sobra del centro. Con eso el afinador ya sabe cuándo entra el cantante.
     * [pcm] = estéreo intercalado a 44 100 Hz.
     */
    fun envolventeRapida(pcm: ShortArray): FloatArray {
        val nFft = 1024
        val salto = 44100 * PASO_MS / 1000            // 441 muestras = 10 ms
        val cuadros = pcm.size / 2
        val n = maxOf(0, (cuadros - nFft) / salto)
        val env = FloatArray(n)
        val fft = Fft(nFft)
        val ventana = FloatArray(nFft) { (0.5 - 0.5 * kotlin.math.cos(2 * Math.PI * it / nFft)).toFloat() }
        val re = FloatArray(nFft); val im = FloatArray(nFft)
        val k0 = 250 * nFft / 44100; val k1 = 3800 * nFft / 44100
        for (c in 0 until n) {
            val o = c * salto
            // el centro (M) va en la parte real y los lados (S) en la imaginaria: dos espectros con una sola FFT
            for (i in 0 until nFft) {
                val l = pcm[2 * (o + i)].toFloat(); val r = pcm[2 * (o + i) + 1].toFloat()
                re[i] = (l + r) * .5f * ventana[i]; im[i] = (l - r) * .5f * ventana[i]
            }
            fft.compleja(re, im)
            var e = 0.0
            for (k in k0..k1) {
                val j = nFft - k
                val mr = (re[k] + re[j]) * .5f; val mi = (im[k] - im[j]) * .5f      // espectro del centro
                val sr = (im[k] + im[j]) * .5f; val si = (re[j] - re[k]) * .5f      // espectro de los lados
                val m2 = mr * mr + mi * mi; val s2 = sr * sr + si * si
                val v = m2 - 1.6f * s2
                // las frecuencias del corazón de la voz (≈ 500–2 500 Hz) pesan más
                if (v > 0) e += v * (if (k in 12..58) 1.0 else .5)
            }
            env[c] = ln(1e-4 + sqrt(e) / (32768.0 * nFft * .25)).toFloat()
        }
        return env
    }

    /**
     * Devuelve la letra afinada con la voz. Si no está sincronizada o la voz casi no se oye, la deja igual.
     * [desfaseMaxMs] = cuánto puede corregir el desfase general.
     */
    fun afinar(letra: Letra, env: FloatArray, desfaseMaxMs: Int = 2000): Letra {
        if (!letra.sincronizada || letra.lineas.size < 3 || env.size < 300) return letra
        val n = env.size
        // umbral de "hay voz": entre el silencio y la voz fuerte de la canción
        val ordenada = env.sortedArray()
        val bajo = ordenada[(n * .15).toInt()]; val alto = ordenada[(n * .9).toInt()]
        if (alto - bajo < 1.2f) return letra   // casi no hay voz
        val umbral = bajo + (alto - bajo) * .38f
        val voz = BooleanArray(n) { env[it] > umbral }
        // golpes de voz (inicio de sílabas): cuánto sube la energía
        val sube = FloatArray(n)
        for (t in 3 until n) sube[t] = max(0f, env[t] - env[t - 3])
        // inicio de frase: hay voz ahora y casi no había en los 150 ms anteriores
        val inicioFrase = FloatArray(n)
        for (t in 15 until n - 5) {
            if (!voz[t]) continue
            var antes = 0; for (k in t - 15 until t) if (voz[k]) antes++
            var despues = 0; for (k in t until min(n, t + 15)) if (voz[k]) despues++
            if (antes <= 4 && despues >= 9) inicioFrase[t] = (1f - antes / 15f) * (despues / 15f) + sube[t] * .3f
        }
        fun cuadro(ms: Long) = (ms / PASO_MS).toInt()

        // 1) desfase general: dónde caen mejor TODOS los inicios de línea
        val inicios = letra.lineas.filter { it.texto.isNotBlank() }.map { cuadro(it.tiempoMs) }
        fun puntaje(off: Int): Float {
            var s = 0f
            for (c in inicios) {
                var m = 0f
                for (t in max(0, c + off - 12)..min(n - 1, c + off + 12)) m = max(m, inicioFrase[t])
                s += m
            }
            return s
        }
        val lim = desfaseMaxMs / PASO_MS
        var mejor = 0; var mejorP = puntaje(0)
        val base = mejorP
        var off = -lim
        while (off <= lim) { val p = puntaje(off); if (p > mejorP + 1e-4f) { mejorP = p; mejor = off }; off += 2 }
        if (mejorP < base * 1.12f + .5f) mejor = 0   // si no mejora claramente, no se mueve

        // 2) cada línea se pega al inicio real de la voz (±350 ms)
        val nuevas = ArrayList<LineaLetra>(letra.lineas.size)
        var minimo = 0
        val lineas = letra.lineas
        val tiemposLinea = IntArray(lineas.size)
        for ((i, l) in lineas.withIndex()) {
            var c = (cuadro(l.tiempoMs) + mejor).coerceIn(0, n - 1)
            if (l.texto.isNotBlank()) {
                var mejorT = -1; var mejorV = 0f
                for (t in max(minimo, c - 35)..min(n - 1, c + 35)) {
                    val v = inicioFrase[t] * (1f - abs(t - c) / 70f)
                    if (v > mejorV) { mejorV = v; mejorT = t }
                }
                if (mejorT >= 0 && mejorV > .25f) c = mejorT
            }
            c = max(c, minimo)
            tiemposLinea[i] = c
            minimo = c + 15
        }
        // 3) palabras: por sílabas, pegadas a los golpes de voz
        for ((i, l) in lineas.withIndex()) {
            val c0 = tiemposLinea[i]
            val sig = if (i + 1 < lineas.size) tiemposLinea[i + 1] else min(n - 1, c0 + 600)
            val trozos = l.texto.split(' ').filter { it.isNotBlank() }
            if (trozos.isEmpty() || l.texto.isBlank()) { nuevas += l.copy(tiempoMs = c0.toLong() * PASO_MS, palabras = emptyList()); continue }
            // la línea se canta mientras hay voz (no hasta la siguiente si hay un hueco instrumental)
            var fin = c0 + 20
            var silencio = 0
            for (t in c0 until sig) {
                if (voz[t]) { fin = t; silencio = 0 } else if (++silencio > 45 && t - c0 > 60) break
            }
            fin = (fin + 8).coerceAtMost(sig).coerceAtLeast(c0 + 10 * trozos.size)
            val pesos = trozos.map { silabas(it) + .35f }
            val total = pesos.sum()
            var acum = 0f
            var anterior = c0
            val palabras = trozos.mapIndexed { k, w ->
                val ideal = (c0 + (fin - c0) * acum / total).toInt()
                acum += pesos[k]
                var t = ideal
                if (k > 0) {
                    // el golpe de voz más fuerte cerca (±120 ms)
                    var mv = 0f
                    for (q in max(anterior + 8, ideal - 12)..min(fin - 4, ideal + 12)) {
                        val v = sube[q] * (1f - abs(q - ideal) / 24f)
                        if (v > mv) { mv = v; t = q }
                    }
                    if (mv < .15f) t = ideal
                } else t = c0
                t = max(t, anterior + if (k == 0) 0 else 8)
                anterior = t
                Palabra(t.toLong() * PASO_MS, w)
            }
            nuevas += l.copy(tiempoMs = c0.toLong() * PASO_MS, palabras = palabras)
        }
        return letra.copy(lineas = nuevas)
    }

    /**
     * Letra SIN tiempos → letra sincronizada, escuchando la voz: reparte las líneas sobre el tiempo
     * en que de verdad se canta (según sus sílabas) y pega cada una al inicio de frase más cercano.
     * Después se afina palabra por palabra.
     */
    fun sincronizarSimple(letra: Letra, env: FloatArray): Letra? {
        val n = env.size
        if (n < 500) return null
        val textos = letra.lineas.map { it.texto }
        if (textos.count { it.isNotBlank() } < 2) return null
        val ordenada = env.sortedArray()
        val bajo = ordenada[(n * .15).toInt()]; val alto = ordenada[(n * .9).toInt()]
        if (alto - bajo < 1.2f) return null
        val umbral = bajo + (alto - bajo) * .38f
        // voz con huecos cortos rellenados (una respiración no corta la frase)
        val voz = BooleanArray(n) { env[it] > umbral }
        var hueco = 0
        for (t in 0 until n) { if (voz[t]) { if (hueco in 1..24) for (k in t - hueco until t) voz[k] = true; hueco = 0 } else hueco++ }
        val inicios = (1 until n).filter { voz[it] && !voz[it - 1] }
        val acumulado = IntArray(n + 1)
        for (t in 0 until n) acumulado[t + 1] = acumulado[t] + if (voz[t]) 1 else 0
        val totalVoz = acumulado[n]
        if (totalVoz < 300) return null
        val silabas = textos.map { t -> if (t.isBlank()) 0 else t.split(' ').filter { it.isNotBlank() }.sumOf { silabas(it) } }
        val totalSil = silabas.sum().coerceAtLeast(1)
        var suma = 0
        var minimo = 0
        val tiempos = LongArray(textos.size)
        for ((i, t) in textos.withIndex()) {
            val meta = (totalVoz.toLong() * suma / totalSil).toInt()
            // el cuadro en que la voz acumulada llega a la meta
            var lo = 0; var hi = n
            while (lo < hi) { val m = (lo + hi) / 2; if (acumulado[m] < meta) lo = m + 1 else hi = m }
            var c = lo.coerceIn(0, n - 1)
            if (t.isNotBlank()) {
                val cerca = inicios.filter { it >= minimo && abs(it - c) <= 120 }.minByOrNull { abs(it - c) }
                if (cerca != null) c = cerca
            }
            c = max(c, minimo)
            tiempos[i] = c.toLong() * PASO_MS
            if (t.isNotBlank()) minimo = c + 30
            suma += silabas[i]
        }
        val sincronizada = Letra(textos.mapIndexed { i, t -> LineaLetra(tiempos[i], t) }, true)
        return afinar(sincronizada, env, desfaseMaxMs = 0)
    }
}

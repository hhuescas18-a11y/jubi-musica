package com.vidayretiroconh.jubimusica.data

import android.content.Context
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * El ADN de una canción: lo que la app estudia UNA vez de cada canción para que los efectos la «vivan».
 *
 * Rasgos de toda la canción: fuerza (violenta o suave), baile (pulso regular y bailable), batería, clímax y huella.
 * Pistas momento a momento (20 por segundo): golpes (cada bombo y tarola con su fuerza), platillos, bajo,
 * intensidad (responde casi al instante), voz (qué tan fuerte canta; se calcula con la IA del karaoke),
 * momento (para saber cuándo sube la canción), partes altas (para anticipar el coro) y silencios.
 *
 * Todo lo que se guarda mueve algo en pantalla: nada es adorno.
 */
class AdnCancion(
    val dur: Float,
    val fuerza: Float,
    val baile: Float,
    val bateria: Float,
    val climax: Float,
    val huella: Int,
    val golpesT: FloatArray, val golpesV: FloatArray,
    val platT: FloatArray, var platV: FloatArray,
    val bajo: ByteArray, val intensidad: ByteArray, val momento: ByteArray, val alto: ByteArray, val silencio: ByteArray,
    var voz: ByteArray?,
) {
    val semilla: Float get() = (huella.toLong() and 0xffffffffL).rem(10007L).toFloat() / 10007f

    /** Valor de una pista (0..1) en el segundo [t], interpolado. */
    fun pista(p: ByteArray?, t: Float): Float {
        if (p == null || p.isEmpty()) return 0f
        val x = (t * FPS).coerceIn(0f, (p.size - 1).toFloat())
        val i = x.toInt(); val f = x - i
        val a = (p[i].toInt() and 0xff) / 255f
        val b = (p[min(i + 1, p.size - 1)].toInt() and 0xff) / 255f
        return a + (b - a) * f
    }

    /** Último golpe antes de [t]: índice (o −1). Búsqueda binaria. */
    fun indiceGolpe(t: Float, ts: FloatArray = golpesT): Int {
        var lo = 0; var hi = ts.size - 1; var r = -1
        while (lo <= hi) { val m = (lo + hi) ushr 1; if (ts[m] <= t) { r = m; lo = m + 1 } else hi = m - 1 }
        return r
    }

    fun guardar(f: File) {
        f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, f.name + ".tmp")
        DataOutputStream(GZIPOutputStream(tmp.outputStream().buffered())).use { o ->
            o.writeInt(VERSION); o.writeFloat(dur); o.writeFloat(fuerza); o.writeFloat(baile); o.writeFloat(bateria); o.writeFloat(climax); o.writeInt(huella)
            fun fa(a: FloatArray) { o.writeInt(a.size); a.forEach { o.writeFloat(it) } }
            fun ba(a: ByteArray?) { o.writeInt(a?.size ?: -1); if (a != null) o.write(a) }
            fa(golpesT); fa(golpesV); fa(platT); fa(platV)
            ba(bajo); ba(intensidad); ba(momento); ba(alto); ba(silencio); ba(voz)
        }
        tmp.renameTo(f)
    }

    companion object {
        const val VERSION = 3
        const val FPS = 20f

        fun carpeta(ctx: Context) = File(ctx.filesDir, "adn").apply { mkdirs() }
        fun archivo(ctx: Context, id: String) = File(carpeta(ctx), id.hashCode().toUInt().toString(16) + "_" + id.length + ".adn")

        /** Solo revisa la cabecera: rápido para contar cientos de canciones. */
        fun valido(f: File): Boolean = f.exists() && runCatching {
            DataInputStream(GZIPInputStream(f.inputStream().buffered(64))).use { it.readInt() == VERSION }
        }.getOrDefault(false)

        fun leer(f: File): AdnCancion? = runCatching {
            if (!f.exists()) return null
            DataInputStream(GZIPInputStream(f.inputStream().buffered())).use { i ->
                if (i.readInt() != VERSION) return null
                val dur = i.readFloat(); val fu = i.readFloat(); val ba = i.readFloat(); val bat = i.readFloat(); val cl = i.readFloat(); val h = i.readInt()
                fun fa() = FloatArray(i.readInt()) { i.readFloat() }
                fun by(): ByteArray? { val n = i.readInt(); return if (n < 0) null else ByteArray(n).also { i.readFully(it) } }
                val gT = fa(); val gV = fa(); val pT = fa(); val pV = fa()
                AdnCancion(dur, fu, ba, bat, cl, h, gT, gV, pT, pV, by()!!, by()!!, by()!!, by()!!, by()!!, by())
            }
        }.getOrNull()
    }
}

/** Quién está sonando ahorita y su ADN (lo pone el ViewModel; lo leen los efectos en cada cuadro). */
object AdnActual {
    @Volatile var id: String? = null
    @Volatile var adn: AdnCancion? = null
    /** Posición de la canción en milisegundos (−1 si no se sabe). Se llama desde el hilo principal. */
    @Volatile var posicion: () -> Long = { -1L }
}

/**
 * Estudia una canción y saca su ADN. Recibe el sonido a 44 100 Hz estéreo (como lo decodifica el karaoke).
 * Trabaja cuadro por cuadro con muy poca memoria (no guarda el espectrograma completo).
 */
object EstudioAdn {
    private const val SR = 22050
    private const val N = 2048
    private const val H = 512
    private const val BINS = N / 2 + 1
    private const val FPS_A = SR.toFloat() / H
    private const val MED = 17   // tamaño de las medianas para separar lo que golpea de lo que se sostiene

    private fun c01(v: Float) = v.coerceIn(0f, 1f)

    /** Pasa de 44 100 Hz estéreo (16 bits) a 22 050 Hz mono, normalizado al pico. */
    fun aMono(pcm: ShortArray): FloatArray {
        val n = pcm.size / 4
        val x = FloatArray(n)
        var pico = 1e-9f
        for (i in 0 until n) {
            val k = i * 4
            val v = (pcm[k] + pcm[k + 1] + pcm[k + 2] + pcm[k + 3]) / (4f * 32768f)
            x[i] = v; pico = max(pico, abs(v))
        }
        for (i in 0 until n) x[i] /= pico
        return x
    }

    // ───────── FFT de 2048 (radix 2) ─────────
    private val rev = IntArray(N) { Integer.reverse(it) ushr (32 - 11) }
    private val cosT = FloatArray(N / 2) { cos(2 * PI * it / N).toFloat() }
    private val senT = FloatArray(N / 2) { -sin(2 * PI * it / N).toFloat() }
    private val hann = FloatArray(N) { (0.5 - 0.5 * cos(2 * PI * it / (N - 1))).toFloat() }
    private fun fft(re: FloatArray, im: FloatArray) {
        for (i in 0 until N) { val j = rev[i]; if (j > i) { var t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t } }
        var len = 2
        while (len <= N) {
            val paso = N / len; val mitad = len / 2
            var i = 0
            while (i < N) {
                for (k in 0 until mitad) {
                    val c = cosT[k * paso]; val s = senT[k * paso]
                    val a = i + k; val b = a + mitad
                    val tr = re[b] * c - im[b] * s; val ti = re[b] * s + im[b] * c
                    re[b] = re[a] - tr; im[b] = im[a] - ti; re[a] += tr; im[a] += ti
                }
                i += len
            }
            len = len shl 1
        }
    }
    private fun espectro(x: FloatArray, cuadro: Int, sal: FloatArray, re: FloatArray, im: FloatArray) {
        val o = cuadro * H
        for (i in 0 until N) { re[i] = x[o + i] * hann[i]; im[i] = 0f }
        fft(re, im)
        for (f in 0 until BINS) sal[f] = sqrt(re[f] * re[f] + im[f] * im[f]) + 1e-9f
    }

    private fun mediana(v: FloatArray, n: Int): Float {
        for (i in 1 until n) { val x = v[i]; var j = i - 1; while (j >= 0 && v[j] > x) { v[j + 1] = v[j]; j-- }; v[j + 1] = x }
        return v[n / 2]
    }
    private fun percentil(a: FloatArray, p: Float, filtro: BooleanArray? = null): Float {
        val v = if (filtro == null) a.copyOf() else a.filterIndexed { i, _ -> filtro[i] }.toFloatArray()
        if (v.isEmpty()) return 0f
        v.sort()
        val x = (p / 100f) * (v.size - 1); val i = x.toInt(); val f = x - i
        return v[i] + (v[min(i + 1, v.size - 1)] - v[i]) * f
    }
    private fun suavizar(a: FloatArray, ventana: Int): FloatArray {
        val w = max(1, ventana); val r = FloatArray(a.size); var s = 0.0; val h = w / 2
        // promedio móvil centrado (como uniform_filter1d, con orillas repetidas)
        fun at(i: Int) = a[i.coerceIn(0, a.size - 1)]
        for (i in -h until w - h) s += at(i)
        for (i in a.indices) { r[i] = (s / w).toFloat(); s += at(i + w - h) - at(i - h) }
        return r
    }
    private fun medianaMovil(a: FloatArray, ventana: Int): FloatArray {
        val r = FloatArray(a.size); val h = ventana / 2; val buf = FloatArray(ventana)
        for (i in a.indices) { var n = 0; for (k in i - h..i - h + ventana - 1) buf[n++] = a[k.coerceIn(0, a.size - 1)]; r[i] = mediana(buf, n) }
        return r
    }
    private fun maximoMovil(a: FloatArray, ventana: Int): FloatArray {
        val r = FloatArray(a.size); val h = ventana / 2
        for (i in a.indices) { var m = -Float.MAX_VALUE; for (k in max(0, i - h)..min(a.size - 1, i + h)) m = max(m, a[k]); r[i] = m }
        return r
    }
    private fun norm(x: FloatArray, lo: Float, hi: Float): FloatArray {
        val a = percentil(x, lo); val b = percentil(x, hi); val d = max(b - a, 1e-6f)
        return FloatArray(x.size) { c01((x[it] - a) / d) }
    }
    /** Sube y baja con la velocidad indicada (segundos), como un medidor de verdad. */
    private fun envolvente(x: FloatArray, sube: Float, baja: Float, fps: Float = FPS_A): FloatArray {
        val a = exp(-1f / (sube * fps)); val r = exp(-1f / (baja * fps)); var v = 0f
        return FloatArray(x.size) { i -> val xi = x[i]; v = if (xi > v) a * v + (1 - a) * xi else r * v + (1 - r) * xi; v }
    }
    private fun picos(flujo: FloatArray, separacion: Float, k: Float): Pair<IntArray, FloatArray> {
        val w = FPS_A.toInt()
        val med = medianaMovil(flujo, w)
        val dev = suavizar(FloatArray(flujo.size) { abs(flujo[it] - med[it]) }, w)
        val vent = (separacion * FPS_A).toInt() * 2 + 1
        val mx = maximoMovil(flujo, vent)
        val idx = ArrayList<Int>()
        for (i in flujo.indices) if (flujo[i] > med[i] + k * dev[i] && flujo[i] == mx[i] && flujo[i] > 0f) idx.add(i)
        return idx.toIntArray() to FloatArray(idx.size) { flujo[idx[it]] }
    }
    private fun aPista(x: FloatArray, fps: Float = FPS_A): ByteArray {
        val dur = x.size / fps; val n = max(1, (dur * AdnCancion.FPS).toInt())
        return ByteArray(n) { i ->
            val t = i / AdnCancion.FPS * fps
            val k = t.toInt().coerceIn(0, x.size - 1); val f = t - k
            val v = x[k] + (x[min(k + 1, x.size - 1)] - x[k]) * f
            (c01(v) * 255f + .5f).toInt().toByte()
        }
    }

    /** Estudio completo (sin la voz). Tarda unos segundos; llámalo fuera del hilo principal. */
    fun estudiar(pcm44: ShortArray, cancelado: () -> Boolean = { false }): AdnCancion? {
        val x = aMono(pcm44)
        val nc = (x.size - N) / H
        if (nc < FPS_A * 5) return null
        val f = FloatArray(BINS) { it * SR.toFloat() / N }
        fun b(a: Float) = (a / (SR.toFloat() / N)).toInt().coerceIn(0, BINS - 1)
        val b35 = b(35f); val b150 = b(150f); val b160 = b(160f); val b30 = b(30f); val b500 = b(500f); val b5000 = b(5000f)
        val b6500 = b(6500f); val b11000 = BINS - 1
        val re = FloatArray(N); val im = FloatArray(N)
        // 1ª pasada: el máximo del espectro (para la escala logarítmica que usa el ADN)
        var smax = 1e-9f
        val tmp = FloatArray(BINS)
        run { var k = 0; while (k < nc) { espectro(x, k, tmp, re, im); for (v in tmp) smax = max(smax, v); k += 1 } }
        if (cancelado()) return null
        // 2ª pasada, cuadro por cuadro con un anillo de 17 cuadros (mediana en el tiempo para separar la percusión)
        val anillo = Array(MED) { FloatArray(BINS) }
        val db = FloatArray(nc); val tot = FloatArray(nc); val plano = FloatArray(nc); val ataque = FloatArray(nc); val ataqueBajo = FloatArray(nc)
        val graves = FloatArray(nc); val centro = FloatArray(nc); val Lmed = FloatArray(nc); val bajoE = FloatArray(nc)
        val fBombo = FloatArray(nc); val fTarola = FloatArray(nc); val fPlat = FloatArray(nc); val perc = FloatArray(nc); val fPerc = FloatArray(nc)
        val Lprev = FloatArray(BINS); val Lpprev = FloatArray(BINS); var hayPrevP = false
        val Mp = FloatArray(BINS); val Lp = FloatArray(BINS)
        val bufT = FloatArray(MED); val bufF = FloatArray(MED)
        val mitad = MED / 2
        var listo = 0
        for (k in 0 until nc + mitad) {
            if (k < nc) {
                val S = anillo[k % MED]
                espectro(x, k, S, re, im)
                // rasgos que no necesitan esperar
                var pot = 0.0; var potG = 0.0; var cen = 0.0; var lsum = 0.0; var dsum = 0.0; var dlow = 0.0; var bajo = 0.0
                var logS = 0.0; var linS = 0.0
                for (i in 0 until BINS) {
                    val p = S[i] * S[i]; pot += p; cen += p * f[i]
                    if (i < b160) potG += p
                    if (i in b30 until b160) bajo += S[i]
                    val l = ln(1f + 30f * S[i] / smax)
                    lsum += l
                    val d = if (k > 0) max(0f, l - Lprev[i]) else 0f
                    dsum += d; if (i < b160) dlow += d
                    Lprev[i] = l
                    if (i in b500 until b5000) { logS += ln(S[i]); linS += S[i] }
                }
                val nm = (b5000 - b500).toDouble()
                tot[k] = pot.toFloat(); db[k] = (10 * log10(pot + 1e-12)).toFloat()
                graves[k] = (potG / (pot + 1e-12)).toFloat(); centro[k] = (cen / (pot + 1e-12)).toFloat()
                Lmed[k] = (lsum / BINS).toFloat(); ataque[k] = (dsum / BINS).toFloat(); ataqueBajo[k] = (dlow / max(1, b160)).toFloat()
                plano[k] = (exp(logS / nm) / (linS / nm + 1e-12)).toFloat()
                bajoE[k] = ln(1f + bajo.toFloat() * 5f)
            }
            // el cuadro del centro del anillo ya tiene sus 8 vecinos: se separa lo que golpea
            val j = k - mitad
            if (j >= 0 && j < nc) {
                val S = anillo[j % MED]
                var pP = 0.0; var pT = 0.0
                for (i in 0 until BINS) {
                    var n = 0
                    for (q in j - mitad..j + mitad) bufT[n++] = anillo[q.coerceIn(max(0, k - MED + 1), min(nc - 1, k)) % MED][i]
                    val hMed = mediana(bufT, n)
                    n = 0
                    for (q in i - mitad..i + mitad) bufF[n++] = S[q.coerceIn(0, BINS - 1)]
                    val pMed = mediana(bufF, n)
                    Mp[i] = if (pMed > hMed) S[i] else 0f
                    Lp[i] = ln(1f + Mp[i] * 10f)
                    if (i in b35 until b5000) { pP += (Mp[i] * Mp[i]).toDouble(); pT += (S[i] * S[i]).toDouble() }
                }
                var fb = 0f; var ft = 0f; var fp = 0f; var fpp = 0f
                if (hayPrevP) for (i in 0 until BINS) {
                    val d = max(0f, Lp[i] - Lpprev[i])
                    if (i in b35 until b150) fb += d
                    if (i in b150 until b5000) ft += d
                    if (i in b6500 until b11000) fp += d
                    if (i in b35 until b5000) fpp += d
                }
                fBombo[j] = fb; fTarola[j] = ft; fPlat[j] = fp; fPerc[j] = fpp
                perc[j] = (pP / (pT + 1e-9)).toFloat()
                System.arraycopy(Lp, 0, Lpprev, 0, BINS); hayPrevP = true
                listo++
            }
            if (k % 256 == 0 && cancelado()) return null
        }
        // ───────── golpes y platillos ─────────
        val nb = norm(fBombo, 50f, 99.5f); val nt = norm(fTarola, 50f, 99.5f)
        val golpeF = FloatArray(nc) { nb[it] * .6f + nt[it] * .4f }
        var (gi, gv) = picos(golpeF, .10f, 1.4f)
        val vecino = maximoMovil(golpeF, (2 * FPS_A).toInt())
        val clave = gi.indices.filter { gv[it] >= .45f * vecino[gi[it]] }
        gi = IntArray(clave.size) { gi[clave[it]] }; gv = FloatArray(clave.size) { gv[clave[it]] }
        val nitidez = percentil(fPerc, 95f) / max(percentil(fPerc, 50f), 1e-6f)
        val bateria = max((percentil(perc, 75f) - .15f) / .25f, (nitidez - 3f) / 3f).coerceIn(.15f, 1f)
        val p75 = max(percentil(gv, 75f), 1e-6f)
        val golpesV = FloatArray(gv.size) { (gv[it] / p75).coerceIn(0f, 1.25f) * bateria }
        val golpesT = FloatArray(gi.size) { gi[it] / FPS_A }
        val np = norm(fPlat, 50f, 99.5f)
        val (pi, pv) = picos(np, .06f, 1.2f)
        val p90 = max(percentil(pv, 90f), 1e-6f)
        val hayPlat = (percentil(norm(fPlat, 5f, 97f), 70f) * 2f).coerceIn(.3f, 1f)
        val platV = FloatArray(pv.size) { (pv[it] / p90).coerceIn(0f, 1.2f) * hayPlat }
        val platT = FloatArray(pi.size) { pi[it] / FPS_A }
        // ───────── bajo e intensidad ─────────
        val bajo = envolvente(norm(bajoE, 5f, 97f), .03f, .25f)
        val rmsDb = FloatArray(nc) { (20 * log10(sqrt(tot[it] / BINS) + 1e-6f)) }
        val intensidad = envolvente(norm(rmsDb, 8f, 98f), .08f, .30f)
        // ───────── rasgos de toda la canción (ADN v2) ─────────
        val p95 = percentil(db, 95f)
        val audible = BooleanArray(nc) { db[it] > p95 - 50f }
        val dureza = c01((percentil(plano, 50f, audible) - .45f) / .25f)
        val blk = (3 * FPS_A).toInt()
        val bloques = ArrayList<Float>()
        run { var s = 0.0; var n = 0; for (k in 0 until nc) if (audible[k]) { s += sqrt(tot[k].toDouble()); n++; if (n == blk) { bloques.add((20 * log10(s / n + 1e-9)).toFloat()); s = 0.0; n = 0 } } }
        val dinamica = if (bloques.size > 1) { val m = bloques.average(); sqrt(bloques.sumOf { (it - m) * (it - m) } / bloques.size).toFloat() } else 6f
        val parejo = c01((8f - dinamica) / 6f)
        var gS = 0.0; var aS = 0.0; var lS = 0.0; var nA = 0
        for (k in 0 until nc) if (audible[k]) { gS += graves[k]; aS += ataque[k]; lS += Lmed[k]; nA++ }
        val grav = c01(((gS / max(1, nA)).toFloat() - .15f) / .3f)
        val atq = c01(((aS / max(1e-9, lS)).toFloat() - .17f) / .1f)
        val fuerza = .40f * dureza + .25f * parejo + .20f * grav + .15f * atq
        // baile: qué tan regular es el ataque (autocorrelación, prefiriendo tempos comunes cerca de 115)
        fun normOnset(a: FloatArray): FloatArray { val s = suavizar(a, (FPS_A * 2).toInt()); return FloatArray(nc) { if (audible[it]) a[it] / (s[it] + 1e-6f) - 1f else 0f } }
        val o = normOnset(ataque); val ob = normOnset(ataqueBajo)
        val maxLag = (FPS_A * 60 / 55).toInt() * 2 + 2
        fun auto(a: FloatArray): FloatArray { val r = FloatArray(maxLag + 1); for (l in 0..maxLag) { var s = 0.0; for (i in 0 until nc - l) s += a[i] * a[i + l]; r[l] = s.toFloat() }; val z = r[0] + 1e-9f; for (l in r.indices) r[l] /= z; return r }
        val ac = auto(o); val acb = auto(ob)
        var li = 1; var mejor = -Float.MAX_VALUE
        for (l in 1 until (FPS_A * 60 / 55).toInt()) {
            val bpm = 60 * FPS_A / l
            val previa = exp(-.5f * (log2(bpm / 115f) / .55f).let { it * it })
            val p = ac[l] * previa + .5f * ac[min(l * 2, maxLag)] * previa
            if (p > mejor) { mejor = p; li = l }
        }
        val regular = ac[li]
        val pulsoBajo = max(acb[li], acb[max(1, li / 2)])
        val baile = c01((.55f * regular + .45f * pulsoBajo - .15f) / .5f)
        // mapa de momentos: qué tan arriba va la canción (para el clímax y para anticipar el coro)
        val v4 = (FPS_A * 4).toInt()
        fun z(a: FloatArray): FloatArray {
            val m = percentil(a, 50f, audible)
            var s = 0.0; var n = 0; for (k in 0 until nc) if (audible[k]) { s += (a[k] - m) * (a[k] - m).toDouble(); n++ }
            val d = sqrt(s / max(1, n)).toFloat() + 1e-6f
            return FloatArray(nc) { (a[it] - m) / d }
        }
        val zDb = z(suavizar(db, v4)); val zAt = z(suavizar(ataque, v4)); val zPl = z(suavizar(plano, v4)); val zGr = z(suavizar(graves, v4))
        val momento = FloatArray(nc) { c01(.5f + (.40f * zDb[it] + .25f * zAt[it] + .20f * zPl[it] + .15f * zGr[it]) / 4f) }
        val lento = suavizar(momento, (FPS_A * 10).toInt())
        var ic = 0; for (k in 0 until nc) if (lento[k] > lento[ic]) ic = k
        val climax = ic / FPS_A
        val p70 = percentil(momento, 70f, audible)
        val alto = suavizar(FloatArray(nc) { if (momento[it] > p70) 1f else 0f }, 129).let { a -> FloatArray(nc) { if (a[it] > .5f) 1f else 0f } }
        val silencio = FloatArray(nc) { if (audible[it]) 0f else 1f }
        val huella = (dureza * 10).toInt() * 31 * 31 * 31 + (grav * 10).toInt() * 31 * 31 + (regular * 10).toInt() * 31 + (dinamica).toInt() +
            (nc * 7919) xor (golpesT.size * 104729)
        return AdnCancion(
            dur = x.size / SR.toFloat(), fuerza = fuerza, baile = baile, bateria = bateria, climax = climax, huella = huella,
            golpesT = golpesT, golpesV = golpesV, platT = platT, platV = platV,
            bajo = aPista(bajo), intensidad = aPista(intensidad), momento = aPista(momento), alto = aPista(alto), silencio = aPista(silencio),
            voz = null,
        )
    }

    /**
     * Agrega la voz al ADN a partir de la energía de la voz (separada con la IA) y de toda la canción,
     * 43 cuadros por segundo (salto de 1024 a 44 100 Hz). También corrige los «platillos» que en realidad eran las «s» de la voz.
     */
    fun agregarVoz(adn: AdnCancion, voz: FloatArray, todo: FloatArray) {
        val n = min(voz.size, todo.size)
        if (n < 50) return
        val fps = 44100f / 1024f
        val dbv = FloatArray(n) { 10 * log10(voz[it] + 1e-9f) }
        val dbt = FloatArray(n) { 10 * log10(todo[it] + 1e-9f) }
        val p95t = percentil(dbt, 95f)
        val canta = FloatArray(n) { c01((dbv[it] - dbt[it] + 14f) / 8f) * c01((dbt[it] - (p95t - 35f)) / 6f) }
        val siCanta = BooleanArray(n) { canta[it] > .5f }
        val fv = FloatArray(n)
        if (siCanta.count { it } > 20) {
            val a = percentil(dbv, 15f, siCanta); val b = percentil(dbv, 99.5f, siCanta); val d = max(b - a, 1e-6f)
            for (i in 0 until n) fv[i] = Math.pow(c01((dbv[i] - a) / d).toDouble(), 1.5).toFloat()
        }
        val vz = FloatArray(n) { canta[it] * (.2f + .8f * fv[it]) }
        val env = envolvente(vz, .06f, .35f, fps)
        adn.voz = aPista(env, fps)
        // platillos: si los agudos solo salen cuando alguien canta, eran las «s»
        val vp = FloatArray(adn.platT.size) { adn.pista(adn.voz, adn.platT[it]) }
        val conVoz = vp.count { it >= .1f }; val sinVoz = vp.size - conVoz
        val fracCon = (0 until adn.voz!!.size).count { (adn.voz!![it].toInt() and 0xff) >= 26 }.toFloat() / max(1, adn.voz!!.size)
        if (conVoz > 20) {
            val r = (sinVoz / max(1f - fracCon, .05f)) / (conVoz / max(fracCon, .05f))
            if (r < .5f) adn.platV = FloatArray(adn.platV.size) { adn.platV[it] * (1f - .9f * c01(vp[it] * 3f)) }
        }
    }
}

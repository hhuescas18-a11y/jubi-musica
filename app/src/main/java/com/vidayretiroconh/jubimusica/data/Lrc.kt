package com.vidayretiroconh.jubimusica.data

/**
 * Formato LRC: cada línea lleva su tiempo, por ejemplo
 *   [01:23.45]Y aquí sigo esperando
 * Es el formato estándar de letras sincronizadas.
 */
object Lrc {
    private val marca = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val marcaPalabra = Regex("""<(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?>""")
    private val offsetTag = Regex("""\[offset:\s*([+-]?\d+)]""", RegexOption.IGNORE_CASE)

    fun leer(texto: String): Letra {
        val lineas = mutableListOf<LineaLetra>()
        var offset = 0L
        offsetTag.find(texto)?.let { offset = it.groupValues[1].toLongOrNull() ?: 0L }
        var algunaConTiempo = false
        for (crudo in texto.lines()) {
            val marcas = marca.findAll(crudo).toList()
            if (marcas.isEmpty()) continue
            algunaConTiempo = true
            val resto = crudo.substring(marcas.last().range.last + 1)
            // LRC mejorado: <mm:ss.xx> antes de cada palabra
            val palabras = mutableListOf<Palabra>()
            val tags = marcaPalabra.findAll(resto).toList()
            if (tags.isNotEmpty()) {
                tags.forEachIndexed { k, m ->
                    val fin = if (k + 1 < tags.size) tags[k + 1].range.first else resto.length
                    val txt = resto.substring(m.range.last + 1, fin).trim()
                    if (txt.isNotEmpty()) palabras += Palabra((aMs(m) - offset).coerceAtLeast(0), txt)
                }
            }
            val letra = if (tags.isNotEmpty()) palabras.joinToString(" ") { it.texto } else resto.trim()
            for (m in marcas) {
                val min = m.groupValues[1].toLong()
                val seg = m.groupValues[2].toLong()
                val frac = m.groupValues[3]
                val ms = when (frac.length) {
                    0 -> 0L
                    1 -> frac.toLong() * 100
                    2 -> frac.toLong() * 10
                    else -> frac.take(3).toLong()
                }
                // En LRC un offset positivo adelanta la letra
                val t = (min * 60_000 + seg * 1000 + ms - offset).coerceAtLeast(0)
                lineas += LineaLetra(t, letra, palabras)
            }
        }
        if (!algunaConTiempo) return simple(texto)
        return Letra(lineas.sortedBy { it.tiempoMs }, sincronizada = true)
    }

    private fun aMs(m: MatchResult): Long {
        val frac = m.groupValues[3]
        val ms = when (frac.length) { 0 -> 0L; 1 -> frac.toLong() * 100; 2 -> frac.toLong() * 10; else -> frac.take(3).toLong() }
        return m.groupValues[1].toLong() * 60_000 + m.groupValues[2].toLong() * 1000 + ms
    }

    /** Letra sin tiempos (se muestra completa, sin avanzar sola). */
    fun simple(texto: String): Letra =
        Letra(texto.lines().map { LineaLetra(0, it.trim()) }.dropWhile { it.texto.isEmpty() }, false)

    fun escribir(letra: Letra, titulo: String, artista: String): String = buildString {
        appendLine("[ti:$titulo]")
        appendLine("[ar:$artista]")
        appendLine("[by:Cocoteando ATM]")
        for (l in letra.lineas) {
            if (l.palabras.isEmpty()) appendLine("[${formato(l.tiempoMs)}]${l.texto}")
            else appendLine("[${formato(l.tiempoMs)}]" + l.palabras.joinToString(" ") { "<${formato(it.ms)}>${it.texto}" })
        }
    }

    fun formato(ms: Long): String {
        val m = ms / 60_000
        val s = (ms % 60_000) / 1000
        val c = (ms % 1000) / 10
        return "%02d:%02d.%02d".format(m, s, c)
    }

    /** Recorre toda la letra en el tiempo (para corregir si va adelantada o atrasada). */
    fun desplazar(letra: Letra, deltaMs: Long): Letra =
        letra.copy(lineas = letra.lineas.map { l ->
            l.copy(
                tiempoMs = (l.tiempoMs + deltaMs).coerceAtLeast(0),
                palabras = l.palabras.map { it.copy(ms = (it.ms + deltaMs).coerceAtLeast(0)) },
            )
        })
}

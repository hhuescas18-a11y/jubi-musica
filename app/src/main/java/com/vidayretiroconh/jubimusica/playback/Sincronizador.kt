package com.vidayretiroconh.jubimusica.playback

import kotlin.math.abs

/**
 * El director de orquesta de la fiesta (v10, rehecho desde cero).
 *
 * La idea es la de Horacio: NADA de estar corrigiendo a cada rato.
 *  1. Todos cargan la canción en PAUSA en el mismo punto.
 *  2. Se espera a que TODOS digan «listo».
 *  3. Se dispara «tocar» a cada uno en su instante exacto: a cada aparato se le manda antes según lo que
 *     ESE aparato tarda en arrancar (se aprende solo) y lo que tarda su bocina en sacar el sonido
 *     (ajuste fino o calibración con micrófono).
 *  4. A los pocos segundos se mide a cada uno con lecturas finas. Si alguno quedó fuera por más de
 *     unos milisegundos, SOLO ese se vuelve a preparar en pausa y se dispara otra vez en su instante
 *     (los demás ni se enteran). Lo que se midió se aprende para la siguiente canción.
 *
 * Ya no hay «velocidad suave»: en los aparatos reales no hacía caso y era la causa del vaivén.
 *
 * Un aparato que no se puede preparar en pausa (Roku) es el «líder»: arranca primero, se mide su reloj
 * y los demás se preparan y se disparan para caerle exacto.
 *
 * No toca red ni Android: solo hace cuentas (así se prueba con aparatos simulados).
 */
class Sincronizador {

    class Miembro(
        val id: String,
        /** Se puede cargar en pausa y brincar a un punto (Google, DLNA). La Roku no. */
        val puedePreparar: Boolean,
        /** Qué tan fina es la lectura de posición del aparato (ms). */
        val precisionMs: Int,
    ) {
        /** Ajuste fino (ms): lo que tarda su bocina en sacar el sonido. + = suena tarde → se le dispara antes. */
        @Volatile var ajusteMs: Long = 0
        /** Cuánto tarda en empezar a correr la canción después de mandarle «tocar» (se aprende). */
        var retrasoInicio = if (precisionMs >= 100) 700.0 else 120.0
        /** Lecturas desde el último arranque de este aparato. */
        internal val muestras = ArrayList<Muestra>()
        /** Reloj del celular cuando se le mandó «tocar» por última vez (para aprender). */
        internal var tocadoEn: Long = Long.MIN_VALUE / 2
        internal var aprendido = false
        /** Lo que de verdad ha tardado en arrancar las últimas veces (ms). */
        internal val observados = ArrayDeque<Double>()
        /** Cuántas veces se ha vuelto a disparar en esta canción (y cuándo fue la última). */
        var reintentos = 0
        internal var ultimoReintento = Long.MIN_VALUE / 2
        /** Error medido (ms): + = va adelantado. null = todavía no se sabe. */
        @Volatile var error: Double? = null
        @Volatile var sonando = false
        val lider: Boolean get() = !puedePreparar

        /** Qué tanto error se acepta como «juntos» para este aparato. */
        val tolerancia: Double get() = when {
            precisionMs >= 500 -> 1200.0
            precisionMs >= 100 -> 90.0
            else -> 12.0
        }
    }

    /** Una lectura: el aparato dijo [posMs]; la pregunta salió en [enviado] y la respuesta llegó en [recibido]. */
    data class Muestra(val posMs: Long, val enviado: Long, val recibido: Long) {
        val idaVuelta get() = (recibido - enviado).toDouble()
        /** Reloj del celular en que ESE aparato estaba en el segundo 0 de la canción (estimado). */
        val cero get() = (enviado + recibido) / 2.0 - posMs
    }

    sealed class Accion(val id: String) {
        /** Volver a preparar en pausa y disparar en su instante (solo ese aparato). */
        class Redisparar(id: String) : Accion(id)
    }

    val miembros = LinkedHashMap<String, Miembro>()

    /** Reloj del celular (ms) en que la canción estaba en 0 «para el oído». null = en pausa. */
    @Volatile var inicio: Long? = null
    /** Posición donde se pausó. */
    @Volatile var pausaEn: Long = 0
    /** Cuando hay líder: ya se fijó su reloj. */
    @Volatile var liderFijo = false

    fun lider(): Miembro? = miembros.values.firstOrNull { it.lider }

    /** Dónde debe ir la canción (para el oído) en el instante [t]. */
    fun esperada(t: Long): Long = inicio?.let { t - it } ?: pausaEn

    // ───────────────────────── arranques ─────────────────────────

    /**
     * Plan para arrancar a todos juntos desde [posMs]: regresa el instante en que se le manda «tocar» a cada uno.
     * [ahora] es cuando todos ya dijeron «listo»; [margen] el colchón para que el mensaje alcance a salir.
     */
    fun planArranque(posMs: Long, ahora: Long, margen: Long = 350): Map<String, Long> {
        val prep = miembros.values.filter { it.puedePreparar }
        // el que más tarda manda: todos se acomodan a él
        val necesita = prep.maxOfOrNull { it.retrasoInicio + it.ajusteMs.coerceAtLeast(0) } ?: 0.0
        val t = ahora + margen + necesita.toLong()          // instante en que la canción debe estar en posMs para el oído
        inicio = t - posMs
        liderFijo = false
        return prep.associate { m -> m.id to momentoTocar(m, t) }
    }

    /** Cuándo mandarle «tocar» para que su canción, preparada en [posMs], suene en el punto correcto en [t]. */
    private fun momentoTocar(m: Miembro, t: Long): Long {
        m.muestras.clear(); m.error = null; m.aprendido = false
        // su canción debe arrancar en t - ajuste (su bocina tarda «ajuste» en sacar el sonido)
        return (t - m.ajusteMs - m.retrasoInicio).toLong()
    }

    /** El aparato recibió «tocar» en [en] (para aprender cuánto tarda en arrancar). */
    fun tocado(id: String, en: Long) { miembros[id]?.tocadoEn = en }

    /**
     * Para volver a disparar SOLO a un aparato: a qué punto prepararlo (en pausa) y cuándo mandarle «tocar».
     * [ahora] es el reloj actual; [colchon] lo que se le da para brincar y quedar listo.
     */
    fun planRedisparo(id: String, ahora: Long, colchon: Long = 1600): Pair<Long, Long>? {
        val m = miembros[id] ?: return null
        val i0 = inicio ?: return null
        val sale = ahora + colchon                                   // su canción debe arrancar aquí…
        val pos = sale - i0 + m.ajusteMs                             // …y en este punto (lo que «debe decir» en ese instante)
        if (pos < 0) return null
        m.muestras.clear(); m.error = null; m.aprendido = false
        return pos to (sale - m.retrasoInicio).toLong()
    }

    /** Pausa a todos: se guarda dónde iba. */
    fun pausar(ahora: Long) { pausaEn = esperada(ahora).coerceAtLeast(0); inicio = null; miembros.values.forEach { it.muestras.clear(); it.error = null } }

    /** Se reinicia el conteo de reintentos (canción nueva). */
    fun cancionNueva() { miembros.values.forEach { it.reintentos = 0; it.muestras.clear(); it.error = null; it.aprendido = false } }

    // ───────────────────────── lecturas ─────────────────────────

    /**
     * Estimación robusta del «cero» del aparato con sus lecturas: solo cuentan las de ida y vuelta rápida
     * (las lentas traen la hora corrida) y de esas se toma la mediana.
     */
    internal fun ceroEstimado(m: Miembro): Double? = ceroDe(m.muestras, temprano = m.lider)

    companion object {
        /**
         * El «cero» (reloj del celular en que la canción estaba en 0) a partir de varias lecturas.
         * [temprano]: para aparatos que a veces contestan con una posición vieja (Roku).
         */
        fun ceroDe(muestras: List<Muestra>, temprano: Boolean): Double? {
            if (muestras.size < 3) return null
            val mejor = muestras.minOf { it.idaVuelta }
            val buenas = muestras.filter { it.idaVuelta <= mejor + 10 }.map { it.cero }.sorted()
            if (buenas.size < 2) return null
            return if (temprano) buenas[(buenas.size - 1) / 4] else buenas[buenas.size / 2]
        }
    }

    /**
     * Llega una lectura de un aparato. Regresa lo que hay que hacer (casi siempre: nada).
     * [enviado]/[recibido]: cuándo salió la pregunta y cuándo llegó la respuesta (reloj del celular).
     */
    fun lectura(id: String, posMs: Long, enviado: Long, recibido: Long, sonando: Boolean): List<Accion> {
        val m = miembros[id] ?: return emptyList()
        m.sonando = sonando
        if (!sonando || posMs <= 0) return emptyList()
        if (recibido - enviado > 400) return emptyList()            // respuesta muy lenta: no sirve para medir
        m.muestras.add(Muestra(posMs, enviado, recibido))
        while (m.muestras.size > 12) m.muestras.removeAt(0)

        // ── el líder define el reloj de la casa (no se le corrige: los demás lo siguen) ──
        if (m.lider) {
            val z = ceroEstimado(m) ?: return emptyList()
            val nuevo = (z + m.ajusteMs).toLong()          // su bocina tarda «ajuste»: para el oído arrancó después
            val i0 = inicio
            m.error = 0.0
            if (liderFijo && i0 != null && abs(nuevo - i0) > 250) {
                // la tele brincó o la pausaron con su control: se vuelve a medir desde cero
                val ultima = m.muestras.last(); m.muestras.clear(); m.muestras.add(ultima)
                liderFijo = false
                return emptyList()
            }
            if (!liderFijo) {
                inicio = nuevo
                if (m.muestras.size >= 5) {
                    liderFijo = true
                    // ya se sabe su reloj: los demás se preparan y se disparan para caerle exacto
                    return miembros.values.filter { !it.lider }.map { Accion.Redisparar(it.id) }
                }
            }
            return emptyList()
        }

        val i0 = inicio ?: return emptyList()
        val lid = lider()
        if (lid != null && !liderFijo) return emptyList()
        val z = ceroEstimado(m) ?: return emptyList()
        // error = dónde va menos dónde debería ir (contando su bocina): + = adelantado
        val err = (i0 - m.ajusteMs) - z
        m.error = err

        // ── se aprende cuánto tarda en arrancar (solo con la primera medición después de un «tocar») ──
        if (!m.aprendido && m.muestras.size >= 4) {
            m.aprendido = true
            // adelantado = arrancó antes = tardó menos de lo que creíamos
            if (abs(err) < 2500) {
                m.observados.addLast(m.retrasoInicio - err); while (m.observados.size > 9) m.observados.removeFirst()
                // el Wi-Fi a veces retrasa un mensaje (nunca lo adelanta): lo normal es el lado rápido
                val o = m.observados.sorted()
                m.retrasoInicio = o[o.size / 4].coerceIn(0.0, 4000.0)
            }
        }
        // si se salió: se vuelve a disparar (hasta 6 seguidas; después, una cada 12 s para no estar callándolo)
        if (m.muestras.size >= 4 && abs(err) > m.tolerancia && m.puedePreparar && (m.reintentos < 6 || recibido - m.ultimoReintento > 12_000)) {
            m.reintentos++; m.ultimoReintento = recibido
            return listOf(Accion.Redisparar(id))
        }
        return emptyList()
    }

    /** ¿Ya están todos juntos? */
    fun todosJuntos(): Boolean = miembros.values.all { m -> m.lider || (m.error?.let { abs(it) <= m.tolerancia } ?: false) }
}

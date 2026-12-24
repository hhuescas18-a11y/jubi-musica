package com.vidayretiroconh.jubimusica.playback

import kotlin.math.abs

/**
 * El director de orquesta de la fiesta: lleva UN reloj para toda la casa y decide cómo corregir
 * a cada aparato para que todos suenen en el mismo instante.
 *
 * - Con errores chicos, el aparato toca un poquito más rápido o más lento (hasta ±4 %) unos segundos:
 *   se empareja sin que se oiga ningún brinco.
 * - Con errores grandes, brinca al lugar exacto, calculando cuánto tarda ESE aparato en volver a sonar
 *   (lo aprende solo con cada brinco).
 * - Un aparato que no puede brincar (Roku) se vuelve el «líder»: los demás lo siguen a él.
 * - El «ajuste fino» de cada aparato compensa lo que tarda su bocina en sacar el sonido.
 *
 * No toca red ni Android: solo hace cuentas (así se prueba con aparatos simulados).
 */
class Sincronizador {

    class Miembro(
        val id: String,
        val puedeBrincar: Boolean,
        var puedeVelocidad: Boolean,
        /** Qué tan fina es la lectura de posición del aparato (ms). */
        val precisionMs: Int,
    ) {
        /** Ajuste fino (ms): positivo = esa bocina suena con retraso, se le adelanta la canción. */
        @Volatile var ajusteMs: Long = 0
        /** Cuánto tarda en volver a sonar después de brincar (se aprende). */
        var retrasoBrinco = 220.0
        /** Cuánto tarda en empezar a sonar después de «tocar» (se aprende). */
        var retrasoInicio = 150.0
        var velocidad = 1.0
        internal val errores = ArrayDeque<Double>()
        internal var brincoEn = Long.MIN_VALUE / 2
        internal var brincoPendiente = false
        /** Último error filtrado (ms): + = va adelantado. null = todavía no se sabe. */
        @Volatile var error: Double? = null
        @Volatile var sonando = false
        val lider: Boolean get() = !puedeBrincar
    }

    sealed class Accion(val id: String) {
        class Brincar(id: String, val posMs: Long) : Accion(id)
        class Velocidad(id: String, val v: Double) : Accion(id)
    }

    val miembros = LinkedHashMap<String, Miembro>()

    /** Reloj del celular (ms) cuando la canción estaba en 0. null = en pausa. */
    @Volatile var inicio: Long? = null
    /** Posición donde se pausó. */
    @Volatile var pausaEn: Long = 0
    private val lecturasLider = ArrayDeque<Double>()

    fun lider(): Miembro? = miembros.values.firstOrNull { it.lider }

    /** Dónde debe ir la canción (para el oído) en el instante [t]. */
    fun esperada(t: Long): Long = inicio?.let { t - it } ?: pausaEn

    /** Lo que debe decir ESE aparato en [t] para que suene a tiempo. */
    private fun objetivo(m: Miembro, t: Long): Long = esperada(t) + m.ajusteMs

    fun arrancar(posMs: Long, ahora: Long, enMs: Long = 0) {
        inicio = ahora + enMs - posMs
        lecturasLider.clear()
        miembros.values.forEach { it.errores.clear(); it.error = null; it.velocidad = 1.0; it.brincoPendiente = false }
    }

    fun pausar(ahora: Long) { pausaEn = esperada(ahora); inicio = null }

    /** Para mandar un brinco a todos: a qué posición debe ir cada uno (si el mensaje sale en [ahora]). */
    fun destinoBrinco(m: Miembro, ahora: Long): Long {
        m.brincoEn = ahora; m.brincoPendiente = true; m.errores.clear()
        return objetivo(m, ahora + m.retrasoBrinco.toLong()).coerceAtLeast(0)
    }

    /**
     * Llega una lectura de un aparato: [posMs] era cierta en [medidoEn] (reloj del celular).
     * Regresa lo que hay que hacer para corregirlo.
     */
    fun lectura(id: String, posMs: Long, medidoEn: Long, sonando: Boolean): List<Accion> {
        val m = miembros[id] ?: return emptyList()
        m.sonando = sonando
        val i0 = inicio ?: return emptyList()
        if (!sonando) return emptyList()

        // ── el líder define el reloj de la casa ──
        if (m.lider) {
            val t0 = (medidoEn - posMs + m.ajusteMs).toDouble()
            lecturasLider.addLast(t0); while (lecturasLider.size > 5) lecturasLider.removeFirst()
            val med = lecturasLider.sorted()[lecturasLider.size / 2]
            // se mueve el reloj despacito (salvo un salto grande: canción nueva o pausa)
            inicio = if (abs(med - i0) > 400) med.toLong() else (i0 + (med - i0) * .35).toLong()
            m.error = 0.0
            return emptyList()
        }

        val err = (posMs - objetivo(m, medidoEn)).toDouble()

        // ── justo después de un brinco: se aprende cuánto tardó este aparato ──
        if (m.brincoPendiente) {
            if (medidoEn < m.brincoEn + m.retrasoBrinco + 150) return emptyList()
            m.brincoPendiente = false
            // error negativo = llegó tarde: tarda más de lo que creíamos
            if (abs(err) < 1500) m.retrasoBrinco = (m.retrasoBrinco - err * .7).coerceIn(30.0, 3000.0)
            m.errores.clear()
        }

        m.errores.addLast(err); while (m.errores.size > 5) m.errores.removeFirst()
        val ult = m.errores.toList().takeLast(3).sorted()
        val f = ult[ult.size / 2]
        m.error = f

        val umbralBrinco = when {
            m.precisionMs >= 500 -> 1500.0       // teles que solo dicen segundos
            m.puedeVelocidad -> 350.0             // con velocidad, los brincos solo para errores grandes
            else -> maxOf(45.0, m.precisionMs * 1.5)
        }
        val acciones = ArrayList<Accion>()
        if (abs(f) > umbralBrinco && m.puedeBrincar && medidoEn - m.brincoEn > 2500) {
            if (m.velocidad != 1.0) { m.velocidad = 1.0; acciones += Accion.Velocidad(id, 1.0) }
            acciones += Accion.Brincar(id, destinoBrinco(m, medidoEn + 30))
            return acciones
        }
        if (m.puedeVelocidad) {
            // corrige el error en unos 2.5 segundos, sin pasarse de ±4 %
            val v = if (abs(f) < 5) 1.0 else (1.0 - (f / 2500.0)).coerceIn(.96, 1.04)
            val redondo = Math.round(v * 400) / 400.0          // pasos de 0.25 %
            if (redondo != m.velocidad) { m.velocidad = redondo; acciones += Accion.Velocidad(id, redondo) }
        }
        return acciones
    }
}

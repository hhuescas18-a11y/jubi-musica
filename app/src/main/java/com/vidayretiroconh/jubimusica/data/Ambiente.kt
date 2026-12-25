package com.vidayretiroconh.jubimusica.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * «Ambiente vivo»: los colores de la app cambian solos con la hora del día.
 * Todo se calcula con el reloj del celular: no usa internet ni ubicación.
 */

/** Un tema de colores: el cielo de arriba (3 tonos), el color de acento y los colores del neón. */
data class Paleta(
    val id: String,
    val nombre: String,
    val emoji: String,
    val cielo: List<Long>,      // 3 colores: arriba, en medio, abajo
    val acento: Long,
    val neon: List<Long>,       // 1 a 4 colores
    val propia: Boolean = false,
    val grupo: String = "Mis temas",
) {
    fun aJson(): JSONObject = JSONObject().put("id", id).put("nombre", nombre).put("emoji", emoji)
        .put("cielo", JSONArray(cielo)).put("acento", acento).put("neon", JSONArray(neon))

    companion object {
        fun deJson(o: JSONObject): Paleta? = runCatching {
            fun lista(n: String) = o.getJSONArray(n).let { a -> List(a.length()) { a.getLong(it) } }
            Paleta(o.getString("id"), o.getString("nombre"), o.optString("emoji", "🎨"), lista("cielo").take(3), o.getLong("acento"), lista("neon").take(4), propia = true)
                .takeIf { it.cielo.size == 3 && it.neon.isNotEmpty() }
        }.getOrNull()
    }
}

enum class Momento(val nombre: String, val emoji: String) { MANANA("Mañana", "🌤️"), TARDE("Tarde", "🌇"), NOCHE("Noche", "🌃") }

/** HORARIO: con las horas que tú pones. SOL: con la salida y puesta del sol. FIJO: un solo tema todo el día. */
enum class ModoAmbiente { HORARIO, SOL, FIJO }

/** Contorno de las carpetas. */
enum class Neon { APAGADO, AMBIENTE, UN_COLOR, VARIOS }

data class Ciudad(val nombre: String, val lat: Double, val lon: Double)

object Ambiente {
    /** Grupos para encontrar rápido tu estilo. */
    val grupos = listOf("Fiesteros", "Suavecitos", "Con carácter", "Mexicanísimos", "Clásicos")

    private fun p(grupo: String, id: String, nombre: String, emoji: String, c1: Long, c2: Long, c3: Long, ac: Long, vararg neon: Long) =
        Paleta(id, nombre, emoji, listOf(c1, c2, c3), ac, neon.toList(), grupo = grupo)

    /** Temas listos, con el desmadre del logo y para todos los gustos. */
    val presets: List<Paleta> = listOf(
        // ── Fiesteros ──
        p("Fiesteros", "rosa_fiesta", "Rosa Fiesta", "🌸", 0xFFC2207E, 0xFFE45BAE, 0xFFB08AE6, 0xFFFF7AC0, 0xFFFF3FA4, 0xFF7E9CF2, 0xFFFFE45C),
        p("Fiesteros", "coco_loco", "Coco Loco", "🥥", 0xFF13867B, 0xFF3FC2B5, 0xFFF2C14E, 0xFF5FD3C9, 0xFF3FFFE0, 0xFFFFE14C, 0xFFFF6FB0),
        p("Fiesteros", "antro", "Antro Hasta Abajo", "🪩", 0xFF1A0033, 0xFF5B00A8, 0xFF00B8E0, 0xFF00E5FF, 0xFF00F0FF, 0xFFFF00C8, 0xFF7CFF00),
        p("Fiesteros", "tropical", "Tropicalísimo", "🌴", 0xFF0F8A4E, 0xFFE0A100, 0xFFFF5E3A, 0xFFFFC93C, 0xFF3BFF8A, 0xFFFFE23C, 0xFFFF5E3A),
        p("Fiesteros", "michelada", "Michelada Bien Escarchada", "🍺", 0xFF8A1A10, 0xFFD9481E, 0xFFF2B33D, 0xFFFFB347, 0xFFFF4A2E, 0xFFFFD84A, 0xFF9BFF4A),
        p("Fiesteros", "playa", "Playa Sin Regreso", "🏖️", 0xFF0077B6, 0xFF00B4D8, 0xFF90E0EF, 0xFF4CC9F0, 0xFF3FD6FF, 0xFFFFE48A, 0xFF3FFFB2),
        p("Fiesteros", "noche_neon", "Noche Neón", "🌙", 0xFF0B1646, 0xFF3B1D6E, 0xFF7A2A86, 0xFFB48CFF, 0xFFB04CFF, 0xFF3FE0FF, 0xFFFF3FD0),
        // ── Suavecitos ──
        p("Suavecitos", "algodon", "Algodón de Azúcar", "🍭", 0xFFE36FB8, 0xFFA98BEA, 0xFF7FCFEA, 0xFFFFB3E1, 0xFFFF7AD9, 0xFFA98BFF, 0xFF7FE9FF),
        p("Suavecitos", "fresa_crema", "Fresas con Crema", "🍓", 0xFFB8264A, 0xFFF06A8A, 0xFFF7C6CF, 0xFFFF8FA8, 0xFFFF4D7A, 0xFFFFE0E8, 0xFFFF9AC2),
        p("Suavecitos", "bugambilia", "Bugambilia", "💮", 0xFF7A1257, 0xFFC0308F, 0xFFE58BC9, 0xFFF07AC8, 0xFFFF3FC0, 0xFFFFB0E6, 0xFF9B6BFF),
        p("Suavecitos", "lavanda", "Lavanda Chula", "💜", 0xFF4B2A85, 0xFF8A6AD6, 0xFFC9B6F2, 0xFFB79CFF, 0xFFA77BFF, 0xFFE2D4FF, 0xFF7FD8FF),
        p("Suavecitos", "durazno", "Durazno Bonito", "🍑", 0xFFC2554A, 0xFFF29479, 0xFFFAD2B4, 0xFFFFA98A, 0xFFFF8A6A, 0xFFFFD9B8, 0xFFFF6FA0),
        p("Suavecitos", "sirena", "Sirena del Pacífico", "🧜", 0xFF0A4D68, 0xFF088395, 0xFF8E6BD6, 0xFF4FE3D0, 0xFF3FF2DA, 0xFFB98CFF, 0xFF6FB8FF),
        // ── Con carácter ──
        p("Con carácter", "troca", "Troca Negra", "🛻", 0xFF0A0A0C, 0xFF26272C, 0xFF8C1C1C, 0xFFE0383E, 0xFFFF2E3A, 0xFFD8DCE3, 0xFFFF2E3A),
        p("Con carácter", "gallo", "Gallo de Pelea", "🐓", 0xFF3A0A0A, 0xFF9E1B1B, 0xFFD4A23A, 0xFFE8B23F, 0xFFFF3B2E, 0xFFFFC93F, 0xFFFF7A1A),
        p("Con carácter", "tequila", "Tequila Reposado", "🥃", 0xFF2A1A0C, 0xFF7A4A1E, 0xFFC98A3A, 0xFFE0A050, 0xFFFFB04A, 0xFFFFE0A0, 0xFFC97A2A),
        p("Con carácter", "corrido_verde", "Corrido Verde", "💵", 0xFF06281A, 0xFF0F5A36, 0xFFB8963E, 0xFF4FC27A, 0xFF2EFF7A, 0xFFFFD34E, 0xFF2EFF7A),
        p("Con carácter", "acero", "Acero Puro", "🔩", 0xFF0E141B, 0xFF2C3E50, 0xFF7F8C9A, 0xFF8FB3D9, 0xFF6FC8FF, 0xFFE3EAF2, 0xFF3F8CFF),
        p("Con carácter", "llanero", "Futbolito Llanero", "⚽", 0xFF0B3D1E, 0xFF1F7A3A, 0xFF7BC96F, 0xFF7BD389, 0xFF4CFF7A, 0xFFFFFFFF, 0xFF4CFF7A),
        p("Con carácter", "medianoche", "Medianoche", "🌌", 0xFF020617, 0xFF0B1F4D, 0xFF1E3A8A, 0xFF7AA2FF, 0xFF5B8CFF, 0xFF9D7BFF, 0xFF3FE0FF),
        p("Con carácter", "fuego", "Fuego Cruzado", "🔥", 0xFF5A0F0A, 0xFFC2410C, 0xFFF59E0B, 0xFFFF8A3D, 0xFFFF4D1A, 0xFFFFB21A, 0xFFFF2E6A),
        // ── Mexicanísimos ──
        p("Mexicanísimos", "mariachi", "Mariachi Loco", "🎺", 0xFF7A0E1E, 0xFFC2263A, 0xFFE0B04A, 0xFFE8B84A, 0xFFFF3550, 0xFFFFD24A, 0xFF35E07A),
        p("Mexicanísimos", "chamoyada", "Chamoyada", "🍧", 0xFF8C0E2A, 0xFFE0304E, 0xFFFF9A3D, 0xFFFF6A5A, 0xFFFF2E5A, 0xFFFFA83D, 0xFFFF4DD2),
        p("Mexicanísimos", "cempasuchil", "Cempasúchil", "🏵️", 0xFF3D1460, 0xFFE0651A, 0xFFFFB21E, 0xFFFFA628, 0xFFFF8C1A, 0xFFFFD21E, 0xFFB05CFF),
        p("Mexicanísimos", "papel_picado", "Papel Picado", "🎊", 0xFFE0307A, 0xFF2EA8E0, 0xFFF2C12E, 0xFFFF6FB0, 0xFFFF3F8E, 0xFF3FD0FF, 0xFFFFE04A, 0xFF5CFF8A),
        p("Mexicanísimos", "taqueria", "Taquería 24 Horas", "🌮", 0xFF4A1A08, 0xFFB8461A, 0xFF5E9E2E, 0xFFF2A33A, 0xFFFF7A1A, 0xFF8CFF3A, 0xFFFFE04A),
        p("Mexicanísimos", "atardecer", "Atardecer Tapatío", "🌅", 0xFFE8414F, 0xFFFF7A3D, 0xFFFFB347, 0xFFFFA04D, 0xFFFF5A3D, 0xFFFFD34E, 0xFFFF3F8E),
        // ── Clásicos ──
        p("Clásicos", "dorado_jubi", "Dorado Jubi", "👑", 0xFF3A2A12, 0xFF8A6A2E, 0xFFC9A55E, 0xFFDFBE7A, 0xFFFFD27A, 0xFFFFF1B8, 0xFFC99A3E),
        p("Clásicos", "blanco_negro", "Blanco y Negro de Gala", "🎩", 0xFF101010, 0xFF3A3A3A, 0xFF9A9A9A, 0xFFE8E8E8, 0xFFFFFFFF, 0xFFB8B8B8),
    )

    val ciudades: List<Ciudad> = listOf(
        Ciudad("Guadalajara", 20.67, -103.35), Ciudad("Colima", 19.24, -103.72), Ciudad("Manzanillo", 19.05, -104.31),
        Ciudad("Puerto Vallarta", 20.65, -105.23), Ciudad("Ciudad de México", 19.43, -99.13), Ciudad("Monterrey", 25.69, -100.32),
        Ciudad("Tijuana", 32.51, -117.04), Ciudad("Cancún", 21.16, -86.85), Ciudad("Mérida", 20.97, -89.62),
        Ciudad("Puebla", 19.04, -98.20), Ciudad("León", 21.12, -101.68), Ciudad("Querétaro", 20.59, -100.39),
        Ciudad("Aguascalientes", 21.88, -102.29), Ciudad("Morelia", 19.70, -101.19), Ciudad("San Luis Potosí", 22.15, -100.98),
        Ciudad("Culiacán", 24.80, -107.39), Ciudad("Mazatlán", 23.25, -106.41), Ciudad("Hermosillo", 29.07, -110.96),
        Ciudad("Chihuahua", 28.63, -106.07), Ciudad("Oaxaca", 17.07, -96.72), Ciudad("Veracruz", 19.17, -96.13),
        Ciudad("Acapulco", 16.85, -99.82), Ciudad("Tepic", 21.50, -104.89), Ciudad("Zacatecas", 22.77, -102.58),
        Ciudad("Los Ángeles", 34.05, -118.24), Ciudad("Chicago", 41.88, -87.63), Ciudad("Houston", 29.76, -95.37),
    )

    fun ciudad(nombre: String) = ciudades.firstOrNull { it.nombre == nombre } ?: ciudades[0]

    fun todas(a: Ajustes): List<Paleta> = presets + a.temasPropios
    fun paleta(a: Ajustes, id: String): Paleta = todas(a).firstOrNull { it.id == id } ?: presets[0]

    // ───────── Mezcla de colores (sirve igual en la app y en los widgets) ─────────
    fun mezclar(c1: Long, c2: Long, t: Float): Long {
        val k = t.coerceIn(0f, 1f)
        fun canal(c: Long, s: Int) = ((c shr s) and 0xFF).toInt()
        fun mix(s: Int) = (canal(c1, s) + (canal(c2, s) - canal(c1, s)) * k).roundToInt().coerceIn(0, 255).toLong()
        return (mix(24) shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    private fun mezclarListas(a: List<Long>, b: List<Long>, t: Float): List<Long> {
        val n = maxOf(a.size, b.size)
        return List(n) { mezclar(a[it % a.size], b[it % b.size], t) }
    }

    fun mezclar(a: Paleta, b: Paleta, t: Float): Paleta = when {
        t <= 0f -> a
        t >= 1f -> b
        else -> Paleta("mezcla", "${a.nombre} → ${b.nombre}", a.emoji, mezclarListas(a.cielo, b.cielo, t), mezclar(a.acento, b.acento, t), mezclarListas(a.neon, b.neon, t))
    }

    // ───────── El sol (fórmula astronómica, sin internet) ─────────
    /** Minutos desde la medianoche local en que sale y se mete el sol ese día. */
    fun sol(ciudad: Ciudad, cal: Calendar): Pair<Int, Int> {
        val n = cal.get(Calendar.DAY_OF_YEAR)
        val g = 2 * PI / 365.0 * (n - 1)
        val ecuacion = 229.18 * (0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g) - 0.014615 * cos(2 * g) - 0.040849 * sin(2 * g))
        val decl = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g) - 0.006758 * cos(2 * g) + 0.000907 * sin(2 * g) -
            0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
        val lat = Math.toRadians(ciudad.lat)
        val x = (cos(Math.toRadians(90.833)) / (cos(lat) * cos(decl)) - tan(lat) * tan(decl)).coerceIn(-1.0, 1.0)
        val ha = Math.toDegrees(acos(x))
        val zona = cal.timeZone.getOffset(cal.timeInMillis) / 60000.0
        val sale = 720 - 4 * (ciudad.lon + ha) - ecuacion + zona
        val pone = 720 - 4 * (ciudad.lon - ha) - ecuacion + zona
        return ((sale.roundToInt() % 1440 + 1440) % 1440) to ((pone.roundToInt() % 1440 + 1440) % 1440)
    }

    /** Dónde empieza cada momento del día (minutos desde la medianoche). */
    fun limites(a: Ajustes, cal: Calendar): Triple<Int, Int, Int> = when (a.ambienteModo) {
        ModoAmbiente.SOL -> {
            val (sale, pone) = sol(ciudad(a.ciudadSol), cal)
            Triple(sale - 20, pone - 80, pone + 25)
        }
        else -> Triple(a.horaManana, a.horaTarde, a.horaNoche)
    }

    private fun idDe(a: Ajustes, m: Momento) = when (m) { Momento.MANANA -> a.ambienteManana; Momento.TARDE -> a.ambienteTarde; Momento.NOCHE -> a.ambienteNoche }

    /** Qué momento del día es (sin contar la transición). */
    fun momento(a: Ajustes, minuto: Int, cal: Calendar = Calendar.getInstance()): Momento {
        val (m, t, n) = limites(a, cal)
        fun dentro(x: Int, desde: Int, hasta: Int): Boolean {
            val d = ((desde % 1440) + 1440) % 1440; val h = ((hasta % 1440) + 1440) % 1440
            return if (d <= h) x in d until h else x >= d || x < h
        }
        return when {
            dentro(minuto, m, t) -> Momento.MANANA
            dentro(minuto, t, n) -> Momento.TARDE
            else -> Momento.NOCHE
        }
    }

    /** La paleta exacta para ese minuto del día, con transición suave entre momentos. */
    /** Todos los horarios del día (los 3 de siempre + los que agregaste), ordenados por hora. */
    fun horarios(a: Ajustes): List<Pair<Int, String>> =
        (listOf(a.horaManana to a.ambienteManana, a.horaTarde to a.ambienteTarde, a.horaNoche to a.ambienteNoche) + a.horariosExtra)
            .map { (((it.first % 1440) + 1440) % 1440) to it.second }.sortedBy { it.first }

    /** Hasta qué hora dura el horario que empieza en [desde] (cuando empieza el siguiente). */
    fun hastaDe(a: Ajustes, desde: Int): Int {
        val h = horarios(a).map { it.first }.distinct()
        return h.firstOrNull { it > desde } ?: h.firstOrNull() ?: desde
    }

    fun paletaEn(a: Ajustes, minuto: Int, cal: Calendar = Calendar.getInstance()): Paleta {
        if (a.ambienteModo == ModoAmbiente.FIJO) return paleta(a, a.ambienteFijo)
        if (a.ambienteModo == ModoAmbiente.HORARIO && a.horariosExtra.isNotEmpty()) {
            // con horarios extra: cada horario dura hasta que empieza el siguiente, con transición suave en cada cambio
            val h = horarios(a)
            val mitad = a.transicionMin / 2f
            for (i in h.indices) {
                val (b, id) = h[i]
                val antes = h[(i - 1 + h.size) % h.size].second
                var d = (minuto - b).toFloat()
                d = ((d % 1440) + 1440) % 1440
                if (d > 720) d -= 1440
                if (mitad > 0 && abs(d) < mitad && antes != id) {
                    val k = (d + mitad) / (2 * mitad)
                    return mezclar(paleta(a, antes), paleta(a, id), k * k * (3 - 2 * k))
                }
            }
            val actual = h.lastOrNull { it.first <= minuto } ?: h.last()
            return paleta(a, actual.second)
        }
        val (m, t, n) = limites(a, cal)
        val mitad = a.transicionMin / 2f
        val cambios = listOf(m to (Momento.NOCHE to Momento.MANANA), t to (Momento.MANANA to Momento.TARDE), n to (Momento.TARDE to Momento.NOCHE))
        for ((b, par) in cambios) {
            var d = (minuto - b).toFloat()
            d = ((d % 1440) + 1440) % 1440
            if (d > 720) d -= 1440
            if (mitad > 0 && abs(d) < mitad) {
                val k = (d + mitad) / (2 * mitad)
                val suave = k * k * (3 - 2 * k)
                return mezclar(paleta(a, idDe(a, par.first)), paleta(a, idDe(a, par.second)), suave)
            }
        }
        return paleta(a, idDe(a, momento(a, minuto, cal)))
    }

    fun minutoAhora(cal: Calendar = Calendar.getInstance()) = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

    fun ahora(a: Ajustes): Paleta = Calendar.getInstance().let { paletaEn(a, minutoAhora(it), it) }

    /** Colores del contorno neón según lo que eligió el usuario. */
    fun coloresNeon(a: Ajustes, actual: Paleta): List<Long> = when (a.neonModo) {
        Neon.APAGADO -> emptyList()
        Neon.AMBIENTE -> actual.neon
        Neon.UN_COLOR -> listOf(a.neonColores.firstOrNull() ?: actual.acento)
        Neon.VARIOS -> a.neonColores.ifEmpty { actual.neon }
    }

    fun hora(min: Int): String {
        val m = ((min % 1440) + 1440) % 1440
        val h = m / 60; val mm = m % 60
        val h12 = if (h % 12 == 0) 12 else h % 12
        return "%d:%02d %s".format(h12, mm, if (h < 12) "a. m." else "p. m.")
    }

    fun temasPropiosAJson(l: List<Paleta>): String = JSONArray(l.map { it.aJson() }).toString()
    fun temasPropiosDeJson(s: String?): List<Paleta> = runCatching {
        val a = JSONArray(s ?: "[]"); List(a.length()) { Paleta.deJson(a.getJSONObject(it)) }.filterNotNull()
    }.getOrDefault(emptyList())

    @Suppress("unused") private val zona: TimeZone get() = TimeZone.getDefault()
}

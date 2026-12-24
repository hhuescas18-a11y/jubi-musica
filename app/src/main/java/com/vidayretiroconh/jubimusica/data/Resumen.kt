package com.vidayretiroconh.jubimusica.data

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class Periodo { SEMANA, MES, ANIO, SIEMPRE }

data class TopCancion(val cancion: Cancion, val ms: Long)
data class TopArtista(val nombre: String, val ms: Long, val canciones: Int)

/** Todo lo que se muestra en «Tu Resumen», ya calculado. */
data class Resumen(
    val periodo: Periodo,
    val totalMs: Long,
    val diasEscuchados: Int,
    val diasDelPeriodo: Int,
    val canciones: List<TopCancion>,
    val artistas: List<TopArtista>,
    val obsesion: Triple<Cancion, String, Long>?,       // canción, día y tiempo de ese día
    val rachaActual: Int,
    val mejorRacha: Int,
    val horas: LongArray,                               // 24 horas (de siempre)
    val semana: LongArray,                              // domingo a sábado (de siempre)
    val calendario: List<Pair<String, Long>>,           // últimos 84 días: fecha y tiempo
    val porMes: List<Pair<String, TopCancion?>>,         // canción de cada mes (último año)
    val redescubierta: TopCancion?,                     // agregada hace mucho y muy escuchada ahora
    val casiNuncaTerminas: Cancion?,
    val distintas: Int,
) {
    val horaFavorita: Int get() = horas.indices.maxByOrNull { horas[it] } ?: 21
    val diaFavorito: Int get() = semana.indices.maxByOrNull { semana[it] } ?: 5
}

object CalculoResumen {
    private val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun calcular(periodo: Periodo, canciones: List<Cancion>, stats: JSONObject, hoy: Calendar = Calendar.getInstance()): Resumen {
        val porId = canciones.associateBy { it.id }
        val dias = stats.optJSONObject("dias") ?: JSONObject()
        val n = when (periodo) { Periodo.SEMANA -> 7; Periodo.MES -> 30; Periodo.ANIO -> 365; Periodo.SIEMPRE -> 100_000 }
        val desde = (hoy.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -(n - 1)) }
        val desdeTxt = if (periodo == Periodo.SIEMPRE) "0000-00-00" else fmt.format(desde.time)

        val porCancion = HashMap<String, Long>()
        var total = 0L
        var diasCon = 0
        var obsesion: Triple<Cancion, String, Long>? = null
        val todosLosDias = dias.keys().asSequence().toList().sorted()
        for (d in todosLosDias) {
            if (d < desdeTxt) continue
            val o = dias.optJSONObject(d) ?: continue
            var delDia = 0L
            for (id in o.keys()) {
                val ms = o.optLong(id)
                porCancion[id] = (porCancion[id] ?: 0) + ms
                delDia += ms
                val c = porId[id]
                if (c != null && (obsesion == null || ms > obsesion.third)) obsesion = Triple(c, d, ms)
            }
            if (delDia > 60_000) diasCon++
            total += delDia
        }
        // si aún no hay estadísticas por día (versión vieja), se usa lo acumulado en cada canción
        if (total == 0L && periodo == Periodo.SIEMPRE) canciones.forEach { if (it.msEscuchado > 0) { porCancion[it.id] = it.msEscuchado; total += it.msEscuchado } }

        val top = porCancion.mapNotNull { (id, ms) -> porId[id]?.let { TopCancion(it, ms) } }.sortedByDescending { it.ms }
        val artistas = top.groupBy { it.cancion.artista.ifBlank { "Sin artista" } }
            .map { (a, l) -> TopArtista(a, l.sumOf { it.ms }, l.size) }.sortedByDescending { it.ms }

        // rachas (días seguidos escuchando al menos 1 minuto)
        val conMusica = todosLosDias.filter { d -> (dias.optJSONObject(d)?.let { o -> o.keys().asSequence().sumOf { o.optLong(it) } } ?: 0) > 60_000 }.toSet()
        var racha = 0
        val c0 = hoy.clone() as Calendar
        if (!conMusica.contains(fmt.format(c0.time))) c0.add(Calendar.DAY_OF_YEAR, -1)
        while (conMusica.contains(fmt.format(c0.time))) { racha++; c0.add(Calendar.DAY_OF_YEAR, -1) }
        var mejor = 0; var corrida = 0; var anterior: Calendar? = null
        for (d in conMusica.sorted()) {
            val fecha = fmt.parse(d) ?: continue
            val cal = Calendar.getInstance().apply { time = fecha }
            val seguido = anterior?.let { p -> (p.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }.let { fmt.format(it.time) == d } } ?: false
            corrida = if (seguido) corrida + 1 else 1
            mejor = maxOf(mejor, corrida); anterior = cal
        }

        val horas = LongArray(24) { stats.optJSONObject("horas")?.optLong(it.toString()) ?: 0 }
        val semana = LongArray(7) { stats.optJSONObject("semana")?.optLong((it + 1).toString()) ?: 0 }
        val calendario = (83 downTo 0).map { k ->
            val c = (hoy.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -k) }
            val d = fmt.format(c.time)
            d to (dias.optJSONObject(d)?.let { o -> o.keys().asSequence().sumOf { o.optLong(it) } } ?: 0L)
        }
        val meses = (11 downTo 0).map { k ->
            val c = (hoy.clone() as Calendar).apply { add(Calendar.MONTH, -k) }
            val clave = SimpleDateFormat("yyyy-MM", Locale.US).format(c.time)
            val nombre = SimpleDateFormat("MMM", Locale("es", "MX")).format(c.time).replace(".", "")
            val suma = HashMap<String, Long>()
            for (d in todosLosDias) if (d.startsWith(clave)) dias.optJSONObject(d)?.let { o -> for (id in o.keys()) suma[id] = (suma[id] ?: 0) + o.optLong(id) }
            nombre to suma.maxByOrNull { it.value }?.let { (id, ms) -> porId[id]?.let { TopCancion(it, ms) } }
        }
        val hace60 = System.currentTimeMillis() - 60L * 24 * 3600 * 1000
        val redescubierta = top.firstOrNull { it.cancion.agregadaEn < hace60 && it !== top.firstOrNull() }
        val casiNunca = canciones.filter { it.vecesEscuchada >= 4 && it.duracionMs > 0 }
            .minByOrNull { it.msEscuchado.toFloat() / (it.vecesEscuchada * it.duracionMs) }
            ?.takeIf { it.msEscuchado.toFloat() / (it.vecesEscuchada * it.duracionMs) < .55f }

        return Resumen(
            periodo, total, diasCon, minOf(n, maxOf(1, todosLosDias.size)), top.take(10), artistas.take(5), obsesion,
            racha, maxOf(mejor, racha), horas, semana, calendario, meses, redescubierta, casiNunca, top.size,
        )
    }

    /** Comparaciones divertidas del tiempo escuchado. */
    fun equivalencias(totalMs: Long, top: Cancion?): List<String> {
        val min = totalMs / 60_000.0
        val r = mutableListOf<String>()
        if (top != null && top.duracionMs > 0) r += "Como escuchar «${top.titulo}» " + plural((totalMs / top.duracionMs).coerceAtLeast(1).toInt(), "vez", "veces seguidas")
        if (min >= 420) r += "${"%.1f".format(min / 420)} viajes en camión de Guadalajara a la Ciudad de México"
        if (min >= 120) r += "${(min / 120).toInt()} películas completas"
        if (min >= 90) r += "${(min / 90).toInt()} partidos de futbol"
        r += "${"%,d".format(java.util.Locale("es", "MX"), (min * 120).toInt())} latidos de tu corazón al ritmo de la música"
        return r
    }

    fun texto(ms: Long): String {
        val h = ms / 3_600_000; val m = (ms / 60_000) % 60
        return if (h > 0) "$h h $m min" else "$m min"
    }
}

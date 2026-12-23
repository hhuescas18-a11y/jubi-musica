package com.vidayretiroconh.jubimusica

import com.vidayretiroconh.jubimusica.data.Cancion
import com.vidayretiroconh.jubimusica.data.Carpeta
import com.vidayretiroconh.jubimusica.data.EstadoLetra
import com.vidayretiroconh.jubimusica.data.Letra
import com.vidayretiroconh.jubimusica.data.LineaLetra

/** Canciones, carpetas y letras de ejemplo para las pruebas automáticas. */
object Demo {
    val canciones = listOf(
        cancion("1", "Te Metiste", "Ariel Camacho y Los Plebes Del Rancho", 217_000, true, 3_725_000, 14, true),
        cancion("2", "Sonne", "Rammstein", 272_000, true, 2_150_000, 9, false),
        cancion("3", "Ya Supérame", "Grupo Firme", 198_000, false, 1_480_000, 7, true),
        cancion("4", "Te Hubieras Ido Antes", "Julión Álvarez y su Norteño Banda", 231_000, false, 960_000, 5, false),
        cancion("5", "Amor Tumbado", "Natanael Cano", 174_000, false, 305_000, 2, false),
        cancion("6", "Mi Vecinita", "Plan B", 205_000, true, 0, 0, false),
    )
    val carpetas = listOf(
        Carpeta("a", "Para el camino", 0xFF3D6FE0, "🚗", null, listOf("1", "3", "4"), 0),
        Carpeta("b", "Corridos", 0xFF7A1F2B, "🤠", null, listOf("1", "5"), 1),
        Carpeta("c", "Para cantar", 0xFF9B5DE5, "🎤", null, listOf("2", "3"), 2),
        Carpeta("d", "De noche", 0xFF0E7C86, "🌙", null, listOf("4"), 3),
    )
    val letra = Letra(
        listOf(
            "No hay un momento que no esté pensando en ti", "Y te metiste como el agua entre mis manos",
            "Para quedarte siempre, siempre junto a mí", "Y te metiste así como no queriendo",
            "Me ilusionaste, me enamoraste y hoy soy solo para ti", "Tú te entregas totalmente",
            "Me demuestras que eres solo para mí", "¿Cómo te digo?", "¿Cómo te pago todas las noches?",
            "Todas las veces que me has hecho tan feliz",
        ).mapIndexed { i, t -> LineaLetra(i * 6000L, t) },
        sincronizada = true,
    )

    val sonne = Letra(
        listOf(
            "Alle warten auf das Licht", "Fürchtet euch, fürchtet euch nicht", "Die Sonne scheint mir aus den Augen",
            "Sie wird heut Nacht nicht untergehen", "Und die Welt zählt laut bis zehn", "Eins, hier kommt die Sonne",
            "Zwei, hier kommt die Sonne", "Drei, sie ist der hellste Stern von allen",
        ).mapIndexed { i, t -> LineaLetra(i * 5000L, t) },
        sincronizada = true,
    )
    val sonneEs = listOf(
        "Todos esperan la luz", "No tengan miedo, no tengan miedo", "El sol me brilla en los ojos",
        "Hoy en la noche no se pondrá", "Y el mundo cuenta en voz alta hasta diez", "Uno, aquí viene el sol",
        "Dos, aquí viene el sol", "Tres, es la estrella más brillante de todas",
    )

    fun cancion(id: String, t: String, ar: String, dur: Long, video: Boolean, ms: Long, veces: Int, fav: Boolean) = Cancion(
        id = id, carpetaNombre = t, carpetaUri = "", mediaUri = "", nombreArchivo = "original.mp4",
        titulo = t, artista = ar, duracionMs = dur, esVideo = video, estadoLetra = EstadoLetra.SINCRONIZADA,
        vecesEscuchada = veces, msEscuchado = ms, favorita = fav,
    )

}

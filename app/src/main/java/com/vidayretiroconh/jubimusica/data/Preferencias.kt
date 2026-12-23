package com.vidayretiroconh.jubimusica.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Las 4 escenas del reproductor. Cada orientación guarda la suya. */
enum class Escena { SOLO_VIDEO, SUBTITULO, VIDEO_LETRA, SOLO_LETRA }

/** Cuándo puede la app usar internet (solo para buscar letras). */
enum class Conexion { NUNCA, WIFI, TODAS }

/** Efecto visual que reacciona a la música (lee el sonido real, sin micrófono). */
enum class Efecto { NINGUNO, AGUA, AURORA, SEDA, HALO, ESTRELLAS, LAVA, CRISTAL, ECLIPSE, BRUMA }

/** De qué colores se pinta el efecto. */
enum class ColorEfecto { ACENTO, DUO, ARCOIRIS }

/** Cómo avanza el color dentro de la línea que se canta. */
enum class Karaoke { LINEA, RELLENO, PALABRA }

/** Tipografía de la letra de las canciones. */
enum class FuenteLetra { MODERNA, SUAVE, CLASICA, MANUSCRITA }

/** Cómo se ve la traducción de la letra. */
enum class Traduccion { ORIGINAL, TRADUCIDA, AMBAS, AMBAS_INVERTIDA }

/** Cómo resalta la línea que se está cantando. */
enum class Resalte { NINGUNO, SOMBRA, CAPSULA, RESPLANDOR }

data class Ajustes(
    val raiz: String? = null,
    val nombre: String = "",
    val escalaLetra: Float = 1f,         // letra de toda la app (0.8 a 1.6)
    val tamanoLetraCancion: Float = 1f,  // letra de las canciones (0.5 a 2)
    val conexion: Conexion = Conexion.TODAS,
    val buscarLetrasAlAgregar: Boolean = true,
    val bienvenidaHecha: Boolean = false,
    // ── Reproductor ──
    val pantallaCompleta: Boolean = true,
    val ocultarControlesSeg: Int = 3,           // 0 = nunca
    val flechitaVisible: Boolean = true,
    val dobleToque: Boolean = true,
    val saltoSeg: Int = 10,                     // 1 a 60 segundos por doble toque
    val escalaControles: Float = .9f,           // 0.5 a 1.3
    val vibracion: Int = 2,                     // 0 apagada · 1 suave · 2 normal · 3 fuerte
    val escenaVertical: Escena = Escena.VIDEO_LETRA,
    val escenaHorizontal: Escena = Escena.SUBTITULO,
    val videoVertical: Float = 0f,              // video y letra de pie: parte del alto para el video (0 = automático, hasta 0.9)
    val videoSoloV: Float = 0f,                 // solo video / subtítulo de pie: parte de la pantalla (0 = ajustar, 1 = toda)
    val videoSoloH: Float = 0f,                 // solo video / subtítulo acostado: parte de la pantalla (0 = ajustar, 1 = toda)
    val videoHorizontal: Float = .6f,           // parte del ancho para el video (0.4 a 0.75)
    val letraIzquierda: Boolean = false,        // en pantalla dividida, la letra a la izquierda
    val tocarLetraSalta: Boolean = true,
    val tiempoRestante: Boolean = false,
    // ── Efectos ──
    val efecto: Efecto = Efecto.AGUA,
    val intensidadEfecto: Float = .7f,          // 0.1 a 1
    val colorEfecto: ColorEfecto = ColorEfecto.ACENTO,
    val luzIntensidad: Float = .8f,             // luz ambiental: 0 = apagada
    val resalte: Resalte = Resalte.SOMBRA,
    val resalteFuerza: Float = .6f,
    val tonoNatural: Boolean = true,            // al cambiar la velocidad, la voz conserva su tono
    // ── Letra (v4) ──
    val estiloKaraoke: Karaoke = Karaoke.RELLENO,
    val fuenteLetra: FuenteLetra = FuenteLetra.MODERNA,
    val colorLetra: Long = 0L,                  // 0 = el color de acento
    val alinearIzquierda: Boolean = false,
    val opacidadOtras: Float = .68f,            // qué tan visibles son las líneas que no se cantan
    val modoTraduccion: Traduccion = Traduccion.AMBAS,
    val traducirSolo: Boolean = true,           // traduce sola la letra en otro idioma
    val gestosVideo: Boolean = true,
    val ventanaFlotante: Boolean = true,
    // ── Apariencia ──
    val acento: Long = 0xFFDFBE7A,
    val coloresRecientes: List<Long> = emptyList(),
    val coloresEspeciales: Map<String, Long> = emptyMap(),
    val ultimaVersionVista: Int = 0,
) {
    val sinInternet get() = conexion == Conexion.NUNCA
    val luzAmbiental get() = luzIntensidad > .01f
}

class Preferencias(context: Context) {
    private val sp = context.getSharedPreferences("jubi_ajustes", Context.MODE_PRIVATE)
    private val _ajustes = MutableStateFlow(leer())
    val ajustes: StateFlow<Ajustes> = _ajustes.asStateFlow()

    private inline fun <reified E : Enum<E>> enumDe(clave: String, def: E): E =
        runCatching { enumValueOf<E>(sp.getString(clave, def.name) ?: def.name) }.getOrDefault(def)

    private fun leer(): Ajustes {
        val d = Ajustes()
        // Antes había un interruptor "modo sin datos"; se traduce a la nueva opción
        val conexionVieja = if (sp.getBoolean("modoSinDatos", false)) Conexion.NUNCA else d.conexion
        return Ajustes(
            raiz = sp.getString("raiz", null),
            nombre = sp.getString("nombre", "") ?: "",
            escalaLetra = sp.getFloat("escalaLetra", d.escalaLetra),
            tamanoLetraCancion = sp.getFloat("tamanoLetraCancion", d.tamanoLetraCancion),
            conexion = if (sp.contains("conexion")) enumDe("conexion", d.conexion) else conexionVieja,
            buscarLetrasAlAgregar = sp.getBoolean("buscarLetrasAlAgregar", d.buscarLetrasAlAgregar),
            bienvenidaHecha = sp.getBoolean("bienvenidaHecha", d.bienvenidaHecha),
            pantallaCompleta = sp.getBoolean("pantallaCompleta", d.pantallaCompleta),
            ocultarControlesSeg = sp.getInt("ocultarControlesSeg", d.ocultarControlesSeg),
            flechitaVisible = sp.getBoolean("flechitaVisible", d.flechitaVisible),
            dobleToque = sp.getBoolean("dobleToque", d.dobleToque),
            saltoSeg = sp.getInt("saltoSeg", d.saltoSeg),
            escalaControles = sp.getFloat("escalaControles", d.escalaControles),
            vibracion = sp.getInt("vibracion", d.vibracion),
            escenaVertical = enumDe("escenaVertical", d.escenaVertical),
            escenaHorizontal = enumDe("escenaHorizontal", d.escenaHorizontal),
            videoVertical = sp.getFloat("videoVertical", d.videoVertical),
            videoSoloV = sp.getFloat("videoSoloV", d.videoSoloV),
            videoSoloH = sp.getFloat("videoSoloH", d.videoSoloH),
            videoHorizontal = sp.getFloat("videoHorizontal", d.videoHorizontal),
            letraIzquierda = sp.getBoolean("letraIzquierda", d.letraIzquierda),
            tocarLetraSalta = sp.getBoolean("tocarLetraSalta", d.tocarLetraSalta),
            tiempoRestante = sp.getBoolean("tiempoRestante", d.tiempoRestante),
            efecto = if (sp.contains("efecto")) enumDe("efecto", d.efecto) else when (sp.getString("ondas", null)) {
                "APAGADAS" -> Efecto.NINGUNO; "BARRAS" -> Efecto.CRISTAL; "AURA" -> Efecto.AURORA; else -> d.efecto
            },
            intensidadEfecto = sp.getFloat("intensidadEfecto", d.intensidadEfecto),
            colorEfecto = enumDe("colorEfecto", d.colorEfecto),
            luzIntensidad = if (sp.contains("luzIntensidad")) sp.getFloat("luzIntensidad", d.luzIntensidad)
                else if (sp.getBoolean("luzAmbiental", true)) d.luzIntensidad else 0f,
            resalte = enumDe("resalte", d.resalte),
            resalteFuerza = sp.getFloat("resalteFuerza", d.resalteFuerza),
            tonoNatural = sp.getBoolean("tonoNatural", d.tonoNatural),
            estiloKaraoke = enumDe("estiloKaraoke", d.estiloKaraoke),
            fuenteLetra = enumDe("fuenteLetra", d.fuenteLetra),
            colorLetra = sp.getLong("colorLetra", d.colorLetra),
            alinearIzquierda = sp.getBoolean("alinearIzquierda", d.alinearIzquierda),
            opacidadOtras = sp.getFloat("opacidadOtras", d.opacidadOtras),
            modoTraduccion = enumDe("modoTraduccion", d.modoTraduccion),
            traducirSolo = sp.getBoolean("traducirSolo", d.traducirSolo),
            gestosVideo = sp.getBoolean("gestosVideo", d.gestosVideo),
            ventanaFlotante = sp.getBoolean("ventanaFlotante", d.ventanaFlotante),
            acento = sp.getLong("acento", d.acento),
            coloresRecientes = (sp.getString("coloresRecientes", "") ?: "").split(',')
                .mapNotNull { it.toLongOrNull() },
            coloresEspeciales = (sp.getString("coloresEspeciales", "") ?: "").split(';')
                .mapNotNull { par -> par.split('=').takeIf { it.size == 2 }?.let { (k, v) -> v.toLongOrNull()?.let { k to it } } }
                .toMap(),
            ultimaVersionVista = sp.getInt("ultimaVersionVista", d.ultimaVersionVista),
        )
    }

    fun cambiar(f: (Ajustes) -> Ajustes) {
        val n = f(_ajustes.value)
        sp.edit()
            .putString("raiz", n.raiz)
            .putString("nombre", n.nombre)
            .putFloat("escalaLetra", n.escalaLetra)
            .putFloat("tamanoLetraCancion", n.tamanoLetraCancion)
            .putString("conexion", n.conexion.name)
            .putBoolean("buscarLetrasAlAgregar", n.buscarLetrasAlAgregar)
            .putBoolean("bienvenidaHecha", n.bienvenidaHecha)
            .putBoolean("pantallaCompleta", n.pantallaCompleta)
            .putInt("ocultarControlesSeg", n.ocultarControlesSeg)
            .putBoolean("flechitaVisible", n.flechitaVisible)
            .putBoolean("dobleToque", n.dobleToque)
            .putInt("saltoSeg", n.saltoSeg)
            .putFloat("escalaControles", n.escalaControles)
            .putInt("vibracion", n.vibracion)
            .putString("escenaVertical", n.escenaVertical.name)
            .putString("escenaHorizontal", n.escenaHorizontal.name)
            .putFloat("videoVertical", n.videoVertical)
            .putFloat("videoSoloV", n.videoSoloV)
            .putFloat("videoSoloH", n.videoSoloH)
            .putFloat("videoHorizontal", n.videoHorizontal)
            .putBoolean("letraIzquierda", n.letraIzquierda)
            .putBoolean("tocarLetraSalta", n.tocarLetraSalta)
            .putBoolean("tiempoRestante", n.tiempoRestante)
            .putString("efecto", n.efecto.name)
            .putFloat("intensidadEfecto", n.intensidadEfecto)
            .putString("colorEfecto", n.colorEfecto.name)
            .putFloat("luzIntensidad", n.luzIntensidad)
            .putString("resalte", n.resalte.name)
            .putFloat("resalteFuerza", n.resalteFuerza)
            .putBoolean("tonoNatural", n.tonoNatural)
            .putString("estiloKaraoke", n.estiloKaraoke.name)
            .putString("fuenteLetra", n.fuenteLetra.name)
            .putLong("colorLetra", n.colorLetra)
            .putBoolean("alinearIzquierda", n.alinearIzquierda)
            .putFloat("opacidadOtras", n.opacidadOtras)
            .putString("modoTraduccion", n.modoTraduccion.name)
            .putBoolean("traducirSolo", n.traducirSolo)
            .putBoolean("gestosVideo", n.gestosVideo)
            .putBoolean("ventanaFlotante", n.ventanaFlotante)
            .putLong("acento", n.acento)
            .putString("coloresRecientes", n.coloresRecientes.take(12).joinToString(","))
            .putString("coloresEspeciales", n.coloresEspeciales.entries.joinToString(";") { "${it.key}=${it.value}" })
            .putInt("ultimaVersionVista", n.ultimaVersionVista)
            .apply()
        _ajustes.value = n
    }

    /** Guarda un color recién usado (para ofrecerlo rápido después). */
    fun recordarColor(c: Long) = cambiar { a -> a.copy(coloresRecientes = (listOf(c) + a.coloresRecientes.filter { it != c }).take(12)) }
}

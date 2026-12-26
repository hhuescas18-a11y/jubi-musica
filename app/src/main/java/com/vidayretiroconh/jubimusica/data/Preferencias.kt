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
enum class Efecto { NINGUNO, AGUA, AURORA, SEDA, HALO, ESTRELLAS, LAVA, CRISTAL, ECLIPSE, BRUMA, ONDA, CONCIERTO, CONFETI, FUEGO, CONSTELACIONES, GALAXIA, VELAS;
    companion object {
        /** Los que se ofrecen (Lava, Nebulosa y Fiesta de confeti se retiraron). */
        val disponibles get() = listOf(NINGUNO, FUEGO, SEDA, AGUA, CONCIERTO, ESTRELLAS, AURORA, ECLIPSE, HALO, CRISTAL, ONDA, CONSTELACIONES, GALAXIA, VELAS)
    }
}

/** De qué colores se pinta el efecto. */
enum class ColorEfecto { ACENTO, DUO, ARCOIRIS }

/** Cómo avanza el color dentro de la línea que se canta. */
enum class Karaoke { LINEA, RELLENO, PALABRA, BRINCO, ARCOIRIS }

/** Tipografía de la letra de las canciones. */
enum class FuenteLetra { MODERNA, SUAVE, CLASICA, MANUSCRITA, FIESTA }

/** Cómo se ve la traducción de la letra. */
enum class Traduccion { ORIGINAL, TRADUCIDA, AMBAS, AMBAS_INVERTIDA }

/** Qué pasa cuando termina el temporizador. */
enum class AlTerminar { PAUSAR, CERRAR, BAJITO }

/** Cómo se ven los botones del reproductor. */
enum class EstiloBotones(val nombre: String, val detalle: String) {
    JOYA("Joya dorada", "Oro pulido con reflejo y aros finos"),
    CRISTAL("Cristal", "Vidrio esmerilado con resplandor del ambiente"),
    MINIMAL("Minimal", "Solo iconos finos; el anillo del botón es la canción"),
    NEON("Neón", "Aros de neón con los colores de la hora"),
}

/** Cómo se ve la línea del tiempo de la canción. */
enum class EstiloBarra(val nombre: String, val detalle: String) {
    ONDA("Onda de tu canción", "La huella real del sonido: ves dónde viene el coro"),
    HILO("Hilo de oro", "Fina y elegante, perilla con brillo"),
    CAPSULA("Cápsula de cristal", "Gruesa, fácil de tocar, con reflejo"),
    NEON("Neón", "Línea de luz con chispitas en la punta"),
    PERLAS("Perlas", "Puntitos que se encienden; la actual brilla"),
}

/** Cómo se ordenan las canciones dentro de una carpeta. */
enum class OrdenCanciones { MANUAL, AZ, ZA, NUEVAS, VIEJAS }

fun nombreOrden(o: OrdenCanciones) = when (o) {
    OrdenCanciones.MANUAL -> "Como las acomodé"
    OrdenCanciones.AZ -> "De la A a la Z"
    OrdenCanciones.ZA -> "De la Z a la A"
    OrdenCanciones.NUEVAS -> "Las más nuevas primero"
    OrdenCanciones.VIEJAS -> "Las más viejas primero"
}

/** Cómo resalta la línea que se está cantando. */
enum class Resalte { NINGUNO, SOMBRA, CAPSULA, RESPLANDOR }

data class Ajustes(
    val raiz: String? = null,
    val nombre: String = "",
    val escalaLetra: Float = 1f,         // letra de toda la app (0.8 a 1.6)
    val tamanoLetraCancion: Float = 1f,  // letra de las canciones (0.5 a 2)
    val conexion: Conexion = Conexion.WIFI,      // por defecto: solo Wi-Fi (tus datos móviles no se tocan)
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
    val efecto: Efecto = Efecto.CONCIERTO,
    val intensidadEfecto: Float = .7f,          // 0.1 a 1
    val calidadEfecto: Int = 0,                 // 0 automática (según la gama del celular) · 1 máxima · 2 cuida la batería
    val colorEfecto: ColorEfecto = ColorEfecto.ACENTO,
    val luzIntensidad: Float = .8f,             // luz ambiental: 0 = apagada
    val resalte: Resalte = Resalte.SOMBRA,
    val resalteFuerza: Float = .6f,
    val tonoNatural: Boolean = true,            // al cambiar la velocidad, la voz conserva su tono
    // ── Letra (v4) ──
    val estiloKaraoke: Karaoke = Karaoke.RELLENO,
    val fuenteLetra: FuenteLetra = FuenteLetra.MODERNA,
    val colorLetra: Long = 0L,                  // 0 = el color de acento
    val intensidadColor: Float = 1f,            // qué tan vivo es el color de la línea que se canta
    val grosorLetra: Int = 700,                 // 400 normal … 900 extra gruesa
    val contornoLetra: Float = 0f,              // 0 = sin contorno … 1 = contorno grueso
    val colorContorno: Long = 0xFF000000,
    val sombraLetra: Float = .55f,              // sombra debajo de las letras
    val brilloLetra: Float = .55f,              // brillo de lo que ya se cantó
    val alinearIzquierda: Boolean = false,
    val opacidadOtras: Float = .68f,            // qué tan visibles son las líneas que no se cantan
    val modoTraduccion: Traduccion = Traduccion.AMBAS,
    val traducirSolo: Boolean = true,           // traduce sola la letra en otro idioma
    // ── Sonido (v5) ──
    val eqEncendido: Boolean = true,
    val eqBandas: List<Float> = List(10) { 0f }, // dB por banda (31 Hz … 16 kHz)
    val eqManual: List<Float> = List(10) { 0f },  // la curva «Manual» (la única que se mueve con el dedo sin entrar a editar)
    val eqElegido: String = "",                    // cuál está escogido: "Manual", un preset o uno tuyo
    val refuerzoGraves: Float = 0f,
    val espacio: Float = 0f,
    val volumenParejo: Boolean = false,
    val transicionSeg: Int = 0,                 // fundido entre canciones (0 = apagado)
    val misSonidos: Map<String, List<Float>> = emptyMap(),
    // ── Temporizador (v5) ──
    val desvanecer: Boolean = true,
    val desvanecerSeg: Int = 30,                // cuánto antes de terminar empieza a bajar
    val volumenFinal: Float = 0f,               // a qué volumen llega
    val alTerminar: AlTerminar = AlTerminar.PAUSAR,
    // ── Karaoke (v7) ──
    val karaokeVoz: Float = 0f,                 // 0 = sin voz; 1 = como el original; hasta 1.5
    val karaokeMusica: Float = 1f,
    val karaokeMaxima: Boolean = true,          // dos IA (voz y música) juntas: lo más fino (tarda como el doble)
    val gestosVideo: Boolean = true,
    val ventanaFlotante: Boolean = true,
    // ── Apariencia ──
    val acento: Long = 0xFFDFBE7A,
    val coloresRecientes: List<Long> = emptyList(),
    val coloresEspeciales: Map<String, Long> = emptyMap(),
    // ── Botones y línea del tiempo del reproductor ──
    val estiloBotones: EstiloBotones = EstiloBotones.JOYA,
    val estiloBarra: EstiloBarra = EstiloBarra.ONDA,
    // ── Widget de la pantalla de inicio ──
    val widgetOpacidad: Float = 1f,           // 0.3 = casi transparente, 1 = sólido
    val widgetLetra: Boolean = true,          // enseñar la línea de la letra que suena
    val widgetFondoPortada: Boolean = false,  // la portada de la canción (borrosa) de fondo en vez del ambiente
    val widgetDiseno: Int = 0,                // 0 Cristal, 1 Neón, 2 Playa, 3 Vinilo, 4 Casete, 5 Mínimo
    val widgetColor: Long = 0L,               // 0 = los colores de tu ambiente; si no, un color fijo
    val widgetBarra: Boolean = true,          // línea de tiempo (se toca para brincar)
    val widgetDiez: Boolean = true,           // −10 s y +10 s
    val widgetPasar: Boolean = true,          // ⏮ y ⏭
    val widgetMic: Boolean = true,            // botón del karaoke
    val widgetBotonesCristal: Boolean = true, // botones redondos de cristal, como en el reproductor
    val widgetCarpetas: Int = 1,              // 0 mis carpetas en su orden · 1 las que más escucho · 2 sin carpetas
    // ── Orden de las canciones en cada carpeta ──
    val ordenCarpetas: Map<String, OrdenCanciones> = emptyMap(),   // las que tienen su propio orden
    val ordenTodas: OrdenCanciones = OrdenCanciones.MANUAL,        // el de todas las demás (y las nuevas)
    // ── Ambiente vivo (colores según la hora, sin internet) ──
    val ambienteModo: ModoAmbiente = ModoAmbiente.HORARIO,
    val ambienteManana: String = "rosa_fiesta",
    val ambienteTarde: String = "atardecer",
    val ambienteNoche: String = "noche_neon",
    val ambienteFijo: String = "coco_loco",
    val horaManana: Int = 6 * 60,
    val horaTarde: Int = 17 * 60,
    val horaNoche: Int = 20 * 60,
    /** Horarios extra que agregas tú (minuto del día → tema). Solo en «Por horario». */
    val horariosExtra: List<Pair<Int, String>> = emptyList(),
    val ciudadSol: String = "Guadalajara",
    val transicionMin: Int = 40,
    val intensidadAmbiente: Float = .85f,       // qué tan vivo se ve el cielo de arriba
    val acentoAmbiente: Boolean = true,         // el acento cambia con el ambiente
    val temasPropios: List<Paleta> = emptyList(),
    // ── Neón de las carpetas ──
    val neonModo: Neon = Neon.AMBIENTE,
    val neonColores: List<Long> = listOf(0xFFFF3FD0, 0xFF3FF5FF, 0xFFFFE53F),
    val neonGrosor: Float = 2.5f,               // en dp
    val neonBrillo: Float = .8f,
    val neonMovimiento: Boolean = false,       // girar los colores (gasta un poco más de batería)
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
            // v10.1: todos empiezan en «Solo Wi-Fi»; si alguien luego escoge datos, eso se respeta
            conexion = if (sp.contains("conexion") && sp.getBoolean("conexionV10", false)) enumDe("conexion", d.conexion)
                else if (conexionVieja == Conexion.NUNCA || (sp.contains("conexion") && enumDe("conexion", d.conexion) == Conexion.NUNCA)) Conexion.NUNCA else Conexion.WIFI,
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
            }.let { when (it) { Efecto.LAVA -> Efecto.ONDA; Efecto.BRUMA -> Efecto.CONCIERTO; Efecto.CONFETI -> Efecto.CONCIERTO; else -> it } },
            intensidadEfecto = sp.getFloat("intensidadEfecto", d.intensidadEfecto),
            calidadEfecto = sp.getInt("calidadEfecto", d.calidadEfecto).coerceIn(0, 2),
            colorEfecto = enumDe("colorEfecto", d.colorEfecto),
            luzIntensidad = if (sp.contains("luzIntensidad")) sp.getFloat("luzIntensidad", d.luzIntensidad)
                else if (sp.getBoolean("luzAmbiental", true)) d.luzIntensidad else 0f,
            resalte = enumDe("resalte", d.resalte),
            resalteFuerza = sp.getFloat("resalteFuerza", d.resalteFuerza),
            tonoNatural = sp.getBoolean("tonoNatural", d.tonoNatural),
            estiloKaraoke = enumDe("estiloKaraoke", d.estiloKaraoke),
            fuenteLetra = enumDe("fuenteLetra", d.fuenteLetra),
            colorLetra = sp.getLong("colorLetra", d.colorLetra),
            intensidadColor = sp.getFloat("intensidadColor", d.intensidadColor),
            grosorLetra = sp.getInt("grosorLetra", d.grosorLetra),
            contornoLetra = sp.getFloat("contornoLetra", d.contornoLetra),
            colorContorno = sp.getLong("colorContorno", d.colorContorno),
            sombraLetra = sp.getFloat("sombraLetra", d.sombraLetra),
            brilloLetra = sp.getFloat("brilloLetra", d.brilloLetra),
            alinearIzquierda = sp.getBoolean("alinearIzquierda", d.alinearIzquierda),
            opacidadOtras = sp.getFloat("opacidadOtras", d.opacidadOtras),
            modoTraduccion = enumDe("modoTraduccion", d.modoTraduccion),
            traducirSolo = sp.getBoolean("traducirSolo", d.traducirSolo),
            eqEncendido = sp.getBoolean("eqEncendido", d.eqEncendido),
            eqBandas = ((sp.getString("eqBandas", "") ?: "").split(',').mapNotNull { it.toFloatOrNull() }.takeIf { it.size == 10 } ?: d.eqBandas).let { Presets.migrar(it) },
            eqManual = (sp.getString("eqManual", "") ?: "").split(',').mapNotNull { it.toFloatOrNull() }.takeIf { it.size == 10 } ?: d.eqManual,
            eqElegido = sp.getString("eqElegido", d.eqElegido) ?: d.eqElegido,
            refuerzoGraves = sp.getFloat("refuerzoGraves", d.refuerzoGraves),
            espacio = sp.getFloat("espacio", d.espacio),
            volumenParejo = sp.getBoolean("volumenParejo", d.volumenParejo),
            transicionSeg = sp.getInt("transicionSeg", d.transicionSeg),
            misSonidos = (sp.getString("misSonidos", "") ?: "").split(';').mapNotNull { par ->
                val k = par.substringBefore('=', ""); val v = par.substringAfter('=', "").split(',').mapNotNull { it.toFloatOrNull() }
                if (k.isNotBlank() && v.size == 10) k to v else null
            }.toMap(),
            desvanecer = sp.getBoolean("desvanecer", d.desvanecer),
            desvanecerSeg = sp.getInt("desvanecerSeg", d.desvanecerSeg),
            volumenFinal = sp.getFloat("volumenFinal", d.volumenFinal),
            alTerminar = enumDe("alTerminar", d.alTerminar),
            karaokeVoz = sp.getFloat("karaokeVoz", d.karaokeVoz),
            karaokeMusica = sp.getFloat("karaokeMusica", d.karaokeMusica),
            karaokeMaxima = sp.getBoolean("karaokeMaxima2", d.karaokeMaxima),
            gestosVideo = sp.getBoolean("gestosVideo", d.gestosVideo),
            ventanaFlotante = sp.getBoolean("ventanaFlotante", d.ventanaFlotante),
            acento = sp.getLong("acento", d.acento),
            coloresRecientes = (sp.getString("coloresRecientes", "") ?: "").split(',')
                .mapNotNull { it.toLongOrNull() },
            coloresEspeciales = (sp.getString("coloresEspeciales", "") ?: "").split(';')
                .mapNotNull { par -> par.split('=').takeIf { it.size == 2 }?.let { (k, v) -> v.toLongOrNull()?.let { k to it } } }
                .toMap(),
            ordenCarpetas = (sp.getString("ordenCarpetas", "") ?: "").split(';')
                .mapNotNull { par -> par.split('=').takeIf { it.size == 2 }?.let { (k, v) -> runCatching { OrdenCanciones.valueOf(v) }.getOrNull()?.let { k to it } } }
                .toMap(),
            ordenTodas = enumDe("ordenTodas", d.ordenTodas),
            estiloBotones = enumDe("estiloBotones", d.estiloBotones),
            estiloBarra = enumDe("estiloBarra", d.estiloBarra),
            widgetOpacidad = sp.getFloat("widgetOpacidad", d.widgetOpacidad),
            widgetLetra = sp.getBoolean("widgetLetra", d.widgetLetra),
            widgetFondoPortada = sp.getBoolean("widgetFondoPortada", d.widgetFondoPortada),
            widgetDiseno = sp.getInt("widgetDiseno", d.widgetDiseno),
            widgetColor = sp.getLong("widgetColor", d.widgetColor),
            widgetBarra = sp.getBoolean("widgetBarra", d.widgetBarra), widgetDiez = sp.getBoolean("widgetDiez", d.widgetDiez),
            widgetPasar = sp.getBoolean("widgetPasar", d.widgetPasar), widgetMic = sp.getBoolean("widgetMic", d.widgetMic),
            widgetBotonesCristal = sp.getBoolean("widgetBotonesCristal", d.widgetBotonesCristal), widgetCarpetas = sp.getInt("widgetCarpetas", d.widgetCarpetas).coerceIn(0, 2),
            ambienteModo = enumDe("ambienteModo", d.ambienteModo),
            ambienteManana = sp.getString("ambienteManana", d.ambienteManana) ?: d.ambienteManana,
            ambienteTarde = sp.getString("ambienteTarde", d.ambienteTarde) ?: d.ambienteTarde,
            ambienteNoche = sp.getString("ambienteNoche", d.ambienteNoche) ?: d.ambienteNoche,
            ambienteFijo = sp.getString("ambienteFijo", d.ambienteFijo) ?: d.ambienteFijo,
            horaManana = sp.getInt("horaManana", d.horaManana),
            horaTarde = sp.getInt("horaTarde", d.horaTarde),
            horaNoche = sp.getInt("horaNoche", d.horaNoche),
            horariosExtra = (sp.getString("horariosExtra", "") ?: "").split(';').mapNotNull { par ->
                val m = par.substringBefore(':', "").toIntOrNull(); val id = par.substringAfter(':', "")
                if (m != null && id.isNotBlank()) (m.coerceIn(0, 1439)) to id else null
            },
            ciudadSol = sp.getString("ciudadSol", d.ciudadSol) ?: d.ciudadSol,
            transicionMin = sp.getInt("transicionMin", d.transicionMin),
            intensidadAmbiente = sp.getFloat("intensidadAmbiente", d.intensidadAmbiente),
            acentoAmbiente = sp.getBoolean("acentoAmbiente", d.acentoAmbiente),
            temasPropios = Ambiente.temasPropiosDeJson(sp.getString("temasPropios", "[]")),
            neonModo = enumDe("neonModo", d.neonModo),
            neonColores = (sp.getString("neonColores", null)?.split(',')?.mapNotNull { it.toLongOrNull() })?.takeIf { it.isNotEmpty() } ?: d.neonColores,
            neonGrosor = sp.getFloat("neonGrosor", d.neonGrosor),
            neonBrillo = sp.getFloat("neonBrillo", d.neonBrillo),
            neonMovimiento = sp.getBoolean("neonMovimiento", d.neonMovimiento),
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
            .putBoolean("conexionV10", true)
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
            .putInt("calidadEfecto", n.calidadEfecto)
            .putString("colorEfecto", n.colorEfecto.name)
            .putFloat("luzIntensidad", n.luzIntensidad)
            .putString("resalte", n.resalte.name)
            .putFloat("resalteFuerza", n.resalteFuerza)
            .putBoolean("tonoNatural", n.tonoNatural)
            .putString("estiloKaraoke", n.estiloKaraoke.name)
            .putString("fuenteLetra", n.fuenteLetra.name)
            .putLong("colorLetra", n.colorLetra)
            .putFloat("intensidadColor", n.intensidadColor)
            .putInt("grosorLetra", n.grosorLetra)
            .putFloat("contornoLetra", n.contornoLetra)
            .putLong("colorContorno", n.colorContorno)
            .putFloat("sombraLetra", n.sombraLetra)
            .putFloat("brilloLetra", n.brilloLetra)
            .putBoolean("alinearIzquierda", n.alinearIzquierda)
            .putFloat("opacidadOtras", n.opacidadOtras)
            .putString("modoTraduccion", n.modoTraduccion.name)
            .putBoolean("traducirSolo", n.traducirSolo)
            .putBoolean("eqEncendido", n.eqEncendido)
            .putString("eqBandas", n.eqBandas.joinToString(","))
            .putString("eqManual", n.eqManual.joinToString(","))
            .putString("eqElegido", n.eqElegido)
            .putFloat("refuerzoGraves", n.refuerzoGraves)
            .putFloat("espacio", n.espacio)
            .putBoolean("volumenParejo", n.volumenParejo)
            .putInt("transicionSeg", n.transicionSeg)
            .putString("misSonidos", n.misSonidos.entries.joinToString(";") { "${it.key.replace(";", "").replace("=", "")}=${it.value.joinToString(",")}" })
            .putBoolean("desvanecer", n.desvanecer)
            .putInt("desvanecerSeg", n.desvanecerSeg)
            .putFloat("volumenFinal", n.volumenFinal)
            .putString("alTerminar", n.alTerminar.name)
            .putFloat("karaokeVoz", n.karaokeVoz)
            .putFloat("karaokeMusica", n.karaokeMusica)
            .putBoolean("karaokeMaxima2", n.karaokeMaxima)
            .putBoolean("gestosVideo", n.gestosVideo)
            .putBoolean("ventanaFlotante", n.ventanaFlotante)
            .putLong("acento", n.acento)
            .putString("coloresRecientes", n.coloresRecientes.take(12).joinToString(","))
            .putString("coloresEspeciales", n.coloresEspeciales.entries.joinToString(";") { "${it.key}=${it.value}" })
            .putString("ordenCarpetas", n.ordenCarpetas.entries.joinToString(";") { "${it.key}=${it.value.name}" })
            .putString("ordenTodas", n.ordenTodas.name)
            .putString("estiloBotones", n.estiloBotones.name)
            .putString("estiloBarra", n.estiloBarra.name)
            .putFloat("widgetOpacidad", n.widgetOpacidad)
            .putBoolean("widgetLetra", n.widgetLetra)
            .putBoolean("widgetFondoPortada", n.widgetFondoPortada)
            .putInt("widgetDiseno", n.widgetDiseno)
            .putLong("widgetColor", n.widgetColor)
            .putBoolean("widgetBarra", n.widgetBarra).putBoolean("widgetDiez", n.widgetDiez).putBoolean("widgetPasar", n.widgetPasar).putBoolean("widgetMic", n.widgetMic)
            .putBoolean("widgetBotonesCristal", n.widgetBotonesCristal).putInt("widgetCarpetas", n.widgetCarpetas)
            .putString("ambienteModo", n.ambienteModo.name)
            .putString("horariosExtra", n.horariosExtra.joinToString(";") { "${it.first}:${it.second}" })
            .putString("ambienteManana", n.ambienteManana)
            .putString("ambienteTarde", n.ambienteTarde)
            .putString("ambienteNoche", n.ambienteNoche)
            .putString("ambienteFijo", n.ambienteFijo)
            .putInt("horaManana", n.horaManana)
            .putInt("horaTarde", n.horaTarde)
            .putInt("horaNoche", n.horaNoche)
            .putString("ciudadSol", n.ciudadSol)
            .putInt("transicionMin", n.transicionMin)
            .putFloat("intensidadAmbiente", n.intensidadAmbiente)
            .putBoolean("acentoAmbiente", n.acentoAmbiente)
            .putString("temasPropios", Ambiente.temasPropiosAJson(n.temasPropios))
            .putString("neonModo", n.neonModo.name)
            .putString("neonColores", n.neonColores.joinToString(","))
            .putFloat("neonGrosor", n.neonGrosor)
            .putFloat("neonBrillo", n.neonBrillo)
            .putBoolean("neonMovimiento", n.neonMovimiento)
            .putInt("ultimaVersionVista", n.ultimaVersionVista)
            .apply()
        _ajustes.value = n
    }

    /** Guarda un color recién usado (para ofrecerlo rápido después). */
    fun recordarColor(c: Long) = cambiar { a -> a.copy(coloresRecientes = (listOf(c) + a.coloresRecientes.filter { it != c }).take(12)) }
}

/** Ecualizaciones listas (dB en 31, 62, 125, 250, 500 Hz, 1, 2, 4, 8 y 16 kHz). */
object Presets {
    /** Más marcados que antes (×1.5): ahora se OYE la diferencia entre un estilo y otro. */
    val lista: List<Pair<String, List<Float>>> = listOf(
        "Plano" to listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
        "Banda sinaloense" to listOf(6f, 7.5f, 4.5f, 0f, -1.5f, 1.5f, 4.5f, 4.5f, 3f, 1.5f),
        "Norteño" to listOf(3f, 4.5f, 3f, 1.5f, 0f, 3f, 4.5f, 3f, 1.5f, 0f),
        "Corridos tumbados" to listOf(7.5f, 6f, 3f, -1.5f, -1.5f, 1.5f, 3f, 4.5f, 4.5f, 3f),
        "Mariachi" to listOf(0f, 1.5f, 1.5f, 0f, 1.5f, 3f, 4.5f, 4.5f, 3f, 1.5f),
        "Baladas" to listOf(1.5f, 1.5f, 0f, 0f, 1.5f, 3f, 3f, 1.5f, 1.5f, 0f),
        "Urbano y reggaetón" to listOf(9f, 7.5f, 4.5f, 0f, -3f, -1.5f, 1.5f, 3f, 3f, 3f),
        "Pop" to listOf(-1.5f, 1.5f, 3f, 4.5f, 3f, 0f, -1.5f, 1.5f, 3f, 3f),
        "Rock" to listOf(6f, 4.5f, 1.5f, -1.5f, -3f, 0f, 3f, 4.5f, 6f, 6f),
        "Electrónica" to listOf(9f, 7.5f, 3f, 0f, -1.5f, 0f, 1.5f, 3f, 6f, 7.5f),
        "Voz clara" to listOf(-3f, -3f, -1.5f, 0f, 3f, 6f, 6f, 4.5f, 1.5f, 0f),
        "Graves potentes" to listOf(12f, 10.5f, 7.5f, 3f, 0f, 0f, 0f, 0f, 0f, 0f),
        "De noche (volumen bajo)" to listOf(7.5f, 6f, 3f, 0f, 0f, 0f, 1.5f, 3f, 4.5f, 4.5f),
        "Audífonos" to listOf(3f, 3f, 1.5f, 0f, 0f, 0f, 1.5f, 3f, 3f, 1.5f),
        "Bocina del celular" to listOf(-6f, -3f, 0f, 3f, 3f, 1.5f, 1.5f, 3f, 1.5f, 0f),
    )

    /** Si guardaste un estilo de la versión anterior (más suave), se pasa al nuevo. */
    fun migrar(b: List<Float>): List<Float> =
        lista.firstOrNull { (_, v) -> v.zip(b).all { (x, y) -> kotlin.math.abs(x / 1.5f - y) < .3f } && v.any { it != 0f } }?.second ?: b

    const val MANUAL = "Manual"
    const val MAXIMO_MIOS = 10

    /** Cuál está escogido (si nunca se escogió, se adivina por la curva). */
    fun elegido(a: Ajustes): String = a.eqElegido.ifBlank { nombreDe(a.eqBandas, a.misSonidos).let { if (it == "Personalizado") MANUAL else it } }

    fun valoresDe(nombre: String, a: Ajustes): List<Float>? =
        if (nombre == MANUAL) a.eqManual else a.misSonidos[nombre] ?: lista.firstOrNull { it.first == nombre }?.second

    fun nombreDe(b: List<Float>, mios: Map<String, List<Float>>): String =
        (mios.entries.map { it.key to it.value } + lista).firstOrNull { (_, v) -> v.zip(b).all { (x, y) -> kotlin.math.abs(x - y) < .05f } }?.first
            ?: "Personalizado"
}

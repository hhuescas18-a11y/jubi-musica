package com.vidayretiroconh.jubimusica.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Dónde se acomoda la letra respecto al video o la portada. */
enum class DistLetra { DEBAJO, ENCIMA, IZQUIERDA, DERECHA, SOLO_LETRA }

/** Cómo se ajusta el video a la pantalla. */
enum class AjusteVideo { COMPLETO, LLENAR }

data class Ajustes(
    val raiz: String? = null,
    val nombre: String = "",
    val escalaLetra: Float = 1.15f,      // tamaño de toda la letra de la app
    val tamanoLetraCancion: Float = 1f,  // tamaño extra para la letra de las canciones
    val modoSinDatos: Boolean = false,
    val buscarLetrasAlAgregar: Boolean = true,
    val bienvenidaHecha: Boolean = false,
    // ── Tanda 1: reproductor ──
    val pantallaCompleta: Boolean = true,      // esconde la barra de la hora y la de navegación
    val ocultarControlesSeg: Int = 3,          // 0 = nunca se esconden
    val flechitaVisible: Boolean = true,       // flechita para volver a mostrar los controles
    val dobleToque: Boolean = true,            // doble toque a los lados: ±10 s
    val escalaControles: Float = 1f,           // 0.7 a 1.3
    val vibracion: Int = 2,                    // 0 apagada · 1 suave · 2 normal · 3 fuerte
    val distVertical: DistLetra = DistLetra.DEBAJO,
    val distHorizontal: DistLetra = DistLetra.DERECHA,
    val proporcionVideo: Float = .5f,          // parte de la pantalla para el video al dividir
    val ajusteVideo: AjusteVideo = AjusteVideo.COMPLETO,
    val tiempoRestante: Boolean = false,       // mostrar "-2:54" en vez de la duración
    val ultimaVersionVista: Int = 0,
)

class Preferencias(context: Context) {
    private val sp = context.getSharedPreferences("jubi_ajustes", Context.MODE_PRIVATE)
    private val _ajustes = MutableStateFlow(leer())
    val ajustes: StateFlow<Ajustes> = _ajustes.asStateFlow()

    private inline fun <reified E : Enum<E>> enumDe(clave: String, def: E): E =
        runCatching { enumValueOf<E>(sp.getString(clave, def.name) ?: def.name) }.getOrDefault(def)

    private fun leer(): Ajustes {
        val d = Ajustes()
        return Ajustes(
            raiz = sp.getString("raiz", null),
            nombre = sp.getString("nombre", "") ?: "",
            escalaLetra = sp.getFloat("escalaLetra", d.escalaLetra),
            tamanoLetraCancion = sp.getFloat("tamanoLetraCancion", d.tamanoLetraCancion),
            modoSinDatos = sp.getBoolean("modoSinDatos", d.modoSinDatos),
            buscarLetrasAlAgregar = sp.getBoolean("buscarLetrasAlAgregar", d.buscarLetrasAlAgregar),
            bienvenidaHecha = sp.getBoolean("bienvenidaHecha", d.bienvenidaHecha),
            pantallaCompleta = sp.getBoolean("pantallaCompleta", d.pantallaCompleta),
            ocultarControlesSeg = sp.getInt("ocultarControlesSeg", d.ocultarControlesSeg),
            flechitaVisible = sp.getBoolean("flechitaVisible", d.flechitaVisible),
            dobleToque = sp.getBoolean("dobleToque", d.dobleToque),
            escalaControles = sp.getFloat("escalaControles", d.escalaControles),
            vibracion = sp.getInt("vibracion", d.vibracion),
            distVertical = enumDe("distVertical", d.distVertical),
            distHorizontal = enumDe("distHorizontal", d.distHorizontal),
            proporcionVideo = sp.getFloat("proporcionVideo", d.proporcionVideo),
            ajusteVideo = enumDe("ajusteVideo", d.ajusteVideo),
            tiempoRestante = sp.getBoolean("tiempoRestante", d.tiempoRestante),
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
            .putBoolean("modoSinDatos", n.modoSinDatos)
            .putBoolean("buscarLetrasAlAgregar", n.buscarLetrasAlAgregar)
            .putBoolean("bienvenidaHecha", n.bienvenidaHecha)
            .putBoolean("pantallaCompleta", n.pantallaCompleta)
            .putInt("ocultarControlesSeg", n.ocultarControlesSeg)
            .putBoolean("flechitaVisible", n.flechitaVisible)
            .putBoolean("dobleToque", n.dobleToque)
            .putFloat("escalaControles", n.escalaControles)
            .putInt("vibracion", n.vibracion)
            .putString("distVertical", n.distVertical.name)
            .putString("distHorizontal", n.distHorizontal.name)
            .putFloat("proporcionVideo", n.proporcionVideo)
            .putString("ajusteVideo", n.ajusteVideo.name)
            .putBoolean("tiempoRestante", n.tiempoRestante)
            .putInt("ultimaVersionVista", n.ultimaVersionVista)
            .apply()
        _ajustes.value = n
    }
}

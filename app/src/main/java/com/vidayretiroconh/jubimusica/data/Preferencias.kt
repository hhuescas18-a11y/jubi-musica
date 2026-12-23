package com.vidayretiroconh.jubimusica.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Ajustes(
    val raiz: String? = null,
    val nombre: String = "",
    val escalaLetra: Float = 1.15f,   // tamaño de toda la letra de la app
    val tamanoLetraCancion: Float = 1f, // tamaño extra para la letra de las canciones
    val modoSinDatos: Boolean = false,
    val buscarLetrasAlAgregar: Boolean = true,
    val bienvenidaHecha: Boolean = false,
)

class Preferencias(context: Context) {
    private val sp = context.getSharedPreferences("jubi_ajustes", Context.MODE_PRIVATE)
    private val _ajustes = MutableStateFlow(leer())
    val ajustes: StateFlow<Ajustes> = _ajustes.asStateFlow()

    private fun leer() = Ajustes(
        raiz = sp.getString("raiz", null),
        nombre = sp.getString("nombre", "") ?: "",
        escalaLetra = sp.getFloat("escalaLetra", 1.15f),
        tamanoLetraCancion = sp.getFloat("tamanoLetraCancion", 1f),
        modoSinDatos = sp.getBoolean("modoSinDatos", false),
        buscarLetrasAlAgregar = sp.getBoolean("buscarLetrasAlAgregar", true),
        bienvenidaHecha = sp.getBoolean("bienvenidaHecha", false),
    )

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
            .apply()
        _ajustes.value = n
    }
}

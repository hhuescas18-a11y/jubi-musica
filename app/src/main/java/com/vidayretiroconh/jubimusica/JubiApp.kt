package com.vidayretiroconh.jubimusica

import android.app.Application
import com.vidayretiroconh.jubimusica.data.Biblioteca
import com.vidayretiroconh.jubimusica.data.Preferencias
import com.vidayretiroconh.jubimusica.playback.Sonido
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

class JubiApp : Application() {
    lateinit var prefs: Preferencias
        private set
    lateinit var biblioteca: Biblioteca
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = Preferencias(this)
        biblioteca = Biblioteca(this, prefs)
        // el sonido (ecualizador y efectos) sigue lo que diga Ajustes, aunque la pantalla esté cerrada
        MainScope().launch {
            prefs.ajustes.collect { a ->
                Sonido.poner(a.eqBandas.toFloatArray(), a.refuerzoGraves, a.espacio, a.volumenParejo, a.eqEncendido)
                Sonido.voz = a.karaokeVoz; Sonido.musica = a.karaokeMusica
            }
        }
    }
}

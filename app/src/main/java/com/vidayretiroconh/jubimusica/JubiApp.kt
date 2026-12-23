package com.vidayretiroconh.jubimusica

import android.app.Application
import com.vidayretiroconh.jubimusica.data.Biblioteca
import com.vidayretiroconh.jubimusica.data.Preferencias

class JubiApp : Application() {
    lateinit var prefs: Preferencias
        private set
    lateinit var biblioteca: Biblioteca
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = Preferencias(this)
        biblioteca = Biblioteca(this, prefs)
    }
}

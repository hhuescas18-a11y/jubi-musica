package com.vidayretiroconh.jubimusica

import android.app.Application
import com.vidayretiroconh.jubimusica.data.Biblioteca
import com.vidayretiroconh.jubimusica.data.Preferencias
import com.vidayretiroconh.jubimusica.playback.Sonido
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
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
        // el ADN de todas las canciones se estudia solo, en segundo plano (la voz, solo cargando)
        runCatching { com.vidayretiroconh.jubimusica.data.ServicioAdn.programar(this) }
        // Fiesta Cocoteando: si la app se cerró de golpe en plena fiesta, revive con el mismo código (los invitados se reconectan solos)
        runCatching {
            com.vidayretiroconh.jubimusica.fiesta.Fiesta.debeRevivir(this)?.let { cod ->
                if (com.vidayretiroconh.jubimusica.fiesta.Fiesta.abrir(this, cod)) com.vidayretiroconh.jubimusica.fiesta.Fiesta.arrancar(this)
            }
        }
        // el sonido (ecualizador y efectos) sigue lo que diga Ajustes, aunque la pantalla esté cerrada
        // el widget cambia de colores en cuanto cambias tu ambiente (sin esperar el cuarto de hora)
        MainScope().launch {
            prefs.ajustes.map { a -> listOf(a.ambienteModo, a.ambienteManana, a.ambienteTarde, a.ambienteNoche, a.ambienteFijo, a.horaManana, a.horaTarde, a.horaNoche, a.ciudadSol, a.temasPropios) }
                .distinctUntilChanged().drop(1).collect { com.vidayretiroconh.jubimusica.widget.Widgets.actualizar(this@JubiApp) }
        }
        MainScope().launch {
            prefs.ajustes.collect { a ->
                Sonido.poner(a.eqBandas.toFloatArray(), a.refuerzoGraves, a.espacio, a.volumenParejo, a.eqEncendido)
                Sonido.voz = a.karaokeVoz; Sonido.musica = a.karaokeMusica
            }
        }
    }
}

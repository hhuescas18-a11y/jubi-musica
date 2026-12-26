package com.vidayretiroconh.jubimusica.fiesta

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * «El Wi-Fi de la fiesta»: tu celular crea su propia red SOLO para la fiesta.
 * No comparte tu internet (nadie gasta tus datos) y no necesita el Wi-Fi de nadie.
 * Los invitados se conectan escaneando un QR, sin escribir la contraseña.
 */
object WifiFiesta {

    data class Red(val nombre: String, val clave: String)

    sealed class Estado {
        data object Apagado : Estado()
        data object Prendiendo : Estado()
        data class Prendido(val red: Red) : Estado()
        data class Fallo(val porque: String) : Estado()
    }

    private val _estado = MutableStateFlow<Estado>(Estado.Apagado)
    val estado: StateFlow<Estado> = _estado.asStateFlow()

    private var reserva: WifiManager.LocalOnlyHotspotReservation? = null

    /** Los permisos que pide Android para crear la red (en Android 13+ solo «aparatos cercanos», sin ubicación). */
    fun permisos(): Array<String> =
        if (Build.VERSION.SDK_INT >= 33) arrayOf("android.permission.NEARBY_WIFI_DEVICES")
        else arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)

    @SuppressLint("MissingPermission")
    fun prender(ctx: Context) {
        if (_estado.value is Estado.Prendido || _estado.value is Estado.Prendiendo) return
        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: run { _estado.value = Estado.Fallo("Este celular no tiene Wi-Fi."); return }
        _estado.value = Estado.Prendiendo
        runCatching {
            wm.startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(r: WifiManager.LocalOnlyHotspotReservation) {
                    reserva = r
                    val red = if (Build.VERSION.SDK_INT >= 30) {
                        val c = r.softApConfiguration
                        val nombre = if (Build.VERSION.SDK_INT >= 33) c.wifiSsid?.toString()?.trim('"') else @Suppress("DEPRECATION") c.ssid
                        Red(nombre ?: "", c.passphrase ?: "")
                    } else {
                        @Suppress("DEPRECATION") val c = r.wifiConfiguration
                        @Suppress("DEPRECATION") Red(c?.SSID?.trim('"') ?: "", c?.preSharedKey?.trim('"') ?: "")
                    }
                    _estado.value = Estado.Prendido(red)
                    // la dirección del celular en su propia red (tarda un instante en aparecer)
                    buscarIp(0)
                }
                override fun onStopped() { reserva = null; _estado.value = Estado.Apagado; Fiesta.ipPuntoDeAcceso = null; Fiesta.refrescarRed() }
                override fun onFailed(reason: Int) {
                    _estado.value = Estado.Fallo(
                        when (reason) {
                            ERROR_TETHERING_DISALLOWED -> "Tu celular no permite crear redes (lo bloqueó tu compañía o un ajuste)."
                            ERROR_INCOMPATIBLE_MODE -> "Apaga tu punto de acceso normal e intenta otra vez."
                            ERROR_NO_CHANNEL -> "No hubo canal libre para la red. Intenta otra vez."
                            else -> "No se pudo crear la red de la fiesta. Intenta otra vez."
                        },
                    )
                }
            }, Handler(Looper.getMainLooper()))
        }.onFailure { _estado.value = Estado.Fallo(if (it is SecurityException) "Falta el permiso de «Aparatos cercanos»." else "No se pudo crear la red de la fiesta.") }
    }

    private fun buscarIp(intento: Int) {
        val ip = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback && (it.name.startsWith("swlan") || it.name.startsWith("ap") || it.name.startsWith("wlan1") || it.name.startsWith("softap")) }
                .flatMap { it.inetAddresses.toList() }.firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
        }.getOrNull()
        if (ip != null) { Fiesta.ipPuntoDeAcceso = ip; Fiesta.refrescarRed() }
        else if (intento < 10) Handler(Looper.getMainLooper()).postDelayed({ buscarIp(intento + 1) }, 500)
    }

    fun apagar() {
        runCatching { reserva?.close() }
        reserva = null
        Fiesta.ipPuntoDeAcceso = null
        if (_estado.value !is Estado.Apagado) { _estado.value = Estado.Apagado; Fiesta.refrescarRed() }
    }
}

package com.vidayretiroconh.jubimusica.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class TipoRed { WIFI, DATOS, NINGUNA }

/** Qué conexión hay ahorita y cómo abrir YouTube en Brave (sin anuncios). */
object Red {
    const val BRAVE = "com.brave.browser"

    // ───────── la ÚNICA puerta de la app hacia internet ─────────
    /** Lo que eligió el usuario en Ajustes › Internet y datos (se actualiza solo). */
    @Volatile var politica: Conexion = Conexion.WIFI
    @Volatile var app: Context? = null

    /** ¿Se puede salir a internet AHORITA, respetando lo que eligió el usuario? */
    fun permitido(): Boolean = redPermitida() != null || (politica == Conexion.TODAS && app == null)

    /** La red por la que se puede salir: con «Solo Wi-Fi» SOLO un Wi-Fi con internet (nunca los datos). */
    private fun redPermitida(): android.net.Network? {
        if (politica == Conexion.NUNCA) return null
        val cm = app?.getSystemService(ConnectivityManager::class.java) ?: return null
        val redes = runCatching { cm.allNetworks.toList() }.getOrDefault(emptyList())
        fun buena(n: android.net.Network, wifi: Boolean): Boolean {
            val c = cm.getNetworkCapabilities(n) ?: return false
            if (!c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) || !c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return false
            val esWifi = c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            return !wifi || esWifi
        }
        // primero siempre el Wi-Fi (aunque se permitan datos: así se gastan los menos datos posibles)
        redes.firstOrNull { buena(it, true) }?.let { return it }
        if (politica == Conexion.TODAS) return cm.activeNetwork?.takeIf { buena(it, false) }
        return null
    }

    /**
     * Abre una conexión a internet por la red permitida. Con «Solo Wi-Fi» va AMARRADA al Wi-Fi:
     * aunque el Wi-Fi se caiga a medio camino, nunca se pasa a tus datos móviles.
     * Lanza un error si no se permite usar internet ahorita.
     */
    fun abrirHttp(url: String): HttpURLConnection {
        val red = redPermitida() ?: throw java.io.IOException("Internet no permitido ahorita (${politica.name})")
        return red.openConnection(URL(url)) as HttpURLConnection
    }

    fun tipo(ctx: Context): TipoRed {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return TipoRed.NINGUNA
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return TipoRed.NINGUNA
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> TipoRed.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> TipoRed.DATOS
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> TipoRed.WIFI
            else -> TipoRed.NINGUNA
        }
    }

    fun hayBrave(ctx: Context): Boolean = runCatching { ctx.packageManager.getPackageInfo(BRAVE, 0); true }.getOrDefault(false)

    /** Búsqueda en YouTube; [recientes] ordena por fecha de subida (lo más nuevo primero). */
    fun youtube(busqueda: String, recientes: Boolean = false): String =
        "https://www.youtube.com/results?search_query=" + URLEncoder.encode(busqueda, "UTF-8") + if (recientes) "&sp=CAI%253D" else ""

    /** Abre en Brave; si no está, en el navegador que tengas. Devuelve false si no hubo con qué. */
    fun abrir(ctx: Context, url: String, enBrave: Boolean = true): Boolean {
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (enBrave && hayBrave(ctx)) {
            try { ctx.startActivity(Intent(i).setPackage(BRAVE)); return true } catch (_: ActivityNotFoundException) { }
        }
        return try { ctx.startActivity(i); true } catch (_: ActivityNotFoundException) { false }
    }

    fun instalarBrave(ctx: Context) {
        abrir(ctx, "market://details?id=$BRAVE", enBrave = false) || abrir(ctx, "https://play.google.com/store/apps/details?id=$BRAVE", enBrave = false)
    }
}

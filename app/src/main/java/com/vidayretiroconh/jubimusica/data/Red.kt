package com.vidayretiroconh.jubimusica.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import java.net.URLEncoder

enum class TipoRed { WIFI, DATOS, NINGUNA }

/** Qué conexión hay ahorita y cómo abrir YouTube en Brave (sin anuncios). */
object Red {
    const val BRAVE = "com.brave.browser"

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

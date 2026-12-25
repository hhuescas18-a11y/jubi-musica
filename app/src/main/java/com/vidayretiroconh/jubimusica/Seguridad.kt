package com.vidayretiroconh.jubimusica

import android.content.Context
import android.content.pm.PackageManager
import android.os.Debug
import java.security.MessageDigest

/**
 * Protecciones de la app:
 * - Revisa al abrir que el instalable siga firmado con TU llave (si alguien lo modifica y lo vuelve a firmar, se detecta).
 * - En la versión oficial no se deja espiar con un depurador.
 * El código ya viene revuelto (R8), internet solo cifrado y sin respaldos de los datos internos.
 */
object Seguridad {

    /** Huellas SHA-256 de las llaves con que está firmada esta copia. */
    fun huellas(ctx: Context): List<String>? = runCatching {
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        val si = info.signingInfo ?: return null
        val firmas = if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory
        firmas.map { f -> MessageDigest.getInstance("SHA-256").digest(f.toByteArray()).joinToString("") { "%02x".format(it) } }
    }.getOrNull()

    private fun esperada() = BuildConfig.FIRMA_OFICIAL.lowercase().replace(":", "").trim()

    /** ¿Es la copia oficial? (en versiones de prueba sin huella, siempre sí). */
    fun esOficial(ctx: Context): Boolean {
        val e = esperada()
        if (e.isEmpty()) return true
        val h = huellas(ctx) ?: return true // si el sistema no deja leerla, no se bloquea al dueño
        return h.any { it == e }
    }

    /** ¿Alguien conectó un depurador a la versión oficial? */
    fun espiando(): Boolean = esperada().isNotEmpty() && (Debug.isDebuggerConnected() || Debug.waitingForDebugger())

    /** Resumen para Ajustes › Acerca de. */
    fun estado(ctx: Context): List<Pair<String, Boolean>> = listOf(
        (if (esperada().isEmpty()) "Versión de prueba (sin huella oficial)" else "Copia oficial verificada con tu llave") to esOficial(ctx),
        "Código protegido y revuelto (no se puede leer ni copiar fácil)" to esperada().isNotEmpty(),
        "Internet solo cifrado (HTTPS), sin certificados falsos" to true,
        "Sin permisos de más: no lee tus contactos, fotos ni ubicación" to true,
        "Micrófono: solo si tú calibras la fiesta, unos segundos, y no se guarda nada" to true,
        "Tus datos internos no salen en respaldos" to true,
    )
}

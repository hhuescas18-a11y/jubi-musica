package com.vidayretiroconh.jubimusica.data

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Traductor que trabaja dentro del celular (ML Kit de Google, gratis y sin anuncios).
 * La primera vez baja el modelo del idioma (unos 30 MB); después traduce sin internet.
 */
object Traductor {

    private suspend fun <T> Task<T>.esperar(): T? = suspendCancellableCoroutine { c ->
        addOnSuccessListener { if (c.isActive) c.resume(it) }
        addOnFailureListener { if (c.isActive) c.resume(null) }
    }

    /** Idioma de la letra (código como "en", "de") o null si no se sabe. */
    suspend fun idioma(texto: String): String? {
        if (texto.isBlank()) return null
        val r = runCatching { LanguageIdentification.getClient().identifyLanguage(texto.take(1500)).esperar() }.getOrNull()
        return r?.takeIf { it != "und" }?.substringBefore('-')
    }

    fun soportado(codigo: String) = TranslateLanguage.fromLanguageTag(codigo) != null

    /** Nombre del idioma en español, p. ej. "Alemán". */
    fun nombre(codigo: String): String =
        Locale(codigo).getDisplayLanguage(Locale("es")).replaceFirstChar { it.titlecase(Locale("es")) }.ifBlank { codigo }

    /** Traduce línea por línea. Devuelve null si no se pudo (sin modelo y sin internet permitido, etc.). */
    suspend fun traducir(lineas: List<String>, desde: String, a: String, soloWifi: Boolean): List<String>? {
        val src = TranslateLanguage.fromLanguageTag(desde) ?: return null
        val dst = TranslateLanguage.fromLanguageTag(a) ?: return null
        if (src == dst) return lineas
        val t = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(src).setTargetLanguage(dst).build())
        try {
            val cond = DownloadConditions.Builder().apply { if (soloWifi) requireWifi() }.build()
            if (runCatching { t.downloadModelIfNeeded(cond).esperar() }.isFailure) return null
            // si la descarga falló, esperar() devolvió null pero sin excepción: se prueba traducir una línea
            val res = ArrayList<String>(lineas.size)
            for (l in lineas) {
                if (l.isBlank()) { res += ""; continue }
                res += t.translate(l).esperar() ?: return null
            }
            return res
        } finally {
            t.close()
        }
    }
}

package com.vidayretiroconh.jubimusica.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.staticCompositionLocalOf

/** Tipos de toque: cada botón vibra distinto según lo que hace. */
enum class Toque {
    LIGERO,   // pasar por opciones, chips, mover barras
    CLIC,     // botones normales
    FUERTE,   // botones principales (reproducir, agregar)
    TOPE,     // se llegó al máximo o al mínimo
    EXITO,    // algo se guardó o terminó bien
}

/**
 * Vibración con 4 niveles elegibles en Ajustes:
 * 0 apagada · 1 suave · 2 normal · 3 fuerte.
 */
object Haptica {
    private fun vibrador(ctx: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)

    fun vibrar(ctx: Context, nivel: Int, t: Toque) {
        if (nivel <= 0) return
        val v = vibrador(ctx) ?: return
        if (!v.hasVibrator()) return
        val efecto: VibrationEffect = when (nivel) {
            1 -> when (t) {
                Toque.LIGERO, Toque.CLIC -> pre(VibrationEffect.EFFECT_TICK)
                Toque.FUERTE, Toque.EXITO -> pre(VibrationEffect.EFFECT_CLICK)
                Toque.TOPE -> VibrationEffect.createWaveform(longArrayOf(0, 12, 60, 12), -1)
            }
            3 -> when (t) {
                Toque.LIGERO -> pre(VibrationEffect.EFFECT_CLICK)
                Toque.CLIC -> pre(VibrationEffect.EFFECT_HEAVY_CLICK)
                Toque.FUERTE -> uno(45, 255, v)
                Toque.TOPE -> VibrationEffect.createWaveform(longArrayOf(0, 40, 70, 40), -1)
                Toque.EXITO -> VibrationEffect.createWaveform(longArrayOf(0, 25, 50, 60), -1)
            }
            else -> when (t) {
                Toque.LIGERO -> pre(VibrationEffect.EFFECT_TICK)
                Toque.CLIC -> pre(VibrationEffect.EFFECT_CLICK)
                Toque.FUERTE -> pre(VibrationEffect.EFFECT_HEAVY_CLICK)
                Toque.TOPE -> pre(VibrationEffect.EFFECT_DOUBLE_CLICK)
                Toque.EXITO -> VibrationEffect.createWaveform(longArrayOf(0, 18, 50, 35), -1)
            }
        }
        runCatching { v.vibrate(efecto) }
    }

    private fun pre(id: Int) = VibrationEffect.createPredefined(id)

    private fun uno(ms: Long, fuerza: Int, v: Vibrator) =
        if (v.hasAmplitudeControl()) VibrationEffect.createOneShot(ms, fuerza)
        else VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)
}

/** Cualquier pantalla llama LocalVibrar.current(Toque.CLIC) y respeta el nivel elegido. */
val LocalVibrar = staticCompositionLocalOf<(Toque) -> Unit> { {} }

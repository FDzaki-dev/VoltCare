package com.voltcare.app.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Batch 1.0.20: getar konfirmasi saklar yang TERASA di HP. Sengaja memakai `Vibrator` langsung dengan amplitudo
 * maksimum, bukan `performHapticFeedback`/efek bawaan (`EFFECT_CLICK` dkk): efek bawaan bergantung tuning OEM dan
 * pengaturan "touch feedback" sistem, sehingga di sebagian perangkat lemah atau tidak bergetar sama sekali.
 * Izin `VIBRATE` sudah ada di manifest. Nyala = dua denyut pendek, mati = satu denyut; keduanya tak berulang.
 */
object HapticHelper {

    private const val PULSE_MS = 40L
    private const val GAP_MS = 60L
    private const val MAX_AMPLITUDE = 255
    private const val TAP_MS = 55L

    fun toggle(context: Context, on: Boolean) {
        try {
            val vibrator = currentVibrator(context) ?: return
            if (!vibrator.hasVibrator()) return
            val effect = if (on) {
                VibrationEffect.createWaveform(
                    longArrayOf(0L, PULSE_MS, GAP_MS, PULSE_MS),
                    intArrayOf(0, MAX_AMPLITUDE, 0, MAX_AMPLITUDE),
                    -1
                )
            } else {
                VibrationEffect.createOneShot(PULSE_MS + GAP_MS / 2, MAX_AMPLITUDE)
            }
            vibrator.vibrate(effect)
        } catch (e: Throwable) {
            // Fail-safe: getar hanya umpan balik, kegagalannya tidak boleh mengganggu saklar.
        }
    }

    /**
     * Batch 1.0.132: ketukan TEGAS untuk tombol/baris/kartu (satu denyut, amplitudo penuh, sedikit lebih panjang dari denyut saklar
     * supaya terasa di motor getar OEM yang lemah). Dipicu saat ketukan SAH (klik), bukan saat jari menyentuh.
     */
    fun tap(context: Context) {
        try {
            val vibrator = currentVibrator(context) ?: return
            if (!vibrator.hasVibrator()) return
            vibrator.vibrate(VibrationEffect.createOneShot(TAP_MS, MAX_AMPLITUDE))
        } catch (e: Throwable) {
            // Fail-safe: getar hanya umpan balik, kegagalannya tidak boleh mengganggu klik.
        }
    }

    private fun currentVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}

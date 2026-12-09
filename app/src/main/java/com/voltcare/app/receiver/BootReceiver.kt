package com.voltcare.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.voltcare.app.service.BatteryMonitorService
import com.voltcare.app.util.CrashLogger

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Batch 1.0.21: MY_PACKAGE_REPLACED = update terpasang (proses lama dimatikan sistem, termasuk
        // BatteryMonitorService) -> jalankan lagi layanan monitor tanpa menunggu app dibuka manual.
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val appContext = context.applicationContext
            // Batch 1.0.22: update/boot MENGHAPUS alarm AlarmManager milik app, dan satu-satunya yang menjadwalkan
            // ulang jaring pengaman ini dulu adalah BatteryMonitorService.onCreate() - bila start service dari
            // sini ditolak sistem, alarm tidak berfungsi sampai app dibuka manual (gejala "pasca update").
            // Jadwalkan LANGSUNG di sini, independen dari berhasil/tidaknya service start.
            AlarmCheckReceiver.schedule(appContext)
            val serviceIntent = Intent(appContext, BatteryMonitorService::class.java)
            try {
                ContextCompat.startForegroundService(appContext, serviceIntent)
            } catch (e: IllegalStateException) {
                Log.w("BootReceiver", "Gagal menjalankan BatteryMonitorService: ${e.message}")
                CrashLogger.logCaught(appContext, "BootReceiver.startForegroundService", e)
            }
        }
    }
}

package com.voltcare.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.voltcare.app.service.BatteryMonitorService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Batch 1.0.21: MY_PACKAGE_REPLACED = update terpasang (proses lama dimatikan sistem, termasuk
        // BatteryMonitorService) -> jalankan lagi layanan monitor tanpa menunggu app dibuka manual.
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val serviceIntent = Intent(context, BatteryMonitorService::class.java)
            try {
                ContextCompat.startForegroundService(context, serviceIntent)
            } catch (e: IllegalStateException) {
                Log.w("BootReceiver", "Gagal menjalankan BatteryMonitorService: ${e.message}")
            }
        }
    }
}

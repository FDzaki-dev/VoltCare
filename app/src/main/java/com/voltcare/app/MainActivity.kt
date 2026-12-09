package com.voltcare.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.voltcare.app.navigation.VoltCareNavGraph
import com.voltcare.app.service.BatteryMonitorService
import com.voltcare.app.ui.theme.VoltCareTheme
import com.voltcare.app.util.AutostartHelper
import com.voltcare.app.util.RecentsHelper

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            startMonitorService()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Paksa perilaku edge-to-edge yang konsisten lintas versi OS (min SDK 29 - target SDK 34).
        // WAJIB dipanggil SEBELUM super.onCreate()/setContent() - lihat dokumentasi insets targetSdk34 Langkah A.
        enableEdgeToEdge()

        super.onCreate(savedInstanceState)

        // Batch 1.0.20: terapkan pilihan saklar "Sembunyikan dari Recent Apps" ke task ini.
        RecentsHelper.applySaved(this)

        // Batch 1.0.22: HARUS sebelum prompt di bawah (membaca flag lama sebelum promptAutostartIfNeeded() menyetelnya).
        migratePromptFlagsIfNeeded()
        ensureNotificationPermissionThenStartService()
        requestIgnoreBatteryOptimization()
        promptAutostartIfNeeded()
        requestExactAlarmPermission()
        requestDndAccessIfNeeded()
        requestFullScreenIntentAccessIfNeeded()

        setContent {
            VoltCareTheme {
                VoltCareNavGraph()
            }
        }
    }

    private fun ensureNotificationPermissionThenStartService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                startMonitorService()
            } else {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            startMonitorService()
        }
    }

    /**
     * Batch 1.0.22 (laporan user: "selalu meminta izin berulang pasca update"): prompt battery
     * optimization, exact alarm, dan full-screen intent SEBELUMNYA dibuka ulang di SETIAP `onCreate()`
     * selama izinnya belum aktif - termasuk tiap tap notifikasi monitor, rotasi, dan peluncuran setelah
     * update - dan ketiganya bisa menumpuk jadi 3 halaman Settings sekaligus. Kini tiap prompt hanya
     * SEKALI seumur data app (flag di `voltcare_prefs`, tetap ada lintas update; pola sama
     * `promptAutostartIfNeeded()`/`requestDndAccessIfNeeded()`). Izin yang belum aktif tidak merusak
     * alur: alarm jatuh ke fallback (exact -> inexact, full-screen -> notifikasi biasa) dan user tetap bisa
     * mengaktifkannya manual di Settings.
     *
     * Hanya SEKALI per key; true = boleh tampilkan prompt sekarang. Flag disetel SEBELUM halaman dibuka.
     */
    private fun claimPromptOnce(key: String): Boolean {
        val prefs = getSharedPreferences("voltcare_prefs", MODE_PRIVATE)
        if (prefs.getBoolean(key, false)) return false
        prefs.edit().putBoolean(key, true).apply()
        return true
    }

    /**
     * Batch 1.0.22: install yang SUDAH pernah dijalankan versi lama (tanda: `autostart_prompted` atau
     * `dnd_access_prompted` sudah true - keduanya disetel di peluncuran pertama) dan sudah berkali-kali
     * diminta izin oleh versi lama TIDAK diminta lagi pasca update: ketiga flag baru langsung dianggap
     * terpakai. Install baru (kedua tanda kosong) tetap dapat prompt sekali.
     */
    private fun migratePromptFlagsIfNeeded() {
        val prefs = getSharedPreferences("voltcare_prefs", MODE_PRIVATE)
        if (prefs.getBoolean(PROMPTS_MIGRATED, false)) return
        val launchedBefore = prefs.getBoolean("autostart_prompted", false) ||
            prefs.getBoolean("dnd_access_prompted", false)
        val editor = prefs.edit()
        if (launchedBefore) {
            editor.putBoolean(PROMPT_BATTERY_OPT, true)
            editor.putBoolean(PROMPT_EXACT_ALARM, true)
            editor.putBoolean(PROMPT_FULL_SCREEN_INTENT, true)
        }
        editor.putBoolean(PROMPTS_MIGRATED, true)
        editor.apply()
    }

    /**
     * Root cause klaim "gak force-stop walau di-swipe" ternyata TIDAK cukup dgn
     * stopWithTask=false + onTaskRemoved() saja (Batch 64) - OEM battery manager
     * (MIUI/ColorOS/OneUI/EMUI) tetap bunuh proses di level scheduler-nya sendiri
     * kalau app belum di-whitelist dari battery optimization. Ini exemption resmi
     * via API standar Android (bukan intent OEM-spesifik yg tidak reliable).
     * Batch 1.0.22: prompt hanya sekali (lihat [claimPromptOnce]).
     */
    private fun requestIgnoreBatteryOptimization() {
        try {
            val pm = getSystemService(PowerManager::class.java) ?: return
            if (!pm.isIgnoringBatteryOptimizations(packageName) && claimPromptOnce(PROMPT_BATTERY_OPT)) {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            }
        } catch (e: Throwable) {
            // Fail-safe: sebagian OEM custom ROM tolak/tidak dukung intent ini - jangan crash.
        }
    }

    /**
     * Gap lanjutan dari klaim force-stop: battery optimization exemption TIDAK
     * menjangkau Autostart Manager OEM. Prompt sekali saja (bukan tiap onCreate)
     * biar tidak nag - user tetap bisa buka manual dari Settings OEM kapan pun.
     */
    private fun promptAutostartIfNeeded() {
        val prefs = getSharedPreferences("voltcare_prefs", MODE_PRIVATE)
        if (prefs.getBoolean("autostart_prompted", false)) return
        prefs.edit().putBoolean("autostart_prompted", true).apply()
        AutostartHelper.openIfKnownOem(this)
    }

    /**
     * Pending Queue #29 (Batch 71): AlarmCheckReceiver.schedule() sudah fallback diam2
     * ke inexact kalau izin ini belum ada - di sini prompt EKSPLISIT ke user via halaman
     * sistem `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` (API 31+), biar safety net alarm
     * seakurat mungkin, bukan nunggu user ke-Doze lalu telat 60s berkali-kali dulu.
     * Batch 1.0.22: manifest kini juga memuat `USE_EXACT_ALARM` (API 33+, otomatis granted & tak bisa
     * dicabut) sehingga `canScheduleExactAlarms()` true di sana dan prompt ini tak muncul sama sekali;
     * di API 31-32 tetap hanya sekali (lihat [claimPromptOnce]).
     */
    private fun requestExactAlarmPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        try {
            val am = getSystemService(AlarmManager::class.java) ?: return
            if (!am.canScheduleExactAlarms() && claimPromptOnce(PROMPT_EXACT_ALARM)) {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            }
        } catch (e: Throwable) {
            // Fail-safe: gagal minta izin tidak boleh crash app - AlarmCheckReceiver ttp fallback inexact.
        }
    }

    /**
     * Pending Queue #44 (Batch 91): channel `battery_alert_alarm` sudah `setBypassDnd(true)`
     * TAPI properti itu TIDAK berefek apa pun sampai user grant izin "Do Not Disturb access"
     * di level sistem (beda dari izin biasa - tidak ada runtime permission dialog, harus lewat
     * halaman Settings khusus).
     *
     * Batch 95 (laporan user, screenshot ROM Transsion XOS): DIREVISI dari re-prompt tiap
     * onCreate() (desain awal Batch 92) ke SEKALI SAJA - pola sama `promptAutostartIfNeeded()`.
     * Root cause TERNYATA bukan celah kode: layar "Akses ke Mode" versi ROM ini HANYA
     * menampilkan app sistem/vendor bawaan (TranfacMode/XHide/dst) - VoltCare (app pihak
     * ketiga) tidak pernah bisa muncul di sana berapa kali pun layar itu dibuka.
     * `isNotificationPolicyAccessGranted()` API-nya tetap reliable dicek (beda dari Autostart
     * yang memang tidak ada API cek statusnya sama sekali) - TAPI di device dgn gap OEM ini,
     * status itu TIDAK PERNAH bisa jadi true lewat jalur ini, jadi re-prompt terus-menerus
     * cuma jadi nag tanpa jalan keluar (persis laporan user: layar itu muncul TIAP app dibuka).
     * Device yang TIDAK kena gap OEM ini (ROM lain, VoltCare beneran muncul di list) tetap
     * cukup 1x prompt - begitu user grant, `isNotificationPolicyAccessGranted()` true & flag
     * sekali-prompt ini toh sudah tidak relevan lagi diperiksa ulang.
     */
    private fun requestDndAccessIfNeeded() {
        try {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            if (manager.isNotificationPolicyAccessGranted) return
            val prefs = getSharedPreferences("voltcare_prefs", MODE_PRIVATE)
            if (prefs.getBoolean("dnd_access_prompted", false)) return
            prefs.edit().putBoolean("dnd_access_prompted", true).apply()
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        } catch (e: Throwable) {
            // Fail-safe: sebagian OEM custom ROM tolak/tidak dukung intent ini - jangan crash.
        }
    }

    /**
     * Pending Queue #45 (Batch 93): `BatteryMonitorService.canUseFullScreenIntent()` &
     * `AlarmCheckReceiver` sudah fail-safe fallback diam-diam ke notifikasi biasa kalau
     * izin ini dicabut user (API 34+, `USE_FULL_SCREEN_INTENT` BISA dicabut manual lewat
     * Settings meski sudah dideklarasikan manifest - beda dari API 33 ke bawah yang selalu
     * granted otomatis). Prompt EKSPLISIT di sini menutup gap itu duluan, pola sama persis
     * `requestDndAccessIfNeeded()`/`requestExactAlarmPermission()` di atas.
     * Batch 1.0.22: DIREVISI dari re-prompt tiap `onCreate()` (desain Batch 93, jadi nag di tiap
     * peluncuran pasca update - laporan user) ke SEKALI SAJA lewat [claimPromptOnce]. Bila user menolak
     * atau OS/OEM menyetel ulang izin ini, alarm tetap jalan: `canUseFullScreenIntent()` di
     * BatteryMonitorService/AlarmCheckReceiver jatuh diam-diam ke notifikasi biasa.
     */
    private fun requestFullScreenIntentAccessIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        try {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            if (!manager.canUseFullScreenIntent() && claimPromptOnce(PROMPT_FULL_SCREEN_INTENT)) {
                val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            }
        } catch (e: Throwable) {
            // Fail-safe: sebagian OEM custom ROM tolak/tidak dukung intent ini - jangan crash.
            // Guard canUseFullScreenIntent() di BatteryMonitorService/AlarmCheckReceiver ttp
            // fallback ke notifikasi biasa terlepas dari hasil prompt ini.
        }
    }

    private fun startMonitorService() {
        val intent = Intent(this, BatteryMonitorService::class.java)
        ContextCompat.startForegroundService(this, intent)
    }

    private companion object {
        // Batch 1.0.22: flag "prompt sudah pernah ditampilkan" di voltcare_prefs (lihat claimPromptOnce()).
        const val PROMPT_BATTERY_OPT = "battery_opt_prompted"
        const val PROMPT_EXACT_ALARM = "exact_alarm_prompted"
        const val PROMPT_FULL_SCREEN_INTENT = "full_screen_intent_prompted"
        const val PROMPTS_MIGRATED = "prompts_v2_migrated"
    }
}

package com.voltcare.app.receiver

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.voltcare.app.AlarmActivity
import com.voltcare.app.VoltCareApplication
import com.voltcare.app.data.db.AppDatabase
import com.voltcare.app.data.db.entity.RuleEntity
import com.voltcare.app.service.BatteryMonitorService
import com.voltcare.app.util.AlarmPlayer
import com.voltcare.app.util.AlertEdgePolicy
import com.voltcare.app.util.AlertEdgeStore
import com.voltcare.app.util.BatteryUtils
import com.voltcare.app.util.CrashLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Jaring pengaman TERAKHIR, INDEPENDEN dari lifecycle BatteryMonitorService.
 * Semua fix sebelumnya (stopWithTask=false, battery optimization exemption,
 * OEM autostart helper, wake lock playback) tetap bergantung pada PROSES
 * service hidup - kalau OS/OEM akhirnya tetap kill proses paksa, alarm ikut
 * mati total. AlarmManager.setExactAndAllowWhileIdle() beda secara fundamental:
 * SISTEM yang jadwalkan & deliver broadcast ini, restart proses app dari nol
 * kalau perlu - pola arsitektur sama persis dengan app Jam/Alarm bawaan Android.
 *
 * Duplikasi kecil logika evaluasi rule dari BatteryMonitorService.checkRule()
 * SENGAJA, bukan lupa reuse: safety net ini wajib tetap kerja sendiri walau
 * service utama sudah mati total, jadi tidak boleh bergantung state in-memory
 * (firedRuleIds) milik service. Batch 1.0.25: edge-detection kini SATU status persisten bersama service
 * ([AlertEdgeStore], SharedPreferences) - bukan lagi dua penyimpan terpisah.
 *
 * Batch 83 (fix bug laporan user - root cause ditemukan): SEBELUMNYA fungsi
 * checkAndFire() punya baris `if (rule.actionType != "ALARM") return@forEach`
 * di paling awal loop - rule beraksi "Notifikasi saja" (NOTIFY, lihat RuleAction
 * di RulesViewModel.kt) DIAM-DIAM TIDAK PERNAH dievaluasi sama sekali oleh
 * safety net independen-proses ini. Selama proses BatteryMonitorService masih
 * hidup, tidak kelihatan (monitorLoop in-process masih jalan) - TAPI begitu OS
 * benar-benar mematikan proses (yang justru jadi alasan safety net ini dibuat,
 * Batch 71), rule NOTIFY berhenti total dievaluasi, dan baru aktif lagi begitu
 * user buka app manual (MainActivity.startMonitorService() restart service).
 * Persis gejala laporan user: "reminder notifikasi ... gak ke-trigger kecuali
 * app dibuka lagi". Fix: SEMUA rule aktif dievaluasi tanpa memandang actionType
 * - notifikasi SELALU diposting saat kondisi terpenuhi (postAlertNotification,
 * meniru BatteryMonitorService.fireAlert()), suara/getar (AlarmPlayer) tetap
 * eksklusif utk actionType == "ALARM" (tidak berubah).
 *
 * Batch 84 (permintaan user - notifikasi bar persisten juga wajib kebal saat app dikill):
 * SEBELUMNYA safety net ini HANYA mengevaluasi rule (alarm/notifikasi), tidak pernah
 * menyentuh notifikasi monitoring persisten ("Memantau baterai...") - itu murni tanggung
 * jawab `startForeground()` di `BatteryMonitorService.onCreate()`. Kalau proses service
 * benar-benar mati (bukan cuma task di-swipe - kasus itu sudah ditangani `onTaskRemoved()`
 * + `stopWithTask=false` sejak Batch 64), notifikasi persisten ikut hilang total & TIDAK
 * ADA mekanisme independen-proses yang menghidupkannya lagi selain user buka app manual.
 * Sekarang `ensureMonitorServiceAlive()` dipanggil tiap kali alarm ini fire (~60 detik
 * sekali, selaras interval sampling) - `startForegroundService()` ke service yang SUDAH
 * hidup cuma jadi no-op `onStartCommand()` tambahan (aman, pola sama persis dgn
 * `MainActivity.startMonitorService()` yang sudah dipanggil tiap `onCreate()` sejak app
 * pertama dibuat tanpa masalah), TAPI kalau service ternyata sudah mati, panggilan ini
 * me-restart-nya dari nol (`onCreate()` jalan lagi -> `startForeground()` lagi -> notifikasi
 * persisten pulih) - dalam waktu maksimal ~60 detik, independen dari kapan user buka app.
 *
 * Batch 86 (fix bug laporan user - "notifikasi doang nyantol, nada dering mati saat app
 * dikill"): SEBELUMNYA checkAndFire() memanggil AlarmPlayer.play() LANGSUNG di proses
 * BroadcastReceiver ini sendiri - proses itu cuma dijamin hidup selama jendela goAsync()
 * (~beberapa detik), TANPA jaminan prioritas foreground service, jadi OS bisa reclaim
 * proses & memotong ringtone di tengah jalan walau notifikasi (sudah terkirim ke
 * NotificationManagerService, independen proses app) tetap nyantol - PERSIS gejala laporan
 * user. Sekarang playback didelegasikan ke BatteryMonitorService (ACTION_FIRE_ALARM, lihat
 * fireAlarmViaService() & KDoc BatteryMonitorService.handleFireAlarmRequest()) - proses itu
 * DIJAMIN sudah berstatus foreground service resmi begitu onStartCommand() jalan.
 *
 * Batch 87 (fix bug laporan user - "masih gak ke-trigger saat app dikill", PERSISTEN setelah
 * Batch 71-86 menutup seluruh celah proses/playback/notifikasi): root cause tersisa ada di
 * lapisan AlarmManager itu sendiri, BUKAN lagi di lapisan proses/service/playback (semua sudah
 * diverifikasi benar via audit source Batch 64-86). setExactAndAllowWhileIdle() (dipakai sejak
 * Batch 71) memang exempt dari pembatasan start-foreground-service-dari-background (dokumentasi
 * resmi Android: "Your app invokes an exact alarm to complete an action that the user
 * requests" adalah salah satu exemption resminya) - TAPI alarm jenis ini TETAP tunduk pada
 * throttling Doze/App Standby, khususnya utk alarm SELF-CHAINING seperti safety net ini
 * (reschedule +60 detik tiap kali fire): saat device deep-Doze berkepanjangan (layar mati lama,
 * statis, tidak nge-charge), OS bisa membatch/menunda alarm ini jauh lebih jarang drpd 60 detik.
 * setAlarmClock() (dipakai mulai batch ini, lihat schedule()) BEDA fundamental - dokumentasi
 * resmi Android eksplisit: "the system exits Doze shortly before those alarms fire" & "the
 * system never adjusts their delivery time". Ini SATU-SATUNYA jenis alarm yang dijamin Android
 * tidak pernah ditunda oleh Doze/App Standby/battery optimization apa pun - persis mekanisme
 * yang dipakai app Jam/Alarm bawaan Android sendiri utk alarm bangun tidur.
 *
 * Batch 93 (Pending Queue #43 - full-screen intent ala alarm clock): `postAlertNotification()`
 * disamakan persis dgn `BatteryMonitorService.fireAlert()` - ikut `setFullScreenIntent()` ke
 * `AlarmActivity` baru utk rule ALARM. WAJIB konsisten (pola sama dgn seluruh KDoc class ini) -
 * kalau tidak, alarm yang fire lewat safety net independen-proses ini tidak dapat layar
 * full-screen padahal yang fire lewat service utama dapat, perilaku jadi tidak konsisten
 * tergantung jalur mana yang kebetulan sempat fire duluan.
 *
 * Batch 1.0.22 (laporan user: alarm diam padahal syarat terpenuhi; notifikasi/layanan boros baterai):
 * - Kondisi aturan kini dari `BatteryMonitorService.isConditionMet()` (satu definisi bersama; fungsi murni
 *   tanpa state, jadi independensi dari proses service tetap terjaga). Ambang `PERCENT_ABOVE` 100 yang
 *   sebelumnya mustahil terpenuhi kini valid; snapshot persen tak valid (-1) di-skip (sebelumnya -1 < ambang
 *   bisa memicu alarm palsu di `PERCENT_BELOW`).
 * - Interval rantai: 60 dtk saat charging (alarm "batas charge" butuh presisi), 180 dtk saat TIDAK charging
 *   (perubahan baterai lambat; layar menyala / proses hidup tetap dipantau loop 60 dtk + broadcast baterai
 *   service). Sebelumnya 60 dtk tetap = 1 wake-up RTC tiap menit seharian, sumber boros baterai terbesar.
 * - Exception yang dulu ditelan diam-diam disimpan mentah lewat `CrashLogger.logCaught()`.
 *
 * Batch 1.0.25 (laporan user: "alarm spam tiap app dibuka, tak pernah bunyi di luar app"):
 * - Penanda `fired_<id>` lokal di sini DIGANTI [AlertEdgeStore.claim] yang dipakai bersama BatteryMonitorService -
 *   sebelumnya dua penyimpan terpisah (service di memori, receiver di prefs) membuat episode yang sama bunyi dua kali
 *   dan service membunyikan ulang tiap start proses (lihat KDoc BatteryMonitorService, Batch 1.0.25).
 * - Tiap fire mencatat detak rantai ([AlertEdgeStore.chainTick]); celah > 10 mnt = "rantai putus" tampil di
 *   bagian JEJAK ALARM Laporan Debug, jadi terbukti/tidaknya alarm ini berjalan saat app tertutup.
 * - Bila `startForegroundService(ACTION_FIRE_ALARM)` ditolak sistem, alarm diputar langsung di proses receiver
 *   (lebih baik daripada diam), dan kegagalan dicatat ke buku kejadian.
 *
 * Batch 1.0.112 (permintaan user: alarm kebal dimatikan, walau device Doze/sleep): tiga lapis tambahan di jalur ini.
 * (1) Jembatan CPU: wake lock berbatas 20 dtk diambil di awal [onReceive] dan SENGAJA tidak dilepas manual - setelah
 *     `pending.finish()` wake lock milik AlarmManager dilepas, padahal service/AlarmPlayer baru mengambil wake lock sendiri
 *     sesaat kemudian; di Doze/sleep jeda itu bisa membuat CPU tidur sebelum nada mulai.
 * (2) Lanjutkan dering terputus: ping service tiap tick sudah memicu `AlarmPlayer.resumeIfInterrupted` (lihat
 *     BatteryMonitorService.onStartCommand); bila ping ditolak sistem, receiver memanggilnya langsung.
 * (3) Lapis kedua independen: [AlarmGuardWorker] (WorkManager 15 mnt, bertahan lintas boot/update) mengirim broadcast ke
 *     receiver ini dgn [EXTRA_FROM_GUARD] -> jadwal setAlarmClock dipasang ulang + aturan dievaluasi walau seluruh rantai
 *     AlarmManager putus. Tick dari penjaga TIDAK dihitung [AlertEdgeStore.chainTick] (jangan menutupi bukti rantai putus).
 */
class AlarmCheckReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val fromGuard = intent.getBooleanExtra(EXTRA_FROM_GUARD, false)
        holdCpuBridge(appContext) // Batch 1.0.112: jembatan CPU Doze/sleep sampai service/AlarmPlayer ambil alih
        schedule(appContext) // reschedule dulu (one-shot, bukan repeating - wajib rantai ulang tiap fire)
        // Batch 84: pulihkan notifikasi bar persisten kalau service mati. Batch 1.0.112: TIDAK dari penjaga WorkManager
        // (latar belakang tanpa pengecualian FGS = penolakan sistem tiap 15 mnt); tick setAlarmClock yang baru dipasang
        // ulang di atas (maks 3 mnt) yang memulihkan service dgn pengecualian resmi.
        if (!fromGuard) ensureMonitorServiceAlive(appContext)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                try {
                    // Batch 1.0.112: tick dari penjaga WorkManager bukan detak rantai AlarmManager - jangan dihitung.
                    if (fromGuard) noteGuardIfChainStale(appContext) else AlertEdgeStore.chainTick(appContext)
                } catch (e: Exception) {
                    CrashLogger.logCaught(appContext, "AlarmCheckReceiver.chainTick", e)
                }
                checkAndFire(appContext)
            } catch (e: Throwable) {
                // Fail-safe total: safety net ini tidak boleh crash proses. Batch 1.0.22: simpan mentah.
                CrashLogger.logCaught(appContext, "AlarmCheckReceiver.checkAndFire", e)
            } finally {
                pending.finish()
            }
        }
    }

    /**
     * Batch 84: "ping" BatteryMonitorService tiap kali safety net ini fire. Kalau service
     * masih hidup, ini cuma onStartCommand() tambahan tanpa efek (harmless no-op - pola
     * identik MainActivity.startMonitorService(), sudah terbukti aman sejak Batch 1). Kalau
     * service ternyata sudah mati total, ini me-restart-nya dari nol - notifikasi monitoring
     * persisten ("Memantau baterai...") pulih otomatis tanpa perlu user buka app.
     */
    private fun ensureMonitorServiceAlive(context: Context) {
        try {
            val serviceIntent = Intent(context, BatteryMonitorService::class.java)
            ContextCompat.startForegroundService(context, serviceIntent)
        } catch (e: Throwable) {
            // Fail-safe: gagal restart tidak boleh mengganggu evaluasi rule/alarm di bawah. Batch 1.0.22: simpan mentah.
            CrashLogger.logCaught(context, "AlarmCheckReceiver.ensureMonitorServiceAlive", e)
            AlertEdgeStore.note(context, "rcv", "GAGAL_START_SERVICE", "${e.javaClass.simpleName}: ${e.message}")
            // Batch 1.0.112: ping ditolak -> jalur service tak berjalan; lanjutkan dering terputus langsung dari sini.
            AlarmPlayer.resumeIfInterrupted(context, "rcv")
        }
    }

    /** Batch 1.0.112: jejak "PENJAGA" hanya bila rantai memang basi (cegah buku kejadian 40 baris penuh tiap 15 mnt). */
    private fun noteGuardIfChainStale(context: Context) {
        val now = System.currentTimeMillis()
        val last = AlertEdgeStore.readTrace(context).heartbeat?.lastMs ?: 0L
        if (AlertEdgePolicy.isChainGap(last, now)) {
            AlertEdgeStore.note(
                context, "wrk", "PENJAGA",
                "rantai basi ${(now - last) / 60_000L} mnt; WorkManager memasang ulang setAlarmClock + evaluasi aturan"
            )
        }
    }

    /**
     * Batch 1.0.112: wake lock PARTIAL berbatas 20 dtk, tidak dilepas manual (timeout = pelepasan). Gagal tidak boleh
     * mengganggu evaluasi alarm.
     */
    private fun holdCpuBridge(context: Context) {
        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "VoltCare:AlarmChainBridge")
            lock.setReferenceCounted(false)
            lock.acquire(CPU_BRIDGE_MS)
        } catch (e: Throwable) {
            CrashLogger.logCaught(context, "AlarmCheckReceiver.holdCpuBridge", e)
        }
    }

    private suspend fun checkAndFire(context: Context) {
        val db = AppDatabase.getInstance(context)
        val snapshot = BatteryUtils.readSnapshot(context)
        if (snapshot.percent < 0) return // Batch 1.0.22: snapshot tak valid, jangan evaluasi (cegah alarm palsu)
        val today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK).toString()
        val rules = db.ruleDao().enabledOnce()
        // Batch 1.0.25: aturan dihapus/dimatikan melepas status edge-nya (aktif lagi = episode baru).
        AlertEdgeStore.retainOnly(context, rules.map { it.id }, "rcv")
        rules.forEach { rule ->
            // Batch 74 (Pending #30): samakan persis dgn BatteryMonitorService.checkRule() -
            // skip total (bukan re-arm status edge) di hari non-aktif, biar edge-detection konsisten.
            if (!rule.activeDays.split(",").map { it.trim() }.contains(today)) return@forEach
            if (rule.requireCharging && !snapshot.isCharging) {
                AlertEdgeStore.rearm(context, rule.id, "rcv", "charger dicopot")
                return@forEach
            }
            val triggered = BatteryMonitorService.isConditionMet(
                rule.conditionType, rule.conditionValue, snapshot.temperatureC, snapshot.percent
            )
            if (triggered) {
                // Batch 1.0.25: klaim persisten BERSAMA service (atomik) - episode yang sudah dibunyikan service /
                // proses sebelumnya tidak dibunyikan lagi di sini.
                if (AlertEdgeStore.claim(context, rule, "rcv", snapshot.percent, snapshot.isCharging)) {
                    // Batch 83: dulu baris ini digerbang `actionType == "ALARM"` di level ATAS
                    // loop (rule NOTIFY skip total, lihat KDoc class). Sekarang suara/getar tetap
                    // eksklusif ALARM, TAPI notifikasi (postAlertNotification) jalan utk KEDUANYA.
                    // Batch 86: AlarmPlayer.play() TIDAK lagi dipanggil langsung di sini - lihat
                    // fireAlarmViaService() & KDoc BatteryMonitorService.handleFireAlarmRequest().
                    if (rule.actionType == "ALARM") {
                        fireAlarmViaService(context, rule)
                    }
                    postAlertNotification(context, rule)
                }
            } else {
                AlertEdgeStore.rearm(context, rule.id, "rcv", "kondisi kembali salah (${snapshot.percent}%)")
            }
        }
    }

    /**
     * Batch 86 (fix bug laporan user): delegasikan actual playback ke BatteryMonitorService
     * lewat ACTION_FIRE_ALARM, BUKAN panggil AlarmPlayer.play() langsung di proses receiver
     * ini - lihat KDoc lengkap di BatteryMonitorService.handleFireAlarmRequest() utk root
     * cause. Pola identik ACTION_DISMISS_ALARM (Batch 64) & ensureMonitorServiceAlive()
     * (Batch 84) - startForegroundService() ke service yang sama, aman dipanggil berulang.
     *
     * Batch 89: sekarang ikut kirim EXTRA_RULE_ID - AlarmPlayer butuh tahu rule.id pemilik
     * suara (lihat KDoc AlarmPlayer.kt) supaya tombol "Matikan Alarm" tidak salah sasaran
     * saat >1 rule ALARM aktif berdekatan.
     */
    private fun fireAlarmViaService(context: Context, rule: RuleEntity) {
        try {
            val serviceIntent = Intent(context, BatteryMonitorService::class.java).apply {
                action = BatteryMonitorService.ACTION_FIRE_ALARM
                putExtra(BatteryMonitorService.EXTRA_ALARM_SOUND_URI, rule.alarmSoundUri)
                putExtra(BatteryMonitorService.EXTRA_ALARM_LOOP, rule.alarmLoop)
                putExtra(BatteryMonitorService.EXTRA_RULE_ID, rule.id)
            }
            ContextCompat.startForegroundService(context, serviceIntent)
        } catch (e: Throwable) {
            // Fail-safe: gagal minta service memutar alarm tidak boleh mengganggu rule lain. Batch 1.0.22: simpan mentah.
            CrashLogger.logCaught(context, "AlarmCheckReceiver.fireAlarmViaService", e)
            AlertEdgeStore.note(context, "rcv", "GAGAL_FIRE_ALARM", "${e.javaClass.simpleName}: ${e.message}; putar langsung di receiver")
            // Batch 1.0.25: klaim episode sudah diambil, jadi tanpa cadangan ini alarm hilang sampai episode berikutnya.
            try {
                AlarmPlayer.play(context, rule.alarmSoundUri, rule.alarmLoop, rule.id)
            } catch (inner: Throwable) {
                CrashLogger.logCaught(context, "AlarmCheckReceiver.fireAlarmFallback", inner)
            }
        }
    }

    /**
     * Batch 83: posting notifikasi mandiri, independen proses Service - meniru persis
     * BatteryMonitorService.fireAlert() (channel, ikon, tombol dismiss balik ke Service)
     * supaya perilaku konsisten baik saat dipicu service yang masih hidup maupun safety
     * net ini saat proses sudah mati total. Dipanggil utk SEMUA rule triggered (ALARM
     * maupun NOTIFY) - beda dari AlarmPlayer.play() yang cuma jalan utk actionType ALARM.
     */
    private fun postAlertNotification(context: Context, rule: RuleEntity) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val dismissIntent = Intent(context, BatteryMonitorService::class.java).apply {
            action = BatteryMonitorService.ACTION_DISMISS_ALARM
            putExtra(BatteryMonitorService.EXTRA_RULE_ID, rule.id)
        }
        val dismissPendingIntent = PendingIntent.getService(
            context, rule.id.toInt(), dismissIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        // Batch 91: samakan persis dgn BatteryMonitorService.fireAlert() - channel ALARM
        // (DND bypass) vs channel NOTIFY (default sound) - lihat KDoc VoltCareApplication.
        val channelId = if (rule.actionType == "ALARM") {
            VoltCareApplication.CHANNEL_ALERT_ALARM
        } else {
            VoltCareApplication.CHANNEL_ALERT_NOTIFY
        }
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Peringatan: ${rule.label}")
            .setContentText("Kondisi aturan cerdas terpenuhi.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            // Batch 90: samakan persis dgn BatteryMonitorService.fireAlert() - lihat KDoc di
            // sana utk alasan (permintaan user, konfigurasi umum alarm/charger-trigger app).
            .setCategory(if (rule.actionType == "ALARM") NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            // Batch 88: samakan persis dgn BatteryMonitorService.fireAlert() - lihat KDoc class
            // di sana utk root cause lengkap.
            .setOngoing(rule.actionType == "ALARM")
            .setAutoCancel(rule.actionType != "ALARM")
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Matikan Alarm", dismissPendingIntent)
        // Batch 93 (Pending Queue #43): samakan persis dgn BatteryMonitorService.fireAlert() -
        // lihat KDoc di sana utk alasan lengkap (full-screen intent HANYA rule ALARM).
        if (rule.actionType == "ALARM" && canUseFullScreenIntent(manager)) {
            builder.setFullScreenIntent(fullScreenAlarmPendingIntent(context, rule), true)
        }
        manager.notify(ALERT_NOTIF_BASE_ID + rule.id.toInt(), builder.build())
    }

    /** Batch 93: samakan persis dgn BatteryMonitorService.canUseFullScreenIntent() - lihat KDoc
     *  di sana utk alasan lengkap (API 34+ USE_FULL_SCREEN_INTENT bisa dicabut user). */
    private fun canUseFullScreenIntent(manager: NotificationManager): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            manager.canUseFullScreenIntent()
        } else {
            true
        }
    }

    /** Batch 93: PendingIntent ke AlarmActivity dedicated - lihat KDoc class di sana. */
    private fun fullScreenAlarmPendingIntent(context: Context, rule: RuleEntity): PendingIntent {
        val intent = Intent(context, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra(BatteryMonitorService.EXTRA_RULE_ID, rule.id)
            putExtra(BatteryMonitorService.EXTRA_RULE_LABEL, rule.label)
        }
        return PendingIntent.getActivity(
            context, ALERT_NOTIF_BASE_ID + rule.id.toInt(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    companion object {
        private const val REQUEST_CODE = 9001

        /** Batch 1.0.112: penanda broadcast dari [AlarmGuardWorker] (bukan tick rantai AlarmManager). */
        const val EXTRA_FROM_GUARD = "extra_from_guard"

        /** Batch 1.0.112: lama wake lock jembatan CPU di [onReceive] (cukup untuk start service + mulai nada). */
        private const val CPU_BRIDGE_MS = 20_000L

        /** Batch 1.0.112: dipanggil [AlarmGuardWorker] - broadcast eksplisit ke receiver ini dgn penanda penjaga. */
        fun requestGuardCheck(context: Context) {
            context.sendBroadcast(Intent(context, AlarmCheckReceiver::class.java).putExtra(EXTRA_FROM_GUARD, true))
        }

        /** Sengaja SAMA dgn ALERT_NOTIF_BASE_ID di BatteryMonitorService.kt (duplikasi kecil
         *  disengaja, lihat KDoc class) - ID notifikasi identik per rule.id, jadi kalau service
         *  & safety net ini kebetulan fire beruntun, notifikasi saling menimpa (bukan menumpuk). */
        private const val ALERT_NOTIF_BASE_ID = 2000

        /** Batch 1.0.22: interval rantai saat charging (selaras sampling utama BatteryMonitorService, 60s). */
        private const val INTERVAL_CHARGING_MS = 60_000L

        /** Batch 1.0.22: interval rantai saat TIDAK charging - lihat KDoc class. */
        private const val INTERVAL_DISCHARGING_MS = 180_000L

        /** Batch 1.0.22: interval berikutnya menurut status charging saat ini (sticky ACTION_BATTERY_CHANGED, murah). */
        private fun nextIntervalMs(context: Context): Long {
            val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val status = sticky?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            return if (charging) INTERVAL_CHARGING_MS else INTERVAL_DISCHARGING_MS
        }

        private fun pendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, AlarmCheckReceiver::class.java)
            return PendingIntent.getBroadcast(
                context, REQUEST_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        /**
         * Batch 87: setAlarmClock() dipilih drpd setExactAndAllowWhileIdle() (Batch 71-86) -
         * lihat KDoc class utk root cause lengkap. Butuh wall-clock (System.currentTimeMillis()),
         * BEDA dari elapsedRealtime yang dipakai jalur fallback di bawah - AlarmClockInfo memang
         * didesain sekitar konsep "jam dinding" (persis semantik alarm bangun tidur).
         */
        private fun triggerAtWallClock(intervalMs: Long): Long = System.currentTimeMillis() + intervalMs

        /** PendingIntent "show" wajib utk AlarmClockInfo - sistem panggil ini kalau user tap
         *  ikon alarm di status bar/quick settings. Diarahkan ke MainActivity, pola sama persis
         *  tap notifikasi monitoring (buildNotification() di BatteryMonitorService). */
        private fun showIntent(context: Context): PendingIntent {
            val intent = Intent(context, com.voltcare.app.MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context, REQUEST_CODE, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }

        /** Dipanggil saat BatteryMonitorService start (first launch & tiap boot). */
        fun schedule(context: Context) {
            try {
                val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val intervalMs = nextIntervalMs(context)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && am.canScheduleExactAlarms()) {
                    // Batch 87: setAlarmClock() - TIDAK PERNAH dibatch/ditunda Doze/App Standby/
                    // battery optimization (lihat KDoc class), permission sama persis dgn
                    // setExactAndAllowWhileIdle() (canScheduleExactAlarms()), jadi tidak perlu
                    // manifest/prompt tambahan - MainActivity.requestExactAlarmPermission() (Batch
                    // 72) sudah cukup.
                    am.setAlarmClock(
                        AlarmManager.AlarmClockInfo(triggerAtWallClock(intervalMs), showIntent(context)),
                        pendingIntent(context)
                    )
                    AlertEdgeStore.noteScheduleMode(context, exact = true)
                    return
                }
                // SCHEDULE_EXACT_ALARM belum di-grant user -> fallback inexact (elapsedRealtime,
                // TIDAK berubah dari Batch 71), tetap JAUH lebih baik drpd tanpa safety net sama
                // sekali. setAlarmClock() tidak dipakai di jalur ini krn butuh permission yang sama.
                val triggerAtElapsed = SystemClock.elapsedRealtime() + intervalMs
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAtElapsed, pendingIntent(context))
                AlertEdgeStore.noteScheduleMode(context, exact = false)
            } catch (e: Throwable) {
                // Fail-safe. Batch 1.0.22: simpan mentah.
                CrashLogger.logCaught(context, "AlarmCheckReceiver.schedule", e)
            }
        }
    }
}

/**
 * Batch 1.0.112 (permintaan user: alarm kebal dimatikan, termasuk Doze/sleep): LAPIS KEDUA independen dari rantai
 * AlarmManager. Rantai [AlarmCheckReceiver] (setAlarmClock, kebal Doze) bisa putus bila OEM membunuh proses di celah
 * pemasangan update / `reclaim_process_start` (bukti Laporan Debug 2026-12-17) - dan tak ada yang menyalakannya lagi
 * sampai app dibuka. WorkManager menyimpan pekerjaan periodik di DB-nya sendiri (bertahan lintas boot/update/proses mati)
 * dan dijalankan JobScheduler; tiap 15 mnt (minimum WorkManager) ia memicu [AlarmCheckReceiver.requestGuardCheck]:
 * jadwal setAlarmClock dipasang ulang, service dipulihkan, aturan dievaluasi, dering terputus dilanjutkan.
 * Di Doze job ini ditunda ke jendela maintenance - ia pelengkap, BUKAN pengganti setAlarmClock. Batas platform: force-stop
 * oleh user/pembersih OEM menghapus alarm DAN job sekaligus; baru pulih saat app dibuka.
 */
class AlarmGuardWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        try {
            AlarmCheckReceiver.requestGuardCheck(applicationContext)
        } catch (e: Throwable) {
            // Fail-safe: jangan retry agresif (siklus 15 mnt berikutnya mencoba lagi); simpan mentah.
            CrashLogger.logCaught(applicationContext, "AlarmGuardWorker.doWork", e)
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "voltcare_alarm_guard"
        private const val INTERVAL_MINUTES = 15L

        /** KEEP: aman dipanggil tiap start service tanpa mengulang hitungan 15 mnt. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<AlarmGuardWorker>(INTERVAL_MINUTES, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}

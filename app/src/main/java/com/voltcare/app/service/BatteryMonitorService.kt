package com.voltcare.app.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.voltcare.app.AlarmActivity
import com.voltcare.app.MainActivity
import com.voltcare.app.VoltCareApplication
import com.voltcare.app.R
import com.voltcare.app.data.db.AppDatabase
import com.voltcare.app.data.db.entity.BatteryLogEntity
import com.voltcare.app.data.db.entity.CycleEntity
import com.voltcare.app.data.db.entity.RuleEntity
import com.voltcare.app.receiver.AlarmCheckReceiver
import com.voltcare.app.receiver.AlarmGuardWorker
import com.voltcare.app.util.AlarmPlayer
import com.voltcare.app.util.AlertEdgeStore
import com.voltcare.app.util.BatterySnapshot
import com.voltcare.app.util.BatteryUtils
import com.voltcare.app.util.CrashLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Foreground service inti: membaca kondisi baterai berkala, menyimpan ke Room,
 * mengevaluasi Aturan Cerdas (smart rules), dan mempertahankan notifikasi persisten
 * dashboard-lite. Cycle counting detail & drain analyzer akan disempurnakan di batch berikutnya
 * (lihat PROJECT_STATE.md > Pending Queue).
 *
 * Batch 64 (Alarm Reliability, 3 root cause dari laporan user):
 * 1. `onTaskRemoved()` + `stopWithTask="false"` (AndroidManifest) - service dulu ikut mati saat
 *    app displit/swipe dari Recents (default Android utk unbound Service), jadi alarm cuma
 *    jalan selama app tidak di-swipe. Sekarang service tetap hidup + auto-restart fail-safe.
 * 2. `firedRuleIds` (edge-triggered, bukan level-triggered) - dulu `fireAlert()` dipanggil ULANG
 *    tiap siklus sampling (60s) selama kondisi tetap true (mis. charger belum dicopot),
 *    menyebabkan alarm bunyi+getar berulang/"looping". Sekarang alarm HANYA bunyi 1x per
 *    episode (saat kondisi baru MULAI terpenuhi), otomatis re-arm saat kondisi kembali false.
 * 3. Tombol aksi "Matikan Alarm" di notifikasi - dulu tidak ada cara hentikan suara/getar yang
 *    sedang jalan selain nunggu kondisi reset sendiri. Sekarang PendingIntent balik ke Service
 *    sendiri (ACTION_DISMISS_ALARM) utk stop AlarmPlayer + cancel notifikasi saat itu juga.
 *
 * Batch 88 (fix bug laporan user - "bunyi, tapi setelah tab notifikasi ditarik langsung ilang"):
 * Notifikasi alert (`fireAlert()`/`AlarmCheckReceiver.postAlertNotification()`) sebelumnya
 * `setAutoCancel(true)` TANPA `setDeleteIntent()` - secara arsitektur SWIPE-dismiss TIDAK
 * pernah memanggil PendingIntent apa pun (beda dari tap tombol "Matikan Alarm"), jadi swipe
 * murni tidak bisa menghentikan AlarmPlayer via kode. Kemungkinan besar penyebab sebenarnya:
 * (a) jari user tidak sengaja kena tombol "Matikan Alarm" saat mencoba menggeser notifikasi
 * (tombol ada persis di notifikasi yang sama), ATAU (b) `rule.alarmLoop` default `false` (main
 * 1x sampai selesai lalu berhenti sendiri, lihat RuleEntity.kt) - nada berhenti wajar sekitar
 * waktu yang sama user menarik notification shade, bukan krn ditarik. Fix defensif (menutup
 * kemungkinan (a) sepenuhnya, independen dari root cause pasti): notifikasi ALARM sekarang
 * `setOngoing(true)` (TIDAK bisa di-swipe sama sekali) - satu-satunya cara hilang adalah tap
 * eksplisit "Matikan Alarm" (yang tetap `manager.cancel()` notifikasi via kode di
 * handleDismissAlarm(), independen dari flag ongoing/autoCancel). Rule NOTIFY (tanpa suara)
 * TIDAK diubah - tetap `setAutoCancel(true)`/swipeable seperti sebelumnya.
 *
 * Batch 93 (Pending Queue #43 - full-screen intent ala alarm clock): `fireAlert()` sekarang
 * `setFullScreenIntent()` ke [AlarmActivity] baru, HANYA utk rule ALARM, guarded
 * `canUseFullScreenIntent()` (API 34+, fail-safe fallback ke notifikasi biasa kalau izin
 * dicabut user). Lihat KDoc lengkap di [AlarmActivity] & [canUseFullScreenIntent].
 *
 * Batch 1.0.22 (3 laporan user: alarm diam padahal syarat terpenuhi, notifikasi persisten boros baterai):
 * 1. [batteryReceiver] SEBELUMNYA menjalankan seluruh [sampleAndPersist] (insert DB, tracking siklus +
 *    kalibrasi, notify, DELETE retensi) di SETIAP broadcast `ACTION_BATTERY_CHANGED` - broadcast itu datang
 *    tiap persen/suhu/voltase berubah (bisa belasan kali per menit saat charging). Selain boros CPU/IO/
 *    notify, tiap panggilan menambah mAh siklus memakai interval 60 dtk TETAP, jadi hitungan siklus/health
 *    menggelembung. Kini receiver hanya bereaksi pada perubahan persen / status charging / jenis colokan
 *    dan HANYA mengevaluasi aturan + menyegarkan notifikasi ([onPowerStateChanged]); pencatatan, siklus,
 *    dan kalibrasi hanya dari [monitorLoop] (60 dtk).
 * 2. [updateNotification] tidak lagi `notify()` bila teksnya sama; notifikasi monitor memakai channel
 *    IMPORTANCE_MIN (lihat VoltCareApplication) tanpa ikon status bar.
 * 3. [sampleAndPersist] memisahkan tiap tahap ([runStage]) dan mengevaluasi aturan PERTAMA; exception tiap
 *    tahap disimpan mentah lewat [CrashLogger.logCaught] (sebelumnya ditelan diam-diam).
 * 4. `firedRuleIds` thread-safe (diakses bersamaan dari loop, receiver, dan observer Room); digantikan [AlertEdgeStore] pada Batch 1.0.25.
 * 5. [isConditionMet] = satu definisi kondisi aturan, dipakai juga AlarmCheckReceiver.
 *
 * Batch 1.0.25 (laporan user: "alarm spam tiap app dibuka, tak pernah bunyi di luar app"; bukti: Laporan Debug
 * 2026-12-10, proses VoltCare dimatikan reclaimer memori Transsion saat foreground service aktif, lalu alarm id 2002
 * bunyi ~1 dtk setelah service start di setiap pembukaan app):
 * 1. AKAR MASALAH: status "sudah bunyi" (`firedRuleIds`) hanya ada di memori instance service ini - HILANG setiap proses
 *    dimatikan OEM / service dibuat ulang, sedangkan kondisi (mis. persen < ambang) tetap benar -> bunyi lagi tiap start.
 *    Ia juga TERPISAH dari penanda SharedPreferences milik AlarmCheckReceiver, jadi service dan receiver bisa
 *    membunyikan episode yang sama dua kali. Kini keduanya memakai SATU status persisten: [AlertEdgeStore.claim].
 * 2. Aturan diedit (syarat/ambang/aksi berubah) = episode baru; aturan dimatikan/dihapus = status dibuang.
 * 3. Jejak diagnostik (start/stop service, bunyi/tahan/rearm) masuk bagian JEJAK ALARM di Laporan Debug.
 */
class BatteryMonitorService : Service() {

    private val job = SupervisorJob()
    private val scope = CoroutineScope(job)
    private lateinit var db: AppDatabase

    // Batch 1.0.25: status "sudah bunyi" per aturan TIDAK lagi di memori service (hilang saat proses dimatikan) -
    // lihat [AlertEdgeStore] (persisten, atomik, dipakai bersama AlarmCheckReceiver).

    /** Batch 1.0.22: teks notifikasi monitor terakhir yang di-post (null = belum ada); lihat [updateNotification]. */
    @Volatile private var lastNotificationText: String? = null

    /** Batch 1.0.22: status daya terakhir yang diproses [batteryReceiver] (persen -2 / charging null = belum ada). */
    private var lastPercent = -2
    private var lastCharging: Boolean? = null
    private var lastPlugged = -1

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Batch 1.0.22: broadcast ini datang tiap persen/suhu/voltase berubah - hanya perubahan persen,
            // status charging, atau jenis colokan yang diteruskan (lihat KDoc class). Suhu/voltase cukup
            // dibaca monitorLoop() tiap 60 dtk.
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val percent = if (level >= 0 && scale > 0) level * 100 / scale else -1
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            val previousCharging = lastCharging
            if (percent == lastPercent && charging == previousCharging && plugged == lastPlugged) return
            lastPercent = percent
            lastCharging = charging
            lastPlugged = plugged
            // Colok/cabut charger: rantai jaring pengaman ulang agar langsung memakai interval yang sesuai.
            if (previousCharging != null && previousCharging != charging) {
                AlarmCheckReceiver.schedule(applicationContext)
            }
            scope.launch { runStage("onPowerStateChanged") { onPowerStateChanged() } }
        }
    }

    /**
     * Batch 89 (fix bug laporan user - "rule yang kondisinya udah kepenuhan pas dibikin gak
     * bunyi sendiri, harus buka app dulu baru bunyi"): SEBELUMNYA evaluateRules() cuma
     * dipanggil dari sampleAndPersist() di dalam monitorLoop() (siklus SAMPLE_INTERVAL_MS,
     * 60 detik) - rule baru/diedit dari RulesViewModel (proses SAMA, lihat AppDatabase
     * singleton getInstance()) memang ke-pickup di siklus BERIKUTNYA (maks ~60 detik), TAPI
     * user yang keburu tutup app sebelum siklus itu lewat mengira rule tidak jalan sama
     * sekali - satu-satunya momen "kelihatan jalan" adalah pas app dibuka lagi (kalau proses
     * service kebetulan sempat mati, onCreate() -> monitorLoop() sampling PERTAMA langsung
     * tanpa nunggu). Fix: Room InvalidationTracker (API resmi, BUKAN polling tambahan) -
     * begitu tabel `smart_rule` berubah, evaluateRulesNow() jalan SAAT ITU JUGA, independen
     * dari kapan siklus 60 detik berikutnya jatuh. Sengaja BUKAN sampleAndPersist() penuh -
     * itu ikut insert ke battery_log/cycle_history tiap panggil, padahal rule baru cuma butuh
     * baca kondisi terkini, bukan menambah catatan riwayat di luar jadwal sampling normal.
     */
    private val ruleTableObserver = object : androidx.room.InvalidationTracker.Observer("smart_rule") {
        override fun onInvalidated(tables: Set<String>) {
            scope.launch { runStage("evaluateRulesNow") { evaluateRulesNow() } }
        }
    }

    override fun onCreate() {
        super.onCreate()
        db = AppDatabase.getInstance(applicationContext)
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        db.invalidationTracker.addObserver(ruleTableObserver)
        startForeground(NOTIF_ID, buildNotification("Memantau baterai..."))
        scope.launch { monitorLoop() }
        // Jaring pengaman independen proses (lihat AlarmCheckReceiver) - dijadwalkan di sini
        // biar aktif tiap kali service start (first launch via MainActivity & tiap boot via BootReceiver).
        com.voltcare.app.receiver.AlarmCheckReceiver.schedule(applicationContext)
        // Batch 1.0.112: lapis kedua independen (WorkManager, bertahan lintas boot/update) - lihat AlarmGuardWorker.
        try {
            AlarmGuardWorker.schedule(applicationContext)
        } catch (e: Throwable) {
            CrashLogger.logCaught(applicationContext, "BatteryMonitorService.scheduleGuard", e)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISMISS_ALARM -> handleDismissAlarm(intent.getLongExtra(EXTRA_RULE_ID, -1L))
            ACTION_FIRE_ALARM -> handleFireAlarmRequest(intent)
            // Batch 1.0.112: start biasa (ping receiver tiap tick rantai, restart sistem START_STICKY dgn intent null,
            // onTaskRemoved) = kesempatan melanjutkan dering yang terputus. Dismiss/fire SENGAJA tidak melewati sini.
            else -> resumeInterruptedAlarm("svc")
        }
        return START_STICKY
    }

    /**
     * Root cause #3: hentikan suara/getar yang sedang jalan tanpa perlu tunggu kondisi reset.
     * Batch 89: `AlarmPlayer.stop(context, ruleId)` (bukan lagi `stop()` tanpa syarat) - lihat KDoc
     * AlarmPlayer.kt. Notifikasi rule ini SELALU tetap di-cancel di bawah apa pun hasilnya
     * (rule ini boleh saja bukan pemilik suara aktif - notifikasinya tetap wajib hilang saat
     * user tap "Matikan Alarm").
     */
    private fun handleDismissAlarm(ruleId: Long) {
        try {
            AlarmPlayer.stop(applicationContext, ruleId)
            if (ruleId >= 0) {
                getSystemService(NotificationManager::class.java)
                    ?.cancel(ALERT_NOTIF_BASE_ID + ruleId.toInt())
            }
        } catch (e: Throwable) {
            // Fail-safe: dismiss gagal tidak boleh crash service pemantauan utama.
        }
    }

    /**
     * Batch 86 (fix bug laporan user: "notifikasi doang nyantol, nada dering mati saat app
     * dikill"). SEBELUMNYA AlarmCheckReceiver (safety net independen proses) memanggil
     * AlarmPlayer.play() LANGSUNG di proses BroadcastReceiver-nya sendiri - proses itu
     * ephemeral (dijamin hidup cuma sampai goAsync() selesai, ~beberapa detik), TIDAK ada
     * jaminan prioritas foreground service saat itu, jadi OS bisa reclaim proses & memotong
     * ringtone yang baru mulai diputar - padahal notifikasi (sudah terkirim ke
     * NotificationManagerService, hidup di luar proses app) tetap nyantol. Root cause PERSIS
     * seperti laporan user.
     *
     * Sekarang AlarmCheckReceiver TIDAK lagi memutar alarm sendiri - ia startForegroundService()
     * ke SINI dgn ACTION_FIRE_ALARM (pola sama persis dgn ACTION_DISMISS_ALARM yang sudah ada
     * sejak Batch 64). onCreate() SELALU memanggil startForeground() sebelum onStartCommand()
     * jalan (kontrak Android standar utk service baru), jadi begitu handleFireAlarmRequest()
     * ini dieksekusi, proses SUDAH DIJAMIN berstatus foreground service resmi - prioritas jauh
     * lebih tinggi & stabil drpd proses ephemeral BroadcastReceiver, ringtone tidak lagi ikut
     * mati di tengah jalan.
     */
    private fun handleFireAlarmRequest(intent: Intent) {
        try {
            val soundUri = intent.getStringExtra(EXTRA_ALARM_SOUND_URI)
            val loop = intent.getBooleanExtra(EXTRA_ALARM_LOOP, false)
            // Batch 89: ruleId diteruskan ke AlarmPlayer supaya dismiss tahu pemilik suara ini.
            val ruleId = intent.getLongExtra(EXTRA_RULE_ID, -1L)
            AlarmPlayer.play(applicationContext, soundUri, loop, ruleId)
        } catch (e: Throwable) {
            // Fail-safe: gagal putar alarm tidak boleh crash service pemantauan utama.
            CrashLogger.logCaught(applicationContext, "BatteryMonitorService.handleFireAlarmRequest", e)
        }
    }

    /**
     * Batch 1.0.112 (permintaan user: alarm kebal dimatikan, termasuk saat Doze/sleep): putar ulang dering yang terputus
     * (proses dibunuh OEM sebelum/di tengah suara). Keputusan + catatan persisten ada di [AlarmPlayer.resumeIfInterrupted];
     * di sini hanya pemanggilnya, terisolasi agar kegagalan tak menjatuhkan service.
     */
    private fun resumeInterruptedAlarm(source: String) {
        try {
            AlarmPlayer.resumeIfInterrupted(applicationContext, source)
        } catch (e: Throwable) {
            CrashLogger.logCaught(applicationContext, "BatteryMonitorService.resumeInterruptedAlarm", e)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /**
     * Root cause #1: unbound Service default `stopWithTask=true` -> OS mematikan service ini
     * begitu task app di-swipe dari Recents, walau statusnya foreground. Restart diri sendiri
     * di sini sebagai jaring pengaman tambahan (selain atribut manifest `stopWithTask="false"`)
     * utk OEM yang masih agresif membunuh proses background (mis. custom battery manager).
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        try {
            val restartIntent = Intent(applicationContext, BatteryMonitorService::class.java)
            ContextCompat.startForegroundService(applicationContext, restartIntent)
        } catch (e: Throwable) {
            // Fail-safe: kalau restart gagal (mis. dibatasi OS), jangan crash proses.
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        try {
            AlertEdgeStore.note(applicationContext, "svc", "BERHENTI", "onDestroy dipanggil (stop/pembersihan; kill paksa TIDAK memanggil ini)")
        } catch (e: Exception) {
            // Fail-safe: jejak diagnostik tidak boleh mengganggu penutupan service. Batch 1.0.28: dicatat (bukan ditelan diam)
            // sesuai aturan jalur alarm; `logCaught` sendiri tak pernah melempar.
            CrashLogger.logCaught(applicationContext, "BatteryMonitorService.onDestroy.note", e)
        }
        try {
            unregisterReceiver(batteryReceiver)
        } catch (e: Exception) {
            // receiver mungkin belum terdaftar; abaikan agar service tetap fail-safe
        }
        try {
            db.invalidationTracker.removeObserver(ruleTableObserver) // Batch 89: simetri dgn addObserver()
        } catch (e: Exception) {
            // Fail-safe: gagal remove tidak boleh cegah service berhenti bersih.
        }
        job.cancel()
        super.onDestroy()
    }

    /**
     * Batch 85 (audit pola "persistent"): SEBELUMNYA loop ini TIDAK dibungkus try-catch -
     * satu kegagalan sesaat di sampleAndPersist() (mis. SQLite lock/storage penuh saat
     * pruneOlderThan(), atau bug getIntProperty() OEM tertentu di BatteryUtils.readSnapshot())
     * akan lolos sebagai unhandled exception. CrashLogger.install() (VoltCareApplication)
     * TETAP meneruskan ke defaultHandler?.uncaughtException() setelah logging - artinya
     * proses TETAP mati, notifikasi persisten ikut hilang, kontras dgn hampir semua kode lain
     * di app ini yang konsisten fail-safe (AlarmPlayer/ShizukuManager/AutostartHelper/semua
     * receiver). Sekarang 1 siklus gagal di-skip, loop lanjut ke siklus berikutnya tanpa
     * menjatuhkan proses - notifikasi & monitoring tetap hidup.
     */
    private suspend fun monitorLoop() {
        // Batch 1.0.25: jejak start service (+ umur rantai receiver terakhir) SEBELUM evaluasi pertama.
        runStage("serviceStarted") { AlertEdgeStore.serviceStarted(applicationContext) }
        while (job.isActive) {
            // Batch 1.0.112: service hidup tetapi nada loop mati (audio route/OEM) -> lanjutkan tiap siklus 60 dtk.
            runStage("resumeAlarm") { resumeInterruptedAlarm("svc") }
            try {
                sampleAndPersist()
            } catch (e: CancellationException) {
                throw e // service berhenti (job.cancel()), bukan kegagalan sample
            } catch (e: Throwable) {
                // Fail-safe: 1 sample gagal tidak boleh menjatuhkan seluruh service persisten.
                CrashLogger.logCaught(applicationContext, "BatteryMonitorService.monitorLoop", e)
            }
            delay(SAMPLE_INTERVAL_MS)
        }
    }

    /**
     * Batch 1.0.22: EVALUASI ATURAN jalan PERTAMA, tiap tahap berdiri sendiri ([runStage]). SEBELUMNYA urutannya
     * insert DB -> siklus -> kalibrasi -> evaluateRules, jadi satu exception di tahap awal (DB terkunci/penuh,
     * prefs rusak) membatalkan evaluasi aturan siklus itu dan ditelan `monitorLoop` tanpa jejak.
     */
    private suspend fun sampleAndPersist() {
        val snapshot = BatteryUtils.readSnapshot(applicationContext)
        if (snapshot.percent < 0) return
        val now = System.currentTimeMillis()

        runStage("evaluateRules") { evaluateRules(snapshot.temperatureC, snapshot.percent, snapshot.isCharging) }
        runStage("updateNotification") { updateNotification(snapshot.percent, snapshot.temperatureC, snapshot.isCharging) }
        runStage("insertLog") {
            // Health%: pakai hasil Kalibrasi (3x siklus 0-100% berturut-turut, lihat
            // BatteryUtils.CalibrationStore) begitu tersedia; sebelum itu masih heuristik placeholder.
            val healthPercent = estimateHealthPercent()
            db.batteryLogDao().insert(
                BatteryLogEntity(
                    timestamp = now,
                    percent = snapshot.percent,
                    temperatureC = snapshot.temperatureC,
                    voltage = snapshot.voltage,
                    currentMa = snapshot.currentMa,
                    isCharging = snapshot.isCharging,
                    healthPercent = healthPercent
                )
            )
        }
        runStage("cycleTracking") { processCycleTracking(snapshot, now) }
        runStage("calibration") { processCalibrationSample(snapshot, now) }
        // FIFO retention data mentah: simpan maksimal 30 hari (selaras fitur Riwayat 30 Hari).
        runStage("pruneLog") { db.batteryLogDao().pruneOlderThan(now - RETENTION_MS) }
    }

    /**
     * Batch 1.0.22: jalankan satu tahap; exception (selain pembatalan coroutine) disimpan mentah lewat
     * [CrashLogger.logCaught] dan TIDAK menghentikan tahap lain / loop. Juga mencegah exception lolos dari
     * `scope.launch` (SupervisorJob tanpa handler = crash proses).
     */
    private suspend fun runStage(label: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            CrashLogger.logCaught(applicationContext, "BatteryMonitorService.$label", e)
        }
    }

    /**
     * Batch 1.0.22: jalur cepat [batteryReceiver] saat persen/status charging/colokan berubah - evaluasi aturan
     * + segarkan notifikasi, TANPA insert DB/siklus/kalibrasi (itu hanya dari [monitorLoop], interval tetap 60 dtk).
     */
    private suspend fun onPowerStateChanged() {
        val snapshot = BatteryUtils.readSnapshot(applicationContext)
        if (snapshot.percent < 0) return
        runStage("evaluateRules") { evaluateRules(snapshot.temperatureC, snapshot.percent, snapshot.isCharging) }
        runStage("updateNotification") { updateNotification(snapshot.percent, snapshot.temperatureC, snapshot.isCharging) }
    }

    private fun estimateHealthPercent(): Int {
        return BatteryUtils.CalibrationStore.calibratedHealthPercent(applicationContext) ?: 87
    }

    /** Proses 1 sample untuk state machine Kalibrasi; insert CycleEntity saat 1 siklus penuh selesai. */
    private suspend fun processCalibrationSample(snapshot: BatterySnapshot, timestampMs: Long) {
        val result = BatteryUtils.CalibrationStore.processSample(
            context = applicationContext,
            percent = snapshot.percent,
            isCharging = snapshot.isCharging,
            currentMa = snapshot.currentMa,
            timestampMs = timestampMs,
            sampleIntervalMs = SAMPLE_INTERVAL_MS
        ) ?: return

        db.cycleDao().insert(
            CycleEntity(
                startTimestamp = result.startTimestamp,
                endTimestamp = result.endTimestamp,
                startPercent = result.startPercent,
                mahDelivered = result.mahDelivered,
                isFullCalibrationCycle = true
            )
        )

        if (result.calibrationComplete) {
            notifyCalibrationDone(result.resultHealthPercent ?: 87)
        }
    }

    /** Batch 91: `CHANNEL_ALERT` lama dihapus (lihat KDoc VoltCareApplication) - notifikasi
     *  info non-alarm ini pindah ke `CHANNEL_ALERT_NOTIFY` (bukan channel ALARM, tidak perlu
     *  bypass DND utk sekadar info "kalibrasi selesai"). */
    private fun notifyCalibrationDone(healthPercent: Int) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val notification = NotificationCompat.Builder(this, VoltCareApplication.CHANNEL_ALERT_NOTIFY)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Kalibrasi selesai")
            .setContentText("3 siklus penuh tercapai. Health baterai terkalibrasi: $healthPercent%")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        manager.notify(CALIBRATION_DONE_NOTIF_ID, notification)
    }

    /** Cycle Counter presisi: akumulasi mAh lintas sesi charging (lihat BatteryUtils.CycleTracker). */
    private suspend fun processCycleTracking(snapshot: BatterySnapshot, timestampMs: Long) {
        val result = BatteryUtils.CycleTracker.processSample(
            context = applicationContext,
            isCharging = snapshot.isCharging,
            currentMa = snapshot.currentMa,
            timestampMs = timestampMs,
            sampleIntervalMs = SAMPLE_INTERVAL_MS
        ) ?: return

        db.cycleDao().insert(
            CycleEntity(
                startTimestamp = result.startTimestamp,
                endTimestamp = result.endTimestamp,
                startPercent = -1, // tidak relevan untuk cycle akumulasi (bisa lintas banyak sesi)
                mahDelivered = result.mahDelivered,
                isFullCalibrationCycle = false
            )
        )
    }

    private suspend fun evaluateRules(temperatureC: Float, percent: Int, isCharging: Boolean) {
        val rules = db.ruleDao().enabledOnce()
        // Batch 1.0.25: aturan yang dihapus/dimatikan melepas status edge-nya (aktif lagi = episode baru).
        AlertEdgeStore.retainOnly(applicationContext, rules.map { it.id }, "svc")
        rules.forEach { rule ->
            // Batch 1.0.22: satu aturan yang melempar tidak boleh membatalkan evaluasi aturan lain.
            try {
                checkRule(rule, temperatureC, percent, isCharging)
            } catch (e: Throwable) {
                CrashLogger.logCaught(applicationContext, "BatteryMonitorService.checkRule", e)
            }
        }
    }

    /** Batch 89: dipicu [ruleTableObserver] saat `smart_rule` berubah - baca kondisi terkini
     *  lalu evaluasi SAAT ITU JUGA, tanpa nunggu siklus monitorLoop() berikutnya (lihat KDoc
     *  [ruleTableObserver] utk root cause lengkap). */
    private suspend fun evaluateRulesNow() {
        val snapshot = BatteryUtils.readSnapshot(applicationContext)
        if (snapshot.percent < 0) return
        evaluateRules(snapshot.temperatureC, snapshot.percent, snapshot.isCharging)
    }

    private fun checkRule(rule: RuleEntity, temperatureC: Float, percent: Int, isCharging: Boolean) {
        // Batch 73: jadwal hari aktif mirip Google Clock. Hari ini tidak termasuk -> skip
        // total (bukan re-arm firedRuleIds - biar pas hari aktif berikutnya tiba, edge-triggered
        // tetap kerja normal dari kondisi apa pun saat itu, bukan ke-skip krn "sudah pernah fired").
        val today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK).toString()
        if (!rule.activeDays.split(",").map { it.trim() }.contains(today)) return

        if (rule.requireCharging && !isCharging) {
            // charger dicopot = kondisi jelas gagal, re-arm langsung
            AlertEdgeStore.rearm(applicationContext, rule.id, "svc", "charger dicopot")
            return
        }
        val triggered = isConditionMet(rule.conditionType, rule.conditionValue, temperatureC, percent)
        if (triggered) {
            // Root cause #2: edge-triggered - hanya bunyi sekali per episode, bukan tiap siklus
            // sampling (60s) selama kondisi tetap true (mis. charger belum dicopot = "looping").
            // Batch 1.0.25: klaim persisten bersama AlarmCheckReceiver (bertahan lintas proses mati / start ulang service).
            if (AlertEdgeStore.claim(applicationContext, rule, "svc", percent, isCharging)) fireAlert(rule)
        } else {
            // kondisi balik normal -> re-arm utk episode berikutnya
            AlertEdgeStore.rearm(applicationContext, rule.id, "svc", "kondisi kembali salah ($percent%)")
        }
    }

    private fun fireAlert(rule: RuleEntity) {
        // Wiring AlarmPlayer (Pending Queue #25, Batch 58 sebelumnya belum tersambung):
        // rule.actionType "ALARM" wajib bunyi+getar, bukan cuma notifikasi pasif.
        if (rule.actionType == "ALARM") {
            // Batch 89: rule.id diteruskan supaya AlarmPlayer tahu pemilik suara ini.
            AlarmPlayer.play(applicationContext, rule.alarmSoundUri, rule.alarmLoop, rule.id)
        }

        val manager = getSystemService(NotificationManager::class.java) ?: return
        val dismissIntent = Intent(applicationContext, BatteryMonitorService::class.java).apply {
            action = ACTION_DISMISS_ALARM
            putExtra(EXTRA_RULE_ID, rule.id)
        }
        val dismissPendingIntent = PendingIntent.getService(
            applicationContext, rule.id.toInt(), dismissIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        // Batch 91: channel ALARM (DND bypass, suara disuppress - AlarmPlayer handle sendiri)
        // vs channel NOTIFY (default sound, tanpa bypass) - lihat KDoc VoltCareApplication.
        val channelId = if (rule.actionType == "ALARM") {
            VoltCareApplication.CHANNEL_ALERT_ALARM
        } else {
            VoltCareApplication.CHANNEL_ALERT_NOTIFY
        }
        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Peringatan: ${rule.label}")
            .setContentText("Kondisi aturan cerdas terpenuhi.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            // Batch 90: kategori standar OS utk notifikasi bertipe alarm vs reminder pasif -
            // permintaan user "terapkan konfigurasi umum alarm/charger-trigger app".
            .setCategory(if (rule.actionType == "ALARM") NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            // Batch 88: rule ALARM -> ongoing (TIDAK bisa di-swipe), rule NOTIFY -> autoCancel
            // seperti sebelumnya (swipeable, tidak ada suara yang perlu dijaga). Lihat KDoc class.
            .setOngoing(rule.actionType == "ALARM")
            .setAutoCancel(rule.actionType != "ALARM")
            // Root cause #3: aksi eksplisit hentikan alarm yang sedang bunyi, tanpa perlu
            // tunggu kondisi reset sendiri (mis. cabut charger).
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Matikan Alarm", dismissPendingIntent)
        // Pending Queue #43 (Batch 93): full-screen intent ala alarm clock - HANYA rule ALARM
        // (rule NOTIFY tetap notifikasi biasa, tidak butuh perhatian sebesar layar penuh).
        if (rule.actionType == "ALARM" && canUseFullScreenIntent(manager)) {
            builder.setFullScreenIntent(fullScreenAlarmPendingIntent(rule), true)
        }
        manager.notify(ALERT_NOTIF_BASE_ID + rule.id.toInt(), builder.build())
    }

    /**
     * API 34+ (Android 14 "UpsideDownCake"): `USE_FULL_SCREEN_INTENT` kini bisa DICABUT user
     * lewat Settings meski sudah dideklarasikan di manifest (beda dari API 33 ke bawah yang
     * selalu granted otomatis begitu dideklarasikan). Cek eksplisit - kalau dicabut, fallback
     * diam-diam ke notifikasi biasa (TANPA full-screen), BUKAN skip notifikasi sama sekali;
     * di bawah API 34 method ini belum ada sama sekali, permission lama selalu berefek.
     */
    private fun canUseFullScreenIntent(manager: NotificationManager): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            manager.canUseFullScreenIntent()
        } else {
            true
        }
    }

    /** Pending Queue #43: PendingIntent ke [AlarmActivity] dedicated - lihat KDoc class di sana. */
    private fun fullScreenAlarmPendingIntent(rule: RuleEntity): PendingIntent {
        val intent = Intent(applicationContext, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra(EXTRA_RULE_ID, rule.id)
            putExtra(EXTRA_RULE_LABEL, rule.label)
        }
        return PendingIntent.getActivity(
            applicationContext, ALERT_NOTIF_BASE_ID + rule.id.toInt(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun updateNotification(percent: Int, temperatureC: Float, isCharging: Boolean) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val statusText = if (isCharging) "Mengecas" else "Tidak mengecas"
        val text = "$percent% - ${temperatureC}\u00B0C - $statusText"
        // Batch 1.0.22: teks sama = tidak ada yang perlu digambar ulang (sebelumnya notify() tiap sample + tiap broadcast).
        if (text == lastNotificationText) return
        manager.notify(NOTIF_ID, buildNotification(text))
        lastNotificationText = text
    }

    private fun buildNotification(text: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, VoltCareApplication.CHANNEL_MONITOR)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            // Batch 1.0.22: notifikasi status senyap - tanpa jam, tanpa alert ulang, kategori layanan.
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        private const val NOTIF_ID = 1001
        private const val ALERT_NOTIF_BASE_ID = 2000
        private const val CALIBRATION_DONE_NOTIF_ID = 2500
        private const val SAMPLE_INTERVAL_MS = 60_000L
        private const val RETENTION_MS = 30L * 24 * 60 * 60 * 1000
        const val ACTION_DISMISS_ALARM = "com.voltcare.app.action.DISMISS_ALARM"
        const val EXTRA_RULE_ID = "extra_rule_id"

        /** Pending Queue #43 (Batch 93): label rule utk ditampilkan di [AlarmActivity]
         *  full-screen - dipakai bersama oleh fireAlert() di sini & postAlertNotification()
         *  di AlarmCheckReceiver.kt (samakan persis, lihat KDoc masing-masing). */
        const val EXTRA_RULE_LABEL = "extra_rule_label"

        /** Batch 86: lihat KDoc handleFireAlarmRequest() - alarm SELALU diputar di proses
         *  service ini (bukan di proses AlarmCheckReceiver), supaya ringtone tidak ikut
         *  mati saat app dikill. */
        const val ACTION_FIRE_ALARM = "com.voltcare.app.action.FIRE_ALARM"
        const val EXTRA_ALARM_SOUND_URI = "extra_alarm_sound_uri"
        const val EXTRA_ALARM_LOOP = "extra_alarm_loop"

        /**
         * Batch 1.0.22: SATU-SATUNYA definisi "kondisi aturan terpenuhi" - dipakai service ini DAN
         * AlarmCheckReceiver (jangan diduplikasi lagi, jangan drift). `PERCENT_ABOVE` bermakna "lebih dari",
         * TAPI ambang >= 100 mustahil terpenuhi (persen maksimum 100, `100 > 100` selalu false) sehingga
         * preset "Alarm Batas Charge 100%" (UI menerima 1-100) tak pernah bunyi; ambang itu diperlakukan
         * sebagai "mencapai 100%". Ambang di bawah 100 tidak berubah.
         */
        fun isConditionMet(conditionType: String, conditionValue: Float, temperatureC: Float, percent: Int): Boolean =
            when (conditionType) {
                "TEMP_ABOVE" -> temperatureC > conditionValue
                "PERCENT_ABOVE" -> percent > conditionValue || (conditionValue >= 100f && percent >= 100)
                "PERCENT_BELOW" -> percent < conditionValue
                else -> false
            }
    }
}

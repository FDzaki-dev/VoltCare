package com.voltcare.app.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.edit
import androidx.core.net.toUri

/**
 * AlarmPlayer (Batch 58 - core engine Custom Alarm; Batch 66 - opsi loop terus-menerus)
 *
 * Memutar nada alarm (custom pilihan user via RingtoneManager.ACTION_RINGTONE_PICKER, atau
 * default sistem TYPE_ALARM jika belum diatur) + getar, dipicu saat RuleAction.ALARM
 * terpenuhi. Fail-safe total (try-catch, tidak pernah throw ke caller) - konsisten pola
 * CrashLogger.kt/ShizukuManager.kt/UpdateManager.kt di project ini.
 *
 * Belum diwiring (Pending Queue baru, Batch 66): `RulesViewModel.saveRule()`/`RuleFormDialog`
 * (RulesScreen.kt) belum punya toggle "Ulangi terus" utk isi `RuleEntity.alarmLoop`, dan
 * `BatteryMonitorService.fireAlert()` masih manggil `play()` tanpa param [loop] (default false,
 * perilaku lama tidak berubah sampai wiring selesai). Pola sama seperti Batch 58 -> 25/26.
 *
 * Batch 89 (fix bug laporan user - "tombol Matikan Alarm cuma matiin notifikasi stale, suara
 * tetap ada; notifikasi fresh yang bisa matiin suaranya"): root cause GANDA, keduanya di sini,
 * bukan di layer notifikasi:
 * 1. [play]/[stop] SEBELUMNYA tidak `@Synchronized` - dipanggil dari 2 jalur independen yang
 *    bisa hampir bersamaan (`BatteryMonitorService.fireAlert()` langsung di coroutine service,
 *    VS `AlarmCheckReceiver` -> ACTION_FIRE_ALARM -> `handleFireAlarmRequest()` di thread
 *    onStartCommand()) - race klasik: kedua panggilan `play()` bisa sama-sama baca
 *    `activeRingtone` masih null saat masing-masing memanggil stop() di awal, lalu SAMA-SAMA
 *    lanjut buat+putar Ringtone baru & assign `activeRingtone` - siapa assign TERAKHIR yang
 *    "menang" jadi satu-satunya yang bisa distop, Ringtone yang KALAH jadi orphan tanpa
 *    referensi - terus bunyi tanpa bisa dihentikan tombol apa pun (persis gejala laporan user).
 * 2. Notifikasi/tombol dismiss dilacak PER rule.id (ID notifikasi beda tiap rule), TAPI
 *    AlarmPlayer ini singleton GLOBAL (cuma 1 suara bisa aktif). Kalau 2 rule ALARM ke-trigger
 *    berdekatan, rule kedua diam-diam menggantikan suara rule pertama (play() manggil stop()
 *    dulu) - notifikasi rule PERTAMA masih nongkrong (ongoing sejak Batch 88, tak bisa
 *    di-swipe) padahal suaranya sendiri sudah mati duluan ("stale"), sedangkan notifikasi rule
 *    KEDUA ("fresh") itulah pemilik suara yang sungguh masih bunyi. handleDismissAlarm()
 *    sebelumnya manggil `AlarmPlayer.stop()` TANPA syarat siapa pemiliknya - tombol notifikasi
 *    stale jadi tidak berefek ke suara (sudah mati duluan), sementara efeknya BISA salah
 *    matikan suara rule lain kalau urutan kebalik. Fix: [activeRuleId] melacak rule pemilik
 *    suara saat ini; [stop] sekarang terima [ruleId] opsional - hanya benar-benar stop kalau
 *    ruleId cocok pemilik saat ini (atau dipanggil tanpa ruleId = force-stop total, dipakai
 *    internal oleh [play] sendiri sebelum mulai suara baru).
 *
 * Batch 90 (permintaan user - "terapkan konfigurasi yang umum dipakai alarm/charger-trigger
 * app", proaktif tanpa laporan bug spesifik): 1 config standar diterapkan di sini -
 * [ensureAudibleAlarmVolume] menaikkan stream ALARM ke batas minimum audible kalau kebetulan
 * 0/mute saat [play] dipanggil. Ini gotcha paling umum di app alarm/reminder (banyak keluhan
 * "alarm gak bunyi" ternyata bukan bug kode, tapi stream ALARM device kebetulan ke-mute, mis.
 * kepencet tombol volume). TIDAK butuh izin khusus (beda dari stream RINGER yang butuh Notification
 * Policy Access di API 23+) - `setStreamVolume(STREAM_ALARM, ...)` selalu diizinkan. Sengaja
 * HANYA menaikkan kalau 0 (tidak pernah menurunkan/mengubah kalau user sudah set volume apa pun
 * di atas 0) - tidak melawan preferensi volume user, cuma jaga-jaga dari kondisi benar-benar bisu
 * total yang bikin alarm tidak berguna sama sekali.
 *
 * Batch 1.0.22 (laporan user: "alarm tidak berfungsi padahal syarat trigger terpenuhi"): [resolveUri]
 * memanggil `RingtoneManager.getActualDefaultRingtoneUri(null, TYPE_ALARM)` - Context `null` melempar
 * NullPointerException di dalam framework (ia memakai `context.getContentResolver()`), dan exception itu
 * langsung ditelan `catch (Throwable)` di [play]: aturan TANPA nada custom (`alarmSoundUri == null`, termasuk
 * SEMUA preset "Alarm Batas Charge") hanya memunculkan notifikasi tanpa suara/getar. Sekarang Context dikirim,
 * tiap langkah resolusi punya fallback sendiri, dan exception yang tertangkap disimpan mentah lewat
 * [CrashLogger.logCaught] (sebelumnya hilang tanpa jejak). Wake lock juga dilepas bila [play] gagal sebelum
 * suara mulai (sebelumnya tertahan sampai timeout 5 menit).
 *
 * Batch 1.0.112 (permintaan user - "alarm reminder kebal dimatikan, walau device Doze/sleep"): pemutaran kini punya
 * CATATAN PERSISTEN ([RingRecord], SharedPreferences) yang ditulis SEBELUM suara dimulai dan hanya dihapus oleh [stop]
 * (tombol Matikan Alarm / AlarmActivity). Akar celah lama: status "sudah bunyi" disimpan persisten ([AlertEdgeStore.claim])
 * tetapi status "sedang/akan berbunyi" hanya di memori - proses dimatikan OEM/sistem di antara klaim dan suara (atau di tengah
 * nada loop) = alarm hilang untuk episode itu dan tak pernah diulang. Sekarang [resumeIfInterrupted] (dipanggil tiap
 * `onStartCommand` service, tiap siklus monitor, dan jalur cadangan receiver/WorkManager) memutar ulang bila keputusan
 * [RingResumePolicy] mengatakan terputus. Wake lock nada loop = batas resume (bukan 5 menit) agar CPU tak tidur di tengah dering.
 */
object AlarmPlayer {

    /** Ringtone aktif saat ini (kalau ada) supaya bisa distop manual/saat notifikasi di-dismiss. */
    @Volatile private var activeRingtone: Ringtone? = null

    /** Batch 89: rule.id pemilik suara yang SEDANG aktif (-1L = tidak ada/tidak diketahui). */
    @Volatile private var activeRuleId: Long = -1L

    /** Vibrator yang sedang menjalankan pola getar (kalau ada) - dipakai [stopVibration]. */
    @Volatile private var activeVibrator: Vibrator? = null

    /**
     * Root cause "notifikasi tetap ada tapi suara berhenti": notifikasi statis tidak
     * butuh CPU, sedangkan playback Ringtone butuh CPU aktif - tanpa wake lock, CPU
     * suspend (Doze/deep sleep) begitu layar mati dan suara terpotong di tengah jalan.
     * Timeout wajib diisi (bukan acquire tanpa batas) sbg fail-safe kalau [stop] gagal
     * terpanggil - cegah wake lock leak yang malah nguras baterai terus-menerus.
     */
    @Volatile private var wakeLock: PowerManager.WakeLock? = null
    private const val WAKE_LOCK_TIMEOUT_MS = 5 * 60 * 1000L // 5 menit, cukup utk nada terpanjang + loop wajar

    /**
     * Mulai putar alarm. [customSoundUri] dari RuleEntity.alarmSoundUri (nullable - null berarti
     * pakai nada alarm default sistem). [loop] dari RuleEntity.alarmLoop - true = nada + getar
     * diulang terus sampai [stop] dipanggil manual (tombol "Matikan Alarm"); false (default) =
     * main 1x sampai selesai lalu berhenti sendiri. [ruleId] (Batch 89) = rule.id pemilik suara
     * ini, dicatat ke [activeRuleId] supaya [stop] bisa tahu siapa pemilik suara saat ini -
     * default -1L (tidak diketahui) untuk pemanggil lama yang belum sempat dikinikan.
     */
    @Synchronized
    fun play(context: Context, customSoundUri: String?, loop: Boolean = false, ruleId: Long = -1L) {
        startPlayback(context, customSoundUri, loop, ruleId, System.currentTimeMillis(), 0)
    }

    /**
     * Batch 1.0.112: inti pemutaran, dipakai [play] (dering baru) dan [resumeIfInterrupted] (dering terputus; [requestedAtMs]
     * ASLI dipertahankan agar batas [RingResumePolicy.MAX_RESUME_MS] dihitung dari permintaan pertama). Catatan persisten
     * ditulis SEBELUM suara apa pun - jika proses mati sesudah baris itu, dering tetap bisa dilanjutkan proses berikutnya.
     */
    private fun startPlayback(
        context: Context,
        customSoundUri: String?,
        loop: Boolean,
        ruleId: Long,
        requestedAtMs: Long,
        previousAttempts: Int
    ) {
        try {
            writeRecord(context, RingRecord(ruleId, customSoundUri, loop, requestedAtMs, 0L, previousAttempts + 1))
            stopInternal() // pastikan tidak ada ringtone lama yang masih diputar bersamaan
            acquireWakeLock(context, loop)
            ensureAudibleAlarmVolume(context)
            val uri: Uri = resolveUri(context, customSoundUri)
            val ringtone = RingtoneManager.getRingtone(context, uri)
            if (ringtone == null) {
                releaseWakeLock()
                return
            }
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            ringtone.isLooping = loop
            ringtone.play()
            activeRingtone = ringtone
            activeRuleId = ruleId
            vibrate(context, loop)
            markStarted(context)
        } catch (e: Throwable) {
            // Fail-safe, sesuai konvensi project: tidak pernah throw ke caller. Batch 1.0.22: simpan mentah (bukan ditelan).
            releaseWakeLock()
            CrashLogger.logCaught(context, "AlarmPlayer.play", e)
        }
    }

    /** Batch 1.0.112: true bila ringtone proses ini sedang benar-benar berbunyi. */
    @Synchronized
    fun isPlaying(): Boolean = try {
        activeRingtone?.isPlaying == true
    } catch (e: Throwable) {
        false
    }

    /**
     * Batch 1.0.112: putar ulang dering yang TERPUTUS (proses dimatikan sebelum/di tengah suara) menurut [RingResumePolicy].
     * Aman dipanggil sesering apa pun dari mana pun (murni baca prefs bila tak ada catatan). [source] = label buku kejadian
     * ("svc"/"rcv"). Mengembalikan true bila pemutaran ulang dimulai. Dering sekali-putar yang sudah selesai sendiri
     * dibersihkan, bukan diulang.
     */
    @Synchronized
    fun resumeIfInterrupted(context: Context, source: String): Boolean {
        return try {
            val appContext = context.applicationContext
            val record = readRecord(appContext) ?: return false
            val now = System.currentTimeMillis()
            val playing = isPlaying()
            if (RingResumePolicy.shouldResume(record, playing, now)) {
                AlertEdgeStore.note(
                    appContext, source, "ALARM_DILANJUTKAN",
                    "dering aturan ${record.ruleId} terputus (loop=${record.loop}, percobaan ke-${record.attempts + 1}); diputar ulang"
                )
                startPlayback(appContext, record.soundUri, record.loop, record.ruleId, record.requestedAtMs, record.attempts)
                true
            } else {
                val expired = now - record.requestedAtMs >= RingResumePolicy.MAX_RESUME_MS || now < record.requestedAtMs
                val finishedOnce = !playing && !record.loop && record.startedAtMs != 0L
                if (expired || finishedOnce || record.attempts >= RingResumePolicy.MAX_ATTEMPTS) clearRecord(appContext)
                false
            }
        } catch (e: Throwable) {
            CrashLogger.logCaught(context, "AlarmPlayer.resumeIfInterrupted", e)
            false
        }
    }

    /**
     * Hentikan ringtone yang sedang diputar (kalau ada). Aman dipanggil kapan pun.
     * Batch 89: [ruleId] opsional - kalau diisi (>= 0) DAN ada pemilik suara saat ini yang
     * BEDA rule (bukan -1L/tidak diketahui), panggilan ini di-skip total (rule ini bukan
     * pemilik suara yang sedang aktif, jangan matikan suara rule lain secara tidak sengaja).
     * Tanpa [ruleId] = force-stop total tanpa syarat. Batch 1.0.112: [context] wajib (catatan dering persisten dihapus dari
     * proses mana pun); [play] memakai [stopInternal] yang TIDAK menghapus catatan.
     */
    @Synchronized
    fun stop(context: Context, ruleId: Long = -1L) {
        // Batch 1.0.112: pemilik suara = pemilik di memori, atau (setelah proses dimulai ulang) pemilik di catatan persisten.
        val owner = if (activeRuleId >= 0) activeRuleId else readRecord(context)?.ruleId ?: -1L
        if (ruleId >= 0 && owner >= 0 && ruleId != owner) return
        stopInternal()
        clearRecord(context) // dimatikan SENGAJA oleh user -> jangan pernah dilanjutkan lagi
    }

    private fun stopInternal() {
        try {
            activeRingtone?.let { if (it.isPlaying) it.stop() }
        } catch (e: Throwable) {
            // Fail-safe.
        } finally {
            activeRingtone = null
            activeRuleId = -1L
        }
        stopVibration()
        releaseWakeLock()
    }

    // ---- Batch 1.0.112: catatan dering persisten (SharedPreferences; proses tunggal, `@Synchronized` di pemanggil) ----

    private const val RING_PREFS = "voltcare_alarm_ring"
    private const val K_RULE = "rule"
    private const val K_URI = "uri"
    private const val K_LOOP = "loop"
    private const val K_REQUESTED = "requested_at"
    private const val K_STARTED = "started_at"
    private const val K_ATTEMPTS = "attempts"

    private fun ringPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(RING_PREFS, Context.MODE_PRIVATE)

    private fun readRecord(context: Context): RingRecord? {
        val p = ringPrefs(context)
        val requestedAt = p.getLong(K_REQUESTED, 0L)
        if (requestedAt == 0L) return null
        return RingRecord(
            ruleId = p.getLong(K_RULE, -1L),
            soundUri = p.getString(K_URI, null),
            loop = p.getBoolean(K_LOOP, false),
            requestedAtMs = requestedAt,
            startedAtMs = p.getLong(K_STARTED, 0L),
            attempts = p.getInt(K_ATTEMPTS, 0)
        )
    }

    /** `commit` sinkron (berkas kecil): catatan HARUS sudah di disk sebelum suara dimulai, itulah gunanya. */
    private fun writeRecord(context: Context, record: RingRecord) {
        ringPrefs(context).edit(commit = true) {
            putLong(K_RULE, record.ruleId)
            if (record.soundUri == null) remove(K_URI) else putString(K_URI, record.soundUri)
            putBoolean(K_LOOP, record.loop)
            putLong(K_REQUESTED, record.requestedAtMs)
            putLong(K_STARTED, record.startedAtMs)
            putInt(K_ATTEMPTS, record.attempts)
        }
    }

    private fun markStarted(context: Context) {
        ringPrefs(context).edit(commit = true) { putLong(K_STARTED, System.currentTimeMillis()) }
    }

    private fun clearRecord(context: Context) {
        ringPrefs(context).edit(commit = true) { clear() }
    }

    private fun acquireWakeLock(context: Context, loop: Boolean) {
        try {
            val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "VoltCare:AlarmWakeLock")
            lock.setReferenceCounted(false)
            // Batch 1.0.112: nada loop tidak selesai sendiri -> wake lock sepanjang batas resume (bukan 5 mnt) agar CPU tak tidur di tengah dering.
            lock.acquire(if (loop) RingResumePolicy.MAX_RESUME_MS else WAKE_LOCK_TIMEOUT_MS)
            wakeLock = lock
        } catch (e: Throwable) {
            // Fail-safe: gagal acquire wake lock tidak boleh gagalkan alarm secara total.
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let { if (it.isHeld) it.release() }
        } catch (e: Throwable) {
            // Fail-safe.
        } finally {
            wakeLock = null
        }
    }

    /**
     * Batch 90: kalau stream ALARM device kebetulan 0 (mute total), naikkan ke ~40% dari
     * maksimum sebelum mulai putar - lihat KDoc class utk alasan. Tidak pernah menyentuh
     * volume kalau sudah > 0 (apapun angkanya, itu preferensi user, bukan bug).
     */
    private fun ensureAudibleAlarmVolume(context: Context) {
        try {
            val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            val current = am.getStreamVolume(AudioManager.STREAM_ALARM)
            if (current > 0) return
            val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val floor = (max * 0.4f).toInt().coerceAtLeast(1)
            am.setStreamVolume(AudioManager.STREAM_ALARM, floor, 0)
        } catch (e: Throwable) {
            // Fail-safe: gagal cek/naikkan volume tidak boleh gagalkan alarm secara total.
        }
    }

    /** Uri custom kalau valid & bisa di-parse, fallback ke TYPE_ALARM default sistem. */
    private fun resolveUri(context: Context, customSoundUri: String?): Uri {
        if (!customSoundUri.isNullOrBlank()) {
            try {
                return customSoundUri.toUri()
            } catch (e: Throwable) {
                // Fallback ke default di bawah.
            }
        }
        return defaultAlarmUri(context)
    }

    /**
     * Batch 1.0.22: nada alarm default pilihan user (`getActualDefaultRingtoneUri` WAJIB diberi Context,
     * `null` = NullPointerException), fallback ke URI default sistem `getDefaultUri` bila itu kosong/gagal.
     */
    private fun defaultAlarmUri(context: Context): Uri {
        try {
            val actual = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
            if (actual != null) return actual
        } catch (e: Throwable) {
            CrashLogger.logCaught(context, "AlarmPlayer.defaultAlarmUri", e)
        }
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
    }

    private fun currentVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun vibrate(context: Context, loop: Boolean) {
        try {
            val vibrator = currentVibrator(context) ?: return
            if (!vibrator.hasVibrator()) return
            activeVibrator = vibrator

            val effect = if (loop) {
                // Pola getar-jeda diulang terus (repeat index 0) selaras nada yang looping,
                // dihentikan bareng stop() saat user pencet "Matikan Alarm".
                VibrationEffect.createWaveform(longArrayOf(700, 300), 0)
            } else {
                VibrationEffect.createOneShot(700, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            vibrator.vibrate(effect)
        } catch (e: Throwable) {
            // Fail-safe.
        }
    }

    private fun stopVibration() {
        try {
            activeVibrator?.cancel()
        } catch (e: Throwable) {
            // Fail-safe.
        } finally {
            activeVibrator = null
        }
    }
}

/**
 * Batch 1.0.112: catatan persisten satu dering alarm. [startedAtMs] 0 = permintaan dicatat tetapi suara BELUM terbukti
 * mulai (proses mati / gagal sebelum `Ringtone.play()`); [attempts] = jumlah percobaan memutar (pagar anti-loop gagal).
 */
data class RingRecord(
    val ruleId: Long,
    val soundUri: String?,
    val loop: Boolean,
    val requestedAtMs: Long,
    val startedAtMs: Long,
    val attempts: Int
)

/**
 * Keputusan murni (tanpa Android, bisa diuji JVM): perlukah dering yang tercatat diputar ulang.
 * - Sedang berbunyi di proses ini -> tidak.
 * - Lewat [MAX_RESUME_MS] sejak diminta -> tidak (alarm basi; user dianggap sudah tahu).
 * - Percobaan >= [MAX_ATTEMPTS] -> tidak (nada rusak jangan diulang selamanya tiap menit).
 * - Nada loop -> ya (tak pernah selesai sendiri; hanya [AlarmPlayer.stop] yang mengakhiri).
 * - Nada sekali putar -> ya HANYA bila suara belum pernah terbukti mulai (selesai sendiri bukan "terputus").
 */
object RingResumePolicy {
    const val MAX_RESUME_MS = 30 * 60 * 1000L
    const val MAX_ATTEMPTS = 6

    fun shouldResume(record: RingRecord?, playingNow: Boolean, nowMs: Long): Boolean {
        if (record == null || playingNow) return false
        if (nowMs - record.requestedAtMs >= MAX_RESUME_MS || nowMs < record.requestedAtMs) return false
        if (record.attempts >= MAX_ATTEMPTS) return false
        return record.loop || record.startedAtMs == 0L
    }
}

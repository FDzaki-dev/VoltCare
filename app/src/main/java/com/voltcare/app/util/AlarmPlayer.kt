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
        try {
            stopInternal() // pastikan tidak ada ringtone lama yang masih diputar bersamaan
            acquireWakeLock(context)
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
        } catch (e: Throwable) {
            // Fail-safe, sesuai konvensi project: tidak pernah throw ke caller. Batch 1.0.22: simpan mentah (bukan ditelan).
            releaseWakeLock()
            CrashLogger.logCaught(context, "AlarmPlayer.play", e)
        }
    }

    /**
     * Hentikan ringtone yang sedang diputar (kalau ada). Aman dipanggil kapan pun.
     * Batch 89: [ruleId] opsional - kalau diisi (>= 0) DAN ada pemilik suara saat ini yang
     * BEDA rule (bukan -1L/tidak diketahui), panggilan ini di-skip total (rule ini bukan
     * pemilik suara yang sedang aktif, jangan matikan suara rule lain secara tidak sengaja).
     * Dipanggil tanpa argumen (dari [play] sendiri, lewat [stopInternal]) = force-stop total
     * tanpa syarat, dipakai internal sebelum mulai suara baru.
     */
    @Synchronized
    fun stop(ruleId: Long = -1L) {
        if (ruleId >= 0 && activeRuleId >= 0 && ruleId != activeRuleId) return
        stopInternal()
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

    private fun acquireWakeLock(context: Context) {
        try {
            val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "VoltCare:AlarmWakeLock")
            lock.setReferenceCounted(false)
            lock.acquire(WAKE_LOCK_TIMEOUT_MS)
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

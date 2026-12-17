package com.voltcare.app.util

import android.app.ActivityManager
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import com.voltcare.app.AlarmActivity
import com.voltcare.app.MainActivity
import com.voltcare.app.VoltCareApplication

/**
 * Batch 1.0.138: timer uji layar alarm (menu "Uji Alarm" di Pengaturan). Sarana menguji TEMA layar alarm tanpa menunggu aturan sungguhan:
 * user mengatur waktu custom, saat waktu habis [AlarmActivity] tampil memakai tema yang sedang aktif.
 *
 * - Berdiri SENDIRI, tidak menyentuh jalur alarm sungguhan: tanpa aturan di Room, tanpa `AlarmPlayer`/service, TANPA suara (yang diuji
 *   hanya tampilan). Satu timer pada satu waktu; memulai lagi menimpa yang lama.
 * - Dijadwalkan lewat `AlarmManager.setAlarmClock` (RTC_WAKEUP) ke [AlarmTestReceiver], pola sama dgn rantai alarm sungguhan (Batch 87).
 *   Batch 1.0.139 (laporan user: timer baru "aktif" setelah layar dibuka + masuk app): `setExactAndAllowWhileIdle` pada Doze/hemat daya OEM
 *   (Transsion) DITUNDA sampai perangkat dipakai lagi; `setAlarmClock` dikecualikan dari penundaan itu dan membangunkan perangkat tepat
 *   waktu (harga: ikon jam alarm di status bar selama timer berjalan). Jatuh ke exact-idle lalu inexact bila izin exact ditolak. Akhir timer
 *   (jam dinding) disimpan di SharedPreferences supaya hitung mundur di Pengaturan tahan rotasi/proses dimulai ulang.
 * - Cara layar muncul: `startActivity` langsung SELALU dicoba (app di depan pasti boleh; dari latar sistem boleh menolak tanpa galat), dan
 *   bila app tidak di depan atau start gagal, notifikasi full-screen-intent di channel alarm ikut dikirim (layar terkunci/mati = layar alarm
 *   penuh; layar menyala di app lain = notifikasi, ketuk untuk membuka), pola sama dgn alarm sungguhan. Notifikasi dibatalkan saat layar
 *   alarm dimatikan ([NOTIF_ID], `AlarmActivity.dismissAlarm`). Aman: [AlarmActivity] sudah ber-task sendiri (Batch 1.0.137).
 * - [AlarmActivity.dismissAlarm] memanggil `AlarmPlayer.stop(ctx, TEST_RULE_ID)`; id negatif = berhenti tanpa syarat (hanya mematikan
 *   dering sungguhan bila kebetulan sedang berbunyi bersamaan; tak ada dering = tak berefek).
 *
 * Nama extra ([EXTRA_RULE_ID], [EXTRA_RULE_LABEL]) SENGAJA diduplikasi dari `BatteryMonitorService` (util tidak boleh bergantung ke
 * service; pagar arsitektur) dan dikunci oleh `AlarmTestTimerTest`.
 */
object AlarmTestTimer {

    /** Durasi uji: minimum 3 detik (cukup menutup layar), maksimum 99 menit 59 detik (dua digit menit). */
    const val MIN_SECONDS = 3
    const val MAX_SECONDS = 99 * 60 + 59

    /** Id aturan palsu (negatif: tak bentrok dgn `RuleEntity.id`, tak ada notifikasi aturan yang dibatalkan) + label tampil di layar alarm. */
    const val TEST_RULE_ID = -2L
    const val TEST_LABEL = "Uji tema alarm"

    /** Id notifikasi uji (dibatalkan `AlarmActivity` saat layar alarm uji dimatikan). */
    const val NOTIF_ID = 2600

    /** Nama extra `AlarmActivity`; salinan literal dari `BatteryMonitorService.EXTRA_RULE_ID`/`EXTRA_RULE_LABEL` (dikunci tes). */
    const val EXTRA_RULE_ID = "extra_rule_id"
    const val EXTRA_RULE_LABEL = "extra_rule_label"

    private const val PREFS_NAME = "voltcare_alarm_test"
    private const val KEY_END_AT = "end_at_ms"
    private const val REQUEST_CODE = 9101
    private const val NOTIF_TIMEOUT_MS = 20_000L
    private const val MS_PER_SECOND = 1000L
    private const val SECONDS_PER_MINUTE = 60
    private const val MAX_DIGITS = 6

    /**
     * Murni: gabungkan isian menit + detik menjadi total detik. Isian kosong = 0; bukan angka murni = null; total di bawah
     * [MIN_SECONDS] = null (belum valid); di atas [MAX_SECONDS] dipotong ke [MAX_SECONDS]. "0 menit 90 detik" = 90 detik.
     */
    fun parseSeconds(minutesText: String, secondsText: String): Int? {
        val minutes = digitsOrNull(minutesText) ?: return null
        val seconds = digitsOrNull(secondsText) ?: return null
        val total = minutes * SECONDS_PER_MINUTE + seconds
        return if (total < MIN_SECONDS) null else total.coerceAtMost(MAX_SECONDS.toLong()).toInt()
    }

    private fun digitsOrNull(text: String): Long? {
        if (text.isEmpty()) return 0L
        if (text.length > MAX_DIGITS || !text.all { it in '0'..'9' }) return null
        return text.toLong()
    }


    /** Murni: sisa waktu [remainingMs] sebagai "mm:ss", dibulatkan KE ATAS ke detik utuh (0,2 dtk tersisa = "00:01"); <= 0 = "00:00". */
    fun formatRemaining(remainingMs: Long): String {
        if (remainingMs <= 0L) return "00:00"
        val totalSeconds = (remainingMs + MS_PER_SECOND - 1) / MS_PER_SECOND
        val minutes = totalSeconds / SECONDS_PER_MINUTE
        val seconds = totalSeconds % SECONDS_PER_MINUTE
        return minutes.toString().padStart(2, '0') + ":" + seconds.toString().padStart(2, '0')
    }

    /** Akhir timer yang sedang berjalan (jam dinding, ms) atau 0 bila tak ada / sudah lewat. */
    fun endAtMs(context: Context): Long {
        val end = prefs(context).getLong(KEY_END_AT, 0L)
        return if (end > System.currentTimeMillis()) end else 0L
    }

    /** Mulai (atau timpa) timer [seconds] detik; hasil = akhir timer (jam dinding, ms), 0 bila AlarmManager tak tersedia. */
    fun start(context: Context, seconds: Int): Long {
        val app = context.applicationContext
        val manager = app.getSystemService(AlarmManager::class.java) ?: return 0L
        val total = seconds.coerceIn(MIN_SECONDS, MAX_SECONDS)
        val delayMs = total * MS_PER_SECOND
        val endAt = System.currentTimeMillis() + delayMs
        val operation = alarmPendingIntent(app)
        schedule(app, manager, endAt, operation)
        prefs(app).edit { putLong(KEY_END_AT, endAt) }
        return endAt
    }

    /** Jadwal paling tepat yang diizinkan: alarm-clock, lalu exact-idle, lalu inexact-idle (tiap penolakan izin dicatat). */
    private fun schedule(context: Context, manager: AlarmManager, endAt: Long, operation: PendingIntent) {
        try {
            val show = PendingIntent.getActivity(
                context, REQUEST_CODE, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(endAt, show), operation)
            return
        } catch (e: SecurityException) {
            CrashLogger.logCaught(context, "AlarmTestTimer.setAlarmClock", e)
        }
        try {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, operation)
        } catch (e: SecurityException) {
            CrashLogger.logCaught(context, "AlarmTestTimer.setExact", e)
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, operation)
        }
    }

    /** Batalkan timer yang berjalan (aman dipanggil kapan pun). */
    fun cancel(context: Context) {
        val app = context.applicationContext
        app.getSystemService(AlarmManager::class.java)?.cancel(alarmPendingIntent(app))
        clear(app)
    }

    internal fun clear(context: Context) {
        prefs(context).edit { remove(KEY_END_AT) }
    }

    /** Tampilkan layar alarm uji sekarang (dipanggil [AlarmTestReceiver] saat waktu habis). */
    internal fun present(context: Context) {
        val intent = alarmIntent(context)
        var started = false
        try {
            context.startActivity(intent)
            started = true
        } catch (e: Throwable) {
            CrashLogger.logCaught(context, "AlarmTestTimer.present", e)
        }
        // Dari latar sistem menolak `startActivity` TANPA galat, jadi tanpa app di depan notifikasi full-screen-intent selalu ikut.
        if (!started || !isAppInFront()) postFullScreenNotification(context, intent)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun alarmPendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, REQUEST_CODE, Intent(context, AlarmTestReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun alarmIntent(context: Context): Intent =
        Intent(context, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            putExtra(EXTRA_RULE_ID, TEST_RULE_ID)
            putExtra(EXTRA_RULE_LABEL, TEST_LABEL)
        }

    /** Hanya proses TOP (UI app terlihat) yang pasti boleh `startActivity` dari receiver; layanan latar (monitor) tidak cukup. */
    private fun isAppInFront(): Boolean {
        val state = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(state)
        return state.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    private fun postFullScreenNotification(context: Context, intent: Intent) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val target = PendingIntent.getActivity(
            context, NOTIF_ID, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = NotificationCompat.Builder(context, VoltCareApplication.CHANNEL_ALERT_ALARM)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(TEST_LABEL)
            .setContentText("Waktu habis. Ketuk untuk membuka layar alarm.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setTimeoutAfter(NOTIF_TIMEOUT_MS)
            .setContentIntent(target)
        val allowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) manager.canUseFullScreenIntent() else true
        if (allowed) builder.setFullScreenIntent(target, true)
        manager.notify(NOTIF_ID, builder.build())
    }
}

/** Penerima alarm timer uji: hapus status berjalan lalu tampilkan layar alarm (lihat [AlarmTestTimer]). Terdaftar di manifest, tidak diekspor. */
class AlarmTestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        try {
            AlarmTestTimer.clear(context)
            AlarmTestTimer.present(context)
        } catch (e: Throwable) {
            CrashLogger.logCaught(context, "AlarmTestReceiver.onReceive", e)
        }
    }
}

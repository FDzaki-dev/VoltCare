package com.voltcare.app.util

import android.app.ActivityManager
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import com.voltcare.app.BuildConfig
import com.voltcare.app.VoltCareApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Pengumpul logcat (Batch 1.0.24) - SNAPSHOT sekali jalan (`logcat -d`), BUKAN streaming: proses logcat dijalankan,
 * dibaca sampai habis (atau batas waktu), lalu selesai. Memori dibatasi (ring buffer baris + total karakter), tiap
 * baris disensor ([LogRedactor]) dan dipangkas.
 *
 * Sumber data:
 * 1. Log aplikasi (tanpa izin khusus): `logcat -d` hanya mengembalikan log uid aplikasi ini, termasuk proses
 *    SEBELUMNYA yang masih ada di buffer (berguna setelah crash/kill).
 * 2. Riwayat proses `ApplicationExitInfo` (Android 11+): alasan resmi proses berhenti (crash, ANR, memori, OEM).
 * 3. Konteks perangkat + status izin/pembatasan latar belakang.
 * 4. OPSIONAL bila Shizuku aktif: baris log sistem yang menyebut paket ini (ActivityManager, am_kill, am_proc_died,
 *    lowmemorykiller) dan app-ops terpilih. Difilter di sisi shell (`grep`) sehingga keluarannya kecil.
 *
 * Semua fungsi fail-safe: kegagalan dicatat di [RawCapture.error], tidak pernah melempar ke pemanggil.
 */
object LogcatCollector {

    private const val LOGCAT_BIN = "/system/bin/logcat"
    private const val APP_TAIL_LINES = 2500
    private const val APP_MAX_CHARS = 700_000
    private const val APP_TIMEOUT_MS = 6_000L
    private const val CRASH_TAIL_MAX_CHARS = 60_000
    private const val MAX_LINE_CHARS = 600
    private const val KILL_GRACE_MS = 500L
    private const val EXIT_WAIT_MS = 500L
    private const val SYSTEM_SCAN_LINES = 30_000
    private const val SYSTEM_KEEP_LINES = 400
    private const val APPOPS_KEEP_LINES = 24
    private const val EXIT_HISTORY_MAX = 12
    private const val APPOPS_FILTER =
        "RUN_IN_BACKGROUND|RUN_ANY_IN_BACKGROUND|START_FOREGROUND|WAKE_LOCK|POST_NOTIFICATION|" +
            "SCHEDULE_EXACT_ALARM|USE_EXACT_ALARM|USE_FULL_SCREEN_INTENT|GET_USAGE_STATS|BOOT_COMPLETED|REQUEST_INSTALL_PACKAGES"
    private const val MB = 1024L * 1024L

    /** Hanya karakter aman untuk disisipkan ke skrip `sh -c` (nama paket Android). */
    private val SAFE_PACKAGE = Regex("[A-Za-z0-9._]+")

    /** Ring buffer baris: memori terbatas (jumlah baris DAN total karakter); yang terlama dibuang. Aman lintas thread. */
    private class LineRing(private val maxLines: Int, private val maxChars: Int) {
        private val deque = java.util.ArrayDeque<String>()
        private var chars = 0
        private var seen = 0
        private var dropped = 0

        @Synchronized
        fun add(line: String) {
            seen++
            val clipped = clipLine(line)
            deque.addLast(clipped)
            chars += clipped.length
            while (deque.size > maxLines || chars > maxChars) {
                val removed = deque.pollFirst() ?: break
                chars -= removed.length
                dropped++
            }
        }

        @Synchronized
        fun lines(): List<String> = ArrayList(deque)

        @Synchronized
        fun seenCount(): Int = seen

        @Synchronized
        fun droppedCount(): Int = dropped
    }

    private fun clipLine(line: String): String =
        if (line.length > MAX_LINE_CHARS) line.take(MAX_LINE_CHARS) + "...[+${line.length - MAX_LINE_CHARS}]" else line

    /** Snapshot lengkap. Aman dipanggil dari coroutine mana pun; pekerjaan blocking berjalan di Dispatchers.IO. */
    suspend fun collect(context: Context): DebugSnapshot = coroutineScope {
        val appContext = context.applicationContext
        val packageName = appContext.packageName
        val appLog = async(Dispatchers.IO) {
            captureLocal(
                "Log aplikasi (uid sendiri)",
                listOf(LOGCAT_BIN, "-d", "-v", "threadtime", "-t", APP_TAIL_LINES.toString()),
                APP_TAIL_LINES, APP_MAX_CHARS, APP_TIMEOUT_MS
            )
        }
        val systemLog = async(Dispatchers.IO) { captureSystem(packageName) }
        val appOps = async(Dispatchers.IO) { captureAppOps(packageName) }
        val exits = withContext(Dispatchers.IO) { exitRecords(appContext) }
        val device = withContext(Dispatchers.IO) { deviceContext(appContext) }
        // Batch 1.0.25: jejak alarm (detak rantai receiver, status episode, buku kejadian); gagal baca = null, laporan tetap jadi.
        val alarm = withContext(Dispatchers.IO) { runCatching { AlertEdgeStore.readTrace(appContext) }.getOrNull() }
        DebugSnapshot(
            generatedAtMs = System.currentTimeMillis(),
            marker = markerLines(),
            device = device,
            exits = exits,
            app = appLog.await(),
            system = systemLog.await(),
            appOps = appOps.await(),
            alarm = alarm
        )
    }

    /**
     * Ekor logcat singkat SINKRON untuk handler crash (dipanggil di thread yang sedang crash). Batas waktu keras;
     * mengembalikan daftar kosong bila gagal. Dipanggil SEBELUM sistem menulis FATAL EXCEPTION, jadi isinya = konteks
     * sebelum crash.
     */
    fun crashTailBlocking(maxLines: Int = 150, timeoutMs: Long = 1_200L): List<String> = try {
        captureLocal(
            "crash-tail",
            listOf(LOGCAT_BIN, "-d", "-v", "threadtime", "-t", maxLines.toString()),
            maxLines, CRASH_TAIL_MAX_CHARS, timeoutMs
        ).lines
    } catch (e: Throwable) {
        emptyList()
    }

    private fun markerLines(): List<Pair<String, String>> = listOf(
        "PROJECT" to "VoltCare",
        "APPLICATION_ID" to BuildConfig.APPLICATION_ID,
        "VERSION" to BuildConfig.VERSION_NAME,
        "CI_RUN_NUMBER" to BuildConfig.CI_RUN_NUMBER,
        "BUILD_TYPE" to if (BuildConfig.DEBUG) "debug" else "release",
        "PID" to android.os.Process.myPid().toString()
    )

    // ---- Pengambilan log ----

    private fun captureLocal(label: String, args: List<String>, maxLines: Int, maxChars: Int, timeoutMs: Long): RawCapture {
        val startedAt = SystemClock.elapsedRealtime()
        val ring = LineRing(maxLines, maxChars)
        var exitCode: Int? = null
        var timedOut = false
        var error: String? = null
        var process: Process? = null
        try {
            val started = ProcessBuilder(args).redirectErrorStream(true).start()
            process = started
            val reader = Thread({ drain(started, ring) }, "vc-logcat-reader")
            reader.isDaemon = true
            reader.start()
            reader.join(timeoutMs)
            if (reader.isAlive) {
                timedOut = true
                started.destroyForcibly()
                reader.join(KILL_GRACE_MS)
            } else {
                exitCode = if (started.waitFor(EXIT_WAIT_MS, TimeUnit.MILLISECONDS)) started.exitValue() else null
            }
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            error = "dibatalkan"
        } catch (e: IOException) {
            error = "gagal menjalankan logcat: ${e.message}"
        } catch (e: SecurityException) {
            error = "ditolak sistem: ${e.message}"
        } finally {
            process?.destroyForcibly()
        }
        val lines = ring.lines()
        if (error == null && lines.isEmpty() && exitCode != null && exitCode != 0) error = "logcat exit=$exitCode tanpa keluaran"
        return RawCapture(
            label = label,
            command = args.joinToString(" "),
            lines = lines,
            linesSeen = ring.seenCount(),
            linesDropped = ring.droppedCount(),
            exitCode = exitCode,
            timedOut = timedOut,
            error = error,
            elapsedMs = SystemClock.elapsedRealtime() - startedAt
        )
    }

    private fun drain(process: Process, ring: LineRing) {
        try {
            process.inputStream.bufferedReader(Charsets.UTF_8).useLines { sequence ->
                sequence.forEach { ring.add(LogRedactor.redact(it)) }
            }
        } catch (ignored: IOException) {
            // Aliran ditutup saat proses di-destroy (batas waktu): normal, baris yang sudah terbaca tetap dipakai.
        }
    }

    /** Log sistem terfilter via Shizuku. null = Shizuku tidak aktif/izin belum diberikan (bukan galat). */
    private fun captureSystem(packageName: String): RawCapture? {
        if (!SAFE_PACKAGE.matches(packageName) || !ShizukuManager.hasPermission()) return null
        val script = "logcat -d -v threadtime -b main,system,crash,events -t $SYSTEM_SCAN_LINES 2>/dev/null | " +
            "grep -F -e '$packageName' | tail -n $SYSTEM_KEEP_LINES"
        return runShellCapture("Log sistem terfilter (Shizuku)", script)
    }

    /** App-ops terpilih via Shizuku (pembatasan latar/izin yang tak terlihat dari API publik). */
    private fun captureAppOps(packageName: String): RawCapture? {
        if (!SAFE_PACKAGE.matches(packageName) || !ShizukuManager.hasPermission()) return null
        val script = "appops get $packageName 2>/dev/null | grep -E '$APPOPS_FILTER' | head -n $APPOPS_KEEP_LINES"
        return runShellCapture("App-ops (Shizuku)", script)
    }

    private fun runShellCapture(label: String, script: String): RawCapture {
        val startedAt = SystemClock.elapsedRealtime()
        val result = ShizukuManager.execShellCommand(arrayOf("sh", "-c", script))
        val lines = result.stdout.lineSequence()
            .filter { it.isNotBlank() }
            .map { clipLine(LogRedactor.redact(it)) }
            .toList()
        val error = if (!result.isSuccess && lines.isEmpty()) {
            result.stderr.take(200).ifBlank { "exit=${result.exitCode}" }
        } else {
            null
        }
        return RawCapture(
            label = label,
            command = "sh -c \"$script\"",
            lines = lines,
            linesSeen = lines.size,
            linesDropped = 0,
            exitCode = result.exitCode,
            timedOut = false,
            error = error,
            elapsedMs = SystemClock.elapsedRealtime() - startedAt
        )
    }

    // ---- Riwayat proses ----

    private fun exitRecords(context: Context): List<ExitRecord> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
        return try {
            val am = context.getSystemService(ActivityManager::class.java) ?: return emptyList()
            am.getHistoricalProcessExitReasons(context.packageName, 0, EXIT_HISTORY_MAX).map { info ->
                ExitRecord(
                    timestampMs = info.timestamp,
                    pid = info.pid,
                    reason = info.reason,
                    description = info.description.orEmpty(),
                    importance = info.importance,
                    rssKb = info.rss
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // ---- Konteks perangkat ----

    private fun yesNo(value: Boolean): String = if (value) DeviceKey.YES else DeviceKey.NO

    private fun bucketName(bucket: Int): String = when (bucket) {
        5 -> "EXEMPTED (5)"
        10 -> "ACTIVE (10)"
        20 -> "WORKING_SET (20)"
        30 -> "FREQUENT (30)"
        40 -> "RARE (40)"
        45 -> "RESTRICTED (45)"
        50 -> "NEVER (50)"
        else -> "kode $bucket"
    }

    private fun batteryStatusName(status: Int): String = when (status) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "charging"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "discharging"
        BatteryManager.BATTERY_STATUS_FULL -> "full"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "not charging"
        else -> "unknown"
    }

    private fun formatUptime(ms: Long): String {
        val totalSeconds = ms / 1000
        return "${totalSeconds / 3600}j ${(totalSeconds % 3600) / 60}m ${totalSeconds % 60}d"
    }

    @Suppress("DEPRECATION")
    private fun installTimes(context: Context): String {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return "pertama ${LogcatAnalyzer.formatTime(info.firstInstallTime)}, update terakhir ${LogcatAnalyzer.formatTime(info.lastUpdateTime)}"
    }

    private fun deviceContext(context: Context): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        fun add(key: String, block: () -> String) {
            val value = try {
                block()
            } catch (e: Exception) {
                "n/a (${e.javaClass.simpleName})"
            }
            out.add(key to value)
        }

        add("Perangkat") { "${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})" }
        add("Android") { "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}), patch ${Build.VERSION.SECURITY_PATCH}" }
        add("ROM") { "${Build.DISPLAY} | ${Build.FINGERPRINT}" }
        add("ABI") { Build.SUPPORTED_ABIS.joinToString(",") }
        add("Aplikasi") {
            "v${BuildConfig.VERSION_NAME} code=${BuildConfig.VERSION_CODE} run=${BuildConfig.CI_RUN_NUMBER} debug=${BuildConfig.DEBUG}"
        }
        add("Terpasang") { installTimes(context) }
        add("Proses") {
            "pid=${android.os.Process.myPid()} uptime=" +
                formatUptime(SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime())
        }
        add("Memori sistem") {
            val am = context.getSystemService(ActivityManager::class.java) ?: return@add "n/a"
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            "tersedia ${info.availMem / MB} / total ${info.totalMem / MB} MB, lowMemory=${info.lowMemory}, ambang ${info.threshold / MB} MB"
        }
        add("Heap aplikasi") {
            val rt = Runtime.getRuntime()
            val am = context.getSystemService(ActivityManager::class.java)
            "terpakai ${(rt.totalMemory() - rt.freeMemory()) / MB} MB, maks ${rt.maxMemory() / MB} MB" +
                (if (am != null) ", kelas memori ${am.memoryClass}/${am.largeMemoryClass} MB" else "")
        }
        add("Baterai") {
            val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return@add "n/a"
            val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
            val volt = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
            val status = batteryStatusName(i.getIntExtra(BatteryManager.EXTRA_STATUS, -1))
            "${if (scale > 0) level * 100 / scale else level}%, $status, ${temp / 10}.${temp % 10} C, $volt mV"
        }
        val power = context.getSystemService(PowerManager::class.java)
        add("Mode daya") {
            if (power == null) "n/a" else "hemat=${power.isPowerSaveMode} doze=${power.isDeviceIdleMode} layar-menyala=${power.isInteractive}"
        }
        add(DeviceKey.BATTERY_OPT_IGNORED) {
            yesNo(power?.isIgnoringBatteryOptimizations(context.packageName) ?: false)
        }
        add(DeviceKey.BG_RESTRICTED) {
            yesNo(context.getSystemService(ActivityManager::class.java)?.isBackgroundRestricted ?: false)
        }
        add(DeviceKey.STANDBY_BUCKET) {
            val usm = context.getSystemService(UsageStatsManager::class.java) ?: return@add "n/a"
            bucketName(usm.appStandbyBucket)
        }
        val nm = context.getSystemService(NotificationManager::class.java)
        add(DeviceKey.NOTIFICATIONS) { yesNo(nm?.areNotificationsEnabled() ?: false) }
        add(DeviceKey.MONITOR_NOTIFICATION) {
            yesNo(nm?.activeNotifications?.any { it.notification.channelId == VoltCareApplication.CHANNEL_MONITOR } ?: false)
        }
        add("Channel monitor") { channelInfo(nm, VoltCareApplication.CHANNEL_MONITOR) }
        add("Channel alarm") { channelInfo(nm, VoltCareApplication.CHANNEL_ALERT_ALARM) }
        add("Channel notifikasi") { channelInfo(nm, VoltCareApplication.CHANNEL_ALERT_NOTIFY) }
        add(DeviceKey.EXACT_ALARM) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                yesNo(context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() ?: false)
            } else {
                "n/a (SDK < 31)"
            }
        }
        add(DeviceKey.FULL_SCREEN) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                yesNo(nm?.canUseFullScreenIntent() ?: false)
            } else {
                "n/a (SDK < 34)"
            }
        }
        add("DND access") { yesNo(nm?.isNotificationPolicyAccessGranted ?: false) }
        add(DeviceKey.USAGE_ACCESS) { yesNo(UsageStatsHelper.hasUsageAccessPermission(context)) }
        add("Install app tak dikenal") { yesNo(context.packageManager.canRequestPackageInstalls()) }
        add("Shizuku") {
            when (ShizukuManager.currentState()) {
                ShizukuManager.State.Ready -> "siap (izin diberikan)"
                ShizukuManager.State.PermissionDenied -> "aktif, izin belum diberikan"
                ShizukuManager.State.NotRunning -> "tidak berjalan"
                ShizukuManager.State.NotInstalled -> "tidak terpasang"
            }
        }
        add("Tampilan") {
            val c = context.resources.configuration
            val night = (c.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            "fontScale=${c.fontScale} dpi=${c.densityDpi} ${c.screenWidthDp}x${c.screenHeightDp}dp gelap=$night"
        }
        // Batch 1.0.35: pengaman performa (lihat PerfGuard.kt) - bukti jank cold start & refresh rate di tiap laporan.
        add("Refresh rate") { HighRefreshRate.summary(context) }
        add("Frame UI") { FrameJankMonitor.summary() }
        add("AOT warm-up") { AotWarmup.summary(context) }
        add("Lokal & zona waktu") { "${Locale.getDefault()} ${TimeZone.getDefault().id}" }
        return out
    }

    private fun channelInfo(nm: NotificationManager?, channelId: String): String {
        val channel = nm?.getNotificationChannel(channelId) ?: return "tidak ada"
        return "importance=${channel.importance} bypassDnd=${channel.canBypassDnd()}"
    }
}

/** Hasil akhir satu laporan: ringkasan untuk UI + lokasi berkas. */
data class DebugReportResult(
    val fileName: String?,
    val uri: Uri?,
    val verdict: Severity?,
    val findings: List<Finding>,
    val errorLines: Int,
    val warnLines: Int,
    val processCount: Int,
    val systemLogAvailable: Boolean,
    val summaryText: String,
    val saveError: String?
)

/** Orkestrator: kumpulkan -> analisis -> rakit teks -> simpan ke `Documents/VoltCare/logs/debug_*.txt` (retensi 20). */
object DebugReporter {

    private const val PREFIX = "debug"
    private const val MAX_KEEP = 20

    suspend fun generateAndSave(context: Context): DebugReportResult {
        val appContext = context.applicationContext
        val snapshot = LogcatCollector.collect(appContext)
        val analysis = withContext(Dispatchers.Default) {
            LogcatAnalyzer.analyze(
                appLines = snapshot.app.lines,
                systemLines = snapshot.system?.lines.orEmpty(),
                exits = snapshot.exits,
                appOpsLines = snapshot.appOps?.lines.orEmpty(),
                device = snapshot.device,
                nowMs = snapshot.generatedAtMs,
                alarm = snapshot.alarm
            )
        }
        val text = withContext(Dispatchers.Default) { DebugReportFormatter.format(snapshot, analysis) }
        val outcome = withContext(Dispatchers.IO) {
            runCatching { CrashLogger.saveReport(appContext, PREFIX, text, MAX_KEEP) }
        }
        val saved = outcome.getOrNull()
        // Batch 1.0.28: salin ke lokal; `snapshot.system != null && snapshot.system.error` memanggil getter @Nullable dua kali (SpotBugs
        // NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE di run 26-27). Perilaku sama: `system` adalah `val` data class yang tak berubah.
        val systemCapture = snapshot.system
        return DebugReportResult(
            fileName = saved?.fileName,
            uri = saved?.uri,
            verdict = analysis.verdict,
            findings = analysis.findings,
            errorLines = analysis.stats.perLevel[LogLevel.ERROR] ?: 0,
            warnLines = analysis.stats.perLevel[LogLevel.WARN] ?: 0,
            processCount = analysis.stats.pids.size,
            systemLogAvailable = systemCapture != null && systemCapture.error == null,
            summaryText = DebugReportFormatter.summary(snapshot, analysis, saved?.fileName),
            saveError = outcome.exceptionOrNull()?.let { it.message ?: it.javaClass.simpleName }
        )
    }
}

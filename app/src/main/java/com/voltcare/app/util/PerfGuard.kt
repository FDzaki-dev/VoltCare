package com.voltcare.app.util

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Display
import android.view.FrameMetrics
import android.view.View
import android.view.Window
import androidx.core.content.edit
import com.voltcare.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/*
 * Batch 1.0.35 - pengaman performa berlapis (jank saat cold start + refresh rate tinggi).
 *
 * Bukti (snapshot debug 11 Des 2026): `Choreographer: Skipped 30-43 frames` HANYA pada cold start tepat setelah install
 * (kode app belum di-AOT: `actualCompilerFilter=verify`), ditambah kerja Main-thread sebelum frame pertama; dan voting
 * layar Transsion untuk MainActivity berganti 120 Hz <-> 60 Hz karena app tak pernah meminta mode layar.
 * Lapisan: (1) baseline profile + ProfileInstaller, (2) kerja non-UI ditunda sampai setelah frame pertama (MainActivity),
 * (3) Dashboard dikomposisi bertahap, (4) [HighRefreshRate], (5) [AotWarmup], (6) [FrameJankMonitor] + ringkasan di
 * laporan debug, (7) PerfGuardTest. Berkas ini tidak bergantung pada ui/service/receiver (aturan ArchUnit).
 */

/** Satu mode layar (`Display.Mode`) dalam bentuk murni agar logika pemilihan bisa diuji di JVM. */
internal data class ModeSpec(val modeId: Int, val width: Int, val height: Int, val refreshRate: Float)

/** Logika murni pemilihan mode layar refresh rate tertinggi. */
internal object RefreshRatePolicy {
    private const val TOLERANCE_HZ = 1f

    /**
     * Mode dengan refresh rate tertinggi pada resolusi fisik yang SAMA dengan mode aktif (tidak pernah mengganti
     * resolusi). Seri -> modeId terkecil (deterministik). Null bila tak ada kandidat.
     */
    fun pickBest(current: ModeSpec, supported: List<ModeSpec>): ModeSpec? =
        supported
            .filter { it.width == current.width && it.height == current.height && it.refreshRate > 0f }
            .maxWithOrNull(compareBy<ModeSpec> { it.refreshRate }.thenByDescending { it.modeId })

    /** True bila layar yang berjalan lebih dari [TOLERANCE_HZ] di bawah target (toleransi 120.00001 vs 120). */
    fun isBelowTarget(actualHz: Float, targetHz: Float): Boolean = targetHz - actualHz > TOLERANCE_HZ
}

/** Matematika murni ambang frame janky. */
internal object FrameJankMath {
    private const val NANOS_PER_SECOND = 1_000_000_000.0
    private const val VSYNCS_PER_BUDGET = 2
    private const val MIN_HZ = 60f

    /** Anggaran frame = 2 interval vsync (120 Hz -> ~16,7 ms; 60 Hz atau kurang -> ~33,3 ms). */
    fun budgetNs(hz: Float): Long = (VSYNCS_PER_BUDGET * NANOS_PER_SECOND / maxOf(MIN_HZ, hz)).toLong()

    fun isJank(totalNs: Long, hz: Float): Boolean = totalNs > budgetNs(hz)

    private const val MIN_EXPECTED_NS = 4_000_000L
    private const val MAX_EXPECTED_NS = 40_000_000L
    private const val HIGH_MAX_NS = 9_500_000L
    private const val MID_MAX_NS = 13_000_000L
    private const val LOW_MAX_NS = 20_000_000L
    private const val STALL_MAX_NS = 100_000_000L

    /**
     * Durasi frame yang DIHARAPKAN platform (`FrameMetrics.DEADLINE`, API 31+) pada refresh rate frame itu sendiri. Nilai bisa
     * berupa durasi atau timestamp (dokumentasi ambigu), jadi keduanya diterima bila hasilnya wajar (4-40 ms); selain itu null.
     */
    fun expectedFrameNs(deadline: Long, intendedVsync: Long): Long? = when {
        deadline in MIN_EXPECTED_NS..MAX_EXPECTED_NS -> deadline
        deadline - intendedVsync in MIN_EXPECTED_NS..MAX_EXPECTED_NS -> deadline - intendedVsync
        else -> null
    }

    /** Anggaran = 2 x durasi harapan platform bila ada; bila tidak, turunan dari [hz] terakhir yang diketahui. */
    fun budgetFor(expectedNs: Long?, hz: Float): Long =
        if (expectedNs != null) VSYNCS_PER_BUDGET * expectedNs else budgetNs(hz)

    /**
     * Kelas kadens dari selisih intended-vsync dua frame BERURUTAN (bukti refresh rate nyata saat merender, bukan permintaan):
     * 0 = >=105 Hz, 1 = 77-105 Hz, 2 = 50-77 Hz, 3 = TERSENDAT (jeda 20-100 ms = beberapa vsync terlewat saat merender),
     * -1 = bukan kadens (frame pertama, atau jeda > 100 ms = layar diam/stall berat).
     */
    fun cadenceBucket(deltaNs: Long): Int = when {
        deltaNs <= 0L -> -1
        deltaNs <= HIGH_MAX_NS -> 0
        deltaNs <= MID_MAX_NS -> 1
        deltaNs <= LOW_MAX_NS -> 2
        deltaNs <= STALL_MAX_NS -> 3
        else -> -1
    }
}

/**
 * Bukti per-peluncuran (murni, bisa diuji): ukuran segmen KODE hasil kompilasi AOT milik app yang terpeta di proses
 * (`/proc/self/maps`, baris `r-xp` pada `<paket>...base.odex`; filter `verify` = tanpa kode = 0 KB) dan riwayat peluncuran
 * terakhir (frame pertama + ukuran kode AOT) agar efek AOT pada cold start KEDUA terbukti, bukan diasumsikan.
 */
internal object LaunchEvidence {
    private const val BYTES_PER_KB = 1024L
    private const val HEX_RADIX = 16
    private const val SEPARATOR = " | "

    fun appOdexTextKb(mapsLines: Sequence<String>, packageName: String): Long =
        mapsLines
            .filter { it.contains(" r-xp ") && it.contains(packageName) && it.contains(".odex") }
            .sumOf { rangeBytes(it) } / BYTES_PER_KB

    private fun rangeBytes(mapsLine: String): Long {
        val range = mapsLine.substringBefore(' ')
        val start = range.substringBefore('-').toLongOrNull(HEX_RADIX) ?: return 0L
        val end = range.substringAfter('-').toLongOrNull(HEX_RADIX) ?: return 0L
        return if (end > start) end - start else 0L
    }

    fun formatEntry(time: String, build: String, firstFrameMs: Long, odexTextKb: Long): String =
        "$time b$build awal=${firstFrameMs}ms kode-aot=${odexTextKb}KB"

    fun appendHistory(existing: String?, entry: String, max: Int): String =
        ((existing?.split(SEPARATOR)?.filter { it.isNotBlank() } ?: emptyList()) + entry)
            .takeLast(max)
            .joinToString(SEPARATOR)
}

private const val PERF_TAG = "VoltCarePerf"

private fun formatHz(hz: Float): String = String.format(Locale.US, "%.0f", hz)

/**
 * Unlock refresh rate tertinggi layar (laporan user + bukti voting Transsion 120 <-> 60 Hz). Berlapis:
 * (1) `preferredDisplayModeId` + `preferredRefreshRate` pada window (mode tertinggi di resolusi yang sama),
 * (2) verifikasi 1,5 dtk kemudian terhadap `Display.refreshRate`,
 * (3) bila masih di bawah target dan API >= 35: kategori frame-rate HIGH lewat reflection (compileSdk 34).
 * Sistem tetap memegang kata akhir (pengaturan pengguna, hemat daya, whitelist OEM) - hasilnya dicatat di
 * [summary] untuk laporan debug. Tidak pernah melempar ke pemanggil.
 */
object HighRefreshRate {
    private const val VERIFY_DELAY_MS = 1_500L
    private const val MIN_MODES = 2
    private const val API_FRAME_RATE_CATEGORY = 35

    @Volatile
    var actualHz: Float = 0f
        private set

    @Volatile
    private var requested: String = "belum"

    @Volatile
    private var note: String = "belum dijalankan"

    @Volatile
    private var targetHz: Float = 0f

    @Volatile
    private var escalated: Boolean = false

    /**
     * Panggil SEDINI mungkin (`onCreate`, sebelum `setContent`): mode ikut permintaan awal window sehingga tidak ada relayout
     * tambahan di tengah frame pertama (bukti log 11 Des 17:48: voting 60 -> 120 Hz tepat saat frame pertama 190 ms). Idempoten.
     */
    fun request(activity: Activity) {
        try {
            resolveAndRequest(activity)
        } catch (e: Throwable) {
            note = "gagal: ${e.javaClass.simpleName}"
            CrashLogger.logCaught(activity.applicationContext, "HighRefreshRate.request", e)
        }
    }

    /** Panggil dari `Activity.onResume()` (idempoten): memastikan permintaan, lalu verifikasi terjadwal. Main thread. */
    fun apply(activity: Activity) {
        try {
            if (resolveAndRequest(activity)) {
                if (escalated) requestFrameRateCategory(activity)
                note = "menunggu verifikasi"
                activity.window.decorView.postDelayed({ verify(activity) }, VERIFY_DELAY_MS)
            }
        } catch (e: Throwable) {
            note = "gagal: ${e.javaClass.simpleName}"
            CrashLogger.logCaught(activity.applicationContext, "HighRefreshRate.apply", e)
        }
    }

    /** True bila mode target ditemukan dan permintaan terpasang pada window. */
    private fun resolveAndRequest(activity: Activity): Boolean {
        val display = displayOf(activity)
        if (display == null) {
            note = "display tidak tersedia"
            return false
        }
        actualHz = display.refreshRate
        val modes = display.supportedModes.map { it.toSpec() }
        if (modes.size < MIN_MODES) {
            note = "perangkat hanya punya ${modes.size} mode layar"
            return false
        }
        val best = RefreshRatePolicy.pickBest(display.mode.toSpec(), modes)
        if (best == null) {
            note = "tak ada mode dengan resolusi sama"
            return false
        }
        targetHz = best.refreshRate
        requestMode(activity.window, best)
        return true
    }

    private fun requestMode(window: Window, best: ModeSpec) {
        val params = window.attributes
        if (params.preferredDisplayModeId != best.modeId) {
            params.preferredDisplayModeId = best.modeId
            params.preferredRefreshRate = best.refreshRate
            window.attributes = params
        }
        requested = "mode ${best.modeId} @${formatHz(best.refreshRate)}Hz"
    }

    private fun verify(activity: Activity) {
        try {
            val display = displayOf(activity) ?: return
            val hz = display.refreshRate
            actualHz = hz
            val target = targetHz
            if (target <= 0f || !RefreshRatePolicy.isBelowTarget(hz, target)) {
                note = "sesuai (${formatHz(hz)}Hz)"
                return
            }
            val belowText = "layar ${formatHz(hz)}Hz < target ${formatHz(target)}Hz"
            note = if (!escalated && Build.VERSION.SDK_INT >= API_FRAME_RATE_CATEGORY) {
                escalated = true
                val ok = requestFrameRateCategory(activity)
                "$belowText; eskalasi kategori frame-rate ${if (ok) "diminta" else "gagal"}"
            } else {
                "$belowText; ditahan sistem (pengaturan pengguna/hemat daya/OEM)"
            }
        } catch (e: Throwable) {
            note = "verifikasi gagal: ${e.javaClass.simpleName}"
            CrashLogger.logCaught(activity.applicationContext, "HighRefreshRate.verify", e)
        }
    }

    /** API 35+: `View.setRequestedFrameRate(REQUESTED_FRAME_RATE_CATEGORY_HIGH)` via reflection (compileSdk 34). */
    private fun requestFrameRateCategory(activity: Activity): Boolean = try {
        val high = View::class.java.getField("REQUESTED_FRAME_RATE_CATEGORY_HIGH").getFloat(null)
        val method = View::class.java.getMethod("setRequestedFrameRate", Float::class.javaPrimitiveType)
        method.invoke(activity.window.decorView, high)
        true
    } catch (e: Exception) {
        Log.w(PERF_TAG, "Eskalasi kategori frame-rate tidak tersedia: ${e.javaClass.simpleName}")
        false
    }

    private fun displayOf(activity: Activity): Display? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display
        } else {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay
        }

    private fun Display.Mode.toSpec() = ModeSpec(modeId, physicalWidth, physicalHeight, refreshRate)

    /** Ringkasan untuk laporan debug. Aman dipanggil dari thread mana pun. */
    fun summary(context: Context): String {
        val display = context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
        val now = display?.let { formatHz(it.refreshRate) } ?: "n/a"
        val modes = display?.supportedModes?.joinToString(",") { "${it.modeId}:${formatHz(it.refreshRate)}" } ?: "n/a"
        return "aktif=${now}Hz diminta=$requested catatan=$note mode=[$modes] eskalasi=$escalated"
    }
}

/**
 * Monitor frame Main thread (FrameMetrics, thread latar prioritas rendah): hitung frame janky/beku, frame pertama, dan fase
 * dominan (input/animasi/layout/draw/sync/command/swap/tak-dikenal). Frame >= 100 ms dicatat ke logcat tag `VoltCarePerf`
 * (maks 25 per proses) sehingga ikut masuk laporan debug. Tidak pernah melempar ke pemanggil.
 */
object FrameJankMonitor {
    private const val THREAD_NAME = "vc-frame-metrics"
    private const val LOG_THRESHOLD_NS = 100_000_000L
    private const val FROZEN_NS = 700_000_000L
    private const val MAX_LOGS = 25
    private const val DEFAULT_HZ = 60f
    private const val NS_PER_MS = 1_000_000L
    private const val PERCENT = 100.0
    private const val CADENCE_BUCKETS = 4
    private const val TOP_PHASES = 3
    private const val PREFS = "voltcare_prefs"
    private const val KEY_LAUNCH_HISTORY = "perf_launch_hist"
    private const val MAX_LAUNCH_HISTORY = 5

    private val phaseIds = intArrayOf(
        FrameMetrics.INPUT_HANDLING_DURATION,
        FrameMetrics.ANIMATION_DURATION,
        FrameMetrics.LAYOUT_MEASURE_DURATION,
        FrameMetrics.DRAW_DURATION,
        FrameMetrics.SYNC_DURATION,
        FrameMetrics.COMMAND_ISSUE_DURATION,
        FrameMetrics.SWAP_BUFFERS_DURATION,
        FrameMetrics.UNKNOWN_DELAY_DURATION
    )
    private val phaseNames = arrayOf("input", "animasi", "layout", "draw", "sync", "command", "swap", "tak-dikenal")

    private val lock = Any()
    private var thread: HandlerThread? = null
    private var frames = 0L
    private var jankyFrames = 0L
    private var frozenFrames = 0L
    private var droppedFrames = 0L
    private var worstNs = 0L
    private var firstFrameNs = -1L
    private var loggedCount = 0
    private var lastIntendedVsync = 0L

    @Volatile
    private var appContext: Context? = null
    private val phaseCounts = LongArray(phaseIds.size)
    private val cadenceCounts = LongArray(CADENCE_BUCKETS)

    private val listener = Window.OnFrameMetricsAvailableListener { _, metrics, dropped ->
        try {
            record(metrics, dropped)
        } catch (e: Throwable) {
            Log.w(PERF_TAG, "Gagal mencatat frame: ${e.javaClass.simpleName}")
        }
    }

    /** Pasang pada window Activity (mis. setelah `setContent`). Pasangkan dengan [detach] di `onDestroy()`. */
    fun attach(window: Window) {
        try {
            val handler = synchronized(lock) {
                val current = thread ?: HandlerThread(THREAD_NAME, android.os.Process.THREAD_PRIORITY_BACKGROUND)
                    .also { it.start() }
                thread = current
                Handler(current.looper)
            }
            appContext = window.context.applicationContext
            window.addOnFrameMetricsAvailableListener(listener, handler)
        } catch (e: Throwable) {
            Log.w(PERF_TAG, "Gagal memasang monitor frame: ${e.javaClass.simpleName}")
        }
    }

    fun detach(window: Window) {
        try {
            window.removeOnFrameMetricsAvailableListener(listener)
        } catch (e: Throwable) {
            Log.w(PERF_TAG, "Gagal melepas monitor frame: ${e.javaClass.simpleName}")
        }
    }

    private fun record(metrics: FrameMetrics, dropped: Int) {
        val intended = metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP)
        // Batch 1.0.36: frame yang SAMA bisa dilaporkan berulang (log 11 Des 17:48: tiga laporan identik 190 ms pada frame pertama,
        // 3357 "frame" dalam 18 dtk > 120 fps) -> buang laporan dengan intended-vsync sama; selisih ke frame sebelumnya = kadens.
        val delta = synchronized(lock) {
            val previous = lastIntendedVsync
            if (intended != 0L && intended == previous) return
            lastIntendedVsync = intended
            if (previous == 0L || intended == 0L) 0L else intended - previous
        }
        val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
        val isFirst = metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L
        val hz = HighRefreshRate.actualHz.takeIf { it > 0f } ?: DEFAULT_HZ
        // Anggaran per frame dari deadline platform (refresh rate frame itu sendiri; layar bisa berpindah 120 <-> 60 Hz kapan saja).
        val expected = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            FrameJankMath.expectedFrameNs(metrics.getMetric(FrameMetrics.DEADLINE), intended)
        } else {
            null
        }
        val budget = FrameJankMath.budgetFor(expected, hz)
        val janky = total > budget
        val bucket = FrameJankMath.cadenceBucket(delta)
        var worstPhase = -1
        var worstPhaseNs = 0L
        if (janky) {
            for (i in phaseIds.indices) {
                val duration = metrics.getMetric(phaseIds[i])
                if (duration > worstPhaseNs) {
                    worstPhaseNs = duration
                    worstPhase = i
                }
            }
        }
        var firstOfProcess = false
        val shouldLog = synchronized(lock) {
            frames++
            droppedFrames += dropped
            if (isFirst && firstFrameNs < 0L) {
                firstFrameNs = total
                firstOfProcess = true
            }
            if (total > worstNs) worstNs = total
            if (total >= FROZEN_NS) frozenFrames++
            if (bucket >= 0) cadenceCounts[bucket]++
            if (janky) {
                jankyFrames++
                if (worstPhase >= 0) phaseCounts[worstPhase]++
            }
            val log = total >= LOG_THRESHOLD_NS && loggedCount < MAX_LOGS
            if (log) loggedCount++
            log
        }
        if (firstOfProcess) recordLaunch(total / NS_PER_MS)
        if (shouldLog) {
            val phase = if (worstPhase >= 0) "${phaseNames[worstPhase]}(${worstPhaseNs / NS_PER_MS}ms)" else "n/a"
            Log.w(PERF_TAG, "frame lambat ${total / NS_PER_MS}ms fase=$phase anggaran=${budget / NS_PER_MS}ms pertama=$isFirst drop=$dropped")
        }
    }

    /** Sekali per proses (frame pertama, thread latar): catat frame pertama + ukuran kode AOT yang terpeta ke riwayat peluncuran. */
    private fun recordLaunch(firstFrameMs: Long) {
        val context = appContext ?: return
        try {
            val kb = File("/proc/self/maps").useLines { LaunchEvidence.appOdexTextKb(it, context.packageName) }
            val entry = LaunchEvidence.formatEntry(
                LogcatAnalyzer.formatTime(System.currentTimeMillis()), BuildConfig.CI_RUN_NUMBER, firstFrameMs, kb
            )
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val history = LaunchEvidence.appendHistory(prefs.getString(KEY_LAUNCH_HISTORY, null), entry, MAX_LAUNCH_HISTORY)
            prefs.edit { putString(KEY_LAUNCH_HISTORY, history) }
        } catch (e: Exception) {
            Log.w(PERF_TAG, "Gagal mencatat riwayat peluncuran: ${e.javaClass.simpleName}")
        }
    }

    /** Ringkasan untuk laporan debug. */
    fun summary(): String = synchronized(lock) {
        if (frames == 0L) {
            "belum ada frame terukur"
        } else {
            val percent = String.format(Locale.US, "%.1f", jankyFrames * PERCENT / frames)
            val first = if (firstFrameNs >= 0L) "${firstFrameNs / NS_PER_MS}ms" else "n/a"
            val dominant = phaseCounts.indices
                .filter { phaseCounts[it] > 0L }
                .sortedByDescending { phaseCounts[it] }
                .take(TOP_PHASES)
                .joinToString(",") { "${phaseNames[it]}(${phaseCounts[it]}x)" }
                .ifEmpty { "n/a" }
            val history = appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                ?.getString(KEY_LAUNCH_HISTORY, null) ?: "n/a"
            "frame=$frames janky(>2x deadline, latensi)=$jankyFrames ($percent%) beku=$frozenFrames drop=$droppedFrames " +
                "terburuk=${worstNs / NS_PER_MS}ms frame-pertama=$first fase-dominan=$dominant " +
                "kadens(>=105Hz/77-105Hz/50-77Hz/tersendat20-100ms)=" +
                "${cadenceCounts[0]}/${cadenceCounts[1]}/${cadenceCounts[2]}/${cadenceCounts[3]} peluncuran=[$history]"
        }
    }
}

/**
 * Warm-up AOT sekali per build lewat Shizuku: `cmd package compile -f -m speed <paket>`. Bukti: setiap install ulang
 * (Shizuku/updater/CI) menghasilkan `actualCompilerFilter=verify` sehingga cold start berikutnya memakai interpreter/JIT dan
 * melewatkan puluhan frame. Berjalan di `Dispatchers.IO`, 20 dtk setelah dipanggil, hanya bila izin Shizuku siap; bila belum,
 * dicoba lagi pada peluncuran berikutnya. Stempel build disimpan HANYA saat sukses. Tidak pernah melempar ke pemanggil.
 */
object AotWarmup {
    private const val PREFS = "voltcare_prefs"
    private const val KEY_STAMP = "aot_warm_stamp"
    private const val KEY_NOTE = "aot_warm_note"
    private const val START_DELAY_MS = 20_000L
    private const val MAX_OUTPUT_CHARS = 120

    private val started = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun currentStamp(): String = "${BuildConfig.VERSION_NAME}-${BuildConfig.CI_RUN_NUMBER}"

    fun launchIfNeeded(context: Context) {
        val appContext = context.applicationContext
        // Maks. SATU percobaan per proses (gagal berulang tak boleh memicu kompilasi berat berulang).
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            try {
                val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val stamp = currentStamp()
                if (prefs.getString(KEY_STAMP, null) != stamp) {
                    delay(START_DELAY_MS)
                    compileOnce(appContext, prefs, stamp)
                }
            } catch (e: Exception) {
                // Scope privat tanpa pembatalan: tidak ada CancellationException yang bisa tertelan di sini.
                CrashLogger.logCaught(appContext, "AotWarmup", e)
            }
        }
    }

    private fun compileOnce(context: Context, prefs: SharedPreferences, stamp: String) {
        if (!ShizukuManager.hasPermission()) {
            saveNote(prefs, "dilewati: Shizuku belum siap (dicoba lagi saat app dibuka berikutnya)")
            return
        }
        val result = ShizukuManager.execShellCommand(
            arrayOf("cmd", "package", "compile", "-f", "-m", "speed", context.packageName)
        )
        val failed = !result.isSuccess || result.stdout.contains("Failure", ignoreCase = true)
        val detail = (result.stdout.ifBlank { result.stderr }).trim().take(MAX_OUTPUT_CHARS)
        if (failed) {
            saveNote(prefs, "gagal exit=${result.exitCode} $detail")
        } else {
            prefs.edit { putString(KEY_STAMP, stamp) }
            saveNote(prefs, "sukses exit=${result.exitCode} $detail")
        }
    }

    private fun saveNote(prefs: SharedPreferences, text: String) {
        prefs.edit { putString(KEY_NOTE, "${LogcatAnalyzer.formatTime(System.currentTimeMillis())} $text") }
    }

    /** Ringkasan untuk laporan debug. */
    fun summary(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val done = prefs.getString(KEY_STAMP, null) == currentStamp()
        return "build ${currentStamp()} sudah di-compile=$done catatan=${prefs.getString(KEY_NOTE, null) ?: "belum pernah dijalankan"}"
    }
}

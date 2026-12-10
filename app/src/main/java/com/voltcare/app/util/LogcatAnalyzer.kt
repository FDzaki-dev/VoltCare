package com.voltcare.app.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Analisis snapshot logcat (Batch 1.0.24). MURNI Kotlin/JVM (tanpa API Android) supaya bisa diuji unit dan tidak
 * menyentuh lapisan UI/service. Alur: [LogcatCollector] mengambil teks mentah -> [LogcatAnalyzer.analyze] mengurai
 * format `threadtime`, mengekstrak blok crash, mencocokkan pola penyebab yang dikenal (dengan saran tindakan) ->
 * [DebugReportFormatter] merakit berkas laporan: kesimpulan dan temuan di ATAS, bukti mentah di bawah.
 *
 * Prinsip: temuan hanya dibuat dari BARIS NYATA di log/riwayat proses (selalu menyertakan bukti); "BERSIH" berarti
 * tidak ada pola yang dikenal pada jendela log yang tertangkap, BUKAN jaminan tak ada masalah.
 */

/** Prioritas logcat, urut naik (VERBOSE terendah). */
enum class LogLevel(val symbol: Char) {
    VERBOSE('V'),
    DEBUG('D'),
    INFO('I'),
    WARN('W'),
    ERROR('E'),
    FATAL('F'),
    SILENT('S');

    companion object {
        fun fromSymbol(symbol: Char): LogLevel? = values().firstOrNull { it.symbol == symbol }
    }
}

/** Tingkat keparahan temuan, urut naik. */
enum class Severity(val label: String) {
    INFO("INFO"),
    WARNING("PERHATIAN"),
    CRITICAL("KRITIS")
}

/** Satu baris logcat format `threadtime` yang berhasil diurai. [timestamp] = `MM-dd HH:mm:ss.SSS` (tanpa tahun). */
data class LogEntry(
    val timestamp: String,
    val pid: Int,
    val tid: Int,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val raw: String
)

/** Temuan analisis: [evidence] = baris bukti nyata (maks 3), [advice] = langkah tindakan. */
data class Finding(
    val code: String,
    val severity: Severity,
    val title: String,
    val count: Int,
    val firstSeen: String?,
    val lastSeen: String?,
    val evidence: List<String>,
    val advice: String
)

/** Satu catatan `ApplicationExitInfo` (Android 11+): kenapa proses VoltCare berhenti. Nilai mentah, dipetakan ke nama di formatter. */
data class ExitRecord(
    val timestampMs: Long,
    val pid: Int,
    val reason: Int,
    val description: String,
    val importance: Int,
    val rssKb: Long
)

/** Hasil satu perintah pengambilan log (mentah, sudah disensor dan dipangkas). */
data class RawCapture(
    val label: String,
    val command: String,
    val lines: List<String>,
    val linesSeen: Int,
    val linesDropped: Int,
    val exitCode: Int?,
    val timedOut: Boolean,
    val error: String?,
    val elapsedMs: Long
)

/** Seluruh bahan laporan: penanda proyek, konteks perangkat/izin, riwayat proses, log aplikasi, log sistem (Shizuku, opsional). */
data class DebugSnapshot(
    val generatedAtMs: Long,
    val marker: List<Pair<String, String>>,
    val device: List<Pair<String, String>>,
    val exits: List<ExitRecord>,
    val app: RawCapture,
    val system: RawCapture?,
    val appOps: RawCapture?,
    /** Batch 1.0.25: jejak alarm persisten (null = tidak terbaca / versi lama). */
    val alarm: AlarmTrace? = null
)

/** Blok `FATAL EXCEPTION` dari AndroidRuntime: [lines] = pesan tiap baris (tanpa header logcat). */
data class CrashBlock(val timestamp: String, val pid: Int, val lines: List<String>)

data class LogStats(
    val totalLines: Int,
    val parsedLines: Int,
    val perLevel: Map<LogLevel, Int>,
    val firstTimestamp: String?,
    val lastTimestamp: String?,
    val pids: List<Int>,
    val topWarnErrorTags: List<Pair<String, Int>>
)

data class AnalysisResult(
    /** Keparahan tertinggi (>= PERHATIAN); null = tidak ada pola dikenal. */
    val verdict: Severity?,
    val findings: List<Finding>,
    val stats: LogStats,
    val crashBlocks: List<CrashBlock>,
    val warnAndAbove: List<String>
)

/**
 * Kunci baris KONTEKS PERANGKAT yang dibaca analyzer (ditulis [LogcatCollector]). Konvensi nilai: boolean = "ya"/"tidak";
 * standby bucket = "NAMA (kode)". Mengubah kunci di satu sisi WAJIB diikuti sisi lain.
 */
object DeviceKey {
    const val STANDBY_BUCKET = "Standby bucket"
    const val BATTERY_OPT_IGNORED = "Battery optimization diabaikan"
    const val BG_RESTRICTED = "Background restricted"
    const val NOTIFICATIONS = "Notifikasi diizinkan"
    const val EXACT_ALARM = "Exact alarm diizinkan"
    const val FULL_SCREEN = "Full-screen intent diizinkan"
    const val MONITOR_NOTIFICATION = "Notifikasi monitor aktif"
    const val USAGE_ACCESS = "Akses Penggunaan"
    const val YES = "ya"
    const val NO = "tidak"
}

object LogcatAnalyzer {

    private const val MAX_EVIDENCE_CHARS = 260
    private const val MAX_WARN_LINES = 250
    private const val MAX_CRASH_BLOCKS = 3
    private const val MAX_CRASH_LINES = 80
    private const val JANK_FRAMES_THRESHOLD = 30L
    private const val DAVEY_MS_THRESHOLD = 700L
    private const val FREQUENT_EXIT_COUNT = 3
    private const val DAY_MS = 24 * 3_600_000L

    /** Alasan berhenti yang BUKAN tindakan pengguna: SIGNALED, LOW_MEMORY, EXCESSIVE_RESOURCE_USAGE, OTHER, FREEZER. */
    private val UNEXPECTED_EXIT_REASONS = setOf(2, 3, 9, 13, 14)

    private val THREADTIME = Regex(
        """^(\d{2}-\d{2} \d{2}:\d{2}:\d{2}\.\d{3})\s+(\d+)\s+(\d+)\s+([VDIWEFS])\s+(.*?)\s*:\s?(.*)$"""
    )
    private val SKIPPED_FRAMES = Regex("""Skipped (\d+) frames""")
    private val DAVEY = Regex("""Davey! duration=(\d+)ms""")
    private val FRAME = Regex("""^\s*at\s+([\w$.<>]+)\(""")
    private val EXCEPTION_HEAD = Regex("""^[\w.$]+(Exception|Error|Throwable)\b.*""")
    private val APPOPS_BAD = Regex(
        """(RUN_IN_BACKGROUND|RUN_ANY_IN_BACKGROUND|START_FOREGROUND|SCHEDULE_EXACT_ALARM|POST_NOTIFICATION|USE_FULL_SCREEN_INTENT|WAKE_LOCK)\s*:\s*(ignore|deny|errored)"""
    )

    /** Tag log yang ditulis komponen VoltCare sendiri (Log.w/Log.e di util + receiver). */
    private val APP_TAGS = setOf(
        "SilentInstaller", "UpdateManager", "BootReceiver", "CrashLogger",
        "BatteryMonitorService", "AlarmCheckReceiver", "AlarmPlayer", "HibernateWorker"
    )

    private class LogRule(
        val code: String,
        val severity: Severity,
        val title: String,
        val advice: String,
        val minLevel: LogLevel,
        /** Non-null = aturan bermetrik: bukti = baris dengan metrik TERBESAR, judul memuat nilai itu + satuan ini. */
        val metricUnit: String?,
        /** null = tak cocok; selain itu = metrik (0 untuk aturan tak bermetrik). */
        val probe: (LogEntry) -> Long?
    )

    private fun flag(condition: Boolean): Long? = if (condition) 0L else null

    private fun firstNumber(regex: Regex, text: String): Long? =
        regex.find(text)?.groupValues?.getOrNull(1)?.toLongOrNull()

    private val RULES: List<LogRule> = listOf(
        LogRule(
            "ANR", Severity.CRITICAL, "ANR (aplikasi tidak merespons)",
            "Main thread terblokir > 5 dtk. Cari I/O/komputasi/lock di Main (Dispatchers.Main) pada waktu kejadian; pindahkan ke Dispatchers.IO/Default.",
            LogLevel.WARN, null
        ) { e -> flag(e.message.contains("ANR in ")) },
        LogRule(
            "NATIVE_CRASH", Severity.CRITICAL, "Crash native (sinyal fatal)",
            "Crash di kode native/ART. Cek baris 'backtrace' di bukti; sering akibat memori korup atau bug library native.",
            LogLevel.INFO, null
        ) { e -> flag(e.message.contains("Fatal signal ")) },
        LogRule(
            "OOM", Severity.CRITICAL, "Kehabisan memori (OutOfMemoryError)",
            "Cari alokasi besar (readText/readBytes, bitmap, daftar tak terbatas). Pakai streaming/paginasi; bandingkan dengan Memori pada KONTEKS PERANGKAT.",
            LogLevel.WARN, null
        ) { e -> flag(e.message.contains("OutOfMemoryError") || e.message.contains("Out of memory")) },
        LogRule(
            "FGS_NOT_ALLOWED", Severity.CRITICAL, "Start foreground service ditolak OS",
            "Android 12+ melarang FGS dimulai dari latar belakang tanpa pengecualian. Mulai hanya dari jalur diizinkan (aksi pengguna, exact alarm, boot) dan tangkap exception-nya lewat CrashLogger.logCaught. Cek jalur ensureMonitorServiceAlive/BootReceiver.",
            LogLevel.VERBOSE, null
        ) { e ->
            flag(
                e.message.contains("ForegroundServiceStartNotAllowedException") ||
                    e.message.contains("Background started FGS: Disallowed")
            )
        },
        LogRule(
            "BG_START_BLOCKED", Severity.WARNING, "Start service dari latar belakang diblokir",
            "OS menolak startService saat app di background. Gunakan startForegroundService dari jalur yang diizinkan, atau WorkManager/alarm untuk pekerjaan tertunda.",
            LogLevel.WARN, null
        ) { e ->
            flag(
                e.message.contains("Not allowed to start service") ||
                    e.message.contains("BackgroundServiceStartNotAllowedException")
            )
        },
        LogRule(
            "FGS_TIMEOUT", Severity.CRITICAL, "Foreground service tidak memanggil startForeground tepat waktu",
            "startForegroundService() wajib diikuti startForeground() <= 10 dtk (kecuali app diblokir/CPU kehabisan jatah). Pastikan startForeground dipanggil paling awal di onCreate/onStartCommand.",
            LogLevel.WARN, null
        ) { e ->
            flag(
                e.message.contains("did not then call Service.startForeground") ||
                    e.message.contains("ForegroundServiceDidNotStartInTimeException") ||
                    e.message.contains("CannotPostForegroundServiceNotificationException")
            )
        },
        LogRule(
            "SECURITY", Severity.WARNING, "Izin ditolak (SecurityException/Permission Denial)",
            "Izin kurang atau dicabut. Cocokkan dengan bagian IZIN & PEMBATASAN pada KONTEKS PERANGKAT; fitur terkait harus fail-safe (fallback), bukan crash.",
            LogLevel.WARN, null
        ) { e -> flag(e.message.contains("SecurityException") || e.message.contains("Permission Denial")) },
        LogRule(
            "DEAD_OBJECT", Severity.WARNING, "Binder/IPC bermasalah (DeadObject/TransactionTooLarge)",
            "Proses lawan bicara mati atau muatan Binder terlalu besar. Untuk Shizuku: binder mati saat dipakai; selalu cek hasPermission() sebelum perintah.",
            LogLevel.WARN, null
        ) { e -> flag(e.message.contains("DeadObjectException") || e.message.contains("TransactionTooLargeException")) },
        LogRule(
            "SQLITE", Severity.WARNING, "Masalah database (SQLite/Room)",
            "Cek akses DB dari banyak thread, migrasi skema (Room v4, non-destruktif), dan transaksi panjang di Main.",
            LogLevel.WARN, null
        ) { e ->
            flag(
                e.message.contains("SQLiteException") || e.message.contains("database is locked") ||
                    e.message.contains("SQLiteDatabaseLockedException")
            )
        },
        LogRule(
            "WAKELOCK", Severity.WARNING, "WakeLock bocor (finalized saat masih ditahan)",
            "Ada wake lock yang tidak dilepas. Pastikan release() di finally dan pakai timeout (AlarmPlayer memakai 5 menit).",
            LogLevel.WARN, null
        ) { e -> flag(e.message.contains("WakeLock finalized")) },
        LogRule(
            "JANK_FRAMES", Severity.WARNING, "UI macet (frame terlewat di main thread)",
            "Main thread sibuk. Cari I/O/komputasi di Main atau recomposition berat (layar yang sedang dibuka saat kejadian); profil dengan Layout Inspector/Perfetto.",
            LogLevel.INFO, "frame"
        ) { e ->
            if (e.tag == "Choreographer") firstNumber(SKIPPED_FRAMES, e.message)?.takeIf { it >= JANK_FRAMES_THRESHOLD } else null
        },
        LogRule(
            "JANK_DAVEY", Severity.WARNING, "Frame sangat lambat (Davey!)",
            "Satu frame memakan >= 700 ms. Biasanya pekerjaan berat di Main saat transisi layar/scroll; cek layar yang aktif pada waktu kejadian.",
            LogLevel.INFO, "ms"
        ) { e -> firstNumber(DAVEY, e.message)?.takeIf { it >= DAVEY_MS_THRESHOLD } },
        LogRule(
            "SLOW_MAIN", Severity.INFO, "Looper/dispatch lambat",
            "Pesan di main thread diproses lambat. Indikasi tambahan untuk JANK; cari pekerjaan sinkron di callback UI.",
            LogLevel.WARN, null
        ) { e -> flag(e.message.contains("Slow Looper") || e.message.contains("Slow dispatch") || e.message.contains("Slow delivery")) },
        LogRule(
            "LOCK_CONTENTION", Severity.INFO, "Perebutan lock (Long monitor contention)",
            "Dua thread berebut monitor/synchronized lama. Cek blok @Synchronized (mis. AlarmPlayer) yang memanggil operasi lambat di dalam lock.",
            LogLevel.INFO, null
        ) { e -> flag(e.message.contains("Long monitor contention")) },
        LogRule(
            "SHIZUKU_WARN", Severity.INFO, "Peringatan dari Shizuku",
            "Biasanya binder Shizuku belum siap/mati. Fitur berbasis Shizuku harus fallback ke jalur non-Shizuku.",
            LogLevel.WARN, null
        ) { e -> flag(e.tag.startsWith("Shizuku")) },
        LogRule(
            "APP_COMPONENT", Severity.WARNING, "Peringatan/error dari komponen VoltCare sendiri",
            "Baca baris bukti: UpdateManager = jaringan/GitHub, SilentInstaller = izin pemasangan, BootReceiver = start service saat boot, CrashLogger = gagal menulis log.",
            LogLevel.WARN, null
        ) { e -> flag(e.tag in APP_TAGS) }
    )

    /** Akumulator satu aturan: hitungan, rentang waktu, dan bukti (2 pertama + 1 terakhir, atau 1 terburuk bila bermetrik). */
    private class RuleAcc(val rule: LogRule) {
        var count = 0
        private var first: String? = null
        private var last: String? = null
        private var worst = -1L
        private var worstRaw: String? = null
        private var lastRaw: String? = null
        private val earlyRaw = ArrayList<String>(2)
        private val earlyMessages = HashSet<String>()

        fun add(e: LogEntry, metric: Long) {
            count++
            if (first == null) first = e.timestamp
            last = e.timestamp
            if (rule.metricUnit != null) {
                if (metric > worst) {
                    worst = metric
                    worstRaw = e.raw
                }
            } else {
                if (earlyRaw.size < 2 && earlyMessages.add(e.message)) earlyRaw.add(e.raw)
                lastRaw = e.raw
            }
        }

        fun toFinding(): Finding {
            val unit = rule.metricUnit
            val title = if (unit != null) "${rule.title} (terburuk $worst $unit)" else rule.title
            val evidence = if (unit != null) {
                listOfNotNull(worstRaw)
            } else {
                val tail = lastRaw
                if (tail != null && tail !in earlyRaw) earlyRaw + tail else earlyRaw.toList()
            }
            return Finding(
                code = rule.code,
                severity = rule.severity,
                title = title,
                count = count,
                firstSeen = first,
                lastSeen = last,
                evidence = evidence.map { clip(it) },
                advice = rule.advice
            )
        }
    }

    fun parseLine(raw: String): LogEntry? {
        val match = THREADTIME.matchEntire(raw) ?: return null
        val groups = match.groupValues
        val pid = groups[2].toIntOrNull() ?: return null
        val tid = groups[3].toIntOrNull() ?: return null
        val level = LogLevel.fromSymbol(groups[4][0]) ?: return null
        return LogEntry(groups[1], pid, tid, level, groups[5], groups[6], raw)
    }

    /**
     * Analisis lengkap. [appLines] = log uid aplikasi ini, [systemLines] = baris sistem yang menyebut paket (Shizuku,
     * boleh kosong), [exits] = riwayat proses, [appOpsLines] = keluaran `appops get` (Shizuku, boleh kosong),
     * [device] = pasangan KONTEKS PERANGKAT (kunci: [DeviceKey]) untuk temuan izin/pembatasan.
     * Baris sistem yang identik dengan baris aplikasi dibuang agar tidak terhitung dua kali.
     */
    fun analyze(
        appLines: List<String>,
        systemLines: List<String>,
        exits: List<ExitRecord>,
        appOpsLines: List<String>,
        device: List<Pair<String, String>>,
        nowMs: Long,
        alarm: AlarmTrace? = null
    ): AnalysisResult {
        val app = appLines.mapNotNull { parseLine(it) }
        val appRaw = HashSet(appLines)
        val system = systemLines.mapNotNull { parseLine(it) }.filter { it.raw !in appRaw }
        val merged = (app + system).sortedBy { it.timestamp }

        val crashBlocks = extractCrashBlocks(app)
        val findings = ArrayList<Finding>()
        findings += crashFindings(crashBlocks)
        findings += ruleFindings(merged)
        findings += systemKillFindings(system)
        findings += processRestartFindings(app)
        findings += exitFindings(exits, nowMs)
        findings += appOpsFindings(appOpsLines)
        findings += contextFindings(device)
        findings += alarmFindings(alarm, nowMs)

        val sorted = findings.sortedWith(
            compareByDescending<Finding> { it.severity.ordinal }
                .thenByDescending { it.count }
                .thenBy { it.code }
        )
        val verdict = sorted.maxOfOrNull { it.severity }?.takeIf { it >= Severity.WARNING }
        return AnalysisResult(
            verdict = verdict,
            findings = sorted,
            stats = buildStats(appLines.size, app),
            crashBlocks = crashBlocks.takeLast(MAX_CRASH_BLOCKS),
            warnAndAbove = app.filter { it.level >= LogLevel.WARN }.map { it.raw }.takeLast(MAX_WARN_LINES)
        )
    }

    private fun buildStats(totalLines: Int, app: List<LogEntry>): LogStats {
        val perLevel = LinkedHashMap<LogLevel, Int>()
        for (level in LogLevel.values()) perLevel[level] = 0
        val pids = LinkedHashSet<Int>()
        for (e in app) {
            perLevel[e.level] = (perLevel[e.level] ?: 0) + 1
            pids.add(e.pid)
        }
        val sortedByTime = app.sortedBy { it.timestamp }
        val topTags = app.filter { it.level >= LogLevel.WARN }
            .groupingBy { it.tag }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key to it.value }
        return LogStats(
            totalLines = totalLines,
            parsedLines = app.size,
            perLevel = perLevel,
            firstTimestamp = sortedByTime.firstOrNull()?.timestamp,
            lastTimestamp = sortedByTime.lastOrNull()?.timestamp,
            pids = pids.toList(),
            topWarnErrorTags = topTags
        )
    }

    private fun ruleFindings(entries: List<LogEntry>): List<Finding> {
        val accumulators = RULES.map { RuleAcc(it) }
        for (e in entries) {
            // Baris AndroidRuntime ditangani ekstraksi blok crash; jangan dihitung ganda oleh aturan umum.
            if (e.tag == "AndroidRuntime") continue
            for (acc in accumulators) {
                val rule = acc.rule
                if (e.level.ordinal < rule.minLevel.ordinal) continue
                val metric = rule.probe(e) ?: continue
                acc.add(e, metric)
            }
        }
        return accumulators.filter { it.count > 0 }.map { it.toFinding() }
    }

    // ---- Crash (FATAL EXCEPTION) ----

    private fun extractCrashBlocks(app: List<LogEntry>): List<CrashBlock> {
        val blocks = ArrayList<CrashBlock>()
        var i = 0
        while (i < app.size) {
            val start = app[i]
            if (start.tag == "AndroidRuntime" && start.message.startsWith("FATAL EXCEPTION")) {
                val lines = ArrayList<String>()
                lines.add(start.message)
                var j = i + 1
                while (j < app.size && lines.size < MAX_CRASH_LINES) {
                    val next = app[j]
                    if (next.tag != "AndroidRuntime" || next.pid != start.pid) break
                    lines.add(next.message)
                    j++
                }
                blocks.add(CrashBlock(start.timestamp, start.pid, lines))
                i = j
            } else {
                i++
            }
        }
        return blocks
    }

    private fun exceptionHead(block: CrashBlock): String {
        val head = block.lines.firstOrNull { EXCEPTION_HEAD.matches(it.trim()) }
        return (head ?: block.lines.getOrNull(1) ?: block.lines.firstOrNull().orEmpty()).trim()
    }

    private fun isObfuscated(block: CrashBlock): Boolean {
        val frames = block.lines.mapNotNull { FRAME.find(it)?.groupValues?.get(1) }
        if (frames.size < 3) return false
        val shortCount = frames.count { qualified ->
            val parts = qualified.split('.')
            parts.size >= 2 && parts[parts.size - 1].length <= 2 && parts[parts.size - 2].length <= 2
        }
        return shortCount * 5 >= frames.size * 2
    }

    private fun crashFindings(blocks: List<CrashBlock>): List<Finding> {
        if (blocks.isEmpty()) return emptyList()
        val result = ArrayList<Finding>()
        val groups = LinkedHashMap<String, MutableList<CrashBlock>>()
        for (block in blocks) groups.getOrPut(exceptionHead(block)) { ArrayList() }.add(block)
        for ((head, group) in groups) {
            val sample = group.last()
            val evidence = ArrayList<String>()
            evidence.add(head)
            sample.lines.filter { FRAME.containsMatchIn(it) }.take(2).forEach { evidence.add(it.trim()) }
            result.add(
                Finding(
                    code = "FATAL_EXCEPTION",
                    severity = Severity.CRITICAL,
                    title = "Crash: ${clip(head, 160)}",
                    count = group.size,
                    firstSeen = group.first().timestamp,
                    lastSeen = group.last().timestamp,
                    evidence = evidence.map { clip(it) },
                    advice = crashAdvice(head)
                )
            )
        }
        val obfuscated = blocks.filter { isObfuscated(it) }
        if (obfuscated.isNotEmpty()) {
            result.add(
                Finding(
                    code = "STACK_OBFUSCATED",
                    severity = Severity.INFO,
                    title = "Stack trace ter-obfuscate (R8)",
                    count = obfuscated.size,
                    firstSeen = obfuscated.first().timestamp,
                    lastSeen = obfuscated.last().timestamp,
                    evidence = obfuscated.last().lines.filter { FRAME.containsMatchIn(it) }.take(3).map { clip(it.trim()) },
                    advice = "Nama kelas/metode 1-2 huruf = hasil R8. Retrace butuh mapping.txt dari build yang SAMA (cocokkan VERSION + CI_RUN_NUMBER di PENANDA PROYEK). Tanpa mapping, andalkan pesan exception + nama kelas androidx/framework yang tidak di-rename."
                )
            )
        }
        return result
    }

    private fun crashAdvice(head: String): String = when {
        head.contains("was already used") ->
            "Key item LazyColumn/LazyRow duplikat. Pastikan key unik: jumlahkan/kelompokkan data per key SEBELUM ditampilkan (mis. UsageStats per package) atau tambahkan indeks ke key."
        head.contains("NullPointerException") ->
            "Dereference null. Cari frame teratas dari paket com.voltcare.app dan lindungi nilai yang bisa null (?., ?:, guard eksplisit)."
        head.contains("ConcurrentModificationException") ->
            "Koleksi diubah saat diiterasi (biasanya lintas thread). Iterasi salinan (toList()) atau pakai state immutable (StateFlow)."
        head.contains("IndexOutOfBounds") || head.contains("NoSuchElementException") ->
            "Akses indeks/elemen di luar jangkauan. Periksa daftar kosong sebelum first()/get()."
        head.contains("OutOfMemoryError") ->
            "Memori habis. Cari alokasi besar (readText/readBytes, bitmap, daftar tak terbatas); gunakan streaming/paginasi."
        head.contains("SecurityException") ->
            "Izin kurang/ditolak. Cocokkan dengan IZIN & PEMBATASAN pada KONTEKS PERANGKAT; bungkus panggilan dengan fallback."
        head.contains("ForegroundServiceStartNotAllowedException") || head.contains("BackgroundServiceStartNotAllowedException") ||
            head.contains("Not allowed to start service") ->
            "OS menolak start service dari latar belakang (Android 12+). Mulai FGS hanya dari jalur diizinkan dan tangkap exception-nya (CrashLogger.logCaught)."
        head.contains("RemoteServiceException") || head.contains("CannotPostForegroundServiceNotificationException") ->
            "Foreground service gagal: startForeground() terlambat atau notifikasi/channel tidak valid. Panggil startForeground paling awal; cek ID channel."
        head.contains("ClassNotFoundException") || head.contains("NoSuchMethodError") || head.contains("NoSuchFieldError") ||
            head.contains("NoClassDefFoundError") ->
            "Kemungkinan akibat R8: kelas/metode dihapus atau di-rename. Tambah aturan keep di proguard-rules.pro untuk kelas terkait (refleksi, mis. Shizuku.newProcess)."
        head.contains("IllegalStateException") ->
            "Status tak valid. Baca pesan exception dan periksa urutan lifecycle (Compose/Service/Activity) pada frame teratas."
        else ->
            "Telusuri frame paling atas (paling dekat penyebab). Bila nama kelas 1-2 huruf, stack ter-obfuscate R8 (lihat temuan STACK_OBFUSCATED)."
    }

    // ---- Kill/died dari sistem (butuh Shizuku) ----

    private class SysEvent(val timestamp: String, val reason: String, val raw: String)

    private fun systemKillFindings(system: List<LogEntry>): List<Finding> {
        val kills = ArrayList<SysEvent>()
        val died = ArrayList<SysEvent>()
        for (e in system) {
            val msg = e.message
            when {
                e.tag == "am_kill" ->
                    kills.add(SysEvent(e.timestamp, msg.trim('[', ']').split(',', limit = 5).getOrNull(4)?.trim().orEmpty(), e.raw))
                e.tag == "am_proc_died" -> died.add(SysEvent(e.timestamp, "", e.raw))
                e.tag == "ActivityManager" && msg.startsWith("Killing ") ->
                    kills.add(SysEvent(e.timestamp, msg.substringAfter("): ", ""), e.raw))
                e.tag == "ActivityManager" && msg.contains(" has died") ->
                    died.add(SysEvent(e.timestamp, msg.substringAfter("has died: ", ""), e.raw))
                (e.tag == "lowmemorykiller" || e.tag == "lmkd") && msg.contains("Kill") ->
                    kills.add(SysEvent(e.timestamp, "lowmemorykiller", e.raw))
            }
        }
        val result = ArrayList<Finding>()
        val byReason = LinkedHashMap<String, MutableList<SysEvent>>()
        for (kill in kills) byReason.getOrPut(kill.reason.ifBlank { "(alasan tidak dicatat)" }) { ArrayList() }.add(kill)
        for ((reason, events) in byReason) {
            result.add(
                Finding(
                    code = "SYS_KILL",
                    severity = Severity.WARNING,
                    title = "Proses dimatikan sistem: ${clip(reason, 100)}",
                    count = events.size,
                    firstSeen = events.first().timestamp,
                    lastSeen = events.last().timestamp,
                    evidence = (events.take(2) + events.last()).map { it.raw }.distinct().map { clip(it) },
                    advice = killAdvice(reason)
                )
            )
        }
        if (died.isNotEmpty()) {
            result.add(
                Finding(
                    code = "SYS_PROC_DIED",
                    severity = Severity.INFO,
                    title = "Sistem mencatat proses mati (am_proc_died)",
                    count = died.size,
                    firstSeen = died.first().timestamp,
                    lastSeen = died.last().timestamp,
                    evidence = (died.take(2) + died.last()).map { it.raw }.distinct().map { clip(it) },
                    advice = "Cocokkan waktu dengan RIWAYAT PROSES dan temuan lain. Mati saat layanan monitor aktif = bukan perilaku normal."
                )
            )
        }
        return result
    }

    private fun killAdvice(reason: String): String = when {
        reason.contains("remove task", ignoreCase = true) || reason.contains("swipe", ignoreCase = true) ->
            "Task dibuang dari Recent Apps. Layanan foreground seharusnya bertahan; bila ikut mati, kunci app di Recent Apps, beri 'Tanpa batasan' di Baterai, dan aktifkan Autostart OEM."
        reason.contains("force", ignoreCase = true) || reason.contains("stop", ignoreCase = true) ->
            "Force-stop (pengguna, pembersih OEM, atau app lain). Periksa fitur 'pembersih/hemat baterai' bawaan OEM dan daftar putih-kan VoltCare."
        reason.contains("excessive", ignoreCase = true) || reason.contains("cpu", ignoreCase = true) ->
            "Dimatikan karena pemakaian CPU/wakelock berlebih. Kurangi kerja latar (interval monitor, wake lock)."
        reason.contains("empty", ignoreCase = true) || reason.contains("cached", ignoreCase = true) ->
            "Proses cached dibuang (normal bila tak ada layanan aktif). Bila layanan monitor ikut hilang di sini, OS tidak menganggapnya foreground: cek notifikasi monitor dan izin FGS."
        reason.contains("lowmem", ignoreCase = true) || reason.contains("lmk", ignoreCase = true) ->
            "Memori sistem rendah. Bandingkan dengan Memori pada KONTEKS PERANGKAT; kurangi memori yang ditahan layanan."
        reason.contains("crash", ignoreCase = true) ->
            "Akibat crash; lihat temuan FATAL_EXCEPTION."
        else ->
            "Alasan mentah dari sistem. Cocokkan dengan RIWAYAT PROSES (importance saat mati) dan baris di LOG SISTEM."
    }

    // ---- Proses mulai ulang ----

    private fun processRestartFindings(app: List<LogEntry>): List<Finding> {
        val firstSeen = LinkedHashMap<Int, String>()
        for (e in app.sortedBy { it.timestamp }) {
            if (!firstSeen.containsKey(e.pid)) firstSeen[e.pid] = e.timestamp
        }
        if (firstSeen.size < 2) return emptyList()
        val evidence = firstSeen.entries.toList().takeLast(4).map { "pid ${it.key} pertama terlihat ${it.value}" }
        return listOf(
            Finding(
                code = "PROCESS_RESTART",
                severity = if (firstSeen.size >= 3) Severity.WARNING else Severity.INFO,
                title = "Proses VoltCare dimulai ${firstSeen.size}x dalam jendela log",
                count = firstSeen.size,
                firstSeen = firstSeen.values.first(),
                lastSeen = firstSeen.values.last(),
                evidence = evidence,
                advice = "Normal setelah crash/update/boot. Bila tanpa penyebab itu, OS/OEM mematikan proses: lihat RIWAYAT PROSES dan (dengan Shizuku) LOG SISTEM."
            )
        )
    }

    // ---- Riwayat proses (ApplicationExitInfo) ----

    fun exitReasonName(reason: Int): String = when (reason) {
        0 -> "UNKNOWN"
        1 -> "EXIT_SELF"
        2 -> "SIGNALED"
        3 -> "LOW_MEMORY"
        4 -> "CRASH"
        5 -> "CRASH_NATIVE"
        6 -> "ANR"
        7 -> "INITIALIZATION_FAILURE"
        8 -> "PERMISSION_CHANGE"
        9 -> "EXCESSIVE_RESOURCE_USAGE"
        10 -> "USER_REQUESTED"
        11 -> "USER_STOPPED"
        12 -> "DEPENDENCY_DIED"
        13 -> "OTHER"
        14 -> "FREEZER"
        15 -> "PACKAGE_STATE_CHANGE"
        16 -> "PACKAGE_UPDATED"
        else -> "REASON_$reason"
    }

    fun importanceLabel(importance: Int): String = when {
        importance <= 100 -> "FOREGROUND"
        importance <= 125 -> "FOREGROUND_SERVICE"
        importance <= 200 -> "VISIBLE"
        importance <= 230 -> "PERCEPTIBLE"
        importance <= 300 -> "SERVICE"
        importance <= 325 -> "TOP_SLEEPING"
        importance <= 400 -> "CACHED"
        else -> "GONE"
    }

    fun formatTime(ms: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(ms))

    private fun exitLine(r: ExitRecord): String {
        val desc = if (r.description.isBlank()) "" else " | ${r.description}"
        return "${formatTime(r.timestampMs)} pid=${r.pid} ${exitReasonName(r.reason)} saat ${importanceLabel(r.importance)}$desc"
    }

    private fun exitFindings(exits: List<ExitRecord>, nowMs: Long): List<Finding> {
        if (exits.isEmpty()) return emptyList()
        val result = ArrayList<Finding>()
        val newestFirst = exits.sortedByDescending { it.timestampMs }

        fun group(code: String, severity: Severity, title: String, advice: String, pick: (ExitRecord) -> Boolean) {
            val hits = newestFirst.filter(pick)
            if (hits.isEmpty()) return
            result.add(
                Finding(
                    code = code,
                    severity = severity,
                    title = "$title (${hits.size}x)",
                    count = hits.size,
                    firstSeen = formatTime(hits.last().timestampMs),
                    lastSeen = formatTime(hits.first().timestampMs),
                    evidence = hits.take(3).map { clip(exitLine(it)) },
                    advice = advice
                )
            )
        }

        group(
            "EXIT_CRASH", Severity.CRITICAL, "Proses berhenti karena crash",
            "Lihat temuan FATAL_EXCEPTION/CRASH TERAKHIR dan berkas crash_*.txt pada waktu yang sama."
        ) { it.reason == 4 || it.reason == 5 }
        group(
            "EXIT_ANR", Severity.CRITICAL, "Proses berhenti karena ANR",
            "Main thread terblokir. Cari kerja berat di Main pada waktu kejadian."
        ) { it.reason == 6 }
        group(
            "EXIT_LOW_MEMORY", Severity.WARNING, "Proses dimatikan karena memori rendah",
            "Kurangi memori yang ditahan (cache, daftar besar); bandingkan Memori pada KONTEKS PERANGKAT."
        ) { it.reason == 3 }
        group(
            "EXIT_EXCESSIVE", Severity.WARNING, "Proses dimatikan karena pemakaian sumber daya berlebih",
            "Kurangi CPU/wake lock di latar belakang (interval monitor, polling)."
        ) { it.reason == 9 }
        group(
            "EXIT_KILLED_WHILE_IMPORTANT", Severity.WARNING, "Proses dimatikan saat penting (layanan/foreground aktif)",
            "Mati padahal layanan monitor aktif: umumnya pembersih/hemat baterai OEM atau force-stop pengguna. Beri 'Tanpa batasan' di Baterai, aktifkan Autostart, kunci di Recent Apps."
        ) { (it.reason == 2 || it.reason == 10 || it.reason == 11 || it.reason == 13 || it.reason == 14) && it.importance <= 300 }
        group(
            "EXIT_PERMISSION_CHANGE", Severity.INFO, "Proses di-restart OS karena perubahan izin",
            "Normal: OS memulai ulang proses setelah izin diubah."
        ) { it.reason == 8 }

        val recentBad = newestFirst.count {
            it.timestampMs >= nowMs - DAY_MS && it.reason in UNEXPECTED_EXIT_REASONS
        }
        if (recentBad >= FREQUENT_EXIT_COUNT) {
            result.add(
                Finding(
                    code = "EXIT_FREQUENT",
                    severity = Severity.WARNING,
                    title = "Proses sering dimatikan: $recentBad kali dalam 24 jam",
                    count = recentBad,
                    firstSeen = null,
                    lastSeen = formatTime(newestFirst.first().timestampMs),
                    evidence = newestFirst.take(3).map { clip(exitLine(it)) },
                    advice = "Pola berulang menandakan pembatasan latar belakang OS/OEM. Periksa IZIN & PEMBATASAN (bucket standby, battery optimization, background restricted)."
                )
            )
        }
        return result
    }

    // ---- App-ops (Shizuku) ----

    private fun appOpsFindings(lines: List<String>): List<Finding> {
        val bad = lines.filter { APPOPS_BAD.containsMatchIn(it) }
        if (bad.isEmpty()) return emptyList()
        return listOf(
            Finding(
                code = "APPOPS_RESTRICTED",
                severity = Severity.WARNING,
                title = "App-ops membatasi kerja latar/izin penting",
                count = bad.size,
                firstSeen = null,
                lastSeen = null,
                evidence = bad.take(3).map { clip(it.trim()) },
                advice = "Mode 'ignore/deny' menghalangi layanan/alarm/notifikasi. Buka Pengaturan App > Baterai/Izin dan ubah ke diizinkan/tanpa batasan."
            )
        )
    }

    // ---- Alarm: rantai safety-net (AlarmCheckReceiver) ----

    /**
     * Batch 1.0.25: bukti apakah rantai AlarmManager berdetak saat app tertutup. [alarm] null = tidak ada data (tak ada temuan).
     * Celah antar-tick > [AlertEdgePolicy.CHAIN_GAP_MS] = rantai putus (force-stop/pembersih OEM/izin exact alarm dicabut).
     */
    internal fun alarmFindings(alarm: AlarmTrace?, nowMs: Long): List<Finding> {
        if (alarm == null) return emptyList()
        val hb = alarm.heartbeat
        if (hb == null) {
            return listOf(
                Finding(
                    "ALARM_CHAIN_NO_DATA", Severity.INFO, "Belum ada detak rantai alarm yang tercatat", 1, null, null,
                    listOf("Rantai AlarmCheckReceiver belum pernah berdetak sejak telemetri aktif (Batch 1.0.25)."),
                    "Normal tepat setelah update. Tutup app 1-2 jam (jangan di-force-stop), lalu buat laporan lagi: bagian JEJAK ALARM akan menunjukkan apakah rantai berjalan di luar app."
                )
            )
        }
        val result = ArrayList<Finding>()
        val ageMin = (nowMs - hb.lastMs) / MS_PER_MINUTE
        if (hb.blindGaps > 0) {
            result.add(
                Finding(
                    "ALARM_CHAIN_GAPS", Severity.WARNING, "Rantai alarm putus ${hb.blindGaps}x (terpanjang ${hb.maxGapMs / MS_PER_MINUTE} mnt)",
                    hb.blindGaps, null, formatTime(hb.maxGapAtMs),
                    listOf(
                        "tick=${hb.ticks} pertama=${formatTime(hb.firstMs)} terakhir=${formatTime(hb.lastMs)} (${ageMin} mnt lalu)",
                        "celah terpanjang ${hb.maxGapMs / MS_PER_MINUTE} mnt, berakhir ${formatTime(hb.maxGapAtMs)}"
                    ),
                    "Selama celah, alarm tidak bisa bunyi saat app tertutup. Cocokkan waktunya dengan RIWAYAT PROSES (kill OEM/update) dan kejadian RANTAI_PUTUS di JEJAK ALARM. Beri 'Tanpa batasan' di Baterai, aktifkan Autostart & kunci app di Recent Apps (Transsion: Phone Master)."
                )
            )
        } else if (ageMin > AlertEdgePolicy.CHAIN_GAP_MS / MS_PER_MINUTE) {
            result.add(
                Finding(
                    "ALARM_CHAIN_STALLED", Severity.WARNING, "Tick rantai alarm terakhir $ageMin mnt lalu", 1, null, formatTime(hb.lastMs),
                    listOf("tick=${hb.ticks} terakhir=${formatTime(hb.lastMs)}"),
                    "Rantai tidak berdetak (interval normal maks 3 mnt). Bila app baru saja dibuka, rantai baru dijadwalkan ulang dan akan berdetak sebentar lagi; bila tidak, alarm dihapus (force-stop/pembersih OEM) atau izin exact alarm dicabut."
                )
            )
        } else {
            result.add(
                Finding(
                    "ALARM_CHAIN_OK", Severity.INFO, "Rantai alarm berdetak normal (${hb.ticks} tick, tanpa celah > 10 mnt)", 1, null, formatTime(hb.lastMs),
                    listOf("pertama=${formatTime(hb.firstMs)} terakhir=${formatTime(hb.lastMs)} (${ageMin} mnt lalu)"),
                    "Rantai AlarmManager hidup. Bila alarm tetap tak bunyi di luar app, lihat kejadian GAGAL_START_SERVICE / GAGAL_FIRE_ALARM / TAHAN di JEJAK ALARM."
                )
            )
        }
        return result
    }

    private const val MS_PER_MINUTE = 60_000L

    // ---- Izin & pembatasan latar belakang (dari KONTEKS PERANGKAT) ----

    private fun contextFindings(device: List<Pair<String, String>>): List<Finding> {
        if (device.isEmpty()) return emptyList()
        fun valueOf(key: String): String? = device.firstOrNull { it.first == key }?.second
        val result = ArrayList<Finding>()

        fun add(code: String, severity: Severity, title: String, key: String, advice: String) {
            result.add(
                Finding(
                    code = code,
                    severity = severity,
                    title = title,
                    count = 1,
                    firstSeen = null,
                    lastSeen = null,
                    evidence = listOf("$key: ${valueOf(key)}"),
                    advice = advice
                )
            )
        }

        val bucket = valueOf(DeviceKey.STANDBY_BUCKET).orEmpty()
        if (bucket.startsWith("RARE") || bucket.startsWith("RESTRICTED") || bucket.startsWith("NEVER")) {
            add(
                "STANDBY_BUCKET", Severity.WARNING, "App berada di bucket standby ketat", DeviceKey.STANDBY_BUCKET,
                "OS menunda alarm/job dan membatasi service untuk bucket ini. Buka app lebih sering dan atur Baterai ke 'Tanpa batasan'."
            )
        }
        if (valueOf(DeviceKey.BG_RESTRICTED) == DeviceKey.YES) {
            add(
                "BG_RESTRICTED", Severity.CRITICAL, "Aktivitas latar belakang dibatasi pengguna/OS", DeviceKey.BG_RESTRICTED,
                "Pengaturan App > Baterai > ubah dari 'Dibatasi' ke 'Tanpa batasan'. Selama dibatasi, monitor dan alarm tidak andal."
            )
        }
        if (valueOf(DeviceKey.BATTERY_OPT_IGNORED) == DeviceKey.NO) {
            add(
                "BATTERY_OPTIMIZATION", Severity.WARNING, "Optimasi baterai masih aktif untuk VoltCare", DeviceKey.BATTERY_OPT_IGNORED,
                "Doze/App Standby dapat menunda monitor dan alarm. Berikan pengecualian di Pengaturan > Baterai (prompt otomatis hanya muncul sekali)."
            )
        }
        if (valueOf(DeviceKey.NOTIFICATIONS) == DeviceKey.NO) {
            add(
                "NOTIFICATIONS_OFF", Severity.WARNING, "Notifikasi VoltCare dinonaktifkan", DeviceKey.NOTIFICATIONS,
                "Alarm dan peringatan tidak terlihat. Aktifkan di Pengaturan App > Notifikasi."
            )
        }
        if (valueOf(DeviceKey.EXACT_ALARM) == DeviceKey.NO) {
            add(
                "EXACT_ALARM_OFF", Severity.WARNING, "Izin exact alarm tidak aktif", DeviceKey.EXACT_ALARM,
                "Alarm jaring pengaman jatuh ke jadwal tidak presisi dan bisa terlambat. Aktifkan 'Alarm & pengingat' di Pengaturan App."
            )
        }
        if (valueOf(DeviceKey.FULL_SCREEN) == DeviceKey.NO) {
            add(
                "FULL_SCREEN_OFF", Severity.INFO, "Izin full-screen intent tidak aktif", DeviceKey.FULL_SCREEN,
                "Layar alarm penuh tidak muncul saat terkunci; hanya notifikasi biasa. Aktifkan di Pengaturan App (Android 14+)."
            )
        }
        if (valueOf(DeviceKey.MONITOR_NOTIFICATION) == DeviceKey.NO) {
            add(
                "MONITOR_NOT_RUNNING", Severity.WARNING, "Layanan monitor tidak terdeteksi aktif", DeviceKey.MONITOR_NOTIFICATION,
                "Notifikasi foreground service tidak ada, jadi layanan kemungkinan tidak berjalan. Buka app untuk memulainya; bila berulang, cocokkan dengan RIWAYAT PROSES."
            )
        }
        if (valueOf(DeviceKey.USAGE_ACCESS) == DeviceKey.NO) {
            add(
                "USAGE_ACCESS_OFF", Severity.INFO, "Akses Penggunaan belum diberikan", DeviceKey.USAGE_ACCESS,
                "Tab Penguras tidak bisa menampilkan daftar app. Beri izin di Penguras (atau 'Izinkan Otomatis via Shizuku')."
            )
        }
        return result
    }

    internal fun clip(text: String, max: Int = MAX_EVIDENCE_CHARS): String =
        if (text.length <= max) text else text.take(max) + "..."
}

/** Penyensoran ringan sebelum baris log disimpan: rahasia umum dan alamat email. */
object LogRedactor {
    private val BEARER = Regex("""(?i)\bbearer\s+[A-Za-z0-9._\-]{8,}""")
    private val KEY_VALUE = Regex("""(?i)\b(token|secret|passwd|password|api[_-]?key|authorization)(\s*[:=]\s*)[^\s,;&"']{6,}""")
    private val GITHUB_TOKEN = Regex("""\bgh[pousr]_[A-Za-z0-9]{20,}""")
    private val EMAIL = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")

    fun redact(line: String): String {
        var out = line
        out = BEARER.replace(out, "Bearer ***")
        out = KEY_VALUE.replace(out, "\$1\$2***")
        out = GITHUB_TOKEN.replace(out, "<gh-token>")
        out = EMAIL.replace(out, "<email>")
        return out
    }
}

/** Perakit teks laporan. Urutan bagian: yang paling berguna di ATAS (ringkasan, temuan), bukti mentah di bawah. */
object DebugReportFormatter {

    private const val TAIL_PRINT_LINES = 500
    private const val SYSTEM_PRINT_LINES = 300
    private const val SHORT_SUMMARY_FINDINGS = 4
    private const val SHORT_ADVICE_CHARS = 170

    fun verdictLabel(verdict: Severity?): String = when (verdict) {
        Severity.CRITICAL -> "KRITIS"
        Severity.WARNING -> "PERHATIAN"
        else -> "BERSIH"
    }

    private fun value(pairs: List<Pair<String, String>>, key: String): String =
        pairs.firstOrNull { it.first == key }?.second ?: "n/a"

    fun format(snapshot: DebugSnapshot, analysis: AnalysisResult): String = buildString {
        val stats = analysis.stats
        appendLine("=== VoltCare Debug Snapshot ===")
        appendLine("Dibuat      : ${LogcatAnalyzer.formatTime(snapshot.generatedAtMs)} (waktu perangkat)")
        appendLine("Format      : debug-snapshot/1 (snapshot logcat -d, BUKAN streaming)")
        appendLine("Cara pakai  : kirim berkas ini apa adanya. Isi = log milik VoltCare + baris sistem yang menyebut paket ini; tidak dikirim ke mana pun oleh app.")
        appendLine()

        appendLine("--- PENANDA PROYEK ---")
        snapshot.marker.forEach { appendLine("${it.first}=${it.second}") }
        appendLine()

        appendLine("--- RINGKASAN ---")
        val counts = analysis.findings.groupingBy { it.severity }.eachCount()
        val verdictNote = if (analysis.verdict == null) " (tidak ada pola dikenal di jendela log ini; BUKAN jaminan bebas masalah)" else ""
        appendLine("VERDICT: ${verdictLabel(analysis.verdict)}$verdictNote")
        appendLine(
            "Temuan: ${analysis.findings.size} (kritis ${counts[Severity.CRITICAL] ?: 0}, perhatian ${counts[Severity.WARNING] ?: 0}, info ${counts[Severity.INFO] ?: 0})"
        )
        appendLine(
            "Log aplikasi: ${stats.totalLines} baris (terurai ${stats.parsedLines}) · jendela ${stats.firstTimestamp ?: "-"} -> ${stats.lastTimestamp ?: "-"}"
        )
        appendLine(
            "Per level: " + LogLevel.values().filter { it != LogLevel.SILENT }.joinToString(" ") { "${it.symbol}=${stats.perLevel[it] ?: 0}" }
        )
        appendLine("PID terlihat: ${if (stats.pids.isEmpty()) "-" else stats.pids.joinToString(", ")}")
        if (stats.topWarnErrorTags.isNotEmpty()) {
            appendLine("Tag W/E teratas: " + stats.topWarnErrorTags.joinToString(", ") { "${it.first}x${it.second}" })
        }
        appendLine("Log sistem (Shizuku): " + captureStatus(snapshot.system))
        appendLine("App-ops (Shizuku): " + captureStatus(snapshot.appOps))
        val coverage = coverageNotes(snapshot, stats)
        coverage.forEach { appendLine("Catatan cakupan: $it") }
        appendLine()

        appendLine("--- TEMUAN (keparahan tertinggi dulu) ---")
        if (analysis.findings.isEmpty()) {
            appendLine("(tidak ada)")
        } else {
            analysis.findings.forEachIndexed { index, f ->
                val span = if (f.firstSeen != null && f.lastSeen != null && f.firstSeen != f.lastSeen) " · ${f.firstSeen} -> ${f.lastSeen}" else if (f.lastSeen != null) " · ${f.lastSeen}" else ""
                appendLine("[${index + 1}] ${f.severity.label} · ${f.code} · x${f.count}$span")
                appendLine("    ${f.title}")
                f.evidence.forEach { appendLine("    bukti : $it") }
                appendLine("    saran : ${f.advice}")
            }
        }
        appendLine()

        appendLine("--- RIWAYAT PROSES (ApplicationExitInfo, terbaru dulu) ---")
        if (snapshot.exits.isEmpty()) {
            appendLine("(kosong atau Android < 11)")
        } else {
            snapshot.exits.sortedByDescending { it.timestampMs }.forEach { r ->
                val desc = if (r.description.isBlank()) "" else " | ${r.description}"
                appendLine(
                    "${LogcatAnalyzer.formatTime(r.timestampMs)} pid=${r.pid} ${LogcatAnalyzer.exitReasonName(r.reason)} " +
                        "saat ${LogcatAnalyzer.importanceLabel(r.importance)} rss=${r.rssKb}KB$desc"
                )
            }
        }
        appendLine()

        appendLine("--- KONTEKS PERANGKAT & IZIN ---")
        snapshot.device.forEach { appendLine("${it.first.padEnd(24)}: ${it.second}") }
        appendLine()

        snapshot.alarm?.let { alarm ->
            appendLine("--- JEJAK ALARM (rantai safety-net, status episode, kejadian terbaru dulu) ---")
            val hb = alarm.heartbeat
            if (hb == null) {
                appendLine("Rantai receiver: belum ada detak tercatat")
            } else {
                appendLine(
                    "Rantai receiver: tick=${hb.ticks} pertama=${LogcatAnalyzer.formatTime(hb.firstMs)} " +
                        "terakhir=${LogcatAnalyzer.formatTime(hb.lastMs)} celah>10mnt=${hb.blindGaps}" +
                        if (hb.blindGaps > 0) " terpanjang=${hb.maxGapMs / 60_000L}mnt@${LogcatAnalyzer.formatTime(hb.maxGapAtMs)}" else ""
                )
            }
            if (alarm.ruleStates.isEmpty()) {
                appendLine("Status episode: (tidak ada aturan yang sedang berstatus 'sudah bunyi')")
            } else {
                alarm.ruleStates.forEach { appendLine("Status episode: $it") }
            }
            if (alarm.events.isEmpty()) appendLine("Kejadian: (kosong)") else alarm.events.forEach { appendLine("Kejadian: $it") }
            appendLine()
        }

        if (analysis.crashBlocks.isNotEmpty()) {
            appendLine("--- CRASH TERAKHIR (stack mentah, maks ${analysis.crashBlocks.size} blok) ---")
            analysis.crashBlocks.forEach { block ->
                appendLine("[${block.timestamp} pid=${block.pid}]")
                block.lines.forEach { appendLine(it) }
                appendLine()
            }
        }

        val appOps = snapshot.appOps
        if (appOps != null && appOps.lines.isNotEmpty()) {
            appendLine("--- APP-OPS (Shizuku, terfilter) ---")
            appOps.lines.forEach { appendLine(it) }
            appendLine()
        }

        val system = snapshot.system
        if (system != null && system.lines.isNotEmpty()) {
            appendLine("--- LOG SISTEM TERFILTER (Shizuku; hanya baris yang menyebut paket ini) ---")
            system.lines.takeLast(SYSTEM_PRINT_LINES).forEach { appendLine(it) }
            appendLine()
        }

        appendLine("--- LOGCAT APLIKASI: WARNING KE ATAS (${analysis.warnAndAbove.size} baris) ---")
        if (analysis.warnAndAbove.isEmpty()) appendLine("(tidak ada)") else analysis.warnAndAbove.forEach { appendLine(it) }
        appendLine()

        val tail = snapshot.app.lines.takeLast(TAIL_PRINT_LINES)
        appendLine("--- LOGCAT APLIKASI: EKOR (${tail.size} dari ${snapshot.app.lines.size} baris tersimpan; terbaru di bawah) ---")
        if (tail.isEmpty()) appendLine("(kosong)") else tail.forEach { appendLine(it) }
        appendLine()

        appendLine("--- META PENGUMPULAN ---")
        listOfNotNull(snapshot.app, snapshot.system, snapshot.appOps).forEach { c ->
            appendLine(
                "${c.label}: ${c.command} | exit=${c.exitCode ?: "-"} timeout=${c.timedOut} baris=${c.linesSeen} " +
                    "dibuang=${c.linesDropped} ${c.elapsedMs}ms" + (c.error?.let { " | galat: $it" } ?: "")
            )
        }
    }

    private fun captureStatus(capture: RawCapture?): String = when {
        capture == null -> "tidak dijalankan (Shizuku tidak aktif/izin belum diberikan)"
        capture.error != null -> "gagal: ${capture.error}"
        capture.lines.isEmpty() -> "dijalankan, tidak ada baris yang cocok"
        else -> "${capture.lines.size} baris"
    }

    private fun coverageNotes(snapshot: DebugSnapshot, stats: LogStats): List<String> {
        val notes = ArrayList<String>()
        val app = snapshot.app
        if (app.error != null) {
            notes.add("pengambilan log aplikasi gagal (${app.error}); sebagian ROM membatasi logcat untuk app.")
        } else if (app.lines.isEmpty()) {
            notes.add("log aplikasi kosong: buffer logcat mungkin baru dibersihkan atau ROM membatasinya.")
        }
        if (app.linesDropped > 0) {
            notes.add("${app.linesDropped} baris terlama dibuang karena batas ukuran; jendela waktu bisa lebih pendek dari kejadian yang dicari. Ambil snapshot lebih cepat setelah kejadian.")
        }
        if (app.timedOut) notes.add("pengambilan log aplikasi melewati batas waktu; data parsial.")
        if (stats.parsedLines < stats.totalLines) {
            notes.add("${stats.totalLines - stats.parsedLines} baris bukan format threadtime (header buffer/galat) tidak dianalisis.")
        }
        return notes
    }

    /** Ringkasan pendek untuk clipboard / ditempel ke obrolan. */
    fun summary(snapshot: DebugSnapshot, analysis: AnalysisResult, fileName: String?): String = buildString {
        val device = value(snapshot.device, "Perangkat")
        val android = value(snapshot.device, "Android")
        appendLine(
            "VoltCare debug · v${value(snapshot.marker, "VERSION")} (run ${value(snapshot.marker, "CI_RUN_NUMBER")}) · $device · Android $android"
        )
        val e = analysis.stats.perLevel[LogLevel.ERROR] ?: 0
        val w = analysis.stats.perLevel[LogLevel.WARN] ?: 0
        appendLine("Verdict: ${verdictLabel(analysis.verdict)} · ${analysis.findings.size} temuan · E=$e W=$w · ${analysis.stats.pids.size} proses")
        analysis.findings.take(SHORT_SUMMARY_FINDINGS).forEachIndexed { index, f ->
            appendLine("${index + 1}. [${f.severity.label}] ${f.title}")
            appendLine("   Saran: ${f.advice.take(SHORT_ADVICE_CHARS)}")
        }
        if (fileName != null) appendLine("Berkas: Documents/VoltCare/logs/$fileName")
    }.trimEnd()
}

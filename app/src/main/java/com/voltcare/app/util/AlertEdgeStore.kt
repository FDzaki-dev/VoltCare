package com.voltcare.app.util

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import com.voltcare.app.data.db.entity.RuleEntity

/** Detak rantai jaring pengaman ([com.voltcare.app.receiver.AlarmCheckReceiver]) sejak telemetri aktif. */
data class AlarmHeartbeat(
    val ticks: Long,
    val firstMs: Long,
    val lastMs: Long,
    /** Celah terpanjang antar-tick yang melebihi [AlertEdgePolicy.CHAIN_GAP_MS]; 0 = belum pernah ada. */
    val maxGapMs: Long,
    val maxGapAtMs: Long,
    val blindGaps: Int
)

/** Bahan bagian JEJAK ALARM pada Laporan Debug; semua baris sudah berformat teks. */
data class AlarmTrace(
    val heartbeat: AlarmHeartbeat?,
    val ruleStates: List<String>,
    val events: List<String>
)

/**
 * Batch 1.0.25: keputusan murni (tanpa Android) untuk edge-trigger aturan cerdas, dipakai [AlertEdgeStore].
 *
 * Akar masalah laporan "alarm spam tiap app dibuka, tak pernah bunyi di luar app": status "sudah bunyi" dulu hanya
 * `firedRuleIds` di memori service (hilang tiap proses dimatikan OEM/Transsion) dan TERPISAH dari penanda
 * SharedPreferences milik AlarmCheckReceiver, sehingga tiap start service dengan kondisi yang masih benar langsung
 * membunyikan alarm lagi, dan service+receiver bisa membunyikan alarm yang sama dua kali.
 */
object AlertEdgePolicy {
    /** Dianggap "tak teramati" bila kondisi terakhir terlihat benar lebih dari ini lalu (rantai/service lebih rapat dari ini). */
    const val BLIND_GAP_MS = 15 * 60_000L

    /** Episode basi baru boleh dibunyikan ulang bila bunyi terakhir lebih lama dari ini (batas spam saat jendela salah terlewat). */
    const val REFIRE_AFTER_BLIND_MS = 6 * 60 * 60_000L

    /** Celah antar-tick rantai yang dihitung sebagai "rantai putus" (interval normal maks 3 menit). */
    const val CHAIN_GAP_MS = 10 * 60_000L

    data class State(val signature: Int, val firedAtMs: Long, val seenAtMs: Long)

    /** Sidik jari syarat aturan; label/suara/loop sengaja tidak ikut (mengubahnya bukan episode baru). */
    fun signature(
        conditionType: String,
        conditionValue: Float,
        requireCharging: Boolean,
        actionType: String,
        activeDays: String
    ): Int = listOf(conditionType, conditionValue, requireCharging, actionType, activeDays).hashCode()

    /**
     * true = bunyikan sekarang. Tanpa status = episode baru; sidik jari berubah = aturan diedit (kondisi yang sudah benar
     * langsung dibunyikan, selaras Batch 89). Status ada & kondisi terus teramati = tahan. Status ada tetapi kondisi
     * tak teramati lama (jendela "salah" mungkin terlewat) DAN bunyi terakhir sudah lama = episode baru.
     */
    fun shouldFire(state: State?, signature: Int, nowMs: Long): Boolean {
        if (state == null || state.signature != signature) return true
        val unobserved = nowMs - state.seenAtMs > BLIND_GAP_MS
        val cooledDown = nowMs - state.firedAtMs > REFIRE_AFTER_BLIND_MS
        return unobserved && cooledDown
    }

    fun isChainGap(previousTickMs: Long, nowMs: Long): Boolean =
        previousTickMs > 0L && nowMs - previousTickMs > CHAIN_GAP_MS
}

/**
 * Batch 1.0.25: SATU-SATUNYA penyimpan status edge-trigger aturan (persisten, dipakai BatteryMonitorService DAN
 * AlarmCheckReceiver; keduanya satu proses, jadi cukup satu kunci proses-lokal) + jejak diagnostik alarm
 * (detak rantai receiver, buku kejadian 40 baris) yang dibaca Laporan Debug. Berkas prefs BARU (`voltcare_alert_edge`)
 * agar tidak bentrok tipe dengan penanda Boolean lama `fired_<id>` di `voltcare_alarm_safetynet`.
 * Semua operasi blocking-kecil (SharedPreferences); jangan dipanggil dari Main thread.
 */
object AlertEdgeStore {
    private const val PREFS = "voltcare_alert_edge"
    private const val PREFIX_SIG = "sig_"
    private const val KEY_LEDGER = "ledger"
    private const val KEY_TICK_FIRST = "tick_first"
    private const val KEY_TICK_LAST = "tick_last"
    private const val KEY_TICK_COUNT = "tick_count"
    private const val KEY_GAP_MAX = "tick_gap_max"
    private const val KEY_GAP_MAX_AT = "tick_gap_max_at"
    private const val KEY_BLIND = "tick_blind"
    private const val KEY_MODE = "schedule_mode"
    private const val MAX_LEDGER = 40
    private const val MAX_DETAIL = 160
    private const val MAX_LABEL = 30
    private const val SEEN_WRITE_MS = 30_000L
    private const val MINUTE_MS = 60_000L

    private val lock = Any()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun sigKey(id: Long) = "$PREFIX_SIG$id"
    private fun firedKey(id: Long) = "fired_$id"
    private fun seenKey(id: Long) = "seen_$id"

    private fun readState(p: SharedPreferences, id: Long): AlertEdgePolicy.State? {
        if (!p.contains(sigKey(id))) return null
        return AlertEdgePolicy.State(p.getInt(sigKey(id), 0), p.getLong(firedKey(id), 0L), p.getLong(seenKey(id), 0L))
    }

    /**
     * Klaim bunyi untuk [rule] (kondisi SUDAH terbukti terpenuhi oleh pemanggil). true = pemanggil WAJIB membunyikan;
     * false = episode ini sudah dibunyikan (service/receiver/proses sebelumnya). Atomik dan durable (`commit`).
     *
     * Batch 1.0.28: `commit()` (bukan `apply()`) DISENGAJA dan lint `ApplySharedPref` ditekan di sini: klaim harus sudah tertulis ke
     * disk sebelum pemanggil membunyikan alarm, karena OEM bisa mematikan proses tepat sesudahnya (akar alarm berulang Batch 1.0.25);
     * `apply()` asinkron akan melepas klaim itu. Dipanggil dari Dispatchers.Default/IO, bukan Main.
     */
    @SuppressLint("ApplySharedPref")
    fun claim(
        context: Context,
        rule: RuleEntity,
        source: String,
        percent: Int,
        isCharging: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = synchronized(lock) {
        val p = prefs(context)
        val sig = AlertEdgePolicy.signature(
            rule.conditionType, rule.conditionValue, rule.requireCharging, rule.actionType, rule.activeDays
        )
        val state = readState(p, rule.id)
        val fire = AlertEdgePolicy.shouldFire(state, sig, nowMs)
        val editor = p.edit()
        if (fire) {
            val why = when {
                state == null -> "episode baru"
                state.signature != sig -> "aturan diubah"
                else -> "episode lama tak teramati ${(nowMs - state.seenAtMs) / MINUTE_MS} mnt"
            }
            editor.putInt(sigKey(rule.id), sig).putLong(firedKey(rule.id), nowMs).putLong(seenKey(rule.id), nowMs)
            val lines = ledgerLines(p)
            lines += entry(
                nowMs, source, "BUNYI",
                "aturan#${rule.id} '${rule.label.take(MAX_LABEL)}' $percent% ${if (isCharging) "mengecas" else "tidak mengecas"} ($why)"
            )
            putLedger(editor, lines)
            editor.commit()
        } else if (state != null) {
            val first = state.seenAtMs == state.firedAtMs
            if (first || nowMs - state.seenAtMs >= SEEN_WRITE_MS) {
                if (first) {
                    val lines = ledgerLines(p)
                    lines += entry(
                        nowMs, source, "TAHAN",
                        "aturan#${rule.id} sudah bunyi ${LogcatAnalyzer.formatTime(state.firedAtMs)}; tidak diulang"
                    )
                    putLedger(editor, lines)
                }
                editor.putLong(seenKey(rule.id), nowMs).apply()
            }
        }
        fire
    }

    /** Kondisi aturan salah / charger dicabut: episode berakhir, siap bunyi lagi. Murah bila tak ada status. */
    fun rearm(context: Context, ruleId: Long, source: String, reason: String, nowMs: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            val p = prefs(context)
            if (!p.contains(sigKey(ruleId))) return
            val lines = ledgerLines(p)
            lines += entry(nowMs, source, "REARM", "aturan#$ruleId $reason")
            val editor = p.edit().remove(sigKey(ruleId)).remove(firedKey(ruleId)).remove(seenKey(ruleId))
            putLedger(editor, lines)
            editor.apply()
        }
    }

    /** Buang status aturan yang sudah dihapus/dimatikan (aktif kembali = episode baru). */
    fun retainOnly(context: Context, enabledIds: Collection<Long>, source: String, nowMs: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            val p = prefs(context)
            val stale = p.all.keys
                .filter { it.startsWith(PREFIX_SIG) }
                .mapNotNull { it.removePrefix(PREFIX_SIG).toLongOrNull() }
                .filter { it !in enabledIds }
            if (stale.isEmpty()) return
            val lines = ledgerLines(p)
            val editor = p.edit()
            stale.forEach { id ->
                editor.remove(sigKey(id)).remove(firedKey(id)).remove(seenKey(id))
                lines += entry(nowMs, source, "REARM", "aturan#$id dihapus/dimatikan")
            }
            putLedger(editor, lines)
            editor.apply()
        }
    }

    /** Catat satu kejadian bebas (mis. gagal start service) ke buku kejadian. */
    fun note(context: Context, source: String, event: String, detail: String, nowMs: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            val p = prefs(context)
            val lines = ledgerLines(p)
            lines += entry(nowMs, source, event, detail)
            val editor = p.edit()
            putLedger(editor, lines)
            editor.apply()
        }
    }

    /** Dipanggil tiap AlarmCheckReceiver fire: hitung detak, tandai celah > [AlertEdgePolicy.CHAIN_GAP_MS] sebagai rantai putus. */
    fun chainTick(context: Context, nowMs: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            val p = prefs(context)
            val last = p.getLong(KEY_TICK_LAST, 0L)
            val editor = p.edit()
            if (p.getLong(KEY_TICK_FIRST, 0L) == 0L) editor.putLong(KEY_TICK_FIRST, nowMs)
            if (AlertEdgePolicy.isChainGap(last, nowMs)) {
                val gap = nowMs - last
                editor.putInt(KEY_BLIND, p.getInt(KEY_BLIND, 0) + 1)
                if (gap > p.getLong(KEY_GAP_MAX, 0L)) editor.putLong(KEY_GAP_MAX, gap).putLong(KEY_GAP_MAX_AT, nowMs)
                val lines = ledgerLines(p)
                lines += entry(
                    nowMs, "rcv", "RANTAI_PUTUS",
                    "tak ada tick ${gap / MINUTE_MS} mnt (tick sebelumnya ${LogcatAnalyzer.formatTime(last)})"
                )
                putLedger(editor, lines)
            }
            editor.putLong(KEY_TICK_LAST, nowMs).putLong(KEY_TICK_COUNT, p.getLong(KEY_TICK_COUNT, 0L) + 1).apply()
        }
    }

    /** Dipanggil BatteryMonitorService.onCreate: tulis seberapa lama rantai receiver terakhir berdetak sebelum service hidup. */
    fun serviceStarted(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val last = synchronized(lock) { prefs(context).getLong(KEY_TICK_LAST, 0L) }
        val detail = if (last == 0L) {
            "rantai receiver belum pernah tercatat"
        } else {
            "tick rantai terakhir ${(nowMs - last) / MINUTE_MS} mnt lalu (${LogcatAnalyzer.formatTime(last)})"
        }
        note(context, "svc", "MULAI", detail, nowMs)
    }

    /** Catat mode penjadwalan hanya saat berubah (exact setAlarmClock vs inexact karena izin exact alarm hilang). */
    fun noteScheduleMode(context: Context, exact: Boolean, nowMs: Long = System.currentTimeMillis()) {
        val mode = if (exact) "exact" else "inexact"
        synchronized(lock) {
            val p = prefs(context)
            if (p.getString(KEY_MODE, null) == mode) return
            val lines = ledgerLines(p)
            lines += entry(
                nowMs, "rcv", "JADWAL",
                if (exact) "setAlarmClock (exact)" else "setAndAllowWhileIdle (inexact; izin exact alarm tidak ada)"
            )
            val editor = p.edit().putString(KEY_MODE, mode)
            putLedger(editor, lines)
            editor.apply()
        }
    }

    /** Ambil jejak untuk Laporan Debug (terbaru dulu). */
    fun readTrace(context: Context): AlarmTrace = synchronized(lock) {
        val p = prefs(context)
        val ticks = p.getLong(KEY_TICK_COUNT, 0L)
        val heartbeat = if (ticks > 0L) {
            AlarmHeartbeat(
                ticks = ticks,
                firstMs = p.getLong(KEY_TICK_FIRST, 0L),
                lastMs = p.getLong(KEY_TICK_LAST, 0L),
                maxGapMs = p.getLong(KEY_GAP_MAX, 0L),
                maxGapAtMs = p.getLong(KEY_GAP_MAX_AT, 0L),
                blindGaps = p.getInt(KEY_BLIND, 0)
            )
        } else {
            null
        }
        val states = p.all.keys
            .filter { it.startsWith(PREFIX_SIG) }
            .mapNotNull { it.removePrefix(PREFIX_SIG).toLongOrNull() }
            .sorted()
            .map { id ->
                val state = readState(p, id)
                "aturan#$id: sudah bunyi ${LogcatAnalyzer.formatTime(state?.firedAtMs ?: 0L)}, " +
                    "terakhir teramati benar ${LogcatAnalyzer.formatTime(state?.seenAtMs ?: 0L)}"
            }
        val events = ledgerLines(p).reversed().mapNotNull { line ->
            val parts = line.split('|', limit = 4)
            val ms = parts.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
            "${LogcatAnalyzer.formatTime(ms)} [${parts.getOrElse(1) { "?" }}] ${parts.getOrElse(2) { "?" }} · ${parts.getOrElse(3) { "" }}"
        }
        AlarmTrace(heartbeat, states, events)
    }

    private fun entry(ms: Long, source: String, event: String, detail: String): String {
        val clean = detail.replace('\n', ' ').replace('\r', ' ').replace('|', '/').take(MAX_DETAIL)
        return "$ms|$source|$event|$clean"
    }

    private fun ledgerLines(p: SharedPreferences): MutableList<String> {
        val raw = p.getString(KEY_LEDGER, "").orEmpty()
        return if (raw.isEmpty()) ArrayList() else raw.split('\n').toMutableList()
    }

    private fun putLedger(editor: SharedPreferences.Editor, lines: List<String>) {
        editor.putString(KEY_LEDGER, lines.takeLast(MAX_LEDGER).joinToString("\n"))
    }
}

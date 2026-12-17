package com.voltcare.app.ui.screens.history

import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Batch 1.0.89: logika presentasi tab Riwayat yang MURNI (tanpa Android/Compose) supaya bisa diuji di JVM:
 * pilihan periode, format angka gaya Indonesia, rentang sumbu grafik, ringkasan tren, dan teks kartu "Simpan Data".
 */

/** Jendela waktu yang bisa dipilih user di atas tab Riwayat. [MONTH] = batas retensi basis data (30 hari). */
enum class HistoryPeriod(val chipLabel: String, val windowMs: Long, val phrase: String) {
    DAY("24 Jam", 24L * HOUR_MS, "24 jam terakhir"),
    WEEK("7 Hari", 7L * 24L * HOUR_MS, "7 hari terakhir"),
    MONTH("30 Hari", 30L * 24L * HOUR_MS, "30 hari terakhir");

    companion object {
        val DEFAULT: HistoryPeriod = MONTH
    }
}

private const val HOUR_MS = 60L * 60L * 1000L

/** Format angka gaya Indonesia: titik ribuan, koma desimal. Tanpa `Locale` supaya hasilnya sama di semua perangkat/JVM. */
object HistoryFormat {
    private const val RIBUAN = 3
    private const val SEPULUH = 10.0

    /** 4083 -> "4.083". */
    fun count(n: Int): String {
        val digits = abs(n.toLong()).toString()
        val out = StringBuilder()
        digits.forEachIndexed { index, c ->
            if (index > 0 && (digits.length - index) % RIBUAN == 0) out.append('.')
            out.append(c)
        }
        return if (n < 0) "-$out" else out.toString()
    }

    /** Satu desimal berkoma: 33.3f -> "33,3". */
    fun decimal(value: Float): String {
        val tenths = (abs(value.toDouble()) * SEPULUH).roundToInt()
        val sign = if (value < 0f && tenths > 0) "-" else ""
        return "$sign${tenths / 10},${tenths % 10}"
    }

    fun celsius(value: Float): String = "${decimal(value)}°C"

    fun celsiusRounded(value: Float): String = "${value.roundToInt()}°C"

    fun percentRounded(value: Float): String = "${value.roundToInt()}%"

    /** Keterangan kesehatan: bila min == maks tak perlu menulis rentang yang sama dua kali. */
    fun healthRange(min: Int, max: Int): String =
        if (min == max) "Stabil di $min%" else "Terendah $min% · tertinggi $max%"

    fun temperatureRange(min: Float, max: Float): String =
        "Puncak ${celsius(max)} · terendah ${celsius(min)}"
}

/** Rentang sumbu Y grafik (batas bawah [lo], atas [hi]). */
class ChartRange(val lo: Float, val hi: Float)

enum class TrendTone { GOOD, NEUTRAL, WARN }

/** Satu kalimat arah tren + nada warnanya. */
class TrendSummary(val text: String, val tone: TrendTone)

object HistoryChart {
    private const val HEALTH_PAD = 3f
    private const val TEMP_PAD = 2f
    private const val FULL = 100f
    private const val TEMP_FALLBACK = 40f
    private const val HEALTH_FLAT = 0.5f
    private const val TEMP_FLAT = 1f
    private const val TEMP_WARM = 35f

    /** Kesehatan: min-3 .. maks+3, dijepit 0..100 (sama dengan perilaku lama). */
    fun healthRange(values: List<Float>): ChartRange {
        val lo = ((values.minOrNull() ?: 0f) - HEALTH_PAD).coerceAtLeast(0f)
        val hi = ((values.maxOrNull() ?: FULL) + HEALTH_PAD).coerceAtMost(FULL)
        return ChartRange(lo, hi)
    }

    /** Suhu: min-2 (>= 0) .. maks+2 (sama dengan perilaku lama). */
    fun temperatureRange(values: List<Float>): ChartRange {
        val lo = ((values.minOrNull() ?: 0f) - TEMP_PAD).coerceAtLeast(0f)
        val hi = (values.maxOrNull() ?: TEMP_FALLBACK) + TEMP_PAD
        return ChartRange(lo, hi)
    }

    /** Null bila titik data < 2 (belum ada tren yang bisa dibandingkan). */
    fun healthTrend(values: List<Float>): TrendSummary? {
        if (values.size < 2) return null
        val delta = values.last() - values.first()
        return when {
            abs(delta) < HEALTH_FLAT -> TrendSummary("Stabil selama periode ini", TrendTone.NEUTRAL)
            delta > 0f -> TrendSummary("Naik ${HistoryFormat.decimal(abs(delta))}% dari awal", TrendTone.GOOD)
            else -> TrendSummary("Turun ${HistoryFormat.decimal(abs(delta))}% dari awal", TrendTone.WARN)
        }
    }

    /** Suhu naik hanya bernada WARN bila nilai akhir sudah hangat (>= 35 derajat C); turun bernada GOOD bila awalnya hangat. */
    fun temperatureTrend(values: List<Float>): TrendSummary? {
        if (values.size < 2) return null
        val delta = values.last() - values.first()
        return when {
            abs(delta) < TEMP_FLAT -> TrendSummary("Stabil selama periode ini", TrendTone.NEUTRAL)
            delta > 0f -> TrendSummary(
                "Naik ${HistoryFormat.decimal(abs(delta))}°C dari awal",
                if (values.last() >= TEMP_WARM) TrendTone.WARN else TrendTone.NEUTRAL
            )
            else -> TrendSummary(
                "Turun ${HistoryFormat.decimal(abs(delta))}°C dari awal",
                if (values.first() >= TEMP_WARM) TrendTone.GOOD else TrendTone.NEUTRAL
            )
        }
    }
}

/** Teks kartu "Simpan Data": bahasa awam, tanpa istilah teknis sebagai judul/tombol. */
object HistoryExportCopy {
    const val TITLE = "Simpan Data ke Berkas"
    const val ACTION_SAVE = "Simpan ke Berkas"
    const val ACTION_SAVING = "Menyimpan"
    const val ACTION_SHARE = "Bagikan"
    const val ACTION_AGAIN = "Simpan Lagi"
    const val ACTION_RETRY = "Coba Lagi"
    const val ACTION_CLOSE = "Tutup"
    const val SAVED_HEADLINE = "Berhasil disimpan"
    const val FOLDER = "Dokumen › VoltCare › exports"
    const val NO_SHARE_APP = "Tidak ada aplikasi untuk berbagi berkas."

    fun description(count: Int, phrase: String): String =
        "Salin ${HistoryFormat.count(count)} catatan baterai ($phrase) ke satu berkas tabel (.csv) " +
            "yang bisa dibuka di Excel atau Google Sheets."

    fun savedDetail(fileName: String, count: Int): String =
        "$fileName · ${HistoryFormat.count(count)} catatan"

    fun savedLocation(): String = "Tersimpan di folder $FOLDER pada HP ini."

    fun failure(reason: String): String = "Gagal menyimpan: $reason"
}

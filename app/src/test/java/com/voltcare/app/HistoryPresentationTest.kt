package com.voltcare.app

import com.voltcare.app.ui.screens.history.HistoryChart
import com.voltcare.app.ui.screens.history.HistoryExportCopy
import com.voltcare.app.ui.screens.history.HistoryFormat
import com.voltcare.app.ui.screens.history.HistoryPeriod
import com.voltcare.app.ui.screens.history.TrendTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Tes unit Batch 1.0.89 (murni JVM): logika presentasi tab Riwayat + pagar sumber (tanpa Compose/Android). */
class HistoryPresentationTest {

    @Test
    fun periodeUrutDanDefaultSamaDenganRetensiLama() {
        val all = HistoryPeriod.entries
        assertEquals(listOf("24 Jam", "7 Hari", "30 Hari"), all.map { it.chipLabel })
        assertTrue("jendela harus naik", all.zipWithNext().all { (a, b) -> a.windowMs < b.windowMs })
        assertEquals(30L * 24 * 60 * 60 * 1000, HistoryPeriod.DEFAULT.windowMs)
        assertEquals(HistoryPeriod.MONTH, HistoryPeriod.DEFAULT)
        assertEquals("24 jam terakhir", HistoryPeriod.DAY.phrase)
    }

    @Test
    fun angkaRibuanGayaIndonesia() {
        assertEquals("0", HistoryFormat.count(0))
        assertEquals("999", HistoryFormat.count(999))
        assertEquals("1.000", HistoryFormat.count(1000))
        assertEquals("4.083", HistoryFormat.count(4083))
        assertEquals("1.234.567", HistoryFormat.count(1_234_567))
        assertEquals("-12.345", HistoryFormat.count(-12345))
    }

    @Test
    fun desimalBerkomaSatuAngka() {
        assertEquals("33,3", HistoryFormat.decimal(33.3f))
        assertEquals("40,4", HistoryFormat.decimal(40.4f))
        assertEquals("0,0", HistoryFormat.decimal(0f))
        assertEquals("5,0", HistoryFormat.decimal(4.96f))
        assertEquals("-1,5", HistoryFormat.decimal(-1.5f))
        assertEquals("0,0", HistoryFormat.decimal(-0.04f))
        assertEquals("33,3°C", HistoryFormat.celsius(33.3f))
        assertEquals("34°C", HistoryFormat.celsiusRounded(33.6f))
        assertEquals("87%", HistoryFormat.percentRounded(86.7f))
    }

    @Test
    fun keteranganRentangTidakMengulangAngkaSama() {
        assertEquals("Stabil di 87%", HistoryFormat.healthRange(87, 87))
        assertEquals("Terendah 85% · tertinggi 90%", HistoryFormat.healthRange(85, 90))
        assertEquals("Puncak 40,4°C · terendah 28,0°C", HistoryFormat.temperatureRange(28f, 40.4f))
    }

    @Test
    fun rentangSumbuSamaDenganPerilakuLama() {
        val h = HistoryChart.healthRange(listOf(87f, 87f))
        assertEquals(84f, h.lo, 0.001f)
        assertEquals(90f, h.hi, 0.001f)
        val edge = HistoryChart.healthRange(listOf(1f, 99f))
        assertEquals(0f, edge.lo, 0.001f)
        assertEquals(100f, edge.hi, 0.001f)
        val empty = HistoryChart.healthRange(emptyList())
        assertEquals(0f, empty.lo, 0.001f)
        assertEquals(100f, empty.hi, 0.001f)

        val t = HistoryChart.temperatureRange(listOf(30.5f, 36f))
        assertEquals(28.5f, t.lo, 0.001f)
        assertEquals(38f, t.hi, 0.001f)
        val tLow = HistoryChart.temperatureRange(listOf(1f, 5f))
        assertEquals(0f, tLow.lo, 0.001f)
        val tEmpty = HistoryChart.temperatureRange(emptyList())
        assertEquals(42f, tEmpty.hi, 0.001f)
    }

    @Test
    fun trenKesehatanButuhDuaTitikDanMenilaiArah() {
        assertNull(HistoryChart.healthTrend(emptyList()))
        assertNull(HistoryChart.healthTrend(listOf(87f)))
        val flat = HistoryChart.healthTrend(listOf(87f, 87.2f))
        assertNotNull(flat)
        assertEquals(TrendTone.NEUTRAL, flat!!.tone)
        assertEquals("Stabil selama periode ini", flat.text)
        val down = HistoryChart.healthTrend(listOf(90f, 88.5f, 87f))
        assertEquals(TrendTone.WARN, down!!.tone)
        assertEquals("Turun 3,0% dari awal", down.text)
        val up = HistoryChart.healthTrend(listOf(80f, 82.5f))
        assertEquals(TrendTone.GOOD, up!!.tone)
        assertEquals("Naik 2,5% dari awal", up.text)
    }

    @Test
    fun trenSuhuWarnaHanyaMerahBilaMemangHangat() {
        assertNull(HistoryChart.temperatureTrend(listOf(33f)))
        assertEquals(TrendTone.NEUTRAL, HistoryChart.temperatureTrend(listOf(33f, 33.5f))!!.tone)
        val coolRise = HistoryChart.temperatureTrend(listOf(30f, 33f))!!
        assertEquals(TrendTone.NEUTRAL, coolRise.tone)
        assertEquals("Naik 3,0°C dari awal", coolRise.text)
        val hotRise = HistoryChart.temperatureTrend(listOf(33f, 38f))!!
        assertEquals(TrendTone.WARN, hotRise.tone)
        val hotFall = HistoryChart.temperatureTrend(listOf(38f, 33f))!!
        assertEquals(TrendTone.GOOD, hotFall.tone)
        assertEquals("Turun 5,0°C dari awal", hotFall.text)
        assertEquals(TrendTone.NEUTRAL, HistoryChart.temperatureTrend(listOf(33f, 30f))!!.tone)
    }

    @Test
    fun teksSimpanDataAwamTanpaIstilahTeknisDiJudulDanTombol() {
        val visible = listOf(
            HistoryExportCopy.TITLE,
            HistoryExportCopy.ACTION_SAVE,
            HistoryExportCopy.ACTION_SAVING,
            HistoryExportCopy.ACTION_SHARE,
            HistoryExportCopy.ACTION_AGAIN,
            HistoryExportCopy.ACTION_RETRY
        )
        visible.forEach { label ->
            assertFalse("judul/tombol tak boleh memuat istilah teknis: $label", label.contains("CSV", ignoreCase = true))
            assertFalse("tanpa kata baris: $label", label.contains("baris", ignoreCase = true))
        }
        val body = HistoryExportCopy.description(4083, "7 hari terakhir")
        assertTrue(body.contains("4.083 catatan baterai (7 hari terakhir)"))
        assertTrue(body.contains("Excel atau Google Sheets"))
        assertEquals("history_x.csv · 4.083 catatan", HistoryExportCopy.savedDetail("history_x.csv", 4083))
        assertTrue(HistoryExportCopy.savedLocation().contains("Dokumen › VoltCare › exports"))
        assertEquals("Gagal menyimpan: penuh", HistoryExportCopy.failure("penuh"))
    }

    @Test
    fun pagarSumberTabRiwayat() {
        // Batch 1.0.108: tombol Bagikan pindah ke lembar Riwayat; pagar membaca layar + lembar sebagai satu sumber.
        val screen = source("screens/history/HistoryScreen.kt")?.let { it + (source("screens/history/HistorySheet.kt") ?: "") }
        val model = source("screens/history/HistoryViewModel.kt")
        val exporter = utilSource("CsvExporter.kt")
        if (screen == null || model == null || exporter == null) return // dijalankan dari direktori tak dikenal: lewati

        assertFalse("tombol lama berjargon harus hilang", screen.contains("Export CSV"))
        assertFalse("jumlah 'baris' tak lagi di tombol", screen.contains("baris)"))
        assertTrue("pilihan periode tampil", screen.contains("HistoryPeriod.entries"))
        assertTrue("sakelar metrik tahan rotasi", screen.contains("rememberSaveable { mutableIntStateOf(0) }"))
        assertTrue("tombol Bagikan memakai lembar berbagi", screen.contains("Intent.createChooser"))
        assertEquals("deklarasi + satu pemakaian grafik", 2, Regex("HistoryLineChart\\(").findAll(screen).count())
        assertFalse("tanpa blur/RenderEffect", screen.contains("RenderEffect") || screen.contains("Modifier.blur("))

        assertTrue("tulis berkas di IO", model.contains("withContext(Dispatchers.IO) { CsvExporter.exportHistoryToCsv"))
        assertTrue("agregasi di Default", model.contains(".flowOn(Dispatchers.Default)"))
        assertTrue("kueri periode lama dibatalkan", model.contains("flatMapLatest"))
        assertFalse("pesan Snackbar lama dihapus", model.contains("exportMessage"))

        assertTrue("CSV ditulis bertahap", exporter.contains("bufferedWriter()"))
        assertFalse("tak lagi merakit satu String utuh", exporter.contains("buildString"))
        assertTrue("Success membawa uri", exporter.contains("val uri: Uri? = null"))
        assertTrue("header CSV tak berubah", exporter.contains("timestamp_iso,percent,temperature_c,voltage,current_ma,is_charging,health_percent"))
    }

    private fun module(): File? = listOf(File("."), File("app")).firstOrNull { File(it, "src/main/java").isDirectory }

    private fun source(relative: String): String? {
        val file = File(module() ?: return null, "src/main/java/com/voltcare/app/ui/$relative")
        return if (file.isFile) file.readText() else null
    }

    private fun utilSource(name: String): String? {
        val file = File(module() ?: return null, "src/main/java/com/voltcare/app/util/$name")
        return if (file.isFile) file.readText() else null
    }
}

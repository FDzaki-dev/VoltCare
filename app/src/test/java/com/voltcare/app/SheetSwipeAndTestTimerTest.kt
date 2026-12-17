package com.voltcare.app

import com.voltcare.app.service.BatteryMonitorService
import com.voltcare.app.ui.components.SheetPaneMath
import com.voltcare.app.ui.components.SheetPaneRegistry
import com.voltcare.app.util.AlarmTestTimer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test
import java.io.File

/**
 * Tes unit Batch 1.0.138 (murni JVM): gestur geser antar panel lembar ([SheetPaneMath]) dan timer uji alarm ([AlarmTestTimer]).
 */
class SheetSwipeAndTestTimerTest {

    private val threshold = 100f

    // ---- Geser antar panel ----

    @Test
    fun geserKiriMajuKePanelBerikutnya() {
        assertEquals(1, SheetPaneMath.target(index = 0, count = 2, totalDx = -150f, thresholdPx = threshold))
        assertEquals(2, SheetPaneMath.target(index = 1, count = 3, totalDx = -400f, thresholdPx = threshold))
    }

    @Test
    fun geserKananMundurKePanelSebelumnya() {
        assertEquals(0, SheetPaneMath.target(index = 1, count = 2, totalDx = 150f, thresholdPx = threshold))
    }

    @Test
    fun geseranPendekDiabaikan() {
        assertNull(SheetPaneMath.target(index = 0, count = 2, totalDx = -99.9f, thresholdPx = threshold))
        assertNull(SheetPaneMath.target(index = 1, count = 2, totalDx = 0f, thresholdPx = threshold))
    }

    @Test
    fun tidakBerputarDiUjung() {
        assertNull(SheetPaneMath.target(index = 1, count = 2, totalDx = -300f, thresholdPx = threshold))
        assertNull(SheetPaneMath.target(index = 0, count = 2, totalDx = 300f, thresholdPx = threshold))
    }

    @Test
    fun satuPanelAtauIndeksLiarTidakPindah() {
        assertNull(SheetPaneMath.target(index = 0, count = 1, totalDx = -300f, thresholdPx = threshold))
        assertNull(SheetPaneMath.target(index = 0, count = 0, totalDx = -300f, thresholdPx = threshold))
        assertNull(SheetPaneMath.target(index = -1, count = 2, totalDx = -300f, thresholdPx = threshold))
        assertNull(SheetPaneMath.target(index = 5, count = 2, totalDx = 300f, thresholdPx = threshold))
    }

    // ---- Timer uji alarm ----

    @Test
    fun menitDanDetikDigabung() {
        assertEquals(10, AlarmTestTimer.parseSeconds("0", "10"))
        assertEquals(90, AlarmTestTimer.parseSeconds("1", "30"))
        assertEquals(90, AlarmTestTimer.parseSeconds("0", "90"))
        assertEquals(300, AlarmTestTimer.parseSeconds("5", ""))
        assertEquals(60, AlarmTestTimer.parseSeconds("", "60"))
    }

    @Test
    fun isianTidakValidDitolak() {
        assertNull(AlarmTestTimer.parseSeconds("", ""))
        assertNull(AlarmTestTimer.parseSeconds("0", "2"))
        assertNull(AlarmTestTimer.parseSeconds("a", "10"))
        assertNull(AlarmTestTimer.parseSeconds("0", "-5"))
        assertNull(AlarmTestTimer.parseSeconds("1", "1 0"))
        assertNull(AlarmTestTimer.parseSeconds("9999999", "0"))
    }

    @Test
    fun batasBawahDanAtas() {
        assertEquals(AlarmTestTimer.MIN_SECONDS, AlarmTestTimer.parseSeconds("0", "3"))
        assertEquals(AlarmTestTimer.MAX_SECONDS, AlarmTestTimer.parseSeconds("99", "59"))
        assertEquals(AlarmTestTimer.MAX_SECONDS, AlarmTestTimer.parseSeconds("99", "99"))
        assertEquals(AlarmTestTimer.MAX_SECONDS, AlarmTestTimer.parseSeconds("100000", "0"))
    }

    @Test
    fun sisaWaktuDibulatkanKeAtas() {
        assertEquals("00:00", AlarmTestTimer.formatRemaining(0L))
        assertEquals("00:00", AlarmTestTimer.formatRemaining(-50L))
        assertEquals("00:01", AlarmTestTimer.formatRemaining(1L))
        assertEquals("00:01", AlarmTestTimer.formatRemaining(1000L))
        assertEquals("00:02", AlarmTestTimer.formatRemaining(1001L))
        assertEquals("01:00", AlarmTestTimer.formatRemaining(60_000L))
        assertEquals("99:59", AlarmTestTimer.formatRemaining(AlarmTestTimer.MAX_SECONDS * 1000L))
    }

    @Test
    fun namaExtraSamaDenganYangDibacaAlarmActivity() {
        assertEquals(BatteryMonitorService.EXTRA_RULE_ID, AlarmTestTimer.EXTRA_RULE_ID)
        assertEquals(BatteryMonitorService.EXTRA_RULE_LABEL, AlarmTestTimer.EXTRA_RULE_LABEL)
        assertTrue("id uji harus negatif (tak bentrok dgn id aturan Room)", AlarmTestTimer.TEST_RULE_ID < 0L)
    }

    // ---- Batch 1.0.147: geser halaman pager + getar panah ----

    @Test
    fun geserMemindahHalamanDuluBukanPanel() {
        val registry = SheetPaneRegistry()
        var pane = -1
        var page = -1
        registry.register(Any(), 2, 0) { pane = it }
        registry.registerPager(Any(), 3, 0) { page = it }
        assertTrue(registry.swipe(-150f, threshold))
        assertEquals(1, page)
        assertEquals(-1, pane)
    }

    @Test
    fun geserKePanelBilaPagerDiUjung() {
        val registry = SheetPaneRegistry()
        var pane = -1
        var page = -1
        registry.register(Any(), 2, 0) { pane = it }
        registry.registerPager(Any(), 3, 2) { page = it }
        assertTrue(registry.swipe(-150f, threshold))
        assertEquals(1, pane)
        assertEquals(-1, page)
    }

    @Test
    fun geserKananMundurDiPagerDanGeseranPendekDiabaikan() {
        val registry = SheetPaneRegistry()
        var page = -1
        registry.registerPager(Any(), 3, 2) { page = it }
        assertFalse(registry.swipe(-99f, threshold))
        assertTrue(registry.swipe(150f, threshold))
        assertEquals(1, page)
    }

    @Test
    fun pagerDilepasHanyaOlehPemegangnyaDanTanpaPenggunaTakBerefek() {
        val registry = SheetPaneRegistry()
        var page = -1
        val owner = Any()
        registry.registerPager(owner, 3, 0) { page = it }
        registry.releasePager(Any())
        assertTrue(registry.swipe(-150f, threshold))
        assertEquals(1, page)
        registry.releasePager(owner)
        assertFalse(registry.swipe(-150f, threshold))
        assertFalse(SheetPaneRegistry().swipe(-150f, threshold))
    }

    @Test
    fun pagerMendaftarKeLembarDanPanahBergetar() {
        val sheet = source("ui/components/VcSheet.kt")
        assertTrue(sheet.contains("panes.registerPager(owner, pages, current, onPage)"))
        assertTrue(sheet.contains("panes.releasePager(owner)"))
        val arrow = sheet.substringAfter("private fun PagerArrow(")
        assertTrue("panah non-Phosphor wajib bergetar tegas", arrow.contains("HapticHelper.tap(context)"))
    }

    // ---- Pagar sumber ----

    private fun module(): File? = listOf(File("."), File("app")).firstOrNull { File(it, "src/main/java").isDirectory }

    private fun source(relative: String): String {
        val module = module()
        assumeNotNull(module)
        return File(module, "src/main/java/com/voltcare/app/$relative").readText()
    }

    @Test
    fun receiverUjiTerdaftarDiManifestDanTidakDiekspor() {
        val module = module()
        assumeNotNull(module)
        val manifest = File(module, "src/main/AndroidManifest.xml").readText()
        val block = manifest.substringAfter("android:name=\".util.AlarmTestReceiver\"").substringBefore("/>")
        assertTrue("receiver uji wajib terdaftar", manifest.contains("android:name=\".util.AlarmTestReceiver\""))
        assertTrue("receiver uji tidak boleh diekspor", block.contains("android:exported=\"false\""))
    }

    @Test
    fun lembarMembacaGeserDanPilihanPanelMendaftar() {
        val sheet = source("ui/components/VcSheet.kt")
        assertTrue(sheet.contains("detectHorizontalDragGestures"))
        assertTrue(sheet.contains("LocalSheetPanes provides panes"))
        val history = source("ui/screens/history/HistoryScreen.kt")
        assertTrue("HistorySegmented wajib mendaftar ke lembar", history.contains("panes.register(owner, labels.size, selectedIndex, onSelect)"))
        assertTrue("dan melepas saat keluar", history.contains("panes.release(owner)"))
    }

    @Test
    fun timerUjiTidakMenyentuhJalurAlarmSungguhan() {
        val code = source("util/AlarmTestTimer.kt")
        assertTrue(!code.contains("AlarmPlayer.play"))
        assertTrue("util tidak boleh mengimpor service (pagar arsitektur)", !code.contains("import com.voltcare.app.service"))
        val settings = source("ui/screens/settings/SettingsScreen.kt")
        assertTrue(settings.contains("AlarmTestCard()"))
        assertTrue("tanpa elips di kartu uji", !settings.substringAfter("private fun AlarmTestCard()").contains("TextOverflow.Ellipsis"))
    }

    // ---- Batch 1.0.139: perbaikan laporan user ----

    @Test
    fun peralihanPanelMemudarDiSemuaLembar() {
        assertTrue(source("ui/components/VcSheet.kt").contains("internal fun SheetPaneFade("))
        listOf("ui/screens/history/HistorySheet.kt", "ui/screens/drain/DrainSheet.kt", "ui/screens/rules/RulesSheet.kt").forEach { file ->
            assertTrue("$file wajib memakai SheetPaneFade", source(file).contains("SheetPaneFade(pane) { shown ->"))
        }
    }

    @Test
    fun timerUjiPakaiAlarmClockAgarTidakDitundaSaatTerkunci() {
        val code = source("util/AlarmTestTimer.kt")
        assertTrue("jadwal utama wajib setAlarmClock (tidak ditunda Doze/OEM)", code.contains("manager.setAlarmClock("))
        assertTrue("startActivity langsung selalu dicoba", code.contains("context.startActivity(intent)"))
        assertTrue("notifikasi full-screen ikut bila app tidak di depan", code.contains("if (!started || !isAppInFront()) postFullScreenNotification"))
        assertTrue("layar uji dimatikan = notifikasi uji dibatalkan", source("AlarmActivity.kt").contains("cancel(AlarmTestTimer.NOTIF_ID)"))
    }
}

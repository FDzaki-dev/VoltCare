package com.voltcare.app

import com.voltcare.app.util.FrameJankMath
import com.voltcare.app.util.ModeSpec
import com.voltcare.app.util.RefreshRatePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test
import java.io.File

/**
 * Tes unit Batch 1.0.35-1.0.36 (murni JVM): logika pemilihan refresh rate + ambang jank, serta pagar sumber yang menjaga
 * lapisan anti-jank tidak hilang diam-diam (baseline profile, ProfileInstaller, kerja non-UI di `onCreate()`, pemblokir Main).
 * Pagar sumber dilewati (assume) bila berkas tak ditemukan dari direktori kerja Gradle.
 */
class PerfGuardTest {

    private val current = ModeSpec(modeId = 2, width = 1080, height = 2400, refreshRate = 60f)

    @Test
    fun pilihRefreshRateTertinggiPadaResolusiSama() {
        val modes = listOf(
            ModeSpec(1, 1080, 2400, 120.00001f),
            ModeSpec(2, 1080, 2400, 60f),
            ModeSpec(3, 720, 1600, 144f)
        )
        assertEquals(1, RefreshRatePolicy.pickBest(current, modes)?.modeId)
    }

    @Test
    fun resolusiBedaTidakPernahDipilih() {
        val modes = listOf(ModeSpec(3, 720, 1600, 144f))
        assertNull(RefreshRatePolicy.pickBest(current, modes))
    }

    @Test
    fun seriMemilihModeIdTerkecil() {
        val modes = listOf(ModeSpec(5, 1080, 2400, 90f), ModeSpec(4, 1080, 2400, 90f))
        assertEquals(4, RefreshRatePolicy.pickBest(current, modes)?.modeId)
    }

    @Test
    fun refreshRateNolDiabaikan() {
        val modes = listOf(ModeSpec(1, 1080, 2400, 0f), ModeSpec(2, 1080, 2400, 60f))
        assertEquals(2, RefreshRatePolicy.pickBest(current, modes)?.modeId)
    }

    @Test
    fun modeTunggalDipilihApaAdanya() {
        assertEquals(2, RefreshRatePolicy.pickBest(current, listOf(current))?.modeId)
    }

    @Test
    fun toleransiDiBawahTarget() {
        assertTrue(RefreshRatePolicy.isBelowTarget(60f, 120f))
        assertTrue(RefreshRatePolicy.isBelowTarget(118.9f, 120f))
        assertFalse(RefreshRatePolicy.isBelowTarget(119.5f, 120f))
        assertFalse(RefreshRatePolicy.isBelowTarget(120f, 120.00001f))
        assertFalse(RefreshRatePolicy.isBelowTarget(144f, 120f))
    }

    @Test
    fun anggaranFrameDuaIntervalVsync() {
        assertEquals(16_666_666.0, FrameJankMath.budgetNs(120f).toDouble(), 1.0)
        assertEquals(33_333_333.0, FrameJankMath.budgetNs(60f).toDouble(), 1.0)
        assertEquals(FrameJankMath.budgetNs(60f), FrameJankMath.budgetNs(30f))
        assertEquals(FrameJankMath.budgetNs(60f), FrameJankMath.budgetNs(0f))
    }

    @Test
    fun ambangJankMengikutiRefreshRate() {
        val budget = FrameJankMath.budgetNs(120f)
        assertFalse(FrameJankMath.isJank(budget, 120f))
        assertTrue(FrameJankMath.isJank(budget + 1L, 120f))
        assertTrue(FrameJankMath.isJank(20_000_000L, 120f))
        assertFalse(FrameJankMath.isJank(20_000_000L, 60f))
    }

    @Test
    fun durasiHarapanPlatformDiterimaSebagaiDurasiAtauTimestamp() {
        assertEquals(8_333_333L, FrameJankMath.expectedFrameNs(8_333_333L, 5_000_000_000L))
        assertEquals(8_333_333L, FrameJankMath.expectedFrameNs(5_008_333_333L, 5_000_000_000L))
        assertNull(FrameJankMath.expectedFrameNs(0L, 5_000_000_000L))
        assertNull(FrameJankMath.expectedFrameNs(1_000L, 0L))
        assertNull(FrameJankMath.expectedFrameNs(900_000_000L, 5_000_000_000L))
    }

    @Test
    fun anggaranMemakaiDeadlineBilaAdaDanHzBilaTidak() {
        assertEquals(16_666_666L, FrameJankMath.budgetFor(8_333_333L, 60f))
        assertEquals(FrameJankMath.budgetNs(120f), FrameJankMath.budgetFor(null, 120f))
    }

    @Test
    fun kadensDiklasifikasikanDariSelisihFrameBerurutan() {
        assertEquals(0, FrameJankMath.cadenceBucket(8_333_333L))
        assertEquals(0, FrameJankMath.cadenceBucket(6_900_000L))
        assertEquals(1, FrameJankMath.cadenceBucket(11_111_111L))
        assertEquals(2, FrameJankMath.cadenceBucket(16_666_667L))
        assertEquals(-1, FrameJankMath.cadenceBucket(33_333_333L))
        assertEquals(-1, FrameJankMath.cadenceBucket(0L))
        assertEquals(-1, FrameJankMath.cadenceBucket(-5L))
    }

    @Test
    fun baselineProfileAdaDanFormatnyaValid() {
        val module = moduleDir()
        assumeNotNull(module)
        val file = File(module, "src/main/baseline-prof.txt")
        assertTrue("baseline-prof.txt hilang: ${file.path}", file.isFile)
        val lines = file.readLines().filter { it.isNotBlank() }
        assertTrue("baseline-prof.txt kosong", lines.isNotEmpty())
        assertTrue("aturan wajib mencakup com/voltcare/app", lines.any { it.startsWith("HSPLcom/voltcare/app/") })
        // Tanpa komentar: dukungan '#' di baseline-prof.txt tidak terverifikasi (risiko build gagal).
        val format = Regex("^[HSP]*L\\S+$")
        lines.forEach { line ->
            assertFalse("komentar dilarang di baseline-prof.txt: $line", line.contains('#'))
            assertTrue("baris baseline-prof tidak valid: $line", format.matches(line))
        }
    }

    @Test
    fun profileInstallerTerdeklarasi() {
        val module = moduleDir()
        assumeNotNull(module)
        val gradle = File(module, "build.gradle.kts")
        assertTrue(gradle.isFile)
        assertTrue(
            "dependensi profileinstaller wajib ada agar baseline profile terpasang",
            gradle.readText().contains("androidx.profileinstaller:profileinstaller")
        )
    }

    @Test
    fun onCreateTidakMenjalankanKerjaNonUiSebelumSetContent() {
        val module = moduleDir()
        assumeNotNull(module)
        val text = File(module, "src/main/java/com/voltcare/app/MainActivity.kt").readText()
        val start = text.indexOf("override fun onCreate")
        val end = text.indexOf("setContent {", start)
        assertTrue("struktur onCreate tak terbaca", start >= 0 && end > start)
        val code = text.substring(start, end).lines().filterNot { it.trim().startsWith("//") }.joinToString("\n")
        val forbidden = Regex(
            "startForegroundService|startMonitorService|ensureNotificationPermission|" +
                "request[A-Z]\\w*\\(|prompt[A-Z]\\w*\\(|RecentsHelper|migratePromptFlags|AotWarmup"
        )
        assertNull("kerja non-UI harus ditunda sampai setelah frame pertama", forbidden.find(code)?.value)
        assertTrue("mode layar harus diminta sebelum setContent", code.contains("HighRefreshRate.request("))
        assertTrue(text.contains("HighRefreshRate.apply"))
        assertTrue(text.contains("FrameJankMonitor.attach"))
        assertTrue(text.contains("FrameJankMonitor.detach"))
    }

    @Test
    fun tidakAdaPemblokirMainThreadDiSumber() {
        val module = moduleDir()
        assumeNotNull(module)
        val root = File(module, "src/main/java")
        assertTrue(root.isDirectory)
        val forbidden = Regex("Thread\\.sleep\\(|allowMainThreadQueries|runBlocking")
        val offenders = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { file ->
                file.readLines().any { !it.trim().startsWith("//") && !it.trim().startsWith("*") && forbidden.containsMatchIn(it) }
            }
            .map { it.name }
            .toList()
        assertTrue("pemblokir Main thread ditemukan: $offenders", offenders.isEmpty())
    }

    /** Direktori modul `app` dari direktori kerja Gradle (`app/`) atau akar repo; null bila tak ditemukan. */
    private fun moduleDir(): File? = listOf(File("."), File("app")).firstOrNull { File(it, "src/main/java").isDirectory }
}

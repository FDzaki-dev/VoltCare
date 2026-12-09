package com.voltcare.app

import com.voltcare.app.util.DeviceKey
import com.voltcare.app.util.ExitRecord
import com.voltcare.app.util.LogLevel
import com.voltcare.app.util.LogRedactor
import com.voltcare.app.util.LogcatAnalyzer
import com.voltcare.app.util.Severity
import com.voltcare.app.util.UsageStatsHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tes unit Batch 1.0.24 (murni JVM): agregasi UsageStats per package (akar crash `Key ... was already used` di tab Penguras)
 * dan analisis logcat. Data contoh meniru crash nyata dari laporan user (R8, Infinix X6850).
 */
class DiagnosticsTest {

    private fun analyze(
        app: List<String> = emptyList(),
        system: List<String> = emptyList(),
        exits: List<ExitRecord> = emptyList(),
        device: List<Pair<String, String>> = emptyList()
    ) = LogcatAnalyzer.analyze(app, system, exits, emptyList(), device, 0L)

    private val crashLines = listOf(
        "12-09 16:54:00.100  4321  4321 E AndroidRuntime: FATAL EXCEPTION: main",
        "12-09 16:54:00.100  4321  4321 E AndroidRuntime: Process: com.voltcare.app, PID: 4321",
        "12-09 16:54:00.100  4321  4321 E AndroidRuntime: java.lang.IllegalArgumentException: Key \"com.transsion.deskclock\" was already used. " +
            "If you are using LazyColumn/Row please make sure you provide a unique key for each item.",
        "12-09 16:54:00.100  4321  4321 E AndroidRuntime: \tat i0.w.M(SourceFile:171)",
        "12-09 16:54:00.100  4321  4321 E AndroidRuntime: \tat r.n.a(SourceFile:51)",
        "12-09 16:54:00.100  4321  4321 E AndroidRuntime: \tat r.a.invoke(SourceFile:1006)",
        "12-09 16:54:00.100  4321  4321 E AndroidRuntime: \tat androidx.compose.ui.node.a.j(SourceFile:40)",
        "12-09 16:54:00.100  4321  4321 E AndroidRuntime: \tat android.view.Choreographer.doFrame(Choreographer.java:1230)"
    )

    @Test
    fun agregasiForegroundMenghasilkanSatuEntriPerPackage() {
        val result = UsageStatsHelper.sumForegroundMsByPackage(
            listOf("a" to 10L, "b" to 5L, "a" to 7L, "c" to 0L, "b" to -3L)
        )
        assertEquals(mapOf("a" to 17L, "b" to 5L), result)
    }

    @Test
    fun parseThreadtimeMengisiSemuaField() {
        val entry = LogcatAnalyzer.parseLine("12-09 16:54:00.123  1234  1250 W ActivityManager: Killing 4321:com.voltcare.app/u0a321 (adj 0): remove task")
        assertNotNull(entry)
        assertEquals("12-09 16:54:00.123", entry?.timestamp)
        assertEquals(1234, entry?.pid)
        assertEquals(1250, entry?.tid)
        assertEquals(LogLevel.WARN, entry?.level)
        assertEquals("ActivityManager", entry?.tag)
        assertEquals("Killing 4321:com.voltcare.app/u0a321 (adj 0): remove task", entry?.message)
        assertNull(LogcatAnalyzer.parseLine("--------- beginning of main"))
    }

    @Test
    fun crashKeyDuplikatTerdeteksiDenganSaranDanStackObfuscated() {
        val result = analyze(app = crashLines)
        assertEquals(Severity.CRITICAL, result.verdict)
        val crash = result.findings.firstOrNull { it.code == "FATAL_EXCEPTION" }
        assertNotNull(crash)
        assertTrue(crash?.title.orEmpty().contains("was already used"))
        assertTrue(crash?.advice.orEmpty().contains("key", ignoreCase = true))
        assertEquals(1, result.crashBlocks.size)
        assertTrue(result.findings.any { it.code == "STACK_OBFUSCATED" })
    }

    @Test
    fun frameTerlewatDilaporkanDenganNilaiTerburuk() {
        val result = analyze(
            app = listOf(
                "12-09 16:50:00.000  4321  4321 I Choreographer: Skipped 45 frames!  The application may be doing too much work on its main thread.",
                "12-09 16:50:05.000  4321  4321 I Choreographer: Skipped 87 frames!  The application may be doing too much work on its main thread.",
                "12-09 16:50:06.000  4321  4321 I Choreographer: Skipped 12 frames!  The application may be doing too much work on its main thread."
            )
        )
        val jank = result.findings.firstOrNull { it.code == "JANK_FRAMES" }
        assertNotNull(jank)
        assertEquals(2, jank?.count)
        assertTrue(jank?.title.orEmpty().contains("87"))
        assertEquals(Severity.WARNING, result.verdict)
    }

    @Test
    fun killSistemDikelompokkanBerdasarkanAlasan() {
        val result = analyze(
            system = listOf("12-09 16:55:00.000  1000  1500 I am_kill: [0,4321,com.voltcare.app,900,remove task]")
        )
        val kill = result.findings.firstOrNull { it.code == "SYS_KILL" }
        assertNotNull(kill)
        assertTrue(kill?.title.orEmpty().contains("remove task"))
        assertEquals(Severity.WARNING, result.verdict)
    }

    @Test
    fun barisSistemIdentikDenganBarisAplikasiTidakDihitungGanda() {
        val result = analyze(app = crashLines, system = crashLines)
        assertEquals(1, result.findings.first { it.code == "FATAL_EXCEPTION" }.count)
    }

    @Test
    fun prosesDimatikanSaatPentingMenjadiTemuanPerhatian() {
        val exit = ExitRecord(timestampMs = 1_000_000L, pid = 1, reason = 13, description = "oem", importance = 125, rssKb = 1L)
        val result = analyze(exits = listOf(exit))
        assertTrue(result.findings.any { it.code == "EXIT_KILLED_WHILE_IMPORTANT" && it.severity == Severity.WARNING })
    }

    @Test
    fun backgroundRestrictedMenjadiTemuanKritis() {
        val result = analyze(device = listOf(DeviceKey.BG_RESTRICTED to DeviceKey.YES))
        assertEquals(Severity.CRITICAL, result.verdict)
        assertTrue(result.findings.any { it.code == "BG_RESTRICTED" })
    }

    @Test
    fun logBiasaTanpaPolaMenghasilkanVerdictBersih() {
        val result = analyze(app = listOf("12-09 16:50:00.000  4321  4321 D MyTag: hello"))
        assertNull(result.verdict)
        assertTrue(result.findings.isEmpty())
        assertFalse(result.stats.pids.isEmpty())
    }

    @Test
    fun redactorMenyensorRahasiaDanEmail() {
        val masked = LogRedactor.redact("Authorization: Bearer abcdefghijklmnop kontak user@example.com")
        assertFalse(masked.contains("abcdefghijklmnop"))
        assertFalse(masked.contains("user@example.com"))
        assertTrue(masked.contains("***"))
        assertTrue(masked.contains("<email>"))
    }
}

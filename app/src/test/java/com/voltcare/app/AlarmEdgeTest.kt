package com.voltcare.app

import com.voltcare.app.util.AlarmHeartbeat
import com.voltcare.app.util.AlarmTrace
import com.voltcare.app.util.AlertEdgePolicy
import com.voltcare.app.util.LogcatAnalyzer
import com.voltcare.app.util.Severity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tes unit Batch 1.0.25 (murni JVM): keputusan edge-trigger alarm (akar "spam tiap app dibuka") dan temuan rantai alarm.
 */
class AlarmEdgeTest {

    private val minute = 60_000L
    private val hour = 60 * minute
    private val sig = AlertEdgePolicy.signature("PERCENT_BELOW", 80f, false, "ALARM", "1,2,3,4,5,6,7")

    @Test
    fun episodeBaruTanpaStatusDibunyikan() {
        assertTrue(AlertEdgePolicy.shouldFire(null, sig, 1_000L))
    }

    @Test
    fun startProsesBaruSetelahBunyiTidakMengulang() {
        // Status persisten: bunyi 2 mnt lalu, kondisi terakhir teramati 1 mnt lalu -> service dibuat ulang tidak boleh membunyikan lagi.
        val now = 10 * hour
        val state = AlertEdgePolicy.State(sig, firedAtMs = now - 2 * minute, seenAtMs = now - minute)
        assertFalse(AlertEdgePolicy.shouldFire(state, sig, now))
    }

    @Test
    fun kondisiTerusTeramatiTidakPernahDiingatkanUlang() {
        val now = 20 * hour
        val state = AlertEdgePolicy.State(sig, firedAtMs = now - 10 * hour, seenAtMs = now - minute)
        assertFalse(AlertEdgePolicy.shouldFire(state, sig, now))
    }

    @Test
    fun aturanDieditMenjadiEpisodeBaru() {
        val edited = AlertEdgePolicy.signature("PERCENT_BELOW", 90f, false, "ALARM", "1,2,3,4,5,6,7")
        assertNotEquals(sig, edited)
        val state = AlertEdgePolicy.State(sig, firedAtMs = 1_000L, seenAtMs = 2_000L)
        assertTrue(AlertEdgePolicy.shouldFire(state, edited, 3_000L))
    }

    @Test
    fun sidikJariStabilUntukArgumenSama() {
        assertEquals(sig, AlertEdgePolicy.signature("PERCENT_BELOW", 80f, false, "ALARM", "1,2,3,4,5,6,7"))
    }

    @Test
    fun jendelaTakTeramatiBelumLamaDitahanTapiSudahLamaDibunyikanUlang() {
        val now = 30 * hour
        val recent = AlertEdgePolicy.State(sig, firedAtMs = now - hour, seenAtMs = now - 30 * minute)
        assertFalse(AlertEdgePolicy.shouldFire(recent, sig, now))
        val stale = AlertEdgePolicy.State(sig, firedAtMs = now - 7 * hour, seenAtMs = now - 7 * hour)
        assertTrue(AlertEdgePolicy.shouldFire(stale, sig, now))
    }

    @Test
    fun celahRantaiDihitungSetelahSepuluhMenit() {
        assertFalse(AlertEdgePolicy.isChainGap(0L, 5 * hour))
        assertFalse(AlertEdgePolicy.isChainGap(1_000L, 1_000L + 3 * minute))
        assertTrue(AlertEdgePolicy.isChainGap(1_000L, 1_000L + 11 * minute))
    }

    private fun trace(hb: AlarmHeartbeat?) = AlarmTrace(hb, emptyList(), emptyList())

    private fun analyzeAlarm(trace: AlarmTrace?, nowMs: Long) =
        LogcatAnalyzer.analyze(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), nowMs, trace)

    @Test
    fun tanpaDataAlarmTidakAdaTemuanAlarm() {
        assertTrue(analyzeAlarm(null, 0L).findings.none { it.code.startsWith("ALARM_CHAIN") })
    }

    @Test
    fun heartbeatKosongMenjadiInfoBelumAdaData() {
        val f = analyzeAlarm(trace(null), 0L).findings.single { it.code == "ALARM_CHAIN_NO_DATA" }
        assertEquals(Severity.INFO, f.severity)
    }

    @Test
    fun rantaiSehatMenjadiInfoOk() {
        val now = 100 * hour
        val hb = AlarmHeartbeat(ticks = 500, firstMs = now - 20 * hour, lastMs = now - minute, maxGapMs = 0L, maxGapAtMs = 0L, blindGaps = 0)
        val f = analyzeAlarm(trace(hb), now).findings.single { it.code.startsWith("ALARM_CHAIN") }
        assertEquals("ALARM_CHAIN_OK", f.code)
        assertEquals(Severity.INFO, f.severity)
    }

    @Test
    fun rantaiPutusMenjadiTemuanPerhatian() {
        val now = 100 * hour
        val hb = AlarmHeartbeat(ticks = 80, firstMs = now - 20 * hour, lastMs = now - minute, maxGapMs = 9 * hour, maxGapAtMs = now - 5 * hour, blindGaps = 3)
        val result = analyzeAlarm(trace(hb), now)
        val f = result.findings.single { it.code == "ALARM_CHAIN_GAPS" }
        assertEquals(Severity.WARNING, f.severity)
        assertEquals(3, f.count)
        assertEquals(Severity.WARNING, result.verdict)
    }

    @Test
    fun tickTerakhirTerlaluLamaMenjadiMacet() {
        val now = 100 * hour
        val hb = AlarmHeartbeat(ticks = 40, firstMs = now - 20 * hour, lastMs = now - 2 * hour, maxGapMs = 0L, maxGapAtMs = 0L, blindGaps = 0)
        val f = analyzeAlarm(trace(hb), now).findings.single { it.code.startsWith("ALARM_CHAIN") }
        assertEquals("ALARM_CHAIN_STALLED", f.code)
    }
}

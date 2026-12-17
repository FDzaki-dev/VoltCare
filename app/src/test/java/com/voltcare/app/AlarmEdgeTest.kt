package com.voltcare.app

import com.voltcare.app.ui.components.SlideDismissMath
import com.voltcare.app.ui.theme.GlassReadability
import com.voltcare.app.ui.theme.KleinTone
import com.voltcare.app.ui.theme.ReliefFamilies
import com.voltcare.app.ui.theme.ReliefText
import com.voltcare.app.util.AlarmHeartbeat
import com.voltcare.app.util.AlarmTrace
import com.voltcare.app.util.AlertEdgePolicy
import com.voltcare.app.util.LogcatAnalyzer
import com.voltcare.app.util.RingRecord
import com.voltcare.app.util.RingResumePolicy
import com.voltcare.app.util.Severity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test
import java.io.File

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

    // ---- Batch 1.0.112: keputusan melanjutkan dering yang terputus (RingResumePolicy) ----

    private fun ring(loop: Boolean, requestedAgo: Long, started: Boolean, attempts: Int = 1, now: Long = 50 * hour) =
        RingRecord(
            ruleId = 7L, soundUri = null, loop = loop, requestedAtMs = now - requestedAgo,
            startedAtMs = if (started) now - requestedAgo + 1_000L else 0L, attempts = attempts
        )

    @Test
    fun tanpaCatatanTidakDilanjutkan() {
        assertFalse(RingResumePolicy.shouldResume(null, playingNow = false, nowMs = 50 * hour))
    }

    @Test
    fun masihBerbunyiTidakDiulang() {
        assertFalse(RingResumePolicy.shouldResume(ring(loop = true, requestedAgo = minute, started = true), playingNow = true, nowMs = 50 * hour))
    }

    @Test
    fun prosesMatiSebelumSuaraMulaiDilanjutkan() {
        // Klaim episode sudah persisten tetapi suara belum terbukti mulai (startedAt = 0): sekali-putar pun wajib diulang.
        assertTrue(RingResumePolicy.shouldResume(ring(loop = false, requestedAgo = 2 * minute, started = false), playingNow = false, nowMs = 50 * hour))
    }

    @Test
    fun nadaLoopTerputusDilanjutkan() {
        assertTrue(RingResumePolicy.shouldResume(ring(loop = true, requestedAgo = 10 * minute, started = true), playingNow = false, nowMs = 50 * hour))
    }

    @Test
    fun nadaSekaliPutarYangSudahMulaiDianggapSelesaiBukanTerputus() {
        assertFalse(RingResumePolicy.shouldResume(ring(loop = false, requestedAgo = 3 * minute, started = true), playingNow = false, nowMs = 50 * hour))
    }

    @Test
    fun batasWaktuResumeDihormati() {
        val justInside = RingResumePolicy.MAX_RESUME_MS - 1
        assertTrue(RingResumePolicy.shouldResume(ring(loop = true, requestedAgo = justInside, started = true), playingNow = false, nowMs = 50 * hour))
        assertFalse(RingResumePolicy.shouldResume(ring(loop = true, requestedAgo = RingResumePolicy.MAX_RESUME_MS, started = true), playingNow = false, nowMs = 50 * hour))
    }

    @Test
    fun percobaanBerlebihanDihentikan() {
        val last = RingResumePolicy.MAX_ATTEMPTS - 1
        assertTrue(RingResumePolicy.shouldResume(ring(loop = true, requestedAgo = minute, started = false, attempts = last), playingNow = false, nowMs = 50 * hour))
        assertFalse(RingResumePolicy.shouldResume(ring(loop = true, requestedAgo = minute, started = false, attempts = RingResumePolicy.MAX_ATTEMPTS), playingNow = false, nowMs = 50 * hour))
    }

    @Test
    fun jamMundurMembuatCatatanBasiTidakDilanjutkan() {
        val future = RingRecord(7L, null, true, requestedAtMs = 60 * hour, startedAtMs = 0L, attempts = 1)
        assertFalse(RingResumePolicy.shouldResume(future, playingNow = false, nowMs = 50 * hour))
    }

    // Batch 1.0.135: matematika kontrol geser-untuk-matikan (pengganti tombol Matikan Alarm).

    @Test
    fun jarakGeserDikurangiKenopDanInsetDanTakPernahNegatif() {
        assertEquals(300f, SlideDismissMath.travel(trackPx = 400f, thumbPx = 90f, insetPx = 5f), 0.001f)
        assertEquals(0f, SlideDismissMath.travel(trackPx = 50f, thumbPx = 90f, insetPx = 5f), 0.001f)
    }

    @Test
    fun posisiKenopDijepitDiAntaraNolDanJarak() {
        assertEquals(0f, SlideDismissMath.clamp(-25f, 300f), 0.001f)
        assertEquals(120f, SlideDismissMath.clamp(120f, 300f), 0.001f)
        assertEquals(300f, SlideDismissMath.clamp(999f, 300f), 0.001f)
        assertEquals(0f, SlideDismissMath.clamp(40f, -5f), 0.001f)
    }

    @Test
    fun pecahanGeserNolBilaJalurBelumTerukur() {
        assertEquals(0f, SlideDismissMath.fraction(100f, 0f), 0.001f)
        assertEquals(0.5f, SlideDismissMath.fraction(150f, 300f), 0.001f)
        assertEquals(1f, SlideDismissMath.fraction(900f, 300f), 0.001f)
    }

    @Test
    fun alarmHanyaMatiBilaKenopSampaiBatasSengaja() {
        val travel = 300f
        assertFalse(SlideDismissMath.completes(travel * (SlideDismissMath.COMPLETE_FRACTION - 0.01f), travel))
        assertTrue(SlideDismissMath.completes(travel * SlideDismissMath.COMPLETE_FRACTION + 0.5f, travel))
        assertTrue(SlideDismissMath.completes(travel, travel))
        assertFalse(SlideDismissMath.completes(0f, travel))
    }

    @Test
    fun jalurBelumTerukurTidakPernahMematikanAlarm() {
        assertFalse(SlideDismissMath.completes(500f, 0f))
        assertFalse(SlideDismissMath.completes(500f, -10f))
    }

    // Batch 1.0.136: layar alarm tema relief (kontras teks di empat keluarga warna).

    private fun contrast(a: Int, b: Int): Double = GlassReadability.contrast(a, b)

    @Test
    fun wajahLempengAlarmMemuatTeksUtamaDanSekunderDiSemuaKeluargaRelief() {
        for (family in ReliefFamilies.ALL) {
            val face = ReliefAlarmSpec.faceRgb(family.foundation.raised)
            assertTrue("${family.key}: Alabaster di wajah lempeng", contrast(ReliefText.PRIMARY, face) >= 4.5)
            assertTrue("${family.key}: Muted di wajah lempeng", contrast(ReliefText.MUTED, face) >= 4.5)
        }
    }

    @Test
    fun kenopDanJalurGeserTerbacaDiSemuaKeluargaRelief() {
        for (family in ReliefFamilies.ALL) {
            assertTrue("${family.key}: ikon di kenop aksen", contrast(ReliefText.PRIMARY, family.accent.accent) >= 4.5)
            assertTrue("${family.key}: ikon di kenop saat ditarik", contrast(ReliefText.PRIMARY, family.hover) >= 4.5)
            assertTrue("${family.key}: label di jalur cekung", contrast(ReliefText.PRIMARY, family.foundation.recessed) >= 4.5)
        }
    }

    @Test
    fun lencanaAlarmMemuatTeksTerangDiAtasWadahMerah() {
        assertTrue(contrast(KleinTone.ON_ERROR_CONTAINER, KleinTone.ERROR_CONTAINER) >= 4.5)
    }

    @Test
    fun wajahLempengAlarmMerahTipisDiAtasLempengBukanMerahPenuh() {
        for (family in ReliefFamilies.ALL) {
            val raised = family.foundation.raised
            val face = ReliefAlarmSpec.faceRgb(raised)
            val r = { c: Int -> (c shr 16) and 0xFF }
            assertTrue("${family.key}: merah naik", r(face) > r(raised))
            assertTrue("${family.key}: masih gelap (wash <= 14%)", r(face) < r(raised) + 0x28)
        }
    }

    // Batch 1.0.137: layar alarm lebih kecil + task alarm terpisah dari task app.

    @Test
    fun skalaLayarAlarmRingkasDanBerjenjang() {
        assertTrue(AlarmSize.ICON_DP <= 48 && AlarmSize.RELIEF_BLOCK_DP <= 72 && AlarmSize.RELIEF_ICON_DP < AlarmSize.RELIEF_BLOCK_DP)
        assertTrue(AlarmSize.TITLE_SP <= 20 && AlarmSize.RULE_SP < AlarmSize.TITLE_SP && AlarmSize.CAPTION_SP < AlarmSize.RULE_SP)
        assertTrue(AlarmSize.GAP_XS_DP < AlarmSize.GAP_S_DP && AlarmSize.GAP_S_DP < AlarmSize.GAP_M_DP)
        assertTrue(AlarmSize.GAP_M_DP < AlarmSize.GAP_L_DP && AlarmSize.GAP_L_DP < AlarmSize.GAP_XL_DP)
    }

    @Test
    fun alarmActivityBerTaskSendiriAgarTidakMentalKeApp() {
        val module = listOf(File("."), File("app")).firstOrNull { File(it, "src/main/java").isDirectory }
        assumeNotNull(module)
        val manifest = File(module, "src/main/AndroidManifest.xml").readText()
        val block = manifest.substringAfter("android:name=\".AlarmActivity\"").substringBefore("/>")
        assertTrue("AlarmActivity wajib taskAffinity kosong", block.contains("android:taskAffinity=\"\""))
        val code = File(module, "src/main/java/com/voltcare/app/AlarmActivity.kt").readText()
        assertTrue("tutup seluruh task alarm", code.contains("finishAndRemoveTask()"))
    }
}

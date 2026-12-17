package com.voltcare.app

import com.voltcare.app.ui.theme.GlassReadability
import com.voltcare.app.ui.theme.PhosphorDepth
import com.voltcare.app.ui.theme.PhosphorDepthSpec
import com.voltcare.app.ui.theme.PhosphorDepthTier
import com.voltcare.app.ui.theme.PhosphorPanelGeometry
import com.voltcare.app.ui.theme.PhosphorPt
import com.voltcare.app.ui.theme.PhosphorTone
import com.voltcare.app.ui.theme.ReliefFamilies
import com.voltcare.app.ui.theme.ReliefFoundations
import com.voltcare.app.ui.theme.ReliefLadder
import com.voltcare.app.ui.theme.ReliefPush
import com.voltcare.app.ui.theme.ReliefSpec
import com.voltcare.app.ui.theme.ReliefText
import com.voltcare.app.ui.theme.ReliefTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Tes unit Batch 1.0.98 (murni JVM): adaptor Phosphor CRT ke mesin kedalaman BERSAMA (`PhosphorDepth.kt`), FASE 1/2 (belum tersambung ke UI).
 * Mengunci: tangga luminansi anti-kamufase (selisih >= 4 poin), anggaran kontras TINTA FOSFOR, lapis ekstrusi + bingkai tiap jenis permukaan
 * lewat mesin, cekungan, geometri panel (5 titik, searah jarum jam, cermin RTL, kotak kecil), dan pagar sumber: berkas murni, TIDAK menyentuh
 * adaptor/enum/keluarga tema lain, belum dirujuk wiring.
 */
class PhosphorDepthTest {

    private val a = PhosphorDepth.ACCENT
    private val d = PhosphorDepth.FOUNDATION
    private val inkBright = PhosphorTone.INK_BRIGHT
    private val inkPrimary = PhosphorTone.INK_PRIMARY
    private val statusColors = listOf(0x34C759, 0xFF9500, 0xFF3B30, 0x30D158, 0xFF9F0A, 0xFF453A)
    private val densities = listOf(1f, 1.5f, 2f, 2.625f, 3f, 3.5f, 4f)
    private val boxes = listOf(984f to 360f, 360f to 140f, 120f to 48f, 40f to 40f, 24f to 12f, 6f to 6f)

    private fun contrast(x: Int, y: Int): Double = GlassReadability.contrast(x, y)

    private fun surfaces(): List<Int> = listOf(d.raised, d.raisedHigh, d.rim, d.canvas, d.recessed)

    private fun wash(rgb: Int): Int =
        GlassReadability.blend((rgb and 0x00FFFFFF) or (Math.round(ReliefText.WASH * 255f) shl 24), d.raised)

    private fun signedArea(pts: List<PhosphorPt>): Double {
        var s = 0.0
        for (i in pts.indices) {
            val p = pts[i]
            val q = pts[(i + 1) % pts.size]
            s += p.x.toDouble() * q.y - q.x.toDouble() * p.y
        }
        return s / 2.0
    }

    private fun source(name: String): String? {
        val module = listOf(File("."), File("app")).firstOrNull { File(it, "src/main/java").isDirectory } ?: return null
        val file = File(module, "src/main/java/com/voltcare/app/ui/theme/$name")
        return if (file.isFile) file.readText() else null
    }

    // ---- Fondasi ----

    @Test
    fun tanggaLuminansiValidDenganLangkahAntiKamufase() {
        assertTrue("cekung < kanvas < timbul, langkah >= 4 poin", ReliefLadder.isValid(d.cavity, d.recessed, d.canvas, d.raised))
        assertTrue(ReliefLadder.lightness(d.raisedHigh) > ReliefLadder.lightness(d.raised))
        assertTrue("cekung 4-6%", ReliefLadder.lightness(d.recessed) in 4f..6f)
        assertTrue("kanvas 8,5-12%", ReliefLadder.lightness(d.canvas) in 8.5f..12f)
        assertTrue("timbul 13-18%", ReliefLadder.lightness(d.raised) in 13f..18f)
        assertTrue("bayangan pahat paling gelap", ReliefLadder.lightness(d.etchShadow) < ReliefLadder.lightness(d.cavity))
    }

    @Test
    fun fondasiBukanSalinanFondasiTemaLain() {
        val others = ReliefFamilies.ALL.map { it.foundation } + ReliefFoundations.KLEIN
        for (o in others) {
            assertNotEquals(o.canvas, d.canvas)
            assertNotEquals(o.raised, d.raised)
            assertNotEquals(o.rim, d.rim)
            assertNotEquals(o.bevelLight, d.bevelLight)
        }
        assertTrue("aksen khas", ReliefFamilies.ALL.none { it.accent.accent == a.accent })
    }

    @Test
    fun garisPemisahDanBibirTerbacaDiAtasPermukaannya() {
        assertTrue("garis kunci vs kanvas", contrast(d.rim, d.canvas) >= 1.3)
        assertTrue("bibir cahaya vs lempeng", contrast(d.bevelLight, d.raised) >= 1.5)
        assertTrue("dinding ekstrusi vs kanvas", contrast(d.wall, d.canvas) >= 1.1)
        assertEquals("garis kunci = garis kuat panduan", PhosphorTone.BORDER_STRONG, d.rim)
        assertEquals("bibir aksen = fosfor panduan", PhosphorTone.ACCENT_PHOSPHOR, a.rim)
    }

    // ---- Anggaran kontras tinta fosfor ----

    @Test
    fun tintaFosforTerbacaDiSemuaPermukaanFondasi() {
        for (s in surfaces()) {
            assertTrue("tinta terang di %06X".format(s), contrast(inkBright, s) >= 4.5)
            assertTrue("tinta utama di %06X".format(s), contrast(inkPrimary, s) >= 4.5)
        }
    }

    @Test
    fun blokAksenMemuatTintaTerangAaDanTintaUtamaTigaBanding() {
        assertTrue(contrast(inkBright, a.accent) >= 4.5)
        assertTrue(contrast(inkPrimary, a.accent) >= 3.0)
    }

    @Test
    fun dindingAksenMemuatTintaAa() {
        assertTrue(contrast(inkBright, a.wall) >= 4.5)
        assertTrue(contrast(inkPrimary, a.wall) >= 4.5)
    }

    @Test
    fun blokAksenTerbedaDariLempengBayanganDanBibir() {
        assertTrue(contrast(a.accent, d.raised) >= 1.4)
        assertTrue(contrast(a.accent, a.wall) >= 1.3)
        assertTrue(contrast(a.rim, a.accent) >= 1.5)
        assertTrue(contrast(a.wall, d.canvas) >= 1.05)
        assertTrue("urutan luminansi dinding < blok < bibir", contrast(a.wall, d.cavity) < contrast(a.accent, d.cavity) && contrast(a.accent, d.cavity) < contrast(a.rim, d.cavity))
    }

    @Test
    fun aksenFosforTerbacaDiAtasPermukaanDanMemuatTeksGelap() {
        for (s in surfaces()) assertTrue("fosfor di atas %06X".format(s), contrast(a.rim, s) >= 4.5)
        assertTrue("teks gelap di atas fosfor", contrast(d.cavity, a.rim) >= 4.5)
    }

    @Test
    fun washAksenMenjagaTintaDiKartuSorotan() {
        for (rgb in listOf(a.rim) + statusColors) {
            val w = wash(rgb)
            assertTrue("tinta utama di wash %06X".format(rgb), contrast(inkPrimary, w) >= 4.5)
            assertTrue("tinta terang di wash %06X".format(rgb), contrast(inkBright, w) >= 4.5)
        }
    }

    // ---- Jenis permukaan lewat mesin ----

    @Test
    fun tiapJenisPermukaanMemetakanKeJenisMesinDanMemakaiWarnaPhosphor() {
        assertEquals(ReliefTier.SLAB, PhosphorDepthTier.PANEL.relief)
        assertEquals(ReliefTier.ACCENT_SLAB, PhosphorDepthTier.HERO.relief)
        assertEquals(ReliefTier.PUSH, PhosphorDepthTier.NAV.relief)
        assertEquals(ReliefTier.ACCENT_PUSH, PhosphorDepthTier.ACTION.relief)
        assertEquals(PhosphorDepthTier.entries.size, PhosphorDepthTier.entries.map { it.relief }.toSet().size)
        for (tier in PhosphorDepthTier.entries) {
            val bands = tier.bands()
            assertEquals("${tier.name} dua lapis", 2, bands.size)
            assertEquals("${tier.name} kunci terjauh", tier.relief.extrudeDp, bands[0].offsetDp, 0f)
            assertEquals("${tier.name} kunci = garis kunci fondasi", d.rim, bands[0].rgb)
            assertEquals("${tier.name} dinding", tier.relief.extrudeDp - ReliefSpec.RIM_LOCK_DP, bands[1].offsetDp, 0f)
            assertEquals("${tier.name} warna dinding", if (tier.relief.accentWalls) a.wall else d.wall, bands[1].rgb)
            val frame = tier.frame()
            assertEquals(ReliefSpec.BEVEL_LIT_DP, frame.litDp, 0f)
            assertEquals(ReliefSpec.BEVEL_DARK_DP, frame.darkDp, 0f)
            assertEquals("${tier.name} bibir terang", if (tier.relief.accentWalls) a.rim else d.bevelLight, frame.litRgb)
            assertEquals("${tier.name} sisi gelap", if (tier.relief.accentWalls) a.wall else d.cavity, frame.darkRgb)
        }
    }

    @Test
    fun cekunganNetralMemakaiFondasiDanCekunganAksenMemakaiMesin() {
        val r = PhosphorDepth.recess()
        assertEquals(d.cavity, r.darkRgb)
        assertEquals(ReliefSpec.RECESS_BORDER_DARK_DP + ReliefSpec.RECESS_INSET_DP, r.darkDp, 0f)
        assertEquals(d.rim, r.rimRgb)
        assertEquals(ReliefSpec.RECESS_BORDER_RIM_DP, r.rimDp, 0f)
        val acc = PhosphorDepth.accentRecess()
        assertEquals(a.wall, acc.darkRgb)
        assertEquals(a.rim, acc.rimRgb)
    }

    @Test
    fun tombolTaktilMemakaiKeadaanMesin() {
        val up = ReliefPush.state(false)
        val down = ReliefPush.state(true)
        assertEquals(ReliefSpec.PUSH_EXTRUDE_DP, up.extrudeDp, 0f)
        assertFalse(up.recessed)
        assertEquals(ReliefSpec.PRESS_TRAVEL_DP, down.translateDp, 0f)
        assertTrue(down.recessed)
        assertEquals("tinggi ekstrusi tombol aksi = jarak tekan", PhosphorDepthTier.ACTION.relief.extrudeDp, ReliefSpec.PRESS_TRAVEL_DP, 0f)
    }

    // ---- Geometri panel ----

    @Test
    fun panelLimaTitikDiDalamKotakSearahJarumJamDanCerminRtl() {
        for ((bw, bh) in boxes) {
            for (density in densities) {
                val tag = "${bw}x$bh d$density"
                val pts = PhosphorPanelGeometry.polygon(bw, bh, density, rtl = false)
                assertEquals(tag, 5, pts.size)
                assertTrue("$tag di luar kotak", pts.all { it.x in 0f..bw && it.y in 0f..bh })
                assertTrue("$tag harus searah jarum jam", signedArea(pts) > 0.0)
                for (i in pts.indices) {
                    val p = pts[i]
                    val q = pts[(i + 1) % pts.size]
                    assertFalse("$tag titik kembar di $i", p.x == q.x && p.y == q.y)
                }
                val ratio = signedArea(pts) / (bw.toDouble() * bh)
                assertTrue("$tag luas $ratio", ratio > 0.8 && ratio < 1.0)
                val mirrored = PhosphorPanelGeometry.polygon(bw, bh, density, rtl = true)
                assertTrue("$tag cermin berbalik arah (berlawanan jarum jam)", signedArea(mirrored) < 0.0)
                assertEquals("$tag luas cermin", signedArea(pts), -signedArea(mirrored), 0.001 * signedArea(pts) + 0.001)
                assertEquals("$tag titik pertama dicermin", bw - pts[0].x, mirrored[0].x, 0.001f)
            }
        }
    }

    @Test
    fun potonganPanelKecilDanDijepitDiKotakMungil() {
        val big = PhosphorPanelGeometry.polygon(984f, 360f, 3f, false)
        assertEquals("potongan = dp spesifikasi x unit", PhosphorDepthSpec.PANEL_SNIP_DP * 3f, big[0].x, 0.001f)
        assertEquals(big[0].x, big[4].y, 0.001f)
        val tiny = PhosphorPanelGeometry.polygon(10f, 10f, 4f, false)
        assertEquals("dijepit 40% sisi terpendek", 10f * PhosphorDepthSpec.MAX_SNIP_FRACTION, tiny[0].x, 0.001f)
    }

    @Test
    fun kotakTakSahMenghasilkanDaftarKosong() {
        assertTrue(PhosphorPanelGeometry.polygon(0f, 100f, 3f, false).isEmpty())
        assertTrue(PhosphorPanelGeometry.polygon(100f, 0f, 3f, false).isEmpty())
        assertTrue(PhosphorPanelGeometry.polygon(100f, 100f, 0f, false).isEmpty())
        assertTrue(PhosphorPanelGeometry.polygon(-1f, 100f, 3f, false).isEmpty())
    }

    // ---- Pagar sumber ----

    @Test
    fun berkasMurniMandiriDanBelumTersambungKeUi() {
        val src = source("PhosphorDepth.kt") ?: return
        assertFalse("tanpa Compose", src.contains("import androidx.compose"))
        assertFalse("tanpa android.graphics", src.contains("import android.graphics"))
        for (forbidden in listOf("Klein", "ReliefFamil", "ReliefSilhouette", "ReliefMotif", "ReliefOrnament", "ReliefBackdropLayout")) {
            assertFalse("PhosphorDepth.kt tak boleh menyentuh $forbidden (mesin bersama dipakai langsung, bukan lewat tema lain)", src.contains(forbidden))
        }
        for (name in listOf("ReliefThemes.kt", "KleinTheme.kt", "KleinRelief.kt")) {
            val other = source(name) ?: continue
            assertFalse("$name tak merujuk adaptor Phosphor", other.contains("PhosphorDepth") || other.contains("PhosphorPanel"))
        }
        val wiring = source("PhosphorWiring.kt") ?: return
        assertTrue("wiring Phosphor memakai adaptor mesin sendiri (fase 2 sudah tersambung sejak Batch 1.0.99)", wiring.contains("PhosphorDepthTier"))
        for (forbidden in listOf("ReliefFamil", "kleinSlab", "drawKlein", "KleinWiring")) {
            assertFalse("PhosphorWiring.kt tak boleh memakai $forbidden (pelukis mesin milik Phosphor sendiri)", wiring.contains(forbidden))
        }
    }

    // ---- Keterlihatan kedalaman di atas kanvas layar sebenarnya (Batch 1.0.100) ----

    @Test
    fun dindingEkstrusiTerlihatDiAtasKanvasLayarDanWajahPanel() {
        assertEquals("dinding = konstanta adaptor", PhosphorDepth.WALL_RGB, d.wall)
        assertTrue("dinding vs kanvas layar (token panduan)", contrast(d.wall, PhosphorTone.BG_CANVAS) >= 1.4)
        assertTrue("dinding vs wajah panel", contrast(d.wall, PhosphorTone.BG_SURFACE) >= 1.3)
        assertTrue("dinding vs sisi gelap bingkai", contrast(d.wall, d.cavity) >= 1.4)
        assertTrue("dinding lebih terang dari kanvas layar", ReliefLadder.lightness(d.wall) > ReliefLadder.lightness(PhosphorTone.BG_CANVAS) + 4f)
        assertTrue("garis kunci tetap lebih terang dari dinding", ReliefLadder.lightness(d.rim) > ReliefLadder.lightness(d.wall))
        assertTrue("dinding aksen vs kanvas layar", contrast(a.wall, PhosphorTone.BG_CANVAS) >= 1.4)
    }

    @Test
    fun tinggiEkstrusiTiapJenisTerbacaDiAtasKanvasLayar() {
        for (tier in PhosphorDepthTier.entries) {
            val bands = tier.bands()
            val wall = bands[1].rgb
            assertTrue("${tier.name} dinding vs kanvas layar", contrast(wall, PhosphorTone.BG_CANVAS) >= 1.4)
            assertTrue("${tier.name} kunci vs kanvas layar", contrast(bands[0].rgb, PhosphorTone.BG_CANVAS) >= 1.5)
            assertTrue("${tier.name} ketebalan >= 3 dp", tier.relief.extrudeDp >= ReliefSpec.PUSH_EXTRUDE_DP)
        }
    }
}

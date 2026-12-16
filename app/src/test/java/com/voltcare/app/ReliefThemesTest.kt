package com.voltcare.app

import com.voltcare.app.ui.theme.GlassReadability
import com.voltcare.app.ui.theme.KleinMarkKind
import com.voltcare.app.ui.theme.KleinVariety
import com.voltcare.app.ui.theme.ReliefFamilies
import com.voltcare.app.ui.theme.ReliefFamily
import com.voltcare.app.ui.theme.ReliefFoundation
import com.voltcare.app.ui.theme.ReliefFoundations
import com.voltcare.app.ui.theme.ReliefLadder
import com.voltcare.app.ui.theme.ReliefMotif
import com.voltcare.app.ui.theme.ReliefMotifGeometry
import com.voltcare.app.ui.theme.ReliefOrnament
import com.voltcare.app.ui.theme.ReliefSilhouette
import com.voltcare.app.ui.theme.ReliefText
import com.voltcare.app.ui.theme.ReliefTier
import com.voltcare.app.ui.theme.ReliefTone
import com.voltcare.app.ui.theme.kleinMarkKinds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Tes unit Batch 1.0.83 (murni JVM): keluarga warna tema relief (`ReliefThemes.kt`) untuk mesin kedalaman bersama. Mengunci anggaran
 * kontras tiap tema (Klein, Burgundy, Emerald, Monokrom), urutan luminansi turunan aksen, rampa sumur, metadata unik. Batch 1.0.85: tiap tema
 * punya fondasi netral ([ReliefFoundation]) dan siluet ([ReliefSilhouette]) sendiri; rumus kedalaman mesin tetap satu, hanya warna netral dan
 * bentuk yang diparameterkan.
 */
class ReliefThemesTest {

    private val legacyKeys = listOf("classic", "glass_burgundy", "cosmic_orange")
    private val alabaster = ReliefText.PRIMARY
    private val muted = ReliefText.MUTED
    private val statusColors = listOf(0x34C759, 0xFF9500, 0xFF3B30, 0x30D158, 0xFF9F0A, 0xFF453A) // VcGreen/Amber/Red (terang + gelap)

    private fun contrast(a: Int, b: Int): Double = GlassReadability.contrast(a, b)

    /** Wash aksen 14% di atas lempeng timbul keluarga [f] (wajah kartu sorotan). */
    private fun wash(rgb: Int, f: ReliefFamily): Int =
        GlassReadability.blend((rgb and 0x00FFFFFF) or (Math.round(ReliefText.WASH * 255f) shl 24), f.foundation.raised)

    /** Semua permukaan netral tempat teks bisa jatuh: lempeng, dialog/menu, rim, kanvas, cekung. */
    private fun surfaces(f: ReliefFamily): List<Int> =
        with(f.foundation) { listOf(raised, raisedHigh, rim, canvas, recessed) }

    private fun forEachFamily(check: (ReliefFamily) -> Unit) {
        for (family in ReliefFamilies.ALL) {
            try {
                check(family)
            } catch (e: AssertionError) {
                throw AssertionError("[${family.key}] ${e.message}", e)
            }
        }
    }

    private fun source(name: String): String? {
        val module = listOf(File("."), File("app")).firstOrNull { File(it, "src/main/java").isDirectory } ?: return null
        val file = File(module, "src/main/java/com/voltcare/app/ui/theme/$name")
        return if (file.isFile) file.readText() else null
    }

    // ---- Metadata ----

    @Test
    fun empatKeluargaDenganKunciUnikDanKleinPertama() {
        assertEquals(4, ReliefFamilies.ALL.size)
        assertEquals("klein", ReliefFamilies.ALL.first().key)
        assertEquals(ReliefFamilies.ALL.size, ReliefFamilies.ALL.map { it.key }.toSet().size)
        assertEquals(ReliefFamilies.ALL.size, ReliefFamilies.ALL.map { it.label }.toSet().size)
        forEachFamily { f ->
            assertFalse("kunci tak boleh menabrak tema lama", f.key in legacyKeys)
            assertTrue(f.key.isNotBlank() && f.label.isNotBlank() && f.tagline.isNotBlank())
        }
    }

    @Test
    fun cariKeluargaLewatKunciAmanUntukKunciAsing() {
        for (f in ReliefFamilies.ALL) assertEquals(f, ReliefFamilies.byKey(f.key))
        assertNull(ReliefFamilies.byKey(null))
        assertNull(ReliefFamilies.byKey(""))
        for (k in legacyKeys) assertNull(ReliefFamilies.byKey(k))
    }

    @Test
    fun kotakPratinjauTigaWarnaOpakDanBedaAntarTema() {
        forEachFamily { f ->
            assertEquals(3, f.swatchArgb.size)
            assertTrue(f.swatchArgb.all { (it ushr 24) == 0xFFL })
            assertEquals(0xFF000000L or f.accent.accent.toLong(), f.swatchArgb[0])
            assertEquals(0xFF000000L or alabaster.toLong(), f.swatchArgb[1])
            assertEquals(0xFF000000L or f.secondary.toLong(), f.swatchArgb[2])
        }
        assertEquals(ReliefFamilies.ALL.size, ReliefFamilies.ALL.map { it.swatchArgb[0] }.toSet().size)
        assertEquals(ReliefFamilies.ALL.size, ReliefFamilies.ALL.map { it.accent.accent }.toSet().size)
        assertEquals(ReliefFamilies.ALL.size, ReliefFamilies.ALL.map { it.secondary }.toSet().size)
    }

    @Test
    fun kleinSamaPersisDenganNilaiKleinLama() {
        val k = ReliefFamilies.KLEIN
        assertEquals(0x1B3B96, k.accent.accent)
        assertEquals(0x102463, k.accent.wall)
        assertEquals(0x4C72D6, k.accent.rim)
        assertEquals(0x254AB5, k.hover)
        assertEquals(0x0E2059, k.inset)
        assertEquals(0x0C1B4D, k.border)
        assertEquals(0x0F2361, k.etch)
        assertEquals(0x081338, k.etchDark)
        assertEquals(0x67B7DC, k.secondary)
        assertEquals(listOf(0x102463, 0x0E2059, 0x0C1B4D, 0x0A1640, 0x08112F, 0x060B1B, 0x050608), k.wellRamp)
    }

    // ---- Urutan luminansi & rampa ----

    @Test
    fun turunanAksenBerurutanDariGelapKeTerang() {
        forEachFamily { f ->
            val cavity = f.foundation.cavity
            val order = listOf(f.border, f.inset, f.etch, f.accent.wall, f.accent.accent, f.hover, f.accent.rim)
            val lum = order.map { contrast(it, cavity) }
            for (i in 0 until lum.size - 1) {
                assertTrue("urutan luminansi turunan aksen indeks $i", lum[i] < lum[i + 1])
            }
            assertTrue("etchDark lebih gelap dari border", contrast(f.etchDark, cavity) < contrast(f.border, cavity))
        }
    }

    @Test
    fun rampaSumurTujuhNadaMenurunDariDindingKeRongga() {
        forEachFamily { f ->
            assertEquals(7, f.wellRamp.size)
            assertEquals(f.accent.wall, f.wellRamp.first())
            assertEquals(f.inset, f.wellRamp[1])
            assertEquals(f.border, f.wellRamp[2])
            assertEquals("ujung rampa = rongga terdalam fondasi keluarga", f.foundation.cavity, f.wellRamp.last())
            val lum = f.wellRamp.map { contrast(it, f.foundation.cavity) }
            for (i in 0 until lum.size - 1) assertTrue("rampa menurun pada indeks $i", lum[i] > lum[i + 1])
        }
    }

    // ---- Anggaran kontras ----

    @Test
    fun blokAksenMemuatTeksUtamaAaDanTeksSekunderTigaBanding() {
        forEachFamily { f ->
            assertTrue("alabaster di blok aksen", contrast(alabaster, f.accent.accent) >= 4.5)
            assertTrue("muted di blok aksen", contrast(muted, f.accent.accent) >= 3.0)
            assertTrue("alabaster di blok aksen saat disorot", contrast(alabaster, f.hover) >= 4.5)
        }
    }

    @Test
    fun dindingAksenMemuatTeksSekunderAaPadaSemuaNadaSumur() {
        forEachFamily { f ->
            assertTrue("muted di dinding aksen", contrast(muted, f.accent.wall) >= 4.5)
            assertTrue("alabaster di dinding aksen", contrast(alabaster, f.accent.wall) >= 4.5)
            for (tone in f.wellRamp) assertTrue("muted di nada sumur", contrast(muted, tone) >= 4.5)
        }
    }

    @Test
    fun aksenSekunderTerbacaAaDiAtasSemuaPermukaanDanMemuatTeksGelap() {
        forEachFamily { f ->
            for (s in surfaces(f)) assertTrue("aksen sekunder di atas %06X".format(s), contrast(f.secondary, s) >= 4.5)
            assertTrue("teks gelap di atas aksen sekunder (onPrimary)", contrast(f.foundation.cavity, f.secondary) >= 4.5)
        }
    }

    @Test
    fun washAksenPadaKartuSorotanMenjagaTeksSekunderDanUtama() {
        forEachFamily { f ->
            for (rgb in listOf(f.secondary, f.accent.rim) + statusColors) {
                val w = wash(rgb, f)
                assertTrue("muted di wash %06X".format(rgb), contrast(muted, w) >= 4.5)
                assertTrue("alabaster di wash %06X".format(rgb), contrast(alabaster, w) >= 4.5)
            }
        }
    }

    @Test
    fun blokAksenTerbedaDariLempengBayanganDanBibir() {
        forEachFamily { f ->
            assertTrue("blok vs lempeng", contrast(f.accent.accent, f.foundation.raised) >= 1.4)
            assertTrue("blok vs dinding aksen", contrast(f.accent.accent, f.accent.wall) >= 1.3)
            assertTrue("bibir vs blok", contrast(f.accent.rim, f.accent.accent) >= 1.5)
            assertTrue("sorot vs blok", contrast(f.hover, f.accent.accent) >= 1.15)
            assertTrue("dinding aksen vs kanvas", contrast(f.accent.wall, f.foundation.canvas) >= 1.05)
        }
    }

    // ---- Fondasi netral per tema (Batch 1.0.85) ----

    @Test
    fun fondasiKleinSamaPersisDenganKonstantaMesin() {
        val k = ReliefFamilies.KLEIN.foundation
        assertEquals(ReliefTone.CAVITY_DEEP, k.cavity)
        assertEquals(ReliefTone.RECESSED_BG, k.recessed)
        assertEquals(ReliefTone.CANVAS_BG, k.canvas)
        assertEquals(ReliefTone.RAISED_BG, k.raised)
        assertEquals(ReliefText.SURFACE_HIGH, k.raisedHigh)
        assertEquals(ReliefTone.BEVEL_LIGHT, k.bevelLight)
        assertEquals(ReliefTone.RIM_SEPARATOR, k.rim)
        assertEquals(ReliefTone.EXTRUDE_WALL, k.wall)
        assertEquals(ReliefTone.ETCH_SHADOW, k.etchShadow)
        assertTrue(ReliefFamilies.KLEIN.foundation === ReliefFoundations.KLEIN)
        assertEquals(ReliefSilhouette.KLEIN_BITE, ReliefFamilies.KLEIN.silhouette)
    }

    @Test
    fun tanggaLuminansiTiapFondasiValidDenganLangkahAntiKamufase() {
        forEachFamily { f ->
            val d = f.foundation
            assertTrue("tangga cekung < kanvas < timbul", ReliefLadder.isValid(d.cavity, d.recessed, d.canvas, d.raised))
            assertTrue("rongga terdalam paling gelap", ReliefLadder.lightness(d.cavity) < ReliefLadder.lightness(d.recessed))
            assertTrue("dialog di atas lempeng", ReliefLadder.lightness(d.raisedHigh) > ReliefLadder.lightness(d.raised))
            assertTrue("cekung 4-6%", ReliefLadder.lightness(d.recessed) in 4f..6f)
            assertTrue("kanvas 8,5-12%", ReliefLadder.lightness(d.canvas) in 8.5f..12f)
            assertTrue("timbul 13-18%", ReliefLadder.lightness(d.raised) in 13f..18f)
        }
        val k = ReliefFamilies.KLEIN.foundation
        assertTrue("Klein tetap di pita anjuran spesifikasi", ReliefLadder.inSpecBands(k.recessed, k.canvas, k.raised))
    }

    @Test
    fun fondasiTerbedaAntarTemaDanBukanSalinanKlein() {
        val all = ReliefFamilies.ALL
        assertEquals(all.size, all.map { it.foundation.canvas }.toSet().size)
        assertEquals(all.size, all.map { it.foundation.raised }.toSet().size)
        assertEquals(all.size, all.map { it.foundation.rim }.toSet().size)
        assertEquals(all.size, all.map { it.foundation.bevelLight }.toSet().size)
        assertEquals("siluet unik per tema", all.size, all.map { it.silhouette }.toSet().size)
        for (f in all.drop(1)) {
            assertNotEquals("[${f.key}] kanvas bukan kanvas Klein", ReliefFoundations.KLEIN.canvas, f.foundation.canvas)
            assertNotEquals("[${f.key}] siluet bukan siluet Klein", ReliefSilhouette.KLEIN_BITE, f.silhouette)
        }
    }

    @Test
    fun teksUtamaDanSekunderTerbacaDiSemuaPermukaanFondasi() {
        forEachFamily { f ->
            for (s in surfaces(f)) {
                assertTrue("alabaster di %06X".format(s), contrast(alabaster, s) >= 4.5)
                assertTrue("muted di %06X".format(s), contrast(muted, s) >= 4.5)
            }
        }
    }

    @Test
    fun garisPemisahDanBibirFondasiTerbacaDiAtasPermukaannya() {
        forEachFamily { f ->
            val d = f.foundation
            assertTrue("garis kunci vs kanvas", contrast(d.rim, d.canvas) >= 1.3)
            assertTrue("bibir cahaya vs lempeng", contrast(d.bevelLight, d.raised) >= 1.5)
            assertTrue("dinding ekstrusi vs kanvas", contrast(d.wall, d.canvas) >= 1.1)
            assertTrue("bayangan pahat paling gelap", ReliefLadder.lightness(d.etchShadow) < ReliefLadder.lightness(d.cavity))
        }
    }

    // ---- Tata letak latar dan ornamen per tema (Batch 1.0.86) ----

    @Test
    fun tataLetakLatarKleinSamaDenganKonstantaLamaDanTiapTemaBerbeda() {
        val k = ReliefFamilies.KLEIN.backdrop
        assertEquals(0.42f, k.wellHeightFraction, 0f)
        assertEquals(0.70f, k.vanishX, 0f)
        assertEquals(0.40f, k.vanishY, 0f)
        assertEquals(96f, k.gridDp, 0f)
        assertEquals(2, k.shards.size)
        assertEquals(listOf(-0.04f to 0.60f, 0.04f to 0.585f, 0.03f to 0.675f, -0.04f to 0.70f), k.shards[0])
        assertEquals(listOf(1.04f to 0.33f, 0.96f to 0.32f, 0.97f to 0.41f, 1.04f to 0.435f), k.shards[1])
        val all = ReliefFamilies.ALL
        assertEquals(all.size, all.map { it.backdrop.wellHeightFraction }.toSet().size)
        assertEquals(all.size, all.map { it.backdrop.vanishX }.toSet().size)
        assertEquals(all.size, all.map { it.backdrop.gridDp }.toSet().size)
        assertEquals(all.size, all.map { it.backdrop.shards }.toSet().size)
    }

    @Test
    fun tataLetakLatarMenjagaKontenDiTengahLayar() {
        forEachFamily { f ->
            val b = f.backdrop
            assertTrue("[${f.key}] tinggi sumur", b.wellHeightFraction in 0.28f..0.50f)
            assertTrue("[${f.key}] titik lenyap X", b.vanishX in 0.20f..0.90f)
            assertTrue("[${f.key}] titik lenyap Y", b.vanishY in 0.30f..0.60f)
            assertTrue("[${f.key}] jarak silang", b.gridDp in 72f..120f)
            assertTrue("[${f.key}] ada pecahan", b.shards.isNotEmpty())
            for (shard in b.shards) {
                assertEquals(4, shard.size)
                assertTrue("[${f.key}] pecahan hanya di talang tepi", shard.all { it.first <= 0.045f || it.first >= 0.955f })
                assertTrue("[${f.key}] pecahan di dalam tinggi layar", shard.all { it.second in 0f..1f })
            }
        }
    }

    @Test
    fun himpunanOrnamenKleinSemuaDanTemaLainTerpilihSertaMemuatJenisKartuKecil() {
        assertEquals(ReliefOrnament.SHARED, ReliefFamilies.KLEIN.ornaments)
        val small = setOf(ReliefOrnament.COFFER, ReliefOrnament.HALFTONE, ReliefOrnament.ETCH)
        for (f in ReliefFamilies.ALL.drop(1)) {
            assertTrue("[${f.key}] 3-6 jenis", f.ornaments.size in 3..6)
            assertTrue("[${f.key}] harus memuat jenis kartu pendek", f.ornaments.any { it in small })
        }
        assertEquals(ReliefFamilies.ALL.size, ReliefFamilies.ALL.map { it.ornaments }.toSet().size)
    }

    // ---- Dekorasi mandiri per tema (Batch 1.0.87, FASE 1/2) ----

    private val phoneW = 1080f
    private val phoneH = 2400f
    private val phoneUnit = 2.625f

    @Test
    fun jenisOrnamenKhasDimilikiSatuTemaSajaDanKleinTetapTujuhBersama() {
        val exclusive = ReliefOrnament.entries.toSet() - ReliefOrnament.SHARED
        assertEquals(setOf(ReliefOrnament.DECO_FAN, ReliefOrnament.FACET_GEM, ReliefOrnament.RIVET_PLATE), exclusive)
        assertEquals(exclusive, KleinMarkKind.entries.filter { it.exclusive }.map { ReliefOrnament.valueOf(it.name) }.toSet())
        assertTrue("Klein tak memuat jenis khas", ReliefFamilies.KLEIN.ornaments.none { it in exclusive })
        for (kind in exclusive) {
            assertEquals("[$kind] tepat satu tema", 1, ReliefFamilies.ALL.count { kind in it.ornaments })
        }
        assertTrue(ReliefFamilies.BURGUNDY.ornaments.contains(ReliefOrnament.DECO_FAN))
        assertTrue(ReliefFamilies.EMERALD.ornaments.contains(ReliefOrnament.FACET_GEM))
        assertTrue(ReliefFamilies.MONOCHROME.ornaments.contains(ReliefOrnament.RIVET_PLATE))
    }

    @Test
    fun pemilihBawaanTakPernahMemilihJenisKhasDanTemaMemilikinyaDiDalamWajah() {
        for (seed in 0 until 400) {
            assertTrue("bawaan (Klein) tanpa jenis khas", KleinVariety.pick(seed, 984f, 360f, 3f).none { it.kind.exclusive })
        }
        for (f in ReliefFamilies.ALL.drop(1)) {
            val allowed = kleinMarkKinds(f)!!
            val own = allowed.filter { it.exclusive }
            assertEquals("[${f.key}] satu jenis khas", 1, own.size)
            val marks = (0 until 400).flatMap { KleinVariety.pick(it, 984f, 360f, 3f, allowed) }
            assertTrue("[${f.key}] jenis khas terpakai", marks.any { it.kind == own.single() })
            assertTrue("[${f.key}] semua ornamen di dalam wajah", marks.all {
                it.rect.left >= 0f && it.rect.top >= 0f && it.rect.right <= 984f && it.rect.bottom <= 360f
            })
        }
    }

    @Test
    fun motifLatarUnikPerTemaDanBerisiGeometri() {
        assertEquals(ReliefFamilies.ALL.size, ReliefFamilies.ALL.map { it.motif }.toSet().size)
        assertEquals(ReliefMotif.entries.filter { it != ReliefMotif.NONE }.toSet(), ReliefFamilies.ALL.map { it.motif }.toSet())
        forEachFamily { f ->
            val m = ReliefMotifGeometry.build(f.motif, phoneW, phoneH, phoneUnit, f.backdrop)
            assertTrue("ada garis atau titik", m.lines.isNotEmpty() || m.dots.isNotEmpty())
            val again = ReliefMotifGeometry.build(f.motif, phoneW, phoneH, phoneUnit, f.backdrop)
            assertEquals(m.lines.map { it.a.x to it.b.y }, again.lines.map { it.a.x to it.b.y })
            assertEquals(m.rings.size, again.rings.size)
            assertEquals(m.dots.size, again.dots.size)
            val slack = 2f * ReliefMotifGeometry.TRUSS_PERIOD_DP * phoneUnit
            for (l in m.lines) {
                for (pt in listOf(l.a, l.b)) {
                    assertTrue("x di dalam layar", pt.x in -1f..(phoneW + 1f))
                    assertTrue("y di dalam layar", pt.y in -1f..(phoneH + slack))
                }
            }
            assertTrue("cincin di dalam layar", m.rings.all { it.x in 0f..phoneW && it.y in 0f..phoneH })
            assertTrue("titik di dalam layar", m.dots.all { it.x in 0f..phoneW && it.y in 0f..phoneH })
        }
    }

    @Test
    fun motifTalangTidakPernahDiBawahTeks() {
        val gutter = 16f * phoneUnit
        for (motif in listOf(ReliefMotif.CHEVRON_SPINE, ReliefMotif.FACET_CHAIN, ReliefMotif.RULER_BOLT)) {
            val f = ReliefFamilies.ALL.first { it.motif == motif }
            val m = ReliefMotifGeometry.build(motif, phoneW, phoneH, phoneUnit, f.backdrop)
            val inGutter = { x: Float -> x <= gutter || x >= phoneW - gutter }
            val gutterLines = m.lines.filter { inGutter(it.a.x) && inGutter(it.b.x) }
            assertTrue("[$motif] ada garis talang", gutterLines.isNotEmpty())
            assertTrue("[$motif] titik hanya di talang", m.dots.all { inGutter(it.x) })
        }
        val rulerFamily = ReliefFamilies.MONOCHROME
        val ruler = ReliefMotifGeometry.build(ReliefMotif.RULER_BOLT, phoneW, phoneH, phoneUnit, rulerFamily.backdrop)
        assertTrue("penggaris + paku seluruhnya di talang", ruler.lines.all { it.a.x <= gutter && it.b.x <= gutter } && ruler.dots.isNotEmpty())
    }

    @Test
    fun motifLatarDegeneratKosongDanPusatSelTerbatasLayar() {
        for (f in ReliefFamilies.ALL) {
            assertTrue(ReliefMotifGeometry.build(f.motif, 0f, phoneH, phoneUnit, f.backdrop).let { it.lines.isEmpty() && it.dots.isEmpty() && it.rings.isEmpty() })
            assertTrue(ReliefMotifGeometry.build(f.motif, phoneW, 0f, phoneUnit, f.backdrop).let { it.lines.isEmpty() && it.dots.isEmpty() && it.rings.isEmpty() })
            assertTrue(ReliefMotifGeometry.build(f.motif, phoneW, phoneH, 0f, f.backdrop).let { it.lines.isEmpty() && it.dots.isEmpty() && it.rings.isEmpty() })
            val all = ReliefMotifGeometry.cellCenters(phoneW, phoneH, phoneUnit, f.backdrop, checker = false)
            val half = ReliefMotifGeometry.cellCenters(phoneW, phoneH, phoneUnit, f.backdrop, checker = true)
            assertTrue("[${f.key}] selang-seling lebih sedikit", half.size < all.size && half.isNotEmpty())
            assertTrue("[${f.key}] pusat sel di dalam layar", all.all { it.x < phoneW && it.y < phoneH })
        }
    }

    @Test
    fun motifLatarHanyaMenggelapkanSehinggaKontrasTeksTakTurun() {
        forEachFamily { f ->
            val shadow = (f.foundation.etchShadow and 0x00FFFFFF) or (Math.round(ReliefMotifGeometry.ALPHA * 255f) shl 24)
            for (surface in f.wellRamp + f.foundation.canvas) {
                val under = GlassReadability.blend(shadow, surface)
                assertTrue("motif lebih gelap dari latar", contrast(muted, under) >= contrast(muted, surface) - 1e-9)
                assertTrue("teks redup tetap terbaca di bawah motif", contrast(muted, under) >= 4.5)
            }
        }
    }

    // ---- Integrasi dengan mesin ----

    @Test
    fun lapisNetralMemakaiFondasiKeluargaDanAksenMemakaiSlotAksen() {
        forEachFamily { f ->
            val d = f.foundation
            for (tier in listOf(ReliefTier.SLAB, ReliefTier.PUSH)) {
                val bands = tier.bands(f.accent, d)
                assertEquals("garis kunci ${tier.name}", d.rim, bands[0].rgb)
                assertEquals("dinding netral ${tier.name}", d.wall, bands[1].rgb)
                val frame = tier.frame(f.accent, d)
                assertEquals(d.bevelLight, frame.litRgb)
                assertEquals(d.cavity, frame.darkRgb)
            }
            for (tier in listOf(ReliefTier.ACCENT_SLAB, ReliefTier.ACCENT_PUSH)) {
                val bands = tier.bands(f.accent, d)
                assertEquals("kunci luar = garis fondasi", d.rim, bands[0].rgb)
                assertEquals("dinding = slot dinding tema", f.accent.wall, bands[1].rgb)
                assertEquals(f.accent.rim, tier.frame(f.accent, d).litRgb)
                assertEquals(f.accent.wall, tier.frame(f.accent, d).darkRgb)
            }
        }
    }

    @Test
    fun kelebihanBebanTanpaFondasiTetapKleinUntukPemanggilLama() {
        val klein = ReliefFoundations.KLEIN
        for (f in ReliefFamilies.ALL) {
            for (tier in ReliefTier.entries) {
                assertEquals(
                    tier.bands(f.accent, klein).map { it.offsetDp to it.rgb },
                    tier.bands(f.accent).map { it.offsetDp to it.rgb }
                )
                assertEquals(tier.frame(f.accent, klein).litRgb, tier.frame(f.accent).litRgb)
                assertEquals(tier.frame(f.accent, klein).darkRgb, tier.frame(f.accent).darkRgb)
            }
        }
        val slab = ReliefTier.SLAB.bands(ReliefFamilies.KLEIN.accent)
        assertEquals(ReliefTone.RIM_SEPARATOR, slab[0].rgb)
        assertEquals(ReliefTone.EXTRUDE_WALL, slab[1].rgb)
    }

    @Test
    fun tanggaLuminansiNetralMesinTetapValid() {
        assertTrue(
            ReliefLadder.isValid(ReliefTone.CAVITY_DEEP, ReliefTone.RECESSED_BG, ReliefTone.CANVAS_BG, ReliefTone.RAISED_BG)
        )
        assertTrue(ReliefLadder.inSpecBands(ReliefTone.RECESSED_BG, ReliefTone.CANVAS_BG, ReliefTone.RAISED_BG))
    }

    @Test
    fun berkasKeluargaMurniTanpaComposeDanEfekBerat() {
        val text = source("ReliefThemes.kt") ?: return
        val forbidden = listOf(
            "androidx", "import android.", "RenderEffect", "BlurMaskFilter", ".shadow(", "Brush.", "Shader",
            "0xFFFFFFFF", "Color.White"
        )
        for (word in forbidden) assertFalse("ReliefThemes.kt tak boleh memuat $word", text.contains(word))
    }
}

package com.voltcare.app

import com.voltcare.app.ui.theme.GlassReadability
import com.voltcare.app.ui.theme.KleinOutlineGeometry
import com.voltcare.app.ui.theme.KleinShapeKind
import com.voltcare.app.ui.theme.KleinTies
import com.voltcare.app.ui.theme.PhosphorRelief
import com.voltcare.app.ui.theme.PhosphorSpec
import com.voltcare.app.ui.theme.PhosphorTone
import com.voltcare.app.ui.theme.ReliefFamilies
import com.voltcare.app.ui.theme.ReliefFamily
import com.voltcare.app.ui.theme.ReliefLadder
import com.voltcare.app.ui.theme.ReliefMotif
import com.voltcare.app.ui.theme.ReliefMotifGeometry
import com.voltcare.app.ui.theme.ReliefSilhouette
import com.voltcare.app.ui.theme.ReliefText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Tes unit Batch 1.0.97 (murni JVM): keluarga relief Phosphor CRT (`PhosphorRelief.kt`) untuk mesin kedalaman bersama, FASE 1/2 (belum tersambung).
 * Mengunci: tangga luminansi anti-kamufase (selisih >= 4 poin), anggaran kontras TINTA FOSFOR (bukan teks biru-abu bersama), urutan turunan aksen,
 * rampa sumur, TANPA dekorasi bawaan keluarga (ornamen kosong, motif NONE), siluet `TERMINAL_SNIP` unik, tata letak latar, dan pagar sumber
 * (berkas murni; bukan anggota `ReliefFamilies.ALL`; belum dirujuk wiring).
 */
class PhosphorReliefTest {

    private val f: ReliefFamily = PhosphorRelief.FAMILY
    private val inkBright = PhosphorTone.INK_BRIGHT
    private val inkPrimary = PhosphorTone.INK_PRIMARY
    private val statusColors = listOf(0x34C759, 0xFF9500, 0xFF3B30, 0x30D158, 0xFF9F0A, 0xFF453A)
    private val densities = listOf(1f, 1.5f, 2f, 2.625f, 3f, 3.5f, 4f)

    private fun contrast(a: Int, b: Int): Double = GlassReadability.contrast(a, b)

    private fun surfaces(): List<Int> = with(f.foundation) { listOf(raised, raisedHigh, rim, canvas, recessed) }

    private fun wash(rgb: Int): Int =
        GlassReadability.blend((rgb and 0x00FFFFFF) or (Math.round(ReliefText.WASH * 255f) shl 24), f.foundation.raised)

    private fun source(name: String): String? {
        val module = listOf(File("."), File("app")).firstOrNull { File(it, "src/main/java").isDirectory } ?: return null
        val file = File(module, "src/main/java/com/voltcare/app/ui/theme/$name")
        return if (file.isFile) file.readText() else null
    }

    // ---- Identitas ----

    @Test
    fun kunciSamaDenganTemaPhosphorDanBukanAnggotaDaftarRelief() {
        assertEquals(PhosphorSpec.KEY, f.key)
        assertTrue(f.label.isNotBlank() && f.tagline.isNotBlank())
        assertNull("Phosphor tidak boleh muncul di pemilih keluarga relief", ReliefFamilies.byKey(f.key))
        assertFalse(ReliefFamilies.ALL.any { it.key == f.key })
        assertEquals(4, ReliefFamilies.ALL.size)
    }

    @Test
    fun kotakPratinjauTigaWarnaOpak() {
        assertEquals(3, f.swatchArgb.size)
        assertTrue(f.swatchArgb.all { (it ushr 24) == 0xFFL })
        assertEquals(0xFF000000L or f.accent.accent.toLong(), f.swatchArgb[0])
        assertEquals(0xFF000000L or inkBright.toLong(), f.swatchArgb[1])
        assertEquals(0xFF000000L or f.secondary.toLong(), f.swatchArgb[2])
        assertTrue("warna khas, bukan salinan keluarga relief lain", ReliefFamilies.ALL.none { it.accent.accent == f.accent.accent })
    }

    // ---- Tangga luminansi ----

    @Test
    fun tanggaLuminansiValidDenganLangkahAntiKamufase() {
        val d = f.foundation
        assertTrue("cekung < kanvas < timbul, langkah >= 4 poin", ReliefLadder.isValid(d.cavity, d.recessed, d.canvas, d.raised))
        assertTrue(ReliefLadder.lightness(d.raisedHigh) > ReliefLadder.lightness(d.raised))
        assertTrue("cekung 4-6%", ReliefLadder.lightness(d.recessed) in 4f..6f)
        assertTrue("kanvas 8,5-12%", ReliefLadder.lightness(d.canvas) in 8.5f..12f)
        assertTrue("timbul 13-18%", ReliefLadder.lightness(d.raised) in 13f..18f)
        assertTrue("bayangan pahat paling gelap", ReliefLadder.lightness(d.etchShadow) < ReliefLadder.lightness(d.cavity))
    }

    @Test
    fun fondasiBukanSalinanKeluargaLain() {
        for (other in ReliefFamilies.ALL) {
            assertNotEquals(other.key, other.foundation.canvas, f.foundation.canvas)
            assertNotEquals(other.key, other.foundation.raised, f.foundation.raised)
            assertNotEquals(other.key, other.foundation.rim, f.foundation.rim)
            assertNotEquals(other.key, other.foundation.bevelLight, f.foundation.bevelLight)
        }
    }

    @Test
    fun garisPemisahDanBibirTerbacaDiAtasPermukaannya() {
        val d = f.foundation
        assertTrue("garis kunci vs kanvas", contrast(d.rim, d.canvas) >= 1.3)
        assertTrue("bibir cahaya vs lempeng", contrast(d.bevelLight, d.raised) >= 1.5)
        assertTrue("dinding ekstrusi vs kanvas", contrast(d.wall, d.canvas) >= 1.1)
        assertEquals("garis kunci = garis kuat panduan", PhosphorTone.BORDER_STRONG, d.rim)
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
        assertTrue(contrast(inkBright, f.accent.accent) >= 4.5)
        assertTrue(contrast(inkPrimary, f.accent.accent) >= 3.0)
        assertTrue("tinta terang di blok saat disorot", contrast(inkBright, f.hover) >= 4.5)
    }

    @Test
    fun dindingAksenDanSemuaNadaSumurMemuatTintaAa() {
        assertTrue(contrast(inkBright, f.accent.wall) >= 4.5)
        assertTrue(contrast(inkPrimary, f.accent.wall) >= 4.5)
        for (tone in f.wellRamp) assertTrue("tinta utama di nada sumur %06X".format(tone), contrast(inkPrimary, tone) >= 4.5)
    }

    @Test
    fun aksenSekunderTerbacaDiAtasPermukaanDanMemuatTeksGelap() {
        for (s in surfaces()) assertTrue("aksen sekunder di atas %06X".format(s), contrast(f.secondary, s) >= 4.5)
        assertTrue("teks gelap di atas aksen sekunder", contrast(f.foundation.cavity, f.secondary) >= 4.5)
        assertEquals("aksen sekunder = fosfor panduan", PhosphorTone.ACCENT_PHOSPHOR, f.secondary)
    }

    @Test
    fun washAksenMenjagaTintaDiKartuSorotan() {
        for (rgb in listOf(f.secondary, f.accent.rim) + statusColors) {
            val w = wash(rgb)
            assertTrue("tinta utama di wash %06X".format(rgb), contrast(inkPrimary, w) >= 4.5)
            assertTrue("tinta terang di wash %06X".format(rgb), contrast(inkBright, w) >= 4.5)
        }
    }

    // ---- Turunan aksen & rampa ----

    @Test
    fun turunanAksenBerurutanDariGelapKeTerang() {
        val cavity = f.foundation.cavity
        val order = listOf(f.border, f.inset, f.etch, f.accent.wall, f.accent.accent, f.hover, f.accent.rim)
        val lum = order.map { contrast(it, cavity) }
        for (i in 0 until lum.size - 1) assertTrue("urutan luminansi turunan aksen indeks $i", lum[i] < lum[i + 1])
        assertTrue(contrast(f.etchDark, cavity) < contrast(f.border, cavity))
    }

    @Test
    fun rampaSumurTujuhNadaMenurunDariDindingKeRongga() {
        assertEquals(7, f.wellRamp.size)
        assertEquals(f.accent.wall, f.wellRamp.first())
        assertEquals(f.inset, f.wellRamp[1])
        assertEquals(f.border, f.wellRamp[2])
        assertEquals(f.foundation.cavity, f.wellRamp.last())
        val lum = f.wellRamp.map { contrast(it, f.foundation.cavity) }
        for (i in 0 until lum.size - 1) assertTrue("rampa menurun pada indeks $i", lum[i] > lum[i + 1])
    }

    @Test
    fun blokAksenTerbedaDariLempengBayanganDanBibir() {
        assertTrue(contrast(f.accent.accent, f.foundation.raised) >= 1.4)
        assertTrue(contrast(f.accent.accent, f.accent.wall) >= 1.3)
        assertTrue(contrast(f.accent.rim, f.accent.accent) >= 1.5)
        assertTrue(contrast(f.hover, f.accent.accent) >= 1.15)
        assertTrue(contrast(f.accent.wall, f.foundation.canvas) >= 1.05)
    }

    // ---- Tanpa dekorasi bawaan keluarga ----

    @Test
    fun keluargaTanpaOrnamenDanTanpaMotif() {
        assertTrue("ornamen kartu kosong: dekorasi = lapisan terpisah", f.ornaments.isEmpty())
        assertEquals(ReliefMotif.NONE, f.motif)
        assertTrue("tak ada keluarga relief lain memakai NONE", ReliefFamilies.ALL.none { it.motif == ReliefMotif.NONE })
        for (density in densities) {
            val m = ReliefMotifGeometry.build(f.motif, 360f * density, 800f * density, density, f.backdrop)
            assertTrue("motif NONE kosong d$density", m.lines.isEmpty() && m.dots.isEmpty() && m.rings.isEmpty())
        }
    }

    // ---- Siluet & tata letak ----

    @Test
    fun siluetTerminalUnikDanLimaTitikDiDalamKotak() {
        assertEquals(ReliefSilhouette.TERMINAL_SNIP, f.silhouette)
        assertTrue(ReliefFamilies.ALL.none { it.silhouette == f.silhouette })
        for (kind in KleinShapeKind.entries) {
            for (density in densities) {
                val pts = KleinOutlineGeometry.polygon(kind, 984f, 360f, density, rtl = false, silhouette = f.silhouette)
                assertEquals("$kind d$density", 5, pts.size)
                assertTrue(pts.all { it.x in 0f..984f && it.y in 0f..360f })
                val rtl = KleinOutlineGeometry.polygon(kind, 984f, 360f, density, rtl = true, silhouette = f.silhouette)
                assertEquals(pts.size, rtl.size)
            }
        }
    }

    @Test
    fun potonganTerminalLebihKecilDariPotonganBentukLain() {
        for (kind in KleinShapeKind.entries) {
            val snip = KleinOutlineGeometry.polygon(kind, 984f, 360f, 3f, false, ReliefSilhouette.TERMINAL_SNIP)
            // titik pertama = (potongan, 0); potongan = setengah potongan bentuk (rasio 0,5).
            val cutX = snip.first().x
            val full = KleinOutlineGeometry.polygon(kind, 984f, 360f, 3f, false, ReliefSilhouette.FOLDER_TAB)
            assertTrue("$kind potongan kecil > 0", cutX > 0f)
            if (kind != KleinShapeKind.CARD) assertEquals("$kind: setengah potongan plat/lempeng tab", (984f - full[1].x) / 2f, cutX, 0.01f)
        }
    }

    @Test
    fun lubangBekistingTetapDiDalamWajahSiluetTerminal() {
        for (density in densities) {
            val faceW = 360f * density
            val faceH = 140f * density
            val pts = KleinOutlineGeometry.polygon(KleinShapeKind.CARD, faceW, faceH, density, false, f.silhouette)
            val cut = pts.first().x
            for (r in KleinTies.rects(faceW, faceH, density)) {
                // sudut kiri-atas lubang harus di sisi dalam garis potong x + y = cut.
                assertTrue("d$density lubang menabrak potongan", r.left + r.top > cut)
            }
        }
    }

    @Test
    fun tataLetakLatarMenjagaKontenDanBedaDariKeluargaLain() {
        val b = f.backdrop
        assertTrue(b.wellHeightFraction in 0.28f..0.50f)
        assertTrue(b.vanishX in 0.20f..0.90f)
        assertTrue(b.vanishY in 0.30f..0.60f)
        assertTrue(b.gridDp in 72f..120f)
        assertTrue(b.shards.isNotEmpty())
        for (shard in b.shards) {
            assertEquals(4, shard.size)
            assertTrue("pecahan hanya di talang tepi", shard.all { it.first <= 0.045f || it.first >= 0.955f })
            assertTrue(shard.all { it.second in 0f..1f })
        }
        for (other in ReliefFamilies.ALL) {
            assertNotEquals(other.key, other.backdrop.wellHeightFraction, b.wellHeightFraction)
            assertNotEquals(other.key, other.backdrop.vanishX, b.vanishX)
            assertNotEquals(other.key, other.backdrop.gridDp, b.gridDp)
            assertNotEquals(other.key, other.backdrop.shards, b.shards)
        }
    }

    // ---- Pagar sumber ----

    @Test
    fun berkasMurniDanBelumTersambungKeUi() {
        val src = source("PhosphorRelief.kt") ?: return
        assertFalse("tanpa Compose", src.contains("import androidx.compose"))
        assertFalse("tanpa android.graphics", src.contains("import android.graphics"))
        val relief = source("ReliefThemes.kt") ?: return
        assertFalse("tidak didaftarkan di ReliefFamilies.ALL", relief.contains("PhosphorRelief"))
    }
}

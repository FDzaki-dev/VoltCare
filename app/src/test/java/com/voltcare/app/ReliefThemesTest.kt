package com.voltcare.app

import com.voltcare.app.ui.theme.GlassReadability
import com.voltcare.app.ui.theme.ReliefFamilies
import com.voltcare.app.ui.theme.ReliefFamily
import com.voltcare.app.ui.theme.ReliefLadder
import com.voltcare.app.ui.theme.ReliefText
import com.voltcare.app.ui.theme.ReliefTier
import com.voltcare.app.ui.theme.ReliefTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Tes unit Batch 1.0.83 (murni JVM): keluarga warna tema relief (`ReliefThemes.kt`) untuk mesin kedalaman bersama. Mengunci anggaran
 * kontras tiap tema (Klein, Burgundy, Emerald, Monokrom), urutan luminansi turunan aksen, rampa sumur, metadata unik, dan bahwa rumus
 * netral mesin tidak berubah antar tema (hanya slot aksen yang berbeda).
 */
class ReliefThemesTest {

    private val legacyKeys = listOf("classic", "glass_burgundy", "cosmic_orange")
    private val alabaster = ReliefText.PRIMARY
    private val muted = ReliefText.MUTED
    private val tiers = listOf(ReliefTone.RAISED_BG, ReliefText.SURFACE_HIGH, ReliefTone.RIM_SEPARATOR)

    private fun contrast(a: Int, b: Int): Double = GlassReadability.contrast(a, b)

    private fun wash(rgb: Int): Int =
        GlassReadability.blend((rgb and 0x00FFFFFF) or (Math.round(ReliefText.WASH * 255f) shl 24), ReliefTone.RAISED_BG)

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
            val order = listOf(f.border, f.inset, f.etch, f.accent.wall, f.accent.accent, f.hover, f.accent.rim)
            val lum = order.map { contrast(it, ReliefTone.CAVITY_DEEP) }
            for (i in 0 until lum.size - 1) {
                assertTrue("urutan luminansi turunan aksen indeks $i", lum[i] < lum[i + 1])
            }
            assertTrue("etchDark lebih gelap dari border", contrast(f.etchDark, ReliefTone.CAVITY_DEEP) < contrast(f.border, ReliefTone.CAVITY_DEEP))
        }
    }

    @Test
    fun rampaSumurTujuhNadaMenurunDariDindingKeRongga() {
        forEachFamily { f ->
            assertEquals(7, f.wellRamp.size)
            assertEquals(f.accent.wall, f.wellRamp.first())
            assertEquals(f.inset, f.wellRamp[1])
            assertEquals(f.border, f.wellRamp[2])
            assertEquals(ReliefTone.CAVITY_DEEP, f.wellRamp.last())
            val lum = f.wellRamp.map { contrast(it, ReliefTone.CAVITY_DEEP) }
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
            val surfaces = tiers + ReliefTone.CANVAS_BG + ReliefTone.RECESSED_BG
            for (s in surfaces) assertTrue("aksen sekunder di atas %06X".format(s), contrast(f.secondary, s) >= 4.5)
            assertTrue("teks gelap di atas aksen sekunder (onPrimary)", contrast(ReliefTone.CAVITY_DEEP, f.secondary) >= 4.5)
        }
    }

    @Test
    fun washAksenPadaKartuSorotanMenjagaTeksSekunderDanUtama() {
        forEachFamily { f ->
            for (rgb in listOf(f.secondary, f.accent.rim)) {
                val w = wash(rgb)
                assertTrue("muted di wash %06X".format(rgb), contrast(muted, w) >= 4.5)
                assertTrue("alabaster di wash %06X".format(rgb), contrast(alabaster, w) >= 4.5)
            }
        }
    }

    @Test
    fun blokAksenTerbedaDariLempengBayanganDanBibir() {
        forEachFamily { f ->
            assertTrue("blok vs lempeng grafit", contrast(f.accent.accent, ReliefTone.RAISED_BG) >= 1.4)
            assertTrue("blok vs dinding aksen", contrast(f.accent.accent, f.accent.wall) >= 1.3)
            assertTrue("bibir vs blok", contrast(f.accent.rim, f.accent.accent) >= 1.5)
            assertTrue("sorot vs blok", contrast(f.hover, f.accent.accent) >= 1.15)
            assertTrue("dinding aksen vs kanvas", contrast(f.accent.wall, ReliefTone.CANVAS_BG) >= 1.05)
        }
    }

    // ---- Integrasi dengan mesin ----

    @Test
    fun rumusNetralTakBerubahAntarTemaHanyaLapisAksenYangBeda() {
        val klein = ReliefFamilies.KLEIN.accent
        for (f in ReliefFamilies.ALL) {
            for (tier in listOf(ReliefTier.SLAB, ReliefTier.PUSH)) {
                val a = tier.bands(klein).map { it.offsetDp to it.rgb }
                val b = tier.bands(f.accent).map { it.offsetDp to it.rgb }
                assertEquals("lapis netral ${tier.name} sama untuk ${f.key}", a, b)
                val fa = tier.frame(klein)
                val fb = tier.frame(f.accent)
                assertEquals(fa.litRgb, fb.litRgb)
                assertEquals(fa.darkRgb, fb.darkRgb)
            }
        }
        for (f in ReliefFamilies.ALL.drop(1)) {
            for (tier in listOf(ReliefTier.ACCENT_SLAB, ReliefTier.ACCENT_PUSH)) {
                val bands = tier.bands(f.accent)
                assertEquals("kunci luar tetap netral", ReliefTone.RIM_SEPARATOR, bands[0].rgb)
                assertEquals("dinding = slot dinding tema", f.accent.wall, bands[1].rgb)
                assertNotEquals(tier.bands(klein)[1].rgb, bands[1].rgb)
                assertEquals(f.accent.rim, tier.frame(f.accent).litRgb)
                assertEquals(f.accent.wall, tier.frame(f.accent).darkRgb)
            }
        }
    }

    @Test
    fun tanggaLuminansiNetralValidDanDipakaiBersama() {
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

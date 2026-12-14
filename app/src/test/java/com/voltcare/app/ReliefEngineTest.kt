package com.voltcare.app

import com.voltcare.app.ui.theme.GlassReadability
import com.voltcare.app.ui.theme.ReliefAccent
import com.voltcare.app.ui.theme.ReliefAccents
import com.voltcare.app.ui.theme.ReliefBand
import com.voltcare.app.ui.theme.ReliefLadder
import com.voltcare.app.ui.theme.ReliefPush
import com.voltcare.app.ui.theme.ReliefRecessSpec
import com.voltcare.app.ui.theme.ReliefSpec
import com.voltcare.app.ui.theme.ReliefTier
import com.voltcare.app.ui.theme.ReliefTone
import com.voltcare.app.ui.theme.ReliefTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Tes unit Batch 1.0.81 (murni JVM): mesin kedalaman bersama (`ReliefEngine.kt`), terjemahan `Modular_3D_Relief_Engine_Spec`.
 * Memastikan token = nilai spesifikasi, tangga luminansi >= 4% lightness, enam primitif (lempeng, lempeng aksen, cekungan, cekungan
 * aksen, tombol taktil, alur) mengikuti rumus CSS spesifikasi, dan rumus netral tidak bergantung pada warna aksen tema.
 */
class ReliefEngineTest {

    private val klein = ReliefAccent(0x1B3B96, 0x102463, 0x4C72D6)
    private val burgundy = ReliefAccent(0x7D1536, 0x4A0C20, 0xE8607F)

    private fun contrast(a: Int, b: Int): Double = GlassReadability.contrast(a, b)

    /** Warna dinding yang tampak pada langkah bayangan ke-[step] (1 dp, kanan-bawah): lapis TERDEKAT yang masih mencapai langkah itu. */
    private fun visibleAt(bands: List<ReliefBand>, step: Int): Int =
        bands.filter { it.offsetDp >= step }.minBy { it.offsetDp }.rgb

    private fun source(name: String): String? {
        val module = listOf(File("."), File("app")).firstOrNull { File(it, "src/main/java").isDirectory } ?: return null
        val file = File(module, "src/main/java/com/voltcare/app/ui/theme/$name")
        return if (file.isFile) file.readText() else null
    }

    // ---- Token & tangga luminansi ----

    @Test
    fun tokenSamaDenganSpesifikasi() {
        assertEquals(0x050608, ReliefTone.CAVITY_DEEP)
        assertEquals(0x0C0E12, ReliefTone.RECESSED_BG)
        assertEquals(0x14171F, ReliefTone.CANVAS_BG)
        assertEquals(0x1D222D, ReliefTone.RAISED_BG)
        assertEquals(0x3C4454, ReliefTone.BEVEL_LIGHT)
        assertEquals(0x2C3340, ReliefTone.RIM_SEPARATOR)
        assertEquals(0x080A0E, ReliefTone.EXTRUDE_WALL)
        assertEquals(0x020304, ReliefTone.ETCH_SHADOW)
        assertEquals(0x3B82F6, ReliefAccents.DEFAULT.accent)
        assertEquals(0x1D4ED8, ReliefAccents.DEFAULT.wall)
        assertEquals(0x93C5FD, ReliefAccents.DEFAULT.rim)
    }

    @Test
    fun lightnessHslBenar() {
        assertEquals(0f, ReliefLadder.lightness(0x000000), 0.001f)
        assertEquals(100f, ReliefLadder.lightness(0xFFFFFF), 0.001f)
        assertEquals(50f, ReliefLadder.lightness(0xFF0000), 0.001f)
        assertEquals(10.0f, ReliefLadder.lightness(ReliefTone.CANVAS_BG), 0.05f)
    }

    @Test
    fun tanggaLuminansiLolosAturanEmpatPersen() {
        val steps = listOf(
            ReliefLadder.step(ReliefTone.RECESSED_BG, ReliefTone.CANVAS_BG),
            ReliefLadder.step(ReliefTone.CANVAS_BG, ReliefTone.RAISED_BG)
        )
        for (step in steps) assertTrue("selisih $step < ${ReliefSpec.MIN_LADDER_STEP_PERCENT}", step >= ReliefSpec.MIN_LADDER_STEP_PERCENT)
        assertTrue(ReliefLadder.isValid(ReliefTone.CAVITY_DEEP, ReliefTone.RECESSED_BG, ReliefTone.CANVAS_BG, ReliefTone.RAISED_BG))
        assertTrue("rentang anjuran 4-6 / 9-12 / 14-18 persen", ReliefLadder.inSpecBands(ReliefTone.RECESSED_BG, ReliefTone.CANVAS_BG, ReliefTone.RAISED_BG))
    }

    @Test
    fun tanggaTidakSahDitolak() {
        // Cekung terlalu dekat dengan kanvas (selisih < 4%).
        assertFalse(ReliefLadder.isValid(ReliefTone.CAVITY_DEEP, 0x11141C, ReliefTone.CANVAS_BG, ReliefTone.RAISED_BG))
        // Timbul terlalu dekat dengan kanvas.
        assertFalse(ReliefLadder.isValid(ReliefTone.CAVITY_DEEP, ReliefTone.RECESSED_BG, ReliefTone.CANVAS_BG, 0x191D27))
        // Urutan terbalik: cekung lebih terang dari kanvas.
        assertFalse(ReliefLadder.isValid(ReliefTone.CAVITY_DEEP, ReliefTone.RAISED_BG, ReliefTone.CANVAS_BG, ReliefTone.RECESSED_BG))
        // Rongga terdalam tidak lebih gelap dari dasar cekung.
        assertFalse(ReliefLadder.isValid(ReliefTone.CANVAS_BG, ReliefTone.RECESSED_BG, ReliefTone.CANVAS_BG, ReliefTone.RAISED_BG))
        // Lama (Batch 1.0.79): selisih kanvas-cekung hanya ~3,5% = tak sah menurut spesifikasi.
        assertFalse(ReliefLadder.isValid(0x05070B, 0x0B0E14, 0x12161F, 0x1B212E))
    }

    @Test
    fun rantaiLightnessAntiKamufaseNaikTegas() {
        val chain = listOf(
            ReliefTone.CAVITY_DEEP, ReliefTone.EXTRUDE_WALL, ReliefTone.RECESSED_BG, ReliefTone.CANVAS_BG,
            ReliefTone.RAISED_BG, ReliefTone.RIM_SEPARATOR, ReliefTone.BEVEL_LIGHT
        )
        val levels = chain.map { ReliefLadder.lightness(it) }
        for (i in 0 until levels.size - 1) assertTrue("rantai $levels tak naik di #$i", levels[i] < levels[i + 1])
        assertTrue("garis kunci terbaca di atas kanvas", contrast(ReliefTone.RIM_SEPARATOR, ReliefTone.CANVAS_BG) >= 1.3)
        assertTrue("bibir cahaya terbaca di atas lempeng timbul", contrast(ReliefTone.BEVEL_LIGHT, ReliefTone.RAISED_BG) >= 1.5)
        assertTrue("dinding ekstrusi terbaca di atas kanvas", contrast(ReliefTone.EXTRUDE_WALL, ReliefTone.CANVAS_BG) >= 1.1)
    }

    // ---- Lempeng timbul (+Z) ----

    @Test
    fun lempengTimbulLimaLapisSepertiCssSpesifikasi() {
        val tier = ReliefTier.SLAB
        assertEquals(5f, tier.extrudeDp, 0.001f)
        val bands = tier.bands(klein)
        assertEquals(2, bands.size)
        assertEquals(5f, bands.first().offsetDp, 0.001f)
        assertEquals(ReliefTone.RIM_SEPARATOR, bands.first().rgb)
        // `.z-raised`: bayangan 1..4 px = dinding, 5 px = garis kunci.
        for (step in 1..4) assertEquals("langkah $step", ReliefTone.EXTRUDE_WALL, visibleAt(bands, step))
        assertEquals(ReliefTone.RIM_SEPARATOR, visibleAt(bands, 5))
        val frame = tier.frame(klein)
        assertEquals(ReliefTone.BEVEL_LIGHT, frame.litRgb)
        assertEquals(1.5f, frame.litDp, 0.001f)
        assertEquals(ReliefTone.CAVITY_DEEP, frame.darkRgb)
        assertEquals(2f, frame.darkDp, 0.001f)
    }

    @Test
    fun lempengAksenEmpatLapisMemakaiSlotAksen() {
        val tier = ReliefTier.ACCENT_SLAB
        assertEquals(4f, tier.extrudeDp, 0.001f)
        val bands = tier.bands(klein)
        // `.z-raised-accent`: bayangan 1..3 px = dinding aksen, 4 px = garis kunci netral.
        for (step in 1..3) assertEquals("langkah $step", klein.wall, visibleAt(bands, step))
        assertEquals(ReliefTone.RIM_SEPARATOR, visibleAt(bands, 4))
        val frame = tier.frame(klein)
        assertEquals(klein.rim, frame.litRgb)
        assertEquals(klein.wall, frame.darkRgb)
        assertEquals(1.5f, frame.litDp, 0.001f)
        assertEquals(2f, frame.darkDp, 0.001f)
    }

    @Test
    fun rumusNetralTakBergantungWarnaAksenTema() {
        for (tier in listOf(ReliefTier.SLAB, ReliefTier.PUSH)) {
            val a = tier.bands(klein)
            val b = tier.bands(burgundy)
            assertEquals(a.size, b.size)
            for (i in a.indices) {
                assertEquals(a[i].offsetDp, b[i].offsetDp, 0.001f)
                assertEquals("${tier.name} lapis $i", a[i].rgb, b[i].rgb)
            }
            assertEquals(tier.frame(klein).litRgb, tier.frame(burgundy).litRgb)
            assertEquals(tier.frame(klein).darkRgb, tier.frame(burgundy).darkRgb)
        }
        val accentKlein = ReliefTier.ACCENT_SLAB.bands(klein)
        val accentBurgundy = ReliefTier.ACCENT_SLAB.bands(burgundy)
        assertEquals("ukuran sama, hanya warna dinding berganti", accentKlein.map { it.offsetDp }, accentBurgundy.map { it.offsetDp })
        assertEquals(burgundy.wall, accentBurgundy.last().rgb)
        assertEquals("garis kunci tetap netral di tema mana pun", ReliefTone.RIM_SEPARATOR, accentBurgundy.first().rgb)
    }

    @Test
    fun semuaTierLapisMenurunDanBerujungDiGarisKunci() {
        for (tier in ReliefTier.entries) {
            val bands = tier.bands(ReliefAccents.DEFAULT)
            val offsets = bands.map { it.offsetDp }
            for (i in 0 until offsets.size - 1) assertTrue("${tier.name}: $offsets", offsets[i] > offsets[i + 1])
            assertEquals("${tier.name} tebal total = lapis terjauh", tier.extrudeDp, offsets.first(), 0.001f)
            assertEquals(ReliefTone.RIM_SEPARATOR, bands.first().rgb)
            assertEquals(ReliefSpec.RIM_LOCK_DP, offsets.first() - offsets.last(), 0.001f)
        }
    }

    // ---- Cekungan (-Z) ----

    @Test
    fun cekunganNetralDanAksenMengikutiRumus() {
        val neutral = ReliefRecessSpec.neutral()
        assertEquals(ReliefTone.CAVITY_DEEP, neutral.darkRgb)
        assertEquals("border 2 dp + inset 5 dp", 7f, neutral.darkDp, 0.001f)
        assertEquals(ReliefTone.RIM_SEPARATOR, neutral.rimRgb)
        assertEquals(1.5f, neutral.rimDp, 0.001f)
        val accent = ReliefRecessSpec.accent(klein)
        assertEquals(klein.wall, accent.darkRgb)
        assertEquals("border 2,5 dp + inset 5 dp", 7.5f, accent.darkDp, 0.001f)
        assertEquals(klein.rim, accent.rimRgb)
        assertEquals(1.5f, accent.rimDp, 0.001f)
        assertTrue("sisi gelap lebih tebal dari bibir (cahaya kiri-atas)", neutral.darkDp > neutral.rimDp && accent.darkDp > accent.rimDp)
    }

    @Test
    fun cekungLebihGelapDariKanvasDanRimLebihTerangDariDasarCekung() {
        assertTrue(ReliefLadder.lightness(ReliefTone.RECESSED_BG) < ReliefLadder.lightness(ReliefTone.CANVAS_BG))
        assertTrue(ReliefLadder.lightness(ReliefTone.CAVITY_DEEP) < ReliefLadder.lightness(ReliefTone.RECESSED_BG))
        assertTrue(ReliefLadder.lightness(ReliefTone.RIM_SEPARATOR) > ReliefLadder.lightness(ReliefTone.RECESSED_BG))
    }

    // ---- Tombol taktil, alur, tipografi ----

    @Test
    fun tombolTaktilDiamTimbulDitekanCekung() {
        val rest = ReliefPush.state(false)
        assertEquals(0f, rest.translateDp, 0.001f)
        assertEquals(ReliefTier.PUSH.extrudeDp, rest.extrudeDp, 0.001f)
        assertFalse(rest.recessed)
        val pressed = ReliefPush.state(true)
        assertEquals("tombol masuk sejauh ekstrusinya = rata dengan permukaan", rest.extrudeDp, pressed.translateDp, 0.001f)
        assertEquals(0f, pressed.extrudeDp, 0.001f)
        assertEquals(3f, pressed.insetDp, 0.001f)
        assertTrue(pressed.recessed)
        assertEquals(3f, ReliefTier.PUSH.extrudeDp, 0.001f)
        assertEquals(ReliefSpec.PRESS_TRAVEL_DP, ReliefTier.PUSH.extrudeDp, 0.001f)
    }

    @Test
    fun tombolAksenTigaLapisSamaDenganJarakTekan() {
        val tier = ReliefTier.ACCENT_PUSH
        assertEquals(3f, tier.extrudeDp, 0.001f)
        assertEquals(ReliefSpec.PRESS_TRAVEL_DP, tier.extrudeDp, 0.001f)
        val bands = tier.bands(klein)
        for (step in 1..2) assertEquals("langkah $step", klein.wall, visibleAt(bands, step))
        assertEquals(ReliefTone.RIM_SEPARATOR, visibleAt(bands, 3))
        assertEquals(klein.rim, tier.frame(klein).litRgb)
        assertEquals(klein.wall, tier.frame(klein).darkRgb)
    }

    @Test
    fun sisiGelapTombolSaatDitekanAdalahBorderPlusInset() {
        assertEquals(0f, ReliefPush.state(false).darkEdgeDp, 0.001f)
        assertEquals("border 2 dp + inset 3 dp", 5f, ReliefPush.state(true).darkEdgeDp, 0.001f)
    }

    @Test
    fun alurPahatSisiAtasGelapBibirBawahTerang() {
        assertEquals(2f, ReliefSpec.GROOVE_HEIGHT_DP, 0.001f)
        assertEquals(1f, ReliefSpec.GROOVE_RIM_DP, 0.001f)
        assertTrue(ReliefLadder.lightness(ReliefTone.RIM_SEPARATOR) > ReliefLadder.lightness(ReliefTone.CAVITY_DEEP))
    }

    @Test
    fun tipografiTimbulDanPahatTanpaBlur() {
        val extruded = ReliefTypography.extruded(klein)
        assertNull("teks timbul memakai warna teks pemanggil", extruded.textRgb)
        assertEquals(2, extruded.shadows.size)
        assertEquals(1f, extruded.shadows[0].dxDp, 0.001f)
        assertEquals(1f, extruded.shadows[0].dyDp, 0.001f)
        assertEquals(klein.wall, extruded.shadows[0].rgb)
        assertEquals(2f, extruded.shadows[1].dxDp, 0.001f)
        assertEquals(ReliefTone.CAVITY_DEEP, extruded.shadows[1].rgb)
        val etched = ReliefTypography.etched()
        assertEquals(ReliefTone.CAVITY_DEEP, etched.textRgb)
        assertEquals(1f, etched.shadows[0].dxDp, 0.001f)
        assertEquals(ReliefTone.BEVEL_LIGHT, etched.shadows[0].rgb)
        assertEquals(-1f, etched.shadows[1].dxDp, 0.001f)
        assertEquals(-1f, etched.shadows[1].dyDp, 0.001f)
        assertEquals(ReliefTone.ETCH_SHADOW, etched.shadows[1].rgb)
        assertTrue(
            "teks pahat lebih gelap dari wadah cekungnya",
            ReliefLadder.lightness(ReliefTone.CAVITY_DEEP) < ReliefLadder.lightness(ReliefTone.RECESSED_BG)
        )
    }

    // ---- Pagar sumber ----

    @Test
    fun sumberMesinMurniTanpaComposeDanEfekBerat() {
        val src = source("ReliefEngine.kt") ?: return
        assertFalse("berkas murni: tanpa Compose", src.contains("import androidx"))
        assertFalse("berkas murni: tanpa android.graphics", src.contains("import android"))
        assertFalse("tanpa blur/efek berat", src.contains("RenderEffect") || src.contains("BlurMaskFilter"))
        assertFalse("tanpa bayangan lembut bawaan", src.contains(".shadow("))
    }
}

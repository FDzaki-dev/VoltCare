package com.voltcare.app

import androidx.compose.ui.graphics.Color
import com.voltcare.app.ui.theme.GlassReadability
import com.voltcare.app.ui.theme.KleinBackdropGeometry
import com.voltcare.app.ui.theme.KleinBevel
import com.voltcare.app.ui.theme.KleinExtrusion
import com.voltcare.app.ui.theme.KleinMarkKind
import com.voltcare.app.ui.theme.KleinMarks
import com.voltcare.app.ui.theme.KleinMeta
import com.voltcare.app.ui.theme.KleinOutlineGeometry
import com.voltcare.app.ui.theme.KleinPalette
import com.voltcare.app.ui.theme.KleinPt
import com.voltcare.app.ui.theme.KleinReadability
import com.voltcare.app.ui.theme.KleinRect
import com.voltcare.app.ui.theme.KleinPolygons
import com.voltcare.app.ui.theme.KleinSegments
import com.voltcare.app.ui.theme.KleinShapeKind
import com.voltcare.app.ui.theme.KleinSide
import com.voltcare.app.ui.theme.KleinSlabTier
import com.voltcare.app.ui.theme.KleinSpec
import com.voltcare.app.ui.theme.KleinTies
import com.voltcare.app.ui.theme.KleinTone
import com.voltcare.app.ui.theme.KleinVariety
import com.voltcare.app.ui.theme.KleinWell
import com.voltcare.app.ui.theme.KleinWellGeometry
import com.voltcare.app.ui.theme.KleinWellStyle
import com.voltcare.app.ui.theme.VcThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Tes unit Batch 1.0.76-1.0.78 (murni JVM, tema Neo-Brutalist Klein, panduan v4 Dark Mode): palet satu keluarga biru, anggaran
 * keterbacaan kasus terburuk, rampa nada + pencahayaan sumur, geometri sumur, bentuk sudut potong, ornamen, sapuan ekstrusi, bevel,
 * lubang bekisting, variasi ornamen per kartu, angka tujuh-segmen, tata letak latar, dan pagar wiring (Theme/VcCard/navbar).
 * Pelukis `DrawScope` butuh Compose runtime sehingga tidak diuji di sini.
 */
class KleinThemeTest {

    private val w = 1080f
    private val h = 2400f
    private val densities = listOf(2f, 2.625f, 3f, 3.5f, 4f)
    private val spectrum = listOf(
        KleinTone.VOID, KleinTone.ABYSSAL, KleinTone.SLATE, KleinTone.SLATE_HIGH, KleinTone.RIM, KleinTone.BEVEL_MID,
        KleinTone.KLEIN, KleinTone.BEVEL_LIGHT, KleinTone.KLEIN_RIM, KleinTone.AZURE, KleinTone.CRYO, KleinTone.SILVER,
        KleinTone.ICE
    )

    private fun contrast(fg: Int, bg: Int): Double = GlassReadability.contrast(fg, bg)

    private fun area(points: List<KleinPt>): Double {
        var sum = 0.0
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            sum += a.x.toDouble() * b.y - b.x.toDouble() * a.y
        }
        return abs(sum) / 2.0
    }

    private fun rectArea(r: KleinRect): Double = r.width.toDouble() * r.height

    private fun source(name: String): String? {
        val module = listOf(File("."), File("app")).firstOrNull { File(it, "src/main/java").isDirectory } ?: return null
        val file = File(module, "src/main/java/com/voltcare/app/ui/theme/$name")
        return if (file.isFile) file.readText() else null
    }

    // ---- Palet & keterbacaan ----

    @Test
    fun spektrumUltramarineNaikTerangBertahap() {
        val levels = spectrum.map { contrast(it, KleinTone.VOID) }
        for (i in 0 until levels.size - 1) {
            assertTrue("spektrum #$i tidak lebih gelap dari #${i + 1}: $levels", levels[i] < levels[i + 1])
        }
    }

    @Test
    fun seluruhSpektrumSatuKeluargaBiru() {
        val all = spectrum + listOf(
            KleinTone.BEVEL_DARK, KleinTone.RECESS, KleinTone.STACK, KleinTone.KLEIN_DEEP, KleinTone.KLEIN_CAVITY,
            KleinTone.KLEIN_MID, KleinTone.SKY
        )
        for (rgb in all) {
            val r = (rgb shr 16) and 0xFF
            val g = (rgb shr 8) and 0xFF
            val b = rgb and 0xFF
            assertTrue("bukan keluarga biru: #${rgb.toString(16)}", b >= r && b >= g)
        }
    }

    @Test
    fun teksTerbacaDiMedanDasarKlein() {
        assertTrue(contrast(KleinTone.TEXT_MUTED, KleinTone.BASE) >= KleinReadability.AA_MIN_CONTRAST)
        assertTrue(contrast(KleinTone.TEXT_PRIMARY, KleinTone.BASE) >= KleinReadability.AA_MIN_CONTRAST)
    }

    @Test
    fun teksTerbacaDiLatarTanpaKartuTerburuk() {
        val bare = KleinReadability.worstBareSurface()
        val muted = contrast(KleinTone.TEXT_MUTED, bare)
        val primary = contrast(KleinTone.TEXT_PRIMARY, bare)
        assertTrue("teks redup di latar = $muted", muted >= KleinReadability.AA_MIN_CONTRAST)
        assertTrue("teks utama di latar = $primary", primary >= KleinReadability.AA_MIN_CONTRAST)
    }

    @Test
    fun teksTerbacaDiPermukaanKartuTerburuk() {
        val card = KleinReadability.worstCardSurface()
        val muted = contrast(KleinTone.TEXT_MUTED, card)
        val primary = contrast(KleinTone.TEXT_PRIMARY, card)
        assertTrue("teks redup di kartu = $muted", muted >= KleinReadability.AA_MIN_CONTRAST)
        assertTrue("teks utama di kartu = $primary", primary >= KleinReadability.AA_MIN_CONTRAST)
        for (tier in KleinReadability.CARD_TIERS) {
            assertTrue(contrast(KleinTone.TEXT_MUTED, tier) >= KleinReadability.AA_MIN_CONTRAST)
        }
    }

    @Test
    fun teksTerbacaDiAtasWashAksenKartuSorotan() {
        for (accent in KleinReadability.ACCENTS) {
            val wash = KleinReadability.accentWash(accent)
            val muted = contrast(KleinTone.TEXT_MUTED, wash)
            assertTrue("wash #${accent.toString(16)} = $muted", muted >= KleinReadability.AA_MIN_CONTRAST)
        }
    }

    @Test
    fun pasanganPeranWarnaMemenuhiKontras() {
        val aa = KleinReadability.AA_MIN_CONTRAST
        val pairs = listOf(
            Triple("onPrimary di primary", KleinTone.VOID, KleinTone.AZURE),
            Triple("onPrimaryContainer", KleinTone.ICE, KleinTone.KLEIN),
            Triple("onSecondary", KleinTone.VOID, KleinTone.CRYO),
            Triple("onTertiary", KleinTone.VOID, KleinTone.SKY),
            Triple("onSecondaryContainer", KleinTone.ON_SECONDARY_CONTAINER, KleinTone.SECONDARY_CONTAINER),
            Triple("onTertiaryContainer", KleinTone.ON_TERTIARY_CONTAINER, KleinTone.TERTIARY_CONTAINER),
            Triple("onErrorContainer", KleinTone.ON_ERROR_CONTAINER, KleinTone.ERROR_CONTAINER),
            Triple("inversePrimary di inverseSurface", KleinTone.KLEIN, KleinTone.ICE),
            Triple("primary sebagai teks di kartu", KleinTone.AZURE, KleinTone.SURFACE_HIGHEST),
            Triple("primary sebagai teks di dialog", KleinTone.AZURE, KleinTone.SURFACE_HIGH),
            Triple("primary sebagai teks di medan", KleinTone.AZURE, KleinTone.BASE),
            Triple("secondary sebagai teks di medan", KleinTone.CRYO, KleinTone.BASE),
            Triple("tertiary sebagai teks di medan", KleinTone.SKY, KleinTone.BASE),
            Triple("teks Ice di FAB Klein", KleinTone.ICE, KleinTone.KLEIN),
            Triple("tab aktif Ice di sumur Klein", KleinTone.ICE, KleinTone.KLEIN),
            Triple("tab diam Silver di badan navbar", KleinTone.SILVER, KleinTone.SLATE)
        )
        for ((name, fg, bg) in pairs) {
            val c = contrast(fg, bg)
            assertTrue("$name = $c", c >= aa)
        }
    }

    @Test
    fun garisTepiTerlihatDiKartuDanMedan() {
        val ui = KleinReadability.UI_MIN_CONTRAST
        assertTrue(contrast(KleinTone.OUTLINE, KleinTone.SURFACE_HIGHEST) >= ui)
        assertTrue(contrast(KleinTone.OUTLINE, KleinTone.BASE) >= ui)
        assertTrue(contrast(KleinTone.ICE, KleinTone.SURFACE) >= ui)
    }

    // ---- Rampa nada & pencahayaan ----

    @Test
    fun rampaSelarasLangkahDanIndeksMerataiSeluruhRampa() {
        assertEquals(KleinSpec.WELL_STEPS, KleinWellStyle.RAMP.size)
        for (steps in listOf(KleinSpec.WELL_STEPS, KleinSpec.CARD_WELL_STEPS)) {
            val idx = (0 until steps).map { KleinWellStyle.toneIndex(it, steps) }
            assertEquals(0, idx.first())
            assertEquals(KleinWellStyle.RAMP.size - 1, idx.last())
            for (i in 0 until idx.size - 1) assertTrue("indeks turun: $idx", idx[i] < idx[i + 1])
        }
        assertEquals(0, KleinWellStyle.toneIndex(0, 1))
        assertEquals(0, KleinWellStyle.toneIndex(5, 0))
    }

    @Test
    fun dindingMakinGelapKeLantaiUntukSetiapSisi() {
        val steps = KleinSpec.WELL_STEPS
        for (side in KleinSide.entries) {
            val levels = (0 until steps).map { contrast(KleinWellStyle.wallRgb(it, steps, side), KleinTone.VOID) }
            for (i in 0 until levels.size - 1) {
                assertTrue("sisi $side cincin $i tidak lebih terang dari ${i + 1}: $levels", levels[i] > levels[i + 1])
            }
        }
    }

    @Test
    fun cahayaKiriAtasDindingBawahDanKananTerang() {
        for (ring in 0 until KleinSpec.WELL_STEPS - 1) {
            val steps = KleinSpec.WELL_STEPS
            val lv = KleinSide.entries.associateWith { contrast(KleinWellStyle.wallRgb(ring, steps, it), KleinTone.VOID) }
            val bottom = lv.getValue(KleinSide.BOTTOM)
            val right = lv.getValue(KleinSide.RIGHT)
            val left = lv.getValue(KleinSide.LEFT)
            val top = lv.getValue(KleinSide.TOP)
            assertTrue("cincin $ring: $lv", bottom >= right && right >= left && left >= top && bottom > top)
        }
    }

    // ---- Geometri sumur ----

    private fun build(vx: Float, vy: Float, steps: Int = KleinSpec.WELL_STEPS, divisions: Int = KleinSpec.WELL_DIVISIONS): KleinWell =
        KleinWellGeometry.build(KleinRect(0f, 0f, w, h), vx, vy, steps, KleinSpec.WELL_FALLOFF, divisions)

    private val vanishingPoints = listOf(
        w * 0.5f to h * 0.5f, w * 0.78f to h * 0.2f, 0f to 0f, w to h, -50f to 5000f
    )

    @Test
    fun bingkaiSumurBersarangKetat() {
        for ((vx, vy) in vanishingPoints) {
            val well = build(vx, vy)
            assertEquals(KleinSpec.WELL_STEPS + 1, well.frames.size)
            for (k in 0 until well.frames.size - 1) {
                val o = well.frames[k]
                val i = well.frames[k + 1]
                assertTrue(i.left >= o.left - EPS && i.top >= o.top - EPS && i.right <= o.right + EPS && i.bottom <= o.bottom + EPS)
                assertTrue("bingkai $k tak menyusut", i.width < o.width && i.height < o.height)
            }
        }
    }

    @Test
    fun jarakBingkaiMenyusutKeArahTitikLenyap() {
        val gaps = build(w / 2f, h / 2f).frames.zipWithNext { a, b -> a.width - b.width }
        for (i in 0 until gaps.size - 1) assertTrue("celah tak menyusut: $gaps", gaps[i] > gaps[i + 1])
    }

    @Test
    fun dindingDanLantaiMenubinSeluruhKotakLuar() {
        for ((vx, vy) in vanishingPoints) {
            val well = build(vx, vy)
            assertEquals(4 * KleinSpec.WELL_STEPS, well.walls.size)
            assertTrue(well.walls.all { it.quad.size == 4 })
            val total = well.walls.sumOf { area(it.quad) } + rectArea(well.floor)
            val outer = w.toDouble() * h
            assertTrue("luas $total != $outer di ($vx,$vy)", abs(total - outer) / outer < 1e-4)
        }
    }

    @Test
    fun setiapSinarLurusMenujuTitikLenyap() {
        for ((vx, vy) in vanishingPoints) {
            val well = build(vx, vy)
            val px = vx.coerceIn(0f, w).toDouble()
            val py = vy.coerceIn(0f, h).toDouble()
            assertEquals(4 * KleinSpec.WELL_DIVISIONS, well.rays.size)
            for (ray in well.rays) {
                val dx = (ray.b.x - ray.a.x).toDouble()
                val dy = (ray.b.y - ray.a.y).toDouble()
                val len = hypot(dx, dy)
                if (len < EPS) continue
                val dist = abs(dx * (py - ray.a.y) - dy * (px - ray.a.x)) / len
                assertTrue("sinar menyimpang $dist px dari titik lenyap ($vx,$vy)", dist < 0.05)
            }
        }
    }

    @Test
    fun sinarSudutBermulaDariEmpatSudutKotakLuar() {
        val well = build(w / 2f, h / 2f, divisions = 1)
        assertEquals(4, well.rays.size)
        val starts = well.rays.map { it.a.x to it.a.y }.toSet()
        assertEquals(setOf(0f to 0f, w to 0f, w to h, 0f to h), starts)
    }

    @Test
    fun sumurKasusTepiTetapHingga() {
        val flat = build(w / 2f, h / 2f, steps = 0)
        assertEquals(1, flat.frames.size)
        assertTrue(flat.walls.isEmpty() && flat.rays.isEmpty())
        val empty = KleinWellGeometry.build(KleinRect(0f, 0f, 0f, 0f), 0f, 0f, 5, KleinSpec.WELL_FALLOFF, 4)
        assertTrue(empty.walls.isEmpty() && empty.rays.isEmpty() && empty.frames.size == 1)
        val negativeFalloff = KleinWellGeometry.build(KleinRect(0f, 0f, w, h), w / 2f, h / 2f, 3, -2f, 0)
        assertTrue(negativeFalloff.frames.all { listOf(it.left, it.top, it.right, it.bottom).all(Float::isFinite) })
        assertEquals(4, negativeFalloff.rays.size)
        val negativeSteps = build(w / 2f, h / 2f, steps = -3)
        assertEquals(0, negativeSteps.steps)
    }

    // ---- Bentuk anti-mainstream ----

    private val boxes = listOf(
        984f to 360f, 316f to 128f, 12f to 12f, 40f to 200f, 1f to 1f
    )

    @Test
    fun bentukSelaluDiDalamKotakTanpaTitikKembar() {
        for (kind in KleinShapeKind.entries) {
            for (density in densities) {
                for ((bw, bh) in boxes) {
                    val pts = KleinOutlineGeometry.polygon(kind, bw, bh, density, rtl = false)
                    assertTrue("$kind kosong", pts.size >= 5)
                    assertTrue(pts.all { it.x in 0f..bw && it.y in 0f..bh })
                    for (i in pts.indices) {
                        val a = pts[i]
                        val b = pts[(i + 1) % pts.size]
                        assertFalse("$kind titik kembar di $i (${bw}x$bh d$density)", a.x == b.x && a.y == b.y)
                    }
                    val ratio = area(pts) / (bw.toDouble() * bh)
                    assertTrue("$kind luas $ratio", ratio > 0.5 && ratio < 1.0)
                }
            }
        }
    }

    @Test
    fun jumlahTitikBentukSesuaiRancangan() {
        val expected = mapOf(KleinShapeKind.CARD to 7, KleinShapeKind.SLAB to 5, KleinShapeKind.PLATE to 6)
        for ((kind, count) in expected) {
            assertEquals(kind.name, count, KleinOutlineGeometry.polygon(kind, 984f, 360f, 3f, rtl = false).size)
        }
    }

    @Test
    fun potonganSudutSelaluTepat45Derajat() {
        val slab = KleinOutlineGeometry.polygon(KleinShapeKind.SLAB, 984f, 360f, 3f, rtl = false)
        val a = slab[2]
        val b = slab[3]
        assertEquals(abs(b.x - a.x), abs(b.y - a.y), 0.001f)
        assertEquals(KleinSpec.SLAB_CUT_DP * 3f, abs(b.x - a.x), 0.001f)
        val card = KleinOutlineGeometry.polygon(KleinShapeKind.CARD, 984f, 360f, 3f, rtl = false)
        assertEquals(abs(card[5].x - card[4].x), abs(card[5].y - card[4].y), 0.001f)
        val plate = KleinOutlineGeometry.polygon(KleinShapeKind.PLATE, 984f, 360f, 3f, rtl = false)
        assertEquals(abs(plate[2].x - plate[1].x), abs(plate[2].y - plate[1].y), 0.001f)
        assertEquals(abs(plate[5].x - plate[4].x), abs(plate[5].y - plate[4].y), 0.001f)
    }

    @Test
    fun gigitanKartuPersegiDiKiriAtas() {
        val d = 3f
        val p = KleinOutlineGeometry.polygon(KleinShapeKind.CARD, 984f, 360f, d, rtl = false)
        assertEquals(0f, p[0].x, 0.001f)
        assertEquals(KleinSpec.CARD_BITE_DEPTH_DP * d, p[0].y, 0.001f)
        assertEquals(KleinSpec.CARD_BITE_WIDTH_DP * d, p[1].x, 0.001f)
        assertEquals(p[0].y, p[1].y, 0.001f)
        assertEquals(p[1].x, p[2].x, 0.001f)
        assertEquals(0f, p[2].y, 0.001f)
    }

    @Test
    fun rtlMencerminkanTanpaMengubahLuas() {
        for (kind in KleinShapeKind.entries) {
            val ltr = KleinOutlineGeometry.polygon(kind, 984f, 360f, 3f, rtl = false)
            val rtl = KleinOutlineGeometry.polygon(kind, 984f, 360f, 3f, rtl = true)
            assertEquals(ltr.size, rtl.size)
            ltr.indices.forEach {
                assertEquals(984f - ltr[it].x, rtl[it].x, 0.001f)
                assertEquals(ltr[it].y, rtl[it].y, 0.001f)
            }
            assertEquals(area(ltr), area(rtl), 0.01)
        }
    }

    @Test
    fun kotakKosongMenghasilkanPoligonKosong() {
        for (kind in KleinShapeKind.entries) {
            assertTrue(KleinOutlineGeometry.polygon(kind, 0f, 100f, 3f, rtl = false).isEmpty())
            assertTrue(KleinOutlineGeometry.polygon(kind, 100f, -1f, 3f, rtl = true).isEmpty())
        }
    }

    // ---- Ornamen ----

    @Test
    fun percikanEmpatSudutSimetrisDanCekung() {
        val s = KleinMarks.sparkle(100f, 200f, 40f)
        assertEquals(8, s.size)
        assertEquals(140f, s[0].x, 0.001f)
        assertEquals(200f, s[0].y, 0.001f)
        for (i in s.indices) {
            val r = hypot((s[i].x - 100f).toDouble(), (s[i].y - 200f).toDouble())
            assertEquals(if (i % 2 == 0) 40.0 else 8.0, r, 0.01)
        }
        // ujung berurutan terpisah 90 derajat: titik ke-i+2 = titik ke-i diputar 90 derajat terhadap pusat
        for (i in 0 until 6) {
            val dx = (s[i].x - 100f).toDouble()
            val dy = (s[i].y - 200f).toDouble()
            assertEquals(-dy, (s[i + 2].x - 100f).toDouble(), 0.01)
            assertEquals(dx, (s[i + 2].y - 200f).toDouble(), 0.01)
        }
    }

    @Test
    fun sinarMatahariSeragam() {
        val rays = KleinMarks.sunburst(50f, 60f, 10f, 30f, 12)
        assertEquals(12, rays.size)
        for (r in rays) {
            assertEquals(20.0, hypot((r.b.x - r.a.x).toDouble(), (r.b.y - r.a.y).toDouble()), 0.01)
            assertEquals(10.0, hypot((r.a.x - 50f).toDouble(), (r.a.y - 60f).toDouble()), 0.01)
        }
        assertTrue(KleinMarks.sunburst(0f, 0f, 1f, 2f, 0).isEmpty())
        assertTrue(KleinMarks.sunburst(0f, 0f, 1f, 2f, -4).isEmpty())
    }

    // ---- Aturan penempatan & metadata ----

    @Test
    fun aturanSumurMenghindariKartuKecil() {
        val d = 3f
        assertFalse(KleinSpec.showsWell(158f * d, 120f * d, d))
        assertFalse(KleinSpec.showsWell(328f * d, 60f * d, d))
        assertTrue(KleinSpec.showsWell(328f * d, 120f * d, d))
        assertTrue(KleinSpec.MAX_MARKS_PER_CARD in 1..2)
    }

    @Test
    fun metadataTemaTerdaftarDiVcThemeId() {
        assertTrue(KleinMeta.KEY.isNotBlank() && KleinMeta.LABEL.isNotBlank() && KleinMeta.TAGLINE.isNotBlank())
        assertEquals(VcThemeId.KLEIN, VcThemeId.fromKey(KleinMeta.KEY))
        assertEquals(KleinMeta.KEY, VcThemeId.KLEIN.key)
        assertEquals(1, VcThemeId.entries.count { it.key == KleinMeta.KEY })
        assertEquals(3, KleinMeta.SWATCH_ARGB.size)
        assertEquals(KleinMeta.SWATCH_ARGB, VcThemeId.KLEIN.swatchArgb)
        assertTrue(KleinMeta.SWATCH_ARGB.all { (it ushr 24) == 0xFFL })
        assertEquals(0xFF000000L or KleinTone.KLEIN.toLong(), KleinMeta.SWATCH_ARGB.first())
    }

    @Test
    fun spesifikasiBrutalisKonsisten() {
        assertTrue(KleinSpec.HAIRLINE_DP < KleinSpec.BORDER_DP)
        assertTrue(KleinSpec.SHADOW_OFFSET_DP >= KleinSpec.BORDER_DP)
        assertTrue(KleinSpec.CARD_WELL_STEPS < KleinSpec.WELL_STEPS)
    }

    // ---- Siklus inisialisasi statis (SpotBugs IC_INIT_CIRCULARITY, CI run 76) ----

    @Test
    fun paletteTerisiPenuhOpakSamaDenganNada() {
        fun opaque(rgb: Int) = Color(rgb or 0xFF000000.toInt())
        val expected = listOf(
            KleinPalette.Void to KleinTone.VOID,
            KleinPalette.BevelDark to KleinTone.BEVEL_DARK,
            KleinPalette.Abyssal to KleinTone.ABYSSAL,
            KleinPalette.Recess to KleinTone.RECESS,
            KleinPalette.Stack to KleinTone.STACK,
            KleinPalette.Slate to KleinTone.SLATE,
            KleinPalette.SlateHigh to KleinTone.SLATE_HIGH,
            KleinPalette.Rim to KleinTone.RIM,
            KleinPalette.BevelMid to KleinTone.BEVEL_MID,
            KleinPalette.BevelLight to KleinTone.BEVEL_LIGHT,
            KleinPalette.KleinDeep to KleinTone.KLEIN_DEEP,
            KleinPalette.KleinCavity to KleinTone.KLEIN_CAVITY,
            KleinPalette.KleinMid to KleinTone.KLEIN_MID,
            KleinPalette.Klein to KleinTone.KLEIN,
            KleinPalette.KleinRim to KleinTone.KLEIN_RIM,
            KleinPalette.Azure to KleinTone.AZURE,
            KleinPalette.Cryo to KleinTone.CRYO,
            KleinPalette.Sky to KleinTone.SKY,
            KleinPalette.Silver to KleinTone.SILVER,
            KleinPalette.Ice to KleinTone.ICE
        )
        assertEquals(20, expected.size)
        for ((color, rgb) in expected) {
            assertEquals("palet harus terisi penuh dan opak (bukan nol akibat urutan inisialisasi statis)", opaque(rgb), color)
            assertEquals(opaque(rgb), KleinTone.color(rgb))
        }
    }

    @Test
    fun sumberPaletteTanpaFungsiTingkatAtasKleinThemeKt() {
        val src = source("KleinTheme.kt") ?: return
        val start = src.indexOf("internal object KleinPalette")
        assertTrue("objek KleinPalette harus ada", start >= 0)
        val end = src.indexOf("\n}\n", start)
        assertTrue("akhir objek KleinPalette harus ditemukan", end > start)
        val block = src.substring(start, end)
        assertTrue("KleinPalette membangun warna lewat KleinTone.color", block.contains("KleinTone.color("))
        assertFalse(
            "KleinPalette tidak boleh memanggil fungsi tingkat-atas KleinThemeKt (skema memakai palet = siklus inisialisasi)",
            block.contains("kleinColor(")
        )
        assertFalse("tak ada pembangun warna tingkat-atas di KleinThemeKt", src.contains("fun kleinColor"))
    }

    // ---- Panduan v4: palet, ekstrusi, bevel, bekisting, variasi, latar ----

    @Test
    fun paletMengikutiPanduanV4() {
        assertEquals(0x070B14, KleinTone.BASE)
        assertEquals(0x111827, KleinTone.SURFACE)
        assertEquals(0x0038FF, KleinTone.KLEIN)
        assertEquals(0xF1F5F9, KleinTone.TEXT_PRIMARY)
        assertEquals(0xCBD5E1, KleinTone.TEXT_MUTED)
        assertEquals(0x38BDF8, KleinTone.CRYO)
        assertEquals(0x03050A, KleinTone.VOID)
        assertEquals(0x1E293B, KleinTone.RIM)
        assertEquals(0x001A75, KleinTone.KLEIN_CAVITY)
        assertEquals(0x3B82F6, KleinTone.KLEIN_RIM)
        assertEquals(0x00135C, KleinTone.KLEIN_DEEP)
        assertEquals(0x001F8F, KleinTone.KLEIN_MID)
        assertTrue("tanpa putih murni untuk highlight bevel", spectrum.none { it == 0xFFFFFF })
    }

    @Test
    fun teksTerbacaDiAtasWashStatusSemanticApp() {
        val statusColors = listOf(0x34C759, 0xFF9500, 0xFF3B30, 0x30D158, 0xFF9F0A, 0xFF453A)
        for (rgb in statusColors) {
            val wash = KleinReadability.accentWash(rgb)
            assertTrue("wash status #${rgb.toString(16)}", contrast(KleinTone.TEXT_MUTED, wash) >= KleinReadability.AA_MIN_CONTRAST)
            assertTrue(contrast(KleinTone.TEXT_PRIMARY, wash) >= KleinReadability.AA_MIN_CONTRAST)
        }
    }

    @Test
    fun titikHalftoneTetapTerbacaDiAtasLempeng() {
        val dot = KleinReadability.halftoneDot()
        assertTrue(contrast(KleinTone.TEXT_MUTED, dot) >= KleinReadability.AA_MIN_CONTRAST)
        assertTrue(KleinReadability.HALFTONE_ALPHA in 0.1f..0.4f)
    }

    private val cardPoints = KleinOutlineGeometry.polygon(KleinShapeKind.CARD, 984f, 360f, 3f, rtl = false)

    @Test
    fun bevelMemisahkanSisiTerangDanGelap() {
        val edges = KleinBevel.split(cardPoints)
        assertEquals(4, edges.lit.size)
        assertEquals(3, edges.dark.size)
        assertTrue("sisi atas terang", edges.lit.any { it.a.y == 0f && it.b.y == 0f })
        assertTrue("sisi kiri terang", edges.lit.any { it.a.x == 0f && it.b.x == 0f })
        assertTrue("sisi kanan gelap", edges.dark.any { it.a.x == 984f && it.b.x == 984f })
        assertTrue("sisi bawah gelap", edges.dark.any { it.a.y == 360f && it.b.y == 360f })
        val cut = edges.dark.first { it.a.x != it.b.x && it.a.y != it.b.y }
        assertEquals(abs(cut.b.x - cut.a.x), abs(cut.b.y - cut.a.y), 0.001f)
    }

    @Test
    fun bevelRtlTetapMenghadapCahayaKiriAtas() {
        val rtl = KleinOutlineGeometry.polygon(KleinShapeKind.CARD, 984f, 360f, 3f, rtl = true)
        assertTrue(KleinPolygons.signedArea(rtl) < 0f)
        val edges = KleinBevel.split(rtl)
        assertEquals(4, edges.lit.size)
        assertEquals(3, edges.dark.size)
        assertTrue("sisi atas tetap terang", edges.lit.any { it.a.y == 0f && it.b.y == 0f })
        assertTrue("sisi kanan (cermin) gelap", edges.dark.any { it.a.x == 984f && it.b.x == 984f })
        assertTrue("sisi kiri (cermin) terang", edges.lit.any { it.a.x == 0f && it.b.x == 0f })
    }

    @Test
    fun sapuanEkstrusiSatuSalinanDanSatuJajarGenjangPerSisi() {
        val t = 12f
        val polys = KleinExtrusion.sweep(cardPoints, t)
        assertEquals(cardPoints.size + 1, polys.size)
        assertTrue("semua berorientasi positif", polys.all { KleinPolygons.signedArea(it) >= 0f })
        val copy = polys.first()
        assertEquals(cardPoints.size, copy.size)
        cardPoints.forEachIndexed { i, p ->
            assertEquals(p.x + t, copy[i].x, 0.001f)
            assertEquals(p.y + t, copy[i].y, 0.001f)
        }
        val maxX = polys.maxOf { poly -> poly.maxOf { it.x } }
        val maxY = polys.maxOf { poly -> poly.maxOf { it.y } }
        assertEquals(cardPoints.maxOf { it.x } + t, maxX, 0.001f)
        assertEquals(cardPoints.maxOf { it.y } + t, maxY, 0.001f)
        assertTrue(polys.all { poly -> poly.all { it.x >= -0.001f && it.y >= -0.001f } })
        assertTrue(KleinExtrusion.sweep(cardPoints, 0f).isEmpty())
        assertTrue(KleinExtrusion.sweep(cardPoints.take(2), 5f).isEmpty())
    }

    @Test
    fun lapisEkstrusiDariJauhKeDekatDanSesuaiPanduan() {
        for (tier in KleinSlabTier.entries) {
            val offsets = tier.bands.map { it.offsetDp }
            for (i in 0 until offsets.size - 1) assertTrue("${tier.name} tak menurun: $offsets", offsets[i] > offsets[i + 1])
            assertEquals("${tier.name} tebal total = lapis terjauh", tier.extrudeDp, offsets.first(), 0.001f)
        }
        assertEquals(KleinSpec.PLAIN_EXTRUDE_DP, KleinSlabTier.PLAIN.extrudeDp, 0.001f)
        assertEquals(KleinSpec.HERO_EXTRUDE_DP, KleinSlabTier.HERO.extrudeDp, 0.001f)
        assertEquals(3, KleinSlabTier.HERO.bands.size)
        assertEquals(KleinTone.ICE, KleinSlabTier.HERO.bands.first().rgb)
        assertEquals(KleinTone.KLEIN, KleinSlabTier.HERO.bands[1].rgb)
        assertEquals(KleinTone.KLEIN, KleinSlabTier.PLAIN.bands.first().rgb)
        assertTrue(KleinSlabTier.HERO.iceFrame && !KleinSlabTier.PLAIN.iceFrame)
    }

    @Test
    fun lubangBekistingDiEmpatSudutDiDalamWajah() {
        for (density in densities) {
            val faceW = 328f * density
            val faceH = 120f * density
            val holes = KleinTies.rects(faceW, faceH, density)
            assertEquals(4, holes.size)
            for (r in holes) {
                assertTrue(r.left >= 0f && r.top >= 0f && r.right <= faceW && r.bottom <= faceH)
                assertEquals(KleinSpec.TIE_HOLE_DP * density, r.width, 0.001f)
                assertEquals(KleinSpec.TIE_HOLE_DP * density, r.height, 0.001f)
            }
            assertTrue("lubang kiri-atas di bawah gigitan", holes[0].top >= KleinSpec.CARD_BITE_DEPTH_DP * density)
            assertTrue(KleinTies.rects(150f * density, 120f * density, density).isEmpty())
            assertTrue(KleinTies.rects(328f * density, 50f * density, density).isEmpty())
        }
    }

    @Test
    fun variasiOrnamenDeterministikDanDiDalamWajah() {
        val fw = 984f
        val fh = 360f
        val d = 3f
        for (seed in 0 until 400) {
            val a = KleinVariety.pick(seed, fw, fh, d)
            val b = KleinVariety.pick(seed, fw, fh, d)
            assertEquals(a.size, b.size)
            assertTrue("maks ${KleinSpec.MAX_MARKS_PER_CARD}", a.size <= KleinSpec.MAX_MARKS_PER_CARD)
            for (i in a.indices) {
                assertEquals(a[i].kind, b[i].kind)
                assertEquals(a[i].rect.left, b[i].rect.left, 0f)
                assertEquals(a[i].rect.top, b[i].rect.top, 0f)
                val r = a[i].rect
                assertTrue("seed $seed di luar wajah: ${a[i].kind}", r.left >= 0f && r.top >= 0f && r.right <= fw && r.bottom <= fh)
            }
            if (a.size == 2) {
                assertTrue("bentuk kedua harus beda", a[0].kind != a[1].kind)
                assertTrue("GROOVE selalu tunggal", a.none { it.kind == KleinMarkKind.GROOVE })
                assertFalse("ornamen bertabrakan", KleinVariety.overlaps(a[0].rect, a[1].rect, 0f))
            }
        }
    }

    @Test
    fun variasiOrnamenBenarBenarBervariasiAntarKartu() {
        val picks = (0 until 400).map { KleinVariety.pick(it, 984f, 360f, 3f) }
        val kinds = picks.flatMap { list -> list.map { it.kind } }.toSet()
        assertTrue("jenis ornamen terlihat: $kinds", kinds.size >= 6)
        val none = picks.count { it.isEmpty() } / 400.0
        val two = picks.count { it.size == 2 } / 400.0
        assertTrue("kartu tanpa ornamen = $none", none > 0.05 && none < 0.30)
        assertTrue("kartu dua ornamen = $two", two > 0.05)
        val lefts = picks.flatMap { list -> list.map { it.rect.left.toInt() } }.toSet()
        assertTrue("posisi beragam: ${lefts.size}", lefts.size > 20)
        val tops = picks.flatMap { list -> list.map { it.rect.top.toInt() } }.toSet()
        assertTrue("posisi vertikal beragam: ${tops.size}", tops.size > 20)
    }

    @Test
    fun ornamenMenghormatiUkuranWajah() {
        val d = 3f
        assertTrue((0 until 50).all { KleinVariety.pick(it, 158f * d, 120f * d, d).isEmpty() })
        assertTrue((0 until 50).all { KleinVariety.pick(it, 328f * d, 60f * d, d).isEmpty() })
        for (seed in 0 until 200) {
            for (m in KleinVariety.pick(seed, 328f * d, 80f * d, d)) {
                assertTrue("${m.kind} terlalu tinggi untuk 80 dp", m.kind.minFaceHeightDp <= 80f)
                assertTrue(m.kind != KleinMarkKind.WELL)
            }
        }
    }

    @Test
    fun angkaTujuhSegmenUntukUkiranStensil() {
        assertEquals(7, KleinSegments.digitRects(8, 0f, 0f, 20f, 28f, 4f).size)
        assertEquals(2, KleinSegments.digitRects(1, 0f, 0f, 20f, 28f, 4f).size)
        assertEquals(3, KleinSegments.digitRects(7, 0f, 0f, 20f, 28f, 4f).size)
        assertEquals(5, KleinSegments.digitRects(2, 0f, 0f, 20f, 28f, 4f).size)
        assertEquals(6, KleinSegments.digitRects(6, 0f, 0f, 20f, 28f, 4f).size)
        val box = KleinRect(10f, 20f, 58f, 48f)
        val glyphs = KleinSegments.textRects("26", box, 6f, 3.5f)
        assertEquals(11, glyphs.size)
        assertTrue(glyphs.all { it.left >= box.left - EPS && it.top >= box.top - EPS && it.right <= box.right + EPS && it.bottom <= box.bottom + EPS })
        assertTrue(KleinSegments.textRects("ab", box, 6f, 3.5f).isEmpty())
    }

    @Test
    fun tataLetakLatarDeterministikDanTerbatas() {
        val bw = 1080f
        val bh = 2400f
        val u = 3f
        val well = KleinBackdropGeometry.well(bw, bh)
        assertEquals(KleinSpec.WELL_STEPS + 1, well.frames.size)
        assertEquals(4 * KleinSpec.WELL_DIVISIONS, well.rays.size)
        val shards = KleinBackdropGeometry.shards(bw, bh)
        assertEquals(2, shards.size)
        assertTrue(shards.all { it.size == 4 })
        val crosses = KleinBackdropGeometry.crosses(bw, bh, u)
        assertTrue(crosses.isNotEmpty() && crosses.size % 2 == 0)
        assertTrue(crosses.all { it.a.x in -50f..(bw + 50f) && it.a.y in -50f..(bh + 50f) })
        val specks = KleinBackdropGeometry.specks(bw, bh, u)
        assertEquals(1920, specks.size)
        assertTrue(specks.size <= KleinBackdropGeometry.SPECK_MAX)
        assertTrue(specks.all { it.x in 0f..bw && it.y in 0f..bh })
        val again = KleinBackdropGeometry.specks(bw, bh, u)
        assertEquals(specks.first().x, again.first().x, 0f)
        assertEquals(specks.last().y, again.last().y, 0f)
        assertTrue(KleinBackdropGeometry.specks(0f, bh, u).isEmpty())
        assertTrue(KleinBackdropGeometry.crosses(0f, 0f, u).isEmpty())
    }

    // ---- Pagar sumber ----

    private fun sourceRel(rel: String): String? {
        val module = listOf(File("."), File("app")).firstOrNull { File(it, "src/main/java").isDirectory } ?: return null
        val file = File(module, "src/main/java/com/voltcare/app/$rel")
        return if (file.isFile) file.readText() else null
    }

    @Test
    fun sumberKleinTanpaEfekBeratRuntime() {
        val files = listOf("KleinTheme.kt", "KleinWell.kt", "KleinRelief.kt", "KleinWiring.kt").mapNotNull { source(it) }
        if (files.isEmpty()) return
        for (src in files) {
            assertTrue("tanpa blur/efek berat runtime", !src.contains("RenderEffect") && !src.contains("BlurMaskFilter"))
            assertTrue("tanpa bayangan lembut bawaan (pakai bayangan keras bergeser)", !src.contains(".shadow("))
            assertTrue("tanpa shader/gradien (brutalis = isian datar)", !src.contains("Brush.") && !src.contains("Shader"))
            assertTrue("tanpa android.graphics (berkas murni)", !src.contains("import android.graphics"))
            assertTrue("tanpa putih murni untuk highlight bevel", !src.contains("0xFFFFFFFF") && !src.contains("Color.White"))
        }
    }

    @Test
    fun wiringKleinTersambungKeTemaKartuDanNavbar() {
        val theme = sourceRel("ui/theme/Theme.kt") ?: return
        val card = sourceRel("ui/components/VcComponents.kt") ?: return
        val nav = sourceRel("ui/components/DepthNavBar.kt") ?: return
        assertTrue("VcThemeId.KLEIN terdaftar", theme.contains("KLEIN(KleinMeta.KEY"))
        assertTrue("vcIsKlein ada", theme.contains("fun vcIsKlein()"))
        assertTrue("skema/tipografi/bentuk Klein dipilih", theme.contains("KleinColorScheme") && theme.contains("KleinTypography") && theme.contains("KleinM3Shapes"))
        assertTrue("latar Klein dibungkus selalu (struktur sama)", theme.contains("KleinBackdrop(enabled = klein"))
        assertTrue("ikon bar terang saat Klein", theme.contains("!klein"))
        assertTrue("VcCard bercabang ke KleinCard", card.contains("if (vcIsKlein())") && card.contains("KleinCard("))
        assertTrue("navbar punya palet + badan Klein", nav.contains("KleinNavColors") && nav.contains("kleinNavBody()") && nav.contains("drawKleinNavWell("))
    }

    @Test
    fun kartuKleinUrutanModifierBenar() {
        val src = sourceRel("ui/theme/KleinWiring.kt") ?: return
        val start = src.indexOf("internal fun KleinCard(")
        assertTrue(start >= 0)
        val body = src.substring(start)
        val slab = body.indexOf(".kleinSlab(")
        val pad = body.indexOf(".absolutePadding(")
        val clip = body.indexOf(".clip(KleinShapes.Card)")
        assertTrue("urutan: gambar -> padding ekstrusi -> klip wajah", slab in 0 until pad && pad < clip)
        assertTrue("bingkai digambar SETELAH isi", src.indexOf("drawContent()") < src.indexOf("drawKleinSlabFrame(paint, unit)"))
        assertTrue("padding absolut (tak terbalik di RTL)", src.contains("absolutePadding(right"))
    }

    private companion object {
        const val EPS = 1e-3f
    }
}

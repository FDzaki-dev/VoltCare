package com.voltcare.app

import androidx.compose.ui.graphics.Color
import com.voltcare.app.ui.theme.GlassReadability
import com.voltcare.app.ui.theme.KleinBackdropGeometry
import com.voltcare.app.ui.theme.KleinBevel
import com.voltcare.app.ui.theme.KleinColorScheme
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
import com.voltcare.app.ui.theme.KleinShapes
import com.voltcare.app.ui.theme.KleinSide
import com.voltcare.app.ui.theme.KleinSlabTier
import com.voltcare.app.ui.theme.KleinSpec
import com.voltcare.app.ui.theme.KleinTies
import com.voltcare.app.ui.theme.KleinTone
import com.voltcare.app.ui.theme.KleinVariety
import com.voltcare.app.ui.theme.KleinWell
import com.voltcare.app.ui.theme.KleinWellGeometry
import com.voltcare.app.ui.theme.KleinWellStyle
import com.voltcare.app.ui.theme.ReliefFamilies
import com.voltcare.app.ui.theme.ReliefLadder
import com.voltcare.app.ui.theme.ReliefPush
import com.voltcare.app.ui.theme.ReliefSilhouette
import com.voltcare.app.ui.theme.ReliefText
import com.voltcare.app.ui.theme.ReliefTone
import com.voltcare.app.ui.theme.VcThemeId
import com.voltcare.app.ui.theme.kleinMarkKinds
import com.voltcare.app.ui.theme.reliefColorSchemeFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        KleinTone.VOID, KleinTone.WALL_DARK, KleinTone.RECESS, KleinTone.BASE, KleinTone.KLEIN_BORDER, KleinTone.SLATE,
        KleinTone.KLEIN_INSET, KleinTone.KLEIN_ETCH, KleinTone.KLEIN_WALL, KleinTone.SLATE_HIGH, KleinTone.RIM, KleinTone.KLEIN,
        KleinTone.BEVEL_LIGHT, KleinTone.KLEIN_HOVER, KleinTone.KLEIN_RIM, KleinTone.MUTED, KleinTone.FROST, KleinTone.ALABASTER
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
        val all = spectrum + listOf(KleinTone.KLEIN_ETCH_DARK)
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
            Triple("onPrimary di primary", KleinTone.VOID, KleinTone.FROST),
            Triple("onPrimaryContainer", KleinTone.ALABASTER, KleinTone.KLEIN),
            Triple("onSecondary", KleinTone.VOID, KleinTone.MUTED),
            Triple("onTertiary", KleinTone.VOID, KleinTone.ALABASTER),
            Triple("onSecondaryContainer", KleinTone.ON_SECONDARY_CONTAINER, KleinTone.SECONDARY_CONTAINER),
            Triple("onTertiaryContainer", KleinTone.ON_TERTIARY_CONTAINER, KleinTone.TERTIARY_CONTAINER),
            Triple("onErrorContainer", KleinTone.ON_ERROR_CONTAINER, KleinTone.ERROR_CONTAINER),
            Triple("inversePrimary di inverseSurface", KleinTone.KLEIN, KleinTone.ALABASTER),
            Triple("primary sebagai teks di kartu", KleinTone.FROST, KleinTone.SURFACE_HIGHEST),
            Triple("primary sebagai teks di dialog", KleinTone.FROST, KleinTone.SURFACE_HIGH),
            Triple("primary sebagai teks di medan", KleinTone.FROST, KleinTone.BASE),
            Triple("secondary sebagai teks di medan", KleinTone.MUTED, KleinTone.BASE),
            Triple("tertiary sebagai teks di medan", KleinTone.ALABASTER, KleinTone.BASE),
            Triple("teks alabaster di FAB Klein", KleinTone.ALABASTER, KleinTone.KLEIN),
            Triple("tab aktif alabaster di sumur Klein", KleinTone.ALABASTER, KleinTone.KLEIN),
            Triple("tab diam muted di badan navbar", KleinTone.MUTED, KleinTone.SLATE)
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
        assertTrue(contrast(KleinTone.TEXT_PRIMARY, KleinTone.SURFACE) >= ui)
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

    // ---- Siluet per keluarga tema relief (Batch 1.0.85) ----

    private fun inside(points: List<KleinPt>, x: Float, y: Float): Boolean {
        var result = false
        var j = points.size - 1
        for (i in points.indices) {
            val a = points[i]
            val b = points[j]
            if ((a.y > y) != (b.y > y) && x < (b.x - a.x) * (y - a.y) / (b.y - a.y) + a.x) result = !result
            j = i
        }
        return result
    }

    @Test
    fun siluetKeluargaSelaluDiDalamKotakSearahJarumJamDanTertutupSimetrisRtl() {
        for (silhouette in ReliefSilhouette.entries) {
            for (kind in KleinShapeKind.entries) {
                for (density in densities) {
                    for ((bw, bh) in boxes) {
                        val tag = "$silhouette/$kind ${bw}x$bh d$density"
                        val pts = KleinOutlineGeometry.polygon(kind, bw, bh, density, rtl = false, silhouette = silhouette)
                        assertTrue("$tag terlalu sedikit titik", pts.size >= 5)
                        assertTrue("$tag di luar kotak", pts.all { it.x in 0f..bw && it.y in 0f..bh })
                        assertTrue("$tag harus searah jarum jam", KleinPolygons.signedArea(pts) > 0f)
                        for (i in pts.indices) {
                            val a = pts[i]
                            val b = pts[(i + 1) % pts.size]
                            assertFalse("$tag titik kembar di $i", a.x == b.x && a.y == b.y)
                        }
                        val ratio = area(pts) / (bw.toDouble() * bh)
                        assertTrue("$tag luas $ratio", ratio > 0.5 && ratio < 1.0)
                        val mirrored = KleinOutlineGeometry.polygon(kind, bw, bh, density, rtl = true, silhouette = silhouette)
                        assertEquals("$tag luas cermin RTL", area(pts), area(mirrored), 0.001 * area(pts) + 0.001)
                    }
                }
            }
        }
    }

    @Test
    fun siluetKleinSamaDenganBentukLamaDanSiluetLainBerbeda() {
        for (kind in KleinShapeKind.entries) {
            val legacy = KleinOutlineGeometry.polygon(kind, 984f, 360f, 3f, rtl = false)
            val bite = KleinOutlineGeometry.polygon(kind, 984f, 360f, 3f, rtl = false, silhouette = ReliefSilhouette.KLEIN_BITE)
            assertEquals(legacy.map { it.x to it.y }, bite.map { it.x to it.y })
            val shapes = ReliefSilhouette.entries.map { s ->
                KleinOutlineGeometry.polygon(kind, 984f, 360f, 3f, rtl = false, silhouette = s).map { it.x to it.y }
            }
            assertEquals("$kind: siluet harus unik", ReliefSilhouette.entries.size, shapes.toSet().size)
        }
        for (silhouette in ReliefSilhouette.entries) {
            for (kind in KleinShapeKind.entries) {
                val shape = KleinShapes.of(kind, silhouette)
                assertEquals(kind, shape.kind)
                assertEquals(silhouette, shape.silhouette)
            }
        }
        assertEquals(KleinShapes.Card, KleinShapes.of(KleinShapeKind.CARD, ReliefSilhouette.KLEIN_BITE))
        assertEquals(KleinShapes.Plate, KleinShapes.of(KleinShapeKind.PLATE, ReliefSilhouette.KLEIN_BITE))
    }

    @Test
    fun jumlahTitikSiluetSesuaiRancangan() {
        val card = mapOf(
            ReliefSilhouette.KLEIN_BITE to 7, ReliefSilhouette.DECO_STEP to 12, ReliefSilhouette.GEM_CUT to 8, ReliefSilhouette.FOLDER_TAB to 6
        )
        for ((silhouette, count) in card) {
            assertEquals(silhouette.name, count, KleinOutlineGeometry.polygon(KleinShapeKind.CARD, 984f, 360f, 3f, false, silhouette).size)
        }
        assertEquals(12, KleinOutlineGeometry.polygon(KleinShapeKind.PLATE, 984f, 360f, 3f, false, ReliefSilhouette.DECO_STEP).size)
        assertEquals(8, KleinOutlineGeometry.polygon(KleinShapeKind.PLATE, 984f, 360f, 3f, false, ReliefSilhouette.GEM_CUT).size)
        assertEquals(5, KleinOutlineGeometry.polygon(KleinShapeKind.PLATE, 984f, 360f, 3f, false, ReliefSilhouette.FOLDER_TAB).size)
    }

    @Test
    fun lubangBekistingTetapDiDalamWajahUntukSemuaSiluet() {
        for (silhouette in ReliefSilhouette.entries) {
            for (density in densities) {
                val faceW = 360f * density
                val faceH = 140f * density
                val pts = KleinOutlineGeometry.polygon(KleinShapeKind.CARD, faceW, faceH, density, rtl = false, silhouette = silhouette)
                val ties = KleinTies.rects(faceW, faceH, density)
                assertEquals(4, ties.size)
                for (r in ties) {
                    for ((x, y) in listOf(r.left to r.top, r.right to r.top, r.left to r.bottom, r.right to r.bottom)) {
                        assertTrue("$silhouette d$density lubang di luar wajah ($x,$y)", inside(pts, x, y))
                    }
                }
            }
        }
    }

    @Test
    fun skemaWarnaReliefMemakaiPermukaanFondasiKeluarga() {
        for (f in ReliefFamilies.ALL) {
            val scheme = reliefColorSchemeFor(f)
            val d = f.foundation
            assertEquals("[${f.key}] surface", KleinTone.color(d.raised), scheme.surface)
            assertEquals("[${f.key}] surfaceVariant", KleinTone.color(d.raisedHigh), scheme.surfaceVariant)
            assertEquals("[${f.key}] surfaceContainerLow", KleinTone.color(d.recessed), scheme.surfaceContainerLow)
            assertEquals("[${f.key}] surfaceContainerLowest", KleinTone.color(d.cavity), scheme.surfaceContainerLowest)
            assertEquals("[${f.key}] surfaceContainerHighest", KleinTone.color(d.rim), scheme.surfaceContainerHighest)
            assertEquals("[${f.key}] outlineVariant", KleinTone.color(d.bevelLight), scheme.outlineVariant)
            assertEquals("[${f.key}] onPrimary", KleinTone.color(d.cavity), scheme.onPrimary)
        }
        assertEquals(KleinPalette.Slate, reliefColorSchemeFor(ReliefFamilies.KLEIN).surface)
        assertEquals(KleinPalette.Rim, reliefColorSchemeFor(ReliefFamilies.KLEIN).surfaceContainerHighest)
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
            KleinPalette.WallDark to KleinTone.WALL_DARK,
            KleinPalette.Recess to KleinTone.RECESS,
            KleinPalette.Basalt to KleinTone.BASE,
            KleinPalette.Slate to KleinTone.SLATE,
            KleinPalette.SlateHigh to KleinTone.SLATE_HIGH,
            KleinPalette.Rim to KleinTone.RIM,
            KleinPalette.BevelLight to KleinTone.BEVEL_LIGHT,
            KleinPalette.KleinBorder to KleinTone.KLEIN_BORDER,
            KleinPalette.KleinInset to KleinTone.KLEIN_INSET,
            KleinPalette.KleinEtch to KleinTone.KLEIN_ETCH,
            KleinPalette.KleinEtchDark to KleinTone.KLEIN_ETCH_DARK,
            KleinPalette.KleinWall to KleinTone.KLEIN_WALL,
            KleinPalette.Klein to KleinTone.KLEIN,
            KleinPalette.KleinHover to KleinTone.KLEIN_HOVER,
            KleinPalette.KleinRim to KleinTone.KLEIN_RIM,
            KleinPalette.Frost to KleinTone.FROST,
            KleinPalette.Muted to KleinTone.MUTED,
            KleinPalette.Alabaster to KleinTone.ALABASTER
        )
        assertEquals(19, expected.size)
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

    // ---- Panduan v5 (Calm Dark): palet, ekstrusi, bevel, bekisting, variasi, latar ----

    @Test
    fun paletKleinMengikutiMesinRelief() {
        // Tangga luminansi + garis relief = token mesin kedalaman bersama (Batch 1.0.81, `Modular_3D_Relief_Engine_Spec`).
        assertEquals(0x14171F, KleinTone.BASE)
        assertEquals(0x1D222D, KleinTone.SURFACE)
        assertEquals(0x0C0E12, KleinTone.RECESS)
        assertEquals(0x050608, KleinTone.VOID)
        assertEquals(0x3C4454, KleinTone.BEVEL_LIGHT)
        assertEquals(0x2C3340, KleinTone.RIM)
        assertEquals(0x080A0E, KleinTone.WALL_DARK)
        assertEquals(ReliefTone.CANVAS_BG, KleinTone.BASE)
        assertEquals(ReliefTone.RAISED_BG, KleinTone.SLATE)
        assertEquals(ReliefTone.RECESSED_BG, KleinTone.RECESS)
        assertEquals(ReliefTone.CAVITY_DEEP, KleinTone.VOID)
        assertEquals(ReliefTone.BEVEL_LIGHT, KleinTone.BEVEL_LIGHT)
        assertEquals(ReliefTone.RIM_SEPARATOR, KleinTone.RIM)
        assertEquals(ReliefTone.EXTRUDE_WALL, KleinTone.WALL_DARK)
        // Palet khas Klein tetap panduan v5.
        assertEquals(0x1B3B96, KleinTone.KLEIN)
        assertEquals(0x254AB5, KleinTone.KLEIN_HOVER)
        assertEquals(0xCBD5E1, KleinTone.TEXT_PRIMARY)
        assertEquals(0x94A3B8, KleinTone.TEXT_MUTED)
        assertEquals(0x67B7DC, KleinTone.FROST)
        assertEquals(0x102463, KleinTone.KLEIN_WALL)
        assertEquals(0x4C72D6, KleinTone.KLEIN_RIM)
        assertTrue("tanpa putih murni/silau", spectrum.none { it == 0xFFFFFF || it == 0xF1F5F9 })
        assertTrue("kanvas lebih terang dari dasar cekungan (anti-kamufase)", contrast(KleinTone.BASE, KleinTone.VOID) > contrast(KleinTone.RECESS, KleinTone.VOID))
        assertTrue("lempeng timbul lebih terang dari kanvas", contrast(KleinTone.SLATE, KleinTone.VOID) > contrast(KleinTone.BASE, KleinTone.VOID))
        assertTrue(
            "tangga luminansi Klein sah menurut mesin bersama",
            ReliefLadder.isValid(KleinTone.VOID, KleinTone.RECESS, KleinTone.BASE, KleinTone.SLATE)
        )
    }

    @Test
    fun slotAksenKleinDiisiKeMesinBersama() {
        val accent = KleinPalette.Accent
        assertEquals(KleinTone.KLEIN, accent.accent)
        assertEquals(KleinTone.KLEIN_WALL, accent.wall)
        assertEquals(KleinTone.KLEIN_RIM, accent.rim)
        assertTrue("bibir aksen lebih terang dari dinding aksen", contrast(accent.rim, KleinTone.VOID) > contrast(accent.wall, KleinTone.VOID))
    }

    @Test
    fun keluargaKleinDiMesinTemaSamaPersisDenganKleinTone() {
        val k = ReliefFamilies.KLEIN
        assertEquals(KleinTone.KLEIN, k.accent.accent)
        assertEquals(KleinTone.KLEIN_WALL, k.accent.wall)
        assertEquals(KleinTone.KLEIN_RIM, k.accent.rim)
        assertEquals(KleinTone.KLEIN_HOVER, k.hover)
        assertEquals(KleinTone.KLEIN_INSET, k.inset)
        assertEquals(KleinTone.KLEIN_BORDER, k.border)
        assertEquals(KleinTone.KLEIN_ETCH, k.etch)
        assertEquals(KleinTone.KLEIN_ETCH_DARK, k.etchDark)
        assertEquals(KleinTone.FROST, k.secondary)
        assertEquals(KleinMeta.KEY, k.key)
        assertEquals(KleinMeta.LABEL, k.label)
        assertEquals(KleinMeta.TAGLINE, k.tagline)
        assertEquals(KleinMeta.SWATCH_ARGB, k.swatchArgb)
        assertEquals(KleinWellStyle.RAMP.toList(), k.wellRamp)
        assertEquals(KleinTone.ALABASTER, ReliefText.PRIMARY)
        assertEquals(KleinTone.MUTED, ReliefText.MUTED)
        assertEquals(KleinTone.SLATE_HIGH, ReliefText.SURFACE_HIGH)
        assertEquals(KleinReadability.ACCENT_WASH, ReliefText.WASH, 0f)
    }

    @Test
    fun blokKleinMemuatTeksUtamaDanSekunder() {
        assertTrue(contrast(KleinTone.TEXT_PRIMARY, KleinTone.KLEIN) >= KleinReadability.AA_MIN_CONTRAST)
        assertTrue(contrast(KleinTone.TEXT_MUTED, KleinTone.KLEIN) >= KleinReadability.LARGE_MIN_CONTRAST)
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
        assertEquals(KleinTone.KLEIN_WALL, dot)
        assertTrue(contrast(KleinTone.TEXT_MUTED, dot) >= KleinReadability.AA_MIN_CONTRAST)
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
    fun lapisEkstrusiDariJauhKeDekatDanSesuaiMesinRelief() {
        for (tier in KleinSlabTier.entries) {
            val offsets = tier.bands.map { it.offsetDp }
            for (i in 0 until offsets.size - 1) assertTrue("${tier.name} tak menurun: $offsets", offsets[i] > offsets[i + 1])
            assertEquals("${tier.name} tebal total = lapis terjauh", tier.extrudeDp, offsets.first(), 0.001f)
            assertEquals("${tier.name} garis kunci luar di lapis terjauh", KleinTone.RIM, tier.bands.first().rgb)
        }
        assertEquals(KleinSpec.PLAIN_EXTRUDE_DP, KleinSlabTier.PLAIN.extrudeDp, 0.001f)
        assertEquals(KleinSpec.HERO_EXTRUDE_DP, KleinSlabTier.HERO.extrudeDp, 0.001f)
        assertEquals(KleinSpec.NAV_EXTRUDE_DP, KleinSlabTier.NAV.extrudeDp, 0.001f)
        assertEquals(5f, KleinSlabTier.PLAIN.extrudeDp, 0.001f)
        assertEquals(4f, KleinSlabTier.HERO.extrudeDp, 0.001f)
        assertEquals(3f, KleinSlabTier.NAV.extrudeDp, 0.001f)
        assertEquals(4f, KleinSlabTier.SHARD.extrudeDp, 0.001f)
        assertEquals(2, KleinSlabTier.PLAIN.bands.size)
        assertEquals(KleinTone.WALL_DARK, KleinSlabTier.PLAIN.bands.last().rgb)
        assertEquals(4f, KleinSlabTier.PLAIN.bands.last().offsetDp, 0.001f)
        assertEquals(2, KleinSlabTier.HERO.bands.size)
        assertEquals("dinding sorotan = Klein Extrude Wall", KleinTone.KLEIN_WALL, KleinSlabTier.HERO.bands.last().rgb)
        assertEquals(3f, KleinSlabTier.HERO.bands.last().offsetDp, 0.001f)
        assertEquals(KleinTone.WALL_DARK, KleinSlabTier.NAV.bands.last().rgb)
        assertTrue("garis pemisah luar ada di tiap lapis terjauh", KleinSlabTier.entries.none { it.bands.first().rgb == KleinTone.WALL_DARK })
        assertTrue(KleinSlabTier.HERO.accentFrame && KleinSlabTier.SHARD.accentFrame)
        assertTrue(!KleinSlabTier.PLAIN.accentFrame && !KleinSlabTier.NAV.accentFrame)
    }

    @Test
    fun bingkaiLempengBerarahCahayaKiriAtas() {
        val plain = KleinSlabTier.PLAIN.frame
        assertEquals(KleinTone.BEVEL_LIGHT, plain.litRgb)
        assertEquals(KleinTone.VOID, plain.darkRgb)
        assertEquals(1.5f, plain.litDp, 0.001f)
        assertEquals(2f, plain.darkDp, 0.001f)
        val hero = KleinSlabTier.HERO.frame
        assertEquals(KleinTone.KLEIN_RIM, hero.litRgb)
        assertEquals(KleinTone.KLEIN_WALL, hero.darkRgb)
        assertTrue("sisi terang lebih terang dari sisi gelap", contrast(hero.litRgb, KleinTone.VOID) > contrast(hero.darkRgb, KleinTone.VOID))
        assertTrue(contrast(plain.litRgb, KleinTone.VOID) > contrast(plain.darkRgb, KleinTone.VOID))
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
        assertTrue("pecahan hanya di talang tepi", shards.all { s -> s.all { it.x <= 0.045f * bw || it.x >= 0.955f * bw } })
        val rect = KleinBackdropGeometry.wellRect(bw, bh)
        assertEquals(bh * KleinBackdropGeometry.WELL_HEIGHT_FRACTION, rect.height, 0.001f)
        assertTrue("sumur tidak menutup seluruh layar (kanvas basalt tampak)", rect.bottom < bh * 0.6f)
        val vx = bw * KleinBackdropGeometry.VANISH_X
        val vy = rect.height * KleinBackdropGeometry.VANISH_Y
        assertTrue("titik lenyap di dalam lantai sumur", vx >= well.floor.left && vx <= well.floor.right && vy >= well.floor.top && vy <= well.floor.bottom)
        assertTrue("lantai di dalam jendela sumur", well.floor.left >= rect.left && well.floor.right <= rect.right && well.floor.bottom <= rect.bottom)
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

    // ---- Latar dan ornamen per keluarga tema relief (Batch 1.0.86) ----

    @Test
    fun tataLetakLatarTiapKeluargaDiDalamLayarDanKleinTakBerubah() {
        val bw = 1080f
        val bh = 2400f
        val u = 3f
        for (f in ReliefFamilies.ALL) {
            val layout = f.backdrop
            val rect = KleinBackdropGeometry.wellRect(bw, bh, layout)
            assertEquals("[${f.key}] tinggi sumur", bh * layout.wellHeightFraction, rect.height, 0.001f)
            assertTrue("[${f.key}] kanvas tetap tampak", rect.bottom < bh * 0.6f)
            val well = KleinBackdropGeometry.well(bw, bh, layout)
            val vx = bw * layout.vanishX
            val vy = rect.height * layout.vanishY
            assertTrue("[${f.key}] titik lenyap di lantai", vx >= well.floor.left && vx <= well.floor.right && vy >= well.floor.top && vy <= well.floor.bottom)
            assertTrue("[${f.key}] lantai di jendela", well.floor.left >= rect.left && well.floor.right <= rect.right && well.floor.bottom <= rect.bottom)
            val shards = KleinBackdropGeometry.shards(bw, bh, layout)
            assertEquals(layout.shards.size, shards.size)
            assertTrue("[${f.key}] pecahan di talang", shards.all { s -> s.size == 4 && s.all { it.x <= 0.045f * bw || it.x >= 0.955f * bw } })
            val crosses = KleinBackdropGeometry.crosses(bw, bh, u, layout)
            assertTrue("[${f.key}] silang", crosses.isNotEmpty() && crosses.size % 2 == 0)
        }
        val klein = ReliefFamilies.KLEIN.backdrop
        assertEquals(KleinBackdropGeometry.WELL_HEIGHT_FRACTION, klein.wellHeightFraction, 0f)
        assertEquals(KleinBackdropGeometry.VANISH_X, klein.vanishX, 0f)
        assertEquals(KleinBackdropGeometry.VANISH_Y, klein.vanishY, 0f)
        assertEquals(KleinBackdropGeometry.GRID_DP, klein.gridDp, 0f)
        assertEquals(
            KleinBackdropGeometry.shards(bw, bh).map { s -> s.map { it.x to it.y } },
            KleinBackdropGeometry.shards(bw, bh, klein).map { s -> s.map { it.x to it.y } }
        )
        assertEquals(
            KleinBackdropGeometry.crosses(bw, bh, u).size,
            KleinBackdropGeometry.crosses(bw, bh, u, klein).size
        )
    }

    @Test
    fun pemilihOrnamenMenghormatiHimpunanTemaDanKleinTakBerubah() {
        assertNull(kleinMarkKinds(ReliefFamilies.KLEIN))
        for (seed in 0 until 60) {
            val legacy = KleinVariety.pick(seed, 984f, 360f, 3f)
            val explicit = KleinVariety.pick(seed, 984f, 360f, 3f, null)
            assertEquals(legacy.map { it.kind to it.rect.left }, explicit.map { it.kind to it.rect.left })
        }
        for (f in ReliefFamilies.ALL.drop(1)) {
            val allowed = kleinMarkKinds(f)
            assertTrue("[${f.key}] himpunan", allowed != null && allowed.size == f.ornaments.size)
            val picks = (0 until 400).map { KleinVariety.pick(it, 984f, 360f, 3f, allowed) }
            assertTrue("[${f.key}] hanya jenis yang diizinkan", picks.all { marks -> marks.all { it.kind in allowed!! } })
            assertTrue("[${f.key}] sebagian besar kartu berornamen", picks.count { it.isNotEmpty() } > 240)
            val seen = picks.flatten().map { it.kind }.toSet()
            assertEquals("[${f.key}] semua jenis izin terpakai", allowed, seen)
            val d = 3f
            assertTrue("[${f.key}] kartu pendek tetap berornamen", (0 until 200).any { KleinVariety.pick(it, 328f * d, 80f * d, d, allowed).isNotEmpty() })
        }
    }

    // ---- Pagar sumber ----

    private fun sourceRel(rel: String): String? {
        val module = listOf(File("."), File("app")).firstOrNull { File(it, "src/main/java").isDirectory } ?: return null
        val file = File(module, "src/main/java/com/voltcare/app/$rel")
        return if (file.isFile) file.readText() else null
    }

    @Test
    fun sumberKleinTanpaEfekBeratRuntime() {
        val files = listOf("KleinTheme.kt", "KleinWell.kt", "KleinRelief.kt", "KleinWiring.kt", "ReliefEngine.kt").mapNotNull { source(it) }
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
        assertTrue("skema/tipografi/bentuk relief dipilih", theme.contains("reliefColorSchemeFor(family)") && theme.contains("KleinTypography") && theme.contains("KleinM3Shapes"))
        assertTrue("latar Klein dibungkus selalu (struktur sama)", theme.contains("KleinBackdrop(enabled = klein"))
        assertTrue("ikon bar terang saat Klein", theme.contains("!klein"))
        assertTrue("VcCard bercabang ke KleinCard", card.contains("if (vcIsKlein())") && card.contains("KleinCard("))
        assertTrue("navbar punya palet + badan Klein", nav.contains("KleinNavColors") && nav.contains("kleinNavBody(") && nav.contains("drawKleinNavWell("))
    }

    @Test
    fun kartuKleinUrutanModifierBenar() {
        val src = sourceRel("ui/theme/KleinWiring.kt") ?: return
        val start = src.indexOf("internal fun KleinCard(")
        assertTrue(start >= 0)
        val body = src.substring(start)
        val slab = body.indexOf(".kleinSlab(")
        val pad = body.indexOf(".absolutePadding(")
        val clip = body.indexOf(".clip(KleinShapes.of(KleinShapeKind.CARD, family.silhouette))")
        assertTrue("urutan: gambar -> padding ekstrusi -> klip wajah", slab in 0 until pad && pad < clip)
        assertTrue("bingkai digambar SETELAH isi", src.indexOf("drawContent()") < src.indexOf("drawKleinSlabFrame(paint, unit)"))
        assertTrue("padding absolut (tak terbalik di RTL)", src.contains("absolutePadding(right"))
    }

    @Test
    fun tingkatTombolDorongSesuaiMesin() {
        val button = KleinSlabTier.BUTTON
        assertEquals(3f, button.extrudeDp, 0.001f)
        assertEquals("jarak tekan = ekstrusi (tombol rata permukaan saat ditekan)", ReliefPush.state(true).translateDp, button.extrudeDp, 0.001f)
        assertTrue(button.accentFrame)
        assertEquals("dinding tombol = Klein Extrude Wall", KleinTone.KLEIN_WALL, button.bands.last().rgb)
        assertEquals(2f, button.bands.last().offsetDp, 0.001f)
        assertEquals(KleinTone.KLEIN_RIM, button.frame.litRgb)
        assertTrue("label Alabaster terbaca di plat Klein", contrast(KleinTone.TEXT_PRIMARY, KleinTone.KLEIN) >= KleinReadability.AA_MIN_CONTRAST)
    }

    // ---- Tema relief baru (Batch 1.0.84): keluarga warna menggerakkan skema, sumur, tingkat lempeng, dan wiring ----

    @Test
    fun skemaWarnaKleinTakBerubahSetelahDibangunDariKeluarga() {
        val s = KleinColorScheme
        assertEquals(KleinPalette.Frost, s.primary)
        assertEquals(KleinPalette.Klein, s.primaryContainer)
        assertEquals(KleinPalette.Klein, s.inversePrimary)
        assertEquals(KleinTone.color(KleinTone.SECONDARY_CONTAINER), s.secondaryContainer)
        assertEquals(KleinTone.color(KleinTone.TERTIARY_CONTAINER), s.tertiaryContainer)
        assertEquals(KleinTone.SECONDARY_CONTAINER, ReliefFamilies.KLEIN.inset)
        assertEquals(KleinTone.TERTIARY_CONTAINER, ReliefFamilies.KLEIN.accent.wall)
        assertEquals(KleinPalette.Slate, s.surface)
        assertEquals(KleinPalette.SlateHigh, s.surfaceVariant)
        assertEquals(KleinPalette.Alabaster, s.onSurface)
        assertEquals(KleinPalette.Muted, s.onSurfaceVariant)
        assertEquals(KleinPalette.Rim, s.surfaceContainerHighest)
        assertEquals(Color.Transparent, s.background)
        assertTrue("Klein memakai skema tunggal yang sama", reliefColorSchemeFor(ReliefFamilies.KLEIN) === s)
    }

    @Test
    fun skemaWarnaTiapTemaReliefMemakaiAksenDanFondasiKeluarga() {
        val primaries = HashSet<Color>()
        for (f in ReliefFamilies.ALL) {
            val s = reliefColorSchemeFor(f)
            assertEquals(KleinTone.color(f.secondary), s.primary)
            assertEquals(KleinTone.color(f.accent.accent), s.primaryContainer)
            assertEquals(KleinTone.color(f.accent.accent), s.inversePrimary)
            assertEquals(KleinTone.color(f.inset), s.secondaryContainer)
            assertEquals(KleinTone.color(f.accent.wall), s.tertiaryContainer)
            assertEquals(KleinTone.color(f.foundation.raised), s.surface)
            assertEquals(KleinTone.color(f.foundation.raisedHigh), s.surfaceVariant)
            assertEquals(KleinColorScheme.onSurface, s.onSurface)
            assertEquals(KleinColorScheme.background, s.background)
            assertEquals(KleinColorScheme.error, s.error)
            assertTrue("[${f.key}] teks primer terbaca di lempeng", contrast(f.secondary, f.foundation.raised) >= KleinReadability.AA_MIN_CONTRAST)
            assertTrue("[${f.key}] label di wadah aksen", contrast(KleinTone.TEXT_PRIMARY, f.accent.accent) >= KleinReadability.AA_MIN_CONTRAST)
            primaries += s.primary
        }
        assertEquals(ReliefFamilies.ALL.size, primaries.size)
    }

    @Test
    fun temaReliefBaruTerdaftarDiVcThemeIdTanpaMenyentuhTemaLama() {
        val relief = listOf(VcThemeId.KLEIN, VcThemeId.RELIEF_BURGUNDY, VcThemeId.RELIEF_EMERALD, VcThemeId.RELIEF_MONO)
        assertEquals(8, VcThemeId.entries.size)
        assertEquals(ReliefFamilies.ALL.map { it.key }, relief.map { it.key })
        for ((i, id) in relief.withIndex()) {
            val f = ReliefFamilies.ALL[i]
            assertEquals(id, VcThemeId.fromKey(f.key))
            assertEquals(f, id.reliefFamily)
            assertEquals(f.label, id.label)
            assertEquals(f.tagline, id.tagline)
            assertEquals(f.swatchArgb, id.swatchArgb)
        }
        for (legacy in listOf(VcThemeId.CLASSIC, VcThemeId.GLASS_BURGUNDY, VcThemeId.COSMIC_ORANGE)) {
            assertNull("tema lama bukan tema relief", legacy.reliefFamily)
        }
        assertEquals(VcThemeId.CLASSIC, VcThemeId.fromKey("relief_hilang"))
    }

    @Test
    fun sumurTiapTemaReliefMenurunDanLolosAnggaranKontras() {
        for (f in ReliefFamilies.ALL) {
            for (steps in listOf(KleinSpec.WELL_STEPS, KleinSpec.CARD_WELL_STEPS)) {
                for (side in KleinSide.entries) {
                    val levels = (0 until steps).map { contrast(KleinWellStyle.wallRgb(it, steps, side, f.wellRamp), KleinTone.VOID) }
                    for (i in 0 until levels.size - 1) assertTrue("[${f.key}] sisi $side cincin $i: $levels", levels[i] > levels[i + 1])
                    for (ring in 0 until steps) {
                        val wall = KleinWellStyle.wallRgb(ring, steps, side, f.wellRamp)
                        assertTrue("[${f.key}] muted di dinding $side/$ring", contrast(KleinTone.MUTED, wall) >= KleinReadability.AA_MIN_CONTRAST)
                    }
                }
                for (ring in 0 until steps - 1) {
                    val lv = KleinSide.entries.associateWith { contrast(KleinWellStyle.wallRgb(ring, steps, it, f.wellRamp), KleinTone.VOID) }
                    assertTrue(
                        "[${f.key}] cahaya kiri-atas cincin $ring: $lv",
                        lv.getValue(KleinSide.BOTTOM) >= lv.getValue(KleinSide.RIGHT) &&
                            lv.getValue(KleinSide.RIGHT) >= lv.getValue(KleinSide.LEFT) &&
                            lv.getValue(KleinSide.LEFT) >= lv.getValue(KleinSide.TOP)
                    )
                }
            }
        }
        for (ring in 0 until KleinSpec.WELL_STEPS) {
            assertEquals(
                KleinWellStyle.wallRgb(ring, KleinSpec.WELL_STEPS, KleinSide.TOP),
                KleinWellStyle.wallRgb(ring, KleinSpec.WELL_STEPS, KleinSide.TOP, ReliefFamilies.KLEIN.wellRamp)
            )
        }
    }

    @Test
    fun tingkatLempengMengikutiSlotAksenKeluarga() {
        for (f in ReliefFamilies.ALL) {
            for (tier in listOf(KleinSlabTier.HERO, KleinSlabTier.SHARD, KleinSlabTier.BUTTON)) {
                assertEquals("[${f.key}] dinding aksen ${tier.name}", f.accent.wall, tier.bandsFor(f.accent).last().rgb)
                assertEquals("[${f.key}] bibir aksen ${tier.name}", f.accent.rim, tier.frameFor(f.accent).litRgb)
                assertEquals("[${f.key}] sisi gelap ${tier.name}", f.accent.wall, tier.frameFor(f.accent).darkRgb)
            }
            for (tier in listOf(KleinSlabTier.PLAIN, KleinSlabTier.NAV)) {
                assertEquals(
                    "[${f.key}] lempeng netral ${tier.name} tak bergantung tema",
                    tier.bands.map { it.rgb },
                    tier.bandsFor(f.accent).map { it.rgb }
                )
            }
        }
        for (tier in KleinSlabTier.entries) {
            val klein = ReliefFamilies.KLEIN.accent
            assertEquals(tier.bands.map { it.offsetDp to it.rgb }, tier.bandsFor(klein).map { it.offsetDp to it.rgb })
            assertEquals(tier.frame.litRgb, tier.frameFor(klein).litRgb)
            assertEquals(tier.frame.darkRgb, tier.frameFor(klein).darkRgb)
        }
    }

    @Test
    fun wiringKeluargaReliefTersambungDariTemaKePelukis() {
        val theme = sourceRel("ui/theme/Theme.kt") ?: return
        val wiring = sourceRel("ui/theme/KleinWiring.kt") ?: return
        val relief = sourceRel("ui/theme/KleinRelief.kt") ?: return
        val nav = sourceRel("ui/components/DepthNavBar.kt") ?: return
        assertTrue("tema menyediakan keluarga aktif", theme.contains("LocalReliefFamily provides"))
        assertTrue("vcIsKlein = tema relief mana pun", theme.contains("id.reliefFamily != null"))
        assertTrue(wiring.contains("internal val LocalReliefFamily"))
        assertTrue("latar, kartu, dan tombol membaca keluarga aktif", wiring.split("LocalReliefFamily.current").size - 1 >= 3)
        assertTrue(wiring.contains(".kleinPushBody(pressed && enabled, family)") && wiring.contains(".kleinSlab(accent, seed, family)"))
        assertTrue("sumur navbar memakai keluarga aktif", nav.contains("LocalReliefFamily.current") && nav.contains("density, reliefFamily)"))
        val staticKlein = Regex("KleinPalette\\.Klein[A-Za-z]*")
        assertFalse("pelukis relief tanpa warna aksen Klein statis", staticKlein.containsMatchIn(relief))
        assertFalse("wiring tanpa warna aksen Klein statis", staticKlein.containsMatchIn(wiring))
    }

    @Test
    fun wiringTombolDorongKleinTersambungDiDashboard() {
        val wiring = sourceRel("ui/theme/KleinWiring.kt") ?: return
        // Batch 1.0.108: ubin Aksi Cepat (tempat tombol dorong) pindah ke lembar Dashboard.
        val dash = sourceRel("ui/screens/dashboard/DashboardSheet.kt") ?: return
        assertTrue(wiring.contains("internal fun KleinPushButton("))
        assertTrue("keadaan tekan dari mesin", wiring.contains("ReliefPush.state(pressed)") && wiring.contains("collectIsPressedAsState"))
        assertTrue(
            "ditekan: kanvas bergeser dan wajah cekung",
            wiring.contains("translate(shift, shift)") && wiring.contains("drawKleinPressedFace(paint, unit, state)")
        )
        val use = dash.indexOf("KleinPushButton(")
        assertTrue(use >= 0)
        val gate = dash.lastIndexOf("vcIsKlein()", use)
        assertTrue("tombol Klein hanya di tema Klein", gate in 0 until use && use - gate < 120)
        assertTrue("tema lain tetap Button M3", dash.indexOf("Button(", dash.indexOf("} else {", use)) > use)
    }

    private companion object {
        const val EPS = 1e-3f
    }
}

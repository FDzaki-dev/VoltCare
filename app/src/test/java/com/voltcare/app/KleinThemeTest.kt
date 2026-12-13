package com.voltcare.app

import androidx.compose.ui.graphics.Color
import com.voltcare.app.ui.theme.GlassReadability
import com.voltcare.app.ui.theme.KleinMarks
import com.voltcare.app.ui.theme.KleinMeta
import com.voltcare.app.ui.theme.KleinOutlineGeometry
import com.voltcare.app.ui.theme.KleinPalette
import com.voltcare.app.ui.theme.KleinPt
import com.voltcare.app.ui.theme.KleinReadability
import com.voltcare.app.ui.theme.KleinRect
import com.voltcare.app.ui.theme.KleinShapeKind
import com.voltcare.app.ui.theme.KleinSide
import com.voltcare.app.ui.theme.KleinSpec
import com.voltcare.app.ui.theme.KleinTone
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
 * Tes unit Batch 1.0.76-1.0.77 (murni JVM, tema Neo-Brutalist Klein fase 1/2): spektrum senada, anggaran keterbacaan kasus terburuk,
 * rampa nada + pencahayaan sumur, geometri sumur (bersarang, menubin, sinar menuju titik lenyap), bentuk anti-mainstream,
 * ornamen, aturan penempatan, dan metadata tema. Pelukis `DrawScope` butuh Compose runtime sehingga tidak diuji di sini.
 */
class KleinThemeTest {

    private val w = 1080f
    private val h = 2400f
    private val densities = listOf(2f, 2.625f, 3f, 3.5f, 4f)
    private val spectrum = listOf(
        KleinTone.VOID, KleinTone.ABYSS, KleinTone.DEEP, KleinTone.ULTRAMARINE, KleinTone.KLEIN,
        KleinTone.COBALT, KleinTone.AZURE, KleinTone.PERIWINKLE, KleinTone.FROST, KleinTone.CHALK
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
        val all = spectrum + listOf(KleinTone.GLACIER, KleinTone.VIOLET, KleinTone.TEXT_MUTED)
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
            Triple("onPrimary di primary", KleinTone.VOID, KleinTone.PERIWINKLE),
            Triple("onPrimaryContainer", KleinTone.CHALK, KleinTone.KLEIN),
            Triple("onSecondary", KleinTone.VOID, KleinTone.GLACIER),
            Triple("onTertiary", KleinTone.VOID, KleinTone.VIOLET),
            Triple("onSecondaryContainer", KleinTone.ON_SECONDARY_CONTAINER, KleinTone.SECONDARY_CONTAINER),
            Triple("onTertiaryContainer", KleinTone.ON_TERTIARY_CONTAINER, KleinTone.TERTIARY_CONTAINER),
            Triple("onErrorContainer", KleinTone.ON_ERROR_CONTAINER, KleinTone.ERROR_CONTAINER),
            Triple("inversePrimary di inverseSurface", KleinTone.KLEIN, KleinTone.CHALK),
            Triple("primary sebagai teks di kartu", KleinTone.PERIWINKLE, KleinTone.SURFACE_HIGHEST),
            Triple("primary sebagai teks di medan", KleinTone.PERIWINKLE, KleinTone.BASE),
            Triple("secondary sebagai teks di medan", KleinTone.GLACIER, KleinTone.BASE),
            Triple("tertiary sebagai teks di medan", KleinTone.VIOLET, KleinTone.BASE)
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
        assertTrue(contrast(KleinTone.CHALK, KleinTone.SURFACE) >= ui)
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
    fun metadataTemaSiapDipakaiFase2() {
        assertTrue(KleinMeta.KEY.isNotBlank() && KleinMeta.LABEL.isNotBlank() && KleinMeta.TAGLINE.isNotBlank())
        assertFalse("kunci bentrok dengan VcThemeId", VcThemeId.entries.any { it.key == KleinMeta.KEY })
        assertEquals(3, KleinMeta.SWATCH_ARGB.size)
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
            KleinPalette.Abyss to KleinTone.ABYSS,
            KleinPalette.Deep to KleinTone.DEEP,
            KleinPalette.Ultramarine to KleinTone.ULTRAMARINE,
            KleinPalette.Klein to KleinTone.KLEIN,
            KleinPalette.Cobalt to KleinTone.COBALT,
            KleinPalette.Azure to KleinTone.AZURE,
            KleinPalette.Periwinkle to KleinTone.PERIWINKLE,
            KleinPalette.Frost to KleinTone.FROST,
            KleinPalette.Chalk to KleinTone.CHALK,
            KleinPalette.Glacier to KleinTone.GLACIER,
            KleinPalette.Violet to KleinTone.VIOLET,
            KleinPalette.TextPrimary to KleinTone.TEXT_PRIMARY,
            KleinPalette.TextMuted to KleinTone.TEXT_MUTED
        )
        assertEquals(14, expected.size)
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

    // ---- Pagar sumber ----

    @Test
    fun sumberKleinTanpaEfekBeratRuntime() {
        val files = listOf("KleinTheme.kt", "KleinWell.kt").mapNotNull { source(it) }
        if (files.isEmpty()) return
        for (src in files) {
            assertTrue("tanpa blur/efek berat runtime", !src.contains("RenderEffect") && !src.contains("BlurMaskFilter"))
            assertTrue("tanpa bayangan lembut bawaan (pakai bayangan keras bergeser)", !src.contains(".shadow("))
            assertTrue("tanpa shader/gradien (brutalis = isian datar)", !src.contains("Brush.") && !src.contains("Shader"))
            assertTrue("tanpa android.graphics (berkas murni)", !src.contains("import android.graphics"))
        }
    }

    private companion object {
        const val EPS = 1e-3f
    }
}

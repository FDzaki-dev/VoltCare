package com.voltcare.app

import com.voltcare.app.ui.theme.GlassBead
import com.voltcare.app.ui.theme.GlassCardDecor
import com.voltcare.app.ui.theme.GlassGeometry
import com.voltcare.app.ui.theme.GlassPanes
import com.voltcare.app.ui.theme.GlassReadability
import com.voltcare.app.ui.theme.OrnamentShape
import com.voltcare.app.ui.theme.PixelBounds
import com.voltcare.app.ui.theme.VcThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Tes unit Batch 1.0.29 (murni JVM): kunci tema + geometri ornamen Glass Burgundy; Batch 1.0.31: anggaran keterbacaan + kepadatan relief. */
class GlassThemeTest {

    private val w = 1080f
    private val h = 2400f

    @Test
    fun kunciTakDikenalKembaliKeKlasik() {
        assertEquals(VcThemeId.CLASSIC, VcThemeId.fromKey(null))
        assertEquals(VcThemeId.CLASSIC, VcThemeId.fromKey(""))
        assertEquals(VcThemeId.CLASSIC, VcThemeId.fromKey("tema_hilang"))
    }

    @Test
    fun kunciTemaUnikDanBolakBalik() {
        val keys = VcThemeId.entries.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        VcThemeId.entries.forEach { assertEquals(it, VcThemeId.fromKey(it.key)) }
        assertTrue(VcThemeId.entries.all { it.swatchArgb.size == 3 })
    }

    @Test
    fun geometriPunyaDuaKelompokTakKosong() {
        val groups = GlassGeometry.build(w, h)
        assertEquals(2, groups.size)
        assertTrue(groups.all { it.shapes.isNotEmpty() })
    }

    @Test
    fun semuaKoordinatBerhingga() {
        val finite: (Float) -> Boolean = { it.isFinite() }
        GlassGeometry.build(w, h).flatMap { it.shapes }.forEach { shape ->
            val ok = when (shape) {
                is OrnamentShape.Ring -> listOf(shape.cx, shape.cy, shape.radius, shape.width).all(finite) && shape.width > 0f
                is OrnamentShape.Dot -> listOf(shape.cx, shape.cy, shape.radius).all(finite) && shape.radius > 0f
                is OrnamentShape.Segment -> listOf(shape.x0, shape.y0, shape.x1, shape.y1, shape.width).all(finite) && shape.width > 0f
                is OrnamentShape.Poly -> shape.points.size >= 3 && shape.points.all { finite(it.first) && finite(it.second) }
            }
            assertTrue("bentuk tidak valid: $shape", ok)
        }
    }

    @Test
    fun kotakPembatasDijepitKeKanvas() {
        val depth = GlassGeometry.reliefDepth(w)
        GlassGeometry.build(w, h).forEach { group ->
            val box = group.bounds(depth * 4f, w.toInt(), h.toInt())
            assertNotNull("kelompok ${group.name} di luar kanvas", box)
            val b = box!!
            assertTrue(b.left >= 0 && b.top >= 0 && b.right <= w.toInt() && b.bottom <= h.toInt())
            assertTrue(b.width > 0 && b.height > 0)
        }
    }

    @Test
    fun kelompokKosongTanpaKotak() {
        assertNull(com.voltcare.app.ui.theme.OrnamentGroup("kosong", emptyList()).bounds(4f, 100, 100))
    }

    @Test
    fun kedalamanReliefProporsionalLebar() {
        assertEquals(GlassGeometry.reliefDepth(1080f) * 2f, GlassGeometry.reliefDepth(2160f), 0.0001f)
        assertTrue(GlassGeometry.reliefDepth(1080f) in 4f..9f)
    }

    @Test
    fun reliefTetapRingkasDanDiSudut() {
        val shapes = GlassGeometry.build(w, h).flatMap { it.shapes }
        assertTrue("relief terlalu padat: ${shapes.size} bentuk", shapes.size <= 64)
        val dial = GlassGeometry.build(w, h).first { it.name == "dial" }
        val maxRadius = dial.shapes.filterIsInstance<OrnamentShape.Ring>().maxOf { it.radius }
        assertTrue("dial terlalu besar: $maxRadius", maxRadius <= 0.30f * w)
    }

    @Test
    fun teksRedupTerbacaDiPermukaanKartuTerburuk() {
        val ratio = GlassReadability.contrast(GlassReadability.TEXT_MUTED_RGB, GlassReadability.worstCardSurface())
        assertTrue("kontras teks redup di kartu = $ratio", ratio >= GlassReadability.AA_MIN_CONTRAST)
    }

    @Test
    fun teksUtamaDanRedupTerbacaDiLatarTanpaKartuTerburuk() {
        val bare = GlassReadability.worstBareSurface()
        val muted = GlassReadability.contrast(GlassReadability.TEXT_MUTED_RGB, bare)
        val primary = GlassReadability.contrast(GlassReadability.TEXT_PRIMARY_RGB, bare)
        assertTrue("teks redup di latar = $muted", muted >= GlassReadability.AA_MIN_CONTRAST)
        assertTrue("teks utama di latar = $primary", primary >= GlassReadability.AA_MIN_CONTRAST)
    }

    @Test
    fun matematikaKontrasBenar() {
        assertEquals(21.0, GlassReadability.contrast(0xFFFFFF, 0x000000), 0.01)
        assertEquals(1.0, GlassReadability.contrast(0x123456, 0x123456), 0.0001)
        assertEquals(0xFFFFFF, GlassReadability.blend(0xFFFFFFFF.toInt(), 0x000000))
        assertEquals(0x000000, GlassReadability.blend(0x00FFFFFF, 0x000000))
    }

    // --- Batch 1.0.88 (dekorasi mandiri FASE 2/2): sinar kaca, manik kaca, kilau + manik kartu ---

    private val canvases = listOf(1080f to 2400f, 1080f to 1920f, 720f to 1600f, 1440f to 3120f)

    private fun reliefBoxes(cw: Float, ch: Float): List<PixelBounds> {
        val depth = GlassGeometry.reliefDepth(cw)
        return GlassGeometry.build(cw, ch).mapNotNull { it.bounds(depth * 4f, cw.toInt(), ch.toInt()) }
    }

    private fun inBox(b: PixelBounds, x: Float, y: Float): Boolean = x >= b.left && x < b.right && y >= b.top && y < b.bottom

    private fun luminanceSum(rgb: Int): Int = ((rgb shr 16) and 0xFF) + ((rgb shr 8) and 0xFF) + (rgb and 0xFF)

    @Test
    fun dekorLatarPunyaDuaSinarDanLimaManikDiDalamKanvas() {
        for ((cw, ch) in canvases) {
            val shafts = GlassPanes.shafts(cw, ch)
            val beads = GlassPanes.beads(cw, ch)
            assertEquals(2, shafts.size)
            assertEquals(5, beads.size)
            shafts.forEach {
                assertTrue("sinar tak berhingga", listOf(it.cx, it.cy, it.halfWidth, it.alpha).all { v -> v.isFinite() })
                assertTrue("pusat sinar di luar kanvas", it.cx in 0f..cw && it.cy in 0f..ch)
                assertTrue("sinar terlalu terang: ${it.alpha}", it.alpha in 0.01f..0.09f)
                assertTrue(it.halfWidth in 0.01f * cw..0.12f * cw)
            }
            beads.forEach {
                assertTrue("pusat manik di luar kanvas: ${it.cx},${it.cy}", it.cx in 0f..cw && it.cy in 0f..ch)
                assertTrue("manik keluar kanvas", it.cx - it.radius >= 0f && it.cx + it.radius <= cw && it.cy + it.radius <= ch)
                assertTrue("manik tidak proporsional lebar", it.radius in 0.02f * cw..0.10f * cw)
            }
        }
    }

    @Test
    fun sinarDanManikTidakMenyentuhKotakRelief() {
        for ((cw, ch) in canvases) {
            val boxes = reliefBoxes(cw, ch)
            assertEquals(2, boxes.size)
            val shafts = GlassPanes.shafts(cw, ch)
            val beads = GlassPanes.beads(cw, ch)
            var y = 0f
            while (y < ch) {
                var x = 0f
                while (x < cw) {
                    if (boxes.any { inBox(it, x, y) }) {
                        assertEquals("dekor menyentuh relief di $x,$y ($cw x $ch)", 0f, GlassPanes.lightAlphaAt(shafts, beads, x, y), 0f)
                    }
                    x += 8f
                }
                y += 8f
            }
            // Manik utuh (termasuk cincin) harus di luar semua kotak: jarak titik terdekat kotak ke pusat > jari-jari.
            for (bead in beads) {
                for (b in boxes) {
                    val nx = bead.cx.coerceIn(b.left.toFloat(), b.right.toFloat())
                    val ny = bead.cy.coerceIn(b.top.toFloat(), b.bottom.toFloat())
                    val d = kotlin.math.hypot(bead.cx - nx, bead.cy - ny)
                    assertTrue("manik menyentuh kotak relief: ${bead.cx},${bead.cy} r=${bead.radius}", d > bead.radius)
                }
            }
        }
    }

    @Test
    fun alfaSinarBerprofilTendaDanManikBerprofilRadial() {
        val shaft = GlassPanes.shafts(1080f, 2400f).first()
        assertEquals(shaft.alpha, GlassPanes.shaftAlphaAt(shaft, shaft.cx, shaft.cy), 0.0001f)
        assertEquals(0f, GlassPanes.shaftAlphaAt(shaft, shaft.cx + 1000f, shaft.cy - 1000f), 0f)
        val rad = Math.toRadians(shaft.angleDeg.toDouble())
        val nx = (-Math.sin(rad)).toFloat()
        val ny = Math.cos(rad).toFloat()
        // Setengah lebar tegak lurus garis tengah = separuh alfa puncak; di sepanjang garis tengah alfa tetap.
        assertEquals(shaft.alpha / 2f, GlassPanes.shaftAlphaAt(shaft, shaft.cx + nx * shaft.halfWidth / 2f, shaft.cy + ny * shaft.halfWidth / 2f), 0.0005f)
        assertEquals(shaft.alpha, GlassPanes.shaftAlphaAt(shaft, shaft.cx + ny * 300f, shaft.cy - nx * 300f), 0.0005f)
        val bead = GlassBead(500f, 500f, 100f)
        assertEquals(0f, GlassPanes.beadFillAlphaAt(bead, 500f, 500f), 0f)
        assertEquals(GlassPanes.BEAD_RIM_FILL_ALPHA, GlassPanes.beadFillAlphaAt(bead, 600f, 500f), 0.0001f)
        assertEquals(GlassPanes.BEAD_BODY_ALPHA, GlassPanes.beadFillAlphaAt(bead, 570f, 500f), 0.0001f)
        assertEquals(0f, GlassPanes.beadFillAlphaAt(bead, 601f, 500f), 0f)
    }

    @Test
    fun permukaanLatarMencerminGradienDanCahaya() {
        assertEquals(0x3E0C20, GlassReadability.surfaceAt(0f, 0f, 1080f, 2400f))
        val bottomRight = GlassReadability.surfaceAt(1080f, 2400f, 1080f, 2400f)
        assertTrue("kanan-bawah harus dominan biru", (bottomRight and 0xFF) > ((bottomRight shr 16) and 0xFF))
        for ((cw, ch) in canvases) {
            var y = 0f
            while (y <= ch) {
                var x = 0f
                while (x <= cw) {
                    val c = GlassReadability.contrast(GlassReadability.TEXT_MUTED_RGB, GlassReadability.surfaceAt(x, y, cw, ch))
                    assertTrue("teks redup di latar polos $c di $x,$y", c >= GlassReadability.AA_MIN_CONTRAST)
                    x += 12f
                }
                y += 12f
            }
        }
    }

    @Test
    fun teksTerbacaDiSetiapTitikYangDiterangkanDekorLatar() {
        for ((cw, ch) in canvases) {
            val shafts = GlassPanes.shafts(cw, ch)
            val beads = GlassPanes.beads(cw, ch)
            var lit = 0
            var worst = Double.MAX_VALUE
            var y = 0f
            while (y < ch) {
                var x = 0f
                while (x < cw) {
                    val alpha = GlassPanes.lightAlphaAt(shafts, beads, x, y)
                    if (alpha > 0f) {
                        lit++
                        val argb = (Math.round(alpha * 255f) shl 24) or GlassPanes.DECOR_RGB
                        val surface = GlassReadability.blend(argb, GlassReadability.surfaceAt(x, y, cw, ch))
                        worst = minOf(worst, GlassReadability.contrast(GlassReadability.TEXT_MUTED_RGB, surface))
                        val primary = GlassReadability.contrast(GlassReadability.TEXT_PRIMARY_RGB, surface)
                        assertTrue("teks utama $primary di $x,$y", primary >= GlassReadability.AA_MIN_CONTRAST)
                    }
                    x += 10f
                }
                y += 10f
            }
            assertTrue("dekor latar terlalu sedikit: $lit titik ($cw x $ch)", lit >= 500)
            // Batas teks redup 4,5:1 + cadangan 0,5 supaya perubahan kecil palet tak langsung melanggar.
            assertTrue("teks redup di titik terang dekor = $worst ($cw x $ch)", worst >= GlassReadability.AA_MIN_CONTRAST + 0.5)
        }
    }

    @Test
    fun garisTipisDanAlfaKartuDalamAnggaran() {
        assertTrue(GlassPanes.THIN_STROKE_DP <= 1.6f)
        assertTrue(GlassPanes.BEAD_SPOT_MAX_DP <= 2.4f)
        assertTrue("pita kilau kartu terlalu terang", GlassReadability.CARD_STREAK_ALPHA <= 0.06f)
        assertTrue("isian manik kartu terlalu terang", GlassReadability.CARD_BEAD_FILL_ALPHA <= 0.05f)
        val without = GlassReadability.blend(
            GlassReadability.CARD_SHEEN_ARGB,
            GlassReadability.blend(GlassReadability.CARD_TINT_ARGB, GlassReadability.worstBareSurface())
        )
        assertTrue(
            "anggaran kartu harus memuat kilau + manik",
            luminanceSum(GlassReadability.worstCardSurface()) > luminanceSum(without)
        )
        val stops = GlassCardDecor.STREAK_STOPS
        assertTrue("posisi pita harus menaik", stops.zipWithNext().all { (a, b) -> a.first < b.first })
        assertTrue(stops.first().first == 0f && stops.last().first == 1f)
        assertTrue("gain pita > 1 melampaui anggaran", stops.all { it.second in 0f..1f })
    }

    @Test
    fun manikKartuDeterministikDanKartuKecilTanpaManik() {
        val density = 3f
        for (seed in 0 until 40) {
            val a = GlassCardDecor.pickBead(seed, 1000f, 300f, density)
            val b = GlassCardDecor.pickBead(seed, 1000f, 300f, density)
            assertEquals(a == null, b == null)
            if (a != null && b != null) {
                assertEquals(a.cx, b.cx, 0f)
                assertEquals(a.cy, b.cy, 0f)
                assertEquals(a.radius, b.radius, 0f)
            }
            assertNull(GlassCardDecor.pickBead(seed, GlassCardDecor.MIN_CARD_WIDTH_DP * density - 1f, 300f, density))
            assertNull(GlassCardDecor.pickBead(seed, 1000f, GlassCardDecor.MIN_CARD_HEIGHT_DP * density - 1f, density))
        }
    }

    @Test
    fun manikKartuMenyebarPojokDanTetapDiDalamKartu() {
        val density = 3f
        val cw = 1000f
        val ch = 300f
        var present = 0
        val corners = IntArray(4)
        val total = 400
        for (seed in 0 until total) {
            val bead = GlassCardDecor.pickBead(seed, cw, ch, density) ?: continue
            present++
            assertTrue("pusat manik di luar kartu: ${bead.cx},${bead.cy}", bead.cx in 0f..cw && bead.cy in 0f..ch)
            assertTrue(
                "jari-jari manik di luar rentang: ${bead.radius}",
                bead.radius >= GlassCardDecor.RADIUS_MIN_DP * density - 0.001f &&
                    bead.radius <= (GlassCardDecor.RADIUS_MIN_DP + GlassCardDecor.RADIUS_SPAN_DP) * density + 0.001f
            )
            corners[(if (bead.cx > cw / 2f) 1 else 0) + (if (bead.cy > ch / 2f) 2 else 0)]++
        }
        val ratio = present.toFloat() / total
        assertTrue("peluang manik menyimpang: $ratio", ratio in 0.45f..0.75f)
        corners.forEachIndexed { index, count -> assertTrue("pojok $index hampir tak pernah dipilih: $count", count >= 10) }
    }

    private fun themeSource(relative: String): String? {
        val module = listOf(File("."), File("app")).firstOrNull { File(it, "src/main/java").isDirectory } ?: return null
        val file = File(module, "src/main/java/com/voltcare/app/ui/$relative")
        return if (file.isFile) file.readText() else null
    }

    @Test
    fun kartuKacaMemasangManikSetelahKlipDanTanpaEfekBerat() {
        val src = themeSource("theme/GlassTheme.kt") ?: return
        val chain = src.substringAfter("modifier.glassPanel(").substringBefore(".then(inner)")
        assertTrue("manik harus SETELAH klip bentuk kartu", chain.indexOf(".clip(shape)") in 0 until chain.indexOf(".glassBead("))
        assertTrue("manik memakai benih posisi komposisi", src.contains("currentCompositeKeyHash") && src.contains(".glassBead(seed)"))
        assertTrue(
            "tanpa blur/efek berat runtime",
            !src.contains("Modifier.blur(") && !src.contains("RenderEffect.create") && !src.contains("BlurMaskFilter(")
        )
        assertTrue("bake harus di Dispatchers.Default", src.contains("withContext(Dispatchers.Default)"))
        val renderer = themeSource("theme/GlassOrnaments.kt") ?: return
        assertTrue("latar harus melukis sinar + manik sekali", renderer.contains("paintPanes(canvas, w, h)"))
    }
}

package com.voltcare.app

import com.voltcare.app.ui.theme.GlassGeometry
import com.voltcare.app.ui.theme.GlassReadability
import com.voltcare.app.ui.theme.OrnamentShape
import com.voltcare.app.ui.theme.VcThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
}

package com.voltcare.app

import com.voltcare.app.ui.theme.GlassGeometry
import com.voltcare.app.ui.theme.OrnamentShape
import com.voltcare.app.ui.theme.VcThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tes unit Batch 1.0.29 (murni JVM): kunci tema + geometri ornamen Glass Burgundy. */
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
    fun geometriPunyaEmpatKelompokTakKosong() {
        val groups = GlassGeometry.build(w, h)
        assertEquals(4, groups.size)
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
}

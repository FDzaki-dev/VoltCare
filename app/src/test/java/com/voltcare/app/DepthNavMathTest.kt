package com.voltcare.app

import com.voltcare.app.ui.components.DepthNavMath
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tes unit Batch 1.0.26 (murni JVM): geometri bottom bar sumur 3D. */
class DepthNavMathTest {

    private val width = 400f
    private val count = 4

    @Test
    fun jariDiTabMenentukanIndeks() {
        assertEquals(0, DepthNavMath.hoveredIndex(10f, count, width))
        assertEquals(1, DepthNavMath.hoveredIndex(150f, count, width))
        assertEquals(2, DepthNavMath.hoveredIndex(250f, count, width))
        assertEquals(3, DepthNavMath.hoveredIndex(399f, count, width))
    }

    @Test
    fun jariDiLuarBarDijepitKeTabTerluar() {
        assertEquals(0, DepthNavMath.hoveredIndex(-80f, count, width))
        assertEquals(3, DepthNavMath.hoveredIndex(900f, count, width))
    }

    @Test
    fun batasTabMasukTabBerikutnya() {
        assertEquals(1, DepthNavMath.hoveredIndex(100f, count, width))
        assertEquals(0, DepthNavMath.hoveredIndex(99.9f, count, width))
    }

    @Test
    fun lebarNolAtauTabKosongAman() {
        assertEquals(0, DepthNavMath.hoveredIndex(50f, count, 0f))
        assertEquals(0, DepthNavMath.hoveredIndex(50f, 0, width))
    }

    @Test
    fun pusatDanTepiSumurSimetrisDiTab() {
        assertEquals(50f, DepthNavMath.tabCenter(0, count, width), 0.001f)
        assertEquals(350f, DepthNavMath.tabCenter(3, count, width), 0.001f)
        val (left, right) = DepthNavMath.wellEdges(1, count, width, 10f)
        assertEquals(110f, left, 0.001f)
        assertEquals(190f, right, 0.001f)
        assertEquals(DepthNavMath.tabCenter(1, count, width), (left + right) / 2f, 0.001f)
    }

    @Test
    fun bobotWarnaLinierAntarDuaTabDanSumNol() {
        // Sumur tepat di tab 1 -> hanya tab 1 aktif penuh.
        val center1 = DepthNavMath.tabCenter(1, count, width)
        assertEquals(1f, DepthNavMath.labelWeight(center1, 1, count, width), 0.001f)
        assertEquals(0f, DepthNavMath.labelWeight(center1, 0, count, width), 0.001f)
        assertEquals(0f, DepthNavMath.labelWeight(center1, 2, count, width), 0.001f)
        // Setengah jalan tab 1 -> tab 2: kedua tab 0,5 (jumlah tetap 1 = peralihan warna mulus).
        val mid = (center1 + DepthNavMath.tabCenter(2, count, width)) / 2f
        assertEquals(0.5f, DepthNavMath.labelWeight(mid, 1, count, width), 0.001f)
        assertEquals(0.5f, DepthNavMath.labelWeight(mid, 2, count, width), 0.001f)
        assertEquals(0f, DepthNavMath.labelWeight(mid, 3, count, width), 0.001f)
    }
}

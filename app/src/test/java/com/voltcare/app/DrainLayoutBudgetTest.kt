package com.voltcare.app

import com.voltcare.app.ui.screens.drain.drainLayoutFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tes unit Batch 1.0.150 (murni JVM): anggaran tinggi Penguras mengikuti fontScale perangkat ([drainLayoutFor] + `textBudgetFactor`).
 * Dasar desk-check = fontScale 1,15 (hasil sama dgn anggaran lama).
 */
class DrainLayoutBudgetTest {

    @Test
    fun fontScaleDasarMemberiHasilAnggaranLama() {
        val a = drainLayoutFor(700f, 1.15f)
        assertFalse(a.compact)
        assertEquals(4, a.rows)
        assertEquals(5, drainLayoutFor(800f, 1.15f).rows)
        val ringkas = drainLayoutFor(500f, 1.15f)
        assertTrue(ringkas.compact)
        assertEquals(3, ringkas.rows)
        assertEquals(drainLayoutFor(700f).rows, a.rows)
    }

    @Test
    fun teksLebihBesarMemuatLebihSedikitBaris() {
        assertEquals(4, drainLayoutFor(800f, 1.45f).rows)
        val ringkas = drainLayoutFor(500f, 1.45f)
        assertTrue(ringkas.compact)
        assertEquals(2, ringkas.rows)
    }

    @Test
    fun teksLebihKecilMemuatLebihBanyakBaris() {
        assertEquals(6, drainLayoutFor(800f, 1.0f).rows)
    }

    @Test
    fun jumlahBarisSelaluDalamBatas() {
        assertEquals(6, drainLayoutFor(3000f, 0.8f).rows)
        val pendek = drainLayoutFor(100f, 1.8f)
        assertTrue(pendek.compact)
        assertEquals(1, pendek.rows)
    }
}

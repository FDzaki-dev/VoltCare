package com.voltcare.app

import com.voltcare.app.ui.screens.dashboard.dashLayoutFor
import com.voltcare.app.ui.screens.history.textBudgetFactor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tes unit Batch 1.0.148 (murni JVM): anggaran tinggi Dashboard mengikuti fontScale perangkat ([dashLayoutFor] + [textBudgetFactor]),
 * bukan konstanta satu fontScale. Dasar desk-check = fontScale 1,15 (hasil sama dgn anggaran lama).
 */
class DashLayoutBudgetTest {

    @Test
    fun fontScaleDasarMemberiHasilAnggaranLama() {
        val lega = dashLayoutFor(800f, 1.15f)
        assertFalse(lega.compact)
        assertEquals(160, lega.ringDp)
        val ringkas = dashLayoutFor(520f, 1.15f)
        assertTrue(ringkas.compact)
        assertEquals(100, ringkas.ringDp)
        assertEquals(84, ringkas.entryDp)
        assertEquals(144, ringkas.vitalsDp)
        assertEquals(dashLayoutFor(520f).ringDp, ringkas.ringDp)
    }

    @Test
    fun teksLebihBesarMenyusutkanCincinDanMenaikkanBlok() {
        val dasar = dashLayoutFor(520f, 1.15f)
        val besar = dashLayoutFor(520f, 1.45f)
        assertTrue(besar.ringDp < dasar.ringDp)
        assertTrue(besar.entryDp > dasar.entryDp)
        assertTrue(besar.vitalsDp > dasar.vitalsDp)
    }

    @Test
    fun teksLebihKecilMemberiCincinLebihBesar() {
        val dasar = dashLayoutFor(520f, 1.15f)
        val kecil = dashLayoutFor(520f, 1.0f)
        assertTrue(kecil.ringDp > dasar.ringDp)
        assertTrue(kecil.entryDp < dasar.entryDp)
        assertEquals(130, kecil.ringDp)
    }

    @Test
    fun cincinSelaluDalamBatasDanLayarSangatPendekTetapRingkas() {
        val pendek = dashLayoutFor(300f, 1.8f)
        assertTrue(pendek.compact)
        assertEquals(88, pendek.ringDp)
        val tinggi = dashLayoutFor(2000f, 0.8f)
        assertFalse(tinggi.compact)
        assertEquals(160, tinggi.ringDp)
    }

    @Test
    fun pengaliAnggaranSatuDiFontScaleDasar() {
        assertEquals(1f, textBudgetFactor(1.15f), 0.0001f)
        assertEquals(dashLayoutFor(520f, 1.15f).budget, textBudgetFactor(1.15f), 0.0001f)
    }
}

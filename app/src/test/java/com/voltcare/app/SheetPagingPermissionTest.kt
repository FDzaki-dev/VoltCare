package com.voltcare.app

import com.voltcare.app.ui.screens.dashboard.PermissionKey
import com.voltcare.app.ui.screens.dashboard.permissionItemsFor
import com.voltcare.app.ui.screens.dashboard.summarizePermissions
import com.voltcare.app.ui.screens.history.SheetPaging
import com.voltcare.app.ui.screens.history.textBudgetFactor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tes unit Batch 1.0.149 (murni JVM): pembagi halaman lembar ([SheetPaging.plan]), pengali anggaran teks ([textBudgetFactor]),
 * daftar izin menurut API ([permissionItemsFor]) dan ringkasan izin penting ([summarizePermissions]).
 */
class SheetPagingPermissionTest {

    // ---- SheetPaging.plan ----

    @Test
    fun mudahMuatSatuHalamanTanpaPager() {
        val plan = SheetPaging.plan(total = 4, availableDp = 1000f, fixedDp = 100f, rowDp = 60f, pagerDp = 68f)
        assertEquals(4, plan.pageSize)
        assertEquals(1, plan.pages)
    }

    @Test
    fun halamanDiseimbangkanBukanLimaTambahTiga() {
        // fit = floor((408 - 40 - 68) / 60) = 5, total 8 -> 2 halaman seimbang 4 + 4.
        val plan = SheetPaging.plan(total = 8, availableDp = 408f, fixedDp = 40f, rowDp = 60f, pagerDp = 68f)
        assertEquals(2, plan.pages)
        assertEquals(4, plan.pageSize)
    }

    @Test
    fun sepuluhBarisDenganMuatTigaMenjadiEmpatHalaman() {
        val plan = SheetPaging.plan(total = 10, availableDp = 340f, fixedDp = 40f, rowDp = 60f, pagerDp = 68f)
        assertEquals(4, plan.pages)
        assertEquals(3, plan.pageSize)
    }

    @Test
    fun ruangTidakCukupSatuBarisPerHalamanDanMasukanLiarAman() {
        val sempit = SheetPaging.plan(total = 5, availableDp = 100f, fixedDp = 40f, rowDp = 60f, pagerDp = 68f)
        assertEquals(1, sempit.pageSize)
        assertEquals(5, sempit.pages)
        val kosong = SheetPaging.plan(total = 0, availableDp = 500f, fixedDp = 0f, rowDp = 60f, pagerDp = 68f)
        assertEquals(1, kosong.pages)
        val barisNol = SheetPaging.plan(total = 5, availableDp = 500f, fixedDp = 0f, rowDp = 0f, pagerDp = 68f)
        assertEquals(1, barisNol.pages)
    }

    @Test
    fun semuaBarisTertampungDiSetiapHalamanGabungan() {
        for (total in 1..12) {
            val plan = SheetPaging.plan(total = total, availableDp = 300f, fixedDp = 40f, rowDp = 60f, pagerDp = 68f)
            assertTrue("total=$total: halaman x ukuran harus >= total", plan.pages * plan.pageSize >= total)
            assertTrue("total=$total: halaman terakhir tidak boleh kosong", (plan.pages - 1) * plan.pageSize < total)
        }
    }

    // ---- textBudgetFactor ----

    @Test
    fun pengaliAnggaranSatuDiFontScaleDasarDanMonotonDenganBatas() {
        assertEquals(1f, textBudgetFactor(1.15f), 0.0001f)
        assertTrue(textBudgetFactor(1.0f) < textBudgetFactor(1.15f))
        assertTrue(textBudgetFactor(1.3f) > textBudgetFactor(1.15f))
        assertEquals(textBudgetFactor(0.5f), textBudgetFactor(0.1f), 0.0001f)
        assertEquals(textBudgetFactor(5f), textBudgetFactor(9f), 0.0001f)
    }

    // ---- Daftar & ringkasan izin ----

    @Test
    fun daftarIzinMengikutiApi() {
        assertEquals(
            listOf(PermissionKey.NOTIFICATIONS, PermissionKey.BATTERY, PermissionKey.DND, PermissionKey.USAGE),
            permissionItemsFor(29).map { it.key }
        )
        assertEquals(
            listOf(
                PermissionKey.NOTIFICATIONS, PermissionKey.BATTERY, PermissionKey.EXACT_ALARM,
                PermissionKey.DND, PermissionKey.USAGE
            ),
            permissionItemsFor(31).map { it.key }
        )
        assertEquals(
            listOf(
                PermissionKey.NOTIFICATIONS, PermissionKey.BATTERY, PermissionKey.EXACT_ALARM,
                PermissionKey.FULL_SCREEN, PermissionKey.DND, PermissionKey.USAGE
            ),
            permissionItemsFor(36).map { it.key }
        )
    }

    @Test
    fun hanyaDndDanAksesPenggunaanOpsional() {
        val opsional = permissionItemsFor(36).filter { !it.essential }.map { it.key }
        assertEquals(listOf(PermissionKey.DND, PermissionKey.USAGE), opsional)
        assertEquals(2, permissionItemsFor(29).count { it.essential })
        assertEquals(3, permissionItemsFor(31).count { it.essential })
        assertEquals(4, permissionItemsFor(34).count { it.essential })
    }

    @Test
    fun ringkasanHanyaMenghitungIzinPentingDanKunciHilangDianggapBelumAktif() {
        val items = permissionItemsFor(36)
        val semua = summarizePermissions(items, PermissionKey.entries.associateWith { true })
        assertEquals(4, semua.essentialTotal)
        assertEquals(4, semua.essentialGranted)
        assertTrue(semua.allEssentialGranted)

        val sebagian = summarizePermissions(
            items,
            mapOf(PermissionKey.NOTIFICATIONS to true, PermissionKey.DND to true, PermissionKey.BATTERY to false)
        )
        assertEquals(1, sebagian.essentialGranted)
        assertFalse(sebagian.allEssentialGranted)

        val kosong = summarizePermissions(items, emptyMap())
        assertEquals(0, kosong.essentialGranted)
        assertEquals(4, kosong.essentialTotal)
    }
}

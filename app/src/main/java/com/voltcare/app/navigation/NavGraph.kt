package com.voltcare.app.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.voltcare.app.ui.components.DepthNavBar
import com.voltcare.app.ui.components.DepthNavItem
import com.voltcare.app.ui.screens.dashboard.DashboardScreen
import com.voltcare.app.ui.screens.drain.DrainScreen
import com.voltcare.app.ui.screens.history.HistoryScreen
import com.voltcare.app.ui.screens.rules.RulesScreen
import com.voltcare.app.ui.screens.settings.SettingsScreen
import com.voltcare.app.ui.screens.shizuku.ShizukuStatusAction
import com.voltcare.app.ui.screens.stress.StressTestScreen
import com.voltcare.app.ui.screens.update.UpdateCheckAction
import kotlin.math.abs
import kotlinx.coroutines.launch

/** Route non-tab (tidak muncul di bottom nav), dibuka dari "Aksi Cepat" di Dashboard. */
private const val ROUTE_STRESS_TEST = "stress_test"

/** Batch 1.0.80: route non-tab Pengaturan (tema, Recent Apps, Laporan Debug), dibuka dari ikon gerigi di header Dashboard. */
private const val ROUTE_SETTINGS = "settings"

/** Batch 1.0.33: satu rute untuk keempat tab; pindah tab = menggeser [HorizontalPager], bukan pindah rute. */
private const val ROUTE_MAIN = "main"

// Batch 1.0.28: transisi pindah halaman "fade through" singkat. Batch 1.0.27 mematikan transisi (instan) sehingga halaman terpotong
// mendadak (kaku/tergesa-gesa); default NavHost (crossfade 700 ms) terlalu lambat dan menumpuk dua layar. Halaman lama memudar cepat
// (100 ms) LALU halaman baru muncul (220 ms, mulai tepat saat yang lama selesai) dengan skala 97% -> 100%; tidak pernah dua layar
// penuh bertumpuk, dan pemudaran mulai segera saat tab disentuh (tetap sinkron dengan sumur navbar). Hanya fade + graphicsLayer.
private const val TAB_FADE_OUT_MS = 100
private const val TAB_FADE_IN_MS = 220
private const val TAB_ENTER_SCALE = 0.97f
private val TabEnter: EnterTransition =
    fadeIn(tween(TAB_FADE_IN_MS, delayMillis = TAB_FADE_OUT_MS, easing = LinearOutSlowInEasing)) +
        scaleIn(tween(TAB_FADE_IN_MS, delayMillis = TAB_FADE_OUT_MS, easing = LinearOutSlowInEasing), initialScale = TAB_ENTER_SCALE)
private val TabExit: ExitTransition = fadeOut(tween(TAB_FADE_OUT_MS, easing = FastOutLinearInEasing))

/** 4 tab utama sesuai spec: Dashboard > Riwayat > Penguras > Aturan. */
sealed class VcTab(val route: String, val label: String) {
    data object Dashboard : VcTab("dashboard", "Dashboard")
    data object History : VcTab("history", "Riwayat")
    data object Drain : VcTab("drain", "Penguras")
    data object Rules : VcTab("rules", "Aturan")

    companion object {
        // Batch 1.0.2: `by lazy` (bukan inisialisasi eager di <clinit> VcTab). Eager `listOf(Dashboard, ...)` membaca
        // `Dashboard.INSTANCE` saat VcTab masih diinisialisasi; bila `VcTab.Dashboard` disentuh LEBIH DULU dari `VcTab.all`,
        // elemen pertama = null (SpotBugs IC_SUPERCLASS_USES_SUBCLASS_DURING_INITIALIZATION).
        val all: List<VcTab> by lazy { listOf(Dashboard, History, Drain, Rules) }
    }
}

// Batch 1.0.34: HorizontalPager/PagerState/rememberPagerState masih @ExperimentalFoundationApi di foundation 1.6.x (BOM 2024.06.00);
// baru stabil di 1.7. Tanpa opt-in, CI run 121 gagal kompilasi (16 galat "This foundation API is experimental").
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VoltCareNavGraph() {
    val navController = rememberNavController()
    // Batch 1.0.33: empat tab = empat halaman satu HorizontalPager (geser langsung di isi layar, bukan hanya lewat navbar).
    // State di-hoist di sini (di atas NavHost) agar posisi tab selamat dari buka-tutup layar Tes Baterai dan rotasi.
    val pagerState = rememberPagerState { VcTab.all.size }
    val scope = rememberCoroutineScope()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    // Batch 1.0.80: rute non-tab = Tes Baterai ATAU Pengaturan (sama-sama di atas ROUTE_MAIN, navbar tetap tampil).
    val currentRoute = navBackStackEntry?.destination?.route
    val onSubRoute = currentRoute == ROUTE_STRESS_TEST || currentRoute == ROUTE_SETTINGS

    // Satu jalur pindah tab (navbar, geser isi, tombol saran di Dashboard, tombol back). Selisih <= 1 halaman dianimasikan;
    // lompatan jauh langsung (tanpa menyapu halaman di antaranya, yang akan ikut dikomposisi dan memicu pemuatan datanya,
    // mis. dumpsys Shizuku di Penguras).
    val goToTab: (Int) -> Unit = { index ->
        scope.launch {
            if (abs(index - pagerState.currentPage) <= 1) {
                pagerState.animateScrollToPage(index)
            } else {
                pagerState.scrollToPage(index)
            }
        }
    }

    // Back di tab selain Dashboard kembali ke Dashboard dulu (perilaku sama dengan back stack NavHost sebelumnya), lalu keluar.
    BackHandler(enabled = !onSubRoute && pagerState.currentPage != 0) { goToTab(0) }

    Scaffold(
        bottomBar = {
            // Batch 1.0.26: NavigationBar M3 diganti DepthNavBar (pil + sumur cekung 3D). Batch 1.0.27: tab dipilih langsung
            // saat disentuh/digeser (bukan saat dilepas). Batch 1.0.33: tab aktif = halaman pager terdekat (berganti saat
            // geseran isi melewati separuh layar); di rute non-tab (Tes Baterai, Pengaturan) -1 = pertahankan tab terakhir.
            val navItems = remember { VcTab.all.map { DepthNavItem(it.label, tabIcon(it)) } }
            DepthNavBar(
                items = navItems,
                selectedIndex = if (onSubRoute) -1 else pagerState.currentPage,
                onSelect = { index ->
                    if (onSubRoute) navController.popBackStack(ROUTE_MAIN, inclusive = false)
                    goToTab(index)
                }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ROUTE_MAIN,
            // Batch 1.0.23: consumeWindowInsets -> Scaffold bersarang di Riwayat/Penguras/Aturan/Tes tidak menambah inset
            // status bar/navigasi sekali lagi (judul layar-layar itu sebelumnya turun satu tinggi status bar dibanding Dashboard).
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
            // Batch 1.0.27: default NavHost = crossfade 700 ms, halaman baru baru tampak penuh ~0,5 dtk SETELAH sumur navbar
            // pindah -> dimatikan. Batch 1.0.28: instan terasa kaku -> fade through singkat (TabEnter/TabExit di atas).
            // Batch 1.0.33: kini hanya berlaku untuk rute Tes Baterai (pindah tab ditangani pager).
            enterTransition = { TabEnter },
            exitTransition = { TabExit },
            popEnterTransition = { TabEnter },
            popExitTransition = { TabExit }
        ) {
            composable(ROUTE_MAIN) {
                TabPager(
                    pagerState = pagerState,
                    onOpenStressTest = { navController.navigate(ROUTE_STRESS_TEST) },
                    onOpenSettings = { navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true } },
                    onOpenTab = goToTab
                )
            }
            composable(ROUTE_STRESS_TEST) {
                StressTestScreen(onBack = { navController.popBackStack() })
            }
            composable(ROUTE_SETTINGS) {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

/**
 * Batch 1.0.33: keempat tab dalam satu pager. Hanya halaman yang terlihat (dan tetangganya selama digeser) yang dikomposisi
 * (`beyondBoundsPageCount` bawaan 0 di foundation 1.6), sama seperti NavHost sebelumnya yang hanya mengomposisi tab aktif. Gestur horizontal
 * pager tidak bentrok dengan scroll vertikal isi tiap tab. `key` = rute tab agar state tersimpan per tab.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabPager(
    pagerState: PagerState,
    onOpenStressTest: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTab: (Int) -> Unit
) {
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        key = { page -> VcTab.all[page].route }
    ) { page ->
        when (VcTab.all[page]) {
            VcTab.Dashboard -> {
                // Batch 32 fix: Shizuku & Update diteruskan sbg slot Row di DashboardScreen.kt (bukan overlay absolut).
                // Batch 1.0.23: baris "Aksi Cepat" menggantikan FAB; tombol saran pindah tab lewat onOpenTab. Batch 1.0.80: gerigi header -> Pengaturan.
                DashboardScreen(
                    startAction = { ShizukuStatusAction() },
                    endAction = { UpdateCheckAction() },
                    onOpenStressTest = onOpenStressTest,
                    onOpenSettings = onOpenSettings,
                    onOpenDrain = { onOpenTab(VcTab.all.indexOf(VcTab.Drain)) },
                    onOpenRules = { onOpenTab(VcTab.all.indexOf(VcTab.Rules)) }
                )
            }
            VcTab.History -> HistoryScreen()
            VcTab.Drain -> DrainScreen()
            VcTab.Rules -> RulesScreen()
        }
    }
}

private fun tabIcon(tab: VcTab) = when (tab) {
    VcTab.Dashboard -> Icons.Filled.BatteryChargingFull
    VcTab.History -> Icons.Filled.BarChart
    VcTab.Drain -> Icons.AutoMirrored.Filled.TrendingDown
    VcTab.Rules -> Icons.AutoMirrored.Filled.Rule
}

package com.voltcare.app.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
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
import com.voltcare.app.ui.screens.shizuku.ShizukuStatusAction
import com.voltcare.app.ui.screens.stress.StressTestScreen
import com.voltcare.app.ui.screens.update.UpdateCheckAction

/** Route non-tab (tidak muncul di bottom nav), dibuka dari "Aksi Cepat" di Dashboard. */
private const val ROUTE_STRESS_TEST = "stress_test"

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

@Composable
fun VoltCareNavGraph() {
    val navController = rememberNavController()

    // Batch 1.0.23: satu jalur pindah tab (bottom bar + tombol aksi di Dashboard), pola sama dengan sebelumnya.
    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            // Batch 1.0.26: NavigationBar M3 diganti DepthNavBar (pil + sumur cekung 3D). Batch 1.0.27: tab dipilih langsung
            // saat disentuh/digeser (bukan saat dilepas).
            // Jalur pindah tab tetap satu: navigateToTab. Label satu baris tanpa pemenggalan (Batch 1.0.23) dipertahankan.
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentDestination = navBackStackEntry?.destination
            val selectedIndex = VcTab.all.indexOfFirst { tab ->
                currentDestination?.hierarchy?.any { it.route == tab.route } == true
            }
            val navItems = remember { VcTab.all.map { DepthNavItem(it.label, tabIcon(it)) } }
            DepthNavBar(
                items = navItems,
                selectedIndex = selectedIndex,
                onSelect = { index -> navigateToTab(VcTab.all[index].route) }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = VcTab.Dashboard.route,
            // Batch 1.0.23: consumeWindowInsets -> Scaffold bersarang di Riwayat/Penguras/Aturan/Tes tidak menambah inset
            // status bar/navigasi sekali lagi (judul layar-layar itu sebelumnya turun satu tinggi status bar dibanding Dashboard).
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
            // Batch 1.0.27: default NavHost = crossfade 700 ms, halaman baru baru tampak penuh ~0,5 dtk SETELAH sumur navbar
            // pindah (di rekaman user: navbar sudah di tab baru, isi layar masih tab lama) -> dimatikan. Batch 1.0.28: instan
            // terasa kaku -> diganti fade through singkat (TabEnter/TabExit di atas).
            enterTransition = { TabEnter },
            exitTransition = { TabExit },
            popEnterTransition = { TabEnter },
            popExitTransition = { TabExit }
        ) {
            composable(VcTab.Dashboard.route) {
                // Batch 32 fix: Shizuku & Update diteruskan sbg slot Row di DashboardScreen.kt (bukan overlay absolut).
                // Batch 1.0.23: FAB "Tes Baterai" (ikon tanpa label, menutupi konten) diganti baris "Aksi Cepat" di
                // Dashboard; tombol saran memakai navigateToTab. Route ROUTE_STRESS_TEST tidak berubah.
                DashboardScreen(
                    startAction = { ShizukuStatusAction() },
                    endAction = { UpdateCheckAction() },
                    onOpenStressTest = { navController.navigate(ROUTE_STRESS_TEST) },
                    onOpenDrain = { navigateToTab(VcTab.Drain.route) },
                    onOpenRules = { navigateToTab(VcTab.Rules.route) }
                )
            }
            composable(VcTab.History.route) { HistoryScreen() }
            composable(VcTab.Drain.route) { DrainScreen() }
            composable(VcTab.Rules.route) { RulesScreen() }
            composable(ROUTE_STRESS_TEST) {
                StressTestScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

private fun tabIcon(tab: VcTab) = when (tab) {
    VcTab.Dashboard -> Icons.Filled.BatteryChargingFull
    VcTab.History -> Icons.Filled.BarChart
    VcTab.Drain -> Icons.AutoMirrored.Filled.TrendingDown
    VcTab.Rules -> Icons.AutoMirrored.Filled.Rule
}

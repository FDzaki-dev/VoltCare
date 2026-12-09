package com.voltcare.app.navigation

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.voltcare.app.ui.screens.dashboard.DashboardScreen
import com.voltcare.app.ui.screens.drain.DrainScreen
import com.voltcare.app.ui.screens.history.HistoryScreen
import com.voltcare.app.ui.screens.rules.RulesScreen
import com.voltcare.app.ui.screens.shizuku.ShizukuStatusAction
import com.voltcare.app.ui.screens.stress.StressTestScreen
import com.voltcare.app.ui.screens.update.UpdateCheckAction

/** Route non-tab (tidak muncul di bottom nav), dibuka dari "Aksi Cepat" di Dashboard. */
private const val ROUTE_STRESS_TEST = "stress_test"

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
            NavigationBar {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination

                VcTab.all.forEach { tab ->
                    val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = { navigateToTab(tab.route) },
                        // Batch 1.0.15 (audit #8): ikon dekoratif; nama tab dibaca sekali dari `label` di bawah.
                        icon = { Icon(tabIcon(tab), contentDescription = null) },
                        // Batch 1.0.23: satu baris tanpa pemenggalan ("Dashboar/d" di font besar); boleh melebar tipis dari slot.
                        label = {
                            Text(
                                text = tab.label,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.wrapContentWidth(unbounded = true)
                            )
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = VcTab.Dashboard.route,
            // Batch 1.0.23: consumeWindowInsets -> Scaffold bersarang di Riwayat/Penguras/Aturan/Tes tidak menambah inset
            // status bar/navigasi sekali lagi (judul layar-layar itu sebelumnya turun satu tinggi status bar dibanding Dashboard).
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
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

package com.voltcare.app.ui.screens.drain

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.voltcare.app.ui.components.VcCard
import com.voltcare.app.ui.components.VcDivider
import com.voltcare.app.ui.components.VcToggleRow
import com.voltcare.app.ui.screens.history.HistorySegmented
import com.voltcare.app.util.AppUsageInfo
import com.voltcare.app.util.UsageStatsHelper

/** Jumlah baris app per halaman di panel Daftar App (lembar tanpa scroll: daftar panjang dibagi halaman). */
private const val SHEET_PAGE_SIZE = 4

/** Murni: jumlah halaman untuk [count] app (minimal 1). */
internal fun drainPageCount(count: Int): Int = ((count + SHEET_PAGE_SIZE - 1) / SHEET_PAGE_SIZE).coerceAtLeast(1)

/** Data yang dibaca lembar (hanya baca; semua perubahan lewat [DrainSheetActions]). */
internal class DrainSheetData(
    val apps: List<AppUsageInfo>,
    val whitelist: Set<String>,
    val selectedPackage: String?,
    val hibernateEnabled: Boolean,
    val showAllDrainApps: Boolean,
    val hasRealDrainData: Boolean,
    val listNote: String,
    val fractionOf: (AppUsageInfo) -> Float
)

/** Aksi yang dipicu lembar; logika (store, worker, dialog konfirmasi) tetap dimiliki `DrainScreen`. */
internal class DrainSheetActions(
    val onSelectPackage: (String?) -> Unit,
    val onHibernateChange: (Boolean) -> Unit,
    val onShowAllChange: (Boolean) -> Unit,
    val onToggleWhitelist: (String) -> Unit,
    val onForceStop: (AppUsageInfo) -> Unit,
    val onOpenAppSettings: (String) -> Unit,
    val onDismiss: () -> Unit
)

/**
 * Batch 1.0.103 (FASE 3/4 refactor tanpa-scroll, tab Penguras): lembar bawah MILIK tab Penguras. Isi TANPA scroll:
 * - app dipilih ([DrainSheetData.selectedPackage] != null): aksi app = whitelist Hibernate, Force Stop, Pengaturan App;
 * - selain itu dua panel lewat [HistorySegmented]: "Pengaturan" (Auto-Hibernate Terjadwal, Tampilkan Semua App) dan
 *   "Daftar App" (berhalaman [SHEET_PAGE_SIZE] app per halaman; ketuk app = buka aksi app).
 * `skipPartiallyExpanded = true` (langsung tampil penuh). Berkas ini tidak dibagi dengan tab lain.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DrainSheet(data: DrainSheetData, actions: DrainSheetActions) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pane by rememberSaveable { mutableIntStateOf(0) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    val selected = data.apps.firstOrNull { it.packageName == data.selectedPackage }

    ModalBottomSheet(
        onDismissRequest = actions.onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (selected != null) {
                AppActionsPane(app = selected, data = data, actions = actions)
            } else {
                HistorySegmented(
                    labels = listOf("Pengaturan", "Daftar App"),
                    selectedIndex = pane,
                    onSelect = { pane = it }
                )
                if (pane == 0) {
                    SettingsPane(data = data, actions = actions)
                } else {
                    ListPane(data = data, actions = actions, page = page, onPage = { page = it })
                }
            }
        }
    }
}

/** Dua saklar yang dulu ada di atas daftar layar; isi/logika tidak berubah. */
@Composable
private fun SettingsPane(data: DrainSheetData, actions: DrainSheetActions) {
    VcCard(modifier = Modifier.fillMaxWidth()) {
        // Pending #12 Auto-Hibernate Terjadwal (WorkManager, hanya app whitelist) dan Batch 54 "Tampilkan Semua App"
        // (aktif hanya bila ada data mAh riil dari dumpsys).
        VcToggleRow(
            title = "Auto-Hibernate Terjadwal",
            subtitle = if (data.whitelist.isEmpty()) {
                "Belum ada app di whitelist (buka app di Daftar App, centang \"Hibernate\")"
            } else {
                "Tiap 30 menit, force-stop ${data.whitelist.size} app whitelist"
            },
            checked = data.hibernateEnabled,
            enabled = data.whitelist.isNotEmpty(),
            onCheckedChange = actions.onHibernateChange,
            icon = Icons.Filled.Schedule
        )
        VcDivider()
        VcToggleRow(
            title = "Tampilkan Semua App (dumpsys)",
            subtitle = if (data.hasRealDrainData) {
                "Termasuk app dgn waktu pemakaian rendah/0 dalam 24 jam, asal tercatat mAh riil"
            } else {
                "Butuh Shizuku aktif & data mAh riil dulu"
            },
            checked = data.showAllDrainApps,
            enabled = data.hasRealDrainData,
            onCheckedChange = actions.onShowAllChange,
            icon = Icons.Filled.Apps
        )
    }
}

/** Daftar app berhalaman (tanpa scroll): catatan, [SHEET_PAGE_SIZE] baris, kontrol Sebelumnya/Berikutnya. */
@Composable
private fun ListPane(data: DrainSheetData, actions: DrainSheetActions, page: Int, onPage: (Int) -> Unit) {
    Text(
        text = data.listNote,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (data.apps.isEmpty()) {
        Text(
            text = "Belum ada data app.",
            style = MaterialTheme.typography.bodyMedium
        )
    } else {
        val pages = drainPageCount(data.apps.size)
        val current = page.coerceIn(0, pages - 1)
        data.apps.drop(current * SHEET_PAGE_SIZE).take(SHEET_PAGE_SIZE).forEach { app ->
            key(app.packageName) {
                DrainAppRow(
                    app = app,
                    isWhitelisted = data.whitelist.contains(app.packageName),
                    usageFraction = data.fractionOf(app),
                    onClick = { actions.onSelectPackage(app.packageName) },
                    avatarSize = 32.dp
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { onPage(current - 1) }, enabled = current > 0) { Text("Sebelumnya") }
            Text(
                text = "Hal. ${current + 1} dari $pages",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { onPage(current + 1) }, enabled = current < pages - 1) { Text("Berikutnya") }
        }
    }
}

/**
 * Aksi satu app: kartu identitas (avatar, nama, waktu pakai, mAh riil, bar porsi) + baris centang Hibernate + tombol Force Stop /
 * Pengaturan App. App sistem kritis ([isActionable] = false) hanya mendapat Pengaturan App (perilaku sama dgn sebelumnya).
 */
@Composable
private fun AppActionsPane(app: AppUsageInfo, data: DrainSheetData, actions: DrainSheetActions) {
    val actionable = isActionable(app.packageName)
    val whitelisted = data.whitelist.contains(app.packageName)
    TextButton(onClick = { actions.onSelectPackage(null) }) { Text("< Kembali") }
    VcCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppAvatar(label = app.appLabel, size = 44.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.appLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2
                    )
                    Text(
                        text = UsageStatsHelper.formatDuration(app.totalForegroundMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    app.mahEstimate?.let { mah ->
                        Text(
                            text = "\u2248 ${"%.2f".format(mah)} mAh (riil, sejak charge terakhir)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            UsageBar(fraction = data.fractionOf(app))
            if (actionable) {
                HibernateRow(
                    whitelisted = whitelisted,
                    onToggle = { actions.onToggleWhitelist(app.packageName) }
                )
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (actionable) {
            OutlinedButton(
                onClick = { actions.onForceStop(app) },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
            ) {
                Text("Force Stop", maxLines = 1)
            }
        }
        // Pending #13 (FEATURE_PARITY_GOALS.md): best-effort shortcut ke App Info bawaan Android per app, TIDAK
        // otomatis. Selalu tampil utk SEMUA app (TIDAK digate isActionable): murni navigasi ke Settings sistem.
        FilledTonalButton(
            onClick = { actions.onOpenAppSettings(app.packageName) },
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
            Text("Pengaturan App", maxLines = 1)
        }
    }
}

/** Baris centang whitelist Hibernate: seluruh baris bisa disentuh (>= 48 dp), satu kontrol bagi TalkBack. */
@Composable
private fun HibernateRow(whitelisted: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = whitelisted, role = Role.Checkbox, onValueChange = { onToggle() }),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = whitelisted, onCheckedChange = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Hibernate otomatis",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Masukkan ke whitelist Auto-Hibernate",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

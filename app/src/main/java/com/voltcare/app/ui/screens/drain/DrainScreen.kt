package com.voltcare.app.ui.screens.drain

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.voltcare.app.ui.components.VcCard
import com.voltcare.app.ui.components.VcDivider
import com.voltcare.app.ui.components.VcIconBadge
import com.voltcare.app.ui.components.VcInsightCard
import com.voltcare.app.ui.components.VcScreenHeader
import com.voltcare.app.ui.components.VcSectionLabel
import com.voltcare.app.ui.components.VcToggleRow
import com.voltcare.app.ui.components.vcTextTint
import com.voltcare.app.ui.theme.VcAmber
import com.voltcare.app.util.AppUsageInfo
import com.voltcare.app.util.HibernateWhitelistStore
import com.voltcare.app.util.HibernateWorker
import com.voltcare.app.util.ShizukuManager
import com.voltcare.app.util.UsageStatsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Tab Penguras (Drain Analyzer): top app berdasarkan waktu pemakaian foreground 24 jam
 * terakhir (via UsageStatsManager) + aksi "Force Stop" best-effort per app.
 * Lihat catatan keterbatasan API publik di UsageStatsHelper.kt.
 */
@Composable
fun DrainScreen() {
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(UsageStatsHelper.hasUsageAccessPermission(context)) }
    var apps by remember { mutableStateOf<List<AppUsageInfo>>(emptyList()) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var hibernateEnabled by remember { mutableStateOf(HibernateWhitelistStore.isEnabled(context)) }
    var whitelist by remember { mutableStateOf(HibernateWhitelistStore.getAll(context)) }
    // Batch 1.0.12 (#34): konfirmasi sebelum Auto-Hibernate benar-benar dijadwalkan.
    // rememberSaveable: dialog tidak hilang saat rotasi/recreate; status aktif tetap dari store.
    var showHibernateConfirm by rememberSaveable { mutableStateOf(false) }
    // Batch 1.0.16 (#37): konfirmasi sebelum Force Stop per app. Paket + label disimpan terpisah
    // (rememberSaveable) supaya dialog tahan rotasi tanpa menunggu `apps` dimuat ulang; null = tertutup.
    var forceStopPackage by rememberSaveable { mutableStateOf<String?>(null) }
    var forceStopLabel by rememberSaveable { mutableStateOf("") }
    // Pending #19 (2/2): true hanya kalau Shizuku aktif DAN dumpsys batterystats berhasil
    // di-parse jadi minimal 1 baris mAh riil - menentukan apakah hint "data riil" ditampilkan.
    var hasRealDrainData by remember { mutableStateOf(false) }
    // Batch 54 (permintaan user): toggle "Tampilkan Semua App" - hanya efektif kalau
    // hasRealDrainData true (lihat gating `enabled` di Switch-nya di bawah).
    var showAllDrainApps by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(refreshTrigger, showAllDrainApps) {
        hasPermission = UsageStatsHelper.hasUsageAccessPermission(context)

        // Wiring Pending #19 (2/2): dumpsys via Shizuku = shell process blocking (Process.waitFor),
        // WAJIB dijalankan di luar Main dispatcher - LaunchedEffect defaultnya Main, jadi dibungkus
        // withContext(IO) supaya UI tidak freeze menunggu proses shell selesai.
        val mahByPackage = withContext(Dispatchers.IO) {
            UsageStatsHelper.fetchDrainMahByPackage(context)
        }
        hasRealDrainData = !mahByPackage.isNullOrEmpty()

        apps = if (showAllDrainApps && hasRealDrainData) {
            // Batch 54: mode "Semua App" - dibangun langsung dari mahByPackage, TIDAK dibatasi
            // top-15 waktu pemakaian spt jalur default di bawah.
            withContext(Dispatchers.IO) {
                UsageStatsHelper.fullDrainAppList(context, mahByPackage.orEmpty())
            }
        } else {
            val proxyApps = if (hasPermission) UsageStatsHelper.topAppsByForegroundUsage(context) else emptyList()
            UsageStatsHelper.mergeDrainData(proxyApps, mahByPackage)
        }
    }

    // Batch 1.0.23: basis bar porsi = mAh riil bila ada, selain itu waktu pakai foreground (skala seragam per daftar).
    val useMahBasis = remember(apps) { apps.any { (it.mahEstimate ?: 0.0) > 0.0 } }
    val maxMah = remember(apps) { apps.maxOfOrNull { it.mahEstimate ?: 0.0 } ?: 0.0 }
    val maxForegroundMs = remember(apps) { apps.maxOfOrNull { it.totalForegroundMs } ?: 0L }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        // Satu LazyColumn datar untuk seluruh isi layar (Batch 55): header/kartu/hint = item{}, baris app = items(apps){}.
        // Batch 1.0.23: jarak tepi lewat contentPadding (konten ikut ter-scroll sampai tepi layar, tidak terpotong).
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                VcScreenHeader(
                    title = "Drain Analyzer",
                    subtitle = "App yang paling banyak memakai baterai"
                )
            }

            // Pengaturan dikelompokkan dalam SATU kartu (gaya daftar grouped). Isi/logika kedua saklar tidak berubah:
            // Pending #12 Auto-Hibernate Terjadwal (WorkManager, hanya app whitelist) dan Batch 54 "Tampilkan Semua App"
            // (aktif hanya bila ada data mAh riil dari dumpsys).
            item {
                VcCard(modifier = Modifier.fillMaxWidth()) {
                    VcToggleRow(
                        title = "Auto-Hibernate Terjadwal",
                        subtitle = if (whitelist.isEmpty()) {
                            "Belum ada app di whitelist (centang \"Hibernate\" pada app di bawah)"
                        } else {
                            "Tiap 30 menit, force-stop ${whitelist.size} app whitelist"
                        },
                        checked = hibernateEnabled,
                        enabled = whitelist.isNotEmpty(),
                        onCheckedChange = { checked ->
                            if (checked) {
                                showHibernateConfirm = true
                            } else {
                                HibernateWorker.cancel(context)
                                hibernateEnabled = false
                            }
                        },
                        icon = Icons.Filled.Schedule
                    )
                    VcDivider()
                    VcToggleRow(
                        title = "Tampilkan Semua App (dumpsys)",
                        subtitle = if (hasRealDrainData) {
                            "Termasuk app dgn waktu pemakaian rendah/0 dalam 24 jam, asal tercatat mAh riil"
                        } else {
                            "Butuh Shizuku aktif & data mAh riil dulu"
                        },
                        checked = showAllDrainApps,
                        enabled = hasRealDrainData,
                        onCheckedChange = { showAllDrainApps = it },
                        icon = Icons.Filled.Apps
                    )
                }
            }

            if (!showAllDrainApps && !hasPermission) {
                item {
                    VcCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                VcIconBadge(icon = Icons.Filled.Warning, tint = VcAmber)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        "Izin Akses Penggunaan diperlukan",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "Butuh izin \"Akses Penggunaan\" untuk melihat app paling banyak menyita waktu " +
                                            "layar 24 jam terakhir (indikator kandidat penguras baterai).",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = { UsageStatsHelper.openUsageAccessSettings(context) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Buka Pengaturan Akses Penggunaan")
                            }
                            // Batch 41 (Pending #20): shortcut kalau Shizuku sudah aktif & diizinkan - langsung
                            // "appops set ... allow" tanpa buka Settings manual. Jalur lama (tombol di atas) tetap utuh.
                            if (ShizukuManager.hasPermission()) {
                                OutlinedButton(
                                    onClick = {
                                        ShizukuManager.autoGrantUsageAccess(context)
                                        refreshTrigger++
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Izinkan Otomatis via Shizuku")
                                }
                            }
                            TextButton(
                                onClick = { refreshTrigger++ },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Sudah diizinkan, muat ulang")
                            }
                        }
                    }
                }
            } else if (apps.isEmpty()) {
                item {
                    VcInsightCard(
                        icon = Icons.Filled.Info,
                        accent = MaterialTheme.colorScheme.onSurfaceVariant,
                        title = "Belum ada data",
                        body = if (showAllDrainApps) {
                            "Tidak ada app dgn data mAh riil yang cocok ke package terinstall."
                        } else {
                            "Belum ada data pemakaian signifikan dalam 24 jam terakhir."
                        }
                    )
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        VcSectionLabel(
                            if (showAllDrainApps && hasRealDrainData) "Semua app" else "Top app 24 jam terakhir"
                        )
                        Text(
                            when {
                                showAllDrainApps && hasRealDrainData ->
                                    "Menampilkan SEMUA app dari dumpsys batterystats (Shizuku, sejak charge penuh " +
                                        "terakhir), diurutkan mAh tertinggi - termasuk app dgn waktu pemakaian " +
                                        "rendah/0 dalam 24 jam. \"Force Stop\" bersifat best-effort."
                                hasRealDrainData ->
                                    "Kolom mAh dari dumpsys batterystats (Shizuku, sejak charge penuh terakhir) - " +
                                        "app tanpa data mAh riil tetap diurutkan berdasar waktu pemakaian. " +
                                        "\"Force Stop\" bersifat best-effort."
                                else ->
                                    "Diurutkan dari waktu pemakaian tertinggi (proxy - lihat catatan di UsageStatsHelper.kt). " +
                                        "\"Force Stop\" bersifat best-effort."
                            } + " Bar = porsi terhadap app teratas (" + (if (useMahBasis) "mAh" else "waktu pakai") + ").",
                            modifier = Modifier.padding(horizontal = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(apps, key = { it.packageName }) { app ->
                    DrainAppRow(
                        app = app,
                        isWhitelisted = whitelist.contains(app.packageName),
                        usageFraction = usageFraction(app, useMahBasis, maxMah, maxForegroundMs),
                        onToggleWhitelist = {
                            HibernateWhitelistStore.toggle(context, app.packageName)
                            whitelist = HibernateWhitelistStore.getAll(context)
                        },
                        onForceStop = {
                            forceStopLabel = app.appLabel
                            forceStopPackage = app.packageName
                        },
                        onOpenSettings = {
                            UsageStatsHelper.openAppDetailsSettings(context, app.packageName)
                        }
                    )
                }
            }
        }
    }

    if (showHibernateConfirm) {
        AlertDialog(
            onDismissRequest = { showHibernateConfirm = false },
            title = { Text("Aktifkan Auto-Hibernate?") },
            text = {
                Text(
                    "Tiap 30 menit, VoltCare akan menghentikan paksa (force stop) ${whitelist.size} app di " +
                        "whitelist. App yang dihentikan berhenti berjalan sampai dibuka lagi, dan notifikasinya " +
                        "bisa tertunda. Hasil bersifat best-effort. Matikan kapan saja lewat switch ini."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showHibernateConfirm = false
                    HibernateWorker.schedule(context)
                    hibernateEnabled = true
                }) { Text("Aktifkan") }
            },
            dismissButton = { TextButton(onClick = { showHibernateConfirm = false }) { Text("Batal") } }
        )
    }

    // Batch 1.0.16 (#37): aksi Force Stop baru dijalankan setelah "Hentikan"; "Batal"/tap luar
    // menutup tanpa efek. Logika eksekusi + snackbar + refresh sama persis dengan sebelum batch ini.
    val pendingForceStop = forceStopPackage
    if (pendingForceStop != null) {
        AlertDialog(
            onDismissRequest = { forceStopPackage = null },
            title = { Text("Hentikan paksa $forceStopLabel?") },
            text = {
                Text(
                    "VoltCare akan menghentikan paksa (force stop) app ini. App berhenti berjalan " +
                        "sampai dibuka lagi, dan alarm atau notifikasinya bisa tertunda. " +
                        "Hasil bersifat best-effort."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val label = forceStopLabel
                    forceStopPackage = null
                    val success = UsageStatsHelper.killBackgroundApp(context, pendingForceStop)
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (success) "$label dihentikan" else "Gagal menghentikan $label"
                        )
                    }
                    refreshTrigger++
                }) { Text("Hentikan") }
            },
            dismissButton = { TextButton(onClick = { forceStopPackage = null }) { Text("Batal") } }
        )
    }
}

/** Porsi 0..1 terhadap app teratas; basis mAh bila [useMah], selain itu waktu pakai foreground. */
private fun usageFraction(app: AppUsageInfo, useMah: Boolean, maxMah: Double, maxMs: Long): Float = when {
    useMah -> if (maxMah > 0.0) ((app.mahEstimate ?: 0.0) / maxMah).toFloat() else 0f
    else -> if (maxMs > 0L) app.totalForegroundMs.toFloat() / maxMs else 0f
}

@Composable
private fun DrainAppRow(
    app: AppUsageInfo,
    isWhitelisted: Boolean,
    usageFraction: Float,
    onToggleWhitelist: () -> Unit,
    onForceStop: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val actionable = isActionable(app.packageName)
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
                AppAvatar(label = app.appLabel)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        app.appLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        UsageStatsHelper.formatDuration(app.totalForegroundMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    // Pending #19 (2/2): tampil hanya kalau mergeDrainData() berhasil match package ini ke UID di
                    // dumpsys batterystats - app lain tetap tampil tanpa baris ini (tidak ada data riilnya di siklus ini).
                    app.mahEstimate?.let { mah ->
                        Text(
                            "\u2248 ${"%.2f".format(mah)} mAh (riil, sejak charge terakhir)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (actionable) {
                    // Checkbox kini berlabel; seluruh kolom bisa disentuh (target sentuh besar, satu kontrol bagi TalkBack).
                    Column(
                        modifier = Modifier.toggleable(
                            value = isWhitelisted,
                            role = Role.Checkbox,
                            onValueChange = { onToggleWhitelist() }
                        ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Checkbox(checked = isWhitelisted, onCheckedChange = null)
                        Text(
                            "Hibernate",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            UsageBar(fraction = usageFraction)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (actionable) {
                    OutlinedButton(
                        onClick = onForceStop,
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
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Text("Pengaturan App", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Avatar huruf awal nama app (tanpa memuat ikon dari PackageManager: murah, tanpa I/O di Main). */
@Composable
private fun AppAvatar(label: String) {
    val initial = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(primary.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            initial,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = vcTextTint(primary)
        )
    }
}

/** Bar porsi 4 dp: jejak tipis + isi warna primer (dua Box, tanpa animasi). */
@Composable
private fun UsageBar(fraction: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}

/**
 * Fix bug (dilaporkan user via screenshot): `AppUsageInfo.isSystemApp` (dari `FLAG_SYSTEM`)
 * menandai HAMPIR SEMUA app bawaan OEM sebagai "system" - termasuk app yang user pakai
 * sehari-hari & aman di-force-stop (Launcher/"Peluncur XOS", "Jam", komponen Transsion
 * "TranResolver"), khususnya di ROM custom (mis. Transsion XOS) yang menandai banyak app
 * preinstall sbg system partition walau fungsinya persis app biasa. Akibatnya SELURUH baris
 * kehilangan checkbox+tombol Force Stop di device seperti itu - bukan bug render, blanket
 * filter yang kelewat luas.
 *
 * Diganti jadi blocklist EKSPLISIT hanya untuk komponen sistem yang benar-benar kritis kalau
 * di-force-stop (bisa bikin UI sistem crash/reboot loop) - selain itu, SEMUA app (termasuk
 * yang FLAG_SYSTEM) tetap actionable, sesuai maksud awal fitur.
 */
private val CRITICAL_SYSTEM_PACKAGES = setOf(
    "android",
    "com.android.systemui",
    "com.android.settings",
    "com.android.phone"
)

private fun isActionable(packageName: String): Boolean = packageName !in CRITICAL_SYSTEM_PACKAGES

package com.voltcare.app.ui.screens.drain

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.voltcare.app.ui.components.VcCard
import com.voltcare.app.ui.components.VcIconBadge
import com.voltcare.app.ui.components.VcInsightCard
import com.voltcare.app.ui.components.VcScreenHeader
import com.voltcare.app.ui.components.VcSectionLabel
import com.voltcare.app.ui.components.vcTextTint
import com.voltcare.app.ui.screens.history.textBudgetFactor
import com.voltcare.app.ui.theme.PhosphorButton
import com.voltcare.app.ui.theme.PhosphorListRow
import com.voltcare.app.ui.theme.VcAmber
import com.voltcare.app.ui.theme.vcIsPhosphor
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
 *
 * Batch 1.0.103 (FASE 3/4 refactor tanpa-scroll, tab Penguras): layar TIDAK lagi menggulir (tanpa `LazyColumn`/`verticalScroll`).
 * Layar = judul + SATU daftar ringkas "top app" sebanyak yang muat ([drainLayoutFor], dari `BoxWithConstraints`) + satu baris
 * pintu ke [DrainSheet] (lembar bawah MILIK tab ini: Pengaturan [Auto-Hibernate, Semua App], Daftar App berhalaman, dan aksi per app
 * [whitelist Hibernate, Force Stop, Pengaturan App]). Mengetuk baris app membuka lembar langsung di aksi app itu. Logika data
 * (pemuatan `UsageStatsHelper`, dumpsys via Shizuku, whitelist, dialog konfirmasi) TIDAK berubah.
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
    // hasRealDrainData true (lihat gating `enabled` di saklarnya di DrainSheet).
    var showAllDrainApps by remember { mutableStateOf(false) }
    // Batch 1.0.103: lembar bawah milik tab ini. `sheetPackage` != null = lembar langsung di aksi app itu.
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var sheetPackage by rememberSaveable { mutableStateOf<String?>(null) }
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
    val showAllActive = showAllDrainApps && hasRealDrainData

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val layout = drainLayoutFor(maxHeight.value, LocalDensity.current.fontScale)
            // Batch 1.0.113 (laporan user: baris pintu lembar tumpang tindih/terpotong): anggaran tinggi di bawah hanya perkiraan dan
            // tidak memperhitungkan fontScale perangkat (1,15) -> daftar melebihi ruang dan baris pintu (anak terakhir Column) ikut
            // diperas/ditimpa. Sekarang isi atas = Column berbobot yang dipotong, baris pintu DI LUAR dan diukur lebih dulu: yang
            // terpotong (bila ada) baris app terbawah, bukan pintu lembarnya.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = DRAIN_PAD_V_DP.dp),
                verticalArrangement = Arrangement.spacedBy(layout.gapDp.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds(),
                    verticalArrangement = Arrangement.spacedBy(layout.gapDp.dp)
                ) {
                    VcScreenHeader(
                        title = "Drain Analyzer",
                        subtitle = if (layout.compact) null else "App yang paling banyak memakai baterai"
                    )
                    when {
                        !showAllDrainApps && !hasPermission -> PermissionCard(
                            canGrantViaShizuku = ShizukuManager.hasPermission(),
                            onOpenSettings = { UsageStatsHelper.openUsageAccessSettings(context) },
                            onGrantViaShizuku = {
                                ShizukuManager.autoGrantUsageAccess(context)
                                refreshTrigger++
                            },
                            onReload = { refreshTrigger++ }
                        )
                        apps.isEmpty() -> VcInsightCard(
                            icon = Icons.Filled.Info,
                            accent = MaterialTheme.colorScheme.onSurfaceVariant,
                            title = "Belum ada data",
                            body = if (showAllDrainApps) {
                                "Tidak ada app dgn data mAh riil yang cocok ke package terinstall."
                            } else {
                                "Belum ada data pemakaian signifikan dalam 24 jam terakhir."
                            }
                        )
                        else -> {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                VcSectionLabel(if (showAllActive) "Semua app" else "Top app 24 jam terakhir")
                                Text(
                                    text = "Ketuk untuk aksi \u2022 bar = ${if (useMahBasis) "mAh" else "waktu pakai"}",
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            apps.take(layout.rows).forEach { app ->
                                key(app.packageName) {
                                    DrainAppRow(
                                        app = app,
                                        isWhitelisted = whitelist.contains(app.packageName),
                                        usageFraction = usageFraction(app, useMahBasis, maxMah, maxForegroundMs),
                                        onClick = {
                                            sheetPackage = app.packageName
                                            sheetOpen = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                SheetEntryCard(
                    subtitle = "${apps.size} app \u2022 Auto-Hibernate ${if (hibernateEnabled) "aktif" else "mati"}",
                    onClick = {
                        sheetPackage = null
                        sheetOpen = true
                    }
                )
            }
        }
    }

    if (sheetOpen) {
        DrainSheet(
            data = DrainSheetData(
                apps = apps,
                whitelist = whitelist,
                selectedPackage = sheetPackage,
                hibernateEnabled = hibernateEnabled,
                showAllDrainApps = showAllDrainApps,
                hasRealDrainData = hasRealDrainData,
                listNote = drainListNote(showAllActive, hasRealDrainData, useMahBasis),
                fractionOf = { usageFraction(it, useMahBasis, maxMah, maxForegroundMs) }
            ),
            actions = DrainSheetActions(
                onSelectPackage = { sheetPackage = it },
                onHibernateChange = { checked ->
                    if (checked) {
                        showHibernateConfirm = true
                    } else {
                        HibernateWorker.cancel(context)
                        hibernateEnabled = false
                    }
                },
                onShowAllChange = { showAllDrainApps = it },
                onToggleWhitelist = { packageName ->
                    HibernateWhitelistStore.toggle(context, packageName)
                    whitelist = HibernateWhitelistStore.getAll(context)
                },
                onForceStop = { app ->
                    forceStopLabel = app.appLabel
                    forceStopPackage = app.packageName
                },
                onOpenAppSettings = { packageName ->
                    // Menutup lembar dulu: pindah ke Settings sistem, kembali ke layar tab yang bersih.
                    sheetOpen = false
                    sheetPackage = null
                    UsageStatsHelper.openAppDetailsSettings(context, packageName)
                },
                onDismiss = {
                    sheetOpen = false
                    sheetPackage = null
                }
            )
        )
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
                DrainActionButton(
                    onClick = {
                        showHibernateConfirm = false
                        HibernateWorker.schedule(context)
                        hibernateEnabled = true
                    },
                    modifier = Modifier.widthIn(min = DRAIN_DIALOG_BUTTON_DP.dp),
                    filled = false
                ) { Text("Aktifkan") }
            },
            dismissButton = {
                DrainActionButton(
                    onClick = { showHibernateConfirm = false },
                    modifier = Modifier.widthIn(min = DRAIN_DIALOG_BUTTON_DP.dp),
                    filled = false
                ) { Text("Batal") }
            }
        )
    }

    // Batch 1.0.16 (#37): aksi Force Stop baru dijalankan setelah "Hentikan"; "Batal"/tap luar
    // menutup tanpa efek. Batch 1.0.103: "Hentikan" juga menutup lembar bawah supaya snackbar hasil terlihat
    // (snackbar layar tertutup scrim lembar); eksekusi + snackbar + refresh sama persis dengan sebelumnya.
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
                DrainActionButton(
                    onClick = {
                        val label = forceStopLabel
                        forceStopPackage = null
                        sheetOpen = false
                        sheetPackage = null
                        val success = UsageStatsHelper.killBackgroundApp(context, pendingForceStop)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (success) "$label dihentikan" else "Gagal menghentikan $label"
                            )
                        }
                        refreshTrigger++
                    },
                    modifier = Modifier.widthIn(min = DRAIN_DIALOG_BUTTON_DP.dp),
                    filled = false
                ) { Text("Hentikan") }
            },
            dismissButton = {
                DrainActionButton(
                    onClick = { forceStopPackage = null },
                    modifier = Modifier.widthIn(min = DRAIN_DIALOG_BUTTON_DP.dp),
                    filled = false
                ) { Text("Batal") }
            }
        )
    }
}

/** Lebar minimum (dp) tombol dialog Penguras: pasangan (Aktifkan/Hentikan + Batal) selalu selebar sama. */
private const val DRAIN_DIALOG_BUTTON_DP = 96

/**
 * Tombol aksi tab Penguras (aturan wajib "bebas riak + simetris", Batch 1.0.120). Phosphor = `PhosphorButton` (ditekan = kedalaman 3D
 * seketika, TANPA riak M3); tema lain = `Button` M3 ([filled] = true) atau `TextButton` ([filled] = false, untuk dialog). Tombol yang
 * berpasangan/bertumpuk memakai [filled] yang sama supaya gayanya sama.
 */
@Composable
private fun DrainActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    when {
        vcIsPhosphor() -> PhosphorButton(onClick = onClick, modifier = modifier, content = content)
        filled -> Button(onClick = onClick, modifier = modifier, content = content)
        else -> TextButton(onClick = onClick, modifier = modifier, content = content)
    }
}

/** Padding vertikal atas/bawah layar Penguras (dp). */
private const val DRAIN_PAD_V_DP = 12

/**
 * Anggaran tinggi (dp) layar tanpa scroll. Mode lega: tetap = padding + header berjudul-kecil + label bagian + baris pintu + 3 jarak
 * antar blok; tiap baris app = [DRAIN_ROW_DP] + jarak. Mode ringkas (tanpa subjudul) dipakai bila mode lega memuat < [DRAIN_ROOMY_MIN_ROWS]
 * baris. Angka = perkiraan desk-check, BUKAN hasil ukur di perangkat; layar lebih pendek dari anggaran dipotong (`clipToBounds`).
 */
private const val DRAIN_FIXED_ROOMY_DP = 226
private const val DRAIN_FIXED_COMPACT_DP = 190
private const val DRAIN_ROW_DP = 92
private const val DRAIN_ROOMY_GAP_DP = 12
private const val DRAIN_COMPACT_GAP_DP = 8
private const val DRAIN_ROOMY_MIN_ROWS = 4
private const val DRAIN_MAX_ROWS = 6
private const val DRAIN_ENTRY_ROW_DP = 60

/** Nama app dan keterangan maks 2 baris (tanpa elipsis); [DRAIN_ROW_DP] 70 -> 92 memuat nama 1 baris + keterangan 2 baris pada fontScale 1,15. */
private const val DRAIN_NAME_MAX_LINES = 2
private const val DRAIN_SUBTITLE_MAX_LINES = 2

/** Ukuran yang menentukan Penguras muat satu layar: mode ringkas + jumlah baris app yang ditampilkan. */
internal class DrainLayout(val compact: Boolean, val rows: Int) {
    val gapDp: Int get() = if (compact) DRAIN_COMPACT_GAP_DP else DRAIN_ROOMY_GAP_DP
}

/** fontScale dasar anggaran Penguras (perangkat uji user); pada nilai ini [textBudgetFactor] = 1 dan hasil sama dgn anggaran lama. */
private const val DRAIN_BUDGET_FONT_SCALE = 1.15f

/**
 * Murni (tanpa Compose): [heightDp] = tinggi area tab dari `BoxWithConstraints` -> mode + jumlah baris app (1..6). Batch 1.0.150:
 * blok tetap (header, label, baris pintu) dan tinggi tiap baris app dikali [textBudgetFactor] dari [fontScale] (pola Riwayat/Dashboard),
 * jadi teks lebih besar memuat lebih sedikit baris (bukan memotong baris pintu/baris app) dan teks lebih kecil memuat lebih banyak.
 */
internal fun drainLayoutFor(heightDp: Float, fontScale: Float = DRAIN_BUDGET_FONT_SCALE): DrainLayout {
    val budget = textBudgetFactor(fontScale)
    val rowDp = DRAIN_ROW_DP * budget
    val roomyRows = ((heightDp - DRAIN_FIXED_ROOMY_DP * budget) / (rowDp + DRAIN_ROOMY_GAP_DP)).toInt()
    if (roomyRows >= DRAIN_ROOMY_MIN_ROWS) {
        return DrainLayout(compact = false, rows = roomyRows.coerceAtMost(DRAIN_MAX_ROWS))
    }
    val compactRows = ((heightDp - DRAIN_FIXED_COMPACT_DP * budget) / (rowDp + DRAIN_COMPACT_GAP_DP)).toInt()
    return DrainLayout(compact = true, rows = compactRows.coerceIn(1, DRAIN_MAX_ROWS))
}

/** Penjelasan daftar (dulu teks di atas daftar layar; kini di panel Daftar App pada [DrainSheet]). */
private fun drainListNote(showAllActive: Boolean, hasRealDrainData: Boolean, useMahBasis: Boolean): String = when {
    showAllActive ->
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
} + " Bar = porsi terhadap app teratas (" + (if (useMahBasis) "mAh" else "waktu pakai") + ")."

/** Porsi 0..1 terhadap app teratas; basis mAh bila [useMah], selain itu waktu pakai foreground. */
private fun usageFraction(app: AppUsageInfo, useMah: Boolean, maxMah: Double, maxMs: Long): Float = when {
    useMah -> if (maxMah > 0.0) ((app.mahEstimate ?: 0.0) / maxMah).toFloat() else 0f
    else -> if (maxMs > 0L) app.totalForegroundMs.toFloat() / maxMs else 0f
}

/** Keterangan satu baris app: waktu pakai, mAh riil (bila ada), dan tanda whitelist Hibernate. */
internal fun drainSubtitle(app: AppUsageInfo, whitelisted: Boolean): String = buildString {
    append(UsageStatsHelper.formatDuration(app.totalForegroundMs))
    // Pending #19 (2/2): hanya bila mergeDrainData() berhasil mencocokkan package ini ke UID di dumpsys batterystats.
    app.mahEstimate?.let { mah -> append(" \u2022 \u2248 ").append("%.2f".format(mah)).append(" mAh") }
    if (whitelisted) append(" \u2022 Hibernate")
}

/** Kartu izin Akses Penggunaan (tampil bila izin belum ada dan mode Semua App mati). Isi tombol sama dengan sebelumnya. */
@Composable
private fun PermissionCard(
    canGrantViaShizuku: Boolean,
    onOpenSettings: () -> Unit,
    onGrantViaShizuku: () -> Unit,
    onReload: () -> Unit
) {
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
            DrainActionButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                Text("Buka Akses Penggunaan")
            }
            // Batch 41 (Pending #20): shortcut kalau Shizuku sudah aktif & diizinkan - langsung
            // "appops set ... allow" tanpa buka Settings manual. Jalur lama (tombol di atas) tetap utuh.
            if (canGrantViaShizuku) {
                DrainActionButton(onClick = onGrantViaShizuku, modifier = Modifier.fillMaxWidth()) {
                    Text("Izinkan via Shizuku")
                }
            }
            DrainActionButton(onClick = onReload, modifier = Modifier.fillMaxWidth()) {
                Text("Sudah Diizinkan, Muat Ulang")
            }
        }
    }
}

/** Baris pintu lembar: ikon + judul + keterangan + panah naik; seluruh kartu bisa disentuh. */
@Composable
private fun SheetEntryCard(subtitle: String, onClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    VcCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = DRAIN_ENTRY_ROW_DP.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VcIconBadge(icon = Icons.Filled.Apps, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Daftar App & Opsi",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
            }
            Icon(
                imageVector = Icons.Filled.KeyboardArrowUp,
                contentDescription = "Buka pengaturan dan daftar app",
                tint = muted
            )
        }
    }
}

/**
 * Baris app ringkas (satu kartu): avatar + nama + keterangan satu baris + bar porsi. Seluruh kartu bisa disentuh = buka aksi app
 * di [DrainSheet]. Dipakai juga oleh panel Daftar App di lembar (avatar lebih kecil).
 */
@Composable
internal fun DrainAppRow(
    app: AppUsageInfo,
    isWhitelisted: Boolean,
    usageFraction: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    avatarSize: Dp = 36.dp
) {
    // Batch 1.0.130: tema Phosphor = baris `.crt-list` (datar, rel kiri, tekan seketika + getar tegas); tema lain tetap kartu.
    if (vcIsPhosphor()) {
        PhosphorListRow(modifier = modifier.fillMaxWidth(), onClick = onClick) {
            DrainAppRowBody(app, isWhitelisted, usageFraction, avatarSize)
        }
    } else {
        VcCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
            DrainAppRowBody(app, isWhitelisted, usageFraction, avatarSize)
        }
    }
}

/** Isi baris app (avatar + nama + keterangan + bar porsi), dipakai bersama oleh kartu tema lain dan baris `.crt-list` Phosphor. */
@Composable
private fun DrainAppRowBody(
    app: AppUsageInfo,
    isWhitelisted: Boolean,
    usageFraction: Float,
    avatarSize: Dp
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppAvatar(label = app.appLabel, size = avatarSize)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    app.appLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = DRAIN_NAME_MAX_LINES
                )
                Text(
                    drainSubtitle(app, isWhitelisted),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = DRAIN_SUBTITLE_MAX_LINES
                )
            }
        }
        UsageBar(fraction = usageFraction)
    }
}

/** Avatar huruf awal nama app (tanpa memuat ikon dari PackageManager: murah, tanpa I/O di Main). */
@Composable
internal fun AppAvatar(label: String, size: Dp = 40.dp) {
    val initial = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(primary.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            initial,
            style = if (size < 40.dp) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = vcTextTint(primary)
        )
    }
}

/** Bar porsi 4 dp: jejak tipis + isi warna primer (dua Box, tanpa animasi). */
@Composable
internal fun UsageBar(fraction: Float) {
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

internal fun isActionable(packageName: String): Boolean = packageName !in CRITICAL_SYSTEM_PACKAGES

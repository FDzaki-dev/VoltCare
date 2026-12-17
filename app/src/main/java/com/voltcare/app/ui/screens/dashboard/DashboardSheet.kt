package com.voltcare.app.ui.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.voltcare.app.ui.components.SheetPaneFade
import com.voltcare.app.ui.components.VcCard
import com.voltcare.app.ui.components.VcIconBadge
import com.voltcare.app.ui.components.VcInsightCard
import com.voltcare.app.ui.components.VcSheet
import com.voltcare.app.ui.components.rememberVcSheetState
import com.voltcare.app.ui.screens.history.HistorySegmented
import com.voltcare.app.ui.theme.KleinPushButton
import com.voltcare.app.ui.theme.PhosphorButton
import com.voltcare.app.ui.theme.VcAmber
import com.voltcare.app.ui.theme.VcGreen
import com.voltcare.app.ui.theme.VcRed
import com.voltcare.app.ui.theme.vcIsKlein
import com.voltcare.app.ui.theme.vcIsPhosphor
import kotlinx.coroutines.launch

/**
 * Batch 1.0.101 (FASE 1/4 refactor tanpa-scroll, tab Dashboard): lembar bawah MILIK tab Dashboard. Layar Dashboard tidak lagi
 * menggulir; apa pun yang tidak muat di satu layar dipindah ke sini: saran kontekstual, Siklus Charge, dan dua ubin Aksi Cepat
 * (Tes Baterai, Kalibrasi). Isinya tetap/pendek (TANPA `verticalScroll`), `skipPartiallyExpanded = true` supaya lembar langsung
 * tampil penuh tanpa keadaan setengah-terbuka yang menuntut geser di dalamnya.
 *
 * Aksi yang berpindah layar/tab ([onOpenStressTest], tombol saran) menutup lembar DULU (animasi tutup selesai), baru dijalankan.
 * Batch 1.0.143: lembar punya dua panel lewat [HistorySegmented] (bisa digeser): "Saran & Aksi" (isi di atas) dan "Izin"
 * ([PermissionStatusPane], berkas `PermissionStatusCard.kt`).
 * Tiap tab punya lembar sendiri (aturan user 2026-12-17): Riwayat/Penguras/Aturan membuat berkas `*Sheet.kt` masing-masing di
 * fase berikutnya; berkas ini tidak dibagi dengan tab lain.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardSheet(
    state: DashboardUiState,
    advice: DashboardAdvice?,
    calibrating: Boolean,
    onDismiss: () -> Unit,
    onStartCalibration: () -> Unit,
    onOpenStressTest: () -> Unit
) {
    val sheetState = rememberVcSheetState()
    val scope = rememberCoroutineScope()
    var pane by rememberSaveable { mutableIntStateOf(0) }
    // Tutup dengan animasi, lalu (setelah selesai) lepas komposisi lembar dan jalankan aksi lanjutan.
    val closeThen: (() -> Unit) -> Unit = { after ->
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            after()
        }
    }

    VcSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(SHEET_GAP_DP.dp)
        ) {
            // Batch 1.0.143: dua panel (pil sejajar, bisa digeser): "Saran & Aksi" (isi lama tak berubah) dan "Izin" (kartu status izin).
            HistorySegmented(
                labels = listOf("Saran & Aksi", "Izin"),
                selectedIndex = pane,
                onSelect = { pane = it }
            )
            SheetPaneFade(pane) { shown ->
                if (shown == 0) {
                    ActionsPane(
                        state = state,
                        advice = advice,
                        calibrating = calibrating,
                        onStartCalibration = onStartCalibration,
                        onOpenStressTest = { closeThen(onOpenStressTest) },
                        onAdviceAction = { act -> closeThen(act) }
                    )
                } else {
                    PermissionStatusPane()
                }
            }
        }
    }
}

/** Panel "Saran & Aksi": saran kontekstual, Siklus Charge, dan dua ubin Aksi Cepat (isi dan logika sama persis dengan sebelum Batch 1.0.143). */
@Composable
private fun ActionsPane(
    state: DashboardUiState,
    advice: DashboardAdvice?,
    calibrating: Boolean,
    onStartCalibration: () -> Unit,
    onOpenStressTest: () -> Unit,
    onAdviceAction: (() -> Unit) -> Unit
) {
    if (advice != null) {
        val act = advice.onAction
        VcInsightCard(
            icon = advice.icon,
            accent = advice.accent,
            title = advice.title,
            body = advice.body,
            highlighted = true,
            actionLabel = advice.actionLabel,
            onAction = if (act != null) ({ onAdviceAction(act) }) else null
        )
    } else {
        VcInsightCard(
            icon = Icons.Filled.Info,
            accent = MaterialTheme.colorScheme.primary,
            title = "Belum ada saran",
            body = "Saran muncul bila suhu, level, atau kesehatan baterai perlu perhatian."
        )
    }
    CycleCard(cycleCount = state.cycleCount)
    QuickActionsRow(
        calibrating = calibrating,
        onStartCalibration = onStartCalibration,
        onOpenStressTest = onOpenStressTest
    )
}

/** Jarak vertikal antar blok di dalam lembar Dashboard (dp). */
private const val SHEET_GAP_DP = 12

/** Saran kontekstual: judul + isi + (opsional) tombol aksi. Ambang suhu sama dengan HistoryViewModel (35/40 derajat C). */
internal class DashboardAdvice(
    val icon: ImageVector,
    val accent: Color,
    val title: String,
    val body: String,
    val actionLabel: String?,
    val onAction: (() -> Unit)?
)

internal fun adviceFor(
    state: DashboardUiState,
    onOpenDrain: () -> Unit,
    onOpenRules: () -> Unit
): DashboardAdvice? = when {
    state.percent < 0 -> null
    state.temperatureC >= 40f -> DashboardAdvice(
        icon = Icons.Filled.Warning,
        accent = VcRed,
        title = "Baterai terlalu panas (${state.temperatureC}°C)",
        body = "Lepas charger dan hentikan pemakaian berat sampai suhu turun. Cek app yang paling banyak memakai daya.",
        actionLabel = "Cek Penguras",
        onAction = onOpenDrain
    )
    state.temperatureC >= 35f -> DashboardAdvice(
        icon = Icons.Filled.Thermostat,
        accent = VcAmber,
        title = "Baterai terasa hangat (${state.temperatureC}°C)",
        body = "Hindari game atau video lama selagi charging. Cek app yang paling banyak memakai daya.",
        actionLabel = "Cek Penguras",
        onAction = onOpenDrain
    )
    state.isCharging && state.percent >= 80 -> DashboardAdvice(
        icon = Icons.Filled.BatteryChargingFull,
        accent = VcGreen,
        title = "Baterai sudah ${state.percent}%",
        body = "Cabut charger untuk menjaga umur baterai. Atur alarm otomatis agar tidak lupa.",
        actionLabel = "Atur Alarm Batas Charge",
        onAction = onOpenRules
    )
    state.healthPercent in 1..69 -> DashboardAdvice(
        icon = Icons.Filled.Info,
        accent = VcAmber,
        title = "Kesehatan baterai menurun (${state.healthPercent}%)",
        body = "Kapasitas sudah berkurang sehingga waktu pakai terasa lebih pendek. Kalibrasi ulang memastikan angkanya akurat.",
        actionLabel = null,
        onAction = null
    )
    else -> null
}

/** Siklus Charge: satu baris label + hitungan (dulu baris terakhir kartu Kondisi Baterai di layar utama). */
@Composable
private fun CycleCard(cycleCount: Int) {
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    VcCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Autorenew,
                contentDescription = null,
                tint = neutral,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Siklus Charge",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = neutral
            )
            Text(
                text = "$cycleCount×",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

/** Dua ubin Aksi Cepat berdampingan (tinggi sama): Tes Baterai (buka layar tes) dan Kalibrasi Health (mulai sesi). */
@Composable
private fun QuickActionsRow(
    calibrating: Boolean,
    onStartCalibration: () -> Unit,
    onOpenStressTest: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ActionTile(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            icon = Icons.Filled.Timer,
            title = "Tes Baterai",
            caption = "10 menit, lepas charger",
            buttonText = "Buka",
            onClick = onOpenStressTest
        )
        ActionTile(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            icon = Icons.Filled.Autorenew,
            title = "Kalibrasi",
            caption = if (calibrating) {
                "Jangan cabut charger; sesi batal bila dicabut."
            } else {
                "Charge 0-100% 3× agar Health akurat"
            },
            buttonText = if (calibrating) "Berjalan" else "Mulai",
            onClick = onStartCalibration,
            enabled = !calibrating
        )
    }
}

/** Ubin aksi: lencana ikon + judul, keterangan (minimal 2 baris agar tombol kedua ubin sejajar), tombol penuh-lebar. */
@Composable
private fun ActionTile(
    icon: ImageVector,
    title: String,
    caption: String,
    buttonText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    VcCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Judul di barisnya sendiri (tanpa batas baris, tidak pernah terpotong) supaya "Tes Baterai" tidak terpotong jadi "Tes" oleh lencana di sampingnya.
            VcIconBadge(icon = icon, tint = MaterialTheme.colorScheme.primary, size = 28.dp)
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            // Keterangan menyerap sisa tinggi sehingga tombol kedua ubin selalu sejajar di dasar.
            Text(
                text = caption,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 2
            )
            // Batch 1.0.82: tema Klein = tombol dorong taktil (timbul -> ditekan cekung); Batch 1.0.93: Phosphor = `.crt-btn` sendiri (bevel timbul, ditekan = `.is-active` + lampu menyala); tema lain tetap Button M3.
            if (vcIsKlein()) {
                KleinPushButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                    Text(buttonText)
                }
            } else if (vcIsPhosphor()) {
                PhosphorButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                    Text(buttonText)
                }
            } else {
                Button(
                    onClick = onClick,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(buttonText)
                }
            }
        }
    }
}

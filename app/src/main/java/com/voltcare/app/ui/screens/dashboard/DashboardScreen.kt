package com.voltcare.app.ui.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voltcare.app.util.HapticHelper
import com.voltcare.app.util.RecentsHelper

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel = viewModel(),
    startAction: @Composable () -> Unit = {},
    endAction: @Composable () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val calibrating by viewModel.calibrationInProgress.collectAsStateWithLifecycle()

    // TIDAK pakai Scaffold di sini -- screen ini sudah dibungkus Scaffold di NavGraph.kt.
    // Insets/systemBars sudah dikonsumsi SATU KALI di titik itu (Aturan Emas: hindari
    // redundansi, lihat dokumentasi_insets_targetsdk34.md & PROJECT_STATE Batch 31).
    // Fix (audit UX, terverifikasi): Column ini sebelumnya TIDAK scroll - di layar kecil atau
    // skala font/display besar, kartu paling bawah (Cycle/tombol Kalibrasi) bisa ke-clip tanpa
    // cara menjangkaunya. Cukup tambah verticalScroll di Column yang sama (bukan LazyColumn -
    // isinya fixed, bukan list dinamis) - 0 perubahan state/logic/data flow di bawah ini.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
            // Batch 32 fix: Shizuku & Update dulu di-overlay absolut (Box+padding top=64dp)
            // di NavGraph.kt -> numpuk di atas kartu Health/Suhu di layar kecil/font besar.
            // Sekarang jadi bagian alur Row (bukan overlay), jadi TIDAK BISA overlap lagi.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Dashboard",
                    style = MaterialTheme.typography.headlineMedium
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    startAction()
                    endAction()
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricCard(
                    modifier = Modifier.weight(1f),
                    label = "Health",
                    value = "${state.healthPercent}%",
                    sub = state.healthLabel
                )
                MetricCard(
                    modifier = Modifier.weight(1f),
                    label = "Suhu",
                    value = "${state.temperatureC}\u00B0C"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricCard(
                    modifier = Modifier.weight(1f),
                    label = "Volt",
                    value = "${state.voltage}V"
                )
                MetricCard(
                    modifier = Modifier.weight(1f),
                    label = "Cas",
                    value = "${state.currentMa}mA",
                    sub = state.chargerSpeedLabel
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricCard(
                    modifier = Modifier.weight(1f),
                    label = state.estimateLabel,
                    value = formatEstimate(state.estimateMinutes)
                )
                MetricCard(
                    modifier = Modifier.weight(1f),
                    label = "Cycle",
                    value = "${state.cycleCount}x"
                )
            }

            RecentsToggleCard()

            Button(
                onClick = { viewModel.startCalibration() },
                enabled = !calibrating,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (calibrating) "Kalibrasi berjalan..." else "Mulai Kalibrasi")
            }
    }
}

/**
 * Batch 1.0.20: saklar "Sembunyikan dari Recent Apps". Seluruh baris bisa disentuh (`toggleable`, role Switch) sehingga
 * TalkBack membaca satu kontrol; `Switch` hanya visual. Status dibaca dari [RecentsHelper] (SharedPreferences) tiap
 * komposisi baru, jadi tahan rotasi dan process recreation.
 */
@Composable
private fun RecentsToggleCard() {
    val context = LocalContext.current
    var excluded by remember { mutableStateOf(RecentsHelper.isExcluded(context)) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = excluded,
                    role = Role.Switch,
                    onValueChange = { checked ->
                        excluded = checked
                        HapticHelper.toggle(context, checked)
                        RecentsHelper.setExcluded(context, checked)
                    }
                )
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sembunyikan dari Recent Apps",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (excluded) {
                        "Aktif: VoltCare tidak tampil di daftar aplikasi terbaru. Pemantauan baterai tetap berjalan."
                    } else {
                        "Mati: VoltCare tampil di daftar aplikasi terbaru."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Switch(checked = excluded, onCheckedChange = null)
        }
    }
}

@Composable
private fun MetricCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    sub: String? = null
) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall)
            Text(text = value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (sub != null) {
                Text(text = sub, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun formatEstimate(minutes: Int): String {
    if (minutes < 0) return "-"
    val h = minutes / 60
    val m = minutes % 60
    return "${h}j ${m}m"
}

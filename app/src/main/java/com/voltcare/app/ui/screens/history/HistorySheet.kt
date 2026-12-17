package com.voltcare.app.ui.screens.history

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.voltcare.app.ui.components.VcCard
import com.voltcare.app.ui.components.VcDivider
import com.voltcare.app.ui.components.VcIconBadge
import com.voltcare.app.ui.components.vcStatusColor
import com.voltcare.app.ui.components.vcTextTint
import com.voltcare.app.ui.theme.KleinShapeKind
import com.voltcare.app.ui.theme.KleinShapes
import com.voltcare.app.ui.theme.LocalReliefFamily
import com.voltcare.app.ui.theme.PhosphorShapes
import com.voltcare.app.ui.theme.vcIsKlein
import com.voltcare.app.ui.theme.vcIsPhosphor

/**
 * Batch 1.0.102 (FASE 2/4 refactor tanpa-scroll, tab Riwayat): lembar bawah MILIK tab Riwayat. Layar Riwayat tidak lagi
 * menggulir; yang tak muat di satu layar pindah ke sini, dibagi dua panel supaya tiap panel pendek dan TANPA scroll:
 * "Kesimpulan" (kesimpulan kesehatan + suhu, siklus charge, jumlah catatan, rentang) dan "Simpan Data" (ekspor CSV + Bagikan).
 * `skipPartiallyExpanded = true` (langsung tampil penuh). Berkas ini tidak dibagi dengan tab lain.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HistorySheet(
    state: HistoryUiState,
    exportState: ExportState,
    onExport: () -> Unit,
    onExportReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pane by rememberSaveable { mutableIntStateOf(0) }
    val healthColor = vcStatusColor(state.healthStatusLabel)
    val tempColor = vcStatusColor(state.tempStatusLabel)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HistorySegmented(
                labels = listOf("Kesimpulan", "Simpan Data"),
                selectedIndex = pane,
                onSelect = { pane = it }
            )
            if (pane == 0) {
                InsightsCard(state = state, healthColor = healthColor, tempColor = tempColor)
                StatsCard(state = state)
            } else {
                ExportCard(state = state, exportState = exportState, onExport = onExport, onReset = onExportReset)
            }
        }
    }
}

@Composable
private fun historyButtonShape(): Shape = when {
    vcIsKlein() -> KleinShapes.of(KleinShapeKind.PLATE, LocalReliefFamily.current.silhouette)
    vcIsPhosphor() -> PhosphorShapes.Control
    else -> ButtonDefaults.shape
}

/** Kesimpulan kesehatan + suhu dalam SATU kartu (dua baris dipisah garis tipis). */
@Composable
private fun InsightsCard(state: HistoryUiState, healthColor: Color, tempColor: Color) {
    VcCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            InsightRow(
                icon = Icons.Filled.Favorite,
                accent = healthColor,
                title = "Kesehatan baterai ${state.healthStatusLabel.lowercase()} (${state.avgHealthPercent}%)",
                body = state.healthInsightText
            )
            VcDivider()
            InsightRow(
                icon = Icons.Filled.Thermostat,
                accent = tempColor,
                title = "Suhu ${state.tempStatusLabel.lowercase()} (rata-rata ${HistoryFormat.celsius(state.avgTemperatureC)})",
                body = state.tempInsightText
            )
        }
    }
}

@Composable
private fun InsightRow(icon: ImageVector, accent: Color, title: String, body: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        VcIconBadge(icon = icon, tint = accent, size = 32.dp)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Angka pendukung (dulu baris bawah kartu ringkasan + rentang di kartu ringkasan layar): siklus, jumlah catatan, rentang. */
@Composable
private fun StatsCard(state: HistoryUiState) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    VcCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MiniStat(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Filled.Autorenew,
                    label = "Siklus charge",
                    value = "${state.cyclesInPeriod}×"
                )
                MiniStat(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Filled.BarChart,
                    label = "Catatan data",
                    value = HistoryFormat.count(state.logs.size)
                )
            }
            VcDivider()
            Text(
                text = HistoryFormat.healthRange(state.minHealthPercent, state.maxHealthPercent),
                style = MaterialTheme.typography.bodySmall,
                color = muted
            )
            Text(
                text = HistoryFormat.temperatureRange(state.minTemperatureC, state.maxTemperatureC),
                style = MaterialTheme.typography.bodySmall,
                color = muted
            )
        }
    }
}

@Composable
private fun MiniStat(icon: ImageVector, label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VcIconBadge(
            icon = icon,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            size = 32.dp
        )
        Column {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/**
 * Kartu "Simpan Data ke Berkas": menjelaskan hasilnya (tabel yang bisa dibuka di Excel/Google Sheets, bukan istilah teknis),
 * lalu tombol Simpan. Setelah tersimpan: nama berkas + lokasi folder + tombol Bagikan (lembar berbagi Android).
 */
@Composable
private fun ExportCard(state: HistoryUiState, exportState: ExportState, onExport: () -> Unit, onReset: () -> Unit) {
    val context = LocalContext.current
    var shareNotice by remember { mutableStateOf<String?>(null) }
    val buttonShape = historyButtonShape()

    VcCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VcIconBadge(icon = Icons.Filled.FileDownload, tint = MaterialTheme.colorScheme.primary)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = HistoryExportCopy.TITLE,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = HistoryExportCopy.description(state.logs.size, state.spanLabel),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            when (exportState) {
                ExportState.Idle -> Button(
                    onClick = onExport,
                    modifier = Modifier.fillMaxWidth(),
                    shape = buttonShape
                ) { Text(HistoryExportCopy.ACTION_SAVE) }

                ExportState.Saving -> Button(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.fillMaxWidth(),
                    shape = buttonShape
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(HistoryExportCopy.ACTION_SAVING)
                }

                is ExportState.Saved -> {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = HistoryExportCopy.SAVED_HEADLINE,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = vcTextTint(vcStatusColor("Baik"))
                        )
                        Text(
                            text = HistoryExportCopy.savedDetail(exportState.fileName, exportState.rowCount),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = HistoryExportCopy.savedLocation(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val notice = shareNotice
                        if (notice != null) {
                            Text(
                                text = notice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val uri = exportState.uri
                        if (uri != null) {
                            Button(
                                onClick = {
                                    shareNotice = if (shareCsv(context, uri, exportState.fileName)) {
                                        null
                                    } else {
                                        HistoryExportCopy.NO_SHARE_APP
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = buttonShape
                            ) { Text(HistoryExportCopy.ACTION_SHARE) }
                        }
                        TextButton(
                            onClick = {
                                shareNotice = null
                                onExport()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(HistoryExportCopy.ACTION_AGAIN) }
                    }
                }

                is ExportState.Failed -> {
                    Text(
                        text = HistoryExportCopy.failure(exportState.reason),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Button(
                        onClick = onExport,
                        modifier = Modifier.fillMaxWidth(),
                        shape = buttonShape
                    ) { Text(HistoryExportCopy.ACTION_RETRY) }
                    TextButton(
                        onClick = onReset,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Tutup") }
                }
            }
        }
    }
}

/** Membuka lembar berbagi Android untuk berkas CSV; false bila tak ada aplikasi penerima. Pola sama dengan DebugReportCard. */
private fun shareCsv(context: Context, uri: Uri, fileName: String): Boolean {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "Data baterai VoltCare $fileName")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try {
        context.startActivity(Intent.createChooser(send, "Bagikan data baterai").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}

package com.voltcare.app.ui.screens.history

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voltcare.app.ui.components.VcCard
import com.voltcare.app.ui.components.VcDivider
import com.voltcare.app.ui.components.VcIconBadge
import com.voltcare.app.ui.components.VcInsightCard
import com.voltcare.app.ui.components.VcScreenHeader
import com.voltcare.app.ui.components.VcStatusChip
import com.voltcare.app.ui.components.vcStatusColor
import com.voltcare.app.ui.components.vcTextTint
import com.voltcare.app.ui.theme.KleinShapeKind
import com.voltcare.app.ui.theme.KleinShapes
import com.voltcare.app.ui.theme.LocalReliefFamily
import com.voltcare.app.ui.theme.PhosphorShapes
import com.voltcare.app.ui.theme.vcIsKlein
import com.voltcare.app.ui.theme.vcIsPhosphor

/**
 * Tab Riwayat (Batch 1.0.89, refactor "padat + bisa ditindaklanjuti"; sebelumnya Batch 83 / 1.0.23):
 * - Atas: judul + pilihan periode (24 Jam / 7 Hari / 30 Hari) yang langsung mengganti seluruh isi tab.
 * - SATU kartu ringkasan: cincin kesehatan + suhu + siklus charge + jumlah catatan (sebelumnya 3 kartu terpisah).
 * - SATU kartu kesimpulan berisi dua baris (sebelumnya 2 kartu besar).
 * - SATU kartu tren dengan sakelar Kesehatan/Suhu + arah tren + min/rata-rata/maks (sebelumnya 2 grafik bertumpuk).
 * - Kartu "Simpan Data ke Berkas": penjelasan awam (bisa dibuka di Excel/Google Sheets), lalu tombol Bagikan setelah tersimpan.
 * Logika murni (format angka, rentang sumbu, tren, teks) ada di HistoryPresentation.kt dan diuji di JVM.
 */
@Composable
fun HistoryScreen(viewModel: HistoryViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val period by viewModel.period.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val hasLogs = !state.isLoading && state.logs.isNotEmpty()

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VcScreenHeader(
                title = "Riwayat Baterai",
                subtitle = if (hasLogs) "Menampilkan data dari ${state.spanLabel}" else null
            )
            HistorySegmented(
                labels = HistoryPeriod.entries.map { it.chipLabel },
                selectedIndex = period.ordinal,
                onSelect = { index -> viewModel.selectPeriod(HistoryPeriod.entries[index]) }
            )

            when {
                state.isLoading -> VcInsightCard(
                    icon = Icons.Filled.Info,
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = "Memuat...",
                    body = "Mengambil riwayat baterai."
                )
                state.logs.isEmpty() -> VcInsightCard(
                    icon = Icons.Filled.Info,
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    title = "Belum ada data",
                    body = "Tidak ada catatan dalam ${period.phrase}. Riwayat terisi otomatis begitu monitoring berjalan; " +
                        "coba pilih periode yang lebih panjang."
                )
                else -> HistoryContent(
                    state = state,
                    exportState = exportState,
                    onExport = { viewModel.exportCsv() },
                    onExportReset = { viewModel.resetExport() }
                )
            }
        }
    }
}

@Composable
private fun HistoryContent(
    state: HistoryUiState,
    exportState: ExportState,
    onExport: () -> Unit,
    onExportReset: () -> Unit
) {
    val healthColor = vcStatusColor(state.healthStatusLabel)
    val tempColor = vcStatusColor(state.tempStatusLabel)
    SummaryCard(state = state, healthColor = healthColor, tempColor = tempColor)
    InsightsCard(state = state, healthColor = healthColor, tempColor = tempColor)
    TrendCard(state = state, healthColor = healthColor, tempColor = tempColor)
    ExportCard(state = state, exportState = exportState, onExport = onExport, onReset = onExportReset)
}

@Composable
private fun historyChipShape(): Shape = when {
    vcIsKlein() -> KleinShapes.of(KleinShapeKind.PLATE, LocalReliefFamily.current.silhouette)
    vcIsPhosphor() -> PhosphorShapes.Control
    else -> RoundedCornerShape(50)
}

@Composable
private fun historyButtonShape(): Shape = when {
    vcIsKlein() -> KleinShapes.of(KleinShapeKind.PLATE, LocalReliefFamily.current.silhouette)
    vcIsPhosphor() -> PhosphorShapes.Control
    else -> ButtonDefaults.shape
}

/**
 * Pilihan satu-dari-banyak (pil sejajar, lebar sama). Seluruh pil bisa disentuh (tinggi >= 44 dp), TalkBack membaca
 * "tab terpilih/tidak" lewat `selectable(role = Role.Tab)`.
 */
@Composable
private fun HistorySegmented(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = historyChipShape()
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(shape)
                    .background(if (selected) scheme.primary else scheme.onSurface.copy(alpha = 0.08f))
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) })
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/** Satu kartu ringkasan: cincin kesehatan di kiri, suhu di kanan, lalu dua angka pendukung di baris bawah. */
@Composable
private fun SummaryCard(state: HistoryUiState, healthColor: Color, tempColor: Color) {
    VcCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HealthRing(percent = state.avgHealthPercent, color = healthColor, modifier = Modifier.size(96.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricHeader(label = "Kesehatan baterai", chipText = state.healthStatusLabel, chipColor = healthColor)
                    Text(
                        text = HistoryFormat.healthRange(state.minHealthPercent, state.maxHealthPercent),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    VcDivider()
                    MetricHeader(label = "Suhu rata-rata", chipText = state.tempStatusLabel, chipColor = tempColor)
                    Text(
                        text = HistoryFormat.celsius(state.avgTemperatureC),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = HistoryFormat.temperatureRange(state.minTemperatureC, state.maxTemperatureC),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            VcDivider()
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
        }
    }
}

@Composable
private fun MetricHeader(label: String, chipText: String, chipColor: Color) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        VcStatusChip(text = chipText, color = chipColor)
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

/** Cincin kesehatan: lintasan redup + busur berwarna status (dua `drawArc` datar, tanpa blur/shader). */
@Composable
private fun HealthRing(percent: Int, color: Color, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * (percent.coerceIn(0, 100) / 100f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = "sehat",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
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

/** Satu kartu tren: sakelar Kesehatan/Suhu, nilai terbaru, arah tren, grafik, lalu terendah/rata-rata/tertinggi. */
@Composable
private fun TrendCard(state: HistoryUiState, healthColor: Color, tempColor: Color) {
    var metric by rememberSaveable { mutableIntStateOf(0) }
    val isHealth = metric == 0
    val values = state.dailyStats.map { if (isHealth) it.avgHealthPercent else it.avgTemperatureC }
    val range = if (isHealth) HistoryChart.healthRange(values) else HistoryChart.temperatureRange(values)
    val color = if (isHealth) healthColor else tempColor
    val trend = if (isHealth) HistoryChart.healthTrend(values) else HistoryChart.temperatureTrend(values)
    val axisFormat: (Float) -> String = { v ->
        if (isHealth) HistoryFormat.percentRounded(v) else HistoryFormat.celsiusRounded(v)
    }
    val stats = if (isHealth) {
        listOf(
            "Terendah" to "${state.minHealthPercent}%",
            "Rata-rata" to "${state.avgHealthPercent}%",
            "Tertinggi" to "${state.maxHealthPercent}%"
        )
    } else {
        listOf(
            "Terendah" to HistoryFormat.celsius(state.minTemperatureC),
            "Rata-rata" to HistoryFormat.celsius(state.avgTemperatureC),
            "Tertinggi" to HistoryFormat.celsius(state.maxTemperatureC)
        )
    }

    VcCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isHealth) "Tren Kesehatan" else "Tren Suhu",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (values.isNotEmpty()) {
                    Text(
                        text = axisFormat(values.last()),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = vcTextTint(color),
                        maxLines = 1
                    )
                }
            }
            HistorySegmented(
                labels = listOf("Kesehatan", "Suhu"),
                selectedIndex = metric,
                onSelect = { metric = it }
            )
            if (trend != null) {
                val toneColor = when (trend.tone) {
                    TrendTone.GOOD -> vcTextTint(vcStatusColor("Baik"))
                    TrendTone.WARN -> vcTextTint(vcStatusColor("Hangat"))
                    TrendTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    text = trend.text,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = toneColor
                )
            }
            HistoryLineChart(
                dailyStats = state.dailyStats,
                values = values,
                minValue = range.lo,
                maxValue = range.hi,
                color = color,
                valueFormat = axisFormat
            )
            VcDivider()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                stats.forEach { (label, value) ->
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = value,
                            style = MaterialTheme.typography.titleSmall,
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

/**
 * Grafik garis dgn konteks (Batch 83): 3 label sumbu-Y (maks/tengah/min) + gridline halus + 2 label sumbu-X (titik waktu
 * awal & akhir). Batch 1.0.23: area gradien tipis di bawah garis + titik di data terbaru. Kalau titik data < 2 (mis. app
 * baru dipasang beberapa menit), tampilkan pesan alih-alih kanvas kosong yang membingungkan. Batch 1.0.89: isi kanvas tak
 * berubah; hanya dipakai satu kali dengan metrik yang dipilih sakelar.
 */
@Composable
private fun HistoryLineChart(
    dailyStats: List<DailyStat>,
    values: List<Float>,
    minValue: Float,
    maxValue: Float,
    color: Color,
    valueFormat: (Float) -> String
) {
    val fillBrush = remember(color) {
        Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), Color.Transparent))
    }
    val yAxisWidth = 42.dp
    val spacerWidth = 8.dp
    val range = (maxValue - minValue).coerceAtLeast(0.01f)

    if (values.size < 2) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Belum cukup data untuk grafik (minimal 2 titik waktu).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .width(yAxisWidth)
                        .height(120.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(valueFormat(maxValue), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    Text(valueFormat(minValue + range / 2f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    Text(valueFormat(minValue), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                Spacer(modifier = Modifier.width(spacerWidth))
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(120.dp)
                ) {
                    val gridColor = Color.Gray.copy(alpha = 0.25f)
                    listOf(0f, 0.5f, 1f).forEach { fraction ->
                        val y = size.height * (1f - fraction)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.5f
                        )
                    }

                    val stepX = size.width / (values.size - 1)
                    val line = Path()
                    val area = Path()
                    var lastX = 0f
                    var lastY = 0f
                    values.forEachIndexed { index, v ->
                        val x = index * stepX
                        val normalized = ((v - minValue) / range).coerceIn(0f, 1f)
                        val y = size.height - (normalized * size.height)
                        if (index == 0) {
                            line.moveTo(x, y)
                            area.moveTo(x, size.height)
                            area.lineTo(x, y)
                        } else {
                            line.lineTo(x, y)
                            area.lineTo(x, y)
                        }
                        lastX = x
                        lastY = y
                    }
                    area.lineTo(lastX, size.height)
                    area.close()
                    drawPath(path = area, brush = fillBrush)
                    drawPath(
                        path = line,
                        color = color,
                        style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawCircle(color = color, radius = 5.dp.toPx(), center = Offset(lastX, lastY))
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = yAxisWidth + spacerWidth),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(dailyStats.first().dateLabel, style = MaterialTheme.typography.labelSmall)
                Text(dailyStats.last().dateLabel, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

package com.voltcare.app.ui.screens.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voltcare.app.ui.components.VcCard
import com.voltcare.app.ui.components.VcInsightCard
import com.voltcare.app.ui.components.VcScreenHeader
import com.voltcare.app.ui.components.VcSectionLabel
import com.voltcare.app.ui.components.VcStatTile
import com.voltcare.app.ui.components.VcValueRowCard
import com.voltcare.app.ui.components.vcStatusColor
import com.voltcare.app.ui.components.vcTextTint
import kotlinx.coroutines.launch

/**
 * Tab Riwayat (Batch 83 rombak isi; Batch 1.0.23 refactor kartu):
 * - Ringkasan: 2 ubin sejajar bertinggi seragam (Kesehatan, Suhu; status berupa pil berwarna DI BAWAH angka, bukan
 *   di sampingnya, sehingga teks tidak lagi terpenggal per-huruf di layar sempit/font besar) + 1 kartu baris (Siklus).
 * - Insight berupa kartu bernama (ikon + judul + isi), bukan paragraf polos.
 * - Grafik dibungkus kartu dengan nilai terbaru di judul, gridline + label sumbu Y/X, dan area gradien tipis di bawah
 *   garis (satu `Brush.verticalGradient`, tanpa blur/shader). Rentang sumbu dinamis mengikuti data riil.
 * CsvExporter/DB/ViewModel TIDAK diubah, murni tampilan.
 */
@Composable
fun HistoryScreen(viewModel: HistoryViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val exportMessage by viewModel.exportMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(exportMessage) {
        exportMessage?.let {
            scope.launch { snackbarHostState.showSnackbar(it) }
            viewModel.consumeExportMessage()
        }
    }

    val hasLogs = !state.isLoading && state.logs.isNotEmpty()

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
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
                    body = "Riwayat terisi otomatis begitu monitoring berjalan."
                )
                else -> HistoryContent(state = state, onExport = { viewModel.exportCsv() })
            }
        }
    }
}

@Composable
private fun HistoryContent(state: HistoryUiState, onExport: () -> Unit) {
    val healthColor = vcStatusColor(state.healthStatusLabel)
    val tempColor = vcStatusColor(state.tempStatusLabel)
    val avgTemp = "%.1f".format(state.avgTemperatureC)

    VcSectionLabel("Ringkasan")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        VcStatTile(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            label = "Kesehatan Baterai",
            value = "${state.avgHealthPercent}",
            unit = "%",
            icon = Icons.Filled.Favorite,
            accent = healthColor,
            chipText = state.healthStatusLabel,
            sub = "min ${state.minHealthPercent}% - maks ${state.maxHealthPercent}%"
        )
        VcStatTile(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            label = "Suhu Rata-rata",
            value = avgTemp,
            unit = "°C",
            icon = Icons.Filled.Thermostat,
            accent = tempColor,
            chipText = state.tempStatusLabel,
            sub = "puncak ${"%.1f".format(state.maxTemperatureC)}°C"
        )
    }
    VcValueRowCard(
        title = "Siklus Charge",
        subtitle = state.spanLabel.replaceFirstChar { it.uppercase() },
        value = "${state.cyclesInPeriod}×",
        icon = Icons.Filled.Autorenew,
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )

    VcInsightCard(
        icon = Icons.Filled.Favorite,
        accent = healthColor,
        title = "Kesehatan baterai ${state.healthStatusLabel.lowercase()} (${state.avgHealthPercent}%)",
        body = state.healthInsightText
    )
    VcInsightCard(
        icon = Icons.Filled.Thermostat,
        accent = tempColor,
        title = "Suhu ${state.tempStatusLabel.lowercase()} (rata-rata $avgTemp°C)",
        body = state.tempInsightText
    )

    VcSectionLabel("Tren")
    val healthMin = ((state.dailyStats.minOfOrNull { it.avgHealthPercent } ?: 0f) - 3f).coerceAtLeast(0f)
    val healthMax = ((state.dailyStats.maxOfOrNull { it.avgHealthPercent } ?: 100f) + 3f).coerceAtMost(100f)
    HistoryChartCard(
        title = "Tren Kesehatan Baterai",
        dailyStats = state.dailyStats,
        valueSelector = { it.avgHealthPercent },
        minValue = healthMin,
        maxValue = healthMax,
        color = healthColor,
        valueFormat = { "${it.toInt()}%" }
    )

    val tempMin = ((state.dailyStats.minOfOrNull { it.avgTemperatureC } ?: 0f) - 2f).coerceAtLeast(0f)
    val tempMax = (state.dailyStats.maxOfOrNull { it.avgTemperatureC } ?: 40f) + 2f
    HistoryChartCard(
        title = "Tren Suhu",
        dailyStats = state.dailyStats,
        valueSelector = { it.avgTemperatureC },
        minValue = tempMin,
        maxValue = tempMax,
        color = tempColor,
        valueFormat = { "%.0f°C".format(it) }
    )

    Button(
        onClick = onExport,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = Icons.Filled.FileDownload,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Export CSV (${state.logs.size} baris)")
    }
}

/** Kartu grafik: judul + nilai terbaru (warna status) di atas, grafik garis di bawah. */
@Composable
private fun HistoryChartCard(
    title: String,
    dailyStats: List<DailyStat>,
    valueSelector: (DailyStat) -> Float,
    minValue: Float,
    maxValue: Float,
    color: Color,
    valueFormat: (Float) -> String
) {
    val values = dailyStats.map(valueSelector)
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
                    text = title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (values.isNotEmpty()) {
                    Text(
                        text = valueFormat(values.last()),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = vcTextTint(color),
                        maxLines = 1
                    )
                }
            }
            HistoryLineChart(
                dailyStats = dailyStats,
                values = values,
                minValue = minValue,
                maxValue = maxValue,
                color = color,
                valueFormat = valueFormat
            )
        }
    }
}

/**
 * Grafik garis dgn konteks (Batch 83): 3 label sumbu-Y (maks/tengah/min) + gridline halus + 2 label sumbu-X (titik waktu
 * awal & akhir). Batch 1.0.23: area gradien tipis di bawah garis + titik di data terbaru. Kalau titik data < 2 (mis. app
 * baru dipasang beberapa menit), tampilkan pesan alih-alih kanvas kosong yang membingungkan.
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

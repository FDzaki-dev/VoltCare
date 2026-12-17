package com.voltcare.app.ui.screens.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isEm
import androidx.compose.ui.unit.isSp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voltcare.app.ui.components.VcCard
import com.voltcare.app.ui.components.VcDivider
import com.voltcare.app.ui.components.VcIconBadge
import com.voltcare.app.ui.components.VcInsightCard
import com.voltcare.app.ui.components.VcScreenHeader
import com.voltcare.app.ui.components.LocalSheetPanes
import com.voltcare.app.ui.components.VcStatusChip
import com.voltcare.app.ui.components.vcStatusColor
import com.voltcare.app.ui.components.vcTextTint
import com.voltcare.app.ui.theme.KleinShapeKind
import com.voltcare.app.ui.theme.KleinShapes
import com.voltcare.app.ui.theme.LocalReliefFamily
import com.voltcare.app.ui.theme.PhosphorShapes
import com.voltcare.app.ui.theme.vcIsKlein
import com.voltcare.app.ui.theme.vcIsPhosphor
import kotlin.math.floor

/**
 * Tab Riwayat (Batch 1.0.89, refactor "padat + bisa ditindaklanjuti"; Batch 1.0.102 FASE 2/4 refactor TANPA SCROLL): satu layar tetap.
 * - Atas: judul + pilihan periode (24 Jam / 7 Hari / 30 Hari) yang langsung mengganti seluruh isi tab.
 * - SATU kartu ringkasan: cincin kesehatan + status kesehatan + suhu rata-rata.
 * - SATU kartu tren dengan sakelar Kesehatan/Suhu + arah tren + (layar lega) min/rata-rata/maks; tinggi grafik = sisa tinggi layar.
 * - Satu baris pintu yang membuka [HistorySheet] (lembar bawah MILIK tab ini): kesimpulan, angka pendukung, Simpan Data ke Berkas.
 * Ukuran grafik + mode ringkas dihitung dari tinggi tersedia ([historyLayoutFor]); tanpa `verticalScroll`.
 * Logika murni (format angka, rentang sumbu, tren, teks) ada di HistoryPresentation.kt dan diuji di JVM.
 */
@Composable
fun HistoryScreen(viewModel: HistoryViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val period by viewModel.period.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val hasLogs = !state.isLoading && state.logs.isNotEmpty()
    var sheetOpen by rememberSaveable { mutableStateOf(false) }

    Scaffold { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val layout = historyLayoutFor(maxHeight.value, LocalDensity.current.fontScale)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .padding(horizontal = 16.dp, vertical = HIST_PAD_V_DP.dp),
                verticalArrangement = Arrangement.spacedBy(layout.gapDp.dp)
            ) {
                VcScreenHeader(
                    title = "Riwayat Baterai",
                    subtitle = if (hasLogs && !layout.compact) "Menampilkan data dari ${state.spanLabel}" else null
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
                        title = "Memuat",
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
                        layout = layout,
                        onOpenSheet = { sheetOpen = true }
                    )
                }
            }
        }
    }

    if (sheetOpen && hasLogs) {
        HistorySheet(
            state = state,
            exportState = exportState,
            onExport = { viewModel.exportCsv() },
            onExportReset = { viewModel.resetExport() },
            onDismiss = { sheetOpen = false }
        )
    }
}

/** Padding vertikal atas/bawah layar Riwayat (dp). */
private const val HIST_PAD_V_DP = 12

/**
 * Anggaran tinggi (dp) layar tanpa scroll = jumlah tinggi SEMUA blok selain grafik (header, pilihan periode, kartu ringkasan, bagian
 * tetap kartu tren, baris pintu lembar, jarak antar blok, padding). Mode lega bila grafik >= [CHART_ROOMY_MIN_DP]; di bawah itu mode
 * ringkas (tanpa subjudul, cincin 72 dp tanpa rentang, tanpa baris min/rata-rata/maks). Angka = perkiraan desk-check, BUKAN hasil ukur
 * di perangkat; layar lebih pendek dari anggaran ringkas dipotong (`clipToBounds`), tidak menggulir.
 */
private const val HIST_FIXED_ROOMY_DP = 644
private const val HIST_FIXED_COMPACT_DP = 470
private const val CHART_ROOMY_MIN_DP = 90
private const val CHART_ROOMY_MAX_DP = 220
private const val CHART_COMPACT_MIN_DP = 64
private const val CHART_COMPACT_MAX_DP = 140

/**
 * Murni (tanpa Compose): pembagi halaman daftar di lembar, dipakai bersama Izin dan Pengaturan. [plan] memutuskan berapa baris per
 * halaman dari tinggi tersedia ([availableDp]), bagian tetap di atas daftar ([fixedDp]), tinggi terburuk satu baris ([rowDp]) dan tinggi
 * pager ([pagerDp]). Muat semua = satu halaman tanpa pager; selain itu halaman diseimbangkan (mis. 8 baris -> 4 + 4, bukan 5 + 3).
 */
internal object SheetPaging {
    internal class Plan(val pageSize: Int, val pages: Int)

    fun plan(total: Int, availableDp: Float, fixedDp: Float, rowDp: Float, pagerDp: Float): Plan {
        if (total <= 0 || rowDp <= 0f) return Plan(pageSize = 1, pages = 1)
        if (fixedDp + total * rowDp <= availableDp) return Plan(pageSize = total, pages = 1)
        val fit = floor((availableDp - fixedDp - pagerDp) / rowDp).toInt().coerceIn(1, total)
        val pages = (total + fit - 1) / fit
        return Plan(pageSize = (total + pages - 1) / pages, pages = pages)
    }
}

/** Tinggi satu garis teks [style] dalam dp menurut [density] perangkat (dpi + fontScale), supaya anggaran tinggi mengikuti ukuran teks nyata. */
internal fun lineHeightDp(density: Density, style: TextStyle): Float {
    val fontSp = if (style.fontSize.isSp) style.fontSize.value else DEFAULT_FONT_SP
    val lineSp = when {
        style.lineHeight.isSp -> style.lineHeight.value
        style.lineHeight.isEm -> fontSp * style.lineHeight.value
        else -> fontSp * DEFAULT_LINE_FACTOR
    }
    return with(density) { lineSp.sp.toDp().value }
}

private const val DEFAULT_FONT_SP = 14f
private const val DEFAULT_LINE_FACTOR = 1.3f

/** Tinggi baris pintu lembar: judul boleh 2 baris (tanpa elipsis) + keterangan 1 baris pada fontScale 1,15 = 10+10+46+18 (sama dengan Dashboard). */
private const val ENTRY_ROW_DP = 84

/** Ukuran yang menentukan Riwayat muat satu layar: mode ringkas + tinggi grafik (dp). */
internal class HistoryLayout(val compact: Boolean, val chartDp: Int) {
    val gapDp: Int get() = if (compact) 8 else 12
}

/** Murni (tanpa Compose): [heightDp] = tinggi area tab dari `BoxWithConstraints` -> mode + tinggi grafik. */
internal fun historyLayoutFor(heightDp: Float, fontScale: Float = HIST_BUDGET_FONT_SCALE): HistoryLayout {
    val budget = textBudgetFactor(fontScale)
    val roomyChart = (heightDp - HIST_FIXED_ROOMY_DP * budget).toInt()
    if (roomyChart >= CHART_ROOMY_MIN_DP) {
        return HistoryLayout(compact = false, chartDp = roomyChart.coerceAtMost(CHART_ROOMY_MAX_DP))
    }
    val compactChart = (heightDp - HIST_FIXED_COMPACT_DP * budget).toInt()
    return HistoryLayout(compact = true, chartDp = compactChart.coerceIn(CHART_COMPACT_MIN_DP, CHART_COMPACT_MAX_DP))
}

/**
 * Batch 1.0.144 (laporan user: kartu "Kesimpulan & Simpan" terpotong; harus mengikuti DPI): anggaran tetap di atas dihitung pada
 * fontScale [HIST_BUDGET_FONT_SCALE]. Bagian teksnya ([HIST_TEXT_SHARE]) diskalakan menurut fontScale perangkat; sisanya (padding, jarak)
 * dp murni. Dipakai hanya untuk memilih mode lega/ringkas; tinggi grafik sendiri kini MENGISI sisa ruang (lihat [TrendCard]), jadi
 * meleset sedikit tidak lagi memotong kartu pintu lembar.
 */
internal fun textBudgetFactor(fontScale: Float): Float {
    val ratio = (fontScale / HIST_BUDGET_FONT_SCALE).coerceIn(HIST_SCALE_MIN, HIST_SCALE_MAX)
    return (1f - HIST_TEXT_SHARE) + HIST_TEXT_SHARE * ratio
}

private const val HIST_BUDGET_FONT_SCALE = 1.15f
private const val HIST_TEXT_SHARE = 0.55f
private const val HIST_SCALE_MIN = 0.8f
private const val HIST_SCALE_MAX = 1.8f
/** Grafik minimum (dp) yang masih ditampilkan; di bawahnya grafik disembunyikan (kartu pintu lembar tetap utuh). */
private const val CHART_FLEX_MIN_DP = 24
private const val CHART_FLEX_MAX_DP = 360
/** Jarak antara grafik dan baris label sumbu-X (dp), sama dengan `spacedBy` kolom grafik. */
private const val X_LABELS_GAP_DP = 4f

@Composable
private fun ColumnScope.HistoryContent(
    state: HistoryUiState,
    layout: HistoryLayout,
    onOpenSheet: () -> Unit
) {
    val healthColor = vcStatusColor(state.healthStatusLabel)
    val tempColor = vcStatusColor(state.tempStatusLabel)
    SummaryCard(state = state, healthColor = healthColor, tempColor = tempColor, compact = layout.compact)
    // Kartu tren MENYERAP sisa tinggi (weight): kartu pintu lembar di bawahnya berukuran tetap, jadi tidak pernah terpotong di dpi/fontScale mana pun.
    TrendCard(state = state, healthColor = healthColor, tempColor = tempColor, layout = layout, modifier = Modifier.weight(1f))
    SheetEntryCard(onClick = onOpenSheet)
}

/** Baris pintu lembar: ikon + judul + keterangan + panah naik; seluruh kartu bisa disentuh. */
@Composable
private fun SheetEntryCard(onClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    VcCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ENTRY_ROW_DP.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VcIconBadge(icon = Icons.Filled.FileDownload, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Kesimpulan & Simpan",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Angka & simpan data",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
            }
            Icon(
                imageVector = Icons.Filled.KeyboardArrowUp,
                contentDescription = "Buka kesimpulan dan simpan data",
                tint = muted
            )
        }
    }
}

@Composable
internal fun historyChipShape(): Shape = when {
    vcIsKlein() -> KleinShapes.of(KleinShapeKind.PLATE, LocalReliefFamily.current.silhouette)
    vcIsPhosphor() -> PhosphorShapes.Control
    else -> RoundedCornerShape(50)
}

/**
 * Pilihan satu-dari-banyak (pil sejajar, lebar sama). Seluruh pil bisa disentuh (tinggi >= [minHeight]), TalkBack membaca
 * "tab terpilih/tidak" lewat `selectable(role = Role.Tab)`. Dipakai juga oleh [HistorySheet]. Di dalam lembar, panel juga bisa
 * dipindah dengan geser horizontal (Batch 1.0.138, [LocalSheetPanes]).
 */
@Composable
internal fun HistorySegmented(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 44.dp
) {
    val shape = historyChipShape()
    // Batch 1.0.138: di dalam lembar, daftarkan panel ke lembar supaya geser horizontal memindah panel (tanpa lembar = tak berefek).
    val panes = LocalSheetPanes.current
    if (panes != null) {
        val owner = remember { Any() }
        SideEffect { panes.register(owner, labels.size, selectedIndex, onSelect) }
        DisposableEffect(panes, owner) { onDispose { panes.release(owner) } }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        labels.forEachIndexed { index, label ->
            HistorySegment(
                label = label,
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                shape = shape,
                minHeight = minHeight,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Satu pil di [HistorySegmented]. TANPA riak M3 (`indication = null`): ditekan = warna pil bergeser SEKETIKA (tanpa animasi),
 * selaras tombol Phosphor. Semua pil satu baris sama tinggi (`fillMaxHeight` di bawah `IntrinsicSize.Min`), label tak dipotong.
 */
@Composable
private fun HistorySegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    shape: Shape,
    minHeight: Dp,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val fill = when {
        selected -> scheme.primary.copy(alpha = if (pressed) SEGMENT_SELECTED_PRESSED_ALPHA else 1f)
        else -> scheme.onSurface.copy(alpha = if (pressed) SEGMENT_PRESSED_ALPHA else SEGMENT_IDLE_ALPHA)
    }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = minHeight)
            .clip(shape)
            .background(fill)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant
        )
    }
}

private const val SEGMENT_IDLE_ALPHA = 0.08f
private const val SEGMENT_PRESSED_ALPHA = 0.18f
private const val SEGMENT_SELECTED_PRESSED_ALPHA = 0.85f

/**
 * Satu kartu ringkasan: cincin kesehatan di kiri; kanan = kesehatan (chip + rentang) dan suhu rata-rata (chip + nilai + rentang).
 * [compact]: cincin 72 dp, tanpa rentang, suhu rata-rata di label (siklus charge + jumlah catatan + rentang ada di [HistorySheet]).
 */
@Composable
private fun SummaryCard(state: HistoryUiState, healthColor: Color, tempColor: Color, compact: Boolean) {
    VcCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (compact) 10.dp else 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HealthRing(
                percent = state.avgHealthPercent,
                color = healthColor,
                compact = compact,
                modifier = Modifier.size(if (compact) 72.dp else 96.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
            ) {
                MetricHeader(label = "Kesehatan baterai", chipText = state.healthStatusLabel, chipColor = healthColor)
                if (!compact) {
                    Text(
                        text = HistoryFormat.healthRange(state.minHealthPercent, state.maxHealthPercent),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                VcDivider()
                MetricHeader(
                    label = if (compact) "Suhu ${HistoryFormat.celsius(state.avgTemperatureC)}" else "Suhu rata-rata",
                    chipText = state.tempStatusLabel,
                    chipColor = tempColor
                )
                if (!compact) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = HistoryFormat.celsius(state.avgTemperatureC),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = HistoryFormat.temperatureRange(state.minTemperatureC, state.maxTemperatureC),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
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

/** Cincin kesehatan: lintasan redup + busur berwarna status (dua `drawArc` datar, tanpa blur/shader). */
@Composable
private fun HealthRing(percent: Int, color: Color, compact: Boolean, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = (if (compact) 8 else 10).dp.toPx()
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
                style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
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

/** Satu kartu tren: sakelar Kesehatan/Suhu, nilai terbaru, arah tren, grafik, lalu (layar lega saja) terendah/rata-rata/tertinggi. */
@Composable
private fun TrendCard(state: HistoryUiState, healthColor: Color, tempColor: Color, layout: HistoryLayout, modifier: Modifier = Modifier) {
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

    val xLabelsDp = lineHeightDp(LocalDensity.current, MaterialTheme.typography.labelSmall) + X_LABELS_GAP_DP

    VcCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (layout.compact) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (layout.compact) 8.dp else 12.dp)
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
                onSelect = { metric = it },
                minHeight = 36.dp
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
            // Grafik mengisi SISA tinggi kartu (dikurangi baris label sumbu-X); ruang terlalu sempit = grafik disembunyikan, bukan memotong kartu lain.
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val chartHeight = (maxHeight - xLabelsDp.dp).coerceAtMost(CHART_FLEX_MAX_DP.dp)
                if (chartHeight >= CHART_FLEX_MIN_DP.dp) {
                    HistoryLineChart(
                        dailyStats = state.dailyStats,
                        values = values,
                        minValue = range.lo,
                        maxValue = range.hi,
                        color = color,
                        valueFormat = axisFormat,
                        chartHeight = chartHeight
                    )
                }
            }
            if (!layout.compact) {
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
    valueFormat: (Float) -> String,
    chartHeight: Dp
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
                .height(chartHeight),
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
                        .height(chartHeight),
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
                        .height(chartHeight)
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

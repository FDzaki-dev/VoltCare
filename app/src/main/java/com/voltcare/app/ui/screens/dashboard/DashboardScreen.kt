package com.voltcare.app.ui.screens.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voltcare.app.ui.components.VcActionRow
import com.voltcare.app.ui.components.VcCard
import com.voltcare.app.ui.components.VcDivider
import com.voltcare.app.ui.components.VcInsightCard
import com.voltcare.app.ui.components.VcScreenHeader
import com.voltcare.app.ui.components.VcSectionLabel
import com.voltcare.app.ui.components.VcStatTile
import com.voltcare.app.ui.components.VcStatusChip
import com.voltcare.app.ui.components.VcToggleRow
import com.voltcare.app.ui.components.VcValueRowCard
import com.voltcare.app.ui.components.vcStatusColor
import com.voltcare.app.ui.screens.debug.DebugReportCard
import com.voltcare.app.ui.theme.VcAmber
import com.voltcare.app.ui.theme.VcGreen
import com.voltcare.app.ui.theme.LocalVcThemeController
import com.voltcare.app.ui.theme.VcRed
import com.voltcare.app.ui.theme.VcThemeId
import com.voltcare.app.ui.theme.vcIsCosmic
import com.voltcare.app.ui.theme.vcIsGlass
import com.voltcare.app.util.HapticHelper
import com.voltcare.app.util.RecentsHelper

/**
 * Dashboard (Batch 1.0.23, refactor kartu): hero level baterai (cincin + status charging + estimasi), kartu saran
 * kontekstual dengan tombol aksi (hanya bila ada yang perlu perhatian), grid metrik tinggi-seragam berwarna status,
 * lalu Aksi Cepat (Tes Baterai, Kalibrasi) dan Pengaturan. Tombol Tes Baterai pindah dari FAB tanpa label ke Aksi Cepat.
 *
 * TIDAK pakai Scaffold di sini -- screen ini sudah dibungkus Scaffold di NavGraph.kt (insets dikonsumsi SATU KALI di
 * titik itu). Column scroll (isi tetap, bukan list dinamis); tanpa FAB sehingga tidak ada konten tertutup.
 */
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel = viewModel(),
    startAction: @Composable () -> Unit = {},
    endAction: @Composable () -> Unit = {},
    onOpenStressTest: () -> Unit = {},
    onOpenDrain: () -> Unit = {},
    onOpenRules: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val calibrating by viewModel.calibrationInProgress.collectAsStateWithLifecycle()
    val advice = adviceFor(state, onOpenDrain, onOpenRules)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Batch 32: Shizuku & Update adalah bagian alur Row (bukan overlay), jadi tidak bisa menimpa kartu.
        VcScreenHeader(
            title = "Dashboard",
            trailing = {
                startAction()
                endAction()
            }
        )

        HeroCard(state)

        if (advice != null) {
            VcInsightCard(
                icon = advice.icon,
                accent = advice.accent,
                title = advice.title,
                body = advice.body,
                highlighted = true,
                actionLabel = advice.actionLabel,
                onAction = advice.onAction
            )
        }

        VcSectionLabel("Kondisi Baterai")
        MetricGrid(state)

        DashboardLowerSections(
            calibrating = calibrating,
            onStartCalibration = { viewModel.startCalibration() },
            onOpenStressTest = onOpenStressTest
        )
    }
}

/** Batch 1.0.35: jumlah tahap komposisi bertahap bagian bawah Dashboard (satu bagian per frame). */
private const val DASH_LOWER_STAGES = 4

/**
 * Batch 1.0.35: bagian di bawah "Kondisi Baterai" dikomposisi SATU BAGIAN PER FRAME setelah frame pertama (bukti snapshot
 * debug 11 Des 2026: 30-43 frame terlewat saat komposisi pertama pada cold start). Setelah selesai sekali, penanda
 * `rememberSaveable` membuat rotasi/kembali ke tab langsung menampilkan semuanya (tanpa kedip bertahap).
 * Dipisah menjadi composable sendiri agar perubahan tahap hanya me-recompose fungsi ini, bukan seluruh Dashboard.
 */
@Composable
private fun DashboardLowerSections(
    calibrating: Boolean,
    onStartCalibration: () -> Unit,
    onOpenStressTest: () -> Unit
) {
    val done = rememberSaveable { mutableStateOf(false) }
    var stage by remember { mutableIntStateOf(if (done.value) DASH_LOWER_STAGES else 0) }
    LaunchedEffect(Unit) {
        while (stage < DASH_LOWER_STAGES) {
            withFrameNanos { }
            stage++
        }
        done.value = true
    }

    if (stage >= 1) {
        VcSectionLabel("Aksi Cepat")
        QuickActionsCard(
            calibrating = calibrating,
            onStartCalibration = onStartCalibration,
            onOpenStressTest = onOpenStressTest
        )
    }
    if (stage >= 2) {
        VcSectionLabel("Tampilan")
        ThemePickerCard()
    }
    if (stage >= 3) {
        VcSectionLabel("Pengaturan")
        RecentsToggleCard()
    }
    if (stage >= 4) {
        VcSectionLabel("Diagnostik")
        DebugReportCard()
    }
}

/** Saran kontekstual: judul + isi + (opsional) tombol aksi. Ambang suhu sama dengan HistoryViewModel (35/40 derajat C). */
private class Advice(
    val icon: ImageVector,
    val accent: Color,
    val title: String,
    val body: String,
    val actionLabel: String?,
    val onAction: (() -> Unit)?
)

private fun adviceFor(
    state: DashboardUiState,
    onOpenDrain: () -> Unit,
    onOpenRules: () -> Unit
): Advice? = when {
    state.percent < 0 -> null
    state.temperatureC >= 40f -> Advice(
        icon = Icons.Filled.Warning,
        accent = VcRed,
        title = "Baterai terlalu panas (${state.temperatureC}°C)",
        body = "Lepas charger dan hentikan pemakaian berat sampai suhu turun. Cek app yang paling banyak memakai daya.",
        actionLabel = "Cek Penguras",
        onAction = onOpenDrain
    )
    state.temperatureC >= 35f -> Advice(
        icon = Icons.Filled.Thermostat,
        accent = VcAmber,
        title = "Baterai terasa hangat (${state.temperatureC}°C)",
        body = "Hindari game atau video lama selagi charging. Cek app yang paling banyak memakai daya.",
        actionLabel = "Cek Penguras",
        onAction = onOpenDrain
    )
    state.isCharging && state.percent >= 80 -> Advice(
        icon = Icons.Filled.BatteryChargingFull,
        accent = VcGreen,
        title = "Baterai sudah ${state.percent}%",
        body = "Cabut charger untuk menjaga umur baterai. Atur alarm otomatis agar tidak lupa.",
        actionLabel = "Atur Alarm Batas Charge",
        onAction = onOpenRules
    )
    state.healthPercent in 1..69 -> Advice(
        icon = Icons.Filled.Info,
        accent = VcAmber,
        title = "Kesehatan baterai menurun (${state.healthPercent}%)",
        body = "Kapasitas sudah berkurang sehingga waktu pakai terasa lebih pendek. Kalibrasi ulang memastikan angkanya akurat.",
        actionLabel = null,
        onAction = null
    )
    else -> null
}

private fun temperatureStatus(celsius: Float): String = when {
    celsius < 35f -> "Normal"
    celsius < 40f -> "Hangat"
    else -> "Panas"
}

private fun levelColor(percent: Int, charging: Boolean): Color = when {
    charging -> VcGreen
    percent in 0..15 -> VcRed
    percent in 16..30 -> VcAmber
    else -> VcGreen
}

private fun formatEstimate(minutes: Int): String {
    if (minutes < 0) return "Belum tersedia"
    val h = minutes / 60
    val m = minutes % 60
    return "${h}j ${m}m"
}

@Composable
private fun HeroCard(state: DashboardUiState) {
    val hasData = state.percent >= 0
    val ringColor = levelColor(state.percent, state.isCharging)
    val surface = MaterialTheme.colorScheme.surface
    val glass = vcIsGlass() || vcIsCosmic()
    val brush = remember(ringColor, surface, glass) {
        // Tema Glass/Cosmic: wash translusen (bukan kartu buram) agar ornamen latar tetap terlihat di balik hero.
        if (glass) {
            Brush.linearGradient(listOf(ringColor.copy(alpha = 0.20f), Color.Transparent))
        } else {
            Brush.linearGradient(listOf(ringColor.copy(alpha = 0.18f).compositeOver(surface), surface))
        }
    }

    VcCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(brush)
                .padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BatteryRing(percent = state.percent, color = ringColor)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when {
                    !hasData -> {
                        Text(
                            text = "Menunggu data baterai pertama...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> {
                        VcStatusChip(
                            text = if (state.isCharging) "Sedang mengisi" else "Tidak mengisi",
                            color = if (state.isCharging) VcGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (state.isCharging) state.chargerSpeedLabel else "Menggunakan baterai",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = state.estimateLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatEstimate(state.estimateMinutes),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/** Cincin level baterai (Canvas, tanpa animasi/shader): lingkaran jejak + busur level searah jarum jam dari atas. */
@Composable
private fun BatteryRing(percent: Int, color: Color) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    Box(
        modifier = Modifier.size(116.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (percent > 0) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * percent.coerceIn(0, 100) / 100f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Text(
            text = if (percent >= 0) "$percent%" else "--",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun MetricGrid(state: DashboardUiState) {
    val hasData = state.percent >= 0
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val healthColor = if (hasData) vcStatusColor(state.healthLabel) else neutral
    val tempLabel = temperatureStatus(state.temperatureC)
    val tempColor = if (hasData) vcStatusColor(tempLabel) else neutral

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                label = "Kesehatan",
                value = if (hasData) "${state.healthPercent}" else "--",
                unit = if (hasData) "%" else null,
                icon = Icons.Filled.Favorite,
                accent = healthColor,
                chipText = if (hasData) state.healthLabel else null
            )
            VcStatTile(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                label = "Suhu",
                value = if (hasData) "${state.temperatureC}" else "--",
                unit = if (hasData) "°C" else null,
                icon = Icons.Filled.Thermostat,
                accent = tempColor,
                chipText = if (hasData) tempLabel else null
            )
        }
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
                label = "Tegangan",
                value = if (hasData) "${state.voltage}" else "--",
                unit = if (hasData) "V" else null,
                icon = Icons.Filled.Bolt,
                accent = neutral
            )
            VcStatTile(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                label = "Arus",
                value = if (hasData) "${state.currentMa}" else "--",
                unit = if (hasData) "mA" else null,
                icon = Icons.Filled.Speed,
                accent = neutral,
                sub = if (hasData) state.chargerSpeedLabel else null
            )
        }
        VcValueRowCard(
            title = "Siklus Charge",
            subtitle = "Jumlah siklus charge terdeteksi",
            value = "${state.cycleCount}×",
            icon = Icons.Filled.Autorenew,
            tint = neutral
        )
    }
}

@Composable
private fun QuickActionsCard(
    calibrating: Boolean,
    onStartCalibration: () -> Unit,
    onOpenStressTest: () -> Unit
) {
    VcCard(modifier = Modifier.fillMaxWidth()) {
        VcActionRow(
            icon = Icons.Filled.Timer,
            title = "Tes Baterai",
            subtitle = "Ukur laju drop persen selama 10 menit (lepas charger)",
            onClick = onOpenStressTest
        )
        VcDivider()
        VcActionRow(
            icon = Icons.Filled.Autorenew,
            title = if (calibrating) "Kalibrasi berjalan" else "Kalibrasi Health",
            subtitle = if (calibrating) {
                "Jangan cabut charger; sesi dibatalkan bila charger dicabut."
            } else {
                "Charge 0-100% sebanyak 3 kali berturut-turut agar Health% akurat."
            },
            trailing = {
                Button(
                    onClick = onStartCalibration,
                    enabled = !calibrating,
                    contentPadding = PaddingValues(horizontal = 16.dp)
                ) {
                    Text(if (calibrating) "Berjalan" else "Mulai", maxLines = 1)
                }
            }
        )
    }
}

/**
 * Batch 1.0.20: saklar "Sembunyikan dari Recent Apps". Seluruh baris bisa disentuh (`toggleable`, role Switch, lihat
 * [VcToggleRow]); status dibaca dari [RecentsHelper] (SharedPreferences) tiap komposisi baru, jadi tahan rotasi dan
 * process recreation.
 */
@Composable
private fun RecentsToggleCard() {
    val context = LocalContext.current
    var excluded by remember { mutableStateOf(RecentsHelper.isExcluded(context)) }

    VcCard(modifier = Modifier.fillMaxWidth()) {
        VcToggleRow(
            title = "Sembunyikan dari Recent Apps",
            subtitle = if (excluded) {
                "Aktif: tidak tampil di aplikasi terbaru. Pemantauan baterai tetap berjalan."
            } else {
                "Mati: VoltCare tampil di daftar aplikasi terbaru."
            },
            checked = excluded,
            onCheckedChange = { checked ->
                excluded = checked
                HapticHelper.toggle(context, checked)
                RecentsHelper.setExcluded(context, checked)
            },
            icon = Icons.Filled.VisibilityOff
        )
    }
}

/**
 * Batch 1.0.29: pemilih tema tampilan (Klasik / Glass Burgundy). Memilih tema lain memberi getar konfirmasi nyata
 * ([HapticHelper], amplitudo penuh) lalu menyimpan + menerapkan tema seketika; memilih tema yang sama tak berefek.
 */
@Composable
private fun ThemePickerCard() {
    val context = LocalContext.current
    val controller = LocalVcThemeController.current
    VcCard(modifier = Modifier.fillMaxWidth()) {
        VcThemeId.entries.forEachIndexed { index, option ->
            if (index > 0) VcDivider()
            ThemeOptionRow(
                option = option,
                selected = option == controller.id,
                onPick = {
                    if (option != controller.id) {
                        HapticHelper.toggle(context, true)
                        controller.select(option)
                    }
                }
            )
        }
    }
}

@Composable
private fun ThemeOptionRow(option: VcThemeId, selected: Boolean, onPick: () -> Unit) {
    val outline = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onPick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            option.swatchArgb.forEach { argb ->
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(1.dp, outline, CircleShape)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = option.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = option.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        RadioButton(selected = selected, onClick = null)
    }
}

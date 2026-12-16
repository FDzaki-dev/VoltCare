package com.voltcare.app.ui.screens.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.voltcare.app.ui.theme.KleinPushButton
import com.voltcare.app.ui.theme.VcAmber
import com.voltcare.app.ui.theme.VcGreen
import com.voltcare.app.ui.theme.VcRed
import com.voltcare.app.ui.theme.vcIsCosmic
import com.voltcare.app.ui.theme.vcIsGlass
import com.voltcare.app.ui.theme.vcIsKlein
import com.voltcare.app.ui.theme.vcIsPhosphor
import com.voltcare.app.ui.theme.PhosphorButton
import com.voltcare.app.ui.theme.phosphorDisplay
import com.voltcare.app.ui.theme.phosphorScreen
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dashboard (Batch 1.0.80, redesain "premium"): satu layar yang bisa dibaca sekali pandang, bukan tumpukan kartu ke bawah.
 * Isi (urut): header (Shizuku, Update, gerigi Pengaturan) -> hero (cincin level besar bertik + status + estimasi, SATU kartu)
 * -> kartu saran kontekstual (hanya bila ada yang perlu perhatian) -> kartu Kondisi Baterai (Kesehatan/Suhu/Tegangan/Arus
 * + Siklus Charge dalam SATU kartu berpemisah tipis, bukan 5 kartu terpisah) -> dua ubin Aksi Cepat berdampingan
 * (Tes Baterai, Kalibrasi). Pemilih tema, saklar Recent Apps, dan Laporan Debug pindah ke `SettingsScreen` (rute non-tab).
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
    onOpenRules: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val calibrating by viewModel.calibrationInProgress.collectAsStateWithLifecycle()
    val advice = adviceFor(state, onOpenDrain, onOpenRules)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(DASH_GAP_DP.dp)
    ) {
        // Batch 32: Shizuku & Update adalah bagian alur Row (bukan overlay), jadi tidak bisa menimpa kartu.
        // Batch 1.0.80: tiga ikon dibungkus satu Row tanpa jarak (3 x 48 dp) supaya judul tetap lega di layar sempit.
        VcScreenHeader(
            title = "Dashboard",
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    startAction()
                    endAction()
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Pengaturan")
                    }
                }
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

        DashboardLowerSections(
            state = state,
            calibrating = calibrating,
            onStartCalibration = { viewModel.startCalibration() },
            onOpenStressTest = onOpenStressTest
        )
    }
}

/** Jarak vertikal antar blok utama Dashboard (dp): lega, supaya tiap blok terbaca sebagai satu unit. */
private const val DASH_GAP_DP = 14

/** Batch 1.0.35 (diubah 1.0.80): jumlah tahap komposisi bertahap bagian bawah Dashboard (satu bagian per frame). */
private const val DASH_LOWER_STAGES = 2

/**
 * Batch 1.0.35: bagian di bawah hero dikomposisi SATU BAGIAN PER FRAME setelah frame pertama (bukti snapshot debug
 * 11 Des 2026: 30-43 frame terlewat saat komposisi pertama pada cold start). Setelah selesai sekali, penanda
 * `rememberSaveable` membuat rotasi/kembali ke tab langsung menampilkan semuanya (tanpa kedip bertahap).
 * Batch 1.0.80: tahap 1 = kartu Kondisi Baterai, tahap 2 = ubin Aksi Cepat (bagian Tampilan/Pengaturan/Diagnostik sudah pindah
 * ke `SettingsScreen`, yang memakai pola yang sama).
 * Dipisah menjadi composable sendiri agar perubahan tahap hanya me-recompose fungsi ini, bukan seluruh Dashboard.
 */
@Composable
private fun DashboardLowerSections(
    state: DashboardUiState,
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
        VitalsCard(state)
    }
    if (stage >= 2) {
        QuickActionsRow(
            calibrating = calibrating,
            onStartCalibration = onStartCalibration,
            onOpenStressTest = onOpenStressTest
        )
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
    // Tema Glass/Cosmic/Klein: wash translusen (bukan kartu buram) agar ornamen latar/lempeng tetap terlihat di balik hero.
    val translucent = vcIsGlass() || vcIsCosmic() || vcIsKlein() || vcIsPhosphor()
    val brush = remember(ringColor, surface, translucent) {
        if (translucent) {
            Brush.linearGradient(listOf(ringColor.copy(alpha = 0.20f), Color.Transparent))
        } else {
            Brush.linearGradient(listOf(ringColor.copy(alpha = 0.18f).compositeOver(surface), surface))
        }
    }

    VcCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(brush)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BatteryRing(percent = state.percent, color = ringColor)
            if (hasData) {
                HeroSummary(state)
            } else {
                Text(
                    text = "Menunggu data baterai pertama...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Dua kolom sama lebar berpemisah tipis: Status (chip + keterangan) | estimasi (Sisa Pakai / Estimasi Penuh). */
@Composable
private fun HeroSummary(state: DashboardUiState) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val line = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val unavailable = state.estimateMinutes < 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Status",
                style = MaterialTheme.typography.labelMedium,
                color = muted
            )
            VcStatusChip(
                text = if (state.isCharging) "Sedang mengisi" else "Tidak mengisi",
                color = if (state.isCharging) VcGreen else muted
            )
            Text(
                text = if (state.isCharging) state.chargerSpeedLabel else "Menggunakan baterai",
                style = MaterialTheme.typography.bodySmall,
                color = muted,
                textAlign = TextAlign.Center
            )
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(0.5.dp)
                .background(line)
        )
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = state.estimateLabel,
                style = MaterialTheme.typography.labelMedium,
                color = muted
            )
            Text(
                text = formatEstimate(state.estimateMinutes),
                style = if (unavailable) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (unavailable) muted else Color.Unspecified,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Ukuran cincin level (dp) dan jumlah tik bezel (1 tik = 2% level). */
private const val RING_SIZE_DP = 160
private const val RING_TICKS = 50

/**
 * Cincin level baterai (Canvas, tanpa animasi/shader/blur): bezel tik di tepi luar (tik aktif = warna level, sisanya redup),
 * lalu jejak + busur level searah jarum jam dari atas, angka besar di tengah. Hanya garis dan busur datar; digambar ulang
 * hanya saat level/warna berubah. Dibaca TalkBack sebagai satu elemen ("Level baterai N persen").
 */
@Composable
private fun BatteryRing(percent: Int, color: Color) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val tickIdle = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val description = if (percent >= 0) "Level baterai $percent persen" else "Level baterai belum tersedia"

    Box(
        modifier = Modifier
            .size(RING_SIZE_DP.dp)
            // Batch 1.0.93: Phosphor = layar cekung `.crt-display` (graticule + scanline + vignette) di belakang cincin; tema lain tanpa tambahan.
            .then(if (vcIsPhosphor()) Modifier.phosphorScreen() else Modifier)
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outer = size.minDimension / 2f
            val clamped = percent.coerceIn(0, 100)

            // Bezel tik: 50 garis pendek, tik ke-i aktif bila i < jumlah tik terisi (dibulatkan ke 2% terdekat).
            val tickOuter = outer - 1.dp.toPx()
            val tickInner = tickOuter - 7.dp.toPx()
            val activeTicks = (clamped * RING_TICKS + 50) / 100
            for (i in 0 until RING_TICKS) {
                val angle = (-90.0 + 360.0 * i / RING_TICKS) * PI / 180.0
                val dx = cos(angle).toFloat()
                val dy = sin(angle).toFloat()
                drawLine(
                    color = if (i < activeTicks) color else tickIdle,
                    start = Offset(center.x + dx * tickInner, center.y + dy * tickInner),
                    end = Offset(center.x + dx * tickOuter, center.y + dy * tickOuter),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Jejak + busur level, di dalam bezel dengan celah 8 dp.
            val stroke = 10.dp.toPx()
            val arcRadius = tickInner - 8.dp.toPx() - stroke / 2f
            val topLeft = Offset(center.x - arcRadius, center.y - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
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
                    sweepAngle = 360f * clamped / 100f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = if (percent >= 0) "$percent" else "--",
                style = phosphorDisplay(MaterialTheme.typography.displayMedium),
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (percent >= 0) {
                Text(
                    text = "%",
                    modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = muted,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Kondisi Baterai dalam SATU kartu: grid 2 x 2 (Kesehatan, Suhu / Tegangan, Arus) berpemisah tipis + baris Siklus Charge.
 * Menggantikan 4 kartu ubin + 1 kartu baris terpisah (5 lempeng + 5 set ornamen tema) dengan satu permukaan yang tenang.
 * Warna status (Kesehatan/Suhu) dan teks status tidak berubah.
 */
@Composable
private fun VitalsCard(state: DashboardUiState) {
    val hasData = state.percent >= 0
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val healthColor = if (hasData) vcStatusColor(state.healthLabel) else neutral
    val tempLabel = temperatureStatus(state.temperatureC)
    val tempColor = if (hasData) vcStatusColor(tempLabel) else neutral
    val line = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)

    VcCard(modifier = Modifier.fillMaxWidth()) {
        VitalsRow {
            VitalCell(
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
            VitalsHairline(line)
            VitalCell(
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
        VcDivider()
        VitalsRow {
            VitalCell(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                label = "Tegangan",
                value = if (hasData) "${state.voltage}" else "--",
                unit = if (hasData) "V" else null,
                icon = Icons.Filled.Bolt,
                accent = neutral
            )
            VitalsHairline(line)
            VitalCell(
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
        VcDivider()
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
                text = "${state.cycleCount}×",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

/** Satu baris grid Kondisi Baterai; tinggi sel disamakan lewat `IntrinsicSize.Min` + `fillMaxHeight()` di tiap sel. */
@Composable
private fun VitalsRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        content = content
    )
}

/** Pemisah vertikal 0,5 dp antar dua sel dalam satu baris grid. */
@Composable
private fun VitalsHairline(color: Color) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(0.5.dp)
            .background(color)
    )
}

/** Sel metrik: ikon kecil + label, nilai besar + satuan, lalu chip status atau keterangan (opsional). */
@Composable
private fun VitalCell(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    unit: String? = null,
    chipText: String? = null,
    sub: String? = null
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = muted
            )
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = phosphorDisplay(MaterialTheme.typography.titleLarge),
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (unit != null) {
                Text(
                    text = unit,
                    modifier = Modifier.padding(start = 2.dp, bottom = 2.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = muted,
                    maxLines = 1
                )
            }
        }
        if (chipText != null) {
            VcStatusChip(text = chipText, color = accent)
        }
        if (sub != null) {
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = muted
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
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VcIconBadge(icon = icon, tint = MaterialTheme.colorScheme.primary, size = 28.dp)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 2
            )
            // Batch 1.0.82: tema Klein = tombol dorong taktil (timbul -> ditekan cekung); Batch 1.0.93: Phosphor = `.crt-btn` sendiri (bevel timbul, ditekan = `.is-active` + lampu menyala); tema lain tetap Button M3.
            if (vcIsKlein()) {
                KleinPushButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                    Text(buttonText, maxLines = 1)
                }
            } else if (vcIsPhosphor()) {
                PhosphorButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                    Text(buttonText, maxLines = 1)
                }
            } else {
                Button(
                    onClick = onClick,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(buttonText, maxLines = 1)
                }
            }
        }
    }
}

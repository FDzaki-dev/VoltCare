package com.voltcare.app.ui.screens.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalDensity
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
import com.voltcare.app.ui.components.VcScreenHeader
import com.voltcare.app.ui.components.VcStatusChip
import com.voltcare.app.ui.components.vcStatusColor
import com.voltcare.app.ui.screens.history.textBudgetFactor
import com.voltcare.app.ui.theme.VcAmber
import com.voltcare.app.ui.theme.VcGreen
import com.voltcare.app.ui.theme.VcRed
import com.voltcare.app.ui.theme.vcIsCosmic
import com.voltcare.app.ui.theme.vcIsGlass
import com.voltcare.app.ui.theme.vcIsKlein
import com.voltcare.app.ui.theme.vcIsPhosphor
import com.voltcare.app.ui.theme.phosphorDisplay
import com.voltcare.app.ui.theme.phosphorScreen
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Dashboard (Batch 1.0.80, redesain "premium"; Batch 1.0.101 FASE 1/4 refactor TANPA SCROLL): satu layar tetap, tidak menggulir.
 * Isi (urut): header (Shizuku, Update, gerigi Pengaturan) -> hero (cincin level bertik + status + estimasi, SATU kartu, mengisi sisa
 * tinggi layar) -> kartu Kondisi Baterai (Kesehatan/Suhu/Tegangan/Arus, grid 2 x 2 dalam SATU kartu) -> satu baris pintu
 * "Saran & Aksi Cepat" yang membuka [DashboardSheet] (lembar bawah MILIK tab ini: saran kontekstual, Siklus Charge, Tes Baterai,
 * Kalibrasi). Ukuran cincin + mode ringkas dihitung dari tinggi tersedia ([dashLayoutFor]) supaya semuanya muat tanpa `verticalScroll`.
 * Pemilih tema, saklar Recent Apps, dan Laporan Debug ada di `SettingsScreen` (rute non-tab).
 *
 * TIDAK pakai Scaffold di sini -- screen ini sudah dibungkus Scaffold di NavGraph.kt (insets dikonsumsi SATU KALI di
 * titik itu).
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
    var sheetOpen by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val layout = dashLayoutFor(maxHeight.value, LocalDensity.current.fontScale)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .padding(horizontal = 16.dp, vertical = DASH_PAD_V_DP.dp),
            verticalArrangement = Arrangement.spacedBy(layout.gapDp.dp)
        ) {
            // Batch 32: Shizuku & Update adalah bagian alur Row (bukan overlay), jadi tidak bisa menimpa kartu.
            // Batch 1.0.80: tiga ikon dibungkus satu Row tanpa jarak (3 x 48 dp) supaya judul tetap lega di layar sempit.
            VcScreenHeader(
                title = "Dashboard",
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        startAction()
                        endAction()
                        SettingsIconButton(onClick = onOpenSettings)
                    }
                }
            )

            HeroCard(state = state, layout = layout, modifier = Modifier.weight(1f))

            DashboardLowerSections(
                state = state,
                layout = layout,
                advice = advice,
                onOpenSheet = { sheetOpen = true }
            )
        }
    }

    if (sheetOpen) {
        DashboardSheet(
            state = state,
            advice = advice,
            calibrating = calibrating,
            onDismiss = { sheetOpen = false },
            onStartCalibration = { viewModel.startCalibration() },
            onOpenStressTest = onOpenStressTest
        )
    }
}

/** Padding vertikal atas/bawah layar Dashboard (dp). */
private const val DASH_PAD_V_DP = 12

/** Ukuran cincin level (dp): maksimum (layar lega) dan minimum (layar pendek, mode ringkas). */
private const val RING_MAX_DP = 160
private const val RING_MIN_DP = 88

/** Jumlah tik bezel cincin (1 tik = 2% level). */
private const val RING_TICKS = 50

/**
 * Anggaran tinggi (dp) layar tanpa scroll, hasil hitung komponen (header ~56, kartu Kondisi Baterai 2 baris, baris pintu lembar 84,
 * padding atas+bawah 24, jarak antar blok). Mode lega = cincin >= [RING_ROOMY_MIN_DP]; di bawah itu mode ringkas (tanpa chip/keterangan
 * kecil, jarak 10 dp). Angka = perkiraan desk-check, BUKAN hasil ukur di perangkat; layar lebih pendek dari anggaran ringkas
 * dipotong (`clipToBounds`), tidak menggulir.
 */
private const val DASH_FIXED_ROOMY_DP = 396
private const val DASH_HERO_CHROME_ROOMY_DP = 122
private const val RING_ROOMY_MIN_DP = 120
private const val DASH_FIXED_COMPACT_DP = 338
private const val DASH_HERO_CHROME_COMPACT_DP = 82
private const val DASH_GAP_ROOMY_DP = 14
private const val DASH_GAP_COMPACT_DP = 10
private const val VITALS_ROOMY_DP = 190
private const val VITALS_COMPACT_DP = 144
/** Tinggi baris pintu lembar: judul saran boleh 2 baris (tanpa elipsis) + keterangan 1 baris pada fontScale 1,15 = 10+10+46+18. */
private const val ENTRY_ROW_DP = 84

/**
 * Ukuran yang menentukan Dashboard muat satu layar: diameter cincin, mode ringkas, jarak blok, tinggi kartu Kondisi Baterai, tinggi
 * baris pintu lembar. Batch 1.0.148: [budget] = pengali anggaran teks dari fontScale perangkat ([textBudgetFactor]; 1,0 pada fontScale
 * 1,15 = dasar desk-check), supaya tinggi blok bertambah/berkurang mengikuti ukuran teks nyata (bukan konstanta satu fontScale).
 */
internal class DashLayout(val ringDp: Int, val compact: Boolean, val budget: Float = 1f) {
    val gapDp: Int get() = if (compact) DASH_GAP_COMPACT_DP else DASH_GAP_ROOMY_DP
    val vitalsDp: Int get() = ((if (compact) VITALS_COMPACT_DP else VITALS_ROOMY_DP) * budget).roundToInt()
    val entryDp: Int get() = (ENTRY_ROW_DP * budget).roundToInt()
}

/** fontScale dasar anggaran Dashboard (perangkat uji user); pada nilai ini [textBudgetFactor] = 1 dan hasil sama dgn anggaran lama. */
private const val DASH_BUDGET_FONT_SCALE = 1.15f

/**
 * Murni (tanpa Compose): [heightDp] = tinggi area tab dari `BoxWithConstraints` -> ukuran cincin + mode. Batch 1.0.148: anggaran
 * tinggi tetap (blok teks + hero) dikali [textBudgetFactor] dari [fontScale] (pola yang sama dgn Riwayat), jadi teks lebih besar
 * menyusutkan cincin lebih dulu (mode ringkas bila perlu) dan teks lebih kecil memberi cincin lebih besar; kartu tidak terpotong.
 */
internal fun dashLayoutFor(heightDp: Float, fontScale: Float = DASH_BUDGET_FONT_SCALE): DashLayout {
    val budget = textBudgetFactor(fontScale)
    val roomyRing = (heightDp - (DASH_FIXED_ROOMY_DP + DASH_HERO_CHROME_ROOMY_DP) * budget).roundToInt()
    if (roomyRing >= RING_ROOMY_MIN_DP) return DashLayout(roomyRing.coerceAtMost(RING_MAX_DP), compact = false, budget = budget)
    val compactRing = (heightDp - (DASH_FIXED_COMPACT_DP + DASH_HERO_CHROME_COMPACT_DP) * budget).roundToInt()
    return DashLayout(compactRing.coerceIn(RING_MIN_DP, RING_MAX_DP), compact = true, budget = budget)
}

/** Batch 1.0.35 (diubah 1.0.80, 1.0.101): jumlah tahap komposisi bertahap bagian bawah Dashboard (satu bagian per frame). */
private const val DASH_LOWER_STAGES = 2

/**
 * Batch 1.0.35: bagian di bawah hero dikomposisi SATU BAGIAN PER FRAME setelah frame pertama (bukti snapshot debug
 * 11 Des 2026: 30-43 frame terlewat saat komposisi pertama pada cold start). Setelah selesai sekali, penanda
 * `rememberSaveable` membuat rotasi/kembali ke tab langsung menampilkan semuanya (tanpa kedip bertahap).
 * Batch 1.0.101: tahap 1 = kartu Kondisi Baterai, tahap 2 = baris pintu lembar; bagian yang belum tampil diganti `Spacer` setinggi
 * perkiraannya agar hero (dan cincin) tidak berubah ukuran antar-tahap. Ubin Aksi Cepat kini di [DashboardSheet] (dikomposisi hanya
 * saat dibuka). Dipisah menjadi composable sendiri agar perubahan tahap hanya me-recompose fungsi ini, bukan seluruh Dashboard.
 */
@Composable
private fun DashboardLowerSections(
    state: DashboardUiState,
    layout: DashLayout,
    advice: DashboardAdvice?,
    onOpenSheet: () -> Unit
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
        VitalsCard(state = state, compact = layout.compact)
    } else {
        Spacer(modifier = Modifier.height(layout.vitalsDp.dp))
    }
    if (stage >= 2) {
        SheetEntryCard(advice = advice, minHeightDp = layout.entryDp, onClick = onOpenSheet)
    } else {
        Spacer(modifier = Modifier.height(layout.entryDp.dp))
    }
}

/**
 * Baris pintu lembar: ikon + judul + keterangan + panah naik. Ada saran -> kartu sorotan (aksen saran, judul = judul saran);
 * tidak ada -> kartu biasa "Saran & Aksi Cepat". Seluruh kartu bisa disentuh.
 */
@Composable
private fun SheetEntryCard(advice: DashboardAdvice?, minHeightDp: Int, onClick: () -> Unit) {
    val accent = advice?.accent ?: MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    VcCard(modifier = Modifier.fillMaxWidth(), accent = advice?.accent, onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeightDp.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VcIconBadge(icon = advice?.icon ?: Icons.Filled.Bolt, tint = accent)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = advice?.title ?: "Saran & Aksi Cepat",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = ENTRY_TITLE_MAX_LINES
                )
                Text(
                    text = if (advice != null) "Ketuk untuk saran & aksi" else "Tes Baterai & Kalibrasi",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
            }
            Icon(
                imageVector = Icons.Filled.KeyboardArrowUp,
                contentDescription = "Buka saran dan aksi cepat",
                tint = muted
            )
        }
    }
}

/** Judul baris pintu lembar maks 2 baris (judul saran memuat angka, mis. "Baterai terlalu panas (41.5°C)"); tanpa elipsis. */
private const val ENTRY_TITLE_MAX_LINES = 2

/**
 * Ikon Pengaturan di header, TANPA riak M3 (`indication = null`): ditekan = lingkaran tipis muncul seketika (tanpa animasi).
 * Ikon Shizuku/Update di sebelahnya dibuat di `NavGraph.kt` (berkas terlindungi, belum disapu).
 */
@Composable
private fun SettingsIconButton(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .size(SETTINGS_ICON_BOX_DP.dp)
            .clip(CircleShape)
            .background(if (pressed) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Filled.Settings, contentDescription = "Pengaturan")
    }
}

private const val SETTINGS_ICON_BOX_DP = 48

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
private fun HeroCard(state: DashboardUiState, layout: DashLayout, modifier: Modifier = Modifier) {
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
    val padH = if (layout.compact) 16.dp else 20.dp
    val padV = if (layout.compact) 12.dp else 18.dp
    val gap = if (layout.compact) 10.dp else 14.dp

    VcCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(brush)
                .padding(horizontal = padH, vertical = padV),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically)
        ) {
            BatteryRing(percent = state.percent, color = ringColor, sizeDp = layout.ringDp)
            if (hasData) {
                HeroSummary(state = state, compact = layout.compact)
            } else {
                Text(
                    text = "Menunggu data baterai pertama",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Dua kolom sama lebar berpemisah tipis: Status (chip + keterangan; keterangan hilang di mode ringkas) | estimasi (Sisa Pakai / Estimasi Penuh). */
@Composable
private fun HeroSummary(state: DashboardUiState, compact: Boolean) {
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
            if (!compact) {
                Text(
                    text = if (state.isCharging) state.chargerSpeedLabel else "Menggunakan baterai",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    textAlign = TextAlign.Center
                )
            }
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

/**
 * Cincin level baterai (Canvas, tanpa animasi/shader/blur; Batch 1.0.101: diameter [sizeDp] 88-160 dp, tebal tik/celah/busur
 * diskalakan `sizeDp / 160`, gaya angka mengecil di cincin kecil): bezel tik di tepi luar (tik aktif = warna level, sisanya redup),
 * lalu jejak + busur level searah jarum jam dari atas, angka besar di tengah. Hanya garis dan busur datar; digambar ulang
 * hanya saat level/warna berubah. Dibaca TalkBack sebagai satu elemen ("Level baterai N persen").
 */
@Composable
private fun BatteryRing(percent: Int, color: Color, sizeDp: Int) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val tickIdle = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val description = if (percent >= 0) "Level baterai $percent persen" else "Level baterai belum tersedia"
    val scale = sizeDp / RING_MAX_DP.toFloat()
    val numberStyle = when {
        sizeDp >= 140 -> MaterialTheme.typography.displayMedium
        sizeDp >= 112 -> MaterialTheme.typography.headlineLarge
        else -> MaterialTheme.typography.headlineMedium
    }

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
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
            val tickInner = tickOuter - 7.dp.toPx() * scale
            val activeTicks = (clamped * RING_TICKS + 50) / 100
            for (i in 0 until RING_TICKS) {
                val angle = (-90.0 + 360.0 * i / RING_TICKS) * PI / 180.0
                val dx = cos(angle).toFloat()
                val dy = sin(angle).toFloat()
                drawLine(
                    color = if (i < activeTicks) color else tickIdle,
                    start = Offset(center.x + dx * tickInner, center.y + dy * tickInner),
                    end = Offset(center.x + dx * tickOuter, center.y + dy * tickOuter),
                    strokeWidth = 2.dp.toPx() * scale.coerceAtLeast(0.75f),
                    cap = StrokeCap.Round
                )
            }

            // Jejak + busur level, di dalam bezel dengan celah 8 dp (diskalakan).
            val stroke = 10.dp.toPx() * scale
            val arcRadius = tickInner - 8.dp.toPx() * scale - stroke / 2f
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
                style = phosphorDisplay(numberStyle),
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (percent >= 0) {
                Text(
                    text = "%",
                    modifier = Modifier.padding(start = 2.dp, bottom = (8 * scale).dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = muted,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Kondisi Baterai dalam SATU kartu: grid 2 x 2 (Kesehatan, Suhu / Tegangan, Arus) berpemisah tipis. Batch 1.0.101: baris Siklus
 * Charge pindah ke [DashboardSheet]; [compact] (layar pendek) menyembunyikan chip status + keterangan arus (warna nilai tetap
 * membawa status). Warna status (Kesehatan/Suhu) dan teks status tidak berubah.
 */
@Composable
private fun VitalsCard(state: DashboardUiState, compact: Boolean) {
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
                chipText = if (hasData && !compact) state.healthLabel else null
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
                chipText = if (hasData && !compact) tempLabel else null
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
                sub = if (hasData && !compact) state.chargerSpeedLabel else null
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
        modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp),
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

package com.voltcare.app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltcare.app.ui.components.SheetPager
import com.voltcare.app.ui.components.VcActionRow
import com.voltcare.app.ui.components.VcCard
import com.voltcare.app.ui.components.VcDivider
import com.voltcare.app.ui.components.VcScreenHeader
import com.voltcare.app.ui.components.VcSectionLabel
import com.voltcare.app.ui.components.VcSheet
import com.voltcare.app.ui.components.VcToggleRow
import com.voltcare.app.ui.components.rememberVcSheetState
import com.voltcare.app.ui.components.vcButtonShape
import com.voltcare.app.ui.screens.debug.DebugReportCard
import com.voltcare.app.ui.screens.history.SheetPaging
import com.voltcare.app.ui.screens.history.lineHeightDp
import com.voltcare.app.ui.theme.LocalVcThemeController
import com.voltcare.app.ui.theme.PhosphorButton
import com.voltcare.app.ui.theme.PhosphorSelectableRow
import com.voltcare.app.ui.theme.VcThemeId
import com.voltcare.app.ui.theme.vcIsPhosphor
import com.voltcare.app.util.AlarmTestTimer
import com.voltcare.app.util.HapticHelper
import com.voltcare.app.util.RecentsHelper
import kotlinx.coroutines.delay

/** Indeks "tidak ada lembar terbuka" untuk [SettingsScreen] (disimpan lewat `rememberSaveable`, jadi tahan rotasi). */
private const val NO_GROUP = -1

/** Kelompok menu Pengaturan: tiap kelompok = SATU lembar bawah sendiri (bukan kartu yang menjalar ke bawah). */
private enum class SettingsGroup(val title: String, val subtitle: String, val icon: ImageVector) {
    TAMPILAN("Tampilan", "Pilih tema aplikasi", Icons.Filled.Palette),
    PRIVASI("Privasi", "Recent Apps", Icons.Filled.VisibilityOff),
    UJI_ALARM("Uji Alarm", "Coba layar alarm tema aktif", Icons.Filled.Alarm),
    DIAGNOSTIK("Diagnostik", "Laporan Debug (logcat)", Icons.Filled.BugReport)
}

/**
 * Layar Pengaturan (Batch 1.0.80; dirombak Batch 1.0.144): rute non-tab yang dibuka dari ikon gerigi di header Dashboard. Layar ini
 * HANYA menu pendek (satu baris per kelompok, tanpa scroll); isi tiap kelompok -- pemilih tema, saklar "Sembunyikan dari Recent Apps",
 * Uji Alarm, kartu Laporan Debug -- ada di lembar bawah [VcSheet] masing-masing (aturan user: menu dikelompokkan per lembar, bukan
 * menjalar ke bawah). Isi tiap kelompok dipindah UTUH (perilaku, getar, penyimpanan tidak berubah); hanya daftar tema yang dibagi
 * halaman karena tinggi. Tanpa Scaffold sendiri (insets dikonsumsi sekali di NavGraph.kt; Scaffold bersarang juga akan menutup latar
 * dekoratif tema). Kembali: tombol panah atau gestur/tombol sistem (Back menutup lembar dulu bila terbuka).
 */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    var openGroup by rememberSaveable { mutableIntStateOf(NO_GROUP) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
            }
            VcScreenHeader(
                title = "Pengaturan",
                modifier = Modifier.weight(1f)
            )
        }

        VcCard(modifier = Modifier.fillMaxWidth()) {
            SettingsGroup.entries.forEachIndexed { index, group ->
                if (index > 0) VcDivider()
                VcActionRow(
                    icon = group.icon,
                    title = group.title,
                    subtitle = group.subtitle,
                    onClick = { openGroup = index }
                )
            }
        }
    }

    val group = SettingsGroup.entries.getOrNull(openGroup)
    if (group != null) {
        SettingsGroupSheet(group = group, onDismiss = { openGroup = NO_GROUP })
    }
}

/** Lembar bawah satu kelompok Pengaturan: label kelompok + isinya (tanpa scroll; daftar panjang dibagi halaman di isinya sendiri). */
@Composable
private fun SettingsGroupSheet(group: SettingsGroup, onDismiss: () -> Unit) {
    val sheetState = rememberVcSheetState()
    VcSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(SHEET_GAP_DP.dp)
        ) {
            VcSectionLabel(group.title)
            SettingsGroupContent(group)
        }
    }
}

@Composable
private fun ColumnScope.SettingsGroupContent(group: SettingsGroup) {
    when (group) {
        SettingsGroup.TAMPILAN -> ThemePickerCard()
        SettingsGroup.PRIVASI -> RecentsToggleCard()
        SettingsGroup.UJI_ALARM -> AlarmTestCard()
        SettingsGroup.DIAGNOSTIK -> DebugReportCard()
    }
}

/** Jarak vertikal antar blok di dalam lembar Pengaturan (dp), sama dengan lembar tab. */
private const val SHEET_GAP_DP = 12

/**
 * Saklar "Sembunyikan dari Recent Apps" (dipindah dari Dashboard, Batch 1.0.20). Seluruh baris bisa disentuh (`toggleable`,
 * role Switch, lihat [VcToggleRow]); status dibaca dari [RecentsHelper] (SharedPreferences) tiap komposisi baru, jadi tahan
 * rotasi dan process recreation.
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
 * Pemilih tema tampilan (dipindah dari Dashboard, Batch 1.0.29). Memilih tema lain memberi getar konfirmasi nyata
 * ([HapticHelper], amplitudo penuh) lalu menyimpan + menerapkan tema seketika; memilih tema yang sama tak berefek.
 *
 * Batch 1.0.144: daftar tema ada di lembar tanpa scroll, jadi dibagi HALAMAN seimbang ([SheetPaging.plan]) menurut tinggi tersedia dan
 * tinggi garis teks nyata perangkat (dpi + fontScale); tagline boleh membungkus sampai 4 baris tanpa terpotong.
 */
@Composable
private fun ThemePickerCard() {
    val context = LocalContext.current
    val controller = LocalVcThemeController.current
    val density = LocalDensity.current
    val titleLineDp = lineHeightDp(density, MaterialTheme.typography.titleSmall)
    val bodyLineDp = lineHeightDp(density, MaterialTheme.typography.bodySmall)
    var page by rememberSaveable { mutableIntStateOf(0) }
    val options = VcThemeId.entries

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val availableDp = if (constraints.hasBoundedHeight) maxHeight.value else UNBOUNDED_DP
        val rowDp = THEME_ROW_PAD_DP * 2 + titleLineDp + bodyLineDp * THEME_TAGLINE_LINES + 1f
        val plan = SheetPaging.plan(
            total = options.size,
            availableDp = availableDp,
            fixedDp = THEME_CARD_CHROME_DP,
            rowDp = rowDp,
            pagerDp = THEME_PAGER_DP
        )
        val shownPage = page.coerceIn(0, plan.pages - 1)
        val visible = options.drop(shownPage * plan.pageSize).take(plan.pageSize)
        Column(verticalArrangement = Arrangement.spacedBy(SHEET_GAP_DP.dp)) {
            VcCard(modifier = Modifier.fillMaxWidth()) {
                visible.forEachIndexed { index, option ->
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
            if (plan.pages > 1) {
                SheetPager(current = shownPage, pages = plan.pages, onPage = { page = it })
            }
        }
    }
}

/** Anggaran tinggi daftar tema: padding vertikal baris (dp), baris tagline terburuk, tinggi tetap kartu, tinggi pager + jaraknya. */
private const val THEME_ROW_PAD_DP = 14f
private const val THEME_TAGLINE_LINES = 4
private const val THEME_CARD_CHROME_DP = 4f
private const val THEME_PAGER_DP = 68f
private const val UNBOUNDED_DP = 100_000f

@Composable
private fun ThemeOptionRow(option: VcThemeId, selected: Boolean, onPick: () -> Unit) {
    // Batch 1.0.133: tema Phosphor = baris pilihan `.crt-list` (wash seketika + rel fosfor saat terpilih); tema lain tetap `selectable` M3.
    if (vcIsPhosphor()) {
        PhosphorSelectableRow(
            selected = selected,
            onClick = onPick,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = THEME_ROW_PAD_DP.dp)
        ) {
            ThemeOptionContent(option, selected)
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(selected = selected, role = Role.RadioButton, onClick = onPick)
                .padding(horizontal = 16.dp, vertical = THEME_ROW_PAD_DP.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ThemeOptionContent(option, selected)
        }
    }
}

/** Isi baris pemilih tema: tiga swatch + nama + tagline + radio. Dipakai bersama oleh baris M3 dan baris `.crt-list` Phosphor. */
@Composable
private fun RowScope.ThemeOptionContent(option: VcThemeId, selected: Boolean) {
    val outline = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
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

/** Preset cepat timer uji: label + total detik (urut naik; label pendek, satu baris, supaya muat di fontScale 1,15). */
private val TEST_PRESET_LABELS = listOf("10 dtk", "30 dtk", "1 mnt", "5 mnt")
private val TEST_PRESET_SECONDS = listOf(10, 30, 60, 300)

/**
 * Menu "Uji Alarm" (Batch 1.0.138; kartu dirombak Batch 1.0.146 agar lebih premium): timer custom untuk menguji TEMA layar alarm.
 * Urutan: kepala (lencana ikon + judul), panel waktu cekung (angka besar MM:SS; saat berjalan = sisa waktu + batang progres),
 * preset sejajar 4 pil selebar sama, isian menit/detik, tombol Mulai/Batal selebar sama, catatan. Saat waktu habis layar alarm tampil
 * dengan tema yang sedang aktif, tanpa suara, tanpa aturan sungguhan (lihat [AlarmTestTimer]). Hitung mundur dibaca dari akhir timer
 * yang disimpan, jadi tahan rotasi dan tetap benar bila Pengaturan dibuka ulang saat timer berjalan. Permukaan hanya gradien tipis +
 * garis tepi (tanpa blur/shader/bayangan ganda); pil preset tanpa riak M3 (ditekan = warna bergeser seketika) dan bergetar tegas.
 */
@Composable
private fun AlarmTestCard() {
    val context = LocalContext.current
    var minutes by rememberSaveable { mutableStateOf("0") }
    var seconds by rememberSaveable { mutableStateOf("10") }
    var endAt by remember { mutableLongStateOf(AlarmTestTimer.endAtMs(context)) }
    var remainingMs by remember { mutableLongStateOf(endAt - System.currentTimeMillis()) }
    var totalMs by rememberSaveable { mutableLongStateOf(0L) }
    val running = endAt > 0L
    val parsed = AlarmTestTimer.parseSeconds(minutes, seconds)

    // Ticker hanya hidup selama timer berjalan dan layar ini tampil; berhenti sendiri saat waktu habis (receiver yang memunculkan alarm).
    LaunchedEffect(endAt) {
        while (endAt > 0L) {
            val left = endAt - System.currentTimeMillis()
            remainingMs = left
            if (left <= 0L) {
                endAt = 0L
            } else {
                delay((left - 1L) % TICK_MS + 1L)
            }
        }
    }

    VcCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AlarmTestHeader()
            AlarmTimeDisplay(
                running = running,
                timeText = when {
                    running -> AlarmTestTimer.formatRemaining(remainingMs)
                    parsed != null -> AlarmTestTimer.formatRemaining(parsed * TICK_MS)
                    else -> "--:--"
                },
                progress = if (running && totalMs > 0L) (remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else null,
                invalid = !running && parsed == null
            )
            if (!running) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TEST_PRESET_LABELS.forEachIndexed { index, label ->
                        PresetChip(
                            label = label,
                            selected = parsed != null && parsed == TEST_PRESET_SECONDS[index],
                            onClick = {
                                val total = TEST_PRESET_SECONDS[index]
                                minutes = (total / SECONDS_PER_MINUTE).toString()
                                seconds = (total % SECONDS_PER_MINUTE).toString()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TimerField(label = "Menit", value = minutes, onValueChange = { minutes = it }, modifier = Modifier.weight(1f))
                    TimerField(label = "Detik", value = seconds, onValueChange = { seconds = it }, modifier = Modifier.weight(1f))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TestTimerButton(
                    onClick = {
                        if (parsed != null) {
                            endAt = AlarmTestTimer.start(context, parsed)
                            totalMs = parsed * TICK_MS
                            remainingMs = endAt - System.currentTimeMillis()
                        }
                    },
                    enabled = !running && parsed != null,
                    primary = true,
                    modifier = Modifier.weight(1f)
                ) { Text("Mulai") }
                TestTimerButton(
                    onClick = {
                        AlarmTestTimer.cancel(context)
                        endAt = 0L
                    },
                    enabled = running,
                    primary = false,
                    modifier = Modifier.weight(1f)
                ) { Text("Batal") }
            }
            Text(
                text = "Biarkan app terbuka atau kunci layar. Bila layar menyala di app lain, layar alarm muncul " +
                    "sebagai notifikasi (ketuk untuk membuka).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Kepala kartu Uji Alarm: lencana ikon bulat (gradien tipis + garis tepi) + judul + keterangan satu baris. */
@Composable
private fun AlarmTestHeader() {
    val primary = MaterialTheme.colorScheme.primary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(BADGE_DP.dp)
                .background(
                    Brush.linearGradient(listOf(primary.copy(alpha = 0.30f), primary.copy(alpha = 0.10f))),
                    CircleShape
                )
                .border(1.dp, primary.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Alarm, contentDescription = null, tint = primary)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Pratinjau layar alarm",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Tema aktif, tanpa suara",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Panel waktu cekung: angka besar MM:SS (digit lebar tetap supaya tidak bergoyang saat berdetak), label di atas, dan di bawah
 * batang progres (saat berjalan) atau keterangan (saat diam / isian tak sah). [progress] null = tanpa batang.
 */
@Composable
private fun AlarmTimeDisplay(running: Boolean, timeText: String, progress: Float?, invalid: Boolean) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(DISPLAY_CORNER_DP.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(colors.onSurface.copy(alpha = 0.10f), colors.onSurface.copy(alpha = 0.03f))),
                shape
            )
            .border(
                1.dp,
                Brush.verticalGradient(listOf(colors.outline.copy(alpha = 0.90f), colors.outline.copy(alpha = 0.25f))),
                shape
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = if (running) "SISA WAKTU" else "DURASI UJI",
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = LABEL_SPACING_SP.sp),
            color = colors.onSurfaceVariant
        )
        Text(
            text = timeText,
            style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = if (running) colors.primary else colors.onSurface,
            textAlign = TextAlign.Center
        )
        if (progress != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PROGRESS_DP.dp)
                    .background(colors.onSurface.copy(alpha = 0.12f), CircleShape)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(PROGRESS_DP.dp)
                        .background(
                            Brush.horizontalGradient(listOf(colors.primary, lerp(colors.primary, Color.White, 0.35f))),
                            CircleShape
                        )
                )
            }
        } else {
            Text(
                text = if (invalid) "Isi minimal 3 detik (maksimal 99 menit 59 detik)." else "Pilih preset atau atur manual",
                style = MaterialTheme.typography.bodySmall,
                color = if (invalid) colors.error else colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Satu pil preset: terpilih = gradien warna utama + tepi terang; tidak = gradien netral tipis + garis tepi. TANPA riak M3
 * (`indication = null`): ditekan = warna bergeser SEKETIKA; getar ketukan tegas ([HapticHelper.tap]). Label satu baris, tak dipotong.
 */
@Composable
private fun PresetChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val shape = RoundedCornerShape(CHIP_CORNER_DP.dp)
    val brush = when {
        selected && pressed -> Brush.verticalGradient(listOf(lerp(colors.primary, Color.Black, 0.20f), lerp(colors.primary, Color.Black, 0.20f)))
        selected -> Brush.verticalGradient(listOf(lerp(colors.primary, Color.White, 0.18f), colors.primary))
        pressed -> Brush.verticalGradient(listOf(colors.onSurface.copy(alpha = 0.20f), colors.onSurface.copy(alpha = 0.20f)))
        else -> Brush.verticalGradient(listOf(colors.onSurface.copy(alpha = 0.10f), colors.onSurface.copy(alpha = 0.05f)))
    }
    val edge = if (selected) lerp(colors.primary, Color.White, 0.35f) else colors.outline.copy(alpha = 0.50f)
    Box(
        modifier = modifier
            .height(CHIP_HEIGHT_DP.dp)
            .background(brush, shape)
            .border(1.dp, edge, shape)
            .selectable(
                selected = selected,
                interactionSource = source,
                indication = null,
                role = Role.RadioButton,
                onClick = {
                    HapticHelper.tap(context)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) colors.onPrimary else colors.onSurface,
            softWrap = false
        )
    }
}

/** Isian angka satu baris (digit saja, maks 2 digit: 0-99); label pendek, tanpa pemotongan. */
@Composable
private fun TimerField(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.filter { ch -> ch in '0'..'9' }.take(TIMER_FIELD_MAX_DIGITS)) },
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(CHIP_CORNER_DP.dp),
        textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}

/**
 * Tombol aksi timer uji: Phosphor = `PhosphorButton` (sudah bergetar sendiri, tanpa riak M3); tema lain = `Button`/`OutlinedButton` M3 dgn
 * bentuk tema ([vcButtonShape]) + getar ketukan tegas ([HapticHelper.tap]). Pasangan Mulai/Batal selalu sama lebar dan tinggi.
 */
@Composable
private fun TestTimerButton(
    onClick: () -> Unit,
    enabled: Boolean,
    primary: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    if (vcIsPhosphor()) {
        PhosphorButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
        return
    }
    val context = LocalContext.current
    val tapAndClick: () -> Unit = {
        HapticHelper.tap(context)
        onClick()
    }
    if (primary) {
        Button(onClick = tapAndClick, modifier = modifier, enabled = enabled, shape = vcButtonShape(), content = content)
    } else {
        OutlinedButton(onClick = tapAndClick, modifier = modifier, enabled = enabled, shape = vcButtonShape(), content = content)
    }
}

private const val TICK_MS = 1000L
private const val SECONDS_PER_MINUTE = 60
private const val TIMER_FIELD_MAX_DIGITS = 2
private const val BADGE_DP = 40
private const val DISPLAY_CORNER_DP = 20
private const val CHIP_CORNER_DP = 14
private const val CHIP_HEIGHT_DP = 44
private const val PROGRESS_DP = 6
private const val LABEL_SPACING_SP = 1.5f

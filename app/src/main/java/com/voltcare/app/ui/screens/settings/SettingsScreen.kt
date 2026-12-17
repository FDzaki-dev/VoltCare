package com.voltcare.app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.voltcare.app.ui.components.VcCard
import com.voltcare.app.ui.components.VcDivider
import com.voltcare.app.ui.components.VcScreenHeader
import com.voltcare.app.ui.components.VcSectionLabel
import com.voltcare.app.ui.components.VcToggleRow
import com.voltcare.app.ui.components.vcButtonShape
import com.voltcare.app.ui.screens.debug.DebugReportCard
import com.voltcare.app.ui.screens.history.HistorySegmented
import com.voltcare.app.ui.theme.LocalVcThemeController
import com.voltcare.app.ui.theme.PhosphorButton
import com.voltcare.app.ui.theme.PhosphorSelectableRow
import com.voltcare.app.ui.theme.VcThemeId
import com.voltcare.app.ui.theme.vcIsPhosphor
import com.voltcare.app.util.AlarmTestTimer
import com.voltcare.app.util.HapticHelper
import com.voltcare.app.util.RecentsHelper
import kotlinx.coroutines.delay

/** Jumlah tahap komposisi bertahap layar Pengaturan (satu bagian per frame; pola sama dengan bagian bawah Dashboard). */
private const val SETTINGS_STAGES = 4

/**
 * Layar Pengaturan (Batch 1.0.80): rute non-tab yang dibuka dari ikon gerigi di header Dashboard. Menampung bagian yang
 * sebelumnya menumpuk di bawah Dashboard -- pemilih tema, saklar "Sembunyikan dari Recent Apps", dan kartu Laporan Debug --
 * dipindah UTUH (perilaku, getar, penyimpanan tidak berubah). Tanpa Scaffold sendiri (insets dikonsumsi sekali di NavGraph.kt;
 * Scaffold bersarang juga akan menutup latar dekoratif tema). Kembali: tombol panah atau gestur/tombol sistem (back stack NavHost).
 *
 * Komposisi bertahap seperti Dashboard (bukti Batch 1.0.35: komposisi pertama yang berat menjatuhkan frame); penanda
 * `rememberSaveable` membuat rotasi/kembali langsung menampilkan semuanya.
 */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val done = rememberSaveable { mutableStateOf(false) }
    var stage by remember { mutableIntStateOf(if (done.value) SETTINGS_STAGES else 0) }
    LaunchedEffect(Unit) {
        while (stage < SETTINGS_STAGES) {
            withFrameNanos { }
            stage++
        }
        done.value = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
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

        if (stage >= 1) {
            SettingsSection(title = "Tampilan") { ThemePickerCard() }
        }
        if (stage >= 2) {
            SettingsSection(title = "Privasi") { RecentsToggleCard() }
        }
        if (stage >= 3) {
            SettingsSection(title = "Uji Alarm") { AlarmTestCard() }
        }
        if (stage >= 4) {
            SettingsSection(title = "Diagnostik") { DebugReportCard() }
        }
    }
}

/** Label bagian + isinya, rapat (8 dp) supaya label jelas milik kartu di bawahnya; jarak antar-bagian diatur induk. */
@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        VcSectionLabel(title)
        content()
    }
}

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
    // Batch 1.0.133: tema Phosphor = baris pilihan `.crt-list` (wash seketika + rel fosfor saat terpilih); tema lain tetap `selectable` M3.
    if (vcIsPhosphor()) {
        PhosphorSelectableRow(
            selected = selected,
            onClick = onPick,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
        ) {
            ThemeOptionContent(option, selected)
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(selected = selected, role = Role.RadioButton, onClick = onPick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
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

/** Preset cepat timer uji: label + total detik (urut naik; label pendek supaya tak membungkus di fontScale 1,15). */
private val TEST_PRESET_LABELS = listOf("10 dtk", "30 dtk", "1 mnt", "5 mnt")
private val TEST_PRESET_SECONDS = listOf(10, 30, 60, 300)

/**
 * Menu "Uji Alarm" (Batch 1.0.138): timer custom untuk menguji TEMA layar alarm. Atur menit + detik (atau preset), Mulai; saat waktu
 * habis layar alarm tampil dengan tema yang sedang aktif, tanpa suara, tanpa aturan sungguhan (lihat [AlarmTestTimer]). Hitung mundur
 * dibaca dari akhir timer yang disimpan, jadi tahan rotasi dan tetap benar bila Pengaturan dibuka ulang saat timer berjalan.
 * Tombol Mulai/Batal selebar sama; Phosphor = `PhosphorButton` (depth 3D seketika, tanpa riak M3).
 */
@Composable
private fun AlarmTestCard() {
    val context = LocalContext.current
    var minutes by rememberSaveable { mutableStateOf("0") }
    var seconds by rememberSaveable { mutableStateOf("10") }
    var endAt by remember { mutableLongStateOf(AlarmTestTimer.endAtMs(context)) }
    var remainingMs by remember { mutableLongStateOf(endAt - System.currentTimeMillis()) }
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Atur waktu lalu Mulai. Saat waktu habis, layar alarm tampil dengan tema yang sedang aktif " +
                    "(tanpa suara, tanpa aturan sungguhan). Biarkan app terbuka atau kunci layar; bila layar menyala " +
                    "di app lain, layar alarm muncul sebagai notifikasi (ketuk untuk membuka).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (running) {
                Text(
                    text = "Sisa " + AlarmTestTimer.formatRemaining(remainingMs),
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            } else {
                HistorySegmented(
                    labels = TEST_PRESET_LABELS,
                    selectedIndex = parsed?.let { TEST_PRESET_SECONDS.indexOf(it) } ?: -1,
                    onSelect = { index ->
                        val total = TEST_PRESET_SECONDS[index]
                        minutes = (total / SECONDS_PER_MINUTE).toString()
                        seconds = (total % SECONDS_PER_MINUTE).toString()
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TimerField(label = "Menit", value = minutes, onValueChange = { minutes = it }, modifier = Modifier.weight(1f))
                    TimerField(label = "Detik", value = seconds, onValueChange = { seconds = it }, modifier = Modifier.weight(1f))
                }
                if (parsed == null) {
                    Text(
                        text = "Isi minimal 3 detik (maksimal 99 menit 59 detik).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TestTimerButton(
                    onClick = {
                        if (parsed != null) {
                            endAt = AlarmTestTimer.start(context, parsed)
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
        }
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

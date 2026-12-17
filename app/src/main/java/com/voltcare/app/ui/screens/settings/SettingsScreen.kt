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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.voltcare.app.ui.components.VcCard
import com.voltcare.app.ui.components.VcDivider
import com.voltcare.app.ui.components.VcScreenHeader
import com.voltcare.app.ui.components.VcSectionLabel
import com.voltcare.app.ui.components.VcToggleRow
import com.voltcare.app.ui.screens.debug.DebugReportCard
import com.voltcare.app.ui.theme.LocalVcThemeController
import com.voltcare.app.ui.theme.PhosphorSelectableRow
import com.voltcare.app.ui.theme.VcThemeId
import com.voltcare.app.ui.theme.vcIsPhosphor
import com.voltcare.app.util.HapticHelper
import com.voltcare.app.util.RecentsHelper

/** Jumlah tahap komposisi bertahap layar Pengaturan (satu bagian per frame; pola sama dengan bagian bawah Dashboard). */
private const val SETTINGS_STAGES = 3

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

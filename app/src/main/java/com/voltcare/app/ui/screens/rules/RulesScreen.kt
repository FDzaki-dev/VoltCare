package com.voltcare.app.ui.screens.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.voltcare.app.data.db.entity.RuleEntity
import com.voltcare.app.ui.components.VcActionRow
import com.voltcare.app.ui.components.VcCard
import com.voltcare.app.ui.components.VcIconBadge
import com.voltcare.app.ui.components.VcInsightCard
import com.voltcare.app.ui.components.VcScreenHeader
import com.voltcare.app.ui.components.VcSectionLabel
import com.voltcare.app.ui.theme.PhosphorButton
import com.voltcare.app.ui.theme.PhosphorListRow
import com.voltcare.app.ui.theme.VcAmber
import com.voltcare.app.ui.theme.vcIsPhosphor
import com.voltcare.app.util.HapticHelper

/**
 * Tab Aturan Cerdas: daftar RuleEntity (Room, sumber sama dg engine evaluasi di
 * BatteryMonitorService, tidak diubah) + form tambah/edit + toggle aktif/nonaktif + hapus (dgn konfirmasi).
 * Contoh: IF suhu>40C AND charging THEN alarm.
 *
 * Batch 1.0.104 (FASE 4/4 refactor tanpa-scroll, tab Aturan): layar TIDAK lagi menggulir (tanpa `LazyColumn`/`verticalScroll`).
 * Layar = judul + kartu preset + daftar ringkas aturan sebanyak yang muat ([rulesLayoutFor], dari `BoxWithConstraints`; ketuk baris =
 * rincian di lembar, saklar aktif langsung di baris) + dua tombol dasar: "Tambah Aturan" (editor di lembar) dan "Semua Aturan"
 * (daftar berhalaman di lembar). Semua rincian/Edit/Hapus/editor ada di [RulesSheet] (lembar bawah MILIK tab ini); editor kini
 * dua panel (Kondisi | Aksi) tanpa scroll, bukan dialog ber-`verticalScroll`. Logika data (`RulesViewModel`, evaluasi alarm) TIDAK berubah.
 */
@Composable
fun RulesScreen(viewModel: RulesViewModel = viewModel()) {
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    var showPreset by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<RuleEntity?>(null) }
    // Batch 1.0.104: lembar bawah milik tab ini. `sheetRuleId` null + EDIT = aturan baru; null + LIST/DETAIL = daftar.
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var sheetView by rememberSaveable { mutableIntStateOf(RULES_VIEW_LIST) }
    var sheetRuleId by rememberSaveable { mutableStateOf<Long?>(null) }

    Scaffold { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val layout = rulesLayoutFor(maxHeight.value)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .padding(horizontal = 16.dp, vertical = RULES_PAD_V_DP.dp),
                verticalArrangement = Arrangement.spacedBy(layout.gapDp.dp)
            ) {
                VcScreenHeader(
                    title = "Aturan Cerdas",
                    subtitle = if (layout.compact) null else "Alarm atau notifikasi otomatis berdasarkan suhu dan persen baterai."
                )
                // Batch 42 (Pending #11): shortcut 1-tap, tidak perlu isi form lengkap 5 field
                // buat kasus paling umum "alarm kalau charging kelewat batas".
                VcCard(modifier = Modifier.fillMaxWidth()) {
                    VcActionRow(
                        icon = Icons.Filled.Bolt,
                        title = "Preset Cepat: Alarm Batas Charge",
                        subtitle = "Alarm berbunyi saat charging melewati batas persen. Cukup isi 1 angka.",
                        onClick = { showPreset = true }
                    )
                }
                if (rules.isEmpty()) {
                    VcInsightCard(
                        icon = Icons.Filled.Info,
                        accent = MaterialTheme.colorScheme.onSurfaceVariant,
                        title = "Belum ada aturan",
                        body = "Tambah aturan pertama lewat tombol \"Tambah Aturan\" di bawah."
                    )
                } else {
                    VcSectionLabel("Aturan saya (${rules.size})")
                    rules.take(layout.rows).forEach { rule ->
                        key(rule.id) {
                            RuleRow(
                                rule = rule,
                                onToggle = { enabled -> viewModel.setEnabled(rule, enabled) },
                                onClick = {
                                    sheetRuleId = rule.id
                                    sheetView = RULES_VIEW_DETAIL
                                    sheetOpen = true
                                }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val openEditor = {
                        sheetRuleId = null
                        sheetView = RULES_VIEW_EDIT
                        sheetOpen = true
                    }
                    val openList = {
                        sheetRuleId = null
                        sheetView = RULES_VIEW_LIST
                        sheetOpen = true
                    }
                    val buttonModifier = Modifier
                        .weight(1f)
                        .heightIn(min = RULES_BOTTOM_ROW_DP.dp)
                    // Batch 1.0.113 (Phosphor, fase tombol M3 -> `.crt-btn`, tab Aturan): tema Phosphor memakai PhosphorButton
                    // (bevel timbul, ditekan = `.is-active` + lampu); tema lain TIDAK berubah (Button/FilledTonalButton M3).
                    if (vcIsPhosphor()) {
                        PhosphorButton(onClick = openEditor, modifier = buttonModifier) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambah", maxLines = 1, softWrap = false)
                        }
                        PhosphorButton(onClick = openList, modifier = buttonModifier) {
                            Text("Semua (${rules.size})", maxLines = 1, softWrap = false)
                        }
                    } else {
                        Button(onClick = openEditor, modifier = buttonModifier) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambah", maxLines = 1, softWrap = false)
                        }
                        FilledTonalButton(onClick = openList, modifier = buttonModifier) {
                            Text("Semua (${rules.size})", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }

    if (sheetOpen) {
        RulesSheet(
            data = RulesSheetData(rules = rules, view = sheetView, selectedRuleId = sheetRuleId),
            actions = RulesSheetActions(
                onView = { view, ruleId ->
                    sheetView = view
                    sheetRuleId = ruleId
                },
                onToggle = { rule, enabled -> viewModel.setEnabled(rule, enabled) },
                onDelete = { rule -> pendingDelete = rule },
                onSave = { label, condition, value, requireCharging, action, alarmSoundUri, alarmLoop, activeDays ->
                    val editing = rules.firstOrNull { it.id == sheetRuleId }
                    viewModel.saveRule(
                        editing?.id, label, condition, value, requireCharging, action,
                        alarmSoundUri, alarmLoop, activeDays, editing?.isEnabled ?: true
                    )
                    if (editing == null) {
                        // Aturan baru: lembar ditutup supaya aturan baru langsung terlihat di layar.
                        sheetOpen = false
                        sheetView = RULES_VIEW_LIST
                    } else {
                        sheetView = RULES_VIEW_DETAIL
                    }
                },
                onDismiss = {
                    sheetOpen = false
                    sheetView = RULES_VIEW_LIST
                    sheetRuleId = null
                }
            )
        )
    }

    pendingDelete?.let { rule ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus \"${rule.label}\"?") },
            text = { Text("Aturan ini akan dihapus permanen dan berhenti dievaluasi.") },
            confirmButton = {
                RulesActionButton(
                    onClick = {
                        viewModel.deleteRule(rule)
                        pendingDelete = null
                        if (sheetRuleId == rule.id) {
                            sheetView = RULES_VIEW_LIST
                            sheetRuleId = null
                        }
                    },
                    modifier = Modifier.widthIn(min = RULES_DIALOG_BUTTON_DP.dp),
                    style = RulesButtonStyle.TEXT
                ) { Text("Hapus", maxLines = 1, softWrap = false) }
            },
            dismissButton = {
                RulesActionButton(
                    onClick = { pendingDelete = null },
                    modifier = Modifier.widthIn(min = RULES_DIALOG_BUTTON_DP.dp),
                    style = RulesButtonStyle.TEXT
                ) { Text("Batal", maxLines = 1, softWrap = false) }
            }
        )
    }

    if (showPreset) {
        ChargeLimitPresetDialog(
            onDismiss = { showPreset = false },
            onSave = { percent ->
                viewModel.saveChargeLimitPreset(percent)
                showPreset = false
            }
        )
    }
}

/** Padding vertikal atas/bawah layar Aturan (dp). */
private const val RULES_PAD_V_DP = 12

/**
 * Anggaran tinggi (dp) layar tanpa scroll. Mode lega: tetap = padding 24 + header berjudul-kecil+subjudul 76 + kartu preset 80 +
 * label bagian 24 + baris tombol dasar [RULES_BOTTOM_ROW_DP] + 4 jarak antar blok; tiap baris aturan = [RULES_ROW_DP] + jarak.
 * Mode ringkas (tanpa subjudul, jarak 8) dipakai bila mode lega memuat < [RULES_ROOMY_MIN_ROWS] baris. Angka = perkiraan
 * desk-check, BUKAN hasil ukur di perangkat; layar lebih pendek dari anggaran dipotong (`clipToBounds`), tidak menggulir.
 */
private const val RULES_FIXED_ROOMY_DP = 304
private const val RULES_FIXED_COMPACT_DP = 248
private const val RULES_ROW_DP = 96
private const val RULES_ROOMY_GAP_DP = 12
private const val RULES_COMPACT_GAP_DP = 8
private const val RULES_ROOMY_MIN_ROWS = 3
private const val RULES_MAX_ROWS = 5
private const val RULES_BOTTOM_ROW_DP = 52

/** Lebar minimum (dp) tombol dialog Batal/Hapus/Simpan: pasangan tombol selalu selebar sama (simetris). */
private const val RULES_DIALOG_BUTTON_DP = 96

/** Ukuran yang menentukan Aturan muat satu layar: mode ringkas + jumlah baris aturan yang ditampilkan. */
internal class RulesLayout(val compact: Boolean, val rows: Int) {
    val gapDp: Int get() = if (compact) RULES_COMPACT_GAP_DP else RULES_ROOMY_GAP_DP
}

/** Murni (tanpa Compose): [heightDp] = tinggi area tab dari `BoxWithConstraints` -> mode + jumlah baris aturan (1..5). */
internal fun rulesLayoutFor(heightDp: Float): RulesLayout {
    val roomyRows = ((heightDp - RULES_FIXED_ROOMY_DP) / (RULES_ROW_DP + RULES_ROOMY_GAP_DP)).toInt()
    if (roomyRows >= RULES_ROOMY_MIN_ROWS) {
        return RulesLayout(compact = false, rows = roomyRows.coerceAtMost(RULES_MAX_ROWS))
    }
    val compactRows = ((heightDp - RULES_FIXED_COMPACT_DP) / (RULES_ROW_DP + RULES_COMPACT_GAP_DP)).toInt()
    return RulesLayout(compact = true, rows = compactRows.coerceIn(1, RULES_MAX_ROWS))
}

/** Nama pendek hari (kunci = Calendar.DAY_OF_WEEK: 1=Minggu..7=Sabtu), dipakai picker di editor dan ringkasan di rincian. */
internal fun dayShortLabels(): List<Pair<String, String>> = listOf(
    "1" to "Mi", "2" to "Sn", "3" to "Sl", "4" to "Rb",
    "5" to "Km", "6" to "Jm", "7" to "Sb"
)

/** Ringkasan hari aktif untuk rincian; null = setiap hari (tidak perlu ditampilkan). */
internal fun activeDaysSummary(raw: String): String? {
    val selected = raw.split(",").filter { it.isNotBlank() }.toSet()
    val labels = dayShortLabels()
    if (selected.isEmpty() || selected.size >= labels.size) return null
    return labels.filter { it.first in selected }.joinToString(", ") { it.second }
}

internal fun formatValue(value: Float): String =
    if (value == value.toInt().toFloat()) value.toInt().toString() else value.toString()

/** Kalimat kondisi untuk baris JIKA (rincian) dan ringkasan baris: "Suhu di atas 40°C dan sedang charging". */
internal fun ruleConditionText(rule: RuleEntity): String {
    val condition = RuleCondition.fromStored(rule.conditionType)
    return "${condition.label} ${formatValue(rule.conditionValue)}${condition.unit}" +
        (if (rule.requireCharging) " dan sedang charging" else "")
}

/** Ringkasan satu baris untuk daftar: kondisi + aksi singkat ("Alarm"/"Notifikasi"). */
internal fun ruleSummary(rule: RuleEntity): String {
    val isAlarm = RuleAction.fromStored(rule.actionType) == RuleAction.ALARM
    val condition = RuleCondition.fromStored(rule.conditionType)
    // Ringkas (maks. ~50 huruf = 2 baris): "+ charging" menggantikan "dan sedang charging" yang membuat baris terpotong.
    return "${condition.label} ${formatValue(rule.conditionValue)}${condition.unit}" +
        (if (rule.requireCharging) " + charging" else "") +
        " \u2022 " + if (isAlarm) "Alarm" else "Notifikasi"
}

/**
 * Baris aturan ringkas (satu kartu): ikon aksi + nama + ringkasan (maks. 2 baris) + saklar aktif. Seluruh kartu (selain saklar) bisa
 * disentuh = buka rincian di [RulesSheet]. Aturan nonaktif diredupkan. Dipakai juga oleh panel daftar di lembar.
 */
@Composable
internal fun RuleRow(rule: RuleEntity, onToggle: (Boolean) -> Unit, onClick: () -> Unit) {
    val isAlarm = RuleAction.fromStored(rule.actionType) == RuleAction.ALARM
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val context = LocalContext.current
    RuleListSurface(onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VcIconBadge(
                icon = if (isAlarm) Icons.Filled.NotificationsActive else Icons.Filled.Notifications,
                tint = if (rule.isEnabled && isAlarm) VcAmber else muted
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .alpha(if (rule.isEnabled) 1f else 0.55f)
            ) {
                Text(
                    rule.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2
                )
                // Batch 1.0.114: ringkasan boleh 2 baris (fontScale 1,15 + font Phosphor lebar memotong ringkasan "... - Alarm" pada 1 baris);
                // tinggi baris dianggarkan ulang lewat RULES_ROW_DP.
                Text(
                    ruleSummary(rule),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    maxLines = 2
                )
            }
            Switch(
                checked = rule.isEnabled,
                onCheckedChange = { checked ->
                    HapticHelper.toggle(context, checked)
                    onToggle(checked)
                }
            )
        }
    }
}

/**
 * Permukaan baris aturan (layar + lembar): Phosphor = baris `.crt-list` ([PhosphorListRow]: tekan seketika + getar tegas), tema lain
 * tetap [VcCard] seperti sebelumnya (Batch 1.0.131).
 */
@Composable
internal fun RuleListSurface(onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    if (vcIsPhosphor()) {
        PhosphorListRow(modifier = Modifier.fillMaxWidth(), onClick = onClick, content = content)
    } else {
        VcCard(modifier = Modifier.fillMaxWidth(), onClick = onClick, content = content)
    }
}

/**
 * Batch 42 (Pending #11): dialog minimal khusus preset "Alarm Batas Charge" — cuma 1 field
 * (persen ambang), beda dari editor aturan yang minta banyak field. `requireCharging`
 * & `actionType` sudah tetap (true / ALARM) sesuai definisi preset, tidak perlu dipilih user.
 */
@Composable
private fun ChargeLimitPresetDialog(
    onDismiss: () -> Unit,
    onSave: (percent: Float) -> Unit
) {
    var percentText by remember { mutableStateOf("80") }
    val parsedPercent = percentText.toFloatOrNull()
    val isValid = parsedPercent != null && parsedPercent in 1f..100f

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Preset: Alarm Batas Charge") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Alarm otomatis berbunyi saat baterai sedang di-charge dan melewati " +
                        "persentase ini. Cocok untuk kebiasaan cabut charger tepat waktu.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = percentText,
                    onValueChange = { percentText = it },
                    label = { Text("Batas persen (1-100)") },
                    singleLine = true,
                    isError = percentText.isNotEmpty() && !isValid,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            RulesActionButton(
                onClick = { parsedPercent?.let(onSave) },
                modifier = Modifier.widthIn(min = RULES_DIALOG_BUTTON_DP.dp),
                enabled = isValid,
                style = RulesButtonStyle.TEXT
            ) { Text("Simpan", maxLines = 1, softWrap = false) }
        },
        dismissButton = {
            RulesActionButton(
                onClick = onDismiss,
                modifier = Modifier.widthIn(min = RULES_DIALOG_BUTTON_DP.dp),
                style = RulesButtonStyle.TEXT
            ) { Text("Batal", maxLines = 1, softWrap = false) }
        }
    )
}

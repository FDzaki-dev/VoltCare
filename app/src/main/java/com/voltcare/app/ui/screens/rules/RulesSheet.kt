package com.voltcare.app.ui.screens.rules

import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import com.voltcare.app.data.db.entity.RuleEntity
import com.voltcare.app.ui.components.SheetPaneFade
import com.voltcare.app.ui.components.SheetPager
import com.voltcare.app.ui.components.VcCard
import com.voltcare.app.ui.components.VcIconBadge
import com.voltcare.app.ui.components.VcSheet
import com.voltcare.app.ui.components.rememberVcSheetState
import com.voltcare.app.ui.components.vcTextTint
import com.voltcare.app.ui.screens.history.HistorySegmented
import com.voltcare.app.ui.theme.PhosphorButton
import com.voltcare.app.ui.theme.VcAmber
import com.voltcare.app.ui.theme.VcGreen
import com.voltcare.app.ui.theme.vcIsPhosphor
import com.voltcare.app.util.HapticHelper

/** Tampilan lembar: daftar aturan, rincian satu aturan, editor (aturan baru bila `selectedRuleId` null). */
internal const val RULES_VIEW_LIST = 0
internal const val RULES_VIEW_DETAIL = 1
internal const val RULES_VIEW_EDIT = 2

/** Jumlah baris aturan per halaman di daftar lembar (lembar tanpa scroll: daftar panjang dibagi halaman). */
private const val SHEET_PAGE_SIZE = 4

/** Murni: jumlah halaman untuk [count] aturan (minimal 1). */
internal fun rulesPageCount(count: Int): Int = ((count + SHEET_PAGE_SIZE - 1) / SHEET_PAGE_SIZE).coerceAtLeast(1)

/** Penyimpan aturan dari editor; `existingId` dan status aktif ditangani `RulesScreen`. */
internal typealias RuleSaveHandler = (
    label: String,
    condition: RuleCondition,
    value: Float,
    requireCharging: Boolean,
    action: RuleAction,
    alarmSoundUri: String?,
    alarmLoop: Boolean,
    activeDays: String
) -> Unit

/** Data yang dibaca lembar (hanya baca; semua perubahan lewat [RulesSheetActions]). */
internal class RulesSheetData(
    val rules: List<RuleEntity>,
    val view: Int,
    val selectedRuleId: Long?
)

/** Aksi yang dipicu lembar; logika (ViewModel, dialog konfirmasi hapus) tetap dimiliki `RulesScreen`. */
internal class RulesSheetActions(
    val onView: (view: Int, ruleId: Long?) -> Unit,
    val onToggle: (RuleEntity, Boolean) -> Unit,
    val onDelete: (RuleEntity) -> Unit,
    val onSave: RuleSaveHandler,
    val onDismiss: () -> Unit
)

/**
 * Batch 1.0.104 (FASE 4/4 refactor tanpa-scroll, tab Aturan): lembar bawah MILIK tab Aturan. Isi TANPA scroll:
 * - [RULES_VIEW_LIST]: daftar aturan berhalaman ([SHEET_PAGE_SIZE] per halaman; ketuk = rincian);
 * - [RULES_VIEW_DETAIL]: rincian satu aturan (JIKA/MAKA/HARI, saklar aktif, Edit, Hapus);
 * - [RULES_VIEW_EDIT]: editor dua panel (Kondisi | Aksi) menggantikan dialog ber-`verticalScroll`; Batal/Simpan di baris atas
 *   supaya tetap terlihat saat keyboard terbuka.
 * `skipPartiallyExpanded = true` (langsung tampil penuh). Berkas ini tidak dibagi dengan tab lain.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RulesSheet(data: RulesSheetData, actions: RulesSheetActions) {
    val sheetState = rememberVcSheetState()
    var page by rememberSaveable { mutableIntStateOf(0) }
    val selected = data.rules.firstOrNull { it.id == data.selectedRuleId }

    VcSheet(
        onDismissRequest = actions.onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                data.view == RULES_VIEW_EDIT && (data.selectedRuleId == null || selected != null) ->
                    key(data.selectedRuleId) {
                        RuleEditor(
                            existing = selected,
                            onCancel = {
                                if (selected == null) {
                                    actions.onDismiss()
                                } else {
                                    actions.onView(RULES_VIEW_DETAIL, selected.id)
                                }
                            },
                            onSave = actions.onSave
                        )
                    }
                data.view == RULES_VIEW_DETAIL && selected != null ->
                    RuleDetailPane(rule = selected, actions = actions)
                else ->
                    RuleListPane(data = data, actions = actions, page = page, onPage = { page = it })
            }
        }
    }
}

/** Daftar aturan berhalaman (tanpa scroll): catatan, [SHEET_PAGE_SIZE] baris, kontrol Sebelumnya/Berikutnya. */
@Composable
private fun RuleListPane(data: RulesSheetData, actions: RulesSheetActions, page: Int, onPage: (Int) -> Unit) {
    Text(
        text = "Semua aturan. Ketuk aturan untuk rincian, ubah, atau hapus. " +
            "Contoh: jika suhu di atas 40\u00B0C dan sedang charging, maka bunyikan alarm.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (data.rules.isEmpty()) {
        Text(text = "Belum ada aturan.", style = MaterialTheme.typography.bodyMedium)
    } else {
        val pages = rulesPageCount(data.rules.size)
        val current = page.coerceIn(0, pages - 1)
        data.rules.drop(current * SHEET_PAGE_SIZE).take(SHEET_PAGE_SIZE).forEach { rule ->
            key(rule.id) {
                SheetRuleRow(
                    rule = rule,
                    onToggle = { enabled -> actions.onToggle(rule, enabled) },
                    onClick = { actions.onView(RULES_VIEW_DETAIL, rule.id) }
                )
            }
        }
        SheetPager(current = current, pages = pages, onPage = onPage)
    }
}

/**
 * Baris aturan untuk daftar di lembar: sama dgn [RuleRow] tetapi nama dan ringkasan boleh 2 baris, jadi "Alarm Batas Charge ..." /
 * "Persen di bawah 54% • ..." tidak lagi terpotong titik-titik (di lembar ada ruang vertikal; layar utama tetap 1 baris).
 */
@Composable
private fun SheetRuleRow(rule: RuleEntity, onToggle: (Boolean) -> Unit, onClick: () -> Unit) {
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
 * Rincian satu aturan: ikon aksi + nama + status Aktif/Nonaktif + saklar; isi dibaca sebagai kalimat "JIKA ... MAKA ..."
 * (bahasa Indonesia, bukan "IF/THEN"); tombol Edit/Hapus berlabel teks. Aturan nonaktif diredupkan.
 */
@Composable
private fun RuleDetailPane(rule: RuleEntity, actions: RulesSheetActions) {
    val action = RuleAction.fromStored(rule.actionType)
    val isAlarm = action == RuleAction.ALARM
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val days = activeDaysSummary(rule.activeDays)

    RulesActionButton(onClick = { actions.onView(RULES_VIEW_LIST, null) }, style = RulesButtonStyle.TEXT) {
        Text("< Kembali", maxLines = 1, softWrap = false)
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
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VcIconBadge(
                    icon = if (isAlarm) Icons.Filled.NotificationsActive else Icons.Filled.Notifications,
                    tint = if (rule.isEnabled && isAlarm) VcAmber else muted
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        rule.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2
                    )
                    Text(
                        if (rule.isEnabled) "Aktif" else "Nonaktif",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (rule.isEnabled) vcTextTint(VcGreen) else muted
                    )
                }
                Switch(checked = rule.isEnabled, onCheckedChange = { actions.onToggle(rule, it) })
            }
            Column(
                modifier = Modifier.alpha(if (rule.isEnabled) 1f else 0.55f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RuleLine(tag = "JIKA", text = ruleConditionText(rule))
                RuleLine(tag = "MAKA", text = action.label)
                if (days != null) {
                    RuleLine(tag = "HARI", text = days)
                }
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RulesActionButton(
            onClick = { actions.onView(RULES_VIEW_EDIT, rule.id) },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("  Edit", maxLines = 1, softWrap = false)
        }
        RulesActionButton(
            onClick = { actions.onDelete(rule) },
            modifier = Modifier.weight(1f),
            style = RulesButtonStyle.DANGER_OUTLINED
        ) {
            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("  Hapus", maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun RuleLine(tag: String, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            tag,
            modifier = Modifier.padding(end = 2.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

/**
 * Editor aturan (tambah/ubah) dua panel tanpa scroll: "Kondisi" (nama, kondisi, ambang, hanya saat charging) dan "Aksi" (aksi,
 * nada alarm, ulangi, hari aktif). Isi field, nilai bawaan, validasi, dan hasil simpan SAMA dengan dialog lama; state dipegang di
 * sini (di atas pergantian panel) sehingga tidak hilang saat pindah panel. Batal/Simpan di baris atas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RuleEditor(existing: RuleEntity?, onCancel: () -> Unit, onSave: RuleSaveHandler) {
    var pane by remember { mutableIntStateOf(0) }
    var label by remember { mutableStateOf(existing?.label ?: "") }
    var condition by remember { mutableStateOf(RuleCondition.fromStored(existing?.conditionType ?: RuleCondition.TEMP_ABOVE.stored)) }
    var valueText by remember { mutableStateOf(existing?.conditionValue?.toString() ?: "") }
    // Fix (Batch 63, root cause bug "alarm gak ke-trigger"): default lama SELALU true, jebakan
    // untuk kondisi PERCENT_BELOW (baterai lemah) - "lemah SAAT charging" nyaris mustahil terjadi
    // bareng, jadi alarm kelihatan "gak pernah nyala" padahal ambang sudah lama terlewati.
    // Default kini kontekstual: PERCENT_BELOW -> false, kondisi lain tetap true (perilaku lama).
    var requireCharging by remember {
        mutableStateOf(existing?.requireCharging ?: (condition != RuleCondition.PERCENT_BELOW))
    }
    var action by remember { mutableStateOf(RuleAction.fromStored(existing?.actionType ?: RuleAction.NOTIFY.stored)) }
    // Pending Queue #26 (RESOLVED): custom nada alarm via RingtoneManager.ACTION_RINGTONE_PICKER.
    var alarmSoundUri by remember { mutableStateOf(existing?.alarmSoundUri) }
    var alarmLoop by remember { mutableStateOf(existing?.alarmLoop ?: false) }
    // Batch 74 (Pending #30): UI toggle hari aktif, mirip picker repeat Google Clock.
    var activeDaySet by remember {
        mutableStateOf(
            (existing?.activeDays ?: "1,2,3,4,5,6,7").split(",").filter { it.isNotBlank() }.toSet()
        )
    }
    var conditionMenuOpen by remember { mutableStateOf(false) }
    var actionMenuOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    // Batch #60 (RESOLVED): tampilkan judul nada alarm asli, bukan generik "Custom terpilih".
    var alarmSoundTitle by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(alarmSoundUri) {
        alarmSoundTitle = alarmSoundUri?.let { uriStr ->
            runCatching {
                RingtoneManager.getRingtone(context, uriStr.toUri())?.getTitle(context)
            }.getOrNull()
        }
    }
    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.let {
            IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        }
        alarmSoundUri = uri?.toString()
    }

    val parsedValue = valueText.toFloatOrNull()
    val isValid = label.isNotBlank() && parsedValue != null

    val saveRule = {
        val daysStr = if (activeDaySet.isEmpty()) "1,2,3,4,5,6,7" else activeDaySet.sorted().joinToString(",")
        onSave(label.trim(), condition, parsedValue ?: 0f, requireCharging, action, alarmSoundUri, alarmLoop, daysStr)
    }
    // Batch 1.0.116: Batal/Simpan selebar sama dan judul di tengah (sebelumnya Simpan M3 lebih lebar dari Batal -> judul condong ke kiri).
    // Phosphor: tombol crt-btn (tekan = kedalaman 3D seketika, tanpa riak M3); tema lain: tombol M3 seperti sebelumnya.
    val headerButtonModifier = Modifier.widthIn(min = EDITOR_HEADER_BUTTON_DP.dp)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (vcIsPhosphor()) {
            PhosphorButton(onClick = onCancel, modifier = headerButtonModifier) { Text("Batal", maxLines = 1, softWrap = false) }
        } else {
            TextButton(onClick = onCancel, modifier = headerButtonModifier) { Text("Batal", maxLines = 1, softWrap = false) }
        }
        Text(
            // Batch 1.0.115: judul pendek (diapit Batal + Simpan; "Tambah Aturan" terpotong elipsis pada fontScale 1,15).
            text = if (existing == null) "Tambah" else "Edit",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        if (vcIsPhosphor()) {
            PhosphorButton(onClick = saveRule, modifier = headerButtonModifier, enabled = isValid) {
                Text("Simpan", maxLines = 1, softWrap = false)
            }
        } else {
            Button(onClick = saveRule, modifier = headerButtonModifier, enabled = isValid) {
                Text("Simpan", maxLines = 1, softWrap = false)
            }
        }
    }
    HistorySegmented(
        labels = listOf("Kondisi", "Aksi"),
        selectedIndex = pane,
        onSelect = { pane = it }
    )

    SheetPaneFade(pane) { shown ->
        if (shown == 0) {
            OutlinedTextField(
                value = label,
                onValueChange = { label = it.take(RULE_LABEL_MAX_CHARS) },
                label = { Text("Nama aturan") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            ExposedDropdownMenuBox(
                expanded = conditionMenuOpen,
                onExpandedChange = { conditionMenuOpen = it }
            ) {
                OutlinedTextField(
                    value = condition.label,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kondisi") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = conditionMenuOpen) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                DropdownMenu(
                    expanded = conditionMenuOpen,
                    onDismissRequest = { conditionMenuOpen = false }
                ) {
                    RuleCondition.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = { condition = option; conditionMenuOpen = false }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = valueText,
                onValueChange = { valueText = it },
                label = { Text("Nilai ambang (${condition.unit})") },
                singleLine = true,
                isError = valueText.isNotEmpty() && parsedValue == null,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Hanya saat charging")
                Switch(checked = requireCharging, onCheckedChange = { requireCharging = it })
            }
            // Fix (Batch 63): peringatan eksplisit untuk kombinasi kontradiktif yang jadi
            // root cause "alarm gak ke-trigger walaupun ambang batas terpenuhi" - baterai
            // lemah SAAT charging nyaris tidak pernah terjadi bersamaan.
            if (condition == RuleCondition.PERCENT_BELOW && requireCharging) {
                Text(
                    "⚠ Kombinasi ini nyaris tidak pernah terpenuhi: baterai jarang \"lemah\" " +
                        "SAAT sedang di-charge. Matikan switch di atas kalau aturan ini untuk " +
                        "peringatan baterai lemah biasa (tidak charging).",
                    style = MaterialTheme.typography.bodySmall,
                    color = VcAmber
                )
            }
        } else {
            ExposedDropdownMenuBox(
                expanded = actionMenuOpen,
                onExpandedChange = { actionMenuOpen = it }
            ) {
                OutlinedTextField(
                    value = action.label,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Aksi") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = actionMenuOpen) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                DropdownMenu(
                    expanded = actionMenuOpen,
                    onDismissRequest = { actionMenuOpen = false }
                ) {
                    RuleAction.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = { action = option; actionMenuOpen = false }
                        )
                    }
                }
            }

            if (action == RuleAction.ALARM) {
                RulesActionButton(
                    modifier = Modifier.fillMaxWidth(),
                    style = RulesButtonStyle.TEXT,
                    onClick = {
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            alarmSoundUri?.let { putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, it.toUri()) }
                        }
                        ringtonePickerLauncher.launch(intent)
                    }
                ) {
                    Text(
                        if (alarmSoundUri == null) "Pilih Nada Alarm (default sistem)"
                        else "Nada Alarm: ${alarmSoundTitle ?: "Custom"} ✓",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Batch 76: Text tanpa weight() diukur pakai lebar penuh Row duluan saat
                    // wrap 2 baris -> Switch kedorong keluar border kanan (screenshot user).
                    // weight(1f) reservasi sisa lebar buat Switch dulu, baru Text wrap sisanya.
                    Text("Ulangi terus sampai dimatikan manual", modifier = Modifier.weight(1f))
                    Switch(checked = alarmLoop, onCheckedChange = { alarmLoop = it })
                }
                Text("Hari Aktif")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    dayShortLabels().forEach { (value, dayLabel) ->
                        val selectedDay = activeDaySet.contains(value)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selectedDay) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable {
                                    activeDaySet =
                                        if (selectedDay) activeDaySet - value else activeDaySet + value
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                dayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selectedDay) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                // Batch 77: circle hari doang gak ada feedback rangkuman -> user bingung
                // status "beneran kesimpen" apa belum, apalagi kalau semua di-nonaktifin
                // (silently fallback ke semua hari pas save, tanpa user sadar).
                val dayNameMap = mapOf(
                    "1" to "Minggu", "2" to "Senin", "3" to "Selasa", "4" to "Rabu",
                    "5" to "Kamis", "6" to "Jumat", "7" to "Sabtu"
                )
                val daysSummary = when {
                    activeDaySet.size == 7 -> "Aktif setiap hari"
                    activeDaySet.isEmpty() -> "⚠️ Belum ada hari dipilih - otomatis di-set ke SEMUA hari saat disimpan"
                    else -> "Aktif: " + activeDaySet.sorted().joinToString(", ") { dayNameMap[it] ?: it }
                }
                Text(
                    daysSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (activeDaySet.isEmpty()) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Lebar minimum (dp) tombol Batal/Simpan di header editor: keduanya sama supaya judul tepat di tengah. */
private const val EDITOR_HEADER_BUTTON_DP = 104

/** Gaya cadangan tombol aksi aturan untuk tema non-Phosphor. */
internal enum class RulesButtonStyle { TONAL, DANGER_OUTLINED, TEXT }

/**
 * Tombol aksi di tab Aturan. Phosphor = `PhosphorButton` (crt-btn: ditekan = kedalaman 3D seketika, TANPA riak M3); tema lain = tombol M3
 * menurut [style] seperti sebelumnya.
 */
@Composable
internal fun RulesActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: RulesButtonStyle = RulesButtonStyle.TONAL,
    content: @Composable RowScope.() -> Unit
) {
    if (vcIsPhosphor()) {
        PhosphorButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
        return
    }
    when (style) {
        RulesButtonStyle.TONAL -> FilledTonalButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
        RulesButtonStyle.DANGER_OUTLINED -> OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            content = content
        )
        RulesButtonStyle.TEXT -> TextButton(onClick = onClick, modifier = modifier, enabled = enabled, content = content)
    }
}

/** Panjang maksimum nama aturan: cukup 2 baris judul di baris aturan (fontScale 1,15), jadi tidak pernah terpotong/elipsis. */
internal const val RULE_LABEL_MAX_CHARS = 32

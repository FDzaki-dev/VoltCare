package com.voltcare.app.ui.screens.debug

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.voltcare.app.ui.components.VcActionRow
import com.voltcare.app.ui.components.VcCard
import com.voltcare.app.ui.components.VcStatusChip
import com.voltcare.app.ui.theme.VcAmber
import com.voltcare.app.ui.theme.VcGreen
import com.voltcare.app.ui.theme.VcRed
import com.voltcare.app.util.DebugReportFormatter
import com.voltcare.app.util.DebugReportResult
import com.voltcare.app.util.DebugReporter
import com.voltcare.app.util.Severity
import com.voltcare.app.util.ShizukuManager
import kotlinx.coroutines.launch

/** Fase dialog Laporan Debug. State hidup di composable (tidak saveable): setelah rotasi kembali ke [Idle], berkas yang sudah tersimpan tetap ada. */
private sealed interface DebugPhase {
    data object Idle : DebugPhase
    data object Collecting : DebugPhase
    data class Done(val result: DebugReportResult) : DebugPhase
}

private const val MAX_FINDINGS_SHOWN = 5

/**
 * Batch 1.0.24: kartu "Laporan Debug (logcat)" di Dashboard. Satu ketukan = snapshot logcat (bukan streaming) + riwayat
 * proses + konteks izin, dianalisis otomatis, disimpan ke `Documents/VoltCare/logs/debug_*.txt`. Dialog menampilkan verdict,
 * temuan beserta saran, lalu tombol Bagikan berkas dan Salin ringkasan. Semua kerja berat di Dispatchers.IO/Default
 * (lihat [DebugReporter]); UI hanya memegang state.
 */
@Composable
fun DebugReportCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var dialogOpen by rememberSaveable { mutableStateOf(false) }
    var phase by remember { mutableStateOf<DebugPhase>(DebugPhase.Idle) }
    var notice by remember { mutableStateOf<String?>(null) }

    VcCard(modifier = Modifier.fillMaxWidth()) {
        VcActionRow(
            icon = Icons.Filled.BugReport,
            title = "Laporan Debug (logcat)",
            subtitle = "Snapshot log + riwayat proses + analisis otomatis, disimpan ke Documents/VoltCare/logs",
            onClick = { dialogOpen = true }
        )
    }

    if (!dialogOpen) return

    AlertDialog(
        onDismissRequest = { dialogOpen = false },
        title = { Text("Laporan Debug") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (val current = phase) {
                    DebugPhase.Idle -> {
                        Text(
                            "Mengambil SATU snapshot logcat (bukan streaming) milik VoltCare, riwayat penyebab proses berhenti, " +
                                "status izin/pembatasan baterai, lalu menganalisisnya. Hasil hanya disimpan lokal; tidak dikirim ke mana pun.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            if (ShizukuManager.hasPermission()) {
                                "Shizuku aktif: log sistem (penyebab app dimatikan) dan app-ops ikut dikumpulkan."
                            } else {
                                "Shizuku tidak aktif: log sistem dan app-ops dilewati (opsional)."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DebugPhase.Collecting -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                            Text("Mengumpulkan dan menganalisis log...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is DebugPhase.Done -> DoneContent(
                        result = current.result,
                        notice = notice,
                        onShare = {
                            val uri = current.result.uri
                            if (uri == null) {
                                notice = "Berkas tidak tersimpan; gunakan Salin ringkasan."
                            } else {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_SUBJECT, "VoltCare debug ${current.result.fileName.orEmpty()}")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                try {
                                    context.startActivity(
                                        Intent.createChooser(send, "Bagikan laporan debug").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                } catch (e: ActivityNotFoundException) {
                                    notice = "Tidak ada aplikasi untuk berbagi berkas."
                                }
                            }
                        },
                        onCopy = {
                            clipboard.setText(AnnotatedString(current.result.summaryText))
                            notice = "Ringkasan disalin."
                        }
                    )
                }
            }
        },
        confirmButton = {
            when (phase) {
                DebugPhase.Collecting -> TextButton(onClick = { dialogOpen = false }) { Text("Tutup") }
                else -> TextButton(
                    onClick = {
                        notice = null
                        phase = DebugPhase.Collecting
                        scope.launch {
                            val result = DebugReporter.generateAndSave(context)
                            phase = DebugPhase.Done(result)
                        }
                    }
                ) { Text(if (phase is DebugPhase.Done) "Ambil Ulang" else "Kumpulkan") }
            }
        },
        dismissButton = {
            if (phase != DebugPhase.Collecting) TextButton(onClick = { dialogOpen = false }) { Text("Tutup") }
        }
    )
}

@Composable
private fun DoneContent(
    result: DebugReportResult,
    notice: String?,
    onShare: () -> Unit,
    onCopy: () -> Unit
) {
    val (label, color) = when (result.verdict) {
        Severity.CRITICAL -> DebugReportFormatter.verdictLabel(result.verdict) to VcRed
        Severity.WARNING -> DebugReportFormatter.verdictLabel(result.verdict) to VcAmber
        else -> DebugReportFormatter.verdictLabel(result.verdict) to VcGreen
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        VcStatusChip(text = label, color = color)
        Text(
            "${result.findings.size} temuan - E=${result.errorLines} W=${result.warnLines} - ${result.processCount} proses",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    if (result.findings.isEmpty()) {
        Text(
            "Tidak ada pola masalah yang dikenal di jendela log ini (bukan jaminan bebas masalah).",
            style = MaterialTheme.typography.bodyMedium
        )
    }
    result.findings.take(MAX_FINDINGS_SHOWN).forEach { f ->
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("[${f.severity.label}] ${f.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(f.advice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (result.findings.size > MAX_FINDINGS_SHOWN) {
        Text("+${result.findings.size - MAX_FINDINGS_SHOWN} temuan lain di berkas.", style = MaterialTheme.typography.bodySmall)
    }
    Text(
        if (result.fileName != null) "Berkas: Documents/VoltCare/logs/${result.fileName}" else "Gagal menyimpan berkas: ${result.saveError.orEmpty()}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (!result.systemLogAvailable) {
        Text(
            "Log sistem tidak ikut (butuh Shizuku aktif).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f)) { Text("Bagikan berkas", maxLines = 1) }
        OutlinedButton(onClick = onCopy, modifier = Modifier.weight(1f)) { Text("Salin ringkasan", maxLines = 1) }
    }
    if (notice != null) {
        Text(notice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }
}

package com.voltcare.app.ui.screens.dashboard

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.voltcare.app.ui.components.VcCard
import com.voltcare.app.ui.components.VcDivider
import com.voltcare.app.ui.components.VcIconBadge
import com.voltcare.app.ui.components.VcStatusChip
import com.voltcare.app.ui.components.vcButtonShape
import com.voltcare.app.ui.theme.KleinPushButton
import com.voltcare.app.ui.theme.PhosphorButton
import com.voltcare.app.ui.theme.VcAmber
import com.voltcare.app.ui.theme.VcGreen
import com.voltcare.app.ui.theme.vcIsKlein
import com.voltcare.app.ui.theme.vcIsPhosphor
import com.voltcare.app.util.AutostartHelper
import com.voltcare.app.util.CrashLogger
import com.voltcare.app.util.HapticHelper
import com.voltcare.app.util.UsageStatsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Batch 1.0.143: kartu status izin non-intrusif di Dashboard. Ditaruh sebagai panel "Izin" di lembar bawah Dashboard
 * ([DashboardSheet]), BUKAN di layar utama: layar utama tanpa scroll dan anggaran tingginya sudah penuh. Murni informasi +
 * pintasan: TIDAK meminta izin sendiri dan tidak mengubah prompt sekali-seumur-data di `MainActivity` (alur alarm tak disentuh).
 *
 * Status dibaca ulang di setiap ON_RESUME (termasuk saat pertama tampil), jadi kembali dari halaman sistem langsung
 * menyegarkan kartu. Pembacaan dilakukan di `Dispatchers.IO` (panggilan binder ke sistem); sebelum selesai baris tampil tanpa
 * status supaya tinggi kartu tidak melompat. Izin PENTING (notifikasi, tanpa batasan baterai, alarm tepat waktu, layar penuh)
 * menentukan ringkasan; Jangan Ganggu dan Akses penggunaan opsional (Jangan Ganggu di sebagian ROM, mis. Transsion, tidak pernah
 * bisa diberikan ke app pihak ketiga, jadi tidak boleh menjadi "masalah").
 */
@Composable
internal fun PermissionStatusPane() {
    val context = LocalContext.current
    val items = remember { permissionItemsFor(Build.VERSION.SDK_INT) }
    var status by remember { mutableStateOf<Map<PermissionKey, Boolean>?>(null) }
    val scope = rememberCoroutineScope()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch {
            status = withContext(Dispatchers.IO) { readPermissionStatus(context, items) }
        }
    }
    val current = status
    val summary = if (current != null) summarizePermissions(items, current) else null
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val needsAttention = summary != null && !summary.allEssentialGranted

    VcCard(modifier = Modifier.fillMaxWidth(), accent = if (needsAttention) VcAmber else null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Status Izin",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (summary != null) {
                        "Izin penting: ${summary.essentialGranted} dari ${summary.essentialTotal} aktif"
                    } else {
                        "Memeriksa izin"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = muted
                )
            }
            if (summary != null) {
                VcStatusChip(
                    text = if (summary.allEssentialGranted) "Siap" else "Perlu diatur",
                    color = if (summary.allEssentialGranted) VcGreen else VcAmber
                )
            }
        }
        items.forEach { item ->
            VcDivider()
            PermissionRow(
                item = item,
                granted = current?.get(item.key),
                onFix = { openPermissionSettings(context, item.key) }
            )
        }
    }
}

/** Satu baris izin: lencana ikon + judul/keterangan, lalu slot kanan selebar tetap (chip "Aktif" atau tombol "Atur") agar semua baris simetris. */
@Composable
private fun PermissionRow(item: PermissionItem, granted: Boolean?, onFix: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val tint = permissionTintFor(granted, item.essential, muted)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PERM_ROW_MIN_DP.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VcIconBadge(icon = item.icon, tint = tint, size = 32.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = muted
            )
        }
        Box(
            modifier = Modifier.width(PERM_TRAILING_DP.dp),
            contentAlignment = Alignment.Center
        ) {
            when (granted) {
                true -> VcStatusChip(text = "Aktif", color = VcGreen)
                false -> PermissionFixButton(
                    onClick = onFix,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "Atur izin ${item.title}" }
                )
                null -> Unit
            }
        }
    }
}

/** Tinggi minimum baris izin (dp) dan lebar slot kanan (dp). */
private const val PERM_ROW_MIN_DP = 40
private const val PERM_TRAILING_DP = 96

/**
 * Tombol "Atur" per tema, pola sama ubin Aksi Cepat: Klein = tombol dorong, Phosphor = `.crt-btn`, lainnya = Button M3.
 * Getar ketukan tegas ([HapticHelper.tap]) dipasang di sini untuk Klein dan M3; PhosphorButton memicunya sendiri.
 */
@Composable
private fun PermissionFixButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val tapped: () -> Unit = {
        HapticHelper.tap(context)
        onClick()
    }
    if (vcIsKlein()) {
        KleinPushButton(onClick = tapped, modifier = modifier) {
            Text("Atur")
        }
    } else if (vcIsPhosphor()) {
        PhosphorButton(onClick = onClick, modifier = modifier) {
            Text("Atur")
        }
    } else {
        Button(
            onClick = tapped,
            modifier = modifier,
            shape = vcButtonShape(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
        ) {
            Text("Atur")
        }
    }
}

/** Kunci izin yang ditampilkan di kartu. */
internal enum class PermissionKey { NOTIFICATIONS, BATTERY, EXACT_ALARM, FULL_SCREEN, DND, USAGE }

/** Definisi satu baris izin. [essential] = ikut hitungan ringkasan "izin penting"; false = opsional. */
@Immutable
internal class PermissionItem(
    val key: PermissionKey,
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val essential: Boolean
)

/** Ringkasan izin PENTING: berapa yang aktif dari berapa. Izin opsional tidak dihitung. */
@Immutable
internal class PermissionSummary(val essentialTotal: Int, val essentialGranted: Int) {
    val allEssentialGranted: Boolean get() = essentialGranted == essentialTotal
}

/**
 * Murni (tanpa Compose/Context): daftar izin yang relevan untuk [sdk]. Alarm tepat waktu baru ada di API 31 (S), layar penuh yang
 * bisa dicabut di API 34; di bawahnya izin itu tidak berlaku dan barisnya tidak ditampilkan (minSdk 29).
 */
internal fun permissionItemsFor(sdk: Int): List<PermissionItem> = buildList {
    add(
        PermissionItem(
            PermissionKey.NOTIFICATIONS, Icons.Filled.Notifications,
            "Notifikasi", "Peringatan alarm dan status monitor", essential = true
        )
    )
    add(
        PermissionItem(
            PermissionKey.BATTERY, Icons.Filled.BatteryChargingFull,
            "Tanpa batasan baterai", "Cegah monitor dimatikan sistem", essential = true
        )
    )
    if (sdk >= Build.VERSION_CODES.S) {
        add(
            PermissionItem(
                PermissionKey.EXACT_ALARM, Icons.Filled.Alarm,
                "Alarm tepat waktu", "Pemeriksaan aturan tidak telat", essential = true
            )
        )
    }
    if (sdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        add(
            PermissionItem(
                PermissionKey.FULL_SCREEN, Icons.Filled.Fullscreen,
                "Alarm layar penuh", "Layar alarm muncul saat terkunci", essential = true
            )
        )
    }
    add(
        PermissionItem(
            PermissionKey.DND, Icons.Filled.DoNotDisturbOn,
            "Jangan Ganggu", "Alarm menembus mode senyap (opsional)", essential = false
        )
    )
    add(
        PermissionItem(
            PermissionKey.USAGE, Icons.Filled.BarChart,
            "Akses penggunaan", "Data pemakaian app di Penguras (opsional)", essential = false
        )
    )
}

/** Murni: hitung ringkasan izin PENTING dari [status] (kunci yang tak terbaca dianggap belum aktif). */
internal fun summarizePermissions(items: List<PermissionItem>, status: Map<PermissionKey, Boolean>): PermissionSummary {
    val essential = items.filter { it.essential }
    return PermissionSummary(
        essentialTotal = essential.size,
        essentialGranted = essential.count { status[it.key] == true }
    )
}

private fun readPermissionStatus(context: Context, items: List<PermissionItem>): Map<PermissionKey, Boolean> =
    items.associate { it.key to isPermissionGranted(context, it.key) }

/** Baca satu izin lewat API standar yang sama dengan prompt di `MainActivity`. Gagal baca = false (dicatat), bukan crash. */
private fun isPermissionGranted(context: Context, key: PermissionKey): Boolean = try {
    val notifications = context.getSystemService(NotificationManager::class.java)
    when (key) {
        PermissionKey.NOTIFICATIONS -> notifications?.areNotificationsEnabled() ?: false
        PermissionKey.BATTERY ->
            context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) ?: false
        PermissionKey.EXACT_ALARM -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() ?: false
        } else {
            true
        }
        PermissionKey.FULL_SCREEN -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            notifications?.canUseFullScreenIntent() ?: false
        } else {
            true
        }
        PermissionKey.DND -> notifications?.isNotificationPolicyAccessGranted ?: false
        PermissionKey.USAGE -> UsageStatsHelper.hasUsageAccessPermission(context)
    }
} catch (e: Throwable) {
    CrashLogger.logCaught(context.applicationContext, "PermissionStatusCard.read", e)
    false
}

/**
 * Buka halaman sistem untuk satu izin. Gagal/tak ada di ROM ini -> jatuh ke detail app standar (selalu ada).
 * `@SuppressLint("BatteryLife")` DISENGAJA, alasan sama `MainActivity.requestIgnoreBatteryOptimization`: VoltCare tidak
 * didistribusikan lewat Play dan monitor/alarm butuh pengecualian ini agar tidak dibunuh OEM.
 */
@SuppressLint("BatteryLife")
private fun openPermissionSettings(context: Context, key: PermissionKey) {
    val pkg = context.packageName
    try {
        when (key) {
            PermissionKey.NOTIFICATIONS -> context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
            )
            PermissionKey.BATTERY -> context.startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData("package:$pkg".toUri())
            )
            PermissionKey.EXACT_ALARM -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData("package:$pkg".toUri()))
            }
            PermissionKey.FULL_SCREEN -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                context.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).setData("package:$pkg".toUri()))
            }
            PermissionKey.DND -> context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            PermissionKey.USAGE -> UsageStatsHelper.openUsageAccessSettings(context)
        }
    } catch (e: Throwable) {
        CrashLogger.logCaught(context.applicationContext, "PermissionStatusCard.open", e)
        AutostartHelper.openAppDetailsSettings(context)
    }
}

/** Warna lencana ikon baris izin: hijau = aktif, kuning = penting tapi belum aktif, netral = opsional/belum diketahui. */
internal fun permissionTintFor(granted: Boolean?, essential: Boolean, muted: Color): Color = when {
    granted == true -> VcGreen
    granted == false && essential -> VcAmber
    else -> muted
}

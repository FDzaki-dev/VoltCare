package com.voltcare.app

import android.app.NotificationManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltcare.app.service.BatteryMonitorService
import com.voltcare.app.ui.components.SlideToDismiss
import com.voltcare.app.ui.components.SlideToDismissStyle
import com.voltcare.app.ui.theme.KleinPalette
import com.voltcare.app.ui.theme.KleinShapeKind
import com.voltcare.app.ui.theme.KleinShapes
import com.voltcare.app.ui.theme.KleinSlabTier
import com.voltcare.app.ui.theme.KleinTone
import com.voltcare.app.ui.theme.LocalReliefFamily
import com.voltcare.app.ui.theme.PhosphorDepth
import com.voltcare.app.ui.theme.PhosphorLamp
import com.voltcare.app.ui.theme.PhosphorShapes
import com.voltcare.app.ui.theme.PhosphorSpec
import com.voltcare.app.ui.theme.PhosphorTone
import com.voltcare.app.ui.theme.ReliefText
import com.voltcare.app.ui.theme.VoltCareTheme
import com.voltcare.app.ui.theme.kleinSlab
import com.voltcare.app.ui.theme.phosphorBadge
import com.voltcare.app.ui.theme.phosphorRule
import com.voltcare.app.ui.theme.phosphorScreen
import com.voltcare.app.ui.theme.vcIsCosmic
import com.voltcare.app.ui.theme.vcIsGlass
import com.voltcare.app.ui.theme.vcIsKlein
import com.voltcare.app.ui.theme.vcIsPhosphor
import com.voltcare.app.util.AlarmPlayer
import com.voltcare.app.util.AlarmTestTimer
import kotlin.math.roundToInt

/**
 * Pending Queue #43 (Batch 93): Activity dedicated "Alarm Berbunyi!" ala alarm clock bawaan
 * Android - dipicu via `NotificationCompat.setFullScreenIntent()` (lihat KDoc
 * `BatteryMonitorService.fireAlert()` / `AlarmCheckReceiver.postAlertNotification()`, keduanya
 * kirim PendingIntent ke Activity ini HANYA utk rule beraksi ALARM, bukan NOTIFY). Tampil DI
 * ATAS lockscreen (`showWhenLocked`/`turnScreenOn` di manifest - minSdk 29 project ini sudah >
 * API 27 minimum kedua atribut ini, jadi TIDAK perlu fallback `WindowManager.LayoutParams` versi
 * lama) TANPA ikut membuka kunci device - sengaja, beda dari tap notifikasi biasa (buka
 * MainActivity via alur unlock normal Android); layar ini murni "tampil di depan lockscreen",
 * persis pola app Jam/Alarm bawaan (alarm dering tetap kelihatan+bisa dimatikan walau device
 * masih terkunci, user tetap harus unlock manual sendiri kalau mau pakai HP setelahnya).
 *
 * `launchMode="singleTask"` (manifest) + [onNewIntent] di bawah: kalau rule ALARM lain fire SAAT
 * layar ini masih terbuka (mis. 2 rule berdekatan), instance yang SAMA di-reuse & konten
 * diperbarui ke rule terbaru - bukan numpuk beberapa AlarmActivity di back stack.
 *
 * Back-press SENGAJA di-no-op (lihat [OnBackPressedCallback] di bawah) - pola sama dgn notifikasi
 * `setOngoing(true)` sejak Batch 88: alarm cuma boleh hilang lewat tombol "Matikan Alarm" yang
 * eksplisit, bukan tidak sengaja ke-back saat device baru menyala.
 *
 * Batch 1.0.135: tombol "Matikan Alarm" DIGANTI kontrol geser ke samping ([SlideToDismiss]; sentuhan tak sengaja tidak mematikan
 * alarm, TalkBack tetap bisa lewat aksi klik semantik). Layar mengikuti tema aktif, FASE 1 = Phosphor CRT (layout terminal sendiri,
 * [PhosphorAlarmScreen]); tema lain masih memakai tata letak merah lama dengan kontrol geser bergaya token M3 ([DefaultAlarmScreen]),
 * redesign per tema menyusul SATU TEMA PER GILIRAN.
 *
 * Batch 1.0.136: FASE 2 = tema relief (Klein + varian Burgundy/Emerald/Monokrom, [ReliefAlarmScreen]): lempeng timbul berwash merah dengan
 * ornamen keluarga aktif, lencana bersudut potong, kontrol geser bergaya relief (jalur cekung, kenop timbul berekstrusi mengikuti bentuk
 * kenop). Klasik masih [DefaultAlarmScreen].
 *
 * Batch 1.0.137: (1) layar mengecil (skala [AlarmSize]); (2) akar "mental ke app setelah buka kunci": activity ini dulu berafinitas SAMA dgn app, jadi
 * `FLAG_ACTIVITY_NEW_TASK` menaruhnya DI ATAS task VoltCare yang sudah ada; begitu `finish()`, `MainActivity` di bawahnya tampil saat layar dibuka kunci.
 * Kini `taskAffinity=""` (manifest) = task sendiri + `finishAndRemoveTask()`.
 *
 * Batch 1.0.140: FASE 3 = tema Cosmic Orange ([CosmicAlarmScreen] di `CosmicAlarmScreen.kt`, berkas sendiri): lencana, orb oranye timbul
 * berdinding ember di tengah cincin orbit, panel kartu Cosmic, kontrol geser pil bergaya oranye; seluruhnya simetris, tanpa riak/ellipsis.
 *
 * Batch 1.0.141: FASE 4 = tema Glass Burgundy ([GlassAlarmScreen] di `GlassAlarmScreen.kt`, berkas sendiri): lencana, panel kaca (`glassPanel`) berisi
 * manik kaca berikon lonceng, kontrol geser pil rose berbibir kaca; simetris, tanpa riak/ellipsis. Hanya Klasik yang masih [DefaultAlarmScreen].
 *
 * Aksi "Matikan Alarm" di sini SENGAJA reuse persis `AlarmPlayer.stop(ruleId)` + cancel
 * notifikasi yang sama dgn `BatteryMonitorService.handleDismissAlarm()` - konsisten, bukan
 * implementasi kedua yang bisa drift beda perilaku dari tombol aksi di notifikasi.
 *
 * Sengaja TIDAK diubah/ditambah di batch ini: prompt izin `USE_FULL_SCREEN_INTENT` API 34
 * (`Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`) - pemanggil (`fireAlert()`/
 * `postAlertNotification()`) sudah fail-safe via `canUseFullScreenIntent()` (fallback diam-diam
 * ke notifikasi biasa kalau dicabut user), prompt eksplisit ala `requestDndAccessIfNeeded()`
 * sengaja ditunda ke Pending Queue terpisah biar batch ini tidak melebihi 3 file kode
 * (`MainActivity.kt` akan jadi file ke-4 kalau ditambah sekarang).
 */
class AlarmActivity : ComponentActivity() {

    private var ruleId by mutableLongStateOf(-1L)
    private var ruleLabel by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        // Wajib SEBELUM super.onCreate() (kontrak API showWhenLocked/turnScreenOn) - pola sama
        // dgn enableEdgeToEdge() di MainActivity.onCreate().
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        super.onCreate(savedInstanceState)

        readIntentExtras(intent)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Sengaja no-op - lihat KDoc class.
            }
        })

        setContent {
            VoltCareTheme {
                AlarmScreen(ruleLabel = ruleLabel, ruleId = ruleId, onDismiss = { dismissAlarm() })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntentExtras(intent)
    }

    private fun readIntentExtras(intent: Intent) {
        ruleId = intent.getLongExtra(BatteryMonitorService.EXTRA_RULE_ID, -1L)
        ruleLabel = intent.getStringExtra(BatteryMonitorService.EXTRA_RULE_LABEL)
            ?: getString(R.string.app_name)
    }

    private fun dismissAlarm() {
        try {
            AlarmPlayer.stop(applicationContext, ruleId)
            if (ruleId >= 0) {
                getSystemService(NotificationManager::class.java)
                    ?.cancel(ALERT_NOTIF_BASE_ID + ruleId.toInt())
            } else if (ruleId == AlarmTestTimer.TEST_RULE_ID) {
                // Batch 1.0.139: layar uji dimatikan -> notifikasi full-screen-intent timer uji ikut hilang.
                getSystemService(NotificationManager::class.java)?.cancel(AlarmTestTimer.NOTIF_ID)
            }
        } catch (e: Throwable) {
            // Fail-safe: gagal stop/cancel tidak boleh menjebak user di layar ini.
        } finally {
            // Batch 1.0.137: tutup SELURUH task alarm (task sendiri lewat taskAffinity kosong di manifest) supaya setelah buka kunci tidak mental ke VoltCare.
            finishAndRemoveTask()
        }
    }

    companion object {
        // Sengaja SAMA persis dgn ALERT_NOTIF_BASE_ID di BatteryMonitorService.kt/
        // AlarmCheckReceiver.kt (duplikasi kecil disengaja, pola sudah ada di 2 file itu) - ID
        // notifikasi identik per rule.id, wajib konsisten biar cancel() di sini benar sasaran.
        private const val ALERT_NOTIF_BASE_ID = 2000
    }
}

/** Pemilih layar per tema (Batch 1.0.135; relief Batch 1.0.136; Cosmic Orange Batch 1.0.140; Glass Burgundy Batch 1.0.141). Tema belum didesain ulang jatuh ke [DefaultAlarmScreen]. */
@Composable
private fun AlarmScreen(ruleLabel: String, ruleId: Long, onDismiss: () -> Unit) {
    if (vcIsPhosphor()) {
        PhosphorAlarmScreen(ruleLabel = ruleLabel, ruleId = ruleId, onDismiss = onDismiss)
    } else if (vcIsKlein()) {
        ReliefAlarmScreen(ruleLabel = ruleLabel, ruleId = ruleId, onDismiss = onDismiss)
    } else if (vcIsCosmic()) {
        CosmicAlarmScreen(ruleLabel = ruleLabel, ruleId = ruleId, onDismiss = onDismiss)
    } else if (vcIsGlass()) {
        GlassAlarmScreen(ruleLabel = ruleLabel, ruleId = ruleId, onDismiss = onDismiss)
    } else {
        DefaultAlarmScreen(ruleLabel = ruleLabel, ruleId = ruleId, onDismiss = onDismiss)
    }
}

internal const val ALARM_ACTION_DESCRIPTION = "Matikan alarm"

/**
 * Tata letak lama (tema Klasik, belum didesain ulang). Sengaja pakai token `error`/`onError`/`surface`/`onSurface`
 * (SEMUA eksplisit dipetakan + lolos verifikasi kontras WCAG AA sejak Batch 82 - lihat KDoc Theme.kt), BUKAN
 * `errorContainer`/`onErrorContainer` - dua token itu TIDAK dipetakan eksplisit di [VoltCareTheme] (fallback ke palet baseline M3
 * generik). Batch 1.0.135: hanya tombol yang berganti kontrol geser; warna kontrol = token yang sama dengan tombol lama
 * (jalur `surface`, kenop `error`).
 */
@Composable
private fun DefaultAlarmScreen(ruleLabel: String, ruleId: Long, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val style = remember(scheme) {
        SlideToDismissStyle(
            trackColor = scheme.surface,
            trackBorder = Color.Transparent,
            fillColor = scheme.error.copy(alpha = 0.30f),
            thumbColor = scheme.error,
            thumbActiveColor = scheme.error,
            thumbBorder = Color.Transparent,
            thumbActiveBorder = Color.Transparent,
            iconColor = scheme.onError,
            iconActiveColor = scheme.onError,
            labelColor = scheme.onSurface,
            labelStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
            trackShape = CircleShape,
            thumbShape = CircleShape
        )
    }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = scheme.error
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                modifier = Modifier.size(AlarmSize.ICON_DP.dp),
                tint = scheme.onError
            )
            Spacer(modifier = Modifier.height(AlarmSize.GAP_L_DP.dp))
            Text(
                text = "Alarm Berbunyi!",
                fontSize = AlarmSize.TITLE_SP.sp,
                fontWeight = FontWeight.Bold,
                color = scheme.onError,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(AlarmSize.GAP_S_DP.dp))
            Text(
                text = ruleLabel,
                fontSize = AlarmSize.RULE_SP.sp,
                color = scheme.onError,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(AlarmSize.GAP_XL_DP.dp))
            SlideToDismiss(
                label = "Geser untuk matikan alarm",
                actionDescription = ALARM_ACTION_DESCRIPTION,
                style = style,
                onDismiss = onDismiss,
                resetKey = ruleId
            )
        }
    }
}

/** RGB opak token Phosphor -> [Color] (token `Int` murni di `PhosphorCrt.kt`). */
private fun phosphorRgb(value: Int): Color = Color(0xFF000000.toInt() or value)

/**
 * Layar alarm tema Phosphor CRT (Batch 1.0.135, fase 1 redesign per tema). Kanvas (grid graticule + scanline + vignette)
 * digambar `PhosphorBackdrop` milik [VoltCareTheme], jadi layar ini TANPA `Surface` berwarna. Urutan: lencana `[ ALARM AKTIF ]`
 * berlampu merah berkedip (satu-satunya animasi: alpha lampu lewat `graphicsLayer`, tanpa rekomposisi), garis terminal putus-putus,
 * layar CRT cekung (`phosphorScreen`: salib graticule + tik tepi + scanline + vignette) berisi lonceng, judul merah berpendar
 * (glow hanya di atas BG_RECESSED = permukaan boleh-glow) dan nama aturan, lalu kontrol geser di dasar. Merah = bahaya (alarm),
 * hijau fosfor = aksi aman (kontrol geser). Tanpa blur/shader/riak; judul diizinkan membungkus (tanpa ellipsis).
 */
@Composable
private fun PhosphorAlarmScreen(ruleLabel: String, ruleId: Long, onDismiss: () -> Unit) {
    val danger = remember { phosphorRgb(PhosphorTone.ERROR) }
    val bright = remember { phosphorRgb(PhosphorTone.INK_BRIGHT) }
    val ink = remember { phosphorRgb(PhosphorTone.INK_PRIMARY) }
    val blink = rememberInfiniteTransition(label = "alarmLamp").animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(LAMP_BLINK_MS, easing = LinearEasing), RepeatMode.Reverse),
        label = "alarmLampAlpha"
    )
    val glowPx = with(LocalDensity.current) { PhosphorSpec.GLOW_TEXT_RADIUS_DP.dp.toPx() }
    val titleStyle = remember(glowPx) {
        TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = AlarmSize.TITLE_SP.sp,
            letterSpacing = 1.sp,
            textAlign = TextAlign.Center,
            shadow = Shadow(color = danger.copy(alpha = PhosphorTone.GLOW_ALPHA), offset = Offset.Zero, blurRadius = glowPx)
        )
    }
    val labelStyle = remember {
        TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = AlarmSize.CAPTION_SP.sp, letterSpacing = 0.5.sp)
    }
    val slideStyle = remember {
        SlideToDismissStyle(
            trackColor = phosphorRgb(PhosphorTone.BG_RECESSED),
            trackBorder = phosphorRgb(PhosphorTone.BORDER_STRONG),
            fillColor = phosphorRgb(PhosphorTone.PHOSPHOR_WASH),
            thumbColor = phosphorRgb(PhosphorTone.BG_ELEVATED),
            thumbActiveColor = phosphorRgb(PhosphorTone.PHOSPHOR_WASH),
            thumbBorder = phosphorRgb(PhosphorTone.BORDER_STRONG),
            thumbActiveBorder = phosphorRgb(PhosphorTone.ACCENT_PHOSPHOR),
            iconColor = phosphorRgb(PhosphorTone.INK_PRIMARY),
            iconActiveColor = phosphorRgb(PhosphorTone.INK_BRIGHT),
            labelColor = phosphorRgb(PhosphorTone.INK_PRIMARY),
            labelStyle = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 0.5.sp),
            trackShape = PhosphorShapes.Control,
            thumbShape = PhosphorShapes.Control,
            wallColor = phosphorRgb(PhosphorDepth.WALL_RGB),
            bevelLight = phosphorRgb(PhosphorSpec.BEVEL_LIGHT_RGB).copy(alpha = PhosphorSpec.BEVEL_LIGHT_ALPHA),
            bevelDark = phosphorRgb(PhosphorSpec.BEVEL_DARK_RGB).copy(alpha = PhosphorSpec.BEVEL_DARK_ALPHA)
        )
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.phosphorBadge(danger).padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PhosphorLamp(color = danger, modifier = Modifier.graphicsLayer { alpha = blink.value })
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "ALARM AKTIF", style = labelStyle, color = danger)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).phosphorRule())
        Spacer(modifier = Modifier.weight(1f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .phosphorScreen()
                .padding(horizontal = AlarmSize.PANEL_H_DP.dp, vertical = AlarmSize.PANEL_V_DP.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                modifier = Modifier.size(AlarmSize.ICON_DP.dp),
                tint = danger
            )
            Spacer(modifier = Modifier.height(AlarmSize.GAP_M_DP.dp))
            Text(text = "ALARM BERBUNYI!", style = titleStyle, color = danger)
            Spacer(modifier = Modifier.height(AlarmSize.GAP_S_DP.dp))
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).phosphorRule())
            Spacer(modifier = Modifier.height(AlarmSize.GAP_S_DP.dp))
            Text(text = "ATURAN", style = labelStyle, color = ink)
            Spacer(modifier = Modifier.height(AlarmSize.GAP_XS_DP.dp))
            Text(
                text = ruleLabel,
                style = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = AlarmSize.RULE_SP.sp),
                color = bright,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        SlideToDismiss(
            label = "GESER UNTUK MATIKAN",
            actionDescription = ALARM_ACTION_DESCRIPTION,
            style = slideStyle,
            onDismiss = onDismiss,
            resetKey = ruleId
        )
    }
}

/**
 * Skala ukuran layar alarm (Batch 1.0.137: layar sebelumnya terlalu besar/"jumbo": ikon 80-96 dp, judul 24-28 sp, bantalan panel 28-32 dp). Satu sumber
 * untuk ketiga tata letak (Phosphor, relief, bawaan) supaya proporsinya seragam; angka murni, dikunci tes di `AlarmEdgeTest`.
 */
internal object AlarmSize {
    const val ICON_DP = 48
    const val RELIEF_BLOCK_DP = 68
    const val RELIEF_ICON_DP = 40
    const val TITLE_SP = 18
    const val RULE_SP = 15
    const val CAPTION_SP = 12
    const val PANEL_H_DP = 16
    const val PANEL_V_DP = 22
    const val GAP_XS_DP = 4
    const val GAP_S_DP = 10
    const val GAP_M_DP = 14
    const val GAP_L_DP = 20
    const val GAP_XL_DP = 40
}

/** Periode kedip lampu merah lencana alarm (ms per setengah siklus). */
internal const val LAMP_BLINK_MS = 600

/** Angka murni layar alarm relief (diuji JVM di `AlarmEdgeTest`: kontras teks di atas wajah lempeng berwash merah). */
internal object ReliefAlarmSpec {
    /** Wash merah wajah lempeng = kekuatan wash kartu sorotan (sama dengan `kleinSlab`). */
    const val WASH_ALPHA = ReliefText.WASH

    /** Seed tetap ornamen lempeng: tampilan layar alarm sama setiap kali muncul. */
    const val SLAB_SEED = 0x5A17

    /** Kekuatan isian aksen jalur geser di belakang kenop. */
    const val FILL_ALPHA = 0.45f

    /** RGB opak wajah lempeng alarm = merah [KleinTone.ERROR] [WASH_ALPHA] di atas lempeng [raised] (RGB opak). */
    fun faceRgb(raised: Int): Int {
        var out = 0
        for (shift in intArrayOf(16, 8, 0)) {
            val fg = (KleinTone.ERROR shr shift) and 0xFF
            val bg = (raised shr shift) and 0xFF
            out = out or ((fg * WASH_ALPHA + bg * (1f - WASH_ALPHA)).roundToInt() shl shift)
        }
        return out
    }
}

/**
 * Layar alarm tema relief (Batch 1.0.136, fase 2 redesign per tema; Klein + Burgundy/Emerald/Monokrom lewat [LocalReliefFamily], jadi
 * satu tata letak berganti siluet/aksen/fondasi per keluarga). Kanvas (sumur, silang, motif) digambar `KleinBackdrop` milik [VoltCareTheme].
 * Urutan: lencana `ALARM AKTIF` bersudut potong dengan lampu persegi berkedip (satu-satunya animasi: alpha lewat `graphicsLayer`, tanpa
 * rekomposisi), garis pemisah, lempeng timbul berwash merah (`kleinSlab`: ekstrusi + bingkai aksen + ornamen keluarga) berisi blok lonceng,
 * judul Alabaster, batang merah, dan nama aturan, lalu kontrol geser di dasar: jalur cekung -Z, kenop timbul +Z berekstrusi aksen yang
 * habis saat digeser. Merah hanya untuk status bahaya (lampu, batang, wash); teks selalu Alabaster/Muted (kontras dikunci tes). Tanpa
 * blur/shader/riak; judul dan nama aturan boleh membungkus (tanpa ellipsis).
 */
@Composable
private fun ReliefAlarmScreen(ruleLabel: String, ruleId: Long, onDismiss: () -> Unit) {
    val family = LocalReliefFamily.current
    val foundation = family.foundation
    val alabaster = KleinPalette.Alabaster
    val muted = KleinPalette.Muted
    val danger = remember { KleinTone.color(KleinTone.ERROR) }
    val dangerBase = remember { KleinTone.color(KleinTone.ERROR_CONTAINER) }
    val onDanger = remember { KleinTone.color(KleinTone.ON_ERROR_CONTAINER) }
    val accent = remember(family) { KleinTone.color(family.accent.accent) }
    val accentRim = remember(family) { KleinTone.color(family.accent.rim) }
    val plate = remember(family) { KleinShapes.of(KleinShapeKind.PLATE, family.silhouette) }
    val card = remember(family) { KleinShapes.of(KleinShapeKind.CARD, family.silhouette) }
    val extrude = KleinSlabTier.HERO.extrudeDp.dp
    val blink = rememberInfiniteTransition(label = "alarmLamp").animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(LAMP_BLINK_MS, easing = LinearEasing), RepeatMode.Reverse),
        label = "alarmLampAlpha"
    )
    val slideStyle = remember(family) {
        SlideToDismissStyle(
            trackColor = KleinTone.color(foundation.recessed),
            trackBorder = KleinTone.color(foundation.rim),
            fillColor = accent.copy(alpha = ReliefAlarmSpec.FILL_ALPHA),
            thumbColor = accent,
            thumbActiveColor = KleinTone.color(family.hover),
            thumbBorder = accentRim,
            thumbActiveBorder = accentRim,
            iconColor = alabaster,
            iconActiveColor = alabaster,
            labelColor = alabaster,
            labelStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = AlarmSize.CAPTION_SP.sp, letterSpacing = 1.sp),
            trackShape = plate,
            thumbShape = plate,
            wallColor = KleinTone.color(family.accent.wall),
            bevelLight = accentRim,
            bevelDark = KleinTone.color(family.accent.wall)
        )
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .clip(plate)
                .background(dangerBase)
                .border(2.dp, danger, plate)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .graphicsLayer { alpha = blink.value }
                    .background(danger)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "ALARM AKTIF",
                style = TextStyle(fontWeight = FontWeight.Bold, fontSize = AlarmSize.CAPTION_SP.sp, letterSpacing = 1.5.sp),
                color = onDanger
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(KleinTone.color(foundation.rim)))
        Spacer(modifier = Modifier.weight(1f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .kleinSlab(danger, ReliefAlarmSpec.SLAB_SEED, family)
                .absolutePadding(right = extrude, bottom = extrude)
                .clip(card)
                .padding(horizontal = AlarmSize.PANEL_H_DP.dp, vertical = AlarmSize.PANEL_V_DP.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(AlarmSize.RELIEF_BLOCK_DP.dp)
                    .clip(plate)
                    .background(accent)
                    .border(2.dp, accentRim, plate),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.size(AlarmSize.RELIEF_ICON_DP.dp),
                    tint = alabaster
                )
            }
            Spacer(modifier = Modifier.height(AlarmSize.GAP_M_DP.dp))
            Text(
                text = "ALARM BERBUNYI!",
                style = TextStyle(fontWeight = FontWeight.Black, fontSize = AlarmSize.TITLE_SP.sp, letterSpacing = 1.sp, textAlign = TextAlign.Center),
                color = alabaster
            )
            Spacer(modifier = Modifier.height(AlarmSize.GAP_S_DP.dp))
            Box(modifier = Modifier.width(40.dp).height(3.dp).background(danger))
            Spacer(modifier = Modifier.height(AlarmSize.GAP_S_DP.dp))
            Text(
                text = "ATURAN",
                style = TextStyle(fontWeight = FontWeight.Bold, fontSize = AlarmSize.CAPTION_SP.sp, letterSpacing = 2.sp),
                color = muted
            )
            Spacer(modifier = Modifier.height(AlarmSize.GAP_XS_DP.dp))
            Text(
                text = ruleLabel,
                style = TextStyle(fontWeight = FontWeight.Bold, fontSize = AlarmSize.RULE_SP.sp, textAlign = TextAlign.Center),
                color = alabaster
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        SlideToDismiss(
            label = "GESER UNTUK MATIKAN",
            actionDescription = ALARM_ACTION_DESCRIPTION,
            style = slideStyle,
            onDismiss = onDismiss,
            resetKey = ruleId
        )
    }
}

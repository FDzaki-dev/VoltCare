package com.voltcare.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltcare.app.ui.components.SlideToDismiss
import com.voltcare.app.ui.components.SlideToDismissStyle

/**
 * Angka murni layar alarm Klasik (Batch 1.0.142, fase 5 redesign alarm per tema). Ukuran dalam dp; tak ada yang bergantung pada
 * lebar layar.
 */
internal object ClassicAlarmSpec {
    /** Garis tengah cakram lonceng, halo di belakangnya (konsentris), dan ikon di dalam cakram. */
    const val DISC_DP = 64
    const val HALO_DP = 92
    const val DISC_ICON_DP = 34

    /** Kekuatan halo merah (dikali kedipan 0,25-1) dan isian merah jalur geser di belakang kenop. */
    const val HALO_ALPHA = 0.20f
    const val FILL_ALPHA = 0.30f
}

private val ClassicBadgeTextStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = AlarmSize.CAPTION_SP.sp, letterSpacing = 1.5.sp)
private val ClassicTitleTextStyle = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = AlarmSize.TITLE_SP.sp,
    letterSpacing = 0.5.sp,
    textAlign = TextAlign.Center
)
private val ClassicCaptionTextStyle = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = AlarmSize.CAPTION_SP.sp, letterSpacing = 2.sp)
private val ClassicRuleTextStyle = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = AlarmSize.RULE_SP.sp, textAlign = TextAlign.Center)
private val ClassicSlideLabelStyle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

/**
 * Layar alarm tema Klasik (Batch 1.0.142; menggantikan tata letak merah polos lama). Bergaya iOS dan MENGIKUTI mode terang/gelap
 * sistem: semua warna dari `MaterialTheme.colorScheme` (latar `background`, panel `surface`, teks `onSurface`/`onSurfaceVariant`,
 * semuanya eksplisit dipetakan + lolos kontras WCAG AA sejak Batch 82; BUKAN `errorContainer`, yang tak dipetakan). Merah (`error`)
 * hanya untuk status bahaya (bingkai lencana, lampu, halo, cakram, batang, isian geser). Urutan, semuanya terpusat dan simetris:
 * lencana `ALARM AKTIF` (pil bergaris merah, lampu bulat berkedip = satu-satunya animasi, alpha lewat `graphicsLayer`, tanpa
 * rekomposisi), garis pemisah, panel `surface` bersudut besar berisi cakram lonceng merah di tengah halo konsentris, judul, batang
 * merah, dan nama aturan, lalu kontrol geser pil merah di dasar. Datar khas iOS (tanpa dinding ekstrusi), tanpa `remember`, tanpa
 * blur/shader/riak; nama aturan boleh membungkus (tanpa ellipsis).
 */
@Composable
internal fun ClassicAlarmScreen(ruleLabel: String, ruleId: Long, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val panelShape = MaterialTheme.shapes.large
    val blink = rememberInfiniteTransition(label = "alarmLamp").animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(LAMP_BLINK_MS, easing = LinearEasing), RepeatMode.Reverse),
        label = "alarmLampAlpha"
    )
    val slideStyle = SlideToDismissStyle(
        trackColor = scheme.surfaceVariant,
        trackBorder = scheme.outline,
        fillColor = scheme.error.copy(alpha = ClassicAlarmSpec.FILL_ALPHA),
        thumbColor = scheme.error,
        thumbActiveColor = scheme.error,
        thumbBorder = Color.Transparent,
        thumbActiveBorder = Color.Transparent,
        iconColor = scheme.onError,
        iconActiveColor = scheme.onError,
        labelColor = scheme.onSurface,
        labelStyle = ClassicSlideLabelStyle,
        trackShape = CircleShape,
        thumbShape = CircleShape
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .background(scheme.surface, CircleShape)
                .border(2.dp, scheme.error, CircleShape)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .graphicsLayer { alpha = blink.value }
                    .background(scheme.error, CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "ALARM AKTIF", style = ClassicBadgeTextStyle, color = scheme.onSurface)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(scheme.outline))
        Spacer(modifier = Modifier.weight(1f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.surface, panelShape)
                .border(1.dp, scheme.outline, panelShape)
                .padding(horizontal = AlarmSize.PANEL_H_DP.dp, vertical = AlarmSize.PANEL_V_DP.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.size(ClassicAlarmSpec.HALO_DP.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(ClassicAlarmSpec.HALO_DP.dp)
                        .graphicsLayer { alpha = blink.value }
                        .background(scheme.error.copy(alpha = ClassicAlarmSpec.HALO_ALPHA), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(ClassicAlarmSpec.DISC_DP.dp)
                        .background(scheme.error, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(ClassicAlarmSpec.DISC_ICON_DP.dp),
                        tint = scheme.onError
                    )
                }
            }
            Spacer(modifier = Modifier.height(AlarmSize.GAP_M_DP.dp))
            Text(text = "Alarm Berbunyi!", style = ClassicTitleTextStyle, color = scheme.onSurface)
            Spacer(modifier = Modifier.height(AlarmSize.GAP_S_DP.dp))
            Box(modifier = Modifier.width(40.dp).height(3.dp).background(scheme.error))
            Spacer(modifier = Modifier.height(AlarmSize.GAP_S_DP.dp))
            Text(text = "ATURAN", style = ClassicCaptionTextStyle, color = scheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(AlarmSize.GAP_XS_DP.dp))
            Text(text = ruleLabel, style = ClassicRuleTextStyle, color = scheme.onSurface)
        }
        Spacer(modifier = Modifier.weight(1f))
        SlideToDismiss(
            label = "Geser untuk matikan alarm",
            actionDescription = ALARM_ACTION_DESCRIPTION,
            style = slideStyle,
            onDismiss = onDismiss,
            resetKey = ruleId
        )
    }
}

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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltcare.app.ui.components.SlideToDismiss
import com.voltcare.app.ui.components.SlideToDismissStyle
import com.voltcare.app.ui.theme.CosmicColorScheme
import com.voltcare.app.ui.theme.CosmicPalette
import com.voltcare.app.ui.theme.cosmicPanel

/**
 * Angka murni layar alarm Cosmic Orange (Batch 1.0.140, fase 3 redesign alarm per tema). Semua ukuran dalam dp; tak ada yang
 * bergantung pada lebar layar, jadi tampilan sama di semua perangkat.
 */
internal object CosmicAlarmSpec {
    /** Garis tengah orb (muka) dan ikon di dalamnya. */
    const val ORB_DP = 60
    const val ORB_ICON_DP = 34

    /** Tebal dinding ekstrusi orb (kanan-bawah, sama arah dengan dinding kenop geser). */
    const val WALL_DP = 3

    /** Kotak persegi pemegang orb + cincin orbit; jari-jari cincin terluar harus < setengahnya. */
    const val FIELD_DP = 104
    const val INNER_RING_DP = 40
    const val OUTER_RING_DP = 50
    const val RING_STROKE_DP = 1.5f
    const val DOT_DP = 3f

    /** cos(45 derajat): titik orbit pada diagonal cincin terluar (dua titik berseberangan = simetris titik pusat). */
    const val DIAGONAL = 0.7071f
    const val INNER_RING_ALPHA = 0.55f
    const val OUTER_RING_ALPHA = 0.40f

    /** Kekuatan isian aksen jalur geser di belakang kenop dan garis tepi jalur. */
    const val FILL_ALPHA = 0.35f
    const val TRACK_BORDER_ALPHA = 0.60f
    const val BEVEL_LIGHT_ALPHA = 0.55f
    const val BEVEL_DARK_ALPHA = 0.80f
}

private val OrbBrush = Brush.linearGradient(listOf(CosmicPalette.OrangeSoft, CosmicPalette.Orange))
private val DividerBrush = Brush.horizontalGradient(listOf(Color.Transparent, CosmicPalette.OrangeSoft, Color.Transparent))

private val BadgeTextStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = AlarmSize.CAPTION_SP.sp, letterSpacing = 1.5.sp)
private val TitleTextStyle = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = AlarmSize.TITLE_SP.sp,
    letterSpacing = 1.sp,
    textAlign = TextAlign.Center
)
private val CaptionTextStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = AlarmSize.CAPTION_SP.sp, letterSpacing = 2.sp)
private val RuleTextStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = AlarmSize.RULE_SP.sp, textAlign = TextAlign.Center)

/** Gaya kontrol geser Cosmic: jalur indigo gelap berbingkai oranye, kenop oranye timbul (dinding ember) berbentuk pil. */
private val CosmicSlideStyle = SlideToDismissStyle(
    trackColor = CosmicColorScheme.surfaceContainerLow,
    trackBorder = CosmicPalette.Orange.copy(alpha = CosmicAlarmSpec.TRACK_BORDER_ALPHA),
    fillColor = CosmicPalette.Orange.copy(alpha = CosmicAlarmSpec.FILL_ALPHA),
    thumbColor = CosmicPalette.Orange,
    thumbActiveColor = CosmicPalette.OrangeSoft,
    thumbBorder = CosmicPalette.OrangeSoft,
    thumbActiveBorder = CosmicPalette.OrangeSoft,
    iconColor = CosmicPalette.OnOrange,
    iconActiveColor = CosmicPalette.OnOrange,
    labelColor = CosmicPalette.TextPrimary,
    labelStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.sp),
    trackShape = CircleShape,
    thumbShape = CircleShape,
    wallColor = CosmicPalette.Ember,
    bevelLight = CosmicPalette.OrangeSoft.copy(alpha = CosmicAlarmSpec.BEVEL_LIGHT_ALPHA),
    bevelDark = CosmicPalette.Ember.copy(alpha = CosmicAlarmSpec.BEVEL_DARK_ALPHA)
)

/**
 * Layar alarm tema Cosmic Orange (Batch 1.0.140). Langit bitmap digambar `CosmicBackdrop` milik `VoltCareTheme`, jadi layar ini
 * TANPA `Surface` berwarna. Urutan, semuanya terpusat dan simetris: lencana `ALARM AKTIF` (pil merah tua, lampu bulat berkedip
 * = satu-satunya animasi, alpha lewat `graphicsLayer`, tanpa rekomposisi), garis pemisah memudar di kedua ujung, panel kartu
 * Cosmic (`cosmicPanel`: tint indigo + rim hangat-dingin + wash merah tipis) berisi orb oranye timbul dengan dinding ekstrusi
 * ember, dua cincin orbit konsentris, judul, batang merah, dan nama aturan, lalu kontrol geser di dasar. Merah hanya untuk
 * status bahaya (lampu, bingkai lencana, batang, wash); teks selalu `TextPrimary`/`TextMuted` (kontras sudah dijaga anggaran
 * `CosmicReadability`). Seluruh gaya berupa konstanta tingkat-berkas (tanpa `remember`); tanpa blur/shader/riak; nama aturan
 * boleh membungkus (tanpa ellipsis). Sprite relief acak per kartu SENGAJA tidak dipakai: posisinya acak = tidak simetris.
 */
@Composable
internal fun CosmicAlarmScreen(ruleLabel: String, ruleId: Long, onDismiss: () -> Unit) {
    val blink = rememberInfiniteTransition(label = "alarmLamp").animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(LAMP_BLINK_MS, easing = LinearEasing), RepeatMode.Reverse),
        label = "alarmLampAlpha"
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .background(CosmicColorScheme.errorContainer, CircleShape)
                .border(2.dp, CosmicColorScheme.error, CircleShape)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .graphicsLayer { alpha = blink.value }
                    .background(CosmicColorScheme.error, CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "ALARM AKTIF", style = BadgeTextStyle, color = CosmicColorScheme.onErrorContainer)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(DividerBrush))
        Spacer(modifier = Modifier.weight(1f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .cosmicPanel(MaterialTheme.shapes.large, CosmicColorScheme.error)
                .padding(horizontal = AlarmSize.PANEL_H_DP.dp, vertical = AlarmSize.PANEL_V_DP.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OrbitOrb()
            Spacer(modifier = Modifier.height(AlarmSize.GAP_M_DP.dp))
            Text(text = "ALARM BERBUNYI!", style = TitleTextStyle, color = CosmicPalette.TextPrimary)
            Spacer(modifier = Modifier.height(AlarmSize.GAP_S_DP.dp))
            Box(modifier = Modifier.width(40.dp).height(3.dp).background(CosmicColorScheme.error))
            Spacer(modifier = Modifier.height(AlarmSize.GAP_S_DP.dp))
            Text(text = "ATURAN", style = CaptionTextStyle, color = CosmicPalette.TextMuted)
            Spacer(modifier = Modifier.height(AlarmSize.GAP_XS_DP.dp))
            Text(text = ruleLabel, style = RuleTextStyle, color = CosmicPalette.TextPrimary)
        }
        Spacer(modifier = Modifier.weight(1f))
        SlideToDismiss(
            label = "GESER UNTUK MATIKAN",
            actionDescription = ALARM_ACTION_DESCRIPTION,
            style = CosmicSlideStyle,
            onDismiss = onDismiss,
            resetKey = ruleId
        )
    }
}

/**
 * Orb lonceng oranye timbul di tengah dua cincin orbit. Muka orb tepat di tengah kotak; dinding ekstrusi ember menyembul ke
 * kanan-bawah (kotak tidak memotong anak), jadi ikon tetap sepusat dengan cincin.
 */
@Composable
private fun OrbitOrb() {
    Box(
        modifier = Modifier
            .size(CosmicAlarmSpec.FIELD_DP.dp)
            .drawBehind { drawOrbits() },
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.size(CosmicAlarmSpec.ORB_DP.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .offset(CosmicAlarmSpec.WALL_DP.dp, CosmicAlarmSpec.WALL_DP.dp)
                    .size(CosmicAlarmSpec.ORB_DP.dp)
                    .background(CosmicPalette.Ember, CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(CosmicAlarmSpec.ORB_DP.dp)
                    .background(OrbBrush, CircleShape)
                    .border(2.dp, CosmicPalette.OrangeSoft, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.size(CosmicAlarmSpec.ORB_ICON_DP.dp),
                    tint = CosmicPalette.OnOrange
                )
            }
        }
    }
}

/** Dua cincin konsentris (oranye lembut di dalam, cyan di luar) + dua titik orbit berseberangan pada diagonal cincin luar. */
private fun DrawScope.drawOrbits() {
    val stroke = Stroke(width = CosmicAlarmSpec.RING_STROKE_DP.dp.toPx())
    val outer = CosmicAlarmSpec.OUTER_RING_DP.dp.toPx()
    drawCircle(
        color = CosmicPalette.OrangeSoft.copy(alpha = CosmicAlarmSpec.INNER_RING_ALPHA),
        radius = CosmicAlarmSpec.INNER_RING_DP.dp.toPx(),
        center = center,
        style = stroke
    )
    drawCircle(
        color = CosmicPalette.Cyan.copy(alpha = CosmicAlarmSpec.OUTER_RING_ALPHA),
        radius = outer,
        center = center,
        style = stroke
    )
    val diagonal = outer * CosmicAlarmSpec.DIAGONAL
    val dot = CosmicAlarmSpec.DOT_DP.dp.toPx()
    drawCircle(color = CosmicPalette.Cyan, radius = dot, center = Offset(center.x - diagonal, center.y - diagonal))
    drawCircle(color = CosmicPalette.Orange, radius = dot, center = Offset(center.x + diagonal, center.y + diagonal))
}

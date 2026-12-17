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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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
import com.voltcare.app.ui.theme.GlassColorScheme
import com.voltcare.app.ui.theme.GlassPalette
import com.voltcare.app.ui.theme.glassPanel

/**
 * Angka murni layar alarm Glass Burgundy (Batch 1.0.141, fase 4 redesign alarm per tema). Ukuran dalam dp, sudut dalam derajat;
 * tak ada yang bergantung pada lebar layar.
 */
internal object GlassAlarmSpec {
    /** Garis tengah manik kaca (lingkaran) dan ikon di dalamnya. */
    const val BEAD_DP = 76
    const val BEAD_ICON_DP = 36

    /** Tebal cincin manik dan kilau lengkung di dalamnya. */
    const val RIM_STROKE_DP = 1.5f
    const val ARC_STROKE_DP = 1.6f

    /** Cincin terang berada di separuh kiri-atas (mulai 135 derajat, sapuan 180), cincin dingin di separuh seberangnya. */
    const val RIM_START_DEG = 135f
    const val RIM_SWEEP_DEG = 180f

    /** Kilau (kiri-atas) dan pantulan dingin (kanan-bawah) berseberangan tepat 180 derajat = simetris titik pusat. */
    const val HIGHLIGHT_START_DEG = 200f
    const val CAUSTIC_START_DEG = 20f
    const val ARC_SWEEP_DEG = 50f

    /** Jari-jari busur dalam = rasio dari jari-jari manik. */
    const val ARC_RATIO = 0.78f

    const val BEAD_FILL_ALPHA = 0.07f
    const val RIM_LIGHT_ALPHA = 0.60f
    const val RIM_COOL_ALPHA = 0.40f
    const val HIGHLIGHT_ALPHA = 0.65f
    const val CAUSTIC_ALPHA = 0.50f

    /** Kekuatan isian aksen jalur geser, garis tepi jalur (es), dan bibir bevel kenop. */
    const val FILL_ALPHA = 0.35f
    const val TRACK_BORDER_ALPHA = 0.40f
    const val THUMB_BORDER_ALPHA = 0.60f
    const val BEVEL_LIGHT_ALPHA = 0.45f
    const val BEVEL_DARK_ALPHA = 0.80f
    const val DIVIDER_ALPHA = 0.70f
}

private val GlassWhiteInk = Color(0xFFFFFFFF)
private val GlassDividerBrush = Brush.horizontalGradient(
    listOf(Color.Transparent, GlassPalette.Ice.copy(alpha = GlassAlarmSpec.DIVIDER_ALPHA), Color.Transparent)
)

private val GlassBadgeTextStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = AlarmSize.CAPTION_SP.sp, letterSpacing = 1.5.sp)
private val GlassTitleTextStyle = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = AlarmSize.TITLE_SP.sp,
    letterSpacing = 1.sp,
    textAlign = TextAlign.Center
)
private val GlassCaptionTextStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = AlarmSize.CAPTION_SP.sp, letterSpacing = 2.sp)
private val GlassRuleTextStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = AlarmSize.RULE_SP.sp, textAlign = TextAlign.Center)

/** Gaya kontrol geser Glass: jalur burgundy gelap berbingkai es, kenop pil rose timbul (dinding burgundy) berbibir kaca putih. */
private val GlassSlideStyle = SlideToDismissStyle(
    trackColor = GlassColorScheme.surfaceContainerLow,
    trackBorder = GlassPalette.Ice.copy(alpha = GlassAlarmSpec.TRACK_BORDER_ALPHA),
    fillColor = GlassPalette.Rose.copy(alpha = GlassAlarmSpec.FILL_ALPHA),
    thumbColor = GlassPalette.Rose,
    thumbActiveColor = GlassPalette.Ice,
    thumbBorder = GlassWhiteInk.copy(alpha = GlassAlarmSpec.THUMB_BORDER_ALPHA),
    thumbActiveBorder = GlassWhiteInk.copy(alpha = GlassAlarmSpec.THUMB_BORDER_ALPHA),
    iconColor = GlassPalette.OnRose,
    iconActiveColor = GlassPalette.OnRose,
    labelColor = GlassPalette.TextPrimary,
    labelStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.sp),
    trackShape = CircleShape,
    thumbShape = CircleShape,
    wallColor = GlassPalette.Burgundy,
    bevelLight = GlassWhiteInk.copy(alpha = GlassAlarmSpec.BEVEL_LIGHT_ALPHA),
    bevelDark = GlassColorScheme.surfaceContainerLowest.copy(alpha = GlassAlarmSpec.BEVEL_DARK_ALPHA)
)

/**
 * Layar alarm tema Glass Burgundy (Batch 1.0.141). Latar bitmap burgundy digambar `GlassBackdrop` milik `VoltCareTheme`, jadi
 * layar ini TANPA `Surface` berwarna. Urutan, semuanya terpusat dan simetris: lencana `ALARM AKTIF` (pil merah tua, lampu
 * bulat berkedip = satu-satunya animasi, alpha lewat `graphicsLayer`, tanpa rekomposisi), garis pemisah es memudar di kedua
 * ujung, panel kaca (`glassPanel`: tint pekat + kilau diagonal + tepi miring 3D + wash merah tipis) berisi manik kaca berikon
 * lonceng, judul, batang merah, dan nama aturan, lalu kontrol geser di dasar. Merah hanya untuk status bahaya (lampu, bingkai
 * lencana, ikon, batang, wash); teks selalu `TextPrimary`/`TextMuted` (kontras dijaga anggaran `GlassReadability`). Seluruh gaya
 * berupa konstanta tingkat-berkas (tanpa `remember`); tanpa blur/shader/riak; nama aturan boleh membungkus (tanpa ellipsis).
 * Manik acak per kartu (`glassBead`) SENGAJA tidak dipakai: posisinya acak = tidak simetris.
 */
@Composable
internal fun GlassAlarmScreen(ruleLabel: String, ruleId: Long, onDismiss: () -> Unit) {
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
                .background(GlassColorScheme.errorContainer, CircleShape)
                .border(2.dp, GlassColorScheme.error, CircleShape)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .graphicsLayer { alpha = blink.value }
                    .background(GlassColorScheme.error, CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "ALARM AKTIF", style = GlassBadgeTextStyle, color = GlassColorScheme.onErrorContainer)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(GlassDividerBrush))
        Spacer(modifier = Modifier.weight(1f))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassPanel(MaterialTheme.shapes.large, GlassColorScheme.error)
                .padding(horizontal = AlarmSize.PANEL_H_DP.dp, vertical = AlarmSize.PANEL_V_DP.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GlassBead()
            Spacer(modifier = Modifier.height(AlarmSize.GAP_M_DP.dp))
            Text(text = "ALARM BERBUNYI!", style = GlassTitleTextStyle, color = GlassPalette.TextPrimary)
            Spacer(modifier = Modifier.height(AlarmSize.GAP_S_DP.dp))
            Box(modifier = Modifier.width(40.dp).height(3.dp).background(GlassColorScheme.error))
            Spacer(modifier = Modifier.height(AlarmSize.GAP_S_DP.dp))
            Text(text = "ATURAN", style = GlassCaptionTextStyle, color = GlassPalette.TextMuted)
            Spacer(modifier = Modifier.height(AlarmSize.GAP_XS_DP.dp))
            Text(text = ruleLabel, style = GlassRuleTextStyle, color = GlassPalette.TextPrimary)
        }
        Spacer(modifier = Modifier.weight(1f))
        SlideToDismiss(
            label = "GESER UNTUK MATIKAN",
            actionDescription = ALARM_ACTION_DESCRIPTION,
            style = GlassSlideStyle,
            onDismiss = onDismiss,
            resetKey = ruleId
        )
    }
}

/** Manik kaca di tengah panel: lingkaran translusen berikon lonceng merah, cincin terang kiri-atas + dingin kanan-bawah, dua kilau lengkung berseberangan. */
@Composable
private fun GlassBead() {
    Box(
        modifier = Modifier
            .size(GlassAlarmSpec.BEAD_DP.dp)
            .drawBehind { drawBead() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.NotificationsActive,
            contentDescription = null,
            modifier = Modifier.size(GlassAlarmSpec.BEAD_ICON_DP.dp),
            tint = GlassColorScheme.error
        )
    }
}

/**
 * Isi tipis + cincin dua warna (terang di separuh kiri-atas, es di separuh seberangnya) + dua busur kilau yang berseberangan 180
 * derajat (kilau putih kiri-atas, pantulan es kanan-bawah). Hanya warna datar; tanpa brush/shader.
 */
private fun DrawScope.drawBead() {
    val radius = size.minDimension / 2f
    val rimStroke = Stroke(width = GlassAlarmSpec.RIM_STROKE_DP.dp.toPx())
    val arcStroke = Stroke(width = GlassAlarmSpec.ARC_STROKE_DP.dp.toPx(), cap = StrokeCap.Round)
    drawCircle(color = GlassWhiteInk.copy(alpha = GlassAlarmSpec.BEAD_FILL_ALPHA), radius = radius, center = center)
    val rimInset = rimStroke.width / 2f
    val rimBox = Size(2f * (radius - rimInset), 2f * (radius - rimInset))
    val rimTopLeft = Offset(center.x - radius + rimInset, center.y - radius + rimInset)
    drawArc(
        color = GlassWhiteInk.copy(alpha = GlassAlarmSpec.RIM_LIGHT_ALPHA),
        startAngle = GlassAlarmSpec.RIM_START_DEG,
        sweepAngle = GlassAlarmSpec.RIM_SWEEP_DEG,
        useCenter = false,
        topLeft = rimTopLeft,
        size = rimBox,
        style = rimStroke
    )
    drawArc(
        color = GlassPalette.Ice.copy(alpha = GlassAlarmSpec.RIM_COOL_ALPHA),
        startAngle = GlassAlarmSpec.RIM_START_DEG + GlassAlarmSpec.RIM_SWEEP_DEG,
        sweepAngle = GlassAlarmSpec.RIM_SWEEP_DEG,
        useCenter = false,
        topLeft = rimTopLeft,
        size = rimBox,
        style = rimStroke
    )
    val inner = radius * GlassAlarmSpec.ARC_RATIO
    val innerBox = Size(2f * inner, 2f * inner)
    val innerTopLeft = Offset(center.x - inner, center.y - inner)
    drawArc(
        color = GlassWhiteInk.copy(alpha = GlassAlarmSpec.HIGHLIGHT_ALPHA),
        startAngle = GlassAlarmSpec.HIGHLIGHT_START_DEG,
        sweepAngle = GlassAlarmSpec.ARC_SWEEP_DEG,
        useCenter = false,
        topLeft = innerTopLeft,
        size = innerBox,
        style = arcStroke
    )
    drawArc(
        color = GlassPalette.Ice.copy(alpha = GlassAlarmSpec.CAUSTIC_ALPHA),
        startAngle = GlassAlarmSpec.CAUSTIC_START_DEG,
        sweepAngle = GlassAlarmSpec.ARC_SWEEP_DEG,
        useCenter = false,
        topLeft = innerTopLeft,
        size = innerBox,
        style = arcStroke
    )
}

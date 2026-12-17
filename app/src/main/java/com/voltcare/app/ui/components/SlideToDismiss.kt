package com.voltcare.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.voltcare.app.util.HapticHelper
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Batch 1.0.135: matematika murni kontrol geser-untuk-matikan (diuji JVM di `AlarmEdgeTest`). Posisi kenop dalam piksel,
 * `0` = diam di kiri, `travel` = ujung kanan. Aksi hanya sah bila kenop sampai [COMPLETE_FRACTION] jalur, supaya sentuhan
 * tak sengaja (saku/layar terkunci) tidak mematikan alarm.
 */
internal object SlideDismissMath {
    const val COMPLETE_FRACTION = 0.85f

    /** Jarak geser efektif: lebar jalur dikurangi kenop dan dua inset; tak pernah negatif. */
    fun travel(trackPx: Float, thumbPx: Float, insetPx: Float): Float = (trackPx - thumbPx - 2f * insetPx).coerceAtLeast(0f)

    /** Posisi dijepit ke [0, travel]. */
    fun clamp(offsetPx: Float, travelPx: Float): Float = offsetPx.coerceIn(0f, travelPx.coerceAtLeast(0f))

    /** Pecahan 0..1; jalur belum terukur (travel <= 0) = 0. */
    fun fraction(offsetPx: Float, travelPx: Float): Float = if (travelPx <= 0f) 0f else (offsetPx / travelPx).coerceIn(0f, 1f)

    /** True bila geseran sudah cukup jauh untuk dianggap sengaja. Jalur belum terukur = tidak pernah. */
    fun completes(offsetPx: Float, travelPx: Float): Boolean = travelPx > 0f && fraction(offsetPx, travelPx) >= COMPLETE_FRACTION
}

/**
 * Gaya kontrol geser per tema. Mekanik (geser, kembali, selesai) SATU untuk semua tema; hanya warna/bentuk/ekstrusi yang
 * berbeda. [wallColor] != null = kenop timbul 3D (dinding ekstrusi di kanan-bawah yang HABIS saat kenop ditekan/digeser,
 * sama perilaku `ReliefPush`); [bevelLight]/[bevelDark] != null = bibir bevel timbul (terbalik saat aktif).
 */
@Immutable
internal class SlideToDismissStyle(
    val trackColor: Color,
    val trackBorder: Color,
    val fillColor: Color,
    val thumbColor: Color,
    val thumbActiveColor: Color,
    val thumbBorder: Color,
    val thumbActiveBorder: Color,
    val iconColor: Color,
    val iconActiveColor: Color,
    val labelColor: Color,
    val labelStyle: TextStyle,
    val trackShape: Shape,
    val thumbShape: Shape,
    val wallColor: Color? = null,
    val bevelLight: Color? = null,
    val bevelDark: Color? = null
)

private val TRACK_HEIGHT = 64.dp
private val INSET = 5.dp
private val THUMB_WIDTH = 76.dp
private val EXTRUDE = 3.dp
private val BEVEL = 1.5.dp
private const val SETTLE_MS = 140
private const val PULSE_MS = 900
private const val PULSE_MIN_ALPHA = 0.55f

/**
 * Kontrol "geser ke samping untuk matikan" (pengganti tombol Matikan Alarm). Kenop ditarik ke kanan; lepas sebelum
 * [SlideDismissMath.COMPLETE_FRACTION] = kembali ke kiri (pegas); lepas sesudahnya = kenop meluncur ke ujung, getar tegas
 * ([HapticHelper.tap]), lalu [onDismiss] dipanggil SEKALI. Isi dirender di draw-phase (pecahan geser dibaca di lambda gambar/
 * layout), jadi menggeser tidak merekomposisi layar. Aksesibilitas: jalur memiliki aksi klik semantik (TalkBack: ketuk dua
 * kali = matikan) karena geser saja tidak terjangkau pengguna pembaca layar. [resetKey] mereset kontrol (mis. id aturan baru
 * pada `onNewIntent`).
 */
@Composable
internal fun SlideToDismiss(
    label: String,
    actionDescription: String,
    style: SlideToDismissStyle,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    resetKey: Any? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val slide = remember(resetKey) { Animatable(0f) }
    var trackPx by remember(resetKey) { mutableIntStateOf(0) }
    var dragging by remember(resetKey) { mutableStateOf(false) }
    var done by remember(resetKey) { mutableStateOf(false) }

    val thumbPx = with(density) { THUMB_WIDTH.toPx() }
    val insetPx = with(density) { INSET.toPx() }
    val travel = SlideDismissMath.travel(trackPx.toFloat(), thumbPx, insetPx)

    fun complete() {
        if (done || travel <= 0f) return
        done = true
        dragging = false
        HapticHelper.tap(context)
        scope.launch {
            slide.animateTo(travel, tween(SETTLE_MS, easing = LinearEasing))
            onDismiss()
        }
    }

    // Ajakan geser: label berdenyut pelan selama belum disentuh (alpha lewat graphicsLayer: tanpa rekomposisi).
    val pulse = rememberInfiniteTransition(label = "slideHint").animateFloat(
        initialValue = 1f,
        targetValue = PULSE_MIN_ALPHA,
        animationSpec = infiniteRepeatable(tween(PULSE_MS, easing = LinearEasing), RepeatMode.Reverse),
        label = "slideHintAlpha"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(TRACK_HEIGHT)
            .clip(style.trackShape)
            .background(style.trackColor)
            .border(1.dp, style.trackBorder, style.trackShape)
            .onSizeChanged { trackPx = it.width }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = actionDescription
                onClick(label = actionDescription) {
                    complete()
                    true
                }
            }
            .pointerInput(resetKey, travel) {
                detectHorizontalDragGestures(
                    onDragStart = { if (!done) dragging = true },
                    onDragEnd = {
                        dragging = false
                        if (!done) {
                            if (SlideDismissMath.completes(slide.value, travel)) {
                                complete()
                            } else {
                                scope.launch { slide.animateTo(0f, spring(stiffness = 600f)) }
                            }
                        }
                    },
                    onDragCancel = {
                        dragging = false
                        if (!done) scope.launch { slide.animateTo(0f, spring(stiffness = 600f)) }
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        if (!done) scope.launch { slide.snapTo(SlideDismissMath.clamp(slide.value + amount, travel)) }
                    }
                )
            }
    ) {
        // Isian jalur di belakang kenop: lebar mengikuti posisi kenop (dibaca di fase gambar).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val reach = slide.value + thumbPx + insetPx
                    drawRect(style.fillColor, Offset.Zero, Size(reach.coerceAtMost(size.width), size.height))
                }
        )
        // Label di tengah area di kanan kenop (diam); memudar saat kenop bergeser, berdenyut saat belum disentuh.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = THUMB_WIDTH + INSET, end = INSET)
                .graphicsLayer {
                    val faded = 1f - SlideDismissMath.fraction(slide.value, travel) * 1.4f
                    alpha = (faded * (if (dragging) 1f else pulse.value)).coerceIn(0f, 1f)
                },
            contentAlignment = Alignment.Center
        ) {
            Text(text = label, style = style.labelStyle, color = style.labelColor, textAlign = TextAlign.Center)
        }
        SlideThumb(
            style = style,
            active = dragging || done,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = INSET)
                .offset { IntOffset(slide.value.roundToInt(), 0) }
        )
    }
}

/** Kenop geser: wajah (+ bevel) dan, bila [SlideToDismissStyle.wallColor] ada, dinding ekstrusi yang habis saat [active]. */
@Composable
private fun SlideThumb(style: SlideToDismissStyle, active: Boolean, modifier: Modifier) {
    val height = TRACK_HEIGHT - INSET * 2
    val wall = style.wallColor
    val shift: Dp = if (active && wall != null) EXTRUDE else 0.dp
    Box(
        modifier = modifier
            .size(width = THUMB_WIDTH, height = height)
            .drawBehind {
                if (wall != null && !active) {
                    // Dinding ekstrusi mengikuti bentuk kenop (Batch 1.0.136: kenop bersudut potong tidak lagi menyisakan sudut persegi).
                    val e = EXTRUDE.toPx()
                    val outline = style.thumbShape.createOutline(size, layoutDirection, this)
                    translate(e, e) { drawOutline(outline, wall) }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(x = shift, y = shift)
                .clip(style.thumbShape)
                .background(if (active) style.thumbActiveColor else style.thumbColor)
                .drawBehind {
                    val light = style.bevelLight
                    val dark = style.bevelDark
                    if (light != null && dark != null) {
                        val d = BEVEL.toPx()
                        val top = if (active) dark else light
                        val bottom = if (active) light else dark
                        drawRect(top, Offset.Zero, Size(size.width, d))
                        drawRect(top, Offset.Zero, Size(d, size.height))
                        drawRect(bottom, Offset(0f, size.height - d), Size(size.width, d))
                        drawRect(bottom, Offset(size.width - d, 0f), Size(d, size.height))
                    }
                }
                .border(1.dp, if (active) style.thumbActiveBorder else style.thumbBorder, style.thumbShape),
            contentAlignment = Alignment.Center
        ) {
            val tint = if (active) style.iconActiveColor else style.iconColor
            Row(modifier = Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = tint.copy(alpha = 0.6f), modifier = Modifier.size(26.dp).offset(x = (-14).dp))
            }
        }
    }
}

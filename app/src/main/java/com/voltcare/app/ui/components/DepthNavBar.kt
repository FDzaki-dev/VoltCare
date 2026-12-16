package com.voltcare.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voltcare.app.ui.theme.KleinTone
import com.voltcare.app.ui.theme.LocalReliefFamily
import com.voltcare.app.ui.theme.PhosphorPalette
import com.voltcare.app.ui.theme.ReliefFamilies
import com.voltcare.app.ui.theme.ReliefFamily
import com.voltcare.app.ui.theme.ReliefText
import com.voltcare.app.ui.theme.drawKleinNavWell
import com.voltcare.app.ui.theme.drawPhosphorNavWell
import com.voltcare.app.ui.theme.kleinNavBody
import com.voltcare.app.ui.theme.phosphorNavBody
import com.voltcare.app.ui.theme.vcIsCosmic
import com.voltcare.app.ui.theme.vcIsGlass
import com.voltcare.app.ui.theme.vcIsKlein
import com.voltcare.app.ui.theme.vcIsPhosphor
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Satu tab pada [DepthNavBar]. Ikon dekoratif; nama tab dibaca sekali lewat semantics item. */
data class DepthNavItem(val label: String, val icon: ImageVector)

/**
 * Batch 1.0.26: perhitungan geometri murni (tanpa Compose/Android) untuk [DepthNavBar] - diuji di `DepthNavMathTest`.
 * Semua koordinat = piksel lokal bar; tab selebar `width / count`.
 */
internal object DepthNavMath {
    fun tabCenter(index: Int, count: Int, width: Float): Float = width * (index + 0.5f) / count

    /** Tab di bawah jari pada [x]; jari di luar bar tetap dijepit ke tab terluar. */
    fun hoveredIndex(x: Float, count: Int, width: Float): Int {
        if (count <= 0 || width <= 0f) return 0
        return (x / (width / count)).toInt().coerceIn(0, count - 1)
    }

    /** Tepi kiri/kanan sumur untuk tab [index]; [inset] = jarak sumur dari batas tab di tiap sisi. */
    fun wellEdges(index: Int, count: Int, width: Float, inset: Float): Pair<Float, Float> {
        val tabWidth = width / count
        val left = tabWidth * index + inset
        return left to (left + tabWidth - 2f * inset)
    }

    /** Bobot warna aktif tab [index] (0..1): 1 saat pusat sumur tepat di tab itu, 0 saat sejauh satu tab atau lebih. */
    fun labelWeight(wellCenter: Float, index: Int, count: Int, width: Float): Float {
        val tabWidth = width / count
        return (1f - abs(wellCenter - tabCenter(index, count, width)) / tabWidth).coerceIn(0f, 1f)
    }
}

/** Palet bar. [SlateNavColors] = hasil sampling video referensi (Batch 1.0.26); [GlassNavColors] = tema Glass Burgundy (Batch 1.0.29). */
private class DepthNavColors(
    val bodyStart: Color,
    val bodyEnd: Color,
    val rimDark: Color,
    val rimLight: Color,
    val wellTop: Color,
    val wellBottom: Color,
    val wellShadow: Color,
    val wellRing: Color,
    val wellLip: Color,
    val idle: Color,
    val active: Color
)

private val SlateNavColors = DepthNavColors(
    bodyStart = Color(0xFF3E4045),
    bodyEnd = Color(0xFF30363B),
    rimDark = Color(0xFF2A2C2F),
    rimLight = Color(0xFF6A6968),
    wellTop = Color(0xFF191B1F),
    wellBottom = Color(0xFF1C2024),
    wellShadow = Color(0xFF040608),
    wellRing = Color(0xFF0B0D10),
    wellLip = Color(0xFF3A4249),
    idle = Color(0xFFC9C5B8),
    active = Color(0xFF72CBEA)
)

private val GlassNavColors = DepthNavColors(
    bodyStart = Color(0xEB3A0F26),
    bodyEnd = Color(0xEB241033),
    rimDark = Color(0xFF2A0A1C),
    rimLight = Color(0xFF8FCFEA),
    wellTop = Color(0xFF12040C),
    wellBottom = Color(0xFF1A0714),
    wellShadow = Color(0xFF040104),
    wellRing = Color(0xFF0A0208),
    wellLip = Color(0xFF5FB0D0),
    idle = Color(0xFFE6CBD6),
    active = Color(0xFF7FD6F0)
)

// Batch 1.0.58: Cosmic Orange = badan indigo translusen, rim oranye hangat, sumur indigo gelap dengan bibir cyan, tab aktif oranye.
private val CosmicNavColors = DepthNavColors(
    bodyStart = Color(0xEB1A1440),
    bodyEnd = Color(0xEB0F1C3A),
    rimDark = Color(0xFF0B0A22),
    rimLight = Color(0xFFFF9A4D),
    wellTop = Color(0xFF080620),
    wellBottom = Color(0xFF0C0A28),
    wellShadow = Color(0xFF030215),
    wellRing = Color(0xFF05041A),
    wellLip = Color(0xFF4FB8D8),
    idle = Color(0xFFD4CFE6),
    active = Color(0xFFFF8A3D)
)

// Batch 1.0.79 (panduan v5 Calm Dark): badan Elevated Graphite (digambar `kleinNavBody`), tab diam Muted Steel, tab aktif Alabaster Mist di atas sumur Klein kalem.
private val KleinNavColors = DepthNavColors(
    bodyStart = Color(0xFF1B212E),
    bodyEnd = Color(0xFF1B212E),
    rimDark = Color(0xFF05070B),
    rimLight = Color(0xFF3B465C),
    wellTop = Color(0xFF1B3B96),
    wellBottom = Color(0xFF1B3B96),
    wellShadow = Color(0xFF0E2059),
    wellRing = Color(0xFF0C1B4D),
    wellLip = Color(0xFF4C72D6),
    idle = Color(0xFF94A3B8),
    active = Color(0xFFCBD5E1)
)

// Batch 1.0.91 (tema Phosphor CRT): badan/sumur digambar `phosphorNavBody`/`drawPhosphorNavWell`; yang dibaca di sini hanya warna tab (diam = tinta fosfor >= 7,5:1, aktif = tinta terang di atas sumur cekung).
private val PhosphorNavColors = DepthNavColors(
    bodyStart = PhosphorPalette.Elevated,
    bodyEnd = PhosphorPalette.Elevated,
    rimDark = PhosphorPalette.Recessed,
    rimLight = PhosphorPalette.BorderStrong,
    wellTop = PhosphorPalette.Recessed,
    wellBottom = PhosphorPalette.Recessed,
    wellShadow = PhosphorPalette.Recessed,
    wellRing = PhosphorPalette.BorderStrong,
    wellLip = PhosphorPalette.Phosphor,
    idle = PhosphorPalette.InkPrimary,
    active = PhosphorPalette.InkBright
)

/**
 * Batch 1.0.85: palet navbar tiap keluarga relief dari fondasi + slot aksennya (badan = lempeng timbul keluarga, rim = bibir/rongga keluarga, sumur = aksen
 * keluarga). Klein memakai [KleinNavColors] persis seperti sebelumnya.
 */
private fun reliefNavColors(family: ReliefFamily): DepthNavColors {
    if (family === ReliefFamilies.KLEIN) return KleinNavColors
    val f = family.foundation
    val body = KleinTone.color(f.raised)
    val well = KleinTone.color(family.accent.accent)
    return DepthNavColors(
        bodyStart = body,
        bodyEnd = body,
        rimDark = KleinTone.color(f.cavity),
        rimLight = KleinTone.color(f.bevelLight),
        wellTop = well,
        wellBottom = well,
        wellShadow = KleinTone.color(family.inset),
        wellRing = KleinTone.color(family.border),
        wellLip = KleinTone.color(family.accent.rim),
        idle = KleinTone.color(ReliefText.MUTED),
        active = KleinTone.color(ReliefText.PRIMARY)
    )
}

private val ReliefNavPalettes: Map<ReliefFamily, DepthNavColors> = ReliefFamilies.ALL.associateWith { reliefNavColors(it) }

private val BAR_PAD_H = 12.dp
private val BAR_PAD_V = 8.dp
private val ITEM_PAD_V = 6.dp
private val WELL_INSET_X = 5.dp
private val WELL_INSET_Y = 4.dp
private val ICON_SIZE = 18.dp
private const val PRESS_SCALE = 0.037f
private const val SHADOW_STEPS = 5
private const val SHADOW_ALPHA = 0.34f

/** Tepi pemimpin (arah gerak) cepat dan agak memantul; tepi tertinggal lambat -> sumur "meregang" saat berpindah. */
private val LEADING_SPRING = spring<Float>(dampingRatio = 0.78f, stiffness = 900f)
private val TRAILING_SPRING = spring<Float>(dampingRatio = 0.9f, stiffness = 380f)
private val PRESS_SPRING = spring<Float>(dampingRatio = 0.6f, stiffness = 420f)

/**
 * Batch 1.0.26: bottom bar pil dengan sumur cekung 3D (menjiplak video referensi user).
 *
 * - Sentuh + geser: sumur gelap cekung mengikuti tab di bawah jari (tepi pemimpin cepat, tepi tertinggal lambat sehingga
 *   meregang), warna ikon/label berpindah mulus krem -> cyan; bar membesar sedikit selama disentuh.
 * - Batch 1.0.27: tab dipilih LANGSUNG saat jari menyentuh dan tiap kali berpindah tab (halaman ikut real-time, tidak
 *   menunggu jari dilepas); melepas jari hanya mengakhiri gestur. Menggeser keluar bar tetap memilih tab terluar.
 * - Posisi/ukuran sumur, bobot warna, dan skala sentuhan hanya dibaca di fase draw/layer (tanpa recomposition per frame).
 *
 * @param selectedIndex tab aktif menurut navigasi; di luar rentang (mis. rute non-tab) = pertahankan tab terakhir.
 */
@Composable
fun DepthNavBar(
    items: List<DepthNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val count = items.size
    if (count == 0) return
    val klein = vcIsKlein()
    val phosphor = vcIsPhosphor()
    val reliefFamily = LocalReliefFamily.current
    val colors = when {
        vcIsGlass() -> GlassNavColors
        vcIsCosmic() -> CosmicNavColors
        klein -> ReliefNavPalettes[reliefFamily] ?: KleinNavColors
        phosphor -> PhosphorNavColors
        else -> SlateNavColors
    }

    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSelected by rememberUpdatedState(selectedIndex)
    var widthPx by remember { mutableFloatStateOf(0f) }
    var placedWidth by remember { mutableFloatStateOf(-1f) }
    var visualIndex by remember { mutableIntStateOf(selectedIndex.coerceIn(0, count - 1)) }
    var hoverIndex by remember { mutableIntStateOf(-1) }

    LaunchedEffect(selectedIndex) {
        // Batch 1.0.27: saat jari masih menyentuh, tab diminta langsung (visualIndex diset di gestur); kabar navigasi yang
        // terlambat satu-dua frame tidak boleh menarik sumur kembali ke tab antara.
        if (selectedIndex in 0 until count && hoverIndex < 0) visualIndex = selectedIndex
    }

    val pressed = hoverIndex >= 0
    val targetIndex = if (pressed) hoverIndex else visualIndex
    val insetPx = with(androidx.compose.ui.platform.LocalDensity.current) { WELL_INSET_X.toPx() }
    val wellLeft = remember { Animatable(0f) }
    val wellRight = remember { Animatable(0f) }
    val pressAnim = remember { Animatable(0f) }

    LaunchedEffect(pressed) { pressAnim.animateTo(if (pressed) 1f else 0f, PRESS_SPRING) }

    LaunchedEffect(widthPx, count, targetIndex, insetPx) {
        if (widthPx <= 0f) return@LaunchedEffect
        val (targetLeft, targetRight) = DepthNavMath.wellEdges(targetIndex, count, widthPx, insetPx)
        if (placedWidth != widthPx) {
            wellLeft.snapTo(targetLeft)
            wellRight.snapTo(targetRight)
            placedWidth = widthPx
            return@LaunchedEffect
        }
        val goingRight = targetLeft > wellLeft.value
        coroutineScope {
            launch { wellLeft.animateTo(targetLeft, if (goingRight) TRAILING_SPRING else LEADING_SPRING) }
            launch { wellRight.animateTo(targetRight, if (goingRight) LEADING_SPRING else TRAILING_SPRING) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = BAR_PAD_H, vertical = BAR_PAD_V)
            .graphicsLayer {
                val scale = 1f + PRESS_SCALE * pressAnim.value
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (klein) {
                    Modifier.kleinNavBody(reliefFamily)
                } else if (phosphor) {
                    Modifier.phosphorNavBody()
                } else {
                    Modifier.shadow(8.dp, RoundedCornerShape(50), ambientColor = Color.Black, spotColor = Color.Black)
                }
            )
            .drawBehind {
                if (klein) {
                    drawKleinNavWell(wellLeft.value, wellRight.value, WELL_INSET_Y.toPx(), density, reliefFamily)
                } else if (phosphor) {
                    drawPhosphorNavWell(wellLeft.value, wellRight.value, WELL_INSET_Y.toPx())
                } else {
                    drawNavBody(colors, pressAnim.value)
                    drawDepthWell(colors, wellLeft.value, wellRight.value)
                }
            }
            .onSizeChanged { widthPx = it.width.toFloat() }
            .pointerInput(count) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val barWidth = size.width.toFloat()
                    // Batch 1.0.27: halaman dipindah LANGSUNG mengikuti jari (sentuh pertama + tiap ganti tab), bukan saat jari
                    // dilepas, sehingga sumur dan isi layar selalu di tab yang sama. `requested` = tab terakhir yang sudah
                    // diminta ke navigasi pada gestur ini (bukan `currentSelected`, yang baru berubah setelah recomposition).
                    var requested = currentSelected
                    try {
                        var index = DepthNavMath.hoveredIndex(down.position.x, count, barWidth)
                        hoverIndex = index
                        if (index != requested) {
                            requested = index
                            visualIndex = index
                            currentOnSelect(index)
                        }
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            index = DepthNavMath.hoveredIndex(change.position.x, count, barWidth)
                            hoverIndex = index
                            change.consume()
                            if (index != requested) {
                                requested = index
                                visualIndex = index
                                currentOnSelect(index)
                            }
                            if (!change.pressed) break
                        }
                    } finally {
                        hoverIndex = -1
                    }
                }
            }
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, item ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) {
                            role = Role.Tab
                            selected = index == visualIndex
                            contentDescription = item.label
                            onClick {
                                visualIndex = index
                                currentOnSelect(index)
                                true
                            }
                        }
                        .padding(vertical = ITEM_PAD_V),
                    contentAlignment = Alignment.Center
                ) {
                    NavItemFace(item = item, tint = colors.idle)
                    NavItemFace(
                        item = item,
                        tint = colors.active,
                        modifier = Modifier.graphicsLayer {
                            // Sebelum sumur ditempatkan (frame pertama) jangan berkedip: tab target langsung aktif penuh.
                            alpha = if (placedWidth != widthPx) {
                                if (index == targetIndex) 1f else 0f
                            } else {
                                DepthNavMath.labelWeight((wellLeft.value + wellRight.value) / 2f, index, count, widthPx)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NavItemFace(item: DepthNavItem, tint: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.clearAndSetSemantics { },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(imageVector = item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(ICON_SIZE))
        Text(
            text = item.label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.wrapContentWidth(unbounded = true)
        )
    }
}

/** Badan bar: slate gelap + tepi (rim) terang di kiri/bawah; rim sedikit menyala saat disentuh. */
private fun DrawScope.drawNavBody(colors: DepthNavColors, pressProgress: Float) {
    val radius = size.height / 2f
    drawRoundRect(
        brush = Brush.horizontalGradient(listOf(colors.bodyStart, colors.bodyEnd)),
        cornerRadius = CornerRadius(radius, radius)
    )
    val stroke = 1.5.dp.toPx()
    val half = stroke / 2f
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(colors.rimDark, colors.rimLight),
            start = Offset(size.width, 0f),
            end = Offset(0f, size.height)
        ),
        topLeft = Offset(half, half),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(radius - half, radius - half),
        style = Stroke(stroke),
        alpha = 0.8f + 0.2f * pressProgress
    )
}

/**
 * Sumur cekung: cincin gelap di luar, lantai gradien, bayangan dalam tebal di atas/kiri (lapisan stroke bergeser, tanpa blur),
 * dan bibir terang tipis di kanan-bawah - meniru sumur pada video referensi.
 */
private fun DrawScope.drawDepthWell(colors: DepthNavColors, left: Float, right: Float) {
    val top = WELL_INSET_Y.toPx()
    val bottom = size.height - top
    if (right - left <= 0f || bottom <= top) return
    val radius = (bottom - top) / 2f
    val path = Path().apply { addRoundRect(RoundRect(left, top, right, bottom, CornerRadius(radius, radius))) }

    drawPath(path, color = colors.wellRing, style = Stroke(width = 2.dp.toPx()))
    clipPath(path) {
        drawRect(brush = Brush.verticalGradient(listOf(colors.wellTop, colors.wellBottom), startY = top, endY = bottom))
        val step = 1.2.dp.toPx()
        translate(left = 0.8.dp.toPx(), top = 1.8.dp.toPx()) {
            for (i in 0 until SHADOW_STEPS) {
                drawPath(
                    path,
                    color = colors.wellShadow.copy(alpha = SHADOW_ALPHA * (1f - i / SHADOW_STEPS.toFloat())),
                    style = Stroke(width = step * (i + 1) * 2f)
                )
            }
        }
    }
    drawPath(
        path,
        brush = Brush.linearGradient(
            colors = listOf(Color.Transparent, colors.wellLip),
            start = Offset(left, top),
            end = Offset(right, bottom)
        ),
        style = Stroke(width = 1.dp.toPx())
    )
}

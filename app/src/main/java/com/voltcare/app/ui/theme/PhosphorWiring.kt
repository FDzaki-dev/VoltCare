package com.voltcare.app.ui.theme

import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.currentCompositeKeyHash
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.set
import com.voltcare.app.util.HapticHelper
import kotlin.math.hypot
import kotlin.math.max
import kotlinx.coroutines.delay

/**
 * Batch 1.0.91 (tema Phosphor CRT, FASE 2/2 = wiring) + Batch 1.0.93 (perbaikan keluhan "dekorasi hampa; jangan disamakan dengan Klein,
 * pakai panduan betul-betul"). Phosphor TIDAK memakai mesin relief/ekstrusi Klein sama sekali. Setiap primitif katalog panduan
 * (`phosphor-crt-agnostic-system.txt` bagian 3) digambar sendiri di sini, datar, dengan token panduan:
 *  - `.crt-panel` ([phosphorPanel]): tabung cekung (gradien tepi atas/bawah), grid titik graticule, siku sudut terminal, deret skala +
 *    3 lampu indikator, scanline satu tile berulang, vignette tepi kaca, bibir cekung (atas-kiri gelap, bawah-kanan terang) + garis batas.
 *  - `.crt-bar` ([phosphorNavBody]) + sumur tab aktif ([drawPhosphorNavWell] = `.is-active`): bilah persegi dengan garis pembatas
 *    terminal putus-putus, scanline, siku; tab aktif = wash fosfor + garis fosfor berpendar.
 *  - `.crt-badge` ([phosphorBadge]): label kotak `[ TEKS ]` (dua siku kurung) + `.crt-led` ([PhosphorLamp]).
 *  - `.crt-display` ([phosphorScreen] + [phosphorDisplay]): layar cekung berisi graticule + angka berpendar.
 *  - `.crt-btn` ([PhosphorButton]): tombol mekanis taktil; ditekan = `.is-active` (wash fosfor, bevel terbalik, lampu menyala).
 *  - pembatas ([phosphorRule]) dan kanvas layar ([PhosphorBackdrop]): grid graticule penuh + penggaris tepi + kaca CRT.
 * Batch 1.0.99 (FASE 2/2 mesin depth 3D BERSAMA): permukaan `.crt-panel` dan `.crt-btn` kini bertumpu pada lapis ekstrusi + bingkai bevel dari mesin
 * agnostik (`ReliefEngine.kt` lewat adaptor [PhosphorDepth]/[PhosphorDepthTier]/[PhosphorPanelGeometry]); pelukis mesin ([drawPhosphorExtrusion],
 * [drawPhosphorFrame]) MILIK Phosphor sendiri, tanpa API/adaptor tema lain. Dekorasi (grid/siku/skala/lampu/scanline/vignette) tetap lapisan
 * terpisah DI ATAS wajah. Wajah panel tetap BG_SURFACE (galat merah 4,12:1 di wajah mesin `raised` < 4,5).
 * Scanline/vignette hanya MENGGELAPKAN dan digambar di belakang isi (kontras teks tak turun). Tanpa blur, tanpa bayangan Compose,
 * tanpa animasi.
 */

/** Kuas scanline yang dibake sekali (diisi `VoltCareTheme` hanya saat Phosphor aktif); `null` = tanpa scanline. */
internal val LocalPhosphorScan = staticCompositionLocalOf<ShaderBrush?> { null }

/** Bentuk tema: panel 4 dp, kontrol (badge/tombol/sumur) 2 dp (panduan: sudut nyaris persegi). */
internal object PhosphorShapes {
    val Panel = RoundedCornerShape(PhosphorTone.RADIUS_MD_DP.dp)
    val Control = RoundedCornerShape(PhosphorTone.RADIUS_SM_DP.dp)
}

/**
 * Tipografi Phosphor: angka/layar = monospasi tebal (display, judul angka, label), sisanya default sans sistem (huruf tidak dibundel).
 * Gaya yang tak disebut mengikuti default M3, sama pola `KleinTypography`.
 */
internal val PhosphorTypography = Typography(
    displayMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 45.sp, letterSpacing = 0.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = 0.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.5.sp)
)

/** Bentuk M3 Phosphor: kontrol/menu kecil 2 dp, kartu/dialog 4 dp. */
internal val PhosphorM3Shapes = Shapes(
    extraSmall = RoundedCornerShape(PhosphorTone.RADIUS_SM_DP.dp),
    small = RoundedCornerShape(PhosphorTone.RADIUS_SM_DP.dp),
    medium = RoundedCornerShape(PhosphorTone.RADIUS_MD_DP.dp),
    large = RoundedCornerShape(PhosphorTone.RADIUS_MD_DP.dp),
    extraLarge = RoundedCornerShape(PhosphorTone.RADIUS_MD_DP.dp)
)

/** RGB opak -> [Color]. Fungsi privat (dipanggil hanya saat menggambar, bukan saat inisialisasi statis). */
private fun rgb(value: Int): Color = Color(0xFF000000.toInt() or value)

private const val BYTE_MAX = 255f
private const val LED_HALO_FACTOR = 2.4f
private const val HALF = 0.5f
private const val TUBE_EDGE_ALPHA = 0.22f
private const val TUBE_EDGE_FRACTION = 0.22f
private const val ACCENT_WASH = 0.10f
private const val ACCENT_BORDER = 0.55f
private const val BRACKET_ALPHA = 0.9f

/**
 * Tile scanline (panduan: garis tipis rapat): bitmap 1 px lebar x pitch tinggi, baris gelap = hitam [PhosphorScan.DARKEN_ALPHA];
 * dibungkus shader gambar berulang (X dan Y) sehingga satu `drawRect` menutup panel berapa pun tingginya. Memori = hitungan byte
 * ([PhosphorScan.tileBytes]); dibuat SEKALI per densitas oleh pemanggil (`remember`).
 */
internal fun phosphorScanBrush(density: Float): ShaderBrush {
    val rows = PhosphorScan.tileRows(density)
    val alpha = Math.round(PhosphorScan.DARKEN_ALPHA * BYTE_MAX)
    val bitmap = createBitmap(PhosphorScan.TILE_WIDTH_PX, rows.size, Bitmap.Config.ARGB_8888)
    for (y in rows.indices) {
        val a = rows[y] * alpha / 255
        bitmap[0, y] = a shl 24
    }
    return ShaderBrush(ImageShader(bitmap.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

/** Vignette kaca: gradien radial hitam, pusat jernih ke sudut tergelap ([PhosphorVignette.STOPS]); jari-jari = setengah diagonal. */
private fun phosphorVignetteBrush(width: Float, height: Float): Brush {
    val stops = PhosphorVignette.STOPS.map { (fraction, alpha) -> fraction to Color.Black.copy(alpha = alpha) }.toTypedArray()
    return Brush.radialGradient(
        *stops,
        center = Offset(width / 2f, height / 2f),
        radius = max(1f, hypot(width, height) / 2f)
    )
}

/** Tabung cekung: tepi atas dan bawah menggelap ke dalam, tengah jernih (hanya menggelapkan). */
private fun phosphorTubeBrush(): Brush = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = TUBE_EDGE_ALPHA),
    TUBE_EDGE_FRACTION to Color.Transparent,
    1f - TUBE_EDGE_FRACTION to Color.Transparent,
    1f to Color.Black.copy(alpha = TUBE_EDGE_ALPHA)
)

/** Dua garis tipis lengan siku sudut ([arm] panjang) di pojok ([x], [y]); arah [sx]/[sy] = +1 ke kanan/bawah, -1 ke kiri/atas. */
private fun Path.bracketCorner(x: Float, y: Float, sx: Float, sy: Float, arm: Float) {
    moveTo(x + sx * arm, y)
    lineTo(x, y)
    lineTo(x, y + sy * arm)
}

/** Siku sudut terminal di keempat pojok kotak [w] x [h] (jarak [inset], lengan [arm]). */
private fun phosphorCornerPath(w: Float, h: Float, inset: Float, arm: Float): Path {
    val path = Path()
    path.bracketCorner(inset, inset, 1f, 1f, arm)
    path.bracketCorner(w - inset, inset, -1f, 1f, arm)
    path.bracketCorner(inset, h - inset, 1f, -1f, arm)
    path.bracketCorner(w - inset, h - inset, -1f, -1f, arm)
    return path
}

/** Titik grid graticule panel: satu `drawPoints` (dibatasi [PhosphorFrame.GRID_MAX_POINTS]). */
private fun phosphorGridPoints(w: Float, h: Float, unit: Float): List<Offset> {
    val xs = PhosphorFrame.gridAxis(w / unit)
    val ys = PhosphorFrame.gridAxis(h / unit)
    val out = ArrayList<Offset>()
    for (y in ys) {
        for (x in xs) {
            if (out.size >= PhosphorFrame.GRID_MAX_POINTS) return out
            out += Offset(x * unit, y * unit)
        }
    }
    return out
}

/**
 * Bibir cekung + garis batas di tepi kotak [w] x [h] (terpotong oleh [clip] pemanggil): tepi atas/kiri gelap, bawah/kanan terang
 * ([PhosphorSpec.BEVEL_*]); dibalik bila [raised] (tombol timbul). Lalu garis batas [border] 1 dp.
 */
private fun DrawScope.drawPhosphorBevel(w: Float, h: Float, bevel: PhosphorBevel) {
    val depth = bevel.depth
    drawRect(bevel.topLeft, Offset.Zero, Size(w, depth))
    drawRect(bevel.topLeft, Offset.Zero, Size(depth, h))
    drawRect(bevel.bottomRight, Offset(0f, h - depth), Size(w, depth))
    drawRect(bevel.bottomRight, Offset(w - depth, 0f), Size(depth, h))
    val line = bevel.borderPx
    drawRoundRect(bevel.border, Offset(line / 2f, line / 2f), Size(w - line, h - line), CornerRadius(bevel.radius), Stroke(line))
}

/** Jalur panel Phosphor (5 titik, potongan 4 dp kiri-atas; cermin di RTL) dari [PhosphorPanelGeometry]; kotak tak sah = persegi. */
private fun phosphorPanelPath(w: Float, h: Float, unit: Float, rtl: Boolean): Path {
    val path = Path()
    val pts = PhosphorPanelGeometry.polygon(w, h, unit, rtl)
    if (pts.isEmpty()) {
        path.addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius.Zero))
        return path
    }
    path.moveTo(pts[0].x, pts[0].y)
    for (i in 1 until pts.size) path.lineTo(pts[i].x, pts[i].y)
    path.close()
    return path
}

/**
 * Ekstrusi mesin (kunci terjauh + dinding), digambar DI BELAKANG wajah: salinan bentuk digeser diagonal bawah-kanan; kunci sekali di
 * [ReliefBand.offsetDp] terjauh, dinding berlapis tiap 1 dp sampai 1 dp (jadi sapuan padat, tanpa blur/bayangan Compose).
 */
private fun DrawScope.drawPhosphorExtrusion(shape: Path, bands: List<ReliefBand>, unit: Float) {
    if (bands.size < 2) return
    val lock = bands[0]
    translate(lock.offsetDp * unit, lock.offsetDp * unit) { drawPath(shape, rgb(lock.rgb)) }
    val wall = bands[1]
    // Sapuan dinding: offsetDp, offsetDp-1, ... selama >= 1 dp (hitung cacah bulat dulu; pencacah Float di loop dilaporkan SpotBugs FL_FLOATS_AS_LOOP_COUNTERS).
    if (wall.offsetDp >= 1f) {
        for (step in 0..(wall.offsetDp - 1f).toInt()) {
            val offset = wall.offsetDp - step
            translate(offset * unit, offset * unit) { drawPath(shape, rgb(wall.rgb)) }
        }
    }
}

/** Bingkai bevel mesin (terang atas-kiri, gelap bawah-kanan), digambar DI ATAS isi dan terpotong bentuk oleh pemanggil. */
private fun DrawScope.drawPhosphorFrame(w: Float, h: Float, frame: ReliefFrame, unit: Float) {
    val lit = frame.litDp * unit
    val dark = frame.darkDp * unit
    drawRect(rgb(frame.litRgb), Offset.Zero, Size(w, lit))
    drawRect(rgb(frame.litRgb), Offset.Zero, Size(lit, h))
    drawRect(rgb(frame.darkRgb), Offset(0f, h - dark), Size(w, dark))
    drawRect(rgb(frame.darkRgb), Offset(w - dark, 0f), Size(dark, h))
}

/** Warna + ukuran satu bibir bevel (piksel): [topLeft]/[bottomRight] = warna tepi, [border] = garis batas [borderPx], [radius] = sudut garis batas. */
private class PhosphorBevel(
    val depth: Float,
    val topLeft: Color,
    val bottomRight: Color,
    val border: Color,
    val radius: Float,
    val borderPx: Float
)

/**
 * Hiasan khas Phosphor satu panel: grid titik graticule, siku sudut, deret skala (graticule) di tepi atas + tiga lampu indikator
 * (halo datar 22% + inti; mati = sumur cekung bergaris). Hasil dihitung SEKARANG (sekali per ukuran); lambda hanya memutar ulang gambar.
 * Panel kecil -> sebagian/semua hiasan dilewati ([PhosphorFrame], [PhosphorDecor]).
 */
private fun phosphorDecorPainter(w: Float, h: Float, unit: Float, seed: Int, accent: Color?): DrawScope.() -> Unit {
    val framed = PhosphorFrame.visible(w / unit, h / unit)
    val decorated = PhosphorDecor.visible(w / unit, h / unit)
    val grid = if (framed) phosphorGridPoints(w, h, unit) else emptyList()
    val corners = if (framed) phosphorCornerPath(w, h, PhosphorFrame.CORNER_INSET_DP * unit, PhosphorFrame.CORNER_ARM_DP * unit) else null
    val ticks = Path()
    if (decorated) {
        for (tick in PhosphorDecor.ticks(w / unit)) {
            ticks.moveTo(tick.xDp * unit, PhosphorDecor.TICK_TOP_DP * unit)
            ticks.lineTo(tick.xDp * unit, (PhosphorDecor.TICK_TOP_DP + tick.lengthDp) * unit)
        }
    }
    val leds = if (decorated) PhosphorDecor.leds(seed, w / unit) else emptyList()
    val gridColor = rgb(PhosphorTone.INK_MUTED).copy(alpha = PhosphorFrame.GRID_ALPHA)
    val bracketColor = (accent ?: rgb(PhosphorTone.INK_SECONDARY)).copy(alpha = BRACKET_ALPHA)
    val tickColor = rgb(PhosphorTone.INK_MUTED)
    val phosphor = rgb(PhosphorTone.ACCENT_PHOSPHOR)
    val amber = rgb(PhosphorTone.ACCENT_AMBER)
    val off = rgb(PhosphorTone.BG_RECESSED)
    val offRing = rgb(PhosphorTone.BORDER_STRONG)
    val radius = PhosphorDecor.LED_RADIUS_DP * unit
    val draw: DrawScope.() -> Unit = {
        if (grid.isNotEmpty()) drawPoints(grid, PointMode.Points, gridColor, strokeWidth = PhosphorFrame.GRID_DOT_DP * unit)
        if (corners != null) drawPath(corners, bracketColor, style = Stroke(width = unit))
        drawPath(ticks, tickColor, style = Stroke(width = unit))
        for (led in leds) {
            val center = Offset(led.xDp * unit, led.yDp * unit)
            val lit = when (led.state) {
                PhosphorLedState.LIT_PHOSPHOR -> phosphor
                PhosphorLedState.LIT_AMBER -> amber
                PhosphorLedState.OFF -> null
            }
            if (lit != null) {
                drawCircle(lit.copy(alpha = PhosphorTone.GLOW_ALPHA), radius * LED_HALO_FACTOR, center)
                drawCircle(lit, radius, center)
            } else {
                drawCircle(off, radius, center)
                drawCircle(offRing, radius, center, style = Stroke(width = unit))
            }
        }
    }
    return draw
}

/**
 * `.crt-panel`: panel cekung di belakang isi kartu. Urutan gambar: wajah (permukaan, + wash aksen bila [accent]) -> tabung cekung ->
 * hiasan (grid, siku, skala, lampu) -> scanline -> vignette (semua terpotong bentuk panel) -> isi -> bibir cekung + garis batas DI ATAS
 * isi. Fungsi Modifier BIASA (bukan `@Composable`): `drawWithCache` di dalam fungsi komposabel memicu SpotBugs (pelajaran Batch 1.0.78).
 */
internal fun Modifier.phosphorPanel(accent: Color?, seed: Int, scan: ShaderBrush?): Modifier = drawWithCache {
    val unit = density
    val w = size.width
    val h = size.height
    val surface = rgb(PhosphorTone.BG_SURFACE)
    val face = if (accent != null) accent.copy(alpha = ACCENT_WASH).compositeOver(surface) else surface
    val tube = phosphorTubeBrush()
    val vignette = phosphorVignetteBrush(w, h)
    val decor = phosphorDecorPainter(w, h, unit, seed, accent)
    val shape = phosphorPanelPath(w, h, unit, layoutDirection == LayoutDirection.Rtl)
    val tier = if (accent != null) PhosphorDepthTier.HERO else PhosphorDepthTier.PANEL
    val bands = tier.bands()
    val frame = tier.frame()
    val border = accent?.copy(alpha = ACCENT_BORDER) ?: rgb(PhosphorTone.BORDER_STRONG)
    val borderStroke = Stroke(width = PhosphorFrame.BORDER_DP * unit * 2f)
    onDrawWithContent {
        drawPhosphorExtrusion(shape, bands, unit)
        clipPath(shape) {
            drawRect(face)
            drawRect(brush = tube)
            decor(this)
            if (scan != null) drawRect(brush = scan)
            drawRect(brush = vignette)
        }
        drawContent()
        clipPath(shape) {
            drawPhosphorFrame(w, h, frame, unit)
            drawPath(shape, border, style = borderStroke)
        }
    }
}

/** Kartu Phosphor (dipakai `VcCard` saat tema Phosphor CRT aktif). Klik, bila ada, mengikuti bentuk panel (riak terpotong). */
@Composable
internal fun PhosphorCard(
    modifier: Modifier,
    accent: Color?,
    onClick: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit
) {
    val seed = currentCompositeKeyHash
    val scan = LocalPhosphorScan.current
    val lite = LocalPhosphorLite.current
    val context = LocalContext.current
    // Batch 1.0.116: kartu yang bisa disentuh (pintu lembar, baris aturan/app) TANPA riak M3; ditekan = kedalaman 3D mesin (kartu masuk
    // sejauh ekstrusinya + bibir cekung + wash fosfor) yang berubah SEKETIKA di sentuhan awal (pelacak `pressed` sendiri, bukan
    // `collectIsPressedAsState` yang ditunda ~100 ms di dalam wadah yang bisa digulir/pager).
    val pressState = remember { PhosphorPressState() }
    val inner = if (onClick != null) {
        Modifier.fillMaxWidth().clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.Button,
            onClick = {
                HapticHelper.tap(context)
                onClick()
            }
        )
    } else {
        Modifier.fillMaxWidth()
    }
    val pressDepth = if (onClick != null) Modifier.phosphorPressTravel(pressState) else Modifier
    val pressBevel = if (onClick != null) Modifier.phosphorPressBevel(pressState) else Modifier
    // Batch 1.0.109: di dalam lembar bawah ([LocalPhosphorLite] = true) panel memakai versi ringan (lihat [phosphorPanelLite]).
    val panel = if (lite) Modifier.phosphorPanelLite(accent) else Modifier.phosphorPanel(accent, seed, scan)
    val clipped = if (lite && onClick == null) Modifier else Modifier.clip(PhosphorShapes.Panel)
    Column(
        modifier = modifier
            .then(pressDepth)
            .then(panel)
            .then(clipped)
            .then(pressBevel)
            .then(inner),
        content = content
    )
}

/** Status tekan kartu: `true` sejak jari menyentuh sampai diangkat/dibatalkan; dibaca HANYA di fase layer/gambar (tanpa rekomposisi). */
internal class PhosphorPressState {
    var pressed by mutableStateOf(false)
}

/** Geser kartu (panel + isi) sejauh ekstrusi saat ditekan: wajah rata dengan permukaan. Melacak sentuhan awal tanpa mengonsumsinya. */
private fun Modifier.phosphorPressTravel(state: PhosphorPressState): Modifier = this
    .pointerInput(state) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            state.pressed = true
            waitForUpOrCancellation()
            state.pressed = false
        }
    }
    .graphicsLayer {
        if (state.pressed) {
            val travel = ReliefSpec.PRESS_TRAVEL_DP * density
            translationX = travel
            translationY = travel
        }
    }

/** Bibir cekung terbalik (gelap atas-kiri, terang bawah-kanan) + wash fosfor di atas isi kartu saat ditekan; diam = tidak menggambar apa pun. */
private fun Modifier.phosphorPressBevel(state: PhosphorPressState): Modifier = drawWithCache {
    val unit = density
    val w = size.width
    val h = size.height
    val shape = phosphorPanelPath(w, h, unit, layoutDirection == LayoutDirection.Rtl)
    val dark = rgb(PhosphorSpec.BEVEL_DARK_RGB).copy(alpha = PhosphorSpec.BEVEL_DARK_ALPHA)
    val light = rgb(PhosphorSpec.BEVEL_LIGHT_RGB).copy(alpha = PhosphorSpec.BEVEL_LIGHT_ALPHA)
    val bevel = PhosphorBevel(CARD_PRESS_BEVEL_DP * unit, dark, light, Color.Transparent, 0f, unit)
    val wash = rgb(PhosphorTone.PHOSPHOR_WASH).copy(alpha = CARD_PRESS_WASH_ALPHA)
    onDrawWithContent {
        drawContent()
        if (state.pressed) {
            clipPath(shape) {
                drawPath(shape, wash)
                drawPhosphorBevel(w, h, bevel)
            }
        }
    }
}

private const val CARD_PRESS_BEVEL_DP = 2.5f

/**
 * `.crt-list`: baris daftar interaktif (BG_SURFACE, BORDER_SUBTLE, radius 0, tanpa glow). Beda dari [PhosphorCard]: datar (tanpa
 * ekstrusi/scanline/vignette, jadi ringan untuk daftar panjang), rel kiri tipis penanda baris. Ditekan = SEKETIKA wash fosfor +
 * rel fosfor + garis tepi kuat + isi turun 1 dp (pelacak sentuhan sendiri, bukan `collectIsPressedAsState` yang ditunda ~100 ms
 * di dalam pager). Getar tegas dipicu saat ketukan SAH (klik), bukan saat jari menyentuh, agar menggulir daftar tak bergetar.
 * Tanpa riak M3.
 */
@Composable
internal fun PhosphorListRow(
    modifier: Modifier,
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val context = LocalContext.current
    val pressState = remember { PhosphorPressState() }
    Column(
        modifier = modifier
            .graphicsLayer { if (pressState.pressed) translationY = LIST_PRESS_SHIFT_DP * density }
            .phosphorListFace(pressState)
            .pointerInput(pressState) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressState.pressed = true
                    waitForUpOrCancellation()
                    pressState.pressed = false
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = {
                    // Amplitudo penuh lewat `Vibrator` langsung (bukan `performHapticFeedback` yang lemah/bergantung OEM).
                    HapticHelper.tap(context)
                    onClick()
                }
            ),
        content = content
    )
}

/** Wajah baris `.crt-list`: datar; diam = BG_SURFACE + garis tepi halus + rel INK_MUTED; ditekan = wash + garis kuat + rel fosfor. */
private fun Modifier.phosphorListFace(state: PhosphorPressState): Modifier = drawWithCache {
    val unit = density
    val w = size.width
    val h = size.height
    val face = rgb(PhosphorTone.BG_SURFACE)
    val wash = rgb(PhosphorTone.PHOSPHOR_WASH)
    val line = rgb(PhosphorTone.BORDER_SUBTLE)
    val lineLit = rgb(PhosphorTone.BORDER_STRONG)
    val rail = rgb(PhosphorTone.INK_MUTED)
    val railLit = rgb(PhosphorTone.ACCENT_PHOSPHOR)
    val stroke = Stroke(width = LIST_BORDER_DP * unit)
    val inset = LIST_BORDER_DP * unit / 2f
    val frameTopLeft = Offset(inset, inset)
    val frameSize = Size(w - inset * 2f, h - inset * 2f)
    val railSize = Size(LIST_RAIL_DP * unit, h)
    onDrawWithContent {
        val lit = state.pressed
        drawRect(if (lit) wash else face)
        drawContent()
        drawRect(if (lit) lineLit else line, topLeft = frameTopLeft, size = frameSize, style = stroke)
        drawRect(if (lit) railLit else rail, size = railSize)
    }
}

/**
 * `.crt-list` pilihan tunggal (mis. pemilih tema): baris di DALAM panel, tanpa wajah/garis sendiri. Ditekan = SEKETIKA wash fosfor
 * di belakang isi; terpilih = rel fosfor 3 dp di kiri. Tanpa riak M3 (peran RadioButton). Getar saat memilih diatur pemanggil.
 */
@Composable
internal fun PhosphorSelectableRow(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    content: @Composable RowScope.() -> Unit
) {
    val pressState = remember { PhosphorPressState() }
    Row(
        modifier = modifier
            .phosphorListMark(pressState, selected)
            .pointerInput(pressState) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressState.pressed = true
                    waitForUpOrCancellation()
                    pressState.pressed = false
                }
            }
            .selectable(
                selected = selected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(LIST_SELECTABLE_GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/** Penanda baris pilihan: wash fosfor saat ditekan (di belakang isi), rel fosfor saat terpilih (di depan isi). */
private fun Modifier.phosphorListMark(state: PhosphorPressState, selected: Boolean): Modifier = drawWithCache {
    val wash = rgb(PhosphorTone.PHOSPHOR_WASH)
    val railLit = rgb(PhosphorTone.ACCENT_PHOSPHOR)
    val railSize = Size(LIST_RAIL_DP * density, size.height)
    onDrawWithContent {
        if (state.pressed) drawRect(wash)
        drawContent()
        if (selected) drawRect(railLit, size = railSize)
    }
}

private const val LIST_BORDER_DP = 1f
private const val LIST_RAIL_DP = 3f
private const val LIST_PRESS_SHIFT_DP = 1f
private const val LIST_SELECTABLE_GAP_DP = 12

/** Tahan tampilan tekan tombol setelah jari diangkat (ms), agar ketukan cepat tetap terlihat menekan. */
private const val BUTTON_PRESS_HOLD_MS = 90L
private const val CARD_PRESS_WASH_ALPHA = 0.45f

/** Penanda "panel ringan" untuk subpohon (dipasang `VcSheet`): kartu Phosphor di dalamnya memakai [phosphorPanelLite]. */
internal val LocalPhosphorLite = staticCompositionLocalOf { false }

/**
 * Panel Phosphor RINGAN untuk lembar bawah. Log perangkat (Infinix X6850, run 196) menunjukkan SATU bingkai ~110-170 ms tiap lembar dibuka
 * (`fase=tak-dikenal`), dan >95% bingkai app melewati 2x tenggat: panel penuh ([phosphorPanel]) menggambar ekstrusi + tabung gradien + hiasan +
 * scanline (shader bitmap) + vignette (gradien radial) + bingkai, SEMUA di dalam `clipPath` berbentuk. Versi ini hanya: ekstrusi mesin (kedalaman
 * 3D tetap tampak) + wajah + garis batas, tanpa `clipPath`, tanpa gradien/shader. Bentuk, ekstrusi, warna wajah/batas sama dgn panel penuh.
 */
internal fun Modifier.phosphorPanelLite(accent: Color?): Modifier = drawWithCache {
    val unit = density
    val w = size.width
    val h = size.height
    val surface = rgb(PhosphorTone.BG_SURFACE)
    val face = if (accent != null) accent.copy(alpha = ACCENT_WASH).compositeOver(surface) else surface
    val shape = phosphorPanelPath(w, h, unit, layoutDirection == LayoutDirection.Rtl)
    val tier = if (accent != null) PhosphorDepthTier.HERO else PhosphorDepthTier.PANEL
    val bands = tier.bands()
    val border = accent?.copy(alpha = ACCENT_BORDER) ?: rgb(PhosphorTone.BORDER_STRONG)
    val borderStroke = Stroke(width = PhosphorFrame.BORDER_DP * unit)
    onDrawWithContent {
        drawPhosphorExtrusion(shape, bands, unit)
        drawPath(shape, face)
        drawContent()
        drawPath(shape, border, style = borderStroke)
    }
}

/**
 * Pembungkus latar Phosphor. Struktur (Box + [content]) SAMA untuk semua tema; hanya gambar latar yang bergantung [enabled], sehingga
 * berpindah tema tidak membuang state di bawahnya. Latar = kanvas + grid graticule + penggaris tepi + kaca CRT layar penuh (scanline +
 * vignette), semuanya direkam SEKALI.
 */
@Composable
internal fun PhosphorBackdrop(enabled: Boolean, content: @Composable () -> Unit) {
    val base = Modifier.fillMaxSize()
    Box(modifier = if (enabled) base.phosphorBackdropLayer(LocalPhosphorScan.current) else base) { content() }
}

/** Lapisan gambar latar (Modifier BIASA, bukan `@Composable`; alasan sama dengan [phosphorPanel]). */
internal fun Modifier.phosphorBackdropLayer(scan: ShaderBrush?): Modifier = drawWithCache {
    val unit = density
    val w = size.width
    val h = size.height
    val vignette = phosphorVignetteBrush(w, h)
    val grid = Path()
    for (x in PhosphorBackdropSpec.gridLines(w / unit)) {
        grid.moveTo(x * unit, 0f)
        grid.lineTo(x * unit, h)
    }
    for (y in PhosphorBackdropSpec.gridLines(h / unit)) {
        grid.moveTo(0f, y * unit)
        grid.lineTo(w, y * unit)
    }
    val ruler = Path()
    var index = 0
    var y = PhosphorBackdropSpec.RULER_STEP_DP * unit
    while (y < h) {
        val long = index % PhosphorBackdropSpec.RULER_LONG_EVERY == 0
        val len = (if (long) PhosphorBackdropSpec.RULER_LONG_DP else PhosphorBackdropSpec.RULER_SHORT_DP) * unit
        ruler.moveTo(0f, y)
        ruler.lineTo(len, y)
        ruler.moveTo(w, y)
        ruler.lineTo(w - len, y)
        y += PhosphorBackdropSpec.RULER_STEP_DP * unit
        index++
    }
    val canvas = rgb(PhosphorTone.BG_CANVAS)
    val gridColor = rgb(PhosphorTone.INK_MUTED).copy(alpha = PhosphorBackdropSpec.GRID_ALPHA)
    val rulerColor = rgb(PhosphorTone.INK_MUTED).copy(alpha = PhosphorBackdropSpec.RULER_ALPHA)
    onDrawBehind {
        drawRect(canvas)
        drawPath(grid, gridColor, style = Stroke(width = unit))
        drawPath(ruler, rulerColor, style = Stroke(width = unit))
        if (scan != null) drawRect(brush = scan)
        drawRect(brush = vignette)
    }
}

/**
 * Gaya angka layar `.crt-display`: glow fosfor [PhosphorSpec.GLOW_TEXT_RADIUS_DP] di belakang teks. HANYA dipanggil untuk angka besar di
 * atas permukaan boleh-glow ([PhosphorSpec.GLOW_SURFACES]: panel = permukaan netral). Di luar tema Phosphor mengembalikan [base] apa adanya.
 */
@Composable
internal fun phosphorDisplay(base: TextStyle): TextStyle {
    if (!vcIsPhosphor()) return base
    val radiusPx = with(LocalDensity.current) { PhosphorSpec.GLOW_TEXT_RADIUS_DP.dp.toPx() }
    val glow = rgb(PhosphorTone.ACCENT_PHOSPHOR).copy(alpha = PhosphorTone.GLOW_ALPHA)
    return base.copy(shadow = Shadow(color = glow, offset = Offset.Zero, blurRadius = radiusPx))
}

/**
 * `.crt-display`: layar cekung (BG_RECESSED) di belakang cincin level: bibir cekung + garis batas halus, salib graticule + tik tepi,
 * scanline, vignette. Dipakai Dashboard hanya saat Phosphor aktif (`Modifier.then(...)`); isi digambar di atasnya.
 */
internal fun Modifier.phosphorScreen(): Modifier = drawWithCache {
    val unit = density
    val w = size.width
    val h = size.height
    val radius = PhosphorTone.RADIUS_MD_DP * unit
    val shape = Path()
    shape.addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(radius)))
    val cross = Path()
    cross.moveTo(w / 2f, 0f)
    cross.lineTo(w / 2f, h)
    cross.moveTo(0f, h / 2f)
    cross.lineTo(w, h / 2f)
    val edge = Path()
    var p = PhosphorScreenSpec.EDGE_TICK_STEP_DP * unit
    while (p < w) {
        edge.moveTo(p, 0f)
        edge.lineTo(p, PhosphorScreenSpec.EDGE_TICK_DP * unit)
        edge.moveTo(p, h)
        edge.lineTo(p, h - PhosphorScreenSpec.EDGE_TICK_DP * unit)
        p += PhosphorScreenSpec.EDGE_TICK_STEP_DP * unit
    }
    var q = PhosphorScreenSpec.EDGE_TICK_STEP_DP * unit
    while (q < h) {
        edge.moveTo(0f, q)
        edge.lineTo(PhosphorScreenSpec.EDGE_TICK_DP * unit, q)
        edge.moveTo(w, q)
        edge.lineTo(w - PhosphorScreenSpec.EDGE_TICK_DP * unit, q)
        q += PhosphorScreenSpec.EDGE_TICK_STEP_DP * unit
    }
    val vignette = phosphorVignetteBrush(w, h)
    val scan = phosphorScanBrush(unit)
    val recessed = rgb(PhosphorTone.BG_RECESSED)
    val crossColor = rgb(PhosphorTone.INK_MUTED).copy(alpha = PhosphorScreenSpec.CROSS_ALPHA)
    val dark = rgb(PhosphorSpec.BEVEL_DARK_RGB).copy(alpha = PhosphorSpec.BEVEL_DARK_ALPHA)
    val light = rgb(PhosphorSpec.BEVEL_LIGHT_RGB).copy(alpha = PhosphorSpec.BEVEL_LIGHT_ALPHA)
    val border = rgb(PhosphorTone.BORDER_STRONG)
    val bevel = PhosphorBevel(PhosphorSpec.BEVEL_DEPTH_DP * unit, dark, light, border, radius, PhosphorFrame.BORDER_DP * unit)
    onDrawWithContent {
        clipPath(shape) {
            drawRect(recessed)
            drawPath(cross, crossColor, style = Stroke(width = unit))
            drawPath(edge, crossColor, style = Stroke(width = unit))
            drawRect(brush = scan)
            drawRect(brush = vignette)
        }
        drawContent()
        clipPath(shape) {
            drawPhosphorBevel(w, h, bevel)
        }
    }
}

/** Gambar lampu `.crt-led` (Modifier BIASA, bukan `@Composable`; alasan sama dengan [phosphorPanel]): menyala = [color] + halo datar 22%, padam = sumur cekung bergaris. */
private fun Modifier.phosphorLampDraw(color: Color, lit: Boolean, sizeDp: Float): Modifier = drawWithCache {
    val unit = density
    val core = sizeDp * unit / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    val off = rgb(PhosphorTone.BG_RECESSED)
    val ring = rgb(PhosphorTone.BORDER_STRONG)
    onDrawBehind {
        if (lit) {
            drawCircle(color.copy(alpha = PhosphorTone.GLOW_ALPHA), size.width / 2f, center)
            drawCircle(color, core, center)
        } else {
            drawCircle(off, core, center)
            drawCircle(ring, core, center, style = Stroke(width = unit))
        }
    }
}

/** `.crt-led`: lampu status bulat [sizeDp] (node = [sizeDp] x [LED_HALO_FACTOR] agar halo muat). Dekoratif (tanpa semantik). */
@Composable
internal fun PhosphorLamp(color: Color, modifier: Modifier = Modifier, lit: Boolean = true, sizeDp: Float = PhosphorBadgeSpec.LED_DP) {
    Spacer(modifier = modifier.size((sizeDp * LED_HALO_FACTOR).dp).phosphorLampDraw(color, lit, sizeDp))
}

/**
 * `.crt-badge`: label kotak `[ TEKS ]`. Bukan kotak penuh: dua siku kurung (kiri/kanan) berwarna [accent] pada latar cekung BG_RECESSED,
 * sehingga terbaca sebagai label terminal. Padding horizontal memberi ruang untuk siku + lampu.
 */
internal fun Modifier.phosphorBadge(accent: Color): Modifier = drawWithCache {
    val unit = density
    val arm = PhosphorBadgeSpec.ARM_DP * unit
    val stroke = PhosphorBadgeSpec.STROKE_DP * unit
    val w = size.width
    val h = size.height
    val path = Path()
    path.moveTo(arm, stroke / 2f)
    path.lineTo(stroke / 2f, stroke / 2f)
    path.lineTo(stroke / 2f, h - stroke / 2f)
    path.lineTo(arm, h - stroke / 2f)
    path.moveTo(w - arm, stroke / 2f)
    path.lineTo(w - stroke / 2f, stroke / 2f)
    path.lineTo(w - stroke / 2f, h - stroke / 2f)
    path.lineTo(w - arm, h - stroke / 2f)
    val recessed = rgb(PhosphorTone.BG_RECESSED)
    val color = accent.copy(alpha = BRACKET_ALPHA)
    val radius = CornerRadius(PhosphorTone.RADIUS_SM_DP * unit)
    onDrawBehind {
        drawRoundRect(recessed, Offset.Zero, Size(w, h), radius)
        drawPath(path, color, style = Stroke(width = stroke))
    }
}

/**
 * Garis pembatas terminal putus-putus ([PhosphorRule]) selebar node, INK_MUTED. Dipakai `VcDivider`, label kelompok, header.
 * Modifier BIASA (bukan `@Composable`).
 */
internal fun Modifier.phosphorRule(): Modifier = drawWithCache {
    val unit = density
    val path = Path()
    val y = size.height / 2f
    for (start in PhosphorRule.dashStarts(size.width / unit)) {
        path.moveTo(start * unit, y)
        path.lineTo(minOf(start + PhosphorRule.DASH_DP, size.width / unit) * unit, y)
    }
    val color = rgb(PhosphorTone.INK_MUTED)
    onDrawBehind { drawPath(path, color, style = Stroke(width = PhosphorRule.THICKNESS_DP * unit)) }
}

/**
 * `.crt-btn`: tombol mekanis taktil. Diam = BG_ELEVATED + bevel timbul (atas-kiri terang, bawah-kanan gelap) + lampu padam; ditekan
 * (`.is-active`) = wash fosfor + bevel terbalik (cekung) + garis fosfor + lampu menyala + isi turun 1 dp. Mati = isi 40%. Tanpa riak
 * M3 (indikasi = perubahan bevel). Isi = INK_PRIMARY (diam) / INK_BRIGHT (ditekan), keduanya >= 4,5:1 di wajahnya (diuji).
 */
@Composable
internal fun PhosphorButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    // Batch 1.0.123: depth 3D tombol berubah SEKETIKA di sentuhan awal. `collectIsPressedAsState` + `clickable` ditunda ~100 ms di dalam
    // pager tab, sehingga ketukan cepat (yang langsung membuka lembar) tak sempat menggambar kondisi tekan. Pelacak sendiri (tanpa
    // mengonsumsi sentuhan, sama seperti PhosphorCard) + tahan visual minimal [BUTTON_PRESS_HOLD_MS] setelah jari diangkat.
    val context = LocalContext.current
    val pressState = remember { PhosphorPressState() }
    var held by remember { mutableStateOf(false) }
    val touching = pressState.pressed
    LaunchedEffect(touching) {
        if (touching) {
            held = true
        } else if (held) {
            delay(BUTTON_PRESS_HOLD_MS)
            held = false
        }
    }
    val active = (touching || held) && enabled
    val alpha = if (enabled) 1f else PhosphorButtonSpec.DISABLED_ALPHA
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = PhosphorButtonSpec.MIN_HEIGHT_DP.dp)
            .phosphorButtonFace(active)
            .clip(PhosphorShapes.Control)
            .pointerInput(pressState) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressState.pressed = true
                    waitForUpOrCancellation()
                    pressState.pressed = false
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    HapticHelper.tap(context)
                    onClick()
                }
            )
            .padding(horizontal = PhosphorButtonSpec.PAD_H_DP.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.offset(y = if (active) PhosphorButtonSpec.PRESS_SHIFT_DP.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PhosphorLamp(
                color = if (enabled) rgb(PhosphorTone.ACCENT_PHOSPHOR) else rgb(PhosphorTone.INK_MUTED),
                lit = active,
                sizeDp = PhosphorButtonSpec.LED_DP
            )
            Spacer(Modifier.size(4.dp))
            CompositionLocalProvider(LocalContentColor provides rgb(if (active) PhosphorTone.INK_BRIGHT else PhosphorTone.INK_PRIMARY).copy(alpha = alpha)) {
                content()
            }
        }
    }
}

/**
 * Wajah tombol `.crt-btn` di atas mesin: diam = timbul (ekstrusi [PhosphorDepthTier.ACTION] + bingkai bevel mesin); [active] = `.is-active`
 * ([ReliefPush]: wajah masuk sejauh jarak tekan, ekstrusi habis, bevel terbalik, wash fosfor, garis fosfor).
 */
private fun Modifier.phosphorButtonFace(active: Boolean): Modifier = drawWithCache {
    val unit = density
    val w = size.width
    val h = size.height
    val radius = PhosphorTone.RADIUS_SM_DP * unit
    val push = ReliefPush.state(active)
    val shape = Path()
    shape.addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(radius)))
    val face = rgb(if (active) PhosphorTone.PHOSPHOR_WASH else PhosphorTone.BG_ELEVATED)
    val lightEdge = rgb(PhosphorSpec.BEVEL_LIGHT_RGB).copy(alpha = PhosphorSpec.BEVEL_LIGHT_ALPHA)
    val darkEdge = rgb(PhosphorSpec.BEVEL_DARK_RGB).copy(alpha = PhosphorSpec.BEVEL_DARK_ALPHA)
    val border = rgb(if (active) PhosphorTone.ACCENT_PHOSPHOR else PhosphorTone.BORDER_STRONG)
    val depth = PhosphorButtonSpec.BEVEL_DP * unit
    val pressedBevel = PhosphorBevel(depth, darkEdge, lightEdge, border, radius, unit)
    val raisedBevel = PhosphorBevel(depth, lightEdge, darkEdge, border, radius, unit)
    val bands = PhosphorDepthTier.ACTION.bands()
    val extrude = push.extrudeDp > 0f
    // Isi sudah turun [PhosphorButtonSpec.PRESS_SHIFT_DP] lewat offset Row; sisanya dari jarak tekan mesin ditambahkan di sini.
    val contentShift = (push.translateDp - if (active) PhosphorButtonSpec.PRESS_SHIFT_DP else 0f).coerceAtLeast(0f) * unit
    onDrawWithContent {
        if (extrude) drawPhosphorExtrusion(shape, bands, unit)
        translate(push.translateDp * unit, push.translateDp * unit) {
            clipPath(shape) {
                drawRect(face)
            }
            clipPath(shape) {
                if (active) {
                    drawPhosphorBevel(w, h, pressedBevel)
                } else {
                    drawPhosphorBevel(w, h, raisedBevel)
                }
            }
        }
        translate(contentShift, contentShift) { this@onDrawWithContent.drawContent() }
    }
}

/** Badan navbar `.crt-bar` ([PhosphorComponent.BAR]): bilah persegi BG_ELEVATED, bibir timbul tipis, garis pembatas terminal putus-putus di dalam tepi atas dan bawah, siku sudut, scanline. */
internal fun Modifier.phosphorNavBody(): Modifier = drawWithCache {
    val unit = density
    val w = size.width
    val h = size.height
    val rule = Path()
    val insetY = 3f * unit
    for (start in PhosphorRule.dashStarts(w / unit)) {
        val x0 = start * unit
        val x1 = minOf(start + PhosphorRule.DASH_DP, w / unit) * unit
        rule.moveTo(x0, insetY)
        rule.lineTo(x1, insetY)
        rule.moveTo(x0, h - insetY)
        rule.lineTo(x1, h - insetY)
    }
    val corners = phosphorCornerPath(w, h, PhosphorFrame.CORNER_INSET_DP * unit, PhosphorFrame.CORNER_ARM_DP * unit)
    val scan = phosphorScanBrush(unit)
    val face = rgb(PhosphorTone.BG_ELEVATED)
    val ruleColor = rgb(PhosphorTone.INK_MUTED)
    val cornerColor = rgb(PhosphorTone.INK_SECONDARY)
    val light = rgb(PhosphorSpec.BEVEL_LIGHT_RGB).copy(alpha = PhosphorSpec.BEVEL_LIGHT_ALPHA)
    val dark = rgb(PhosphorSpec.BEVEL_DARK_RGB).copy(alpha = PhosphorSpec.BEVEL_DARK_ALPHA)
    val border = rgb(PhosphorTone.BORDER_STRONG)
    val bevel = PhosphorBevel(PhosphorSpec.BEVEL_DEPTH_DP * unit, light, dark, border, 0f, unit)
    onDrawBehind {
        drawRect(face)
        drawRect(brush = scan)
        drawPath(rule, ruleColor, style = Stroke(width = unit))
        drawPath(corners, cornerColor, style = Stroke(width = unit))
        drawPhosphorBevel(w, h, bevel)
    }
}

/**
 * Sumur tab aktif navbar = `.is-active` ([PhosphorComponent.BUTTON]): wash fosfor + garis batas fosfor + garis dasar fosfor berpendar (halo 22% + inti); mengikuti posisi [left]..[right].
 */
internal fun DrawScope.drawPhosphorNavWell(left: Float, right: Float, insetY: Float) {
    val unit = density
    val top = insetY
    val bottom = size.height - insetY
    val width = right - left
    val height = bottom - top
    if (width <= 0f || height <= 0f) return
    val radius = CornerRadius(PhosphorTone.RADIUS_SM_DP * unit)
    drawRoundRect(rgb(PhosphorTone.PHOSPHOR_WASH), Offset(left, top), Size(width, height), radius)
    drawRoundRect(
        rgb(PhosphorTone.ACCENT_PHOSPHOR), Offset(left + HALF * unit, top + HALF * unit),
        Size(width - unit, height - unit), radius, Stroke(width = unit)
    )
    val lineInset = PhosphorTone.RADIUS_SM_DP * unit * 2f
    if (width <= lineInset * 2f) return
    val lineY = bottom - 4f * unit
    drawRect(
        rgb(PhosphorTone.ACCENT_PHOSPHOR).copy(alpha = PhosphorTone.GLOW_ALPHA),
        Offset(left + lineInset, lineY - unit), Size(width - lineInset * 2f, 4f * unit)
    )
    drawRect(rgb(PhosphorTone.ACCENT_PHOSPHOR), Offset(left + lineInset, lineY), Size(width - lineInset * 2f, unit * 2f))
}

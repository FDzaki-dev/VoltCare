package com.voltcare.app.ui.theme

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.hypot
import kotlin.math.max

/**
 * Batch 1.0.91 (tema Phosphor CRT, FASE 2/2 = wiring): menyambungkan instrumentasi murni `PhosphorCrt.kt` + `PhosphorTheme.kt` ke UI.
 * Satu sumber angka tetap `PhosphorTone`/`PhosphorSpec`/`PhosphorComponent`/`PhosphorScan`/`PhosphorVignette`; berkas ini hanya
 * menggambar. Peta katalog -> app: panel = [PhosphorCard] (isi `VcCard`), bar = [phosphorNavBody] + [drawPhosphorNavWell] (navbar),
 * badge = `VcStatusChip` (cabang Phosphor), display = [phosphorDisplay] (angka layar berpendar), tombol = [PhosphorButton],
 * LED/fader/daftar = skema M3 Phosphor (Switch/Slider/baris memakai peran warna; tanpa pelukis sendiri).
 *
 * Urutan gambar panel (efek HANYA menggelapkan dan di BELAKANG konten, jadi kontras teks tak turun, keputusan fase 1): wajah ->
 * scanline (SATU tile 1 px x pitch yang diulang oleh shader gambar; tile dibuat sekali per densitas di [phosphorScanBrush]) ->
 * vignette (gradien radial hitam, dibangun sekali per ukuran di `drawWithCache`) -> isi -> bevel cekung + garis tepi. Per panel
 * hanya beberapa perintah gambar datar; tanpa blur, tanpa bayangan Compose, tanpa animasi.
 */

/** Kuas scanline yang dibake sekali (diisi `VoltCareTheme` hanya saat Phosphor aktif); `null` = tanpa scanline. */
internal val LocalPhosphorScan = staticCompositionLocalOf<ShaderBrush?> { null }

/** Bentuk tema: panel 4 dp, kontrol (tombol/badge/sumur) 2 dp (panduan: sudut nyaris persegi). */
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

/** Alfa wash aksen kartu sorotan dan garis tepinya (sama makna dengan kartu sorotan tema lain). */
private const val ACCENT_WASH = 0.14f
private const val ACCENT_BORDER = 0.45f
private const val BORDER_DP = 1f
private const val BYTE_MAX = 255f

/**
 * Tile scanline (panduan: garis tipis rapat): bitmap 1 px lebar x pitch tinggi, baris gelap = hitam [PhosphorScan.DARKEN_ALPHA];
 * dibungkus shader gambar berulang (X dan Y) sehingga satu `drawRect` menutup panel berapa pun tingginya. Memori = hitungan byte
 * ([PhosphorScan.tileBytes]); dibuat SEKALI per densitas oleh pemanggil (`remember`).
 */
internal fun phosphorScanBrush(density: Float): ShaderBrush {
    val rows = PhosphorScan.tileRows(density)
    val alpha = Math.round(PhosphorScan.DARKEN_ALPHA * BYTE_MAX)
    val bitmap = Bitmap.createBitmap(PhosphorScan.TILE_WIDTH_PX, rows.size, Bitmap.Config.ARGB_8888)
    for (y in rows.indices) {
        val a = rows[y] * alpha / 255
        bitmap.setPixel(0, y, a shl 24)
    }
    return ShaderBrush(ImageShader(bitmap.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

/** Vignette panel: gradien radial hitam, pusat jernih ke sudut tergelap ([PhosphorVignette.STOPS]); jari-jari = setengah diagonal. */
private fun phosphorVignetteBrush(width: Float, height: Float): Brush {
    val stops = PhosphorVignette.STOPS.map { (fraction, alpha) -> fraction to Color.Black.copy(alpha = alpha) }.toTypedArray()
    return Brush.radialGradient(
        *stops,
        center = Offset(width / 2f, height / 2f),
        radius = max(1f, hypot(width, height) / 2f)
    )
}

/**
 * Panel cekung `.crt-panel` ([PhosphorComponent.PANEL]): wajah permukaan, scanline, vignette (semua di belakang isi, terpotong sudut),
 * lalu isi, lalu bevel cekung (atas-kiri gelap, bawah-kanan terang) dan garis tepi. [accent] != null = kartu sorotan (wash aksen + garis
 * aksen). Fungsi Modifier BIASA (bukan `@Composable`): `drawWithCache` di dalam fungsi komposabel memicu SpotBugs (pelajaran Batch 1.0.78).
 */
internal fun Modifier.phosphorPanel(scan: ShaderBrush?, accent: Color?): Modifier = drawWithCache {
    val width = size.width
    val height = size.height
    if (width <= 0f || height <= 0f) {
        onDrawBehind {}
    } else {
        val unit = density
        val radius = PhosphorComponent.PANEL.radiusDp * unit
        val corner = CornerRadius(radius, radius)
        val surface = rgb(PhosphorComponent.PANEL.surfaceRgb)
        val face = if (accent != null) accent.copy(alpha = ACCENT_WASH).compositeOver(surface) else surface
        val border = if (accent != null) accent.copy(alpha = ACCENT_BORDER) else rgb(PhosphorComponent.PANEL.borderRgb)
        val clipShape = Path().apply { addRoundRect(RoundRect(0f, 0f, width, height, corner)) }
        val vignette = phosphorVignetteBrush(width, height)
        val depth = PhosphorSpec.BEVEL_DEPTH_DP * unit
        val dark = rgb(PhosphorSpec.BEVEL_DARK_RGB).copy(alpha = PhosphorSpec.BEVEL_DARK_ALPHA)
        val light = rgb(PhosphorSpec.BEVEL_LIGHT_RGB).copy(alpha = PhosphorSpec.BEVEL_LIGHT_ALPHA)
        val stroke = BORDER_DP * unit
        val half = stroke / 2f
        val inner = max(0f, radius - half)
        onDrawWithContent {
            clipPath(clipShape) {
                drawRect(color = face)
                if (scan != null) drawRect(brush = scan)
                drawRect(brush = vignette)
            }
            drawContent()
            clipPath(clipShape) {
                drawRect(color = dark, topLeft = Offset.Zero, size = Size(width, depth))
                drawRect(color = dark, topLeft = Offset(0f, depth), size = Size(depth, height - depth))
                drawRect(color = light, topLeft = Offset(0f, height - depth), size = Size(width, depth))
                drawRect(color = light, topLeft = Offset(width - depth, 0f), size = Size(depth, height - depth))
            }
            drawRoundRect(
                color = border,
                topLeft = Offset(half, half),
                size = Size(width - stroke, height - stroke),
                cornerRadius = CornerRadius(inner, inner),
                style = Stroke(width = stroke)
            )
        }
    }
}

/** Kartu Phosphor (dipakai `VcCard` saat tema Phosphor CRT aktif). Klik, bila ada, mengikuti sudut panel (ripple terpotong). */
@Composable
internal fun PhosphorCard(
    modifier: Modifier,
    accent: Color?,
    onClick: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit
) {
    val scan = LocalPhosphorScan.current
    val inner = if (onClick != null) Modifier.fillMaxWidth().clickable(onClick = onClick) else Modifier.fillMaxWidth()
    Column(
        modifier = modifier.phosphorPanel(scan, accent).clip(PhosphorShapes.Panel).then(inner),
        content = content
    )
}

/**
 * Tombol mekanis taktil `.crt-btn` ([PhosphorComponent.BUTTON]): diam = permukaan terangkat + garis kuat + tinta fosfor; ditekan
 * (`.is-active`) = wash fosfor + tinta terang; sudut 2 dp. Pembungkus [Button] M3 (fokus, TalkBack, nonaktif tetap dari M3).
 */
@Composable
internal fun PhosphorButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val idle = rgb(PhosphorComponent.BUTTON.surfaceRgb)
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = PhosphorShapes.Control,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (pressed) rgb(PhosphorTone.PHOSPHOR_WASH) else idle,
            contentColor = if (pressed) rgb(PhosphorTone.INK_BRIGHT) else rgb(PhosphorComponent.BUTTON.contentRgb),
            disabledContainerColor = rgb(PhosphorTone.BG_SURFACE),
            disabledContentColor = rgb(PhosphorTone.INK_SECONDARY)
        ),
        border = BorderStroke(BORDER_DP.dp, rgb(PhosphorComponent.BUTTON.borderRgb)),
        interactionSource = source,
        content = content
    )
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

/** Badan navbar `.crt-bar` ([PhosphorComponent.BAR]): lempeng persegi permukaan terangkat + garis tepi kuat 1 dp, tanpa bayangan. */
internal fun Modifier.phosphorNavBody(): Modifier = drawWithCache {
    val width = size.width
    val height = size.height
    if (width <= 0f || height <= 0f) {
        onDrawBehind {}
    } else {
        val stroke = BORDER_DP * density
        val half = stroke / 2f
        val face = rgb(PhosphorComponent.BAR.surfaceRgb)
        val border = rgb(PhosphorComponent.BAR.borderRgb)
        onDrawBehind {
            drawRect(color = face)
            drawRect(
                color = border,
                topLeft = Offset(half, half),
                size = Size(width - stroke, height - stroke),
                style = Stroke(width = stroke)
            )
        }
    }
}

/** Sumur tab aktif navbar: kotak cekung (BG_RECESSED, sudut 2 dp) + garis kuat + garis fosfor tipis di dasar; mengikuti posisi [left]..[right]. */
internal fun DrawScope.drawPhosphorNavWell(left: Float, right: Float, insetY: Float) {
    val top = insetY
    val bottom = size.height - insetY
    if (right - left <= 0f || bottom <= top) return
    val radius = PhosphorTone.RADIUS_SM_DP * density
    val corner = CornerRadius(radius, radius)
    val stroke = BORDER_DP * density
    val half = stroke / 2f
    drawRoundRect(
        color = rgb(PhosphorTone.BG_RECESSED),
        topLeft = Offset(left, top),
        size = Size(right - left, bottom - top),
        cornerRadius = corner
    )
    drawRoundRect(
        color = rgb(PhosphorTone.BORDER_STRONG),
        topLeft = Offset(left + half, top + half),
        size = Size(right - left - stroke, bottom - top - stroke),
        cornerRadius = CornerRadius(max(0f, radius - half), max(0f, radius - half)),
        style = Stroke(width = stroke)
    )
    drawRect(
        color = rgb(PhosphorTone.ACCENT_PHOSPHOR).copy(alpha = PhosphorTone.GLOW_ALPHA * 2f),
        topLeft = Offset(left + radius, bottom - stroke * 2f),
        size = Size(max(0f, right - left - radius * 2f), stroke)
    )
}

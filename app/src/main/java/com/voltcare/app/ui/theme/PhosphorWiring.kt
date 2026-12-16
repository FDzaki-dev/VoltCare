package com.voltcare.app.ui.theme

import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.currentCompositeKeyHash
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.set
import kotlin.math.hypot
import kotlin.math.max

/**
 * Batch 1.0.91 (tema Phosphor CRT, FASE 2/2 = wiring) + Batch 1.0.92 (perbaikan: dekorasi hampa + efek kedalaman 3D bersama).
 * Phosphor kini memakai MESIN KEDALAMAN BERSAMA yang sama dengan tema relief (`ReliefEngine.kt` lewat pelukis `Klein*` di
 * `KleinRelief.kt`/`KleinWiring.kt`) dengan keluarga [PhosphorRelief.FAMILY]: lempeng timbul berekstrusi + bevel + garis kunci,
 * ornamen cekung bervariasi (ventilasi, angka tujuh-segmen, kisi speaker, tabung, alur, balok), lubang bekisting, latar sumur
 * titik-lenyap + tanda registrasi (kalibrasi CRT) + blok bezel, sumur aktif navbar, dan tombol dorong taktil (`KleinPushButton`
 * dipakai Dashboard). Yang khas Phosphor di berkas ini: bentuk bezel ([PhosphorOutline]), hiasan skala + lampu indikator
 * ([PhosphorDecor]), dan KACA CRT (scanline satu tile berulang + vignette radial) yang hanya MENGGELAPKAN dan digambar di belakang isi
 * (kontras teks tak turun), baik di setiap lempeng maupun di latar layar. Tanpa blur, tanpa bayangan Compose, tanpa animasi.
 */

/** Kuas scanline yang dibake sekali (diisi `VoltCareTheme` hanya saat Phosphor aktif); `null` = tanpa scanline. */
internal val LocalPhosphorScan = staticCompositionLocalOf<ShaderBrush?> { null }

/** Bentuk tema: panel 4 dp, kontrol (badge/sumur) 2 dp (panduan: sudut nyaris persegi). */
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

/** Titik bentuk bezel Phosphor ([PhosphorOutline]) sebagai poligon mesin relief. */
private fun phosphorOutlinePoints(w: Float, h: Float, unit: Float): List<KleinPt> =
    PhosphorOutline.polygon(w, h, unit).map { KleinPt(it.first, it.second) }

/** Bentuk Compose bezel Phosphor (klip isi + riak kartu). */
internal object PhosphorShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(kleinPolygonPath(phosphorOutlinePoints(size.width, size.height, density.density)))
}

/**
 * Hiasan khas Phosphor satu kartu: deret skala (graticule) di tepi atas + tiga lampu indikator (halo datar 22% + inti; mati = sumur cekung
 * bergaris). Semua hasil dihitung SEKARANG (sekali per ukuran); lambda hanya memutar ulang gambar. Kartu kecil -> tanpa hiasan.
 */
private fun phosphorDecorPainter(faceW: Float, faceH: Float, unit: Float, seed: Int): DrawScope.() -> Unit {
    if (!PhosphorDecor.visible(faceW / unit, faceH / unit)) {
        val none: DrawScope.() -> Unit = {}
        return none
    }
    val ticks = Path()
    for (tick in PhosphorDecor.ticks(faceW / unit)) {
        ticks.moveTo(tick.xDp * unit, PhosphorDecor.TICK_TOP_DP * unit)
        ticks.lineTo(tick.xDp * unit, (PhosphorDecor.TICK_TOP_DP + tick.lengthDp) * unit)
    }
    val leds = PhosphorDecor.leds(seed, faceW / unit)
    val tickColor = rgb(PhosphorTone.INK_MUTED)
    val phosphor = rgb(PhosphorTone.ACCENT_PHOSPHOR)
    val amber = rgb(PhosphorTone.ACCENT_AMBER)
    val off = rgb(PhosphorTone.BG_RECESSED)
    val offRing = rgb(PhosphorTone.BORDER_STRONG)
    val radius = PhosphorDecor.LED_RADIUS_DP * unit
    val draw: DrawScope.() -> Unit = {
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
 * Lempeng Phosphor di belakang isi kartu (mesin kedalaman bersama): dinding ekstrusi + wajah permukaan berbentuk bezel, ornamen cekung
 * bervariasi (0-2 dari benih), lubang bekisting, hiasan skala/lampu, lalu KACA CRT (scanline + vignette, terpotong wajah, di belakang isi),
 * isi, dan bingkai bevel DI ATAS isi. [accent] != null = kartu sorotan (ekstrusi 4 dp, bingkai aksen, wash aksen 14%). Ukuran node = wajah +
 * ekstrusi (pemanggil memberi padding akhir/bawah). Fungsi Modifier BIASA (bukan `@Composable`): `drawWithCache` di dalam fungsi
 * komposabel memicu SpotBugs (pelajaran Batch 1.0.78).
 */
internal fun Modifier.phosphorSlab(accent: Color?, seed: Int, scan: ShaderBrush?): Modifier {
    val family = PhosphorRelief.FAMILY
    val tier = if (accent != null) KleinSlabTier.HERO else KleinSlabTier.PLAIN
    return drawWithCache {
        val unit = density
        val extrude = tier.extrudeDp.dp.roundToPx().toFloat()
        val faceW = size.width - extrude
        val faceH = size.height - extrude
        if (faceW <= 0f || faceH <= 0f) {
            onDrawBehind {}
        } else {
            val points = phosphorOutlinePoints(faceW, faceH, unit)
            val surface = KleinTone.color(family.foundation.raised)
            val faceColor = if (accent != null) accent.copy(alpha = KleinReadability.ACCENT_WASH).compositeOver(surface) else surface
            val paint = kleinSlabPaint(points, tier, faceColor, unit, family.accent, family.foundation)
            val ties = KleinTies.rects(faceW, faceH, unit)
            val painters = KleinVariety.pick(seed, faceW, faceH, unit, kleinMarkKinds(family)).map { kleinMarkPainter(it, unit, family) }
            val decor = phosphorDecorPainter(faceW, faceH, unit, seed)
            val vignette = phosphorVignetteBrush(faceW, faceH)
            onDrawWithContent {
                drawKleinSlabBack(paint)
                for (painter in painters) painter(this)
                drawKleinTies(ties, unit, family)
                decor(this)
                clipPath(paint.face.path) {
                    if (scan != null) drawRect(brush = scan)
                    drawRect(brush = vignette)
                }
                drawContent()
                drawKleinSlabFrame(paint, unit)
            }
        }
    }
}

/** Kartu Phosphor (dipakai `VcCard` saat tema Phosphor CRT aktif). Klik, bila ada, mengikuti bentuk bezel (riak terpotong). */
@Composable
internal fun PhosphorCard(
    modifier: Modifier,
    accent: Color?,
    onClick: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit
) {
    val seed = currentCompositeKeyHash
    val scan = LocalPhosphorScan.current
    val tier = if (accent != null) KleinSlabTier.HERO else KleinSlabTier.PLAIN
    val inner = if (onClick != null) Modifier.fillMaxWidth().clickable(onClick = onClick) else Modifier.fillMaxWidth()
    Column(
        modifier = modifier
            .phosphorSlab(accent, seed, scan)
            .absolutePadding(right = tier.extrudeDp.dp, bottom = tier.extrudeDp.dp)
            .clip(PhosphorShape)
            .then(inner),
        content = content
    )
}

/**
 * Pembungkus latar Phosphor. Struktur (Box + [content]) SAMA untuk semua tema; hanya gambar latar yang bergantung [enabled], sehingga
 * berpindah tema tidak membuang state di bawahnya. Latar = latar relief bersama (kanvas + sumur titik-lenyap + tanda registrasi +
 * blok bezel + tanda silang) milik [PhosphorRelief.FAMILY], lalu kaca CRT layar penuh (scanline + vignette), semuanya direkam SEKALI.
 */
@Composable
internal fun PhosphorBackdrop(enabled: Boolean, content: @Composable () -> Unit) {
    val base = Modifier.fillMaxSize()
    Box(modifier = if (enabled) base.phosphorBackdropLayer(LocalReliefFamily.current, LocalPhosphorScan.current) else base) { content() }
}

/** Lapisan gambar latar (Modifier BIASA, bukan `@Composable`; alasan sama dengan [phosphorSlab]). */
internal fun Modifier.phosphorBackdropLayer(family: ReliefFamily, scan: ShaderBrush?): Modifier = drawWithCache {
    val unit = density
    val paint = kleinBackdropPaint(size.width, size.height, unit, family)
    val vignette = phosphorVignetteBrush(size.width, size.height)
    onDrawBehind {
        drawKleinBackdrop(paint, unit)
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

/** Badan navbar `.crt-bar` ([PhosphorComponent.BAR]) = lempeng NAV mesin bersama (ekstrusi 3 dp + bevel) berbentuk bezel; sumur aktif digambar terpisah. */
internal fun Modifier.phosphorNavBody(): Modifier = drawWithCache {
    val unit = density
    val family = PhosphorRelief.FAMILY
    val extrude = KleinSlabTier.NAV.extrudeDp.dp.roundToPx().toFloat()
    val faceW = size.width - extrude
    val faceH = size.height - extrude
    if (faceW <= 0f || faceH <= 0f) {
        onDrawBehind {}
    } else {
        val points = phosphorOutlinePoints(faceW, faceH, unit)
        val face = KleinTone.color(family.foundation.raised)
        val paint = kleinSlabPaint(points, KleinSlabTier.NAV, face, unit, family.accent, family.foundation)
        onDrawBehind {
            drawKleinSlabBack(paint)
            drawKleinSlabFrame(paint, unit)
        }
    }
}

/**
 * Sumur tab aktif navbar = cekungan aksen mesin bersama (`drawKleinNavWell`, keluarga Phosphor) + garis fosfor tipis di dasar; mengikuti
 * posisi [left]..[right].
 */
internal fun DrawScope.drawPhosphorNavWell(left: Float, right: Float, insetY: Float) {
    drawKleinNavWell(left, right, insetY, density, PhosphorRelief.FAMILY)
    val bottom = size.height - KleinSpec.NAV_EXTRUDE_DP * density - insetY
    val lip = ReliefSpec.RECESS_BORDER_RIM_DP * density
    val inset = PhosphorTone.RADIUS_SM_DP * density * 2f
    if (right - left <= inset * 2f || bottom <= insetY) return
    drawRect(
        color = rgb(PhosphorTone.ACCENT_PHOSPHOR).copy(alpha = PhosphorTone.GLOW_ALPHA * 2f),
        topLeft = Offset(left + inset, bottom - lip - density),
        size = Size(right - left - inset * 2f, density)
    )
}

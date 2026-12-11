package com.voltcare.app.ui.theme

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Batch 1.0.29 (tema Glass Burgundy): ornamen ukiran CEKUNG 3D untuk latar. Batch 1.0.31: relief DITENANGKAN (dua motif kecil di
 * sudut, kontras rendah; paku/jalur sirkuit/jari-jari kipas dihapus) + anggaran keterbacaan [GlassReadability] yang diuji.
 * Berkas ini tiga lapis:
 *  1. [GlassGeometry] = geometri MURNI (tanpa Android/Compose, diuji di `GlassThemeTest`): daftar bentuk dalam piksel.
 *  2. [GlassReadability] = matematika kontras MURNI (anggaran: teks harus terbaca di titik relief paling terang).
 *  3. [GlassBackdropRenderer] = pelukis `android.graphics` yang menggambar gradien latar + seluruh relief SATU KALI ke
 *     satu `Bitmap` seukuran layar (di `Dispatchers.Default`, bukan Main). Sesudahnya latar hanya `drawImage` satu
 *     tekstur per frame: tanpa blur/shader/shadow realtime, jadi beban GPU nyaris nol (guard GPU).
 */
internal sealed interface OrnamentShape {
    /** Lingkaran berongga (garis tebal [width]) berpusat di ([cx], [cy]). */
    data class Ring(val cx: Float, val cy: Float, val radius: Float, val width: Float) : OrnamentShape

    /** Titik penuh (paku/pad). */
    data class Dot(val cx: Float, val cy: Float, val radius: Float) : OrnamentShape

    /** Garis dengan ujung bulat. */
    data class Segment(val x0: Float, val y0: Float, val x1: Float, val y1: Float, val width: Float) : OrnamentShape

    /** Poligon penuh (mis. petir). */
    data class Poly(val points: List<Pair<Float, Float>>) : OrnamentShape
}

/** Kotak piksel `[left, right) x [top, bottom)` di dalam kanvas. */
internal data class PixelBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/** Sekelompok bentuk yang diukir bersama; tiap kelompok memakai lapisan kerja sebesar kotak pembatasnya (hemat memori). */
internal class OrnamentGroup(val name: String, val shapes: List<OrnamentShape>) {

    /** Kotak pembatas seluruh bentuk + [margin], dijepit ke kanvas; null bila kosong atau seluruhnya di luar kanvas. */
    fun bounds(margin: Float, canvasWidth: Int, canvasHeight: Int): PixelBounds? {
        if (shapes.isEmpty()) return null
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        fun include(x: Float, y: Float, pad: Float) {
            minX = min(minX, x - pad)
            minY = min(minY, y - pad)
            maxX = max(maxX, x + pad)
            maxY = max(maxY, y + pad)
        }
        for (shape in shapes) {
            when (shape) {
                is OrnamentShape.Ring -> include(shape.cx, shape.cy, shape.radius + shape.width / 2f)
                is OrnamentShape.Dot -> include(shape.cx, shape.cy, shape.radius)
                is OrnamentShape.Segment -> {
                    include(shape.x0, shape.y0, shape.width / 2f)
                    include(shape.x1, shape.y1, shape.width / 2f)
                }
                is OrnamentShape.Poly -> shape.points.forEach { (x, y) -> include(x, y, 0f) }
            }
        }
        val left = max(0, floor(minX - margin).toInt())
        val top = max(0, floor(minY - margin).toInt())
        val right = min(canvasWidth, ceil(maxX + margin).toInt())
        val bottom = min(canvasHeight, ceil(maxY + margin).toInt())
        return if (right > left && bottom > top) PixelBounds(left, top, right, bottom) else null
    }
}

/**
 * Tata letak ornamen untuk kanvas [w] x [h] (semua ukuran relatif lebar layar supaya identik lintas densitas):
 * piringan "dial tegangan" kecil + petir yang separuh keluar dari sudut kanan-atas, dan tiga busur tipis di sudut
 * kiri-bawah. Sengaja hanya dua motif di sudut (bukan lagi menyapu layar): teks tidak boleh bertumpuk dengan relief.
 * Cahaya dianggap datang dari kiri-atas.
 */
internal object GlassGeometry {

    /** Kedalaman relief = rasio x lebar layar (Batch 1.0.31: 0,0058 -> 0,0042; relief tebal dinilai norak). */
    private const val RELIEF_DEPTH_RATIO = 0.0042f

    private const val DIAL_TICKS = 36
    private const val DIAL_MAJOR_EVERY = 6
    private const val BOLT_SCALE = 0.8f

    // (radius, tebal alur) dalam satuan lebar layar.
    private val DIAL_RINGS = listOf(0.09f to 0.006f, 0.17f to 0.004f, 0.26f to 0.006f)
    private val FAN_RINGS = listOf(0.22f to 0.005f, 0.34f to 0.004f, 0.46f to 0.005f)
    private val BOLT = listOf(
        0.012f to -0.085f, -0.045f to 0.012f, -0.004f to 0.012f,
        -0.016f to 0.085f, 0.045f to -0.020f, 0.004f to -0.020f
    )

    fun reliefDepth(width: Float): Float = width * RELIEF_DEPTH_RATIO

    fun build(w: Float, h: Float): List<OrnamentGroup> = listOf(dial(w, h), fan(w, h))

    private fun dial(w: Float, h: Float): OrnamentGroup {
        val cx = 0.88f * w
        val cy = 0.075f * h
        val shapes = ArrayList<OrnamentShape>()
        for ((radius, width) in DIAL_RINGS) shapes += OrnamentShape.Ring(cx, cy, radius * w, width * w)
        for (i in 0 until DIAL_TICKS) {
            val angle = 2.0 * PI * i / DIAL_TICKS
            val major = i % DIAL_MAJOR_EVERY == 0
            val r0 = 0.115f * w
            val r1 = (if (major) 0.155f else 0.140f) * w
            val c = cos(angle).toFloat()
            val s = sin(angle).toFloat()
            shapes += OrnamentShape.Segment(
                cx + r0 * c, cy + r0 * s, cx + r1 * c, cy + r1 * s,
                (if (major) 0.005f else 0.0035f) * w
            )
        }
        shapes += OrnamentShape.Poly(BOLT.map { (px, py) -> (cx + px * BOLT_SCALE * w) to (cy + py * BOLT_SCALE * w) })
        return OrnamentGroup("dial", shapes)
    }

    private fun fan(w: Float, h: Float): OrnamentGroup {
        val cx = -0.02f * w
        val cy = 0.99f * h
        val shapes = ArrayList<OrnamentShape>()
        for ((radius, width) in FAN_RINGS) shapes += OrnamentShape.Ring(cx, cy, radius * w, width * w)
        return OrnamentGroup("fan", shapes)
    }
}

private const val OUTER_OFFSET = 0.9f
private const val SIGMA_OCCLUSION = 0.9f
private const val SIGMA_LIP = 0.45f
private const val SIGMA_INNER_SHADOW = 0.55f
private const val SIGMA_INNER_LIGHT = 0.45f
private const val MARGIN_FACTOR = 4f

// Batch 1.0.31: alfa cahaya (LIP/LIGHT) <= 0,14 = batas keterbacaan teks redup (4,5:1) di titik relief terterang; lihat GlassReadability.
private const val OCCLUSION_ALPHA = 0.12f
private const val LIP_ALPHA = 0.10f
private const val FLOOR_ALPHA = 0.22f
private const val SHADOW_ALPHA = 0.55f
private const val LIGHT_ALPHA = 0.14f

// Bayangan = burgundy-hitam hangat; cahaya = biru-abu dingin redup (hangat vs dingin = kesan kaca + relief, tanpa kilau).
private val OCCLUSION_COLOR = 0xFF14030C.toInt()
private val LIP_COLOR = 0xFFB4C8E0.toInt()
private val FLOOR_COLOR = 0xFF15030D.toInt()
private val SHADOW_COLOR = 0xFF0A0106.toInt()
private val LIGHT_COLOR = 0xFFB4C8E0.toInt()

private val BASE_STOPS = intArrayOf(0xFF3E0C20.toInt(), 0xFF220716.toInt(), 0xFF0C0F2E.toInt())

// (cx, cy, radius) relatif lebar/tinggi/lebar layar; warna RGB; alpha puncak.
private class Glow(val cx: Float, val cy: Float, val radius: Float, val rgb: Int, val alpha: Float)

private val GLOWS = listOf(
    Glow(0.88f, 0.07f, 0.85f, 0xB01B45, 0.60f),
    Glow(0.02f, 0.60f, 0.75f, 0x2AB2E0, 0.22f),
    Glow(0.95f, 0.88f, 0.85f, 0x6A5AE6, 0.26f),
    Glow(0.45f, 0.30f, 0.55f, 0x1FC4B0, 0.07f)
)

/**
 * Anggaran keterbacaan tema Glass (Batch 1.0.31, murni JVM, diuji di `GlassThemeTest`). Sumber tunggal warna teks dan tint
 * kartu; kasus terburuk = titik relief TERTERANG ([LIGHT_COLOR] pada alfa [LIGHT_ALPHA]/[LIP_ALPHA] tertinggi) di atas
 * puncak cahaya latar terkuat ([GLOWS] pertama). Kartu menutupi titik itu dengan tint + kilau; teks di luar kartu (header,
 * paragraf bebas) terkena titik itu langsung. Batas WCAG AA teks biasa = 4,5:1.
 */
internal object GlassReadability {
    const val TEXT_PRIMARY_RGB = 0xF6EAF0
    const val TEXT_MUTED_RGB = 0xD2BDC8
    const val AA_MIN_CONTRAST = 4.5

    /** Tint gelap kartu kaca (ARGB). 0xA0 = ~63% (Batch 1.0.31; sebelumnya 0x47 = 28% sehingga relief menembus teks). */
    val CARD_TINT_ARGB: Int = 0xA014030C.toInt()

    /** Kilau putih tipis di bagian atas kartu (ARGB). */
    val CARD_SHEEN_ARGB: Int = 0x14FFFFFF

    private const val RED_SHIFT = 16
    private const val GREEN_SHIFT = 8
    private const val BYTE = 0xFF
    private const val LINEAR_KNEE = 0.03928
    private const val LINEAR_SLOPE = 12.92
    private const val GAMMA_OFFSET = 0.055
    private const val GAMMA_SCALE = 1.055
    private const val GAMMA = 2.4
    private const val LUMA_R = 0.2126
    private const val LUMA_G = 0.7152
    private const val LUMA_B = 0.0722
    private const val FLARE = 0.05

    /** [fgArgb] (alfa dikalikan [extraAlpha]) di atas warna opak [bgRgb] -> warna RGB opak. */
    fun blend(fgArgb: Int, bgRgb: Int, extraAlpha: Float = 1f): Int {
        val a = ((fgArgb ushr 24) and BYTE) / 255f * extraAlpha
        fun channel(shift: Int): Int {
            val f = (fgArgb shr shift) and BYTE
            val b = (bgRgb shr shift) and BYTE
            return (f * a + b * (1f - a)).roundToInt().coerceIn(0, BYTE)
        }
        return (channel(RED_SHIFT) shl RED_SHIFT) or (channel(GREEN_SHIFT) shl GREEN_SHIFT) or channel(0)
    }

    private fun linear(c: Int): Double {
        val s = c / 255.0
        return if (s <= LINEAR_KNEE) s / LINEAR_SLOPE else ((s + GAMMA_OFFSET) / GAMMA_SCALE).pow(GAMMA)
    }

    private fun luminance(rgb: Int): Double =
        LUMA_R * linear((rgb shr RED_SHIFT) and BYTE) +
            LUMA_G * linear((rgb shr GREEN_SHIFT) and BYTE) +
            LUMA_B * linear(rgb and BYTE)

    /** Rasio kontras WCAG 2.x antara dua warna RGB opak (>= 1). */
    fun contrast(aRgb: Int, bRgb: Int): Double {
        val la = luminance(aRgb)
        val lb = luminance(bRgb)
        return (max(la, lb) + FLARE) / (min(la, lb) + FLARE)
    }

    /** Titik latar terterang TANPA kartu: relief terterang di atas puncak cahaya latar terkuat. */
    fun worstBareSurface(): Int {
        val glow = GLOWS.first()
        val glowPeak = withAlphaBits(glow.rgb, glow.alpha)
        val base = blend(glowPeak, BASE_STOPS[0] and 0xFFFFFF)
        val light = withAlphaBits(LIGHT_COLOR and 0xFFFFFF, max(LIGHT_ALPHA, LIP_ALPHA))
        return blend(light, base)
    }

    /** Permukaan kartu terburuk: [worstBareSurface] ditutup tint kartu + kilau. */
    fun worstCardSurface(): Int = blend(CARD_SHEEN_ARGB, blend(CARD_TINT_ARGB, worstBareSurface()))

    private fun withAlphaBits(rgb: Int, alpha: Float): Int =
        (rgb and 0x00FFFFFF) or ((alpha * 255f).roundToInt().coerceIn(0, BYTE) shl 24)
}

/** Melukis latar Glass Burgundy lengkap (gradien + cahaya + relief) ke SATU bitmap. Panggil dari thread latar. */
internal object GlassBackdropRenderer {

    fun render(width: Int, height: Int): Bitmap {
        val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = width.toFloat()
        val h = height.toFloat()
        paintBase(canvas, w, h)
        val depth = GlassGeometry.reliefDepth(w)
        for (group in GlassGeometry.build(w, h)) {
            val box = group.bounds(depth * MARGIN_FACTOR, width, height) ?: continue
            engrave(canvas, group, box, depth)
        }
        return bitmap
    }

    private fun paintBase(canvas: Canvas, w: Float, h: Float) {
        // Gradien diagonal t = 0,45 x/w + 0,55 y/h (burgundy tua -> ungu-tinta -> biru malam dingin).
        val gx = 0.45f / w
        val gy = 0.55f / h
        val norm = gx * gx + gy * gy
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, gx / norm, gy / norm, BASE_STOPS, floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, paint)
        for (glow in GLOWS) {
            val peak = withAlpha(glow.rgb, glow.alpha)
            val mid = withAlpha(glow.rgb, glow.alpha * 0.25f)
            val none = withAlpha(glow.rgb, 0f)
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            glowPaint.shader = RadialGradient(
                glow.cx * w, glow.cy * h, glow.radius * w,
                intArrayOf(peak, mid, none), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, glowPaint)
        }
    }

    /**
     * Ukiran cekung: lantai alur gelap; bayangan dalam di dinding kiri-atas (menghadap jauh dari cahaya); cahaya dingin
     * di dinding kanan-bawah (menghadap cahaya); bibir terang tipis di luar tepi kanan-bawah; oklusi lembut di luar
     * tepi kiri-atas. Semua dari satu mask bentuk yang digeser (aljabar alfa), lalu diburamkan SEKALI di sini.
     */
    private fun engrave(target: Canvas, group: OrnamentGroup, box: PixelBounds, depth: Float) {
        val mask = createBitmap(box.width, box.height, Bitmap.Config.ARGB_8888)
        val region = createBitmap(box.width, box.height, Bitmap.Config.ARGB_8888)
        val layer = createBitmap(box.width, box.height, Bitmap.Config.ARGB_8888)
        try {
            drawShapes(Canvas(mask), group.shapes, -box.left.toFloat(), -box.top.toFloat())
            val ox = box.left.toFloat()
            val oy = box.top.toFloat()
            val dstOut = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
            val dstIn = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
            val outer = depth * OUTER_OFFSET

            carveRegion(region, mask, -outer, -outer, true, dstOut)
            stamp(target, region, ox, oy, depth * SIGMA_OCCLUSION, OCCLUSION_COLOR, OCCLUSION_ALPHA)

            carveRegion(region, mask, outer, outer, true, dstOut)
            stamp(target, region, ox, oy, depth * SIGMA_LIP, LIP_COLOR, LIP_ALPHA)

            val floorPaint = Paint()
            floorPaint.colorFilter = PorterDuffColorFilter(FLOOR_COLOR, PorterDuff.Mode.SRC_IN)
            floorPaint.alpha = (FLOOR_ALPHA * 255f).roundToInt()
            target.drawBitmap(mask, ox, oy, floorPaint)

            carveRegion(region, mask, depth, depth, false, dstOut)
            stampInside(target, region, mask, layer, ox, oy, depth * SIGMA_INNER_SHADOW, SHADOW_COLOR, SHADOW_ALPHA, dstIn)

            carveRegion(region, mask, -depth, -depth, false, dstOut)
            stampInside(target, region, mask, layer, ox, oy, depth * SIGMA_INNER_LIGHT, LIGHT_COLOR, LIGHT_ALPHA, dstIn)
        } finally {
            mask.recycle()
            region.recycle()
            layer.recycle()
        }
    }

    /**
     * Isi [region] dengan selisih mask: `outside = false` -> mask dikurangi mask yang digeser (jalur DALAM sisi lawan
     * arah geser); `outside = true` -> mask tergeser dikurangi mask (jalur LUAR searah geser).
     */
    private fun carveRegion(region: Bitmap, mask: Bitmap, dx: Float, dy: Float, outside: Boolean, dstOut: Paint) {
        region.eraseColor(Color.TRANSPARENT)
        val c = Canvas(region)
        if (outside) {
            c.drawBitmap(mask, dx, dy, null)
            c.drawBitmap(mask, 0f, 0f, dstOut)
        } else {
            c.drawBitmap(mask, 0f, 0f, null)
            c.drawBitmap(mask, dx, dy, dstOut)
        }
    }

    /** Gambar [source] diburamkan (sigma gaussian ~ [sigma] px) berwarna [rgb] pada [target], titik asal ([ox], [oy]). */
    private fun stamp(target: Canvas, source: Bitmap, ox: Float, oy: Float, sigma: Float, rgb: Int, alpha: Float) {
        val offset = IntArray(2)
        val blurPaint = Paint()
        blurPaint.maskFilter = BlurMaskFilter(radiusForSigma(sigma), BlurMaskFilter.Blur.NORMAL)
        val blurred = source.extractAlpha(blurPaint, offset)
        val paint = Paint()
        paint.color = rgb or OPAQUE
        paint.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
        target.drawBitmap(blurred, ox + offset[0], oy + offset[1], paint)
        blurred.recycle()
    }

    /** Seperti [stamp] tetapi hanya di dalam [mask] (lewat lapisan sementara [layer] + DST_IN). */
    private fun stampInside(
        target: Canvas,
        region: Bitmap,
        mask: Bitmap,
        layer: Bitmap,
        ox: Float,
        oy: Float,
        sigma: Float,
        rgb: Int,
        alpha: Float,
        dstIn: Paint
    ) {
        layer.eraseColor(Color.TRANSPARENT)
        val lc = Canvas(layer)
        stamp(lc, region, 0f, 0f, sigma, rgb, alpha)
        lc.drawBitmap(mask, 0f, 0f, dstIn)
        target.drawBitmap(layer, ox, oy, null)
    }

    private fun drawShapes(canvas: Canvas, shapes: List<OrnamentShape>, dx: Float, dy: Float) {
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG)
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeJoin = Paint.Join.ROUND
        stroke.color = Color.WHITE
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fill.style = Paint.Style.FILL
        fill.color = Color.WHITE
        for (shape in shapes) {
            when (shape) {
                is OrnamentShape.Ring -> {
                    stroke.strokeWidth = shape.width
                    canvas.drawCircle(shape.cx + dx, shape.cy + dy, shape.radius, stroke)
                }
                is OrnamentShape.Dot -> canvas.drawCircle(shape.cx + dx, shape.cy + dy, shape.radius, fill)
                is OrnamentShape.Segment -> {
                    stroke.strokeWidth = shape.width
                    canvas.drawLine(shape.x0 + dx, shape.y0 + dy, shape.x1 + dx, shape.y1 + dy, stroke)
                }
                is OrnamentShape.Poly -> {
                    val path = Path()
                    shape.points.forEachIndexed { index, (x, y) ->
                        if (index == 0) path.moveTo(x + dx, y + dy) else path.lineTo(x + dx, y + dy)
                    }
                    path.close()
                    canvas.drawPath(path, fill)
                }
            }
        }
    }

    /** Skia: sigma = 0,57735 x radius + 0,5. */
    private fun radiusForSigma(sigma: Float): Float = max(1f, (sigma - 0.5f) / 0.57735f)

    private val OPAQUE = 0xFF000000.toInt()

    private fun withAlpha(rgb: Int, alpha: Float): Int =
        (rgb and 0x00FFFFFF) or ((alpha * 255f).roundToInt().coerceIn(0, 255) shl 24)
}

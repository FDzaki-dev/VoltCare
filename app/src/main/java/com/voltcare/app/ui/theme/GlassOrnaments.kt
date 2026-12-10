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
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Batch 1.0.29 (tema Glass Burgundy): ornamen ukiran CEKUNG 3D untuk latar. Berkas ini dua lapis:
 *  1. [GlassGeometry] = geometri MURNI (tanpa Android/Compose, diuji di `GlassThemeTest`): daftar bentuk dalam piksel.
 *  2. [GlassBackdropRenderer] = pelukis `android.graphics` yang menggambar gradien latar + seluruh relief SATU KALI ke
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
 * piringan "dial tegangan" + petir di kanan-atas, kipas art-deco di kiri-bawah, jalur sirkuit di tepi kanan,
 * dan matriks paku di kiri-tengah. Cahaya dianggap datang dari kiri-atas.
 */
internal object GlassGeometry {

    /** Kedalaman relief = rasio x lebar layar (kuat sengaja: relief tipis dinilai "kurang timbul" di tema lain). */
    private const val RELIEF_DEPTH_RATIO = 0.0058f

    private const val DIAL_TICKS = 96
    private const val DIAL_MAJOR_EVERY = 6

    // (radius, tebal alur) dalam satuan lebar layar.
    private val DIAL_RINGS = listOf(
        0.12f to 0.010f, 0.175f to 0.006f, 0.30f to 0.010f,
        0.345f to 0.006f, 0.47f to 0.012f, 0.52f to 0.006f
    )
    private val FAN_RINGS = listOf(
        0.22f to 0.007f, 0.30f to 0.005f, 0.42f to 0.009f, 0.50f to 0.005f, 0.62f to 0.010f
    )
    private val BOLT = listOf(
        0.012f to -0.085f, -0.045f to 0.012f, -0.004f to 0.012f,
        -0.016f to 0.085f, 0.045f to -0.020f, 0.004f to -0.020f
    )

    fun reliefDepth(width: Float): Float = width * RELIEF_DEPTH_RATIO

    fun build(w: Float, h: Float): List<OrnamentGroup> = listOf(dial(w, h), fan(w, h), trace(w, h), rivets(w, h))

    private fun dial(w: Float, h: Float): OrnamentGroup {
        val cx = 0.80f * w
        val cy = 0.12f * h
        val shapes = ArrayList<OrnamentShape>()
        for ((radius, width) in DIAL_RINGS) shapes += OrnamentShape.Ring(cx, cy, radius * w, width * w)
        for (i in 0 until DIAL_TICKS) {
            val angle = 2.0 * PI * i / DIAL_TICKS
            val major = i % DIAL_MAJOR_EVERY == 0
            val r0 = 0.205f * w
            val r1 = (if (major) 0.285f else 0.250f) * w
            val c = cos(angle).toFloat()
            val s = sin(angle).toFloat()
            shapes += OrnamentShape.Segment(
                cx + r0 * c, cy + r0 * s, cx + r1 * c, cy + r1 * s,
                (if (major) 0.007f else 0.0045f) * w
            )
        }
        shapes += OrnamentShape.Poly(BOLT.map { (px, py) -> (cx + px * w) to (cy + py * w) })
        return OrnamentGroup("dial", shapes)
    }

    private fun fan(w: Float, h: Float): OrnamentGroup {
        val cx = -0.02f * w
        val cy = 0.99f * h
        val shapes = ArrayList<OrnamentShape>()
        for ((radius, width) in FAN_RINGS) shapes += OrnamentShape.Ring(cx, cy, radius * w, width * w)
        for (i in 1..11) {
            val angle = -PI / 2.0 * i / 12.0
            val c = cos(angle).toFloat()
            val s = sin(angle).toFloat()
            shapes += OrnamentShape.Segment(
                cx + 0.22f * w * c, cy + 0.22f * w * s, cx + 0.62f * w * c, cy + 0.62f * w * s, 0.0045f * w
            )
        }
        return OrnamentGroup("fan", shapes)
    }

    private fun trace(w: Float, h: Float): OrnamentGroup {
        val xa = 0.935f * w
        val xb = 0.865f * w
        val pts = listOf(
            xa to 0.40f * h, xa to 0.47f * h, xb to 0.50f * h,
            xb to 0.58f * h, xa to 0.61f * h, xa to 0.70f * h
        )
        val shapes = ArrayList<OrnamentShape>()
        for (i in 0 until pts.size - 1) {
            shapes += OrnamentShape.Segment(pts[i].first, pts[i].second, pts[i + 1].first, pts[i + 1].second, 0.0075f * w)
        }
        for (i in intArrayOf(0, 2, 4, pts.size - 1)) {
            shapes += OrnamentShape.Ring(pts[i].first, pts[i].second, 0.018f * w, 0.0075f * w)
        }
        return OrnamentGroup("trace", shapes)
    }

    private fun rivets(w: Float, h: Float): OrnamentGroup {
        val shapes = ArrayList<OrnamentShape>()
        for (row in 0 until 4) {
            for (col in 0 until 3) {
                shapes += OrnamentShape.Dot((0.07f + 0.035f * col) * w, (0.44f + 0.02f * row) * h, 0.0075f * w)
            }
        }
        return OrnamentGroup("rivets", shapes)
    }
}

private const val OUTER_OFFSET = 0.9f
private const val SIGMA_OCCLUSION = 0.9f
private const val SIGMA_LIP = 0.45f
private const val SIGMA_INNER_SHADOW = 0.55f
private const val SIGMA_INNER_LIGHT = 0.45f
private const val MARGIN_FACTOR = 4f

private const val OCCLUSION_ALPHA = 0.22f
private const val LIP_ALPHA = 0.50f
private const val FLOOR_ALPHA = 0.50f
private const val SHADOW_ALPHA = 0.95f
private const val LIGHT_ALPHA = 0.72f

// Bayangan = burgundy-hitam hangat; cahaya = biru es dingin (hangat vs dingin = kesan kaca + relief).
private val OCCLUSION_COLOR = 0xFF14030C.toInt()
private val LIP_COLOR = 0xFF9FDDFF.toInt()
private val FLOOR_COLOR = 0xFF15030D.toInt()
private val SHADOW_COLOR = 0xFF0A0106.toInt()
private val LIGHT_COLOR = 0xFFBFEFFF.toInt()

private val BASE_STOPS = intArrayOf(0xFF3E0C20.toInt(), 0xFF220716.toInt(), 0xFF0C0F2E.toInt())

// (cx, cy, radius) relatif lebar/tinggi/lebar layar; warna RGB; alpha puncak.
private class Glow(val cx: Float, val cy: Float, val radius: Float, val rgb: Int, val alpha: Float)

private val GLOWS = listOf(
    Glow(0.88f, 0.07f, 0.85f, 0xB01B45, 0.60f),
    Glow(0.02f, 0.60f, 0.75f, 0x2AB2E0, 0.22f),
    Glow(0.95f, 0.88f, 0.85f, 0x6A5AE6, 0.26f),
    Glow(0.45f, 0.30f, 0.55f, 0x1FC4B0, 0.07f)
)

/** Melukis latar Glass Burgundy lengkap (gradien + cahaya + relief) ke SATU bitmap. Panggil dari thread latar. */
internal object GlassBackdropRenderer {

    fun render(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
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
        val mask = Bitmap.createBitmap(box.width, box.height, Bitmap.Config.ARGB_8888)
        val region = Bitmap.createBitmap(box.width, box.height, Bitmap.Config.ARGB_8888)
        val layer = Bitmap.createBitmap(box.width, box.height, Bitmap.Config.ARGB_8888)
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
        val blurred = source.extractAlpha(blurPaint, offset) ?: return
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

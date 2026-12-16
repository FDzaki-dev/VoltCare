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
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import java.lang.ref.SoftReference
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * Batch 1.0.57-1.0.60 (tema Cosmic Orange; Batch 1.0.88 + meteor dan satelit orbit): pelukis `android.graphics` yang menggambar langit (gradien + nebula + bintang + planet/
 * bulan berbayang + relief sumur) SATU KALI ke bitmap seukuran layar, dan enam SPRITE relief kecil (satu per CosmicVariant) untuk
 * di depan kartu. Dipanggil dari thread latar (`Dispatchers.Default`), tidak pernah dari Main. Setelah di-bake, runtime hanya
 * `drawImage` (tanpa blur/shader/shadow realtime). Dipanggil dari `CosmicBackdrop` (`CosmicTheme.kt`).
 */
/** Kumpulan enam varian sprite relief depan kartu; satu bitmap per [CosmicVariant]. */
internal class CosmicSpritePool(val densityKey: Int, val sprites: Map<CosmicVariant, Bitmap>)

/**
 * Cache satu slot per jenis (ukuran/densitas terakhir). `SoftReference`: sistem boleh melepasnya saat memori sempit, lalu
 * di-bake ulang. Bitmap di cache TIDAK PERNAH di-`recycle()` (dipakai bersama banyak kartu).
 */
internal object CosmicBakeCache {
    private class SkyEntry(val width: Int, val height: Int, val image: SoftReference<Bitmap>)

    private class PoolEntry(val densityKey: Int, val pool: SoftReference<CosmicSpritePool>)

    private val sky = AtomicReference<SkyEntry?>(null)
    private val pool = AtomicReference<PoolEntry?>(null)

    fun sky(width: Int, height: Int): Bitmap? {
        val entry = sky.get() ?: return null
        return if (entry.width == width && entry.height == height) entry.image.get() else null
    }

    fun putSky(width: Int, height: Int, image: Bitmap) {
        sky.set(SkyEntry(width, height, SoftReference(image)))
    }

    fun pool(densityKey: Int): CosmicSpritePool? {
        val entry = pool.get() ?: return null
        return if (entry.densityKey == densityKey) entry.pool.get() else null
    }

    fun putPool(value: CosmicSpritePool) {
        pool.set(PoolEntry(value.densityKey, SoftReference(value)))
    }
}

internal object CosmicBaker {
    private const val OUTER_OFFSET = 0.9f
    private const val SIGMA_OCCLUSION = 0.9f
    private const val SIGMA_LIP = 0.45f
    private const val SIGMA_INNER_SHADOW = 0.55f
    private const val SIGMA_INNER_LIGHT = 0.45f
    private const val MARGIN_FACTOR = 4f
    private const val GLOW_MID_STOP = 0.5f
    private const val DENSITY_KEY_SCALE = 100f
    private const val BYTE = 255f
    private const val CRATER_DEPTH_RATIO = 0.8f
    private const val BRIGHT_HALO_DP = 6f
    private const val BRIGHT_HALO_ALPHA = 0.22f
    private const val BRIGHT_GLINT_DP = 8f
    private const val BRIGHT_GLINT_ALPHA = 90
    private const val BRIGHT_CORE_ALPHA = 190
    private const val BRIGHT_CORE_DP = 1.1f
    private const val GLINT_STROKE_DP = 0.6f
    private const val METEOR_CORE_ALPHA = 200
    private const val METEOR_CORE_RATIO = 1.1f
    private const val SATELLITE_HALO_ALPHA = 0.20f
    private const val SATELLITE_CORE_ALPHA = 210
    private const val PIXEL_CENTER = 0.5f
    private const val SKIA_SIGMA_BIAS = 0.5f
    private const val SKIA_SIGMA_SLOPE = 0.57735f

    private val OPAQUE = 0xFF000000.toInt()

    /** Kunci cache sprite dari densitas (dua desimal). */
    fun densityKey(density: Float): Int = (density * DENSITY_KEY_SCALE).roundToInt()

    /** Langit lengkap (gradien + cahaya + bintang + relief) dari cache, atau dilukis lalu disimpan. Panggil dari thread latar. */
    fun backdropCached(width: Int, height: Int): Bitmap {
        CosmicBakeCache.sky(width, height)?.let { return it }
        val fresh = renderBackdrop(width, height)
        CosmicBakeCache.putSky(width, height, fresh)
        return fresh
    }

    /** Kumpulan enam varian sprite depan dari cache, atau dilukis lalu disimpan. Panggil dari thread latar. */
    fun poolCached(density: Float): CosmicSpritePool {
        val key = densityKey(density)
        CosmicBakeCache.pool(key)?.let { return it }
        val fresh = renderPool(density, key)
        CosmicBakeCache.putPool(fresh)
        return fresh
    }

    fun renderPool(density: Float, key: Int = densityKey(density)): CosmicSpritePool {
        val depth = CosmicFrontGeometry.frontDepth(density)
        val sprites = LinkedHashMap<CosmicVariant, Bitmap>()
        for (variant in CosmicVariant.entries) {
            sprites[variant] = bakeSprite(
                CosmicVariantGeometry.group(variant, density), CosmicVariantGeometry.spritePx(variant, density), depth
            )
        }
        return CosmicSpritePool(key, sprites)
    }

    fun renderBackdrop(width: Int, height: Int): Bitmap {
        val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = width.toFloat()
        val h = height.toFloat()
        paintBase(canvas, w, h)
        paintNebula(canvas, width, height)
        paintStars(canvas, CosmicSkyGeometry.stars(w, h, emptyList()), CosmicSkyGeometry.brightStars(w, h), w)
        paintMeteors(canvas, CosmicMeteors.layout(w, h))
        val planetR = CosmicBodies.planetR(w)
        paintSphere(canvas, CosmicSphere.PLANET, CosmicBodies.planetCx(w), CosmicBodies.planetCy(w), planetR, width, height)
        paintSphere(canvas, CosmicSphere.MOON, CosmicBodies.moonCx(w), CosmicBodies.moonCy(h), CosmicBodies.moonR(w), width, height)
        val depth = CosmicSkyGeometry.reliefDepth(w)
        for (group in CosmicSkyGeometry.build(w, h)) {
            val box = group.bounds(depth * MARGIN_FACTOR, width, height) ?: continue
            val groupDepth = if (group.name == "sky-orbits") depth else depth * CRATER_DEPTH_RATIO
            engrave(canvas, group, box, groupDepth, CosmicSpec.SKY_STYLE)
        }
        paintSatellites(canvas, CosmicOrbitals.layout(w))
        return bitmap
    }

    private fun bakeSprite(group: OrnamentGroup, sizePx: Int, depth: Float): Bitmap {
        val bitmap = createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        engrave(Canvas(bitmap), group, PixelBounds(0, 0, sizePx, sizePx), depth, CosmicSpec.FRONT_STYLE)
        return bitmap
    }

    private fun paintBase(canvas: Canvas, w: Float, h: Float) {
        // Gradien diagonal t = 0,45 x/w + 0,55 y/h (biru malam -> violet-tinta -> teal gelap).
        val gx = 0.45f / w
        val gy = 0.55f / h
        val norm = gx * gx + gy * gy
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, gx / norm, gy / norm, CosmicSky.BASE_STOPS, floatArrayOf(0f, GLOW_MID_STOP, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, paint)
    }

    /** Nebula: dihitung murni di resolusi rendah ([CosmicNebula.CELL_PX]) lalu diperbesar bilinear sekali (halus, murah). */
    private fun paintNebula(canvas: Canvas, width: Int, height: Int) {
        val grid = CosmicNebula.renderLowRes(width, height)
        val low = Bitmap.createBitmap(grid.pixels, grid.width, grid.height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        val dst = RectF(0f, 0f, (grid.width * CosmicNebula.CELL_PX).toFloat(), (grid.height * CosmicNebula.CELL_PX).toFloat())
        canvas.drawBitmap(low, null, dst, paint)
        low.recycle()
    }

    private fun paintStars(canvas: Canvas, dust: List<Star>, bright: List<Star>, w: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (star in dust) {
            paint.color = star.rgb or OPAQUE
            paint.alpha = (star.alpha * BYTE).roundToInt().coerceIn(0, 255)
            canvas.drawCircle(star.x, star.y, star.radius, paint)
        }
        val dp = w / CosmicSpec.REFERENCE_WIDTH_DP
        val glint = Paint(Paint.ANTI_ALIAS_FLAG)
        glint.strokeCap = Paint.Cap.ROUND
        glint.strokeWidth = max(1f, GLINT_STROKE_DP * dp)
        val len = BRIGHT_GLINT_DP * dp
        for (star in bright) {
            val halo = Paint(Paint.ANTI_ALIAS_FLAG)
            val haloR = BRIGHT_HALO_DP * dp
            halo.shader = RadialGradient(
                star.x, star.y, haloR,
                intArrayOf(withAlpha(star.rgb, BRIGHT_HALO_ALPHA), withAlpha(star.rgb, 0f)), null, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(star.x, star.y, haloR, halo)
            glint.color = star.rgb or OPAQUE
            glint.alpha = BRIGHT_GLINT_ALPHA
            canvas.drawLine(star.x - len, star.y, star.x + len, star.y, glint)
            canvas.drawLine(star.x, star.y - len, star.x, star.y + len, glint)
            paint.color = star.rgb or OPAQUE
            paint.alpha = BRIGHT_CORE_ALPHA
            canvas.drawCircle(star.x, star.y, BRIGHT_CORE_DP * dp, paint)
        }
    }

    /** Batch 1.0.88: meteor = garis tipis berekor memudar (gradien linear ekor -> kepala) + inti kecil di kepala; dilukis sekali. */
    private fun paintMeteors(canvas: Canvas, meteors: List<CosmicMeteor>) {
        for (m in meteors) {
            val tail = Paint(Paint.ANTI_ALIAS_FLAG)
            tail.style = Paint.Style.STROKE
            tail.strokeCap = Paint.Cap.ROUND
            tail.strokeWidth = m.width
            tail.shader = LinearGradient(
                m.tx, m.ty, m.hx, m.hy, withAlpha(m.rgb, 0f), withAlpha(m.rgb, m.alpha), Shader.TileMode.CLAMP
            )
            canvas.drawLine(m.tx, m.ty, m.hx, m.hy, tail)
            val core = Paint(Paint.ANTI_ALIAS_FLAG)
            core.color = m.rgb or OPAQUE
            core.alpha = METEOR_CORE_ALPHA
            canvas.drawCircle(m.hx, m.hy, m.width * METEOR_CORE_RATIO, core)
        }
    }

    /** Batch 1.0.88: satelit di alur orbit planet = halo radial kecil + inti terang; dilukis SETELAH relief alur supaya di atasnya. */
    private fun paintSatellites(canvas: Canvas, satellites: List<CosmicSatellite>) {
        for (s in satellites) {
            val halo = Paint(Paint.ANTI_ALIAS_FLAG)
            halo.shader = RadialGradient(
                s.x, s.y, s.haloRadius,
                intArrayOf(withAlpha(s.rgb, SATELLITE_HALO_ALPHA), withAlpha(s.rgb, 0f)), null, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(s.x, s.y, s.haloRadius, halo)
            val core = Paint(Paint.ANTI_ALIAS_FLAG)
            core.color = s.rgb or OPAQUE
            core.alpha = SATELLITE_CORE_ALPHA
            canvas.drawCircle(s.x, s.y, s.radius, core)
        }
    }

    /** Bola berbayang 3D (planet/bulan): piksel dihitung murni oleh [CosmicSphere.pixel] di kotak yang dipotong kanvas. */
    private fun paintSphere(canvas: Canvas, style: SphereStyle, cx: Float, cy: Float, radius: Float, width: Int, height: Int) {
        val reach = radius * (1f + CosmicSphere.HALO_WIDTH) + 2f
        val left = max(0, (cx - reach).toInt())
        val top = max(0, (cy - reach).toInt())
        val right = minOf(width, (cx + reach).toInt() + 1)
        val bottom = minOf(height, (cy + reach).toInt() + 1)
        val bw = right - left
        val bh = bottom - top
        if (bw <= 0 || bh <= 0) return
        val pixels = IntArray(bw * bh)
        for (y in 0 until bh) {
            val ny = (top + y + PIXEL_CENTER - cy) / radius
            for (x in 0 until bw) {
                pixels[y * bw + x] = CosmicSphere.pixel(style, (left + x + PIXEL_CENTER - cx) / radius, ny, radius)
            }
        }
        val bitmap = Bitmap.createBitmap(pixels, bw, bh, Bitmap.Config.ARGB_8888)
        canvas.drawBitmap(bitmap, left.toFloat(), top.toFloat(), null)
        bitmap.recycle()
    }

    /**
     * Ukiran cekung (urutan dan aljabar mask sama dengan Glass Burgundy, parameter dari [style]): oklusi lembut di luar tepi
     * kiri-atas, bibir hangat di luar tepi kanan-bawah, lantai alur, bayangan dalam di dinding kiri-atas, cahaya dingin di
     * dinding kanan-bawah. Semua dari satu mask bentuk yang digeser, diburamkan SEKALI di sini (bukan saat runtime).
     */
    private fun engrave(target: Canvas, group: OrnamentGroup, box: PixelBounds, depth: Float, style: WellStyle) {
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
            stamp(target, region, ox, oy, depth * SIGMA_OCCLUSION, style.occlusionRgb, style.occlusionAlpha)

            carveRegion(region, mask, outer, outer, true, dstOut)
            stamp(target, region, ox, oy, depth * SIGMA_LIP, style.lipRgb, style.lipAlpha)

            val floorPaint = Paint()
            floorPaint.colorFilter = PorterDuffColorFilter(style.floorRgb or OPAQUE, PorterDuff.Mode.SRC_IN)
            floorPaint.alpha = (style.floorAlpha * BYTE).roundToInt()
            target.drawBitmap(mask, ox, oy, floorPaint)

            carveRegion(region, mask, depth, depth, false, dstOut)
            stampInside(
                target, region, mask, layer, ox, oy, depth * SIGMA_INNER_SHADOW, style.shadowRgb, style.shadowAlpha, dstIn
            )

            carveRegion(region, mask, -depth, -depth, false, dstOut)
            stampInside(
                target, region, mask, layer, ox, oy, depth * SIGMA_INNER_LIGHT, style.lightRgb, style.lightAlpha, dstIn
            )
        } finally {
            mask.recycle()
            region.recycle()
            layer.recycle()
        }
    }

    /**
     * Isi [region] dengan selisih mask: `outside = false` -> mask dikurangi mask yang digeser (jalur DALAM sisi lawan arah
     * geser); `outside = true` -> mask tergeser dikurangi mask (jalur LUAR searah geser).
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
        paint.alpha = (alpha * BYTE).roundToInt().coerceIn(0, 255)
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
    private fun radiusForSigma(sigma: Float): Float = max(1f, (sigma - SKIA_SIGMA_BIAS) / SKIA_SIGMA_SLOPE)

    private fun withAlpha(rgb: Int, alpha: Float): Int =
        (rgb and 0x00FFFFFF) or ((alpha * BYTE).roundToInt().coerceIn(0, 255) shl 24)
}

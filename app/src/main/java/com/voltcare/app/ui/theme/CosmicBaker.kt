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
import java.lang.ref.SoftReference
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Batch 1.0.57 (tema Cosmic Orange, fase 1/2): pelukis `android.graphics` yang menggambar langit + bintang + relief sumur
 * SATU KALI ke bitmap seukuran layar, dan dua SPRITE relief kecil untuk di depan kartu. Dipanggil dari thread latar
 * (`Dispatchers.Default`), tidak pernah dari Main. Setelah di-bake, runtime hanya `drawImage` (tanpa blur/shader/shadow realtime).
 * Fase 1 belum dipanggil dari UI; wiring = fase 2.
 */
internal class CosmicSpriteSet(val densityKey: Int, val dial: Bitmap, val arcs: Bitmap)

/**
 * Cache satu slot per jenis (ukuran/densitas terakhir). `SoftReference`: sistem boleh melepasnya saat memori sempit, lalu
 * di-bake ulang. Bitmap di cache TIDAK PERNAH di-`recycle()` (dipakai bersama banyak kartu).
 */
internal object CosmicBakeCache {
    private class SkyEntry(val width: Int, val height: Int, val image: SoftReference<Bitmap>)

    private class SpriteEntry(val densityKey: Int, val set: SoftReference<CosmicSpriteSet>)

    private val sky = AtomicReference<SkyEntry?>(null)
    private val sprites = AtomicReference<SpriteEntry?>(null)

    fun sky(width: Int, height: Int): Bitmap? {
        val entry = sky.get() ?: return null
        return if (entry.width == width && entry.height == height) entry.image.get() else null
    }

    fun putSky(width: Int, height: Int, image: Bitmap) {
        sky.set(SkyEntry(width, height, SoftReference(image)))
    }

    fun sprites(densityKey: Int): CosmicSpriteSet? {
        val entry = sprites.get() ?: return null
        return if (entry.densityKey == densityKey) entry.set.get() else null
    }

    fun putSprites(set: CosmicSpriteSet) {
        sprites.set(SpriteEntry(set.densityKey, SoftReference(set)))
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
    private const val GLOW_MID_ALPHA = 0.25f
    private const val DENSITY_KEY_SCALE = 100f
    private const val BYTE = 255f
    private const val STAR_KEEP_OUT_PX = 6f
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

    /** Pasangan sprite depan kartu dari cache, atau dilukis lalu disimpan. Panggil dari thread latar. */
    fun spritesCached(density: Float): CosmicSpriteSet {
        val key = densityKey(density)
        CosmicBakeCache.sprites(key)?.let { return it }
        val fresh = renderSprites(density, key)
        CosmicBakeCache.putSprites(fresh)
        return fresh
    }

    fun renderBackdrop(width: Int, height: Int): Bitmap {
        val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = width.toFloat()
        val h = height.toFloat()
        paintBase(canvas, w, h)
        val depth = CosmicSkyGeometry.reliefDepth(w)
        val groups = CosmicSkyGeometry.build(w, h)
        val boxes = groups.map { it.bounds(depth * MARGIN_FACTOR, width, height) }
        paintStars(canvas, CosmicSkyGeometry.stars(w, h, boxes.filterNotNull().map { pad(it, STAR_KEEP_OUT_PX) }))
        groups.forEachIndexed { index, group ->
            val box = boxes[index] ?: return@forEachIndexed
            engrave(canvas, group, box, depth, CosmicSpec.SKY_STYLE)
        }
        return bitmap
    }

    fun renderSprites(density: Float, key: Int = densityKey(density)): CosmicSpriteSet {
        val depth = CosmicFrontGeometry.frontDepth(density)
        val dial = bakeSprite(CosmicFrontGeometry.dialGroup(density), CosmicFrontGeometry.dialSpritePx(density), depth)
        val arcs = bakeSprite(CosmicFrontGeometry.arcsGroup(density), CosmicFrontGeometry.arcsSpritePx(density), depth)
        return CosmicSpriteSet(key, dial, arcs)
    }

    private fun pad(box: PixelBounds, by: Float): PixelBounds {
        val p = by.roundToInt()
        return PixelBounds(box.left - p, box.top - p, box.right + p, box.bottom + p)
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
        for (glow in CosmicSky.GLOWS) {
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            glowPaint.shader = RadialGradient(
                glow.cx * w, glow.cy * h, glow.radius * w,
                intArrayOf(
                    withAlpha(glow.rgb, glow.alpha),
                    withAlpha(glow.rgb, glow.alpha * GLOW_MID_ALPHA),
                    withAlpha(glow.rgb, 0f)
                ),
                floatArrayOf(0f, GLOW_MID_STOP, 1f), Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, glowPaint)
        }
    }

    private fun paintStars(canvas: Canvas, stars: List<Star>) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (star in stars) {
            paint.color = star.rgb or OPAQUE
            paint.alpha = (star.alpha * BYTE).roundToInt().coerceIn(0, 255)
            canvas.drawCircle(star.x, star.y, star.radius, paint)
        }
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

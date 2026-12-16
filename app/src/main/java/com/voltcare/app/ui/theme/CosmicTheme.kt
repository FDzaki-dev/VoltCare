package com.voltcare.app.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.currentCompositeKeyHash
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.voltcare.app.util.CrashLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Batch 1.0.58 (tema Cosmic Orange, FASE 2/2 = wiring): menyambungkan instrumentasi Batch 1.0.57 ([CosmicBaker],
 * [CosmicFrontGeometry]) ke UI. Prinsip GPU sama dengan Glass: semua relief di-bake SATU KALI ke bitmap; per frame hanya
 * `drawImage` (1 untuk langit, 1-2 sprite kecil per kartu), tanpa blur/shader/shadow realtime.
 *
 * Perbedaan dari Glass: sprite relief sumur digambar DI DEPAN panel kartu (setelah tint + kilau, dipotong bentuk kartu,
 * sebelum isi kartu) sehingga relief tidak lagi tertutup tint kartu, sementara teks tetap di atasnya.
 *
 * Batch 1.0.60 (redesain, FASE 2/2): sprite tidak lagi satu stempel yang sama. Tiap kartu memilih 0-2 dari enam bentuk
 * ([CosmicVariant]) lewat [CosmicVariety.pick] dengan benih posisi komposisi kartu, jadi bentuk, pojok, skala, dan jarak tepi
 * berbeda antarkartu dan stabil (tidak berubah saat scroll/recompose).
 */
internal class CosmicSprites(val images: Map<CosmicVariant, ImageBitmap>, val density: Float)

/** Sprite depan kartu yang sudah di-bake; null selama belum siap atau tema Cosmic tidak aktif (kartu tampil tanpa sprite). */
internal val LocalCosmicSprites = compositionLocalOf<CosmicSprites?> { null }

private val CosmicTint = Color(CosmicReadability.CARD_TINT_ARGB)
private val CosmicFillTop = Color(CosmicReadability.CARD_SHEEN_ARGB)
private val CosmicFillBottom = Color(0x08FFFFFF)
private val CosmicRimWarm = Color(0x80FF9A4D)
private val CosmicRimCool = Color(0x474FD8F0)

/** Warna sementara selama langit dirender (tak ada kedip hitam). */
private val FallbackColors = listOf(Color(0xFF0B1233), Color(0xFF1A0F3A), Color(0xFF061C2C))
private const val REVEAL_MS = 260

/**
 * Pembungkus langit Cosmic. Struktur (Box + [content]) SAMA untuk semua tema; hanya gambar latar + sprite yang bergantung
 * [enabled], sehingga berpindah tema tidak membuang state (scroll, back stack) di bawahnya. Bake di `Dispatchers.Default`
 * (bukan Main); hasil di-cache [CosmicBakeCache] sehingga rotasi/pindah tema berikutnya tak melukis ulang.
 */
@Composable
internal fun CosmicBackdrop(enabled: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    val density = LocalDensity.current.density
    var sizePx by remember { mutableStateOf(IntSize.Zero) }
    val reveal = remember { Animatable(0f) }
    // Lint `ProduceStateDoesNotAssignValue` salah baca pada K2 (lihat catatan di GlassBackdrop, Batch 1.0.48); perilaku tak berubah.
    @Suppress("ProduceStateDoesNotAssignValue")
    val sky = produceState<ImageBitmap?>(initialValue = null, enabled, sizePx) {
        val w = sizePx.width
        val h = sizePx.height
        if (!enabled || w <= 0 || h <= 0) {
            reveal.snapTo(0f)
            value = null
            return@produceState
        }
        val cached = CosmicBakeCache.sky(w, h)
        if (cached != null) {
            reveal.snapTo(1f)
            value = cached.asImageBitmap()
            return@produceState
        }
        val fresh = try {
            withContext(Dispatchers.Default) { CosmicBaker.backdropCached(w, h).asImageBitmap() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            CrashLogger.logCaught(context, "CosmicBackdrop.sky", e)
            null
        }
        if (fresh != null) {
            reveal.snapTo(0f)
            value = fresh
            reveal.animateTo(1f, tween(REVEAL_MS))
        }
    }
    @Suppress("ProduceStateDoesNotAssignValue")
    val sprites = produceState<CosmicSprites?>(initialValue = null, enabled, density) {
        if (!enabled) {
            value = null
            return@produceState
        }
        value = try {
            withContext(Dispatchers.Default) {
                val pool = CosmicBaker.poolCached(density)
                CosmicSprites(pool.sprites.mapValues { it.value.asImageBitmap() }, density)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            CrashLogger.logCaught(context, "CosmicBackdrop.sprites", e)
            null
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { sizePx = it }
            .drawBehind { if (enabled) drawCosmicSky(sky.value, reveal.value) }
    ) {
        CompositionLocalProvider(LocalCosmicSprites provides sprites.value) { content() }
    }
}

private fun DrawScope.drawCosmicSky(image: ImageBitmap?, reveal: Float) {
    if (image == null || reveal < 1f) {
        drawRect(brush = Brush.linearGradient(FallbackColors, start = Offset.Zero, end = Offset(size.width, size.height)))
    }
    if (image != null) drawImage(image, alpha = reveal)
}

/**
 * Panel kartu Cosmic: tint indigo pekat (anggaran kontras di [CosmicReadability]) + kilau putih tipis + (opsional) wash aksen +
 * rim gradien (oranye hangat kiri-atas -> cyan dingin kanan-bawah). Brush/outline dibangun sekali per ukuran (`drawWithCache`).
 * Sprite relief digambar terpisah oleh [cosmicSprites] (di dalam klip bentuk kartu).
 */
internal fun Modifier.cosmicPanel(shape: Shape, accent: Color?): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val end = Offset(size.width, size.height)
    val fill = Brush.linearGradient(listOf(CosmicFillTop, CosmicFillBottom), start = Offset.Zero, end = end)
    val rim = Brush.linearGradient(listOf(CosmicRimWarm, CosmicRimCool), start = Offset.Zero, end = end)
    val rimStroke = Stroke(width = 1.dp.toPx())
    onDrawBehind {
        drawOutline(outline, color = CosmicTint)
        drawOutline(outline, brush = fill)
        if (accent != null) drawOutline(outline, color = accent.copy(alpha = CosmicReadability.ACCENT_WASH))
        drawOutline(outline, brush = rim, style = rimStroke)
    }
}

/**
 * Sprite relief sumur DI DEPAN panel: 0-2 bentuk kosmos per kartu yang dipilih [CosmicVariety.pick] dari [seed] (bentuk, pojok,
 * skala, jarak tepi berbeda antarkartu). Pilihan dihitung sekali per ukuran (`drawWithCache`). Dipasang SETELAH `clip(shape)`
 * sehingga terpotong bentuk kartu, dan digambar di belakang isi kartu (teks tetap di atas). Posisi dibulatkan ke piksel.
 */
internal fun Modifier.cosmicSprites(sprites: CosmicSprites?, seed: Int): Modifier {
    if (sprites == null) return this
    return drawWithCache {
        val picks = CosmicVariety.pick(seed, size.width, size.height, sprites.density)
        onDrawBehind {
            for (placement in picks) {
                val image = sprites.images[placement.variant] ?: continue
                val side = (image.width * placement.scale).roundToInt().coerceAtLeast(1)
                drawImage(
                    image,
                    dstOffset = IntOffset(placement.x.roundToInt(), placement.y.roundToInt()),
                    dstSize = IntSize(side, side)
                )
            }
        }
    }
}

private const val SPARKLE_ARM_ALPHA = 0.70f
private const val SPARKLE_CORE_ALPHA = 0.90f

/**
 * Kilau empat arah KHAS Cosmic di tepi atas/bawah kartu (Batch 1.0.88): dua garis tipis + inti kecil, warna datar. Pilihan (ada/tidak,
 * posisi, warna) dari [CosmicSparkles.pick] dengan [seed] = posisi komposisi kartu, dihitung sekali per ukuran (`drawWithCache`).
 * Dipasang SETELAH `clip(shape)` dan di belakang isi kartu; seluruhnya di dalam padding kartu sehingga tak menyentuh teks.
 */
internal fun Modifier.cosmicSparkle(seed: Int): Modifier = drawWithCache {
    val sparkle = CosmicSparkles.pick(seed, size.width, size.height, density)
    val armStroke = CosmicSparkles.STROKE_DP.dp.toPx()
    val coreRadius = CosmicSparkles.CORE_DP.dp.toPx()
    onDrawBehind {
        if (sparkle != null) {
            val tint = Color(0xFF000000.toInt() or sparkle.rgb)
            val armColor = tint.copy(alpha = SPARKLE_ARM_ALPHA)
            val center = Offset(sparkle.x, sparkle.y)
            drawLine(
                armColor, Offset(center.x - sparkle.arm, center.y), Offset(center.x + sparkle.arm, center.y),
                strokeWidth = armStroke, cap = StrokeCap.Round
            )
            drawLine(
                armColor, Offset(center.x, center.y - sparkle.arm), Offset(center.x, center.y + sparkle.arm),
                strokeWidth = armStroke, cap = StrokeCap.Round
            )
            drawCircle(tint.copy(alpha = SPARKLE_CORE_ALPHA), radius = coreRadius, center = center)
        }
    }
}

/** Kartu Cosmic (dipakai `VcCard` saat tema Cosmic Orange aktif). Klik, bila ada, mengikuti sudut kartu. */
@Composable
internal fun CosmicCard(
    modifier: Modifier,
    accent: Color?,
    onClick: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = MaterialTheme.shapes.large
    val sprites = LocalCosmicSprites.current
    val seed = currentCompositeKeyHash
    val inner = if (onClick != null) Modifier.fillMaxWidth().clickable(onClick = onClick) else Modifier.fillMaxWidth()
    Column(
        modifier = modifier.cosmicPanel(shape, accent).clip(shape).cosmicSprites(sprites, seed).cosmicSparkle(seed).then(inner),
        content = content
    )
}

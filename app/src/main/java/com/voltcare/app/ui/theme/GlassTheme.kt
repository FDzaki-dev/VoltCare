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
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.voltcare.app.util.CrashLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.lang.ref.SoftReference
import java.util.concurrent.atomic.AtomicReference

/**
 * Batch 1.0.29: tema ke-2 "Glass Burgundy" (glassmorphism). Burgundy sebagai warna utama, dipadukan spektrum dingin
 * (biru es, periwinkle, teal samar) dan ornamen ukiran cekung 3D yang dirender SATU KALI ([GlassBackdropRenderer]).
 *
 * Prinsip GPU: kaca BUKAN blur realtime. Latar sudah halus (gradien + cahaya) dan statis, kartu hanya lapisan
 * translusen (tint gelap + kilau putih + tepi gradien) di atasnya, sehingga ornamen samar masih tampak di balik kartu tanpa
 * `RenderEffect`/`BlurMaskFilter`/shader per frame. Per frame: satu `drawImage` latar + gradien per kartu.
 */
internal object GlassPalette {
    val Burgundy = Color(0xFF7D1536)
    val Rose = Color(0xFFE8607F)
    val Ice = Color(0xFF7FD6F0)
    val Periwinkle = Color(0xFFA9B4FF)
    // Batch 1.0.31: sumber tunggal di GlassReadability (diuji kontrasnya terhadap titik relief/latar terterang).
    val TextPrimary = Color(0xFF000000.toInt() or GlassReadability.TEXT_PRIMARY_RGB)
    val TextMuted = Color(0xFF000000.toInt() or GlassReadability.TEXT_MUTED_RGB)
    val OnRose = Color(0xFF1E0510)
}

/** Skema warna gelap tema Glass. `background` TRANSPARAN supaya latar bitmap tampak di belakang seluruh layar/Scaffold. */
internal val GlassColorScheme = darkColorScheme(
    primary = GlassPalette.Rose,
    onPrimary = GlassPalette.OnRose,
    primaryContainer = GlassPalette.Burgundy,
    onPrimaryContainer = Color(0xFFFFD9E2),
    inversePrimary = Color(0xFF8C1C3A),
    secondary = GlassPalette.Ice,
    onSecondary = Color(0xFF03222B),
    secondaryContainer = Color(0xFF1D3A5F),
    onSecondaryContainer = Color(0xFFCFE8FF),
    tertiary = GlassPalette.Periwinkle,
    onTertiary = Color(0xFF14183F),
    tertiaryContainer = Color(0xFF30357A),
    onTertiaryContainer = Color(0xFFDDE1FF),
    background = Color.Transparent,
    onBackground = GlassPalette.TextPrimary,
    surface = Color(0xFF1E0817),
    onSurface = GlassPalette.TextPrimary,
    surfaceVariant = Color(0x2EFFFFFF),
    onSurfaceVariant = GlassPalette.TextMuted,
    surfaceTint = GlassPalette.Rose,
    inverseSurface = GlassPalette.TextPrimary,
    inverseOnSurface = Color(0xFF2B1220),
    error = VcRedDark,
    onError = VcOnAccent,
    errorContainer = Color(0xFF5C1219),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF9A8AA8),
    outlineVariant = Color(0xFF5B4560),
    scrim = Color.Black,
    surfaceContainerLowest = Color(0xFF14040D),
    surfaceContainerLow = Color(0xFF1E0817),
    surfaceContainer = Color(0xFF260C1C),
    surfaceContainerHigh = Color(0xFF2E1124),
    surfaceContainerHighest = Color(0x2EFFFFFF)
)

// Batch 1.0.31: kartu lebih solid (tint ~63%, sebelumnya 28%) + kilau & tepi diredam, supaya relief latar tidak menembus teks.
private val GlassTint = Color(GlassReadability.CARD_TINT_ARGB)
private val GlassFillTop = Color(GlassReadability.CARD_SHEEN_ARGB)
private val GlassFillBottom = Color(0x08FFFFFF)
private val GlassRimLight = Color(0x66EBF5FF)
private val GlassRimCool = Color(0x2978C8F0)
private const val ACCENT_WASH = 0.16f

/** Warna sementara selama bitmap latar dirender (tak ada kedip hitam). */
private val FallbackColors = listOf(Color(0xFF3E0C20), Color(0xFF220716), Color(0xFF0C0F2E))
private const val REVEAL_MS = 260

/** Satu slot cache latar (ukuran terakhir). `SoftReference`: sistem boleh melepasnya saat memori sempit, lalu dirender ulang. */
internal object GlassBackdropCache {
    private class Entry(val width: Int, val height: Int, val image: SoftReference<ImageBitmap>)

    private val slot = AtomicReference<Entry?>(null)

    fun get(width: Int, height: Int): ImageBitmap? {
        val entry = slot.get() ?: return null
        return if (entry.width == width && entry.height == height) entry.image.get() else null
    }

    fun put(width: Int, height: Int, image: ImageBitmap) {
        slot.set(Entry(width, height, SoftReference(image)))
    }
}

/**
 * Pembungkus akar tema. Struktur (Box + [content]) SAMA untuk semua tema, hanya gambar latar yang bergantung [enabled],
 * sehingga berpindah tema tidak membuang state (scroll, back stack) di bawahnya.
 */
@Composable
internal fun GlassBackdrop(enabled: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    var sizePx by remember { mutableStateOf(IntSize.Zero) }
    val reveal = remember { Animatable(0f) }
    // Batch 1.0.48: lint `ProduceStateDoesNotAssignValue` (Error) muncul sejak Batch 1.0.46 (Kotlin 1.9.24 -> 2.0.21) pada sumber yang SAMA dengan run 45
    // (0 error), padahal lambda di bawah menetapkan `value` di tiga cabang (null, cache, hasil render). Diduga salah baca analisis lint pada mode K2
    // (inferensi: satu-satunya variabel yang berubah = versi Kotlin). Hanya isu ini, hanya di deklarasi ini; perilaku tak berubah. Rollback: hapus anotasi.
    @Suppress("ProduceStateDoesNotAssignValue")
    val rendered = produceState<ImageBitmap?>(initialValue = null, enabled, sizePx) {
        val w = sizePx.width
        val h = sizePx.height
        if (!enabled || w <= 0 || h <= 0) {
            reveal.snapTo(0f)
            value = null
            return@produceState
        }
        val cached = GlassBackdropCache.get(w, h)
        if (cached != null) {
            reveal.snapTo(1f)
            value = cached
            return@produceState
        }
        val fresh = try {
            withContext(Dispatchers.Default) { GlassBackdropRenderer.render(w, h).asImageBitmap() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            CrashLogger.logCaught(context, "GlassBackdrop.render", e)
            null
        }
        if (fresh != null) {
            GlassBackdropCache.put(w, h, fresh)
            reveal.snapTo(0f)
            value = fresh
            reveal.animateTo(1f, tween(REVEAL_MS))
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { sizePx = it }
            .drawBehind { if (enabled) drawGlassBackdrop(rendered.value, reveal.value) }
    ) {
        content()
    }
}

private fun DrawScope.drawGlassBackdrop(image: ImageBitmap?, reveal: Float) {
    if (image == null || reveal < 1f) {
        drawRect(brush = Brush.linearGradient(FallbackColors, start = Offset.Zero, end = Offset(size.width, size.height)))
    }
    if (image != null) drawImage(image, alpha = reveal)
}

// Batch 1.0.88 (dekorasi mandiri): kilau diagonal 45 derajat (putih, alfa puncak = anggaran GlassReadability), tepi miring 3D
// (terang kiri-atas, gelap kanan-bawah), kilau lengkung sudut kiri-atas, dan manik kaca per kartu. Semua warna datar/gradien linear.
private val GlassWhite = Color(0xFFFFFFFF)
private val GlassWhiteClear = Color(0x00FFFFFF)
private val GlassBlackClear = Color(0x00000000)
private val GlassBevelLight = GlassWhite.copy(alpha = GlassCardDecor.BEVEL_LIGHT_ALPHA)
private val GlassBevelShade = Color.Black.copy(alpha = GlassCardDecor.BEVEL_SHADE_ALPHA)
private val GlassGlint = GlassWhite.copy(alpha = GlassCardDecor.GLINT_ALPHA)
private val GlassStreakStops: Array<Pair<Float, Color>> = GlassCardDecor.STREAK_STOPS
    .map { (position, gain) -> position to GlassWhite.copy(alpha = GlassReadability.CARD_STREAK_ALPHA * gain) }
    .toTypedArray()

private fun decorColor(alpha: Float): Color = Color(0xFF000000.toInt() or GlassPanes.DECOR_RGB).copy(alpha = alpha)

private val GlassBeadFill = GlassWhite.copy(alpha = GlassReadability.CARD_BEAD_FILL_ALPHA)
private val GlassBeadRimLight = GlassWhite.copy(alpha = GlassPanes.BEAD_RIM_LIGHT_ALPHA)
private val GlassBeadRimCool = decorColor(GlassPanes.BEAD_RIM_COOL_ALPHA)
private val GlassBeadHighlight = GlassWhite.copy(alpha = GlassPanes.BEAD_HIGHLIGHT_ALPHA)
private val GlassBeadCaustic = decorColor(GlassPanes.BEAD_CAUSTIC_ALPHA)

/**
 * Panel kaca: tint gelap pekat (keterbacaan teks di atas ornamen; anggaran kontras di [GlassReadability]) + kilau
 * putih diagonal + pita kilau 45 derajat + (opsional) wash aksen + tepi gradien (terang kiri-atas -> biru es samar kanan-bawah)
 * + tepi miring 3D (garis terang kiri-atas, gelap kanan-bawah, 1,5 dp di dalam tepi) + kilau lengkung di sudut kiri-atas.
 * Brush/outline dibangun sekali per ukuran (`drawWithCache`).
 */
internal fun Modifier.glassPanel(shape: Shape, accent: Color?): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val end = Offset(size.width, size.height)
    val fill = Brush.linearGradient(listOf(GlassFillTop, GlassFillBottom), start = Offset.Zero, end = end)
    val rim = Brush.linearGradient(listOf(GlassRimLight, GlassRimCool), start = Offset.Zero, end = end)
    val rimStroke = Stroke(width = 1.dp.toPx())
    val diagonal = (size.width + size.height) / 2f
    val streak = Brush.linearGradient(*GlassStreakStops, start = Offset.Zero, end = Offset(diagonal, diagonal))
    val inset = GlassCardDecor.BEVEL_INSET_DP.dp.toPx()
    val innerW = size.width - 2f * inset
    val innerH = size.height - 2f * inset
    val bevelOn = innerW > inset * 2f && innerH > inset * 2f
    val inner = if (bevelOn) shape.createOutline(Size(innerW, innerH), layoutDirection, this) else null
    val bevelLight = Brush.linearGradient(
        listOf(GlassBevelLight, GlassWhiteClear), start = Offset.Zero, end = Offset(innerW * 0.65f, innerH * 0.65f)
    )
    val bevelShade = Brush.linearGradient(
        listOf(GlassBlackClear, GlassBevelShade), start = Offset(innerW * 0.35f, innerH * 0.35f), end = Offset(innerW, innerH)
    )
    val bevelStroke = Stroke(width = 1.dp.toPx())
    val rounded = outline as? Outline.Rounded
    val cornerRadius = if (rounded != null) rounded.roundRect.topLeftCornerRadius.x else 0f
    val glintDiameter = 2f * (cornerRadius - inset)
    val glintOn = cornerRadius >= GlassCardDecor.GLINT_MIN_CORNER_DP.dp.toPx() && glintDiameter > 0f
    val glintStroke = Stroke(width = 1.6f.dp.toPx(), cap = StrokeCap.Round)
    onDrawBehind {
        drawOutline(outline, color = GlassTint)
        drawOutline(outline, brush = fill)
        drawOutline(outline, brush = streak)
        if (accent != null) drawOutline(outline, color = accent.copy(alpha = ACCENT_WASH))
        drawOutline(outline, brush = rim, style = rimStroke)
        if (inner != null) {
            translate(inset, inset) {
                drawOutline(inner, brush = bevelLight, style = bevelStroke)
                drawOutline(inner, brush = bevelShade, style = bevelStroke)
            }
        }
        if (glintOn) {
            drawArc(
                color = GlassGlint,
                startAngle = GlassCardDecor.GLINT_START_DEG,
                sweepAngle = GlassCardDecor.GLINT_SWEEP_DEG,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(glintDiameter, glintDiameter),
                style = glintStroke
            )
        }
    }
}

/**
 * Manik kaca di satu sudut kartu (Batch 1.0.88): isian tipis + cincin bergradien + kilau lengkung + pantulan dingin, semuanya
 * warna datar/gradien linear (tanpa blur/shader berat). Dipasang SETELAH `clip(shape)` supaya terpotong bentuk kartu dan di
 * belakang isi kartu. Pilihan (ada/tidak, pojok, ukuran) dari [GlassCardDecor.pickBead] dengan [seed] = posisi komposisi kartu,
 * dihitung sekali per ukuran.
 */
internal fun Modifier.glassBead(seed: Int): Modifier = drawWithCache {
    val bead = GlassCardDecor.pickBead(seed, size.width, size.height, density)
    val rim = if (bead != null) {
        Brush.linearGradient(
            listOf(GlassBeadRimLight, GlassBeadRimCool),
            start = Offset(bead.cx - bead.radius, bead.cy - bead.radius),
            end = Offset(bead.cx + bead.radius, bead.cy + bead.radius)
        )
    } else {
        null
    }
    val rimStroke = Stroke(width = 1.dp.toPx())
    val arcStroke = Stroke(width = 1.2f.dp.toPx(), cap = StrokeCap.Round)
    onDrawBehind {
        if (bead != null && rim != null) {
            val center = Offset(bead.cx, bead.cy)
            drawCircle(color = GlassBeadFill, radius = bead.radius, center = center)
            drawCircle(brush = rim, radius = bead.radius, center = center, style = rimStroke)
            val inner = bead.radius * GlassPanes.BEAD_ARC_RATIO
            val box = Size(2f * inner, 2f * inner)
            val topLeft = Offset(bead.cx - inner, bead.cy - inner)
            drawArc(
                color = GlassBeadHighlight,
                startAngle = GlassPanes.BEAD_HIGHLIGHT_START_DEG,
                sweepAngle = GlassPanes.BEAD_HIGHLIGHT_SWEEP_DEG,
                useCenter = false,
                topLeft = topLeft,
                size = box,
                style = arcStroke
            )
            drawArc(
                color = GlassBeadCaustic,
                startAngle = GlassPanes.BEAD_CAUSTIC_START_DEG,
                sweepAngle = GlassPanes.BEAD_CAUSTIC_SWEEP_DEG,
                useCenter = false,
                topLeft = topLeft,
                size = box,
                style = arcStroke
            )
        }
    }
}

/** Kartu kaca (dipakai `VcCard` saat tema Glass aktif). Klik, bila ada, mengikuti sudut kartu. */
@Composable
internal fun GlassCard(
    modifier: Modifier,
    accent: Color?,
    onClick: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = MaterialTheme.shapes.large
    val seed = currentCompositeKeyHash
    val inner = if (onClick != null) Modifier.fillMaxWidth().clickable(onClick = onClick) else Modifier.fillMaxWidth()
    Column(
        modifier = modifier.glassPanel(shape, accent).clip(shape).glassBead(seed).then(inner),
        content = content
    )
}

package com.voltcare.app.ui.theme

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.currentCompositeKeyHash
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Batch 1.0.78 (tema Neo-Brutalist Klein, FASE 2/2 = wiring): menyambungkan instrumentasi (`KleinTheme.kt`, `KleinWell.kt`,
 * `KleinRelief.kt`) ke UI. Semua vektor datar: TANPA blur/shader/bitmap/bayangan realtime; seluruh [androidx.compose.ui.graphics.Path]
 * dibangun SEKALI per ukuran di `drawWithCache`, per frame hanya memutar ulang perintah gambar (scroll tidak menggambar ulang latar).
 */

/**
 * Keluarga warna tema relief yang sedang aktif (Batch 1.0.84): Klein atau varian Burgundy/Emerald/Monokrom (`ReliefThemes.kt`). Diisi oleh
 * `VoltCareTheme`; di luar tema relief nilainya tak dipakai (pelukis relief hanya dipanggil bila `vcIsKlein()`), bawaan = Klein.
 */
internal val LocalReliefFamily = staticCompositionLocalOf { ReliefFamilies.KLEIN }

/**
 * Pembungkus latar Klein. Struktur (Box + [content]) SAMA untuk semua tema; hanya gambar latar yang bergantung [enabled], sehingga
 * berpindah tema tidak membuang state (scroll, back stack) di bawahnya.
 */
@Composable
internal fun KleinBackdrop(enabled: Boolean, content: @Composable () -> Unit) {
    val base = Modifier.fillMaxSize()
    Box(modifier = if (enabled) base.kleinBackdropLayer(LocalReliefFamily.current) else base) { content() }
}

/**
 * Lapisan gambar latar (fungsi Modifier BIASA, bukan @Composable): pemanggilan `drawWithCache` di dalam fungsi komposabel memicu
 * SpotBugs `NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` (memoisasi lambda buatan Compose compiler; CI run 78, `KleinWiring.kt:34`).
 */
internal fun Modifier.kleinBackdropLayer(family: ReliefFamily): Modifier = drawWithCache {
    val unit = density
    val paint = kleinBackdropPaint(size.width, size.height, unit, family)
    onDrawBehind { drawKleinBackdrop(paint, unit) }
}

/**
 * Lempeng beton timbul (+Z) di belakang isi kartu: dinding ekstrusi padat di kanan-bawah, wajah Elevated Graphite berbentuk gigitan + potongan
 * 45 derajat, ornamen cekung bervariasi (0-2 per kartu dari [seed]), lubang bekisting; bingkai digambar DI ATAS isi. [accent] != null =
 * kartu sorotan (ekstrusi 4 dp, bingkai aksen bibir/dinding tema, wash aksen 14%). Ukuran node = wajah + ekstrusi (pemanggil memberi padding akhir/bawah).
 * [family] = keluarga warna tema relief aktif (ornamen dan bingkai aksen; Batch 1.0.84). Batch 1.0.85: wajah, dinding netral, bibir, lubang bekisting, dan
 * ornamen memakai fondasi keluarga ([ReliefFamily.foundation]), dan siluet wajah mengikuti [ReliefFamily.silhouette].
 */
internal fun Modifier.kleinSlab(accent: Color?, seed: Int, family: ReliefFamily): Modifier {
    val tier = if (accent != null) KleinSlabTier.HERO else KleinSlabTier.PLAIN
    return drawWithCache {
        val unit = density
        val extrude = tier.extrudeDp.dp.roundToPx().toFloat()
        val faceW = size.width - extrude
        val faceH = size.height - extrude
        if (faceW <= 0f || faceH <= 0f) {
            onDrawBehind {}
        } else {
            val points = KleinOutlineGeometry.polygon(
                KleinShapeKind.CARD, faceW, faceH, unit, layoutDirection == LayoutDirection.Rtl, family.silhouette
            )
            val slate = KleinTone.color(family.foundation.raised)
            val faceColor = if (accent != null) {
                accent.copy(alpha = KleinReadability.ACCENT_WASH).compositeOver(slate)
            } else {
                slate
            }
            val paint = kleinSlabPaint(points, tier, faceColor, unit, family.accent, family.foundation)
            val ties = KleinTies.rects(faceW, faceH, unit)
            val painters = KleinVariety.pick(seed, faceW, faceH, unit, kleinMarkKinds(family)).map { kleinMarkPainter(it, unit, family) }
            onDrawWithContent {
                drawKleinSlabBack(paint)
                for (painter in painters) painter(this)
                drawKleinTies(ties, unit, family)
                drawContent()
                drawKleinSlabFrame(paint, unit)
            }
        }
    }
}

/** Kartu Klein (dipakai `VcCard` saat tema Neo-Brutalist Klein aktif). Klik, bila ada, mengikuti bentuk wajah kartu. */
@Composable
internal fun KleinCard(
    modifier: Modifier,
    accent: Color?,
    onClick: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit
) {
    val seed = currentCompositeKeyHash
    val family = LocalReliefFamily.current
    val tier = if (accent != null) KleinSlabTier.HERO else KleinSlabTier.PLAIN
    val inner = if (onClick != null) Modifier.fillMaxWidth().clickable(onClick = onClick) else Modifier.fillMaxWidth()
    Column(
        modifier = modifier
            .kleinSlab(accent, seed, family)
            .absolutePadding(right = tier.extrudeDp.dp, bottom = tier.extrudeDp.dp)
            .clip(KleinShapes.of(KleinShapeKind.CARD, family.silhouette))
            .then(inner),
        content = content
    )
}

/**
 * Badan navbar relief: lempeng plat berbentuk siluet [family] + ekstrusi 3 dp + bevel; sumur aktif digambar terpisah (`drawKleinNavWell`).
 * Bawaan = keluarga Klein (Batch 1.0.85: parameter [family] baru).
 */
internal fun Modifier.kleinNavBody(family: ReliefFamily = ReliefFamilies.KLEIN): Modifier = drawWithCache {
    val unit = density
    val extrude = KleinSlabTier.NAV.extrudeDp.dp.roundToPx().toFloat()
    val faceW = size.width - extrude
    val faceH = size.height - extrude
    if (faceW <= 0f || faceH <= 0f) {
        onDrawBehind {}
    } else {
        val points = KleinOutlineGeometry.polygon(KleinShapeKind.PLATE, faceW, faceH, unit, false, family.silhouette)
        val face = KleinTone.color(family.foundation.raised)
        val paint = kleinSlabPaint(points, KleinSlabTier.NAV, face, unit, family.accent, family.foundation)
        onDrawBehind {
            drawKleinSlabBack(paint)
            drawKleinSlabFrame(paint, unit)
        }
    }
}

private const val PUSH_MIN_HEIGHT_DP = 40
private const val PUSH_PAD_H_DP = 24
private const val PUSH_PAD_V_DP = 8
private const val PUSH_DISABLED_ALPHA = 0.5f

/**
 * Badan tombol dorong Klein (spesifikasi relief [4], Batch 1.0.82): DIAM = timbul +Z (plat aksen Klein, ekstrusi [KleinSlabTier.BUTTON] 3 dp, bingkai
 * aksen berarah); [pressed] = bergeser 3 dp ke kanan-bawah (masuk sejauh ekstrusinya, rata permukaan) dan berubah cekung -Z via [ReliefPush]. Ukuran node
 * = wajah + ekstrusi (pemanggil memberi padding akhir/bawah), sehingga tata letak TIDAK melompat saat ditekan; isi ikut bergeser.
 */
internal fun Modifier.kleinPushBody(pressed: Boolean, family: ReliefFamily): Modifier = drawWithCache {
    val unit = density
    val extrude = KleinSlabTier.BUTTON.extrudeDp.dp.roundToPx().toFloat()
    val faceW = size.width - extrude
    val faceH = size.height - extrude
    if (faceW <= 0f || faceH <= 0f) {
        onDrawBehind {}
    } else {
        val points = KleinOutlineGeometry.polygon(
            KleinShapeKind.PLATE, faceW, faceH, unit, layoutDirection == LayoutDirection.Rtl, family.silhouette
        )
        val paint = kleinSlabPaint(
            points, KleinSlabTier.BUTTON, KleinTone.color(family.accent.accent), unit, family.accent, family.foundation
        )
        val state = ReliefPush.state(pressed)
        val shift = state.translateDp * unit
        onDrawWithContent {
            if (state.recessed) {
                val scope = this
                translate(shift, shift) {
                    drawKleinPressedFace(paint, unit, state)
                    scope.drawContent()
                }
            } else {
                drawKleinSlabBack(paint)
                drawContent()
                drawKleinSlabFrame(paint, unit)
            }
        }
    }
}

/** Tombol aksi Klein = elemen dorong taktil ([kleinPushBody]); label Alabaster di atas plat Klein; nonaktif = separuh transparan, tanpa respons tekan. */
@Composable
internal fun KleinPushButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val family = LocalReliefFamily.current
    val extrude = KleinSlabTier.BUTTON.extrudeDp.dp
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else PUSH_DISABLED_ALPHA)
            .kleinPushBody(pressed && enabled, family)
            .absolutePadding(right = extrude, bottom = extrude)
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = PUSH_MIN_HEIGHT_DP.dp)
            .padding(horizontal = PUSH_PAD_H_DP.dp, vertical = PUSH_PAD_V_DP.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides KleinPalette.Alabaster) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
        }
    }
}

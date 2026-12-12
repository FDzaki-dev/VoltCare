package com.voltcare.app.ui.theme

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Batch 1.0.59 (redesain Cosmic Orange, FASE 1 = instrumentasi; BELUM dipakai UI): kumpulan ENAM bentuk relief sumur bertema
 * kosmos untuk sprite di depan kartu, dan pemilih variasi per kartu. Tujuan: relief tidak lagi satu stempel yang sama berulang
 * dan sejajar; tiap kartu mendapat bentuk, pojok, ukuran, dan jarak tepi yang berbeda (deterministik dari benih kartu).
 * Wiring ke `CosmicTheme.kt` = fase 2 (setelah CI fase 1 hijau).
 */
internal enum class CosmicVariant(val spriteDp: Float, val minHeightDp: Float) {
    DIAL(CosmicSpec.DIAL_SPRITE_DP, 64f),
    ARCS(CosmicSpec.ARCS_SPRITE_DP, 96f),
    CRATERS(88f, 64f),
    RINGED(104f, 80f),
    CONSTELLATION(96f, 72f),
    SPIRAL(104f, 80f)
}

internal object CosmicVariantGeometry {
    private const val CRATER_RIM_WIDTH = 1.2f
    private const val RINGED_PLANET = 13f
    private const val RING_A = 40f
    private const val RING_B = 12f
    private const val RING_TILT_DEG = -24.0
    private const val RING_SEGMENTS = 48
    private const val RING_WIDTH = 1.5f
    private const val CONSTELLATION_LINK = 1.0f
    private const val SPIRAL_CORE = 4.5f
    private const val SPIRAL_R0 = 4f
    private const val SPIRAL_R1 = 40f
    private const val SPIRAL_TURNS = 1.6
    private const val SPIRAL_SEGMENTS = 56
    private const val SPIRAL_WIDTH = 1.4f
    private const val DEG_PER_HALF_TURN = 180.0

    // (dx, dy, r) dalam satuan desain (dp) terhadap pusat sprite.
    private val CRATERS = listOf(
        Triple(-12f, -8f, 15f), Triple(14f, 6f, 10f), Triple(-6f, 20f, 6.5f), Triple(22f, -16f, 5f)
    )
    private val STARS = listOf(
        Triple(-30f, 14f, 3.6f), Triple(-14f, -6f, 2.8f), Triple(2f, 10f, 4.2f),
        Triple(16f, -14f, 2.6f), Triple(32f, -2f, 3.4f), Triple(24f, 26f, 2.6f)
    )

    fun spritePx(variant: CosmicVariant, density: Float): Int = CosmicSpec.spritePx(variant.spriteDp, density)

    fun group(variant: CosmicVariant, density: Float): OrnamentGroup = when (variant) {
        CosmicVariant.DIAL -> CosmicFrontGeometry.dialGroup(density)
        CosmicVariant.ARCS -> CosmicFrontGeometry.arcsGroup(density)
        CosmicVariant.CRATERS -> craters(spritePx(variant, density) / 2f, density)
        CosmicVariant.RINGED -> ringed(spritePx(variant, density) / 2f, density)
        CosmicVariant.CONSTELLATION -> constellation(spritePx(variant, density) / 2f, density)
        CosmicVariant.SPIRAL -> spiral(spritePx(variant, density) / 2f, density)
    }

    private fun craters(half: Float, u: Float): OrnamentGroup {
        val shapes = ArrayList<OrnamentShape>()
        for ((i, c) in CRATERS.withIndex()) {
            shapes += OrnamentShape.Dot(half + c.first * u, half + c.second * u, c.third * u)
            if (i == 0) shapes += OrnamentShape.Ring(half + c.first * u, half + c.second * u, (c.third + 3.5f) * u, CRATER_RIM_WIDTH * u)
        }
        return OrnamentGroup("front-craters", shapes)
    }

    private fun ringed(half: Float, u: Float): OrnamentGroup {
        val shapes = ArrayList<OrnamentShape>()
        shapes += OrnamentShape.Dot(half, half, RINGED_PLANET * u)
        val tilt = RING_TILT_DEG * PI / DEG_PER_HALF_TURN
        val ct = cos(tilt).toFloat()
        val st = sin(tilt).toFloat()
        var prevX = 0f
        var prevY = 0f
        for (i in 0..RING_SEGMENTS) {
            val a = 2.0 * PI * i / RING_SEGMENTS
            val ex = RING_A * cos(a).toFloat()
            val ey = RING_B * sin(a).toFloat()
            val x = half + (ex * ct - ey * st) * u
            val y = half + (ex * st + ey * ct) * u
            if (i > 0) shapes += OrnamentShape.Segment(prevX, prevY, x, y, RING_WIDTH * u)
            prevX = x
            prevY = y
        }
        return OrnamentGroup("front-ringed", shapes)
    }

    private fun constellation(half: Float, u: Float): OrnamentGroup {
        val shapes = ArrayList<OrnamentShape>()
        for (i in 1 until STARS.size) {
            val a = STARS[i - 1]
            val b = STARS[i]
            shapes += OrnamentShape.Segment(
                half + a.first * u, half + a.second * u, half + b.first * u, half + b.second * u, CONSTELLATION_LINK * u
            )
        }
        for (s in STARS) shapes += OrnamentShape.Dot(half + s.first * u, half + s.second * u, s.third * u)
        return OrnamentGroup("front-constellation", shapes)
    }

    private fun spiral(half: Float, u: Float): OrnamentGroup {
        val shapes = ArrayList<OrnamentShape>()
        shapes += OrnamentShape.Dot(half, half, SPIRAL_CORE * u)
        val thetaMax = SPIRAL_TURNS * 2.0 * PI
        for (arm in 0..1) {
            val offset = arm * PI
            var prevX = 0f
            var prevY = 0f
            for (i in 0..SPIRAL_SEGMENTS) {
                val theta = thetaMax * i / SPIRAL_SEGMENTS
                val r = (SPIRAL_R0 + (SPIRAL_R1 - SPIRAL_R0) * (theta / thetaMax)).toFloat() * u
                val x = half + r * cos(theta + offset).toFloat()
                val y = half + r * sin(theta + offset).toFloat()
                if (i > 0) shapes += OrnamentShape.Segment(prevX, prevY, x, y, SPIRAL_WIDTH * u)
                prevX = x
                prevY = y
            }
        }
        return OrnamentGroup("front-spiral", shapes)
    }
}

/** Satu sprite yang ditaruh pada kartu: pojok kiri-atas ([x],[y]) dalam px (boleh keluar kartu; dipotong bentuk kartu) dan skala. */
internal class Placement(val variant: CosmicVariant, val corner: Corner, val x: Float, val y: Float, val scale: Float)

internal enum class Corner { TOP_END, BOTTOM_END, BOTTOM_START, TOP_START }

internal object CosmicVariety {
    const val MIN_CARD_WIDTH_DP = 200f
    const val MIN_CARD_HEIGHT_DP = 56f
    const val SCALE_MIN = 0.80f
    const val SCALE_SPAN = 0.35f
    const val INSET_X_MIN_DP = 14f
    const val INSET_X_SPAN_DP = 28f
    const val INSET_Y_MIN_DP = 12f
    const val INSET_Y_SPAN_DP = 26f

    private const val NONE_CUTOFF = 0.18f
    private const val ONE_CUTOFF = 0.82f
    private const val TOP_END_CUT = 0.30f
    private const val BOTTOM_END_CUT = 0.65f
    private const val BOTTOM_START_CUT = 0.85f
    private const val MIX_A = -1640531527
    private const val MIX_B = 0x2C1B3C6D
    private const val MIX_C = 0x297A2D39
    private const val SHIFT_A = 15
    private const val SHIFT_B = 12

    /** Campur bit benih kartu (mis. hash posisi komposisi) supaya benih berdekatan tidak menghasilkan pola mirip. */
    fun mix(seed: Int): Int {
        var h = seed * MIX_A
        h = h xor (h ushr SHIFT_A)
        h *= MIX_B
        h = h xor (h ushr SHIFT_B)
        h *= MIX_C
        return h xor (h ushr SHIFT_A)
    }

    private fun cornerFor(roll: Float): Corner = when {
        roll < TOP_END_CUT -> Corner.TOP_END
        roll < BOTTOM_END_CUT -> Corner.BOTTOM_END
        roll < BOTTOM_START_CUT -> Corner.BOTTOM_START
        else -> Corner.TOP_START
    }

    private fun opposite(c: Corner): Corner = when (c) {
        Corner.TOP_END -> Corner.BOTTOM_START
        Corner.BOTTOM_END -> Corner.TOP_START
        Corner.BOTTOM_START -> Corner.TOP_END
        Corner.TOP_START -> Corner.BOTTOM_END
    }

    private fun place(variant: CosmicVariant, corner: Corner, rnd: Random, cardW: Float, cardH: Float, d: Float): Placement {
        val scale = SCALE_MIN + SCALE_SPAN * rnd.nextFloat()
        val ix = (INSET_X_MIN_DP + INSET_X_SPAN_DP * rnd.nextFloat()) * d
        val iy = (INSET_Y_MIN_DP + INSET_Y_SPAN_DP * rnd.nextFloat()) * d
        val cx = if (corner == Corner.TOP_END || corner == Corner.BOTTOM_END) cardW - ix else ix
        val cy = if (corner == Corner.TOP_END || corner == Corner.TOP_START) iy else cardH - iy
        val size = CosmicVariantGeometry.spritePx(variant, d) * scale
        return Placement(variant, corner, cx - size / 2f, cy - size / 2f, scale)
    }

    /**
     * Pilih 0-2 sprite untuk kartu [cardW] x [cardH] (px) pada [density], deterministik dari [seed]. Kartu sempit/pendek tidak
     * mendapat sprite. Sprite kedua selalu bentuk berbeda dan di pojok diagonal-lawan dari yang pertama.
     */
    fun pick(seed: Int, cardW: Float, cardH: Float, density: Float): List<Placement> {
        if (cardW < MIN_CARD_WIDTH_DP * density || cardH < MIN_CARD_HEIGHT_DP * density) return emptyList()
        val eligible = CosmicVariant.entries.filter { cardH >= it.minHeightDp * density }
        if (eligible.isEmpty()) return emptyList()
        val rnd = Random(mix(seed))
        val roll = rnd.nextFloat()
        val count = if (roll < NONE_CUTOFF) 0 else if (roll < ONE_CUTOFF || eligible.size < 2) 1 else 2
        if (count == 0) return emptyList()
        val first = eligible[rnd.nextInt(eligible.size)]
        val firstCorner = cornerFor(rnd.nextFloat())
        val out = ArrayList<Placement>(count)
        out += place(first, firstCorner, rnd, cardW, cardH, density)
        if (count == 2) {
            val others = eligible.filter { it != first }
            out += place(others[rnd.nextInt(others.size)], opposite(firstCorner), rnd, cardW, cardH, density)
        }
        return out
    }
}

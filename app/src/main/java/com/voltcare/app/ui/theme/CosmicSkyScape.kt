package com.voltcare.app.ui.theme

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Batch 1.0.59 (redesain tema Cosmic Orange, FASE 1 = instrumentasi): pemandangan langit MURNI (tanpa `android.graphics`):
 * noise deterministik, nebula berlapis (pita oranye + awan cyan/violet), bola berbayang 3D (planet oranye bersumur + bulan),
 * dan tata letaknya. Pelukis bitmap di `CosmicBaker.kt` hanya memanggil fungsi di sini lalu menggambar sekali ke bitmap.
 * Semua warna dibatasi (cap) supaya latar tanpa kartu tetap memenuhi anggaran kontras di `CosmicReadability`.
 */
internal object CosmicNoise {
    private const val K1 = 374761393
    private const val K2 = 668265263
    private const val K3 = 1274126177
    private const val SHIFT_A = 13
    private const val SHIFT_B = 16
    private const val MASK24 = 0xFFFFFF
    private const val NORM24 = 16777215f
    private const val OCTAVE_SEED_STEP = 101

    private fun hash(ix: Int, iy: Int, seed: Int): Float {
        var h = ix * K1 + iy * K2 + seed * K3
        h = (h xor (h ushr SHIFT_A)) * K3
        h = h xor (h ushr SHIFT_B)
        return (h and MASK24) / NORM24
    }

    /** Noise nilai bilinear berhaluskan smoothstep, hasil 0..1. */
    fun value(x: Float, y: Float, seed: Int): Float {
        val fx0 = floor(x)
        val fy0 = floor(y)
        val tx = x - fx0
        val ty = y - fy0
        val sx = tx * tx * (3f - 2f * tx)
        val sy = ty * ty * (3f - 2f * ty)
        val ix = fx0.toInt()
        val iy = fy0.toInt()
        val a = hash(ix, iy, seed)
        val b = hash(ix + 1, iy, seed)
        val c = hash(ix, iy + 1, seed)
        val d = hash(ix + 1, iy + 1, seed)
        return a + (b - a) * sx + (c - a) * sy + (a - b - c + d) * sx * sy
    }

    /** Fractal Brownian motion [octaves] lapis, hasil dinormalisasi 0..1. */
    fun fbm(x: Float, y: Float, seed: Int, octaves: Int): Float {
        var sum = 0f
        var amp = 0.5f
        var freq = 1f
        var total = 0f
        for (o in 0 until octaves) {
            sum += amp * value(x * freq, y * freq, seed + o * OCTAVE_SEED_STEP)
            total += amp
            amp *= 0.5f
            freq *= 2f
        }
        return sum / total
    }

    fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}

/** Piksel resolusi-rendah nebula (ARGB lurus) untuk diperbesar bilinear saat bake. */
internal class NebulaGrid(val width: Int, val height: Int, val pixels: IntArray)

internal object CosmicNebula {
    /** Satu lapis awan: warna, alfa puncak, benih/frekuensi noise, dan bobot ruang (pita diagonal atau gumpalan). */
    class Layer(
        val rgb: Int,
        val maxAlpha: Float,
        val seed: Int,
        val freq: Float,
        val ribbon: Boolean,
        val cx: Float,
        val cy: Float,
        val radius: Float
    )

    /** Alfa komposit nebula per piksel TIDAK pernah melebihi ini (anggaran kontras). */
    const val ALPHA_CAP = 0.50f

    const val CELL_PX = 6

    private const val RIBBON_AX = 1.15f
    private const val RIBBON_AY = 0.045f
    private const val RIBBON_BX = -0.05f
    private const val RIBBON_BY = 0.70f
    private const val RIBBON_WIDTH = 0.26f
    private const val OCTAVES = 4
    private const val CLOUD_LO = 0.34f
    private const val CLOUD_HI = 0.72f
    private const val BLOB_LO = 0.36f
    private const val BLOB_HI = 0.74f
    private const val BLOB_POWER = 1.4f
    private const val RIBBON_FLOOR = 0.30f
    private const val RIBBON_GAIN = 0.70f
    private const val RIBBON_GATE_LO = 0.05f
    private const val RIBBON_GATE_HI = 0.6f
    private const val RIBBON_GATE_SHIFT = 0.2f
    private const val BYTE = 255f

    // Pita oranye (utama) + bara kiri-bawah + awan dingin cyan/violet/teal. cx,cy = pecahan lebar/tinggi; radius = satuan lebar.
    val LAYERS = listOf(
        Layer(0xF0620C, 0.44f, 11, 2.0f, true, 0f, 0f, 0f),
        Layer(0xF0620C, 0.22f, 17, 2.4f, false, 0.10f, 0.92f, 0.55f),
        Layer(0x1FB8D8, 0.22f, 23, 3.0f, false, 0.02f, 0.58f, 0.70f),
        Layer(0x7A55F0, 0.26f, 37, 3.0f, false, 0.98f, 0.85f, 0.75f),
        Layer(0x1FA6D6, 0.08f, 41, 2.5f, false, 0.50f, 0.36f, 0.50f)
    )

    /** Bobot pita 0..1 di titik ([px],[py]) dalam satuan lebar; [aspect] = tinggi/lebar. */
    fun ribbonWeight(px: Float, py: Float, aspect: Float): Float {
        val ay = RIBBON_AY * aspect
        val by = RIBBON_BY * aspect
        val dx = RIBBON_BX - RIBBON_AX
        val dy = by - ay
        val t = ((px - RIBBON_AX) * dx + (py - ay) * dy) / (dx * dx + dy * dy)
        val d = hypot(px - (RIBBON_AX + t * dx), py - (ay + t * dy))
        val k = d / RIBBON_WIDTH
        return exp(-(k * k))
    }

    private fun blobWeight(layer: Layer, px: Float, py: Float, aspect: Float): Float {
        val d = hypot(px - layer.cx, py - layer.cy * aspect)
        return max(0f, 1f - d / layer.radius).pow(BLOB_POWER)
    }

    /** Alfa lapis [layer] di ([px],[py]); selalu di [0, maxAlpha]. */
    fun alphaAt(layer: Layer, px: Float, py: Float, aspect: Float): Float {
        val f = CosmicNoise.fbm(px * layer.freq, py * layer.freq, layer.seed, OCTAVES)
        val cloud = if (layer.ribbon) {
            val wgt = ribbonWeight(px, py, aspect)
            CosmicNoise.smoothstep(CLOUD_LO, CLOUD_HI, f) * (RIBBON_FLOOR + RIBBON_GAIN * wgt) *
                CosmicNoise.smoothstep(RIBBON_GATE_LO, RIBBON_GATE_HI, wgt + RIBBON_GATE_SHIFT)
        } else {
            CosmicNoise.smoothstep(BLOB_LO, BLOB_HI, f) * blobWeight(layer, px, py, aspect)
        }
        return layer.maxAlpha * cloud.coerceIn(0f, 1f)
    }

    /** Komposit semua lapis (over berurutan) di titik piksel ([x],[y]) kanvas [w] x [h]; ARGB lurus, alfa <= [ALPHA_CAP]. */
    fun composeAt(x: Float, y: Float, w: Float, h: Float): Int {
        val aspect = h / w
        val px = x / w
        val py = y / w
        var r = 0f
        var g = 0f
        var b = 0f
        var total = 0f
        for (layer in LAYERS) {
            val a = alphaAt(layer, px, py, aspect)
            if (a <= 0f) continue
            r = ((layer.rgb shr 16) and 0xFF) * a + r * (1f - a)
            g = ((layer.rgb shr 8) and 0xFF) * a + g * (1f - a)
            b = (layer.rgb and 0xFF) * a + b * (1f - a)
            total = a + total * (1f - a)
        }
        val alpha = min(total, ALPHA_CAP)
        if (alpha <= 0f) return 0
        val ri = (r / total).roundToInt().coerceIn(0, 255)
        val gi = (g / total).roundToInt().coerceIn(0, 255)
        val bi = (b / total).roundToInt().coerceIn(0, 255)
        return ((alpha * BYTE).roundToInt() shl 24) or (ri shl 16) or (gi shl 8) or bi
    }

    /** Render resolusi-rendah ([CELL_PX] piksel per sel) untuk kanvas [w] x [h]. */
    fun renderLowRes(w: Int, h: Int): NebulaGrid {
        val lw = (w + CELL_PX - 1) / CELL_PX
        val lh = (h + CELL_PX - 1) / CELL_PX
        val out = IntArray(lw * lh)
        for (y in 0 until lh) {
            for (x in 0 until lw) {
                out[y * lw + x] = composeAt((x + 0.5f) * CELL_PX, (y + 0.5f) * CELL_PX, w.toFloat(), h.toFloat())
            }
        }
        return NebulaGrid(lw, lh, out)
    }
}

/** Gaya bola berbayang: warna bayangan/tengah/terang, rim dingin (fresnel), halo atmosfer, pita awan opsional. */
internal class SphereStyle(
    val shadowRgb: Int,
    val midRgb: Int,
    val litRgb: Int,
    val rimRgb: Int,
    val rimAlpha: Float,
    val haloRgb: Int,
    val haloAlpha: Float,
    val banded: Boolean
)

internal object CosmicSphere {
    // Planet oranye berpita (rim cyan tipis, halo oranye) dan bulan dingin polos; terang maksimum dibatasi (anggaran kontras).
    val PLANET = SphereStyle(0x160A1A, 0x5A220A, 0x7E360B, 0x40C8E6, 0.08f, 0xF0620C, 0.16f, true)
    val MOON = SphereStyle(0x0E1628, 0x1C3248, 0x2C4C66, 0x40C8E6, 0f, 0x000000, 0f, false)

    const val HALO_WIDTH = 0.18f
    private const val EDGE_PX = 1.5f
    private const val LIGHT_X = -0.5503f
    private const val LIGHT_Y = -0.6003f
    private const val LIGHT_Z = 0.5803f
    private const val DIFFUSE_POWER = 0.85f
    private const val MID_STOP = 0.5f
    private const val BAND_BASE = 0.88f
    private const val BAND_DEPTH = 0.12f
    private const val BAND_FREQ = 10f
    private const val BAND_WARP = 2f
    private const val BAND_NOISE_FREQ = 1.5f
    private const val BAND_SEED = 5
    private const val RIM_POWER = 3
    private const val BYTE = 255f

    private fun lerpChannel(a: Int, b: Int, t: Float): Float = a + (b - a) * t

    private fun channel(rgb: Int, shift: Int): Int = (rgb shr shift) and 0xFF

    /** Satu kanal warna badan bola: gradien bayangan->tengah->terang x pita, dibatasi warna terang, lalu campuran rim dingin. */
    private fun shadeChannel(style: SphereStyle, shift: Int, from: Int, to: Int, t: Float, band: Float, rimA: Float): Int {
        val lit = channel(style.litRgb, shift)
        val body = min(lit.toFloat(), lerpChannel(channel(from, shift), channel(to, shift), t) * band)
        val mixed = body * (1f - rimA) + channel(style.rimRgb, shift) * rimA
        return mixed.roundToInt().coerceIn(0, 255)
    }

    /**
     * Piksel ARGB lurus untuk titik ber-normal ([nx],[ny]) pada bola berjari-jari [radiusPx] piksel (koordinat dinormalkan,
     * pusat = 0,0, tepi = 1). Di dalam cakram: badan + pita + rim; di luar (sampai 1 + [HALO_WIDTH]): halo; selain itu 0.
     */
    fun pixel(style: SphereStyle, nx: Float, ny: Float, radiusPx: Float): Int {
        val d2 = nx * nx + ny * ny
        if (d2 <= 1f) {
            val nz = sqrt(1f - d2)
            val dif = max(0f, nx * LIGHT_X + ny * LIGHT_Y + nz * LIGHT_Z).pow(DIFFUSE_POWER)
            val low = dif < MID_STOP
            val t = if (low) dif / MID_STOP else (dif - MID_STOP) / (1f - MID_STOP)
            val from = if (low) style.shadowRgb else style.midRgb
            val to = if (low) style.midRgb else style.litRgb
            var band = 1f
            if (style.banded) {
                val warp = CosmicNoise.value(nx * BAND_NOISE_FREQ, ny * BAND_NOISE_FREQ, BAND_SEED)
                band = BAND_BASE + BAND_DEPTH * (0.5f + 0.5f * sin(ny * BAND_FREQ + BAND_WARP * warp))
            }
            val rimA = (1f - nz).pow(RIM_POWER) * style.rimAlpha
            val r = shadeChannel(style, 16, from, to, t, band, rimA)
            val g = shadeChannel(style, 8, from, to, t, band, rimA)
            val b = shadeChannel(style, 0, from, to, t, band, rimA)
            val edge = ((1f - sqrt(d2)) * radiusPx / EDGE_PX).coerceIn(0f, 1f)
            return ((edge * BYTE).roundToInt() shl 24) or (r shl 16) or (g shl 8) or b
        }
        val halo = (1f - (sqrt(d2) - 1f) / HALO_WIDTH).coerceIn(0f, 1f) * style.haloAlpha
        if (halo <= 0f) return 0
        return ((halo * BYTE).roundToInt() shl 24) or (style.haloRgb and 0xFFFFFF)
    }
}

/** Tata letak bola di langit (planet pojok kanan-atas, bulan kiri-bawah) + posisi kawah (sumur) pada permukaannya. */
internal object CosmicBodies {
    const val PLANET_X = 0.93f
    const val PLANET_Y = 0.10f
    const val PLANET_RADIUS = 0.34f
    const val MOON_X = 0.10f
    const val MOON_Y = 0.80f
    const val MOON_RADIUS = 0.085f

    /** Orbit: jari-jari cincin alur terhadap jari-jari planet + tebal alur (satuan lebar). */
    val ORBIT_RATIOS = floatArrayOf(1.55f, 1.9f, 2.3f)
    const val ORBIT_WIDTH = 0.004f

    /** Kawah planet: (dx, dy, r) terhadap jari-jari planet. */
    val PLANET_CRATERS = listOf(
        Triple(-0.38f, 0.02f, 0.14f),
        Triple(-0.05f, 0.44f, 0.10f),
        Triple(-0.60f, 0.40f, 0.075f),
        Triple(0.18f, -0.30f, 0.065f),
        Triple(-0.20f, -0.38f, 0.05f)
    )

    /** Kawah bulan: (dx, dy, r) terhadap jari-jari bulan. */
    val MOON_CRATERS = listOf(Triple(-0.3f, 0.1f, 0.22f), Triple(0.25f, -0.35f, 0.12f))

    fun planetCx(w: Float): Float = PLANET_X * w
    fun planetCy(w: Float): Float = PLANET_Y * w
    fun planetR(w: Float): Float = PLANET_RADIUS * w
    fun moonCx(w: Float): Float = MOON_X * w
    fun moonCy(h: Float): Float = MOON_Y * h
    fun moonR(w: Float): Float = MOON_RADIUS * w

    /** Apakah titik ([x],[y]) berada di dalam jangkauan (badan + halo) planet atau bulan. */
    fun inBodyReach(x: Float, y: Float, w: Float, h: Float): Boolean {
        val reachP = planetR(w) * (1f + CosmicSphere.HALO_WIDTH)
        val reachM = moonR(w) * (1f + CosmicSphere.HALO_WIDTH)
        return hypot(x - planetCx(w), y - planetCy(w)) < reachP || hypot(x - moonCx(w), y - moonCy(h)) < reachM
    }
}

/** Meteor (Batch 1.0.88): goresan jatuh tipis; kepala di ([hx],[hy]), ekor ke ([tx],[ty]); lebar garis [width] px, alfa kepala [alpha], warna [rgb]. */
internal class CosmicMeteor(
    val hx: Float,
    val hy: Float,
    val tx: Float,
    val ty: Float,
    val width: Float,
    val alpha: Float,
    val rgb: Int
)

/**
 * Meteor langit KHAS Cosmic Orange (Batch 1.0.88, murni): empat goresan jatuh sejajar pita nebula (ekor naik ke kanan-atas pada
 * [ANGLE_DEG] derajat dari mendatar), di-bake sekali bersama langit. Garis setipis [WIDTH_DP] (<= [THIN_MAX_DP], lebih kecil dari
 * satu goresan huruf, sama seperti bintang) sehingga tidak masuk anggaran kontras area; tidak pernah di jangkauan planet/bulan.
 */
internal object CosmicMeteors {
    const val ANGLE_DEG = 55.0
    const val WIDTH_DP = 1.2f
    const val THIN_MAX_DP = 1.6f
    const val HEAD_ALPHA = 0.34f
    private const val DEG_PER_HALF_TURN = 180.0

    private class Spec(val x: Float, val y: Float, val length: Float, val rgb: Int)

    // (kepala x / lebar, kepala y / tinggi, panjang / lebar, warna): hangat dan dingin berselang-seling.
    private val SPECS = listOf(
        Spec(0.30f, 0.17f, 0.17f, 0xFFD9B8),
        Spec(0.70f, 0.34f, 0.14f, 0xBFEFFF),
        Spec(0.22f, 0.58f, 0.12f, 0xBFEFFF),
        Spec(0.58f, 0.73f, 0.15f, 0xFFD9B8)
    )

    fun layout(w: Float, h: Float): List<CosmicMeteor> {
        if (w <= 0f || h <= 0f) return emptyList()
        val dp = w / CosmicSpec.REFERENCE_WIDTH_DP
        val rad = ANGLE_DEG * PI / DEG_PER_HALF_TURN
        val ux = cos(rad).toFloat()
        val uy = (-sin(rad)).toFloat()
        return SPECS.map { s ->
            val hx = s.x * w
            val hy = s.y * h
            val length = s.length * w
            CosmicMeteor(hx, hy, hx + ux * length, hy + uy * length, WIDTH_DP * dp, HEAD_ALPHA, s.rgb)
        }
    }
}

/** Satelit kecil (Batch 1.0.88) di cincin orbit ke-[ringIndex] planet: pusat ([x],[y]), inti [radius] px, halo [haloRadius] px. */
internal class CosmicSatellite(
    val x: Float,
    val y: Float,
    val radius: Float,
    val haloRadius: Float,
    val rgb: Int,
    val ringIndex: Int
)

/**
 * Satelit orbit KHAS Cosmic Orange (Batch 1.0.88, murni): tiga titik terang tepat di atas alur orbit planet
 * ([CosmicBodies.ORBIT_RATIOS]), dilukis setelah relief alur supaya tampak berjalan di dalamnya. Titik <= 1,6 dp: di luar anggaran area.
 */
internal object CosmicOrbitals {
    const val HALO_DP = 5f
    private const val DEG_PER_HALF_TURN = 180.0

    private class Spec(val ring: Int, val angleDeg: Double, val rgb: Int, val radiusDp: Float)

    // (indeks cincin, sudut derajat dari sumbu x searah jarum jam layar, warna, jari-jari dp): ke arah kiri-bawah planet = di dalam layar.
    private val SPECS = listOf(
        Spec(0, 140.0, 0xFFB27A, 1.6f),
        Spec(1, 118.0, 0x8FE6F8, 1.3f),
        Spec(2, 163.0, 0xFFFFFF, 1.1f)
    )

    fun layout(w: Float): List<CosmicSatellite> {
        if (w <= 0f) return emptyList()
        val dp = w / CosmicSpec.REFERENCE_WIDTH_DP
        val cx = CosmicBodies.planetCx(w)
        val cy = CosmicBodies.planetCy(w)
        val pr = CosmicBodies.planetR(w)
        return SPECS.map { s ->
            val ring = pr * CosmicBodies.ORBIT_RATIOS[s.ring]
            val rad = s.angleDeg * PI / DEG_PER_HALF_TURN
            CosmicSatellite(
                cx + ring * cos(rad).toFloat(),
                cy + ring * sin(rad).toFloat(),
                s.radiusDp * dp,
                HALO_DP * dp,
                s.rgb,
                s.ring
            )
        }
    }
}

/** Kilau empat arah di dekat tepi kartu (Batch 1.0.88): pusat ([x],[y]) px koordinat kartu, panjang lengan [arm] px, warna [rgb]. */
internal class CosmicSparkle(val x: Float, val y: Float, val arm: Float, val rgb: Int)

/**
 * Kilau kartu KHAS Cosmic Orange (Batch 1.0.88, murni): satu bintang empat arah kecil per kartu (peluang [CHANCE]) di tepi atas
 * atau bawah, posisi/warna dari benih posisi komposisi kartu. Pusatnya [EDGE_INSET_DP] dari tepi dengan lengan [ARM_DP], jadi
 * seluruhnya di dalam padding kartu (>= 12 dp) dan tidak menyentuh teks. Garis tipis: di luar anggaran kontras area.
 */
internal object CosmicSparkles {
    const val MIN_CARD_WIDTH_DP = 160f
    const val MIN_CARD_HEIGHT_DP = 48f
    const val CHANCE = 0.70f
    const val ARM_DP = 4.5f
    const val EDGE_INSET_DP = 6f
    const val SIDE_INSET_DP = 14f
    const val STROKE_DP = 0.8f
    const val CORE_DP = 0.9f
    private const val SALT = 0x5F3759DF
    private val TINTS = intArrayOf(0xFFE2C4, 0xBFEFFF, 0xFFFFFF)

    /** Kilau untuk kartu [cardW] x [cardH] (px) pada [density], deterministik dari [seed]; null bila kartu kecil atau undian tak jatuh. */
    fun pick(seed: Int, cardW: Float, cardH: Float, density: Float): CosmicSparkle? {
        if (cardW < MIN_CARD_WIDTH_DP * density || cardH < MIN_CARD_HEIGHT_DP * density) return null
        val rnd = Random(CosmicVariety.mix(seed) xor SALT)
        if (rnd.nextFloat() >= CHANCE) return null
        val side = SIDE_INSET_DP * density
        val x = side + (cardW - 2f * side) * rnd.nextFloat()
        val onTop = rnd.nextBoolean()
        val y = if (onTop) EDGE_INSET_DP * density else cardH - EDGE_INSET_DP * density
        return CosmicSparkle(x, y, ARM_DP * density, TINTS[rnd.nextInt(TINTS.size)])
    }
}

package com.voltcare.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Batch 1.0.57 (tema Cosmic Orange, FASE 1/2 = instrumentasi): oranye kosmik dipadukan spektrum dingin (cyan, azure, violet,
 * teal) di atas langit indigo-malam. Berkas ini MURNI (tanpa `android.graphics`, tanpa wiring ke UI): palet, skema warna M3,
 * anggaran keterbacaan, dan geometri. Pelukis bitmap ada di `CosmicBaker.kt`; menyambungkan ke `VcThemeId`/`VcCard`/navbar =
 * fase 2 (Batch 1.0.58). Sampai fase 2 berkas ini TIDAK dipakai kode UI mana pun, jadi perilaku app tidak berubah.
 *
 * Perbedaan inti dari Glass Burgundy: relief sumur 3D ada DUA lapis, (1) di langit statis seperti sebelumnya, dan (2) sebagai
 * SPRITE kecil yang digambar DI ATAS panel kartu (di depan tint kartu, di belakang teks) sehingga tidak lagi tertutup kartu.
 * Semuanya di-bake SATU KALI ke bitmap (tanpa blur/shader/shadow realtime): per frame hanya `drawImage`.
 */
internal object CosmicPalette {
    val Orange = Color(0xFFFF7A1F)
    val OrangeSoft = Color(0xFFFFB27A)
    val Ember = Color(0xFF5C2308)
    val Cyan = Color(0xFF35D6EE)
    val Azure = Color(0xFF5AA9FF)
    val Violet = Color(0xFFA99BFF)
    val Teal = Color(0xFF2BD4B4)
    val TextPrimary = Color(0xFF000000.toInt() or CosmicReadability.TEXT_PRIMARY_RGB)
    val TextMuted = Color(0xFF000000.toInt() or CosmicReadability.TEXT_MUTED_RGB)
    val OnOrange = Color(0xFF2B1100)
}

/** Skema warna gelap tema Cosmic Orange. `background` TRANSPARAN supaya langit bitmap tampak di belakang seluruh layar. */
internal val CosmicColorScheme = darkColorScheme(
    primary = CosmicPalette.Orange,
    onPrimary = CosmicPalette.OnOrange,
    primaryContainer = CosmicPalette.Ember,
    onPrimaryContainer = Color(0xFFFFDCC4),
    inversePrimary = Color(0xFFB5470A),
    secondary = CosmicPalette.Cyan,
    onSecondary = Color(0xFF02222B),
    secondaryContainer = Color(0xFF0F3A52),
    onSecondaryContainer = Color(0xFFC9F1FF),
    tertiary = CosmicPalette.Violet,
    onTertiary = Color(0xFF17103F),
    tertiaryContainer = Color(0xFF34297A),
    onTertiaryContainer = Color(0xFFE2DCFF),
    background = Color.Transparent,
    onBackground = CosmicPalette.TextPrimary,
    surface = Color(0xFF0E0B24),
    onSurface = CosmicPalette.TextPrimary,
    surfaceVariant = Color(0x2EFFFFFF),
    onSurfaceVariant = CosmicPalette.TextMuted,
    surfaceTint = CosmicPalette.Orange,
    inverseSurface = CosmicPalette.TextPrimary,
    inverseOnSurface = Color(0xFF1A1236),
    error = VcRedDark,
    onError = VcOnAccent,
    errorContainer = Color(0xFF5C1219),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF8E88B0),
    outlineVariant = Color(0xFF3F3A66),
    scrim = Color.Black,
    surfaceContainerLowest = Color(0xFF080618),
    surfaceContainerLow = Color(0xFF0E0B24),
    surfaceContainer = Color(0xFF151030),
    surfaceContainerHigh = Color(0xFF1C163C),
    surfaceContainerHighest = Color(0x2EFFFFFF)
)

/** Gaya satu lapis relief sumur: warna RGB + alfa tiap bagian (lantai alur, bayangan, cahaya, bibir, oklusi). */
internal class WellStyle(
    val floorRgb: Int,
    val floorAlpha: Float,
    val occlusionRgb: Int,
    val occlusionAlpha: Float,
    val lipRgb: Int,
    val lipAlpha: Float,
    val shadowRgb: Int,
    val shadowAlpha: Float,
    val lightRgb: Int,
    val lightAlpha: Float
)

/** Langit: gradien dasar indigo-malam. Nebula, planet, bulan, dan bintang ada di `CosmicSkyScape.kt`. */
internal object CosmicSky {
    val BASE_STOPS = intArrayOf(0xFF0A0E2E.toInt(), 0xFF1B0D36.toInt(), 0xFF04141F.toInt())
}

/** Konstanta tata letak + gaya. Satuan "dp" = piksel per densitas layar, jadi hasil bake identik lintas perangkat. */
internal object CosmicSpec {
    const val REFERENCE_WIDTH_DP = 360f

    /** Sisi sprite persegi (dp). Cincin terluar + 3 sigma blur harus muat di dalamnya (diuji di `CosmicThemeTest`). */
    const val DIAL_SPRITE_DP = 104f
    const val ARCS_SPRITE_DP = 112f

    /** Kedalaman relief sprite depan (dp) dan langit (rasio x lebar layar). */
    const val FRONT_DEPTH_DP = 2f
    const val SKY_DEPTH_RATIO = 0.005f

    /** Pusat dial = [DIAL_INSET_DP] dari tepi atas dan tepi akhir kartu; pusat busur = [ARCS_INSET_DP] dari tepi bawah dan awal. */
    const val DIAL_INSET_DP = 30f
    const val ARCS_INSET_DP = 14f

    /** Kartu lebih kecil dari ini tidak diberi sprite (ubin grid sempit: relief akan menabrak teks). */
    const val DIAL_MIN_WIDTH_DP = 200f
    const val DIAL_MIN_HEIGHT_DP = 64f
    const val ARCS_MIN_WIDTH_DP = 200f
    const val ARCS_MIN_HEIGHT_DP = 96f

    /** Anggaran memori sprite depan (kedua sprite lama, ARGB_8888) pada densitas terbesar yang diuji. */
    const val SPRITE_BYTES_BUDGET = 2 * 1024 * 1024

    /** Anggaran memori seluruh kumpulan varian sprite depan (enam bentuk) pada densitas terbesar yang diuji. */
    const val POOL_BYTES_BUDGET = 6 * 1024 * 1024

    private const val BYTES_PER_PIXEL = 4

    // Sprite depan: lantai alur ember (oranye gelap), bibir luar hangat, dinding dalam menghadap cahaya = cyan-putih dingin.
    val FRONT_STYLE = WellStyle(
        floorRgb = 0x6B2508, floorAlpha = 0.50f,
        occlusionRgb = 0x070414, occlusionAlpha = 0.20f,
        lipRgb = 0xFFB27A, lipAlpha = 0.14f,
        shadowRgb = 0x04020C, shadowAlpha = 0.75f,
        lightRgb = 0xA9E4FF, lightAlpha = 0.20f
    )

    // Relief langit: lebih redup dari sprite depan (kartu menutupinya dengan tint; teks tanpa kartu langsung terkena).
    val SKY_STYLE = WellStyle(
        floorRgb = 0x3A1406, floorAlpha = 0.45f,
        occlusionRgb = 0x070414, occlusionAlpha = 0.14f,
        lipRgb = 0xFFB27A, lipAlpha = 0.08f,
        shadowRgb = 0x04020C, shadowAlpha = 0.55f,
        lightRgb = 0xA9E4FF, lightAlpha = 0.10f
    )

    fun spritePx(dp: Float, density: Float): Int = ceil(dp * density).toInt()

    /** Total byte seluruh varian sprite depan (enam bentuk) pada [density]. */
    fun poolBytes(density: Float): Long =
        CosmicVariant.entries.sumOf { v -> CosmicVariantGeometry.spritePx(v, density).toLong().let { it * it } } * BYTES_PER_PIXEL

    /** Total byte kedua sprite depan pada [density]. */
    fun spriteBytes(density: Float): Long {
        val dial = spritePx(DIAL_SPRITE_DP, density).toLong()
        val arcs = spritePx(ARCS_SPRITE_DP, density).toLong()
        return (dial * dial + arcs * arcs) * BYTES_PER_PIXEL
    }
}

/**
 * Anggaran keterbacaan Cosmic Orange (murni JVM, diuji di `CosmicThemeTest`). Kasus terburuk dihitung konservatif:
 *  - [worstBareSurface]: latar TANPA kartu = puncak tiap lapis nebula di atas warna dasar paling terang, badan planet/bulan
 *    terang maksimum (+ rim dingin), masing-masing juga ditambah relief langit terterang; dipilih yang kontrasnya terhadap
 *    teks redup terendah.
 *  - [worstCardSurface]: [worstBareSurface] ditutup tint kartu + kilau.
 *  - [worstFrontSurface]: [worstCardSurface] + wash aksen oranye (kartu sorotan) + titik terterang sprite depan.
 * Bintang (bintik <= 1,6 dp) dan halo/kilau bintang terang tidak dihitung: lebih kecil dari satu goresan huruf.
 * Batas WCAG AA teks biasa = 4,5:1.
 */
internal object CosmicReadability {
    const val TEXT_PRIMARY_RGB = 0xF6F2FC
    const val TEXT_MUTED_RGB = 0xDCD8EC
    const val AA_MIN_CONTRAST = 4.5

    /** Tint gelap kartu (ARGB): indigo-violet pekat 70%. */
    val CARD_TINT_ARGB: Int = 0xB2100A2C.toInt()

    /** Kilau putih tipis di bagian atas kartu (ARGB). */
    val CARD_SHEEN_ARGB: Int = 0x12FFFFFF

    /** Wash aksen kartu sorotan (oranye) dan alfanya. */
    const val ACCENT_RGB = 0xFF7A1F
    const val ACCENT_WASH = 0.12f

    private const val RGB_MASK = 0x00FFFFFF
    private const val BYTE = 0xFF
    private const val ALPHA_SHIFT = 24

    private fun argb(rgb: Int, alpha: Float): Int =
        (rgb and RGB_MASK) or ((alpha * BYTE).roundToInt().coerceIn(0, BYTE) shl ALPHA_SHIFT)

    /** Pilih permukaan dengan kontras teks redup TERENDAH (= terburuk untuk keterbacaan). */
    private fun worstOf(candidates: List<Int>): Int =
        candidates.minBy { GlassReadability.contrast(TEXT_MUTED_RGB, it) }

    fun worstBareSurface(): Int {
        val base = worstOf(CosmicSky.BASE_STOPS.map { it and RGB_MASK })
        val sky = CosmicSpec.SKY_STYLE
        val planet = CosmicSphere.PLANET
        val surfaces = ArrayList<Int>()
        for (layer in CosmicNebula.LAYERS) {
            surfaces += GlassReadability.blend(argb(layer.rgb, minOf(layer.maxAlpha, CosmicNebula.ALPHA_CAP)), base)
        }
        surfaces += planet.litRgb
        surfaces += GlassReadability.blend(argb(planet.rimRgb, planet.rimAlpha), planet.litRgb)
        surfaces += CosmicSphere.MOON.litRgb
        val candidates = ArrayList<Int>(surfaces)
        for (surface in surfaces) {
            candidates += GlassReadability.blend(argb(sky.lightRgb, sky.lightAlpha), surface)
            candidates += GlassReadability.blend(argb(sky.lipRgb, sky.lipAlpha), surface)
        }
        return worstOf(candidates)
    }

    fun worstCardSurface(): Int =
        GlassReadability.blend(CARD_SHEEN_ARGB, GlassReadability.blend(CARD_TINT_ARGB, worstBareSurface()))

    fun worstFrontSurface(): Int {
        val wash = GlassReadability.blend(argb(ACCENT_RGB, ACCENT_WASH), worstCardSurface())
        val front = CosmicSpec.FRONT_STYLE
        return worstOf(
            listOf(
                GlassReadability.blend(argb(front.lightRgb, front.lightAlpha), wash),
                GlassReadability.blend(argb(front.lipRgb, front.lipAlpha), wash)
            )
        )
    }
}

/**
 * Pembangun bentuk sumur (murni): "dial orbit" (inti + cincin + tik + planet) dan "busur" (cincin konsentris). [unit] = piksel per
 * satuan desain; dial terluar = 43,1 unit, busur terluar = 46,1 unit.
 */
internal object CosmicWellGeometry {
    private const val DIAL_TICKS = 24
    private const val DIAL_MAJOR_EVERY = 6
    private const val DIAL_CORE = 5.2f
    private const val PLANET_RADIUS = 3.4f
    private const val PLANET_RING = 31f
    private const val PLANET_ANGLE_DEG = -38.0
    private const val TICK_INNER = 23f
    private const val TICK_OUTER_MAJOR = 28.8f
    private const val TICK_OUTER_MINOR = 26.6f
    private const val TICK_WIDTH_MAJOR = 1.8f
    private const val TICK_WIDTH_MINOR = 1.2f
    private const val ARC_CORE = 4.2f
    private const val DEGREES_PER_HALF_TURN = 180.0

    // (radius, tebal alur) dalam satuan desain.
    private val DIAL_RINGS = listOf(11f to 1.7f, 20f to 1.2f, 31f to 1.7f, 42.5f to 1.2f)
    private val ARC_RINGS = listOf(13f to 1.6f, 24f to 1.2f, 35f to 1.6f, 45.5f to 1.2f)

    fun dial(name: String, cx: Float, cy: Float, unit: Float): OrnamentGroup {
        val shapes = ArrayList<OrnamentShape>()
        shapes += OrnamentShape.Dot(cx, cy, DIAL_CORE * unit)
        for ((radius, width) in DIAL_RINGS) shapes += OrnamentShape.Ring(cx, cy, radius * unit, width * unit)
        for (i in 0 until DIAL_TICKS) {
            val angle = 2.0 * PI * i / DIAL_TICKS
            val major = i % DIAL_MAJOR_EVERY == 0
            val r1 = (if (major) TICK_OUTER_MAJOR else TICK_OUTER_MINOR) * unit
            val c = cos(angle).toFloat()
            val s = sin(angle).toFloat()
            shapes += OrnamentShape.Segment(
                cx + TICK_INNER * unit * c, cy + TICK_INNER * unit * s, cx + r1 * c, cy + r1 * s,
                (if (major) TICK_WIDTH_MAJOR else TICK_WIDTH_MINOR) * unit
            )
        }
        val planet = PLANET_ANGLE_DEG * PI / DEGREES_PER_HALF_TURN
        shapes += OrnamentShape.Dot(
            cx + PLANET_RING * unit * cos(planet).toFloat(),
            cy + PLANET_RING * unit * sin(planet).toFloat(),
            PLANET_RADIUS * unit
        )
        return OrnamentGroup(name, shapes)
    }

    fun arcs(name: String, cx: Float, cy: Float, unit: Float): OrnamentGroup {
        val shapes = ArrayList<OrnamentShape>()
        shapes += OrnamentShape.Dot(cx, cy, ARC_CORE * unit)
        for ((radius, width) in ARC_RINGS) shapes += OrnamentShape.Ring(cx, cy, radius * unit, width * unit)
        return OrnamentGroup(name, shapes)
    }
}

/** Sprite depan kartu: bentuk di koordinat lokal sprite (pusat = tengah persegi) + aturan penempatan pada kartu. */
internal object CosmicFrontGeometry {

    fun dialSpritePx(density: Float): Int = CosmicSpec.spritePx(CosmicSpec.DIAL_SPRITE_DP, density)

    fun arcsSpritePx(density: Float): Int = CosmicSpec.spritePx(CosmicSpec.ARCS_SPRITE_DP, density)

    fun frontDepth(density: Float): Float = CosmicSpec.FRONT_DEPTH_DP * density

    fun dialGroup(density: Float): OrnamentGroup {
        val half = dialSpritePx(density) / 2f
        return CosmicWellGeometry.dial("front-dial", half, half, density)
    }

    fun arcsGroup(density: Float): OrnamentGroup {
        val half = arcsSpritePx(density) / 2f
        return CosmicWellGeometry.arcs("front-arcs", half, half, density)
    }

    /** Apakah kartu [cardW] x [cardH] (px) cukup besar untuk dial di pojok atas-akhir. */
    fun showsDial(cardW: Float, cardH: Float, density: Float): Boolean =
        cardW >= CosmicSpec.DIAL_MIN_WIDTH_DP * density && cardH >= CosmicSpec.DIAL_MIN_HEIGHT_DP * density

    /** Apakah kartu cukup besar untuk busur di pojok bawah-awal. */
    fun showsArcs(cardW: Float, cardH: Float, density: Float): Boolean =
        cardW >= CosmicSpec.ARCS_MIN_WIDTH_DP * density && cardH >= CosmicSpec.ARCS_MIN_HEIGHT_DP * density

    /** Pojok kiri-atas sprite dial pada kartu (px; boleh negatif/keluar kartu, dipotong bentuk kartu saat digambar). */
    fun dialOrigin(cardW: Float, density: Float): Pair<Float, Float> {
        val half = dialSpritePx(density) / 2f
        return (cardW - CosmicSpec.DIAL_INSET_DP * density - half) to (CosmicSpec.DIAL_INSET_DP * density - half)
    }

    /** Pojok kiri-atas sprite busur pada kartu. */
    fun arcsOrigin(cardH: Float, density: Float): Pair<Float, Float> {
        val half = arcsSpritePx(density) / 2f
        return (CosmicSpec.ARCS_INSET_DP * density - half) to (cardH - CosmicSpec.ARCS_INSET_DP * density - half)
    }
}

/** Bintang statis hasil bake: posisi/ukuran/alfa deterministik (benih tetap), tidak pernah di dalam zona terlarang. */
internal class Star(val x: Float, val y: Float, val radius: Float, val alpha: Float, val rgb: Int)

/** Tata letak langit untuk kanvas [w] x [h]: relief alur orbit + kawah planet + kawah bulan, serta medan bintang. */
internal object CosmicSkyGeometry {
    private const val STAR_SEED = 5717
    private const val BRIGHT_SEED = 99
    private const val STAR_AREA_PX2 = 12_000f
    private const val STAR_MAX = 320
    private const val STAR_ATTEMPTS_FACTOR = 5
    private const val STAR_R_MIN_DP = 0.25f
    private const val STAR_R_SPAN_DP = 0.30f
    private const val RIBBON_ACCEPT_BASE = 0.55f
    private const val RIBBON_ACCEPT_GAIN = 0.45f
    const val BRIGHT_COUNT = 14
    const val BRIGHT_Y_LIMIT = 0.95f
    const val STAR_ALPHA_MAX = 0.20f
    const val STAR_RADIUS_MAX_DP = 1.6f
    private val STAR_ALPHAS = floatArrayOf(0.10f, 0.14f, STAR_ALPHA_MAX)
    private val STAR_TINTS = intArrayOf(0xFFFFFF, 0xBFE6FF, 0xFFD9B8)

    fun reliefDepth(w: Float): Float = w * CosmicSpec.SKY_DEPTH_RATIO

    fun build(w: Float, h: Float): List<OrnamentGroup> {
        val pcx = CosmicBodies.planetCx(w)
        val pcy = CosmicBodies.planetCy(w)
        val pr = CosmicBodies.planetR(w)
        val orbits = CosmicBodies.ORBIT_RATIOS.map { OrnamentShape.Ring(pcx, pcy, pr * it, CosmicBodies.ORBIT_WIDTH * w) }
        val planetCraters = CosmicBodies.PLANET_CRATERS.map { OrnamentShape.Dot(pcx + it.first * pr, pcy + it.second * pr, it.third * pr) }
        val mcx = CosmicBodies.moonCx(w)
        val mcy = CosmicBodies.moonCy(h)
        val mr = CosmicBodies.moonR(w)
        val moonCraters = CosmicBodies.MOON_CRATERS.map { OrnamentShape.Dot(mcx + it.first * mr, mcy + it.second * mr, it.third * mr) }
        return listOf(
            OrnamentGroup("sky-orbits", orbits),
            OrnamentGroup("sky-planet-craters", planetCraters),
            OrnamentGroup("sky-moon-craters", moonCraters)
        )
    }

    /**
     * Bintang debu untuk kanvas [w] x [h]: lebih rapat di sepanjang pita nebula; titik di dalam [keepOut] atau di jangkauan
     * planet/bulan dibuang.
     */
    fun stars(w: Float, h: Float, keepOut: List<PixelBounds>): List<Star> {
        if (w <= 0f || h <= 0f) return emptyList()
        val target = (w * h / STAR_AREA_PX2).roundToInt().coerceIn(0, STAR_MAX)
        val dpPx = w / CosmicSpec.REFERENCE_WIDTH_DP
        val aspect = h / w
        val rnd = Random(STAR_SEED)
        val out = ArrayList<Star>(target)
        var attempts = 0
        while (out.size < target && attempts < target * STAR_ATTEMPTS_FACTOR) {
            attempts++
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * h
            val radius = dpPx * (STAR_R_MIN_DP + STAR_R_SPAN_DP * rnd.nextFloat())
            val alpha = STAR_ALPHAS[rnd.nextInt(STAR_ALPHAS.size)]
            val rgb = STAR_TINTS[rnd.nextInt(STAR_TINTS.size)]
            val accept = RIBBON_ACCEPT_BASE + RIBBON_ACCEPT_GAIN * CosmicNebula.ribbonWeight(x / w, y / w, aspect)
            val blocked = keepOut.any { x >= it.left && x < it.right && y >= it.top && y < it.bottom } ||
                CosmicBodies.inBodyReach(x, y, w, h)
            if (rnd.nextFloat() <= accept && !blocked) out += Star(x, y, radius, alpha, rgb)
        }
        return out
    }

    /** Bintang terang berkilau ([BRIGHT_COUNT]; warna [STAR_TINTS]); tidak di jangkauan planet/bulan. */
    fun brightStars(w: Float, h: Float): List<Star> {
        if (w <= 0f || h <= 0f) return emptyList()
        val rnd = Random(BRIGHT_SEED)
        val out = ArrayList<Star>(BRIGHT_COUNT)
        var k = 0
        var attempts = 0
        while (out.size < BRIGHT_COUNT && attempts < BRIGHT_COUNT * STAR_ATTEMPTS_FACTOR) {
            attempts++
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * h * BRIGHT_Y_LIMIT
            if (CosmicBodies.inBodyReach(x, y, w, h)) continue
            out += Star(x, y, w / CosmicSpec.REFERENCE_WIDTH_DP, STAR_ALPHA_MAX, STAR_TINTS[k % STAR_TINTS.size])
            k++
        }
        return out
    }
}

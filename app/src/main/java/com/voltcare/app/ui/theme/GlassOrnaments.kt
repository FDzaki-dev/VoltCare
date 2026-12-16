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
import androidx.core.graphics.withTranslation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Batch 1.0.29 (tema Glass Burgundy): ornamen ukiran CEKUNG 3D untuk latar. Batch 1.0.31: relief DITENANGKAN (dua motif kecil di
 * sudut, kontras rendah; paku/jalur sirkuit/jari-jari kipas dihapus) + anggaran keterbacaan [GlassReadability] yang diuji.
 * Batch 1.0.88 (dekorasi mandiri FASE 2/2): lapisan KHAS kaca yang tidak dipakai tema lain: sinar kaca diagonal + manik kaca bening
 * di latar ([GlassPanes], di-bake sekali), serta kilau diagonal + manik kartu ([GlassCardDecor]).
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

/** Sinar kaca (Batch 1.0.88): pita cahaya diagonal lembut berpusat di ([cx],[cy]); alfa = [alpha] di garis tengah, 0 di tepi (+/- [halfWidth]). */
internal class GlassShaft(val cx: Float, val cy: Float, val angleDeg: Float, val halfWidth: Float, val alpha: Float)

/** Manik kaca bening di latar (Batch 1.0.88): bola kaca berpusat di ([cx],[cy]) berjari-jari [radius] (px). */
internal class GlassBead(val cx: Float, val cy: Float, val radius: Float)

/**
 * Dekorasi latar KHAS Glass Burgundy (Batch 1.0.88, geometri MURNI, diuji di `GlassThemeTest`): dua sinar kaca diagonal (seperti
 * cahaya lewat jendela) + lima manik kaca bening di tepi layar. Hanya Glass yang memakainya. Semua ukuran relatif lebar/tinggi
 * layar. Syarat keras: tidak menyentuh kotak relief ukiran ([GlassGeometry]) dan teks redup tetap >= 4,5:1 di setiap titik yang
 * mereka terangkan ([GlassReadability.surfaceAt] + [lightAlphaAt], diuji). Garis tipis (cincin manik, kilau) <= [THIN_STROKE_DP]
 * dan tidak dihitung di anggaran area (lebih kecil dari satu goresan huruf, sama seperti bintang Cosmic).
 */
internal object GlassPanes {
    /** Warna sinar + isian manik (es pucat): satu warna supaya anggaran kontras cukup satu rumus. */
    const val DECOR_RGB = 0xCFE6FF
    const val REFERENCE_WIDTH_DP = 360f
    const val THIN_STROKE_DP = 1.2f

    const val SHAFT_ANGLE_DEG = 32f
    const val SHAFT_A_ALPHA = 0.07f
    const val SHAFT_B_ALPHA = 0.06f

    /** Profil isian manik: 0 di pusat, [BEAD_BODY_ALPHA] di [BEAD_BODY_STOP] jari-jari, [BEAD_RIM_FILL_ALPHA] di tepi. */
    const val BEAD_BODY_STOP = 0.7f
    const val BEAD_BODY_ALPHA = 0.01f
    const val BEAD_RIM_FILL_ALPHA = 0.08f

    const val BEAD_RIM_LIGHT_ALPHA = 0.30f
    const val BEAD_RIM_COOL_ALPHA = 0.08f
    const val BEAD_HIGHLIGHT_ALPHA = 0.32f
    const val BEAD_CAUSTIC_ALPHA = 0.16f
    const val BEAD_SPOT_ALPHA = 0.35f
    const val BEAD_ARC_RATIO = 0.78f
    const val BEAD_HIGHLIGHT_START_DEG = 200f
    const val BEAD_HIGHLIGHT_SWEEP_DEG = 50f
    const val BEAD_CAUSTIC_START_DEG = 20f
    const val BEAD_CAUSTIC_SWEEP_DEG = 40f
    const val BEAD_SPOT_OFFSET = 0.32f
    const val BEAD_SPOT_RADIUS_RATIO = 0.06f
    const val BEAD_SPOT_MAX_DP = 2.4f

    private const val SHAFT_A_CX = 0.40f
    private const val SHAFT_A_CY = 0.45f
    private const val SHAFT_A_HALF = 0.075f
    private const val SHAFT_B_GAP = 0.20f
    private const val SHAFT_B_HALF = 0.030f
    private const val DEG_PER_HALF_TURN = 180.0

    // (cx / lebar, cy / tinggi, radius / lebar): di tepi kiri/kanan dan bawah, di luar kotak dial (kanan-atas) dan kipas (kiri-bawah).
    private val BEADS = listOf(
        Triple(0.09f, 0.20f, 0.075f),
        Triple(0.90f, 0.36f, 0.055f),
        Triple(0.14f, 0.50f, 0.035f),
        Triple(0.84f, 0.64f, 0.090f),
        Triple(0.62f, 0.90f, 0.050f)
    )

    private fun radians(deg: Float): Double = deg * PI / DEG_PER_HALF_TURN

    /** Dua sinar sejajar: A lebar di tengah layar, B tipis bergeser [SHAFT_B_GAP] x lebar tegak lurus arah sinar. */
    fun shafts(w: Float, h: Float): List<GlassShaft> {
        val rad = radians(SHAFT_ANGLE_DEG)
        val nx = (-sin(rad)).toFloat()
        val ny = cos(rad).toFloat()
        val ax = SHAFT_A_CX * w
        val ay = SHAFT_A_CY * h
        return listOf(
            GlassShaft(ax, ay, SHAFT_ANGLE_DEG, SHAFT_A_HALF * w, SHAFT_A_ALPHA),
            GlassShaft(ax + nx * SHAFT_B_GAP * w, ay + ny * SHAFT_B_GAP * w, SHAFT_ANGLE_DEG, SHAFT_B_HALF * w, SHAFT_B_ALPHA)
        )
    }

    fun beads(w: Float, h: Float): List<GlassBead> = BEADS.map { GlassBead(it.first * w, it.second * h, it.third * w) }

    /** Alfa sinar [shaft] di ([x],[y]): profil tenda terhadap jarak tegak lurus ke garis tengah (sama dengan gradien pelukis). */
    fun shaftAlphaAt(shaft: GlassShaft, x: Float, y: Float): Float {
        val rad = radians(shaft.angleDeg)
        val distance = (x - shaft.cx) * (-sin(rad)).toFloat() + (y - shaft.cy) * cos(rad).toFloat()
        return shaft.alpha * max(0f, 1f - abs(distance) / shaft.halfWidth)
    }

    /** Alfa isian manik [bead] di ([x],[y]) (0 di luar cakram): sama dengan gradien radial pelukis. */
    fun beadFillAlphaAt(bead: GlassBead, x: Float, y: Float): Float {
        val d = hypot(x - bead.cx, y - bead.cy) / bead.radius
        if (d > 1f) return 0f
        if (d <= BEAD_BODY_STOP) return BEAD_BODY_ALPHA * (d / BEAD_BODY_STOP)
        return BEAD_BODY_ALPHA + (BEAD_RIM_FILL_ALPHA - BEAD_BODY_ALPHA) * ((d - BEAD_BODY_STOP) / (1f - BEAD_BODY_STOP))
    }

    /** Alfa gabungan (sinar + isian manik, komposit "over") di ([x],[y]); 0 bila tak ada dekor di titik itu. */
    fun lightAlphaAt(shafts: List<GlassShaft>, beads: List<GlassBead>, x: Float, y: Float): Float {
        var keep = 1f
        for (shaft in shafts) keep *= 1f - shaftAlphaAt(shaft, x, y)
        for (bead in beads) keep *= 1f - beadFillAlphaAt(bead, x, y)
        return 1f - keep
    }
}

/** Manik kaca pada satu kartu (px, koordinat kartu; boleh melewati tepi, dipotong bentuk kartu saat digambar). */
internal class GlassCardBead(val cx: Float, val cy: Float, val radius: Float)

/**
 * Dekorasi KARTU khas Glass Burgundy (Batch 1.0.88, murni): kilau diagonal 45 derajat (dua pita putih tipis), tepi miring 3D
 * ala neumorphism (garis terang kiri-atas, garis gelap kanan-bawah), kilau lengkung di sudut kiri-atas, dan satu manik kaca per
 * kartu (peluang [BEAD_CHANCE], bentuk/pojok/ukuran dari benih posisi komposisi kartu). Kilau dan isian manik ikut anggaran
 * permukaan kartu terburuk ([GlassReadability.worstCardSurface]); garis tipis tidak dihitung.
 */
internal object GlassCardDecor {
    const val MIN_CARD_WIDTH_DP = 200f
    const val MIN_CARD_HEIGHT_DP = 64f
    const val BEAD_CHANCE = 0.60f
    const val RADIUS_MIN_DP = 16f
    const val RADIUS_SPAN_DP = 12f
    const val INSET_MIN = 0.15f
    const val INSET_SPAN = 0.35f

    /** Tepi miring: jarak garis ke tepi (dp), alfa puncak garis terang (putih) dan gelap (hitam). */
    const val BEVEL_INSET_DP = 1.5f
    const val BEVEL_LIGHT_ALPHA = 0.30f
    const val BEVEL_SHADE_ALPHA = 0.30f

    /** Kilau sudut kiri-atas: alfa putih, sudut mulai/sapuan (derajat, 180 = kiri, 270 = atas) dan sudut kartu minimal agar tampil. */
    const val GLINT_ALPHA = 0.45f
    const val GLINT_START_DEG = 195f
    const val GLINT_SWEEP_DEG = 60f
    const val GLINT_MIN_CORNER_DP = 8f

    /**
     * Pita kilau: (posisi sepanjang diagonal 45 derajat dari kiri-atas, pengali alfa puncak). Pita lebar di 0,26, pita sempit
     * di 0,47; posisi menaik tegas.
     */
    val STREAK_STOPS: List<Pair<Float, Float>> = listOf(
        0.00f to 0f, 0.14f to 0f, 0.26f to 1f, 0.38f to 0f, 0.44f to 0f, 0.47f to 0.8f, 0.50f to 0f, 1.00f to 0f
    )

    // Pojok manik: batas kumulatif kiri-atas, kanan-atas, kanan-bawah; sisanya kiri-bawah.
    private const val TOP_START_CUT = 0.15f
    private const val TOP_END_CUT = 0.45f
    private const val BOTTOM_END_CUT = 0.75f
    private const val MIX_A = -1640531527
    private const val MIX_B = 0x2C1B3C6D
    private const val MIX_C = 0x297A2D39
    private const val SHIFT_A = 15
    private const val SHIFT_B = 12

    /** Campur bit benih kartu supaya benih berdekatan tidak menghasilkan pola mirip. */
    fun mix(seed: Int): Int {
        var h = seed * MIX_A
        h = h xor (h ushr SHIFT_A)
        h *= MIX_B
        h = h xor (h ushr SHIFT_B)
        h *= MIX_C
        return h xor (h ushr SHIFT_A)
    }

    /**
     * Manik untuk kartu [cardW] x [cardH] (px) pada [density], deterministik dari [seed]; null bila kartu sempit/pendek atau
     * undian tidak jatuh. Pusat manik di dalam kartu, [INSET_MIN]..[INSET_MIN]+[INSET_SPAN] x jari-jari dari kedua tepi sudutnya.
     */
    fun pickBead(seed: Int, cardW: Float, cardH: Float, density: Float): GlassCardBead? {
        if (cardW < MIN_CARD_WIDTH_DP * density || cardH < MIN_CARD_HEIGHT_DP * density) return null
        val rnd = Random(mix(seed))
        if (rnd.nextFloat() >= BEAD_CHANCE) return null
        val radius = (RADIUS_MIN_DP + RADIUS_SPAN_DP * rnd.nextFloat()) * density
        val roll = rnd.nextFloat()
        val atEnd = roll >= TOP_START_CUT && roll < BOTTOM_END_CUT
        val atBottom = roll >= TOP_END_CUT
        val inset = radius * (INSET_MIN + INSET_SPAN * rnd.nextFloat())
        val cx = if (atEnd) cardW - inset else inset
        val cy = if (atBottom) cardH - inset else inset
        return GlassCardBead(cx, cy, radius)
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

    /** Batch 1.0.88: alfa puncak pita kilau diagonal kartu dan isian manik kartu (putih); keduanya ikut [worstCardSurface]. */
    const val CARD_STREAK_ALPHA = 0.05f
    const val CARD_BEAD_FILL_ALPHA = 0.035f

    private const val WHITE_RGB = 0xFFFFFF
    private const val BASE_DIR_X = 0.45f
    private const val BASE_DIR_Y = 0.55f
    private const val BASE_MID_STOP = 0.5f
    private const val GLOW_MID_STOP = 0.5f
    private const val GLOW_MID_ALPHA = 0.25f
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

    /**
     * Permukaan kartu terburuk: [worstBareSurface] ditutup tint kartu + kilau + pita kilau diagonal ([CARD_STREAK_ALPHA]) +
     * isian manik kartu ([CARD_BEAD_FILL_ALPHA]), semuanya putih pada alfa puncak (Batch 1.0.88).
     */
    fun worstCardSurface(): Int {
        val base = blend(CARD_SHEEN_ARGB, blend(CARD_TINT_ARGB, worstBareSurface()))
        val streak = blend(withAlphaBits(WHITE_RGB, CARD_STREAK_ALPHA), base)
        return blend(withAlphaBits(WHITE_RGB, CARD_BEAD_FILL_ALPHA), streak)
    }

    /**
     * Warna latar opak di ([x],[y]) kanvas [w] x [h]: gradien dasar + keempat cahaya, TANPA relief ukiran dan TANPA dekor
     * [GlassPanes]. Cermin [GlassBackdropRenderer] (gradien t = 0,45 x/w + 0,55 y/h; cahaya radial tiga henti 0/0,5/1).
     */
    fun surfaceAt(x: Float, y: Float, w: Float, h: Float): Int {
        val t = (BASE_DIR_X * x / w + BASE_DIR_Y * y / h).coerceIn(0f, 1f)
        val low = t <= BASE_MID_STOP
        val u = if (low) t / BASE_MID_STOP else (t - BASE_MID_STOP) / (1f - BASE_MID_STOP)
        val from = if (low) BASE_STOPS[0] else BASE_STOPS[1]
        val to = if (low) BASE_STOPS[1] else BASE_STOPS[2]
        var r = lerp((from shr RED_SHIFT) and BYTE, (to shr RED_SHIFT) and BYTE, u)
        var g = lerp((from shr GREEN_SHIFT) and BYTE, (to shr GREEN_SHIFT) and BYTE, u)
        var b = lerp(from and BYTE, to and BYTE, u)
        for (glow in GLOWS) {
            val d = hypot(x - glow.cx * w, y - glow.cy * h) / (glow.radius * w)
            if (d >= 1f) continue
            val a = if (d <= GLOW_MID_STOP) {
                glow.alpha + (glow.alpha * GLOW_MID_ALPHA - glow.alpha) * (d / GLOW_MID_STOP)
            } else {
                glow.alpha * GLOW_MID_ALPHA * (1f - (d - GLOW_MID_STOP) / (1f - GLOW_MID_STOP))
            }
            r = ((glow.rgb shr RED_SHIFT) and BYTE) * a + r * (1f - a)
            g = ((glow.rgb shr GREEN_SHIFT) and BYTE) * a + g * (1f - a)
            b = (glow.rgb and BYTE) * a + b * (1f - a)
        }
        return (r.roundToInt().coerceIn(0, BYTE) shl RED_SHIFT) or
            (g.roundToInt().coerceIn(0, BYTE) shl GREEN_SHIFT) or
            b.roundToInt().coerceIn(0, BYTE)
    }

    private fun lerp(a: Int, b: Int, t: Float): Float = a + (b - a) * t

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
        paintPanes(canvas, w, h)
        val depth = GlassGeometry.reliefDepth(w)
        for (group in GlassGeometry.build(w, h)) {
            val box = group.bounds(depth * MARGIN_FACTOR, width, height) ?: continue
            engrave(canvas, group, box, depth)
        }
        return bitmap
    }

    /** Batch 1.0.88: sinar kaca diagonal + manik kaca bening, dilukis SATU KALI di atas gradien dan di bawah relief ukiran. */
    private fun paintPanes(canvas: Canvas, w: Float, h: Float) {
        val dp = w / GlassPanes.REFERENCE_WIDTH_DP
        val reach = hypot(w, h)
        for (shaft in GlassPanes.shafts(w, h)) paintShaft(canvas, shaft, reach)
        for (bead in GlassPanes.beads(w, h)) paintBead(canvas, bead, dp)
    }

    /** Pita cahaya: persegi panjang diputar [GlassShaft.angleDeg] di sekitar pusatnya, gradien tegak lurus arah pita (0 -> puncak -> 0). */
    private fun paintShaft(canvas: Canvas, shaft: GlassShaft, reach: Float) {
        val rgb = GlassPanes.DECOR_RGB
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, -shaft.halfWidth, 0f, shaft.halfWidth,
            intArrayOf(withAlpha(rgb, 0f), withAlpha(rgb, shaft.alpha), withAlpha(rgb, 0f)),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        canvas.withTranslation(shaft.cx, shaft.cy) {
            rotate(shaft.angleDeg)
            drawRect(-reach, -shaft.halfWidth, reach, shaft.halfWidth, paint)
        }
    }

    /**
     * Manik kaca bening: isian radial tipis (pusat bening, tepi sedikit terang; profil sama dengan [GlassPanes.beadFillAlphaAt]),
     * cincin tepi bergradien (terang kiri-atas -> dingin kanan-bawah), kilau lengkung kiri-atas, pantulan dingin kanan-bawah, dan
     * satu bintik kilau. Semua garis setipis [GlassPanes.THIN_STROKE_DP].
     */
    private fun paintBead(canvas: Canvas, bead: GlassBead, dp: Float) {
        val rgb = GlassPanes.DECOR_RGB
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fill.shader = RadialGradient(
            bead.cx, bead.cy, bead.radius,
            intArrayOf(
                withAlpha(rgb, 0f),
                withAlpha(rgb, GlassPanes.BEAD_BODY_ALPHA),
                withAlpha(rgb, GlassPanes.BEAD_RIM_FILL_ALPHA)
            ),
            floatArrayOf(0f, GlassPanes.BEAD_BODY_STOP, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawCircle(bead.cx, bead.cy, bead.radius, fill)

        val thin = max(1f, GlassPanes.THIN_STROKE_DP * dp)
        val rim = Paint(Paint.ANTI_ALIAS_FLAG)
        rim.style = Paint.Style.STROKE
        rim.strokeWidth = thin
        rim.shader = LinearGradient(
            bead.cx - bead.radius, bead.cy - bead.radius, bead.cx + bead.radius, bead.cy + bead.radius,
            withAlpha(WHITE, GlassPanes.BEAD_RIM_LIGHT_ALPHA), withAlpha(rgb, GlassPanes.BEAD_RIM_COOL_ALPHA),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(bead.cx, bead.cy, bead.radius - thin / 2f, rim)

        val inner = bead.radius * GlassPanes.BEAD_ARC_RATIO
        val box = RectF(bead.cx - inner, bead.cy - inner, bead.cx + inner, bead.cy + inner)
        val arc = Paint(Paint.ANTI_ALIAS_FLAG)
        arc.style = Paint.Style.STROKE
        arc.strokeCap = Paint.Cap.ROUND
        arc.strokeWidth = thin
        arc.color = withAlpha(WHITE, GlassPanes.BEAD_HIGHLIGHT_ALPHA)
        canvas.drawArc(box, GlassPanes.BEAD_HIGHLIGHT_START_DEG, GlassPanes.BEAD_HIGHLIGHT_SWEEP_DEG, false, arc)
        arc.color = withAlpha(rgb, GlassPanes.BEAD_CAUSTIC_ALPHA)
        canvas.drawArc(box, GlassPanes.BEAD_CAUSTIC_START_DEG, GlassPanes.BEAD_CAUSTIC_SWEEP_DEG, false, arc)

        val spot = Paint(Paint.ANTI_ALIAS_FLAG)
        spot.color = withAlpha(WHITE, GlassPanes.BEAD_SPOT_ALPHA)
        val spotRadius = min(bead.radius * GlassPanes.BEAD_SPOT_RADIUS_RATIO, GlassPanes.BEAD_SPOT_MAX_DP * dp)
        val spotOffset = bead.radius * GlassPanes.BEAD_SPOT_OFFSET
        canvas.drawCircle(bead.cx - spotOffset, bead.cy - spotOffset, max(1f, spotRadius), spot)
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

    private const val WHITE = 0xFFFFFF

    private fun withAlpha(rgb: Int, alpha: Float): Int =
        (rgb and 0x00FFFFFF) or ((alpha * 255f).roundToInt().coerceIn(0, 255) shl 24)
}

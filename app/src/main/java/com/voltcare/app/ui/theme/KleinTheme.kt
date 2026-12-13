package com.voltcare.app.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Batch 1.0.76 (tema Neo-Brutalist Klein, FASE 1/2 = instrumentasi): ultramarine Klein (`#002FA7`) sebagai MEDAN warna utama
 * (bukan latar navy-gelap: umpan balik Cosmic Orange), dipadukan spektrum senada (ultramarine-violet, kobalt, azure, periwinkle,
 * es, kapur + dua aksen: glacier dingin dan violet). Kartu = lempeng tinta gelap berbingkai kapur. Berkas ini MURNI (tanpa
 * `android.graphics`, tanpa wiring ke UI): palet, skema warna M3, tipografi, anggaran keterbacaan, tuas spesifikasi, bentuk
 * anti-mainstream (sudut potong + gigitan), dan metadata untuk `VcThemeId` fase 2. Pelukis sumur + ornamen ada di `KleinWell.kt`.
 * Sampai fase 2 berkas ini TIDAK dipakai kode UI mana pun, jadi perilaku app tidak berubah.
 *
 * Prinsip "tidak norak" (dipagari tes): satu keluarga warna (kanal biru dominan di seluruh spektrum), garis kawat seragam 1 dp,
 * bayangan KERAS bergeser (tanpa blur/shader/bitmap: vektor datar, hemat GPU), tanpa gradien, ornamen jarang ([KleinSpec.MAX_MARKS_PER_CARD]).
 */
internal object KleinTone {
    // Spektrum ultramarine (gelap -> terang); urutan terang dipagari tes.
    const val VOID = 0x02031E
    const val ABYSS = 0x050A3C
    const val DEEP = 0x0A1262
    const val ULTRAMARINE = 0x120A8F
    const val KLEIN = 0x002FA7
    const val COBALT = 0x2F5BFF
    const val AZURE = 0x5A86FF
    const val PERIWINKLE = 0x9FB4FF
    const val FROST = 0xD6DEFF
    const val CHALK = 0xF3F5FF

    // Aksen senada: dingin (cyan-es) dan hangat-ungu.
    const val GLACIER = 0x62CFFF
    const val VIOLET = 0xB0A4FF

    /** Medan latar (di bawah sumur). Kontras teks kapur 9,8:1. */
    const val BASE = KLEIN
    const val TEXT_PRIMARY = CHALK
    const val TEXT_MUTED = 0xC2CCF5

    // Lempeng kartu: tinta gelap, makin tinggi = makin terang. `SURFACE_HIGHEST` = kasus terburuk teks di atas kartu.
    const val SURFACE = 0x060C4A
    const val SURFACE_CONTAINER = 0x0A1260
    const val SURFACE_HIGH = 0x101A7A
    const val SURFACE_HIGHEST = 0x17238F

    const val OUTLINE = 0x8396F0
    const val OUTLINE_VARIANT = 0x3D4FB8

    const val SECONDARY_CONTAINER = 0x0A3C8F
    const val ON_SECONDARY_CONTAINER = 0xD2F1FF
    const val TERTIARY_CONTAINER = 0x2E1F9E
    const val ON_TERTIARY_CONTAINER = 0xE6E1FF

    /** Sama dengan `VcRedDark`: merah = kritis di SEMUA tema (makna status tidak berubah). */
    const val ERROR = 0xFF453A
    const val ERROR_CONTAINER = 0x5C1219
    const val ON_ERROR_CONTAINER = 0xFFDAD6

    /**
     * RGB opak -> [Color]. SENGAJA di objek ini (isinya hanya `const`, tanpa dependensi statis), BUKAN fungsi tingkat-atas:
     * fungsi tingkat-atas hidup di `KleinThemeKt`, yang inisialisasi statisnya (`KleinColorScheme`) membaca [KleinPalette],
     * sedangkan [KleinPalette] memanggilnya saat inisialisasi = siklus (SpotBugs `IC_INIT_CIRCULARITY`, CI run 76). Bila
     * [KleinPalette] tersentuh PERTAMA, skema terisi nilai nol (transparan) tanpa galat karena `Color` = `Long` bawaan.
     */
    fun color(rgb: Int): Color = Color(rgb or 0xFF000000.toInt())
}

/** Palet bernama. Hanya bergantung ke [KleinTone] (tanpa fungsi tingkat-atas `KleinThemeKt`: lihat [KleinTone.color]). */
internal object KleinPalette {
    val Void = KleinTone.color(KleinTone.VOID)
    val Abyss = KleinTone.color(KleinTone.ABYSS)
    val Deep = KleinTone.color(KleinTone.DEEP)
    val Ultramarine = KleinTone.color(KleinTone.ULTRAMARINE)
    val Klein = KleinTone.color(KleinTone.KLEIN)
    val Cobalt = KleinTone.color(KleinTone.COBALT)
    val Azure = KleinTone.color(KleinTone.AZURE)
    val Periwinkle = KleinTone.color(KleinTone.PERIWINKLE)
    val Frost = KleinTone.color(KleinTone.FROST)
    val Chalk = KleinTone.color(KleinTone.CHALK)
    val Glacier = KleinTone.color(KleinTone.GLACIER)
    val Violet = KleinTone.color(KleinTone.VIOLET)
    val TextPrimary = KleinTone.color(KleinTone.TEXT_PRIMARY)
    val TextMuted = KleinTone.color(KleinTone.TEXT_MUTED)
}

/**
 * Skema warna gelap tema Klein (teks terang di atas medan biru dan lempeng tinta). `background` TRANSPARAN: fase 2 wajib memasang
 * latar Klein (basis [KleinTone.BASE] + sumur) sebelum skema ini dipakai. `surfaceTint` transparan = tanpa selubung elevasi tonal
 * (brutalis datar; kedalaman hanya dari bayangan keras + sumur).
 */
internal val KleinColorScheme = darkColorScheme(
    primary = KleinPalette.Periwinkle,
    onPrimary = KleinPalette.Void,
    primaryContainer = KleinPalette.Klein,
    onPrimaryContainer = KleinPalette.Chalk,
    inversePrimary = KleinPalette.Klein,
    secondary = KleinPalette.Glacier,
    onSecondary = KleinPalette.Void,
    secondaryContainer = KleinTone.color(KleinTone.SECONDARY_CONTAINER),
    onSecondaryContainer = KleinTone.color(KleinTone.ON_SECONDARY_CONTAINER),
    tertiary = KleinPalette.Violet,
    onTertiary = KleinPalette.Void,
    tertiaryContainer = KleinTone.color(KleinTone.TERTIARY_CONTAINER),
    onTertiaryContainer = KleinTone.color(KleinTone.ON_TERTIARY_CONTAINER),
    background = Color.Transparent,
    onBackground = KleinPalette.TextPrimary,
    surface = KleinTone.color(KleinTone.SURFACE),
    onSurface = KleinPalette.TextPrimary,
    surfaceVariant = KleinTone.color(KleinTone.SURFACE_HIGH),
    onSurfaceVariant = KleinPalette.TextMuted,
    surfaceTint = Color.Transparent,
    inverseSurface = KleinPalette.Chalk,
    inverseOnSurface = KleinPalette.Void,
    error = VcRedDark,
    onError = VcOnAccent,
    errorContainer = KleinTone.color(KleinTone.ERROR_CONTAINER),
    onErrorContainer = KleinTone.color(KleinTone.ON_ERROR_CONTAINER),
    outline = KleinTone.color(KleinTone.OUTLINE),
    outlineVariant = KleinTone.color(KleinTone.OUTLINE_VARIANT),
    scrim = Color.Black,
    surfaceContainerLowest = KleinPalette.Void,
    surfaceContainerLow = KleinPalette.Abyss,
    surfaceContainer = KleinTone.color(KleinTone.SURFACE_CONTAINER),
    surfaceContainerHigh = KleinTone.color(KleinTone.SURFACE_HIGH),
    surfaceContainerHighest = KleinTone.color(KleinTone.SURFACE_HIGHEST)
)

/**
 * Tipografi brutalis: judul tebal rapat (Black/ExtraBold, spasi huruf negatif), label monospasi tegas. Hanya font sistem
 * (tanpa berkas font/dependensi). Gaya yang tak disebut mengikuti default M3, sama pola `VcTypography`.
 */
internal val KleinTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Black, fontSize = 28.sp, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        letterSpacing = 0.6.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.5.sp
    )
)

/** Tuas ukuran/anggaran tema Klein (dp kecuali dinyatakan lain). Semua dipakai bersama geometri murni dan tes. */
internal object KleinSpec {
    /** Garis kawat seragam; tepi lempeng; bayangan keras bergeser (tanpa blur). */
    const val HAIRLINE_DP = 1f
    const val BORDER_DP = 2f
    const val SHADOW_OFFSET_DP = 4f

    // Potongan sudut chamfer 45 derajat untuk `KleinM3Shapes` (otomatis ke semua komponen M3).
    const val CUT_XS_DP = 4f
    const val CUT_S_DP = 6f
    const val CUT_M_DP = 12f
    const val CUT_L_DP = 18f
    const val CUT_XL_DP = 20f

    // Bentuk khusus [KleinShape]: kartu = gigitan kiri-atas + potongan kanan-bawah; slab = potongan kanan-bawah besar;
    // plat = potongan diagonal kecil (tombol/chip).
    const val CARD_BITE_WIDTH_DP = 28f
    const val CARD_BITE_DEPTH_DP = 10f
    const val CARD_CUT_DP = 16f
    const val SLAB_CUT_DP = 28f
    const val PLATE_CUT_DP = 6f

    // Sumur: jumlah cincin latar (= ukuran rampa nada), cincin sumur kartu, pembagi sinar per sisi, laju perspektif.
    const val WELL_STEPS = 7
    const val CARD_WELL_STEPS = 4
    const val WELL_DIVISIONS = 4
    const val WELL_FALLOFF = 0.55f

    /** Kartu lebih kecil dari ini tidak diberi sumur (ubin sempit: relief menabrak teks). */
    const val WELL_MIN_WIDTH_DP = 200f
    const val WELL_MIN_HEIGHT_DP = 96f

    /** Batas ornamen per kartu (sumur + percikan + sinar dihitung sama): kejarangan = kemewahan. */
    const val MAX_MARKS_PER_CARD = 2

    fun showsWell(cardW: Float, cardH: Float, density: Float): Boolean =
        cardW >= WELL_MIN_WIDTH_DP * density && cardH >= WELL_MIN_HEIGHT_DP * density
}

/** Metadata untuk entri `VcThemeId` di fase 2 (kunci harus unik; tiga kotak warna pratinjau pemilih tema). */
internal object KleinMeta {
    const val KEY = "klein"
    const val LABEL = "Neo-Brutalist Klein"
    const val TAGLINE = "Ultramarine pekat, garis kawat, relief sumur 3D bersudut tajam"
    val SWATCH_ARGB: List<Long> = listOf(0xFF002FA7, 0xFF9FB4FF, 0xFF62CFFF)
}

/**
 * Anggaran keterbacaan Klein (murni JVM, diuji di `KleinThemeTest`; matematika kontras = [GlassReadability]). Kasus terburuk:
 *  - [worstBareSurface]: latar TANPA kartu = medan [KleinTone.BASE] atau dinding sumur paling terang (cincin luar, sisi
 *    terang) mana pun yang kontras teks redupnya terendah. Garis kawat <= 1 dp tidak dihitung (lebih tipis dari goresan huruf).
 *  - [worstCardSurface]: lempeng kartu tertinggi, atau kartu sorotan = lempeng tertinggi + wash aksen [ACCENT_WASH].
 * Batas WCAG AA teks biasa = 4,5:1; komponen UI non-teks (garis tepi) = 3:1.
 */
internal object KleinReadability {
    const val AA_MIN_CONTRAST = 4.5
    const val UI_MIN_CONTRAST = 3.0
    const val ACCENT_WASH = 0.14f

    private const val BYTE = 0xFF
    private const val ALPHA_SHIFT = 24
    private const val RGB_MASK = 0x00FFFFFF

    /** Warna aksen yang boleh menjadi wash kartu sorotan. */
    val ACCENTS = listOf(KleinTone.GLACIER, KleinTone.VIOLET, KleinTone.PERIWINKLE, KleinTone.ERROR)

    val CARD_TIERS = listOf(
        KleinTone.SURFACE, KleinTone.SURFACE_CONTAINER, KleinTone.SURFACE_HIGH, KleinTone.SURFACE_HIGHEST
    )

    private fun argb(rgb: Int, alpha: Float): Int =
        (rgb and RGB_MASK) or ((alpha * BYTE).roundToInt().coerceIn(0, BYTE) shl ALPHA_SHIFT)

    private fun worstOf(candidates: List<Int>): Int =
        candidates.minBy { GlassReadability.contrast(KleinTone.TEXT_MUTED, it) }

    /** Lempeng tertinggi + wash [accentRgb]. */
    fun accentWash(accentRgb: Int): Int =
        GlassReadability.blend(argb(accentRgb, ACCENT_WASH), KleinTone.SURFACE_HIGHEST)

    fun worstBareSurface(): Int {
        val surfaces = ArrayList<Int>()
        surfaces += KleinTone.BASE
        for (ring in 0 until KleinSpec.WELL_STEPS) {
            for (side in KleinSide.entries) surfaces += KleinWellStyle.wallRgb(ring, KleinSpec.WELL_STEPS, side)
        }
        return worstOf(surfaces)
    }

    fun worstCardSurface(): Int {
        val surfaces = ArrayList<Int>(CARD_TIERS)
        for (accent in ACCENTS) surfaces += accentWash(accent)
        return worstOf(surfaces)
    }
}

/** Titik 2D murni (tanpa tipe Compose) supaya geometri bisa diuji di JVM. */
internal class KleinPt(val x: Float, val y: Float)

/** Poligon -> [Path] tertutup. Dipakai bentuk lempeng dan pelukis sumur. */
internal fun kleinPolygonPath(points: List<KleinPt>): Path {
    val path = Path()
    points.forEachIndexed { index, p -> if (index == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
    path.close()
    return path
}

/** Jenis bentuk anti-mainstream (lihat [KleinSpec] untuk ukuran). */
internal enum class KleinShapeKind { CARD, SLAB, PLATE }

/**
 * Pembangun poligon bentuk (murni; urutan titik searah jarum jam dari kiri-atas). [unit] = piksel per dp. Potongan dijepit
 * maks 40% sisi terpendek supaya bentuk tak pernah berbalik/menyilang pada kotak kecil. [rtl] = cermin horizontal.
 */
internal object KleinOutlineGeometry {
    private const val MAX_CUT_FRACTION = 0.4f

    fun polygon(kind: KleinShapeKind, w: Float, h: Float, unit: Float, rtl: Boolean): List<KleinPt> {
        if (w <= 0f || h <= 0f) return emptyList()
        val limit = min(w, h) * MAX_CUT_FRACTION
        val points = when (kind) {
            KleinShapeKind.CARD -> card(w, h, unit, limit)
            KleinShapeKind.SLAB -> slab(w, h, min(KleinSpec.SLAB_CUT_DP * unit, limit))
            KleinShapeKind.PLATE -> plate(w, h, min(KleinSpec.PLATE_CUT_DP * unit, limit))
        }
        return if (rtl) points.map { KleinPt(w - it.x, it.y) } else points
    }

    /** Gigitan persegi di kiri-atas (lebar x dalam) + potongan 45 derajat di kanan-bawah: 7 titik. */
    private fun card(w: Float, h: Float, unit: Float, limit: Float): List<KleinPt> {
        val biteW = min(KleinSpec.CARD_BITE_WIDTH_DP * unit, w * MAX_CUT_FRACTION)
        val biteD = min(KleinSpec.CARD_BITE_DEPTH_DP * unit, limit)
        val cut = min(KleinSpec.CARD_CUT_DP * unit, limit)
        return listOf(
            KleinPt(0f, biteD), KleinPt(biteW, biteD), KleinPt(biteW, 0f), KleinPt(w, 0f),
            KleinPt(w, h - cut), KleinPt(w - cut, h), KleinPt(0f, h)
        )
    }

    /** Persegi dengan satu potongan 45 derajat di kanan-bawah: 5 titik. */
    private fun slab(w: Float, h: Float, cut: Float): List<KleinPt> = listOf(
        KleinPt(0f, 0f), KleinPt(w, 0f), KleinPt(w, h - cut), KleinPt(w - cut, h), KleinPt(0f, h)
    )

    /** Potongan diagonal-lawan kecil (kanan-atas + kiri-bawah): 6 titik. */
    private fun plate(w: Float, h: Float, cut: Float): List<KleinPt> = listOf(
        KleinPt(0f, 0f), KleinPt(w - cut, 0f), KleinPt(w, cut), KleinPt(w, h), KleinPt(cut, h), KleinPt(0f, h - cut)
    )
}

/** Bentuk Compose dari [KleinOutlineGeometry] (untuk lempeng yang tak bisa diungkap `CornerBasedShape`, mis. gigitan persegi). */
internal data class KleinShape(val kind: KleinShapeKind) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val points = KleinOutlineGeometry.polygon(
            kind, size.width, size.height, density.density, layoutDirection == LayoutDirection.Rtl
        )
        return Outline.Generic(kleinPolygonPath(points))
    }
}

internal object KleinShapes {
    val Card = KleinShape(KleinShapeKind.CARD)
    val Slab = KleinShape(KleinShapeKind.SLAB)
    val Plate = KleinShape(KleinShapeKind.PLATE)
}

/**
 * Bentuk M3 tema Klein: sudut potong asimetris (bukan bulat) yang otomatis berlaku untuk Card/dialog/menu/field. M3 1.3.1
 * mewajibkan `CornerBasedShape`, jadi gigitan persegi ([KleinShapes.Card]) dipasang eksplisit oleh `VcCard` di fase 2.
 * Tombol M3 default berbentuk pil (bukan dari `Shapes`): fase 2 memberinya [KleinShapes.Plate] secara eksplisit.
 */
internal val KleinM3Shapes = Shapes(
    extraSmall = CutCornerShape(topEnd = KleinSpec.CUT_XS_DP.dp, bottomStart = KleinSpec.CUT_XS_DP.dp),
    small = CutCornerShape(topEnd = KleinSpec.CUT_S_DP.dp, bottomStart = KleinSpec.CUT_S_DP.dp),
    medium = CutCornerShape(bottomEnd = KleinSpec.CUT_M_DP.dp),
    large = CutCornerShape(bottomEnd = KleinSpec.CUT_L_DP.dp),
    extraLarge = CutCornerShape(topStart = KleinSpec.CUT_XL_DP.dp, bottomEnd = KleinSpec.CUT_XL_DP.dp)
)

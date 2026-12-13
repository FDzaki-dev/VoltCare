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
 * Tema Neo-Brutalist Klein, DARK MODE EDITION V4 (panduan `Paket_Lengkap_Neo_Brutalist_Klein-v4.txt`; Batch 1.0.78 menyelaraskan
 * palet Fase 1 ke panduan ini): latar Abyssal Void `#070B14` (50%), lempeng Dark Slate Steel `#111827`, Electric Klein `#0038FF`
 * (30%: blok padat, monolit, ekstrusi, kaset Klein, sumur aktif navbar), Glacial Ice White `#F1F5F9` (teks/garis tepi), Cryo Cyan
 * `#38BDF8` (aksen tajam). Relief GANDA: timbul +Z (lempeng + ekstrusi padat bertingkat tanpa blur) dan cekung -Z (kaset, sumur,
 * lubang bekisting, alur, ukiran), cahaya pahat tunggal dari KIRI-ATAS. Berkas ini MURNI (tanpa `android.graphics`): palet, skema
 * M3, tipografi, tuas spesifikasi, bentuk sudut potong 45 derajat, metadata, anggaran keterbacaan. Pelukis ada di `KleinRelief.kt`
 * dan `KleinWell.kt`; wiring Compose di `KleinWiring.kt`.
 *
 * Pantangan panduan (dipagari tes): tanpa putih murni di bevel, tanpa blur/gradien/shader/bayangan lunak, sudut 0 px atau potong miring.
 */
internal object KleinTone {
    // Rongga & latar (gelap -> terang), semuanya dari panduan v4.
    const val VOID = 0x03050A // Deep Cavity Shadow: dasar cekungan terdalam
    const val BEVEL_DARK = 0x020409 // bibir bawah-kanan relief timbul
    const val ABYSSAL = 0x070B14 // Abyssal Void: latar utama
    const val RECESS = 0x080C17 // dasar panel cekung
    const val STACK = 0x0A0F1C // dasar tumpukan ekstrusi
    const val SLATE = 0x111827 // Dark Slate Steel: lempeng timbul
    const val SLATE_HIGH = 0x172033
    const val RIM = 0x1E293B // Rim Highlight: pantulan bibir bawah cekungan
    const val BEVEL_MID = 0x475569
    const val BEVEL_LIGHT = 0x64748B

    // Klein: dari ekstrusi terdalam ke elektrik.
    const val KLEIN_DEEP = 0x00135C
    const val KLEIN_CAVITY = 0x001A75
    const val KLEIN_MID = 0x001F8F
    const val KLEIN = 0x0038FF
    const val KLEIN_RIM = 0x3B82F6
    const val AZURE = 0x60A5FA

    // Aksen dan teks.
    const val CRYO = 0x38BDF8
    const val SKY = 0x93C5FD
    const val SILVER = 0xCBD5E1
    const val ICE = 0xF1F5F9

    /** Medan latar (di bawah sumur). */
    const val BASE = ABYSSAL
    const val TEXT_PRIMARY = ICE
    const val TEXT_MUTED = SILVER

    // Tingkat permukaan M3: makin tinggi = makin terang. `SURFACE_HIGHEST` = kasus terburuk teks di atas permukaan.
    const val SURFACE_LOWEST = VOID
    const val SURFACE_LOW = RECESS
    const val SURFACE = SLATE
    const val SURFACE_CONTAINER = SLATE
    const val SURFACE_HIGH = SLATE_HIGH
    const val SURFACE_HIGHEST = RIM

    const val OUTLINE = BEVEL_LIGHT
    const val OUTLINE_VARIANT = BEVEL_MID

    const val SECONDARY_CONTAINER = KLEIN_CAVITY
    const val ON_SECONDARY_CONTAINER = ICE
    const val TERTIARY_CONTAINER = KLEIN_MID
    const val ON_TERTIARY_CONTAINER = ICE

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
    val BevelDark = KleinTone.color(KleinTone.BEVEL_DARK)
    val Abyssal = KleinTone.color(KleinTone.ABYSSAL)
    val Recess = KleinTone.color(KleinTone.RECESS)
    val Stack = KleinTone.color(KleinTone.STACK)
    val Slate = KleinTone.color(KleinTone.SLATE)
    val SlateHigh = KleinTone.color(KleinTone.SLATE_HIGH)
    val Rim = KleinTone.color(KleinTone.RIM)
    val BevelMid = KleinTone.color(KleinTone.BEVEL_MID)
    val BevelLight = KleinTone.color(KleinTone.BEVEL_LIGHT)
    val KleinDeep = KleinTone.color(KleinTone.KLEIN_DEEP)
    val KleinCavity = KleinTone.color(KleinTone.KLEIN_CAVITY)
    val KleinMid = KleinTone.color(KleinTone.KLEIN_MID)
    val Klein = KleinTone.color(KleinTone.KLEIN)
    val KleinRim = KleinTone.color(KleinTone.KLEIN_RIM)
    val Azure = KleinTone.color(KleinTone.AZURE)
    val Cryo = KleinTone.color(KleinTone.CRYO)
    val Sky = KleinTone.color(KleinTone.SKY)
    val Silver = KleinTone.color(KleinTone.SILVER)
    val Ice = KleinTone.color(KleinTone.ICE)
}

/**
 * Skema warna gelap tema Klein (teks terang di atas latar abyssal dan lempeng slate). `background` TRANSPARAN: `KleinBackdrop`
 * (Batch 1.0.78) memasang latar. `surfaceTint` transparan = tanpa selubung elevasi tonal (brutalis datar; kedalaman hanya dari
 * ekstrusi keras + cekungan). `primary` = Azure (terbaca sebagai teks TextButton/dialog di slate); Klein elektrik dipakai sebagai
 * wadah (`primaryContainer` = FAB) dan oleh pelukis relief.
 */
internal val KleinColorScheme = darkColorScheme(
    primary = KleinPalette.Azure,
    onPrimary = KleinPalette.Void,
    primaryContainer = KleinPalette.Klein,
    onPrimaryContainer = KleinPalette.Ice,
    inversePrimary = KleinPalette.Klein,
    secondary = KleinPalette.Cryo,
    onSecondary = KleinPalette.Void,
    secondaryContainer = KleinTone.color(KleinTone.SECONDARY_CONTAINER),
    onSecondaryContainer = KleinTone.color(KleinTone.ON_SECONDARY_CONTAINER),
    tertiary = KleinPalette.Sky,
    onTertiary = KleinPalette.Void,
    tertiaryContainer = KleinTone.color(KleinTone.TERTIARY_CONTAINER),
    onTertiaryContainer = KleinTone.color(KleinTone.ON_TERTIARY_CONTAINER),
    background = Color.Transparent,
    onBackground = KleinPalette.Ice,
    surface = KleinPalette.Slate,
    onSurface = KleinPalette.Ice,
    surfaceVariant = KleinPalette.SlateHigh,
    onSurfaceVariant = KleinPalette.Silver,
    surfaceTint = Color.Transparent,
    inverseSurface = KleinPalette.Ice,
    inverseOnSurface = KleinPalette.Void,
    error = VcRedDark,
    onError = VcOnAccent,
    errorContainer = KleinTone.color(KleinTone.ERROR_CONTAINER),
    onErrorContainer = KleinTone.color(KleinTone.ON_ERROR_CONTAINER),
    outline = KleinPalette.BevelLight,
    outlineVariant = KleinPalette.BevelMid,
    scrim = Color.Black,
    surfaceContainerLowest = KleinPalette.Void,
    surfaceContainerLow = KleinPalette.Recess,
    surfaceContainer = KleinPalette.Slate,
    surfaceContainerHigh = KleinPalette.SlateHigh,
    surfaceContainerHighest = KleinPalette.Rim
)

/**
 * Tipografi brutalis (panduan bagian 6): judul tebal rapat (Black/ExtraBold, spasi huruf -0,03 em), label monospasi tegas.
 * Hanya font sistem (tanpa berkas font/dependensi). Gaya yang tak disebut mengikuti default M3, sama pola `VcTypography`.
 */
internal val KleinTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Black, fontSize = 28.sp, letterSpacing = (-0.84).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, letterSpacing = (-0.6).sp),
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

    // Ekstrusi lempeng timbul (tumpukan padat; panduan 4.B.1): biasa = 3 dp gelap + 1 dp Klein; sorotan = 3 gelap + 3 Klein + 1 es.
    const val PLAIN_EXTRUDE_DP = 4f
    const val HERO_EXTRUDE_DP = 7f
    const val NAV_EXTRUDE_DP = 3f

    // Bingkai: bevel kartu biasa (terang atas-kiri 2 dp, gelap bawah-kanan 3 dp), bingkai es kartu sorotan 2 dp.
    const val BEVEL_LIT_DP = 2f
    const val BEVEL_DARK_DP = 3f
    const val HERO_FRAME_DP = 2f

    // Lubang bekisting 6 dp di empat sudut (panduan 4.C.3); hanya pada lempeng cukup besar.
    const val TIE_HOLE_DP = 6f
    const val TIE_HOLE_INSET_DP = 10f
    const val TIE_MIN_WIDTH_DP = 160f
    const val TIE_MIN_HEIGHT_DP = 64f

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

    /** Batas ornamen per kartu (sumur + kaset + percikan + ... dihitung sama): kejarangan = kemewahan. */
    const val MAX_MARKS_PER_CARD = 2

    fun showsWell(cardW: Float, cardH: Float, density: Float): Boolean =
        cardW >= WELL_MIN_WIDTH_DP * density && cardH >= WELL_MIN_HEIGHT_DP * density
}

/** Metadata untuk entri `VcThemeId` (kunci harus unik; tiga kotak warna pratinjau pemilih tema). */
internal object KleinMeta {
    const val KEY = "klein"
    const val LABEL = "Neo-Brutalist Klein"
    const val TAGLINE = "Abyssal gelap, ultramarine Klein elektrik, relief timbul dan cekung 3D bersudut tajam"
    val SWATCH_ARGB: List<Long> = listOf(0xFF0038FF, 0xFFF1F5F9, 0xFF38BDF8)
}

/**
 * Anggaran keterbacaan Klein (murni JVM, diuji di `KleinThemeTest`; matematika kontras = [GlassReadability]). Kasus terburuk:
 *  - [worstBareSurface]: latar TANPA kartu = medan [KleinTone.BASE], dinding sumur paling terang, atau pecahan Klein.
 *  - [worstCardSurface]: lempeng kartu tertinggi, kartu sorotan (lempeng + wash aksen [ACCENT_WASH]), dasar kaset Klein, dan titik
 *    halftone ([HALFTONE_ALPHA]) di atas lempeng tertinggi.
 * Batas WCAG AA teks biasa = 4,5:1; komponen UI non-teks (garis tepi) = 3:1.
 */
internal object KleinReadability {
    const val AA_MIN_CONTRAST = 4.5
    const val UI_MIN_CONTRAST = 3.0
    const val ACCENT_WASH = 0.14f
    const val HALFTONE_ALPHA = 0.28f

    private const val BYTE = 0xFF
    private const val ALPHA_SHIFT = 24
    private const val RGB_MASK = 0x00FFFFFF

    /** Warna aksen yang boleh menjadi wash kartu sorotan (peran tema; status semantik app diuji terpisah). */
    val ACCENTS = listOf(KleinTone.CRYO, KleinTone.AZURE, KleinTone.SKY, KleinTone.ERROR)

    val CARD_TIERS = listOf(
        KleinTone.SLATE, KleinTone.SLATE_HIGH, KleinTone.RIM
    )

    private fun argb(rgb: Int, alpha: Float): Int =
        (rgb and RGB_MASK) or ((alpha * BYTE).roundToInt().coerceIn(0, BYTE) shl ALPHA_SHIFT)

    private fun worstOf(candidates: List<Int>): Int =
        candidates.minBy { GlassReadability.contrast(KleinTone.TEXT_MUTED, it) }

    /** Lempeng tertinggi + wash [accentRgb]. */
    fun accentWash(accentRgb: Int): Int =
        GlassReadability.blend(argb(accentRgb, ACCENT_WASH), KleinTone.SLATE_HIGH)

    /** Titik halftone Cryo Cyan di atas lempeng tertinggi. */
    fun halftoneDot(): Int = GlassReadability.blend(argb(KleinTone.CRYO, HALFTONE_ALPHA), KleinTone.SLATE_HIGH)

    fun worstBareSurface(): Int {
        val surfaces = ArrayList<Int>()
        surfaces += KleinTone.BASE
        surfaces += KleinTone.KLEIN
        for (ring in 0 until KleinSpec.WELL_STEPS) {
            for (side in KleinSide.entries) surfaces += KleinWellStyle.wallRgb(ring, KleinSpec.WELL_STEPS, side)
        }
        return worstOf(surfaces)
    }

    fun worstCardSurface(): Int {
        val surfaces = ArrayList<Int>(CARD_TIERS)
        for (accent in ACCENTS) surfaces += accentWash(accent)
        surfaces += KleinTone.KLEIN
        surfaces += halftoneDot()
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

package com.voltcare.app.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.ColorScheme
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
 * Tema Neo-Brutalist Klein, CALM DARK EDITION V5 (panduan `Paket_Lengkap_Neo_Brutalist_Klein-v5.txt`; Batch 1.0.79 menyetel ulang
 * palet v4 yang terlalu silau): Architectural Klein Blue `#1B3B96` (30%: blok padat, ekstrusi aksen, kaset, sumur navbar),
 * Soft Alabaster Mist `#CBD5E1` (teks utama/struktur) + Muted Steel `#94A3B8` (teks sekunder), Frost Glacier Blue `#67B7DC` (aksen 5%).
 * Sejak Batch 1.0.81 tangga luminansi netral (kanvas `#14171F`, lempeng timbul `#1D222D`, dasar cekung `#0C0E12`, rongga `#050608`) dan
 * garis relief (bevel `#3C4454`, kunci tepi `#2C3340`, dinding `#080A0E`) BUKAN milik Klein lagi: nilainya diambil dari mesin kedalaman bersama
 * ([ReliefTone] di `ReliefEngine.kt`, spesifikasi `Modular_3D_Relief_Engine_Spec`); Klein hanya memasok tiga slot aksen ([KleinPalette.Accent]).
 * Relief GANDA anti-kamufase: timbul +Z = bevel atas-kiri + dinding ekstrusi padat + garis kunci luar; cekung -Z = dasar lebih gelap dari
 * kanvas + bayangan dalam atas-kiri + rim light bawah-kanan. Cahaya pahat tunggal dari KIRI-ATAS. Berkas ini MURNI (tanpa `android.graphics`):
 * palet, skema M3, tipografi, tuas spesifikasi, bentuk sudut potong 45 derajat, metadata, anggaran keterbacaan. Pelukis ada di
 * `KleinRelief.kt` dan `KleinWell.kt`; wiring di `KleinWiring.kt`.
 *
 * Pantangan (dipagari tes): tanpa putih murni/silau, tanpa blur/gradien/shader/bayangan lunak, sudut 0 px atau potong miring.
 */
internal object KleinTone {
    // Rongga & latar (gelap -> terang): tangga luminansi + garis relief = token mesin bersama [ReliefTone] (Batch 1.0.81).
    const val VOID = ReliefTone.CAVITY_DEEP // Void Cavity Shadow: bayangan terdalam (atas-kiri cekungan, bibir bawah-kanan timbul)
    const val WALL_DARK = ReliefTone.EXTRUDE_WALL // Extrude Wall Dark: dinding ekstrusi pada blok beton
    const val RECESS = ReliefTone.RECESSED_BG // Recessed Obsidian Well: dasar cekungan
    const val BASE = ReliefTone.CANVAS_BG // Deep Basalt Slate: kanvas utama
    const val SLATE = ReliefTone.RAISED_BG // Elevated Graphite Concrete: lempeng timbul
    const val SLATE_HIGH = 0x242B3B // antara lempeng dan rim: dialog/menu (M3 surfaceContainerHigh; bukan token mesin)
    const val RIM = ReliefTone.RIM_SEPARATOR // Cavity Rim Light: bibir bawah-kanan cekungan, garis kunci luar ekstrusi
    const val BEVEL_LIGHT = ReliefTone.BEVEL_LIGHT // Bevel Top/Left: bibir cahaya dingin atas-kiri timbul

    // Klein kalem.
    const val KLEIN_BORDER = 0x0C1B4D
    const val KLEIN_INSET = 0x0E2059
    const val KLEIN_ETCH = 0x0F2361
    const val KLEIN_ETCH_DARK = 0x081338
    const val KLEIN_WALL = 0x102463 // Klein Extrude Wall
    const val KLEIN = 0x1B3B96 // Architectural Klein Blue
    const val KLEIN_HOVER = 0x254AB5
    const val KLEIN_RIM = 0x4C72D6 // Klein Rim Highlight

    // Aksen dan teks.
    const val FROST = 0x67B7DC // Frost Glacier Blue
    const val MUTED = 0x94A3B8 // Muted Steel / Muted Cool Slate
    const val ALABASTER = 0xCBD5E1 // Soft Alabaster Mist

    const val TEXT_PRIMARY = ALABASTER
    const val TEXT_MUTED = MUTED

    // Tingkat permukaan M3: makin tinggi = makin terang. `SURFACE_HIGHEST` = kasus terburuk teks di atas permukaan.
    const val SURFACE_LOWEST = VOID
    const val SURFACE_LOW = RECESS
    const val SURFACE = SLATE
    const val SURFACE_CONTAINER = SLATE
    const val SURFACE_HIGH = SLATE_HIGH
    const val SURFACE_HIGHEST = RIM

    const val OUTLINE = MUTED
    const val OUTLINE_VARIANT = BEVEL_LIGHT

    const val SECONDARY_CONTAINER = KLEIN_INSET
    const val ON_SECONDARY_CONTAINER = ALABASTER
    const val TERTIARY_CONTAINER = KLEIN_WALL
    const val ON_TERTIARY_CONTAINER = ALABASTER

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
    val WallDark = KleinTone.color(KleinTone.WALL_DARK)
    val Recess = KleinTone.color(KleinTone.RECESS)
    val Basalt = KleinTone.color(KleinTone.BASE)
    val Slate = KleinTone.color(KleinTone.SLATE)
    val SlateHigh = KleinTone.color(KleinTone.SLATE_HIGH)
    val Rim = KleinTone.color(KleinTone.RIM)
    val BevelLight = KleinTone.color(KleinTone.BEVEL_LIGHT)
    val KleinBorder = KleinTone.color(KleinTone.KLEIN_BORDER)
    val KleinInset = KleinTone.color(KleinTone.KLEIN_INSET)
    val KleinEtch = KleinTone.color(KleinTone.KLEIN_ETCH)
    val KleinEtchDark = KleinTone.color(KleinTone.KLEIN_ETCH_DARK)
    val KleinWall = KleinTone.color(KleinTone.KLEIN_WALL)
    val Klein = KleinTone.color(KleinTone.KLEIN)
    val KleinHover = KleinTone.color(KleinTone.KLEIN_HOVER)
    val KleinRim = KleinTone.color(KleinTone.KLEIN_RIM)
    val Frost = KleinTone.color(KleinTone.FROST)
    val Muted = KleinTone.color(KleinTone.MUTED)
    val Alabaster = KleinTone.color(KleinTone.ALABASTER)

    /** Slot aksen Klein untuk mesin kedalaman bersama: aksen = Klein, dinding = Klein Extrude Wall, bibir = Klein Rim Highlight (RGB `Int`, bukan [Color]). */
    val Accent = ReliefAccent(KleinTone.KLEIN, KleinTone.KLEIN_WALL, KleinTone.KLEIN_RIM)
}

/**
 * Skema warna gelap tema Klein (teks kalem di atas kanvas basalt dan lempeng grafit). `background` TRANSPARAN: `KleinBackdrop`
 * memasang latar. `surfaceTint` transparan = tanpa selubung elevasi tonal (brutalis datar; kedalaman hanya dari ekstrusi keras +
 * cekungan). `primary` = Frost Glacier Blue (terbaca sebagai teks TextButton/dialog di grafit); Klein kalem dipakai sebagai wadah
 * (`primaryContainer` = FAB) dan oleh pelukis relief (Klein `#1B3B96` terlalu gelap untuk menjadi warna teks).
 *
 * Batch 1.0.84: skema dibangun [reliefColorScheme] dari keluarga warna tema relief ([ReliefFamily]); Klein = [ReliefFamilies.KLEIN]. Nilai skema Klein
 * TIDAK berubah (dikunci `KleinThemeTest`). Batch 1.0.85: permukaan netral skema (surface*, outlineVariant, onPrimary dst.) kini dari
 * [ReliefFamily.foundation], jadi tiap varian punya fondasi sendiri, bukan hanya aksen.
 */
internal fun reliefColorScheme(family: ReliefFamily): ColorScheme = reliefColorScheme(family, family.foundation)

/** Skema warna dengan permukaan netral dari [f] (fondasi keluarga, Batch 1.0.85); Klein = [ReliefFoundations.KLEIN] = nilai lama persis. */
private fun reliefColorScheme(family: ReliefFamily, f: ReliefFoundation): ColorScheme = darkColorScheme(
    primary = KleinTone.color(family.secondary),
    onPrimary = KleinTone.color(f.cavity),
    primaryContainer = KleinTone.color(family.accent.accent),
    onPrimaryContainer = KleinPalette.Alabaster,
    inversePrimary = KleinTone.color(family.accent.accent),
    secondary = KleinPalette.Muted,
    onSecondary = KleinTone.color(f.cavity),
    secondaryContainer = KleinTone.color(family.inset),
    onSecondaryContainer = KleinTone.color(KleinTone.ON_SECONDARY_CONTAINER),
    tertiary = KleinPalette.Alabaster,
    onTertiary = KleinTone.color(f.cavity),
    tertiaryContainer = KleinTone.color(family.accent.wall),
    onTertiaryContainer = KleinTone.color(KleinTone.ON_TERTIARY_CONTAINER),
    background = Color.Transparent,
    onBackground = KleinPalette.Alabaster,
    surface = KleinTone.color(f.raised),
    onSurface = KleinPalette.Alabaster,
    surfaceVariant = KleinTone.color(f.raisedHigh),
    onSurfaceVariant = KleinPalette.Muted,
    surfaceTint = Color.Transparent,
    inverseSurface = KleinPalette.Alabaster,
    inverseOnSurface = KleinTone.color(f.cavity),
    error = VcRedDark,
    onError = VcOnAccent,
    errorContainer = KleinTone.color(KleinTone.ERROR_CONTAINER),
    onErrorContainer = KleinTone.color(KleinTone.ON_ERROR_CONTAINER),
    outline = KleinPalette.Muted,
    outlineVariant = KleinTone.color(f.bevelLight),
    scrim = Color.Black,
    surfaceContainerLowest = KleinTone.color(f.cavity),
    surfaceContainerLow = KleinTone.color(f.recessed),
    surfaceContainer = KleinTone.color(f.raised),
    surfaceContainerHigh = KleinTone.color(f.raisedHigh),
    surfaceContainerHighest = KleinTone.color(f.rim)
)

internal val KleinColorScheme: ColorScheme = reliefColorScheme(ReliefFamilies.KLEIN)

/** Skema siap pakai per keluarga (dibangun sekali; Klein = [KleinColorScheme]). Keluarga tak dikenal -> Klein. */
private val RELIEF_SCHEMES: Map<ReliefFamily, ColorScheme> =
    ReliefFamilies.ALL.associateWith { if (it === ReliefFamilies.KLEIN) KleinColorScheme else reliefColorScheme(it) }

internal fun reliefColorSchemeFor(family: ReliefFamily): ColorScheme = RELIEF_SCHEMES[family] ?: KleinColorScheme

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

    // Ekstrusi lempeng timbul (Batch 1.0.81: ukuran dari mesin bersama [ReliefSpec]): biasa = 4 dp dinding netral + 1 dp kunci luar (5);
    // sorotan = 3 dp dinding Klein + 1 dp kunci (4); badan navbar = tombol taktil 2 dp + 1 dp kunci (3).
    const val PLAIN_EXTRUDE_DP = ReliefSpec.SLAB_EXTRUDE_DP
    const val HERO_EXTRUDE_DP = ReliefSpec.ACCENT_SLAB_EXTRUDE_DP
    const val NAV_EXTRUDE_DP = ReliefSpec.PUSH_EXTRUDE_DP

    // Bingkai: bevel terang atas-kiri 1,5 dp dan gelap bawah-kanan 2 dp (netral di kartu biasa, Klein-rim/Klein-wall di kartu sorotan).
    const val BEVEL_LIT_DP = ReliefSpec.BEVEL_LIT_DP
    const val BEVEL_DARK_DP = ReliefSpec.BEVEL_DARK_DP

    // Lubang bekisting 6 dp di empat sudut; hanya pada lempeng cukup besar.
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

    // Siluet keluarga lain (Batch 1.0.85): tab map = kedalaman 8 dp dan lebar 42% sisi; potongan kecil permata = separuh potongan besar.
    const val FOLDER_TAB_DEPTH_DP = 8f
    const val FOLDER_TAB_WIDTH_FRACTION = 0.42f

    /** Potongan sudut kiri-atas siluet [ReliefSilhouette.TERMINAL_SNIP] = rasio ini x potongan bentuk (kartu 8 dp, lempeng 14 dp, plat 3 dp). */
    const val TERMINAL_SNIP_RATIO = 0.5f
    const val GEM_SMALL_RATIO = 0.5f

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
    const val TAGLINE = "Basalt gelap kalem, ultramarine Klein tertahan, relief timbul dan cekung 3D tegas"
    val SWATCH_ARGB: List<Long> = listOf(0xFF1B3B96, 0xFFCBD5E1, 0xFF67B7DC)
}

/**
 * Anggaran keterbacaan Klein (murni JVM, diuji di `KleinThemeTest`; matematika kontras = [GlassReadability]). Kasus terburuk:
 *  - [worstBareSurface]: latar TANPA kartu = kanvas [KleinTone.BASE] atau dinding sumur paling terang (teks sekunder [KleinTone.MUTED]).
 *  - [worstCardSurface]: lempeng kartu (grafit, tingkat dialog/rim) dan kartu sorotan (lempeng + wash aksen [ACCENT_WASH]), serta titik
 *    halftone ([halftoneDot]).
 *  - Blok Klein padat (kaset/pecahan, [KleinTone.KLEIN]) hanya wajib memuat teks UTAMA (alabaster) >= [AA_MIN_CONTRAST]; teks sekunder
 *    di atasnya cukup [LARGE_MIN_CONTRAST] (pecahan hanya di talang tepi, kaset di sudut kartu).
 * Batas WCAG AA teks biasa = 4,5:1; teks besar/komponen UI non-teks = 3:1.
 */
internal object KleinReadability {
    const val AA_MIN_CONTRAST = 4.5
    const val UI_MIN_CONTRAST = 3.0
    const val LARGE_MIN_CONTRAST = 3.0
    const val ACCENT_WASH = 0.14f

    private const val BYTE = 0xFF
    private const val ALPHA_SHIFT = 24
    private const val RGB_MASK = 0x00FFFFFF

    /** Warna aksen yang boleh menjadi wash kartu sorotan (peran tema; status semantik app diuji terpisah). */
    val ACCENTS = listOf(KleinTone.FROST, KleinTone.KLEIN_RIM, KleinTone.MUTED, KleinTone.ERROR)

    val CARD_TIERS = listOf(
        KleinTone.SLATE, KleinTone.SLATE_HIGH, KleinTone.RIM
    )

    private fun argb(rgb: Int, alpha: Float): Int =
        (rgb and RGB_MASK) or ((alpha * BYTE).roundToInt().coerceIn(0, BYTE) shl ALPHA_SHIFT)

    private fun worstOf(candidates: List<Int>): Int =
        candidates.minBy { GlassReadability.contrast(KleinTone.TEXT_MUTED, it) }

    /** Lempeng kartu ([KleinTone.SLATE], wajah sebenarnya) + wash [accentRgb]. */
    fun accentWash(accentRgb: Int): Int =
        GlassReadability.blend(argb(accentRgb, ACCENT_WASH), KleinTone.SLATE)

    /** Titik halftone = Klein Extrude Wall opak (isian padat, tanpa alpha: kontras terhadap teks tak bergantung wajah di bawahnya). */
    fun halftoneDot(): Int = KleinTone.KLEIN_WALL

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

    fun polygon(
        kind: KleinShapeKind,
        w: Float,
        h: Float,
        unit: Float,
        rtl: Boolean,
        silhouette: ReliefSilhouette = ReliefSilhouette.KLEIN_BITE
    ): List<KleinPt> {
        if (w <= 0f || h <= 0f) return emptyList()
        val limit = min(w, h) * MAX_CUT_FRACTION
        val cutDp = when (kind) {
            KleinShapeKind.CARD -> KleinSpec.CARD_CUT_DP
            KleinShapeKind.SLAB -> KleinSpec.SLAB_CUT_DP
            KleinShapeKind.PLATE -> KleinSpec.PLATE_CUT_DP
        }
        val cut = min(cutDp * unit, limit)
        val points = when (silhouette) {
            ReliefSilhouette.KLEIN_BITE -> when (kind) {
                KleinShapeKind.CARD -> card(w, h, unit, limit)
                KleinShapeKind.SLAB -> slab(w, h, cut)
                KleinShapeKind.PLATE -> plate(w, h, cut)
            }
            ReliefSilhouette.DECO_STEP -> decoStep(w, h, cut)
            ReliefSilhouette.GEM_CUT -> gemCut(w, h, cut)
            ReliefSilhouette.FOLDER_TAB -> if (kind == KleinShapeKind.CARD) folderTab(w, h, unit, limit) else cornerSnip(w, h, cut)
            ReliefSilhouette.TERMINAL_SNIP -> terminalSnip(w, h, cut * KleinSpec.TERMINAL_SNIP_RATIO)
        }
        return if (rtl) points.map { KleinPt(w - it.x, it.y) } else points
    }

    /** Sudut kanan-atas dan kiri-bawah berundak dua anak tangga (total potongan [cut] per sudut): 12 titik. */
    private fun decoStep(w: Float, h: Float, cut: Float): List<KleinPt> {
        val s = cut / 2f
        val d = cut
        return listOf(
            KleinPt(0f, 0f), KleinPt(w - d, 0f), KleinPt(w - d, s), KleinPt(w - s, s), KleinPt(w - s, d), KleinPt(w, d),
            KleinPt(w, h), KleinPt(d, h), KleinPt(d, h - s), KleinPt(s, h - s), KleinPt(s, h - d), KleinPt(0f, h - d)
        )
    }

    /** Delapan sisi: potongan besar [cut] di kiri-atas dan kanan-bawah, kecil ([KleinSpec.GEM_SMALL_RATIO] x) di kanan-atas dan kiri-bawah. */
    private fun gemCut(w: Float, h: Float, cut: Float): List<KleinPt> {
        val small = cut * KleinSpec.GEM_SMALL_RATIO
        return listOf(
            KleinPt(cut, 0f), KleinPt(w - small, 0f), KleinPt(w, small), KleinPt(w, h - cut),
            KleinPt(w - cut, h), KleinPt(small, h), KleinPt(0f, h - small), KleinPt(0f, cut)
        )
    }

    /** Tab map: tab penuh di kiri-atas, tepi atas sisanya turun [KleinSpec.FOLDER_TAB_DEPTH_DP] lewat lereng 45 derajat; sudut lain persegi: 6 titik. */
    private fun folderTab(w: Float, h: Float, unit: Float, limit: Float): List<KleinPt> {
        val depth = min(KleinSpec.FOLDER_TAB_DEPTH_DP * unit, limit)
        val tab = w * KleinSpec.FOLDER_TAB_WIDTH_FRACTION
        return listOf(KleinPt(0f, 0f), KleinPt(tab, 0f), KleinPt(tab + depth, depth), KleinPt(w, depth), KleinPt(w, h), KleinPt(0f, h))
    }

    /** Persegi dengan satu potongan 45 derajat kecil di kiri-atas: 5 titik (panel terminal Phosphor). */
    private fun terminalSnip(w: Float, h: Float, cut: Float): List<KleinPt> = listOf(
        KleinPt(cut, 0f), KleinPt(w, 0f), KleinPt(w, h), KleinPt(0f, h), KleinPt(0f, cut)
    )

    /** Persegi dengan satu potongan 45 derajat di kanan-atas: 5 titik (plat/lempeng tab map). */
    private fun cornerSnip(w: Float, h: Float, cut: Float): List<KleinPt> = listOf(
        KleinPt(0f, 0f), KleinPt(w - cut, 0f), KleinPt(w, cut), KleinPt(w, h), KleinPt(0f, h)
    )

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
internal data class KleinShape(val kind: KleinShapeKind, val silhouette: ReliefSilhouette = ReliefSilhouette.KLEIN_BITE) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val points = KleinOutlineGeometry.polygon(
            kind, size.width, size.height, density.density, layoutDirection == LayoutDirection.Rtl, silhouette
        )
        return Outline.Generic(kleinPolygonPath(points))
    }
}

internal object KleinShapes {
    val Card = KleinShape(KleinShapeKind.CARD)
    val Slab = KleinShape(KleinShapeKind.SLAB)
    val Plate = KleinShape(KleinShapeKind.PLATE)

    private val BY_SILHOUETTE: Map<ReliefSilhouette, Map<KleinShapeKind, KleinShape>> =
        ReliefSilhouette.entries.associateWith { s -> KleinShapeKind.entries.associateWith { k -> KleinShape(k, s) } }

    /** Bentuk lempeng/plat untuk siluet keluarga tema relief (Batch 1.0.85); [ReliefSilhouette.KLEIN_BITE] = [Card]/[Slab]/[Plate] (nilai sama). */
    fun of(kind: KleinShapeKind, silhouette: ReliefSilhouette): KleinShape =
        BY_SILHOUETTE[silhouette]?.get(kind) ?: KleinShape(kind, silhouette)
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

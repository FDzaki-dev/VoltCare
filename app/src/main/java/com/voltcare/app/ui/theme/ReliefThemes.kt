package com.voltcare.app.ui.theme

/**
 * Batch 1.0.83 (tema relief BARU, FASE 1/2 = token murni): keluarga warna untuk tema yang memakai mesin kedalaman bersama
 * ([ReliefEngine.kt]). Berkas ini MURNI (RGB `Int`, daftar, string; tanpa Compose/`android.graphics`) supaya anggaran kontras tiap tema
 * diuji di JVM (`ReliefThemesTest`). Tangga luminansi netral ([ReliefTone]) dan warna teks ([ReliefText]) DIBAGI semua tema; satu-satunya
 * yang berbeda antar tema relief adalah keluarga aksen ([ReliefFamily]): tiga slot mesin ([ReliefAccent]) + turunan (hover, inset, border,
 * ukiran, aksen sekunder berkontras teks, rampa sumur). Tema lama (Klasik, Glass Burgundy, Cosmic Orange) TIDAK memakai berkas ini.
 *
 * Aturan angka (diverifikasi tes): blok aksen memuat teks utama [ReliefText.PRIMARY] >= 4,5:1 dan teks sekunder [ReliefText.MUTED] >= 3:1;
 * dinding aksen memuat teks sekunder >= 4,5:1 (titik halftone/dinding sumur); aksen sekunder dan bibir aksen yang dijadikan wash kartu
 * (14%) tetap memuat teks sekunder >= 4,5:1; aksen sekunder terbaca >= 4,5:1 di atas lempeng/dialog/rim.
 */
internal object ReliefText {
    const val PRIMARY = 0xCBD5E1 // Soft Alabaster Mist (sama dengan KleinTone.ALABASTER)
    const val MUTED = 0x94A3B8 // Muted Steel (sama dengan KleinTone.MUTED)
    const val SURFACE_HIGH = 0x242B3B // tingkat dialog/menu antara lempeng dan rim (sama dengan KleinTone.SLATE_HIGH)
    const val WASH = 0.14f // kekuatan wash aksen pada kartu sorotan (sama dengan KleinReadability.ACCENT_WASH)
}

/**
 * Keluarga warna satu tema relief. [accent] = tiga slot mesin (blok, dinding ekstrusi, bibir pantul); [hover] = blok saat disorot;
 * [inset]/[border]/[etch]/[etchDark] = turunan gelap blok untuk cekungan dan ukiran; [secondary] = aksen terang berkontras teks (peran
 * `primary` skema warna); [wellRamp] = 7 nada sumur dari terang (dinding aksen) ke [ReliefTone.CAVITY_DEEP]; [swatchArgb] = tiga kotak
 * pratinjau pemilih tema.
 */
internal class ReliefFamily(
    val key: String,
    val label: String,
    val tagline: String,
    val accent: ReliefAccent,
    val hover: Int,
    val inset: Int,
    val border: Int,
    val etch: Int,
    val etchDark: Int,
    val secondary: Int,
    val wellRamp: List<Int>,
    val swatchArgb: List<Long>
)

internal object ReliefFamilies {
    private const val OPAQUE = 0xFF000000

    private fun swatch(accent: Int, secondary: Int): List<Long> =
        listOf(OPAQUE or accent.toLong(), OPAQUE or ReliefText.PRIMARY.toLong(), OPAQUE or secondary.toLong())

    /** Klein: nilai sama persis dengan `KleinTone` (dikunci oleh `KleinThemeTest`); BUKAN diambil dari sana agar berkas ini tetap murni. */
    val KLEIN = ReliefFamily(
        key = "klein",
        label = "Neo-Brutalist Klein",
        tagline = "Basalt gelap kalem, ultramarine Klein tertahan, relief timbul dan cekung 3D tegas",
        accent = ReliefAccent(0x1B3B96, 0x102463, 0x4C72D6),
        hover = 0x254AB5,
        inset = 0x0E2059,
        border = 0x0C1B4D,
        etch = 0x0F2361,
        etchDark = 0x081338,
        secondary = 0x67B7DC,
        wellRamp = listOf(0x102463, 0x0E2059, 0x0C1B4D, 0x0A1640, 0x08112F, 0x060B1B, ReliefTone.CAVITY_DEEP),
        swatchArgb = swatch(0x1B3B96, 0x67B7DC)
    )

    val BURGUNDY = ReliefFamily(
        key = "relief_burgundy",
        label = "Relief Burgundy",
        tagline = "Basalt gelap kalem, burgundy anggur tertahan, relief timbul dan cekung 3D tegas",
        accent = ReliefAccent(0x7D2447, 0x4F192F, 0xD0587A),
        hover = 0x943355,
        inset = 0x411528,
        border = 0x351221,
        etch = 0x46162A,
        etchDark = 0x230E18,
        secondary = 0xF09AB0,
        wellRamp = listOf(0x4F192F, 0x411528, 0x351221, 0x290F1B, 0x1D0C14, 0x11090E, ReliefTone.CAVITY_DEEP),
        swatchArgb = swatch(0x7D2447, 0xF09AB0)
    )

    val EMERALD = ReliefFamily(
        key = "relief_emerald",
        label = "Relief Emerald",
        tagline = "Basalt gelap kalem, zamrud hutan tertahan, relief timbul dan cekung 3D tegas",
        accent = ReliefAccent(0x0B5A43, 0x093A2D, 0x3FBF94),
        hover = 0x126649,
        inset = 0x083026,
        border = 0x072820,
        etch = 0x083328,
        etchDark = 0x061B17,
        secondary = 0x6CD3AA,
        wellRamp = listOf(0x093A2D, 0x083026, 0x072820, 0x06201A, 0x061714, 0x060E0E, ReliefTone.CAVITY_DEEP),
        swatchArgb = swatch(0x0B5A43, 0x6CD3AA)
    )

    val MONOCHROME = ReliefFamily(
        key = "relief_mono",
        label = "Relief Monokrom",
        tagline = "Basalt gelap kalem, baja abu-abu tanpa rona, relief timbul dan cekung 3D tegas",
        accent = ReliefAccent(0x434C5A, 0x2B313B, 0x8896AB),
        hover = 0x525C6B,
        inset = 0x242931,
        border = 0x1E2229,
        etch = 0x262C34,
        etchDark = 0x14181C,
        secondary = 0xAAB9CE,
        wellRamp = listOf(0x2B313B, 0x242931, 0x1E2229, 0x181B21, 0x121418, 0x0B0D10, ReliefTone.CAVITY_DEEP),
        swatchArgb = swatch(0x434C5A, 0xAAB9CE)
    )

    /** Urutan = urutan tampil di pemilih tema (Klein tetap pertama). */
    val ALL: List<ReliefFamily> = listOf(KLEIN, BURGUNDY, EMERALD, MONOCHROME)

    /** Keluarga untuk kunci tema; kunci asing -> `null` (pemanggil jatuh ke tema lain, tanpa crash). */
    fun byKey(key: String?): ReliefFamily? = ALL.firstOrNull { it.key == key }
}

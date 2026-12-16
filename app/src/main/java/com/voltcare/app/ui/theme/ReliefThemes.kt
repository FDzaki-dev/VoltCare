package com.voltcare.app.ui.theme

/**
 * Batch 1.0.83 (tema relief BARU, FASE 1/2 = token murni): keluarga warna untuk tema yang memakai mesin kedalaman bersama
 * ([ReliefEngine.kt]). Berkas ini MURNI (RGB `Int`, daftar, string; tanpa Compose/`android.graphics`) supaya anggaran kontras tiap tema
 * diuji di JVM (`ReliefThemesTest`). Warna teks ([ReliefText]) DIBAGI semua tema. Batch 1.0.85 (identitas tema FASE 1/2): tiap keluarga
 * ([ReliefFamily]) kini punya fondasi netral sendiri ([ReliefFoundation]: tangga luminansi + garis pemisah berona tema) dan siluet sendiri
 * ([ReliefSilhouette]: tata bahasa potongan sudut lempeng), selain tiga slot aksen ([ReliefAccent]) + turunan (hover, inset, border,
 * ukiran, aksen sekunder berkontras teks, rampa sumur). Klein tetap = nilai lama. Batch 1.0.87 (dekorasi mandiri per tema, FASE 1/2): tiap tema relief punya motif latar
 * sendiri ([ReliefMotif]) dan, kecuali Klein, satu jenis ornamen kartu khas ([ReliefOrnament.DECO_FAN]/[ReliefOrnament.FACET_GEM]/
 * [ReliefOrnament.RIVET_PLATE]). Tema lama (Klasik, Glass Burgundy, Cosmic Orange) TIDAK memakai berkas ini.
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
 * Siluet (bentuk) lempeng satu tema relief; geometri poligonnya di `KleinOutlineGeometry` (`KleinTheme.kt`).
 *  - [KLEIN_BITE]: gigitan persegi kiri-atas + potongan 45 derajat kanan-bawah (Klein, bentuk lama).
 *  - [DECO_STEP]: sudut kanan-atas dan kiri-bawah berundak dua anak tangga (art-deco).
 *  - [GEM_CUT]: delapan sisi, keempat sudut dipotong (potongan besar kiri-atas/kanan-bawah, kecil di dua sudut lain).
 *  - [FOLDER_TAB]: tab map di kiri-atas, sisanya turun; plat kecil = satu potongan kanan-atas.
 *  - [TERMINAL_SNIP] (Batch 1.0.97, Phosphor CRT): panel terminal nyaris persegi; SATU potongan 45 derajat kecil di kiri-atas, 5 titik untuk semua jenis bentuk.
 */
internal enum class ReliefSilhouette { KLEIN_BITE, DECO_STEP, GEM_CUT, FOLDER_TAB, TERMINAL_SNIP }

/**
 * Jenis ornamen kartu yang boleh dipakai satu tema (Batch 1.0.86, identitas tema FASE 2/2). Nama SAMA dengan `KleinMarkKind`
 * (`KleinRelief.kt`) supaya pemetaan memakai `valueOf`; berkas ini murni sehingga tidak merujuk jenis itu langsung.
 */
internal enum class ReliefOrnament {
    COFFER, MONOLITH, WELL, SPARKLE, HALFTONE, ETCH, GROOVE,

    /** Batch 1.0.87: tiga jenis KHAS satu tema (kipas art-deco = Burgundy, permata bersisi = Emerald, pelat paku keling = Monokrom). */
    DECO_FAN, FACET_GEM, RIVET_PLATE;

    companion object {
        /** Tujuh jenis bersama (perilaku pemilih lama; Klein memakai semuanya); tiga jenis khas tema TIDAK termasuk. */
        val SHARED: Set<ReliefOrnament> = setOf(COFFER, MONOLITH, WELL, SPARKLE, HALFTONE, ETCH, GROOVE)
    }
}

/**
 * Motif latar khas satu tema relief (Batch 1.0.87, dekorasi mandiri per tema): lapisan garis/titik datar tipis di talang tepi dan pusat
 * sel kisi latar, digambar di bawah kartu. Geometrinya di `ReliefMotifGeometry` (`KleinRelief.kt`).
 *  - [REGISTRATION]: tanda registrasi cincin + bidik silang di pusat sel selang-seling (Klein, cetak brutalis).
 *  - [CHEVRON_SPINE]: tulang punggung zig-zag chevron di kedua talang + belah ketupat di pusat sel selang-seling (Burgundy, art-deco).
 *  - [FACET_CHAIN]: rangka segitiga (dua rel + penyilang) di kedua talang + segi enam di pusat sel selang-seling (Emerald, kristal).
 *  - [RULER_BOLT]: skala penggaris di talang kiri + deretan paku di talang kanan (Monokrom, industrial).
 *  - [NONE] (Batch 1.0.97, Phosphor CRT): tanpa motif; geometrinya kosong. Dekorasi tema itu = lapisan terpisah di atas mesin, bukan bagian keluarga relief.
 */
internal enum class ReliefMotif { REGISTRATION, CHEVRON_SPINE, FACET_CHAIN, RULER_BOLT, NONE }

/**
 * Tata letak latar satu tema relief (pecahan koordinat layar 0..1): [wellHeightFraction] tinggi jendela sumur, ([vanishX], [vanishY]) titik
 * lenyap (Y relatif tinggi sumur), [gridDp] jarak tanda silang, [shards] = pecahan (empat titik, x/y relatif layar) HANYA di talang tepi
 * (lebar tampak <= 4,5% layar) agar tak menutup konten. Klein = nilai konstanta `KleinBackdropGeometry` (dikunci tes).
 */
internal class ReliefBackdropLayout(
    val wellHeightFraction: Float,
    val vanishX: Float,
    val vanishY: Float,
    val gridDp: Float,
    val shards: List<List<Pair<Float, Float>>>
)

/**
 * Keluarga warna satu tema relief. [accent] = tiga slot mesin (blok, dinding ekstrusi, bibir pantul); [hover] = blok saat disorot;
 * [inset]/[border]/[etch]/[etchDark] = turunan gelap blok untuk cekungan dan ukiran; [secondary] = aksen terang berkontras teks (peran
 * `primary` skema warna); [wellRamp] = 7 nada sumur dari terang (dinding aksen) ke [ReliefFoundation.cavity] keluarga; [swatchArgb] = tiga kotak
 * pratinjau pemilih tema; [foundation] = tangga netral + garis pemisah; [silhouette] = bentuk lempeng/plat/navbar; [backdrop] = tata letak
 * latar (sumur + pecahan + jarak silang); [ornaments] = jenis ornamen kartu yang boleh muncul (Batch 1.0.86; Batch 1.0.87: Burgundy,
 * Emerald, dan Monokrom masing-masing menambah SATU jenis khas yang tak dimiliki tema lain); [motif] = motif latar khas tema (Batch 1.0.87).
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
    val swatchArgb: List<Long>,
    val foundation: ReliefFoundation,
    val silhouette: ReliefSilhouette,
    val backdrop: ReliefBackdropLayout,
    val ornaments: Set<ReliefOrnament>,
    val motif: ReliefMotif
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
        swatchArgb = swatch(0x1B3B96, 0x67B7DC),
        foundation = ReliefFoundations.KLEIN,
        silhouette = ReliefSilhouette.KLEIN_BITE,
        backdrop = ReliefBackdropLayout(
            wellHeightFraction = 0.42f, vanishX = 0.70f, vanishY = 0.40f, gridDp = 96f,
            shards = listOf(
                listOf(-0.04f to 0.60f, 0.04f to 0.585f, 0.03f to 0.675f, -0.04f to 0.70f),
                listOf(1.04f to 0.33f, 0.96f to 0.32f, 0.97f to 0.41f, 1.04f to 0.435f)
            )
        ),
        // Klein = tujuh jenis bersama (pemilih lama persis); dekorasi khas Klein ada di motif latar, bukan di kartu.
        ornaments = ReliefOrnament.SHARED,
        motif = ReliefMotif.REGISTRATION
    )

    val BURGUNDY = ReliefFamily(
        key = "relief_burgundy",
        label = "Relief Burgundy",
        tagline = "Fondasi anggur gelap, burgundy tertahan, sudut berundak art-deco, relief timbul dan cekung 3D",
        accent = ReliefAccent(0x7D2447, 0x4F192F, 0xD0587A),
        hover = 0x943355,
        inset = 0x411528,
        border = 0x351221,
        etch = 0x46162A,
        etchDark = 0x230E18,
        secondary = 0xF09AB0,
        wellRamp = listOf(0x4F192F, 0x411528, 0x351221, 0x290F1B, 0x1D0C14, 0x11090E, 0x080405),
        swatchArgb = swatch(0x7D2447, 0xF09AB0),
        foundation = ReliefFoundation(
            cavity = 0x080405, recessed = 0x15090D, canvas = 0x240F15, raised = 0x33161E, raisedHigh = 0x421C27,
            bevelLight = 0x642B3B, rim = 0x4B202C, wall = 0x0E0608, etchShadow = 0x040202
        ),
        silhouette = ReliefSilhouette.DECO_STEP,
        // Art-deco formal: sumur lebih rendah dan menjauh ke kiri, pecahan dicerminkan, tanpa sumur/percikan di kartu.
        backdrop = ReliefBackdropLayout(
            wellHeightFraction = 0.36f, vanishX = 0.28f, vanishY = 0.45f, gridDp = 88f,
            shards = listOf(
                listOf(-0.04f to 0.33f, 0.04f to 0.32f, 0.03f to 0.41f, -0.04f to 0.435f),
                listOf(1.04f to 0.60f, 0.96f to 0.585f, 0.97f to 0.675f, 1.04f to 0.70f)
            )
        ),
        ornaments = setOf(
            ReliefOrnament.COFFER, ReliefOrnament.ETCH, ReliefOrnament.MONOLITH, ReliefOrnament.GROOVE, ReliefOrnament.HALFTONE,
            ReliefOrnament.DECO_FAN
        ),
        motif = ReliefMotif.CHEVRON_SPINE
    )

    val EMERALD = ReliefFamily(
        key = "relief_emerald",
        label = "Relief Emerald",
        tagline = "Fondasi hutan malam, zamrud tertahan, potongan permata delapan sisi, relief timbul dan cekung 3D",
        accent = ReliefAccent(0x0B5A43, 0x093A2D, 0x3FBF94),
        hover = 0x126649,
        inset = 0x083026,
        border = 0x072820,
        etch = 0x083328,
        etchDark = 0x061B17,
        secondary = 0x66CBA3,
        wellRamp = listOf(0x093A2D, 0x083026, 0x072820, 0x06201A, 0x061714, 0x060E0E, 0x050706),
        swatchArgb = swatch(0x0B5A43, 0x66CBA3),
        // Rona fondasi hijau sengaja tipis: hijau berkecerahan sama lebih terang, dan anggaran kontras teks sekunder di wash status hijau mengikatnya.
        foundation = ReliefFoundation(
            cavity = 0x050706, recessed = 0x0A0C0B, canvas = 0x141817, raised = 0x1E2522, raisedHigh = 0x2A3531,
            bevelLight = 0x404F4A, rim = 0x303B38, wall = 0x090B0B, etchShadow = 0x020303
        ),
        silhouette = ReliefSilhouette.GEM_CUT,
        // Kristalin: sumur dalam dan terpusat, tiga pecahan, jarak silang lebar; ornamen percikan/sumur/halftone, tanpa ukiran angka.
        backdrop = ReliefBackdropLayout(
            wellHeightFraction = 0.48f, vanishX = 0.50f, vanishY = 0.34f, gridDp = 112f,
            shards = listOf(
                listOf(-0.04f to 0.48f, 0.035f to 0.46f, 0.04f to 0.56f, -0.04f to 0.58f),
                listOf(1.04f to 0.24f, 0.965f to 0.23f, 0.97f to 0.30f, 1.04f to 0.32f),
                listOf(1.04f to 0.72f, 0.96f to 0.70f, 0.965f to 0.79f, 1.04f to 0.80f)
            )
        ),
        ornaments = setOf(
            ReliefOrnament.SPARKLE, ReliefOrnament.WELL, ReliefOrnament.HALFTONE, ReliefOrnament.MONOLITH, ReliefOrnament.GROOVE,
            ReliefOrnament.FACET_GEM
        ),
        motif = ReliefMotif.FACET_CHAIN
    )

    val MONOCHROME = ReliefFamily(
        key = "relief_mono",
        label = "Relief Monokrom",
        tagline = "Fondasi grafit tanpa rona, baja abu-abu, tab map industrial, relief timbul dan cekung 3D",
        accent = ReliefAccent(0x434C5A, 0x2B313B, 0x8896AB),
        hover = 0x525C6B,
        inset = 0x242931,
        border = 0x1E2229,
        etch = 0x262C34,
        etchDark = 0x14181C,
        secondary = 0xAAB9CE,
        wellRamp = listOf(0x2B313B, 0x242931, 0x1E2229, 0x181B21, 0x121418, 0x0B0D10, 0x060606),
        swatchArgb = swatch(0x434C5A, 0xAAB9CE),
        foundation = ReliefFoundation(
            cavity = 0x060606, recessed = 0x0D0D0D, canvas = 0x191919, raised = 0x242424, raisedHigh = 0x2F2F2F,
            bevelLight = 0x474747, rim = 0x363636, wall = 0x0A0A0A, etchShadow = 0x030303
        ),
        silhouette = ReliefSilhouette.FOLDER_TAB,
        // Industrial: sumur dangkal menjauh ke kanan, pecahan persegi panjang, silang rapat; ornamen kaset/ukiran/monolit/alur saja.
        backdrop = ReliefBackdropLayout(
            wellHeightFraction = 0.30f, vanishX = 0.84f, vanishY = 0.50f, gridDp = 80f,
            shards = listOf(
                listOf(-0.04f to 0.18f, 0.03f to 0.18f, 0.03f to 0.30f, -0.04f to 0.30f),
                listOf(1.04f to 0.55f, 0.97f to 0.55f, 0.97f to 0.66f, 1.04f to 0.66f)
            )
        ),
        ornaments = setOf(
            ReliefOrnament.COFFER, ReliefOrnament.ETCH, ReliefOrnament.MONOLITH, ReliefOrnament.GROOVE, ReliefOrnament.RIVET_PLATE
        ),
        motif = ReliefMotif.RULER_BOLT
    )

    /** Urutan = urutan tampil di pemilih tema (Klein tetap pertama). */
    val ALL: List<ReliefFamily> = listOf(KLEIN, BURGUNDY, EMERALD, MONOCHROME)

    /** Keluarga untuk kunci tema; kunci asing -> `null` (pemanggil jatuh ke tema lain, tanpa crash). */
    fun byKey(key: String?): ReliefFamily? = ALL.firstOrNull { it.key == key }
}

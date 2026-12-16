package com.voltcare.app.ui.theme

/**
 * Batch 1.0.97 (tema Phosphor CRT dipasang ulang ke mesin kedalaman bersama, FASE 1/2 = keluarga murni, BELUM tersambung ke UI).
 * Permintaan user 2026-12-17: Phosphor memakai mesin depth 3D ([ReliefEngine.kt]) TANPA menggabungkan dekorasi yang ada. Maka keluarga ini
 * hanya memberi WARNA + BENTUK + TATA LETAK LATAR untuk mesin: tanpa ornamen kartu ([ReliefFamily.ornaments] kosong) dan tanpa motif latar
 * ([ReliefMotif.NONE]); ornamen khas Klein/Burgundy/Emerald/Monokrom TIDAK ikut. Dekorasi panduan (graticule, siku, deret skala, lampu,
 * scanline, vignette; `PhosphorCrt.kt`) tetap lapisan TERPISAH yang digambar sendiri di atas permukaan mesin (fase 2).
 *
 * Berkas MURNI (RGB `Int`, daftar, string; tanpa Compose/`android.graphics`) seperti [ReliefThemes.kt]. Sengaja BUKAN anggota
 * [ReliefFamilies.ALL]: Phosphor punya `VcThemeId` sendiri, jadi tidak muncul ganda di pemilih tema relief dan tes keunikan antar-keluarga relief
 * tak berubah. Warna tangga netral turunan rona fosfor ([PhosphorTone]); token latar panduan ([PhosphorTone.BG_RECESSED] dst.) terlalu rapat untuk
 * tangga anti-kamufase mesin (selisih lightness >= [ReliefSpec.MIN_LADDER_STEP_PERCENT] = 4 poin; token panduan hanya 1,8 / 3,5 / 3,1), sehingga
 * kanvas Phosphor di jalur mesin sedikit lebih terang dari kanvas panduan 1.0.93 (keputusan sadar; dinilai visual user di fase 2).
 * Teks memakai tinta fosfor ([PhosphorTone.INK_BRIGHT]/[PhosphorTone.INK_PRIMARY]), BUKAN [ReliefText] biru-abu bersama; anggarannya diuji
 * `PhosphorReliefTest`.
 */
internal object PhosphorRelief {
    private const val OPAQUE = 0xFF000000

    /** Aksen sekunder terang berkontras teks (peran `primary` skema warna) = fosfor panduan. */
    private const val SECONDARY = PhosphorTone.ACCENT_PHOSPHOR

    val FAMILY = ReliefFamily(
        key = PhosphorSpec.KEY,
        label = "Phosphor CRT",
        tagline = "Fosfor hijau di tabung gelap, panel terminal nyaris persegi, relief timbul dan cekung 3D",
        accent = ReliefAccent(accent = 0x2C5A45, wall = 0x1B3A2D, rim = PhosphorTone.ACCENT_PHOSPHOR),
        hover = 0x336A54,
        inset = 0x142B21,
        border = 0x10211A,
        etch = 0x16301F,
        etchDark = 0x0A1511,
        secondary = SECONDARY,
        wellRamp = listOf(0x1B3A2D, 0x142B21, 0x10211A, 0x0C1B15, 0x08120E, 0x050A08, 0x030504),
        swatchArgb = listOf(OPAQUE or 0x2C5A45L, OPAQUE or PhosphorTone.INK_BRIGHT.toLong(), OPAQUE or SECONDARY.toLong()),
        foundation = ReliefFoundation(
            cavity = 0x030504, recessed = 0x0A100D, canvas = 0x15201B, raised = 0x1F2F28, raisedHigh = 0x273A32,
            bevelLight = 0x4F6B5E, rim = PhosphorTone.BORDER_STRONG, wall = 0x070C0A, etchShadow = 0x020403
        ),
        silhouette = ReliefSilhouette.TERMINAL_SNIP,
        // Layar tabung: sumur dangkal, titik lenyap agak ke kanan-tengah (nilai unik di antara keluarga relief), dua blok bezel tipis di talang tepi; silang 104 dp.
        backdrop = ReliefBackdropLayout(
            wellHeightFraction = 0.33f, vanishX = 0.60f, vanishY = 0.52f, gridDp = 104f,
            shards = listOf(
                listOf(-0.04f to 0.40f, 0.025f to 0.40f, 0.025f to 0.52f, -0.04f to 0.52f),
                listOf(1.04f to 0.62f, 0.975f to 0.62f, 0.975f to 0.74f, 1.04f to 0.74f)
            )
        ),
        ornaments = emptySet(),
        motif = ReliefMotif.NONE
    )
}

package com.voltcare.app.ui.theme

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Batch 1.0.90 (tema Phosphor CRT, FASE 1/2 = instrumentasi): terjemahan panduan `phosphor-crt-agnostic-system.txt` (mode gelap
 * saja) ke Android. Berkas ini MURNI (RGB `Int`, angka, daftar; tanpa Compose/`android.graphics`, tanpa wiring ke UI): token panduan
 * ([PhosphorTone]), peran skema warna M3 ([PhosphorSchemeRoles]), spesifikasi geometri/efek ([PhosphorSpec]), katalog komponen
 * ([PhosphorComponent]), geometri scanline ([PhosphorScan]) dan vignette ([PhosphorVignette]), serta anggaran keterbacaan
 * ([PhosphorReadability]) yang dikunci `PhosphorCrtTest`. Skema warna M3 + palet Compose ada di `PhosphorTheme.kt`; menyambungkan ke
 * `VcThemeId`/`VcCard`/navbar = fase 2 (selesai; Batch 1.0.93 membuang ketergantungan ke mesin relief Klein, lihat bagian dekorasi di bawah).
 *
 * Keputusan terjemahan (bukan dari panduan, dikunci tes):
 *  - Panduan memberi empat tingkat tinta. [PhosphorTone.INK_SECONDARY] (3,1-3,8:1 di permukaan) HANYA untuk ikon/garis aktif/kontrol
 *    (batas 3:1), BUKAN teks; [PhosphorTone.INK_MUTED] hanya dekoratif (grid, pemisah, non-aktif). Teks sekunder app (peran
 *    `onSurfaceVariant`) = [PhosphorTone.INK_PRIMARY] (>= 7,5:1).
 *  - Scanline dan vignette hanya MENGGELAPKAN (hitam) dan digambar di belakang konten: tidak pernah menurunkan kontras teks.
 *    Glow (cahaya, mencerahkan) hanya di [PhosphorSpec.GLOW_SURFACES]; glow amber di atas elevasi tinggi gagal 4,5:1 sehingga dilarang.
 *  - Scanline = satu tile mungil berulang (bukan satu garis per baris): satu operasi gambar per panel, memori tile hitungan byte.
 */
internal object PhosphorTone {
    // Surface & elevasi (dark mode low-glare)
    const val BG_CANVAS = 0x0B0F0E
    const val BG_SURFACE = 0x131917
    const val BG_ELEVATED = 0x1A221F
    const val BG_RECESSED = 0x070A09

    // Tinta fosfor
    const val INK_BRIGHT = 0xCBE8DB
    const val INK_PRIMARY = 0x84BCA2
    const val INK_SECONDARY = 0x567367
    const val INK_MUTED = 0x34473F

    // Aksen & status
    const val ACCENT_PHOSPHOR = 0x84BCA2
    const val ACCENT_AMBER = 0xC99A63

    /** Alfa glow fosfor dan amber (panduan: rgba(..., 0.22)). */
    const val GLOW_ALPHA = 0.22f

    /** Merah galat/kritis app = nilai `VcRedDark` (makna status sama di semua tema). */
    const val ERROR = 0xFF453A

    // Garis
    const val BORDER_SUBTLE = 0x1F2925
    const val BORDER_STRONG = 0x31423B

    // Radius sudut (dp): sengaja nyaris persegi (panel terminal)
    const val RADIUS_SM_DP = 2f
    const val RADIUS_MD_DP = 4f

    // Turunan (dikunci `PhosphorCrtTest.turunanTokenSesuaiRumus`; semua murni dari token di atas)
    /** Fosfor 14% di atas [BG_ELEVATED]: tombol `.is-active`, `primaryContainer`. */
    const val PHOSPHOR_WASH = 0x293831

    /** Amber 14% di atas [BG_ELEVATED]: `secondaryContainer`. */
    const val AMBER_WASH = 0x333329

    /** [ERROR] 22% di atas [BG_ELEVATED]: `errorContainer`. */
    const val ERROR_WASH = 0x4C2A25

    /** Fosfor digelapkan 45% ke hitam: `inversePrimary` (aksi snackbar di atas [INK_BRIGHT]). */
    const val PHOSPHOR_DEEP = 0x3B5549
}

/** Peran skema warna M3 (RGB) untuk tema Phosphor CRT; dirakit jadi `ColorScheme` di `PhosphorTheme.kt`. Pasangannya diuji >= 4,5:1. */
internal object PhosphorSchemeRoles {
    const val PRIMARY = PhosphorTone.ACCENT_PHOSPHOR
    const val ON_PRIMARY = PhosphorTone.BG_RECESSED
    const val PRIMARY_CONTAINER = PhosphorTone.PHOSPHOR_WASH
    const val ON_PRIMARY_CONTAINER = PhosphorTone.INK_BRIGHT
    const val INVERSE_PRIMARY = PhosphorTone.PHOSPHOR_DEEP

    const val SECONDARY = PhosphorTone.ACCENT_AMBER
    const val ON_SECONDARY = PhosphorTone.BG_RECESSED
    const val SECONDARY_CONTAINER = PhosphorTone.AMBER_WASH
    const val ON_SECONDARY_CONTAINER = PhosphorTone.INK_BRIGHT

    const val TERTIARY = PhosphorTone.INK_BRIGHT
    const val ON_TERTIARY = PhosphorTone.BG_RECESSED
    const val TERTIARY_CONTAINER = PhosphorTone.BG_ELEVATED
    const val ON_TERTIARY_CONTAINER = PhosphorTone.INK_BRIGHT

    const val BACKGROUND = PhosphorTone.BG_CANVAS
    const val ON_BACKGROUND = PhosphorTone.INK_BRIGHT
    const val SURFACE = PhosphorTone.BG_SURFACE
    const val ON_SURFACE = PhosphorTone.INK_BRIGHT
    const val SURFACE_VARIANT = PhosphorTone.BG_ELEVATED
    const val ON_SURFACE_VARIANT = PhosphorTone.INK_PRIMARY
    const val INVERSE_SURFACE = PhosphorTone.INK_BRIGHT
    const val INVERSE_ON_SURFACE = PhosphorTone.BG_RECESSED

    /** `outline` = kontrol/garis aktif (>= 3:1); `outlineVariant` = pemisah dekoratif. */
    const val OUTLINE = PhosphorTone.INK_SECONDARY
    const val OUTLINE_VARIANT = PhosphorTone.BORDER_STRONG

    const val ERROR = PhosphorTone.ERROR
    const val ON_ERROR = PhosphorTone.BG_RECESSED
    const val ERROR_CONTAINER = PhosphorTone.ERROR_WASH
    const val ON_ERROR_CONTAINER = 0xFFDAD6

    const val CONTAINER_LOWEST = PhosphorTone.BG_RECESSED
    const val CONTAINER_LOW = PhosphorTone.BG_CANVAS
    const val CONTAINER = PhosphorTone.BG_SURFACE
    const val CONTAINER_HIGH = PhosphorTone.BG_ELEVATED
    const val CONTAINER_HIGHEST = PhosphorTone.BG_ELEVATED
}

/** Identitas, geometri, dan efek tema Phosphor CRT. Satuan "dp" = piksel per densitas layar. */
internal object PhosphorSpec {
    const val KEY = "phosphor_crt"
    const val LABEL = "Phosphor CRT"
    const val TAGLINE = "Tabung fosfor hijau kalem, scanline halus, aksen amber, panel cekung ala terminal"

    /** Tiga kotak pratinjau pemilih tema: fosfor, amber, permukaan. */
    val SWATCH_ARGB: List<Long> = listOf(0xFF84BCA2, 0xFFC99A63, 0xFF131917)

    /** Nama generik keluarga huruf (angka/layar = mono; sisanya sans). Huruf tidak dibundel (ukuran APK). */
    const val MONO_FAMILY = "monospace"
    const val SANS_FAMILY = "sans-serif"

    /** Bevel cekung (panel/layar): tepi atas-kiri gelap, tepi bawah-kanan terang; sangat tipis agar murah di GPU. */
    const val BEVEL_DEPTH_DP = 1.5f
    const val BEVEL_DARK_RGB = PhosphorTone.BG_RECESSED
    const val BEVEL_DARK_ALPHA = 0.85f
    const val BEVEL_LIGHT_RGB = PhosphorTone.BORDER_STRONG
    const val BEVEL_LIGHT_ALPHA = 0.70f

    /** Jari-jari glow teks pada angka layar (dp); hanya untuk [PhosphorComponent.DISPLAY], tidak pernah untuk daftar. */
    const val GLOW_TEXT_RADIUS_DP = 4f

    /** Permukaan tempat glow boleh digambar di belakang teks (diuji >= 4,5:1). Elevasi tinggi TIDAK termasuk (amber 4,35:1). */
    val GLOW_SURFACES: List<Int> = listOf(PhosphorTone.BG_RECESSED, PhosphorTone.BG_CANVAS, PhosphorTone.BG_SURFACE)
}

/**
 * Katalog primitif panduan (bagian 3) sebagai peran: permukaan, garis, warna isi, radius, dan boleh-tidaknya glow. Fase 2 memetakan
 * peran ini ke Composable; angkanya satu sumber.
 */
internal enum class PhosphorComponent(
    val surfaceRgb: Int,
    val borderRgb: Int,
    val contentRgb: Int,
    val radiusDp: Float,
    val glows: Boolean
) {
    /** `.crt-panel`: kontainer utama (tabung cekung + vignette + scanline). */
    PANEL(PhosphorTone.BG_SURFACE, PhosphorTone.BORDER_SUBTLE, PhosphorTone.INK_PRIMARY, PhosphorTone.RADIUS_MD_DP, false),

    /** `.crt-bar`: header/statusbar dengan garis pembatas terminal. */
    BAR(PhosphorTone.BG_ELEVATED, PhosphorTone.BORDER_STRONG, PhosphorTone.INK_PRIMARY, 0f, false),

    /** `.crt-badge`: label status kotak, mis. [STEREO]. */
    BADGE(PhosphorTone.BG_RECESSED, PhosphorTone.BORDER_STRONG, PhosphorTone.ACCENT_PHOSPHOR, PhosphorTone.RADIUS_SM_DP, false),

    /** `.crt-display`: kotak layar cekung untuk teks/angka ber-glow. */
    DISPLAY(PhosphorTone.BG_RECESSED, PhosphorTone.BORDER_SUBTLE, PhosphorTone.INK_BRIGHT, PhosphorTone.RADIUS_MD_DP, true),

    /** `.crt-btn`: tombol mekanis taktil (`.is-active` = [PhosphorTone.PHOSPHOR_WASH]). */
    BUTTON(PhosphorTone.BG_ELEVATED, PhosphorTone.BORDER_STRONG, PhosphorTone.INK_PRIMARY, PhosphorTone.RADIUS_SM_DP, false),

    /** `.crt-led`: lampu status (isi = warna lampu, lihat [PhosphorStatus]). */
    LED(PhosphorTone.BG_RECESSED, PhosphorTone.BORDER_SUBTLE, PhosphorTone.ACCENT_PHOSPHOR, PhosphorTone.RADIUS_SM_DP, true),

    /** `.crt-slider`: fader (jalur cekung, isi fosfor). */
    SLIDER(PhosphorTone.BG_RECESSED, PhosphorTone.BORDER_STRONG, PhosphorTone.ACCENT_PHOSPHOR, PhosphorTone.RADIUS_SM_DP, false),

    /** `.crt-list`: daftar item interaktif. */
    LIST(PhosphorTone.BG_SURFACE, PhosphorTone.BORDER_SUBTLE, PhosphorTone.INK_PRIMARY, 0f, false)
}

/** Status baterai app -> warna lampu/aksen (makna sama dengan hijau/oranye/merah tema lain, nada fosfor). */
internal enum class PhosphorStatus(val lampRgb: Int) {
    GOOD(PhosphorTone.ACCENT_PHOSPHOR),
    WARN(PhosphorTone.ACCENT_AMBER),
    CRITICAL(PhosphorTone.ERROR);

    companion object {
        /** Lampu padam (non-aktif): dekoratif, tidak pernah dipakai sebagai teks. */
        const val LAMP_OFF_RGB = PhosphorTone.INK_MUTED
    }
}

/**
 * Geometri scanline: SATU tile 1 piksel lebar, tinggi = pitch, diulang vertikal oleh pelukis (fase 2). Baris gelap = baris terakhir
 * tiap pitch selama ketebalan; warna hitam [DARKEN_ALPHA]. Hanya menggelapkan, digambar di belakang konten.
 */
internal object PhosphorScan {
    const val PITCH_DP = 3f
    const val THICKNESS_DP = 1f
    const val DARKEN_ALPHA = 0.20f

    /** "Non-intrusif": rata-rata penggelapan area (ketebalan/pitch x alfa) tidak boleh melewati ini. */
    const val MAX_MEAN_DARKEN = 0.10f
    const val TILE_WIDTH_PX = 1
    const val TILE_BYTES_BUDGET = 1024L
    private const val MIN_PITCH_PX = 2
    private const val BYTES_PER_PIXEL = 4
    private const val OPAQUE_BYTE = 255

    fun pitchPx(density: Float): Int = max(MIN_PITCH_PX, (PITCH_DP * density).roundToInt())

    fun thicknessPx(density: Float): Int = (THICKNESS_DP * density).roundToInt().coerceIn(1, pitchPx(density) - 1)

    /** Mask alfa (0..255) per baris tile: [thicknessPx] baris terakhir = 255, sisanya 0. */
    fun tileRows(density: Float): IntArray {
        val pitch = pitchPx(density)
        val thick = thicknessPx(density)
        return IntArray(pitch) { row -> if (row >= pitch - thick) OPAQUE_BYTE else 0 }
    }

    /** Byte tile ARGB_8888 (lebar [TILE_WIDTH_PX] x tinggi pitch). */
    fun tileBytes(density: Float): Long = pitchPx(density).toLong() * TILE_WIDTH_PX * BYTES_PER_PIXEL

    /** Banyak garis bila digambar satu per satu (cadangan tanpa tile): tinggi/pitch dibulatkan ke atas. */
    fun lineCount(heightPx: Int, density: Float): Int {
        val pitch = pitchPx(density)
        return (heightPx.coerceAtLeast(0) + pitch - 1) / pitch
    }

    /** Rata-rata penggelapan seluruh area oleh scanline (0..1). */
    fun meanDarken(density: Float): Float = DARKEN_ALPHA * thicknessPx(density) / pitchPx(density)
}

/**
 * Vignette tepi kaca: gradien radial hitam dari pusat (jernih) ke sudut (paling gelap). Fraksi 0 = pusat, 1 = sudut (setengah
 * diagonal). Hanya menggelapkan.
 */
internal object PhosphorVignette {
    const val CLEAR_UNTIL = 0.60f
    const val EDGE_ALPHA = 0.32f
    const val MAX_ALPHA = 0.40f

    /** Titik henti (fraksi, alfa hitam): jernih sampai [CLEAR_UNTIL], lalu naik ke [EDGE_ALPHA] di sudut. */
    val STOPS: List<Pair<Float, Float>> = listOf(0f to 0f, CLEAR_UNTIL to 0f, 0.85f to 0.12f, 1f to EDGE_ALPHA)

    fun alphaAt(fraction: Float): Float {
        val f = fraction.coerceIn(0f, 1f)
        for (i in 1 until STOPS.size) {
            val (x1, a1) = STOPS[i]
            if (f <= x1) {
                val (x0, a0) = STOPS[i - 1]
                return if (x1 == x0) a1 else a0 + (a1 - a0) * (f - x0) / (x1 - x0)
            }
        }
        return STOPS.last().second
    }

    /** Fraksi radial titik ([dxPx], [dyPx]) dari pusat kotak [widthPx] x [heightPx]; 0 bila kotak kosong. */
    fun fractionOf(dxPx: Float, dyPx: Float, widthPx: Float, heightPx: Float): Float {
        val halfDiagonal = hypot(widthPx, heightPx) / 2f
        return if (halfDiagonal <= 0f) 0f else (hypot(dxPx, dyPx) / halfDiagonal).coerceAtMost(1f)
    }
}

/**
 * Anggaran keterbacaan Phosphor CRT (murni JVM, diuji di `PhosphorCrtTest`). Kasus terburuk: permukaan netral + glow (hanya di
 * [PhosphorSpec.GLOW_SURFACES]); scanline/vignette hanya menggelapkan sehingga tak perlu dihitung. Batas WCAG AA teks biasa = 4,5:1,
 * komponen UI/ikon = 3:1.
 */
internal object PhosphorReadability {
    const val AA_MIN_CONTRAST = 4.5
    const val UI_MIN_CONTRAST = 3.0
    private const val RGB_MASK = 0x00FFFFFF
    private const val BYTE = 255
    private const val ALPHA_SHIFT = 24

    /** Empat permukaan netral tempat konten bisa jatuh. */
    val NEUTRALS: List<Int> = listOf(
        PhosphorTone.BG_CANVAS, PhosphorTone.BG_SURFACE, PhosphorTone.BG_ELEVATED, PhosphorTone.BG_RECESSED
    )

    /** [glowRgb] pada alfa [PhosphorTone.GLOW_ALPHA] di atas [surfaceRgb] -> warna RGB opak (titik terterang glow). */
    fun glowSurface(glowRgb: Int, surfaceRgb: Int): Int {
        val argb = (glowRgb and RGB_MASK) or ((PhosphorTone.GLOW_ALPHA * BYTE).roundToInt() shl ALPHA_SHIFT)
        return GlassReadability.blend(argb, surfaceRgb)
    }
}

/**
 * Batch 1.0.93 (perbaikan: dekorasi hampa; Phosphor TIDAK memakai mesin relief Klein): spesifikasi dekorasi primitif panduan, murni angka.
 * Pelukis ada di `PhosphorWiring.kt`. Semua dekorasi hanya memakai token panduan ([PhosphorTone]); tanpa ekstrusi, tanpa bayangan Compose,
 * tanpa blur, tanpa animasi.
 *
 *  - [PhosphorFrame]: siku sudut (bracket terminal) + deret skala graticule + grid titik di dalam `.crt-panel`.
 *  - [PhosphorDecor]: deret skala + tiga lampu indikator (`.crt-led`) di tepi atas panel.
 *  - [PhosphorRule]: garis pembatas terminal putus-putus (`.crt-bar`, pemisah daftar, label kelompok).
 *  - [PhosphorBadgeSpec]: label kotak `[ TEKS ]` (`.crt-badge`) berupa dua siku kurung + lampu status.
 *  - [PhosphorButtonSpec]: tombol mekanis (`.crt-btn`): bevel timbul -> ditekan = `.is-active` (wash fosfor, bevel terbalik, lampu menyala).
 *  - [PhosphorScreenSpec]: layar cekung (`.crt-display`) berisi graticule untuk cincin level.
 *  - [PhosphorBackdropSpec]: kanvas = kaca tabung: grid graticule + penggaris tepi + scanline + vignette.
 */
internal object PhosphorFrame {
    /** Siku sudut: lengan [CORNER_ARM_DP], jarak dari tepi [CORNER_INSET_DP], hanya pada panel >= ukuran minimum. */
    const val CORNER_ARM_DP = 8f
    const val CORNER_INSET_DP = 4f
    const val MIN_WIDTH_DP = 80f
    const val MIN_HEIGHT_DP = 48f

    /** Grid titik graticule di dalam panel (INK_MUTED, alfa [GRID_ALPHA]); jarak antar titik dan margin tepi. */
    const val GRID_STEP_DP = 20f
    const val GRID_MARGIN_DP = 12f
    const val GRID_ALPHA = 0.55f
    const val GRID_DOT_DP = 1f

    /** Batas titik grid per panel (panel sangat tinggi tidak boleh menggandakan biaya gambar). */
    const val GRID_MAX_POINTS = 600

    /** Bibir cekung: tepi atas-kiri gelap, bawah-kanan terang ([PhosphorSpec.BEVEL_DEPTH_DP]). */
    const val BORDER_DP = 1f

    fun visible(wDp: Float, hDp: Float): Boolean = wDp >= MIN_WIDTH_DP && hDp >= MIN_HEIGHT_DP

    /** Posisi titik grid sepanjang satu sumbu (dp): mulai [GRID_MARGIN_DP], langkah [GRID_STEP_DP], berhenti di [lengthDp] - margin. */
    fun gridAxis(lengthDp: Float): List<Float> {
        val out = ArrayList<Float>()
        var p = GRID_MARGIN_DP
        while (p <= lengthDp - GRID_MARGIN_DP) {
            out += p
            p += GRID_STEP_DP
        }
        return out
    }

    /** Banyak titik grid panel [wDp] x [hDp] (hasil kali kedua sumbu, dibatasi [GRID_MAX_POINTS] oleh pelukis). */
    fun gridCount(wDp: Float, hDp: Float): Int = gridAxis(wDp).size * gridAxis(hDp).size
}

/** Satu goresan skala (graticule) di tepi atas panel: [xDp] dari kiri wajah, panjang [lengthDp]. */
internal class PhosphorTick(val xDp: Float, val lengthDp: Float)

/** Status lampu indikator kartu. */
internal enum class PhosphorLedState { LIT_PHOSPHOR, LIT_AMBER, OFF }

/** Satu lampu indikator: pusat ([xDp], [yDp]) dari pojok kiri-atas panel. */
internal class PhosphorLed(val xDp: Float, val yDp: Float, val state: PhosphorLedState)

/**
 * Hiasan khas Phosphor per kartu (murni, satuan dp; hanya pada panel >= [MIN_FACE_WIDTH_DP] x [MIN_FACE_HEIGHT_DP]): deret skala di tepi
 * atas + tiga lampu indikator di pojok kanan-atas (status deterministik dari benih kartu). Semua berada di pita y < 12 dp di antara
 * dua siku sudut ([PhosphorFrame]), di atas padding isi kartu.
 */
internal object PhosphorDecor {
    const val MIN_FACE_WIDTH_DP = 160f
    const val MIN_FACE_HEIGHT_DP = 64f
    const val TICK_STEP_DP = 8f
    const val TICK_SHORT_DP = 3f
    const val TICK_LONG_DP = 5f
    const val TICK_LONG_EVERY = 5
    const val TICK_TOP_DP = 5f
    const val TICK_START_DP = 28f
    const val TICK_END_MARGIN_DP = 56f
    const val LED_RADIUS_DP = 2.5f
    const val LED_Y_DP = 8f
    const val LED_FIRST_FROM_END_DP = 22f
    const val LED_GAP_DP = 9f
    const val LED_COUNT = 3
    private const val HASH_A = -862048943
    private const val HASH_B = 461845907
    private const val SHIFT = 15
    private const val BITS_PER_LED = 3
    private const val OFF_BELOW = 3
    private const val PHOSPHOR_BELOW = 6
    private const val MASK = 7

    fun visible(faceWdp: Float, faceHdp: Float): Boolean = faceWdp >= MIN_FACE_WIDTH_DP && faceHdp >= MIN_FACE_HEIGHT_DP

    fun ticks(faceWdp: Float): List<PhosphorTick> {
        val out = ArrayList<PhosphorTick>()
        var x = TICK_START_DP
        var index = 0
        while (x <= faceWdp - TICK_END_MARGIN_DP) {
            out += PhosphorTick(x, if (index % TICK_LONG_EVERY == 0) TICK_LONG_DP else TICK_SHORT_DP)
            x += TICK_STEP_DP
            index++
        }
        return out
    }

    fun leds(seed: Int, faceWdp: Float): List<PhosphorLed> {
        var h = seed * HASH_A
        h = h xor (h ushr SHIFT)
        h *= HASH_B
        h = h xor (h ushr SHIFT)
        return List(LED_COUNT) { i ->
            val v = (h ushr (i * BITS_PER_LED)) and MASK
            val state = when {
                v < OFF_BELOW -> PhosphorLedState.OFF
                v < PHOSPHOR_BELOW -> PhosphorLedState.LIT_PHOSPHOR
                else -> PhosphorLedState.LIT_AMBER
            }
            PhosphorLed(faceWdp - LED_FIRST_FROM_END_DP - LED_GAP_DP * i, LED_Y_DP, state)
        }
    }
}

/** Garis pembatas terminal putus-putus (INK_MUTED): panjang garis [DASH_DP], celah [GAP_DP], tebal [THICKNESS_DP]. */
internal object PhosphorRule {
    const val DASH_DP = 4f
    const val GAP_DP = 3f
    const val THICKNESS_DP = 1f

    /** Awal tiap garis (dp) sepanjang [lengthDp]; garis terakhir dipotong pelukis di [lengthDp]. */
    fun dashStarts(lengthDp: Float): List<Float> {
        val out = ArrayList<Float>()
        var x = 0f
        while (x < lengthDp) {
            out += x
            x += DASH_DP + GAP_DP
        }
        return out
    }
}

/** `.crt-badge`: label kotak `[ TEKS ]`; dua siku kurung (lengan [ARM_DP], tebal [STROKE_DP]) + lampu status [LED_DP] di depan teks. */
internal object PhosphorBadgeSpec {
    const val ARM_DP = 3f
    const val STROKE_DP = 1f
    const val LED_DP = 5f
    const val PAD_H_DP = 6f
    const val PAD_V_DP = 2f

    /** Teks lencana selalu huruf besar (gaya label terminal). */
    fun label(text: String): String = text.uppercase()
}

/** `.crt-btn`: tombol mekanis. Diam = bevel timbul (atas-kiri terang, bawah-kanan gelap); ditekan = `.is-active`. */
internal object PhosphorButtonSpec {
    const val MIN_HEIGHT_DP = 40f
    const val PRESS_SHIFT_DP = 1f
    const val BEVEL_DP = 1.5f
    const val LED_DP = 5f
    const val PAD_H_DP = 12f
    const val DISABLED_ALPHA = 0.40f
}

/** `.crt-display`: layar cekung berisi graticule (salib tengah + tik tepi) di belakang cincin level. */
internal object PhosphorScreenSpec {
    const val CROSS_ALPHA = 0.60f
    const val EDGE_TICK_DP = 4f
    const val EDGE_TICK_STEP_DP = 16f
}

/** Kanvas layar: grid graticule penuh (garis INK_MUTED, alfa [GRID_ALPHA]) + penggaris tik di tepi kiri/kanan. */
internal object PhosphorBackdropSpec {
    const val GRID_DP = 48f
    const val GRID_ALPHA = 0.28f
    const val RULER_STEP_DP = 12f
    const val RULER_SHORT_DP = 4f
    const val RULER_LONG_DP = 8f
    const val RULER_LONG_EVERY = 4
    const val RULER_ALPHA = 0.60f

    /** Posisi garis grid sepanjang satu sumbu (dp), mulai 0, langkah [GRID_DP]. */
    fun gridLines(lengthDp: Float): List<Float> {
        val out = ArrayList<Float>()
        var p = 0f
        while (p <= lengthDp) {
            out += p
            p += GRID_DP
        }
        return out
    }
}

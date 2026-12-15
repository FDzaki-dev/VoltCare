package com.voltcare.app.ui.theme

import kotlin.math.max
import kotlin.math.min

/**
 * Batch 1.0.81 (mesin kedalaman BERSAMA, FASE 1/2 = fondasi): terjemahan Kotlin murni dari `Modular_3D_Relief_Engine_Spec` (Dark Mode
 * Anti-Camouflage, agnostik tema). Berkas ini MURNI (tanpa Compose/`android.graphics`; hanya RGB `Int`, dp `Float`, dan daftar) supaya seluruh
 * matematika kedalaman diuji di JVM (`ReliefEngineTest`) dan bisa dipakai tema mana pun. Tema cukup mengisi [ReliefAccent] (tiga slot aksen)
 * dan, bila ingin tangga luminansi sendiri, memeriksanya lewat [ReliefLadder.isValid]; rumus kedalaman tidak ikut berubah.
 *
 * Tiga pilar anti-kamufase: (1) tangga luminansi 3 tingkat cekung < kanvas < timbul dengan selisih >= [ReliefSpec.MIN_LADDER_STEP_PERCENT]
 * lightness; (2) cahaya pahat tunggal 45 derajat dari KIRI-ATAS tanpa blur (bevel terang atas-kiri, dinding padat kanan-bawah);
 * (3) garis kunci tepi [ReliefTone.RIM_SEPARATOR] di ujung ekstrusi (+Z) dan di bibir bawah-kanan cekungan (-Z).
 *
 * Enam primitif: lempeng timbul ([ReliefTier.SLAB]) dan versi aksen ([ReliefTier.ACCENT_SLAB]); cekungan ([ReliefRecessSpec]);
 * tombol taktil ([ReliefTier.PUSH] + [ReliefPush]); alur pahat (`ReliefSpec.GROOVE_*`); tipografi dua sumbu ([ReliefTypography]).
 * Pelukis `DrawScope` memakai berkas ini lewat tema (Klein: `KleinRelief.kt`); tema lain cukup memberi [ReliefAccent] di fase 2.
 */
internal object ReliefTone {
    // [A] Tangga luminansi netral gelap (bisa di-override tema, lihat [ReliefLadder]).
    const val CAVITY_DEEP = 0x050608 // bayangan terdalam (-Z inner shadow, sisi gelap bevel timbul)
    const val RECESSED_BG = 0x0C0E12 // permukaan dasar cekung (-Z)
    const val CANVAS_BG = 0x14171F // kanvas latar utama (0Z)
    const val RAISED_BG = 0x1D222D // permukaan objek timbul (+Z)

    // [B] Garis pemisah dan bibir cahaya anti-tersamarkan.
    const val BEVEL_LIGHT = 0x3C4454 // bibir cahaya atas-kiri objek timbul
    const val RIM_SEPARATOR = 0x2C3340 // garis kunci ujung ekstrusi dan bibir cekung bawah-kanan
    const val EXTRUDE_WALL = 0x080A0E // dinding ketebalan ekstrusi padat

    /** Bayangan -1 px tipografi pahat (lebih pekat dari [CAVITY_DEEP]). */
    const val ETCH_SHADOW = 0x020304

    // [C] Slot aksen bawaan spesifikasi (tema menggantinya dengan [ReliefAccent] sendiri).
    const val ACCENT = 0x3B82F6
    const val ACCENT_WALL = 0x1D4ED8
    const val ACCENT_RIM = 0x93C5FD
}

/**
 * Fondasi netral satu tema (Batch 1.0.85, identitas tema FASE 1/2): tangga luminansi + garis pemisah yang sebelumnya konstanta bersama [ReliefTone].
 * Rumus kedalaman tetap SATU ([ReliefTier]); tema hanya memberi rona sendiri pada tangga yang sama: [cavity] < [recessed] < [canvas] < [raised]
 * (diperiksa [ReliefLadder.isValid]), [raisedHigh] = dialog/menu, [bevelLight] = bibir cahaya atas-kiri, [rim] = garis kunci ujung ekstrusi/bibir cekung,
 * [wall] = dinding ekstrusi netral, [etchShadow] = bayangan tipografi pahat. [ReliefFoundations.KLEIN] = nilai [ReliefTone] (bawaan semua pemanggil lama).
 */
internal class ReliefFoundation(
    val cavity: Int,
    val recessed: Int,
    val canvas: Int,
    val raised: Int,
    val raisedHigh: Int,
    val bevelLight: Int,
    val rim: Int,
    val wall: Int,
    val etchShadow: Int
)

/** Fondasi bawaan: [KLEIN] = konstanta [ReliefTone] (dipisah dari kelasnya agar bukan pola singleton bagi SpotBugs). */
internal object ReliefFoundations {
    val KLEIN = ReliefFoundation(
        ReliefTone.CAVITY_DEEP, ReliefTone.RECESSED_BG, ReliefTone.CANVAS_BG, ReliefTone.RAISED_BG, ReliefText.SURFACE_HIGH,
        ReliefTone.BEVEL_LIGHT, ReliefTone.RIM_SEPARATOR, ReliefTone.EXTRUDE_WALL, ReliefTone.ETCH_SHADOW
    )
}

/** Tiga slot aksen tema (RGB opak): [accent] warna utama, [wall] dinding ekstrusi/bayangan dalam, [rim] bibir pantulan cahaya. */
internal class ReliefAccent(val accent: Int, val wall: Int, val rim: Int)

internal object ReliefAccents {
    /** Slot aksen bawaan spesifikasi (biru); dipakai tes dan tema yang belum punya aksen sendiri. */
    val DEFAULT = ReliefAccent(ReliefTone.ACCENT, ReliefTone.ACCENT_WALL, ReliefTone.ACCENT_RIM)
}

/** Dimensi seluruh primitif (dp kecuali dinyatakan lain). Satu sumber untuk pelukis dan tes; nilai = angka CSS spesifikasi (1 px = 1 dp). */
internal object ReliefSpec {
    /** Bevel lempeng timbul: terang atas-kiri, gelap bawah-kanan. */
    const val BEVEL_LIT_DP = 1.5f
    const val BEVEL_DARK_DP = 2f

    /** Garis kunci luar ujung ekstrusi (lapis terjauh). */
    const val RIM_LOCK_DP = 1f

    /** Tebal total ekstrusi: lempeng = 4 dinding + 1 kunci; lempeng aksen = 3 dinding aksen + 1 kunci; tombol = 2 dinding + 1 kunci. */
    const val SLAB_EXTRUDE_DP = 5f
    const val ACCENT_SLAB_EXTRUDE_DP = 4f
    const val PUSH_EXTRUDE_DP = 3f

    /** Cekungan: bayangan dalam (inset) + border gelap atas-kiri + bibir bawah-kanan. Cekungan aksen memakai border gelap lebih tebal. */
    const val RECESS_INSET_DP = 5f
    const val RECESS_BORDER_DARK_DP = 2f
    const val ACCENT_RECESS_BORDER_DARK_DP = 2.5f
    const val RECESS_BORDER_RIM_DP = 1.5f

    /** Tombol taktil ditekan: bergeser sejauh ekstrusinya (rata dengan permukaan) lalu berubah cekung dengan inset 3 dp. */
    const val PRESS_TRAVEL_DP = 3f
    const val PUSH_INSET_DP = 3f

    /** Alur pahat (divider/jalur): sisi atas gelap 2 dp + bibir bawah terang 1 dp. */
    const val GROOVE_HEIGHT_DP = 2f
    const val GROOVE_RIM_DP = 1f

    /** Tipografi: tumpukan padat 1 dp [aksen] + 2 dp [CAVITY_DEEP] (timbul); highlight/bayangan 1 dp (pahat). */
    const val TEXT_SHADOW_NEAR_DP = 1f
    const val TEXT_SHADOW_FAR_DP = 2f

    /** Selisih minimum lightness (poin persen HSL) antara dua anak tangga luminansi bersebelahan (spesifikasi bagian 5). */
    const val MIN_LADDER_STEP_PERCENT = 4f
}

/** Satu lapis dinding ekstrusi: tergeser [offsetDp] ke kanan-bawah, berwarna [rgb]. Daftar disusun dari yang TERJAUH ke terdekat. */
internal class ReliefBand(val offsetDp: Float, val rgb: Int)

/** Bingkai lempeng (digambar DI ATAS isi): bevel terang atas-kiri ([litRgb], [litDp]) dan gelap bawah-kanan ([darkRgb], [darkDp]). */
internal class ReliefFrame(val litRgb: Int, val litDp: Float, val darkRgb: Int, val darkDp: Float)

/**
 * Jenis benda timbul (+Z). Ekstrusi = tumpukan bayangan padat 1 dp tanpa blur; karena semua lapis dinding sewarna, tumpukan itu SAMA dengan
 * satu sapuan sejauh ketebalan dinding, jadi cukup dua lapis [ReliefBand]: garis kunci [ReliefTone.RIM_SEPARATOR] di ujung terjauh lalu dinding.
 *  - [SLAB]: kartu/kontainer/panel utama; dinding [ReliefTone.EXTRUDE_WALL] (4 dp) + kunci 1 dp = 5 dp; bingkai netral.
 *  - [ACCENT_SLAB]: sorotan; dinding aksen (3 dp) + kunci netral 1 dp = 4 dp; bingkai aksen (bibir [ReliefAccent.rim], dinding [ReliefAccent.wall]).
 *  - [PUSH]: tombol/tab/badan navbar; dinding netral 2 dp + kunci 1 dp = 3 dp; saat ditekan lihat [ReliefPush].
 *  - [ACCENT_PUSH]: tombol aksi berwarna aksen; dinding aksen 2 dp + kunci netral 1 dp = 3 dp (= [ReliefSpec.PRESS_TRAVEL_DP]); bingkai aksen.
 */
internal enum class ReliefTier(val extrudeDp: Float, val accentWalls: Boolean) {
    SLAB(ReliefSpec.SLAB_EXTRUDE_DP, false),
    ACCENT_SLAB(ReliefSpec.ACCENT_SLAB_EXTRUDE_DP, true),
    PUSH(ReliefSpec.PUSH_EXTRUDE_DP, false),
    ACCENT_PUSH(ReliefSpec.PUSH_EXTRUDE_DP, true);

    /** Lapis ekstrusi jauh -> dekat; offset terjauh = [extrudeDp] (kunci), lapis dinding berhenti 1 dp sebelumnya. Fondasi bawaan = Klein. */
    fun bands(accent: ReliefAccent): List<ReliefBand> = bands(accent, ReliefFoundations.KLEIN)

    /** Sama dengan [bands] tetapi garis kunci dan dinding netral diambil dari [foundation] tema (Batch 1.0.85). */
    fun bands(accent: ReliefAccent, foundation: ReliefFoundation): List<ReliefBand> {
        val wall = if (accentWalls) accent.wall else foundation.wall
        return listOf(
            ReliefBand(extrudeDp, foundation.rim),
            ReliefBand(extrudeDp - ReliefSpec.RIM_LOCK_DP, wall)
        )
    }

    fun frame(accent: ReliefAccent): ReliefFrame = frame(accent, ReliefFoundations.KLEIN)

    fun frame(accent: ReliefAccent, foundation: ReliefFoundation): ReliefFrame =
        if (accentWalls) {
            ReliefFrame(accent.rim, ReliefSpec.BEVEL_LIT_DP, accent.wall, ReliefSpec.BEVEL_DARK_DP)
        } else {
            ReliefFrame(foundation.bevelLight, ReliefSpec.BEVEL_LIT_DP, foundation.cavity, ReliefSpec.BEVEL_DARK_DP)
        }
}

/**
 * Kaset cekung (-Z): sisi atas+kiri gelap setebal [darkDp] (border + inset), bibir bawah+kanan [rimRgb] setebal [rimDp]. Gambar dasar cekung
 * (netral [ReliefTone.RECESSED_BG] atau aksen) diisi dulu oleh pemanggil; ukuran spesifikasi ini untuk wadah besar, ornamen kecil boleh lebih tipis.
 */
internal class ReliefRecess(val darkRgb: Int, val darkDp: Float, val rimRgb: Int, val rimDp: Float)

internal object ReliefRecessSpec {
    /** Cekungan netral: border gelap 2 dp + inset 5 dp [ReliefTone.CAVITY_DEEP]; bibir [ReliefTone.RIM_SEPARATOR] 1,5 dp. */
    fun neutral(): ReliefRecess = ReliefRecess(
        ReliefTone.CAVITY_DEEP,
        ReliefSpec.RECESS_BORDER_DARK_DP + ReliefSpec.RECESS_INSET_DP,
        ReliefTone.RIM_SEPARATOR,
        ReliefSpec.RECESS_BORDER_RIM_DP
    )

    /** Cekungan aksen: border dinding aksen 2,5 dp + inset 5 dp; bibir pantulan aksen 1,5 dp (dasar = [ReliefAccent.accent]). */
    fun accent(accent: ReliefAccent): ReliefRecess = ReliefRecess(
        accent.wall,
        ReliefSpec.ACCENT_RECESS_BORDER_DARK_DP + ReliefSpec.RECESS_INSET_DP,
        accent.rim,
        ReliefSpec.RECESS_BORDER_RIM_DP
    )
}

/** Keadaan tombol taktil: geser [translateDp], ekstrusi tersisa [extrudeDp], inset dalam [insetDp] (> 0 = cekung). */
internal class ReliefPushState(val translateDp: Float, val extrudeDp: Float, val insetDp: Float) {
    val recessed: Boolean get() = insetDp > 0f

    /** Tebal sisi atas-kiri gelap saat cekung = border [ReliefSpec.RECESS_BORDER_DARK_DP] + inset; 0 saat timbul. */
    val darkEdgeDp: Float get() = if (recessed) ReliefSpec.RECESS_BORDER_DARK_DP + insetDp else 0f
}

internal object ReliefPush {
    /** Diam = timbul (+Z, ekstrusi [ReliefSpec.PUSH_EXTRUDE_DP]); ditekan = masuk sejauh ekstrusi dan cekung (-Z). */
    fun state(pressed: Boolean): ReliefPushState =
        if (pressed) {
            ReliefPushState(ReliefSpec.PRESS_TRAVEL_DP, 0f, ReliefSpec.PUSH_INSET_DP)
        } else {
            ReliefPushState(0f, ReliefSpec.PUSH_EXTRUDE_DP, 0f)
        }
}

/** Satu lapis bayangan teks padat (tanpa blur): geser ([dxDp], [dyDp]) berwarna [rgb]. */
internal class ReliefShadow(val dxDp: Float, val dyDp: Float, val rgb: Int)

/** Gaya teks relief: [textRgb] null = pakai warna teks pemanggil; [shadows] urut dari yang terdekat. */
internal class ReliefTextStyle(val textRgb: Int?, val shadows: List<ReliefShadow>)

/**
 * Tipografi dua sumbu. Teks pahat (cekung) sengaja nyaris selevel wadahnya = ornamen/label dekoratif, BUKAN teks informasi
 * (kontras WCAG tidak berlaku; isi penting memakai warna teks tema).
 */
internal object ReliefTypography {
    fun extruded(accent: ReliefAccent): ReliefTextStyle = ReliefTextStyle(
        null,
        listOf(
            ReliefShadow(ReliefSpec.TEXT_SHADOW_NEAR_DP, ReliefSpec.TEXT_SHADOW_NEAR_DP, accent.wall),
            ReliefShadow(ReliefSpec.TEXT_SHADOW_FAR_DP, ReliefSpec.TEXT_SHADOW_FAR_DP, ReliefTone.CAVITY_DEEP)
        )
    )

    fun etched(): ReliefTextStyle = ReliefTextStyle(
        ReliefTone.CAVITY_DEEP,
        listOf(
            ReliefShadow(ReliefSpec.TEXT_SHADOW_NEAR_DP, ReliefSpec.TEXT_SHADOW_NEAR_DP, ReliefTone.BEVEL_LIGHT),
            ReliefShadow(-ReliefSpec.TEXT_SHADOW_NEAR_DP, -ReliefSpec.TEXT_SHADOW_NEAR_DP, ReliefTone.ETCH_SHADOW)
        )
    )
}

/** Pemeriksa tangga luminansi (lightness HSL, poin persen 0-100). */
internal object ReliefLadder {
    private const val RED_SHIFT = 16
    private const val GREEN_SHIFT = 8
    private const val BYTE = 0xFF
    private const val BYTE_MAX = 255f
    private const val PERCENT = 100f
    private const val HALF = 2f

    /** Lightness HSL = (maks + min) / 2 kanal, dalam persen. */
    fun lightness(rgb: Int): Float {
        val r = (rgb shr RED_SHIFT) and BYTE
        val g = (rgb shr GREEN_SHIFT) and BYTE
        val b = rgb and BYTE
        return (max(r, max(g, b)) + min(r, min(g, b))) / HALF / BYTE_MAX * PERCENT
    }

    /** Selisih lightness [upperRgb] - [lowerRgb] (poin persen). */
    fun step(lowerRgb: Int, upperRgb: Int): Float = lightness(upperRgb) - lightness(lowerRgb)

    /** Tangga sah: rongga terdalam < cekung < kanvas < timbul, dan dua langkah cekung->kanvas->timbul masing-masing >= batas minimum. */
    fun isValid(cavityRgb: Int, recessedRgb: Int, canvasRgb: Int, raisedRgb: Int): Boolean =
        lightness(cavityRgb) < lightness(recessedRgb) &&
            step(recessedRgb, canvasRgb) >= ReliefSpec.MIN_LADDER_STEP_PERCENT &&
            step(canvasRgb, raisedRgb) >= ReliefSpec.MIN_LADDER_STEP_PERCENT

    /** Rentang lightness anjuran spesifikasi bagian 1: cekung 4-6%, kanvas 9-12%, timbul 14-18%. */
    fun inSpecBands(recessedRgb: Int, canvasRgb: Int, raisedRgb: Int): Boolean =
        lightness(recessedRgb) in RECESSED_BAND &&
            lightness(canvasRgb) in CANVAS_BAND &&
            lightness(raisedRgb) in RAISED_BAND

    private val RECESSED_BAND = 4f..6f
    private val CANVAS_BAND = 9f..12f
    private val RAISED_BAND = 14f..18f
}

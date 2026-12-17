package com.voltcare.app.ui.theme

import kotlin.math.min

/**
 * Batch 1.0.98 (tema Phosphor CRT dipasang ulang ke mesin kedalaman 3D BERSAMA, FASE 1/2 = adaptor murni, BELUM tersambung ke UI).
 * Mesin kedalaman (`ReliefEngine.kt`) bersifat AGNOSTIK: dipakai bersama, bukan milik satu tema. Karena itu Phosphor memakainya LANGSUNG lewat
 * adaptor sendiri di berkas ini, memakai tipe mesin saja ([ReliefAccent], [ReliefFoundation], [ReliefTier], [ReliefRecess], [ReliefPush]); berkas
 * ini TIDAK memakai adaptor/enum/keluarga tema lain dan tidak mengubahnya. Dekorasi Phosphor (`PhosphorCrt.kt`: graticule, siku, deret skala,
 * lampu, scanline, vignette) tetap LAPISAN TERPISAH yang digambar sendiri di atas permukaan mesin (fase 2); tidak ada ornamen atau motif bawaan.
 *
 * Berkas MURNI (RGB `Int`, dp `Float`, daftar; tanpa Compose/`android.graphics`) agar anggaran kontras dan geometri diuji di JVM
 * (`PhosphorDepthTest`). Tangga netral berona fosfor ([PhosphorTone]); token latar panduan ([PhosphorTone.BG_RECESSED] dst.) terlalu rapat untuk
 * tangga anti-kamufase mesin (selisih lightness >= [ReliefSpec.MIN_LADDER_STEP_PERCENT] = 4 poin; token panduan hanya 1,8 / 3,5 / 3,1), sehingga
 * kanvas jalur mesin sedikit lebih terang dari kanvas panduan 1.0.93 (keputusan sadar; dinilai visual user di fase 2). Teks memakai tinta fosfor
 * ([PhosphorTone.INK_BRIGHT]/[PhosphorTone.INK_PRIMARY]); anggarannya diuji.
 */
internal object PhosphorDepth {
    /**
     * Dinding ekstrusi netral (Batch 1.0.100, keluhan user: efek depth tak terlihat, tersamarkan latar gelap). Kanvas layar sebenarnya = token panduan
     * [PhosphorTone.BG_CANVAS] (lightness ~5%), jadi dinding lama `070C0A` (~4%) hanya 1,02:1 darinya = kamufase. Dinding kini LEBIH TERANG dari kanvas
     * dan wajah panel (kontras >= 1,4 vs kanvas, >= 1,3 vs wajah), tetapi tetap lebih redup dari garis kunci [PhosphorTone.BORDER_STRONG] di ujung
     * ekstrusi dan dipisahkan dari wajah oleh sisi gelap bingkai (`cavity`), sehingga terbaca sebagai papan tebal: kanvas | kunci | dinding | sisi gelap | wajah.
     */
    const val WALL_RGB = 0x22352D

    /** Tiga slot aksen mesin: blok hijau fosfor gelap, dinding ekstrusi aksen, bibir pantul = fosfor panduan. */
    val ACCENT = ReliefAccent(accent = 0x2C5A45, wall = 0x1B3A2D, rim = PhosphorTone.ACCENT_PHOSPHOR)

    /** Tangga netral berona fosfor: rongga < cekung < kanvas < timbul (langkah >= 4 poin), garis kunci = garis kuat panduan. */
    val FOUNDATION = ReliefFoundation(
        cavity = 0x030504, recessed = 0x0A100D, canvas = 0x15201B, raised = 0x1F2F28, raisedHigh = 0x273A32,
        bevelLight = 0x4F6B5E, rim = PhosphorTone.BORDER_STRONG, wall = WALL_RGB, etchShadow = 0x020403
    )

    /** Cekungan netral dari fondasi Phosphor: border gelap + inset [ReliefSpec], bibir bawah-kanan = garis kunci fondasi. */
    fun recess(): ReliefRecess = ReliefRecess(
        FOUNDATION.cavity,
        ReliefSpec.RECESS_BORDER_DARK_DP + ReliefSpec.RECESS_INSET_DP,
        FOUNDATION.rim,
        ReliefSpec.RECESS_BORDER_RIM_DP
    )

    /** Cekungan aksen (dasar = [ACCENT]`.accent`): langsung dari mesin. */
    fun accentRecess(): ReliefRecess = ReliefRecessSpec.accent(ACCENT)
}

/**
 * Jenis permukaan Phosphor = pemetaan tipis ke [ReliefTier] mesin: [PANEL] kartu/kontainer, [HERO] kartu sorotan, [NAV] badan navbar/tab,
 * [ACTION] tombol aksi berwarna aksen. Lapis ekstrusi dan bingkai dihitung mesin dengan fondasi + aksen Phosphor.
 */
internal enum class PhosphorDepthTier(val relief: ReliefTier) {
    PANEL(ReliefTier.SLAB),
    HERO(ReliefTier.ACCENT_SLAB),
    NAV(ReliefTier.PUSH),
    ACTION(ReliefTier.ACCENT_PUSH);

    fun bands(): List<ReliefBand> = relief.bands(PhosphorDepth.ACCENT, PhosphorDepth.FOUNDATION)

    fun frame(): ReliefFrame = relief.frame(PhosphorDepth.ACCENT, PhosphorDepth.FOUNDATION)
}

/** Dimensi bentuk panel Phosphor (dp). Panel terminal nyaris persegi: SATU potongan 45 derajat kecil di kiri-atas. */
internal object PhosphorDepthSpec {
    const val PANEL_SNIP_DP = 4f

    /** Potongan dijepit maksimal pecahan ini dari sisi terpendek agar bentuk tak pernah berbalik pada kotak kecil. */
    const val MAX_SNIP_FRACTION = 0.4f
}

/** Titik 2D murni milik adaptor Phosphor (tanpa tipe Compose) supaya geometri bisa diuji di JVM. */
internal class PhosphorPt(val x: Float, val y: Float)

/** Poligon panel Phosphor: urutan searah jarum jam dari titik atas potongan; [rtl] = cermin horizontal. Kotak tak sah -> daftar kosong. */
internal object PhosphorPanelGeometry {
    fun polygon(w: Float, h: Float, unit: Float, rtl: Boolean): List<PhosphorPt> {
        if (w <= 0f || h <= 0f || unit <= 0f) return emptyList()
        val cut = min(PhosphorDepthSpec.PANEL_SNIP_DP * unit, min(w, h) * PhosphorDepthSpec.MAX_SNIP_FRACTION)
        val points = listOf(PhosphorPt(cut, 0f), PhosphorPt(w, 0f), PhosphorPt(w, h), PhosphorPt(0f, h), PhosphorPt(0f, cut))
        return if (rtl) points.map { PhosphorPt(w - it.x, it.y) } else points
    }
}

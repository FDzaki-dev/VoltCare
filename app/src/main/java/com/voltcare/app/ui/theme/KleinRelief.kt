package com.voltcare.app.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Batch 1.0.78 (tema Neo-Brutalist Klein, FASE 2/2 = wiring): relief GANDA panduan v4, murni vektor datar (tanpa blur/shader/bitmap/
 * gradien/bayangan lunak). Tiga lapis: (1) geometri MURNI (sapuan ekstrusi, pemisah bevel terang/gelap, lubang bekisting, ornamen
 * bervariasi per kartu, tata letak latar) yang diuji JVM di `KleinThemeTest`; (2) pembangun [Path] yang dibuat sekali per ukuran
 * (`drawWithCache` di `KleinWiring.kt`); (3) pelukis `DrawScope` yang hanya memutar ulang perintah gambar per frame.
 *
 * Cahaya pahat tunggal dari KIRI-ATAS (panduan 4.A): relief timbul (+Z) = sisi atas/kiri terang, dinding ekstrusi padat di kanan-bawah;
 * relief cekung (-Z) = dinding atas/kiri gelap pekat, bibir bawah/kanan menangkap rim light tipis.
 */
internal object KleinPolygons {
    /** Luas bertanda (rumus tali sepatu); positif = searah jarum jam di layar (sumbu y ke bawah). */
    fun signedArea(points: List<KleinPt>): Float {
        var sum = 0f
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            sum += a.x * b.y - b.x * a.y
        }
        return sum / 2f
    }

    /** Orientasi positif (searah jarum jam) supaya gabungan banyak poligon di satu [Path] NonZero = union (tanpa lubang). */
    fun positive(points: List<KleinPt>): List<KleinPt> = if (signedArea(points) < 0f) points.reversed() else points
}

internal class KleinBevelEdges(val lit: List<KleinLine>, val dark: List<KleinLine>)

internal object KleinBevel {
    /**
     * Pisahkan sisi poligon menjadi menghadap cahaya (kiri-atas, terang) dan membelakangi (kanan-bawah, gelap) lewat normal luar.
     * Sisi yang tegak lurus arah cahaya (diagonal kanan-atas/kiri-bawah) dihitung terang. Orientasi poligon diperhitungkan.
     */
    fun split(points: List<KleinPt>): KleinBevelEdges {
        val sign = if (KleinPolygons.signedArea(points) >= 0f) 1f else -1f
        val lit = ArrayList<KleinLine>()
        val dark = ArrayList<KleinLine>()
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            val facing = sign * ((b.x - a.x) - (b.y - a.y))
            if (facing >= 0f) lit += KleinLine(a, b) else dark += KleinLine(a, b)
        }
        return KleinBevelEdges(lit, dark)
    }
}

internal object KleinExtrusion {
    /**
     * Poligon hasil sapuan [points] sepanjang (t, t) ke kanan-bawah = salinan tergeser + satu jajar genjang per sisi (persis
     * tumpukan bayangan padat 1 px per langkah ala CSS, tanpa celah). Semua berorientasi positif. t <= 0 atau < 3 titik -> kosong.
     */
    fun sweep(points: List<KleinPt>, t: Float): List<List<KleinPt>> {
        if (points.size < 3 || t <= 0f) return emptyList()
        val out = ArrayList<List<KleinPt>>(points.size + 1)
        out += KleinPolygons.positive(points.map { KleinPt(it.x + t, it.y + t) })
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            out += KleinPolygons.positive(listOf(a, b, KleinPt(b.x + t, b.y + t), KleinPt(a.x + t, a.y + t)))
        }
        return out
    }
}

/** Banyak poligon -> satu [Path] (tiap poligon subpath tertutup; aturan isi NonZero bawaan). */
internal fun kleinPolygonsPath(polygons: List<List<KleinPt>>): Path {
    val path = Path()
    for (polygon in polygons) {
        polygon.forEachIndexed { index, p -> if (index == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
        path.close()
    }
    return path
}

private fun kleinSegmentsPath(lines: List<KleinLine>): Path {
    val path = Path()
    for (line in lines) {
        path.moveTo(line.a.x, line.a.y)
        path.lineTo(line.b.x, line.b.y)
    }
    return path
}

/**
 * Jenis lempeng Klein = adaptor tipis ke mesin kedalaman bersama ([ReliefTier], `ReliefEngine.kt`) dengan slot aksen Klein
 * ([KleinPalette.Accent]); ukuran, warna dinding, dan bingkai semuanya ditentukan mesin (Batch 1.0.81, spesifikasi relief bersama).
 * PLAIN = lempeng timbul netral (4 dp dinding + 1 dp kunci = 5); HERO = kartu sorotan/lempeng aksen (3 dp dinding Klein + 1 kunci = 4; bingkai
 * Klein-rim terang atas-kiri + Klein-wall gelap bawah-kanan); NAV = badan navbar (tombol taktil diam: 2 dp + 1 = 3); SHARD = pecahan ultramarine
 * (lempeng aksen); BUTTON = tombol dorong aksi (tombol taktil aksen: 2 dp dinding Klein + 1 kunci = 3, sama dengan jarak tekan). Dinding netral = `#080A0E`,
 * garis kunci luar = `#2C3340`.
 */
internal enum class KleinSlabTier(val relief: ReliefTier) {
    PLAIN(ReliefTier.SLAB),
    HERO(ReliefTier.ACCENT_SLAB),
    NAV(ReliefTier.PUSH),
    SHARD(ReliefTier.ACCENT_SLAB),
    BUTTON(ReliefTier.ACCENT_PUSH);

    val extrudeDp: Float get() = relief.extrudeDp
    val bands: List<ReliefBand> get() = bandsFor(KleinPalette.Accent)
    val frame: ReliefFrame get() = frameFor(KleinPalette.Accent)
    val accentFrame: Boolean get() = relief.accentWalls

    /**
     * Lapis ekstrusi dan bingkai untuk slot aksen tema relief APA PUN (Batch 1.0.84); [bands]/[frame] = slot Klein. [foundation] (Batch 1.0.85) memberi
     * garis kunci, dinding, dan bibir netral milik tema; bawaan = fondasi Klein.
     */
    fun bandsFor(accent: ReliefAccent, foundation: ReliefFoundation = ReliefFoundations.KLEIN): List<ReliefBand> =
        relief.bands(accent, foundation)

    fun frameFor(accent: ReliefAccent, foundation: ReliefFoundation = ReliefFoundations.KLEIN): ReliefFrame =
        relief.frame(accent, foundation)
}

/** Cat lempeng: sapuan ekstrusi per lapis (jauh -> dekat), isi wajah, garis bevel terang/gelap, dan warna/tebal bingkai. Dibangun sekali per ukuran. */
internal class KleinSlabPaint(
    val bands: List<KleinFill>,
    val face: KleinFill,
    val bevelLit: Path,
    val bevelDark: Path,
    val frame: ReliefFrame
)

internal fun kleinSlabPaint(
    points: List<KleinPt>,
    tier: KleinSlabTier,
    faceColor: Color,
    unit: Float,
    accent: ReliefAccent = KleinPalette.Accent,
    foundation: ReliefFoundation = ReliefFoundations.KLEIN
): KleinSlabPaint {
    val bands = tier.bandsFor(accent, foundation).map {
        KleinFill(kleinPolygonsPath(KleinExtrusion.sweep(points, it.offsetDp * unit)), KleinTone.color(it.rgb))
    }
    val edges = KleinBevel.split(points)
    return KleinSlabPaint(
        bands,
        KleinFill(kleinPolygonPath(points), faceColor),
        kleinSegmentsPath(edges.lit),
        kleinSegmentsPath(edges.dark),
        tier.frameFor(accent, foundation)
    )
}

/** Dinding ekstrusi (jauh -> dekat) lalu isi wajah lempeng. */
internal fun DrawScope.drawKleinSlabBack(paint: KleinSlabPaint) {
    for (band in paint.bands) drawPath(band.path, band.color)
    drawPath(paint.face.path, paint.face.color)
}

/**
 * Bingkai di ATAS isi, ukuran dan warna dari [ReliefFrame] tingkatnya: bevel terang atas-kiri 1,5 dp + gelap bawah-kanan 2 dp (netral
 * `#3C4454` / `#050608`, atau aksen: bibir Klein-rim / dinding Klein-wall); separuh dalam garis (klip wajah).
 */
internal fun DrawScope.drawKleinSlabFrame(paint: KleinSlabPaint, unit: Float) {
    val frame = paint.frame
    clipPath(paint.face.path) {
        drawPath(paint.bevelLit, KleinTone.color(frame.litRgb), style = Stroke(width = frame.litDp * unit * 2f))
        drawPath(paint.bevelDark, KleinTone.color(frame.darkRgb), style = Stroke(width = frame.darkDp * unit * 2f))
    }
}

/**
 * Wajah tombol dorong yang DITEKAN (-Z, [ReliefPushState.recessed]): dasar aksen + sisi atas-kiri gelap (dinding aksen, border + inset) + bibir bawah-kanan
 * terang (bibir aksen); tanpa ekstrusi. Bingkai tingkatnya dibalik terhadap keadaan diam. Pemanggil menggeser kanvas sejauh [ReliefPushState.translateDp].
 */
internal fun DrawScope.drawKleinPressedFace(paint: KleinSlabPaint, unit: Float, state: ReliefPushState) {
    val frame = paint.frame
    drawPath(paint.face.path, paint.face.color)
    clipPath(paint.face.path) {
        drawPath(paint.bevelLit, KleinTone.color(frame.darkRgb), style = Stroke(width = state.darkEdgeDp * unit * 2f))
        drawPath(paint.bevelDark, KleinTone.color(frame.litRgb), style = Stroke(width = ReliefSpec.RECESS_BORDER_RIM_DP * unit * 2f))
    }
}

/** Pecahan ultramarine = lempeng aksen: ekstrusi + wajah Klein + bingkai aksen (bibir Klein-rim kiri-atas, dinding Klein-wall kanan-bawah; bukan putih). */
internal fun DrawScope.drawKleinShard(paint: KleinSlabPaint, unit: Float) {
    drawKleinSlabBack(paint)
    drawKleinSlabFrame(paint, unit)
}

private fun DrawScope.fillRect(color: Color, left: Float, top: Float, width: Float, height: Float) {
    drawRect(color, Offset(left, top), Size(width, height))
}

/** Kaset cekung (-Z): dasar, bayangan dalam gelap atas+kiri setebal [darkPx], bibir rim light bawah+kanan setebal [rimPx]. */
internal fun DrawScope.drawKleinRecess(r: KleinRect, base: Color, dark: Color, rim: Color, darkPx: Float, rimPx: Float) {
    fillRect(base, r.left, r.top, r.width, r.height)
    fillRect(dark, r.left, r.top, r.width, darkPx)
    fillRect(dark, r.left, r.top, darkPx, r.height)
    fillRect(rim, r.left, r.bottom - rimPx, r.width, rimPx)
    fillRect(rim, r.right - rimPx, r.top, rimPx, r.height)
}

/**
 * Sumur aktif navbar = cekungan aksen mesin bersama ([ReliefRecessSpec.accent]: dasar aksen, border dinding aksen 2,5 dp + inset 5 dp, bibir aksen 1,5 dp)
 * di dalam badan bar yang menyisakan ekstrusi. [family] = keluarga warna tema relief aktif (bawaan Klein; Batch 1.0.84).
 */
internal fun DrawScope.drawKleinNavWell(
    left: Float,
    right: Float,
    insetY: Float,
    unit: Float,
    family: ReliefFamily = ReliefFamilies.KLEIN
) {
    val e = KleinSpec.NAV_EXTRUDE_DP * unit
    val top = insetY
    val bottom = size.height - e - insetY
    if (right - left <= 0f || bottom <= top) return
    val recess = ReliefRecessSpec.accent(family.accent)
    drawKleinRecess(
        KleinRect(left, top, right, bottom),
        KleinTone.color(family.accent.accent), KleinTone.color(recess.darkRgb), KleinTone.color(recess.rimRgb),
        recess.darkDp * unit, recess.rimDp * unit
    )
}

/** Lubang bekisting 6 dp di empat sudut lempeng (panduan 4.C.3); semua siluet keluarga menjaga keempat lubang di dalam wajah (diuji). */
internal object KleinTies {
    fun rects(faceW: Float, faceH: Float, unit: Float): List<KleinRect> {
        if (faceW < KleinSpec.TIE_MIN_WIDTH_DP * unit || faceH < KleinSpec.TIE_MIN_HEIGHT_DP * unit) return emptyList()
        val s = KleinSpec.TIE_HOLE_DP * unit
        val i = KleinSpec.TIE_HOLE_INSET_DP * unit
        val topLeftY = KleinSpec.CARD_BITE_DEPTH_DP * unit + i
        return listOf(
            KleinRect(i, topLeftY, i + s, topLeftY + s),
            KleinRect(faceW - i - s, i, faceW - i, i + s),
            KleinRect(i, faceH - i - s, i + s, faceH - i),
            KleinRect(faceW - i - s, faceH - i - s, faceW - i, faceH - i)
        )
    }
}

internal fun DrawScope.drawKleinTies(rects: List<KleinRect>, unit: Float, family: ReliefFamily = ReliefFamilies.KLEIN) {
    val lip = KleinTone.color(family.foundation.rim)
    val hole = KleinTone.color(family.foundation.cavity)
    for (r in rects) {
        fillRect(lip, r.left + unit, r.top + unit, r.width, r.height)
        fillRect(hole, r.left, r.top, r.width, r.height)
    }
}

/** Angka tujuh-segmen untuk ukiran stensil (panduan 4.C.2): murni geometri persegi. */
internal object KleinSegments {
    private val MASKS = intArrayOf(63, 6, 91, 79, 102, 109, 125, 7, 127, 111)
    private const val SEG_A = 1
    private const val SEG_B = 2
    private const val SEG_C = 4
    private const val SEG_D = 8
    private const val SEG_E = 16
    private const val SEG_F = 32
    private const val SEG_G = 64

    fun digitRects(digit: Int, x: Float, y: Float, w: Float, h: Float, t: Float): List<KleinRect> {
        val mask = MASKS[digit.coerceIn(0, MASKS.size - 1)]
        val mid = y + h / 2f
        val half = t / 2f
        val out = ArrayList<KleinRect>(7)
        if (mask and SEG_A != 0) out += KleinRect(x, y, x + w, y + t)
        if (mask and SEG_B != 0) out += KleinRect(x + w - t, y, x + w, mid + half)
        if (mask and SEG_C != 0) out += KleinRect(x + w - t, mid - half, x + w, y + h)
        if (mask and SEG_D != 0) out += KleinRect(x, y + h - t, x + w, y + h)
        if (mask and SEG_E != 0) out += KleinRect(x, mid - half, x + t, y + h)
        if (mask and SEG_F != 0) out += KleinRect(x, y, x + t, mid + half)
        if (mask and SEG_G != 0) out += KleinRect(x, mid - half, x + w, mid + half)
        return out
    }

    /** Segmen semua angka pada [text] (karakter non-angka dilewati) di dalam [rect]; tiap angka selebar rata. */
    fun textRects(text: String, rect: KleinRect, gap: Float, t: Float): List<KleinRect> {
        val digits = text.filter { it in '0'..'9' }
        if (digits.isEmpty()) return emptyList()
        val n = digits.length
        val dw = (rect.width - gap * (n - 1)) / n
        val out = ArrayList<KleinRect>()
        digits.forEachIndexed { index, ch ->
            out += digitRects(ch - '0', rect.left + index * (dw + gap), rect.top, dw, rect.height, t)
        }
        return out
    }
}

/**
 * Sepuluh jenis ornamen kartu (ukuran dp; GROOVE selebar lempeng). [minFaceHeightDp] = tinggi wajah minimum agar muat dengan margin.
 * [exclusive] (Batch 1.0.87) = jenis KHAS satu tema: tak pernah dipilih pemilih bawaan (`allowed == null`, perilaku Klein lama) dan hanya
 * muncul bila himpunan tema ([kleinMarkKinds]) mengizinkannya. Nama tiga jenis khas = nama `ReliefOrnament` yang sama.
 */
internal enum class KleinMarkKind(
    val widthDp: Float,
    val heightDp: Float,
    val minFaceHeightDp: Float,
    val exclusive: Boolean = false
) {
    COFFER(64f, 40f, 64f),
    MONOLITH(64f, 44f, 72f),
    WELL(72f, 72f, 96f),
    SPARKLE(44f, 44f, 72f),
    HALFTONE(60f, 36f, 64f),
    ETCH(48f, 28f, 64f),
    GROOVE(0f, 6f, 72f),
    DECO_FAN(56f, 34f, 64f, exclusive = true),
    FACET_GEM(40f, 40f, 72f, exclusive = true),
    RIVET_PLATE(52f, 30f, 64f, exclusive = true)
}

/** Satu ornamen pada wajah lempeng: [rect] dalam px relatif pojok kiri-atas wajah; [variant] = bit acak untuk detail (titik lenyap, angka). */
internal class KleinMark(val kind: KleinMarkKind, val rect: KleinRect, val variant: Int)

internal enum class KleinCorner { TOP_END, BOTTOM_END, BOTTOM_START, TOP_START }

/**
 * Pemilih variasi per kartu (pola `CosmicVariety`): 0-[KleinSpec.MAX_MARKS_PER_CARD] ornamen, deterministik dari benih posisi
 * komposisi kartu, sehingga bentuk/pojok/ukuran berbeda antarkartu dan stabil saat scroll. Ornamen kedua = bentuk lain di pojok
 * diagonal-lawan dan dibuang bila bertabrakan; GROOVE (alur selebar lempeng) selalu tunggal. Semua ornamen di DALAM wajah.
 */
internal object KleinVariety {
    const val MIN_FACE_WIDTH_DP = 200f
    const val MIN_FACE_HEIGHT_DP = 64f
    const val INSET_X_MIN_DP = 14f
    const val INSET_X_SPAN_DP = 24f
    const val INSET_Y_MIN_DP = 12f
    const val INSET_Y_SPAN_DP = 16f
    const val MARGIN_DP = 8f
    const val GROOVE_INSET_DP = 22f
    const val GAP_DP = 8f

    private const val NONE_CUTOFF = 0.15f
    private const val ONE_CUTOFF = 0.80f
    private const val TOP_END_CUT = 0.30f
    private const val BOTTOM_END_CUT = 0.65f
    private const val BOTTOM_START_CUT = 0.85f
    private const val MIX_A = -862048943
    private const val MIX_B = 461845907
    private const val MIX_C = -2048144789
    private const val SHIFT_A = 15
    private const val SHIFT_B = 13
    private const val VARIANT_RANGE = 0xFFFF
    private const val GROOVE_Y_MIN = 0.74f
    private const val GROOVE_Y_SPAN = 0.12f
    private const val GROOVE_TOP_DP = 30f
    private const val GROOVE_BOTTOM_DP = 22f

    fun mix(seed: Int): Int {
        var h = seed * MIX_A
        h = h xor (h ushr SHIFT_A)
        h *= MIX_B
        h = h xor (h ushr SHIFT_B)
        h *= MIX_C
        return h xor (h ushr SHIFT_A)
    }

    private fun cornerFor(roll: Float): KleinCorner = when {
        roll < TOP_END_CUT -> KleinCorner.TOP_END
        roll < BOTTOM_END_CUT -> KleinCorner.BOTTOM_END
        roll < BOTTOM_START_CUT -> KleinCorner.BOTTOM_START
        else -> KleinCorner.TOP_START
    }

    private fun opposite(c: KleinCorner): KleinCorner = when (c) {
        KleinCorner.TOP_END -> KleinCorner.BOTTOM_START
        KleinCorner.BOTTOM_END -> KleinCorner.TOP_START
        KleinCorner.BOTTOM_START -> KleinCorner.TOP_END
        KleinCorner.TOP_START -> KleinCorner.BOTTOM_END
    }

    private fun clampTo(v: Float, lo: Float, hi: Float): Float = if (hi < lo) lo else v.coerceIn(lo, hi)

    private fun fits(kind: KleinMarkKind, w: Float, h: Float, d: Float): Boolean =
        h >= kind.minFaceHeightDp * d && (kind != KleinMarkKind.WELL || KleinSpec.showsWell(w, h, d))

    private fun place(kind: KleinMarkKind, corner: KleinCorner, rnd: Random, w: Float, h: Float, d: Float): KleinMark {
        val variant = rnd.nextInt(VARIANT_RANGE)
        val margin = MARGIN_DP * d
        val mh = kind.heightDp * d
        if (kind == KleinMarkKind.GROOVE) {
            val inset = GROOVE_INSET_DP * d
            val y = clampTo(h * (GROOVE_Y_MIN + GROOVE_Y_SPAN * rnd.nextFloat()), GROOVE_TOP_DP * d, h - GROOVE_BOTTOM_DP * d - mh)
            return KleinMark(kind, KleinRect(inset, y, w - inset, y + mh), variant)
        }
        val mw = kind.widthDp * d
        val ix = (INSET_X_MIN_DP + INSET_X_SPAN_DP * rnd.nextFloat()) * d
        val iy = (INSET_Y_MIN_DP + INSET_Y_SPAN_DP * rnd.nextFloat()) * d
        val atEnd = corner == KleinCorner.TOP_END || corner == KleinCorner.BOTTOM_END
        val atTop = corner == KleinCorner.TOP_END || corner == KleinCorner.TOP_START
        val x = clampTo(if (atEnd) w - ix - mw else ix, margin, w - mw - margin)
        val y = clampTo(if (atTop) iy else h - iy - mh, margin, h - mh - margin)
        return KleinMark(kind, KleinRect(x, y, x + mw, y + mh), variant)
    }

    fun overlaps(a: KleinRect, b: KleinRect, gap: Float): Boolean =
        a.left < b.right + gap && b.left < a.right + gap && a.top < b.bottom + gap && b.top < a.bottom + gap

    /**
     * Pilih ornamen untuk wajah [faceW] x [faceH] (px) pada [density]. Wajah sempit/pendek -> kosong. [allowed] (Batch 1.0.86) membatasi jenis ke
     * himpunan ornamen tema; null = tujuh jenis bersama (Klein, perilaku lama persis; jenis khas tema tak ikut).
     */
    fun pick(seed: Int, faceW: Float, faceH: Float, density: Float, allowed: Set<KleinMarkKind>? = null): List<KleinMark> {
        if (faceW < MIN_FACE_WIDTH_DP * density || faceH < MIN_FACE_HEIGHT_DP * density) return emptyList()
        val eligible = KleinMarkKind.entries.filter { (allowed?.contains(it) ?: !it.exclusive) && fits(it, faceW, faceH, density) }
        if (eligible.isEmpty()) return emptyList()
        val rnd = Random(mix(seed))
        val roll = rnd.nextFloat()
        val wanted = if (roll < NONE_CUTOFF) 0 else if (roll < ONE_CUTOFF) 1 else KleinSpec.MAX_MARKS_PER_CARD
        if (wanted == 0) return emptyList()
        val first = eligible[rnd.nextInt(eligible.size)]
        val firstCorner = cornerFor(rnd.nextFloat())
        val out = ArrayList<KleinMark>(KleinSpec.MAX_MARKS_PER_CARD)
        out += place(first, firstCorner, rnd, faceW, faceH, density)
        if (wanted == KleinSpec.MAX_MARKS_PER_CARD && first != KleinMarkKind.GROOVE) {
            val others = eligible.filter { it != first && it != KleinMarkKind.GROOVE }
            if (others.isNotEmpty()) {
                val second = place(others[rnd.nextInt(others.size)], opposite(firstCorner), rnd, faceW, faceH, density)
                if (!overlaps(out[0].rect, second.rect, GAP_DP * density)) out += second
            }
        }
        return out
    }
}

/** Himpunan jenis ornamen untuk [family]; null bila hanya tujuh jenis bersama (Klein: pemilih lama persis). */
internal fun kleinMarkKinds(family: ReliefFamily): Set<KleinMarkKind>? =
    if (family.ornaments == ReliefOrnament.SHARED) null else family.ornaments.mapTo(HashSet()) { KleinMarkKind.valueOf(it.name) }

private val ETCH_TEXTS = listOf("26", "38", "03", "07", "14")

private fun hatchPath(r: KleinRect, step: Float): Path {
    val path = Path()
    var k = 0f
    while (k < r.width + r.height) {
        path.moveTo(r.left + k, r.bottom)
        path.lineTo(r.left + k - r.height, r.top)
        k += step
    }
    return path
}

private fun halftonePoints(r: KleinRect, unit: Float): List<Offset> {
    val spacing = 6f * unit
    val rows = 6
    val out = ArrayList<Offset>()
    for (row in 0 until rows) {
        for (col in 0 until 10 - row) out += Offset(r.left + (col + 0.5f) * spacing, r.top + (row + 0.5f) * spacing)
    }
    return out
}

/** Bangun pelukis satu ornamen (semua [Path]/titik dihitung SEKARANG, sekali per ukuran; lambda hanya memutar ulang gambar). */
internal fun kleinMarkPainter(
    mark: KleinMark,
    unit: Float,
    family: ReliefFamily = ReliefFamilies.KLEIN
): DrawScope.() -> Unit = when (mark.kind) {
    KleinMarkKind.COFFER -> cofferPainter(mark.rect, unit, family)
    KleinMarkKind.MONOLITH -> monolithPainter(mark.rect, unit, family)
    KleinMarkKind.WELL -> wellPainter(mark, unit, family)
    KleinMarkKind.SPARKLE -> sparklePainter(mark.rect, unit, family)
    KleinMarkKind.HALFTONE -> halftonePainter(mark.rect, unit, family)
    KleinMarkKind.ETCH -> etchPainter(mark, unit, family)
    KleinMarkKind.GROOVE -> groovePainter(mark.rect, unit, family)
    KleinMarkKind.DECO_FAN -> decoFanPainter(mark.rect, unit, family)
    KleinMarkKind.FACET_GEM -> facetGemPainter(mark.rect, unit, family)
    KleinMarkKind.RIVET_PLATE -> rivetPlatePainter(mark.rect, unit, family)
}

private fun cofferPainter(r: KleinRect, unit: Float, family: ReliefFamily): DrawScope.() -> Unit {
    val hatch = hatchPath(r, 6f * unit)
    val f = family.foundation
    val rim = KleinTone.color(f.rim)
    val void = KleinTone.color(f.cavity)
    val base = KleinTone.color(f.recessed)
    val line = rim.copy(alpha = 0.7f)
    val draw: DrawScope.() -> Unit = {
        fillRect(base, r.left, r.top, r.width, r.height)
        clipRect(r.left, r.top, r.right, r.bottom) { drawPath(hatch, line, style = Stroke(width = unit)) }
        drawKleinRecess(
            r, Color.Transparent, void, rim,
            ReliefSpec.RECESS_INSET_DP * unit, ReliefSpec.RECESS_BORDER_RIM_DP * unit
        )
    }
    return draw
}

private fun monolithPainter(r: KleinRect, unit: Float, family: ReliefFamily): DrawScope.() -> Unit {
    val base = KleinTone.color(family.accent.accent)
    val inset = KleinTone.color(family.inset)
    val rim = KleinTone.color(family.accent.rim)
    val wall = KleinTone.color(family.accent.wall)
    val block = KleinTone.color(family.foundation.raised)
    val blockEdge = KleinTone.color(family.foundation.bevelLight)
    val bx = r.left + r.width * 0.38f
    val by = r.top + r.height * 0.30f
    val bw = r.width * 0.34f
    val bh = r.height * 0.34f
    val lift = 3f * unit
    val draw: DrawScope.() -> Unit = {
        drawKleinRecess(r, base, inset, rim, 6f * unit, 1.5f * unit)
        fillRect(wall, bx + lift, by + lift, bw, bh)
        fillRect(block, bx, by, bw, bh)
        drawRect(blockEdge, Offset(bx, by), Size(bw, bh), style = Stroke(width = unit))
    }
    return draw
}

private fun wellPainter(mark: KleinMark, unit: Float, family: ReliefFamily): DrawScope.() -> Unit {
    val r = mark.rect
    val vx = r.left + r.width * (0.30f + 0.40f * ((mark.variant and 0xFF) / 255f))
    val vy = r.top + r.height * (0.30f + 0.40f * (((mark.variant shr 8) and 0xFF) / 255f))
    val paint = KleinWellGeometry.build(
        r, vx, vy, KleinSpec.CARD_WELL_STEPS, KleinSpec.WELL_FALLOFF, KleinSpec.WELL_DIVISIONS
    ).toPaint(family.wellRamp)
    val line = KleinTone.color(family.accent.rim).copy(alpha = 0.6f)
    val draw: DrawScope.() -> Unit = { drawKleinWell(paint, line, unit * KleinSpec.HAIRLINE_DP) }
    return draw
}

private fun sparklePainter(r: KleinRect, unit: Float, family: ReliefFamily): DrawScope.() -> Unit {
    val lip = KleinTone.color(family.foundation.rim)
    val void = KleinTone.color(family.foundation.cavity)
    val cx = (r.left + r.right) / 2f
    val cy = (r.top + r.bottom) / 2f
    val radius = min(r.width, r.height) / 2f
    val rimStar = KleinMarks.sparkle(cx + 1.5f * unit, cy + 1.5f * unit, radius)
    val star = KleinMarks.sparkle(cx, cy, radius)
    val draw: DrawScope.() -> Unit = {
        drawKleinSparkle(rimStar, lip)
        drawKleinSparkle(star, void)
    }
    return draw
}

private fun halftonePainter(r: KleinRect, unit: Float, family: ReliefFamily): DrawScope.() -> Unit {
    val points = halftonePoints(r, unit)
    val color = KleinTone.color(family.accent.wall)
    val draw: DrawScope.() -> Unit = {
        drawPoints(points, PointMode.Points, color, strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
    }
    return draw
}

private fun etchPainter(mark: KleinMark, unit: Float, family: ReliefFamily): DrawScope.() -> Unit {
    val text = ETCH_TEXTS[mark.variant % ETCH_TEXTS.size]
    val glyphs = KleinSegments.textRects(text, mark.rect, 6f * unit, 3.5f * unit)
    val rim = KleinTone.color(family.accent.rim)
    val dark = KleinTone.color(family.etchDark)
    val face = KleinTone.color(family.etch)
    val draw: DrawScope.() -> Unit = {
        for (g in glyphs) fillRect(rim, g.left + unit, g.top + unit, g.width, g.height)
        for (g in glyphs) fillRect(dark, g.left - unit, g.top - unit, g.width, g.height)
        for (g in glyphs) fillRect(face, g.left, g.top, g.width, g.height)
    }
    return draw
}

private fun groovePainter(r: KleinRect, unit: Float, family: ReliefFamily): DrawScope.() -> Unit {
    val groove = ReliefSpec.GROOVE_HEIGHT_DP * unit
    val lip = ReliefSpec.GROOVE_RIM_DP * unit
    val void = KleinTone.color(family.foundation.cavity)
    val rim = KleinTone.color(family.foundation.rim)
    val draw: DrawScope.() -> Unit = {
        fillRect(void, r.left, r.top, r.width, groove)
        fillRect(rim, r.left, r.top + groove, r.width, lip)
    }
    return draw
}

private const val FAN_RAYS = 9
private const val FAN_START = 0.06
private const val FAN_SPAN = 0.88
private const val FAN_INNER_FRACTION = 0.28f

/** Kipas art-deco (Burgundy): sembilan sinar dari pusat dasar + garis dasar; ([dx], [dy]) = geser untuk lapisan bibir terang/bayangan gelap. */
private fun fanPath(r: KleinRect, unit: Float, dx: Float, dy: Float): Path {
    val path = Path()
    val cx = (r.left + r.right) / 2f + dx
    val baseY = r.bottom - 3f * unit + dy
    val outer = min(r.width / 2f - 2f * unit, r.height - 5f * unit)
    val inner = outer * FAN_INNER_FRACTION
    for (i in 0 until FAN_RAYS) {
        val a = PI * (FAN_START + FAN_SPAN * i / (FAN_RAYS - 1))
        val ca = cos(a).toFloat()
        val sa = sin(a).toFloat()
        path.moveTo(cx + ca * inner, baseY - sa * inner)
        path.lineTo(cx + ca * outer, baseY - sa * outer)
    }
    path.moveTo(r.left + dx, baseY)
    path.lineTo(r.right + dx, baseY)
    return path
}

private fun decoFanPainter(r: KleinRect, unit: Float, family: ReliefFamily): DrawScope.() -> Unit {
    val lit = fanPath(r, unit, unit, unit)
    val dark = fanPath(r, unit, -unit, -unit)
    val face = fanPath(r, unit, 0f, 0f)
    val rim = KleinTone.color(family.accent.rim)
    val shade = KleinTone.color(family.etchDark)
    val top = KleinTone.color(family.etch)
    val stroke = Stroke(width = 1.6f * unit)
    val draw: DrawScope.() -> Unit = {
        drawPath(lit, rim, style = stroke)
        drawPath(dark, shade, style = stroke)
        drawPath(face, top, style = stroke)
    }
    return draw
}

private const val GEM_TABLE_INSET = 0.26f
private const val GEM_GIRDLE = 0.34f
private const val GEM_FACET_X = 0.36f

/** Garis luar permata (meja datar, ikat pinggang, ujung paviliun); ([dx], [dy]) = geser lapisan. */
private fun gemOutline(r: KleinRect, dx: Float, dy: Float): Path {
    val girdleY = r.top + r.height * GEM_GIRDLE
    val path = Path()
    path.moveTo(r.left + r.width * GEM_TABLE_INSET + dx, r.top + dy)
    path.lineTo(r.right - r.width * GEM_TABLE_INSET + dx, r.top + dy)
    path.lineTo(r.right + dx, girdleY + dy)
    path.lineTo((r.left + r.right) / 2f + dx, r.bottom + dy)
    path.lineTo(r.left + dx, girdleY + dy)
    path.close()
    return path
}

/** Sisi permata: ikat pinggang, dua sisi mahkota, dua sisi paviliun. */
private fun gemFacets(r: KleinRect, dx: Float, dy: Float): Path {
    val girdleY = r.top + r.height * GEM_GIRDLE
    val cx = (r.left + r.right) / 2f
    val p1x = r.left + r.width * GEM_FACET_X
    val p2x = r.right - r.width * GEM_FACET_X
    val path = Path()
    path.moveTo(r.left + dx, girdleY + dy)
    path.lineTo(r.right + dx, girdleY + dy)
    path.moveTo(r.left + r.width * GEM_TABLE_INSET + dx, r.top + dy)
    path.lineTo(p1x + dx, girdleY + dy)
    path.moveTo(r.right - r.width * GEM_TABLE_INSET + dx, r.top + dy)
    path.lineTo(p2x + dx, girdleY + dy)
    path.moveTo(p1x + dx, girdleY + dy)
    path.lineTo(cx + dx, r.bottom + dy)
    path.moveTo(p2x + dx, girdleY + dy)
    path.lineTo(cx + dx, r.bottom + dy)
    return path
}

private fun facetGemPainter(r: KleinRect, unit: Float, family: ReliefFamily): DrawScope.() -> Unit {
    val body = gemOutline(r, 0f, 0f)
    val lit = gemFacets(r, unit, unit)
    val dark = gemFacets(r, -unit, -unit)
    val face = gemFacets(r, 0f, 0f)
    val fill = KleinTone.color(family.inset)
    val edge = KleinTone.color(family.accent.rim)
    val rim = KleinTone.color(family.foundation.rim)
    val shade = KleinTone.color(family.etchDark)
    val glint = KleinTone.color(family.secondary).copy(alpha = 0.45f)
    val stroke = Stroke(width = 1.4f * unit)
    val draw: DrawScope.() -> Unit = {
        drawPath(body, fill)
        drawPath(lit, rim, style = stroke)
        drawPath(dark, shade, style = stroke)
        drawPath(face, glint, style = stroke)
        drawPath(body, edge, style = stroke)
    }
    return draw
}

private fun rivetPlatePainter(r: KleinRect, unit: Float, family: ReliefFamily): DrawScope.() -> Unit {
    val f = family.foundation
    val base = KleinTone.color(f.recessed)
    val void = KleinTone.color(f.cavity)
    val rim = KleinTone.color(f.rim)
    val head = KleinTone.color(f.raisedHigh)
    val glint = KleinTone.color(f.bevelLight)
    val pad = 6f * unit
    val heads = listOf(
        Offset(r.left + pad, r.top + pad), Offset(r.right - pad, r.top + pad),
        Offset(r.left + pad, r.bottom - pad), Offset(r.right - pad, r.bottom - pad)
    )
    val shadows = heads.map { Offset(it.x + unit, it.y + unit) }
    val glints = heads.map { Offset(it.x - 0.8f * unit, it.y - 0.8f * unit) }
    val slotLeft = r.left + pad * 2.2f
    val slotWidth = r.width - pad * 4.4f
    val slotY = (r.top + r.bottom) / 2f
    val draw: DrawScope.() -> Unit = {
        drawKleinRecess(r, base, void, rim, 4f * unit, 1.5f * unit)
        drawPoints(shadows, PointMode.Points, void, strokeWidth = 6f * unit, cap = StrokeCap.Round)
        drawPoints(heads, PointMode.Points, head, strokeWidth = 5f * unit, cap = StrokeCap.Round)
        drawPoints(glints, PointMode.Points, glint, strokeWidth = 1.8f * unit, cap = StrokeCap.Round)
        fillRect(void, slotLeft, slotY - unit, slotWidth, 2f * unit)
        fillRect(rim, slotLeft, slotY + unit, slotWidth, unit)
    }
    return draw
}

/**
 * Tata letak latar (murni): kanvas basalt datar (50%) + SATU jendela sumur kawat titik-lenyap asimetris di zona atas (panel cekung
 * berbibir rim di tepi bawah), pecahan ultramarine di talang tepi, tanda silang grid, bintik berpasir. Sumur TIDAK menutup seluruh layar
 * (v5: kanvas [ReliefTone.CANVAS_BG] harus tampak agar bayangan [ReliefTone.CAVITY_DEEP] punya ruang kontras).
 */
internal object KleinBackdropGeometry {
    const val WELL_HEIGHT_FRACTION = 0.42f
    const val VANISH_X = 0.70f
    const val VANISH_Y = 0.40f
    const val GRID_DP = 96f
    const val GRID_ORIGIN_DP = 28f
    const val CROSS_ARM_DP = 4f
    const val SPECK_AREA_DP2 = 150f
    const val SPECK_MAX = 4000
    const val SPECK_SEED = 2611

    /** Tata letak latar tiap keluarga (Batch 1.0.86); bawaan = Klein (nilai konstanta di atas, dikunci tes). */
    fun wellRect(w: Float, h: Float, layout: ReliefBackdropLayout = ReliefFamilies.KLEIN.backdrop): KleinRect =
        KleinRect(0f, 0f, w, h * layout.wellHeightFraction)

    fun well(w: Float, h: Float, layout: ReliefBackdropLayout = ReliefFamilies.KLEIN.backdrop): KleinWell {
        val rect = wellRect(w, h, layout)
        return KleinWellGeometry.build(
            rect, w * layout.vanishX, rect.height * layout.vanishY,
            KleinSpec.WELL_STEPS, KleinSpec.WELL_FALLOFF, KleinSpec.WELL_DIVISIONS
        )
    }

    fun shards(w: Float, h: Float, layout: ReliefBackdropLayout = ReliefFamilies.KLEIN.backdrop): List<List<KleinPt>> =
        layout.shards.map { shard -> shard.map { KleinPt(it.first * w, it.second * h) } }

    fun crosses(w: Float, h: Float, unit: Float, layout: ReliefBackdropLayout = ReliefFamilies.KLEIN.backdrop): List<KleinLine> {
        val out = ArrayList<KleinLine>()
        if (w <= 0f || h <= 0f) return out
        val arm = CROSS_ARM_DP * unit
        val step = layout.gridDp * unit
        var gy = GRID_ORIGIN_DP * unit
        while (gy < h) {
            var gx = GRID_ORIGIN_DP * unit
            while (gx < w) {
                out += KleinLine(KleinPt(gx - arm, gy), KleinPt(gx + arm, gy))
                out += KleinLine(KleinPt(gx, gy - arm), KleinPt(gx, gy + arm))
                gx += step
            }
            gy += step
        }
        return out
    }

    fun specks(w: Float, h: Float, unit: Float): List<KleinPt> {
        if (w <= 0f || h <= 0f || unit <= 0f) return emptyList()
        val count = ((w / unit) * (h / unit) / SPECK_AREA_DP2).toInt().coerceIn(0, SPECK_MAX)
        val rnd = Random(SPECK_SEED)
        return List(count) { KleinPt(rnd.nextFloat() * w, rnd.nextFloat() * h) }
    }
}

/**
 * Hasil motif latar satu tema (Batch 1.0.87), semuanya px layar: [lines] ruas garis, [dots] titik bulat (paku), [rings] pusat cincin
 * berjari-jari [ringRadius]. Datar dan tipis; digambar satu kali rekam bersama latar.
 */
internal class KleinMotif(
    val lines: List<KleinLine>,
    val dots: List<KleinPt>,
    val rings: List<KleinPt>,
    val ringRadius: Float
)

/**
 * Geometri MURNI motif latar khas tiap tema relief ([ReliefMotif]); diuji JVM. Dua zona: TALANG (garis vertikal di x = [GUTTER_DP] dari tepi
 * kiri/kanan, lebih sempit dari bantalan layar 16 dp sehingga tak pernah di bawah teks) dan PUSAT SEL kisi latar (sel selebar `gridDp`
 * tema, selang-seling seperti papan catur agar tak menumpuk dengan tanda silang di simpul kisi).
 */
internal object ReliefMotifGeometry {
    const val GUTTER_DP = 8f
    const val CHEVRON_PERIOD_DP = 16f
    const val CHEVRON_AMPLITUDE_DP = 3.5f
    const val TRUSS_PERIOD_DP = 20f
    const val TRUSS_AMPLITUDE_DP = 3f
    const val RULER_STEP_DP = 8f
    const val RULER_SHORT_DP = 4f
    const val RULER_LONG_DP = 8f
    const val RULER_LONG_EVERY = 5
    const val RULER_EDGE_DP = 2f
    const val BOLT_STEP_DP = 48f
    const val BOLT_FIRST_DP = 24f
    const val RING_RADIUS_DP = 5f
    const val RING_TICK_DP = 8f
    const val DIAMOND_ARM_DP = 5f
    const val HEX_RADIUS_DP = 6f
    /**
     * Alpha motif. Warna motif = bayangan pahat tema ([ReliefFoundation.etchShadow], gelap): motif hanya MENGGELAPKAN kanvas/dinding sumur
     * (tampak seperti alur pahatan), sehingga kontras teks terang di atasnya tidak pernah turun (dikunci `ReliefThemesTest`). Warna terang
     * dicoba dan ditolak: pada dinding sumur Emerald alpha 0,05 saja sudah menurunkan teks redup di bawah 4,5:1.
     */
    const val ALPHA = 0.7f
    private const val HEX_SIDES = 6
    private const val HALF = 0.5f

    private val EMPTY = KleinMotif(emptyList(), emptyList(), emptyList(), 0f)

    fun build(motif: ReliefMotif, w: Float, h: Float, unit: Float, layout: ReliefBackdropLayout): KleinMotif {
        if (w <= 0f || h <= 0f || unit <= 0f) return EMPTY
        return when (motif) {
            ReliefMotif.REGISTRATION -> registration(w, h, unit, layout)
            ReliefMotif.CHEVRON_SPINE -> chevronSpine(w, h, unit, layout)
            ReliefMotif.FACET_CHAIN -> facetChain(w, h, unit, layout)
            ReliefMotif.RULER_BOLT -> rulerBolt(w, h, unit)
            ReliefMotif.NONE -> EMPTY
        }
    }

    /** Pusat sel kisi latar; [checker] = hanya sel ber-(kolom+baris) genap. */
    fun cellCenters(w: Float, h: Float, unit: Float, layout: ReliefBackdropLayout, checker: Boolean): List<KleinPt> {
        val step = layout.gridDp * unit
        val out = ArrayList<KleinPt>()
        if (w <= 0f || h <= 0f || step <= 0f) return out
        val origin = KleinBackdropGeometry.GRID_ORIGIN_DP * unit
        var iy = 0
        var gy = origin + step * HALF
        while (gy < h) {
            var ix = 0
            var gx = origin + step * HALF
            while (gx < w) {
                if (!checker || (ix + iy) % 2 == 0) out += KleinPt(gx, gy)
                gx += step
                ix++
            }
            gy += step
            iy++
        }
        return out
    }

    private fun registration(w: Float, h: Float, unit: Float, layout: ReliefBackdropLayout): KleinMotif {
        val centers = cellCenters(w, h, unit, layout, checker = true)
        val tick = RING_TICK_DP * unit
        val lines = ArrayList<KleinLine>(centers.size * 2)
        for (c in centers) {
            lines += KleinLine(KleinPt(c.x - tick, c.y), KleinPt(c.x + tick, c.y))
            lines += KleinLine(KleinPt(c.x, c.y - tick), KleinPt(c.x, c.y + tick))
        }
        return KleinMotif(lines, emptyList(), centers, RING_RADIUS_DP * unit)
    }

    private fun zigzag(x: Float, h: Float, period: Float, amplitude: Float, out: MutableList<KleinLine>) {
        var y = 0f
        var side = -1f
        var prev = KleinPt(x + side * amplitude, y)
        while (y < h) {
            y += period * HALF
            side = -side
            val next = KleinPt(x + side * amplitude, y)
            out += KleinLine(prev, next)
            prev = next
        }
    }

    private fun diamond(c: KleinPt, arm: Float, out: MutableList<KleinLine>) {
        val top = KleinPt(c.x, c.y - arm)
        val right = KleinPt(c.x + arm, c.y)
        val bottom = KleinPt(c.x, c.y + arm)
        val left = KleinPt(c.x - arm, c.y)
        out += KleinLine(top, right)
        out += KleinLine(right, bottom)
        out += KleinLine(bottom, left)
        out += KleinLine(left, top)
    }

    private fun chevronSpine(w: Float, h: Float, unit: Float, layout: ReliefBackdropLayout): KleinMotif {
        val lines = ArrayList<KleinLine>()
        val period = CHEVRON_PERIOD_DP * unit
        val amplitude = CHEVRON_AMPLITUDE_DP * unit
        zigzag(GUTTER_DP * unit, h, period, amplitude, lines)
        zigzag(w - GUTTER_DP * unit, h, period, amplitude, lines)
        val arm = DIAMOND_ARM_DP * unit
        for (c in cellCenters(w, h, unit, layout, checker = true)) diamond(c, arm, lines)
        return KleinMotif(lines, emptyList(), emptyList(), 0f)
    }

    private fun hexagon(c: KleinPt, radius: Float, out: MutableList<KleinLine>) {
        var prev = KleinPt(c.x + radius, c.y)
        for (i in 1..HEX_SIDES) {
            val a = 2.0 * PI * i / HEX_SIDES
            val next = KleinPt(c.x + radius * cos(a).toFloat(), c.y + radius * sin(a).toFloat())
            out += KleinLine(prev, next)
            prev = next
        }
    }

    private fun facetChain(w: Float, h: Float, unit: Float, layout: ReliefBackdropLayout): KleinMotif {
        val lines = ArrayList<KleinLine>()
        val period = TRUSS_PERIOD_DP * unit
        val amplitude = TRUSS_AMPLITUDE_DP * unit
        for (x in listOf(GUTTER_DP * unit, w - GUTTER_DP * unit)) {
            lines += KleinLine(KleinPt(x - amplitude, 0f), KleinPt(x - amplitude, h))
            lines += KleinLine(KleinPt(x + amplitude, 0f), KleinPt(x + amplitude, h))
            zigzag(x, h, period, amplitude, lines)
        }
        val radius = HEX_RADIUS_DP * unit
        for (c in cellCenters(w, h, unit, layout, checker = true)) hexagon(c, radius, lines)
        return KleinMotif(lines, emptyList(), emptyList(), 0f)
    }

    private fun rulerBolt(w: Float, h: Float, unit: Float): KleinMotif {
        val lines = ArrayList<KleinLine>()
        val step = RULER_STEP_DP * unit
        val edge = RULER_EDGE_DP * unit
        var y = step
        var index = 1
        while (y < h) {
            val length = (if (index % RULER_LONG_EVERY == 0) RULER_LONG_DP else RULER_SHORT_DP) * unit
            lines += KleinLine(KleinPt(edge, y), KleinPt(edge + length, y))
            y += step
            index++
        }
        val dots = ArrayList<KleinPt>()
        val boltStep = BOLT_STEP_DP * unit
        var by = BOLT_FIRST_DP * unit
        while (by < h) {
            dots += KleinPt(w - GUTTER_DP * unit, by)
            by += boltStep
        }
        return KleinMotif(lines, dots, emptyList(), 0f)
    }
}

internal class KleinBackdropPaint(
    val well: KleinWellPaint,
    val wellBottom: Float,
    val shards: List<KleinSlabPaint>,
    val crosses: Path,
    val specks: List<Offset>,
    val wellLine: Color,
    val canvas: Color = KleinPalette.Basalt,
    val lip: Color = KleinPalette.Rim,
    val motifLines: Path = Path(),
    val motifDots: List<Offset> = emptyList(),
    val motifRings: List<Offset> = emptyList(),
    val motifRingRadius: Float = 0f,
    val motifColor: Color = Color.Transparent
)

internal fun kleinBackdropPaint(w: Float, h: Float, unit: Float, family: ReliefFamily = ReliefFamilies.KLEIN): KleinBackdropPaint {
    val shardFace = KleinTone.color(family.accent.accent)
    val layout = family.backdrop
    val motif = ReliefMotifGeometry.build(family.motif, w, h, unit, layout)
    val shards = KleinBackdropGeometry.shards(w, h, layout).map {
        kleinSlabPaint(it, KleinSlabTier.SHARD, shardFace, unit, family.accent, family.foundation)
    }
    return KleinBackdropPaint(
        KleinBackdropGeometry.well(w, h, layout).toPaint(family.wellRamp),
        KleinBackdropGeometry.wellRect(w, h, layout).bottom,
        shards,
        kleinSegmentsPath(KleinBackdropGeometry.crosses(w, h, unit, layout)),
        KleinBackdropGeometry.specks(w, h, unit).map { Offset(it.x, it.y) },
        KleinTone.color(family.accent.rim).copy(alpha = 0.45f),
        KleinTone.color(family.foundation.canvas),
        KleinTone.color(family.foundation.rim),
        kleinSegmentsPath(motif.lines),
        motif.dots.map { Offset(it.x, it.y) },
        motif.rings.map { Offset(it.x, it.y) },
        motif.ringRadius,
        KleinTone.color(family.foundation.etchShadow).copy(alpha = ReliefMotifGeometry.ALPHA)
    )
}

/** Latar: kanvas basalt + jendela sumur kawat berbibir rim + pecahan + tanda silang + bintik 5% (butiran matte). Satu kali rekam; scroll tidak menggambar ulang. */
internal fun DrawScope.drawKleinBackdrop(paint: KleinBackdropPaint, unit: Float) {
    drawRect(paint.canvas)
    drawKleinWell(paint.well, paint.wellLine, unit * KleinSpec.HAIRLINE_DP)
    // Bibir bawah jendela cekung = rim light (panduan v5 3.B.3): pemisah tepi agar cekungan terbaca di atas kanvas.
    val lip = ReliefSpec.RECESS_BORDER_RIM_DP * unit
    fillRect(paint.lip, 0f, paint.wellBottom - lip, size.width, lip)
    drawPath(paint.motifLines, paint.motifColor, style = Stroke(width = unit))
    for (ring in paint.motifRings) drawCircle(paint.motifColor, paint.motifRingRadius, ring, style = Stroke(width = unit))
    if (paint.motifDots.isNotEmpty()) {
        drawPoints(paint.motifDots, PointMode.Points, paint.motifColor, strokeWidth = 3f * unit, cap = StrokeCap.Round)
    }
    for (shard in paint.shards) drawKleinShard(shard, unit)
    drawPath(paint.crosses, KleinPalette.Alabaster.copy(alpha = 0.16f), style = Stroke(width = unit))
    drawPoints(paint.specks, PointMode.Points, KleinPalette.Alabaster.copy(alpha = 0.05f), strokeWidth = 1.5f * unit, cap = StrokeCap.Round)
}

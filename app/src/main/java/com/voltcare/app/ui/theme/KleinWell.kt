package com.voltcare.app.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Batch 1.0.76 (tema Neo-Brutalist Klein, FASE 1/2 = instrumentasi): relief SUMUR 3D ala poster referensi (lorong kawat
 * perspektif satu titik lenyap) + dua ornamen pendamping (percikan empat-sudut, sinar matahari). Berkas ini tiga lapis:
 *  1. [KleinWellGeometry] / [KleinMarks] = geometri MURNI (tanpa tipe Compose, diuji di `KleinThemeTest`).
 *  2. [KleinWellStyle] = rampa nada dinding (terang di luar -> gelap di lantai) dengan pencahayaan kiri-atas.
 *  3. Pelukis vektor `DrawScope` ([toPaint] + [drawKleinWell], [drawKleinSparkle], [drawKleinSunburst]): isian datar + garis
 *     kawat, TANPA blur/shader/bitmap/bayangan realtime (beda dari Cosmic/Glass yang bake bitmap: bentuk brutalis cukup vektor).
 *     Fase 2 membungkusnya di `drawWithCache` supaya [Path] dibangun sekali per ukuran; per frame hanya replay perintah gambar.
 *
 * Perspektif: bingkai ke-k = bingkai luar diskalakan terhadap titik lenyap dengan s = 1 / (1 + laju x k), jadi jarak antarbingkai
 * menyusut ke arah titik lenyap (kesan kedalaman nyata). Skala terhadap satu titik mempertahankan pecahan sisi, sehingga sinar
 * dari pembagian sisi luar ke pembagian sisi lantai selalu lurus menuju titik lenyap.
 */
internal class KleinRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

internal enum class KleinSide { TOP, RIGHT, BOTTOM, LEFT }

/** Satu dinding trapesium pada cincin [ring] (0 = terluar) di sisi [side]; [quad] = 4 titik. */
internal class KleinWall(val ring: Int, val side: KleinSide, val quad: List<KleinPt>)

internal class KleinLine(val a: KleinPt, val b: KleinPt)

/** Hasil geometri sumur: [frames] (steps + 1 persegi bersarang; terakhir = lantai), dinding, dan sinar. */
internal class KleinWell(val steps: Int, val frames: List<KleinRect>, val walls: List<KleinWall>, val rays: List<KleinLine>) {
    val floor: KleinRect get() = frames.last()
}

internal object KleinWellGeometry {
    private const val SIDES = 4

    private fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    /**
     * Sumur di dalam [outer] dengan titik lenyap ([vx], [vy]) (dijepit ke dalam [outer]), [steps] cincin, laju perspektif
     * [falloff] (negatif diperlakukan 0), dan [divisions] pembagian per sisi untuk sinar. Kotak kosong -> tanpa dinding/sinar.
     */
    fun build(outer: KleinRect, vx: Float, vy: Float, steps: Int, falloff: Float, divisions: Int): KleinWell {
        if (outer.width <= 0f || outer.height <= 0f) return KleinWell(0, listOf(outer), emptyList(), emptyList())
        val n = max(steps, 0)
        val rate = max(falloff, 0f)
        val px = vx.coerceIn(outer.left, outer.right)
        val py = vy.coerceIn(outer.top, outer.bottom)
        val frames = List(n + 1) { k ->
            val s = 1f / (1f + rate * k)
            KleinRect(
                px + (outer.left - px) * s,
                py + (outer.top - py) * s,
                px + (outer.right - px) * s,
                py + (outer.bottom - py) * s
            )
        }
        val walls = ArrayList<KleinWall>(n * SIDES)
        for (k in 0 until n) {
            val o = frames[k]
            val i = frames[k + 1]
            walls += KleinWall(
                k, KleinSide.TOP,
                listOf(KleinPt(o.left, o.top), KleinPt(o.right, o.top), KleinPt(i.right, i.top), KleinPt(i.left, i.top))
            )
            walls += KleinWall(
                k, KleinSide.RIGHT,
                listOf(KleinPt(o.right, o.top), KleinPt(o.right, o.bottom), KleinPt(i.right, i.bottom), KleinPt(i.right, i.top))
            )
            walls += KleinWall(
                k, KleinSide.BOTTOM,
                listOf(KleinPt(o.right, o.bottom), KleinPt(o.left, o.bottom), KleinPt(i.left, i.bottom), KleinPt(i.right, i.bottom))
            )
            walls += KleinWall(
                k, KleinSide.LEFT,
                listOf(KleinPt(o.left, o.bottom), KleinPt(o.left, o.top), KleinPt(i.left, i.top), KleinPt(i.left, i.bottom))
            )
        }
        return KleinWell(n, frames, walls, rays(frames, divisions))
    }

    /**
     * Sinar dari sisi luar ke sisi lantai: tiap sisi dibagi [divisions] bagian (sudut ikut sebagai sinar pertama sisi itu, jadi
     * total 4 x divisions sinar tanpa duplikat). Urutan sisi: atas (kiri->kanan), kanan (atas->bawah), bawah (kanan->kiri), kiri.
     */
    private fun rays(frames: List<KleinRect>, divisions: Int): List<KleinLine> {
        if (frames.size < 2) return emptyList()
        val o = frames.first()
        val f = frames.last()
        val d = max(divisions, 1)
        val out = ArrayList<KleinLine>(d * SIDES)
        for (i in 0 until d) {
            val t = i / d.toFloat()
            out += KleinLine(KleinPt(mix(o.left, o.right, t), o.top), KleinPt(mix(f.left, f.right, t), f.top))
            out += KleinLine(KleinPt(o.right, mix(o.top, o.bottom, t)), KleinPt(f.right, mix(f.top, f.bottom, t)))
            out += KleinLine(KleinPt(mix(o.right, o.left, t), o.bottom), KleinPt(mix(f.right, f.left, t), f.bottom))
            out += KleinLine(KleinPt(o.left, mix(o.bottom, o.top, t)), KleinPt(f.left, mix(f.bottom, f.top, t)))
        }
        return out
    }
}

/**
 * Rampa nada dinding (panduan v5, warna rongga Klein kalem): Klein Extrude Wall `#102463` di cincin luar -> inset `#0E2059` -> border
 * `#0C1B4D` -> ... -> Void Cavity Shadow ([ReliefTone.CAVITY_DEEP] `#050608`) di lantai (rona biru, nilai turun bertahap). Cahaya dari KIRI-ATAS: dinding yang menghadap cahaya (bawah, kanan) terang, yang
 * membelakangi (kiri, atas) gelap, sehingga sumur terbaca cekung. Nada diuji turun-bertahap dan lolos anggaran kontras teks.
 */
internal object KleinWellStyle {
    private const val OPAQUE_BITS = 0xFF shl 24

    val RAMP = intArrayOf(0x102463, 0x0E2059, 0x0C1B4D, 0x0A1640, 0x08112F, 0x060B1B, ReliefTone.CAVITY_DEEP)
    const val FLOOR_RGB = KleinTone.VOID

    fun sideWeight(side: KleinSide): Float = when (side) {
        KleinSide.BOTTOM -> 1f
        KleinSide.RIGHT -> 0.85f
        KleinSide.LEFT -> 0.6f
        KleinSide.TOP -> 0.45f
    }

    /** Indeks rampa untuk cincin [ring] dari [steps] cincin (sumur dangkal merentang seluruh rampa sepanjang [toneCount] nada, ujung tetap paling gelap). */
    fun toneIndex(ring: Int, steps: Int, toneCount: Int = RAMP.size): Int =
        if (steps <= 1) 0 else (ring.coerceIn(0, steps - 1) * (toneCount - 1)) / (steps - 1)

    /**
     * Warna dinding opak: nada rampa dicampur ke tinta pekat sebesar bobot sisi. [ramp] = rampa keluarga tema relief
     * ([ReliefFamily.wellRamp], Batch 1.0.84); bawaan = rampa Klein.
     */
    fun wallRgb(ring: Int, steps: Int, side: KleinSide, ramp: List<Int> = ReliefFamilies.KLEIN.wellRamp): Int =
        GlassReadability.blend(ramp[toneIndex(ring, steps, ramp.size)] or OPAQUE_BITS, KleinTone.VOID, sideWeight(side))
}

/** Ornamen pendamping murni: percikan empat-sudut cekung dan sinar matahari radial. */
internal object KleinMarks {
    private const val SPARKLE_POINTS = 4
    private const val SPARKLE_INNER_RATIO = 0.2f

    /** Bintang empat-sudut cekung berjari-jari [r] (8 titik: ujung di timur/utara/barat/selatan, lekuk 20% di diagonal). */
    fun sparkle(cx: Float, cy: Float, r: Float): List<KleinPt> {
        val total = SPARKLE_POINTS * 2
        return List(total) { i ->
            val angle = PI * i / SPARKLE_POINTS
            val radius = if (i % 2 == 0) r else r * SPARKLE_INNER_RATIO
            KleinPt(cx + (radius * cos(angle)).toFloat(), cy + (radius * sin(angle)).toFloat())
        }
    }

    /** [count] garis radial seragam dari jari-jari [inner] ke [outer]; [count] <= 0 -> kosong. */
    fun sunburst(cx: Float, cy: Float, inner: Float, outer: Float, count: Int): List<KleinLine> {
        val n = max(count, 0)
        return List(n) { i ->
            val angle = 2.0 * PI * i / n
            val c = cos(angle).toFloat()
            val s = sin(angle).toFloat()
            KleinLine(KleinPt(cx + inner * c, cy + inner * s), KleinPt(cx + outer * c, cy + outer * s))
        }
    }
}

internal class KleinFill(val path: Path, val color: Color)

/** Isian dinding + lantai dan satu [Path] garis kawat (semua bingkai + semua sinar). Bangun sekali, gambar berkali-kali. */
internal class KleinWellPaint(val fills: List<KleinFill>, val floor: KleinFill, val lines: Path)

internal fun KleinWell.toPaint(ramp: List<Int> = ReliefFamilies.KLEIN.wellRamp): KleinWellPaint {
    val fills = walls.map { wall ->
        KleinFill(kleinPolygonPath(wall.quad), KleinTone.color(KleinWellStyle.wallRgb(wall.ring, steps, wall.side, ramp)))
    }
    val f = floor
    val floorPoints = listOf(KleinPt(f.left, f.top), KleinPt(f.right, f.top), KleinPt(f.right, f.bottom), KleinPt(f.left, f.bottom))
    val lines = Path()
    for (frame in frames) {
        lines.moveTo(frame.left, frame.top)
        lines.lineTo(frame.right, frame.top)
        lines.lineTo(frame.right, frame.bottom)
        lines.lineTo(frame.left, frame.bottom)
        lines.close()
    }
    for (ray in rays) {
        lines.moveTo(ray.a.x, ray.a.y)
        lines.lineTo(ray.b.x, ray.b.y)
    }
    return KleinWellPaint(fills, KleinFill(kleinPolygonPath(floorPoints), KleinTone.color(KleinWellStyle.FLOOR_RGB)), lines)
}

/** Isian datar dinding + lantai, lalu satu goresan garis kawat ([lineColor], [lineWidthPx] ~ [KleinSpec.HAIRLINE_DP]). */
internal fun DrawScope.drawKleinWell(paint: KleinWellPaint, lineColor: Color, lineWidthPx: Float) {
    for (fill in paint.fills) drawPath(fill.path, fill.color)
    drawPath(paint.floor.path, paint.floor.color)
    drawPath(paint.lines, lineColor, style = Stroke(width = lineWidthPx))
}

internal fun DrawScope.drawKleinSparkle(points: List<KleinPt>, color: Color) {
    drawPath(kleinPolygonPath(points), color)
}

internal fun DrawScope.drawKleinSunburst(lines: List<KleinLine>, color: Color, widthPx: Float) {
    for (line in lines) drawLine(color, Offset(line.a.x, line.a.y), Offset(line.b.x, line.b.y), strokeWidth = widthPx)
}

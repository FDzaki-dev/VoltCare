package com.voltcare.app

import com.voltcare.app.ui.theme.CosmicFrontGeometry
import com.voltcare.app.ui.theme.CosmicReadability
import com.voltcare.app.ui.theme.CosmicSkyGeometry
import com.voltcare.app.ui.theme.CosmicSpec
import com.voltcare.app.ui.theme.GlassReadability
import com.voltcare.app.ui.theme.OrnamentGroup
import com.voltcare.app.ui.theme.OrnamentShape
import com.voltcare.app.ui.theme.PixelBounds
import com.voltcare.app.ui.theme.VcThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Tes unit Batch 1.0.57 (murni JVM, tema Cosmic Orange fase 1/2): anggaran keterbacaan, geometri sprite depan kartu + langit,
 * bintang deterministik, anggaran memori bake, dan aturan penempatan. Pelukis bitmap (`CosmicBaker`) butuh `android.graphics`
 * sehingga tidak diuji di sini.
 */
class CosmicThemeTest {

    private val densities = listOf(2f, 2.625f, 3f, 3.5f, 4f)
    private val w = 1080f
    private val h = 2400f

    private fun finiteShape(shape: OrnamentShape): Boolean {
        val finite: (Float) -> Boolean = { it.isFinite() }
        return when (shape) {
            is OrnamentShape.Ring -> listOf(shape.cx, shape.cy, shape.radius, shape.width).all(finite) && shape.width > 0f
            is OrnamentShape.Dot -> listOf(shape.cx, shape.cy, shape.radius).all(finite) && shape.radius > 0f
            is OrnamentShape.Segment ->
                listOf(shape.x0, shape.y0, shape.x1, shape.y1, shape.width).all(finite) && shape.width > 0f
            is OrnamentShape.Poly -> shape.points.size >= 3 && shape.points.all { finite(it.first) && finite(it.second) }
        }
    }

    @Test
    fun teksTerbacaDiLatarTanpaKartuTerburuk() {
        val bare = CosmicReadability.worstBareSurface()
        val muted = GlassReadability.contrast(CosmicReadability.TEXT_MUTED_RGB, bare)
        val primary = GlassReadability.contrast(CosmicReadability.TEXT_PRIMARY_RGB, bare)
        assertTrue("teks redup di latar = $muted", muted >= CosmicReadability.AA_MIN_CONTRAST)
        assertTrue("teks utama di latar = $primary", primary >= CosmicReadability.AA_MIN_CONTRAST)
    }

    @Test
    fun teksTerbacaDiPermukaanKartuTerburuk() {
        val card = CosmicReadability.worstCardSurface()
        val muted = GlassReadability.contrast(CosmicReadability.TEXT_MUTED_RGB, card)
        assertTrue("teks redup di kartu = $muted", muted >= CosmicReadability.AA_MIN_CONTRAST)
    }

    @Test
    fun teksTerbacaDiTitikSpriteDepanTerterang() {
        val front = CosmicReadability.worstFrontSurface()
        val muted = GlassReadability.contrast(CosmicReadability.TEXT_MUTED_RGB, front)
        val primary = GlassReadability.contrast(CosmicReadability.TEXT_PRIMARY_RGB, front)
        assertTrue("teks redup di sprite depan = $muted", muted >= CosmicReadability.AA_MIN_CONTRAST)
        assertTrue("teks utama di sprite depan = $primary", primary >= CosmicReadability.AA_MIN_CONTRAST)
    }

    @Test
    fun spriteDepanTidakLebihTerangDariKartuYangDitutupnya() {
        // Sprite depan hanya boleh MENAMBAH relief, bukan membuat kartu lebih terbaca lebih buruk dari batas AA (diuji di atas);
        // di sini dipastikan urutan kasus terburuk konsisten: kartu polos >= kontras sprite depan.
        val card = GlassReadability.contrast(CosmicReadability.TEXT_MUTED_RGB, CosmicReadability.worstCardSurface())
        val front = GlassReadability.contrast(CosmicReadability.TEXT_MUTED_RGB, CosmicReadability.worstFrontSurface())
        assertTrue("kartu=$card depan=$front", card >= front)
    }

    @Test
    fun spriteDepanMuatDiDalamKotakDenganMarginBlur() {
        for (density in densities) {
            val depth = CosmicFrontGeometry.frontDepth(density)
            val margin = depth * 4f
            val specs = listOf(
                CosmicFrontGeometry.dialGroup(density) to CosmicFrontGeometry.dialSpritePx(density),
                CosmicFrontGeometry.arcsGroup(density) to CosmicFrontGeometry.arcsSpritePx(density)
            )
            for ((group, size) in specs) {
                assertTrue("kelompok ${group.name} kosong", group.shapes.isNotEmpty())
                group.shapes.forEach { assertTrue("bentuk tidak valid di ${group.name}: $it", finiteShape(it)) }
                val box = group.bounds(margin, size, size)
                assertNotNull("kelompok ${group.name} di luar sprite (densitas $density)", box)
                val b = box!!
                // Tepi yang tidak terjepit (strictly di dalam) = seluruh bentuk + margin muat, blur tidak terpotong sisi sprite.
                assertTrue(
                    "${group.name} terpotong sisi sprite (densitas $density): $b dari $size",
                    b.left > 0 && b.top > 0 && b.right < size && b.bottom < size
                )
            }
        }
    }

    @Test
    fun spriteDepanSimetrisDanTerpusat() {
        for (density in densities) {
            for ((group, size) in listOf(
                CosmicFrontGeometry.dialGroup(density) to CosmicFrontGeometry.dialSpritePx(density),
                CosmicFrontGeometry.arcsGroup(density) to CosmicFrontGeometry.arcsSpritePx(density)
            )) {
                val rings = group.shapes.filterIsInstance<OrnamentShape.Ring>()
                assertTrue(rings.isNotEmpty())
                val half = size / 2f
                rings.forEach {
                    assertEquals(half, it.cx, 0.001f)
                    assertEquals(half, it.cy, 0.001f)
                }
            }
        }
    }

    @Test
    fun anggaranMemoriSpriteDepan() {
        for (density in densities) {
            val bytes = CosmicSpec.spriteBytes(density)
            assertTrue("sprite $density = $bytes byte", bytes <= CosmicSpec.SPRITE_BYTES_BUDGET)
        }
        assertTrue(CosmicSpec.spriteBytes(4f) > CosmicSpec.spriteBytes(2f))
    }

    @Test
    fun aturanPenempatanSpriteMenghindariKartuKecil() {
        val d = 3f
        // Ubin grid sempit (~158 dp) tidak diberi sprite; kartu lebar biasa (328 dp) mendapat dial.
        assertFalse(CosmicFrontGeometry.showsDial(158f * d, 120f * d, d))
        assertTrue(CosmicFrontGeometry.showsDial(328f * d, 120f * d, d))
        assertFalse(CosmicFrontGeometry.showsDial(328f * d, 40f * d, d))
        // Busur hanya untuk kartu tinggi.
        assertFalse(CosmicFrontGeometry.showsArcs(328f * d, 80f * d, d))
        assertTrue(CosmicFrontGeometry.showsArcs(328f * d, 150f * d, d))
    }

    @Test
    fun pusatSpriteDekatPojokKartu() {
        val d = 3f
        val cardW = 328f * d
        val cardH = 150f * d
        val (dx, dy) = CosmicFrontGeometry.dialOrigin(cardW, d)
        val dialHalf = CosmicFrontGeometry.dialSpritePx(d) / 2f
        assertEquals(cardW - CosmicSpec.DIAL_INSET_DP * d, dx + dialHalf, 0.01f)
        assertEquals(CosmicSpec.DIAL_INSET_DP * d, dy + dialHalf, 0.01f)
        val (ax, ay) = CosmicFrontGeometry.arcsOrigin(cardH, d)
        val arcsHalf = CosmicFrontGeometry.arcsSpritePx(d) / 2f
        assertEquals(CosmicSpec.ARCS_INSET_DP * d, ax + arcsHalf, 0.01f)
        assertEquals(cardH - CosmicSpec.ARCS_INSET_DP * d, ay + arcsHalf, 0.01f)
    }

    @Test
    fun langitPunyaDuaKelompokDiDalamKanvas() {
        val groups = CosmicSkyGeometry.build(w, h)
        assertEquals(2, groups.size)
        val depth = CosmicSkyGeometry.reliefDepth(w)
        groups.forEach { group ->
            assertTrue(group.shapes.isNotEmpty())
            assertTrue("relief langit terlalu padat: ${group.shapes.size}", group.shapes.size <= 48)
            group.shapes.forEach { assertTrue("bentuk tidak valid di ${group.name}: $it", finiteShape(it)) }
            val box = group.bounds(depth * 4f, w.toInt(), h.toInt())
            assertNotNull("kelompok ${group.name} di luar kanvas", box)
            val b = box!!
            assertTrue(b.left >= 0 && b.top >= 0 && b.right <= w.toInt() && b.bottom <= h.toInt())
            assertTrue(b.width > 0 && b.height > 0)
        }
    }

    @Test
    fun kedalamanReliefLangitProporsionalLebar() {
        assertEquals(CosmicSkyGeometry.reliefDepth(1080f) * 2f, CosmicSkyGeometry.reliefDepth(2160f), 0.0001f)
        assertTrue(CosmicSkyGeometry.reliefDepth(1080f) in 4f..9f)
    }

    @Test
    fun reliefLangitTidakMenyapuLayar() {
        // Dial langit terbesar <= 25% lebar layar: teks tidak boleh bertumpuk relief besar.
        val dial = CosmicSkyGeometry.build(w, h).first { it.name == "sky-dial" }
        val maxRadius = dial.shapes.filterIsInstance<OrnamentShape.Ring>().maxOf { it.radius }
        assertTrue("dial langit terlalu besar: $maxRadius", maxRadius <= 0.25f * w)
    }

    @Test
    fun bintangDeterministikDanTerbatas() {
        val first = CosmicSkyGeometry.stars(w, h, emptyList())
        val second = CosmicSkyGeometry.stars(w, h, emptyList())
        assertTrue("tak ada bintang", first.isNotEmpty())
        assertTrue("terlalu banyak bintang: ${first.size}", first.size <= 260)
        assertEquals(first.size, second.size)
        first.indices.forEach {
            assertEquals(first[it].x, second[it].x, 0f)
            assertEquals(first[it].y, second[it].y, 0f)
            assertEquals(first[it].alpha, second[it].alpha, 0f)
        }
        val dpPx = w / CosmicSpec.REFERENCE_WIDTH_DP
        first.forEach { star ->
            assertTrue(star.x in 0f..w && star.y in 0f..h)
            assertTrue("bintang terlalu terang: ${star.alpha}", star.alpha <= CosmicSkyGeometry.STAR_ALPHA_MAX)
            assertTrue("bintang terlalu besar: ${star.radius}", star.radius > 0f && star.radius <= CosmicSkyGeometry.STAR_RADIUS_MAX_DP * dpPx)
        }
    }

    @Test
    fun bintangTidakMasukZonaLarangan() {
        val zone = PixelBounds(0, 0, (w / 2f).toInt(), (h / 2f).toInt())
        val stars = CosmicSkyGeometry.stars(w, h, listOf(zone))
        assertTrue(stars.isNotEmpty())
        stars.forEach { assertFalse("bintang di zona larangan: ${it.x},${it.y}", it.x < zone.right && it.y < zone.bottom) }
    }

    @Test
    fun kanvasKosongTanpaBintang() {
        assertTrue(CosmicSkyGeometry.stars(0f, 100f, emptyList()).isEmpty())
        assertTrue(CosmicSkyGeometry.stars(100f, 0f, emptyList()).isEmpty())
    }

    @Test
    fun kelompokKosongTanpaKotak() {
        assertNull(OrnamentGroup("kosong", emptyList()).bounds(4f, 100, 100))
    }

    // --- Batch 1.0.58 (fase 2/2): wiring ---

    private fun themeSource(relative: String): String? {
        val module = listOf(File("."), File("app")).firstOrNull { File(it, "src/main/java").isDirectory } ?: return null
        val file = File(module, "src/main/java/com/voltcare/app/ui/$relative")
        return if (file.isFile) file.readText() else null
    }

    @Test
    fun temaCosmicOrangeTerdaftarDanBolakBalik() {
        assertEquals(VcThemeId.COSMIC_ORANGE, VcThemeId.fromKey("cosmic_orange"))
        assertEquals(VcThemeId.CLASSIC, VcThemeId.fromKey("cosmic_hilang"))
        assertEquals(3, VcThemeId.COSMIC_ORANGE.swatchArgb.size)
        assertTrue(VcThemeId.entries.size >= 3)
    }

    @Test
    fun wiringCosmicTersambungDiSemuaTitik() {
        val theme = themeSource("theme/Theme.kt") ?: return
        assertTrue("Theme.kt harus memilih CosmicColorScheme", theme.contains("CosmicColorScheme"))
        assertTrue("Theme.kt harus membungkus CosmicBackdrop", theme.contains("CosmicBackdrop(enabled = cosmic"))
        assertTrue("ikon bar harus terang di Cosmic", theme.contains("!glass && !cosmic && !darkTheme"))
        val card = themeSource("components/VcComponents.kt") ?: return
        assertTrue("VcCard harus bercabang ke CosmicCard", card.contains("if (vcIsCosmic())") && card.contains("CosmicCard("))
        val nav = themeSource("components/DepthNavBar.kt") ?: return
        assertTrue("navbar harus punya palet Cosmic", nav.contains("CosmicNavColors") && nav.contains("vcIsCosmic() ->"))
    }

    @Test
    fun spriteDepanDigambarSetelahPanelDanSebelumIsi() {
        val src = themeSource("theme/CosmicTheme.kt") ?: return
        // Urutan modifier: panel (tint) -> klip bentuk -> sprite -> isi. Sprite harus SETELAH clip (terpotong bentuk kartu) dan
        // SETELAH panel (tidak tertutup tint); isi kartu = children Column, jadi teks tetap di atas sprite.
        val chain = src.substringAfter("modifier.cosmicPanel(").substringBefore(".then(inner)")
        assertTrue(chain.indexOf(".clip(shape)") in 0 until chain.indexOf(".cosmicSprites("))
        assertTrue("tanpa blur/efek berat runtime", !src.contains("RenderEffect") && !src.contains("BlurMaskFilter"))
        assertTrue("bake harus di Dispatchers.Default", src.contains("withContext(Dispatchers.Default)"))
    }
}

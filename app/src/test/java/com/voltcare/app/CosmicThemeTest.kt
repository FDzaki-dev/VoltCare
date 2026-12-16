package com.voltcare.app

import com.voltcare.app.ui.theme.CosmicBodies
import com.voltcare.app.ui.theme.CosmicFrontGeometry
import com.voltcare.app.ui.theme.CosmicMeteors
import com.voltcare.app.ui.theme.CosmicNebula
import com.voltcare.app.ui.theme.CosmicOrbitals
import com.voltcare.app.ui.theme.CosmicReadability
import com.voltcare.app.ui.theme.CosmicSkyGeometry
import com.voltcare.app.ui.theme.CosmicSky
import com.voltcare.app.ui.theme.CosmicSphere
import com.voltcare.app.ui.theme.CosmicSparkles
import com.voltcare.app.ui.theme.CosmicSpec
import com.voltcare.app.ui.theme.CosmicVariant
import com.voltcare.app.ui.theme.CosmicVariantGeometry
import com.voltcare.app.ui.theme.CosmicVariety
import com.voltcare.app.ui.theme.Corner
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
    fun kedalamanReliefLangitProporsionalLebar() {
        assertEquals(CosmicSkyGeometry.reliefDepth(1080f) * 2f, CosmicSkyGeometry.reliefDepth(2160f), 0.0001f)
        assertTrue(CosmicSkyGeometry.reliefDepth(1080f) in 4f..9f)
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

    // --- Batch 1.0.59 (redesain Cosmic Orange, fase 1): langit, bola, nebula, bintang, varian sprite ---

    private val brightestBase: Int =
        CosmicSky.BASE_STOPS.map { it and 0xFFFFFF }.minBy { GlassReadability.contrast(CosmicReadability.TEXT_MUTED_RGB, it) }

    @Test
    fun langitPunyaTigaKelompokReliefDiDalamKanvas() {
        val groups = CosmicSkyGeometry.build(w, h)
        assertEquals(listOf("sky-orbits", "sky-planet-craters", "sky-moon-craters"), groups.map { it.name })
        val depth = CosmicSkyGeometry.reliefDepth(w)
        groups.forEach { group ->
            assertTrue(group.shapes.isNotEmpty())
            assertTrue("relief langit terlalu padat: ${group.shapes.size}", group.shapes.size <= 12)
            group.shapes.forEach { assertTrue("bentuk tidak valid di ${group.name}: $it", finiteShape(it)) }
            val box = group.bounds(depth * 4f, w.toInt(), h.toInt())
            assertNotNull("kelompok ${group.name} di luar kanvas", box)
            val b = box!!
            assertTrue(b.left >= 0 && b.top >= 0 && b.right <= w.toInt() && b.bottom <= h.toInt())
            assertTrue(b.width > 0 && b.height > 0)
        }
    }

    @Test
    fun planetMenempelDiPojokKananAtasDanBulanDiKiriBawah() {
        assertTrue(CosmicBodies.planetCx(w) >= 0.85f * w && CosmicBodies.planetCy(w) <= 0.15f * w)
        assertTrue(CosmicBodies.planetR(w) <= 0.36f * w)
        assertTrue(CosmicBodies.moonCx(w) <= 0.2f * w && CosmicBodies.moonCy(h) >= 0.7f * h)
        // Kawah (sumur) harus seluruhnya di dalam cakram bolanya.
        (CosmicBodies.PLANET_CRATERS + CosmicBodies.MOON_CRATERS).forEach {
            assertTrue("kawah keluar bola: $it", kotlin.math.hypot(it.first, it.second) + it.third <= 0.95f)
        }
    }

    @Test
    fun nebulaDeterministikBerbatasAlfaDanTidakKosong() {
        val first = CosmicNebula.renderLowRes(1080, 2400)
        val second = CosmicNebula.renderLowRes(1080, 2400)
        assertEquals(180, first.width)
        assertEquals(400, first.height)
        assertTrue(first.pixels.contentEquals(second.pixels))
        val cap = Math.round(CosmicNebula.ALPHA_CAP * 255f)
        var maxAlpha = 0
        var visible = 0
        first.pixels.forEach {
            val a = it ushr 24
            assertTrue("alfa nebula $a melebihi batas $cap", a <= cap)
            maxAlpha = maxOf(maxAlpha, a)
            if (a >= 30) visible++
        }
        assertTrue("nebula terlalu pucat (alfa maks $maxAlpha)", maxAlpha >= 60)
        assertTrue("nebula terlalu sedikit: ${visible * 100 / first.pixels.size}%", visible * 100 / first.pixels.size >= 15)
    }

    @Test
    fun badanPlanetDanBulanLolosAnggaranKontras() {
        for (style in listOf(CosmicSphere.PLANET, CosmicSphere.MOON)) {
            var inside = 0
            var ny = -1f
            while (ny <= 1f) {
                var nx = -1f
                while (nx <= 1f) {
                    val px = CosmicSphere.pixel(style, nx, ny, 300f)
                    val onTop = GlassReadability.blend(px, brightestBase)
                    if (px ushr 24 != 0) {
                        inside++
                        val c = GlassReadability.contrast(CosmicReadability.TEXT_MUTED_RGB, onTop)
                        assertTrue("kontras bola $c di ($nx,$ny)", c >= CosmicReadability.AA_MIN_CONTRAST)
                    }
                    nx += 0.05f
                }
                ny += 0.05f
            }
            assertTrue("bola kosong", inside > 100)
        }
    }

    @Test
    fun planetBerbayangTerangDiKiriAtasGelapDiKananBawah() {
        // Cahaya dari kiri-atas (searah relief sumur): titik kiri-atas permukaan lebih terang daripada kanan-bawah.
        fun lum(argb: Int): Int = ((argb shr 16) and 0xFF) + ((argb shr 8) and 0xFF) + (argb and 0xFF)
        val lit = CosmicSphere.pixel(CosmicSphere.PLANET, -0.5f, -0.5f, 300f)
        val dark = CosmicSphere.pixel(CosmicSphere.PLANET, 0.5f, 0.5f, 300f)
        assertTrue("kiri-atas ${lum(lit)} harus > kanan-bawah ${lum(dark)}", lum(lit) > lum(dark))
        assertEquals(0, CosmicSphere.pixel(CosmicSphere.PLANET, 3f, 3f, 300f))
    }

    @Test
    fun bintangDebuDeterministikTerbatasDanJauhDariBola() {
        val first = CosmicSkyGeometry.stars(w, h, emptyList())
        val second = CosmicSkyGeometry.stars(w, h, emptyList())
        assertTrue("tak ada bintang", first.isNotEmpty())
        assertTrue("terlalu banyak bintang: ${first.size}", first.size <= 320)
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
            assertFalse("bintang menembus bola", CosmicBodies.inBodyReach(star.x, star.y, w, h))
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
    fun bintangTerangBerkilauDeterministik() {
        val a = CosmicSkyGeometry.brightStars(w, h)
        val b = CosmicSkyGeometry.brightStars(w, h)
        assertTrue("bintang terang ${a.size}", a.size in 10..CosmicSkyGeometry.BRIGHT_COUNT)
        assertEquals(a.size, b.size)
        a.indices.forEach { assertEquals(a[it].x, b[it].x, 0f) }
        a.forEach { assertFalse(CosmicBodies.inBodyReach(it.x, it.y, w, h)) }
        assertTrue(CosmicSkyGeometry.brightStars(0f, 100f).isEmpty())
    }

    @Test
    fun semuaVarianSpriteMuatDiKotakDenganMarginBlur() {
        for (density in densities) {
            val margin = CosmicFrontGeometry.frontDepth(density) * 4f
            for (variant in CosmicVariant.entries) {
                val group = CosmicVariantGeometry.group(variant, density)
                val size = CosmicVariantGeometry.spritePx(variant, density)
                assertTrue("varian $variant kosong", group.shapes.isNotEmpty())
                group.shapes.forEach { assertTrue("bentuk tidak valid di $variant: $it", finiteShape(it)) }
                val b = group.bounds(margin, size, size)
                assertNotNull("varian $variant di luar sprite (densitas $density)", b)
                assertTrue(
                    "varian $variant terpotong sisi sprite (densitas $density): $b dari $size",
                    b!!.left > 0 && b.top > 0 && b.right < size && b.bottom < size
                )
            }
        }
    }

    @Test
    fun anggaranMemoriKumpulanSprite() {
        for (density in densities) {
            val bytes = CosmicSpec.poolBytes(density)
            assertTrue("kumpulan sprite $density = $bytes byte", bytes <= CosmicSpec.POOL_BYTES_BUDGET)
        }
        assertEquals(6, CosmicVariant.entries.size)
    }

    @Test
    fun pemilihVariasiDeterministikDanKartuKecilTanpaSprite() {
        val d = 3f
        val a = CosmicVariety.pick(42, 328f * d, 150f * d, d)
        val b = CosmicVariety.pick(42, 328f * d, 150f * d, d)
        assertEquals(a.size, b.size)
        a.indices.forEach {
            assertEquals(a[it].variant, b[it].variant)
            assertEquals(a[it].corner, b[it].corner)
            assertEquals(a[it].x, b[it].x, 0f)
        }
        assertTrue(CosmicVariety.pick(7, 158f * d, 120f * d, d).isEmpty())
        assertTrue(CosmicVariety.pick(7, 328f * d, 40f * d, d).isEmpty())
        assertEquals(400, (0 until 400).map { CosmicVariety.mix(it) }.toSet().size)
    }

    @Test
    fun pemilihVariasiMenyebarBentukPojokDanJumlah() {
        val d = 3f
        val picks = (0 until 400).map { CosmicVariety.pick(it, 328f * d, 150f * d, d) }
        val none = picks.count { it.isEmpty() } * 100 / picks.size
        val two = picks.count { it.size == 2 } * 100 / picks.size
        assertTrue("persen kartu tanpa sprite = $none", none in 8..30)
        assertTrue("persen kartu dua sprite = $two", two in 8..30)
        val variants = picks.filter { it.isNotEmpty() }.map { it[0].variant }.toSet()
        assertTrue("varian muncul: $variants", variants.size >= 5)
        val corners = picks.filter { it.isNotEmpty() }.map { it[0].corner }.toSet()
        assertEquals(4, corners.size)
        // Kartu berurutan jangan kembar (bentuk DAN pojok sama): batas 15%.
        var same = 0
        var pairs = 0
        for (i in 0 until 399) {
            val x = picks[i]
            val y = picks[i + 1]
            if (x.isEmpty() || y.isEmpty()) continue
            pairs++
            if (x[0].variant == y[0].variant && x[0].corner == y[0].corner) same++
        }
        assertTrue("kartu berurutan kembar $same dari $pairs", same * 100 / pairs <= 15)
    }

    @Test
    fun spriteKeduaBerbedaBentukDanDiPojokDiagonalLawan() {
        val d = 3f
        val opposite = mapOf(
            Corner.TOP_END to Corner.BOTTOM_START, Corner.BOTTOM_END to Corner.TOP_START,
            Corner.BOTTOM_START to Corner.TOP_END, Corner.TOP_START to Corner.BOTTOM_END
        )
        val doubles = (0 until 400).map { CosmicVariety.pick(it, 328f * d, 150f * d, d) }.filter { it.size == 2 }
        assertTrue(doubles.isNotEmpty())
        doubles.forEach {
            assertTrue(it[0].variant != it[1].variant)
            assertEquals(opposite[it[0].corner], it[1].corner)
        }
    }

    @Test
    fun penempatanSpriteBerskalaWajarDanPusatDiDalamKartu() {
        val d = 3f
        val cardW = 328f * d
        val cardH = 150f * d
        for (seed in 0 until 400) {
            for (p in CosmicVariety.pick(seed, cardW, cardH, d)) {
                assertTrue(p.scale >= CosmicVariety.SCALE_MIN && p.scale <= CosmicVariety.SCALE_MIN + CosmicVariety.SCALE_SPAN)
                val size = CosmicVariantGeometry.spritePx(p.variant, d) * p.scale
                val cx = p.x + size / 2f
                val cy = p.y + size / 2f
                assertTrue("pusat di luar kartu: $cx,$cy", cx in 0f..cardW && cy in 0f..cardH)
            }
        }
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
        assertTrue("ikon bar harus terang di Cosmic", theme.contains("!glass && !cosmic && !phosphor && !darkTheme"))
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

    // --- Batch 1.0.60 (redesain, fase 2/2): variasi sprite per kartu tersambung ---

    @Test
    fun kartuCosmicMemilihVarianPerKartuDariBenihKomposisi() {
        val src = themeSource("theme/CosmicTheme.kt") ?: return
        assertTrue("harus memilih lewat CosmicVariety.pick", src.contains("CosmicVariety.pick(seed"))
        assertTrue("benih = posisi komposisi kartu", src.contains("currentCompositeKeyHash"))
        assertTrue("kumpulan 6 varian harus di-bake sekali", src.contains("CosmicBaker.poolCached("))
        assertTrue("sprite harus menerima benih", src.contains(".cosmicSprites(sprites, seed)"))
        assertFalse("API sprite dial/busur lama harus hilang", src.contains("spritesCached") || src.contains("sprites.dial"))
    }

    @Test
    fun kumpulanSpriteMemuatSemuaVarian() {
        // Satu bitmap per varian: kunci peta pool = seluruh entri enum (tak ada varian yang jatuh diam-diam).
        assertEquals(
            setOf("DIAL", "ARCS", "CRATERS", "RINGED", "CONSTELLATION", "SPIRAL"),
            CosmicVariant.entries.map { it.name }.toSet()
        )
    }

    // --- Batch 1.0.88 (dekorasi mandiri FASE 2/2): meteor, satelit orbit, kilau kartu ---

    private val skyCanvases = listOf(1080f to 2400f, 1080f to 1920f, 720f to 1600f, 1440f to 3120f)

    @Test
    fun meteorDeterministikDiDalamKanvasDanJauhDariBola() {
        for ((cw, ch) in skyCanvases) {
            val first = CosmicMeteors.layout(cw, ch)
            val second = CosmicMeteors.layout(cw, ch)
            assertEquals(4, first.size)
            first.indices.forEach {
                assertEquals(first[it].hx, second[it].hx, 0f)
                assertEquals(first[it].ty, second[it].ty, 0f)
            }
            first.forEach { m ->
                listOf(m.hx to m.hy, m.tx to m.ty).forEach { (x, y) ->
                    assertTrue("ujung meteor di luar kanvas: $x,$y", x in 0f..cw && y in 0f..ch)
                }
                // Sepanjang goresan (ekor -> kepala) tak boleh masuk jangkauan planet/bulan.
                for (i in 0..20) {
                    val t = i / 20f
                    val x = m.tx + (m.hx - m.tx) * t
                    val y = m.ty + (m.hy - m.ty) * t
                    assertFalse("meteor menembus bola di $x,$y ($cw x $ch)", CosmicBodies.inBodyReach(x, y, cw, ch))
                }
            }
        }
        assertTrue(CosmicMeteors.layout(0f, 100f).isEmpty())
    }

    @Test
    fun meteorTipisBerekorKeKananAtasSejajarPita() {
        val dpPx = 1080f / CosmicSpec.REFERENCE_WIDTH_DP
        CosmicMeteors.layout(1080f, 2400f).forEach { m ->
            assertTrue("meteor terlalu tebal: ${m.width}", m.width > 0f && m.width <= CosmicMeteors.THIN_MAX_DP * dpPx)
            assertTrue("meteor terlalu terang: ${m.alpha}", m.alpha in 0.1f..0.5f)
            assertTrue("ekor harus di kanan-atas kepala", m.tx > m.hx && m.ty < m.hy)
            val angle = Math.toDegrees(Math.atan2((m.hy - m.ty).toDouble(), (m.tx - m.hx).toDouble()))
            assertEquals("sudut meteor", CosmicMeteors.ANGLE_DEG, angle, 0.01)
            assertTrue("sudut di luar rentang pita nebula: $angle", angle in 40.0..65.0)
            val length = kotlin.math.hypot(m.tx - m.hx, m.ty - m.hy)
            assertTrue("panjang meteor tidak wajar: $length", length in 0.08f * 1080f..0.25f * 1080f)
        }
    }

    @Test
    fun satelitTepatDiAtasCincinOrbitPlanetDanDiDalamKanvas() {
        for ((cw, ch) in skyCanvases) {
            val sats = CosmicOrbitals.layout(cw)
            assertEquals(3, sats.size)
            assertEquals(3, sats.map { it.ringIndex }.toSet().size)
            val pr = CosmicBodies.planetR(cw)
            sats.forEach { s ->
                val ring = pr * CosmicBodies.ORBIT_RATIOS[s.ringIndex]
                val d = kotlin.math.hypot(s.x - CosmicBodies.planetCx(cw), s.y - CosmicBodies.planetCy(cw))
                assertEquals("satelit tidak di alur orbit", ring, d, 0.01f * cw)
                assertTrue("satelit di luar kanvas: ${s.x},${s.y}", s.x in 0f..cw && s.y in 0f..ch)
                assertFalse("satelit di jangkauan bola", CosmicBodies.inBodyReach(s.x, s.y, cw, ch))
                val dpPx = cw / CosmicSpec.REFERENCE_WIDTH_DP
                assertTrue("satelit terlalu besar: ${s.radius}", s.radius > 0f && s.radius <= CosmicMeteors.THIN_MAX_DP * dpPx)
                assertTrue(s.haloRadius > s.radius)
            }
        }
        assertTrue(CosmicOrbitals.layout(0f).isEmpty())
    }

    @Test
    fun kilauKartuDeterministikDanKartuKecilTanpaKilau() {
        val density = 3f
        for (seed in 0 until 40) {
            val a = CosmicSparkles.pick(seed, 1000f, 300f, density)
            val b = CosmicSparkles.pick(seed, 1000f, 300f, density)
            assertEquals(a == null, b == null)
            if (a != null && b != null) {
                assertEquals(a.x, b.x, 0f)
                assertEquals(a.y, b.y, 0f)
                assertEquals(a.rgb, b.rgb)
            }
            assertNull(CosmicSparkles.pick(seed, CosmicSparkles.MIN_CARD_WIDTH_DP * density - 1f, 300f, density))
            assertNull(CosmicSparkles.pick(seed, 1000f, CosmicSparkles.MIN_CARD_HEIGHT_DP * density - 1f, density))
        }
    }

    @Test
    fun kilauKartuMenyebarDanSelaluDiDalamPaddingKartu() {
        val density = 3f
        val cw = 1000f
        val ch = 300f
        var present = 0
        var top = 0
        val colors = HashSet<Int>()
        val total = 400
        for (seed in 0 until total) {
            val sp = CosmicSparkles.pick(seed, cw, ch, density) ?: continue
            present++
            colors += sp.rgb
            if (sp.y < ch / 2f) top++
            // Seluruh lengan (dan garis) di dalam padding 12 dp dari tepi atas/bawah dan di dalam kartu secara horizontal.
            val minEdge = 12f * density
            val edgeDistance = minOf(sp.y, ch - sp.y)
            assertTrue("lengan kilau menyentuh area isi: tepi ${edgeDistance - sp.arm}", edgeDistance + sp.arm <= minEdge)
            assertTrue("kilau keluar kartu secara horizontal", sp.x - sp.arm >= 0f && sp.x + sp.arm <= cw)
            assertEquals(CosmicSparkles.ARM_DP * density, sp.arm, 0.001f)
        }
        val ratio = present.toFloat() / total
        assertTrue("peluang kilau menyimpang: $ratio", ratio in 0.60f..0.80f)
        assertTrue("tepi atas dan bawah harus sama-sama dipakai: $top/$present", top in 80..(present - 80))
        assertEquals("tiga warna kilau harus muncul", 3, colors.size)
    }

    @Test
    fun wiringKilauKartuSesudahKlipDanPelukisLangitMemanggilMeteorDanSatelit() {
        val src = themeSource("theme/CosmicTheme.kt") ?: return
        val chain = src.substringAfter("modifier.cosmicPanel(").substringBefore(".then(inner)")
        assertTrue("kilau harus SETELAH klip", chain.indexOf(".clip(shape)") in 0 until chain.indexOf(".cosmicSparkle(seed)"))
        assertTrue("sprite tetap tersambung", chain.contains(".cosmicSprites(sprites, seed)"))
        assertTrue("tanpa blur/efek berat runtime", !src.contains("RenderEffect") && !src.contains("BlurMaskFilter"))
        val baker = themeSource("theme/CosmicBaker.kt") ?: return
        assertTrue("meteor harus dilukis di langit", baker.contains("paintMeteors(canvas, CosmicMeteors.layout(w, h))"))
        assertTrue("satelit harus dilukis SETELAH relief alur", baker.indexOf("paintSatellites(canvas, CosmicOrbitals.layout(w))") > baker.indexOf("engrave(canvas, group, box, groupDepth"))
    }
}

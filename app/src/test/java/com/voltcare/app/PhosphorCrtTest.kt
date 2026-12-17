package com.voltcare.app

import com.voltcare.app.ui.theme.GlassReadability
import com.voltcare.app.ui.theme.PhosphorBackdropSpec
import com.voltcare.app.ui.theme.PhosphorBadgeSpec
import com.voltcare.app.ui.theme.PhosphorButtonSpec
import com.voltcare.app.ui.theme.PhosphorDecor
import com.voltcare.app.ui.theme.PhosphorFrame
import com.voltcare.app.ui.theme.PhosphorRule
import com.voltcare.app.ui.theme.PhosphorScreenSpec
import com.voltcare.app.ui.theme.PhosphorLedState
import com.voltcare.app.ui.theme.PhosphorComponent
import com.voltcare.app.ui.theme.PhosphorReadability
import com.voltcare.app.ui.theme.PhosphorScan
import com.voltcare.app.ui.theme.PhosphorSchemeRoles
import com.voltcare.app.ui.theme.PhosphorSpec
import com.voltcare.app.ui.theme.PhosphorStatus
import com.voltcare.app.ui.theme.PhosphorTone
import com.voltcare.app.ui.theme.PhosphorVignette
import com.voltcare.app.ui.theme.VcThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Tes unit Batch 1.0.90-1.0.93 (murni JVM; 1.0.93 = dekorasi primitif panduan, tanpa mesin relief Klein): tema Phosphor CRT FASE 1/2 (`PhosphorCrt.kt` + `PhosphorTheme.kt`) dan FASE 2/2 (wiring:
 * `VcThemeId.PHOSPHOR_CRT`, `PhosphorWiring.kt`, pagar sumber titik sambung). Pelukis `DrawScope` butuh Compose runtime sehingga hanya
 * dipagari lewat teks sumber. Mengunci token panduan
 * `phosphor-crt-agnostic-system.txt`, anggaran kontras (teks >= 4,5:1, ikon/garis aktif >= 3:1), peran skema M3, geometri scanline
 * dan vignette (hanya menggelapkan, memori tile kecil), katalog komponen, serta pagar sumber (berkas murni, tanpa efek berat).
 */
class PhosphorCrtTest {

    private val densities = listOf(1f, 1.5f, 2f, 2.625f, 3f, 3.5f, 4f)
    private val legacyKeys = listOf("classic", "glass_burgundy", "cosmic_orange", "klein", "relief_burgundy", "relief_emerald", "relief_mono")

    private fun contrast(a: Int, b: Int): Double = GlassReadability.contrast(a, b)

    private fun source(name: String): String? = sourceRel("ui/theme/$name")

    private fun sourceRel(rel: String): String? {
        val module = listOf(File("."), File("app")).firstOrNull { File(it, "src/main/java").isDirectory } ?: return null
        val file = File(module, "src/main/java/com/voltcare/app/$rel")
        return if (file.isFile) file.readText() else null
    }

    // ---- Token panduan ----

    @Test
    fun tokenPersisSamaDenganPanduan() {
        assertEquals(0x0B0F0E, PhosphorTone.BG_CANVAS)
        assertEquals(0x131917, PhosphorTone.BG_SURFACE)
        assertEquals(0x1A221F, PhosphorTone.BG_ELEVATED)
        assertEquals(0x070A09, PhosphorTone.BG_RECESSED)
        assertEquals(0xCBE8DB, PhosphorTone.INK_BRIGHT)
        assertEquals(0x84BCA2, PhosphorTone.INK_PRIMARY)
        assertEquals(0x567367, PhosphorTone.INK_SECONDARY)
        assertEquals(0x34473F, PhosphorTone.INK_MUTED)
        assertEquals(0x84BCA2, PhosphorTone.ACCENT_PHOSPHOR)
        assertEquals(0xC99A63, PhosphorTone.ACCENT_AMBER)
        assertEquals(0x1F2925, PhosphorTone.BORDER_SUBTLE)
        assertEquals(0x31423B, PhosphorTone.BORDER_STRONG)
        assertEquals(0.22f, PhosphorTone.GLOW_ALPHA, 0f)
        assertEquals(2f, PhosphorTone.RADIUS_SM_DP, 0f)
        assertEquals(4f, PhosphorTone.RADIUS_MD_DP, 0f)
        assertEquals(0xFF453A, PhosphorTone.ERROR) // = VcRedDark
    }

    @Test
    fun turunanTokenSesuaiRumus() {
        fun wash(rgb: Int, alpha: Float): Int = GlassReadability.blend((rgb and 0xFFFFFF) or (Math.round(alpha * 255f) shl 24), PhosphorTone.BG_ELEVATED)
        assertEquals(wash(PhosphorTone.ACCENT_PHOSPHOR, 0.14f), PhosphorTone.PHOSPHOR_WASH)
        assertEquals(wash(PhosphorTone.ACCENT_AMBER, 0.14f), PhosphorTone.AMBER_WASH)
        assertEquals(wash(PhosphorTone.ERROR, 0.22f), PhosphorTone.ERROR_WASH)
        fun deep(shift: Int): Int = Math.round(((PhosphorTone.ACCENT_PHOSPHOR shr shift) and 0xFF) * 0.45f)
        assertEquals((deep(16) shl 16) or (deep(8) shl 8) or deep(0), PhosphorTone.PHOSPHOR_DEEP)
    }

    @Test
    fun tanggaPermukaanDanTintaTerurutLuminansi() {
        // Kontras terhadap tinta terang makin kecil seiring permukaan makin terang: recessed < canvas < surface < elevated.
        val ink = PhosphorTone.INK_BRIGHT
        val ladder = listOf(PhosphorTone.BG_RECESSED, PhosphorTone.BG_CANVAS, PhosphorTone.BG_SURFACE, PhosphorTone.BG_ELEVATED)
        for (i in 1 until ladder.size) assertTrue("tangga permukaan harus naik", contrast(ink, ladder[i - 1]) > contrast(ink, ladder[i]))
        // Tinta makin redup: bright > primary > secondary > muted (di atas kanvas).
        val inks = listOf(PhosphorTone.INK_BRIGHT, PhosphorTone.INK_PRIMARY, PhosphorTone.INK_SECONDARY, PhosphorTone.INK_MUTED)
        for (i in 1 until inks.size) {
            assertTrue("tangga tinta harus turun", contrast(inks[i - 1], PhosphorTone.BG_CANVAS) > contrast(inks[i], PhosphorTone.BG_CANVAS))
        }
    }

    // ---- Anggaran kontras ----

    @Test
    fun teksUtamaDanSekunderAppMemenuhiAaDiSemuaPermukaan() {
        for (surface in PhosphorReadability.NEUTRALS) {
            for (ink in listOf(PhosphorTone.INK_BRIGHT, PhosphorTone.INK_PRIMARY, PhosphorTone.ACCENT_AMBER, PhosphorTone.ERROR)) {
                assertTrue(
                    "teks ${Integer.toHexString(ink)} di ${Integer.toHexString(surface)} >= 4,5:1 (${contrast(ink, surface)})",
                    contrast(ink, surface) >= PhosphorReadability.AA_MIN_CONTRAST
                )
            }
        }
    }

    @Test
    fun tintaSekunderHanyaUntukUiBukanTeksDanMutedDekoratif() {
        for (surface in PhosphorReadability.NEUTRALS) {
            assertTrue("ikon/garis aktif >= 3:1", contrast(PhosphorTone.INK_SECONDARY, surface) >= PhosphorReadability.UI_MIN_CONTRAST)
            assertTrue("INK_SECONDARY memang di bawah AA teks (jangan dijadikan teks)", contrast(PhosphorTone.INK_SECONDARY, surface) < PhosphorReadability.AA_MIN_CONTRAST)
            assertTrue("INK_MUTED dekoratif < 3:1", contrast(PhosphorTone.INK_MUTED, surface) < PhosphorReadability.UI_MIN_CONTRAST)
        }
        assertFalse("teks sekunder app bukan INK_SECONDARY", PhosphorSchemeRoles.ON_SURFACE_VARIANT == PhosphorTone.INK_SECONDARY)
        assertFalse("teks sekunder app bukan INK_MUTED", PhosphorSchemeRoles.ON_SURFACE_VARIANT == PhosphorTone.INK_MUTED)
        for (c in PhosphorComponent.entries) assertFalse("${c.name}: isi bukan INK_MUTED", c.contentRgb == PhosphorTone.INK_MUTED)
    }

    @Test
    fun glowMenjagaKontrasDiPermukaanYangDiizinkan() {
        assertEquals(3, PhosphorSpec.GLOW_SURFACES.size)
        assertFalse("elevasi tinggi tak boleh ber-glow", PhosphorTone.BG_ELEVATED in PhosphorSpec.GLOW_SURFACES)
        for (surface in PhosphorSpec.GLOW_SURFACES) {
            val phosphorGlow = PhosphorReadability.glowSurface(PhosphorTone.ACCENT_PHOSPHOR, surface)
            val amberGlow = PhosphorReadability.glowSurface(PhosphorTone.ACCENT_AMBER, surface)
            assertTrue("INK_PRIMARY di glow fosfor", contrast(PhosphorTone.INK_PRIMARY, phosphorGlow) >= PhosphorReadability.AA_MIN_CONTRAST)
            assertTrue("INK_BRIGHT di glow fosfor", contrast(PhosphorTone.INK_BRIGHT, phosphorGlow) >= PhosphorReadability.AA_MIN_CONTRAST)
            assertTrue("amber di glow amber", contrast(PhosphorTone.ACCENT_AMBER, amberGlow) >= PhosphorReadability.AA_MIN_CONTRAST)
            assertTrue("INK_BRIGHT di glow amber", contrast(PhosphorTone.INK_BRIGHT, amberGlow) >= PhosphorReadability.AA_MIN_CONTRAST)
        }
        // Alasan elevasi tinggi dilarang: amber di glow amber di atas BG_ELEVATED gagal AA.
        val amberOnElevated = PhosphorReadability.glowSurface(PhosphorTone.ACCENT_AMBER, PhosphorTone.BG_ELEVATED)
        assertTrue(contrast(PhosphorTone.ACCENT_AMBER, amberOnElevated) < PhosphorReadability.AA_MIN_CONTRAST)
    }

    @Test
    fun katalogKomponenIsiTerbacaDiPermukaanSendiri() {
        assertEquals(8, PhosphorComponent.entries.size)
        for (c in PhosphorComponent.entries) {
            val min = if (c == PhosphorComponent.SLIDER || c == PhosphorComponent.LED) PhosphorReadability.UI_MIN_CONTRAST else PhosphorReadability.AA_MIN_CONTRAST
            assertTrue("${c.name} isi vs permukaan >= $min", contrast(c.contentRgb, c.surfaceRgb) >= min)
            assertTrue("${c.name} radius <= RADIUS_MD", c.radiusDp <= PhosphorTone.RADIUS_MD_DP)
        }
        assertEquals("hanya layar dan lampu yang ber-glow", setOf(PhosphorComponent.DISPLAY, PhosphorComponent.LED), PhosphorComponent.entries.filter { it.glows }.toSet())
        for (c in PhosphorComponent.entries.filter { it.glows }) assertTrue("${c.name} di permukaan glow", c.surfaceRgb in PhosphorSpec.GLOW_SURFACES)
    }

    @Test
    fun tombolAktifTetapTerbaca() {
        val active = PhosphorTone.PHOSPHOR_WASH
        assertTrue(contrast(PhosphorTone.INK_BRIGHT, active) >= PhosphorReadability.AA_MIN_CONTRAST)
        assertTrue(contrast(PhosphorTone.INK_PRIMARY, active) >= PhosphorReadability.AA_MIN_CONTRAST)
        assertTrue(contrast(PhosphorTone.ACCENT_AMBER, PhosphorTone.AMBER_WASH) >= PhosphorReadability.AA_MIN_CONTRAST)
    }

    @Test
    fun statusMenjagaMaknaWarnaDanKontras() {
        assertEquals(PhosphorTone.ACCENT_PHOSPHOR, PhosphorStatus.GOOD.lampRgb)
        assertEquals(PhosphorTone.ACCENT_AMBER, PhosphorStatus.WARN.lampRgb)
        assertEquals(PhosphorTone.ERROR, PhosphorStatus.CRITICAL.lampRgb)
        assertEquals(PhosphorStatus.entries.size, PhosphorStatus.entries.map { it.lampRgb }.toSet().size)
        for (s in PhosphorStatus.entries) {
            for (surface in PhosphorReadability.NEUTRALS) {
                assertTrue("${s.name} di ${Integer.toHexString(surface)}", contrast(s.lampRgb, surface) >= PhosphorReadability.AA_MIN_CONTRAST)
            }
        }
        assertEquals(PhosphorTone.INK_MUTED, PhosphorStatus.LAMP_OFF_RGB)
    }

    @Test
    fun pasanganSkemaM3MemenuhiAa() {
        val pairs = listOf(
            "onPrimary" to (PhosphorSchemeRoles.ON_PRIMARY to PhosphorSchemeRoles.PRIMARY),
            "onPrimaryContainer" to (PhosphorSchemeRoles.ON_PRIMARY_CONTAINER to PhosphorSchemeRoles.PRIMARY_CONTAINER),
            "onSecondary" to (PhosphorSchemeRoles.ON_SECONDARY to PhosphorSchemeRoles.SECONDARY),
            "onSecondaryContainer" to (PhosphorSchemeRoles.ON_SECONDARY_CONTAINER to PhosphorSchemeRoles.SECONDARY_CONTAINER),
            "onTertiary" to (PhosphorSchemeRoles.ON_TERTIARY to PhosphorSchemeRoles.TERTIARY),
            "onTertiaryContainer" to (PhosphorSchemeRoles.ON_TERTIARY_CONTAINER to PhosphorSchemeRoles.TERTIARY_CONTAINER),
            "onBackground" to (PhosphorSchemeRoles.ON_BACKGROUND to PhosphorSchemeRoles.BACKGROUND),
            "onSurface" to (PhosphorSchemeRoles.ON_SURFACE to PhosphorSchemeRoles.SURFACE),
            "onSurfaceVariant" to (PhosphorSchemeRoles.ON_SURFACE_VARIANT to PhosphorSchemeRoles.SURFACE_VARIANT),
            "inverseOnSurface" to (PhosphorSchemeRoles.INVERSE_ON_SURFACE to PhosphorSchemeRoles.INVERSE_SURFACE),
            "inversePrimary" to (PhosphorSchemeRoles.INVERSE_PRIMARY to PhosphorSchemeRoles.INVERSE_SURFACE),
            "onError" to (PhosphorSchemeRoles.ON_ERROR to PhosphorSchemeRoles.ERROR),
            "onErrorContainer" to (PhosphorSchemeRoles.ON_ERROR_CONTAINER to PhosphorSchemeRoles.ERROR_CONTAINER)
        )
        for ((name, pair) in pairs) {
            assertTrue("$name >= 4,5:1 (${contrast(pair.first, pair.second)})", contrast(pair.first, pair.second) >= PhosphorReadability.AA_MIN_CONTRAST)
        }
        val containers = listOf(
            PhosphorSchemeRoles.CONTAINER_LOWEST, PhosphorSchemeRoles.CONTAINER_LOW, PhosphorSchemeRoles.CONTAINER,
            PhosphorSchemeRoles.CONTAINER_HIGH, PhosphorSchemeRoles.CONTAINER_HIGHEST
        )
        for (surface in containers) {
            for (ink in listOf(PhosphorSchemeRoles.ON_SURFACE, PhosphorSchemeRoles.ON_SURFACE_VARIANT, PhosphorSchemeRoles.PRIMARY, PhosphorSchemeRoles.SECONDARY, PhosphorSchemeRoles.ERROR)) {
                assertTrue("peran teks ${Integer.toHexString(ink)} di wadah ${Integer.toHexString(surface)}", contrast(ink, surface) >= PhosphorReadability.AA_MIN_CONTRAST)
            }
            assertTrue("outline kontrol >= 3:1", contrast(PhosphorSchemeRoles.OUTLINE, surface) >= PhosphorReadability.UI_MIN_CONTRAST)
        }
        assertFalse("pemisah dekoratif bukan outline kontrol", PhosphorSchemeRoles.OUTLINE_VARIANT == PhosphorSchemeRoles.OUTLINE)
    }

    @Test
    fun bevelCekungGelapDiAtasKiriTerangDiBawahKanan() {
        val surface = PhosphorTone.BG_SURFACE
        assertTrue("bevel gelap lebih gelap dari permukaan", contrast(PhosphorTone.INK_BRIGHT, PhosphorSpec.BEVEL_DARK_RGB) > contrast(PhosphorTone.INK_BRIGHT, surface))
        assertTrue("bevel terang lebih terang dari permukaan", contrast(PhosphorTone.INK_BRIGHT, PhosphorSpec.BEVEL_LIGHT_RGB) < contrast(PhosphorTone.INK_BRIGHT, surface))
        assertTrue(PhosphorSpec.BEVEL_DEPTH_DP in 1f..2f)
        assertTrue(PhosphorSpec.BEVEL_DARK_ALPHA in 0f..1f && PhosphorSpec.BEVEL_LIGHT_ALPHA in 0f..1f)
        assertTrue(PhosphorSpec.BEVEL_DARK_RGB != PhosphorSpec.BEVEL_LIGHT_RGB)
    }

    // ---- Scanline ----

    @Test
    fun scanlineTileValidDiSemuaDensitas() {
        for (d in densities) {
            val pitch = PhosphorScan.pitchPx(d)
            val thick = PhosphorScan.thicknessPx(d)
            assertTrue("pitch >= 2 px", pitch >= 2)
            assertTrue("1 <= tebal < pitch @$d", thick >= 1 && thick < pitch)
            val rows = PhosphorScan.tileRows(d)
            assertEquals(pitch, rows.size)
            assertEquals("baris gelap = ketebalan", thick, rows.count { it == 255 })
            assertTrue("mask hanya 0/255", rows.all { it == 0 || it == 255 })
            assertEquals("baris gelap = baris terakhir tile", 255, rows.last())
            assertEquals(0, rows.first())
            assertTrue("tile <= anggaran @$d", PhosphorScan.tileBytes(d) <= PhosphorScan.TILE_BYTES_BUDGET)
            assertEquals(pitch.toLong() * PhosphorScan.TILE_WIDTH_PX * 4, PhosphorScan.tileBytes(d))
        }
    }

    @Test
    fun scanlineNonIntrusifDanPitchMengikutiDensitas() {
        for (d in densities) {
            assertTrue("rata-rata penggelapan <= batas @$d", PhosphorScan.meanDarken(d) <= PhosphorScan.MAX_MEAN_DARKEN)
            assertTrue(PhosphorScan.meanDarken(d) > 0f)
        }
        for (i in 1 until densities.size) assertTrue("pitch tak menyusut saat densitas naik", PhosphorScan.pitchPx(densities[i]) >= PhosphorScan.pitchPx(densities[i - 1]))
        assertEquals(9, PhosphorScan.pitchPx(3f))
        assertEquals(3, PhosphorScan.thicknessPx(3f))
        assertEquals(0, PhosphorScan.lineCount(-5, 2f))
        assertEquals(0, PhosphorScan.lineCount(0, 2f))
        assertEquals(1, PhosphorScan.lineCount(1, 2f))
        assertEquals(2, PhosphorScan.lineCount(7, 2f)) // pitch 6 px
        assertTrue("layar penuh tanpa tile tetap < 1000 garis", PhosphorScan.lineCount(2400, 2.625f) < 1000)
    }

    // ---- Vignette ----

    @Test
    fun vignetteMonotonHanyaMenggelapkanDanTengahJernih() {
        val stops = PhosphorVignette.STOPS
        assertEquals(0f, stops.first().first, 0f)
        assertEquals(1f, stops.last().first, 0f)
        for (i in 1 until stops.size) {
            assertTrue("fraksi naik", stops[i].first > stops[i - 1].first)
            assertTrue("alfa tak turun", stops[i].second >= stops[i - 1].second)
        }
        assertEquals(0f, PhosphorVignette.alphaAt(0f), 0f)
        assertEquals(0f, PhosphorVignette.alphaAt(PhosphorVignette.CLEAR_UNTIL), 0f)
        assertEquals(PhosphorVignette.EDGE_ALPHA, PhosphorVignette.alphaAt(1f), 1e-6f)
        assertEquals("di luar rentang dijepit", PhosphorVignette.alphaAt(5f), PhosphorVignette.alphaAt(1f), 0f)
        assertEquals(0f, PhosphorVignette.alphaAt(-1f), 0f)
        assertTrue(PhosphorVignette.EDGE_ALPHA <= PhosphorVignette.MAX_ALPHA)
        var previous = -1f
        for (step in 0..100) {
            val a = PhosphorVignette.alphaAt(step / 100f)
            assertTrue("alfa dalam 0..MAX", a >= 0f && a <= PhosphorVignette.MAX_ALPHA)
            assertTrue("tanpa lonjakan turun", a >= previous)
            previous = a
        }
    }

    @Test
    fun fraksiVignetteSudutSatuDanTepiTengahLebihTerang() {
        val w = 360f
        val h = 120f
        assertEquals(0f, PhosphorVignette.fractionOf(0f, 0f, w, h), 0f)
        assertEquals(1f, PhosphorVignette.fractionOf(w / 2f, h / 2f, w, h), 1e-5f)
        assertEquals(0f, PhosphorVignette.fractionOf(5f, 5f, 0f, 0f), 0f)
        val corner = PhosphorVignette.alphaAt(PhosphorVignette.fractionOf(w / 2f, h / 2f, w, h))
        val topMid = PhosphorVignette.alphaAt(PhosphorVignette.fractionOf(0f, h / 2f, w, h))
        assertTrue("tengah sisi pendek lebih jernih dari sudut", topMid < corner)
    }

    // ---- Identitas ----

    @Test
    fun identitasUnikDanFontGenerik() {
        assertEquals("phosphor_crt", PhosphorSpec.KEY)
        assertFalse(PhosphorSpec.KEY in legacyKeys)
        assertTrue(PhosphorSpec.LABEL.isNotBlank() && PhosphorSpec.TAGLINE.isNotBlank())
        assertEquals(3, PhosphorSpec.SWATCH_ARGB.size)
        for (c in PhosphorSpec.SWATCH_ARGB) assertEquals("kotak pratinjau opak", 0xFFL, (c shr 24) and 0xFF)
        assertEquals("monospace", PhosphorSpec.MONO_FAMILY)
        assertEquals("sans-serif", PhosphorSpec.SANS_FAMILY)
    }

    // ---- Pagar sumber ----

    @Test
    fun berkasTokenMurniTanpaComposeDanEfekBerat() {
        val text = source("PhosphorCrt.kt") ?: return
        val forbidden = listOf("androidx", "import android.", "RenderEffect", "BlurMaskFilter", ".shadow(", "Brush.", "Shader", "0xFFFFFFFF", "Color.White")
        for (word in forbidden) assertFalse("PhosphorCrt.kt tak boleh memuat $word", text.contains(word))
    }

    @Test
    fun berkasTemaTanpaEfekBeratDanHanyaSatuDeklarasiTingkatAtasSkema() {
        val text = source("PhosphorTheme.kt") ?: return
        for (word in listOf("RenderEffect", "BlurMaskFilter", "Modifier.blur(", "Shader", ".shadow(")) {
            assertFalse("PhosphorTheme.kt tak boleh memuat $word", text.contains(word))
        }
        val topLevel = text.lines().filter { it.startsWith("internal val ") || it.startsWith("val ") || it.startsWith("fun ") || it.startsWith("internal fun ") || it.startsWith("private fun ") }
        assertEquals("hanya skema yang tingkat atas (hindari sirkularitas statis)", 1, topLevel.size)
        assertTrue(topLevel.single().startsWith("internal val PhosphorColorScheme"))
        for (name in listOf("primary", "onPrimary", "surface", "onSurface", "onSurfaceVariant", "outline", "error", "surfaceContainerHighest")) {
            assertTrue("skema harus mengisi $name", text.contains("$name = Color("))
        }
    }

    // ---- Fase 2: wiring ----

    @Test
    fun temaPhosphorTerdaftarDiVcThemeIdTanpaMenyentuhTemaLama() {
        assertEquals(8, VcThemeId.entries.size)
        assertEquals(PhosphorSpec.KEY, VcThemeId.PHOSPHOR_CRT.key)
        assertEquals(VcThemeId.PHOSPHOR_CRT, VcThemeId.fromKey(PhosphorSpec.KEY))
        assertEquals(1, VcThemeId.entries.count { it.key == PhosphorSpec.KEY })
        assertEquals(PhosphorSpec.LABEL, VcThemeId.PHOSPHOR_CRT.label)
        assertEquals(PhosphorSpec.TAGLINE, VcThemeId.PHOSPHOR_CRT.tagline)
        assertEquals(PhosphorSpec.SWATCH_ARGB, VcThemeId.PHOSPHOR_CRT.swatchArgb)
        assertNull("Phosphor bukan tema relief", VcThemeId.PHOSPHOR_CRT.reliefFamily)
        for (key in legacyKeys) assertTrue("tema lama utuh: $key", VcThemeId.fromKey(key).key == key)
        assertEquals(VcThemeId.CLASSIC, VcThemeId.fromKey("phosphor_hilang"))
    }

    @Test
    fun wiringPhosphorTersambungKeTemaKartuNavbarDanDashboard() {
        val theme = source("Theme.kt") ?: return
        val card = sourceRel("ui/components/VcComponents.kt") ?: return
        val nav = sourceRel("ui/components/DepthNavBar.kt") ?: return
        // Batch 1.0.108: tombol Aksi Cepat ada di DashboardSheet, angka layar/hero di DashboardScreen: dibaca sebagai satu sumber.
        val dash = (sourceRel("ui/screens/dashboard/DashboardScreen.kt") ?: return) + (sourceRel("ui/screens/dashboard/DashboardSheet.kt") ?: "")
        assertTrue("entri tema", theme.contains("PHOSPHOR_CRT(PhosphorSpec.KEY"))
        assertTrue("vcIsPhosphor ada", theme.contains("fun vcIsPhosphor()"))
        assertTrue("skema/tipografi/bentuk Phosphor dipilih", theme.contains("phosphor -> PhosphorColorScheme") && theme.contains("PhosphorTypography") && theme.contains("PhosphorM3Shapes"))
        assertTrue("tile scanline hanya dibake saat aktif", theme.contains("if (phosphor) remember(density)") && theme.contains("LocalPhosphorScan provides scan"))
        assertTrue("ikon bar terang saat Phosphor", theme.contains("!phosphor"))
        assertTrue("VcCard bercabang ke PhosphorCard", card.contains("if (vcIsPhosphor())") && card.contains("PhosphorCard("))
        assertTrue("navbar punya palet + badan + sumur Phosphor", nav.contains("PhosphorNavColors") && nav.contains("phosphorNavBody(") && nav.contains("drawPhosphorNavWell("))
        assertTrue("Dashboard: tombol crt-btn + angka layar + wash hero translusen", dash.contains("PhosphorButton(") && dash.contains("phosphorDisplay(") && dash.contains("|| vcIsPhosphor()"))
    }

    @Test
    fun berkasWiringTanpaEfekBeratDanSatuOperasiScanlinePerPanel() {
        val text = source("PhosphorWiring.kt") ?: return
        for (word in listOf("RenderEffect", "BlurMaskFilter", "Modifier.blur(", ".shadow(", "0xFFFFFFFF", "Color.White")) {
            assertFalse("PhosphorWiring.kt tak boleh memuat $word", text.contains(word))
        }
        assertEquals("scanline = SATU operasi gambar per pelukis: panel, latar layar, layar cekung, badan navbar", 4, Regex("""drawRect\(brush = scan\)""").findAll(text).count())
        assertTrue("tile diulang di dua sumbu", text.contains("TileMode.Repeated, TileMode.Repeated"))
        assertEquals("glow teks hanya lewat phosphorDisplay", 1, Regex("""\bShadow\(""").findAll(text).count())
        assertEquals("scanline dibake lewat satu fungsi", 1, Regex("""fun phosphorScanBrush\(""").findAll(text).count())
        assertTrue("memakai tile/vignette dari spesifikasi murni", text.contains("PhosphorScan.tileRows(") && text.contains("PhosphorVignette.STOPS"))
    }

    // ---- Batch 1.0.93: dekorasi primitif panduan (tanpa mesin relief Klein) ----

    @Test
    fun hiasanSkalaDanLampuDeterministikDanTidakMenabrakSiku() {
        assertFalse(PhosphorDecor.visible(120f, 100f))
        assertFalse(PhosphorDecor.visible(300f, 40f))
        assertTrue(PhosphorDecor.visible(160f, 64f))
        for (w in listOf(160f, 200f, 360f, 411f)) {
            val ticks = PhosphorDecor.ticks(w)
            assertTrue("[$w] ada skala", ticks.isNotEmpty())
            assertTrue(ticks.all { it.xDp >= PhosphorDecor.TICK_START_DP && it.xDp <= w - PhosphorDecor.TICK_END_MARGIN_DP })
            assertEquals(PhosphorDecor.TICK_LONG_DP, ticks[0].lengthDp, 0f)
            assertTrue(ticks.withIndex().all { (i, t) -> t.lengthDp == if (i % PhosphorDecor.TICK_LONG_EVERY == 0) PhosphorDecor.TICK_LONG_DP else PhosphorDecor.TICK_SHORT_DP })
            val leds = PhosphorDecor.leds(12345, w)
            assertEquals(PhosphorDecor.LED_COUNT, leds.size)
            val cornerLeft = w - PhosphorFrame.CORNER_INSET_DP - PhosphorFrame.CORNER_ARM_DP
            for (led in leds) {
                assertTrue("lampu tak menimpa skala", led.xDp - PhosphorDecor.LED_RADIUS_DP > w - PhosphorDecor.TICK_END_MARGIN_DP - 8f)
                assertTrue("lampu tak menimpa siku kanan-atas", led.xDp + PhosphorDecor.LED_RADIUS_DP < cornerLeft || led.yDp - PhosphorDecor.LED_RADIUS_DP > PhosphorFrame.CORNER_INSET_DP + 1f)
                assertTrue("hiasan atas hanya di pita atas panel", led.yDp + PhosphorDecor.LED_RADIUS_DP < 12f)
            }
        }
        assertEquals(PhosphorDecor.leds(7, 300f).map { it.state }, PhosphorDecor.leds(7, 300f).map { it.state })
        val variety = (0 until 200).map { PhosphorDecor.leds(it * 7919, 300f).map { l -> l.state } }.toSet()
        assertTrue("status lampu bervariasi antarkartu", variety.size >= 8)
        assertTrue("kedua warna menyala muncul", variety.flatten().containsAll(listOf(PhosphorLedState.LIT_PHOSPHOR, PhosphorLedState.LIT_AMBER, PhosphorLedState.OFF)))
    }

    @Test
    fun bingkaiSikuDanGridTitikMasukAkalDanDibatasi() {
        assertFalse(PhosphorFrame.visible(79f, 100f))
        assertFalse(PhosphorFrame.visible(200f, 47f))
        assertTrue(PhosphorFrame.visible(80f, 48f))
        for (len in listOf(48f, 100f, 360f, 411f, 2000f)) {
            val axis = PhosphorFrame.gridAxis(len)
            assertTrue(axis.all { it >= PhosphorFrame.GRID_MARGIN_DP && it <= len - PhosphorFrame.GRID_MARGIN_DP })
            assertTrue("monoton naik langkah tetap", axis.zipWithNext().all { (a, b) -> b - a == PhosphorFrame.GRID_STEP_DP })
        }
        assertTrue("panel kecil tetap punya titik", PhosphorFrame.gridCount(80f, 48f) > 0)
        assertTrue("lengan siku tak melebihi setengah panel terkecil", PhosphorFrame.CORNER_ARM_DP * 2f + PhosphorFrame.CORNER_INSET_DP * 2f <= PhosphorFrame.MIN_HEIGHT_DP / 2f)
        assertTrue(PhosphorFrame.GRID_MAX_POINTS in 100..2000)
        assertTrue("alfa grid dekoratif, tidak terang", PhosphorFrame.GRID_ALPHA <= 0.6f)
    }

    @Test
    fun garisPembatasTerminalPutusPutusMenutupPanjang() {
        assertTrue(PhosphorRule.dashStarts(0f).isEmpty())
        val starts = PhosphorRule.dashStarts(100f)
        assertEquals(0f, starts.first(), 0f)
        assertTrue(starts.zipWithNext().all { (a, b) -> b - a == PhosphorRule.DASH_DP + PhosphorRule.GAP_DP })
        assertTrue("garis terakhir mulai di dalam panjang", starts.last() < 100f)
        assertTrue("garis terakhir tak lebih dari satu periode dari ujung", 100f - starts.last() <= PhosphorRule.DASH_DP + PhosphorRule.GAP_DP)
    }

    @Test
    fun lencanaBerbentukKurungDanTeksHurufBesar() {
        assertTrue("[ ]: lengan siku positif dan lebih pendek dari lencana terkecil", PhosphorBadgeSpec.ARM_DP > 0f && PhosphorBadgeSpec.ARM_DP * 2f < PhosphorBadgeSpec.PAD_H_DP * 2f + PhosphorBadgeSpec.LED_DP)
        assertEquals("BAIK", PhosphorBadgeSpec.label("Baik"))
        assertEquals("STEREO", PhosphorBadgeSpec.label("stereo"))
        for (status in PhosphorStatus.entries) {
            assertTrue("teks lencana ${status.name} terbaca di latar cekung", contrast(status.lampRgb, PhosphorTone.BG_RECESSED) >= PhosphorReadability.AA_MIN_CONTRAST)
        }
    }

    @Test
    fun tombolMekanisTetapTerbacaDiKeduaKeadaan() {
        assertTrue(PhosphorButtonSpec.MIN_HEIGHT_DP >= 40f)
        assertTrue("geser tekan kecil (1 dp)", PhosphorButtonSpec.PRESS_SHIFT_DP in 0.5f..2f)
        assertTrue("diam: tinta fosfor di BG_ELEVATED", contrast(PhosphorTone.INK_PRIMARY, PhosphorTone.BG_ELEVATED) >= PhosphorReadability.AA_MIN_CONTRAST)
        assertTrue("ditekan: tinta fosfor di wash fosfor", contrast(PhosphorTone.INK_PRIMARY, PhosphorTone.PHOSPHOR_WASH) >= PhosphorReadability.AA_MIN_CONTRAST)
        assertTrue("ditekan: tinta terang di wash fosfor", contrast(PhosphorTone.INK_BRIGHT, PhosphorTone.PHOSPHOR_WASH) >= PhosphorReadability.AA_MIN_CONTRAST)
        assertTrue("garis aktif fosfor >= 3:1 di BG_ELEVATED", contrast(PhosphorTone.ACCENT_PHOSPHOR, PhosphorTone.BG_ELEVATED) >= PhosphorReadability.UI_MIN_CONTRAST)
    }

    @Test
    fun gridKanvasDanPenggarisHanyaDekoratifDanHemat() {
        val lines = PhosphorBackdropSpec.gridLines(411f)
        assertEquals(0f, lines.first(), 0f)
        assertTrue(lines.zipWithNext().all { (a, b) -> b - a == PhosphorBackdropSpec.GRID_DP })
        assertTrue("grid kanvas samar", PhosphorBackdropSpec.GRID_ALPHA <= 0.35f)
        assertTrue(PhosphorBackdropSpec.RULER_LONG_DP > PhosphorBackdropSpec.RULER_SHORT_DP)
        assertTrue(PhosphorScreenSpec.CROSS_ALPHA <= 0.7f && PhosphorScreenSpec.EDGE_TICK_STEP_DP > PhosphorScreenSpec.EDGE_TICK_DP)
    }

    // ---- Pagar sumber Batch 1.0.93 ----

    @Test
    fun wiringPhosphorTidakMemakaiMesinReliefKlein() {
        val wiring = source("PhosphorWiring.kt") ?: return
        for (api in listOf("kleinSlabPaint(", "drawKleinSlabBack(", "drawKleinSlabFrame(", "KleinVariety", "kleinMarkPainter(", "drawKleinTies(", "kleinBackdropPaint(", "drawKleinBackdrop(", "drawKleinNavWell(", "KleinPushButton", "PhosphorRelief", "PhosphorOutline", "KleinSlabTier", "KleinTone")) {
            assertFalse("PhosphorWiring.kt tak boleh memakai $api (bukan Klein)", wiring.contains(api))
        }
        assertFalse("PhosphorCrt.kt tak memuat sisa relief", (source("PhosphorCrt.kt") ?: "").contains("Relief"))
    }

    @Test
    fun wiringPhosphorMenggambarPrimitifPanduanDenganUrutanBenar() {
        val wiring = source("PhosphorWiring.kt") ?: return
        for (fn in listOf("fun Modifier.phosphorPanel(", "fun Modifier.phosphorNavBody(", "fun DrawScope.drawPhosphorNavWell(", "fun Modifier.phosphorBadge(", "fun Modifier.phosphorScreen(", "fun Modifier.phosphorRule(", "fun PhosphorButton(", "fun PhosphorLamp(", "fun Modifier.phosphorBackdropLayer(")) {
            assertTrue("PhosphorWiring.kt harus mendefinisikan $fn", wiring.contains(fn))
        }
        val start = wiring.indexOf("onDrawWithContent {", wiring.indexOf("fun Modifier.phosphorPanel("))
        val body = wiring.substring(start, wiring.indexOf("fun PhosphorCard", start))
        val extrusion = body.indexOf("drawPhosphorExtrusion(")
        val face = body.indexOf("drawRect(face)")
        val tube = body.indexOf("drawRect(brush = tube)")
        val decor = body.indexOf("decor(this)")
        val scan = body.indexOf("drawRect(brush = scan)")
        val vignette = body.indexOf("drawRect(brush = vignette)")
        val content = body.indexOf("drawContent()")
        val frame = body.indexOf("drawPhosphorFrame(")
        assertTrue("urutan: ekstrusi mesin < wajah < tabung < hiasan < scanline < vignette < isi < bingkai mesin", extrusion in 0 until face && face < tube && tube < decor && decor < scan && scan < vignette && vignette < content && content < frame)
        val card = wiring.substring(wiring.indexOf("fun PhosphorCard("))
        assertTrue("modifier kartu: panel lalu klip 4 dp", card.indexOf(".phosphorPanel(") in 0 until card.indexOf(".clip(PhosphorShapes.Panel)"))
        assertTrue("tombol tanpa riak M3, peran Button", wiring.contains("indication = null") && wiring.contains("Role.Button"))
        assertTrue("hiasan memakai spesifikasi murni", wiring.contains("PhosphorFrame.gridAxis(") && wiring.contains("PhosphorDecor.ticks(") && wiring.contains("PhosphorRule.dashStarts(") && wiring.contains("PhosphorBackdropSpec.gridLines("))
        assertTrue("bahasa KTX", wiring.contains("createBitmap(") && !wiring.contains(".setPixel("))
    }

    @Test
    fun komponenBersamaBercabangKePhosphorDenganPrimitifPanduan() {
        val comps = sourceRel("ui/components/VcComponents.kt") ?: return
        // Batch 1.0.108: tombol Aksi Cepat ada di DashboardSheet, angka layar/hero di DashboardScreen: dibaca sebagai satu sumber.
        val dash = (sourceRel("ui/screens/dashboard/DashboardScreen.kt") ?: return) + (sourceRel("ui/screens/dashboard/DashboardSheet.kt") ?: "")
        val theme = source("Theme.kt") ?: return
        assertTrue("lencana = [ TEKS ] + lampu", comps.contains(".phosphorBadge(color)") && comps.contains("PhosphorLamp(color = color)") && comps.contains("PhosphorBadgeSpec.label("))
        assertTrue("pembatas terminal di divider, label kelompok, header", Regex("""phosphorRule\(\)""").findAll(comps).count() >= 3)
        assertTrue("Dashboard: tombol crt-btn sendiri, bukan tombol dorong Klein untuk Phosphor", dash.contains("PhosphorButton(") && dash.contains("if (vcIsKlein())") && !dash.contains("if (vcIsKlein() || vcIsPhosphor())"))
        assertTrue("Dashboard: layar cekung di belakang cincin", dash.contains("phosphorScreen()"))
        assertTrue("VcInsightCard: tombol aksi Phosphor = crt-btn (Batch 1.0.96)", comps.contains("PhosphorButton(onClick = onAction"))
        assertTrue("tema tak menyediakan keluarga relief khusus Phosphor", !theme.contains("PhosphorRelief") && theme.contains("LocalReliefFamily provides (family ?: ReliefFamilies.KLEIN)"))
        assertTrue("latar Phosphor dibungkus selalu", theme.contains("PhosphorBackdrop(enabled = phosphor)"))
        val scheme = source("PhosphorTheme.kt") ?: return
        assertTrue("skema Phosphor: background transparan agar kanvas tampak", scheme.contains("background = Color.Transparent"))
    }

    @Test
    fun wiringPhosphorMemakaiMesinDepthBersamaLewatAdaptorSendiri() {
        val wiring = source("PhosphorWiring.kt") ?: return
        for (api in listOf("PhosphorDepthTier.PANEL", "PhosphorDepthTier.HERO", "PhosphorDepthTier.ACTION", "PhosphorPanelGeometry.polygon(", "ReliefPush.state(", "drawPhosphorExtrusion(", "drawPhosphorFrame(")) {
            assertTrue("PhosphorWiring.kt harus memakai $api", wiring.contains(api))
        }
        for (api in listOf("ReliefFamilies", "ReliefFamily", "LocalReliefFamily", "ReliefSilhouette", "ReliefMotif", "ReliefOrnament", "KleinShape", "KleinShapes", "KleinOutlineGeometry")) {
            assertFalse("PhosphorWiring.kt tak boleh memakai $api (mesin bersama tanpa keluarga tema lain)", wiring.contains(api))
        }
        assertTrue("wajah panel tetap BG_SURFACE (galat merah di wajah mesin < 4,5:1)", wiring.contains("rgb(PhosphorTone.BG_SURFACE)") && !wiring.contains("PhosphorDepth.FOUNDATION.raised"))
        val depth = source("PhosphorDepth.kt") ?: return
        assertFalse("PhosphorDepth.kt tak merujuk Klein/keluarga relief", depth.contains("Klein") || depth.contains("ReliefFamil"))
    }
}

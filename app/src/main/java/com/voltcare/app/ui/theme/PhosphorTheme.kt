package com.voltcare.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Batch 1.0.90 (tema Phosphor CRT, FASE 1/2): palet Compose + skema warna M3 dari token murni `PhosphorCrt.kt`. Belum dipakai UI mana
 * pun (fase 2 = `VcThemeId.PHOSPHOR_CRT`, panel/bar/badge/display/tombol/lampu/fader/daftar). Satu sumber angka = `PhosphorTone` dan
 * `PhosphorSchemeRoles` (diuji JVM murni); berkas ini hanya membungkusnya jadi `Color`. Sengaja satu-satunya deklarasi tingkat atas
 * berkas ini adalah [PhosphorColorScheme] dan palet ada di objek terpisah, agar urutan inisialisasi statis tidak melingkar (pelajaran
 * SpotBugs `IC_INIT_CIRCULARITY` Batch 1.0.77).
 */
internal object PhosphorPalette {
    private fun rgb(value: Int): Color = Color(0xFF000000.toInt() or value)

    val Canvas = rgb(PhosphorTone.BG_CANVAS)
    val Surface = rgb(PhosphorTone.BG_SURFACE)
    val Elevated = rgb(PhosphorTone.BG_ELEVATED)
    val Recessed = rgb(PhosphorTone.BG_RECESSED)
    val InkBright = rgb(PhosphorTone.INK_BRIGHT)
    val InkPrimary = rgb(PhosphorTone.INK_PRIMARY)
    val InkSecondary = rgb(PhosphorTone.INK_SECONDARY)
    val InkMuted = rgb(PhosphorTone.INK_MUTED)
    val Phosphor = rgb(PhosphorTone.ACCENT_PHOSPHOR)
    val Amber = rgb(PhosphorTone.ACCENT_AMBER)
    val BorderSubtle = rgb(PhosphorTone.BORDER_SUBTLE)
    val BorderStrong = rgb(PhosphorTone.BORDER_STRONG)
    val GlowPhosphor = Phosphor.copy(alpha = PhosphorTone.GLOW_ALPHA)
    val GlowAmber = Amber.copy(alpha = PhosphorTone.GLOW_ALPHA)
}

/** Skema warna gelap tema Phosphor CRT. `background` TRANSPARAN sejak Batch 1.0.92 (kanvas digambar `PhosphorBackdrop`). */
internal val PhosphorColorScheme = darkColorScheme(
    primary = Color(0xFF000000.toInt() or PhosphorSchemeRoles.PRIMARY),
    onPrimary = Color(0xFF000000.toInt() or PhosphorSchemeRoles.ON_PRIMARY),
    primaryContainer = Color(0xFF000000.toInt() or PhosphorSchemeRoles.PRIMARY_CONTAINER),
    onPrimaryContainer = Color(0xFF000000.toInt() or PhosphorSchemeRoles.ON_PRIMARY_CONTAINER),
    inversePrimary = Color(0xFF000000.toInt() or PhosphorSchemeRoles.INVERSE_PRIMARY),
    secondary = Color(0xFF000000.toInt() or PhosphorSchemeRoles.SECONDARY),
    onSecondary = Color(0xFF000000.toInt() or PhosphorSchemeRoles.ON_SECONDARY),
    secondaryContainer = Color(0xFF000000.toInt() or PhosphorSchemeRoles.SECONDARY_CONTAINER),
    onSecondaryContainer = Color(0xFF000000.toInt() or PhosphorSchemeRoles.ON_SECONDARY_CONTAINER),
    tertiary = Color(0xFF000000.toInt() or PhosphorSchemeRoles.TERTIARY),
    onTertiary = Color(0xFF000000.toInt() or PhosphorSchemeRoles.ON_TERTIARY),
    tertiaryContainer = Color(0xFF000000.toInt() or PhosphorSchemeRoles.TERTIARY_CONTAINER),
    onTertiaryContainer = Color(0xFF000000.toInt() or PhosphorSchemeRoles.ON_TERTIARY_CONTAINER),
    // Batch 1.0.92: TRANSPARAN seperti tema relief; kanvas opak digambar `PhosphorBackdrop` (latar sumur + kaca CRT), kalau tidak Scaffold menutupnya.
    background = Color.Transparent,
    onBackground = Color(0xFF000000.toInt() or PhosphorSchemeRoles.ON_BACKGROUND),
    surface = Color(0xFF000000.toInt() or PhosphorSchemeRoles.SURFACE),
    onSurface = Color(0xFF000000.toInt() or PhosphorSchemeRoles.ON_SURFACE),
    surfaceVariant = Color(0xFF000000.toInt() or PhosphorSchemeRoles.SURFACE_VARIANT),
    onSurfaceVariant = Color(0xFF000000.toInt() or PhosphorSchemeRoles.ON_SURFACE_VARIANT),
    surfaceTint = Color(0xFF000000.toInt() or PhosphorSchemeRoles.PRIMARY),
    inverseSurface = Color(0xFF000000.toInt() or PhosphorSchemeRoles.INVERSE_SURFACE),
    inverseOnSurface = Color(0xFF000000.toInt() or PhosphorSchemeRoles.INVERSE_ON_SURFACE),
    error = Color(0xFF000000.toInt() or PhosphorSchemeRoles.ERROR),
    onError = Color(0xFF000000.toInt() or PhosphorSchemeRoles.ON_ERROR),
    errorContainer = Color(0xFF000000.toInt() or PhosphorSchemeRoles.ERROR_CONTAINER),
    onErrorContainer = Color(0xFF000000.toInt() or PhosphorSchemeRoles.ON_ERROR_CONTAINER),
    outline = Color(0xFF000000.toInt() or PhosphorSchemeRoles.OUTLINE),
    outlineVariant = Color(0xFF000000.toInt() or PhosphorSchemeRoles.OUTLINE_VARIANT),
    scrim = Color.Black,
    surfaceContainerLowest = Color(0xFF000000.toInt() or PhosphorSchemeRoles.CONTAINER_LOWEST),
    surfaceContainerLow = Color(0xFF000000.toInt() or PhosphorSchemeRoles.CONTAINER_LOW),
    surfaceContainer = Color(0xFF000000.toInt() or PhosphorSchemeRoles.CONTAINER),
    surfaceContainerHigh = Color(0xFF000000.toInt() or PhosphorSchemeRoles.CONTAINER_HIGH),
    surfaceContainerHighest = Color(0xFF000000.toInt() or PhosphorSchemeRoles.CONTAINER_HIGHEST)
)

package com.voltcare.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.view.WindowCompat

/**
 * Batch 82 (restyle iOS/Cupertino, tahap 1/N - fondasi): ColorScheme M3 lengkap
 * (bukan cuma primary/secondary/error spt sebelumnya) memakai token iOS System
 * Colors dari Color.kt, + [VcShapes] sudut membulat generous ala Cupertino
 * (card/dialog/textfield - lihat catatan di [VcShapes]).
 *
 * MENUTUP Pending Queue #32 (HIGH, UX_AUDIT.md Batch 80): onPrimary/onSecondary/
 * onError SEKARANG eksplisit pakai [VcOnAccent] (teks gelap), bukan default M3
 * (teks putih, gagal WCAG AA ~2.1:1). Lihat perhitungan kontras di Color.kt.
 */
/**
 * Batch 1.0.23: kontainer hijau tipis untuk indikator tab, FAB, dan tombol tonal. Sebelumnya role container tidak
 * diisi sehingga default M3 (ungu) bocor ke NavigationBar/FAB di tengah palet hijau iOS.
 */
private val VcContainerDark = Color(0xFF1B3A28)
private val VcContainerLight = Color(0xFFD7F5E0)
private val VcOnContainerLight = Color(0xFF0B3D1C)

private val DarkColors = darkColorScheme(
    primary = VcGreenDark,
    onPrimary = VcOnAccent,
    secondary = VcAmberDark,
    onSecondary = VcOnAccent,
    error = VcRedDark,
    onError = VcOnAccent,
    primaryContainer = VcContainerDark,
    onPrimaryContainer = VcGreenDark,
    secondaryContainer = VcContainerDark,
    onSecondaryContainer = VcGreenDark,
    background = VcBgDark,
    onBackground = VcTextPrimary,
    surface = VcSurfaceDark,
    onSurface = VcTextPrimary,
    surfaceVariant = VcSurfaceVariantDark,
    onSurfaceVariant = VcTextSecondary,
    outline = VcOutlineDark,
    // Batch 1.0.65 (M3 1.3): menu/AlertDialog/track Switch mati kini memakai peran SurfaceContainer*; tanpa isian default M3 (ungu) bocor di tema Klasik.
    surfaceContainerLowest = VcBgDark,
    surfaceContainerLow = VcSurfaceDark,
    surfaceContainer = VcSurfaceDark,
    surfaceContainerHigh = VcSurfaceVariantDark,
    surfaceContainerHighest = VcSurfaceVariantDark
)

private val LightColors = lightColorScheme(
    primary = VcGreen,
    onPrimary = VcOnAccent,
    secondary = VcAmber,
    onSecondary = VcOnAccent,
    error = VcRed,
    onError = VcOnAccent,
    primaryContainer = VcContainerLight,
    onPrimaryContainer = VcOnContainerLight,
    secondaryContainer = VcContainerLight,
    onSecondaryContainer = VcOnContainerLight,
    background = VcBackgroundLight,
    onBackground = VcOnSurfaceLight,
    surface = VcSurfaceLight,
    onSurface = VcOnSurfaceLight,
    surfaceVariant = VcSurfaceVariantLight,
    onSurfaceVariant = VcOnSurfaceVariantLight,
    outline = VcOutlineLight,
    // Batch 1.0.65 (M3 1.3): lihat DarkColors.
    surfaceContainerLowest = VcSurfaceLight,
    surfaceContainerLow = VcSurfaceLight,
    surfaceContainer = VcSurfaceLight,
    surfaceContainerHigh = VcSurfaceLight,
    surfaceContainerHighest = VcSurfaceVariantLight
)

/**
 * Sudut membulat generous ala iOS/Cupertino (bandingkan default M3: extraSmall=4dp,
 * small=8dp, medium=12dp, large=16dp, extraLarge=28dp - lebih "kotak"/tegas).
 * Efeknya otomatis ke SEMUA layar tanpa perlu edit tiap file (Card pakai `medium`,
 * AlertDialog/dialog form pakai `extraLarge`, OutlinedTextField pakai `extraSmall` -
 * konsisten di semua versi M3 1.x). Bukan "continuous corner"/squircle asli iOS
 * (butuh custom Shape, di luar scope batch fondasi ini) - antre di Pending Queue.
 */
private val VcShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

/**
 * Batch 1.0.29: tema tampilan yang bisa dipilih user (Dashboard > Tampilan). [key] disimpan di SharedPreferences;
 * kunci tak dikenal/kosong -> [CLASSIC]. [swatchArgb] = tiga warna pratinjau di pemilih tema.
 */
enum class VcThemeId(val key: String, val label: String, val tagline: String, val swatchArgb: List<Long>) {
    CLASSIC("classic", "Klasik", "Hijau, mengikuti mode terang/gelap sistem", listOf(0xFF30D158, 0xFFFF9F0A, 0xFF2C2C2E)),
    GLASS_BURGUNDY(
        "glass_burgundy",
        "Glass Burgundy",
        "Kaca burgundy, aksen biru dingin, ornamen ukiran cekung",
        listOf(0xFF7D1536, 0xFFE8607F, 0xFF7FD6F0)
    ),
    COSMIC_ORANGE(
        "cosmic_orange",
        "Cosmic Orange",
        "Oranye kosmik, aksen dingin, relief sumur 3D di depan kartu",
        listOf(0xFFFF7A1F, 0xFF35D6EE, 0xFF6A4CF0)
    ),
    KLEIN(KleinMeta.KEY, KleinMeta.LABEL, KleinMeta.TAGLINE, KleinMeta.SWATCH_ARGB),

    // Batch 1.0.84: tiga varian warna tema relief (struktur Klein, aksen sendiri; keluarga warna di `ReliefThemes.kt`).
    RELIEF_BURGUNDY(
        ReliefFamilies.BURGUNDY.key,
        ReliefFamilies.BURGUNDY.label,
        ReliefFamilies.BURGUNDY.tagline,
        ReliefFamilies.BURGUNDY.swatchArgb
    ),
    RELIEF_EMERALD(
        ReliefFamilies.EMERALD.key,
        ReliefFamilies.EMERALD.label,
        ReliefFamilies.EMERALD.tagline,
        ReliefFamilies.EMERALD.swatchArgb
    ),
    RELIEF_MONO(
        ReliefFamilies.MONOCHROME.key,
        ReliefFamilies.MONOCHROME.label,
        ReliefFamilies.MONOCHROME.tagline,
        ReliefFamilies.MONOCHROME.swatchArgb
    ),

    // Batch 1.0.91: tema Phosphor CRT (token/skema di `PhosphorCrt.kt` + `PhosphorTheme.kt`, pelukis di `PhosphorWiring.kt`); muncul otomatis di pemilih tema Pengaturan.
    PHOSPHOR_CRT(PhosphorSpec.KEY, PhosphorSpec.LABEL, PhosphorSpec.TAGLINE, PhosphorSpec.SWATCH_ARGB);

    /** Keluarga warna tema relief untuk tema ini; `null` = tema non-relief (Klasik, Glass Burgundy, Cosmic Orange). */
    internal val reliefFamily: ReliefFamily? get() = ReliefFamilies.byKey(key)

    companion object {
        fun fromKey(key: String?): VcThemeId = VcThemeId.entries.firstOrNull { it.key == key } ?: CLASSIC
    }
}

/** Penyimpan pilihan tema (SharedPreferences `voltcare_prefs`, kunci `app_theme`; default [VcThemeId.CLASSIC]). */
object VcThemeStore {
    private const val PREFS = "voltcare_prefs"
    private const val KEY_THEME = "app_theme"

    fun load(context: Context): VcThemeId =
        VcThemeId.fromKey(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_THEME, null))

    fun save(context: Context, id: VcThemeId) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY_THEME, id.key) }
    }
}

/** Tema aktif + aksi memilih tema lain (menyimpan lalu menyusun ulang seluruh UI). */
@Immutable
class VcThemeController(val id: VcThemeId, val select: (VcThemeId) -> Unit)

val LocalVcThemeController = staticCompositionLocalOf { VcThemeController(VcThemeId.CLASSIC) { } }

/** True bila tema Glass Burgundy aktif (komponen bersama memilih tampilan kaca). */
@Composable
fun vcIsGlass(): Boolean = LocalVcThemeController.current.id == VcThemeId.GLASS_BURGUNDY

/** True bila tema Cosmic Orange aktif (Batch 1.0.58; kartu memakai panel indigo + sprite relief sumur di depan). */
@Composable
fun vcIsCosmic(): Boolean = LocalVcThemeController.current.id == VcThemeId.COSMIC_ORANGE

/**
 * True bila tema relief aktif: Neo-Brutalist Klein (Batch 1.0.78) ATAU salah satu varian warnanya (Batch 1.0.84: Burgundy/Emerald/Monokrom).
 * Kartu = lempeng timbul berekstrusi + ornamen cekung, navbar bersudut potong; warna aksen mengikuti [LocalReliefFamily].
 */
@Composable
fun vcIsKlein(): Boolean = LocalVcThemeController.current.id.reliefFamily != null

/** True bila tema Phosphor CRT aktif (Batch 1.0.91): panel cekung berscanline + vignette, bar/badge/tombol bersudut 2-4 dp, angka layar berpendar. */
@Composable
fun vcIsPhosphor(): Boolean = LocalVcThemeController.current.id == VcThemeId.PHOSPHOR_CRT

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoltCareTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val themeState = remember { mutableStateOf(VcThemeStore.load(context)) }
    val controller = remember(themeState.value) {
        VcThemeController(themeState.value) { picked ->
            if (picked != themeState.value) {
                VcThemeStore.save(context, picked)
                themeState.value = picked
            }
        }
    }
    val glass = controller.id == VcThemeId.GLASS_BURGUNDY
    val cosmic = controller.id == VcThemeId.COSMIC_ORANGE
    val family = controller.id.reliefFamily
    val klein = family != null
    val phosphor = controller.id == VcThemeId.PHOSPHOR_CRT
    val colors = when {
        glass -> GlassColorScheme
        cosmic -> CosmicColorScheme
        phosphor -> PhosphorColorScheme
        family != null -> reliefColorSchemeFor(family)
        darkTheme -> DarkColors
        else -> LightColors
    }
    // Ikon status/navigasi bar: tema Glass, Cosmic, Klein, dan Phosphor selalu gelap (ikon terang); Klasik mengikuti mode sistem seperti enableEdgeToEdge().
    SystemBarIcons(darkIcons = !klein && !glass && !cosmic && !phosphor && !darkTheme)
    // Batch 1.0.91: tile scanline Phosphor dibake SEKALI per densitas (byte-an) dan hanya saat tema itu aktif.
    val density = LocalDensity.current.density
    val scan = if (phosphor) remember(density) { phosphorScanBrush(density) } else null
    // Batch 1.0.126: aturan "tanpa riak M3". Phosphor menonaktifkan riak SEMUA komponen M3 (Switch thumb, IconButton, dst.) lewat satu titik;
    // umpan balik sentuh Phosphor = depth 3D sendiri (PhosphorButton/PhosphorCard). Tema lain memakai nilai bawaan (TIDAK berubah).
    val rippleConfig = if (phosphor) null else LocalRippleConfiguration.current
    CompositionLocalProvider(
        LocalVcThemeController provides controller,
        // Batch 1.0.93: Phosphor TIDAK memakai mesin relief (pelukis datar sendiri); keluarga relief bawaan hanya cadangan nilai.
        LocalReliefFamily provides (family ?: ReliefFamilies.KLEIN),
        LocalPhosphorScan provides scan
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = when {
                klein -> KleinTypography
                phosphor -> PhosphorTypography
                else -> VcTypography
            },
            shapes = when {
                klein -> KleinM3Shapes
                phosphor -> PhosphorM3Shapes
                else -> VcShapes
            },
            // Empat pembungkus selalu ada (hanya yang aktif menggambar): struktur komposisi sama di semua tema.
            content = {
                CompositionLocalProvider(LocalRippleConfiguration provides rippleConfig) {
                    GlassBackdrop(enabled = glass) {
                        CosmicBackdrop(enabled = cosmic) {
                            PhosphorBackdrop(enabled = phosphor) { KleinBackdrop(enabled = klein, content = content) }
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun SystemBarIcons(darkIcons: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = darkIcons
        controller.isAppearanceLightNavigationBars = darkIcons
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

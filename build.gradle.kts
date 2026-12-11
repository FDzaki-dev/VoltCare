plugins {
    // Batch 1.0.39 (lint tahap 2): AGP 8.5.2 -> 8.13.2 (butuh Gradle >= 8.13; maks API 36.1; dokumentasi resmi AGP). Rollback: 8.5.2 + Gradle 8.7 di kedua workflow.
    id("com.android.application") version "8.13.2" apply false
    // Batch 1.0.46 (lint tahap 8, lapisan toolchain): Kotlin 1.9.24 -> 2.0.21 (K2) + plugin Compose compiler (wajib sejak Kotlin 2.0; menggantikan
    // `composeOptions.kotlinCompilerExtensionVersion` 1.5.14, versinya = versi Kotlin) + KSP 1.9.24-1.0.20 -> 2.0.21-1.0.28 (KSP1; Room 2.6.1 tetap).
    // Rollback: kembalikan 1.9.24 dan 1.9.24-1.0.20, hapus baris plugin.compose di sini dan di app/build.gradle.kts, kembalikan `composeOptions`
    // (kotlinCompilerExtensionVersion = "1.5.14") dan hapus blok `composeCompiler {}`, serta detekt 1.23.6.
    // Batch 1.0.51 (lint tahap 11, lapisan toolchain 2): Kotlin 2.0.21 -> 2.2.21 (patch terakhir seri 2.2; syarat minimum kotlinx.coroutines 1.11.0 = 2.2.20; KGP 2.2.20-2.2.21
    // mendukung Gradle 7.6.3-8.14 = Gradle 8.13 proyek, AGP diuji resmi s.d. 8.11.1) + plugin Compose compiler 2.2.21 (sama dengan versi Kotlin) + KSP 2.0.21-1.0.28 ->
    // 2.2.21-2.0.5 (rilis jembatan yang MASIH mendukung KSP1; awalan 2.2.21 = versi Kotlin; KSP1 tetap dipakai lewat `ksp.useKSP2=false` di gradle.properties karena Room 2.6.1
    // tak diubah di batch ini). Rollback: kembalikan ketiga versi ke 2.0.21 / 2.0.21 / 2.0.21-1.0.28, `kotlinOptions { jvmTarget = "17" }` di app/build.gradle.kts, hapus `ksp.useKSP2`.
    id("org.jetbrains.kotlin.android") version "2.2.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21" apply false
    id("com.google.devtools.ksp") version "2.2.21-2.0.5" apply false
}

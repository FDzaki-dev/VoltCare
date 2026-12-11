plugins {
    // Batch 1.0.39 (lint tahap 2): AGP 8.5.2 -> 8.13.2 (butuh Gradle >= 8.13; maks API 36.1; dokumentasi resmi AGP). Rollback: 8.5.2 + Gradle 8.7 di kedua workflow.
    id("com.android.application") version "8.13.2" apply false
    // Batch 1.0.46 (lint tahap 8, lapisan toolchain): Kotlin 1.9.24 -> 2.0.21 (K2) + plugin Compose compiler (wajib sejak Kotlin 2.0; menggantikan
    // `composeOptions.kotlinCompilerExtensionVersion` 1.5.14, versinya = versi Kotlin) + KSP 1.9.24-1.0.20 -> 2.0.21-1.0.28 (KSP1; Room 2.6.1 tetap).
    // Rollback: kembalikan 1.9.24 dan 1.9.24-1.0.20, hapus baris plugin.compose di sini dan di app/build.gradle.kts, kembalikan `composeOptions`
    // (kotlinCompilerExtensionVersion = "1.5.14") dan hapus blok `composeCompiler {}`, serta detekt 1.23.6.
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
    id("com.google.devtools.ksp") version "2.0.21-1.0.28" apply false
}

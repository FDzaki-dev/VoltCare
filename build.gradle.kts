plugins {
    // Batch 1.0.39 (lint tahap 2): AGP 8.5.2 -> 8.13.2 (butuh Gradle >= 8.13; maks API 36.1; dokumentasi resmi AGP). Rollback: 8.5.2 + Gradle 8.7 di kedua workflow.
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
    id("com.google.devtools.ksp") version "1.9.24-1.0.20" apply false
}

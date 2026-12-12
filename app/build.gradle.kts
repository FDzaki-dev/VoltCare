import io.gitlab.arturbosch.detekt.Detekt
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeFeatureFlag
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    // Batch 1.0.46: plugin Compose compiler (Kotlin 2.0+); versi dideklarasikan di build.gradle.kts root.
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    // [Batch 1.0.1, adaptasi CI Sortify] detekt dideklarasikan di modul ini (bukan root), NON-BLOCKING, hanya dipanggil workflow
    // android-artifact.yml (release.yml tidak menyentuh task detekt). Plugin ini hanya menambah task: kode/APK tidak berubah.
    // Batch 1.0.46: 1.23.6 (dibangun thd Kotlin 1.9.23) -> 1.23.8 (dibangun thd Kotlin 2.0.21 = sama dengan Kotlin proyek sejak batch ini; pasangan
    // yang sama dipakai Sortify). Rollback: kembalikan 1.23.6 hanya bersama Kotlin 1.9.24; atau hapus baris ini, import Detekt di atas, serta blok
    // `detekt {}`/`tasks.withType<Detekt>` di bawah.
    id("io.gitlab.arturbosch.detekt") version "1.23.8"
}

android {
    namespace = "com.voltcare.app"
    // Batch 1.0.40 (lint tahap 3): compileSdk 34 -> 36 (AGP 8.13.2 mendukung API 36.1; API 36 minimal AGP 8.9.1). HANYA kompilasi: targetSdk tetap 34 (perilaku runtime tak berubah).
    // Rollback: kembalikan 34.
    compileSdk = 36

    defaultConfig {
        applicationId = "com.voltcare.app"
        minSdk = 29
        targetSdk = 34
        // Batch 65 (revisi RULE Batch 37): versionCode kini AUTO dari GITHUB_RUN_NUMBER -
        // dijamin selalu naik tiap build CI, tidak perlu bump manual lagi per batch. Fallback
        // "1" hanya kepakai kalau build lokal non-CI (jarang - build resmi selalu lewat Actions).
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "1.0.58"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Batch 36: dibaca UpdateManager.kt buat bedain build CI mana yang lebih baru walau
        // versionName BELUM di-bump (kasus umum: banyak batch fix/patch numpuk antar bump
        // versi manual, lihat laporan bug "Sudah Versi Terbaru" padahal ada build hijau baru).
        // GITHUB_RUN_NUMBER otomatis tersedia di semua step Actions & PERSIS sama dgn angka
        // yang dipakai release.yml buat tag_name (v{version}-{run_number}), jadi selalu
        // konsisten tanpa perlu ubah release.yml. Default "0" utk build lokal/non-CI.
        buildConfigField("String", "CI_RUN_NUMBER", "\"${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}\"")
    }

    signingConfigs {
        create("release") {
            val storeFilePath = System.getenv("ANDROID_KEYSTORE_PATH") ?: "keystore/release.keystore"
            // rootProject.file() dipakai (bukan file()) karena file() di module build.gradle.kts
            // resolve relatif ke app/, bukan root repo -> keystore/release.keystore tidak pernah
            // ketemu -> signingConfig silent-skip -> AGP keluarkan app-release-unsigned.apk.
            val f = rootProject.file(storeFilePath)
            if (f.exists()) {
                storeFile = f
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("ANDROID_KEY_ALIAS") ?: ""
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD") ?: ""
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val storeFilePath = System.getenv("ANDROID_KEYSTORE_PATH") ?: "keystore/release.keystore"
            if (rootProject.file(storeFilePath).exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // Batch 1.0.51: blok `kotlinOptions { jvmTarget = "17" }` dihapus dari sini; sejak Kotlin 2.2.0 DSL `kotlinOptions` berlevel ERROR (KGP v2.2.21:
    // `KotlinJvmOptions` @Deprecated(level = ERROR)). Penggantinya `kotlin { compilerOptions { ... } }` (di bawah, di luar blok `android {}`).
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // Batch 1.0.46: `composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }` dihapus; sejak Kotlin 2.0 compiler Compose dibawa plugin
    // `org.jetbrains.kotlin.plugin.compose` (blok `composeCompiler {}` di bawah).
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    // [Batch 1.0.1, adaptasi Sortify Batch 1.0.94] `lintDebug` menjalankan analisis terpisah untuk sumber tes (lintAnalyzeDebugUnitTest dst.);
    // sejak Batch ini ada `src/test` (ArchitectureTest). `ignoreTestSources = true` = saran resmi tim lint untuk mempercepat. Konsekuensi (dokumentasi DSL):
    // pemeriksaan khusus file tes dan penghitungan pemakaian resource dari file tes ikut hilang; satu-satunya tes saat ini (ArchitectureTest) tidak memakai `R.*`.
    // Dibawa HANYA ini dari blok `lint {}` Sortify: `checkReleaseBuilds = false` SENGAJA TIDAK dibawa (mengubah gerbang lintVital pada
    // `assembleRelease` = perilaku rilis; satu variabel risiko per batch). Rollback: hapus blok ini.
    lint {
        ignoreTestSources = true
    }
}

// Batch 1.0.51: pengganti `android { kotlinOptions { jvmTarget = "17" } }` (ERROR sejak Kotlin 2.2.0); target JVM tetap 17 (sama dengan `compileOptions`).
kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// Batch 1.0.46: Kotlin 2.0.20+ menyalakan "strong skipping" Compose secara bawaan (skip composable dengan parameter tak stabil, lambda otomatis
// di-remember) = perubahan perilaku rekomposisi. Compiler 1.5.14 sebelumnya memakai mode lama, jadi dimatikan agar batch toolchain ini tidak
// mengubah perilaku UI. Menyalakannya = batch terpisah. Rollback/lepas: hapus blok ini.
// Batch 1.0.50: `enableStrongSkippingMode` ditandai @Deprecated("Use the featureFlags option instead") di plugin 2.0.21 (peringatan kompilator CI run 49);
// diganti `featureFlags` dengan flag yang sama persis dengan konvensi lama (`StrongSkipping.disabled()`). Rollback: kembalikan
// `enableStrongSkippingMode.set(false)` + hapus import `ComposeFeatureFlag` di atas (peringatan deprecated tak memblokir build).
composeCompiler {
    featureFlags.set(setOf(ComposeFeatureFlag.StrongSkipping.disabled()))
}

dependencies {
    // Batch 1.0.65 (lint tahap 13, FASE 2/n kelompok AndroidX = Compose BOM SAJA): 2024.06.00 -> 2025.02.00 (Compose ui/foundation/runtime 1.6.8 -> 1.7.8, material3 1.2.1 -> 1.3.1).
    // Dipilih sengaja: garis 1.7.x terakhir = syarat Compose lifecycle >= 2.9 / activity >= 1.10 (fase berikutnya), tanpa M3 1.4 (komponen Expressive/indikator progres baru).
    // Compose >= 1.12 memakai compileSdk 37 (catatan rilis 1.12.0-alpha02; AGP 8.13.2 maks 36) = ditolak `checkReleaseAarMetadata`; garis 1.8-1.11 sengaja belum disentuh (syarat compileSdk tak tercatat).
    // Dampak kode: `menuAnchor()` -> `menuAnchor(MenuAnchorType.PrimaryNotEditable)` (RulesScreen); peran `surfaceContainer*` skema Klasik diisi (Theme.kt) agar default M3 1.3 tak bocor ungu.
    // Rollback: BOM 2024.06.00 + material3 1.2.1 + kembalikan RulesScreen.kt/Theme.kt.
    val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    // Batch 1.0.64 (lint tahap 13, FASE 1/n kelompok AndroidX non-Compose): 1.13.1 -> 1.17.0. Catatan rilis resmi: 1.17.0 menargetkan bahasa Kotlin 2.0 dan butuh KGP 2.0.0+
    // (proyek 2.2.21, OK). SENGAJA bukan 1.18.x/1.19.x: 1.18.0 compileSdk 36.1, 1.19.0 `minCompileSdk=37` (bukti isu DitchOoM/socket#116) = ditolak `checkReleaseAarMetadata`
    // (AGP 8.13.2 maks compileSdk 36; pola sama dengan okhttp 5.5.x). Lint `GradleDependency` yang menyebut 1.19.1 sengaja dibiarkan. Call site app (ContextCompat, IntentCompat, NotificationCompat,
    // FileProvider, WindowCompat, ktx edit/toUri/createBitmap) null-safe terhadap anotasi JSpecify; kode app tak diubah. Rollback: kembalikan 1.13.1.
    implementation("androidx.core:core-ktx:1.17.0")
    // Batch 1.0.54 (lint tahap 12): 1.8.1 -> 1.11.0 (stabil terbaru; lint menyebut 1.11.0). Syarat Kotlin minimum 2.2.20 terpenuhi sejak Batch 1.0.51 (2.2.21).
    // Hanya versi pustaka; kode app tak diubah. Rollback: kembalikan 1.8.1.
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    // Batch 1.0.68 (KOREKSI Batch 1.0.66): lifecycle 3 artefak sejajar 2.8.4 -> 2.9.2 (BUKAN 2.9.4). Bukti: CI run 67 (commit 8fae815) lulus tetapi peringatan kompilator naik 0 -> 2 deprecated:
    // `LocalClipboardManager` (pengganti `LocalClipboard` baru ada di Compose UI >= 1.8.0) dan `currentCompositeKeyHash` (deprecated sejak compose-runtime 1.9.0-alpha01) => compose-runtime ter-resolve >= 1.9
    // di atas BOM 2025.02.00 (1.7.8) = campuran versi Compose. Penarik paling masuk akal (INFERENSI, belum dibuktikan dengan dependencyInsight): lifecycle 2.9.3/2.9.4 (catatan rilis 2.9.2: target KMP
    // artefak *-compose menunggu Compose 1.9 stabil; 2.9.3 menambahkannya). Lifecycle 2.9.2 (16 Jul 2025): lifecycle-viewmodel-compose -> compose-runtime 1.7.8 (mvnrepository) = sama dengan BOM.
    // Kode app tak diubah (kedua deprecated hilang bila Compose kembali 1.7.8). Kotlin 2.0 level bahasa + KGP 2.0.0+ (proyek 2.2.21, OK). Perilaku baru 2.9: `Lifecycle.DESTROYED` terminal,
    // SavedStateHandle tak menyimpan Bundle kosong; kode app tak memakainya. Lint `GradleDependency` 2.11.1 sengaja dibiarkan (2.10.0 = Compose 1.9.0, 2.11.x = compileSdk 37). Rollback: kembalikan ketiganya ke 2.8.4.
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.2")
    // Batch 1.0.35: memasang baseline profile (src/main/baseline-prof.txt) agar kode app ter-AOT pada install sideload/updater.
    // Batch 1.0.49 (lint tahap 9): 1.3.1 -> 1.4.1 (stabil terbaru; lint menyebut 1.4.1). Catatan rilis resmi: sejak 1.4.0 ProfileInstaller mendukung
    // penangkapan/pemasangan profil di API 35+ (perangkat uji = API 36); 1.4.1 memperbaiki sinyal multiproses. Bangunan Sep-Okt 2024 (sebelum Kotlin 2.1),
    // compileSdk proyek 36 >= syarat AAR. Hanya jalur pemasangan baseline profile; kode app tak berubah. Rollback: kembalikan 1.3.1.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.2")
    // Batch 1.0.17 (#42): collectAsStateWithLifecycle; versi sejajar lifecycle-runtime-ktx/viewmodel-compose.
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.2")
    // Batch 1.0.67 (lint tahap 13, FASE 4/n kelompok AndroidX = activity-compose + navigation-compose): activity-compose 1.9.1 -> 1.10.1 (26 Feb 2025). Catatan rilis resmi: "Activity Compose now depends on
    // Compose Runtime 1.7.0" (<= Compose 1.7.8 dari BOM 2025.02.00, tidak menarik runtime di atas BOM). SENGAJA bukan 1.11+/1.12+: 1.11.0 compiled API 36 dan 1.12.0 menambah dependensi NavigationEvent
    // (syarat Compose/compileSdk tak tercatat di catatan rilis); 1.13.0 menyentuh EdgeToEdge. Lint `GradleDependency` untuk versi terbaru sengaja dibiarkan. Rollback: kembalikan 1.9.1.
    implementation("androidx.activity:activity-compose:1.10.1")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    // Batch 1.0.65: sejajar dengan BOM 2025.02.00 (versi eksplisit yang lebih rendah dari BOM diabaikan Gradle; ditulis agar tak menyesatkan).
    implementation("androidx.compose.material3:material3:1.3.1")
    implementation("androidx.compose.material:material-icons-extended")
    // Batch 1.0.67: navigation-compose 2.7.7 -> 2.8.9 (2.8.x terakhir, 12 Mar 2025). Catatan rilis resmi: seri 2.8 "now depends on Compose 1.7.0/1.7.2" (<= Compose 1.7.8 BOM, selaras). SENGAJA bukan 2.9.x/2.10.x:
    // syarat Compose 2.9.x tak tercatat, 2.10.0-alpha03 = Compose compileSdk 37 (AGP 9.2+) dan minSdk 24. Perubahan 2.8 yang relevan: `NavHost` contentAlignment default TopStart (layar penuh = tak terlihat),
    // dukungan predictive back dalam-aplikasi lewat SeekableTransitionState, rute bertipe (kotlinx-serialization) opsional dan TIDAK dipakai (rute string tetap didukung). Rollback: kembalikan 2.7.7.
    implementation("androidx.navigation:navigation-compose:2.8.9")

    // Room
    // Batch 1.0.69 (lint tahap 13, FASE 6/n): Room 2.6.1 -> 2.8.5 (versi yang disebut lint; runtime + compiler SEJAJAR). Catatan rilis resmi: 2.7.0 (9 Apr 2025) "Room now targets Kotlin language 2.0"
    // (proyek Kotlin 2.2.21, OK), dukungan KSP2 "added and recommended" (KSP1 tetap didukung; saat Batch 1.0.69 proyek masih KSP1 via `ksp.useKSP2=false`; KSP2 diaktifkan di Batch 1.0.72, lihat gradle.properties), "Kotlin Code Generation on
    // KSP has been turned ON by default" (aturan lebih ketat: properti abstrak DAO dan koleksi nullable dilarang; DAO proyek diperiksa = TIDAK terkena: 3 DAO hanya fungsi `Flow<List<..>>`, `Flow<..?>`,
    // `Flow<Int>` COUNT, `suspend` List/Unit), `room-ktx` "merged to room-runtime ... the artifact is now blank" (baris room-ktx DIHAPUS; withTransaction dkk. sudah di room-runtime, proyek tak memakainya).
    // 2.8.0 (10 Sep 2025): minSdk pustaka 21 -> 23 (proyek 29, OK). 2.8.5: suspending query setelah DB ditutup melempar IllegalStateException (proyek tak pernah menutup DB singleton). compileSdk yang
    // dibutuhkan Room 2.8.x/androidx.sqlite TIDAK tercatat di catatan rilis => diputus `checkReleaseAarMetadata` di CI (jangan ditebak). `Migration`/`SupportSQLiteDatabase`/`InvalidationTracker.Observer(String)`
    // dipakai proyek: API lama tetap ada. Skema DB v4 TIDAK diubah (3 Migration eksplisit tetap). Rollback: kembalikan ketiganya ke 2.6.1 + tambah lagi `room-ktx:2.6.1`.
    implementation("androidx.room:room-runtime:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
}

// room.schemaLocation (Pending Queue #7): AppDatabase punya exportSchema=true sejak Batch 1
// tapi tanpa arg ini KSP hanya warning tanpa pernah menulis file JSON skema. Diset ke
// app/schemas/ (dalam module app, bukan root) - dicommit ke Git sbg riwayat migrasi formal,
// BUKAN build output sehingga aman, tidak masuk cakupan .gitignore (/build) yang sudah ada.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {

    // WorkManager (scheduled log retention / periodic checks - used by service layer)
    // Batch 1.0.74 (lint tahap 13 FASE 9): 2.10.5 -> 2.12.0 (stabil terbaru, rilis 23 Sep 2026; lint menyebut 2.12.0). Catatan rilis resmi: minSdk 23 -> 24 (proyek 29, aman); 2.11.1/2.11.2 =
    // perbaikan kendala jaringan di Android 15+ (relevan perangkat uji API 36); 2.12.0 = API metrik eksperimental (`work-analytics`, tak dipakai), `Dispatchers.Default` menggantikan thread pool
    // khusus pada konfigurasi bawaan, perbaikan pembatalan RemoteListenableWorker. Syarat compileSdk 2.11.2+/2.12.0 TIDAK tercatat di catatan rilis (alasan Batch 1.0.64 menahan di 2.10.5): gerbang
    // `checkReleaseAarMetadata` di CI laporan + rilis yang memutuskan; menolak (minCompileSdk > 36) -> kembalikan 2.10.5. Satu-satunya pemakai: HibernateWorker (CoroutineWorker +
    // PeriodicWorkRequestBuilder; API stabil). `work-runtime-ktx` kosong sejak 2.9.0 (CoroutineWorker ada di work-runtime). Rollback: kembalikan 2.10.5.
    implementation("androidx.work:work-runtime-ktx:2.12.0")

    // In-app updater (UpdateManager): streaming download chunk-by-chunk via Okio sink,
    // timeout eksplisit, followRedirects — sesuai Release Downloader Spec (PROJECT_STATE).
    // Okio dibawa transitif oleh OkHttp, tidak perlu dideklarasikan terpisah.
    // Batch 1.0.54 (lint tahap 12): okhttp 4.12.0 -> 5.5.1 (stabil terbaru; lint menyebut 5.5.1; dibangun Kotlin 2.2.21, Okio 3.18.1). OkHttp 5 dipaket terpisah JVM/Android
    // (okhttp-android; otomatis lewat Gradle module metadata) dan `Response.body` kini NON-null: dua titik di UpdateManager.kt disesuaikan. Rollback: kembalikan 4.12.0 + `?.`/`?:` di UpdateManager.kt.
    // Batch 1.0.55: 5.5.1 -> 5.4.0. Bukti kegagalan release run #142 (`log_fail_1.0.58_142`): `:app:checkReleaseAarMetadata` menolak `okhttp-android:5.5.1` ("requires ... compile against version 37 or
    // later"; proyek compileSdk 36, batas AGP 8.13.2 = 36). 5.4.0 = versi TERTINGGI dengan minCompileSdk 36 (5.5.0/5.5.1 minCompileSdk 37; 5.3.2 ke bawah tanpa syarat). API `Response.body` non-null sama.
    // JANGAN naikkan ke 5.5.x sebelum compileSdk 37 + AGP 9.x (batch toolchain tersendiri); lint `NewerVersionAvailable` yang menyebut 5.5.1 sengaja dibiarkan.
    implementation("com.squareup.okhttp3:okhttp:5.4.0")

    // Charts (lightweight, no network dependency)
    implementation("androidx.compose.foundation:foundation")

    // Shizuku (Batch 23): akses privilege shell (shell UID via ADB pairing / root activator) TANPA
    // root permanen & TANPA request root langsung dari app ini. User install app Shizuku terpisah
    // (Play Store/GitHub) + aktifkan sendiri. Tanpa Shizuku aktif, semua fitur existing tetap 100%
    // jalan seperti biasa (graceful fallback) - lihat ShizukuManager.kt untuk detail fail-safe.
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")

    testImplementation("junit:junit:4.13.2")
    // [Batch 1.0.1] ArchUnit core (JUnit4 polos, report-only) -- dipakai ArchitectureTest.kt; lihat android-artifact.yml. Versi 1.3.0 = baseline
    // Sortify sebelum dinaikkan ke 1.5.1 (Batch 1.0.56 Sortify, hanya demi lint NewerVersionAvailable).
    // Batch 1.0.45 (lint tahap 7): 1.3.0 -> 1.5.1 (versi yang disarankan lint run 44). HANYA classpath tes unit; APK/kode app/runtime tak berubah.
    // VERIFIED di CI run 45 (Kotlin 1.9.24): ArchUnit LULUS, 10 aturan, 0 pelanggaran. Dibaca ulang di CI run 46 (Kotlin 2.0.21).
    // Rollback: kembalikan 1.3.0 (hapus seluruh dependensi ini + app/src/test/java/com/voltcare/app/ArchitectureTest.kt hanya bila ArchUnit dilepas).
    testImplementation("com.tngtech.archunit:archunit:1.5.1")
    // Batch 1.0.38 (lint GradleDependency tahap 1): dua dependensi androidTest dinaikkan ke versi yang disarankan lint (1.3.0 / 3.7.0).
    // Belum ada src/androidTest dan CI tidak membangun varian androidTest, jadi tak memengaruhi APK/tes unit. Rollback: kembalikan 1.2.1 / 3.6.1.
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// [Batch 1.0.1, adaptasi CI Sortify/Boomly Batch 142/164] detekt NON-BLOCKING, mode WHITELIST (config/detekt/detekt.yml).
// `detekt` = tanpa type-resolution; `detektDebug` = type-resolution + rule tambahan (config/detekt/detekt-typed.yml).
// Dipakai HANYA workflow android-artifact.yml (laporan non-blocking); release.yml tidak memanggil task ini.
detekt {
    buildUponDefaultConfig = false
    config.setFrom(rootProject.files("config/detekt/detekt.yml"))
    ignoreFailures = true
}

tasks.withType<Detekt>().configureEach {
    reports {
        xml.required.set(true)
    }
    if (name == "detektDebug") {
        config.setFrom(rootProject.files("config/detekt/detekt.yml", "config/detekt/detekt-typed.yml"))
    }
}

// [Batch 1.0.1, adaptasi CI Sortify/Boomly Batch 201] SpotBugs report-only: skrip hanya dimuat bila `-Pvoltcare.spotbugs=true`
// (workflow android-artifact.yml). Build/rilis/lint/detekt/tes biasa tidak menyentuh file ini.
if (providers.gradleProperty("voltcare.spotbugs").orNull == "true") {
    apply(from = rootProject.file("config/spotbugs/spotbugs.gradle.kts"))
}

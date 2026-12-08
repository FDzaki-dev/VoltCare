# PROJECT_STATE.md
(Live state saja: fakta aktif terverifikasi. Riwayat Batch 1–95 lengkap: `docs/archive/PROJECT_STATE_Batch1-95.md`)

## [RESUME POINT]
`[Triase laporan CI run 1 VoltCare] -> [SELESAI di source Batch 1.0.2: VcTab.all lazy (bug init-order laten), UpdateManager (optString/mkdirs/delete/SDK_INT), ikon AutoMirrored, filter SpotBugs terbukti; build, efek filter, & perilaku device NOT VERIFIED] -> [Push Batch 1.0.2, pastikan release.yml hijau, unduh VLT_laporan-untuk-claude_run<N>: SpotBugs harus turun dari 195 ke sekitar 17 (sisa lihat Housekeeping); lanjut UX #33 (BackHandler StressTest RUNNING)]`

---

## 1. Identitas & status (terverifikasi dari source)
- **Produk:** VoltCare — monitor & kesehatan baterai Android, 100% lokal/offline. Kotlin + Jetpack Compose + Room (KSP) + Foreground Service.
- **Identitas:** `applicationId`/namespace `com.voltcare.app` • repo `FDzaki-dev/VoltCare` • folder Termux `~/projects/VoltCare` • remote `https://github.com/FDzaki-dev/VoltCare.git`. Path/nama `PowerVaultHealthPro` = historis, tidak berlaku.
- **Versi:** `versionName` `1.0.58`; `versionCode` AUTO dari `GITHUB_RUN_NUMBER` (fallback 1). `minSdk` 29, `targetSdk`/`compileSdk` 34 (Protected, tidak diubah). Compose BOM 2024.06.00, material3 1.2.1, Room DB v4 (`voltcare_db`), OkHttp 4.12.0, WorkManager 2.9.1, Shizuku 13.1.5. R8 minify + shrinkResources aktif (release).
- **Basis source:** ZIP `VoltCare-1_0_58-87` = isi fitur terakhir **Batch 95** (2026-09-01). Tag rilis `v1.0.58-87` tersirat dari nama ZIP (inferensi, belum dikonfirmasi user).
- **Penomoran:** Batch lama 1–95 = riwayat (archive). Pipeline v1.0 mulai **Batch 1.0.0** (restrukturisasi, build hijau menurut user); **Batch 1.0.1** = adaptasi konfigurasi CI; **Batch 1.0.2** = triase laporan CI run 1 + hardening internal (versionName tetap 1.0.58 di keduanya: tanpa fitur/perubahan perilaku yang terlihat). Tidak mengubah Git history/tag, Gradle version, signing, identitas app.
- **UI:** 4 tab (Dashboard, Riwayat, Penguras, Aturan) + StressTest (FAB Dashboard) + dialog Update (ikon kanan header) + status Shizuku (ikon kiri header) + `AlarmActivity` (layar alarm full-screen).
- **Fitur aktif:** Dashboard live + Kalibrasi 3× (Health% riil) + Cycle presisi • Riwayat adaptif + CSV • Drain Analyzer (proxy waktu pakai; mAh riil via Shizuku; Force Stop; Auto-Hibernate 30 mnt + whitelist) • Aturan cerdas (PERCENT_ABOVE/BELOW, TEMP_ABOVE, requireCharging, hari aktif, ALARM/NOTIFY, nada custom, loop, preset Batas Charge) • Alarm full-screen ala jam • In-app updater (GitHub Release) • Shizuku opsional • Crash logger `Documents/VoltCare/logs/`.

## 2. Keputusan & konvensi tetap
**Artifact & versi**
- ZIP output `VoltCare_v<Batch>.zip`, isi project FLAT di root. APK release `VoltCare_v<Versi>_<Run>.apk` (otomatis dari `rootProject.name`). Commit satu baris `Batch <versi>: <deskripsi>`.
- `versionName` hanya di-bump saat batch berisi fitur/fix yang di-present (docs-only boleh skip). Balasan chat WAJIB menyebut `versionName` + ringkasan fitur/fix batch itu saja.
- ZIP/source terbaru dari user meng-override Git; jangan gabungkan file obsolete.

**Protected (edit parsial, dilarang structural rewrite):** `AndroidManifest.xml`, `app/build.gradle.kts`, `settings.gradle.kts`, root `build.gradle.kts`, `MainActivity.kt`, `VoltCareApplication.kt`, `NavGraph.kt`, `AppDatabase.kt` + 3 Entity + 3 DAO, `release.keystore`, `.gitignore`, `.gitattributes`, `.github/workflows/release.yml`.

**Signing/CI:** sumber kebenaran signing = GitHub Secrets; `release.keystore` gitignored, jangan regenerate. `release.yml` membaca nama LAMA `ANDROID_KEYSTORE_BASE64`/`ANDROID_KEYSTORE_PASSWORD`/`ANDROID_KEY_ALIAS`/`ANDROID_KEY_PASSWORD` DAHULU, lalu nama BOX B (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEYALIAS`/`KEY_ALIAS`, `KEY_PASSWORD`) sebagai cadangan (urutan sengaja: menjalankan ulang BOX B tidak boleh menggeser signing selama nama lama terisi). `release.yml`: stale-run guard, signed-APK guard, artifact `log_fail_<ver>_<run>` (retensi 7 hari), release notes dari `git log`. Gradle wrapper JAR tidak ada → CI memakai `gradle` 8.7 langsung.
- **CI analisis (non-blocking, terpisah dari rilis):** `.github/workflows/android-artifact.yml` (push `main` + manual, `ubuntu-24.04`) menjalankan detekt, `detektDebug` (typed), `lintDebug`, ArchUnit (`ArchitectureTest`), SpotBugs (`-Pvoltcare.spotbugs=true`), `testDebugUnitTest`, lalu merakit satu berkas `laporan-untuk-claude.txt` → artifact `VLT_laporan-untuk-claude_run<N>` (retensi 7 hari). Konfigurasi: `config/detekt/{detekt,detekt-typed}.yml` (mode whitelist, detekt 1.23.6), `config/spotbugs/{spotbugs.gradle.kts,exclude.xml}` (baseline noise Kotlin + blok triase Batch 1.0.2 berbukti per blok; triase Sortify TIDAK dibawa). `NOT VERIFIED` ≠ bersih. `release.yml` tidak memanggil satu pun task analisis. Daftar laporan SpotBugs dipotong 80 lokasi/aturan: 11 titik `NP_PARAMETER_MUST_BE_NONNULL_BUT_MARKED_AS_NULLABLE` run 1 tak terlihat (filter dibatasi ke bentuk sintetis; sisa yang bukan bentuk itu akan muncul di laporan berikutnya).
- **Hasil laporan run 1 (Batch 1.0.1, VERIFIED):** detekt 0, detektDebug 0, ArchUnit 10 aturan/0 pelanggaran, tes unit 1 lulus, lint 36 isu (0 error), SpotBugs 195, peringatan Kotlin 5; semua exit 0. Plugin detekt ter-resolve di Gradle 8.7 + AGP 8.5.2; versi action workflow laporan jalan; ArchUnit 1.3.0 membaca kelas Kotlin.
- **Cakupan Batch 1.0.2:** 5 berkas, 0 perubahan interface/skema: `config/spotbugs/exclude.xml`, `NavGraph.kt` (Protected, edit parsial: `VcTab.all` -> `by lazy` + 2 impor/ikon AutoMirrored), `UpdateManager.kt` (`optString(..., "")`, hasil `mkdirs()`/`delete()` dipakai + `Log.w`, `canRequestInstallPackages` tanpa cek SDK_INT<26, impor `Build` dibuang), `PROJECT_STATE.md`, `CHANGELOG.md`.

**Arsitektur alarm (wajib konsisten, jangan drift)**
- `BatteryMonitorService.fireAlert()` ≡ `AlarmCheckReceiver.postAlertNotification()`: channel, kategori, `setOngoing`/`setAutoCancel` (ALARM → ongoing), full-screen intent, `ALERT_NOTIF_BASE_ID`=2000 (konstanta ini juga diduplikasi di `AlarmActivity.kt`). Ubah satu → ubah semuanya.
- Cek `activeDays` di `AlarmCheckReceiver.checkAndFire()` harus identik dengan `BatteryMonitorService.checkRule()`.
- Playback alarm HANYA lewat foreground service (`ACTION_FIRE_ALARM`); `AlarmPlayer.play/stop` `@Synchronized`, pemilik via `activeRuleId`, wake lock timeout 5 menit.
- Safety net `AlarmCheckReceiver`: self-chain 60 dtk via `setAlarmClock()` (fallback `setAndAllowWhileIdle`) + `ensureMonitorServiceAlive()`. Edge-trigger: `firedRuleIds` (service, in-memory) & `fired_<ruleId>` (receiver, SharedPreferences).
- `monitorLoop()` dibungkus try-catch; Room `InvalidationTracker` pada `smart_rule` → `evaluateRulesNow()`.
- Properti NotificationChannel TERKUNCI sejak dibuat → perubahan wajib ID baru + hapus channel lama. Aktif: `battery_monitor`, `battery_alert_alarm` (bypass DND, suara disuppress), `battery_alert_notify`; `battery_alert` dihapus.
- Prompt izin: exact alarm, battery optimization, full-screen intent (API 34+) re-prompt tiap launch; Autostart OEM & DND access SEKALI saja (`autostart_prompted`, `dnd_access_prompted` di `voltcare_prefs`).

**Data:** skema Room v4; tiap perubahan skema wajib `Migration` non-destruktif (tanpa `fallbackToDestructiveMigration`). Retensi log 30 hari.

**UI/Compose**
- Satu `Scaffold` (di `NavGraph.kt`); `enableEdgeToEdge()` tanpa listener insets manual. Aksi header Shizuku/Update lewat slot `startAction`/`endAction` `DashboardScreen` (bukan overlay absolut).
- Layar daftar = satu `LazyColumn` datar (tanpa nested); dialog form `verticalScroll`.
- material3 1.2.1: tanpa wrapper `ExposedDropdownMenu` (pakai `DropdownMenu` + `@OptIn`); `item` = member `LazyListScope` (JANGAN import `lazy.item`); `LinearProgressIndicator(progress: Float)`; `const val` tidak boleh nullable.
- Token warna `Vc*` dipertahankan; `onPrimary`/`onSecondary`/`onError` = `VcOnAccent` (lolos WCAG AA).

**Lain-lain:** Shizuku = booster opsional, wajib fallback non-Shizuku (`execShellCommand` via reflection `newProcess`). `UpdateManager.GITHUB_REPO` harus ikut jika repo di-rename; cek update = versionName lalu `CI_RUN_NUMBER`. Force Stop: blocklist 4 package kritis (`android`, `com.android.systemui`, `com.android.settings`, `com.android.phone`).

## 3. Risiko terbuka & limitasi
- **NOT VERIFIED di device:** Batch 89–95 (alarm multi-rule, rule baru langsung evaluasi, DND/full-screen prompt, `AlarmActivity`). Terkonfirmasi user: alarm bunyi saat app di-kill (Batch 87–88), Drain mAh riil (Batch 53).
- **OEM (batas platform, bukan bug kode):** Transsion XOS tidak menampilkan app pihak ketiga di layar DND access; Autostart OEM hanya manual (daftar `ComponentName` tak dijamin); DND bypass butuh grant manual; izin full-screen intent API 34+ bisa dicabut → fallback notifikasi biasa.
- Ikon alarm-clock status bar permanen (trade-off `setAlarmClock`). `firedRuleIds` reset saat service restart (alarm bisa bunyi ulang 1×).
- Auto-Hibernate (WorkManager 30 mnt) belum terbukti jalan di Doze/OEM agresif. Blocklist Force Stop bisa tak mencakup package OEM kritis lain.
- `BatteryStatsParser`: format `dumpsys batterystats` tidak terdokumentasi; tervalidasi 1 device (Transsion XOS).
- Health% = heuristik 87% sampai kalibrasi selesai; kapasitas desain default 5000 mAh (hardcode). Rule lama PERCENT_BELOW + `requireCharging=true` tidak dimigrasi (user edit manual).
- `app/schemas/` belum ada di source (belum ter-commit) → riwayat skema JSON v1–v4 belum tersimpan.
- **NOT VERIFIED (Batch 1.0.1 + 1.0.2):** (a) hasil `release.yml` untuk commit Batch 1.0.1 (job `build-release` masih `in_progress` saat laporan run 1 dirakit); plugin detekt 1.23.6 ikut di-resolve build rilis (rollback bila merah: hapus 1 baris plugin, import `Detekt`, blok `detekt {}`/`tasks.withType<Detekt>`); (b) Batch 1.0.2: kompilasi `by lazy` pada `VcTab.all`, impor ikon `automirrored` (Compose BOM 2024.06.00), tab bawah tampil normal di device; alur cek/unduh update setelah edit `UpdateManager`; efek filter SpotBugs (regex `Class`/`Method` baru); (c) nama secret GitHub yang benar-benar terisi tak bisa diperiksa dari source (build hijau Batch 1.0.0 menyiratkan nama `ANDROID_*` terisi).
- `release.yml` (Protected) belum mengadopsi hardening rilis Sortify (publish cadangan `gh`, unggah APK sebagai artifact sebelum Release, `make_latest`, pin `ubuntu-24.04`, naik versi action) — SENGAJA ditunda (satu variabel risiko per batch; tag rilis VoltCare unik per run sehingga skenario "Latest macet" Sortify tidak berlaku).

## 4. Antrian terbuka
- **#33 (MED)** `BackHandler` saat StressTest RUNNING — `StressTestScreen.kt`.
- **#34 (MED)** Dialog konfirmasi sebelum aktifkan Auto-Hibernate — `DrainScreen.kt`.
- **#36 (LOW)** Tombol Batal di dialog Checking/Downloading Update — `UpdateScreen.kt`.
- **#37 (LOW)** Dialog konfirmasi Force Stop (opsional) — `DrainScreen.kt`.
- **Temuan audit #8 (LOW, tanpa nomor)** `contentDescription` duplikat `NavigationBarItem` — `NavGraph.kt`.
- **Restyle iOS (roadmap):** #38 NavigationBar translucent/blur • #39 Cupertino AlertDialog/action sheet • #40 Switch/Button iOS • #41 squircle Shape (opsional).
- **Housekeeping (sisa triase run 1, nyata tapi kecil; satu batch gabungan, edit 1 baris/titik):** `UsageStatsHelper.kt:84,260` `hours * 60 * 60 * 1000L` -> `hours * 3_600_000L` (ICAST) • `ShizukuManager.kt:133` `InputStreamReader(..., Charsets.UTF_8)` (DM_DEFAULT_ENCODING) • `BatteryUtils.kt:74` `in 500..1200`/`in 1201..2500` setelah `< 500` -> `<= 1200`/`<= 2500` (UC_USELESS_CONDITION; hasil identik) • 2 `NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` di baris hasil-inline (`AlarmCheckReceiver.kt:338`, `BatteryMonitorService.kt:489`) belum ditriase • lint: ObsoleteSdkInt `AlarmPlayer.kt:100/106/214` + `VoltCareApplication.kt:45` (Protected), UnusedResources (`pv_*` colors, `tab_*` strings, `ic_launcher_round`), TypographyEllipsis `strings.xml:13,19`, AutoboxingStateCreation x3 (Alarm/Drain/Stress), MonochromeLauncherIcon • Kotlin: `LinearProgressIndicator(Float)` deprecated `UpdateScreen.kt:119`, `getParcelableExtra` deprecated `RulesScreen.kt:288`. Disengaja/ditunda: BatteryLife (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, app personal), OldTargetApi + 12 GradleDependency (targetSdk/dependensi Protected, bump = risiko build). Terpisah: commit `app/schemas/` setelah build pertama sukses.
- **#42 (LOW)** UI memakai `collectAsState()` (4 layar: Dashboard, History, Rules, Update) sedangkan guard Android §3 meminta `collectAsStateWithLifecycle`; butuh dependensi `androidx.lifecycle:lifecycle-runtime-compose` (belum dideklarasikan) — batch terpisah, tes rotasi/lifecycle di device.
- **Opsional (hanya jika user minta):** hardening publish rilis ala Sortify (lihat Risiko), `lint { checkReleaseBuilds = false }` (mengubah gerbang lintVital rilis).
- **Dormant (hanya jika user minta eksplisit):** P1 audit eksternal Batch 57 — bahasa teknis Drain, onboarding izin, deskripsi metrik Dashboard, tooltip ikon header, copy Stress Test. `FEATURE_PARITY_GOALS.md`: tuntas kecuali #8 (platform-limited).

## 5. Dokumen
`CHANGELOG.md` (rilis) • `UX_AUDIT.md` (audit UX Batch 80) • `FEATURE_PARITY_GOALS.md` (matrix gap) • `FILE_MANIFEST.txt` (disinkronkan Batch 1.0.1) • `docs/archive/PROJECT_STATE_Batch1-95.md` (riwayat) • `config/` (detekt, SpotBugs) • `.github/workflows/android-artifact.yml` (laporan CI).

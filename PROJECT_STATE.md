# PROJECT_STATE.md
(Live state saja: fakta aktif terverifikasi. Riwayat Batch 1–95 lengkap: `docs/archive/PROJECT_STATE_Batch1-95.md`)

## [RESUME POINT]
`[release.yml GAGAL run 4 + artifact tak terbentuk] -> [SELESAI di source Batch 1.0.5: deteksi gagal diperbaiki (PIPESTATUS), artifact log_fail/waktu/APK, laporan CI memuat kutipan log gagal release.yml; AKAR KEGAGALAN BUILD NOT VERIFIED (log tak pernah terunggah)] -> [Push Batch 1.0.5, buka run release: unggah VLT_laporan-untuk-claude_run<N> (bagian LOG GAGAL release.yml) atau log_fail_*; perbaiki akar masalah dari log itu; baru lanjut UX #33]`

---

## 1. Identitas & status (terverifikasi dari source)
- **Produk:** VoltCare — monitor & kesehatan baterai Android, 100% lokal/offline. Kotlin + Jetpack Compose + Room (KSP) + Foreground Service.
- **Identitas:** `applicationId`/namespace `com.voltcare.app` • repo `FDzaki-dev/VoltCare` • folder Termux `~/projects/VoltCare` • remote `https://github.com/FDzaki-dev/VoltCare.git`. Path/nama `PowerVaultHealthPro` = historis, tidak berlaku.
- **Versi:** `versionName` `1.0.58`; `versionCode` AUTO dari `GITHUB_RUN_NUMBER` (fallback 1). `minSdk` 29, `targetSdk`/`compileSdk` 34 (Protected, tidak diubah). Compose BOM 2024.06.00, material3 1.2.1, Room DB v4 (`voltcare_db`), OkHttp 4.12.0, WorkManager 2.9.1, Shizuku 13.1.5. R8 minify + shrinkResources aktif (release).
- **Basis source:** ZIP `VoltCare-1_0_58-87` = isi fitur terakhir **Batch 95** (2026-09-01). Tag rilis `v1.0.58-87` tersirat dari nama ZIP (inferensi, belum dikonfirmasi user).
- **Penomoran:** Batch lama 1–95 = riwayat (archive). Pipeline v1.0 mulai **Batch 1.0.0** (restrukturisasi, build hijau menurut user); **Batch 1.0.1** = adaptasi konfigurasi CI; **Batch 1.0.2** = triase laporan CI run 1 + hardening internal; **Batch 1.0.3** = sisa temuan nyata SpotBugs run 2; **Batch 1.0.4** = filter 2 titik SpotBugs hasil-inline terakhir, config saja; **Batch 1.0.5** = perbaikan deteksi kegagalan + artifact di `release.yml` dan kutipan log gagal di laporan CI, 0 kode app (versionName tetap 1.0.58 di semuanya: tanpa fitur/perubahan perilaku yang terlihat). Tidak mengubah Git history/tag, Gradle version, signing, identitas app.
- **UI:** 4 tab (Dashboard, Riwayat, Penguras, Aturan) + StressTest (FAB Dashboard) + dialog Update (ikon kanan header) + status Shizuku (ikon kiri header) + `AlarmActivity` (layar alarm full-screen).
- **Fitur aktif:** Dashboard live + Kalibrasi 3× (Health% riil) + Cycle presisi • Riwayat adaptif + CSV • Drain Analyzer (proxy waktu pakai; mAh riil via Shizuku; Force Stop; Auto-Hibernate 30 mnt + whitelist) • Aturan cerdas (PERCENT_ABOVE/BELOW, TEMP_ABOVE, requireCharging, hari aktif, ALARM/NOTIFY, nada custom, loop, preset Batas Charge) • Alarm full-screen ala jam • In-app updater (GitHub Release) • Shizuku opsional • Crash logger `Documents/VoltCare/logs/`.

## 2. Keputusan & konvensi tetap
**Artifact & versi**
- ZIP output `VoltCare_v<Batch>.zip`, isi project FLAT di root. APK release `VoltCare_v<Versi>_<Run>.apk` (otomatis dari `rootProject.name`). Commit satu baris `Batch <versi>: <deskripsi>`.
- `versionName` hanya di-bump saat batch berisi fitur/fix yang di-present (docs-only boleh skip). Balasan chat WAJIB menyebut `versionName` + ringkasan fitur/fix batch itu saja.
- ZIP/source terbaru dari user meng-override Git; jangan gabungkan file obsolete.

**Protected (edit parsial, dilarang structural rewrite):** `AndroidManifest.xml`, `app/build.gradle.kts`, `settings.gradle.kts`, root `build.gradle.kts`, `MainActivity.kt`, `VoltCareApplication.kt`, `NavGraph.kt`, `AppDatabase.kt` + 3 Entity + 3 DAO, `release.keystore`, `.gitignore`, `.gitattributes`, `.github/workflows/release.yml`.

**Signing/CI:** sumber kebenaran signing = GitHub Secrets; `release.keystore` gitignored, jangan regenerate. `release.yml` membaca nama LAMA `ANDROID_KEYSTORE_BASE64`/`ANDROID_KEYSTORE_PASSWORD`/`ANDROID_KEY_ALIAS`/`ANDROID_KEY_PASSWORD` DAHULU, lalu nama BOX B (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEYALIAS`/`KEY_ALIAS`, `KEY_PASSWORD`) sebagai cadangan (urutan sengaja: menjalankan ulang BOX B tidak boleh menggeser signing selama nama lama terisi). `release.yml`: stale-run guard, signed-APK guard, release notes dari `git log`; langkah build `shell: bash` + exit code Gradle dibaca lewat `${PIPESTATUS[0]}` (Batch 1.0.5; sebelumnya `| tee` tanpa pipefail menelan kegagalan → `outcome` tak pernah `failure`). Artifact (retensi 7 hari, semua NOT VERIFIED di runner sampai run Batch 1.0.5): `log_fail_<ver>_<run>` (log Gradle + ringkasan waktu, hanya saat gagal), `VLT_waktu-build_run<N>` (waktu kompilasi, selalu), `VLT_apk_v<ver>_run<N>` (APK signed, sebelum Release, `continue-on-error`). Gradle wrapper JAR tidak ada → CI memakai `gradle` 8.7 langsung.
- **CI analisis (non-blocking, terpisah dari rilis):** `.github/workflows/android-artifact.yml` (push `main` + manual, `ubuntu-24.04`) menjalankan detekt, `detektDebug` (typed), `lintDebug`, ArchUnit (`ArchitectureTest`), SpotBugs (`-Pvoltcare.spotbugs=true`), `testDebugUnitTest`, lalu merakit satu berkas `laporan-untuk-claude.txt` → artifact `VLT_laporan-untuk-claude_run<N>` (retensi 7 hari). Konfigurasi: `config/detekt/{detekt,detekt-typed}.yml` (mode whitelist, detekt 1.23.6), `config/spotbugs/{spotbugs.gradle.kts,exclude.xml}` (baseline noise Kotlin + blok triase Batch 1.0.2 berbukti per blok; triase Sortify TIDAK dibawa). `NOT VERIFIED` ≠ bersih. `release.yml` tidak memanggil satu pun task analisis. Daftar laporan SpotBugs dipotong 80 lokasi/aturan.
- **Hasil laporan run 4 (commit Batch 1.0.4, VERIFIED):** semua exit 0 • detekt 0, detektDebug 0, ArchUnit 10 aturan/0 pelanggaran, tes unit 1 lulus • SpotBugs 0 (run 1: 195 → run 2: 6 → run 3: 2 → run 4: 0; filter 1.0.4 efektif) • lint 35 isu (0 error; daftar identik run 2-3) • peringatan Kotlin 2 • kompilasi debug OK • job 2m17s, Gradle 1m45s, cache HIT prefix 1487 MB (runner 4 vCPU/16 GB).
- **`release.yml` pada commit yang sama (run 4): job `build-release` GAGAL** (langkah "Build signed release APK" 29 dtk, lalu job gagal). Daftar langkah di laporan hanya menampilkan langkah ≥1 dtk; langkah penyebab dan galat Gradle NOT VERIFIED karena log tak pernah terunggah. Artifact release.yml = nol: bukan hanya karena gagal; artifact APK memang tidak pernah ada, waktu kompilasi tak dicatat, dan `log_fail_*` tak pernah terpicu (akar: `| tee` tanpa pipefail; log Batch 22 ternyata ZIP log dari UI, bukan artifact, jadi `log_fail_*` tak pernah terbukti jalan).
- **Cakupan Batch 1.0.5:** 4 berkas, 0 kode app: `.github/workflows/release.yml` (Protected, edit parsial: step build, 3 step upload), `.github/workflows/android-artifact.yml` (laporan: langkah gagal <1 dtk tampil, baris `release.yml: ...` di RINGKASAN, bagian `LOG GAGAL release.yml` berisi `##[error]` + blok FAILURE + ekor Gradle dari API log job), `PROJECT_STATE.md`, `CHANGELOG.md`.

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
- **BLOCKER — build release GAGAL (run 4, commit Batch 1.0.4), penyebab NOT VERIFIED.** Kandidat yang tak bisa dibedakan dari source (jangan dianggap fakta): (i) perubahan Batch 1.0.1-1.0.3 yang hanya berefek di varian release (plugin detekt di-resolve build rilis, `lint { ignoreTestSources }`/lintVitalRelease, R8/shrinkResources, kode hasil triase 1.0.2-1.0.3); (ii) runner `ubuntu-latest` (rilis) vs `ubuntu-24.04` (laporan; debug hijau di sana) — selisih JDK/SDK image; (iii) secret keystore/alias kosong atau berbeda nama. Debug (compile, lint, tes) HIJAU di run 4, jadi sumber Kotlin kemungkinan bukan penyebab. Tunggu log dari run Batch 1.0.5; JANGAN menebak perbaikan build tanpa log.
- **NOT VERIFIED (Batch 1.0.1-1.0.5):** (a) isi artifact/langkah baru `release.yml` Batch 1.0.5 (`log_fail_*`, `VLT_waktu-build_run<N>`, `VLT_apk_v*`) dan bagian `LOG GAGAL release.yml` di laporan: diuji lokal dengan `gradle`/`gh` tiruan (exit code, isi berkas, kondisi `if`), BUKAN di runner; klaim "tanpa `pipefail` di shell default" bersumber dokumentasi GitHub + reproduksi shell lokal, bertentangan dengan ADR runner 0277 → perilaku asli runner baru terbukti oleh run berikutnya (perbaikan sengaja eksplisit sehingga benar di kedua kemungkinan); (b) di device: tab bawah tampil normal (`VcTab.all` lazy), alur cek/unduh update (`UpdateManager`), label kecepatan charger, jendela waktu Drain/Usage Stats; (c) nama secret GitHub yang benar-benar terisi tak bisa diperiksa dari source (build hijau Batch 1.0.0 menurut user menyiratkan nama `ANDROID_*` terisi).
- `release.yml` (Protected) belum mengadopsi sisa hardening rilis Sortify (publish cadangan `gh`, `make_latest`, pin `ubuntu-24.04`, naik versi action; unggah APK sebagai artifact SUDAH diadopsi Batch 1.0.5) — SENGAJA ditunda (satu variabel risiko per batch; tag rilis VoltCare unik per run sehingga skenario "Latest macet" Sortify tidak berlaku).

## 4. Antrian terbuka
- **#BLOCKER** Diagnosis + perbaikan kegagalan build release dari log run Batch 1.0.5 (lihat Risiko) — `release.yml`/`app/build.gradle.kts` Protected, edit parsial.
- **#33 (MED)** `BackHandler` saat StressTest RUNNING — `StressTestScreen.kt`.
- **#34 (MED)** Dialog konfirmasi sebelum aktifkan Auto-Hibernate — `DrainScreen.kt`.
- **#36 (LOW)** Tombol Batal di dialog Checking/Downloading Update — `UpdateScreen.kt`.
- **#37 (LOW)** Dialog konfirmasi Force Stop (opsional) — `DrainScreen.kt`.
- **Temuan audit #8 (LOW, tanpa nomor)** `contentDescription` duplikat `NavigationBarItem` — `NavGraph.kt`.
- **Restyle iOS (roadmap):** #38 NavigationBar translucent/blur • #39 Cupertino AlertDialog/action sheet • #40 Switch/Button iOS • #41 squircle Shape (opsional).
- **Housekeeping (sisa run 3, kosmetik; tak ada temuan nyata SpotBugs/detekt/ArchUnit tersisa):** lint: ObsoleteSdkInt `AlarmPlayer.kt:100/106/214` + `VoltCareApplication.kt:45` (Protected), UnusedResources (`pv_*` colors, `tab_*` strings, `ic_launcher_round`), TypographyEllipsis `strings.xml:13,19`, AutoboxingStateCreation x3 (Alarm/Drain/Stress), MonochromeLauncherIcon • Kotlin: `LinearProgressIndicator(Float)` deprecated `UpdateScreen.kt:119`, `getParcelableExtra` deprecated `RulesScreen.kt:288`. Disengaja/ditunda: BatteryLife (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, app personal), OldTargetApi + 12 GradleDependency (targetSdk/dependensi Protected, bump = risiko build). Terpisah: commit `app/schemas/` setelah build pertama sukses.
- **#42 (LOW)** UI memakai `collectAsState()` (4 layar: Dashboard, History, Rules, Update) sedangkan guard Android §3 meminta `collectAsStateWithLifecycle`; butuh dependensi `androidx.lifecycle:lifecycle-runtime-compose` (belum dideklarasikan) — batch terpisah, tes rotasi/lifecycle di device.
- **Opsional (hanya jika user minta):** hardening publish rilis ala Sortify (lihat Risiko), `lint { checkReleaseBuilds = false }` (mengubah gerbang lintVital rilis).
- **Dormant (hanya jika user minta eksplisit):** P1 audit eksternal Batch 57 — bahasa teknis Drain, onboarding izin, deskripsi metrik Dashboard, tooltip ikon header, copy Stress Test. `FEATURE_PARITY_GOALS.md`: tuntas kecuali #8 (platform-limited).

## 5. Dokumen
`CHANGELOG.md` (rilis) • `UX_AUDIT.md` (audit UX Batch 80) • `FEATURE_PARITY_GOALS.md` (matrix gap) • `FILE_MANIFEST.txt` (disinkronkan Batch 1.0.1) • `docs/archive/PROJECT_STATE_Batch1-95.md` (riwayat) • `config/` (detekt, SpotBugs) • `.github/workflows/android-artifact.yml` (laporan CI).

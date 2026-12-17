# CHANGELOG.md
(Urutan DESCENDING - entri terbaru di paling atas)

## [v1.0.58-batch1.0.150] - 2026-12-17
### Fixed
- Penguras: anggaran tinggi layar tanpa-scroll tidak lagi konstanta satu fontScale (1,15). `drainLayoutFor` mengalikan blok tetap dan tinggi baris app dengan pengali anggaran teks dari fontScale perangkat; teks lebih besar memuat lebih sedikit baris app (baris pintu lembar tetap utuh), teks lebih kecil memuat lebih banyak (maks 6). Pada fontScale 1,15 hasil identik dengan sebelumnya.
### Added
- Tes unit `DrainLayoutBudgetTest`.
### Note
- Berkas kode: `DrainScreen.kt`, `DrainLayoutBudgetTest.kt` (baru). NOT VERIFIED: kompilasi/CI (sandbox tanpa Android SDK/Maven) dan tampilan di perangkat. Aturan tab (`rulesLayoutFor`) belum diubah (antrean berikutnya).

## [v1.0.58-batch1.0.149] - 2026-12-17
### Added
- Tes unit `SheetPagingPermissionTest`: pembagi halaman lembar (`SheetPaging.plan`: halaman seimbang, ruang sempit = satu baris per halaman, masukan liar aman, tak ada halaman kosong), pengali anggaran teks (`textBudgetFactor`: 1 di fontScale 1,15, monoton, berbatas), daftar izin menurut API (29/31/34+) dan ringkasan izin penting.
### Note
- Tanpa perubahan perilaku app. Log perangkat run 236 (Batch 1.0.148): terpasang, tanpa crash/ANR/exception. NOT VERIFIED: kompilasi/CI (sandbox tanpa Android SDK/Maven).

## [v1.0.58-batch1.0.148] - 2026-12-17
### Fixed
- Dashboard: anggaran tinggi layar tanpa-scroll tidak lagi konstanta satu fontScale (1,15). `dashLayoutFor` mengalikan blok tetap (kartu Kondisi Baterai, pintu lembar, chrome hero) dengan pengali anggaran teks dari fontScale perangkat; teks lebih besar menyusutkan cincin lebih dulu (mode ringkas bila perlu) sehingga kartu tidak terpotong, teks lebih kecil memberi cincin lebih besar. Pada fontScale 1,15 hasil identik dengan sebelumnya. Spacer tahap-komposisi dan tinggi minimum kartu pintu lembar memakai angka yang sama (hero tidak berubah ukuran antar-tahap).
### Added
- Tes unit `DashLayoutBudgetTest` (anggaran Dashboard menurut fontScale; batas cincin 88-160 dp; mode ringkas pada layar sangat pendek).
### Note
- Berkas kode: `DashboardScreen.kt`, `DashLayoutBudgetTest.kt` (baru). NOT VERIFIED: kompilasi/CI (sandbox tanpa Android SDK/Maven) dan tampilan di perangkat.

## [v1.0.58-batch1.0.147] - 2026-12-17
### Fixed
- Panah pager lembar (`SheetPager`) di tema non-Phosphor tidak bergetar saat diketuk; kini memakai getar ketukan tegas (`HapticHelper.tap`) seperti kontrol lain.
### Added
- Tes unit `SheetPaneRegistry`: geser memindah halaman pager lebih dulu lalu panel, tidak berputar di ujung, geseran pendek diabaikan, pager dilepas hanya oleh pemegangnya; pagar sumber pendaftaran pager + getar panah.
### Note
- Log perangkat run 234 (Batch 1.0.146): tanpa crash/ANR; geser halaman + getar terbukti di log; akses Jangan Ganggu = ya. Berkas kode: `VcSheet.kt`, `SheetSwipeAndTestTimerTest.kt`. NOT VERIFIED: kompilasi/CI (sandbox tanpa Android SDK/Maven).

## [v1.0.58-batch1.0.146] - 2026-12-17
### Changed
- Kartu Uji Alarm dirombak lebih premium: kepala berlencana ikon, panel waktu cekung berangka besar MM:SS (saat berjalan: sisa waktu + batang progres), 4 pil preset sejajar selebar sama satu baris (tanpa riak, getar tegas), isian menit/detik berangka tebal bersudut membulat, Mulai/Batal selebar sama. Isi, timer, dan perilaku tidak berubah.
### Added
- Geser horizontal memindah HALAMAN di semua lembar berhalaman (Tampilan/Pengaturan, Izin, Aturan, Penguras) tanpa harus lewat gagang atau panah: `SheetPager` mendaftar ke `SheetPaneRegistry`; halaman lebih dulu, bila sudah di ujung lanjut ke panel.
### Fixed
- Pil preset Uji Alarm tidak lagi terdaftar sebagai panel lembar (geser horizontal sebelumnya bisa mengganti preset tanpa sengaja).
### Note
- Berkas kode: `SettingsScreen.kt`, `VcSheet.kt`. NOT VERIFIED: kompilasi/CI (sandbox tanpa Android SDK/Maven; hanya tinjauan statis) dan tampilan/gestur di perangkat. Tes unit `SheetPaneRegistry.swipe` belum dibuat (batas 1-2 berkas kode per sesi).

## [v1.0.58-batch1.0.145] - 2026-12-17
### Fixed
- Kompilasi Batch 1.0.144 gagal di CI run 232 (4 galat): `Settings.ACTION_NOTIFICATION_POLICY_ACCESS_DETAIL_SETTINGS` tidak tersedia -> diganti string aksi `android.settings.NOTIFICATION_POLICY_ACCESS_DETAIL_SETTINGS` (cadangan ke daftar umum tetap); impor `isEm`/`isSp` dihapus (anggota `TextUnit`, bukan ekstensi top-level). Fitur 1.0.144 tidak berubah.
### Note
- Berkas kode: `PermissionStatusCard.kt`, `HistoryScreen.kt`. NOT VERIFIED: kompilasi/CI dan perangkat.

## [v1.0.58-batch1.0.144] - 2026-12-17
### Fixed
- Jangan Ganggu tidak muncul di daftar "Akses Jangan Ganggu" sistem: `AndroidManifest.xml` tidak mendeklarasikan `ACCESS_NOTIFICATION_POLICY` (daftar sistem hanya memuat app yang memintanya). Izin ditambahkan; "Atur" Jangan Ganggu kini membuka halaman rincian VoltCare (API 30+, cadangan: daftar umum).
- Teks/kartu terpotong, tidak mengikuti DPI/fontScale: panel Izin menghitung tinggi baris dari tinggi garis teks nyata perangkat dan tinggi tersedia; bila tak muat, daftar dibagi halaman seimbang dengan pager (bukan dipotong). Slot kanan baris 96 -> 80 dp supaya judul lebih jarang membungkus. Riwayat: kartu tren mengisi sisa tinggi (grafik menyesuaikan), kartu "Kesimpulan & Simpan" ukuran tetap sehingga tidak terpotong; anggaran mode lega/ringkas diskalakan fontScale.
### Changed
- Pengaturan: bukan lagi satu kolom menjalar ke bawah. Layar = menu 4 baris tanpa scroll (Tampilan, Privasi, Uji Alarm, Diagnostik); tiap baris membuka lembar bawah sendiri berisi kelompoknya (isi dipindah utuh). Daftar tema di lembar dibagi halaman (`SheetPager`) menurut tinggi tersedia.
### Note
- Berkas kode: `AndroidManifest.xml`, `PermissionStatusCard.kt`, `SettingsScreen.kt`, `HistoryScreen.kt` (pembagi halaman `SheetPaging` + `lineHeightDp` di sini). NOT VERIFIED: kompilasi/CI (sandbox tanpa Android SDK/Maven; hanya tinjauan statis) dan tampilan di perangkat.

## [v1.0.58-batch1.0.143] - 2026-12-17
### Added
- Kartu Status Izin di Dashboard (`PermissionStatusCard.kt`, berkas baru): lembar bawah Dashboard kini punya dua panel lewat pil sejajar (bisa digeser): "Saran & Aksi" (isi lama, tidak berubah) dan "Izin". Panel Izin = satu kartu berisi ringkasan "Izin penting: N dari M aktif" (chip "Siap" hijau / "Perlu diatur" kuning, kartu bersorot kuning bila ada izin penting belum aktif) dan satu baris per izin: Notifikasi, Tanpa batasan baterai, Alarm tepat waktu (API 31+), Alarm layar penuh (API 34+), serta opsional Jangan Ganggu dan Akses penggunaan. Tiap baris = ikon + judul + keterangan + slot kanan selebar tetap (chip "Aktif" atau tombol "Atur" per tema: Klein dorong, Phosphor `.crt-btn`, lainnya Button M3; getar ketukan tegas). "Atur" membuka halaman sistem izin itu (gagal -> detail app). Status dibaca ulang tiap ON_RESUME (kembali dari Settings langsung menyegarkan) di `Dispatchers.IO`.
### Changed
- `DashboardSheet.kt`: judul statis "Saran & Aksi Cepat" diganti pil panel "Saran & Aksi | Izin"; isi panel pertama dipindah ke `ActionsPane` tanpa perubahan isi/logika (saran, Siklus Charge, Tes Baterai, Kalibrasi).
### Note
- Murni informasi + pintasan: TIDAK meminta izin sendiri; prompt sekali-seumur-data `MainActivity` dan jalur alarm tidak disentuh. Layar utama Dashboard tidak berubah (anggaran tinggi tanpa-scroll penuh). detekt lokal lulus (0 temuan, 2 berkas). NOT VERIFIED: kompilasi/CI Batch 1.0.141-1.0.143 dan tampilan di perangkat (tinggi panel Izin pada fontScale 1,15; semua tema; Settings lalu kembali = status menyegar). Tes unit untuk `permissionItemsFor`/`summarizePermissions` (fungsi murni) belum dibuat (batas 1-2 berkas kode per sesi).

## [v1.0.58-batch1.0.142] - 2026-12-17
### Added
- Layar alarm tema Klasik didesain ulang (`ClassicAlarmScreen`, berkas baru; menggantikan tata letak merah polos lama): gaya iOS datar yang mengikuti mode terang/gelap sistem. Lencana `ALARM AKTIF` pil bergaris merah berlampu bulat berkedip, garis pemisah, panel bersudut besar berisi cakram lonceng merah di tengah halo konsentris yang berdenyut, judul, batang merah, dan nama aturan; kontrol geser pil merah. Terpusat dan simetris; nama aturan panjang membungkus tanpa ellipsis; tanpa riak, blur, atau shader.
### Changed
- `DefaultAlarmScreen` dihapus dari `AlarmActivity.kt`: setiap tema kini punya layar alarm sendiri (Phosphor, relief, Cosmic Orange, Glass Burgundy, Klasik). Mekanik geser-untuk-matikan tidak berubah.
### Note
- detekt lokal lulus untuk berkas baru. NOT VERIFIED: kompilasi/CI Batch 1.0.141-1.0.142 dan tampilan di perangkat (uji mode terang DAN gelap).

## [v1.0.58-batch1.0.141] - 2026-12-17
### Added
- Layar alarm tema Glass Burgundy didesain ulang (`GlassAlarmScreen`, berkas baru): lencana `ALARM AKTIF` pil merah tua berlampu bulat berkedip, garis pemisah es memudar di kedua ujung, panel kaca (tint pekat, kilau diagonal, tepi miring 3D) berisi manik kaca berikon lonceng merah (cincin terang kiri-atas + es kanan-bawah, dua kilau lengkung berseberangan), judul, batang merah, dan nama aturan; kontrol geser pil rose berbibir kaca putih dan dinding burgundy. Terpusat dan simetris; nama aturan panjang membungkus tanpa ellipsis; tanpa riak, blur, atau shader.
### Fixed
- SpotBugs run 140 (1x NP_NULL `CosmicAlarmScreen.kt:195`, pola lambda `drawBehind`): disaring di `config/spotbugs/exclude.xml`, dibatasi ke fasad `CosmicAlarmScreenKt` dan `GlassAlarmScreenKt`.
### Note
- Run 140 VERIFIED: build/rilis hijau, 306 tes lulus, detekt 0 temuan. detekt lokal lulus untuk berkas baru. NOT VERIFIED: kompilasi/CI Batch 1.0.141 dan tampilan di perangkat. Hanya Klasik yang masih tata letak lama.

## [v1.0.58-batch1.0.140] - 2026-12-17
### Added
- Layar alarm tema Cosmic Orange didesain ulang (`CosmicAlarmScreen`, berkas baru): lencana `ALARM AKTIF` pil merah tua dengan lampu bulat berkedip, garis pemisah memudar di kedua ujung, panel kartu Cosmic (tint indigo + rim hangat-dingin) berisi orb lonceng oranye timbul berdinding ember di tengah dua cincin orbit, judul, batang merah, dan nama aturan; kontrol geser pil oranye (jalur gelap berbingkai oranye, kenop timbul). Semua terpusat dan simetris; nama aturan panjang membungkus tanpa ellipsis; tanpa riak, blur, atau shader.
### Note
- Konfirmasi user: animasi fade lembar dan timer Uji Alarm (1.0.139) sudah sesuai. detekt lokal lulus (0 temuan). NOT VERIFIED: kompilasi/CI dan tampilan di perangkat. Glass Burgundy dan Klasik masih tata letak lama.

## [v1.0.58-batch1.0.139] - 2026-12-17
### Fixed
- Peralihan panel lembar kini beranimasi: isi lama memudar keluar (90 ms), panel diganti, isi baru memudar masuk (140 ms), selaras animasi lembar (fade). Berlaku untuk geser DAN ketuk pil di lembar Riwayat, Penguras, dan editor Aturan (`SheetPaneFade` di `VcSheet.kt`; hanya satu panel tersusun pada satu waktu).
- Timer Uji Alarm tidak lagi menunggu app dibuka saat layar terkunci: dijadwalkan lewat `setAlarmClock` (pola alarm sungguhan; `setExactAndAllowWhileIdle` ditunda Doze/OEM sampai perangkat dipakai). `startActivity` langsung selalu dicoba dan notifikasi full-screen-intent ikut bila app tidak di depan; notifikasi dibatalkan saat layar uji dimatikan. Harga: ikon jam alarm di status bar selama timer berjalan.
### Note
- NOT VERIFIED: kompilasi/CI dan perangkat (layar terkunci: timer 10 dtk lalu kunci layar HARUS menampilkan layar alarm tema aktif tepat waktu). 2 tes baru di `SheetSwipeAndTestTimerTest`.

## [v1.0.58-batch1.0.138] - 2026-12-17
### Added
- Gestur geser antar panel di semua lembar bawah: geser ke kiri = panel berikutnya, ke kanan = sebelumnya (Riwayat: Kesimpulan | Simpan Data; Penguras: Pengaturan | Daftar App; editor Aturan: Kondisi | Aksi). Geser di seluruh isi lembar (juga ruang kosong), minimal 56 dp, satu perpindahan per gestur, tidak berputar di ujung, getar ketukan tegas saat panel berpindah. Mekanisme bersama: `HistorySegmented` mendaftar ke `VcSheet` (`SheetPaneRegistry`), jadi tiap lembar otomatis ikut; lembar/tampilan tanpa pilihan panel (Dashboard, aksi satu app, rincian aturan) tidak bereaksi.
- Menu Pengaturan > "Uji Alarm": timer custom (menit + detik, atau preset 10 dtk / 30 dtk / 1 mnt / 5 mnt; 3 dtk sampai 99:59) untuk menguji TEMA layar alarm. Saat waktu habis `AlarmActivity` tampil dengan tema aktif (tanpa suara, tanpa aturan sungguhan). Jalan saat app ditutup/layar terkunci (`setExactAndAllowWhileIdle` -> `AlarmTestReceiver`); app di depan = layar langsung, selain itu notifikasi full-screen-intent. Hitung mundur "Sisa mm:ss", tombol Mulai/Batal selebar sama (Phosphor = `PhosphorButton`).
### Note
- NOT VERIFIED: kompilasi/CI dan perangkat. 13 tes baru `SheetSwipeAndTestTimerTest`. Receiver baru di manifest (tidak diekspor); rantai alarm sungguhan tidak disentuh.

## [v1.0.58-batch1.0.137] - 2026-12-17
### Fixed
- Setelah alarm dimatikan dan layar dibuka kunci, VoltCare tidak lagi "mental" muncul ke depan: `AlarmActivity` kini berjalan di task sendiri (`android:taskAffinity=""`, sebelumnya menumpang di atas task app) dan menutup seluruh task lewat `finishAndRemoveTask()`.
- Layar alarm tidak lagi terlalu besar: skala `AlarmSize` (ikon 48 dp, blok lonceng relief 68 dp, judul 18 sp, nama aturan 15 sp, bantalan panel lebih tipis) seragam di tema Phosphor, relief, dan bawaan.
### Note
- NOT VERIFIED: kompilasi/CI dan perangkat. 2 tes baru di `AlarmEdgeTest` (skala + pagar manifest/`finishAndRemoveTask`).

## [v1.0.58-batch1.0.136] - 2026-12-17
### Added
- Layar alarm penuh tema relief (Klein + varian Burgundy/Emerald/Monokrom) didesain ulang (`ReliefAlarmScreen`): lencana `ALARM AKTIF` bersudut potong dengan lampu persegi berkedip, lempeng timbul berwash merah (ekstrusi + ornamen keluarga) berisi blok lonceng aksen, judul Alabaster, batang merah, dan nama aturan; kontrol geser bergaya relief (jalur cekung, kenop timbul berekstrusi aksen).
### Fixed
- Dinding ekstrusi kenop geser kini mengikuti bentuk kenop (tidak menyisakan sudut persegi pada kenop bersudut potong); Phosphor tidak berubah.
- SpotBugs run 135 (4x NP_NULL `PhosphorAlarmScreen`/`SlideToDismiss`, pola `remember`): disaring di `config/spotbugs/exclude.xml`, dibatasi ke tiga metode.
### Note
- Run 135 VERIFIED: build/rilis hijau, 285 tes lulus. NOT VERIFIED: kompilasi/CI Batch 1.0.136 dan tampilan di perangkat. 4 tes kontras baru di `AlarmEdgeTest`. Cosmic Orange, Glass Burgundy, Klasik masih tata letak lama.

## [v1.0.58-batch1.0.135] - 2026-12-17
### Added
- Layar alarm penuh tema Phosphor CRT didesain ulang (`PhosphorAlarmScreen`): lencana `[ ALARM AKTIF ]` dengan lampu merah berkedip, layar CRT cekung (graticule, scanline, vignette) berisi lonceng, judul merah berpendar, dan nama aturan; kanvas dari latar Phosphor.
- Kontrol geser ke samping `SlideToDismiss` menggantikan tombol "Matikan Alarm" di SEMUA tema: lepas sebelum 85% = kembali, sesudahnya = alarm dimatikan (getar tegas). Kenop Phosphor timbul 3D (ekstrusi habis saat digeser); TalkBack tetap bisa mematikan lewat aksi klik.
### Note
- Tema lain tetap tata letak merah lama (kontrol geser bergaya token M3); redesign per tema menyusul satu per giliran. NOT VERIFIED: kompilasi/CI dan perangkat. 5 tes baru `SlideDismissMath` di `AlarmEdgeTest`.

## [v1.0.58-batch1.0.134] - 2026-12-17
### Fixed
- Getar ketukan tegas (`HapticHelper.tap`) kini juga pada kartu ber-klik di tema Glass, Cosmic, Klein, dan bawaan lewat `VcCard`; Phosphor tidak berubah (sudah bergetar di `PhosphorCard`, tanpa getar ganda).
### Note
- NOT VERIFIED: kompilasi/CI dan rasa getar di perangkat. Tombol M3 non-Phosphor dan `DepthNavBar` belum bergetar.

## [v1.0.58-batch1.0.133] - 2026-12-17
### Added
- Tema Phosphor `.crt-list` fase 3: pemilih tema di Pengaturan memakai `PhosphorSelectableRow` (wash fosfor seketika saat ditekan, rel fosfor pada tema terpilih, tanpa riak M3); tema lain tidak berubah.
### Note
- Riwayat tidak punya daftar interaktif (hanya pintu lembar), jadi tidak ada fase Riwayat. Filter SpotBugs ditambah untuk `PhosphorSelectableRow` (prediksi). NOT VERIFIED: kompilasi/CI dan perangkat.

## [v1.0.58-batch1.0.132] - 2026-12-17
### Fixed
- Getar ketukan tegas dan merata di tema Phosphor: `HapticHelper.tap` (satu denyut 55 ms, amplitudo penuh lewat `Vibrator` langsung) saat klik sah pada `PhosphorButton`, `PhosphorCard` ber-onClick, dan `PhosphorListRow`; tidak lagi bergantung efek haptic bawaan yang lemah.
### Note
- NOT VERIFIED: kompilasi/CI dan rasa getar di perangkat. Tema lain belum diberi getar ketukan.

## [v1.0.58-batch1.0.131] - 2026-12-17
### Added
- Tema Phosphor `.crt-list` fase 2: baris Aturan (layar + lembar) memakai `PhosphorListRow` lewat `RuleListSurface`; tema lain tetap kartu.
- Saklar aturan (semua tema) kini bergetar tegas lewat `HapticHelper` (amplitudo penuh) saat diubah.
### Fixed
- SpotBugs run 130 (2x NP_NULL `PhosphorWiring.kt:456/458`, pola `remember`): disaring di `config/spotbugs/exclude.xml`, dibatasi ke `PhosphorListRow`.
### Note
- Run 130 VERIFIED: build/rilis hijau, 280 tes lulus. NOT VERIFIED: kompilasi/CI Batch 1.0.131 dan perangkat (rasa getar/tekan).

## [v1.0.58-batch1.0.130] - 2026-12-17
### Added
- Tema Phosphor: baris daftar `.crt-list` (`PhosphorListRow`): datar, rel kiri, tekan seketika (wash fosfor + garis kuat + isi turun 1 dp), tanpa riak M3, getar tegas (`HapticHelper`, amplitudo penuh) saat ketukan sah. Dipakai baris app Penguras (`DrainAppRow`, layar + lembar); tema lain tidak berubah.
### Note
- NOT VERIFIED: kompilasi/CI dan perangkat (rasa getar, tampilan rel/tekan). `.crt-slider` ditiadakan (app tanpa Slider).

## [v1.0.58-batch1.0.129] - 2026-12-17
### Fixed
- Layar Riwayat: baris pintu lembar "Kesimpulan & Simpan" tidak lagi terpotong di dasar layar pada fontScale 1,15: tinggi baris 60 -> 84 dp (judul boleh 2 baris), anggaran layar (`HIST_FIXED_*`) +24 dp (grafik sedikit lebih pendek), keterangan jadi "Angka & simpan data".
### Note
- NOT VERIFIED: kompilasi/CI dan ukur di perangkat (angka anggaran = perkiraan).

## [v1.0.58-batch1.0.128] - 2026-12-17
### Fixed
- Teks dialog Update bebas titik-titik: "Mengecek pembaruan", "Mengunduh %1$d%%", "Memasang update" (sebelumnya berakhiran "…") di `strings.xml`. Sapuan ellipsis/riak/asimetri seluruh layar, lembar, header, dan dialog kini selesai.
### Note
- NOT VERIFIED: build/lint dan perangkat.

## [v1.0.58-batch1.0.127] - 2026-12-17
### Fixed
- Ikon header Shizuku dan Cek Update: `HeaderIconButton` (Phosphor = kotak 48 dp sama, lingkaran tekan seketika tanpa riak M3; tema lain tetap `IconButton`). Tombol semua dialog Shizuku/Update: `DialogButton` (Phosphor = `PhosphorButton`, depth 3D seketika, lebar minimal 136 dp; tema lain tetap `TextButton`). `NavGraph.kt` tidak diubah.
### Note
- NOT VERIFIED: kompilasi/CI dan perangkat. Sisa: titik-titik "…" di `strings.xml` (mis. judul unduhan).

## [v1.0.58-batch1.0.126] - 2026-12-17
### Fixed
- Tema Phosphor bebas riak M3 di seluruh app lewat satu titik (`VoltCareTheme`): `LocalRippleConfiguration` = null di dalam `MaterialTheme` saat Phosphor aktif, sehingga riak thumb Switch M3 (`VcToggleRow`, Aturan), `IconButton`, dan komponen M3 lain hilang. Tema lain tidak berubah.
### Note
- NOT VERIFIED: kompilasi/CI (API `LocalRippleConfiguration`, opt-in experimental material3 1.3.1) dan perangkat. Sisa: ikon Shizuku/Update di `NavGraph.kt`.

## [v1.0.58-batch1.0.125] - 2026-12-17
### Fixed
- `SheetPager` (kontrol halaman semua lembar) bebas ellipsis/riak/asimetri: label "Hal. n dari m" tanpa `TextOverflow.Ellipsis` dan `maxLines`; panah kiri/kanan selebar sama (64 dp); di Phosphor panah = `PhosphorButton` (tanpa riak M3, depth 3D seketika), tema lain tetap `IconButton`.
### Note
- NOT VERIFIED: kompilasi/CI dan tampilan di perangkat. Sisa sapuan: Switch M3 (`VcToggleRow`), ikon Shizuku/Update di `NavGraph.kt`.

## [v1.0.58-batch1.0.124] - 2026-12-17
### Fixed
- Lembar Dashboard (`DashboardSheet.kt`) bebas ellipsis/riak/asimetri: judul ubin Aksi Cepat dan teks tombol ubin tidak lagi dibatasi `maxLines` (tak ada teks terpotong); dua ubin Tes Baterai + Kalibrasi tetap selebar dan setinggi sama dengan tombol sejajar; tombol Phosphor tanpa riak dengan depth 3D seketika (Batch 1.0.123).
### Note
- NOT VERIFIED: kompilasi/CI dan tampilan di perangkat. Sisa sapuan: `SheetPager` di `VcSheet.kt`, Switch M3, ikon Shizuku/Update di `NavGraph.kt`.

## [v1.0.58-batch1.0.123] - 2026-12-17
### Fixed
- Lembar bawah (`VcSheet`, semua tab): buka/tutup kini FADE in/out (alpha 260/200 ms), bukan meluncur/menyusut ke bawah; scrim ikut memudar. Tarik ke bawah tetap menutup (lembar mengikuti jari lalu memudar; batal = kembali ke posisi).
- Tombol Phosphor (`PhosphorButton`, mis. Tambah/Semua di tab Aturan): depth 3D kini merespons SEKETIKA saat disentuh. Sebab: `collectIsPressedAsState` + `clickable` menunda status tekan ~100 ms di dalam pager tab, jadi ketukan cepat langsung membuka lembar tanpa kondisi tekan tergambar. Diganti pelacak sentuhan sendiri (sama seperti `PhosphorCard`) + visual tekan ditahan 90 ms setelah jari diangkat.
### Note
- NOT VERIFIED: kompilasi/CI dan tampilan di perangkat (rasa fade, tahan tekan 90 ms).

## [v1.0.58-batch1.0.122] - 2026-12-17
### Fixed
- Layar Dashboard bebas ellipsis/riak/asimetri: baris pintu lembar (`SheetEntryCard`) tanpa `TextOverflow.Ellipsis` - judul saran boleh 2 baris, keterangan diperpendek ("Ketuk untuk saran & aksi", "Tes Baterai & Kalibrasi"), tinggi baris 60 -> 84 dp dan anggaran layar (`DASH_FIXED_*`) +24 dp (cincin hero sedikit mengecil); ikon Pengaturan di header tanpa riak M3 (ditekan = lingkaran tipis seketika); "Menunggu data baterai pertama..." jadi tanpa titik-titik.
### Note
- NOT VERIFIED: kompilasi/CI dan tampilan di perangkat (ukuran cincin hero). Ikon Shizuku/Update di header (NavGraph.kt, terlindungi) dan `DashboardSheet.kt` belum disapu.

## [v1.0.58-batch1.0.121] - 2026-12-17
### Fixed
- Lembar Penguras bebas ellipsis/riak/asimetri: tombol Kembali, Force Stop, dan Pengaturan App memakai `DrainSheetButton` (Phosphor = `PhosphorButton`, depth 3D seketika tanpa riak M3; tema lain = tombol M3 seperti sebelumnya); pasangan Force Stop + Pengaturan App selebar dan setinggi sama (`IntrinsicSize.Min`), label tidak dipotong (`maxLines = 1` dihapus); baris centang Hibernate tanpa riak M3 (`indication = null`); "< Kembali" jadi "Kembali".
### Note
- NOT VERIFIED: kompilasi/CI dan tampilan di perangkat. Tab Penguras (layar + lembar) selesai disapu; sisa Dashboard, `VcSheet.kt` baris 240, Switch M3.

## [v1.0.58-batch1.0.120] - 2026-12-17
### Fixed
- Layar Penguras bebas ellipsis/riak/asimetri: tombol dialog (Aktifkan/Hentikan + Batal) dan kartu izin memakai `DrainActionButton` (Phosphor = `PhosphorButton`, depth 3D seketika tanpa riak M3; tema lain = `Button`/`TextButton` M3); tiga tombol kartu izin kini satu gaya (sebelumnya terisi + outline + teks), pasangan dialog selebar sama (min 96 dp). Baris app: nama dan keterangan boleh 2 baris tanpa elipsis, anggaran tinggi `DRAIN_ROW_DP` 70 -> 92; baris pintu lembar jadi "Daftar App & Opsi" tanpa elipsis; teks petunjuk daftar tanpa elipsis.
### Note
- NOT VERIFIED: kompilasi/CI dan tampilan di perangkat (jumlah baris app di layar turun karena baris lebih tinggi). `DrainSheet.kt` belum disapu.

## [v1.0.58-batch1.0.119] - 2026-12-17
### Fixed
- Layar Riwayat bebas ellipsis/riak/asimetri: pil `HistorySegmented` (dipakai juga lembar Riwayat/Aturan/Penguras) tanpa riak M3 (ditekan = warna bergeser seketika), semua pil satu baris sama tinggi, label tak dipotong; baris pintu lembar jadi "Kesimpulan & Simpan" / "Angka dan simpan ke berkas" tanpa `TextOverflow.Ellipsis`; "Memuat..." jadi "Memuat".
### Note
- NOT VERIFIED: kompilasi/CI dan tampilan di perangkat. Tab Riwayat (layar + lembar) selesai disapu; sisa Penguras, Dashboard.

## [v1.0.58-batch1.0.118] - 2026-12-17
### Fixed
- Lembar Riwayat bebas ellipsis/riak/asimetri: kartu "Simpan Data" memakai `HistoryActionButton` (Phosphor = `PhosphorButton`, depth 3D seketika tanpa riak M3; tema lain = `Button` M3); Bagikan/Simpan Lagi dan Coba Lagi/Tutup kini satu gaya, selebar dan setinggi sama (sebelumnya Button terisi + TextButton). Teks "Menyimpan..." jadi "Menyimpan"; statistik (Siklus charge, Catatan data) tak lagi dipotong `maxLines = 1`.
### Note
- NOT VERIFIED: kompilasi/CI dan tampilan di perangkat. `HistorySegmented` (HistoryScreen.kt) masih punya riak `selectable`.

## [v1.0.58-batch1.0.117] - 2026-12-17
### Fixed
- Tab Aturan bebas ellipsis/riak/asimetri: nama aturan dibatasi 32 huruf + judul 2 baris tanpa elipsis; ringkasan lebih ringkas ("+ charging"); tombol Kembali/Edit/Hapus/Nada dan tombol dialog (Hapus, Batal, Simpan) = `PhosphorButton` di Phosphor (tekan = depth 3D seketika, tanpa riak M3), pasangan tombol dialog selebar sama.
### Note
- NOT VERIFIED: kompilasi/CI dan tampilan di perangkat. Tab lain (Riwayat, Penguras, Dashboard) belum dilewati.

## [v1.0.58-batch1.0.116] - 2026-12-17
### Changed
- Phosphor: kartu yang bisa disentuh (pintu lembar, baris aturan/app) tanpa riak M3; ditekan = kedalaman 3D seketika (kartu masuk sejauh ekstrusi + bibir cekung + wash fosfor), pelacak sentuhan awal sendiri.
- Editor aturan: Batal/Simpan selebar sama (crt-btn di Phosphor, 3D saat ditekan) dan judul di tengah header.
### Note
- NOT VERIFIED: kompilasi/CI dan tampilan di perangkat. Sisa riak M3: tombol "Tutup/Coba lagi" HistorySheet, dialog.

## [v1.0.58-batch1.0.115] - 2026-12-17
### Fixed
- Editor aturan (lembar Aturan): judul header dipersingkat ("Tambah"/"Edit") sehingga tidak lagi elipsis; Batal/Simpan tanpa bungkus.
### Note
- NOT VERIFIED: kompilasi/CI dan tampilan di perangkat. Sisa: judul baris aturan panjang, `SheetEntryCard` Dashboard/Riwayat.

## [v1.0.58-batch1.0.114] - 2026-12-17
### Fixed
- Tab Aturan: tombol dasar tidak lagi terbungkus/terpotong ("Tambah", "Semua (n)", satu baris tanpa bungkus); ringkasan baris aturan boleh 2 baris (tidak lagi terpotong "..."), anggaran tinggi baris 64 -> 80 dp.
- Penguras: subjudul daftar dipersingkat agar muat satu baris ("Ketuk untuk aksi - bar = waktu pakai").
### Note
- NOT VERIFIED: kompilasi/CI dan tampilan di perangkat. Sisa: judul editor "Tambah Aturan" (RulesSheet), kartu `SheetEntryCard` Dashboard/Riwayat.

## [v1.0.58-batch1.0.113] - 2026-12-17
### Changed
- Penguras: baris pintu lembar tidak lagi tumpang tindih/terpotong (diukur lebih dulu, di luar daftar yang dipotong).
- Phosphor: tombol "Tambah Aturan" / "Semua Aturan" di tab Aturan memakai `PhosphorButton`.
### Note
- NOT VERIFIED: kompilasi/CI dan tampilan di perangkat.

## [v1.0.58-batch1.0.112] - 2026-12-17
### Changed
- Alarm kebal dimatikan (Doze/sleep/proses dibunuh): `AlarmPlayer` menyimpan catatan dering persisten dan melanjutkan dering yang terputus (nada loop, atau suara yang belum sempat mulai); hanya "Matikan Alarm" yang menghapusnya. Wake lock nada loop diperpanjang sampai batas resume (30 mnt).
- `AlarmCheckReceiver`: jembatan CPU 20 dtk saat fire; `AlarmGuardWorker` (WorkManager 15 mnt) sebagai lapis kedua independen yang memasang ulang setAlarmClock + mengevaluasi aturan.
- `AlarmPlayer.stop` kini `stop(context, ruleId)`.
### Note
- NOT VERIFIED: kompilasi/CI dan uji perangkat.

## [v1.0.58-batch1.0.104] - 2026-12-17
### Changed
- Refactor tanpa scroll FASE 4/4 (tab Aturan): layar tidak lagi menggulir (`LazyColumn` dan FAB dihapus). Jumlah baris aturan (1-5) + mode lega/ringkas dihitung dari tinggi tersedia (`rulesLayoutFor`); baris aturan ringkas (ikon aksi, nama, ringkasan, saklar aktif) dan bisa diketuk; kartu Preset Cepat tetap di layar; tombol dasar "Tambah Aturan" dan "Semua Aturan".
- Komponen sheet milik tab Aturan: `RulesSheet.kt` (`ModalBottomSheet`, tanpa scroll): daftar aturan berhalaman (4/halaman), rincian aturan (JIKA/MAKA/HARI, saklar, Edit, Hapus), dan editor dua panel Kondisi | Aksi yang menggantikan dialog ber-`verticalScroll` (Batal/Simpan di baris atas). Isi field, nilai bawaan, validasi, dan hasil simpan sama dengan dialog lama; tombol hari aktif 32 -> 40 dp. `RulesViewModel` tidak berubah.
### Note
- NOT VERIFIED: kompilasi, anggaran tinggi layar (konstanta perkiraan), editor + keyboard di layar pendek, tampilan lembar di 5 tema. Dikerjakan sebelum laporan CI run 101-103 ada (perintah eksplisit user). Keempat tab kini tanpa scroll.

## [v1.0.58-batch1.0.103] - 2026-12-17
### Changed
- Refactor tanpa scroll FASE 3/4 (tab Penguras): layar tidak lagi menggulir (`LazyColumn` dihapus). Jumlah baris app (1-6) + mode lega/ringkas dihitung dari tinggi tersedia (`drainLayoutFor`); baris app ringkas (avatar, nama, waktu pakai + mAh riil, bar porsi) dan bisa diketuk; kartu izin Akses Penggunaan tetap di layar.
- Komponen sheet milik tab Penguras: `DrainSheet.kt` (`ModalBottomSheet`, tanpa scroll) dibuka dari baris "Pengaturan & Daftar App" atau dari ketukan baris app. Panel Pengaturan (Auto-Hibernate Terjadwal, Tampilkan Semua App), panel Daftar App (berhalaman 4 app/halaman), dan aksi per app (centang Hibernate, Force Stop, Pengaturan App). Dialog konfirmasi dan logika data tidak berubah; Force Stop dikonfirmasi menutup lembar supaya snackbar hasil terlihat.
### Note
- NOT VERIFIED: kompilasi, anggaran tinggi layar (konstanta perkiraan), tampilan lembar di 5 tema. Dikerjakan sebelum laporan CI run 101-102 ada (perintah eksplisit user). Aturan menyusul (FASE 4/4).

## [v1.0.58-batch1.0.102] - 2026-12-17
### Changed
- Refactor tanpa scroll FASE 2/4 (tab Riwayat): layar tidak lagi menggulir. Mode lega/ringkas + tinggi grafik (64-220 dp) dihitung dari tinggi tersedia (`historyLayoutFor`); kartu ringkasan jadi cincin + kesehatan + suhu (siklus charge, jumlah catatan, rentang pindah ke sheet); kartu tren menampilkan min/rata-rata/maks hanya di layar lega.
- Komponen sheet milik tab Riwayat: `HistorySheet.kt` (`ModalBottomSheet`, tanpa scroll, dua panel: Kesimpulan | Simpan Data) dibuka dari baris "Kesimpulan & Simpan Data". Kartu kesimpulan, angka pendukung, dan ekspor CSV + Bagikan dipindah dari layar ke berkas sheet.
### Note
- NOT VERIFIED: kompilasi, anggaran tinggi layar (konstanta perkiraan), tampilan sheet di 5 tema. Dikerjakan sebelum laporan CI run 101 ada (perintah eksplisit user "Next"). Penguras/Aturan menyusul satu per giliran.

## [v1.0.58-batch1.0.101] - 2026-12-17
### Changed
- Refactor tanpa scroll FASE 1/4 (tab Dashboard): layar tidak lagi menggulir. Ukuran cincin level (88-160 dp), jarak blok, dan mode ringkas dihitung dari tinggi tersedia (`dashLayoutFor`); hero mengisi sisa tinggi; kartu Kondisi Baterai = grid 2 x 2 (Siklus Charge pindah ke sheet).
- Komponen sheet milik tab Dashboard: `DashboardSheet.kt` (`ModalBottomSheet`, tanpa scroll) dibuka dari baris "Saran & Aksi Cepat": saran kontekstual, Siklus Charge, Tes Baterai, Kalibrasi. Aksi yang pindah layar/tab menutup sheet dulu. `Advice`/`adviceFor` -> `DashboardAdvice`/`adviceFor` (internal, di berkas sheet).
### Note
- NOT VERIFIED: kompilasi, anggaran tinggi layar (konstanta perkiraan), tampilan sheet di 5 tema. Riwayat/Penguras/Aturan menyusul satu per giliran.

## [v1.0.58-batch1.0.100] - 2026-12-17
### Changed
- Tema Phosphor CRT: efek depth 3D kini terlihat di atas kanvas gelap. Dinding ekstrusi netral `PhosphorDepth.WALL_RGB` `070C0A` -> `22352D` (sebelumnya 1,02:1 dari kanvas layar `0B0F0E` = tersamarkan; kini 1,48:1 vs kanvas, 1,37:1 vs wajah panel). Rumus ekstrusi mesin bersama tidak berubah.
### Fixed
- CI run 99: `PhosphorDepthTest.berkasMurniMandiriDanBelumTersambungKeUi` (pagar usang \"belum tersambung\" diganti pagar wiring Phosphor memakai `PhosphorDepthTier`, tanpa API Klein). Tes baru: `dindingEkstrusiTerlihatDiAtasKanvasLayarDanWajahPanel`, `tinggiEkstrusiTiapJenisTerbacaDiAtasKanvasLayar`.
### Note
- NOT VERIFIED: kompilasi + tes + tampilan di perangkat. SpotBugs 1 temuan terbuka `FL_FLOATS_AS_LOOP_COUNTERS` `PhosphorWiring.kt:228` (giliran berikutnya).

## [v1.0.58-batch1.0.99] - 2026-12-17
### Changed
- Tema Phosphor CRT FASE 2/2 pada mesin depth 3D BERSAMA: panel `.crt-panel` memakai ekstrusi + bingkai bevel mesin (tier PANEL/HERO) dengan bentuk 5 titik `PhosphorPanelGeometry`; tombol `.crt-btn` memakai ekstrusi tier ACTION + keadaan tekan `ReliefPush`. Pelukis mesin milik Phosphor di `PhosphorWiring.kt`; dekorasi (grid/siku/skala/lampu/scanline/vignette) tetap lapisan terpisah di atas wajah. Wajah panel tetap `BG_SURFACE`.
### Fixed
- CI run 98: `PhosphorDepthTest.panelLimaTitikDiDalamKotakSearahJarumJamDanCerminRtl` (luas cermin bertanda negatif; asersi diperbaiki, geometri tak berubah).
### Note
- NOT VERIFIED: kompilasi + tampilan di perangkat. Navbar belum memakai mesin (kandidat berikutnya).

## [v1.0.58-batch1.0.98] - 2026-12-17
### Changed
- Tema Phosphor CRT dipasang ulang ke mesin depth 3D BERSAMA, FASE 1/2 (belum tersambung ke UI): `PhosphorDepth.kt` baru = adaptor Phosphor yang memakai tipe `ReliefEngine.kt` langsung (`PhosphorDepth.ACCENT`/`FOUNDATION` tangga netral rona fosfor langkah >= 4 poin, `PhosphorDepthTier` PANEL/HERO/NAV/ACTION -> `ReliefTier`, `recess()`, `PhosphorPanelGeometry` panel 5 titik); tanpa ornamen/motif bawaan. `PhosphorDepthTest` baru (16 tes, termasuk pagar sumber).
### Fixed
- KOREKSI Batch 1.0.97 (teguran user: mesin depth 3D agnostik/bersama, bukan milik keluarga Klein): `PhosphorRelief`/keluarga relief Phosphor, `ReliefSilhouette.TERMINAL_SNIP`, `ReliefMotif.NONE` dibatalkan; `ReliefThemes.kt`/`KleinTheme.kt`/`KleinRelief.kt`/`ReliefThemesTest.kt` kembali identik dengan Batch 1.0.94.
### Note
- Fase 2/2 (wiring) menunggu CI hijau. NOT VERIFIED: kompilasi + tes baru di CI.

## [v1.0.58-batch1.0.97] - 2026-12-17
### Changed
- Tema Phosphor CRT dipasang ulang ke mesin depth 3D, FASE 1/2 (belum tersambung ke UI): `PhosphorRelief.kt` baru = keluarga relief Phosphor murni (tangga luminansi rona fosfor langkah >= 4 poin, aksen hijau fosfor, TANPA ornamen dan TANPA motif bawaan, siluet baru `TERMINAL_SNIP`, tata letak latar sendiri); bukan anggota `ReliefFamilies.ALL`. Kontrak mesin: `ReliefSilhouette.TERMINAL_SNIP` (satu potongan 45 derajat kiri-atas, 5 titik) + `ReliefMotif.NONE` (geometri kosong). Tes: `PhosphorReliefTest` baru (19), `ReliefThemesTest` 1 baris.
### Note
- Permintaan user: mesin depth 3D untuk Phosphor, dekorasi panduan tetap lapisan terpisah (tanpa ornamen/motif keluarga relief). Fase 2/2 (wiring) menunggu CI hijau. NOT VERIFIED: kompilasi + tes baru di CI.

## [v1.0.58-batch1.0.96] - 2026-12-17
### Changed
- Tema Phosphor CRT: tombol aksi `VcInsightCard` (Dashboard/Riwayat/Aturan/Penguras) memakai `PhosphorButton` (`.crt-btn`: bevel timbul, ditekan = wash fosfor + lampu menyala); tema lain tidak berubah. `PhosphorCrtTest`: +1 asersi pagar sumber.
### Note
- CI run 95 (VERIFIED): hijau penuh, SpotBugs 0, lint 10 -> 9 (UseKtx beres). NOT VERIFIED: kompilasi + tampilan Batch 1.0.96.

## [v1.0.58-batch1.0.95] - 2026-12-17
### Fixed
- Lint `UseKtx` di `GlassOrnaments.kt:520` (`paintShaft`): pola `canvas.save()/translate()/rotate()/drawRect()/restore()` diganti `canvas.withTranslation(cx, cy) { rotate(...); drawRect(...) }` (`androidx.core.graphics`). Perilaku gambar identik; dilukis sekali saat bake latar.
### Note
- CI run 94 (VERIFIED): build + release hijau, SpotBugs 0 (filter Batch 1.0.94 efektif), detekt 0, ArchUnit 10/0, 253 tes lulus. NOT VERIFIED: lint 10 -> 9.

## [v1.0.58-batch1.0.94] - 2026-12-17
### Fixed
- SpotBugs run 93 (4 temuan `NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` di `KleinPushButton` dan `PhosphorButton`, baris `remember`/`collectIsPressedAsState` buatan Compose compiler): satu blok filter sempit di `config/spotbugs/exclude.xml` (dua fasad + dua metode). 0 kode app.
### Note
- CI run 93 (VERIFIED): build + release hijau, detekt 0, ArchUnit 10/0, 253 tes lulus. NOT VERIFIED: efek filter (target SpotBugs 0).

## [v1.0.58-batch1.0.93] - 2026-12-17
### Fixed
- Tema Phosphor CRT, perbaikan ke-2 (keluhan: dekorasi hampa, jangan disamakan dengan Klein, pakai panduan betul-betul): Phosphor tidak lagi memakai mesin relief/ekstrusi Klein. Setiap primitif panduan digambar sendiri dan datar: panel (tabung cekung, grid titik graticule, siku sudut terminal, deret skala, 3 lampu indikator, scanline, vignette, bibir cekung), navbar (garis pembatas terminal putus-putus, siku, tab aktif wash fosfor + garis berpendar), lencana `[ BAIK ]` + lampu, layar cekung berisi graticule di belakang cincin level Dashboard, tombol mekanis `PhosphorButton` (ditekan = `.is-active` + lampu menyala), pembatas putus-putus, label kelompok `> LABEL`, kanvas grid graticule + penggaris tepi.
### Changed
- `PhosphorCrt.kt`: `PhosphorRelief`/`PhosphorOutline` dihapus; ditambah `PhosphorFrame`, `PhosphorRule`, `PhosphorBadgeSpec`, `PhosphorButtonSpec`, `PhosphorScreenSpec`, `PhosphorBackdropSpec`. `Theme.kt`: Phosphor tak lagi menyediakan keluarga relief. Tema lain tidak berubah.
- Tes: `PhosphorCrtTest` 30 (pagar: tanpa API Klein di Phosphor, urutan gambar panel).
### Note
- VERIFIED di sesi: 30 tes JVM lulus (kotlinc 2.0.21). NOT VERIFIED: kompilasi `PhosphorWiring.kt`/komponen terhadap Compose asli, CI run 93, tampilan di perangkat.

## [v1.0.58-batch1.0.92] - 2026-12-17
### Fixed
- Perbaikan tema Phosphor CRT (keluhan: dekorasi hampa, belum memakai efek kedalaman 3D bersama): Phosphor kini memakai mesin kedalaman bersama lewat keluarga `PhosphorRelief.FAMILY` — lempeng timbul berekstrusi + bevel + garis kunci berbentuk bezel, ornamen cekung bervariasi (ventilasi, angka tujuh-segmen, kisi speaker, tabung, alur, balok), lubang bekisting, latar sumur titik-lenyap dengan tanda registrasi kalibrasi + blok bezel, sumur aktif navbar, dan tombol dorong taktil; ditambah hiasan khas (deret skala + tiga lampu indikator) dan kaca CRT (scanline + vignette) di lempeng dan latar layar.
- Skema warna Phosphor: `background` transparan (kanvas digambar latar). `PhosphorButton` lama dihapus (Aksi Cepat memakai tombol dorong bersama).
- Perbaikan CI run 91: asersi `CosmicThemeTest` (ikon bar memuat `!phosphor`), peringatan lint UseKtx `PhosphorWiring.kt`.
- Tes: `PhosphorCrtTest` 29. NOT VERIFIED di CI dan perangkat.

## [v1.0.58-batch1.0.91] - 2026-12-16
### Added
- Tema Phosphor CRT FASE 2/2 (wiring): pilihan "Phosphor CRT" muncul di Pengaturan > Tampilan. Panel/kartu bercekung dengan scanline halus (satu tile berulang) + vignette hitam di tepi + bevel cekung; navbar persegi dengan sumur tab cekung; lencana status kotak cekung; tombol mekanis bersudut 2 dp (ditekan = wash fosfor); angka besar Dashboard berpendar fosfor; tipografi mono tebal untuk angka/label.
- `PhosphorWiring.kt` (pelukis), `vcIsPhosphor()`, `vcButtonShape()`; skema/tipografi/bentuk M3 Phosphor dipilih di `VoltCareTheme`.
### Changed
- `VcCard`, `VcStatusChip`, `DepthNavBar`, tombol Aksi Cepat Dashboard, chip/tombol Riwayat bercabang ke Phosphor; tema lain TIDAK berubah.
- Tes: `PhosphorCrtTest` 21 (pagar wiring menggantikan pagar fase 1), `KleinThemeTest` jumlah tema 7 -> 8.
### Note
- VERIFIED di sesi: `PhosphorWiring.kt` terkompilasi terhadap stub Compose minimal (kotlinc 2.2.21, 0 error); 21 tes Phosphor JVM lulus. NOT VERIFIED: kompilasi terhadap Compose/M3 asli, CI run 91, tampilan di perangkat. `release.yml`, versionName (1.0.58), `PhosphorCrt.kt`, `PhosphorTheme.kt` tidak diubah.

## [v1.0.58-batch1.0.90] - 2026-12-16
### Added
- Tema Phosphor CRT FASE 1/2 (instrumentasi, belum tersambung ke UI): token panduan `phosphor-crt-agnostic-system.txt` (permukaan, tinta fosfor, aksen amber, garis, radius 2/4 dp), skema warna M3 gelap + palet Compose, katalog 8 komponen (panel, bar, badge, display, tombol, LED, fader, daftar), status GOOD/WARN/CRITICAL, geometri scanline (satu tile mungil berulang) dan vignette tepi kaca, bevel cekung, serta anggaran keterbacaan (teks >= 4,5:1, ikon/garis aktif >= 3:1, glow hanya di permukaan gelap).
- Tes: `PhosphorCrtTest` 19 (token persis panduan, kontras, skema M3, scanline/vignette, katalog, pagar sumber).
### Note
- Tampilan app TIDAK berubah (tema belum muncul di pemilih tema; wiring = FASE 2/2). `Theme.kt`, `VcThemeId`, `release.yml`, versionName (1.0.58) tidak diubah. VERIFIED di sesi: kotlinc 2.2.21 dengan stub Compose/JUnit (0 error, 0 peringatan di berkas Phosphor) + 19 tes JVM lulus. NOT VERIFIED: kompilasi terhadap Compose/M3 asli, CI run 88-90.

## [v1.0.58-batch1.0.89] - 2026-12-16
### Changed
- Tab Riwayat dirombak agar padat dan bisa ditindaklanjuti: pilihan periode 24 Jam / 7 Hari / 30 Hari di atas; satu kartu ringkasan (cincin kesehatan, suhu, siklus charge, jumlah catatan), satu kartu kesimpulan, satu kartu tren dengan sakelar Kesehatan/Suhu + arah tren + terendah/rata-rata/tertinggi (sebelumnya 7 kartu bertumpuk).
- Tombol "Export CSV (4083 baris)" diganti kartu "Simpan Data ke Berkas" berbahasa awam (berkas tabel yang bisa dibuka di Excel atau Google Sheets), dengan status Menyimpan/Berhasil/Gagal, lokasi folder Dokumen > VoltCare > exports, dan tombol Bagikan setelah tersimpan.
- Angka tab Riwayat berformat Indonesia (4.083, 33,3).
### Fixed
- Penyimpanan CSV tidak lagi berjalan di thread utama dan tidak merakit seluruh isi berkas di memori (ditulis bertahap, isi CSV sama); agregasi data Riwayat dipindah ke `Dispatchers.Default`.
### Added
- Tes: `HistoryPresentationTest` 9 (periode, format angka, rentang sumbu, tren, teks awam, pagar sumber).
### Note
- Dekorasi Glass/Cosmic (Batch 1.0.88), tema relief, `release.yml`, versionName (1.0.58) TIDAK berubah. VERIFIED di sesi: kotlinc 2.2.21 berkas murni (0 error, 0 peringatan) + 9 tes JVM lulus. NOT VERIFIED: kompilasi `HistoryScreen.kt`/`HistoryViewModel.kt`/`CsvExporter.kt`, CI run 88 dan 89, tampilan dan tombol Bagikan di perangkat.

## [v1.0.58-batch1.0.88] - 2026-12-16
### Added
- Dekorasi mandiri FASE 2/2, Glass Burgundy: latar +2 sinar kaca miring dan 5 manik kaca (di-bake sekali bersama latar, menghindari kotak relief); kartu +serat diagonal tipis, bevel neumorfik tepi dalam, kilau sudut, dan (peluang 0,60, kartu >= 200x64 dp) satu manik kaca per kartu.
- Dekorasi mandiri FASE 2/2, Cosmic Orange: latar +4 meteor tipis dan 3 satelit di cincin orbit planet; kartu +kilau bintang empat lengan (peluang 0,70, kartu >= 160x48 dp).
- Tes: `GlassThemeTest` +10 (dekor di dalam kanvas, tak menyentuh relief, profil alpha, kontras di tiap titik dekor, anggaran garis tipis/kartu, benih deterministik, sebaran, pagar sumber), `CosmicThemeTest` +6 (meteor, satelit tepat di orbit, kilau kartu, pagar rantai modifier).
- `GlassReadability.surfaceAt(x, y, w, h)`: permukaan latar Glass per posisi (cermin renderer) untuk verifikasi kontras dekor.
### Note
- Klasik (polos), Klein dan tema relief, `release.yml`, versionName (1.0.58) TIDAK berubah. CI run 87 (Batch 1.0.87) hijau: 199 tes, detekt 0, ArchUnit 10/0, lint 0 error, rilis sukses, waktu kompilasi rilis masuk laporan.
- VERIFIED di sesi: kompilasi kotlinc 2.2.21 berkas murni (0 error, 0 peringatan) + 57 tes JVM lulus + uji mutasi menangkap parameter dekor rusak. NOT VERIFIED: kompilasi `GlassTheme.kt`/`CosmicTheme.kt` (Compose), CI Batch 1.0.88, tampilan di perangkat. FASE 3 (bentuk M3 dialog/menu, lantai sumur, tipografi per tema) menunggu instruksi.

## [v1.0.58-batch1.0.87] - 2026-12-15
### Added
- Dekorasi mandiri tema relief FASE 1/2: motif latar khas per tema (`ReliefMotif`: Klein tanda registrasi cincin+bidik, Burgundy zig-zag chevron + belah ketupat, Emerald rangka segitiga + segi enam, Monokrom penggaris + deretan paku) berwarna bayangan pahat gelap yang hanya menggelapkan latar (kontras teks tak turun).
- Ornamen kartu khas: kipas art-deco (Burgundy), permata bersisi (Emerald), pelat paku keling (Monokrom); Klein tetap tujuh jenis bersama dan pemilih lamanya tak berubah.
- Laporan CI `laporan-untuk-claude.txt` kini memuat waktu kompilasi rilis APK (bagian `WAKTU KOMPILASI RELEASE APK` + baris ringkasan): satu berkas untuk diunggah, tak perlu lagi `VLT_waktu-build_run*` terpisah.
- Tes: `ReliefThemesTest` +6 (jenis khas satu tema, pemilih bawaan tanpa jenis khas, motif unik dan di dalam layar, motif talang di luar teks, degenerat, kontras tak turun).
### Note
- `release.yml` tidak diubah. Klein (kartu/latar lama), Klasik, Glass Burgundy, Cosmic Orange TIDAK berubah. NOT VERIFIED: kompilasi/tes Batch 1.0.87, unduhan artifact via API di CI, tampilan di perangkat. FASE 2/2 (Glass Burgundy + Cosmic Orange) menunggu instruksi.

## [v1.0.58-batch1.0.86] - 2026-12-15
### Added
- Identitas tema relief FASE 2/2: tata letak latar sendiri per tema (`ReliefBackdropLayout`: tinggi dan titik lenyap sumur, jarak silang, pecahan di talang tepi) dan himpunan ornamen kartu sendiri (`ReliefFamily.ornaments`: Burgundy formal tanpa sumur/percikan, Emerald kristalin tanpa kaset/ukiran, Monokrom industrial hanya kaset/ukiran/monolit/alur); Klein tetap persis.
- Lencana status dan tombol aksi memakai siluet keluarga tema relief aktif (`KleinShapes.of(PLATE, silhouette)`).
- Tes: `ReliefThemesTest` +3, `KleinThemeTest` +2 (tata letak latar per keluarga, pemilih ornamen menghormati himpunan tema).
### Fixed
- CI run 85: tes `KleinThemeTest.skemaWarnaTiapTemaRelief...` masih mengunci permukaan bersama (kini fondasi keluarga); SpotBugs `SING_SINGLETON_HAS_NONPRIVATE_CONSTRUCTOR` pada `ReliefFoundation` (instance Klein dipindah ke `ReliefFoundations.KLEIN`).
### Note
- Klein, Klasik, Glass Burgundy, Cosmic Orange TIDAK berubah. VERIFIED di sesi: 46 tes JVM murni lulus (kotlinc 2.2.21). CI run 85: build/detekt/lint hijau, 188 tes (1 gagal, diperbaiki), SpotBugs 3 (1 diperbaiki). NOT VERIFIED: kompilasi berkas Compose dan tampilan di perangkat. Belum disentuh: bentuk M3 dialog/menu (`Theme.kt`), lantai sumur, tipografi per tema.

## [v1.0.58-batch1.0.85] - 2026-12-15
### Added
- Identitas tema relief FASE 1/2: tiap tema relief punya FONDASI netral sendiri (`ReliefFoundation`: tangga luminansi + dialog/bibir/garis kunci/dinding berona tema) dan SILUET sendiri (`ReliefSilhouette`): Klein = gigitan kiri-atas + potong 45 derajat (tetap), Relief Burgundy = sudut berundak art-deco, Relief Emerald = potongan permata 8 sisi, Relief Monokrom = tab map (plat kecil: satu potongan kanan-atas).
- `ReliefTier.bands/frame(accent, foundation)`, `KleinOutlineGeometry.polygon(..., silhouette)`, `KleinShapes.of(kind, silhouette)`, `reliefNavColors` (navbar per keluarga).
- Tes: `ReliefThemesTest` (+7: fondasi Klein = konstanta mesin, tangga valid, fondasi dan siluet unik, kontras teks di semua permukaan, garis pemisah, lapis netral per fondasi, kelebihan beban lama), `KleinThemeTest` (+4: siluet di kotak/searah jarum jam/RTL/unik, jumlah titik, lubang bekisting di dalam wajah, skema warna dari fondasi).
### Changed
- Kartu, badan navbar, tombol dorong, pecahan latar, kaset/monolit/percikan/alur/lubang bekisting, kanvas latar, bibir jendela sumur, dan skema warna M3 (`surface*`, `outlineVariant`, `onPrimary`) memakai fondasi keluarga aktif; klip kartu memakai siluet keluarga. Pagar teks `KleinThemeTest` diperbarui (`kleinNavBody(`, `KleinShapes.of(`).
- Aksen sekunder Relief Emerald `#6CD3AA` -> `#66CBA3` (wash 14% di atas lempeng fondasi harus memuat teks sekunder >= 4,5:1).
### Note
- Klein, Klasik, Glass Burgundy, Cosmic Orange TIDAK berubah. VERIFIED di sesi: 41 tes JVM murni lulus (kotlinc 2.2.21; fondasi + mesin + geometri siluet). NOT VERIFIED: kompilasi berkas Compose dan tampilan di perangkat. Belum disentuh (FASE 2): ornamen/latar/tipografi per tema, lencana/tombol M3 (`VcComponents`), bentuk M3 dialog/menu (`Theme.kt`), lantai sumur. CI run 84: build hijau, 177 tes, SpotBugs 2 (`KleinPushButton`, sama).

## [v1.0.58-batch1.0.84] - 2026-12-15
### Added
- Tiga tema relief baru tersambung ke app (FASE 2/2): Relief Burgundy, Relief Emerald, Relief Monokrom muncul di pemilih tema Pengaturan (`VcThemeId.RELIEF_BURGUNDY/RELIEF_EMERALD/RELIEF_MONO`, kunci `relief_burgundy/relief_emerald/relief_mono`, tersimpan di `voltcare_prefs`). Struktur sama dengan Klein (lempeng timbul, ornamen cekung, navbar bersudut potong, tombol dorong taktil), hanya keluarga warna aksen yang berbeda.
- `LocalReliefFamily` (diisi `VoltCareTheme`), `VcThemeId.reliefFamily`, `reliefColorScheme`/`reliefColorSchemeFor` (skema warna M3 per keluarga).
- `KleinThemeTest` +6 tes: skema Klein tak berubah, skema per keluarga, registrasi `VcThemeId`, rampa/kontras sumur per keluarga, tingkat lempeng per keluarga, wiring (tanpa warna aksen Klein statis di pelukis).
### Changed
- Pelukis relief (`KleinRelief.kt`, `KleinWell.kt`, `KleinWiring.kt`) menerima `ReliefFamily` (bawaan Klein): lempeng aksen, pecahan latar, sumur latar, ornamen (monolit/sumur/halftone/ukiran), sumur navbar, tombol dorong. `vcIsKlein()` kini true untuk tema relief mana pun. `KleinColorScheme` dibangun dari `reliefColorScheme(ReliefFamilies.KLEIN)` (nilai sama).
### Note
- Klasik, Glass Burgundy, Cosmic Orange TIDAK berubah. NOT VERIFIED: kompilasi/tes Batch ini di CI run 84 dan tampilan tiga tema baru di perangkat. CI run 83: build hijau, 171 tes lulus; SpotBugs 2 temuan `NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` di `KleinPushButton` (belum terbukti noise, tidak difilter).

## [v1.0.58-batch1.0.83] - 2026-12-14
### Added
- Fondasi tiga tema relief baru memakai mesin kedalaman bersama (FASE 1/2, belum tampil di app): `ReliefThemes.kt` murni dengan keluarga warna `ReliefFamilies.BURGUNDY` (burgundy anggur + mawar), `EMERALD` (zamrud hutan + mint), `MONOCHROME` (baja abu-abu tanpa rona) dan `KLEIN` (cermin nilai Klein lama); tiap keluarga = slot aksen mesin + hover/inset/border/ukiran, aksen sekunder berkontras teks, rampa sumur 7 nada, kotak pratinjau, kunci unik `relief_burgundy`/`relief_emerald`/`relief_mono`.
- `ReliefThemesTest` (14 tes): anggaran kontras per tema (teks utama di blok aksen >= 4,5:1; teks sekunder di blok >= 3:1 dan di dinding/rampa sumur >= 4,5:1; aksen sekunder >= 4,5:1 di lempeng/dialog/rim/kanvas; wash 14% >= 4,5:1), urutan luminansi turunan aksen, rampa sumur menurun, metadata unik, rumus netral mesin identik antar tema, berkas murni.
- `KleinThemeTest`: kunci kesamaan `ReliefFamilies.KLEIN` dengan `KleinTone`.
### Note
- Tema lama (Klasik, Glass Burgundy, Cosmic Orange) dan tampilan Klein TIDAK berubah. VERIFIED di sesi: mesin + 31 tes lulus di JVM (kotlinc 2.2.21). NOT VERIFIED: tes Klein di CI run 83 dan seluruh tampilan (wiring = FASE 2/2).

## [v1.0.58-batch1.0.82] - 2026-12-14
### Added
- Tombol dorong taktil tema Klein (spesifikasi relief primitif [4]): `KleinPushButton` + `Modifier.kleinPushBody`. Diam = timbul plat Klein dengan ekstrusi 3 dp; ditekan = bergeser 3 dp ke kanan-bawah (rata permukaan) dan berubah cekung (sisi atas-kiri gelap 5 dp, bibir terang bawah-kanan); isi ikut bergeser, tata letak tidak melompat. Nonaktif = separuh transparan tanpa respons tekan.
- `ReliefTier.ACCENT_PUSH`, `ReliefPushState.darkEdgeDp`, `KleinSlabTier.BUTTON`, `drawKleinPressedFace`; tes `ReliefEngineTest` (+2) dan `KleinThemeTest` (+2: tingkat tombol, wiring Dashboard).
### Changed
- Ubin Aksi Cepat Dashboard ("Buka"/"Mulai") memakai tombol dorong Klein saat tema Klein aktif; tema lain tetap `Button` M3.
### Note
- VERIFIED di sesi: engine + 17 tes lulus di JVM. NOT VERIFIED: kompilasi Klein/Dashboard + tes Klein di CI run 82 dan rasa tekan di perangkat. Dikerjakan atas "Next" user tanpa laporan CI run 81/80.

## [v1.0.58-batch1.0.81] - 2026-12-14
### Changed
- Mesin kedalaman (relief 3D) dirombak menjadi mesin BERSAMA agnostik tema sesuai `Modular_3D_Relief_Engine_Spec`: tangga luminansi baru (rongga `#050608`, dasar cekung `#0C0E12`, kanvas `#14171F`, lempeng timbul `#1D222D`; selisih antaranak tangga >= 4% lightness), bevel `#3C4454`, garis kunci tepi `#2C3340`, dinding ekstrusi `#080A0E`. Klein kini hanya memasok slot aksen (Klein / Klein-wall / Klein-rim).
- Lempeng timbul: 4 dp dinding netral + 1 dp garis kunci (5 dp); kartu sorotan = lempeng aksen 3 dp dinding Klein + 1 kunci (4 dp) dengan bingkai berarah (bibir Klein-rim kiri-atas, Klein-wall kanan-bawah); badan navbar = tombol taktil 3 dp; sumur navbar = cekungan aksen (border 2,5 + inset 5 dp, bibir 1,5 dp). Pecahan ultramarine memakai bingkai aksen yang sama.
### Added
- `ReliefEngine.kt` (murni, tanpa Compose): `ReliefTone`, `ReliefAccent`, `ReliefSpec`, `ReliefTier` (lempeng/lempeng aksen/tombol), `ReliefRecessSpec`, `ReliefPush`, `ReliefTypography`, `ReliefLadder` + `ReliefEngineTest` (15 tes JVM).
### Note
- VERIFIED di sesi: engine + 15 tes lulus (kotlinc 2.2.21, JVM); kontras palet baru dihitung. NOT VERIFIED: kompilasi/tes Klein di CI run 81 dan tampilan di perangkat (sesi tanpa jar Compose). Batch 1.0.80 juga belum diverifikasi CI.

## [v1.0.58-batch1.0.80] - 2026-12-14
### Changed
- Dashboard didesain ulang agar tenang dan terbaca sekali pandang: hero = satu kartu dengan cincin level besar bertik (bezel 50 tik) + ringkasan Status | estimasi; Kondisi Baterai = satu kartu grid 2x2 + baris Siklus Charge (sebelumnya 5 kartu terpisah); Aksi Cepat = dua ubin berdampingan (Tes Baterai, Kalibrasi). Label bagian dihapus, jarak antar-blok lebih lega, kartu saran tetap muncul hanya bila perlu. Wash hero kini translusen juga di tema Klein.
- Pemilih tema, saklar "Sembunyikan dari Recent Apps", dan kartu Laporan Debug pindah dari bawah Dashboard ke layar **Pengaturan** (ikon gerigi di header Dashboard). Perilaku, getar, dan penyimpanan tidak berubah.
### Added
- `SettingsScreen.kt` (rute non-tab `settings`, bagian Tampilan / Privasi / Diagnostik, tombol panah kembali, komposisi bertahap) dan `onOpenSettings` pada `DashboardScreen`/`TabPager`.
### Note
- NOT VERIFIED sampai CI run 80 (sesi tanpa kompiler/SDK); tampilan 5 tema belum dilihat di perangkat. Logika saran/estimasi/kalibrasi dan `DashboardViewModel` tidak diubah.

## [v1.0.58-batch1.0.79] - 2026-12-13
### Changed
- Tema Neo-Brutalist Klein disetel ulang ke panduan v5 (Calm Dark): kanvas basalt `#12161F`, lempeng grafit, Klein kalem `#1B3B96`, teks Alabaster/Muted (tanpa putih menyilaukan), aksen Frost. Relief anti-kamufase: ekstrusi bertingkat dengan garis pemisah luar, bevel atas-kiri, kaset cekung lebih gelap dari kanvas + rim light. Sumur latar kini hanya di zona atas sehingga kanvas tampak.
### Fixed
- `CosmicThemeTest.wiringCosmicTersambungDiSemuaTitik` (teks pemilihan ikon bar di Theme.kt kembali memuat `!glass && !cosmic && !darkTheme`).
- SpotBugs `NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` di `KleinBackdrop` (`drawWithCache` dipindah ke `Modifier.kleinBackdropLayer()`).
### Note
- NOT VERIFIED sampai CI run 79 (sesi tanpa kompiler/SDK). Tombol M3 di layar masih berbentuk pil. Tema lain tidak berubah.

## [v1.0.58-batch1.0.78] - 2026-12-13
### Added
- Tema **Neo-Brutalist Klein** (Dark Mode v4) kini tersambung ke UI dan muncul di pemilih tema: latar Abyssal + sumur kawat titik-lenyap asimetris + pecahan ultramarine + tanda silang grid + butiran matte; kartu = lempeng beton timbul (ekstrusi padat bertingkat Klein/es, bevel kiri-atas, lubang bekisting, 0-2 ornamen cekung bervariasi per kartu); navbar bersudut potong dengan sumur Klein aktif; lencana/chip/tombol aksi kartu bersudut potong.
- `KleinRelief.kt` (geometri murni + pelukis vektor datar) dan `KleinWiring.kt` (latar, kartu, badan navbar). Tanpa blur/shader/bitmap; semua Path dibangun sekali per ukuran.
### Changed
- Palet Klein diselaraskan ke panduan v4 (Fase 1 memakai Klein sebagai medan latar). `primary` = Azure agar teks tombol dialog terbaca; Klein elektrik untuk wadah/FAB/blok.
### Note
- `KleinThemeTest.kt` +17 tes. Kompilasi + tes + SpotBugs NOT VERIFIED sampai CI run 78 (sesi tanpa kompiler/SDK). Tombol M3 di layar masih berbentuk pil. Tema lain tidak berubah.

## [v1.0.58-batch1.0.77] - 2026-12-13
### Fixed
- Tema Klein (fase 1/2, belum tersambung ke UI): siklus inisialisasi statis `KleinThemeKt` <-> `KleinPalette` (SpotBugs `IC_INIT_CIRCULARITY`, `KleinTheme.kt:78`, CI run 76). Fungsi tingkat-atas `kleinColor` dihapus; pembangun warna kini `KleinTone.color(rgb)` di objek `const` murni, sehingga urutan `KleinThemeKt` -> `KleinPalette` -> `KleinTone` tak lagi berputar. Sebelumnya, bila `KleinPalette` tersentuh lebih dulu, `KleinColorScheme` bisa terisi nol (transparan) tanpa galat.
### Added
- `KleinThemeTest.kt`: +2 tes (palet 14 warna terisi penuh/opak sama dengan nada; pagar sumber: `KleinPalette` tanpa fungsi tingkat-atas `KleinThemeKt`) = 31 tes.
### Note
- CI run 76 (commit c2f1633, Batch 1.0.76): AAR LULUS, detekt 0, detektDebug 0, ArchUnit 10/0, 117 tes hijau, peringatan kompilator 0, lint 9 (0 error); SpotBugs 1 temuan (diperbaiki di sini); `release.yml` belum selesai saat laporan dirakit (NOT VERIFIED).
- Kompilasi + 31 tes + SpotBugs 0 NOT VERIFIED sampai CI run 77 (sesi tanpa kompiler/SDK). Fase 2/2 (wiring) menunggu CI hijau + instruksi user. Perilaku app tidak berubah.

## [v1.0.58-batch1.0.76] - 2026-12-13
### Added
- Tema Neo-Brutalist Klein FASE 1/2 (instrumentasi, BELUM tersambung ke UI; perilaku app tidak berubah): `ui/theme/KleinTheme.kt` (palet ultramarine Klein + spektrum senada, skema warna M3 gelap, tipografi brutalis, spesifikasi ukuran, anggaran keterbacaan kasus terburuk, bentuk anti-mainstream `KleinShape` + `KleinM3Shapes`, metadata untuk `VcThemeId` fase 2) dan `ui/theme/KleinWell.kt` (geometri relief sumur 3D perspektif satu titik lenyap, rampa nada dinding berpencahayaan kiri-atas, percikan empat-sudut, sinar matahari, pelukis vektor `DrawScope` tanpa blur/shader/bitmap).
- `KleinThemeTest.kt`: 29 tes JVM murni (spektrum satu keluarga biru, kontras kasus terburuk, rampa nada + pencahayaan, sumur bersarang/menubin/sinar menuju titik lenyap, bentuk + RTL, ornamen, aturan penempatan, metadata, pagar sumber tanpa efek berat).
### Note
- CI run 75 (commit 6812849, Batch 1.0.75) VERIFIED hijau: AAR LULUS, detekt 0, detektDebug 0, ArchUnit 10/0, SpotBugs 0, 88 tes, peringatan kompilator 0, lint 9 (0 error), `release.yml` SUKSES = FASE 9 + FASE 10 VERIFIED. Lint tahap 13 dikesampingkan atas permintaan user.
- Kompilasi + tes baru NOT VERIFIED sampai CI run 76 (sesi tanpa kompiler/SDK). Fase 2/2 (wiring ke `Theme.kt`/`VcThemeId`/`VcCard`/navbar) menunggu instruksi user setelah CI hijau.

## [v1.0.58-batch1.0.75] - 2026-12-13
### Fixed
- `.github/workflows/android-artifact.yml` (workflow laporan): anggaran coba-ulang pra-resolusi `:app:kspDebugKotlin` untuk HTTP 429 dinaikkan 3 -> 5 percobaan (jeda 60/120/180/240 dtk tanpa `--refresh-dependencies`, tambahan <= 7 menit hanya saat 429 menetap); galat resolusi non-429 tetap maks 3 percobaan (jeda 20/40 dtk + `--refresh-dependencies`). Teks baris laporan pra-resolusi disesuaikan.
### Note
- CI run 74 (commit 72880d9, Batch 1.0.74) merah SELURUHNYA karena Maven Central membalas HTTP 429 untuk `symbol-processing-aa-embeddable:2.2.21-2.0.5` di ketiga percobaan (~3,5 menit); itu bukan galat kode/work 2.12.0. Bukti parsial: `checkReleaseAarMetadata` LULUS dan release.yml SUKSES (APK 130 dtk, kompilasi release/R8). ArchUnit, SpotBugs, detektDebug, lintDebug, tes unit, peringatan kompilator = NOT VERIFIED. Cache tak disimpan (pra-resolusi gagal menetap).
- Kode app, berkas build, dan versi dependensi tak berubah (versionName tetap 1.0.58). Validasi lokal: YAML valid, `bash -n` lulus, uji gradle tiruan untuk 3 skenario. NOT VERIFIED di CI sampai run 75.

## [v1.0.58-batch1.0.74] - 2026-12-13
### Changed
- `app/build.gradle.kts`: `androidx.work:work-runtime-ktx` 2.10.5 -> 2.12.0 (lint tahap 13 FASE 9). Catatan rilis: minSdk 24 (proyek 29), perbaikan kendala jaringan Android 15+. Satu-satunya pemakai: `HibernateWorker`; kode app tak berubah.
### Note
- CI run 73 (Batch 1.0.73) VERIFIED hijau: KSP2 + Room 2.8.5, SpotBugs 0, 88 tes, lint 10 (0 error), peringatan kompilator 0, rilis sukses (APK 129 dtk). Syarat compileSdk work 2.12.0 tidak tercatat di catatan rilis; gerbang `checkReleaseAarMetadata` di CI memutuskan (menolak -> kembalikan 2.10.5). versionName tetap 1.0.58. NOT VERIFIED di CI.

## [v1.0.58-batch1.0.73] - 2026-12-13
### Fixed
- `android-artifact.yml` (workflow laporan): CI run 72 (Batch 1.0.72, KSP2) merah di `:app:kspDebugKotlin` karena Maven Central membalas HTTP 429 saat mengunduh `symbol-processing-aa-embeddable:2.2.21-2.0.5`; pra-resolusi `gradle help` tak mencakup unduhan itu (terjadi saat eksekusi task). Pra-resolusi kini menjalankan `:app:kspDebugKotlin`; log 429 -> jeda 60/120 dtk tanpa `--refresh-dependencies` (selaras `release.yml`), galat resolusi lain -> jeda 20/40 dtk + `--refresh-dependencies`; maks 3 percobaan. Cache tak disimpan hanya bila kegagalan menetap bercocok pola resolusi.
### Note
- Itu bukan galat KSP2/Room; `ksp.useKSP2=true` tetap NOT VERIFIED sampai CI run 73. Berkas: `.github/workflows/android-artifact.yml` (Protected, edit parsial). Kode app dan config build tak berubah. versionName tetap 1.0.58. NOT VERIFIED di CI.

## [v1.0.58-batch1.0.72] - 2026-12-13
### Changed
- `gradle.properties`: `ksp.useKSP2=false` -> `ksp.useKSP2=true` (KSP2; syarat Room 2.8.5 sejak Batch 1.0.69). KSP1 tidak kompatibel dengan Kotlin 2.3+/AGP 9+. Kode app dan versi dependensi tak berubah; komentar Room di `app/build.gradle.kts` diperbarui.
### Note
- CI run 71 (commit c3b6516, Batch 1.0.71) VERIFIED: SpotBugs 0 (filter terbukti), AAR gate lulus, 88 tes lulus, detekt 0, detektDebug 0, ArchUnit 10/0, peringatan kompilator 0, lint 10 isu (0 error), release.yml sukses (APK 112 dtk). KSP2 NOT VERIFIED sampai CI run 72. Koreksi antrean: okhttp 5.5.x TETAP ditolak (minCompileSdk 37, Batch 1.0.55).

## [v1.0.58-batch1.0.71] - 2026-12-13
### Changed
- `config/spotbugs/exclude.xml`: +1 blok `<Match>` sempit untuk `SA_LOCAL_SELF_ASSIGNMENT` di `CycleDao_Impl` (lambda `count$lambda$N`), kode hasil generator Room 2.8.5 (KSP, Kotlin codegen). Pola lain / kelas lain tetap dilaporkan.
### Note
- CI run 70 (commit f7c3d31; memuat Batch 1.0.69 + 1.0.70) VERIFIED build: Room 2.8.5 + KSP1 lulus (AAR gate, kompilasi, 88 tes), detekt 0, detektDebug 0, ArchUnit 10/0, peringatan kompilator 0, lint 13 -> 10 isu (0 error), release.yml sukses (APK 125 dtk). SpotBugs 1 temuan baru = kode generator (ditangani di atas). Efek filter dan data DB v4 di perangkat NOT VERIFIED; penanganan HTTP 429 (Batch 1.0.70) belum terpakai.

## [v1.0.58-batch1.0.70] - 2026-12-13
### Fixed
- `release.yml`: coba-ulang resolusi dependensi sampai 3 percobaan; galat HTTP 429 (Maven Central rate limit) -> jeda 60/120 dtk TANPA `--refresh-dependencies`, galat resolusi lain -> perilaku lama (jeda 20 dtk + `--refresh-dependencies`). Log percobaan gagal = `gradle-build-attempt<N>.log` (artifact log gagal memuat attempt1 + attempt2). Pemicu: run #157 (Batch 1.0.69) gagal 2x di resolve `kspClasspath` Room compiler 2.8.5 (429, lalu plugin KSP 'not found'); bukan galat kode.
### Note
- Hanya `.github/workflows/release.yml` (+ docs); kode app dan build Gradle tak berubah. Efektivitas NOT VERIFIED sampai release.yml berikutnya; alasan tak-pakai-refresh = dugaan. Hasil Batch 1.0.69 (Room 2.8.5) NOT VERIFIED sampai laporan CI run 69/70 diterima.

## [v1.0.58-batch1.0.69] - 2026-12-13
### Changed
- Room 2.6.1 -> 2.8.5 (`room-runtime` + `ksp room-compiler`, sejajar); `room-ktx` dihapus (artefak kosong sejak Room 2.7.0, isinya sudah di `room-runtime`). Hanya `app/build.gradle.kts`; kode app dan skema DB v4 tidak berubah. Pemeriksaan: DAO tak memakai pola yang dilarang codegen Kotlin Room 2.7+; KSP1 dipertahankan (`ksp.useKSP2=false`).
### Note
- CI run 68 (commit f4bf256, Batch 1.0.68) VERIFIED build: peringatan kompilator 0 (koreksi lifecycle terbukti), AAR gate lulus, 88 tes lulus, detekt 0, detektDebug 0, ArchUnit 10/0, SpotBugs 0, lint 13 isu (0 error), release.yml sukses (APK 151 dtk). Room 2.8.5 NOT VERIFIED sampai CI run 69; migrasi data DB v4 di perangkat NOT VERIFIED (pasang di atas APK lama).

## [v1.0.58-batch1.0.68] - 2026-12-13
### Fixed
- Lifecycle 3 artefak sejajar (`lifecycle-runtime-ktx`, `lifecycle-viewmodel-compose`, `lifecycle-runtime-compose`) 2.9.4 -> 2.9.2: CI run 67 menunjukkan compose-runtime ter-resolve >= 1.9 di atas BOM 2025.02.00 (1.7.8) (peringatan kompilator naik 0 -> 2: `LocalClipboardManager`, `currentCompositeKeyHash`). Lifecycle 2.9.2 memakai compose-runtime 1.7.8 (sama dengan BOM). Hanya versi di `app/build.gradle.kts`; kode app tidak berubah. Penyebab = lifecycle 2.9.3/2.9.4 adalah inferensi.
### Note
- CI run 67 (commit 8fae815; memuat Batch 1.0.65-1.0.67) VERIFIED build: AAR gate lulus, 88 tes lulus, detekt 0, detektDebug 0, ArchUnit 10/0, SpotBugs 0, lint 13 isu (0 error), release.yml sukses (APK 153 dtk). APK rilis 1.0.67 memakai Compose campuran: perilaku di perangkat NOT VERIFIED. Hasil koreksi NOT VERIFIED sampai laporan CI run 68 (ekspektasi: peringatan kompilator 0).

## [v1.0.58-batch1.0.67] - 2026-12-13
### Changed
- `activity-compose` 1.9.1 -> 1.10.1 dan `navigation-compose` 2.7.7 -> 2.8.9, FASE 4 kelompok AndroidX (lint tahap 13). Keduanya bergantung pada Compose <= 1.7.x (selaras BOM 2025.02.00). activity 1.11+ dan navigation 2.9+/2.10 sengaja belum (syarat Compose/compileSdk tak tercatat atau compileSdk 37). Hanya versi di `app/build.gradle.kts`; kode app tidak berubah. Rollback: kembalikan 1.9.1 / 2.7.7.
### Note
- Batch 1.0.65-1.0.67 ditumpuk tanpa laporan CI diterima; kompilasi, tes, lint, R8 dan perilaku di perangkat NOT VERIFIED sampai laporan CI run 65, 66, 67.

## [v1.0.58-batch1.0.66] - 2026-12-13
### Changed
- Lifecycle 3 artefak sejajar (`lifecycle-runtime-ktx`, `lifecycle-viewmodel-compose`, `lifecycle-runtime-compose`) 2.8.4 -> 2.9.4, FASE 3 kelompok AndroidX (lint tahap 13). Artefak Compose 2.9.x bergantung pada Compose 1.7.8 (sama dengan BOM 2025.02.00). 2.10.0 (Compose 1.9.0) dan 2.11.x (compileSdk 37) sengaja belum. Hanya versi di `app/build.gradle.kts`; kode app tidak berubah. Rollback: kembalikan ketiganya ke 2.8.4.
### Note
- Batch ini ditumpuk di atas Batch 1.0.65 yang laporan CI-nya belum diterima; kompilasi, tes, lint, R8 dan perilaku di perangkat untuk 1.0.65 dan 1.0.66 NOT VERIFIED sampai laporan CI.

## [v1.0.58-batch1.0.65] - 2026-12-13
### Changed
- Compose BOM 2024.06.00 -> 2025.02.00 (Compose ui/foundation/runtime 1.6.8 -> 1.7.8, material3 1.2.1 -> 1.3.1), FASE 2 kelompok AndroidX (lint tahap 13). BOM lebih tinggi sengaja belum disentuh: Compose >= 1.12 butuh compileSdk 37 (AGP 8.13.2 maks 36).
- `RulesScreen.kt`: `menuAnchor()` -> `menuAnchor(MenuAnchorType.PrimaryNotEditable)` pada dropdown Kondisi/Aksi (API lama deprecated di M3 1.3).
- `Theme.kt`: peran `surfaceContainerLowest..Highest` skema Klasik gelap/terang diisi dari token iOS yang ada agar komponen M3 1.3 (menu, AlertDialog, track Switch mati) tidak memakai default ungu.
### Note
- CI run 64 (Batch 1.0.64, commit c9762ca) VERIFIED: AAR gate lulus, peringatan kompilator 0, 88 tes lulus, detekt 0, detektDebug 0, ArchUnit 10/0, SpotBugs 0, lint 13 isu (0 error); release.yml sukses (build APK 116 dtk, run 62 = 163 dtk).
- Kompilasi, tes, lint, rilis R8 dan tampilan di perangkat untuk Batch 1.0.65 NOT VERIFIED sampai laporan CI run 65.

## [v1.0.58-batch1.0.64] - 2026-12-12
### Changed
- Pustaka AndroidX non-Compose (lint tahap 13, FASE 1): `core-ktx` 1.13.1 -> 1.17.0 dan `work-runtime-ktx` 2.9.1 -> 2.10.5 (perbaikan kendala jaringan dan foreground service WorkManager; dipakai `HibernateWorker`). Hanya versi di `app/build.gradle.kts`; kode app tidak berubah. Versi lebih baru sengaja ditahan: core 1.18.0 = compileSdk 36.1 dan 1.19.0 = minCompileSdk 37 (AGP 8.13.2 maks 36); work 2.11.x/2.12.0 tidak mencatat syarat compileSdk di catatan rilis (diduga 36.1/37, belum dibuktikan); lint `GradleDependency` untuk keduanya tetap muncul. Rollback: kembalikan 1.13.1 / 2.9.1.
### Note
- CI run 63 (Batch 1.0.63, commit d20746d) VERIFIED: AAR gate lulus, peringatan kompilator 0, 88 tes lulus, detekt 0, detektDebug 0, ArchUnit 10/0, SpotBugs 0, lint 13 isu (0 error). `release.yml` Batch 1.0.63: langkah build APK 139 dtk (run 62 = 163 dtk), hasil akhir job dan `lintVitalAnalyzeRelease` NOT VERIFIED (tidak ada di laporan).
- Kompilasi, lint, tes, rilis R8 dan perilaku WorkManager di perangkat untuk Batch ini NOT VERIFIED sampai laporan CI run 64.

## [v1.0.58-batch1.0.63] - 2026-12-12
### Changed
- Workflow rilis (`release.yml`): build APK release kini melewati gerbang lint fatal `lintVitalRelease` (`-x :app:lintVitalRelease`) untuk memangkas waktu build. Isi APK, R8, dan signing tidak berubah. Konsekuensi: lint fatal varian release tidak lagi memblokir rilis; pemeriksaan setara tetap berjalan di `lintDebug` (laporan CI, non-blocking). Rollback: hapus `-x :app:lintVitalRelease`.
### Note
- CI run 62 (Batch 1.0.62, commit ff2d336) VERIFIED: peringatan kompilator 0, 88 tes lulus, detekt 0, detektDebug 0, ArchUnit 10/0, SpotBugs 0 (dari 6; filter Batch 1.0.62 efektif), lint 13 isu (0 error), `release.yml` SUKSES (163 dtk).
- Efek Batch ini (hemat waktu, `lintVitalAnalyzeRelease` ikut terlewati atau tidak, rilis tetap sukses) NOT VERIFIED sampai hasil `release.yml` berikutnya.

## [v1.0.58-batch1.0.62] - 2026-12-12
### Changed
- Layar Tes Baterai (Stress Test): tiga kartu (siap/berjalan/hasil) kini memakai `VcCard` dan judul + deskripsi memakai `VcScreenHeader`, sehingga seragam dengan layar lain dan ikut tema Klasik/Glass Burgundy/Cosmic Orange (sebelumnya `Card` mentah berwarna `surfaceVariant`). Teks dan perilaku tes tidak berubah. `UpdateScreen.kt` tidak diubah (hanya dialog, tanpa kartu/header).
- Config SpotBugs: filter 6 temuan tersisa (NavGraph.kt:87/:217, CosmicTheme.kt:86/:135/:101, GlassTheme.kt:156) yang dibuktikan dari source sebagai pola memoisasi Compose dan isian slot state machine coroutine; cakupan sempit (fasad `CosmicThemeKt`/`NavGraphKt`, `invokeSuspend` lambda backdrop).
### Note
- Dasar: CI run 60 (Batch 1.0.60) HIJAU, 88 tes, release.yml SUKSES. Kompilasi/lint/detekt/tes/SpotBugs Batch ini dan tampilan di perangkat NOT VERIFIED sampai laporan CI.
- Aturan tetap dicatat di PROJECT_STATE: dilarang mengirim ZIP yang hanya berisi docs; tanpa pekerjaan kode, user ditawari opsi.

## [v1.0.58-batch1.0.61] - 2026-12-12
### Note
- Docs saja (tanpa perubahan kode/build/workflow). CI run 60 (Batch 1.0.60, commit bce755d) VERIFIED: kompilasi OK (peringatan kompilator 0), 88 tes lulus, detekt 0, detektDebug 0, ArchUnit 10/0, lint 13 isu (0 error), SpotBugs 6 (sama run 58-59), `release.yml` SUKSES (R8/shrink + OkHttp 5.4.0 + coroutines 1.11.0 + signing + publish).
- Tampilan Cosmic Orange (langit baru + relief depan kartu bervariasi) di perangkat belum dinilai: NOT VERIFIED. Perubahan visual lanjutan menunggu penilaian user (aturan satu fase per giliran).

## [v1.0.58-batch1.0.60] - 2026-12-12
### Changed
- Tema Cosmic Orange, redesain FASE 2/2: relief sumur 3D di depan kartu kini bervariasi. Tiap kartu mendapat 0-2 bentuk kosmos berbeda (dial orbit, busur, kawah, planet bercincin, rasi bintang, spiral galaksi) dengan pojok, ukuran, dan jarak tepi yang berbeda; tidak lagi satu stempel berulang dan sejajar. Tetap di-bake satu kali.
### Note
- Kompilasi/lint/detekt/tes Batch ini NOT VERIFIED sampai laporan CI; tampilan di perangkat belum dinilai.

## [v1.0.58-batch1.0.59] - 2026-12-12
### Changed
- Tema Cosmic Orange, redesain FASE 1/2: langit baru yang terlihat langsung. Nebula oranye + awan cyan/violet, planet oranye bercincin orbit dengan kawah (sumur 3D) di permukaannya, bulan dingin, bintang berkilau; tint kartu indigo-violet. Sprite relief depan kartu masih versi lama sampai fase 2.
### Added
- Instrumentasi fase 2 (belum dipasang UI): 6 varian relief sumur bertema kosmos (dial, busur, kawah, planet bercincin, rasi bintang, spiral galaksi) + pemilih variasi per kartu (bentuk, pojok, skala, jumlah berbeda-beda, deterministik); 29 tes unit.
### Note
- Aturan kerja bertahap dicatat di PROJECT_STATE: satu fase per giliran, lanjut hanya setelah CI hijau. Kompilasi/lint/detekt/tes Batch ini NOT VERIFIED sampai laporan CI.

## [v1.0.58-batch1.0.58] - 2026-12-12
### Added
- Tema Cosmic Orange, FASE 2/2 (wiring): pilihan baru di Dashboard > Tampilan. Oranye kosmik + spektrum dingin (cyan/violet) di atas langit indigo berbintang; relief sumur 3D (dial orbit + busur) kini juga ada DI DEPAN kartu (di atas tint kartu, di bawah teks), bukan hanya di latar. Semua relief di-bake satu kali (tanpa blur/shader realtime). Navbar bersumur ikut berpalet Cosmic.
### Note
- Tema Klasik dan Glass Burgundy tidak berubah. Kompilasi/lint/detekt/tes (76 diharapkan) dan tampilan di perangkat NOT VERIFIED.

## [v1.0.58-batch1.0.57] - 2026-12-12
### Added
- Tema Cosmic Orange, FASE 1/2 (instrumentasi; belum terlihat di UI): palet oranye kosmik + spektrum dingin, skema warna M3, anggaran keterbacaan yang diuji, geometri relief sumur 3D (dial orbit + busur) untuk DUA lapis (langit statis dan sprite DI DEPAN kartu), medan bintang deterministik, pelukis bitmap satu-kali dengan cache (`CosmicOrange.kt`, `CosmicBaker.kt`) + 16 tes unit (`CosmicThemeTest.kt`).
### Note
- Perilaku app tidak berubah: belum ada kode UI yang merujuk berkas baru; wiring ke pemilih tema/`VcCard`/navbar = Batch 1.0.58 (fase 2). Kompilasi/lint/detekt/tes NOT VERIFIED sampai laporan CI.

## [v1.0.58-batch1.0.56] - 2026-12-12
### Note
- Docs saja (tanpa perubahan kode/build/workflow). CI run 55 (Batch 1.0.55, commit d2d99e7) VERIFIED: `checkReleaseAarMetadata` LULUS (pagar baru jalan; okhttp 5.4.0 diterima), peringatan kompilator 0, detekt 0, detektDebug 0, ArchUnit 10/0, 57 tes, SpotBugs 3 (sama run 53), lint 13 isu (0 error; OldTargetApi + 11 GradleDependency + NewerVersionAvailable okhttp 5.5.1 yang sengaja ditahan).
- Temuan: detektor lint yang dinonaktifkan otomatis di CI bertambah 1 -> 3 (`CoroutineCreationDuringComposition`, `FlowOperatorInvokedInComposition`, `StateFlowValueCalledInComposition`), diduga dari metadata Kotlin 2.2 di coroutines 1.11.0 (inferensi); perbaikan permanen = Compose BOM. Rilis `release.yml` commit d2d99e7 belum selesai saat laporan dirakit: NOT VERIFIED.

## [v1.0.58-batch1.0.55] - 2026-12-12
### Fixed
- Rilis run #142 merah (`log_fail_1.0.58_142`): `:app:checkReleaseAarMetadata` menolak `okhttp-android:5.5.1` (butuh compileSdk 37; proyek compileSdk 36, batas AGP 8.13.2 = 36) sebelum kompilasi Kotlin dimulai. `app/build.gradle.kts`: okhttp 5.5.1 -> 5.4.0 (versi tertinggi dengan minCompileSdk 36; 5.5.x ditahan sampai compileSdk 37 + AGP 9.x). `UpdateManager.kt` tidak diubah (`Response.body` non-null sejak OkHttp 5.0); coroutines 1.11.0 tetap.
### Added
- Pagar CI (`android-artifact.yml`): invocation `:app:checkReleaseAarMetadata` (varian release, tanpa kompilasi) di laporan; baris RINGKASAN "Syarat AAR dependensi" (LULUS / GAGAL + kutipan blok galat / NOT VERIFIED), `AARmeta=` di baris Gradle exit, bagian SYARAT AAR DEPENDENSI, baris waktu invocation. Alasan: lima invocation analisis lama tidak menjalankan task itu sehingga batch pustaka yang merusak rilis tampak hijau di laporan.
### Note
- Lint diharapkan 13 (bukan 12): `NewerVersionAvailable` okhttp 5.5.1 sengaja dibiarkan. Berkas: `app/build.gradle.kts` (Protected, edit parsial), `.github/workflows/android-artifact.yml`. NOT VERIFIED di CI.

## [v1.0.58-batch1.0.54] - 2026-12-12
### Changed
- Lint tahap 12: `kotlinx-coroutines-android` 1.8.1 -> 1.11.0 dan `okhttp` 4.12.0 -> 5.5.1 (versi stabil terbaru menurut lint; Kotlin 2.2.21 memenuhi syarat). `UpdateManager.kt`: dua titik menyesuaikan `Response.body` yang non-null di OkHttp 5 (`response.body.string()`, `val responseBody = response.body`); perilaku sama.
### Fixed
- Workflow laporan: parser "Peringatan kompilator Kotlin" ikut membaca `gradle-static-crash*.log` (run 53 NOT VERIFIED karena loop retry lint memindahkan log invocation yang menjalankan `compileDebugKotlin`).
### Note
- CI run 53 (Batch 1.0.53) VERIFIED: lint 14 isu (0 error) dengan 1 detektor Compose dinonaktifkan otomatis (`CoroutineCreationDuringComposition`), detekt 0, detektDebug 0, ArchUnit 10/0, 57 tes, SpotBugs 3, rilis sukses. Berkas: `app/build.gradle.kts` (Protected), `UpdateManager.kt`, `.github/workflows/android-artifact.yml`. NOT VERIFIED di CI.

## [v1.0.58-batch1.0.53] - 2026-12-12
### Fixed
- Workflow laporan (`android-artifact.yml`): CI run 52 membuktikan Kotlin 2.2.21 + KSP1 + Room terkompilasi, 57 tes lulus, peringatan kompilator 0, detekt 0, release sukses; hanya `lintDebug` crash (`Provided Metadata instance has version 2.2.0, while maximum supported version is 2.0.0`, detektor Compose runtime-lint 1.6.8). Kini bila lint crash dan log menyebut `disable "ID"`, CI menulis `app/lint.xml` sementara (hanya di runner) dan mengulang lint tanpa detektor itu (maks 8 kali); daftar ID tampil di RINGKASAN laporan.
### Note
- Build files, versi Kotlin/KSP, dan kode app sama dengan Batch 1.0.52. Perbaikan permanen = naikkan Compose BOM (batch tersendiri). SpotBugs: komposisi 3 temuan bergeser oleh bytecode Kotlin 2.2 (NavGraph.kt:114 hilang; GlassTheme.kt:156 baru), filter tidak diubah. NOT VERIFIED di runner.

## [v1.0.58-batch1.0.52] - 2026-12-11
### Fixed
- Workflow laporan (`android-artifact.yml`): CI run 51 gagal sebelum kompilasi (`Plugin [id: 'com.google.devtools.ksp', version: '2.2.21-2.0.5'] was not found`, kelima invocation exit 1) padahal versinya ada di Maven Central; pola sama dengan run #134 (Batch 1.0.47). Kini `gradle help` dijalankan lebih dulu dan galat resolusi/jaringan diulang dengan `--refresh-dependencies` (maks 3 percobaan); hasilnya tampil di baris "Pra-resolusi Gradle" laporan.
- Cache laporan: tidak disimpan bila pra-resolusi gagal menetap; kunci `gradle-v1-` -> `gradle-v2-` (entri v1 terbaru memuat hasil gagal run 51).
### Note
- Build files, versi Kotlin/KSP, dan kode app sama dengan Batch 1.0.51 (Kotlin 2.2.21 masih NOT VERIFIED: belum pernah sampai tahap kompilasi). Berkas: `.github/workflows/android-artifact.yml` (Protected, edit parsial). NOT VERIFIED di runner.

## [v1.0.58-batch1.0.51] - 2026-12-11
### Changed
- Lint tahap 11 (lapisan toolchain 2): Kotlin 2.0.21 -> 2.2.21, plugin Compose compiler 2.0.21 -> 2.2.21, KSP 2.0.21-1.0.28 -> 2.2.21-2.0.5 (KSP1 dipertahankan lewat `ksp.useKSP2=false`; Room 2.6.1 tak diubah). Syarat minimum kotlinx.coroutines 1.11.0 (Kotlin 2.2.20) untuk batch berikutnya.
- `app/build.gradle.kts`: `android { kotlinOptions { jvmTarget = "17" } }` -> `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }` (DSL `kotlinOptions` berlevel ERROR sejak Kotlin 2.2.0). Target JVM tetap 17; strong skipping tetap MATI; kode app tidak berubah.
### Note
- CI run 50 (Batch 1.0.50) VERIFIED hijau: peringatan kompilator 1 -> 0, lint 14 (0 error), detekt 0, ArchUnit 10/0, 57 tes, SpotBugs 3 (baseline `NavGraph.kt`), rilis sukses. Berkas: `build.gradle.kts`, `app/build.gradle.kts`, `gradle.properties` (Protected). NOT VERIFIED di CI.

## [v1.0.58-batch1.0.50] - 2026-12-11
### Fixed
- Peringatan kompilator Kotlin `enableStrongSkippingMode ... is deprecated` (`app/build.gradle.kts`): diganti opsi `featureFlags` dengan `ComposeFeatureFlag.StrongSkipping.disabled()`, flag yang sama persis dengan konvensi lama; strong skipping tetap MATI, perilaku UI/app tidak berubah.
### Note
- CI run 49 (Batch 1.0.49) VERIFIED hijau: lint 15 -> 14 (0 error), detekt 0, ArchUnit 10/0, 57 tes, SpotBugs 3 (baseline `NavGraph.kt`), rilis sukses. Berkas: `app/build.gradle.kts` (Protected, edit parsial). NOT VERIFIED di CI.

## [v1.0.58-batch1.0.49] - 2026-12-11
### Changed
- Lint tahap 9: `androidx.profileinstaller` 1.3.1 -> 1.4.1 (pemasang baseline profile; sejak 1.4.0 mendukung API 35+). Kode app tidak berubah.
### Note
- CI run 48 (Batch 1.0.48) VERIFIED hijau: lint 0 error + 15 warning, detekt 0, ArchUnit 10/0, 57 tes, SpotBugs 3 (baseline NavGraph), dan rilis sukses (build release 144 dtk di Kotlin 2.0.21 + R8, rilis GitHub terbit). Koreksi peta jalan: kotlinx.coroutines 1.11.0 butuh Kotlin 2.2.20, jadi bump coroutines/okhttp/AndroidX terbaru menunggu batch toolchain Kotlin. Berkas: `app/build.gradle.kts` (Protected, edit parsial). versionName tetap 1.0.58. NOT VERIFIED di CI.

## [v1.0.58-batch1.0.48] - 2026-12-11
### Fixed
- Lint error baru `ProduceStateDoesNotAssignValue` di `GlassTheme.kt` (latar tema Glass) sejak toolchain Kotlin 2.0.21: peringatan palsu (lambda `produceState` menetapkan `value` di semua cabang), ditekan hanya pada satu deklarasi dengan alasan tertulis. Perilaku app tidak berubah.
### Note
- CI run 47 (Batch 1.0.47) VERIFIED: KSP 2.0.21-1.0.28 ter-resolve, kompilasi debug di Kotlin 2.0.21 sukses, peringatan kompilator 0, detekt 0, ArchUnit 10/0, 57 tes lulus. SpotBugs 2 -> 3 (baseline `NavGraph.kt`, bytecode K2; filter tidak diperlebar). Hasil rilis commit 47 belum terlihat saat laporan dirakit. Berkas: `GlassTheme.kt`. versionName tetap 1.0.58. NOT VERIFIED di CI.

## [v1.0.58-batch1.0.47] - 2026-12-11
### Fixed
- Rilis run #134 (Batch 1.0.46) merah di resolusi plugin Gradle: `com.google.devtools.ksp` 2.0.21-1.0.28 "was not found" padahal versi itu ada di Maven Central. `release.yml` kini mengulang percobaan Gradle SEKALI (jeda 20 detik, `--refresh-dependencies`) bila galat resolusi/jaringan; galat kompilasi tidak diulang.
### Changed
- Kunci cache Gradle rilis `gradle-v1-release-` -> `gradle-v2-release-` (build pertama dingin sekali); cache hanya disimpan bila build sukses (sebelumnya juga setelah build gagal, sehingga hasil "modul tidak ada" bisa ikut tersimpan). `build-timing.txt` memuat baris `Percobaan Gradle`; artifact `log_fail_*` memuat log percobaan 1 bila ada.
### Note
- Akar "tidak ditemukan" sesaat adalah inferensi dari bukti (penanda plugin ada di Maven Central, tag ada di google/ksp), bukan hasil reproduksi. Berkas: `.github/workflows/release.yml` (Protected, edit parsial). Kode app, `build.gradle.kts`, versi Kotlin/KSP tidak berubah. versionName tetap 1.0.58. NOT VERIFIED di runner.

## [v1.0.58-batch1.0.46] - 2026-12-11
### Changed
- Toolchain (lint tahap 8): Kotlin 1.9.24 -> 2.0.21 (K2), plugin Compose compiler 2.0.21 menggantikan `composeOptions` (strong skipping dimatikan agar perilaku UI sama), KSP 2.0.21-1.0.28, detekt 1.23.8. Kode app, library, dan tes tidak diubah.
### Note
- CI run 45 (Batch 1.0.45) VERIFIED: ArchUnit 1.5.1 membaca kelas Kotlin dan lulus (10 aturan, 0 pelanggaran), lint 17 -> 16, 57 tes lulus, SpotBugs 2 = baseline NavGraph. Berkas: `build.gradle.kts` (root) + `app/build.gradle.kts` (Protected, edit parsial), `config/detekt/detekt.yml` (komentar). versionName tetap 1.0.58. NOT VERIFIED di CI; rollback = kembali ke versi yang tertulis di komentar `build.gradle.kts`.

## [v1.0.58-batch1.0.45] - 2026-12-11
### Changed
- Lint `NewerVersionAvailable` tahap 7: ArchUnit (dependensi tes unit) 1.3.0 -> 1.5.1. Hanya classpath tes; APK dan kode app tidak berubah.
### Note
- CI run 44 (Batch 1.0.44) VERIFIED: semua alat exit 0, lint 17, 57 tes lulus, peringatan kompilator 0, SpotBugs 2 = baseline NavGraph. Hasil rilis build 132 tidak ada di laporan (belum selesai saat dirakit). Berkas: `app/build.gradle.kts` (Protected, edit parsial). versionName tetap 1.0.58. NOT VERIFIED di CI.

## [v1.0.58-batch1.0.44] - 2026-12-11
### Fixed
- Rilis build 131 merah padahal kompilasi sukses: langkah `Publish GitHub Release` gagal karena GitHub membalas halaman "Unicorn! We couldn't respond to your request in time" (timeout sisi GitHub). `release.yml` kini mencoba ulang Publish sekali (jeda 30 detik); kegagalan menetap tetap membuat job merah.
### Note
- CI run 43 (Batch 1.0.43) VERIFIED: semua alat exit 0, lint 18 -> 17, peringatan kompilator 3 -> 0, 57 tes lulus. APK build 131 tersedia sebagai Actions artifact, bukan sebagai GitHub Release. Berkas: `.github/workflows/release.yml` (Protected, edit parsial). Kode app tidak berubah. versionName tetap 1.0.58. NOT VERIFIED di CI.

## [v1.0.58-batch1.0.43] - 2026-12-11
### Changed
- Lint `UseKtx` tahap 6 (sisa terakhir): `SharedPreferences.edit { }` di `BatteryUtils` untuk persen terakhir dan akumulasi mAh sesi kalibrasi (perilaku sama).
- Peringatan kompilator `deprecated` 3 -> 0 (muncul sejak compileSdk 36): `HistoryViewModel` memakai `Locale.forLanguageTag("id-ID")` untuk label jam/tanggal grafik (pola numerik, keluaran sama); `UsageStatsHelper.hasUsageAccessPermission` menekan peringatan `unsafeCheckOpNoThrow` dengan alasan tertulis (panggilan tidak berubah, tetap benar untuk API 29-36).
### Note
- Tahap 6 dari perbaikan lint bertahap. CI run 42 (Batch 1.0.42) VERIFIED: semua alat exit 0, lint 22 -> 18, 57 tes lulus; hasil rilis belum terlihat saat laporan dirakit. Berkas: `BatteryUtils.kt`, `HistoryViewModel.kt`, `UsageStatsHelper.kt`. versionName tetap 1.0.58. NOT VERIFIED di CI.

## [v1.0.58-batch1.0.42] - 2026-12-11
### Changed
- Lint `UseKtx` tahap 5 (5 titik sisa, perilaku sama): `SharedPreferences.edit { }` di `BatteryUtils` (penanda streak kalibrasi); `String.toUri()` pengganti `Uri.parse` di `AlarmPlayer` (nada alarm custom, fallback ke nada default tetap), `RulesScreen` (judul nada dan nada terpilih di picker), `UpdateManager` (intent izin install).
### Note
- Tahap 5 dari perbaikan lint bertahap. CI run 41 (Batch 1.0.41) VERIFIED: semua alat exit 0, lint 42 -> 22, 57 tes lulus; hasil rilis run 41 belum terlihat saat laporan dirakit. Berkas: `BatteryUtils.kt`, `AlarmPlayer.kt`, `RulesScreen.kt`, `UpdateManager.kt`. versionName tetap 1.0.58. NOT VERIFIED di CI.

## [v1.0.58-batch1.0.41] - 2026-12-11
### Changed
- Lint `UseKtx` tahap 4 (20 titik, perilaku sama): `SharedPreferences.edit { }` di `MainActivity` (prompt sekali, migrasi flag, DnD), `VcThemeStore` (`Theme.kt`), `PerfGuard`; `String.toUri()` pengganti `Uri.parse` di `MainActivity` dan `AutostartHelper`; `createBitmap` KTX di `GlassOrnaments` (latar Glass Burgundy, ARGB_8888 tetap eksplisit).
### Note
- Tahap 4 dari perbaikan lint bertahap. CI run 40 (Batch 1.0.40) VERIFIED: semua alat exit 0, lint 56 -> 42, 57 tes lulus; peringatan kompilator 0 -> 3 (deprecated, akibat compileSdk 36; ditangani di tahap 6). Berkas: `MainActivity.kt` (Protected, edit parsial), `AutostartHelper.kt`, `Theme.kt`, `PerfGuard.kt`, `GlassOrnaments.kt`. versionName tetap 1.0.58. NOT VERIFIED di CI.

## [v1.0.58-batch1.0.40] - 2026-12-11
### Changed
- `compileSdk` 34 -> 36 (hanya kompilasi; `targetSdk` tetap 34, perilaku runtime tidak berubah).
- Lint `UseKtx` (14 titik): penulisan SharedPreferences di `AlertEdgeStore`, `BatteryUtils`, `HibernateWorker`, `RecentsHelper` memakai `edit { }` (setara `apply()`, nilai dan urutan tulis sama).
### Note
- Tahap 3 perbaikan lint bertahap (setelah AGP 8.13 menaikkan lint 13 -> 56). Berkas: `app/build.gradle.kts` (Protected, edit parsial), `AlertEdgeStore.kt`, `BatteryUtils.kt`, `HibernateWorker.kt`, `RecentsHelper.kt`. versionName tetap 1.0.58. NOT VERIFIED di CI.

## [v1.0.58-batch1.0.39] - 2026-12-11
### Changed
- Toolchain build: Android Gradle Plugin 8.5.2 -> 8.13.2 dan Gradle (CI) 8.7 -> 8.13. Tahap 2 dari perbaikan lint bertahap: prasyarat untuk compileSdk 36 dan pustaka AndroidX terbaru. Tidak ada perubahan kode app, compileSdk/targetSdk (tetap 34), Kotlin, KSP, atau dependensi.
### Note
- Berkas: `build.gradle.kts` (root, Protected), `.github/workflows/android-artifact.yml`, `.github/workflows/release.yml` (Protected, edit parsial). versionName tetap 1.0.58. NOT VERIFIED di CI.

## [v1.0.58-batch1.0.38] - 2026-12-11
### Fixed
- Lint `BatteryLife` (`MainActivity.requestIgnoreBatteryOptimization`): peringatan kebijakan Google Play di-suppress dengan alasan tertulis (VoltCare dirilis lewat GitHub, bukan Play). Perilaku prompt tidak berubah.
- Lint `GradleDependency` (2 dari 14): `androidx.test.ext:junit` 1.3.0 dan `androidx.test.espresso:espresso-core` 3.7.0 (dependensi androidTest saja; tidak memengaruhi APK maupun tes unit).
### Note
- Tahap 1 dari perbaikan lint bertahap (16 -> target 13). Sisa: OldTargetApi + 12 GradleDependency runtime, butuh migrasi toolchain bertahap. Berkas: `MainActivity.kt` (Protected, edit parsial), `app/build.gradle.kts` (Protected, edit parsial). versionName tetap 1.0.58. NOT VERIFIED di CI.

## [v1.0.58-batch1.0.37] - 2026-12-11
### Added
- Laporan Debug "Frame UI" kini memuat riwayat 5 peluncuran terakhir: waktu, build, frame pertama, dan ukuran kode AOT yang terpeta di proses (`kode-aot=0KB` = belum terkompilasi) - bukti objektif apakah warm-up AOT benar-benar mempercepat cold start berikutnya.
- Hitung frame "tersendat" (jeda 20-100 ms antar-frame saat merender) dan tiga fase teratas penyebab frame lambat.
### Changed
- Label jank dijelaskan sebagai latensi (>2x deadline platform); hasil snapshot 11 Des 18:00 membuktikan kadens 120 Hz (1554 dari 1673 frame >=105 Hz).
### Note
- Berkas: `util/PerfGuard.kt`, `PerfGuardTest.kt`. Tidak ada perubahan perilaku UI. versionName tetap 1.0.58. NOT VERIFIED di CI dan device.

## [v1.0.58-batch1.0.36] - 2026-12-11
### Fixed
- Temuan CI run 35 dari kode Batch 1.0.35: detekt `InstanceOfCheckForException` (`AotWarmup`) dan 5x SpotBugs `ST_WRITE_TO_STATIC_FROM_INSTANCE_METHOD` (`HighRefreshRate`/`FrameJankMonitor`, pola `object` Kotlin; filter dibatasi ke 3 kelas di `config/spotbugs/exclude.xml`).
- `FrameJankMonitor` melebih-lebihkan jank (3357 "frame" dalam 18 dtk, laporan identik berulang, anggaran dari refresh rate basi): kini membuang laporan duplikat dan memakai anggaran dari deadline platform (Android 12+).
### Changed
- Mode layar refresh rate tertinggi kini diminta di `onCreate` sebelum `setContent` (ikut permintaan awal window), bukan hanya di `onResume`.
### Added
- Laporan Debug "Frame UI" memuat kadens frame nyata (>=105 Hz / 77-105 Hz / 50-77 Hz) sebagai bukti refresh rate saat merender; 3 tes unit baru.
### Note
- Berkas: `util/PerfGuard.kt`, `MainActivity.kt` (Protected, edit parsial), `config/spotbugs/exclude.xml`, `PerfGuardTest.kt`. versionName tetap 1.0.58. NOT VERIFIED di CI dan device.

## [v1.0.58-batch1.0.35] - 2026-12-11
### Fixed
- Jank saat membuka app (30-43 frame terlewat di tiap cold start setelah install, bukti Laporan Debug 11 Des): kerja non-UI (`startForegroundService`, prompt izin, `RecentsHelper`) tidak lagi berjalan sebelum frame pertama - ditunda sampai 2 frame pertama selesai (maks. 2 dtk) + 400 ms dengan urutan yang sama; bagian bawah Dashboard dikomposisi satu bagian per frame.
- Baseline profile (`baseline-prof.txt` + `profileinstaller`) agar kode app ter-AOT tanpa menunggu JIT; warm-up AOT sekali per build lewat Shizuku (`cmd package compile -f -m speed`, hanya bila izin Shizuku siap).
### Added
- App kini meminta mode layar refresh rate tertinggi pada resolusi yang sama (`preferredDisplayModeId`), memverifikasinya 1,5 dtk kemudian, dan di Android 15+ meminta kategori frame-rate tinggi bila layar masih lebih rendah. Sistem/OEM/pengaturan layar tetap berwenang.
- Pengaman berlapis: `FrameJankMonitor` (frame janky/beku, frame pertama, fase dominan; frame >= 100 ms ke logcat `VoltCarePerf`), tiga baris baru di Laporan Debug (Refresh rate, Frame UI, AOT warm-up), dan `PerfGuardTest` (logika murni + pagar sumber agar lapisan ini tidak hilang diam-diam).
### Changed
- `MainActivity.startMonitorService()` kini try/catch (+ `CrashLogger.logCaught`) karena berjalan setelah jeda.
### Note
- Berkas: `baseline-prof.txt`, `app/build.gradle.kts` (Protected, edit parsial), `util/PerfGuard.kt`, `MainActivity.kt` (Protected, edit parsial), `DashboardScreen.kt`, `LogcatCollector.kt`, `PerfGuardTest.kt`. versionName tetap 1.0.58. NOT VERIFIED di CI dan device.

## [v1.0.58-batch1.0.34] - 2026-12-11
### Fixed
- Build release Batch 1.0.33 gagal kompilasi (`NavGraph.kt`, 16 galat "This foundation API is experimental"): `HorizontalPager`/`PagerState` masih eksperimental di Compose foundation 1.6.x. Ditambahkan `@OptIn(ExperimentalFoundationApi::class)` pada `VoltCareNavGraph` dan `TabPager`. Tidak ada perubahan perilaku; fitur geser antar tab sama dengan Batch 1.0.33.
### Note
- NOT VERIFIED di CI dan device.

## [v1.0.58-batch1.0.33] - 2026-12-11
### Added
- Geser antar tab langsung di isi layar (kiri/kanan), tidak hanya lewat navbar bawah. Empat tab (Dashboard, Riwayat, Penguras, Aturan) kini satu `HorizontalPager`; sumur `DepthNavBar` ikut pindah saat geseran melewati separuh layar.
### Changed
- Pindah tab lewat navbar/tombol saran Dashboard dianimasikan geser bila bersebelahan, langsung bila melompati tab (tanpa memuat tab di antaranya). Back di tab selain Dashboard kembali ke Dashboard. Posisi tab terpertahankan setelah membuka Tes Baterai.
### Note
- Berkas: `navigation/NavGraph.kt` (Protected, edit parsial). NOT VERIFIED di CI dan device.

## [v1.0.58-batch1.0.32] - 2026-12-11
### Fixed
- SpotBugs run 30-31 (3 titik `NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` di `GlassTheme.kt` dan `Theme.kt`): ditriase sebagai noise Compose `remember`/`produceState`/`onSizeChanged` dan difilter berbatas ke fasad `GlassThemeKt`/`ThemeKt` di `config/spotbugs/exclude.xml`. Tidak ada perubahan kode app.
### Note
- Batch 1.0.31 VERIFIED di CI run 31: kompilasi hijau, peringatan kompilator 0, tes 40 lulus. Efek filter Batch 1.0.32 NOT VERIFIED sampai laporan berikutnya.

## [v1.0.58-batch1.0.31] - 2026-12-11
### Changed
- Tema Glass Burgundy: relief ditenangkan. Dari 4 motif yang menyapu layar (dial besar, kipas berjari-jari, jalur sirkuit, matriks paku) menjadi 2 motif kecil di sudut (dial + petir di kanan-atas, busur tipis di kiri-bawah); kedalaman relief 0,58% -> 0,42% lebar layar; kilau cahaya dan bibir terang diredam (alfa 0,72/0,50 -> 0,14/0,10), warna cahaya jadi biru-abu redup.
- Kartu kaca lebih solid: tint gelap 28% -> 63%, kilau putih dan tepi terang diredam, sehingga relief latar tidak lagi menembus teks.
### Fixed
- Keterbacaan teks di tema Glass Burgundy sangat buruk (kontras terburuk teks redup 1,68:1, teks utama 2,54:1, teks tanpa kartu 1,19:1). Kini 7,17:1 / 10,85:1 di kartu dan 4,61:1 / 6,98:1 di latar tanpa kartu (WCAG AA 4,5:1), dikunci oleh tes `GlassReadability`.
- Peringatan kompilator Kotlin `Elvis operator always returns the left operand` di `GlassOrnaments.kt` (`extractAlpha(...) ?: return`) dihapus; perilaku sama.
### Added
- `GlassThemeTest.kt`: 4 tes baru (kepadatan relief, kontras teks redup di kartu terburuk, kontras teks di latar tanpa kartu terburuk, matematika kontras/blend); tes geometri 4 -> 2 kelompok.
### Note
- Tema Klasik tidak berubah. Berkas: `ui/theme/GlassOrnaments.kt`, `ui/theme/GlassTheme.kt`, `GlassThemeTest.kt`. NOT VERIFIED di CI dan device.

## [v1.0.58-batch1.0.30] - 2026-12-10
### Fixed
- Build release Batch 1.0.29 gagal kompilasi (`GlassTheme.kt`: `Unresolved reference: drawOutline`, 4 titik): impor `androidx.compose.ui.graphics.drawOutline` ditambahkan. Tidak ada perubahan perilaku lain; isi fitur sama dengan Batch 1.0.29.

## [v1.0.58-batch1.0.29] - 2026-12-10
### Added
- Tema ke-2 "Glass Burgundy" (glassmorphism): burgundy sebagai warna utama dengan spektrum dingin senada (biru es, periwinkle, teal samar); kartu kaca translusen bertepi gradien sehingga ornamen latar tetap terlihat menembus kartu; bottom bar ikut berpalet kaca burgundy.
- Ornamen ukiran CEKUNG 3D (dial tegangan + petir, kipas art-deco, jalur sirkuit, matriks paku): bayangan dalam di dinding kiri-atas, cahaya dingin di dinding kanan-bawah, bibir terang tipis. Dirender SATU KALI ke satu bitmap (di thread latar, di-cache); per frame hanya satu gambar tekstur, tanpa blur/shader realtime.
- Pemilih tema di Dashboard > Tampilan (Klasik / Glass Burgundy), tersimpan lintas peluncuran, berlaku seketika tanpa mengatur ulang halaman/scroll; getar konfirmasi amplitudo penuh saat ganti tema.
- `GlassThemeTest.kt` (7 tes unit).
### Fixed
- SpotBugs run 28 (1 temuan sisa `NP_NONNULL_PARAM_VIOLATION`): filter dipindah ke kelas kontinuasi coroutine `DebugReporter$generateAndSave$N.invokeSuspend`.
### Note
- Tema Klasik tidak berubah (default). Berkas: `ui/theme/Theme.kt`, `GlassTheme.kt` (baru), `GlassOrnaments.kt` (baru), `ui/components/VcComponents.kt`, `DepthNavBar.kt`, `ui/screens/dashboard/DashboardScreen.kt`, `config/spotbugs/exclude.xml`, `GlassThemeTest.kt` (baru). NOT VERIFIED di CI dan device.

## [v1.0.58-batch1.0.28] - 2026-12-10
### Changed
- Transisi pindah tab tidak lagi kaku/terpotong mendadak: fade through singkat (halaman lama memudar 100 ms, halaman baru masuk 220 ms dengan skala 97% -> 100%), tanpa dua layar bertumpuk dan tetap mulai segera saat tab disentuh.
### Fixed
- `catch` di `BatteryMonitorService.onDestroy` (jejak diagnostik BERHENTI) kini dicatat lewat `CrashLogger.logCaught`, bukan ditelan diam.
- `DebugReporter.generateAndSave`: pemeriksaan ketersediaan log sistem memakai salinan lokal (menghilangkan titik SpotBugs getter @Nullable ganda); perilaku sama.
- Lint `ApplySharedPref` di `AlertEdgeStore.claim` ditekan dengan alasan tertulis (`commit()` disengaja agar klaim alarm durable).
### Note
- SpotBugs run 26-27 (12 temuan) ditriase: 10 titik noise kompilator Kotlin/Compose difilter berbatas di `config/spotbugs/exclude.xml` (bukti inferensi, efek menunggu CI), 2 titik diperbaiki di kode. Lint sisa 15 disengaja/Protected.

## [v1.0.58-batch1.0.27] - 2026-12-10
### Fixed
- Navbar tidak sinkron dengan tab yang dituju: isi layar baru tampil penuh ~0,5 dtk setelah sumur navbar pindah (crossfade default 700 ms NavHost) dan, saat menggeser jari di bar, isi layar baru berganti setelah jari dilepas. Kini tab dipilih langsung saat disentuh dan tiap kali jari berpindah tab, dan pindah halaman instan (tanpa crossfade), sehingga sumur dan isi layar selalu di tab yang sama.
### Changed
- `DepthNavBar.kt`: `onSelect` dipanggil pada sentuhan pertama dan saat tab di bawah jari berganti; melepas jari hanya mengakhiri gestur. `NavGraph.kt`: transisi NavHost = None.

## [v1.0.58-batch1.0.26] - 2026-12-10
### Added
- Bottom bar baru `DepthNavBar` (menjiplak video referensi): pil slate gelap dengan sumur cekung 3D (bayangan dalam atas/kiri, bibir terang kanan-bawah) di tab aktif, ikon/label krem -> cyan.
- Drag to choose: sentuh lalu geser di bar; sumur mengikuti tab di bawah jari (tepi pemimpin cepat, tepi tertinggal lambat sehingga meregang), warna berpindah mulus, bar membesar ~3,7% selama disentuh; tab dipilih saat jari dilepas (tap biasa tetap berfungsi).
- `DepthNavMathTest.kt` (6 tes unit).
### Changed
- `NavGraph.kt`: `NavigationBar` M3 diganti `DepthNavBar`; navigasi tetap lewat `navigateToTab`. Semantics aksesibilitas: Role.Tab, selected, aksi klik per tab.

## [v1.0.58-batch1.0.25] - 2026-12-10
### Fixed
- Alarm aturan cerdas bunyi berulang setiap app dibuka: status "sudah bunyi" hanya di memori service (hilang saat proses dimatikan OEM) dan terpisah dari jaring pengaman AlarmCheckReceiver. Kini satu status persisten bersama (`AlertEdgeStore`): alarm bunyi sekali per episode walau proses mati/service start ulang; service dan receiver tak lagi membunyikan episode yang sama dua kali.
- Aturan yang diedit (syarat/ambang/aksi) atau diaktifkan ulang dengan kondisi yang sudah benar dianggap episode baru dan langsung bunyi.
- Jaring pengaman: bila start service untuk memutar alarm ditolak sistem, alarm diputar langsung di receiver (dulu hilang diam-diam) dan kegagalan dicatat.
### Added
- Laporan Debug: bagian JEJAK ALARM (detak rantai AlarmManager, celah > 10 mnt, status episode per aturan, 40 kejadian terakhir: BUNYI/TAHAN/REARM/MULAI/BERHENTI/RANTAI_PUTUS/GAGAL_*) dan temuan `ALARM_CHAIN_OK/GAPS/STALLED/NO_DATA` untuk membuktikan apakah alarm berjalan saat app tertutup.
- `AlarmEdgeTest.kt` (12 tes unit).
### Note
- Berkas: `util/AlertEdgeStore.kt` (baru), `service/BatteryMonitorService.kt`, `receiver/AlarmCheckReceiver.kt`, `util/LogcatCollector.kt`, `util/LogcatAnalyzer.kt`, `test/.../AlarmEdgeTest.kt` (baru), docs. Penyebab "tak bunyi di luar app" belum terbukti; menunggu Laporan Debug berisi JEJAK ALARM.

## [v1.0.58-batch1.0.24] - 2026-12-10
### Fixed
- Crash tab Penguras (`IllegalArgumentException: Key "com.transsion.deskclock" was already used`) saat daftar digulir setelah izin Akses Penggunaan diberikan: waktu foreground kini dijumlahkan per package sebelum ditampilkan.
### Added
- Laporan Debug (Dashboard > Diagnostik): satu ketukan mengambil snapshot logcat (bukan streaming), riwayat penyebab proses berhenti (`ApplicationExitInfo`), konteks perangkat/izin/pembatasan baterai, lalu menganalisisnya otomatis (verdict, temuan + saran, bukti mentah). Disimpan ke `Documents/VoltCare/logs/debug_*.txt` (retensi 20); bisa dibagikan atau disalin ringkasannya. Dengan Shizuku aktif ikut log sistem terfilter (penyebab app dimatikan) dan app-ops.
- `crash_*.txt` kini memuat nomor build CI, PID/umur proses, dan ekor logcat sebelum crash.
- `DiagnosticsTest.kt` (10 tes unit).
### Note
- Berkas: `util/UsageStatsHelper.kt`, `util/CrashLogger.kt`, `util/LogcatCollector.kt` (baru), `util/LogcatAnalyzer.kt` (baru), `ui/screens/debug/DebugReportCard.kt` (baru), `ui/screens/dashboard/DashboardScreen.kt`, `test/.../DiagnosticsTest.kt` (baru). NOT VERIFIED di CI dan device.

## [v1.0.58-batch1.0.23] - 2026-12-09
### Changed
- Dashboard dirombak: hero level baterai (cincin + status charging + estimasi), grid metrik bertinggi seragam dengan status berwarna (Kesehatan, Suhu), kartu Siklus, Aksi Cepat (Tes Baterai, Kalibrasi Health), Pengaturan. Kartu "Sembunyikan dari Recent Apps" jadi baris saklar ringkas.
- Kartu saran kontekstual dengan tombol aksi: suhu tinggi/hangat -> Cek Penguras, charging >= 80% -> Atur Alarm Batas Charge, Health menurun -> info.
- Riwayat: ubin ringkasan 2 kolom (status = pil di bawah angka, tidak terpenggal per-huruf lagi), insight berupa kartu, grafik dalam kartu dengan nilai terbaru dan area gradien.
- Penguras: pengaturan dikelompokkan dalam satu kartu; izin Akses Penggunaan jadi kartu dengan tombol penuh-lebar; baris app = avatar + bar porsi + checkbox berlabel "Hibernate" + Force Stop (merah) dan Pengaturan App.
- Aturan: kartu "JIKA/MAKA" berbahasa Indonesia, tombol Edit/Hapus berlabel, aturan nonaktif diredupkan, preset jadi kartu aksi, tombol "Tambah Aturan" extended.
- Tema: warna container hijau (indikator tab, FAB, tombol tonal) menggantikan ungu default M3.
### Fixed
- Label tab "Dashboard" tidak lagi terpenggal ("Dashboar/d") di ukuran font besar.
- Judul Riwayat/Penguras/Aturan tidak lagi turun satu tinggi status bar dibanding Dashboard (inset ganda dari Scaffold bersarang; `consumeWindowInsets`).
- Konten Dashboard/Aturan tidak lagi tertutup FAB (FAB Dashboard dihapus, daftar Aturan diberi padding bawah).
### Added
- `ui/components/VcComponents.kt`: komponen kartu bersama (`VcCard`, `VcStatTile`, `VcValueRowCard`, `VcToggleRow`, `VcActionRow`, `VcInsightCard`, `VcStatusChip`, `VcIconBadge`, `VcScreenHeader`, `VcSectionLabel`, `VcDivider`).
- `DashboardUiState.percent` (level baterai saat ini).

## [v1.0.58-batch1.0.22] - 2026-12-09
### Fixed
- Izin tidak lagi diminta berulang: battery optimization, exact alarm, dan full-screen intent hanya diminta sekali (sebelumnya tiap app dibuka/rotasi/tap notifikasi, bisa menumpuk 3 halaman Settings). Install lama pasca update tidak diminta lagi. Izin exact alarm API 33+ kini otomatis (`USE_EXACT_ALARM`).
- Alarm tanpa nada custom (termasuk semua preset Batas Charge) kini berbunyi: `AlarmPlayer` memanggil `RingtoneManager.getActualDefaultRingtoneUri(null, ...)` sehingga melempar NullPointerException yang ditelan diam-diam (hanya notifikasi tanpa suara/getar).
- Aturan `PERCENT_ABOVE` dengan ambang 100% kini bisa terpicu (sebelumnya `percent > 100` mustahil). Snapshot persen tidak valid tidak lagi memicu alarm palsu di jaring pengaman.
- Alarm tetap terjadwal pasca update/boot: `BootReceiver` menjadwalkan jaring pengaman langsung, tidak lagi bergantung pada berhasilnya start service.
- Evaluasi aturan berjalan pertama dan terisolasi dari tahap penyimpanan/siklus/kalibrasi; satu aturan/tahap yang error tidak membatalkan yang lain.
### Changed
- Notifikasi monitor: channel baru `battery_monitor_min` (senyap, tanpa ikon status bar), tidak di-post ulang bila teks sama.
- Hemat baterai: `BATTERY_CHANGED` hanya memicu evaluasi saat persen/status charging/colokan berubah (sebelumnya insert DB + siklus + notifikasi di tiap broadcast; ini juga menghentikan penggelembungan hitungan mAh siklus); interval jaring pengaman 60 dtk saat charging, 180 dtk saat tidak charging.
### Added
- Diagnostik: exception yang dulu ditelan di jalur alarm disimpan mentah ke `Documents/VoltCare/logs/caught_*.txt` (1 berkas per label per 10 menit, retensi 50).
### Note
- Berkas: `AndroidManifest.xml`, `MainActivity.kt`, `VoltCareApplication.kt` (Protected, edit parsial), `util/AlarmPlayer.kt`, `util/CrashLogger.kt`, `service/BatteryMonitorService.kt`, `receiver/AlarmCheckReceiver.kt`, `receiver/BootReceiver.kt`. NOT VERIFIED di CI dan device.

## [v1.0.58-batch1.0.21] - 2026-12-09
### Added
- Silent install: begitu unduhan update selesai, pemasangan berjalan otomatis tanpa ketukan "Instal". Dengan Shizuku aktif dan diizinkan, APK dipasang diam-diam (`pm install`, APK dialirkan ke stdin). Tanpa Shizuku, dipakai `PackageInstaller` dengan `USER_ACTION_NOT_REQUIRED` (Android 12+): OS memasang diam-diam bila syaratnya terpenuhi, bila tidak dialog konfirmasi sistem tampil otomatis. Dialog baru "Memasang update" selama proses.
- Setelah update terpasang, `BatteryMonitorService` dijalankan lagi otomatis (`MY_PACKAGE_REPLACED` di `BootReceiver`), tanpa menunggu app dibuka manual.
### Changed
- Tombol dialog update "Unduh" -> "Unduh & Pasang". Bila izin "Install unknown apps" belum diberikan atau pemasangan otomatis gagal, muncul dialog manual lama (tombol Instal ke installer sistem) dengan keterangan alasan.
### Note
- Berkas: `util/SilentInstaller.kt` (baru), `util/ShizukuManager.kt` (`installApkSilently`, `startShellProcess` diekstrak tanpa ubah logika), `ui/screens/update/UpdateScreen.kt`, `res/values/strings.xml`, `AndroidManifest.xml` (Protected, edit parsial: izin `UPDATE_PACKAGES_WITHOUT_USER_ACTION` + action `MY_PACKAGE_REPLACED`), `receiver/BootReceiver.kt`. `UpdateManager.kt`, alur cek/unduh/Batal, signing, versionName (tetap 1.0.58) tidak berubah.
- Setelah pemasangan sukses proses VoltCare dimatikan sistem (UI tertutup sendiri, buka manual). Pemasangan diam via session adalah keputusan OS/OEM, tidak dijamin.
- NOT VERIFIED di CI (kompilasi, lintDebug, detekt, ArchUnit, SpotBugs) dan di device. Harapan laporan berikutnya: lint 15, SpotBugs 0, detekt 0, ArchUnit 10/0, peringatan kompilator 0.
- Terverifikasi sebelumnya: Batch 1.0.20 lolos CI run 20 (semua alat exit 0; SpotBugs 0, detekt/detektDebug 0, ArchUnit 10/0, tes 1, lint 15, peringatan kompilator 0).

## [v1.0.58-batch1.0.20] - 2026-12-08
### Added
- Saklar "Sembunyikan dari Recent Apps" (kartu di Dashboard, default mati). Dinyalakan: VoltCare tidak tampil di daftar aplikasi terbaru; dimatikan: tampil lagi. Berlaku langsung tanpa restart dan tetap setelah app ditutup paksa atau perangkat dihidupkan ulang (pilihan disimpan, diterapkan ulang tiap `MainActivity` dibuat). Memakai `ActivityManager.AppTask.setExcludeFromRecents` hanya pada task `MainActivity`; layar alarm tidak terpengaruh.
- Getar konfirmasi saat saklar ditekan (nyala = 2 denyut, mati = 1 denyut) via `Vibrator` amplitudo maksimum, bukan efek bawaan sistem yang di sebagian perangkat lemah atau tidak bergetar.
### Note
- Berkas: `util/RecentsHelper.kt` (baru), `util/HapticHelper.kt` (baru), `MainActivity.kt` (Protected, edit parsial: 1 import + 1 panggilan), `ui/screens/dashboard/DashboardScreen.kt`. Pemantauan baterai, alarm, dan `stopWithTask=false` tidak berubah. versionName tetap 1.0.58.
- NOT VERIFIED di CI (kompilasi, lintDebug, detekt, ArchUnit, SpotBugs) dan di device (Recent Apps, tahan rotasi/tutup paksa, kekuatan getar). Harapan laporan berikutnya: lint 15, SpotBugs 0, detekt 0, peringatan kompilator 0.

## [v1.0.58-batch1.0.19] - 2026-12-08
### Docs
- Housekeeping dokumen, 0 kode app, 0 perubahan perilaku: `PROJECT_STATE.md` disinkronkan dengan laporan CI run 18 dan dirampingkan (hasil laporan CI + run release Batch 1.0.5-1.0.17 dipindah verbatim ke `docs/archive/PROJECT_STATE_CI-history_Batch1.0.5-1.0.17.md`; fakta aktifnya diringkas di bagian 2). `FILE_MANIFEST.txt` memuat arsip baru.
### Note
- versionName tetap 1.0.58. Tidak ada item antrean aktif; langkah berikut = uji device Batch 1.0.11-1.0.18 atau permintaan user (roadmap restyle iOS #38-#41 / opsional).
- Terverifikasi sebelumnya: Batch 1.0.18 lolos CI run 18 (semua alat exit 0; SpotBugs 0, detekt/detektDebug 0, ArchUnit 10/0, tes 1, lint 15, peringatan kompilator 0). #42 tuntas: tidak ada sisa `collectAsState()` di source.

## [v1.0.58-batch1.0.18] - 2026-12-08
### Changed
- #42 (bagian 2/2) layar Aturan, dialog Update, dan ikon status Shizuku kini memakai `collectAsStateWithLifecycle()` (sebelumnya `collectAsState()`): koleksi state berhenti saat app di background dan lanjut saat kembali, tanpa mengubah tampilan atau logika. Dengan ini tidak ada lagi `collectAsState()` di source.
### Note
- Berkas: `RulesScreen.kt`, `UpdateScreen.kt`, `ShizukuStatusAction.kt`. `app/build.gradle.kts` tidak diubah (dependensi `lifecycle-runtime-compose` sudah ada sejak Batch 1.0.17). Proses cek/unduh update tetap berjalan di ViewModel, tidak bergantung koleksi UI.
- NOT VERIFIED di CI (kompilasi, lintDebug, detekt, ArchUnit, SpotBugs) dan di device (rotasi, background/foreground). Harapan laporan berikutnya: lint tetap 15, SpotBugs 0, peringatan kompilator 0.
- Terverifikasi sebelumnya: Batch 1.0.17 lolos CI run 17 (semua alat exit 0; SpotBugs 0, detekt/detektDebug 0, ArchUnit 10/0, tes 1, lint 15 = 14 + 1 GradleDependency disengaja untuk `lifecycle-runtime-compose`, peringatan kompilator 0; dependensi baru ter-resolve).

## [v1.0.58-batch1.0.17] - 2026-12-08
### Changed
- #42 (bagian 1/2) Dashboard dan Riwayat kini mengumpulkan state ViewModel dengan `collectAsStateWithLifecycle()` (sebelumnya `collectAsState()`): koleksi berhenti saat app di background dan lanjut saat kembali, tanpa mengubah tampilan atau logika. Dependensi baru `androidx.lifecycle:lifecycle-runtime-compose:2.8.4` (sejajar lifecycle 2.8.4 yang sudah ada).
### Note
- Berkas: `app/build.gradle.kts` (Protected, edit parsial 1 baris), `DashboardScreen.kt`, `HistoryScreen.kt`. Sisa 3 layar (`RulesScreen.kt`, `UpdateScreen.kt`, `ShizukuStatusAction.kt`) menyusul di batch berikutnya.
- NOT VERIFIED di CI (kompilasi, resolusi dependensi, lintDebug, detekt, ArchUnit, SpotBugs) dan di device (rotasi, background/foreground). Harapan laporan berikutnya: lint 15 (14 + 1 GradleDependency untuk dependensi baru, disengaja), SpotBugs 0, peringatan kompilator 0.
- Terverifikasi sebelumnya: Batch 1.0.16 lolos CI run 16 (semua alat exit 0; SpotBugs 0, detekt/detektDebug 0, ArchUnit 10/0, tes 1, lint 14, peringatan kompilator 0).

## [v1.0.58-batch1.0.16] - 2026-12-08
### Added
- #37 Drain Analyzer: tombol "Force Stop" per app kini membuka dialog "Hentikan paksa <app>?" ("Hentikan" / "Batal") sebelum app dihentikan; sebelumnya aksi langsung jalan. Eksekusi (`killBackgroundApp`), snackbar hasil, dan refresh daftar tidak berubah, hanya dipindah ke tombol "Hentikan". Hanya `DrainScreen.kt`; dialog tahan rotasi (`rememberSaveable`).
### Note
- NOT VERIFIED di CI (kompilasi, lintDebug, detekt, ArchUnit, SpotBugs) dan di device. Harapan laporan berikutnya: lint tetap 14, SpotBugs 0, peringatan kompilator 0.
- Terverifikasi sebelumnya: Batch 1.0.15 lolos CI run 15 (semua alat exit 0; SpotBugs 0, detekt/detektDebug 0, ArchUnit 10/0, tes 1, lint 14, peringatan kompilator 0).

## [v1.0.58-batch1.0.15] - 2026-12-08
### Fixed
- Temuan audit #8 (UX_AUDIT): ikon `NavigationBarItem` di bar tab bawah tidak lagi memakai `contentDescription = tab.label` (duplikat dengan label yang sudah tampil, sehingga TalkBack membaca nama tab dua kali). Kini `contentDescription = null` (ikon dekoratif); nama tab dibaca sekali dari label. Hanya `NavGraph.kt` (1 baris, Protected, edit parsial).
### Note
- NOT VERIFIED di CI dan di device (TalkBack). Harapan laporan berikutnya: lint 14, SpotBugs 0, peringatan kompilator 0.
- Terverifikasi sebelumnya: Batch 1.0.14 lolos CI run 14 (SpotBugs 0 = filter terbukti; detekt 0, ArchUnit 10/0, tes 1, lint 14, peringatan kompilator 0).

## [v1.0.58-batch1.0.14] - 2026-12-08
### Fixed
- `config/spotbugs/exclude.xml`: filter 1 titik SpotBugs dari laporan CI run 13 (`SA_FIELD_SELF_ASSIGNMENT` pada `UpdateViewModel$startDownload$1.L$0`, sumber `UpdateScreen.kt:75`). Penyebab: `L$0` adalah field spill state-machine coroutine buatan kompilator Kotlin; titik suspend kedua (`previous?.join()`, Batch 1.0.13) membuat variabel yang sama di-spill dua kali. Dibatasi ke pola kelas `UpdateViewModel$startDownload$N` + field `L$0`.
### Note
- 0 kode app, 0 perubahan perilaku; versionName tetap 1.0.58. Efek filter (SpotBugs -> 0) NOT VERIFIED sampai laporan CI berikutnya; harapan: lint 14, peringatan kompilator 0.
- Terverifikasi sebelumnya: Batch 1.0.13 lolos CI run 13 (detekt/detektDebug 0, ArchUnit 10/0, tes 1, lint 14, peringatan kompilator 0); satu-satunya sisa adalah temuan SpotBugs di atas.

## [v1.0.58-batch1.0.13] - 2026-12-08
### Added
- #36 In-app updater: dialog "Mengecek pembaruan..." dan "Mengunduh..." kini punya tombol "Batal". Batal menghentikan cek/unduh, menutup dialog, dan menghapus APK parsial; progress yang tertinggal tidak memunculkan dialog lagi. Unduhan baru menunggu unduhan lama yang dibatalkan benar-benar berhenti (mencegah dua penulis ke berkas APK yang sama).
### Note
- Berkas: `UpdateScreen.kt` (ViewModel + dialog), `UpdateManager.kt` (`ensureActive()` di loop unduh; `CancellationException` dilempar ulang setelah hapus APK parsial), `strings.xml` (`update_cancel`). Dialog menutup seketika; permintaan jaringan yang sedang menunggu berhenti paling lambat saat timeout OkHttp (connect 15 dtk / read 20 dtk).
- NOT VERIFIED di CI (kompilasi, lintDebug, detekt, ArchUnit) dan di device. Harapan laporan berikutnya: lint tetap 14, peringatan kompilator 0.
- Terverifikasi sebelumnya: Batch 1.0.12 lolos CI (run 12: lint 14, semua alat exit 0, peringatan kompilator 0).

## [v1.0.58-batch1.0.12] - 2026-12-08
### Added
- #34 Drain Analyzer: menyalakan switch "Auto-Hibernate Terjadwal" kini membuka dialog "Aktifkan Auto-Hibernate?" ("Aktifkan" / "Batal") yang menjelaskan force stop tiap 30 menit pada app whitelist; penjadwalan baru dimulai setelah "Aktifkan". Mematikan switch tetap langsung. Hanya `DrainScreen.kt`; dialog tahan rotasi (`rememberSaveable`).
### Note
- NOT VERIFIED di CI (kompilasi, lintDebug, detekt, ArchUnit) dan di device. Harapan laporan berikutnya: lint tetap 14, peringatan kompilator 0.
- Terverifikasi sebelumnya: Batch 1.0.11 lolos CI (run 11: lint 14, semua alat exit 0, peringatan kompilator 0); release run #99 SUKSES, `assembleRelease` 141 dtk, cache HIT persis.

## [v1.0.58-batch1.0.11] - 2026-12-08
### Added
- #33 Tes Baterai (Stress Test): menekan Kembali (gestur/tombol sistem atau tombol "< Kembali") saat tes RUNNING kini membuka dialog "Keluar dari tes?" ("Lanjutkan Tes" / "Keluar"). Sebelumnya keluar langsung membatalkan tes tanpa pemberitahuan dan hasil sesi hilang. Hanya `StressTestScreen.kt`; wake lock tetap dilepas oleh efek yang sudah ada.
### Note
- NOT VERIFIED di CI (kompilasi, lintDebug, detekt, ArchUnit) dan di device. Harapan laporan berikutnya: lint tetap 14, peringatan kompilator 0.
- Terverifikasi sebelumnya: Batch 1.0.10 lolos CI (lint 17 -> 14, semua alat exit 0); release run #98 cache HIT persis, `assembleRelease` 142 dtk.

## [v1.0.58-batch1.0.10] - 2026-12-08
### Fixed
- Lint `ObsoleteSdkInt`: `res/mipmap-anydpi-v26/` dipindah ke `res/mipmap-anydpi/` (minSdk 29).
- Lint `MonochromeLauncherIcon`: `ic_launcher.xml` kini punya `<monochrome>` (memakai `ic_launcher_foreground`, bentuk satu warna) sehingga ikon tema (Android 13+) tampil.
- Lint `UnusedResources`: `ic_launcher_round.xml` dihapus (identik dengan `ic_launcher.xml`; manifest `roundIcon` sudah menunjuk `@mipmap/ic_launcher`).
### Note
- Manifest tidak diubah; 0 kode. NOT VERIFIED di CI dan di device. Harapan laporan berikutnya: lint 17 -> 14 (sisa disengaja: OldTargetApi, BatteryLife, 12 GradleDependency).
- Terverifikasi sebelumnya: Batch 1.0.9 lolos CI (lint 31 -> 17, peringatan kompilator 0, semua alat exit 0).

## [v1.0.58-batch1.0.9] - 2026-12-08
### Fixed
- 3 lint `AutoboxingStateCreation`: `AlarmActivity.ruleId` -> `mutableLongStateOf`; `DrainScreen.refreshTrigger` dan `StressTestScreen.remainingSec` -> `mutableIntStateOf` (tanpa boxing; delegasi `by` tetap).
- 9 lint `UnusedResources`: `colors.xml` (5 warna `pv_*`) dihapus; 4 string `tab_*` dihapus (tak ada referensi di source/res).
- 2 lint `TypographyEllipsis`: `update_checking_title` dan `update_downloading_title` memakai `&#8230;` (…) bukan `...`.
### Note
- NOT VERIFIED di CI (kompilasi, lintDebug, detekt) dan di device. Harapan laporan berikutnya: lint 31 -> 17.
- Hasil terverifikasi sebelumnya: Batch 1.0.8 lolos CI (peringatan kompilator 0, lint 31); release run #96 cache HIT persis 1375 MB, `assembleRelease` 117 dtk (dari 186 dtk di run dingin #95).
- Sisa: Batch 1.0.10 (ikon mipmap-anydpi + monochrome). Disengaja: BatteryLife, OldTargetApi, 12 GradleDependency.

## [v1.0.58-batch1.0.8] - 2026-12-08
### Fixed
- 2 peringatan kompilator Kotlin: `UpdateScreen.kt` `LinearProgressIndicator(progress = Float)` deprecated -> bentuk lambda `progress = { ... }` (material3 1.2.1); `RulesScreen.kt` `getParcelableExtra(String)` deprecated -> `IntentCompat.getParcelableExtra(intent, name, Uri::class.java)`.
- 4 lint `ObsoleteSdkInt` (minSdk 29): `AlarmPlayer.kt` (cek `LOLLIPOP`, `P`, `O` dihapus; cabang `vibrate` pra-O dibuang) dan `VoltCareApplication.kt` (guard `< O` + import `Build` dihapus).
### Note
- Perilaku tak berubah yang diharapkan; NOT VERIFIED di runner (kompilasi, lintDebug, detekt) dan di device. Harapan laporan CI berikutnya: peringatan kompilator 2 -> 0, lint 35 -> 31.
- Data run #95 (Batch 1.0.7 hijau, cache MISS pertama): `assembleRelease` 186 dtk, ±49 dtk di `lintVitalRelease`; kandidat hemat waktu berikutnya.
- Sisa warning lint (AutoboxingStateCreation, UnusedResources, TypographyEllipsis, ikon mipmap) dibagi ke Batch 1.0.9 dan 1.0.10 agar tiap batch <= 5 berkas.

## [v1.0.58-batch1.0.7] - 2026-12-08
### Fixed
- `release.yml`: job MERAH di run #94 walau APK + Release sukses. Penyebab (dari log job): `gradle-home-cache-cleanup: true` (Batch 1.0.6) membuat post-step `setup-gradle@v3` menjalankan Gradle 9.9.3 dengan init-script yang gagal (`Cannot get the value of write-only property 'removeUnusedEntriesOlderThan'`). Opsi dibuang.
- `release.yml`: cache Gradle TIDAK PERNAH jalan (klien cache lama `setup-gradle@v3`: restore `Cache service responded with 400`, simpan `Our services aren't available right now`). Kini `setup-gradle@v6` (hanya memasang Gradle 8.7, `cache-disabled: true`) + `actions/cache@v5` dengan kunci = hash berkas build; simpan di akhir job (setelah Release terbit), gerbang ≥200 MB, tidak disimpan bila HIT persis. Pola sama dengan `android-artifact.yml` yang sudah terbukti.
- `release.yml`: keluaran Gradle kembali tampil di log job (regresi 1.0.6: tee→perl→berkas). Perl kini filter yang meneruskan baris ke konsol.
- Semua warning log run #94: `setup-java` v4 deprecated, Node.js 20 deprecated (`checkout@v4`, `setup-java@v4`, `upload-artifact@v4`, `setup-gradle@v3`, `action-gh-release@v2`) → `checkout@v7`, `setup-java@v6`, `upload-artifact@v7`, `setup-gradle@v6`, `action-gh-release@v3`; semua warning gagal restore/simpan cache hilang bersama penggantian klien cache.
### Changed
- `build-timing.txt`: baris `Cache Gradle: HIT persis/HIT prefix/MISS/NOT VERIFIED`; metrik "unduhan dependensi" dibuang (tak andal: Gradle 8.7 tak mencetak baris `Download` di log default). `android-artifact.yml`: label baris `Download` ditandai tak andal.
### Note
- Koreksi Batch 1.0.6: klaim "cache release HIT" salah (cache release tak pernah ter-restore). Kode aplikasi tidak berubah (`versionName` tetap 1.0.58). NOT VERIFIED di runner (diuji lokal dengan `gradle` tiruan): seluruh perubahan ini sampai run berikutnya.
- Warning source lint/Kotlin (35 lint + 2 kompilator) ditunda ke Batch 1.0.8: ±12 berkas, melampaui batas 3–5 berkas batch ini.

## [v1.0.58-batch1.0.6] - 2026-12-08
### Changed
- `android-artifact.yml` (laporan CI): kunci cache Gradle kini `gradle-v1-android-artifact-<hash *.gradle.kts + gradle.properties>` (dihitung sekali di langkah `cache_key`), bukan per commit. Sebelumnya tiap push menyimpan ulang ~1,4 GB walau isi nyaris sama (1487 -> 1488 MB di run 5): ~8 dtk simpan per run dan kuota cache repo 10 GB terisi cepat sehingga cache `release.yml` berisiko tergusur. Kini HIT persis = simpan dilewati; entri baru hanya saat berkas build berubah; `restore-keys` prefix tetap memulihkan entri terbaru (run pertama: HIT prefix dari entri lama). Teks status cache di laporan disesuaikan.
- `release.yml`: `gradle-home-cache-cleanup: true` pada `setup-gradle@v3` (entri tak terpakai dibuang sebelum cache disimpan; hasil build tak berubah).
### Added
- `release.yml`: `build-timing.txt` memuat ukuran `~/.gradle/caches` saat build mulai, waktu sebelum task pertama, dan 8 task terlama (parser perl `task-gaps` yang sama dengan laporan CI; `tee -p | perl`, tanpa perl jalan polos). Perintah Gradle, argumen, dan exit code tidak berubah.
### Note
- Build cache dan configuration cache SENGAJA tidak dinyalakan: `GITHUB_RUN_NUMBER` masuk `versionCode`, `BuildConfig.CI_RUN_NUMBER`, dan dibaca `System.getenv` saat konfigurasi, sehingga input kompilasi/R8/konfigurasi berbeda tiap run (entri tak terpakai ulang, hanya menambah ukuran cache).
- Hasil run 5/#93 (Batch 1.0.5): `release.yml` `assembleRelease` SUKSES 179 dtk (jalan 51 task, dari-cache 0, unduhan 0); laporan CI semua alat LULUS.
- Kode aplikasi tidak berubah (`versionName` tetap 1.0.58). NOT VERIFIED di runner: kunci hash, cleanup, parser task terlama (diuji lokal dengan `gradle` tiruan) dan besar hemat waktu.

## [v1.0.58-batch1.0.5] - 2026-12-08
### Fixed
- `release.yml`: kegagalan Gradle kini terdeteksi. Langkah build sebelumnya `gradle ... | tee gradle-build.log` di shell default (`bash -e`, tanpa pipefail menurut dokumentasi GitHub) sehingga exit code langkah = exit code `tee` (0) → `steps.build.outcome` tak pernah `failure` → artifact `log_fail_*` dan langkah Abort tak pernah terpicu; job baru gagal di "Verify APK is signed". Kini `shell: bash` + exit code Gradle dibaca eksplisit (`${PIPESTATUS[0]}`) dan langkah `exit` dengan kode itu. `--stacktrace` ditambahkan (hanya menambah keluaran saat gagal).
### Added
- `release.yml`: artifact `VLT_waktu-build_run<N>` (waktu dinding Gradle, baris BUILD, hitungan task jalan/up-to-date/dari-cache, unduhan, task gagal + galat `e:`; selalu diunggah) dan ringkasan waktu di halaman run; artifact `VLT_apk_v<ver>_run<N>` (APK signed, diunggah sebelum Release, `continue-on-error`); `log_fail_<ver>_<run>` kini juga membawa `build-timing.txt`. Retensi 7 hari.
- `android-artifact.yml` (laporan CI): baris `release.yml: SUKSES/GAGAL/BELUM SELESAI/NOT VERIFIED` di RINGKASAN dan, bila job `release.yml` gagal, bagian `LOG GAGAL release.yml (KUTIPAN)` (anotasi `##[error]`, blok FAILURE Gradle, ekor keluaran Gradle tanpa stack frame) dari API log job; langkah gagal berdurasi <1 dtk kini tampil di daftar langkah.
### Note
- Kode aplikasi tidak berubah (`versionName` tetap 1.0.58).
- Hasil laporan CI run 4 (Batch 1.0.4): SpotBugs 2 -> 0, semua alat analisis LULUS. `release.yml` pada commit yang sama GAGAL; AKAR KEGAGALAN BUILD NOT VERIFIED (log tak pernah terunggah).
- NOT VERIFIED: perilaku langkah/artifact baru di runner GitHub (diuji lokal dengan `gradle`/`gh` tiruan saja).

## [v1.0.58-batch1.0.4] - 2026-12-08
### Changed
- `config/spotbugs/exclude.xml`: filter 2 titik SpotBugs terakhir (`NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` di `AlarmCheckReceiver.checkAndFire` dan `BatteryMonitorService.evaluateRules`), dibatasi Class+Method. Penyebab: `RuleDao.enabledOnce()` adalah `suspend` yang mengembalikan `List` non-null, diiterasi `forEach` inline (nomor baris laporan 338/489 di luar panjang berkas = kode hasil inline). Kode aplikasi tidak berubah.
### Note
- Hasil laporan CI run 3 (Batch 1.0.3): SpotBugs 6 -> 2 sesuai prediksi, kompilasi debug OK, detekt/ArchUnit/tes lulus. NOT VERIFIED: efek filter ini (SpotBugs harus 0) dan hasil `release.yml`. `versionName` tetap 1.0.58.

## [v1.0.58-batch1.0.3] - 2026-12-08
### Fixed
- `UsageStatsHelper.kt`: jendela waktu `hours * 60 * 60 * 1000L` -> `hours * 3_600_000L` di `topAppsByForegroundUsage` dan `rawForegroundMsByPackage` (perkalian Int lalu cast ke Long, SpotBugs `ICAST_INTEGER_MULTIPLY_CAST_TO_LONG`; hasil identik).
- `ShizukuManager.kt`: stdout/stderr shell dibaca dengan `Charsets.UTF_8` eksplisit (SpotBugs `DM_DEFAULT_ENCODING`; default Android sudah UTF-8, perilaku sama).
- `BatteryUtils.kt`: `classifyChargerSpeed` memakai `<= 1200`/`<= 2500` menggantikan `in 500..1200`/`in 1201..2500` setelah cabang `< 500` (batas bawah redundan, SpotBugs `UC_USELESS_CONDITION`; keluaran identik untuk semua Int).
### Note
- Hasil laporan CI run 2 (Batch 1.0.2): SpotBugs 195 -> 6, peringatan Kotlin 5 -> 2, kompilasi debug OK. NOT VERIFIED: run CI setelah perubahan ini dan hasil `release.yml`. `versionName` tetap 1.0.58 (tanpa perubahan perilaku yang terlihat).

## [v1.0.58-batch1.0.2] - 2026-12-08
### Fixed
- `VcTab.all` (`NavGraph.kt`) kini `by lazy`. Sebelumnya `listOf(Dashboard, ...)` dievaluasi di inisialisasi kelas `VcTab`; bila `VcTab.Dashboard` tersentuh lebih dulu dari `VcTab.all`, elemen pertama list = null (SpotBugs `IC_SUPERCLASS_USES_SUBCLASS_DURING_INITIALIZATION`). Selama ini aman hanya karena urutan komposisi Scaffold (bottomBar sebelum NavHost); perilaku normal tidak berubah.
- `UpdateManager.kt`: `optString("browser_download_url", null)` -> fallback `""` (peringatan kompilator "Nothing? vs String"; jalur "asset .apk tidak ada" tetap sama lewat `isNullOrBlank()`); hasil `mkdirs()`/`delete()` kini dibaca dan dicatat `Log.w` bila gagal (SpotBugs `RV_RETURN_VALUE_IGNORED_BAD_PRACTICE`); `canRequestInstallPackages()` tanpa cek `SDK_INT < O` (minSdk 29; lint `ObsoleteSdkInt`) + impor `Build` dibuang.
### Changed
- `NavGraph.kt`: ikon `TrendingDown`/`Rule` -> `Icons.AutoMirrored.Filled.*` (2 peringatan deprecated kompilator; tampilan LTR sama).
- `config/spotbugs/exclude.xml`: blok triase laporan CI run 1, tiap blok menyebut buktinya (parameter sintetis `$composer`/Continuation, kode hasil inline di luar panjang berkas, memoisasi Compose, `lateinit db`, `object AlarmPlayer`, fungsi @Composable PascalCase). Dibatasi per bentuk/kelas; target laporan 195 -> sekitar 17 temuan.
### Note
- NOT VERIFIED: belum ada run CI setelah perubahan ini (kompilasi `by lazy`/impor `automirrored`, tab bawah di device, alur update, efek filter SpotBugs). `versionName` tetap 1.0.58 (hardening internal, tanpa perubahan perilaku yang terlihat). Sisa temuan nyata tapi kecil ada di PROJECT_STATE.md (Housekeeping).

## [v1.0.58-batch1.0.1] - 2026-12-08
### Added
- Workflow laporan non-blocking `.github/workflows/android-artifact.yml` (adaptasi konfigurasi Sortify): detekt, `detektDebug` (typed), `lintDebug`, ArchUnit, SpotBugs, tes unit dalam invocation Gradle terpisah, dirakit jadi satu berkas `laporan-untuk-claude.txt` (artifact `VLT_laporan-untuk-claude_run<N>`, retensi 7 hari). Berjalan paralel dengan `release.yml`; tidak memengaruhi APK/Release. Hasil yang tak terbentuk dicatat `NOT VERIFIED`, bukan lulus.
- `config/detekt/detekt.yml` + `detekt-typed.yml` (mode whitelist, plugin detekt 1.23.6), `config/spotbugs/spotbugs.gradle.kts` (JavaExec CLI SpotBugs 4.8.6, hanya dimuat dengan `-Pvoltcare.spotbugs=true`) + `exclude.xml` (hanya baseline noise Kotlin/Compose; triase per-temuan Sortify tidak dibawa).
- `ArchitectureTest.kt` (ArchUnit 1.3.0, report-only): 10 aturan batas lapisan (data/util/ui/service/receiver), larangan DAO/AppDatabase langsung dari layar Compose, lokasi `@Entity`/`@Dao` (selaras aturan keep R8), larangan `GlobalScope`/`AsyncTask`.
### Changed
- `app/build.gradle.kts` (edit parsial): plugin detekt 1.23.6, dependensi `testImplementation` ArchUnit, `lint { ignoreTestSources = true }`, blok konfigurasi detekt, pemuatan skrip SpotBugs bersyarat. Kode aplikasi tidak berubah (`versionName` tetap 1.0.58).
- `release.yml` (edit parsial): retensi artifact `log_fail_*` 14 -> 7 hari; secret keystore membaca nama lama `ANDROID_*` dahulu, lalu nama BOX B (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEYALIAS`/`KEY_ALIAS`, `KEY_PASSWORD`) sebagai cadangan.
### Note
- NOT VERIFIED: belum ada run CI setelah perubahan ini. Plugin detekt ikut di-resolve build rilis (rollback: hapus baris plugin + blok detekt). Perilaku device tidak tersentuh (0 berkas kode UI/service/receiver/data diubah).

## [v1.0.58-batch1.0.0] - 2026-12-08
### Changed
- Docs-only (0 perubahan kode, `versionName` tetap 1.0.58): `PROJECT_STATE.md` direstrukturisasi jadi live state ringkas (identitas, konvensi, risiko terbuka, antrian, satu `[RESUME POINT]`); riwayat Batch 1-95 dipindah verbatim ke `docs/archive/PROJECT_STATE_Batch1-95.md`. `FILE_MANIFEST.txt` disinkronkan dengan struktur nyata (sebelumnya basi sejak Batch 22). Penomoran Batch pipeline v1.0 mulai 1.0.0.

## [v1.0.58-batch95] - 2026-09-01
### Fixed
- Layar "Akses ke Mode" (Do Not Disturb access) terus muncul tiap buka app di sebagian ROM (Transsion XOS) yang tidak menampilkan VoltCare di daftarnya sama sekali (app pihak ketiga tidak bisa muncul di layar itu, gap OEM). Prompt sekarang HANYA sekali (pola sama prompt Autostart), tidak nag terus-menerus di device yang kena gap ini.

## [v1.0.57-batch94] - 2026-09-01
### Added
- Pending Queue #45: `MainActivity` sekarang prompt otomatis izin `USE_FULL_SCREEN_INTENT` (API 34+, `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`) kalau belum granted - menutup gap yang dicatat di Batch 93. Fallback ke notifikasi biasa (Batch 93) tetap berlaku sebagai jaring pengaman kalau user tolak/cabut izin manual.

## [v1.0.56-batch93] - 2026-09-01
### Added
- Pending Queue #43: notifikasi alert rule ALARM sekarang bisa membuka layar penuh dedicated "Alarm Berbunyi!" (`AlarmActivity` baru) di atas lockscreen via `setFullScreenIntent()`, persis pola app Jam/Alarm bawaan Android - tidak lagi cuma notifikasi bar biasa. Device TIDAK ikut ke-unlock; tombol "Matikan Alarm" menghentikan suara/getar + notifikasi sama seperti tombol aksi notifikasi yang sudah ada.
### Note
- API 34+ (Android 14): izin `USE_FULL_SCREEN_INTENT` bisa dicabut user manual - sudah fail-safe (fallback ke notifikasi biasa), prompt otomatis minta izin ini belum ada, masuk Pending Queue #45.

## [v1.0.55-batch92] - 2026-08-31
### Added
- Pending Queue #44: `MainActivity` sekarang prompt otomatis izin "Do Not Disturb access" (`ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS`) kalau belum granted - melengkapi DND bypass channel ALARM dari Batch 91 (sebelumnya harus grant manual sendiri).

## [v1.0.54-batch91] - 2026-08-31
### Added
- Pending Queue #42: notifikasi alert dipecah jadi 2 channel - `battery_alert_alarm` (rule ALARM, DND bypass + suara channel disuppress karena AlarmPlayer handle sendiri) dan `battery_alert_notify` (rule NOTIFY, default sound, tanpa bypass). Channel gabungan lama dihapus.
### Note
- DND bypass baru berefek setelah user grant izin "Do Not Disturb access" manual di Settings - prompt otomatis belum ada, masuk Pending Queue #44.

## [v1.0.53-batch90] - 2026-08-31
### Added
- Proaktif (permintaan user, konfigurasi umum app alarm/charger-trigger): `AlarmPlayer` sekarang menaikkan stream volume ALARM device ke batas minimum audible kalau kebetulan 0/mute saat alarm dipicu (gotcha paling umum "alarm gak bunyi" di app sejenis). Notifikasi alert kini pakai `NotificationCompat.CATEGORY_ALARM` (rule ALARM) / `CATEGORY_REMINDER` (rule NOTIFY) - kategori standar OS.
### Deferred (lihat PROJECT_STATE.md Batch 90 - Pending Queue #42/#43)
- DND bypass & pemisahan channel notifikasi ALARM/NOTIFY (butuh channel ID baru + izin manual user).
- Full-screen intent ala alarm clock (butuh Activity dedicated baru, fitur besar bukan hardening kecil).

## [v1.0.52-batch89] - 2026-08-31
### Fixed
- Tombol "Matikan Alarm" bisa salah sasaran: `AlarmPlayer` singleton global TIDAK tahu rule mana pemilik suara aktif + `play()`/`stop()` tidak thread-safe (race bisa bikin `Ringtone` orphan tak bisa distop). Sekarang `play()`/`stop()` `@Synchronized` + melacak `activeRuleId`, `stop(ruleId)` cuma mematikan suara kalau memang milik rule itu.
- Rule baru/diedit yang kondisinya sudah terpenuhi saat itu juga (mis. threshold PERCENT_BELOW 67% sedangkan baterai sudah di bawah itu) tidak langsung bunyi, harus tunggu siklus 60 detik berikutnya atau tutup-buka app. Sekarang `BatteryMonitorService` pasang Room `InvalidationTracker` di tabel `smart_rule` - perubahan rule langsung memicu evaluasi saat itu juga.

## [v1.0.51-batch88] - 2026-08-31
### Fixed
- Notifikasi alert rule ALARM kini `setOngoing(true)` (tidak bisa di-swipe) menggantikan `setAutoCancel(true)` - swipe notifikasi secara arsitektur tidak pernah bisa menghentikan AlarmPlayer (tidak ada deleteIntent terhubung), tapi perubahan ini menutup kemungkinan jari tidak sengaja kena tombol "Matikan Alarm" saat mencoba menggeser. Rule NOTIFY tidak berubah (tetap swipeable). Kemungkinan penyebab lain: `alarmLoop` default OFF (main 1x lalu berhenti sendiri) - aktifkan toggle "Ulangi terus sampai dimatikan manual" kalau ingin alarm bunyi terus sampai ditekan manual.

## [v1.0.50-batch87] - 2026-08-31
### Fixed
- Root cause TERSISA dari "alarm masih gak ke-trigger saat app dikill" (setelah Batch 71-86 menutup semua celah proses/playback/notifikasi): `AlarmCheckReceiver.schedule()` pindah dari `setExactAndAllowWhileIdle()` ke `AlarmManager.setAlarmClock()` - satu-satunya jenis alarm Android yang dijamin resmi TIDAK PERNAH dibatch/ditunda oleh Doze/App Standby/battery optimization. Trade-off jujur: ikon kecil alarm-clock akan tampil permanen di status bar selama safety net aktif (efek samping resmi jenis alarm ini, bukan bug).

## [v1.0.49-batch86] - 2026-08-30
### Fixed
- Root cause ringtone alarm mati saat app dikill (notifikasi tetap nyantol): `AlarmCheckReceiver` memutar `AlarmPlayer` langsung di proses BroadcastReceiver ephemeral-nya sendiri (bisa direclaim OS sebelum foreground service sempat aman). Sekarang playback didelegasikan ke `BatteryMonitorService` via `ACTION_FIRE_ALARM` (pola sama dgn `ACTION_DISMISS_ALARM`) - proses dijamin sudah foreground service begitu dieksekusi.

## [v1.0.48-batch85] - 2026-08-30
### Fixed
- Audit menyeluruh pola "persistent" (grep semua titik notifikasi/service persisten): `BatteryMonitorService.monitorLoop()` ternyata TANPA fail-safe, kontras dgn seluruh codebase lain - 1 kegagalan sesaat (DB lock/storage penuh/bug OEM) bisa menjatuhkan proses & notifikasi persisten via default uncaught handler. Sekarang dibungkus try-catch, 1 siklus gagal di-skip, service tetap hidup.
### Docs
- Titik lain (onTaskRemoved, updateNotification, AlarmCheckReceiver, HibernateWorker, dst) diperiksa ulang - sudah fail-safe, tidak ada gap tambahan. Detail lengkap: `PROJECT_STATE.md` Batch 85.

## [v1.0.47-batch84] - 2026-08-30
### Fixed
- Notifikasi bar monitoring persisten ("Memantau baterai...") kini ikut kebal saat proses app dikill total: `AlarmCheckReceiver.kt` (safety net independen-proses, fire tiap ~60 detik) sekarang juga "ping" `BatteryMonitorService` via `startForegroundService()` - no-op kalau service masih hidup, restart otomatis (notifikasi pulih) kalau ternyata sudah mati, tanpa perlu user buka app manual.

## [v1.0.46-batch83] - 2026-08-30
### Fixed
- Root cause reminder notifikasi (tab Aturan) tidak trigger setelah app dikill: `AlarmCheckReceiver.kt` (safety net independen-proses) diam-diam skip total rule beraksi "Notifikasi saja" (NOTIFY), hanya rule ALARM yang pernah dievaluasi. Sekarang semua rule aktif dievaluasi & notifikasi selalu diposting saat kondisi terpenuhi.
### Changed
- Rombak tab Riwayat: grafik dapat label sumbu-X/Y + gridline (Pending Queue #35 resolved), rentang Y dinamis (bukan 0-100 tetap - dulu bikin grafik Health% terlihat rata kosong), agregasi adaptif per jam/hari, kartu ringkasan direword ke bahasa awam + status berwarna, insight kalimat polos, label rentang data mengikuti data riil (bukan "30 hari" statis).

## [v1.0.45-batch82] - 2026-08-21
### Added
- Restyle iOS/Cupertino tahap 1/N (fondasi): `Color.kt` diganti ke token Apple HIG System Colors (nama variabel lama dipertahankan, cuma nilai hex diperbarui). `Theme.kt`: ColorScheme M3 lengkap (semua "on*" eksplisit) + `VcShapes` (sudut membulat generous ala Cupertino, efek otomatis ke Card/Dialog/TextField semua layar).
### Fixed
- Pending Queue #32 (HIGH, `UX_AUDIT.md` Batch 80): kontras onPrimary/onSecondary/onError gagal WCAG AA (~2.1:1, teks putih M3 default) - diganti teks gelap (`VcOnAccent`), diverifikasi matematis lolos AA (5.2-9.1:1) di semua 6 kombinasi warna x mode.

## [v1.0.44-batch81] - 2026-08-21
### Fixed
- Pending Queue #31 (HIGH, dari `UX_AUDIT.md` Batch 80): label lingkaran day-picker `RulesScreen.kt` (`M/S/S/R/K/J/S`) - 3 huruf "S" (Senin/Selasa/Sabtu) tak terbedakan. Diganti 2 huruf unik: `Mi/Sn/Sl/Rb/Km/Jm/Sb` + `labelSmall` biar tetap muat rapi di lingkaran 32dp.

## [v1.0.43-batch80] - 2026-08-21
### Docs
- Audit UX mendalam 100% (audit-only, 0 kode diubah). Temuan lengkap: `UX_AUDIT.md` (baru). 2 HIGH, 3 MEDIUM, 3 LOW — semua masuk Pending Queue #31-#37.

## [v1.0.42-batch79] - 2026-08-21
### Fixed
- Docs-only: `FEATURE_PARITY_GOALS.md` desync lagi — item #3 "estimasi sisa waktu pakai" masih ❌ padahal sudah ✅ selesai sejak Batch 43. Tidak ada perubahan kode/APK.

## [v1.0.41-batch78] - 2026-08-21
### Fixed
- Pending Queue #27 (lama, akhirnya diverifikasi & RESOLVED): `RulesViewModel.saveRule()` hardcode `isEnabled = true` - rule yang di-nonaktifin manual via Switch list ke-reset AKTIF lagi tiap kali di-edit & tekan Simpan. Fix: param baru `existingEnabled` dikirim dari `editingRule?.isEnabled` di call-site.

## [v1.0.40-batch77] - 2026-08-21
### Added
- Row "Hari Aktif" kini nampilin ringkasan teks di bawah circle toggle: "Aktif setiap hari" / "Aktif: Senin, Selasa, ..." / warning merah kalau 0 hari dipilih (bakal auto-fallback ke semua hari saat disimpan). Sebelumnya circle doang tanpa feedback teks, user gak yakin status tersimpan.

## [v1.0.39-batch76] - 2026-08-21
### Fixed
- Regresi Batch 75 belum tuntas (screenshot user): Switch di row "Ulangi terus..." masih overflow lewat border kanan dialog krn Text row itu gak punya `weight(1f)` (diukur lebar penuh duluan saat wrap 2 baris, dorong Switch keluar). Fix: `weight(1f)` di Text + `fillMaxWidth()` defensif di TextButton "Nada Alarm" & Column pembungkus.

## [v1.0.38-batch75] - 2026-08-21
### Fixed
- Dialog `RuleFormDialog` (tab Aturan) overflow/truncation di layar pendek sejak konten nambah panjang (activeDays, Batch 74) - `Column` body gak scroll, tabrakan sama tombol Simpan/Batal & row Hari Aktif kepotong (screenshot user). Fix: `verticalScroll` + `heightIn(max=480.dp)`.

## [v1.0.37-batch74] - 2026-08-21
### Added
- Pending Queue #30 tuntas: wiring `activeDays` end-to-end. UI toggle 7 lingkaran hari (M/S/S/R/K/J/S, mirip Google Clock) di `RuleFormDialog`, `RulesViewModel.saveRule()` param baru, `AlarmCheckReceiver.kt` (safety net) tambah cek hari sama persis dgn `BatteryMonitorService.checkRule()` - konsisten, tidak ada window inkonsistensi.

## [v1.0.36-batch73] - 2026-08-21
### Added
- Jadwal hari aktif rule mirip Google Clock (core engine): `RuleEntity.kt` +kolom `activeDays` (Migration 3->4, non-destruktif, default semua hari). `BatteryMonitorService.kt` `checkRule()` skip hari tidak aktif. Belum diwiring ke UI/safety net (default = perilaku lama tidak berubah). Lihat `PROJECT_STATE.md` Batch 73.
### Queued
- #30: UI toggle 7 hari di `RuleFormDialog` + `RulesViewModel.saveRule()` + `AlarmCheckReceiver.kt` (safety net) - wajib tuntas sekaligus.

## [v1.0.35-batch72] - 2026-08-21
### Added
- Prompt eksplisit izin exact alarm (Pending Queue #29): `MainActivity.kt` `requestExactAlarmPermission()` buka `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM` kalau belum granted. Re-prompt tiap launch (bukan sekali saja) - jaga kalau user cabut izin manual. Lihat `PROJECT_STATE.md` Batch 72.

## [v1.0.34-batch71] - 2026-08-21
### Added
- Safety net independen proses: `AlarmCheckReceiver.kt` (baru) dipicu `AlarmManager.setExactAndAllowWhileIdle()`, tidak bergantung service tetap hidup. Wiring `BatteryMonitorService.kt` + permission/registrasi `AndroidManifest.xml`. Lihat `PROJECT_STATE.md` Batch 71.
### Queued
- #29: prompt eksplisit izin `SCHEDULE_EXACT_ALARM` (skrng silent fallback ke inexact).

## [v1.0.33-batch70] - 2026-08-21
### Fixed
- Suara alarm terpotong walau notifikasi tetap tampil: `AlarmPlayer.kt` tidak pernah acquire wake lock, CPU suspend saat Doze/layar mati memotong playback. Tambah `PARTIAL_WAKE_LOCK` (timeout 5 menit) di `play()`/`stop()`. Lihat `PROJECT_STATE.md` Batch 70.

## [v1.0.32-batch69] - 2026-08-21
### Fixed
- Force-stop masih terjadi setelah battery optimization exemption: gap OEM Autostart Manager (di luar API standar Android). `AutostartHelper.kt` (baru) + `MainActivity.kt` `promptAutostartIfNeeded()` (sekali, via SharedPreferences flag). Limitasi jujur: ComponentName OEM bisa berubah/tidak akurat 100%, fallback ke App Details settings. Lihat `PROJECT_STATE.md` Batch 69.

## [v1.0.31-batch68] - 2026-08-21
### Fixed
- Klaim force-stop Batch 64 tidak lengkap: `MainActivity.kt` +`requestIgnoreBatteryOptimization()` (exemption OEM battery manager via `Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`), `AndroidManifest.xml` +permission. Limitasi: OEM Autostart Manager tetap butuh aktivasi manual user, tidak ada API publik. Lihat `PROJECT_STATE.md` Batch 68.

## [v1.0.30-batch67] - 2026-08-21
### Added
- Wiring alarm loop end-to-end (Pending Queue #28): Switch "Ulangi terus sampai dimatikan manual" di `RuleFormDialog` (`RulesScreen.kt`), `RulesViewModel.saveRule()` +param `alarmLoop`, `BatteryMonitorService.fireAlert()` teruskan ke `AlarmPlayer.play()`. Lihat `PROJECT_STATE.md` Batch 67.

## [v1.0.29-batch66] - 2026-08-21
### Added
- **Opsi Loop Alarm (core engine)**: `RuleEntity.kt` +kolom `alarmLoop` (Migration 2->3, non-destruktif). `AlarmPlayer.kt` `play()` +param `loop` - nada+getar diulang terus sampai `stop()` dipanggil manual. Belum diwiring ke form Aturan/service (default false, perilaku existing tidak berubah).

## [v1.0.28-batch65] - 2026-08-21
### Fixed
- Konfirmasi: "alarm loop/reset sebelum lagu kelar saat charging" = root cause #2 yang sudah selesai di Batch 64 (edge-triggered firing). Tidak ada kode baru.
### Changed
- **Revisi rule versioning**: `versionCode` di `app/build.gradle.kts` kini auto dari `GITHUB_RUN_NUMBER` (tidak manual lagi). `versionName` bump hanya saat ada perubahan nyata yg di-present ke user.
### Process
- Mulai batch ini, tiap `present_files` ZIP WAJIB disertai `versionName` + daftar fitur/fix yg di-present di balasan chat.

## [v1.0.27-batch64] - 2026-08-21
### Fixed
- **Alarm Reliability (3 root cause sekaligus, terverifikasi source)**: (1) service mati saat app di-swipe dari Recents -> `onTaskRemoved()` restart + manifest `stopWithTask="false"`; (2) alarm looping selama charger belum dicopot -> `checkRule()` kini edge-triggered (`firedRuleIds`, fire 1x per episode, re-arm otomatis saat kondisi reset); (3) tidak ada cara batalkan alarm -> tombol notifikasi "Matikan Alarm" (`ACTION_DISMISS_ALARM`) stop suara/getar saat itu juga.
### Note
- Beberapa OEM (Xiaomi/Oppo/Vivo/Samsung) tetap bisa membunuh background service via battery manager sendiri di luar kendali kode - perlu izin "Autostart" manual dari user di device tsb.

## [v1.0.26-batch63] - 2026-08-21
### Fixed
- **Root cause "alarm gak ke-trigger"**: default `requireCharging` di form Aturan selalu `true` termasuk utk kondisi "Persen di bawah" (baterai lemah) - kombinasi "lemah SAAT charging" nyaris mustahil terpenuhi. Default kini kontekstual (`PERCENT_BELOW`->false) + peringatan amber inline saat kombinasi kontradiktif. Audit eksternal (klaim Handler/BroadcastReceiver/AlarmManager) ditolak - tidak cocok arsitektur nyata (Service+coroutine).
### Note
- Aturan lama dgn kombinasi jebakan ini TIDAK auto-migrasi - buka Edit manual & matikan switch "Hanya saat charging" kalau perlu.

## [v1.0.25-batch62] - 2026-08-20
### Fixed
- Docs-only: `FEATURE_PARITY_GOALS.md` desync — item #9 "Hemat daya otomatis" masih ditandai ❌ padahal sudah ✅ selesai sejak Batch 44 (Auto-Hibernate Terjadwal). Tidak ada perubahan kode/APK.

## [v1.0.24-batch61] - 2026-08-20
### Fixed
- Tombol nada alarm cuma nampilin "Custom terpilih ✓" generik, judul sound asli gak kebaca. Sekarang `RuleFormDialog` resolve judul via `RingtoneManager.getRingtone(context, uri).getTitle(context)` (LaunchedEffect, fallback "Custom" kalau gagal resolve). Lihat `PROJECT_STATE.md` Batch 61.

## [v1.0.23-batch60] - 2026-08-20
### Added
- UI pilih nada alarm custom (Pending Queue #26): tombol di `RuleFormDialog` (`RulesScreen.kt`) buka `RingtoneManager.ACTION_RINGTONE_PICKER`, tersimpan via `RulesViewModel.saveRule()` ke `RuleEntity.alarmSoundUri`. Lihat `PROJECT_STATE.md` Batch 60.
### Queued
- Bug `isEnabled` ke-reset `true` saat edit rule — Pending Queue #27.

## [v1.0.23-batch59] - 2026-08-20
### Fixed
- Alarm tidak bunyi saat threshold rule tercapai: wiring `AlarmPlayer.play()` ke `BatteryMonitorService.fireAlert()` (sebelumnya cuma posting notifikasi pasif). Lihat `PROJECT_STATE.md` Batch 59.

## [v1.0.23-batch58] - 2026-08-20
### Added
- **Custom Alarm (core engine)**: `RuleEntity.kt` +kolom `alarmSoundUri` (nullable, DB Migration 1->2 non-destruktif di `AppDatabase.kt`). `AlarmPlayer.kt` (baru) - putar nada alarm custom/default sistem + getar, fail-safe. Belum diwiring ke `BatteryMonitorService`/UI Aturan.
### Queued
- Wiring `AlarmPlayer` ke aksi ALARM di service pemantau, tombol pilih nada custom di form Aturan — Pending Queue #25-26 di `PROJECT_STATE.md`.

## [v1.0.22-batch57] - 2026-08-20
### Fixed
- 3 bug P0 dari audit UX eksternal (diverifikasi manual thd source code dulu, bukan trust dokumen): (1) `DashboardScreen.kt` tidak scrollable -> tambah `verticalScroll`; (2) `RulesScreen.kt` pola Column+nested-LazyColumn sama persis dgn bug `DrainScreen.kt` -> diflatkan jadi 1 LazyColumn (tanpa import `item` yang salah, pelajaran dari Batch 56); (3) `StressTestScreen.kt` WakeLock diambil sejak layar dibuka (bukan saat tes mulai) -> dipindah ke `LaunchedEffect(testState==RUNNING)`.
### Rejected
- Item P1 audit (copy/tooltip/onboarding) sengaja tidak dikerjakan - bukan bug terverifikasi, di luar scope "debugging" yang diminta user. Dicatat sbg Pending Queue #21-25 (opsional, perlu diminta eksplisit).

## [v1.0.21-batch56] - 2026-08-20
### Fixed
- **Regresi Batch 55**: build CI gagal (`compileReleaseKotlin FAILED: Unresolved reference: item`) krn import `androidx.compose.foundation.lazy.item` yang tidak valid (`item{}` itu member function `LazyListScope`, bukan top-level import spt `items`). Baris import salah dihapus dari `DrainScreen.kt`. Ditemukan dari log GitHub Actions yang di-upload user (guard Batch 4 mencegah APK rusak ke-publish, sesuai desain).

## [v1.0.20-batch55] - 2026-08-20
### Fixed
- Drain Analyzer "kurang fleksibel dan scrollable" (laporan user via screenshot): `DrainScreen.kt` sebelumnya `Column` non-scroll berisi `LazyColumn` bersarang tanpa weight, konten bisa ke-clip di bawah tanpa cara scroll (makin mungkin sejak toggle "Semua App" Batch 54 bisa nampilin sampai 50 app). Diganti jadi SATU `LazyColumn` datar (`item{}` untuk header/card, `items(apps){}` untuk daftar) — pola idiomatic Compose, seluruh layar sekarang scroll normal.

## [v1.0.19-batch54] - 2026-08-20
### Added
- Mode "Tampilkan Semua App" di Drain Analyzer (permintaan user): toggle baru menampilkan SEMUA app dgn data mAh riil dari dumpsys, tidak dibatasi top-15 waktu pemakaian. `UsageStatsHelper.fullDrainAppList()` + `rawForegroundMsByPackage()` (baru), `DrainScreen.kt` dapat Card toggle + gating izin disesuaikan.

## [v1.0.18-batch53] - 2026-08-20
### Confirmed
- Pending #19 ditutup 100%: screenshot device nyata (Shizuku aktif) konfirmasi kolom mAh riil tampil benar di Drain Analyzer, UI tidak freeze, hint teks sesuai.

## [v1.0.17-batch52] - 2026-08-20
### Added
- **Pending #19 SELESAI (2/2)**: wiring `BatteryStatsParser` + `ShizukuManager` ke Drain Analyzer. `UsageStatsHelper.AppUsageInfo` dapat field `mahEstimate` (nullable), fungsi baru `fetchDrainMahByPackage()` (exec dumpsys via Shizuku + parse + resolve UID->package) & `mergeDrainData()` (gabung ke daftar existing, re-sort).
### Changed
- `DrainScreen.kt`: fetch data mAh riil dibungkus `withContext(Dispatchers.IO)` (shell exec blocking), tampilkan baris mAh riil per app + hint teks dinamis (real data vs proxy).

## [v1.0.16-batch51] - 2026-08-20
### Fixed
- **Bug baris tergabung `BatteryStatsParser.kt`** (Pending #19, 1.9/2): capture dumpsys panjang nyata dari user (13 app UID + 5 sistem) ungkap parser lama cuma nangkep 1/18 baris UID krn banyak baris konseptual dumpsys tergabung jadi 1 baris fisik & regex pakai anchor `^` ketat. Fix: `(?:^|\s)` boundary-aware + `findAll` (bukan `find` tunggal). Hasil setelah fix: 13 app + 5 sistem = 18 total, cocok 100% manual-count. Parser sekarang confidence 96%, tervalidasi penuh dari data nyata.
### Changed
- Bump versi `1.0.15` -> `1.0.16` (`versionCode` 16->17) sesuai RULE WAJIB Batch 37.

## [v1.0.15-batch50] - 2026-08-20
### Fixed
- **Bug casing regex `BatteryStatsParser.kt`** (Pending #19, 1.5/2): ditemukan dari validasi output `adb shell dumpsys batterystats` NYATA yang ditempel user — device pakai `"UID"` (kapital semua), regex Batch 49 cuma cocok `"Uid"` (case-sensitive) -> selalu return list kosong. Fix: `RegexOption.IGNORE_CASE`. Bagian `u0aXX` (UID aplikasi) masih belum tervalidasi data nyata — wiring UI masih ditahan.
### Changed
- Bump versi `1.0.14` -> `1.0.15` (`versionCode` 15->16) sesuai RULE WAJIB Batch 37.

## [v1.0.14-batch49] - 2026-08-20
### Added
- **`BatteryStatsParser.kt`** (Pending #19, langkah 1/2): parser murni utk section "Estimated power use (mAh):" dari `dumpsys batterystats`. Belum di-wiring ke UI — lihat catatan confidence 85% di `PROJECT_STATE.md`, WAJIB verifikasi output dumpsys nyata sebelum langkah 2/2 (wiring).
### Changed
- Bump versi `1.0.13` -> `1.0.14` (`versionCode` 14->15) sesuai RULE WAJIB Batch 37.

## [v1.0.13-batch48] - 2026-08-20
### Added
- **Shortcut "Pengaturan App" di Drain Analyzer** (Pending #13): tombol baru per-app buka dialog App Info bawaan Android (`UsageStatsHelper.openAppDetailsSettings`) — best-effort, user set battery restriction/manage-background manual sendiri (tidak ada API generik non-root utk cegah auto-launch otomatis). Tampil utk semua app (beda dgn Force Stop yg tetap digate 4 package sistem kritis).
### Changed
- Layout `DrainAppRow` (Drain Analyzer): dari 1 baris datar jadi 2 baris (info+checkbox di atas, tombol aksi di bawah) supaya tombol baru tidak sesak.
- Bump versi `1.0.12` -> `1.0.13` (`versionCode` 13->14) sesuai RULE WAJIB Batch 37.

## [v1.0.12-batch47] - 2026-08-20
### Removed
- **4 file dokumentasi orphan project lain "PromptVault"** (manifest desync, terdeteksi saat audit awal sesi): `ROADMAP.md`, `TROUBLESHOOTING.md`, `MAINTENANCE.md`, `scripts/preflight_check.sh` — bukan milik VoltCare, 0 referensi silang, tidak tercatat `FILE_MANIFEST.txt`, tidak dipanggil `release.yml`. Izin hapus dikonfirmasi eksplisit user. Pola sama dgn insiden Batch 25 (source `.kt` orphan), kali ini dokumentasi.
### Changed
- Bump versi `1.0.11` -> `1.0.12` (`versionCode` 12->13) sesuai RULE WAJIB Batch 37.

## [v1.0.11-batch46] - 2026-08-20
### Fixed
- **Tombol "Force Stop" tidak ada feedback** (lanjutan laporan user setelah Batch 45): `DrainScreen.kt` sekarang tampilkan Snackbar sukses/gagal (pola sama seperti `HistoryScreen.kt`) — sebelumnya return value `killBackgroundApp()` dibuang & list tidak pernah berubah visual (representasi historis, bukan proses live), jadi klik kelihatan "tidak ngefek".
### Changed
- Bump versi `1.0.10` -> `1.0.11` (`versionCode` 11->12) sesuai RULE WAJIB Batch 37.

## [v1.0.10-batch45] - 2026-08-20
### Fixed
- **Drain Analyzer: semua row tidak clickable di ROM OEM tertentu** (dilaporkan user via screenshot, device Transsion XOS) — gate `!app.isSystemApp` kelewat luas (nyembunyiin app OEM biasa spt Launcher/Jam yg ditandai `FLAG_SYSTEM`). Diganti blocklist eksplisit 4 package sistem kritis (`android`, `systemui`, `settings`, `phone`) — app lain (termasuk `FLAG_SYSTEM`) sekarang actionable (checkbox whitelist + Force Stop tampil).
### Changed
- Bump versi `1.0.9` -> `1.0.10` (`versionCode` 10->11) sesuai RULE WAJIB Batch 37.

## [v1.0.9-batch44] - 2026-08-20
### Added
- Pending #12: Auto-Hibernate Terjadwal — `HibernateWorker.kt` (baru, WorkManager pemakaian PERTAMA sejak dependency ditambahkan Batch 1) force-stop app whitelist tiap 30 menit. `DrainScreen.kt`: Switch master + checkbox whitelist per app (hanya app yang di-approve eksplisit user, bukan semua app).
### Changed
- Bump versi `1.0.8` -> `1.0.9` (`versionCode` 9->10) sesuai RULE WAJIB Batch 37.

## [v1.0.8-batch43] - 2026-08-20
### Added
- Pending #10: Estimasi sisa waktu pakai (discharge) di Dashboard — `DashboardViewModel` hitung drain rate rata-rata 24 jam terakhir dari `battery_log` existing (tanpa DB baru), tampil di kartu "Sisa Pakai" (reuse slot "Estimasi" existing, label dinamis sesuai status charging).
### Changed
- Bump versi `1.0.7` -> `1.0.8` (`versionCode` 8->9) sesuai RULE WAJIB Batch 37.

## [v1.0.7-batch42] - 2026-08-20
### Added
- Pending #11: Preset Cepat "Alarm Batas Charge" di tab Aturan — dialog 1-field (persen ambang) auto-create `RuleEntity(PERCENT_ABOVE, requireCharging=true, ALARM)` lewat `RulesViewModel.saveChargeLimitPreset()`, tanpa perlu isi form 5 field manual. Engine evaluasi & skema DB tidak berubah.
### Changed
- Bump versi `1.0.6` -> `1.0.7` (`versionCode` 7->8) sesuai RULE WAJIB Batch 37.

## [v1.0.6-batch41] - 2026-08-20
### Added
- Pending #20: `ShizukuManager.autoGrantUsageAccess()` — auto-grant Akses Penggunaan via `appops set <pkg> GET_USAGE_STATS allow` (Shizuku), diverifikasi ulang lewat `AppOpsManager` sebelum dianggap sukses. Tombol "Izinkan Otomatis via Shizuku" muncul di Drain Analyzer kalau Shizuku aktif — jalur manual buka Settings tetap ada sbg fallback.
### Changed
- Bump versi `1.0.5` -> `1.0.6` (`versionCode` 6->7) sesuai RULE WAJIB Batch 37.

## [v1.0.5-batch40] - 2026-08-20
### Fixed
- Body release GitHub cuma nampilin `**Full Changelog**: <link compare>` tanpa isi (root cause: `generate_release_notes: true` GitHub butuh alur PR+label, repo ini push langsung ke main) — diganti body custom dari `git log` (bullet list pesan commit riil sejak tag sebelumnya) via `body_path` di `release.yml`.
### Changed
- Bump versi `1.0.4` -> `1.0.5` (`versionCode` 5->6) sesuai RULE WAJIB Batch 37.

## [v1.0.4-batch39] - 2026-08-20
### Added
- Pending #18: `UsageStatsHelper.killBackgroundApp()` sekarang pakai `am force-stop <pkg>` via Shizuku (`ShizukuManager.execShellCommand()`) jika izin Shizuku aktif — jauh lebih kuat dari `killBackgroundProcesses` lama. Fallback otomatis ke jalur lama kalau Shizuku tidak aktif/gagal. Signature fungsi tidak berubah, `DrainScreen.kt` tidak perlu diedit.
### Changed
- Bump versi `1.0.3` -> `1.0.4` (`versionCode` 4->5) sesuai RULE WAJIB Batch 37.

## [v1.0.3-batch38] - 2026-08-20
### Fixed
- Pending #23: dialog "Update Tersedia" sekarang nampilin label `(build N)` di sebelah versi (`UpdateInfo.latestRunNumber` diteruskan dari `UpdateManager.kt` ke `UpdateScreen.kt`/`strings.xml`) — mencegah kebingungan user saat fallback run_number (Batch 36) trigger update walau `versionName` sama persis dgn yang terpasang.
### Changed
- Bump versi `1.0.2` -> `1.0.3` (`versionCode` 3->4) sesuai RULE WAJIB Batch 37.

## [v1.0.1-batch33] - 2026-08-19
### Fixed
- Pending #21: `checkForUpdate()` sekarang return sealed `UpdateCheckResult` (`UpToDate`/`Available`/`CheckFailed`) bukan `UpdateInfo?` — cek yang GAGAL (404/network) tidak lagi ditampilkan sebagai "Sudah Versi Terbaru" palsu, tapi masuk pesan error jelas. Kemungkinan besar penyebab awal: repo `VoltCare` belum punya Release sama sekali (cek Actions + secrets, lihat catatan Batch 33 di PROJECT_STATE.md).

## [v1.0.1] - 2026-08-19
### Changed
- Bump versi `1.0.0` → `1.0.1` (`versionCode` 1→2) di `app/build.gradle.kts`. Merangkum fix Batch 27-31 (insets, update-checker 404, icon overlap dashboard) jadi 1 rilis baru — sebelumnya Info Aplikasi Android masih nunjuk 1.0.0 meski sudah banyak fix numpuk.

## [v1.0.0-batch31] - 2026-08-19
### Fixed
- Icon shield (`ShizukuStatusAction`) numpuk sama judul "Dashboard": hapus `Scaffold` redundan di `DashboardScreen.kt` (sudah dibungkus Scaffold di `NavGraph.kt`, lolos audit Batch 27) + naikkan padding top overlay icon `8dp`→`64dp` di `NavGraph.kt`.

## [v1.0.0-batch30] - 2026-08-19
### Fixed
- **Bug kritis**: cek update selalu bilang "Sudah Versi Terbaru" meski sebenarnya gagal cek — `UpdateManager.kt` masih hardcode `GITHUB_REPO = "PowerVaultHealthPro"` (repo lama, 404 sejak rename Batch 28/29). Diganti ke `"VoltCare"`.

## [v1.0.0-batch29] - 2026-08-19
### Changed
- Rename folder lokal Termux `~/projects/PowerVaultHealthPro` → `~/projects/VoltCare` (permintaan eksplisit user). Semua skrip Termux ke depan pakai path baru. Tidak ada perubahan kode/source — murni operasi filesystem + update dokumentasi konvensi.

## [v1.0.0-batch28] - 2026-08-19
### Fixed
- Remote `origin` nyasar ke URL repo lama (`PowerVaultHealthPro`) yang sudah tidak ada / sudah di-rename user jadi `FDzaki-dev/VoltCare` → `remote: Repository not found` saat push. Perbaikan: `git remote set-url origin` ke URL baru (fix Termux, bukan perubahan kode). Update konvensi nama repo di `PROJECT_STATE.md`, Pending Queue #8 ditandai selesai.

## [v1.0.0-batch27] - 2026-08-19
### Fixed
- Edge-to-edge insets tidak konsisten lintas versi OS (< Android 14): `MainActivity.kt` +`enableEdgeToEdge()` sebelum `super.onCreate()`. Adaptasi dari `dokumentasi_insets_targetsdk34.md` (dokumen berbasis View/XML) ke Compose — sengaja TIDAK pasang `ViewCompat.setOnApplyWindowInsetsListener` manual (bisa bentrok listener internal `AndroidComposeView`), konsumsi insets diserahkan ke `Scaffold`+`NavigationBar` Material3 yang sudah edge-to-edge aware.

## [v1.0.0-batch26] - 2026-08-19
### Added
- **Shizuku UI Wiring** (lanjutan Batch 23): `ShizukuStatusAction.kt` (baru) - ikon status Shizuku (NotInstalled/NotRunning/PermissionDenied/Ready) + dialog + tombol "Minta Izin" di overlay Dashboard (`TopStart`). `strings.xml`: +11 string `shizuku_*`. `NavGraph.kt`: pasang `ShizukuStatusAction()`.
### Queued
- Force Stop nyata via Shizuku (Drain Analyzer), statistik drain per-app riil (`dumpsys batterystats`), auto-grant Usage Access — Pending Queue #18-20 di `PROJECT_STATE.md`.

## [v1.0.0-batch25] - 2026-08-19
### Removed
- `.github/workflows/build.yml` ("Build PromptVault APK", workflow sisa app lain, non-protected).
- 65 file source/test orphan `com/elprompter/promptvault/*` di module `:app` (0 referensi ke/dari VoltCare, penyebab `compileDebugKotlin` gagal & berisiko ikut gagalkan `release.yml`).

## [v1.0.0-batch24] - 2026-08-19
### Fixed
- Update checker (`UpdateManager.kt`) salah baca `tag_name` GitHub Release (`v{version}-{run_number}`) sehingga segmen versi terakhir gagal parse & dibuang → app selalu bilang "Sudah Versi Terbaru" meski rilis baru sudah live/compile hijau. Fix: strip suffix run_number sebelum compare versi.

## [v1.0.0-batch23] - 2026-08-19
### Added
- **Shizuku Core Integration (engine)**: `ShizukuManager.kt` (baru) - wrapper fail-safe (`hasPermission`, `requestPermission`, `execShellCommand` via `Shizuku.newProcess()` reflection, dll). `app/build.gradle.kts`: +2 dependency `dev.rikka.shizuku:api`/`:provider` 13.1.5. `AndroidManifest.xml`: +`<provider>` `ShizukuProvider`. Tanpa Shizuku aktif, semua fitur existing tetap 100% jalan seperti biasa (graceful fallback), belum diwiring ke UI/fitur manapun.
### Queued
- UI trigger izin, rewire Force Stop (Drain Analyzer) ke `am force-stop`, statistik drain per-app riil via `dumpsys batterystats`, auto-grant Usage Access — lihat Pending Queue #17-20 di `PROJECT_STATE.md`.

## [v1.0.0-batch22] - 2026-08-19
### Fixed
- **Build gagal** (regresi Batch 20, ditemukan via `log_fail` asli yang diupload user): `UpdateManager.kt:49` — Kotlin melarang `const val` bertipe nullable (`String?`). `private const val GITHUB_TOKEN: String? = null` -> `private val GITHUB_TOKEN: String? = null`. Fungsional identik, hanya bukan compile-time constant lagi.
### Changed
- `FILE_MANIFEST.txt` (Pending Queue #14): tambah 4 entri file baru Batch 18-21 (`FEATURE_PARITY_GOALS.md`, `file_paths.xml`, `UpdateManager.kt`, `UpdateScreen.kt`).

## [v1.0.0-batch21] - 2026-08-19
### Added
- **In-App Updater - UI Wiring (Pending Queue #15, selesai)**: `UpdateScreen.kt` (baru, self-contained) — `UpdateViewModel` + `UpdateCheckAction()` composable (tombol ikon + dialog cek/download progress/instal), dipasang di `NavGraph.kt` (TopEnd overlay Dashboard, tanpa edit `DashboardScreen.kt`). `strings.xml`: +13 string label dialog. Fitur "update langsung dari aplikasi" kini lengkap end-to-end (cek rilis GitHub -> download progress -> instal via FileProvider).

## [v1.0.0-batch20] - 2026-08-19
### Changed
- **In-App Updater: swap ke OkHttp/Okio literal** (permintaan user, benefit: API streaming lebih ringkas & robust): `UpdateManager.kt` ditulis ulang pakai `OkHttpClient` + `Okio BufferedSink` (`source.read(sink.buffer, 8192)` + `sink.emit()` per chunk) menggantikan `HttpURLConnection` manual. `app/build.gradle.kts`: +1 dependency `com.squareup.okhttp3:okhttp:4.12.0`. Signature publik `UpdateManager` tidak berubah — aman utk UI wiring Batch 21.

## [v1.0.0-batch19] - 2026-08-19
### Added
- **In-App Updater - Core Engine** (fitur "update langsung dari aplikasi", diminta user): `UpdateManager.kt` (baru) — cek rilis terbaru GitHub (`FDzaki-dev/PowerVaultHealthPro`), download APK streaming chunk-by-chunk ke disk (anti-freeze/anti-OOM, tanpa `readBytes()`), timeout connect 15s/read 20s, `followRedirects(true)`, trigger install via `FileProvider`. `file_paths.xml` (baru). `AndroidManifest.xml`: tambah `INTERNET`+`REQUEST_INSTALL_PACKAGES` permission + `<provider>` FileProvider.
### Queued
- UI trigger (tombol/progress/install flow) belum dikerjakan — engine masih standalone, akan diwiring di Batch 20 (lihat Pending Queue #15 di `PROJECT_STATE.md`).

## [v1.0.0-batch18] - 2026-08-19
### Added
- **`FEATURE_PARITY_GOALS.md`** (dokumentasi baru): matrix gap-analysis vs AccuBattery/GSam Battery Monitor/Greenify (sumber: 2 screenshot Google AI Overview diupload user). Hasil audit source code: 3 fitur Done, 3 Partial, 2 belum ada. 4 item Pending Queue baru (#10-#13) ditambahkan ke `PROJECT_STATE.md`.

## [v1.0.0-batch17] - 2026-08-19
### Fixed
- **Warning KSP Room hilang** (Pending Queue #7): `app/build.gradle.kts` tambah `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`. `AppDatabase.kt` (`exportSchema=true`, tidak diubah) sekarang benar-benar menulis JSON skema ke `app/schemas/` tiap build — dasar formal untuk `Migration` saat `version` naik.

## [v1.0.0-batch16] - 2026-08-19
### Added
- **Artifact `log_fail_<version>_<run-number>` otomatis** (Pending Queue #9, diminta user di Batch 15): `release.yml` — step `Build signed release APK` kini `continue-on-error` + rekam log ke `gradle-build.log` (`tee`), kalau gagal langsung upload sbg GitHub Actions artifact `log_fail_<version>_<run-number>` (retensi 14 hari) lalu abort job sebelum tahap Release. Ekstraksi versi dipindah ke step tersendiri lebih awal (`Extract version name`) supaya tetap tersedia walau build gagal.

## [v1.0.0-batch15] - 2026-08-19
### Fixed
- **Build gagal** (regresi Batch 14): `RulesScreen.kt` pakai `ExposedDropdownMenu` yang belum ada di material3 1.2.1 (baru di 1.3.0+) + 3 API experimental tanpa opt-in. Diganti `DropdownMenu` biasa + `@OptIn(ExperimentalMaterial3Api::class)`. Sumber: log GitHub Actions job `build-release` yang diupload user.
### Queued
- Fitur baru diminta user: artifact `log_fail_<version>_<run-number>` otomatis di `release.yml` saat compile gagal — masuk Pending Queue #9, dikerjakan batch terpisah.

## [v1.0.0-batch14] - 2026-08-19
### Added
- **Aturan Cerdas UI Editor** (Pending Queue #6, item terakhir dari roadmap Batch 1): `RulesViewModel.kt` (baru, CRUD ke `RuleEntity`/`RuleDao` apa adanya). `RulesScreen.kt` ditulis ulang: daftar aturan + toggle aktif + form tambah/edit (`AlertDialog`: nama, dropdown kondisi, nilai ambang, switch charging, dropdown aksi) + hapus dengan konfirmasi.

## [v1.0.0-batch13] - 2026-08-19
### Fixed
- **Symbol Unicode berisiko mojibake/tofu**: `DashboardScreen.kt`, `BatteryMonitorService.kt` (notifikasi persisten), `StressTestScreen.kt` — ellipsis/bullet/panah/em-dash/emoji-peringatan (`\u2026`,`\u2022`,`\u2190`,`\u2192`,`\u2014`,`\u26A0\uFE0F`) diganti ASCII polos (`...`,`-`,`<`,`->`,`-`,`[!]`). `\u00B0C` (derajat) dipertahankan (aman, Latin-1). Diverifikasi: 0 raw non-ASCII byte di seluruh source.

## [v1.0.0-batch12] - 2026-08-19
### Added
- **Tes Baterai / Stress Test** (Pending Queue #5): `StressTestScreen.kt` (baru, self-contained) — sesi tetap 10 menit, poll `BatteryUtils.readSnapshot()` tiap 1 detik, hasil drop% & laju drain %/menit. Wake lock `PARTIAL` terkontrol (timeout eksplisit 11 menit, selalu dilepas via `DisposableEffect`).
### Changed
- `AndroidManifest.xml`: tambah `WAKE_LOCK` (izin normal, untuk wake lock terkontrol di atas).
- `NavGraph.kt`: tambah route `stress_test` + FAB entry point di tab Dashboard (tanpa tab ke-5, tanpa edit `DashboardScreen.kt`).

## [v1.0.0-batch11] - 2026-08-19
### Added
- **Riwayat 30 Hari** (Pending Queue #4): `CsvExporter.kt` (export battery_log ke CSV via MediaStore), `HistoryViewModel.kt` (agregasi Health/Suhu/Cycle 30 hari). `HistoryScreen.kt` ditulis ulang: kartu ringkasan + 2 grafik garis (Compose Canvas native, tanpa dependency baru) + tombol Export CSV.

## [v1.0.0-batch10] - 2026-08-19
### Added
- **Drain Analyzer** (Pending Queue #3): `UsageStatsHelper.kt` (baca top app via `UsageStatsManager`, cek/buka izin Usage Access, force-stop best-effort via `killBackgroundProcesses`). `DrainScreen.kt` ditulis ulang dari scaffold jadi fungsional (permission-gate + daftar app + tombol Force Stop).
### Changed
- `AndroidManifest.xml`: tambah `KILL_BACKGROUND_PROCESSES` (izin normal, diperlukan fitur Force Stop).
### Note
- Data drain per-app (mAh saat layar mati) tidak tersedia di API publik non-root; fitur ini pakai proxy waktu pemakaian foreground 24 jam, didokumentasikan transparan di UI & kode.

## [v1.0.0-batch9] - 2026-08-19
### Added
- **Cycle Counter Presisi** (Pending Queue #2): `BatteryUtils.CycleTracker` — akumulasi mAh lintas sesi charging (standar industri), 1 cycle = setara 1x kapasitas desain. Insert ke `cycle_history` (`isFullCalibrationCycle=false`), berjalan independen dari kalibrasi (Batch 8).
### Removed
- Heuristik `trackCycle()` lama di `BatteryMonitorService` (akumulasi persen, tidak pernah menulis ke DB) — dead code, dihapus & digantikan `processCycleTracking()`.

## [v1.0.0-batch8] - 2026-08-19
### Added
- **Kalibrasi Engine** (Pending Queue #1): state machine 3x siklus charge 0-100% berturut-turut dengan validasi anti-drop (`BatteryUtils.CalibrationStore`, persisted SharedPreferences). Health% otomatis dihitung dari mAh terkirim setelah 3 siklus sukses, menggantikan heuristik tetap 87%.
- Notifikasi "Kalibrasi selesai" saat streak ke-3 tercapai.
### Changed
- `BatteryMonitorService`: sampling loop kini juga proses kalibrasi & insert `CycleEntity` untuk siklus penuh.
- `DashboardViewModel.startCalibration()`: aktivasi nyata (bukan flag UI kosong), status disinkronkan tiap sample.

## [v1.0.0-batch7] - 2026-08-19
### Docs
- Patenkan konvensi penamaan artifact di `PROJECT_STATE.md` (blok pinned di paling atas): nama artifact ZIP/APK = `VoltCare`, nama repo/folder tetap `PowerVaultHealthPro`. Tidak ada perubahan kode.

## [v1.0.0-batch6] - 2026-08-19
### Changed
- Asset APK di GitHub Release di-rename otomatis: `app-release.apk` -> `<NamaApp>_v<Versi>_<RunNumber>.apk` (mis. `VoltCare_v1.0.0_5.apk`). `<NamaApp>` diambil dari `rootProject.name`.

## [v1.0.0-batch5] - 2026-08-19
### Changed (Atomic Change - total rebrand)
- `applicationId`/`namespace`: `com.powervault.health.pro` -> `com.voltcare.app`.
- Semua file `.kt` dipindah ke package baru; kelas/fungsi `PowerVault*` -> `VoltCare*`, token `Pv*` -> `Vc*`.
- Nama DB Room `powervault_db` -> `voltcare_db` (aman, belum pernah ada install sukses).
- Folder crash log `Documents/PowerVaultHealthPro/` -> `Documents/VoltCare/`.
- `Theme.PowerVault` -> `Theme.VoltCare`, `rootProject.name` -> `VoltCare`, nama GitHub Release -> `VoltCare v...`.
- README & FILE_MANIFEST disesuaikan.
### Note
- Nama repo GitHub tidak diubah otomatis (lihat PROJECT_STATE.md Batch 5 untuk cara manual).

## [v1.0.0-batch4] - 2026-08-19
### Fixed
- **Critical**: APK release ter-publish unsigned (`app-release-unsigned.apk`) sehingga tidak bisa diinstal ("paket tampaknya tidak valid"). Penyebab: `file()` di `app/build.gradle.kts` resolve relatif ke `app/`, bukan root repo, jadi keystore tidak pernah ketemu saat cek signing.
- `app/build.gradle.kts`: pakai `rootProject.file()` untuk resolusi path keystore (2 lokasi).
- `.github/workflows/release.yml`: `ANDROID_KEYSTORE_PATH` jadi absolute path; tambah guard "Verify APK is signed" yang abort build kalau APK signed tidak ditemukan, supaya tidak pernah lagi publish APK unsigned.

## [v1.0.0-batch3] - 2026-08-19
### Fixed
- Build gagal (`compileReleaseKotlin`): tambah import `androidx.compose.foundation.layout.padding` yang hilang di `NavGraph.kt` (ditemukan dari analisa log Actions upload user).

## [v1.0.0-batch2] - 2026-08-19
### Changed
- Nama app: `VoltCare` -> `VoltCare` (strings.xml app_name + README).
- Tidak ada perubahan applicationId/package/arsitektur.

## [v1.0.0-batch1] - 2026-08-19
### Added
- Initial project setup: Kotlin + Compose + Room + Foreground Service architecture.
- 4-tab navigation: Dashboard, Riwayat, Penguras, Aturan.
- Dashboard fungsional (Health%, Suhu, Volt, Cas, Estimasi, Cycle, tombol Mulai Kalibrasi).
- BatteryMonitorService: sampling, logging, retensi 30 hari, evaluasi rule dasar.
- Crash logger bawaan (MediaStore, FIFO 50 log).
- GitHub Actions release.yml dengan Stale Run Guard + GitHub Release publish.
- Auto-generated release keystore (RSA 2048) + secrets export file.
### Deferred (lihat PROJECT_STATE.md > Pending Queue)
- Kalibrasi engine, Cycle Counter presisi, Drain Analyzer, Riwayat grafik + CSV,
  Stress Test, Rules UI editor.

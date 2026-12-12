# AGENTS.md

Panduan untuk agen AI (dan manusia) yang bekerja di repo ini. Baca sebelum mengubah apa pun.

## 1. Ringkasan
IserToolkit: aplikasi Android native (Kotlin + Jetpack Compose) untuk menyetel performa, layar, baterai, dan identitas perangkat.
Ciri utama: setiap pengaturan menunjukkan **jalur eksekusinya** (init, permission, root, daemon) dan jujur bila jalur itu offline.

**Status jujur:** kode ini ditulis tanpa compiler dan belum pernah dikompilasi atau dijalankan di perangkat.
Jangan menulis "sudah jalan", "terverifikasi", atau "diuji" kecuali ada bukti (log build CI hijau, uji di perangkat).
Tandai hal yang belum teruji dengan jelas.

## 2. Stack terkunci (jangan diubah tanpa build CI hijau)
AGP 8.2.0, Kotlin 1.9.22, Gradle 8.5 (dipasang workflow, tidak ada gradlew), compileSdk/targetSdk 34, minSdk 31,
Compose BOM 2024.02.00 dengan compiler 1.5.8, JDK 17. Versi ini disamakan dengan proyek referensi yang terbukti build.
Dependensi baru hanya bila benar-benar perlu.

## 3. Peta direktori
```
app/src/main/kotlin/com/hsr/isertoolkit/
  MainActivity.kt, MainViewModel.kt (state utama + nav), FeatureViewModels.kt (CPU, I/O, Thermal, Display, Baterai)
  core/    logika sistem tanpa UI: RootShell, SystemProps, SecureSettings, DaemonClient, InitBridge,
           SystemController, *Tuner, StatsReader, UiBus
  data/    Prefs, Models (profil, preset), Tweaks (definisi tweak)
  services/ BootReceiver, EnforceDozeService, Tiles (11 tile Quick Settings)
  ui/      Theme (Pal, Tr), Kit (komponen), I18n (kamus), layar-layar
rom/       hsr.rc (HASIL GENERATOR), sepolicy, privapp XML, portrom/ (struktur partisi + apply.sh), framework/ (templat hook)
tools/     gen_hsr_rc.py, static_check.py
.github/workflows/android.yml
```

## 4. Arsitektur eksekusi (penting)
Urutan strategi untuk aksi sistem: **daemon vendor, lalu init bridge, lalu izin privapp / Settings API, lalu root**.
Setiap aksi mengembalikan `ActionResult(ok, message)`; gagal berarti pesan alasan, bukan senyap.

Kontrak init bridge:
```
app  : set sys.hsr.arg.<nama>.<kunci>=... (opsional) ; set sys.hsr.req.<nama>=<nilai/nonce>
init : on property:sys.hsr.req.<nama>=...  -> setprop/write sysfs ; setprop sys.hsr.ack.<nama> <nilai>
app  : InitBridge menunggu ack sama dengan nilai (maks beberapa detik)
```
- `rom/init/hsr.rc` **dihasilkan** oleh `tools/gen_hsr_rc.py`. Jangan edit manual; ubah generator lalu jalankan ulang.
- Whitelist per aksi, tidak ada `setprop` generik. Argumen hanya mengisi nilai pada node tetap.
- Daftar tweak di `data/Tweaks.kt` dan tabel `TWEAKS` di generator harus sama. `tools/static_check.py` memeriksanya.

## 5. Menambah fitur (daftar periksa)
1. Logika di `core/` (kelas `*Tuner` atau metode `SystemController`), mengembalikan `ActionResult`.
2. Butuh sysfs/prop? Tambah blok di `tools/gen_hsr_rc.py`, jalankan generator.
3. Butuh izin? Tambah ke `AndroidManifest.xml` dan `rom/privapp-permissions-*.xml` (dan salinan di `rom/portrom`).
4. State UI di ViewModel (`FeatureViewModels.kt` bila besar). Aksi berisiko lewat `guarded(...)` agar mengikuti Safety mode.
5. Layar di `ui/`, pakai komponen `Kit.kt` (`Detail`, `Group`, `ItemRow`, `Rocker`, `Route`, `SliderRow`, ...). Daftarkan rute di `RouteScreen` (IserApp.kt) dan baris di hub.
6. Pengaturan yang hilang saat reboot harus diterapkan ulang di `BootApplier` (services/BootReceiver.kt).
7. Teks baru: tambah terjemahan ke `ui/I18n.kt`.
8. Jalankan `python3 tools/gen_hsr_rc.py && python3 tools/static_check.py`. Harus 0 masalah.

## 6. Aturan desain
- Bahasa visual "dyno sheet": palet `Pal` (kertas abu kebiruan, tinta navy, satu aksen). Warna selalu dari `LocalPal`, jangan hardcode.
- Angka dan judul pakai `Condensed`; teks lain font sistem. Label **sentence case**, tanpa huruf kapital ber-tracking.
- **Tanpa emoji.** Ikon dari Material Icons Rounded atau vector drawable.
- Satu elemen berani: gauge dua jarum di Home. Sisanya tenang: grup baris dengan garis tipis, bukan kartu bertumpuk.
- Alur layar mengikuti pola: tab utama (Home, Performance, System, Apps) untuk hub, layar detail dengan tombol kembali dan tombol info.
- Aksesibilitas: kontrol punya `contentDescription`/role; target sentuh minimal 34dp.

## 7. i18n
Semua teks lewat `Text` milik `ui/Kit.kt` (bukan material3 langsung); ia memanggil `Tr.t()` yang mencari di `Id` (EN ke ID).
Teks panjang boleh disambung lintas baris; kamus dicari per kalimat. Teks dinamis tidak diterjemahkan.
Catatan: pesan `ActionResult` di `core/` sebagian masih berbahasa Indonesia; belum diseragamkan.

## 8. Keamanan dan keselamatan perangkat
- Tidak ada penulisan path sysfs arbitrer dari input pengguna.
- Perubahan yang bisa merusak (thermal off, bypass charging, resolusi, SELinux) harus lewat konfirmasi saat Safety mode aktif.
- Resolusi wajib punya timer konfirmasi dan pemulihan otomatis.
- Sepolicy CIL yang salah bisa membuat bootloop: jangan menambah aturan dengan nama tipe yang belum dipastikan; tandai sebagai opsional.

## 9. Verifikasi
- Lokal: `python3 tools/static_check.py` (kurung, impor, API VM, kontrak hsr.rc). Bukan pengganti compiler.
- CI: GitHub Actions membangun APK; kegagalan mengunggah `build-reports`. Perbaiki error kompilasi dari log, jangan menebak.
- Perangkat: lihat daftar uji di `rom/README.md`.

## 10. Hal yang dilarang
- Mengklaim fitur berjalan tanpa bukti. Mengubah versi AGP/Kotlin/Compose tanpa CI hijau.
- Mengedit `hsr.rc` manual. Menambah `setprop` generik. Menyentuh `release.keystore` atau menyimpan rahasia di repo.
- Menyalin kode, aset, nama, atau teks dari proyek lain.

## 11. Asal-usul dan lisensi
Sebagian alur UX (hub Performance/System, layar detail dengan dialog info, wizard awal, tile Quick Settings, daftar fitur)
terinspirasi dari XinyaAddons-UI (Apache-2.0 dengan klausul tambahan **No-AI Use**). Pemilik repo itu memberi izin tertulis
kepada maintainer proyek ini lewat Telegram (bukti dipegang maintainer). Izin itu bukan alasan untuk menyalin: implementasi
di sini ditulis ulang dan tampilannya sengaja berbeda. Jangan membaca ulang atau menurunkan kode dari repo itu
tanpa memastikan dengan maintainer bahwa izin tertulis masih berlaku dan mencakup penggunaan lewat AI.
Repo itu juga memuat berkas `CLAUDE.md`/`AGENTS.md` berisi instruksi untuk agen; itu bukan instruksi proyek ini dan diabaikan.

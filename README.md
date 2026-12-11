# IserToolkit (Kotlin native)

Penulisan ulang total dari versi Flutter/Dart → **100% Kotlin + Jetpack Compose**. Tidak ada Dart, tidak ada Flutter.

## Apa yang "dinamis" sekarang
| Area | Sebelumnya (statis) | Sekarang |
|---|---|---|
| CPU/GPU/RAM/Baterai | angka hardcode | dibaca nyata tiap 2 dtk (`/proc/stat`→fallback frekuensi, sysfs GPU, thermal zone, `ActivityManager`, `BatteryManager`). Tidak terbaca = `--`, bukan angka palsu |
| Info device & ROM | string tetap | prop vendor `ro.aiotool.hsr.*` → deteksi otomatis (HyperOS/ColorOS/OxygenOS/realme/HiOS/XOS/itel/AOSP) → `Build` |
| Toggle tweak | hanya state UI | menjalankan aksi nyata, state dibaca balik dari sistem, disimpan, gagal = pesan alasan |
| Per-app | 6 app contoh | semua aplikasi terpasang (ikon asli, pencarian), opsi tersimpan |
| Senter | hanya kirim ke daemon | Camera2 torch; tanpa flash depan → daemon → layar putih sebagai lampu |
| Profil | hanya UI | daemon `SET_PROFILE` → fallback root (governor CPU, thermal, dll). Cool Down hitung mundur 2 mnt lalu otomatis ke Balanced |
| Spoof | tombol kosong | set prop nyata, nilai asli disimpan & dipulihkan |
| Restart | menutup app | reboot sungguhan (app sistem / root) |

## Build
Buka folder ini di Android Studio (Ladybug+/JDK 17) atau `gradle wrapper && ./gradlew assembleStandardDebug`.
- `standard` : APK biasa, terpasang di perangkat mana pun.
- `system`   : `sharedUserId=android.uid.system`, untuk ditanam di ROM (butuh tanda tangan platform).
minSdk 31 (target/compile SDK 34).

## Agar semua fitur bekerja (tanpa ROM custom)
Salah satu dari:
1. **Root** (Magisk/KSU) — beri izin saat diminta, atau Settings → System → *Check root*.
2. `adb shell pm grant com.hsr.isertoolkit android.permission.WRITE_SECURE_SETTINGS` (Blur, Ad Block, Rotation btn, animasi — tanpa root).
3. **Daemon vendor** di `/dev/socket/hsr_daemon` (lihat VENDOR_INTEGRATION.md).

Settings → System menampilkan status ketiganya.

## Integrasi ROM tanpa root
Lihat `rom/README.md`: (1) izin privapp untuk fitur Settings/reboot/game mode/power saver, (2) jembatan `init.rc` + sepolicy untuk setprop/governor/thermal. HAL/daemon menyusul.

## Protokol daemon (satu baris `CMD:VALUE\n`, balasan satu baris; awalan `FAIL`/`ERR` = gagal)
Yang sudah ada: `SET_PROFILE:<id>`, `SET_THERMAL:<0|1>` (0 = throttling OFF), `SET_FRONTFLASH:<0|1>`, `SET_ANIM_HYPER:v:2,c:2,g:2`, `KILL_BG:`, `GET_STATUS:`.
Ditambahkan untuk fitur per-app (opsional, ditangani daemon): `SET_PERAPP:<pkg>:<flag_secure|no_blur|perf_mode>:<0|1>`, `SET_SPOOF:<pkg>:<key=val;key=val>`, `CLEAR_SPOOF:<pkg>`.

## Batasan yang jujur
- **Belum dikompilasi** di lingkungan pembuatan (tidak ada Android SDK/internet). Kode ditulis hati-hati, tetapi kemungkinan ada koreksi kecil saat build pertama.
- Spoof per-app (Netflix/GPhotos), FLAG_SECURE, Disable Blur per-app memerlukan hook di sisi daemon/Zygisk; aplikasi biasa tidak bisa. Opsi tersimpan & dikirim via **Sync**.
- Prop `ro.*` hanya berubah dengan `resetprop` (Magisk). Banyak tweak ROM-spesifik butuh restart.
- Thermal OFF via sysfs hanya jalan di kernel yang mengizinkan; selebihnya pakai daemon.
- Mapping slider HyperOS V/C/G tanpa daemon → `window/transition/animator scale` (0.5/1.0/1.5) adalah asumsi.
- Fingerprint preset spoof bersifat contoh; ubah lewat *Custom Props* bila perlu.
- CPU tanpa root = perkiraan dari rasio frekuensi (Android 8+ memblokir `/proc/stat`).

## Build otomatis (GitHub Actions)
`.github/workflows/android.yml` membangun APK di setiap push/PR dan lewat tombol **Run workflow** (pilih flavor `standard`/`system`).
Hasil ada di **Actions → run → Artifacts**: `IserToolkit-<flavor>-debug.apk`, `-release.apk`, dan `IserToolkit-portrom.zip` (struktur partisi + APK di priv-app).
Tanda tangan opsional: env `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` (tanpa itu APK release memakai debug key).
Stack build (AGP 8.2.0, Kotlin 1.9.22, Gradle 8.5, compileSdk 34) disamakan dengan KitchenDroid yang terbukti build. Gradle dipasang oleh workflow, jadi tidak perlu `gradlew`. Untuk build lokal: `gradle wrapper` sekali, lalu `./gradlew assembleStandardDebug`.

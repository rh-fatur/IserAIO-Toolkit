# IserToolkit

Aplikasi Android native (Kotlin + Jetpack Compose) untuk menyetel performa, layar, baterai, dan identitas perangkat.
Setiap pengaturan menampilkan **jalur eksekusinya** (init, permission, root, daemon) dan terkunci bila jalurnya offline.

> **Status:** belum pernah dikompilasi atau diuji di perangkat. Jalankan GitHub Actions dulu; error kompilasi kecil wajar muncul di build pertama.

## Fitur
| Area | Isi |
|---|---|
| Home | Gauge dua jarum CPU/GPU, memori, baterai, suhu; 6 profil performa (Cool Down otomatis kembali ke Balanced); senter; blur; ad block; bersihkan RAM |
| Performance | CPU per cluster (preset + governor/min/max), Thermal (default, adaptive, disabled, custom), I/O scheduler |
| System | Resolusi (konfirmasi 15 detik) dan kunci refresh rate, Eye Care (Night Light) dan Extra Dim, kalibrasi warna, Battery center (kesehatan, siklus, batas pengisian, bypass, Enforce Doze), Tweaks per ROM, Spoofing |
| Apps | Opsi per aplikasi, profil spoof per-game, ekspor/impor |
| Lainnya | 11 tile Quick Settings, penerapan ulang setelah reboot, setup wizard, mode aman, bahasa Indonesia/English, 6 tema, ikon launcher bisa disembunyikan |

## Build
- **GitHub Actions** (`.github/workflows/android.yml`): push ke `main` atau tombol *Run workflow*; unduh APK di *Artifacts*.
- Lokal: Android Studio (JDK 17) atau `gradle wrapper` sekali lalu `./gradlew assembleStandardDebug`.
- Flavor `standard` (biasa) dan `system` (`sharedUserId=android.uid.system`, untuk ROM).
- Tanda tangan rilis opsional lewat env `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

## Agar fitur bekerja
Salah satu jalur berikut (Settings, This device menampilkan statusnya):
1. **Tertanam di ROM**: APK di priv-app + `privapp-permissions` + `hsr.rc` + sepolicy. Lihat `rom/README.md` dan `rom/portrom/README.md` (port ROM, format CIL, `apply.sh`).
2. **Izin lewat adb**: `adb shell pm grant com.hsr.isertoolkit android.permission.WRITE_SECURE_SETTINGS` (Blur, Ad Block, Eye Care, Extra Dim, refresh rate, resolusi).
3. **Root** (Magisk/KernelSU) sebagai cadangan umum.
4. **Daemon vendor** untuk fitur per-app (opsional).

Batas jujur: node pengisian, thermal, dan cpufreq berbeda tiap perangkat; edit `tools/gen_hsr_rc.py` lalu jalankan ulang.
Prop `ro.*` hanya bisa diubah bila belum ada di build.prop. Spoof per-app butuh hook framework (`rom/framework/`, templat).

## Alat
```
python3 tools/gen_hsr_rc.py      # hasilkan rom/init/hsr.rc
python3 tools/static_check.py    # pemeriksaan statis + kontrak app <-> hsr.rc
```
Panduan kontribusi dan arsitektur: `AGENTS.md`.

## Ikon
Adaptive icon (gauge dua jarum, kobalt) di `res/mipmap-anydpi-v26/`; sumber `branding/gen_icon.py`.

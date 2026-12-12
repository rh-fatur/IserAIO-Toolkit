# Integrasi ROM

> `init/hsr.rc` dihasilkan oleh `tools/gen_hsr_rc.py` (jangan edit manual). Fitur baru (CPU, I/O, thermal kustom, warna, pengisian) memakai argumen `sys.hsr.arg.*`.
 (izin saja, tanpa root / init.rc)

> **Port ROM (unpack/repack, tanpa source tree):** pakai `portrom/` (sepolicy format CIL + skrip `apply.sh`). Bagian di bawah yang memakai Android.bp / .te hanya untuk build dari source.


Cukup 3 hal: APK di **priv-app**, **privapp-permissions**, dan (opsional) **hiddenapi whitelist**.
Build `standard` sudah cukup; `sharedUserId` tidak diperlukan.

## Fitur yang jalan HANYA dengan izin ini
| Izin | Fitur |
|---|---|
| WRITE_SECURE_SETTINGS | Blur, Ad Block (Private DNS), Hide Rotation Button, skala animasi (fallback HyperOS V/C/G) |
| REBOOT | Restart Now |
| MANAGE_GAME_MODE | Per-app → Force Gaming Mode |
| POWER_SAVER | Profil Battery / Cool Down (Power Saver) |
| KILL_BACKGROUND_PROCESSES (normal) | Clean RAM |

## Yang TIDAK bisa lewat izin (butuh sepolicy + init.rc / daemon / root)
- Menulis system property (`setprop`/`SystemProperties.set`) — dijaga SELinux property_service, bukan izin Android.
  Itu berarti: ANGLE, SKIA, Rounded Corner, Blur App Launch, Glass, semua tweak TranOS/AOSP, Spoof Global/Custom, Animation Level Oplus.
- Governor CPU, thermal zone, `setenforce`, mode performa Gaming/Performance.
- Spoof per-app, FLAG_SECURE per-app.
Fitur-fitur itu akan menampilkan alasan jelas di toast sampai langkah init.rc/daemon ditambahkan.

## Pasang manual (uji di userdebug, setelah `adb root && adb remount`)
```
adb push IserToolkit.apk /product/priv-app/IserToolkit/IserToolkit.apk
adb push privapp-permissions-com.hsr.isertoolkit.xml /product/etc/permissions/
adb push hiddenapi-package-whitelist-com.hsr.isertoolkit.xml /product/etc/sysconfig/
adb reboot
```
Verifikasi: `adb shell dumpsys package com.hsr.isertoolkit | grep -E "WRITE_SECURE|REBOOT|GAME_MODE|POWER_SAVER"`
(harus `granted=true`). Jika log menyebut *"Privileged permission ... not in privapp-permissions allowlist"*, nama paket/partisi XML tidak cocok dengan lokasi APK.
Settings → System di aplikasi juga menampilkan status tiap izin.

---

## Init (tanpa daemon/HAL) — lapis kedua

Izin Android tidak cukup untuk menulis system property, governor, atau thermal. Solusi tanpa daemon: **init.rc sebagai pelaksana**.

```
App  --set sys.hsr.req.<nama>=<nilai>-->  property_service (diizinkan sepolicy)
init --on property:sys.hsr.req.<nama>=<nilai>-->  setprop / write sysfs
init --set sys.hsr.ack.<nama>=<nilai>-->  App menunggu ack (maks 2,5 dtk) lalu menampilkan hasil
```
`init/hsr.rc` berisi **whitelist** per aksi (bukan setprop generik), jadi app hanya bisa memicu aksi yang tertulis.

### Yang dicakup hsr.rc
| Fitur | Cara |
|---|---|
| ANGLE, SKIA, Rounded Corner, Glass, SF blur (persist/debug props) | `setprop` oleh init |
| Oplus Animation Level | `setprop persist.sys.oplus.anim_level` |
| Thermal ON/OFF | `write thermal_zone*/mode` (+ `stop/start` servis thermal, di-comment) |
| Profil Gaming/Performance/Balanced/Daily/Battery/Cool Down | `write .../policyN/scaling_governor` + chain ke thermal |
| `ro.*` (Blur App Launch, TranOS, AOSP SF) | `setprop` hanya berhasil bila prop **belum** ada di build.prop |

### Langkah pasang
1. Tambah `rom/sepolicy/*` ke sepolicy ROM (`hsr_prop.te`, `property_contexts`, `hsr_app.te`). Bila build gagal karena `neverallow`, ikuti `seapp_contexts_note.txt`.
2. Pasang `rom/init/hsr.rc` ke `/product/etc/init/` (target `hsr.rc` di `Android.bp`, lalu `PRODUCT_PACKAGES += hsr.rc`).
3. **Edit `hsr.rc` untuk SoC-mu**: daftar `policyN` (`ls /sys/devices/system/cpu/cpufreq/`), servis thermal vendor, jumlah thermal zone.
4. Boot → Settings → System harus menampilkan **Init bridge: Active**.

Cek manual: `adb shell setprop sys.hsr.req.profile gaming; adb shell getprop sys.hsr.ack.profile` (hasil `gaming`).
Log penolakan: `adb logcat | grep -E "avc:|init:"`.

### Yang tetap belum bisa (butuh daemon/HAL nanti)
- **Spoof Global/Custom**: `ro.product.*` sudah terisi dari build.prop, init tidak bisa menimpanya. Opsi: edit build.prop statis, atau daemon/Zygisk.
- **Spoof per-app, FLAG_SECURE, Disable Blur per-app**: butuh hook di proses target.
- **`setenforce`** (SELinux Permissive): ditolak neverallow di build user; hanya userdebug/root.
- Animasi HyperOS V/C/G memakai `WRITE_SECURE_SETTINGS` (skala global), bukan prop HyperOS asli.

### Status
Belum diuji di perangkat (tidak ada ROM/emulator di lingkungan ini). Sintaks init.rc dan sepolicy mengikuti AOSP, tetapi nama label sysfs, neverallow, dan atribut properti berbeda antar versi Android; siapkan iterasi dari log `avc:`.

# Port ROM: tanam manual (CIL, tanpa tree/build)

Struktur folder ini meniru partisi. `Android.bp` dan `sepolicy/*.te` TIDAK dipakai di jalur ini.

| Sumber | Tujuan di ROM |
|---|---|
| `product/priv-app/IserToolkit/IserToolkit.apk` | `/product/priv-app/IserToolkit/` |
| `product/etc/permissions/privapp-permissions-*.xml` | `/product/etc/permissions/` |
| `product/etc/sysconfig/hiddenapi-package-whitelist-*.xml` | `/product/etc/sysconfig/` |
| `vendor/etc/init/hsr.rc` | `/vendor/etc/init/` |
| `vendor/etc/selinux/hsr_sepolicy.cil.tpl` | **ditambahkan (append)** ke `/vendor/etc/selinux/vendor_sepolicy.cil` |
| `vendor/etc/selinux/hsr_property_contexts.add` | **ditambahkan** ke `/vendor/etc/selinux/vendor_property_contexts` |

Otomatis: `./apply.sh <folder-root-rom> --force-compile`

## Tiga hal yang menentukan berhasil atau bootloop
1. **precompiled_sepolicy.** Bila ada dan hash plat cocok, init memuat versi precompiled dan CIL editanmu diabaikan. `--force-compile` menghapusnya (plus `*.sha256`) agar init mengompilasi CIL saat boot.
2. **Nama bersufiks versi.** Di vendor CIL, tipe publik platform dirujuk dengan akhiran versi (`init_30_0`). `apply.sh` membaca `plat_sepolicy_vers.txt` dan mengganti `@VER@`, lalu mencetak contoh nama dari CIL-mu agar bisa dicocokkan.
3. **Atribut tipe properti.** `hsr_prop` harus punya atribut yang sama dengan prop vendor lain di CIL-mu (cek output grep dari skrip). Salah nama atribut = kompilasi CIL gagal = bootloop.

## Catatan
- Aturan memakai `priv_app` dan `platform_app`, sehingga semua priv-app berhak menulis `sys.hsr.*`. Risikonya rendah karena init hanya menjalankan aksi di whitelist `hsr.rc`, tetapi bukan domain terisolasi. Domain khusus butuh makro `app_domain` yang panjang di CIL; tidak disertakan.
- Pasang di perangkat cadangan, siapkan akses recovery/fastbootd. Log: `dmesg | grep -iE "selinux|avc"`, `logcat -b all | grep -i hsr`.
- Setelah boot: Settings → System di aplikasi harus menampilkan **Init bridge: Active** dan semua izin **Granted**.

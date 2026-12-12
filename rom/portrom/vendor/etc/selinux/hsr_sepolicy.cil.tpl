;; ===== IserToolkit (hsr) — ditambahkan ke vendor_sepolicy.cil =====
;; @VER@ diganti skrip dengan versi plat dari plat_sepolicy_vers.txt (mis. 30.0 -> 30_0).
;; Tipe publik platform di vendor cil dirujuk dengan akhiran versi (mis. init_@VER@).

(type hsr_prop)
(roletype object_r hsr_prop)

;; --- ATRIBUT TIPE PROPERTI: WAJIB cocok dengan pola di vendor_sepolicy.cil milikmu ---
;; Tanpa atribut property_type, init tidak punya aturan generik untuk membuat property area
;; hsr_prop. Cek pola prop vendor yang sudah ada:
;;   grep -nE "^\(typeattributeset (property_type|vendor_property_type|vendor_internal_prop)" vendor_sepolicy.cil | head
;; lalu samakan penamaan dengan baris-baris di bawah (hapus/ubah bila beda).
(typeattributeset property_type_@VER@ (hsr_prop))
(typeattributeset vendor_property_type_@VER@ (hsr_prop))
(typeattributeset vendor_internal_prop_@VER@ (hsr_prop))

;; --- app (priv-app: priv_app; bila ditandatangani key platform: platform_app) ---
(allow priv_app_@VER@ hsr_prop (property_service (set)))
(allow priv_app_@VER@ hsr_prop (file (read getattr map open)))
(allow priv_app_@VER@ property_socket_@VER@ (sock_file (write)))
(allow priv_app_@VER@ init_@VER@ (unix_stream_socket (connectto)))

(allow platform_app_@VER@ hsr_prop (property_service (set)))
(allow platform_app_@VER@ hsr_prop (file (read getattr map open)))
(allow platform_app_@VER@ property_socket_@VER@ (sock_file (write)))
(allow platform_app_@VER@ init_@VER@ (unix_stream_socket (connectto)))

;; --- init: set ack/ready, baca request ---
(allow init_@VER@ hsr_prop (property_service (set)))
(allow init_@VER@ hsr_prop (file (read getattr map open)))

;; --- init menulis governor & thermal (biasanya sudah ada; duplikat aman) ---
(allow init_@VER@ sysfs_devices_system_cpu_@VER@ (file (read write open getattr)))
(allow init_@VER@ sysfs_thermal_@VER@ (file (read write open getattr)))
;; --- OPSIONAL, aktifkan hanya setelah memeriksa label di perangkat (`ls -Z`); nama tipe yang salah = CIL gagal = bootloop ---
;; Membaca sysfs yang tidak terbuka untuk app (layar I/O scheduler / suhu):
;; (allow priv_app_@VER@ sysfs_thermal_@VER@ (dir (search getattr open read)))
;; (allow priv_app_@VER@ sysfs_thermal_@VER@ (file (read getattr open)))
;; Kalibrasi warna: init memanggil SurfaceFlinger lewat `service call`:
;; (allow init_@VER@ surfaceflinger_@VER@ (binder (call transfer)))
;; (allow surfaceflinger_@VER@ init_@VER@ (binder (transfer)))
;; ===== end IserToolkit (hsr) =====

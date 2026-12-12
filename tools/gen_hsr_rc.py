#!/usr/bin/env python3
"""Menghasilkan rom/init/hsr.rc (dan salinannya di rom/portrom). Jalankan dari root proyek:  python3 tools/gen_hsr_rc.py

Kontrak dengan aplikasi (diperiksa oleh tools/static_check.py):
  app  : set sys.hsr.arg.<nama>.<kunci> = ...  lalu  sys.hsr.req.<nama> = <nilai>
  init : on property:sys.hsr.req.<nama>=...  -> aksi  ->  setprop sys.hsr.ack.<nama> <nilai req>
Blok bertanda =* memakai ${sys.hsr.arg...}; bila argumen tidak ada, init melewati perintahnya.
"""
import os

# id tweak -> daftar (prop, nilai_on, nilai_off). Harus sama dengan data/Tweaks.kt.
TWEAKS = {
 'angle': [('persist.graphics.egl', 'angle', '""')],
 'skia': [('debug.hwui.renderer', 'skiavk', '""')],
 'rounded': [('persist.sys.support_view_smoothcorner', 'true', 'false'), ('persist.sys.support_window_smoothcorner', 'true', 'false')],
 'blur_launch': [('ro.launcher.blur.appLaunch', '1', '0')],
 'glass': [('persist.sys.advanced_visual_release', '4', '0')],
 'dockbar': [('ro.os.tran_hotseat_background', '1', '0')],
 'dynbar': [('ro.tran.sw.special_status_bar_icons_space', '1', '0'), ('ro.os_dynamic_bar_resident_plane_support', '1', '0')],
 'blur_recent': [('ro.os.recent.blur', '1', '0')],
 'hide_freezer': [('ro.tran.hide.freezer', '1', '0')],
 'anti_crack': [('ro.vendor.tran.anti.crack.p7.support', '0', '1')],
 'sf_blur': [('ro.surface_flinger.supports_background_blur', '1', '0')],
 'sf_disable': [('persist.sys.sf.disable_blurs', '1', '0')],
 'sf_media': [('ro.surface_flinger.media_panel_bg_blur', '1', '0')],
 'win_blur': [('disable_window_blurs', '1', '0')],
 'blur_caro': [('ro.sf.blurs_are_caro', '1', '0')],
 'blur_exp': [('ro.sf.blurs_are_expensive', '1', '0')],
}
POLICIES = range(0, 8)                      # policyN yang ditulis blok cpu
IO_DEVS = ['mmcblk0', 'mmcblk1', 'sda', 'sdb', 'sdc', 'sdd', 'sde', 'sdf', 'nvme0n1']   # = IoTuner.KNOWN
THERMAL_ZONES = range(0, 12)
PROFILES = {'gaming': ('performance', 0), 'performance': ('performance', 0), 'balanced': ('schedutil', 1),
            'daily': ('schedutil', 1), 'battery': ('powersave', 1), 'cooldown': ('powersave', 1)}
CPU = '/sys/devices/system/cpu/cpufreq'

out = ["""# hsr.rc : jembatan init untuk IserToolkit. DIHASILKAN oleh tools/gen_hsr_rc.py, jangan edit manual.
# Pasang ke /vendor/etc/init/ (port ROM) atau /product/etc/init/ (build dari source).
# Pola: app set sys.hsr.req.<nama> -> blok `on property:` -> init set sys.hsr.ack.<nama>.
# Hanya aksi yang tertulis di sini yang bisa dijalankan (whitelist); tidak ada setprop generik.
#
# CATATAN ro.*: init hanya dapat `setprop ro.x` bila ro.x BELUM terdefinisi (mis. belum ada di build.prop).
# Jika sudah ada di build.prop, nilainya tidak bisa diubah saat runtime; ubah langsung di build.prop.
# CATATAN SoC: daftar policyN, thermal zone, dan node pengisian di bawah adalah templat umum.
# Path yang tidak ada hanya menghasilkan log error init, tidak fatal.

on property:sys.boot_completed=1
    setprop sys.hsr.init.ready 1
"""]

def ack(name, expr=None):
    return f"    setprop sys.hsr.ack.{name} {expr if expr else '${sys.hsr.req.' + name + '}'}"

# --- tweak berbasis prop (nilai tetap)
for tid, props in TWEAKS.items():
    for val, idx in (('1', 1), ('0', 2)):
        out.append(f"on property:sys.hsr.req.{tid}={val}")
        out += [f"    setprop {p[0]} {p[idx]}" for p in props]
        out.append(f"    setprop sys.hsr.ack.{tid} {val}\n")

# --- level animasi Oplus
for n in range(1, 6):
    out.append(f"on property:sys.hsr.req.oplus_anim={n}\n    setprop persist.sys.oplus.anim_level {n}\n    setprop sys.hsr.ack.oplus_anim {n}\n")

# --- thermal 0/1
out.append("# ---- Thermal. 0 = throttling OFF, 1 = ON.\n# Qualcomm: aktifkan `stop vendor.thermal-engine`; MediaTek: `stop thermal_manager` / `stop thermal`.")
for val, mode in (('0', 'disabled'), ('1', 'enabled')):
    out.append(f"on property:sys.hsr.req.thermal={val}")
    out += [f"    write /sys/class/thermal/thermal_zone{z}/mode {mode}" for z in THERMAL_ZONES]
    out.append(f"#    {'stop' if val == '0' else 'start'} vendor.thermal-engine")
    out.append(f"    setprop sys.hsr.ack.thermal {val}\n")

# --- profil performa
out.append("# ---- Profil performa. Ubah daftar policyN sesuai `ls /sys/devices/system/cpu/cpufreq/`.")
for pid, (gov, th) in PROFILES.items():
    out.append(f"on property:sys.hsr.req.profile={pid}")
    out += [f"    write {CPU}/policy{p}/scaling_governor {gov}" for p in POLICIES]
    out.append(f"    setprop sys.hsr.req.thermal {th}")
    out.append(f"    setprop sys.hsr.ack.profile {pid}\n")

# --- CPU lanjutan (berparameter): lo = batas hardware min, dipakai agar urutan tulis tidak ditolak kernel
out.append("# ---- CPU per cluster. Argumen: cpu.lo<N> cpu.min<N> cpu.max<N> cpu.gov<N>")
out.append("on property:sys.hsr.req.cpu=*")
for p in POLICIES:
    d = f"{CPU}/policy{p}"
    out += [f"    write {d}/scaling_min_freq ${{sys.hsr.arg.cpu.lo{p}}}",
            f"    write {d}/scaling_max_freq ${{sys.hsr.arg.cpu.max{p}}}",
            f"    write {d}/scaling_min_freq ${{sys.hsr.arg.cpu.min{p}}}",
            f"    write {d}/scaling_governor ${{sys.hsr.arg.cpu.gov{p}}}"]
out.append(ack('cpu') + "\n")

# --- I/O scheduler
out.append("# ---- I/O scheduler. Argumen: io.<perangkat>   (daftar = IoTuner.KNOWN)")
out.append("on property:sys.hsr.req.io=*")
out += [f"    write /sys/block/{d}/queue/scheduler ${{sys.hsr.arg.io.{d}}}" for d in IO_DEVS]
out.append(ack('io') + "\n")

# --- batas suhu thermal kustom
out.append("# ---- Batas thermal kustom. Argumen: thermalcap.temp (miliCelsius). Node berbeda tiap SoC.")
out.append("on property:sys.hsr.req.thermalcap=*")
out.append("    write /sys/class/thermal/thermal_zone0/trip_point_0_temp ${sys.hsr.arg.thermalcap.temp}")
out.append(ack('thermalcap') + "\n")

# --- kalibrasi warna: SurfaceFlinger transaksi 1015 (matriks 4x4 kolom-mayor)
m = " ".join(f"f ${{sys.hsr.arg.color.m{i}}}" for i in range(16))
out.append("# ---- Kalibrasi warna. Argumen: color.on color.m0..m15. Butuh sepolicy: init -> surfaceflinger binder (lihat rom/portrom cil).")
out.append("on property:sys.hsr.req.color=*")
out.append(f"    exec_background - system system -- /system/bin/service call SurfaceFlinger 1015 i32 ${{sys.hsr.arg.color.on}} {m}")
out.append(ack('color') + "\n")

# --- pengisian daya
out.append("# ---- Pengisian. Argumen: charge.limit charge.start charge.bypass.")
out.append("# Node standar kernel; beberapa perangkat memakai nama lain (batt_slate_mode, battery_charging_enabled, ...). Ganti sesuai perangkat.")
out.append("on property:sys.hsr.req.charge=*")
out.append("    write /sys/class/power_supply/battery/charge_control_end_threshold ${sys.hsr.arg.charge.limit}")
out.append("    write /sys/class/power_supply/battery/charge_control_start_threshold ${sys.hsr.arg.charge.start}")
out.append("    write /sys/class/power_supply/battery/input_suspend ${sys.hsr.arg.charge.bypass}")
out.append(ack('charge') + "\n")

text = "\n".join(out)
for path in ('rom/init/hsr.rc', 'rom/portrom/vendor/etc/init/hsr.rc'):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, 'w').write(text)
print("hsr.rc:", text.count("\non property:") + 1, "blok")

#!/usr/bin/env bash
# Terapkan IserToolkit ke ROM yang sudah di-unpack.
# Pemakaian: ./apply.sh <folder-root-rom> [--force-compile]
#   <folder-root-rom> berisi folder vendor/ dan product/ (hasil mount/unpack image).
#   --force-compile : hapus precompiled_sepolicy agar init mengompilasi CIL (tanpa ini edit CIL DIABAIKAN).
set -euo pipefail
ROOT="${1:?pakai: $0 <folder-root-rom> [--force-compile]}"; FORCE="${2:-}"
HERE="$(cd "$(dirname "$0")" && pwd)"
SEL="$ROOT/vendor/etc/selinux"
[ -d "$SEL" ] || { echo "Tidak ada $SEL"; exit 1; }
[ -f "$SEL/vendor_sepolicy.cil" ] || { echo "Tidak ada vendor_sepolicy.cil"; exit 1; }

VERFILE="$SEL/plat_sepolicy_vers.txt"
[ -f "$VERFILE" ] || { echo "Tidak ada $VERFILE (versi plat tidak diketahui)"; exit 1; }
VER="$(tr -d '[:space:]' < "$VERFILE" | tr . _)"
echo "[i] versi plat vendor: $VER"

echo "[i] pola atribut prop yang sudah ada di vendor_sepolicy.cil (samakan dengan template!):"
grep -nE "^\(typeattributeset (property_type|vendor_property_type|vendor_internal_prop)" "$SEL/vendor_sepolicy.cil" | head -5 || true
echo "[i] contoh rujukan tipe platform bersufiks:"
grep -m3 -oE "(init|priv_app|platform_app)_$VER" "$SEL/vendor_sepolicy.cil" || echo "    (tidak ketemu — nama bersufiks mungkin beda, periksa manual)"

if grep -q "IserToolkit (hsr)" "$SEL/vendor_sepolicy.cil"; then
  echo "[=] CIL sudah ditambahkan sebelumnya, dilewati"
else
  cp "$SEL/vendor_sepolicy.cil" "$SEL/vendor_sepolicy.cil.bak"
  sed "s/@VER@/$VER/g" "$HERE/vendor/etc/selinux/hsr_sepolicy.cil.tpl" >> "$SEL/vendor_sepolicy.cil"
  echo "[+] CIL ditambahkan (backup: vendor_sepolicy.cil.bak)"
fi

PC="$SEL/vendor_property_contexts"
if [ -f "$PC" ] && grep -q "sys.hsr." "$PC"; then
  echo "[=] property_contexts sudah ada"
else
  cat "$HERE/vendor/etc/selinux/hsr_property_contexts.add" >> "$PC"; echo "[+] vendor_property_contexts diperbarui"
fi

mkdir -p "$ROOT/vendor/etc/init" "$ROOT/product/etc/permissions" "$ROOT/product/etc/sysconfig" "$ROOT/product/priv-app/IserToolkit"
cp "$HERE/vendor/etc/init/hsr.rc" "$ROOT/vendor/etc/init/"
cp "$HERE"/product/etc/permissions/*.xml "$ROOT/product/etc/permissions/"
cp "$HERE"/product/etc/sysconfig/*.xml "$ROOT/product/etc/sysconfig/"
if [ -f "$HERE/product/priv-app/IserToolkit/IserToolkit.apk" ]; then
  cp "$HERE/product/priv-app/IserToolkit/IserToolkit.apk" "$ROOT/product/priv-app/IserToolkit/"
  echo "[+] APK disalin"
else
  echo "[!] IserToolkit.apk belum ada di portrom/product/priv-app/IserToolkit/"
fi
echo "[+] rc, permissions, sysconfig disalin (edit vendor/etc/init/hsr.rc: policyN & thermal sesuai SoC)"

if [ "$FORCE" = "--force-compile" ]; then
  rm -f "$SEL"/precompiled_sepolicy "$SEL"/precompiled_sepolicy.*.sha256
  echo "[+] precompiled_sepolicy dihapus -> init kompilasi CIL saat boot (boot pertama lebih lama)"
else
  echo "[!] Tanpa --force-compile, init memakai precompiled_sepolicy dan CIL yang kamu edit DIABAIKAN."
fi
echo "[i] Setelah repack & flash, cek: adb shell dmesg | grep -iE 'selinux|avc' ; adb shell getprop sys.hsr.init.ready"

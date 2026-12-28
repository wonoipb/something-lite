#!/usr/bin/env bash
# Kembalikan aplikasi yang dihapus atau dinonaktifkan oleh hapus.sh.
# Pakai: ./pulihkan.sh <catatan> [nama.paket ...]   (tanpa nama paket: semuanya)
# Turunan restore.sh dari https://github.com/Mingo07-dev/Clean_your_phone (MIT, lihat LICENSE).
set -euo pipefail

catatan="${1:-}"
[ -f "$catatan" ] || { echo "Pakai: ./pulihkan.sh <catatan> [nama.paket ...]" >&2; exit 1; }
shift
[ "$(adb get-state 2>/dev/null || true)" = device ] || { echo "HP belum tersambung, belum diizinkan, atau lebih dari satu perangkat tersambung (cek: adb devices)." >&2; exit 1; }

mau=" $* "
awk -F'\t' '$4 == "Success" { print $2 "\t" $3 }' "$catatan" | sort -u |
while IFS=$'\t' read -r aksi p; do
  if [ $# -gt 0 ] && [[ $mau != *" $p "* ]]; then continue; fi
  if [ "$aksi" = disable ]; then
    hasil=$(adb shell pm enable --user 0 "$p" </dev/null 2>&1 | tr -d '\r' | tail -1 || true)
  else
    hasil=$(adb shell cmd package install-existing --user 0 "$p" </dev/null 2>&1 | tr -d '\r' | tail -1 || true)
  fi
  case "$hasil" in
    *"installed for user"*|*"new state: enabled"*) echo "OK     $p" ;;
    *) echo "GAGAL  $p: pasang lagi dari Play Store (${hasil:-tidak ada jawaban dari HP})" ;;
  esac
done

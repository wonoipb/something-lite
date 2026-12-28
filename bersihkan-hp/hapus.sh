#!/usr/bin/env bash
# Hapus (atau nonaktifkan) aplikasi dalam sebuah daftar lewat ADB, tanpa root.
# Pakai: ./hapus.sh <daftar> [--coba] [--nonaktif]
#   --coba      hanya tampilkan yang akan dihapus, HP tidak diubah
#   --nonaktif  nonaktifkan saja, untuk aplikasi yang menolak dihapus
# Yang berhasil dicatat di catatan-<model>.tsv; pulihkan.sh membaca catatan itu.
# Turunan remove.sh dari https://github.com/Mingo07-dev/Clean_your_phone (MIT, lihat LICENSE).
set -euo pipefail

daftar=""; aksi=uninstall; coba=""
for a in "$@"; do
  case "$a" in
    --coba) coba=ya ;;
    --nonaktif) aksi=disable ;;
    -*) echo "Pilihan tidak dikenal: $a" >&2; exit 1 ;;
    *) daftar="$a" ;;
  esac
done
[ -f "$daftar" ] || { echo "Pakai: ./hapus.sh <daftar> [--coba] [--nonaktif]" >&2; exit 1; }
[ "$(adb get-state 2>/dev/null || true)" = device ] || { echo "HP belum tersambung, belum diizinkan, atau lebih dari satu perangkat tersambung (cek: adb devices)." >&2; exit 1; }

hp() { adb shell "$@" </dev/null 2>&1 | tr -d '\r'; }
model=$(hp getprop ro.product.model | tr ' /' '__' || true)
catatan="catatan-${model:-hp}.tsv"
terpasang=$(hp pm list packages --user 0 | sed 's/^package://' || true)
grep -qx android <<<"$terpasang" || { echo "Daftar aplikasi di HP tidak terbaca, dibatalkan." >&2; exit 1; }
echo "HP: $model"

# Komponen sistem yang tidak boleh dihapus, apa pun isi daftarnya.
lindungi='^(android|.*\.(ims|imsservice|honeyboard)|com\.android\.(systemui|settings|phone|server\.telecom|providers\..*|vending|packageinstaller|permissioncontroller|shell|networkstack.*|bluetooth|nfc|se|keychain|externalstorage|mtp|location\.fused|mms\.service|webview|carrierconfig|stk|wifi.*|vpndialogs|captiveportallogin|cellbroadcast.*|storagemanager|inputdevices|documentsui|managedprovisioning|updater|launcher.*)|com\.google\.android\.(gms|gsf|webview|packageinstaller|permissioncontroller|ext\.services|ext\.shared|networkstack.*|modulemetadata|providers\.media\.module|setupwizard|documentsui|configupdater|captiveportallogin|cellbroadcast.*|syncadapters.*|partnersetup|onetimeinitializer|apps\.restore|apps\.nexuslauncher)|com\.qualcomm\.qti\..*|com\.mediatek.*|com\.samsung\.android\.(knox.*|providers.*|lool|biometrics.*|incallui)|com\.sec\.android\.(app\.launcher|soagent)|com\.wssyncmldm|com\.miui\.(home|securitycenter|securitycore|securityadd|powerkeeper)|com\.mi\.android\.globallauncher|com\.xiaomi\.finddevice|com\.oplus\.(securitypermission|safecenter|battery|athena|ota|romupdate|cota|nrMode)|com\.coloros\.(activation|bootreg)|com\.huawei\.(hwid|android\.launcher)|com\.motorola\.(launcher3|ccc\.ota|android\.providers.*))$'

# Yang sedang dipakai sebagai bawaan juga dilindungi: ganti dulu di Setelan, baru hapus.
bawaan=$(
  hp settings get secure default_input_method | cut -d/ -f1 || true
  for r in HOME DIALER SMS BROWSER; do hp cmd role get-role-holders "android.app.role.$r" | tr ';' '\n' || true; done
)

ok=0; gagal=0; lewat=0
while IFS= read -r baris || [ -n "$baris" ]; do
  p=$(printf '%s' "$baris" | sed 's/#.*//' | tr -d '[:space:]')
  [ -n "$p" ] || continue
  if ! [[ $p =~ ^[A-Za-z0-9_.]+$ ]]; then echo "LEWAT  $p (bukan nama paket)"; lewat=$((lewat + 1)); continue; fi
  if [[ $p =~ $lindungi ]]; then echo "LEWAT  $p (komponen sistem, dilindungi)"; lewat=$((lewat + 1)); continue; fi
  if grep -qxF "$p" <<<"$bawaan"; then echo "LEWAT  $p (sedang dipakai sebagai aplikasi bawaan, ganti dulu)"; lewat=$((lewat + 1)); continue; fi
  if ! grep -qxF "$p" <<<"$terpasang"; then echo "LEWAT  $p (tidak ada di HP)"; lewat=$((lewat + 1)); continue; fi
  if [ -n "$coba" ]; then echo "AKAN   $p"; ok=$((ok + 1)); continue; fi
  # "|| true": pm keluar dengan kode gagal saat menolak, dan itu tidak boleh menghentikan sisanya.
  if [ "$aksi" = disable ]; then
    hasil=$(hp pm disable-user --user 0 "$p" | tail -1 || true)
    case "$hasil" in *"new state: disabled"*) hasil=Success ;; esac
  else
    hasil=$(hp pm uninstall --user 0 "$p" | tail -1 || true)
  fi
  if [ "$hasil" = Success ]; then
    printf '%s\t%s\t%s\t%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$aksi" "$p" "$hasil" >> "$catatan"
    echo "OK     $p"; ok=$((ok + 1))
  else
    echo "GAGAL  $p: ${hasil:-tidak ada jawaban dari HP}"; gagal=$((gagal + 1))
  fi
done < "$daftar"

if [ -n "$coba" ]; then echo "Mode coba: $ok akan diproses, $lewat dilewati. HP tidak diubah."; exit 0; fi
echo "Selesai: $ok berhasil, $gagal gagal, $lewat dilewati."
[ "$ok" -eq 0 ] || echo "Kembalikan: ./pulihkan.sh $catatan [nama.paket]"
[ "$gagal" -eq 0 ] || { [ "$aksi" = disable ] || echo "Yang gagal bisa dicoba dengan --nonaktif."; exit 2; }

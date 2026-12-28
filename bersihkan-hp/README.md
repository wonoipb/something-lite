# Bersihkan HP Xiaomi

Hapus iklan sistem, pelacak, dan aplikasi bawaan lewat komputer, tanpa root. Sudah dipakai di Redmi Note 14 (Android 16) dan Redmi Note 11 (Android 13). HP lain belum dicoba.

**Pakai dengan risiko sendiri.** Cadangkan foto, chat, dan catatan dulu. Data di dalam aplikasi yang dihapus ikut hilang.

## Siapkan

1. Pasang [Android platform-tools](https://developer.android.com/tools/releases/platform-tools) di komputer supaya perintah `adb` tersedia.
2. Di HP: Setelan > Tentang ponsel, ketuk versi OS 7 kali. Lalu buka Setelan > Setelan tambahan > Opsi pengembang dan nyalakan **USB debugging**.
3. Colokkan kabel, lalu ketuk **Izinkan** di HP. Pastikan `adb devices` menampilkan satu HP dengan tulisan `device`.

## Jalankan (Mac, Linux, atau Git Bash di Windows)

Coba dulu, HP tidak diubah:

    ./hapus.sh daftar/1-iklan-pelacak.txt --coba

Kalau daftarnya sudah cocok:

    ./hapus.sh daftar/1-iklan-pelacak.txt

Untuk aplikasi lain, buka `daftar/2-pilihan.txt`, hapus tanda `#` di depan yang tidak Anda pakai, lalu jalankan dengan cara yang sama. Kalau ada yang `GAGAL`, ulangi dengan `--nonaktif`.

Tanpa skrip, satu per satu:

    adb shell pm uninstall --user 0 com.miui.msa.global

Setelah selesai, nyalakan ulang HP, coba telepon dan kamera, lalu matikan **USB debugging**.

## Kembalikan

    ./pulihkan.sh catatan-MODELHP.tsv
    ./pulihkan.sh catatan-MODELHP.tsv com.miui.fm

Aplikasi bawaan sistem bisa kembali, tetapi datanya tidak. Sebagian aplikasi titipan harus dipasang lagi dari Play Store.

## Jangan dihapus

Layar utama Xiaomi (`com.miui.home`), Security (`com.miui.securitycenter`), layanan Google Play, telepon, dan setelan. Skrip menolak menghapusnya. Jangan hapus keyboard atau browser sebelum ada penggantinya.

## Asal

Skrip ini turunan dari [Clean_your_phone](https://github.com/Mingo07-dev/Clean_your_phone) karya Mingo07-dev, lisensi [MIT](LICENSE). Yang diubah: bahasa Indonesia, mode coba, dan penolakan dari HP tidak lagi menghentikan sisa daftar. Repo aslinya juga punya pemindai HP.

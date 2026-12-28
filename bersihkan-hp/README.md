# Bersihkan HP Android

Hapus iklan sistem, pelacak, dan aplikasi bawaan lewat komputer, tanpa root. Skripnya sama untuk semua merek; yang berbeda hanya daftarnya.

| Daftar | Untuk | Sudah dicoba |
|---|---|---|
| `daftar/semua-merek.txt` | Semua HP Android | Ya |
| `daftar/xiaomi.txt` | Xiaomi, Redmi, POCO | Redmi Note 14, Redmi Note 11 |
| `daftar/samsung.txt` | Samsung Galaxy | Galaxy S24 FE |
| `daftar/oppo-realme-oneplus.txt` | Oppo, Realme, OnePlus | Belum |

Merek lain (Vivo, Infinix, Tecno, dan seterusnya): pakai `semua-merek.txt`, lalu buat daftar sendiri. Lihat [Merek lain](#merek-lain).

Aplikasi di daftar itu kami hapus atau nonaktifkan dengan skrip aslinya. Versi skrip ini sudah lolos simulasi dan mode coba di HP asli, tetapi belum dipakai menghapus di HP asli.

**Pakai dengan risiko sendiri.** Cadangkan foto, chat, dan catatan dulu. Data di dalam aplikasi yang dihapus ikut hilang.

## Siapkan

1. Pasang [Android platform-tools](https://developer.android.com/tools/releases/platform-tools) di komputer supaya perintah `adb` tersedia.
2. Di HP: Setelan > Tentang ponsel, ketuk versi OS (Xiaomi) atau **Nomor build** (merek lain) 7 kali. Lalu cari **Opsi pengembang** di Setelan dan nyalakan **USB debugging**.
3. Colokkan kabel, lalu ketuk **Izinkan** di HP. Pastikan `adb devices` menampilkan satu HP dengan tulisan `device`.

## Jalankan (Mac, Linux, atau Git Bash di Windows)

Buka daftar untuk merek Anda. Baris dengan `#` di depan nama paket itu mati; hapus `#` hanya untuk yang tidak Anda pakai.

Coba dulu, HP tidak diubah:

    ./hapus.sh daftar/semua-merek.txt --coba

Kalau sudah cocok, jalankan sungguhan, lalu ulangi dengan daftar merek Anda:

    ./hapus.sh daftar/semua-merek.txt

Tambahkan `--nonaktif` untuk mematikan aplikasi tanpa menghapusnya. Ini lebih mudah dikembalikan, dan cocok untuk Samsung, merek yang belum dicoba, atau aplikasi yang `GAGAL` dihapus.

Tanpa skrip, satu per satu:

    adb shell pm uninstall --user 0 com.facebook.system

Setelah selesai, nyalakan ulang HP, coba telepon dan kamera, lalu matikan **USB debugging**.

## Merek lain

Lihat semua aplikasi bawaan di HP:

    adb shell pm list packages -s

Cari arti nama paketnya dulu, tulis yang memang tidak Anda perlukan di file baru, satu per baris, lalu jalankan dengan `--coba` dan `--nonaktif`. Kalau ragu, jangan dihapus.

## Kembalikan

    ./pulihkan.sh catatan-MODELHP.tsv
    ./pulihkan.sh catatan-MODELHP.tsv com.miui.fm

Aplikasi bawaan sistem bisa kembali, tetapi datanya tidak. Sebagian aplikasi titipan harus dipasang lagi dari Play Store.

## Jangan dihapus

Skrip menolak menghapus komponen penting yang dikenalnya (layar utama, setelan, telepon, layanan Google Play, pembaruan sistem) serta keyboard, browser, telepon, dan SMS yang sedang dipakai. Daftar itu tidak mungkin lengkap untuk semua merek, jadi jangan menghapus paket yang tidak Anda kenal.

## Asal

Skrip ini turunan dari [Clean_your_phone](https://github.com/Mingo07-dev/Clean_your_phone) karya Mingo07-dev, lisensi [MIT](LICENSE). Yang diubah: bahasa Indonesia, daftar per merek, mode coba, perlindungan aplikasi yang sedang dipakai, dan penolakan dari HP tidak lagi menghentikan sisa daftar. Repo aslinya juga punya pemindai HP.

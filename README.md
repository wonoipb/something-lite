# Something Lite

Launcher ringan untuk HP Android 13 ke atas (dipakai di Redmi Note 14 dan Redmi Note 11), dengan tampilan gelap (hitam pekat) dan terang. Ditulis dengan tampilan Android bawaan, tanpa pustaka tambahan.

<p>
  <img src="gambar/layar-utama.png" width="270" alt="Layar utama: jam besar, ikon bulat, dan kolom pencarian di latar hitam">
  <img src="gambar/semua-aplikasi.png" width="270" alt="Daftar semua aplikasi, termasuk WhatsApp 2">
</p>

## Pasang

1. Di HP, unduh APK dari [rilis terbaru](https://github.com/wonoipb/something-lite/releases/latest).
2. Ketuk file APK, lalu izinkan pemasangan dari sumber ini kalau diminta.
3. Buka Something Lite, tekan lama layar kosong, lalu jadikan launcher utama.

Bisa dipasang di merek apa pun, tetapi baru dicoba di Redmi Note 14 (Android 16) dan Redmi Note 11 (Android 13).

## Fitur

- Layar utama: jam, tanggal, petak 4×4, dok 4 ikon, kolom pencarian
- Tombol matahari/bulan di kanan atas: ganti gelap atau terang. Setelan juga punya pilihan Otomatis (ikut HP)
- Usap ke atas: semua aplikasi. Usap ke bawah: notifikasi
- Tekan lama ikon: menu. Tekan lama lalu geser: pindahkan, bertukar tempat dengan ikon di sana
- Tekan lama layar kosong: setelan (tampilan, ikon berwarna atau satu warna, launcher utama)
- Aplikasi ganda (dicoba di Xiaomi) tampil sebagai ikon kedua, misalnya "WhatsApp 2"

Tidak ada wallpaper, widget, atau halaman tambahan: itu disengaja supaya ringan. Tidak memakai internet.

## Bersihkan HP sekalian

Launcher ini tidak menghapus aplikasi lain; Android tidak mengizinkannya. Untuk membuang iklan sistem, pelacak, dan aplikasi bawaan, pakai skrip di folder [bersihkan-hp](bersihkan-hp/) lewat komputer dan kabel USB, tanpa root. Berlaku untuk semua merek HP Android, dengan daftar siap pakai untuk Xiaomi dan Samsung.

## Build

Butuh JDK 17 dan Android SDK.

    ./gradlew testReleaseUnitTest assembleRelease

## Kembali ke launcher bawaan

Di HP Xiaomi: Setelan > Aplikasi > Kelola aplikasi default > Peluncur.

## Catatan

Tes gestur di HP (`app/src/androidTest`) sudah ditulis tetapi belum pernah dijalankan: Redmi menolak memasang APK penguji selama "Install via USB" mati.

## Lisensi

[MIT](LICENSE). Folder `bersihkan-hp` adalah turunan dari [Clean_your_phone](https://github.com/Mingo07-dev/Clean_your_phone) karya Mingo07-dev, juga [MIT](bersihkan-hp/LICENSE).

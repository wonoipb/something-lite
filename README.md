# Something Lite

Launcher ringan untuk HP Android 13 ke atas (dipakai di Redmi Note 14 dan Redmi Note 11), dengan tampilan gelap (hitam pekat) dan terang. Ditulis dengan tampilan Android bawaan, tanpa pustaka tambahan.

- Layar utama: jam, tanggal, petak 4×4, dok 4 ikon, kolom pencarian
- Tombol matahari/bulan di kanan atas: ganti gelap atau terang. Setelan juga punya pilihan Otomatis (ikut HP)
- Usap ke atas: semua aplikasi. Usap ke bawah: notifikasi
- Tekan lama ikon: menu. Tekan lama lalu geser: pindahkan, bertukar tempat dengan ikon di sana
- Tekan lama layar kosong: setelan (tampilan, ikon berwarna atau satu warna, launcher utama)
- Aplikasi ganda Xiaomi tampil sebagai ikon kedua, misalnya "WhatsApp 2"

Tidak ada wallpaper, widget, atau halaman tambahan: itu disengaja supaya ringan. Tidak memakai internet.

Build:

    export JAVA_HOME=/opt/homebrew/opt/openjdk@17
    ./gradlew testReleaseUnitTest assembleRelease

Kembali ke launcher Xiaomi: Setelan > Aplikasi > Kelola aplikasi default > Peluncur.

Tes gestur di HP (`app/src/androidTest`) sudah ditulis tetapi belum pernah dijalankan: Redmi menolak memasang APK penguji selama "Install via USB" mati.

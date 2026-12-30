<p align="center">
  <img src="docs/images/icon.svg" width="88" alt="">
</p>

<h1 align="center">Scripis</h1>

<p align="center">
  Scripis adalah aplikasi Android untuk mengelola dan memasang script ZIP Mobile Legends (MLBB) melalui Shizuku atau iAdb.
</p>

<p align="center">
  <a href="https://github.com/WynnDev-rill/Scripis/releases/latest"><strong>Unduh rilis terbaru</strong></a>
  · <a href="#mulai">Panduan</a>
  · <a href="#format-zip">Format ZIP</a>
  · <a href="#build-dan-tes">Build</a>
  · <a href="https://github.com/WynnDev-rill/Scripis/issues">Laporkan masalah</a>
</p>

Scripis membuat salinan privat dari ZIP dan melengkapi struktur folder secara lokal. Isi setiap file dipertahankan. Pencarian, filter ukuran, dan pengelompokan membantu mengelola koleksi. Penerapan dan pelepasan memerlukan Shizuku atau iAdb.

<p align="center">
  <img src="docs/images/selection.png" width="31%" alt="Dua script terpilih dengan tindakan Terapkan dan Hapus">
  <img src="docs/images/settings.png" width="31%" alt="Pengaturan Scripis">
  <img src="docs/images/storage.png" width="31%" alt="Pengelola penyimpanan">
</p>

## Mulai

Gunakan Android 8.0 atau lebih baru. Unduh APK melalui [GitHub Releases](https://github.com/WynnDev-rill/Scripis/releases/latest), lalu buka berkas di perangkat. Untuk memperbarui, pasang APK di atas versi lama. Ikuti [panduan resmi Shizuku](https://shizuku.rikka.app/guide/setup/) untuk mengaktifkan layanan.

[Arsip APK resmi](https://github.com/WynnDev-rill/Scripis/releases) tersedia mulai versi **1.6.4**. Rilis sebelumnya hanya menyimpan catatan dan kode sumber.

Untuk mencari paket, buka **Pengaturan → Unduhan → Unduh script MLBB**. Pilih skin atau recall di [Scripis Web](https://scripis.pages.dev/) dan simpan ZIP di perangkat. Kembali ke Scripis untuk mengimpornya.

1. Buka **Script → Pilih ZIP** dan pilih paket yang sudah ada di perangkat.
2. Tunggu status **Siap pakai**. ZIP asli hanya dibaca dan byte file di dalamnya dipertahankan.
3. Buka **Pengaturan → Pemasangan → Panduan Shizuku**. Ikuti langkah sesuai versi Android, lalu ketuk **Minta izin** dan pilih **Izinkan**.
4. Tutup Mobile Legends. Ketuk **⋮**, pilih **Terapkan Script**, lalu konfirmasi penggantian file yang memiliki jalur sama.

Di tab **Script**, ketuk kartu merah untuk mengunduh layanan yang dipilih, membukanya, atau meminta izin. Kartu hijau dapat digeser ke samping untuk ditutup. Jika ada pembaruan, ketuk **+1 Pembaruan** untuk melihatnya saat kartu akses juga tampil.

Scripis memerlukan akses tulis layanan yang dipilih ke `Android/data/com.mobile.legends` milik pengguna Android saat ini. Jalankan Mobile Legends setidaknya sekali untuk membuat foldernya. Dukungan akses bergantung pada versi Android, cara layanan dijalankan, dan batasan perangkat. Aplikasi menampilkan hasil penerapan.

## Pilihan akses Android 11+

Shizuku tetap menjadi pilihan awal. Untuk memakai iAdb (`com.iadb.helper`), ketuk **Pengaturan → Pemasangan → Akses iAdb**. Aktifkan Debugging nirkabel, lakukan **Pairing** di iAdb, lalu aktifkan **Start iAdb**. Kembali ke Scripis dan ketuk kartu akses untuk memberi izin. Panduan mengikuti layanan yang dipilih.

Pilihan disimpan untuk menerapkan dan melepas script. Ketuk **Akses Shizuku** untuk kembali. Scripis tidak otomatis mengulang penyalinan melalui layanan lain jika operasi gagal. Kedua layanan dapat terkena pembatasan penyimpanan yang sama. Pada Android 8–10 hanya Shizuku yang tersedia.

## Urutan koleksi

**Belum dipasang** menampilkan paket baru dan script yang sudah dilepas. **Script** berisi script aktif. Bagian kosong disembunyikan. Saat koleksi bertambah, Scripis mengosongkan pencarian dan filter ukuran, memilih urutan Terbaru, lalu kembali ke atas daftar.

## Geser cepat

Tutup Mobile Legends sebelum menggeser kartu di tab **Script**. Geser ke kanan (hijau) untuk menerapkan atau menerapkan ulang. Geser ke kiri (merah) untuk melepas script aktif. Angkat jari setelah muncul tanda centang untuk menjalankan tindakan langsung tanpa konfirmasi Scripis. Untuk membatalkan, geser kembali sampai centang hilang sebelum mengangkat jari.

**Penerapan dapat menimpa file yang berubah tanpa cadangan permanen baru.** Izin layanan tetap diperlukan. Gunakan menu **⋮** jika ingin membaca konfirmasi terlebih dahulu.

## Pilih beberapa script

Tekan lama kartu pertama, lalu ketuk kartu lain. Tanda centang menunjukkan script yang dipilih. Geser salah satu kartu terpilih untuk menerapkan semua pilihan ke kanan atau melepas hanya pilihan aktif ke kiri. Angka di balik kartu menunjukkan jumlah script yang akan diproses. Gunakan ikon daftar untuk meninjau pilihan, tanda centang di panel bawah untuk memilih seluruh hasil pencarian atau filter, dan **×** untuk keluar.

- **Terapkan** memproses script satu per satu sesuai urutan pilihan. Pilih semua menambahkan sisa script sesuai urutan tampilan. Jika dua file memiliki jalur sama, file dari script terakhir akan digunakan.
- Jika satu script gagal, pemrosesan berhenti. Script yang selesai sebelumnya tetap terpasang. Periksa jumlah yang berhasil sebelum mencoba kembali.
- **Hapus** menghapus salinan yang dipilih dari koleksi Scripis. Untuk script aktif, konfirmasi **Lepas dan hapus**. Jika pelepasan gagal, pilihan tetap di koleksi. ZIP asli tetap tersimpan.

## Lepas Script

Mulai 1.5.6, penerapan menimpa file tanpa membuat cadangan permanen baru. Scripis menyimpan jalur, urutan penerapan, dan hash SHA-256. Proses tetap memerlukan ruang sementara untuk membatalkan perubahan jika operasi gagal.

Tutup game dan aktifkan Shizuku atau iAdb. Ketuk **⋮ → Lepas Script**, tekan lama untuk memilih beberapa script, atau buka **Pengelola penyimpanan → Lepas semua script**. ZIP tetap ada di koleksi.

- Jika beberapa script memakai jalur yang sama, Scripis mempertahankan versi aktif terakhir atau membacanya kembali dari ZIP koleksi. Saat melepas script, Scripis melewati file yang sudah berubah atau hilang dan melanjutkan pelepasan file lain. Status script diperbarui tanpa perlu menerapkan ulang. Saat menerapkan atau menerapkan ulang, konfirmasi mengizinkan Scripis menimpa file tujuan yang berubah dan membuat kembali file yang hilang tanpa cadangan permanen baru.
- Setelah script terakhir dilepas, Scripis menghapus file tercatat atau mengembalikan file asli jika masih ada cadangan 1.5.5. Folder kosong dapat tertinggal. Berkas lain tidak dihapus.
- **Periksa resource di Mobile Legends setelah melepas script.** Pengunduhan ulang mungkin diperlukan dan tidak dijamin otomatis. File asli yang tidak tersedia dari game atau cadangan lama tidak dapat dikembalikan oleh Scripis.
- Riwayat lokal tidak masuk ZIP ekspor. Lepas script sebelum menghapus data atau mencopot aplikasi. Versi 1.5.5 tidak membaca format riwayat baru.

## Koleksi dan cadangan

- Ketuk **+** untuk mengimpor ZIP. Gunakan kaca pembesar untuk mencari nama script dan ikon garis untuk mengurutkan, menyaring ukuran, atau mengelompokkan menurut huruf awal.
- Di **Pengaturan → Pengelola penyimpanan → Unduh semua script**, pilih lokasi tujuan. Seluruh koleksi termasuk script yang tersembunyi oleh filter disimpan dalam satu ZIP. Setiap ZIP di dalamnya menggunakan ID unik dan menyimpan nama tampilan pada komentar entri.
- Di **Pengaturan → Pengelola penyimpanan → Pulihkan dari ZIP**, pilih berkas hasil ekspor Scripis yang utuh. Pemulihan menambahkan paket ke koleksi tanpa menerapkannya ke game. ID yang sudah ada dilewati. Dua ID berbeda dengan nama sama tetap terpisah.
- Batas cadangan adalah 8 GiB total ukuran ZIP script. Sediakan ruang untuk salinan sementara dan script yang dipulihkan. Data aplikasi lain seperti preferensi tampilan disimpan di perangkat.

## Pengaturan

Gunakan ikon pencarian untuk menemukan kelompok pengaturan. **Tampilan** mengatur tema hitam, animasi latar, kepadatan daftar, gradasi dan garis tepi kartu. **Pengelola penyimpanan** merangkum ukuran salinan ZIP, membandingkan dua kelompok ukuran, dan menampilkan lima script terbesar.

**Periksa pembaruan** memeriksa tujuan pengalihan HTTPS dari halaman GitHub Releases terbaru. Jika belum ada rilis, hasilnya ditampilkan di baris pemeriksaan. Opsi **Pemeriksaan otomatis** menjalankan pemeriksaan saat membuka aplikasi setelah 24 jam sejak pemeriksaan berhasil. Unduhan dan pemasangan tetap memerlukan tindakan pengguna.

## Format ZIP

### ZIP dengan kata sandi

Scripis 1.5 menggunakan [Zip4j](https://github.com/srikanth-lingala/zip4j) untuk membuka ZIP AES dan ZipCrypto secara lokal. Masukkan kata sandi saat mengimpor. Scripis tidak menyimpannya. Salinan privat yang sudah dirapikan dan cadangan yang diekspor tidak dienkripsi. Simpan cadangan di tempat aman.

### Struktur paket


| Isi ZIP | Tujuan relatif dalam folder game |
| --- | --- |
| `files/Resources/example.bin` | `files/Resources/example.bin` |
| `com.mobile.legends/files/Resources/example.bin` | `files/Resources/example.bin` |
| `Nama Paket/Android/data/com.mobile.legends/files/Resources/example.bin` | `files/Resources/example.bin` |

Scripis mengenali beberapa lapisan folder nama dan variasi huruf kapital pada folder struktur. Misalnya, `Nama Paket/Versi A/assets/art/Skin.bin` menjadi `files/dragon2017/assets/Art/Skin.bin`. Folder awal `file` juga dikenali sebagai `files`.

ZIP yang langsung berisi `Art/`, `Audio/`, dan `UI/` dapat diimpor tanpa menambah folder sendiri. Scripis mempertahankan subfolder di dalam kategori dan mengabaikan metadata Finder (`.DS_Store` dan berkas `._*` di `__MACOSX/`) pada salinan impor.

Paket aset dengan salah satu folder `Art`, `UI`, `Audio`, atau `AstcInPack` bisa langsung diimpor, termasuk dalam folder pembungkus. Mulai 1.6.5, `AstcInPack` dipertahankan bersama seluruh isinya jika tersedia, termasuk ketika berdiri sendiri. Folder ini bersifat opsional dan tidak dibuat jika absen. Scripis melengkapi induk `files/dragon2017/assets/` dan membuat folder `Art`, `Audio`, dan `UI` yang belum ada sebagai direktori kosong. Jalur di bawah kategori tetap dipertahankan. Contohnya, `Art/skin.bin` menjadi `files/dragon2017/assets/Art/skin.bin`, dan `files/assets/UI/item.bin` menjadi `files/dragon2017/assets/UI/item.bin`.

File yang sudah berada langsung di dalam `assets/` tetap berada di folder aset, sehingga Scripis tidak menebak kategorinya. Saat mengimpor paket aset, Scripis melewati folder dan file tanpa tujuan yang dikenali (misalnya `Bonus/info.txt`). Berkas tersebut tetap di ZIP asli dan tidak masuk cadangan. Folder tambahan dengan jalur tujuan yang jelas di bawah `files/`, `dragon2017/`, atau `assets/` tetap disertakan. Semua jalur yang dipetakan harus berasal dari satu folder pembungkus. Arsip kosong, struktur ambigu, entri yang bertabrakan, dan jalur keluar folder ditolak. Batas isi 512 MiB dan maksimal 20.000 entri. Salinan dan nama di Scripis terpisah dari ZIP asli.

Penerapan memvalidasi paket lagi, menyiapkan file dan memeriksa konflik terlebih dahulu. Penerapan mencoba memulihkan file sebelumnya jika penyalinan gagal. Hindari menghentikan layanan akses atau perangkat selama penyalinan.

## Build dan tes

Pasang JDK 17 atau lebih baru, Android SDK Platform 35, Build Tools 35.0.0, dan Platform Tools. Set `ANDROID_HOME` ke lokasi SDK Android. Gradle Wrapper memverifikasi checksum distribusinya.

```sh
./gradlew :app:assembleRelease :app:lintRelease :app:testReleaseUnitTest
```

Untuk uji perangkat, impor paket sintetis dengan jalur `files/ScripisSmoke/check.txt`, periksa status paket dan menu, lalu uji penyalinan bergantian dengan Shizuku dan iAdb. Gunakan perangkat uji agar hasil tidak bercampur dengan data game harian.

## Verifikasi unduhan

Bandingkan SHA-256 APK dengan nilai di catatan rilis. Sertifikat penandatanganan untuk `dev.scripis` memiliki sidik jari SHA-256 berikut.

```text
d504620d0e54dbdf33d07a6aa27f044305c68ec990d10babe6ea41e6be7c7838
```

<details>
<summary>Penandatanganan untuk pengelola rilis</summary>


Pulihkan `scripis-release.p12` dan file sandinya ke lokasi privat di luar repo, lalu gunakan alias `scripis-release`. Android menerima pembaruan di tempat jika ID aplikasi dan sertifikat penandatanganan sama serta versionCode meningkat.

```sh
"$ANDROID_HOME/build-tools/35.0.0/zipalign" -P 16 -f 4 \
  app/build/outputs/apk/release/app-release-unsigned.apk /tmp/scripis-aligned.apk
"$ANDROID_HOME/build-tools/35.0.0/apksigner" sign \
  --ks /lokasi-privat/scripis-release.p12 --ks-key-alias scripis-release \
  --ks-pass file:/lokasi-privat/scripis-keystore.password \
  --out Scripis.apk /tmp/scripis-aligned.apk
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --verbose --print-certs Scripis.apk
```

Buat GitHub Release publik dengan tag stabil `vMAJOR.MINOR.PATCH` yang cocok dengan `versionName`, lalu unggah APK bertanda tangan. **Pengaturan → Periksa pembaruan** membaca rilis stabil terbaru dari repo ini. Pengguna mengunduh APK melalui halaman rilis dan mengonfirmasi instalasi lewat Android.

Simpan arsip kunci dan sandi di lokasi aman yang terpisah. Jangan unggah keduanya ke GitHub.

</details>

## Lisensi

Copyright © 2026 WynnDev-rill. All Rights Reserved.

Scripis menggunakan [lisensi khusus Source Available](LICENSE). Anda boleh mempelajari kode dan menggunakan aplikasi secara gratis untuk keperluan pribadi nonkomersial. Modifikasi, distribusi ulang, penjualan, penggunaan komersial, dan penerbitan dengan merek lain memerlukan [izin tertulis](https://github.com/WynnDev-rill/Scripis/issues). Komponen pihak ketiga tetap mengikuti lisensi masing-masing.

## Kontribusi

Sertakan versi Scripis, Android, dan layanan akses, langkah reproduksi, serta hasil yang diharapkan dalam laporan masalah. Untuk masalah ZIP, sertakan contoh struktur folder dengan nama file sintetis. Mintalah izin tertulis sebelum mengubah kode. Setelah memperoleh izin, jalankan build, lint, dan tes sebelum membuka pull request.

## Komponen dan aset

- Kotlin, Jetpack Compose dan Material 3 untuk antarmuka, Android Storage Access Framework untuk pemilih ZIP, serta Java untuk pemrosesan arsip dan integrasi layanan.
- [iAdb API](https://github.com/FileContainer/iAdb-api/tree/10e7456a012dbba02f67f429643542d7d3c8c620/release) dari FileContainer. Empat AAR di `app/libs/iadb` berlisensi MIT.
- [Shizuku API](https://github.com/RikkaApps/Shizuku-API) 13.1.5. Lisensi MIT.
- Ikon Scripis dan palet asli. Skill [Ponytail](https://github.com/DietrichGebert/Ponytail) dan [UI UX Pro Max](https://github.com/nextlevelbuilder/ui-ux-pro-max-skill) ada di `.agents/skills`.

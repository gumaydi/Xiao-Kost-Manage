# Xiao Kost Manage

Aplikasi Android manajemen operasional kost yang berjalan lokal tanpa server, dikembangkan oleh **Xiao Systems** (`xiaosystems.id`).

## Unduh Aplikasi

Unduh APK rilis terbaru (Android 8.0 Oreo / API 26+) melalui halaman [GitHub Releases](https://github.com/gumaydi/Xiao-Kost-Manage/releases/latest).

## Tampilan Aplikasi

| Splash Screen | Beranda | Kamar & Filter |
| :---: | :---: | :---: |
| <img src="docs/screenshots/01-splash.png" alt="Splash Screen Xiao Kost Manage" width="220" /> | <img src="docs/screenshots/02-beranda.png" alt="Beranda Xiao Kost Manage" width="220" /> | <img src="docs/screenshots/03-kamar.png" alt="Daftar Kamar & Filter" width="220" /> |
| **Catat Pembayaran** | **Kuitansi & PDF** | **Tentang & Kredit** |
| <img src="docs/screenshots/04-pembayaran.png" alt="Catat Pembayaran" width="220" /> | <img src="docs/screenshots/05-kuitansi.png" alt="Kuitansi Pembayaran & PDF" width="220" /> | <img src="docs/screenshots/06-kredit.png" alt="Halaman Tentang & Kredit" width="220" /> |

## Fitur Utama

- **Identitas Properti & Pengaturan PDF**: Nama kost, pemilik/pengelola, nomor telepon, alamat, rekening transfer, dan catatan kaki otomatis pada dokumen tagihan & nota PDF.
- **Manajemen Kamar**: Kode kamar otomatis, kategori penghuni (*Khusus Putri*, *Khusus Putra*, *Campur / Umum*), filter lantai kustom, fasilitas standar & manual, tarif bulanan berbeda per kamar, dan arsip non-destruktif.
- **Manajemen Penghuni**: Profil lengkap dengan foto lokal (kamera/galeri), pencarian cepat, riwayat sewa, serta tombol langsung ke WhatsApp, simpan kontak, dan telepon.
- **Penyewaan, Booking DP & Paket Masa Kost**: Alur Booking DP → Check-in, batas anggota sesuai kapasitas kamar, tarif kontrak ter-*snapshot*, serta pilihan paket multi-bulan / tahunan dengan dukungan potongan harga.
- **Tagihan & Pembayaran Manual**: Siklus tagihan bulanan konsisten (mendukung tanggal 31 & tahun kabisat), pembayaran cicilan, koreksi pembatalan tertaut, bukti foto serah terima/transfer, serta ekspor & bagikan PDF (`Download/XiaoKostManage`).
- **Saldo Keluar, Laporan & Backup `.kbbak`**: Pencatatan setor ke pemilik / pengeluaran kost, ringkasan arus kas, ekspor CSV laporan, cadangan & pemulihan penuh `.kbbak` via Storage Access Framework, serta opsi reset total **Mulai dari Awal**.

## Teknologi

- **Bahasa & UI**: Kotlin `2.1.0`, Jetpack Compose (BOM `2024.12.01`, Material 3), Navigation Compose
- **Penyimpanan Lokal**: Room SQLite `2.6.1`, DataStore Preferences `1.1.1`, Kotlinx Serialization JSON
- **Minimum SDK**: Android 8.0 (`minSdk 26`), `targetSdk 35`, `compileSdk 35`
- **Build Toolchain**: JDK 21, Gradle `8.11.1`, Android Gradle Plugin `8.7.3`

## Cara Build dari Source

1. Pastikan JDK 21 dan Android SDK 35 terpasang, lalu buat `local.properties` (diabaikan Git):
   ```properties
   sdk.dir=/lokasi/android/sdk
   ```
2. Jalankan unit test, lint, dan build debug APK:
   ```bash
   ./gradlew testProdDebugUnitTest lintProdDebug assembleProdDebug
   ```
   Output APK debug berada di `app/build/outputs/apk/prod/debug/app-prod-debug.apk`.
3. *(Opsional)* Untuk build **Release APK** bertanda tangan (*signed*), buat file `keystore.properties` di luar Git (lihat `.gitignore`) atau atur variabel environment `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, dan `KEY_PASSWORD`:
   ```properties
   storeFile=/lokasi/aman/xiao-kost-release.jks
   storePassword=PASSWORD_KEYSTORE
   keyAlias=xiao-kost-manage
   keyPassword=PASSWORD_KEY
   ```
   Lalu jalankan:
   ```bash
   ./gradlew assembleProdRelease
   ```
   Jangan pernah melakukan commit file `.jks` atau `keystore.properties` ke repository.

## Kredit

Dikembangkan oleh **Xiao Systems** bersama tim pengembang **Universitas Bina Darma**:

- **Ahmad Ghumaydi** — [GitHub](https://github.com/gumaydi) • [Instagram](https://instagram.com/gumaydi)
- **Yeni Natalia**
- **Dwi Margaretta Manihuruk**
- **Zalwanda Vadissa Arla**
- **Rivina Kayla Nazeva**

## Lisensi

Dirilis di bawah lisensi [MIT](LICENSE).

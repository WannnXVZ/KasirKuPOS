# KasirKuPOS

Aplikasi **Point of Sale (POS)** Android *offline-first* untuk operasional kasir dan manajemen gerai UMKM F&B, dibangun dengan **Kotlin**, **Jetpack Compose**, dan **Material 3 Adaptive** (mendukung tampilan ponsel maupun tablet).

---

## Preview

### Palet Warna (Warm Espresso & Caramel)
Tema **Light** dan **Dark** menggunakan palet warna `#3E2522`, `#8C6E63`, `#D3A376`, `#FFE0B2`, dan `#FFF2DF`.

![Palet Warna KasirKuPOS](docs/previews/color-palette.jpg)

### Tampilan Login Tablet
![Preview Login Tablet KasirKuPOS](docs/previews/login-tablet.png)

---

## Fitur Utama

### Mode Staff / Kasir
- **Login PIN 4 Digit & Quick Role Switch:** Masuk sebagai Kasir dengan numpad responsif, serta opsi beralih sementara ke mode Owner tanpa menghilangkan keranjang aktif.
- **Katalog POS & Keranjang:** Pencarian menu, kartu kategori dengan jumlah item, kontrol status ketersediaan (`Tersedia` / `Habis`), pemilih varian & catatan pesanan, serta panel keranjang (*split-screen* di tablet, *bottom sheet* di ponsel).
- **Checkout & Pembayaran:** Mendukung pembayaran **Tunai** (hitung kembalian otomatis), **Transfer Bank**, dan **QRIS Statis** (*full-screen quiet zone*).
- **Riwayat Transaksi:** Pencarian dan filter berdasarkan metode pembayaran (`Tunai`, `Transfer`, `QRIS Statis`, `QRIS Dinamis`), status (`Lunas` / `Void`), dan rentang waktu.

### Mode Owner
- **Manajemen Menu & Kategori:** Tambah/ubah/arsipkan menu, atur grup varian/add-on, unggah foto lokal, dan kelola kategori.
- **Laporan Omzet & Ekspor PDF:** Ringkasan omzet, distribusi metode bayar, produk terlaris, filter per kasir & rentang tanggal kustom, serta ekspor/bagikan laporan **PDF A4**.
- **Void Transaksi:** Pembatalan transaksi dengan alasan tercatat (otomatis mengecualikan transaksi void dari laporan omzet).
- **Pengaturan Gerai & Backup/Restore:** Profil toko, rekening bank, gambar QRIS statis, mode tema (`Light` / `Dark` / `System`), manajemen akun kasir & PIN, serta **Backup/Restore ZIP** lokal.

---

## Keamanan
- **Hashing PIN:** `PBKDF2WithHmacSHA256` (16-byte random salt, constant-time verification) dijalankan di `Dispatchers.Default`.
- **Anti Brute-Force:** `PinAttemptLimiter` menerapkan *cooldown* bertahap (30 detik setelah 5x gagal, 300 detik setelah 10x gagal).
- **RBAC (Owner vs Kasir):** Ditegakkan di layer navigasi (`OwnerOnlyGuard`), ViewModel (`SettingsViewModel`, `MenuManagementViewModel`, `ReportsViewModel`), dan UseCase (`VoidOrderUseCase`).
- **Keamanan Backup & Storage:** Proteksi Zip Slip & Zip Bomb (batas jumlah entri dan ukuran ekstrak), pemeriksaan `PRAGMA quick_check` sebelum restore DB, validasi *canonical path* & *bounds-decoding* pada gambar lokal, serta R8/ProGuard aktif pada build `release`.

---

## Teknologi
- **UI:** Kotlin, Jetpack Compose, Material 3, Material 3 Adaptive (`NavigationBar` & `PosSidebar`)
- **Arsitektur & DI:** MVVM, Hilt, Coroutines & StateFlow, Navigation Compose (Type-safe routes)
- **Data & Media:** Room (SQLite), Coil 3, Android `PdfDocument`, `FileProvider`

---

## Build, Test & Instalasi

```bash
# Build APK debug
./gradlew assembleDebug

# Jalankan unit test
./gradlew testDebugUnitTest

# Build & install langsung ke perangkat/emulator terhubung
./gradlew installDebug
```

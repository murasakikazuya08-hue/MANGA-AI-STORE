# MANGA AI STORE

Aplikasi Android admin-only untuk mengelola operasional toko MANGA AI STORE.

## Status
Fondasi proyek Android awal sudah ditambahkan ke repository. Kode awal menggunakan Kotlin dan Jetpack Compose dengan tema Dark Premium + Neon Cyan.

## Fitur yang direncanakan
- Dashboard ringkasan toko
- Katalog produk dan harga
- Inventori, gudang, pemasok, dan riwayat stok
- Pesanan dan pengiriman
- Pemindaian barcode/QR resi dengan input manual
- Keuangan dan laporan
- Pelacakan status marketplace
- Ekspor laporan XLSX
- Database lokal offline-first dan sinkronisasi cloud otomatis saat online

## Teknologi
- Kotlin
- Jetpack Compose
- Room / SQLite
- WorkManager
- Supabase (backend cloud yang direncanakan)

## Build
Buka proyek ini menggunakan Android Studio dengan JDK 17 dan Android SDK yang sesuai. Gradle wrapper belum disertakan pada tahap scaffold awal.

## Scope
Android dikerjakan terlebih dahulu. Versi Windows ditunda sampai aplikasi Android siap diuji.

## Audit Log

The admin activity log is stored locally in Room database schema version 7. The app records product creation, stock movements, warehouse creation, order creation and status changes, finance entries, shipment archive create/delete, marketplace listing create/update/delete, supplier creation, and stock purchases. Audit log records can be exported to XLSX from the Reports screen.

<!-- build-validation-trigger -->

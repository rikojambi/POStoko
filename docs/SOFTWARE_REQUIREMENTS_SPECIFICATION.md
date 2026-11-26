# Software Requirements Specification — UMKM SmartPOS

Versi dokumen: 1.0  
Tanggal: 2026-11-25  
Status: Disetujui untuk Tahap 1 (Fondasi)

## 1. Tujuan

Membangun aplikasi desktop Point of Sale (POS) untuk UMKM Indonesia yang dapat dipakai sehari-hari, bukan mockup. Seluruh data tersimpan di SQLite lokal, seluruh aksi penting dicatat, dan perhitungan keuangan bersumber dari database.

## 2. Ruang Lingkup

### 2.1 In Scope (keseluruhan proyek)

| Modul | Ringkasan | Tahap |
|---|---|---|
| Autentikasi & RBAC | Login, hash password, role/permission, audit, auto logout | 1, 7 |
| Dashboard | Kartu, grafik, filter periode, angka real dari DB | 1, 6 |
| Master data | Produk, varian, kategori, satuan, supplier, pelanggan | 2 |
| Kasir | Keranjang, barcode, diskon, pajak, multi pembayaran, struk | 3 |
| Inventori | Stok masuk/keluar, opname, transfer, retur, purchase | 4 |
| Keuangan | Kas, shift, pengeluaran, laba rugi, arus kas | 5 |
| Analitik | Tren, rekomendasi stok, anomali, AI opsional | 6 |
| Backup & restore | Online backup API, verifikasi, notifikasi | 7 |
| Distribusi | JAR + installer jpackage dengan JRE | 8 |

### 2.2 In Scope (Tahap 1 — yang diimplementasikan sekarang)

- Maven + Java 21 + JavaFX 21 + SQLite JDBC + HikariCP.
- Skema database lengkap (semua tabel Tahap 1–8 disiapkan) + migration versioning.
- Seed roles, permissions, pengaturan default, dan akun owner pertama.
- Login dengan BCrypt, proteksi brute force, riwayat login, audit log.
- RBAC dasar: owner/admin/manager/kasir/gudang; permission dicek di service layer.
- Auto logout berdasarkan idle time.
- Ganti password + flag `must_change_password`.
- Dashboard awal dengan angka agregat nyata, grafik harian/bulanan, filter periode, tema terang/gelap.
- Shell aplikasi dengan sidebar; menu belum tersedia dinonaktifkan dan diberi tooltip jelas.
- Unit test untuk migration, hash, autentikasi, permission, agregasi dashboard, utilitas uang.

### 2.3 Out of Scope (Tahap 1)

Transaksi kasir, stok, pembelian, retur, laporan lengkap, impor/ekspor, printer, backup, installer, AI. Semua ditandai **Belum tersedia pada Tahap 1** di UI, bukan tombol palsu.

## 3. Actor

| Actor | Deskripsi |
|---|---|
| Owner | Hak penuh, termasuk manajemen user dan hak akses |
| Administrator | Hak penuh operasional + pengaturan |
| Manajer | Laporan, master data, stok, kas, persetujuan retur |
| Kasir | Transaksi, keranjang, struk, shift kasir; **dilarang** melihat laba, pengaturan sistem, menghapus transaksi |
| Petugas Gudang | Stok, pembelian, supplier, produk |

## 4. Functional Requirements (prioritas Tahap 1)

| ID | Requirement | Kriteria penerimaan |
|---|---|---|
| FR-01 | Aplikasi dapat dijalankan dengan Maven | `mvn clean test` dan `mvn javafx:run` sukses |
| FR-02 | Database dibuat otomatis di direktori data pengguna | File DB tidak berada di folder instalasi |
| FR-03 | Migration berjalan sekali dan tercatat | Tabel `schema_migrations` berisi versi yang sudah diterapkan |
| FR-04 | Login username + password | Password diverifikasi dengan BCrypt; plaintext tidak pernah disimpan |
| FR-05 | Akun terkunci sementara setelah 5 gagal | 15 menit lock; audit + history tercatat |
| FR-06 | RBAC | Service menolak aksi tanpa permission; kasir tidak bisa `report.profit.view` |
| FR-07 | Auto logout | Idle > batas konfigurasi (default 15 menit) kembali ke login |
| FR-08 | Ganti password | Password lama diverifikasi, hash baru disimpan, flag dihapus |
| FR-09 | Dashboard angka nyata | Semua kartu dan grafik berasal dari query SQLite, bukan konstanta |
| FR-10 | Filter periode | Hari ini, kemarin, minggu ini, bulan ini, tahun ini, rentang khusus |
| FR-11 | Tema | Terang/gelap bisa diganti dan tersimpan di `app_settings` |
| FR-12 | Audit | Login berhasil/gagal, logout, ganti password, perubahan tema tercatat |

## 5. Non-Functional Requirements

| ID | Kategori | Requirement |
|---|---|---|
| NFR-01 | Kompatibilitas | Java 21 LTS, Windows 10/11, 1366x768 sampai 1920x1080 |
| NFR-02 | Integritas | Foreign key aktif, transaksi ACID, uang disimpan sebagai `INTEGER` rupiah |
| NFR-03 | Keamanan Prepared statement, input divalidasi, audit log, soft delete |
| NFR-04 | Performa | Dashboard query < 500 ms untuk 100 ribu transaksi (dengan index) |
| NFR-05 | Stabilitas | Tidak ada exception yang dibungkam; error ditampilkan + dicatat |
| NFR-06 | Maintainability | Pemisahan layer; controller JavaFX tidak berisi logika bisnis |
| NFR-07 | Bahasa | Bahasa Indonesia, format Rupiah (IDR) |
| NFR-08 | Testing | Minimal 15 skenario otomatis pada Tahap 1 |

## 6. Data & Format

- Mata uang: `long` dalam rupiah (contoh `1500000` = Rp 1.500.000). Tidak ada `double` untuk uang.
- Waktu: ISO-8601 lokal (`yyyy-MM-dd'T'HH:mm:ss`), disimpan sebagai TEXT.
- Tanggal kedaluwarsa: `yyyy-MM-dd`.
- Nomor transaksi: format dikonfigurasi di `app_settings`, default `INV/{yyyyMMdd}/{seq}`.

## 7. Asumsi

- Satu outlet aktif pada versi awal (`outlet_id` sudah disiapkan untuk multi-outlet).
- Tidak ada sinkronisasi cloud sebelum diimplementasikan dan diuji.
- AI API opsional; Tahap 1 tidak mengirim data ke layanan eksternal.

## 8. Status Implementasi Tahap 1

Lihat `DEVELOPMENT_ROADMAP.md` untuk checkbox progres. Fitur di luar Tahap 1 sengaja belum tersedia dan ditandai di antarmuka.

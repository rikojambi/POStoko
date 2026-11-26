# Development Roadmap — UMKM SmartPOS

## Status Global

| Tahap | Nama | Status | Keterangan |
|---|---|---|---|
| 1 | Fondasi aplikasi | ✅ Selesai | Maven, JavaFX, SQLite, migration, login, dashboard awal, test |
| 2 | Master data | ✅ Selesai | Produk + varian, kategori, satuan + konversi, supplier, pelanggan; 25 test lolos |
| 3 | Sistem kasir | ✅ Selesai | Keranjang, transaksi ACID, multi-pembayaran, struk/PDF, hold/resume; 32 test lolos |
| 4 | Inventori | ✅ Selesai | Ledger stok, pembelian + penerimaan, opname, retur; 38 test lolos |
| 5 | Keuangan | ✅ Selesai | Kas/shift, pengeluaran, laba rugi, arus kas; 44 test lolos |
| 6 | Analitik | ✅ Selesai | Tren, produk terlaris, jam sibuk, rekomendasi; 48 test lolos |
| 7 | Penyempurnaan | ✅ Selesai | Pengaturan, user/role, audit viewer, backup/restore SHA-256; 65 test lolos |
| 8 | Distribusi | ✅ Selesai dalam batas lingkungan | Fat JAR + portable bundle + script jpackage; 65 test lolos. EXE/MSI tidak dibangun karena JDK portabel tanpa jpackage |

## Tahap 1 — Fondasi

### Exit Criteria Tahap 1

1. `build-local.bat clean test` sukses tanpa error.
2. Database dibuat otomatis di `%APPDATA%/UMKM SmartPOS/data/smartpos.db`.
3. Login `owner` / `owner123` berhasil (atau password dari env), lalu user diminta ganti password.
4. Dashboard menampilkan angka dari database (nol saat belum ada transaksi) dan tidak menampilkan data dummy.
5. Menu belum tersedia dinonaktifkan/tooltip, bukan tombol yang berubah tampilan tanpa fungsi.

### Status

Selesai. Fondasi tetap dipakai Tahap 2 tanpa regresi pada 19 test awal.

## Tahap 2 — Master Data

**Exit criteria:** CRUD produk + varian + kategori + satuan + konversi + supplier + pelanggan tersimpan di DB, punya test CRUD, dan dashboard mulai menampilkan jumlah produk/stok.

### Checklist

- [x] Model domain: `Category`, `Unit`, `UnitConversion`, `Product`, `ProductVariant`, `Supplier`, `Customer`
- [x] Repository SQLite dengan query nyata, `deleted_at`, dan unique code/SKU yang aman setelah arsip
- [x] Service layer dengan permission check, validasi, dan audit
- [x] Kategori: CRUD, urutan, parent, pencegahan siklus
- [x] Satuan: CRUD, konversi antar satuan, pencegahan deaktivasi satuan yang dipakai produk
- [x] Produk + varian: create/update/archive atomik dalam satu transaksi
- [x] Supplier: CRUD + archive
- [x] Pelanggan: CRUD + archive dengan permission `customer.view`/`customer.manage`
- [x] UI programmatic: tab Master Data (Produk, Kategori, Satuan, Supplier) dan menu Pelanggan
- [x] Form validasi, pencarian/filter, konfirmasi hapus, pesan error
- [x] Menu mengikuti permission; modul Tahap 3–8 tetap disabled/tooltip
- [x] Dashboard: kartu Jumlah Produk, Total Stok, Nilai Stok dari query DB
- [x] `MasterDataCrudTest` dengan SQLite nyata: 6 test CRUD/permission
- [x] `DashboardRepositoryTest` diperbarui untuk jumlah produk/stok
- [x] `build-local.bat clean test`: **25 test, 0 failure, 0 error**
- [x] README dan roadmap diperbarui
- [ ] Verifikasi visual GUI menyeluruh: tidak dapat diselesaikan andal di lingkungan otomatis ini; CRUD dan angka dashboard diverifikasi lewat test SQLite/service nyata
- [ ] Checkpoint Git: workspace bukan repository Git

### Catatan batas Tahap 2

- Import CSV/Excel produk **tidak diimplementasikan** dan bukan bagian dari exit criteria.
- Belum ada ledger stok; stok produk/varian hanya disimpan sebagai nilai master data.
- Belum ada transaksi kasir, pembelian, retur, atau laporan keuangan penuh.

## Tahap 3 — Sistem Kasir

**Exit criteria:** transaksi ACID, stok berkurang atomik, idempotensi, multi pembayaran valid, struk 58/80/A4 + preview + cetak ulang + PDF, riwayat transaksi, hold/resume. Test: sukses mengurangi stok, gagal tidak mengubah stok, double submit ditolak.

### Checklist

- [x] Domain: `CartItem`, `PaymentInput`, `SaleRequest`, `Sale`, `SaleItem`, `SalePayment`, `SaleDetail`, `SaleHold`, `Receipt`
- [x] `SaleRepository`: transaksi, item, pembayaran, riwayat, hold, nomor faktur/hold, idempotensi
- [x] `StockRepository`: ledger `stock_balances`/`stock_movements` + sinkronisasi cache
- [x] `SaleService`: transaksi ACID, pengurangan stok atomik, validasi pembayaran dan idempotensi
- [x] `SaleHoldService`: hold/resume/batal keranjang
- [x] `ReceiptService`, `ReceiptFormatter`, `PdfUtil`: struk 58/80/A4 + PDF tanpa dependency baru
- [x] UI programmatic: `PosView`, `PosViewModel`, `PosController`, preview struk, hold dialog, riwayat + cetak ulang
- [x] Menu Kasir aktif sesuai permission; shortcut keyboard F1/F2/Ctrl+F2/Ctrl+Enter/Delete
- [x] `SaleServiceTest` (6 test) + `PdfUtilTest` (1 test) dengan SQLite/PDF nyata
- [x] `build-local.bat clean test`: **32 test, 0 failure, 0 error**
- [x] README dan roadmap diperbarui
- [ ] Verifikasi visual GUI menyeluruh: tidak dapat diselesaikan andal di lingkungan otomatis ini; alur diverifikasi lewat test SQLite/service nyata
- [ ] Checkpoint Git: workspace bukan repository Git

## Tahap 4 — Inventori

**Exit criteria:** stock movement ledger menjadi satu-satunya jalan perubahan stok; pembelian penerimaan menambah stok; retur mengoreksi stok sesuai kondisi; opname menghasilkan selisih; laporan persediaan.

### Checklist

- [x] Domain: `Purchase`, `PurchaseItem`, `PurchaseDetail`, `PurchaseItemInput`, `StockBalanceRow`, `StockAdjustment`, `StockOpname`, `StockOpnameItem`, `OpnameItemInput`, `SaleReturn`, `SaleReturnItem`, `SaleReturnItemInput`
- [x] Repository: `PurchaseRepository`, `InventoryRepository`, `ReturnRepository` dengan query SQLite nyata
- [x] `StockRepository.totalBalanceWithCache()` untuk saldo awal sebelum ledger ada baris
- [x] `PurchaseService`: buat pesanan, terima sebagian/penuh, validasi batas pesanan, status draft/partial/received
- [x] `InventoryService`: laporan stok, ledger, penyesuaian manual, opname create/complete (sekali)
- [x] `ReturnService`: pengajuan, validasi sisa retur, persetujuan, restock hanya barang `good`
- [x] UI programmatic: `InventoryView`, `InventoryViewModel`, `InventoryController` dengan 4 tab
- [x] Menu Inventori aktif sesuai permission; modul Tahap 5–8 tetap disabled/tooltip
- [x] `InventoryServiceTest` (6 test) dengan SQLite nyata
- [x] `build-local.bat clean test`: **38 test, 0 failure, 0 error**
- [x] README dan roadmap diperbarui
- [ ] Verifikasi visual GUI menyeluruh: tidak dapat diselesaikan andal di lingkungan otomatis ini; alur diverifikasi lewat test SQLite/service nyata
- [ ] Checkpoint Git: workspace bukan repository Git

### Catatan batas Tahap 4

- Import CSV/Excel, POI/OpenPDF/ControlsFX, dan jpackage belum dipakai pada tahap ini (jpackage baru dipakai untuk distributor di Tahap 8).
- Kas/shift dan laporan laba rugi penuh dikerjakan di Tahap 5.
- Opname hanya untuk satu outlet dan belum memakai gudang/warehouse terpisah.
- Pencatatan refund ke `cash_movements` mengikuti modul kas Tahap 5.

## Tahap 5 — Keuangan

**Exit criteria:** buka/tutup shift, selisih kas, kas masuk/keluar, pengeluaran, laba kotor vs laba bersih, arus kas; permission kasir tidak bisa lihat laba.

### Checklist

- [x] Domain: `CashSession`, `CashMovementRow`, `Expense`, `ShiftSummary`, `ProfitReport`, `CashFlowRow`
- [x] Repository: `CashRepository`, `ExpenseRepository`, `FinanceRepository` dengan query SQLite nyata
- [x] `CashService`: buka/tutup shift, rekap tunai/non-tunai/refund/kas keluar, selisih, kas manual, nomor sesi otomatis
- [x] `ExpenseService`: pengeluaran dengan tanggal ISO, validasi, potong kas shift saat metode tunai
- [x] `FinanceService`: laba kotor/bersih dan arus kas; `report.profit.view` dan `report.sales.view` dipaksa
- [x] `ReturnService`: refund disetujui mencatat `cash_movements` bila transaksi memiliki shift
- [x] `PosViewModel`: transaksi kasir otomatis memakai shift aktif kasir
- [x] UI programmatic: `FinanceView`, `FinanceViewModel`, `FinanceController` dengan 3 tab
- [x] Menu Keuangan aktif sesuai permission; modul Tahap 6–8 tetap disabled/tooltip
- [x] `FinanceServiceTest` (6 test) dengan SQLite nyata: shift/selisih, shift ganda, pengeluaran, laba rugi + arus kas, permission kasir, validasi tanggal
- [x] `build-local.bat clean test`: **44 test, 0 failure, 0 error**
- [x] README dan roadmap diperbarui
- [ ] Verifikasi visual GUI menyeluruh: tidak dapat diselesaikan andal di lingkungan otomatis ini; alur diverifikasi lewat test SQLite/service nyata
- [ ] Checkpoint Git: workspace bukan repository Git

### Catatan batas Tahap 5

- Arus kas hanya menghitung kas tunai, refund yang disetujui, dan pengeluaran; transfer/QRIS tidak dianggap kas fisik.
- Belum ada cetak laporan ke PDF/Excel; `report.export` belum dipakai.
- Multi-outlet dan sinkronisasi belum tersedia; semua query memakai `outletId` dari pengaturan.

## Tahap 6 — Analitik

**Exit criteria:** grafik penjualan harian/bulanan dari query agregat, produk terlaris/lambat, jam sibuk, rekomendasi stok statistik, anomali; AI API opsional dengan consent & graceful degradation.

### Checklist

- [x] Domain: `SalesTrendPoint`, `TopProductRow`, `HourlySalesPoint`, `ProductSignal`, `RecommendationRow`, `AnalyticsSnapshot`
- [x] `AnalyticsRepository`: query SQLite nyata untuk tren harian/bulanan, produk terlaris, jam sibuk, dan sinyal stok
- [x] `AnalyticsService`: validasi rentang tanggal `DD/MM/YYYY`, agregasi rekomendasi, audit `ANALYTICS_VIEWED`, dan `analytics.view` dipaksa
- [x] Rekomendasi dari data: restok stok minimum, evaluasi produk tanpa penjualan, kasir ekstra pada jam teramai
- [x] UI programmatic: `AnalyticsView`, `AnalyticsViewModel`, `AnalyticsController` dengan 3 tab dan grafik JavaFX native
- [x] Menu Analitik aktif hanya untuk `analytics.view`; kasir tidak melihat analitik bisnis
- [x] `AnalyticsServiceTest` (4 test) dengan SQLite nyata: agregat harian/bulanan/produk, rekomendasi, tanpa transaksi, dan permission + validasi tanggal
- [x] `build-local.bat clean test`: **48 test, 0 failure, 0 error**
- [x] README dan roadmap diperbarui
- [ ] Verifikasi visual GUI menyeluruh: tidak dapat diselesaikan andal di lingkungan otomatis ini; alur diverifikasi lewat test SQLite/service nyata
- [ ] Checkpoint Git: workspace bukan repository Git

### Catatan batas Tahap 6

- AI API opsional tidak dikerjakan; rekomendasi sepenuhnya deterministik dari data SQLite tanpa jaringan.
- Deteksi anomali statistik belum ada; hanya ambang stok minimum dan produk tanpa penjualan.
- Semua query masih memakai satu `outletId` dari pengaturan; multi-outlet menyusul Tahap 7.
- Ekspor grafik/laporan belum tersedia; `report.export` belum dipakai.

## Tahap 7 — Penyempurnaan

**Exit criteria (yang dikerjakan):** pengaturan toko tervalidasi, manajemen pengguna/role dengan pengamanan owner, penelusuran audit, backup/restore SQLite dengan checksum dan verifikasi integritas, UI administrasi berbasis permission, serta test SQLite nyata.

### Checklist

- [x] Domain: `Outlet`, `SettingItem`, `UserRow`, `RoleRow`, `AuditLogRow`, `BackupRecord`
- [x] Repository: `OutletRepository`, `BackupRepository`, perluasan `UserRepository`, `AuditRepository`, `AppSettingsRepository`
- [x] `SettingsService`: whitelist 12 kunci, validasi nilai, `setAll` transaksional, sinkronisasi profil outlet, audit `SETTINGS_UPDATED`
- [x] `UserManagementService`: create/list/role/status/reset password dengan BCrypt, audit, self-guard, dan minimal satu owner aktif
- [x] `AdminAuditService`: filter tanggal `DD/MM/YYYY`, username, aksi; permission `audit.view` dipaksa
- [x] `BackupService`: `VACUUM INTO`, SHA-256, riwayat, verifikasi `PRAGMA integrity_check`, deteksi tamper, staging restore, audit
- [x] `PendingRestore`: diterapkan sebelum `DatabaseManager` dibuka; checksum staging yang tidak cocok membatalkan restore
- [x] UI programmatic: `AdminView`, `AdminViewModel`, `AdminController` dengan tab Pengaturan, Pengguna, Audit, Cadangan
- [x] Menu Pengaturan aktif sesuai permission admin; tombol pada tab mengikuti permission masing-masing
- [x] `AppContext` dan `SmartPosApplication` di-wire untuk startup restore + pencatatan audit restore
- [x] `SettingsServiceTest` (3 test), `UserManagementServiceTest` (5), `AdminAuditServiceTest` (3), `BackupServiceTest` (6) dengan SQLite nyata
- [x] `build-local.bat clean test`: **65 test, 0 failure, 0 error**
- [x] README dan roadmap diperbarui
- [ ] Verifikasi visual GUI menyeluruh: tidak dapat diselesaikan andal di lingkungan otomatis ini; alur diverifikasi lewat test SQLite/service nyata
- [ ] Checkpoint Git: workspace bukan repository Git

### Catatan batas Tahap 7

- Multi-outlet penuh dan sinkronisasi antarperangkat **tidak diimplementasikan**; semua query masih memakai satu `outletId`.
- Backup/restore berjalan lokal di direktori data aplikasi, bukan API/penyimpanan cloud.
- Restore baru diterapkan saat startup untuk menghindari penimpaan database yang sedang dipakai.
- Ekspor laporan, import CSV/Excel, POI/OpenPDF/ControlsFX, dan AI tidak ditambahkan karena tidak ada fitur yang memakainya.
- Tidak ada optimasi index tambahan di luar schema migrasi awal karena belum ada bukti kebutuhan performa.

## Tahap 8 — Distribusi

**Exit criteria yang dicapai:** artefak JAR benar-benar dapat dijalankan, portable bundle Windows terverifikasi, script EXE/MSI tersedia dengan prasyarat yang jelas, serta panduan instalasi/penggunaan/backup/uninstall tersedia.

### Checklist

- [x] `maven-shade-plugin` 3.6.0 menghasilkan fat JAR berisi aplikasi, SQLite, HikariCP, Jackson, Logback, dan JavaFX 21 + native Windows
- [x] `com.umkm.smartpos.Main` sebagai entry point JAR; `SmartPosApplication` tetap dipakai `javafx:run`
- [x] Manifest terverifikasi: `Main-Class: com.umkm.smartpos.Main`, kelas `SmartPosApplication`, `javafx/application/Application.class`, dan `.dll` JavaFX hadir di JAR
- [x] Smoke test JAR dengan `smartpos.data.dir` terisolasi: migrasi V001/V002, seed owner, proses hidup, database terbentuk
- [x] `scripts/SmartPOS.bat` memeriksa Java 21 dan memilih `javaw` yang bersebelahan dengan `java` yang terverifikasi
- [x] `scripts/build-portable.bat` menghasilkan `dist/smartpos-portable/`; smoke test launcher berhasil membuat database
- [x] `scripts/build-installer.bat` memakai `jpackage` JDK 21 lengkap untuk EXE + MSI, dengan shortcut/menu Windows
- [x] Script installer terverifikasi memberikan pesan jelas ketika `jpackage` tidak ada
- [x] `build-local.bat clean package`: **65 test, 0 failure, 0 error**, `BUILD SUCCESS`
- [x] `docs/DISTRIBUTION.md` dan README diperbarui
- [ ] EXE/MSI tidak dibangun di workspace: JDK portabel hanya memuat `java`, `javac`, `javap` (tanpa `jpackage`/`jlink`); MSI juga memerlukan WiX Toolset 3
- [ ] Verifikasi visual GUI menyeluruh: tidak dapat diselesaikan andal di lingkungan otomatis ini; smoke test runtime + test SQLite/service nyata dipakai
- [ ] Checkpoint Git: workspace bukan repository Git

### Catatan batas Tahap 8

- Peringatan JavaFX `unnamed module` saat menjalankan fat JAR bersifat informatif dan tidak menghalangi aplikasi.
- Tidak ada `module-info.java`; distribusi ditargetkan untuk Windows berbasis classpath agar satu JAR cukup.
- Uninstall EXE/MSI tidak menghapus data di `%APPDATA%\UMKM SmartPOS`; pengguna disarankan backup dulu dari menu Pengaturan.

## Aturan Tiap Tahap

1. Kode benar-benar berfungsi.
2. Build dijalankan.
3. Test dijalankan.
4. Error diperbaiki sebelum lanjut.
5. Integrasi dengan tahap sebelumnya diverifikasi.
6. Dokumentasi diperbarui.
7. Commit/checkpoint dibuat jika Git tersedia.

> Workspace saat ini bukan repository Git, sehingga tidak ada commit/checkpoint Git. Jangan mengklaim tahap berikutnya berfungsi sebelum diimplementasikan dan diuji.

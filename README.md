# UMKM SmartPOS

Aplikasi Point of Sale desktop untuk UMKM Indonesia, dibangun dengan **Java 21 LTS + JavaFX + Maven + SQLite**.

> **Status saat ini: Tahap 8 — Distribusi selesai dalam batas lingkungan.**  
> Build final dan 65 automated test lolos. Tahap 1–7 berfungsi tanpa regresi. Tahap 8 menghasilkan fat JAR berisi JavaFX, portable bundle Windows, dan script installer `jpackage`. EXE/MSI **tidak dibangun di workspace ini** karena JDK portabel tidak menyertakan `jpackage`; script akan memberitahu hal tersebut dengan jelas dan siap dipakai pada JDK 21 lengkap. Multi-outlet penuh, sinkronisasi, AI, import/ekspor laporan, dan POI/OpenPDF/ControlsFX tetap tidak diklaim berfungsi.

---

## 1. Prasyarat

### Opsi A — Komputer dengan Java 21 dan Maven
- JDK 21 (mis. Temurin 21)
- Apache Maven 3.9+
- Sistem operasi Windows 64-bit

### Opsi B — Lingkungan workspace ini
Workspace ini menyediakan JDK dan Maven portabel:

- JDK: `C:\Users\ACER\AppData\Local\Temp\opencode\jdk-21.0.13.1+2`
- Maven: `C:\Users\ACER\AppData\Local\Temp\opencode\apache-maven-3.9.9`
- Jalankan semua perintah Maven lewat `build-local.bat`, yang mengatur `JAVA_HOME` otomatis.

> `java` di PATH sistem mungkin masih Java 17 JRE. Jangan pakai itu untuk build; selalu gunakan `build-local.bat` atau set `JAVA_HOME` ke JDK 21.

---

## 2. Build, test, dan menjalankan aplikasi

Dari folder `E:\VIBE CODING\open17`:

```bat
build-local.bat clean test
```

Hasil terakhir:

```text
Tests run: 65, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Menjalankan GUI:

```bat
build-local.bat javafx:run
```

Membuat JAR dan artefak distribusi:

```bat
build-local.bat clean package
scripts\build-portable.bat
scripts\build-installer.bat
```

JAR mandiri dihasilkan di `target/umkm-smartpos-1.0.0-SNAPSHOT.jar`. JavaFX 21 beserta native Windows sudah termasuk, sehingga cukup Java 21:

```bat
"%JAVA_HOME%\bin\java.exe" -jar target\umkm-smartpos-1.0.0-SNAPSHOT.jar
```

Entry point JAR adalah `com.umkm.smartpos.Main`. Peringatan `Unsupported JavaFX configuration ... unnamed module` normal untuk fat JAR berbasis classpath. Untuk pengembangan tetap gunakan `build-local.bat javafx:run`. Panduan lengkap ada di `docs/DISTRIBUTION.md`.

---

## 3. Login pertama

- Username: `owner`
- Password: `owner123`

Password bawaan **wajib diganti** saat login pertama. Aplikasi akan menampilkan dialog ganti password sebelum masuk ke dashboard.

Password awal dapat diubah lewat environment variable sebelum aplikasi pertama kali dijalankan:

```bat
set SMARTPOS_INITIAL_PASSWORD=passwordAndaSendiri
build-local.bat javafx:run
```

Environment variable hanya dipakai saat user belum ada. Password disimpan sebagai BCrypt cost 10, bukan plaintext.

---

## 4. Lokasi data dan log

Secara default aplikasi menyimpan file di:

```text
%APPDATA%\UMKM SmartPOS\data\smartpos.db
%APPDATA%\UMKM SmartPOS\logs\smartpos.log
```

Untuk pengujian terisolasi, lokasi data dapat diubah dengan system property `smartpos.data.dir` atau dengan mengarahkan environment variable `APPDATA` ke folder sementara sebelum aplikasi dijalankan.

Database dibuat otomatis. Migrasi dijalankan saat startup dan idempoten:

- `V001__initial_schema.sql` — schema lengkap untuk semua modul masa depan
- `V002__seed_reference_data.sql` — roles, permissions, units, kategori, pajak, dan pengaturan awal

Semua nominal uang disimpan sebagai `INTEGER` rupiah. Desimal hanya dipakai saat konversi persentase, lalu dibulatkan ke rupiah.

---

## 5. Yang sudah berfungsi

### Autentikasi & keamanan (Tahap 1)
- Login dengan username/password
- BCrypt password hashing
- Password bawaan wajib diganti
- Lockout 5 percobaan gagal
- Riwayat login (`login_history`)
- Audit log untuk login, logout, perubahan password, tema, dan aksi master data
- RBAC dasar: owner / manajer / kasir / gudang
- Auto logout setelah idle 15 menit (dapat diubah di `app_settings`, key `idle_minutes`)

### Tampilan
- Login dua panel dengan bahasa Indonesia
- Show/hide password
- Ingat username
- Tema terang/gelap yang tersimpan
- Sidebar menampilkan hanya modul yang tersedia untuk akun tersebut, lengkap dengan tooltip alasan akses
- Responsif untuk 1366x768 sampai Full HD
- Navigasi keyboard dasar pada form dan tabel

### Dashboard nyata
Semua angka berasal dari query SQLite, bukan dummy/static:

- Total penjualan dan perbandingan periode sebelumnya
- Jumlah transaksi
- Laba kotor
- Modal terjual / COGS
- Rata-rata transaksi
- Jumlah produk stok hampir habis
- Produk terlaris dan paling lambat
- Ringkasan pembayaran tunai/non-tunai
- Grafik 7 hari dan 12 bulan
- Aktivitas terakhir dari `audit_logs`
- Filter: hari ini, 7 hari, 30 hari, bulan ini, tahun ini, rentang khusus
- **Jumlah produk aktif, total stok, dan nilai stok** dari tabel `products`

### Master data (Tahap 2)
- Menu **Master Data** tersedia sesuai permission; tab: **Produk**, **Kategori**, **Satuan**, **Supplier**
- Menu **Pelanggan** tersedia sesuai permission `customer.view` / `customer.manage`
- Produk: SKU, barcode, nama, kategori, brand, satuan, harga beli/jual/grosir, stok, stok minimum, lokasi, pajak, expiry, aktif/nonaktif
- Varian produk: SKU/barcode sendiri, harga, stok, dan opsi; dibuat/diubah/diarsipkan bersama produk dalam **satu transaksi**
- Kategori: kode, nama, ikon, urutan, induk, aktif/nonaktif; siklus parent dicegah
- Satuan: kode, nama, aktif/nonaktif; konversi antar satuan dengan faktor desimal
- Supplier: kode, nama, alamat, kontak, telepon, email, terminology pembayaran, aktif/nonaktif
- Pelanggan: kode, nama, telepon, email, alamat, tanggal bergabung, tipe, klasifikasi, aktif/nonaktif
- Pencarian/filter daftar, form validasi, konfirmasi hapus, pesan error tampil jelas
- Arsip (soft delete) memakai `deleted_at`; kode/SKU arsip diberi suffix `-ARSIP` agar kode bisa dipakai ulang
- Satuan yang masih dipakai produk tidak bisa dinonaktifkan
- Setiap create/update/archive/conversi dicatat ke `audit_logs`

### Kasir (Tahap 3)
- Menu **Kasir** tersedia sesuai permission `pos.access` / `sale.create`
- Pencarian produk berdasarkan nama, SKU, atau barcode; pilihan varian; jumlah; diskon; pembulatan; catatan
- Keranjang dengan subtotal, pajak dari `tax_rate`, total, dibayar, dan selisih dihitung otomatis
- Multi-pembayaran: tunai, transfer, QRIS, debit, kredit, e-wallet; harga pas bisa ditambahkan sekali klik
- Transaksi **ACID**: simpan sale + item + pembayaran + pengurangan stok dalam satu transaksi database
- Stok tidak cukup, pembayaran tidak cocok, atau kunci idempotensi sama → transaksi ditolak dan di-rollback
- Double submit dicegah oleh `sales.idempotency_key` (UNIQUE)
- Hold/resume keranjang: simpan, lanjutkan, atau batalkan keranjang tertunda
- Struk 58/80/A4: preview teks, cetak ke printer default, simpan PDF (Courier/WinAnsi, tanpa dependency PDF baru)
- Riwayat transaksi dengan pencarian dan cetak ulang struk
- Shortcut: F1 cari produk, F2 keranjang tertunda, Ctrl+F2 tambah item, Ctrl+Enter bayar & simpan, Delete hapus item

### Inventori (Tahap 4)
- Menu **Inventori** tersedia sesuai permission stok/pembelian/retur; tab: **Stok & Pergerakan**, **Pembelian**, **Opname**, **Retur**
- `stock_balances` + `stock_movements` menjadi satu-satunya jalur perubahan stok; `products.stock_quantity` hanya cache
- Laporan stok per produk/varian: saldo, stok minimum, harga beli, harga jual
- Ledger pergerakan stok dengan filter produk, jenis pergerakan, jumlah, saldo setelah, dan keterangan
- Penyesuaian manual wajib alasan; stok negatif ditolak bila `allow_negative_stock=0` (default)
- Pembelian: buat pesanan ke supplier, terima sebagian atau penuh; status `draft` → `partial` → `received`
- Penerimaan menambah stok lewat ledger dengan nomor referensi pembelian; jumlah terima melebihi pesanan ditolak
- Opname: hitung fisik vs sistem, simpan selisih, lalu terapkan sekali ke ledger; opname selesai tidak bisa diproses ulang
- Retur: pengajuan mencatat alasan, kondisi barang, dan refund; persetujuan mengembalikan stok hanya untuk barang `good`
- Retur ganda melebihi jumlah yang dijual ditolak; retur belum disetujui tidak mengubah stok
- Persetujuan retur juga mencatat refund ke `cash_movements` bila transaksi asal memiliki shift aktif

### Keuangan (Tahap 5)
- Menu **Keuangan** tersedia sesuai permission kas/laporan; tab: **Kas & Shift**, **Pengeluaran**, **Laporan**
- Buka shift dengan saldo awal, tutup shift dengan saldo aktual; selisih dihitung dari saldo awal + penjualan tunai − refund − kas keluar
- Nomor sesi kas dibuat otomatis (`SHIFT/{yyyyMMdd}/{seq}`); shift ganda dan penutupan ulang ditolak
- Kas masuk/keluar manual wajib keterangan; transaksi kasir otomatis mengikuti shift aktif kasir
- Pengeluaran operasional menyimpan kategori, keterangan, nominal, tanggal, metode bayar, dan bukti; pengeluaran tunai memotong kas shift saat dibuka
- Laporan laba rugi: penjualan − refund − HPP = laba kotor, dikurangi biaya operasional = laba bersih
- Arus kas harian dihitung dari pembayaran tunai, refund yang disetujui, dan seluruh pengeluaran
- Kasir tidak dapat membuka shift, mengelola pengeluaran, atau melihat laba (`report.profit.view`)

### Analitik (Tahap 6)
- Menu **Analitik** hanya aktif dengan `analytics.view` (owner/administrator/manajer); kasir tidak melihat analitik bisnis
- Tab **Tren Penjualan**: grafik omzet harian pada rentang tanggal dan omzet 6 bulan terakhir dari transaksi SQLite nyata
- Tab **Produk Terlaris**: grafik dan tabel jumlah terjual, omzet, serta laba per produk pada periode pilihan
- Tab **Jam Sibuk & Rekomendasi**: agregat penjualan per jam dan rekomendasi otomatis dari data
- Rekomendasi mencakup restok produk dengan stok di bawah minimum, evaluasi produk tanpa penjualan, dan saran kasir ekstra pada jam teramai
- Grafik memakai JavaFX `LineChart`/`BarChart` bawaan, tanpa dependency tambahan
- Filter tanggal memakai format `DD/MM/YYYY`; rentang terbalik dan format salah ditolak dengan pesan yang ditampilkan di UI

### Administrasi & operasional (Tahap 7)
- Menu **Pengaturan** aktif jika pengguna memiliki `settings.view`, `settings.edit`, `user.manage`, `audit.view`, atau `backup.run`; tab yang tidak diizinkan tetap dapat dibuka tetapi tombolnya dinonaktifkan
- Tab **Pengaturan**: profil outlet (nama, alamat, telepon, email), idle, pajak, kertas struk, stok negatif, format faktur, pembulatan, dan tabel seluruh kunci pengaturan
- Perubahan pengaturan memakai whitelist dan validasi; satu paket invalid tidak menyimpan sebagian nilai; perubahan profil outlet mengikuti transaksi yang sama dan dicatat ke audit `SETTINGS_UPDATED`
- Tab **Pengguna**: daftar user + role, buat user, aktif/nonaktif, ganti role, reset password (wajib ganti saat login berikutnya)
- Pengamanan: dilarang mengubah akun sendiri untuk status/role, dan harus tetap ada satu owner aktif; password disimpan BCrypt
- Tab **Audit**: pencarian log berdasarkan rentang `DD/MM/YYYY`, username, dan aksi; memerlukan `audit.view`
- Tab **Cadangan**: buat cadangan SQLite nyata via `VACUUM INTO`, hitung SHA-256, verifikasi `PRAGMA integrity_check`, tampilkan riwayat, dan deteksi perubahan satu byte
- Pemulihan dimulai lewat **Siapkan pemulihan** setelah verifikasi; berkas ditaruh di staging dan baru diterapkan saat aplikasi dijalankan ulang. Checksum staging yang tidak cocok membatalkan pemulihan
- Semua aksi administrasi penting dicatat ke `audit_logs`

### Kualitas
- Layered architecture: presentation → business → data → database, dengan utility terpisah
- Controller hanya mengikat event/UI; logika ada di ViewModel/service
- Tidak ada dummy data produksi
- Error ditampilkan, bukan diabaikan
- 65 JUnit test mencakup migrasi, parser SQL, BCrypt, login/lockout/RBAC, agregat dashboard, format mata uang, PDF struk, **CRUD + permission master data**, **transaksi kasir + idempotensi + stok atomik**, **pembelian/opname/retur**, **shift kas/pengeluaran/laba rugi/arus kas**, **agregat tren/produk/rekomendasi analitik**, serta **validasi pengaturan, manajemen user, pencarian audit, checksum/restore dengan SQLite nyata**

---

## 6. Batas fitur (di luar Tahap 1–8)

Fitur berikut **tidak diklaim berfungsi**:

| Modul | Status |
|---|---|
| Multi-outlet penuh & sinkronisasi antarperangkat | Belum diimplementasikan; semua query masih memakai satu `outletId` |
| Import CSV/Excel produk | Belum diimplementasikan |
| Ekspor laporan ke PDF/Excel dan `report.export` | Belum diimplementasikan |
| Analitik AI / API eksternal | Belum diimplementasikan; rekomendasi sepenuhnya deterministik |
| POI, OpenPDF, ControlsFX | Belum ditambahkan sebagai dependency |

Schema untuk beberapa modul di atas sudah ada di migrasi awal, tetapi **keberadaan tabel bukan berfungsinya fitur**. Tidak ada menu disabled yang berubah tampilan tanpa alur nyata; pengaturan kini merupakan menu aktif.

---

## 7. Struktur proyek

```text
src/main/java/com/umkm/smartpos/
├── SmartPosApplication.java       # entry point JavaFX
├── app/                          # composition root, session, routing
├── business/                     # auth, audit, dashboard, master, pos, inventory, finance, analytics, settings, admin services
├── data/                         # DatabaseManager, migrations, repositories
├── domain/                       # enum & model
├── presentation/                 # login, shell, dashboard, master, pos, inventory, finance, analytics, admin, common UI
└── util/                         # MoneyUtil, DateTimeUtil, ValidationUtil, AppPaths

src/main/resources/
├── db/migrations/                # V001, V002
├── css/                          # common.css, theme-light.css, theme-dark.css
└── logback.xml

src/test/java/...                 # JUnit 5 tests
scripts/                          # launcher portable, build-portable.bat, build-installer.bat
dist/                             # artefak distribusi yang dihasilkan (portable, installer)
docs/                             # SRS, arsitektur, schema, roadmap, panduan distribusi
build-local.bat                   # wrapper Maven + JDK 21 portabel
```

---

## 8. Troubleshooting

**Error: `JAVA_HOME is not defined correctly`**  
Gunakan `build-local.bat`, atau set `JAVA_HOME` ke JDK 21 penuh (bukan JRE 17).

**Error: `Property busy_timeout does not exist ...`**  
Sudah diperbaiki dengan property JavaBean `busyTimeout` pada `SQLiteDataSource`.

**Dashboard kosong setelah login**  
Itu normal jika belum ada transaksi. Dashboard menampilkan `Rp 0`, `0`, dan placeholder “Belum ada data”. Ini hasil query sebenarnya, bukan bug.

**Master Data tidak muncul di sidebar**  
Menu hanya aktif jika pengguna memiliki salah satu permission: `product.create`, `product.edit`, `product.delete`, `category.manage`, atau `supplier.manage`. Menu Pelanggan memerlukan `customer.view`/`customer.manage`. Menu Pengaturan memerlukan salah satu permission admin (`settings.view`, `settings.edit`, `user.manage`, `audit.view`, `backup.run`).

**Lupa password owner**  
Owner atau administrator lain dapat mereset password melalui menu **Pengaturan → Pengguna → Reset password** selama masih ada akun dengan `user.manage`. Jika tidak ada akun admin yang bisa masuk, hapus database di `%APPDATA%\UMKM SmartPOS\data\smartpos.db`, lalu set `SMARTPOS_INITIAL_PASSWORD` sebelum menjalankan ulang aplikasi.

**Pemulihan tidak langsung terlihat**  
Cadangan yang disiapkan hanya diterapkan saat aplikasi dimulai ulang. Ini disengaja agar database tidak ditimpa selagi koneksi aktif. Jika checksum staging berubah, pemulihan dibatalkan dan berkas staging dihapus.

---

## 9. Ringkasan Tahap 8

- [x] `maven-shade-plugin` menghasilkan fat JAR dengan JavaFX 21 + native Windows
- [x] `com.umkm.smartpos.Main` dipakai sebagai entry point agar JavaFX bisa berjalan dari classpath
- [x] `build-local.bat clean package`: **65 test lolos**, `BUILD SUCCESS`
- [x] Smoke test JAR terisolasi: migrasi, seed owner, jendela hidup, dan database terbentuk
- [x] `scripts\build-portable.bat` menghasilkan `dist/smartpos-portable/`; launcher memeriksa Java 21
- [x] Smoke test portable bundle: `SmartPOS.bat` menjalankan aplikasi dan membuat database
- [x] `scripts\build-installer.bat` siap membuat EXE/MSI dengan `jpackage` JDK 21 lengkap
- [x] Script melaporkan dengan jelas bahwa `jpackage` tidak tersedia di JDK portabel workspace
- [x] `docs/DISTRIBUTION.md` berisi instalasi, first-run, lokasi data, backup, uninstall, dan batas fitur
- [ ] EXE/MSI tidak dihasilkan di workspace ini: JDK portabel tidak memiliki `jpackage`/`jlink`
- [ ] Verifikasi GUI menyeluruh tidak dapat dilakukan andal di lingkungan otomatis; smoke test dan test SQLite/service nyata dipakai sebagai gantinya
- [ ] Checkpoint Git: workspace bukan repository Git

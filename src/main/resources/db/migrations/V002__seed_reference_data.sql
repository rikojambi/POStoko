-- Data referensi awal. Aman dijalankan ulang (INSERT OR IGNORE).
-- Akun owner dibuat oleh DefaultUserSeeder karena password harus di-hash BCrypt.

INSERT OR IGNORE INTO outlets(id, code, name, address, phone, email, is_main, created_at, updated_at)
VALUES (1, 'PUSAT', 'Outlet Utama', '', '', '', 1, '2026-01-01T00:00:00', '2026-01-01T00:00:00');

INSERT OR IGNORE INTO warehouses(id, outlet_id, code, name, location, is_active, created_at, updated_at)
VALUES (1, 1, 'GUDANG-UTAMA', 'Gudang Utama', 'Outlet Utama', 1, '2026-01-01T00:00:00', '2026-01-01T00:00:00');

INSERT OR IGNORE INTO roles(id, code, name, description, is_system, created_at) VALUES
 (1, 'owner', 'Owner', 'Akses penuh termasuk manajemen hak akses', 1, '2026-01-01T00:00:00'),
 (2, 'administrator', 'Administrator', 'Akses penuh operasional dan pengaturan', 1, '2026-01-01T00:00:00'),
 (3, 'manajer', 'Manajer', 'Laporan, master data, stok, dan keuangan', 1, '2026-01-01T00:00:00'),
 (4, 'kasir', 'Kasir', 'Transaksi dan operasi kas harian', 1, '2026-01-01T00:00:00'),
 (5, 'gudang', 'Petugas Gudang', 'Stok dan pembelian', 1, '2026-01-01T00:00:00');

INSERT OR IGNORE INTO permissions(id, code, module, action, description) VALUES
 (1, 'dashboard.view', 'dashboard', 'view', 'Melihat dashboard'),
 (2, 'pos.access', 'pos', 'access', 'Mengakses layar kasir'),
 (3, 'sale.create', 'pos', 'create', 'Membuat transaksi'),
 (4, 'sale.void', 'pos', 'void', 'Membatalkan transaksi dengan otorisasi'),
 (5, 'sale.delete', 'pos', 'delete', 'Menghapus transaksi (ternaik ke audit)'),
 (6, 'sale.receipt.print', 'pos', 'print', 'Mencetak/menyimpan struk'),
 (7, 'product.view', 'product', 'view', 'Melihat produk'),
 (8, 'product.create', 'product', 'create', 'Menambah produk'),
 (9, 'product.edit', 'product', 'edit', 'Mengubah produk'),
 (10, 'product.delete', 'product', 'delete', 'Mengarsipkan produk'),
 (11, 'product.import', 'product', 'import', 'Impor produk dari Excel'),
 (12, 'category.manage', 'product', 'manage', 'Mengelola kategori dan satuan'),
 (13, 'stock.view', 'stock', 'view', 'Melihat stok'),
 (14, 'stock.edit', 'stock', 'edit', 'Menambah/mengurangi/menyesuaikan stok'),
 (15, 'stock.opname', 'stock', 'opname', 'Melakukan stok opname'),
 (16, 'purchase.view', 'purchase', 'view', 'Melihat pembelian'),
 (17, 'purchase.edit', 'purchase', 'edit', 'Membuat dan menerima pembelian'),
 (18, 'supplier.manage', 'supplier', 'manage', 'Mengelola supplier'),
 (19, 'customer.view', 'customer', 'view', 'Melihat pelanggan'),
 (20, 'customer.manage', 'customer', 'manage', 'Mengelola pelanggan'),
 (21, 'return.view', 'return', 'view', 'Melihat retur'),
 (22, 'return.create', 'return', 'create', 'Membuat retur'),
 (23, 'return.approve', 'return', 'approve', 'Menyetujui retur'),
 (24, 'cash.shift', 'cash', 'shift', 'Membuka dan menutup shift kasir'),
 (25, 'cash.view', 'cash', 'view', 'Melihat kas dan pengeluaran'),
 (26, 'expense.manage', 'cash', 'manage', 'Mengelola pengeluaran'),
 (27, 'report.sales.view', 'report', 'view', 'Melihat laporan penjualan'),
 (28, 'report.profit.view', 'report', 'view', 'Melihat laporan keuntungan'),
 (29, 'report.export', 'report', 'export', 'Mengekspor laporan'),
 (30, 'settings.view', 'settings', 'view', 'Melihat pengaturan'),
 (31, 'settings.edit', 'settings', 'edit', 'Mengubah pengaturan sistem'),
 (32, 'user.manage', 'user', 'manage', 'Mengelola pengguna dan hak akses'),
 (33, 'audit.view', 'audit', 'view', 'Melihat audit log'),
 (34, 'backup.run', 'backup', 'run', 'Menjalankan backup dan restore'),
 (35, 'analytics.view', 'analytics', 'view', 'Melihat analitik cerdas');

-- Owner dan administrator: semua permission.
INSERT OR IGNORE INTO role_permissions(role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code IN ('owner', 'administrator');

-- Manajer: semua kecuali pengaturan sensitif dan manajemen user/backup.
INSERT OR IGNORE INTO role_permissions(role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code = 'manajer' AND p.code NOT IN ('settings.edit', 'user.manage', 'backup.run', 'sale.delete');

-- Kasir: transaksi, produk baca, pelanggan baca, shift, struk, dashboard dasar.
INSERT OR IGNORE INTO role_permissions(role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code IN (
 'dashboard.view', 'pos.access', 'sale.create', 'sale.receipt.print',
 'product.view', 'customer.view', 'cash.shift', 'cash.view', 'return.view'
) WHERE r.code = 'kasir';

-- Petugas gudang: stok, produk, pembelian, supplier.
INSERT OR IGNORE INTO role_permissions(role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code IN (
 'dashboard.view', 'product.view', 'product.edit', 'category.manage',
 'stock.view', 'stock.edit', 'stock.opname', 'purchase.view', 'purchase.edit',
 'supplier.manage'
) WHERE r.code = 'gudang';

INSERT OR IGNORE INTO units(id, code, name, is_active, created_at) VALUES
 (1, 'PCS', 'Pieces', 1, '2026-01-01T00:00:00'),
 (2, 'KG', 'Kilogram', 1, '2026-01-01T00:00:00'),
 (3, 'GRAM', 'Gram', 1, '2026-01-01T00:00:00'),
 (4, 'LITER', 'Liter', 1, '2026-01-01T00:00:00'),
 (5, 'ML', 'Mililiter', 1, '2026-01-01T00:00:00'),
 (6, 'DUS', 'Dus', 1, '2026-01-01T00:00:00'),
 (7, 'PACK', 'Pack', 1, '2026-01-01T00:00:00'),
 (8, 'BOTOL', 'Botol', 1, '2026-01-01T00:00:00'),
 (9, 'METER', 'Meter', 1, '2026-01-01T00:00:00');

INSERT OR IGNORE INTO unit_conversions(id, from_unit_id, to_unit_id, factor, created_at) VALUES
 (1, 6, 1, 12, '2026-01-01T00:00:00'),
 (2, 2, 3, 1000, '2026-01-01T00:00:00'),
 (3, 4, 5, 1000, '2026-01-01T00:00:00'),
 (4, 7, 1, 10, '2026-01-01T00:00:00');

INSERT OR IGNORE INTO categories(id, outlet_id, parent_id, code, name, icon, sort_order, is_active, created_at, updated_at) VALUES
 (1, 1, NULL, 'MAKANAN', 'Makanan', 'M', 1, 1, '2026-01-01T00:00:00', '2026-01-01T00:00:00'),
 (2, 1, NULL, 'MINUMAN', 'Minuman', 'B', 2, 1, '2026-01-01T00:00:00', '2026-01-01T00:00:00'),
 (3, 1, NULL, 'RUMAH', 'Kebutuhan Rumah', 'R', 3, 1, '2026-01-01T00:00:00', '2026-01-01T00:00:00'),
 (4, 1, NULL, 'LAIN', 'Lainnya', 'L', 4, 1, '2026-01-01T00:00:00', '2026-01-01T00:00:00');

INSERT OR IGNORE INTO tax_settings(id, outlet_id, name, rate, is_default, is_active, created_at, updated_at)
VALUES (1, 1, 'Tanpa Pajak', 0, 1, 1, '2026-01-01T00:00:00', '2026-01-01T00:00:00');

INSERT OR IGNORE INTO app_settings("key", value, description, updated_at) VALUES
 ('store_name', 'UMKM SmartPOS', 'Nama usaha yang tampil di struk dan aplikasi', '2026-01-01T00:00:00'),
 ('store_address', '', 'Alamat usaha', '2026-01-01T00:00:00'),
 ('store_phone', '', 'Nomor telepon usaha', '2026-01-01T00:00:00'),
 ('store_email', '', 'Email usaha', '2026-01-01T00:00:00'),
 ('theme', 'light', 'Tema aplikasi: light/dark', '2026-01-01T00:00:00'),
 ('idle_minutes', '15', 'Auto logout setelah tidak aktif (menit)', '2026-01-01T00:00:00'),
 ('currency', 'IDR', 'Mata uang', '2026-01-01T00:00:00'),
 ('date_format', 'dd/MM/yyyy', 'Format tanggal', '2026-01-01T00:00:00'),
 ('tax_rate', '0', 'Tarif pajak default (persen)', '2026-01-01T00:00:00'),
 ('rounding_nearest', '0', 'Pembulatan: 0=mati, 100/500/1000', '2026-01-01T00:00:00'),
 ('receipt_paper', '80', 'Ukuran kertas struk: 58/80/A4', '2026-01-01T00:00:00'),
 ('allow_negative_stock', '0', 'Izinkan stok negatif saat transaksi', '2026-01-01T00:00:00'),
 ('inventory_valuation', 'weighted_average', 'Metode valuasi: fifo/weighted_average', '2026-01-01T00:00:00'),
 ('invoice_format', 'INV/{yyyyMMdd}/{seq}', 'Format nomor transaksi', '2026-01-01T00:00:00'),
 ('backup_enabled', '0', 'Backup otomatis aktif atau tidak', '2026-01-01T00:00:00'),
 ('ai_enabled', '0', 'Analitik AI opsional aktif atau tidak', '2026-01-01T00:00:00'),
 ('initialized_at', '2026-01-01T00:00:00', 'Waktu inisialisasi database', '2026-01-01T00:00:00');

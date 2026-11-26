# Database Schema — UMKM SmartPOS

Engine: SQLite 3.x (via Xerial JDBC). Semua nominal uang adalah `INTEGER` rupiah. Waktu adalah TEXT ISO-8601 lokal. Foreign key aktif pada setiap koneksi.

## 1. Migration

| File | Isi |
|---|---|
| `V001__initial_schema.sql` | Seluruh tabel, constraint, dan index (Tahap 1–8 disiapkan) |
| `V002__seed_reference_data.sql` | Role, permission, relasi role-permission, tax default, app settings, outlet & gudang utama |

Tabel `schema_migrations(version TEXT PRIMARY KEY, description TEXT, script_length INTEGER, applied_at TEXT)` menjadi penanda versi.

Akun owner **tidak** dibuat oleh SQL karena password harus di-hash BCrypt. `DefaultUserSeeder` membuatnya setelah migrasi.

## 2. Daftar Tabel

| Tabel | Tujuan | Kolom kunci |
|---|---|---|
| `schema_migrations` | Versioning skema | version, applied_at |
| `outlets` | Multi-outlet (1 aktif di v1) | code, name, is_main |
| `warehouses` | Gudang per outlet | outlet_id, code, name |
| `roles` | Owner, Administrator, Manajer, Kasir, Petugas Gudang | code, is_system |
| `permissions` | Hak akses per modul/aksi | code, module, action |
| `role_permissions` | Relasi role ↔ permission | role_id, permission_id |
| `users` | Akun | username, password_hash, is_active, must_change_password, failed_login_attempts, locked_until |
| `user_roles` | Relasi user ↔ role (bisa banyak) | user_id, role_id |
| `login_history` | Riwayat login | user_id, success, login_at, logout_at |
| `categories` | Kategori + subkategori | parent_id, name, icon, sort_order |
| `units` | Satuan | code, name |
| `unit_conversions` | Konversi (1 dus = 12 pcs) | from_unit_id, to_unit_id, factor |
| `products` | Master produk | sku, barcode, category_id, prices, stock_quantity, min_stock, tax_rate, has_expiry |
| `product_variants` | Varian ukuran/warna | product_id, options_json, prices |
| `product_batches` | Batch/lot + kedaluwarsa | product_id, batch_no, expiry_date, quantity |
| `suppliers` | Supplier | code, name, contact, payment terms |
| `customers` | Pelanggan + loyalty tier | code, customer_type, classification |
| `sales` | Transaksi | invoice_no, customer_id, cashier_id, shift_id, subtotal, discount, tax, total, cost, profit, idempotency_key, status |
| `sale_items` | Detail transaksi | sale_id, product_id, snapshot nama/sku, qty, prices, discount, cost |
| `sale_payments` | Pembayaran (bisa banyak per sale) | sale_id, method, amount, reference_no |
| `sale_holds` | Hold/resume transaksi | cart_json, cashier_id, expires_at |
| `sale_returns` | Retur/refund | sale_id, return_no, reason, supervisor, refund_amount |
| `sale_return_items` | Detail retur | return_id, condition, restocked_quantity |
| `purchases` | PO + penerimaan | supplier_id, purchase_no, status, payment_status, total |
| `purchase_items` | Detail pembelian | quantity_ordered, quantity_received, unit_cost, batch, expiry |
| `stock_movements` | Ledger pergerakan stok (source of truth) | movement_type, signed quantity, balance_after, reference |
| `stock_balances` | Saldo stok per outlet/gudang/produk/batch | UNIQUE(outlet,warehouse,product,variant,batch,expiry) |
| `stock_opname` | Header opname | opname_no, status |
| `stock_opname_items` | Detail selisih opname | system_quantity, actual_quantity, difference |
| `expenses` | Pengeluaran operasional | category, amount, expense_date |
| `cash_sessions` | Shift kasir | opening_cash, expected_cash, actual_cash, difference |
| `cash_movements` | Kas masuk/keluar per shift | type, amount, reference |
| `loyalty_points` | Poin earn/redeem | customer_id, sale_id, balance_after |
| `tax_settings` | Tarif pajak | rate, is_default |
| `audit_logs` | Jejak aktivitas penting | user_id, action, module, details_json |
| `app_settings` | Konfigurasi key-value | key, value |
| `backup_logs` | Hasil backup | file_path, checksum, status |

## 3. Relasi Penting

```
outlets 1──* warehouses
outlets 1──* products
categories 1──* categories (self)
products 1──* product_variants
products 1──* product_batches
users *──* roles (user_roles)
roles *──* permissions (role_permissions)
sales 1──* sale_items
sales 1──* sale_payments
sales 1──0..* sale_returns
purchases 1──* purchase_items
cash_sessions 1──* cash_movements
```

Semua tabel transaksi memiliki `outlet_id` untuk kesiapan multi-outlet. Tidak ada sinkronisasi antar-outlet pada versi awal.

## 4. Konvensi Kolom

| Kolom | Tipe | Arti |
|---|---|---|
| `*_at` / `*_date` | TEXT | ISO-8601 / `yyyy-MM-dd` |
| `*_amount`, `*_price`, `*_cost`, `*_cash` | INTEGER | Rupiah |
| `rate`, `factor`, `tax_rate` | REAL | Persentase/faktor, dibulatkan saat disimpan ke uang |
| `quantity`, `stock_quantity` | INTEGER | Bisa desimal? Tidak untuk v1; satuan kecil (gram/ml) disimpan sebagai integer terkecil |
| `deleted_at` | TEXT NULL | Soft delete; NULL = aktif |
| `status` | TEXT | Enum aplikasi, divalidasi di service layer |

## 5. Indeks

Index dibuat pada: `sales(created_at, status, outlet_id)`, `sales(invoice_no)`, `sales(idempotency_key)`, `sale_items(sale_id)`, `sale_items(product_id)`, `sale_payments(sale_id, method)`, `products(sku, barcode, category_id, is_active)`, `stock_movements(product_id, created_at)`, `stock_movements(reference_type, reference_id)`, `audit_logs(created_at, user_id)`, `login_history(user_id, login_at)`, `customers(phone)`, `suppliers(code)`.

## 6. Integritas Transaksi (Tahap 3)

- Insert `sales` + `sale_items` + `sale_payments` + `stock_movements` + update `stock_balances` dalam **satu transaksi**.
- `idempotency_key` UNIQUE mencegah double-submit.
- Stok diperbarui hanya lewat `stock_movements`, dengan `reference_type='sale'`.
- Jika stok tidak cukup dan `allow_negative_stock=false`, transaksi dibatalkan (rollback).

## 7. Valuasi Persediaan

Konfigurasi `app_settings.inventory_valuation = fifo|weighted_average`. Tahap 4 akan menghitung `cost_amount` sesuai metode yang dipilih. Tahap 1 hanya menyiapkan kolom dan pengaturan.

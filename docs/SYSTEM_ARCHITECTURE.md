# System Architecture — UMKM SmartPOS

## 1. Prinsip Arsitektur

1. **Layered + MVVM.** Presentation (JavaFX View + ViewModel), Business (Service), Data (Repository), Database (Connection/Migration), Utility.
2. **Dependency inward.** Presentation boleh memanggil Business; Business boleh memanggil Data; Data boleh memanggil Database. Sebaliknya dilarang.
3. **Controller tipis.** Controller JavaFX hanya mengikat event ke ViewModel dan mengubah properti UI. Tidak ada query SQL atau perhitungan bisnis di controller.
4. **Semua uang `long` rupiah di domain/DB.** `BigDecimal` hanya dipakai untuk konversi persentase (pajak/diskon) sebelum dibulatkan ke rupiah.
5. **Semua perubahan data penting via service**, yang menjamin validasi, permission, dan audit.
6. **Source of truth stok adalah ledger `stock_movements` + `stock_balances`**, bukan angka di `products.stock_quantity` (kolom tersebut hanya cache tampilan).

## 2. Diagram Layer

```
┌──────────────────────────────────────────────────────────────┐
│ Presentation                                                 │
│  LoginView / LoginController / LoginViewModel                │
│  MainShellView / DashboardView / DashboardViewModel          │
│  ThemeManager, IconFactory, CSS                              │
└───────────────────┬──────────────────────────────────────────┘
                    │ commands + observable properties
┌───────────────────▼──────────────────────────────────────────┐
│ Business Logic                                               │
│  AuthService, DashboardService, PermissionService,           │
│  SessionService, AuditService (akan ditambah modul berikutnya)│
└───────────────────┬──────────────────────────────────────────┘
                    │ repository interfaces / DTO
┌───────────────────▼──────────────────────────────────────────┐
│ Data Access                                                  │
│  UserRepository, DashboardRepository, AuditRepository,       │
│  AppSettingsRepository, LoginHistoryRepository               │
└───────────────────┬──────────────────────────────────────────┘
                    │ JDBC / PreparedStatement / Transaction
┌───────────────────▼──────────────────────────────────────────┐
│ Database                                                     │
│  DatabaseManager (HikariCP + SQLite), MigrationRunner,       │
│  SqlScriptExecutor, DefaultUserSeeder                        │
└───────────────────┬──────────────────────────────────────────┘
                    │ SQLite file di %APPDATA%/UMKM SmartPOS/data
┌───────────────────▼──────────────────────────────────────────┐
│ Utility                                                      │
│  MoneyUtil, DateTimeUtil, ValidationUtil, AppPaths           │
└──────────────────────────────────────────────────────────────┘
```

## 3. Struktur Paket

```
com.umkm.smartpos
├── SmartPosApplication.java     # entry point JavaFX
├── app                          # komposisi objek, routing, sesi, scope aplikasi
│   ├── AppContext.java
│   ├── AppPaths.java
│   ├── SceneRouter.java
│   └── UserSession.java
├── domain
│   ├── model                    # User, AuthenticatedUser, DashboardSummary, dll
│   └── enums                    # Role, PermissionCode, PeriodFilter, PaymentMethod
├── business
│   ├── auth                     # AuthService, PasswordHasher, PermissionService
│   ├── audit                    # AuditService
│   └── dashboard                # DashboardService
├── data
│   ├── DatabaseManager.java
│   ├── MigrationRunner.java
│   ├── SqlScriptExecutor.java
│   ├── DefaultUserSeeder.java
│   └── repository               # UserRepository, DashboardRepository, dll
├── presentation
│   ├── common                   # ThemeManager, IconFactory, UiConstants, FxUtils
│   ├── login                    # LoginView, LoginController, LoginViewModel
│   ├── shell                    # MainShellView, MainShellController
│   └── dashboard                # DashboardView, DashboardController, DashboardViewModel
└── util                         # MoneyUtil, DateTimeUtil, ValidationUtil
```

## 4. Alur Startup

1. `SmartPosApplication.init()` menentukan direktori data dan mengatur properti logging **sebelum** Logback inisialisasi.
2. `start(Stage)` membuat `DatabaseManager` (HikariCP ke file SQLite).
3. `MigrationRunner.migrate()` membaca `db/migrations/V*.sql`, mencatat versi di `schema_migrations`, menjalankan tiap file dalam transaksi.
4. `DefaultUserSeeder.seed()` membuat akun owner pertama jika `users` kosong (password dari env `SMARTPOS_INITIAL_PASSWORD`, default `owner123`, dengan `must_change_password=1`).
5. `AppContext` merakit repository → service → ViewModel.
6. `ThemeManager` membaca `app_settings.theme` dan memasang stylesheet.
7. `SceneRouter.showLogin()` menampilkan layar login.

## 5. Alur Login

```
View → LoginViewModel.login()
     → AuthService.login(username, password)
          → UserRepository.findByUsername()
          → PasswordHasher.matches()
          → cek locked_until / failed_attempts
          → LoginHistoryRepository.record()
          → AuditService.record()
     → UserSession.set(user)
     → SceneRouter.showMainShell()
```

Kegagalan tidak pernah membocorkan apakah username ada atau tidak (pesan generik), tetap mencatat history + audit.

## 6. Threading

- Semua perubahan UI di **JavaFX Application Thread**.
- Query database Tahap 1 ringan dan dijalankan sinkron di FX thread; untuk query berat (laporan/impor) Tahap berikutnya wajib `Task<V>` + `Platform.runLater`.
- Auto logout memakai `Timeline` yang di-reset setiap event user pada `Scene` (filter event handler).

## 7. Keamanan

| Mekanisme | Implementasi |
|---|---|
| Password | BCrypt cost 10 via jBCrypt; plaintext tidak disimpan |
| Brute force | 5 gagal → lock 15 menit; `failed_login_attempts`, `locked_until` |
| RBAC | `PermissionCode` dicek di `AuthService.require()` sebelum aksi bisnis |
| SQL injection | 100% prepared statement, tidak ada string concatenation untuk nilai |
| Audit | `audit_logs` untuk login/logout/ganti password/theme |
| Auto logout | Idle 15 menit (dapat dikonfigurasi di `app_settings`) |
| Sesi kasir | `UserSession` + `cash_sessions` (shift) disiapkan; UI shift Tahap 5 |
| Soft delete | Kolom `deleted_at` pada tabel penting |
| Integritas FK | `PRAGMA foreign_keys = ON` pada setiap koneksi |

## 8. Konfigurasi

Prioritas: system property → environment variable → nilai DB → default.

| Key | Default | Catatan |
|---|---|---|
| `smartpos.data.dir` | `%APPDATA%/UMKM SmartPOS` | Lokasi DB & log |
| `SMARTPOS_INITIAL_PASSWORD` | `owner123` | Hanya dipakai saat seed pertama |
| `app_settings.theme` | `light` | `light`/`dark` |
| `app_settings.idle_minutes` | `15` | Auto logout |
| `app_settings.store_name` | `UMKM SmartPOS` | Dipakai di header/login |

## 9. Strategi Database & Migration

- Satu file SQLite lokal. Format nama migration: `V001__nama.sql`, diurutkan lexicographically.
- Tabel `schema_migrations` menyimpan versi + checksum sederhana (panjang script) + waktu aplikasi.
- Migration dijalankan dalam transaksi; gagal → rollback dan aplikasi tidak start.
- Perubahan skema berikutnya wajib menambah `V002__...`, **tidak boleh mengubah** `V001`.

## 10. Strategi UI

- Programmatic JavaFX (tanpa FXML) agar binding dan navigasi eksplisit serta terstruktur.
- CSS terpisah: `common.css` + `theme-light.css` / `theme-dark.css`.
- `SVGPath` untuk ikon konsisten (tanpa aset bitmap eksternal).
- Layout adaptif: `BorderPane` + `GridPane` dengan `ColumnConstraints` persentase; diuji pada 1366x768 dan 1920x1080.

## 11. Status Tahap 1

Komponen di atas sudah terpasang untuk layer fondasi. Modul transaksi, stok, laporan, printer, backup, dan installer **belum diimplementasikan** dan dinonaktifkan di UI.

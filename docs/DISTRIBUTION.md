# Panduan Distribusi — UMKM SmartPOS

Dokumen ini menjelaskan artefak yang benar-benar dihasilkan Tahap 8 dan batasannya di workspace ini.

## 1. Artefak yang tersedia

| Artefak | Perintah | Lokasi | Prasyarat pemakai |
|---|---|---|---|
| JAR mandiri | `build-local.bat clean package` | `target/umkm-smartpos-1.0.0-SNAPSHOT.jar` | Java 21 atau lebih baru; JavaFX sudah termasuk di JAR |
| Portable bundle | `scripts\build-portable.bat` | `dist/smartpos-portable/` | Java 21 atau lebih baru di PATH |
| Installer EXE | `scripts\build-installer.bat` dengan JDK 21 lengkap | `dist/installer/` | Tidak perlu Java terpasang (JRE dibundel jpackage) |
| Installer MSI | Sama seperti EXE; memerlukan WiX Toolset 3 | `dist/installer/` | Tidak perlu Java terpasang |

`maven-shade-plugin` menghasilkan **fat JAR** berisi kode aplikasi, SQLite, HikariCP, Jackson, Logback, dan JavaFX 21 termasuk native Windows (`.dll`). Entry point JAR adalah `com.umkm.smartpos.Main`, bukan kelas yang `extends Application`, karena JavaFX menolak kelas utama tersebut saat dijalankan dari classpath.

> Peringatan `Unsupported JavaFX configuration: classes were loaded from 'unnamed module ...'` saat menjalankan JAR adalah normal untuk fat JAR berbasis classpath. Aplikasi tetap berjalan.

## 2. Build dan smoke test

Dari folder proyek:

```bat
build-local.bat clean package
```

Hasil terverifikasi: **65 test lolos**, `BUILD SUCCESS`, JAR berisi `Main-Class: com.umkm.smartpos.Main`, kelas `SmartPosApplication`, `javafx/application/Application.class`, dan native JavaFX Windows.

Menjalankan JAR dengan JDK portabel workspace:

```bat
set JAVA_HOME=C:\Users\ACER\AppData\Local\Temp\opencode\jdk-21.0.13.1+2
"%JAVA_HOME%\bin\java.exe" -Dfile.encoding=UTF-8 -jar target\umkm-smartpos-1.0.0-SNAPSHOT.jar
```

Smoke test terisolasi memakai `-Dsmartpos.data.dir=<folder>` berhasil: migrasi V001/V002 dijalankan, akun owner awal dibuat, jendela aplikasi hidup, dan `smartpos.db` terbentuk.

Selama pengembangan, jalankan lewat plugin JavaFX:

```bat
build-local.bat javafx:run
```

## 3. Portable bundle

```bat
scripts\build-portable.bat
```

Folder `dist/smartpos-portable/` berisi:

```text
umkm-smartpos.jar
SmartPOS.bat
PANDUAN.txt
```

`SmartPOS.bat` memeriksa keberadaan Java 21 di PATH sebelum menjalankan aplikasi. Untuk mengarahkan data ke folder lain:

```bat
set SMARTPOS_JVM_ARGS=-Dsmartpos.data.dir=D:\DataToko\SmartPOS
SmartPOS.bat
```

## 4. Installer EXE/MSI

JDK portabel di workspace ini **tidak menyertakan `jpackage.exe` atau `jlink.exe`**, sehingga EXE/MSI tidak dapat dibangun di sini. Script tetap disediakan dan akan memberikan pesan yang jelas bila dijalankan:

```bat
scripts\build-installer.bat --no-build
```

Pada komputer dengan JDK 21 lengkap (mis. Eclipse Temurin 21 yang menyertakan `jpackage`):

```bat
scripts\build-installer.bat
```

- EXE dibuat dengan `--win-shortcut --win-menu`.
- MSI memerlukan WiX Toolset 3; bila tidak ada, jpackage akan mengembalikan error dan script melaporkannya, bukan mengklaim berhasil.
- Keduanya membundel runtime Java, sehingga pengguna akhir tidak perlu memasang Java.

Jika ingin memeriksa ketersediaan tanpa build ulang, gunakan argumen `--no-build`.

## 5. Lokasi data setelah instalasi

Data **tidak** disimpan di folder instalasi:

```text
%APPDATA%\UMKM SmartPOS\data\smartpos.db
%APPDATA%\UMKM SmartPOS\logs\smartpos.log
%APPDATA%\UMKM SmartPOS\backups\
```

Ini berlaku untuk JAR, portable bundle, EXE, dan MSI. Uninstall aplikasi tidak menghapus data; lakukan backup dari menu **Pengaturan → Cadangan** sebelum uninstall jika data ingin disimpan.

## 6. Login pertama

- Username: `owner`
- Password: `owner123` (wajib diganti saat login pertama)
- Environment variable `SMARTPOS_INITIAL_PASSWORD` hanya dipakai saat belum ada user.

## 7. Batas yang tidak diklaim berfungsi

- Multi-outlet penuh dan sinkronisasi antarperangkat belum diimplementasikan.
- Import CSV/Excel, ekspor laporan ke PDF/Excel, POI/OpenPDF/ControlsFX, dan AI belum diimplementasikan.
- Tidak ada `module-info.java`; JAR dijalankan dari classpath. Ini disengaja agar satu berkas JAR cukup untuk Windows.

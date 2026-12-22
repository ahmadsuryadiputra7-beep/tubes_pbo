# GymFlow

Proyek Java untuk pengelolaan membership gym. Proyek ini tidak menggunakan Maven atau Gradle. VS Code memakai `.vscode/settings.json` untuk membaca kode dari `src/`, memuat JAR dari `lib/`, dan menyimpan hasil kompilasi di `bin/`. Folder `bin/` dibuat ulang saat build dan diabaikan oleh Git.

Driver database yang dipakai adalah MySQL Connector/J 8.0.27 (`lib/mysql-connector-java-8.0.27.jar`). Aplikasi menggunakan JDBC untuk mengakses MySQL.

## Struktur kode

| Lokasi | Isi |
| --- | --- |
| `src/gymflow/` | `App` sebagai titik masuk program dan `GymFlowApp` sebagai menu terminal |
| `src/gymflow/config/` | Koneksi MySQL dan pembuatan enam tabel sesuai ERD |
| `src/gymflow/persistence/` | Penyimpanan akun, paket, invoice, pembayaran, dan membership lewat JDBC |
| `src/gymflow/user/` | `User`, `Member`, dan `AdminGym` |
| `src/gymflow/membership/` | `Membership` dan `MembershipPlan` |
| `src/gymflow/payment/` | `Invoice`, pembayaran tunai dan QRIS, serta `MidtransService` |

## Menjalankan program

Gunakan JDK 17 atau lebih baru dan MySQL. Buat database terlebih dahulu:

```sql
CREATE DATABASE IF NOT EXISTS tubes_pbo;
```

Salin [`.env.example`](.env.example) ke `.env` di root proyek, lalu isi pengaturan MySQL sesuai akun lokal:

```sh
cp .env.example .env
```

Kalau perlu membuat admin, buka komentar `GYMFLOW_ADMIN_EMAIL` dan `GYMFLOW_ADMIN_PASSWORD` di `.env`, lalu isi nilainya. Keduanya harus diisi bersamaan dan tidak diperlukan lagi setelah akun tersimpan.

Java membaca variabel lingkungan proses, jadi muat `.env` dari terminal Linux/macOS sebelum menjalankan aplikasi:

```sh
set -a
. ./.env
set +a

javac -cp 'lib/*' -d bin $(find src -name '*.java')
java -cp 'bin:lib/*' gymflow.App
```

Aplikasi membuat tabel `users`, `members`, `membership_plans`, `memberships`, `invoices`, dan `payments` jika belum ada. Tabel `users` versi lama dan datanya akan dipertahankan. Akun lama yang belum punya profil member atau memakai format hash lama tidak otomatis bisa login.

## Alur penggunaan

1. Admin login dan menambahkan paket dengan harga dan durasi.
2. Member mendaftar, login, dan memilih paket aktif untuk membuat invoice yang berlaku 24 jam. Harga dan durasi tersimpan di invoice, terlepas dari perubahan paket setelahnya.
3. Member membayar lewat QRIS simulasi, atau admin mencatat pembayaran tunai dengan nominal yang sama dengan invoice. QRIS tidak menghubungi layanan Midtrans dan tidak memindahkan uang.
4. Setelah invoice lunas, membership mulai aktif. Kalau masih aktif, masa berlaku diperpanjang dari tanggal berakhir sebelumnya. Pada tanggal berakhir, membership sudah tidak aktif.

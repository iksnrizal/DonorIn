# DonorIn

DonorIn adalah sistem desktop/web lokal untuk manajemen donor dan distribusi darah. Aplikasi menggunakan Java 25, Maven, SQLite, JDK HTTP Server, dan antarmuka HTML/CSS/JavaScript vanilla.

## Menjalankan

```bash
mvn package
java -jar target/donorin.jar
```

Server mendengarkan `0.0.0.0:8080`. Port dapat diubah:

```bash
java -jar target/donorin.jar --port 9090
```

Server otomatis membuka satu tab browser setiap kali proses aplikasi dimulai. Untuk menjalankan server tanpa membuka tab:

```bash
java -jar target/donorin.jar --tanpa-browser
```

Server dan antarmuka memang berupa aplikasi web lokal; data tetap disimpan di komputer yang menjalankan server.

## Akun demo

| Peran | ID | Kata sandi |
|---|---|---|
| Admin | STF-0001 | admin123 |
| Petugas Donor | STF-0002 | petugas123 |
| Pendonor | DNR-0001 | pendonor123 |
| Petugas RS | STF-0003 | rs123 |

## Struktur

- `model`: domain, enum, dan pewarisan BloodProduct
- `service`: `SkriningService`, `DonasiService`, `StokService`, `DistribusiService`, `AutentikasiService`
- `repository`: implementasi Repository/DAO SQLite
- `exception`: empat pengecualian bertipe checked
- `util`: database, JSON, hash kata sandi, generator ID, seed data
- `ui`: server HTTP dan handler API
- `src/main/resources/static`: SPA, CSS, ikon, manifest PWA

## Membuka dari HP

Jalankan aplikasi pada laptop, sambungkan HP ke Wi-Fi yang sama, lalu buka alamat yang dicetak konsol, misalnya `http://192.168.1.10:8080`.

PWA dapat ditambahkan ke layar utama, tetapi instalasi penuh memerlukan HTTPS.

## Endpoint utama

- `POST /api/login`
- `GET /api/session`
- `GET /api/dashboard`
- `GET/POST/PUT/DELETE /api/donors`
- `POST /api/donors/{id}/schedule`
- `POST /api/screening`
- `POST /api/donations`
- `GET /api/stock`
- `POST /api/stock/discard-expired`
- `GET /api/stock/export`
- `GET/POST/PUT/DELETE /api/hospitals`
- `GET/POST /api/requests`
- `GET /api/requests/queue`
- `POST /api/distribution/process`
- `GET /api/history`

## Hak akses per peran

| Peran | Fitur yang dapat digunakan |
|---|---|
| Admin | Dashboard, data pendonor, skrining/donasi, stok dan ekspor, data rumah sakit, melihat antrean permintaan, distribusi, seluruh riwayat |
| Petugas Donor | Dashboard, melihat/menambahkan data pendonor, skrining/donasi, seluruh riwayat |
| Pendonor | Melihat profil sendiri, mengajukan jadwal donor, melihat riwayat donasi sendiri |
| Petugas RS | Mengajukan dan melihat permintaan serta antrean rumah sakitnya, melihat riwayat distribusi rumah sakitnya |

Hak akses diperiksa server untuk setiap API; menyembunyikan tab pada antarmuka bukan satu-satunya lapisan pengaman. Peran sesi diambil kembali dari server saat halaman dimuat ulang.

## Tema antarmuka

Mode terang atau malam dapat dipilih melalui tombol tema di layar masuk maupun navigasi. Pilihan pengguna disimpan di browser; tanpa pilihan tersimpan, tema mengikuti pengaturan sistem.

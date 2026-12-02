<div align="center">
  <img src="src/main/resources/static/ikon.svg" alt="Logo DonorIn" width="92">
  <h1>DonorIn</h1>
  <p>Aplikasi desktop untuk mendukung pengelolaan donor dan distribusi darah.</p>

  <a href="https://openjdk.org/"><img src="https://img.shields.io/badge/Java-25-red?logo=openjdk&logoColor=white" alt="Java 25"></a>
  <a href="https://maven.apache.org/wrapper/"><img src="https://img.shields.io/badge/Maven_Wrapper-3.9.15-C71A36?logo=apachemaven&logoColor=white" alt="Maven Wrapper 3.9.15"></a>
  <a href="https://openjfx.io/"><img src="https://img.shields.io/badge/UI-JavaFX-5382A1?logo=java&logoColor=white" alt="JavaFX"></a>
  <a href="https://sqlite.org/"><img src="https://img.shields.io/badge/Database-SQLite-003B57?logo=sqlite&logoColor=white" alt="SQLite"></a>
</div>

## Tentang DonorIn

DonorIn membantu petugas mengelola pendonor, skrining kesehatan, pencatatan donasi, stok produk darah, permintaan darah dari rumah sakit, dan distribusi. Pendonor dapat mengajukan jadwal serta melihat panduan tahap donor.

Aplikasi dibuka sebagai jendela desktop JavaFX. Antarmukanya memakai HTML, CSS, dan JavaScript yang ditampilkan di dalam WebView; server HTTP lokal menyediakan API dan dapat diakses dari perangkat lain dalam jaringan yang sama.

## Fitur utama

| Area | Kemampuan |
|---|---|
| Pendonor | Profil, pengajuan jadwal donor di DonorIn, panduan donor, dan riwayat donasi |
| Skrining dan donasi | Evaluasi kelayakan kesehatan serta pencatatan sesi dan produk darah |
| Stok | Rekap PRC/FFP per golongan darah, pencarian, filter, peringatan kedaluwarsa, dan ekspor CSV |
| Permintaan rumah sakit | Pengajuan permintaan, prioritas, dan pemantauan antrean |
| Distribusi | Pemrosesan permintaan berdasarkan antrean dan ketersediaan stok |
| Akses pengguna | Tampilan dan API dibatasi berdasarkan peran pengguna |
| Tampilan | Tema siang/malam, navigasi sticky berlatar solid, layout responsif, dan label golongan darah ringkas seperti `AB+` |

## Persyaratan

- JDK 25 (bukan hanya JRE).
- Koneksi internet saat build pertama untuk mengunduh Maven dan dependensi.
- Maven tidak perlu dipasang manual; proyek menyediakan Maven Wrapper.

## Build dan jalankan

Linux/macOS:

```bash
./mvnw clean package
java -jar target/donorin.jar
```

Windows:

```bat
mvnw.cmd clean package
java -jar target\donorin.jar
```

Untuk menjalankan langsung dari sumber saat pengembangan:

```bash
./mvnw javafx:run
```

Jendela aplikasi membuka antarmuka DonorIn. Server lokal mendengarkan port `8080`; alamat akses jaringan lokal dicetak di konsol. Tutup jendela aplikasi untuk menghentikan server. Jika port `8080` sedang dipakai, aplikasi memilih port bebas dan mencetak alamat yang digunakan.

### Akun demo

| Peran | ID | Kata sandi |
|---|---|---|
| Admin | `STF-0001` | `admin123` |
| Petugas Donor | `STF-0002` | `petugas123` |
| Pendonor | `DNR-0001` | `pendonor123` |
| Petugas RS | `STF-0003` | `rs123` |

Akun ini untuk pengujian lokal dengan data demo. Jangan gunakan kredensial demo untuk operasional nyata.

## Penyempurnaan terbaru

- Navigasi utama tetap berlatar solid saat halaman digulir, sehingga konten di belakangnya tidak mengganggu keterbacaan.
- Golongan darah ditampilkan dengan simbol, misalnya `AB+` dan `O-`. Nilai enum dan data yang dikirim ke API tetap memakai format internal yang sama.
- Aset antarmuka dikirim dengan kebijakan `no-store` agar perubahan CSS dan JavaScript tidak tertahan oleh cache setelah aplikasi dimulai ulang.
- Validasi terakhir: `./mvnw clean package` berhasil dan seluruh 28 tes lulus. Rincian skenario beserta tangkapan layar tersedia di [laporan validasi](screenshots/validasi-donorin/runtime-validation-report.md).

## Data dan privasi

Database SQLite `donorin.db` dibuat di folder kerja saat aplikasi dijalankan. Database dan hasil build di `target/` dikecualikan dari Git agar data lokal dan artefak mesin tidak ikut diunggah. Jangan commit data pribadi atau kredensial.

## Membuka dari HP

Jalankan DonorIn di komputer, sambungkan HP ke jaringan Wi-Fi yang sama, lalu buka alamat IP dan port yang dicetak aplikasi, misalnya `http://192.168.1.10:8080`. Pemasangan PWA ke layar utama bergantung pada browser; instalasi penuh PWA memerlukan HTTPS.

## Gambaran teknis

- `model`: entitas dan aturan domain, termasuk kompatibilitas produk darah.
- `service`: autentikasi, skrining, donasi, stok, distribusi, dan strategi prioritas.
- `repository`: akses SQLite melalui pola repository.
- `ui`: jendela JavaFX, WebView, dan server HTTP/API lokal.
- `util`: koneksi database, pembacaan/penulisan JSON, hash sandi, generator ID, dan data demo.
- `src/main/resources/static`: antarmuka, stylesheet, ikon, dan manifest.

### Endpoint API utama

| Metode | Endpoint | Kegunaan |
|---|---|---|
| `POST` | `/api/login` | Masuk |
| `GET` | `/api/session` | Informasi sesi aktif |
| `GET` | `/api/dashboard` | Rekap dasbor |
| `GET`, `POST`, `PUT`, `DELETE` | `/api/donors` | Data pendonor |
| `POST` | `/api/donors/{id}/schedule` | Mengajukan jadwal donor |
| `POST` | `/api/screening` | Evaluasi skrining |
| `POST` | `/api/donations` | Mencatat donasi |
| `GET` | `/api/stock` | Melihat stok |
| `POST` | `/api/stock/discard-expired` | Membuang stok kedaluwarsa |
| `GET` | `/api/stock/export` | Ekspor CSV |
| `GET`, `POST`, `PUT`, `DELETE` | `/api/hospitals` | Data rumah sakit |
| `GET`, `POST` | `/api/requests` | Melihat dan mengajukan permintaan |
| `GET` | `/api/requests/queue` | Antrean permintaan |
| `POST` | `/api/distribution/process` | Memproses distribusi |
| `GET` | `/api/history` | Riwayat |

## Anggota Kelompok 11 (D17)

| No. | Nama | NPM |
|---:|---|---:|
| 1 | Muhammad Mufti Faried | `257006111070` |
| 2 | Fasha Octa Ramdani | `257006111076` |
| 3 | Muhammad Ikhsan Alrizal | `257006111086` |

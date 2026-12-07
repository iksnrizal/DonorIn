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
| Pendonor | Pendaftaran mandiri usia 17-60 tahun tanpa data medis di tahap awal, jadwal donor, riwayat donasi, serta klasifikasi status donor dan skrining |
| Skrining dan donasi | Pemilihan pendonor dari daftar, pemeriksaan kelayakan kesehatan, serta pencatatan sesi dan produk darah |
| Stok | Rekap PRC/FFP per golongan darah, ID kantong dan nama pendonor pemilik, pencarian, filter, peringatan kedaluwarsa, dan ekspor CSV |
| Permintaan rumah sakit | Pengajuan permintaan, prioritas, dan pemantauan antrean |
| Distribusi | Pemrosesan antrean atau permintaan tertentu, pemilihan kantong manual yang kompatibel, penolakan beralasan, dan ringkasan alokasi stok |
| Rumah sakit dan staf | Admin mengelola rumah sakit aktif/nonaktif serta membuat akun Admin, Petugas Donor, atau Petugas RS |
| Akses pengguna | Tampilan dan API dibatasi berdasarkan peran pengguna |
| Keamanan akun | Admin pertama dibuat saat setup; staf wajib mengganti kata sandi sementara pada login pertama |
| Tampilan | Tema siang/malam, gaya merah-putih, tipografi sistem modern, navigasi sticky berlatar solid, dan layout responsif |
| Penggunaan awal | Database baru otomatis diisi data contoh terkait dengan stok bervariasi (0, 1, 3, dan 5-10 kantong); Admin pertama tetap dibuat melalui setup lokal |

## Rilis v1.0.1

DonorIn adalah aplikasi desktop JavaFX, bukan APK Android. Rilis v1.0.1 menyediakan JAR Windows x64 serta skrip installer Windows, Linux, dan macOS. Semua platform memerlukan JDK 25. [Buka halaman rilis GitHub](https://github.com/iksnrizal/DonorIn/releases/tag/v1.0.1) untuk mengunduh aset rilis.

## Persyaratan

- JDK 25. Installer Windows akan memasang JDK x64 melalui `winget`; installer Linux/macOS akan mengunduh JDK yang sesuai jika belum tersedia.
- Koneksi internet untuk mengunduh rilis atau, saat build pertama, Maven dan dependensi.
- Maven tidak perlu dipasang manual; proyek menyediakan Maven Wrapper.

## Instalasi otomatis (Windows x64)

Unduh `install.ps1` dari bagian **Assets** pada [rilis v1.0.1](https://github.com/iksnrizal/DonorIn/releases/tag/v1.0.1), lalu jalankan di PowerShell:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\install.ps1
```

Installer memasang Microsoft OpenJDK 25 melalui `winget` jika diperlukan, mengunduh JAR dan memverifikasi SHA-256, lalu memasang aplikasi di `%LOCALAPPDATA%\Programs\DonorIn` dan membuat pintasan di Start Menu. Jika repositori masih privat, autentikasikan GitHub CLI dengan `gh auth login` atau atur `GH_TOKEN`/`GITHUB_TOKEN` dengan izin baca konten. Untuk unduhan tanpa autentikasi, repositori dan rilis harus bersifat publik.

## Instalasi manual (Windows x64)

1. Pasang JDK 25 x64, misalnya dengan `winget install --id Microsoft.OpenJDK.25 --exact`, atau unduh dari [Microsoft Build of OpenJDK](https://learn.microsoft.com/java/openjdk/download).
2. Unduh `DonorIn-v1.0.1-windows-x64.jar` dari bagian **Assets** pada [rilis v1.0.1](https://github.com/iksnrizal/DonorIn/releases/tag/v1.0.1).
3. Buka PowerShell di folder tempat JAR diunduh, lalu jalankan:

```powershell
java -version
java -jar .\DonorIn-v1.0.1-windows-x64.jar
```

Pastikan versi yang tercetak adalah 25. Jendela DonorIn akan terbuka dan database `donorin.db` dibuat pada folder kerja aplikasi.

## Instalasi otomatis (Linux/macOS)

Unduh `install.sh` dari bagian **Assets** pada [rilis v1.0.1](https://github.com/iksnrizal/DonorIn/releases/tag/v1.0.1), lalu jalankan dari Terminal:

```bash
chmod +x ./install.sh
./install.sh
```

Skrip mendeteksi OS dan arsitektur, memasang JDK 25 di direktori pengguna jika belum tersedia, mengunduh sumber rilis v1.0.1, lalu membangun paket JavaFX khusus untuk platform tersebut. Di Linux skrip membuat launcher dan pintasan menu aplikasi; di macOS skrip membuat `DonorIn.app` di `~/Applications`. Instalasi memerlukan koneksi internet. Untuk repositori privat, autentikasikan GitHub CLI dengan `gh auth login` atau atur `GH_TOKEN`/`GITHUB_TOKEN` dengan izin baca konten. Linux memerlukan desktop grafis dan pustaka sistem yang dibutuhkan JavaFX/WebView, termasuk GTK 3.

## Instalasi manual (Linux/macOS)

1. Pasang JDK 25 untuk OS dan arsitektur Anda. Pastikan `java -version` menampilkan versi 25.
2. Clone repositori atau unduh sumber rilis v1.0.1. Dari folder proyek, bangun aplikasi pada komputer tempat aplikasi akan dijalankan:

```bash
./mvnw clean package
```

3. Pasang JAR ke folder pengguna dan jalankan:

```bash
mkdir -p "$HOME/DonorIn"
cp target/donorin.jar "$HOME/DonorIn/donorin.jar"
cd "$HOME/DonorIn"
java -jar ./donorin.jar
```

Build pada komputer tujuan memilih pustaka JavaFX sesuai OS. Database `donorin.db` dibuat di folder `~/DonorIn`. Untuk Linux, pastikan desktop grafis serta pustaka GTK 3/WebView yang diperlukan JavaFX tersedia.

## Build dari sumber

### Windows

```powershell
.\mvnw.cmd clean package
java -jar .\target\donorin.jar
```

Build pertama memerlukan koneksi internet untuk mengunduh Maven dan dependensi. Tutup aplikasi yang sedang berjalan sebelum menjalankan `clean package`, agar JAR tidak terkunci. Jendela DonorIn akan terbuka dan server lokal berjalan pada port `8080`. Jika database belum memiliki ADMIN, setup awal akan meminta nama, username, nomor HP Indonesia, tanggal lahir, kata sandi, dan konfirmasi kata sandi. Server menetapkan peran ADMIN dan menampilkan username setelah setup. Setup hanya dapat dilakukan dari komputer yang menjalankan aplikasi.

Pada penggunaan pertama, database kosong otomatis diisi 10 rumah sakit, 20 pendonor, jadwal donor, riwayat skrining/donasi, stok, permintaan, dan distribusi contoh. ID kantong memakai format ringkas dan unik seperti `BAG-0001`; ID lama dimigrasikan tanpa memutus riwayat distribusi. Tidak ada akun Admin atau kata sandi bawaan; Admin pertama tetap dibuat melalui setup lokal. Database yang sudah berisi data tidak ditambahkan data contoh. Untuk memilih lokasi database sendiri, gunakan `--db <file>`; contoh `java -jar .\target\donorin.jar --db .\data\donorin.db`.

### Linux/macOS

```bash
./mvnw clean package
java -jar target/donorin.jar
```

Untuk menjalankan langsung dari sumber saat pengembangan:

```bash
./mvnw javafx:run
```

Build pertama memerlukan koneksi internet untuk mengunduh Maven dan dependensi. Tutup aplikasi yang sedang berjalan sebelum menjalankan `clean package`, agar JAR tidak terkunci. Server lokal mendengarkan port `8080`; alamat akses jaringan lokal dicetak di konsol. Tutup jendela aplikasi untuk menghentikan server. Jika port `8080` sedang dipakai, aplikasi memilih port bebas dan mencetak alamat yang digunakan.

### Setup admin pertama

Jika belum ada ADMIN, buka aplikasi pada komputer host untuk membuat akun pertama. Isian wajib mencakup username unik, tanggal lahir dengan usia minimal 17 tahun, nomor HP Indonesia, dan kata sandi yang dikonfirmasi. Server menetapkan ID internal dan peran ADMIN; gunakan username yang ditampilkan setelah setup untuk masuk. Kata sandi disimpan sebagai hash dengan salt. Endpoint setup menolak pembuatan ulang setelah ADMIN tersedia.

Setelah masuk, Admin dapat membuat akun Admin, Petugas Donor, atau Petugas RS dari layar Akun Staf. Petugas RS harus ditautkan ke rumah sakit aktif. Username akun staf ditampilkan setelah dibuat; semua peran masuk menggunakan username, bukan ID internal. Kata sandi sementara wajib diganti pada login pertama secara bawaan. Pendonor mendaftar sendiri melalui tautan pada halaman masuk dengan membuat username. Golongan darah dan data medis dilengkapi petugas sebelum skrining.

## Penyempurnaan terbaru

- Performa WebView ditingkatkan dengan tabel stok berpaginasi (50 baris per halaman), indikator muat statis, pemuatan permintaan paralel, serta pembaruan status kedaluwarsa secara massal.
- Daftar permintaan kini memakai satu kueri gabungan untuk data rumah sakit, menghindari kueri tambahan untuk setiap baris.
- Database kosong otomatis mendapat data contoh rumah sakit, pendonor, jadwal, donasi, stok, permintaan, dan distribusi; tidak ada kredensial login bawaan.
- Sesi yang kedaluwarsa mengarahkan pengguna kembali ke halaman masuk dan menampilkan pesan “Sesi berakhir, silakan masuk kembali”.
- Label jenis produk, status, dan prioritas diterjemahkan hanya pada tampilan; nilai enum yang dikirim ke API tetap memakai format internal.
- Tabel stok memfilter kantong tersedia secara bawaan dan merangkum jumlah menurut status. Riwayat ditampilkan sesuai peran.
- Data Pendonor menampilkan klasifikasi donor dan skrining; hasil skrining yang tidak layak tetap tercatat. Tabel stok mencantumkan pemilik kantong, dan Admin dapat memilih kantong kompatibel secara manual untuk permintaan distribusi tertentu.
- Pendonor dapat mengajukan, melihat status, dan membatalkan jadwal. Booking dibatasi dari hari ini sampai 60 hari ke depan di UI maupun API; petugas donor dapat mengonfirmasi atau menolak jadwal.
- Pendaftaran pendonor memvalidasi usia 17-60 tahun; formulir skrining mendukung pencarian pendonor dan menampilkan informasi profil yang relevan.
- Admin dapat mengelola rumah sakit dan akun staf serta memproses atau menolak permintaan distribusi dengan ringkasan hasil dan informasi stok.
- Navigasi utama tetap berlatar solid saat halaman digulir, sehingga konten di belakangnya tidak mengganggu keterbacaan.
- Golongan darah ditampilkan dengan simbol, misalnya `AB+` dan `O-`. Nilai enum dan data yang dikirim ke API tetap memakai format internal yang sama.
- Aset antarmuka dikirim dengan kebijakan `no-store` agar perubahan CSS dan JavaScript tidak tertahan oleh cache setelah aplikasi dimulai ulang.
- Validasi rilis: `.\mvnw.cmd clean package` berhasil dan seluruh 82 tes lulus.

## Data dan privasi

Database SQLite bawaan `donorin-user.db` dibuat di folder kerja dan otomatis diisi data contoh hanya jika tabel utama masih kosong. Database yang telah berisi data dipertahankan. Database lama `donorin.db` tetap dapat dipilih dengan `--db donorin.db`. File database dan hasil build di `target/` dikecualikan dari Git agar data lokal dan artefak mesin tidak ikut diunggah. Jangan commit data pribadi atau kredensial.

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
| `POST` | `/api/login` | Masuk semua peran menggunakan username |
| `POST` | `/api/account/password` | Mengganti kata sandi akun aktif setelah memverifikasi kata sandi lama |
| `GET` | `/api/setup/status` | Status kebutuhan setup admin dan izin setup lokal |
| `POST` | `/api/setup` | Membuat ADMIN pertama satu kali dari komputer lokal |
| `GET` | `/api/session` | Informasi sesi aktif |
| `GET` | `/api/dashboard` | Rekap dasbor |
| `GET` | `/api/lokasi-donor` | Daftar lokasi donor |
| `GET`, `POST` | `/api/donors` | Daftar profil beserta status donor/skrining dan pendaftaran pendonor oleh petugas (usia 17-60 tahun) |
| `POST` | `/api/donors/register` | Pendaftaran mandiri pendonor tanpa data medis; username unik dan peran ditetapkan server |
| `GET`, `PUT`, `DELETE` | `/api/donors/{id}` | Melihat, mengubah, dan menghapus profil pendonor |
| `POST` | `/api/donors/{id}/schedule` | Mengajukan jadwal donor |
| `POST` | `/api/donors/{id}/schedule/cancel` | Membatalkan jadwal aktif milik pendonor |
| `GET` | `/api/schedules` | Daftar jadwal diajukan dan dikonfirmasi untuk ADMIN/PETUGAS_DONOR |
| `POST` | `/api/schedules/{idPendonor}/confirm` | Mengonfirmasi pengajuan jadwal |
| `POST` | `/api/schedules/{idPendonor}/reject` | Menolak pengajuan jadwal |
| `POST` | `/api/screening` | Evaluasi skrining |
| `POST` | `/api/donations` | Mencatat donasi |
| `GET` | `/api/stock` | Melihat stok |
| `POST` | `/api/stock/{idKantong}/reserve` | Mencadangkan kantong tersedia secara manual (ADMIN) |
| `POST` | `/api/stock/{idKantong}/release-reservation` | Melepas cadangan kantong (ADMIN) |
| `POST` | `/api/stock/discard-expired` | Membuang stok kedaluwarsa |
| `GET` | `/api/stock/export` | Ekspor CSV |
| `GET`, `POST` | `/api/hospitals` | Melihat daftar dan menambahkan rumah sakit lengkap (ADMIN) |
| `GET`, `PUT`, `DELETE` | `/api/hospitals/{id}` | Melihat/mengubah status atau menghapus rumah sakit (ADMIN); penghapusan ditolak jika masih terkait pendonor, staf, atau permintaan |
| `GET`, `POST` | `/api/staff` | Daftar dan pembuatan akun Admin/Petugas Donor/Petugas RS (ADMIN) |
| `PUT` | `/api/staff/{id}` | Memperbarui akun staf atau mereset kata sandi sementara (ADMIN) |
| `GET`, `POST` | `/api/requests` | Petugas RS melihat dan mengajukan permintaan untuk rumah sakit akunnya |
| `GET` | `/api/requests/queue` | Antrean; Petugas RS hanya menerima data rumah sakitnya |
| `POST` | `/api/requests/{id}/reject` | Menolak permintaan dengan alasan (ADMIN) |
| `GET` | `/api/distribution/requests/{id}/candidates` | Daftar kantong tersedia yang kompatibel untuk permintaan tertentu (ADMIN) |
| `POST` | `/api/distribution/process` | Memproses permintaan teratas/ID tertentu, atau kantong pilihan melalui `idPermintaan` dan daftar `idKantong` (ADMIN) |
| `GET` | `/api/history` | Riwayat donasi/distribusi; pendonor hanya melihat kantong dan tujuan rumah sakit dari donasinya sendiri |

## Lisensi

DonorIn menggunakan lisensi [MIT](./LICENSE), yang mengizinkan penggunaan, modifikasi, dan distribusi ulang dengan menyertakan pemberitahuan hak cipta dan lisensi. Dependensi pihak ketiga tetap mengikuti lisensi masing-masing.

Panduan alur setup, pembuatan akun, dan batas akses tersedia di [docs/ALUR.md](docs/ALUR.md).

## Anggota Kelompok 11 (D17)

| No. | Nama | NPM |
|---:|---|---:|
| 1 | Muhammad Mufti Faried | `257006111070` |
| 2 | Fasha Octa Ramdani | `257006111076` |
| 3 | Muhammad Ikhsan Alrizal | `257006111086` |

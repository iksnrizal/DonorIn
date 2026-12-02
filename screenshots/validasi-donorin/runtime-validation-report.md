# Laporan Validasi DonorIn

Tanggal: 2 Desember 2026

## Lingkup dan isolasi

Pengujian UI dan API dijalankan pada salinan aplikasi dengan database sementara di `/tmp/donorin-validation-c13257c2/donorin.db`. Database `donorin.db` milik workspace tidak dipakai oleh server validasi.

## Perbaikan penting

- Penghitung ID kini diselaraskan dengan isi database saat aplikasi mulai, termasuk ketika data pendonor sudah ada. Ini mencegah ID `SES`, `BAG`, `DNR`, `REQ`, dan `DST` bertabrakan setelah restart.
- Pemeriksaan stok kedaluwarsa berjalan saat halaman stok dibuka maupun saat kantong dibuang.
- Booking donor tidak lagi mengikat jadwal ke rumah sakit; pendonor melihat DonorIn dan menunggu konfirmasi petugas untuk lokasi serta waktu.
- Perubahan performa UI mengurangi efek blur dan repaint pada WebView; perpindahan tab membatalkan GET lama dan tombol aksi mencegah pengiriman ganda.
- Form skrining menerima nilai hemoglobin desimal dan tetap membatasi nilai sesuai validasi.

## Hasil validasi

| Skenario | Hasil |
|---|---|
| JUnit lintas model, akses peran, pendonor, skrining/donasi, permintaan, dan distribusi | 28/28 lulus |
| Skrining Hb 11 | Ditolak dengan alasan batas hemoglobin |
| Skrining Hb 13,5 dan pencatatan donasi | Lolos; sesi `SES-0002` dan kantong `BAG-0085`/`BAG-0086` tersimpan |
| Permintaan rumah sakit dan distribusi | `REQ-0001` dan `REQ-0002` dipenuhi; catatan distribusi `DST-0001` dan `DST-0002` tersimpan |
| Sinkronisasi ID sesudah restart | Pendonor berlanjut ke `DNR-0017`/`DNR-0018`; urutan permintaan dan distribusi juga berlanjut |
| Buang stok kedaluwarsa | 8 kantong dibuang; `BAG-0061` berubah menjadi `DIBUANG` |
| Ekspor CSV | Endpoint mengembalikan HTTP 200 dan CSV; unduhan browser menghasilkan `rekap-stok.csv` (4.496 byte) |
| Booking pendonor | Jadwal 15 Desember 2026 tersimpan; lokasi ditampilkan sebagai DonorIn dan panduan enam langkah tampil |
| Tema | Tema terang aktif secara default; pergantian ke tema malam dan kembali berhasil |
| Tampilan mobile | Chromium pada lebar CSS 390 px: lebar dokumen dan body sama-sama 390 px, tanpa overflow horizontal |
| Sintaks JavaScript dan whitespace diff | `node --check` dan `git diff --check` lulus |

Penemuan tes VS Code tidak menemukan kelas JUnit secara langsung. Tes tetap dijalankan dengan JUnit Platform Launcher yang tersedia lokal; seluruh 28 tes lulus. Maven dan `javac` tidak tersedia di PATH, sehingga perintah `mvn package` penuh tidak dijalankan. Diagnostik Java Language Server pada berkas Java yang diubah tidak melaporkan kesalahan.

## Screenshot

Semua bukti visual berada di folder ini. Skenario utama:

- [Login dan dasbor admin terang](./01-masuk-light.png), [dasbor admin](./02-dasbor-admin-light.png), [dasbor malam](./03-dasbor-admin-malam.png)
- [Data pendonor](./04-pendonor-admin.png), [skrining layak](./05-skrining-layak.png), [donasi berhasil](./06-donasi-berhasil.png)
- [Form permintaan RS](./07-form-permintaan-rs.png), [permintaan dalam antrean](./08-permintaan-masuk-antrean.png), [antrean admin](./09-antrean-admin.png)
- [Distribusi menunggu](./10-distribusi-menunggu.png), [distribusi selesai](./11-distribusi-selesai.png), [stok darah](./12-stok.png), [stok kedaluwarsa dibuang](./13-stok-kedaluwarsa-dibuang.png)
- [Dashboard pendonor](./14-dasbor-pendonor.png), [kalender booking](./14-kalender-booking-pendonor.png), [booking dan lokasi DonorIn](./15-booking-pendonor-dan-panduan.png), [panduan langkah donor](./16-tahapan-donor-desktop.png), [tampilan mobile 390 px](./17-pendonor-mobile.png), [riwayat pendonor](./18-riwayat-pendonor.png)

## Batas pengujian

Pengujian mencakup alur utama dan skenario lintas peran, bukan benchmark beban atau uji performa kuantitatif. Uji memakai data demo pada database sementara; hasil tidak mengubah data produksi/pengguna.

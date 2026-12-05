# Alur Penggunaan DonorIn

## Setup pertama

1. Jalankan aplikasi pada komputer yang menyimpan database.
2. Jika database belum memiliki Admin, layar setup awal akan meminta nama, nomor HP, tanggal lahir, kata sandi, dan konfirmasi.
3. Server memvalidasi data, menetapkan peran Admin, membuat ID pengguna, dan menyimpan kata sandi dalam bentuk hash dengan salt.
4. Gunakan ID yang ditampilkan untuk masuk. Setup awal ditolak setelah Admin tersedia.

Tidak ada akun, nomor HP, atau kata sandi bawaan. Database demo juga menunggu data dimasukkan melalui aplikasi.

## Pengelolaan rumah sakit

Admin membuka menu **Rumah Sakit** untuk menambah atau mengubah nama instansi, alamat, kota, nomor telepon, dan penanggung jawab. Nama instansi harus unik dan semua kolom wajib diisi. Rumah sakit yang tidak lagi digunakan dapat dinonaktifkan; data dan relasi permintaannya tetap disimpan. Rumah sakit nonaktif tidak tersedia untuk penugasan staf baru maupun pengajuan permintaan.

## Pengelolaan akun staf

Admin membuka **Akun Staf** untuk membuat akun Petugas Donor atau Petugas RS. Isian staf meliputi nama, peran, nomor HP, tanggal lahir, dan kata sandi sementara. Petugas RS harus ditautkan ke rumah sakit yang aktif; satu rumah sakit dapat memiliki banyak petugas. Sistem menormalisasi nomor HP sebelum menyimpan dan menolak tanggal lahir di masa depan atau usia di bawah batas minimum.

Opsi wajib mengganti kata sandi saat login pertama aktif secara bawaan. ID yang dibuat server ditampilkan setelah akun tersimpan agar dapat dicatat. Admin dapat mengubah data atau mereset kata sandi akun melalui menu ini.

Semua peran dapat membuka menu profil di bagian atas aplikasi untuk mengganti kata sandi. Perubahan memerlukan kata sandi lama yang benar, kata sandi baru yang memenuhi panjang minimum, dan konfirmasi yang cocok. Akun dengan status wajib-ganti hanya dapat memakai fungsi ini sampai kata sandi diganti.

## Pendaftaran pendonor

Pendonor memilih **Daftar sebagai pendonor** dari halaman masuk, lalu mengisi nama lengkap, tanggal lahir, jenis kelamin, nomor HP, alamat, dan kata sandi. Peran pendonor ditetapkan oleh server. Golongan darah dan data medis tidak dikumpulkan dalam pendaftaran awal.

Setelah pendaftaran, pendonor masuk menggunakan ID yang diberikan server. Petugas Donor melengkapi data medis melalui menu **Data Pendonor** sebelum melakukan skrining dan mencatat donasi. Pendonor dapat melihat profil dan mengajukan jadwal dari akunnya sendiri.

## Permintaan rumah sakit

Petugas RS dapat melihat dan membuat permintaan untuk rumah sakit yang tertaut pada akunnya. Server menentukan rumah sakit dari sesi pengguna, bukan dari nilai yang dikirim browser. Daftar permintaan, antrean, dan riwayat distribusi untuk Petugas RS dibatasi ke rumah sakit tersebut. Admin memiliki akses pengelolaan sesuai perannya.

## Keamanan dan data

- Jangan menyimpan kredensial atau data pribadi sebagai nilai bawaan di source code, seeder, tes, atau dokumentasi.
- Kata sandi disimpan sebagai hash bersalt dan tidak dikirim kembali dalam respons API.
- Penghapusan rumah sakit dilakukan sebagai penonaktifan agar riwayat dan relasi permintaan tidak rusak.
- Simpan database lokal dengan perlindungan yang sesuai dan jangan mengunggahnya ke repositori.

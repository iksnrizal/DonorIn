# Alur Penggunaan DonorIn

## Setup pertama

1. Jalankan aplikasi pada komputer yang menyimpan database.
2. Jika database belum memiliki Admin, layar setup awal akan meminta nama, username, nomor HP, tanggal lahir, kata sandi, dan konfirmasi.
3. Server memvalidasi data, menetapkan peran Admin, membuat ID internal, dan menyimpan kata sandi dalam bentuk hash dengan salt.
4. Gunakan username yang ditampilkan untuk masuk. Setup awal ditolak setelah Admin tersedia.

Saat pertama kali dijalankan, database kosong otomatis diisi data contoh untuk 10 rumah sakit, 20 pendonor, jadwal, donasi, stok, permintaan, dan distribusi. Database yang sudah berisi data tidak ditambahkan data contoh. Tidak ada akun login atau kata sandi bawaan; akun Admin tetap dibuat melalui setup lokal.

## Pengelolaan rumah sakit

Admin membuka menu **Rumah Sakit** untuk menambah atau mengubah nama instansi, alamat, kota, nomor telepon, dan penanggung jawab. Nama instansi harus unik dan semua kolom wajib diisi. Rumah sakit yang tidak lagi digunakan dapat dinonaktifkan; data dan relasi permintaannya tetap disimpan. Rumah sakit nonaktif tidak tersedia untuk penugasan staf baru maupun pengajuan permintaan.

## Pengelolaan akun staf

Admin membuka **Akun Staf** untuk membuat akun Admin, Petugas Donor, atau Petugas RS. Isian staf meliputi nama, username unik, peran, nomor HP, tanggal lahir, dan kata sandi sementara. Petugas RS harus ditautkan ke rumah sakit yang aktif; satu rumah sakit dapat memiliki banyak petugas. Sistem menormalisasi nomor HP sebelum menyimpan dan menolak tanggal lahir di masa depan atau usia di bawah batas minimum.

Opsi wajib mengganti kata sandi saat login pertama aktif secara bawaan. Username ditampilkan setelah akun tersimpan. Semua peran masuk menggunakan username; ID hanya digunakan sebagai identitas internal. Admin dapat mengubah data atau mereset kata sandi akun melalui menu ini.

Semua peran dapat membuka menu profil di bagian atas aplikasi untuk mengganti kata sandi. Perubahan memerlukan kata sandi lama yang benar, kata sandi baru yang memenuhi panjang minimum, dan konfirmasi yang cocok. Akun dengan status wajib-ganti hanya dapat memakai fungsi ini sampai kata sandi diganti.

## Pendaftaran pendonor

Pendonor memilih **Daftar sebagai pendonor** dari halaman masuk, lalu mengisi nama lengkap, username unik, tanggal lahir, jenis kelamin, nomor HP, alamat, dan kata sandi. Jenis kelamin wajib dipilih antara laki-laki dan perempuan. Peran pendonor ditetapkan oleh server. Golongan darah dan data medis tidak dikumpulkan dalam pendaftaran awal.

Setelah pendaftaran, pendonor masuk menggunakan username yang dibuatnya. Staf dan Admin juga masuk menggunakan username yang dibuat saat setup atau pembuatan akun. Akun lama yang belum mempunyai username akan mendapatkannya otomatis dari nama akun pada saat migrasi; username tersebut dapat dilihat di daftar akun staf atau pendonor. Petugas Donor melengkapi data medis melalui menu **Data Pendonor** sebelum melakukan skrining dan mencatat donasi. Daftar pendonor menampilkan klasifikasi **Sudah donor/Belum donor** dan **Sudah skrining/Belum skrining**; hasil skrining yang tidak layak tetap tercatat sebagai sudah skrining. Pendonor dapat melihat profil dan mengajukan jadwal dari akunnya sendiri.

## Permintaan rumah sakit

Petugas RS dapat melihat dan membuat permintaan untuk rumah sakit yang tertaut pada akunnya. Server menentukan rumah sakit dari sesi pengguna, bukan dari nilai yang dikirim browser. Daftar permintaan, antrean, dan riwayat distribusi untuk Petugas RS dibatasi ke rumah sakit tersebut. Admin memiliki akses pengelolaan sesuai perannya.

## Cadangan stok dan transparansi donasi

Admin dapat mencadangkan kantong berstatus tersedia dari menu **Stok Darah**. Kantong berstatus dicadangkan tidak ikut alokasi distribusi otomatis; cadangannya dapat dilepas kembali selama kantong belum kedaluwarsa. Kantong kedaluwarsa otomatis keluar dari status cadangan.

Tabel stok menampilkan ID kantong dan nama pendonor pemiliknya. Saat memproses antrean, Admin dapat memilih **Distribusi manual** pada permintaan tertentu; aplikasi hanya menawarkan kantong tersedia, belum kedaluwarsa, dan kompatibel dengan permintaan. Distribusi parsial diperbolehkan selama jumlah kantong tidak melebihi sisa kebutuhan.

Pendonor dapat membuka **Tujuan Donasi Saya** pada menu **Riwayat/Laporan** untuk melihat status produk darah yang berasal dari sesi donasinya. Jika sudah disalurkan, rumah sakit tujuan, kota, dan waktu distribusi ditampilkan. Riwayat tersebut hanya memuat kantong milik pendonor yang sedang masuk.

## Keamanan dan data

- Jangan menyimpan kredensial atau data pribadi sebagai nilai bawaan di source code, seeder, tes, atau dokumentasi.
- Kata sandi disimpan sebagai hash bersalt dan tidak dikirim kembali dalam respons API.
- Penghapusan rumah sakit dilakukan sebagai penonaktifan agar riwayat dan relasi permintaan tidak rusak.
- Simpan database lokal dengan perlindungan yang sesuai dan jangan mengunggahnya ke repositori.

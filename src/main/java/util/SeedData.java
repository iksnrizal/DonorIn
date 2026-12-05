package util;

import model.GolonganDarah;
import model.JenisProduk;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;

/** Data contoh yang dimuat otomatis ke database baru. */
public final class SeedData {
    private static final String ID_PETUGAS_DEMO = "STF-DEMO-DONOR";

    private SeedData() {}

    public static void buatJikaKosong(PengelolaDatabase database) {
        try (Connection koneksi = database.getConnection()) {
            koneksi.setAutoCommit(false);
            try {
                if (sudahDiisi(koneksi)) {
                    koneksi.commit();
                    return;
                }
                buatRumahSakit(koneksi);
                buatPetugasDemo(koneksi);
                buatPendonor(koneksi);
                buatRiwayatDonasi(koneksi);
                buatPermintaanDanDistribusi(koneksi);
                koneksi.commit();
            } catch (SQLException | RuntimeException e) {
                try {
                    koneksi.rollback();
                } catch (SQLException kegagalanRollback) {
                    e.addSuppressed(kegagalanRollback);
                }
                if (e instanceof SQLException sql) {
                    throw new IllegalStateException("Gagal membuat data demo", sql);
                }
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membuat data demo", e);
        }
    }

    private static boolean sudahDiisi(Connection koneksi) throws SQLException {
        try (PreparedStatement ps = koneksi.prepareStatement(
                """
                SELECT EXISTS(SELECT 1 FROM rumah_sakit)
                    OR EXISTS(SELECT 1 FROM staf)
                    OR EXISTS(SELECT 1 FROM pendonor)
                    OR EXISTS(SELECT 1 FROM sesi_donasi)
                    OR EXISTS(SELECT 1 FROM skrining_kesehatan)
                    OR EXISTS(SELECT 1 FROM riwayat_skrining)
                    OR EXISTS(SELECT 1 FROM produk_darah)
                    OR EXISTS(SELECT 1 FROM permintaan_darah)
                    OR EXISTS(SELECT 1 FROM catatan_distribusi)
                """)) {
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean(1);
            }
        }
    }

    private static void buatRumahSakit(Connection koneksi) throws SQLException {
        for (int i = 1; i <= 10; i++) {
            String nomor = nomor(i);
            eksekusi(koneksi, """
                INSERT INTO rumah_sakit(id_rumah_sakit,nama,alamat,telepon,kota,nama_penanggung_jawab,aktif)
                VALUES(?,?,?,?,?,?,1)
                """, "HSP-DEMO-" + nomor, "Rumah Sakit Contoh " + nomor,
                "Jl. Kesehatan Contoh No. " + i, "0215550" + String.format("%04d", i),
                "Kota Contoh " + i, "Penanggung Jawab Contoh " + nomor);
        }
    }

    private static void buatPetugasDemo(Connection koneksi) throws SQLException {
        eksekusi(koneksi, """
            INSERT INTO staf(id_staf,nama,username,telepon,tanggal_lahir,peran,hash_kata_sandi,
              id_rumah_sakit,wajib_ganti_kata_sandi)
            VALUES(?,?,?,?,?,?,NULL,NULL,1)
            """, ID_PETUGAS_DEMO, "Petugas Donor Demo", "petugas.donor.demo", "08990000001",
            LocalDate.of(1990, 1, 1).toString(), "PETUGAS_DONOR");
    }

    private static void buatPendonor(Connection koneksi) throws SQLException {
        String[] nama = {
            "Andi Pratama", "Bunga Lestari", "Cahya Nugraha", "Dina Permata",
            "Eko Saputra", "Farah Nabila", "Gilang Ramadhan", "Hana Putri",
            "Indra Wijaya", "Jihan Aprilia", "Kevin Maulana", "Laras Wulandari",
            "Miko Firmansyah", "Nadia Kartika", "Omar Hidayat", "Putri Amelia",
            "Raka Setiawan", "Salsa Maharani", "Tegar Kurniawan", "Utami Sari"
        };
        LocalDate hariIni = LocalDate.now();
        for (int i = 1; i <= nama.length; i++) {
            String nomor = nomor(i);
            String jadwal = i >= 13 && i <= 18 ? hariIni.plusDays(i - 10L).toString() : null;
            String statusJadwal = i >= 13 && i <= 16 ? "DIAJUKAN"
                : i >= 17 && i <= 18 ? "DIKONFIRMASI" : null;
            GolonganDarah golongan = GolonganDarah.values()[(i - 1) % GolonganDarah.values().length];
            LocalDate terakhirDonor = i <= 12 ? hariIni.minusDays(5L + i * 2L) : null;
            eksekusi(koneksi, """
                INSERT INTO pendonor(id_pendonor,nama,telepon,tanggal_lahir,golongan_darah,berat_kg,
                  tanggal_donor_terakhir,jumlah_donor,alamat,tanggal_jadwal,status_jadwal,
                  catatan_jadwal,hash_kata_sandi,id_rumah_sakit,jenis_kelamin,username)
                VALUES(?,?,?,?,?,?,?,?,?,?,?,?,NULL,NULL,?,?)
                """, "DNR-DEMO-" + nomor, nama[i - 1], "08990000" + String.format("%04d", i),
                LocalDate.of(1985 + (i % 15), 1 + ((i - 1) % 12), 1 + ((i - 1) % 27)).toString(),
                golongan.name(), 52.0 + (i % 25), terakhirDonor == null ? null : terakhirDonor.toString(),
                i <= 12 ? 1 : 0, "Jl. Contoh Pendonor No. " + i, jadwal, statusJadwal,
                jadwal == null ? null : "Jadwal donor demo",
                i % 2 == 0 ? "PEREMPUAN" : "LAKI_LAKI", "demo.pendonor" + nomor.toLowerCase(Locale.ROOT));
        }
    }

    private static void buatRiwayatDonasi(Connection koneksi) throws SQLException {
        LocalDate hariIni = LocalDate.now();
        for (int i = 1; i <= 12; i++) {
            String nomor = nomor(i);
            String idSesi = "SES-DEMO-" + nomor;
            LocalDate tanggal = hariIni.minusDays(5L + i * 2L);
            eksekusi(koneksi,
                "INSERT INTO sesi_donasi(id_sesi,id_pendonor,id_petugas,tanggal_sesi) VALUES(?,?,?,?)",
                idSesi, "DNR-DEMO-" + nomor, ID_PETUGAS_DEMO, tanggal.toString());
            eksekusi(koneksi, """
                INSERT INTO skrining_kesehatan(id_skrining,id_sesi,berat_kg,hemoglobin,sistolik,
                  diastolik,punya_penyakit_menular,sedang_sakit,hamil_atau_menyusui)
                VALUES(?,?,?,?,?,?,0,0,0)
                """, "SCR-DEMO-" + nomor, idSesi, 52.0 + (i % 25),
                12.5 + (i % 15) / 10.0, 118 + i % 15, 76 + i % 12);
            for (JenisProduk jenis : JenisProduk.values()) {
                String suffix = jenis == JenisProduk.PRC ? "P" : "F";
                String idKantong = "BAG-DEMO-" + nomor + "-" + suffix;
                String status = statusKantongDemo(i, jenis);
                int volume = jenis == JenisProduk.PRC ? 450 : 250;
                int masaSimpan = jenis == JenisProduk.PRC ? 35 : 365;
                eksekusi(koneksi, """
                    INSERT INTO produk_darah(id_kantong,id_sesi,jenis_produk,golongan_darah,
                      tanggal_pengambilan,tanggal_kedaluwarsa,volume_ml,status)
                    VALUES(?,?,?,?,?,?,?,?)
                    """, idKantong, idSesi, jenis.name(),
                    GolonganDarah.values()[(i - 1) % GolonganDarah.values().length].name(),
                    tanggal.toString(), tanggal.plusDays(masaSimpan).toString(), volume, status);
            }
        }
    }

    private static String statusKantongDemo(int nomorDonor, JenisProduk jenis) {
        if (jenis == JenisProduk.PRC && nomorDonor <= 4) return "TERDISTRIBUSI";
        if (nomorDonor == 5 || nomorDonor == 6) return "DICADANGKAN";
        if (nomorDonor == 12 && jenis == JenisProduk.FFP) return "KEDALUWARSA";
        if (nomorDonor == 11 && jenis == JenisProduk.FFP) return "DIBUANG";
        return "TERSEDIA";
    }

    private static void buatPermintaanDanDistribusi(Connection koneksi) throws SQLException {
        LocalDateTime waktu = LocalDateTime.now();
        for (int i = 1; i <= 10; i++) {
            String nomor = nomor(i);
            boolean terpenuhi = i <= 4;
            GolonganDarah golongan = GolonganDarah.values()[(i - 1) % GolonganDarah.values().length];
            eksekusi(koneksi, """
                INSERT INTO permintaan_darah(id_permintaan,id_rumah_sakit,golongan_darah,jenis_produk,
                  jumlah,jumlah_terpenuhi,prioritas,status,waktu_permintaan,catatan_klinis,alasan_penolakan)
                VALUES(?,?,?,?,1,?,?,?, ?,?,NULL)
                """, "REQ-DEMO-" + nomor, "HSP-DEMO-" + nomor, golongan.name(),
                "PRC", terpenuhi ? 1 : 0,
                i == 5 ? "KRITIS" : i == 6 ? "DARURAT" : "BIASA",
                terpenuhi ? "TERPENUHI" : "MENUNGGU", waktu.minusDays(i).toString(),
                "Kebutuhan darah contoh " + nomor);
            if (terpenuhi) {
                String idKantong = "BAG-DEMO-" + nomor + "-P";
                eksekusi(koneksi, "INSERT INTO catatan_distribusi(id_catatan,id_permintaan,id_kantong,diproses_oleh,waktu_distribusi) VALUES(?,?,?,?,?)",
                    "DST-DEMO-" + nomor, "REQ-DEMO-" + nomor, idKantong, ID_PETUGAS_DEMO,
                    waktu.minusDays(i).toString());
            }
        }
    }

    private static void eksekusi(Connection koneksi, String sql, Object... nilai) throws SQLException {
        try (PreparedStatement ps = koneksi.prepareStatement(sql)) {
            for (int i = 0; i < nilai.length; i++) {
                ps.setObject(i + 1, nilai[i]);
            }
            ps.executeUpdate();
        }
    }

    private static String nomor(int nilai) {
        return String.format("%02d", nilai);
    }
}

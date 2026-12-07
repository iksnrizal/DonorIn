package util;

import model.GolonganDarah;
import model.JenisProduk;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Data contoh yang dimuat otomatis ke database baru. */
public final class SeedData {
    private static final String ID_PETUGAS_CONTOH = "STF-0002";
    private static final String MIGRASI_STOK_BERVARIASI = "stok-contoh-bervariasi-v2";
    private static final int[][] TARGET_STOK_DATASET = {
        {0, 10}, {1, 9}, {3, 8}, {7, 0}, {9, 1}, {10, 3}, {5, 6}, {2, 4}
    };

    private SeedData() {}

    public static void buatJikaKosong(PengelolaDatabase database) {
        try (Connection koneksi = database.getConnection()) {
            koneksi.setAutoCommit(false);
            try {
                buatTabelMigrasi(koneksi);
                if (sudahDiisi(koneksi)) {
                    migrasikanDataContohLama(koneksi);
                    migrasikanIdKantongRingkas(koneksi);
                    koneksi.commit();
                    return;
                }
                buatRumahSakit(koneksi);
                buatPetugasContoh(koneksi);
                buatPendonor(koneksi);
                buatRiwayatDonasi(koneksi);
                buatPermintaanDanDistribusi(koneksi);
                tambahStokDataset(koneksi);
                tandaiMigrasiSelesai(koneksi);
                migrasikanIdKantongRingkas(koneksi);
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

    private static void buatTabelMigrasi(Connection koneksi) throws SQLException {
        try (var statement = koneksi.createStatement()) {
            statement.execute("""
                CREATE TABLE IF NOT EXISTS donorin_seed_migrasi (
                  versi TEXT PRIMARY KEY
                )
                """);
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

    private static void buatPetugasContoh(Connection koneksi) throws SQLException {
        eksekusi(koneksi, """
            INSERT INTO staf(id_staf,nama,username,telepon,tanggal_lahir,peran,hash_kata_sandi,
              id_rumah_sakit,wajib_ganti_kata_sandi)
            VALUES(?,?,?,?,?,?,NULL,NULL,1)
            """, ID_PETUGAS_CONTOH, "Petugas Donor Contoh", "petugas.donor.demo", "08990000001",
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
                """, "DNR-" + String.format("%04d", i), nama[i - 1], "08990000" + String.format("%04d", i),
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
                idSesi, "DNR-" + String.format("%04d", i), ID_PETUGAS_CONTOH, tanggal.toString());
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
        if (nomorDonor == 9 && jenis == JenisProduk.PRC) return "DIBUANG";
        if (nomorDonor == 4 && jenis == JenisProduk.FFP) return "DIBUANG";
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
                    "DST-DEMO-" + nomor, "REQ-DEMO-" + nomor, idKantong, ID_PETUGAS_CONTOH,
                    waktu.minusDays(i).toString());
            }
        }
    }

    private static void migrasikanDataContohLama(Connection koneksi) throws SQLException {
        List<String> idPendonorLama = new ArrayList<>();
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT id_pendonor FROM pendonor WHERE id_pendonor LIKE 'DNR-DEMO-%' ORDER BY id_pendonor");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                idPendonorLama.add(rs.getString(1));
            }
        }

        boolean adaPetugasLama = adaId(koneksi, "staf", "id_staf", "STF-DEMO-DONOR");
        if (!idPendonorLama.isEmpty() || adaPetugasLama) {
            try (var statement = koneksi.createStatement()) {
                statement.execute("PRAGMA defer_foreign_keys = ON");
            }
            int nomorPendonor = 1;
            for (String idLama : idPendonorLama) {
                String idBaru = idTersedia(koneksi, "pendonor", "id_pendonor", "DNR", nomorPendonor);
                nomorPendonor = Integer.parseInt(idBaru.substring(4)) + 1;
                eksekusi(koneksi, "UPDATE pendonor SET id_pendonor=? WHERE id_pendonor=?", idBaru, idLama);
                eksekusi(koneksi, "UPDATE sesi_donasi SET id_pendonor=? WHERE id_pendonor=?", idBaru, idLama);
                eksekusi(koneksi, "UPDATE riwayat_skrining SET id_pendonor=? WHERE id_pendonor=?", idBaru, idLama);
            }

            if (adaPetugasLama) {
                String idBaru = idTersedia(koneksi, "staf", "id_staf", "STF", 2);
                eksekusi(koneksi, "UPDATE staf SET id_staf=? WHERE id_staf=?", idBaru, "STF-DEMO-DONOR");
                eksekusi(koneksi, "UPDATE sesi_donasi SET id_petugas=? WHERE id_petugas=?", idBaru, "STF-DEMO-DONOR");
                eksekusi(koneksi, "UPDATE catatan_distribusi SET diproses_oleh=? WHERE diproses_oleh=?",
                    idBaru, "STF-DEMO-DONOR");
            }
        }
        migrasikanStokDataset(koneksi);
    }

    private static void migrasikanIdKantongRingkas(Connection koneksi) throws SQLException {
        List<String> idLama = new ArrayList<>();
        int nomorBerikutnya = 1;
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT id_kantong FROM produk_darah ORDER BY id_kantong");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String id = rs.getString(1);
                if (id.matches("BAG-\\d{4,}")) {
                    nomorBerikutnya = Math.max(nomorBerikutnya,
                        Integer.parseInt(id.substring(4)) + 1);
                } else {
                    idLama.add(id);
                }
            }
        }

        if (!idLama.isEmpty()) {
            try (var statement = koneksi.createStatement()) {
                statement.execute("PRAGMA defer_foreign_keys = ON");
            }
            for (String idLamaSaatIni : idLama) {
                String idBaru = "BAG-" + String.format("%04d", nomorBerikutnya++);
                eksekusi(koneksi, "UPDATE produk_darah SET id_kantong=? WHERE id_kantong=?",
                    idBaru, idLamaSaatIni);
                eksekusi(koneksi, "UPDATE catatan_distribusi SET id_kantong=? WHERE id_kantong=?",
                    idBaru, idLamaSaatIni);
            }
        }
        PembuatId.sinkronkan("BAG", nomorBerikutnya - 1);
    }

    private static void migrasikanStokDataset(Connection koneksi) throws SQLException {
        if (migrasiSelesai(koneksi)) {
            return;
        }
        if (jumlahProdukContoh(koneksi) > 0) {
            eksekusi(koneksi, """
                UPDATE produk_darah SET status='DIBUANG'
                WHERE id_kantong IN ('BAG-DEMO-09-P','BAG-DEMO-04-F') AND status='TERSEDIA'
                """);
            for (GolonganDarah golongan : GolonganDarah.values()) {
                for (JenisProduk jenis : JenisProduk.values()) {
                    buangStokContohBerlebih(koneksi, golongan, jenis,
                        targetStok(golongan, jenis), LocalDate.now());
                }
            }
            tambahStokDataset(koneksi);
        }
        tandaiMigrasiSelesai(koneksi);
    }

    private static int jumlahProdukContoh(Connection koneksi) throws SQLException {
        try (PreparedStatement ps = koneksi.prepareStatement("""
                SELECT COUNT(*) FROM produk_darah
                WHERE id_kantong LIKE 'BAG-DEMO-%' OR id_kantong LIKE 'BAG-DATA-%'
                """);
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                throw new SQLException("Tidak dapat memeriksa data stok contoh");
            }
            return rs.getInt(1);
        }
    }

    private static void buangStokContohBerlebih(Connection koneksi, GolonganDarah golongan,
                                                 JenisProduk jenis, int target, LocalDate hariIni)
            throws SQLException {
        int kelebihan = jumlahStokTersedia(koneksi, golongan, jenis, hariIni) - target;
        if (kelebihan <= 0) {
            return;
        }
        List<String> idKantongContoh = new ArrayList<>();
        try (PreparedStatement ps = koneksi.prepareStatement("""
                SELECT id_kantong FROM produk_darah
                WHERE golongan_darah=? AND jenis_produk=? AND status='TERSEDIA'
                  AND tanggal_kedaluwarsa>=?
                  AND (id_kantong LIKE 'BAG-DATA-%' OR id_kantong LIKE 'BAG-DEMO-%')
                ORDER BY CASE WHEN id_kantong LIKE 'BAG-DATA-%' THEN 0 ELSE 1 END,
                  id_kantong DESC
                """)) {
            ps.setString(1, golongan.name());
            ps.setString(2, jenis.name());
            ps.setString(3, hariIni.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    idKantongContoh.add(rs.getString(1));
                }
            }
        }
        for (String idKantong : idKantongContoh) {
            if (kelebihan == 0) {
                break;
            }
            eksekusi(koneksi, """
                UPDATE produk_darah SET status='DIBUANG'
                WHERE id_kantong=? AND status='TERSEDIA'
                """, idKantong);
            kelebihan--;
        }
    }

    private static void tambahStokDataset(Connection koneksi) throws SQLException {
        LocalDate hariIni = LocalDate.now();
        for (GolonganDarah golongan : GolonganDarah.values()) {
            for (JenisProduk jenis : JenisProduk.values()) {
                int target = targetStok(golongan, jenis);
                int tersedia = jumlahStokTersedia(koneksi, golongan, jenis, hariIni);
                int tambahan = Math.max(0, target - tersedia);
                if (tambahan == 0) {
                    continue;
                }

                String idSesi = sesiUntukGolongan(koneksi, golongan);
                int volume = jenis == JenisProduk.PRC ? 450 : 250;
                int masaSimpan = jenis == JenisProduk.PRC ? 35 : 365;
                for (int nomor = 1; nomor <= tambahan; nomor++) {
                    String idKantong = "BAG-DATA-" + golongan.name() + "-" + jenis.name() + "-"
                        + String.format("%02d", nomor);
                    eksekusi(koneksi, """
                        INSERT INTO produk_darah(id_kantong,id_sesi,jenis_produk,golongan_darah,
                          tanggal_pengambilan,tanggal_kedaluwarsa,volume_ml,status)
                        VALUES(?,?,?,?,?,?,?,'TERSEDIA')
                        """, idKantong, idSesi, jenis.name(), golongan.name(),
                        hariIni.toString(), hariIni.plusDays(masaSimpan).toString(), volume);
                }
            }
        }
    }

    private static int targetStok(GolonganDarah golongan, JenisProduk jenis) {
        return TARGET_STOK_DATASET[golongan.ordinal()][jenis.ordinal()];
    }

    private static boolean migrasiSelesai(Connection koneksi) throws SQLException {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT 1 FROM donorin_seed_migrasi WHERE versi=?")) {
            ps.setString(1, MIGRASI_STOK_BERVARIASI);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static void tandaiMigrasiSelesai(Connection koneksi) throws SQLException {
        eksekusi(koneksi, "INSERT OR IGNORE INTO donorin_seed_migrasi(versi) VALUES(?)",
            MIGRASI_STOK_BERVARIASI);
    }

    private static int jumlahStokTersedia(Connection koneksi, GolonganDarah golongan,
                                           JenisProduk jenis, LocalDate hariIni) throws SQLException {
        try (PreparedStatement ps = koneksi.prepareStatement("""
                SELECT COUNT(*) FROM produk_darah
                WHERE golongan_darah=? AND jenis_produk=? AND status='TERSEDIA'
                  AND tanggal_kedaluwarsa>=?
                """)) {
            ps.setString(1, golongan.name());
            ps.setString(2, jenis.name());
            ps.setString(3, hariIni.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Tidak dapat menghitung stok darah");
                }
                return rs.getInt(1);
            }
        }
    }

    private static String sesiUntukGolongan(Connection koneksi, GolonganDarah golongan) throws SQLException {
        try (PreparedStatement ps = koneksi.prepareStatement("""
                SELECT s.id_sesi FROM sesi_donasi s
                JOIN pendonor p ON p.id_pendonor=s.id_pendonor
                WHERE p.golongan_darah=?
                ORDER BY s.id_sesi LIMIT 1
                """)) {
            ps.setString(1, golongan.name());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Tidak ada sesi donor untuk golongan " + golongan.getLabel());
                }
                return rs.getString(1);
            }
        }
    }

    private static boolean adaId(Connection koneksi, String tabel, String kolom, String id)
            throws SQLException {
        try (PreparedStatement ps = koneksi.prepareStatement(
                "SELECT 1 FROM " + tabel + " WHERE " + kolom + "=?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static String idTersedia(Connection koneksi, String tabel, String kolom,
                                     String awalan, int nomorAwal) throws SQLException {
        for (int nomor = nomorAwal; ; nomor++) {
            String id = awalan + "-" + String.format("%04d", nomor);
            if (!adaId(koneksi, tabel, kolom, id)) {
                return id;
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

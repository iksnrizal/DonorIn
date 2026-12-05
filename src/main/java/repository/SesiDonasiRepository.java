package repository;

import model.GolonganDarah;
import model.Pendonor;
import model.PetugasDonor;
import model.SesiDonasi;
import model.SkriningKesehatan;
import util.PengelolaDatabase;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class SesiDonasiRepository implements Repository<SesiDonasi> {
    private static final String QUERY_SESI = """
        SELECT s.id_sesi AS sesi_id, s.tanggal_sesi AS sesi_tanggal,
               p.id_pendonor AS pendonor_id, p.nama AS pendonor_nama,
               p.telepon AS pendonor_telepon, p.tanggal_lahir AS pendonor_tanggal_lahir,
               p.golongan_darah AS pendonor_golongan_darah, p.berat_kg AS pendonor_berat,
               p.tanggal_donor_terakhir AS pendonor_tanggal_donor_terakhir,
               p.jumlah_donor AS pendonor_jumlah_donor, p.alamat AS pendonor_alamat,
               p.tanggal_jadwal AS pendonor_tanggal_jadwal,
               p.id_rumah_sakit AS pendonor_id_rumah_sakit,
               p.hash_kata_sandi AS pendonor_hash_kata_sandi,
               st.id_staf AS petugas_id, st.nama AS petugas_nama,
               st.telepon AS petugas_telepon, st.tanggal_lahir AS petugas_tanggal_lahir,
               st.hash_kata_sandi AS petugas_hash_kata_sandi,
               sk.id_skrining AS skrining_id, sk.berat_kg AS skrining_berat,
               sk.hemoglobin AS skrining_hemoglobin, sk.sistolik AS skrining_sistolik,
               sk.diastolik AS skrining_diastolik,
               sk.punya_penyakit_menular AS skrining_punya_penyakit_menular,
               sk.sedang_sakit AS skrining_sedang_sakit,
               sk.hamil_atau_menyusui AS skrining_hamil_atau_menyusui
        FROM sesi_donasi s
        JOIN pendonor p ON p.id_pendonor = s.id_pendonor
        JOIN staf st ON st.id_staf = s.id_petugas
        LEFT JOIN skrining_kesehatan sk ON sk.id_sesi = s.id_sesi
        """;

    private final PengelolaDatabase database;

    public SesiDonasiRepository(PengelolaDatabase database) {
        this.database = database;
    }

    public SesiDonasi save(SesiDonasi sesi) {
        try (Connection koneksi = database.getConnection()) {
            koneksi.setAutoCommit(false);
            try {
                simpanDalamTransaksi(koneksi, sesi);
                koneksi.commit();
                return sesi;
            } catch (SQLException e) {
                try {
                    koneksi.rollback();
                } catch (SQLException kegagalanRollback) {
                    e.addSuppressed(kegagalanRollback);
                }
                throw new IllegalStateException("Gagal menyimpan sesi donasi", e);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menyimpan sesi donasi", e);
        }
    }

    public void simpanDalamTransaksi(Connection koneksi, SesiDonasi sesi) throws SQLException {
        try (PreparedStatement pernyataan = koneksi.prepareStatement(
                "INSERT INTO sesi_donasi(id_sesi,id_pendonor,id_petugas,tanggal_sesi) VALUES(?,?,?,?)")) {
            pernyataan.setString(1, sesi.getIdSesi());
            pernyataan.setString(2, sesi.getPendonor().getId());
            pernyataan.setString(3, sesi.getPetugas().getId());
            pernyataan.setString(4, sesi.getTanggalSesi().toString());
            pernyataan.executeUpdate();
        }
        try (PreparedStatement pernyataan = koneksi.prepareStatement("""
                INSERT INTO skrining_kesehatan(id_skrining,id_sesi,berat_kg,hemoglobin,sistolik,diastolik,
                    punya_penyakit_menular,sedang_sakit,hamil_atau_menyusui)
                VALUES(?,?,?,?,?,?,?,?,?)
                """)) {
            SkriningKesehatan skrining = sesi.getSkrining();
            pernyataan.setString(1, skrining.getIdSkrining());
            pernyataan.setString(2, sesi.getIdSesi());
            pernyataan.setDouble(3, skrining.getBeratKg());
            pernyataan.setDouble(4, skrining.getHemoglobin());
            pernyataan.setInt(5, skrining.getSistolik());
            pernyataan.setInt(6, skrining.getDiastolik());
            pernyataan.setInt(7, skrining.isPunyaPenyakitMenular() ? 1 : 0);
            pernyataan.setInt(8, skrining.isSedangSakit() ? 1 : 0);
            pernyataan.setInt(9, skrining.isHamilAtauMenyusui() ? 1 : 0);
            pernyataan.executeUpdate();
        }
    }

    public Optional<SesiDonasi> findById(String id) {
        return cari("WHERE s.id_sesi = ?", id).stream().findFirst();
    }

    public List<SesiDonasi> findAll() {
        return cari("", null);
    }

    public Set<String> findPendonorSudahDonor() {
        Set<String> pendonor = new HashSet<>();
        try (Connection koneksi = database.getConnection();
             PreparedStatement pernyataan = koneksi.prepareStatement(
                 "SELECT DISTINCT id_pendonor FROM sesi_donasi");
             ResultSet hasil = pernyataan.executeQuery()) {
            while (hasil.next()) {
                pendonor.add(hasil.getString("id_pendonor"));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mengambil status donasi pendonor", e);
        }
        return pendonor;
    }

    private List<SesiDonasi> cari(String kondisi, String id) {
        List<SesiDonasi> semua = new ArrayList<>();
        String sql = QUERY_SESI + " " + kondisi + " ORDER BY s.tanggal_sesi DESC";
        try (Connection koneksi = database.getConnection();
             PreparedStatement pernyataan = koneksi.prepareStatement(sql)) {
            if (id != null) {
                pernyataan.setString(1, id);
            }
            try (ResultSet hasil = pernyataan.executeQuery()) {
                while (hasil.next()) {
                    semua.add(pemetaan(hasil));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mengambil riwayat donasi", e);
        }
        return semua;
    }

    private SesiDonasi pemetaan(ResultSet hasil) throws SQLException {
        Pendonor pendonor = new Pendonor(
                hasil.getString("pendonor_id"),
                hasil.getString("pendonor_nama"),
                hasil.getString("pendonor_telepon"),
                LocalDate.parse(hasil.getString("pendonor_tanggal_lahir")),
                GolonganDarah.valueOf(hasil.getString("pendonor_golongan_darah")),
                hasil.getDouble("pendonor_berat"),
                hasil.getString("pendonor_alamat"));
        String tanggalDonorTerakhir = hasil.getString("pendonor_tanggal_donor_terakhir");
        if (tanggalDonorTerakhir != null) {
            pendonor.setTanggalDonorTerakhir(LocalDate.parse(tanggalDonorTerakhir));
        }
        pendonor.setJumlahDonor(hasil.getInt("pendonor_jumlah_donor"));
        String tanggalJadwal = hasil.getString("pendonor_tanggal_jadwal");
        if (tanggalJadwal != null) {
            pendonor.setTanggalJadwal(LocalDate.parse(tanggalJadwal));
        }
        pendonor.setIdRumahSakit(hasil.getString("pendonor_id_rumah_sakit"));
        pendonor.setHashKataSandi(hasil.getString("pendonor_hash_kata_sandi"));

        PetugasDonor petugas = new PetugasDonor(
                hasil.getString("petugas_id"),
                hasil.getString("petugas_nama"),
                hasil.getString("petugas_telepon"),
                LocalDate.parse(hasil.getString("petugas_tanggal_lahir")));
        petugas.setHashKataSandi(hasil.getString("petugas_hash_kata_sandi"));

        SkriningKesehatan skrining = null;
        String idSkrining = hasil.getString("skrining_id");
        if (idSkrining != null) {
            skrining = new SkriningKesehatan(
                    idSkrining,
                    hasil.getDouble("skrining_berat"),
                    hasil.getDouble("skrining_hemoglobin"),
                    hasil.getInt("skrining_sistolik"),
                    hasil.getInt("skrining_diastolik"),
                    hasil.getInt("skrining_punya_penyakit_menular") == 1,
                    hasil.getInt("skrining_sedang_sakit") == 1,
                    hasil.getInt("skrining_hamil_atau_menyusui") == 1);
        }

        return new SesiDonasi(
                hasil.getString("sesi_id"),
                LocalDate.parse(hasil.getString("sesi_tanggal")),
                pendonor,
                petugas,
                skrining);
    }

    public void delete(String id) {
        try (Connection koneksi = database.getConnection();
             PreparedStatement pernyataan = koneksi.prepareStatement(
                     "DELETE FROM skrining_kesehatan WHERE id_sesi=?")) {
            pernyataan.setString(1, id);
            pernyataan.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menghapus sesi", e);
        }
    }
}

package repository;

import util.PengelolaDatabase;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class SkriningPendonorRepository {
    private final PengelolaDatabase database;

    public SkriningPendonorRepository(PengelolaDatabase database) {
        this.database = database;
    }

    public void simpan(String idPendonor, LocalDateTime waktu) {
        try (Connection koneksi = database.getConnection();
             PreparedStatement pernyataan = koneksi.prepareStatement("""
                 INSERT INTO riwayat_skrining(id_skrining,id_pendonor,tanggal_skrining)
                 VALUES(?,?,?)
                 """)) {
            pernyataan.setString(1, UUID.randomUUID().toString());
            pernyataan.setString(2, idPendonor);
            pernyataan.setString(3, waktu.toString());
            pernyataan.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menyimpan riwayat skrining pendonor", e);
        }
    }

    public Set<String> findPendonorSudahSkrining() {
        String sql = """
            SELECT id_pendonor FROM riwayat_skrining
            UNION
            SELECT id_pendonor FROM sesi_donasi
            """;
        Set<String> pendonor = new HashSet<>();
        try (Connection koneksi = database.getConnection();
             PreparedStatement pernyataan = koneksi.prepareStatement(sql);
             ResultSet hasil = pernyataan.executeQuery()) {
            while (hasil.next()) {
                pendonor.add(hasil.getString("id_pendonor"));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mengambil status skrining pendonor", e);
        }
        return pendonor;
    }
}

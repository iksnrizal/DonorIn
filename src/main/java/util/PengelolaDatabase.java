package util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** Pengelola koneksi SQLite dan skema database. */
public final class PengelolaDatabase {
    private final String url;

    public PengelolaDatabase(String fileDatabase) {
        this.url = "jdbc:sqlite:" + fileDatabase;
    }

    public Connection getConnection() throws SQLException {
        Connection koneksi=DriverManager.getConnection(url);
        try(Statement statement=koneksi.createStatement()){
            statement.execute("PRAGMA foreign_keys = ON");
            return koneksi;
        }catch(SQLException e){
            koneksi.close();
            throw e;
        }
    }

    public void buatSkema() {
        try (Connection koneksi = getConnection(); Statement statement = koneksi.createStatement()) {
            statement.executeUpdate("PRAGMA foreign_keys = ON");
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS pendonor (
                  id_pendonor TEXT PRIMARY KEY, nama TEXT NOT NULL, telepon TEXT NOT NULL,
                  tanggal_lahir TEXT NOT NULL, golongan_darah TEXT NOT NULL, berat_kg REAL NOT NULL,
                  tanggal_donor_terakhir TEXT, jumlah_donor INTEGER NOT NULL DEFAULT 0,
                  alamat TEXT NOT NULL, tanggal_jadwal TEXT, status_jadwal TEXT,
                  catatan_jadwal TEXT, hash_kata_sandi TEXT
                )
            """);
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS staf (
                  id_staf TEXT PRIMARY KEY, nama TEXT NOT NULL, telepon TEXT NOT NULL,
                  tanggal_lahir TEXT NOT NULL, peran TEXT NOT NULL, hash_kata_sandi TEXT,
                  id_rumah_sakit TEXT
                )
            """);
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS rumah_sakit (
                  id_rumah_sakit TEXT PRIMARY KEY, nama TEXT NOT NULL, alamat TEXT NOT NULL, telepon TEXT NOT NULL
                )
            """);
            if(!kolomAda(statement,"pendonor","id_rumah_sakit")){
                statement.executeUpdate("ALTER TABLE pendonor ADD COLUMN id_rumah_sakit TEXT REFERENCES rumah_sakit(id_rumah_sakit)");
            }
            if(!kolomAda(statement,"pendonor","status_jadwal")){
                statement.executeUpdate("ALTER TABLE pendonor ADD COLUMN status_jadwal TEXT");
            }
            if(!kolomAda(statement,"pendonor","catatan_jadwal")){
                statement.executeUpdate("ALTER TABLE pendonor ADD COLUMN catatan_jadwal TEXT");
            }
            statement.executeUpdate("""
                UPDATE pendonor SET status_jadwal='DIAJUKAN'
                WHERE tanggal_jadwal IS NOT NULL AND status_jadwal IS NULL
            """);
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS sesi_donasi (
                  id_sesi TEXT PRIMARY KEY, id_pendonor TEXT NOT NULL, id_petugas TEXT NOT NULL,
                  tanggal_sesi TEXT NOT NULL,
                  FOREIGN KEY(id_pendonor) REFERENCES pendonor(id_pendonor),
                  FOREIGN KEY(id_petugas) REFERENCES staf(id_staf)
                )
            """);
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS skrining_kesehatan (
                  id_skrining TEXT PRIMARY KEY, id_sesi TEXT NOT NULL UNIQUE, berat_kg REAL NOT NULL,
                  hemoglobin REAL NOT NULL, sistolik INTEGER NOT NULL, diastolik INTEGER NOT NULL,
                  punya_penyakit_menular INTEGER NOT NULL, sedang_sakit INTEGER NOT NULL,
                  hamil_atau_menyusui INTEGER NOT NULL,
                  FOREIGN KEY(id_sesi) REFERENCES sesi_donasi(id_sesi)
                )
            """);
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS produk_darah (
                  id_kantong TEXT PRIMARY KEY, id_sesi TEXT NOT NULL, jenis_produk TEXT NOT NULL,
                  golongan_darah TEXT NOT NULL, tanggal_pengambilan TEXT NOT NULL,
                  tanggal_kedaluwarsa TEXT NOT NULL, volume_ml INTEGER NOT NULL, status TEXT NOT NULL,
                  FOREIGN KEY(id_sesi) REFERENCES sesi_donasi(id_sesi)
                )
            """);
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS permintaan_darah (
                  id_permintaan TEXT PRIMARY KEY, id_rumah_sakit TEXT NOT NULL,
                  golongan_darah TEXT NOT NULL, jenis_produk TEXT NOT NULL, jumlah INTEGER NOT NULL,
                  jumlah_terpenuhi INTEGER NOT NULL DEFAULT 0, prioritas TEXT NOT NULL,
                  status TEXT NOT NULL, waktu_permintaan TEXT NOT NULL, catatan_klinis TEXT,
                  alasan_penolakan TEXT,
                  FOREIGN KEY(id_rumah_sakit) REFERENCES rumah_sakit(id_rumah_sakit)
                )
            """);
            if(!kolomAda(statement,"permintaan_darah","alasan_penolakan")){
                statement.executeUpdate("ALTER TABLE permintaan_darah ADD COLUMN alasan_penolakan TEXT");
            }
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS catatan_distribusi (
                  id_catatan TEXT PRIMARY KEY, id_permintaan TEXT NOT NULL, id_kantong TEXT NOT NULL UNIQUE,
                  diproses_oleh TEXT NOT NULL, waktu_distribusi TEXT NOT NULL,
                  FOREIGN KEY(id_permintaan) REFERENCES permintaan_darah(id_permintaan),
                  FOREIGN KEY(id_kantong) REFERENCES produk_darah(id_kantong),
                  FOREIGN KEY(diproses_oleh) REFERENCES staf(id_staf)
                )
            """);
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membuat skema SQLite: " + e.getMessage(), e);
        }
    }

    private boolean kolomAda(Statement statement,String tabel,String kolom)throws SQLException{
        try(var hasil=statement.executeQuery("PRAGMA table_info("+tabel+")")){
            while(hasil.next())if(kolom.equals(hasil.getString("name")))return true;
            return false;
        }
    }
}

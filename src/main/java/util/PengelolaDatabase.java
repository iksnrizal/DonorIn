package util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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
            statement.executeUpdate("PRAGMA foreign_keys = OFF");
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS pendonor (
                  id_pendonor TEXT PRIMARY KEY, nama TEXT NOT NULL, telepon TEXT NOT NULL,
                  tanggal_lahir TEXT NOT NULL, golongan_darah TEXT, berat_kg REAL,
                  tanggal_donor_terakhir TEXT, jumlah_donor INTEGER NOT NULL DEFAULT 0,
                  alamat TEXT NOT NULL, tanggal_jadwal TEXT, status_jadwal TEXT,
                  catatan_jadwal TEXT, hash_kata_sandi TEXT, jenis_kelamin TEXT, username TEXT,
                  id_rumah_sakit TEXT REFERENCES rumah_sakit(id_rumah_sakit)
                )
            """);
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS staf (
                  id_staf TEXT PRIMARY KEY, nama TEXT NOT NULL, telepon TEXT NOT NULL,
                  username TEXT, tanggal_lahir TEXT NOT NULL, peran TEXT NOT NULL, hash_kata_sandi TEXT,
                  id_rumah_sakit TEXT, wajib_ganti_kata_sandi INTEGER NOT NULL DEFAULT 0
                )
            """);
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS rumah_sakit (
                  id_rumah_sakit TEXT PRIMARY KEY, nama TEXT NOT NULL, alamat TEXT NOT NULL,
                  telepon TEXT NOT NULL, kota TEXT NOT NULL DEFAULT '',
                  nama_penanggung_jawab TEXT NOT NULL DEFAULT '',
                  aktif INTEGER NOT NULL DEFAULT 1
                )
            """);
            if(!kolomAda(statement,"rumah_sakit","kota")){
                statement.executeUpdate("ALTER TABLE rumah_sakit ADD COLUMN kota TEXT NOT NULL DEFAULT ''");
            }
            if(!kolomAda(statement,"rumah_sakit","nama_penanggung_jawab")){
                statement.executeUpdate("ALTER TABLE rumah_sakit ADD COLUMN nama_penanggung_jawab TEXT NOT NULL DEFAULT ''");
            }
            if(!kolomAda(statement,"rumah_sakit","aktif")){
                statement.executeUpdate("ALTER TABLE rumah_sakit ADD COLUMN aktif INTEGER NOT NULL DEFAULT 1");
            }
            if(!kolomAda(statement,"staf","wajib_ganti_kata_sandi")){
                statement.executeUpdate("ALTER TABLE staf ADD COLUMN wajib_ganti_kata_sandi INTEGER NOT NULL DEFAULT 0");
            }
            if(!kolomAda(statement,"staf","username")){
                statement.executeUpdate("ALTER TABLE staf ADD COLUMN username TEXT");
            }
            if(!kolomAda(statement,"pendonor","id_rumah_sakit")){
                statement.executeUpdate("ALTER TABLE pendonor ADD COLUMN id_rumah_sakit TEXT REFERENCES rumah_sakit(id_rumah_sakit)");
            }
            if(!kolomAda(statement,"pendonor","status_jadwal")){
                statement.executeUpdate("ALTER TABLE pendonor ADD COLUMN status_jadwal TEXT");
            }
            if(!kolomAda(statement,"pendonor","catatan_jadwal")){
                statement.executeUpdate("ALTER TABLE pendonor ADD COLUMN catatan_jadwal TEXT");
            }
            if(!kolomAda(statement,"pendonor","jenis_kelamin")){
                statement.executeUpdate("ALTER TABLE pendonor ADD COLUMN jenis_kelamin TEXT");
            }
            if(!kolomAda(statement,"pendonor","username")){
                statement.executeUpdate("ALTER TABLE pendonor ADD COLUMN username TEXT");
            }
            migrasikanProfilMedisOpsional(statement);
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
                CREATE TABLE IF NOT EXISTS riwayat_skrining (
                  id_skrining TEXT PRIMARY KEY, id_pendonor TEXT NOT NULL,
                  tanggal_skrining TEXT NOT NULL,
                  FOREIGN KEY(id_pendonor) REFERENCES pendonor(id_pendonor) ON DELETE CASCADE
                )
            """);
            statement.executeUpdate("""
                CREATE INDEX IF NOT EXISTS idx_riwayat_skrining_pendonor
                ON riwayat_skrining(id_pendonor)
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
            migrasikanUsernameAkun(koneksi);
            statement.executeUpdate("""
                CREATE UNIQUE INDEX IF NOT EXISTS idx_staf_username_unik
                ON staf(LOWER(username))
                WHERE username IS NOT NULL AND TRIM(username)<>''
            """);
            statement.executeUpdate("""
                CREATE UNIQUE INDEX IF NOT EXISTS idx_pendonor_username_unik
                ON pendonor(LOWER(username))
                WHERE username IS NOT NULL AND TRIM(username)<>''
            """);
            statement.executeUpdate("""
                CREATE TRIGGER IF NOT EXISTS trg_staf_username_unik_insert
                BEFORE INSERT ON staf
                WHEN NEW.username IS NOT NULL AND TRIM(NEW.username)<>''
                  AND EXISTS(SELECT 1 FROM pendonor WHERE LOWER(username)=LOWER(NEW.username))
                BEGIN SELECT RAISE(ABORT,'username sudah digunakan'); END
            """);
            statement.executeUpdate("""
                CREATE TRIGGER IF NOT EXISTS trg_staf_username_unik_update
                BEFORE UPDATE OF username ON staf
                WHEN NEW.username IS NOT NULL AND TRIM(NEW.username)<>''
                  AND EXISTS(SELECT 1 FROM pendonor WHERE LOWER(username)=LOWER(NEW.username))
                BEGIN SELECT RAISE(ABORT,'username sudah digunakan'); END
            """);
            statement.executeUpdate("""
                CREATE TRIGGER IF NOT EXISTS trg_pendonor_username_unik_insert
                BEFORE INSERT ON pendonor
                WHEN NEW.username IS NOT NULL AND TRIM(NEW.username)<>''
                  AND EXISTS(SELECT 1 FROM staf WHERE LOWER(username)=LOWER(NEW.username))
                BEGIN SELECT RAISE(ABORT,'username sudah digunakan'); END
            """);
            statement.executeUpdate("""
                CREATE TRIGGER IF NOT EXISTS trg_pendonor_username_unik_update
                BEFORE UPDATE OF username ON pendonor
                WHEN NEW.username IS NOT NULL AND TRIM(NEW.username)<>''
                  AND EXISTS(SELECT 1 FROM staf WHERE LOWER(username)=LOWER(NEW.username))
                BEGIN SELECT RAISE(ABORT,'username sudah digunakan'); END
            """);
            statement.executeUpdate("PRAGMA foreign_keys = ON");
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membuat skema SQLite: " + e.getMessage(), e);
        }
    }

    private void migrasikanUsernameAkun(Connection koneksi) throws SQLException {
            List<AkunTanpaUsername> akunTanpaUsername = new ArrayList<>();
            Set<String> usernameTerpakai = new HashSet<>();
            for (String[] tabel : new String[][]{{"staf", "id_staf"}, {"pendonor", "id_pendonor"}}) {
                try (PreparedStatement ps = koneksi.prepareStatement(
                        "SELECT " + tabel[1] + ",nama,username FROM " + tabel[0]);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String username = rs.getString("username");
                        if (username == null || username.isBlank()) {
                            akunTanpaUsername.add(new AkunTanpaUsername(tabel[0], tabel[1],
                                rs.getString(tabel[1]), rs.getString("nama")));
                        } else {
                            usernameTerpakai.add(username.toLowerCase(Locale.ROOT));
                        }
                    }
                }
            }
            for (AkunTanpaUsername akun : akunTanpaUsername) {
                String dasar = UsernamePengguna.slug(akun.nama());
                String username = dasar;
                for (int nomor = 2; usernameTerpakai.contains(username.toLowerCase(Locale.ROOT)); nomor++) {
                    String akhiran = "." + nomor;
                    username = dasar.substring(0, Math.min(dasar.length(), 30 - akhiran.length())) + akhiran;
                }
                try (PreparedStatement ps = koneksi.prepareStatement(
                        "UPDATE " + akun.tabel() + " SET username=? WHERE " + akun.kolomId() + "=?")) {
                    ps.setString(1, username);
                    ps.setString(2, akun.id());
                    ps.executeUpdate();
                }
                usernameTerpakai.add(username.toLowerCase(Locale.ROOT));
            }
        }

    private record AkunTanpaUsername(String tabel, String kolomId, String id, String nama) {}

    private void migrasikanProfilMedisOpsional(Statement statement) throws SQLException {
        if(!kolomWajib(statement,"pendonor","golongan_darah")&&
            !kolomWajib(statement,"pendonor","berat_kg"))return;

        statement.execute("BEGIN");
        try {
        statement.executeUpdate("""
            CREATE TABLE pendonor_baru (
              id_pendonor TEXT PRIMARY KEY, nama TEXT NOT NULL, telepon TEXT NOT NULL,
              tanggal_lahir TEXT NOT NULL, golongan_darah TEXT, berat_kg REAL,
              tanggal_donor_terakhir TEXT, jumlah_donor INTEGER NOT NULL DEFAULT 0,
              alamat TEXT NOT NULL, tanggal_jadwal TEXT, status_jadwal TEXT,
              catatan_jadwal TEXT, hash_kata_sandi TEXT,
              id_rumah_sakit TEXT REFERENCES rumah_sakit(id_rumah_sakit),
              jenis_kelamin TEXT, username TEXT
            )
        """);
        statement.executeUpdate("""
            INSERT INTO pendonor_baru(id_pendonor,nama,telepon,tanggal_lahir,golongan_darah,
              berat_kg,tanggal_donor_terakhir,jumlah_donor,alamat,tanggal_jadwal,status_jadwal,
              catatan_jadwal,hash_kata_sandi,id_rumah_sakit,jenis_kelamin,username)
            SELECT id_pendonor,nama,telepon,tanggal_lahir,golongan_darah,berat_kg,
              tanggal_donor_terakhir,jumlah_donor,alamat,tanggal_jadwal,status_jadwal,
              catatan_jadwal,hash_kata_sandi,id_rumah_sakit,jenis_kelamin,username
            FROM pendonor
        """);
        statement.executeUpdate("DROP TABLE pendonor");
        statement.executeUpdate("ALTER TABLE pendonor_baru RENAME TO pendonor");
        statement.execute("COMMIT");
        } catch (SQLException e) {
            statement.execute("ROLLBACK");
            throw e;
        }
    }

    private boolean kolomWajib(Statement statement,String tabel,String kolom)throws SQLException{
        try(var hasil=statement.executeQuery("PRAGMA table_info("+tabel+")")){
            while(hasil.next())if(kolom.equals(hasil.getString("name")))return hasil.getInt("notnull")!=0;
            return false;
        }
    }

    private boolean kolomAda(Statement statement,String tabel,String kolom)throws SQLException{
        try(var hasil=statement.executeQuery("PRAGMA table_info("+tabel+")")){
            while(hasil.next())if(kolom.equals(hasil.getString("name")))return true;
            return false;
        }
    }
}

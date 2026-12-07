package util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import model.GolonganDarah;
import model.JenisProduk;
import repository.PendonorRepository;
import repository.RumahSakitRepository;
import repository.StafRepository;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class UjiSeedData {
    private static final int[][] EXPECTED_STOCK = {
        {0, 10}, {1, 9}, {3, 8}, {7, 0}, {9, 1}, {10, 3}, {5, 6}, {2, 4}
    };

    @TempDir
    Path folderSementara;

    @Test
    void seedDataAwalMemuatDataTerkaitDanIdempoten() throws Exception {
        PengelolaDatabase database =
            new PengelolaDatabase(folderSementara.resolve("data-awal.db").toString());
        database.buatSkema();

        SeedData.buatJikaKosong(database);
        SeedData.buatJikaKosong(database);

        assertEquals(1, new StafRepository(database).findAll().size());
        assertEquals("PETUGAS_DONOR",new StafRepository(database).findById("STF-0002").orElseThrow().getPeran());
        assertNull(new StafRepository(database).findById("STF-0002").orElseThrow().getHashKataSandi());
        assertEquals(20, new PendonorRepository(database).findAll().size());
        assertEquals(10, new RumahSakitRepository(database).findAll().size());
        assertEquals(12, jumlah(database,"sesi_donasi"));
        assertEquals(12, jumlah(database,"skrining_kesehatan"));
        assertEquals(10, jumlah(database,"permintaan_darah"));
        assertEquals(4, jumlah(database,"catatan_distribusi"));
        assertEquals(90, jumlah(database,"produk_darah"));
        assertEquals(0, jumlah(database,"produk_darah",
            "id_kantong LIKE 'BAG-DATA-%' OR id_kantong LIKE 'BAG-DEMO-%'"));
        assertEquals(6, jumlah(database,"pendonor","status_jadwal IS NOT NULL"));
        assertEquals(0, jumlah(database,"pendonor","username IS NULL"));
        assertEquals(0, jumlah(database,"pendonor","id_pendonor LIKE '%DEMO%'"));
        assertEquals(0, jumlah(database,"staf","id_staf LIKE '%DEMO%'"));
        int indeksGolongan = 0;
        for (GolonganDarah golongan : GolonganDarah.values()) {
            for (JenisProduk jenis : JenisProduk.values()) {
                int tersedia = stokTersedia(database, golongan, jenis);
                assertEquals(EXPECTED_STOCK[indeksGolongan][jenis.ordinal()], tersedia,
                    golongan + " " + jenis + " stock");
            }
            indeksGolongan++;
        }
        try (Connection koneksi = database.getConnection();
             Statement pernyataan = koneksi.createStatement();
             ResultSet hasil = pernyataan.executeQuery("PRAGMA foreign_key_check")) {
            assertFalse(hasil.next());
        }
    }

    @Test
    void migrasiSeedLamaMenghapusDemoDariIdDanMempertahankanRelasi() throws Exception {
        PengelolaDatabase database =
            new PengelolaDatabase(folderSementara.resolve("seed-lama.db").toString());
        database.buatSkema();
        SeedData.buatJikaKosong(database);

        try (Connection koneksi = database.getConnection()) {
            koneksi.setAutoCommit(false);
            try (Statement pernyataan = koneksi.createStatement()) {
                pernyataan.execute("PRAGMA defer_foreign_keys = ON");
                pernyataan.executeUpdate("""
                    UPDATE pendonor SET id_pendonor='DNR-DEMO-01' WHERE id_pendonor='DNR-0001'
                    """);
                pernyataan.executeUpdate("""
                    UPDATE sesi_donasi SET id_pendonor='DNR-DEMO-01' WHERE id_pendonor='DNR-0001'
                    """);
                pernyataan.executeUpdate("""
                    UPDATE riwayat_skrining SET id_pendonor='DNR-DEMO-01' WHERE id_pendonor='DNR-0001'
                    """);
                pernyataan.executeUpdate("""
                    UPDATE staf SET id_staf='STF-DEMO-DONOR' WHERE id_staf='STF-0002'
                    """);
                pernyataan.executeUpdate("""
                    UPDATE sesi_donasi SET id_petugas='STF-DEMO-DONOR' WHERE id_petugas='STF-0002'
                    """);
                pernyataan.executeUpdate("""
                    UPDATE catatan_distribusi SET diproses_oleh='STF-DEMO-DONOR'
                    WHERE diproses_oleh='STF-0002'
                    """);
                pernyataan.executeUpdate("""
                    UPDATE produk_darah SET status='TERSEDIA'
                    WHERE id_kantong IN ('BAG-DEMO-09-P','BAG-DEMO-04-F')
                    """);
                pernyataan.executeUpdate("""
                    UPDATE produk_darah SET status='TERSEDIA' WHERE id_kantong LIKE 'BAG-DATA-%'
                    """);
                pernyataan.executeUpdate("""
                    DELETE FROM donorin_seed_migrasi WHERE versi='stok-contoh-bervariasi-v2'
                    """);
            }
            koneksi.commit();
        }

        SeedData.buatJikaKosong(database);

        assertEquals(0, jumlah(database,"pendonor","id_pendonor LIKE '%DEMO%'"));
        assertEquals(0, jumlah(database,"staf","id_staf LIKE '%DEMO%'"));
        int indeksGolongan = 0;
        for (GolonganDarah golongan : GolonganDarah.values()) {
            for (JenisProduk jenis : JenisProduk.values()) {
                assertEquals(EXPECTED_STOCK[indeksGolongan][jenis.ordinal()],
                    stokTersedia(database, golongan, jenis), golongan + " " + jenis + " stock");
            }
            indeksGolongan++;
        }
        try (Connection koneksi = database.getConnection();
             Statement pernyataan = koneksi.createStatement();
             ResultSet hasil = pernyataan.executeQuery("PRAGMA foreign_key_check")) {
            assertFalse(hasil.next());
        }
    }

    @Test
    void migrasiIdKantongRingkasMempertahankanRiwayatDistribusiDanUrutanId() throws Exception {
        PengelolaDatabase database =
            new PengelolaDatabase(folderSementara.resolve("id-kantong-lama.db").toString());
        database.buatSkema();
        SeedData.buatJikaKosong(database);

        String idCatatan;
        String idKantongLama;
        try (Connection koneksi = database.getConnection()) {
            koneksi.setAutoCommit(false);
            try (Statement pernyataan = koneksi.createStatement()) {
                pernyataan.execute("PRAGMA defer_foreign_keys = ON");
                try (ResultSet hasil = pernyataan.executeQuery(
                        "SELECT id_catatan,id_kantong FROM catatan_distribusi LIMIT 1")) {
                    assertTrue(hasil.next());
                    idCatatan = hasil.getString("id_catatan");
                    idKantongLama = hasil.getString("id_kantong");
                }
            }
            try (PreparedStatement produk = koneksi.prepareStatement(
                        "UPDATE produk_darah SET id_kantong=? WHERE id_kantong=?");
                 PreparedStatement distribusi = koneksi.prepareStatement(
                        "UPDATE catatan_distribusi SET id_kantong=? WHERE id_kantong=?")) {
                produk.setString(1, "BAG-DATA-LAMA");
                produk.setString(2, idKantongLama);
                assertEquals(1, produk.executeUpdate());
                distribusi.setString(1, "BAG-DATA-LAMA");
                distribusi.setString(2, idKantongLama);
                assertEquals(1, distribusi.executeUpdate());
            }
            koneksi.commit();
        }

        SeedData.buatJikaKosong(database);

        try (Connection koneksi = database.getConnection();
             PreparedStatement pernyataan = koneksi.prepareStatement(
                     "SELECT id_kantong FROM catatan_distribusi WHERE id_catatan=?")) {
            pernyataan.setString(1, idCatatan);
            try (ResultSet hasil = pernyataan.executeQuery()) {
                assertTrue(hasil.next());
                assertEquals("BAG-0091", hasil.getString(1));
            }
        }
        assertEquals("BAG-0092", PembuatId.buat("BAG"));
        assertEquals(4, jumlah(database,"catatan_distribusi"));
        try (Connection koneksi = database.getConnection();
             Statement pernyataan = koneksi.createStatement();
             ResultSet hasil = pernyataan.executeQuery("PRAGMA foreign_key_check")) {
            assertFalse(hasil.next());
        }
    }

    @Test
    void databaseYangSudahMemilikiDataTidakDitambahSeedOtomatis() throws Exception {
        PengelolaDatabase database =
            new PengelolaDatabase(folderSementara.resolve("existing.db").toString());
        database.buatSkema();
        try (Connection koneksi = database.getConnection();
             Statement pernyataan = koneksi.createStatement()) {
            pernyataan.executeUpdate("""
                INSERT INTO pendonor(id_pendonor,nama,telepon,tanggal_lahir,alamat)
                VALUES('DNR-EXISTING','Pendonor Existing','08990000001','1990-01-01','Alamat Existing')
                """);
        }

        SeedData.buatJikaKosong(database);

        assertEquals(1, jumlah(database, "pendonor"));
        assertEquals(0, jumlah(database, "rumah_sakit"));
        assertEquals(0, jumlah(database, "staf"));
    }

    @Test
    void migrasiSkemaLamaMempertahankanPendonorDanMembuatIndeksUsername() throws Exception {
        PengelolaDatabase database =
            new PengelolaDatabase(folderSementara.resolve("lama.db").toString());
        try (Connection koneksi = database.getConnection();
             Statement pernyataan = koneksi.createStatement()) {
            pernyataan.executeUpdate("""
                CREATE TABLE pendonor (
                  id_pendonor TEXT PRIMARY KEY, nama TEXT NOT NULL, telepon TEXT NOT NULL,
                  tanggal_lahir TEXT NOT NULL, golongan_darah TEXT NOT NULL, berat_kg REAL NOT NULL,
                  tanggal_donor_terakhir TEXT, jumlah_donor INTEGER NOT NULL DEFAULT 0,
                  alamat TEXT NOT NULL, tanggal_jadwal TEXT, hash_kata_sandi TEXT,
                  id_rumah_sakit TEXT
                )
                """);
            pernyataan.executeUpdate("""
                CREATE TABLE staf (
                  id_staf TEXT PRIMARY KEY, nama TEXT NOT NULL, telepon TEXT NOT NULL,
                  tanggal_lahir TEXT NOT NULL, peran TEXT NOT NULL, hash_kata_sandi TEXT,
                  id_rumah_sakit TEXT
                )
                """);
            try (PreparedStatement akun = koneksi.prepareStatement("""
                    INSERT INTO pendonor(id_pendonor,nama,telepon,tanggal_lahir,golongan_darah,
                      berat_kg,alamat,hash_kata_sandi)
                    VALUES('DNR-LAMA','Pendonor Lama','08990000001','1990-01-01',
                      'O_POSITIF',60,'Alamat Lama',?)
                    """)) {
                akun.setString(1,PenghashSandi.buatHash(KredensialUji.PENDONOR));
                akun.executeUpdate();
            }
            try (PreparedStatement akun = koneksi.prepareStatement("""
                    INSERT INTO staf(id_staf,nama,telepon,tanggal_lahir,peran,hash_kata_sandi)
                    VALUES('STF-LAMA','Admin Lama','08990000002','1980-01-01','ADMIN',?)
                    """)) {
                akun.setString(1,PenghashSandi.buatHash(KredensialUji.ADMIN));
                akun.executeUpdate();
            }
        }

        database.buatSkema();
        PendonorRepository pendonor = new PendonorRepository(database);
        assertEquals("Pendonor Lama",pendonor.findById("DNR-LAMA").orElseThrow().getNama());
        assertEquals("pendonor.lama",pendonor.findById("DNR-LAMA").orElseThrow().getUsername());
        StafRepository staf=new StafRepository(database);
        assertEquals("admin.lama",staf.findById("STF-LAMA").orElseThrow().getUsername());
        var autentikasi=new service.AutentikasiService(staf,pendonor);
        assertEquals("STF-LAMA",autentikasi.masuk("admin.lama",KredensialUji.ADMIN).getId());
        assertEquals("DNR-LAMA",autentikasi.masuk("pendonor.lama",KredensialUji.PENDONOR).getId());
        assertNull(autentikasi.masuk("STF-LAMA",KredensialUji.ADMIN));
        assertNull(autentikasi.masuk("DNR-LAMA",KredensialUji.PENDONOR));

        var lama = pendonor.findById("DNR-LAMA").orElseThrow();
        lama.setUsername("lama.pendonor");
        pendonor.save(lama);
        var duplikat = new model.Pendonor("DNR-DUPLIKAT","Pendonor Duplikat","08990000002",
            LocalDate.of(1990,1,1),model.GolonganDarah.O_POSITIF,60,"Alamat Duplikat");
        duplikat.setUsername("LAMA.PENDONOR");
        assertThrows(IllegalStateException.class,()->pendonor.save(duplikat));
    }

    private int jumlah(PengelolaDatabase database,String tabel) throws Exception {
        return jumlah(database,tabel,"1=1");
    }

    private int jumlah(PengelolaDatabase database,String tabel,String kondisi) throws Exception {
        try (Connection koneksi = database.getConnection();
             Statement pernyataan = koneksi.createStatement();
             ResultSet hasil = pernyataan.executeQuery(
                 "SELECT COUNT(*) FROM " + tabel + " WHERE " + kondisi)) {
            assertTrue(hasil.next());
            return hasil.getInt(1);
        }
    }

    private int stokTersedia(PengelolaDatabase database, GolonganDarah golongan,
                             JenisProduk jenis) throws Exception {
        try (Connection koneksi = database.getConnection();
             PreparedStatement pernyataan = koneksi.prepareStatement("""
                 SELECT COUNT(*) FROM produk_darah
                 WHERE golongan_darah=? AND jenis_produk=? AND status='TERSEDIA'
                   AND tanggal_kedaluwarsa>=?
                 """)) {
            pernyataan.setString(1, golongan.name());
            pernyataan.setString(2, jenis.name());
            pernyataan.setString(3, LocalDate.now().toString());
            try (ResultSet hasil = pernyataan.executeQuery()) {
                assertTrue(hasil.next());
                return hasil.getInt(1);
            }
        }
    }
}

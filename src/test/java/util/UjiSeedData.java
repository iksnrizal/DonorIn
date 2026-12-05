package util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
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
        assertEquals("PETUGAS_DONOR",new StafRepository(database).findById("STF-DEMO-DONOR").orElseThrow().getPeran());
        assertNull(new StafRepository(database).findById("STF-DEMO-DONOR").orElseThrow().getHashKataSandi());
        assertEquals(20, new PendonorRepository(database).findAll().size());
        assertEquals(10, new RumahSakitRepository(database).findAll().size());
        assertEquals(12, jumlah(database,"sesi_donasi"));
        assertEquals(12, jumlah(database,"skrining_kesehatan"));
        assertEquals(24, jumlah(database,"produk_darah"));
        assertEquals(10, jumlah(database,"permintaan_darah"));
        assertEquals(4, jumlah(database,"catatan_distribusi"));
        assertEquals(6, jumlah(database,"pendonor","status_jadwal IS NOT NULL"));
        assertEquals(0, jumlah(database,"pendonor","username IS NULL"));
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
}

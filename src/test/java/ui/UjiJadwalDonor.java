package ui;

import org.junit.jupiter.api.Test;
import util.PengelolaDatabase;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UjiJadwalDonor extends PembantuUjiDonorIn {
    @Test
    void bookingHanyaDiizinkanSampaiEnamPuluhHariKeDepan() throws Exception {
        String token = masukPendonor();

        var terlaluJauh = panggil("POST", "/api/donors/DNR-0001/schedule", token,
                "{\"tanggalJadwal\":\"" + LocalDate.now().plusDays(61) + "\"}");
        assertEquals(400, terlaluJauh.statusCode());
        assertTrue(terlaluJauh.body().contains("maksimal 60 hari"));

        var tanggalLampau = panggil("POST", "/api/donors/DNR-0001/schedule", token,
                "{\"tanggalJadwal\":\"" + LocalDate.now().minusDays(1) + "\"}");
        assertEquals(400, tanggalLampau.statusCode());
        assertTrue(tanggalLampau.body().contains("masa lalu"));

        var batasMaksimum = panggil("POST", "/api/donors/DNR-0001/schedule", token,
                "{\"tanggalJadwal\":\"" + LocalDate.now().plusDays(60) + "\"}");
        assertEquals(200, batasMaksimum.statusCode(), batasMaksimum.body());
    }

    @Test
    void pengajuanGandaDitolakSampaiJadwalAktifDibatalkan() throws Exception {
        String token = masukPendonor();
        String jadwalPertama = LocalDate.now().plusDays(10).toString();
        assertEquals(200, panggil("POST", "/api/donors/DNR-0001/schedule", token,
                "{\"tanggalJadwal\":\"" + jadwalPertama + "\"}").statusCode());

        var kedua = panggil("POST", "/api/donors/DNR-0001/schedule", token,
                "{\"tanggalJadwal\":\"" + LocalDate.now().plusDays(20) + "\"}");
        assertEquals(400, kedua.statusCode());
        assertTrue(kedua.body().contains("batalkan jadwal terlebih dahulu"));
    }

    @Test
    void interval56HariDihitungPadaTanggalJadwalYangDipilih() throws Exception {
        LocalDate hariIni = LocalDate.now();
        try (Connection koneksi = database.getConnection();
             PreparedStatement pernyataan = koneksi.prepareStatement(
                 "UPDATE pendonor SET tanggal_donor_terakhir=? WHERE id_pendonor=?")) {
            pernyataan.setString(1, hariIni.minusDays(30).toString());
            pernyataan.setString(2, "DNR-0001");
            pernyataan.executeUpdate();
        }
        String token = masukPendonor();

        var terlaluCepat = panggil("POST", "/api/donors/DNR-0001/schedule", token,
                "{\"tanggalJadwal\":\"" + hariIni.plusDays(25) + "\"}");
        assertEquals(400, terlaluCepat.statusCode());
        assertTrue(terlaluCepat.body().contains("56 hari"));

        var cukupInterval = panggil("POST", "/api/donors/DNR-0001/schedule", token,
                "{\"tanggalJadwal\":\"" + hariIni.plusDays(26) + "\"}");
        assertEquals(200, cukupInterval.statusCode(), cukupInterval.body());
    }

    @Test
    void petugasDanAdminDapatMengelolaJadwalDanPeranLainDitolak() throws Exception {
        String admin = masukAdmin();
        assertEquals(200, panggil("POST", "/api/donors/DNR-0001/schedule", admin,
                "{\"tanggalJadwal\":\"" + LocalDate.now().plusDays(8) + "\"}").statusCode());
        assertEquals(200, panggil("POST", "/api/donors/DNR-0002/schedule", admin,
                "{\"tanggalJadwal\":\"" + LocalDate.now().plusDays(4) + "\"}").statusCode());

        String petugas = masukPetugasDonor();
        String pendonor = masukPendonor();
        String petugasRs = masukPetugasRs();
        var daftar = panggil("GET", "/api/schedules", petugas, "");
        assertEquals(200, daftar.statusCode());
        List<?> jadwal = (List<?>) bacaJson(daftar).get("jadwal");
        assertEquals("DNR-0002", ((Map<?, ?>) jadwal.get(0)).get("id"));
        assertEquals(200, panggil("GET", "/api/schedules", admin, "").statusCode());
        assertEquals(403, panggil("GET", "/api/schedules", pendonor, "").statusCode());
        assertEquals(403, panggil("GET", "/api/schedules", petugasRs, "").statusCode());

        assertEquals(403, panggil("POST", "/api/schedules/DNR-0001/confirm", pendonor,
                "{\"catatan\":\"\"}").statusCode());
        assertEquals(403, panggil("POST", "/api/schedules/DNR-0001/confirm", petugasRs,
                "{\"catatan\":\"\"}").statusCode());
        assertEquals(403, panggil("POST", "/api/schedules/DNR-0002/reject", pendonor,
                "{\"catatan\":\"\"}").statusCode());
        assertEquals(403, panggil("POST", "/api/schedules/DNR-0002/reject", petugasRs,
                "{\"catatan\":\"\"}").statusCode());

        var dikonfirmasi = panggil("POST", "/api/schedules/DNR-0001/confirm", admin,
                "{\"catatan\":\"Silakan datang pukul 09.00\"}");
        assertEquals(200, dikonfirmasi.statusCode(), dikonfirmasi.body());
        assertEquals("DIKONFIRMASI", bacaJson(dikonfirmasi).get("statusJadwal"));
        assertEquals("Silakan datang pukul 09.00", bacaJson(dikonfirmasi).get("catatanJadwal"));

        var ditolak = panggil("POST", "/api/schedules/DNR-0002/reject", petugas,
                "{\"catatan\":\"Mohon pilih tanggal lain\"}");
        assertEquals(200, ditolak.statusCode(), ditolak.body());
        assertEquals("DITOLAK", bacaJson(ditolak).get("statusJadwal"));
        assertEquals("Mohon pilih tanggal lain", bacaJson(ditolak).get("catatanJadwal"));
    }

    @Test
    void pendonorHanyaDapatMembatalkanJadwalMiliknya() throws Exception {
        String admin = masukAdmin();
        assertEquals(200, panggil("POST", "/api/donors/DNR-0002/schedule", admin,
                "{\"tanggalJadwal\":\"" + LocalDate.now().plusDays(8) + "\"}").statusCode());

        String pendonorLain = masukPendonor();
        assertEquals(403, panggil("POST", "/api/donors/DNR-0002/schedule/cancel",
                pendonorLain, "{}").statusCode());

        String pemilik = masukPendonor("DNR-0002");
        var dibatalkan = panggil("POST", "/api/donors/DNR-0002/schedule/cancel", pemilik, "{}");
        assertEquals(200, dibatalkan.statusCode(), dibatalkan.body());
        assertNull(bacaJson(dibatalkan).get("tanggalJadwal"));
        assertNull(bacaJson(dibatalkan).get("statusJadwal"));
    }

    @Test
    void migrasiLamaMempertahankanJadwalSebagaiDiajukan() throws Exception {
        Path berkasLama = Files.createTempFile("donorin-jadwal-lama-", ".db");
        try {
            try (Connection koneksi = DriverManager.getConnection("jdbc:sqlite:" + berkasLama);
                 Statement perintah = koneksi.createStatement()) {
                perintah.execute("""
                    CREATE TABLE pendonor (
                      id_pendonor TEXT PRIMARY KEY, nama TEXT NOT NULL, telepon TEXT NOT NULL,
                      tanggal_lahir TEXT NOT NULL, golongan_darah TEXT NOT NULL, berat_kg REAL NOT NULL,
                      tanggal_donor_terakhir TEXT, jumlah_donor INTEGER NOT NULL DEFAULT 0,
                      alamat TEXT NOT NULL, tanggal_jadwal TEXT, hash_kata_sandi TEXT
                    )
                """);
                perintah.execute("INSERT INTO pendonor(id_pendonor,nama,telepon,tanggal_lahir," +
                    "golongan_darah,berat_kg,jumlah_donor,alamat,tanggal_jadwal) " +
                    "VALUES('DNR-LAMA','Pendonor Lama','" + util.DataUji.nomorPonsel() + "','1990-01-01','O_POSITIF'," +
                    "60,0,'Bandung','" + LocalDate.now().plusDays(5) + "')");
            }

            PengelolaDatabase databaseLama = new PengelolaDatabase(berkasLama.toString());
            databaseLama.buatSkema();
            try (Connection koneksi = databaseLama.getConnection();
                 PreparedStatement pernyataan = koneksi.prepareStatement(
                     "SELECT status_jadwal,catatan_jadwal FROM pendonor WHERE id_pendonor=?")) {
                pernyataan.setString(1, "DNR-LAMA");
                try (ResultSet hasil = pernyataan.executeQuery()) {
                    assertTrue(hasil.next());
                    assertEquals("DIAJUKAN", hasil.getString("status_jadwal"));
                    assertNull(hasil.getString("catatan_jadwal"));
                }
            }
        } finally {
            Files.deleteIfExists(berkasLama);
        }
    }
}

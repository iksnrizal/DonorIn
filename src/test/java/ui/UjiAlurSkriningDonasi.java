package ui;

import org.junit.jupiter.api.Test;
import util.PembuatId;
import util.SeedDataUji;

import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UjiAlurSkriningDonasi extends PembantuUjiDonorIn {
    @Test
    void petugasMenyaringPendonorMencatatDonasiDanMembacaRiwayat() throws Exception {
        PembuatId.sinkronkan("SES", 0);
        PembuatId.sinkronkan("BAG", 0);
        SeedDataUji.buatJikaKosong(database);

        String petugas = masukPetugasDonor();
        String dataSkrining = """
                {"pendonorId":"DNR-0001","beratKg":60,"hemoglobin":13.5,
                 "sistolik":120,"diastolik":80,"punyaPenyakitMenular":false,
                 "sedangSakit":false,"hamilAtauMenyusui":false}
                """;

        HttpResponse<String> evaluasi = panggil("POST", "/api/screening", petugas, dataSkrining);
        assertEquals(200, evaluasi.statusCode(), evaluasi.body());
        assertEquals(Boolean.TRUE, bacaJson(evaluasi).get("layak"));

        HttpResponse<String> tanpaSesi = panggil("GET", "/api/history?type=donation", null, "");
        assertEquals(401, tanpaSesi.statusCode());

        HttpResponse<String> donasi = panggil("POST", "/api/donations", petugas, dataSkrining);
        assertEquals(200, donasi.statusCode(), donasi.body());
        String idSesi = String.valueOf(bacaJson(donasi).get("idSesi"));
        assertEquals("SES-0002", idSesi);

        HttpResponse<String> daftarPendonor = panggil("GET", "/api/donors", petugas, "");
        assertEquals(200, daftarPendonor.statusCode(), daftarPendonor.body());
        Map<?, ?> statusPendonor = ((List<?>) bacaJson(daftarPendonor).get("pendonor")).stream()
                .map(Map.class::cast).filter(item -> "DNR-0001".equals(item.get("id")))
                .findFirst().orElseThrow();
        assertEquals("SUDAH_DONOR", statusPendonor.get("statusDonor"));
        assertEquals("SUDAH_SCREENING", statusPendonor.get("statusSkrining"));

        HttpResponse<String> riwayat = panggil("GET", "/api/history?type=donation", petugas, "");
        assertEquals(200, riwayat.statusCode());
        List<?> daftarRiwayat = (List<?>) bacaJson(riwayat).get("riwayat");
        assertTrue(daftarRiwayat.stream().map(Map.class::cast)
                .anyMatch(item -> idSesi.equals(item.get("idSesi"))));

        try (Connection koneksi = database.getConnection();
             PreparedStatement pernyataan = koneksi.prepareStatement(
                     "SELECT COUNT(*) FROM produk_darah WHERE id_sesi=?")) {
            pernyataan.setString(1, idSesi);
            try (ResultSet hasil = pernyataan.executeQuery()) {
                assertTrue(hasil.next());
                assertEquals(2, hasil.getInt(1));
            }
        }
        try (Connection koneksi = database.getConnection();
             PreparedStatement pernyataan = koneksi.prepareStatement(
                     "SELECT id_kantong FROM produk_darah WHERE id_sesi=? ORDER BY id_kantong")) {
            pernyataan.setString(1, idSesi);
            try (ResultSet hasil = pernyataan.executeQuery()) {
                assertTrue(hasil.next());
                assertEquals("BAG-0085", hasil.getString(1));
                assertTrue(hasil.next());
                assertEquals("BAG-0086", hasil.getString(1));
            }
        }
    }

    @Test
    void pencatatanDonasiDapatMenolakUlangSkriningYangSudahTidakLayak() throws Exception {
        String petugas = masukPetugasDonor();
        String dataSkrining = """
                {"pendonorId":"DNR-0001","beratKg":60,"hemoglobin":13.5,
                 "sistolik":120,"diastolik":80,"punyaPenyakitMenular":false,
                 "sedangSakit":false,"hamilAtauMenyusui":false}
                """;

        HttpResponse<String> evaluasi = panggil("POST", "/api/screening", petugas, dataSkrining);
        assertEquals(200, evaluasi.statusCode());
        assertEquals(Boolean.TRUE, bacaJson(evaluasi).get("layak"));

        try (Connection koneksi = database.getConnection();
             PreparedStatement pernyataan = koneksi.prepareStatement(
                 "UPDATE pendonor SET tanggal_donor_terakhir=? WHERE id_pendonor=?")) {
            pernyataan.setString(1, java.time.LocalDate.now().minusDays(30).toString());
            pernyataan.setString(2, "DNR-0001");
            pernyataan.executeUpdate();
        }

        HttpResponse<String> donasi = panggil("POST", "/api/donations", petugas, dataSkrining);
        assertEquals(200, donasi.statusCode());
        assertEquals(Boolean.FALSE, bacaJson(donasi).get("layak"));
        assertTrue(String.valueOf(bacaJson(donasi).get("pesan")).contains("56 hari"));
        try (Connection koneksi = database.getConnection();
             PreparedStatement pernyataan = koneksi.prepareStatement(
                 "SELECT COUNT(*) FROM sesi_donasi WHERE id_pendonor=?")) {
            pernyataan.setString(1, "DNR-0001");
            try (ResultSet hasil = pernyataan.executeQuery()) {
                assertTrue(hasil.next());
                assertEquals(1, hasil.getInt(1));
            }
        }
    }
}

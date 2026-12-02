package ui;

import org.junit.jupiter.api.Test;
import util.PembuatId;
import util.SeedData;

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
        SeedData.buatJikaKosong(database);

        String petugas = masuk("STF-0002", "petugas123");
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
}

package ui;

import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UjiAlurPermintaanDistribusi extends PembantuUjiDonorIn {
    @Test
    void rumahSakitMengajukanPermintaanAdminMendistribusikanDanRiwayatTersimpan()
            throws Exception {
        String petugasRs = masuk("STF-0003", "rs123");
        HttpResponse<String> dibuat = panggil("POST", "/api/requests", petugasRs,
                "{\"golonganDarah\":\"O_POSITIF\",\"jenisProduk\":\"PRC\","
                        + "\"jumlah\":1,\"prioritas\":\"KRITIS\","
                        + "\"catatanKlinis\":\"Kebutuhan pasien\"}");
        assertEquals(200, dibuat.statusCode(), dibuat.body());
        String idPermintaan = String.valueOf(bacaJson(dibuat).get("idPermintaan"));

        HttpResponse<String> daftar = panggil("GET", "/api/requests", petugasRs, "");
        assertEquals(200, daftar.statusCode());
        List<?> permintaan = (List<?>) bacaJson(daftar).get("permintaan");
        assertTrue(permintaan.stream().map(Map.class::cast)
                .anyMatch(item -> idPermintaan.equals(item.get("idPermintaan"))));

        String admin = masuk("STF-0001", "admin123");
        HttpResponse<String> diproses = panggil("POST", "/api/distribution/process", admin, "");
        assertEquals(200, diproses.statusCode(), diproses.body());
        assertEquals("TERPENUHI", bacaJson(diproses).get("status"));
        assertEquals(1, ((Number) bacaJson(diproses).get("jumlahDialokasikan")).intValue());
        assertEquals(1, ((List<?>) bacaJson(diproses).get("idKantong")).size());

        HttpResponse<String> riwayat = panggil("GET", "/api/history?type=distribution", petugasRs, "");
        assertEquals(200, riwayat.statusCode());
        List<?> distribusi = (List<?>) bacaJson(riwayat).get("riwayat");
        assertTrue(distribusi.stream().map(Map.class::cast)
                .anyMatch(item -> idPermintaan.equals(item.get("idPermintaan"))));
        assertTrue(((List<?>) bacaJson(panggil("GET", "/api/requests/queue", admin, ""))
                .get("antrean")).isEmpty());
    }

    @Test
    void penolakanMenyimpanAlasanDanMengeluarkanPermintaanDariAntrean() throws Exception {
        String petugasRs = masuk("STF-0003", "rs123");
        HttpResponse<String> dibuat = panggil("POST", "/api/requests", petugasRs,
                "{\"golonganDarah\":\"A_POSITIF\",\"jenisProduk\":\"PRC\","
                        + "\"jumlah\":2,\"prioritas\":\"DARURAT\"}");
        String id = String.valueOf(bacaJson(dibuat).get("idPermintaan"));

        assertEquals(403, panggil("POST", "/api/requests/" + id + "/reject", petugasRs,
                "{\"alasan\":\"Stok tidak tersedia\"}").statusCode());
        String petugasDonor = masuk("STF-0002", "petugas123");
        assertEquals(403, panggil("POST", "/api/requests/" + id + "/reject", petugasDonor,
                "{\"alasan\":\"Stok tidak tersedia\"}").statusCode());

        String admin = masuk("STF-0001", "admin123");
        assertEquals(400, panggil("POST", "/api/requests/" + id + "/reject", admin,
                "{\"alasan\":\"  \"}").statusCode());
        HttpResponse<String> ditolak = panggil("POST", "/api/requests/" + id + "/reject", admin,
                "{\"alasan\":\"Permintaan tidak dapat dipenuhi saat ini\"}");
        assertEquals(200, ditolak.statusCode(), ditolak.body());
        assertEquals("DITOLAK", bacaJson(ditolak).get("status"));
        assertEquals("Permintaan tidak dapat dipenuhi saat ini", bacaJson(ditolak).get("alasanPenolakan"));
        assertTrue(((List<?>) bacaJson(panggil("GET", "/api/requests/queue", admin, ""))
                .get("antrean")).isEmpty());

        Map<?, ?> tersimpan = ((List<?>) bacaJson(panggil("GET", "/api/requests", petugasRs, ""))
                .get("permintaan")).stream().map(Map.class::cast)
                .filter(item -> id.equals(item.get("idPermintaan"))).findFirst().orElseThrow();
        assertEquals("DITOLAK", tersimpan.get("status"));
        assertEquals("Permintaan tidak dapat dipenuhi saat ini", tersimpan.get("alasanPenolakan"));
    }

    @Test
    void permintaanTertentuDapatDiprosesWalauAntreanTeratasKehabisanStok() throws Exception {
        try (Connection koneksi = database.getConnection();
             Statement perintah = koneksi.createStatement()) {
            perintah.executeUpdate("""
                UPDATE produk_darah SET status='DIBUANG'
                WHERE jenis_produk='PRC' AND golongan_darah='O_NEGATIF' AND status='TERSEDIA'
                """);
        }
        String petugasRs = masuk("STF-0003", "rs123");
        HttpResponse<String> teratas = panggil("POST", "/api/requests", petugasRs,
                "{\"golonganDarah\":\"O_NEGATIF\",\"jenisProduk\":\"PRC\","
                        + "\"jumlah\":1,\"prioritas\":\"KRITIS\"}");
        HttpResponse<String> dapatDiproses = panggil("POST", "/api/requests", petugasRs,
                "{\"golonganDarah\":\"O_POSITIF\",\"jenisProduk\":\"PRC\","
                        + "\"jumlah\":1,\"prioritas\":\"BIASA\"}");
        String idTeratas = String.valueOf(bacaJson(teratas).get("idPermintaan"));
        String idDapatDiproses = String.valueOf(bacaJson(dapatDiproses).get("idPermintaan"));

        String admin = masuk("STF-0001", "admin123");
        HttpResponse<String> posisiRs = panggil("GET", "/api/requests/queue", petugasRs, "");
        assertEquals(200, posisiRs.statusCode());
        Map<?, ?> barisTeratas = ((List<?>) bacaJson(posisiRs).get("antrean")).stream()
                .map(Map.class::cast)
                .filter(item -> idTeratas.equals(item.get("idPermintaan"))).findFirst().orElseThrow();
        assertEquals(1, ((Number) barisTeratas.get("posisiAntrean")).intValue());
        assertEquals(2, ((Number) barisTeratas.get("totalAntrean")).intValue());
        assertEquals(403, panggil("POST", "/api/distribution/process", petugasRs,
                "{\"idPermintaan\":\"" + idDapatDiproses + "\"}").statusCode());

        HttpResponse<String> hasil = panggil("POST", "/api/distribution/process", admin,
                "{\"idPermintaan\":\"" + idDapatDiproses + "\"}");
        assertEquals(200, hasil.statusCode(), hasil.body());
        assertEquals(idDapatDiproses, bacaJson(hasil).get("idPermintaan"));
        assertEquals(1, ((Number) bacaJson(hasil).get("jumlahDialokasikan")).intValue());
        assertEquals("TERPENUHI", bacaJson(hasil).get("status"));
        assertEquals(1, ((List<?>) bacaJson(hasil).get("idKantong")).size());

        HttpResponse<String> stokKosong = panggil("POST", "/api/distribution/process", admin,
                "{\"idPermintaan\":\"" + idTeratas + "\"}");
        assertEquals(400, stokKosong.statusCode());
        assertTrue(stokKosong.body().contains("Stok PRC golongan O- tidak tersedia; dibutuhkan 1 kantong"));
        Map<?, ?> masihAntre = ((List<?>) bacaJson(panggil("GET", "/api/requests/queue", admin, ""))
                .get("antrean")).stream().map(Map.class::cast)
                .filter(item -> idTeratas.equals(item.get("idPermintaan"))).findFirst().orElseThrow();
        assertEquals("MENUNGGU", masihAntre.get("status"));
    }

    @Test
    void migrasiMenambahKolomAlasanPenolakanUntukDatabaseLama() throws Exception {
        Path berkasLama = Files.createTempFile("donorin-permintaan-lama-", ".db");
        try {
            try (Connection koneksi = DriverManager.getConnection("jdbc:sqlite:" + berkasLama);
                 Statement perintah = koneksi.createStatement()) {
                perintah.execute("""
                    CREATE TABLE rumah_sakit (
                      id_rumah_sakit TEXT PRIMARY KEY, nama TEXT NOT NULL,
                      alamat TEXT NOT NULL, telepon TEXT NOT NULL
                    )
                    """);
                perintah.execute("""
                    INSERT INTO rumah_sakit VALUES('HSP-LAMA','RS Lama','Bandung','022')
                    """);
                perintah.execute("""
                    CREATE TABLE permintaan_darah (
                      id_permintaan TEXT PRIMARY KEY, id_rumah_sakit TEXT NOT NULL,
                      golongan_darah TEXT NOT NULL, jenis_produk TEXT NOT NULL, jumlah INTEGER NOT NULL,
                      jumlah_terpenuhi INTEGER NOT NULL DEFAULT 0, prioritas TEXT NOT NULL,
                      status TEXT NOT NULL, waktu_permintaan TEXT NOT NULL, catatan_klinis TEXT,
                      FOREIGN KEY(id_rumah_sakit) REFERENCES rumah_sakit(id_rumah_sakit)
                    )
                    """);
            }

            new util.PengelolaDatabase(berkasLama.toString()).buatSkema();
            try (Connection koneksi = DriverManager.getConnection("jdbc:sqlite:" + berkasLama);
                 PreparedStatement pernyataan = koneksi.prepareStatement(
                     "SELECT alasan_penolakan FROM permintaan_darah WHERE id_permintaan=?");
                 ResultSet hasil = pernyataan.executeQuery()) {
                assertFalse(hasil.next());
            } catch (java.sql.SQLException e) {
                fail("Kolom alasan_penolakan belum dimigrasikan", e);
            }
        } finally {
            Files.deleteIfExists(berkasLama);
        }
    }
}

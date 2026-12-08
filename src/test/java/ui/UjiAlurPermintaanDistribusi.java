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
    void hapusManualPermintaanMenungguSementaraKantongTerdistribusiDitolak() throws Exception {
        String petugasRs=masukPetugasRs();
        HttpResponse<String> dibuat=panggil("POST","/api/requests",petugasRs,
            "{\"golonganDarah\":\"O_POSITIF\",\"jenisProduk\":\"PRC\",\"jumlah\":1,"
            +"\"prioritas\":\"DARURAT\",\"catatanKlinis\":\"Uji hapus manual\"}");
        assertEquals(200,dibuat.statusCode(),dibuat.body());
        String idPermintaan=String.valueOf(bacaJson(dibuat).get("idPermintaan"));
        assertEquals("DARURAT",bacaJson(dibuat).get("prioritas"));

        String admin=masukAdmin();
        HttpResponse<String> dihapus=panggil("DELETE","/api/requests/"+idPermintaan,admin,"");
        assertEquals(200,dihapus.statusCode(),dihapus.body());
        List<?> antrean=(List<?>)bacaJson(panggil("GET","/api/requests/queue",admin,"")).get("antrean");
        assertTrue(antrean.stream().map(Map.class::cast)
            .noneMatch(p->idPermintaan.equals(p.get("idPermintaan"))));

        String idKantong;
        try(Connection koneksi=database.getConnection();
            PreparedStatement pilih=koneksi.prepareStatement(
                "SELECT id_kantong FROM produk_darah WHERE status='TERSEDIA' LIMIT 1");
            ResultSet hasil=pilih.executeQuery()){
            assertTrue(hasil.next());
            idKantong=hasil.getString(1);
        }
        try(Connection koneksi=database.getConnection();
            PreparedStatement ubah=koneksi.prepareStatement(
                "UPDATE produk_darah SET status='TERDISTRIBUSI' WHERE id_kantong=?")){
            ubah.setString(1,idKantong);
            assertEquals(1,ubah.executeUpdate());
        }
        assertEquals(409,panggil("DELETE","/api/stock/"+idKantong,admin,"").statusCode());
    }
    @Test
    void rumahSakitMengajukanPermintaanAdminMendistribusikanDanRiwayatTersimpan()
            throws Exception {
        String petugasRs = masukPetugasRs();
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

        String admin = masukAdmin();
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
        List<?> kantongDidistribusikan = (List<?>) bacaJson(diproses).get("idKantong");
        String pendonor = masukPendonor();
        HttpResponse<String> jejakPendonor = panggil("GET", "/api/history?type=distribution",
                pendonor, "");
        assertEquals(200, jejakPendonor.statusCode(), jejakPendonor.body());
        List<?> jejak = (List<?>) bacaJson(jejakPendonor).get("riwayat");
        Map<?, ?> kantongPendonor = jejak.stream().map(Map.class::cast)
                .filter(item -> kantongDidistribusikan.contains(item.get("idKantong")))
                .findFirst().orElseThrow();
        assertEquals("Rumah Sakit 1", kantongPendonor.get("namaRumahSakit"));
        assertEquals("TERDISTRIBUSI", kantongPendonor.get("status"));
        String pendonorLain = masukPendonor("DNR-0002");
        assertTrue(((List<?>) bacaJson(panggil("GET", "/api/history?type=distribution",
                pendonorLain, "")).get("riwayat")).isEmpty());
        assertTrue(((List<?>) bacaJson(panggil("GET", "/api/requests/queue", admin, ""))
                .get("antrean")).isEmpty());
    }

    @Test
    void adminDapatMemilihKantongKompatibelUntukPermintaanDanMelihatPemiliknya()
            throws Exception {
        String petugasRs = masukPetugasRs();
        HttpResponse<String> dibuat = panggil("POST", "/api/requests", petugasRs,
                "{\"golonganDarah\":\"O_POSITIF\",\"jenisProduk\":\"PRC\","
                        + "\"jumlah\":2,\"prioritas\":\"BIASA\"}");
        assertEquals(200, dibuat.statusCode(), dibuat.body());
        String idPermintaan = String.valueOf(bacaJson(dibuat).get("idPermintaan"));

        String admin = masukAdmin();
        HttpResponse<String> kandidat = panggil("GET",
                "/api/distribution/requests/" + idPermintaan + "/candidates", admin, "");
        assertEquals(200, kandidat.statusCode(), kandidat.body());
        List<?> kantongKompatibel = (List<?>) bacaJson(kandidat).get("kantong");
        assertFalse(kantongKompatibel.isEmpty());
        Map<?, ?> pilihan = (Map<?, ?>) kantongKompatibel.get(0);
        assertEquals("Asep Wibawa", pilihan.get("namaPendonor"));
        String idKantong = String.valueOf(pilihan.get("idKantong"));
        List<?> stok = (List<?>) bacaJson(panggil("GET", "/api/stock", admin, ""))
                .get("produk");
        String kantongTidakKompatibel = String.valueOf(stok.stream().map(Map.class::cast)
                .filter(item -> "FFP".equals(item.get("jenisProduk"))
                        && "TERSEDIA".equals(item.get("status")))
                .findFirst().orElseThrow().get("idKantong"));

        assertEquals(400, panggil("POST", "/api/distribution/process", admin,
                "{\"idPermintaan\":\"" + idPermintaan + "\",\"idKantong\":[\""
                        + kantongTidakKompatibel + "\"]}").statusCode());
        assertEquals(400, panggil("POST", "/api/distribution/process", admin,
                "{\"idPermintaan\":\"" + idPermintaan + "\",\"idKantong\":[\""
                        + idKantong + "\",\"" + idKantong + "\"]}").statusCode());

        HttpResponse<String> hasil = panggil("POST", "/api/distribution/process", admin,
                "{\"idPermintaan\":\"" + idPermintaan + "\",\"idKantong\":[\""
                        + idKantong + "\"]}");
        assertEquals(200, hasil.statusCode(), hasil.body());
        assertEquals(idPermintaan, bacaJson(hasil).get("idPermintaan"));
        assertEquals(List.of(idKantong), bacaJson(hasil).get("idKantong"));
        assertEquals("SEBAGIAN", bacaJson(hasil).get("status"));
        assertEquals(1, ((Number) bacaJson(hasil).get("jumlahDialokasikan")).intValue());

        assertEquals(403, panggil("GET",
                "/api/distribution/requests/" + idPermintaan + "/candidates",
                masukPetugasDonor(), "").statusCode());
    }

    @Test
    void adminDapatMencadangkanManualDanKantongCadanganTidakDialokasikan() throws Exception {
        String admin = masukAdmin();
        List<?> produk = (List<?>) bacaJson(panggil("GET", "/api/stock", admin, ""))
                .get("produk");
        String idKantong = String.valueOf(produk.stream().map(Map.class::cast)
                .filter(item -> "O_POSITIF".equals(item.get("golonganDarah"))
                        && "PRC".equals(item.get("jenisProduk"))
                        && "TERSEDIA".equals(item.get("status")))
                .findFirst().orElseThrow().get("idKantong"));

        HttpResponse<String> dicadangkan = panggil("POST",
                "/api/stock/" + idKantong + "/reserve", admin, "{}");
        assertEquals(200, dicadangkan.statusCode(), dicadangkan.body());
        assertEquals("DICADANGKAN",
                ((Map<?, ?>) bacaJson(dicadangkan).get("produk")).get("status"));
        assertEquals(409, panggil("POST", "/api/stock/" + idKantong + "/reserve",
                admin, "{}").statusCode());
        assertEquals(403, panggil("POST", "/api/stock/" + idKantong + "/release-reservation",
                masukPetugasDonor(), "{}").statusCode());

        String petugasRs = masukPetugasRs();
        HttpResponse<String> dibuat = panggil("POST", "/api/requests", petugasRs,
                "{\"golonganDarah\":\"O_POSITIF\",\"jenisProduk\":\"PRC\","
                        + "\"jumlah\":1,\"prioritas\":\"KRITIS\"}");
        String idPermintaan = String.valueOf(bacaJson(dibuat).get("idPermintaan"));
        HttpResponse<String> hasilDistribusi = panggil("POST", "/api/distribution/process",
                admin, "{\"idPermintaan\":\"" + idPermintaan + "\"}");
        assertEquals(200, hasilDistribusi.statusCode(), hasilDistribusi.body());
        assertFalse(((List<?>) bacaJson(hasilDistribusi).get("idKantong")).contains(idKantong));

        HttpResponse<String> dilepas = panggil("POST",
                "/api/stock/" + idKantong + "/release-reservation", admin, "{}");
        assertEquals(200, dilepas.statusCode(), dilepas.body());
        assertEquals("TERSEDIA",
                ((Map<?, ?>) bacaJson(dilepas).get("produk")).get("status"));
    }

    @Test
    void penolakanMenyimpanAlasanDanMengeluarkanPermintaanDariAntrean() throws Exception {
        String petugasRs = masukPetugasRs();
        HttpResponse<String> dibuat = panggil("POST", "/api/requests", petugasRs,
                "{\"golonganDarah\":\"A_POSITIF\",\"jenisProduk\":\"PRC\","
                        + "\"jumlah\":2,\"prioritas\":\"DARURAT\"}");
        String id = String.valueOf(bacaJson(dibuat).get("idPermintaan"));

        assertEquals(403, panggil("POST", "/api/requests/" + id + "/reject", petugasRs,
                "{\"alasan\":\"Stok tidak tersedia\"}").statusCode());
        String petugasDonor = masukPetugasDonor();
        assertEquals(403, panggil("POST", "/api/requests/" + id + "/reject", petugasDonor,
                "{\"alasan\":\"Stok tidak tersedia\"}").statusCode());

        String admin = masukAdmin();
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
        String petugasRs = masukPetugasRs();
        HttpResponse<String> teratas = panggil("POST", "/api/requests", petugasRs,
                "{\"golonganDarah\":\"O_NEGATIF\",\"jenisProduk\":\"PRC\","
                        + "\"jumlah\":1,\"prioritas\":\"KRITIS\"}");
        HttpResponse<String> dapatDiproses = panggil("POST", "/api/requests", petugasRs,
                "{\"golonganDarah\":\"O_POSITIF\",\"jenisProduk\":\"PRC\","
                        + "\"jumlah\":1,\"prioritas\":\"BIASA\"}");
        String idTeratas = String.valueOf(bacaJson(teratas).get("idPermintaan"));
        String idDapatDiproses = String.valueOf(bacaJson(dapatDiproses).get("idPermintaan"));

        String admin = masukAdmin();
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

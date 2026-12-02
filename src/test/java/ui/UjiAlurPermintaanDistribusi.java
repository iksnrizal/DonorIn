package ui;

import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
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
        HttpResponse<String> diproses = panggil("POST", "/api/distribution/process", admin, "{}");
        assertEquals(200, diproses.statusCode(), diproses.body());
        assertEquals("TERPENUHI", bacaJson(diproses).get("status"));

        HttpResponse<String> riwayat = panggil("GET", "/api/history?type=distribution", petugasRs, "");
        assertEquals(200, riwayat.statusCode());
        List<?> distribusi = (List<?>) bacaJson(riwayat).get("riwayat");
        assertTrue(distribusi.stream().map(Map.class::cast)
                .anyMatch(item -> idPermintaan.equals(item.get("idPermintaan"))));
        assertTrue(((List<?>) bacaJson(panggil("GET", "/api/requests/queue", admin, ""))
                .get("antrean")).isEmpty());
    }
}

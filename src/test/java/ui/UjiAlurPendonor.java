package ui;

import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UjiAlurPendonor extends PembantuUjiDonorIn {
    @Test
    void pendonorMasukMengajukanJadwalDanMembacaProfilTersimpan() throws Exception {
        assertEquals(401, panggil("POST", "/api/login", null,
                "{\"id\":\"DNR-0001\",\"password\":\"" + util.KredensialUji.buat() + "\"}").statusCode());

        String token = masukPendonor();
        HttpResponse<String> sesi = panggil("GET", "/api/session", token, "");
        assertEquals(200, sesi.statusCode());
        assertEquals("PENDONOR", bacaJson(sesi).get("peran"));

        HttpResponse<String> jadwal = panggil("POST", "/api/donors/DNR-0001/schedule", token,
                "{\"tanggalJadwal\":\"2027-01-15\",\"idRumahSakit\":\"HSP-0001\"}");
        assertEquals(200, jadwal.statusCode(), jadwal.body());

        HttpResponse<String> profil = panggil("GET", "/api/donors", token, "");
        assertEquals(200, profil.statusCode());
        List<?> pendonor = (List<?>) bacaJson(profil).get("pendonor");
        Map<?, ?> tersimpan = (Map<?, ?>) pendonor.getFirst();
        assertEquals("2027-01-15", tersimpan.get("tanggalJadwal"));
        assertNull(tersimpan.get("idRumahSakit"));
        assertEquals(403, panggil("GET", "/api/donors/DNR-0002", token, "").statusCode());
    }
}

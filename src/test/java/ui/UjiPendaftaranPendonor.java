package ui;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class UjiPendaftaranPendonor extends PembantuUjiDonorIn {
    @Test
    void pendaftaranMembatasiUsiaPadaRentangTujuhBelasSampaiEnamPuluhTahun() throws Exception {
        String admin = masuk("STF-0001", "admin123");

        var terlaluMuda = panggil("POST", "/api/donors", admin, dataPendonor(LocalDate.now().minusYears(16)));
        assertEquals(400, terlaluMuda.statusCode());
        assertTrue(terlaluMuda.body().contains("17-60 tahun"));

        var terlaluTua = panggil("POST", "/api/donors", admin, dataPendonor(LocalDate.now().minusYears(61)));
        assertEquals(400, terlaluTua.statusCode());

        var usiaMinimum = panggil("POST", "/api/donors", admin, dataPendonor(LocalDate.now().minusYears(17)));
        assertEquals(200, usiaMinimum.statusCode(), usiaMinimum.body());

        var usiaMaksimum = panggil("POST", "/api/donors", admin, dataPendonor(LocalDate.now().minusYears(60)));
        assertEquals(200, usiaMaksimum.statusCode(), usiaMaksimum.body());
    }

    @Test
    void petugasDonorDapatMendaftarkanPendonorBerusiaDiAtasTujuhBelasTahun() throws Exception {
        String petugas = masuk("STF-0002", "petugas123");
        var respons = panggil("POST", "/api/donors", petugas,
            dataPendonor(LocalDate.now().minusYears(18)));

        assertEquals(200, respons.statusCode(), respons.body());
        assertTrue(respons.body().contains("\"tanggalLahir\":\"" +
            LocalDate.now().minusYears(18) + "\""));
    }

    @Test
    void penghapusanPendonorDenganRiwayatMengembalikanKonflik409() throws Exception {
        String admin = masuk("STF-0001", "admin123");
        var respons = panggil("DELETE", "/api/donors/DNR-0001", admin, "");

        assertEquals(409, respons.statusCode());
        assertTrue(respons.body().contains("riwayat donasi"));
    }

    private String dataPendonor(LocalDate tanggalLahir) {
        return """
            {"nama":"Pendonor Uji","telepon":"081234567890","tanggalLahir":"%s",
             "golonganDarah":"O_POSITIF","beratKg":60,"alamat":"Bandung","password":""}
            """.formatted(tanggalLahir);
    }
}

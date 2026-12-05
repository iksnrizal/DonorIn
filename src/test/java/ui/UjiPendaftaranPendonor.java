package ui;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class UjiPendaftaranPendonor extends PembantuUjiDonorIn {
    @Test
    void pendaftaranMembatasiUsiaPadaRentangTujuhBelasSampaiEnamPuluhTahun() throws Exception {
        String admin = masukAdmin();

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
        String petugas = masukPetugasDonor();
        var respons = panggil("POST", "/api/donors", petugas,
            dataPendonor(LocalDate.now().minusYears(18)));

        assertEquals(200, respons.statusCode(), respons.body());
        assertTrue(respons.body().contains("\"tanggalLahir\":\"" +
            LocalDate.now().minusYears(18) + "\""));
    }

    @Test
    void pendonorDapatMendaftarTanpaDataMedisDanPerannyaDitetapkanServer() throws Exception {
        String sandi=util.KredensialUji.AKUN_BARU;
        var respons=panggil("POST","/api/donors/register",null,"""
            {"nama":"Pendaftar Uji","telepon":"%s","tanggalLahir":"%s",
             "jenisKelamin":"PEREMPUAN","username":"pendonor.uji","alamat":"Alamat Uji","password":"%s"}
            """.formatted(util.DataUji.nomorPonsel(),LocalDate.now().minusYears(25),sandi));
        assertEquals(200,respons.statusCode(),respons.body());
        var pendonor=bacaJson(respons);
        assertNull(pendonor.get("golonganDarah"));
        assertNull(pendonor.get("beratKg"));
        assertEquals("pendonor.uji",pendonor.get("username"));

        var masuk=panggil("POST","/api/login",null,
            "{\"username\":\"PENDONOR.UJI\",\"password\":\""+sandi+"\"}");
        assertEquals(200,masuk.statusCode(),masuk.body());
        assertEquals("PENDONOR",bacaJson(masuk).get("peran"));
        assertEquals(401,panggil("POST","/api/login",null,
            "{\"username\":\""+pendonor.get("id")+"\",\"password\":\""+sandi+"\"}").statusCode());
        var jenisKelaminTidakValid=panggil("POST","/api/donors/register",null,"""
            {"nama":"Pendaftar Uji","telepon":"%s","tanggalLahir":"%s",
             "jenisKelamin":"LAINNYA","username":"gender.invalid","alamat":"Alamat Uji","password":"%s"}
            """.formatted(util.DataUji.nomorPonsel(),LocalDate.now().minusYears(25),sandi));
        assertEquals(400,jenisKelaminTidakValid.statusCode());
        assertTrue(jenisKelaminTidakValid.body().contains("Jenis kelamin harus"));
    }

    @Test
    void akunPendonorLamaDapatDiberiUsernameDanAkunBaruTidakMasukDenganId() throws Exception {
        String admin=masukAdmin();
        var diperbarui=panggil("PUT","/api/donors/DNR-0001",admin,
            "{\"username\":\"pendonor.lama\"}");
        assertEquals(200,diperbarui.statusCode(),diperbarui.body());
        assertEquals(200,panggil("POST","/api/login",null,
            "{\"username\":\"pendonor.lama\",\"password\":\""+util.KredensialUji.PENDONOR+"\"}").statusCode());
        assertEquals(401,panggil("POST","/api/login",null,
            "{\"username\":\"DNR-0001\",\"password\":\""+util.KredensialUji.PENDONOR+"\"}").statusCode());
    }

    @Test
    void usernamePendonorHarusUnikTanpaMembedakanHurufBesarKecil() throws Exception {
        String data = """
            {"nama":"Pendaftar Uji","telepon":"%s","tanggalLahir":"%s",
             "jenisKelamin":"LAKI_LAKI","username":"pendonor.uji","alamat":"Alamat Uji","password":"%s"}
            """.formatted(util.DataUji.nomorPonsel(),LocalDate.now().minusYears(25),
                util.KredensialUji.AKUN_BARU);
        assertEquals(200,panggil("POST","/api/donors/register",null,data).statusCode());
        var duplikat=panggil("POST","/api/donors/register",null,
            data.replace("pendonor.uji","PENDONOR.UJI"));
        assertEquals(409,duplikat.statusCode());
        assertTrue(duplikat.body().contains("Username sudah digunakan"));
    }

    @Test
    void usernamePendonorTidakBolehMenggunakanUsernameAkunStaf() throws Exception {
        var respons=panggil("POST","/api/donors/register",null,"""
            {"nama":"Pendaftar Uji","telepon":"%s","tanggalLahir":"%s",
             "jenisKelamin":"LAKI_LAKI","username":"ADMIN.UJI","alamat":"Alamat Uji","password":"%s"}
            """.formatted(util.DataUji.nomorPonsel(),LocalDate.now().minusYears(25),
                util.KredensialUji.AKUN_BARU));
        assertEquals(409,respons.statusCode());
        assertTrue(respons.body().contains("Username sudah digunakan"));
    }

    @Test
    void pendaftaranTidakMenggunakanKataSandiDefault() throws Exception {
        String admin = masukAdmin();
        String tanggalLahir = LocalDate.now().minusYears(25).toString();

        var tanpaKataSandi = panggil("POST", "/api/donors", admin,
            dataPendonor(LocalDate.parse(tanggalLahir), ""));
        assertEquals(400, tanpaKataSandi.statusCode());
        assertTrue(tanpaKataSandi.body().contains("password wajib diisi"));

        var kataSandiPendek = panggil("POST", "/api/donors", admin,
            dataPendonor(LocalDate.parse(tanggalLahir), "x".repeat(7)));
        assertEquals(400, kataSandiPendek.statusCode());
        assertTrue(kataSandiPendek.body().contains("sedikitnya 8 karakter"));
    }

    @Test
    void penghapusanPendonorDenganRiwayatMengembalikanKonflik409() throws Exception {
        String admin = masukAdmin();
        var respons = panggil("DELETE", "/api/donors/DNR-0001", admin, "");

        assertEquals(409, respons.statusCode());
        assertTrue(respons.body().contains("riwayat donasi"));
    }

    private String dataPendonor(LocalDate tanggalLahir) {
        return dataPendonor(tanggalLahir, util.KredensialUji.AKUN_BARU);
    }

    private String dataPendonor(LocalDate tanggalLahir, String kataSandi) {
        return """
            {"nama":"Pendonor Uji","telepon":"%s","tanggalLahir":"%s",
             "golonganDarah":"O_POSITIF","beratKg":60,"alamat":"Bandung","password":"%s"}
            """.formatted(util.DataUji.nomorPonsel(), tanggalLahir, kataSandi);
    }
}

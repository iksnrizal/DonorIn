package ui;

import model.Admin;
import model.PetugasDonor;
import org.junit.jupiter.api.Test;
import repository.StafRepository;
import util.KredensialUji;

import java.net.URI;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UjiSetupAwal extends PembantuUjiDonorIn {
    @Override
    protected boolean gunakanDataDemo() {
        return false;
    }

    @Test
    void databaseTanpaAdminMemintaSetupDanMengizinkanHost() throws Exception {
        var respons = panggil("GET", "/api/setup/status", null, "");
        assertEquals(200, respons.statusCode());

        Map<?, ?> status = bacaJson(respons);
        assertEquals(Boolean.TRUE, status.get("setupRequired"));
        assertEquals(Boolean.FALSE, status.get("demoMode"));
        assertEquals(Boolean.TRUE, status.get("setupAllowed"));
    }

    @Test
    void alamatWebViewMenggunakanLoopbackIpv4() {
        URI alamat = URI.create(AplikasiDonorIn.alamatLokal(8080));
        assertEquals("127.0.0.1", alamat.getHost());
    }

    @Test
    void setupTetapTersediaJikaStafAdaTetapiBelumAdaAdmin() throws Exception {
        StafRepository staf = new StafRepository(database);
        PetugasDonor petugas = new PetugasDonor("STF-0002", "Petugas Uji",
            util.DataUji.nomorPonsel(), LocalDate.now().minusYears(30));
        petugas.setHashKataSandi(util.PenghashSandi.buatHash(KredensialUji.PETUGAS_DONOR));
        staf.save(petugas);

        Map<?, ?> status = bacaJson(panggil("GET", "/api/setup/status", null, ""));
        assertEquals(Boolean.TRUE, status.get("setupRequired"));

        var dibuat = panggil("POST", "/api/setup", null,
            dataSetup(LocalDate.now().minusYears(17), util.DataUji.nomorPonsel(),
                KredensialUji.ADMIN_SETUP, KredensialUji.ADMIN_SETUP));
        assertEquals(200, dibuat.statusCode(), dibuat.body());
        assertEquals("STF-0001", bacaJson(dibuat).get("id"));
    }

    @Test
    void adminPertamaMemilikiIdDanPeranYangDitetapkanServer() throws Exception {
        String sandi = KredensialUji.ADMIN_SETUP;
        String telepon=util.DataUji.nomorPonsel();
        var dibuat = panggil("POST", "/api/setup", null,
            dataSetup(LocalDate.now().minusYears(17), "+62"+telepon.substring(1), sandi, sandi));
        assertEquals(200, dibuat.statusCode(), dibuat.body());
        assertEquals("STF-0001", bacaJson(dibuat).get("id"));

        Admin admin = (Admin) new StafRepository(database).findById("STF-0001").orElseThrow();
        assertEquals("ADMIN", admin.getPeran());
        assertNotEquals(sandi, admin.getHashKataSandi());
        assertTrue(admin.getHashKataSandi().contains(":"));
        assertTrue(admin.verifikasiKataSandi(sandi));

        var login = panggil("POST", "/api/login", null,
            "{\"username\":\"admin.pertama\",\"password\":\"" + sandi + "\"}");
        assertEquals(200, login.statusCode(), login.body());
        assertEquals("ADMIN", bacaJson(login).get("peran"));
        assertEquals(401,panggil("POST","/api/login",null,
            "{\"id\":\"STF-0001\",\"password\":\""+sandi+"\"}").statusCode());
        assertEquals(Boolean.FALSE,
            bacaJson(panggil("GET", "/api/setup/status", null, "")).get("setupRequired"));
    }

    @Test
    void setupYangDiulangDitolakDengan403() throws Exception {
        String sandi = KredensialUji.ADMIN_SETUP;
        String data = dataSetup(LocalDate.now().minusYears(20), util.DataUji.nomorPonsel(), sandi, sandi);
        assertEquals(200, panggil("POST", "/api/setup", null, data).statusCode());
        assertEquals(403, panggil("POST", "/api/setup", null, data).statusCode());
        assertEquals(403, panggil("POST", "/api/setup/admin", null, data).statusCode());
    }

    @Test
    void setupMenolakNomorHPTanggalUsiaDanKonfirmasiYangTidakValid() throws Exception {
        LocalDate tujuhBelasTahun = LocalDate.now().minusYears(17);
        String sandi = KredensialUji.ADMIN_SETUP;

        assertEquals(400, panggil("POST", "/api/setup", null,
            dataSetup(tujuhBelasTahun, util.DataUji.nomorPonsel().substring(2), sandi, sandi)).statusCode());
        assertEquals(400, panggil("POST", "/api/setup", null,
            dataSetup(LocalDate.now().minusYears(16), util.DataUji.nomorPonsel(), sandi, sandi)).statusCode());
        assertEquals(400, panggil("POST", "/api/setup", null,
            dataSetup(LocalDate.now().plusDays(1), util.DataUji.nomorPonsel(), sandi, sandi)).statusCode());
        assertEquals(400, panggil("POST", "/api/setup", null,
            dataSetup(tujuhBelasTahun, util.DataUji.nomorPonsel(), sandi, KredensialUji.buat())).statusCode());

        String pendek = "x".repeat(7);
        assertEquals(400, panggil("POST", "/api/setup", null,
            dataSetup(tujuhBelasTahun, util.DataUji.nomorPonsel(), pendek, pendek)).statusCode());
    }

    @Test
    void setupMenolakTanggalYangTidakLengkapDanKonfirmasiKosong() throws Exception {
        var tanggalTidakValid = panggil("POST", "/api/setup", null, """
            {"nama":"Admin Pertama","telepon":"%s",
             "tanggalLahir":"22","password":"%s","konfirmasiPassword":"%s"}
            """.formatted(util.DataUji.nomorPonsel(), KredensialUji.ADMIN_SETUP, KredensialUji.ADMIN_SETUP));
        assertEquals(400, tanggalTidakValid.statusCode());
        assertTrue(tanggalTidakValid.body().contains("Tanggal lahir tidak valid"));

        var konfirmasiKosong = panggil("POST", "/api/setup", null,
            dataSetup(LocalDate.now().minusYears(20), util.DataUji.nomorPonsel(),
                KredensialUji.ADMIN_SETUP, ""));
        assertEquals(400, konfirmasiKosong.statusCode());
        assertTrue(konfirmasiKosong.body().contains("konfirmasiPassword wajib diisi"));
    }

    private String dataSetup(LocalDate tanggalLahir, String telepon,
                             String sandi, String konfirmasi) {
        return """
            {"nama":"Admin Pertama","username":"admin.pertama","telepon":"%s","tanggalLahir":"%s",
             "password":"%s","konfirmasiPassword":"%s"}
            """.formatted(telepon, tanggalLahir, sandi, konfirmasi);
    }
}

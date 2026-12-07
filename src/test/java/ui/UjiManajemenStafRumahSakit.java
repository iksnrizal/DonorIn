package ui;

import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UjiManajemenStafRumahSakit extends PembantuUjiDonorIn {
    @Test
    void akunStafTambahanDapatDihapusManualTetapiAkunAktifDitolak() throws Exception {
        String admin=masukAdmin();
        HttpResponse<String> dibuat=panggil("POST","/api/staff",admin,
            "{\"nama\":\"Staf Hapus\",\"username\":\"staf.hapus\",\"telepon\":\""+util.DataUji.nomorPonsel()+"\","
            +"\"tanggalLahir\":\"1992-04-10\",\"peran\":\"PETUGAS_DONOR\",\"password\":\"Rahasia123\"}");
        assertEquals(200,dibuat.statusCode(),dibuat.body());
        String id=String.valueOf(bacaJson(dibuat).get("idStaf"));
        assertEquals(200,panggil("DELETE","/api/staff/"+id,admin,"").statusCode());
        assertEquals(409,panggil("DELETE","/api/staff/STF-0001",admin,"").statusCode());
    }
    @Test
    void adminDapatMembuatAkunAdminTambahan() throws Exception {
        String sandi = util.KredensialUji.AKUN_BARU;
        var respons = panggil("POST", "/api/staff", masukAdmin(),
            "{\"nama\":\"Admin Tambahan\",\"telepon\":\"" + util.DataUji.nomorPonsel() + "\","
                + "\"username\":\"admin.tambahan\",\"tanggalLahir\":\"1990-06-12\",\"peran\":\"ADMIN\","
                + "\"password\":\"" + sandi + "\"}");
        assertEquals(200,respons.statusCode(),respons.body());
        Map<?,?> admin = bacaJson(respons);
        assertEquals("ADMIN",admin.get("peran"));
        assertEquals(200,panggil("POST","/api/login",null,
            "{\"username\":\"admin.tambahan\",\"password\":\"" + sandi + "\"}").statusCode());
        assertEquals(401,panggil("POST","/api/login",null,
            "{\"id\":\"" + admin.get("idStaf") + "\",\"password\":\"" + sandi + "\"}").statusCode());
    }

    @Test
    void usernameStafTidakBolehMenggunakanUsernamePendonor() throws Exception {
        var respons=panggil("POST","/api/staff",masukAdmin(),"""
            {"nama":"Staf Baru","username":"ASEP.WIBAWA","telepon":"%s",
             "tanggalLahir":"1995-06-12","peran":"PETUGAS_DONOR","password":"%s"}
            """.formatted(util.DataUji.nomorPonsel(),util.KredensialUji.AKUN_BARU));
        assertEquals(409,respons.statusCode());
        assertTrue(respons.body().contains("Username sudah digunakan"));
    }

    @Test
    void fontLokalDisajikanDenganTipeKontenWebfont() throws Exception {
        HttpResponse<String> font = panggil("GET", "/fonts/Inter-latin.woff2", null, "");
        assertEquals(200, font.statusCode());
        assertEquals("font/woff2", font.headers().firstValue("Content-Type").orElse(""));
    }

    @Test
    void akunStafDapatDibuatDanKataSandiTidakPernahDikirimKembali() throws Exception {
        String admin = masukAdmin();
        String sandiAwal = util.KredensialUji.AKUN_BARU;
        String sandiBaru = util.KredensialUji.AKUN_BARU_DIPERBARUI;
        HttpResponse<String> dibuat = panggil("POST", "/api/staff", admin,
                "{\"nama\":\"Staf Rumah Sakit Baru\",\"telepon\":\"" + util.DataUji.nomorPonsel() + "\","
                        + "\"tanggalLahir\":\"1995-06-12\",\"peran\":\"PETUGAS_RS\","
                        + "\"idRumahSakit\":\"HSP-0001\",\"password\":\"" + sandiAwal + "\"}");
        assertEquals(200, dibuat.statusCode(), dibuat.body());
        Map<?, ?> akun = bacaJson(dibuat);
        String id = String.valueOf(akun.get("idStaf"));
        assertTrue(id.matches("STF-[0-9]{4}"));
        assertEquals("PETUGAS_RS", akun.get("peran"));
        assertEquals("HSP-0001", akun.get("idRumahSakit"));
        assertNotNull(akun.get("username"));
        assertEquals(true, akun.get("wajibGantiKataSandi"));
        assertFalse(dibuat.body().contains("hash"));
        assertFalse(dibuat.body().contains(sandiAwal));

        String hashAwal;
        try (Connection koneksi = database.getConnection();
             PreparedStatement pernyataan = koneksi.prepareStatement(
                     "SELECT hash_kata_sandi FROM staf WHERE id_staf=?")) {
            pernyataan.setString(1, id);
            try (ResultSet hasil = pernyataan.executeQuery()) {
                assertTrue(hasil.next());
                hashAwal = hasil.getString(1);
            }
        }
        assertNotEquals(sandiAwal, hashAwal);
        assertTrue(util.PenghashSandi.verifikasi(sandiAwal, hashAwal));

        HttpResponse<String> daftar = panggil("GET", "/api/staff", admin, "");
        assertEquals(200, daftar.statusCode());
        assertTrue(daftar.body().contains(id));
        assertFalse(daftar.body().contains("hash"));
        assertFalse(daftar.body().contains(sandiAwal));

        HttpResponse<String> diperbarui = panggil("PUT", "/api/staff/" + id, admin,
                "{\"nama\":\"Staf Rumah Sakit Diperbarui\",\"password\":\"" + sandiBaru + "\"}");
        assertEquals(200, diperbarui.statusCode(), diperbarui.body());
        assertEquals("Staf Rumah Sakit Diperbarui", bacaJson(diperbarui).get("nama"));
        assertEquals("HSP-0001", bacaJson(diperbarui).get("idRumahSakit"));
        assertFalse(diperbarui.body().contains("hash"));
        assertFalse(diperbarui.body().contains(sandiBaru));
        assertEquals(200, panggil("POST", "/api/login", null,
                "{\"username\":\"" + akun.get("username") + "\",\"password\":\"" + sandiBaru + "\"}").statusCode());
        assertEquals(401, panggil("POST", "/api/login", null,
                "{\"id\":\"" + id + "\",\"password\":\"" + sandiBaru + "\"}").statusCode());
    }

    @Test
    void hanyaAdminDapatMengaksesEndpointStaf() throws Exception {
        String sandiAkunBaru = util.KredensialUji.AKUN_BARU;
        String isi = "{\"nama\":\"Staf Baru\",\"telepon\":\"" + util.DataUji.nomorPonsel() + "\","
                + "\"tanggalLahir\":\"1995-06-12\",\"peran\":\"PETUGAS_DONOR\","
                + "\"password\":\"" + sandiAkunBaru + "\"}";
        for (String[] akun : List.of(
                new String[]{"STF-0002", util.KredensialUji.PETUGAS_DONOR},
                new String[]{"STF-0003", util.KredensialUji.PETUGAS_RS},
                new String[]{"DNR-0001", util.KredensialUji.PENDONOR})) {
            String token = masuk(akun[0], akun[1]);
            assertEquals(403, panggil("GET", "/api/staff", token, "").statusCode());
            assertEquals(403, panggil("POST", "/api/staff", token, isi).statusCode());
            assertEquals(403, panggil("PUT", "/api/staff/STF-0002", token,
                    "{\"nama\":\"Diubah\"}").statusCode());
        }
    }

    @Test
    void menolakPeranTidakValidDanRumahSakitTidakValidUntukPetugasRs() throws Exception {
        String admin = masukAdmin();
        String sandiAkunBaru = util.KredensialUji.AKUN_BARU;
        String dasar = "{\"nama\":\"Staf Baru\",\"telepon\":\"" + util.DataUji.nomorPonsel() + "\","
                + "\"tanggalLahir\":\"1995-06-12\",\"password\":\"" + sandiAkunBaru + "\"";
        HttpResponse<String> peranSalah = panggil("POST", "/api/staff", admin,
                dasar + ",\"peran\":\"PETUGAS_DISTRIBUSI\"}");
        assertEquals(400, peranSalah.statusCode());
        assertTrue(peranSalah.body().contains("Peran akun baru harus"));

        HttpResponse<String> tanpaTanggalLahir = panggil("POST", "/api/staff", admin,
                "{\"nama\":\"Staf Baru\",\"telepon\":\"" + util.DataUji.nomorPonsel() + "\","
                        + "\"peran\":\"PETUGAS_DONOR\",\"password\":\"" + sandiAkunBaru + "\"}");
        assertEquals(400, tanpaTanggalLahir.statusCode());
        assertTrue(tanpaTanggalLahir.body().contains("tanggalLahir wajib diisi"));

        HttpResponse<String> tanpaRumahSakit = panggil("POST", "/api/staff", admin,
                dasar + ",\"peran\":\"PETUGAS_RS\"}");
        assertEquals(400, tanpaRumahSakit.statusCode());
        assertTrue(tanpaRumahSakit.body().contains("idRumahSakit wajib diisi"));

        HttpResponse<String> rumahSakitTidakValid = panggil("POST", "/api/staff", admin,
                dasar + ",\"peran\":\"PETUGAS_RS\",\"idRumahSakit\":\"HSP-9999\"}");
        assertEquals(400, rumahSakitTidakValid.statusCode());
        assertTrue(rumahSakitTidakValid.body().contains("Rumah sakit PETUGAS_RS tidak ditemukan"));
        HttpResponse<String> peranSalahSaatMengubah = panggil("PUT", "/api/staff/STF-0002", admin,
                "{\"peran\":\"PETUGAS_DISTRIBUSI\"}");
        assertEquals(400, peranSalahSaatMengubah.statusCode());
    }

    @Test
    void rumahSakitDenganPermintaanTidakDapatDihapusTetapiDapatDinonaktifkan() throws Exception {
        String petugasRs = masukPetugasRs();
        HttpResponse<String> dibuat = panggil("POST", "/api/requests", petugasRs,
                "{\"golonganDarah\":\"O_POSITIF\",\"jenisProduk\":\"PRC\","
                        + "\"jumlah\":1,\"prioritas\":\"BIASA\"}");
        assertEquals(200, dibuat.statusCode(), dibuat.body());

        String admin = masukAdmin();
        HttpResponse<String> dihapus = panggil("DELETE", "/api/hospitals/HSP-0001", admin, "");
        assertEquals(409, dihapus.statusCode());
        assertTrue(dihapus.body().contains("memiliki data pendonor, staf, atau permintaan"));
        assertTrue(Boolean.TRUE.equals(bacaJson(
            panggil("GET", "/api/hospitals/HSP-0001", admin, "")).get("aktif")));
    }

    @Test
    void rumahSakitDapatDitambahDiperbaruiDinonaktifkanDanDihapus() throws Exception {
        String admin = masukAdmin();
        HttpResponse<String> dibuat = panggil("POST", "/api/hospitals", admin,
                "{\"nama\":\"Rumah Sakit Uji\",\"alamat\":\"Jl. Uji 1\","
                        + "\"kota\":\"Kota Uji\",\"telepon\":\"" + util.DataUji.nomorPonsel()
                        + "\",\"namaPenanggungJawab\":\"Penanggung Jawab Uji\"}");
        assertEquals(200, dibuat.statusCode(), dibuat.body());
        List<?> daftar = (List<?>) bacaJson(panggil("GET", "/api/hospitals", admin, ""))
                .get("rumahSakit");
        Map<?, ?> rumah = daftar.stream().map(Map.class::cast)
                .filter(item -> "Rumah Sakit Uji".equals(item.get("nama"))).findFirst().orElseThrow();
        String id = String.valueOf(rumah.get("idRumahSakit"));

        HttpResponse<String> diperbarui = panggil("PUT", "/api/hospitals/" + id, admin,
                "{\"nama\":\"Rumah Sakit Uji Baru\",\"alamat\":\"Jl. Uji 2\","
                        + "\"kota\":\"Kota Baru\",\"telepon\":\"" + util.DataUji.nomorPonsel()
                        + "\",\"namaPenanggungJawab\":\"Penanggung Jawab Baru\"}");
        assertEquals(200, diperbarui.statusCode(), diperbarui.body());
        assertEquals("Rumah Sakit Uji Baru",
                bacaJson(panggil("GET", "/api/hospitals/" + id, admin, "")).get("nama"));
        String dataRumahBaru = "{\"nama\":\"Rumah Sakit Uji Baru\",\"alamat\":\"Jl. Uji 2\","
                + "\"kota\":\"Kota Baru\",\"telepon\":\"" + util.DataUji.nomorPonsel() + "\","
                + "\"namaPenanggungJawab\":\"Penanggung Jawab Baru\",\"aktif\":false}";
        assertEquals(200, panggil("PUT", "/api/hospitals/" + id, admin, dataRumahBaru).statusCode());
        assertFalse(Boolean.TRUE.equals(
            bacaJson(panggil("GET", "/api/hospitals/" + id, admin, "")).get("aktif")));
        assertEquals(200, panggil("DELETE", "/api/hospitals/" + id, admin, "").statusCode());
        assertEquals(404, panggil("GET", "/api/hospitals/" + id, admin, "").statusCode());
    }

    @Test
    void formatNomorHpDinormalisasiSebelumDisimpan() throws Exception {
        String admin=masukAdmin();
        String nasional="0852"+util.DataUji.nomorPonsel().substring(4);
        String bagianInternasional=nasional.substring(1);
        List<String> format=List.of(
            "+62 "+bagianInternasional.substring(0,3)+"-"+bagianInternasional.substring(3),
            nasional.substring(0,4)+"-"+nasional.substring(4),
            "62"+bagianInternasional
        );
        int nomorAkun=0;
        for(String telepon:format){
            HttpResponse<String> dibuat=panggil("POST","/api/staff",admin,
                "{\"nama\":\"Staf Normalisasi "+(++nomorAkun)+"\",\"telepon\":\""+telepon+"\","
                    +"\"tanggalLahir\":\"1995-06-12\",\"peran\":\"PETUGAS_DONOR\","
                    +"\"password\":\""+util.KredensialUji.AKUN_BARU+"\"}");
            assertEquals(200,dibuat.statusCode(),dibuat.body());
            assertEquals(nasional,bacaJson(dibuat).get("telepon"));
        }
    }

    @Test
    void kataSandiTidakDapatDigantiDenganKataSandiLamaYangSalah() throws Exception {
        String admin=masukAdmin();
        String sandiBaru=util.KredensialUji.AKUN_BARU;
        HttpResponse<String> respons=panggil("POST","/api/account/password",admin,
            "{\"kataSandiLama\":\""+util.KredensialUji.buat()+"\","
                +"\"kataSandiBaru\":\""+sandiBaru+"\","
                +"\"konfirmasiKataSandi\":\""+sandiBaru+"\"}");
        assertEquals(400,respons.statusCode());
        assertTrue(respons.body().contains("Kata sandi lama tidak sesuai"));

        HttpResponse<String> berhasil=panggil("POST","/api/account/password",admin,
            "{\"kataSandiLama\":\""+util.KredensialUji.ADMIN+"\","
                +"\"kataSandiBaru\":\""+sandiBaru+"\","
                +"\"konfirmasiKataSandi\":\""+sandiBaru+"\"}");
        assertEquals(200,berhasil.statusCode(),berhasil.body());
        assertEquals(200,panggil("POST","/api/login",null,
            "{\"username\":\"admin.uji\",\"password\":\""+sandiBaru+"\"}").statusCode());
        assertEquals(401,panggil("POST","/api/login",null,
            "{\"id\":\"STF-0001\",\"password\":\""+util.KredensialUji.ADMIN+"\"}").statusCode());
    }

    @Test
    void akunStafBaruWajibMenggantiKataSandiPadaLoginPertama() throws Exception {
        String admin=masukAdmin();
        String sandi=util.KredensialUji.AKUN_BARU;
        HttpResponse<String> dibuat=panggil("POST","/api/staff",admin,
            "{\"nama\":\"Staf Wajib Ganti\",\"telepon\":\""+util.DataUji.nomorPonsel()+"\","
                +"\"tanggalLahir\":\"1995-06-12\",\"peran\":\"PETUGAS_DONOR\","
                +"\"password\":\""+sandi+"\"}");
        assertEquals(200,dibuat.statusCode(),dibuat.body());
        String id=String.valueOf(bacaJson(dibuat).get("idStaf"));
        String staf=masuk(id,sandi);
        assertEquals(403,panggil("GET","/api/session",staf,"").statusCode());
        assertEquals(200,panggil("POST","/api/account/password",staf,
            "{\"kataSandiLama\":\""+sandi+"\",\"kataSandiBaru\":\""+util.KredensialUji.AKUN_BARU_DIPERBARUI+"\","
                +"\"konfirmasiKataSandi\":\""+util.KredensialUji.AKUN_BARU_DIPERBARUI+"\"}").statusCode());
        assertEquals(200,panggil("GET","/api/session",staf,"").statusCode());
    }

    @Test
    void stafMemerlukanUsiaMinimumDanKataSandiYangCukupPanjang() throws Exception {
        String admin=masukAdmin();
        String telepon=util.DataUji.nomorPonsel();
        String data="{\"nama\":\"Staf Validasi\",\"telepon\":\""+telepon+"\","
            +"\"peran\":\"PETUGAS_DONOR\",\"tanggalLahir\":\"%s\",\"password\":\"%s\"}";
        HttpResponse<String> muda=panggil("POST","/api/staff",admin,
            data.formatted(LocalDate.now().minusYears(16),util.KredensialUji.AKUN_BARU));
        assertEquals(400,muda.statusCode());
        assertTrue(muda.body().contains("sekurang-kurangnya 17 tahun"));
        HttpResponse<String> sandiPendek=panggil("POST","/api/staff",admin,
            data.formatted(LocalDate.now().minusYears(30),"x".repeat(7)));
        assertEquals(400,sandiPendek.statusCode());
        assertTrue(sandiPendek.body().contains("sedikitnya 8 karakter"));
    }

    @Test
    void tanggalDropdownDisimpanSebagaiTanggalIsoYangDipilih() throws Exception {
        String admin = masukAdmin();
        String tanggalLahir = LocalDate.of(1995, 1, 20).toString();
        HttpResponse<String> dibuat = panggil("POST", "/api/staff", admin,
                "{\"nama\":\"Staf Tanggal Uji\",\"telepon\":\"" + util.DataUji.nomorPonsel() + "\","
                        + "\"tanggalLahir\":\"" + tanggalLahir + "\",\"peran\":\"PETUGAS_DONOR\","
                        + "\"password\":\"" + util.KredensialUji.AKUN_BARU + "\"}");
        assertEquals(200, dibuat.statusCode(), dibuat.body());
        assertEquals(tanggalLahir, bacaJson(dibuat).get("tanggalLahir"));
    }

    @Test
    void namaRumahSakitHarusUnik() throws Exception {
        String admin=masukAdmin();
        String detail="\"alamat\":\"Alamat Uji\",\"kota\":\"Kota Uji\","
            +"\"telepon\":\""+util.DataUji.nomorPonsel()+"\","
            +"\"namaPenanggungJawab\":\"Penanggung Jawab Uji\"";
        assertEquals(200,panggil("POST","/api/hospitals",admin,
            "{\"nama\":\"Rumah Sakit Unik\","+detail+"}").statusCode());
        HttpResponse<String> duplikat=panggil("POST","/api/hospitals",admin,
            "{\"nama\":\"  RUMAH SAKIT UNIK  \","+detail+"}");
        assertEquals(409,duplikat.statusCode());
    }

    @Test
    void petugasRsHanyaMelihatPermintaanRumahSakitnyaSendiri() throws Exception {
        String admin=masukAdmin();
        HttpResponse<String> rumahBaru=panggil("POST","/api/hospitals",admin,
            "{\"nama\":\"Rumah Sakit Kedua\",\"alamat\":\"Alamat Uji 2\",\"kota\":\"Kota Uji\","
                +"\"telepon\":\""+util.DataUji.nomorPonsel()+"\","
                +"\"namaPenanggungJawab\":\"Penanggung Jawab Uji\"}");
        assertEquals(200,rumahBaru.statusCode(),rumahBaru.body());
        String idRumahKedua=String.valueOf(bacaJson(rumahBaru).get("idRumahSakit"));
        String sandi=util.KredensialUji.AKUN_BARU;
        HttpResponse<String> stafBaru=panggil("POST","/api/staff",admin,
            "{\"nama\":\"Petugas RS Kedua\",\"telepon\":\""+util.DataUji.nomorPonsel()+"\","
                +"\"tanggalLahir\":\"1995-06-12\",\"peran\":\"PETUGAS_RS\","
                +"\"idRumahSakit\":\""+idRumahKedua+"\",\"password\":\""+sandi+"\","
                +"\"wajibGantiKataSandi\":false}");
        assertEquals(200,stafBaru.statusCode(),stafBaru.body());
        String idStafKedua=String.valueOf(bacaJson(stafBaru).get("idStaf"));

        String petugasPertama=masukPetugasRs();
        String petugasKedua=masuk(idStafKedua,sandi);
        HttpResponse<String> permintaanPertama=panggil("POST","/api/requests",petugasPertama,
            "{\"golonganDarah\":\"O_POSITIF\",\"jenisProduk\":\"PRC\",\"jumlah\":1,\"prioritas\":\"BIASA\"}");
        HttpResponse<String> permintaanKedua=panggil("POST","/api/requests",petugasKedua,
            "{\"golonganDarah\":\"A_POSITIF\",\"jenisProduk\":\"FFP\",\"jumlah\":1,\"prioritas\":\"BIASA\"}");
        assertEquals(200,permintaanPertama.statusCode(),permintaanPertama.body());
        assertEquals(200,permintaanKedua.statusCode(),permintaanKedua.body());

        for(String token:List.of(petugasPertama,petugasKedua)){
            String namaRumahSendiri=token.equals(petugasPertama)?"Rumah Sakit 1":"Rumah Sakit Kedua";
            Map<?,?> daftar=bacaJson(panggil("GET","/api/requests",token,""));
            List<?> permintaan=(List<?>)daftar.get("permintaan");
            assertEquals(1,permintaan.size());
            assertEquals(namaRumahSendiri,((Map<?,?>)permintaan.get(0)).get("rumahSakit"));
            List<?> antrean=(List<?>)bacaJson(panggil("GET","/api/requests/queue",token,"")).get("antrean");
            assertEquals(1,antrean.size());
            assertEquals(namaRumahSendiri,((Map<?,?>)antrean.get(0)).get("rumahSakit"));
        }
    }
}

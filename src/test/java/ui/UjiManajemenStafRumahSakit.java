package ui;

import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UjiManajemenStafRumahSakit extends PembantuUjiDonorIn {
    @Test
    void akunStafDapatDibuatDanKataSandiTidakPernahDikirimKembali() throws Exception {
        String admin = masuk("STF-0001", "admin123");
        HttpResponse<String> dibuat = panggil("POST", "/api/staff", admin,
                "{\"nama\":\"Staf Rumah Sakit Baru\",\"telepon\":\"081234567890\","
                        + "\"tanggalLahir\":\"1995-06-12\",\"peran\":\"PETUGAS_RS\","
                        + "\"idRumahSakit\":\"HSP-0001\",\"password\":\"kataAwal123\"}");
        assertEquals(200, dibuat.statusCode(), dibuat.body());
        Map<?, ?> akun = bacaJson(dibuat);
        String id = String.valueOf(akun.get("idStaf"));
        assertTrue(id.matches("STF-[0-9]{4}"));
        assertEquals("PETUGAS_RS", akun.get("peran"));
        assertEquals("HSP-0001", akun.get("idRumahSakit"));
        assertFalse(dibuat.body().contains("hash"));
        assertFalse(dibuat.body().contains("kataAwal123"));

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
        assertNotEquals("kataAwal123", hashAwal);
        assertTrue(util.PenghashSandi.verifikasi("kataAwal123", hashAwal));

        HttpResponse<String> daftar = panggil("GET", "/api/staff", admin, "");
        assertEquals(200, daftar.statusCode());
        assertTrue(daftar.body().contains(id));
        assertFalse(daftar.body().contains("hash"));
        assertFalse(daftar.body().contains("kataAwal123"));

        HttpResponse<String> diperbarui = panggil("PUT", "/api/staff/" + id, admin,
                "{\"nama\":\"Staf Rumah Sakit Diperbarui\",\"password\":\"kataBaru123\"}");
        assertEquals(200, diperbarui.statusCode(), diperbarui.body());
        assertEquals("Staf Rumah Sakit Diperbarui", bacaJson(diperbarui).get("nama"));
        assertEquals("HSP-0001", bacaJson(diperbarui).get("idRumahSakit"));
        assertFalse(diperbarui.body().contains("hash"));
        assertFalse(diperbarui.body().contains("kataBaru123"));
        assertEquals(200, panggil("POST", "/api/login", null,
                "{\"id\":\"" + id + "\",\"password\":\"kataBaru123\"}").statusCode());
        assertEquals(401, panggil("POST", "/api/login", null,
                "{\"id\":\"" + id + "\",\"password\":\"kataAwal123\"}").statusCode());
    }

    @Test
    void hanyaAdminDapatMengaksesEndpointStaf() throws Exception {
        String isi = "{\"nama\":\"Staf Baru\",\"telepon\":\"081234567890\","
                + "\"tanggalLahir\":\"1995-06-12\",\"peran\":\"PETUGAS_DONOR\","
                + "\"password\":\"kataAwal123\"}";
        for (String[] akun : List.of(
                new String[]{"STF-0002", "petugas123"},
                new String[]{"STF-0003", "rs123"},
                new String[]{"DNR-0001", "pendonor123"})) {
            String token = masuk(akun[0], akun[1]);
            assertEquals(403, panggil("GET", "/api/staff", token, "").statusCode());
            assertEquals(403, panggil("POST", "/api/staff", token, isi).statusCode());
            assertEquals(403, panggil("PUT", "/api/staff/STF-0002", token,
                    "{\"nama\":\"Diubah\"}").statusCode());
        }
    }

    @Test
    void menolakPeranTidakValidDanRumahSakitTidakValidUntukPetugasRs() throws Exception {
        String admin = masuk("STF-0001", "admin123");
        String dasar = "{\"nama\":\"Staf Baru\",\"telepon\":\"081234567890\","
                + "\"tanggalLahir\":\"1995-06-12\",\"password\":\"kataAwal123\"";
        HttpResponse<String> peranSalah = panggil("POST", "/api/staff", admin,
                dasar + ",\"peran\":\"PETUGAS_DISTRIBUSI\"}");
        assertEquals(400, peranSalah.statusCode());
        assertTrue(peranSalah.body().contains("Peran staf harus"));

        HttpResponse<String> tanpaTanggalLahir = panggil("POST", "/api/staff", admin,
                "{\"nama\":\"Staf Baru\",\"telepon\":\"081234567890\","
                        + "\"peran\":\"PETUGAS_DONOR\",\"password\":\"kataAwal123\"}");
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
    void rumahSakitDenganPermintaanTidakDapatDihapus() throws Exception {
        String petugasRs = masuk("STF-0003", "rs123");
        HttpResponse<String> dibuat = panggil("POST", "/api/requests", petugasRs,
                "{\"golonganDarah\":\"O_POSITIF\",\"jenisProduk\":\"PRC\","
                        + "\"jumlah\":1,\"prioritas\":\"BIASA\"}");
        assertEquals(200, dibuat.statusCode(), dibuat.body());

        String admin = masuk("STF-0001", "admin123");
        HttpResponse<String> dihapus = panggil("DELETE", "/api/hospitals/HSP-0001", admin, "");
        assertEquals(409, dihapus.statusCode());
        assertTrue(dihapus.body().contains("sudah memiliki permintaan darah"));
        assertEquals(200, panggil("GET", "/api/hospitals/HSP-0001", admin, "").statusCode());
    }

    @Test
    void rumahSakitDapatDitambahDiperbaruiDanDihapus() throws Exception {
        String admin = masuk("STF-0001", "admin123");
        HttpResponse<String> dibuat = panggil("POST", "/api/hospitals", admin,
                "{\"nama\":\"Rumah Sakit Uji\",\"alamat\":\"Jl. Uji 1\","
                        + "\"telepon\":\"0221234567\"}");
        assertEquals(200, dibuat.statusCode(), dibuat.body());
        List<?> daftar = (List<?>) bacaJson(panggil("GET", "/api/hospitals", admin, ""))
                .get("rumahSakit");
        Map<?, ?> rumah = daftar.stream().map(Map.class::cast)
                .filter(item -> "Rumah Sakit Uji".equals(item.get("nama"))).findFirst().orElseThrow();
        String id = String.valueOf(rumah.get("idRumahSakit"));

        HttpResponse<String> diperbarui = panggil("PUT", "/api/hospitals/" + id, admin,
                "{\"nama\":\"Rumah Sakit Uji Baru\",\"alamat\":\"Jl. Uji 2\","
                        + "\"telepon\":\"0227654321\"}");
        assertEquals(200, diperbarui.statusCode(), diperbarui.body());
        assertEquals("Rumah Sakit Uji Baru",
                bacaJson(panggil("GET", "/api/hospitals/" + id, admin, "")).get("nama"));
        assertEquals(200, panggil("DELETE", "/api/hospitals/" + id, admin, "").statusCode());
        assertEquals(404, panggil("GET", "/api/hospitals/" + id, admin, "").statusCode());
    }
}

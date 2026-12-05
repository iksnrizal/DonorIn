package ui;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import util.PengelolaDatabase;
import util.KredensialUji;
import util.SeedDataUji;
import util.JsonReader;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UjiAksesPeran {
    private Path berkas;
    private PengelolaDatabase database;
    private HttpServer server;
    private HttpClient klien;
    private String dasar;

    @BeforeEach void siapkan() throws Exception {
        berkas=Files.createTempFile("donorin-akses-",".db");
        Files.deleteIfExists(berkas);
        database=new PengelolaDatabase(berkas.toString());
        database.buatSkema();
        SeedDataUji.buatJikaKosong(database);
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api",new PelayanServer(database));
        server.start();
        dasar="http://127.0.0.1:"+server.getAddress().getPort();
        klien=HttpClient.newHttpClient();
    }

    @AfterEach void bersihkan() throws Exception {
        if(server!=null)server.stop(0);
        Files.deleteIfExists(berkas);
    }

    @Test void adminDapatMemantauAntreanTetapiTidakMengajukanPermintaan() throws Exception {
        String token=masuk("STF-0001",KredensialUji.ADMIN);
        assertEquals(200,panggil("GET","/api/requests/queue",token,"").statusCode());
        assertEquals(403,panggil("GET","/api/requests",token,"").statusCode());
        assertEquals(403,panggil("POST","/api/requests",token,"{}").statusCode());
    }

    @Test void petugasDonorDapatMengelolaDonorTetapiBukanStok() throws Exception {
        String token=masuk("STF-0002",KredensialUji.PETUGAS_DONOR);
        HttpResponse<String> dasbor=panggil("GET","/api/dashboard",token,"");
        assertEquals(200,dasbor.statusCode());
        Map<?,?> isiDasbor=(Map<?,?>)JsonReader.baca(dasbor.body());
        Map<?,?> rekap=(Map<?,?>)isiDasbor.get("rekap");
        assertTrue(rekap.containsKey("O_POSITIF"));
        Map<?,?> stok=(Map<?,?>)rekap.get("O_POSITIF");
        assertNotNull(stok.get("PRC"));
        assertNotNull(stok.get("FFP"));
        assertEquals(200,panggil("GET","/api/donors",token,"").statusCode());
        assertEquals(403,panggil("GET","/api/stock",token,"").statusCode());
        assertEquals(403,panggil("POST","/api/distribution/process",token,"{}").statusCode());
    }

    @Test void pendonorHanyaMelihatProfilDanRiwayatMiliknya() throws Exception {
        String token=masuk("DNR-0001",KredensialUji.PENDONOR);
        HttpResponse<String> profil=panggil("GET","/api/donors",token,"");
        assertEquals(200,profil.statusCode());
        Map<?,?> isi=(Map<?,?>)JsonReader.baca(profil.body());
        assertEquals(1,((java.util.List<?>)isi.get("pendonor")).size());
        assertEquals(403,panggil("GET","/api/donors/DNR-0002",token,"").statusCode());
        assertEquals(403,panggil("GET","/api/dashboard",token,"").statusCode());
        assertEquals(403,panggil("POST","/api/donations",token,"{}").statusCode());
        assertEquals(200,panggil("POST","/api/donors/DNR-0001/schedule",token,"{\"tanggalJadwal\":\"2027-01-15\"}").statusCode());
    }

    @Test void statusSkriningMerekamPemeriksaanMeskiPendonorBelumLayak() throws Exception {
        String petugas=masuk("STF-0002",KredensialUji.PETUGAS_DONOR);
        HttpResponse<String> awal=panggil("GET","/api/donors",petugas,"");
        List<?> pendonorAwal=(List<?>)bacaJson(awal).get("pendonor");
        Map<?,?> sudahDonor=((List<?>)bacaJson(awal).get("pendonor")).stream()
            .map(Map.class::cast).filter(item->"DNR-0001".equals(item.get("id")))
            .findFirst().orElseThrow();
        assertEquals("SUDAH_DONOR",sudahDonor.get("statusDonor"));
        Map<?,?> belumSkrining=pendonorAwal.stream().map(Map.class::cast)
            .filter(item->"DNR-0002".equals(item.get("id"))).findFirst().orElseThrow();
        assertEquals("BELUM_SCREENING",belumSkrining.get("statusSkrining"));

        HttpResponse<String> hasilSkrining=panggil("POST","/api/screening",petugas,
            "{\"pendonorId\":\"DNR-0002\",\"beratKg\":60,\"hemoglobin\":10,"
                +"\"sistolik\":120,\"diastolik\":80,\"punyaPenyakitMenular\":false,"
                +"\"sedangSakit\":false,\"hamilAtauMenyusui\":false}");
        assertEquals(200,hasilSkrining.statusCode(),hasilSkrining.body());
        assertEquals(Boolean.FALSE,bacaJson(hasilSkrining).get("layak"));

        HttpResponse<String> akhir=panggil("GET","/api/donors",petugas,"");
        Map<?,?> sudahSkrining=((List<?>)bacaJson(akhir).get("pendonor")).stream()
            .map(Map.class::cast).filter(item->"DNR-0002".equals(item.get("id")))
            .findFirst().orElseThrow();
        assertEquals("SUDAH_SCREENING",sudahSkrining.get("statusSkrining"));

        HttpResponse<String> donasiTidakLayak=panggil("POST","/api/donations",petugas,
            "{\"pendonorId\":\"DNR-0003\",\"beratKg\":60,\"hemoglobin\":10,"
                +"\"sistolik\":120,\"diastolik\":80,\"punyaPenyakitMenular\":false,"
                +"\"sedangSakit\":false,\"hamilAtauMenyusui\":false}");
        assertEquals(200,donasiTidakLayak.statusCode(),donasiTidakLayak.body());
        assertEquals(Boolean.FALSE,bacaJson(donasiTidakLayak).get("layak"));
        HttpResponse<String> daftarAkhir=panggil("GET","/api/donors",petugas,"");
        Map<?,?> screeningLewatDonasi=((List<?>)bacaJson(daftarAkhir).get("pendonor")).stream()
            .map(Map.class::cast).filter(item->"DNR-0003".equals(item.get("id")))
            .findFirst().orElseThrow();
        assertEquals("SUDAH_SCREENING",screeningLewatDonasi.get("statusSkrining"));
    }

    @Test void pendonorSelaluBookingKeDonorInTanpaTerikatRumahSakit() throws Exception {
        String token=masuk("DNR-0001",KredensialUji.PENDONOR);
        HttpResponse<String> daftarLokasi=panggil("GET","/api/lokasi-donor",token,"");
        assertEquals(200,daftarLokasi.statusCode());
        Map<?,?> isiLokasi=(Map<?,?>)JsonReader.baca(daftarLokasi.body());
        assertTrue(((java.util.List<?>)isiLokasi.get("lokasiDonor")).isEmpty());

        HttpResponse<String> jadwal=panggil("POST","/api/donors/DNR-0001/schedule",token,
            "{\"tanggalJadwal\":\"2027-01-15\",\"idRumahSakit\":\"HSP-0001\"}");
        assertEquals(200,jadwal.statusCode(),jadwal.body());
        HttpResponse<String> profil=panggil("GET","/api/donors",token,"");
        Map<?,?> isiProfil=(Map<?,?>)JsonReader.baca(profil.body());
        Map<?,?> pendonor=(Map<?,?>)((java.util.List<?>)isiProfil.get("pendonor")).get(0);
        assertEquals("2027-01-15",pendonor.get("tanggalJadwal"));
        assertNull(pendonor.get("idRumahSakit"));
    }

    @Test void stokLangsungMenandaiDanMembuangKantongKedaluwarsaTanpaDasbor() throws Exception {
        String token=masuk("STF-0001",KredensialUji.ADMIN);
        LocalDate tanggalAmbil=LocalDate.now().minusDays(43);
        try(java.sql.Connection koneksi=java.sql.DriverManager.getConnection("jdbc:sqlite:"+berkas);
            java.sql.PreparedStatement pernyataan=koneksi.prepareStatement("""
                INSERT INTO produk_darah(id_kantong,id_sesi,jenis_produk,golongan_darah,
                    tanggal_pengambilan,tanggal_kedaluwarsa,volume_ml,status)
                VALUES(?,?,?,?,?,?,?,?)
                """)){
            pernyataan.setString(1,"BAG-KEDALUWARSA");
            pernyataan.setString(2,"SES-0001");
            pernyataan.setString(3,"PRC");
            pernyataan.setString(4,"O_POSITIF");
            pernyataan.setString(5,tanggalAmbil.toString());
            pernyataan.setString(6,tanggalAmbil.plusDays(42).toString());
            pernyataan.setInt(7,450);
            pernyataan.setString(8,"TERSEDIA");
            pernyataan.executeUpdate();
            try(java.sql.Statement salin=koneksi.createStatement()){
                assertEquals(1,salin.executeUpdate("""
                    INSERT INTO produk_darah(id_kantong,id_sesi,jenis_produk,golongan_darah,
                        tanggal_pengambilan,tanggal_kedaluwarsa,volume_ml,status)
                    SELECT 'BAG-CADANGAN-KEDALUWARSA',id_sesi,jenis_produk,golongan_darah,
                        tanggal_pengambilan,tanggal_kedaluwarsa,volume_ml,'DICADANGKAN'
                    FROM produk_darah WHERE id_kantong='BAG-KEDALUWARSA'
                    """));
            }
        }

        HttpResponse<String> daftarAwal=panggil("GET","/api/stock",token,"");
        assertEquals(200,daftarAwal.statusCode());
        Map<?,?> isiAwal=(Map<?,?>)JsonReader.baca(daftarAwal.body());
        java.util.List<?> produkAwal=(java.util.List<?>)isiAwal.get("produk");
        Map<?,?> kantongAwal=(Map<?,?>)produkAwal.stream()
            .map(Map.class::cast)
            .filter(produk->"BAG-KEDALUWARSA".equals(produk.get("idKantong")))
            .findFirst().orElseThrow();
        assertEquals("KEDALUWARSA",kantongAwal.get("status"));
        Map<?,?> cadanganKedaluwarsa=(Map<?,?>)produkAwal.stream()
            .map(Map.class::cast)
            .filter(produk->"BAG-CADANGAN-KEDALUWARSA".equals(produk.get("idKantong")))
            .findFirst().orElseThrow();
        assertEquals("KEDALUWARSA",cadanganKedaluwarsa.get("status"));

        HttpResponse<String> dibuang=panggil("POST","/api/stock/discard-expired",token,"{}");
        assertEquals(200,dibuang.statusCode());
        assertTrue(dibuang.body().contains("kantong dibuang"));
        HttpResponse<String> daftarAkhir=panggil("GET","/api/stock",token,"");
        Map<?,?> isiAkhir=(Map<?,?>)JsonReader.baca(daftarAkhir.body());
        Map<?,?> kantongAkhir=(Map<?,?>)((java.util.List<?>)isiAkhir.get("produk")).stream()
            .map(Map.class::cast)
            .filter(produk->"BAG-KEDALUWARSA".equals(produk.get("idKantong")))
            .findFirst().orElseThrow();
        assertEquals("DIBUANG",kantongAkhir.get("status"));
    }

    @Test void petugasRsHanyaMelihatStokPermintaanRumahSakitnyaSendiri() throws Exception {
        String token=masuk("STF-0003",KredensialUji.PETUGAS_RS);
        assertEquals(200,panggil("GET","/api/requests",token,"").statusCode());
        assertEquals(200,panggil("GET","/api/requests/queue",token,"").statusCode());
        assertEquals(403,panggil("GET","/api/stock",token,"").statusCode());
        assertEquals(403,panggil("GET","/api/donors",token,"").statusCode());
        assertEquals(403,panggil("GET","/api/dashboard",token,"").statusCode());
        assertEquals(403,panggil("GET","/api/lokasi-donor",token,"").statusCode());
        HttpResponse<String> dibuat=panggil("POST","/api/requests",token,
            "{\"idRumahSakit\":\"HSP-0002\",\"golonganDarah\":\"O_POSITIF\",\"jenisProduk\":\"PRC\",\"jumlah\":2,\"prioritas\":\"DARURAT\"}");
        assertEquals(200,dibuat.statusCode(),dibuat.body());
        assertTrue(dibuat.body().contains("Rumah Sakit 1"));
        assertFalse(dibuat.body().contains("Rumah Sakit 2"));
    }

    @Test void sesiMemuatPeranDariServerDanTidakPerluMenerkaPeranDiBrowser() throws Exception {
        String token=masuk("DNR-0001",KredensialUji.PENDONOR);
        HttpResponse<String> response=panggil("GET","/api/session",token,"");
        assertEquals(200,response.statusCode());
        Map<?,?> isi=(Map<?,?>)JsonReader.baca(response.body());
        assertEquals("PENDONOR",isi.get("peran"));
        assertEquals("DNR-0001",isi.get("id"));
    }

    private String masuk(String id,String sandi)throws Exception{
        String username=id.startsWith("DNR-")
            ?new repository.PendonorRepository(database).findById(id).orElseThrow().getUsername()
            :new repository.StafRepository(database).findById(id).orElseThrow().getUsername();
        HttpResponse<String> response=panggil("POST","/api/login",null,
            "{\"username\":\""+username+"\",\"password\":\""+sandi+"\"}");
        assertEquals(200,response.statusCode(),response.body());
        return String.valueOf(((Map<?,?>)JsonReader.baca(response.body())).get("token"));
    }

    private Map<?,?> bacaJson(HttpResponse<String> response){
        return (Map<?,?>)JsonReader.baca(response.body());
    }

    private HttpResponse<String> panggil(String metode,String path,String token,String body)throws Exception{
        HttpRequest.Builder permintaan=HttpRequest.newBuilder(URI.create(dasar+path))
            .header("Content-Type","application/json");
        if(token!=null)permintaan.header("Authorization","Bearer "+token);
        if(metode.equals("GET"))permintaan.GET();
        else permintaan.method(metode,HttpRequest.BodyPublishers.ofString(body));
        return klien.send(permintaan.build(),HttpResponse.BodyHandlers.ofString());
    }
}

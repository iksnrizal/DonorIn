package ui;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import util.PengelolaDatabase;
import util.SeedData;
import util.JsonReader;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UjiAksesPeran {
    private Path berkas;
    private HttpServer server;
    private HttpClient klien;
    private String dasar;

    @BeforeEach void siapkan() throws Exception {
        berkas=Files.createTempFile("donorin-akses-",".db");
        Files.deleteIfExists(berkas);
        PengelolaDatabase database=new PengelolaDatabase(berkas.toString());
        database.buatSkema();
        SeedData.buatJikaKosong(database);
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
        String token=masuk("STF-0001","admin123");
        assertEquals(200,panggil("GET","/api/requests/queue",token,"").statusCode());
        assertEquals(403,panggil("GET","/api/requests",token,"").statusCode());
        assertEquals(403,panggil("POST","/api/requests",token,"{}").statusCode());
    }

    @Test void petugasDonorDapatMengelolaDonorTetapiBukanStok() throws Exception {
        String token=masuk("STF-0002","petugas123");
        assertEquals(200,panggil("GET","/api/dashboard",token,"").statusCode());
        assertEquals(200,panggil("GET","/api/donors",token,"").statusCode());
        assertEquals(403,panggil("GET","/api/stock",token,"").statusCode());
        assertEquals(403,panggil("POST","/api/distribution/process",token,"{}").statusCode());
    }

    @Test void pendonorHanyaMelihatProfilDanRiwayatMiliknya() throws Exception {
        String token=masuk("DNR-0001","pendonor123");
        HttpResponse<String> profil=panggil("GET","/api/donors",token,"");
        assertEquals(200,profil.statusCode());
        Map<?,?> isi=(Map<?,?>)JsonReader.baca(profil.body());
        assertEquals(1,((java.util.List<?>)isi.get("pendonor")).size());
        assertEquals(403,panggil("GET","/api/donors/DNR-0002",token,"").statusCode());
        assertEquals(403,panggil("GET","/api/dashboard",token,"").statusCode());
        assertEquals(403,panggil("POST","/api/donations",token,"{}").statusCode());
        assertEquals(200,panggil("POST","/api/donors/DNR-0001/schedule",token,"{\"tanggalJadwal\":\"2027-01-15\"}").statusCode());
    }

    @Test void petugasRsHanyaMelihatStokPermintaanRumahSakitnyaSendiri() throws Exception {
        String token=masuk("STF-0003","rs123");
        assertEquals(200,panggil("GET","/api/requests",token,"").statusCode());
        assertEquals(200,panggil("GET","/api/requests/queue",token,"").statusCode());
        assertEquals(403,panggil("GET","/api/stock",token,"").statusCode());
        assertEquals(403,panggil("GET","/api/donors",token,"").statusCode());
        assertEquals(403,panggil("GET","/api/dashboard",token,"").statusCode());
        HttpResponse<String> dibuat=panggil("POST","/api/requests",token,
            "{\"idRumahSakit\":\"HSP-0002\",\"golonganDarah\":\"O_POSITIF\",\"jenisProduk\":\"PRC\",\"jumlah\":2,\"prioritas\":\"DARURAT\"}");
        assertEquals(200,dibuat.statusCode(),dibuat.body());
        assertTrue(dibuat.body().contains("Rumah Sakit 1"));
        assertFalse(dibuat.body().contains("Rumah Sakit 2"));
    }

    @Test void sesiMemuatPeranDariServerDanTidakPerluMenerkaPeranDiBrowser() throws Exception {
        String token=masuk("DNR-0001","pendonor123");
        HttpResponse<String> response=panggil("GET","/api/session",token,"");
        assertEquals(200,response.statusCode());
        Map<?,?> isi=(Map<?,?>)JsonReader.baca(response.body());
        assertEquals("PENDONOR",isi.get("peran"));
        assertEquals("DNR-0001",isi.get("id"));
    }

    private String masuk(String id,String sandi)throws Exception{
        HttpResponse<String> response=panggil("POST","/api/login",null,
            "{\"id\":\""+id+"\",\"password\":\""+sandi+"\"}");
        assertEquals(200,response.statusCode(),response.body());
        return String.valueOf(((Map<?,?>)JsonReader.baca(response.body())).get("token"));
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

package ui;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import util.JsonReader;
import util.PengelolaDatabase;
import util.SeedData;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

abstract class PembantuUjiDonorIn {
    protected Path berkas;
    protected PengelolaDatabase database;
    private HttpServer server;
    private HttpClient klien;
    private String dasar;

    @BeforeEach
    void siapkanPeladenUji() throws Exception {
        berkas = Files.createTempFile("donorin-alur-", ".db");
        Files.deleteIfExists(berkas);
        database = new PengelolaDatabase(berkas.toString());
        database.buatSkema();
        SeedData.buatJikaKosong(database);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        PelayanServer pengelola = new PelayanServer(database);
        server.createContext("/api", pengelola);
        server.createContext("/", pengelola::layaniStatis);
        server.start();
        dasar = "http://127.0.0.1:" + server.getAddress().getPort();
        klien = HttpClient.newHttpClient();
    }

    @AfterEach
    void bersihkanPeladenUji() throws Exception {
        if (server != null) {
            server.stop(0);
        }
        if (berkas != null) {
            Files.deleteIfExists(berkas);
        }
    }

    protected String masuk(String id, String sandi) throws Exception {
        HttpResponse<String> respons = panggil("POST", "/api/login", null,
                "{\"id\":\"" + id + "\",\"password\":\"" + sandi + "\"}");
        return String.valueOf(bacaJson(respons).get("token"));
    }

    protected HttpResponse<String> panggil(String metode, String jalur, String token, String isi)
            throws Exception {
        HttpRequest.Builder permintaan = HttpRequest.newBuilder(URI.create(dasar + jalur))
                .header("Content-Type", "application/json");
        if (token != null) {
            permintaan.header("Authorization", "Bearer " + token);
        }
        if (metode.equals("GET")) {
            permintaan.GET();
        } else {
            permintaan.method(metode, HttpRequest.BodyPublishers.ofString(isi));
        }
        return klien.send(permintaan.build(), HttpResponse.BodyHandlers.ofString());
    }

    protected Map<?, ?> bacaJson(HttpResponse<String> respons) {
        return (Map<?, ?>) JsonReader.baca(respons.body());
    }
}

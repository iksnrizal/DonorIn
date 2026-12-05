package ui;

import util.PengelolaDatabase;
import util.SeedData;
import com.sun.net.httpserver.HttpServer;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.web.WebView;
import javafx.stage.Stage;

import java.net.BindException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Jendela desktop dan titik masuk server lokal DonorIn. */
public final class AplikasiDonorIn extends Application {
    private HttpServer pelayan;
    private ExecutorService pelaksana;

    @Override
    public void start(Stage panggung) throws Exception {
        int portDiminta = 8080;
        String fileDatabase = null;
        var parameter = getParameters().getRaw();
        for (int i = 0; i < parameter.size(); i++) {
            if (parameter.get(i).equals("--port")) {
                if (i + 1 >= parameter.size()) {
                    throw new IllegalArgumentException("--port memerlukan nomor port");
                }
                portDiminta = Integer.parseInt(parameter.get(++i));
            } else if (parameter.get(i).equals("--db")) {
                if (i + 1 >= parameter.size() || parameter.get(i + 1).isBlank()) {
                    throw new IllegalArgumentException("--db memerlukan lokasi file database");
                }
                fileDatabase = parameter.get(++i);
            } else {
                throw new IllegalArgumentException("Parameter tidak dikenal: " + parameter.get(i));
            }
        }

        if (fileDatabase == null) {
            fileDatabase = "donorin-user.db";
        }
        PengelolaDatabase database = siapkanDatabase(fileDatabase);

        PelayanServer pengelolaPermintaan = new PelayanServer(database);
        try {
            pelayan = HttpServer.create(new InetSocketAddress("0.0.0.0", portDiminta), 0);
        } catch (BindException e) {
            if (portDiminta != 8080) {
                throw e;
            }
            pelayan = HttpServer.create(new InetSocketAddress("0.0.0.0", 0), 0);
            System.out.println("Port 8080 sedang digunakan; DonorIn memakai port " + pelayan.getAddress().getPort());
        }
        int port = pelayan.getAddress().getPort();
        pelayan.createContext("/api", pengelolaPermintaan);
        pelayan.createContext("/", pengelolaPermintaan::layaniStatis);
        int jumlahThread = Math.max(2, Math.min(8, Runtime.getRuntime().availableProcessors()));
        pelaksana = Executors.newFixedThreadPool(jumlahThread);
        pelayan.setExecutor(pelaksana);
        pelayan.start();

        String alamatLokal = alamatLokal(port);
        String alamatIp = InetAddress.getLocalHost().getHostAddress();

        WebView tampilan = new WebView();
        tampilan.getEngine().setJavaScriptEnabled(true);
        tampilan.getEngine().load(alamatLokal);

        panggung.setTitle("DonorIn");
        panggung.setMinWidth(480);
        panggung.setMinHeight(560);
        panggung.setScene(new Scene(tampilan, 1200, 800));
        panggung.show();

        System.out.println("DonorIn berjalan di jendela desktop.");
        System.out.println("Akses lokal: " + alamatLokal);
        System.out.println("Akses dari HP: http://" + alamatIp + ":" + port);
    }

    static PengelolaDatabase siapkanDatabase(String fileDatabase) {
        PengelolaDatabase database = new PengelolaDatabase(fileDatabase);
        database.buatSkema();
        SeedData.buatJikaKosong(database);
        return database;
    }

    @Override
    public void stop() {
        if (pelayan != null) {
            pelayan.stop(0);
        }
        if (pelaksana != null) {
            pelaksana.shutdownNow();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }

    static String alamatLokal(int port) {
        return "http://127.0.0.1:" + port;
    }
}

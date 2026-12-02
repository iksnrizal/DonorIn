package ui;

import util.PengelolaDatabase;
import util.SeedData;
import com.sun.net.httpserver.HttpServer;

import java.awt.Desktop;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

/** Titik masuk aplikasi DonorIn. */
public final class AplikasiDonorIn {
    public static void main(String[] args) throws Exception {
        int port = 8080;
        boolean bukaBrowser=true;
        for (int i=0;i<args.length;i++) {
            if (args[i].equals("--port")&&i+1<args.length) port=Integer.parseInt(args[++i]);
            else if(args[i].equals("--tanpa-browser"))bukaBrowser=false;
        }
        PengelolaDatabase database=new PengelolaDatabase("donorin.db");
        database.buatSkema();
        SeedData.buatJikaKosong(database);

        PelayanServer pelayan=new PelayanServer(database);
        HttpServer server=HttpServer.create(new InetSocketAddress("0.0.0.0",port),0);
        server.createContext("/api",pelayan);
        server.createContext("/",pelayan::layaniStatis);
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        server.start();

        String url="http://localhost:"+port;
        String ip=InetAddress.getLocalHost().getHostAddress();
        System.out.println("DonorIn berjalan di "+url);
        System.out.println("Akses dari HP: http://"+ip+":"+port);
        if (bukaBrowser&&Desktop.isDesktopSupported()) {
            try { Desktop.getDesktop().browse(URI.create(url)); } catch (Exception ignored) {}
        }
    }
}

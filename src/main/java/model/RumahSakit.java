package model;

import java.util.ArrayList;
import java.util.List;

/** Rumah sakit pemohon darah. */
public class RumahSakit {
    private final String idRumahSakit;
    private String nama;
    private String alamat;
    private String telepon;
    private final List<PermintaanDarah> permintaan = new ArrayList<>();

    public RumahSakit(String idRumahSakit, String nama, String alamat, String telepon) {
        this.idRumahSakit = idRumahSakit;
        setNama(nama);
        setAlamat(alamat);
        setTelepon(telepon);
    }
    public String getIdRumahSakit() { return idRumahSakit; }
    public String getNama() { return nama; }
    public void setNama(String nama) { this.nama = nama; }
    public String getAlamat() { return alamat; }
    public void setAlamat(String alamat) { this.alamat = alamat; }
    public String getTelepon() { return telepon; }
    public void setTelepon(String telepon) { this.telepon = telepon; }
    public List<PermintaanDarah> getPermintaan() { return permintaan; }
    public void tambahPermintaan(PermintaanDarah permintaanDarah) { permintaan.add(permintaanDarah); }
}

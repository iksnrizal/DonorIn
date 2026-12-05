package model;

import java.util.ArrayList;
import java.util.List;

/** Rumah sakit pemohon darah. */
public class RumahSakit {
    private final String idRumahSakit;
    private String nama;
    private String alamat;
    private String kota;
    private String telepon;
    private String namaPenanggungJawab;
    private boolean aktif;
    private final List<PermintaanDarah> permintaan = new ArrayList<>();

    public RumahSakit(String idRumahSakit, String nama, String alamat, String telepon) {
        this(idRumahSakit, nama, alamat, "", telepon, "", true);
    }

    public RumahSakit(String idRumahSakit, String nama, String alamat, String kota,
                      String telepon, String namaPenanggungJawab, boolean aktif) {
        this.idRumahSakit = idRumahSakit;
        setNama(nama);
        setAlamat(alamat);
        setKota(kota);
        setTelepon(telepon);
        setNamaPenanggungJawab(namaPenanggungJawab);
        this.aktif = aktif;
    }
    public String getIdRumahSakit() { return idRumahSakit; }
    public String getNama() { return nama; }
    public void setNama(String nama) { this.nama = wajib(nama, "Nama instansi"); }
    public String getAlamat() { return alamat; }
    public void setAlamat(String alamat) { this.alamat = wajib(alamat, "Alamat"); }
    public String getKota() { return kota; }
    public void setKota(String kota) { this.kota = kota == null ? "" : kota.trim(); }
    public String getTelepon() { return telepon; }
    public void setTelepon(String telepon) { this.telepon = wajib(telepon, "Nomor telepon"); }
    public String getNamaPenanggungJawab() { return namaPenanggungJawab; }
    public void setNamaPenanggungJawab(String namaPenanggungJawab) {
        this.namaPenanggungJawab = namaPenanggungJawab == null ? "" : namaPenanggungJawab.trim();
    }
    public boolean isAktif() { return aktif; }
    public void setAktif(boolean aktif) { this.aktif = aktif; }
    public List<PermintaanDarah> getPermintaan() { return permintaan; }
    public void tambahPermintaan(PermintaanDarah permintaanDarah) { permintaan.add(permintaanDarah); }

    private static String wajib(String nilai, String label) {
        if (nilai == null || nilai.isBlank()) throw new IllegalArgumentException(label + " wajib diisi");
        return nilai.trim();
    }
}

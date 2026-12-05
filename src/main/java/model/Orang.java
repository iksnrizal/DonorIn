package model;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;

/** Representasi dasar pengguna aplikasi. */
public abstract class Orang {
    private String id;
    private String nama;
    private String username;
    private String telepon;
    private LocalDate tanggalLahir;
    private String hashKataSandi;
    private boolean wajibGantiKataSandi;

    protected Orang(String id, String nama, String telepon, LocalDate tanggalLahir) {
        setNama(nama);
        setTelepon(telepon);
        this.id = id;
        this.tanggalLahir = tanggalLahir;
    }

    public String getId() { return id; }
    public String getNama() { return nama; }
    public void setNama(String nama) {
        validateNama(nama);
        this.nama = nama.trim();
    }
    public String getUsername() { return username; }
    public void setUsername(String username) {
        if (username == null || !username.matches("[A-Za-z0-9._-]{3,30}"))
            throw new IllegalArgumentException("Username harus terdiri dari 3-30 huruf, angka, titik, garis bawah, atau tanda hubung");
        this.username = username.toLowerCase(java.util.Locale.ROOT);
    }
    public String getTelepon() { return telepon; }
    public void setTelepon(String telepon) {
        if (telepon == null || !telepon.matches("[+]?[0-9]{8,15}"))
            throw new IllegalArgumentException("Nomor telepon harus terdiri dari 8-15 angka");
        this.telepon = telepon;
    }
    public LocalDate getTanggalLahir() { return tanggalLahir; }
    public String getHashKataSandi() { return hashKataSandi; }
    public void setHashKataSandi(String hashKataSandi) { this.hashKataSandi = hashKataSandi; }
    public boolean isWajibGantiKataSandi() { return wajibGantiKataSandi; }
    public void setWajibGantiKataSandi(boolean wajibGantiKataSandi) {
        this.wajibGantiKataSandi = wajibGantiKataSandi;
    }
    public int getUsia(LocalDate hariIni) {
        if (hariIni == null || tanggalLahir == null) throw new IllegalArgumentException("Tanggal lahir wajib diisi");
        return Period.between(tanggalLahir,hariIni).getYears();
    }
    public boolean verifikasiKataSandi(String mentah) {
        return util.PenghashSandi.verifikasi(mentah, hashKataSandi);
    }
    protected void validateNama(String nama) {
        if (nama == null || nama.trim().length() < 2)
            throw new IllegalArgumentException("Nama minimal 2 karakter");
    }
    public abstract String getPeran();
    public abstract List<String> getMenuAkses();
}

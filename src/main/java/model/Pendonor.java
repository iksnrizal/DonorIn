package model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Pengguna dengan profil pendonor. */
public class Pendonor extends Orang {
    private GolonganDarah golonganDarah;
    private double beratKg;
    private LocalDate tanggalDonorTerakhir;
    private int jumlahDonor;
    private String alamat;
    private LocalDate tanggalJadwal;
    private StatusJadwal statusJadwal;
    private String catatanJadwal;
    private String idRumahSakit;

    public Pendonor(String id, String nama, String telepon, LocalDate tanggalLahir,
                    GolonganDarah golonganDarah, double beratKg, String alamat) {
        super(id, nama, telepon, tanggalLahir);
        setGolonganDarah(golonganDarah);
        setBeratKg(beratKg);
        setAlamat(alamat);
        this.jumlahDonor = 0;
    }
    public GolonganDarah getGolonganDarah() { return golonganDarah; }
    public void setGolonganDarah(GolonganDarah golonganDarah) {
        if (golonganDarah == null) throw new IllegalArgumentException("Golongan darah wajib diisi");
        this.golonganDarah = golonganDarah;
    }
    public double getBeratKg() { return beratKg; }
    public void setBeratKg(double beratKg) {
        if (beratKg <= 0 || beratKg > 300) throw new IllegalArgumentException("Berat badan tidak wajar");
        this.beratKg = beratKg;
    }
    public LocalDate getTanggalDonorTerakhir() { return tanggalDonorTerakhir; }
    public void setTanggalDonorTerakhir(LocalDate tanggalDonorTerakhir) { this.tanggalDonorTerakhir = tanggalDonorTerakhir; }
    public int getJumlahDonor() { return jumlahDonor; }
    public void setJumlahDonor(int jumlahDonor) {
        if (jumlahDonor < 0) throw new IllegalArgumentException("Jumlah donor tidak boleh negatif");
        this.jumlahDonor = jumlahDonor;
    }
    public String getAlamat() { return alamat; }
    public void setAlamat(String alamat) {
        if (alamat == null || alamat.trim().length() < 3) throw new IllegalArgumentException("Alamat wajib diisi");
        this.alamat = alamat.trim();
    }
    public LocalDate getTanggalJadwal() { return tanggalJadwal; }
    public void setTanggalJadwal(LocalDate tanggalJadwal) {
        this.tanggalJadwal = tanggalJadwal;
    }
    public StatusJadwal getStatusJadwal() { return statusJadwal; }
    public void setStatusJadwal(StatusJadwal statusJadwal) { this.statusJadwal = statusJadwal; }
    public String getCatatanJadwal() { return catatanJadwal; }
    public void setCatatanJadwal(String catatanJadwal) {
        this.catatanJadwal = catatanJadwal == null || catatanJadwal.isBlank() ? null : catatanJadwal.trim();
    }
    public String getIdRumahSakit() { return idRumahSakit; }
    public void setIdRumahSakit(String idRumahSakit) { this.idRumahSakit = idRumahSakit; }
    public boolean memilikiJadwalAktif(LocalDate hariIni) {
        return tanggalJadwal != null && !tanggalJadwal.isBefore(hariIni)
            && (statusJadwal == StatusJadwal.DIAJUKAN || statusJadwal == StatusJadwal.DIKONFIRMASI);
    }
    public boolean isIntervalTerpenuhi(LocalDate hariIni) {
        if (tanggalDonorTerakhir == null) return true;
        return ChronoUnit.DAYS.between(tanggalDonorTerakhir, hariIni) >= 56;
    }
    public void jadwalkanDonor(LocalDate tanggal) {
        if (tanggal == null || tanggal.isBefore(LocalDate.now())) throw new IllegalArgumentException("Tanggal jadwal tidak boleh di masa lalu");
        this.tanggalJadwal = tanggal;
        this.statusJadwal = StatusJadwal.DIAJUKAN;
        this.catatanJadwal = null;
    }
    public void batalkanJadwal() {
        this.tanggalJadwal = null;
        this.statusJadwal = null;
        this.catatanJadwal = null;
        this.idRumahSakit = null;
    }
    public void catatDonasi(LocalDate tanggal) {
        if (tanggal == null) throw new IllegalArgumentException("Tanggal donasi wajib diisi");
        this.tanggalDonorTerakhir = tanggal;
        this.jumlahDonor++;
    }
    public String getPeran() { return "PENDONOR"; }
    public List<String> getMenuAkses() { return List.of("Data Pendonor", "Riwayat/Laporan"); }
}

package model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Abstraksi kantong darah. */
public abstract class ProdukDarah {
    private String idKantong;
    private GolonganDarah golonganDarah;
    private LocalDate tanggalPengambilan;
    private int volumeMl;
    private StatusKantong status;
    private String idSesi;

    protected ProdukDarah(String idKantong, GolonganDarah golonganDarah, LocalDate tanggalPengambilan,
                          int volumeMl, StatusKantong status, String idSesi) {
        this.idKantong = idKantong;
        this.golonganDarah = golonganDarah;
        this.tanggalPengambilan = tanggalPengambilan;
        setVolumeMl(volumeMl);
        setStatus(status);
        this.idSesi = idSesi;
    }
    public String getIdKantong() { return idKantong; }
    public GolonganDarah getGolonganDarah() { return golonganDarah; }
    public LocalDate getTanggalPengambilan() { return tanggalPengambilan; }
    public int getVolumeMl() { return volumeMl; }
    public void setVolumeMl(int volumeMl) {
        validateVolume(volumeMl);
        this.volumeMl = volumeMl;
    }
    protected void validateVolume(int volumeMl) {
        if (volumeMl <= 0 || volumeMl > 1000) throw new IllegalArgumentException("Volume kantong tidak wajar");
    }
    public StatusKantong getStatus() { return status; }
    public void setStatus(StatusKantong status) {
        if (status == null) throw new IllegalArgumentException("Status kantong wajib diisi");
        this.status = status;
    }
    public String getIdSesi() { return idSesi; }
    public LocalDate getTanggalKedaluwarsa() { return tanggalPengambilan.plusDays(getMasaSimpanHari()); }
    public boolean isKedaluwarsa(LocalDate hariIni) { return !hariIni.isBefore(getTanggalKedaluwarsa()); }
    public long getSisaHari(LocalDate hariIni) { return ChronoUnit.DAYS.between(hariIni, getTanggalKedaluwarsa()); }
    public abstract int getMasaSimpanHari();
    public abstract String getAturanPenyimpanan();
    public abstract boolean isKompatibelDengan(GolonganDarah penerima);
    public abstract JenisProduk getJenisProduk();
}

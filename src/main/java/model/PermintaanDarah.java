package model;

import java.time.LocalDateTime;

/** Permintaan darah dari rumah sakit. */
public class PermintaanDarah implements Comparable<PermintaanDarah> {
    private final String idPermintaan;
    private final RumahSakit rumahSakit;
    private final GolonganDarah golonganDarah;
    private final JenisProduk jenisProduk;
    private final int jumlah;
    private int jumlahTerpenuhi;
    private PrioritasPermintaan prioritas;
    private StatusPermintaan status;
    private String alasanPenolakan;
    private final LocalDateTime waktuPermintaan;
    private final String catatanKlinis;

    public PermintaanDarah(String idPermintaan, RumahSakit rumahSakit, GolonganDarah golonganDarah,
                           JenisProduk jenisProduk, int jumlah, PrioritasPermintaan prioritas,
                           LocalDateTime waktuPermintaan, String catatanKlinis) {
        if (jumlah <= 0) throw new IllegalArgumentException("Jumlah permintaan harus lebih dari nol");
        this.idPermintaan = idPermintaan;
        this.rumahSakit = rumahSakit;
        this.golonganDarah = golonganDarah;
        this.jenisProduk = jenisProduk;
        this.jumlah = jumlah;
        this.prioritas = prioritas;
        this.status = StatusPermintaan.MENUNGGU;
        this.waktuPermintaan = waktuPermintaan;
        this.catatanKlinis = catatanKlinis;
    }
    public String getIdPermintaan() { return idPermintaan; }
    public RumahSakit getRumahSakit() { return rumahSakit; }
    public GolonganDarah getGolonganDarah() { return golonganDarah; }
    public JenisProduk getJenisProduk() { return jenisProduk; }
    public int getJumlah() { return jumlah; }
    public int getJumlahTerpenuhi() { return jumlahTerpenuhi; }
    public int getSisaJumlah() { return jumlah - jumlahTerpenuhi; }
    public void tambahTerpenuhi(int jumlah) {
        if (jumlah < 0 || jumlahTerpenuhi + jumlah > this.jumlah)
            throw new IllegalArgumentException("Jumlah terpenuhi tidak valid");
        jumlahTerpenuhi += jumlah;
        status = jumlahTerpenuhi == this.jumlah ? StatusPermintaan.TERPENUHI : StatusPermintaan.SEBAGIAN;
    }
    public PrioritasPermintaan getPrioritas() { return prioritas; }
    public StatusPermintaan getStatus() { return status; }
    public void setStatus(StatusPermintaan status) { this.status = status; }
    public String getAlasanPenolakan() { return alasanPenolakan; }
    public void setAlasanPenolakan(String alasanPenolakan) {
        this.alasanPenolakan = alasanPenolakan == null || alasanPenolakan.isBlank()
            ? null : alasanPenolakan.trim();
    }
    public LocalDateTime getWaktuPermintaan() { return waktuPermintaan; }
    public String getCatatanKlinis() { return catatanKlinis; }
    public void tandaiDarurat(PrioritasPermintaan prioritas) {
        if (prioritas == null) throw new IllegalArgumentException("Prioritas wajib diisi");
        this.prioritas = prioritas;
    }
    public int getBobotPrioritas() { return prioritas.getStrategy().getBobot(); }
    public int compareTo(PermintaanDarah lain) {
        int bedaBobot = Integer.compare(lain.getBobotPrioritas(), getBobotPrioritas());
        if (bedaBobot != 0) return bedaBobot;
        return waktuPermintaan.compareTo(lain.waktuPermintaan);
    }
}

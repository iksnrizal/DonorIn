package model;

import java.time.LocalDateTime;

/** Riwayat distribusi satu kantong darah. */
public class CatatanDistribusi {
    private final String idCatatan;
    private final PermintaanDarah permintaan;
    private final ProdukDarah produk;
    private final Admin diprosesOleh;
    private final LocalDateTime waktuDistribusi;

    public CatatanDistribusi(String idCatatan, PermintaanDarah permintaan, ProdukDarah produk,
                             Admin diprosesOleh, LocalDateTime waktuDistribusi) {
        this.idCatatan = idCatatan;
        this.permintaan = permintaan;
        this.produk = produk;
        this.diprosesOleh = diprosesOleh;
        this.waktuDistribusi = waktuDistribusi;
    }
    public String getIdCatatan() { return idCatatan; }
    public PermintaanDarah getPermintaan() { return permintaan; }
    public ProdukDarah getProduk() { return produk; }
    public Admin getDiprosesOleh() { return diprosesOleh; }
    public LocalDateTime getWaktuDistribusi() { return waktuDistribusi; }
}

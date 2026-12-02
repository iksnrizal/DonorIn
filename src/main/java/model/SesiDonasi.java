package model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Sesi donasi beserta skrining dan kantong hasilnya. */
public class SesiDonasi {
    private final String idSesi;
    private final LocalDate tanggalSesi;
    private final Pendonor pendonor;
    private final PetugasDonor petugas;
    private final SkriningKesehatan skrining;
    private final List<ProdukDarah> produk = new ArrayList<>();

    public SesiDonasi(String idSesi, LocalDate tanggalSesi, Pendonor pendonor, PetugasDonor petugas,
                      SkriningKesehatan skrining) {
        this.idSesi = idSesi;
        this.tanggalSesi = tanggalSesi;
        this.pendonor = pendonor;
        this.petugas = petugas;
        this.skrining = skrining;
    }
    public String getIdSesi() { return idSesi; }
    public LocalDate getTanggalSesi() { return tanggalSesi; }
    public Pendonor getPendonor() { return pendonor; }
    public PetugasDonor getPetugas() { return petugas; }
    public SkriningKesehatan getSkrining() { return skrining; }
    public List<ProdukDarah> getProduk() { return produk; }
    public void tambahProduk(ProdukDarah produkDarah) {
        if (produkDarah == null) throw new IllegalArgumentException("Produk darah wajib diisi");
        produk.add(produkDarah);
    }
    public int getTotalVolumeMl() { return produk.stream().mapToInt(ProdukDarah::getVolumeMl).sum(); }
}

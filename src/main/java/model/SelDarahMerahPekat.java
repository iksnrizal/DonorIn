package model;

import java.time.LocalDate;

/** Produk Packed Red Cells. */
public class SelDarahMerahPekat extends ProdukDarah {
    public SelDarahMerahPekat(String idKantong, GolonganDarah golonganDarah, LocalDate tanggalPengambilan,
                              int volumeMl, StatusKantong status, String idSesi) {
        super(idKantong, golonganDarah, tanggalPengambilan, volumeMl, status, idSesi);
    }
    public int getMasaSimpanHari() { return 35; }
    public String getAturanPenyimpanan() { return "2-6 C"; }
    public boolean isKompatibelDengan(GolonganDarah penerima) { return getGolonganDarah().bisaMemberiSelMerahKe(penerima); }
    public JenisProduk getJenisProduk() { return JenisProduk.PRC; }
}

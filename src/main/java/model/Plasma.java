package model;

import java.time.LocalDate;

/** Produk plasma segar beku atau sejenisnya. */
public class Plasma extends ProdukDarah {
    public Plasma(String idKantong, GolonganDarah golonganDarah, LocalDate tanggalPengambilan,
                  int volumeMl, StatusKantong status, String idSesi) {
        super(idKantong, golonganDarah, tanggalPengambilan, volumeMl, status, idSesi);
    }
    public int getMasaSimpanHari() { return 365; }
    public String getAturanPenyimpanan() { return "<= -18 C"; }
    public boolean isKompatibelDengan(GolonganDarah penerima) { return getGolonganDarah().bisaMemberiPlasmaKe(penerima); }
    public JenisProduk getJenisProduk() { return JenisProduk.FFP; }
}

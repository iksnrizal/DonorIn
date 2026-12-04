package exception;

import model.GolonganDarah;
import model.JenisProduk;

/** Dilempar jika stok darah tidak mencukupi permintaan. */
public class StokTidakCukupException extends Exception {
    private final GolonganDarah golonganDarah;
    private final int kekurangan;

    public StokTidakCukupException(GolonganDarah golonganDarah, int kekurangan) {
        super("Stok tidak cukup untuk " + golonganDarah.getLabel() + "; kekurangan " + kekurangan + " kantong");
        this.golonganDarah = golonganDarah;
        this.kekurangan = kekurangan;
    }
    public StokTidakCukupException(JenisProduk jenisProduk, GolonganDarah golonganDarah,
                                   int jumlahDibutuhkan) {
        super("Stok " + jenisProduk.name() + " golongan " + golonganDarah.getLabel()
            + " tidak tersedia; dibutuhkan " + jumlahDibutuhkan + " kantong");
        this.golonganDarah = golonganDarah;
        this.kekurangan = jumlahDibutuhkan;
    }
    public GolonganDarah getGolonganDarah() { return golonganDarah; }
    public int getKekurangan() { return kekurangan; }
}

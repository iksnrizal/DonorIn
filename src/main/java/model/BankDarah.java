package model;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Gudang dan rekap produk darah. */
public class BankDarah {
    private final String nama;
    private final String alamat;
    private final Map<GolonganDarah, List<ProdukDarah>> stok = new HashMap<>();

    public BankDarah(String nama, String alamat) {
        this.nama = nama;
        this.alamat = alamat;
        for (GolonganDarah golongan : GolonganDarah.values()) stok.put(golongan, new ArrayList<>());
    }
    public String getNama() { return nama; }
    public String getAlamat() { return alamat; }
    public Map<GolonganDarah, List<ProdukDarah>> getStok() { return stok; }
    public void tambahProduk(ProdukDarah produk) {
        stok.computeIfAbsent(produk.getGolonganDarah(), k -> new ArrayList<>()).add(produk);
    }
    public void hapusProduk(ProdukDarah produk) {
        List<ProdukDarah> daftar = stok.get(produk.getGolonganDarah());
        if (daftar != null) daftar.remove(produk);
    }
    public int getTersedia(GolonganDarah golongan, JenisProduk jenis) {
        return (int) stok.getOrDefault(golongan, List.of()).stream()
                .filter(p -> p.getJenisProduk() == jenis && p.getStatus() == StatusKantong.TERSEDIA)
                .count();
    }
    public EnumMap<GolonganDarah, Integer> getRekapStok() {
        EnumMap<GolonganDarah, Integer> rekap = new EnumMap<>(GolonganDarah.class);
        for (GolonganDarah golongan : GolonganDarah.values()) {
            rekap.put(golongan, (int) stok.getOrDefault(golongan, List.of()).stream()
                    .filter(p -> p.getStatus() == StatusKantong.TERSEDIA).count());
        }
        return rekap;
    }
}

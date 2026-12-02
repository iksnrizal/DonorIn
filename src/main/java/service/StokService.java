package service;

import model.*;
import repository.ProdukDarahRepository;
import java.time.LocalDate;
import java.util.*;

/** Layanan inventaris dan kedaluwarsa. */
public class StokService {
    private final ProdukDarahRepository produkRepository;
    public StokService(ProdukDarahRepository produkRepository){this.produkRepository=produkRepository;}
    public EnumMap<GolonganDarah,Integer> getRekapStok(){
        EnumMap<GolonganDarah,Integer> rekap=new EnumMap<>(GolonganDarah.class);
        for(GolonganDarah g:GolonganDarah.values())rekap.put(g,0);
        for(ProdukDarah p:produkRepository.findAll())if(p.getStatus()==StatusKantong.TERSEDIA)
            rekap.put(p.getGolonganDarah(),rekap.get(p.getGolonganDarah())+1);
        return rekap;
    }
    public void periksaKedaluwarsa(LocalDate hariIni){
        periksaKedaluwarsaDanAmbil(hariIni);
    }
    public List<ProdukDarah> periksaKedaluwarsaDanAmbil(LocalDate hariIni){
        List<ProdukDarah> produk=produkRepository.findAll();
        for(ProdukDarah p:produk){
            if(p.isKedaluwarsa(hariIni)&&p.getStatus()==StatusKantong.TERSEDIA){
                p.setStatus(StatusKantong.KEDALUWARSA);
                produkRepository.save(p);
            }
        }
        return produk;
    }
    public List<ProdukDarah> cariMendekatiKedaluwarsa(int hari){
        return cariMendekatiKedaluwarsa(hari,produkRepository.findAll());
    }
    public List<ProdukDarah> cariMendekatiKedaluwarsa(int hari,List<ProdukDarah> produk){
        LocalDate sekarang=LocalDate.now();
        List<ProdukDarah> daftar=new ArrayList<>();
        for(ProdukDarah p:produk){
            long sisa=p.getSisaHari(sekarang);
            if(p.getStatus()==StatusKantong.TERSEDIA&&sisa>=0&&sisa<=hari)daftar.add(p);
        }return daftar;
    }
    public List<String> getPeringatanStok(){
        return getPeringatanStok(produkRepository.findAll());
    }
    public List<String> getPeringatanStok(List<ProdukDarah> produk){
        List<String> peringatan=new ArrayList<>();
        EnumMap<GolonganDarah,EnumMap<JenisProduk,Integer>> rekap=new EnumMap<>(GolonganDarah.class);
        for(GolonganDarah g:GolonganDarah.values()){
            EnumMap<JenisProduk,Integer> jumlah=new EnumMap<>(JenisProduk.class);
            for(JenisProduk j:JenisProduk.values())jumlah.put(j,0);
            rekap.put(g,jumlah);
        }
        for(ProdukDarah p:produk)if(p.getStatus()==StatusKantong.TERSEDIA){
            EnumMap<JenisProduk,Integer> jumlah=rekap.get(p.getGolonganDarah());
            jumlah.put(p.getJenisProduk(),jumlah.get(p.getJenisProduk())+1);
        }
        for(GolonganDarah g:GolonganDarah.values())for(JenisProduk j:JenisProduk.values()){
            int tersedia=rekap.get(g).get(j);
            if(tersedia<5)peringatan.add(g.getLabel()+" "+j.name()+" - hanya "+tersedia+" kantong");
        }return peringatan;
    }
    public int buangKedaluwarsa(){
        int jumlah=0;
        for(ProdukDarah p:produkRepository.findAll())if(p.getStatus()==StatusKantong.KEDALUWARSA){
            p.setStatus(StatusKantong.DIBUANG);produkRepository.save(p);jumlah++;
        }return jumlah;
    }
}

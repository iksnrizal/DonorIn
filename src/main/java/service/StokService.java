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
        for(GolonganDarah g:GolonganDarah.values()){
            int total=(int)produkRepository.findAll().stream().filter(p->p.getGolonganDarah()==g&&p.getStatus()==StatusKantong.TERSEDIA).count();
            rekap.put(g,total);
        }return rekap;
    }
    public void periksaKedaluwarsa(LocalDate hariIni){
        for(ProdukDarah p:produkRepository.findAll()){
            if(p.isKedaluwarsa(hariIni)&&p.getStatus()==StatusKantong.TERSEDIA)p.setStatus(StatusKantong.KEDALUWARSA);
            produkRepository.save(p);
        }
    }
    public List<ProdukDarah> cariMendekatiKedaluwarsa(int hari){
        LocalDate sekarang=LocalDate.now();
        List<ProdukDarah> daftar=new ArrayList<>();
        for(ProdukDarah p:produkRepository.findAll()){
            long sisa=p.getSisaHari(sekarang);
            if(p.getStatus()==StatusKantong.TERSEDIA&&sisa>=0&&sisa<=hari)daftar.add(p);
        }return daftar;
    }
    public List<String> getPeringatanStok(){
        List<String> peringatan=new ArrayList<>();
        for(GolonganDarah g:GolonganDarah.values())for(JenisProduk j:JenisProduk.values()){
            int tersedia=(int)produkRepository.findAll().stream().filter(p->p.getGolonganDarah()==g&&p.getJenisProduk()==j&&p.getStatus()==StatusKantong.TERSEDIA).count();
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

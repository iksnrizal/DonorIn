package service;

import exception.StokTidakCukupException;
import model.*;
import repository.*;
import util.PengelolaDatabase;
import util.PembuatId;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** Layanan antrean dan distribusi darah. */
public class DistribusiService {
    private final PengelolaDatabase database;
    private final PermintaanDarahRepository permintaanRepository;
    private final ProdukDarahRepository produkRepository;
    private final PriorityQueue<PermintaanDarah> antrean = new PriorityQueue<>(Comparator.naturalOrder());

    public DistribusiService(PengelolaDatabase database,PermintaanDarahRepository permintaanRepository,ProdukDarahRepository produkRepository){
        this.database=database;this.permintaanRepository=permintaanRepository;this.produkRepository=produkRepository;
        bangunAntrean();
    }
    public void bangunAntrean(){
        antrean.clear();
        for(PermintaanDarah r:permintaanRepository.findAll())if(r.getStatus()!=StatusPermintaan.TERPENUHI&&r.getStatus()!=StatusPermintaan.DITOLAK)antrean.add(r);
    }
    public void ajukanPermintaan(PermintaanDarah permintaan){permintaanRepository.save(permintaan);antrean.offer(permintaan);}
    public PriorityQueue<PermintaanDarah> getAntrean(){return antrean;}
    public PermintaanDarah prosesBerikutnya(Admin admin) throws StokTidakCukupException{
        PermintaanDarah r=antrean.peek();
        if(r==null)throw new StokTidakCukupException(GolonganDarah.O_POSITIF,0);
        Connection c=null;
        try{
            c=database.getConnection();c.setAutoCommit(false);
            List<ProdukDarah> kandidat=produkRepository.findAll().stream()
                .filter(p->p.getStatus()==StatusKantong.TERSEDIA)
                .filter(p->!p.isKedaluwarsa(LocalDate.now()))
                .filter(p->p.getJenisProduk()==r.getJenisProduk())
                .filter(p->r.getJenisProduk()==JenisProduk.PRC?p.isKompatibelDengan(r.getGolonganDarah()):
                             p.getGolonganDarah().bisaMemberiPlasmaKe(r.getGolonganDarah()))
                .sorted(Comparator.comparing((ProdukDarah p)->!p.getGolonganDarah().equals(r.getGolonganDarah()))
                    .thenComparing(ProdukDarah::getTanggalKedaluwarsa))
                .toList();
            int sisa=r.getSisaJumlah();
            if(kandidat.isEmpty())throw new StokTidakCukupException(r.getGolonganDarah(),sisa);
            int dialokasikan=Math.min(sisa,kandidat.size());
            for(int i=0;i<dialokasikan;i++){
                ProdukDarah p=kandidat.get(i);
                p.setStatus(StatusKantong.TERDISTRIBUSI);
                try(PreparedStatement ps=c.prepareStatement("UPDATE produk_darah SET status=? WHERE id_kantong=?")){
                    ps.setString(1,StatusKantong.TERDISTRIBUSI.name());ps.setString(2,p.getIdKantong());ps.executeUpdate();
                }
                String idCatatan=PembuatId.buat("DST");
                try(PreparedStatement ps=c.prepareStatement("INSERT INTO catatan_distribusi(id_catatan,id_permintaan,id_kantong,diproses_oleh,waktu_distribusi) VALUES(?,?,?,?,?)")){
                    ps.setString(1,idCatatan);ps.setString(2,r.getIdPermintaan());ps.setString(3,p.getIdKantong());ps.setString(4,admin.getId());ps.setString(5,LocalDateTime.now().toString());ps.executeUpdate();
                }
            }
            r.tambahTerpenuhi(dialokasikan);
            try(PreparedStatement ps=c.prepareStatement("UPDATE permintaan_darah SET jumlah_terpenuhi=?,status=? WHERE id_permintaan=?")){
                ps.setInt(1,r.getJumlahTerpenuhi());ps.setString(2,r.getStatus().name());ps.setString(3,r.getIdPermintaan());ps.executeUpdate();
            }
            c.commit();
            if(r.getStatus()==StatusPermintaan.TERPENUHI)antrean.poll();
            else antrean.remove(r);antrean.offer(r);
            return r;
        }catch(StokTidakCukupException|SQLException e){
            if(c!=null)try{c.rollback();}catch(SQLException ignore){}
            if(e instanceof StokTidakCukupException st)throw st;
            throw new RuntimeException("Gagal memproses distribusi",e);
        }finally{if(c!=null)try{c.close();}catch(SQLException ignore){}}
    }
}

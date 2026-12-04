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
    public synchronized void bangunAntrean(){
        antrean.clear();
        for(PermintaanDarah r:permintaanRepository.findAll())if(r.getStatus()!=StatusPermintaan.TERPENUHI&&r.getStatus()!=StatusPermintaan.DITOLAK)antrean.add(r);
    }
    public synchronized void ajukanPermintaan(PermintaanDarah permintaan){permintaanRepository.save(permintaan);if(antrean.stream().noneMatch(r->r.getIdPermintaan().equals(permintaan.getIdPermintaan())))antrean.offer(permintaan);}
    public synchronized PriorityQueue<PermintaanDarah> getAntrean(){return new PriorityQueue<>(antrean);}
    public synchronized PermintaanDarah prosesBerikutnya(Admin admin) throws StokTidakCukupException{
        return prosesBerikutnyaDenganHasil(admin).permintaan();
    }
    public synchronized HasilDistribusi prosesBerikutnyaDenganHasil(Admin admin) throws StokTidakCukupException{
        PermintaanDarah r=antrean.peek();
        if(r==null)throw new IllegalArgumentException("Tidak ada permintaan dalam antrean");
        return prosesPermintaan(r.getIdPermintaan(),admin);
    }
    public synchronized HasilDistribusi prosesPermintaan(String idPermintaan,Admin admin)
            throws StokTidakCukupException{
        if(idPermintaan==null||idPermintaan.isBlank())
            throw new IllegalArgumentException("ID permintaan wajib diisi");
        Objects.requireNonNull(admin,"Admin wajib diisi");
        PermintaanDarah r=permintaanRepository.findById(idPermintaan)
            .orElseThrow(()->new IllegalArgumentException("Permintaan tidak ditemukan"));
        if(r.getStatus()!=StatusPermintaan.MENUNGGU&&r.getStatus()!=StatusPermintaan.SEBAGIAN)
            throw new IllegalArgumentException("Permintaan tidak berada dalam antrean");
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
            if(kandidat.isEmpty())throw new StokTidakCukupException(r.getJenisProduk(),r.getGolonganDarah(),sisa);
            int dialokasikan=Math.min(sisa,kandidat.size());
            List<String> idKantongDialokasikan=new ArrayList<>();
            for(int i=0;i<dialokasikan;i++){
                ProdukDarah p=kandidat.get(i);
                p.setStatus(StatusKantong.TERDISTRIBUSI);
                try(PreparedStatement ps=c.prepareStatement("UPDATE produk_darah SET status=? WHERE id_kantong=? AND status=?")){
                    ps.setString(1,StatusKantong.TERDISTRIBUSI.name());ps.setString(2,p.getIdKantong());ps.setString(3,StatusKantong.TERSEDIA.name());
                    if(ps.executeUpdate()!=1)throw new SQLException("Kantong tidak lagi tersedia: "+p.getIdKantong());
                }
                idKantongDialokasikan.add(p.getIdKantong());
                String idCatatan=PembuatId.buat("DST");
                try(PreparedStatement ps=c.prepareStatement("INSERT INTO catatan_distribusi(id_catatan,id_permintaan,id_kantong,diproses_oleh,waktu_distribusi) VALUES(?,?,?,?,?)")){
                    ps.setString(1,idCatatan);ps.setString(2,r.getIdPermintaan());ps.setString(3,p.getIdKantong());ps.setString(4,admin.getId());ps.setString(5,LocalDateTime.now().toString());ps.executeUpdate();
                }
            }
            int jumlahTerpenuhiBaru=r.getJumlahTerpenuhi()+dialokasikan;
            StatusPermintaan statusBaru=jumlahTerpenuhiBaru>=r.getJumlah()?StatusPermintaan.TERPENUHI:StatusPermintaan.SEBAGIAN;
            try(PreparedStatement ps=c.prepareStatement("UPDATE permintaan_darah SET jumlah_terpenuhi=?,status=? WHERE id_permintaan=? AND status IN (?,?)")){
                ps.setInt(1,jumlahTerpenuhiBaru);ps.setString(2,statusBaru.name());ps.setString(3,r.getIdPermintaan());
                ps.setString(4,StatusPermintaan.MENUNGGU.name());ps.setString(5,StatusPermintaan.SEBAGIAN.name());
                if(ps.executeUpdate()!=1)throw new SQLException("Permintaan tidak ditemukan: "+r.getIdPermintaan());
            }
            c.commit();
            r.tambahTerpenuhi(dialokasikan);
            antrean.removeIf(item->item.getIdPermintaan().equals(r.getIdPermintaan()));
            if(r.getStatus()!=StatusPermintaan.TERPENUHI)antrean.offer(r);
            return new HasilDistribusi(r,dialokasikan,idKantongDialokasikan);
        }catch(StokTidakCukupException|SQLException e){
            if(c!=null)try{c.rollback();}catch(SQLException gagalRollback){e.addSuppressed(gagalRollback);}
            if(e instanceof StokTidakCukupException st)throw st;
            throw new RuntimeException("Gagal memproses distribusi",e);
        }finally{if(c!=null)try{c.close();}catch(SQLException ignore){}}
    }
    public synchronized PermintaanDarah tolakPermintaan(String idPermintaan,String alasan,Admin admin){
        if(idPermintaan==null||idPermintaan.isBlank())
            throw new IllegalArgumentException("ID permintaan wajib diisi");
        if(alasan==null||alasan.isBlank())throw new IllegalArgumentException("Alasan penolakan wajib diisi");
        Objects.requireNonNull(admin,"Admin wajib diisi");
        PermintaanDarah r=permintaanRepository.findById(idPermintaan)
            .orElseThrow(()->new IllegalArgumentException("Permintaan tidak ditemukan"));
        if(r.getStatus()!=StatusPermintaan.MENUNGGU&&r.getStatus()!=StatusPermintaan.SEBAGIAN)
            throw new IllegalArgumentException("Permintaan tidak berada dalam antrean");
        r.setStatus(StatusPermintaan.DITOLAK);
        r.setAlasanPenolakan(alasan);
        permintaanRepository.save(r);
        antrean.removeIf(item->item.getIdPermintaan().equals(idPermintaan));
        return r;
    }
}

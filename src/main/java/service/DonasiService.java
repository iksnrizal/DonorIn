package service;

import exception.*;
import model.*;
import repository.*;
import util.PengelolaDatabase;
import util.PembuatId;
import java.sql.*;
import java.time.LocalDate;

/** Layanan pencatatan donasi dalam transaksi. */
public class DonasiService {
    private final PengelolaDatabase database;
    private final PendonorRepository pendonorRepository;
    private final SesiDonasiRepository sesiRepository;
    private final SkriningService skriningService;
    public DonasiService(PengelolaDatabase database,PendonorRepository pendonorRepository,ProdukDarahRepository produkRepository,SesiDonasiRepository sesiRepository,SkriningService skriningService){
        this.database=database;this.pendonorRepository=pendonorRepository;this.sesiRepository=sesiRepository;this.skriningService=skriningService;
    }
    public synchronized SesiDonasi catatDonasi(String idPendonor,SkriningKesehatan skrining,PetugasDonor petugas) throws PendonorTidakLayakException,DataTidakValidException{
        Pendonor pendonor=pendonorRepository.findById(idPendonor).orElseThrow(()->new DataTidakValidException("idPendonor"));
        if(pendonor.getGolonganDarah()==null)
            throw new DataTidakValidException("Pendonor harus melengkapi data medis sebelum donasi");
        LocalDate hariIni=LocalDate.now();
        skriningService.evaluasi(pendonor,skrining,hariIni);
        Connection c=null;
        try{
            c=database.getConnection();c.setAutoCommit(false);
            String idSesi=PembuatId.buat("SES");SesiDonasi sesi=new SesiDonasi(idSesi,hariIni,pendonor,petugas,skrining);
            sesiRepository.simpanDalamTransaksi(c,sesi);
            String idPrc=PembuatId.buat("BAG");
            String idFfp=PembuatId.buat("BAG");
            ProdukDarah prc=new SelDarahMerahPekat(idPrc,pendonor.getGolonganDarah(),hariIni,450,StatusKantong.TERSEDIA,idSesi);
            ProdukDarah ffp=new Plasma(idFfp,pendonor.getGolonganDarah(),hariIni,250,StatusKantong.TERSEDIA,idSesi);
            try(PreparedStatement ps=c.prepareStatement("INSERT INTO produk_darah(id_kantong,id_sesi,jenis_produk,golongan_darah,tanggal_pengambilan,tanggal_kedaluwarsa,volume_ml,status) VALUES(?,?,?,?,?,?,?,?)")){
                for(ProdukDarah p:new ProdukDarah[]{prc,ffp}){ps.setString(1,p.getIdKantong());ps.setString(2,idSesi);ps.setString(3,p.getJenisProduk().name());ps.setString(4,p.getGolonganDarah().name());ps.setString(5,p.getTanggalPengambilan().toString());ps.setString(6,p.getTanggalKedaluwarsa().toString());ps.setInt(7,p.getVolumeMl());ps.setString(8,p.getStatus().name());ps.addBatch();}
                ps.executeBatch();
            }
            try(PreparedStatement ps=c.prepareStatement("UPDATE pendonor SET tanggal_donor_terakhir=?,jumlah_donor=? WHERE id_pendonor=?")){
                ps.setString(1,hariIni.toString());ps.setInt(2,pendonor.getJumlahDonor()+1);ps.setString(3,idPendonor);
                if(ps.executeUpdate()!=1)throw new SQLException("Data pendonor tidak ditemukan saat menyimpan donasi");
            }
            c.commit();
            pendonor.catatDonasi(hariIni);
            return sesi;
        }catch(IllegalArgumentException e){
            batalkanTransaksi(c,e);
            throw new DataTidakValidException(e.getMessage());
        }catch(SQLException e){
            batalkanTransaksi(c,e);
            throw new IllegalStateException("Gagal menyimpan donasi",e);
        }finally{if(c!=null)try{c.close();}catch(SQLException ignore){}}
    }
    private void batalkanTransaksi(Connection c,Exception sebab){
        if(c!=null)try{c.rollback();}catch(SQLException kegagalanRollback){sebab.addSuppressed(kegagalanRollback);}
    }
}

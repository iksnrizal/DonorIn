package repository;

import model.*;
import util.PengelolaDatabase;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;import java.util.LinkedHashMap;import java.util.List;import java.util.Map;import java.util.Optional;
public class ProdukDarahRepository implements Repository<ProdukDarah>{
    private final PengelolaDatabase database;
    public ProdukDarahRepository(PengelolaDatabase database){this.database=database;}
    public ProdukDarah save(ProdukDarah p){
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("INSERT INTO produk_darah(id_kantong,id_sesi,jenis_produk,golongan_darah,tanggal_pengambilan,tanggal_kedaluwarsa,volume_ml,status) VALUES(?,?,?,?,?,?,?,?) ON CONFLICT(id_kantong) DO UPDATE SET status=excluded.status,volume_ml=excluded.volume_ml")){
            ps.setString(1,p.getIdKantong());ps.setString(2,p.getIdSesi());ps.setString(3,p.getJenisProduk().name());ps.setString(4,p.getGolonganDarah().name());ps.setString(5,p.getTanggalPengambilan().toString());ps.setString(6,p.getTanggalKedaluwarsa().toString());ps.setInt(7,p.getVolumeMl());ps.setString(8,p.getStatus().name());ps.executeUpdate();return p;
        }catch(SQLException e){throw new IllegalStateException("Gagal menyimpan produk darah",e);}
    }
    public Optional<ProdukDarah> findById(String id){try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("SELECT * FROM produk_darah WHERE id_kantong=?")){ps.setString(1,id);try(ResultSet rs=ps.executeQuery()){return rs.next()?Optional.of(pemetaan(rs)):Optional.empty();}}catch(SQLException e){throw new IllegalStateException("Gagal mencari produk darah",e);}}
    public List<ProdukDarah> findAll(){
        try(Connection c=database.getConnection()){
            return ambilSemua(c);
        }catch(SQLException e){throw new IllegalStateException("Gagal mengambil produk darah",e);}
    }
    public Map<String,String> findNamaPendonorByIdKantong(){
        String sql="""
            SELECT pd.id_kantong,p.nama
            FROM produk_darah pd
            JOIN sesi_donasi s ON s.id_sesi=pd.id_sesi
            JOIN pendonor p ON p.id_pendonor=s.id_pendonor
            """;
        Map<String,String> pemilik=new LinkedHashMap<>();
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement(sql);
            ResultSet rs=ps.executeQuery()){
            while(rs.next())pemilik.put(rs.getString("id_kantong"),rs.getString("nama"));
        }catch(SQLException e){throw new IllegalStateException("Gagal mengambil nama pemilik kantong darah",e);}
        return pemilik;
    }
    public List<ProdukDarah> periksaKedaluwarsa(LocalDate hariIni){
        try(Connection c=database.getConnection();
            PreparedStatement ps=c.prepareStatement(
                "UPDATE produk_darah SET status=? WHERE status IN (?,?) AND tanggal_kedaluwarsa<=?")){
            ps.setString(1,StatusKantong.KEDALUWARSA.name());
            ps.setString(2,StatusKantong.TERSEDIA.name());
            ps.setString(3,StatusKantong.DICADANGKAN.name());
            ps.setString(4,hariIni.toString());
            ps.executeUpdate();
            return ambilSemua(c);
        }catch(SQLException e){throw new IllegalStateException("Gagal memperbarui status kedaluwarsa",e);}
    }
    public int buangKedaluwarsa(){
        try(Connection c=database.getConnection();
            PreparedStatement ps=c.prepareStatement(
                "UPDATE produk_darah SET status=? WHERE status=?")){
            ps.setString(1,StatusKantong.DIBUANG.name());
            ps.setString(2,StatusKantong.KEDALUWARSA.name());
            return ps.executeUpdate();
        }catch(SQLException e){throw new IllegalStateException("Gagal membuang kantong kedaluwarsa",e);}
    }
    public boolean cadangkan(String idKantong,LocalDate hariIni){
        return ubahStatus(idKantong,StatusKantong.TERSEDIA,StatusKantong.DICADANGKAN,
            "tanggal_kedaluwarsa>?",hariIni.toString());
    }
    public boolean lepaskanCadangan(String idKantong,LocalDate hariIni){
        return ubahStatus(idKantong,StatusKantong.DICADANGKAN,StatusKantong.TERSEDIA,
            "tanggal_kedaluwarsa>?",hariIni.toString());
    }
    private boolean ubahStatus(String idKantong,StatusKantong dari,StatusKantong ke,
                               String syaratTanggal,String tanggal){
        String sql="UPDATE produk_darah SET status=? WHERE id_kantong=? AND status=? AND "+syaratTanggal;
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement(sql)){
            ps.setString(1,ke.name());ps.setString(2,idKantong);ps.setString(3,dari.name());
            ps.setString(4,tanggal);return ps.executeUpdate()==1;
        }catch(SQLException e){throw new IllegalStateException("Gagal mengubah status cadangan kantong",e);}
    }
    private List<ProdukDarah> ambilSemua(Connection koneksi)throws SQLException{
        List<ProdukDarah> semua=new ArrayList<>();
        try(PreparedStatement ps=koneksi.prepareStatement(
                "SELECT * FROM produk_darah ORDER BY tanggal_kedaluwarsa");
            ResultSet rs=ps.executeQuery()){
            while(rs.next())semua.add(pemetaan(rs));
        }
        return semua;
    }
    public void delete(String id){try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("DELETE FROM produk_darah WHERE id_kantong=?")){ps.setString(1,id);ps.executeUpdate();}catch(SQLException e){throw new IllegalStateException("Gagal menghapus produk darah",e);}}
    private ProdukDarah pemetaan(ResultSet rs)throws SQLException{
        String id=rs.getString("id_kantong");String sesi=rs.getString("id_sesi");JenisProduk jenis=JenisProduk.valueOf(rs.getString("jenis_produk"));
        GolonganDarah golongan=GolonganDarah.valueOf(rs.getString("golongan_darah"));LocalDate ambil=LocalDate.parse(rs.getString("tanggal_pengambilan"));
        int volume=rs.getInt("volume_ml");StatusKantong status=StatusKantong.valueOf(rs.getString("status"));
        return jenis==JenisProduk.PRC?new SelDarahMerahPekat(id,golongan,ambil,volume,status,sesi):new Plasma(id,golongan,ambil,volume,status,sesi);
    }
}

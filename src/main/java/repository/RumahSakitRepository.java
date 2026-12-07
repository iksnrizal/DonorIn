package repository;

import model.RumahSakit;
import util.PengelolaDatabase;
import java.sql.*;
import java.util.ArrayList;import java.util.List;import java.util.Optional;
public class RumahSakitRepository implements Repository<RumahSakit>{
    private final PengelolaDatabase database;
    public RumahSakitRepository(PengelolaDatabase database){this.database=database;}
    public RumahSakit save(RumahSakit r){
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("""
            INSERT INTO rumah_sakit(id_rumah_sakit,nama,alamat,telepon,kota,nama_penanggung_jawab,aktif)
            VALUES(?,?,?,?,?,?,?)
            ON CONFLICT(id_rumah_sakit) DO UPDATE SET nama=excluded.nama,alamat=excluded.alamat,
              telepon=excluded.telepon,kota=excluded.kota,
              nama_penanggung_jawab=excluded.nama_penanggung_jawab,aktif=excluded.aktif
            """)){
            ps.setString(1,r.getIdRumahSakit());ps.setString(2,r.getNama());ps.setString(3,r.getAlamat());
            ps.setString(4,r.getTelepon());ps.setString(5,r.getKota());
            ps.setString(6,r.getNamaPenanggungJawab());ps.setInt(7,r.isAktif()?1:0);
            ps.executeUpdate();return r;
        }catch(SQLException e){throw new IllegalStateException("Gagal menyimpan rumah sakit",e);}
    }
    public boolean namaSudahDipakai(String nama,String idDiabaikan){
        String sql="SELECT 1 FROM rumah_sakit WHERE LOWER(TRIM(nama))=LOWER(TRIM(?)) AND id_rumah_sakit<>? LIMIT 1";
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement(sql)){
            ps.setString(1,nama);ps.setString(2,idDiabaikan==null?"":idDiabaikan);
            try(ResultSet rs=ps.executeQuery()){return rs.next();}
        }catch(SQLException e){throw new IllegalStateException("Gagal memeriksa nama rumah sakit",e);}
    }
    public Optional<RumahSakit> findById(String id){try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("SELECT * FROM rumah_sakit WHERE id_rumah_sakit=?")){ps.setString(1,id);try(ResultSet rs=ps.executeQuery()){return rs.next()?Optional.of(pemetaan(rs)):Optional.empty();}}catch(SQLException e){throw new IllegalStateException("Gagal mencari rumah sakit",e);}}
    public List<RumahSakit> findAll(){List<RumahSakit> semua=new ArrayList<>();try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("SELECT * FROM rumah_sakit ORDER BY nama");ResultSet rs=ps.executeQuery()){while(rs.next())semua.add(pemetaan(rs));}catch(SQLException e){throw new IllegalStateException("Gagal mengambil rumah sakit",e);}return semua;}
    public boolean deleteIfUnused(String id){
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("""
            DELETE FROM rumah_sakit
            WHERE id_rumah_sakit=?
              AND NOT EXISTS(SELECT 1 FROM permintaan_darah WHERE id_rumah_sakit=?)
              AND NOT EXISTS(SELECT 1 FROM staf WHERE id_rumah_sakit=?)
              AND NOT EXISTS(SELECT 1 FROM pendonor WHERE id_rumah_sakit=?)
            """)){
            ps.setString(1,id);ps.setString(2,id);ps.setString(3,id);ps.setString(4,id);
            return ps.executeUpdate()>0;
        }catch(SQLException e){throw new IllegalStateException("Gagal menghapus rumah sakit",e);}
    }
    @Override public void delete(String id){
        if(!deleteIfUnused(id))
            throw new IllegalStateException("Rumah sakit memiliki data terkait dan tidak dapat dihapus");
    }
    private RumahSakit pemetaan(ResultSet rs)throws SQLException{return new RumahSakit(
        rs.getString("id_rumah_sakit"),rs.getString("nama"),rs.getString("alamat"),
        rs.getString("kota"),rs.getString("telepon"),rs.getString("nama_penanggung_jawab"),
        rs.getInt("aktif")!=0);}}

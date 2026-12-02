package repository;

import model.RumahSakit;
import util.PengelolaDatabase;
import java.sql.*;
import java.util.ArrayList;import java.util.List;import java.util.Optional;
public class RumahSakitRepository implements Repository<RumahSakit>{
    private final PengelolaDatabase database;
    public RumahSakitRepository(PengelolaDatabase database){this.database=database;}
    public RumahSakit save(RumahSakit r){
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("INSERT INTO rumah_sakit(id_rumah_sakit,nama,alamat,telepon) VALUES(?,?,?,?) ON CONFLICT(id_rumah_sakit) DO UPDATE SET nama=excluded.nama,alamat=excluded.alamat,telepon=excluded.telepon")){
            ps.setString(1,r.getIdRumahSakit());ps.setString(2,r.getNama());ps.setString(3,r.getAlamat());ps.setString(4,r.getTelepon());ps.executeUpdate();return r;
        }catch(SQLException e){throw new IllegalStateException("Gagal menyimpan rumah sakit",e);}
    }
    public Optional<RumahSakit> findById(String id){try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("SELECT * FROM rumah_sakit WHERE id_rumah_sakit=?")){ps.setString(1,id);try(ResultSet rs=ps.executeQuery()){return rs.next()?Optional.of(pemetaan(rs)):Optional.empty();}}catch(SQLException e){throw new IllegalStateException("Gagal mencari rumah sakit",e);}}
    public List<RumahSakit> findAll(){List<RumahSakit> semua=new ArrayList<>();try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("SELECT * FROM rumah_sakit");ResultSet rs=ps.executeQuery()){while(rs.next())semua.add(pemetaan(rs));}catch(SQLException e){throw new IllegalStateException("Gagal mengambil rumah sakit",e);}return semua;}
    public void delete(String id){try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("DELETE FROM rumah_sakit WHERE id_rumah_sakit=?")){ps.setString(1,id);ps.executeUpdate();}catch(SQLException e){throw new IllegalStateException("Gagal menghapus rumah sakit",e);}}
    private RumahSakit pemetaan(ResultSet rs)throws SQLException{return new RumahSakit(rs.getString("id_rumah_sakit"),rs.getString("nama"),rs.getString("alamat"),rs.getString("telepon"));}}

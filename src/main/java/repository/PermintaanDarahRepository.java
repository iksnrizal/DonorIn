package repository;

import model.*;
import util.PengelolaDatabase;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;import java.util.List;import java.util.Optional;
public class PermintaanDarahRepository implements Repository<PermintaanDarah>{
    private final PengelolaDatabase database;private final RumahSakitRepository rumahSakitRepository;
    public PermintaanDarahRepository(PengelolaDatabase database,RumahSakitRepository rumahSakitRepository){this.database=database;this.rumahSakitRepository=rumahSakitRepository;}
    public PermintaanDarah save(PermintaanDarah r){
        try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("INSERT INTO permintaan_darah(id_permintaan,id_rumah_sakit,golongan_darah,jenis_produk,jumlah,jumlah_terpenuhi,prioritas,status,waktu_permintaan,catatan_klinis) VALUES(?,?,?,?,?,?,?,?,?,?) ON CONFLICT(id_permintaan) DO UPDATE SET jumlah_terpenuhi=excluded.jumlah_terpenuhi,status=excluded.status,prioritas=excluded.prioritas")){
            ps.setString(1,r.getIdPermintaan());ps.setString(2,r.getRumahSakit().getIdRumahSakit());ps.setString(3,r.getGolonganDarah().name());ps.setString(4,r.getJenisProduk().name());ps.setInt(5,r.getJumlah());ps.setInt(6,r.getJumlahTerpenuhi());ps.setString(7,r.getPrioritas().name());ps.setString(8,r.getStatus().name());ps.setString(9,r.getWaktuPermintaan().toString());ps.setString(10,r.getCatatanKlinis());ps.executeUpdate();return r;
        }catch(SQLException e){throw new IllegalStateException("Gagal menyimpan permintaan darah",e);}
    }
    public Optional<PermintaanDarah> findById(String id){try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("SELECT * FROM permintaan_darah WHERE id_permintaan=?")){ps.setString(1,id);try(ResultSet rs=ps.executeQuery()){return rs.next()?Optional.of(pemetaan(rs)):Optional.empty();}}catch(SQLException e){throw new IllegalStateException("Gagal mencari permintaan darah",e);}}
    public List<PermintaanDarah> findAll(){List<PermintaanDarah> semua=new ArrayList<>();try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("SELECT * FROM permintaan_darah");ResultSet rs=ps.executeQuery()){while(rs.next())semua.add(pemetaan(rs));}catch(SQLException e){throw new IllegalStateException("Gagal mengambil permintaan darah",e);}return semua;}
    public void delete(String id){try(Connection c=database.getConnection();PreparedStatement ps=c.prepareStatement("DELETE FROM permintaan_darah WHERE id_permintaan=?")){ps.setString(1,id);ps.executeUpdate();}catch(SQLException e){throw new IllegalStateException("Gagal menghapus permintaan darah",e);}}
    private PermintaanDarah pemetaan(ResultSet rs)throws SQLException{
        RumahSakit rumah=rumahSakitRepository.findById(rs.getString("id_rumah_sakit")).orElseThrow();
        PermintaanDarah r=new PermintaanDarah(rs.getString("id_permintaan"),rumah,GolonganDarah.valueOf(rs.getString("golongan_darah")),JenisProduk.valueOf(rs.getString("jenis_produk")),rs.getInt("jumlah"),PrioritasPermintaan.valueOf(rs.getString("prioritas")),LocalDateTime.parse(rs.getString("waktu_permintaan")),rs.getString("catatan_klinis"));
        int terpenuhi=rs.getInt("jumlah_terpenuhi");if(terpenuhi>0)r.tambahTerpenuhi(terpenuhi);r.setStatus(StatusPermintaan.valueOf(rs.getString("status")));return r;
    }
}
